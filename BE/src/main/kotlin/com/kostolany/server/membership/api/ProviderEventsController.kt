package com.kostolany.server.membership.api

import com.fasterxml.jackson.core.JacksonException
import com.fasterxml.jackson.core.JsonParser
import com.fasterxml.jackson.databind.DeserializationFeature
import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import com.kostolany.server.membership.application.ProviderEventIngest
import com.kostolany.server.membership.application.ProviderSignal
import com.kostolany.server.membership.application.providerAuthInvalid
import com.kostolany.server.membership.application.providerPayloadInvalid
import com.kostolany.server.shared.api.ApiErrorWriter
import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.shared.api.RequestContextFilter
import jakarta.servlet.http.HttpServletRequest
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.core.annotation.Order
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.config.http.SessionCreationPolicy
import org.springframework.security.web.SecurityFilterChain
import org.springframework.security.web.context.SecurityContextHolderFilter
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RestController
import java.io.IOException
import java.nio.charset.CharacterCodingException
import java.time.Instant
import java.util.Base64

private const val APPLE_EVENTS = "/v1/provider-events/apple/subscriptions"
private const val GOOGLE_EVENTS = "/v1/provider-events/google/subscriptions"
private const val EVENT_BYTES = 2 * 1024 * 1024

/** 영속 접수 뒤에만 반환하는 공급자 전용 응답이다. */
internal data class ProviderReceipt(val received: Boolean = true)

/** 공급자 전용 스키마와 인증을 적용한 뒤에만 접수 서비스를 호출한다. */
@RestController
internal class ProviderEventsController(
    mapper: ObjectMapper,
    private val ingest: ProviderEventIngest,
) {
    private val reader = mapper.readerFor(JsonNode::class.java).with(JsonParser.Feature.STRICT_DUPLICATE_DETECTION).with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)

    /** Apple 서명으로 신원을 검증하고 수신 커밋을 확인한다. */
    @PostMapping(APPLE_EVENTS)
    fun apple(request: HttpServletRequest): ProviderReceipt {
        val raw = readBody(request)
        val signed = raw.path("signedPayload").textValue()?.takeIf { it.isNotEmpty() } ?: providerPayloadInvalid()
        ingest.acceptApple(signed)
        return ProviderReceipt()
    }

    /** Google push 신원을 확인한 뒤 해당 앱의 전달 원본만 접수한다. */
    @PostMapping(GOOGLE_EVENTS)
    fun google(request: HttpServletRequest): ProviderReceipt {
        val subscription = ingest.authenticateGoogle(request.getHeaders("Authorization").toList())
        val envelope = readBody(request)
        if (field(envelope, "subscription", 4096) != subscription) providerAuthInvalid()
        val message = envelope.path("message")
        val id = field(message, "messageId", 255)
        if (message.has("publishTime") && runCatching { Instant.parse(message.path("publishTime").textValue()) }.isFailure) providerPayloadInvalid()
        if (message.has("attributes") && !message.path("attributes").let { it.isObject && it.all(JsonNode::isTextual) }) providerPayloadInvalid()
        val encoded = message.path("data").textValue() ?: providerPayloadInvalid()
        val raw = try {
            val bytes = Base64.getDecoder().decode(encoded)
            if (Base64.getEncoder().encodeToString(bytes) != encoded) providerPayloadInvalid()
            bytes.decodeToString(throwOnInvalidSequence = true)
        } catch (_: IllegalArgumentException) {
            providerPayloadInvalid()
        } catch (_: CharacterCodingException) {
            providerPayloadInvalid()
        }
        val content = parse(raw)
        val app = field(content, "packageName", 255)
        ingest.requireGoogleApp(app)
        field(content, "version", 32)
        val time = content.path("eventTimeMillis").takeIf { it.isTextual || it.isIntegralNumber }?.asText()?.toLongOrNull()
            ?.takeIf { it in 1..253402300799999L }?.let(Instant::ofEpochMilli) ?: providerPayloadInvalid()
        ingest.accept(googleSignal(content, app, id, time, raw))
        return ProviderReceipt()
    }

    /** 공식 변형의 상호 배제를 확인하고 알 수 없는 신호는 검증 대기 구독으로 만들지 않는다. */
    private fun googleSignal(content: JsonNode, app: String, id: String, time: Instant, raw: String): ProviderSignal {
        val tags = listOf("subscriptionNotification", "testNotification", "oneTimeProductNotification", "voidedPurchaseNotification").filter(content::has)
        if (tags.size > 1) providerPayloadInvalid()
        val tag = tags.singleOrNull()
        if (tag == null || content.path("version").textValue() != "1.0") return ProviderSignal("google", app, null, id, "UNKNOWN", time, raw)
        val data = content.path(tag)
        if (!data.isObject) providerPayloadInvalid()
        if (tag == "voidedPurchaseNotification") {
            val token = field(data, "purchaseToken", 4096)
            field(data, "orderId", 255)
            val product = number(data, "productType")
            number(data, "refundType")
            return ProviderSignal("google", app, null, id, "VOIDED_PURCHASE", time, raw, token.takeIf { product == 1 }, ignored = product == 2)
        }
        if (field(data, "version", 32) != "1.0") return ProviderSignal("google", app, null, id, "UNKNOWN_VERSION", time, raw)
        if (tag == "testNotification") return ProviderSignal("google", app, null, id, "TEST", time, raw, ignored = true)
        val code = number(data, "notificationType")
        val token = field(data, "purchaseToken", 4096)
        if (tag == "oneTimeProductNotification") {
            field(data, "sku", 255)
            return ProviderSignal("google", app, null, id, "ONE_TIME_$code", time, raw, ignored = true)
        }
        val known = code in 1..13 || code in 17..22
        return ProviderSignal("google", app, null, id, "SUBSCRIPTION_$code", time, raw, token.takeIf { known })
    }

    /** 전송형 숫자는 추측하거나 범위 초과 값을 축소하지 않는다. */
    private fun number(node: JsonNode, name: String): Int = node.path(name).takeIf { it.isIntegralNumber && it.canConvertToInt() && it.intValue() > 0 }?.intValue() ?: providerPayloadInvalid()

    /** 전달·앱·구독 식별자는 빈 값과 제어 문자를 허용하지 않는다. */
    private fun field(node: JsonNode, name: String, limit: Int): String = node.path(name).textValue()?.takeIf { value ->
        value.length in 1..limit && value.all { it.code in 33..126 }
    } ?: providerPayloadInvalid()

    /** 길이 헤더를 포함해 UTF-8 JSON 본문의 실제 수신 크기를 제한한다. */
    private fun readBody(request: HttpServletRequest): JsonNode {
        if (!request.queryString.isNullOrEmpty()) providerPayloadInvalid()
        val validMedia = runCatching {
            val type = MediaType.parseMediaType(request.contentType.orEmpty())
            type.type == "application" && type.subtype == "json" && (type.charset == null || type.charset == Charsets.UTF_8)
        }.getOrDefault(false)
        if (!validMedia || request.getHeader("Content-Encoding")?.equals("identity", true) == false) {
            throw ApiFailure(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "UNSUPPORTED_MEDIA_TYPE", "UTF-8 JSON 본문이 필요해요.")
        }
        if (request.contentLengthLong > EVENT_BYTES) oversizedProviderBody()
        val bytes = try {
            request.inputStream.readNBytes(EVENT_BYTES + 1)
        } catch (_: IOException) {
            providerPayloadInvalid()
        }
        if (bytes.size > EVENT_BYTES) oversizedProviderBody()
        val body = try {
            bytes.decodeToString(throwOnInvalidSequence = true)
        } catch (_: CharacterCodingException) {
            providerPayloadInvalid()
        }
        return parse(body)
    }

    /** 중복 키·후행 JSON·배열 최상위 입력을 안전한 오류로 변환한다. */
    private fun parse(body: String): JsonNode = try {
        reader.readValue<JsonNode>(body)?.takeIf { it.isObject } ?: providerPayloadInvalid()
    } catch (_: JacksonException) {
        providerPayloadInvalid()
    }
}

/** 앱 Bearer 필터와 분리하고 정확히 두 POST만 자체 공급자 검증 경계로 전달한다. */
@Configuration(proxyBeanMethods = false)
internal class ProviderEventsSecurity {
    /** 등록된 공급자 POST에는 자체 인증 컨트롤러와 공통 요청 식별 로그를 적용한다. */
    @Bean
    @Order(1)
    fun providerSecurity(http: HttpSecurity, errors: ApiErrorWriter): SecurityFilterChain = http
        .securityMatcher { request -> request.method == "POST" && request.servletPath.ifEmpty { request.requestURI } in setOf(APPLE_EVENTS, GOOGLE_EVENTS) }
        .csrf { it.disable() }.sessionManagement { it.sessionCreationPolicy(SessionCreationPolicy.STATELESS) }
        .requestCache { it.disable() }
        .authorizeHttpRequests { it.anyRequest().permitAll() }
        .addFilterBefore(RequestContextFilter(errors), SecurityContextHolderFilter::class.java)
        .build()
}

/** 공통 크기 제한을 넘는 입력은 저장을 시작하기 전에 거절한다. */
private fun oversizedProviderBody(): Nothing = throw ApiFailure(HttpStatus.PAYLOAD_TOO_LARGE, "PAYLOAD_TOO_LARGE", "요청 본문이 너무 커요.")
