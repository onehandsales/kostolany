package com.kostolany.server.assets.infrastructure

import com.fasterxml.jackson.core.JacksonException
import com.fasterxml.jackson.core.StreamReadFeature
import com.fasterxml.jackson.databind.DeserializationFeature
import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.json.JsonMapper
import com.kostolany.server.assets.application.AssetAttribution
import com.kostolany.server.assets.application.UnsplashPhoto
import com.kostolany.server.assets.application.UnsplashPhotoPage
import com.kostolany.server.assets.application.UnsplashPhotos
import com.kostolany.server.assets.application.imageProviderRateLimited
import com.kostolany.server.assets.application.invalidImageProviderResponse
import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.shared.api.RetryHint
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
import java.net.URLDecoder
import java.net.URLEncoder
import java.net.http.HttpClient
import java.net.http.HttpHeaders
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Clock
import java.time.Duration
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

/** 공급자 접근 키와 시간 한도를 환경에서 받아 비밀을 문자열 표현에 넣지 않는다. */
@ConfigurationProperties("app.unsplash", ignoreUnknownFields = false)
class UnsplashProperties(
    val accessKey: String = "",
    val origin: String = "https://api.unsplash.com",
    val connectTimeoutMillis: Long = 3000,
    val requestTimeoutMillis: Long = 10000,
)

/** 고정 Unsplash 목록과 검색에만 접속하고 응답을 선택 가능한 공개 필드로 투영한다. */
@Component
class UnsplashPhotosAdapter(private val properties: UnsplashProperties, environment: Environment, private val clock: Clock) : UnsplashPhotos {
    private val mapper = JsonMapper.builder().enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION).enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS).build()
    private val origin = runCatching { URI(properties.origin) }.getOrNull()
    private val client: HttpClient

    /** 운영 원격 주소를 고정하고 시험 프로필에서만 임시 loopback HTTP를 허용한다. */
    init {
        require(origin != null && (properties.origin == "https://api.unsplash.com" || (environment.matchesProfiles("test") && fixtureOrigin(origin)))) { "app.unsplash.origin invalid" }
        require(properties.accessKey.isEmpty() || properties.accessKey.matches(Regex("[A-Za-z0-9_-]{1,512}"))) { "app.unsplash.access-key invalid" }
        require(properties.connectTimeoutMillis in 1..10000 && properties.requestTimeoutMillis in 1..30000) { "app.unsplash timeout invalid" }
        client = HttpClient.newBuilder().connectTimeout(Duration.ofMillis(properties.connectTimeoutMillis)).followRedirects(HttpClient.Redirect.NEVER).build()
    }

    /** 목록 배열 또는 검색 봉투를 검증하며 공급자 순서와 페이지 신호를 보존한다. */
    override fun page(query: String, number: Int, limit: Int): UnsplashPhotoPage {
        if (properties.accessKey.isEmpty()) throw ApiFailure(HttpStatus.SERVICE_UNAVAILABLE, "PROVIDER_NOT_CONFIGURED", "사진 검색을 아직 사용할 수 없어요.", RetryHint.LATER)
        val path = if (query.isEmpty()) "/photos?page=$number&per_page=$limit" else "/search/photos?page=$number&per_page=$limit&query=${URLEncoder.encode(query, Charsets.UTF_8)}"
        val request = HttpRequest.newBuilder(checkNotNull(origin).resolve(path)).timeout(Duration.ofMillis(properties.requestTimeoutMillis))
            .header("Authorization", "Client-ID ${properties.accessKey}").header("Accept-Version", "v1").header("Accept", "application/json").GET().build()
        val response = receive(request)
        val status = response.statusCode()
        if (!isJsonResponse(status, response.headers())) {
            try {
                response.body().close()
            } catch (_: IOException) {
                // 전송 정리 실패와 별개로 수신한 응답 헤더를 적용한다.
            }
            if (status == 429) imageProviderRateLimited(retryAfter(response) ?: 3600)
            if (status in 500..599 || status in setOf(401, 403)) unavailable(retryAfter(response))
            invalidImageProviderResponse()
        }
        val body = try {
            response.body().use { mapper.readTree(it) } ?: invalidImageProviderResponse()
        } catch (_: JacksonException) {
            invalidImageProviderResponse()
        }
        val matches = if (query.isEmpty()) body else body.path("results")
        if (!matches.isArray || matches.size() > limit) invalidImageProviderResponse()
        val next = if (query.isEmpty()) {
            response.headers().allValues("Link").any(::containsNextLink)
        } else {
            val totalPages = body.path("total_pages")
            if (!totalPages.isIntegralNumber || !totalPages.canConvertToInt() || totalPages.intValue() < 0) invalidImageProviderResponse()
            number < totalPages.intValue()
        }
        return UnsplashPhotoPage(matches.map(::photo), next)
    }

    /** 성공 JSON만 바이트와 시간으로 제한해 모으고 나머지 응답은 헤더부터 반환한다. */
    private fun receive(request: HttpRequest): HttpResponse<InputStream> {
        val future = client.sendAsync(request) { info ->
            if (isJsonResponse(info.statusCode(), info.headers())) {
                HttpResponse.BodySubscribers.mapping(LimitedHttpBody(1048576), ::ByteArrayInputStream)
            } else {
                HttpResponse.BodySubscribers.ofInputStream()
            }
        }
        return try {
            future.get(properties.requestTimeoutMillis, TimeUnit.MILLISECONDS)
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
            unavailable(null)
        } catch (_: TimeoutException) {
            unavailable(null)
        } catch (failure: ExecutionException) {
            if (generateSequence(failure.cause) { it.cause }.any { it is HttpBodyLimitExceeded }) invalidImageProviderResponse()
            unavailable(null)
        } finally {
            future.cancel(true)
        }
    }

    /** 후보 본문을 읽을 수 있는 성공 상태와 JSON 미디어 타입을 확인한다. */
    private fun isJsonResponse(status: Int, headers: HttpHeaders): Boolean = status == 200 &&
        headers.firstValue("Content-Type").orElse("").substringBefore(';').trim().equals("application/json", true)

    /** 인용된 매개변수를 구별하고 현재 응답 문맥에 속한 next 관계만 읽는다. */
    private fun containsNextLink(header: String): Boolean = link.findAll(header).any { entry ->
        val parameters = linkParameter.findAll(entry.groupValues[1]).toList()
        if (parameters.any { it.groupValues[1].equals("anchor", ignoreCase = true) }) return@any false
        val relation = parameters.firstOrNull { it.groupValues[1].equals("rel", ignoreCase = true) } ?: return@any false
        val value = unquoteLinkEscape.replace(relation.groupValues[2].removeSurrounding("\"")) { it.groupValues[1] }
        value.split(' ').any { it.equals("next", ignoreCase = true) }
    }

    /** 후보 식별자와 치수 및 표시·사용 주소가 같은 사진에 속하는지 확인한다. */
    private fun photo(node: JsonNode): UnsplashPhoto {
        val id = node.path("id").requiredText(128)
        if (!photoId.matches(id)) invalidImageProviderResponse()
        val preview = node.path("urls").path("small").requiredText(4096)
        val profile = node.path("user").path("links").path("html").requiredText(4096)
        val location = node.path("links").path("download_location").requiredText(4096)
        val name = node.path("user").path("name").requiredText(512)
        val imageUri = https(preview, setOf("images.unsplash.com", "plus.unsplash.com"))
        if (imageUri.rawPath.length <= 1) invalidImageProviderResponse()
        val download = https(location, setOf("api.unsplash.com"))
        if (download.rawPath != "/photos/$id/download") invalidImageProviderResponse()
        val attribution = AssetAttribution(name, referral(https(profile, setOf("unsplash.com"))), "Unsplash", "https://unsplash.com/?$referralQuery")
        val description = node.path("description").optionalText(4096) ?: node.path("alt_description").optionalText(4096).orEmpty()
        return UnsplashPhoto(id, preview, node.path("width").positive(), node.path("height").positive(), description, name, attribution, location)
    }

    /** 공식 HTTPS 호스트의 자원 주소만 허용하며 인증 정보와 비표준 포트는 거절한다. */
    private fun https(value: String, hosts: Set<String>): URI {
        val uri = try {
            URI(value)
        } catch (_: URISyntaxException) {
            invalidImageProviderResponse()
        }
        if (uri.toASCIIString() != value || uri.scheme != "https" || uri.host?.lowercase() !in hosts || uri.rawUserInfo != null || uri.port !in setOf(-1, 443) || uri.rawFragment != null) invalidImageProviderResponse()
        return uri
    }

    /** 사진가 링크의 기존 쿼리를 유지하며 앱 출처 표식을 한 번씩 적용한다. */
    private fun referral(uri: URI): String {
        if (uri.rawPath.length <= 1) invalidImageProviderResponse()
        val parts = uri.rawQuery.orEmpty().split('&').filter { part ->
            part.isNotEmpty() && URLDecoder.decode(part.substringBefore('='), Charsets.UTF_8) !in setOf("utm_source", "utm_medium")
        }
        return (uri.toString().substringBefore('?') + "?" + (parts + referralQuery).joinToString("&")).also {
            if (it.length > 4096) invalidImageProviderResponse()
        }
    }

    /** 성공 응답의 필수 문자열을 길이와 유니코드 형식에 맞춰 읽는다. */
    private fun JsonNode.requiredText(maximum: Int): String = optionalText(maximum)?.takeIf { it.isNotBlank() } ?: invalidImageProviderResponse()

    /** 문서화된 nullable 설명을 허용하되 잘못된 타입과 길이를 빈값으로 숨기지 않는다. */
    private fun JsonNode.optionalText(maximum: Int): String? {
        if (isMissingNode || isNull) return null
        val value = textValue() ?: invalidImageProviderResponse()
        if (value.codePointCount(0, value.length) > maximum || value.codePoints().anyMatch { it == 0 || it in 0xD800..0xDFFF }) invalidImageProviderResponse()
        return value
    }

    /** 치수는 JSON 정수로 읽으며 부동소수 변환과 안전 정수 상한 위반을 막는다. */
    private fun JsonNode.positive(): Long {
        if (!isIntegralNumber || !canConvertToLong() || longValue() !in 1..9007199254740991L) invalidImageProviderResponse()
        return longValue()
    }

    /** 공급자의 유효한 초 또는 HTTP-date를 지연 하한을 보존하는 정수 초로 변환한다. */
    private fun retryAfter(response: HttpResponse<InputStream>): Long? {
        val value = response.headers().allValues("Retry-After").singleOrNull()?.trim() ?: return null
        if (value.isNotEmpty() && value.all { it in '0'..'9' }) return value.toLongOrNull()?.coerceAtLeast(1)
        return try {
            val time = ZonedDateTime.parse(value, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant()
            val wait = Duration.between(clock.instant(), time)
            (wait.seconds + if (wait.nano > 0) 1 else 0).coerceAtLeast(1)
        } catch (_: DateTimeParseException) {
            null
        }
    }

    /** 검색의 일시 장애에는 재시도 안내만 반환하고 외부 메시지는 노출하지 않는다. */
    private fun unavailable(seconds: Long?): Nothing = throw ApiFailure(HttpStatus.SERVICE_UNAVAILABLE, "PROVIDER_UNAVAILABLE", "사진 검색을 일시적으로 사용할 수 없어요.", RetryHint.LATER, retryAfterSeconds = seconds)

    /** 로컬 시험 대역에는 가변 loopback 포트만 허용한다. */
    private fun fixtureOrigin(uri: URI): Boolean = uri.scheme == "http" && uri.host == "127.0.0.1" && uri.port in 1..65535 &&
        uri.rawPath.isEmpty() && uri.rawUserInfo == null && uri.rawQuery == null && uri.rawFragment == null

    /** 애플리케이션을 종료할 때 공급자 연결과 클라이언트 실행 자원도 정리한다. */
    @PreDestroy
    fun close() {
        client.shutdownNow()
    }

    private val photoId = Regex("[A-Za-z0-9_-]{1,128}")
    private val referralQuery = "utm_source=kostolany&utm_medium=referral"
    private val quotedLinkValue = """"(?:[^"\\]++|\\.)*+""""
    private val link = Regex("""<[^<>]*>((?:[^<,"]++|$quotedLinkValue)*+)""")
    private val linkParameter = Regex(""";\s*([^\s;=]+)\s*(?:=\s*($quotedLinkValue|[^;\s]+))?""")
    private val unquoteLinkEscape = Regex("""\\(.)""")
}
