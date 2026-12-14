package com.kostolany.server.membership.infrastructure

import com.kostolany.server.membership.application.StoreVerificationFailure
import com.kostolany.server.membership.application.providerAuthInvalid
import com.kostolany.server.membership.application.providerIngestUnavailable
import com.kostolany.server.shared.infrastructure.JwksUnavailableException
import com.kostolany.server.shared.infrastructure.fixedJwksTransport
import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Configuration
import org.springframework.core.env.Environment
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator
import org.springframework.security.oauth2.core.OAuth2Error
import org.springframework.security.oauth2.core.OAuth2TokenValidator
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.security.oauth2.jwt.JwtException
import org.springframework.security.oauth2.jwt.JwtTimestampValidator
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder
import org.springframework.stereotype.Component
import java.time.Clock
import java.time.Duration

/** 수신자가 허용한 Google push 신원과 정확한 subscription을 배포에서 지정한다. */
@ConfigurationProperties("app.membership.google-push", ignoreUnknownFields = false)
internal class GooglePushProperties(val audience: String? = null, val email: String? = null, val subscription: String? = null, val localOrigin: String? = null)

/** 별도 신뢰 설정을 애플리케이션 구성에 등록한다. */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(GooglePushProperties::class)
internal class GooglePushConfiguration

/** 앱 JWT와 독립된 고정 Google 키·서비스 계정으로 push를 인증한다. */
@Component
internal class GooglePushAuthentication(private val settings: GooglePushProperties, private val environment: Environment, private val clock: Clock) {
    private val decoder by lazy(::createDecoder)

    /** 인증에 성공한 요청에만 호출 가능하고 허용한 subscription 리소스를 반환한다. */
    fun authenticate(headers: List<String>): String {
        if (headers.size != 1 || headers[0].length > 8192 || !headers[0].matches(Regex("(?i)Bearer [A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+"))) providerAuthInvalid()
        val subscription = settings.subscription?.takeIf { it.length <= 4096 && it.matches(Regex("projects/[^/\\s]+/subscriptions/[^/\\s]+")) } ?: providerIngestUnavailable()
        try {
            decoder.decode(headers[0].substringAfter(' '))
        } catch (failure: JwtException) {
            if (generateSequence<Throwable>(failure) { it.cause }.any { it is JwksUnavailableException }) providerIngestUnavailable()
            providerAuthInvalid()
        }
        return subscription
    }

    /** 신뢰 키 URL을 고정하고 배포의 이 수신자에게 발급된 토큰만 허용한다. */
    private fun createDecoder(): NimbusJwtDecoder {
        val audience = settings.audience?.takeIf { it.isNotBlank() } ?: providerIngestUnavailable()
        val email = settings.email?.takeIf { it.isNotBlank() } ?: providerIngestUnavailable()
        val uri = settings.localOrigin?.let {
            try {
                localStoreOrigin(it, environment) + "/jwks"
            } catch (_: StoreVerificationFailure) {
                providerIngestUnavailable()
            }
        } ?: "https://www.googleapis.com/oauth2/v3/certs"
        val validator = OAuth2TokenValidator<Jwt> { jwt ->
            val valid = jwt.claims["iss"]?.toString() in setOf("https://accounts.google.com", "accounts.google.com") &&
                jwt.audience == listOf(audience) && jwt.claims["email"] == email && jwt.claims["email_verified"] == true &&
                jwt.expiresAt?.isAfter(clock.instant()) == true
            if (valid) OAuth2TokenValidatorResult.success() else OAuth2TokenValidatorResult.failure(OAuth2Error("invalid_token"))
        }
        return NimbusJwtDecoder.withJwkSetUri(uri).jwsAlgorithm(SignatureAlgorithm.RS256).restOperations(fixedJwksTransport(3000, 5000)).build().apply {
            setJwtValidator(DelegatingOAuth2TokenValidator(JwtTimestampValidator(Duration.ofSeconds(30)).apply { setClock(clock) }, validator))
        }
    }
}
