package com.kostolany.server.assets.infrastructure

import com.fasterxml.jackson.core.JacksonException
import com.fasterxml.jackson.core.StreamReadFeature
import com.fasterxml.jackson.databind.DeserializationFeature
import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.json.JsonMapper
import com.kostolany.server.assets.application.AssetReadCapability
import com.kostolany.server.assets.application.AssetReadSigner
import com.kostolany.server.assets.application.FinalPhoto
import com.kostolany.server.assets.application.LOCAL_PHOTO_BYTES
import com.kostolany.server.assets.application.LocalPhotoFailure
import com.kostolany.server.assets.application.LocalPhotoStorage
import com.kostolany.server.assets.application.PhotoObject
import com.kostolany.server.assets.application.StorageUploadSigner
import com.kostolany.server.assets.application.assetReadProviderFailure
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
import java.time.Instant
import java.util.Base64
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import java.util.concurrent.atomic.AtomicInteger

/** 준비 서버에만 주입하는 Storage 프로젝트 위치와 발급 자격을 보관한다. */
@ConfigurationProperties("app.storage-signing", ignoreUnknownFields = false)
class StorageSigningProperties(val origin: String = "", val apiKey: String = "", val bucket: String = "private-staging", val finalBucket: String = "private-final")

/** 고정 Storage 경로의 서명과 검증 worker의 파일 읽기 및 쓰기를 수행한다. */
@Component
internal class StorageUploadAdapter(private val settings: StorageSigningProperties, environment: Environment, private val clock: Clock) :
    StorageUploadSigner,
    AssetReadSigner,
    LocalPhotoStorage {
    private val origin = settings.origin.takeIf(String::isNotEmpty)?.let { runCatching { URI(it) }.getOrNull() }
    private val bucketName = Regex("[A-Za-z0-9][A-Za-z0-9_-]{0,127}")
    private val stagingPath = Regex("staging/[0-9a-f-]{36}/source")
    private val finalPath = Regex("final/[0-9a-f-]{36}/1/[0-9a-f]{64}\\.(jpg|png|webp)")
    private val legacyKey = Regex("[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+")
    private val secretKey = Regex("sb_secret_[A-Za-z0-9_-]+")
    private val opaqueToken = Regex("[A-Za-z0-9_.-]{1,8192}")
    private val readTtl = 60L
    private val mapper = JsonMapper.builder().enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION).enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS).build()
    private val client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).followRedirects(HttpClient.Redirect.NEVER).build()

    override val bucket: String = settings.bucket
    override val finalBucket: String = settings.finalBucket
    override val configured: Boolean = origin != null && settings.apiKey.isNotEmpty()

    /** 프로젝트 원점과 테스트용 loopback만 허용하고 설정 오류에 원문을 포함하지 않는다. */
    init {
        require(settings.origin.isEmpty() || (origin != null && validOrigin(origin, environment.matchesProfiles("test")))) { "app.storage-signing.origin invalid" }
        require(bucketName.matches(bucket)) { "app.storage-signing.bucket invalid" }
        require(bucketName.matches(finalBucket)) { "app.storage-signing.final-bucket invalid" }
        require(settings.apiKey.isEmpty() || (settings.apiKey.length <= 4096 && (secretKey.matches(settings.apiKey) || legacyKey.matches(settings.apiKey)))) { "app.storage-signing.api-key invalid" }
    }

    /** 읽기 권한을 보관된 final 객체 한 개와 최대 60초에 결속한다. */
    override fun signRead(target: PhotoObject): AssetReadCapability {
        val endpoint = origin ?: assetReadProviderFailure()
        if (!configured || target.bucket != finalBucket || !finalPath.matches(target.path)) assetReadProviderFailure()
        val objectName = "${target.bucket}/${target.path}"
        val relative = "/object/sign/$objectName"
        val started = clock.instant()
        val request = objectRequest(relative).header("Content-Type", "application/json").header("Accept", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString("{\"expiresIn\":$readTtl}")).build()
        val response = receive(request, Duration.ofSeconds(10), { assetReadProviderFailure() }, { assetReadProviderFailure() })
        if (response.statusCode() != 200 || !json(response.headers().firstValue("Content-Type").orElse(""))) {
            runCatching { response.body().close() }
            assetReadProviderFailure(providerRetryAfter(response.headers(), clock.instant()))
        }
        val address = try {
            response.body().use { mapper.readTree(it) }?.path("signedURL")?.textValue() ?: assetReadProviderFailure()
        } catch (_: JacksonException) {
            assetReadProviderFailure()
        }
        val token = signedToken(address, relative) { assetReadProviderFailure() }
        val url = "https://${endpoint.rawAuthority}/storage/v1$relative?token=$token"
        if (url.length > 4096) assetReadProviderFailure()
        val expiry = readExpiry(token, objectName, started)
        return AssetReadCapability("signed", url, expiry)
    }

    /** 공급자가 발행한 읽기 JWT의 범위와 수명을 검사하며 실제 서명 검증은 Storage가 담당한다. */
    private fun readExpiry(token: String, objectName: String, started: Instant): Instant {
        if (!legacyKey.matches(token)) assetReadProviderFailure()
        val parts = token.split('.')
        val algorithm = readTokenObject(parts[0]).path("alg").textValue()
        if (algorithm.isNullOrBlank() || algorithm.equals("none", ignoreCase = true)) assetReadProviderFailure()
        val payload = readTokenObject(parts[1])
        val issued = payload.path("iat")
        val expiry = payload.path("exp")
        val now = clock.instant()
        if (!issued.isIntegralNumber || !issued.canConvertToLong() || !expiry.isIntegralNumber || !expiry.canConvertToLong()) assetReadProviderFailure()
        val end = expiry.longValue()
        if (end !in (now.epochSecond + 1)..(now.epochSecond + readTtl) || issued.longValue() !in (end - readTtl)..now.epochSecond ||
            payload.path("url").textValue() != objectName || (payload.has("scope") && payload.path("scope").textValue() != "download") || payload.has("upsert") || payload.has("role") || payload.has("owner")
        ) {
            assetReadProviderFailure()
        }
        return minOf(Instant.ofEpochSecond(end), started.plusSeconds(readTtl))
    }

    /** 공급자 토큰의 헤더와 본문을 중복 없는 JSON 객체로 읽는다. */
    private fun readTokenObject(value: String): JsonNode = try {
        mapper.readTree(Base64.getUrlDecoder().decode(value))?.takeIf { it.isObject } ?: assetReadProviderFailure()
    } catch (_: IllegalArgumentException) {
        assetReadProviderFailure()
    } catch (_: JacksonException) {
        assetReadProviderFailure()
    }

    /** 검증할 비공개 객체를 전체 호출 예산과 바이트 한도 안에서 읽는다. */
    override fun read(target: PhotoObject): ByteArray? {
        val staging = stagingPath.matches(target.path)
        check(bucketName.matches(target.bucket) && (staging || finalPath.matches(target.path)))
        val response = exchange(objectRequest("/object/authenticated/${target.bucket}/${target.path}").GET().build(), staging)
        val status = response.statusCode()
        if (status == 200) return response.body()
        val error = objectError(response)
        if (status in setOf(400, 404) && error in setOf("NoSuchKey", "NotFound", "404")) return null
        if (status == 206 && staging) throw LocalPhotoFailure("UPLOAD_NOT_OBSERVED", retry = true)
        throw LocalPhotoFailure("PROVIDER_UNAVAILABLE", retry = true)
    }

    /** 예약 경로에 덮어쓰기 없이 쓰고 중복은 바이트 대조로 넘긴다. */
    override fun create(target: PhotoObject, photo: FinalPhoto): Boolean {
        check(bucketName.matches(target.bucket) && finalPath.matches(target.path))
        val response = exchange(
            objectRequest("/object/${target.bucket}/${target.path}")
                .header("Content-Type", photo.file.mimeType).header("x-upsert", "false")
                .POST(HttpRequest.BodyPublishers.ofByteArray(photo.bytes)).build(),
        )
        val status = response.statusCode()
        if (status in setOf(200, 201)) return true
        if (status == 409 || (status == 400 && objectError(response) in setOf("Duplicate", "ResourceAlreadyExists", "KeyAlreadyExists", "409"))) return false
        throw LocalPhotoFailure("PROVIDER_UNAVAILABLE", retry = true)
    }

    /** 선택한 Storage 프로젝트 외에 요청을 보내지 않는다. */
    private fun objectRequest(path: String): HttpRequest.Builder {
        val builder = HttpRequest.newBuilder(checkNotNull(origin).resolve("/storage/v1$path"))
            .timeout(Duration.ofSeconds(10)).header("apikey", settings.apiKey)
        if (legacyKey.matches(settings.apiKey)) builder.header("Authorization", "Bearer ${settings.apiKey}")
        return builder
    }

    /** 헤더와 전체 본문에 같은 상한을 적용하고 외부 실패 원문을 폐기한다. */
    private fun exchange(request: HttpRequest, staging: Boolean = false): HttpResponse<ByteArray> {
        val reading = request.method() == "GET"
        val status = AtomicInteger()
        val future = client.sendAsync(request) { info ->
            status.set(info.statusCode())
            LimitedHttpBody(if (reading && info.statusCode() == 200) LOCAL_PHOTO_BYTES else 32768)
        }
        return try {
            future.get(10, TimeUnit.SECONDS)
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
            throw LocalPhotoFailure("PROVIDER_UNAVAILABLE", retry = true)
        } catch (_: TimeoutException) {
            throw LocalPhotoFailure("PROVIDER_UNAVAILABLE", retry = true)
        } catch (failure: ExecutionException) {
            if (staging && status.get() == 206) throw LocalPhotoFailure("UPLOAD_NOT_OBSERVED", retry = true)
            if (reading && status.get() == 200 && generateSequence(failure.cause) { it.cause }.any { it is HttpBodyLimitExceeded }) {
                throw LocalPhotoFailure(if (staging) "FILE_INVALID" else "TRANSFORM_RESULT_CONFLICT")
            }
            throw LocalPhotoFailure("PROVIDER_UNAVAILABLE", retry = true)
        } finally {
            future.cancel(true)
        }
    }

    /** 저장소 상태 구분에 필요한 제한된 코드만 해석한다. */
    private fun objectError(response: HttpResponse<ByteArray>): String? = try {
        val document = mapper.readTree(response.body())
        val code = document?.get("code")?.textValue()
        val status = document?.get("statusCode")?.asText()
        val message = document?.get("message")?.textValue()
        when {
            code != null -> code
            message.equals("Bucket not found", ignoreCase = true) -> "BucketNotFound"
            message.equals("The resource already exists", ignoreCase = true) || message.equals("Asset already exists", ignoreCase = true) -> "ResourceAlreadyExists"
            status in setOf("404", "409") -> status
            else -> document?.get("error")?.textValue()
        }
    } catch (_: JacksonException) {
        null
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
        val token = signedToken(address, relative, ::invalid)
        if (document.has("token") && document.path("token").textValue() != token) invalid()
        return token
    }

    /** 응답의 상대 주소를 예상한 단일 경로 및 토큰 구문과 대조한다. */
    private fun signedToken(address: String, relative: String, fail: () -> Nothing): String {
        val signed = try {
            URI(address)
        } catch (_: URISyntaxException) {
            fail()
        }
        if (signed.isAbsolute || signed.rawAuthority != null || signed.rawPath != relative || signed.rawFragment != null) fail()
        val query = signed.rawQuery ?: fail()
        if (!query.startsWith("token=")) fail()
        val token = query.removePrefix("token=")
        if (!opaqueToken.matches(token)) fail()
        return token
    }

    /** 성공 JSON만 제한된 크기로 모으며 오류 응답은 헤더부터 반환한다. */
    private fun receive(
        request: HttpRequest,
        budget: Duration,
        unavailable: () -> Nothing = { preparationProviderFailure(HttpStatus.SERVICE_UNAVAILABLE, "PROVIDER_UNAVAILABLE") },
        invalidBody: () -> Nothing = ::invalid,
    ): HttpResponse<InputStream> {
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
            unavailable()
        } catch (_: TimeoutException) {
            unavailable()
        } catch (failure: ExecutionException) {
            if (generateSequence(failure.cause) { it.cause }.any { it is HttpBodyLimitExceeded }) invalidBody()
            unavailable()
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
