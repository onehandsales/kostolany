package com.kostolany.account

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import com.kostolany.foundation.IsolatedDatabase
import com.nimbusds.jose.JWSAlgorithm
import com.nimbusds.jose.JWSHeader
import com.nimbusds.jose.crypto.RSASSASigner
import com.nimbusds.jose.jwk.JWKSet
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator
import com.nimbusds.jwt.JWTClaimsSet
import com.nimbusds.jwt.SignedJWT
import com.sun.net.httpserver.HttpServer
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.springframework.boot.SpringBootConfiguration
import org.springframework.boot.autoconfigure.EnableAutoConfiguration
import org.springframework.boot.builder.SpringApplicationBuilder
import org.springframework.boot.context.properties.ConfigurationPropertiesScan
import org.springframework.boot.web.servlet.context.ServletWebServerApplicationContext
import org.springframework.context.annotation.ComponentScan
import org.springframework.jdbc.core.JdbcTemplate
import java.net.InetSocketAddress
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Instant
import java.util.Date
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CyclicBarrier
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/** 제품 Controller와 application을 실제 HTTP·서명·전용 PostgreSQL에 연결한다. */
@Tag("integration")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class AccountApiIntegrationTest {
    private val key = RSAKeyGenerator(2048).keyID("account-test").generate()
    private val client = HttpClient.newHttpClient()
    private val mapper = ObjectMapper()
    private val users = ConcurrentHashMap<String, Pair<Int, String>>()
    private val providerContentTypes = ConcurrentHashMap<String, String>()
    private val redirectedRequests = java.util.concurrent.atomic.AtomicInteger()
    private val observations = ConcurrentLinkedQueue<Map<String, Any?>>()
    private val workers = Executors.newCachedThreadPool()
    private val authServer = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    private lateinit var db: IsolatedDatabase
    private lateinit var context: ServletWebServerApplicationContext
    private lateinit var sql: JdbcTemplate
    private var port = 0
    private val issuer = "http://127.0.0.1:${authServer.address.port}/auth/v1"

    /** 기존 migration과 runtime 역할을 사용하고 외부 공급자는 loopback HTTP 대역으로 고정한다. */
    @BeforeAll
    fun start() {
        authServer.executor = workers
        authServer.createContext("/auth/v1/keys") { exchange ->
            val bytes = JWKSet(key.toPublicJWK()).toString().toByteArray()
            exchange.responseHeaders.add("Content-Type", "application/json")
            exchange.sendResponseHeaders(200, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        authServer.createContext("/auth/v1/user") { exchange ->
            if (exchange.requestHeaders.getFirst("apikey") != "sb_publishable_synthetic") {
                exchange.sendResponseHeaders(401, -1)
                exchange.close()
                return@createContext
            }
            val signed = exchange.requestHeaders.getFirst("Authorization").removePrefix("Bearer ")
            val subject = SignedJWT.parse(signed).jwtClaimsSet.subject
            val (status, body) = users[subject] ?: (503 to "{}")
            if (status == 598) Thread.sleep(1600)
            exchange.responseHeaders.add("Content-Type", providerContentTypes[subject] ?: "application/json")
            if (status == 302) exchange.responseHeaders.add("Location", "$issuer/redirect-target")
            val bytes = body.toByteArray()
            exchange.sendResponseHeaders(if (status == 598) 200 else status, bytes.size.toLong())
            runCatching { exchange.responseBody.use { it.write(bytes) } }
        }
        authServer.createContext("/auth/v1/redirect-target") { exchange ->
            redirectedRequests.incrementAndGet()
            exchange.sendResponseHeaders(401, -1)
            exchange.close()
        }
        authServer.start()
        try {
            db = IsolatedDatabase()
            db.install()
            sql = JdbcTemplate(db.runtime)
            val properties = db.runtimeProperties()
            context = SpringApplicationBuilder(AccountTestApplication::class.java).profiles("test").properties(
                mapOf(
                    "server.port" to "0", "server.address" to "127.0.0.1", "spring.main.banner-mode" to "off",
                    "app.database.url" to properties.url, "app.database.username" to properties.username, "app.database.password" to properties.password,
                    "app.auth.issuer" to issuer, "app.auth.jwks" to "$issuer/keys", "app.auth.audience" to "authenticated", "app.auth.algorithms" to "RS256",
                    "app.pagination.signing-key" to java.util.Base64.getEncoder().encodeToString(java.security.SecureRandom().generateSeed(32)),
                    "app.auth.read-timeout-millis" to "1000", "app.auth-user.publishable-key" to "sb_publishable_synthetic",
                ),
            ).run("--server.port=0", "--server.address=127.0.0.1") as ServletWebServerApplicationContext
            port = context.webServer.port
            assertEquals("0", context.environment.getProperty("server.port"))
            assertEquals("127.0.0.1", context.environment.getProperty("server.address"))
            println("Account fixture endpoints: Spring=127.0.0.1:$port Auth/JWKS=127.0.0.1:${authServer.address.port}")
        } catch (failure: Throwable) {
            close()
            throw failure
        }
    }

    /** 이 시험의 앱·HTTP 대역·컨테이너만 종료하고 보존된 Supabase에는 접근하지 않는다. */
    @AfterAll
    fun close() {
        try {
            if (::context.isInitialized && observations.isNotEmpty()) verifyOpenApi()
        } finally {
            if (::context.isInitialized) context.close()
            authServer.stop(0)
            workers.shutdownNow()
            workers.awaitTermination(5, TimeUnit.SECONDS)
            if (::db.isInitialized) db.close()
        }
    }

    /** 무행 GET은 사용자·설정을 만들지 않고 현재 이메일만 공급자에서 읽는다. */
    @Test
    fun aReadAndBootstrapKeepIdentityAndDefaultsSeparate() {
        val subject = authUser()
        val before = body(call(subject, "/v1/me"))
        assertEquals("needsInitialization", before["state"].asText())
        assertTrue(before["profile"].isNull)
        assertEquals("current@example.test", before["email"].asText())
        assertEquals(0, count("app.app_user", "auth_subject", subject))
        val first = bootstrap(subject)
        val user = UUID.fromString(first["userId"].asText())
        assertNotEquals(subject, user)
        assertEquals("new", first["accountKind"].asText())
        assertEquals("초기 이름", first["profile"]["name"].asText())
        assertEquals(1, first["profile"]["version"].asInt())
        for (table in listOf("onboarding_progress", "reading_preference", "display_preference")) assertEquals(0, count("app.$table", "user_id", user))
        users[subject.toString()] = 200 to """{"id":"$subject","email":null,"user_metadata":{}}"""
        val again = body(call(subject, "/v1/me/bootstrap", """{"operationId":"${UUID.randomUUID()}"}"""))
        assertEquals(user.toString(), again["userId"].asText())
        assertEquals(first["profile"], again["profile"])
        assertTrue(again["email"].isNull)
    }

    /** 잘못된 초기 입력과 권한 필드 주입을 저장 전에 거절한다. */
    @Test
    fun aBootstrapInputAndIdentityAreStrict() {
        val subject = authUser()
        fieldError(call(subject, "/v1/me/bootstrap", """{"operationId":"invalid","initialName":"이름"}"""), "/operationId", "INVALID_FORMAT")
        val operation = UUID.randomUUID()
        for (extra in listOf(",\"initialName\":null", ",\"initialName\":\" \"", ",\"initialName\":\"${"😀".repeat(21)}\"", ",\"userId\":\"$subject\"", ",\"role\":\"admin\"", ",\"operationId\":\"$operation\"")) {
            error(call(subject, "/v1/me/bootstrap", """{"operationId":"$operation"$extra}"""), 400, "VALIDATION_FAILED")
        }
        error(call(subject, "/v1/me?userId=$subject"), 400, "VALIDATION_FAILED")
        error(call(subject, "/v1/me", signed = "invalid"), 401, "AUTH_INVALID")
        error(call(subject, "/v1/me", signed = ""), 401, "AUTH_REQUIRED")
        for (kind in listOf("anonymous", "service")) error(call(subject, "/v1/me", signed = token(subject, kind)), 401, "AUTH_INVALID")
        assertEquals(0, count("app.app_user", "auth_subject", subject))
    }

    /** 공급자 이름 부재는 신규 초기화만 막고 이메일 없는 사용자와 장애를 구별한다. */
    @Test
    fun aProviderFailuresNeverBecomeDefaultSuccess() {
        val subject = authUser()
        users[subject.toString()] = 200 to """{"id":"$subject","user_metadata":{}}"""
        error(call(subject, "/v1/me/bootstrap", """{"operationId":"${UUID.randomUUID()}"}"""), 409, "INITIAL_NAME_REQUIRED")
        for ((status, response) in listOf(503 to "{}", 200 to "bad-json", 200 to """{"id":"${UUID.randomUUID()}"}""", 200 to """{"id":"$subject","email":4}""", 302 to "{}", 598 to "{}")) {
            users[subject.toString()] = status to response
            error(call(subject, "/v1/me"), 503, "AUTH_PROVIDER_UNAVAILABLE")
        }
        for (status in listOf(401, 403)) {
            users[subject.toString()] = status to "{}"
            error(call(subject, "/v1/me"), 401, "AUTH_INVALID")
        }
        assertEquals(0, count("app.app_user", "auth_subject", subject))
    }

    /** 독립 HTTP 요청을 겹쳐 초기화해도 하나의 사용자와 프로필만 확정한다. */
    @Test
    fun aConcurrentBootstrapUsesNaturalIdentity() {
        val subject = authUser()
        admin("CREATE FUNCTION app.account_test_gate() RETURNS trigger LANGUAGE plpgsql AS 'BEGIN PERFORM pg_advisory_xact_lock(71234); RETURN NEW; END'; CREATE TRIGGER account_test_gate BEFORE INSERT ON app.app_user FOR EACH ROW EXECUTE FUNCTION app.account_test_gate()")
        val results = try {
            concurrentLocked(null) { bootstrap(subject) }
        } finally {
            admin("DROP TRIGGER account_test_gate ON app.app_user; DROP FUNCTION app.account_test_gate()")
        }
        assertEquals(results[0]["userId"], results[1]["userId"])
        val id = UUID.fromString(results[0]["userId"].asText())
        assertEquals(1, count("app.app_user", "auth_subject", subject))
        assertEquals(1, count("app.profile", "user_id", id))
        assertEquals(1, count("app.story_list", "owner_user_id", id))
        assertEquals(0, count("app.command_receipt", "actor_id", id))
    }

    /** 프로필 쓰기 실패는 앞선 사용자 삽입까지 되돌리고 같은 Auth 신원으로 복구한다. */
    @Test
    fun aBootstrapFailureRollsBackAndRetryKeepsAuth() {
        val subject = authUser()
        admin("CREATE FUNCTION app.account_test_reject() RETURNS trigger LANGUAGE plpgsql AS 'BEGIN RAISE EXCEPTION USING ERRCODE=''23514'', MESSAGE=''synthetic failure''; END'; CREATE TRIGGER account_test_reject BEFORE INSERT ON app.profile FOR EACH ROW EXECUTE FUNCTION app.account_test_reject()")
        try {
            error(call(subject, "/v1/me/bootstrap", """{"operationId":"${UUID.randomUUID()}","initialName":"복구"}"""), 500, "INTERNAL_ERROR")
            assertEquals(0, count("app.app_user", "auth_subject", subject))
        } finally {
            admin("DROP TRIGGER account_test_reject ON app.profile; DROP FUNCTION app.account_test_reject()")
        }
        assertEquals("ready", bootstrap(subject)["state"].asText())
    }

    /** 기본 목록 초기화 실패까지 전체 rollback하고 기존 목록은 재호출로 바꾸지 않는다. */
    @Test
    fun aDefaultReadingListSharesBootstrapCommitAndRollback() {
        val subject = authUser()
        val usersBefore = sql.queryForObject("SELECT count(*) FROM app.app_user", Int::class.java)
        val profilesBefore = sql.queryForObject("SELECT count(*) FROM app.profile", Int::class.java)
        admin("CREATE FUNCTION app.account_test_list_failure() RETURNS trigger LANGUAGE plpgsql AS 'BEGIN RAISE EXCEPTION USING ERRCODE=''23514'', MESSAGE=''synthetic list failure''; END'; CREATE TRIGGER account_test_list_failure BEFORE INSERT ON app.story_list FOR EACH ROW EXECUTE FUNCTION app.account_test_list_failure()")
        try {
            error(call(subject, "/v1/me/bootstrap", """{"operationId":"${UUID.randomUUID()}","initialName":"목록 원자성"}"""), 500, "INTERNAL_ERROR")
            assertEquals(usersBefore, sql.queryForObject("SELECT count(*) FROM app.app_user", Int::class.java))
            assertEquals(profilesBefore, sql.queryForObject("SELECT count(*) FROM app.profile", Int::class.java))
        } finally {
            admin("DROP TRIGGER account_test_list_failure ON app.story_list; DROP FUNCTION app.account_test_list_failure()")
        }
        val current = bootstrap(subject)
        val actor = UUID.fromString(current["userId"].asText())
        val original = sql.queryForMap("SELECT * FROM app.story_list WHERE owner_user_id=?", actor)
        assertEquals("private", original["visibility"])
        assertEquals("읽기 목록", original["name"])
        assertEquals(Instant.parse(current["profile"]["createdAt"].asText()), (original["created_at"] as java.sql.Timestamp).toInstant())
        bootstrap(subject)
        assertEquals(original, sql.queryForMap("SELECT * FROM app.story_list WHERE owner_user_id=?", actor))
        sql.update("DELETE FROM app.story_list WHERE owner_user_id=?", actor)
        body(call(subject, "/v1/me"))
        assertEquals(0, count("app.story_list", "owner_user_id", actor))
        bootstrap(subject)
        assertEquals(1, count("app.story_list", "owner_user_id", actor))
        assertEquals(1, count("app.profile", "user_id", actor))
    }

    /** 프로필은 NFC·코드 포인트·ECMAScript 공백을 맞추고 원문 전문을 영수증에 남기지 않는다. */
    @Test
    fun bProfileNormalizationAndReplayPreserveCurrentSnapshot() {
        val subject = authUser()
        val initial = bootstrap(subject)
        val id = UUID.fromString(initial["userId"].asText())
        users[subject.toString()] = 503 to "{}"
        val operation = UUID.randomUUID()
        val input = profileInput(operation, 1, "\uFEFF가\u00A0  이름\uFEFF", "\r\n소개\r두 줄\r\n", listOf("she", "her"))
        val saved = body(call(subject, "/v1/me/profile", input))
        assertEquals("가 이름", saved["current"]["name"].asText())
        assertEquals("소개\n두 줄", saved["current"]["bio"].asText())
        assertFalse(saved["replayed"].asBoolean())
        assertEquals(2, saved["appliedVersion"].asInt())
        val normalizedReplay = profileInput(operation, 1, "가 이름", "소개\n두 줄", listOf("she", "her"))
        assertTrue(body(call(subject, "/v1/me/profile", normalizedReplay))["replayed"].asBoolean())
        body(call(subject, "/v1/me/profile", profileInput(UUID.randomUUID(), 2, "😀".repeat(50), "😀".repeat(160))))
        val replay = body(call(subject, "/v1/me/profile", input))
        assertEquals(2, replay["appliedVersion"].asInt())
        assertEquals(3, replay["current"]["version"].asInt())
        assertEquals("😀".repeat(50), replay["current"]["name"].asText())
        error(call(subject, "/v1/me/profile", profileInput(operation, 1, "가 이름", "소개\n두 줄", listOf("her", "she"))), 409, "OPERATION_CONFLICT")
        error(call(subject, "/v1/me/profile", profileInput(UUID.randomUUID(), 1)), 409, "VERSION_CONFLICT")
        assertEquals(2, count("app.command_receipt", "actor_id", id))
        assertEquals(32, sql.queryForObject("SELECT octet_length(request_fingerprint) FROM app.command_receipt WHERE actor_id=? LIMIT 1", Int::class.java, id))
        assertTrue(sql.queryForObject("SELECT p.updated_at=r.completed_at FROM app.profile p JOIN app.command_receipt r ON r.actor_id=p.user_id AND r.applied_version=p.version WHERE p.user_id=?", Boolean::class.java, id)!!)
    }

    /** 프로필 필수 필드·null·중복 대명사·잘못된 Unicode와 버전 상한을 거절한다. */
    @Test
    fun bProfileValidationAndInitializationAreDistinct() {
        val subject = authUser()
        error(call(subject, "/v1/me/profile"), 409, "ACCOUNT_NOT_INITIALIZED")
        val id = UUID.fromString(bootstrap(subject)["userId"].asText())
        val valid = profileInput(UUID.randomUUID(), 1)
        val node = mapper.readTree(valid) as com.fasterxml.jackson.databind.node.ObjectNode
        for (field in listOf("name", "bio", "pronouns", "photoAssetId", "operationId", "expectedVersion")) {
            val missing = node.deepCopy().apply { remove(field) }
            error(call(subject, "/v1/me/profile", missing.toString()), 400, "VALIDATION_FAILED")
        }
        for (input in listOf(profileInput(UUID.randomUUID(), 1, "😀".repeat(51)), profileInput(UUID.randomUUID(), 1, "이름", "\u0000"), valid.replace("저장 이름", "\\uD800"), profileInput(UUID.randomUUID(), 1, pronouns = listOf("she", "she")), profileInput(UUID.randomUUID(), 1, pronouns = listOf("unknown")), valid.replace("\"pronouns\":[]", "\"pronouns\":[null]"), valid.replace("\"expectedVersion\":1", "\"expectedVersion\":1.5"))) {
            error(call(subject, "/v1/me/profile", input), 400, "VALIDATION_FAILED")
        }
        sql.update("UPDATE app.profile SET version=9007199254740991 WHERE user_id=?", id)
        error(call(subject, "/v1/me/profile", profileInput(UUID.randomUUID(), 9007199254740991L)), 409, "VERSION_EXHAUSTED")
        assertEquals(0, count("app.command_receipt", "actor_id", id))
    }

    /** 사진 연결과 준비 보호 이전은 함께 확정하고 같은 사진 유지나 제거는 업로드를 실행하지 않는다. */
    @Test
    fun bPhotoProtectionTransfersAtomicallyAndReplayIgnoresLaterState() {
        val subject = authUser()
        val id = UUID.fromString(bootstrap(subject)["userId"].asText())
        val asset = readyAsset(id)
        val operation = UUID.randomUUID()
        val input = profileInput(operation, 1, photo = asset)
        val saved = body(call(subject, "/v1/me/profile", input))
        assertEquals(asset.toString(), saved["current"]["photoAssetId"].asText())
        assertEquals("transferred", sql.queryForObject("SELECT protection_state FROM app.asset_preparation WHERE asset_id=?", String::class.java, asset))
        assertEquals(2L, sql.queryForObject("SELECT version FROM app.asset_preparation WHERE asset_id=?", Long::class.java, asset))
        assertTrue(sql.queryForObject("SELECT a.updated_at=p.updated_at FROM app.asset_preparation a JOIN app.profile p ON p.photo_asset_id=a.asset_id WHERE a.asset_id=?", Boolean::class.java, asset)!!)
        body(call(subject, "/v1/me/profile", profileInput(UUID.randomUUID(), 2, photo = asset)))
        assertEquals(2L, sql.queryForObject("SELECT version FROM app.asset_preparation WHERE asset_id=?", Long::class.java, asset))
        body(call(subject, "/v1/me/profile", profileInput(UUID.randomUUID(), 3)))
        sql.update("UPDATE app.asset SET state='deleting',delete_token=?,delete_lease_until=clock_timestamp()+interval '30 seconds' WHERE id=?", UUID.randomUUID(), asset)
        val replay = body(call(subject, "/v1/me/profile", input))
        assertEquals(2, replay["appliedVersion"].asInt())
        assertEquals(4, replay["current"]["version"].asInt())
        assertTrue(replay["current"]["photoAssetId"].isNull)
        error(call(subject, "/v1/me/profile", profileInput(UUID.randomUUID(), 4, photo = asset)), 409, "ASSET_NOT_ATTACHABLE")
    }

    /** 타인·미준비·용도 오류와 영수증 실패는 기존 프로필과 준비 보호를 함께 보존한다. */
    @Test
    fun bPhotoRejectionAndReceiptFailureRollbackAllChanges() {
        val subject = authUser()
        val id = UUID.fromString(bootstrap(subject)["userId"].asText())
        val other = UUID.fromString(bootstrap(authUser())["userId"].asText())
        val foreign = readyAsset(other)
        val wrongPurpose = readyAsset(id, "editor")
        val unready = readyAsset(id)
        sql.update("UPDATE app.asset SET state='preparing' WHERE id=?", unready)
        for (asset in listOf(foreign, wrongPurpose, unready, UUID.randomUUID())) error(call(subject, "/v1/me/profile", profileInput(UUID.randomUUID(), 1, photo = asset)), 409, "ASSET_NOT_ATTACHABLE")
        val selected = readyAsset(id)
        admin("CREATE FUNCTION app.account_test_reject() RETURNS trigger LANGUAGE plpgsql AS 'BEGIN RAISE EXCEPTION USING ERRCODE=''23514'', MESSAGE=''synthetic failure''; END'; CREATE TRIGGER account_test_reject BEFORE INSERT ON app.command_receipt FOR EACH ROW EXECUTE FUNCTION app.account_test_reject()")
        val operation = UUID.randomUUID()
        val input = profileInput(operation, 1, photo = selected)
        try {
            error(call(subject, "/v1/me/profile", input), 500, "INTERNAL_ERROR")
            val profile = body(call(subject, "/v1/me/profile"))
            assertEquals(1, profile["version"].asInt())
            assertTrue(profile["photoAssetId"].isNull)
            assertEquals("active", sql.queryForObject("SELECT protection_state FROM app.asset_preparation WHERE asset_id=?", String::class.java, selected))
            assertEquals(0, count("app.command_receipt", "actor_id", id))
        } finally {
            admin("DROP TRIGGER account_test_reject ON app.command_receipt; DROP FUNCTION app.account_test_reject()")
        }
        assertEquals(2, body(call(subject, "/v1/me/profile", input))["appliedVersion"].asInt())
    }

    /** 같은 명령의 실제 잠금 경쟁은 한 번만 적용하고 다른 본문에는 충돌을 반환한다. */
    @Test
    fun bConcurrentProfileCommandsWaitAndReplay() {
        val subject = authUser()
        val id = UUID.fromString(bootstrap(subject)["userId"].asText())
        val input = profileInput(UUID.randomUUID(), 1)
        val results = concurrentLocked(id) { body(call(subject, "/v1/me/profile", input)) }
        assertEquals(listOf(false, true), results.map { it["replayed"].asBoolean() }.sorted())
        assertEquals(1, count("app.command_receipt", "actor_id", id))
        assertEquals(2, body(call(subject, "/v1/me/profile"))["version"].asInt())
    }

    /** 기본 읽기 무행·최초 저장·후속 변경과 과거 replay를 본문 임시 선택과 구별한다. */
    @Test
    fun cReadingVirtualDefaultAndReceiptIsolation() {
        val subject = authUser()
        error(call(subject, "/v1/me/preferences/reading"), 409, "ACCOUNT_NOT_INITIALIZED")
        val id = UUID.fromString(bootstrap(subject)["userId"].asText())
        val default = body(call(subject, "/v1/me/preferences/reading"))
        assertEquals("adult", default["defaultLevel"].asText())
        assertEquals(0, default["version"].asInt())
        assertTrue(default["updatedAt"].isNull)
        assertEquals(0, count("app.reading_preference", "user_id", id))
        val operation = UUID.randomUUID()
        val input = readingInput(operation, 0, "elementary")
        assertEquals(1, body(call(subject, "/v1/me/preferences/reading", input))["appliedVersion"].asInt())
        assertEquals(2, body(call(subject, "/v1/me/preferences/reading", readingInput(UUID.randomUUID(), 1, "high")))["appliedVersion"].asInt())
        val replay = body(call(subject, "/v1/me/preferences/reading", input))
        assertTrue(replay["replayed"].asBoolean())
        assertEquals(1, replay["appliedVersion"].asInt())
        assertEquals("high", replay["current"]["defaultLevel"].asText())
        body(call(subject, "/v1/me/profile", profileInput(operation, 1)))
        val second = authUser()
        bootstrap(second)
        assertFalse(body(call(second, "/v1/me/preferences/reading", input))["replayed"].asBoolean())
        error(call(subject, "/v1/me/preferences/reading", readingInput(operation, 0, "adult")), 409, "OPERATION_CONFLICT")
        error(call(subject, "/v1/me/preferences/reading", readingInput(UUID.randomUUID(), 0, "adult")), 409, "VERSION_CONFLICT")
        assertEquals(3, count("app.command_receipt", "actor_id", id))
    }

    /** 읽기 설정의 처음 저장 두 요청은 실제 잠금 대기 뒤 한 번만 확정한다. */
    @Test
    fun cReadingFirstSaveRaceAndInputRejection() {
        val subject = authUser()
        val id = UUID.fromString(bootstrap(subject)["userId"].asText())
        val input = readingInput(UUID.randomUUID(), 0, "middle")
        fieldError(call(subject, "/v1/me/preferences/reading", readingInput(UUID.randomUUID(), 0, "college")), "/defaultLevel", "INVALID_ENUM")
        val results = concurrentLocked(id) { body(call(subject, "/v1/me/preferences/reading", input)) }
        assertEquals(listOf(false, true), results.map { it["replayed"].asBoolean() }.sorted())
        assertEquals(1, count("app.reading_preference", "user_id", id))
        val node = mapper.readTree(input) as com.fasterxml.jackson.databind.node.ObjectNode
        for (field in listOf("operationId", "expectedVersion", "defaultLevel")) {
            error(call(subject, "/v1/me/preferences/reading", node.deepCopy().apply { remove(field) }.toString()), 400, "VALIDATION_FAILED")
            error(call(subject, "/v1/me/preferences/reading", node.deepCopy().apply { putNull(field) }.toString()), 400, "VALIDATION_FAILED")
        }
        error(call(subject, "/v1/me/preferences/reading", readingInput(UUID.randomUUID(), 1, "college")), 400, "VALIDATION_FAILED")
        sql.update("UPDATE app.reading_preference SET version=9007199254740991 WHERE user_id=?", id)
        error(call(subject, "/v1/me/preferences/reading", readingInput(UUID.randomUUID(), 9007199254740991L, "adult")), 409, "VERSION_EXHAUSTED")
    }

    /** 표시 무행 기본값과 다섯 필드 원자 저장을 다른 aggregate 및 사용자와 구별한다. */
    @Test
    fun dDisplayFullSnapshotAndIndependentReceipts() {
        val subject = authUser()
        error(call(subject, "/v1/me/preferences/display"), 409, "ACCOUNT_NOT_INITIALIZED")
        val id = UUID.fromString(bootstrap(subject)["userId"].asText())
        val default = body(call(subject, "/v1/me/preferences/display"))
        assertEquals("system", default["appTheme"].asText())
        assertEquals("system", default["readerTheme"].asText())
        assertEquals(100, default["fontScale"].asInt())
        assertEquals("default", default["fontFamily"].asText())
        assertTrue(default["showHighlights"].asBoolean())
        assertTrue(default["updatedAt"].isNull)
        assertEquals(0, count("app.display_preference", "user_id", id))
        val operation = UUID.randomUUID()
        val input = displayInput(operation, 0)
        val saved = body(call(subject, "/v1/me/preferences/display", input))
        assertEquals(1, saved["appliedVersion"].asInt())
        assertEquals("dark", saved["current"]["appTheme"].asText())
        assertEquals("system", saved["current"]["readerTheme"].asText())
        assertFalse(saved["current"]["showHighlights"].asBoolean())
        body(call(subject, "/v1/me/preferences/reading", readingInput(operation, 0, "middle")))
        body(call(subject, "/v1/me/profile", profileInput(operation, 1)))
        val second = displayInput(UUID.randomUUID(), 1).replace("\"dark\"", "\"light\"")
        body(call(subject, "/v1/me/preferences/display", second))
        val replay = body(call(subject, "/v1/me/preferences/display", input))
        assertEquals(1, replay["appliedVersion"].asInt())
        assertEquals(2, replay["current"]["version"].asInt())
        assertEquals("light", replay["current"]["appTheme"].asText())
        val other = authUser()
        bootstrap(other)
        assertFalse(body(call(other, "/v1/me/preferences/display", input))["replayed"].asBoolean())
        assertEquals(4, count("app.command_receipt", "actor_id", id))
    }

    /** 필수 boolean·숫자 누락과 범위·간격·enum 오류를 저장 전에 거절한다. */
    @Test
    fun dDisplayRejectsIncompleteAndInvalidSnapshots() {
        val subject = authUser()
        val id = UUID.fromString(bootstrap(subject)["userId"].asText())
        val input = displayInput(UUID.randomUUID(), 0)
        fieldError(call(subject, "/v1/me/preferences/display", input.replace("\"fontScale\":120", "\"fontScale\":90")), "/fontScale", "INVALID_STEP")
        fieldError(call(subject, "/v1/me/preferences/display", input.replace("\"showHighlights\":false", "\"showHighlights\":null")), "/showHighlights", "INVALID_TYPE")
        val node = mapper.readTree(input) as com.fasterxml.jackson.databind.node.ObjectNode
        for (field in node.fieldNames().asSequence().toList()) {
            error(call(subject, "/v1/me/preferences/display", node.deepCopy().apply { remove(field) }.toString()), 400, "VALIDATION_FAILED")
            error(call(subject, "/v1/me/preferences/display", node.deepCopy().apply { putNull(field) }.toString()), 400, "VALIDATION_FAILED")
        }
        for (scale in listOf("79", "201", "90", "100.5", "\"100\"")) error(call(subject, "/v1/me/preferences/display", input.replace("\"fontScale\":120", "\"fontScale\":$scale")), 400, "VALIDATION_FAILED")
        for (value in listOf("\"appTheme\":\"unknown\"", "\"readerTheme\":\"unknown\"", "\"fontFamily\":\"unknown\"", "\"showHighlights\":1")) {
            val modified = node.deepCopy()
            val entry = mapper.readTree("{$value}").properties().first()
            modified.set<JsonNode>(entry.key, entry.value)
            error(call(subject, "/v1/me/preferences/display", modified.toString()), 400, "VALIDATION_FAILED")
        }
        assertEquals(0, count("app.display_preference", "user_id", id))
    }

    /** 첫 표시 저장 경쟁과 실패 rollback을 실제 PostgreSQL 연결에서 확인한다. */
    @Test
    fun dDisplayConcurrentFirstSaveAndAtomicFailure() {
        val subject = authUser()
        val id = UUID.fromString(bootstrap(subject)["userId"].asText())
        val input = displayInput(UUID.randomUUID(), 0)
        val results = concurrentLocked(id) { body(call(subject, "/v1/me/preferences/display", input)) }
        assertEquals(listOf(false, true), results.map { it["replayed"].asBoolean() }.sorted())
        error(call(subject, "/v1/me/preferences/display", input.replace("\"dark\"", "\"light\"")), 409, "OPERATION_CONFLICT")
        error(call(subject, "/v1/me/preferences/display", displayInput(UUID.randomUUID(), 0)), 409, "VERSION_CONFLICT")
        admin("CREATE FUNCTION app.account_test_reject() RETURNS trigger LANGUAGE plpgsql AS 'BEGIN RAISE EXCEPTION USING ERRCODE=''23514'', MESSAGE=''synthetic failure''; END'; CREATE TRIGGER account_test_reject BEFORE INSERT ON app.command_receipt FOR EACH ROW EXECUTE FUNCTION app.account_test_reject()")
        val second = displayInput(UUID.randomUUID(), 1).replace("\"dark\"", "\"light\"")
        try {
            error(call(subject, "/v1/me/preferences/display", second), 500, "INTERNAL_ERROR")
            assertEquals("dark", body(call(subject, "/v1/me/preferences/display"))["appTheme"].asText())
            assertEquals(1, count("app.command_receipt", "actor_id", id))
        } finally {
            admin("DROP TRIGGER account_test_reject ON app.command_receipt; DROP FUNCTION app.account_test_reject()")
        }
        body(call(subject, "/v1/me/preferences/display", second))
        sql.update("UPDATE app.display_preference SET version=9007199254740991 WHERE user_id=?", id)
        error(call(subject, "/v1/me/preferences/display", displayInput(UUID.randomUUID(), 9007199254740991L)), 409, "VERSION_EXHAUSTED")
    }

    /** 계정 여덟 경로의 전송 규칙과 함께 로드한 library·assets 매핑을 확인한다. */
    @Test
    fun eAllEightOperationsConsumeRealSecurityAndTransport() {
        val mappings = context.getBean(org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping::class.java).handlerMethods.keys.flatMap { info -> info.patternValues.filter { it.startsWith("/v1/") }.flatMap { path -> info.methodsCondition.methods.map { it.name to path } } }
        val expected = setOf(
            "GET" to "/v1/me", "PUT" to "/v1/me/bootstrap", "GET" to "/v1/me/profile", "PUT" to "/v1/me/profile",
            "GET" to "/v1/me/preferences/reading", "PUT" to "/v1/me/preferences/reading",
            "GET" to "/v1/me/preferences/display", "PUT" to "/v1/me/preferences/display",
            "PUT" to "/v1/me/library-scopes/{scopeId}", "GET" to "/v1/assets/image-candidates",
            "POST" to "/v1/me/asset-preparations", "POST" to "/v1/me/asset-preparations/{preparationId}/confirmation",
            "GET" to "/v1/me/asset-preparations/{preparationId}",
            "PUT" to "/v1/me/asset-holds/{holdId}", "DELETE" to "/v1/me/asset-holds/{holdId}",
        )
        assertEquals(expected, mappings.toSet())
        assertEquals(expected.size, mappings.size)
        val subject = authUser()
        bootstrap(subject)
        val routes = listOf(
            "/v1/me" to null,
            "/v1/me/bootstrap" to """{"operationId":"${UUID.randomUUID()}"}""",
            "/v1/me/profile" to null,
            "/v1/me/profile" to profileInput(UUID.randomUUID(), 1),
            "/v1/me/preferences/reading" to null,
            "/v1/me/preferences/reading" to readingInput(UUID.randomUUID(), 0, "adult"),
            "/v1/me/preferences/display" to null,
            "/v1/me/preferences/display" to displayInput(UUID.randomUUID(), 0),
        )
        for ((path, input) in routes) {
            error(call(subject, path, input, ""), 401, "AUTH_REQUIRED")
            error(call(subject, path, input, "invalid-token"), 401, "AUTH_INVALID")
            for (kind in listOf("service", "anonymous")) error(call(subject, path, input, token(subject, kind)), 401, "AUTH_INVALID")
            error(call(subject, "$path?authSubject=$subject", input), 400, "VALIDATION_FAILED")
            if (input != null) {
                for (field in listOf("userId", "authSubject", "role", "accountKind", "unexpected")) error(call(subject, path, input.dropLast(1) + ",\"$field\":\"injected\"}"), 400, "VALIDATION_FAILED")
                error(call(subject, path, "[1]"), 400, "VALIDATION_FAILED")
                error(call(subject, path, "{} {}"), 400, "VALIDATION_FAILED")
                val request = HttpRequest.newBuilder(URI("http://127.0.0.1:$port$path")).header("Authorization", "Bearer ${token(subject)}").header("Content-Type", "text/plain").PUT(HttpRequest.BodyPublishers.ofString(input)).build()
                error(client.send(request, HttpResponse.BodyHandlers.ofString()), 415, "UNSUPPORTED_MEDIA_TYPE")
                error(call(subject, path, "{\"oversized\":\"${"x".repeat(65536)}\"}"), 413, "PAYLOAD_TOO_LARGE")
            }
        }
    }

    /** 조회 장애와 잠금 timeout은 기본값 성공이나 명령 실패 확정으로 바꾸지 않는다. */
    @Test
    fun eDatabaseFailureAndLockTimeoutPreserveRetryIdentity() {
        val subject = authUser()
        val id = UUID.fromString(bootstrap(subject)["userId"].asText())
        admin("REVOKE SELECT ON app.reading_preference FROM foundation_runtime")
        try {
            val failed = call(subject, "/v1/me/preferences/reading")
            error(failed, 503, "WRITE_RETRY_REQUIRED")
            assertEquals("later", mapper.readTree(failed.body())["retry"].asText())
        } finally {
            admin("GRANT SELECT ON app.reading_preference TO foundation_runtime")
        }
        val operation = UUID.randomUUID()
        val input = profileInput(operation, 1)
        db.admin().use { lock ->
            lock.autoCommit = false
            lock.prepareStatement("SELECT id FROM app.app_user WHERE id=? FOR UPDATE").use {
                it.setObject(1, id)
                it.executeQuery().close()
            }
            try {
                val failed = call(subject, "/v1/me/profile", input)
                error(failed, 503, "WRITE_RETRY_REQUIRED")
                assertEquals("sameOperation", mapper.readTree(failed.body())["retry"].asText())
                assertEquals(0, count("app.command_receipt", "actor_id", id))
            } finally {
                lock.rollback()
            }
        }
        assertFalse(body(call(subject, "/v1/me/profile", input))["replayed"].asBoolean())
    }

    /** 성공 응답을 사용하지 않은 뒤 같은 명령으로 확인해도 원본을 다시 변경하지 않는다. */
    @Test
    fun eUnconsumedResponseAndAccountConcurrencyStayIsolated() {
        val first = authUser()
        val second = authUser()
        val firstId = bootstrap(first)["userId"].asText()
        val secondId = bootstrap(second)["userId"].asText()
        val input = profileInput(UUID.randomUUID(), 1, "첫 계정")
        call(first, "/v1/me/profile", input)
        val replay = body(call(first, "/v1/me/profile", input))
        assertTrue(replay["replayed"].asBoolean())
        assertEquals(2, replay["current"]["version"].asInt())
        val submitted = java.util.concurrent.atomic.AtomicInteger()
        val results = concurrent {
            val actor = if (submitted.getAndIncrement() == 0) first else second
            body(call(actor, "/v1/me/profile"))["userId"].asText()
        }
        assertEquals(setOf(firstId, secondId), results.toSet())
        assertEquals(secondId, body(call(second, "/v1/me/profile"))["userId"].asText())
        assertEquals("초기 이름", body(call(second, "/v1/me/profile"))["name"].asText())
    }

    /** 공급자의 중복 키·잘린 JSON·확장 필드·사용자 종류를 별도로 판정한다. */
    @Test
    fun eAuthProtocolFailuresAreBoundedAndSafe() {
        val subject = authUser()
        for (response in listOf("""{"id":"$subject","id":"$subject"}""", """{"id":"$subject"} {}""", """{"id":"$subject","is_anonymous":"false"}""", """{"id":"$subject","user_metadata":[]}""", """{"id":"$subject","oversize":"${"x".repeat(1048576)}"}""")) {
            users[subject.toString()] = 200 to response
            error(call(subject, "/v1/me"), 503, "AUTH_PROVIDER_UNAVAILABLE")
        }
        users[subject.toString()] = 200 to """{"id":"$subject","is_anonymous":true}"""
        error(call(subject, "/v1/me"), 401, "AUTH_INVALID")
    }

    /** Auth 응답의 표현 형식과 redirect를 거절하고 같은 신원의 재호출로 복구한다. */
    @Test
    fun eAuthContentTypeAndRedirectStayAtTrustedBoundary() {
        val subject = authUser()
        val valid = checkNotNull(users[subject.toString()])
        try {
            for (contentType in listOf("text/html", "application/problem+json")) {
                providerContentTypes[subject.toString()] = contentType
                error(call(subject, "/v1/me"), 503, "AUTH_PROVIDER_UNAVAILABLE")
                assertEquals(0, count("app.app_user", "auth_subject", subject))
            }
            providerContentTypes.remove(subject.toString())
            val before = redirectedRequests.get()
            users[subject.toString()] = 302 to "{}"
            error(call(subject, "/v1/me/bootstrap", """{"operationId":"${UUID.randomUUID()}","initialName":"초기 이름"}"""), 503, "AUTH_PROVIDER_UNAVAILABLE")
            assertEquals(before, redirectedRequests.get())
            assertEquals(0, count("app.app_user", "auth_subject", subject))
        } finally {
            providerContentTypes.remove(subject.toString())
            users[subject.toString()] = valid
        }
        assertEquals("ready", bootstrap(subject)["state"].asText())
    }

    /** 설정 버전의 마지막 정상 저장과 상한 이후 replay를 실제 DB에서 구분한다. */
    @Test
    fun ePreferenceVersionCeilingPreservesReplayAndRejectsNewWrites() {
        val subject = authUser()
        val actor = UUID.fromString(bootstrap(subject)["userId"].asText())
        val maximum = 9007199254740991L
        for (kind in listOf("reading", "display")) {
            val path = "/v1/me/preferences/$kind"

            /** 두 aggregate의 본문을 각각 유지하며 같은 버전 경계를 시험한다. */
            fun input(operation: UUID, expected: Long): String = if (kind == "reading") readingInput(operation, expected, "adult") else displayInput(operation, expected)
            body(call(subject, path, input(UUID.randomUUID(), 0)))
            val table = if (kind == "reading") "reading_preference" else "display_preference"
            sql.update("UPDATE app.$table SET version=? WHERE user_id=?", maximum - 1, actor)
            val operation = UUID.randomUUID()
            val original = input(operation, maximum - 1)
            val saved = body(call(subject, path, original))
            assertEquals(maximum, saved["appliedVersion"].asLong())
            val receiptCount = count("app.command_receipt", "actor_id", actor)
            error(call(subject, path, input(UUID.randomUUID(), maximum)), 409, "VERSION_EXHAUSTED")
            val replay = body(call(subject, path, original))
            assertTrue(replay["replayed"].asBoolean())
            assertEquals(maximum, replay["appliedVersion"].asLong())
            assertEquals(saved["current"], replay["current"])
            assertEquals(saved["current"], body(call(subject, path)))
            assertEquals(receiptCount, count("app.command_receipt", "actor_id", actor))
        }
    }

    /** 잠금 후 시각과 비편집 metadata를 보존하고 모든 쓰기 시각을 영수증과 맞춘다. */
    @Test
    fun eProfileMetadataAndClockFloorSurviveSave() {
        val subject = authUser()
        val id = UUID.fromString(bootstrap(subject)["userId"].asText())
        sql.update("UPDATE app.profile SET public_metadata='{" + "\"handle\":\"synthetic-handle\"}',updated_at=updated_at+interval '1 day' WHERE user_id=?", id)
        val previous = body(call(subject, "/v1/me/profile"))["updatedAt"].asText()
        val saved = body(call(subject, "/v1/me/profile", profileInput(UUID.randomUUID(), 1, "가".repeat(50))))
        assertEquals("가".repeat(50), saved["current"]["name"].asText())
        assertTrue(Instant.parse(saved["current"]["updatedAt"].asText()) >= Instant.parse(previous))
        assertEquals("synthetic-handle", sql.queryForObject("SELECT public_metadata->>'handle' FROM app.profile WHERE user_id=?", String::class.java, id))
        assertFalse(saved["current"].has("publicMetadata"))
    }

    /** 공급자 이름 후보·기존 이관 구분·프로필 무결성 오류를 임의 기본값과 구분한다. */
    @Test
    fun eBootstrapProviderNameAndExistingIntegrity() {
        val subject = authUser()
        val result = body(call(subject, "/v1/me/bootstrap", """{"operationId":"${UUID.randomUUID()}"}"""))
        assertEquals("공급자 이름", result["profile"]["name"].asText())
        val id = UUID.fromString(result["userId"].asText())
        sql.update("UPDATE app.app_user SET account_kind='existing' WHERE id=?", id)
        val again = bootstrap(subject)
        assertEquals("existing", again["accountKind"].asText())
        assertEquals("공급자 이름", again["profile"]["name"].asText())
        sql.update("DELETE FROM app.profile WHERE user_id=?", id)
        error(call(subject, "/v1/me"), 500, "INTERNAL_ERROR")
        error(call(subject, "/v1/me/profile"), 500, "INTERNAL_ERROR")
        assertEquals(0, count("app.profile", "user_id", id))
    }

    /** 같은 ID의 다른 입력과 다른 ID의 낡은 버전 경쟁을 세 aggregate에서 각각 검증한다. */
    @Test
    fun eCompetingDifferentInputsCannotOverwrite() {
        for (kind in listOf("profile", "reading", "display")) {
            for (sameOperation in listOf(true, false)) {
                val subject = authUser()
                val id = UUID.fromString(bootstrap(subject)["userId"].asText())
                val sharedOperation = UUID.randomUUID()
                val sequence = java.util.concurrent.atomic.AtomicInteger()
                val responses = concurrentLocked(id) {
                    val index = sequence.getAndIncrement()
                    val operation = if (sameOperation) sharedOperation else UUID.randomUUID()
                    val input = when (kind) {
                        "profile" -> profileInput(operation, 1, "경쟁 $index")
                        "reading" -> readingInput(operation, 0, if (index == 0) "middle" else "adult")
                        else -> displayInput(operation, 0).replace("\"dark\"", if (index == 0) "\"dark\"" else "\"light\"")
                    }
                    call(subject, if (kind == "profile") "/v1/me/profile" else "/v1/me/preferences/$kind", input)
                }
                assertEquals(listOf(200, 409), responses.map { it.statusCode() }.sorted())
                error(responses.single { it.statusCode() == 409 }, 409, if (sameOperation) "OPERATION_CONFLICT" else "VERSION_CONFLICT")
                assertEquals(1, count("app.command_receipt", "actor_id", id))
            }
        }
    }

    /** serialization 실패 재시도는 새 거래 두 번 안에 제한하고 첫 저장과 영수증을 함께 복구한다. */
    @Test
    fun eTransactionRetryBudgetIsRealAndBounded() {
        val subject = authUser()
        val id = UUID.fromString(bootstrap(subject)["userId"].asText())
        admin("CREATE SEQUENCE app.account_test_attempt; GRANT USAGE,SELECT ON app.account_test_attempt TO foundation_runtime; CREATE FUNCTION app.account_test_retry() RETURNS trigger LANGUAGE plpgsql AS 'BEGIN IF nextval(''app.account_test_attempt'') <= 2 THEN RAISE EXCEPTION USING ERRCODE=''40001'', MESSAGE=''synthetic retry''; END IF; RETURN NEW; END'; CREATE TRIGGER account_test_retry BEFORE INSERT ON app.command_receipt FOR EACH ROW EXECUTE FUNCTION app.account_test_retry()")
        val input = readingInput(UUID.randomUUID(), 0, "high")
        try {
            val failed = call(subject, "/v1/me/preferences/reading", input)
            error(failed, 503, "WRITE_RETRY_REQUIRED")
            assertEquals("sameOperation", mapper.readTree(failed.body())["retry"].asText())
            assertEquals(2L, sql.queryForObject("SELECT last_value FROM app.account_test_attempt", Long::class.java))
            assertEquals(0, count("app.reading_preference", "user_id", id))
            assertEquals(0, count("app.command_receipt", "actor_id", id))
            val recovered = body(call(subject, "/v1/me/preferences/reading", input))
            assertEquals(1, recovered["appliedVersion"].asInt())
            assertFalse(recovered["replayed"].asBoolean())
            assertEquals(3L, sql.queryForObject("SELECT last_value FROM app.account_test_attempt", Long::class.java))
        } finally {
            admin("DROP TRIGGER account_test_retry ON app.command_receipt; DROP FUNCTION app.account_test_retry(); DROP SEQUENCE app.account_test_attempt")
        }
    }

    /** 실제 HTTP 표본 전체를 기존 OpenAPI와 검사하고 의도적 반례도 거절되는지 확인한다. */
    private fun verifyOpenApi() {
        val process = ProcessBuilder("node", "validation/account-contract.cjs").directory(java.io.File(System.getProperty("project.root"))).redirectErrorStream(true).start()
        try {
            process.outputStream.use { it.write(mapper.writeValueAsBytes(observations.toList())) }
            assertTrue(process.waitFor(20, TimeUnit.SECONDS), "OpenAPI verifier must finish")
            val output = process.inputStream.bufferedReader().readText()
            assertEquals(0, process.exitValue(), output)
            println(output.trim())
        } finally {
            process.destroyForcibly()
        }
    }

    /** 다섯 표시 필드를 생략 없이 전송할 시험 명령을 만든다. */
    private fun displayInput(operation: UUID, expected: Long): String = mapper.writeValueAsString(mapOf("operationId" to operation, "expectedVersion" to expected, "appTheme" to "dark", "readerTheme" to "system", "fontScale" to 120, "fontFamily" to "serif", "showHighlights" to false))

    /** 읽기 명령의 JSON을 생성하고 사용자 식별자는 입력에 넣지 않는다. */
    private fun readingInput(operation: UUID, expected: Long, level: String): String = mapper.writeValueAsString(mapOf("operationId" to operation, "expectedVersion" to expected, "defaultLevel" to level))

    /** 시험에 필요한 실제 DDL 제약을 만족하는 합성 ready 파일과 준비 이력만 생성한다. */
    private fun readyAsset(actor: UUID, purpose: String = "profile"): UUID {
        val asset = UUID.randomUUID()
        sql.update("INSERT INTO app.asset(id,uploader_id,purpose,origin,state,storage_bucket,storage_key,mime_type,byte_size,width,height,sha256,ready_at) VALUES (?,?,?,'library','ready','synthetic',?,'image/png',1,1,1,decode(repeat('00',32),'hex'),CURRENT_TIMESTAMP)", asset, actor, purpose, asset.toString())
        sql.update("INSERT INTO app.asset_preparation(id,actor_id,asset_id,operation_id,request_fingerprint,purpose,state,staging_bucket,staging_key,declared_mime,declared_size,declared_width,declared_height,transform_version,deadline_at,protection_expires_at,completed_at) VALUES (?,?,?,?,decode(repeat('00',32),'hex'),?,'ready','synthetic',?,'image/png',1,1,1,1,CURRENT_TIMESTAMP+interval '24 hours',CURRENT_TIMESTAMP+interval '7 days',CURRENT_TIMESTAMP)", UUID.randomUUID(), actor, asset, UUID.randomUUID(), purpose, asset.toString())
        return asset
    }

    /** 전체 프로필 명령을 생성하며 JSON escaping은 실제 serializer에 맡긴다. */
    private fun profileInput(operation: UUID, expected: Long, name: String = "저장 이름", bio: String = "", pronouns: List<String> = emptyList(), photo: UUID? = null): String = mapper.writeValueAsString(mapOf("operationId" to operation, "expectedVersion" to expected, "name" to name, "bio" to bio, "pronouns" to pronouns, "photoAssetId" to photo))

    /** 외부 연결의 행 잠금 뒤 두 runtime 요청이 실제 대기 중임을 확인하고 경쟁을 풀어 준다. */
    private fun <T> concurrentLocked(actor: UUID?, action: () -> T): List<T> {
        val pool = Executors.newFixedThreadPool(2)
        db.admin().use { lock ->
            lock.autoCommit = false
            if (actor == null) {
                lock.createStatement().use { it.execute("SELECT pg_advisory_xact_lock(71234)") }
            } else {
                lock.prepareStatement("SELECT id FROM app.app_user WHERE id=? FOR UPDATE").use {
                    it.setObject(1, actor)
                    it.executeQuery().close()
                }
            }
            try {
                val barrier = CyclicBarrier(2)
                val futures = (1..2).map {
                    pool.submit<T> {
                        barrier.await(5, TimeUnit.SECONDS)
                        action()
                    }
                }
                val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(1)
                var waiting = 0
                while (waiting < 2 && System.nanoTime() < deadline) {
                    lock.createStatement().use { statement ->
                        statement.execute("SELECT pg_stat_clear_snapshot()")
                        statement.executeQuery("SELECT count(*) FROM pg_stat_activity WHERE usename='foundation_runtime' AND wait_event_type='Lock'").use { row ->
                            row.next()
                            waiting = row.getInt(1)
                        }
                    }
                    if (waiting < 2) Thread.sleep(10)
                }
                assertEquals(2, waiting, "Two independent PostgreSQL connections must overlap")
                lock.commit()
                return futures.map { it.get(15, TimeUnit.SECONDS) }
            } finally {
                lock.rollback()
                pool.shutdownNow()
                assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS))
            }
        }
    }

    /** 합성 Auth 신원만 시험 DB에 준비하고 실제 계정 관리 API는 호출하지 않는다. */
    private fun authUser(): UUID {
        val subject = UUID.randomUUID()
        admin("INSERT INTO auth.users(id) VALUES ('$subject')")
        users[subject.toString()] = 200 to """{"id":"$subject","email":"current@example.test","is_anonymous":false,"user_metadata":{"full_name":"공급자 이름"},"future_field":true}"""
        return subject
    }

    /** 검증된 세션·역할을 포함하는 시험 서명을 만들며 원문은 출력하지 않는다. */
    private fun token(subject: UUID, kind: String = "valid"): String {
        val claims = JWTClaimsSet.Builder().subject(subject.toString()).issuer(issuer).audience("authenticated").expirationTime(Date.from(Instant.now().plusSeconds(180))).claim("session_id", UUID.randomUUID().toString()).claim("role", if (kind == "service") "service_role" else "authenticated").claim("is_anonymous", kind == "anonymous").claim("email", "stale@example.test").build()
        val signed = SignedJWT(JWSHeader.Builder(JWSAlgorithm.RS256).keyID(key.keyID).build(), claims)
        signed.sign(RSASSASigner(key))
        return signed.serialize()
    }

    /** 제품 URL에 실제 HTTP 요청을 보내고 인증 정보는 요청 객체 수명에만 둔다. */
    private fun call(subject: UUID, path: String, input: String? = null, signed: String = token(subject)): HttpResponse<String> {
        val request = HttpRequest.newBuilder(URI("http://127.0.0.1:$port$path")).timeout(java.time.Duration.ofSeconds(15))
        if (signed.isNotEmpty()) request.header("Authorization", "Bearer $signed")
        if (input == null) request.GET() else request.header("Content-Type", "application/json").PUT(HttpRequest.BodyPublishers.ofString(input))
        val response = client.send(request.build(), HttpResponse.BodyHandlers.ofString())
        observations.add(mapOf("path" to path.substringBefore('?'), "method" to if (input == null) "get" else "put", "status" to response.statusCode(), "request" to input?.let { runCatching { mapper.readTree(it) }.getOrNull() }, "response" to mapper.readTree(response.body())))
        return response
    }

    /** 정상 응답 헤더를 확인한 뒤 업무 JSON을 읽는다. */
    private fun body(response: HttpResponse<String>): JsonNode {
        assertEquals(200, response.statusCode(), response.body())
        assertEquals("private, no-store", response.headers().firstValue("Cache-Control").orElse(""))
        return mapper.readTree(response.body())
    }

    /** 오류 본문과 요청 식별자·캐시 헤더·안전한 메시지를 실제 HTTP에서 검사한다. */
    private fun error(response: HttpResponse<String>, status: Int, code: String) {
        assertEquals(status, response.statusCode(), response.body())
        val value = mapper.readTree(response.body())
        assertEquals(code, value["code"].asText())
        assertEquals(response.headers().firstValue("X-Request-Id").orElse(""), value["requestId"].asText())
        assertEquals("private, no-store", response.headers().firstValue("Cache-Control").orElse(""))
        assertTrue(value["fieldErrors"].isArray)
        assertFalse(response.body().contains("current@example.test"))
        assertFalse(response.body().contains("SELECT"))
        assertFalse(response.headers().firstValue("Retry-After").isPresent)
    }

    /** 원문의 필드 오류 예시와 실제 HTTP 오류 위치·코드를 직접 대조한다. */
    private fun fieldError(response: HttpResponse<String>, path: String, code: String) {
        error(response, 400, "VALIDATION_FAILED")
        val field = mapper.readTree(response.body())["fieldErrors"].first()
        assertEquals(path, field["path"].asText())
        assertEquals(code, field["code"].asText())
    }

    /** 새 사용자 초기화 결과를 반환하되 명령 ID는 호출마다 독립적으로 발급한다. */
    private fun bootstrap(subject: UUID): JsonNode = body(call(subject, "/v1/me/bootstrap", """{"operationId":"${UUID.randomUUID()}","initialName":"초기 이름"}"""))

    /** 별도 runtime 연결에서 실제 commit 결과를 센다. */
    private fun count(table: String, column: String, id: UUID): Int = sql.queryForObject("SELECT count(*) FROM $table WHERE $column=?", Int::class.java, id)!!

    /** 이 시험이 생성한 DB의 fixture만 관리 연결로 준비하거나 해제한다. */
    private fun admin(statement: String) {
        db.admin().use { it.createStatement().use { sql -> sql.execute(statement) } }
    }

    /** 두 독립 요청을 barrier에서 동시에 출발시키고 모든 worker 결과와 종료를 확인한다. */
    private fun <T> concurrent(action: () -> T): List<T> {
        val pool = Executors.newFixedThreadPool(2)
        val barrier = CyclicBarrier(2)
        try {
            val futures = (1..2).map {
                pool.submit<T> {
                    barrier.await(5, TimeUnit.SECONDS)
                    action()
                }
            }
            return futures.map { it.get(15, TimeUnit.SECONDS) }
        } finally {
            pool.shutdownNow()
            assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS))
        }
    }
}

/** 제품 모듈만 스캔하여 테스트 소스의 의도적 아키텍처 위반 fixture를 앱에 넣지 않는다. */
@SpringBootConfiguration
@EnableAutoConfiguration
@ComponentScan("com.kostolany.server.account", "com.kostolany.server.assets", "com.kostolany.server.library", "com.kostolany.server.shared")
@ConfigurationPropertiesScan("com.kostolany.server.account", "com.kostolany.server.shared")
class AccountTestApplication
