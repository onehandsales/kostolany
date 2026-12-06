package com.kostolany.server.account.api

import com.fasterxml.jackson.annotation.JsonSetter
import com.fasterxml.jackson.annotation.Nulls
import com.kostolany.server.account.application.AccountService
import com.kostolany.server.account.application.MeResponse
import com.kostolany.server.account.application.invalid
import com.kostolany.server.shared.application.VerifiedIdentity
import jakarta.servlet.http.HttpServletRequest
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

/** 초기 이름 생략과 명시 null을 구별하고 명령 식별자를 필수로 받는다. */
data class BootstrapRequest(val operationId: UUID, @param:JsonSetter(nulls = Nulls.FAIL) val initialName: String? = null)

/** 검증된 신원만 application에 전달하는 현재 계정과 초기화 HTTP 경계다. */
@RestController
class AccountController(private val service: AccountService) {
    /** 현재 사용자의 앱 초기화 상태와 공급자 현재 이메일을 조회한다. */
    @GetMapping("/v1/me")
    fun me(@AuthenticationPrincipal identity: VerifiedIdentity, request: HttpServletRequest): MeResponse {
        noQuery(request)
        return service.me(identity.authSubject)
    }

    /** 초기화 명령의 추적 ID와 Auth 자연 중복 방지 키를 혼동하지 않는다. */
    @PutMapping("/v1/me/bootstrap")
    fun bootstrap(@AuthenticationPrincipal identity: VerifiedIdentity, @RequestBody input: BootstrapRequest, request: HttpServletRequest): MeResponse {
        noQuery(request)
        return service.bootstrap(identity.authSubject, input.initialName)
    }
}

/** 본인 단건 API에 정의되지 않은 사용자 선택·검색 query를 거절한다. */
fun noQuery(request: HttpServletRequest) {
    if (!request.queryString.isNullOrEmpty()) invalid("/query", "UNKNOWN_FIELD")
}
