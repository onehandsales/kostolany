package com.kostolany.server.content.api

import com.fasterxml.jackson.annotation.JsonProperty
import com.fasterxml.jackson.databind.JsonNode
import com.kostolany.server.content.application.DraftCommands
import com.kostolany.server.content.application.DraftPage
import com.kostolany.server.content.application.DraftPublishing
import com.kostolany.server.content.application.DraftQueries
import com.kostolany.server.content.application.DraftSaveResult
import com.kostolany.server.content.application.DraftState
import com.kostolany.server.shared.api.AppEndpointPolicy
import com.kostolany.server.shared.api.PageParameters
import com.kostolany.server.shared.application.VerifiedIdentity
import com.kostolany.server.shared.application.database
import jakarta.servlet.http.HttpServletRequest
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

/** 전체 문서와 발행 옵션을 저장 명령의 요청으로 받는다. */
data class DraftSaveRequest(val operationId: UUID, @param:JsonProperty(required = true) val expectedStoredVersion: Long, val document: JsonNode, val publishing: DraftPublishing)

/** 본인 초안의 조회 요청을 인증된 계정 문맥으로 전달한다. */
@RestController
class DraftController(private val queries: DraftQueries, private val commands: DraftCommands) {
    /** 페이지 조건을 확인하고 본인 편집 중인 초안만 반환한다. */
    @GetMapping("/v1/me/drafts")
    fun list(@AuthenticationPrincipal identity: VerifiedIdentity, request: HttpServletRequest): DraftPage {
        val input = PageParameters(request, setOf("limit", "cursor")).page()
        return database(false) { queries.list(identity.authSubject, input) }
    }

    /** 현재 초안 상태를 소유자에게 반환한다. */
    @GetMapping("/v1/me/drafts/{draftId}")
    fun read(@AuthenticationPrincipal identity: VerifiedIdentity, @PathVariable draftId: UUID, request: HttpServletRequest): DraftState {
        PageParameters(request, emptySet())
        return database(false) { queries.read(identity.authSubject, draftId) }
    }

    /** 저장 자료는 검증된 신원에만 연결하고 명령 단위 DB 재시도를 적용한다. */
    @PutMapping("/v1/me/drafts/{draftId}")
    fun save(@AuthenticationPrincipal identity: VerifiedIdentity, @PathVariable draftId: UUID, @RequestBody input: DraftSaveRequest, request: HttpServletRequest): DraftSaveResult {
        PageParameters(request, emptySet())
        return database(true) { commands.save(identity.authSubject, draftId, input.operationId, input.expectedStoredVersion, input.document, input.publishing) }
    }
}

/** 초안 경로에 개인 인증과 본문 정책을 연결한다. */
@Configuration(proxyBeanMethods = false)
class DraftEndpoints {
    /** 본문 없는 본인 초안 목록 정책을 등록한다. */
    @Bean
    fun draftListPolicy(): AppEndpointPolicy = AppEndpointPolicy("GET", "/v1/me/drafts")

    /** 본문 없는 본인 초안 재개 정책을 등록한다. */
    @Bean
    fun draftReadPolicy(): AppEndpointPolicy = AppEndpointPolicy("GET", "/v1/me/drafts/{draftId}")

    /** 문서 저장에 2MiB의 전송 한도를 적용한다. */
    @Bean
    fun draftSavePolicy(): AppEndpointPolicy = AppEndpointPolicy("PUT", "/v1/me/drafts/{draftId}", maxBodyBytes = 2 * 1024 * 1024)
}
