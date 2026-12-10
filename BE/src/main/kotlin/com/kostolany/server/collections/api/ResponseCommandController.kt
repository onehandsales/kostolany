package com.kostolany.server.collections.api

import com.fasterxml.jackson.annotation.JsonProperty
import com.kostolany.server.collections.application.HighlightPassage
import com.kostolany.server.collections.application.ListMutation
import com.kostolany.server.collections.application.ResponseCommands
import com.kostolany.server.shared.api.AppEndpointPolicy
import com.kostolany.server.shared.api.PageParameters
import com.kostolany.server.shared.application.VerifiedIdentity
import com.kostolany.server.shared.application.database
import jakarta.servlet.http.HttpServletRequest
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

/** 부모와 인용은 명시 null을 요구하며 작성자와 결과 식별자는 서버에서 결정한다. */
data class CreateResponseRequest(val operationId: UUID, val body: String, @param:JsonProperty(required = true) val parentId: UUID?, @param:JsonProperty(required = true) val quote: HighlightPassage?)

/** 편집은 개별 응답 버전과 본문만 받으며 부모와 인용은 변경하지 않는다. */
data class EditResponseRequest(val operationId: UUID, val expectedVersion: Long, val body: String)

/** HTTP 명령 입력만 검증하고 업무 권한과 거래는 application에 위임한다. */
@RestController
class ResponseCommandController(private val commands: ResponseCommands) {
    /** 삭제는 본문 없이 명령 식별자와 응답 버전 헤더만 받는다. */
    @DeleteMapping("/v1/responses/{responseId}")
    fun delete(@PathVariable responseId: UUID, @AuthenticationPrincipal identity: VerifiedIdentity, request: HttpServletRequest): ListMutation {
        PageParameters(request, emptySet())
        val operation = listUuid(checkNotNull(listHeader(request, "Idempotency-Key")), "/Idempotency-Key")
        val expected = listHeaderVersion(request, "X-Expected-Version")
        return database(true) { commands.delete(identity.authSubject, responseId, operation, expected) }
    }

    /** 개별 응답의 안전 정수 버전과 엄격한 편집 입력을 application에 전달한다. */
    @PatchMapping("/v1/responses/{responseId}")
    fun edit(@PathVariable responseId: UUID, @AuthenticationPrincipal identity: VerifiedIdentity, @RequestBody body: EditResponseRequest, request: HttpServletRequest): ListMutation {
        PageParameters(request, emptySet())
        listVersion(body.expectedVersion, "/expectedVersion")
        return database(true) { commands.edit(identity.authSubject, responseId, body.operationId, body.expectedVersion, body.body) }
    }

    /** 일반 댓글과 다단계 답글 및 구절 응답을 하나의 명시 작성 계약으로 받는다. */
    @PostMapping("/v1/discussions/{kind}/{targetId}/responses")
    fun create(@PathVariable kind: String, @PathVariable targetId: UUID, @AuthenticationPrincipal identity: VerifiedIdentity, @RequestBody body: CreateResponseRequest, request: HttpServletRequest): ListMutation {
        PageParameters(request, emptySet())
        return database(true) { commands.create(identity.authSubject, clapTarget(kind, targetId), body.operationId, body.body, body.parentId, body.quote) }
    }
}

/** 제품 응답 쓰기에 기존 인증 및 JSON 전송 상한을 적용한다. */
@Configuration(proxyBeanMethods = false)
class ResponseCommandEndpoints {
    /** 삭제는 인증을 요구하고 DELETE 본문을 허용하지 않는다. */
    @Bean
    fun responseDeletePolicy() = AppEndpointPolicy("DELETE", "/v1/responses/{responseId}")

    /** 본인 편집도 인증과 기존 JSON 요청 한도를 사용한다. */
    @Bean
    fun responseEditPolicy() = AppEndpointPolicy("PATCH", "/v1/responses/{responseId}", maxBodyBytes = 65536)

    /** 작성은 인증을 요구하며 구절을 포함한 요청의 원문 전송량을 제한한다. */
    @Bean
    fun responseCreatePolicy() = AppEndpointPolicy("POST", "/v1/discussions/{kind}/{targetId}/responses", maxBodyBytes = 65536)
}
