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

    /** 생성과 이름 수정도 같은 정규 이름을 경쟁하며 먼저 잠근 명령 하나만 확정한다. */
    @Test
    fun managementCreateAndRenameShareNormalizedNameLock() {
        for (createFirst in listOf(false, true)) {
            val user = member()
            val id = fixtureList(user.second)
            val original = sql.queryForMap("SELECT * FROM app.story_list WHERE id=?", id)
            val suffix = UUID.randomUUID().toString().take(8)
            val createOp = UUID.randomUUID()
            val editOp = UUID.randomUUID()
            val createBody = mapper.writeValueAsString(mapOf("operationId" to createOp.toString(), "name" to "가\u00a0race   $suffix"))
            val editFields = "\"name\":" + mapper.writeValueAsString(" \uFEFF가\tRACE $suffix ")

            /** 이름 경쟁과 성공 재확인에 같은 생성 명령을 사용한다. */
            val create = { call(user.first, "/v1/me/lists", createBody, "POST") }

            /** 생성과 충돌하는 정규 이름 수정의 명령 ID와 입력을 고정한다. */
            val rename = { edit(user.first, id, 1, editFields, editOp) }
            val result = ordered("story_list", if (createFirst) "INSERT" else "UPDATE", "WHEN (NEW.owner_user_id='${user.second}'::uuid)", if (createFirst) create else rename, if (createFirst) rename else create)
            val accepted = body(result.first)
            error(result.second, 409, "LIST_NAME_CONFLICT")
            assertEquals(1, sql.queryForObject("SELECT count(*) FROM app.story_list WHERE owner_user_id=? AND name_key=? AND deleted_at IS NULL", Int::class.java, user.second, "가 race $suffix"))
            val failedOp = if (createFirst) editOp else createOp
            assertEquals(0, sql.queryForObject("SELECT count(*) FROM app.command_receipt WHERE actor_id=? AND operation_id=?", Int::class.java, user.second, failedOp))
            assertTrue(body(if (createFirst) create() else rename())["replayed"].asBoolean())
            if (createFirst) {
                assertEquals(original, sql.queryForMap("SELECT * FROM app.story_list WHERE id=?", id))
                assertNotEquals(id.toString(), accepted["current"]["value"]["id"].asText())
            } else {
                assertEquals(id.toString(), accepted["current"]["value"]["id"].asText())
                assertEquals("가 RACE $suffix", accepted["current"]["value"]["name"].asText())
            }
        }
    }

    /** 삭제한 이름을 새 목록이 재사용해도 옛 성공 표식은 원래 tombstone에만 결속된다. */
    @Test
    fun managementReusedNameNeverRetargetsOldReceipts() {
        val user = member()
        val name = "다시 사용하는 이름 ${UUID.randomUUID().toString().take(8)}"
        val createOp = UUID.randomUUID()
        val input = """{"operationId":"$createOp","name":"$name"}"""
        val old = UUID.fromString(body(call(user.first, "/v1/me/lists", input, "POST"))["current"]["value"]["id"].asText())
        val editOp = UUID.randomUUID()
        body(edit(user.first, old, 1, "\"description\":\"옛 설명\"", editOp))
        val visibilityOp = UUID.randomUUID()
        body(visibility(user.first, old, 2, "private", visibilityOp))
        val source = story(user.second).first
        val addOp = UUID.randomUUID()
        body(add(user.first, old, source, 1, addOp))
        val deleteOp = UUID.randomUUID()
        body(deleteList(user.first, old, 4, deleteOp))
        val replacement = UUID.fromString(body(call(user.first, "/v1/me/lists", """{"operationId":"${UUID.randomUUID()}","name":"$name"}""", "POST"))["current"]["value"]["id"].asText())
        assertNotEquals(old, replacement)
        body(add(user.first, replacement, source, 1))
        sql.update("UPDATE app.list_item SET note='새 목록의 메모' WHERE list_id=?", replacement)
        val newRow = sql.queryForMap("SELECT * FROM app.story_list WHERE id=?", replacement)
        val newItem = sql.queryForMap("SELECT * FROM app.list_item WHERE list_id=?", replacement)
        val receiptCount = count("app.command_receipt", "actor_id", user.second)
        val replays = listOf(call(user.first, "/v1/me/lists", input, "POST"), edit(user.first, old, 1, "\"description\":\"옛 설명\"", editOp), visibility(user.first, old, 2, "private", visibilityOp), add(user.first, old, source, 1, addOp), deleteList(user.first, old, 4, deleteOp))
        for (response in replays) {
            val replay = body(response)
            assertTrue(replay["replayed"].asBoolean())
            assertEquals("deleted", replay["current"]["status"].asText())
            assertEquals(old.toString(), replay["current"]["id"].asText())
        }
        error(deleteList(user.first, replacement, 4, deleteOp), 409, "OPERATION_CONFLICT")
        error(edit(user.first, old, 4, "\"name\":\"부활\""), 404, "RESOURCE_UNAVAILABLE")
        assertEquals(newRow, sql.queryForMap("SELECT * FROM app.story_list WHERE id=?", replacement))
        assertEquals(newItem, sql.queryForMap("SELECT * FROM app.list_item WHERE list_id=?", replacement))
        assertEquals(receiptCount, count("app.command_receipt", "actor_id", user.second))
        assertEquals(0, count("app.list_item", "list_id", old))
        val owned = body(call(user.first, "/v1/me/lists"))["items"].map { it["id"].asText() }
        assertTrue(replacement.toString() in owned)
        assertFalse(old.toString() in owned)
    }

    /** 공개 철회가 rollback되면 옛 저장 효력과 페이지를 유지하고 같은 명령 재시도 때만 철회한다. */
    @Test
    fun managementFailedRevocationPreservesSavedAndCursor() {
        val owner = member()
        val viewer = member()
        val id = fixtureList(owner.second)
        (0..1).forEach { fixtureItem(id, story(owner.second).first, it, "공개 메모 $it") }
        sql.update("INSERT INTO app.saved_list(saver_id,list_id,active,saved_public_epoch,saved_at,version) VALUES(?,?,true,1,clock_timestamp(),9)", viewer.second, id)
        val saved = sql.queryForMap("SELECT * FROM app.saved_list WHERE list_id=?", id)
        val original = sql.queryForMap("SELECT * FROM app.story_list WHERE id=?", id)
        val path = "/v1/lists/$id/items?limit=1"
        val first = body(call(viewer.first, path))
        val next = "$path&cursor=${first["nextCursor"].asText()}"
        val op = UUID.randomUUID()
        failReceipt { visibility(owner.first, id, 1, "private", op) }
        assertEquals(original, sql.queryForMap("SELECT * FROM app.story_list WHERE id=?", id))
        val current = body(call(viewer.first, "/v1/lists/$id"))
        assertTrue(current["saved"].asBoolean())
        assertEquals(9, current["savedVersion"].asInt())
        assertEquals(1, current["saveCount"].asInt())
        val second = body(call(viewer.first, next))
        assertEquals(first["snapshot"], second["snapshot"])
        assertNotEquals(first["items"][0]["storyId"], second["items"][0]["storyId"])
        assertEquals(0, sql.queryForObject("SELECT count(*) FROM app.command_receipt WHERE actor_id=? AND operation_id=?", Int::class.java, owner.second, op))
        assertFalse(body(visibility(owner.first, id, 1, "private", op))["replayed"].asBoolean())
        error(call(viewer.first, next), 404, "RESOURCE_UNAVAILABLE")
        assertEquals(saved, sql.queryForMap("SELECT * FROM app.saved_list WHERE list_id=?", id))
    }

    /** 메타 변경은 구성 CAS를 소모하지 않아 대기한 소유 항목 명령과 scope 종료가 함께 확정된다. */
    @Test
    fun managementMetadataAndCompositionRemainIndependentUnderLock() {
        for (visibilityChange in listOf(false, true)) {
            for (action in listOf("add", "remove", "restore", "end")) {
                val user = member()
                val id = fixtureList(user.second)
                val story = story(user.second).first
                val lifetime = scope(user.first)
                fixtureItem(id, story, 0, "독립 메모")
                val incarnation = sql.queryForObject("SELECT incarnation FROM app.list_item WHERE list_id=?", UUID::class.java, id)!!
                val removal = if (action == "restore") UUID.fromString(body(remove(user.first, id, story, 1, incarnation, lifetime))["current"]["value"]["removalId"].asText()) else null
                val base = if (removal == null) 1L else 2L
                val result = ordered("story_list", "UPDATE", "WHEN (NEW.id='$id'::uuid)", { if (visibilityChange) visibility(user.first, id, 1, "private") else edit(user.first, id, 1, "\"description\":\"독립 메타\"") }, {
                    when (action) {
                        "add" -> add(user.first, id, story, base)
                        "remove" -> remove(user.first, id, story, base, incarnation, lifetime)
                        "restore" -> restore(user.first, id, checkNotNull(removal), lifetime)
                        else -> call(user.first, "/v1/me/library-scopes/$lifetime", """{"operationId":"${UUID.randomUUID()}","expectedVersion":1,"state":"ended"}""")
                    }
                })
                body(result.first)
                body(result.second)
                val value = body(call(user.first, "/v1/lists/$id"))
                assertEquals(2, value["metadataVersion"].asInt())
                assertEquals(base + if (action in setOf("add", "end")) 0 else 1, value["compositionVersion"].asLong())
                assertEquals(base + if (action == "end") 1 else 2, value["version"].asLong())
                if (action == "add" || action == "restore") assertEquals("독립 메모", sql.queryForObject("SELECT note FROM app.list_item WHERE list_id=?", String::class.java, id))
            }
        }
    }

    /** 응답을 업무 상태에 적용하지 않아도 같은 명령 재전송으로 commit을 확인하며 새 의도를 재적용하지 않는다. */
    @Test
    fun managementDiscardedResponsesRecoverThroughReceipt() {
        val user = member()
        val id = fixtureList(user.second)
        val editOp = UUID.randomUUID()
        edit(user.first, id, 1, "\"description\":\"확정\"", editOp)
        assertEquals(2, sql.queryForObject("SELECT version FROM app.story_list WHERE id=?", Int::class.java, id))
        assertTrue(body(edit(user.first, id, 1, "\"description\":\"확정\"", editOp))["replayed"].asBoolean())
        val visibilityOp = UUID.randomUUID()
        visibility(user.first, id, 2, "private", visibilityOp)
        assertEquals("private", body(call(user.first, "/v1/lists/$id"))["visibility"].asText())
        assertTrue(body(visibility(user.first, id, 2, "private", visibilityOp))["replayed"].asBoolean())
        val deleteOp = UUID.randomUUID()
        deleteList(user.first, id, 3, deleteOp)
        assertTrue(body(deleteList(user.first, id, 3, deleteOp))["replayed"].asBoolean())
        assertEquals(4, sql.queryForObject("SELECT version FROM app.story_list WHERE id=?", Int::class.java, id))
    }

    /** 변경 뒤 현재 결과 조회 실패도 성공 기본값으로 바꾸지 않고 원본과 receipt를 함께 되돌린다. */
    @Test
    fun managementProjectionFailureRollsBackAndKeepsRetry() {
        val user = member()
        val id = fixtureList(user.second)
        val before = sql.queryForMap("SELECT * FROM app.story_list WHERE id=?", id)
        val op = UUID.randomUUID()
        admin("REVOKE SELECT ON app.block FROM foundation_runtime")
        try {
            val response = edit(user.first, id, 1, "\"description\":\"재확인\"", op)
            error(response, 503, "FILTER_UNAVAILABLE")
            assertEquals("later", mapper.readTree(response.body())["retry"].asText())
        } finally {
            admin("GRANT SELECT ON app.block TO foundation_runtime")
        }
        assertEquals(before, sql.queryForMap("SELECT * FROM app.story_list WHERE id=?", id))
        assertEquals(0, sql.queryForObject("SELECT count(*) FROM app.command_receipt WHERE actor_id=? AND operation_id=?", Int::class.java, user.second, op))
        assertFalse(body(edit(user.first, id, 1, "\"description\":\"재확인\"", op))["replayed"].asBoolean())
    }

    /** 세 관리 endpoint 모두 인증·초기화·Publication 보호와 엄격한 전송 경계를 소비한다. */
    @Test
    fun managementAllRoutesEnforceAuthenticationAndTransport() {
        val user = member()
        val id = fixtureList(user.second)
        val publication = UUID.randomUUID()
        val publicationList = UUID.randomUUID()
        sql.update("INSERT INTO app.publication(id,name,handle) VALUES(?,'시험 출판물',?)", publication, "fixture-$publication")
        sql.update("INSERT INTO app.story_list(id,owner_publication_id,kind,name,name_key,description) VALUES(?,?,'custom','출판물 목록','출판물 목록','')", publicationList, publication)
        val uninitialized = authUser()
        for (method in listOf("PATCH", "PUT", "DELETE")) {
            val path = "/v1/lists/$id" + if (method == "PUT") "/visibility" else ""
            val input = when (method) {
                "PATCH" -> """{"operationId":"${UUID.randomUUID()}","expectedVersion":1,"name":"수정"}"""
                "PUT" -> """{"operationId":"${UUID.randomUUID()}","expectedVersion":1,"visibility":"private"}"""
                else -> null
            }
            val headers = if (method == "DELETE") mapOf("Idempotency-Key" to UUID.randomUUID().toString(), "X-Expected-Version" to "1") else emptyMap()
            error(call(null, path, input, method, headers), 401, "AUTH_REQUIRED")
            assertEquals(401, call(user.first, path, input, method, headers, "invalid").statusCode())
            for (kind in listOf("service", "anonymous", "missingSession", "badSession")) assertTrue(call(user.first, path, input, method, headers, token(user.first, kind)).statusCode() in setOf(401, 403))
            error(call(uninitialized, path, input, method, headers), 409, "ACCOUNT_NOT_INITIALIZED")
            error(call(user.first, path.replace(id.toString(), publicationList.toString()), input, method, headers), 404, "RESOURCE_UNAVAILABLE")
            for (query in listOf("?actor=${user.second}", "?view=library&view=public")) error(call(user.first, path + query, input, method, headers), 400, "VALIDATION_FAILED")
            error(call(user.first, path.replace(id.toString(), "bad"), input, method, headers), 400, "VALIDATION_FAILED")
            if (input != null) {
                for (bad in listOf("{}", input.replace("\"expectedVersion\":1", "\"expectedVersion\":null"), input.replace("\"expectedVersion\":1", "\"expectedVersion\":1.5"), input.replace("\"expectedVersion\":1", "\"expectedVersion\":9007199254740992"), input.dropLast(1) + ",\"actor\":\"${user.second}\"}", input.dropLast(1) + ",\"expectedVersion\":1}")) error(call(user.first, path, bad, method), 400, "VALIDATION_FAILED")
                error(call(user.first, path, """{"name":"${"x".repeat(65536)}"}""", method), 413, "PAYLOAD_TOO_LARGE")
                val wrongType = HttpRequest.newBuilder(URI("http://127.0.0.1:$port$path")).header("Authorization", "Bearer ${token(user.first)}").header("Content-Type", "text/plain").method(method, HttpRequest.BodyPublishers.ofString(input)).build()
                error(client.send(wrongType, HttpResponse.BodyHandlers.ofString()), 415, "UNSUPPORTED_MEDIA_TYPE")
            }
        }
        assertEquals(1, sql.queryForObject("SELECT version FROM app.story_list WHERE id=?", Int::class.java, id))
    }

    /** 명령 종류·사용자·목록의 지문 경계를 지키고 삭제 뒤 과거 메타 성공은 내용 없이 확인한다. */
    @Test
    fun managementReceiptScopesAndDeletedCurrent() {
        val one = member()
        val two = member()
        val first = fixtureList(one.second)
        val second = fixtureList(two.second)
        val other = fixtureList(one.second)
        val op = UUID.randomUUID()
        body(edit(one.first, first, 1, "\"name\":\"동일한 이름\"", op))
        body(edit(two.first, second, 1, "\"name\":\"동일한 이름\"", op))
        error(edit(one.first, other, 1, "\"name\":\"동일한 이름\"", op), 409, "OPERATION_CONFLICT")
        error(edit(two.first, first, 1, "\"name\":\"동일한 이름\""), 404, "RESOURCE_UNAVAILABLE")
        body(visibility(one.first, first, 2, "private", op))
        body(deleteList(one.first, first, 3, op))
        for (response in listOf(edit(one.first, first, 1, "\"name\":\"동일한 이름\"", op), visibility(one.first, first, 2, "private", op))) {
            val value = body(response)
            assertTrue(value["replayed"].asBoolean())
            assertEquals("deleted", value["current"]["status"].asText())
            assertEquals(setOf("status", "id"), value["current"].fieldNames().asSequence().toSet())
        }
        assertEquals(3, sql.queryForObject("SELECT count(*) FROM app.command_receipt WHERE actor_id=? AND operation_id=?", Int::class.java, one.second, op))
        assertEquals(2, body(call(two.first, "/v1/lists/$second"))["version"].asInt())
    }

    /** 같은 operation의 서로 다른 입력이 겹쳐도 하나의 지문만 확정되며 조회 페이지는 메타 변경을 감지한다. */
    @Test
    fun managementPayloadRacesAndMetadataPageInvalidation() {
        val user = member()
        for (action in listOf("edit", "visibility")) {
            val id = fixtureList(user.second)
            val op = UUID.randomUUID()
            val results = concurrent(user.second, listOf({ if (action == "edit") edit(user.first, id, 1, "\"description\":\"가\"", op) else visibility(user.first, id, 1, "private", op) }, { if (action == "edit") edit(user.first, id, 1, "\"description\":\"나\"", op) else visibility(user.first, id, 1, "public", op) }))
            assertEquals(listOf(200, 409), results.map { it.statusCode() }.sorted())
            error(results.first { it.statusCode() == 409 }, 409, "OPERATION_CONFLICT")
            assertEquals(2, sql.queryForObject("SELECT version FROM app.story_list WHERE id=?", Int::class.java, id))
        }
        val id = fixtureList(user.second)
        (0..1).forEach { fixtureItem(id, story(user.second).first, it, "메모") }
        val ownedPath = "/v1/me/lists?limit=1"
        val itemPath = "/v1/lists/$id/items?limit=1"
        val ownedCursor = body(call(user.first, ownedPath))["nextCursor"].asText()
        val itemCursor = body(call(null, itemPath))["nextCursor"].asText()
        body(edit(user.first, id, 1, "\"name\":\"새 표시 이름\""))
        error(call(user.first, "$ownedPath&cursor=$ownedCursor"), 409, "COLLECTION_CHANGED")
        error(call(null, "$itemPath&cursor=$itemCursor"), 409, "COLLECTION_CHANGED")
        val deletionOp = UUID.randomUUID()
        val deletionRace = ordered("story_list", "UPDATE", "WHEN (NEW.id='$id'::uuid AND NEW.deleted_at IS NOT NULL)", { deleteList(user.first, id, 2, deletionOp) }, { deleteList(user.first, id, 3, deletionOp) })
        body(deletionRace.first)
        error(deletionRace.second, 409, "OPERATION_CONFLICT")
    }

    /** 삭제가 actor 잠금을 먼저 보유하면 뒤의 메타·공개·항목·복구 명령은 종결 상태를 관측한다. */
    @Test
    fun managementDeletionWinsAgainstWaitingCommands() {
        for (action in listOf("edit", "visibility", "add", "remove", "restore")) {
            val user = member()
            val id = fixtureList(user.second)
            val story = story(user.second).first
            val lifetime = scope(user.first)
            fixtureItem(id, story, 0, "경합 메모")
            val incarnation = sql.queryForObject("SELECT incarnation FROM app.list_item WHERE list_id=?", UUID::class.java, id)!!
            val removal = if (action == "restore") UUID.fromString(body(remove(user.first, id, story, 1, incarnation, lifetime))["current"]["value"]["removalId"].asText()) else null
            val expected = if (removal == null) 1L else 2L
            val result = ordered("story_list", "UPDATE", "WHEN (NEW.id='$id'::uuid AND NEW.deleted_at IS NOT NULL)", { deleteList(user.first, id, expected) }, {
                when (action) {
                    "edit" -> edit(user.first, id, 1, "\"name\":\"늦은 수정\"")
                    "visibility" -> visibility(user.first, id, 1, "private")
                    "add" -> add(user.first, id, story, expected)
                    "remove" -> remove(user.first, id, story, expected, incarnation, lifetime)
                    else -> restore(user.first, id, checkNotNull(removal), lifetime)
                }
            })
            body(result.first)
            error(result.second, 404, "RESOURCE_UNAVAILABLE")
            assertEquals(0, count("app.list_item", "list_id", id))
            assertEquals(expected + 1, sql.queryForObject("SELECT version FROM app.story_list WHERE id=?", Long::class.java, id))
        }
    }

    /** 항목이나 메타 변경이 먼저 확정되면 대기한 삭제는 오래된 전체 버전으로 덮어쓰지 않는다. */
    @Test
    fun managementEarlierChangesInvalidateWaitingDeleteCas() {
        for (action in listOf("edit", "visibility", "add", "remove", "restore")) {
            val user = member()
            val id = fixtureList(user.second)
            val story = story(user.second).first
            val lifetime = scope(user.first)
            fixtureItem(id, story, 0, "먼저 확정할 메모")
            val incarnation = sql.queryForObject("SELECT incarnation FROM app.list_item WHERE list_id=?", UUID::class.java, id)!!
            val removal = if (action == "restore") UUID.fromString(body(remove(user.first, id, story, 1, incarnation, lifetime))["current"]["value"]["removalId"].asText()) else null
            val expected = if (removal == null) 1L else 2L
            val result = ordered("story_list", "UPDATE", "WHEN (NEW.id='$id'::uuid AND NEW.deleted_at IS NULL)", {
                when (action) {
                    "edit" -> edit(user.first, id, 1, "\"description\":\"먼저 변경\"")
                    "visibility" -> visibility(user.first, id, 1, "private")
                    "add" -> add(user.first, id, story, expected)
                    "remove" -> remove(user.first, id, story, expected, incarnation, lifetime)
                    else -> restore(user.first, id, checkNotNull(removal), lifetime)
                }
            }, { deleteList(user.first, id, expected) })
            body(result.first)
            error(result.second, 409, "VERSION_CONFLICT")
            assertEquals(expected + 1, sql.queryForObject("SELECT version FROM app.story_list WHERE id=?", Long::class.java, id))
            body(deleteList(user.first, id, expected + 1))
        }
    }

    /** scope 종료와 목록 삭제는 양방향 선행 경합에서도 같은 원문을 남기지 않고 종결 의미를 보존한다. */
    @Test
    fun managementScopeEndAndDeleteKeepLockOrder() {
        for (endFirst in listOf(true, false)) {
            val user = member()
            val id = fixtureList(user.second)
            val lifetime = scope(user.first)
            val removal = fixtureRemoval(user.second, id, lifetime, "active")
            val ending = """{"operationId":"${UUID.randomUUID()}","expectedVersion":1,"state":"ended"}"""
            val result = if (endFirst) ordered("library_undo_scope", "UPDATE", "WHEN (NEW.id='$lifetime'::uuid)", { call(user.first, "/v1/me/library-scopes/$lifetime", ending) }, { deleteList(user.first, id, 1) }) else ordered("story_list", "UPDATE", "WHEN (NEW.id='$id'::uuid)", { deleteList(user.first, id, 1) }, { call(user.first, "/v1/me/library-scopes/$lifetime", ending) })
            body(result.first)
            body(result.second)
            assertEquals(if (endFirst) "ended" else "invalidated", sql.queryForObject("SELECT state FROM app.list_item_removal WHERE id=?", String::class.java, removal))
            assertEquals(0, sql.queryForObject("SELECT num_nonnulls(note_snapshot,previous_story_id,next_story_id,original_index) FROM app.list_item_removal WHERE id=?", Int::class.java, removal))
            assertEquals("ended", sql.queryForObject("SELECT state FROM app.library_undo_scope WHERE id=?", String::class.java, lifetime))
        }
    }

    /** 공개 철회·삭제의 미확정 조회와 commit 뒤 단건·페이지 접근을 서로 다른 연결로 구분한다. */
    @Test
    fun managementReadersObserveCommitBoundaryAndCurrentAccess() {
        for (deleting in listOf(false, true)) {
            val user = member()
            val id = fixtureList(user.second)
            (0..1).forEach { fixtureItem(id, story(user.second).first, it) }
            val path = "/v1/lists/$id/items?limit=1"
            val cursor = body(call(null, path))["nextCursor"].asText()
            val pool = Executors.newSingleThreadExecutor()
            try {
                db.admin().use { guard ->
                    guard.autoCommit = false
                    guard.createStatement().use { it.execute("SELECT id FROM app.story_list WHERE id='$id' FOR NO KEY UPDATE") }
                    try {
                        val command = pool.submit<HttpResponse<String>> { if (deleting) deleteList(user.first, id, 1) else visibility(user.first, id, 1, "private") }
                        awaitLocks(guard, 1)
                        body(call(null, "/v1/lists/$id"))
                        body(call(null, "$path&cursor=$cursor"))
                        guard.commit()
                        body(command.get(10, TimeUnit.SECONDS))
                    } finally {
                        guard.rollback()
                    }
                }
            } finally {
                pool.shutdownNow()
                assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS))
            }
            error(call(null, "/v1/lists/$id"), 404, "RESOURCE_UNAVAILABLE")
            error(call(null, "$path&cursor=$cursor"), 404, "RESOURCE_UNAVAILABLE")
        }
    }

    /** 삭제는 원문과 최소 결과를 보존하며 과거 생성·추가·제거·복구를 다시 적용하지 않는다. */
    @Test
    fun managementDeletionPreservesSourcesAndPastResults() {
        val user = member()
        val viewer = member()
        val createOp = UUID.randomUUID()
        val createBody = """{"operationId":"$createOp","name":"삭제 ${UUID.randomUUID()}"}"""
        val id = UUID.fromString(body(call(user.first, "/v1/me/lists", createBody, "POST"))["current"]["value"]["id"].asText())
        val story = story(user.second).first
        val lifetime = scope(user.first)
        val addOp = UUID.randomUUID()
        val added = body(add(user.first, id, story, 1, addOp))["current"]["value"]["item"]
        sql.update("UPDATE app.list_item SET note='복구 원문' WHERE list_id=?", id)
        val removeOp = UUID.randomUUID()
        val originalInc = UUID.fromString(added["incarnation"].asText())
        val removal = UUID.fromString(body(remove(user.first, id, story, 2, originalInc, lifetime, removeOp))["current"]["value"]["removalId"].asText())
        val restoreOp = UUID.randomUUID()
        val restoredInc = UUID.fromString(body(restore(user.first, id, removal, lifetime, restoreOp))["current"]["value"]["item"]["incarnation"].asText())
        val active = UUID.fromString(body(remove(user.first, id, story, 4, restoredInc, lifetime))["current"]["value"]["removalId"].asText())
        body(add(user.first, id, story(user.second).first, 5))
        val other = fixtureList(viewer.second)
        fixtureItem(other, story, 0, "다른 계정 메모")
        val otherRow = sql.queryForMap("SELECT * FROM app.list_item WHERE list_id=?", other)
        sql.update("INSERT INTO app.saved_list(saver_id,list_id,active,saved_public_epoch,saved_at) VALUES(?,?,true,1,clock_timestamp())", viewer.second, id)
        val saved = sql.queryForMap("SELECT * FROM app.saved_list WHERE list_id=?", id)
        val discussion = UUID.randomUUID()
        val report = UUID.randomUUID()
        sql.update("INSERT INTO app.discussion(id,target_kind,list_id) VALUES(?,'list',?)", discussion, id)
        sql.update("INSERT INTO app.report(id,actor_id,operation_id,request_fingerprint,target_kind,list_id,reason,details) VALUES(?,?,?,?,'list',?,'spam','합성 신고 보존')", report, viewer.second, UUID.randomUUID(), ByteArray(32), id)
        val reportRow = sql.queryForObject("SELECT to_jsonb(r)::text FROM app.report r WHERE id=?", String::class.java, report)
        val discussionRow = sql.queryForMap("SELECT * FROM app.discussion WHERE id=?", discussion)
        val restoredRow = sql.queryForObject("SELECT to_jsonb(r)::text FROM app.list_item_removal r WHERE id=?", String::class.java, removal)
        val op = UUID.randomUUID()
        val deleted = body(deleteList(user.first, id, 6, op))
        assertEquals(7, deleted["appliedVersion"].asInt())
        assertEquals("deleted", deleted["current"]["status"].asText())
        val row = sql.queryForMap("SELECT * FROM app.story_list WHERE id=?", id)
        for (field in listOf("name", "name_key", "description")) assertEquals(null, row[field])
        assertEquals("{}", row["reference_display"].toString())
        assertEquals(row["deleted_at"], row["updated_at"])
        assertEquals(2L, row["metadata_version"])
        assertEquals(7L, row["composition_version"])
        assertEquals(2L, row["public_epoch"])
        assertEquals(0, count("app.list_item", "list_id", id))
        assertEquals("invalidated", sql.queryForObject("SELECT state FROM app.list_item_removal WHERE id=?", String::class.java, active))
        assertEquals(0, sql.queryForObject("SELECT num_nonnulls(note_snapshot,previous_story_id,next_story_id,original_index) FROM app.list_item_removal WHERE id=?", Int::class.java, active))
        assertEquals(restoredRow, sql.queryForObject("SELECT to_jsonb(r)::text FROM app.list_item_removal r WHERE id=?", String::class.java, removal))
        assertEquals(saved, sql.queryForMap("SELECT * FROM app.saved_list WHERE list_id=?", id))
        assertEquals(otherRow, sql.queryForMap("SELECT * FROM app.list_item WHERE list_id=?", other))
        assertEquals(discussionRow, sql.queryForMap("SELECT * FROM app.discussion WHERE id=?", discussion))
        assertEquals(reportRow, sql.queryForObject("SELECT to_jsonb(r)::text FROM app.report r WHERE id=?", String::class.java, report))
        assertEquals("합성 신고 보존", sql.queryForObject("SELECT details FROM app.report WHERE id=?", String::class.java, report))
        assertEquals(1, count("app.story", "id", story))
        for (response in listOf(deleteList(user.first, id, 6, op), call(user.first, "/v1/me/lists", createBody, "POST"), add(user.first, id, story, 1, addOp), remove(user.first, id, story, 2, originalInc, lifetime, removeOp), restore(user.first, id, removal, lifetime, restoreOp))) {
            val replay = body(response)
            assertTrue(replay["replayed"].asBoolean())
            assertEquals("deleted", replay["current"]["status"].asText())
        }
        for (response in listOf(call(user.first, "/v1/lists/$id"), call(null, "/v1/lists/$id/items"), add(user.first, id, story, 7), remove(user.first, id, story, 7, restoredInc, lifetime), restore(user.first, id, active, lifetime), edit(user.first, id, 2, "\"name\":\"재활성화\""), visibility(user.first, id, 2, "public"), deleteList(user.first, id, 7))) error(response, 404, "RESOURCE_UNAVAILABLE")
        assertEquals(restoredInc, sql.queryForObject("SELECT result_id FROM app.command_receipt WHERE actor_id=? AND command_kind='library.item.restore' AND operation_id=?", UUID::class.java, user.second, restoreOp))
    }

    /** 종결 상태별 제거 표식과 다른 목록의 활성 복구 원문은 삭제에서 보존한다. */
    @Test
    fun managementDeletionPreservesTerminalRemovalsAndOtherScopes() {
        val user = member()
        val id = fixtureList(user.second)
        val other = fixtureList(user.second)
        val lifetime = scope(user.first)
        val states = listOf("active", "restored", "invalidated", "ended")
        val markers = states.associateWith { state -> fixtureRemoval(user.second, id, lifetime, state) }
        val separate = fixtureRemoval(user.second, other, scope(user.first), "active")
        val before = markers.filterKeys { it != "active" }.mapValues { sql.queryForMap("SELECT state,restored_incarnation,applied_version FROM app.list_item_removal WHERE id=?", it.value) }
        val separateBefore = sql.queryForMap("SELECT state,note_snapshot,original_index FROM app.list_item_removal WHERE id=?", separate)
        body(deleteList(user.first, id, 1))
        before.forEach { (state, row) -> assertEquals(row, sql.queryForMap("SELECT state,restored_incarnation,applied_version FROM app.list_item_removal WHERE id=?", markers.getValue(state))) }
        assertEquals(separateBefore, sql.queryForMap("SELECT state,note_snapshot,original_index FROM app.list_item_removal WHERE id=?", separate))
        assertEquals("active", sql.queryForObject("SELECT state FROM app.library_undo_scope WHERE id=?", String::class.java, lifetime))
    }

    /** 삭제의 중간 removal 실패와 마지막 receipt 실패 모두 목록·항목·원문을 되돌린다. */
    @Test
    fun managementDeletionRollsBackPayloadAndReceiptFailures() {
        val user = member()
        val id = fixtureList(user.second)
        fixtureItem(id, story(user.second).first, 0, "기존 메모")
        val removal = fixtureRemoval(user.second, id, scope(user.first), "active")
        val before = sql.queryForMap("SELECT * FROM app.story_list WHERE id=?", id)
        val item = sql.queryForMap("SELECT * FROM app.list_item WHERE list_id=?", id)
        val payload = sql.queryForMap("SELECT state,note_snapshot,original_index FROM app.list_item_removal WHERE id=?", removal)
        val op = UUID.randomUUID()
        failReceipt { deleteList(user.first, id, 1, op) }
        assertEquals(before, sql.queryForMap("SELECT * FROM app.story_list WHERE id=?", id))
        admin("CREATE FUNCTION app.list_payload_reject() RETURNS trigger LANGUAGE plpgsql AS 'BEGIN RAISE EXCEPTION USING ERRCODE=''23514'', MESSAGE=''synthetic failure''; END'; CREATE TRIGGER list_payload_reject BEFORE UPDATE ON app.list_item_removal FOR EACH ROW EXECUTE FUNCTION app.list_payload_reject()")
        try {
            error(deleteList(user.first, id, 1, op), 500, "INTERNAL_ERROR")
        } finally {
            admin("DROP TRIGGER list_payload_reject ON app.list_item_removal; DROP FUNCTION app.list_payload_reject()")
        }
        assertEquals(before, sql.queryForMap("SELECT * FROM app.story_list WHERE id=?", id))
        assertEquals(item, sql.queryForMap("SELECT * FROM app.list_item WHERE list_id=?", id))
        assertEquals(payload, sql.queryForMap("SELECT state,note_snapshot,original_index FROM app.list_item_removal WHERE id=?", removal))
        assertEquals(0, sql.queryForObject("SELECT count(*) FROM app.command_receipt WHERE actor_id=? AND command_kind='library.list.delete' AND operation_id=?", Int::class.java, user.second, op))
        assertFalse(body(deleteList(user.first, id, 1, op))["replayed"].asBoolean())
    }

    /** 삭제는 메타 버전 대신 항목 변경까지 포함하는 전체 버전을 검사하고 네 증가값 상한을 지킨다. */
    @Test
    fun managementDeletionWholeVersionAndCeilings() {
        val user = member()
        val id = fixtureList(user.second)
        body(add(user.first, id, story(user.second).first, 1))
        error(deleteList(user.first, id, 1), 409, "VERSION_CONFLICT")
        val same = body(edit(user.first, id, 1, "\"description\":\"메타는 별개\""))["current"]["value"]
        assertEquals(3, same["version"].asInt())
        assertEquals(2, same["metadataVersion"].asInt())
        val maximum = 9007199254740991L
        for (column in listOf("version", "metadata_version", "composition_version", "public_epoch")) {
            val target = fixtureList(user.second)
            sql.update("UPDATE app.story_list SET $column=? WHERE id=?", maximum, target)
            val expected = if (column == "version") maximum else 1L
            error(deleteList(user.first, target, expected), 409, "VERSION_EXHAUSTED")
            assertEquals(null, sql.queryForMap("SELECT deleted_at FROM app.story_list WHERE id=?", target)["deleted_at"])
            sql.update("UPDATE app.story_list SET $column=? WHERE id=?", maximum - 1, target)
            val acceptedExpected = if (column == "version") maximum - 1 else 1L
            val op = UUID.randomUUID()
            body(deleteList(user.first, target, acceptedExpected, op))
            assertTrue(body(deleteList(user.first, target, acceptedExpected, op))["replayed"].asBoolean())
            assertEquals(maximum, sql.queryForObject("SELECT $column FROM app.story_list WHERE id=?", Long::class.java, target))
        }
    }

    /** 삭제 헤더의 중복·형식·본문과 기본 목록·다른 소유권을 실제 HTTP로 검사한다. */
    @Test
    fun managementDeletionHeadersAndProtection() {
        val user = member()
        val id = fixtureList(user.second)
        val reading = UUID.fromString(body(call(user.first, "/v1/me/lists"))["items"][0]["id"].asText())
        error(deleteList(user.first, reading, 1), 403, "PROTECTED_READING_LIST")
        error(deleteList(member().first, id, 1), 404, "RESOURCE_UNAVAILABLE")
        for (value in listOf("", "null", "01", "-1", "+1", "1.0", "1e0", "9007199254740992")) error(call(user.first, "/v1/lists/$id", method = "DELETE", headers = mapOf("Idempotency-Key" to UUID.randomUUID().toString(), "X-Expected-Version" to value)), 400, "VALIDATION_FAILED")
        error(call(user.first, "/v1/lists/$id", method = "DELETE"), 400, "VALIDATION_FAILED")
        error(call(user.first, "/v1/lists/$id", "{}", "DELETE", mapOf("Idempotency-Key" to UUID.randomUUID().toString(), "X-Expected-Version" to "1")), 400, "VALIDATION_FAILED")
        val request = HttpRequest.newBuilder(URI("http://127.0.0.1:$port/v1/lists/$id")).header("Authorization", "Bearer ${token(user.first)}").header("Idempotency-Key", UUID.randomUUID().toString()).header("X-Expected-Version", "1").header("X-Expected-Version", "1").DELETE().build()
        error(client.send(request, HttpResponse.BodyHandlers.ofString()), 400, "VALIDATION_FAILED")
        val op = UUID.randomUUID()
        val results = concurrent(user.second, listOf({ deleteList(user.first, id, 1, op) }, { deleteList(user.first, id, 1, op) }))
        assertEquals(listOf(false, true), results.map { body(it)["replayed"].asBoolean() }.sorted())
        error(deleteList(user.first, id, 2, op), 409, "OPERATION_CONFLICT")
    }

    /** 기존 관리·복구 API가 아직 없는 종결 표식도 원본 제약을 만족하는 합성 자료로 준비한다. */
    private fun fixtureRemoval(actor: UUID, list: UUID, lifetime: UUID, state: String): UUID {
        val id = UUID.randomUUID()
        sql.update("INSERT INTO app.list_item_removal(id,actor_id,operation_id,request_fingerprint,scope_id,list_id,story_id,removed_incarnation,state,note_snapshot,original_index,applied_version,restored_incarnation) VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?)", id, actor, UUID.randomUUID(), ByteArray(32), lifetime, list, story(actor).first, UUID.randomUUID(), state, if (state == "active") "임시 복구 원문" else null, if (state == "active") 0 else null, 1, if (state == "restored") UUID.randomUUID() else null)
        return id
    }

    /** 전체 삭제의 명령과 전체 버전은 JSON 없이 헤더로 전달한다. */
    private fun deleteList(subject: UUID, list: UUID, version: Long, operation: UUID = UUID.randomUUID()): HttpResponse<String> = call(subject, "/v1/lists/$list", method = "DELETE", headers = mapOf("Idempotency-Key" to operation.toString(), "X-Expected-Version" to version.toString()))

    /** 공개 철회는 저장 원본을 삭제하지 않고 재공개 뒤에도 옛 epoch의 효력을 끊는다. */
    @Test
    fun managementVisibilityRevokesSavedEpochAndPages() {
        val owner = member()
        val viewer = member()
        val id = fixtureList(owner.second)
        (0..1).forEach { fixtureItem(id, story(owner.second).first, it, "메모 $it") }
        sql.update("INSERT INTO app.saved_list(saver_id,list_id,active,saved_public_epoch,saved_at,version) VALUES(?,?,true,1,clock_timestamp(),3)", viewer.second, id)
        val saved = sql.queryForMap("SELECT * FROM app.saved_list WHERE list_id=?", id)
        assertTrue(body(call(viewer.first, "/v1/lists/$id"))["saved"].asBoolean())
        val path = "/v1/lists/$id/items?limit=1"
        val cursor = body(call(viewer.first, path))["nextCursor"].asText()
        val op = UUID.randomUUID()
        val private = body(visibility(owner.first, id, 1, "private", op))["current"]["value"]
        assertEquals(2, private["publicEpoch"].asInt())
        assertEquals(2, private["metadataVersion"].asInt())
        assertEquals(1, private["compositionVersion"].asInt())
        error(call(viewer.first, "/v1/lists/$id"), 404, "RESOURCE_UNAVAILABLE")
        error(call(null, path), 404, "RESOURCE_UNAVAILABLE")
        error(call(viewer.first, "$path&cursor=$cursor"), 404, "RESOURCE_UNAVAILABLE")
        val same = body(visibility(owner.first, id, 2, "private"))["current"]["value"]
        assertEquals(private["updatedAt"], same["updatedAt"])
        assertEquals(2, same["publicEpoch"].asInt())
        body(visibility(owner.first, id, 3, "public"))
        val returned = body(call(viewer.first, "/v1/lists/$id"))
        assertFalse(returned["saved"].asBoolean())
        assertEquals(3, returned["savedVersion"].asInt())
        assertEquals(0, returned["saveCount"].asInt())
        assertEquals(saved, sql.queryForMap("SELECT * FROM app.saved_list WHERE list_id=?", id))
        error(call(viewer.first, "$path&cursor=$cursor"), 409, "COLLECTION_CHANGED")
        val replay = body(visibility(owner.first, id, 1, "private", op))
        assertTrue(replay["replayed"].asBoolean())
        assertEquals(2, replay["appliedVersion"].asInt())
        assertEquals("public", replay["current"]["value"]["visibility"].asText())
        assertEquals(4, replay["current"]["value"]["version"].asInt())
    }

    /** 이름 수정과 공개 명령은 같은 메타 버전을 경쟁하며 receipt 실패는 공개 철회도 되돌린다. */
    @Test
    fun managementVisibilitySharesMetadataCasAndRollsBack() {
        val user = member()
        val id = fixtureList(user.second)
        val race = concurrent(user.second, listOf({ visibility(user.first, id, 1, "private") }, { edit(user.first, id, 1, "\"description\":\"수정\"") }))
        assertEquals(listOf(200, 409), race.map { it.statusCode() }.sorted())
        error(race.first { it.statusCode() == 409 }, 409, "VERSION_CONFLICT")
        val before = sql.queryForMap("SELECT * FROM app.story_list WHERE id=?", id)
        failReceipt { visibility(user.first, id, 2, if (before["visibility"] == "public") "private" else "public") }
        assertEquals(before, sql.queryForMap("SELECT * FROM app.story_list WHERE id=?", id))
        val op = UUID.randomUUID()
        val duplicate = concurrent(user.second, listOf({ visibility(user.first, id, 2, "private", op) }, { visibility(user.first, id, 2, "private", op) }))
        assertEquals(listOf(false, true), duplicate.map { body(it)["replayed"].asBoolean() }.sorted())
        error(visibility(user.first, id, 2, "public", op), 409, "OPERATION_CONFLICT")
    }

    /** 공개 세대 상한은 실제 철회만 막으며 같은 상태 승인과 과거 성공 확인을 혼동하지 않는다. */
    @Test
    fun managementVisibilityCeilingsAndProtection() {
        val user = member()
        val maximum = 9007199254740991L
        for (field in listOf("version", "metadata_version", "public_epoch")) {
            val id = fixtureList(user.second)
            sql.update("UPDATE app.story_list SET $field=? WHERE id=?", maximum - 1, id)
            val expected = if (field == "metadata_version") maximum - 1 else 1L
            val op = UUID.randomUUID()
            body(visibility(user.first, id, expected, "private", op))
            assertTrue(body(visibility(user.first, id, expected, "private", op))["replayed"].asBoolean())
            if (field == "public_epoch") {
                body(visibility(user.first, id, 2, "private"))
                body(visibility(user.first, id, 3, "public"))
                error(visibility(user.first, id, 4, "private"), 409, "VERSION_EXHAUSTED")
            } else {
                error(visibility(user.first, id, expected + 1, "private"), 409, "VERSION_EXHAUSTED")
            }
        }
        val reading = UUID.fromString(body(call(user.first, "/v1/me/lists"))["items"][0]["id"].asText())
        error(visibility(user.first, reading, 1, "private"), 403, "PROTECTED_READING_LIST")
        error(visibility(member().first, reading, 1, "public"), 404, "RESOURCE_UNAVAILABLE")
        for (value in listOf("", "unlisted", "null")) error(visibility(user.first, reading, 1, value), 400, "VALIDATION_FAILED")
        error(call(user.first, "/v1/lists/$reading/visibility", """{"operationId":"${UUID.randomUUID()}","expectedVersion":1,"visibility":null}"""), 400, "VALIDATION_FAILED")
    }

    /** 공개 명령의 operation과 기대 메타 버전을 고정해 재시도를 재현한다. */
    private fun visibility(subject: UUID, list: UUID, version: Long, value: String, operation: UUID = UUID.randomUUID()): HttpResponse<String> = call(subject, "/v1/lists/$list/visibility", """{"operationId":"$operation","expectedVersion":$version,"visibility":"$value"}""")

    /** PATCH는 생략값을 보존하고 동일 내용의 새 승인과 과거 성공 재확인을 구분한다. */
    @Test
    fun managementPatchPreservesOmittedFieldsAndVersions() {
        val user = member()
        val id = fixtureList(user.second)
        val story = story(user.second).first
        fixtureItem(id, story, 0, "유지할 메모")
        val item = sql.queryForMap("SELECT * FROM app.list_item WHERE list_id=?", id)
        val first = body(edit(user.first, id, 1, "\"name\":\"  가\\u00a0😀  \""))["current"]["value"]
        assertEquals("가 😀", first["name"].asText())
        assertEquals("", first["description"].asText())
        assertEquals(2, first["metadataVersion"].asInt())
        assertEquals(1, first["compositionVersion"].asInt())
        assertEquals(1, first["publicEpoch"].asInt())
        val operation = UUID.randomUUID()
        val same = body(edit(user.first, id, 2, "\"name\":\"가 😀\"", operation))
        assertFalse(same["replayed"].asBoolean())
        assertEquals(first["updatedAt"], same["current"]["value"]["updatedAt"])
        assertEquals(3, same["current"]["value"]["metadataVersion"].asInt())
        body(edit(user.first, id, 3, "\"description\":\"  가\\n보존  \""))
        val replay = body(edit(user.first, id, 2, "\"name\":\"가 😀\"", operation))
        assertTrue(replay["replayed"].asBoolean())
        assertEquals(3, replay["appliedVersion"].asInt())
        assertEquals(4, replay["current"]["value"]["version"].asInt())
        assertEquals("  가\n보존  ", replay["current"]["value"]["description"].asText())
        error(edit(user.first, id, 2, "\"description\":\"가 😀\"", operation), 409, "OPERATION_CONFLICT")
        error(edit(user.first, id, 3, "\"description\":\"늦은 수정\""), 409, "VERSION_CONFLICT")
        assertEquals(item, sql.queryForMap("SELECT * FROM app.list_item WHERE list_id=?", id))
    }

    /** 명시 null·권한 필드와 기본 목록·다른 소유자의 수정을 실제 HTTP에서 거절한다. */
    @Test
    fun managementPatchStrictInputsAndOwnership() {
        val user = member()
        val id = fixtureList(user.second)
        for (fields in listOf("", "\"name\":null", "\"description\":null", "\"name\":4", "\"name\":\"\"", "\"name\":\"Reading list\"", "\"name\":\"가\",\"name\":\"나\"", "\"name\":\"가\",\"owner\":\"${user.second}\"", "\"description\":\"${"😀".repeat(281)}\"", "\"name\":\"${"😀".repeat(61)}\"")) {
            error(edit(user.first, id, 1, fields), 400, "VALIDATION_FAILED")
        }
        val reading = UUID.fromString(body(call(user.first, "/v1/me/lists"))["items"][0]["id"].asText())
        error(edit(user.first, reading, 1, "\"name\":\"변경\""), 403, "PROTECTED_READING_LIST")
        error(edit(member().first, id, 1, "\"name\":\"변경\""), 404, "RESOURCE_UNAVAILABLE")
        error(edit(null, id, 1, "\"name\":\"변경\""), 401, "AUTH_REQUIRED")
        body(edit(user.first, id, 1, "\"name\":\"${"😀".repeat(60)}\",\"description\":\"${"😀".repeat(280)}\""))
    }

    /** 이름 경쟁과 같은 메타 버전 경쟁을 실제 독립 연결의 잠금 대기 후 확정한다. */
    @Test
    fun managementPatchConcurrencyAndReceiptRollback() {
        val user = member()
        val one = fixtureList(user.second)
        val two = fixtureList(user.second)
        val name = "공통 ${UUID.randomUUID()}"
        val result = concurrent(user.second, listOf({ edit(user.first, one, 1, "\"name\":\"$name\"") }, { edit(user.first, two, 1, "\"name\":\"$name\"") }))
        assertEquals(listOf(200, 409), result.map { it.statusCode() }.sorted())
        error(result.first { it.statusCode() == 409 }, 409, "LIST_NAME_CONFLICT")
        val id = fixtureList(user.second)
        val race = concurrent(user.second, listOf({ edit(user.first, id, 1, "\"description\":\"첫째\"") }, { edit(user.first, id, 1, "\"description\":\"둘째\"") }))
        assertEquals(listOf(200, 409), race.map { it.statusCode() }.sorted())
        error(race.first { it.statusCode() == 409 }, 409, "VERSION_CONFLICT")
        val before = sql.queryForMap("SELECT * FROM app.story_list WHERE id=?", id)
        failReceipt { edit(user.first, id, 2, "\"name\":\"되돌릴 이름\"") }
        assertEquals(before, sql.queryForMap("SELECT * FROM app.story_list WHERE id=?", id))
    }

    /** 메타 버전과 전체 버전의 상한을 각각 검사하고 확정된 명령은 상한에서도 재확인한다. */
    @Test
    fun managementPatchCeilingsAndOperationRace() {
        val user = member()
        val id = fixtureList(user.second)
        val operation = UUID.randomUUID()
        val result = concurrent(user.second, listOf({ edit(user.first, id, 1, "\"description\":\"같음\"", operation) }, { edit(user.first, id, 1, "\"description\":\"같음\"", operation) }))
        assertEquals(listOf(false, true), result.map { body(it)["replayed"].asBoolean() }.sorted())
        val maximum = 9007199254740991L
        for (field in listOf("version", "metadata_version")) {
            val target = fixtureList(user.second)
            sql.update("UPDATE app.story_list SET $field=? WHERE id=?", maximum - 1, target)
            val expected = if (field == "version") 1L else maximum - 1
            val op = UUID.randomUUID()
            body(edit(user.first, target, expected, "\"description\":\"한계\"", op))
            error(edit(user.first, target, expected + 1, "\"description\":\"한계\""), 409, "VERSION_EXHAUSTED")
            assertTrue(body(edit(user.first, target, expected, "\"description\":\"한계\"", op))["replayed"].asBoolean())
        }
    }

    /** 부분 갱신 요청을 JSON 그대로 전달하여 생략과 명시 null을 함께 검사한다. */
    private fun edit(subject: UUID?, list: UUID, version: Long, fields: String, operation: UUID = UUID.randomUUID()): HttpResponse<String> = call(subject, "/v1/lists/$list", """{"operationId":"$operation","expectedVersion":$version${if (fields.isEmpty()) "" else ",$fields"}}""", "PATCH")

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
        if (code in setOf("COMPOSITION_CHANGED", "ITEM_CHANGED", "VERSION_CONFLICT")) assertEquals("reload", value["retry"].asText())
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
