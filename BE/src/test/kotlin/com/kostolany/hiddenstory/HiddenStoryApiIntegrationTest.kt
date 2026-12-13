package com.kostolany.hiddenstory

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
class HiddenStoryApiIntegrationTest {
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
    private val sessions = ConcurrentHashMap<UUID, UUID>()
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
            launch()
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

    /** 최초 활성·종결·같은 상태의 새 명령과 과거 성공 확인을 구분한다. */
    @Test
    fun aScopeLifecycleAndTerminalReplay() {
        val subject = authUser()
        bootstrap(subject)
        val id = UUID.randomUUID()
        val op = UUID.randomUUID()
        val initial = scopeInput(0, "active", op)
        assertEquals(1, body(call(subject, scopePath(id), initial))["appliedVersion"].asInt())
        assertTrue(body(call(subject, scopePath(id), initial))["replayed"].asBoolean())
        assertEquals(2, body(call(subject, scopePath(id), scopeInput(1, "active")))["appliedVersion"].asInt())
        val ended = scopeInput(2, "ended")
        assertEquals("ended", body(call(subject, scopePath(id), ended))["current"]["value"]["state"].asText())
        val at = sql.queryForObject("SELECT ended_at::text FROM app.library_undo_scope WHERE id=?", String::class.java, id)
        assertEquals(4, body(call(subject, scopePath(id), scopeInput(3, "ended")))["appliedVersion"].asInt())
        assertEquals(at, sql.queryForObject("SELECT ended_at::text FROM app.library_undo_scope WHERE id=?", String::class.java, id))
        val replay = body(call(subject, scopePath(id), initial))
        assertEquals(1, replay["appliedVersion"].asInt())
        assertEquals(4, replay["current"]["value"]["version"].asInt())
        error(call(subject, scopePath(id), scopeInput(4, "active")), 409, "SCOPE_ENDED")
        error(call(subject, scopePath(id), scopeInput(0, "ended", op)), 409, "OPERATION_CONFLICT")
        val firstEnd = UUID.randomUUID()
        body(call(subject, scopePath(firstEnd), scopeInput(0, "ended")))
        error(call(subject, scopePath(firstEnd), scopeInput(0, "active")), 409, "SCOPE_ENDED")
    }

    /** 세션 갱신은 허용하고 새 인증 수명은 과거 성공 재전송까지 거절한다. */
    @Test
    fun aScopeIdentityAndVersionBounds() {
        val subject = authUser()
        val actor = UUID.fromString(bootstrap(subject)["userId"].asText())
        val other = authUser()
        bootstrap(other)
        val id = UUID.randomUUID()
        val input = scopeInput(0, "active")
        body(call(subject, scopePath(id), input))
        assertTrue(body(call(subject, scopePath(id), input, token(subject)))["replayed"].asBoolean())
        error(call(subject, scopePath(id), input, token(subject, session = UUID.randomUUID())), 404, "RESOURCE_UNAVAILABLE")
        error(call(other, scopePath(id), input), 404, "RESOURCE_UNAVAILABLE")
        error(call(subject, scopePath(id), scopeInput(0, "ended")), 409, "VERSION_CONFLICT")
        sql.update("UPDATE app.library_undo_scope SET version=9007199254740990 WHERE id=?", id)
        val last = scopeInput(9007199254740990L, "ended")
        body(call(subject, scopePath(id), last))
        error(call(subject, scopePath(id), scopeInput(9007199254740991L, "ended")), 409, "VERSION_EXHAUSTED")
        assertTrue(body(call(subject, scopePath(id), last))["replayed"].asBoolean())
        assertEquals(1, count("app.library_undo_scope", "actor_id", actor))
    }

    /** 동시 최초 요청은 같은 actor 잠금에서 겹치며 한 수명과 한 성공 표식만 만든다. */
    @Test
    fun aScopeConcurrentCreationAndFirstEnd() {
        val subject = authUser()
        val actor = UUID.fromString(bootstrap(subject)["userId"].asText())
        val id = UUID.randomUUID()
        val input = scopeInput(0, "active")
        val results = concurrentLocked(actor) { call(subject, scopePath(id), input) }.map(::body)
        assertEquals(1, results.count { it["replayed"].asBoolean() })
        assertEquals(1, count("app.library_undo_scope", "actor_id", actor))
        val next = UUID.randomUUID()
        val sequence = java.util.concurrent.atomic.AtomicInteger()
        val race = concurrentLocked(actor) { call(subject, scopePath(next), scopeInput(0, if (sequence.getAndIncrement() == 0) "active" else "ended")) }
        assertEquals(listOf(200, 409), race.map { it.statusCode() }.sorted())
        assertEquals(1L, sql.queryForObject("SELECT version FROM app.library_undo_scope WHERE id=?", Long::class.java, next))
    }

    /** 수명 원본 저장 뒤 영수증 실패는 신규 행까지 전부 되돌리고 같은 명령으로 복구한다. */
    @Test
    fun aScopeReceiptFailureRollsBack() {
        val subject = authUser()
        val actor = UUID.fromString(bootstrap(subject)["userId"].asText())
        val id = UUID.randomUUID()
        val op = UUID.randomUUID()
        val input = scopeInput(0, "active", op)
        admin("ALTER TABLE app.command_receipt ADD CONSTRAINT hidden_test_fail CHECK(operation_id<>'$op') NOT VALID")
        try {
            error(call(subject, scopePath(id), input), 500, "INTERNAL_ERROR")
            assertEquals(0, count("app.library_undo_scope", "id", id))
            assertEquals(0, count("app.command_receipt", "operation_id", op))
        } finally {
            admin("ALTER TABLE app.command_receipt DROP CONSTRAINT hidden_test_fail")
        }
        body(call(subject, scopePath(id), input))
        assertEquals(1, count("app.library_undo_scope", "actor_id", actor))
    }

    /** scope 명령은 신원·필수값·엄격한 타입·query 주입을 실제 필터 경계에서 거절한다. */
    @Test
    fun aScopeRejectsInvalidInputs() {
        val subject = authUser()
        bootstrap(subject)
        val path = scopePath(UUID.randomUUID())
        val good = scopeInput(0, "active")
        error(call(subject, path, good, ""), 401, "AUTH_REQUIRED")
        error(call(subject, path, good, "bad"), 401, "AUTH_INVALID")
        for (kind in listOf("missingSession", "badSession", "service", "anonymous")) error(call(subject, path, good, token(subject, kind)), 401, "AUTH_INVALID")
        for (field in listOf("operationId", "expectedVersion", "state")) {
            val missing = mapper.readTree(good).deepCopy<com.fasterxml.jackson.databind.node.ObjectNode>()
            missing.remove(field)
            error(call(subject, path, missing.toString()), 400, "VALIDATION_FAILED")
            val nil = mapper.readTree(good).deepCopy<com.fasterxml.jackson.databind.node.ObjectNode>()
            nil.putNull(field)
            error(call(subject, path, nil.toString()), 400, "VALIDATION_FAILED")
        }
        for (input in listOf(scopeInput(-1, "active"), scopeInput(9007199254740992L, "active"), scopeInput(0, "other"), good.dropLast(1) + ",\"sessionId\":\"${UUID.randomUUID()}\"}", good.dropLast(1) + ",\"state\":\"ended\"}")) error(call(subject, path, input), 400, "VALIDATION_FAILED")
        error(call(subject, "$path?actor=x", good), 400, "VALIDATION_FAILED")
        val uninitialized = authUser()
        error(call(uninitialized, path, good), 409, "ACCOUNT_NOT_INITIALIZED")
    }

    /** 종료의 복구 원문 정리와 영수증은 원자적이며 다른 수명과 이미 확정한 결과는 보존한다. */
    @Test
    fun aScopeEndClearsOnlyActivePayloadAtomically() {
        val subject = authUser()
        val actor = UUID.fromString(bootstrap(subject)["userId"].asText())
        val scope = UUID.randomUUID()
        val otherScope = UUID.randomUUID()
        body(call(subject, scopePath(scope), scopeInput(0, "active")))
        body(call(subject, scopePath(otherScope), scopeInput(0, "active")))
        val list = sql.queryForObject("SELECT id FROM app.story_list WHERE owner_user_id=?", UUID::class.java, actor)!!
        val listBefore = sql.queryForList("SELECT * FROM app.story_list WHERE id=?", list)
        for (state in listOf("active", "restored", "invalidated", "ended")) removal(actor, list, scope, story(actor), state)
        removal(actor, list, otherScope, story(actor), "active")
        val hidden = story(actor)
        sql.update("INSERT INTO app.hidden_story(actor_id,story_id,active,hide_operation_id,scope_id) VALUES(?,?,true,?,?)", actor, hidden, UUID.randomUUID(), scope)
        val before = sql.queryForList("SELECT id,actor_id,operation_id,encode(request_fingerprint,'hex') AS request_fingerprint,scope_id,list_id,story_id,removed_incarnation,state,note_snapshot,previous_story_id,next_story_id,original_index,applied_version,restored_incarnation,created_at FROM app.list_item_removal WHERE actor_id=? ORDER BY id", actor)
        val op = UUID.randomUUID()
        val input = scopeInput(1, "ended", op)
        admin("ALTER TABLE app.command_receipt ADD CONSTRAINT hidden_test_fail CHECK(operation_id<>'$op') NOT VALID")
        try {
            error(call(subject, scopePath(scope), input), 500, "INTERNAL_ERROR")
            assertEquals(before, sql.queryForList("SELECT id,actor_id,operation_id,encode(request_fingerprint,'hex') AS request_fingerprint,scope_id,list_id,story_id,removed_incarnation,state,note_snapshot,previous_story_id,next_story_id,original_index,applied_version,restored_incarnation,created_at FROM app.list_item_removal WHERE actor_id=? ORDER BY id", actor))
            assertEquals("active", sql.queryForObject("SELECT state FROM app.library_undo_scope WHERE id=?", String::class.java, scope))
            assertEquals(0, count("app.command_receipt", "operation_id", op))
        } finally {
            admin("ALTER TABLE app.command_receipt DROP CONSTRAINT hidden_test_fail")
        }
        body(call(subject, scopePath(scope), input))
        assertEquals(0, sql.queryForObject("SELECT count(*) FROM app.list_item_removal WHERE scope_id=? AND (state='active' OR num_nonnulls(note_snapshot,previous_story_id,next_story_id,original_index)>0)", Int::class.java, scope))
        for (state in listOf("restored", "invalidated")) assertEquals(before.filter { it["state"] == state }, sql.queryForList("SELECT id,actor_id,operation_id,encode(request_fingerprint,'hex') AS request_fingerprint,scope_id,list_id,story_id,removed_incarnation,state,note_snapshot,previous_story_id,next_story_id,original_index,applied_version,restored_incarnation,created_at FROM app.list_item_removal WHERE scope_id=? AND state=? ORDER BY id", scope, state))
        assertEquals(before.filter { it["scope_id"] == otherScope }, sql.queryForList("SELECT id,actor_id,operation_id,encode(request_fingerprint,'hex') AS request_fingerprint,scope_id,list_id,story_id,removed_incarnation,state,note_snapshot,previous_story_id,next_story_id,original_index,applied_version,restored_incarnation,created_at FROM app.list_item_removal WHERE scope_id=? ORDER BY id", otherScope))
        assertTrue(sql.queryForObject("SELECT active FROM app.hidden_story WHERE actor_id=? AND story_id=?", Boolean::class.java, actor, hidden)!!)
        assertEquals(listBefore, sql.queryForList("SELECT * FROM app.story_list WHERE id=?", list))
    }

    /** 일반 PostgreSQL fixture에서만 본문을 노출하지 않는 실제 Story 참조를 준비한다. */
    private fun story(author: UUID, visibility: String = "public", memberOnly: Boolean = false): UUID {
        val id = UUID.randomUUID()
        val revision = UUID.randomUUID()
        db.admin().use { connection ->
            connection.autoCommit = false
            connection.createStatement().use {
                it.execute("INSERT INTO app.story(id,author_id,current_revision_id,kind,visibility,member_only) VALUES('$id','$author','$revision','reference','$visibility',$memberOnly)")
                it.execute("INSERT INTO app.published_revision(id,story_id,kind,title,payload,content_hash,reading_minutes) VALUES('$revision','$id','reference','합성 글','{}',decode(repeat('00',32),'hex'),1)")
            }
            connection.commit()
        }
        return id
    }

    /** 미구현 Remove API를 대신했다고 표시하지 않고 종료 정리에 필요한 복구 자료만 만든다. */
    private fun removal(actor: UUID, list: UUID, scope: UUID, story: UUID, state: String) {
        sql.update("INSERT INTO app.list_item_removal(id,actor_id,operation_id,request_fingerprint,scope_id,list_id,story_id,removed_incarnation,state,note_snapshot,previous_story_id,next_story_id,original_index,applied_version,restored_incarnation) VALUES(?,?,?,decode(repeat('00',32),'hex'),?,?,?,?,?,?,?,?,?,1,?)", UUID.randomUUID(), actor, UUID.randomUUID(), scope, list, story, UUID.randomUUID(), state, if (state == "active") "합성 메모" else null, if (state == "active") story else null, if (state == "active") story else null, if (state == "active") 0 else null, if (state == "restored") UUID.randomUUID() else null)
    }

    /** 현재 숨김 식별자와 과거 승인 버전을 분리하여 재전송이 새 상태를 되돌리지 않는다. */
    @Test
    fun bHideUndoRehideAndOldReplay() {
        val f = hiddenFixture()
        val hideOp = UUID.randomUUID()
        val undoOp = UUID.randomUUID()
        val hide = hiddenInput(f.scope, 0, true, hideOp)
        val first = body(call(f.subject, hiddenPath(f.story), hide))
        assertEquals(hideOp.toString(), first["current"]["value"]["hideOperationId"].asText())
        val undo = hiddenInput(f.scope, 1, false, undoOp, hideOp)
        val restored = body(call(f.subject, hiddenPath(f.story), undo))["current"]["value"]
        assertFalse(restored["active"].asBoolean())
        assertTrue(restored["scopeId"].isNull)
        assertTrue(restored["hideOperationId"].isNull)
        val oldHide = body(call(f.subject, hiddenPath(f.story), hide))
        assertTrue(oldHide["replayed"].asBoolean())
        assertEquals(1, oldHide["appliedVersion"].asInt())
        assertEquals(2, oldHide["current"]["value"]["version"].asInt())
        assertFalse(oldHide["current"]["value"]["active"].asBoolean())
        val nextOp = UUID.randomUUID()
        body(call(f.subject, hiddenPath(f.story), hiddenInput(f.scope, 2, true, nextOp)))
        val oldUndo = body(call(f.subject, hiddenPath(f.story), undo))
        assertTrue(oldUndo["replayed"].asBoolean())
        assertEquals(nextOp.toString(), oldUndo["current"]["value"]["hideOperationId"].asText())
        error(call(f.subject, hiddenPath(f.story), hiddenInput(f.scope, 3, false, hideOperation = hideOp)), 409, "UNDO_INVALIDATED")
        error(call(f.subject, hiddenPath(f.story), hiddenInput(f.scope, 3, false, hideOp, nextOp)), 409, "OPERATION_CONFLICT")
        assertEquals(3L, sql.queryForObject("SELECT version FROM app.hidden_story WHERE actor_id=? AND story_id=?", Long::class.java, f.actor, f.story))
    }

    /** 종료된 같은 세션의 과거 성공은 확인하지만 새 Undo와 다른 세션의 요청은 거절한다. */
    @Test
    fun bEndedScopeAndSessionIsolation() {
        val f = hiddenFixture()
        val op = UUID.randomUUID()
        val hide = hiddenInput(f.scope, 0, true, op)
        body(call(f.subject, hiddenPath(f.story), hide))
        body(call(f.subject, scopePath(f.scope), scopeInput(1, "ended")))
        assertTrue(body(call(f.subject, hiddenPath(f.story), hide))["replayed"].asBoolean())
        error(call(f.subject, hiddenPath(f.story), hiddenInput(f.scope, 1, false, hideOperation = op)), 409, "SCOPE_ENDED")
        val newSession = token(f.subject, session = UUID.randomUUID())
        error(call(f.subject, hiddenPath(f.story), hide, newSession), 404, "RESOURCE_UNAVAILABLE")
        val read = body(call(f.subject, "/v1/me/moderation-preferences?kind=hiddenStories", signed = newSession))
        assertEquals(f.scope.toString(), read["items"].single()["scopeId"].asText())
        error(call(f.subject, hiddenPath(f.story), hiddenInput(UUID.randomUUID(), 1, true)), 404, "RESOURCE_UNAVAILABLE")
        val other = authUser()
        bootstrap(other)
        error(call(other, hiddenPath(f.story), hide), 404, "RESOURCE_UNAVAILABLE")
        assertEquals(1, count("app.hidden_story", "actor_id", f.actor))
    }

    /** 현재 접근은 Block으로 거절하되 표시용 memberOnly·Unlisted·Mute는 새 금지로 확대하지 않는다. */
    @Test
    fun bCurrentStoryAccessAndReplayDisclosure() {
        val f = hiddenFixture()
        val unlisted = story(f.author, "unlisted", true)
        val op = UUID.randomUUID()
        val input = hiddenInput(f.scope, 0, true, op)
        body(call(f.subject, hiddenPath(unlisted), input))
        body(call(f.subject, "/v1/me/mutes/writer/${f.author}", """{"operationId":"${UUID.randomUUID()}","expectedVersion":0,"muted":true}"""))
        body(call(f.subject, hiddenPath(unlisted), hiddenInput(f.scope, 1, false, hideOperation = op)))
        body(call(f.subject, "/v1/me/blocks/${f.author}", """{"operationId":"${UUID.randomUUID()}","expectedVersion":0,"blocked":true}"""))
        error(call(f.subject, hiddenPath(unlisted), hiddenInput(f.scope, 2, true)), 404, "RESOURCE_UNAVAILABLE")
        val replay = body(call(f.subject, hiddenPath(unlisted), input))
        assertTrue(replay["replayed"].asBoolean())
        assertEquals("unavailable", replay["current"]["status"].asText())
        assertFalse(replay["current"].has("value"))
        error(call(f.subject, hiddenPath(UUID.randomUUID()), hiddenInput(f.scope, 0, true)), 404, "RESOURCE_UNAVAILABLE")
        assertEquals(1, count("app.hidden_story", "actor_id", f.actor))
    }

    /** 가변 필터 조회 장애는 새 변경과 성공 확인 모두에서 빈 권한으로 통과시키지 않는다. */
    @Test
    fun bFilterFailureIsClosed() {
        val f = hiddenFixture()
        val input = hiddenInput(f.scope, 0, true)
        body(call(f.subject, hiddenPath(f.story), input))
        admin("REVOKE SELECT ON app.block FROM foundation_runtime")
        try {
            error(call(f.subject, hiddenPath(f.story), input), 503, "FILTER_UNAVAILABLE")
            error(call(f.subject, hiddenPath(f.story), hiddenInput(f.scope, 1, true)), 503, "FILTER_UNAVAILABLE")
        } finally {
            admin("GRANT SELECT ON app.block TO foundation_runtime")
        }
        assertEquals(1, count("app.command_receipt", "actor_id", f.actor) - 1)
    }

    /** 숨김 변경 뒤 영수증 실패는 원본과 버전도 되돌리며 상한에서도 과거 성공은 확인한다. */
    @Test
    fun bHiddenRollbackAndVersionBounds() {
        val f = hiddenFixture()
        val op = UUID.randomUUID()
        val input = hiddenInput(f.scope, 0, true, op)
        admin("ALTER TABLE app.command_receipt ADD CONSTRAINT hidden_test_fail CHECK(operation_id<>'$op') NOT VALID")
        try {
            error(call(f.subject, hiddenPath(f.story), input), 500, "INTERNAL_ERROR")
            assertEquals(0, count("app.hidden_story", "actor_id", f.actor))
            assertEquals(0, count("app.command_receipt", "operation_id", op))
        } finally {
            admin("ALTER TABLE app.command_receipt DROP CONSTRAINT hidden_test_fail")
        }
        body(call(f.subject, hiddenPath(f.story), input))
        error(call(f.subject, hiddenPath(f.story), hiddenInput(f.scope, 0, true)), 409, "VERSION_CONFLICT")
        sql.update("UPDATE app.hidden_story SET version=9007199254740990 WHERE actor_id=?", f.actor)
        val final = hiddenInput(f.scope, 9007199254740990L, false, hideOperation = op)
        body(call(f.subject, hiddenPath(f.story), final))
        error(call(f.subject, hiddenPath(f.story), hiddenInput(f.scope, 9007199254740991L, true)), 409, "VERSION_EXHAUSTED")
        assertTrue(body(call(f.subject, hiddenPath(f.story), final))["replayed"].asBoolean())
        assertEquals(1, count("app.hidden_story", "actor_id", f.actor))
    }

    /** 숨김·Undo의 필수·금지 필드를 실제 JSON 경계에서 구별한다. */
    @Test
    fun bHiddenStrictInputAndAuthentication() {
        val mappings = context.getBean(org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping::class.java).handlerMethods.keys.flatMap { info -> info.patternValues.filter { it.startsWith("/v1/") }.flatMap { path -> info.methodsCondition.methods.map { it.name to path } } }
        val expected = setOf("GET" to "/v1/me", "PUT" to "/v1/me/bootstrap", "GET" to "/v1/me/profile", "PUT" to "/v1/me/profile", "GET" to "/v1/me/preferences/reading", "PUT" to "/v1/me/preferences/reading", "GET" to "/v1/me/preferences/display", "PUT" to "/v1/me/preferences/display", "GET" to "/v1/me/onboarding", "POST" to "/v1/me/onboarding/transitions", "GET" to "/v1/topics", "GET" to "/v1/recommendations", "GET" to "/v1/me/follows", "PUT" to "/v1/me/follows/{kind}/{targetId}", "GET" to "/v1/me/moderation-preferences", "PUT" to "/v1/me/writer-email-subscriptions/{writerId}", "PUT" to "/v1/me/mutes/{kind}/{targetId}", "PUT" to "/v1/me/blocks/{writerId}", "PUT" to "/v1/me/library-scopes/{scopeId}", "PUT" to "/v1/me/hidden-stories/{storyId}")
        val contentMappings = setOf(
            "GET" to "/v1/me/drafts",
            "GET" to "/v1/me/drafts/{draftId}",
            "PUT" to "/v1/me/drafts/{draftId}",
            "POST" to "/v1/me/drafts/{draftId}/publications",
            "GET" to "/v1/me/drafts/{draftId}/publications/{operationId}",
            "GET" to "/v1/publishing/topics",
            "GET" to "/v1/me/publishing/publications",
            "GET" to "/v1/mention-candidates",
            "GET" to "/v1/assets/image-candidates",
            "POST" to "/v1/me/asset-preparations",
            "POST" to "/v1/me/asset-preparations/{preparationId}/confirmation",
            "GET" to "/v1/me/asset-preparations/{preparationId}",
            "PUT" to "/v1/me/asset-holds/{holdId}",
            "DELETE" to "/v1/me/asset-holds/{holdId}",
        )
        assertEquals(expected + contentMappings, mappings.toSet())
        assertEquals(expected.size + contentMappings.size, mappings.size)
        val f = hiddenFixture()
        val path = hiddenPath(f.story)
        val good = hiddenInput(f.scope, 0, true)
        for (field in listOf("operationId", "expectedVersion", "hidden", "scopeId")) {
            val missing = mapper.readTree(good).deepCopy<com.fasterxml.jackson.databind.node.ObjectNode>()
            missing.remove(field)
            error(call(f.subject, path, missing.toString()), 400, "VALIDATION_FAILED")
            val nil = mapper.readTree(good).deepCopy<com.fasterxml.jackson.databind.node.ObjectNode>()
            nil.putNull(field)
            error(call(f.subject, path, nil.toString()), 400, "VALIDATION_FAILED")
        }
        for (extra in listOf("\"hideOperationId\":null", "\"hideOperationId\":\"${UUID.randomUUID()}\"", "\"actor\":\"${f.actor}\"", "\"sessionId\":\"${UUID.randomUUID()}\"", "\"hidden\":false")) error(call(f.subject, path, good.dropLast(1) + "," + extra + "}"), 400, "VALIDATION_FAILED")
        for (input in listOf(hiddenInput(f.scope, 0, false), hiddenInput(f.scope, -1, true), hiddenInput(f.scope, 9007199254740992L, true), good.replace("\"hidden\":true", "\"hidden\":\"true\""), good.replace(f.scope.toString(), "bad"))) error(call(f.subject, path, input), 400, "VALIDATION_FAILED")
        error(call(f.subject, path, good, ""), 401, "AUTH_REQUIRED")
        for (kind in listOf("missingSession", "badSession", "service", "anonymous")) error(call(f.subject, path, good, token(f.subject, kind)), 401, "AUTH_INVALID")
        error(call(f.subject, "$path?userId=${f.actor}", good), 400, "VALIDATION_FAILED")
        assertEquals(0, count("app.hidden_story", "actor_id", f.actor))
    }

    /** 실제 변경은 개인 설정 페이지를 무효화하고 종료만 한 경우 숨김 snapshot은 보존한다. */
    @Test
    fun cReadPageAndOtherDataPreservation() {
        val f = hiddenFixture()
        val second = story(f.author)
        val op = UUID.randomUUID()
        val tables = listOf("app.profile", "app.reading_preference", "app.display_preference", "app.follow", "app.mute", "app.block", "app.onboarding_progress", "app.story_list")
        val before = tables.associateWith { sql.queryForObject("SELECT coalesce(jsonb_agg(to_jsonb(t) ORDER BY to_jsonb(t)::text),'[]'::jsonb)::text FROM $it t", String::class.java) }
        body(call(f.subject, hiddenPath(f.story), hiddenInput(f.scope, 0, true, op)))
        body(call(f.subject, hiddenPath(second), hiddenInput(f.scope, 0, true)))
        val path = "/v1/me/moderation-preferences?kind=hiddenStories&limit=1"
        val page = body(call(f.subject, path))
        assertEquals(2, page["total"].asInt())
        assertFalse(page["complete"].asBoolean())
        val cursor = java.net.URLEncoder.encode(page["nextCursor"].asText(), java.nio.charset.StandardCharsets.UTF_8)
        body(call(f.subject, scopePath(f.scope), scopeInput(1, "ended")))
        val tail = body(call(f.subject, "$path&cursor=$cursor"))
        assertTrue(tail["complete"].asBoolean())
        assertEquals(page["snapshot"], tail["snapshot"])
        val newer = UUID.randomUUID()
        body(call(f.subject, scopePath(newer), scopeInput(0, "active")))
        body(call(f.subject, hiddenPath(f.story), hiddenInput(newer, 1, true)))
        error(call(f.subject, "$path&cursor=$cursor"), 409, "COLLECTION_CHANGED")
        val missing = UUID.randomUUID()
        val explicit = body(call(f.subject, "/v1/me/moderation-preferences?kind=hiddenStories&targetKind=story&targetIds=$missing,${f.story}"))["items"]
        assertEquals(0, explicit[0]["version"].asInt())
        assertEquals(2, explicit[1]["version"].asInt())
        assertEquals(before, tables.associateWith { sql.queryForObject("SELECT coalesce(jsonb_agg(to_jsonb(t) ORDER BY to_jsonb(t)::text),'[]'::jsonb)::text FROM $it t", String::class.java) })
        assertEquals(0, body(call(f.subject, "/v1/recommendations?context=explore&kind=writers"))["total"].asInt())
    }

    /** 같은 글 최초 숨김과 동일 명령 재전송은 실제 두 잠금 대기 연결에서 한 번만 확정한다. */
    @Test
    fun dHiddenFirstCreationAndConflictingOperations() {
        val f = hiddenFixture()
        val input = hiddenInput(f.scope, 0, true)
        val duplicate = concurrentLocked(f.actor) { body(call(f.subject, hiddenPath(f.story), input)) }
        assertEquals(listOf(false, true), duplicate.map { it["replayed"].asBoolean() }.sorted())
        assertEquals(1, count("app.hidden_story", "actor_id", f.actor))
        val sameVersion = concurrentLocked(f.actor) { call(f.subject, hiddenPath(f.story), hiddenInput(f.scope, 1, true)) }
        assertEquals(listOf(200, 409), sameVersion.map { it.statusCode() }.sorted())
        val op = UUID.randomUUID()
        val index = java.util.concurrent.atomic.AtomicInteger()
        val conflict = concurrentLocked(f.actor) { call(f.subject, hiddenPath(f.story), hiddenInput(f.scope, 2, true, op).let { if (index.getAndIncrement() == 0) it else it.replace("\"expectedVersion\":2", "\"expectedVersion\":1") }) }
        assertEquals(1, conflict.count { it.statusCode() == 200 })
        assertTrue(conflict.filter { it.statusCode() != 200 }.all { mapper.readTree(it.body())["code"].asText() in setOf("VERSION_CONFLICT", "OPERATION_CONFLICT") })
        assertEquals(3L, sql.queryForObject("SELECT version FROM app.hidden_story WHERE actor_id=?", Long::class.java, f.actor))
    }

    /** Undo와 새 숨김이 같은 버전에서 겹쳐도 승인된 한 변경과 현재 특정 숨김만 남는다. */
    @Test
    fun dUndoAndRehideOverlap() {
        val f = hiddenFixture()
        val op = UUID.randomUUID()
        body(call(f.subject, hiddenPath(f.story), hiddenInput(f.scope, 0, true, op)))
        val index = java.util.concurrent.atomic.AtomicInteger()
        val results = concurrentLocked(f.actor) { call(f.subject, hiddenPath(f.story), if (index.getAndIncrement() == 0) hiddenInput(f.scope, 1, false, hideOperation = op) else hiddenInput(f.scope, 1, true)) }
        assertEquals(listOf(200, 409), results.map { it.statusCode() }.sorted())
        val value = sql.queryForMap("SELECT active,version,hide_operation_id,scope_id FROM app.hidden_story WHERE actor_id=?", f.actor)
        assertEquals(2L, value["version"])
        if (value["active"] == true) {
            assertNotEquals(op, value["hide_operation_id"])
            assertEquals(f.scope, value["scope_id"])
        } else {
            assertEquals(null, value["hide_operation_id"])
            assertEquals(null, value["scope_id"])
        }
    }

    /** 종료가 scope 잠금을 먼저 보유하면 뒤의 hide·Undo는 commit 후 종결 상태로 거절된다. */
    @Test
    fun dEndFirstRejectsWaitingHideAndUndo() {
        for (undo in listOf(false, true)) {
            val f = hiddenFixture()
            val hideOp = UUID.randomUUID()
            if (undo) body(call(f.subject, hiddenPath(f.story), hiddenInput(f.scope, 0, true, hideOp)))
            val before = sql.queryForList("SELECT * FROM app.hidden_story WHERE actor_id=?", f.actor)
            val operation = UUID.randomUUID()
            admin("CREATE FUNCTION foundation_fixture.pause_hidden_scope() RETURNS trigger LANGUAGE plpgsql AS 'BEGIN PERFORM pg_advisory_xact_lock(71236); RETURN NEW; END'")
            admin("CREATE TRIGGER hidden_scope_pause BEFORE UPDATE ON app.library_undo_scope FOR EACH ROW WHEN (NEW.state='ended') EXECUTE FUNCTION foundation_fixture.pause_hidden_scope()")
            try {
                val results = orderedOverlap({ call(f.subject, scopePath(f.scope), scopeInput(1, "ended")) }, { call(f.subject, hiddenPath(f.story), hiddenInput(f.scope, if (undo) 1 else 0, !undo, operation, if (undo) hideOp else null)) })
                body(results.first)
                error(results.second, 409, "SCOPE_ENDED")
                assertEquals(before, sql.queryForList("SELECT * FROM app.hidden_story WHERE actor_id=?", f.actor))
                assertEquals(0, count("app.command_receipt", "operation_id", operation))
                assertEquals("ended", sql.queryForObject("SELECT state FROM app.library_undo_scope WHERE id=?", String::class.java, f.scope))
            } finally {
                admin("DROP TRIGGER hidden_scope_pause ON app.library_undo_scope")
                admin("DROP FUNCTION foundation_fixture.pause_hidden_scope()")
            }
        }
    }

    /** Block이 actor 잠금을 먼저 보유하면 대기한 새 숨김·Undo의 현재 접근을 거절한다. */
    @Test
    fun dBlockFirstRejectsWaitingHideAndUndo() {
        for (undo in listOf(false, true)) {
            val f = hiddenFixture()
            val op = UUID.randomUUID()
            if (undo) body(call(f.subject, hiddenPath(f.story), hiddenInput(f.scope, 0, true, op)))
            val before = sql.queryForList("SELECT * FROM app.hidden_story WHERE actor_id=?", f.actor)
            val operation = UUID.randomUUID()
            admin("CREATE FUNCTION foundation_fixture.pause_hidden_block() RETURNS trigger LANGUAGE plpgsql AS 'BEGIN PERFORM pg_advisory_xact_lock(71236); RETURN NEW; END'")
            admin("CREATE TRIGGER hidden_block_pause BEFORE INSERT ON app.block FOR EACH ROW EXECUTE FUNCTION foundation_fixture.pause_hidden_block()")
            try {
                val results = orderedOverlap({ call(f.subject, "/v1/me/blocks/${f.author}", """{"operationId":"${UUID.randomUUID()}","expectedVersion":0,"blocked":true}""") }, { call(f.subject, hiddenPath(f.story), hiddenInput(f.scope, if (undo) 1 else 0, !undo, operation, if (undo) op else null)) })
                body(results.first)
                error(results.second, 404, "RESOURCE_UNAVAILABLE")
                assertEquals(before, sql.queryForList("SELECT * FROM app.hidden_story WHERE actor_id=?", f.actor))
                assertEquals(0, count("app.command_receipt", "operation_id", operation))
            } finally {
                admin("DROP TRIGGER hidden_block_pause ON app.block")
                admin("DROP FUNCTION foundation_fixture.pause_hidden_block()")
            }
        }
    }

    /** 응답 본문 미소비 뒤 같은 명령과 관리 조회로 복구하며 실제 socket 단절과 구별한다. */
    @Test
    fun dUnconsumedResponseAndTransportLimits() {
        val f = hiddenFixture()
        val input = hiddenInput(f.scope, 0, true)
        val request = HttpRequest.newBuilder(URI("http://127.0.0.1:$port${hiddenPath(f.story)}")).header("Authorization", "Bearer ${token(f.subject)}").header("Content-Type", "application/json").PUT(HttpRequest.BodyPublishers.ofString(input)).build()
        assertEquals(200, client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode())
        assertTrue(body(call(f.subject, hiddenPath(f.story), input))["replayed"].asBoolean())
        assertEquals(1, body(call(f.subject, "/v1/me/moderation-preferences?kind=hiddenStories"))["items"].size())
        for (path in listOf(hiddenPath(f.story), scopePath(f.scope))) {
            error(call(f.subject, path, "{\"oversized\":\"${"x".repeat(65536)}\"}"), 413, "PAYLOAD_TOO_LARGE")
            val plain = HttpRequest.newBuilder(URI("http://127.0.0.1:$port$path")).header("Authorization", "Bearer ${token(f.subject)}").header("Content-Type", "text/plain").PUT(HttpRequest.BodyPublishers.ofString(input)).build()
            error(client.send(plain, HttpResponse.BodyHandlers.ofString()), 415, "UNSUPPORTED_MEDIA_TYPE")
        }
    }

    /** fixture의 첫 쓰기 잠금과 뒤 요청의 실제 Lock 대기를 관측한 뒤 순서를 고정한다. */
    private fun orderedOverlap(first: () -> HttpResponse<String>, second: () -> HttpResponse<String>): Pair<HttpResponse<String>, HttpResponse<String>> {
        val pool = Executors.newFixedThreadPool(2)
        try {
            db.admin().use { guard ->
                guard.autoCommit = false
                guard.createStatement().use { it.execute("SELECT pg_advisory_xact_lock(71236)") }
                try {
                    val a = pool.submit<HttpResponse<String>> { first() }
                    awaitRuntimeLockCount(guard, 1)
                    val b = pool.submit<HttpResponse<String>> { second() }
                    awaitRuntimeLockCount(guard, 2)
                    assertFalse(a.isDone)
                    assertFalse(b.isDone)
                    guard.commit()
                    return a.get(15, TimeUnit.SECONDS) to b.get(15, TimeUnit.SECONDS)
                } finally {
                    guard.rollback()
                }
            }
        } finally {
            pool.shutdownNow()
            assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS))
        }
    }

    /** 시험용 잠금의 실제 대기 연결 수를 읽으며 sleep만으로 commit 순서를 추정하지 않는다. */
    private fun awaitRuntimeLockCount(connection: java.sql.Connection, expected: Int) {
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(1)
        var waiting = 0
        while (waiting != expected && System.nanoTime() < deadline) {
            connection.createStatement().use { statement ->
                statement.execute("SELECT pg_stat_clear_snapshot()")
                statement.executeQuery("SELECT count(*) FROM pg_stat_activity WHERE usename='foundation_runtime' AND wait_event_type='Lock'").use { row ->
                    row.next()
                    waiting = row.getInt(1)
                }
            }
            if (waiting != expected) Thread.sleep(10)
        }
        assertEquals(expected, waiting, "Actual independent runtime connections must wait")
    }

    /** 서로 다른 actor의 최초 scope UUID 충돌도 한 소유자만 남기고 상대 행을 덮지 않는다. */
    @Test
    fun eCrossActorScopeCollision() {
        val subjects = listOf(authUser(), authUser())
        val actors = subjects.map { UUID.fromString(bootstrap(it)["userId"].asText()) }
        val scope = UUID.randomUUID()
        val pool = Executors.newFixedThreadPool(2)
        try {
            db.admin().use { guard ->
                guard.autoCommit = false
                for (actor in actors.sortedBy { it.toString() }) {
                    guard.prepareStatement("SELECT id FROM app.app_user WHERE id=? FOR UPDATE").use {
                        it.setObject(1, actor)
                        it.executeQuery().close()
                    }
                }
                try {
                    val futures = subjects.map { subject -> pool.submit<HttpResponse<String>> { call(subject, scopePath(scope), scopeInput(0, "active")) } }
                    awaitRuntimeLockCount(guard, 2)
                    guard.commit()
                    val results = futures.map { it.get(15, TimeUnit.SECONDS) }
                    assertEquals(listOf(200, 404), results.map { it.statusCode() }.sorted())
                    val winner = results.indexOfFirst { it.statusCode() == 200 }
                    assertEquals(actors[winner], sql.queryForObject("SELECT actor_id FROM app.library_undo_scope WHERE id=?", UUID::class.java, scope))
                    assertEquals(1L, sql.queryForObject("SELECT version FROM app.library_undo_scope WHERE id=?", Long::class.java, scope))
                } finally {
                    guard.rollback()
                }
            }
        } finally {
            pool.shutdownNow()
            assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS))
        }
    }

    /** 같은 명령 ID를 서로 다른 유효 대상에 동시에 사용하면 승인 하나와 입력 충돌 하나만 남는다. */
    @Test
    fun eReceiptTargetKindAndActorIsolation() {
        val f = hiddenFixture()
        val other = story(f.author)
        val op = UUID.randomUUID()
        val order = java.util.concurrent.atomic.AtomicInteger()
        val results = concurrentLocked(f.actor) { call(f.subject, hiddenPath(if (order.getAndIncrement() == 0) f.story else other), hiddenInput(f.scope, 0, true, op)) }
        assertEquals(listOf(200, 409), results.map { it.statusCode() }.sorted())
        error(results.single { it.statusCode() != 200 }, 409, "OPERATION_CONFLICT")
        assertEquals(1, count("app.hidden_story", "actor_id", f.actor))
        assertEquals(1, count("app.command_receipt", "operation_id", op))
        body(call(f.subject, scopePath(f.scope), scopeInput(1, "active", op)))
        val otherSubject = authUser()
        val otherActor = UUID.fromString(bootstrap(otherSubject)["userId"].asText())
        val otherScope = UUID.randomUUID()
        body(call(otherSubject, scopePath(otherScope), scopeInput(0, "active")))
        body(call(otherSubject, hiddenPath(f.story), hiddenInput(otherScope, 0, true, op)))
        assertEquals(3, count("app.command_receipt", "operation_id", op))
        assertEquals(1, count("app.hidden_story", "actor_id", otherActor))
    }

    /** Undo 후 영수증 쓰기가 실패해도 활성 숨김의 모든 필드와 기존 성공 근거를 보존한다. */
    @Test
    fun eUndoReceiptFailurePreservesCurrentHide() {
        val f = hiddenFixture()
        val hide = UUID.randomUUID()
        body(call(f.subject, hiddenPath(f.story), hiddenInput(f.scope, 0, true, hide)))
        val before = sql.queryForList("SELECT * FROM app.hidden_story WHERE actor_id=?", f.actor)
        val op = UUID.randomUUID()
        val input = hiddenInput(f.scope, 1, false, op, hide)
        admin("ALTER TABLE app.command_receipt ADD CONSTRAINT hidden_test_fail CHECK(operation_id<>'$op') NOT VALID")
        try {
            error(call(f.subject, hiddenPath(f.story), input), 500, "INTERNAL_ERROR")
            assertEquals(before, sql.queryForList("SELECT * FROM app.hidden_story WHERE actor_id=?", f.actor))
            assertEquals(0, count("app.command_receipt", "operation_id", op))
        } finally {
            admin("ALTER TABLE app.command_receipt DROP CONSTRAINT hidden_test_fail")
        }
        body(call(f.subject, hiddenPath(f.story), input))
        assertFalse(sql.queryForObject("SELECT active FROM app.hidden_story WHERE actor_id=?", Boolean::class.java, f.actor)!!)
    }

    /** 미확정 쓰기 중 페이지는 이전 commit만 읽고 확정 뒤 같은 cursor는 재조회 오류가 된다. */
    @Test
    fun ePageReadOverlapsHiddenChange() {
        val f = hiddenFixture()
        val second = story(f.author)
        val op = UUID.randomUUID()
        body(call(f.subject, hiddenPath(f.story), hiddenInput(f.scope, 0, true, op)))
        body(call(f.subject, hiddenPath(second), hiddenInput(f.scope, 0, true)))
        val path = "/v1/me/moderation-preferences?kind=hiddenStories&limit=1"
        val first = body(call(f.subject, path))
        val cursor = java.net.URLEncoder.encode(first["nextCursor"].asText(), java.nio.charset.StandardCharsets.UTF_8)
        admin("CREATE FUNCTION foundation_fixture.pause_hidden_update() RETURNS trigger LANGUAGE plpgsql AS 'BEGIN PERFORM pg_advisory_xact_lock(71236); RETURN NEW; END'")
        admin("CREATE TRIGGER hidden_update_pause BEFORE UPDATE ON app.hidden_story FOR EACH ROW EXECUTE FUNCTION foundation_fixture.pause_hidden_update()")
        val pool = Executors.newSingleThreadExecutor()
        try {
            db.admin().use { guard ->
                guard.autoCommit = false
                guard.createStatement().use { it.execute("SELECT pg_advisory_xact_lock(71236)") }
                try {
                    val write = pool.submit<HttpResponse<String>> { call(f.subject, hiddenPath(f.story), hiddenInput(f.scope, 1, false, hideOperation = op)) }
                    awaitRuntimeLockCount(guard, 1)
                    val during = body(call(f.subject, "$path&cursor=$cursor"))
                    assertEquals(first["snapshot"], during["snapshot"])
                    assertEquals(2, during["total"].asInt())
                    assertFalse(write.isDone)
                    guard.commit()
                    body(write.get(15, TimeUnit.SECONDS))
                    error(call(f.subject, "$path&cursor=$cursor"), 409, "COLLECTION_CHANGED")
                } finally {
                    guard.rollback()
                }
            }
        } finally {
            pool.shutdownNow()
            assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS))
            admin("DROP TRIGGER hidden_update_pause ON app.hidden_story")
            admin("DROP FUNCTION foundation_fixture.pause_hidden_update()")
        }
    }

    /** 현재 Story가 잠긴 동안 변경된 작성자를 확정 후 다시 판정하여 과거 접근으로 쓰지 않는다. */
    @Test
    fun eStoryLockRechecksCurrentAuthor() {
        val f = hiddenFixture()
        val blocked = UUID.fromString(bootstrap(authUser())["userId"].asText())
        body(call(f.subject, "/v1/me/blocks/$blocked", """{"operationId":"${UUID.randomUUID()}","expectedVersion":0,"blocked":true}"""))
        val pool = Executors.newSingleThreadExecutor()
        val op = UUID.randomUUID()
        try {
            db.admin().use { guard ->
                guard.autoCommit = false
                guard.prepareStatement("UPDATE app.story SET author_id=? WHERE id=?").use {
                    it.setObject(1, blocked)
                    it.setObject(2, f.story)
                    it.executeUpdate()
                }
                try {
                    val write = pool.submit<HttpResponse<String>> { call(f.subject, hiddenPath(f.story), hiddenInput(f.scope, 0, true, op)) }
                    awaitRuntimeLockCount(guard, 1)
                    guard.commit()
                    error(write.get(15, TimeUnit.SECONDS), 404, "RESOURCE_UNAVAILABLE")
                    assertEquals(0, count("app.hidden_story", "actor_id", f.actor))
                    assertEquals(0, count("app.command_receipt", "operation_id", op))
                } finally {
                    guard.rollback()
                }
            }
        } finally {
            pool.shutdownNow()
            assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS))
        }
    }

    /** 같은 로그인 수명의 활성 scope끼리도 다른 수명에 속한 특정 숨김을 취소하지 못한다. */
    @Test
    fun fUndoRequiresTheCurrentHideScope() {
        val f = hiddenFixture()
        val otherScope = UUID.randomUUID()
        body(call(f.subject, scopePath(otherScope), scopeInput(0, "active")))
        val firstHide = UUID.randomUUID()
        val firstInput = hiddenInput(f.scope, 0, true, firstHide)
        body(call(f.subject, hiddenPath(f.story), firstInput))
        val before = sql.queryForList("SELECT * FROM app.hidden_story WHERE actor_id=?", f.actor)
        val wrongUndo = UUID.randomUUID()
        error(call(f.subject, hiddenPath(f.story), hiddenInput(otherScope, 1, false, wrongUndo, firstHide)), 409, "UNDO_INVALIDATED")
        assertEquals(before, sql.queryForList("SELECT * FROM app.hidden_story WHERE actor_id=?", f.actor))
        assertEquals(0, count("app.command_receipt", "operation_id", wrongUndo))
        val nextHide = UUID.randomUUID()
        body(call(f.subject, hiddenPath(f.story), hiddenInput(otherScope, 1, true, nextHide)))
        val wrongScope = UUID.randomUUID()
        error(call(f.subject, hiddenPath(f.story), hiddenInput(f.scope, 2, false, wrongScope, nextHide)), 409, "UNDO_INVALIDATED")
        assertEquals(0, count("app.command_receipt", "operation_id", wrongScope))
        body(call(f.subject, scopePath(f.scope), scopeInput(1, "ended")))
        val current = body(call(f.subject, hiddenPath(f.story), firstInput))["current"]["value"]
        assertTrue(current["active"].asBoolean())
        assertEquals(otherScope.toString(), current["scopeId"].asText())
        assertEquals(nextHide.toString(), current["hideOperationId"].asText())
        assertEquals(2, current["version"].asInt())
        val undone = body(call(f.subject, hiddenPath(f.story), hiddenInput(otherScope, 2, false, hideOperation = nextHide)))["current"]["value"]
        assertFalse(undone["active"].asBoolean())
        assertEquals(3, undone["version"].asInt())
        assertTrue(undone["scopeId"].isNull)
        assertTrue(undone["hideOperationId"].isNull)
    }

    /** 실제 편성된 작가와 발행물 추천은 글 숨김·Undo·수명 종료로 함께 제거되지 않는다. */
    @Test
    fun fHiddenStoryPreservesPopulatedIdentityRecommendations() {
        val f = hiddenFixture()
        val publication = UUID.randomUUID()
        sql.update("INSERT INTO app.publication(id,name) VALUES(?,?)", publication, "숨김과 독립인 발행물")
        sql.update("UPDATE app.story SET publication_id=? WHERE id=?", publication, f.story)
        val contexts = listOf("explore", "onboarding", "refine")
        val placements = mutableListOf<UUID>()
        try {
            for (context in contexts) {
                for ((position, target) in listOf("writer" to f.author, "publication" to publication).withIndex()) {
                    val id = UUID.randomUUID()
                    placements.add(id)
                    sql.update("INSERT INTO app.discovery_placement(id,context_kind,slot,target_kind,writer_id,publication_id,position) VALUES(?,'global',?,?,?,?,?)", id, if (context == "explore") "explore_suggestions" else context, target.first, if (target.first == "writer") target.second else null, if (target.first == "publication") target.second else null, position)
                }
            }
            val before = contexts.associateWith { body(call(f.subject, "/v1/recommendations?context=$it")) }
            for (page in before.values) {
                assertEquals(2, page["total"].asInt())
                assertEquals(listOf(f.author.toString(), publication.toString()), page["items"].map { it["target"]["id"].asText() })
            }
            val hide = UUID.randomUUID()
            body(call(f.subject, hiddenPath(f.story), hiddenInput(f.scope, 0, true, hide)))
            assertEquals(before, contexts.associateWith { body(call(f.subject, "/v1/recommendations?context=$it")) })
            body(call(f.subject, hiddenPath(f.story), hiddenInput(f.scope, 1, false, hideOperation = hide)))
            assertEquals(before, contexts.associateWith { body(call(f.subject, "/v1/recommendations?context=$it")) })
            body(call(f.subject, hiddenPath(f.story), hiddenInput(f.scope, 2, true)))
            body(call(f.subject, scopePath(f.scope), scopeInput(1, "ended")))
            assertEquals(before, contexts.associateWith { body(call(f.subject, "/v1/recommendations?context=$it")) })
        } finally {
            for (id in placements) sql.update("DELETE FROM app.discovery_placement WHERE id=?", id)
        }
    }

    /** actor·작성자·scope는 서로 다른 합성 식별자로 준비한다. */
    private data class HiddenFixture(val subject: UUID, val actor: UUID, val author: UUID, val story: UUID, val scope: UUID)

    /** 제품 bootstrap과 scope 시작을 실제 호출하고 글 원본만 시험 DB에 준비한다. */
    private fun hiddenFixture(): HiddenFixture {
        val subject = authUser()
        val actor = UUID.fromString(bootstrap(subject)["userId"].asText())
        val writer = authUser()
        val author = UUID.fromString(bootstrap(writer)["userId"].asText())
        val scope = UUID.randomUUID()
        body(call(subject, scopePath(scope), scopeInput(0, "active")))
        return HiddenFixture(subject, actor, author, story(author), scope)
    }

    /** 숨김 명령의 대상 경로만 만든다. */
    private fun hiddenPath(story: UUID): String = "/v1/me/hidden-stories/$story"

    /** 생략과 특정 숨김 명령을 구별하여 실제 JSON을 작성한다. */
    private fun hiddenInput(scope: UUID, version: Long, hidden: Boolean, operation: UUID = UUID.randomUUID(), hideOperation: UUID? = null): String = mapper.writeValueAsString(linkedMapOf<String, Any>("operationId" to operation.toString(), "expectedVersion" to version, "hidden" to hidden, "scopeId" to scope.toString()).apply { if (hideOperation != null) put("hideOperationId", hideOperation.toString()) })

    /** scope 경로에 임의 query나 다른 명령 형식을 더하지 않는다. */
    private fun scopePath(id: UUID): String = "/v1/me/library-scopes/$id"

    /** 성공 재전송에 같은 입력을 사용할 수 있도록 명령 ID를 고정 가능하게 한다. */
    private fun scopeInput(version: Long, state: String, op: UUID = UUID.randomUUID()): String = """{"operationId":"$op","expectedVersion":$version,"state":"$state"}"""

    /** 동일 격리 DB에 서버 표시 설정만 바꾸어 제품 HTTP 분기를 시험한다. */
    private fun launch(welcome: Boolean = true, membership: Boolean = true) {
        val properties = db.runtimeProperties()
        context = SpringApplicationBuilder(HiddenStoryTestApplication::class.java).profiles("test").properties(
            mapOf(
                "app.onboarding.show-welcome" to welcome.toString(), "app.onboarding.show-membership" to membership.toString(), "server.port" to "0", "server.address" to "127.0.0.1", "spring.main.banner-mode" to "off",
                "app.database.url" to properties.url, "app.database.username" to properties.username, "app.database.password" to properties.password,
                "app.auth.issuer" to issuer, "app.auth.jwks" to "$issuer/keys", "app.auth.audience" to "authenticated", "app.auth.algorithms" to "RS256",
                "app.pagination.signing-key" to java.util.Base64.getEncoder().encodeToString(java.security.SecureRandom().generateSeed(32)),
                "app.auth.read-timeout-millis" to "1000", "app.auth-user.publishable-key" to "sb_publishable_synthetic",
            ),
        ).run("--server.port=0", "--server.address=127.0.0.1") as ServletWebServerApplicationContext
        port = context.webServer.port
        val protocol = (context.webServer as org.springframework.boot.web.embedded.tomcat.TomcatWebServer).tomcat.connector.protocolHandler as org.apache.coyote.AbstractProtocol<*>
        assertEquals("127.0.0.1", protocol.address.hostAddress)
        assertEquals(port, protocol.localPort)
        assertEquals("0", context.environment.getProperty("server.port"))
        assertEquals("127.0.0.1", context.environment.getProperty("server.address"))
        println("Hidden story fixture endpoints: Spring=127.0.0.1:$port Auth/JWKS=127.0.0.1:${authServer.address.port}")
    }

    /** 실제 HTTP 표본 전체를 기존 OpenAPI와 검사하고 의도적 반례도 거절되는지 확인한다. */
    private fun verifyOpenApi() {
        val process = ProcessBuilder("node", "validation/hidden-story-contract.cjs").directory(java.io.File(System.getProperty("project.root"))).redirectErrorStream(true).start()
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
    private fun token(subject: UUID, kind: String = "valid", session: UUID = sessions.computeIfAbsent(subject) { UUID.randomUUID() }): String {
        val claims = JWTClaimsSet.Builder().subject(subject.toString()).issuer(issuer).audience("authenticated").expirationTime(Date.from(Instant.now().plusSeconds(180))).claim(
            "session_id",
            if (kind == "missingSession") {
                null
            } else if (kind == "badSession") {
                "bad"
            } else {
                session.toString()
            },
        ).claim("role", if (kind == "service") "service_role" else "authenticated").claim("is_anonymous", kind == "anonymous").claim("email", "stale@example.test").build()
        val signed = SignedJWT(JWSHeader.Builder(JWSAlgorithm.RS256).keyID(key.keyID).build(), claims)
        signed.sign(RSASSASigner(key))
        return signed.serialize()
    }

    /** 제품 URL에 실제 HTTP 요청을 보내고 인증 정보는 요청 객체 수명에만 둔다. */
    private fun call(subject: UUID, path: String, input: String? = null, signed: String = token(subject)): HttpResponse<String> {
        val request = HttpRequest.newBuilder(URI("http://127.0.0.1:$port$path")).timeout(java.time.Duration.ofSeconds(15))
        if (signed.isNotEmpty()) request.header("Authorization", "Bearer $signed")
        if (input == null) request.GET() else request.header("Content-Type", "application/json").method(if (path.endsWith("/transitions")) "POST" else "PUT", HttpRequest.BodyPublishers.ofString(input))
        val response = client.send(request.build(), HttpResponse.BodyHandlers.ofString())
        observations.add(
            mapOf(
                "path" to when {
                    path.startsWith("/v1/me/library-scopes/") -> "/v1/me/library-scopes/{scopeId}"
                    path.startsWith("/v1/me/hidden-stories/") -> "/v1/me/hidden-stories/{storyId}"
                    path.startsWith("/v1/me/follows/") -> "/v1/me/follows/{kind}/{targetId}"
                    path.startsWith("/v1/me/writer-email-subscriptions/") -> "/v1/me/writer-email-subscriptions/{writerId}"
                    path.startsWith("/v1/me/mutes/") -> "/v1/me/mutes/{kind}/{targetId}"
                    path.startsWith("/v1/me/blocks/") -> "/v1/me/blocks/{writerId}"
                    else -> path.substringBefore('?')
                },
                "method" to if (input == null) {
                    "get"
                } else if (path.endsWith("/transitions")) {
                    "post"
                } else {
                    "put"
                },
                "status" to response.statusCode(),
                "request" to input?.let { runCatching { mapper.readTree(it) }.getOrNull() },
                "response" to mapper.readTree(response.body()),
            ),
        )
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

/** 실제 업무 모듈만 스캔하여 시험 fixture가 제품 경로로 등록되지 않게 한다. */
@SpringBootConfiguration
@EnableAutoConfiguration
@org.springframework.context.annotation.Import(
    com.kostolany.server.discovery.api.DiscoveryController::class,
    com.kostolany.server.discovery.api.DiscoveryEndpoints::class,
    com.kostolany.server.discovery.application.DiscoveryQueries::class,
)
@ComponentScan("com.kostolany.server.content", "com.kostolany.server.account", "com.kostolany.server.assets", "com.kostolany.server.library", "com.kostolany.server.shared", "com.kostolany.server.catalog", "com.kostolany.server.community", "com.kostolany.server.onboarding")
@ConfigurationPropertiesScan("com.kostolany.server.account", "com.kostolany.server.shared", "com.kostolany.server.onboarding")
class HiddenStoryTestApplication
