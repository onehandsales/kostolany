package com.kostolany.server.membership.api

import com.kostolany.server.membership.application.Membership
import com.kostolany.server.membership.application.MembershipOffers
import com.kostolany.server.membership.application.MembershipReads
import com.kostolany.server.membership.application.MembershipStoreProperties
import com.kostolany.server.membership.application.unavailable
import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.shared.api.AppEndpointPolicy
import com.kostolany.server.shared.api.PageParameters
import com.kostolany.server.shared.api.queryInvalid
import com.kostolany.server.shared.application.VerifiedIdentity
import com.kostolany.server.shared.application.database
import jakarta.servlet.http.HttpServletRequest
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RestController

/** 인증된 계정의 멤버십 읽기 계약을 제품 경로에 연결한다. */
@RestController
class MembershipReadController(private val memberships: MembershipReads) {
    /** 플랫폼과 표시 문맥을 검증하며 공급자 환경을 요청에서 받지 않는다. */
    @GetMapping("/v1/membership/offers")
    fun offers(@AuthenticationPrincipal identity: VerifiedIdentity, request: HttpServletRequest): MembershipOffers {
        val query = PageParameters(request, setOf("platform", "locale", "storefront"))
        val platform = query.value("platform") ?: queryInvalid("/platform")
        if (platform !in setOf("ios", "android")) queryInvalid("/platform")
        for (name in listOf("locale", "storefront")) {
            val value = query.value(name) ?: continue
            if (value.length !in 1..64 || value.any { it.code !in 1..127 }) queryInvalid("/$name")
        }
        return membershipDatabase { memberships.offers(identity.authSubject, platform) }
    }

    /** 검증된 본인의 현재 혜택은 요청에서 지정한 계정이나 시각을 사용하지 않는다. */
    @GetMapping("/v1/me/membership")
    fun current(@AuthenticationPrincipal identity: VerifiedIdentity, request: HttpServletRequest): Membership {
        PageParameters(request, emptySet())
        return membershipDatabase { memberships.current(identity.authSubject) }
    }
}

/** 읽기 거래의 획득과 종료를 포함한 DB 장애는 멤버십 계약의 오류를 사용한다. */
internal fun <T> membershipDatabase(action: () -> T): T = try {
    database(false, action)
} catch (failure: ApiFailure) {
    if (failure.code == "WRITE_RETRY_REQUIRED") unavailable(failure)
    throw failure
}

/** 읽기 경로에 공통 인증과 본문 금지 규칙을 등록한다. */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(MembershipStoreProperties::class)
class MembershipReadEndpoints {
    /** 멤버십 상품은 검증된 앱 계정에게만 제공한다. */
    @Bean
    fun offersPolicy() = AppEndpointPolicy("GET", "/v1/membership/offers")

    /** 현재 자격 조회는 본인 인증 및 본문 금지 정책을 사용한다. */
    @Bean
    fun currentMembershipPolicy() = AppEndpointPolicy("GET", "/v1/me/membership")
}
