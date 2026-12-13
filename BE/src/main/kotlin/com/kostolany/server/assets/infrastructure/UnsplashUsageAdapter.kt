package com.kostolany.server.assets.infrastructure

import com.kostolany.server.assets.application.UnsplashUsageClaim
import com.kostolany.server.assets.application.UnsplashUsageResult
import com.kostolany.server.assets.application.UnsplashUsageTransport
import com.kostolany.server.assets.application.unsplashHttpsAddress
import jakarta.annotation.PreDestroy
import org.apache.hc.client5.http.ConnectTimeoutException
import org.apache.hc.client5.http.classic.methods.HttpGet
import org.apache.hc.client5.http.config.ConnectionConfig
import org.apache.hc.client5.http.config.RequestConfig
import org.apache.hc.client5.http.impl.classic.HttpClients
import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManagerBuilder
import org.apache.hc.core5.io.CloseMode
import org.apache.hc.core5.io.ModalCloseable
import org.apache.hc.core5.util.Timeout
import org.springframework.core.env.Environment
import org.springframework.stereotype.Component
import java.io.IOException
import java.net.ConnectException
import java.net.UnknownHostException
import java.time.Clock
import java.util.concurrent.ScheduledThreadPoolExecutor
import java.util.concurrent.TimeUnit

/** 공급자 집계에 영향을 주는 GET을 자동 재시도가 없는 전용 연결로 전송한다. */
@Component
internal class UnsplashUsageAdapter(private val properties: UnsplashProperties, environment: Environment, private val clock: Clock) : UnsplashUsageTransport {
    private val origin = properties.validatedOrigin(environment)
    private val budget = minOf(10000L, properties.requestTimeoutMillis)
    private val deadlines = ScheduledThreadPoolExecutor(1).apply { removeOnCancelPolicy = true }
    private val client = HttpClients.custom()
        .setConnectionManager(
            PoolingHttpClientConnectionManagerBuilder.create()
                .setDefaultConnectionConfig(ConnectionConfig.custom().setConnectTimeout(Timeout.ofMilliseconds(minOf(budget, properties.connectTimeoutMillis))).build())
                .build(),
        )
        .setDefaultRequestConfig(
            RequestConfig.custom().setAuthenticationEnabled(false)
                .setConnectionRequestTimeout(Timeout.ofMilliseconds(budget)).setResponseTimeout(Timeout.ofMilliseconds(budget)).build(),
        )
        .disableAutomaticRetries().disableRedirectHandling().disableCookieManagement().disableAuthCaching()
        .disableContentCompression().build()
    override val configured: Boolean = properties.accessKey.isNotEmpty()

    /** 선택의 동일 식별자와 원본 쿼리를 확인하고 응답 헤더만 사용한다. */
    override fun send(claim: UnsplashUsageClaim): UnsplashUsageResult {
        val id = claim.providerId
        val location = claim.location?.let { unsplashHttpsAddress(it, setOf("api.unsplash.com")) }
        if (id != claim.selectedId || !id.matches(Regex("[A-Za-z0-9_-]{1,128}")) || location?.rawPath != "/photos/$id/download") {
            return UnsplashUsageResult.Blocked("EVENT_LOCATION_INVALID")
        }
        val target = location.rawPath + (location.rawQuery?.let { "?$it" } ?: "")
        val request = HttpGet(origin.resolve(target))
        request.setHeader("Authorization", "Client-ID ${properties.accessKey}")
        request.setHeader("Accept-Version", "v1")
        request.setHeader("Cache-Control", "no-store, no-cache")
        val cutoff = deadlines.schedule({ request.cancel() }, budget, TimeUnit.MILLISECONDS)
        return try {
            val response = client.executeOpen(null, request, null)
            try {
                when (response.code) {
                    200 -> UnsplashUsageResult.Accepted
                    429 -> UnsplashUsageResult.Blocked(
                        "EVENT_RATE_LIMITED",
                        providerRetryAfter(response.getHeaders("Retry-After").map { it.value }, clock.instant()) ?: 3600,
                    )
                    in 400..499 -> UnsplashUsageResult.Blocked("EVENT_PROVIDER_REJECTED")
                    else -> UnsplashUsageResult.Unknown("EVENT_RESPONSE_UNKNOWN")
                }
            } finally {
                try {
                    if (response is ModalCloseable) response.close(CloseMode.IMMEDIATE) else response.close()
                } catch (_: IOException) {
                    // 확인된 최종 헤더는 연결을 닫는 과정의 오류와 무관하다.
                }
            }
        } catch (_: UnknownHostException) {
            UnsplashUsageResult.NotSent
        } catch (_: ConnectException) {
            UnsplashUsageResult.NotSent
        } catch (_: ConnectTimeoutException) {
            UnsplashUsageResult.NotSent
        } catch (_: IOException) {
            // TLS 예외를 포함해 요청 쓰기 전인지 입증할 수 없는 전송 오류다.
            UnsplashUsageResult.Unknown("EVENT_TRANSMISSION_UNKNOWN")
        } finally {
            cutoff.cancel(false)
        }
    }

    /** 앱 종료 시 제한 시간과 공급자 연결 자원을 닫는다. */
    @PreDestroy
    fun close() {
        deadlines.shutdownNow()
        client.close(CloseMode.IMMEDIATE)
    }
}
