package com.kostolany.relationship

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
class RelationshipApiIntegrationTest {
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

    /** 일반 목록과 명시 대상의 무행·비활성 표식·입력 순서·종류 격리를 확인한다. */
    @Test
    fun aAllKindsAndExplicitStates() {
        val subject = authUser()
        val actor = UUID.fromString(bootstrap(subject)["userId"].asText())
        val writer = UUID.fromString(bootstrap(authUser())["userId"].asText())
        val absent = UUID.randomUUID()
        sql.update("INSERT INTO app.publication(id,name,active) VALUES(?,?,false)", writer, "비활성 발행물")
        sql.update("INSERT INTO app.mute(id,actor_id,target_kind,writer_id,active,version) VALUES(?,?,'writer',?,false,3)", UUID.randomUUID(), actor, writer)
        sql.update("INSERT INTO app.mute(id,actor_id,target_kind,publication_id,active) VALUES(?,?,'publication',?,true)", UUID.randomUUID(), actor, writer)
        for (kind in listOf("mutes", "blocks", "hiddenStories")) {
            val result = body(call(subject, "/v1/me/moderation-preferences?kind=$kind"))
            assertEquals(if (kind == "mutes") 1 else 0, result["total"].asInt())
            assertTrue(result["complete"].asBoolean())
            assertTrue(result["nextCursor"].isNull)
        }
        val explicit = body(call(subject, "/v1/me/moderation-preferences?kind=mutes&targetKind=writer&targetIds=$absent,$writer&limit=1"))
        assertEquals(listOf(absent.toString(), writer.toString()), explicit["items"].map { it["target"]["id"].asText() })
        assertEquals(listOf(0L, 3L), explicit["items"].map { it["version"].asLong() })
        assertTrue(explicit["items"].all { !it["active"].asBoolean() && it["scopeId"].isNull && it["hideOperationId"].isNull })
        val hundred = (1..100).map { UUID.randomUUID() }
        assertEquals(100, body(call(subject, "/v1/me/moderation-preferences?kind=hiddenStories&targetKind=story&targetIds=${hundred.joinToString(",")}&limit=1"))["items"].size())
        val other = authUser()
        bootstrap(other)
        assertEquals(0, body(call(other, "/v1/me/moderation-preferences?kind=mutes"))["total"].asInt())
    }

    /** 카탈로그 배치와 관리 상태를 분리하고 현재 표시·정렬 변경으로 과거 페이지를 거절한다. */
    @Test
    fun aCatalogAndUpdatedOrderAreBoundToPages() {
        val subject = authUser()
        val actor = UUID.fromString(bootstrap(subject)["userId"].asText())
        val writers = (1..3).map { UUID.fromString(bootstrap(authUser())["userId"].asText()) }
        for (id in writers) sql.update("INSERT INTO app.mute(id,actor_id,target_kind,writer_id,active) VALUES(?,?,'writer',?,true)", UUID.randomUUID(), actor, id)
        val placements = listOf(UUID.randomUUID(), UUID.randomUUID())
        try {
            for (i in 0..1) sql.update("INSERT INTO app.discovery_placement(id,context_kind,slot,target_kind,writer_id,position) VALUES(?,'global','catalog','writer',?,?)", placements[i], writers[i], i)
            val first = body(call(subject, "/v1/me/moderation-preferences?kind=mutes&limit=1"))
            assertEquals(writers[0].toString(), first["items"][0]["target"]["id"].asText())
            assertFalse(first["complete"].asBoolean())
            val cursor = first["nextCursor"].asText()
            val second = body(call(subject, "/v1/me/moderation-preferences?kind=mutes&limit=1&cursor=$cursor"))
            assertEquals(writers[1].toString(), second["items"][0]["target"]["id"].asText())
            assertTrue(body(call(subject, "/v1/me/moderation-preferences?kind=mutes&limit=1&cursor=${second["nextCursor"].asText()}"))["complete"].asBoolean())
            error(call(subject, "/v1/me/moderation-preferences?kind=blocks&limit=1&cursor=$cursor"), 400, "INVALID_CURSOR")
            error(call(subject, "/v1/me/moderation-preferences?kind=mutes&limit=2&cursor=$cursor"), 400, "INVALID_CURSOR")
            error(call(subject, "/v1/me/moderation-preferences?kind=mutes&limit=1&cursor=${cursor}x"), 400, "INVALID_CURSOR")
            sql.update("UPDATE app.profile SET name='변경 표시',version=version+1 WHERE user_id=?", writers[0])
            error(call(subject, "/v1/me/moderation-preferences?kind=mutes&limit=1&cursor=$cursor"), 409, "COLLECTION_CHANGED")
            val refreshed = body(call(subject, "/v1/me/moderation-preferences?kind=mutes&limit=1"))["nextCursor"].asText()
            sql.update("UPDATE app.discovery_placement SET position=9,version=version+1 WHERE id=?", placements[0])
            error(call(subject, "/v1/me/moderation-preferences?kind=mutes&limit=1&cursor=$refreshed"), 409, "COLLECTION_CHANGED")
        } finally {
            sql.update("DELETE FROM app.discovery_placement WHERE id=ANY(?::uuid[])", placements.joinToString(",", "{", "}"))
        }
        for (id in writers) sql.update("INSERT INTO app.block(actor_id,writer_id,active,updated_at) VALUES(?,?,true,'2026-01-01Z')", actor, id)
        assertEquals(writers.sortedBy { it.toString() }.map { it.toString() }, body(call(subject, "/v1/me/moderation-preferences?kind=blocks"))["items"].map { it["target"]["id"].asText() })
    }

    /** 숨김은 종료된 scope 뒤에도 유지되고 조회가 원본·scope·명령을 변경하지 않는다. */
    @Test
    fun aHiddenStoriesKeepEndedScopeAndOwnership() {
        val subject = authUser()
        val actor = UUID.fromString(bootstrap(subject)["userId"].asText())
        val story = UUID.randomUUID()
        val revision = UUID.randomUUID()
        val scope = UUID.randomUUID()
        val operation = UUID.randomUUID()
        db.admin().use { connection ->
            connection.autoCommit = false
            connection.createStatement().use {
                it.execute("INSERT INTO app.story(id,author_id,current_revision_id,kind) VALUES('$story','$actor','$revision','reference')")
                it.execute("INSERT INTO app.published_revision(id,story_id,kind,title,payload,content_hash,reading_minutes) VALUES('$revision','$story','reference','합성 글','{}',decode(repeat('00',32),'hex'),1)")
            }
            connection.commit()
        }
        sql.update("INSERT INTO app.library_undo_scope(id,actor_id,auth_session_id,state,ended_at) VALUES(?,?,?,'ended',CURRENT_TIMESTAMP)", scope, actor, UUID.randomUUID())
        sql.update("INSERT INTO app.hidden_story(actor_id,story_id,active,hide_operation_id,scope_id) VALUES(?,?,true,?,?)", actor, story, operation, scope)
        val before = sql.queryForList("SELECT * FROM app.hidden_story WHERE actor_id=?", actor)
        val result = body(call(subject, "/v1/me/moderation-preferences?kind=hiddenStories"))["items"].single()
        assertEquals(story.toString(), result["target"]["id"].asText())
        assertEquals(scope.toString(), result["scopeId"].asText())
        assertEquals(operation.toString(), result["hideOperationId"].asText())
        assertTrue(result["active"].asBoolean())
        val other = authUser()
        bootstrap(other)
        val empty = body(call(other, "/v1/me/moderation-preferences?kind=hiddenStories&targetKind=story&targetIds=$story"))["items"].single()
        assertEquals(0, empty["version"].asInt())
        assertTrue(empty["scopeId"].isNull)
        assertEquals(before, sql.queryForList("SELECT * FROM app.hidden_story WHERE actor_id=?", actor))
        assertEquals("ended", sql.queryForObject("SELECT state FROM app.library_undo_scope WHERE id=?", String::class.java, scope))
    }

    /** 잘못된 종류 조합·인증·권한 주입을 HTTP 경계에서 거절한다. */
    @Test
    fun aReadInputAndAuthenticationFailures() {
        val subject = authUser()
        error(call(subject, "/v1/me/moderation-preferences?kind=mutes"), 409, "ACCOUNT_NOT_INITIALIZED")
        bootstrap(subject)
        val id = UUID.randomUUID()
        for (query in listOf("", "kind=mutes&kind=blocks", "kind=null", "kind=blocks&targetKind=publication&targetIds=$id", "kind=mutes&targetKind=story&targetIds=$id", "kind=hiddenStories&targetKind=writer&targetIds=$id", "kind=mutes&targetKind=writer", "kind=mutes&targetIds=$id", "kind=mutes&targetKind=writer&targetIds=$id,$id", "kind=mutes&targetKind=writer&targetIds=$id&cursor=x", "kind=mutes&targetKind=writer&targetIds=", "kind=mutes&actor=$id", "kind=mutes&limit=101")) error(call(subject, "/v1/me/moderation-preferences?$query"), 400, "VALIDATION_FAILED")
        error(call(subject, "/v1/me/moderation-preferences?kind=mutes", signed = "invalid"), 401, "AUTH_INVALID")
        error(call(subject, "/v1/me/moderation-preferences?kind=mutes", signed = ""), 401, "AUTH_REQUIRED")
    }

    /** 이메일 선택은 Follow와 같은 버전이며 해제·재팔로우·과거 성공을 구분한다. */
    @Test
    fun bEmailSharesFollowVersionAndReplay() {
        val subject = authUser()
        val actor = UUID.fromString(bootstrap(subject)["userId"].asText())
        val writer = UUID.fromString(bootstrap(authUser())["userId"].asText())
        val path = "/v1/me/writer-email-subscriptions/$writer"
        for (enabled in listOf(true, false)) error(call(subject, path, emailInput(0, enabled)), 409, "FOLLOW_REQUIRED")
        body(call(subject, "/v1/me/follows/writer/$writer", followInput(0, true)))
        val before = sql.queryForMap("SELECT followed_at FROM app.follow WHERE actor_id=? AND writer_id=?", actor, writer)
        val op = UUID.randomUUID()
        val input = emailInput(1, true, op)
        val on = body(call(subject, path, input))
        assertEquals(2, on["appliedVersion"].asInt())
        assertTrue(on["current"]["value"]["emailEnabled"].asBoolean())
        val time = sql.queryForMap("SELECT updated_at,followed_at FROM app.follow WHERE actor_id=? AND writer_id=?", actor, writer)
        body(call(subject, path, emailInput(2, true)))
        assertEquals(time, sql.queryForMap("SELECT updated_at,followed_at FROM app.follow WHERE actor_id=? AND writer_id=?", actor, writer))
        assertTrue(body(call(subject, "/v1/me/follows/writer/$writer", followInput(3, true)))["current"]["value"]["emailEnabled"].asBoolean())
        body(call(subject, "/v1/me/follows/writer/$writer", followInput(4, false)))
        val replay = body(call(subject, path, input))
        assertTrue(replay["replayed"].asBoolean())
        assertEquals(2, replay["appliedVersion"].asInt())
        assertEquals(5, replay["current"]["value"]["version"].asInt())
        assertFalse(replay["current"]["value"]["emailEnabled"].asBoolean())
        error(call(subject, path, emailInput(1, false, op)), 409, "OPERATION_CONFLICT")
        error(call(subject, path, emailInput(5, false)), 409, "FOLLOW_REQUIRED")
        assertFalse(body(call(subject, "/v1/me/follows/writer/$writer", followInput(5, true)))["current"]["value"]["emailEnabled"].asBoolean())
        assertTrue(before["followed_at"] != null)
    }

    /** 승인 상한·입력·차단과 다른 계정의 명령을 분리하고 실패 뒤 원본을 보존한다. */
    @Test
    fun bEmailBoundsAndIsolation() {
        val subject = authUser()
        val actor = UUID.fromString(bootstrap(subject)["userId"].asText())
        val writer = UUID.fromString(bootstrap(authUser())["userId"].asText())
        val path = "/v1/me/writer-email-subscriptions/$writer"
        body(call(subject, "/v1/me/follows/writer/$writer", followInput(0, true)))
        val op = UUID.randomUUID()
        for (input in listOf("{}", "{\"operationId\":\"$op\",\"expectedRelationshipVersion\":1}", "{\"operationId\":\"$op\",\"expectedRelationshipVersion\":1,\"enabled\":null}", "{\"operationId\":\"$op\",\"expectedRelationshipVersion\":1,\"enabled\":true,\"actor\":\"$actor\"}", "{\"operationId\":\"$op\",\"expectedRelationshipVersion\":1,\"enabled\":true,\"enabled\":false}", emailInput(-1, true), emailInput(9007199254740992L, true))) error(call(subject, path, input), 400, "VALIDATION_FAILED")
        error(call(subject, path, emailInput(0, true)), 409, "VERSION_CONFLICT")
        sql.update("INSERT INTO app.block(actor_id,writer_id,active) VALUES(?,?,true)", actor, writer)
        error(call(subject, path, emailInput(1, true)), 404, "RESOURCE_UNAVAILABLE")
        sql.update("UPDATE app.block SET active=false WHERE actor_id=? AND writer_id=?", actor, writer)
        sql.update("UPDATE app.follow SET version=9007199254740990 WHERE actor_id=? AND writer_id=?", actor, writer)
        val last = emailInput(9007199254740990L, true, op)
        assertEquals(9007199254740991L, body(call(subject, path, last))["appliedVersion"].asLong())
        error(call(subject, path, emailInput(9007199254740991L, false)), 409, "VERSION_EXHAUSTED")
        sql.update("UPDATE app.block SET active=true WHERE actor_id=? AND writer_id=?", actor, writer)
        assertTrue(body(call(subject, path, last))["replayed"].asBoolean())
        val other = authUser()
        bootstrap(other)
        body(call(other, "/v1/me/follows/writer/$writer", followInput(0, true)))
        assertFalse(body(call(other, path, emailInput(1, false, op)))["replayed"].asBoolean())
    }

    /** 영수증 쓰기 실패가 먼저 바뀐 이메일과 버전을 모두 되돌린다. */
    @Test
    fun bEmailReceiptFailureRollsBack() {
        val subject = authUser()
        val actor = UUID.fromString(bootstrap(subject)["userId"].asText())
        val writer = UUID.fromString(bootstrap(authUser())["userId"].asText())
        body(call(subject, "/v1/me/follows/writer/$writer", followInput(0, true)))
        val before = sql.queryForList("SELECT * FROM app.follow WHERE actor_id=?", actor)
        val op = UUID.randomUUID()
        admin("ALTER TABLE app.command_receipt ADD CONSTRAINT relationship_receipt_failure CHECK (operation_id<>'$op')")
        val input = emailInput(1, true, op)
        try {
            error(call(subject, "/v1/me/writer-email-subscriptions/$writer", input), 500, "INTERNAL_ERROR")
            assertEquals(before, sql.queryForList("SELECT * FROM app.follow WHERE actor_id=?", actor))
            assertEquals(0, count("app.command_receipt", "operation_id", op))
        } finally {
            admin("ALTER TABLE app.command_receipt DROP CONSTRAINT relationship_receipt_failure")
        }
        assertEquals(2, body(call(subject, "/v1/me/writer-email-subscriptions/$writer", input))["appliedVersion"].asInt())
    }

    /** 이메일 중복과 해제 경합은 실제 두 DB 연결의 actor 잠금 뒤 확정된다. */
    @Test
    fun bEmailDuplicateAndUnfollowOverlap() {
        val subject = authUser()
        val actor = UUID.fromString(bootstrap(subject)["userId"].asText())
        val writer = UUID.fromString(bootstrap(authUser())["userId"].asText())
        body(call(subject, "/v1/me/follows/writer/$writer", followInput(0, true)))
        val input = emailInput(1, true)
        val result = concurrentLocked(actor) { body(call(subject, "/v1/me/writer-email-subscriptions/$writer", input)) }
        assertEquals(listOf(false, true), result.map { it["replayed"].asBoolean() }.sorted())
        val order = java.util.concurrent.atomic.AtomicInteger()
        val race = concurrentLocked(actor) {
            if (order.getAndIncrement() == 0) call(subject, "/v1/me/follows/writer/$writer", followInput(2, false)) else call(subject, "/v1/me/writer-email-subscriptions/$writer", emailInput(2, false))
        }
        assertEquals(listOf(200, 409), race.map { it.statusCode() }.sorted())
        val current = sql.queryForMap("SELECT active,writer_email_enabled,version FROM app.follow WHERE actor_id=? AND writer_id=?", actor, writer)
        assertEquals(3L, current["version"])
        assertFalse(current["writer_email_enabled"] as Boolean)
    }

    /** 음소거는 종류별 원본을 구분하며 Follow·이메일·다른 계정 자료를 보존한다. */
    @Test
    fun cMuteTypedTargetsPreserveFollowingAndRecommendation() {
        val subject = authUser()
        val actor = UUID.fromString(bootstrap(subject)["userId"].asText())
        val writer = UUID.fromString(bootstrap(authUser())["userId"].asText())
        sql.update("INSERT INTO app.publication(id,name) VALUES(?,?)", writer, "같은 ID 발행물")
        body(call(subject, "/v1/me/follows/writer/$writer", followInput(0, true)))
        body(call(subject, "/v1/me/writer-email-subscriptions/$writer", emailInput(1, true)))
        val follows = sql.queryForList("SELECT * FROM app.follow WHERE actor_id=?", actor)
        val placement = UUID.randomUUID()
        sql.update("INSERT INTO app.discovery_placement(id,context_kind,slot,target_kind,writer_id,position) VALUES(?,'global','refine','writer',?,0)", placement, writer)
        try {
            for (kind in listOf("writer", "publication")) {
                val path = "/v1/me/mutes/$kind/$writer"
                val input = stateInput(0, "muted", true)
                val first = body(call(subject, path, input))
                assertEquals(kind, first["current"]["value"]["target"]["kind"].asText())
                assertEquals(1, first["appliedVersion"].asInt())
                val before = sql.queryForObject("SELECT updated_at FROM app.mute WHERE actor_id=? AND target_kind=?", java.sql.Timestamp::class.java, actor, kind)
                body(call(subject, path, stateInput(1, "muted", true)))
                assertEquals(before, sql.queryForObject("SELECT updated_at FROM app.mute WHERE actor_id=? AND target_kind=?", java.sql.Timestamp::class.java, actor, kind))
                body(call(subject, path, stateInput(2, "muted", false)))
                val replay = body(call(subject, path, input))
                assertEquals(1, replay["appliedVersion"].asInt())
                assertEquals(3, replay["current"]["value"]["version"].asInt())
                assertFalse(replay["current"]["value"]["active"].asBoolean())
            }
            body(call(subject, "/v1/me/mutes/writer/$actor", stateInput(0, "muted", true)))
            body(call(subject, "/v1/me/mutes/writer/$writer", stateInput(3, "muted", true)))
            assertEquals(0, body(call(subject, "/v1/recommendations?context=refine"))["total"].asInt())
            assertEquals(1, body(call(subject, "/v1/me/follows"))["total"].asInt())
            assertEquals(follows, sql.queryForList("SELECT * FROM app.follow WHERE actor_id=?", actor))
            assertEquals(1, body(call(subject, "/v1/recommendations?context=refine", signed = ""))["total"].asInt())
            body(call(subject, "/v1/me/mutes/writer/$writer", stateInput(4, "muted", false)))
            assertEquals(1, body(call(subject, "/v1/recommendations?context=refine"))["total"].asInt())
        } finally {
            sql.update("DELETE FROM app.discovery_placement WHERE id=?", placement)
        }
    }

    /** 비활성 Publication도 해제할 수 있고 과거 성공은 미가용 union으로 구분한다. */
    @Test
    fun cMuteInactiveAndVersionBounds() {
        val subject = authUser()
        val actor = UUID.fromString(bootstrap(subject)["userId"].asText())
        val publication = UUID.randomUUID()
        sql.update("INSERT INTO app.publication(id,name) VALUES(?,?)", publication, "음소거 발행물")
        val path = "/v1/me/mutes/publication/$publication"
        val op = UUID.randomUUID()
        val original = stateInput(0, "muted", true, op)
        body(call(subject, path, original))
        error(call(subject, path, stateInput(0, "muted", false, op)), 409, "OPERATION_CONFLICT")
        error(call(subject, path, stateInput(0, "muted", true)), 409, "VERSION_CONFLICT")
        sql.update("UPDATE app.publication SET active=false,version=version+1 WHERE id=?", publication)
        assertEquals(1, body(call(subject, "/v1/me/moderation-preferences?kind=mutes"))["total"].asInt())
        error(call(subject, path, stateInput(1, "muted", true)), 404, "RESOURCE_UNAVAILABLE")
        body(call(subject, path, stateInput(1, "muted", false)))
        assertEquals("unavailable", body(call(subject, path, original))["current"]["status"].asText())
        sql.update("UPDATE app.mute SET version=9007199254740990 WHERE actor_id=?", actor)
        val last = stateInput(9007199254740990L, "muted", false)
        assertEquals(9007199254740991L, body(call(subject, path, last))["appliedVersion"].asLong())
        error(call(subject, path, stateInput(9007199254740991L, "muted", false)), 409, "VERSION_EXHAUSTED")
        assertTrue(body(call(subject, path, last))["replayed"].asBoolean())
        for (kind in listOf("topic", "story")) error(call(subject, "/v1/me/mutes/$kind/$publication", stateInput(0, "muted", true)), 400, "VALIDATION_FAILED")
    }

    /** 첫 음소거의 같은 명령 경합은 한 행만 만들고 영수증 실패는 원본을 남기지 않는다. */
    @Test
    fun cMuteCreationAndReceiptRollback() {
        val subject = authUser()
        val actor = UUID.fromString(bootstrap(subject)["userId"].asText())
        val writer = UUID.fromString(bootstrap(authUser())["userId"].asText())
        val path = "/v1/me/mutes/writer/$writer"
        val op = UUID.randomUUID()
        val input = stateInput(0, "muted", true, op)
        admin("ALTER TABLE app.command_receipt ADD CONSTRAINT relationship_receipt_failure CHECK (operation_id<>'$op')")
        try {
            error(call(subject, path, input), 500, "INTERNAL_ERROR")
            assertEquals(0, count("app.mute", "actor_id", actor))
        } finally {
            admin("ALTER TABLE app.command_receipt DROP CONSTRAINT relationship_receipt_failure")
        }
        val results = concurrentLocked(actor) { body(call(subject, path, input)) }
        assertEquals(listOf(false, true), results.map { it["replayed"].asBoolean() }.sorted())
        assertEquals(1, count("app.mute", "actor_id", actor))
        assertEquals(1, count("app.command_receipt", "operation_id", op))
    }

    /** 차단은 기존 관계를 보존하고 해제 뒤에도 별도 음소거를 우회하지 않는다. */
    @Test
    fun dBlockPreservesEmailAndManagementAccess() {
        val subject = authUser()
        val actor = UUID.fromString(bootstrap(subject)["userId"].asText())
        val writer = UUID.fromString(bootstrap(authUser())["userId"].asText())
        val path = "/v1/me/blocks/$writer"
        body(call(subject, "/v1/me/follows/writer/$writer", followInput(0, true)))
        val email = emailInput(1, true)
        body(call(subject, "/v1/me/writer-email-subscriptions/$writer", email))
        val follow = sql.queryForList("SELECT * FROM app.follow WHERE actor_id=?", actor)
        val profile = sql.queryForList("SELECT to_jsonb(p)::text AS data FROM app.profile p WHERE user_id=?", actor)
        val lists = sql.queryForList("SELECT to_jsonb(s)::text AS data FROM app.story_list s WHERE owner_user_id=? ORDER BY id", actor)
        val block = stateInput(0, "blocked", true)
        body(call(subject, path, block))
        assertEquals(follow, sql.queryForList("SELECT * FROM app.follow WHERE actor_id=?", actor))
        assertEquals(1, body(call(subject, "/v1/me/follows"))["total"].asInt())
        assertEquals(1, body(call(subject, "/v1/me/moderation-preferences?kind=blocks"))["total"].asInt())
        error(call(subject, "/v1/me/follows/writer/$writer", followInput(2, true)), 404, "RESOURCE_UNAVAILABLE")
        error(call(subject, "/v1/me/writer-email-subscriptions/$writer", emailInput(2, false)), 404, "RESOURCE_UNAVAILABLE")
        assertTrue(body(call(subject, "/v1/me/writer-email-subscriptions/$writer", email))["replayed"].asBoolean())
        body(call(subject, "/v1/me/follows/writer/$writer", followInput(2, false)))
        val unchangedAt = sql.queryForObject("SELECT updated_at FROM app.block WHERE actor_id=?", java.sql.Timestamp::class.java, actor)
        body(call(subject, path, stateInput(1, "blocked", true)))
        assertEquals(unchangedAt, sql.queryForObject("SELECT updated_at FROM app.block WHERE actor_id=?", java.sql.Timestamp::class.java, actor))
        body(call(subject, path, stateInput(2, "blocked", false)))
        val replay = body(call(subject, path, block))
        assertTrue(replay["replayed"].asBoolean())
        assertFalse(replay["current"]["value"]["active"].asBoolean())
        assertEquals(3, replay["current"]["value"]["version"].asInt())
        assertEquals(profile, sql.queryForList("SELECT to_jsonb(p)::text AS data FROM app.profile p WHERE user_id=?", actor))
        assertEquals(lists, sql.queryForList("SELECT to_jsonb(s)::text AS data FROM app.story_list s WHERE owner_user_id=? ORDER BY id", actor))
        error(call(subject, "/v1/me/blocks/$actor", stateInput(0, "blocked", true)), 403, "SELF_BLOCK_NOT_ALLOWED")
        assertEquals(1, count("app.block", "actor_id", actor))
    }

    /** 차단·음소거·해제 뒤 추천은 현재 편성만 조회하고 과거 cursor를 거절한다. */
    @Test
    fun dFiltersAndPagesUseCurrentState() {
        val subject = authUser()
        bootstrap(subject)
        val writers = (1..3).map { UUID.fromString(bootstrap(authUser())["userId"].asText()) }
        val placements = (1..2).map { UUID.randomUUID() }
        try {
            for (i in 0..1) sql.update("INSERT INTO app.discovery_placement(id,context_kind,slot,target_kind,writer_id,position) VALUES(?,'global','refine','writer',?,?)", placements[i], writers[i], i)
            val page = body(call(subject, "/v1/recommendations?context=refine&limit=1"))
            body(call(subject, "/v1/me/blocks/${writers[0]}", stateInput(0, "blocked", true)))
            error(call(subject, "/v1/recommendations?context=refine&limit=1&cursor=${page["nextCursor"].asText()}"), 409, "COLLECTION_CHANGED")
            body(call(subject, "/v1/me/mutes/writer/${writers[0]}", stateInput(0, "muted", true)))
            body(call(subject, "/v1/me/blocks/${writers[0]}", stateInput(1, "blocked", false)))
            assertEquals(1, body(call(subject, "/v1/recommendations?context=refine"))["total"].asInt())
            body(call(subject, "/v1/me/blocks/${writers[0]}", stateInput(2, "blocked", true)))
            body(call(subject, "/v1/me/mutes/writer/${writers[0]}", stateInput(1, "muted", false)))
            assertEquals(1, body(call(subject, "/v1/recommendations?context=refine"))["total"].asInt())
            body(call(subject, "/v1/me/blocks/${writers[0]}", stateInput(3, "blocked", false)))
            assertEquals(2, body(call(subject, "/v1/recommendations?context=refine"))["total"].asInt())
            body(call(subject, "/v1/me/mutes/writer/${writers[2]}", stateInput(0, "muted", false)))
            assertEquals(2, body(call(subject, "/v1/recommendations?context=refine"))["total"].asInt())
        } finally {
            sql.update("DELETE FROM app.discovery_placement WHERE id=ANY(?::uuid[])", placements.joinToString(",", "{", "}"))
        }
    }

    /** 차단과 새 Follow·이메일 변경은 실제 actor 잠금 아래 한 순서로 확정된다. */
    @Test
    fun dBlockInteractionRacesActuallyOverlap() {
        for (interaction in listOf("follow", "email")) {
            val subject = authUser()
            val actor = UUID.fromString(bootstrap(subject)["userId"].asText())
            val writer = UUID.fromString(bootstrap(authUser())["userId"].asText())
            if (interaction == "email") body(call(subject, "/v1/me/follows/writer/$writer", followInput(0, true)))
            val order = java.util.concurrent.atomic.AtomicInteger()
            val responses = concurrentLocked(actor) {
                val index = order.getAndIncrement()
                index to if (index == 0) {
                    call(subject, "/v1/me/blocks/$writer", stateInput(0, "blocked", true))
                } else if (interaction == "email") {
                    call(subject, "/v1/me/writer-email-subscriptions/$writer", emailInput(1, true))
                } else {
                    call(subject, "/v1/me/follows/writer/$writer", followInput(0, true))
                }
            }.toMap()
            body(responses.getValue(0))
            val change = responses.getValue(1)
            assertTrue(change.statusCode() in setOf(200, 404))
            if (change.statusCode() == 404) error(change, 404, "RESOURCE_UNAVAILABLE")
            assertEquals(true, sql.queryForObject("SELECT active FROM app.block WHERE actor_id=? AND writer_id=?", Boolean::class.java, actor, writer))
            val follow = sql.queryForList("SELECT active,writer_email_enabled,version FROM app.follow WHERE actor_id=?", actor)
            if (interaction == "email") {
                assertEquals(change.statusCode() == 200, follow.single()["writer_email_enabled"])
                assertEquals(if (change.statusCode() == 200) 2L else 1L, follow.single()["version"])
            } else {
                assertEquals(if (change.statusCode() == 200) 1 else 0, follow.size)
            }
            error(call(subject, "/v1/me/follows/writer/$writer", followInput(follow.firstOrNull()?.get("version") as? Long ?: 0L, true)), 404, "RESOURCE_UNAVAILABLE")
        }
    }

    /** 차단 첫 저장·다른 본문·상한·영수증 실패는 모두 최소 표식과 원자성을 지킨다. */
    @Test
    fun dBlockReceiptConflictAndBounds() {
        val subject = authUser()
        val actor = UUID.fromString(bootstrap(subject)["userId"].asText())
        val writer = UUID.fromString(bootstrap(authUser())["userId"].asText())
        val path = "/v1/me/blocks/$writer"
        val op = UUID.randomUUID()
        val input = stateInput(0, "blocked", true, op)
        admin("ALTER TABLE app.command_receipt ADD CONSTRAINT relationship_receipt_failure CHECK (operation_id<>'$op')")
        try {
            error(call(subject, path, input), 500, "INTERNAL_ERROR")
            assertEquals(0, count("app.block", "actor_id", actor))
        } finally {
            admin("ALTER TABLE app.command_receipt DROP CONSTRAINT relationship_receipt_failure")
        }
        val results = concurrentLocked(actor) { body(call(subject, path, input)) }
        assertEquals(listOf(false, true), results.map { it["replayed"].asBoolean() }.sorted())
        error(call(subject, path, stateInput(0, "blocked", false, op)), 409, "OPERATION_CONFLICT")
        sql.update("UPDATE app.block SET version=9007199254740990 WHERE actor_id=?", actor)
        val last = stateInput(9007199254740990L, "blocked", false)
        body(call(subject, path, last))
        error(call(subject, path, stateInput(9007199254740991L, "blocked", true)), 409, "VERSION_EXHAUSTED")
        assertTrue(body(call(subject, path, last))["replayed"].asBoolean())
        assertFalse(body(call(subject, path, input))["current"]["value"]["active"].asBoolean())
    }

    /** 네 제품 경로는 공통 인증·입력·본문 크기·오류 헤더를 실제 HTTP에서 적용한다. */
    @Test
    fun eEveryRouteRejectsInvalidAuthenticationAndInput() {
        val subject = authUser()
        val writer = UUID.fromString(bootstrap(authUser())["userId"].asText())
        val routes = listOf("/v1/me/moderation-preferences?kind=mutes" to null, "/v1/me/writer-email-subscriptions/$writer" to emailInput(0, true), "/v1/me/mutes/writer/$writer" to stateInput(0, "muted", true), "/v1/me/blocks/$writer" to stateInput(0, "blocked", true))
        for ((path, input) in routes) error(call(subject, path, input), 409, "ACCOUNT_NOT_INITIALIZED")
        bootstrap(subject)
        for ((path, input) in routes) {
            error(call(subject, path, input, ""), 401, "AUTH_REQUIRED")
            error(call(subject, path, input, "invalid"), 401, "AUTH_INVALID")
            for (kind in listOf("service", "anonymous")) error(call(subject, path, input, token(subject, kind)), 401, "AUTH_INVALID")
            error(call(subject, path + if ('?' in path) "&userId=$subject" else "?userId=$subject", input), 400, "VALIDATION_FAILED")
            if (input != null) {
                for (field in listOf("actor", "role", "userId", "authSubject", "accountKind")) error(call(subject, path, input.dropLast(1) + ",\"$field\":\"injected\"}"), 400, "VALIDATION_FAILED")
                for (bad in listOf("{}", "[]", "{} {}", input.replace(":true", ":null"), input.replace(":true", ":\"true\""), input.replace(":0", ":0.5"), input.replace(":0", ":-1"), input.replace(":0", ":9007199254740992"), input.replace("\"operationId\":", "\"operationId\":null,\"operationId\":"))) error(call(subject, path, bad), 400, "VALIDATION_FAILED")
                error(call(subject, path, "{\"oversized\":\"${"x".repeat(65536)}\"}"), 413, "PAYLOAD_TOO_LARGE")
                val plain = HttpRequest.newBuilder(URI("http://127.0.0.1:$port$path")).header("Authorization", "Bearer ${token(subject)}").header("Content-Type", "text/plain").PUT(HttpRequest.BodyPublishers.ofString(input)).build()
                error(client.send(plain, HttpResponse.BodyHandlers.ofString()), 415, "UNSUPPORTED_MEDIA_TYPE")
            }
        }
        assertEquals(0, count("app.command_receipt", "actor_id", UUID.fromString(body(call(subject, "/v1/me"))["userId"].asText())))
    }

    /** 개인 필터 조회 장애는 빈 성공이나 guest 추천으로 대체되지 않는다. */
    @Test
    fun eReadFailuresAreClosed() {
        val subject = authUser()
        bootstrap(subject)
        for ((kind, table) in listOf("mutes" to "mute", "blocks" to "block", "hiddenStories" to "hidden_story")) {
            admin("REVOKE SELECT ON app.$table FROM foundation_runtime")
            try {
                val response = call(subject, "/v1/me/moderation-preferences?kind=$kind")
                error(response, 503, "WRITE_RETRY_REQUIRED")
                assertEquals("later", mapper.readTree(response.body())["retry"].asText())
                if (kind != "hiddenStories") error(call(subject, "/v1/recommendations"), 503, "FILTER_UNAVAILABLE")
            } finally {
                admin("GRANT SELECT ON app.$table TO foundation_runtime")
            }
        }
    }

    /** 같은 ID는 명령 종류·사용자별로 격리되고 같은 명령의 대상 변경은 충돌한다. */
    @Test
    fun eReceiptScopesAndConflictingPayloads() {
        val subject = authUser()
        val actor = UUID.fromString(bootstrap(subject)["userId"].asText())
        val writer = UUID.fromString(bootstrap(authUser())["userId"].asText())
        val otherWriter = UUID.fromString(bootstrap(authUser())["userId"].asText())
        val op = UUID.randomUUID()
        body(call(subject, "/v1/me/follows/writer/$writer", followInput(0, true, op)))
        body(call(subject, "/v1/me/writer-email-subscriptions/$writer", emailInput(1, true, op)))
        body(call(subject, "/v1/me/mutes/writer/$writer", stateInput(0, "muted", true, op)))
        body(call(subject, "/v1/me/blocks/$writer", stateInput(0, "blocked", true, op)))
        assertEquals(4, count("app.command_receipt", "operation_id", op))
        for ((path, input) in listOf("/v1/me/writer-email-subscriptions/$otherWriter" to emailInput(1, true, op), "/v1/me/mutes/writer/$otherWriter" to stateInput(0, "muted", true, op), "/v1/me/blocks/$otherWriter" to stateInput(0, "blocked", true, op))) error(call(subject, path, input), 409, "OPERATION_CONFLICT")
        val another = authUser()
        bootstrap(another)
        body(call(another, "/v1/me/blocks/$writer", stateInput(0, "blocked", false, op)))
        assertEquals(5, count("app.command_receipt", "operation_id", op))
        body(call(subject, "/v1/me/follows/writer/$otherWriter", followInput(0, true)))
        for ((path, field) in listOf("/v1/me/writer-email-subscriptions/$otherWriter" to "enabled", "/v1/me/mutes/writer/$otherWriter" to "muted", "/v1/me/blocks/$otherWriter" to "blocked")) {
            val conflicting = UUID.randomUUID()
            val sequence = java.util.concurrent.atomic.AtomicInteger()
            val responses = concurrentLocked(actor) {
                val desired = sequence.getAndIncrement() == 0
                call(subject, path, if (field == "enabled") emailInput(1, desired, conflicting) else stateInput(0, field, desired, conflicting))
            }
            assertEquals(listOf(200, 409), responses.map { it.statusCode() }.sorted())
            error(responses.first { it.statusCode() == 409 }, 409, "OPERATION_CONFLICT")
        }
    }

    /** 각 명령의 다른 ID가 같은 기대 버전으로 경쟁하면 하나만 승인된다. */
    @Test
    fun eDifferentCommandsAtSameVersionConflict() {
        for (kind in listOf("email", "mute", "block")) {
            val subject = authUser()
            val actor = UUID.fromString(bootstrap(subject)["userId"].asText())
            val writer = UUID.fromString(bootstrap(authUser())["userId"].asText())
            if (kind == "email") body(call(subject, "/v1/me/follows/writer/$writer", followInput(0, true)))
            val path = when (kind) {
                "email" -> "/v1/me/writer-email-subscriptions/$writer"
                "mute" -> "/v1/me/mutes/writer/$writer"
                else -> "/v1/me/blocks/$writer"
            }
            val results = concurrentLocked(actor) { call(subject, path, if (kind == "email") emailInput(1, true) else stateInput(0, if (kind == "mute") "muted" else "blocked", true)) }
            assertEquals(listOf(200, 409), results.map { it.statusCode() }.sorted())
            error(results.first { it.statusCode() == 409 }, 409, "VERSION_CONFLICT")
            assertEquals(if (kind == "email") 2 else 1, count("app.command_receipt", "actor_id", actor))
        }
    }

    /** 전역 이메일 off·완료 온보딩·프로필·기본 설정은 개인 관계 명령이 변경하지 않는다. */
    @Test
    fun eGlobalPreferencesAndOnboardingRemainIndependent() {
        val subject = authUser()
        val actor = UUID.fromString(bootstrap(subject)["userId"].asText())
        val writer = UUID.fromString(bootstrap(authUser())["userId"].asText())
        sql.update("INSERT INTO app.notification_preference(user_id,preference_key,boolean_value) VALUES(?,'emailEnabled',false)", actor)
        sql.update("INSERT INTO app.onboarding_progress(user_id,step,show_welcome,show_membership,notification_choice,started_at,completed_at) VALUES(?,'complete',true,true,'skipped',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)", actor)
        val before = body(call(subject, "/v1/me/onboarding"))
        val reading = body(call(subject, "/v1/me/preferences/reading"))
        val display = body(call(subject, "/v1/me/preferences/display"))
        body(call(subject, "/v1/me/follows/writer/$writer", followInput(0, true)))
        body(call(subject, "/v1/me/writer-email-subscriptions/$writer", emailInput(1, true)))
        body(call(subject, "/v1/me/mutes/writer/$writer", stateInput(0, "muted", true)))
        body(call(subject, "/v1/me/blocks/$writer", stateInput(0, "blocked", true)))
        assertEquals(false, sql.queryForObject("SELECT boolean_value FROM app.notification_preference WHERE user_id=? AND preference_key='emailEnabled'", Boolean::class.java, actor))
        assertEquals(true, sql.queryForObject("SELECT writer_email_enabled FROM app.follow WHERE actor_id=? AND writer_id=?", Boolean::class.java, actor, writer))
        assertEquals(before, body(call(subject, "/v1/me/onboarding")))
        assertEquals(reading, body(call(subject, "/v1/me/preferences/reading")))
        assertEquals(display, body(call(subject, "/v1/me/preferences/display")))
    }

    /** 응답 본문을 버려도 commit된 명령은 같은 ID 재전송으로만 확인한다. */
    @Test
    fun eDiscardedResponseRecoversSameCommand() {
        val subject = authUser()
        val actor = UUID.fromString(bootstrap(subject)["userId"].asText())
        val writer = UUID.fromString(bootstrap(authUser())["userId"].asText())
        val input = stateInput(0, "muted", true)
        val request = HttpRequest.newBuilder(URI("http://127.0.0.1:$port/v1/me/mutes/writer/$writer")).header("Authorization", "Bearer ${token(subject)}").header("Content-Type", "application/json").PUT(HttpRequest.BodyPublishers.ofString(input)).build()
        assertEquals(200, client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode())
        assertEquals(1, count("app.mute", "actor_id", actor))
        val replay = body(call(subject, "/v1/me/mutes/writer/$writer", input))
        assertTrue(replay["replayed"].asBoolean())
        assertEquals(1, replay["appliedVersion"].asInt())
        assertEquals(1, count("app.command_receipt", "actor_id", actor))
    }

    /** 변경 요청이 실제 잠금 대기 중인 조회와 commit 뒤 조회의 snapshot을 구분한다. */
    @Test
    fun ePageReadsOverlapMuteAndBlockCommits() {
        for ((kind, field) in listOf("mutes" to "muted", "blocks" to "blocked")) {
            val subject = authUser()
            val actor = UUID.fromString(bootstrap(subject)["userId"].asText())
            val writers = (1..2).map { UUID.fromString(bootstrap(authUser())["userId"].asText()) }

            /** 이 사례의 종류별 실제 제품 명령 경로를 만든다. */
            fun path(id: UUID): String = if (kind == "mutes") "/v1/me/mutes/writer/$id" else "/v1/me/blocks/$id"
            writers.forEach { body(call(subject, path(it), stateInput(0, field, true))) }
            val first = body(call(subject, "/v1/me/moderation-preferences?kind=$kind&limit=1"))
            val next = "/v1/me/moderation-preferences?kind=$kind&limit=1&cursor=${first["nextCursor"].asText()}"
            val pool = Executors.newSingleThreadExecutor()
            db.admin().use { lock ->
                lock.autoCommit = false
                lock.prepareStatement("SELECT id FROM app.app_user WHERE id=? FOR UPDATE").use {
                    it.setObject(1, actor)
                    it.executeQuery().close()
                }
                try {
                    val writing = pool.submit<HttpResponse<String>> { call(subject, path(writers[0]), stateInput(1, field, false)) }
                    val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(1)
                    var waiting = false
                    while (!waiting && System.nanoTime() < deadline) {
                        lock.createStatement().use { statement ->
                            statement.execute("SELECT pg_stat_clear_snapshot()")
                            statement.executeQuery("SELECT count(*) FROM pg_stat_activity WHERE usename='foundation_runtime' AND wait_event_type='Lock'").use {
                                it.next()
                                waiting = it.getInt(1) == 1
                            }
                        }
                        if (!waiting) Thread.sleep(10)
                    }
                    assertTrue(waiting, "Product write must overlap an independent HTTP read")
                    assertEquals(first["snapshot"], body(call(subject, next))["snapshot"])
                    lock.commit()
                    body(writing.get(15, TimeUnit.SECONDS))
                    error(call(subject, next), 409, "COLLECTION_CHANGED")
                    assertEquals(1, body(call(subject, "/v1/me/moderation-preferences?kind=$kind"))["total"].asInt())
                } finally {
                    lock.rollback()
                    pool.shutdownNow()
                    assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS))
                }
            }
        }
    }

    /** 글·목록의 일반 카탈로그 배치가 존재해도 음소거 관리 조회를 오염시키지 않는다. */
    @Test
    fun eCatalogContainsNonModerationTargets() {
        val subject = authUser()
        val actor = UUID.fromString(bootstrap(subject)["userId"].asText())
        val listId = sql.queryForObject("SELECT id FROM app.story_list WHERE owner_user_id=?", UUID::class.java, actor)!!
        val placement = UUID.randomUUID()
        sql.update("INSERT INTO app.discovery_placement(id,context_kind,slot,target_kind,list_id,position) VALUES(?,'global','catalog','list',?,0)", placement, listId)
        try {
            body(call(subject, "/v1/me/mutes/writer/$actor", stateInput(0, "muted", true)))
            val result = body(call(subject, "/v1/me/moderation-preferences?kind=mutes"))
            assertEquals(1, result["total"].asInt())
            assertEquals(actor.toString(), result["items"][0]["target"]["id"].asText())
        } finally {
            sql.update("DELETE FROM app.discovery_placement WHERE id=?", placement)
        }
    }

    /** 최대 position의 명시 배치도 미배치 관계보다 앞에 유지한다. */
    @Test
    fun eMaximumCatalogPositionStillPrecedesUnplaced() {
        val subject = authUser()
        val actor = UUID.fromString(bootstrap(subject)["userId"].asText())
        val ids = (1..2).map { UUID.fromString(bootstrap(authUser())["userId"].asText()) }.sortedBy { it.toString() }
        ids.forEach { body(call(subject, "/v1/me/mutes/writer/$it", stateInput(0, "muted", true))) }
        val placement = UUID.randomUUID()
        sql.update("INSERT INTO app.discovery_placement(id,context_kind,slot,target_kind,writer_id,position) VALUES(?,'global','catalog','writer',?,2147483647)", placement, ids[1])
        try {
            val result = body(call(subject, "/v1/me/moderation-preferences?kind=mutes"))
            assertEquals(listOf(ids[1].toString(), ids[0].toString()), result["items"].map { it["target"]["id"].asText() })
            assertEquals(2, count("app.mute", "actor_id", actor))
        } finally {
            sql.update("DELETE FROM app.discovery_placement WHERE id=?", placement)
        }
    }

    /** 숨김 페이지는 확정 시각과 대상 키를 따르며 scope 종료와 실제 해제를 구분한다. */
    @Test
    fun fHiddenPagesAndInactiveMarkersSurviveScopeEnd() {
        val subject = authUser()
        val actor = UUID.fromString(bootstrap(subject)["userId"].asText())
        val stories = (1..3).map { UUID.randomUUID() }.sortedBy { it.toString() }
        val scope = UUID.randomUUID()
        db.admin().use { connection ->
            connection.autoCommit = false
            for (story in stories) {
                val revision = UUID.randomUUID()
                connection.createStatement().use {
                    it.execute("INSERT INTO app.story(id,author_id,current_revision_id,kind) VALUES('$story','$actor','$revision','reference')")
                    it.execute("INSERT INTO app.published_revision(id,story_id,kind,title,payload,content_hash,reading_minutes) VALUES('$revision','$story','reference','숨김 페이지 시험','{}',decode(repeat('00',32),'hex'),1)")
                }
            }
            connection.commit()
        }
        sql.update("INSERT INTO app.library_undo_scope(id,actor_id,auth_session_id,state) VALUES(?,?,?,'active')", scope, actor, UUID.randomUUID())
        for ((i, story) in stories.take(2).withIndex()) sql.update("INSERT INTO app.hidden_story(actor_id,story_id,active,hide_operation_id,scope_id,updated_at) VALUES(?,?,true,?,?,?::timestamptz)", actor, story, UUID.randomUUID(), scope, if (i == 0) "2026-01-02T00:00:00Z" else "2026-01-01T00:00:00Z")
        sql.update("INSERT INTO app.hidden_story(actor_id,story_id,active,version) VALUES(?,?,false,6)", actor, stories[2])
        val first = body(call(subject, "/v1/me/moderation-preferences?kind=hiddenStories&limit=1"))
        assertEquals(2, first["total"].asInt())
        assertFalse(first["complete"].asBoolean())
        assertEquals(stories[1].toString(), first["items"][0]["target"]["id"].asText())
        val next = "/v1/me/moderation-preferences?kind=hiddenStories&limit=1&cursor=${first["nextCursor"].asText()}"
        val other = authUser()
        bootstrap(other)
        error(call(other, next), 400, "INVALID_CURSOR")
        val before = sql.queryForList("SELECT * FROM app.hidden_story WHERE actor_id=? ORDER BY story_id", actor)
        sql.update("UPDATE app.library_undo_scope SET state='ended',ended_at=CURRENT_TIMESTAMP,version=version+1 WHERE id=?", scope)
        val second = body(call(subject, next))
        assertEquals(first["snapshot"], second["snapshot"])
        assertEquals(stories[0].toString(), second["items"][0]["target"]["id"].asText())
        assertTrue(second["complete"].asBoolean())
        assertEquals(before, sql.queryForList("SELECT * FROM app.hidden_story WHERE actor_id=? ORDER BY story_id", actor))
        val missing = UUID.randomUUID()
        val explicit = body(call(subject, "/v1/me/moderation-preferences?kind=hiddenStories&targetKind=story&targetIds=${stories[2]},${stories[0]},$missing&limit=1"))
        assertEquals(listOf(6L, 1L, 0L), explicit["items"].map { it["version"].asLong() })
        assertTrue(explicit["complete"].asBoolean())
        for (index in listOf(0, 2)) {
            assertFalse(explicit["items"][index]["active"].asBoolean())
            assertTrue(explicit["items"][index]["scopeId"].isNull)
            assertTrue(explicit["items"][index]["hideOperationId"].isNull)
        }
        sql.update("UPDATE app.hidden_story SET updated_at=CURRENT_TIMESTAMP,version=version+1 WHERE actor_id=? AND active", actor)
        assertEquals(stories.take(2).map { it.toString() }, body(call(subject, "/v1/me/moderation-preferences?kind=hiddenStories"))["items"].map { it["target"]["id"].asText() })
        error(call(subject, next), 409, "COLLECTION_CHANGED")
        val tied = body(call(subject, "/v1/me/moderation-preferences?kind=hiddenStories&limit=1"))
        sql.update("UPDATE app.hidden_story SET active=false,version=version+1,hide_operation_id=NULL,scope_id=NULL,updated_at=CURRENT_TIMESTAMP WHERE actor_id=? AND story_id=?", actor, stories[0])
        error(call(subject, "/v1/me/moderation-preferences?kind=hiddenStories&limit=1&cursor=${tied["nextCursor"].asText()}"), 409, "COLLECTION_CHANGED")
        assertEquals(1, body(call(subject, "/v1/me/moderation-preferences?kind=hiddenStories"))["total"].asInt())
    }

    /** 기존 음소거·차단 수정도 영수증 실패 시 전체 원본을 보존하고 같은 명령으로 복구한다. */
    @Test
    fun fExistingModerationUpdateRollsBackAndRecovers() {
        val subject = authUser()
        val actor = UUID.fromString(bootstrap(subject)["userId"].asText())
        val writer = UUID.fromString(bootstrap(authUser())["userId"].asText())
        for ((table, field) in listOf("mute" to "muted", "block" to "blocked")) {
            val path = if (table == "mute") "/v1/me/mutes/writer/$writer" else "/v1/me/blocks/$writer"
            body(call(subject, path, stateInput(0, field, true)))
            val before = sql.queryForList("SELECT * FROM app.$table WHERE actor_id=?", actor)
            val op = UUID.randomUUID()
            val input = stateInput(1, field, false, op)
            admin("ALTER TABLE app.command_receipt ADD CONSTRAINT relationship_receipt_failure CHECK (operation_id<>'$op')")
            try {
                error(call(subject, path, input), 500, "INTERNAL_ERROR")
                assertEquals(before, sql.queryForList("SELECT * FROM app.$table WHERE actor_id=?", actor))
                assertEquals(0, count("app.command_receipt", "operation_id", op))
            } finally {
                admin("ALTER TABLE app.command_receipt DROP CONSTRAINT relationship_receipt_failure")
            }
            val applied = body(call(subject, path, input))
            assertEquals(2, applied["appliedVersion"].asInt())
            assertFalse(applied["current"]["value"]["active"].asBoolean())
            assertFalse(applied["replayed"].asBoolean())
            val saved = sql.queryForList("SELECT * FROM app.$table WHERE actor_id=?", actor)
            assertTrue(body(call(subject, path, input))["replayed"].asBoolean())
            assertEquals(saved, sql.queryForList("SELECT * FROM app.$table WHERE actor_id=?", actor))
            val rowAt = sql.queryForObject("SELECT updated_at FROM app.$table WHERE actor_id=?", java.sql.Timestamp::class.java, actor)
            assertEquals(rowAt, sql.queryForObject("SELECT completed_at FROM app.command_receipt WHERE actor_id=? AND operation_id=?", java.sql.Timestamp::class.java, actor, op))
            assertEquals(1, count("app.command_receipt", "operation_id", op))
        }
    }

    /** 먼저 actor를 잠근 실제 차단이 확정된 뒤 대기한 Follow·이메일은 반드시 거절된다. */
    @Test
    fun gBlockCommittedBeforeWaitingInteractionMustRejectIt() {
        for (interaction in listOf("follow", "email")) {
            val subject = authUser()
            val actor = UUID.fromString(bootstrap(subject)["userId"].asText())
            val writer = UUID.fromString(bootstrap(authUser())["userId"].asText())
            if (interaction == "email") body(call(subject, "/v1/me/follows/writer/$writer", followInput(0, true)))
            val before = sql.queryForList("SELECT * FROM app.follow WHERE actor_id=?", actor)
            val operation = UUID.randomUUID()
            val pool = Executors.newFixedThreadPool(2)
            admin("CREATE FUNCTION foundation_fixture.pause_relationship_block() RETURNS trigger LANGUAGE plpgsql AS 'BEGIN PERFORM pg_advisory_xact_lock(71235); RETURN NEW; END'")
            admin("CREATE TRIGGER relationship_block_pause BEFORE INSERT ON app.block FOR EACH ROW EXECUTE FUNCTION foundation_fixture.pause_relationship_block()")
            try {
                db.admin().use { guard ->
                    guard.autoCommit = false
                    guard.createStatement().use { it.execute("SELECT pg_advisory_xact_lock(71235)") }
                    try {
                        val blocking = pool.submit<HttpResponse<String>> { call(subject, "/v1/me/blocks/$writer", stateInput(0, "blocked", true)) }
                        awaitRuntimeLockCount(guard, 1)
                        val changing = pool.submit<HttpResponse<String>> {
                            if (interaction == "email") call(subject, "/v1/me/writer-email-subscriptions/$writer", emailInput(1, true, operation)) else call(subject, "/v1/me/follows/writer/$writer", followInput(0, true, operation))
                        }
                        awaitRuntimeLockCount(guard, 2)
                        assertFalse(blocking.isDone)
                        assertFalse(changing.isDone)
                        guard.commit()
                        body(blocking.get(15, TimeUnit.SECONDS))
                        error(changing.get(15, TimeUnit.SECONDS), 404, "RESOURCE_UNAVAILABLE")
                        assertEquals(before, sql.queryForList("SELECT * FROM app.follow WHERE actor_id=?", actor))
                        assertEquals(0, count("app.command_receipt", "operation_id", operation))
                        assertEquals(true, sql.queryForObject("SELECT active FROM app.block WHERE actor_id=? AND writer_id=?", Boolean::class.java, actor, writer))
                    } finally {
                        guard.rollback()
                        pool.shutdownNow()
                        assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS))
                    }
                }
            } finally {
                pool.shutdownNow()
                admin("DROP TRIGGER relationship_block_pause ON app.block")
                admin("DROP FUNCTION foundation_fixture.pause_relationship_block()")
            }
        }
    }

    /** 시험 전용 DB의 실제 잠금 대기를 관측하여 응답 순서 추측 없이 경합을 제어한다. */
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
        assertEquals(expected, waiting, "Actual runtime connections must wait before the fixture releases the lock")
    }

    /** 개인 설정 명령의 원하는 상태와 기대 버전을 합성한다. */
    private fun stateInput(version: Long, field: String, active: Boolean, op: UUID = UUID.randomUUID()): String = """{"operationId":"$op","expectedVersion":$version,"$field":$active}"""

    /** Follow 전체 상태 명령을 합성하며 다른 업무 receipt 형식과 섞지 않는다. */
    private fun followInput(version: Long, following: Boolean, op: UUID = UUID.randomUUID()): String = """{"operationId":"$op","expectedVersion":$version,"following":$following}"""

    /** 이메일 입력은 기존 관계 버전의 정확한 필드 이름을 사용한다. */
    private fun emailInput(version: Long, enabled: Boolean, op: UUID = UUID.randomUUID()): String = """{"operationId":"$op","expectedRelationshipVersion":$version,"enabled":$enabled}"""

    /** 동일 격리 DB에 서버 표시 설정만 바꾸어 제품 HTTP 분기를 시험한다. */
    private fun launch(welcome: Boolean = true, membership: Boolean = true) {
        val properties = db.runtimeProperties()
        context = SpringApplicationBuilder(RelationshipTestApplication::class.java).profiles("test").properties(
            mapOf(
                "app.onboarding.show-welcome" to welcome.toString(), "app.onboarding.show-membership" to membership.toString(), "server.port" to "0", "server.address" to "127.0.0.1", "spring.main.banner-mode" to "off",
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
    }

    /** 실제 HTTP 표본 전체를 기존 OpenAPI와 검사하고 의도적 반례도 거절되는지 확인한다. */
    private fun verifyOpenApi() {
        val process = ProcessBuilder("node", "validation/relationship-contract.cjs").directory(java.io.File(System.getProperty("project.root"))).redirectErrorStream(true).start()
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
        if (input == null) request.GET() else request.header("Content-Type", "application/json").method(if (path.endsWith("/transitions")) "POST" else "PUT", HttpRequest.BodyPublishers.ofString(input))
        val response = client.send(request.build(), HttpResponse.BodyHandlers.ofString())
        observations.add(
            mapOf(
                "path" to when {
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
class RelationshipTestApplication
