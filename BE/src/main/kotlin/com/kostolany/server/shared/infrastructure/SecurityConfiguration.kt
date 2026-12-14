package com.kostolany.server.shared.infrastructure

import com.kostolany.server.shared.api.ApiErrorWriter
import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.shared.api.AppEndpointPolicy
import com.kostolany.server.shared.api.RequestBodyLimitFilter
import com.kostolany.server.shared.api.RequestContextFilter
import com.kostolany.server.shared.api.RetryHint
import com.kostolany.server.shared.application.VerifiedIdentity
import com.nimbusds.jose.jwk.JWKSet
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.ObjectProvider
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.core.env.Environment
import org.springframework.http.HttpStatus
import org.springframework.http.client.SimpleClientHttpRequestFactory
import org.springframework.security.authentication.AbstractAuthenticationToken
import org.springframework.security.config.ObjectPostProcessor
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.config.annotation.web.configuration.WebSecurityCustomizer
import org.springframework.security.config.http.SessionCreationPolicy
import org.springframework.security.core.AuthenticationException
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator
import org.springframework.security.oauth2.core.OAuth2Error
import org.springframework.security.oauth2.core.OAuth2TokenValidator
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.security.oauth2.jwt.JwtDecoder
import org.springframework.security.oauth2.jwt.JwtIssuerValidator
import org.springframework.security.oauth2.jwt.JwtTimestampValidator
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter
import org.springframework.security.web.SecurityFilterChain
import org.springframework.security.web.context.SecurityContextHolderFilter
import org.springframework.security.web.util.matcher.RequestMatcher
import org.springframework.web.client.RestTemplate
import java.net.HttpURLConnection
import java.time.Clock
import java.time.Duration
import java.util.UUID

/** 앱 JWT 경계만 등록하며 구현하지 않은 업무·공급자 경로는 허용하지 않는다. */
@Configuration(proxyBeanMethods = false)
class SecurityConfiguration {
    /** 필터 체인 이전의 요청 거절을 error 재진입의401로 바꾸지 않고 안전한400으로 종료한다. */
    @Bean
    fun rejectedRequests(errors: ApiErrorWriter): WebSecurityCustomizer = WebSecurityCustomizer { security ->
        security.requestRejectedHandler { request, response, _ ->
            errors.write(request, response, ApiFailure(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "요청 형식을 확인해 주세요."))
            LoggerFactory.getLogger(SecurityConfiguration::class.java).warn("http rejected requestId={} status=400 code=VALIDATION_FAILED", errors.requestId(request))
        }
    }

    /** 검증 시각을 명시적으로 주입하여 시험과 서버 시각의 책임을 분리한다. */
    @Bean
    fun validationClock(): Clock = Clock.systemUTC()

    /** 설정된 키 주소만 사용하고 발급자·시각·필수 claim을 서명 검증 뒤 확인한다. */
    @Bean
    fun jwtDecoder(properties: AuthProperties, environment: Environment, clock: Clock): JwtDecoder {
        properties.validate(environment.activeProfiles.any { it in setOf("local", "test") })
        val transport = fixedJwksTransport(properties.connectTimeoutMillis, properties.readTimeoutMillis)
        val decoder = NimbusJwtDecoder.withJwkSetUri(properties.jwks)
            .restOperations(transport)
            .jwsAlgorithms { algorithms ->
                algorithms.clear()
                properties.algorithms.forEach { algorithms.add(SignatureAlgorithm.from(it)) }
            }.build()
        val timestamps = JwtTimestampValidator(Duration.ofSeconds(properties.clockSkewSeconds))
        timestamps.setClock(clock)
        decoder.setJwtValidator(DelegatingOAuth2TokenValidator(timestamps, JwtIssuerValidator(properties.issuer), AppClaimsValidator(properties.audience)))
        return decoder
    }

    /** 실제 등록한 앱 경로에만 인증 선택/필수 정책을 적용하며 나머지는 거절한다. */
    @Bean
    fun security(http: HttpSecurity, decoder: JwtDecoder, errors: ApiErrorWriter, registeredPolicies: ObjectProvider<AppEndpointPolicy>): SecurityFilterChain {
        val policies = registeredPolicies.orderedStream().toList()
        require(policies.map { it.method to it.path }.distinct().size == policies.size) { "Duplicate app endpoint policy" }
        val resolver = StrictBearerTokenResolver()
        http.csrf { it.disable() }
            .sessionManagement { it.sessionCreationPolicy(SessionCreationPolicy.STATELESS) }
            .requestCache { it.disable() }
            .formLogin { it.disable() }
            .httpBasic { it.disable() }
            .authorizeHttpRequests { authorization ->
                policies.forEach { policy ->
                    val matcher = RequestMatcher { request -> policy.matches(request) }
                    if (policy.authenticationRequired) authorization.requestMatchers(matcher).authenticated() else authorization.requestMatchers(matcher).permitAll()
                }
                authorization.anyRequest().denyAll()
            }
            .exceptionHandling { handling ->
                handling.authenticationEntryPoint { request, response, _ ->
                    errors.write(request, response, ApiFailure(HttpStatus.UNAUTHORIZED, "AUTH_REQUIRED", "로그인이 필요해요.", RetryHint.REAUTHENTICATE))
                }
                handling.accessDeniedHandler { request, response, _ ->
                    errors.write(request, response, ApiFailure(HttpStatus.FORBIDDEN, "ACCESS_DENIED", "이 요청은 허용되지 않아요."))
                }
            }
            .oauth2ResourceServer { resource ->
                resource.withObjectPostProcessor(
                    /** 필터의 내부 인증 서비스 실패도 컨테이너 오류 경로로 흘리지 않는다. */
                    object : ObjectPostProcessor<BearerTokenAuthenticationFilter> {
                        /** 동일한 안전 오류 변환기를 실제 Bearer 필터 실패 처리에 연결한다. */
                        override fun <O : BearerTokenAuthenticationFilter> postProcess(filter: O): O {
                            filter.setAuthenticationFailureHandler { request, response, failure -> authenticationFailure(errors, request, response, failure) }
                            return filter
                        }
                    },
                )
                resource.bearerTokenResolver(resolver)
                    .jwt { jwt ->
                        jwt.decoder(decoder).jwtAuthenticationConverter { token -> authenticated(token) }
                    }
                    .authenticationEntryPoint { request, response, failure ->
                        authenticationFailure(errors, request, response, failure)
                    }
            }
            .addFilterBefore(RequestContextFilter(errors), SecurityContextHolderFilter::class.java)
            .addFilterAfter(RequestBodyLimitFilter(policies, errors), BearerTokenAuthenticationFilter::class.java)
        return http.build()
    }

    /** 검증된 subject를 신원으로 전달하고 scope/role metadata를 앱 권한으로 승격하지 않는다. */
    private fun authenticated(token: Jwt): AbstractAuthenticationToken = IdentityAuthentication(VerifiedIdentity(UUID.fromString(token.subject), UUID.fromString(token.getClaimAsString("session_id"))))

    /** 키 공급자 오류와 잘못된 토큰을 예외 형식으로 구분하고 임의 복구 시각은 만들지 않는다. */
    private fun authenticationFailure(errors: ApiErrorWriter, request: HttpServletRequest, response: HttpServletResponse, failure: AuthenticationException) {
        val unavailable = generateSequence<Throwable>(failure) { it.cause }.any { it is JwksUnavailableException }
        val error = if (unavailable) ApiFailure(HttpStatus.SERVICE_UNAVAILABLE, "AUTH_PROVIDER_UNAVAILABLE", "인증 확인을 일시적으로 진행할 수 없어요.", RetryHint.LATER) else ApiFailure(HttpStatus.UNAUTHORIZED, "AUTH_INVALID", "인증 정보를 확인해 주세요.", RetryHint.REAUTHENTICATE)
        errors.write(request, response, error)
    }
}

/** 앱과 공급자의 독립 키 검증에 동일한 응답 크기와 연결 제한을 적용한다. */
internal fun fixedJwksTransport(connectTimeoutMillis: Long, readTimeoutMillis: Long): RestTemplate {
    val factory = FixedJwksRequestFactory()
    factory.setConnectTimeout(Duration.ofMillis(connectTimeoutMillis))
    factory.setReadTimeout(Duration.ofMillis(readTimeoutMillis))
    val transport = RestTemplate(factory)
    transport.interceptors.add { request, body, execution ->
        try {
            val response = execution.execute(request, body)
            if (!response.statusCode.is2xxSuccessful) {
                response.close()
                throw JwksUnavailableException()
            }
            val bytes = try {
                val content = response.body.readNBytes(1048577)
                check(content.size <= 1048576) { "Signing key source size exceeded" }
                JWKSet.parse(content.toString(Charsets.UTF_8))
                content
            } catch (failure: Exception) {
                response.close()
                throw JwksUnavailableException(failure)
            }
            BufferedJwksResponse(response, bytes)
        } catch (failure: Exception) {
            throw JwksUnavailableException(failure)
        }
    }
    return transport
}

/** 설정한 JWKS 주소의 redirect를 따라 신뢰 범위 밖의 네트워크를 조회하지 않는다. */
private class FixedJwksRequestFactory : SimpleClientHttpRequestFactory() {
    /** 기본 timeout 설정은 보존하고 GET의 자동 redirect만 비활성화한다. */
    override fun prepareConnection(connection: HttpURLConnection, httpMethod: String) {
        super.prepareConnection(connection, httpMethod)
        connection.instanceFollowRedirects = false
    }
}

/** 키 조회 실패를 사용자 토큰 오류와 구분하고 공급자 원문은 공개하지 않는다. */
class JwksUnavailableException(cause: Throwable? = null) : RuntimeException("Signing key source unavailable", cause)

/** 서명 검증 뒤 서비스가 소비할 신원·세션·만료·토큰 종류만 확인한다. */
class AppClaimsValidator(private val audience: String) : OAuth2TokenValidator<Jwt> {
    /** anonymous/service-role 토큰과 형식이 잘못된 신원을 앱 회원으로 취급하지 않는다. */
    override fun validate(token: Jwt): OAuth2TokenValidatorResult {
        val valid = runCatching {
            audience in token.audience && token.expiresAt != null && canonicalUuid(token.subject) &&
                canonicalUuid(token.getClaimAsString("session_id")) && token.getClaimAsString("role") == "authenticated" &&
                (token.claims["is_anonymous"] == null || token.claims["is_anonymous"] == false)
        }.getOrDefault(false)
        return if (valid) OAuth2TokenValidatorResult.success() else OAuth2TokenValidatorResult.failure(OAuth2Error("invalid_token", "Required application claims invalid", null))
    }

    /** UUID 파서의 축약 입력 허용을 막아 표준 하이픈 식별자만 받는다. */
    private fun canonicalUuid(value: String?): Boolean = value != null && runCatching { UUID.fromString(value).toString().equals(value, ignoreCase = true) }.getOrDefault(false)
}

/** 선택 인증에서도 잘못된 Authorization 헤더를 guest로 낮추지 않는다. */
class StrictBearerTokenResolver : org.springframework.security.oauth2.server.resource.web.BearerTokenResolver {
    private val delegate = DefaultBearerTokenResolver()

    /** 중복·빈·다른 scheme 헤더를 인증 실패로 처리하며 query token은 사용하지 않는다. */
    override fun resolve(request: jakarta.servlet.http.HttpServletRequest): String? {
        val headers = request.getHeaders("Authorization").toList()
        if (headers.isEmpty()) return null
        if (headers.size != 1 || !headers.single().matches(Regex("(?i)^Bearer [A-Za-z0-9._~+/=-]+$"))) {
            throw org.springframework.security.oauth2.core.OAuth2AuthenticationException("invalid_token")
        }
        return delegate.resolve(request)
    }
}
