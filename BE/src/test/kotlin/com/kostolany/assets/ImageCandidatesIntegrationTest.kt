package com.kostolany.assets

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.databind.node.ObjectNode
import com.kostolany.foundation.IsolatedDatabase
import com.kostolany.reading.ReadingJdbcObservation
import com.kostolany.reading.ReadingTestApplication
import com.kostolany.server.assets.infrastructure.UnsplashCapabilities
import com.kostolany.server.shared.api.ApiFailure
import com.nimbusds.jose.JWSAlgorithm
import com.nimbusds.jose.JWSHeader
import com.nimbusds.jose.crypto.RSASSASigner
import com.nimbusds.jose.jwk.JWKSet
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator
import com.nimbusds.jwt.JWTClaimsSet
import com.nimbusds.jwt.SignedJWT
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.springframework.boot.builder.SpringApplicationBuilder
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.boot.web.embedded.tomcat.TomcatWebServer
import org.springframework.boot.web.servlet.context.ServletWebServerApplicationContext
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Primary
import org.springframework.core.env.MapPropertySource
import org.springframework.jdbc.core.JdbcTemplate
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.file.Files
import java.nio.file.Path
import java.security.SecureRandom
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Base64
import java.util.Date
import java.util.UUID
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

/** 실제 Spring·PostgreSQL과 로컬 Unsplash·Auth 대역을 연결해 사진 후보 계약을 확인한다. */
@Tag("integration")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ImageCandidatesIntegrationTest {
    private val mapper = ObjectMapper()
    private val client = HttpClient.newHttpClient()
    private val key = RSAKeyGenerator(2048).keyID("asset-fixture").generate()
    private val jwks = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    private val supplier = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    private val issuer = "http://127.0.0.1:${jwks.address.port}/auth/v1"
    private val accessKey = UUID.randomUUID().toString()
    private val requests = ConcurrentLinkedQueue<String>()
    private val observations = ConcurrentLinkedQueue<Map<String, Any?>>()
    private val reply = AtomicReference<(HttpExchange) -> Unit>()
    private val storageKey = "sb_secret_" + UUID.randomUUID().toString()
    private val storageRequests = ConcurrentLinkedQueue<String>()
    private val preparationLookupSql = AtomicReference<String>()
    private val storageReply = AtomicReference<(HttpExchange) -> Unit>(::signed)
    private val signedToken = UUID.randomUUID().toString()
    private val preparationPath = "/v1/me/asset-preparations"
    private val storagePrefix = "/storage/v1/object/upload/sign/private-staging/"
    private lateinit var database: IsolatedDatabase
    private lateinit var sql: JdbcTemplate
    private lateinit var app: ServletWebServerApplicationContext
    private lateinit var disabled: ServletWebServerApplicationContext

    /** 두 HTTP 대역을 loopback에 열고 운영 URL 사용 없이 제품 구성을 시작한다. */
    @BeforeAll
    fun start() {
        jwks.createContext("/auth/v1/keys") { exchange ->
            respond(exchange, 200, JWKSet(key.toPublicJWK()).toString())
        }
        supplier.createContext("/") { exchange ->
            try {
                val uri = exchange.requestURI
                requests.add(uri.toString())
                val authorized = exchange.requestMethod == "GET" && exchange.requestHeaders.getFirst("Authorization") == "Client-ID $accessKey" &&
                    exchange.requestHeaders.getFirst("Accept-Version") == "v1"
                if (authorized) reply.get().invoke(exchange) else respond(exchange, 401, "{}")
            } finally {
                exchange.close()
            }
        }
        supplier.createContext("/storage/v1/object/upload/sign/") { exchange ->
            try {
                storageRequests.add(exchange.requestURI.rawPath)
                if (exchange.requestMethod == "POST" && exchange.requestURI.rawQuery == null &&
                    exchange.requestHeaders.getFirst("apikey") == storageKey && exchange.requestHeaders.getFirst("x-upsert") == "false" &&
                    exchange.requestHeaders.getFirst("Authorization") == null && exchange.requestBody.use { it.readAllBytes().decodeToString() } == "{}"
                ) {
                    storageReply.get().invoke(exchange)
                } else {
                    respond(exchange, 400, "{}")
                }
            } finally {
                exchange.close()
            }
        }
        jwks.start()
        supplier.start()
        try {
            database = IsolatedDatabase()
            database.install()
            sql = JdbcTemplate(database.runtime)
            app = launch(accessKey)
            disabled = launch("")
            println("Asset endpoints: Spring=127.0.0.1:${app.webServer.port} disabled=127.0.0.1:${disabled.webServer.port} JWKS=127.0.0.1:${jwks.address.port} supplier=127.0.0.1:${supplier.address.port}")
        } catch (failure: Throwable) {
            stop()
            throw failure
        }
    }

    /** 실제 runtime 역할과 테스트 전용으로 짧은 공급자 예산을 사용한다. */
    private fun launch(key: String): ServletWebServerApplicationContext {
        val db = database.runtimeProperties()
        val server = SpringApplicationBuilder(ReadingTestApplication::class.java, AssetFixtureClock::class.java).profiles("test").initializers({ context ->
            context.environment.propertySources.addFirst(MapPropertySource("asset-fixture-provider", mapOf("app.unsplash.access-key" to key, "app.storage-signing.api-key" to if (key.isEmpty()) "" else storageKey)))
        }).properties(
            mapOf(
                "app.database.url" to db.url, "app.database.username" to db.username, "app.database.password" to db.password,
                "app.auth.issuer" to issuer, "app.auth.jwks" to "$issuer/keys", "app.auth.audience" to "authenticated", "app.auth.algorithms" to "RS256",
                "app.auth-user.publishable-key" to "sb_publishable_synthetic",
                "app.pagination.signing-key" to Base64.getEncoder().encodeToString(SecureRandom().generateSeed(32)),
            ),
        ).run("--server.port=0", "--server.address=127.0.0.1", "--app.unsplash.origin=http://127.0.0.1:${supplier.address.port}", "--app.unsplash.request-timeout-millis=1500", "--app.storage-signing.origin=http://127.0.0.1:${supplier.address.port}") as ServletWebServerApplicationContext
        val protocol = (server.webServer as TomcatWebServer).tomcat.connector.protocolHandler as org.apache.coyote.AbstractProtocol<*>
        assertEquals("127.0.0.1", protocol.address.hostAddress)
        assertEquals(server.webServer.port, protocol.localPort)
        return server
    }

    /** 표본 검사 뒤에도 이번에 만든 서버와 컨테이너를 모두 닫는다. */
    @AfterAll
    fun stop() {
        try {
            if (observations.isNotEmpty()) verifyOpenApi()
        } finally {
            if (::disabled.isInitialized) disabled.close()
            if (::app.isInitialized) app.close()
            supplier.stop(0)
            jwks.stop(0)
            client.shutdownNow()
            if (::database.isInitialized) database.close()
        }
    }

    /** 대역의 응답과 인증·선택 시계를 매 시험 뒤 초기화한다. */
    @AfterEach
    fun resetPreparationFixtures() {
        storageReply.set(::signed)
        if (::app.isInitialized) (app.getBean(Clock::class.java) as AdjustableAssetFixtureClock).now = assetTime
    }

    /** 잘못된 인증·초기화·전송 입력과 미설정 상태에서는 공급자에 접속하지 않는다. */
    @Test
    fun validatesAuthenticationQueriesAndMissingConfiguration() {
        val (subject, _) = member()
        val before = requests.size
        expect(call(query = "provider=unsplash"), 401, "AUTH_REQUIRED")
        expect(call(query = "provider=unsplash", bearer = "invalid"), 401, "AUTH_INVALID")
        expect(call(UUID.randomUUID()), 409, "ACCOUNT_NOT_INITIALIZED")
        for (query in listOf("", "provider=other", "provider=unsplash&provider=unsplash", "provider=unsplash&url=https%3A%2F%2Fexample.test", "provider=unsplash&q=a&q=b", "provider=unsplash&limit=0", "provider=unsplash&limit=31", "provider=unsplash&q=${encoded("🚀".repeat(51))}")) {
            expect(call(subject, query), 400, "VALIDATION_FAILED")
        }
        for (cursor in listOf("", "bad", "x".repeat(2049))) expect(call(subject, "provider=unsplash&cursor=$cursor"), 400, "INVALID_CURSOR")
        expect(call(subject, body = "{}"), 400, "VALIDATION_FAILED")
        expect(call(subject, port = disabled.webServer.port), 503, "PROVIDER_NOT_CONFIGURED", "later")
        assertEquals(before, requests.size)
    }

    /** 실제 목록과 검색의 경로·정규화·순서·페이지를 대조하고 조회 전후 DB를 비교한다. */
    @Test
    fun listsAndSearchesWithAccountBoundCursorsWithoutWrites() {
        val (subject, _) = member()
        val (other, _) = member()
        val before = databaseCounts()
        reply.set { exchange ->
            val page = exchange.requestURI.rawQuery.substringAfter("page=").substringBefore('&').toInt()
            if (page == 1) {
                exchange.responseHeaders.add("Link", """<https://example.test/untrusted?page=77>; title="photos, \"continued\""; rel="next"""")
            } else {
                exchange.responseHeaders.add("Link", """</photos?page=1>; title="last; rel=next link"; rel=prev, </other?page=2>; anchor="/other"; rel=next""")
            }
            respond(exchange, 200, list(if (page == 1) photo("z-1") else photo("last-2"), photo("same-1")))
        }
        val first = json(call(subject))
        assertEquals("/photos?page=1&per_page=20", requests.last())
        assertEquals(listOf("z-1", "same-1"), ids(first))
        val token = first["nextCursor"].asText()
        val next = json(call(subject, "provider=unsplash&q=&cursor=$token"))
        assertEquals("/photos?page=2&per_page=20", requests.last())
        assertEquals(listOf("last-2", "same-1"), ids(next))
        assertTrue(next["nextCursor"].isNull)
        val count = requests.size
        expect(call(other, "provider=unsplash&cursor=$token"), 400, "INVALID_CURSOR")
        expect(call(subject, "provider=unsplash&q=other&cursor=$token"), 400, "INVALID_CURSOR")
        expect(call(subject, "provider=unsplash&limit=30&cursor=$token"), 400, "INVALID_CURSOR")
        expect(call(subject, "provider=unsplash&cursor=${altered(token)}"), 400, "INVALID_CURSOR")
        expect(call(subject, "provider=unsplash&cursor=${first["items"][0]["selectionToken"].asText()}"), 400, "INVALID_CURSOR")
        assertEquals(count, requests.size)

        reply.set { exchange ->
            respond(exchange, 200, """{"total_pages":2,"results":${list(photo("search-1"))}}""")
        }
        val result = json(call(subject, "provider=unsplash&limit=30&q=${encoded("\uFEFF e\u0301 + & \u00a0")}"))
        assertEquals("/search/photos?page=1&per_page=30&query=é + &", URLDecoder.decode(requests.last(), Charsets.UTF_8))
        val second = json(call(subject, "provider=unsplash&limit=30&q=${encoded("é + &")}&cursor=${result["nextCursor"].asText()}"))
        assertTrue(second["nextCursor"].isNull)
        assertTrue(requests.last().startsWith("/search/photos?page=2&per_page=30"))

        reply.set { exchange -> respond(exchange, 200, """{"total_pages":0,"results":[]}""") }
        val empty = json(call(subject, "provider=unsplash&q=${encoded("🚀".repeat(50))}"))
        assertTrue(empty["items"].isEmpty)
        assertTrue(empty["nextCursor"].isNull)
        assertEquals(before, databaseCounts())
    }

    /** 실제 발급 토큰이 계정·용도·선택 자료를 결속하고 후보 응답은 공개 필드만 돌려준다. */
    @Test
    fun issuesSelectionWithPublicAttributionAndVerifiesItsScope() {
        val (subject, actor) = member()
        val search = "provider=unsplash&q=selector"
        reply.set { exchange -> respond(exchange, 200, """{"total_pages":2,"results":${list(photo("mountain-1"))}}""") }
        val response = json(call(subject, search))
        val item = response["items"].single()
        assertEquals("2026-12-12T12:10:12.345Z", item["selectionExpiresAt"].asText())
        assertEquals("https://images.unsplash.com/mountain-1?ixid=fixture", item["previewUrl"].asText())
        assertEquals("https://unsplash.com/@fixture?ref=one&utm_source=kostolany&utm_medium=referral", item["attribution"]["photographerUrl"].asText())
        assertFalse(item.has("downloadLocation"))
        val verify = app.getBean(UnsplashCapabilities::class.java)
        val token = item["selectionToken"].asText()
        val selected = verify.verifySelection(token, actor, "editor")
        assertEquals(item["providerAssetId"].asText(), selected.providerAssetId)
        assertEquals(item["previewUrl"].asText(), selected.previewUrl)
        assertEquals("https://api.unsplash.com/photos/mountain-1/download?ixid=fixture%2Bvalue", selected.downloadLocation)
        for ((invalid, owner, purpose) in listOf(Triple(altered(token), actor, "editor"), Triple(token, UUID.randomUUID(), "editor"), Triple(token, actor, "profile"), Triple(response["nextCursor"].asText(), actor, "editor"))) {
            assertEquals("INVALID_SELECTION", assertThrows(ApiFailure::class.java) { verify.verifySelection(invalid, owner, purpose) }.code)
        }
    }

    /** 공급자 장애를 빈 결과로 바꾸지 않으며 호출과 응답 본문 제한을 검증한다. */
    @Test
    fun reportsProviderFailuresWithoutFallbackOrRetries() {
        val (subject, _) = member()
        val count = requests.size
        reply.set { exchange ->
            exchange.responseHeaders.add("Retry-After", "19")
            respond(exchange, 429, "{\"internal\":\"fixture-private\"}")
        }
        expect(call(subject), 429, "RATE_LIMITED", "later", "19")
        reply.set { exchange -> respond(exchange, 429, "{}") }
        expect(call(subject), 429, "RATE_LIMITED", "later", "3600")
        reply.set { exchange ->
            exchange.responseHeaders.add("Retry-After", "Sat, 12 Dec 2026 12:00:20 GMT")
            respond(exchange, 503, "{\"internal\":\"fixture-private\"}")
        }
        expect(call(subject), 503, "PROVIDER_UNAVAILABLE", "later", "8")
        reply.set { exchange ->
            exchange.responseHeaders.add("Location", "http://127.0.0.1:${supplier.address.port}/redirected")
            respond(exchange, 302, "{}")
        }
        expect(call(subject), 502, "PROVIDER_RESPONSE_INVALID", "later")
        for (body in listOf("not-json", "[] {}", "{}", "[${" ".repeat(1048576)}]")) {
            reply.set { exchange -> respond(exchange, 200, body) }
            expect(call(subject), 502, "PROVIDER_RESPONSE_INVALID", "later")
        }
        for (field in listOf("preview", "download", "width", "largeToken", "uriEncoding")) {
            val photo = photo("invalid-1")
            when (field) {
                "preview" -> (photo["urls"] as ObjectNode).put("small", "https://images.unsplash.com.example.test/photo")
                "download" -> (photo["links"] as ObjectNode).put("download_location", "https://api.unsplash.com/photos/other/download")
                "width" -> photo.put("width", 0)
                "largeToken" -> photo.put("description", "🚀".repeat(4096))
                "uriEncoding" -> (photo["urls"] as ObjectNode).put("small", "https://images.unsplash.com/사진")
            }
            reply.set { exchange -> respond(exchange, 200, list(photo)) }
            expect(call(subject), 502, "PROVIDER_RESPONSE_INVALID", "later")
        }
        assertEquals(count + 13, requests.size)
    }

    /** 공급자가 오류 헤더 이후 본문을 끝내지 않아도 상태와 재시도 안내를 보존한다. */
    @Test
    fun preservesRetryAfterWhenProviderErrorBodyStalls() {
        val (subject, _) = member()
        val count = requests.size
        reply.set { exchange -> respond(exchange, 200, "[]") }
        assertTrue(json(call(subject))["items"].isEmpty)
        val cases = listOf(
            Triple(429, 429, "RATE_LIMITED"),
            Triple(503, 503, "PROVIDER_UNAVAILABLE"),
            Triple(200, 502, "PROVIDER_RESPONSE_INVALID"),
        )
        for ((providerStatus, status, code) in cases) {
            val release = CountDownLatch(1)
            reply.set { exchange ->
                exchange.responseHeaders.set("Content-Type", "text/plain")
                exchange.responseHeaders.set("Retry-After", "23")
                exchange.sendResponseHeaders(providerStatus, 0)
                exchange.responseBody.write('{'.code)
                exchange.responseBody.flush()
                check(release.await(10, TimeUnit.SECONDS))
            }
            try {
                expect(call(subject), status, code, "later", if (status == 502) null else "23")
            } finally {
                release.countDown()
            }
        }
        assertEquals(count + 4, requests.size)
    }

    /** 공급자 본문이 멈췄을 때 DB 거래를 붙잡지 않고 전체 시간 예산 안에 종료한다. */
    @Test
    fun boundsSupplierBodyWaitOutsideDatabaseTransaction() {
        val (subject, _) = member()
        val reached = CountDownLatch(1)
        val release = CountDownLatch(1)
        reply.set { exchange ->
            exchange.responseHeaders.set("Content-Type", "application/json")
            exchange.sendResponseHeaders(200, 0)
            exchange.responseBody.write('['.code)
            exchange.responseBody.flush()
            reached.countDown()
            check(release.await(10, TimeUnit.SECONDS))
        }
        val worker = Executors.newSingleThreadExecutor()
        val count = requests.size
        try {
            val response = worker.submit<HttpResponse<String>> { call(subject) }
            assertTrue(reached.await(5, TimeUnit.SECONDS))
            database.admin().use { admin ->
                admin.createStatement().use { statement ->
                    statement.executeQuery("SELECT count(*) FROM pg_stat_activity WHERE datname=current_database() AND usename='foundation_runtime' AND state LIKE 'idle in transaction%'").use { rows ->
                        assertTrue(rows.next())
                        assertEquals(0, rows.getInt(1))
                    }
                }
            }
            expect(response.get(6, TimeUnit.SECONDS), 503, "PROVIDER_UNAVAILABLE", "later")
            assertEquals(count + 1, requests.size)
        } finally {
            release.countDown()
            worker.shutdownNow()
            assertTrue(worker.awaitTermination(5, TimeUnit.SECONDS))
        }
    }

    /** 로컬 계정별 30회 제한과 별개 계정의 독립 슬롯을 제품 HTTP에서 확인한다. */
    @Test
    fun limitsProviderTrafficPerAccount() {
        val (subject, _) = member()
        val (other, _) = member()
        reply.set { exchange -> respond(exchange, 200, "[]") }
        val count = requests.size
        repeat(30) { assertTrue(json(call(subject))["items"].isEmpty) }
        expect(call(subject), 429, "RATE_LIMITED", "later", "48")
        assertEquals(count + 30, requests.size)
        json(call(other))
        assertEquals(count + 31, requests.size)
    }

    /** 대표 기본·최대 페이지에서 실제 상품 조회 횟수와 전송 크기를 보관한다. */
    @Test
    fun measuresDatabaseAndProviderCallsForTwentyAndThirtyPhotos() {
        val (subject, _) = member()
        reply.set { exchange ->
            val limit = exchange.requestURI.rawQuery.substringAfter("per_page=").toInt()
            respond(exchange, 200, list(*Array(limit) { photo("fixture-$it") }))
        }
        val measurements = listOf(20, 30).associateWith { limit ->
            val successful = ConcurrentLinkedQueue<String>()
            check(ReadingJdbcObservation.afterSuccessfulQuery.compareAndSet(null) { statement, _ -> successful.add(statement) })
            val jdbc = ReadingJdbcObservation.queries.get()
            val outbound = requests.size
            val response = try {
                call(subject, if (limit == 20) "provider=unsplash" else "provider=unsplash&limit=30")
            } finally {
                ReadingJdbcObservation.afterSuccessfulQuery.set(null)
            }
            assertEquals(limit, json(response)["items"].size())
            val jdbcAttempts = ReadingJdbcObservation.queries.get() - jdbc
            val supplierCalls = requests.size - outbound
            assertEquals(1, jdbcAttempts)
            assertEquals(1, successful.size)
            assertTrue(successful.single().startsWith("SELECT id, account_kind FROM app.app_user"))
            assertEquals(1, supplierCalls)
            mapOf("jdbcAttempts" to jdbcAttempts, "jdbcSuccess" to successful.size, "supplierCalls" to supplierCalls, "bytes" to response.body().toByteArray(Charsets.UTF_8).size)
        }
        val output = Path.of(System.getProperty("project.root"), "build", "reports", "asset-preparation-stage7", "candidate-regression-measurement.json")
        Files.createDirectories(output.parent)
        val environment = sql.queryForMap(
            """
            SELECT current_database() AS database,current_user AS role,current_setting('server_version') AS version,
                   current_setting('server_encoding') AS encoding,
                   has_table_privilege(current_user,'app.app_user','SELECT') AS actor_read,
                   has_schema_privilege(current_user,'app','CREATE') AS app_create,
                   has_schema_privilege(current_user,'auth','USAGE') AS auth_usage
            """.trimIndent(),
        )
        assertEquals("foundation_runtime", environment["role"])
        assertEquals("UTF8", environment["encoding"])
        assertEquals(true, environment["actor_read"])
        assertEquals(false, environment["app_create"])
        assertEquals(false, environment["auth_usage"])
        mapper.writerWithDefaultPrettyPrinter().writeValue(output.toFile(), mapOf("environment" to environment, "requests" to measurements))
    }

    /** 준비는 엄격한 JSON과 초기화된 본인만 받으며 거절한 입력을 저장하지 않는다. */
    @Test
    fun preparationRejectsInvalidInputWithoutWriting() {
        val (subject, actor) = member()
        val good = localInput()
        val previous = storageRequests.size
        expect(startPreparation(null, good.toString()), 401, "AUTH_REQUIRED")
        expect(startPreparation(subject, good.toString(), bearer = "bad"), 401, "AUTH_INVALID")
        expect(startPreparation(UUID.randomUUID(), good.toString()), 409, "ACCOUNT_NOT_INITIALIZED")
        for (field in listOf("operationId", "file", "purpose", "origin")) {
            val missing = good.deepCopy()
            missing.remove(field)
            expect(startPreparation(subject, missing.toString()), 400, "VALIDATION_FAILED")
            expect(startPreparation(subject, good.deepCopy().putNull(field).toString()), 400, "VALIDATION_FAILED")
        }
        for (field in listOf("selectionToken", "recoveryOfAssetId")) {
            expect(startPreparation(subject, good.deepCopy().putNull(field).toString()), 400, "VALIDATION_FAILED")
        }
        for (field in listOf("userId", "bucket", "path", "url", "state")) {
            expect(startPreparation(subject, good.deepCopy().put(field, "injected").toString()), 400, "VALIDATION_FAILED")
        }
        for ((key, value) in listOf("mimeType" to "\"image/gif\"", "byteSize" to "0", "byteSize" to "6291457", "byteSize" to "9007199254740992", "width" to "8193", "width" to "8000", "width" to "3.5", "height" to "\"5\"")) {
            val input = good.deepCopy()
            (input["file"] as ObjectNode).set<JsonNode>(key, mapper.readTree(value))
            if (value == "8000") (input["file"] as ObjectNode).put("height", 2001)
            expect(startPreparation(subject, input.toString()), 400, "VALIDATION_FAILED")
        }
        expect(startPreparation(subject, good.deepCopy().put("operationId", "not-uuid").toString()), 400, "VALIDATION_FAILED")
        expect(startPreparation(subject, good.toString().dropLast(1) + ",\"purpose\":\"editor\"}"), 400, "VALIDATION_FAILED")
        expect(startPreparation(subject, good.toString(), suffix = "?owner=other"), 400, "VALIDATION_FAILED")
        expect(startPreparation(subject, good.toString(), media = "text/plain"), 415, "UNSUPPORTED_MEDIA_TYPE")
        expect(startPreparation(subject, " ".repeat(65536) + good), 413, "PAYLOAD_TOO_LARGE")
        assertEquals(previous, storageRequests.size)
        assertEquals(0, preparationCount(actor))
    }

    /** 최초 로컬 준비와 같은 명령의 서명 재발급이 동일한 자산과 staging 경로를 사용한다. */
    @Test
    fun preparesLocalPhotoAndReissuesSameCapabilityPath() {
        val (subject, actor) = member()
        val (other, otherActor) = member()
        val input = localInput(origin = "camera", purpose = "profile")
        (input["file"] as ObjectNode).put("byteSize", 6291456).put("width", 8000).put("height", 2000)
        val first = measuredPreparation(subject, input, 201, "first")
        val preparation = first["preparation"]
        val id = preparation["preparationId"].asText()
        val idValue = UUID.fromString(id)
        val firstAsset = preparation["assetId"].asText()
        assertEquals("awaiting_upload", preparation["state"].asText())
        assertEquals("profile", preparation["purpose"].asText())
        assertEquals("active", preparation["protection"].asText())
        assertEquals("pending", preparation["assetAvailability"].asText())
        assertTrue(preparation["asset"].isNull)
        assertTrue(preparation["retryAt"].isNull)
        assertEquals("private-staging", first["upload"]["bucket"].asText())
        assertEquals("staging/$id/source", first["upload"]["path"].asText())
        assertEquals(storagePrefix + "staging/$id/source", storageRequests.last())
        assertFalse(first["upload"]["upsert"].asBoolean())
        assertTrue(signedToken == first["upload"]["token"].asText())
        val stored = sql.queryForMap(
            "SELECT upload_not_after,deadline_at,created_at,protection_expires_at,provider_event_state FROM app.asset_preparation WHERE id=?",
            idValue,
        )
        val created = (stored["created_at"] as java.sql.Timestamp).toInstant()
        val expires = Instant.parse(first["upload"]["expiresAt"].asText())
        assertEquals(86400, Duration.between(created, (stored["deadline_at"] as java.sql.Timestamp).toInstant()).seconds)
        assertEquals(expires.plusSeconds(10), (stored["upload_not_after"] as java.sql.Timestamp).toInstant())
        assertEquals("not_required", stored["provider_event_state"])
        val asset = sql.queryForMap("SELECT state,storage_key,mime_type FROM app.asset WHERE id=?", UUID.fromString(firstAsset))
        assertEquals("preparing", asset["state"])
        assertEquals(null, asset["storage_key"])
        assertEquals(null, asset["mime_type"])

        val replay = measuredPreparation(subject, input, 200, "replay")
        assertTrue(replay["replayed"].asBoolean())
        assertEquals(preparation, replay["preparation"])
        assertEquals(first["upload"]["path"], replay["upload"]["path"])
        val conflict = input.deepCopy().put("origin", "library")
        expect(startPreparation(subject, conflict.toString()), 409, "OPERATION_CONFLICT", "none")
        val otherResult = success(startPreparation(other, input.toString()), 201)
        assertFalse(otherResult["preparation"]["assetId"].asText() == firstAsset)
        assertEquals(1, preparationCount(actor))
        assertEquals(1, preparationCount(otherActor))
        assertEquals(0, sql.queryForObject("SELECT count(*) FROM app.command_receipt WHERE actor_id IN (?,?)", Int::class.javaObjectType, actor, otherActor))
        explainPreparationLookup(actor, UUID.fromString(input["operationId"].asText()))
    }

    /** 복구는 기존 사진의 검증 metadata를 사용하되 옛 자산과 객체 키를 되살리지 않는다. */
    @Test
    fun preparesRecoveryWithOwnerAndVerifiedMetadata() {
        val (subject, actor) = member()
        val (foreignSubject, _) = member()
        val original = insertVerifiedPhoto(actor, "deleted")
        val input = localInput().put("recoveryOfAssetId", original.toString())
        expect(startPreparation(foreignSubject, input.toString()), 404, "RESOURCE_NOT_FOUND")
        expect(startPreparation(subject, input.deepCopy().put("recoveryOfAssetId", UUID.randomUUID().toString()).toString()), 404, "RESOURCE_NOT_FOUND")
        expect(startPreparation(subject, input.deepCopy().put("purpose", "profile").toString()), 400, "VALIDATION_FAILED")
        expect(startPreparation(subject, input.deepCopy().put("origin", "camera").toString()), 400, "VALIDATION_FAILED")
        val wrong = input.deepCopy()
        (wrong["file"] as ObjectNode).put("width", 50)
        expect(startPreparation(subject, wrong.toString()), 400, "VALIDATION_FAILED")
        val result = success(startPreparation(subject, input.toString()), 201)
        val id = UUID.fromString(result["preparation"]["preparationId"].asText())
        val asset = UUID.fromString(result["preparation"]["assetId"].asText())
        assertFalse(asset == original)
        assertEquals(original, sql.queryForObject("SELECT recovery_asset_id FROM app.asset_preparation WHERE id=?", UUID::class.java, id))
        assertEquals("검증 설명", sql.queryForObject("SELECT description FROM app.asset WHERE id=?", String::class.java, asset))
        assertEquals("검증 출처", sql.queryForObject("SELECT credit FROM app.asset WHERE id=?", String::class.java, asset))
        assertEquals("deleted", sql.queryForObject("SELECT state FROM app.asset WHERE id=?", String::class.java, original))
        assertFalse(result["upload"]["path"].asText().contains(original.toString()))
        val otherOrigin = input.deepCopy().put("recoveryOfAssetId", insertVerifiedPhoto(actor, "ready").toString())
        expect(startPreparation(subject, otherOrigin.toString()), 409, "OPERATION_CONFLICT")
        assertEquals(result["preparation"], success(startPreparation(subject, input.toString()), 200)["preparation"])
    }

    /** 실제 후보 토큰으로만 외부 선택을 접수하고 만료된 옛 성공을 다시 실행하지 않는다. */
    @Test
    fun verifiesCandidateSelectionAndReplaysThroughExpiration() {
        val (subject, actor) = member()
        val (other, _) = member()
        reply.set { exchange -> respond(exchange, 200, list(photo("prepared-fixture"))) }
        val token = json(call(subject))["items"][0]["selectionToken"].asText()
        val input = externalInput(token)
        val outbound = storageRequests.size
        expect(startPreparation(other, input.toString()), 400, "INVALID_SELECTION")
        expect(startPreparation(subject, input.deepCopy().put("purpose", "profile").toString()), 400, "VALIDATION_FAILED")
        expect(startPreparation(subject, input.deepCopy().put("selectionToken", altered(token)).toString()), 400, "INVALID_SELECTION")
        expect(startPreparation(subject, input.deepCopy().put("recoveryOfAssetId", UUID.randomUUID().toString()).toString()), 400, "VALIDATION_FAILED")
        val accepted = success(startPreparation(subject, input.toString()), 201)
        assertEquals("verifying", accepted["preparation"]["state"].asText())
        assertTrue(accepted["upload"].isNull)
        val stored = sql.queryForMap(
            "SELECT provider_event_state,provider_event_attempts,provider_selection::text,staging_key,provider_event_next_attempt_at FROM app.asset_preparation WHERE actor_id=?",
            actor,
        )
        assertEquals("pending", stored["provider_event_state"])
        assertEquals(0, stored["provider_event_attempts"])
        assertEquals(null, stored["staging_key"])
        assertTrue(stored["provider_event_next_attempt_at"] is java.sql.Timestamp)
        assertEquals("prepared-fixture", mapper.readTree(stored["provider_selection"].toString())["providerAssetId"].asText())
        assertEquals(
            "https://api.unsplash.com/photos/prepared-fixture/download?ixid=fixture%2Bvalue",
            mapper.readTree(stored["provider_selection"].toString())["downloadLocation"].asText(),
        )
        (app.getBean(Clock::class.java) as AdjustableAssetFixtureClock).now = assetTime.plusSeconds(600)
        val replay = success(startPreparation(subject, input.toString()), 200)
        assertEquals(accepted["preparation"], replay["preparation"])
        expect(startPreparation(subject, input.deepCopy().put("operationId", UUID.randomUUID().toString()).toString()), 400, "SELECTION_EXPIRED", "reload")
        assertEquals(1, preparationCount(actor))
        assertEquals(outbound, storageRequests.size)
    }

    /** 접수 뒤 서명 오류나 전송 유실이 생겨도 같은 준비로 회복한다. */
    @Test
    fun recoversFromStorageErrorsWithoutNewPreparation() {
        val (subject, actor) = member()
        val input = localInput()
        val before = storageRequests.size
        expect(startPreparation(subject, input.toString(), port = disabled.webServer.port), 503, "PROVIDER_NOT_CONFIGURED", "checkOperation")
        assertEquals(before, storageRequests.size)
        val id = sql.queryForObject("SELECT id FROM app.asset_preparation WHERE actor_id=?", UUID::class.java, actor)
        assertTrue(sql.queryForObject("SELECT upload_not_after IS NOT NULL FROM app.asset_preparation WHERE id=?", Boolean::class.javaObjectType, id) == true)

        storageReply.set { exchange -> respond(exchange, 200, """{"url":"/object/upload/sign/other/private?token=fixture-private"}""") }
        expect(startPreparation(subject, input.toString()), 502, "PROVIDER_RESPONSE_INVALID", "checkOperation")
        storageReply.set { exchange ->
            exchange.responseHeaders.set("Retry-After", "19")
            respond(exchange, 429, """{"error":"fixture-private"}""")
        }
        expect(startPreparation(subject, input.toString()), 503, "PROVIDER_UNAVAILABLE", "checkOperation", "19")
        storageReply.set { exchange ->
            exchange.responseHeaders.set("Retry-After", "Sat, 12 Dec 2026 12:00:20 GMT")
            respond(exchange, 503, "{}")
        }
        expect(startPreparation(subject, input.toString()), 503, "PROVIDER_UNAVAILABLE", "checkOperation", "8")

        storageReply.set { exchange -> exchange.close() }
        expect(startPreparation(subject, input.toString()), 503, "PROVIDER_UNAVAILABLE", "checkOperation")
        storageReply.set(::signed)
        val response = startPreparation(subject, input.toString())
        val replay = success(response, 200)
        assertEquals(id.toString(), replay["preparation"]["preparationId"].asText())
        assertEquals(1, preparationCount(actor))
        assertEquals(1, storageRequests.drop(before).toSet().size)
        assertFalse(response.body().contains(storageKey))
    }

    /** 서명을 받은 뒤 DB 조회에 실패해도 이미 커밋한 같은 명령을 확인하도록 안내한다. */
    @Test
    fun reportsCommandRecoveryAfterSuccessfulSigningAndFailedReadback() {
        val (subject, actor) = member()
        val input = localInput()
        val calls = storageRequests.size
        storageReply.set { exchange ->
            admin("REVOKE SELECT ON app.asset_preparation FROM foundation_runtime")
            signed(exchange)
        }
        val failed = try {
            startPreparation(subject, input.toString())
        } finally {
            admin("GRANT SELECT ON app.asset_preparation TO foundation_runtime")
            storageReply.set(::signed)
        }

        val stored = sql.queryForMap("SELECT id,asset_id,upload_not_after FROM app.asset_preparation WHERE actor_id=?", actor)
        assertTrue(stored["upload_not_after"] is java.sql.Timestamp)
        assertFalse(failed.body().contains(signedToken))
        val recovered = success(startPreparation(subject, input.toString()), 200)
        assertEquals(stored["id"].toString(), recovered["preparation"]["preparationId"].asText())
        assertEquals(stored["asset_id"].toString(), recovered["preparation"]["assetId"].asText())
        assertEquals(1, preparationCount(actor))
        assertEquals(calls + 2, storageRequests.size)
        assertEquals(1, storageRequests.drop(calls).toSet().size)
        expect(failed, 503, "WRITE_RETRY_REQUIRED", "checkOperation")
    }

    /** 앱 연결이 끊겨 응답을 못 받아도 같은 요청으로 첫 준비와 경로를 복구한다. */
    @Test
    fun recoversCommittedPreparationAfterClientDisconnects() {
        val (subject, actor) = member()
        val input = localInput()
        val reached = CountDownLatch(1)
        val release = CountDownLatch(1)
        val calls = storageRequests.size
        storageReply.set { exchange ->
            reached.countDown()
            check(release.await(8, TimeUnit.SECONDS))
            signed(exchange)
        }
        val stored = try {
            Socket().use { socket ->
                socket.connect(InetSocketAddress("127.0.0.1", app.webServer.port), 3000)
                socket.setSoLinger(true, 0)
                val body = input.toString().toByteArray(Charsets.UTF_8)
                val header = "POST $preparationPath HTTP/1.1\r\nHost: 127.0.0.1\r\nAuthorization: Bearer ${token(subject)}\r\n" +
                    "Content-Type: application/json\r\nContent-Length: ${body.size}\r\nConnection: close\r\n\r\n"
                socket.getOutputStream().apply {
                    write(header.toByteArray(Charsets.US_ASCII))
                    write(body)
                    flush()
                }
                assertTrue(reached.await(5, TimeUnit.SECONDS))
                sql.queryForMap("SELECT id,asset_id,staging_key FROM app.asset_preparation WHERE actor_id=? AND upload_not_after IS NOT NULL", actor)
            }
        } finally {
            storageReply.set(::signed)
            release.countDown()
        }

        val recovered = success(startPreparation(subject, input.toString()), 200)
        assertEquals(stored["id"].toString(), recovered["preparation"]["preparationId"].asText())
        assertEquals(stored["asset_id"].toString(), recovered["preparation"]["assetId"].asText())
        assertEquals(stored["staging_key"], recovered["upload"]["path"].asText())
        assertEquals(1, preparationCount(actor))
        assertEquals(calls + 2, storageRequests.size)
    }

    /** 느린 성공 본문은 외부 예산 안에서 종료하고 기존 접수를 재확인한다. */
    @Test
    fun recoversSamePreparationAfterStorageTimeout() {
        val (subject, actor) = member()
        val input = localInput()
        val reached = CountDownLatch(1)
        val release = CountDownLatch(1)
        storageReply.set { exchange ->
            exchange.responseHeaders.set("Content-Type", "application/json")
            exchange.sendResponseHeaders(200, 0)
            exchange.responseBody.write('{'.code)
            exchange.responseBody.flush()
            reached.countDown()
            check(release.await(16, TimeUnit.SECONDS))
        }
        val worker = Executors.newSingleThreadExecutor()
        try {
            val pending = worker.submit<HttpResponse<String>> { startPreparation(subject, input.toString()) }
            assertTrue(reached.await(5, TimeUnit.SECONDS))
            assertFalse(pending.isDone)
            assertEquals(1, preparationCount(actor))
            expect(pending.get(13, TimeUnit.SECONDS), 503, "PROVIDER_UNAVAILABLE", "checkOperation")
        } finally {
            release.countDown()
            worker.shutdownNow()
            assertTrue(worker.awaitTermination(5, TimeUnit.SECONDS))
        }
        storageReply.set(::signed)
        success(startPreparation(subject, input.toString()), 200)
        assertEquals(1, preparationCount(actor))
    }

    /** 업로드 창 부족과 기한 경과를 구분하고 terminal 명령을 재발급하지 않는다. */
    @Test
    fun observesClosedWindowAndExpiresPreparationAtomically() {
        val (subject, actor) = member()
        val input = localInput()
        val start = success(startPreparation(subject, input.toString()), 201)["preparation"]
        val id = UUID.fromString(start["preparationId"].asText())
        val asset = UUID.fromString(start["assetId"].asText())
        val before = storageRequests.size
        moveDeadline(id, 7199)
        expect(startPreparation(subject, input.toString()), 409, "UPLOAD_WINDOW_CLOSED", "none")
        assertEquals("awaiting_upload", sql.queryForObject("SELECT state FROM app.asset_preparation WHERE id=?", String::class.java, id))
        moveDeadline(id, 0)

        sql.update("UPDATE app.asset SET version=9007199254740991 WHERE id=?", asset)
        expect(startPreparation(subject, input.toString()), 409, "VERSION_EXHAUSTED")
        assertEquals("active", sql.queryForObject("SELECT protection_state FROM app.asset_preparation WHERE id=?", String::class.java, id))
        sql.update("UPDATE app.asset SET version=1 WHERE id=?", asset)

        val terminal = success(startPreparation(subject, input.toString()), 200)
        assertTrue(terminal["upload"].isNull)
        val current = terminal["preparation"]
        assertEquals("failed", current["state"].asText())
        assertEquals("unavailable", current["assetAvailability"].asText())
        assertEquals("expired", current["protection"].asText())
        assertEquals(2, current["version"].asInt())
        assertEquals("PREPARATION_EXPIRED", current["errorCode"].asText())
        assertEquals("failed", sql.queryForObject("SELECT state FROM app.asset WHERE id=?", String::class.java, asset))
        assertEquals(current, success(startPreparation(subject, input.toString()), 200)["preparation"])
        assertEquals(1, preparationCount(actor))
        assertEquals(before, storageRequests.size)
    }

    /** 서명 요청 중에는 잠금을 풀고 동시 확인이 시작됐으면 늦은 권한을 응답에서 제외한다. */
    @Test
    fun doesNotHoldLocksOrExposeCapabilityAfterConfirmationWins() {
        val (subject, actor) = member()
        val input = localInput()
        val reached = CountDownLatch(1)
        val release = CountDownLatch(1)
        storageReply.set { exchange ->
            reached.countDown()
            check(release.await(8, TimeUnit.SECONDS))
            signed(exchange)
        }
        val worker = Executors.newSingleThreadExecutor()
        try {
            val pending = worker.submit<HttpResponse<String>> { startPreparation(subject, input.toString()) }
            assertTrue(reached.await(5, TimeUnit.SECONDS))
            assertFalse(pending.isDone)
            database.admin().use { admin ->
                admin.autoCommit = false
                admin.createStatement().use { statement ->
                    statement.execute("SET LOCAL lock_timeout='750ms'")
                    statement.executeQuery("SELECT count(*) FROM pg_stat_activity WHERE datname=current_database() AND usename='foundation_runtime' AND state LIKE 'idle in transaction%'").use {
                        assertTrue(it.next())
                        assertEquals(0, it.getInt(1))
                    }
                    statement.executeQuery("SELECT id FROM app.app_user WHERE id='$actor' FOR NO KEY UPDATE").use { assertTrue(it.next()) }
                    assertEquals(
                        1,
                        statement.executeUpdate("UPDATE app.asset_preparation SET state='verifying',version=version+1,next_attempt_at=clock_timestamp() WHERE actor_id='$actor' AND upload_not_after IS NOT NULL"),
                    )
                }
                admin.commit()
            }
            release.countDown()
            val actual = success(pending.get(7, TimeUnit.SECONDS), 201)
            assertTrue(actual["upload"].isNull)
            assertEquals("verifying", actual["preparation"]["state"].asText())
            val count = storageRequests.size
            assertEquals(actual["preparation"], success(startPreparation(subject, input.toString()), 200)["preparation"])

            val asset = UUID.fromString(actual["preparation"]["assetId"].asText())
            sql.update(
                """
                UPDATE app.asset SET state='ready',storage_bucket='private-final',storage_key='fixture/'||id,
                    mime_type='image/jpeg',byte_size=1234,width=100,height=100,sha256=decode(repeat('ab',32),'hex'),ready_at=clock_timestamp()
                WHERE id=?
                """.trimIndent(),
                asset,
            )
            sql.update("UPDATE app.asset_preparation SET state='ready',version=version+1,completed_at=clock_timestamp(),next_attempt_at=NULL WHERE actor_id=?", actor)
            val ready = success(startPreparation(subject, input.toString()), 200)
            assertEquals("available", ready["preparation"]["assetAvailability"].asText())
            assertEquals("ready", ready["preparation"]["asset"]["state"].asText())
            assertTrue(ready["upload"].isNull)
            sql.update("UPDATE app.asset SET state='deleted',deleted_at=clock_timestamp() WHERE id=?", asset)
            val removed = success(startPreparation(subject, input.toString()), 200)
            assertEquals("ready", removed["preparation"]["state"].asText())
            assertEquals("unavailable", removed["preparation"]["assetAvailability"].asText())
            assertTrue(removed["preparation"]["asset"].isNull)
            assertTrue(removed["upload"].isNull)
            assertEquals(count, storageRequests.size)
        } finally {
            release.countDown()
            worker.shutdownNow()
            assertTrue(worker.awaitTermination(5, TimeUnit.SECONDS))
        }
    }

    /** 독립 DB 잠금에서 두 최초 명령을 만나게 해 하나의 준비만 남는지 확인한다. */
    @Test
    fun serializesIdenticalAndConflictingFirstRequests() {
        for (different in listOf(false, true)) {
            val (subject, actor) = member()
            val input = localInput()
            val second = if (different) input.deepCopy().put("origin", "camera") else input
            val pool = Executors.newFixedThreadPool(2)
            try {
                database.admin().use { blocker ->
                    blocker.autoCommit = false
                    val blockerPid = blocker.createStatement().use { statement ->
                        statement.executeQuery("SELECT pg_backend_pid()").use {
                            assertTrue(it.next())
                            it.getInt(1)
                        }
                    }
                    blocker.createStatement().use { statement ->
                        statement.executeQuery("SELECT id FROM app.app_user WHERE id='$actor' FOR NO KEY UPDATE").use { assertTrue(it.next()) }
                    }
                    val start = CountDownLatch(1)
                    val first = pool.submit<HttpResponse<String>> {
                        check(start.await(5, TimeUnit.SECONDS))
                        startPreparation(subject, input.toString())
                    }
                    val next = pool.submit<HttpResponse<String>> {
                        check(start.await(5, TimeUnit.SECONDS))
                        startPreparation(subject, second.toString())
                    }
                    start.countDown()
                    awaitDatabaseWait(blockerPid, 2)
                    assertFalse(first.isDone || next.isDone)
                    blocker.commit()
                    val results = listOf(first.get(12, TimeUnit.SECONDS), next.get(12, TimeUnit.SECONDS)).sortedBy { it.statusCode() }
                    val winner = if (different) results[0] else results[1]
                    val accepted = success(winner, 201)
                    if (different) {
                        expect(results[1], 409, "OPERATION_CONFLICT")
                    } else {
                        assertEquals(accepted["preparation"], success(results[0], 200)["preparation"])
                    }
                }
                assertEquals(1, preparationCount(actor))
                assertEquals(1, sql.queryForObject("SELECT count(*) FROM app.asset WHERE uploader_id=?", Int::class.javaObjectType, actor))
            } finally {
                pool.shutdownNow()
                assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS))
            }
        }
    }

    /** 준비 저장과 지연 커밋 실패에서 자산과 선택 기록을 함께 롤백한다. */
    @Test
    fun rollsBackAssetAndSelectionWhenPreparationCannotCommit() {
        val (subject, actor) = member()
        reply.set { exchange -> respond(exchange, 200, list(photo("rollback-fixture"))) }
        val token = json(call(subject))["items"][0]["selectionToken"].asText()
        val input = externalInput(token)
        val before = storageRequests.size
        admin("CREATE FUNCTION app.test_preparation_rollback() RETURNS trigger LANGUAGE plpgsql AS 'BEGIN RAISE EXCEPTION USING ERRCODE=''23514'', MESSAGE=''fixture-private''; END'")
        try {
            for (trigger in listOf("CREATE TRIGGER test_preparation_rollback BEFORE INSERT ON app.asset_preparation", "CREATE CONSTRAINT TRIGGER test_preparation_rollback AFTER INSERT ON app.asset_preparation DEFERRABLE INITIALLY DEFERRED")) {
                admin("$trigger FOR EACH ROW WHEN (NEW.actor_id='$actor') EXECUTE FUNCTION app.test_preparation_rollback()")
                try {
                    expect(startPreparation(subject, input.toString()), 500, "INTERNAL_ERROR", "checkOperation")
                    assertEquals(0, preparationCount(actor))
                    assertEquals(0, sql.queryForObject("SELECT count(*) FROM app.asset WHERE uploader_id=?", Int::class.javaObjectType, actor))
                } finally {
                    admin("DROP TRIGGER test_preparation_rollback ON app.asset_preparation")
                }
            }
        } finally {
            admin("DROP FUNCTION app.test_preparation_rollback()")
        }
        success(startPreparation(subject, input.toString()), 201)
        assertEquals(1, preparationCount(actor))
        assertEquals(before, storageRequests.size)
    }

    /** 준비 호출 제한은 사진 후보 예산과 별개로 같은 계정에만 적용한다. */
    @Test
    fun limitsPreparationRequestsPerAccount() {
        val (subject, actor) = member()
        val (other, _) = member()
        val input = localInput()
        success(startPreparation(subject, input.toString()), 201)
        repeat(9) { success(startPreparation(subject, input.toString()), 200) }
        val before = storageRequests.size
        expect(startPreparation(subject, input.toString()), 429, "RATE_LIMITED", "later", "48")
        reply.set { exchange -> respond(exchange, 200, "[]") }
        assertTrue(json(call(subject))["items"].isEmpty)
        assertEquals(before, storageRequests.size)
        expect(startPreparation(other, input.toString(), port = disabled.webServer.port), 503, "PROVIDER_NOT_CONFIGURED", "checkOperation")
        assertEquals(1, preparationCount(actor))
    }

    /** 시험 대역이 발급 대상의 상대 주소와 토큰을 반환한다. */
    private fun signed(exchange: HttpExchange) {
        val path = exchange.requestURI.rawPath.removePrefix("/storage/v1")
        respond(exchange, 200, mapper.writeValueAsString(mapOf("url" to "$path?token=$signedToken", "token" to signedToken)))
    }

    /** 실제 MVC 준비 요청과 계약 검증 표본을 수집한다. */
    private fun startPreparation(
        subject: UUID?,
        input: String,
        bearer: String? = subject?.let(::token),
        port: Int = app.webServer.port,
        suffix: String = "",
        media: String = "application/json",
    ): HttpResponse<String> {
        val uri = URI("http://127.0.0.1:$port$preparationPath$suffix")
        val request = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(15)).header("Content-Type", media).POST(HttpRequest.BodyPublishers.ofString(input))
        if (bearer != null) request.header("Authorization", "Bearer $bearer")
        val response = client.send(request.build(), HttpResponse.BodyHandlers.ofString())
        val successful = response.statusCode() in 200..201
        observations.add(
            mapOf("path" to preparationPath, "method" to "post", "status" to response.statusCode(), "request" to if (successful) mapper.readTree(input) else null, "response" to mapper.readTree(response.body())),
        )
        return response
    }

    /** 요청 진단 식별자·캐시 범위·비밀 비노출을 확인한 정상 준비를 읽는다. */
    private fun success(response: HttpResponse<String>, status: Int): JsonNode {
        assertEquals(status, response.statusCode())
        assertEquals("private, no-store", response.headers().firstValue("Cache-Control").orElseThrow())
        assertTrue(response.headers().firstValue("X-Request-Id").isPresent)
        assertFalse(response.body().contains(storageKey) || response.body().contains(accessKey))
        return mapper.readTree(response.body())
    }

    /** 서버 원본을 주입하지 않는 로컬 준비 요청을 구성한다. */
    private fun localInput(origin: String = "library", purpose: String = "editor"): ObjectNode = mapper.createObjectNode().put("operationId", UUID.randomUUID().toString()).put("purpose", purpose).put("origin", origin)
        .also { it.putObject("file").put("mimeType", "image/jpeg").put("byteSize", 1234).put("width", 100).put("height", 100) }

    /** 편집기 외부 선택의 고정 입력을 구성한다. */
    private fun externalInput(token: String): ObjectNode = mapper.createObjectNode().put("operationId", UUID.randomUUID().toString()).put("purpose", "editor").put("origin", "unsplash").put("selectionToken", token)

    /** 별도 연결에서 관찰한 본인 준비 행 수를 읽는다. */
    private fun preparationCount(actor: UUID): Int = checkNotNull(sql.queryForObject("SELECT count(*) FROM app.asset_preparation WHERE actor_id=?", Int::class.javaObjectType, actor))

    /** 격리 DB에서만 실패 지점과 잠금을 설치한다. */
    private fun admin(statement: String) {
        database.admin().use { connection -> connection.createStatement().use { it.execute(statement) } }
    }

    /** 검증 이력이 남은 로컬 자산을 전용 DB에 조성한다. */
    private fun insertVerifiedPhoto(actor: UUID, state: String): UUID {
        val id = UUID.randomUUID()
        sql.update(
            """
            INSERT INTO app.asset(id,uploader_id,purpose,origin,state,storage_bucket,storage_key,mime_type,byte_size,width,height,sha256,description,credit,ready_at,deleted_at)
            VALUES (?,?,'editor','library',?,'private-final',?,'image/jpeg',1234,100,100,decode(repeat('ab',32),'hex'),'검증 설명','검증 출처',clock_timestamp(),
                    CASE WHEN ?='deleted' THEN clock_timestamp() END)
            """.trimIndent(),
            id,
            actor,
            state,
            "fixture/$id",
            state,
        )
        return id
    }

    /** 기존 24시간 제약을 유지하며 전용 시험에서만 현재 준비의 마감을 이동한다. */
    private fun moveDeadline(id: UUID, remainingSeconds: Int) {
        assertEquals(
            1,
            sql.update(
                """
                WITH timing AS (SELECT date_trunc('milliseconds',clock_timestamp())+make_interval(secs=>?) AS deadline)
                UPDATE app.asset_preparation
                SET deadline_at=timing.deadline,protection_expires_at=timing.deadline,created_at=timing.deadline-interval '24 hours'
                FROM timing WHERE id=?
                """.trimIndent(),
                remainingSeconds,
                id,
            ),
        )
    }

    /** PostgreSQL 실제 잠금 계보에서 동시에 대기하는 HTTP 거래를 확인한다. */
    private fun awaitDatabaseWait(blocker: Int, count: Int) {
        val until = System.nanoTime() + TimeUnit.SECONDS.toNanos(5)
        database.admin().use { connection ->
            connection.prepareStatement(
                """
                WITH RECURSIVE waiting(pid) AS (
                    SELECT ?::integer
                    UNION
                    SELECT a.pid FROM pg_stat_activity a JOIN waiting w ON w.pid=ANY(pg_blocking_pids(a.pid))
                    WHERE a.datname=current_database() AND a.usename='foundation_runtime' AND a.wait_event_type='Lock'
                )
                SELECT count(*)-1 FROM waiting
                """.trimIndent(),
            ).use { query ->
                query.setInt(1, blocker)
                do {
                    val waiting = query.executeQuery().use {
                        assertTrue(it.next())
                        it.getInt(1)
                    }
                    if (waiting >= count) return
                    Thread.onSpinWait()
                } while (System.nanoTime() < until)
            }
        }
        error("Preparation transactions did not reach the PostgreSQL lock")
    }

    /** 첫 준비와 재확인의 실제 JDBC 시도 및 대역 호출과 응답 크기를 기록한다. */
    private fun measuredPreparation(subject: UUID, input: ObjectNode, status: Int, name: String): JsonNode {
        val queries = ReadingJdbcObservation.queries.get()
        val updates = ReadingJdbcObservation.updates.get()
        val outbound = storageRequests.size
        check(
            ReadingJdbcObservation.afterSuccessfulQuery.compareAndSet(null) { query, _ ->
                if (query.startsWith("SELECT p.id,p.operation_id") && !query.endsWith("FOR NO KEY UPDATE OF p")) preparationLookupSql.set(query)
            },
        )
        val response = try {
            startPreparation(subject, input.toString())
        } finally {
            ReadingJdbcObservation.afterSuccessfulQuery.set(null)
        }
        val calls = storageRequests.size - outbound
        val reads = ReadingJdbcObservation.queries.get() - queries
        val writes = ReadingJdbcObservation.updates.get() - updates
        assertEquals(1, calls)
        assertTrue(reads in 1..10)
        assertEquals(if (status == 201) 3 else 1, writes)
        println("AST-002 $name jdbcReads=$reads jdbcWrites=$writes storage=$calls bytes=${response.body().toByteArray().size}")
        return success(response, status)
    }

    /** 대표 합성 자료에서 본인 operation 유일 키의 현재 실행 계획을 확인한다. */
    private fun explainPreparationLookup(actor: UUID, operation: UUID) {
        sql.update(
            """
            WITH rows AS (
                INSERT INTO app.asset(id,uploader_id,purpose,origin)
                SELECT gen_random_uuid(),?,'editor','library' FROM generate_series(1,2400) RETURNING id,uploader_id
            )
            INSERT INTO app.asset_preparation(id,actor_id,asset_id,operation_id,request_fingerprint,purpose,state,staging_bucket,staging_key,
              declared_mime,declared_size,declared_width,declared_height,transform_version,deadline_at,protection_expires_at)
            SELECT gen_random_uuid(),uploader_id,id,gen_random_uuid(),decode(repeat('ab',32),'hex'),'editor','awaiting_upload','private-staging','fixture/'||id,
              'image/jpeg',1234,100,100,1,CURRENT_TIMESTAMP+interval '24 hours',CURRENT_TIMESTAMP+interval '24 hours' FROM rows
            """.trimIndent(),
            actor,
        )
        admin("ANALYZE app.asset_preparation")
        val plan = sql.queryForList(
            "EXPLAIN (ANALYZE, BUFFERS, FORMAT JSON) " + checkNotNull(preparationLookupSql.get()),
            actor,
            operation,
        ).first().values.first().toString()
        assertTrue(plan.contains("db_ast_02_11"))
        val output = Path.of(System.getProperty("project.root"), "build", "reports", "asset-preparation-stage7", "lookup-plan.json")
        Files.createDirectories(output.parent)
        Files.writeString(output, plan)
    }

    /** 전용 계정과 기존 SQL의 FK·스키마 제약만 사용한다. */
    private fun member(): Pair<UUID, UUID> {
        val subject = UUID.randomUUID()
        val actor = UUID.randomUUID()
        database.admin().use { admin ->
            admin.prepareStatement("INSERT INTO auth.users(id) VALUES (?)").use { insert ->
                insert.setObject(1, subject)
                insert.executeUpdate()
            }
        }
        sql.update("INSERT INTO app.app_user(id,auth_subject) VALUES (?,?)", actor, subject)
        sql.update("INSERT INTO app.profile(user_id,name) VALUES (?,'합성 작성자')", actor)
        return subject to actor
    }

    /** 현재 테스트 시각에서만 유효한 RS256 합성 앱 JWT를 만든다. */
    private fun token(subject: UUID): String {
        val claims = JWTClaimsSet.Builder().issuer(issuer).subject(subject.toString()).audience("authenticated")
            .expirationTime(Date.from(assetTime.plusSeconds(3600))).claim("session_id", UUID.randomUUID().toString())
            .claim("role", "authenticated").claim("is_anonymous", false).build()
        return SignedJWT(JWSHeader.Builder(JWSAlgorithm.RS256).keyID(key.keyID).build(), claims).also { it.sign(RSASSASigner(key)) }.serialize()
    }

    /** 공급자 자료나 토큰을 파일에 저장하지 않고 실제 응답을 스키마 검사기에 전달한다. */
    private fun call(subject: UUID? = null, query: String = "provider=unsplash", bearer: String? = subject?.let(::token), body: String? = null, port: Int = app.webServer.port): HttpResponse<String> {
        val uri = URI("http://127.0.0.1:$port/v1/assets/image-candidates" + if (query.isEmpty()) "" else "?$query")
        val request = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(10))
        if (bearer != null) request.header("Authorization", "Bearer $bearer")
        if (body == null) request.GET() else request.header("Content-Type", "application/json").method("GET", HttpRequest.BodyPublishers.ofString(body))
        val response = client.send(request.build(), HttpResponse.BodyHandlers.ofString())
        observations.add(mapOf("path" to uri.path, "method" to "get", "query" to uri.rawQuery, "status" to response.statusCode(), "response" to mapper.readTree(response.body())))
        return response
    }

    /** 응답의 캐시·진단 헤더를 검증하고 민감한 값 없이 오류 코드를 비교한다. */
    private fun expect(response: HttpResponse<String>, status: Int, code: String, retry: String? = null, after: String? = null) {
        assertEquals(status, response.statusCode())
        val body = mapper.readTree(response.body())
        assertEquals(code, body["code"].asText())
        assertEquals(response.headers().firstValue("X-Request-Id").orElseThrow(), body["requestId"].asText())
        assertEquals("private, no-store", response.headers().firstValue("Cache-Control").orElseThrow())
        assertEquals(after, response.headers().firstValue("Retry-After").orElse(null))
        if (retry != null) assertEquals(retry, body["retry"].asText())
        assertFalse(response.body().contains(accessKey) || response.body().contains("fixture-private"))
    }

    /** 캐시가 금지된 성공만 공개 후보 JSON으로 해석한다. */
    private fun json(response: HttpResponse<String>): JsonNode {
        assertEquals(200, response.statusCode())
        assertEquals("private, no-store", response.headers().firstValue("Cache-Control").orElseThrow())
        assertFalse(response.body().contains(accessKey))
        return mapper.readTree(response.body())
    }

    /** 기존 업로드·준비·보호·참조·기록 테이블의 행 수를 검증한다. */
    private fun databaseCounts(): List<Int?> = listOf("asset", "asset_preparation", "asset_hold", "asset_hold_item", "document_reference", "command_receipt", "outbox_event")
        .map { table -> sql.queryForObject("SELECT count(*) FROM app.$table", Int::class.java) }

    /** 공식 공급자 구조를 따르는 합성 사진 한 장을 만든다. */
    private fun photo(id: String): ObjectNode = mapper.readTree(
        """{"id":"$id","width":1200,"height":800,"description":null,"alt_description":"합성 사진","user":{"name":"Fixture Photographer","links":{"html":"https://unsplash.com/@fixture?utm_source=stale&ref=one"}},"urls":{"small":"https://images.unsplash.com/$id?ixid=fixture"},"links":{"download_location":"https://api.unsplash.com/photos/$id/download?ixid=fixture%2Bvalue"}}""",
    ) as ObjectNode

    /** 대역 사진 여러 장을 주어진 순서의 JSON 배열로 보낸다. */
    private fun list(vararg photos: ObjectNode): String = mapper.writeValueAsString(photos)

    /** 비어 있거나 여러 항목이 있는 후보의 순서를 식별자로 비교한다. */
    private fun ids(page: JsonNode): List<String> = page["items"].map { it["providerAssetId"].asText() }

    /** 동일한 본문에서 서명 바이트만 변조해 위조 거절을 재현한다. */
    private fun altered(token: String): String {
        val signature = token.substringAfter('.')
        val first = if (signature[0] == 'A') 'B' else 'A'
        return "${token.substringBefore('.')}.$first${signature.drop(1)}"
    }

    /** 질의 문자열 예약 문자를 하나의 값으로 인코딩한다. */
    private fun encoded(value: String): String = URLEncoder.encode(value, Charsets.UTF_8)

    /** 공급자 대역에서 상태와 제한된 합성 JSON 응답을 전송한다. */
    private fun respond(exchange: HttpExchange, status: Int, body: String) {
        val bytes = body.toByteArray(Charsets.UTF_8)
        exchange.responseHeaders.set("Content-Type", "application/json")
        exchange.sendResponseHeaders(status, bytes.size.toLong())
        exchange.responseBody.use { it.write(bytes) }
    }

    /** 기존 검증기에 실제 표본을 넘기고 형식 위반 반례도 검사하게 한다. */
    private fun verifyOpenApi() {
        val process = ProcessBuilder("node", "validation/draft-contract.cjs").directory(Path.of(System.getProperty("project.root")).toFile()).redirectErrorStream(true).start()
        try {
            process.outputStream.use { it.write(mapper.writeValueAsBytes(observations.toList())) }
            assertTrue(process.waitFor(15, TimeUnit.SECONDS))
            val evidence = process.inputStream.bufferedReader().readText()
            assertEquals(0, process.exitValue(), evidence)
            println(evidence.trim())
        } finally {
            process.destroyForcibly()
        }
    }
}

/** 인증·선택 만료·계정 한도가 시스템 시각의 분 경계에 의존하지 않게 한다. */
@TestConfiguration(proxyBeanMethods = false)
class AssetFixtureClock {
    /** 제한 검증과 JWT의 동시 시각을 고정한다. */
    @Bean
    @Primary
    fun assetClock(): Clock = AdjustableAssetFixtureClock()
}

/** 만료 경계만 진행시키되 실제 DB 시각과 분리한 JVM 시계를 제공한다. */
private class AdjustableAssetFixtureClock : Clock() {
    @Volatile var now: Instant = assetTime

    /** 제어 시각의 표준 시간대를 사용한다. */
    override fun getZone(): ZoneId = ZoneOffset.UTC

    /** 시간대가 바뀌어도 같은 시험 시점을 사용한다. */
    override fun withZone(zone: ZoneId): Clock = Clock.fixed(now, zone)

    /** 시험이 정한 현재 시점을 반환한다. */
    override fun instant(): Instant = now
}

/** 공급자 HTTP-date와 선택 시각을 밀리초 단위까지 비교한다. */
private val assetTime = Instant.parse("2026-12-12T12:00:12.345Z")
