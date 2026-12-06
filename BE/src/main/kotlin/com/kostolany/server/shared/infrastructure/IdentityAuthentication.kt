package com.kostolany.server.shared.infrastructure

import com.kostolany.server.shared.application.VerifiedIdentity
import org.springframework.security.authentication.AbstractAuthenticationToken

/** 검증 이후 원문 토큰과 metadata를 보존하지 않고 최소 신원만 요청 문맥에 둔다. */
class IdentityAuthentication(private val identity: VerifiedIdentity) : AbstractAuthenticationToken(emptyList()) {
    /** 검증된 생성 경로에서만 인증 상태를 확정한다. */
    init {
        isAuthenticated = true
    }

    /** 업무 사용자 매핑 전에 사용할 Auth 신원만 반환한다. */
    override fun getPrincipal(): VerifiedIdentity = identity

    /** 서명 검증이 끝난 원문 access token을 후속 로그나 객체에 남기지 않는다. */
    override fun getCredentials(): Any? = null

    /** Spring 문맥의 이름은 검증된 subject의 정규 UUID다. */
    override fun getName(): String = identity.authSubject.toString()
}
