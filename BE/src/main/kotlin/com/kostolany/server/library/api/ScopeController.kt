package com.kostolany.server.library.api

import com.fasterxml.jackson.annotation.JsonProperty
import com.kostolany.server.library.application.ScopeCommands
import com.kostolany.server.library.application.ScopeResult
import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.shared.api.AppEndpointPolicy
import com.kostolany.server.shared.api.FieldError
import com.kostolany.server.shared.api.PageParameters
import com.kostolany.server.shared.application.VerifiedIdentity
import com.kostolany.server.shared.application.database
import jakarta.servlet.http.HttpServletRequest
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.HttpStatus
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

/** 수명 상태의 명령 ID와 기준 버전을 생략 없이 받는다. */
data class ScopeRequest(val operationId: UUID, @param:JsonProperty(required = true) val expectedVersion: Long, val state: String)

/** 인증 수명은 검증된 JWT에서만 얻고 scope 시작·종료 두 행동만 전달한다. */
@RestController
class ScopeController(private val commands: ScopeCommands) {
    /** 사용자 입력으로 계정·세션을 바꾸지 않으며 기존 작업 수명의 종결을 명령한다. */
    @PutMapping("/v1/me/library-scopes/{scopeId}")
    fun set(@AuthenticationPrincipal identity: VerifiedIdentity, @PathVariable scopeId: UUID, @RequestBody input: ScopeRequest, request: HttpServletRequest): ScopeResult {
        PageParameters(request, emptySet())
        if (scopeId.version() != 4 || scopeId.variant() != 2) invalidScopeInput("/scopeId")
        if (input.expectedVersion !in 0..9007199254740991L) invalidScopeInput("/expectedVersion")
        if (input.state !in setOf("active", "ended")) invalidScopeInput("/state")
        return database(true) { commands.set(identity, scopeId, input.operationId, input.expectedVersion, input.state) }
    }

    /** 원문을 포함하지 않는 기존 필드 오류 계약을 사용한다. */
    private fun invalidScopeInput(path: String): Nothing = throw ApiFailure(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "입력값을 확인해 주세요.", fields = listOf(FieldError(path, "INVALID_VALUE", "입력값을 확인해 주세요.")))
}

/** 구현한 scope 명령만 기존 인증·본문 크기 정책에 등록한다. */
@Configuration(proxyBeanMethods = false)
class ScopeEndpoints {
    /** 개인 scope 변경은 인증 필수이며 일반 쓰기 한도를 유지한다. */
    @Bean
    fun scopeSetPolicy(): AppEndpointPolicy = AppEndpointPolicy("PUT", "/v1/me/library-scopes/{scopeId}", maxBodyBytes = 65536)
}
