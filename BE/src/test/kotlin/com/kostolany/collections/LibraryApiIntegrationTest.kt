package com.kostolany.collections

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
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/** 제품 Controller와 application을 실제 HTTP·서명·전용 PostgreSQL에 연결한다. */
@Tag("integration")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class LibraryApiIntegrationTest {
    private val friendKey = java.security.SecureRandom().generateSeed(32)
    private val rotatedKey = java.security.SecureRandom().generateSeed(32)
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
            if (observations.isNotEmpty()) verifyOpenApi()
        } finally {
            if (::context.isInitialized) context.close()
            authServer.stop(0)
            workers.shutdownNow()
            workers.awaitTermination(5, TimeUnit.SECONDS)
            if (::db.isInitialized) db.close()
        }
    }

    /** 기본 목록의 무행 소속과 전체 소속 조회는 업무 행이나 receipt를 생성하지 않는다. */
    @Test
    fun aReadingAndMembershipsDoNotWrite() {
        val user = member()
        val before = sql.queryForObject("SELECT count(*) FROM app.command_receipt", Int::class.java)
        val story = UUID.randomUUID()
        val page = body(call(user.first, "/v1/me/lists?storyId=$story"))
        assertEquals("reading", page["items"][0]["kind"].asText())
        assertEquals(1, page["memberships"][0]["compositionVersion"].asInt())
        assertEquals(0, page["memberships"][0]["itemVersion"].asInt())
        val summary = body(call(user.first, "/v1/me/story-memberships/query", """{"storyIds":["$story"]}""", "POST"))
        assertFalse(summary["items"][0]["bookmarked"].asBoolean())
        assertEquals(before, sql.queryForObject("SELECT count(*) FROM app.command_receipt", Int::class.java))
    }

    /** 비공개 기본 목록은 방문자가 읽을 수 없고 공개 투영도 소유권을 우회하지 않는다. */
    @Test
    fun aPrivateOwnershipAndStrictInputs() {
        val user = member()
        val id = body(call(user.first, "/v1/me/lists"))["items"][0]["id"].asText()
        body(call(user.first, "/v1/lists/$id"))
        error(call(null, "/v1/lists/$id"), 404, "RESOURCE_UNAVAILABLE")
        error(call(member().first, "/v1/lists/$id/items?projection=ids"), 404, "RESOURCE_UNAVAILABLE")
        error(call(user.first, "/v1/me/lists?limit=2&limit=3"), 400, "VALIDATION_FAILED")
        error(call(user.first, "/v1/me/lists?actor=${user.second}"), 400, "VALIDATION_FAILED")
        val story = UUID.randomUUID()
        error(call(user.first, "/v1/me/story-memberships/query", """{"storyIds":["$story","$story"]}""", "POST"), 400, "VALIDATION_FAILED")
    }
    /** 원본 DDL을 만족하는 합성 글을 준비하며 제품 생성 API로 집계하지 않는다. */

    /** 공개 목록과 개인 목록의 Unlisted 노출 및 차단 후 자기 메모 보존을 구분한다. */
    @Test
    fun aPublicAndLibraryViewsUseDifferentVisibility() {
        val owner = member()
        val author = member()
        val publicStory = story(author.second).first
        val unlisted = story(author.second, visibility = "unlisted").first
        val id = fixtureList(owner.second)
        fixtureItem(id, publicStory, 0, "보존 메모")
        fixtureItem(id, unlisted, 1, "비공개 경로 메모")
        assertEquals(2, body(call(owner.first, "/v1/lists/$id"))["itemCount"].asInt())
        assertEquals(1, body(call(null, "/v1/lists/$id"))["itemCount"].asInt())
        assertEquals(1, body(call(owner.first, "/v1/lists/$id/items?view=public"))["items"].size())
        assertEquals(2, body(call(author.first, "/v1/lists/$id/items?view=public"))["items"].size())
        error(call(author.first, "/v1/lists/$id/items?projection=ids"), 403, "FORBIDDEN")
        body(call(owner.first, "/v1/me/blocks/${author.second}", """{"operationId":"${UUID.randomUUID()}","expectedVersion":0,"blocked":true}"""))
        val hidden = body(call(owner.first, "/v1/lists/$id/items"))["items"]
        assertEquals(2, hidden.size())
        assertTrue(hidden[0]["story"].isNull)
        assertEquals("보존 메모", hidden[0]["note"].asText())
        assertEquals(2, body(call(owner.first, "/v1/lists/$id/items?projection=ids"))["items"].size())
        val memberships = body(call(owner.first, "/v1/me/story-memberships/query", """{"storyIds":["$unlisted","$publicStory"]}""", "POST"))["items"]
        assertTrue(memberships.all { it["bookmarked"].asBoolean() })
        assertEquals(unlisted.toString(), memberships[0]["storyId"].asText())
    }

    /** 실제 저장 관계의 공개 세대와 개인 버전은 보관 숫자와 합산하지 않는다. */
    @Test
    fun aSavedEpochAndPageInvalidation() {
        val owner = member()
        val viewer = member()
        val id = fixtureList(owner.second)
        val second = fixtureList(owner.second)
        sql.update("INSERT INTO app.saved_list(saver_id,list_id,active,saved_public_epoch,saved_at,version) VALUES(?,?,true,1,clock_timestamp(),3)", viewer.second, id)
        val value = body(call(viewer.first, "/v1/lists/$id"))
        assertTrue(value["saved"].asBoolean())
        assertEquals(3, value["savedVersion"].asInt())
        assertEquals(1, value["saveCount"].asInt())
        sql.update("UPDATE app.story_list SET public_epoch=2 WHERE id=?", id)
        val stale = body(call(viewer.first, "/v1/lists/$id"))
        assertFalse(stale["saved"].asBoolean())
        assertEquals(3, stale["savedVersion"].asInt())
        val page = body(call(owner.first, "/v1/me/lists?limit=1"))
        val cursor = page["nextCursor"].asText()
        body(call(owner.first, "/v1/me/lists?limit=1&cursor=$cursor"))
        error(call(viewer.first, "/v1/me/lists?limit=1&cursor=$cursor"), 400, "INVALID_CURSOR")
        sql.update("UPDATE app.story_list SET description='변경',version=version+1 WHERE id=?", second)
        error(call(owner.first, "/v1/me/lists?limit=1&cursor=$cursor"), 409, "COLLECTION_CHANGED")
    }

    /** 합성 목록은 시험에만 삽입하고 제품 생성 동작과 구분한다. */
    private fun fixtureList(owner: UUID, visibility: String = "public"): UUID {
        val id = UUID.randomUUID()
        sql.update("INSERT INTO app.story_list(id,owner_user_id,kind,name,name_key,description,visibility) VALUES(?,?,'custom',?,?,'',?)", id, owner, "목록 $id", "목록 $id", visibility)
        return id
    }

    /** 저장된 메모와 순서는 제외된 편집 API 대신 합성 기존 자료로 준비한다. */
    private fun fixtureItem(list: UUID, story: UUID, position: Int, note: String? = null) {
        sql.update("INSERT INTO app.list_item(list_id,story_id,incarnation,position,note) VALUES(?,?,?,?,?)", list, story, UUID.randomUUID(), position, note)
    }

    /** 이름은 정규 입력으로 재전송되고 성공 후 재조회에도 같은 목록 식별자를 반환한다. */
    @Test
    fun bCreateNormalizationReplayAndIsolation() {
        val user = member()
        val op = UUID.randomUUID()
        val first = body(call(user.first, "/v1/me/lists", mapper.writeValueAsString(mapOf("operationId" to op, "name" to "\uFEFF가\u00A0  목록 ", "description" to " 가\n ")), "POST"))
        val value = first["current"]["value"]
        assertEquals("가 목록", value["name"].asText())
        assertEquals(" 가\n ", value["description"].asText())
        val replay = body(call(user.first, "/v1/me/lists", mapper.writeValueAsString(mapOf("operationId" to op, "name" to "가 목록", "description" to " 가\n ", "visibility" to "public")), "POST"))
        assertTrue(replay["replayed"].asBoolean())
        assertEquals(value["id"], replay["current"]["value"]["id"])
        error(call(user.first, "/v1/me/lists", """{"operationId":"$op","name":"다른 이름"}""", "POST"), 409, "OPERATION_CONFLICT")
        error(call(user.first, "/v1/me/lists", """{"operationId":"${UUID.randomUUID()}","name":"가 목록"}""", "POST"), 409, "LIST_NAME_CONFLICT")
        body(call(member().first, "/v1/me/lists", """{"operationId":"$op","name":"가 목록"}""", "POST"))
    }

    /** 예약어와 명시 null은 거절하고 코드 포인트 경계의 이모지 이름은 보존한다. */
    @Test
    fun bCreateInputBoundaries() {
        val user = member()
        for (name in listOf(" Reading\u00A0LIST ", "읽기 목록", " ", "😀".repeat(61))) error(call(user.first, "/v1/me/lists", mapper.writeValueAsString(mapOf("operationId" to UUID.randomUUID(), "name" to name)), "POST"), 400, "VALIDATION_FAILED")
        body(call(user.first, "/v1/me/lists", mapper.writeValueAsString(mapOf("operationId" to UUID.randomUUID(), "name" to "😀".repeat(60))), "POST"))
        for (extra in listOf("\"description\":null", "\"visibility\":null", "\"owner\":\"${user.second}\"")) error(call(user.first, "/v1/me/lists", """{"operationId":"${UUID.randomUUID()}","name":"이름",$extra}""", "POST"), 400, "VALIDATION_FAILED")
    }

    /** 독립 HTTP 요청의 동명 생성 경합은 하나의 목록만 확정한다. */
    @Test
    fun bConcurrentNameCreation() {
        val user = member()
        val barrier = java.util.concurrent.CyclicBarrier(2)
        val results = (1..2).map {
            workers.submit<HttpResponse<String>> {
                barrier.await(5, TimeUnit.SECONDS)
                call(user.first, "/v1/me/lists", """{"operationId":"${UUID.randomUUID()}","name":"동시 이름"}""", "POST")
            }
        }.map { it.get(15, TimeUnit.SECONDS) }
        assertEquals(listOf(200, 409), results.map { it.statusCode() }.sorted())
        assertEquals(1, sql.queryForObject("SELECT count(*) FROM app.story_list WHERE owner_user_id=? AND name_key='동시 이름'", Int::class.java, user.second))
    }

    /** 추가·같은 상태 승인·일반 제거는 버전 단위와 기존 메모 보존을 각각 따른다. */
    @Test
    fun cAddSameStateAndHeaderRemove() {
        val user = member()
        val story = story(member().second).first
        val list = fixtureList(user.second)
        val op = UUID.randomUUID()
        val first = body(add(user.first, list, story, 1, op))
        val item = first["current"]["value"]["item"]
        sql.update("UPDATE app.list_item SET note='개인 메모',version=2 WHERE list_id=?", list)
        val before = body(call(user.first, "/v1/lists/$list"))
        val same = body(add(user.first, list, story, 2))["current"]["value"]
        assertEquals(3, same["version"].asInt())
        assertEquals(2, same["compositionVersion"].asInt())
        assertEquals(item["incarnation"], same["item"]["incarnation"])
        assertEquals("개인 메모", same["item"]["note"].asText())
        val after = body(call(user.first, "/v1/lists/$list"))
        assertEquals(before["updatedAt"], after["updatedAt"])
        assertEquals(1, after["metadataVersion"].asInt())
        val removalOp = UUID.randomUUID()
        val removed = body(remove(user.first, list, story, 2, UUID.fromString(item["incarnation"].asText()), operation = removalOp))
        assertTrue(removed["current"]["value"]["removalId"].isNull)
        assertTrue(removed["current"]["value"]["item"].isNull)
        assertTrue(body(add(user.first, list, story, 1, op))["current"]["value"]["item"].isNull)
        assertEquals(0, sql.queryForObject("SELECT count(*) FROM app.list_item_removal WHERE list_id=?", Int::class.java, list))
        assertTrue(body(remove(user.first, list, story, 2, UUID.fromString(item["incarnation"].asText()), operation = removalOp))["replayed"].asBoolean())
    }

    /** 스코프 제거는 메모와 실제 이웃을 보존하고 차단된 원문도 개인 목록에서 제거할 수 있다. */
    @Test
    fun cScopedRemovalAndCurrentAccess() {
        val user = member()
        val author = member()
        val ids = (1..3).map { story(author.second).first }
        val list = fixtureList(user.second)
        ids.forEachIndexed { index, id -> fixtureItem(list, id, index, "메모 $index") }
        val scope = scope(user.first)
        body(call(user.first, "/v1/me/blocks/${author.second}", """{"operationId":"${UUID.randomUUID()}","expectedVersion":0,"blocked":true}"""))
        error(add(user.first, list, story(author.second).first, 1), 404, "RESOURCE_UNAVAILABLE")
        val incarnation = sql.queryForObject("SELECT incarnation FROM app.list_item WHERE list_id=? AND story_id=?", UUID::class.java, list, ids[1])!!
        val result = body(remove(user.first, list, ids[1], 1, incarnation, scope))["current"]["value"]
        val removal = UUID.fromString(result["removalId"].asText())
        assertEquals("메모 1", sql.queryForObject("SELECT note_snapshot FROM app.list_item_removal WHERE id=?", String::class.java, removal))
        assertEquals(ids[0], sql.queryForObject("SELECT previous_story_id FROM app.list_item_removal WHERE id=?", UUID::class.java, removal))
        assertEquals(ids[2], sql.queryForObject("SELECT next_story_id FROM app.list_item_removal WHERE id=?", UUID::class.java, removal))
        assertEquals(listOf(0, 1), sql.queryForList("SELECT position FROM app.list_item WHERE list_id=? ORDER BY position", Int::class.java, list))
        body(call(user.first, "/v1/me/library-scopes/$scope", """{"operationId":"${UUID.randomUUID()}","expectedVersion":1,"state":"ended"}"""))
        assertEquals("ended", sql.queryForObject("SELECT state FROM app.list_item_removal WHERE id=?", String::class.java, removal))
        assertEquals(0, sql.queryForObject("SELECT num_nonnulls(note_snapshot,previous_story_id,next_story_id,original_index) FROM app.list_item_removal WHERE id=?", Int::class.java, removal))
    }

    /** 독립 목록 성공은 보존되고 구성 CAS와 incarnation 오류는 쓰기를 남기지 않는다. */
    @Test
    fun cCompositionAndIncarnationAreIndependent() {
        val user = member()
        val story = story(member().second).first
        val first = fixtureList(user.second)
        val second = fixtureList(user.second)
        body(add(user.first, first, story, 1))
        body(add(user.first, second, story, 1))
        error(add(user.first, first, story, 1), 409, "COMPOSITION_CHANGED")
        error(remove(user.first, first, story, 2, UUID.randomUUID()), 409, "ITEM_CHANGED")
        assertEquals(2, body(call(user.first, "/v1/me/story-memberships/query", """{"storyIds":["$story"]}""", "POST"))["items"][0]["memberships"].size())
        error(call(user.first, "/v1/lists/$first/items/$story", "{}", "DELETE"), 400, "VALIDATION_FAILED")
        error(call(user.first, "/v1/lists/$first/items/$story", method = "DELETE"), 400, "VALIDATION_FAILED")
    }

    /** 추가 명령은 매번 고정한 operation과 구성 버전을 전송한다. */
    private fun add(subject: UUID, list: UUID, story: UUID, version: Long, operation: UUID = UUID.randomUUID()): HttpResponse<String> = call(subject, "/v1/lists/$list/items/$story", """{"operationId":"$operation","expectedCompositionVersion":$version,"present":true}""")

    /** 제거는 본문 없이 기존 헤더로만 전송하고 scope 생략을 그대로 보존한다. */
    private fun remove(subject: UUID, list: UUID, story: UUID, version: Long, incarnation: UUID, scope: UUID? = null, operation: UUID = UUID.randomUUID()): HttpResponse<String> = call(subject, "/v1/lists/$list/items/$story", method = "DELETE", headers = mapOf("Idempotency-Key" to operation.toString(), "X-Expected-Composition-Version" to version.toString(), "X-Item-Incarnation" to incarnation.toString()) + (scope?.let { mapOf("X-Library-Scope-Id" to it.toString()) } ?: emptyMap()))

    /** 실제 제품 수명 시작 명령으로 현재 인증 세션에 결속한다. */
    private fun scope(subject: UUID): UUID {
        val id = UUID.randomUUID()
        body(call(subject, "/v1/me/library-scopes/$id", """{"operationId":"${UUID.randomUUID()}","expectedVersion":0,"state":"active"}"""))
        return id
    }

    /** 특정 제거는 메모와 이웃을 복구하고 새 incarnation으로 한 번만 삽입한다. */
    @Test
    fun dRestoreNeighborsNotesAndOldReplay() {
        val user = member()
        val list = fixtureList(user.second)
        val ids = (1..3).map { story(member().second).first }
        ids.forEachIndexed { index, id -> fixtureItem(list, id, index, "메모 $index") }
        val scope = scope(user.first)
        val old = sql.queryForObject("SELECT incarnation FROM app.list_item WHERE list_id=? AND story_id=?", UUID::class.java, list, ids[1])!!
        val removal = UUID.fromString(body(remove(user.first, list, ids[1], 1, old, scope))["current"]["value"]["removalId"].asText())
        val added = story(member().second).first
        body(add(user.first, list, added, 2))
        val operation = UUID.randomUUID()
        val restored = body(restore(user.first, list, removal, scope, operation))["current"]["value"]
        assertEquals("메모 1", restored["item"]["note"].asText())
        assertNotEquals(old.toString(), restored["item"]["incarnation"].asText())
        assertEquals(ids + added, sql.queryForList("SELECT story_id FROM app.list_item WHERE list_id=? ORDER BY position", UUID::class.java, list))
        assertEquals(0, sql.queryForObject("SELECT num_nonnulls(note_snapshot,previous_story_id,next_story_id,original_index) FROM app.list_item_removal WHERE id=?", Int::class.java, removal))
        assertTrue(body(restore(user.first, list, removal, scope, operation))["replayed"].asBoolean())
        val again = body(restore(user.first, list, removal, scope))
        assertEquals(4, again["appliedVersion"].asInt())
        assertEquals(4, again["current"]["value"]["version"].asInt())
        body(call(user.first, "/v1/me/library-scopes/$scope", """{"operationId":"${UUID.randomUUID()}","expectedVersion":1,"state":"ended"}"""))
        assertTrue(body(restore(user.first, list, removal, scope, operation))["replayed"].asBoolean())
        error(restore(user.first, list, removal, scope), 409, "SCOPE_ENDED")
    }

    /** 새 추가가 선행하면 옛 제거의 원문을 지우고 늦은 Undo가 새 메모를 덮지 못한다. */
    @Test
    fun dNewAddInvalidatesUndoAndSessionBinding() {
        val user = member()
        val list = fixtureList(user.second)
        val story = story(member().second).first
        fixtureItem(list, story, 0, "옛 메모")
        val scope = scope(user.first)
        val old = sql.queryForObject("SELECT incarnation FROM app.list_item WHERE list_id=?", UUID::class.java, list)!!
        val removal = UUID.fromString(body(remove(user.first, list, story, 1, old, scope))["current"]["value"]["removalId"].asText())
        body(add(user.first, list, story, 2))
        sql.update("UPDATE app.list_item SET note='새 메모' WHERE list_id=?", list)
        error(restore(user.first, list, removal, scope), 409, "UNDO_INVALIDATED")
        assertEquals("새 메모", sql.queryForObject("SELECT note FROM app.list_item WHERE list_id=?", String::class.java, list))
        val input = """{"operationId":"${UUID.randomUUID()}","removalId":"$removal","scopeId":"$scope"}"""
        error(call(user.first, "/v1/lists/$list/item-restorations", input, "POST", signed = token(user.first, session = UUID.randomUUID())), 404, "RESOURCE_UNAVAILABLE")
        error(call(member().first, "/v1/lists/$list/item-restorations", input, "POST"), 404, "RESOURCE_UNAVAILABLE")
    }

    /** 이웃 일부나 전체가 없어도 현재 길이와 남은 이웃으로 복구 위치를 정한다. */
    @Test
    fun dRestoreFallbacksPreserveOtherIncarnations() {
        for (mode in listOf("previous", "index")) {
            val user = member()
            val list = fixtureList(user.second)
            val ids = (1..3).map { story(user.second).first }
            ids.forEachIndexed { index, id -> fixtureItem(list, id, index) }
            val scope = scope(user.first)
            val old = sql.queryForObject("SELECT incarnation FROM app.list_item WHERE list_id=? AND story_id=?", UUID::class.java, list, ids[1])!!
            val removal = UUID.fromString(body(remove(user.first, list, ids[1], 1, old, scope))["current"]["value"]["removalId"].asText())
            val next = sql.queryForObject("SELECT incarnation FROM app.list_item WHERE list_id=? AND story_id=?", UUID::class.java, list, ids[2])!!
            body(remove(user.first, list, ids[2], 2, next))
            if (mode == "index") {
                val previous = sql.queryForObject("SELECT incarnation FROM app.list_item WHERE list_id=?", UUID::class.java, list)!!
                body(remove(user.first, list, ids[0], 3, previous))
            }
            val restored = body(restore(user.first, list, removal, scope))["current"]["value"]["item"]
            assertEquals(if (mode == "previous") 1 else 0, restored["position"].asInt())
        }
    }

    /** 복구 명령은 클라이언트 메모나 구성 버전 없이 제거 근거만 사용한다. */
    private fun restore(subject: UUID, list: UUID, removal: UUID, scope: UUID, operation: UUID = UUID.randomUUID()): HttpResponse<String> = call(subject, "/v1/lists/$list/item-restorations", """{"operationId":"$operation","removalId":"$removal","scopeId":"$scope"}""", "POST")

    /** 실제 목록 HTTP 표본과 기존 스키마를 검사하고 작은 위반 반례도 실행한다. */
    private fun verifyOpenApi() {
        val file = java.io.File("build/reports/library-http-samples.json")
        mapper.writeValue(file, observations.toList())
        val process = ProcessBuilder("node", "validation/library-contract.cjs").redirectInput(file).redirectErrorStream(true).start()
        val output = process.inputStream.bufferedReader().readText()
        assertTrue(process.waitFor(30, TimeUnit.SECONDS))
        java.io.File("build/reports/library-contract-result.txt").writeText(output)
        assertEquals(0, process.exitValue(), output)
    }

    /** 성공 표식 쓰기가 실패하면 생성·추가·제거·복구 원본 모두 이전 상태로 돌아간다. */
    @Test
    fun eReceiptFailureRollsBackEveryCommand() {
        val user = member()
        val list = fixtureList(user.second)
        val story = story(member().second).first
        val scope = scope(user.first)
        failReceipt { call(user.first, "/v1/me/lists", """{"operationId":"${UUID.randomUUID()}","name":"롤백 목록"}""", "POST") }
        assertEquals(0, sql.queryForObject("SELECT count(*) FROM app.story_list WHERE owner_user_id=? AND name='롤백 목록'", Int::class.java, user.second))
        failReceipt { add(user.first, list, story, 1) }
        assertEquals(0, sql.queryForObject("SELECT count(*) FROM app.list_item WHERE list_id=?", Int::class.java, list))
        val first = body(add(user.first, list, story, 1))["current"]["value"]["item"]
        val incarnation = UUID.fromString(first["incarnation"].asText())
        failReceipt { remove(user.first, list, story, 2, incarnation, scope) }
        assertEquals(incarnation, sql.queryForObject("SELECT incarnation FROM app.list_item WHERE list_id=?", UUID::class.java, list))
        assertEquals(0, sql.queryForObject("SELECT count(*) FROM app.list_item_removal WHERE list_id=?", Int::class.java, list))
        val removal = UUID.fromString(body(remove(user.first, list, story, 2, incarnation, scope))["current"]["value"]["removalId"].asText())
        failReceipt { restore(user.first, list, removal, scope) }
        assertEquals("active", sql.queryForObject("SELECT state FROM app.list_item_removal WHERE id=?", String::class.java, removal))
        assertEquals(0, sql.queryForObject("SELECT count(*) FROM app.list_item WHERE list_id=?", Int::class.java, list))
        assertEquals(3, sql.queryForObject("SELECT version FROM app.story_list WHERE id=?", Int::class.java, list))
        body(restore(user.first, list, removal, scope))
    }

    /** 제거 근거의 저장 실패도 목록 구성과 기존 메모를 변경하지 않는다. */
    @Test
    fun eRemovalFailureDoesNotDeleteItem() {
        val user = member()
        val list = fixtureList(user.second)
        val story = story(user.second).first
        fixtureItem(list, story, 0, "원래 메모")
        val scope = scope(user.first)
        val incarnation = sql.queryForObject("SELECT incarnation FROM app.list_item WHERE list_id=?", UUID::class.java, list)!!
        admin("CREATE FUNCTION app.list_test_reject() RETURNS trigger LANGUAGE plpgsql AS 'BEGIN RAISE EXCEPTION USING ERRCODE=''23514'', MESSAGE=''synthetic failure''; END'; CREATE TRIGGER list_test_reject BEFORE INSERT ON app.list_item_removal FOR EACH ROW EXECUTE FUNCTION app.list_test_reject()")
        try {
            error(remove(user.first, list, story, 1, incarnation, scope), 500, "INTERNAL_ERROR")
        } finally {
            admin("DROP TRIGGER list_test_reject ON app.list_item_removal; DROP FUNCTION app.list_test_reject()")
        }
        assertEquals("원래 메모", sql.queryForObject("SELECT note FROM app.list_item WHERE list_id=?", String::class.java, list))
        assertEquals(1, sql.queryForObject("SELECT version FROM app.story_list WHERE id=?", Int::class.java, list))
    }

    /** 버전 상한 직전 승인은 성공하고 상한의 새 명령은 거절하되 과거 성공은 확인한다. */
    @Test
    fun eVersionLimitAndReplay() {
        val user = member()
        val list = fixtureList(user.second)
        val story = story(user.second).first
        val maximum = 9007199254740991L
        sql.update("UPDATE app.story_list SET version=?,composition_version=? WHERE id=?", maximum - 1, maximum - 1, list)
        val operation = UUID.randomUUID()
        assertEquals(maximum, body(add(user.first, list, story, maximum - 1, operation))["appliedVersion"].asLong())
        error(add(user.first, list, story, maximum), 409, "VERSION_EXHAUSTED")
        assertTrue(body(add(user.first, list, story, maximum - 1, operation))["replayed"].asBoolean())
        assertEquals(maximum, sql.queryForObject("SELECT version FROM app.story_list WHERE id=?", Long::class.java, list))
    }

    /** 본인 삭제 표식은 과거 내용 없이 반환하고 다른 사람의 비공개 목록은 숨긴다. */
    @Test
    fun eDeletedAndUnavailableCurrent() {
        val user = member()
        val operation = UUID.randomUUID()
        val input = """{"operationId":"$operation","name":"삭제 표식"}"""
        val created = body(call(user.first, "/v1/me/lists", input, "POST"))
        val list = UUID.fromString(created["current"]["value"]["id"].asText())
        sql.update("UPDATE app.story_list SET name=NULL,name_key=NULL,description=NULL,deleted_at=clock_timestamp(),version=version+1,public_epoch=public_epoch+1 WHERE id=?", list)
        val replay = body(call(user.first, "/v1/me/lists", input, "POST"))
        assertEquals("deleted", replay["current"]["status"].asText())
        assertFalse(replay["current"].has("value"))
        error(call(user.first, "/v1/lists/$list"), 404, "RESOURCE_UNAVAILABLE")
        val privateList = fixtureList(user.second, "private")
        error(add(member().first, privateList, story(user.second).first, 1), 404, "RESOURCE_UNAVAILABLE")
    }

    /** 실제 전체 소속 union은 관련 글 카드의 bookmarked 상태와 제거 후 재조회에 반영된다. */
    @Test
    fun eSavedUnionConnectsRelatedCards() {
        val user = member()
        val author = member()
        val base = story(author.second).first
        val target = story(author.second).first
        sql.update("INSERT INTO app.discovery_placement(id,context_kind,context_story_id,slot,target_kind,story_id,position) VALUES(?,'story',?,'related','story',?,0)", UUID.randomUUID(), base, target)
        val lists = listOf(fixtureList(user.second), fixtureList(user.second))
        val first = body(add(user.first, lists[0], target, 1))["current"]["value"]["item"]
        body(add(user.first, lists[1], target, 1))
        val path = "/v1/stories/$base/related-stories?section=related"
        assertTrue(body(call(user.first, path))["items"][0]["bookmarked"].asBoolean())
        body(remove(user.first, lists[0], target, 2, UUID.fromString(first["incarnation"].asText())))
        assertTrue(body(call(user.first, path))["items"][0]["bookmarked"].asBoolean())
        val second = sql.queryForObject("SELECT incarnation FROM app.list_item WHERE list_id=?", UUID::class.java, lists[1])!!
        body(remove(user.first, lists[1], target, 2, second))
        assertFalse(body(call(user.first, path))["items"][0]["bookmarked"].asBoolean())
    }

    /** 같은 명령과 경쟁 구성 명령은 실제 독립 연결의 actor 대기 후 한 상태로 수렴한다. */
    @Test
    fun eConcurrentAddAndOperationConflict() {
        for (mode in listOf("same", "payload", "version")) {
            val user = member()
            val list = fixtureList(user.second)
            val first = story(user.second).first
            val second = if (mode == "same") first else story(user.second).first
            val operation = UUID.randomUUID()
            val results = concurrent(user.second, listOf({ add(user.first, list, first, 1, operation) }, { add(user.first, list, second, 1, if (mode == "version") UUID.randomUUID() else operation) }))
            assertEquals(if (mode == "same") listOf(200, 200) else listOf(200, 409), results.map { it.statusCode() }.sorted())
            if (mode != "same") assertEquals(if (mode == "payload") "OPERATION_CONFLICT" else "COMPOSITION_CHANGED", mapper.readTree(results.first { it.statusCode() == 409 }.body())["code"].asText())
            assertEquals(1, sql.queryForObject("SELECT count(*) FROM app.list_item WHERE list_id=?", Int::class.java, list))
        }
    }

    /** 서로 다른 복구 명령의 실제 경합도 새 incarnation 하나만 만들고 같은 승인 결과를 확인한다. */
    @Test
    fun eConcurrentRestorationsInsertOnce() {
        val user = member()
        val list = fixtureList(user.second)
        val story = story(user.second).first
        fixtureItem(list, story, 0, "복구 메모")
        val scope = scope(user.first)
        val incarnation = sql.queryForObject("SELECT incarnation FROM app.list_item WHERE list_id=?", UUID::class.java, list)!!
        val removal = UUID.fromString(body(remove(user.first, list, story, 1, incarnation, scope))["current"]["value"]["removalId"].asText())
        val results = concurrent(user.second, listOf({ restore(user.first, list, removal, scope) }, { restore(user.first, list, removal, scope) }))
        val values = results.map { body(it) }
        assertEquals(values[0]["appliedVersion"], values[1]["appliedVersion"])
        assertEquals(values[0]["current"]["value"]["item"]["incarnation"], values[1]["current"]["value"]["item"]["incarnation"])
        assertEquals(1, sql.queryForObject("SELECT count(*) FROM app.list_item WHERE list_id=?", Int::class.java, list))
    }

    /** 종료가 원본 잠금을 먼저 확보하면 실제 대기한 제거와 복구는 새 명령으로 확정되지 않는다. */
    @Test
    fun eScopeEndPrecedesWaitingRemoveAndRestore() {
        for (mode in listOf("remove", "restore")) {
            val user = member()
            val list = fixtureList(user.second)
            val story = story(user.second).first
            fixtureItem(list, story, 0, "수명 메모")
            val scope = scope(user.first)
            val incarnation = sql.queryForObject("SELECT incarnation FROM app.list_item WHERE list_id=?", UUID::class.java, list)!!
            val removal = if (mode == "restore") UUID.fromString(body(remove(user.first, list, story, 1, incarnation, scope))["current"]["value"]["removalId"].asText()) else null
            val result = ordered("library_undo_scope", "UPDATE", "WHEN (NEW.state='ended')", { call(user.first, "/v1/me/library-scopes/$scope", """{"operationId":"${UUID.randomUUID()}","expectedVersion":1,"state":"ended"}""") }, { if (removal == null) remove(user.first, list, story, 1, incarnation, scope) else restore(user.first, list, removal, scope) })
            body(result.first)
            error(result.second, 409, "SCOPE_ENDED")
            assertEquals(if (mode == "remove") 1 else 0, sql.queryForObject("SELECT count(*) FROM app.list_item WHERE list_id=?", Int::class.java, list))
        }
    }

    /** 차단이 먼저 확정되면 대기하던 추가와 복구가 현재 접근을 다시 확인한다. */
    @Test
    fun eBlockPrecedesWaitingAddAndRestore() {
        for (mode in listOf("add", "restore")) {
            val user = member()
            val author = member()
            val list = fixtureList(user.second)
            val story = story(author.second).first
            val scope = scope(user.first)
            val removal = if (mode == "restore") {
                fixtureItem(list, story, 0)
                val incarnation = sql.queryForObject("SELECT incarnation FROM app.list_item WHERE list_id=?", UUID::class.java, list)!!
                UUID.fromString(body(remove(user.first, list, story, 1, incarnation, scope))["current"]["value"]["removalId"].asText())
            } else {
                null
            }
            val result = ordered("block", "INSERT", "", { call(user.first, "/v1/me/blocks/${author.second}", """{"operationId":"${UUID.randomUUID()}","expectedVersion":0,"blocked":true}""") }, { if (removal == null) add(user.first, list, story, 1) else restore(user.first, list, removal, scope) })
            body(result.first)
            error(result.second, 404, "RESOURCE_UNAVAILABLE")
            assertEquals(0, sql.queryForObject("SELECT count(*) FROM app.list_item WHERE list_id=?", Int::class.java, list))
        }
    }

    /** 시험 전용 receipt 실패 장치는 원본 변경 후의 rollback을 관측하고 반드시 제거한다. */
    private fun failReceipt(action: () -> HttpResponse<String>) {
        admin("CREATE FUNCTION app.list_test_reject() RETURNS trigger LANGUAGE plpgsql AS 'BEGIN RAISE EXCEPTION USING ERRCODE=''23514'', MESSAGE=''synthetic failure''; END'; CREATE TRIGGER list_test_reject BEFORE INSERT ON app.command_receipt FOR EACH ROW EXECUTE FUNCTION app.list_test_reject()")
        try {
            error(action(), 500, "INTERNAL_ERROR")
        } finally {
            admin("DROP TRIGGER list_test_reject ON app.command_receipt; DROP FUNCTION app.list_test_reject()")
        }
    }

    /** 독립 HTTP 요청들이 실제 actor 잠금에서 대기한 것을 확인한 뒤 동시에 풀어 준다. */
    private fun concurrent(actor: UUID, actions: List<() -> HttpResponse<String>>): List<HttpResponse<String>> {
        val pool = Executors.newFixedThreadPool(actions.size)
        try {
            db.admin().use { guard ->
                guard.autoCommit = false
                guard.prepareStatement("SELECT id FROM app.app_user WHERE id=? FOR NO KEY UPDATE").use {
                    it.setObject(1, actor)
                    it.executeQuery().close()
                }
                try {
                    val futures = actions.map { action -> pool.submit<HttpResponse<String>> { action() } }
                    awaitLocks(guard, actions.size)
                    assertTrue(futures.none { it.isDone })
                    guard.commit()
                    return futures.map { it.get(15, TimeUnit.SECONDS) }
                } finally {
                    guard.rollback()
                }
            }
        } finally {
            pool.shutdownNow()
            assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS))
        }
    }

    /** 첫 명령의 원본 쓰기를 멈춰 actor 소유를 확인하고 뒤 명령의 실제 대기를 관측한다. */
    private fun ordered(table: String, event: String, condition: String, first: () -> HttpResponse<String>, second: () -> HttpResponse<String>): Pair<HttpResponse<String>, HttpResponse<String>> {
        admin("CREATE FUNCTION app.list_test_pause() RETURNS trigger LANGUAGE plpgsql AS 'BEGIN PERFORM pg_advisory_xact_lock(71238); RETURN NEW; END'; CREATE TRIGGER list_test_pause BEFORE $event ON app.$table FOR EACH ROW $condition EXECUTE FUNCTION app.list_test_pause()")
        val pool = Executors.newFixedThreadPool(2)
        try {
            db.admin().use { guard ->
                guard.autoCommit = false
                guard.createStatement().use { it.execute("SELECT pg_advisory_xact_lock(71238)") }
                try {
                    val a = pool.submit<HttpResponse<String>> { first() }
                    awaitLocks(guard, 1)
                    val b = pool.submit<HttpResponse<String>> { second() }
                    awaitLocks(guard, 2)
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
            admin("DROP TRIGGER list_test_pause ON app.$table; DROP FUNCTION app.list_test_pause()")
        }
    }

    /** 폴링은 실제 PostgreSQL Lock 상태를 확인하며 시간 경과만으로 순서를 추정하지 않는다. */
    private fun awaitLocks(connection: java.sql.Connection, expected: Int) {
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(1)
        var waiting = 0
        while (waiting < expected && System.nanoTime() < deadline) {
            connection.createStatement().use { q ->
                q.execute("SELECT pg_stat_clear_snapshot()")
                q.executeQuery("SELECT count(*) FROM pg_stat_activity WHERE usename='foundation_runtime' AND wait_event_type='Lock'").use { r ->
                    r.next()
                    waiting = r.getInt(1)
                }
            }
            if (waiting < expected) Thread.sleep(10)
        }
        assertEquals(expected, waiting, "independent runtime lock waits")
    }

    /** Publication 소유자의 null 사용자 ID는 guest의 null 신원과 소유권 일치로 취급하지 않는다. */
    @Test
    fun ePublicationOwnershipIsNeverGuestOwnership() {
        val publication = UUID.randomUUID()
        val id = UUID.randomUUID()
        sql.update("INSERT INTO app.publication(id,name,handle) VALUES(?,'출판물',?)", publication, "publication-$publication")
        sql.update("INSERT INTO app.story_list(id,owner_publication_id,kind,name,name_key,description,visibility) VALUES(?,?,'custom','출판물 목록','출판물 목록','','public')", id, publication)
        val public = body(call(null, "/v1/lists/$id"))
        assertFalse(public["canManage"].asBoolean())
        assertEquals("publication", public["owner"]["kind"].asText())
        error(call(null, "/v1/lists/$id?view=library"), 403, "FORBIDDEN")
        error(call(null, "/v1/lists/$id/items?projection=ids"), 403, "FORBIDDEN")
        sql.update("UPDATE app.story_list SET visibility='private',public_epoch=2 WHERE id=?", id)
        error(call(null, "/v1/lists/$id"), 404, "RESOURCE_UNAVAILABLE")
    }

    /** 조회 입력의 상한·순서·본문·권한 주입과 잘못된 bearer를 실제 경계에서 거절한다. */
    @Test
    fun eStrictInputsAndHundredMemberships() {
        val user = member()
        val ids = (1..100).map { UUID.randomUUID() }
        val path = "/v1/me/story-memberships/query"
        val value = body(call(user.first, path, mapper.writeValueAsString(mapOf("storyIds" to ids)), "POST"))["items"]
        assertEquals(ids.map { it.toString() }, value.map { it["storyId"].asText() })
        for (input in listOf("{}", "{\"storyIds\":null}", "{\"storyIds\":[]}", "{\"storyIds\":[null]}", mapper.writeValueAsString(mapOf("storyIds" to ids + UUID.randomUUID())), "{\"storyIds\":[],\"storyIds\":[]}")) error(call(user.first, path, input, "POST"), 400, "VALIDATION_FAILED")
        for (kind in listOf("service", "anonymous", "missingSession", "badSession")) {
            val response = call(user.first, "/v1/me/lists", signed = token(user.first, kind))
            assertTrue(response.statusCode() in setOf(401, 403))
        }
        assertEquals(401, call(null, "/v1/me/lists").statusCode())
        assertEquals(401, call(null, "/v1/lists/${UUID.randomUUID()}", signed = "invalid").statusCode())
        val list = fixtureList(user.second)
        val story = story(user.second).first
        for (input in listOf("{}", """{"operationId":"${UUID.randomUUID()}","expectedCompositionVersion":1,"present":false}""", """{"operationId":"${UUID.randomUUID()}","expectedCompositionVersion":9007199254740992,"present":true}""", """{"operationId":"${UUID.randomUUID()}","expectedCompositionVersion":1.5,"present":true}""", """{"operationId":"${UUID.randomUUID()}","expectedCompositionVersion":1,"present":true,"actor":"${user.second}"}""")) error(call(user.first, "/v1/lists/$list/items/$story", input), 400, "VALIDATION_FAILED")
        error(call(user.first, "/v1/me/lists", "{}", "GET"), 400, "VALIDATION_FAILED")
        error(call(user.first, "/v1/me/lists", """{"name":"${"x".repeat(65536)}"}""", "POST"), 413, "PAYLOAD_TOO_LARGE")
        val plain = HttpRequest.newBuilder(URI("http://127.0.0.1:$port/v1/me/lists")).header("Authorization", "Bearer ${token(user.first)}").header("Content-Type", "text/plain").POST(HttpRequest.BodyPublishers.ofString("{}")).build()
        error(client.send(plain, HttpResponse.BodyHandlers.ofString()), 415, "UNSUPPORTED_MEDIA_TYPE")
        val duplicate = HttpRequest.newBuilder(URI("http://127.0.0.1:$port/v1/lists/$list/items/$story")).header("Authorization", "Bearer ${token(user.first)}").header("Idempotency-Key", UUID.randomUUID().toString()).header("Idempotency-Key", UUID.randomUUID().toString()).header("X-Expected-Composition-Version", "1").header("X-Item-Incarnation", UUID.randomUUID().toString()).DELETE().build()
        error(client.send(duplicate, HttpResponse.BodyHandlers.ofString()), 400, "VALIDATION_FAILED")
        for (scopeValue in listOf("", "null", "bad")) error(call(user.first, "/v1/lists/$list/items/$story", method = "DELETE", headers = mapOf("Idempotency-Key" to UUID.randomUUID().toString(), "X-Expected-Composition-Version" to "1", "X-Item-Incarnation" to UUID.randomUUID().toString(), "X-Library-Scope-Id" to scopeValue)), 400, "VALIDATION_FAILED")
    }

    /** 페이지의 view·projection·limit·계정과 메모 변경은 서명 및 snapshot 문맥에 결속된다. */
    @Test
    fun eItemPageBindsContextAndMetadata() {
        val user = member()
        val list = fixtureList(user.second)
        (0..2).forEach { index -> fixtureItem(list, story(user.second).first, index, "메모") }
        val path = "/v1/lists/$list/items?limit=1"
        val page = body(call(user.first, path))
        val cursor = page["nextCursor"].asText()
        assertEquals(3, page["total"].asInt())
        body(call(user.first, "$path&cursor=$cursor"))
        for (changed in listOf("/v1/lists/$list/items?limit=2&cursor=$cursor", "$path&view=public&cursor=$cursor", "$path&projection=ids&cursor=$cursor", "$path&cursor=${cursor}x")) error(call(user.first, changed), 400, "INVALID_CURSOR")
        sql.update("UPDATE app.list_item SET note='변경 메모',version=version+1 WHERE list_id=? AND position=2", list)
        error(call(user.first, "$path&cursor=$cursor"), 409, "COLLECTION_CHANGED")
        val fresh = body(call(user.first, path))["nextCursor"].asText()
        sql.update("UPDATE app.profile SET name='다른 표시',version=version+1 WHERE user_id=?", user.second)
        error(call(user.first, "$path&cursor=$fresh"), 409, "COLLECTION_CHANGED")
        val visitor = member()
        val visitorCursor = body(call(visitor.first, path))["nextCursor"].asText()
        sql.update("UPDATE app.story_list SET visibility='private',public_epoch=public_epoch+1 WHERE id=?", list)
        error(call(visitor.first, "$path&cursor=$visitorCursor"), 404, "RESOURCE_UNAVAILABLE")
    }

    /** 현재 필터 조회 장애는 개인 목록의 빈 성공이나 권한 허용으로 바뀌지 않는다. */
    @Test
    fun eFilterReadFailureIsClosed() {
        val user = member()
        val list = fixtureList(user.second)
        admin("REVOKE SELECT ON app.block FROM foundation_runtime")
        try {
            val response = call(user.first, "/v1/lists/$list")
            assertEquals(503, response.statusCode())
            assertFalse(response.body().contains("SELECT"))
        } finally {
            admin("GRANT SELECT ON app.block TO foundation_runtime")
        }
        body(call(user.first, "/v1/lists/$list"))
    }

    /** 카드 수가 늘어도 본문 전문이나 카드별 반복 SQL 없이 묶음 조회를 유지한다. */
    @Test
    fun eHundredCardsUseBoundedQueries() {
        val user = member()
        val author = member()
        val list = fixtureList(user.second)
        (0..1).forEach { fixtureItem(list, story(author.second).first, it) }
        com.kostolany.reading.ReadingJdbcObservation.queries.set(0)
        body(call(user.first, "/v1/lists/$list/items?limit=100"))
        val small = com.kostolany.reading.ReadingJdbcObservation.queries.get()
        (2..99).forEach { fixtureItem(list, story(author.second).first, it) }
        com.kostolany.reading.ReadingJdbcObservation.queries.set(0)
        val page = body(call(user.first, "/v1/lists/$list/items?limit=100"))
        val large = com.kostolany.reading.ReadingJdbcObservation.queries.get()
        assertEquals(100, page["items"].size())
        assertEquals(small, large)
        assertTrue(large in 1..25, "bounded SQL calls")
        println("List card SQL calls: two=$small hundred=$large")
        db.admin().use { c ->
            c.createStatement().use { q ->
                q.executeQuery("EXPLAIN (FORMAT JSON) SELECT story_id FROM app.list_item WHERE list_id='$list' ORDER BY position,story_id").use { r ->
                    r.next()
                    java.io.File("build/reports/library-item-explain.json").writeText(r.getString(1))
                }
            }
        }
    }

    /** 새 추가가 잠금을 먼저 가진 경우 대기한 복구는 옛 메모를 복원하지 않는다. */
    @Test
    fun eAddPrecedesRestoreAndRemovePrecedesAdd() {
        val user = member()
        val list = fixtureList(user.second)
        val story = story(user.second).first
        fixtureItem(list, story, 0, "원문 메모")
        val scope = scope(user.first)
        val incarnation = sql.queryForObject("SELECT incarnation FROM app.list_item WHERE list_id=?", UUID::class.java, list)!!
        val first = ordered("list_item_removal", "INSERT", "", { remove(user.first, list, story, 1, incarnation, scope) }, { add(user.first, list, story, 2) })
        val removal = UUID.fromString(body(first.first)["current"]["value"]["removalId"].asText())
        body(first.second)
        error(restore(user.first, list, removal, scope), 409, "UNDO_INVALIDATED")
        val secondIncarnation = sql.queryForObject("SELECT incarnation FROM app.list_item WHERE list_id=?", UUID::class.java, list)!!
        val secondRemoval = UUID.fromString(body(remove(user.first, list, story, 3, secondIncarnation, scope))["current"]["value"]["removalId"].asText())
        val result = ordered("list_item", "INSERT", "", { add(user.first, list, story, 4) }, { restore(user.first, list, secondRemoval, scope) })
        body(result.first)
        error(result.second, 409, "UNDO_INVALIDATED")
        assertTrue(sql.queryForObject("SELECT note IS NULL FROM app.list_item WHERE list_id=?", Boolean::class.java, list)!!)
    }

    /** 손상된 유니코드를 대체 문자로 저장하거나 PostgreSQL 오류로 늦게 처리하지 않는다. */
    @Test
    fun eInvalidUnicodeNeverCreatesList() {
        val user = member()
        for (field in listOf("name", "description")) {
            for (escaped in listOf("\\u0000", "\\ud800", "\\udc00")) {
                val input = if (field == "name") """{"operationId":"${UUID.randomUUID()}","name":"$escaped"}""" else """{"operationId":"${UUID.randomUUID()}","name":"유효 이름","description":"$escaped"}"""
                error(call(user.first, "/v1/me/lists", input, "POST"), 400, "VALIDATION_FAILED")
            }
        }
        assertEquals(1, sql.queryForObject("SELECT count(*) FROM app.story_list WHERE owner_user_id=?", Int::class.java, user.second))
    }

    /** 제거·복구가 먼저 확정되면 뒤의 scope 종료는 현재 결과를 뒤집지 않고 원문만 정리한다. */
    @Test
    fun eRemovalAndRestorePrecedeScopeEnd() {
        for (mode in listOf("remove", "restore")) {
            val user = member()
            val list = fixtureList(user.second)
            val story = story(user.second).first
            fixtureItem(list, story, 0, "원문")
            val scope = scope(user.first)
            val incarnation = sql.queryForObject("SELECT incarnation FROM app.list_item WHERE list_id=?", UUID::class.java, list)!!
            val removal = if (mode == "restore") UUID.fromString(body(remove(user.first, list, story, 1, incarnation, scope))["current"]["value"]["removalId"].asText()) else null
            val result = ordered(if (mode == "remove") "list_item_removal" else "list_item", "INSERT", "", { if (removal == null) remove(user.first, list, story, 1, incarnation, scope) else restore(user.first, list, removal, scope) }, { call(user.first, "/v1/me/library-scopes/$scope", """{"operationId":"${UUID.randomUUID()}","expectedVersion":1,"state":"ended"}""") })
            body(result.first)
            body(result.second)
            assertEquals(if (mode == "remove") "ended" else "restored", sql.queryForObject("SELECT state FROM app.list_item_removal WHERE list_id=?", String::class.java, list))
            assertEquals(0, sql.queryForObject("SELECT num_nonnulls(note_snapshot,previous_story_id,next_story_id,original_index) FROM app.list_item_removal WHERE list_id=?", Int::class.java, list))
            assertEquals(if (mode == "remove") 0 else 1, sql.queryForObject("SELECT count(*) FROM app.list_item WHERE list_id=?", Int::class.java, list))
        }
    }

    /** 복구가 먼저 확정되면 뒤의 같은 활성 add는 복구한 메모와 incarnation을 보존한다. */
    @Test
    fun eRestorePrecedesSameStateAdd() {
        val user = member()
        val list = fixtureList(user.second)
        val story = story(user.second).first
        fixtureItem(list, story, 0, "복구 메모")
        val scope = scope(user.first)
        val incarnation = sql.queryForObject("SELECT incarnation FROM app.list_item WHERE list_id=?", UUID::class.java, list)!!
        val removal = UUID.fromString(body(remove(user.first, list, story, 1, incarnation, scope))["current"]["value"]["removalId"].asText())
        val result = ordered("list_item", "INSERT", "", { restore(user.first, list, removal, scope) }, { add(user.first, list, story, 3) })
        val restored = body(result.first)["current"]["value"]["item"]
        val added = body(result.second)["current"]["value"]["item"]
        assertEquals(restored["incarnation"], added["incarnation"])
        assertEquals("복구 메모", added["note"].asText())
    }

    /** 응답 본문을 소비하지 않아도 서버 commit은 보존되고 같은 명령으로 결과를 복구한다. */
    @Test
    fun eDiscardedCreateResponseRecoversSameId() {
        val user = member()
        val operation = UUID.randomUUID()
        val input = """{"operationId":"$operation","name":"응답 재확인"}"""
        val request = HttpRequest.newBuilder(URI("http://127.0.0.1:$port/v1/me/lists")).header("Authorization", "Bearer ${token(user.first)}").header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(input)).build()
        assertEquals(200, client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode())
        val stored = sql.queryForObject("SELECT result_id FROM app.command_receipt WHERE actor_id=? AND command_kind='library.list.create' AND operation_id=?", UUID::class.java, user.second, operation)!!
        val replay = body(call(user.first, "/v1/me/lists", input, "POST"))
        assertTrue(replay["replayed"].asBoolean())
        assertEquals(stored.toString(), replay["current"]["value"]["id"].asText())
    }

    /** 읽기 snapshot이 시작된 뒤의 독립 메모 변경은 현재 응답과 다음 cursor에 섞이지 않는다. */
    @Test
    fun eReadOverlapsMetadataCommit() {
        val user = member()
        val list = fixtureList(user.second)
        (0..1).forEach { fixtureItem(list, story(user.second).first, it, "이전 메모") }
        val pool = Executors.newSingleThreadExecutor()
        try {
            db.admin().use { guard ->
                guard.autoCommit = false
                guard.createStatement().use { it.execute("LOCK TABLE app.list_item IN ACCESS EXCLUSIVE MODE") }
                val future = pool.submit<HttpResponse<String>> { call(user.first, "/v1/lists/$list/items?limit=1") }
                try {
                    awaitLocks(guard, 1)
                    assertFalse(future.isDone)
                    guard.prepareStatement("UPDATE app.list_item SET note='새 메모',version=version+1 WHERE list_id=?").use {
                        it.setObject(1, list)
                        it.executeUpdate()
                    }
                    guard.commit()
                    val previous = body(future.get(15, TimeUnit.SECONDS))
                    assertEquals("이전 메모", previous["items"][0]["note"].asText())
                    error(call(user.first, "/v1/lists/$list/items?limit=1&cursor=${previous["nextCursor"].asText()}"), 409, "COLLECTION_CHANGED")
                    assertEquals("새 메모", body(call(user.first, "/v1/lists/$list/items"))["items"][0]["note"].asText())
                } finally {
                    guard.rollback()
                }
            }
        } finally {
            pool.shutdownNow()
            assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS))
        }
    }

    /** 큰 메모 페이지는 잘라낸 성공 대신 기존 응답 한도 오류를 반환한다. */
    @Test
    fun eResponseLimitNeverTruncatesNotes() {
        val user = member()
        val list = fixtureList(user.second)
        (0..32).forEach { fixtureItem(list, story(user.second).first, it, "x".repeat(32768)) }
        error(call(user.first, "/v1/lists/$list/items?limit=100"), 413, "PAYLOAD_TOO_LARGE")
        val small = body(call(user.first, "/v1/lists/$list/items?limit=1"))
        assertEquals(32768, small["items"][0]["note"].asText().length)
        assertEquals(33, small["total"].asInt())
        assertEquals(33, sql.queryForObject("SELECT count(*) FROM app.list_item WHERE list_id=?", Int::class.java, list))
    }

    /** 복구 receipt는 제거 ID가 아닌 확정 incarnation을 보존하고 후속 제거 뒤에도 재삽입하지 않는다. */
    @Test
    fun rRestoreReceiptKeepsOriginalIncarnation() {
        val user = member()
        val list = fixtureList(user.second)
        val story = story(user.second).first
        val lifetime = scope(user.first)
        val added = body(add(user.first, list, story, 1))["current"]["value"]
        val removal = UUID.fromString(body(remove(user.first, list, story, 2, UUID.fromString(added["item"]["incarnation"].asText()), lifetime))["current"]["value"]["removalId"].asText())
        val operation = UUID.randomUUID()
        val first = body(restore(user.first, list, removal, lifetime, operation))
        val restored = UUID.fromString(first["current"]["value"]["item"]["incarnation"].asText())
        assertEquals("item", sql.queryForObject("SELECT result_kind FROM app.command_receipt WHERE actor_id=? AND command_kind='library.item.restore' AND operation_id=?", String::class.java, user.second, operation))
        assertEquals(restored, sql.queryForObject("SELECT result_id FROM app.command_receipt WHERE actor_id=? AND command_kind='library.item.restore' AND operation_id=?", UUID::class.java, user.second, operation))
        assertEquals(restored, sql.queryForObject("SELECT restored_incarnation FROM app.list_item_removal WHERE id=?", UUID::class.java, removal))
        body(remove(user.first, list, story, 4, restored))
        val replay = body(restore(user.first, list, removal, lifetime, operation))
        assertTrue(replay["replayed"].asBoolean())
        assertEquals(4, replay["appliedVersion"].asInt())
        assertEquals(5, replay["current"]["value"]["version"].asInt())
        assertTrue(replay["current"]["value"]["item"].isNull)
        val confirmationOperation = UUID.randomUUID()
        val confirmation = body(restore(user.first, list, removal, lifetime, confirmationOperation))
        assertFalse(confirmation["replayed"].asBoolean())
        assertEquals(4, confirmation["appliedVersion"].asInt())
        assertTrue(confirmation["current"]["value"]["item"].isNull)
        assertEquals(restored, sql.queryForObject("SELECT result_id FROM app.command_receipt WHERE actor_id=? AND command_kind='library.item.restore' AND operation_id=?", UUID::class.java, user.second, confirmationOperation))
        assertEquals(0, sql.queryForObject("SELECT count(*) FROM app.list_item WHERE list_id=?", Int::class.java, list))
        assertEquals(5, sql.queryForObject("SELECT version FROM app.story_list WHERE id=?", Int::class.java, list))
    }

    /** 제거와 복구도 각 버전 상한에서 원자성을 유지하며 확정 명령의 재확인은 허용한다. */
    @Test
    fun rRemovalAndRestoreVersionCeilings() {
        val user = member()
        val lifetime = scope(user.first)
        val maximum = 9007199254740991L
        for (ceilingAtRemove in listOf(true, false)) {
            val list = fixtureList(user.second)
            val story = story(user.second).first
            fixtureItem(list, story, 0, "보존할 메모")
            val incarnation = sql.queryForObject("SELECT incarnation FROM app.list_item WHERE list_id=?", UUID::class.java, list)!!
            if (ceilingAtRemove) sql.update("UPDATE app.story_list SET version=?,composition_version=? WHERE id=?", maximum - 1, maximum - 1, list)
            val removeOperation = UUID.randomUUID()
            val expected = if (ceilingAtRemove) maximum - 1 else 1
            val removed = body(remove(user.first, list, story, expected, incarnation, lifetime, removeOperation))
            val removal = UUID.fromString(removed["current"]["value"]["removalId"].asText())
            assertTrue(body(remove(user.first, list, story, expected, incarnation, lifetime, removeOperation))["replayed"].asBoolean())
            if (ceilingAtRemove) {
                assertEquals(maximum, removed["appliedVersion"].asLong())
                error(restore(user.first, list, removal, lifetime), 409, "VERSION_EXHAUSTED")
                assertEquals("active", sql.queryForObject("SELECT state FROM app.list_item_removal WHERE id=?", String::class.java, removal))
                assertEquals("보존할 메모", sql.queryForObject("SELECT note_snapshot FROM app.list_item_removal WHERE id=?", String::class.java, removal))
                assertEquals(0, sql.queryForObject("SELECT count(*) FROM app.list_item WHERE list_id=?", Int::class.java, list))
            } else {
                sql.update("UPDATE app.story_list SET version=?,composition_version=? WHERE id=?", maximum - 1, maximum - 1, list)
                val operation = UUID.randomUUID()
                val restored = body(restore(user.first, list, removal, lifetime, operation))
                assertEquals(maximum, restored["appliedVersion"].asLong())
                assertTrue(body(restore(user.first, list, removal, lifetime, operation))["replayed"].asBoolean())
                assertEquals(maximum, body(restore(user.first, list, removal, lifetime))["appliedVersion"].asLong())
                error(remove(user.first, list, story, maximum, UUID.fromString(restored["current"]["value"]["item"]["incarnation"].asText())), 409, "VERSION_EXHAUSTED")
                assertEquals("보존할 메모", sql.queryForObject("SELECT note FROM app.list_item WHERE list_id=?", String::class.java, list))
            }
            assertEquals(maximum, sql.queryForObject("SELECT version FROM app.story_list WHERE id=?", Long::class.java, list))
        }
    }

    /** 종료 뒤 성공 receipt도 원래 인증 세션에만 공개하고 다른 목록의 명령으로 재사용하지 않는다. */
    @Test
    fun rCompletedReceiptKeepsScopeSessionBoundary() {
        val user = member()
        val list = fixtureList(user.second)
        val story = story(user.second).first
        fixtureItem(list, story, 0)
        val incarnation = sql.queryForObject("SELECT incarnation FROM app.list_item WHERE list_id=?", UUID::class.java, list)!!
        val lifetime = scope(user.first)
        val removeOperation = UUID.randomUUID()
        val removed = body(remove(user.first, list, story, 1, incarnation, lifetime, removeOperation))
        val removal = UUID.fromString(removed["current"]["value"]["removalId"].asText())
        val restoreOperation = UUID.randomUUID()
        body(restore(user.first, list, removal, lifetime, restoreOperation))
        body(call(user.first, "/v1/me/library-scopes/$lifetime", """{"operationId":"${UUID.randomUUID()}","expectedVersion":1,"state":"ended"}"""))
        assertTrue(body(remove(user.first, list, story, 1, incarnation, lifetime, removeOperation))["replayed"].asBoolean())
        assertTrue(body(restore(user.first, list, removal, lifetime, restoreOperation))["replayed"].asBoolean())
        val signed = token(user.first, session = UUID.randomUUID())
        val restoreInput = """{"operationId":"$restoreOperation","removalId":"$removal","scopeId":"$lifetime"}"""
        error(call(user.first, "/v1/lists/$list/item-restorations", restoreInput, "POST", signed = signed), 404, "RESOURCE_UNAVAILABLE")
        error(call(user.first, "/v1/lists/$list/items/$story", method = "DELETE", signed = signed, headers = mapOf("Idempotency-Key" to removeOperation.toString(), "X-Expected-Composition-Version" to "1", "X-Item-Incarnation" to incarnation.toString(), "X-Library-Scope-Id" to lifetime.toString())), 404, "RESOURCE_UNAVAILABLE")
        error(call(member().first, "/v1/lists/$list/item-restorations", restoreInput, "POST"), 404, "RESOURCE_UNAVAILABLE")
        error(call(user.first, "/v1/lists/${fixtureList(user.second)}/item-restorations", restoreInput, "POST"), 409, "OPERATION_CONFLICT")
        assertEquals(1, sql.queryForObject("SELECT count(*) FROM app.list_item WHERE list_id=?", Int::class.java, list))
        assertEquals(3, sql.queryForObject("SELECT version FROM app.story_list WHERE id=?", Int::class.java, list))
    }

    /** 실제 제품 bootstrap을 통과한 시험 신원과 앱 식별자를 분리한다. */
    private fun member(): Pair<UUID, UUID> {
        val subject = authUser()
        return subject to UUID.fromString(bootstrap(subject)["userId"].asText())
    }

    /** 원본 소유 테이블의 합성 현재 revision을 같은 fixture 거래로 만든다. */
    private fun story(author: UUID, kind: String = "reference", payload: String = """{"blocks":[{"kind":"text","text":"본문","bold":false,"highlight":null}]}""", presentation: String = """{"bodyCoverage":"captured"}""", personal: Boolean = true, visibility: String = "public", memberOnly: Boolean = false): Pair<UUID, UUID> {
        val id = UUID.randomUUID()
        val revision = UUID.randomUUID()
        db.admin().use { c ->
            c.autoCommit = false
            c.prepareStatement("INSERT INTO app.story(id,author_id,current_revision_id,kind,visibility,member_only,published_at) VALUES(?,?,?,?,?,?,?)").use { p ->
                p.setObject(1, id)
                p.setObject(2, author)
                p.setObject(3, revision)
                p.setString(4, kind)
                p.setString(5, visibility)
                p.setBoolean(6, memberOnly)
                p.setTimestamp(7, if (kind == "written") java.sql.Timestamp.from(Instant.parse("2026-12-01T00:00:00Z")) else null)
                p.executeUpdate()
            }
            c.prepareStatement("INSERT INTO app.published_revision(id,story_id,kind,title,payload,presentation,content_hash,reading_minutes,personal_passage_enabled) VALUES(?,?,?,'제목',?::jsonb,?::jsonb,decode(repeat('00',32),'hex'),1,?)").use { p ->
                p.setObject(1, revision)
                p.setObject(2, id)
                p.setString(3, kind)
                p.setString(4, payload)
                p.setString(5, presentation)
                p.setBoolean(6, personal)
                p.executeUpdate()
            }
            c.commit()
        }
        return id to revision
    }

    /** 동일 격리 DB에 서버 표시 설정만 바꾸어 제품 HTTP 분기를 시험한다. */
    private fun launch(withFriendKeys: Boolean = true) {
        val properties = db.runtimeProperties()
        context = SpringApplicationBuilder(LibraryTestApplication::class.java).profiles("test").properties(
            mapOf(
                "server.port" to "0", "server.address" to "127.0.0.1", "spring.main.banner-mode" to "off",
                "app.database.url" to properties.url, "app.database.username" to properties.username, "app.database.password" to properties.password,
                "app.auth.issuer" to issuer, "app.auth.jwks" to "$issuer/keys", "app.auth.audience" to "authenticated", "app.auth.algorithms" to "RS256",
                "app.pagination.signing-key" to java.util.Base64.getEncoder().encodeToString(java.security.SecureRandom().generateSeed(32)),
                "app.reading.bundle-keys" to "synthetic/cover,synthetic/avatar",
                "app.auth.read-timeout-millis" to "1000", "app.auth-user.publishable-key" to "sb_publishable_synthetic",
            ).let { if (withFriendKeys) it + mapOf("app.friend-links.keys.test" to java.util.Base64.getEncoder().encodeToString(friendKey), "app.friend-links.keys.rotated" to java.util.Base64.getEncoder().encodeToString(rotatedKey)) else it },
        ).run("--server.port=0", "--server.address=127.0.0.1") as ServletWebServerApplicationContext
        port = context.webServer.port
        val protocol = (context.webServer as org.springframework.boot.web.embedded.tomcat.TomcatWebServer).tomcat.connector.protocolHandler as org.apache.coyote.AbstractProtocol<*>
        assertEquals("127.0.0.1", protocol.address.hostAddress)
        assertEquals(port, protocol.localPort)
        assertEquals("0", context.environment.getProperty("server.port"))
        assertEquals("127.0.0.1", context.environment.getProperty("server.address"))
        println("Reading fixture endpoints: Spring=127.0.0.1:$port Auth/JWKS=127.0.0.1:${authServer.address.port}")
    }

    /** 테스트 전용 Auth 객체와 통제된 공급자 응답만 준비한다. */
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
        if (code in setOf("COMPOSITION_CHANGED", "ITEM_CHANGED")) assertEquals("reload", value["retry"].asText())
        assertEquals(response.headers().firstValue("X-Request-Id").orElse(""), value["requestId"].asText())
        assertEquals("private, no-store", response.headers().firstValue("Cache-Control").orElse(""))
        assertTrue(value["fieldErrors"].isArray)
        assertFalse(response.body().contains("current@example.test"))
        assertFalse(response.body().contains("SELECT"))
        assertFalse(response.headers().firstValue("Retry-After").isPresent)
    }

    /** 새 사용자 초기화 결과를 반환하되 명령 ID는 호출마다 독립적으로 발급한다. */
    private fun bootstrap(subject: UUID): JsonNode = body(call(subject, "/v1/me/bootstrap", """{"operationId":"${UUID.randomUUID()}","initialName":"초기 이름"}"""))

    /** 별도 runtime 연결에서 실제 commit 결과를 센다. */
    private fun count(table: String, column: String, id: UUID): Int = sql.queryForObject("SELECT count(*) FROM $table WHERE $column=?", Int::class.java, id)!!

    /** 이 시험이 생성한 DB의 fixture만 관리 연결로 준비하거나 해제한다. */
    private fun admin(statement: String) {
        db.admin().use { it.createStatement().use { sql -> sql.execute(statement) } }
    }

    /** 실제 HTTP 경계에서 메서드·본문·헤더를 전송하고 비밀값 없이 결과만 수집한다. */
    private fun call(subject: UUID?, path: String, input: String? = null, method: String = if (input == null) "GET" else "PUT", headers: Map<String, String> = emptyMap(), signed: String = subject?.let { token(it) } ?: ""): HttpResponse<String> {
        val request = HttpRequest.newBuilder(URI("http://127.0.0.1:$port$path")).timeout(java.time.Duration.ofSeconds(20))
        if (signed.isNotEmpty()) request.header("Authorization", "Bearer $signed")
        headers.forEach { (name, value) -> request.header(name, value) }
        if (input != null) request.header("Content-Type", "application/json")
        request.method(method, if (input == null) HttpRequest.BodyPublishers.noBody() else HttpRequest.BodyPublishers.ofString(input))
        val response = client.send(request.build(), HttpResponse.BodyHandlers.ofString())
        observations.add(mapOf("path" to path.substringBefore('?'), "method" to method.lowercase(), "status" to response.statusCode(), "request" to input?.let { runCatching { mapper.readTree(it) }.getOrNull() }, "response" to mapper.readTree(response.body())))
        return response
    }
}

/** 목록과 기존 업무 모듈을 제품과 동일한 방향으로 연결한다. */
@SpringBootConfiguration
@EnableAutoConfiguration
@org.springframework.context.annotation.Import(com.kostolany.reading.ReadingJdbcObservation::class)
@ComponentScan("com.kostolany.server.collections", "com.kostolany.server.reading", "com.kostolany.server.sharing", "com.kostolany.server.content", "com.kostolany.server.account", "com.kostolany.server.assets", "com.kostolany.server.library", "com.kostolany.server.shared", "com.kostolany.server.catalog", "com.kostolany.server.community", "com.kostolany.server.discovery", "com.kostolany.server.onboarding")
@ConfigurationPropertiesScan("com.kostolany.server")
class LibraryTestApplication
