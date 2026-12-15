package com.kostolany.assets

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.databind.node.ObjectNode
import com.kostolany.foundation.IsolatedDatabase
import com.kostolany.reading.ReadingJdbcObservation
import com.kostolany.reading.ReadingTestApplication
import com.kostolany.server.assets.application.LocalPhotoVerificationWorker
import com.kostolany.server.assets.application.UnsplashPreparationWorker
import com.kostolany.server.assets.application.UnsplashUsage
import com.kostolany.server.assets.application.UnsplashUsageResult
import com.kostolany.server.assets.application.UnsplashUsageWorker
import com.kostolany.server.assets.infrastructure.UnsplashCapabilities
import com.kostolany.server.assets.infrastructure.UnsplashWorkKey
import com.kostolany.server.shared.api.ApiFailure
import com.nimbusds.jose.JWSAlgorithm
import com.nimbusds.jose.JWSHeader
import com.nimbusds.jose.crypto.MACSigner
import com.nimbusds.jose.crypto.RSASSASigner
import com.nimbusds.jose.jwk.JWKSet
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator
import com.nimbusds.jwt.JWTClaimsSet
import com.nimbusds.jwt.SignedJWT
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertAll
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
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Base64
import java.util.Date
import java.util.HexFormat
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import javax.imageio.ImageIO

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
    private val rawAlphaWebp = Base64.getDecoder().decode("UklGRlQAAABXRUJQVlA4WAoAAAAQAAAAAQAAAAAAQUxQSAMAAAAAWngAVlA4ICoAAACQAQCdASoCAAEAAgA0JYgCdLoAA5gA/vDH53VGOdr1Iwxdj/igFI4k4AA=")
    private val storageRequests = ConcurrentLinkedQueue<String>()
    private val preparationLookupSql = AtomicReference<String>()
    private val storageReply = AtomicReference<(HttpExchange) -> Unit>(::signed)
    private val objects = ConcurrentHashMap<String, ByteArray>()
    private val objectCalls = ConcurrentLinkedQueue<Pair<String, String>>()
    private val onObject = AtomicReference<(HttpExchange) -> Boolean>({ false })
    private val storageThreads = Executors.newFixedThreadPool(6)
    private val signedToken = UUID.randomUUID().toString()
    private val preparationPath = "/v1/me/asset-preparations"
    private val storagePrefix = "/storage/v1/object/upload/sign/private-staging/"
    private val readPrefix = "/storage/v1/object/sign/"
    private val readStorageKey = SecureRandom().generateSeed(32)
    private val friendKey = SecureRandom().generateSeed(32)
    private val readCalls = ConcurrentLinkedQueue<String>()
    private val readReply = AtomicReference<(HttpExchange) -> Unit>({ respond(it, 200, readSignature(it)) })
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
        supplier.createContext("/storage/v1/object/", ::serveObject)
        supplier.createContext(readPrefix) { exchange ->
            exchange.use {
                readCalls.add(exchange.requestURI.rawPath)
                if (exchange.requestMethod == "POST" && exchange.requestURI.rawQuery == null &&
                    exchange.requestHeaders.getFirst("apikey") == storageKey && exchange.requestHeaders.getFirst("x-upsert") == null &&
                    exchange.requestBody.use { it.readAllBytes().decodeToString() } == "{\"expiresIn\":60}"
                ) {
                    readReply.get().invoke(exchange)
                } else {
                    respond(exchange, 400, "{}")
                }
            }
        }
        supplier.executor = storageThreads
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
    private fun launch(key: String, scheduled: Boolean = false, unsplashScheduled: Boolean = false, supplierPort: Int = supplier.address.port): ServletWebServerApplicationContext {
        val db = database.runtimeProperties()
        val server = SpringApplicationBuilder(ReadingTestApplication::class.java, AssetFixtureClock::class.java).profiles("test").initializers({ context ->
            context.environment.propertySources.addFirst(MapPropertySource("asset-fixture-provider", mapOf("app.unsplash.access-key" to key, "app.storage-signing.api-key" to if (key.isEmpty()) "" else storageKey)))
        }).properties(
            mapOf(
                "app.database.url" to db.url, "app.database.username" to db.username, "app.database.password" to db.password,
                "app.auth.issuer" to issuer, "app.auth.jwks" to "$issuer/keys", "app.auth.audience" to "authenticated", "app.auth.algorithms" to "RS256",
                "app.auth-user.publishable-key" to "sb_publishable_synthetic",
                "app.pagination.signing-key" to Base64.getEncoder().encodeToString(SecureRandom().generateSeed(32)),
                "app.friend-links.keys.assetfixture" to Base64.getEncoder().encodeToString(friendKey),
            ),
        ).run("--server.port=0", "--server.address=127.0.0.1", "--app.unsplash.origin=http://127.0.0.1:$supplierPort", "--app.unsplash.request-timeout-millis=1500", "--app.storage-signing.origin=http://127.0.0.1:${supplier.address.port}", "--app.asset-verification.scheduled=$scheduled", "--app.asset-verification.unsplash-scheduled=$unsplashScheduled") as ServletWebServerApplicationContext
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
            storageThreads.shutdownNow()
            jwks.stop(0)
            client.shutdownNow()
            if (::database.isInitialized) database.close()
        }
    }

    /** 대역의 응답과 인증·선택 시계를 매 시험 뒤 초기화한다. */
    @AfterEach
    fun resetPreparationFixtures() {
        storageReply.set(::signed)
        readReply.set { respond(it, 200, readSignature(it)) }
        readCalls.clear()
        onObject.set { false }
        objects.clear()
        objectCalls.clear()
        if (::sql.isInitialized) sql.update("UPDATE app.asset_preparation SET next_attempt_at=NULL WHERE confirmation_operation_id IS NOT NULL AND state='verifying'")
        if (::sql.isInitialized) sql.update("UPDATE app.asset_preparation SET next_attempt_at=NULL WHERE provider_event_state<>'not_required' AND state='verifying'")
        if (::sql.isInitialized) sql.update("UPDATE app.asset_preparation SET provider_event_next_attempt_at=clock_timestamp()+interval '31 days' WHERE provider_event_state='pending'")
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

    /** 외부 준비 완료 뒤 공개된 링크와 출처를 사용하고 기존 편집 경로에 연결한다. */
    @Test
    fun unsplashWorkerPreparesExternalAssetForEditingAndReading() {
        val (subject, _) = member()
        val (other, _) = member()
        val (input, accepted) = chooseUnsplash(subject, "external-ready")
        val id = accepted["preparationId"].asText()
        val asset = UUID.fromString(accepted["assetId"].asText())
        val external = holdExternalCounts()
        reply.set { exchange -> respond(exchange, 200, photo("external-ready").toString()) }
        assertEquals("verifying", success(assetCall(subject, id), 200)["state"].asText())
        assertTrue(app.getBean(UnsplashPreparationWorker::class.java).runOnce())
        val ready = success(assetCall(subject, id), 200)
        assertEquals("ready", ready["state"].asText())
        assertEquals("active", ready["protection"].asText())
        assertEquals(true, sql.queryForObject("SELECT protection_expires_at=completed_at+interval '7 days' FROM app.asset_preparation WHERE id=?::uuid", Boolean::class.java, id))
        assertEquals(ready, success(startPreparation(subject, input.toString()), 200)["preparation"])
        expect(assetCall(other, id), 404, "RESOURCE_NOT_FOUND")
        val metadata = ready["asset"]
        for (field in listOf("mimeType", "byteSize", "sha256")) assertTrue(metadata[field].isNull)
        assertEquals("Fixture Photographer", metadata["attribution"]["photographerName"].asText())
        val access = success(readPhoto(asset, "context=preparation&contextId=$id", subject), 200)["access"]
        assertEquals("external", access["kind"].asText())
        assertTrue(access["expiresAt"].isNull)
        assertEquals("https://images.unsplash.com/external-ready?ixid=fixture", access["url"].asText())
        assertEquals("pending", sql.queryForObject("SELECT provider_event_state FROM app.asset_preparation WHERE id=?::uuid", String::class.java, id))
        assertEquals("/photos/external-ready", requests.last())
        assertEquals(external[0] + 1, requests.size)
        assertEquals(external.drop(1), holdExternalCounts().drop(1))

        val beforeUsage = ready
        reply.set { exchange -> respond(exchange, 200, """{"url":"https://other.invalid/unused"}""") }
        assertTrue(usageWorker().runOnce())
        assertEquals("/photos/external-ready/download?ixid=fixture%2Bvalue", requests.last())
        assertEquals("sent", usageFields(id)["provider_event_state"])
        assertEquals(beforeUsage, success(assetCall(subject, id), 200))
        assertFalse(usageWorker().runOnce())
        success(holdCall(subject, UUID.randomUUID(), "PUT", holdBody(UUID.randomUUID(), 0, listOf(asset)).toString()), 200)
        val draft = UUID.randomUUID()
        val saved = readDraftCommand(asset, 0)
        (saved["document"]["images"][0] as ObjectNode).put("source", "unsplash").put("credit", metadata["credit"].asText())
            .put("width", metadata["width"].asInt()).put("height", metadata["height"].asInt())
        success(readApp("/v1/me/drafts/$draft", subject, "PUT", saved.toString()), 200)
        val published = saved.deepCopy().put("operationId", UUID.randomUUID().toString()).put("expectedStoredVersion", 1)
        val story = success(readApp("/v1/me/drafts/$draft/publications", subject, "POST", published.toString()), 201)["storyId"].asText()
        val read = success(readApp("/v1/stories/$story", subject), 200)
        val accessAfter = success(readPhoto(asset, "context=story&contextId=$story&contentVersion=${read["contentVersion"].asText()}", subject), 200)["access"]
        assertEquals(access, accessAfter)
        assertEquals(external[0] + 2, requests.size)
        assertEquals(external.drop(1), holdExternalCounts().drop(1))
    }

    /** 이미 받은 HTTP 200은 DB 실패 뒤 같은 토큰으로만 확정한다. */
    @Test
    fun unsplashUsageRetriesOnlyDatabaseAfterConfirmedReceipt() {
        val (subject, _) = member()
        val (_, accepted) = chooseUnsplash(subject, "event-commit")
        val id = accepted["preparationId"].asText()
        reply.set { exchange -> respond(exchange, 200, "{}") }
        val before = requests.size
        admin(
            """
            CREATE FUNCTION foundation_fixture.fail_unsplash_confirmation() RETURNS trigger LANGUAGE plpgsql AS $$
            BEGIN RAISE EXCEPTION 'synthetic' USING ERRCODE='23514'; END $$;
            CREATE CONSTRAINT TRIGGER fail_unsplash_confirmation AFTER UPDATE ON app.asset_preparation
                DEFERRABLE INITIALLY DEFERRED FOR EACH ROW
                WHEN (NEW.id='$id' AND NEW.provider_event_state='sent')
                EXECUTE FUNCTION foundation_fixture.fail_unsplash_confirmation();
            """.trimIndent(),
        )
        try {
            assertTrue(usageWorker().runOnce())
            val pending = usageFields(id)
            assertEquals("sending", pending["provider_event_state"])
            assertEquals(1, pending["provider_event_attempts"])
            assertEquals(null, pending["provider_event_completed_at"])
            assertEquals(before + 1, requests.size)
            val (_, independent) = chooseUnsplash(subject, "event-independent")
            reply.set { exchange -> respond(exchange, 200, "{}") }
            val subsequent = requests.size
            assertTrue(usageWorker().runOnce())
            assertEquals("sending", usageFields(id)["provider_event_state"])
            assertEquals("sent", usageFields(independent["preparationId"].asText())["provider_event_state"])
            assertEquals(subsequent + 1, requests.size)
        } finally {
            admin("DROP TRIGGER fail_unsplash_confirmation ON app.asset_preparation; DROP FUNCTION foundation_fixture.fail_unsplash_confirmation()")
        }
        val token = usageFields(id)["provider_event_token"]
        val beforeConfirmation = requests.size
        assertTrue(usageWorker().runOnce())
        assertEquals("sent", usageFields(id)["provider_event_state"])
        assertEquals(token, usageFields(id)["provider_event_token"])
        assertEquals(beforeConfirmation, requests.size)
    }

    /** 한 후보의 claim이 롤백되어도 이후 후보의 메타데이터 확인과 사용 기록 전송을 진행한다. */
    @Test
    fun unsplashClaimFailureLeavesOtherSelectionsRunnable() {
        val (subject, _) = member()
        val (_, first) = chooseUnsplash(subject, "claim-fails")
        val (_, second) = chooseUnsplash(subject, "claim-succeeds")
        val blockedId = first["preparationId"].asText()
        val availableId = second["preparationId"].asText()
        sql.update("UPDATE app.asset_preparation SET next_attempt_at=clock_timestamp()-interval '1 second',provider_event_next_attempt_at=clock_timestamp()-interval '1 second' WHERE id=?::uuid", blockedId)
        val beforeBlocked = success(assetCall(subject, blockedId), 200)
        reply.set { exchange ->
            val path = exchange.requestURI.rawPath
            val body = if (path.endsWith("/download")) "{}" else photo(path.substringAfterLast('/')).toString()
            respond(exchange, 200, body)
        }
        val preparation = app.getBean(UnsplashPreparationWorker::class.java)
        val before = requests.size
        admin(
            """
            CREATE FUNCTION foundation_fixture.fail_unsplash_claim() RETURNS trigger LANGUAGE plpgsql AS $$
            BEGIN RAISE EXCEPTION 'synthetic' USING ERRCODE='23514'; END $$;
            CREATE CONSTRAINT TRIGGER fail_unsplash_claim AFTER UPDATE ON app.asset_preparation
                DEFERRABLE INITIALLY DEFERRED FOR EACH ROW
                WHEN (NEW.id='$blockedId' AND (NEW.lease_token IS NOT NULL OR NEW.provider_event_state='sending'))
                EXECUTE FUNCTION foundation_fixture.fail_unsplash_claim();
            """.trimIndent(),
        )
        try {
            assertTrue(preparation.runOnce())
            assertTrue(usageWorker().runOnce())
            assertEquals("ready", success(assetCall(subject, availableId), 200)["state"].asText())
            assertEquals("sent", usageFields(availableId)["provider_event_state"])
            assertEquals(beforeBlocked, success(assetCall(subject, blockedId), 200))
            assertEquals("pending", usageFields(blockedId)["provider_event_state"])
            assertEquals(0, usageFields(blockedId)["provider_event_attempts"])
            assertEquals(0, sql.queryForObject("SELECT attempts FROM app.asset_preparation WHERE id=?::uuid", Int::class.java, blockedId))
            assertEquals(listOf("/photos/claim-succeeds", "/photos/claim-succeeds/download?ixid=fixture%2Bvalue"), requests.drop(before))
        } finally {
            admin("DROP TRIGGER fail_unsplash_claim ON app.asset_preparation; DROP FUNCTION foundation_fixture.fail_unsplash_claim()")
        }
        assertTrue(preparation.runOnce())
        assertTrue(usageWorker().runOnce())
        assertEquals("ready", success(assetCall(subject, blockedId), 200)["state"].asText())
        assertEquals("sent", usageFields(blockedId)["provider_event_state"])
        assertEquals(1, usageFields(blockedId)["provider_event_attempts"])
    }

    /** 한 기록의 회수 거래가 실패해도 나머지 오래된 발송은 재전송 없이 회수한다. */
    @Test
    fun unsplashUsageMaintenanceContinuesAfterOneFailedRecovery() {
        val (subject, actor) = member()
        val (_, first) = chooseUnsplash(subject, "recovery-fails")
        val (_, second) = chooseUnsplash(subject, "recovery-succeeds")
        val blockedId = first["preparationId"].asText()
        val availableId = second["preparationId"].asText()
        val usage = app.getBean(UnsplashUsage::class.java)
        for ((index, id) in listOf(blockedId, availableId).withIndex()) {
            checkNotNull(usage.claim(UnsplashWorkKey(actor, UUID.fromString(id))))
            ageUnsplash(id, "2 minutes")
            sql.update("UPDATE app.asset_preparation SET provider_event_started_at=created_at+(? * interval '1 second') WHERE id=?::uuid", index, id)
        }
        val before = requests.size
        admin(
            """
            CREATE FUNCTION foundation_fixture.fail_unsplash_recovery() RETURNS trigger LANGUAGE plpgsql AS $$
            BEGIN RAISE EXCEPTION 'synthetic' USING ERRCODE='23514'; END $$;
            CREATE CONSTRAINT TRIGGER fail_unsplash_recovery AFTER UPDATE ON app.asset_preparation
                DEFERRABLE INITIALLY DEFERRED FOR EACH ROW
                WHEN (NEW.id='$blockedId' AND NEW.provider_event_state='unknown')
                EXECUTE FUNCTION foundation_fixture.fail_unsplash_recovery();
            """.trimIndent(),
        )
        try {
            usageWorker().maintain()
            assertEquals("sending", usageFields(blockedId)["provider_event_state"])
            assertEquals("unknown", usageFields(availableId)["provider_event_state"])
        } finally {
            admin("DROP TRIGGER fail_unsplash_recovery ON app.asset_preparation; DROP FUNCTION foundation_fixture.fail_unsplash_recovery()")
        }
        usageWorker().maintain()
        assertEquals("unknown", usageFields(blockedId)["provider_event_state"])
        assertFalse(usageWorker().runOnce())
        assertEquals(before, requests.size)
    }

    /** 응답 유실 뒤 전송을 반복하지 않고 429와 명확한 거절도 보존한다. */
    @Test
    fun unsplashUsageDistinguishesUnknownAndConfirmedRejection() {
        val (subject, _) = member()
        val (_, dropped) = chooseUnsplash(subject, "event-dropped")
        val droppedId = dropped["preparationId"].asText()
        val before = requests.size
        reply.set { exchange -> exchange.close() }
        assertTrue(usageWorker().runOnce())
        assertEquals("unknown", usageFields(droppedId)["provider_event_state"])
        assertFalse(usageWorker().runOnce())
        assertEquals(before + 1, requests.size)

        for ((status, state) in listOf(503 to "unknown", 302 to "unknown", 403 to "blocked", 429 to "blocked")) {
            val (_, accepted) = chooseUnsplash(subject, "event-status-$status")
            val id = accepted["preparationId"].asText()
            reply.set { exchange ->
                if (status == 429) exchange.responseHeaders.set("Retry-After", "120")
                if (status == 302) exchange.responseHeaders.set("Location", "/other-request")
                respond(exchange, status, """{"secret":"synthetic"}""")
            }
            val start = requests.size
            assertTrue(usageWorker().runOnce())
            val row = usageFields(id)
            assertEquals(state, row["provider_event_state"])
            val firstFailure = (row["provider_event_first_failed_at"] as java.sql.Timestamp).toInstant()
            if (status == 429) {
                assertEquals(firstFailure.plusSeconds(120), (row["provider_event_next_attempt_at"] as java.sql.Timestamp).toInstant())
            } else {
                assertEquals(null, row["provider_event_next_attempt_at"])
            }
            assertFalse(usageWorker().runOnce())
            assertEquals(start + 1, requests.size)
            assertEquals(accepted, success(assetCall(subject, id), 200))
        }
    }

    /** 연결 전 거절의 재시도 예산과 최초 실패 시각을 전용 DB에서 확인한다. */
    @Test
    fun unsplashUsageRetriesOnlyProvenNoSendWithinBudget() {
        val (subject, _) = member()
        val (_, accepted) = chooseUnsplash(subject, "event-connection-refused")
        val id = accepted["preparationId"].asText()
        val port = ServerSocket().use {
            it.bind(InetSocketAddress("127.0.0.1", 0))
            it.localPort
        }
        val context = launch(accessKey, supplierPort = port)
        try {
            val worker = context.getBean(UnsplashUsageWorker::class.java)
            val before = requests.size
            var firstFailure: Any? = null
            for (attempt in 1..5) {
                assertTrue(worker.runOnce())
                val row = usageFields(id)
                assertEquals(attempt, row["provider_event_attempts"])
                if (attempt == 1) firstFailure = checkNotNull(row["provider_event_first_failed_at"])
                assertEquals(firstFailure, row["provider_event_first_failed_at"])
                if (attempt < 5) {
                    assertEquals("pending", row["provider_event_state"])
                    val started = (row["provider_event_started_at"] as java.sql.Timestamp).toInstant()
                    val next = (row["provider_event_next_attempt_at"] as java.sql.Timestamp).toInstant()
                    val delay = listOf(1L, 5L, 30L, 300L)[attempt - 1]
                    assertTrue(!next.isBefore(started.plusSeconds(delay)))
                    sql.update("UPDATE app.asset_preparation SET provider_event_next_attempt_at=clock_timestamp() WHERE id=?::uuid", id)
                } else {
                    assertEquals("blocked", row["provider_event_state"])
                    assertEquals("EVENT_RETRY_EXHAUSTED", row["provider_event_error_code"])
                }
            }
            assertFalse(worker.runOnce())
            assertEquals(before, requests.size)
        } finally {
            context.close()
        }
    }

    /** 외부 기록의 관찰 필드만 읽어서 토큰·보존 경계를 비교한다. */
    private fun usageFields(id: String): Map<String, Any?> = sql.queryForMap(
        """
        SELECT provider_event_state,provider_event_attempts,provider_event_token,provider_event_started_at,provider_event_completed_at,
          provider_event_first_failed_at,provider_event_next_attempt_at,provider_event_closed_at,provider_selection_purged_at,provider_event_error_code
        FROM app.asset_preparation WHERE id=?::uuid
        """.trimIndent(),
        id,
    )

    /** 선택 기록의 실제 제품 worker를 실행한다. */
    private fun usageWorker(): UnsplashUsageWorker = app.getBean(UnsplashUsageWorker::class.java)

    /** 보존 주소가 바뀌거나 발송 기한이 지나면 공급자에 접속하지 않는다. */
    @Test
    fun unsplashUsageRejectsInvalidTargetsAndExpiresOldPending() {
        val (subject, _) = member()
        val (_, invalid) = chooseUnsplash(subject, "event-invalid")
        val invalidId = invalid["preparationId"].asText()
        sql.update(
            "UPDATE app.asset_preparation SET provider_selection=jsonb_set(provider_selection,'{downloadLocation}',to_jsonb(?::text)) WHERE id=?::uuid",
            "https://api.unsplash.com/photos/different/download",
            invalidId,
        )
        val first = requests.size
        assertTrue(usageWorker().runOnce())
        assertEquals("blocked", usageFields(invalidId)["provider_event_state"])
        assertEquals("EVENT_LOCATION_INVALID", usageFields(invalidId)["provider_event_error_code"])
        assertEquals(first, requests.size)

        val (_, pending) = chooseUnsplash(subject, "event-stale")
        val id = pending["preparationId"].asText()
        ageUnsplash(id, "31 days")
        sql.update("UPDATE app.asset_preparation SET provider_event_next_attempt_at=clock_timestamp()+interval '1 hour' WHERE id=?::uuid", id)
        val before = requests.size
        usageWorker().maintain()
        val expired = usageFields(id)
        assertEquals("blocked", expired["provider_event_state"])
        assertEquals("EVENT_DISPATCH_EXPIRED", expired["provider_event_error_code"])
        assertEquals(0, expired["provider_event_attempts"])
        assertEquals(null, expired["provider_event_closed_at"])
        assertEquals(before, requests.size)
    }

    /** 예약 실행이 기존 HTTP 접수를 처리하고 오래된 발송 기록을 호출 없이 종결한다. */
    @Test
    fun unsplashScheduledWorkersUseExistingPreparationRoutes() {
        val (subject, _) = member()
        val (_, accepted) = chooseUnsplash(subject, "external-scheduled")
        val id = accepted["preparationId"].asText()
        val (_, expired) = chooseUnsplash(subject, "scheduled-expired")
        val expiredId = expired["preparationId"].asText()
        ageUnsplash(expiredId, "31 days")
        val before = requests.size
        val calls = CountDownLatch(2)
        reply.set { exchange ->
            if (exchange.requestURI.rawPath.endsWith("/download")) {
                respond(exchange, 200, "{}")
            } else {
                respond(exchange, 200, photo("external-scheduled").toString())
            }
            calls.countDown()
        }
        val scheduler = launch(accessKey, scheduled = true, unsplashScheduled = true)
        try {
            assertTrue(calls.await(5, TimeUnit.SECONDS))
            val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5)
            var finished = false
            while (!finished && System.nanoTime() < deadline) {
                val ready = sql.queryForObject("SELECT state='ready' AND provider_event_state='sent' FROM app.asset_preparation WHERE id=?::uuid", Boolean::class.java, id) == true
                finished = ready && usageFields(expiredId)["provider_event_error_code"] == "EVENT_DISPATCH_EXPIRED"
                if (!finished) java.util.concurrent.locks.LockSupport.parkNanos(TimeUnit.MILLISECONDS.toNanos(20))
            }
            assertTrue(finished)
            assertEquals("ready", success(assetCall(subject, id), 200)["state"].asText())
            assertEquals("blocked", usageFields(expiredId)["provider_event_state"])
            assertEquals(before + 2, requests.size)
            println("Unsplash scheduler endpoints: Spring=127.0.0.1:${scheduler.webServer.port}")
        } finally {
            scheduler.close()
        }
    }

    /** 유한한 대표 원본으로 실제 조회 횟수와 같은 SQL의 실행 계획을 남긴다. */
    @Test
    fun unsplashWorkersMeasureCandidateQueriesAndWireCalls() {
        val (subject, actor) = member()
        val (_, accepted) = chooseUnsplash(subject, "event-cost")
        val id = accepted["preparationId"].asText()
        seedFutureUnsplash(actor)
        admin("ANALYZE app.asset; ANALYZE app.asset_preparation")
        val observed = ConcurrentLinkedQueue<String>()
        check(ReadingJdbcObservation.afterSuccessfulQuery.compareAndSet(null) { statement, _ -> observed.add(statement) })
        val beforeQueries = ReadingJdbcObservation.queries.get()
        val beforeWrites = ReadingJdbcObservation.updates.get()
        val beforeSupplier = requests.size
        reply.set { exchange ->
            if (exchange.requestURI.rawPath.endsWith("/download")) {
                respond(exchange, 200, "{}")
            } else {
                respond(exchange, 200, photo("event-cost").toString())
            }
        }
        try {
            assertTrue(app.getBean(UnsplashPreparationWorker::class.java).runOnce())
            assertTrue(usageWorker().runOnce())
            usageWorker().maintain()
        } finally {
            ReadingJdbcObservation.afterSuccessfulQuery.set(null)
        }
        val reads = ReadingJdbcObservation.queries.get() - beforeQueries
        val writes = ReadingJdbcObservation.updates.get() - beforeWrites
        assertEquals(2, requests.size - beforeSupplier)
        assertEquals(reads, observed.size)
        val candidates = listOf("candidates ORDER BY due_at", "provider_event_state='pending' AND provider_event_next_attempt_at<=", ") maintenance")
        val plans = candidates.associateWith { discriminator ->
            val query = observed.single { discriminator in it }
            val plan = sql.queryForObject("EXPLAIN (ANALYZE, BUFFERS, FORMAT JSON) $query", String::class.java)
            checkNotNull(plan)
            assertTrue("Shared Hit Blocks" in plan)
            mapper.readTree(plan)
        }
        val path = Path.of("build/reports/asset-unsplash-stage7/query-plans.json")
        Files.createDirectories(path.parent)
        Files.writeString(path, mapper.writerWithDefaultPrettyPrinter().writeValueAsString(mapOf("futureRows" to 1500, "jdbcQueries" to reads, "jdbcWrites" to writes, "supplierRequests" to 2, "plans" to plans)))
        assertEquals("sent", usageFields(id)["provider_event_state"])
    }

    /** 운영 자격과 무관한 시험 DB에 다음 실행이 아직 오지 않은 후보를 준비한다. */
    private fun seedFutureUnsplash(actor: UUID) {
        sql.update(
            """
            WITH assets AS (
              INSERT INTO app.asset(id,uploader_id,purpose,origin,provider_asset_id)
              SELECT gen_random_uuid(),?,'editor','unsplash','cost-photo-'||n FROM generate_series(1,1500) n
              RETURNING id,provider_asset_id
            )
            INSERT INTO app.asset_preparation(id,actor_id,asset_id,operation_id,request_fingerprint,purpose,state,provider_selection,
                provider_event_state,provider_event_next_attempt_at,next_attempt_at,deadline_at,protection_expires_at)
            SELECT gen_random_uuid(),?,id,gen_random_uuid(),decode(repeat('ab',32),'hex'),'editor','verifying',
                jsonb_build_object('providerAssetId',provider_asset_id,'downloadLocation','https://api.unsplash.com/photos/'||provider_asset_id||'/download'),
                'pending',CURRENT_TIMESTAMP+interval '1 hour',CURRENT_TIMESTAMP+interval '1 hour',
                CURRENT_TIMESTAMP+interval '24 hours',CURRENT_TIMESTAMP+interval '24 hours'
            FROM assets
            """.trimIndent(),
            actor,
            actor,
        )
    }

    /** 실제 행 잠금에서 경쟁한 두 실행 가운데 한 건만 공급자에 전송한다. */
    @Test
    fun unsplashUsageClaimSerializesWithoutHoldingTransactionDuringHttp() {
        val (subject, actor) = member()
        val (_, accepted) = chooseUnsplash(subject, "event-race")
        val started = CountDownLatch(1)
        val release = CountDownLatch(1)
        reply.set { exchange ->
            started.countDown()
            if (release.await(5, TimeUnit.SECONDS)) respond(exchange, 200, "{}")
        }
        val executor = Executors.newFixedThreadPool(2)
        val before = requests.size
        try {
            database.admin().use { connection ->
                connection.autoCommit = false
                try {
                    val blocker = holdBlocker(connection, "SELECT pg_backend_pid() FROM app.app_user WHERE id=? FOR NO KEY UPDATE", actor)
                    val first = executor.submit<Boolean> { usageWorker().runOnce() }
                    val second = executor.submit<Boolean> { usageWorker().runOnce() }
                    awaitDatabaseWait(blocker, 2)
                    assertFalse(first.isDone || second.isDone)
                    connection.commit()
                    assertTrue(started.await(5, TimeUnit.SECONDS))
                    val id = accepted["preparationId"].asText()
                    assertEquals("sending", usageFields(id)["provider_event_state"])
                    connection.createStatement().use { it.execute("SET LOCAL lock_timeout='500ms'") }
                    holdBlocker(connection, "SELECT pg_backend_pid() FROM app.asset_preparation WHERE id=? FOR NO KEY UPDATE", UUID.fromString(id))
                    connection.rollback()
                    release.countDown()
                    assertEquals(listOf(false, true), listOf(first.get(5, TimeUnit.SECONDS), second.get(5, TimeUnit.SECONDS)).sorted())
                    assertEquals("sent", usageFields(id)["provider_event_state"])
                    assertEquals(before + 1, requests.size)
                } finally {
                    connection.rollback()
                }
            }
        } finally {
            release.countDown()
            executor.shutdownNow()
            assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS))
        }
    }

    /** 준비 실패와 사용 기록 성공은 서로를 덮지 않으며 준비의 임대가 늦은 결과를 차단한다. */
    @Test
    fun unsplashPreparationFailureKeepsUsageAndRejectsOldLease() {
        val (subject, actor) = member()
        val (_, accepted) = chooseUnsplash(subject, "metadata-failure")
        val id = accepted["preparationId"].asText()
        val worker = app.getBean(UnsplashPreparationWorker::class.java)
        reply.set { exchange -> respond(exchange, 503, "{}") }
        assertTrue(worker.runOnce())
        val verifying = success(assetCall(subject, id), 200)
        assertEquals("verifying", verifying["state"].asText())
        assertEquals("PROVIDER_UNAVAILABLE", verifying["errorCode"].asText())
        reply.set { exchange -> respond(exchange, 200, "{}") }
        assertTrue(usageWorker().runOnce())
        assertEquals(verifying, success(assetCall(subject, id), 200))
        sql.update("UPDATE app.asset_preparation SET next_attempt_at=clock_timestamp() WHERE id=?::uuid", id)
        reply.set { exchange -> respond(exchange, 200, photo("wrong-id").toString()) }
        assertTrue(worker.runOnce())
        val failed = success(assetCall(subject, id), 200)
        assertEquals("failed", failed["state"].asText())
        assertEquals("released", failed["protection"].asText())
        assertEquals("PROVIDER_RESPONSE_INVALID", failed["errorCode"].asText())
        assertEquals("sent", usageFields(id)["provider_event_state"])

        val (_, other) = chooseUnsplash(subject, "metadata-fence")
        val otherId = other["preparationId"].asText()
        val key = UnsplashWorkKey(actor, UUID.fromString(otherId))
        val preparation = app.getBean(com.kostolany.server.assets.application.UnsplashPreparation::class.java)
        val previous = checkNotNull(preparation.claim(key, true))
        reply.set { exchange -> respond(exchange, 200, photo("metadata-fence").toString()) }
        val verified = app.getBean(com.kostolany.server.assets.application.UnsplashPhotoDetails::class.java).details("metadata-fence")
        sql.update("UPDATE app.asset_preparation SET lease_until=clock_timestamp()-interval '1 second' WHERE id=?::uuid", otherId)
        val current = checkNotNull(preparation.claim(key, true))
        preparation.ready(previous, verified)
        assertEquals("verifying", success(assetCall(subject, otherId), 200)["state"].asText())
        preparation.ready(current, verified)
        assertEquals("ready", success(assetCall(subject, otherId), 200)["state"].asText())
        reply.set { exchange -> exchange.close() }
        assertTrue(usageWorker().runOnce())
        assertEquals("unknown", usageFields(otherId)["provider_event_state"])
        assertEquals("ready", success(assetCall(subject, otherId), 200)["state"].asText())
    }

    /** 공급자 메타데이터 확인과 자산 갱신은 커밋 실패 시 한 거래로 되돌린다. */
    @Test
    fun unsplashPreparationRollsBackFailedCommitAndRecoversClaim() {
        val (subject, _) = member()
        val (_, accepted) = chooseUnsplash(subject, "metadata-commit")
        val id = accepted["preparationId"].asText()
        val worker = app.getBean(UnsplashPreparationWorker::class.java)
        reply.set { exchange -> respond(exchange, 200, photo("metadata-commit").toString()) }
        admin(
            """
            CREATE FUNCTION foundation_fixture.fail_external_ready() RETURNS trigger LANGUAGE plpgsql AS $$
            BEGIN RAISE EXCEPTION 'synthetic' USING ERRCODE='23514'; END $$;
            CREATE CONSTRAINT TRIGGER fail_external_ready AFTER UPDATE ON app.asset_preparation
                DEFERRABLE INITIALLY DEFERRED FOR EACH ROW WHEN (NEW.id='$id' AND NEW.state='ready')
                EXECUTE FUNCTION foundation_fixture.fail_external_ready();
            """.trimIndent(),
        )
        try {
            assertThrows(ApiFailure::class.java) { worker.runOnce() }
            assertEquals("verifying", success(assetCall(subject, id), 200)["state"].asText())
            assertEquals("preparing", sql.queryForObject("SELECT state FROM app.asset WHERE id=?::uuid", String::class.java, accepted["assetId"].asText()))
            assertEquals("pending", usageFields(id)["provider_event_state"])
        } finally {
            admin("DROP TRIGGER fail_external_ready ON app.asset_preparation; DROP FUNCTION foundation_fixture.fail_external_ready()")
        }
        sql.update("UPDATE app.asset_preparation SET lease_until=clock_timestamp()-interval '1 second' WHERE id=?::uuid", id)
        assertTrue(worker.runOnce())
        assertEquals("ready", success(assetCall(subject, id), 200)["state"].asText())
    }

    /** 이미 전송된 요청이 제한 시간까지 응답하지 않으면 불명을 보존한다. */
    @Test
    fun unsplashUsageKeepsTimeoutUnknownAndDoesNotReplay() {
        val (subject, _) = member()
        val (_, accepted) = chooseUnsplash(subject, "event-timeout")
        val started = CountDownLatch(1)
        val stop = CountDownLatch(1)
        reply.set {
            started.countDown()
            stop.await(5, TimeUnit.SECONDS)
        }
        val executor = Executors.newSingleThreadExecutor()
        val before = requests.size
        try {
            val attempt = executor.submit<Boolean> { usageWorker().runOnce() }
            assertTrue(started.await(5, TimeUnit.SECONDS))
            assertTrue(attempt.get(5, TimeUnit.SECONDS))
            assertEquals("unknown", usageFields(accepted["preparationId"].asText())["provider_event_state"])
            assertFalse(usageWorker().runOnce())
            assertEquals(before + 1, requests.size)
        } finally {
            stop.countDown()
            executor.shutdownNow()
            assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS))
        }
    }

    /** 요청 시작만 확인하고 연결을 끊은 대역에서는 재발송하지 않는다. */
    @Test
    fun unsplashUsageKeepsUnknownWhenOnlyRequestPrefixIsObserved() {
        val (subject, _) = member()
        val (_, accepted) = chooseUnsplash(subject, "event-request-prefix")
        val id = accepted["preparationId"].asText()
        ServerSocket().use { listener ->
            listener.bind(InetSocketAddress("127.0.0.1", 0))
            listener.soTimeout = 5000
            launch(accessKey, supplierPort = listener.localPort).use { context ->
                println("Unsplash partial endpoints: Spring=127.0.0.1:${context.webServer.port} supplier=127.0.0.1:${listener.localPort}")
                val pool = Executors.newSingleThreadExecutor()
                try {
                    val prefix = pool.submit<String> {
                        listener.accept().use { connection ->
                            connection.soTimeout = 1500
                            connection.setSoLinger(true, 0)
                            connection.getInputStream().readNBytes(4).toString(Charsets.US_ASCII)
                        }
                    }
                    val worker = context.getBean(UnsplashUsageWorker::class.java)
                    assertTrue(worker.runOnce())
                    assertEquals("GET ", prefix.get(5, TimeUnit.SECONDS))
                    assertEquals("unknown", usageFields(id)["provider_event_state"])
                    assertFalse(worker.runOnce())
                    assertEquals(1, usageFields(id)["provider_event_attempts"])
                    listener.soTimeout = 300
                    assertThrows(SocketTimeoutException::class.java) { listener.accept().close() }
                } finally {
                    listener.close()
                    pool.shutdownNow()
                    assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS))
                }
            }
        }
    }

    /** 회수 후 남은 원래 토큰의 응답만 채택하고 종결 뒤에는 응답을 폐기한다. */
    @Test
    fun unsplashUsageRecoversOnlyOriginalTokenAndPurgesTerminalEvidence() {
        val (subject, actor) = member()
        val (_, accepted) = chooseUnsplash(subject, "event-recovery")
        val id = accepted["preparationId"].asText()
        val key = UnsplashWorkKey(actor, UUID.fromString(id))
        val usage = app.getBean(UnsplashUsage::class.java)
        val begun = CountDownLatch(1)
        val respondNow = CountDownLatch(1)
        reply.set { exchange ->
            begun.countDown()
            if (respondNow.await(5, TimeUnit.SECONDS)) respond(exchange, 200, "{}")
        }
        val pool = Executors.newSingleThreadExecutor()
        val before = requests.size
        try {
            val future = pool.submit<Boolean> { usageWorker().runOnce() }
            assertTrue(begun.await(5, TimeUnit.SECONDS))
            val sending = usageFields(id)
            ageUnsplash(id, "31 days")
            sql.update("UPDATE app.asset_preparation SET provider_event_started_at=clock_timestamp()-interval '30 seconds' WHERE id=?::uuid", id)
            assertFalse(future.isDone)
            usageWorker().maintain()
            assertEquals("unknown", usageFields(id)["provider_event_state"])
            assertEquals(sending["provider_event_token"], usageFields(id)["provider_event_token"])
            assertFalse(usageWorker().runOnce())
            respondNow.countDown()
            assertTrue(future.get(6, TimeUnit.SECONDS))
            assertEquals("sent", usageFields(id)["provider_event_state"])
            assertEquals(before + 1, requests.size)
        } finally {
            respondNow.countDown()
            pool.shutdownNow()
            assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS))
        }
        sql.update("UPDATE app.asset_preparation SET provider_event_completed_at=created_at,provider_event_first_failed_at=created_at WHERE id=?::uuid", id)
        usageWorker().maintain()
        assertEquals(null, usageFields(id)["provider_selection_purged_at"])
        assertFalse(app.getBean(UnsplashPreparationWorker::class.java).runOnce())
        val terminal = success(assetCall(subject, id), 200)
        assertEquals("PREPARATION_EXPIRED", terminal["errorCode"].asText())
        usageWorker().maintain()
        val purged = usageFields(id)
        assertTrue(purged["provider_selection_purged_at"] is java.sql.Timestamp)
        assertEquals(null, purged["provider_event_token"])
        assertEquals(null, purged["provider_event_closed_at"])
        assertEquals("sent", purged["provider_event_state"])
        assertEquals(1, purged["provider_event_attempts"])

        val (_, lost) = chooseUnsplash(subject, "event-closed")
        val lostId = lost["preparationId"].asText()
        val claim = checkNotNull(usage.claim(key.copy(id = UUID.fromString(lostId))))
        ageUnsplash(lostId, "32 days")
        sql.update("UPDATE app.asset_preparation SET provider_event_started_at=created_at,provider_event_first_failed_at=created_at WHERE id=?::uuid", lostId)
        assertFalse(app.getBean(UnsplashPreparationWorker::class.java).runOnce())
        usageWorker().maintain()
        usageWorker().maintain()
        assertEquals(null, usage.complete(claim, UnsplashUsageResult.Accepted))
        val closed = usageFields(lostId)
        assertEquals("unknown", closed["provider_event_state"])
        assertTrue(closed["provider_event_closed_at"] is java.sql.Timestamp)
        assertEquals(null, closed["provider_event_completed_at"])
    }

    /** 전용 시험 행의 최초 시각과 준비 마감을 제약에 맞춰 과거로 이동한다. */
    private fun ageUnsplash(id: String, age: String) {
        assertEquals(
            1,
            sql.update(
                """
            WITH timing AS (SELECT date_trunc('milliseconds',clock_timestamp())-?::interval AS created)
            UPDATE app.asset_preparation SET created_at=created,deadline_at=created+interval '24 hours'
            FROM timing WHERE id=?::uuid
                """.trimIndent(),
                age,
                id,
            ),
        )
    }

    /** 실제 검색 토큰으로 새 외부 선택을 접수하고 현재 공개 준비 상태를 제공한다. */
    private fun chooseUnsplash(subject: UUID, providerId: String): Pair<ObjectNode, JsonNode> {
        reply.set { exchange -> respond(exchange, 200, list(photo(providerId))) }
        val token = json(call(subject))["items"][0]["selectionToken"].asText()
        val input = externalInput(token)
        val accepted = success(startPreparation(subject, input.toString()), 201)
        assertTrue(accepted["upload"].isNull)
        assertEquals("verifying", accepted["preparation"]["state"].asText())
        return input to accepted["preparation"]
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
        val body = mapper.readTree(response.body())
        assertEquals(status, response.statusCode(), body.path("code").asText("unexpected response"))
        assertEquals("private, no-store", response.headers().firstValue("Cache-Control").orElseThrow())
        assertTrue(response.headers().firstValue("X-Request-Id").isPresent)
        assertFalse(response.body().contains(storageKey) || response.body().contains(accessKey))
        return body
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

    /** 준비나 자산 버전 상한의 후보 창 뒤에서도 다른 계정의 로컬 사진을 처리한다. */
    @Test
    fun localPhotoExhaustedCandidatesDoNotStarveOtherAccounts() {
        val photo = syntheticPhoto("png")
        val blocked = (0 until 16).map { index ->
            val (subject, _) = member()
            val id = preparePhoto(subject, photo)
            stage(id, photo)
            success(assetCall(subject, "$id/confirmation", confirmation(photo).toString()), 202)
            if (index % 2 == 0) {
                sql.update("UPDATE app.asset_preparation SET version=9007199254740991 WHERE id=?", id)
            } else {
                sql.update("UPDATE app.asset SET version=9007199254740991 WHERE id=(SELECT asset_id FROM app.asset_preparation WHERE id=?)", id)
            }
            sql.update("UPDATE app.asset_preparation SET next_attempt_at=clock_timestamp()-interval '1 minute' WHERE id=?", id)
            id
        }
        val (subject, _) = member()
        val ready = preparePhoto(subject, photo)
        stage(ready, photo)
        success(assetCall(subject, "$ready/confirmation", confirmation(photo).toString()), 202)
        assertTrue(worker().runOnce())
        assertEquals("ready", success(assetCall(subject, ready.toString()), 200)["state"].asText())
        assertEquals(1, objectCalls.count { it.first == "POST" })
        for (id in blocked) {
            assertEquals(true, sql.queryForObject("SELECT state='verifying' AND protection_state='active' AND attempts=0 AND lease_token IS NULL FROM app.asset_preparation WHERE id=?", Boolean::class.java, id))
            assertEquals("preparing", sql.queryForObject("SELECT state FROM app.asset WHERE id=(SELECT asset_id FROM app.asset_preparation WHERE id=?)", String::class.java, id))
        }
    }

    /** 외부 사진에서도 버전 상한 후보는 선택 기록과 보호를 보존하고 다음 계정의 처리를 막지 않는다. */
    @Test
    fun unsplashExhaustedCandidatesDoNotStarveOtherAccounts() {
        val blocked = (0 until 16).map { index ->
            val (subject, _) = member()
            val (_, accepted) = chooseUnsplash(subject, "overflow-$index")
            val id = UUID.fromString(accepted["preparationId"].asText())
            if (index % 2 == 0) {
                sql.update("UPDATE app.asset_preparation SET version=9007199254740991 WHERE id=?", id)
            } else {
                sql.update("UPDATE app.asset SET version=9007199254740991 WHERE id=?", UUID.fromString(accepted["assetId"].asText()))
            }
            sql.update("UPDATE app.asset_preparation SET next_attempt_at=clock_timestamp()-interval '1 minute' WHERE id=?", id)
            id
        }
        val (subject, _) = member()
        val (_, accepted) = chooseUnsplash(subject, "after-overflow")
        val id = accepted["preparationId"].asText()
        reply.set { exchange -> respond(exchange, 200, photo("after-overflow").toString()) }
        val before = requests.size
        assertTrue(app.getBean(UnsplashPreparationWorker::class.java).runOnce())
        assertEquals("ready", success(assetCall(subject, id), 200)["state"].asText())
        assertEquals(listOf("/photos/after-overflow"), requests.drop(before))
        for (blockedId in blocked) {
            assertEquals(true, sql.queryForObject("SELECT state='verifying' AND protection_state='active' AND attempts=0 AND lease_token IS NULL AND provider_event_state='pending' FROM app.asset_preparation WHERE id=?", Boolean::class.java, blockedId))
        }
    }

    /** 로컬 사진의 임대 커밋 실패도 거래를 끝낸 뒤 다음 후보를 처리하고 실패 원본은 복구한다. */
    @Test
    fun localPhotoClaimFailureDoesNotBlockOtherPreparations() {
        val (subject, _) = member()
        val photo = syntheticPhoto("png")
        val blocked = preparePhoto(subject, photo)
        stage(blocked, photo)
        val ready = preparePhoto(subject, photo)
        stage(ready, photo)
        for (id in listOf(blocked, ready)) success(assetCall(subject, "$id/confirmation", confirmation(photo).toString()), 202)
        sql.update("UPDATE app.asset_preparation SET next_attempt_at=clock_timestamp()-interval '1 minute' WHERE id=?", blocked)
        admin(
            """
            CREATE FUNCTION foundation_fixture.fail_local_claim() RETURNS trigger LANGUAGE plpgsql AS $$
            BEGIN RAISE EXCEPTION 'synthetic' USING ERRCODE='23514'; END $$;
            CREATE CONSTRAINT TRIGGER fail_local_claim AFTER UPDATE ON app.asset_preparation
              DEFERRABLE INITIALLY DEFERRED FOR EACH ROW WHEN (NEW.id='$blocked' AND NEW.lease_token IS NOT NULL)
              EXECUTE FUNCTION foundation_fixture.fail_local_claim();
            """.trimIndent(),
        )
        try {
            assertTrue(worker().runOnce())
            assertEquals("ready", success(assetCall(subject, ready.toString()), 200)["state"].asText())
            assertEquals(true, sql.queryForObject("SELECT state='verifying' AND attempts=0 AND lease_token IS NULL FROM app.asset_preparation WHERE id=?", Boolean::class.java, blocked))
            assertEquals(1, objectCalls.count { it.first == "POST" })
        } finally {
            admin("DROP TRIGGER fail_local_claim ON app.asset_preparation; DROP FUNCTION foundation_fixture.fail_local_claim()")
        }
        assertTrue(worker().runOnce())
        assertEquals("ready", success(assetCall(subject, blocked.toString()), 200)["state"].asText())
    }

    /** 인증과 명령 키 충돌 범위를 실제 확인·조회 경로에서 검사한다. */
    @Test
    fun confirmsOnlyOwnedLocalPreparations() {
        val (subject, _) = member()
        val (other, _) = member()
        val photo = syntheticPhoto("png")
        val id = preparePhoto(subject, photo)
        val second = preparePhoto(subject, photo)
        val otherId = preparePhoto(other, photo)
        val command = confirmation(photo)
        val path = "$id/confirmation"
        expect(assetCall(null, path, command.toString()), 401, "AUTH_REQUIRED")
        expect(assetCall(subject, path, command.toString(), bearer = "invalid"), 401, "AUTH_INVALID")
        expect(assetCall(UUID.randomUUID(), path, command.toString()), 409, "ACCOUNT_NOT_INITIALIZED")
        expect(assetCall(other, path, command.toString()), 404, "RESOURCE_NOT_FOUND")
        expect(assetCall(subject, "${UUID.randomUUID()}/confirmation", command.toString()), 404, "RESOURCE_NOT_FOUND")
        expect(assetCall(subject, "bad/confirmation", command.toString()), 400, "VALIDATION_FAILED")
        expect(assetCall(subject, "$path?unused=true", command.toString()), 400, "VALIDATION_FAILED")
        expect(assetCall(subject, path, " ".repeat(65537)), 413, "PAYLOAD_TOO_LARGE")
        expect(assetCall(subject, path, command.toString(), media = "text/plain"), 415, "UNSUPPORTED_MEDIA_TYPE")
        val inputs = listOf(
            "{}",
            command.deepCopy().putNull("operationId").toString(),
            command.deepCopy().putNull("sha256").toString(),
            command.deepCopy().put("operationId", "bad").toString(),
            command.deepCopy().put("sha256", "AB".repeat(32)).toString(),
            command.deepCopy().put("ownerId", subject.toString()).toString(),
            command.deepCopy().put("sha256", 1).toString(),
            command.toString().dropLast(1) + ",\"sha256\":\"${sha256(photo)}\"}",
        )
        for (input in inputs) expect(assetCall(subject, path, input), 400, "VALIDATION_FAILED")
        expect(assetCall(null, id.toString()), 401, "AUTH_REQUIRED")
        expect(assetCall(other, id.toString()), 404, "RESOURCE_NOT_FOUND")
        expect(assetCall(subject, "$id?unused=true"), 400, "VALIDATION_FAILED")
        expect(assetCall(subject, id.toString(), "{}", method = "GET"), 400, "VALIDATION_FAILED")
        assertEquals("awaiting_upload", success(assetCall(subject, id.toString()), 200)["state"].asText())
        val pending = success(assetCall(subject, path, command.toString()), 202)
        assertEquals(2, pending["version"].asInt())
        assertEquals(command["operationId"], pending["confirmationOperationId"])
        assertEquals(pending, success(assetCall(subject, path, command.toString()), 202))
        expect(assetCall(subject, path, command.deepCopy().put("sha256", "a".repeat(64)).toString()), 409, "OPERATION_CONFLICT")
        expect(assetCall(subject, "$second/confirmation", command.toString()), 409, "OPERATION_CONFLICT")
        expect(assetCall(subject, path, confirmation(photo).toString()), 409, "CONFIRMATION_ALREADY_STARTED", "checkOperation")
        success(assetCall(other, "$otherId/confirmation", command.toString()), 202)
        assertTrue(objectCalls.isEmpty())
    }

    /** Unsplash는 확인을 거절하며 준비 상태 조회가 별도 작업을 만들지 않는다. */
    @Test
    fun readsUnsplashWithoutStartingLocalVerification() {
        val (subject, _) = member()
        reply.set { exchange -> respond(exchange, 200, "[${photo("confirmation-provider")}]") }
        val token = json(call(subject))["items"][0]["selectionToken"].asText()
        val preparation = success(startPreparation(subject, externalInput(token).toString()), 201)["preparation"]
        val id = preparation["preparationId"].asText()
        expect(assetCall(subject, "$id/confirmation", confirmation(byteArrayOf(1)).toString()), 409, "CONFIRMATION_NOT_REQUIRED", "checkOperation")
        assertEquals(preparation, success(assetCall(subject, id), 200))
        assertFalse(worker().runOnce())
        assertTrue(objectCalls.isEmpty())
    }

    /** PNG·JPEG·WebP 실제 바이트를 검증하고 예약 및 반환 메타데이터를 확인한다. */
    @Test
    fun verifiesAllStaticFormatsAndCurrentAvailability() {
        val (subject, _) = member()
        for ((format, bytes) in listOf(
            "png" to syntheticPhoto("png"),
            "jpeg" to jpegWithMetadata(),
            "webp" to Base64.getDecoder().decode("UklGRiIAAABXRUJQVlA4TBUAAAAvAQAAAA9wCqgLIR8Gc/5DCxnR/wAA"),
            "webp" to Base64.getDecoder().decode("UklGRjYAAABXRUJQVlA4ICoAAABwAQCdASoCAAEAAgA0JZACdAFAAAD+8MfndUY52vyS78PNZRGBJWrMIAA="),
            "webp" to rawAlphaWebp,
        )) {
            val id = preparePhoto(subject, bytes, "image/$format", purpose = if (format == "jpeg") "profile" else "editor")
            val command = confirmation(bytes)
            stage(id, bytes)
            success(assetCall(subject, "$id/confirmation", command.toString()), 202)
            val queries = ReadingJdbcObservation.queries.get()
            val updates = ReadingJdbcObservation.updates.get()
            val calls = objectCalls.size
            assertTrue(worker().runOnce())
            println("AST-003 $format jdbcReads=${ReadingJdbcObservation.queries.get() - queries} jdbcWrites=${ReadingJdbcObservation.updates.get() - updates} storage=${objectCalls.size - calls}")
            val counter = ReadingJdbcObservation.queries.get()
            val changes = ReadingJdbcObservation.updates.get()
            val http = assetCall(subject, id.toString())
            val ready = success(http, 200)
            assertEquals(2, ReadingJdbcObservation.queries.get() - counter)
            assertEquals(0, ReadingJdbcObservation.updates.get() - changes)
            println("AST-007 $format jdbcReads=2 jdbcWrites=0 bytes=${http.body().toByteArray().size}")
            assertEquals("ready", ready["state"].asText(), "형식=$format 오류=${ready["errorCode"].asText()}")
            assertEquals("available", ready["assetAvailability"].asText())
            assertTrue(ready["retryAt"].isNull)
            assertEquals("active", ready["protection"].asText())
            val asset = UUID.fromString(ready["assetId"].asText())
            val row = sql.queryForMap("SELECT storage_bucket,storage_key,ready_at FROM app.asset WHERE id=?", asset)
            val bytesAtRest = checkNotNull(objects["${row["storage_bucket"]}/${row["storage_key"]}"])
            if (bytes === rawAlphaWebp) assertTrue(bytesAtRest.contentEquals(rawAlphaWebp))
            val metadata = ready["asset"]
            assertEquals("image/$format", metadata["mimeType"].asText())
            assertEquals(2, metadata["width"].asInt())
            assertEquals(1, metadata["height"].asInt())
            assertEquals(bytesAtRest.size, metadata["byteSize"].asInt())
            assertEquals(sha256(bytesAtRest), metadata["sha256"].asText())
            assertEquals("final/$id/1/${sha256(bytesAtRest)}.${if (format == "jpeg") "jpg" else format}", row["storage_key"])
            assertFalse(bytesAtRest.decodeToString().contains("SyntheticLocation"))
            assertEquals((row["ready_at"] as java.sql.Timestamp).toInstant().plusSeconds(604800), Instant.parse(ready["protectionExpiresAt"].asText()))
            assertEquals(ready, success(assetCall(subject, "$id/confirmation", command.toString()), 200))
            sql.update("UPDATE app.asset SET state='deleted',deleted_at=clock_timestamp() WHERE id=?", asset)
            val unavailable = success(assetCall(subject, id.toString()), 200)
            assertEquals("ready", unavailable["state"].asText())
            assertEquals("unavailable", unavailable["assetAvailability"].asText())
            assertEquals("ASSET_UNAVAILABLE", unavailable["errorCode"].asText())
            assertTrue(unavailable["asset"].isNull)
            assertEquals(ready["version"], unavailable["version"])
        }
    }

    /** 아직 관찰하지 못한 업로드와 형식·치수·해시 불일치를 구분한다. */
    @Test
    fun distinguishesMissingPartialAndInvalidUploads() {
        val (subject, _) = member()
        val bytes = syntheticPhoto("png")
        val id = preparePhoto(subject, bytes)
        val command = confirmation(bytes)
        success(assetCall(subject, "$id/confirmation", command.toString()), 202)
        assertMissingBucketIsProviderFailure(subject, id)
        assertTrue(worker().runOnce())
        val absent = success(assetCall(subject, id.toString()), 200)
        assertEquals("UPLOAD_NOT_OBSERVED", absent["errorCode"].asText())
        assertEquals("active", absent["protection"].asText())
        stage(id, bytes.copyOf(bytes.size / 2))
        makeDue(id)
        assertTrue(worker().runOnce())
        assertEquals("UPLOAD_NOT_OBSERVED", success(assetCall(subject, id.toString()), 200)["errorCode"].asText())
        stage(id, bytes)
        makeDue(id)
        assertTrue(worker().runOnce())
        assertEquals("ready", success(assetCall(subject, id.toString()), 200)["state"].asText())
        for ((actual, mime, width, commandToSend, declaredSize) in listOf(
            InvalidPhoto(bytes, "image/jpeg", 2, confirmation(bytes)),
            InvalidPhoto(bytes, "image/png", 3, confirmation(bytes)),
            InvalidPhoto(bytes, "image/png", 2, confirmation(byteArrayOf(1))),
            InvalidPhoto(bytes.copyOf().also { it[it.lastIndex] = 0 }, "image/png", 2, null),
            InvalidPhoto(ByteArray(6 * 1024 * 1024 + 1), "image/png", 2, confirmation(bytes), bytes.size),
            InvalidPhoto(rawAlphaWebp.copyOf().also { it[38] = 3 }, "image/webp", 2, null),
            InvalidPhoto(
                Base64.getDecoder().decode("UklGRpAAAABXRUJQVlA4WAoAAAACAAAAAQAAAAAAQU5JTQYAAAD/////AABBTk1GLgAAAAAAAAAAAAEAAAAAAHgAAAJWUDhMFQAAAC8BAAAAD3AKqAshHwZz/kMLGdH/AABBTk1GLgAAAAAAAAAAAAEAAAAAAHgAAABWUDhMFgAAAC8BAAAAD3AKqAshHwZz/kMLFYjofwA="),
                "image/webp",
                2,
                null,
            ),
        )) {
            val invalid = preparePhoto(subject, actual, mime, width = width, declaredSize = declaredSize)
            stage(invalid, actual)
            success(assetCall(subject, "$invalid/confirmation", (commandToSend ?: confirmation(actual)).toString()), 202)
            assertTrue(worker().runOnce())
            val failed = success(assetCall(subject, invalid.toString()), 200)
            assertEquals("failed", failed["state"].asText())
            assertEquals("FILE_INVALID", failed["errorCode"].asText())
            assertEquals("released", failed["protection"].asText())
            assertEquals("failed", sql.queryForObject("SELECT state FROM app.asset WHERE id=?", String::class.java, UUID.fromString(failed["assetId"].asText())))
        }
    }

    /** 불완전하거나 요청과 다른 시험 사진과 그 선언의 조합이다. */
    private data class InvalidPhoto(val actual: ByteArray, val mime: String, val width: Int, val command: ObjectNode?, val declaredSize: Int = actual.size)

    /** 같은 외부 HTTP 404라도 버킷 부재는 파일 미관찰로 바꾸지 않는다. */
    private fun assertMissingBucketIsProviderFailure(subject: UUID, id: UUID) {
        onObject.set { exchange ->
            respond(exchange, 404, """{"code":"NoSuchBucket","message":"fixture-private"}""")
            true
        }
        try {
            assertTrue(worker().runOnce())
            val state = success(assetCall(subject, id.toString()), 200)
            assertEquals("verifying", state["state"].asText())
            assertEquals("PROVIDER_UNAVAILABLE", state["errorCode"].asText())
        } finally {
            onObject.set { false }
        }
        makeDue(id)
    }

    /** 복구는 기존 검증 파일에서만 바이트를 그대로 새 객체로 옮긴다. */
    @Test
    fun recoversVerifiedLocalBytesWithoutRecompression() {
        val (subject, _) = member()
        val bytes = jpegWithMetadata()
        val original = preparePhoto(subject, bytes, "image/jpeg")
        stage(original, bytes)
        success(assetCall(subject, "$original/confirmation", confirmation(bytes).toString()), 202)
        assertTrue(worker().runOnce())
        val originalAsset = UUID.fromString(success(assetCall(subject, original.toString()), 200)["assetId"].asText())
        val oldKey = checkNotNull(sql.queryForObject("SELECT storage_key FROM app.asset WHERE id=?", String::class.java, originalAsset))
        val source = checkNotNull(objects["private-final/$oldKey"])
        for (changed in listOf(false, true)) {
            val recovered = preparePhoto(subject, source, "image/jpeg", recovery = originalAsset)
            val input = source.copyOf().also { if (changed) it[18] = (it[18] + 1).toByte() }
            stage(recovered, input)
            success(assetCall(subject, "$recovered/confirmation", confirmation(input).toString()), 202)
            assertTrue(worker().runOnce())
            val result = success(assetCall(subject, recovered.toString()), 200)
            if (changed) {
                assertEquals("RECOVERY_BYTES_MISMATCH", result["errorCode"].asText())
            } else {
                assertEquals("ready", result["state"].asText())
                assertEquals(sha256(source), result["asset"]["sha256"].asText())
                assertTrue(source.contentEquals(objects["private-final/final/$recovered/1/${sha256(source)}.jpg"]))
            }
        }
        assertTrue(source.contentEquals(objects["private-final/$oldKey"]))
    }

    /** 독립 연결 잠금 아래 요청을 겹쳐 실행하여 확인 명령의 단일 접수를 확인한다. */
    @Test
    fun concurrentlyAcceptsOneConfirmationAndKeepsOperationScope() {
        val (subject, actor) = member()
        val bytes = syntheticPhoto("png")
        val id = preparePhoto(subject, bytes)
        val command = confirmation(bytes)
        val altered = command.deepCopy().put("sha256", "d".repeat(64))
        val pool = Executors.newFixedThreadPool(3)
        try {
            database.admin().use { connection ->
                connection.autoCommit = false
                val blocker = connection.prepareStatement("SELECT pg_backend_pid() FROM app.app_user WHERE id=? FOR NO KEY UPDATE").use {
                    it.setObject(1, actor)
                    it.executeQuery().use { rows ->
                        check(rows.next())
                        rows.getInt(1)
                    }
                }
                try {
                    val first = pool.submit<HttpResponse<String>> { assetCall(subject, "$id/confirmation", command.toString()) }
                    awaitDatabaseWait(blocker, 1)
                    val replay = pool.submit<HttpResponse<String>> { assetCall(subject, "$id/confirmation", command.toString()) }
                    val conflict = pool.submit<HttpResponse<String>> { assetCall(subject, "$id/confirmation", altered.toString()) }
                    awaitDatabaseWait(blocker, 3)
                    assertFalse(first.isDone || replay.isDone || conflict.isDone)
                    connection.commit()
                    val accepted = success(first.get(5, TimeUnit.SECONDS), 202)
                    assertEquals(accepted, success(replay.get(5, TimeUnit.SECONDS), 202))
                    expect(conflict.get(5, TimeUnit.SECONDS), 409, "OPERATION_CONFLICT")
                } finally {
                    connection.rollback()
                }
            }
        } finally {
            pool.shutdownNow()
            assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS))
        }
        assertEquals(1, preparationCount(actor))
        assertEquals(2L, sql.queryForObject("SELECT version FROM app.asset_preparation WHERE id=?", Long::class.javaObjectType, id))
        assertTrue(objectCalls.isEmpty())
    }

    /** 로컬 사진의 다섯 번째 실패와 소실 작업 회수는 원본을 보존하고 안전한 경보를 남긴다. */
    @Test
    fun localPhotoRetryExhaustionEmitsSafeAlert() {
        assertPhotoRetryExhaustionAlert(unsplash = false)
    }

    /** 외부 사진의 재시도 소진도 선택 기록을 보존하고 추가 전송 없이 경보한다. */
    @Test
    fun unsplashPhotoRetryExhaustionEmitsSafeAlert() {
        assertPhotoRetryExhaustionAlert(unsplash = true)
    }

    /** 실제 공급자 대역 호출과 별도 DB 조회로 시도 예산·경보·보호 보존을 함께 검사한다. */
    private fun assertPhotoRetryExhaustionAlert(unsplash: Boolean) {
        val events = ch.qos.logback.core.read.ListAppender<ch.qos.logback.classic.spi.ILoggingEvent>()
        val logger = org.slf4j.LoggerFactory.getLogger("com.kostolany.server.assets") as ch.qos.logback.classic.Logger
        events.start()
        logger.addAppender(events)
        /** 원래 공급자 경계의 제품 worker를 그대로 실행한다. */
        val run = { if (unsplash) app.getBean(UnsplashPreparationWorker::class.java).runOnce() else worker().runOnce() }

        /** 실제 대역이 수신한 요청 수만 합산한다. */
        val calls = { if (unsplash) requests.size else objectCalls.size }

        /** 정상 선택 또는 확인 API로 독립된 준비를 접수한다. */
        val prepare = {
            val (subject, _) = member()
            if (unsplash) {
                val (_, result) = chooseUnsplash(subject, "retry-budget-${UUID.randomUUID()}")
                UUID.fromString(result["preparationId"].asText())
            } else {
                val bytes = syntheticPhoto("png")
                preparePhoto(subject, bytes).also { success(assetCall(subject, "$it/confirmation", confirmation(bytes).toString()), 202) }
            }
        }
        try {
            val id = prepare()
            val protection = sql.queryForMap("SELECT deadline_at,protection_expires_at,protection_state,provider_event_state FROM app.asset_preparation WHERE id=?", id)
            if (unsplash) reply.set { respond(it, 503, "{}") }
            val before = calls()
            repeat(5) { index ->
                makeDue(id)
                assertTrue(run())
                assertEquals(
                    if (index == 4) 1 else 0,
                    events.list.count {
                        it.level == ch.qos.logback.classic.Level.WARN && it.formattedMessage.contains(id.toString()) && it.formattedMessage.contains("PREPARATION_STALLED")
                    },
                )
            }
            assertEquals(5, calls() - before)
            assertFalse(run())
            assertEquals(5, calls() - before)
            assertEquals(protection, sql.queryForMap("SELECT deadline_at,protection_expires_at,protection_state,provider_event_state FROM app.asset_preparation WHERE id=?", id))
            assertEquals(true, sql.queryForObject("SELECT state='verifying' AND attempts=5 AND next_attempt_at IS NULL AND lease_token IS NULL AND error_code='PREPARATION_STALLED' FROM app.asset_preparation WHERE id=?", Boolean::class.java, id))

            val lost = prepare()
            sql.update("UPDATE app.asset_preparation SET attempts=5,lease_token=?,lease_until=clock_timestamp()-interval '1 second',next_attempt_at=clock_timestamp()-interval '1 second' WHERE id=?", UUID.randomUUID(), lost)
            val beforeRecovery = calls()
            assertFalse(run())
            assertEquals(beforeRecovery, calls())
            assertEquals(true, sql.queryForObject("SELECT state='verifying' AND protection_state='active' AND attempts=5 AND next_attempt_at IS NULL AND lease_token IS NULL AND error_code='PREPARATION_STALLED' FROM app.asset_preparation WHERE id=?", Boolean::class.java, lost))
            assertEquals(
                1,
                events.list.count {
                    it.level == ch.qos.logback.classic.Level.WARN && it.formattedMessage.contains(lost.toString()) && it.formattedMessage.contains("PREPARATION_STALLED")
                },
            )
            assertTrue(events.list.none { it.formattedMessage.contains(storageKey) || it.formattedMessage.contains("private-staging") || it.formattedMessage.contains("images.unsplash.com") })
            println("Photo retry budget origin=${if (unsplash) "unsplash" else "local"} providerCalls=5 recoveryCalls=0 alerts=2")
        } finally {
            logger.detachAppender(events)
            events.stop()
        }
    }

    /** 기한과 자동 재시도 소진이 재전송으로 연장되지 않는지 확인한다. */
    @Test
    fun retainsStalledAndExpiredResultsWithoutGetWrites() {
        val (subject, _) = member()
        val photo = syntheticPhoto("png")
        val id = preparePhoto(subject, photo)
        val payload = confirmation(photo).toString()
        success(assetCall(subject, "$id/confirmation", payload), 202)
        repeat(5) {
            makeDue(id)
            assertTrue(worker().runOnce())
        }
        val stalled = success(assetCall(subject, id.toString()), 200)
        assertEquals("PREPARATION_STALLED", stalled["errorCode"].asText())
        assertTrue(stalled["retryAt"].isNull)
        assertEquals(stalled, success(assetCall(subject, "$id/confirmation", payload), 202))
        assertFalse(worker().runOnce())
        val expired = preparePhoto(subject, photo)
        moveDeadline(expired, -1)
        val before = databaseCounts()
        assertEquals("awaiting_upload", success(assetCall(subject, expired.toString()), 200)["state"].asText())
        assertEquals(before, databaseCounts())
        val failed = success(assetCall(subject, "$expired/confirmation", confirmation(photo).toString()), 200)
        assertEquals("PREPARATION_EXPIRED", failed["errorCode"].asText())
        assertEquals("expired", failed["protection"].asText())
        assertEquals(failed, success(assetCall(subject, expired.toString()), 200))
        assertEquals(5, objectCalls.count { it.first == "GET" })
    }

    /** 준비가 곧 만료되면 임대와 다음 재시도 모두 마감에 맞추고 외부 호출 없이 종결한다. */
    @Test
    fun boundsVerificationLeaseAndRetryByPreparationDeadline() {
        val (subject, _) = member()
        val bytes = syntheticPhoto("png")
        val request = localInput(origin = "camera")
        (request["file"] as ObjectNode).put("mimeType", "image/png").put("byteSize", bytes.size).put("width", 2).put("height", 1)
        val prepared = success(startPreparation(subject, request.toString()), 201)["preparation"]
        val id = UUID.fromString(prepared["preparationId"].asText())
        success(assetCall(subject, "$id/confirmation", confirmation(bytes).toString()), 202)
        moveDeadline(id, 20)
        assertEquals(1, sql.update("UPDATE app.asset_preparation SET attempts=3 WHERE id=?", id))
        val reached = CountDownLatch(1)
        val release = CountDownLatch(1)
        onObject.set {
            reached.countDown()
            check(release.await(5, TimeUnit.SECONDS))
            false
        }
        val pool = Executors.newSingleThreadExecutor()
        val observed = try {
            val pending = pool.submit<Boolean> { worker().runOnce() }
            assertTrue(reached.await(5, TimeUnit.SECONDS))
            val timing = sql.queryForMap("SELECT deadline_at,lease_until FROM app.asset_preparation WHERE id=?", id)
            release.countDown()
            assertTrue(pending.get(5, TimeUnit.SECONDS))
            timing
        } finally {
            release.countDown()
            pool.shutdownNow()
            assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS))
            onObject.set { false }
        }
        val retry = success(assetCall(subject, id.toString()), 200)
        assertEquals("UPLOAD_NOT_OBSERVED", retry["errorCode"].asText())
        assertAll(
            { assertEquals(observed["deadline_at"], observed["lease_until"], "작업 임대의 상한") },
            { assertEquals(retry["deadlineAt"], retry["retryAt"], "재시도 시각의 상한") },
        )
        moveDeadline(id, -1)
        assertEquals(1, sql.update("UPDATE app.asset_preparation SET next_attempt_at=deadline_at WHERE id=?", id))
        assertFalse(worker().runOnce())
        val expired = success(assetCall(subject, id.toString()), 200)
        assertEquals("PREPARATION_EXPIRED", expired["errorCode"].asText())
        assertEquals("expired", expired["protection"].asText())
        assertTrue(expired["retryAt"].isNull)
        assertEquals("failed", sql.queryForObject("SELECT state FROM app.asset WHERE id=?", String::class.java, UUID.fromString(expired["assetId"].asText())))
        assertEquals(1, objectCalls.size)
    }

    /** 외부 쓰기 뒤 확정 거래가 실패하면 같은 예약 객체에서만 복구한다. */
    @Test
    fun reusesReservedObjectAfterDeferredCommitFailure() {
        val (subject, _) = member()
        val bytes = syntheticPhoto("png")
        val id = preparePhoto(subject, bytes)
        val command = confirmation(bytes).toString()
        stage(id, bytes)
        success(assetCall(subject, "$id/confirmation", command), 202)
        admin(
            """
            CREATE FUNCTION foundation_fixture.reject_photo_commit() RETURNS trigger LANGUAGE plpgsql AS '
            BEGIN IF NEW.id = ''$id'' AND NEW.state = ''ready'' THEN RAISE EXCEPTION USING ERRCODE = ''23514''; END IF; RETURN NEW; END';
            CREATE CONSTRAINT TRIGGER reject_photo_commit AFTER UPDATE ON app.asset_preparation
            DEFERRABLE INITIALLY DEFERRED FOR EACH ROW EXECUTE FUNCTION foundation_fixture.reject_photo_commit()
            """.trimIndent(),
        )
        val key = try {
            assertEquals("INTERNAL_ERROR", assertThrows(ApiFailure::class.java) { worker().runOnce() }.code)
            val pending = success(assetCall(subject, id.toString()), 200)
            assertEquals("verifying", pending["state"].asText())
            assertEquals("preparing", sql.queryForObject("SELECT state FROM app.asset WHERE id=?", String::class.java, UUID.fromString(pending["assetId"].asText())))
            val reserved = checkNotNull(sql.queryForObject("SELECT reserved_final_key FROM app.asset_preparation WHERE id=?", String::class.java, id))
            assertTrue(objects.containsKey("private-final/$reserved"))
            reserved
        } finally {
            admin("DROP TRIGGER reject_photo_commit ON app.asset_preparation; DROP FUNCTION foundation_fixture.reject_photo_commit()")
        }
        objects.remove("private-staging/staging/$id/source")
        sql.update("UPDATE app.asset_preparation SET lease_until=clock_timestamp()-interval '1 second' WHERE id=?", id)
        assertTrue(worker().runOnce())
        assertEquals("ready", success(assetCall(subject, "$id/confirmation", command), 200)["state"].asText())
        assertEquals(listOf("private-final/$key"), objectCalls.filter { it.first == "POST" }.map { it.second })
        assertTrue(objectCalls.contains("GET" to "authenticated/private-final/$key"))
    }

    /** 확정 결과 수신 유실과 늦은 임대 결과를 실제 파일 쓰기 대역에서 경합시킨다. */
    @Test
    fun expiredLeaseCannotOverwriteNewWorkerResult() {
        val (subject, actor) = member()
        val bytes = syntheticPhoto("png")
        val id = preparePhoto(subject, bytes)
        stage(id, bytes)
        success(assetCall(subject, "$id/confirmation", confirmation(bytes).toString()), 202)
        val firstFinal = CountDownLatch(1)
        val release = CountDownLatch(1)
        val first = java.util.concurrent.atomic.AtomicBoolean(true)
        onObject.set { exchange ->
            if (exchange.requestMethod != "POST" || !first.getAndSet(false)) {
                false
            } else {
                firstFinal.countDown()
                check(release.await(8, TimeUnit.SECONDS))
                respond(exchange, 503, """{"message":"fixture-private ignored"}""")
                true
            }
        }
        val pool = Executors.newSingleThreadExecutor()
        try {
            val pending = pool.submit<Boolean> { worker().runOnce() }
            assertTrue(firstFinal.await(5, TimeUnit.SECONDS))
            val old = sql.queryForObject("SELECT lease_token FROM app.asset_preparation WHERE id=?", UUID::class.java, id)
            database.admin().use { connection ->
                connection.autoCommit = false
                try {
                    connection.prepareStatement("SELECT id FROM app.app_user WHERE id=? FOR NO KEY UPDATE NOWAIT").use {
                        it.setObject(1, actor)
                        assertTrue(it.executeQuery().use { rows -> rows.next() })
                    }
                    connection.prepareStatement("UPDATE app.asset_preparation SET lease_until=clock_timestamp()-interval '1 second' WHERE id=?").use {
                        it.setObject(1, id)
                        assertEquals(1, it.executeUpdate())
                    }
                    connection.commit()
                } finally {
                    connection.rollback()
                }
            }
            assertFalse(pending.isDone)
            assertTrue(worker().runOnce())
            val ready = success(assetCall(subject, id.toString()), 200)
            assertEquals("ready", ready["state"].asText())
            assertEquals("2", sql.queryForObject("SELECT attempts::text FROM app.asset_preparation WHERE id=? AND lease_token IS DISTINCT FROM ?", String::class.java, id, old))
            release.countDown()
            assertTrue(pending.get(5, TimeUnit.SECONDS))
            assertEquals(ready, success(assetCall(subject, id.toString()), 200))
            assertEquals(1, objects.keys.count { it.startsWith("private-final/final/$id/") })
        } finally {
            release.countDown()
            pool.shutdownNow()
            assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS))
        }
    }

    /** 실제 외부 쓰기 완료 뒤 응답이 없어도 예약 위치의 해시를 대조한다. */
    @Test
    fun recoversStorageResponseLossAndRejectsConflictingExistingBytes() {
        val (subject, _) = member()
        val bytes = syntheticPhoto("png")
        for (differentBytes in listOf(false, true)) {
            val id = preparePhoto(subject, bytes)
            stage(id, bytes)
            success(assetCall(subject, "$id/confirmation", confirmation(bytes).toString()), 202)
            onObject.set { exchange ->
                if (exchange.requestMethod == "POST") {
                    val path = exchange.requestURI.rawPath.removePrefix("/storage/v1/object/")
                    val body = exchange.requestBody.readAllBytes()
                    assertFalse(objects.containsKey(path))
                    objects[path] = if (differentBytes) byteArrayOf(1, 2, 3) else body
                    exchange.sendResponseHeaders(200, 64)
                    exchange.responseBody.write(byteArrayOf(1))
                    exchange.responseBody.flush()
                    true
                } else {
                    false
                }
            }
            val writesBefore = objectCalls.count { it.first == "POST" }
            assertTrue(worker().runOnce())
            val pending = success(assetCall(subject, id.toString()), 200)
            assertEquals("PROVIDER_UNAVAILABLE", pending["errorCode"].asText())
            assertTrue(pending["asset"].isNull)
            makeDue(id)
            assertTrue(worker().runOnce())
            val result = success(assetCall(subject, id.toString()), 200)
            assertEquals(if (differentBytes) "failed" else "ready", result["state"].asText())
            if (differentBytes) assertEquals("TRANSFORM_RESULT_CONFLICT", result["errorCode"].asText())
            assertEquals(writesBefore + 1, objectCalls.count { it.first == "POST" })
        }
    }

    /** 작업 중 heartbeat를 관측하고 마감이 지나면 늦은 파일 저장의 확정을 차단한다. */
    @Test
    fun renewsLeaseAndFencesDeadlineDuringExternalWrite() {
        val (subject, _) = member()
        val bytes = syntheticPhoto("png")
        val id = preparePhoto(subject, bytes)
        stage(id, bytes)
        val command = confirmation(bytes).toString()
        success(assetCall(subject, "$id/confirmation", command), 202)
        val reached = CountDownLatch(1)
        val release = CountDownLatch(1)
        onObject.set { exchange ->
            if (exchange.requestMethod == "POST") {
                reached.countDown()
                check(release.await(9, TimeUnit.SECONDS))
            }
            false
        }
        val pool = Executors.newSingleThreadExecutor()
        try {
            val pending = pool.submit<Boolean> { worker().runOnce() }
            assertTrue(reached.await(5, TimeUnit.SECONDS))
            val initial = checkNotNull(sql.queryForObject("SELECT lease_until FROM app.asset_preparation WHERE id=?", java.sql.Timestamp::class.java, id))
            val end = System.nanoTime() + TimeUnit.SECONDS.toNanos(7)
            var renewed = false
            while (!renewed && System.nanoTime() < end) {
                renewed = checkNotNull(sql.queryForObject("SELECT lease_until>? FROM app.asset_preparation WHERE id=?", Boolean::class.javaObjectType, initial, id))
                if (!renewed) java.util.concurrent.locks.LockSupport.parkNanos(TimeUnit.MILLISECONDS.toNanos(30))
            }
            assertTrue(renewed)
            moveDeadline(id, -1)
            assertFalse(pending.isDone)
            assertEquals("verifying", success(assetCall(subject, id.toString()), 200)["state"].asText())
            release.countDown()
            assertTrue(pending.get(5, TimeUnit.SECONDS))
            val result = success(assetCall(subject, "$id/confirmation", command), 200)
            assertEquals("PREPARATION_EXPIRED", result["errorCode"].asText())
            assertEquals("expired", result["protection"].asText())
            assertTrue(result["asset"].isNull)
        } finally {
            release.countDown()
            pool.shutdownNow()
            assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS))
        }
    }

    /** 대표 준비 분포에서 조회와 due 스캔이 기존 인덱스를 사용하는지 확인한다. */
    @Test
    fun measuresPreparationStatusAndClaimPlans() {
        val (subject, actor) = member()
        val bytes = syntheticPhoto("png")
        val id = preparePhoto(subject, bytes)
        success(assetCall(subject, "$id/confirmation", confirmation(bytes).toString()), 202)
        sql.update(
            """
            WITH rows AS (
                INSERT INTO app.asset(id,uploader_id,purpose,origin)
                SELECT gen_random_uuid(),?,'editor','library' FROM generate_series(1,2400) RETURNING id,uploader_id
            )
            INSERT INTO app.asset_preparation(id,actor_id,asset_id,operation_id,request_fingerprint,purpose,state,staging_bucket,staging_key,
              declared_mime,declared_size,declared_width,declared_height,transform_version,deadline_at,protection_expires_at)
            SELECT gen_random_uuid(),uploader_id,id,gen_random_uuid(),decode(repeat('ab',32),'hex'),'editor','awaiting_upload','private-staging','fixture/'||id,
              'image/png',1234,2,1,1,CURRENT_TIMESTAMP+interval '24 hours',CURRENT_TIMESTAMP+interval '24 hours' FROM rows
            """.trimIndent(),
            actor,
        )
        admin("ANALYZE app.asset_preparation; ANALYZE app.asset")
        val observed = ConcurrentLinkedQueue<String>()
        check(
            ReadingJdbcObservation.afterSuccessfulQuery.compareAndSet(null) { query, _ ->
                if (query.startsWith("SELECT p.id,p.operation_id") || query.startsWith("SELECT actor_id,id FROM app.asset_preparation")) observed.add(query)
            },
        )
        try {
            success(assetCall(subject, id.toString()), 200)
            assertEquals(1, app.getBean(com.kostolany.server.assets.application.LocalPhotoVerification::class.java).due().count { it.id == id })
        } finally {
            ReadingJdbcObservation.afterSuccessfulQuery.set(null)
        }
        val prefix = "EXPLAIN (ANALYZE, BUFFERS, FORMAT JSON) "
        val status = sql.queryForList(prefix + observed.single { it.startsWith("SELECT p.id,p.operation_id") }, actor, id).first().values.first().toString()
        val due = sql.queryForList(prefix + observed.single { it.startsWith("SELECT actor_id,id") }).first().values.first().toString()
        assertTrue(status.contains("db_ast_02_10"))
        assertTrue(due.contains("db_ast_02_ix_4"))
        val output = Path.of(System.getProperty("project.root"), "build/reports/asset-confirmation-stage7/query-plans.json")
        Files.createDirectories(output.parent)
        Files.writeString(output, mapper.writeValueAsString(mapOf("status" to mapper.readTree(status), "claimDue" to mapper.readTree(due))))
    }

    /** 확인 접수 실패의 롤백과 연결을 잃은 요청의 커밋을 독립 DB 연결로 확인한다. */
    @Test
    fun recoversConfirmationAfterCommitFailureAndClientDisconnect() {
        val (subject, actor) = member()
        val bytes = syntheticPhoto("png")
        val id = preparePhoto(subject, bytes)
        val command = confirmation(bytes)
        admin(
            """
            CREATE FUNCTION foundation_fixture.reject_confirmation_commit() RETURNS trigger LANGUAGE plpgsql AS '
            BEGIN IF NEW.id = ''$id'' AND NEW.state = ''verifying'' THEN RAISE EXCEPTION USING ERRCODE = ''23514''; END IF; RETURN NEW; END';
            CREATE CONSTRAINT TRIGGER reject_confirmation_commit AFTER UPDATE ON app.asset_preparation
            DEFERRABLE INITIALLY DEFERRED FOR EACH ROW EXECUTE FUNCTION foundation_fixture.reject_confirmation_commit()
            """.trimIndent(),
        )
        try {
            expect(assetCall(subject, "$id/confirmation", command.toString()), 500, "INTERNAL_ERROR", "checkOperation")
            val current = success(assetCall(subject, id.toString()), 200)
            assertEquals(1, current["version"].asInt())
            assertEquals("awaiting_upload", current["state"].asText())
            assertTrue(current["confirmationOperationId"].isNull && current["retryAt"].isNull)
        } finally {
            admin("DROP TRIGGER reject_confirmation_commit ON app.asset_preparation; DROP FUNCTION foundation_fixture.reject_confirmation_commit()")
        }
        database.admin().use { connection ->
            connection.autoCommit = false
            try {
                val blocker = connection.prepareStatement("SELECT pg_backend_pid() FROM app.app_user WHERE id=? FOR NO KEY UPDATE").use {
                    it.setObject(1, actor)
                    it.executeQuery().use { rows ->
                        check(rows.next())
                        rows.getInt(1)
                    }
                }
                Socket().use { socket ->
                    socket.connect(InetSocketAddress("127.0.0.1", app.webServer.port), 3000)
                    socket.setSoLinger(true, 0)
                    val body = command.toString().encodeToByteArray()
                    val head = "POST $preparationPath/$id/confirmation HTTP/1.1\r\nHost: 127.0.0.1\r\nAuthorization: Bearer ${token(subject)}\r\n" +
                        "Content-Type: application/json\r\nContent-Length: ${body.size}\r\nConnection: close\r\n\r\n"
                    socket.getOutputStream().apply {
                        write(head.toByteArray(Charsets.US_ASCII))
                        write(body)
                        flush()
                    }
                    awaitDatabaseWait(blocker, 1)
                }
                connection.commit()
            } finally {
                connection.rollback()
            }
        }
        val end = System.nanoTime() + TimeUnit.SECONDS.toNanos(5)
        var committed: UUID? = null
        while (committed == null && System.nanoTime() < end) {
            committed = sql.queryForObject("SELECT confirmation_operation_id FROM app.asset_preparation WHERE id=?", UUID::class.java, id)
            if (committed == null) java.util.concurrent.locks.LockSupport.parkNanos(TimeUnit.MILLISECONDS.toNanos(20))
        }
        assertEquals(command["operationId"].asText(), committed.toString())
        val current = success(assetCall(subject, id.toString()), 200)
        assertEquals(2, current["version"].asInt())
        assertEquals(current, success(assetCall(subject, "$id/confirmation", command.toString()), 202))
        assertEquals(1, preparationCount(actor))
    }

    /** 상태 조회 장애를 부재나 기본값으로 해석하지 않고 복구 뒤 동일 결과를 읽는다. */
    @Test
    fun reportsDatabaseReadFailureWithoutChangingPreparation() {
        val (subject, _) = member()
        val id = preparePhoto(subject, syntheticPhoto("png"))
        val before = success(assetCall(subject, id.toString()), 200)
        admin("REVOKE SELECT ON app.asset FROM foundation_runtime")
        try {
            expect(assetCall(subject, id.toString()), 503, "WRITE_RETRY_REQUIRED", "later")
        } finally {
            admin("GRANT SELECT ON app.asset TO foundation_runtime")
        }
        assertEquals(before, success(assetCall(subject, id.toString()), 200))
    }

    /** 자동으로 확인을 마친 프로필 자산이 기존 Save에서만 확정 참조가 된다. */
    @Test
    fun scheduledWorkerMakesProfileAssetAttachable() {
        val (subject, actor) = member()
        val bytes = syntheticPhoto("png")
        val id = preparePhoto(subject, bytes, purpose = "profile")
        val pending = success(assetCall(subject, id.toString()), 200)
        val assetId = pending["assetId"].asText()
        val body = mapper.writeValueAsString(mapOf("operationId" to UUID.randomUUID(), "expectedVersion" to 1, "name" to "합성 사용자", "bio" to "", "pronouns" to emptyList<String>(), "photoAssetId" to assetId))
        val request = HttpRequest.newBuilder(URI("http://127.0.0.1:${app.webServer.port}/v1/me/profile"))
            .header("Authorization", "Bearer ${token(subject)}").header("Content-Type", "application/json").timeout(Duration.ofSeconds(10))
            .PUT(HttpRequest.BodyPublishers.ofString(body)).build()
        expect(client.send(request, HttpResponse.BodyHandlers.ofString()), 409, "ASSET_NOT_ATTACHABLE")
        stage(id, bytes)
        val externalWrite = CountDownLatch(1)
        onObject.set { exchange ->
            if (exchange.requestMethod == "POST") externalWrite.countDown()
            false
        }
        success(assetCall(subject, "$id/confirmation", confirmation(bytes).toString()), 202)
        val scheduler = launch(accessKey, scheduled = true)
        try {
            assertTrue(externalWrite.await(5, TimeUnit.SECONDS))
            val end = System.nanoTime() + TimeUnit.SECONDS.toNanos(5)
            var ready = checkNotNull(sql.queryForObject("SELECT state FROM app.asset_preparation WHERE id=?", String::class.java, id))
            while (ready != "ready" && System.nanoTime() < end) {
                java.util.concurrent.locks.LockSupport.parkNanos(TimeUnit.MILLISECONDS.toNanos(30))
                ready = checkNotNull(sql.queryForObject("SELECT state FROM app.asset_preparation WHERE id=?", String::class.java, id))
            }
            assertEquals("ready", ready)
            assertEquals(null, sql.queryForObject("SELECT photo_asset_id FROM app.profile WHERE user_id=?", UUID::class.java, actor))
            success(client.send(request, HttpResponse.BodyHandlers.ofString()), 200)
            assertEquals(assetId, sql.queryForObject("SELECT photo_asset_id::text FROM app.profile WHERE user_id=?", String::class.java, actor))
            assertEquals("transferred", success(assetCall(subject, id.toString()), 200)["protection"].asText())
            println("Asset scheduler endpoints: Spring=127.0.0.1:${scheduler.webServer.port}")
        } finally {
            scheduler.close()
        }
    }

    /** 전체 외부 응답이 지연되면 준비를 보존하고 동시 객체 생성은 기존 바이트로 판정한다. */
    @Test
    fun retriesStorageTimeoutAndVerifiesDuplicateWrite() {
        val (subject, _) = member()
        val bytes = syntheticPhoto("png")
        val id = preparePhoto(subject, bytes)
        stage(id, bytes)
        val command = confirmation(bytes).toString()
        success(assetCall(subject, "$id/confirmation", command), 202)
        val reached = CountDownLatch(1)
        val release = CountDownLatch(1)
        onObject.set { exchange ->
            if (exchange.requestMethod == "GET") {
                exchange.sendResponseHeaders(200, bytes.size.toLong())
                exchange.responseBody.write(bytes, 0, 1)
                exchange.responseBody.flush()
                reached.countDown()
                check(release.await(16, TimeUnit.SECONDS))
                true
            } else {
                false
            }
        }
        val pool = Executors.newSingleThreadExecutor()
        try {
            val working = pool.submit<Boolean> { worker().runOnce() }
            assertTrue(reached.await(5, TimeUnit.SECONDS))
            assertFalse(working.isDone)
            assertTrue(working.get(13, TimeUnit.SECONDS))
            val current = success(assetCall(subject, id.toString()), 200)
            assertEquals("verifying", current["state"].asText())
            assertEquals("PROVIDER_UNAVAILABLE", current["errorCode"].asText())
            assertTrue(current["asset"].isNull)
        } finally {
            release.countDown()
            pool.shutdownNow()
            assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS))
        }
        onObject.set { exchange ->
            if (exchange.requestMethod == "POST") {
                val path = exchange.requestURI.rawPath.removePrefix("/storage/v1/object/")
                objects[path] = exchange.requestBody.readAllBytes()
                respond(exchange, 400, """{"statusCode":"409","error":"Duplicate","message":"The resource already exists"}""")
                true
            } else {
                false
            }
        }
        makeDue(id)
        assertTrue(worker().runOnce())
        assertEquals("ready", success(assetCall(subject, "$id/confirmation", command), 200)["state"].asText())
        assertEquals(1, objectCalls.count { it.first == "POST" })
        assertEquals(1, objectCalls.count { it.second.startsWith("authenticated/private-final/") })
    }

    /** 제품 검증 worker에 다음 작업을 한 번 수행하도록 요청한다. */
    private fun worker(): LocalPhotoVerificationWorker = app.getBean(LocalPhotoVerificationWorker::class.java)

    /** 실제 업로드 확인과 프로필 저장 뒤 공개 사진 및 소유자 문맥을 검증한다. */
    @Test
    fun readsCurrentProfileAndPreparationOnly() {
        val (subject, actor) = member()
        val stranger = member()
        val (preparation, asset) = readyForRead(subject, "profile")
        saveReadProfile(subject, 1, asset)
        val before = readState(asset, preparation)
        val published = "context=profile&contextId=$actor"
        val owned = "context=preparation&contextId=$preparation"
        val guest = signedRead(readPhoto(asset, published))
        val version = guest["asset"]["version"].asLong()
        assertEquals(guest["asset"], signedRead(readPhoto(asset, "$owned&expectedAssetVersion=$version", subject))["asset"])
        assertEquals(2, readCalls.size)
        val path = sql.queryForObject("SELECT storage_key FROM app.asset WHERE id=?", String::class.java, asset)
        assertTrue(readCalls.all { it == "${readPrefix}private-final/$path" })
        assertEquals(before, readState(asset, preparation))
        expect(readPhoto(asset, owned), 401, "AUTH_REQUIRED", "reauthenticate")
        expect(readPhoto(asset, "$owned&expectedAssetVersion=99", stranger.first), 404, "RESOURCE_NOT_FOUND")
        expect(readPhoto(UUID.randomUUID(), owned, subject), 404, "RESOURCE_NOT_FOUND")
        expect(readPhoto(asset, "context=profile&contextId=${stranger.second}", subject), 404, "RESOURCE_NOT_FOUND")
        expect(readPhoto(asset, "context=preparation&contextId=${UUID.randomUUID()}", subject), 404, "RESOURCE_NOT_FOUND")
        expect(readPhoto(asset, "$owned&expectedAssetVersion=99", subject), 409, "ASSET_VERSION_CHANGED", "reload")
        expect(readPhoto(asset, published, bearer = "invalid"), 401, "AUTH_INVALID")
        expect(readPhoto(asset, published, UUID.randomUUID()), 409, "ACCOUNT_NOT_INITIALIZED")
        for (query in listOf("", "context=profile", "context=hold&contextId=$actor", "$published&context=profile", "$published&revisionId=$preparation", "$published&contentVersion=current", "$published&friendLinkToken=fixture", "$published&bucket=private-staging", "$published&expectedAssetVersion=0", "$published&expectedAssetVersion=9007199254740992", "$published&expectedAssetVersion=", "$published&expectedAssetVersion=1&expectedAssetVersion=2", "context=profile&contextId=1-1-1-1-1")) {
            expect(readPhoto(asset, query), 400, "VALIDATION_FAILED")
        }
        expect(readPhoto("bad", published), 400, "VALIDATION_FAILED")
        expect(readPhoto(asset, published, input = "{}"), 400, "VALIDATION_FAILED")
        assertEquals(2, readCalls.size)
        val clock = app.getBean(Clock::class.java) as AdjustableAssetFixtureClock
        assertEquals(Instant.ofEpochSecond(assetTime.epochSecond + 60), Instant.parse(guest["access"]["expiresAt"].asText()))
        clock.now = assetTime.plusSeconds(61)
        val renewed = signedRead(readPhoto(asset, published))
        assertEquals(Instant.ofEpochSecond(clock.now.epochSecond + 60), Instant.parse(renewed["access"]["expiresAt"].asText()))
        assertTrue(guest["access"]["url"] != renewed["access"]["url"])
        val (_, replacement) = readyForRead(subject, "profile")
        saveReadProfile(subject, 2, replacement)
        expect(readPhoto(asset, published), 404, "RESOURCE_NOT_FOUND")
        signedRead(readPhoto(replacement, published))
        saveReadProfile(subject, 3, null)
        expect(readPhoto(replacement, published), 404, "RESOURCE_NOT_FOUND")
        sql.update("UPDATE app.asset SET state='deleting',delete_token=?,delete_lease_until=clock_timestamp()+interval '30 seconds' WHERE id=?", UUID.randomUUID(), asset)
        expect(readPhoto(asset, owned, subject), 404, "RESOURCE_NOT_FOUND")
        sql.update("UPDATE app.asset SET state='deleted',deleted_at=clock_timestamp() WHERE id=?", asset)
        expect(readPhoto(asset, owned, subject), 404, "RESOURCE_NOT_FOUND")
    }

    /** 본인 문서에서 시작한 사진을 발행 버전과 다시 결속하고 공유 및 Block을 적용한다. */
    @Test
    fun readsOnlyCurrentDraftAndStoryImage() {
        val (subject, actor) = member()
        val viewer = member()
        val (preparation, asset) = readyForRead(subject)
        val draft = UUID.randomUUID()
        val command = readDraftCommand(asset, 0)
        success(readApp("/v1/me/drafts/$draft", subject, "PUT", command.toString()), 200)
        val draftQuery = "context=draft&contextId=$draft"
        val before = readState(asset, preparation)
        signedRead(readPhoto(asset, draftQuery, subject))
        assertEquals(before, readState(asset, preparation))
        expect(readPhoto(asset, draftQuery, viewer.first), 404, "RESOURCE_NOT_FOUND")
        expect(readPhoto(asset, draftQuery), 401, "AUTH_REQUIRED", "reauthenticate")
        expect(readPhoto(UUID.randomUUID(), draftQuery, subject), 404, "RESOURCE_NOT_FOUND")

        success(readApp("/v1/me/drafts/$draft", subject, "PUT", readDraftCommand(null, 1).toString()), 200)
        expect(readPhoto(asset, draftQuery, subject), 404, "RESOURCE_NOT_FOUND")
        val saved = readDraftCommand(asset, 2)
        success(readApp("/v1/me/drafts/$draft", subject, "PUT", saved.toString()), 200)
        val publish = saved.deepCopy().put("operationId", UUID.randomUUID().toString()).put("expectedStoredVersion", 3)
        val result = success(readApp("/v1/me/drafts/$draft/publications", subject, "POST", publish.toString()), 201)
        val story = UUID.fromString(result["storyId"].asText())
        val revision = UUID.fromString(result["revisionId"].asText())
        val read = json(readApp("/v1/stories/$story", null))
        val storyQuery = "context=story&contextId=$story"
        val currentQuery = "$storyQuery&contentVersion=${read["contentVersion"].asText()}"
        expect(readPhoto(asset, draftQuery, subject), 404, "RESOURCE_NOT_FOUND")
        val afterPublish = readState(asset, preparation)
        signedRead(readPhoto(asset, currentQuery))
        signedRead(readPhoto(asset, currentQuery, viewer.first))
        assertEquals(afterPublish, readState(asset, preparation))
        expect(readPhoto(asset, storyQuery), 400, "VALIDATION_FAILED")
        expect(readPhoto(asset, "$storyQuery&contentVersion=${"a".repeat(97)}"), 400, "VALIDATION_FAILED")
        expect(readPhoto(asset, "$storyQuery&contentVersion=cv1:$revision:adult"), 409, "CONTENT_VERSION_CHANGED", "reload")
        expect(readPhoto(asset, "$storyQuery&contentVersion=cv1:${UUID.randomUUID()}:body"), 409, "CONTENT_VERSION_CHANGED", "reload")
        expect(readPhoto(UUID.randomUUID(), currentQuery), 404, "RESOURCE_NOT_FOUND")

        val (grantId, grant) = readGrant(story, actor)
        signedRead(readPhoto(asset, "$currentQuery&friendLinkToken=$grant"))
        expect(readPhoto(asset, "context=story&contextId=${UUID.randomUUID()}&contentVersion=cv1:$revision:body&friendLinkToken=$grant"), 404, "SHARE_TARGET_UNAVAILABLE")
        sql.update("INSERT INTO app.block(actor_id,writer_id,active,version) VALUES(?,?,true,1)", viewer.second, actor)
        expect(readPhoto(asset, "$currentQuery&friendLinkToken=$grant&expectedAssetVersion=99", viewer.first), 403, "STORY_ACCESS_DENIED")
        sql.update("DELETE FROM app.friend_link_grant WHERE id=?", grantId)
        expect(readPhoto(asset, "$currentQuery&friendLinkToken=$grant"), 404, "SHARE_TARGET_UNAVAILABLE")
        signedRead(readPhoto(asset, currentQuery))
        val replacement = UUID.randomUUID()
        database.admin().use { connection ->
            connection.autoCommit = false
            connection.prepareStatement(
                """
                INSERT INTO app.published_revision(id,story_id,revision_number,kind,title,payload,presentation,content_hash,reading_minutes,selection_schema_version)
                SELECT ?,story_id,revision_number+1,kind,title,?::jsonb,presentation,decode(repeat('11',32),'hex'),reading_minutes,selection_schema_version
                FROM app.published_revision WHERE id=?
                """.trimIndent(),
            ).use {
                it.setObject(1, replacement)
                it.setString(2, readDraftCommand(null, 0)["document"].toString())
                it.setObject(3, revision)
                assertEquals(1, it.executeUpdate())
            }
            connection.prepareStatement("UPDATE app.story SET current_revision_id=? WHERE id=?").use {
                it.setObject(1, replacement)
                it.setObject(2, story)
                assertEquals(1, it.executeUpdate())
            }
            connection.commit()
        }
        expect(readPhoto(asset, currentQuery), 404, "RESOURCE_NOT_FOUND")
        expect(readPhoto(asset, "$storyQuery&contentVersion=cv1:$replacement:body"), 404, "RESOURCE_NOT_FOUND")
    }

    /** 준비 전 오류, 검증된 외부 주소와 서명 공급자의 실패를 구별한다. */
    @Test
    fun readsExternalAssetAndRejectsMismatchedStorageCapabilities() {
        val (subject, actor) = member()
        val bytes = syntheticPhoto("png")
        val pending = preparePhoto(subject, bytes)
        val pendingAsset = success(assetCall(subject, pending.toString()), 200)["assetId"].asText()
        expect(readPhoto(pendingAsset, "context=preparation&contextId=$pending&expectedAssetVersion=99", subject), 409, "ASSET_NOT_READY", "later")
        reply.set { respond(it, 200, list(photo("external-fixture"))) }
        val selected = json(call(subject))["items"][0]["selectionToken"].asText()
        val external = success(startPreparation(subject, externalInput(selected).toString()), 201)["preparation"]
        val externalId = UUID.fromString(external["assetId"].asText())
        val externalPreparation = UUID.fromString(external["preparationId"].asText())
        val externalQuery = "context=preparation&contextId=$externalPreparation"
        val verifiedMetadata = mapper.readTree(
            """{"imageUrl":"https://images.unsplash.com/external-fixture?ixid=fixture","photographerName":"합성 사진가","photographerUrl":"https://unsplash.com/@fixture?utm_source=kostolany&utm_medium=referral","providerName":"Unsplash","providerUrl":"https://unsplash.com/?utm_source=kostolany&utm_medium=referral"}""",
        ) as ObjectNode
        expect(readPhoto(externalId, externalQuery, subject), 409, "ASSET_NOT_READY")
        database.runtime.connection.use { connection ->
            connection.autoCommit = false
            connection.prepareStatement("UPDATE app.asset SET state='ready',ready_at=clock_timestamp(),width=1200,height=800,version=2,credit='합성 출처',provider_metadata=?::jsonb WHERE id=?").use {
                it.setString(1, verifiedMetadata.toString())
                it.setObject(2, externalId)
                assertEquals(1, it.executeUpdate())
            }
            connection.prepareStatement("UPDATE app.asset_preparation SET state='ready',version=2,completed_at=clock_timestamp() WHERE id=?").use {
                it.setObject(1, externalPreparation)
                assertEquals(1, it.executeUpdate())
            }
            connection.commit()
        }
        val before = readState(externalId, externalPreparation)
        val externalRead = json(readPhoto(externalId, externalQuery, subject))
        assertEquals("external", externalRead["access"]["kind"].asText())
        assertEquals("https://images.unsplash.com/external-fixture?ixid=fixture", externalRead["access"]["url"].asText())
        assertTrue(externalRead["access"]["expiresAt"].isNull)
        assertTrue(externalRead["asset"]["sha256"].isNull)
        assertEquals("합성 사진가", externalRead["asset"]["attribution"]["photographerName"].asText())
        for (field in listOf("photographerUrl", "providerUrl")) assertEquals(verifiedMetadata[field], externalRead["asset"]["attribution"][field])
        assertEquals(before, readState(externalId, externalPreparation))
        assertTrue(readCalls.isEmpty())
        expect(readPhoto(externalId, "context=profile&contextId=$actor"), 404, "RESOURCE_NOT_FOUND")

        val candidatesBefore = requests.size
        val variants = listOf(
            verifiedMetadata.deepCopy().put("photographerUrl", "http://example.invalid/fixture-private"),
            verifiedMetadata.deepCopy().put("providerUrl", "https://example.invalid/fixture-private"),
            verifiedMetadata.deepCopy().put("photographerName", 17),
            verifiedMetadata.deepCopy().put("providerName", " "),
            verifiedMetadata.deepCopy().put("imageUrl", "https://example.invalid/fixture-private"),
        )
        try {
            for (variant in variants) {
                assertEquals(1, sql.update("UPDATE app.asset SET provider_metadata=?::jsonb WHERE id=?", variant.toString(), externalId))
                val response = readPhoto(externalId, externalQuery, subject)
                expect(response, 500, "INTERNAL_ERROR", "none")
                assertFalse(mapper.readTree(response.body()).has("asset"))
            }
            assertEquals(1, sql.update("UPDATE app.asset SET provider_metadata=?::jsonb WHERE id=?", variants.first().toString(), externalId))
            expect(assetCall(subject, externalPreparation.toString()), 500, "INTERNAL_ERROR", "none")
        } finally {
            sql.update("UPDATE app.asset SET provider_metadata=?::jsonb WHERE id=?", verifiedMetadata.toString(), externalId)
        }
        assertEquals(before, readState(externalId, externalPreparation))
        assertEquals(candidatesBefore, requests.size)
        assertTrue(readCalls.isEmpty())

        val (ready, asset) = readyForRead(subject)
        val query = "context=preparation&contextId=$ready"
        expect(readPhoto(asset, query, subject, port = disabled.webServer.port), 503, "PROVIDER_UNAVAILABLE", "later")
        readReply.set {
            it.responseHeaders.set("Retry-After", "7")
            respond(it, 429, "fixture-private")
        }
        expect(readPhoto(asset, query, subject), 503, "PROVIDER_UNAVAILABLE", "later", "7")
        readReply.set { respond(it, 503, "fixture-private") }
        expect(readPhoto(asset, query, subject), 503, "PROVIDER_UNAVAILABLE", "later")
        for (variant in listOf<(HttpExchange) -> String>(
            { "{}" }, { "{" }, { readSignature(it, prefix = "https://example.invalid") },
            { readSignature(it, path = "/object/sign/private-final/other") }, { readSignature(it, querySuffix = "&download=evil") },
            { readSignature(it, lifetime = 61) }, { readSignature(it, lifetime = 0) },
            { readSignature(it, scope = "upload") }, { readSignature(it, claimObject = "private-final/other") },
            { readSignature(it, emptyHeader = true) },
        )) {
            readReply.set { respond(it, 200, variant(it)) }
            val failure = readPhoto(asset, query, subject)
            expect(failure, 503, "PROVIDER_UNAVAILABLE", "later")
            assertFalse(failure.body().contains("private-final"))
        }
    }

    /** 외부 발급 중 거래가 닫혀 있고 삭제된 사진 참조의 늦은 응답을 버리는지 확인한다. */
    @Test
    fun discardsLateProfileSignatureAfterRevocation() {
        val (subject, actor) = member()
        val (_, asset) = readyForRead(subject, "profile")
        saveReadProfile(subject, 1, asset)
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        val workers = Executors.newSingleThreadExecutor()
        val query = "context=profile&contextId=$actor"
        readReply.set { exchange ->
            entered.countDown()
            check(release.await(8, TimeUnit.SECONDS))
            respond(exchange, 200, readSignature(exchange))
        }
        try {
            val future = workers.submit<HttpResponse<String>> { readPhoto(asset, query) }
            assertTrue(entered.await(5, TimeUnit.SECONDS))
            assertFalse(future.isDone)
            assertEquals(0, sql.queryForObject("SELECT count(*) FROM pg_stat_activity WHERE datname=current_database() AND usename=current_user AND pid<>pg_backend_pid() AND xact_start IS NOT NULL", Int::class.java))
            saveReadProfile(subject, 2, null)
            assertEquals(0, sql.queryForObject("SELECT count(*) FROM app.profile WHERE user_id=? AND photo_asset_id IS NOT NULL", Int::class.java, actor))
            assertFalse(future.isDone)
            release.countDown()
            expect(future.get(8, TimeUnit.SECONDS), 404, "RESOURCE_NOT_FOUND")
            expect(readPhoto(asset, query), 404, "RESOURCE_NOT_FOUND")
            assertEquals(1, readCalls.size)
        } finally {
            release.countDown()
            workers.shutdownNow()
            assertTrue(workers.awaitTermination(10, TimeUnit.SECONDS))
        }
    }

    /** 요청에서 버전을 생략해도 서명 중 자산 버전이 바뀌면 새 스냅샷을 요구한다. */
    @Test
    fun discardsLateSignatureAfterAssetVersionChange() {
        val (subject, _) = member()
        val (preparation, asset) = readyForRead(subject)
        val query = "context=preparation&contextId=$preparation"
        val oldVersion = sql.queryForObject("SELECT version FROM app.asset WHERE id=?", Long::class.java, asset)!!
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        val worker = Executors.newSingleThreadExecutor()
        readReply.set { exchange ->
            entered.countDown()
            check(release.await(8, TimeUnit.SECONDS))
            respond(exchange, 200, readSignature(exchange))
        }
        try {
            val pending = worker.submit<HttpResponse<String>> { readPhoto(asset, query, subject) }
            assertTrue(entered.await(5, TimeUnit.SECONDS))
            assertEquals(1, sql.update("UPDATE app.asset SET version=version+1 WHERE id=? AND version=?", asset, oldVersion))
            val afterChange = readState(asset, preparation)
            assertFalse(pending.isDone)
            release.countDown()
            expect(pending.get(8, TimeUnit.SECONDS), 409, "ASSET_VERSION_CHANGED", "reload")
            expect(readPhoto(asset, "$query&expectedAssetVersion=$oldVersion", subject), 409, "ASSET_VERSION_CHANGED", "reload")
            assertEquals(1, readCalls.size)
            assertEquals(oldVersion + 1, signedRead(readPhoto(asset, query, subject))["asset"]["version"].asLong())
            assertEquals(2, readCalls.size)
            assertEquals(afterChange, readState(asset, preparation))
        } finally {
            release.countDown()
            worker.shutdownNow()
            assertTrue(worker.awaitTermination(10, TimeUnit.SECONDS))
        }
    }

    /** 발급 응답이 오지 않을 때 제품 전체 호출 예산 뒤 안전한 일시 오류를 반환한다. */
    @Test
    fun timesOutStorageReadSigningWithoutIssuingAnAccessResponse() {
        val (subject, _) = member()
        val (preparation, asset) = readyForRead(subject)
        val before = readState(asset, preparation)
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        val stopped = CountDownLatch(1)
        val workers = Executors.newSingleThreadExecutor()
        readReply.set {
            entered.countDown()
            try {
                check(release.await(14, TimeUnit.SECONDS))
            } finally {
                stopped.countDown()
            }
        }
        try {
            val future = workers.submit<HttpResponse<String>> { readPhoto(asset, "context=preparation&contextId=$preparation", subject) }
            assertTrue(entered.await(5, TimeUnit.SECONDS))
            expect(future.get(13, TimeUnit.SECONDS), 503, "PROVIDER_UNAVAILABLE", "later")
            assertEquals(before, readState(asset, preparation))
            assertEquals(1, readCalls.size)
        } finally {
            release.countDown()
            assertTrue(stopped.await(5, TimeUnit.SECONDS))
            workers.shutdownNow()
            assertTrue(workers.awaitTermination(10, TimeUnit.SECONDS))
        }
    }

    /** 대표 합성 자료에서 자산 읽기가 본문이나 항목별 쿼리 없이 정해진 키를 타는지 확인한다. */
    @Test
    fun measuresAssetAccessStatementsAndPlans() {
        val (subject, actor) = member()
        val (preparation, asset) = readyForRead(subject)
        val draft = UUID.randomUUID()
        val saved = readDraftCommand(asset, 0)
        success(readApp("/v1/me/drafts/$draft", subject, "PUT", saved.toString()), 200)
        val command = saved.deepCopy().put("operationId", UUID.randomUUID().toString()).put("expectedStoredVersion", 1)
        val statements = linkedMapOf<String, String>()
        val observations = mutableMapOf<String, Any>()
        val observed = ConcurrentLinkedQueue<String>()
        check(ReadingJdbcObservation.afterSuccessfulQuery.compareAndSet(null) { query, _ -> observed.add(query) })
        try {
            observations["preparation"] = measureRead("preparation", preparation, asset, subject, observed, statements)
            observations["draft"] = measureRead("draft", draft, asset, subject, observed, statements)
            val published = success(readApp("/v1/me/drafts/$draft/publications", subject, "POST", command.toString()), 201)
            val revision = UUID.fromString(published["revisionId"].asText())
            val story = UUID.fromString(published["storyId"].asText())
            observations["storyGuest"] = measureRead("story", story, asset, null, observed, statements, "&contentVersion=cv1:$revision:body")
            observations["storyMember"] = measureRead("story", story, asset, subject, observed, statements, "&contentVersion=cv1:$revision:body")
            val (_, profileAsset) = readyForRead(subject, "profile")
            saveReadProfile(subject, 1, profileAsset)
            observations["profile"] = measureRead("profile", actor, profileAsset, null, observed, statements)
            val editable = UUID.randomUUID()
            val newDraft = readDraftCommand(asset, 0)
            success(readApp("/v1/me/drafts/$editable", subject, "PUT", newDraft.toString()), 200)
            observations["plans"] = assetReadPlans(statements, actor, preparation, editable, story, revision, asset, newDraft["document"])
        } finally {
            ReadingJdbcObservation.afterSuccessfulQuery.set(null)
        }
        val report = Path.of(System.getProperty("project.root"), "build/reports/asset-access-stage7/query-plans.json")
        Files.createDirectories(report.parent)
        Files.writeString(report, mapper.writerWithDefaultPrettyPrinter().writeValueAsString(observations))
    }

    /** 한 실제 요청의 성공 JDBC 조회와 외부 호출 및 HTTP 크기를 측정한다. */
    private fun measureRead(context: String, parent: UUID, asset: UUID, subject: UUID?, observed: ConcurrentLinkedQueue<String>, statements: MutableMap<String, String>, suffix: String = ""): Map<String, Int> {
        observed.clear()
        val attempts = ReadingJdbcObservation.queries.get()
        val writes = ReadingJdbcObservation.updates.get()
        val calls = readCalls.size
        val response = readPhoto(asset, "context=$context&contextId=$parent$suffix", subject)
        signedRead(response)
        val successful = observed.toList()
        successful.distinct().forEach { query ->
            when {
                query.startsWith("SELECT state,version AS asset_version") -> statements["asset"] = query
                query.contains("app.asset_preparation WHERE id=") -> statements["preparation"] = query
                query.contains("app.draft d JOIN app.document_reference") -> statements["draft"] = query
                query.contains("app.document_reference WHERE revision_id=") -> statements["revision"] = query
                query.startsWith("SELECT user_id,name,bio,photo_asset_id") -> statements["profile"] = query
                query.startsWith("SELECT s.id,s.author_id,s.publication_id,s.current_revision_id") -> statements["story"] = query
            }
        }
        assertEquals(successful.size, ReadingJdbcObservation.queries.get() - attempts)
        assertEquals(0, ReadingJdbcObservation.updates.get() - writes)
        assertEquals(1, readCalls.size - calls)
        val expected = when (context) {
            "profile" -> 4
            "story" -> if (subject == null) 6 else 10
            else -> 6
        }
        assertEquals(expected, successful.size, "$context 조회 실행 횟수")
        assertTrue(successful.none { "FROM app.follow " in it || "FROM app.mute " in it })
        return mapOf("jdbcAttempts" to successful.size, "jdbcSuccesses" to successful.size, "storageCalls" to 1, "bodyBytes" to response.body().toByteArray().size)
    }

    /** 실행한 제품 SQL 그대로 대표 자료의 버퍼와 조회 경로를 확인한다. */
    private fun assetReadPlans(statements: Map<String, String>, actor: UUID, preparation: UUID, draft: UUID, story: UUID, revision: UUID, asset: UUID, document: JsonNode): Map<String, JsonNode> {
        sql.update(
            """
            WITH assets AS (
                INSERT INTO app.asset(id,uploader_id,purpose,origin)
                SELECT gen_random_uuid(),?,'editor','library' FROM generate_series(1,1600) RETURNING id,uploader_id
            )
            INSERT INTO app.asset_preparation(id,actor_id,asset_id,operation_id,request_fingerprint,purpose,state,staging_bucket,staging_key,
              declared_mime,declared_size,declared_width,declared_height,transform_version,deadline_at,protection_expires_at)
            SELECT gen_random_uuid(),uploader_id,id,gen_random_uuid(),decode(repeat('ab',32),'hex'),'editor','awaiting_upload','private-staging','fixture/'||id,
              'image/png',1234,2,1,1,CURRENT_TIMESTAMP+interval '24 hours',CURRENT_TIMESTAMP+interval '24 hours' FROM assets
            """.trimIndent(),
            actor,
        )
        sql.update("""INSERT INTO app.draft(id,author_id,document,document_version) SELECT gen_random_uuid(),?,?::jsonb,1 FROM generate_series(1,1600)""", actor, document.toString())
        sql.update("""INSERT INTO app.document_reference(id,draft_id,kind,occurrence_key,start_offset,asset_id) SELECT gen_random_uuid(),id,'image','fixture',3,? FROM app.draft WHERE author_id=? AND state='editable' AND id<>?""", asset, actor, draft)
        admin("ANALYZE app.asset; ANALYZE app.asset_preparation; ANALYZE app.draft; ANALYZE app.document_reference; ANALYZE app.profile")
        val arguments = mapOf(
            "asset" to arrayOf(asset),
            "preparation" to arrayOf(preparation, actor, asset),
            "draft" to arrayOf(draft, actor, asset),
            "revision" to arrayOf(revision, asset),
            "profile" to arrayOf("{$actor}"),
            "story" to arrayOf("{$story}"),
        )
        return arguments.mapValues { (name, parameters) ->
            val plan = sql.queryForList("EXPLAIN (ANALYZE, BUFFERS, FORMAT JSON) " + statements.getValue(name), *parameters).first().values.first().toString()
            assertTrue(plan.contains("Shared Hit Blocks") && plan.contains("Actual Rows"))
            mapper.readTree(plan)
        }
    }

    /** 새 명령만 집합과 기한을 변경하며 재전송은 현재 집합을 반환한다. */
    @Test
    fun holdPutCreatesRenewsAndReplaysCurrentSet() {
        val (subject, actor) = member()
        val (firstPreparation, first) = readyForRead(subject)
        val (secondPreparation, second) = readyForRead(subject)
        val sorted = listOf(first, second).sortedBy(UUID::toString)
        val prepVersions = listOf(firstPreparation, secondPreparation).map { preparationVersion(it) }
        val external = holdExternalCounts()
        val id = UUID.randomUUID()
        val session = UUID.randomUUID()
        val input = holdBody(session, 0, sorted.reversed())
        val created = success(holdCall(subject, id, "PUT", input.toString()), 200)
        assertEquals(1L, created["appliedVersion"].asLong())
        assertFalse(created["replayed"].asBoolean())
        assertEquals(sorted.map(UUID::toString), created["current"]["assetIds"].map { it.asText() })
        assertEquals("active", created["current"]["state"].asText())
        assertEquals(2, holdItems(id))
        assertEquals(prepVersions.map { it + 1 }, listOf(firstPreparation, secondPreparation).map { preparationVersion(it) })
        assertEquals(listOf("transferred", "transferred"), sql.queryForList("SELECT protection_state FROM app.asset_preparation WHERE asset_id IN (?,?)", String::class.java, first, second))

        val reordered = input.deepCopy()
        reordered.putArray("assetIds").also { array -> sorted.forEach { array.add(it.toString()) } }
        val replay = success(holdCall(subject, id, "PUT", reordered.toString()), 200)
        assertTrue(replay["replayed"].asBoolean())
        assertEquals(created["current"], replay["current"])
        assertEquals(1, holdReceipts(actor, id))
        expect(holdCall(subject, id, "PUT", input.deepCopy().put("expectedVersion", 1).toString()), 409, "OPERATION_CONFLICT", "none")
        expect(holdCall(subject, id, "PUT", holdBody(session, 0, sorted).toString()), 409, "VERSION_CONFLICT", "reload")

        val renewed = success(holdCall(subject, id, "PUT", holdBody(session, 1, sorted).toString()), 200)
        assertEquals(2, renewed["current"]["version"].asInt())
        val empty = success(holdCall(subject, id, "PUT", holdBody(session, 2).toString()), 200)
        assertEquals(3, empty["current"]["version"].asInt())
        assertEquals(0, holdItems(id))
        val old = success(holdCall(subject, id, "PUT", input.toString()), 200)
        assertEquals(1, old["appliedVersion"].asInt())
        assertTrue(old["replayed"].asBoolean())
        assertEquals(empty["current"], old["current"])
        assertEquals(3, holdReceipts(actor, id))
        assertEquals(prepVersions.map { it + 1 }, listOf(firstPreparation, secondPreparation).map { preparationVersion(it) })
        assertEquals(external, holdExternalCounts())
    }

    /** 명령 입력과 자산 소유 범위를 확인하며 기존 보유에는 실패 효과가 남지 않는다. */
    @Test
    fun holdPutRejectsWrongOwnersScopeAndInputs() {
        val (subject, actor) = member()
        val (other, otherActor) = member()
        val (preparation, asset) = readyForRead(subject)
        val (_, profileAsset) = readyForRead(subject, "profile")
        val foreign = insertVerifiedPhoto(otherActor, "ready")
        val pending = UUID.randomUUID()
        sql.update("INSERT INTO app.asset(id,uploader_id,purpose,origin) VALUES (?,?,'editor','library')", pending, actor)
        val unavailable = insertVerifiedPhoto(actor, "deleted")
        val deleting = insertVerifiedPhoto(actor, "ready")
        sql.update("UPDATE app.asset SET state='deleting',delete_token=?,delete_lease_until=clock_timestamp()+interval '30 seconds' WHERE id=?", UUID.randomUUID(), deleting)
        val hold = UUID.randomUUID()
        val session = UUID.randomUUID()
        val input = holdBody(session, 0, listOf(asset))
        val external = holdExternalCounts()
        expect(holdCall(null, hold, "PUT", input.toString()), 401, "AUTH_REQUIRED")
        expect(holdCall(subject, hold, "PUT", input.toString(), bearer = "invalid"), 401, "AUTH_INVALID")
        expect(holdCall(UUID.randomUUID(), hold, "PUT", input.toString()), 409, "ACCOUNT_NOT_INITIALIZED")
        expect(holdCall(subject, "bad", "PUT", input.toString()), 400, "VALIDATION_FAILED")
        expect(holdCall(subject, hold, "PUT", input.toString(), suffix = "?state=active"), 400, "VALIDATION_FAILED")
        expect(holdCall(subject, hold, "PUT", input.toString(), media = "text/plain"), 415, "UNSUPPORTED_MEDIA_TYPE")
        expect(holdCall(subject, hold, "PUT", " ".repeat(65537)), 413, "PAYLOAD_TOO_LARGE")
        val badBodies = listOf(
            input.deepCopy().also { it.remove("expectedVersion") }, input.deepCopy().putNull("expectedVersion"), input.deepCopy().put("expectedVersion", 9007199254740992L),
            input.deepCopy().put("expectedVersion", "0"), input.deepCopy().put("expectedVersion", -1), input.deepCopy().put("ownerId", actor.toString()),
            input.deepCopy().put("purpose", "story"), input.deepCopy().putNull("assetIds"), input.deepCopy().also { it.putArray("assetIds").addNull() },
            holdBody(session, 0, listOf(asset, asset)), holdBody(session, 0, List(1001) { UUID.randomUUID() }),
        )
        for (body in badBodies) expect(holdCall(subject, hold, "PUT", body.toString()), 400, "VALIDATION_FAILED")
        expect(holdCall(subject, hold, "PUT", input.toString().dropLast(1) + ",\"purpose\":\"editor\"}"), 400, "VALIDATION_FAILED")
        assertEquals(0, holdReceipts(actor, hold))
        val initial = success(holdCall(subject, hold, "PUT", input.toString()), 200)["current"]
        val before = readState(asset, preparation)
        expect(holdCall(other, hold, "PUT", holdBody(session, 1).toString()), 404, "RESOURCE_NOT_FOUND")
        expect(holdCall(subject, hold, "PUT", holdBody(UUID.randomUUID(), 1).toString()), 400, "VALIDATION_FAILED")
        expect(holdCall(subject, hold, "PUT", holdBody(session, 1, purpose = "profile").toString()), 400, "VALIDATION_FAILED")
        for (bad in listOf(foreign, profileAsset, pending, deleting, unavailable, UUID.randomUUID())) {
            expect(holdCall(subject, hold, "PUT", holdBody(session, 1, listOf(asset, bad)).toString()), 409, "ASSET_NOT_ATTACHABLE", "reload")
        }
        assertEquals(initial, success(holdCall(subject, hold, "PUT", input.toString()), 200)["current"])
        assertEquals(1, holdReceipts(actor, hold))
        assertEquals(1, holdItems(hold))
        assertEquals(before, readState(asset, preparation))
        assertEquals(external, holdExternalCounts())
    }

    /** 해제 중에도 다른 보유와 초안·발행·프로필의 확정 참조를 보존한다. */
    @Test
    fun holdReleasePreservesTerminalHistoryAndCommittedReferences() {
        val (subject, actor) = member()
        val (other, _) = member()
        val (_, asset) = readyForRead(subject)
        val (_, avatar) = readyForRead(subject, "profile")
        val external = holdExternalCounts()
        val (id, second, profile, draft) = List(4) { UUID.randomUUID() }
        val session = UUID.randomUUID()
        val put = holdBody(session, 0, listOf(asset))
        val initial = success(holdCall(subject, id, "PUT", put.toString()), 200)["current"]
        success(holdCall(subject, second, "PUT", holdBody(UUID.randomUUID(), 0, listOf(asset)).toString()), 200)
        success(holdCall(subject, profile, "PUT", holdBody(session, 0, listOf(avatar), "profile").toString()), 200)
        val draftSave = readDraftCommand(asset, 0)
        success(readApp("/v1/me/drafts/$draft", subject, "PUT", draftSave.toString()), 200)
        saveReadProfile(subject, 1, avatar)

        val operation = UUID.randomUUID()
        val headers = releaseHeaders(operation, 1)
        for (invalid in listOf(
            emptyList(),
            headers.take(1),
            headers.drop(1),
            headers + headers.first(),
            headers + headers.last(),
            listOf(headers.last(), "Idempotency-Key" to "invalid"),
        ) + listOf("1", "*", "W/\"1\"", "\"0\"", "\"01\"", "\"9007199254740992\"", "\"1\", \"2\"").map { listOf(headers.first(), "If-Match" to it) }) {
            expect(holdCall(subject, id, "DELETE", headers = invalid), 400, "VALIDATION_FAILED")
        }
        expect(holdCall(subject, id, "DELETE", "{}", headers), 400, "VALIDATION_FAILED")
        expect(holdCall(subject, id, "DELETE", headers = headers, suffix = "?assetId=$asset"), 400, "VALIDATION_FAILED")
        expect(holdDelete(other, id, 1), 404, "RESOURCE_NOT_FOUND")
        expect(holdDelete(subject, UUID.randomUUID(), 1), 404, "RESOURCE_NOT_FOUND")
        expect(holdDelete(subject, id, 2), 409, "VERSION_CONFLICT", "reload")
        assertEquals(1, holdReceipts(actor, id))
        val release = success(holdDelete(subject, id, 1, operation), 200)
        val terminal = release["current"]
        assertEquals("released", terminal["state"].asText())
        assertEquals(2, release["appliedVersion"].asInt())
        assertEquals(initial["expiresAt"], terminal["expiresAt"])
        assertEquals(0, holdItems(id))
        assertEquals(1, holdItems(second))
        assertEquals(1, sql.queryForObject("SELECT count(*) FROM app.document_reference WHERE draft_id=? AND asset_id=?", Int::class.java, draft, asset))
        assertEquals(terminal, success(holdDelete(subject, id, 1, operation), 200).also { assertTrue(it["replayed"].asBoolean()) }["current"])
        expect(holdDelete(subject, UUID.randomUUID(), 1, operation), 404, "RESOURCE_NOT_FOUND")
        expect(holdDelete(subject, second, 1, operation), 409, "OPERATION_CONFLICT", "none")
        expect(holdDelete(subject, id, 2, operation), 409, "OPERATION_CONFLICT", "none")
        assertEquals(terminal, success(holdDelete(subject, id, 2), 200).also { assertFalse(it["replayed"].asBoolean()) }["current"])
        assertEquals(terminal, success(holdCall(subject, id, "PUT", put.toString()), 200)["current"])
        expect(holdCall(subject, id, "PUT", holdBody(session, 2).toString()), 409, "HOLD_RELEASED", "none")
        assertEquals(1, holdItems(second))

        val publish = draftSave.deepCopy().put("operationId", UUID.randomUUID().toString()).put("expectedStoredVersion", 1)
        val result = success(readApp("/v1/me/drafts/$draft/publications", subject, "POST", publish.toString()), 201)
        val revision = UUID.fromString(result["revisionId"].asText())
        success(holdDelete(subject, second, 1), 200)
        success(holdDelete(subject, profile, 1), 200)
        assertEquals(1, sql.queryForObject("SELECT count(*) FROM app.document_reference WHERE revision_id=? AND asset_id=?", Int::class.java, revision, asset))
        assertEquals(avatar, sql.queryForObject("SELECT photo_asset_id FROM app.profile WHERE user_id=?", UUID::class.java, actor))
        assertEquals(2, sql.queryForObject("SELECT count(*) FROM app.asset WHERE id IN (?,?) AND state='ready'", Int::class.java, asset, avatar))
        assertEquals(external, holdExternalCounts())
    }

    /** 만료 후의 충돌은 종결을 커밋하며 포화 버전에서는 보호가 남는다. */
    @Test
    fun holdExpiryPersistsEvenWhenTheRequestedCommandConflicts() {
        val (subject, actor) = member()
        val (_, asset) = readyForRead(subject)
        val external = holdExternalCounts()
        val (renew, release, exhausted) = List(3) { UUID.randomUUID() }
        val session = UUID.randomUUID()
        val original = holdBody(session, 0, listOf(asset))
        for (id in listOf(renew, release, exhausted)) {
            success(holdCall(subject, id, "PUT", original.deepCopy().put("operationId", UUID.randomUUID().toString()).toString()), 200)
            moveHoldExpiry(id)
        }
        expect(holdCall(subject, renew, "PUT", holdBody(session, 1, listOf(asset)).toString()), 409, "HOLD_EXPIRED", "reload")
        expect(holdDelete(subject, release, 1), 409, "VERSION_CONFLICT", "reload")
        assertEquals(2, sql.queryForObject("SELECT count(*) FROM app.asset_hold WHERE id IN (?,?) AND state='expired' AND version=2 AND expired_at>=expires_at", Int::class.java, renew, release))
        for (id in listOf(renew, release)) {
            assertEquals(1, holdReceipts(actor, id))
            assertEquals(0, holdItems(id))
        }
        val terminal = success(holdDelete(subject, release, 2), 200)
        assertEquals("expired", terminal["current"]["state"].asText())
        assertEquals(2, terminal["appliedVersion"].asInt())
        val operation = sql.queryForObject("SELECT operation_id FROM app.command_receipt WHERE target_id=? AND command_kind='assets.hold.put'", UUID::class.java, renew)
        val replay = success(holdCall(subject, renew, "PUT", original.deepCopy().put("operationId", operation.toString()).toString()), 200)
        assertTrue(replay["replayed"].asBoolean())
        assertEquals(1, replay["appliedVersion"].asInt())
        assertEquals("expired", replay["current"]["state"].asText())
        assertEquals(2, replay["current"]["version"].asInt())

        val maximum = 9007199254740991L
        sql.update("UPDATE app.asset_hold SET version=? WHERE id=?", maximum, exhausted)
        expect(holdCall(subject, exhausted, "PUT", holdBody(session, maximum, listOf(asset)).toString()), 409, "VERSION_EXHAUSTED", "none")
        expect(holdDelete(subject, exhausted, maximum), 409, "VERSION_EXHAUSTED", "none")
        assertEquals(1, holdItems(exhausted))
        assertEquals(1, holdReceipts(actor, exhausted))
        assertEquals("active", sql.queryForObject("SELECT state FROM app.asset_hold WHERE id=?", String::class.java, exhausted))
        assertEquals(external, holdExternalCounts())
    }

    /** 같은 명령 UUID를 사용해도 계정과 보유 명령의 종류별로 결과가 분리된다. */
    @Test
    fun holdReceiptsAreIsolatedByActorAndCommandKind() {
        val (firstSubject, firstActor) = member()
        val (secondSubject, secondActor) = member()
        val first = UUID.randomUUID()
        val second = UUID.randomUUID()
        val operation = UUID.randomUUID()
        val input = holdBody(UUID.randomUUID(), 0, operation = operation).toString()

        for ((subject, id) in listOf(firstSubject to first, secondSubject to second)) {
            val put = success(holdCall(subject, id, "PUT", input), 200)
            assertFalse(put["replayed"].asBoolean())
            val release = success(holdDelete(subject, id, 1, operation), 200)
            assertFalse(release["replayed"].asBoolean())
            assertEquals(2, release["appliedVersion"].asInt())
            val replay = success(holdCall(subject, id, "PUT", input), 200)
            assertTrue(replay["replayed"].asBoolean())
            assertEquals(1, replay["appliedVersion"].asInt())
            assertEquals(release["current"], replay["current"])
        }
        expect(holdDelete(firstSubject, second, 1, operation), 404, "RESOURCE_NOT_FOUND")
        expect(holdDelete(secondSubject, first, 1, operation), 404, "RESOURCE_NOT_FOUND")
        assertEquals(2, holdReceipts(firstActor, first))
        assertEquals(2, holdReceipts(secondActor, second))
    }

    /** 해제 커밋의 직렬화 오류는 한 번만 재시도하며 한도 소진 시 보유를 유지한다. */
    @Test
    fun holdReleaseRetriesCommitSerializationWithinBudget() {
        val (subject, actor) = member()
        val (_, asset) = readyForRead(subject)
        val id = UUID.randomUUID()
        val operation = UUID.randomUUID()
        val exhausted = UUID.randomUUID()
        val initial = success(holdCall(subject, id, "PUT", holdBody(UUID.randomUUID(), 0, listOf(asset)).toString()), 200)["current"]
        try {
            admin(
                """
                CREATE SEQUENCE foundation_fixture.hold_release_attempt;
                GRANT USAGE, SELECT ON foundation_fixture.hold_release_attempt TO foundation_runtime;
                CREATE FUNCTION foundation_fixture.retry_hold_release() RETURNS trigger LANGUAGE plpgsql AS $$
                DECLARE attempt bigint;
                BEGIN
                    attempt := nextval('foundation_fixture.hold_release_attempt');
                    IF NEW.operation_id='$exhausted' OR attempt=3 THEN
                        RAISE EXCEPTION USING ERRCODE='40001', MESSAGE='synthetic release commit retry';
                    END IF;
                    RETURN NEW;
                END; $$;
                CREATE CONSTRAINT TRIGGER retry_hold_release AFTER INSERT ON app.command_receipt
                DEFERRABLE INITIALLY DEFERRED FOR EACH ROW
                WHEN (NEW.target_id='$id' AND NEW.command_kind='assets.hold.release')
                EXECUTE FUNCTION foundation_fixture.retry_hold_release()
                """.trimIndent(),
            )
            expect(holdDelete(subject, id, 1, exhausted), 503, "WRITE_RETRY_REQUIRED", "sameOperation")
            assertEquals(2L, sql.queryForObject("SELECT last_value FROM foundation_fixture.hold_release_attempt", Long::class.java))
            assertEquals(1, holdItems(id))
            assertEquals(1, holdReceipts(actor, id))
            assertEquals(1, sql.queryForObject("SELECT version FROM app.asset_hold WHERE id=?", Int::class.java, id))
            val released = success(holdDelete(subject, id, 1, operation), 200)
            assertEquals("released", released["current"]["state"].asText())
            assertEquals(initial["expiresAt"], released["current"]["expiresAt"])
            assertEquals(2, released["appliedVersion"].asInt())
            assertTrue(success(holdDelete(subject, id, 1, operation), 200)["replayed"].asBoolean())
            assertEquals(4L, sql.queryForObject("SELECT last_value FROM foundation_fixture.hold_release_attempt", Long::class.java))
            assertEquals(0, holdItems(id))
            assertEquals(2, holdReceipts(actor, id))
        } finally {
            admin("DROP TRIGGER IF EXISTS retry_hold_release ON app.command_receipt; DROP FUNCTION IF EXISTS foundation_fixture.retry_hold_release(); DROP SEQUENCE IF EXISTS foundation_fixture.hold_release_attempt")
        }
    }

    /** 같은 소유자의 최초 요청과 갱신·해제가 실제 DB 대기 후 순서대로 확정된다. */
    @Test
    fun holdConcurrentCommandsResolveCasAndIdempotency() {
        val (subject, actor) = member()
        val (id, other) = List(2) { UUID.randomUUID() }
        val session = UUID.randomUUID()
        val initial = holdBody(session, 0)
        val actorLock = "SELECT pg_backend_pid() FROM app.app_user WHERE id=? FOR NO KEY UPDATE"
        val same = whileHoldRequestWaits(
            actorLock,
            actor,
            listOf(
                { holdCall(subject, id, "PUT", initial.toString()) },
                { holdCall(subject, id, "PUT", initial.toString()) },
            ),
        )
        val successes = same.map { success(it, 200) }
        assertEquals(1, successes.count { it["replayed"].asBoolean() })
        assertEquals(successes[0]["current"], successes[1]["current"])
        val distinct = whileHoldRequestWaits(
            actorLock,
            actor,
            listOf(
                { holdCall(subject, other, "PUT", initial.deepCopy().put("operationId", UUID.randomUUID().toString()).toString()) },
                { holdCall(subject, other, "PUT", holdBody(session, 0).toString()) },
            ),
        )
        success(distinct.single { it.statusCode() == 200 }, 200)
        expect(distinct.single { it.statusCode() == 409 }, 409, "VERSION_CONFLICT", "reload")
        val next = holdBody(session, 1)
        val nextAsset = insertVerifiedPhoto(actor, "ready")
        val changed = next.deepCopy().also { it.putArray("assetIds").add(nextAsset.toString()) }
        val different = whileHoldRequestWaits(
            actorLock,
            actor,
            listOf(
                { holdCall(subject, id, "PUT", next.toString()) },
                { holdCall(subject, id, "PUT", changed.toString()) },
            ),
        )
        success(different.single { it.statusCode() == 200 }, 200)
        expect(different.single { it.statusCode() == 409 }, 409, "OPERATION_CONFLICT", "none")
        val mixed = whileHoldRequestWaits(
            actorLock,
            actor,
            listOf(
                { holdCall(subject, id, "PUT", holdBody(session, 2).toString()) },
                { holdDelete(subject, id, 2) },
            ),
        )
        val current = success(mixed.single { it.statusCode() == 200 }, 200)["current"]
        val rejected = mixed.single { it.statusCode() == 409 }
        val code = if (current["state"].asText() == "released") "HOLD_RELEASED" else "VERSION_CONFLICT"
        expect(rejected, 409, code)
        assertEquals(3, current["version"].asInt())
        assertEquals(3, holdReceipts(actor, id))
        assertEquals(1, holdReceipts(actor, other))
        assertEquals(3, sql.queryForObject("SELECT version FROM app.asset_hold WHERE id=?", Int::class.java, id))
    }

    /** 저장·발행과 보유 명령이 같은 소유자 잠금에서 경합해도 두 종류의 참조를 보존한다. */
    @Test
    fun holdAndParentWritesKeepIndependentProtectionUnderRealWait() {
        val (subject, actor) = member()
        val (preparation, asset) = readyForRead(subject)
        val (profilePreparation, avatar) = readyForRead(subject, "profile")
        val external = holdExternalCounts()
        val previous = preparationVersion(preparation)
        val previousProfile = preparationVersion(profilePreparation)
        val (id, second, profile, draft) = List(4) { UUID.randomUUID() }
        val actorLock = "SELECT pg_backend_pid() FROM app.app_user WHERE id=? FOR NO KEY UPDATE"
        val draftSave = readDraftCommand(asset, 0)
        whileHoldRequestWaits(
            actorLock,
            actor,
            listOf(
                { holdCall(subject, id, "PUT", holdBody(UUID.randomUUID(), 0, listOf(asset)).toString()) },
                { readApp("/v1/me/drafts/$draft", subject, "PUT", draftSave.toString()) },
            ),
        ).forEach { success(it, 200) }
        assertEquals(previous + 1, preparationVersion(preparation))
        assertEquals(1, holdItems(id))
        assertEquals(1, sql.queryForObject("SELECT count(*) FROM app.document_reference WHERE draft_id=? AND asset_id=?", Int::class.java, draft, asset))

        val saveProfile = mapper.createObjectNode().put("operationId", UUID.randomUUID().toString()).put("expectedVersion", 1).put("name", "합성 이름").put("bio", "").put("photoAssetId", avatar.toString())
        saveProfile.putArray("pronouns")
        whileHoldRequestWaits(
            actorLock,
            actor,
            listOf(
                { holdCall(subject, profile, "PUT", holdBody(UUID.randomUUID(), 0, listOf(avatar), "profile").toString()) },
                { readApp("/v1/me/profile", subject, "PUT", saveProfile.toString()) },
            ),
        ).forEach { success(it, 200) }
        assertEquals(previousProfile + 1, preparationVersion(profilePreparation))
        assertEquals(1, holdItems(profile))
        assertEquals(avatar, sql.queryForObject("SELECT photo_asset_id FROM app.profile WHERE user_id=?", UUID::class.java, actor))

        success(holdCall(subject, second, "PUT", holdBody(UUID.randomUUID(), 0, listOf(asset)).toString()), 200)
        val publish = draftSave.deepCopy().put("operationId", UUID.randomUUID().toString()).put("expectedStoredVersion", 1)
        val responses = whileHoldRequestWaits(
            actorLock,
            actor,
            listOf(
                { holdDelete(subject, id, 1) },
                { readApp("/v1/me/drafts/$draft/publications", subject, "POST", publish.toString()) },
            ),
        )
        success(responses.first(), 200)
        val revision = UUID.fromString(success(responses.last(), 201)["revisionId"].asText())
        assertEquals(0, holdItems(id))
        assertEquals(1, holdItems(second))
        assertEquals(1, sql.queryForObject("SELECT count(*) FROM app.document_reference WHERE revision_id=? AND asset_id=?", Int::class.java, revision, asset))
        assertEquals(previous + 1, preparationVersion(preparation))
        assertEquals(external, holdExternalCounts())
    }

    /** 다른 거래의 사진 정리 확보와 보유 기한 경과를 실제 행 잠금 뒤 다시 검사한다. */
    @Test
    fun holdWaitsForCurrentAssetAvailabilityAndDeadline() {
        val (subject, actor) = member()
        val (_, asset) = readyForRead(subject)
        val id = UUID.randomUUID()
        val session = UUID.randomUUID()
        val assetLock = "SELECT pg_backend_pid() FROM app.asset WHERE id=? FOR UPDATE"
        success(holdCall(subject, id, "PUT", holdBody(session, 0, listOf(asset)).toString()), 200)
        assertEquals(
            1,
            sql.update(
                """
            WITH timing AS (SELECT date_trunc('milliseconds',clock_timestamp())+interval '900 milliseconds' AS deadline)
            UPDATE app.asset_hold SET expires_at=deadline,created_at=deadline-interval '30 days' FROM timing WHERE id=?
                """.trimIndent(),
                id,
            ),
        )
        val expired = whileHoldRequestWaits(assetLock, asset, listOf({ holdCall(subject, id, "PUT", holdBody(session, 1, listOf(asset)).toString()) })) { connection ->
            val end = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(1400)
            connection.prepareStatement("SELECT clock_timestamp()>=expires_at FROM app.asset_hold WHERE id=?").use { query ->
                query.setObject(1, id)
                var due = query.executeQuery().use { rows ->
                    check(rows.next())
                    rows.getBoolean(1)
                }
                assertFalse(due)
                while (!due && System.nanoTime() < end) {
                    due = query.executeQuery().use { rows ->
                        check(rows.next())
                        rows.getBoolean(1)
                    }
                }
                assertTrue(due)
            }
        }.single()
        expect(expired, 409, "HOLD_EXPIRED", "reload")
        assertEquals(0, holdItems(id))
        assertEquals(1, holdReceipts(actor, id))
        val deleting = insertVerifiedPhoto(actor, "ready")
        val unused = UUID.randomUUID()
        val rejected = whileHoldRequestWaits(assetLock, deleting, listOf({ holdCall(subject, unused, "PUT", holdBody(session, 0, listOf(deleting)).toString()) })) { connection ->
            connection.prepareStatement("UPDATE app.asset SET state='deleting',delete_token=?,delete_lease_until=clock_timestamp()+interval '30 seconds' WHERE id=?").use {
                it.setObject(1, UUID.randomUUID())
                it.setObject(2, deleting)
                assertEquals(1, it.executeUpdate())
            }
        }.single()
        expect(rejected, 409, "ASSET_NOT_ATTACHABLE", "reload")
        assertEquals(0, holdReceipts(actor, unused))
        assertEquals(0, sql.queryForObject("SELECT count(*) FROM app.asset_hold WHERE id=?", Int::class.java, unused))
        assertEquals("deleting", sql.queryForObject("SELECT state FROM app.asset WHERE id=?", String::class.java, deleting))
    }

    /** 준비·항목·커밋 실패에서 이전 결과를 지키고 응답 단절은 같은 명령으로 복구한다. */
    @Test
    fun holdRollsBackEveryWriteAndRecoversAfterSocketDisconnect() {
        val (subject, actor) = member()
        val (_, previous) = readyForRead(subject)
        val (preparation, selected) = readyForRead(subject)
        val external = holdExternalCounts()
        val id = UUID.randomUUID()
        val session = UUID.randomUUID()
        success(holdCall(subject, id, "PUT", holdBody(session, 0, listOf(previous)).toString()), 200)
        val input = holdBody(session, 1, listOf(selected)).toString()
        val oldProtection = preparationVersion(preparation)
        val failures = listOf(
            Triple("asset_hold_item", "BEFORE INSERT", "NEW.hold_id = '$id'::uuid"),
            Triple("asset_preparation", "BEFORE UPDATE", "NEW.id = '$preparation'::uuid AND NEW.protection_state='transferred'"),
            Triple("command_receipt", "AFTER INSERT", "NEW.target_id = '$id'::uuid AND NEW.command_kind='assets.hold.put'"),
        )
        for ((table, timing, predicate) in failures) {
            val trigger = if (table == "command_receipt") "CONSTRAINT TRIGGER" else "TRIGGER"
            val deferred = if (table == "command_receipt") "DEFERRABLE INITIALLY DEFERRED" else ""
            admin(
                """
                CREATE FUNCTION foundation_fixture.reject_hold_change() RETURNS trigger LANGUAGE plpgsql AS $$
                BEGIN
                  IF $predicate THEN RAISE EXCEPTION 'synthetic failure' USING ERRCODE='23514'; END IF;
                  RETURN NEW;
                END $$;
                CREATE $trigger reject_hold_change $timing ON app.$table $deferred FOR EACH ROW
                  EXECUTE FUNCTION foundation_fixture.reject_hold_change();
                """.trimIndent(),
            )
            try {
                val response = holdCall(subject, id, "PUT", input)
                expect(response, 500, "INTERNAL_ERROR", "checkOperation")
                assertFalse(response.body().contains("synthetic failure"))
                assertEquals(1, sql.queryForObject("SELECT version FROM app.asset_hold WHERE id=?", Int::class.java, id))
                assertEquals(listOf(previous), sql.queryForList("SELECT asset_id FROM app.asset_hold_item WHERE hold_id=?", UUID::class.java, id))
                assertEquals("active", sql.queryForObject("SELECT protection_state FROM app.asset_preparation WHERE id=?", String::class.java, preparation))
                assertEquals(oldProtection, preparationVersion(preparation))
                assertEquals(1, holdReceipts(actor, id))
            } finally {
                admin("DROP TRIGGER reject_hold_change ON app.$table; DROP FUNCTION foundation_fixture.reject_hold_change()")
            }
        }
        database.admin().use { connection ->
            connection.autoCommit = false
            try {
                val pid = holdBlocker(connection, "SELECT pg_backend_pid() FROM app.app_user WHERE id=? FOR NO KEY UPDATE", actor)
                Socket().use { socket ->
                    socket.connect(InetSocketAddress("127.0.0.1", app.webServer.port), 3000)
                    socket.setSoLinger(true, 0)
                    val body = input.encodeToByteArray()
                    val head = "PUT /v1/me/asset-holds/$id HTTP/1.1\r\nHost: 127.0.0.1\r\nAuthorization: Bearer ${token(subject)}\r\n" +
                        "Content-Type: application/json\r\nContent-Length: ${body.size}\r\nConnection: close\r\n\r\n"
                    socket.getOutputStream().apply {
                        write(head.toByteArray(Charsets.US_ASCII))
                        write(body)
                        flush()
                    }
                    awaitDatabaseWait(pid, 1)
                }
                connection.commit()
            } finally {
                connection.rollback()
            }
        }
        val until = System.nanoTime() + TimeUnit.SECONDS.toNanos(5)
        while (holdReceipts(actor, id) != 2 && System.nanoTime() < until) Thread.onSpinWait()
        assertEquals(2, holdReceipts(actor, id))
        val recovered = success(holdCall(subject, id, "PUT", input), 200)
        assertTrue(recovered["replayed"].asBoolean())
        assertEquals(2, recovered["appliedVersion"].asInt())
        assertEquals(listOf(selected), sql.queryForList("SELECT asset_id FROM app.asset_hold_item WHERE hold_id=?", UUID::class.java, id))
        assertEquals("transferred", sql.queryForObject("SELECT protection_state FROM app.asset_preparation WHERE id=?", String::class.java, preparation))
        assertEquals(oldProtection + 1, preparationVersion(preparation))
        assertEquals(external, holdExternalCounts())
    }

    /** 소량과 최대 집합의 명령 호출 비용 및 보호 조회 계획을 같은 표본에서 비교한다. */
    @Test
    fun holdMeasuresBoundedJdbcCallsAndRepresentativePlans() {
        val (subject, actor) = member()
        val (smallSubject, smallActor) = member()
        val assets = seedHoldPhotos(actor, 1000)
        val smallAssets = seedHoldPhotos(smallActor, 1)
        seedHoldPhotos(member().second, 2600)
        admin("ANALYZE app.asset; ANALYZE app.asset_preparation; ANALYZE app.asset_hold; ANALYZE app.asset_hold_item; ANALYZE app.command_receipt")
        val external = holdExternalCounts()
        val small = measureHoldWrites(smallSubject, smallAssets)
        val large = measureHoldWrites(subject, assets)
        for ((name, smallRun) in small) {
            val largeRun = large.getValue(name)
            for (key in listOf("jdbcReads", "jdbcReadSuccesses", "jdbcWrites", "jdbcBatches")) assertEquals(smallRun[key], largeRun[key], "$name $key")
        }
        assertEquals(external, holdExternalCounts())
        assertEquals(1000, sql.queryForObject("SELECT count(*) FROM app.asset_preparation WHERE actor_id=? AND protection_state='transferred'", Int::class.java, actor))
        val output = Path.of("build/reports/asset-hold-stage7")
        Files.createDirectories(output)
        Files.writeString(output.resolve("query-plans.json"), mapper.writerWithDefaultPrettyPrinter().writeValueAsString(mapOf("small" to small, "large" to large)))
    }

    /** 사용자별로 합성 검증 자산과 아직 이전되지 않은 보호를 일괄 생성한다. */
    private fun seedHoldPhotos(actor: UUID, count: Int): List<UUID> {
        assertEquals(
            count,
            sql.update(
                """
            WITH photos AS (
                SELECT gen_random_uuid() AS id FROM generate_series(1,?)
            ), assets AS (
                INSERT INTO app.asset(id,uploader_id,purpose,origin,state,storage_bucket,storage_key,mime_type,byte_size,width,height,sha256,ready_at)
                SELECT id,?,'editor','library','ready','private-final','fixture/'||id,'image/png',1234,2,1,decode(repeat('ab',32),'hex'),CURRENT_TIMESTAMP
                FROM photos RETURNING id,uploader_id
            )
            INSERT INTO app.asset_preparation(id,actor_id,asset_id,operation_id,request_fingerprint,purpose,state,staging_bucket,staging_key,
                declared_mime,declared_size,declared_width,declared_height,transform_version,deadline_at,protection_expires_at,completed_at)
            SELECT gen_random_uuid(),uploader_id,id,gen_random_uuid(),decode(repeat('ab',32),'hex'),'editor','ready','private-staging','fixture/'||id,
                'image/png',1234,2,1,1,CURRENT_TIMESTAMP+interval '24 hours',CURRENT_TIMESTAMP+interval '7 days',CURRENT_TIMESTAMP
            FROM assets
                """.trimIndent(),
                count,
                actor,
            ),
        )
        return sql.queryForList("SELECT id FROM app.asset WHERE uploader_id=? ORDER BY id", UUID::class.java, actor)
    }

    /** 실제 JDBC 호출의 SQL과 전달된 인자로 같은 실행 역할에서 계획을 얻는다. */
    private fun measureHoldWrites(subject: UUID, assets: List<UUID>): Map<String, Map<String, Any>> {
        val id = UUID.randomUUID()
        val input = holdBody(UUID.randomUUID(), 0, assets)
        val actions = mapOf<String, () -> HttpResponse<String>>(
            "put" to { holdCall(subject, id, "PUT", input.toString()) },
            "replay" to { holdCall(subject, id, "PUT", input.toString()) },
            "release" to { holdDelete(subject, id, 1) },
        )
        return actions.mapValues { (_, request) ->
            val reads = ReadingJdbcObservation.queries.get()
            val writes = ReadingJdbcObservation.updates.get()
            val batches = ReadingJdbcObservation.batches.get()
            val observed = ConcurrentLinkedQueue<Pair<String, Array<out Any?>>>()
            check(
                ReadingJdbcObservation.afterSuccessfulQuery.compareAndSet(null) { statement, arguments ->
                    val parameters = arguments.lastOrNull() as? Array<*> ?: emptyArray<Any?>()
                    observed.add(statement to parameters)
                },
            )
            val response = try {
                request()
            } finally {
                ReadingJdbcObservation.afterSuccessfulQuery.set(null)
            }
            success(response, 200)
            assertEquals(observed.size, ReadingJdbcObservation.queries.get() - reads)
            val plans = observed.filter { (statement, _) ->
                listOf("FROM app.asset WHERE", "FROM app.asset_preparation", "FROM app.asset_hold WHERE", "FROM app.asset_hold_item").any { it in statement }
            }.distinctBy { it.first }.associate { (statement, parameters) ->
                val plan = sql.queryForList("EXPLAIN (ANALYZE, BUFFERS, FORMAT JSON) $statement", *parameters).single().values.single().toString()
                assertTrue(plan.contains("Shared Hit Blocks") && plan.contains("Actual Rows"))
                statement to mapper.readTree(plan)
            }
            mapOf(
                "jdbcReads" to observed.size,
                "jdbcReadSuccesses" to observed.size,
                "jdbcWrites" to (ReadingJdbcObservation.updates.get() - writes),
                "jdbcBatches" to (ReadingJdbcObservation.batches.get() - batches),
                "responseBytes" to response.body().encodeToByteArray().size,
                "plans" to plans,
            )
        }
    }

    /** 독립 연결에서 실제 대기와 미완료 요청을 확인한 뒤 확정 순서를 연다. */
    private fun whileHoldRequestWaits(
        lock: String,
        id: UUID,
        actions: List<() -> HttpResponse<String>>,
        beforeCommit: (java.sql.Connection) -> Unit = {},
    ): List<HttpResponse<String>> {
        val workers = Executors.newFixedThreadPool(actions.size)
        val ready = CountDownLatch(actions.size)
        try {
            return database.admin().use { connection ->
                connection.autoCommit = false
                try {
                    val pid = holdBlocker(connection, lock, id)
                    val tasks = actions.map { action ->
                        workers.submit<HttpResponse<String>> {
                            ready.countDown()
                            action()
                        }
                    }
                    assertTrue(ready.await(5, TimeUnit.SECONDS))
                    awaitDatabaseWait(pid, actions.size)
                    assertTrue(tasks.none { it.isDone })
                    beforeCommit(connection)
                    connection.commit()
                    tasks.map { it.get(10, TimeUnit.SECONDS) }
                } finally {
                    connection.rollback()
                }
            }
        } finally {
            workers.shutdownNow()
            assertTrue(workers.awaitTermination(5, TimeUnit.SECONDS))
        }
    }

    /** 시험 전용 연결이 잠근 행에서 PostgreSQL 차단 세션 번호를 확인한다. */
    private fun holdBlocker(connection: java.sql.Connection, lock: String, id: UUID): Int = connection.prepareStatement(lock).use { statement ->
        statement.setObject(1, id)
        statement.executeQuery().use { rows ->
            check(rows.next())
            rows.getInt(1)
        }
    }

    /** 전용 자료에서 마지막 승인 시각과 기한을 현재 DB 시각으로 이동한다. */
    private fun moveHoldExpiry(id: UUID) {
        assertEquals(
            1,
            sql.update(
                """
            WITH timing AS (SELECT date_trunc('milliseconds',clock_timestamp()) AS deadline)
            UPDATE app.asset_hold SET expires_at=deadline,created_at=deadline-interval '30 days'
            FROM timing WHERE id=?
                """.trimIndent(),
                id,
            ),
        )
    }

    /** 명시 해제의 키와 강한 버전 헤더를 만든다. */
    private fun releaseHeaders(operation: UUID, version: Long): List<Pair<String, String>> = listOf("Idempotency-Key" to operation.toString(), "If-Match" to "\"$version\"")

    /** 실제 해제 경로로 본인 보유와 버전을 제출한다. */
    private fun holdDelete(subject: UUID, id: UUID, version: Long, operation: UUID = UUID.randomUUID()): HttpResponse<String> = holdCall(subject, id, "DELETE", headers = releaseHeaders(operation, version))

    /** 제품 명령과 안전한 표본 수집을 같은 실제 HTTP 요청으로 처리한다. */
    private fun holdCall(
        subject: UUID?,
        id: Any,
        method: String,
        input: String? = null,
        headers: List<Pair<String, String>> = emptyList(),
        suffix: String = "",
        bearer: String? = subject?.let(::token),
        media: String = "application/json",
    ): HttpResponse<String> {
        val path = "/v1/me/asset-holds/$id"
        val uri = URI("http://127.0.0.1:${app.webServer.port}$path$suffix")
        val request = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(15))
        if (bearer != null) request.header("Authorization", "Bearer $bearer")
        if (input != null) request.header("Content-Type", media)
        headers.forEach { (name, value) -> request.header(name, value) }
        request.method(method, input?.let(HttpRequest.BodyPublishers::ofString) ?: HttpRequest.BodyPublishers.noBody())
        val response = client.send(request.build(), HttpResponse.BodyHandlers.ofString())
        observations.add(
            mapOf(
                "path" to path,
                "method" to method.lowercase(),
                "query" to uri.rawQuery,
                "status" to response.statusCode(),
                "request" to input?.takeIf { response.statusCode() == 200 }?.let(mapper::readTree),
                "headers" to headers.groupBy({ it.first }, { it.second }),
                "response" to mapper.readTree(response.body()),
            ),
        )
        return response
    }

    /** 테스트에서 정상 보유 요청의 필수값과 집합을 구성한다. */
    private fun holdBody(session: UUID, version: Long, assets: List<UUID> = emptyList(), purpose: String = "editor", operation: UUID = UUID.randomUUID()): ObjectNode = mapper.createObjectNode().put("operationId", operation.toString()).put("expectedVersion", version).put("editingSessionId", session.toString()).put("purpose", purpose)
        .also { body -> body.putArray("assetIds").also { array -> assets.forEach { array.add(it.toString()) } } }

    /** 대역에서 본 후보·발급·파일 호출 수를 독립적으로 비교한다. */
    private fun holdExternalCounts(): List<Int> = listOf(requests.size, storageRequests.size, objectCalls.size, readCalls.size)

    /** 준비 보호 버전의 커밋 결과를 앱 transaction 밖에서 확인한다. */
    private fun preparationVersion(id: UUID): Long = sql.queryForObject("SELECT version FROM app.asset_preparation WHERE id=?", Long::class.java, id)!!

    /** 보유 부모와 같은 거래에 성공 표식만 추가됐는지 확인한다. */
    private fun holdReceipts(actor: UUID, id: UUID): Int = sql.queryForObject("SELECT count(*) FROM app.command_receipt WHERE actor_id=? AND target_id=? AND command_kind LIKE 'assets.hold.%'", Int::class.java, actor, id)!!

    /** 보유 항목의 실제 커밋 수를 읽어 다른 세대의 응답과 비교한다. */
    private fun holdItems(id: UUID): Int = sql.queryForObject("SELECT count(*) FROM app.asset_hold_item WHERE hold_id=?", Int::class.java, id)!!

    /** 확인과 제품 worker를 거친 사진만 로컬 권한 발급에 사용한다. */
    private fun readyForRead(subject: UUID, purpose: String = "editor"): Pair<UUID, UUID> {
        val bytes = syntheticPhoto("png")
        val preparation = preparePhoto(subject, bytes, purpose = purpose)
        stage(preparation, bytes)
        success(assetCall(subject, "$preparation/confirmation", confirmation(bytes).toString()), 202)
        assertTrue(worker().runOnce())
        val state = success(assetCall(subject, preparation.toString()), 200)
        assertEquals("ready", state["state"].asText())
        return preparation to UUID.fromString(state["assetId"].asText())
    }

    /** 프로필 변경을 제품 명령으로 실행해 현재 사진 참조를 바꾼다. */
    private fun saveReadProfile(subject: UUID, version: Long, asset: UUID?) {
        val input = mapper.createObjectNode().put("operationId", UUID.randomUUID().toString()).put("expectedVersion", version).put("name", "합성 이름").put("bio", "").put("photoAssetId", asset?.toString())
        input.putArray("pronouns")
        success(readApp("/v1/me/profile", subject, "PUT", input.toString()), 200)
    }

    /** 현재 검증된 치수와 타입을 담은 편집 문서를 생성한다. */
    private fun readDraftCommand(asset: UUID?, stored: Int): ObjectNode {
        val document = mapper.createObjectNode().put("schemaVersion", 3).put("version", stored + 1).put("title", "합성 제목").put("body", if (asset == null) "합성" else "합성\n\uFFFC\n")
        val blocks = document.putArray("blocks").add("paragraph")
        val images = document.putArray("images")
        if (asset != null) {
            blocks.add("paragraph").add("paragraph")
            images.addObject().put("id", "photo").put("assetId", asset.toString()).put("offset", 3).put("source", "library").put("description", "").put("credit", "").put("width", 2).put("height", 1)
        }
        document.putArray("marks")
        document.putArray("mentions")
        val command = mapper.createObjectNode().put("operationId", UUID.randomUUID().toString()).put("expectedStoredVersion", stored)
        command.set<ObjectNode>("document", document)
        command.putObject("publishing").putNull("publicationId").put("unlisted", true).putArray("topicIds")
        return command
    }

    /** 기존 공유 검증기가 읽을 수 있는 본문 전용 합성 grant를 생성한다. */
    private fun readGrant(story: UUID, actor: UUID): Pair<UUID, String> {
        val grant = UUID.randomUUID()
        val mac = Mac.getInstance("HmacSHA256").apply { init(SecretKeySpec(friendKey, "HmacSHA256")) }
        val signature = Base64.getUrlEncoder().withoutPadding().encodeToString(mac.doFinal("friend-link-v1\n$grant\n$story".toByteArray(Charsets.US_ASCII)))
        val token = "fl1.assetfixture.$grant.$signature"
        sql.update(
            "INSERT INTO app.friend_link_grant(id,issuer_id,story_id,operation_id,request_fingerprint,key_id,token_digest,issued_origin,qualification) VALUES(?,?,?,?,decode(repeat('00',32),'hex'),'assetfixture',?,'https://example.invalid','author')",
            grant,
            actor,
            story,
            UUID.randomUUID(),
            MessageDigest.getInstance("SHA-256").digest(token.toByteArray(Charsets.US_ASCII)),
        )
        return grant to token
    }

    /** 합성 Storage가 실제 공급자와 같은 읽기 JWT 형태를 돌려준다. */
    private fun readSignature(exchange: HttpExchange, prefix: String = "", path: String = exchange.requestURI.rawPath.removePrefix("/storage/v1"), querySuffix: String = "", lifetime: Long = 60, scope: String = "download", claimObject: String = exchange.requestURI.rawPath.removePrefix(readPrefix), emptyHeader: Boolean = false): String {
        val current = app.getBean(Clock::class.java).instant()
        val claims = JWTClaimsSet.Builder().issueTime(Date.from(current)).expirationTime(Date.from(current.plusSeconds(lifetime)))
            .claim("url", claimObject).claim("scope", scope).build()
        val signed = SignedJWT(JWSHeader(JWSAlgorithm.HS256), claims).also { it.sign(MACSigner(readStorageKey)) }.serialize()
        val token = if (emptyHeader) signed.replaceBefore('.', "e30") else signed
        return mapper.createObjectNode().put("signedURL", "$prefix$path?token=$token$querySuffix").toString()
    }

    /** 실제 사진 접근 응답을 수집하되 검사기에 서명과 공유 원문을 전달하지 않는다. */
    private fun readPhoto(asset: Any, query: String, subject: UUID? = null, bearer: String? = subject?.let(::token), input: String? = null, port: Int = app.webServer.port): HttpResponse<String> {
        val path = "/v1/assets/$asset/access"
        val response = readApp("$path?$query", subject, input = input, bearer = bearer, port = port)
        val safe = mapper.readTree(response.body())
        val capability = safe.path("access")
        if (capability.path("kind").asText() == "signed") (capability as ObjectNode).put("url", "https://example.invalid/storage/read-capability")
        val safeQuery = query.replace(Regex("friendLinkToken=[^&]+"), "friendLinkToken=fixture")
        observations.add(mapOf("path" to path, "method" to "get", "query" to safeQuery, "status" to response.statusCode(), "response" to safe))
        return response
    }

    /** 사진의 부모 명령과 조회를 같은 실제 Spring 전송 경계에서 실행한다. */
    private fun readApp(path: String, subject: UUID?, method: String = "GET", input: String? = null, bearer: String? = subject?.let(::token), port: Int = app.webServer.port): HttpResponse<String> {
        val request = HttpRequest.newBuilder(URI("http://127.0.0.1:$port$path")).timeout(Duration.ofSeconds(17))
        if (bearer != null) request.header("Authorization", "Bearer $bearer")
        if (input != null) request.header("Content-Type", "application/json")
        request.method(method, input?.let(HttpRequest.BodyPublishers::ofString) ?: HttpRequest.BodyPublishers.noBody())
        return client.send(request.build(), HttpResponse.BodyHandlers.ofString())
    }

    /** 사진 읽기 성공 응답의 주소 원점과 쿼리 범위를 확인한다. */
    private fun signedRead(response: HttpResponse<String>): JsonNode {
        val result = json(response)
        assertEquals("signed", result["access"]["kind"].asText())
        val url = URI(result["access"]["url"].asText())
        assertTrue(url.scheme == "https" && url.host == "127.0.0.1" && url.port == supplier.address.port && url.path.startsWith("${readPrefix}private-final/final/"))
        assertTrue(url.query.startsWith("token=") && '&' !in url.query)
        assertFalse(result["asset"].has("storagePath") || result["asset"].has("storageBucket"))
        return result
    }

    /** 준비 보호와 연결 상태 및 업무 행 수를 독립 연결로 확인한다. */
    private fun readState(asset: UUID, preparation: UUID): List<Any?> = databaseCounts() + listOf(
        sql.queryForObject("SELECT count(*) FROM app.reading_history", Int::class.java),
        sql.queryForMap("SELECT id,state,version,updated_at FROM app.asset WHERE id=?", asset),
        sql.queryForMap("SELECT id,state,version,protection_state,protection_expires_at,updated_at FROM app.asset_preparation WHERE id=?", preparation),
    )

    /** 재시도 도래를 시험 시각으로 조성하여 실제 대기 대신 동일 후보 쿼리를 실행한다. */
    private fun makeDue(id: UUID) {
        assertEquals(1, sql.update("UPDATE app.asset_preparation SET next_attempt_at=clock_timestamp()-interval '1 second' WHERE id=?", id))
    }

    /** 이미 배포된 준비 API로 실물 합성 사진의 선언을 접수한다. */
    private fun preparePhoto(subject: UUID, bytes: ByteArray, mime: String = "image/png", purpose: String = "editor", width: Int = 2, recovery: UUID? = null, declaredSize: Int = bytes.size): UUID {
        val input = localInput(purpose = purpose)
        (input["file"] as ObjectNode).put("mimeType", mime).put("byteSize", declaredSize).put("width", width).put("height", 1)
        if (recovery != null) input.put("recoveryOfAssetId", recovery.toString())
        return UUID.fromString(success(startPreparation(subject, input.toString()), 201)["preparation"]["preparationId"].asText())
    }

    /** 테스트 Storage의 준비 경로에 합성 바이트를 놓는다. */
    private fun stage(id: UUID, bytes: ByteArray) {
        objects["private-staging/staging/$id/source"] = bytes
    }

    /** 테스트에서 합성 바이트로 계산한 선언 해시다. */
    private fun sha256(bytes: ByteArray): String = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes))

    /** 독립적인 확인 명령 식별자와 바이트 해시를 만든다. */
    private fun confirmation(bytes: ByteArray): ObjectNode = mapper.createObjectNode().put("operationId", UUID.randomUUID().toString()).put("sha256", sha256(bytes))

    /** 외부 사진이나 사용자 정보를 사용하지 않고 정적 테스트 픽셀을 인코딩한다. */
    private fun syntheticPhoto(kind: String): ByteArray {
        val image = BufferedImage(2, 1, BufferedImage.TYPE_INT_RGB)
        image.setRGB(0, 0, 0x29ac65)
        image.setRGB(1, 0, 0x725432)
        return ByteArrayOutputStream().use {
            assertTrue(ImageIO.write(image, kind, it))
            it.toByteArray()
        }
    }

    /** 사용자 위치가 아닌 합성 EXIF 표식을 추가해 최종 변환에서 제거되는지 확인한다. */
    private fun jpegWithMetadata(): ByteArray {
        val jpeg = syntheticPhoto("jpeg")
        val metadata = "Exif\u0000\u0000SyntheticLocation".encodeToByteArray()
        return jpeg.copyOfRange(0, 2) + byteArrayOf(0xff.toByte(), 0xe1.toByte(), 0, (metadata.size + 2).toByte()) + metadata + jpeg.copyOfRange(2, jpeg.size)
    }

    /** 토큰과 내부 경로를 저장하지 않고 실제 확인·조회 표본을 수집한다. */
    private fun assetCall(subject: UUID?, suffix: String, input: String? = null, method: String = if (input == null) "GET" else "POST", bearer: String? = subject?.let(::token), media: String = "application/json"): HttpResponse<String> {
        val uri = URI("http://127.0.0.1:${app.webServer.port}$preparationPath/$suffix")
        val request = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(15))
            .method(method, input?.let(HttpRequest.BodyPublishers::ofString) ?: HttpRequest.BodyPublishers.noBody())
        if (bearer != null) request.header("Authorization", "Bearer $bearer")
        if (input != null) request.header("Content-Type", media)
        val response = client.send(request.build(), HttpResponse.BodyHandlers.ofString())
        assertFalse(response.body().contains("private-staging") || response.body().contains("private-final") || response.body().contains(signedToken))
        observations.add(
            mapOf(
                "path" to uri.path,
                "method" to method.lowercase(),
                "query" to uri.rawQuery,
                "status" to response.statusCode(),
                "request" to if (response.statusCode() in setOf(200, 202) && input != null) mapper.readTree(input) else null,
                "response" to mapper.readTree(response.body()),
            ),
        )
        return response
    }

    /** 공급자 REST 대역은 지정 버킷의 읽기와 덮어쓰기 없는 쓰기만 허용한다. */
    private fun serveObject(exchange: HttpExchange) {
        exchange.use {
            val path = exchange.requestURI.rawPath.removePrefix("/storage/v1/object/")
            val method = exchange.requestMethod
            objectCalls.add(method to path)
            if (exchange.requestHeaders.getFirst("apikey") != storageKey || exchange.requestURI.rawQuery != null) {
                respond(exchange, 401, "{}")
                return
            }
            if (onObject.get().invoke(exchange)) return
            if (method == "GET" && path.startsWith("authenticated/private-")) {
                val bytes = objects[path.removePrefix("authenticated/")]
                if (bytes == null) {
                    respond(exchange, 400, """{"statusCode":"404","error":"NotFound"}""")
                } else {
                    exchange.sendResponseHeaders(200, bytes.size.toLong())
                    exchange.responseBody.write(bytes)
                }
            } else if (method == "POST" && path.startsWith("private-final/final/") && exchange.requestHeaders.getFirst("x-upsert") == "false") {
                val bytes = exchange.requestBody.readAllBytes()
                val existing = objects.putIfAbsent(path, bytes)
                respond(exchange, if (existing == null) 200 else 409, "{}")
            } else {
                respond(exchange, 400, "{}")
            }
        }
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
