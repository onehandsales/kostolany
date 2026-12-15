package com.kostolany.server.membership.infrastructure

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import com.kostolany.server.membership.application.STORE_HTTP_BUDGET_SECONDS
import com.kostolany.server.membership.application.StoreVerificationFailure
import jakarta.annotation.PreDestroy
import org.apache.hc.client5.http.config.RequestConfig
import org.apache.hc.client5.http.impl.classic.HttpClients
import org.apache.hc.core5.http.HttpEntity
import org.apache.hc.core5.util.Timeout
import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.core.env.Environment
import org.springframework.stereotype.Component
import java.net.URI
import java.net.URLEncoder
import java.nio.charset.StandardCharsets.UTF_8
import java.time.Clock
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.ScheduledThreadPoolExecutor
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLException

/** 공급자 접속 자격과 증거 저장 키를 운영 환경에서 별도로 주입한다. */
@ConfigurationProperties("app.membership.verification", ignoreUnknownFields = false)
class VerificationProperties(
    val encryptionKeyId: String? = null,
    val encryptionKeys: Map<String, String> = emptyMap(),
    val identityKey: String? = null,
    val appleRoots: List<String> = emptyList(),
    val appleAppId: Long? = null,
    val appleIssuer: String? = null,
    val appleKeyId: String? = null,
    val applePrivateKey: String? = null,
    val googleAccount: String? = null,
    val googlePrivateKey: String? = null,
    val appleLocalOrigin: String? = null,
    val googleLocalOrigin: String? = null,
)

/** 외부 HTTP 실패에서 응답 본문이나 token을 업무 계층에 공개하지 않는다. */
internal class StoreHttpFailure(val status: Int, val retryAt: java.time.Instant?, val reasons: Set<String>) : RuntimeException("STORE_HTTP_FAILURE")

/** 공급자 HTTP는 지정한 호스트에만 연결하고 재시도와 리디렉션을 자동 실행하지 않는다. */
@Component
internal class StoreProviderHttp(private val mapper: ObjectMapper, private val clock: Clock) : AutoCloseable {
    private val deadlines = ScheduledThreadPoolExecutor(1).apply { removeOnCancelPolicy = true }
    private val client = HttpClients.custom()
        .disableRedirectHandling().disableAutomaticRetries().disableCookieManagement().disableAuthCaching()
        .setDefaultRequestConfig(RequestConfig.custom().setConnectionRequestTimeout(Timeout.ofSeconds(2)).setResponseTimeout(Timeout.ofSeconds(STORE_HTTP_BUDGET_SECONDS)).build())
        .setConnectionManager(
            org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManagerBuilder.create()
                .setDefaultConnectionConfig(org.apache.hc.client5.http.config.ConnectionConfig.custom().setConnectTimeout(Timeout.ofSeconds(3)).setSocketTimeout(Timeout.ofSeconds(STORE_HTTP_BUDGET_SECONDS)).build()).build(),
        )
        .build()

    /** 경로는 어댑터의 고정 규약으로 만들고 응답은 크기를 제한한 JSON으로 읽는다. */
    fun json(origin: String, path: String, bearer: String? = null, form: String? = null, write: Boolean = false, jsonBody: String? = null, maxBytes: Int = 1024 * 1024): JsonNode {
        require(form == null || jsonBody == null)
        require(maxBytes in 1..6 * 1024 * 1024)
        val request = if (form != null || jsonBody != null || write) {
            org.apache.hc.client5.http.classic.methods.HttpPost(URI.create(origin + path)).apply {
                entity = org.apache.hc.core5.http.io.entity.StringEntity(form ?: jsonBody ?: "{}", if (form == null) org.apache.hc.core5.http.ContentType.APPLICATION_JSON else org.apache.hc.core5.http.ContentType.APPLICATION_FORM_URLENCODED)
            }
        } else {
            org.apache.hc.client5.http.classic.methods.HttpGet(URI.create(origin + path))
        }
        request.setHeader("Accept", "application/json")
        if (bearer != null) request.setHeader("Authorization", "Bearer $bearer")
        val cutoff = deadlines.schedule({ request.cancel() }, STORE_HTTP_BUDGET_SECONDS, TimeUnit.SECONDS)
        try {
            val result = client.execute(request) { response ->
                if (response.code !in 200..299) {
                    val reasons = if (response.code == 410) errorReasons(response.entity) else emptySet()
                    throw StoreHttpFailure(response.code, retryAfter(response.getFirstHeader("Retry-After")?.value), reasons)
                }
                if (write) return@execute mapper.createObjectNode()
                val entity = response.entity ?: throw StoreVerificationFailure("PROVIDER_RESPONSE_INVALID")
                if (!entity.contentType.orEmpty().substringBefore(';').trim().equals("application/json", true)) throw StoreVerificationFailure("PROVIDER_RESPONSE_INVALID")
                val bytes = entity.content.use { it.readNBytes(maxBytes + 1) }
                if (bytes.size > maxBytes) throw StoreVerificationFailure("PROVIDER_RESPONSE_INVALID")
                mapper.readTree(bytes)?.takeIf { it.isObject } ?: throw StoreVerificationFailure("PROVIDER_RESPONSE_INVALID")
            }
            if (request.isCancelled) throw StoreVerificationFailure("PROVIDER_UNAVAILABLE")
            return result
        } catch (_: SSLException) {
            throw StoreVerificationFailure("PROVIDER_UNAVAILABLE")
        } catch (_: com.fasterxml.jackson.core.JacksonException) {
            throw StoreVerificationFailure("PROVIDER_RESPONSE_INVALID")
        } catch (_: java.io.IOException) {
            throw StoreVerificationFailure("PROVIDER_UNAVAILABLE")
        } finally {
            cutoff.cancel(false)
        }
    }

    /** 제한된 오류 본문에서 명세의 사유 식별자만 읽고 원문은 버린다. */
    private fun errorReasons(entity: HttpEntity?): Set<String> {
        if (entity == null || !entity.contentType.orEmpty().substringBefore(';').trim().equals("application/json", true)) return emptySet()
        return runCatching {
            val bytes = entity.content.use { it.readNBytes(8193) }
            if (bytes.size > 8192) return emptySet()
            mapper.readTree(bytes).path("error").path("errors").mapNotNull { it.path("reason").textValue()?.takeIf { reason -> reason.matches(Regex("[a-zA-Z0-9_]{1,64}")) } }.toSet()
        }.getOrDefault(emptySet())
    }

    /** 공급자가 제시한 미래 재시도 시각을 업무 재시도에 전달한다. */
    private fun retryAfter(value: String?): java.time.Instant? {
        if (value == null) return null
        return runCatching {
            value.toLongOrNull()?.takeIf { it >= 0 }?.let(clock.instant()::plusSeconds)
                ?: ZonedDateTime.parse(value, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant()
        }.getOrNull()
    }

    /** 애플리케이션 종료 시 전체 호출 제한과 공급자 연결을 함께 닫는다. */
    @PreDestroy
    override fun close() {
        deadlines.shutdownNow()
        client.close()
    }
}

/** 시험용 공급자 원점은 숫자 루프백과 명시된 HTTP 포트만 허용한다. */
internal fun localStoreOrigin(value: String, environment: Environment): String {
    if (environment.activeProfiles.none { it in setOf("local", "test") }) throw StoreVerificationFailure("PROVIDER_NOT_CONFIGURED")
    val uri = runCatching { URI(value) }.getOrElse { throw StoreVerificationFailure("PROVIDER_NOT_CONFIGURED") }
    if (uri.scheme != "http" || uri.host != "127.0.0.1" || uri.port !in 1..65535 || uri.authority != "127.0.0.1:${uri.port}" || uri.rawPath.isNotEmpty() || uri.rawQuery != null || uri.rawFragment != null) {
        throw StoreVerificationFailure("PROVIDER_NOT_CONFIGURED")
    }
    return uri.toASCIIString()
}

/** 토큰의 경로 구분 문자와 dot segment를 인코딩하여 같은 공급자 메서드에만 전달한다. */
internal fun storeSegment(value: String): String = URLEncoder.encode(value, UTF_8).replace("+", "%20").replace(".", "%2E")

/** 공급자의 검증 응답에서 필수 ASCII 식별자를 제한하여 읽는다. */
internal fun storeIdentifier(value: String?, limit: Int = 255): String = value?.takeIf { it.length in 1..limit && it.all { ch -> ch.code in 33..126 } }
    ?: throw StoreVerificationFailure("PROVIDER_RESPONSE_INVALID")
