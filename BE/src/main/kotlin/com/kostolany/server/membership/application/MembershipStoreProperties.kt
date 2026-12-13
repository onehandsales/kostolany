package com.kostolany.server.membership.application

import org.springframework.boot.context.properties.ConfigurationProperties

/** 배포가 허용한 상품과 자격의 공급자 환경 및 앱 식별자를 보관한다. */
@ConfigurationProperties("app.membership.store", ignoreUnknownFields = false)
class MembershipStoreProperties(
    val environment: String = "production",
    val appleAppIdentifier: String? = null,
    val googleAppIdentifier: String? = null,
) {
    /** 잘못된 배포 값을 빈 카탈로그나 무료 자격으로 해석하지 않는다. */
    internal fun checked(): MembershipStoreProperties {
        if (environment !in setOf("production", "sandbox")) unavailable()
        if (listOfNotNull(appleAppIdentifier, googleAppIdentifier).any { !it.isStoreIdentifier() }) unavailable()
        return this
    }

    /** 플랫폼을 요청에서 결정하고 판매 앱은 배포가 지정한 범위만 사용한다. */
    internal fun appIdentifier(provider: String): String? = if (provider == "apple") appleAppIdentifier else googleAppIdentifier
}

/** 상품 식별자는 공백과 제어 문자를 제외한 ASCII 범위만 사용한다. */
internal fun String.isStoreIdentifier(): Boolean = length in 1..255 && all { it.code in 33..126 }
