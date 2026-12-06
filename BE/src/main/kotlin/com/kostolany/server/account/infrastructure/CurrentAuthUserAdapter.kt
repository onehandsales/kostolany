package com.kostolany.server.account.infrastructure

import com.fasterxml.jackson.core.StreamReadFeature
import com.fasterxml.jackson.databind.DeserializationFeature
import com.fasterxml.jackson.databind.json.JsonMapper
import com.kostolany.server.account.application.CurrentAuthUser
import com.kostolany.server.account.application.CurrentAuthUserPort
import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.shared.api.RetryHint
import com.kostolany.server.shared.application.VerifiedIdentity
import com.kostolany.server.shared.infrastructure.AuthProperties
import jakarta.annotation.PreDestroy
import jakarta.servlet.http.HttpServletRequest
import org.springframework.beans.factory.ObjectProvider
import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.core.env.Environment
import org.springframework.http.HttpStatus
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.stereotype.Component
import java.io.ByteArrayOutputStream
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.ByteBuffer
import java.time.Duration
import java.util.UUID
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CompletionStage
import java.util.concurrent.Flow
import java.util.concurrent.TimeUnit

/** 현재 사용자 조회용 공개 프로젝트 키만 받고 실제 비밀값은 문자열 표현에 넣지 않는다. */
@ConfigurationProperties("app.auth-user", ignoreUnknownFields = false)
class CurrentAuthUserProperties(val publishableKey: String = "") {
    /** secret/service-role 키 대신 새 publishable 키 형식의 명시 설정을 요구한다. */
    fun validate() {
        require(publishableKey.matches(Regex("sb_publishable_[A-Za-z0-9_-]{1,512}"))) { "app.auth-user.publishable-key invalid" }
    }
}

/** 현재 요청의 검증된 bearer로 고정 Auth 사용자 경로만 조회한다. */
@Component
class CurrentAuthUserAdapter(
    private val properties: CurrentAuthUserProperties,
    private val auth: AuthProperties,
    environment: Environment,
    private val requests: ObjectProvider<HttpServletRequest>,
) : CurrentAuthUserPort {
    private val mapper = JsonMapper.builder().enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION).enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS).build()
    private val client: HttpClient
    private val endpoint: URI

    /** 잘못된 설정은 시작 시 실패하고 외부 redirect와 임의 사용자 URL을 허용하지 않는다. */
    init {
        properties.validate()
        auth.validate(environment.activeProfiles.any { it in setOf("local", "test") })
        endpoint = URI(auth.issuer.trimEnd('/') + "/user")
        client = HttpClient.newBuilder().connectTimeout(Duration.ofMillis(auth.connectTimeoutMillis)).followRedirects(HttpClient.Redirect.NEVER).build()
    }

    /** 외부 결과의 식별자·형식·인증 실패를 검사하고 원문 토큰과 응답은 보존하지 않는다. */
    override fun current(subject: UUID): CurrentAuthUser {
        check((SecurityContextHolder.getContext().authentication?.principal as? VerifiedIdentity)?.authSubject == subject) { "Verified request identity required" }
        val authorization = requests.getObject().getHeader("Authorization")
        val request = HttpRequest.newBuilder(endpoint).timeout(Duration.ofMillis(auth.readTimeoutMillis)).header("Authorization", authorization).header("apikey", properties.publishableKey).header("Accept", "application/json").GET().build()
        val future = client.sendAsync(request, HttpResponse.BodyHandler { LimitedAuthBody() })
        try {
            val response = future.get(auth.readTimeoutMillis, TimeUnit.MILLISECONDS)
            if (response.statusCode() == 401 || response.statusCode() == 403) throw ApiFailure(HttpStatus.UNAUTHORIZED, "AUTH_INVALID", "인증 정보를 확인해 주세요.", RetryHint.REAUTHENTICATE)
            check(response.statusCode() == 200)
            check(response.headers().firstValue("Content-Type").orElse("").substringBefore(';').trim().equals("application/json", true))
            val user = mapper.readTree(response.body())
            check(user.isObject && user.path("id").isTextual && UUID.fromString(user["id"].textValue()) == subject)
            check(user.path("id").textValue().equals(subject.toString(), true))
            val anonymous = user.get("is_anonymous")
            check(anonymous == null || anonymous.isBoolean)
            if (anonymous?.booleanValue() == true) throw ApiFailure(HttpStatus.UNAUTHORIZED, "AUTH_INVALID", "지원하지 않는 인증 사용자예요.", RetryHint.REAUTHENTICATE)
            val email = user.get("email")
            check(email == null || email.isNull || email.isTextual)
            val metadata = user.get("user_metadata")
            check(metadata == null || metadata.isNull || metadata.isObject)
            val candidates = listOf("full_name", "name").mapNotNull { metadata?.get(it)?.takeIf { node -> node.isTextual }?.textValue() }
            return CurrentAuthUser(email?.takeUnless { it.isNull }?.textValue()?.takeUnless { it.isEmpty() }, candidates)
        } catch (failure: Exception) {
            if (failure is ApiFailure) throw failure
            if (failure is InterruptedException) Thread.currentThread().interrupt()
            throw ApiFailure(HttpStatus.SERVICE_UNAVAILABLE, "AUTH_PROVIDER_UNAVAILABLE", "인증 확인을 일시적으로 진행할 수 없어요.", RetryHint.LATER)
        } finally {
            future.cancel(true)
        }
    }

    /** 앱 종료 뒤 HTTP client의 남은 연결과 실행 자원을 정리한다. */
    @PreDestroy
    fun close() {
        client.shutdownNow()
    }
}

/** 공급자 확장 JSON을 허용하되 메모리와 전체 HTTP 대기 한도를 제한한다. */
private class LimitedAuthBody : HttpResponse.BodySubscriber<ByteArray> {
    private val result = CompletableFuture<ByteArray>()
    private val bytes = ByteArrayOutputStream()
    private lateinit var subscription: Flow.Subscription

    /** 응답 수집 완료와 실패를 HTTP future에 전달한다. */
    override fun getBody(): CompletionStage<ByteArray> = result

    /** 다음 묶음을 하나씩 받아 무제한 buffering을 막는다. */
    override fun onSubscribe(value: Flow.Subscription) {
        subscription = value
        subscription.request(1)
    }

    /** 사용자 응답이 1MiB를 넘으면 즉시 수집을 중단한다. */
    override fun onNext(items: List<ByteBuffer>) {
        if (bytes.size().toLong() + items.sumOf { it.remaining().toLong() } > 1048576) {
            subscription.cancel()
            result.completeExceptionally(IllegalStateException("Auth response size exceeded"))
            return
        }
        items.forEach { buffer ->
            val chunk = ByteArray(buffer.remaining())
            buffer.get(chunk)
            bytes.write(chunk)
        }
        subscription.request(1)
    }

    /** 네트워크 원인을 공개 메시지에 포함하지 않고 상위 adapter로 전달한다. */
    override fun onError(failure: Throwable) {
        result.completeExceptionally(failure)
    }

    /** 완성된 bytes만 파서에 전달한다. */
    override fun onComplete() {
        result.complete(bytes.toByteArray())
    }
}
