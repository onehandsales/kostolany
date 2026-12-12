package com.kostolany.server.assets.infrastructure

import com.fasterxml.jackson.core.JacksonException
import com.fasterxml.jackson.core.StreamReadFeature
import com.fasterxml.jackson.databind.DeserializationFeature
import com.fasterxml.jackson.databind.json.JsonMapper
import com.kostolany.server.assets.application.StorageUploadSigner
import com.kostolany.server.assets.application.preparationProviderFailure
import com.kostolany.server.shared.infrastructure.HttpBodyLimitExceeded
import com.kostolany.server.shared.infrastructure.LimitedHttpBody
import jakarta.annotation.PreDestroy
import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.core.env.Environment
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Component
import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.InputStream
import java.net.URI
import java.net.URISyntaxException
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Clock
import java.time.Duration
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

/** 준비 서버에만 주입하는 Storage 프로젝트 위치와 발급 자격을 보관한다. */
@ConfigurationProperties("app.storage-signing", ignoreUnknownFields = false)
class StorageSigningProperties(val origin: String = "", val apiKey: String = "", val bucket: String = "private-staging")

/** 고정 Storage 경로에 덮어쓰기를 금지한 업로드 서명만 요청한다. */
@Component
class StorageUploadAdapter(private val settings: StorageSigningProperties, environment: Environment, private val clock: Clock) : StorageUploadSigner {
    private val origin = settings.origin.takeIf(String::isNotEmpty)?.let { runCatching { URI(it) }.getOrNull() }
    private val bucketName = Regex("[A-Za-z0-9][A-Za-z0-9_-]{0,127}")
    private val stagingPath = Regex("staging/[0-9a-f-]{36}/source")
    private val legacyKey = Regex("[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+")
    private val secretKey = Regex("sb_secret_[A-Za-z0-9_-]+")
    private val opaqueToken = Regex("[A-Za-z0-9_.-]{1,8192}")
    private val mapper = JsonMapper.builder().enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION).enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS).build()
    private val client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).followRedirects(HttpClient.Redirect.NEVER).build()

    override val bucket: String = settings.bucket

    /** 프로젝트 원점과 테스트용 loopback만 허용하고 설정 오류에 원문을 포함하지 않는다. */
    init {
        require(settings.origin.isEmpty() || (origin != null && validOrigin(origin, environment.matchesProfiles("test")))) { "app.storage-signing.origin invalid" }
        require(bucketName.matches(bucket)) { "app.storage-signing.bucket invalid" }
        require(settings.apiKey.isEmpty() || (settings.apiKey.length <= 4096 && (secretKey.matches(settings.apiKey) || legacyKey.matches(settings.apiKey)))) { "app.storage-signing.api-key invalid" }
    }

    /** 서버가 예약한 버킷과 경로에서만 토큰을 추출하며 응답 URL을 따라가지 않는다. */
    override fun sign(bucket: String, path: String, budget: Duration): String {
        val endpoint = origin
        if (endpoint == null || settings.apiKey.isEmpty() || bucket != this.bucket) {
            preparationProviderFailure(HttpStatus.SERVICE_UNAVAILABLE, "PROVIDER_NOT_CONFIGURED")
        }
        check(stagingPath.matches(path))
        val relative = "/object/upload/sign/$bucket/$path"
        val builder = HttpRequest.newBuilder(endpoint.resolve("/storage/v1$relative")).timeout(budget)
            .header("apikey", settings.apiKey).header("x-upsert", "false")
            .header("Content-Type", "application/json").header("Accept", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString("{}"))
        if (legacyKey.matches(settings.apiKey)) builder.header("Authorization", "Bearer ${settings.apiKey}")
        val response = receive(builder.build(), budget)
        if (response.statusCode() != 200 || !json(response.headers().firstValue("Content-Type").orElse(""))) {
            try {
                response.body().close()
            } catch (_: IOException) {
                // 본문 정리와 이미 받은 상태의 오류 분류는 독립적으로 처리한다.
            }
            val status = response.statusCode()
            if (status in 400..599) {
                val retryAfter = providerRetryAfter(response.headers(), clock.instant())
                preparationProviderFailure(HttpStatus.SERVICE_UNAVAILABLE, "PROVIDER_UNAVAILABLE", retryAfter)
            }
            invalid()
        }
        val document = try {
            response.body().use { mapper.readTree(it) } ?: invalid()
        } catch (_: JacksonException) {
            invalid()
        }
        val address = document.path("url").textValue() ?: invalid()
        val signed = try {
            URI(address)
        } catch (_: URISyntaxException) {
            invalid()
        }
        if (signed.isAbsolute || signed.rawAuthority != null || signed.rawPath != relative || signed.rawFragment != null) invalid()
        val query = signed.rawQuery ?: invalid()
        if (!query.startsWith("token=")) invalid()
        val token = query.removePrefix("token=")
        if (!opaqueToken.matches(token)) invalid()
        if (document.has("token") && document.path("token").textValue() != token) invalid()
        return token
    }

    /** 성공 JSON만 제한된 크기로 모으며 오류 응답은 헤더부터 반환한다. */
    private fun receive(request: HttpRequest, budget: Duration): HttpResponse<InputStream> {
        val future = client.sendAsync(request) { info ->
            if (info.statusCode() == 200 && json(info.headers().firstValue("Content-Type").orElse(""))) {
                HttpResponse.BodySubscribers.mapping(LimitedHttpBody(32768), ::ByteArrayInputStream)
            } else {
                HttpResponse.BodySubscribers.ofInputStream()
            }
        }
        return try {
            future.get(budget.toNanos(), TimeUnit.NANOSECONDS)
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
            preparationProviderFailure(HttpStatus.SERVICE_UNAVAILABLE, "PROVIDER_UNAVAILABLE")
        } catch (_: TimeoutException) {
            preparationProviderFailure(HttpStatus.SERVICE_UNAVAILABLE, "PROVIDER_UNAVAILABLE")
        } catch (failure: ExecutionException) {
            if (generateSequence(failure.cause) { it.cause }.any { it is HttpBodyLimitExceeded }) invalid()
            preparationProviderFailure(HttpStatus.SERVICE_UNAVAILABLE, "PROVIDER_UNAVAILABLE")
        } finally {
            future.cancel(true)
        }
    }

    /** 본문 해석을 성공 JSON 미디어 타입에 한정한다. */
    private fun json(mediaType: String): Boolean = mediaType.substringBefore(';').trim().equals("application/json", ignoreCase = true)

    /** 호스트에서 경로·자격 증명·우회 포트를 받아들이지 않는다. */
    private fun validOrigin(uri: URI, testing: Boolean): Boolean {
        if (uri.rawUserInfo != null || uri.rawPath != "" || uri.rawQuery != null || uri.rawFragment != null) return false
        if (uri.scheme == "https" && uri.host?.matches(Regex("[a-z0-9]+\\.supabase\\.co")) == true && uri.port == -1) return true
        return testing && uri.scheme == "http" && uri.host == "127.0.0.1" && uri.port in 1..65535
    }

    /** 외부의 잘못된 본문과 URL 원문을 노출하지 않는다. */
    private fun invalid(): Nothing = preparationProviderFailure(HttpStatus.BAD_GATEWAY, "PROVIDER_RESPONSE_INVALID")

    /** 서버가 끝날 때 Storage 연결과 HTTP 자원을 닫는다. */
    @PreDestroy
    fun close() {
        client.shutdownNow()
    }
}
