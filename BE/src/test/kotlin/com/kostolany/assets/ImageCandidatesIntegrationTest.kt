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
            context.environment.propertySources.addFirst(MapPropertySource("asset-fixture-provider", mapOf("app.unsplash.access-key" to key)))
        }).properties(
            mapOf(
                "app.database.url" to db.url, "app.database.username" to db.username, "app.database.password" to db.password,
                "app.auth.issuer" to issuer, "app.auth.jwks" to "$issuer/keys", "app.auth.audience" to "authenticated", "app.auth.algorithms" to "RS256",
                "app.auth-user.publishable-key" to "sb_publishable_synthetic",
                "app.pagination.signing-key" to Base64.getEncoder().encodeToString(SecureRandom().generateSeed(32)),
            ),
        ).run("--server.port=0", "--server.address=127.0.0.1", "--app.unsplash.origin=http://127.0.0.1:${supplier.address.port}", "--app.unsplash.request-timeout-millis=1500") as ServletWebServerApplicationContext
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
        val output = Path.of(System.getProperty("project.root"), "build", "reports", "asset-candidates-stage7", "measurement.json")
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
            .expirationTime(Date.from(assetTime.plusSeconds(180))).claim("session_id", UUID.randomUUID().toString())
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
    fun assetClock(): Clock = Clock.fixed(assetTime, ZoneOffset.UTC)
}

/** 공급자 HTTP-date와 선택 시각을 밀리초 단위까지 비교한다. */
private val assetTime = Instant.parse("2026-12-12T12:00:12.345Z")
