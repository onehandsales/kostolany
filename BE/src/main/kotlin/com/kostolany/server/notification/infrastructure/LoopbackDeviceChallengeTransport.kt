package com.kostolany.server.notification.infrastructure

import com.fasterxml.jackson.databind.ObjectMapper
import com.kostolany.server.notification.application.DeviceChallengeMessage
import com.kostolany.server.notification.application.DeviceChallengeSendResult
import com.kostolany.server.notification.application.DeviceChallengeTransport
import jakarta.annotation.PreDestroy
import org.apache.hc.client5.http.classic.methods.HttpPost
import org.apache.hc.client5.http.config.ConnectionConfig
import org.apache.hc.client5.http.config.RequestConfig
import org.apache.hc.client5.http.impl.classic.HttpClients
import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManagerBuilder
import org.apache.hc.core5.http.ContentType
import org.apache.hc.core5.http.io.entity.ByteArrayEntity
import org.apache.hc.core5.io.CloseMode
import org.apache.hc.core5.io.ModalCloseable
import org.apache.hc.core5.util.Timeout
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.context.annotation.Profile
import org.springframework.stereotype.Component
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.URI
import java.time.Clock
import java.time.Duration
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.ScheduledThreadPoolExecutor
import java.util.concurrent.TimeUnit

/** Expo 형태의 합성 데이터 메시지를 통제된 로컬 HTTP 대역에만 보낸다. */
@Component
@Profile("local", "test")
@ConditionalOnProperty(prefix = "app.notification-device", name = ["local-challenge-endpoint"])
internal class LoopbackDeviceChallengeTransport(settings: NotificationDeviceProperties, private val mapper: ObjectMapper, private val clock: Clock) : DeviceChallengeTransport {
    private val endpoint = runCatching { URI.create(settings.localChallengeEndpoint.orEmpty()) }.getOrNull()
        ?.takeIf {
            it.scheme == "http" && it.host == "127.0.0.1" && it.port in 1..65535 && it.rawAuthority == "127.0.0.1:${it.port}" &&
                it.rawPath == "/--/api/v2/push/send" && it.rawQuery == null && it.rawFragment == null
        }
        ?: error("Local challenge endpoint configuration invalid")
    private val budget = Timeout.ofSeconds(5)
    private val deadlines = ScheduledThreadPoolExecutor(1).apply { removeOnCancelPolicy = true }
    private val client = HttpClients.custom()
        .setConnectionManager(
            PoolingHttpClientConnectionManagerBuilder.create()
                .setDefaultConnectionConfig(ConnectionConfig.custom().setConnectTimeout(Timeout.ofSeconds(2)).build())
                .build(),
        )
        .setDefaultRequestConfig(
            RequestConfig.custom().setAuthenticationEnabled(false).setConnectionRequestTimeout(budget).setResponseTimeout(budget).build(),
        )
        .disableAutomaticRetries().disableRedirectHandling().disableCookieManagement().disableAuthCaching()
        .disableContentCompression().build()

    /** 데이터 내용·응답 크기·전체 요청 시간을 제한하고 비밀 없는 결과만 반환한다. */
    override fun send(message: DeviceChallengeMessage): DeviceChallengeSendResult {
        val ttl = minOf(message.ttl, Duration.between(clock.instant(), message.expiresAt).seconds)
        if (ttl < 1) return DeviceChallengeSendResult(false, false, "CHALLENGE_EXPIRED")
        val payload = mutableMapOf<String, Any>(
            "to" to message.token,
            "ttl" to ttl,
            "data" to mapOf("installationId" to message.installationId, "challengeId" to message.challengeId, "registrationGeneration" to message.generation, "nonce" to message.nonce),
        )
        if (message.platform == "ios") payload["contentAvailable"] = true
        val request = HttpPost(endpoint)
        request.entity = ByteArrayEntity(mapper.writeValueAsBytes(payload), ContentType.APPLICATION_JSON)
        val cutoff = deadlines.schedule({ request.cancel() }, budget.toMilliseconds(), TimeUnit.MILLISECONDS)
        return try {
            val response = client.executeOpen(null, request, null)
            try {
                val status = response.code
                if (status != 200) {
                    val retry = status == 429 || status == 408 || status in 500..599
                    DeviceChallengeSendResult(false, retry, "CHALLENGE_HTTP_$status", retryAfter(response.getFirstHeader("Retry-After")?.value))
                } else if (!response.getFirstHeader("Content-Type")?.value.orEmpty().substringBefore(';').trim().equals("application/json", ignoreCase = true)) {
                    DeviceChallengeSendResult(false, true, "CHALLENGE_RESPONSE_INVALID")
                } else {
                    val body = response.entity?.content?.readNBytes(8193)
                    if (body == null || body.size > 8192) DeviceChallengeSendResult(false, true, "CHALLENGE_RESPONSE_INVALID") else ticket(body)
                }
            } finally {
                try {
                    if (response is ModalCloseable) response.close(CloseMode.IMMEDIATE) else response.close()
                } catch (_: IOException) {
                    // 응답 헤더의 결과가 연결 정리 오류로 바뀌지 않게 한다.
                }
            }
        } catch (_: SocketTimeoutException) {
            DeviceChallengeSendResult(false, true, "CHALLENGE_TIMEOUT")
        } catch (_: IOException) {
            DeviceChallengeSendResult(false, true, if (request.isCancelled) "CHALLENGE_TIMEOUT" else "CHALLENGE_PROVIDER_UNAVAILABLE")
        } finally {
            cutoff.cancel(false)
        }
    }

    /** 정상 ticket의 접수 상태와 서버가 재시도할 공급자 오류를 구분한다. */
    private fun ticket(body: ByteArray): DeviceChallengeSendResult {
        val item = runCatching {
            val root = mapper.readTree(body)
            if (root.path("errors").size() > 0) return@runCatching null
            val data = root.path("data")
            if (data.isArray) data.singleOrNull() else data
        }.getOrNull()
        return when {
            item?.path("status")?.textValue() == "ok" && (item.path("id").textValue()?.length ?: 0) in 1..255 -> DeviceChallengeSendResult(true, false)
            item?.path("status")?.textValue() == "error" -> {
                val retry = item.path("details").path("error").textValue() == "MessageRateExceeded"
                DeviceChallengeSendResult(false, retry, if (retry) "CHALLENGE_RATE_LIMITED" else "CHALLENGE_TICKET_REJECTED")
            }
            else -> DeviceChallengeSendResult(false, true, "CHALLENGE_RESPONSE_INVALID")
        }
    }

    /** Retry-After의 초 또는 HTTP 날짜를 해석하고 원문은 버린다. */
    private fun retryAfter(value: String?): java.time.Instant? = value?.let {
        runCatching { it.toLongOrNull()?.takeIf { count -> count >= 0 }?.let(clock.instant()::plusSeconds) ?: ZonedDateTime.parse(it, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant() }.getOrNull()
    }

    /** Spring 종료에서 대역 HTTP 연결과 작업자를 정리한다. */
    @PreDestroy
    fun close() {
        deadlines.shutdownNow()
        client.close(CloseMode.IMMEDIATE)
    }
}
