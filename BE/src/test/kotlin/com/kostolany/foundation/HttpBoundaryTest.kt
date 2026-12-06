package com.kostolany.foundation

import com.fasterxml.jackson.annotation.JsonProperty
import com.fasterxml.jackson.annotation.JsonValue
import com.fasterxml.jackson.databind.ObjectMapper
import com.kostolany.server.shared.api.ApiErrorWriter
import com.kostolany.server.shared.api.ApiExceptionHandler
import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.shared.api.AppEndpointPolicy
import com.kostolany.server.shared.api.RetryHint
import com.kostolany.server.shared.api.ScalarParameterBinding
import com.kostolany.server.shared.infrastructure.AppScalarModule
import com.kostolany.server.shared.infrastructure.AuthProperties
import com.kostolany.server.shared.infrastructure.JsonConfiguration
import com.kostolany.server.shared.infrastructure.SecurityConfiguration
import com.nimbusds.jose.JWSAlgorithm
import com.nimbusds.jose.JWSHeader
import com.nimbusds.jose.crypto.ECDSASigner
import com.nimbusds.jose.crypto.MACSigner
import com.nimbusds.jose.crypto.RSASSASigner
import com.nimbusds.jose.jwk.Curve
import com.nimbusds.jose.jwk.JWKSet
import com.nimbusds.jose.jwk.RSAKey
import com.nimbusds.jose.jwk.gen.ECKeyGenerator
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator
import com.nimbusds.jwt.JWTClaimsSet
import com.nimbusds.jwt.SignedJWT
import com.sun.net.httpserver.HttpServer
import jakarta.validation.Valid
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotBlank
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.slf4j.MDC
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.SpringBootConfiguration
import org.springframework.boot.autoconfigure.EnableAutoConfiguration
import org.springframework.boot.autoconfigure.flyway.FlywayAutoConfiguration
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration
import org.springframework.boot.autoconfigure.orm.jpa.HibernateJpaAutoConfiguration
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.system.CapturedOutput
import org.springframework.boot.test.system.OutputCaptureExtension
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Import
import org.springframework.context.annotation.Primary
import org.springframework.http.HttpStatus
import org.springframework.security.core.Authentication
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import java.net.InetSocketAddress
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.Date
import java.util.UUID
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

/** 실제 loopback HTTP와 서명된 JWT로 필터·MVC·직렬화 경계를 함께 검사한다. */
@SpringBootTest(classes = [HttpFixtureApplication::class], webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@ExtendWith(OutputCaptureExtension::class)
class HttpBoundaryTest {
    @LocalServerPort
    private var port: Int = 0

    @Autowired
    private lateinit var mapper: ObjectMapper

    private val client = HttpClient.newHttpClient()

    /** 실제 서명된 token이 없으면 인증 필수 경로를 거절하고 공개 경로만 허용한다. */
    @Test
    fun authenticationRequiredAndOptionalRemainSeparate() {
        assertEquals(200, call("/_test/public").statusCode())
        assertError(call("/_test/private"), 401, "AUTH_REQUIRED")
        val signed = token()
        val response = call("/_test/private", signed)
        assertEquals(200, response.statusCode())
        assertEquals(SUBJECT, mapper.readTree(response.body())["subject"].asText())
        assertError(call("/_test/public", "invalid-token"), 401, "AUTH_INVALID")
        assertEquals(403, call("/v1/provider-events/apple/subscriptions", signed).statusCode())
    }

    /** 빈·다른 scheme·중복 Authorization은 guest로 처리하지 않는다. */
    @Test
    fun malformedAuthorizationNeverBecomesGuest() {
        for (value in listOf("", "Bearer", "Bearer ", "Basic fixture")) {
            val request = HttpRequest.newBuilder(uri("/_test/public")).header("Authorization", value).GET().build()
            assertError(client.send(request, HttpResponse.BodyHandlers.ofString()), 401, "AUTH_INVALID")
        }
        val request = HttpRequest.newBuilder(uri("/_test/public")).header("Authorization", "Bearer ${token()}").header("Authorization", "Bearer ${token()}").GET().build()
        assertError(client.send(request, HttpResponse.BodyHandlers.ofString()), 401, "AUTH_INVALID")
    }

    /** 만료·미래 시각·발급자·대상·신원·세션·역할 오류를 실제 서명 검증 뒤 거절한다. */
    @ParameterizedTest
    @ValueSource(strings = ["expired", "future", "issuer", "audience", "subject", "session", "role", "anonymous", "anonymous-type", "missing-expiry", "signature", "algorithm"])
    fun invalidSignedClaimsAreRejected(kind: String) {
        assertError(call("/_test/private", token(kind)), 401, "AUTH_INVALID")
    }

    /** path/query/header의 형식·필수·제약과 JSON의 nullable 필수 누락을 각각 거절한다. */
    @Test
    fun transportParametersAndRequiredNullAreDistinct() {
        val signed = token()
        assertError(parameterCall("/_test/parameters/1-1-1-1-1?count=1", signed), 400, "VALIDATION_FAILED")
        for (query in listOf("", "?count=text", "?count=-1", "?count=0x10", "?count=1.5")) {
            assertError(parameterCall("/_test/parameters/$SUBJECT$query", signed), 400, "VALIDATION_FAILED")
        }
        assertError(call("/_test/parameters/$SUBJECT?count=1", signed), 400, "VALIDATION_FAILED")
        assertEquals(200, parameterCall("/_test/parameters/FFFFFFFF-FFFF-4FFF-8FFF-FFFFFFFFFFFF?count=1", signed).statusCode())
        val valid = HttpRequest.newBuilder(uri("/_test/parameters/$SUBJECT?count=1")).header("Authorization", "Bearer $signed").header("X-Operation-Id", SUBJECT).GET().build()
        assertEquals(200, client.send(valid, HttpResponse.BodyHandlers.ofString()).statusCode())
        val negative = HttpRequest.newBuilder(uri("/_test/parameters/$SUBJECT?count=-1")).header("Authorization", "Bearer $signed").header("X-Operation-Id", SUBJECT).GET().build()
        assertError(client.send(negative, HttpResponse.BodyHandlers.ofString()), 400, "VALIDATION_FAILED")
        assertError(call("/_test/body", signed, body = validBody().replace("\"optional\":null,", ""), method = "POST"), 400, "VALIDATION_FAILED")
    }

    /** 필수 primitive·enum의 누락·null·강제 변환을 성공 기본값으로 만들지 않는다. */
    @Test
    fun primitiveAndEnumInputsDoNotInventDefaults() {
        val invalid = listOf(
            validBody().replace("\"version\":9007199254740991,", ""),
            validBody().replace("\"enabled\":true,", ""),
            validBody().replace("\"enabled\":true", "\"enabled\":null"),
            validBody().replace("\"enabled\":true", "\"enabled\":\"true\""),
            validBody().replace("\"choice\":\"active\"", "\"choice\":1"),
            validBody().replace("\"choice\":\"active\"", "\"choice\":\"unknown\""),
            validBody().replace("\"choice\":\"active\"", "\"choice\":null"),
        )
        invalid.forEach { assertError(call("/_test/body", token(), body = it, method = "POST"), 400, "VALIDATION_FAILED") }
    }

    /** 응답 직렬화가 실패하면 미확정 응답 조각을 지우고 안전한 오류만 반환한다. */
    @Test
    fun serializationFailureDoesNotReturnPartialSuccess() {
        val response = call("/_test/serialization", token())
        assertError(response, 500, "INTERNAL_ERROR")
        assertFalse(response.body().contains("private-response-fragment"))
    }

    /** 고정 JWKS 주소의 키 교체를 반영하고 토큰의 임의 키 주소는 사용하지 않는다. */
    @Test
    fun keyRotationAndUnknownKeyFailClosed() {
        val rotated = RSAKeyGenerator(2048).keyID("rotated").generate()
        keys.set(JWKSet(listOf(key.toPublicJWK(), rotated.toPublicJWK())).toString())
        assertEquals(200, call("/_test/private", token(signingKey = rotated)).statusCode())
        assertError(call("/_test/private", token(signingKey = RSAKeyGenerator(2048).keyID("absent").generate())), 401, "AUTH_INVALID")
    }

    /** 설정한 ES256 서명은 검증하고 legacy HS256을 비대칭 JWKS로 대체 검증하지 않는다. */
    @Test
    fun asymmetricAlgorithmsAndLegacyBoundary() {
        val ec = ECKeyGenerator(Curve.P_256).keyID("ec-key").generate()
        keys.set(JWKSet(listOf(key.toPublicJWK(), ec.toPublicJWK())).toString())
        try {
            val claims = SignedJWT.parse(token()).jwtClaimsSet
            val signed = SignedJWT(JWSHeader.Builder(JWSAlgorithm.ES256).keyID(ec.keyID).build(), claims)
            signed.sign(ECDSASigner(ec))
            assertEquals(200, call("/_test/private", signed.serialize()).statusCode())
            val symmetric = SignedJWT(JWSHeader.Builder(JWSAlgorithm.HS256).keyID("legacy").build(), claims)
            val bytes = ByteArray(32).also { java.security.SecureRandom().nextBytes(it) }
            symmetric.sign(MACSigner(bytes))
            assertError(call("/_test/private", symmetric.serialize()), 401, "AUTH_INVALID")
        } finally {
            keys.set(JWKSet(key.toPublicJWK()).toString())
        }
    }

    /** JWKS 실패·형식 불량·시간 초과에서도 서명 검증을 생략하지 않는다. */
    @Test
    fun unavailableJwksDoesNotAuthorize() {
        for (mode in listOf(503, 200, 408, 201)) {
            keyStatus.set(mode)
            if (mode == 200) keys.set("invalid-json")
            if (mode == 201) keys.set(JWKSet(key.toPublicJWK()).toString().dropLast(1) + ",\"padding\":\"" + "a".repeat(1048576) + "\"}")
            try {
                val response = call("/_test/private", token(signingKey = RSAKeyGenerator(2048).keyID("unavailable-$mode").generate()))
                assertError(response, 503, "AUTH_PROVIDER_UNAVAILABLE")
                assertTrue(response.headers().firstValue("Retry-After").isEmpty)
            } finally {
                keyStatus.set(200)
                keys.set(JWKSet(key.toPublicJWK()).toString())
            }
        }
    }

    /** 원문을 유지하면서 UUID·UTC 밀리초·안전 정수·nullable 입력을 직렬화한다. */
    @Test
    fun validJsonPreservesValuesAndNull() {
        val response = call("/_test/body", token(), validBody(), "POST")
        assertEquals(200, response.statusCode(), response.body())
        val body = mapper.readTree(response.body())
        assertEquals("  원문  ", body["text"].asText())
        assertTrue(body.has("optional") && body["optional"].isNull)
        assertEquals("2026-12-06T00:00:00.000Z", body["at"].asText())
        assertEquals(9007199254740991L, body["version"].asLong())
    }

    /** JSON 누락·중복·잘못된 타입·숫자/시각/UUID 경계를 HTTP400으로 거절한다. */
    @ParameterizedTest
    @ValueSource(strings = ["unknown", "duplicate", "null", "missing", "float", "string-number", "overflow", "negative", "blank", "uuid", "time", "null-element", "trailing"])
    fun invalidJsonIsNotCoerced(kind: String) {
        val original = validBody()
        val body = when (kind) {
            "unknown" -> original.dropLast(1) + ",\"userId\":\"injected\"}"
            "duplicate" -> original.dropLast(1) + ",\"text\":\"other\"}"
            "null" -> original.replace("\"  원문  \"", "null")
            "missing" -> original.replace("\"text\":\"  원문  \",", "")
            "float" -> original.replace("9007199254740991", "1.0")
            "string-number" -> original.replace("9007199254740991", "\"1\"")
            "overflow" -> original.replace("9007199254740991", "9007199254740992")
            "negative" -> original.replace("9007199254740991", "-1")
            "blank" -> original.replace("  원문  ", " ")
            "uuid" -> original.replace(SUBJECT, "1-1-4-8-1")
            "time" -> original.replace("00.000Z", "00Z")
            "null-element" -> original.replace("[\"one\"]", "[null]")
            else -> original + "{}"
        }
        assertError(call("/_test/body", token(), body, "POST"), 400, "VALIDATION_FAILED")
    }

    /** endpoint별 크기와 media type을 적용하고 큰 계약에 작은 제한을 강제하지 않는다. */
    @Test
    fun bodyLimitsAndMediaTypeAreEnforced() {
        assertError(call("/_test/body", token(), " ".repeat(1025), "POST"), 413, "PAYLOAD_TOO_LARGE")
        assertError(call("/_test/body", token(), validBody(), "POST", "text/plain"), 415, "UNSUPPORTED_MEDIA_TYPE")
        assertEquals(200, call("/_test/large", token(), "{\"text\":\"${"가".repeat(25000)}\"}", "POST").statusCode())
        assertError(call("/_test/private", token(), "{}", "GET"), 400, "VALIDATION_FAILED")
    }

    /** UTF8 이외 charset 선언으로 원문이 다른 문자열로 해석되는 것을 거절한다. */
    @Test
    fun nonUtf8BodyCannotSilentlyChangeText() {
        for (type in listOf("application/json;charset=ISO-8859-1", "application/json;charset=unknown-encoding", "application/*")) {
            assertError(call("/_test/body", token(), validBody(), "POST", type), 415, "UNSUPPORTED_MEDIA_TYPE")
        }
        assertEquals(200, call("/_test/body", token(), validBody(), "POST", "application/json;charset=UTF-8").statusCode())
    }

    /** 서버 반환값의 검증 실패는 사용자가 입력을 고칠 수 있는400으로 숨기지 않는다. */
    @Test
    fun returnValidationIsAnInternalFailure() {
        assertError(call("/_test/invalid-result", token()), 500, "INTERNAL_ERROR")
    }

    /** 지원하지 않는 응답 형식 요구를 서버 내부 결함500으로 분류하지 않는다. */
    @Test
    fun unacceptableResponseTypeIsNotInternalFailure() {
        val request = HttpRequest.newBuilder(uri("/_test/private")).header("Authorization", "Bearer ${token()}").header("Accept", "application/xml").GET().build()
        assertError(client.send(request, HttpResponse.BodyHandlers.ofString()), 406, "NOT_ACCEPTABLE")
    }

    /** MVC 이전 firewall 거절도 토큰·경로 원문 없이 공통400과 요청 식별자를 반환한다. */
    @Test
    fun rejectedRequestUsesCommonErrorBoundary() {
        assertError(parameterCall("/_test/parameters/$SUBJECT;marker=private-path-marker?count=1", token()), 400, "VALIDATION_FAILED")
    }

    /** 키 서버의 redirect가 설정하지 않은 목적지에 대한 자동 요청으로 이어지지 않는다. */
    @Test
    fun signingKeyRedirectIsNotFollowed() {
        val fresh = RSAKeyGenerator(2048).keyID("redirect-test").generate()
        keys.set(JWKSet(fresh.toPublicJWK()).toString())
        keyStatus.set(302)
        val before = redirectedKeyRequests.get()
        try {
            assertError(call("/_test/private", token(signingKey = fresh)), 503, "AUTH_PROVIDER_UNAVAILABLE")
            assertEquals(before, redirectedKeyRequests.get())
        } finally {
            keyStatus.set(200)
            keys.set(JWKSet(key.toPublicJWK()).toString())
        }
    }

    /** 달력 파서가24시·윤초를 다른 시각으로 보정해 정상 입력으로 만드는 것을 거절한다. */
    @Test
    fun timestampInputDoesNotNormalizeToAnotherInstant() {
        for (time in listOf("2026-12-06T24:00:00.000Z", "2026-12-06T23:59:60.000Z")) {
            assertError(call("/_test/body", token(), validBody().replace("2026-12-06T00:00:00.000Z", time), "POST"), 400, "VALIDATION_FAILED")
        }
    }

    /** 서버 시각도 네 자리 연도·밀리초 범위를 벗어나면 잘라내거나 잘못된 성공으로 보내지 않는다. */
    @Test
    fun timestampOutputRespectsRangeAndPrecision() {
        for (kind in listOf("time-range", "time-precision")) {
            assertError(call("/_test/serialization?kind=$kind", token()), 500, "INTERNAL_ERROR")
        }
    }

    /** 오류 status·필드 위치·응답 헤더와 정상 자원의 미가용 상태를 구분한다. */
    @Test
    fun errorsAndResourceFailuresRemainDistinct(output: CapturedOutput) {
        for ((status, code) in listOf(409 to "VERSION_CONFLICT", 422 to "AUDIO_INPUT_UNSUPPORTED", 429 to "RATE_LIMITED", 502 to "PROVIDER_RESPONSE_INVALID", 503 to "AUTH_PROVIDER_UNAVAILABLE", 500 to "INTERNAL_ERROR")) {
            val response = call("/_test/failure/$status", token())
            assertError(response, status, code)
            assertEquals(status == 429, response.headers().firstValue("Retry-After").isPresent)
        }
        val resource = call("/_test/failure/200", token())
        assertEquals(200, resource.statusCode())
        assertEquals("AUDIO_RESOURCE_UNAVAILABLE", mapper.readTree(resource.body())["errorCode"].asText())
        assertFalse(output.all.contains("sensitive-exception-fixture"))
    }

    /** 동시 A/B 요청과 뒤이은 guest 요청에 신원·요청 식별자가 섞이지 않는다. */
    @Test
    fun concurrentRequestContextsRemainIsolated() {
        val pool = Executors.newFixedThreadPool(4)
        try {
            val subjects = List(12) { UUID.randomUUID().toString() }
            val futures = subjects.map { subject -> pool.submit<HttpResponse<String>> { call("/_test/private", token(subject = subject)) } }
            val requestIds = futures.mapIndexed { index, future ->
                val response = future.get(10, TimeUnit.SECONDS)
                val value = mapper.readTree(response.body())
                assertEquals(subjects[index], value["subject"].asText())
                assertEquals(response.headers().firstValue("X-Request-Id").orElseThrow(), value["requestId"].asText())
                value["requestId"].asText()
            }
            assertEquals(12, requestIds.toSet().size)
            assertEquals("guest", mapper.readTree(call("/_test/public").body())["subject"].asText())
            assertNull(MDC.get("requestId"))
        } finally {
            pool.shutdownNow()
            assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS))
        }
    }

    /** 명시한 loopback 서버로만 실제 HTTP 요청을 보낸다. */
    private fun uri(path: String): URI = URI("http://127.0.0.1:$port$path")

    /** 다른 필수 입력을 유효하게 유지하여 path/query의 해당 오류만 드러낸다. */
    private fun parameterCall(path: String, signed: String): HttpResponse<String> {
        val request = HttpRequest.newBuilder(uri(path)).header("Authorization", "Bearer $signed").header("X-Operation-Id", SUBJECT).GET().build()
        return client.send(request, HttpResponse.BodyHandlers.ofString())
    }

    /** 시험 입력을 네트워크 경계로 전달하되 원문 토큰을 로그에 남기지 않는다. */
    private fun call(path: String, token: String? = null, body: String? = null, method: String = "GET", contentType: String = "application/json"): HttpResponse<String> {
        val builder = HttpRequest.newBuilder(uri(path)).timeout(java.time.Duration.ofSeconds(15))
        token?.let { builder.header("Authorization", "Bearer $it") }
        if (body != null) builder.header("Content-Type", contentType)
        return client.send(builder.method(method, body?.let { HttpRequest.BodyPublishers.ofString(it) } ?: HttpRequest.BodyPublishers.noBody()).build(), HttpResponse.BodyHandlers.ofString())
    }

    /** JSON 오류의 공통 필드와 요청 식별자/캐시 헤더를 같이 확인한다. */
    private fun assertError(response: HttpResponse<String>, status: Int, code: String) {
        assertEquals(status, response.statusCode(), response.body())
        val value = mapper.readTree(response.body())
        val contract = mapper.readTree(java.nio.file.Path.of(System.getProperty("project.root"), "../AGENT/DESIGN/DB_API_INTEGRATION/openapi/openapi.json").toFile())["components"]["schemas"]
        assertEquals(code, value["code"].asText())
        assertEquals(contract["Error"]["required"].map { it.asText() }.toSet(), value.fieldNames().asSequence().toSet())
        assertTrue(value["retry"].asText() in contract["Error"]["properties"]["retry"]["enum"].map { it.asText() })
        assertTrue(value["requestId"].asText().matches(Regex(contract["UUID"]["pattern"].asText())))
        assertTrue(value["fieldErrors"].isArray)
        value["fieldErrors"].forEach { field ->
            assertEquals(contract["FieldError"]["required"].map { it.asText() }.toSet(), field.fieldNames().asSequence().toSet())
            assertTrue(field["path"].asText().startsWith("/"))
        }
        assertEquals(value["requestId"].asText(), response.headers().firstValue("X-Request-Id").orElseThrow())
        assertEquals("private, no-store", response.headers().firstValue("Cache-Control").orElseThrow())
    }

    /** 경계값과 원문 보존을 함께 확인할 정상 입력을 만든다. */
    private fun validBody(): String = """{"id":"$SUBJECT","version":9007199254740991,"enabled":true,"choice":"active","text":"  원문  ","at":"2026-12-06T00:00:00.000Z","optional":null,"items":["one"]}"""

    /** 시험용 키·서버는 이 클래스 안에서만 유지하고 종료 시 해제한다. */
    companion object {
        private const val SUBJECT = "00000000-0000-4000-8000-000000000001"
        private val key = RSAKeyGenerator(2048).keyID("initial").generate()
        private val keys = AtomicReference(JWKSet(key.toPublicJWK()).toString())
        private val keyStatus = AtomicInteger(200)
        private val redirectedKeyRequests = AtomicInteger()
        private val keyExecutor = Executors.newVirtualThreadPerTaskExecutor()
        private val keyServer = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
            executor = keyExecutor
            createContext("/keys") { exchange ->
                val status = keyStatus.get()
                if (status == 302) exchange.responseHeaders.add("Location", "/redirected-keys")
                if (status == 408) Thread.sleep(1500)
                val bytes = keys.get().toByteArray()
                runCatching {
                    exchange.responseHeaders.add("Content-Type", "application/json")
                    exchange.sendResponseHeaders(if (status == 408) 200 else status, bytes.size.toLong())
                    exchange.responseBody.use { it.write(bytes) }
                }
                exchange.close()
            }
            createContext("/redirected-keys") { exchange ->
                redirectedKeyRequests.incrementAndGet()
                val bytes = keys.get().toByteArray()
                exchange.responseHeaders.add("Content-Type", "application/json")
                exchange.sendResponseHeaders(200, bytes.size.toLong())
                exchange.responseBody.use { it.write(bytes) }
                exchange.close()
            }
            start()
        }

        /** 실제 외부 서비스 대신 지정한 loopback JWKS만 사용하도록 설정한다. */
        @JvmStatic
        @DynamicPropertySource
        fun properties(registry: DynamicPropertyRegistry) {
            registry.add("server.address") { "127.0.0.1" }
            println("HTTP fixture JWKS bind=127.0.0.1 port=${keyServer.address.port}; closes in AfterAll")
            registry.add("app.auth.issuer") { "http://127.0.0.1:${keyServer.address.port}/auth" }
            registry.add("app.auth.jwks") { "http://127.0.0.1:${keyServer.address.port}/keys" }
            registry.add("app.auth.audience") { "authenticated" }
            registry.add("app.auth.algorithms") { "RS256,ES256" }
            registry.add("app.auth.read-timeout-millis") { 1000 }
        }

        /** 테스트 후 JWKS 수신 포트를 닫아 환경에 서버를 남기지 않는다. */
        @JvmStatic
        @AfterAll
        fun stopKeys() {
            keyServer.stop(0)
            keyExecutor.shutdownNow()
            assertTrue(keyExecutor.awaitTermination(5, TimeUnit.SECONDS))
        }

        /** 오류 종류별 claim을 가진 실제 RSA 서명 토큰을 메모리에서만 만든다. */
        private fun token(kind: String = "valid", signingKey: RSAKey = key, subject: String = SUBJECT): String {
            val now = Instant.parse("2026-12-06T12:00:00Z")
            val claims = JWTClaimsSet.Builder()
                .issuer(if (kind == "issuer") "https://wrong.test" else "http://127.0.0.1:${keyServer.address.port}/auth")
                .audience(if (kind == "audience") "wrong" else "authenticated")
                .subject(if (kind == "subject") "bad" else subject)
                .issueTime(Date.from(now.minusSeconds(10)))
                .notBeforeTime(Date.from(now.plusSeconds(if (kind == "future") 300 else -10)))
                .claim("session_id", if (kind == "session") "invalid" else SUBJECT)
                .claim("role", if (kind == "role") "service_role" else "authenticated")
                .claim("is_anonymous", if (kind == "anonymous-type") "false" else kind == "anonymous")
            if (kind != "missing-expiry") claims.expirationTime(Date.from(now.plusSeconds(if (kind == "expired") -300 else 600)))
            val signed = SignedJWT(JWSHeader.Builder(if (kind == "algorithm") JWSAlgorithm.RS512 else JWSAlgorithm.RS256).keyID(signingKey.keyID).jwkURL(URI("http://127.0.0.1:1/untrusted")).build(), claims.build())
            signed.sign(RSASSASigner(if (kind == "signature") RSAKeyGenerator(2048).generate() else signingKey))
            return signed.serialize()
        }
    }
}

/** 제품 component scan과 분리한 HTTP 경계 시험의 최소 애플리케이션이다. */
@SpringBootConfiguration
@EnableAutoConfiguration(exclude = [DataSourceAutoConfiguration::class, HibernateJpaAutoConfiguration::class, FlywayAutoConfiguration::class])
@EnableConfigurationProperties(AuthProperties::class)
@Import(SecurityConfiguration::class, JsonConfiguration::class, AppScalarModule::class, ApiErrorWriter::class, ApiExceptionHandler::class, ScalarParameterBinding::class, BoundaryFixtureController::class)
class HttpFixtureApplication {
    /** 서버 반환값 검증 실패를 실제 MVC에서 확인할 시험 경로만 등록한다. */
    @Bean
    fun invalidResultPolicy() = AppEndpointPolicy("GET", "/_test/invalid-result")

    /** 직렬화 실패의 공통 오류 복구를 검사할 경로를 등록한다. */
    @Bean
    fun serializationPolicy() = AppEndpointPolicy("GET", "/_test/serialization")

    /** 토큰 검증의 경계 시각을 호스트 현재 시각과 분리한다. */
    @Bean
    @Primary
    fun fixtureClock(): Clock = Clock.fixed(Instant.parse("2026-12-06T12:00:00Z"), ZoneOffset.UTC)

    /** path/query/header 변환을 실제 MVC에서 검사할 경로를 등록한다. */
    @Bean
    fun parameterPolicy() = AppEndpointPolicy("GET", "/_test/parameters/{id}")

    /** 인증 필수 시험 경로를 등록한다. */
    @Bean
    fun privatePolicy() = AppEndpointPolicy("GET", "/_test/private")

    /** 토큰 없는 guest와 잘못된 토큰을 구별할 경로를 등록한다. */
    @Bean
    fun publicPolicy() = AppEndpointPolicy("GET", "/_test/public", false)

    /** 오류 매핑 시험 경로를 등록한다. */
    @Bean
    fun failurePolicy() = AppEndpointPolicy("GET", "/_test/failure/{status}")

    /** 작은 본문 한도의 시험 경로를 등록한다. */
    @Bean
    fun bodyPolicy() = AppEndpointPolicy("POST", "/_test/body", maxBodyBytes = 1024)

    /** endpoint별로 더 큰 한도가 적용되는지 확인할 경로를 등록한다. */
    @Bean
    fun largePolicy() = AppEndpointPolicy("POST", "/_test/large", maxBodyBytes = 2097152)
}

/** 업무 API가 아닌 테스트 경로에서 공통 필터와 MVC의 실제 결과를 관측한다. */
@RestController
class BoundaryFixtureController {
    /** 입력과 무관하게 반환 계약을 위반하여 내부 오류 변환을 확인한다. */
    @GetMapping("/_test/invalid-result")
    @Min(1)
    fun invalidResult(): Int = 0

    /** 안전 정수 초과 응답을 주입하여 부분 JSON 성공을 차단하는지 확인한다. */
    @GetMapping("/_test/serialization")
    fun serialization(@RequestParam(defaultValue = "number") kind: String): Map<String, Any> = when (kind) {
        "time-range" -> mapOf("at" to Instant.parse("+10000-01-01T00:00:00Z"))
        "time-precision" -> mapOf("at" to Instant.parse("2026-12-06T00:00:00.000001Z"))
        else -> linkedMapOf("fragment" to "private-response-fragment", "number" to Long.MAX_VALUE)
    }

    /** 필수 헤더와 query 제약을 검증한 뒤 원문 대상만 반환한다. */
    @GetMapping("/_test/parameters/{id}")
    fun parameters(@PathVariable id: UUID, @RequestParam @Min(0) count: Int, @RequestHeader("X-Operation-Id") operation: UUID): Map<String, Any> = mapOf("id" to id, "count" to count, "operation" to operation)

    /** 검증된 신원과 현재 요청 문맥을 반환한다. */
    @GetMapping("/_test/private", "/_test/public")
    fun identity(authentication: Authentication?): Map<String, String> = mapOf("subject" to (authentication?.name ?: "guest"), "requestId" to MDC.get("requestId"))

    /** 검증된 DTO를 그대로 돌려 값의 변형 여부를 확인한다. */
    @PostMapping("/_test/body")
    fun body(@Valid @RequestBody input: BoundaryFixtureInput): BoundaryFixtureInput = input

    /** 큰 본문의 실제 내용은 출력하지 않고 수신 성공만 확인한다. */
    @PostMapping("/_test/large")
    fun large(@RequestBody input: LargeFixtureInput): Map<String, Int> = mapOf("length" to input.text.length)

    /** 기존 오류와 정상 자원 미가용 상태를 시험용으로 발생시킨다. */
    @GetMapping("/_test/failure/{status}")
    fun failure(@PathVariable status: Int): Map<String, String> {
        when (status) {
            409 -> throw ApiFailure(HttpStatus.CONFLICT, "VERSION_CONFLICT", "다시 조회해 주세요.", RetryHint.RELOAD)
            422 -> throw ApiFailure(HttpStatus.UNPROCESSABLE_ENTITY, "AUDIO_INPUT_UNSUPPORTED", "지원하지 않는 입력이에요.")
            429 -> throw ApiFailure(HttpStatus.TOO_MANY_REQUESTS, "RATE_LIMITED", "나중에 시도해 주세요.", RetryHint.LATER, retryAfterSeconds = 2)
            502 -> throw ApiFailure(HttpStatus.BAD_GATEWAY, "PROVIDER_RESPONSE_INVALID", "응답을 확인하지 못했어요.", RetryHint.LATER)
            503 -> throw ApiFailure(HttpStatus.SERVICE_UNAVAILABLE, "AUTH_PROVIDER_UNAVAILABLE", "나중에 시도해 주세요.", RetryHint.LATER)
            500 -> throw IllegalStateException("sensitive-exception-fixture")
        }
        return mapOf("errorCode" to "AUDIO_RESOURCE_UNAVAILABLE")
    }
}

/** 앱 공통 scalar·nullable·필수 검증을 확인하는 테스트 전용 DTO다. */
data class BoundaryFixtureInput(
    val id: UUID,
    @field:Min(0) val version: Long,
    @field:NotBlank val text: String,
    val at: Instant,
    @param:JsonProperty(required = true) val optional: String?,
    val items: List<String>,
    val enabled: Boolean,
    val choice: FixtureChoice,
)

/** enum 전송 값만 검증하는 시험 종류이며 제품의 선택 정책이 아니다. */
enum class FixtureChoice(@get:JsonValue val wire: String) {
    ACTIVE("active"),
    INACTIVE("inactive"),
}

/** 큰 문자열의 endpoint별 전송 한도를 확인하는 테스트 전용 DTO다. */
data class LargeFixtureInput(val text: String)
