package com.kostolany.server.content.api

import com.fasterxml.jackson.annotation.JsonProperty
import com.fasterxml.jackson.databind.JsonNode
import com.kostolany.server.content.application.DraftPublishing
import com.kostolany.server.content.application.PublicationCommands
import com.kostolany.server.content.application.PublicationOutcome
import com.kostolany.server.content.application.PublicationQueries
import com.kostolany.server.content.application.PublishResult
import com.kostolany.server.shared.api.AppEndpointPolicy
import com.kostolany.server.shared.api.PageParameters
import com.kostolany.server.shared.application.VerifiedIdentity
import com.kostolany.server.shared.application.database
import jakarta.servlet.http.HttpServletRequest
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

/** 저장 확인에 필요한 명령 식별자와 문서·옵션만 요청으로 받는다. */
data class PublishRequest(val operationId: UUID, @param:JsonProperty(required = true) val expectedStoredVersion: Long, val document: JsonNode, val publishing: DraftPublishing)

/** 본인 초안의 발행 명령에 최초 확정과 성공 재확인의 상태 코드를 구분한다. */
@RestController
class PublicationController(private val commands: PublicationCommands, private val queries: PublicationQueries) {
    /** 현재 인증 계정에 요청을 결속하고 커밋 이후 발행 응답을 구성한다. */
    @PostMapping("/v1/me/drafts/{draftId}/publications")
    fun publish(@AuthenticationPrincipal identity: VerifiedIdentity, @PathVariable draftId: UUID, @RequestBody input: PublishRequest, request: HttpServletRequest): ResponseEntity<PublishResult> {
        PageParameters(request, emptySet())
        val result = database(true) { commands.publish(identity.authSubject, draftId, input.operationId, input.expectedStoredVersion, input.document, input.publishing) }
        return ResponseEntity.status(if (result.replayed) HttpStatus.OK else HttpStatus.CREATED).body(result)
    }

    /** 현재 소유자의 두 식별자로 확정 증거만 조회한다. */
    @GetMapping("/v1/me/drafts/{draftId}/publications/{operationId}")
    fun outcome(@AuthenticationPrincipal identity: VerifiedIdentity, @PathVariable draftId: UUID, @PathVariable operationId: UUID, request: HttpServletRequest): PublicationOutcome {
        PageParameters(request, emptySet())
        return database(false) { queries.outcome(identity.authSubject, draftId, operationId) }
    }
}

/** 발행 명령 경계에 개인 인증과 문서 본문 한도를 적용한다. */
@Configuration(proxyBeanMethods = false)
class PublicationEndpoints {
    /** 저장된 문서를 제출하는 발행 요청에 초안 저장과 같은 전송 한도를 적용한다. */
    @Bean
    fun publishDraftPolicy(): AppEndpointPolicy = AppEndpointPolicy("POST", "/v1/me/drafts/{draftId}/publications", maxBodyBytes = 2 * 1024 * 1024)

    /** 발행 결과의 개인 조회에 인증과 본문 금지 정책을 적용한다. */
    @Bean
    fun publishOutcomePolicy(): AppEndpointPolicy = AppEndpointPolicy("GET", "/v1/me/drafts/{draftId}/publications/{operationId}")
}
