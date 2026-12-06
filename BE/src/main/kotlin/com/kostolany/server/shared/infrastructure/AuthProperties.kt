package com.kostolany.server.shared.infrastructure

import org.springframework.boot.context.properties.ConfigurationProperties
import java.net.URI

/** 검증할 발급자와 키 주소를 외부 설정으로 받고 비밀을 문자열 표현에 노출하지 않는다. */
@ConfigurationProperties("app.auth", ignoreUnknownFields = false)
class AuthProperties(
    val issuer: String = "",
    val jwks: String = "",
    val audience: String = "",
    val algorithms: Set<String> = emptySet(),
    val clockSkewSeconds: Long = 30,
    val connectTimeoutMillis: Long = 3000,
    val readTimeoutMillis: Long = 10000,
) {
    /** 신뢰 주소와 자원 한도를 검사하고 오류에는 설정 이름만 남긴다. */
    fun validate(local: Boolean) {
        require(validAddress(issuer, local)) { "app.auth.issuer invalid" }
        require(validAddress(jwks, local)) { "app.auth.jwks invalid" }
        require(audience.isNotBlank() && audience.length <= 256) { "app.auth.audience invalid" }
        require(algorithms.isNotEmpty() && algorithms.all { it in setOf("RS256", "ES256") }) { "app.auth.algorithms invalid" }
        require(clockSkewSeconds in 0..60) { "app.auth.clock-skew-seconds invalid" }
        require(connectTimeoutMillis in 1..10000 && readTimeoutMillis in 1..30000) { "app.auth timeout invalid" }
    }

    /** HTTPS를 기본으로 하고 명시적인 local/test 프로필에서만 loopback HTTP를 허용한다. */
    private fun validAddress(value: String, local: Boolean): Boolean = runCatching {
        val uri = URI(value)
        val loopback = uri.host in setOf("127.0.0.1", "localhost", "[::1]")
        uri.host != null && (uri.port == -1 || uri.port in 1..65535) && uri.rawUserInfo == null && uri.rawQuery == null && uri.fragment == null &&
            (uri.scheme == "https" || (local && loopback && uri.scheme == "http"))
    }.getOrDefault(false)
}
