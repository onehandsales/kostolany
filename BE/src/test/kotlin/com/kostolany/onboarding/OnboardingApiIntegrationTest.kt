package com.kostolany.onboarding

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
class OnboardingApiIntegrationTest {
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

    /** 공개 토픽은 현재 활성 순서만 반환하고 변조·snapshot 변경을 거절한다. */
    @Test
    fun aTopicsHaveStablePagesAndNoWriteSideEffects() {
        val subject = authUser()
        val ids = (0..2).map { topic("토픽", it) }
        val one = body(call(subject, "/v1/topics?limit=1", signed = ""))
        assertEquals(ids[0].toString(), one["items"][0]["id"].asText())
        assertEquals(3, one["total"].asInt())
        val cursor = one["nextCursor"].asText()
        assertEquals(ids[1].toString(), body(call(subject, "/v1/topics?limit=1&cursor=$cursor", signed = ""))["items"][0]["id"].asText())
        error(call(subject, "/v1/topics?limit=2&cursor=$cursor", signed = ""), 400, "INVALID_CURSOR")
        error(call(subject, "/v1/topics?limit=1&cursor=${cursor}x", signed = ""), 400, "INVALID_CURSOR")
        sql.update("UPDATE app.topic SET active=false,version=version+1 WHERE id=?", ids[0])
        error(call(subject, "/v1/topics?limit=1&cursor=$cursor", signed = ""), 409, "COLLECTION_CHANGED")
        for (q in listOf("limit=0", "limit=101", "limit=1&limit=2", "cursor=", "actorId=$subject")) error(call(subject, "/v1/topics?$q", signed = ""), 400, "VALIDATION_FAILED")
        assertEquals(0, count("app.app_user", "auth_subject", subject))
        sql.update("UPDATE app.topic SET active=false WHERE id=ANY(?::uuid[])", ids.joinToString(",", "{", "}"))
    }

    /** 세 추천 문맥의 본인·음소거·차단과 이미 팔로우한 대상의 표시를 구분한다. */
    @Test
    fun aRecommendationFiltersDoNotInventTargets() {
        val subject = authUser()
        val actor = UUID.fromString(bootstrap(subject)["userId"].asText())
        val other = UUID.fromString(bootstrap(authUser())["userId"].asText())
        val publication = UUID.randomUUID()
        sql.update("INSERT INTO app.publication(id,name) VALUES (?,?)", publication, "발행물")
        val ids = listOf(actor, other, publication)
        for (context in listOf("explore_suggestions", "onboarding", "refine")) {
            for ((position, id) in ids.withIndex()) {
                val kind = if (position == 2) "publication" else "writer"
                sql.update("INSERT INTO app.discovery_placement(id,context_kind,slot,target_kind,writer_id,publication_id,position) VALUES (?,'global',?,?,?,?,?)", UUID.randomUUID(), context, kind, if (kind == "writer") id else null, if (kind == "publication") id else null, position)
            }
        }
        for (ctx in listOf("explore", "onboarding", "refine")) assertEquals(if (ctx == "explore") 3 else 2, body(call(subject, "/v1/recommendations?context=$ctx"))["total"].asInt())
        sql.update("INSERT INTO app.follow(id,actor_id,target_kind,writer_id,active,followed_at) VALUES (?,?,'writer',?,true,CURRENT_TIMESTAMP)", UUID.randomUUID(), actor, other)
        assertTrue(body(call(subject, "/v1/recommendations?context=onboarding&kind=writers"))["items"][0]["relationship"]["active"].asBoolean())
        val before = body(call(subject, "/v1/recommendations?limit=1"))["nextCursor"].asText()
        sql.update("INSERT INTO app.block(actor_id,writer_id,active) VALUES (?,?,true)", actor, other)
        sql.update("INSERT INTO app.mute(id,actor_id,target_kind,publication_id,active) VALUES (?,?,'publication',?,true)", UUID.randomUUID(), actor, publication)
        assertEquals(0, body(call(subject, "/v1/recommendations?context=onboarding"))["total"].asInt())
        error(call(subject, "/v1/recommendations?limit=1&cursor=$before"), 409, "COLLECTION_CHANGED")
        assertEquals(3, body(call(subject, "/v1/recommendations", signed = ""))["total"].asInt())
        error(call(subject, "/v1/recommendations", signed = "invalid"), 401, "AUTH_INVALID")
        error(call(subject, "/v1/recommendations?context=missing"), 400, "VALIDATION_FAILED")
        sql.update("DELETE FROM app.discovery_placement WHERE writer_id=ANY(?::uuid[]) OR publication_id=?", ids.take(2).joinToString(",", "{", "}"), publication)
        assertEquals(0, body(call(subject, "/v1/recommendations"))["total"].asInt())
    }

    /** 최초 저장·동일 상태·이메일 해제·과거 성공 재조회와 명령 격리를 실제 DB에서 대조한다. */
    @Test
    fun bFollowPreservesEmailAndReplaysCurrentState() {
        val subject = authUser()
        val actor = UUID.fromString(bootstrap(subject)["userId"].asText())
        val other = UUID.fromString(bootstrap(authUser())["userId"].asText())
        val path = "/v1/me/follows/writer/$other"
        val op = UUID.randomUUID()
        val first = followInput(0, true, op)
        val saved = body(call(subject, path, first))
        assertEquals(1, saved["appliedVersion"].asInt())
        sql.update("UPDATE app.follow SET writer_email_enabled=true WHERE actor_id=? AND writer_id=?", actor, other)
        val same = body(call(subject, path, followInput(1, true)))
        assertTrue(same["current"]["value"]["emailEnabled"].asBoolean())
        sql.update("INSERT INTO app.block(actor_id,writer_id,active) VALUES(?,?,true)", actor, other)
        assertEquals(1, body(call(subject, "/v1/me/follows"))["total"].asInt())
        val off = body(call(subject, path, followInput(2, false)))
        assertFalse(off["current"]["value"]["emailEnabled"].asBoolean())
        val replay = body(call(subject, path, first))
        assertTrue(replay["replayed"].asBoolean())
        assertEquals(3, replay["current"]["value"]["version"].asInt())
        assertEquals(1, replay["appliedVersion"].asInt())
        error(call(subject, path, followInput(3, true)), 404, "RESOURCE_UNAVAILABLE")
        error(call(subject, path, followInput(0, false, op)), 409, "OPERATION_CONFLICT")
        error(call(subject, "/v1/me/follows/writer/$actor", followInput(0, true)), 403, "SELF_FOLLOW_NOT_ALLOWED")
        assertEquals(3, count("app.command_receipt", "actor_id", actor))
        val missing = UUID.randomUUID()
        val explicit = body(call(subject, "/v1/me/follows?kind=writer&targetIds=$missing,$other&limit=1"))
        assertEquals(2, explicit["items"].size())
        assertEquals(missing.toString(), explicit["items"][0]["target"]["id"].asText())
        assertEquals(0, explicit["items"][0]["version"].asInt())
        assertEquals(3, explicit["items"][1]["version"].asInt())
        assertTrue(explicit["nextCursor"].isNull)
        sql.update("UPDATE app.block SET active=false,version=version+1 WHERE actor_id=? AND writer_id=?", actor, other)
        assertFalse(body(call(subject, path, followInput(3, true)))["current"]["value"]["emailEnabled"].asBoolean())
        assertEquals(1, count("app.follow", "actor_id", actor))
    }

    /** 관리 페이지의 ICU 순서·cursor 범위와 명시 대상의 엄격한 입력 조건을 확인한다. */
    @Test
    fun bFollowPagesAndInputRejectCrossScope() {
        val subject = authUser()
        bootstrap(subject)
        val ids = listOf(topic("같은 이름", 0), topic("같은 이름", 1), topic("Alpha", 2))
        ids.forEach { body(call(subject, "/v1/me/follows/topic/$it", followInput(0, true))) }
        val first = body(call(subject, "/v1/me/follows?kind=topic&limit=1"))
        assertEquals(ids[2].toString(), first["items"][0]["target"]["id"].asText())
        val cursor = first["nextCursor"].asText()
        assertEquals(ids.take(2).map { it.toString() }.sorted()[0], body(call(subject, "/v1/me/follows?kind=topic&limit=1&cursor=$cursor"))["items"][0]["target"]["id"].asText())
        val other = authUser()
        bootstrap(other)
        error(call(other, "/v1/me/follows?kind=topic&limit=1&cursor=$cursor"), 400, "INVALID_CURSOR")
        body(call(subject, "/v1/me/follows/topic/${ids[0]}", followInput(1, false)))
        error(call(subject, "/v1/me/follows?kind=topic&limit=1&cursor=$cursor"), 409, "COLLECTION_CHANGED")
        for (query in listOf("targetIds=${ids[0]}", "kind=topic&targetIds=${ids[0]},${ids[0]}", "kind=topic&targetIds=${ids[0]}&cursor=x", "kind=topic&kind=writer", "actor=bad", "targetIds=", "kind=bad")) error(call(subject, "/v1/me/follows?$query"), 400, "VALIDATION_FAILED")
        val path = "/v1/me/follows/topic/${ids[0]}"
        for (input in listOf("""{"operationId":"${UUID.randomUUID()}","expectedVersion":2}""", followInput(2, true).replace("true", "null"), followInput(2, true).dropLast(1) + ",\"actor\":\"bad\"}", followInput(-1, true))) error(call(subject, path, input), 400, "VALIDATION_FAILED")
        error(call(subject, "/v1/me/follows", signed = ""), 401, "AUTH_REQUIRED")
        error(call(authUser(), "/v1/me/follows"), 409, "ACCOUNT_NOT_INITIALIZED")
        sql.update("UPDATE app.topic SET active=false WHERE id=ANY(?::uuid[])", ids.joinToString(",", "{", "}"))
    }

    /** 같은 명령의 독립 요청이 잠금에서 실제 겹쳐 하나의 관계와 표식만 남는지 확인한다. */
    @Test
    fun bFollowConcurrentCommandsAndVersionLimit() {
        val subject = authUser()
        val actor = UUID.fromString(bootstrap(subject)["userId"].asText())
        val id = topic("경합 토픽", 0)
        val path = "/v1/me/follows/topic/$id"
        val input = followInput(0, true)
        val replies = concurrentLocked(actor) { body(call(subject, path, input)) }
        assertEquals(setOf(false, true), replies.map { it["replayed"].asBoolean() }.toSet())
        assertEquals(1, count("app.follow", "actor_id", actor))
        assertEquals(1, count("app.command_receipt", "actor_id", actor))
        val races = concurrentLocked(actor) { call(subject, path, followInput(1, false)) }
        assertEquals(listOf(200, 409), races.map { it.statusCode() }.sorted())
        sql.update("UPDATE app.follow SET version=9007199254740990 WHERE actor_id=?", actor)
        val last = followInput(9007199254740990, true)
        assertEquals(9007199254740991L, body(call(subject, path, last))["appliedVersion"].asLong())
        error(call(subject, path, followInput(9007199254740991L, false)), 409, "VERSION_EXHAUSTED")
        assertTrue(body(call(subject, path, last))["replayed"].asBoolean())
        sql.update("UPDATE app.topic SET active=false WHERE id=?", id)
        assertEquals("unavailable", body(call(subject, path, last))["current"]["status"].asText())
    }

    /** 영수증 삽입 거절 시 이미 실행한 관계 변경도 함께 rollback되는지 별도 연결로 확인한다. */
    @Test
    fun bReceiptFailureRollsBackFollow() {
        val subject = authUser()
        val actor = UUID.fromString(bootstrap(subject)["userId"].asText())
        val id = topic("실패 토픽", 0)
        admin("CREATE FUNCTION app.reject_follow_receipt() RETURNS trigger LANGUAGE plpgsql AS $$ BEGIN IF NEW.actor_id='$actor'::uuid THEN RAISE EXCEPTION 'fixture' USING ERRCODE='23514'; END IF; RETURN NEW; END $$")
        admin("CREATE TRIGGER reject_follow_receipt BEFORE INSERT ON app.command_receipt FOR EACH ROW EXECUTE FUNCTION app.reject_follow_receipt()")
        try {
            error(call(subject, "/v1/me/follows/topic/$id", followInput(0, true)), 500, "INTERNAL_ERROR")
            assertEquals(0, count("app.follow", "actor_id", actor))
            assertEquals(0, count("app.command_receipt", "actor_id", actor))
        } finally {
            admin("DROP TRIGGER reject_follow_receipt ON app.command_receipt")
            admin("DROP FUNCTION app.reject_follow_receipt()")
        }
        sql.update("UPDATE app.topic SET active=false WHERE id=?", id)
    }

    /** 테스트 원문은 합성 명령만 만들고 개인정보를 영수증에 포함하지 않는다. */
    private fun followInput(version: Long, following: Boolean, op: UUID = UUID.randomUUID()): String = """{"operationId":"$op","expectedVersion":$version,"following":$following}"""

    /** bootstrap부터 관심사 부분 저장·알림 선택·미구매 완료·과거 replay를 연결한다. */
    @Test
    fun cFullFlowKeepsFollowsSeparateAndNoPurchaseEffects() {
        val subject = authUser()
        val actor = UUID.fromString(bootstrap(subject)["userId"].asText())
        val virtual = body(call(subject, "/v1/me/onboarding"))
        assertEquals("welcome", virtual["step"].asText())
        assertEquals(0, virtual["version"].asInt())
        assertFalse(virtual["started"].asBoolean())
        assertTrue(virtual["updatedAt"].isNull)
        assertEquals(0, count("app.onboarding_progress", "user_id", actor))
        val started = transitionInput(0, "welcome")
        val first = body(transition(subject, started))
        assertEquals(1, first["appliedVersion"].asInt())
        body(transition(subject, transitionInput(1, "interests")))
        val ids = (1..3).map { topic("관심 $it", it) }
        ids.take(2).forEach { body(call(subject, "/v1/me/follows/topic/$it", followInput(0, true))) }
        fieldError(transition(subject, transitionInput(2, "following", ids = ids.take(2))), "/selectedTopicIds", "MIN_ITEMS")
        error(transition(subject, transitionInput(2, "following", ids = ids)), 409, "TOPICS_NOT_CONFIRMED")
        assertEquals(2, count("app.follow", "actor_id", actor))
        assertEquals("interests", body(call(subject, "/v1/me/onboarding"))["step"].asText())
        body(call(subject, "/v1/me/follows/topic/${ids.last()}", followInput(0, true)))
        val interests = transitionInput(2, "following", ids = ids)
        body(transition(subject, interests))
        body(transition(subject, transitionInput(3, "notifications")))
        fieldError(transition(subject, transitionInput(4, "membership")), "/notificationChoice", "REQUIRED")
        body(transition(subject, transitionInput(4, "membership", choice = "denied")))
        body(transition(subject, transitionInput(5, "notifications")))
        fieldError(transition(subject, transitionInput(6, "membership")), "/notificationChoice", "REQUIRED")
        assertEquals("denied", body(call(subject, "/v1/me/onboarding"))["notificationChoice"].asText())
        body(transition(subject, transitionInput(6, "membership", choice = "skipped")))
        val complete = body(transition(subject, transitionInput(7, "complete")))
        assertEquals("complete", complete["current"]["step"].asText())
        assertFalse(complete["current"]["eligible"].asBoolean())
        assertEquals(complete["current"]["updatedAt"], complete["current"]["completedAt"])
        error(transition(subject, transitionInput(8, "complete")), 409, "INVALID_TRANSITION")
        body(call(subject, "/v1/me/follows/topic/${ids[0]}", followInput(1, false)))
        val replay = body(transition(subject, interests))
        assertTrue(replay["replayed"].asBoolean())
        assertEquals(3, replay["appliedVersion"].asInt())
        assertEquals(8, replay["current"]["version"].asInt())
        assertEquals(1, count("app.onboarding_progress", "user_id", actor))
        assertEquals(1, count("app.profile", "user_id", actor))
        assertEquals(0, count("app.reading_preference", "user_id", actor))
        assertEquals(0, count("app.display_preference", "user_id", actor))
        val sameSet = mapper.readTree(interests) as com.fasterxml.jackson.databind.node.ObjectNode
        sameSet.set<JsonNode>("selectedTopicIds", mapper.valueToTree(ids.reversed()))
        assertTrue(body(transition(subject, mapper.writeValueAsString(sameSet)))["replayed"].asBoolean())
        sql.update("UPDATE app.topic SET active=false WHERE id=ANY(?::uuid[])", ids.joinToString(",", "{", "}"))
    }

    /** 기존 계정·서버 필드 주입·명시 null·금지 전이는 원본과 표식을 만들지 않는다. */
    @Test
    fun cInvalidInputsAndExistingAccountDoNotStart() {
        val subject = authUser()
        val actor = UUID.fromString(bootstrap(subject)["userId"].asText())
        for (input in listOf(transitionInput(0, "welcome").dropLast(1) + ",\"showWelcome\":false}", transitionInput(0, "welcome").dropLast(1) + ",\"notificationChoice\":null}", transitionInput(0, "welcome").dropLast(1) + ",\"selectedTopicIds\":null}", transitionInput(0, "unknown"), transitionInput(-1, "welcome"), transitionInput(0, "welcome", choice = "bad"), transitionInput(0, "welcome", ids = List(3) { UUID.randomUUID() }))) error(transition(subject, input), 400, "VALIDATION_FAILED")
        error(transition(subject, transitionInput(0, "complete")), 409, "INVALID_TRANSITION")
        error(transition(subject, transitionInput(1, "welcome")), 409, "VERSION_CONFLICT")
        assertEquals(0, count("app.onboarding_progress", "user_id", actor))
        assertEquals(0, count("app.command_receipt", "actor_id", actor))
        sql.update("UPDATE app.app_user SET account_kind='existing' WHERE id=?", actor)
        val existing = body(call(subject, "/v1/me/onboarding"))
        assertFalse(existing["eligible"].asBoolean())
        assertTrue(existing["step"].isNull)
        assertFalse(existing["showWelcome"].asBoolean())
        error(transition(subject, transitionInput(0, "welcome")), 409, "INVALID_TRANSITION")
        error(call(subject, "/v1/me/onboarding?accountKind=new"), 400, "VALIDATION_FAILED")
        error(call(subject, "/v1/me/onboarding", signed = ""), 401, "AUTH_REQUIRED")
        error(call(subject, "/v1/me/onboarding", signed = token(subject, "anonymous")), 401, "AUTH_INVALID")
    }

    /** 표시 false 분기를 실제 HTTP로 확인하고 최초 저장 이후 설정 변경에 영향받지 않게 한다. */
    @Test
    fun cFalseFlagsAreFixedAtFirstSave() {
        val subject = authUser()
        val actor = UUID.fromString(bootstrap(subject)["userId"].asText())
        context.close()
        try {
            launch(false, false)
            val initial = body(call(subject, "/v1/me/onboarding"))
            assertEquals("interests", initial["step"].asText())
            assertFalse(initial["showMembership"].asBoolean())
            error(transition(subject, transitionInput(0, "welcome")), 409, "INVALID_TRANSITION")
            body(transition(subject, transitionInput(0, "interests")))
            context.close()
            launch()
            assertFalse(body(call(subject, "/v1/me/onboarding"))["showWelcome"].asBoolean())
            val ids = (1..3).map { topic("false분기 $it", it) }
            ids.forEach { body(call(subject, "/v1/me/follows/topic/$it", followInput(0, true))) }
            body(transition(subject, transitionInput(1, "following", ids = ids)))
            body(transition(subject, transitionInput(2, "notifications")))
            error(transition(subject, transitionInput(3, "membership", choice = "enabled")), 409, "INVALID_TRANSITION")
            body(transition(subject, transitionInput(3, "complete", choice = "enabled")))
            assertFalse(body(call(subject, "/v1/me/onboarding"))["showMembership"].asBoolean())
            assertEquals(1, count("app.onboarding_progress", "user_id", actor))
            sql.update("UPDATE app.topic SET active=false WHERE id=ANY(?::uuid[])", ids.joinToString(",", "{", "}"))
        } finally {
            context.close()
            launch()
        }
    }

    /** 최초 동일 명령과 후속 서로 다른 명령이 실제 겹쳐도 한 버전만 승인된다. */
    @Test
    fun cConcurrentTransitionsAndVersionLimit() {
        val subject = authUser()
        val actor = UUID.fromString(bootstrap(subject)["userId"].asText())
        val first = transitionInput(0, "welcome")
        val replies = concurrentLocked(actor) { body(transition(subject, first)) }
        assertEquals(setOf(true, false), replies.map { it["replayed"].asBoolean() }.toSet())
        assertEquals(1, count("app.onboarding_progress", "user_id", actor))
        val distinct = concurrentLocked(actor) { transition(subject, transitionInput(1, "interests")) }
        assertEquals(listOf(200, 409), distinct.map { it.statusCode() }.sorted())
        error(transition(subject, first.replace("welcome", "interests")), 409, "OPERATION_CONFLICT")
        sql.update("UPDATE app.onboarding_progress SET version=9007199254740990 WHERE user_id=?", actor)
        val last = transitionInput(9007199254740990, "interests")
        assertEquals(9007199254740991L, body(transition(subject, last))["appliedVersion"].asLong())
        error(transition(subject, transitionInput(9007199254740991L, "interests")), 409, "VERSION_EXHAUSTED")
        assertTrue(body(transition(subject, last))["replayed"].asBoolean())
    }

    /** Follow와 단계 저장의 경합은 어느 쪽이 먼저 확정되어도 선형화 가능한 결과만 남긴다. */
    @Test
    fun cUnfollowRaceDoesNotLoseIndependentSuccess() {
        val subject = authUser()
        val actor = UUID.fromString(bootstrap(subject)["userId"].asText())
        body(transition(subject, transitionInput(0, "interests")))
        val ids = (1..3).map { topic("동시 선택 $it", it) }
        ids.forEach { body(call(subject, "/v1/me/follows/topic/$it", followInput(0, true))) }
        val pick = java.util.concurrent.atomic.AtomicInteger()
        val responses = concurrentLocked(actor) { if (pick.getAndIncrement() == 0) transition(subject, transitionInput(1, "following", ids = ids)) else call(subject, "/v1/me/follows/topic/${ids[0]}", followInput(1, false)) }
        assertTrue(responses.all { it.statusCode() in setOf(200, 409) })
        assertFalse(body(call(subject, "/v1/me/follows?kind=topic&targetIds=${ids[0]}"))["items"][0]["active"].asBoolean())
        val progress = body(call(subject, "/v1/me/onboarding"))
        assertEquals(if (responses.any { it.statusCode() == 409 }) "interests" else "following", progress["step"].asText())
        sql.update("UPDATE app.topic SET active=false WHERE id=ANY(?::uuid[])", ids.joinToString(",", "{", "}"))
    }

    /** 진행 저장 뒤 영수증 실패가 생겨도 이미 확정한 독립 Follow는 보존한다. */
    @Test
    fun cReceiptFailureRollsBackProgressOnly() {
        val subject = authUser()
        val actor = UUID.fromString(bootstrap(subject)["userId"].asText())
        val id = topic("진행 실패", 0)
        body(call(subject, "/v1/me/follows/topic/$id", followInput(0, true)))
        admin("CREATE FUNCTION app.reject_progress_receipt() RETURNS trigger LANGUAGE plpgsql AS $$ BEGIN IF NEW.actor_id='$actor'::uuid AND NEW.command_kind='account.onboarding.transition' THEN RAISE EXCEPTION 'fixture' USING ERRCODE='23514'; END IF; RETURN NEW; END $$")
        admin("CREATE TRIGGER reject_progress_receipt BEFORE INSERT ON app.command_receipt FOR EACH ROW EXECUTE FUNCTION app.reject_progress_receipt()")
        val command = transitionInput(0, "welcome")
        try {
            error(transition(subject, command), 500, "INTERNAL_ERROR")
            assertEquals(0, count("app.onboarding_progress", "user_id", actor))
            assertEquals(1, count("app.follow", "actor_id", actor))
            assertEquals(1, count("app.command_receipt", "actor_id", actor))
        } finally {
            admin("DROP TRIGGER reject_progress_receipt ON app.command_receipt")
            admin("DROP FUNCTION app.reject_progress_receipt()")
        }
        body(transition(subject, command))
        assertEquals(1, count("app.onboarding_progress", "user_id", actor))
        sql.update("UPDATE app.topic SET active=false WHERE id=?", id)
    }

    /** 실제 socket 단절 대신 성공 응답을 소비하지 않은 명령 재전송만 시험한다. */
    @Test
    fun cUnconsumedSuccessUsesSameReceipt() {
        val subject = authUser()
        bootstrap(subject)
        val command = transitionInput(0, "welcome")
        call(subject, "/v1/me/onboarding/transitions", command)
        val replay = body(transition(subject, command))
        assertTrue(replay["replayed"].asBoolean())
        assertEquals(1, replay["appliedVersion"].asInt())
    }

    /** 합성 온보딩 명령의 선택집합·선택값은 필요한 경우에만 전송한다. */
    private fun transitionInput(version: Long, next: String, choice: String? = null, ids: List<UUID>? = null, op: UUID = UUID.randomUUID()): String = mapper.writeValueAsString(
        linkedMapOf<String, Any>("operationId" to op.toString(), "expectedVersion" to version, "nextStep" to next).apply {
            if (choice != null) put("notificationChoice", choice)
            if (ids != null) put("selectedTopicIds", ids.map { it.toString() })
        },
    )

    /** 실제 제품 POST를 호출하며 요청과 응답을 OpenAPI 관찰에 남긴다. */
    private fun transition(subject: UUID, input: String): HttpResponse<String> = call(subject, "/v1/me/onboarding/transitions", input)

    /** 동일 격리 DB에 서버 표시 설정만 바꾸어 제품 HTTP 분기를 시험한다. */
    private fun launch(welcome: Boolean = true, membership: Boolean = true) {
        val properties = db.runtimeProperties()
        context = SpringApplicationBuilder(OnboardingTestApplication::class.java).profiles("test").properties(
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

    /** 토픽 비활성화 transaction 뒤 대기한 단계 저장은 최신 원본을 보고 거절된다. */
    @Test
    fun dCatalogDeactivationAndTransitionActuallyOverlap() {
        val subject = authUser()
        val actor = UUID.fromString(bootstrap(subject)["userId"].asText())
        body(transition(subject, transitionInput(0, "interests")))
        val ids = (1..3).map { topic("비활성 경합 $it", it) }
        ids.forEach { body(call(subject, "/v1/me/follows/topic/$it", followInput(0, true))) }
        val pool = Executors.newSingleThreadExecutor()
        db.admin().use { lock ->
            lock.autoCommit = false
            lock.prepareStatement("UPDATE app.topic SET active=false,version=version+1 WHERE id=?").use {
                it.setObject(1, ids[0])
                it.executeUpdate()
            }
            try {
                val result = pool.submit<HttpResponse<String>> { transition(subject, transitionInput(1, "following", ids = ids)) }
                val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(1)
                var waiting = 0
                while (waiting == 0 && System.nanoTime() < deadline) {
                    lock.createStatement().use { q ->
                        q.execute("SELECT pg_stat_clear_snapshot()")
                        q.executeQuery("SELECT count(*) FROM pg_stat_activity WHERE usename='foundation_runtime' AND wait_event_type='Lock'").use { r ->
                            r.next()
                            waiting = r.getInt(1)
                        }
                    }
                    if (waiting == 0) Thread.sleep(10)
                }
                assertEquals(1, waiting)
                lock.commit()
                error(result.get(15, TimeUnit.SECONDS), 409, "TOPICS_NOT_CONFIRMED")
            } finally {
                lock.rollback()
                pool.shutdownNow()
                assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS))
            }
        }
        assertEquals("interests", body(call(subject, "/v1/me/onboarding"))["step"].asText())
        assertEquals(3, count("app.follow", "actor_id", actor))
        sql.update("UPDATE app.topic SET active=false WHERE id=ANY(?::uuid[])", ids.joinToString(",", "{", "}"))
    }

    /** 서로 다른 본문이 같은 operation으로 경합하면 하나만 승인하고 완료 경쟁도 재적용하지 않는다. */
    @Test
    fun dDifferentPayloadAndCompletionRaces() {
        val subject = authUser()
        val actor = UUID.fromString(bootstrap(subject)["userId"].asText())
        val id = topic("본문 충돌", 0)
        val op = UUID.randomUUID()
        val index = java.util.concurrent.atomic.AtomicInteger()
        val responses = concurrentLocked(actor) { call(subject, "/v1/me/follows/topic/$id", followInput(0, index.getAndIncrement() == 0, op)) }
        assertEquals(listOf(200, 409), responses.map { it.statusCode() }.sorted())
        error(responses.single { it.statusCode() == 409 }, 409, "OPERATION_CONFLICT")
        body(transition(subject, transitionInput(0, "welcome")))
        sql.update("UPDATE app.onboarding_progress SET step='membership',notification_choice='skipped' WHERE user_id=?", actor)
        val complete = transitionInput(1, "complete")
        val results = concurrentLocked(actor) { body(transition(subject, complete)) }
        assertEquals(setOf(false, true), results.map { it["replayed"].asBoolean() }.toSet())
        assertEquals("complete", body(call(subject, "/v1/me/onboarding"))["step"].asText())
        sql.update("UPDATE app.topic SET active=false WHERE id=?", id)
    }

    /** 개인 필터 저장소 장애는 guest나 빈 성공으로 바꾸지 않으며 복구 뒤 원래 결과를 유지한다. */
    @Test
    fun dPersonalFilterFailureAndReferenceProjection() {
        val subject = authUser()
        val actor = UUID.fromString(bootstrap(subject)["userId"].asText())
        val other = UUID.fromString(bootstrap(authUser())["userId"].asText())
        sql.update("UPDATE app.profile SET public_metadata=?::jsonb WHERE user_id=?", """{"reference":{"followers":"보관 숫자","evidenceRef":"synthetic","avatarBundleKey":"synthetic-avatar"}}""", other)
        val placement = UUID.randomUUID()
        sql.update("INSERT INTO app.discovery_placement(id,context_kind,slot,target_kind,writer_id,position) VALUES(?,'global','refine','writer',?,0)", placement, other)
        try {
            val response = body(call(subject, "/v1/recommendations?context=refine"))
            val candidate = response["items"][0]
            assertEquals("보관 숫자", candidate["referenceDisplay"]["followers"].asText())
            assertEquals("synthetic-avatar", candidate["avatarBundleKey"].asText())
            assertTrue(candidate["referenceDisplay"]["followingCount"].isNull)
            assertFalse(candidate.toString().contains("example.test"))
            admin("REVOKE SELECT ON app.mute FROM foundation_runtime")
            try {
                error(call(subject, "/v1/recommendations?context=refine"), 503, "FILTER_UNAVAILABLE")
            } finally {
                admin("GRANT SELECT ON app.mute TO foundation_runtime")
            }
            assertEquals(1, body(call(subject, "/v1/recommendations?context=refine"))["total"].asInt())
            assertEquals(0, count("app.follow", "actor_id", actor))
        } finally {
            sql.update("DELETE FROM app.discovery_placement WHERE id=?", placement)
        }
    }

    /** 공개 토픽은 미초기화 신원도 읽고 회원 경로의 전송·타입 오류는 공통 형식을 유지한다. */
    @Test
    fun dNewEndpointsUseStrictTransportAndIdentityBoundaries() {
        val subject = authUser()
        body(call(subject, "/v1/topics"))
        error(call(subject, "/v1/me/onboarding"), 409, "ACCOUNT_NOT_INITIALIZED")
        bootstrap(subject)
        for (path in listOf("/v1/topics", "/v1/recommendations", "/v1/me/follows", "/v1/me/onboarding")) error(call(subject, path, signed = "broken"), 401, "AUTH_INVALID")
        for (path in listOf("/v1/me/follows", "/v1/me/onboarding")) error(call(subject, path, signed = token(subject, "service")), 401, "AUTH_INVALID")
        val id = topic("입력 계약", 0)
        for (value in listOf("1-1-1-1-1", "00000000-0000-0000-0000-000000000000", "not-a-uuid")) error(call(subject, "/v1/me/follows/topic/$value", followInput(0, true)), 400, "VALIDATION_FAILED")
        val command = transitionInput(0, "welcome")
        for (input in listOf(command.dropLast(1) + ",\"nextStep\":\"interests\"}", command.replace("\"expectedVersion\":0", "\"expectedVersion\":null"), command.replace("\"expectedVersion\":0", "\"expectedVersion\":9007199254740992"), command.dropLast(1) + ",\"selectedTopicIds\":[null,null,null]}")) error(transition(subject, input), 400, "VALIDATION_FAILED")
        for ((content, input, status, code) in listOf(listOf("text/plain", command, 415, "UNSUPPORTED_MEDIA_TYPE"), listOf("application/json", " ".repeat(65537) + command, 413, "PAYLOAD_TOO_LARGE"))) {
            val req = HttpRequest.newBuilder(URI("http://127.0.0.1:$port/v1/me/onboarding/transitions")).header("Authorization", "Bearer ${token(subject)}").header("Content-Type", content as String).POST(HttpRequest.BodyPublishers.ofString(input as String)).build()
            error(client.send(req, HttpResponse.BodyHandlers.ofString()), status as Int, code as String)
        }
        sql.update("UPDATE app.topic SET active=false WHERE id=?", id)
    }

    /** 저장된 네 표시 조합에서 전이표 전체를 제품 POST와 실제 제약으로 대조한다. */
    @Test
    fun dAllPersistedFlagTransitionPairsUseProductHttp() {
        val expected = mapOf("welcome" to setOf("welcome", "interests"), "interests" to setOf("welcome", "interests", "following"), "following" to setOf("interests", "following", "notifications"), "notifications" to setOf("following", "notifications", "membership"), "membership" to setOf("notifications", "membership", "complete"))
        val ids = (1..3).map { topic("전이 행렬 $it", it) }
        var checked = 0
        for (welcome in listOf(false, true)) {
            for (membership in listOf(false, true)) {
                for ((from, base) in expected) {
                    if (from == "welcome" && !welcome || from == "membership" && !membership) continue
                    var allowed = base
                    if (!welcome) allowed = allowed - "welcome"
                    if (from == "notifications" && !membership) allowed = (allowed - "membership") + "complete"
                    for (next in expected.keys + "complete") {
                        val subject = authUser()
                        val actor = UUID.fromString(bootstrap(subject)["userId"].asText())
                        sql.update("INSERT INTO app.onboarding_progress(user_id,step,show_welcome,show_membership,notification_choice) VALUES(?,?,?,?,?)", actor, from, welcome, membership, if (from == "membership") "skipped" else null)
                        if (from == "interests" && next == "following") ids.forEach { sql.update("INSERT INTO app.follow(id,actor_id,target_kind,topic_id,active,followed_at) VALUES(?,?,'topic',?,true,CURRENT_TIMESTAMP)", UUID.randomUUID(), actor, it) }
                        val response = transition(subject, transitionInput(1, next, choice = if (from == "notifications" && next in setOf("membership", "complete")) "enabled" else null, ids = if (from == "interests" && next == "following") ids else null))
                        if (next in allowed) {
                            val current = body(response)["current"]
                            assertEquals(next, current["step"].asText())
                            assertEquals(2, current["version"].asInt())
                            assertEquals(welcome, current["showWelcome"].asBoolean())
                            assertEquals(membership, current["showMembership"].asBoolean())
                            assertEquals(1, count("app.command_receipt", "actor_id", actor))
                        } else {
                            error(response, 409, "INVALID_TRANSITION")
                            assertEquals(0, count("app.command_receipt", "actor_id", actor))
                        }
                        checked++
                    }
                }
            }
        }
        assertEquals(96, checked)
        sql.update("UPDATE app.topic SET active=false WHERE id=ANY(?::uuid[])", ids.joinToString(",", "{", "}"))
    }

    /** 최대100개·마지막 페이지·동률과 명령 키의 사용자·대상·종류 격리를 확인한다. */
    @Test
    fun dMaximumPageAndOperationScope() {
        val subject = authUser()
        val actor = UUID.fromString(bootstrap(subject)["userId"].asText())
        val ids = (1..101).map { topic("페이지 $it", it) }
        try {
            val first = body(call(subject, "/v1/topics?limit=100"))
            assertEquals(100, first["items"].size())
            assertEquals(101, first["total"].asInt())
            val last = body(call(subject, "/v1/topics?limit=100&cursor=${first["nextCursor"].asText()}"))
            assertEquals(1, last["items"].size())
            assertTrue(last["nextCursor"].isNull)
            assertEquals(first["snapshot"], last["snapshot"])
            val batch = ids.take(100).joinToString(",")
            assertEquals(100, body(call(subject, "/v1/me/follows?kind=topic&targetIds=$batch"))["items"].size())
            error(call(subject, "/v1/me/follows?kind=topic&targetIds=${ids.joinToString(",")}"), 400, "VALIDATION_FAILED")
            assertEquals(20, body(call(subject, "/v1/topics?limit=00020"))["items"].size())
            val op = UUID.randomUUID()
            val input = followInput(0, true, op)
            body(call(subject, "/v1/me/follows/topic/${ids[0]}", input))
            error(call(subject, "/v1/me/follows/topic/${ids[1]}", input), 409, "OPERATION_CONFLICT")
            body(transition(subject, transitionInput(0, "welcome", op = op)))
            val other = authUser()
            bootstrap(other)
            body(call(other, "/v1/me/follows/topic/${ids[0]}", input))
            assertEquals(2, count("app.command_receipt", "actor_id", actor))
            val explanation = sql.queryForList("EXPLAIN (FORMAT JSON) SELECT id,name,catalog_position,version FROM app.topic WHERE active ORDER BY catalog_position,id")
            assertFalse(explanation.isEmpty())
            println("Synthetic page bound: 101 topics, limit100 -> 100+1, explicit batch100; PostgreSQL ICU=" + sql.queryForObject("SELECT pg_collation_actual_version(oid) FROM pg_collation WHERE collname='en-x-icu' AND collnamespace='pg_catalog'::regnamespace", String::class.java))
        } finally {
            sql.update("UPDATE app.topic SET active=false WHERE id=ANY(?::uuid[])", ids.joinToString(",", "{", "}"))
        }
    }

    /** 같은 UUID·표시명의 세 종류를 구분하고 Publication 비활성과 무변경 승인 시각을 확인한다. */
    @Test
    fun dTypedTargetsAndPublicationLifecycle() {
        val subject = authUser()
        val actor = UUID.fromString(bootstrap(subject)["userId"].asText())
        val id = UUID.fromString(bootstrap(authUser())["userId"].asText())
        sql.update("INSERT INTO app.publication(id,name) VALUES(?,?)", id, "초기 이름")
        sql.update("INSERT INTO app.topic(id,name,publishing_search_key,catalog_position) SELECT ?,?,?,coalesce(max(catalog_position),-1)+1 FROM app.topic", id, "초기 이름", "초기이름")
        for (kind in listOf("writer", "publication", "topic")) body(call(subject, "/v1/me/follows/$kind/$id", followInput(0, true)))
        val list = body(call(subject, "/v1/me/follows"))["items"]
        assertEquals(listOf("publication", "topic", "writer"), list.map { it["target"]["kind"].asText() })
        assertTrue(list.all { it["target"]["id"].asText() == id.toString() })
        val before = sql.queryForMap("SELECT updated_at,followed_at FROM app.follow WHERE actor_id=? AND publication_id=?", actor, id)
        val noChange = body(call(subject, "/v1/me/follows/publication/$id", followInput(1, true)))
        assertEquals(2, noChange["appliedVersion"].asInt())
        assertFalse(noChange["current"]["value"]["emailEnabled"].asBoolean())
        assertEquals(before, sql.queryForMap("SELECT updated_at,followed_at FROM app.follow WHERE actor_id=? AND publication_id=?", actor, id))
        sql.update("UPDATE app.publication SET active=false,version=version+1 WHERE id=?", id)
        error(call(subject, "/v1/me/follows/publication/$id", followInput(2, true)), 404, "RESOURCE_UNAVAILABLE")
        body(call(subject, "/v1/me/follows/publication/$id", followInput(2, false)))
        assertEquals(2, body(call(subject, "/v1/me/follows"))["total"].asInt())
        sql.update("UPDATE app.topic SET active=false WHERE id=?", id)
    }

    /** 프로필 변경은 Follow와 편성 버전을 바꾸지 않아도 두 조회의 과거 페이지를 무효화한다. */
    @Test
    fun eProfileRenameInvalidatesFollowingAndRecommendationPages() {
        val subject = authUser()
        val actor = UUID.fromString(bootstrap(subject)["userId"].asText())
        val writerSubject = authUser()
        val writer = UUID.fromString(bootstrap(writerSubject)["userId"].asText())
        val other = UUID.fromString(bootstrap(authUser())["userId"].asText())
        sql.update("UPDATE app.profile SET name='Alpha' WHERE user_id=?", writer)
        sql.update("UPDATE app.profile SET name='Beta' WHERE user_id=?", other)
        val placements = listOf(UUID.randomUUID(), UUID.randomUUID())
        try {
            for ((index, id) in listOf(writer, other).withIndex()) {
                body(call(subject, "/v1/me/follows/writer/$id", followInput(0, true)))
                sql.update("INSERT INTO app.discovery_placement(id,context_kind,slot,target_kind,writer_id,position) VALUES(?,'global','refine','writer',?,?)", placements[index], id, index)
            }
            val follows = body(call(subject, "/v1/me/follows?limit=1"))
            val recommendations = body(call(subject, "/v1/recommendations?context=refine&limit=1"))
            assertEquals(writer.toString(), follows["items"][0]["target"]["id"].asText())
            assertEquals("Alpha", recommendations["items"][0]["name"].asText())
            val beforeRelations = sql.queryForList("SELECT writer_id,version,active,writer_email_enabled FROM app.follow WHERE actor_id=? ORDER BY writer_id", actor)
            val beforePlacements = sql.queryForList("SELECT id,version,position FROM app.discovery_placement WHERE id=ANY(?::uuid[]) ORDER BY id", placements.joinToString(",", "{", "}"))
            val profile = body(call(writerSubject, "/v1/me/profile"))
            val changed = body(call(writerSubject, "/v1/me/profile", """{"operationId":"${UUID.randomUUID()}","expectedVersion":${profile["version"].asLong()},"name":"Zulu","bio":"공개 소개","pronouns":[],"photoAssetId":null}"""))
            assertEquals("Zulu", changed["current"]["name"].asText())
            error(call(subject, "/v1/me/follows?limit=1&cursor=${follows["nextCursor"].asText()}"), 409, "COLLECTION_CHANGED")
            error(call(subject, "/v1/recommendations?context=refine&limit=1&cursor=${recommendations["nextCursor"].asText()}"), 409, "COLLECTION_CHANGED")
            assertEquals(other.toString(), body(call(subject, "/v1/me/follows?limit=1"))["items"][0]["target"]["id"].asText())
            val current = body(call(subject, "/v1/recommendations?context=refine"))
            assertEquals(listOf("Zulu", "Beta"), current["items"].map { it["name"].asText() })
            assertTrue(current["items"].all { it["relationship"]["active"].asBoolean() })
            assertEquals(beforeRelations, sql.queryForList("SELECT writer_id,version,active,writer_email_enabled FROM app.follow WHERE actor_id=? ORDER BY writer_id", actor))
            assertEquals(beforePlacements, sql.queryForList("SELECT id,version,position FROM app.discovery_placement WHERE id=ANY(?::uuid[]) ORDER BY id", placements.joinToString(",", "{", "}")))
        } finally {
            sql.update("DELETE FROM app.discovery_placement WHERE id=ANY(?::uuid[])", placements.joinToString(",", "{", "}"))
        }
    }

    /** 추천 종류별 응답은 명시 배치·현재 상태·보관 표시를 유지하고 미배치 토픽을 추가하지 않는다. */
    @Test
    fun eRecommendationKindsUseCatalogAndCurrentReferences() {
        val subject = authUser()
        bootstrap(subject)
        val topicId = topic("추천 토픽", 0)
        val unplaced = topic("미배치 토픽", 1)
        val publication = UUID.randomUUID()
        sql.update("UPDATE app.topic SET reference_labels=?::jsonb WHERE id=?", """{"followers":"보관 10","storyCount":"보관 20","evidenceRef":"synthetic-topic"}""", topicId)
        sql.update("INSERT INTO app.publication(id,name,reference_labels) VALUES(?,?,?::jsonb)", publication, "추천 발행물", """{"followers":"보관 30","evidenceRef":"synthetic-publication"}""")
        val placements = listOf(UUID.randomUUID(), UUID.randomUUID())
        sql.update("INSERT INTO app.discovery_placement(id,context_kind,slot,target_kind,topic_id,position) VALUES(?,'global','onboarding','topic',?,0)", placements[0], topicId)
        sql.update("INSERT INTO app.discovery_placement(id,context_kind,slot,target_kind,publication_id,position) VALUES(?,'global','onboarding','publication',?,1)", placements[1], publication)
        try {
            val guest = body(call(subject, "/v1/recommendations?context=onboarding", signed = ""))
            assertEquals(listOf("topic", "publication"), guest["items"].map { it["target"]["kind"].asText() })
            assertEquals(2, guest["total"].asInt())
            assertTrue(guest["items"].all { !it["relationship"]["active"].asBoolean() && it["relationship"]["version"].asLong() == 0L })
            val topicResponse = body(call(subject, "/v1/recommendations?context=onboarding&kind=topics"))
            val item = topicResponse["items"].single()
            assertEquals(topicId.toString(), item["target"]["id"].asText())
            assertTrue(item["bio"].isNull && item["photoAssetId"].isNull && item["avatarBundleKey"].isNull)
            assertEquals("보관 20", item["referenceDisplay"]["storyCount"].asText())
            assertFalse(item["referenceDisplay"].has("memberSince"))
            val pub = body(call(subject, "/v1/recommendations?context=onboarding&kind=publications"))["items"].single()
            assertEquals(publication.toString(), pub["target"]["id"].asText())
            assertTrue(pub["referenceDisplay"]["followingCount"].isNull)
            assertEquals(0, body(call(subject, "/v1/recommendations?context=onboarding&kind=writers"))["total"].asInt())
            body(call(subject, "/v1/me/follows/topic/$topicId", followInput(0, true)))
            assertTrue(body(call(subject, "/v1/recommendations?context=onboarding&kind=topics"))["items"][0]["relationship"]["active"].asBoolean())
            val first = body(call(subject, "/v1/recommendations?context=onboarding&limit=1"))
            error(call(subject, "/v1/recommendations?context=explore&limit=1&cursor=${first["nextCursor"].asText()}"), 400, "INVALID_CURSOR")
            sql.update("UPDATE app.topic SET active=false,version=version+1 WHERE id=?", topicId)
            error(call(subject, "/v1/recommendations?context=onboarding&limit=1&cursor=${first["nextCursor"].asText()}"), 409, "COLLECTION_CHANGED")
            assertEquals(0, body(call(subject, "/v1/recommendations?context=onboarding&kind=topics"))["total"].asInt())
            assertEquals(1, body(call(subject, "/v1/me/follows?kind=topic"))["total"].asInt())
            body(call(subject, "/v1/me/follows/topic/$topicId", followInput(1, false)))
        } finally {
            sql.update("DELETE FROM app.discovery_placement WHERE id=ANY(?::uuid[])", placements.joinToString(",", "{", "}"))
            sql.update("UPDATE app.topic SET active=false WHERE id=ANY(?::uuid[])", listOf(topicId, unplaced).joinToString(",", "{", "}"))
        }
    }

    /** 운영 import 대신 시험 전용 토픽 원본만 명시적으로 준비한다. */
    private fun topic(name: String, position: Int): UUID {
        val id = UUID.randomUUID()
        val rank = sql.queryForObject("SELECT coalesce(max(catalog_position),-1)+1 FROM app.topic", Int::class.java)!!
        sql.update("INSERT INTO app.topic(id,name,publishing_search_key,catalog_position) VALUES (?,?,?,?)", id, name, name, rank)
        return id
    }

    /** 실제 HTTP 표본 전체를 기존 OpenAPI와 검사하고 의도적 반례도 거절되는지 확인한다. */
    private fun verifyOpenApi() {
        val process = ProcessBuilder("node", "validation/onboarding-contract.cjs").directory(java.io.File(System.getProperty("project.root"))).redirectErrorStream(true).start()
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
                "path" to if (path.startsWith("/v1/me/follows/")) "/v1/me/follows/{kind}/{targetId}" else path.substringBefore('?'),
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
class OnboardingTestApplication
