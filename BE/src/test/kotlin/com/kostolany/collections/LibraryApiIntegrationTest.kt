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
    private val visitKey = java.security.SecureRandom().generateSeed(32)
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

    /** 응답 작성자의 선택 차단은 출판물 목록 소유권과 다르며 부모의 종류도 일치해야 한다. */
    @Test
    fun reportForPublicationReplyUsesItsTypedParentAndWriter() {
        val actor = member()
        val author = member()
        val other = member()
        val target = story(other.second).first
        val publication = UUID.randomUUID()
        sql.update("INSERT INTO app.publication(id,name,handle) VALUES(?,'출판물',?)", publication, "report-reply-$publication")
        sql.update("INSERT INTO app.story_list(id,owner_publication_id,kind,name,name_key,description,visibility) VALUES(?,?,'custom','출판 목록','출판 목록','','public')", target, publication)
        fixtureDiscussion("story", target)
        val listDiscussion = fixtureDiscussion("list", target)
        val deletedParent = fixtureResponse(listDiscussion, other.second, deleted = true)
        val reply = fixtureResponse(listDiscussion, author.second, deletedParent)
        val operation = UUID.randomUUID()
        val wrong = reportInput("response", reply, parent = "story" to target, version = 0, operation = operation)
        val failed = report(actor.first, wrong)
        error(failed, 400, "VALIDATION_FAILED")
        assertEquals("/parent", mapper.readTree(failed.body())["fieldErrors"][0]["path"].asText())
        assertEquals(0, count("app.report", "actor_id", actor.second))
        assertEquals(0, count("app.block", "actor_id", actor.second))

        val correct = reportInput("response", reply, parent = "list" to target, version = 0, operation = operation)
        val accepted = body(report(actor.first, correct))
        assertFalse(accepted["replayed"].asBoolean())
        assertEquals(author.second.toString(), accepted["blockedWriterId"].asText())
        val id = UUID.fromString(accepted["id"].asText())
        val row = sql.queryForMap("SELECT response_id,discussion_id,blocked_writer_id FROM app.report WHERE id=?", id)
        assertEquals(mapOf("response_id" to reply, "discussion_id" to listDiscussion, "blocked_writer_id" to author.second), row)
        assertEquals(author.second, sql.queryForObject("SELECT writer_id FROM app.block WHERE actor_id=?", UUID::class.java, actor.second))
        body(call(actor.first, "/v1/lists/$target"))
        body(call(actor.first, "/v1/stories/$target"))
        assertEquals(accepted["id"], body(call(actor.first, "/v1/me/report-operations/$operation"))["id"])
        error(report(actor.first, wrong), 409, "OPERATION_CONFLICT")
    }

    /** 커밋의 직렬화 실패 뒤 한 번만 재시도하고 예산을 넘으면 기존 차단 표식을 보존한다. */
    @Test
    fun reportCommitRetryRespectsBudgetAndPreservesBlock() {
        for (failures in 1..2) {
            val actor = member()
            val author = member()
            body(block(actor.first, author.second, 0, false))
            val before = sql.queryForObject("SELECT to_jsonb(b)::text FROM app.block b WHERE actor_id=?", String::class.java, actor.second)
            val operation = UUID.randomUUID()
            val path = "/v1/me/report-operations/$operation"
            val input = reportInput("writer", author.second, version = 1, operation = operation)
            admin("CREATE SEQUENCE app.report_commit_retry_attempt; CREATE FUNCTION app.report_commit_retry() RETURNS trigger LANGUAGE plpgsql SECURITY DEFINER SET search_path=pg_catalog AS 'BEGIN IF nextval(''app.report_commit_retry_attempt'') <= $failures THEN RAISE EXCEPTION USING ERRCODE=''40001'', MESSAGE=''synthetic report commit retry''; END IF; RETURN NEW; END'; CREATE CONSTRAINT TRIGGER report_commit_retry AFTER INSERT ON app.report DEFERRABLE INITIALLY DEFERRED FOR EACH ROW EXECUTE FUNCTION app.report_commit_retry()")
            try {
                val response = report(actor.first, input)
                if (failures == 1) {
                    val accepted = body(response)
                    assertFalse(accepted["replayed"].asBoolean())
                    assertEquals(accepted["id"], body(call(actor.first, path))["id"])
                } else {
                    error(response, 503, "WRITE_RETRY_REQUIRED")
                    assertEquals("sameOperation", mapper.readTree(response.body())["retry"].asText())
                    error(call(actor.first, path), 404, "OPERATION_NOT_FOUND")
                    assertEquals(before, sql.queryForObject("SELECT to_jsonb(b)::text FROM app.block b WHERE actor_id=?", String::class.java, actor.second))
                    assertEquals(0, count("app.report", "actor_id", actor.second))
                }
                db.admin().use { c ->
                    c.createStatement().use { q ->
                        q.executeQuery("SELECT last_value FROM app.report_commit_retry_attempt").use { r ->
                            assertTrue(r.next())
                            assertEquals(2, r.getInt(1))
                        }
                    }
                }
            } finally {
                admin("DROP TRIGGER report_commit_retry ON app.report; DROP FUNCTION app.report_commit_retry(); DROP SEQUENCE app.report_commit_retry_attempt")
            }
            assertEquals(failures == 1, body(report(actor.first, input))["replayed"].asBoolean())
            assertEquals(1, count("app.report", "actor_id", actor.second))
            assertEquals(2L, sql.queryForObject("SELECT version FROM app.block WHERE actor_id=?", Long::class.java, actor.second))
            assertTrue(sql.queryForObject("SELECT active FROM app.block WHERE actor_id=?", Boolean::class.java, actor.second)!!)
        }
    }

    /** 네 신고 대상의 실제 외래키와 응답 작성자 차단을 확인한다. */
    @Test
    fun reportTypedTargetsAndServerWriter() {
        val actor = member()
        val owner = member()
        val author = member()
        val storyId = story(owner.second, visibility = "unlisted", memberOnly = true).first
        val list = fixtureList(owner.second)
        val discussion = fixtureDiscussion("story", storyId, "closed")
        val response = fixtureResponse(discussion, author.second)
        val receiptCount = count("app.command_receipt", "actor_id", actor.second)
        val targets = listOf("story" to storyId, "writer" to owner.second, "list" to list, "response" to response)
        val reasons = listOf("spam", "harassment", "rulesViolation", "aiGenerated")
        targets.forEachIndexed { index, (kind, id) ->
            val input = reportInput(kind, id, reason = reasons[index], parent = if (kind == "response") "story" to storyId else null, version = if (kind == "response") 0 else null)
            val result = body(report(actor.first, input))
            assertEquals(setOf("id", "operationId", "state", "blockedWriterId", "createdAt", "replayed"), result.fieldNames().asSequence().toSet())
            assertEquals("accepted", result["state"].asText())
            assertFalse(result["replayed"].asBoolean())
            assertEquals(if (kind == "response") author.second.toString() else null, result["blockedWriterId"].textValue())
            val row = sql.queryForMap("SELECT target_kind,story_id,writer_id,list_id,response_id,discussion_id,reason FROM app.report WHERE id=?", UUID.fromString(result["id"].asText()))
            assertEquals(kind, row["target_kind"])
            assertEquals(id, row["${kind}_id"])
            assertEquals(if (kind == "response") discussion else null, row["discussion_id"])
            assertEquals(reasons[index], row["reason"])
        }
        assertEquals(1, count("app.block", "actor_id", actor.second))
        assertEquals(receiptCount, count("app.command_receipt", "actor_id", actor.second))
        assertEquals("합성 응답", sql.queryForObject("SELECT body FROM app.response WHERE id=?", String::class.java, response))

        val publication = UUID.randomUUID()
        val publishedList = UUID.randomUUID()
        sql.update("INSERT INTO app.publication(id,name,handle) VALUES(?,'출판물',?)", publication, "report-$publication")
        sql.update("INSERT INTO app.story_list(id,owner_publication_id,kind,name,name_key,description,visibility) VALUES(?,?,'custom','공개 목록','공개 목록','','public')", publishedList, publication)
        assertTrue(body(report(actor.first, reportInput("list", publishedList)))["blockedWriterId"].isNull)
        val unavailableBlock = report(actor.first, reportInput("list", publishedList, version = 0))
        error(unavailableBlock, 400, "VALIDATION_FAILED")
        assertEquals("/alsoBlock", mapper.readTree(unavailableBlock.body())["fieldErrors"][0]["path"].asText())
    }

    /** 접근 철회와 표시 제한을 새 신고에 적용하며 이미 접수된 대상은 다시 쓰지 않는다. */
    @Test
    fun reportRejectsInvalidCurrentTargets() {
        val actor = member()
        val owner = member()
        val author = member()
        val storyId = story(owner.second).first
        val list = fixtureList(owner.second)
        val privateList = fixtureList(owner.second, "private")
        val ownList = fixtureList(actor.second)
        val reading = checkNotNull(sql.queryForObject("SELECT id FROM app.story_list WHERE owner_user_id=? AND kind='reading'", UUID::class.java, owner.second))
        val ownReading = checkNotNull(sql.queryForObject("SELECT id FROM app.story_list WHERE owner_user_id=? AND kind='reading'", UUID::class.java, actor.second))
        val discussion = fixtureDiscussion("story", storyId)
        val id = fixtureResponse(discussion, author.second)
        val hidden = fixtureResponse(discussion, author.second, hidden = true)
        val underHidden = fixtureResponse(discussion, author.second, hidden)
        val deleted = fixtureResponse(discussion, author.second, deleted = true)
        fixtureResponse(discussion, author.second, deleted)
        val own = fixtureResponse(discussion, actor.second)
        for ((kind, target) in listOf("writer" to actor.second, "story" to story(actor.second).first, "list" to ownList, "list" to ownReading, "response" to own)) {
            error(report(actor.first, reportInput(kind, target, parent = if (kind == "response") "story" to storyId else null)), 403, "ACTION_NOT_ALLOWED")
        }
        for (target in listOf(privateList, reading)) error(report(actor.first, reportInput("list", target)), 404, "RESOURCE_UNAVAILABLE")
        for (target in listOf(hidden, underHidden, deleted, UUID.randomUUID())) {
            error(report(actor.first, reportInput("response", target, parent = "story" to storyId)), 404, "RESOURCE_UNAVAILABLE")
        }
        error(report(actor.first, reportInput("response", id, parent = "list" to list)), 400, "VALIDATION_FAILED")
        error(report(actor.first, reportInput("response", hidden, parent = "list" to list)), 404, "RESOURCE_UNAVAILABLE")
        body(call(owner.first, "/v1/discussions/story/$storyId/state", stateInput(1, "hidden")))
        error(report(actor.first, reportInput("response", id, parent = "story" to storyId)), 404, "RESOURCE_UNAVAILABLE")
        body(call(owner.first, "/v1/discussions/story/$storyId/state", stateInput(2, "open")))
        body(block(owner.first, author.second, 0, true))
        error(report(owner.first, reportInput("response", id, parent = "story" to storyId)), 404, "RESOURCE_UNAVAILABLE")
        val input = reportInput("list", list)
        val result = body(report(actor.first, input))
        body(deleteList(owner.first, list, 1))
        error(report(actor.first, reportInput("list", list)), 404, "RESOURCE_UNAVAILABLE")
        assertEquals(result["id"], body(report(actor.first, input))["id"])
        assertEquals(result["id"], body(call(actor.first, "/v1/me/report-operations/${result["operationId"].asText()}"))["id"])
        body(block(actor.first, owner.second, 0, true))
        error(report(actor.first, reportInput("story", storyId)), 404, "RESOURCE_UNAVAILABLE")
        error(report(actor.first, reportInput("response", id, parent = "story" to storyId)), 404, "RESOURCE_UNAVAILABLE")
        assertEquals(1, count("app.report", "actor_id", actor.second))
    }

    /** 제출 경계에서 인증 및 조건부 필드를 검사하고 원시 UTF-16 설명을 보존한다. */
    @Test
    fun reportInputAndPrivateDetails() {
        val actor = member()
        val writer = member()
        val operation = UUID.randomUUID()
        val input = reportInput("writer", writer.second, operation = operation)
        error(report(null, input), 401, "AUTH_REQUIRED")
        error(call(actor.first, "/v1/me/reports", input, "POST", signed = "bad"), 401, "AUTH_INVALID")
        error(report(authUser(), input), 409, "ACCOUNT_NOT_INITIALIZED")
        for (kind in listOf("service", "anonymous", "missingSession", "badSession")) {
            assertTrue(call(actor.first, "/v1/me/reports", input, "POST", signed = token(actor.first, kind)).statusCode() in setOf(401, 403))
        }
        error(call(actor.first, "/v1/me/reports?writerId=a&writerId=b", input, "POST"), 400, "VALIDATION_FAILED")
        error(report(actor.first, input + " ".repeat(65536)), 413, "PAYLOAD_TOO_LARGE")
        val plain = HttpRequest.newBuilder(URI("http://127.0.0.1:$port/v1/me/reports")).header("Authorization", "Bearer ${token(actor.first)}").header("Content-Type", "text/plain").POST(HttpRequest.BodyPublishers.ofString(input)).build()
        error(client.send(plain, HttpResponse.BodyHandlers.ofString()), 415, "UNSUPPORTED_MEDIA_TYPE")
        for (patch in listOf(
            "\"alsoBlock\":null", "\"reason\":\"Spam\"", "\"target\":null", "\"writerId\":\"${writer.second}\"",
            "\"details\":null", "\"details\":3",
            "\"parent\":null", "\"expectedBlockVersion\":null", "\"expectedBlockVersion\":-1", "\"expectedBlockVersion\":9007199254740992",
            "\"expectedBlockVersion\":1.0", "\"operationId\":\"invalid\"",
        )) {
            val original = mapper.readTree(input) as com.fasterxml.jackson.databind.node.ObjectNode
            original.setAll<com.fasterxml.jackson.databind.node.ObjectNode>(mapper.readTree("{$patch}") as com.fasterxml.jackson.databind.node.ObjectNode)
            error(report(actor.first, original.toString()), 400, "VALIDATION_FAILED")
        }
        for (invalid in listOf("\\u0000", "\\uD800")) {
            error(report(actor.first, input.dropLast(1) + ",\"details\":\"$invalid\"}"), 400, "VALIDATION_FAILED")
        }
        for (field in listOf("alsoBlock", "operationId", "target", "reason")) {
            val original = mapper.readTree(input) as com.fasterxml.jackson.databind.node.ObjectNode
            original.remove(field)
            error(report(actor.first, original.toString()), 400, "VALIDATION_FAILED")
        }
        error(report(actor.first, input.dropLast(1) + ",\"alsoBlock\":false}"), 400, "VALIDATION_FAILED")
        error(report(actor.first, input.replace("\"alsoBlock\":false", "\"alsoBlock\":true")), 400, "VALIDATION_FAILED")
        error(report(actor.first, input.replace("\"alsoBlock\":false", "\"alsoBlock\":\"false\"")), 400, "VALIDATION_FAILED")
        error(report(actor.first, reportInput("response", UUID.randomUUID())), 400, "VALIDATION_FAILED")
        error(report(actor.first, reportInput("writer", writer.second, parent = "list" to UUID.randomUUID())), 400, "VALIDATION_FAILED")
        error(report(actor.first, reportInput("author", writer.second)), 400, "VALIDATION_FAILED")
        val raw = " \n가" + "😀".repeat(998)
        assertEquals(2000, raw.length)
        error(report(actor.first, reportInput("writer", writer.second, details = raw + " ")), 400, "VALIDATION_FAILED")
        val accepted = report(actor.first, reportInput("writer", writer.second, details = raw))
        assertFalse(accepted.body().contains("😀"))
        val id = UUID.fromString(body(accepted)["id"].asText())
        assertTrue(raw == sql.queryForObject("SELECT details FROM app.report WHERE id=?", String::class.java, id), "신고 설명 원문 보존")
        assertFalse(body(report(actor.first, input))["replayed"].asBoolean())
        assertTrue(body(report(actor.first, reportInput("writer", writer.second, details = "", operation = operation)))["replayed"].asBoolean())
        error(report(actor.first, reportInput("writer", writer.second, details = " ", operation = operation)), 409, "OPERATION_CONFLICT")
        val noBlock = input.replace(operation.toString(), UUID.randomUUID().toString()).dropLast(1) + ",\"expectedBlockVersion\":0}"
        assertTrue(body(report(actor.first, noBlock))["blockedWriterId"].isNull)
        assertEquals(0, count("app.block", "actor_id", actor.second))
    }

    /** 차단의 가상 버전과 같은 상태 승인 및 상한을 기존 차단 명령과 공유한다. */
    @Test
    fun reportBlockVersionAndReplay() {
        val actor = member()
        val writer = member()
        val operation = UUID.randomUUID()
        val input = reportInput("writer", writer.second, version = 0, operation = operation)
        val first = body(report(actor.first, input))
        val at = sql.queryForObject("SELECT updated_at::text FROM app.block WHERE actor_id=?", String::class.java, actor.second)
        val second = body(report(actor.first, reportInput("writer", writer.second, version = 1)))
        assertNotEquals(first["id"], second["id"])
        assertEquals(at, sql.queryForObject("SELECT updated_at::text FROM app.block WHERE actor_id=?", String::class.java, actor.second))
        error(report(actor.first, reportInput("writer", writer.second, version = 1)), 409, "VERSION_CONFLICT")
        body(block(actor.first, writer.second, 2, false))
        val replay = body(report(actor.first, input))
        assertTrue(replay["replayed"].asBoolean())
        for (field in listOf("id", "operationId", "blockedWriterId", "createdAt")) assertEquals(first[field], replay[field])
        assertFalse(sql.queryForObject("SELECT active FROM app.block WHERE actor_id=?", Boolean::class.java, actor.second)!!)
        assertEquals(3L, sql.queryForObject("SELECT version FROM app.block WHERE actor_id=?", Long::class.java, actor.second))
        sql.update("UPDATE app.block SET version=9007199254740990 WHERE actor_id=?", actor.second)
        val last = reportInput("writer", writer.second, version = 9007199254740990)
        body(report(actor.first, last))
        error(report(actor.first, reportInput("writer", writer.second, version = 9007199254740991)), 409, "VERSION_EXHAUSTED")
        assertTrue(body(report(actor.first, last))["replayed"].asBoolean())
        assertEquals(3, count("app.report", "actor_id", actor.second))
    }

    /** 원본 쓰기와 결과 구성 및 지연 커밋 실패 뒤 차단도 함께 되돌린다. */
    @Test
    fun reportFailuresRollBackBlockAndReport() {
        for (phase in listOf("write", "result", "commit")) {
            val actor = member()
            val writer = member()
            val input = reportInput("writer", writer.second, version = 0)
            val action = if (phase == "result") "RETURN NULL;" else "RAISE EXCEPTION USING ERRCODE=''23514'', MESSAGE=''synthetic report failure'';"
            val timing = if (phase == "commit") "CREATE CONSTRAINT TRIGGER report_failure AFTER INSERT ON app.report DEFERRABLE INITIALLY DEFERRED" else "CREATE TRIGGER report_failure BEFORE INSERT ON app.report"
            admin("CREATE FUNCTION app.report_failure() RETURNS trigger LANGUAGE plpgsql AS 'BEGIN $action END'; $timing FOR EACH ROW EXECUTE FUNCTION app.report_failure()")
            try {
                val failed = report(actor.first, input)
                error(failed, 500, "INTERNAL_ERROR")
                assertEquals("checkOperation", mapper.readTree(failed.body())["retry"].asText())
            } finally {
                admin("DROP TRIGGER report_failure ON app.report; DROP FUNCTION app.report_failure()")
            }
            assertEquals(0, count("app.report", "actor_id", actor.second))
            assertEquals(0, count("app.block", "actor_id", actor.second))
            assertFalse(body(report(actor.first, input))["replayed"].asBoolean())
        }
    }

    /** 확정 결과 조회는 타인과 미접수를 구분해 노출하지 않고 조회 장애는 실패로 돌려준다. */
    @Test
    fun reportResultIsPrivateAndReadOnly() {
        val actor = member()
        val other = member()
        val writer = member()
        val operation = UUID.randomUUID()
        val path = "/v1/me/report-operations/$operation"
        val input = reportInput("writer", writer.second, details = "합성 비공개 설명", version = 0, operation = operation)
        val missing = call(actor.first, path)
        error(missing, 404, "OPERATION_NOT_FOUND")
        assertEquals("checkOperation", mapper.readTree(missing.body())["retry"].asText())
        assertEquals(0, count("app.report", "actor_id", actor.second))
        error(call(null, path), 401, "AUTH_REQUIRED")
        error(call(actor.first, path, signed = "bad"), 401, "AUTH_INVALID")
        error(call(authUser(), path), 409, "ACCOUNT_NOT_INITIALIZED")
        error(call(actor.first, "/v1/me/report-operations/invalid"), 400, "VALIDATION_FAILED")
        error(call(actor.first, "$path?actor=a&actor=b"), 400, "VALIDATION_FAILED")
        error(call(actor.first, path, "{}", "GET"), 400, "VALIDATION_FAILED")
        val receiptCount = count("app.command_receipt", "actor_id", actor.second)
        val request = HttpRequest.newBuilder(URI("http://127.0.0.1:$port/v1/me/reports")).timeout(java.time.Duration.ofSeconds(20))
            .header("Authorization", "Bearer ${token(actor.first)}").header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(input)).build()
        assertEquals(200, client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode())
        val received = body(call(actor.first, path))
        assertEquals(setOf("id", "operationId", "state", "blockedWriterId", "createdAt"), received.fieldNames().asSequence().toSet())
        assertEquals(writer.second.toString(), received["blockedWriterId"].asText())
        error(call(other.first, path), 404, "OPERATION_NOT_FOUND")
        val otherReceipt = body(report(other.first, reportInput("writer", writer.second, operation = operation)))
        assertNotEquals(received["id"], otherReceipt["id"])
        assertEquals(otherReceipt["id"], body(call(other.first, path))["id"])
        assertTrue(body(call(other.first, path))["blockedWriterId"].isNull)
        body(block(actor.first, writer.second, 1, false))
        assertEquals(received, body(call(actor.first, path)))
        assertTrue(body(report(actor.first, input))["replayed"].asBoolean())
        admin("REVOKE SELECT ON app.report FROM foundation_runtime")
        try {
            val failure = call(actor.first, path)
            error(failure, 503, "WRITE_RETRY_REQUIRED")
            assertEquals("later", mapper.readTree(failure.body())["retry"].asText())
            assertFalse(failure.body().contains("합성 비공개 설명"))
        } finally {
            admin("GRANT SELECT ON app.report TO foundation_runtime")
        }
        assertEquals(received, body(call(actor.first, path)))
        assertEquals(receiptCount + 1, count("app.command_receipt", "actor_id", actor.second))
        assertEquals(1, count("app.report", "actor_id", actor.second))
        assertFalse(sql.queryForObject("SELECT active FROM app.block WHERE actor_id=?", Boolean::class.java, actor.second)!!)
        assertEquals(2L, sql.queryForObject("SELECT version FROM app.block WHERE actor_id=?", Long::class.java, actor.second))
    }

    /** 보고서가 쓰였어도 커밋 전 조회는 미확인이고 최초 접수 후 다시 확인할 수 있다. */
    @Test
    fun reportResultBeforeAndAfterCommit() {
        val actor = member()
        val writer = member()
        val operation = UUID.randomUUID()
        val input = reportInput("writer", writer.second, version = 0, operation = operation)
        val path = "/v1/me/report-operations/$operation"
        admin("CREATE FUNCTION app.report_commit_pause() RETURNS trigger LANGUAGE plpgsql AS 'BEGIN PERFORM pg_advisory_xact_lock(71239); RETURN NEW; END'; CREATE CONSTRAINT TRIGGER report_commit_pause AFTER INSERT ON app.report DEFERRABLE INITIALLY DEFERRED FOR EACH ROW EXECUTE FUNCTION app.report_commit_pause()")
        val pool = Executors.newSingleThreadExecutor()
        try {
            db.admin().use { guard ->
                guard.autoCommit = false
                guard.createStatement().use { it.execute("SELECT pg_advisory_xact_lock(71239)") }
                try {
                    val pending = pool.submit<HttpResponse<String>> { report(actor.first, input) }
                    awaitLocks(guard, 1)
                    assertFalse(pending.isDone)
                    error(call(actor.first, path), 404, "OPERATION_NOT_FOUND")
                    assertEquals(0, count("app.report", "actor_id", actor.second))
                    assertEquals(0, count("app.block", "actor_id", actor.second))
                    guard.commit()
                    val accepted = body(pending.get(15, TimeUnit.SECONDS))
                    assertEquals(accepted["id"], body(call(actor.first, path))["id"])
                    assertTrue(body(report(actor.first, input))["replayed"].asBoolean())
                } finally {
                    guard.rollback()
                }
            }
        } finally {
            pool.shutdownNow()
            try {
                assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS))
            } finally {
                admin("DROP TRIGGER report_commit_pause ON app.report; DROP FUNCTION app.report_commit_pause()")
            }
        }
        assertEquals(1, count("app.report", "actor_id", actor.second))
        assertEquals(1, count("app.block", "actor_id", actor.second))
    }

    /** 동시에 도착한 최초 신고는 같은 내용과 다른 내용을 구분하고 차단 버전은 한 번만 승인한다. */
    @Test
    fun reportConcurrentOperationsShareActorLock() {
        for (mode in listOf("duplicate", "conflict", "version")) {
            val actor = member()
            val writer = member()
            val operation = UUID.randomUUID()
            val first = reportInput("writer", writer.second, version = 0, operation = operation)
            val second = when (mode) {
                "duplicate" -> first
                "conflict" -> reportInput("writer", writer.second, reason = "harassment", version = 0, operation = operation)
                else -> reportInput("writer", writer.second, version = 0)
            }
            val results = concurrent(actor.second, listOf({ report(actor.first, first) }, { report(actor.first, second) }))
            if (mode == "duplicate") {
                val accepted = results.map(::body)
                assertEquals(listOf(false, true), accepted.map { it["replayed"].asBoolean() }.sorted())
                assertEquals(accepted[0]["id"], accepted[1]["id"])
            } else {
                assertEquals(listOf(200, 409), results.map { it.statusCode() }.sorted())
                error(results.single { it.statusCode() == 409 }, 409, if (mode == "conflict") "OPERATION_CONFLICT" else "VERSION_CONFLICT")
            }
            assertEquals(1, count("app.report", "actor_id", actor.second))
            assertEquals(1L, sql.queryForObject("SELECT version FROM app.block WHERE actor_id=?", Long::class.java, actor.second))
            assertEquals(0, count("app.command_receipt", "actor_id", actor.second))
        }
    }

    /** 차단 또는 해제가 먼저 확정되면 같은 버전의 늦은 신고 전체가 실패한다. */
    @Test
    fun reportAndIndependentBlockOrderedBothWays() {
        for (reportFirst in listOf(false, true)) {
            val actor = member()
            val writer = member()
            body(block(actor.first, writer.second, 0, true))
            val input = reportInput("writer", writer.second, version = 1)

            /** 기존 개인 설정 경로로 같은 버전의 차단 해제를 시도한다. */
            val unblock = { block(actor.first, writer.second, 1, false) }

            /** 현재 버전의 선택 차단을 신고 승인에 포함한다. */
            val submit = { report(actor.first, input) }

            val (first, second) = if (reportFirst) {
                ordered("report", "INSERT", "", submit, unblock)
            } else {
                ordered("block", "UPDATE", "", unblock, submit)
            }
            body(first)
            error(second, 409, "VERSION_CONFLICT")
            assertEquals(2L, sql.queryForObject("SELECT version FROM app.block WHERE actor_id=?", Long::class.java, actor.second))
            assertEquals(reportFirst, sql.queryForObject("SELECT active FROM app.block WHERE actor_id=?", Boolean::class.java, actor.second))
            assertEquals(if (reportFirst) 1 else 0, count("app.report", "actor_id", actor.second))
        }
    }

    /** 해제 커밋을 기다리는 동안 옛 신고와 결과 조회는 최초 결과만 확인한다. */
    @Test
    fun reportReplayOverlapsUnblock() {
        val actor = member()
        val writer = member()
        val operation = UUID.randomUUID()
        val input = reportInput("writer", writer.second, version = 0, operation = operation)
        val accepted = body(report(actor.first, input))
        admin("CREATE FUNCTION app.report_unblock_pause() RETURNS trigger LANGUAGE plpgsql AS 'BEGIN PERFORM pg_advisory_xact_lock(71239); RETURN NEW; END'; CREATE TRIGGER report_unblock_pause AFTER UPDATE ON app.block FOR EACH ROW EXECUTE FUNCTION app.report_unblock_pause()")
        val pool = Executors.newSingleThreadExecutor()
        try {
            db.admin().use { guard ->
                guard.autoCommit = false
                guard.createStatement().use { it.execute("SELECT pg_advisory_xact_lock(71239)") }
                try {
                    val pending = pool.submit<HttpResponse<String>> { block(actor.first, writer.second, 1, false) }
                    awaitLocks(guard, 1)
                    assertFalse(pending.isDone)
                    val replay = body(report(actor.first, input))
                    assertTrue(replay["replayed"].asBoolean())
                    assertEquals(accepted["id"], replay["id"])
                    assertEquals(accepted["blockedWriterId"], body(call(actor.first, "/v1/me/report-operations/$operation"))["blockedWriterId"])
                    assertTrue(sql.queryForObject("SELECT active FROM app.block WHERE actor_id=?", Boolean::class.java, actor.second)!!)
                    guard.commit()
                    body(pending.get(15, TimeUnit.SECONDS))
                } finally {
                    guard.rollback()
                }
            }
        } finally {
            pool.shutdownNow()
            try {
                assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS))
            } finally {
                admin("DROP TRIGGER report_unblock_pause ON app.block; DROP FUNCTION app.report_unblock_pause()")
            }
        }
        assertFalse(sql.queryForObject("SELECT active FROM app.block WHERE actor_id=?", Boolean::class.java, actor.second)!!)
        assertEquals(2L, sql.queryForObject("SELECT version FROM app.block WHERE actor_id=?", Long::class.java, actor.second))
        assertEquals(1, count("app.report", "actor_id", actor.second))
    }

    /** 목록 철회·삭제와 응답 숨김·삭제·토론 숨김이 대상 승인 순서에 반영된다. */
    @Test
    fun reportOrdersTargetRevocationBeforeNewSubmission() {
        for (change in listOf("private", "deleteList", "hideResponse", "deleteResponse", "hideDiscussion")) {
            val actor = member()
            val owner = member()
            val list = fixtureList(owner.second)
            val id = fixtureResponse(fixtureDiscussion("list", list), owner.second)
            val isList = change in setOf("private", "deleteList")
            val input = if (isList) reportInput("list", list, version = 0) else reportInput("response", id, parent = "list" to list, version = 0)
            val table = when (change) {
                "private", "deleteList" -> "story_list"
                "hideDiscussion" -> "discussion"
                else -> "response"
            }

            /** 실제 제품 명령으로 현재 대상의 일반 접근을 먼저 철회한다. */
            val revoke = {
                when (change) {
                    "private" -> visibility(owner.first, list, 1, "private")
                    "deleteList" -> deleteList(owner.first, list, 1)
                    "hideResponse" -> call(owner.first, "/v1/responses/$id/visibility", visibilityInput(1, true))
                    "deleteResponse" -> deleteResponse(owner.first, id, 1)
                    else -> call(owner.first, "/v1/discussions/list/$list/state", stateInput(1, "hidden"))
                }
            }
            val (first, second) = ordered(table, "UPDATE", "", revoke) { report(actor.first, input) }
            body(first)
            error(second, 404, "RESOURCE_UNAVAILABLE")
            assertEquals(0, count("app.report", "actor_id", actor.second))
            assertEquals(0, count("app.block", "actor_id", actor.second))
        }
    }

    /** Story 작성자 교체 뒤 이전 작성자에게 선택 차단이 적용되지 않는다. */
    @Test
    fun reportResolvesWriterAfterStoryLock() {
        val actor = member()
        val original = member()
        val replacement = member()
        val id = story(original.second).first
        val input = reportInput("story", id, version = 0)
        val pool = Executors.newSingleThreadExecutor()
        try {
            db.admin().use { guard ->
                guard.autoCommit = false
                try {
                    guard.prepareStatement("UPDATE app.story SET author_id=? WHERE id=?").use {
                        it.setObject(1, replacement.second)
                        it.setObject(2, id)
                        assertEquals(1, it.executeUpdate())
                    }
                    val pending = pool.submit<HttpResponse<String>> { report(actor.first, input) }
                    awaitLocks(guard, 1)
                    assertFalse(pending.isDone)
                    guard.commit()
                    assertEquals(replacement.second.toString(), body(pending.get(15, TimeUnit.SECONDS))["blockedWriterId"].asText())
                } finally {
                    guard.rollback()
                }
            }
        } finally {
            pool.shutdownNow()
            assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS))
        }
        assertEquals(replacement.second, sql.queryForObject("SELECT writer_id FROM app.block WHERE actor_id=?", UUID::class.java, actor.second))
    }

    /** 같은 UUID의 글과 목록은 지문과 신고 외래키에서 서로 다른 대상이다. */
    @Test
    fun reportSeparatesTargetKindsForSameId() {
        val actor = member()
        val owner = member()
        val storyId = story(owner.second).first
        val operation = UUID.randomUUID()
        sql.update("INSERT INTO app.story_list(id,owner_user_id,kind,name,name_key,description,visibility) VALUES(?,?,'custom','같은 식별자','같은 식별자','','public')", storyId, owner.second)
        val storyReceipt = body(report(actor.first, reportInput("story", storyId, operation = operation)))
        error(report(actor.first, reportInput("list", storyId, operation = operation)), 409, "OPERATION_CONFLICT")
        val listReceipt = body(report(actor.first, reportInput("list", storyId)))
        assertNotEquals(storyReceipt["id"], listReceipt["id"])
        val blockInput = """{"operationId":"$operation","expectedVersion":0,"blocked":true}"""
        body(call(actor.first, "/v1/me/blocks/${owner.second}", blockInput))
        assertEquals(storyReceipt["id"], body(call(actor.first, "/v1/me/report-operations/$operation"))["id"])
        assertEquals(2, count("app.report", "actor_id", actor.second))
    }

    /** 접수에서 바뀐 개인 차단은 설정과 추천 및 접근에 반영되고 다른 원본은 보존된다. */
    @Test
    fun reportBlockUpdatesExistingReadersWithoutChangingOtherRecords() {
        val actor = member()
        val writer = member()
        val other = member()
        val article = story(writer.second).first
        val list = fixtureList(writer.second)
        val id = fixtureResponse(fixtureDiscussion("story", article), writer.second)
        val placement = UUID.randomUUID()
        sql.update("INSERT INTO app.discovery_placement(id,context_kind,slot,target_kind,writer_id,position) VALUES(?,'global','explore_suggestions','writer',?,2147483647)", placement, writer.second)
        sql.update("INSERT INTO app.follow(id,actor_id,target_kind,writer_id,active,writer_email_enabled,followed_at) VALUES(?,?,'writer',?,true,true,clock_timestamp())", UUID.randomUUID(), actor.second, writer.second)
        val readPaths = listOf("/v1/stories/$article", "/v1/lists/$list", "/v1/responses/$id")
        val recommendations = "/v1/recommendations?context=explore&kind=writers"
        val protected = listOf("follow", "mute", "hidden_story", "story_list", "response", "response_quote", "response_reaction", "discussion", "clap_contribution", "highlight", "reading_history", "display_preference", "command_receipt")

        /** 다른 업무 원본의 전체 값은 외부로 출력하지 않고 커밋 전후 데이터베이스 지문으로 비교한다. */
        fun original() = protected.map { table -> sql.queryForObject("SELECT md5(coalesce(jsonb_agg(to_jsonb(x) ORDER BY to_jsonb(x)::text),'[]')::text) FROM app.$table x", String::class.java) }

        try {
            val before = original()
            for (path in readPaths) body(call(actor.first, path))
            val initialTotal = body(call(actor.first, recommendations))["total"].asLong()
            val input = reportInput("story", article, version = 0)
            val result = body(report(actor.first, input))
            assertEquals(writer.second.toString(), result["blockedWriterId"].asText())
            val blocks = body(call(actor.first, "/v1/me/moderation-preferences?kind=blocks&targetKind=writer&targetIds=${writer.second}"))
            assertEquals(1L, blocks["items"].single()["version"].asLong())
            assertEquals(initialTotal - 1, body(call(actor.first, recommendations))["total"].asLong())
            for (path in readPaths) {
                if (path.startsWith("/v1/stories/")) {
                    error(call(actor.first, path), 403, "STORY_ACCESS_DENIED")
                } else {
                    error(call(actor.first, path), 404, "RESOURCE_UNAVAILABLE")
                }
                body(call(other.first, path))
            }
            assertTrue(body(report(actor.first, input))["replayed"].asBoolean())
            assertEquals(before, original())
        } finally {
            sql.update("DELETE FROM app.discovery_placement WHERE id=?", placement)
        }
    }

    /** 선택 필드는 실제 요청에서 생략할 수 있도록 구성한다. */
    private fun reportInput(kind: String, id: UUID, reason: String = "spam", details: String? = null, parent: Pair<String, UUID>? = null, version: Long? = null, operation: UUID = UUID.randomUUID()): String {
        val input = mutableMapOf<String, Any>("operationId" to operation, "target" to mapOf("kind" to kind, "id" to id), "reason" to reason, "alsoBlock" to (version != null))
        if (details != null) input["details"] = details
        if (parent != null) input["parent"] = mapOf("kind" to parent.first, "id" to parent.second)
        if (version != null) input["expectedBlockVersion"] = version
        return mapper.writeValueAsString(input)
    }

    /** 현재 회원의 신고 명령을 실제 HTTP 접수 경계에 보낸다. */
    private fun report(subject: UUID?, input: String): HttpResponse<String> = call(subject, "/v1/me/reports", input, "POST")

    /** 본인 응답 삭제 후 과거 숨김은 최소 삭제 표식만 확인하고 현재 관리권 철회도 다시 판정한다. */
    @Test
    fun moderationOwnDeletedResultAndRevokedManagement() {
        val owner = member()
        val successor = member()
        val article = story(owner.second).first
        val discussion = fixtureDiscussion("story", article)
        val id = fixtureResponse(discussion, owner.second)
        val input = visibilityInput(1, true)
        body(call(owner.first, "/v1/responses/$id/visibility", input))
        body(call(owner.first, "/v1/responses/$id/visibility", visibilityInput(2, false)))
        body(call(owner.first, "/v1/discussions/story/$article/state", stateInput(1, "hidden")))
        body(deleteResponse(owner.first, id, 3))
        val before = discussionRows()
        val replay = body(call(owner.first, "/v1/responses/$id/visibility", input))
        assertTrue(replay["replayed"].asBoolean())
        assertEquals(2, replay["appliedVersion"].asInt())
        assertEquals("deleted", replay["current"]["status"].asText())
        assertEquals(id.toString(), replay["current"]["id"].asText())
        assertEquals(2, replay["current"].size())
        assertEquals(0, body(call(owner.first, "/v1/discussions/story/$article/hidden-responses"))["items"].size())
        error(call(owner.first, "/v1/responses/$id/visibility", visibilityInput(4, false)), 409, "RESPONSE_REMOVED")
        error(call(owner.first, "/v1/responses/$id"), 404, "RESOURCE_UNAVAILABLE")
        assertEquals(before, discussionRows())
        sql.update("UPDATE app.story SET author_id=? WHERE id=?", successor.second, article)
        val restricted = body(call(owner.first, "/v1/responses/$id/visibility", input))
        assertTrue(restricted["replayed"].asBoolean())
        assertEquals("unavailable", restricted["current"]["status"].asText())
        assertEquals(2, restricted["current"].size())
        assertEquals(before, discussionRows())
    }

    /** 무행의 최초 상태 생성도 지연 commit 실패에서 사라지고 같은 명령으로 안전하게 재확인한다. */
    @Test
    fun moderationInitialStateDeferredCommitRecovery() {
        for (state in listOf("open", "hidden")) {
            val owner = member()
            val article = story(owner.second).first
            val input = stateInput(0, state)
            val path = "/v1/discussions/story/$article"
            val before = discussionRows()
            admin("CREATE FUNCTION app.initial_state_reject() RETURNS trigger LANGUAGE plpgsql AS 'BEGIN RAISE EXCEPTION USING ERRCODE=''23514'', MESSAGE=''synthetic initial state failure''; END'; CREATE CONSTRAINT TRIGGER initial_state_reject AFTER INSERT ON app.command_receipt DEFERRABLE INITIALLY DEFERRED FOR EACH ROW WHEN (NEW.command_kind='community.discussion.state') EXECUTE FUNCTION app.initial_state_reject()")
            try {
                val failure = call(owner.first, "$path/state", input)
                error(failure, 500, "INTERNAL_ERROR")
                assertEquals("checkOperation", mapper.readTree(failure.body())["retry"].asText())
            } finally {
                admin("DROP TRIGGER initial_state_reject ON app.command_receipt; DROP FUNCTION app.initial_state_reject()")
            }
            assertEquals(before, discussionRows())
            val virtual = body(call(owner.first, path))
            assertTrue(virtual["id"].isNull)
            assertEquals(0, virtual["version"].asInt())
            assertEquals(0, virtual["responsesVersion"].asInt())
            val created = body(call(owner.first, "$path/state", input))
            assertFalse(created["replayed"].asBoolean())
            assertEquals(1, created["appliedVersion"].asInt())
            assertEquals(state, created["current"]["value"]["state"].asText())
            body(call(owner.first, "$path/state", stateInput(1, "closed")))
            val confirmed = body(call(owner.first, "$path/state", input))
            assertTrue(confirmed["replayed"].asBoolean())
            assertEquals(created["current"]["value"]["id"], confirmed["current"]["value"]["id"])
            assertEquals("closed", confirmed["current"]["value"]["state"].asText())
            assertEquals(2, confirmed["current"]["value"]["version"].asInt())
            assertEquals(0, confirmed["current"]["value"]["responsesVersion"].asInt())
        }
    }

    /** 숨김 관리 조회와 차단 및 프로필 변경이 겹쳐도 원문 집합과 표시 snapshot이 섞이지 않는다. */
    @Test
    fun moderationHiddenSnapshotAcrossBlockAndProfileCommit() {
        val owner = member()
        val writer = member()
        val article = story(owner.second).first
        val discussion = fixtureDiscussion("story", article)
        repeat(2) { fixtureResponse(discussion, writer.second, hidden = true) }
        val path = "/v1/discussions/story/$article/hidden-responses?limit=1"
        val before = body(call(owner.first, path))
        val ready = java.util.concurrent.CountDownLatch(1)
        val release = java.util.concurrent.CountDownLatch(1)
        val pool = Executors.newSingleThreadExecutor()
        try {
            com.kostolany.reading.ReadingJdbcObservation.beforeNextQuery.set(
                "SELECT id FROM app.response WHERE discussion_id" to {
                    ready.countDown()
                    check(release.await(15, TimeUnit.SECONDS))
                },
            )
            val pending = pool.submit<HttpResponse<String>> { call(owner.first, path) }
            assertTrue(ready.await(5, TimeUnit.SECONDS))
            assertFalse(pending.isDone)
            body(block(owner.first, writer.second, 0, true))
            sql.update("UPDATE app.profile SET name='변경된 공개 이름',version=version+1 WHERE user_id=?", writer.second)
            release.countDown()
            assertEquals(before, body(pending.get(15, TimeUnit.SECONDS)))
        } finally {
            release.countDown()
            com.kostolany.reading.ReadingJdbcObservation.beforeNextQuery.set(null)
            pool.shutdownNow()
            assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS))
        }
        error(call(owner.first, "$path&cursor=${before["nextCursor"].asText()}"), 409, "COLLECTION_CHANGED")
        val current = body(call(owner.first, path))
        assertEquals(2, current["total"].asInt())
        assertEquals("변경된 공개 이름", current["items"][0]["author"]["name"].asText())
        assertEquals(before["items"][0]["id"], current["items"][0]["id"])
        assertNotEquals(before["snapshot"], current["snapshot"])
        assertEquals(2, sql.queryForObject("SELECT count(*) FROM app.response WHERE discussion_id=? AND hidden AND version=1", Int::class.java, discussion))
    }

    /** 세 관리 명령은 receipt와 응답 구성 및 지연 commit 실패에서 원본 전체를 복구한다. */
    @Test
    fun moderationAtomicFailurePoints() {
        for (action in listOf("react", "state", "visibility")) {
            for (phase in listOf("receipt", "projection", "commit")) {
                val owner = member()
                val article = story(owner.second).first
                val discussion = fixtureDiscussion("story", article)
                val id = fixtureResponse(discussion, member().second)
                val path = moderationPath(action, article, id)
                val input = moderationInput(action, if (action == "react") 0 else 1, true)
                val kind = if (action == "state") "community.discussion.state" else "community.response.$action"
                val before = discussionRows()
                val table = if (action == "react") "response_reaction" else "profile"
                val effect = if (phase == "projection") "REVOKE SELECT ON app.$table FROM foundation_runtime; RETURN NEW;" else "RAISE EXCEPTION USING ERRCODE=''23514'', MESSAGE=''synthetic management failure'';"
                admin("CREATE FUNCTION app.management_reject() RETURNS trigger LANGUAGE plpgsql SECURITY DEFINER SET search_path=pg_catalog AS 'BEGIN $effect END'")
                val trigger = if (phase == "commit") "CREATE CONSTRAINT TRIGGER management_reject AFTER INSERT ON app.command_receipt DEFERRABLE INITIALLY DEFERRED" else "CREATE TRIGGER management_reject ${if (phase == "projection") "AFTER" else "BEFORE"} INSERT ON app.command_receipt"
                admin("$trigger FOR EACH ROW WHEN (NEW.command_kind='$kind') EXECUTE FUNCTION app.management_reject()")
                try {
                    error(
                        call(owner.first, path, input),
                        if (phase == "projection") 503 else 500,
                        if (phase == "projection") {
                            if (action == "react") "COUNT_UNAVAILABLE" else "WRITE_RETRY_REQUIRED"
                        } else {
                            "INTERNAL_ERROR"
                        },
                    )
                    assertTrue(sql.queryForObject("SELECT has_table_privilege('foundation_runtime','app.$table','SELECT')", Boolean::class.java)!!)
                } finally {
                    admin("DROP TRIGGER management_reject ON app.command_receipt; DROP FUNCTION app.management_reject(); GRANT SELECT ON app.$table TO foundation_runtime")
                }
                assertEquals(before, discussionRows())
                assertFalse(body(call(owner.first, path, input))["replayed"].asBoolean())
                assertTrue(body(call(owner.first, path, input))["replayed"].asBoolean())
            }
        }
    }

    /** 관리 네 경로는 공통 인증과 엄격한 전송 정책을 실제 HTTP에서 적용한다. */
    @Test
    fun moderationAuthenticationAndTransport() {
        val owner = member()
        val article = story(owner.second).first
        val id = fixtureResponse(fixtureDiscussion("story", article), member().second)
        for (action in listOf("react", "state", "visibility", "hidden")) {
            val path = moderationPath(action, article, id)
            val input = if (action == "hidden") null else moderationInput(action, if (action == "react") 0 else 1, true)
            error(call(authUser(), path, input), 409, "ACCOUNT_NOT_INITIALIZED")
            for (kind in listOf("service", "anonymous", "missingSession", "badSession")) assertTrue(call(owner.first, path, input, signed = token(owner.first, kind)).statusCode() in setOf(401, 403))
            error(call(owner.first, path, input, signed = "bad"), 401, "AUTH_INVALID")
            error(call(null, path, input), 401, "AUTH_REQUIRED")
            error(call(owner.first, "$path?role=owner&role=owner", input), 400, "VALIDATION_FAILED")
            error(call(owner.first, path.replace(if (action in setOf("state", "hidden")) article.toString() else id.toString(), "bad"), input), 400, "VALIDATION_FAILED")
            if (input != null) {
                error(call(owner.first, path, input + " ".repeat(65536)), 413, "PAYLOAD_TOO_LARGE")
                val request = HttpRequest.newBuilder(URI("http://127.0.0.1:$port$path")).header("Authorization", "Bearer ${token(owner.first)}").header("Content-Type", "text/plain").PUT(HttpRequest.BodyPublishers.ofString(input)).build()
                error(client.send(request, HttpResponse.BodyHandlers.ofString()), 415, "UNSUPPORTED_MEDIA_TYPE")
            }
        }
    }

    /** 같은 operation의 다른 의도는 실제 경쟁에서도 하나만 확정되고 명령 종류별 키는 독립된다. */
    @Test
    fun moderationOperationConflictsAndKinds() {
        for (action in listOf("react", "state", "visibility")) {
            val owner = member()
            val article = story(owner.second).first
            val id = fixtureResponse(fixtureDiscussion("story", article), member().second)
            val path = moderationPath(action, article, id)
            val operation = UUID.randomUUID()
            val expected = if (action == "react") 0L else 1L
            val responses = concurrent(owner.second, listOf({ call(owner.first, path, moderationInput(action, expected, true, operation)) }, { call(owner.first, path, moderationInput(action, expected, false, operation)) }))
            assertEquals(listOf(200, 409), responses.map { it.statusCode() }.sorted())
            error(responses.single { it.statusCode() == 409 }, 409, "OPERATION_CONFLICT")
            assertEquals(1, sql.queryForObject("SELECT count(*) FROM app.command_receipt WHERE actor_id=? AND operation_id=?", Int::class.java, owner.second, operation))
        }
        val owner = member()
        val article = story(owner.second).first
        val id = fixtureResponse(fixtureDiscussion("story", article), member().second)
        val operation = UUID.randomUUID()
        for (action in listOf("react", "state", "visibility")) body(call(owner.first, moderationPath(action, article, id), moderationInput(action, if (action == "react") 0 else 1, true, operation)))
        assertEquals(3, sql.queryForObject("SELECT count(*) FROM app.command_receipt WHERE actor_id=? AND operation_id=?", Int::class.java, owner.second, operation))
        val another = fixtureResponse(checkNotNull(sql.queryForObject("SELECT id FROM app.discussion WHERE story_id=?", UUID::class.java, article)), member().second)
        error(call(owner.first, "/v1/responses/$another/my-reaction", reactionInput(0, true, operation)), 409, "OPERATION_CONFLICT")
    }

    /** 서로 다른 회원의 동시 반응은 타인 actor 잠금 없이 정확한 합계와 독립 버전을 만든다. */
    @Test
    fun moderationMultipleReactors() {
        val owner = member()
        val article = story(owner.second).first
        val discussion = fixtureDiscussion("story", article)
        val id = fixtureResponse(discussion, owner.second)
        val actors = List(4) { member() }
        val pool = Executors.newFixedThreadPool(actors.size)
        try {
            db.admin().use { guard ->
                guard.autoCommit = false
                try {
                    guard.createStatement().use { it.execute("SELECT id FROM app.story WHERE id='$article' FOR NO KEY UPDATE") }
                    val futures = actors.map { actor -> pool.submit<HttpResponse<String>> { call(actor.first, "/v1/responses/$id/my-reaction", reactionInput(0, true)) } }
                    awaitLocks(guard, actors.size)
                    assertTrue(futures.none { it.isDone })
                    guard.commit()
                    futures.forEach { assertEquals(1, body(it.get(15, TimeUnit.SECONDS))["appliedVersion"].asInt()) }
                } finally {
                    guard.rollback()
                }
            }
        } finally {
            pool.shutdownNow()
            assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS))
        }
        assertEquals(4, sql.queryForObject("SELECT count(*) FROM app.response_reaction WHERE response_id=? AND active AND version=1", Int::class.java, id))
        assertEquals(4, body(call(null, "/v1/responses/$id"))["response"]["reaction"]["total"].asInt())
        assertEquals(4, sql.queryForObject("SELECT responses_version FROM app.discussion WHERE id=?", Int::class.java, discussion))
    }

    /** 닫힘과 새 작성 및 편집은 실제 원본 잠금 순서에 따라 승인 여부를 결정한다. */
    @Test
    fun moderationStateOrderedWithWrites() {
        for (action in listOf("create", "edit")) {
            for (stateFirst in listOf(false, true)) {
                val owner = member()
                val writer = member()
                val article = story(owner.second).first
                val id = fixtureResponse(fixtureDiscussion("story", article), writer.second)

                /** 상태 명령은 응답 집합 버전으로 CAS하지 않는다. */
                val state = { call(owner.first, "/v1/discussions/story/$article/state", stateInput(1, "closed")) }

                /** 직접 작성자 명령은 현재 토론 상태를 잠금 뒤 확인한다. */
                val write = { if (action == "create") call(writer.first, "/v1/discussions/story/$article/responses", responseCreateInput(), "POST") else call(writer.first, "/v1/responses/$id", responseEditInput(1), "PATCH") }
                val pair = if (stateFirst) ordered("discussion", "UPDATE", "WHEN (NEW.state='closed')", state, write) else ordered("response", if (action == "create") "INSERT" else "UPDATE", "", write, state)
                body(pair.first)
                if (stateFirst) error(pair.second, 409, "RESPONSE_NOT_WRITABLE") else body(pair.second)
                assertEquals("closed", sql.queryForObject("SELECT state FROM app.discussion WHERE story_id=?", String::class.java, article))
                assertEquals(if (!stateFirst && action == "edit") 2 else 1, sql.queryForObject("SELECT version FROM app.response WHERE id=?", Int::class.java, id))
            }
        }
    }

    /** 부모와 자식의 독립 숨김 명령은 각 항목 버전을 보존하며 해제도 서로를 덮지 않는다. */
    @Test
    fun moderationIndependentParentChildRace() {
        val owner = member()
        val writer = member()
        val article = story(owner.second).first
        val discussion = fixtureDiscussion("story", article)
        val parent = fixtureResponse(discussion, writer.second)
        val child = fixtureResponse(discussion, writer.second, parent)
        for ((expected, hidden) in listOf(1L to true, 2L to false)) {
            val results = concurrent(owner.second, listOf({ call(owner.first, "/v1/responses/$parent/visibility", visibilityInput(expected, hidden)) }, { call(owner.first, "/v1/responses/$child/visibility", visibilityInput(expected, hidden)) }))
            results.forEach { assertEquals(expected + 1, body(it)["appliedVersion"].asLong()) }
            assertEquals(2, sql.queryForObject("SELECT count(*) FROM app.response WHERE discussion_id=? AND hidden=? AND version=?", Int::class.java, discussion, hidden, expected + 1))
        }
        assertEquals(4, sql.queryForObject("SELECT responses_version FROM app.discussion WHERE id=?", Int::class.java, discussion))
        assertEquals(1, body(call(null, "/v1/responses/$parent/replies"))["items"].size())
    }

    /** 반응과 차단 및 목록 공개 철회는 실제 선행 잠금에 따라 승인되고 replay는 다시 쓰지 않는다. */
    @Test
    fun moderationReactionOrderedAccessRevocation() {
        for (change in listOf("block", "private", "delete")) {
            for (changeFirst in listOf(false, true)) {
                val owner = member()
                val actor = member()
                val list = fixtureList(owner.second)
                val id = fixtureResponse(fixtureDiscussion("list", list), owner.second)
                val input = reactionInput(0, true)

                /** 개인 반응은 목록과 현재 차단을 잠금 뒤 재확인한다. */
                val react = { call(actor.first, "/v1/responses/$id/my-reaction", input) }

                /** 접근 철회는 기존 제품 명령으로 실행한다. */
                val revoke = {
                    when (change) {
                        "block" -> block(actor.first, owner.second, 0, true)
                        "private" -> visibility(owner.first, list, 1, "private")
                        else -> deleteList(owner.first, list, 1)
                    }
                }
                val result = if (changeFirst) ordered(if (change == "block") "block" else "story_list", if (change == "block") "INSERT" else "UPDATE", "", revoke, react) else ordered("response_reaction", "INSERT", "", react, revoke)
                body(result.first)
                if (changeFirst) error(result.second, 404, "RESOURCE_UNAVAILABLE") else body(result.second)
                assertEquals(if (changeFirst) 0 else 1, sql.queryForObject("SELECT count(*) FROM app.response_reaction WHERE actor_id=? AND response_id=? AND active", Int::class.java, actor.second, id))
                if (!changeFirst) {
                    val replay = body(react())
                    assertTrue(replay["replayed"].asBoolean())
                    assertEquals("unavailable", replay["current"]["status"].asText())
                }
            }
        }
    }

    /** 목록 삭제와 관리 명령은 같은 대상 잠금 아래 확정되고 삭제 후 원문을 반환하지 않는다. */
    @Test
    fun moderationManagementOrderedDeletion() {
        for (action in listOf("state", "visibility")) {
            for (deleteFirst in listOf(false, true)) {
                val owner = member()
                val list = fixtureList(owner.second)
                val id = fixtureResponse(fixtureDiscussion("list", list), member().second)
                val path = if (action == "state") "/v1/discussions/list/$list/state" else "/v1/responses/$id/visibility"
                val input = moderationInput(action, 1, true)

                /** 관리 명령은 목록을 변경하지 않고 토론 소유권만 소비한다. */
                val manage = { call(owner.first, path, input) }

                /** 목록 삭제는 관리 결과 공개도 철회한다. */
                val remove = { deleteList(owner.first, list, 1) }
                val result = if (deleteFirst) ordered("story_list", "UPDATE", "", remove, manage) else ordered(if (action == "state") "discussion" else "response", "UPDATE", "", manage, remove)
                body(result.first)
                if (deleteFirst) error(result.second, 404, "RESOURCE_UNAVAILABLE") else body(result.second)
                if (!deleteFirst) assertEquals("unavailable", body(manage())["current"]["status"].asText())
                assertTrue(sql.queryForObject("SELECT deleted_at IS NOT NULL FROM app.story_list WHERE id=?", Boolean::class.java, list)!!)
            }
        }
    }

    /** 일반과 관리 페이지는 실제 명령이 겹쳐도 한 snapshot을 유지하고 후속 cursor는 변경을 거절한다. */
    @Test
    fun moderationReadSnapshotsOverlapCommands() {
        for (hidden in listOf(false, true)) {
            for (action in listOf("react", "state", "visibility")) {
                val owner = member()
                val writer = member()
                val article = story(owner.second).first
                val discussion = fixtureDiscussion("story", article)
                val id = fixtureResponse(discussion, writer.second)
                fixtureResponse(discussion, writer.second)
                fixtureResponse(discussion, writer.second, hidden = true)
                fixtureResponse(discussion, writer.second, hidden = true)
                val path = "/v1/discussions/story/$article/" + (if (hidden) "hidden-responses?limit=1" else "responses?sort=recent&limit=1")
                val before = body(call(owner.first, path))
                val ready = java.util.concurrent.CountDownLatch(1)
                val release = java.util.concurrent.CountDownLatch(1)
                val pool = Executors.newSingleThreadExecutor()
                try {
                    com.kostolany.reading.ReadingJdbcObservation.beforeNextQuery.set(
                        "WITH RECURSIVE excluded" to {
                            ready.countDown()
                            check(release.await(15, TimeUnit.SECONDS))
                        },
                    )
                    val pending = pool.submit<HttpResponse<String>> { call(owner.first, path) }
                    assertTrue(ready.await(5, TimeUnit.SECONDS))
                    assertFalse(pending.isDone)
                    body(call(owner.first, moderationPath(action, article, id), moderationInput(action, if (action == "react") 0 else 1, true)))
                    release.countDown()
                    assertEquals(before, body(pending.get(15, TimeUnit.SECONDS)))
                    error(call(owner.first, "$path&cursor=${before["nextCursor"].asText()}"), 409, "COLLECTION_CHANGED")
                    assertNotEquals(before["snapshot"], body(call(owner.first, path))["snapshot"])
                } finally {
                    release.countDown()
                    com.kostolany.reading.ReadingJdbcObservation.beforeNextQuery.set(null)
                    pool.shutdownNow()
                    assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS))
                }
            }
        }
    }

    /** 실제 관리 명령은 카드의 루트 수를 바꾸며 보관 숫자와 개인 차단은 독립적으로 유지한다. */
    @Test
    fun moderationConnectsCardsAndOwnerBlock() {
        val owner = member()
        val writer = member()
        val base = story(owner.second).first
        val article = story(owner.second, presentation = """{"bodyCoverage":"captured","interactionLabels":{"claps":12,"roots":90,"evidenceRef":"synthetic"}}""").first
        val list = fixtureList(owner.second)
        body(add(owner.first, list, article, 1))
        sql.update("INSERT INTO app.discovery_placement(id,context_kind,context_story_id,slot,target_kind,story_id,position) VALUES(?,'story',?,'related','story',?,0)", UUID.randomUUID(), base, article)
        val discussion = fixtureDiscussion("story", article)
        val id = fixtureResponse(discussion, writer.second)
        fixtureResponse(discussion, writer.second, id)
        /** 실제 루트와 보관 표시를 두 카드 경로에서 함께 확인한다. */
        fun counts(expected: Int) {
            val related = body(call(null, "/v1/stories/$base/related-stories?section=related"))["items"][0]
            val stored = body(call(null, "/v1/lists/$list/items"))["items"][0]["story"]
            for (card in listOf(related, stored)) {
                assertEquals(expected, card["rootResponses"].asInt())
                assertEquals(90, card["referenceDisplay"]["roots"].asInt())
            }
        }
        counts(1)
        body(call(owner.first, "/v1/responses/$id/visibility", visibilityInput(1, true)))
        counts(0)
        body(call(owner.first, "/v1/responses/$id/visibility", visibilityInput(2, false)))
        counts(1)
        body(call(owner.first, "/v1/discussions/story/$article/state", stateInput(1, "hidden")))
        counts(0)
        body(call(owner.first, "/v1/discussions/story/$article/state", stateInput(2, "open")))
        body(block(owner.first, writer.second, 0, true))
        counts(1)
        assertEquals(0, body(call(owner.first, "/v1/discussions/story/$article"))["rootCount"].asInt())
        assertEquals(1, body(call(null, "/v1/discussions/story/$article"))["rootCount"].asInt())
    }

    /** 반응 상한은 응답과 상태 버전 상한과 독립되며 다른 actor의 같은 operation도 격리한다. */
    @Test
    fun moderationIndependentVersionsAndActorKeys() {
        val owner = member()
        val writer = member()
        val other = member()
        val article = story(owner.second).first
        val discussion = fixtureDiscussion("story", article)
        val id = fixtureResponse(discussion, writer.second)
        sql.update("UPDATE app.discussion SET version=9007199254740991 WHERE id=?", discussion)
        sql.update("UPDATE app.response SET version=9007199254740991 WHERE id=?", id)
        val operation = UUID.randomUUID()
        for (actor in listOf(owner, other)) assertEquals(1, body(call(actor.first, "/v1/responses/$id/my-reaction", reactionInput(0, true, operation)))["appliedVersion"].asInt())
        assertEquals(2, sql.queryForObject("SELECT responses_version FROM app.discussion WHERE id=?", Int::class.java, discussion))
        assertEquals(2, sql.queryForObject("SELECT count(*) FROM app.command_receipt WHERE command_kind='community.response.react' AND operation_id=?", Int::class.java, operation))
        assertEquals(9007199254740991L, sql.queryForObject("SELECT version FROM app.response WHERE id=?", Long::class.java, id))
    }

    /** 관리 명령은 기존 개인 저장과 측정 및 알림 원본을 변경하지 않는다. */
    @Test
    fun moderationPreservesOtherBusinessData() {
        val owner = member()
        val writer = member()
        val article = story(owner.second)
        val reading = UUID.fromString(body(call(owner.first, "/v1/me/lists"))["items"][0]["id"].asText())
        val item = body(add(owner.first, reading, article.first, 1))["current"]["value"]["item"]
        body(note(owner.first, reading, article.first, UUID.fromString(item["incarnation"].asText()), 1, "보존 메모"))
        body(highlight(owner.first, highlightInput(article, 0)))
        body(visit(owner.first, historyContext(owner.first, article.first)))
        val lifetime = scope(owner.first)
        body(call(owner.first, "/v1/me/hidden-stories/${article.first}", """{"operationId":"${UUID.randomUUID()}","expectedVersion":0,"hidden":true,"scopeId":"$lifetime"}"""))
        body(call(owner.first, "/v1/me/mutes/writer/${writer.second}", """{"operationId":"${UUID.randomUUID()}","expectedVersion":0,"muted":true}"""))
        val id = fixtureResponse(fixtureDiscussion("story", article.first), writer.second)
        val tables = listOf("app_user", "profile", "reading_preference", "display_preference", "onboarding_progress", "story", "published_revision", "story_list", "list_item", "list_item_removal", "saved_list", "library_undo_scope", "follow", "mute", "block", "hidden_story", "highlight", "reading_history", "history_story_boundary", "library_user_state", "measurement_receipt", "recognized_measurement", "clap_contribution", "notification_preference", "notification", "delivery_attempt", "notification_account_state")
        val before = tables.associateWith { table -> sql.queryForObject("SELECT coalesce(jsonb_agg(to_jsonb(t) ORDER BY to_jsonb(t)::text),'[]'::jsonb)::text FROM app.$table t", String::class.java) }
        for (action in listOf("react", "state", "visibility")) body(call(owner.first, moderationPath(action, article.first, id), moderationInput(action, if (action == "react") 0 else 1, true)))
        body(call(owner.first, moderationPath("hidden", article.first, id)))
        assertEquals(before, tables.associateWith { table -> sql.queryForObject("SELECT coalesce(jsonb_agg(to_jsonb(t) ORDER BY to_jsonb(t)::text),'[]'::jsonb)::text FROM app.$table t", String::class.java) })
    }

    /** 관리 경로도 제한된 재시도와 잠금 timeout을 적용하고 부분 변경이나 실패 receipt를 남기지 않는다. */
    @Test
    fun moderationRetryBudgetAndTimeout() {
        for (action in listOf("react", "state", "visibility")) {
            for (state in listOf("40P01", "40001")) {
                for (always in listOf(false, true)) {
                    val owner = member()
                    val article = story(owner.second).first
                    val id = fixtureResponse(fixtureDiscussion("story", article), member().second)
                    val path = moderationPath(action, article, id)
                    val input = moderationInput(action, if (action == "react") 0 else 1, true)
                    val before = discussionRows()
                    admin("CREATE SEQUENCE app.management_retry_attempt; CREATE FUNCTION app.management_retry() RETURNS trigger LANGUAGE plpgsql SECURITY DEFINER AS 'BEGIN IF nextval(''app.management_retry_attempt'') <= ${if (always) 2 else 1} THEN RAISE EXCEPTION USING ERRCODE=''$state'', MESSAGE=''synthetic retry''; END IF; RETURN NEW; END'; CREATE TRIGGER management_retry BEFORE INSERT ON app.command_receipt FOR EACH ROW EXECUTE FUNCTION app.management_retry()")
                    try {
                        val result = call(owner.first, path, input)
                        if (always) {
                            error(result, 503, "WRITE_RETRY_REQUIRED")
                            assertEquals(before, discussionRows())
                        } else {
                            body(result)
                        }
                        db.admin().use { c ->
                            c.createStatement().use { q ->
                                q.executeQuery("SELECT last_value FROM app.management_retry_attempt").use { r ->
                                    assertTrue(r.next())
                                    assertEquals(2, r.getInt(1))
                                }
                            }
                        }
                    } finally {
                        admin("DROP TRIGGER management_retry ON app.command_receipt; DROP FUNCTION app.management_retry(); DROP SEQUENCE app.management_retry_attempt")
                    }
                    assertEquals(!always, body(call(owner.first, path, input))["replayed"].asBoolean())
                }
            }
        }
        val owner = member()
        val article = story(owner.second).first
        val id = fixtureResponse(fixtureDiscussion("story", article), member().second)
        val before = discussionRows()
        db.admin().use { guard ->
            guard.autoCommit = false
            try {
                guard.createStatement().use { it.execute("SELECT id FROM app.story WHERE id='$article' FOR NO KEY UPDATE") }
                for (action in listOf("react", "state", "visibility")) error(call(owner.first, moderationPath(action, article, id), moderationInput(action, if (action == "react") 0 else 1, true)), 503, "WRITE_RETRY_REQUIRED")
            } finally {
                guard.rollback()
            }
        }
        assertEquals(before, discussionRows())
    }

    /** 성공 응답 미소비 후 같은 operation은 최신 결과를 확인하며 후속 의도를 되돌리지 않는다. */
    @Test
    fun moderationDiscardedResponseRecovery() {
        for (action in listOf("react", "state", "visibility")) {
            val owner = member()
            val article = story(owner.second).first
            val id = fixtureResponse(fixtureDiscussion("story", article), member().second)
            val path = moderationPath(action, article, id)
            val expected = if (action == "react") 0L else 1L
            val input = moderationInput(action, expected, true)
            val request = HttpRequest.newBuilder(URI("http://127.0.0.1:$port$path")).header("Authorization", "Bearer ${token(owner.first)}").header("Content-Type", "application/json").PUT(HttpRequest.BodyPublishers.ofString(input)).build()
            assertEquals(200, client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode())
            assertTrue(body(call(owner.first, path, input))["replayed"].asBoolean())
            body(call(owner.first, path, moderationInput(action, expected + 1, false)))
            val current = body(call(owner.first, path, input))
            assertEquals(expected + 1, current["appliedVersion"].asLong())
            assertEquals(expected + 2, current["current"]["value"]["version"].asLong())
            val field = when (action) {
                "react" -> "active"
                "state" -> "state"
                else -> "hidden"
            }
            assertEquals(if (action == "state") "open" else "false", current["current"]["value"][field].asText())
        }
    }

    /** 현재 관리권 철회는 이전 cursor와 성공 current를 제한하며 Publication 권한을 새로 만들지 않는다. */
    @Test
    fun moderationCurrentOwnershipAndPublication() {
        val owner = member()
        val next = member()
        val writer = member()
        val list = fixtureList(owner.second)
        val discussion = fixtureDiscussion("list", list)
        val id = fixtureResponse(discussion, writer.second)
        val input = visibilityInput(1, true)
        val state = stateInput(1, "hidden")
        body(call(owner.first, "/v1/responses/$id/visibility", input))
        fixtureResponse(discussion, writer.second, hidden = true)
        body(call(owner.first, "/v1/discussions/list/$list/state", state))
        val page = body(call(owner.first, "/v1/discussions/list/$list/hidden-responses?limit=1"))
        sql.update("UPDATE app.story_list SET owner_user_id=? WHERE id=?", next.second, list)
        error(call(owner.first, "/v1/discussions/list/$list/hidden-responses?limit=1&cursor=${page["nextCursor"].asText()}"), 403, "ACTION_NOT_ALLOWED")
        assertEquals("unavailable", body(call(owner.first, "/v1/responses/$id/visibility", input))["current"]["status"].asText())
        assertEquals("unavailable", body(call(owner.first, "/v1/discussions/list/$list/state", state))["current"]["status"].asText())
        assertEquals(2, body(call(next.first, "/v1/discussions/list/$list/hidden-responses"))["items"].size())
        val publication = UUID.randomUUID()
        val published = UUID.randomUUID()
        sql.update("INSERT INTO app.publication(id,name,handle) VALUES(?,'합성 출판',?)", publication, "management-$publication")
        sql.update("INSERT INTO app.story_list(id,owner_publication_id,kind,name,name_key,description,visibility) VALUES(?,?,'custom','출판 목록','출판 목록','','public')", published, publication)
        val response = fixtureResponse(fixtureDiscussion("list", published), writer.second)
        body(call(owner.first, "/v1/responses/$response/my-reaction", reactionInput(0, true)))
        error(call(owner.first, "/v1/responses/$response/visibility", visibilityInput(1, true)), 403, "ACTION_NOT_ALLOWED")
        error(call(owner.first, "/v1/discussions/list/$published/state", stateInput(1, "closed")), 403, "ACTION_NOT_ALLOWED")
        error(call(owner.first, "/v1/discussions/list/$published/hidden-responses"), 403, "ACTION_NOT_ALLOWED")
    }

    /** Story 소유 원본이 잠금 대기 중 바뀌면 현재 접근을 다시 판정하고 과거 성공은 원문 없이 확인한다. */
    @Test
    fun moderationStoryAccessChangesWhileWaiting() {
        for (action in listOf("react", "state", "visibility")) {
            for (replay in listOf(false, true)) {
                val owner = member()
                val replacement = member()
                val article = story(owner.second).first
                val id = fixtureResponse(fixtureDiscussion("story", article), member().second)
                val path = moderationPath(action, article, id)
                val input = moderationInput(action, if (action == "react") 0 else 1, true)
                if (replay) body(call(owner.first, path, input))
                body(block(owner.first, replacement.second, 0, true))
                val before = discussionRows()
                val pool = Executors.newSingleThreadExecutor()
                try {
                    db.admin().use { guard ->
                        guard.autoCommit = false
                        try {
                            guard.prepareStatement("UPDATE app.story SET author_id=? WHERE id=?").use { q ->
                                q.setObject(1, replacement.second)
                                q.setObject(2, article)
                                q.executeUpdate()
                            }
                            val pending = pool.submit<HttpResponse<String>> { call(owner.first, path, input) }
                            awaitLocks(guard, 1)
                            assertFalse(pending.isDone)
                            guard.commit()
                            val result = pending.get(15, TimeUnit.SECONDS)
                            if (replay) {
                                val value = body(result)
                                assertTrue(value["replayed"].asBoolean())
                                assertEquals("unavailable", value["current"]["status"].asText())
                                assertFalse(value["current"].has("value"))
                            } else {
                                error(result, 404, "RESOURCE_UNAVAILABLE")
                            }
                        } finally {
                            guard.rollback()
                        }
                    }
                } finally {
                    pool.shutdownNow()
                    assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS))
                }
                assertEquals(before, discussionRows())
                assertEquals(replacement.second, sql.queryForObject("SELECT author_id FROM app.story WHERE id=?", UUID::class.java, article))
            }
        }
    }

    /** 관리 cursor를 일반 루트나 답글에 재사용해 숨김 원문을 노출할 수 없다. */
    @Test
    fun moderationCursorCannotCrossReadModes() {
        val owner = member()
        val article = story(owner.second).first
        val discussion = fixtureDiscussion("story", article)
        val parent = fixtureResponse(discussion, owner.second)
        fixtureResponse(discussion, owner.second, parent)
        repeat(2) { fixtureResponse(discussion, owner.second, hidden = true) }
        val hiddenPath = "/v1/discussions/story/$article/hidden-responses?limit=1"
        val before = discussionRows()
        val cursor = body(call(owner.first, hiddenPath))["nextCursor"].asText()
        error(call(owner.first, "/v1/discussions/story/$article/responses?limit=1&cursor=$cursor"), 400, "INVALID_CURSOR")
        error(call(owner.first, "/v1/responses/$parent/replies?limit=1&cursor=$cursor"), 400, "INVALID_CURSOR")
        assertEquals(before, discussionRows())
    }

    /** 시험의 네 제품 경로를 같은 실제 대상 식별자로 구성한다. */
    private fun moderationPath(action: String, story: UUID, response: UUID): String = when (action) {
        "react" -> "/v1/responses/$response/my-reaction"
        "visibility" -> "/v1/responses/$response/visibility"
        "state" -> "/v1/discussions/story/$story/state"
        "hidden" -> "/v1/discussions/story/$story/hidden-responses"
        else -> error("unknown synthetic action")
    }

    /** 시험 명령은 API별 기대 버전과 원하는 상태를 구분한다. */
    private fun moderationInput(action: String, version: Long, enabled: Boolean, operation: UUID = UUID.randomUUID()): String = when (action) {
        "react" -> reactionInput(version, enabled, operation)
        "state" -> stateInput(version, if (enabled) "closed" else "open", operation)
        "visibility" -> visibilityInput(version, enabled, operation)
        else -> error("unknown synthetic action")
    }

    /** 관리 조회는 명시 숨김만 반환하며 전체 숨김과 차단 및 자식 파생 표시를 구분한다. */
    @Test
    fun moderationHiddenExactSetAndPayload() {
        val owner = member()
        val writer = member()
        val reader = member()
        val article = story(owner.second)
        val path = "/v1/discussions/story/${article.first}/hidden-responses"
        val emptyBefore = discussionRows()
        assertTrue(body(call(owner.first, path))["items"].isEmpty)
        assertEquals(emptyBefore, discussionRows())
        val d = fixtureDiscussion("story", article.first, "hidden")
        val parent = fixtureResponse(d, writer.second, hidden = true)
        fixtureResponse(d, reader.second, parent)
        val child = fixtureResponse(d, reader.second, parent, hidden = true)
        fixtureResponse(d, writer.second)
        fixtureResponse(d, writer.second, deleted = true)
        sql.update("INSERT INTO app.response_quote(response_id,story_id,revision_id,representation,start_utf16,end_utf16,text) VALUES(?,?,?,'body',0,2,'본문')", child, article.first, article.second)
        sql.update("INSERT INTO app.response_reaction(actor_id,response_id,active,version) VALUES(?,?,true,4)", owner.second, child)
        sql.update("UPDATE app.response SET reference_display='{\"baselineClaps\":12,\"evidenceRef\":\"synthetic\"}' WHERE id=?", child)
        body(block(owner.first, writer.second, 0, true))
        val before = discussionRows()
        val page = body(call(owner.first, path))
        assertEquals(setOf(parent.toString(), child.toString()), page["items"].map { it["id"].asText() }.toSet())
        val row = page["items"].first { it["id"].asText() == child.toString() }
        assertEquals(parent.toString(), row["parentId"].asText())
        assertEquals("본문", row["quote"]["text"].asText())
        assertEquals(12, row["referenceClaps"].asInt())
        assertEquals(1, row["reaction"]["total"].asInt())
        assertEquals(4, row["reaction"]["version"].asInt())
        assertTrue(row["reaction"]["active"].asBoolean())
        assertEquals(0, row["childCount"].asInt())
        for (field in listOf("canReply", "canEdit", "canDelete")) assertFalse(row[field].asBoolean())
        assertEquals(before, discussionRows())
        error(call(writer.first, path), 403, "ACTION_NOT_ALLOWED")
        assertTrue(body(call(reader.first, "/v1/discussions/story/${article.first}/responses"))["items"].isEmpty)
    }

    /** 관리 페이지는 생성 시각 역순과 식별자 동률 순서 및 서명 문맥을 고정한다. */
    @Test
    fun moderationHiddenPagesAndInvalidation() {
        val owner = member()
        val writer = member()
        val article = story(owner.second).first
        val d = fixtureDiscussion("story", article)
        val ids = (1..3).map { fixtureResponse(d, writer.second, hidden = true) }.sortedBy { it.toString() }
        sql.update("UPDATE app.response SET created_at='2026-12-01T00:00:00Z' WHERE discussion_id=?", d)
        val path = "/v1/discussions/story/$article/hidden-responses?limit=1"
        var next = path
        val found = mutableListOf<String>()
        repeat(3) {
            val page = body(call(owner.first, next))
            assertEquals(3, page["total"].asInt())
            found.add(page["items"][0]["id"].asText())
            if (it == 2) assertTrue(page["nextCursor"].isNull) else next = "$path&cursor=${page["nextCursor"].asText()}"
        }
        assertEquals(ids.map { it.toString() }, found)
        val cursor = body(call(owner.first, path))["nextCursor"].asText()
        error(call(owner.first, "$path&cursor=${cursor}x"), 400, "INVALID_CURSOR")
        error(call(owner.first, path.replace("limit=1", "limit=2") + "&cursor=$cursor"), 400, "INVALID_CURSOR")
        val another = story(owner.second).first
        error(call(owner.first, "/v1/discussions/story/$another/hidden-responses?limit=1&cursor=$cursor"), 400, "INVALID_CURSOR")
        error(call(writer.first, "$path&cursor=$cursor"), 403, "ACTION_NOT_ALLOWED")
        for (change in listOf("profile", "reaction", "block", "state", "unhide")) {
            val old = body(call(owner.first, path))
            when (change) {
                "profile" -> sql.update("UPDATE app.profile SET name='현재 관리 이름',version=version+1 WHERE user_id=?", writer.second)
                "reaction" -> sql.update("INSERT INTO app.response_reaction(actor_id,response_id,active,version) VALUES(?,?,true,1)", owner.second, ids[2])
                "block" -> body(block(owner.first, writer.second, 0, true))
                "state" -> body(call(owner.first, "/v1/discussions/story/$article/state", stateInput(1, "hidden")))
                else -> body(call(owner.first, "/v1/responses/${ids[0]}/visibility", visibilityInput(1, false)))
            }
            error(call(owner.first, "$path&cursor=${old["nextCursor"].asText()}"), 409, "COLLECTION_CHANGED")
        }
        val current = body(call(owner.first, path))["items"][0]
        assertEquals("현재 관리 이름", current["author"]["name"].asText())
    }

    /** 관리 조회의 인증과 입력 및 목록 소유권은 과거 cursor와 무관하게 현재 판정한다. */
    @Test
    fun moderationHiddenAuthenticationAndQuery() {
        val owner = member()
        val id = fixtureList(owner.second)
        val path = "/v1/discussions/list/$id/hidden-responses"
        error(call(null, path), 401, "AUTH_REQUIRED")
        error(call(owner.first, path, signed = "broken"), 401, "AUTH_INVALID")
        error(call(authUser(), path), 409, "ACCOUNT_NOT_INITIALIZED")
        for (query in listOf("limit=0", "limit=101", "limit=1.5", "limit=", "limit=2&limit=2", "cursor=", "cursor=null", "sort=recent", "owner=${owner.second}")) error(call(owner.first, "$path?$query"), 400, "VALIDATION_FAILED")
        error(call(owner.first, path, "{}", "GET"), 400, "VALIDATION_FAILED")
        val d = fixtureDiscussion("list", id)
        fixtureResponse(d, member().second, hidden = true)
        assertEquals(1, body(call(owner.first, path))["items"].size())
        body(call(owner.first, "/v1/lists/$id", method = "DELETE", headers = mapOf("Idempotency-Key" to UUID.randomUUID().toString(), "X-Expected-Version" to "1")))
        error(call(owner.first, path), 404, "RESOURCE_UNAVAILABLE")
    }

    /** 현재 프로필과 필터 및 반응 조회 장애는 빈 관리 목록으로 숨기지 않는다. */
    @Test
    fun moderationHiddenFailuresDoNotWrite() {
        val owner = member()
        val id = story(owner.second).first
        fixtureResponse(fixtureDiscussion("story", id), member().second, hidden = true)
        val path = "/v1/discussions/story/$id/hidden-responses"
        val before = discussionRows()
        for (table in listOf("response", "response_reaction", "profile", "block")) {
            admin("REVOKE SELECT ON app.$table FROM foundation_runtime")
            try {
                assertEquals(503, call(owner.first, path).statusCode())
            } finally {
                admin("GRANT SELECT ON app.$table TO foundation_runtime")
            }
            assertEquals(before, discussionRows())
        }
        assertEquals(1, body(call(owner.first, path))["items"].size())
    }

    /** 숨김 후보는 본문 전체를 운반하지 않고 선택 페이지를 일괄 투영하며 응답 한도를 지킨다. */
    @Test
    fun moderationHiddenBatchPlanAndBound() {
        val owner = member()
        val writer = member()
        val id = story(owner.second).first
        val d = fixtureDiscussion("story", id)
        fixtureResponse(d, writer.second, hidden = true)
        val path = "/v1/discussions/story/$id/hidden-responses?limit=100"
        com.kostolany.reading.ReadingJdbcObservation.queries.set(0)
        body(call(owner.first, path))
        val small = com.kostolany.reading.ReadingJdbcObservation.queries.get()
        sql.update("INSERT INTO app.response(id,discussion_id,author_id,body,hidden) SELECT gen_random_uuid(),?,?,'관리 원문',true FROM generate_series(1,99)", d, writer.second)
        com.kostolany.reading.ReadingJdbcObservation.queries.set(0)
        assertEquals(100, body(call(owner.first, path))["items"].size())
        val large = com.kostolany.reading.ReadingJdbcObservation.queries.get()
        assertEquals(small, large)
        assertTrue(large in 1..20)
        val plan = sql.queryForObject("EXPLAIN (ANALYZE,BUFFERS,FORMAT JSON) SELECT id FROM app.response WHERE discussion_id=? AND hidden AND NOT deleted ORDER BY id", String::class.java, d)
        java.nio.file.Files.writeString(java.nio.file.Path.of("build/reports/discussion-management-query-plan.json"), mapper.writeValueAsString(mapOf("oneResponseQueries" to small, "hundredResponseQueries" to large, "candidateCount" to 100, "plan" to mapper.readTree(plan))))
        sql.update("UPDATE app.response SET body=repeat('가',5000) WHERE discussion_id=?", d)
        try {
            error(call(owner.first, path), 413, "PAYLOAD_TOO_LARGE")
        } finally {
            sql.update("UPDATE app.response SET body='관리 원문' WHERE discussion_id=?", d)
        }
    }

    /** 숨김 관리 조회는 actor 배타 잠금 없이 미확정 원문과 겹친 이전 snapshot을 읽는다. */
    @Test
    fun moderationHiddenReadOverlapsUncommittedRows() {
        val owner = member()
        val article = story(owner.second).first
        val id = fixtureResponse(fixtureDiscussion("story", article), owner.second, hidden = true)
        val path = "/v1/discussions/story/$article/hidden-responses"
        val pool = Executors.newSingleThreadExecutor()
        try {
            db.admin().use { writer ->
                writer.autoCommit = false
                try {
                    writer.prepareStatement("UPDATE app.response SET hidden=false,version=version+1 WHERE id=?").use { q ->
                        q.setObject(1, id)
                        q.executeUpdate()
                    }
                    writer.prepareStatement("SELECT id FROM app.app_user WHERE id=? FOR UPDATE").use { q ->
                        q.setObject(1, owner.second)
                        q.executeQuery().close()
                    }
                    val pending = pool.submit<HttpResponse<String>> { call(owner.first, path) }
                    assertEquals(1, body(pending.get(5, TimeUnit.SECONDS))["items"].size())
                    assertTrue(sql.queryForObject("SELECT hidden FROM app.response WHERE id=?", Boolean::class.java, id)!!)
                    writer.commit()
                } finally {
                    writer.rollback()
                }
            }
        } finally {
            pool.shutdownNow()
            assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS))
        }
        assertTrue(body(call(owner.first, path))["items"].isEmpty)
    }

    /** 숨김은 원문과 인용 및 반응을 보존하고 해제 뒤 과거 요청이 다시 숨기지 않는다. */
    @Test
    fun moderationVisibilityPreservesPayloadAndReplay() {
        val owner = member()
        val writer = member()
        val article = story(owner.second)
        val d = fixtureDiscussion("story", article.first)
        val id = fixtureResponse(d, writer.second)
        sql.update("INSERT INTO app.response_quote(response_id,story_id,revision_id,representation,start_utf16,end_utf16,text) VALUES(?,?,?,'body',0,2,'본문')", id, article.first, article.second)
        sql.update("UPDATE app.response SET reference_display='{\"baselineClaps\":77,\"evidenceRef\":\"synthetic\"}' WHERE id=?", id)
        body(call(owner.first, "/v1/responses/$id/my-reaction", reactionInput(0, true)))
        val before = body(call(owner.first, "/v1/responses/$id"))["response"]
        val path = "/v1/responses/$id/visibility"
        val hide = visibilityInput(1, true)
        val hidden = body(call(owner.first, path, hide))["current"]["value"]
        for (field in listOf("body", "quote", "author", "parentId", "createdAt", "editedAt", "reaction", "referenceClaps", "relevance")) assertEquals(before[field], hidden[field])
        assertTrue(hidden["hidden"].asBoolean())
        assertFalse(hidden["canReply"].asBoolean())
        error(call(writer.first, "/v1/responses/$id"), 404, "RESOURCE_UNAVAILABLE")
        body(call(owner.first, path, visibilityInput(2, true)))
        body(call(owner.first, path, visibilityInput(3, false)))
        val replay = body(call(owner.first, path, hide))
        assertEquals(2, replay["appliedVersion"].asInt())
        assertEquals(4, replay["current"]["value"]["version"].asInt())
        assertFalse(replay["current"]["value"]["hidden"].asBoolean())
        assertEquals(4, sql.queryForObject("SELECT responses_version FROM app.discussion WHERE id=?", Int::class.java, d))
        error(call(owner.first, path, hide.replace("true", "false")), 409, "OPERATION_CONFLICT")
        body(deleteResponse(writer.first, id, 4))
        assertEquals("unavailable", body(call(owner.first, path, hide))["current"]["status"].asText())
        error(call(owner.first, path, visibilityInput(5, false)), 409, "RESPONSE_REMOVED")
    }

    /** 차단과 전체 숨김 및 부모 자식의 개별 숨김을 서로 독립적으로 유지한다. */
    @Test
    fun moderationVisibilityParentChildAndBlock() {
        val owner = member()
        val writer = member()
        val reader = member()
        val article = story(owner.second).first
        val d = fixtureDiscussion("story", article)
        val parent = fixtureResponse(d, writer.second)
        val child = fixtureResponse(d, reader.second, parent)
        body(block(owner.first, writer.second, 0, true))
        body(call(owner.first, "/v1/responses/$parent/visibility", visibilityInput(1, true)))
        assertFalse(sql.queryForObject("SELECT hidden FROM app.response WHERE id=?", Boolean::class.java, child)!!)
        body(call(owner.first, "/v1/responses/$child/visibility", visibilityInput(1, true)))
        body(call(owner.first, "/v1/discussions/story/$article/state", stateInput(1, "hidden")))
        val shown = body(call(owner.first, "/v1/responses/$parent/visibility", visibilityInput(2, false)))["current"]["value"]
        assertEquals("합성 응답", shown["body"].asText())
        assertFalse(shown["canReply"].asBoolean())
        body(call(owner.first, "/v1/discussions/story/$article/state", stateInput(2, "open")))
        error(call(owner.first, "/v1/responses/$parent"), 404, "RESOURCE_UNAVAILABLE")
        body(call(reader.first, "/v1/responses/$parent"))
        error(call(reader.first, "/v1/responses/$child"), 404, "RESOURCE_UNAVAILABLE")
        assertTrue(sql.queryForObject("SELECT hidden FROM app.response WHERE id=?", Boolean::class.java, child)!!)
        body(call(owner.first, "/v1/responses/$child/visibility", visibilityInput(2, false)))
        body(call(reader.first, "/v1/responses/$child"))
        error(call(owner.first, "/v1/responses/$child"), 404, "RESOURCE_UNAVAILABLE")
    }

    /** 작성자와 관리자를 구분하고 필수 입력과 비삭제 조건을 실제 경계에서 검사한다. */
    @Test
    fun moderationVisibilityInputAndOwners() {
        val owner = member()
        val writer = member()
        for (kind in listOf("story", "list")) {
            val target = if (kind == "story") story(owner.second).first else fixtureList(owner.second, "public")
            val d = fixtureDiscussion(kind, target)
            val id = fixtureResponse(d, writer.second)
            val path = "/v1/responses/$id/visibility"
            val input = visibilityInput(1, true)
            error(call(null, path, input), 401, "AUTH_REQUIRED")
            error(call(writer.first, path, input), 403, "ACTION_NOT_ALLOWED")
            error(call(owner.first, path, input, signed = "broken"), 401, "AUTH_INVALID")
            for (field in listOf("operationId", "expectedVersion", "hidden")) {
                val node = mapper.readTree(input).deepCopy<com.fasterxml.jackson.databind.node.ObjectNode>()
                node.remove(field)
                error(call(owner.first, path, node.toString()), 400, "VALIDATION_FAILED")
                node.putNull(field)
                error(call(owner.first, path, node.toString()), 400, "VALIDATION_FAILED")
            }
            for (raw in listOf(input.replace("true", "0"), input.replace(":1", ":-1"), input.replace(":1", ":9007199254740992"), input.replace("\"hidden\":", "\"hidden\":false,\"hidden\":"), input.dropLast(1) + ",\"role\":\"owner\"}")) error(call(owner.first, path, raw), 400, "VALIDATION_FAILED")
            error(call(owner.first, "$path?hidden=true", input), 400, "VALIDATION_FAILED")
            body(call(owner.first, path, input))
        }
    }

    /** 각 버전 상한과 receipt 실패는 숨김과 원문 및 독립 상태 버전을 원자적으로 보존한다. */
    @Test
    fun moderationVisibilityCapsAndRollback() {
        val owner = member()
        val writer = member()
        val d = fixtureDiscussion("story", story(owner.second).first)
        val id = fixtureResponse(d, writer.second)
        val path = "/v1/responses/$id/visibility"
        val input = visibilityInput(1, true)
        val before = discussionRows()
        admin("REVOKE INSERT ON app.command_receipt FROM foundation_runtime")
        try {
            assertEquals(503, call(owner.first, path, input).statusCode())
        } finally {
            admin("GRANT INSERT ON app.command_receipt TO foundation_runtime")
        }
        assertEquals(before, discussionRows())
        sql.update("UPDATE app.discussion SET version=9007199254740991,responses_version=9007199254740990 WHERE id=?", d)
        sql.update("UPDATE app.response SET version=9007199254740990 WHERE id=?", id)
        val cap = visibilityInput(9007199254740990, true)
        assertEquals(9007199254740991L, body(call(owner.first, path, cap))["appliedVersion"].asLong())
        error(call(owner.first, path, visibilityInput(9007199254740991, false)), 409, "VERSION_EXHAUSTED")
        assertTrue(body(call(owner.first, path, cap))["replayed"].asBoolean())
        val fresh = fixtureResponse(d, writer.second)
        error(call(owner.first, "/v1/responses/$fresh/visibility", visibilityInput(1, true)), 409, "VERSION_EXHAUSTED")
    }

    /** 같은 숨김 요청과 서로 다른 의도는 단일 승인 또는 버전 충돌로 끝난다. */
    @Test
    fun moderationVisibilityConcurrency() {
        val owner = member()
        val id = fixtureResponse(fixtureDiscussion("story", story(owner.second).first), member().second)
        val path = "/v1/responses/$id/visibility"
        val input = visibilityInput(1, true)
        val same = concurrent(owner.second, listOf({ call(owner.first, path, input) }, { call(owner.first, path, input) }))
        assertEquals(listOf(false, true), same.map { body(it)["replayed"].asBoolean() }.sorted())
        val race = concurrent(owner.second, listOf({ call(owner.first, path, visibilityInput(2, false)) }, { call(owner.first, path, visibilityInput(2, true)) }))
        assertEquals(listOf(200, 409), race.map { it.statusCode() }.sorted())
        assertEquals(3, sql.queryForObject("SELECT version FROM app.response WHERE id=?", Int::class.java, id))
    }

    /** 숨김과 기존 편집 삭제 답글 및 반응을 실제 잠금 선행 순서 양쪽에서 연결한다. */
    @Test
    fun moderationVisibilityOrderedWrites() {
        for (action in listOf("edit", "delete", "reply", "react")) {
            for (hideFirst in listOf(true, false)) {
                val owner = member()
                val writer = member()
                val reader = member()
                val article = story(owner.second).first
                val id = fixtureResponse(fixtureDiscussion("story", article), writer.second)

                /** 소유자는 개별 응답의 최초 숨김을 요청한다. */
                val hide = { call(owner.first, "/v1/responses/$id/visibility", visibilityInput(1, true)) }

                /** 기존 명령은 각각 자기 권한과 원본 버전을 사용한다. */
                val change = {
                    when (action) {
                        "edit" -> call(writer.first, "/v1/responses/$id", responseEditInput(1), "PATCH")
                        "delete" -> deleteResponse(writer.first, id, 1)
                        "reply" -> call(reader.first, "/v1/discussions/story/$article/responses", responseCreateInput(parent = id), "POST")
                        else -> call(reader.first, "/v1/responses/$id/my-reaction", reactionInput(0, true))
                    }
                }
                val result = if (hideFirst) ordered("response", "UPDATE", "WHEN (NEW.hidden)", hide, change) else ordered(if (action == "react") "response_reaction" else "response", if (action in listOf("reply", "react")) "INSERT" else "UPDATE", "", change, hide)
                body(result.first)
                when {
                    hideFirst -> error(result.second, 409, "RESPONSE_NOT_WRITABLE")
                    action == "edit" -> error(result.second, 409, "VERSION_CONFLICT")
                    action == "delete" -> error(result.second, 409, "RESPONSE_REMOVED")
                    else -> body(result.second)
                }
                assertEquals(if (action == "reply" && !hideFirst) 1 else 0, sql.queryForObject("SELECT count(*) FROM app.response WHERE parent_id=?", Int::class.java, id))
                assertEquals(if (action == "react" && !hideFirst) 1 else 0, sql.queryForObject("SELECT count(*) FROM app.response_reaction WHERE response_id=? AND active", Int::class.java, id))
            }
        }
    }

    /** 개별 숨김 입력은 응답 버전과 명시 boolean으로 구성한다. */
    private fun visibilityInput(version: Long, hidden: Boolean, operation: UUID = UUID.randomUUID()): String = mapper.writeValueAsString(mapOf("operationId" to operation, "expectedVersion" to version, "hidden" to hidden))

    /** 가상 토론의 첫 상태 승인과 동일 상태 및 과거 replay는 독립 버전을 유지한다. */
    @Test
    fun moderationStateLifecycle() {
        val owner = member()
        val article = story(owner.second).first
        val path = "/v1/discussions/story/$article/state"
        val open = stateInput(0, "open")
        val first = body(call(owner.first, path, open))["current"]["value"]
        assertFalse(first["id"].isNull)
        assertEquals(1, first["version"].asInt())
        assertEquals(0, first["responsesVersion"].asInt())
        val d = UUID.fromString(first["id"].asText())
        val id = fixtureResponse(d, owner.second, hidden = true)
        val closed = stateInput(1, "closed")
        body(call(owner.first, path, closed))
        assertEquals(3, body(call(owner.first, path, stateInput(2, "closed")))["appliedVersion"].asInt())
        body(call(owner.first, path, stateInput(3, "hidden")))
        val hidden = body(call(owner.first, "/v1/discussions/story/$article"))
        assertTrue(hidden["canManage"].asBoolean())
        assertFalse(hidden["canWrite"].asBoolean())
        body(call(owner.first, path, stateInput(4, "open")))
        val replay = body(call(owner.first, path, closed))
        assertTrue(replay["replayed"].asBoolean())
        assertEquals(2, replay["appliedVersion"].asInt())
        assertEquals("open", replay["current"]["value"]["state"].asText())
        assertEquals(5, replay["current"]["value"]["version"].asInt())
        assertEquals(0, replay["current"]["value"]["responsesVersion"].asInt())
        assertTrue(sql.queryForObject("SELECT hidden FROM app.response WHERE id=?", Boolean::class.java, id)!!)
        error(call(owner.first, path, closed.replace("closed", "hidden")), 409, "OPERATION_CONFLICT")
        error(call(owner.first, path, stateInput(1, "open")), 409, "VERSION_CONFLICT")
    }

    /** 토론 상태는 작성 편집만 제한하며 삭제와 타인 반응은 별도 권한으로 동작한다. */
    @Test
    fun moderationStateConnectsWriteExceptions() {
        for (state in listOf("closed", "hidden")) {
            val owner = member()
            val writer = member()
            val article = story(owner.second).first
            val d = fixtureDiscussion("story", article)
            val id = fixtureResponse(d, writer.second)
            body(call(owner.first, "/v1/discussions/story/$article/state", stateInput(1, state)))
            error(call(writer.first, "/v1/discussions/story/$article/responses", responseCreateInput(), "POST"), 409, "RESPONSE_NOT_WRITABLE")
            error(call(writer.first, "/v1/responses/$id", responseEditInput(1), "PATCH"), 409, "RESPONSE_NOT_WRITABLE")
            body(call(owner.first, "/v1/responses/$id/my-reaction", reactionInput(0, true)))
            body(deleteResponse(writer.first, id, 1))
            assertEquals(0, sql.queryForObject("SELECT count(*) FROM app.response_reaction WHERE response_id=? AND active", Int::class.java, id))
        }
    }

    /** 상태 관리권은 typed 대상의 현재 개인 소유권이며 Reading 접근과 Publication을 구분한다. */
    @Test
    fun moderationStateTypedOwnersAndInput() {
        val owner = member()
        val other = member()
        val id = story(owner.second).first
        sql.update("INSERT INTO app.story_list(id,owner_user_id,kind,name,name_key,description,visibility) VALUES(?,?,'custom','동일 대상','동일 대상','','public')", id, other.second)
        val input = stateInput(0, "closed")
        val path = "/v1/discussions/story/$id/state"
        error(call(null, path, input), 401, "AUTH_REQUIRED")
        error(call(other.first, path, input), 403, "ACTION_NOT_ALLOWED")
        body(call(owner.first, path, input))
        body(call(other.first, "/v1/discussions/list/$id/state", input))
        assertEquals(2, sql.queryForObject("SELECT count(*) FROM app.discussion WHERE story_id=? OR list_id=?", Int::class.java, id, id))
        val reading = body(call(owner.first, "/v1/me/lists"))["items"][0]["id"].asText()
        body(call(owner.first, "/v1/discussions/list/$reading/state", stateInput(0, "hidden")))
        error(call(other.first, "/v1/discussions/list/$reading/state", stateInput(0, "open")), 404, "RESOURCE_UNAVAILABLE")
        val publication = UUID.randomUUID()
        val list = UUID.randomUUID()
        sql.update("INSERT INTO app.publication(id,name,handle) VALUES(?,'관리 불가',?)", publication, "p-$publication")
        sql.update("INSERT INTO app.story_list(id,owner_publication_id,kind,name,name_key,description,visibility) VALUES(?,?,'custom','출판 목록','출판 목록','','public')", list, publication)
        error(call(owner.first, "/v1/discussions/list/$list/state", stateInput(0, "open")), 403, "ACTION_NOT_ALLOWED")
        for (field in listOf("operationId", "expectedVersion", "state")) {
            val node = mapper.readTree(input).deepCopy<com.fasterxml.jackson.databind.node.ObjectNode>()
            node.remove(field)
            error(call(owner.first, path, node.toString()), 400, "VALIDATION_FAILED")
            node.putNull(field)
            error(call(owner.first, path, node.toString()), 400, "VALIDATION_FAILED")
        }
        error(call(owner.first, path, input.replace("closed", "deleted")), 400, "VALIDATION_FAILED")
        error(call(owner.first, path.replace("story", "article"), input), 400, "VALIDATION_FAILED")
        error(call(owner.first, path, input.dropLast(1) + ",\"owner\":\"fake\"}"), 400, "VALIDATION_FAILED")
    }

    /** 최초 상태 변경과 최초 작성은 실제 대상 잠금으로 하나의 토론만 만든다. */
    @Test
    fun moderationStateFirstCreateOrdered() {
        for (stateFirst in listOf(true, false)) {
            val owner = member()
            val writer = member()
            val id = story(owner.second).first

            /** 첫 상태 승인은 무행 버전을 기대한다. */
            val state = { call(owner.first, "/v1/discussions/story/$id/state", stateInput(0, "closed")) }

            /** 첫 응답은 같은 대상 잠금 아래 토론을 생성한다. */
            val create = { call(writer.first, "/v1/discussions/story/$id/responses", responseCreateInput(), "POST") }
            val result = if (stateFirst) ordered("discussion", "INSERT", "", state, create) else ordered("discussion", "INSERT", "", create, state)
            body(result.first)
            error(result.second, 409, if (stateFirst) "RESPONSE_NOT_WRITABLE" else "VERSION_CONFLICT")
            assertEquals(1, sql.queryForObject("SELECT count(*) FROM app.discussion WHERE story_id=?", Int::class.java, id))
        }
    }

    /** 같은 상태 명령과 같은 버전의 서로 다른 의도는 각각 재확인 또는 충돌로 끝난다. */
    @Test
    fun moderationStateConcurrencyAndCaps() {
        val owner = member()
        val id = story(owner.second).first
        val path = "/v1/discussions/story/$id/state"
        val input = stateInput(0, "open")
        val repeated = concurrent(owner.second, listOf({ call(owner.first, path, input) }, { call(owner.first, path, input) }))
        assertEquals(listOf(false, true), repeated.map { body(it)["replayed"].asBoolean() }.sorted())
        val race = concurrent(owner.second, listOf({ call(owner.first, path, stateInput(1, "closed")) }, { call(owner.first, path, stateInput(1, "hidden")) }))
        assertEquals(listOf(200, 409), race.map { it.statusCode() }.sorted())
        sql.update("UPDATE app.discussion SET version=9007199254740990,responses_version=9007199254740991 WHERE story_id=?", id)
        val cap = stateInput(9007199254740990, "open")
        assertEquals(9007199254740991L, body(call(owner.first, path, cap))["appliedVersion"].asLong())
        error(call(owner.first, path, stateInput(9007199254740991, "hidden")), 409, "VERSION_EXHAUSTED")
        assertTrue(body(call(owner.first, path, cap))["replayed"].asBoolean())
    }

    /** 첫 상태 저장의 receipt 실패는 가상 토론으로 복구하고 삭제 후 replay는 원문을 숨긴다. */
    @Test
    fun moderationStateRollbackAndDeletedTarget() {
        val owner = member()
        val id = fixtureList(owner.second)
        val path = "/v1/discussions/list/$id/state"
        val input = stateInput(0, "hidden")
        val before = discussionRows()
        admin("REVOKE INSERT ON app.command_receipt FROM foundation_runtime")
        try {
            assertEquals(503, call(owner.first, path, input).statusCode())
        } finally {
            admin("GRANT INSERT ON app.command_receipt TO foundation_runtime")
        }
        assertEquals(before, discussionRows())
        val d = body(call(owner.first, path, input))["current"]["value"]["id"].asText()
        body(call(owner.first, "/v1/lists/$id", method = "DELETE", headers = mapOf("Idempotency-Key" to UUID.randomUUID().toString(), "X-Expected-Version" to "1")))
        val replay = body(call(owner.first, path, input))
        assertTrue(replay["replayed"].asBoolean())
        assertEquals("unavailable", replay["current"]["status"].asText())
        assertEquals(d, replay["current"]["id"].asText())
        error(call(owner.first, path, stateInput(1, "open")), 404, "RESOURCE_UNAVAILABLE")
    }

    /** 토론 상태 명령의 버전과 의도는 명시 필수로 전송한다. */
    private fun stateInput(version: Long, state: String, operation: UUID = UUID.randomUUID()): String = mapper.writeValueAsString(mapOf("operationId" to operation, "expectedVersion" to version, "state" to state))

    /** 단일 반응과 보관 표시 및 세 독립 버전은 재전송과 새 승인에서 구분된다. */
    @Test
    fun moderationReactionLifecycle() {
        val owner = member()
        val reader = member()
        val other = member()
        val d = fixtureDiscussion("story", story(owner.second).first)
        val id = fixtureResponse(d, owner.second)
        sql.update("UPDATE app.response SET reference_display='{\"baselineClaps\":99,\"evidenceRef\":\"synthetic\"}' WHERE id=?", id)
        val path = "/v1/responses/$id/my-reaction"
        val on = reactionInput(0, true)
        val first = body(call(reader.first, path, on))
        assertEquals(1, first["current"]["value"]["total"].asInt())
        assertTrue(body(call(reader.first, path, on))["replayed"].asBoolean())
        body(call(other.first, path, reactionInput(0, true)))
        body(call(reader.first, path, reactionInput(1, true)))
        body(call(reader.first, path, reactionInput(2, false)))
        val replay = body(call(reader.first, path, on))
        assertEquals(1, replay["appliedVersion"].asInt())
        assertFalse(replay["current"]["value"]["active"].asBoolean())
        assertEquals(3, replay["current"]["value"]["version"].asInt())
        assertEquals(1, replay["current"]["value"]["total"].asInt())
        val current = body(call(reader.first, "/v1/responses/$id"))["response"]
        assertEquals(99, current["referenceClaps"].asInt())
        assertEquals(1, current["version"].asInt())
        assertTrue(current["editedAt"].isNull)
        assertEquals(4, sql.queryForObject("SELECT responses_version FROM app.discussion WHERE id=?", Int::class.java, d))
        assertEquals(1, sql.queryForObject("SELECT version FROM app.discussion WHERE id=?", Int::class.java, d))
        error(call(reader.first, path, on.replace("true", "false")), 409, "OPERATION_CONFLICT")
        error(call(reader.first, path, reactionInput(1, true)), 409, "VERSION_CONFLICT")
    }

    /** 필수 타입과 엄격한 인증 및 자기 반응과 삭제 숨김의 오류를 검증한다. */
    @Test
    fun moderationReactionInputAndAccess() {
        val owner = member()
        val reader = member()
        val d = fixtureDiscussion("story", story(owner.second).first)
        val id = fixtureResponse(d, owner.second)
        val path = "/v1/responses/$id/my-reaction"
        val input = reactionInput(0, true)
        error(call(null, path, input), 401, "AUTH_REQUIRED")
        error(call(reader.first, path, input, signed = "broken"), 401, "AUTH_INVALID")
        error(call(owner.first, path, input), 403, "SELF_REACTION_NOT_ALLOWED")
        for (field in listOf("operationId", "expectedContributionVersion", "active")) {
            val value = mapper.readTree(input).deepCopy<com.fasterxml.jackson.databind.node.ObjectNode>()
            value.remove(field)
            error(call(reader.first, path, value.toString()), 400, "VALIDATION_FAILED")
            value.putNull(field)
            error(call(reader.first, path, value.toString()), 400, "VALIDATION_FAILED")
        }
        for (raw in listOf(input.replace("true", "1"), input.replace("true", "\"true\""), input.replace(":0", ":9007199254740992"), input.replace(":0", ":1.5"), input.replace("\"active\":", "\"active\":false,\"active\":"), input.dropLast(1) + ",\"actor\":\"fake\"}")) error(call(reader.first, path, raw), 400, "VALIDATION_FAILED")
        error(call(reader.first, "$path?active=true", input), 400, "VALIDATION_FAILED")
        for ((removed, hidden) in listOf(true to false, false to true)) {
            val r = fixtureResponse(d, owner.second, deleted = removed, hidden = hidden)
            error(call(reader.first, "/v1/responses/$r/my-reaction", input), 409, if (removed) "RESPONSE_REMOVED" else "RESPONSE_NOT_WRITABLE")
        }
        body(block(reader.first, owner.second, 0, true))
        error(call(reader.first, path, input), 404, "RESOURCE_UNAVAILABLE")
        assertEquals(0, sql.queryForObject("SELECT count(*) FROM app.response_reaction WHERE response_id=?", Int::class.java, id))
    }

    /** 전체 상태와 조상 표시를 개별 반응 허용 및 현재 결과 공개와 분리한다. */
    @Test
    fun moderationReactionClosedHiddenAndAncestor() {
        val owner = member()
        val writer = member()
        val reader = member()
        val d = fixtureDiscussion("story", story(owner.second).first)
        val parent = fixtureResponse(d, writer.second, hidden = true)
        val child = fixtureResponse(d, writer.second, parent)
        val path = "/v1/responses/$child/my-reaction"
        val on = reactionInput(0, true)
        assertEquals("unavailable", body(call(reader.first, path, on))["current"]["status"].asText())
        sql.update("UPDATE app.response SET hidden=false WHERE id=?", parent)
        sql.update("UPDATE app.discussion SET state='closed' WHERE id=?", d)
        assertEquals("available", body(call(reader.first, path, reactionInput(1, false)))["current"]["status"].asText())
        sql.update("UPDATE app.discussion SET state='hidden' WHERE id=?", d)
        assertEquals("unavailable", body(call(reader.first, path, reactionInput(2, true)))["current"]["status"].asText())
        body(block(reader.first, writer.second, 0, true))
        error(call(reader.first, path, reactionInput(3, false)), 403, "ACTION_NOT_ALLOWED")
        assertTrue(body(call(reader.first, path, on))["replayed"].asBoolean())
        assertEquals(3, sql.queryForObject("SELECT version FROM app.response_reaction WHERE actor_id=? AND response_id=?", Int::class.java, reader.second, child))
    }

    /** 버전 상한과 receipt 실패는 비활성 표식과 원본 전체를 보존한다. */
    @Test
    fun moderationReactionCapsAndRollback() {
        val owner = member()
        val reader = member()
        val d = fixtureDiscussion("story", story(owner.second).first)
        val id = fixtureResponse(d, owner.second)
        val path = "/v1/responses/$id/my-reaction"
        val input = reactionInput(0, false)
        val before = discussionRows()
        admin("REVOKE INSERT ON app.command_receipt FROM foundation_runtime")
        try {
            assertEquals(503, call(reader.first, path, input).statusCode())
        } finally {
            admin("GRANT INSERT ON app.command_receipt TO foundation_runtime")
        }
        assertEquals(before, discussionRows())
        body(call(reader.first, path, input))
        sql.update("UPDATE app.response_reaction SET version=9007199254740990 WHERE response_id=?", id)
        sql.update("UPDATE app.discussion SET responses_version=9007199254740990 WHERE id=?", d)
        val cap = reactionInput(9007199254740990, true)
        assertEquals(9007199254740991L, body(call(reader.first, path, cap))["appliedVersion"].asLong())
        error(call(reader.first, path, reactionInput(9007199254740991, false)), 409, "VERSION_EXHAUSTED")
        assertTrue(body(call(reader.first, path, cap))["replayed"].asBoolean())
    }

    /** 최초 반응과 동일 명령의 동시 요청은 한 관계와 한 승인만 남긴다. */
    @Test
    fun moderationReactionConcurrency() {
        val owner = member()
        val reader = member()
        val id = fixtureResponse(fixtureDiscussion("story", story(owner.second).first), owner.second)
        val path = "/v1/responses/$id/my-reaction"
        val input = reactionInput(0, true)
        val same = concurrent(reader.second, listOf({ call(reader.first, path, input) }, { call(reader.first, path, input) }))
        assertEquals(1, same.map { body(it) }.count { !it["replayed"].asBoolean() })
        val race = concurrent(reader.second, listOf({ call(reader.first, path, reactionInput(1, false)) }, { call(reader.first, path, reactionInput(1, true)) }))
        assertEquals(listOf(200, 409), race.map { it.statusCode() }.sorted())
        assertEquals(2, sql.queryForObject("SELECT version FROM app.response_reaction WHERE response_id=?", Int::class.java, id))
    }

    /** 실제 잠금 대기로 삭제와 반응의 선행 순서 및 효력 종료를 확인한다. */
    @Test
    fun moderationReactionDeleteOrdered() {
        for (deleteFirst in listOf(true, false)) {
            val owner = member()
            val reader = member()
            val id = fixtureResponse(fixtureDiscussion("story", story(owner.second).first), owner.second)
            val input = reactionInput(0, true)
            val path = "/v1/responses/$id/my-reaction"
            val result = if (deleteFirst) ordered("response", "UPDATE", "WHEN (NEW.deleted)", { deleteResponse(owner.first, id, 1) }, { call(reader.first, path, input) }) else ordered("response_reaction", "INSERT", "", { call(reader.first, path, input) }, { deleteResponse(owner.first, id, 1) })
            body(result.first)
            if (deleteFirst) error(result.second, 409, "RESPONSE_REMOVED") else body(result.second)
            assertEquals(0, sql.queryForObject("SELECT count(*) FROM app.response_reaction WHERE response_id=? AND active", Int::class.java, id))
            if (!deleteFirst) {
                assertEquals(2, sql.queryForObject("SELECT version FROM app.response_reaction WHERE response_id=?", Int::class.java, id))
                assertEquals("unavailable", body(call(reader.first, path, input))["current"]["status"].asText())
            }
        }
    }

    /** 반응 입력은 원하는 상태와 기여 버전만 보내며 반대로 토글하지 않는다. */
    private fun reactionInput(version: Long, active: Boolean, operation: UUID = UUID.randomUUID()): String = mapper.writeValueAsString(mapOf("operationId" to operation, "expectedContributionVersion" to version, "active" to active))

    /** 실제 작성은 토론을 만들고 재전송은 같은 식별자를 반환하며 다단계 조회에 연결된다. */
    @Test
    fun responseCreateAndReplyLifecycle() {
        val owner = member()
        val writer = member()
        val story = story(owner.second).first
        val path = "/v1/discussions/story/$story/responses"
        val operation = UUID.randomUUID()
        val input = responseCreateInput(operation, " \uFEFF가😀\n본문 \u00A0")
        val root = body(call(writer.first, path, input, "POST"))
        val value = root["current"]["value"]
        val id = UUID.fromString(value["id"].asText())
        assertEquals("가😀\n본문", value["body"].asText())
        assertEquals(writer.second.toString(), value["author"]["id"].asText())
        assertEquals(1, root["appliedVersion"].asInt())
        assertEquals(id.toString(), body(call(writer.first, path, input, "POST"))["current"]["value"]["id"].asText())
        assertTrue(body(call(writer.first, path, input, "POST"))["replayed"].asBoolean())
        error(call(writer.first, path, responseCreateInput(operation, "변경"), "POST"), 409, "OPERATION_CONFLICT")
        val child = body(call(owner.first, path, responseCreateInput(parent = id), "POST"))["current"]["value"]["id"].asText()
        val grand = body(call(writer.first, path, responseCreateInput(parent = UUID.fromString(child)), "POST"))["current"]["value"]["id"].asText()
        val detail = body(call(null, "/v1/responses/$grand"))
        assertEquals(listOf(id.toString(), child), detail["ancestorIds"].map { it.asText() })
        val discussion = body(call(null, "/v1/discussions/story/$story"))
        assertEquals(1, discussion["version"].asInt())
        assertEquals(3, discussion["responsesVersion"].asInt())
        assertEquals(1, discussion["rootCount"].asInt())
        assertEquals(1, sql.queryForObject("SELECT count(*) FROM app.command_receipt WHERE actor_id=? AND operation_id=?", Int::class.java, writer.second, operation))
        assertEquals(1, body(call(null, "/v1/responses/$id/replies"))["items"].size())
    }

    /** 작성 입력은 명시 null과 원시 UTF-16 한도 및 신원 주입을 엄격하게 구분한다. */
    @Test
    fun responseCreateInputAndAuthentication() {
        val owner = member()
        val story = story(owner.second).first
        val path = "/v1/discussions/story/$story/responses"
        val input = responseCreateInput()
        error(call(null, path, input, "POST"), 401, "AUTH_REQUIRED")
        error(call(owner.first, path, input, "POST", signed = "broken"), 401, "AUTH_INVALID")
        for (field in listOf("operationId", "body", "parentId", "quote")) {
            val node = mapper.readTree(input).deepCopy<com.fasterxml.jackson.databind.node.ObjectNode>()
            node.remove(field)
            error(call(owner.first, path, node.toString(), "POST"), 400, "VALIDATION_FAILED")
        }
        for (text in listOf("", "\uFEFF\u00A0\n", "a".repeat(5001), "😀".repeat(2501), "x\u0000")) {
            error(call(owner.first, path, responseCreateInput(text = text), "POST"), 400, "VALIDATION_FAILED")
        }
        error(call(owner.first, path, input.replace("새 응답", "\\uD800"), "POST"), 400, "VALIDATION_FAILED")
        for (extra in listOf("author", "actor", "version", "relevance", "reference")) {
            val node = mapper.readTree(input).deepCopy<com.fasterxml.jackson.databind.node.ObjectNode>().put(extra, "injected")
            error(call(owner.first, path, node.toString(), "POST"), 400, "VALIDATION_FAILED")
        }
        error(call(owner.first, "$path?unknown=x", input, "POST"), 400, "VALIDATION_FAILED")
        error(call(owner.first, path, input.replace("\"body\":", "\"body\":\"duplicate\",\"body\":"), "POST"), 400, "VALIDATION_FAILED")
        val result = body(call(owner.first, path, responseCreateInput(text = "😀".repeat(2500)), "POST"))
        assertEquals(5000, result["current"]["value"]["body"].asText().length)
    }

    /** 부모와 조상 및 소유자 차단을 검증하고 삭제 조상 아래의 정상 부모는 유지한다. */
    @Test
    fun responseCreateParentBoundaries() {
        val owner = member()
        val writer = member()
        val story = story(owner.second).first
        val discussion = fixtureDiscussion("story", story)
        val deleted = fixtureResponse(discussion, writer.second, deleted = true)
        val child = fixtureResponse(discussion, writer.second, deleted)
        val hidden = fixtureResponse(discussion, writer.second, hidden = true)
        val hiddenChild = fixtureResponse(discussion, writer.second, hidden)
        val foreign = fixtureResponse(fixtureDiscussion("story", story(owner.second).first), writer.second)
        val path = "/v1/discussions/story/$story/responses"
        for (parent in listOf(deleted, hidden, hiddenChild, foreign, UUID.randomUUID())) {
            error(call(writer.first, path, responseCreateInput(parent = parent), "POST"), 409, "RESPONSE_NOT_WRITABLE")
        }
        body(call(writer.first, path, responseCreateInput(parent = child), "POST"))
        body(block(owner.first, writer.second, 0, true))
        error(call(owner.first, path, responseCreateInput(parent = child), "POST"), 409, "RESPONSE_NOT_WRITABLE")
        body(call(writer.first, path, responseCreateInput(parent = child), "POST"))
        sql.update("UPDATE app.discussion SET state='closed' WHERE id=?", discussion)
        error(call(writer.first, path, responseCreateInput(), "POST"), 409, "RESPONSE_NOT_WRITABLE")
        sql.update("UPDATE app.discussion SET state='hidden' WHERE id=?", discussion)
        error(call(writer.first, path, responseCreateInput(), "POST"), 409, "RESPONSE_NOT_WRITABLE")
    }

    /** 구절은 현재 불변 표현의 정확한 범위만 저장하고 개인 강조를 생성하지 않는다. */
    @Test
    fun responseCreateQuoteValidation() {
        val owner = member()
        val writer = member()
        val text = "가😀\n본문"
        val story = story(owner.second, payload = mapper.writeValueAsString(mapOf("blocks" to listOf(mapOf("kind" to "text", "text" to text, "bold" to false, "highlight" to null)))))
        val quote = mapOf("storyId" to story.first, "contentVersion" to "cv1:${story.second}:body", "start" to 0, "end" to text.length, "text" to text)
        val path = "/v1/discussions/story/${story.first}/responses"
        val operation = UUID.randomUUID()
        val input = responseCreateInput(operation, quote = quote)
        val result = body(call(writer.first, path, input, "POST"))["current"]["value"]
        assertEquals(text, result["quote"]["text"].asText())
        assertEquals(0, sql.queryForObject("SELECT count(*) FROM app.highlight WHERE owner_id=?", Int::class.java, writer.second))
        for (changed in listOf(quote + ("text" to "변조"), quote + ("start" to 3), quote + ("contentVersion" to "cv1:${UUID.randomUUID()}:body"))) {
            error(call(writer.first, path, responseCreateInput(quote = changed), "POST"), 409, "PASSAGE_CHANGED")
        }
        error(call(writer.first, path, responseCreateInput(quote = quote + ("storyId" to UUID.randomUUID())), "POST"), 400, "VALIDATION_FAILED")
        error(call(writer.first, path, responseCreateInput(quote = quote + ("text" to " \uFEFF\u00a0")), "POST"), 400, "VALIDATION_FAILED")
        body(block(writer.first, owner.second, 0, true))
        assertEquals("unavailable", body(call(writer.first, path, input, "POST"))["current"]["status"].asText())
    }

    /** 최초 작성 경쟁은 대상 잠금으로 토론 하나와 명령별 응답 하나만 확정한다. */
    @Test
    fun responseCreateConcurrentFirstAndReplay() {
        val owner = member()
        val writer = member()
        val story = story(owner.second).first
        val path = "/v1/discussions/story/$story/responses"
        val gate = java.util.concurrent.CountDownLatch(1)
        val pool = Executors.newFixedThreadPool(4)
        try {
            val input = responseCreateInput()
            val pending = (0..3).map {
                pool.submit<HttpResponse<String>> {
                    assertTrue(gate.await(10, TimeUnit.SECONDS))
                    call(writer.first, path, input, "POST")
                }
            }
            gate.countDown()
            val results = pending.map { body(it.get(20, TimeUnit.SECONDS)) }
            assertEquals(1, results.count { !it["replayed"].asBoolean() })
            assertEquals(1, results.map { it["current"]["value"]["id"].asText() }.toSet().size)
            assertEquals(1, sql.queryForObject("SELECT count(*) FROM app.discussion WHERE story_id=?", Int::class.java, story))
            assertEquals(1, sql.queryForObject("SELECT count(*) FROM app.response r JOIN app.discussion d ON d.id=r.discussion_id WHERE d.story_id=?", Int::class.java, story))
        } finally {
            gate.countDown()
            pool.shutdownNow()
            assertTrue(pool.awaitTermination(10, TimeUnit.SECONDS))
        }
    }

    /** 실제 쓰기 실패는 최초 토론과 응답 및 인용까지 전부 롤백한다. */
    @Test
    fun responseCreateReceiptFailureAndVersionLimit() {
        val owner = member()
        val story = story(owner.second).first
        val path = "/v1/discussions/story/$story/responses"
        val input = responseCreateInput()
        val before = discussionRows()
        admin("REVOKE INSERT ON app.command_receipt FROM foundation_runtime")
        try {
            assertEquals(503, call(owner.first, path, input, "POST").statusCode())
        } finally {
            admin("GRANT INSERT ON app.command_receipt TO foundation_runtime")
        }
        assertEquals(before, discussionRows())
        val created = body(call(owner.first, path, input, "POST"))
        val discussion = UUID.fromString(created["current"]["value"]["discussionId"].asText())
        sql.update("UPDATE app.discussion SET responses_version=9007199254740990 WHERE id=?", discussion)
        val last = responseCreateInput()
        body(call(owner.first, path, last, "POST"))
        error(call(owner.first, path, responseCreateInput(), "POST"), 409, "VERSION_EXHAUSTED")
        assertTrue(body(call(owner.first, path, last, "POST"))["replayed"].asBoolean())
        assertEquals(9007199254740991L, sql.queryForObject("SELECT responses_version FROM app.discussion WHERE id=?", Long::class.java, discussion))
    }

    /** 토론 종료가 먼저 잠근 경우 대기 중인 새 작성은 확정 상태를 재검사한다. */
    @Test
    fun responseCreateWaitsForClosedDiscussion() {
        val owner = member()
        val writer = member()
        val story = story(owner.second).first
        val discussion = fixtureDiscussion("story", story)
        val pool = Executors.newSingleThreadExecutor()
        try {
            db.admin().use { guard ->
                guard.autoCommit = false
                try {
                    guard.createStatement().use { it.execute("UPDATE app.discussion SET state='closed' WHERE id='$discussion'") }
                    val pending = pool.submit<HttpResponse<String>> { call(writer.first, "/v1/discussions/story/$story/responses", responseCreateInput(), "POST") }
                    awaitLocks(guard, 1)
                    guard.commit()
                    error(pending.get(20, TimeUnit.SECONDS), 409, "RESPONSE_NOT_WRITABLE")
                } finally {
                    guard.rollback()
                }
            }
            assertEquals(0, sql.queryForObject("SELECT count(*) FROM app.response WHERE discussion_id=?", Int::class.java, discussion))
        } finally {
            pool.shutdownNow()
            assertTrue(pool.awaitTermination(10, TimeUnit.SECONDS))
        }
    }

    /** 글과 목록의 같은 식별자는 별개이며 Reading과 Publication의 기존 접근을 적용한다. */
    @Test
    fun responseCreateTypedTargetAccess() {
        val owner = member()
        val writer = member()
        val id = story(owner.second, visibility = "unlisted").first
        sql.update("INSERT INTO app.story_list(id,owner_user_id,kind,name,name_key,description,visibility) VALUES(?,?,'custom','응답 목록','응답 목록','','public')", id, owner.second)
        val ids = listOf("story", "list").map { kind -> body(call(writer.first, "/v1/discussions/$kind/$id/responses", responseCreateInput(), "POST"))["current"]["value"]["discussionId"].asText() }
        assertEquals(2, ids.toSet().size)
        val reading = sql.queryForObject("SELECT id FROM app.story_list WHERE owner_user_id=? AND kind='reading'", UUID::class.java, owner.second)
        body(call(owner.first, "/v1/discussions/list/$reading/responses", responseCreateInput(), "POST"))
        error(call(writer.first, "/v1/discussions/list/$reading/responses", responseCreateInput(), "POST"), 404, "RESOURCE_UNAVAILABLE")
        body(block(writer.first, owner.second, 0, true))
        for (kind in listOf("story", "list")) error(call(writer.first, "/v1/discussions/$kind/$id/responses", responseCreateInput(), "POST"), 404, "RESOURCE_UNAVAILABLE")
    }

    /** 편집은 고정 인용과 작성 순서를 보존하며 새 승인과 과거 성공을 구분한다. */
    @Test
    fun responseEditLifecycleAndQuote() {
        val owner = member()
        val story = story(owner.second)
        val quote = mapOf<String, Any?>("storyId" to story.first, "contentVersion" to "cv1:${story.second}:body", "start" to 0, "end" to 2, "text" to "본문")
        val input = responseCreateInput(quote = quote)
        val created = body(call(owner.first, "/v1/discussions/story/${story.first}/responses", input, "POST"))["current"]["value"]
        val id = created["id"].asText()
        val path = "/v1/responses/$id"
        val first = responseEditInput(1, "\uFEFF가 😀\n본문\u00a0")
        val edited = body(call(owner.first, path, first, "PATCH"))["current"]["value"]
        assertEquals("가 😀\n본문", edited["body"].asText())
        assertEquals(created["quote"], edited["quote"])
        assertEquals(created["createdAt"], edited["createdAt"])
        assertEquals(created["parentId"], edited["parentId"])
        assertFalse(edited["editedAt"].isNull)
        val same = body(call(owner.first, path, responseEditInput(2, edited["body"].asText()), "PATCH"))
        assertEquals(3, same["appliedVersion"].asInt())
        assertEquals(edited["editedAt"], same["current"]["value"]["editedAt"])
        val replay = body(call(owner.first, path, first, "PATCH"))
        assertEquals(2, replay["appliedVersion"].asInt())
        assertEquals(3, replay["current"]["value"]["version"].asInt())
        assertTrue(replay["replayed"].asBoolean())
        error(call(owner.first, path, first.replace("본문", "다른문장"), "PATCH"), 409, "OPERATION_CONFLICT")
        error(call(owner.first, path, responseEditInput(1), "PATCH"), 409, "VERSION_CONFLICT")
        assertEquals(3, body(call(null, "/v1/discussions/story/${story.first}"))["responsesVersion"].asInt())
        val oldCreate = body(call(owner.first, "/v1/discussions/story/${story.first}/responses", input, "POST"))
        assertEquals(edited["body"], oldCreate["current"]["value"]["body"])
    }

    /** 편집 입력은 권한 필드와 null 및 잘못된 버전을 거절하고 타인 원문을 보존한다. */
    @Test
    fun responseEditInputAndOwnership() {
        val owner = member()
        val other = member()
        val discussion = fixtureDiscussion("story", story(owner.second).first)
        val id = fixtureResponse(discussion, owner.second)
        val path = "/v1/responses/$id"
        val input = responseEditInput(1)
        error(call(null, path, input, "PATCH"), 401, "AUTH_REQUIRED")
        error(call(other.first, path, input, "PATCH"), 403, "ACTION_NOT_ALLOWED")
        for (field in listOf("operationId", "expectedVersion", "body")) {
            val missing = mapper.readTree(input).deepCopy<com.fasterxml.jackson.databind.node.ObjectNode>().also { it.remove(field) }
            error(call(owner.first, path, missing.toString(), "PATCH"), 400, "VALIDATION_FAILED")
            missing.putNull(field)
            error(call(owner.first, path, missing.toString(), "PATCH"), 400, "VALIDATION_FAILED")
        }
        for (field in listOf("author", "parentId", "quote", "relevance", "reference")) error(call(owner.first, path, input.dropLast(1) + ",\"$field\":null}", "PATCH"), 400, "VALIDATION_FAILED")
        for (version in listOf(-1L, 9007199254740992L)) error(call(owner.first, path, responseEditInput(version), "PATCH"), 400, "VALIDATION_FAILED")
        for (text in listOf(" \u00a0\uFEFF\n", "x".repeat(5001), "😀".repeat(2501))) error(call(owner.first, path, responseEditInput(1, text), "PATCH"), 400, "VALIDATION_FAILED")
        error(call(owner.first, "$path?unknown=1", input, "PATCH"), 400, "VALIDATION_FAILED")
        error(call(owner.first, path, input.dropLast(1) + ",\"body\":\"dup\"}", "PATCH"), 400, "VALIDATION_FAILED")
        assertEquals("합성 응답", sql.queryForObject("SELECT body FROM app.response WHERE id=?", String::class.java, id))
    }

    /** 전체 상태와 개별 숨김 및 삭제를 구분하고 성공 재전송은 새 편집으로 실행하지 않는다. */
    @Test
    fun responseEditStateAndReplay() {
        val owner = member()
        val discussion = fixtureDiscussion("story", story(owner.second).first)
        val id = fixtureResponse(discussion, owner.second)
        val path = "/v1/responses/$id"
        val input = responseEditInput(1)
        body(call(owner.first, path, input, "PATCH"))
        for (state in listOf("closed", "hidden")) {
            sql.update("UPDATE app.discussion SET state=? WHERE id=?", state, discussion)
            error(call(owner.first, path, responseEditInput(2), "PATCH"), 409, "RESPONSE_NOT_WRITABLE")
            val replay = body(call(owner.first, path, input, "PATCH"))
            assertTrue(replay["replayed"].asBoolean())
            assertEquals(if (state == "closed") "available" else "unavailable", replay["current"]["status"].asText())
        }
        sql.update("UPDATE app.discussion SET state='open' WHERE id=?", discussion)
        sql.update("UPDATE app.response SET hidden=true WHERE id=?", id)
        error(call(owner.first, path, responseEditInput(2), "PATCH"), 409, "RESPONSE_NOT_WRITABLE")
        sql.update("UPDATE app.response SET hidden=false,deleted=true,body=null WHERE id=?", id)
        error(call(owner.first, path, responseEditInput(2), "PATCH"), 409, "RESPONSE_REMOVED")
        assertTrue(body(call(owner.first, path, input, "PATCH"))["current"]["value"]["deleted"].asBoolean())
    }

    /** 응답과 조회 버전의 상한을 각각 검사하고 receipt 실패는 편집 전체를 롤백한다. */
    @Test
    fun responseEditRollbackAndCaps() {
        val owner = member()
        val discussion = fixtureDiscussion("story", story(owner.second).first)
        val id = fixtureResponse(discussion, owner.second)
        val path = "/v1/responses/$id"
        val input = responseEditInput(1)
        val before = discussionRows()
        admin("REVOKE INSERT ON app.command_receipt FROM foundation_runtime")
        try {
            assertEquals(503, call(owner.first, path, input, "PATCH").statusCode())
        } finally {
            admin("GRANT INSERT ON app.command_receipt TO foundation_runtime")
        }
        assertEquals(before, discussionRows())
        body(call(owner.first, path, input, "PATCH"))
        sql.update("UPDATE app.response SET version=9007199254740990 WHERE id=?", id)
        val last = responseEditInput(9007199254740990)
        body(call(owner.first, path, last, "PATCH"))
        error(call(owner.first, path, responseEditInput(9007199254740991), "PATCH"), 409, "VERSION_EXHAUSTED")
        assertTrue(body(call(owner.first, path, last, "PATCH"))["replayed"].asBoolean())
        sql.update("UPDATE app.response SET version=1 WHERE id=?", id)
        sql.update("UPDATE app.discussion SET responses_version=9007199254740991 WHERE id=?", discussion)
        error(call(owner.first, path, responseEditInput(1), "PATCH"), 409, "VERSION_EXHAUSTED")
    }

    /** 같은 버전의 동시 편집은 하나만 승인하고 독립 연결에서 최종 원문을 확인한다. */
    @Test
    fun responseEditConcurrentCas() {
        val owner = member()
        val discussion = fixtureDiscussion("story", story(owner.second).first)
        val id = fixtureResponse(discussion, owner.second)
        val pool = Executors.newFixedThreadPool(2)
        val gate = java.util.concurrent.CountDownLatch(1)
        try {
            val pending = (1..2).map { n ->
                pool.submit<HttpResponse<String>> {
                    assertTrue(gate.await(10, TimeUnit.SECONDS))
                    call(owner.first, "/v1/responses/$id", responseEditInput(1, "수정$n"), "PATCH")
                }
            }
            gate.countDown()
            val results = pending.map { it.get(20, TimeUnit.SECONDS) }
            assertEquals(listOf(200, 409), results.map { it.statusCode() }.sorted())
            error(results.single { it.statusCode() == 409 }, 409, "VERSION_CONFLICT")
            val accepted = body(results.single { it.statusCode() == 200 })["current"]["value"]
            assertEquals(accepted["body"].asText(), sql.queryForObject("SELECT body FROM app.response WHERE id=?", String::class.java, id))
            assertEquals(2, sql.queryForObject("SELECT version FROM app.response WHERE id=?", Int::class.java, id))
        } finally {
            gate.countDown()
            pool.shutdownNow()
            assertTrue(pool.awaitTermination(10, TimeUnit.SECONDS))
        }
    }

    /** 삭제는 인용과 활성 반응을 정리하고 작성자와 다른 사용자의 자식을 유지한다. */
    @Test
    fun responseDeletePayloadReactionAndChildren() {
        val owner = member()
        val other = member()
        val inactive = member()
        val story = story(owner.second)
        val quote = mapOf<String, Any?>("storyId" to story.first, "contentVersion" to "cv1:${story.second}:body", "start" to 0, "end" to 2, "text" to "본문")
        val create = responseCreateInput(quote = quote)
        val root = body(call(owner.first, "/v1/discussions/story/${story.first}/responses", create, "POST"))["current"]["value"]
        val id = UUID.fromString(root["id"].asText())
        val discussion = UUID.fromString(root["discussionId"].asText())
        val child = fixtureResponse(discussion, other.second, id)
        sql.update("UPDATE app.response SET reference_display=?::jsonb WHERE id=?", """{"baselineClaps":12,"dateLabel":"보관 날짜","evidenceRef":"synthetic"}""", id)
        sql.update("INSERT INTO app.response_reaction(actor_id,response_id,active,version) VALUES(?,?,true,3),(?,?,false,7)", other.second, id, inactive.second, id)
        val operation = UUID.randomUUID()
        val result = body(deleteResponse(owner.first, id, 1, operation))
        val value = result["current"]["value"]
        assertTrue(value["deleted"].asBoolean())
        assertTrue(value["body"].isNull && value["quote"].isNull && value["referenceClaps"].isNull)
        assertEquals(root["author"], value["author"])
        assertEquals(1, value["childCount"].asInt())
        assertEquals("보관 날짜", value["dateLabel"].asText())
        assertEquals(0, sql.queryForObject("SELECT count(*) FROM app.response_quote WHERE response_id=?", Int::class.java, id))
        assertEquals(4L, sql.queryForObject("SELECT version FROM app.response_reaction WHERE actor_id=? AND response_id=?", Long::class.java, other.second, id))
        assertEquals(7L, sql.queryForObject("SELECT version FROM app.response_reaction WHERE actor_id=? AND response_id=?", Long::class.java, inactive.second, id))
        assertEquals(0, sql.queryForObject("SELECT count(*) FROM app.response_reaction WHERE response_id=? AND active", Int::class.java, id))
        assertEquals(id.toString(), body(call(other.first, "/v1/responses/$child"))["ancestorIds"][0].asText())
        assertEquals(0, body(call(null, "/v1/discussions/story/${story.first}"))["rootCount"].asInt())
        assertEquals(1, body(call(null, "/v1/discussions/story/${story.first}/responses"))["items"].size())
        assertTrue(body(deleteResponse(owner.first, id, 1, operation))["replayed"].asBoolean())
        assertTrue(body(call(owner.first, "/v1/discussions/story/${story.first}/responses", create, "POST"))["current"]["value"]["deleted"].asBoolean())
        error(deleteResponse(owner.first, id, 2), 409, "RESPONSE_REMOVED")
        error(deleteResponse(owner.first, id, 2, operation), 409, "OPERATION_CONFLICT")
        error(call(owner.first, "/v1/responses/$id", responseEditInput(2), "PATCH"), 409, "RESPONSE_REMOVED")
    }

    /** 닫힘과 전체 숨김은 본인 삭제를 막지 않으며 개별 숨김과 상위 접근은 별도로 검사한다. */
    @Test
    fun responseDeleteStateAccessAndLeafConfirmation() {
        val owner = member()
        val writer = member()
        for (state in listOf("open", "closed", "hidden")) {
            val story = story(owner.second).first
            val discussion = fixtureDiscussion("story", story, state)
            val id = fixtureResponse(discussion, writer.second)
            error(deleteResponse(owner.first, id, 1), 403, "ACTION_NOT_ALLOWED")
            val result = body(deleteResponse(writer.first, id, 1))
            assertEquals(if (state == "hidden") "deleted" else "available", result["current"]["status"].asText())
            error(call(writer.first, "/v1/responses/$id"), 404, "RESOURCE_UNAVAILABLE")
            assertTrue(body(call(writer.first, "/v1/discussions/story/$story/responses"))["items"].isEmpty)
        }
        val discussion = fixtureDiscussion("story", story(owner.second).first)
        val hidden = fixtureResponse(discussion, writer.second, hidden = true)
        error(deleteResponse(writer.first, hidden, 1), 409, "RESPONSE_NOT_WRITABLE")
        val id = fixtureResponse(discussion, writer.second)
        body(block(writer.first, owner.second, 0, true))
        error(deleteResponse(writer.first, id, 1), 404, "RESOURCE_UNAVAILABLE")
        assertFalse(sql.queryForObject("SELECT deleted FROM app.response WHERE id=?", Boolean::class.java, id)!!)
    }

    /** 삭제 헤더는 중복과 비정규 숫자를 거절하며 본문 및 query 주입을 받지 않는다. */
    @Test
    fun responseDeleteTransportAndIdentity() {
        val owner = member()
        val id = fixtureResponse(fixtureDiscussion("story", story(owner.second).first), owner.second)
        val path = "/v1/responses/$id"
        val headers = mapOf("Idempotency-Key" to UUID.randomUUID().toString(), "X-Expected-Version" to "1")
        error(call(null, path, method = "DELETE", headers = headers), 401, "AUTH_REQUIRED")
        error(call(owner.first, path, method = "DELETE", headers = headers, signed = "bad"), 401, "AUTH_INVALID")
        error(call(authUser(), path, method = "DELETE", headers = headers), 409, "ACCOUNT_NOT_INITIALIZED")
        for (name in headers.keys) {
            error(call(owner.first, path, method = "DELETE", headers = headers - name), 400, "VALIDATION_FAILED")
            for (bad in listOf("", "null")) error(call(owner.first, path, method = "DELETE", headers = headers + (name to bad)), 400, "VALIDATION_FAILED")
            val request = HttpRequest.newBuilder(URI("http://127.0.0.1:$port$path")).header("Authorization", "Bearer ${token(owner.first)}").header("Idempotency-Key", headers.getValue("Idempotency-Key")).header("X-Expected-Version", "1").header(name, headers.getValue(name)).DELETE().build()
            error(client.send(request, HttpResponse.BodyHandlers.ofString()), 400, "VALIDATION_FAILED")
        }
        for (bad in listOf("01", "+1", "-1", "1.0", "1e0", "9007199254740992")) error(call(owner.first, path, method = "DELETE", headers = headers + ("X-Expected-Version" to bad)), 400, "VALIDATION_FAILED")
        error(call(owner.first, path, "{}", "DELETE", headers), 400, "VALIDATION_FAILED")
        error(call(owner.first, "$path?actor=${owner.second}", method = "DELETE", headers = headers), 400, "VALIDATION_FAILED")
        error(deleteResponse(owner.first, id, 0), 409, "VERSION_CONFLICT")
        body(deleteResponse(owner.first, id, 1))
    }

    /** 응답 및 토론과 활성 반응의 상한 중 하나라도 넘으면 모든 원문을 보존한다. */
    @Test
    fun responseDeleteCapsAndRollback() {
        val owner = member()
        val reactor = member()
        val discussion = fixtureDiscussion("story", story(owner.second).first)
        val id = fixtureResponse(discussion, owner.second)
        sql.update("INSERT INTO app.response_reaction(actor_id,response_id,active,version) VALUES(?,?,true,9007199254740991)", reactor.second, id)
        var before = discussionRows()
        error(deleteResponse(owner.first, id, 1), 409, "VERSION_EXHAUSTED")
        assertEquals(before, discussionRows())
        sql.update("UPDATE app.response_reaction SET version=9007199254740990 WHERE response_id=?", id)
        before = discussionRows()
        admin("REVOKE INSERT ON app.command_receipt FROM foundation_runtime")
        try {
            assertEquals(503, deleteResponse(owner.first, id, 1).statusCode())
        } finally {
            admin("GRANT INSERT ON app.command_receipt TO foundation_runtime")
        }
        assertEquals(before, discussionRows())
        sql.update("UPDATE app.response SET version=9007199254740990 WHERE id=?", id)
        sql.update("UPDATE app.discussion SET responses_version=9007199254740990 WHERE id=?", discussion)
        val operation = UUID.randomUUID()
        assertEquals(9007199254740991L, body(deleteResponse(owner.first, id, 9007199254740990, operation))["appliedVersion"].asLong())
        assertEquals(9007199254740991L, sql.queryForObject("SELECT version FROM app.response_reaction WHERE response_id=?", Long::class.java, id))
        assertTrue(body(deleteResponse(owner.first, id, 9007199254740990, operation))["replayed"].asBoolean())
        for (column in listOf("response", "discussion")) {
            val d = fixtureDiscussion("story", story(owner.second).first)
            val r = fixtureResponse(d, owner.second)
            if (column == "response") sql.update("UPDATE app.response SET version=9007199254740991 WHERE id=?", r) else sql.update("UPDATE app.discussion SET responses_version=9007199254740991 WHERE id=?", d)
            error(deleteResponse(owner.first, r, if (column == "response") 9007199254740991 else 1), 409, "VERSION_EXHAUSTED")
        }
    }

    /** 삭제 선행은 늦은 답글을 거절하고 답글 선행은 자식을 보존하는 삭제 자리로 확정된다. */
    @Test
    fun responseDeleteAndReplyRealLockOrder() {
        for (deleteFirst in listOf(true, false)) {
            val owner = member()
            val writer = member()
            val story = story(owner.second).first
            val discussion = fixtureDiscussion("story", story)
            val id = fixtureResponse(discussion, owner.second)
            val reply = responseCreateInput(parent = id)
            val results = if (deleteFirst) ordered("response", "UPDATE", "WHEN (NEW.deleted)", { deleteResponse(owner.first, id, 1) }, { call(writer.first, "/v1/discussions/story/$story/responses", reply, "POST") }) else ordered("response", "INSERT", "", { call(writer.first, "/v1/discussions/story/$story/responses", reply, "POST") }, { deleteResponse(owner.first, id, 1) })
            body(results.first)
            if (deleteFirst) error(results.second, 409, "RESPONSE_NOT_WRITABLE") else body(results.second)
            assertEquals(if (deleteFirst) 0 else 1, sql.queryForObject("SELECT count(*) FROM app.response WHERE parent_id=?", Int::class.java, id))
            assertTrue(sql.queryForObject("SELECT deleted FROM app.response WHERE id=?", Boolean::class.java, id)!!)
        }
    }

    /** 편집과 삭제의 동시 요청은 응답 버전으로 판정하고 동일 삭제는 한 번만 적용한다. */
    @Test
    fun responseDeleteEditAndDuplicateConcurrency() {
        val owner = member()
        val discussion = fixtureDiscussion("story", story(owner.second).first)
        val id = fixtureResponse(discussion, owner.second)
        val results = concurrent(owner.second, listOf({ call(owner.first, "/v1/responses/$id", responseEditInput(1), "PATCH") }, { deleteResponse(owner.first, id, 1) }))
        assertEquals(listOf(200, 409), results.map { it.statusCode() }.sorted())
        val second = fixtureResponse(discussion, owner.second)
        val operation = UUID.randomUUID()
        val repeated = concurrent(owner.second, listOf({ deleteResponse(owner.first, second, 1, operation) }, { deleteResponse(owner.first, second, 1, operation) }))
        assertEquals(1, repeated.map { body(it) }.count { !it["replayed"].asBoolean() })
        assertEquals(2, sql.queryForObject("SELECT version FROM app.response WHERE id=?", Int::class.java, second))
    }

    /** 기존 미래 시각은 편집과 삭제 receipt의 하한이며 같은 내용도 시각을 되돌리지 않는다. */
    @Test
    fun responseCommandTimeNeverMovesBackward() {
        val owner = member()
        val id = fixtureResponse(fixtureDiscussion("story", story(owner.second).first), owner.second)
        sql.update("UPDATE app.response SET created_at='2099-01-01T00:00:00Z',edited_at='2100-01-01T00:00:00Z' WHERE id=?", id)
        val editOperation = UUID.randomUUID()
        val edited = body(call(owner.first, "/v1/responses/$id", responseEditInput(1, operation = editOperation), "PATCH"))["current"]["value"]
        val floor = java.time.Instant.parse("2100-01-01T00:00:00Z")
        assertEquals(floor, java.time.Instant.parse(edited["editedAt"].asText()))
        val deleteOperation = UUID.randomUUID()
        body(deleteResponse(owner.first, id, 2, deleteOperation))
        for (operation in listOf(editOperation, deleteOperation)) assertEquals(floor, sql.queryForObject("SELECT completed_at FROM app.command_receipt WHERE actor_id=? AND operation_id=?", java.sql.Timestamp::class.java, owner.second, operation)!!.toInstant())
    }

    /** 원본 이후의 receipt와 결과 조립 및 지연 commit 실패는 세 명령 모두 전체 롤백한다. */
    @Test
    fun responseCommandFailurePointsRollbackAndRecover() {
        for (action in listOf("create", "edit", "delete")) {
            for (phase in listOf("receipt", "projection", "commit")) {
                val owner = member()
                val article = story(owner.second)
                val discussion = if (action == "create") null else fixtureDiscussion("story", article.first)
                val id = discussion?.let { fixtureResponse(it, owner.second) }
                if (id != null) sql.update("INSERT INTO app.response_quote(response_id,story_id,revision_id,representation,start_utf16,end_utf16,text) VALUES(?,?,?,'body',0,2,'본문')", id, article.first, article.second)
                val operation = UUID.randomUUID()
                val input = if (action == "create") responseCreateInput(operation, quote = mapOf("storyId" to article.first, "contentVersion" to "cv1:${article.second}:body", "start" to 0, "end" to 2, "text" to "본문")) else responseEditInput(1, operation = operation)
                val before = discussionRows()
                val effect = if (phase == "projection") "REVOKE SELECT ON app.response_reaction FROM foundation_runtime; RETURN NEW;" else "RAISE EXCEPTION USING ERRCODE=''23514'', MESSAGE=''synthetic response failure'';"
                admin("CREATE FUNCTION app.response_reject() RETURNS trigger LANGUAGE plpgsql SECURITY DEFINER SET search_path=pg_catalog AS 'BEGIN $effect END'")
                val trigger = if (phase == "commit") "CREATE CONSTRAINT TRIGGER response_reject AFTER INSERT ON app.command_receipt DEFERRABLE INITIALLY DEFERRED" else "CREATE TRIGGER response_reject ${if (phase == "projection") "AFTER" else "BEFORE"} INSERT ON app.command_receipt"
                admin("$trigger FOR EACH ROW WHEN (NEW.command_kind='community.response.$action') EXECUTE FUNCTION app.response_reject()")
                /** 같은 입력의 재확인은 실패 명령에 새 식별자를 붙이지 않는다. */
                fun execute(): HttpResponse<String> = when (action) {
                    "create" -> call(owner.first, "/v1/discussions/story/${article.first}/responses", input, "POST")
                    "edit" -> call(owner.first, "/v1/responses/$id", input, "PATCH")
                    else -> deleteResponse(owner.first, checkNotNull(id), 1, operation)
                }
                try {
                    error(execute(), if (phase == "projection") 503 else 500, if (phase == "projection") "COUNT_UNAVAILABLE" else "INTERNAL_ERROR")
                    assertTrue(sql.queryForObject("SELECT has_table_privilege('foundation_runtime','app.response_reaction','SELECT')", Boolean::class.java)!!)
                } finally {
                    admin("DROP TRIGGER response_reject ON app.command_receipt; DROP FUNCTION app.response_reject(); GRANT SELECT ON app.response_reaction TO foundation_runtime")
                }
                assertEquals(before, discussionRows())
                assertFalse(body(execute())["replayed"].asBoolean())
                assertTrue(body(execute())["replayed"].asBoolean())
            }
        }
    }

    /** 세 본문과 네 설명의 실제 선택 표현을 인용하며 공백과 비선택 영역은 저장하지 않는다. */
    @Test
    fun responseQuotesAcrossRepresentationsAndSelectionBoundaries() {
        val user = member()
        val written = story(user.second, "written", """{"schemaVersion":3,"version":0,"title":"제목","body":"8. 첫 😀\n99. 둘째\n• 항목","blocks":["numbered","numbered","bullet"],"marks":[],"images":[],"mentions":[]}""", "{}")
        val leveled = story(user.second, "leveled", """{"facts":["사실 😀",""],"interpretation":["해석"]}""", "{}")
        for (article in listOf(written, leveled)) {
            val selection = body(call(user.first, "/v1/stories/${article.first}"))["selection"]
            val text = if (article == leveled) "사실 😀" else selection["text"].asText()
            if (article == leveled) error(call(user.first, "/v1/discussions/story/${article.first}/responses", responseCreateInput(quote = responseQuote(article, selection["text"].asText())), "POST"), 409, "PASSAGE_CHANGED")
            val result = body(call(user.first, "/v1/discussions/story/${article.first}/responses", responseCreateInput(quote = responseQuote(article, text)), "POST"))
            assertEquals(text, result["current"]["value"]["quote"]["text"].asText())
        }
        for (level in listOf("elementary", "middle", "high", "adult")) {
            sql.update("INSERT INTO app.level_content(revision_id,level,paragraphs,example,content_hash) VALUES(?,?,ARRAY['설명 😀','둘째'],?,decode(repeat('00',32),'hex'))", leveled.second, level, if (level == "adult") "" else "예시")
            val explanation = body(call(user.first, "/v1/stories/${leveled.first}/explanations/$level?revisionId=${leveled.second}"))
            val text = explanation["selection"]["text"].asText()
            assertEquals(explanation["contentVersion"], body(call(user.first, "/v1/discussions/story/${leveled.first}/responses", responseCreateInput(quote = responseQuote(leveled, text, level)), "POST"))["current"]["value"]["quote"]["contentVersion"])
        }
        for (block in listOf("""{"kind":"divider"}""", """{"kind":"missing"}""", """{"kind":"image","assetId":null,"bundleKey":"synthetic/cover","description":"사진","caption":"설명","width":10,"height":20}""")) {
            val article = story(user.second, payload = """{"blocks":[{"kind":"text","text":"앞","bold":false,"highlight":null},$block,{"kind":"text","text":"뒤","bold":false,"highlight":null}]}""")
            val selection = body(call(user.first, "/v1/stories/${article.first}"))["selection"]
            error(call(user.first, "/v1/discussions/story/${article.first}/responses", responseCreateInput(quote = responseQuote(article, selection["text"].asText())), "POST"), 409, "PASSAGE_CHANGED")
        }
        val policy = story(user.second, personal = false)
        error(call(user.first, "/v1/discussions/story/${policy.first}/responses", responseCreateInput(quote = responseQuote(policy, "본문")), "POST"), 403, "ACTION_NOT_ALLOWED")
        val summary = story(user.second, payload = """{"blocks":[]}""", presentation = """{"bodyCoverage":"summaryOnly","subtitle":"요약"}""")
        body(call(user.first, "/v1/discussions/story/${summary.first}/responses", responseCreateInput(quote = responseQuote(summary, "요약")), "POST"))
        val empty = story(user.second, payload = """{"blocks":[]}""")
        error(call(user.first, "/v1/discussions/story/${empty.first}/responses", responseCreateInput(quote = responseQuote(empty, "본문")), "POST"), 409, "PASSAGE_CHANGED")
        val reference = story(user.second, payload = """{"blocks":[{"kind":"text","text":"가 😀","bold":false,"highlight":null},{"kind":"text","text":"끝","bold":false,"highlight":null}]}""")
        val good = responseQuote(reference, "가 😀\n\n끝")
        body(call(user.first, "/v1/discussions/story/${reference.first}/responses", responseCreateInput(quote = good), "POST"))
        for (quote in listOf(good + ("text" to "가 😀\n\n끝"), responseQuote(reference, "x", start = 4), responseQuote(reference, "\n\n끝", start = 5), responseQuote(reference, "가 😀\n"))) error(call(user.first, "/v1/discussions/story/${reference.first}/responses", responseCreateInput(quote = quote), "POST"), 409, "PASSAGE_CHANGED")
        error(call(user.first, "/v1/discussions/list/${fixtureList(user.second)}/responses", responseCreateInput(quote = good), "POST"), 400, "VALIDATION_FAILED")
        assertEquals(0, count("app.highlight", "owner_id", user.second))
    }

    /** revision 교체 잠금을 기다린 구절 작성은 잠금 후 새 본문에서 옛 표현을 거절한다. */
    @Test
    fun responseQuoteWaitsForRevisionCommit() {
        val user = member()
        val article = story(user.second)
        val replacement = UUID.randomUUID()
        val path = "/v1/discussions/story/${article.first}/responses"
        val old = responseCreateInput(quote = responseQuote(article, "본문"))
        val prior = body(call(user.first, path, old, "POST"))["current"]["value"]["id"]
        val pool = Executors.newSingleThreadExecutor()
        try {
            db.admin().use { guard ->
                guard.autoCommit = false
                try {
                    guard.createStatement().use { statement ->
                        statement.execute("INSERT INTO app.published_revision(id,story_id,revision_number,kind,title,payload,presentation,content_hash,reading_minutes) VALUES('$replacement','${article.first}',2,'reference','새 제목','{\"blocks\":[{\"kind\":\"text\",\"text\":\"새 본문\",\"bold\":false,\"highlight\":null}]}','{\"bodyCoverage\":\"captured\"}',decode(repeat('00',32),'hex'),1)")
                        statement.execute("UPDATE app.story SET current_revision_id='$replacement' WHERE id='${article.first}'")
                    }
                    val pending = pool.submit<HttpResponse<String>> { call(user.first, path, responseCreateInput(quote = responseQuote(article, "본문")), "POST") }
                    awaitLocks(guard, 1)
                    assertFalse(pending.isDone)
                    guard.commit()
                    error(pending.get(15, TimeUnit.SECONDS), 409, "PASSAGE_CHANGED")
                } finally {
                    guard.rollback()
                }
            }
        } finally {
            pool.shutdownNow()
            assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS))
        }
        assertEquals(prior, body(call(user.first, path, old, "POST"))["current"]["value"]["id"])
        body(call(user.first, path, responseCreateInput(quote = responseQuote(article.first to replacement, "새 본문")), "POST"))
        assertEquals(2, sql.queryForObject("SELECT count(*) FROM app.response_quote WHERE story_id=?", Int::class.java, article.first))
    }

    /** 서로 다른 작성자가 최초 대상 잠금에 함께 대기해도 토론은 하나만 생성된다. */
    @Test
    fun responseFirstDiscussionAcrossActors() {
        for (kind in listOf("story", "list")) {
            val owner = member()
            val writers = listOf(member(), member())
            val id = if (kind == "story") story(owner.second).first else fixtureList(owner.second)
            val pool = Executors.newFixedThreadPool(2)
            try {
                db.admin().use { guard ->
                    guard.autoCommit = false
                    try {
                        guard.createStatement().use { it.execute("SELECT id FROM app.${if (kind == "story") "story" else "story_list"} WHERE id='$id' FOR NO KEY UPDATE") }
                        val pending = writers.map { user -> pool.submit<HttpResponse<String>> { call(user.first, "/v1/discussions/$kind/$id/responses", responseCreateInput(), "POST") } }
                        awaitLocks(guard, 2)
                        assertTrue(pending.none { it.isDone })
                        guard.commit()
                        val values = pending.map { body(it.get(15, TimeUnit.SECONDS))["current"]["value"] }
                        assertEquals(1, values.map { it["discussionId"] }.toSet().size)
                        assertEquals(2, values.map { it["id"] }.toSet().size)
                    } finally {
                        guard.rollback()
                    }
                }
            } finally {
                pool.shutdownNow()
                assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS))
            }
            val view = body(call(null, "/v1/discussions/$kind/$id"))
            assertEquals(1, view["version"].asInt())
            assertEquals(2, view["responsesVersion"].asInt())
            assertEquals(2, view["rootCount"].asInt())
        }
    }

    /** 같은 operation의 동시 동일 입력과 다른 입력을 명령 종류별로 분리한다. */
    @Test
    fun responseOperationConcurrencyAndIsolation() {
        for (action in listOf("create", "edit", "delete")) {
            for (different in listOf(false, true)) {
                val user = member()
                val story = story(user.second).first
                val id = fixtureResponse(fixtureDiscussion("story", story), user.second)
                val alternate = fixtureResponse(checkNotNull(sql.queryForObject("SELECT discussion_id FROM app.response WHERE id=?", UUID::class.java, id)), user.second)
                val operation = UUID.randomUUID()

                /** 동시 요청은 같은 operation과 다른 정규 입력의 충돌을 실제 actor 잠금에서 확인한다. */
                fun execute(second: Boolean): HttpResponse<String> = when (action) {
                    "create" -> call(user.first, "/v1/discussions/story/$story/responses", responseCreateInput(operation, if (second && different) "다른 응답" else "동일 응답"), "POST")
                    "edit" -> call(user.first, "/v1/responses/$id", responseEditInput(1, if (second && different) "다른 편집" else "동일 편집", operation), "PATCH")
                    else -> deleteResponse(user.first, if (second && different) alternate else id, 1, operation)
                }
                val results = concurrent(user.second, listOf({ execute(false) }, { execute(true) }))
                assertEquals(if (different) listOf(200, 409) else listOf(200, 200), results.map { it.statusCode() }.sorted())
                if (different) error(results.first { it.statusCode() == 409 }, 409, "OPERATION_CONFLICT") else assertEquals(1, results.map { body(it) }.count { !it["replayed"].asBoolean() })
            }
        }
        val user = member()
        val other = member()
        val story = story(user.second).first
        val operation = UUID.randomUUID()
        val create = responseCreateInput(operation)
        val path = "/v1/discussions/story/$story/responses"
        val id = UUID.fromString(body(call(user.first, path, create, "POST"))["current"]["value"]["id"].asText())
        body(call(other.first, path, create, "POST"))
        body(call(user.first, "/v1/responses/$id", responseEditInput(1, operation = operation), "PATCH"))
        body(deleteResponse(user.first, id, 2, operation))
        assertEquals(3, sql.queryForObject("SELECT count(*) FROM app.command_receipt WHERE actor_id=? AND operation_id=?", Int::class.java, user.second, operation))
    }

    /** 작성과 편집은 먼저 확정된 닫힘과 전체 숨김을 실제 잠금 대기 뒤 다시 검사한다. */
    @Test
    fun responseWriteWaitsForDiscussionState() {
        for (action in listOf("create", "edit")) {
            for (state in listOf("closed", "hidden")) {
                val user = member()
                val article = story(user.second).first
                val discussion = fixtureDiscussion("story", article)
                val id = fixtureResponse(discussion, user.second)
                val pool = Executors.newSingleThreadExecutor()
                try {
                    db.admin().use { guard ->
                        guard.autoCommit = false
                        try {
                            guard.prepareStatement("UPDATE app.discussion SET state=?,version=version+1 WHERE id=?").use {
                                it.setString(1, state)
                                it.setObject(2, discussion)
                                it.executeUpdate()
                            }
                            val pending = pool.submit<HttpResponse<String>> { if (action == "create") call(user.first, "/v1/discussions/story/$article/responses", responseCreateInput(), "POST") else call(user.first, "/v1/responses/$id", responseEditInput(1), "PATCH") }
                            awaitLocks(guard, 1)
                            assertFalse(pending.isDone)
                            guard.commit()
                            error(pending.get(15, TimeUnit.SECONDS), 409, "RESPONSE_NOT_WRITABLE")
                        } finally {
                            guard.rollback()
                        }
                    }
                } finally {
                    pool.shutdownNow()
                    assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS))
                }
                assertEquals(1, sql.queryForObject("SELECT count(*) FROM app.response WHERE discussion_id=?", Int::class.java, discussion))
                assertEquals(1, sql.queryForObject("SELECT version FROM app.response WHERE id=?", Int::class.java, id))
            }
        }
    }

    /** 공개 철회와 삭제 및 본인 Block 선행은 새 응답 명령을 막고 기존 성공의 공개만 제한한다. */
    @Test
    fun responseCommandsWaitForAccessRevocation() {
        for (mode in listOf("block", "private", "delete")) {
            for (action in listOf("create", "edit", "delete")) {
                val owner = member()
                val user = member()
                val kind = if (mode == "block") "story" else "list"
                val target = if (kind == "story") story(owner.second).first else fixtureList(owner.second)
                val path = "/v1/discussions/$kind/$target/responses"
                val initial = responseCreateInput()
                val id = UUID.fromString(body(call(user.first, path, initial, "POST"))["current"]["value"]["id"].asText())
                val operation = UUID.randomUUID()
                val edit = responseEditInput(1, operation = operation)
                if (action == "edit") body(call(user.first, "/v1/responses/$id", edit, "PATCH"))
                if (action == "delete") body(deleteResponse(user.first, id, 1, operation))
                val results = ordered(if (mode == "block") "block" else "story_list", if (mode == "block") "INSERT" else "UPDATE", "", {
                    when (mode) {
                        "block" -> block(user.first, owner.second, 0, true)
                        "private" -> visibility(owner.first, target, 1, "private")
                        else -> deleteList(owner.first, target, 1)
                    }
                }, {
                    when (action) {
                        "create" -> call(user.first, path, responseCreateInput(), "POST")
                        "edit" -> call(user.first, "/v1/responses/$id", responseEditInput(2), "PATCH")
                        else -> deleteResponse(user.first, id, 2)
                    }
                })
                body(results.first)
                error(results.second, 404, "RESOURCE_UNAVAILABLE")
                val replay = when (action) {
                    "create" -> call(user.first, path, initial, "POST")
                    "edit" -> call(user.first, "/v1/responses/$id", edit, "PATCH")
                    else -> deleteResponse(user.first, id, 1, operation)
                }
                assertEquals("unavailable", body(replay)["current"]["status"].asText())
                assertEquals(1, sql.queryForObject("SELECT count(*) FROM app.response r JOIN app.discussion d ON d.id=r.discussion_id WHERE d.${if (kind == "story") "story_id" else "list_id"}=?", Int::class.java, target))
            }
        }
    }

    /** 삭제는 먼저 확정된 반응 변경을 잠금 뒤 읽고 그 활성 버전을 한 번만 종료한다. */
    @Test
    fun responseDeleteWaitsForReactionSourceChange() {
        val owner = member()
        val reactor = member()
        val discussion = fixtureDiscussion("story", story(owner.second).first)
        val id = fixtureResponse(discussion, owner.second)
        sql.update("INSERT INTO app.response_reaction(actor_id,response_id,active) VALUES(?,?,false)", reactor.second, id)
        val pool = Executors.newSingleThreadExecutor()
        try {
            db.admin().use { guard ->
                guard.autoCommit = false
                try {
                    guard.createStatement().use {
                        it.execute("SELECT id FROM app.discussion WHERE id='$discussion' FOR NO KEY UPDATE")
                        it.execute("UPDATE app.response_reaction SET active=true,version=version+1 WHERE response_id='$id'")
                    }
                    val pending = pool.submit<HttpResponse<String>> { deleteResponse(owner.first, id, 1) }
                    awaitLocks(guard, 1)
                    assertFalse(pending.isDone)
                    guard.commit()
                    body(pending.get(15, TimeUnit.SECONDS))
                } finally {
                    guard.rollback()
                }
            }
        } finally {
            pool.shutdownNow()
            assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS))
        }
        assertEquals(3L, sql.queryForObject("SELECT version FROM app.response_reaction WHERE response_id=?", Long::class.java, id))
        assertFalse(sql.queryForObject("SELECT active FROM app.response_reaction WHERE response_id=?", Boolean::class.java, id)!!)
    }

    /** 실제 명령과 겹친 루트 및 답글 조회는 이전 snapshot을 끝까지 유지하고 다음 페이지를 무효화한다. */
    @Test
    fun responseQueriesOverlapActualCommands() {
        for (replies in listOf(false, true)) {
            for (action in listOf("create", "edit", "delete")) {
                val user = member()
                val article = story(user.second).first
                val discussion = fixtureDiscussion("story", article)
                val parent = if (replies) fixtureResponse(discussion, user.second) else null
                val first = fixtureResponse(discussion, user.second, parent)
                fixtureResponse(discussion, user.second, parent)
                val path = if (replies) "/v1/responses/$parent/replies?limit=1" else "/v1/discussions/story/$article/responses?sort=recent&limit=1"
                val before = body(call(user.first, path))
                val ready = java.util.concurrent.CountDownLatch(1)
                val release = java.util.concurrent.CountDownLatch(1)
                val pool = Executors.newSingleThreadExecutor()
                try {
                    com.kostolany.reading.ReadingJdbcObservation.beforeNextQuery.set(
                        "WITH RECURSIVE excluded" to {
                            ready.countDown()
                            check(release.await(15, TimeUnit.SECONDS))
                        },
                    )
                    val pending = pool.submit<HttpResponse<String>> { call(user.first, path) }
                    assertTrue(ready.await(5, TimeUnit.SECONDS))
                    assertFalse(pending.isDone)
                    val changed = when (action) {
                        "create" -> call(user.first, "/v1/discussions/story/$article/responses", responseCreateInput(parent = parent), "POST")
                        "edit" -> call(user.first, "/v1/responses/$first", responseEditInput(1), "PATCH")
                        else -> deleteResponse(user.first, first, 1)
                    }
                    body(changed)
                    release.countDown()
                    assertEquals(before, body(pending.get(15, TimeUnit.SECONDS)))
                    error(call(user.first, "$path&cursor=${before["nextCursor"].asText()}"), 409, "COLLECTION_CHANGED")
                    assertTrue(before["snapshot"] != body(call(user.first, path))["snapshot"])
                } finally {
                    release.countDown()
                    com.kostolany.reading.ReadingJdbcObservation.beforeNextQuery.set(null)
                    pool.shutdownNow()
                    assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS))
                }
            }
        }
    }

    /** 새 댓글과 삭제는 카드의 실제 루트 수에 연결하고 보관 수와 답글을 중복 합산하지 않는다. */
    @Test
    fun responseCommandsConnectCardsCountsAndCurrentMetadata() {
        val user = member()
        val base = story(user.second).first
        val article = story(user.second, presentation = """{"bodyCoverage":"captured","interactionLabels":{"claps":12,"roots":90,"evidenceRef":"synthetic"}}""").first
        val list = fixtureList(user.second)
        body(add(user.first, list, article, 1))
        sql.update("INSERT INTO app.discovery_placement(id,context_kind,context_story_id,slot,target_kind,story_id,position) VALUES(?,'story',?,'related','story',?,0)", UUID.randomUUID(), base, article)
        val path = "/v1/discussions/story/$article/responses"
        val root = body(call(user.first, path, responseCreateInput(), "POST"))["current"]["value"]
        val id = UUID.fromString(root["id"].asText())
        val child = body(call(user.first, path, responseCreateInput(parent = id), "POST"))["current"]["value"]
        sql.update("UPDATE app.response SET reference_display='{\"dateLabel\":\"보관 날짜\",\"excerptOnly\":true,\"baselineClaps\":900,\"evidenceRef\":\"synthetic\"}',relevance=30 WHERE id=?", id)
        val edited = body(call(user.first, "/v1/responses/$id", responseEditInput(1), "PATCH"))["current"]["value"]
        assertTrue(edited["dateLabel"].isNull)
        assertEquals(900, edited["referenceClaps"].asInt())
        assertEquals(30, edited["relevance"].asInt())
        for (deleted in listOf(false, true)) {
            if (deleted) body(deleteResponse(user.first, id, 2))
            val related = body(call(null, "/v1/stories/$base/related-stories?section=related"))["items"][0]
            val stored = body(call(null, "/v1/lists/$list/items"))["items"][0]["story"]
            for (card in listOf(related, stored)) {
                assertEquals(if (deleted) 0 else 1, card["rootResponses"].asInt())
                assertEquals(90, card["referenceDisplay"]["roots"].asInt())
            }
        }
        assertEquals(id.toString(), body(call(null, "/v1/responses/${child["id"].asText()}"))["ancestorIds"][0].asText())
        assertEquals(root["createdAt"], edited["createdAt"])
    }

    /** 신원과 전송 정책은 세 명령에 공통 적용되고 별도 scope 입력을 요구하지 않는다. */
    @Test
    fun responseCommandsAuthenticationAndTransport() {
        val user = member()
        val article = story(user.second).first
        val id = fixtureResponse(fixtureDiscussion("story", article), user.second)
        for (action in listOf("create", "edit", "delete")) {
            val path = if (action == "create") "/v1/discussions/story/$article/responses" else "/v1/responses/$id"
            val method = when (action) {
                "create" -> "POST"
                "edit" -> "PATCH"
                else -> "DELETE"
            }
            val input = when (action) {
                "create" -> responseCreateInput()
                "edit" -> responseEditInput(1)
                else -> null
            }
            val headers = if (action == "delete") mapOf("Idempotency-Key" to UUID.randomUUID().toString(), "X-Expected-Version" to "1") else emptyMap()
            error(call(authUser(), path, input, method, headers), 409, "ACCOUNT_NOT_INITIALIZED")
            for (kind in listOf("service", "anonymous", "missingSession", "badSession")) assertTrue(call(user.first, path, input, method, headers, token(user.first, kind)).statusCode() in setOf(401, 403))
            error(call(user.first, path, input, method, headers, "bad"), 401, "AUTH_INVALID")
            error(call(null, path, input, method, headers), 401, "AUTH_REQUIRED")
            error(call(user.first, "$path?owner=x&owner=x", input, method, headers), 400, "VALIDATION_FAILED")
            error(call(user.first, path.replace(if (action == "create") article.toString() else id.toString(), "bad"), input, method, headers), 400, "VALIDATION_FAILED")
            if (input != null) {
                val oversized = if (action == "create") responseCreateInput(text = "x".repeat(65536)) else responseEditInput(1, "x".repeat(65536))
                error(call(user.first, path, oversized, method), 413, "PAYLOAD_TOO_LARGE")
                val request = HttpRequest.newBuilder(URI("http://127.0.0.1:$port$path")).header("Authorization", "Bearer ${token(user.first)}").header("Content-Type", "text/plain").method(method, HttpRequest.BodyPublishers.ofString(input)).build()
                error(client.send(request, HttpResponse.BodyHandlers.ofString()), 415, "UNSUPPORTED_MEDIA_TYPE")
            }
        }
    }

    /** 원문과 개인 저장 자료 및 알림과 측정 원본은 응답 명령으로 변경하지 않는다. */
    @Test
    fun responseCommandsPreserveBusinessDataAndPublicationAccess() {
        val user = member()
        val author = member()
        val article = story(author.second)
        val reading = UUID.fromString(body(call(user.first, "/v1/me/lists"))["items"][0]["id"].asText())
        val item = body(add(user.first, reading, article.first, 1))["current"]["value"]["item"]
        body(note(user.first, reading, article.first, UUID.fromString(item["incarnation"].asText()), 1, "보존 메모"))
        body(highlight(user.first, highlightInput(article, 0)))
        body(visit(user.first, historyContext(user.first, article.first)))
        val lifetime = scope(user.first)
        body(call(user.first, "/v1/me/hidden-stories/${article.first}", """{"operationId":"${UUID.randomUUID()}","expectedVersion":0,"hidden":true,"scopeId":"$lifetime"}"""))
        body(call(user.first, "/v1/me/mutes/writer/${author.second}", """{"operationId":"${UUID.randomUUID()}","expectedVersion":0,"muted":true}"""))
        val tables = listOf("app_user", "profile", "reading_preference", "display_preference", "onboarding_progress", "story", "published_revision", "story_list", "list_item", "list_item_removal", "saved_list", "library_undo_scope", "follow", "mute", "block", "hidden_story", "highlight", "reading_history", "history_story_boundary", "library_user_state", "measurement_receipt", "recognized_measurement", "clap_contribution", "notification_preference", "notification", "delivery_attempt", "notification_account_state")
        val before = tables.associateWith { table -> sql.queryForObject("SELECT coalesce(jsonb_agg(to_jsonb(t) ORDER BY to_jsonb(t)::text),'[]'::jsonb)::text FROM app.$table t", String::class.java) }
        val path = "/v1/discussions/story/${article.first}/responses"
        val id = UUID.fromString(body(call(user.first, path, responseCreateInput(), "POST"))["current"]["value"]["id"].asText())
        body(call(user.first, "/v1/responses/$id", responseEditInput(1), "PATCH"))
        body(deleteResponse(user.first, id, 2))
        assertEquals(before, tables.associateWith { table -> sql.queryForObject("SELECT coalesce(jsonb_agg(to_jsonb(t) ORDER BY to_jsonb(t)::text),'[]'::jsonb)::text FROM app.$table t", String::class.java) })
        val publication = UUID.randomUUID()
        val list = UUID.randomUUID()
        sql.update("INSERT INTO app.publication(id,name,handle) VALUES(?,'합성 출판',?)", publication, "response-$publication")
        sql.update("INSERT INTO app.story_list(id,owner_publication_id,kind,name,name_key,description,visibility) VALUES(?,?,'custom','출판 목록','출판 목록','','public')", list, publication)
        val response = body(call(user.first, "/v1/discussions/list/$list/responses", responseCreateInput(), "POST"))["current"]["value"]
        assertFalse(body(call(user.first, "/v1/discussions/list/$list"))["canManage"].asBoolean())
        body(deleteResponse(user.first, UUID.fromString(response["id"].asText()), 1))
    }

    /** 응답 미소비 뒤 같은 명령을 재전송해 확정 ID와 최신 값을 복구하며 socket 단절로 표현하지 않는다. */
    @Test
    fun responseDiscardedBodiesRecoverCommittedResults() {
        val user = member()
        val article = story(user.second).first
        val path = "/v1/discussions/story/$article/responses"
        val operation = UUID.randomUUID()
        val input = responseCreateInput(operation)
        val request = HttpRequest.newBuilder(URI("http://127.0.0.1:$port$path")).header("Authorization", "Bearer ${token(user.first)}").header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(input)).build()
        assertEquals(200, client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode())
        val id = checkNotNull(sql.queryForObject("SELECT result_id FROM app.command_receipt WHERE actor_id=? AND command_kind='community.response.create' AND operation_id=?", UUID::class.java, user.second, operation))
        assertEquals(id.toString(), body(call(user.first, path, input, "POST"))["current"]["value"]["id"].asText())
        val edit = responseEditInput(1)
        val editRequest = HttpRequest.newBuilder(URI("http://127.0.0.1:$port/v1/responses/$id")).header("Authorization", "Bearer ${token(user.first)}").header("Content-Type", "application/json").method("PATCH", HttpRequest.BodyPublishers.ofString(edit)).build()
        assertEquals(200, client.send(editRequest, HttpResponse.BodyHandlers.discarding()).statusCode())
        assertTrue(body(call(user.first, "/v1/responses/$id", edit, "PATCH"))["replayed"].asBoolean())
        val deletion = UUID.randomUUID()
        val deleteRequest = HttpRequest.newBuilder(URI("http://127.0.0.1:$port/v1/responses/$id")).header("Authorization", "Bearer ${token(user.first)}").header("Idempotency-Key", deletion.toString()).header("X-Expected-Version", "2").DELETE().build()
        assertEquals(200, client.send(deleteRequest, HttpResponse.BodyHandlers.discarding()).statusCode())
        assertTrue(body(deleteResponse(user.first, id, 2, deletion))["replayed"].asBoolean())
        assertTrue(body(call(user.first, path, input, "POST"))["current"]["value"]["deleted"].asBoolean())
    }

    /** 제한된 DB 재시도와 잠금 timeout은 최초 토론 및 응답을 부분 저장하지 않는다. */
    @Test
    fun responseRetryBudgetAndLockTimeout() {
        for (state in listOf("40P01", "40001")) {
            for (always in listOf(false, true)) {
                val user = member()
                val article = story(user.second).first
                val input = responseCreateInput()
                val path = "/v1/discussions/story/$article/responses"
                admin("CREATE SEQUENCE app.response_retry_attempt; CREATE FUNCTION app.response_retry() RETURNS trigger LANGUAGE plpgsql SECURITY DEFINER AS 'BEGIN IF nextval(''app.response_retry_attempt'') <= ${if (always) 2 else 1} THEN RAISE EXCEPTION USING ERRCODE=''$state'', MESSAGE=''synthetic retry''; END IF; RETURN NEW; END'; CREATE TRIGGER response_retry BEFORE INSERT ON app.response FOR EACH ROW EXECUTE FUNCTION app.response_retry()")
                try {
                    val result = call(user.first, path, input, "POST")
                    if (always) {
                        error(result, 503, "WRITE_RETRY_REQUIRED")
                        assertEquals(0, sql.queryForObject("SELECT count(*) FROM app.discussion WHERE story_id=?", Int::class.java, article))
                    } else {
                        body(result)
                    }
                    db.admin().use { c ->
                        c.createStatement().use { q ->
                            q.executeQuery("SELECT last_value FROM app.response_retry_attempt").use { r ->
                                assertTrue(r.next())
                                assertEquals(2, r.getInt(1))
                            }
                        }
                    }
                } finally {
                    admin("DROP TRIGGER response_retry ON app.response; DROP FUNCTION app.response_retry(); DROP SEQUENCE app.response_retry_attempt")
                }
                assertEquals(!always, body(call(user.first, path, input, "POST"))["replayed"].asBoolean())
            }
        }
        val user = member()
        val article = story(user.second).first
        val input = responseCreateInput()
        val path = "/v1/discussions/story/$article/responses"
        db.admin().use { guard ->
            guard.autoCommit = false
            try {
                guard.createStatement().use { it.execute("SELECT id FROM app.story WHERE id='$article' FOR NO KEY UPDATE") }
                error(call(user.first, path, input, "POST"), 503, "WRITE_RETRY_REQUIRED")
                assertEquals(0, sql.queryForObject("SELECT count(*) FROM app.discussion WHERE story_id=?", Int::class.java, article))
            } finally {
                guard.rollback()
            }
        }
        assertFalse(body(call(user.first, path, input, "POST"))["replayed"].asBoolean())
    }

    /** 직접 부모 차단과 조상 표시를 구분하고 trim한 명령 지문은 대상별로 결속한다. */
    @Test
    fun responseReplyBlockAndNormalizedReplay() {
        val owner = member()
        val reader = member()
        val writer = member()
        val article = story(owner.second).first
        val discussion = fixtureDiscussion("story", article)
        val ancestor = fixtureResponse(discussion, writer.second)
        val parent = fixtureResponse(discussion, owner.second, ancestor)
        val path = "/v1/discussions/story/$article/responses"
        body(block(reader.first, writer.second, 0, true))
        error(call(reader.first, path, responseCreateInput(parent = ancestor), "POST"), 403, "ACTION_NOT_ALLOWED")
        val operation = UUID.randomUUID()
        val created = body(call(reader.first, path, responseCreateInput(operation, "\uFEFF  가\n본문  \u00a0", parent), "POST"))
        val replay = body(call(reader.first, path, responseCreateInput(operation, "가\n본문", parent), "POST"))
        assertTrue(replay["replayed"].asBoolean())
        assertEquals(created["current"]["value"]["id"], replay["current"]["value"]["id"])
        assertEquals("가\n본문", replay["current"]["value"]["body"].asText())
        error(call(reader.first, "/v1/discussions/story/${story(owner.second).first}/responses", responseCreateInput(operation, "가\n본문", parent), "POST"), 409, "OPERATION_CONFLICT")
        body(block(owner.first, writer.second, 0, true))
        error(call(owner.first, path, responseCreateInput(parent = parent), "POST"), 409, "RESPONSE_NOT_WRITABLE")
        assertEquals(parent.toString(), body(call(reader.first, path, responseCreateInput(parent = parent), "POST"))["current"]["value"]["parentId"].asText())
    }

    /** 비활성 반응의 최대 버전은 삭제를 막지 않고 최소 표식을 그대로 보존한다. */
    @Test
    fun responseDeletePreservesInactiveReactionAtMaximum() {
        val writer = member()
        val reactor = member()
        val discussion = fixtureDiscussion("story", story(writer.second).first)
        val id = fixtureResponse(discussion, writer.second)
        sql.update("INSERT INTO app.response_reaction(actor_id,response_id,active,version) VALUES(?,?,false,9007199254740991)", reactor.second, id)
        val before = sql.queryForObject("SELECT to_jsonb(r)::text FROM app.response_reaction r WHERE response_id=?", String::class.java, id)
        val operation = UUID.randomUUID()
        assertTrue(body(deleteResponse(writer.first, id, 1, operation))["current"]["value"]["deleted"].asBoolean())
        assertTrue(body(deleteResponse(writer.first, id, 1, operation))["replayed"].asBoolean())
        assertEquals(before, sql.queryForObject("SELECT to_jsonb(r)::text FROM app.response_reaction r WHERE response_id=?", String::class.java, id))
    }

    /** FE가 보존하는 마지막 NEL 앞의 공백은 저장 본문과 멱등 지문에서도 구분한다. */
    @Test
    fun responseBodyBoundaryPreservesTextAndFingerprint() {
        val user = member()
        val text = "본문 \u0085"
        val article = story(user.second, payload = mapper.writeValueAsString(mapOf("blocks" to listOf(mapOf("kind" to "text", "text" to text, "bold" to false, "highlight" to null)))))
        val path = "/v1/discussions/story/${article.first}/responses"
        val operation = UUID.randomUUID()
        val quote = responseQuote(article, text)
        val created = body(call(user.first, path, responseCreateInput(operation, "\t$text", quote = quote), "POST"))["current"]["value"]
        val id = UUID.fromString(created["id"].asText())
        assertEquals(text, created["body"].asText())
        assertEquals(text, created["quote"]["text"].asText())
        assertTrue(body(call(user.first, path, responseCreateInput(operation, text, quote = quote), "POST"))["replayed"].asBoolean())
        error(call(user.first, path, responseCreateInput(operation, "본문\u0085", quote = quote), "POST"), 409, "OPERATION_CONFLICT")
        val editOperation = UUID.randomUUID()
        val edited = body(call(user.first, "/v1/responses/$id", responseEditInput(1, "\uFEFF수정 \u0085", editOperation), "PATCH"))["current"]["value"]
        assertEquals("수정 \u0085", edited["body"].asText())
        assertEquals(created["quote"], edited["quote"])
        assertTrue(body(call(user.first, "/v1/responses/$id", responseEditInput(1, "수정 \u0085", editOperation), "PATCH"))["replayed"].asBoolean())
        error(call(user.first, "/v1/responses/$id", responseEditInput(1, "수정\u0085", editOperation), "PATCH"), 409, "OPERATION_CONFLICT")
        assertEquals("수정 \u0085", body(call(null, "/v1/responses/$id"))["response"]["body"].asText())
        assertEquals("수정 \u0085", sql.queryForObject("SELECT body FROM app.response WHERE id=?", String::class.java, id))
    }

    /** 삭제 commit 실패는 인용과 활성 반응 및 보관 표시를 복원하고 같은 명령으로 복구한다. */
    @Test
    fun responseDeleteCommitFailureRestoresEveryPayload() {
        val writer = member()
        val active = member()
        val inactive = member()
        val article = story(writer.second)
        val created = body(call(writer.first, "/v1/discussions/story/${article.first}/responses", responseCreateInput(quote = responseQuote(article, "본문")), "POST"))["current"]["value"]
        val id = UUID.fromString(created["id"].asText())
        val discussion = UUID.fromString(created["discussionId"].asText())
        val child = fixtureResponse(discussion, active.second, id)
        sql.update("UPDATE app.response SET reference_display='{\"baselineClaps\":12,\"evidenceRef\":\"synthetic\"}'::jsonb WHERE id=?", id)
        sql.update("INSERT INTO app.response_reaction(actor_id,response_id,active,version) VALUES(?,?,true,4),(?,?,false,7)", active.second, id, inactive.second, id)
        val operation = UUID.randomUUID()
        val before = discussionRows()
        admin("CREATE FUNCTION app.response_delete_commit_reject() RETURNS trigger LANGUAGE plpgsql AS 'BEGIN RAISE EXCEPTION USING ERRCODE=''23514'', MESSAGE=''synthetic commit failure''; END'; CREATE CONSTRAINT TRIGGER response_delete_commit_reject AFTER INSERT ON app.command_receipt DEFERRABLE INITIALLY DEFERRED FOR EACH ROW WHEN (NEW.command_kind='community.response.delete') EXECUTE FUNCTION app.response_delete_commit_reject()")
        try {
            error(deleteResponse(writer.first, id, 1, operation), 500, "INTERNAL_ERROR")
        } finally {
            admin("DROP TRIGGER response_delete_commit_reject ON app.command_receipt; DROP FUNCTION app.response_delete_commit_reject()")
        }
        assertEquals(before, discussionRows())
        val result = body(deleteResponse(writer.first, id, 1, operation))
        assertFalse(result["replayed"].asBoolean())
        assertTrue(result["current"]["value"]["deleted"].asBoolean())
        assertTrue(result["current"]["value"]["quote"].isNull && result["current"]["value"]["referenceClaps"].isNull)
        assertEquals(5L, sql.queryForObject("SELECT version FROM app.response_reaction WHERE actor_id=? AND response_id=?", Long::class.java, active.second, id))
        assertEquals(7L, sql.queryForObject("SELECT version FROM app.response_reaction WHERE actor_id=? AND response_id=?", Long::class.java, inactive.second, id))
        assertEquals(0, sql.queryForObject("SELECT count(*) FROM app.response_reaction WHERE response_id=? AND active", Int::class.java, id))
        assertEquals(id.toString(), body(call(null, "/v1/responses/$child"))["ancestorIds"][0].asText())
        assertTrue(body(deleteResponse(writer.first, id, 1, operation))["replayed"].asBoolean())
    }

    /** 숨긴 조상 아래의 과거 성공은 원문을 감추고 해제 뒤에도 최신 편집만 확인한다. */
    @Test
    fun responseReplayRespectsHiddenAncestorAndIndependentVersions() {
        val owner = member()
        val writer = member()
        val article = story(owner.second).first
        val discussion = fixtureDiscussion("story", article)
        sql.update("UPDATE app.discussion SET version=9007199254740991 WHERE id=?", discussion)
        val parent = fixtureResponse(discussion, owner.second)
        val path = "/v1/discussions/story/$article/responses"
        val create = responseCreateInput(parent = parent)
        val id = UUID.fromString(body(call(writer.first, path, create, "POST"))["current"]["value"]["id"].asText())
        val edit = responseEditInput(1, "보존할 최신 응답")
        body(call(writer.first, "/v1/responses/$id", edit, "PATCH"))
        sql.update("UPDATE app.response SET hidden=true,version=version+1 WHERE id=?", parent)
        sql.update("UPDATE app.discussion SET responses_version=responses_version+1 WHERE id=?", discussion)
        val before = discussionRows()
        for (result in listOf(body(call(writer.first, path, create, "POST")), body(call(writer.first, "/v1/responses/$id", edit, "PATCH")))) {
            assertTrue(result["replayed"].asBoolean())
            assertEquals("unavailable", result["current"]["status"].asText())
            assertEquals(id.toString(), result["current"]["id"].asText())
            assertFalse(result["current"].has("value"))
        }
        error(call(writer.first, path, responseCreateInput(parent = id), "POST"), 409, "RESPONSE_NOT_WRITABLE")
        assertEquals(before, discussionRows())
        sql.update("UPDATE app.response SET hidden=false,version=version+1 WHERE id=?", parent)
        sql.update("UPDATE app.discussion SET responses_version=responses_version+1 WHERE id=?", discussion)
        val replay = body(call(writer.first, path, create, "POST"))
        assertEquals("보존할 최신 응답", replay["current"]["value"]["body"].asText())
        assertEquals(2, replay["current"]["value"]["version"].asInt())
        assertEquals(9007199254740991L, body(call(writer.first, "/v1/discussions/story/$article"))["version"].asLong())
    }

    /** 구절 입력은 서버 표현 식별자와 UTF-16 좌표로 만들며 제목과 작성자를 받지 않는다. */
    private fun responseQuote(article: Pair<UUID, UUID>, text: String, representation: String = "body", start: Int = 0): Map<String, Any?> = mapOf("storyId" to article.first, "contentVersion" to "cv1:${article.second}:$representation", "start" to start, "end" to start + text.length, "text" to text)

    /** 응답 삭제의 명령 입력은 두 헤더로만 전달한다. */
    private fun deleteResponse(subject: UUID, id: UUID, version: Long, operation: UUID = UUID.randomUUID()): HttpResponse<String> = call(subject, "/v1/responses/$id", method = "DELETE", headers = mapOf("Idempotency-Key" to operation.toString(), "X-Expected-Version" to version.toString()))

    /** 편집 기대 버전은 응답 자체의 버전이며 본문은 명시 필수로 보낸다. */
    private fun responseEditInput(version: Long, text: String = "수정한 응답", operation: UUID = UUID.randomUUID()): String = mapper.writeValueAsString(mapOf("operationId" to operation, "expectedVersion" to version, "body" to text))

    /** 작성 요청은 클라이언트 표시 원본 없이 명시 부모와 구절 계약으로 구성한다. */
    private fun responseCreateInput(operation: UUID = UUID.randomUUID(), text: String = "새 응답", parent: UUID? = null, quote: Map<String, Any?>? = null): String = mapper.writeValueAsString(mapOf("operationId" to operation, "body" to text, "parentId" to parent, "quote" to quote))

    /** 같은 UUID의 글과 목록 및 상태·응답 버전만 달라지는 페이지도 서로 혼용하지 못한다. */
    @Test
    fun discussionTypedPagesAndIndependentVersions() {
        val owner = member()
        val id = story(owner.second).first
        sql.update("INSERT INTO app.story_list(id,owner_user_id,kind,name,name_key,description,visibility) VALUES(?,?,'custom','같은 식별자 목록','같은 식별자 목록','','public')", id, owner.second)
        val storyDiscussion = fixtureDiscussion("story", id)
        val listDiscussion = fixtureDiscussion("list", id)
        val root = fixtureResponse(storyDiscussion, owner.second)
        fixtureResponse(storyDiscussion, owner.second)
        fixtureResponse(storyDiscussion, owner.second, root)
        fixtureResponse(storyDiscussion, owner.second, root)
        val listRoot = fixtureResponse(listDiscussion, owner.second)
        fixtureResponse(listDiscussion, owner.second)
        val initial = body(call(owner.first, "/v1/discussions/story/$id"))
        assertEquals(1, initial["version"].asInt())
        assertEquals(0, initial["responsesVersion"].asInt())
        val roots = "/v1/discussions/story/$id/responses?limit=1"
        val replies = "/v1/responses/$root/replies?limit=1"
        val listPath = "/v1/discussions/list/$id/responses?limit=1"
        val storyCursor = body(call(owner.first, roots))["nextCursor"].asText()
        val listCursor = body(call(owner.first, listPath))["nextCursor"].asText()
        error(call(owner.first, "$listPath&cursor=$storyCursor"), 400, "INVALID_CURSOR")
        error(call(owner.first, "$roots&cursor=$listCursor"), 400, "INVALID_CURSOR")
        assertEquals("list", body(call(owner.first, "/v1/responses/$listRoot"))["target"]["kind"].asText())
        for (column in listOf("version", "responses_version")) {
            val previous = listOf(roots, replies).associateWith { body(call(owner.first, it)) }
            sql.update("UPDATE app.discussion SET $column=$column+1 WHERE id=?", storyDiscussion)
            for ((path, page) in previous) {
                error(call(owner.first, "$path&cursor=${page["nextCursor"].asText()}"), 409, "COLLECTION_CHANGED")
                val current = body(call(owner.first, path))
                assertEquals(page["items"], current["items"])
                assertNotEquals(page["snapshot"], current["snapshot"])
            }
            body(call(owner.first, "$listPath&cursor=$listCursor"))
        }
        val state = body(call(owner.first, "/v1/discussions/story/$id"))
        assertEquals(2, state["version"].asInt())
        assertEquals(1, state["responsesVersion"].asInt())
        assertEquals(1, body(call(owner.first, "/v1/discussions/list/$id"))["version"].asInt())
    }

    /** 토론 닫기와 숨김이 조회 중 확정되어도 기존 snapshot과 다음 요청의 권한을 섞지 않는다. */
    @Test
    fun discussionStateTransitionsOverlapAllReads() {
        for (state in listOf("closed", "hidden")) {
            for (mode in listOf("state", "roots", "replies", "detail")) {
                val owner = member()
                val id = story(owner.second).first
                val discussion = fixtureDiscussion("story", id)
                val root = fixtureResponse(discussion, owner.second)
                fixtureResponse(discussion, owner.second, root)
                val path = when (mode) {
                    "state" -> "/v1/discussions/story/$id"
                    "roots" -> "/v1/discussions/story/$id/responses"
                    "replies" -> "/v1/responses/$root/replies"
                    else -> "/v1/responses/$root"
                }
                val before = body(call(owner.first, path))
                val ready = java.util.concurrent.CountDownLatch(1)
                val release = java.util.concurrent.CountDownLatch(1)
                val pool = Executors.newSingleThreadExecutor()
                try {
                    com.kostolany.reading.ReadingJdbcObservation.beforeNextQuery.set(
                        "SELECT id,state,version,responses_version" to {
                            ready.countDown()
                            check(release.await(15, TimeUnit.SECONDS))
                        },
                    )
                    val pending = pool.submit<HttpResponse<String>> { call(owner.first, path) }
                    assertTrue(ready.await(5, TimeUnit.SECONDS))
                    assertFalse(pending.isDone)
                    sql.update("UPDATE app.discussion SET state=?,version=version+1 WHERE id=?", state, discussion)
                    release.countDown()
                    assertEquals(before, body(pending.get(15, TimeUnit.SECONDS)))
                    if (state == "hidden" && mode in setOf("replies", "detail")) {
                        error(call(owner.first, path), 404, "RESOURCE_UNAVAILABLE")
                    } else {
                        val current = body(call(owner.first, path))
                        if (mode in setOf("state", "roots")) {
                            val view = if (mode == "state") current else current["discussion"]
                            assertEquals(state, view["state"].asText())
                            assertEquals(2, view["version"].asInt())
                            assertEquals(0, view["responsesVersion"].asInt())
                            assertFalse(view["canWrite"].asBoolean())
                            assertEquals(if (state == "hidden") 0 else 1, view["rootCount"].asInt())
                        }
                        if (mode != "state") {
                            if (state == "hidden") {
                                assertTrue(current["items"].isEmpty)
                            } else {
                                val response = if (mode == "detail") current["response"] else current["items"][0]
                                assertFalse(response["canReply"].asBoolean())
                                assertFalse(response["canEdit"].asBoolean())
                                assertTrue(response["canDelete"].asBoolean())
                            }
                        }
                    }
                    assertEquals(state, sql.queryForObject("SELECT state FROM app.discussion WHERE id=?", String::class.java, discussion))
                } finally {
                    release.countDown()
                    com.kostolany.reading.ReadingJdbcObservation.beforeNextQuery.set(null)
                    pool.shutdownNow()
                    assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS))
                }
            }
        }
    }

    /** 고정 인용의 대상이나 UTF-16 길이가 손상되면 세 조회 모두 원문 노출 없이 실패하고 복구 후 재조회한다. */
    @Test
    fun discussionQuoteIntegrityAndRecovery() {
        val owner = member()
        val article = story(owner.second)
        val other = story(owner.second)
        val discussion = fixtureDiscussion("story", article.first)
        val root = fixtureResponse(discussion, owner.second)
        val child = fixtureResponse(discussion, owner.second, root)
        val quote = "가😀\n본문"
        for (id in listOf(root, child)) sql.update("INSERT INTO app.response_quote(response_id,story_id,revision_id,representation,start_utf16,end_utf16,text) VALUES(?,?,?,'body',0,?,?)", id, article.first, article.second, quote.length, quote)
        val paths = listOf("/v1/discussions/story/${article.first}/responses", "/v1/responses/$root/replies", "/v1/responses/$child")
        val before = paths.associateWith { body(call(owner.first, it)) }
        for (mode in listOf("story", "length")) {
            try {
                if (mode == "story") {
                    sql.update("UPDATE app.response_quote SET story_id=?,revision_id=? WHERE response_id IN (?,?)", other.first, other.second, root, child)
                } else {
                    sql.update("UPDATE app.response_quote SET end_utf16=end_utf16+1 WHERE response_id IN (?,?)", root, child)
                }
                val damaged = discussionRows()
                for (path in paths) {
                    val response = call(owner.first, path)
                    error(response, 500, "INTERNAL_ERROR")
                    assertFalse(response.body().contains(quote))
                }
                assertEquals(damaged, discussionRows())
            } finally {
                sql.update("UPDATE app.response_quote SET story_id=?,revision_id=?,end_utf16=? WHERE response_id IN (?,?)", article.first, article.second, quote.length, root, child)
            }
            for (path in paths) assertEquals(before.getValue(path), body(call(owner.first, path)))
        }
        assertEquals(quote, before.getValue(paths.last())["response"]["quote"]["text"].asText())
        assertEquals(quote.length, before.getValue(paths.last())["response"]["quote"]["end"].asInt())
    }

    /** 답글과 직접 이동 중 부모 경로가 바뀌어도 한 응답의 조상·본문·페이지가 서로 섞이지 않는다. */
    @Test
    fun discussionReplyAndDetailSnapshotKeepAncestry() {
        for (detail in listOf(false, true)) {
            val owner = member()
            val discussion = fixtureDiscussion("story", story(owner.second).first)
            val parent = fixtureResponse(discussion, owner.second)
            val other = fixtureResponse(discussion, owner.second)
            val child = fixtureResponse(discussion, owner.second, parent)
            val path = if (detail) "/v1/responses/$child" else "/v1/responses/$parent/replies"
            val before = body(call(owner.first, path))
            val ready = java.util.concurrent.CountDownLatch(1)
            val release = java.util.concurrent.CountDownLatch(1)
            val pool = Executors.newSingleThreadExecutor()
            try {
                com.kostolany.reading.ReadingJdbcObservation.beforeNextQuery.set(
                    "WITH RECURSIVE excluded" to {
                        ready.countDown()
                        check(release.await(15, TimeUnit.SECONDS))
                    },
                )
                val pending = pool.submit<HttpResponse<String>> { call(owner.first, path) }
                assertTrue(ready.await(5, TimeUnit.SECONDS))
                assertFalse(pending.isDone)
                sql.update("UPDATE app.response SET parent_id=?,body='새 부모 아래 응답',version=version+1 WHERE id=?", other, child)
                release.countDown()
                assertEquals(before, body(pending.get(15, TimeUnit.SECONDS)))
                val current = body(call(owner.first, path))
                if (detail) {
                    assertEquals(listOf(other.toString()), current["ancestorIds"].map { it.asText() })
                    assertEquals("새 부모 아래 응답", current["response"]["body"].asText())
                } else {
                    assertTrue(current["items"].isEmpty)
                }
                assertEquals(other, sql.queryForObject("SELECT parent_id FROM app.response WHERE id=?", UUID::class.java, child))
            } finally {
                release.countDown()
                com.kostolany.reading.ReadingJdbcObservation.beforeNextQuery.set(null)
                pool.shutdownNow()
                assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS))
            }
        }
    }

    /** 카드와 토론은 같은 실제 루트 집계를 사용하고 보관 수와 삭제 자리를 중복 합산하지 않는다. */
    @Test
    fun discussionCountsConnectToStoryAndListCards() {
        val owner = member()
        val responder = member()
        val reader = member()
        val base = story(owner.second).first
        val article = story(owner.second, presentation = """{"bodyCoverage":"captured","interactionLabels":{"claps":12,"roots":90,"evidenceRef":"synthetic"}}""").first
        val discussion = fixtureDiscussion("story", article)
        sql.update("UPDATE app.discussion SET reference_missing_roots=89,reference_evidence='synthetic' WHERE id=?", discussion)
        val root = fixtureResponse(discussion, responder.second)
        val deleted = fixtureResponse(discussion, responder.second, deleted = true)
        fixtureResponse(discussion, responder.second, deleted)
        fixtureResponse(discussion, responder.second, hidden = true)
        sql.update("INSERT INTO app.discovery_placement(id,context_kind,context_story_id,slot,target_kind,story_id,position) VALUES(?,'story',?,'related','story',?,0)", UUID.randomUUID(), base, article)
        val list = fixtureList(owner.second)
        body(add(owner.first, list, article, 1))
        val paths = listOf("/v1/stories/$base/related-stories?section=related", "/v1/lists/$list/items")
        for (actor in listOf(null, reader.first, owner.first)) {
            assertEquals(1, body(call(actor, "/v1/discussions/story/$article"))["rootCount"].asInt())
            for (path in paths) {
                val row = body(call(actor, path))["items"][0]
                val card = if (path.contains("/lists/")) row["story"] else row
                assertEquals(1, card["rootResponses"].asInt())
                assertEquals(90, card["referenceDisplay"]["roots"].asInt())
            }
        }
        body(block(owner.first, responder.second, 0, true))
        assertEquals(0, body(call(owner.first, "/v1/discussions/story/$article"))["rootCount"].asInt())
        assertEquals(0, body(call(owner.first, paths[0]))["items"][0]["rootResponses"].asInt())
        assertEquals(1, body(call(reader.first, paths[0]))["items"][0]["rootResponses"].asInt())
        sql.update("UPDATE app.response SET hidden=true WHERE id=?", root)
        assertEquals(0, body(call(reader.first, paths[0]))["items"][0]["rootResponses"].asInt())
        sql.update("UPDATE app.discussion SET state='hidden' WHERE id=?", discussion)
        assertEquals(0, body(call(reader.first, "/v1/discussions/story/$article"))["referenceMissingRootCount"].asInt())
    }

    /** 최대 페이지도 응답마다 SQL을 늘리지 않으며 한도를 넘는 본문을 잘라서 반환하지 않는다. */
    @Test
    fun discussionBatchQueriesPlanAndPayloadBound() {
        val owner = member()
        val writer = member()
        val article = story(owner.second).first
        val discussion = fixtureDiscussion("story", article)
        fixtureResponse(discussion, owner.second)
        val path = "/v1/discussions/story/$article/responses?limit=100"
        com.kostolany.reading.ReadingJdbcObservation.queries.set(0)
        body(call(owner.first, path))
        val small = com.kostolany.reading.ReadingJdbcObservation.queries.get()
        sql.update("INSERT INTO app.response(id,discussion_id,author_id,body) SELECT gen_random_uuid(),?,?,'합성 응답' FROM generate_series(1,99)", discussion, writer.second)
        com.kostolany.reading.ReadingJdbcObservation.queries.set(0)
        assertEquals(100, body(call(owner.first, path))["items"].size())
        val large = com.kostolany.reading.ReadingJdbcObservation.queries.get()
        assertEquals(small, large)
        assertTrue(large in 1..20)
        val plan = sql.queryForObject("EXPLAIN (ANALYZE,BUFFERS,FORMAT JSON) SELECT r.id,r.parent_id,r.author_id,r.deleted,encode(sha256(convert_to(jsonb_build_array(to_jsonb(r),to_jsonb(q))::text,'UTF8')),'hex') FROM app.response r LEFT JOIN app.response_quote q ON q.response_id=r.id WHERE r.discussion_id=? ORDER BY r.id", String::class.java, discussion)
        java.nio.file.Files.writeString(java.nio.file.Path.of("build/reports/discussion-query-plan.json"), mapper.writeValueAsString(mapOf("oneResponseQueries" to small, "hundredResponseQueries" to large, "candidateCount" to 100, "plan" to mapper.readTree(plan))))
        sql.update("UPDATE app.response SET body=repeat('가',5000) WHERE discussion_id=?", discussion)
        try {
            error(call(owner.first, path), 413, "PAYLOAD_TOO_LARGE")
            assertEquals(100, count("app.response", "discussion_id", discussion))
        } finally {
            sql.update("UPDATE app.response SET body='합성 응답' WHERE discussion_id=?", discussion)
        }
    }

    /** 네 조회는 기존 업무와 알림 읽음 및 작업 상태를 생성하거나 수정하지 않는다. */
    @Test
    fun discussionReadsPreserveBusinessAndNotificationState() {
        val owner = member()
        val writer = member()
        val article = story(owner.second).first
        val discussion = fixtureDiscussion("story", article)
        val root = fixtureResponse(discussion, writer.second)
        fixtureResponse(discussion, owner.second, root)
        val task = UUID.randomUUID()
        val event = UUID.randomUUID()
        sql.update("INSERT INTO app.outbox_event(id,producer,event_id,consumer,scope_id,source_id,source_version,occurred_at,payload_hash) VALUES(?,'community',?,'notification.create',?,?,1,now(),decode(repeat('00',32),'hex'))", task, event, owner.second, root)
        sql.update("INSERT INTO app.notification(id,recipient_id,actor_id,event_id,source_task_id,kind,target_kind,story_id,response_id,occurred_at) VALUES(?,?,?,?,?,'response','response',?,?,now())", UUID.randomUUID(), owner.second, writer.second, event, task, article, root)
        val tables = listOf("app_user", "profile", "reading_preference", "display_preference", "onboarding_progress", "story", "published_revision", "story_list", "list_item", "list_item_removal", "saved_list", "library_undo_scope", "follow", "mute", "block", "hidden_story", "reading_history", "history_story_boundary", "highlight", "library_user_state", "notification", "notification_account_state", "outbox_event", "clap_contribution", "command_receipt", "discussion", "response", "response_quote", "response_reaction")
        val before = tables.associateWith { table -> sql.queryForObject("SELECT md5(coalesce(jsonb_agg(to_jsonb(t) ORDER BY to_jsonb(t)::text),'[]'::jsonb)::text) FROM app.$table t", String::class.java) }
        for (actor in listOf(null, owner.first, writer.first)) {
            for (path in listOf("/v1/discussions/story/$article", "/v1/discussions/story/$article/responses", "/v1/responses/$root/replies", "/v1/responses/$root")) body(call(actor, path))
        }
        assertEquals(before, tables.associateWith { table -> sql.queryForObject("SELECT md5(coalesce(jsonb_agg(to_jsonb(t) ORDER BY to_jsonb(t)::text),'[]'::jsonb)::text) FROM app.$table t", String::class.java) })
        assertEquals(1, sql.queryForObject("SELECT count(*) FROM app.notification WHERE recipient_id=? AND read_at IS NULL", Int::class.java, owner.second))
    }

    /** 응답·필터·프로필 조회 장애는 빈 정상 응답으로 숨기지 않고 권한 복구 뒤 재조회할 수 있다. */
    @Test
    fun discussionFailuresAndRecoveryAtReadBoundaries() {
        val owner = member()
        val discussion = fixtureDiscussion("story", story(owner.second).first)
        val root = fixtureResponse(discussion, owner.second)
        fixtureResponse(discussion, owner.second, root)
        for ((table, code) in listOf("block" to "FILTER_UNAVAILABLE", "profile" to "WRITE_RETRY_REQUIRED", "response_quote" to "WRITE_RETRY_REQUIRED", "response_reaction" to "COUNT_UNAVAILABLE")) {
            admin("REVOKE SELECT ON app.$table FROM foundation_runtime")
            try {
                error(call(owner.first, "/v1/responses/$root"), 503, code)
            } finally {
                admin("GRANT SELECT ON app.$table TO foundation_runtime")
            }
            body(call(owner.first, "/v1/responses/$root"))
        }
    }

    /** 겹친 응답·반응·공개 원본 변경은 한 조회의 snapshot을 섞지 않고 다음 페이지에는 새 상태를 적용한다. */
    @Test
    fun discussionSnapshotOverlapsCurrentChanges() {
        for (mode in listOf("content", "reaction", "profile", "block", "ownerBlock", "private", "delete", "story")) {
            val owner = member()
            val reader = member()
            val writer = member()
            val kind = if (mode in setOf("private", "delete")) "list" else "story"
            val target = if (kind == "list") fixtureList(owner.second) else story(owner.second).first
            val discussion = fixtureDiscussion(kind, target)
            val root = fixtureResponse(discussion, writer.second)
            val other = fixtureResponse(discussion, writer.second)
            sql.update("UPDATE app.response SET created_at='2026-12-03T00:00:00Z' WHERE id=?", root)
            sql.update("UPDATE app.response SET created_at='2026-12-02T00:00:00Z' WHERE id=?", other)
            val actor = if (mode == "ownerBlock") owner else reader
            val path = "/v1/discussions/$kind/$target/responses?limit=1"
            val before = body(call(actor.first, path))
            val ready = java.util.concurrent.CountDownLatch(1)
            val release = java.util.concurrent.CountDownLatch(1)
            val pool = Executors.newSingleThreadExecutor()
            try {
                com.kostolany.reading.ReadingJdbcObservation.beforeNextQuery.set(
                    "WITH RECURSIVE excluded" to {
                        ready.countDown()
                        check(release.await(15, TimeUnit.SECONDS))
                    },
                )
                val pending = pool.submit<HttpResponse<String>> { call(actor.first, path) }
                assertTrue(ready.await(5, TimeUnit.SECONDS))
                assertFalse(pending.isDone)
                when (mode) {
                    "content" -> sql.update("UPDATE app.response SET body='새 응답',version=version+1 WHERE id=?", root)
                    "reaction" -> sql.update("INSERT INTO app.response_reaction(actor_id,response_id,active) VALUES(?,?,true)", reader.second, root)
                    "profile" -> sql.update("UPDATE app.profile SET name='새 응답 작성자',version=version+1 WHERE user_id=?", writer.second)
                    "block" -> body(block(reader.first, owner.second, 0, true))
                    "ownerBlock" -> body(block(owner.first, writer.second, 0, true))
                    "private" -> body(visibility(owner.first, target, 1, "private"))
                    "delete" -> body(deleteList(owner.first, target, 1))
                    else -> sql.update("UPDATE app.story SET visibility='unlisted' WHERE id=?", target)
                }
                release.countDown()
                assertEquals(before, body(pending.get(15, TimeUnit.SECONDS)), mode)
                if (mode in setOf("block", "private", "delete")) {
                    error(call(actor.first, path), 404, "RESOURCE_UNAVAILABLE")
                    error(call(actor.first, "$path&cursor=${before["nextCursor"].asText()}"), 404, "RESOURCE_UNAVAILABLE")
                } else {
                    val current = body(call(actor.first, path))
                    assertNotEquals(before["snapshot"], current["snapshot"], mode)
                    error(call(actor.first, "$path&cursor=${before["nextCursor"].asText()}"), 409, "COLLECTION_CHANGED")
                    when (mode) {
                        "content" -> assertEquals("새 응답", current["items"][0]["body"].asText())
                        "reaction" -> assertEquals(1, current["items"][0]["reaction"]["total"].asInt())
                        "profile" -> assertEquals("새 응답 작성자", current["items"][0]["author"]["name"].asText())
                        "ownerBlock" -> assertTrue(current["items"].isEmpty)
                        else -> assertEquals(2, current["total"].asInt())
                    }
                }
            } finally {
                release.countDown()
                com.kostolany.reading.ReadingJdbcObservation.beforeNextQuery.set(null)
                pool.shutdownNow()
                assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS))
            }
        }
    }

    /** 실제 테이블 잠금에 대기한 조회도 이미 획득한 snapshot을 유지하고 다음 조회에서 새 commit을 본다. */
    @Test
    fun discussionSnapshotWaitsForRealDatabaseLock() {
        val owner = member()
        val article = story(owner.second).first
        val discussion = fixtureDiscussion("story", article)
        val root = UUID.randomUUID()
        val path = "/v1/discussions/story/$article/responses"
        val pool = Executors.newSingleThreadExecutor()
        try {
            db.admin().use { guard ->
                guard.autoCommit = false
                try {
                    guard.createStatement().use { it.execute("LOCK TABLE app.response IN ACCESS EXCLUSIVE MODE") }
                    guard.prepareStatement("INSERT INTO app.response(id,discussion_id,author_id,body) VALUES(?,?,?,'미확정 응답')").use { q ->
                        q.setObject(1, root)
                        q.setObject(2, discussion)
                        q.setObject(3, owner.second)
                        q.executeUpdate()
                    }
                    val pending = pool.submit<HttpResponse<String>> { call(owner.first, path) }
                    awaitLocks(guard, 1)
                    assertFalse(pending.isDone)
                    guard.commit()
                    val old = body(pending.get(15, TimeUnit.SECONDS))
                    assertTrue(old["items"].isEmpty)
                    assertEquals(0, old["discussion"]["rootCount"].asInt())
                } finally {
                    guard.rollback()
                }
            }
        } finally {
            pool.shutdownNow()
            assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS))
        }
        assertEquals(root.toString(), body(call(owner.first, path))["items"][0]["id"].asText())
        assertEquals(1, count("app.response", "discussion_id", discussion))
    }

    /** 미확정 원본 수정과 겹친 읽기는 쓰기 잠금을 기다리지 않고 이전 commit을 읽는다. */
    @Test
    fun discussionReadDoesNotRequireActorOrRowExclusiveLocks() {
        val owner = member()
        val discussion = fixtureDiscussion("story", story(owner.second).first)
        val root = fixtureResponse(discussion, owner.second)
        val pool = Executors.newSingleThreadExecutor()
        try {
            db.admin().use { writer ->
                writer.autoCommit = false
                try {
                    writer.prepareStatement("UPDATE app.response SET body='확정 후 응답' WHERE id=?").use { q ->
                        q.setObject(1, root)
                        q.executeUpdate()
                    }
                    writer.prepareStatement("SELECT id FROM app.app_user WHERE id=? FOR UPDATE").use { q ->
                        q.setObject(1, owner.second)
                        q.executeQuery().close()
                    }
                    val pending = pool.submit<HttpResponse<String>> { call(owner.first, "/v1/responses/$root") }
                    assertEquals("합성 응답", body(pending.get(5, TimeUnit.SECONDS))["response"]["body"].asText())
                    assertEquals("합성 응답", sql.queryForObject("SELECT body FROM app.response WHERE id=?", String::class.java, root))
                    writer.commit()
                } finally {
                    writer.rollback()
                }
            }
        } finally {
            pool.shutdownNow()
            assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS))
        }
        assertEquals("확정 후 응답", body(call(owner.first, "/v1/responses/$root"))["response"]["body"].asText())
    }

    /** 현재 루트 페이지 밖 응답에도 직접 이동하며 삭제 조상을 포함한 전체 순서를 반환한다. */
    @Test
    fun discussionDetailOutsidePageAndDeletedAncestry() {
        val owner = member()
        val article = story(owner.second).first
        val discussion = fixtureDiscussion("story", article)
        val root = fixtureResponse(discussion, owner.second, deleted = true)
        val parent = fixtureResponse(discussion, owner.second, root, deleted = true)
        val child = fixtureResponse(discussion, owner.second, parent)
        val other = fixtureResponse(discussion, owner.second)
        sql.update("UPDATE app.response SET relevance=100 WHERE id=?", other)
        assertEquals(other.toString(), body(call(null, "/v1/discussions/story/$article/responses?limit=1"))["items"][0]["id"].asText())
        val before = discussionRows()
        val detail = body(call(null, "/v1/responses/$child"))
        assertEquals(listOf(root.toString(), parent.toString()), detail["ancestorIds"].map { it.asText() })
        assertEquals(child.toString(), detail["response"]["id"].asText())
        assertEquals(article.toString(), detail["target"]["id"].asText())
        val deleted = body(call(owner.first, "/v1/responses/$root"))
        assertTrue(deleted["ancestorIds"].isEmpty)
        assertTrue(deleted["response"]["body"].isNull)
        assertTrue(deleted["response"]["deleted"].asBoolean())
        assertEquals(before, discussionRows())
        val deletedLeaf = fixtureResponse(discussion, owner.second, deleted = true)
        error(call(null, "/v1/responses/$deletedLeaf"), 404, "RESOURCE_UNAVAILABLE")
    }

    /** 직접 이동도 숨긴 조상과 소유자 차단 하위를 거절하며 일반 독자에게 차단을 전파하지 않는다. */
    @Test
    fun discussionDetailVisibilityAndOwnerBlock() {
        val owner = member()
        val writer = member()
        val reader = member()
        val article = story(owner.second).first
        val discussion = fixtureDiscussion("story", article)
        val root = fixtureResponse(discussion, writer.second)
        val child = fixtureResponse(discussion, reader.second, root)
        val path = "/v1/responses/$child"
        body(block(owner.first, writer.second, 0, true))
        error(call(owner.first, path), 404, "RESOURCE_UNAVAILABLE")
        assertEquals(child.toString(), body(call(null, path))["response"]["id"].asText())
        body(block(reader.first, writer.second, 0, true))
        assertTrue(body(call(reader.first, path))["response"]["canEdit"].asBoolean())
        sql.update("UPDATE app.response SET hidden=true WHERE id=?", root)
        for (subject in listOf(null, owner.first, writer.first, reader.first)) error(call(subject, path), 404, "RESOURCE_UNAVAILABLE")
        sql.update("UPDATE app.response SET hidden=false WHERE id=?", root)
        sql.update("UPDATE app.discussion SET state='hidden' WHERE id=?", discussion)
        error(call(null, path), 404, "RESOURCE_UNAVAILABLE")
    }

    /** 현재 프로필과 새 본문 버전은 고정 인용과 저장 응답 문자열 및 비활성 반응 버전을 변형하지 않는다. */
    @Test
    fun discussionDetailQuoteProfileAndReaction() {
        val owner = member()
        val writer = member()
        val article = story(owner.second)
        val discussion = fixtureDiscussion("story", article.first)
        val root = fixtureResponse(discussion, writer.second)
        val original = "  가😀\n본문  "
        sql.update("UPDATE app.response SET body=? WHERE id=?", original, root)
        sql.update("INSERT INTO app.response_quote(response_id,story_id,revision_id,representation,start_utf16,end_utf16,text) VALUES(?,?,?,'body',0,2,'본문')", root, article.first, article.second)
        sql.update("INSERT INTO app.response_reaction(actor_id,response_id,active,version) VALUES(?,?,false,9)", owner.second, root)
        val replacement = UUID.randomUUID()
        sql.update("INSERT INTO app.published_revision(id,story_id,revision_number,kind,title,payload,presentation,content_hash,reading_minutes) SELECT ?,story_id,2,kind,title,payload,presentation,content_hash,reading_minutes FROM app.published_revision WHERE id=?", replacement, article.second)
        sql.update("UPDATE app.story SET current_revision_id=? WHERE id=?", replacement, article.first)
        sql.update("UPDATE app.profile SET name='변경한 현재 이름',version=version+1 WHERE user_id=?", writer.second)
        val value = body(call(owner.first, "/v1/responses/$root"))["response"]
        assertEquals(original, value["body"].asText())
        assertEquals("변경한 현재 이름", value["author"]["name"].asText())
        assertEquals("cv1:${article.second}:body", value["quote"]["contentVersion"].asText())
        assertEquals(9, value["reaction"]["version"].asInt())
        assertFalse(value["reaction"]["active"].asBoolean())
        assertEquals(0, value["reaction"]["total"].asInt())
    }

    /** 직접 이동의 인증과 입력을 검사하고 공개 철회와 삭제 뒤 옛 ID도 현재 접근을 우회하지 못한다. */
    @Test
    fun discussionDetailInputAndListAccess() {
        val owner = member()
        val reader = member()
        val list = fixtureList(owner.second)
        val root = fixtureResponse(fixtureDiscussion("list", list), owner.second)
        val path = "/v1/responses/$root"
        assertEquals("list", body(call(null, path))["target"]["kind"].asText())
        for (query in listOf("limit=1", "cursor=x", "userId=${owner.second}", "read=true", "read=true&read=false")) error(call(owner.first, "$path?$query"), 400, "VALIDATION_FAILED")
        error(call(null, path, signed = "bad"), 401, "AUTH_INVALID")
        error(call(authUser(), "/v1/responses/${UUID.randomUUID()}"), 409, "ACCOUNT_NOT_INITIALIZED")
        error(call(owner.first, path, "{}", "GET"), 400, "VALIDATION_FAILED")
        error(call(null, "/v1/responses/null"), 400, "VALIDATION_FAILED")
        body(visibility(owner.first, list, 1, "private"))
        error(call(null, path), 404, "RESOURCE_UNAVAILABLE")
        error(call(reader.first, path), 404, "RESOURCE_UNAVAILABLE")
        body(call(owner.first, path))
        body(deleteList(owner.first, list, 2))
        error(call(owner.first, path), 404, "RESOURCE_UNAVAILABLE")
        assertEquals(1, count("app.response", "id", root))
    }

    /** 긴 조상 경로는 잘라서 성공시키지 않고 기존 응답 크기 초과 계약으로 거절한다. */
    @Test
    fun discussionDetailLongContextIsNotTruncated() {
        val owner = member()
        val discussion = fixtureDiscussion("story", story(owner.second).first)
        val leaf = sql.queryForObject("WITH source AS MATERIALIZED(SELECT n,gen_random_uuid() AS id FROM generate_series(1,27000) n), inserted AS (INSERT INTO app.response(id,discussion_id,author_id,parent_id,body) SELECT id,?,?,lag(id) OVER(ORDER BY n),'합성 맥락' FROM source RETURNING id) SELECT id FROM source WHERE n=27000 AND EXISTS(SELECT 1 FROM inserted)", UUID::class.java, discussion, owner.second)
        try {
            error(call(null, "/v1/responses/$leaf"), 413, "CONTEXT_TOO_LARGE")
            assertEquals(27000, count("app.response", "discussion_id", discussion))
        } finally {
            sql.update("DELETE FROM app.response WHERE discussion_id=?", discussion)
        }
    }

    /** 손상된 순환 원본은 무한 탐색이나 일부 조상 성공 대신 비공개 내부 오류로 종료한다. */
    @Test
    fun discussionDetailCorruptCycleFailsClosed() {
        val owner = member()
        val discussion = fixtureDiscussion("story", story(owner.second).first)
        val a = fixtureResponse(discussion, owner.second)
        val b = fixtureResponse(discussion, owner.second, a)
        sql.update("UPDATE app.response SET parent_id=? WHERE id=?", b, a)
        try {
            error(call(null, "/v1/responses/$b"), 500, "INTERNAL_ERROR")
        } finally {
            sql.update("UPDATE app.response SET parent_id=null WHERE id=?", a)
        }
    }

    /** 답글은 직접 자식만 안정 정렬하고 다음 깊이는 별도 조회하며 접기와 조회로 원본을 바꾸지 않는다. */
    @Test
    fun discussionRepliesDirectChildrenAndPages() {
        val owner = member()
        val discussion = fixtureDiscussion("story", story(owner.second).first)
        val parent = fixtureResponse(discussion, owner.second)
        val children = List(4) { fixtureResponse(discussion, owner.second, parent) }.sortedBy { it.toString() }
        val grandchild = fixtureResponse(discussion, owner.second, children[0])
        sql.update("UPDATE app.response SET created_at='2026-12-01T00:00:00Z' WHERE discussion_id=?", discussion)
        val path = "/v1/responses/$parent/replies"
        val before = discussionRows()
        val first = body(call(null, "$path?limit=2"))
        val last = body(call(null, "$path?limit=2&cursor=${first["nextCursor"].asText()}"))
        assertEquals(children.map { it.toString() }, listOf(first, last).flatMap { it["items"].map { row -> row["id"].asText() } })
        assertEquals(4, first["total"].asInt())
        assertTrue(last["nextCursor"].isNull)
        assertEquals(grandchild.toString(), body(call(owner.first, "/v1/responses/${children[0]}/replies"))["items"][0]["id"].asText())
        assertTrue(body(call(null, "/v1/responses/$grandchild/replies"))["items"].isEmpty)
        assertEquals(before, discussionRows())
    }

    /** 삭제 부모는 기존 자식 조회를 허용하지만 숨긴 조상은 직접 답글 조회도 차단한다. */
    @Test
    fun discussionRepliesDeletedAndHiddenAncestors() {
        val owner = member()
        val discussion = fixtureDiscussion("story", story(owner.second).first)
        val root = fixtureResponse(discussion, owner.second, deleted = true)
        val parent = fixtureResponse(discussion, owner.second, root, deleted = true)
        val child = fixtureResponse(discussion, owner.second, parent)
        assertEquals(parent.toString(), body(call(null, "/v1/responses/$root/replies"))["items"][0]["id"].asText())
        assertEquals(child.toString(), body(call(null, "/v1/responses/$parent/replies"))["items"][0]["id"].asText())
        sql.update("UPDATE app.response SET deleted=false,body='숨긴 조상',hidden=true WHERE id=?", root)
        for (id in listOf(root, parent, child)) error(call(owner.first, "/v1/responses/$id/replies"), 404, "RESOURCE_UNAVAILABLE")
        sql.update("UPDATE app.response SET hidden=false WHERE id=?", root)
        sql.update("UPDATE app.discussion SET state='closed' WHERE id=?", discussion)
        assertFalse(body(call(owner.first, "/v1/responses/$parent/replies"))["items"][0]["canReply"].asBoolean())
        sql.update("UPDATE app.discussion SET state='hidden' WHERE id=?", discussion)
        error(call(owner.first, "/v1/responses/$parent/replies"), 404, "RESOURCE_UNAVAILABLE")
    }

    /** 소유자의 차단은 조상 하위에 적용하고 일반 독자의 차단을 전체 응답 비공개로 확대하지 않는다. */
    @Test
    fun discussionRepliesOwnerBlockAndTargetAccess() {
        val owner = member()
        val writer = member()
        val reader = member()
        val list = fixtureList(owner.second, "public")
        val discussion = fixtureDiscussion("list", list)
        val parent = fixtureResponse(discussion, writer.second)
        fixtureResponse(discussion, owner.second, parent)
        val path = "/v1/responses/$parent/replies"
        body(block(owner.first, writer.second, 0, true))
        error(call(owner.first, path), 404, "RESOURCE_UNAVAILABLE")
        body(block(reader.first, writer.second, 0, true))
        assertEquals(1, body(call(reader.first, path))["items"].size())
        assertEquals(1, body(call(null, path))["items"].size())
        sql.update("UPDATE app.story_list SET visibility='private' WHERE id=?", list)
        error(call(null, path), 404, "RESOURCE_UNAVAILABLE")
        error(call(reader.first, path), 404, "RESOURCE_UNAVAILABLE")
    }

    /** 부모와 계정에 결속한 답글 cursor는 반응과 직접 자식 변경 뒤 혼합을 거절한다. */
    @Test
    fun discussionRepliesCursorAndInvalidInput() {
        val owner = member()
        val discussion = fixtureDiscussion("story", story(owner.second).first)
        val parent = fixtureResponse(discussion, owner.second)
        val child = fixtureResponse(discussion, owner.second, parent)
        fixtureResponse(discussion, owner.second, parent)
        val other = fixtureResponse(discussion, owner.second)
        val path = "/v1/responses/$parent/replies"
        val cursor = body(call(null, "$path?limit=1"))["nextCursor"].asText()
        error(call(null, "/v1/responses/$other/replies?limit=1&cursor=$cursor"), 400, "INVALID_CURSOR")
        error(call(owner.first, "$path?limit=1&cursor=$cursor"), 400, "INVALID_CURSOR")
        sql.update("INSERT INTO app.response_reaction(actor_id,response_id,active) VALUES(?,?,true)", owner.second, child)
        error(call(null, "$path?limit=1&cursor=$cursor"), 409, "COLLECTION_CHANGED")
        for (query in listOf("sort=recent", "limit=1&limit=2", "limit=101", "limit=null", "cursor=", "actor=${owner.second}")) error(call(owner.first, "$path?$query"), 400, "VALIDATION_FAILED")
        error(call(null, path, signed = "invalid"), 401, "AUTH_INVALID")
        error(call(authUser(), "/v1/responses/${UUID.randomUUID()}/replies"), 409, "ACCOUNT_NOT_INITIALIZED")
        error(call(owner.first, path, "{}", "GET"), 400, "VALIDATION_FAILED")
        error(call(null, "/v1/responses/not-uuid/replies"), 400, "VALIDATION_FAILED")
        error(call(null, "/v1/responses/${UUID.randomUUID()}/replies"), 404, "RESOURCE_UNAVAILABLE")
    }

    /** 루트는 본인 우선과 최근 정렬을 구분하고 미리보기와 작은 페이지에서도 같은 전체 수를 유지한다. */
    @Test
    fun discussionRootsOrderingPreviewAndEmpty() {
        val owner = member()
        val viewer = member()
        val article = story(owner.second).first
        val path = "/v1/discussions/story/$article/responses"
        val empty = body(call(null, path))
        assertTrue(empty["items"].isEmpty)
        assertTrue(empty["discussion"]["id"].isNull)
        val discussion = fixtureDiscussion("story", article)
        val others = List(4) { fixtureResponse(discussion, owner.second) }.sortedBy { it.toString() }
        val mine = fixtureResponse(discussion, viewer.second)
        sql.update("UPDATE app.response SET created_at='2026-12-01T00:00:00Z',relevance=50 WHERE discussion_id=?", discussion)
        sql.update("UPDATE app.response SET created_at='2026-11-30T00:00:00Z',relevance=-1 WHERE id=?", mine)
        val relevant = body(call(viewer.first, path))
        assertEquals(listOf(mine.toString()) + others.map { it.toString() }, relevant["items"].map { it["id"].asText() })
        for (subject in listOf(null, viewer.first)) {
            val recent = body(call(subject, "$path?sort=recent"))
            assertEquals(others.map { it.toString() } + mine.toString(), recent["items"].map { it["id"].asText() })
        }
        val preview = body(call(viewer.first, "$path?preview=true"))
        assertEquals(3, preview["items"].size())
        assertEquals(5, preview["total"].asInt())
        assertEquals(1, body(call(viewer.first, "$path?preview=true&limit=1"))["items"].size())
        val before = discussionRows()
        val first = body(call(viewer.first, "$path?limit=2"))
        val second = body(call(viewer.first, "$path?limit=2&cursor=${first["nextCursor"].asText()}"))
        val third = body(call(viewer.first, "$path?limit=2&cursor=${second["nextCursor"].asText()}"))
        assertEquals(relevant["items"].map { it["id"] }, listOf(first, second, third).flatMap { it["items"].map { row -> row["id"] } })
        assertTrue(third["nextCursor"].isNull)
        assertEquals(before, discussionRows())
    }

    /** 삭제 자리의 직접 자식 후보와 미삭제 루트 수를 구분하고 숨긴 하위는 포함하지 않는다. */
    @Test
    fun discussionRootsDeletedDirectChildRule() {
        val owner = member()
        val discussion = fixtureDiscussion("story", story(owner.second).first)
        val target = sql.queryForObject("SELECT story_id::text FROM app.discussion WHERE id=?", String::class.java, discussion)
        val normal = fixtureResponse(discussion, owner.second)
        val noChildren = fixtureResponse(discussion, owner.second, deleted = true)
        val withChild = fixtureResponse(discussion, owner.second, deleted = true)
        fixtureResponse(discussion, owner.second, withChild)
        val onlyDeletedLeaf = fixtureResponse(discussion, owner.second, deleted = true)
        fixtureResponse(discussion, owner.second, onlyDeletedLeaf, deleted = true)
        val chainRoot = fixtureResponse(discussion, owner.second, deleted = true)
        val chainMiddle = fixtureResponse(discussion, owner.second, chainRoot, deleted = true)
        fixtureResponse(discussion, owner.second, chainMiddle, deleted = true)
        val hidden = fixtureResponse(discussion, owner.second, hidden = true)
        fixtureResponse(discussion, owner.second, hidden)
        val value = body(call(owner.first, "/v1/discussions/story/$target/responses"))
        assertEquals(setOf(normal.toString(), withChild.toString(), chainRoot.toString()), value["items"].map { it["id"].asText() }.toSet())
        assertEquals(3, value["total"].asInt())
        assertEquals(1, value["discussion"]["rootCount"].asInt())
        assertFalse(value.toString().contains(noChildren.toString()))
        for (row in value["items"].filter { it["deleted"].asBoolean() }) {
            assertTrue(row["body"].isNull)
            assertTrue(row["quote"].isNull)
            assertEquals(owner.second.toString(), row["author"]["id"].asText())
            assertEquals(1, row["childCount"].asInt())
            assertFalse(row["canReply"].asBoolean())
            assertFalse(row["canDelete"].asBoolean())
        }
    }

    /** 고정 구절과 보관 표시를 실제 반응 및 현재 프로필과 구분하고 닫힘의 삭제 권한을 유지한다. */
    @Test
    fun discussionRootsQuoteReactionAndPermissions() {
        val owner = member()
        val viewer = member()
        val other = member()
        val article = story(owner.second)
        val discussion = fixtureDiscussion("story", article.first)
        val root = fixtureResponse(discussion, viewer.second)
        sql.update("INSERT INTO app.response_quote(response_id,story_id,revision_id,representation,start_utf16,end_utf16,text) VALUES(?,?,?,'body',0,2,'본문')", root, article.first, article.second)
        sql.update("UPDATE app.response SET reference_display='{\"dateLabel\":\"보관 날짜\",\"excerptOnly\":true,\"baselineClaps\":900,\"evidenceRef\":\"synthetic\"}',edited_at='2026-12-02T00:00:00Z' WHERE id=?", root)
        sql.update("INSERT INTO app.response_reaction(actor_id,response_id,active,version) VALUES(?,?,true,7),(?,?,true,3)", owner.second, root, other.second, root)
        val path = "/v1/discussions/story/${article.first}/responses"
        val value = body(call(owner.first, path))["items"][0]
        assertEquals("cv1:${article.second}:body", value["quote"]["contentVersion"].asText())
        assertEquals("본문", value["quote"]["text"].asText())
        assertEquals(900, value["referenceClaps"].asInt())
        assertEquals(2, value["reaction"]["total"].asInt())
        assertEquals(7, value["reaction"]["version"].asInt())
        assertTrue(value["reaction"]["active"].asBoolean())
        assertTrue(value["excerptOnly"].asBoolean())
        assertEquals("합성 응답", value["body"].asText())
        val guest = body(call(null, path))["items"][0]
        assertEquals(2, guest["reaction"]["total"].asInt())
        assertEquals(0, guest["reaction"]["version"].asInt())
        assertFalse(guest["reaction"]["active"].asBoolean())
        assertFalse(guest["canReply"].asBoolean())
        val own = body(call(viewer.first, path))["items"][0]
        assertTrue(own["canReply"].asBoolean())
        assertTrue(own["canEdit"].asBoolean())
        assertTrue(own["canDelete"].asBoolean())
        sql.update("UPDATE app.discussion SET state='closed' WHERE id=?", discussion)
        val closed = body(call(viewer.first, path))["items"][0]
        assertFalse(closed["canReply"].asBoolean())
        assertFalse(closed["canEdit"].asBoolean())
        assertTrue(closed["canDelete"].asBoolean())
        sql.update("UPDATE app.discussion SET state='hidden' WHERE id=?", discussion)
        val hidden = body(call(viewer.first, path))
        assertTrue(hidden["items"].isEmpty)
        assertEquals(0, hidden["total"].asInt())
    }

    /** 소유자가 아닌 독자의 차단은 응답을 숨기지 않지만 해당 작성자에게 답하는 권한은 제한한다. */
    @Test
    fun discussionRootsReaderAndOwnerBlock() {
        val owner = member()
        val reader = member()
        val writer = member()
        val id = story(owner.second).first
        val discussion = fixtureDiscussion("story", id)
        val root = fixtureResponse(discussion, writer.second)
        fixtureResponse(discussion, reader.second, root)
        val path = "/v1/discussions/story/$id/responses"
        body(block(reader.first, writer.second, 0, true))
        val row = body(call(reader.first, path))["items"][0]
        assertEquals(root.toString(), row["id"].asText())
        assertFalse(row["canReply"].asBoolean())
        body(block(owner.first, writer.second, 0, true))
        assertTrue(body(call(owner.first, path))["items"].isEmpty)
        assertEquals(1, body(call(null, path))["items"].size())
    }

    /** cursor는 계정과 대상 및 정렬·미리보기·한도를 결속하고 중간 본문 변경을 거절한다. */
    @Test
    fun discussionRootsCursorBindingAndSourceChanges() {
        val owner = member()
        val viewer = member()
        val article = story(owner.second).first
        val discussion = fixtureDiscussion("story", article)
        val root = fixtureResponse(discussion, owner.second)
        fixtureResponse(discussion, viewer.second)
        val path = "/v1/discussions/story/$article/responses"
        val first = body(call(viewer.first, "$path?limit=1"))
        val cursor = first["nextCursor"].asText()
        for (query in listOf("limit=2", "limit=1&sort=recent", "limit=1&preview=true")) error(call(viewer.first, "$path?$query&cursor=$cursor"), 400, "INVALID_CURSOR")
        error(call(owner.first, "$path?limit=1&cursor=$cursor"), 400, "INVALID_CURSOR")
        error(call(viewer.first, "$path?limit=1&cursor=${cursor}x"), 400, "INVALID_CURSOR")
        val secondTarget = story(owner.second).first
        error(call(viewer.first, "/v1/discussions/story/$secondTarget/responses?limit=1&cursor=$cursor"), 400, "INVALID_CURSOR")
        sql.update("UPDATE app.response SET body='바뀐 본문' WHERE id=?", root)
        error(call(viewer.first, "$path?limit=1&cursor=$cursor"), 409, "COLLECTION_CHANGED")
        val refreshed = body(call(viewer.first, "$path?limit=1"))["nextCursor"].asText()
        sql.update("INSERT INTO app.response_reaction(actor_id,response_id,active) VALUES(?,?,true)", viewer.second, root)
        error(call(viewer.first, "$path?limit=1&cursor=$refreshed"), 409, "COLLECTION_CHANGED")
    }

    /** 페이지 입력은 enum과 boolean 및 빈 값과 중복 query를 구분해 거절한다. */
    @Test
    fun discussionRootsInputAndFailure() {
        val user = member()
        val article = story(user.second).first
        val discussion = fixtureDiscussion("story", article)
        fixtureResponse(discussion, user.second)
        val path = "/v1/discussions/story/$article/responses"
        for (query in listOf("sort=popular", "sort=", "sort=null", "preview=1", "preview=True", "preview=null", "preview=true&preview=false", "limit=0", "limit=101", "limit=1.5", "cursor=", "userId=${user.second}")) error(call(user.first, "$path?$query"), 400, "VALIDATION_FAILED")
        error(call(null, path, signed = "bad"), 401, "AUTH_INVALID")
        error(call(authUser(), path), 409, "ACCOUNT_NOT_INITIALIZED")
        error(call(user.first, path, "{}", "GET"), 400, "VALIDATION_FAILED")
        admin("REVOKE SELECT ON app.response_reaction FROM foundation_runtime")
        try {
            error(call(user.first, path), 503, "COUNT_UNAVAILABLE")
        } finally {
            admin("GRANT SELECT ON app.response_reaction TO foundation_runtime")
        }
        assertEquals(1, body(call(user.first, path))["items"].size())
    }

    /** 없는 토론은 가상 열린 상태이며 같은 식별자의 글과 목록을 섞거나 조회 중 생성하지 않는다. */
    @Test
    fun discussionStateVirtualAndTypedTargets() {
        val owner = member()
        val viewer = member()
        val id = story(owner.second).first
        sql.update("INSERT INTO app.story_list(id,owner_user_id,kind,name,name_key,description,visibility) VALUES(?,?,'custom','토론 목록','토론 목록','','public')", id, owner.second)
        val before = discussionRows()
        for (subject in listOf(null, viewer.first, owner.first)) {
            val value = body(call(subject, "/v1/discussions/story/$id"))
            assertTrue(value["id"].isNull)
            assertEquals("open", value["state"].asText())
            assertEquals(owner.second.toString(), value["owner"]["id"].asText())
            for (field in listOf("version", "responsesVersion", "rootCount", "referenceMissingRootCount")) assertEquals(0, value[field].asInt())
            assertEquals(subject != null, value["canWrite"].asBoolean())
            assertEquals(subject == owner.first, value["canManage"].asBoolean())
        }
        assertEquals(before, discussionRows())
        val discussion = fixtureDiscussion("story", id, "closed")
        fixtureResponse(discussion, viewer.second)
        sql.update("UPDATE app.discussion SET version=5,responses_version=8,reference_missing_roots=700,reference_evidence='synthetic' WHERE id=?", discussion)
        val closed = body(call(owner.first, "/v1/discussions/story/$id"))
        assertFalse(closed["canWrite"].asBoolean())
        assertTrue(closed["canManage"].asBoolean())
        assertEquals(listOf(5, 8, 1, 700), listOf("version", "responsesVersion", "rootCount", "referenceMissingRootCount").map { closed[it].asInt() })
        assertTrue(body(call(viewer.first, "/v1/discussions/list/$id"))["id"].isNull)
        sql.update("UPDATE app.discussion SET state='hidden' WHERE id=?", discussion)
        val hidden = body(call(owner.first, "/v1/discussions/story/$id"))
        assertEquals(0, hidden["rootCount"].asInt())
        assertEquals(0, hidden["referenceMissingRootCount"].asInt())
        assertFalse(hidden["canWrite"].asBoolean())
    }

    /** 토론 소유자의 차단은 본인 루트 집계만 바꾸고 일반 독자의 개인 차단을 전체 표시 정책으로 확대하지 않는다. */
    @Test
    fun discussionStateOwnerBlockAndRootCounts() {
        val owner = member()
        val writer = member()
        val reader = member()
        val id = story(owner.second).first
        val discussion = fixtureDiscussion("story", id)
        val root = fixtureResponse(discussion, writer.second)
        fixtureResponse(discussion, owner.second, root)
        fixtureResponse(discussion, owner.second, deleted = true)
        fixtureResponse(discussion, owner.second, hidden = true)
        body(block(reader.first, writer.second, 0, true))
        assertEquals(1, body(call(reader.first, "/v1/discussions/story/$id"))["rootCount"].asInt())
        body(block(owner.first, writer.second, 0, true))
        assertEquals(0, body(call(owner.first, "/v1/discussions/story/$id"))["rootCount"].asInt())
        assertEquals(1, body(call(null, "/v1/discussions/story/$id"))["rootCount"].asInt())
    }

    /** 토론 읽기는 직접 접근을 유지하며 Reading과 Publication의 관리 권한을 구분한다. */
    @Test
    fun discussionStateAccessAndPublication() {
        val owner = member()
        val viewer = member()
        val article = story(owner.second, visibility = "unlisted", memberOnly = true).first
        body(call(null, "/v1/discussions/story/$article"))
        body(call(viewer.first, "/v1/me/mutes/writer/${owner.second}", """{"operationId":"${UUID.randomUUID()}","expectedVersion":0,"muted":true}"""))
        body(call(viewer.first, "/v1/discussions/story/$article"))
        val reading = body(call(owner.first, "/v1/me/lists"))["items"][0]["id"].asText()
        assertTrue(body(call(owner.first, "/v1/discussions/list/$reading"))["canManage"].asBoolean())
        for (actor in listOf(null, viewer.first)) error(call(actor, "/v1/discussions/list/$reading"), 404, "RESOURCE_UNAVAILABLE")
        val publication = UUID.randomUUID()
        val list = UUID.randomUUID()
        sql.update("INSERT INTO app.publication(id,name,handle) VALUES(?,'합성 출판',?)", publication, "pub-$publication")
        sql.update("INSERT INTO app.story_list(id,owner_publication_id,kind,name,name_key,description,visibility) VALUES(?,?,'custom','출판 토론','출판 토론','','public')", list, publication)
        val value = body(call(viewer.first, "/v1/discussions/list/$list"))
        assertEquals("publication", value["owner"]["kind"].asText())
        assertFalse(value["canManage"].asBoolean())
        body(block(viewer.first, owner.second, 0, true))
        error(call(viewer.first, "/v1/discussions/story/$article"), 404, "RESOURCE_UNAVAILABLE")
        error(call(viewer.first, "/v1/discussions/story/${UUID.randomUUID()}"), 404, "RESOURCE_UNAVAILABLE")
    }

    /** 토론 상태 입력과 선택 인증은 실제 HTTP 필터에서 엄격하게 검증한다. */
    @Test
    fun discussionStateInvalidInputAndIdentity() {
        val user = member()
        val path = "/v1/discussions/story/${story(user.second).first}"
        error(call(null, path, signed = "malformed"), 401, "AUTH_INVALID")
        error(call(authUser(), path), 409, "ACCOUNT_NOT_INITIALIZED")
        error(call(user.first, path, signed = token(user.first, "service")), 401, "AUTH_INVALID")
        for (suffix in listOf("?userId=${user.second}", "?kind=story&kind=list", "?limit=1")) error(call(user.first, path + suffix), 400, "VALIDATION_FAILED")
        error(call(user.first, path, "{}", "GET"), 400, "VALIDATION_FAILED")
        error(call(user.first, path.replace("/story/", "/article/")), 400, "VALIDATION_FAILED")
        error(call(user.first, "/v1/discussions/story/bad"), 400, "VALIDATION_FAILED")
    }

    /** 토론 원본과 집계 또는 개인 필터 장애는 빈 열린 토론으로 바꾸지 않는다. */
    @Test
    fun discussionStateFailuresAreClosed() {
        val user = member()
        val id = story(member().second).first
        fixtureDiscussion("story", id)
        for ((table, code) in listOf("response" to "COUNT_UNAVAILABLE", "block" to "FILTER_UNAVAILABLE")) {
            admin("REVOKE SELECT ON app.$table FROM foundation_runtime")
            try {
                error(call(user.first, "/v1/discussions/story/$id"), 503, code)
            } finally {
                admin("GRANT SELECT ON app.$table TO foundation_runtime")
            }
        }
    }

    /** 합성 토론은 시험 DB에만 생성하며 제품 GET으로 보충하지 않는다. */
    private fun fixtureDiscussion(kind: String, id: UUID, state: String = "open"): UUID {
        val discussion = UUID.randomUUID()
        sql.update("INSERT INTO app.discussion(id,target_kind,${if (kind == "story") "story_id" else "list_id"},state) VALUES(?,?,?,?)", discussion, kind, id, state)
        return discussion
    }

    /** 합성 응답은 직접 부모와 삭제 표시를 명시하여 실제 PostgreSQL 제약 아래 준비한다. */
    private fun fixtureResponse(discussion: UUID, author: UUID, parent: UUID? = null, deleted: Boolean = false, hidden: Boolean = false): UUID {
        val id = UUID.randomUUID()
        sql.update("INSERT INTO app.response(id,discussion_id,author_id,parent_id,body,deleted,hidden) VALUES(?,?,?,?,?,?,?)", id, discussion, author, parent, if (deleted) null else "합성 응답", deleted, hidden)
        return id
    }

    /** 조회 전후 전체 토론 원본과 receipt를 별도 연결로 비교한다. */
    private fun discussionRows(): List<String> = listOf("discussion", "response", "response_quote", "response_reaction", "command_receipt").map { checkNotNull(sql.queryForObject("SELECT coalesce(jsonb_agg(to_jsonb(x) ORDER BY to_jsonb(x)::text),'[]')::text FROM app.$it x", String::class.java)) }

    /** 다른 기여자를 차단해도 합계는 보존되고 과거 성공은 다른 사용자의 최신 변경을 투영한다. */
    @Test
    fun clapOtherContributorBlockAndReplayTotals() {
        for (kind in listOf("story", "list")) {
            val owner = member()
            val viewer = member()
            val other = member()
            val id = if (kind == "story") story(owner.second).first else fixtureList(owner.second)
            val addOperation = UUID.randomUUID()
            val resetOperation = UUID.randomUUID()
            body(clap(viewer.first, kind, id, 0, operation = addOperation))
            repeat(3) { body(clap(other.first, kind, id, it.toLong())) }
            body(block(viewer.first, other.second, 0, true))
            val before = clapRows()
            for (actor in listOf(null, viewer.first, other.first, owner.first)) assertEquals(4, body(call(actor, clapPath(kind, id)))["total"].asInt())
            assertEquals(before, clapRows())
            val reset = body(clap(viewer.first, kind, id, 1, "resetMine", resetOperation))
            assertEquals(3, reset["current"]["value"]["total"].asInt())
            val oldAdd = body(clap(viewer.first, kind, id, 0, operation = addOperation))
            assertTrue(oldAdd["replayed"].asBoolean())
            assertEquals(1, oldAdd["appliedVersion"].asInt())
            assertEquals(2, oldAdd["current"]["value"]["version"].asInt())
            assertEquals(0, oldAdd["current"]["value"]["mine"].asInt())
            assertEquals(3, oldAdd["current"]["value"]["total"].asInt())
            body(clap(other.first, kind, id, 3, "resetMine"))
            val oldReset = body(clap(viewer.first, kind, id, 1, "resetMine", resetOperation))
            assertTrue(oldReset["replayed"].asBoolean())
            assertEquals(2, oldReset["appliedVersion"].asInt())
            assertEquals(0, oldReset["current"]["value"]["total"].asInt())
            assertEquals(0, sql.queryForObject("SELECT sum(count) FROM app.clap_contribution WHERE ${if (kind == "story") "story_id" else "list_id"}=?", Int::class.java, id))
            assertEquals(1, count("app.clap_contribution", "actor_id", viewer.second))
            assertEquals(1, count("app.clap_contribution", "actor_id", other.second))
        }
    }

    /** 다른 actor의 초기화와 추가가 같은 대상을 두고 경합해도 각 기여와 현재 합계를 보존한다. */
    @Test
    fun clapDifferentActorsResetAndAddSerialize() {
        for (kind in listOf("story", "list")) {
            for (resetFirst in listOf(true, false)) {
                val owner = member()
                val resetting = member()
                val adding = member()
                val id = if (kind == "story") story(owner.second).first else fixtureList(owner.second)
                fixtureClap(resetting.second, kind, id, 20, 1)
                fixtureClap(adding.second, kind, id, 4, 1)
                val resetOperation = UUID.randomUUID()
                val addOperation = UUID.randomUUID()

                /** 본인 기여 전체 초기화의 동일 명령을 유지한다. */
                val reset = { clap(resetting.first, kind, id, 1, "resetMine", resetOperation) }

                /** 다른 사용자의 한 번 추가를 독립 명령으로 제출한다. */
                val add = { clap(adding.first, kind, id, 1, operation = addOperation) }
                val firstActor = if (resetFirst) resetting.second else adding.second
                val result = ordered("clap_contribution", "UPDATE", "WHEN (NEW.actor_id='$firstActor')", if (resetFirst) reset else add, if (resetFirst) add else reset)
                assertEquals(if (resetFirst) 4 else 25, body(result.first)["current"]["value"]["total"].asInt())
                assertEquals(5, body(result.second)["current"]["value"]["total"].asInt())
                val rows = sql.queryForList("SELECT actor_id,count,version FROM app.clap_contribution WHERE ${if (kind == "story") "story_id" else "list_id"}=?", id).associateBy { it["actor_id"] }
                assertEquals(0, (rows.getValue(resetting.second)["count"] as Number).toInt())
                assertEquals(5, (rows.getValue(adding.second)["count"] as Number).toInt())
                assertTrue(rows.values.all { (it["version"] as Number).toInt() == 2 })
                for (replay in listOf(reset(), add())) {
                    val value = body(replay)
                    assertTrue(value["replayed"].asBoolean())
                    assertEquals(2, value["appliedVersion"].asInt())
                    assertEquals(5, value["current"]["value"]["total"].asInt())
                }
            }
        }
    }

    /** 먼저 시작한 미확정 쓰기와 겹친 조회는 잠금 없이 이전 확정 상태를 읽고 다음 조회에서 변경을 본다. */
    @Test
    fun clapReadWhileCommandIsUncommitted() {
        for (mode in listOf("add", "reset", "block", "private", "delete")) {
            val owner = member()
            val viewer = member()
            val kind = if (mode in setOf("private", "delete")) "list" else "story"
            val id = if (kind == "story") story(owner.second).first else fixtureList(owner.second)
            body(clap(viewer.first, kind, id, 0))
            val table = when (mode) {
                "block" -> "block"
                "private", "delete" -> "story_list"
                else -> "clap_contribution"
            }
            val event = if (mode == "block") "INSERT" else "UPDATE"
            val condition = if (table == "story_list") "NEW.id='$id'" else "NEW.actor_id='${viewer.second}'"
            admin("CREATE FUNCTION app.clap_read_pause() RETURNS trigger LANGUAGE plpgsql AS 'BEGIN PERFORM pg_advisory_xact_lock(71239); RETURN NEW; END'; CREATE TRIGGER clap_read_pause BEFORE $event ON app.$table FOR EACH ROW WHEN ($condition) EXECUTE FUNCTION app.clap_read_pause()")
            val pool = Executors.newFixedThreadPool(2)
            try {
                db.admin().use { guard ->
                    guard.autoCommit = false
                    try {
                        guard.createStatement().use { it.execute("SELECT pg_advisory_xact_lock(71239)") }
                        val pending = pool.submit<HttpResponse<String>> {
                            when (mode) {
                                "add" -> clap(viewer.first, kind, id, 1)
                                "reset" -> clap(viewer.first, kind, id, 1, "resetMine")
                                "block" -> block(viewer.first, owner.second, 0, true)
                                "private" -> visibility(owner.first, id, 1, "private")
                                else -> deleteList(owner.first, id, 1)
                            }
                        }
                        awaitLocks(guard, 1)
                        val read = pool.submit<HttpResponse<String>> { call(viewer.first, clapPath(kind, id)) }
                        val old = body(read.get(1, TimeUnit.SECONDS))
                        assertEquals(listOf(1, 1, 1), listOf("mine", "total", "version").map { old[it].asInt() })
                        assertFalse(pending.isDone)
                        assertEquals(1, sql.queryForObject("SELECT count FROM app.clap_contribution WHERE actor_id=?", Int::class.java, viewer.second))
                        guard.commit()
                        body(pending.get(15, TimeUnit.SECONDS))
                    } finally {
                        guard.rollback()
                    }
                }
            } finally {
                pool.shutdownNow()
                assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS))
                admin("DROP TRIGGER clap_read_pause ON app.$table; DROP FUNCTION app.clap_read_pause()")
            }
            if (mode in setOf("add", "reset")) {
                val current = body(call(viewer.first, clapPath(kind, id)))
                assertEquals(if (mode == "add") 2 else 0, current["mine"].asInt())
                assertEquals(2, current["version"].asInt())
            } else {
                error(call(viewer.first, clapPath(kind, id)), 404, "RESOURCE_UNAVAILABLE")
            }
        }
    }

    /** 서로 다른 actor가 같은 대상을 기다려도 합계는 직렬 승인 결과와 정확히 일치한다. */
    @Test
    fun clapMultipleActorsSerializeOnTarget() {
        for (kind in listOf("story", "list")) {
            val owner = member()
            val people = List(3) { member() }
            val id = if (kind == "story") story(owner.second).first else fixtureList(owner.second)
            val table = if (kind == "story") "story" else "story_list"
            val pool = Executors.newFixedThreadPool(3)
            val start = java.util.concurrent.CountDownLatch(1)
            try {
                db.admin().use { guard ->
                    guard.autoCommit = false
                    try {
                        guard.createStatement().use { it.execute("SELECT id FROM app.$table WHERE id='$id' FOR NO KEY UPDATE") }
                        val pending = people.map { user ->
                            pool.submit<HttpResponse<String>> {
                                check(start.await(5, TimeUnit.SECONDS))
                                clap(user.first, kind, id, 0)
                            }
                        }
                        start.countDown()
                        awaitLocks(guard, 3)
                        assertTrue(pending.none { it.isDone })
                        guard.commit()
                        assertEquals(listOf(1, 2, 3), pending.map { body(it.get(15, TimeUnit.SECONDS))["current"]["value"]["total"].asInt() }.sorted())
                    } finally {
                        guard.rollback()
                    }
                }
            } finally {
                start.countDown()
                pool.shutdownNow()
                assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS))
            }
            assertEquals(3, body(call(null, clapPath(kind, id)))["total"].asInt())
            assertEquals(3, sql.queryForObject("SELECT sum(count) FROM app.clap_contribution WHERE target_kind=? AND ${if (kind == "story") "story_id" else "list_id"}=?", Int::class.java, kind, id))
        }
    }

    /** 상대 소유자의 배타 잠금 없이 자기 actor와 대상 원본만으로 기여를 확정한다. */
    @Test
    fun clapDoesNotExclusivelyLockForeignOwner() {
        val owner = member()
        val viewer = member()
        for ((kind, id) in listOf("story" to story(owner.second).first, "list" to fixtureList(owner.second))) {
            db.admin().use { guard ->
                guard.autoCommit = false
                try {
                    guard.createStatement().use { it.execute("SELECT id FROM app.app_user WHERE id='${owner.second}' FOR NO KEY UPDATE") }
                    assertEquals(1, body(clap(viewer.first, kind, id, 0))["current"]["value"]["mine"].asInt())
                } finally {
                    guard.rollback()
                }
            }
        }
    }

    /** Block과 add·reset의 양방향 실제 잠금 대기는 먼저 확정된 현재 접근을 따른다. */
    @Test
    fun clapOrderedBlockAndCommand() {
        for (kind in listOf("story", "list")) {
            for (action in listOf("addOne", "resetMine")) {
                for (blockFirst in listOf(true, false)) {
                    val owner = member()
                    val user = member()
                    val id = if (kind == "story") story(owner.second).first else fixtureList(owner.second)
                    val expected = if (action == "resetMine") {
                        body(clap(user.first, kind, id, 0))
                        1L
                    } else {
                        0L
                    }
                    val operation = UUID.randomUUID()

                    /** 같은 요청의 재전송까지 확인할 반응 명령을 유지한다. */
                    val change = { clap(user.first, kind, id, expected, action, operation) }

                    /** 같은 actor의 Block을 실제 제품 명령으로 확정한다. */
                    val deny = { block(user.first, owner.second, 0, true) }
                    val pair = if (blockFirst) ordered("block", "INSERT", "WHEN (NEW.actor_id='${user.second}')", deny, change) else ordered("clap_contribution", if (expected == 0L) "INSERT" else "UPDATE", "WHEN (NEW.actor_id='${user.second}')", change, deny)
                    body(pair.first)
                    if (blockFirst) error(pair.second, 404, "RESOURCE_UNAVAILABLE") else body(pair.second)
                    val row = sql.queryForList("SELECT count,version FROM app.clap_contribution WHERE actor_id=?", user.second)
                    if (blockFirst && expected == 0L) {
                        assertTrue(row.isEmpty())
                    } else {
                        assertEquals(if (blockFirst || action == "addOne") 1 else 0, (row.single()["count"] as Number).toInt())
                        assertEquals(expected + if (blockFirst) 0 else 1, (row.single()["version"] as Number).toLong())
                    }
                    if (!blockFirst) assertEquals("unavailable", body(change())["current"]["status"].asText())
                }
            }
        }
    }

    /** 목록 공개 철회·삭제와 다른 사용자의 반응은 목록 잠금에서 양방향으로 직렬화된다. */
    @Test
    fun clapOrderedListWithdrawalAndCommand() {
        for (deleting in listOf(false, true)) {
            for (action in listOf("addOne", "resetMine")) {
                for (withdrawFirst in listOf(true, false)) {
                    val owner = member()
                    val user = member()
                    val id = fixtureList(owner.second)
                    val expected = if (action == "resetMine") {
                        body(clap(user.first, "list", id, 0))
                        1L
                    } else {
                        0L
                    }
                    val operation = UUID.randomUUID()

                    /** 동일한 반응 입력을 경합과 재전송에서 재사용한다. */
                    val change = { clap(user.first, "list", id, expected, action, operation) }

                    /** 목록 소유자의 공개 철회 또는 삭제를 확정한다. */
                    val withdraw = { if (deleting) deleteList(owner.first, id, 1) else visibility(owner.first, id, 1, "private") }
                    val pair = if (withdrawFirst) ordered("story_list", "UPDATE", "WHEN (NEW.id='$id')", withdraw, change) else ordered("clap_contribution", if (expected == 0L) "INSERT" else "UPDATE", "WHEN (NEW.actor_id='${user.second}')", change, withdraw)
                    body(pair.first)
                    if (withdrawFirst) error(pair.second, 404, "RESOURCE_UNAVAILABLE") else body(pair.second)
                    assertEquals(if (withdrawFirst && expected == 0L) 0 else 1, count("app.clap_contribution", "actor_id", user.second))
                    if (!withdrawFirst) assertEquals("unavailable", body(change())["current"]["status"].asText())
                    val list = sql.queryForMap("SELECT visibility,deleted_at FROM app.story_list WHERE id=?", id)
                    if (deleting) assertTrue(list["deleted_at"] != null) else assertEquals("private", list["visibility"])
                }
            }
        }
    }

    /** 겹친 조회는 접근과 집계를 한 snapshot으로 반환하고 다음 조회는 확정된 변경을 따른다. */
    @Test
    fun clapReadSnapshotOverlapsContributionAndAccess() {
        for (mode in listOf("contribution", "block", "private", "delete")) {
            val owner = member()
            val user = member()
            val kind = if (mode in setOf("private", "delete")) "list" else "story"
            val id = if (kind == "story") story(owner.second).first else fixtureList(owner.second)
            val ready = java.util.concurrent.CountDownLatch(1)
            val release = java.util.concurrent.CountDownLatch(1)
            val pool = Executors.newSingleThreadExecutor()
            try {
                com.kostolany.reading.ReadingJdbcObservation.beforeNextQuery.set(
                    "SELECT coalesce(max(count)" to {
                        ready.countDown()
                        check(release.await(15, TimeUnit.SECONDS))
                    },
                )
                val pending = pool.submit<HttpResponse<String>> { call(user.first, clapPath(kind, id)) }
                assertTrue(ready.await(5, TimeUnit.SECONDS))
                assertFalse(pending.isDone)
                body(
                    when (mode) {
                        "contribution" -> clap(user.first, kind, id, 0)
                        "block" -> block(user.first, owner.second, 0, true)
                        "private" -> visibility(owner.first, id, 1, "private")
                        else -> deleteList(owner.first, id, 1)
                    },
                )
                release.countDown()
                val old = body(pending.get(15, TimeUnit.SECONDS))
                assertEquals(listOf(0, 0, 0), listOf("mine", "total", "version").map { old[it].asInt() })
                if (mode == "contribution") assertEquals(1, body(call(user.first, clapPath(kind, id)))["mine"].asInt()) else error(call(user.first, clapPath(kind, id)), 404, "RESOURCE_UNAVAILABLE")
            } finally {
                release.countDown()
                com.kostolany.reading.ReadingJdbcObservation.beforeNextQuery.set(null)
                pool.shutdownNow()
                assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS))
            }
        }
    }

    /** revision 변경을 기다린 박수는 새 원본을 재조회하며 옛 JOIN snapshot으로 접근을 오판하지 않는다. */
    @Test
    fun clapWaitsForCurrentRevision() {
        val user = member()
        val article = story(member().second)
        val replacement = UUID.randomUUID()
        val pool = Executors.newSingleThreadExecutor()
        try {
            db.admin().use { guard ->
                guard.autoCommit = false
                try {
                    guard.createStatement().use {
                        it.execute("INSERT INTO app.published_revision(id,story_id,revision_number,kind,title,payload,presentation,content_hash,reading_minutes) SELECT '$replacement',story_id,2,kind,title,payload,presentation,content_hash,reading_minutes FROM app.published_revision WHERE id='${article.second}'")
                        it.execute("UPDATE app.story SET current_revision_id='$replacement' WHERE id='${article.first}'")
                    }
                    val pending = pool.submit<HttpResponse<String>> { clap(user.first, "story", article.first, 0) }
                    awaitLocks(guard, 1)
                    assertFalse(pending.isDone)
                    guard.commit()
                    assertEquals(1, body(pending.get(15, TimeUnit.SECONDS))["current"]["value"]["mine"].asInt())
                } finally {
                    guard.rollback()
                }
            }
        } finally {
            pool.shutdownNow()
            assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS))
        }
        assertEquals(replacement, sql.queryForObject("SELECT current_revision_id FROM app.story WHERE id=?", UUID::class.java, article.first))
    }

    /** 카드의 실제 합계와 보관 숫자를 분리하고 변경 후 과거 페이지 혼합을 거절한다. */
    @Test
    fun clapConnectsCardsAndInvalidatesPages() {
        val owner = member()
        val user = member()
        val base = story(owner.second).first
        val articles = List(2) { story(owner.second, presentation = """{"bodyCoverage":"captured","interactionLabels":{"claps":18000,"roots":2,"evidenceRef":"synthetic"}}""").first }
        val list = fixtureList(owner.second)
        articles.forEachIndexed { index, id ->
            body(add(owner.first, list, id, index + 1L))
            sql.update("INSERT INTO app.discovery_placement(id,context_kind,context_story_id,slot,target_kind,story_id,position) VALUES(?,'story',?,'related','story',?,?)", UUID.randomUUID(), base, id, index)
        }
        val related = "/v1/stories/$base/related-stories?section=related&limit=1"
        val items = "/v1/lists/$list/items?limit=1"
        val pages = listOf(related, items).associateWith { body(call(user.first, it)) }
        val before = body(call(user.first, "/v1/stories/${articles[0]}"))
        body(clap(user.first, "story", articles[0], 0))
        body(clap(owner.first, "story", articles[0], 0))
        for ((path, page) in pages) {
            error(call(user.first, "$path&cursor=${page["nextCursor"].asText()}"), 409, "COLLECTION_CHANGED")
            val first = body(call(user.first, path))["items"][0]
            val card = if (path == items) first["story"] else first
            assertEquals(2, card["claps"].asInt())
            assertEquals(18000, card["referenceDisplay"]["claps"].asInt())
        }
        body(clap(user.first, "story", articles[0], 1, "resetMine"))
        assertEquals(1, body(call(null, related))["items"][0]["claps"].asInt())
        assertEquals(before, body(call(user.first, "/v1/stories/${articles[0]}")))
        assertEquals(3L, sql.queryForObject("SELECT version FROM app.story_list WHERE id=?", Long::class.java, list))
    }

    /** 같은 UUID의 실제 명령과 Reading·Publication 접근을 분리하고 기존 개인 원본을 보존한다. */
    @Test
    fun clapTypedWritesAndBusinessPreservation() {
        val user = member()
        val author = member()
        val article = story(author.second)
        val id = article.first
        sql.update("INSERT INTO app.story_list(id,owner_user_id,kind,name,name_key,description,visibility) VALUES(?,?,'custom','같은 식별자','같은 식별자','','public')", id, author.second)
        val reading = UUID.fromString(body(call(user.first, "/v1/me/lists"))["items"][0]["id"].asText())
        val item = body(add(user.first, reading, id, 1))["current"]["value"]["item"]
        body(note(user.first, reading, id, UUID.fromString(item["incarnation"].asText()), 1, "보존 메모"))
        val operation = UUID.randomUUID()
        body(highlight(user.first, highlightInput(article, 0, operation = operation)))
        body(visit(user.first, historyContext(user.first, id)))
        val lifetime = scope(user.first)
        body(call(user.first, "/v1/me/hidden-stories/$id", """{"operationId":"${UUID.randomUUID()}","expectedVersion":0,"hidden":true,"scopeId":"$lifetime"}"""))
        body(call(user.first, "/v1/me/mutes/writer/${author.second}", """{"operationId":"${UUID.randomUUID()}","expectedVersion":0,"muted":true}"""))
        val tables = listOf("app_user", "profile", "reading_preference", "display_preference", "onboarding_progress", "story", "published_revision", "story_list", "list_item", "list_item_removal", "saved_list", "library_undo_scope", "follow", "mute", "block", "hidden_story", "highlight", "reading_history", "history_story_boundary", "library_user_state", "measurement_receipt", "recognized_measurement")
        val before = tables.associateWith { table -> sql.queryForObject("SELECT coalesce(jsonb_agg(to_jsonb(t) ORDER BY to_jsonb(t)::text),'[]'::jsonb)::text FROM app.$table t", String::class.java) }
        body(clap(user.first, "story", id, 0, operation = operation))
        body(clap(user.first, "story", id, 1))
        body(clap(user.first, "list", id, 0))
        assertEquals(2, body(call(user.first, clapPath("story", id)))["mine"].asInt())
        assertEquals(1, body(call(user.first, clapPath("list", id)))["mine"].asInt())
        body(clap(user.first, "story", id, 2, "resetMine"))
        body(clap(user.first, "list", reading, 0))
        error(clap(author.first, "list", reading, 0), 404, "RESOURCE_UNAVAILABLE")
        assertEquals(before, tables.associateWith { table -> sql.queryForObject("SELECT coalesce(jsonb_agg(to_jsonb(t) ORDER BY to_jsonb(t)::text),'[]'::jsonb)::text FROM app.$table t", String::class.java) })
        val publication = UUID.randomUUID()
        val publicationList = UUID.randomUUID()
        sql.update("INSERT INTO app.publication(id,name,handle) VALUES(?,'합성 출판',?)", publication, "clap-$publication")
        sql.update("INSERT INTO app.story_list(id,owner_publication_id,kind,name,name_key,description,visibility) VALUES(?,?,'custom','출판 목록','출판 목록','','public')", publicationList, publication)
        body(clap(user.first, "list", publicationList, 0))
        assertFalse(body(call(user.first, "/v1/lists/$publicationList"))["canManage"].asBoolean())
        sql.update("UPDATE app.story_list SET visibility='private' WHERE id=?", publicationList)
        error(clap(user.first, "list", publicationList, 1, "resetMine"), 404, "RESOURCE_UNAVAILABLE")
    }

    /** 교착·직렬화 실패의 제한 재시도는 새 거래에서 실행하고 두 번 실패하면 부분 저장 없이 종료한다. */
    @Test
    fun clapDatabaseRetryBudgetAndTimeout() {
        for (state in listOf("40P01", "40001")) {
            for (always in listOf(false, true)) {
                val user = member()
                val id = story(user.second).first
                val operation = UUID.randomUUID()
                admin("CREATE SEQUENCE app.clap_retry_attempt; CREATE FUNCTION app.clap_retry() RETURNS trigger LANGUAGE plpgsql SECURITY DEFINER AS 'BEGIN IF nextval(''app.clap_retry_attempt'') <= ${if (always) 2 else 1} THEN RAISE EXCEPTION USING ERRCODE=''$state'', MESSAGE=''synthetic retry''; END IF; RETURN NEW; END'; CREATE TRIGGER clap_retry BEFORE INSERT ON app.clap_contribution FOR EACH ROW EXECUTE FUNCTION app.clap_retry()")
                try {
                    val result = clap(user.first, "story", id, 0, operation = operation)
                    if (always) {
                        error(result, 503, "WRITE_RETRY_REQUIRED")
                        assertEquals("sameOperation", mapper.readTree(result.body())["retry"].asText())
                        assertEquals(0, count("app.clap_contribution", "actor_id", user.second))
                        assertEquals(0, sql.queryForObject("SELECT count(*) FROM app.command_receipt WHERE actor_id=? AND command_kind='community.clap.command'", Int::class.java, user.second))
                    } else {
                        assertEquals(1, body(result)["current"]["value"]["version"].asInt())
                    }
                    db.admin().use { c ->
                        c.createStatement().use { q ->
                            q.executeQuery("SELECT last_value FROM app.clap_retry_attempt").use { r ->
                                assertTrue(r.next())
                                assertEquals(2, r.getInt(1))
                            }
                        }
                    }
                } finally {
                    admin("DROP TRIGGER clap_retry ON app.clap_contribution; DROP FUNCTION app.clap_retry(); DROP SEQUENCE app.clap_retry_attempt")
                }
                assertEquals(!always, body(clap(user.first, "story", id, 0, operation = operation))["replayed"].asBoolean())
            }
        }
        val user = member()
        val id = fixtureList(member().second)
        db.admin().use { guard ->
            guard.autoCommit = false
            try {
                guard.createStatement().use { it.execute("SELECT id FROM app.story_list WHERE id='$id' FOR NO KEY UPDATE") }
                error(clap(user.first, "list", id, 0), 503, "WRITE_RETRY_REQUIRED")
                assertEquals(0, count("app.clap_contribution", "actor_id", user.second))
            } finally {
                guard.rollback()
            }
        }
    }

    /** 기여 행 수에 비례한 추가 SQL 없이 단일 합계를 읽고 작은 합성 자료의 실행 계획을 보관한다. */
    @Test
    fun clapAggregateQueryCountAndPlan() {
        val user = member()
        val id = story(user.second).first
        com.kostolany.reading.ReadingJdbcObservation.queries.set(0)
        body(call(user.first, clapPath("story", id)))
        val small = com.kostolany.reading.ReadingJdbcObservation.queries.get()
        repeat(10) { fixtureClap(member().second, "story", id, 1, 1) }
        com.kostolany.reading.ReadingJdbcObservation.queries.set(0)
        assertEquals(10, body(call(user.first, clapPath("story", id)))["total"].asInt())
        val large = com.kostolany.reading.ReadingJdbcObservation.queries.get()
        assertEquals(small, large)
        val plan = sql.queryForObject("EXPLAIN (ANALYZE,BUFFERS,FORMAT JSON) SELECT coalesce(max(count) FILTER (WHERE actor_id=?),0),coalesce(sum(count),0),coalesce(max(version) FILTER (WHERE actor_id=?),0) FROM app.clap_contribution WHERE target_kind='story' AND story_id=?", String::class.java, user.second, user.second, id)
        val output = java.nio.file.Path.of("build/reports/clap-query-plan.json")
        java.nio.file.Files.writeString(output, mapper.writeValueAsString(mapOf("smallQueries" to small, "tenContributorsQueries" to large, "plan" to mapper.readTree(plan))))
    }

    /** 최초 영 초기화도 버전을 남기고 반복 승인·한도·다른 사용자의 합계를 정확히 구분한다. */
    @Test
    fun clapCommandLifecycleAndFiftyLimit() {
        for (kind in listOf("story", "list")) {
            val user = member()
            val other = member()
            val id = if (kind == "story") story(user.second).first else fixtureList(user.second)
            for (version in 0L..1L) {
                val value = body(clap(user.first, kind, id, version, "resetMine"))
                assertEquals(version + 1, value["appliedVersion"].asLong())
                assertEquals(0, value["current"]["value"]["mine"].asInt())
            }
            body(clap(other.first, kind, id, 0))
            for (count in 1..50) {
                val value = body(clap(user.first, kind, id, count + 1L))["current"]["value"]
                assertEquals(count, value["mine"].asInt())
                assertEquals(count + 1, value["total"].asInt())
                assertEquals(count + 2, value["version"].asInt())
            }
            val before = clapRows()
            val receipts = count("app.command_receipt", "actor_id", user.second)
            error(clap(user.first, kind, id, 52), 409, "CLAP_LIMIT_REACHED")
            assertEquals(before, clapRows())
            assertEquals(receipts, count("app.command_receipt", "actor_id", user.second))
            val reset = body(clap(user.first, kind, id, 52, "resetMine"))["current"]["value"]
            assertEquals(0, reset["mine"].asInt())
            assertEquals(1, reset["total"].asInt())
            assertEquals(53, reset["version"].asInt())
            assertEquals(2, body(clap(user.first, kind, id, 53))["current"]["value"]["total"].asInt())
            assertEquals(1, count("app.clap_contribution", "actor_id", user.second))
        }
    }

    /** 백 번의 같은 명령과 과거 add·reset 재전송은 후속 의도를 되돌리지 않는다. */
    @Test
    fun clapReplayKeepsCurrentIntentAndFingerprint() {
        val user = member()
        val id = story(member().second).first
        val add = UUID.randomUUID()
        val reset = UUID.randomUUID()
        body(clap(user.first, "story", id, 0, operation = add))
        repeat(100) { assertTrue(body(clap(user.first, "story", id, 0, operation = add))["replayed"].asBoolean()) }
        body(clap(user.first, "story", id, 1, "resetMine", reset))
        val oldAdd = body(clap(user.first, "story", id, 0, operation = add))
        assertEquals(1, oldAdd["appliedVersion"].asInt())
        assertEquals(0, oldAdd["current"]["value"]["mine"].asInt())
        body(clap(user.first, "story", id, 2))
        val oldReset = body(clap(user.first, "story", id, 1, "resetMine", reset))
        assertEquals(2, oldReset["appliedVersion"].asInt())
        assertEquals(3, oldReset["current"]["value"]["version"].asInt())
        assertEquals(1, oldReset["current"]["value"]["mine"].asInt())
        error(clap(user.first, "story", id, 0, "resetMine", add), 409, "OPERATION_CONFLICT")
        error(clap(user.first, "story", id, 3, operation = add), 409, "OPERATION_CONFLICT")
        error(clap(user.first, "story", UUID.randomUUID(), 0, operation = add), 409, "OPERATION_CONFLICT")
        error(clap(user.first, "list", id, 0, operation = add), 409, "OPERATION_CONFLICT")
        error(clap(user.first, "story", id, 0), 409, "VERSION_CONFLICT")
        body(clap(member().first, "story", id, 0, operation = add))
        assertEquals(3, sql.queryForObject("SELECT count(*) FROM app.command_receipt WHERE actor_id=? AND command_kind='community.clap.command'", Int::class.java, user.second))
        assertEquals(2, body(call(user.first, clapPath("story", id)))["total"].asInt())
    }

    /** 기여 버전 상한은 새 승인만 막고 성공 표식의 확인은 계속 허용한다. */
    @Test
    fun clapContributionCapacityAndRecovery() {
        val user = member()
        val id = fixtureList(member().second)
        fixtureClap(user.second, "list", id, 0, 9007199254740990)
        val operation = UUID.randomUUID()
        val saved = body(clap(user.first, "list", id, 9007199254740990, operation = operation))
        assertEquals(9007199254740991, saved["appliedVersion"].asLong())
        for (action in listOf("addOne", "resetMine")) error(clap(user.first, "list", id, 9007199254740991, action), 409, "VERSION_EXHAUSTED")
        assertTrue(body(clap(user.first, "list", id, 9007199254740990, operation = operation))["replayed"].asBoolean())
        assertEquals(1, sql.queryForObject("SELECT count(*) FROM app.command_receipt WHERE actor_id=? AND command_kind='community.clap.command'", Int::class.java, user.second))
        assertEquals(1, body(call(user.first, clapPath("list", id)))["mine"].asInt())
    }

    /** 필수 필드·타입·중복·권한 주입과 전송 정책을 제품 명령 경계에서 거절한다. */
    @Test
    fun clapCommandStrictInputAndAuthentication() {
        val user = member()
        val id = story(user.second).first
        val path = "/v1/reaction-targets/story/$id/clap-commands"
        val valid = """{"operationId":"${UUID.randomUUID()}","expectedContributionVersion":0,"action":"addOne"}"""
        error(call(null, path, valid, "POST"), 401, "AUTH_REQUIRED")
        error(call(authUser(), path, valid, "POST"), 409, "ACCOUNT_NOT_INITIALIZED")
        for (kind in listOf("service", "anonymous")) error(call(user.first, path, valid, "POST", signed = token(user.first, kind)), 401, "AUTH_INVALID")
        error(call(user.first, path, valid, "POST", signed = "invalid"), 401, "AUTH_INVALID")
        for (field in listOf("operationId", "expectedContributionVersion", "action")) {
            val missing = mapper.readTree(valid) as com.fasterxml.jackson.databind.node.ObjectNode
            missing.remove(field)
            error(call(user.first, path, missing.toString(), "POST"), 400, "VALIDATION_FAILED")
            error(call(user.first, path, (mapper.readTree(valid) as com.fasterxml.jackson.databind.node.ObjectNode).putNull(field).toString(), "POST"), 400, "VALIDATION_FAILED")
        }
        val invalid = listOf("{}", valid.replace("\"action\":\"addOne\"", "\"action\":null"), valid.replace("addOne", "toggle"), valid.replace("addOne", ""), valid.replace("\"action\":\"addOne\"", "\"action\":true"), valid.replace("\"expectedContributionVersion\":0", "\"expectedContributionVersion\":null"), valid.replace("\"expectedContributionVersion\":0", "\"expectedContributionVersion\":\"0\""), valid.replace("\"expectedContributionVersion\":0", "\"expectedContributionVersion\":1.5"), valid.replace("\"expectedContributionVersion\":0", "\"expectedContributionVersion\":-1"), valid.replace("\"expectedContributionVersion\":0", "\"expectedContributionVersion\":9007199254740992"), valid.replace("\"operationId\":\"", "\"operationId\":\"bad"), valid.dropLast(1) + ",\"action\":\"resetMine\"}", valid.dropLast(1) + ",\"actor\":\"${user.second}\"}", valid.dropLast(1) + ",\"mine\":50}", valid.dropLast(1) + ",\"sessionId\":\"${UUID.randomUUID()}\"}")
        for (input in invalid) error(call(user.first, path, input, "POST"), 400, "VALIDATION_FAILED")
        for (query in listOf("?userId=${user.second}", "?action=addOne&action=resetMine")) error(call(user.first, path + query, valid, "POST"), 400, "VALIDATION_FAILED")
        error(call(user.first, path, " ".repeat(65537), "POST"), 413, "PAYLOAD_TOO_LARGE")
        val raw = HttpRequest.newBuilder(URI("http://127.0.0.1:$port$path")).header("Authorization", "Bearer ${token(user.first)}").header("Content-Type", "text/plain").POST(HttpRequest.BodyPublishers.ofString(valid)).build()
        error(client.send(raw, HttpResponse.BodyHandlers.ofString()), 415, "UNSUPPORTED_MEDIA_TYPE")
        assertEquals(0, count("app.clap_contribution", "actor_id", user.second))
        error(call(user.first, path, valid, "POST", signed = token(user.first, "missingSession")), 401, "AUTH_INVALID")
    }

    /** 정상 상호작용 뒤 접근 철회는 새 reset도 막고 과거 성공의 원문 공개만 제한한다. */
    @Test
    fun clapRevokedAccessAndOldSuccess() {
        for (kind in listOf("story", "list")) {
            val owner = member()
            val user = member()
            val id = if (kind == "story") story(owner.second).first else fixtureList(owner.second)
            val operation = UUID.randomUUID()
            body(clap(user.first, kind, id, 0, operation = operation))
            body(block(user.first, owner.second, 0, true))
            for (action in listOf("addOne", "resetMine")) error(clap(user.first, kind, id, 1, action), 404, "RESOURCE_UNAVAILABLE")
            val replay = body(clap(user.first, kind, id, 0, operation = operation))
            assertTrue(replay["replayed"].asBoolean())
            assertEquals("unavailable", replay["current"]["status"].asText())
            assertFalse(replay["current"].has("value"))
            body(block(user.first, owner.second, 1, false))
            assertEquals(1, body(call(user.first, clapPath(kind, id)))["mine"].asInt())
            if (kind == "list") {
                body(visibility(owner.first, id, 1, "private"))
                error(clap(user.first, kind, id, 1, "resetMine"), 404, "RESOURCE_UNAVAILABLE")
                assertEquals("unavailable", body(clap(user.first, kind, id, 0, operation = operation))["current"]["status"].asText())
                body(visibility(owner.first, id, 2, "public"))
                assertEquals(1, body(call(user.first, clapPath(kind, id)))["mine"].asInt())
                body(call(owner.first, "/v1/lists/$id", method = "DELETE", headers = mapOf("Idempotency-Key" to UUID.randomUUID().toString(), "X-Expected-Version" to "3")))
            } else {
                body(block(user.first, owner.second, 2, true))
            }
            error(clap(user.first, kind, id, 1), 404, "RESOURCE_UNAVAILABLE")
            assertEquals("unavailable", body(clap(user.first, kind, id, 0, operation = operation))["current"]["status"].asText())
            assertEquals(1, count("app.clap_contribution", "actor_id", user.second))
        }
    }

    /** 원본 쓰기 뒤 receipt·현재 결과·지연 commit 실패는 기여와 성공 표식을 모두 되돌린다. */
    @Test
    fun clapFailuresRollbackAndRecover() {
        for (kind in listOf("story", "list")) {
            for (phase in listOf("receipt", "projection", "commit")) {
                val user = member()
                val id = if (kind == "story") story(user.second).first else fixtureList(user.second)
                for (action in listOf("addOne", "resetMine")) {
                    val expected = body(call(user.first, clapPath(kind, id)))["version"].asLong()
                    val operation = UUID.randomUUID()
                    val before = clapRows()
                    val receipts = count("app.command_receipt", "actor_id", user.second)
                    val effect = if (phase == "projection") "REVOKE SELECT ON app.clap_contribution FROM foundation_runtime; RETURN NEW;" else "RAISE EXCEPTION USING ERRCODE=''23514'', MESSAGE=''synthetic failure'';"
                    admin("CREATE FUNCTION app.clap_reject() RETURNS trigger LANGUAGE plpgsql SECURITY DEFINER SET search_path=pg_catalog AS 'BEGIN $effect END'")
                    val trigger = if (phase == "commit") "CREATE CONSTRAINT TRIGGER clap_reject AFTER INSERT ON app.command_receipt DEFERRABLE INITIALLY DEFERRED" else "CREATE TRIGGER clap_reject ${if (phase == "projection") "AFTER" else "BEFORE"} INSERT ON app.command_receipt"
                    admin("$trigger FOR EACH ROW WHEN (NEW.command_kind='community.clap.command') EXECUTE FUNCTION app.clap_reject()")
                    try {
                        error(clap(user.first, kind, id, expected, action, operation), if (phase == "projection") 503 else 500, if (phase == "projection") "COUNT_UNAVAILABLE" else "INTERNAL_ERROR")
                        assertTrue(sql.queryForObject("SELECT has_table_privilege('foundation_runtime','app.clap_contribution','SELECT')", Boolean::class.java)!!)
                    } finally {
                        admin("DROP TRIGGER clap_reject ON app.command_receipt; DROP FUNCTION app.clap_reject(); GRANT SELECT ON app.clap_contribution TO foundation_runtime")
                    }
                    assertEquals(before, clapRows())
                    assertEquals(receipts, count("app.command_receipt", "actor_id", user.second))
                    assertFalse(body(clap(user.first, kind, id, expected, action, operation))["replayed"].asBoolean())
                    assertTrue(body(clap(user.first, kind, id, expected, action, operation))["replayed"].asBoolean())
                }
            }
        }
    }

    /** 실제 actor 잠금 대기에서 최초 생성·동일 명령·서로 다른 입력·같은 버전의 경합을 검증한다. */
    @Test
    fun clapConcurrentFirstAndDuplicateCommands() {
        for (kind in listOf("story", "list")) {
            for (mode in listOf("first", "duplicate", "conflict", "reset")) {
                val user = member()
                val id = if (kind == "story") story(member().second).first else fixtureList(member().second)
                val operation = UUID.randomUUID()
                val results = concurrent(user.second, listOf({ clap(user.first, kind, id, 0, operation = operation) }, { clap(user.first, kind, id, 0, if (mode in setOf("conflict", "reset")) "resetMine" else "addOne", if (mode in setOf("duplicate", "conflict")) operation else UUID.randomUUID()) }))
                if (mode == "duplicate") {
                    assertEquals(listOf(false, true), results.map { body(it)["replayed"].asBoolean() }.sorted())
                } else {
                    assertEquals(listOf(200, 409), results.map { it.statusCode() }.sorted())
                    error(results.single { it.statusCode() == 409 }, 409, if (mode == "conflict") "OPERATION_CONFLICT" else "VERSION_CONFLICT")
                }
                val value = body(call(user.first, clapPath(kind, id)))
                assertEquals(1, value["version"].asInt())
                assertEquals(1, count("app.clap_contribution", "actor_id", user.second))
                assertEquals(1, sql.queryForObject("SELECT count(*) FROM app.command_receipt WHERE actor_id=? AND command_kind='community.clap.command'", Int::class.java, user.second))
            }
        }
    }

    /** 마지막 한 번의 경쟁은 한 요청만 승인하며 나머지 요청과 상한 초과는 원본을 보존한다. */
    @Test
    fun clapConcurrentFiftyBoundary() {
        val user = member()
        val id = story(user.second).first
        fixtureClap(user.second, "story", id, 49, 49)
        val results = concurrent(user.second, List(2) { { clap(user.first, "story", id, 49) } })
        assertEquals(listOf(200, 409), results.map { it.statusCode() }.sorted())
        error(results.single { it.statusCode() == 409 }, 409, "VERSION_CONFLICT")
        error(clap(user.first, "story", id, 50), 409, "CLAP_LIMIT_REACHED")
        val current = body(call(user.first, clapPath("story", id)))
        assertEquals(50, current["mine"].asInt())
        assertEquals(50, current["version"].asInt())
    }

    /** 응답 본문을 소비하지 않은 성공은 같은 명령과 현재 조회로 확정 여부를 복구한다. */
    @Test
    fun clapDiscardedAcknowledgementAndReplayReadFailure() {
        val user = member()
        val id = story(user.second).first
        val operation = UUID.randomUUID()
        val input = """{"operationId":"$operation","expectedContributionVersion":0,"action":"addOne"}"""
        val request = HttpRequest.newBuilder(URI("http://127.0.0.1:$port/v1/reaction-targets/story/$id/clap-commands")).header("Authorization", "Bearer ${token(user.first)}").header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(input)).build()
        assertEquals(200, client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode())
        val rows = clapRows()
        admin("REVOKE SELECT ON app.clap_contribution FROM foundation_runtime")
        try {
            error(clap(user.first, "story", id, 0, operation = operation), 503, "COUNT_UNAVAILABLE")
        } finally {
            admin("GRANT SELECT ON app.clap_contribution TO foundation_runtime")
        }
        assertEquals(rows, clapRows())
        assertTrue(body(clap(user.first, "story", id, 0, operation = operation))["replayed"].asBoolean())
        assertEquals(1, body(call(user.first, clapPath("story", id)))["mine"].asInt())
    }

    /** 제품 명령의 대상과 기여 기대 버전은 각 요청에 명시한다. */
    private fun clap(subject: UUID?, kind: String, id: UUID, version: Long, action: String = "addOne", operation: UUID = UUID.randomUUID()): HttpResponse<String> = call(subject, "/v1/reaction-targets/$kind/$id/clap-commands", """{"operationId":"$operation","expectedContributionVersion":$version,"action":"$action"}""", "POST")

    /** 같은 UUID의 글과 목록 기여를 분리하고 guest·본인·다른 회원의 합계와 버전을 읽는다. */
    @Test
    fun clapReadTypedTotalsAndNoWrites() {
        val owner = member()
        val viewer = member()
        val id = story(owner.second).first
        sql.update("INSERT INTO app.story_list(id,owner_user_id,kind,name,name_key,description,visibility,reference_display) VALUES(?,?,'custom','반응 목록','반응 목록','','public','{\"baselineClaps\":900,\"baselineSaves\":0,\"publishedLabel\":\"보관 날짜\",\"capturedStoryCount\":0,\"evidenceRef\":\"synthetic\"}')", id, owner.second)
        fixtureClap(owner.second, "story", id, 7, 9)
        fixtureClap(viewer.second, "story", id, 3, 4)
        fixtureClap(viewer.second, "list", id, 2, 5)
        val before = clapRows()
        val receipts = sql.queryForObject("SELECT count(*) FROM app.command_receipt", Long::class.java)
        for ((subject, mine, version) in listOf(Triple(null, 0, 0), Triple(owner.first, 7, 9), Triple(viewer.first, 3, 4))) {
            val value = body(call(subject, clapPath("story", id)))
            assertEquals("story", value["target"]["kind"].asText())
            assertEquals(id.toString(), value["target"]["id"].asText())
            assertEquals(10, value["total"].asInt())
            assertEquals(mine, value["mine"].asInt())
            assertEquals(version, value["version"].asInt())
        }
        val list = body(call(viewer.first, clapPath("list", id)))
        assertEquals(2, list["total"].asInt())
        assertEquals(5, list["version"].asInt())
        val empty = body(call(viewer.first, clapPath("story", story(owner.second).first)))
        assertEquals(listOf(0, 0, 0), listOf("mine", "total", "version").map { empty[it].asInt() })
        assertEquals(before, clapRows())
        assertEquals(receipts, sql.queryForObject("SELECT count(*) FROM app.command_receipt", Long::class.java))
    }

    /** 직접 접근은 Unlisted·memberOnly·자기 글을 허용하고 Block과 비공개 목록은 현재 권한으로 거절한다. */
    @Test
    fun clapReadAccessAndPublication() {
        val owner = member()
        val viewer = member()
        val article = story(owner.second, visibility = "unlisted", memberOnly = true).first
        body(call(null, clapPath("story", article)))
        body(call(owner.first, clapPath("story", article)))
        val reading = UUID.fromString(body(call(owner.first, "/v1/me/lists"))["items"][0]["id"].asText())
        body(call(owner.first, clapPath("list", reading)))
        for (actor in listOf(null, viewer.first)) error(call(actor, clapPath("list", reading)), 404, "RESOURCE_UNAVAILABLE")
        val list = fixtureList(owner.second)
        body(call(viewer.first, clapPath("list", list)))
        body(call(viewer.first, "/v1/me/mutes/writer/${owner.second}", """{"operationId":"${UUID.randomUUID()}","expectedVersion":0,"muted":true}"""))
        body(call(viewer.first, clapPath("story", article)))
        body(call(viewer.first, clapPath("list", list)))
        body(block(viewer.first, owner.second, 0, true))
        for (target in listOf("story" to article, "list" to list)) error(call(viewer.first, clapPath(target.first, target.second)), 404, "RESOURCE_UNAVAILABLE")
        val publication = UUID.randomUUID()
        val publicationList = UUID.randomUUID()
        sql.update("INSERT INTO app.publication(id,name,handle) VALUES(?,'합성 출판',?)", publication, "pub-$publication")
        sql.update("INSERT INTO app.story_list(id,owner_publication_id,kind,name,name_key,description,visibility) VALUES(?,?,'custom','출판 반응','출판 반응','','public')", publicationList, publication)
        body(call(null, clapPath("list", publicationList)))
        sql.update("UPDATE app.story_list SET visibility='private' WHERE id=?", publicationList)
        error(call(null, clapPath("list", publicationList)), 404, "RESOURCE_UNAVAILABLE")
        error(call(owner.first, clapPath("story", UUID.randomUUID())), 404, "RESOURCE_UNAVAILABLE")
    }

    /** 선택 인증과 엄격한 전송 검증은 조회에서도 우회할 수 없다. */
    @Test
    fun clapReadRejectsInvalidIdentityAndInput() {
        val user = member()
        val path = clapPath("story", story(user.second).first)
        error(call(null, path, signed = "malformed"), 401, "AUTH_INVALID")
        error(call(authUser(), path), 409, "ACCOUNT_NOT_INITIALIZED")
        error(call(user.first, path, signed = token(user.first, "service")), 401, "AUTH_INVALID")
        for (suffix in listOf("?userId=${user.second}", "?kind=story&kind=list", "?limit=1")) error(call(user.first, path + suffix), 400, "VALIDATION_FAILED")
        error(call(user.first, path, "{}", "GET"), 400, "VALIDATION_FAILED")
        error(call(user.first, path.replace("/story/", "/article/")), 400, "VALIDATION_FAILED")
        error(call(user.first, "/v1/reaction-targets/story/bad/claps"), 400, "VALIDATION_FAILED")
    }

    /** 실제 집계와 개인 접근 조회의 DB 실패를 영이나 guest 성공으로 숨기지 않는다. */
    @Test
    fun clapReadFailuresAreClosed() {
        val user = member()
        val id = story(member().second).first
        admin("REVOKE SELECT ON app.clap_contribution FROM foundation_runtime")
        try {
            error(call(user.first, clapPath("story", id)), 503, "COUNT_UNAVAILABLE")
        } finally {
            admin("GRANT SELECT ON app.clap_contribution TO foundation_runtime")
        }
        admin("REVOKE SELECT ON app.block FROM foundation_runtime")
        try {
            error(call(user.first, clapPath("story", id)), 503, "FILTER_UNAVAILABLE")
        } finally {
            admin("GRANT SELECT ON app.block TO foundation_runtime")
        }
        assertEquals(0, count("app.clap_contribution", "actor_id", user.second))
    }

    /** 박수 조회와 명령은 동일한 typed target 경로를 사용한다. */
    private fun clapPath(kind: String, id: UUID): String = "/v1/reaction-targets/$kind/$id/claps"

    /** 합성 기여는 제품 시작이 아닌 전용 DB 시험에서만 준비한다. */
    private fun fixtureClap(actor: UUID, kind: String, id: UUID, count: Int, version: Long) {
        sql.update("INSERT INTO app.clap_contribution(id,actor_id,target_kind,story_id,list_id,count,version) VALUES(?,?,?,?,?,?,?)", UUID.randomUUID(), actor, kind, id.takeIf { kind == "story" }, id.takeIf { kind == "list" }, count, version)
    }

    /** 별도 runtime 연결에서 원본 기여 전체를 안정 순서로 확인한다. */
    private fun clapRows(): List<Map<String, Any>> = sql.queryForList("SELECT * FROM app.clap_contribution ORDER BY id")

    /** 페이지마다 새 문맥을 발급해도 snapshot은 유지하며 기준 글 변경은 cursor를 재사용하지 못한다. */
    @Test
    fun historyContextPagesKeepSnapshotAndBindStory() {
        val user = member()
        val articles = (1..3).map { story(user.second).first }.sortedBy(UUID::toString)
        articles.forEach { fixtureHistory(user.second, it, Instant.parse("2026-12-01T00:00:00Z")) }
        val before = historyDatabaseState(user.second)
        val path = "/v1/me/reading-history?contextStoryId=${articles[0]}&limit=1"
        val first = body(call(user.first, path))
        val second = body(call(user.first, "$path&cursor=${first["nextCursor"].asText()}"))
        val last = body(call(user.first, "$path&cursor=${second["nextCursor"].asText()}"))
        assertEquals(articles.map(UUID::toString), listOf(first, second, last).map { it["items"][0]["storyId"].asText() })
        assertTrue(last["nextCursor"].isNull)
        for (page in listOf(first, second, last)) {
            assertEquals(first["snapshot"], page["snapshot"])
            assertEquals(3, page["version"].asInt())
            assertEquals(3, page["total"].asInt())
            assertEquals(articles[0].toString(), page["visitContext"]["storyId"].asText())
            val claims = context.getBean(com.kostolany.server.collections.infrastructure.VisitContexts::class.java).verify(page["visitContext"]["token"].asText(), user.second, sessions.getValue(user.first))
            assertEquals(Instant.parse(page["visitContext"]["observedAt"].asText()), claims.observedAt)
            assertEquals(1L, claims.boundary)
        }
        error(call(user.first, "/v1/me/reading-history?limit=1&cursor=${first["nextCursor"].asText()}"), 400, "INVALID_CURSOR")
        error(call(user.first, "/v1/me/reading-history?contextStoryId=${articles[1]}&limit=1&cursor=${first["nextCursor"].asText()}"), 400, "INVALID_CURSOR")
        assertEquals(before, historyDatabaseState(user.second))
        body(visit(user.first, last["visitContext"]))
        error(call(user.first, "$path&cursor=${first["nextCursor"].asText()}"), 409, "COLLECTION_CHANGED")
        error(visit(user.first, first["visitContext"]), 409, "HISTORY_BOUNDARY_CHANGED")
    }

    /** 같은 operation UUID도 방문과 두 삭제의 명령 종류별로 격리하며 과거 replay는 새 방문을 보존한다. */
    @Test
    fun historyReceiptKindsStayIndependent() {
        val user = member()
        val article = story(user.second).first
        val ctx = historyContext(user.first, article)
        val operation = UUID.randomUUID()
        assertEquals(1, body(visit(user.first, ctx, operation))["appliedVersion"].asInt())
        assertEquals(2, body(deleteHistory(user.first, article, 1, 0, operation))["appliedVersion"].asInt())
        assertEquals(3, body(clearHistory(user.first, 0, operation))["appliedVersion"].asInt())
        assertEquals(listOf("library.history.clear", "library.history.delete", "library.history.visit"), sql.queryForList("SELECT command_kind FROM app.command_receipt WHERE actor_id=? AND operation_id=? ORDER BY command_kind", String::class.java, user.second, operation))
        val fresh = body(visit(user.first, historyContext(user.first, article)))
        val before = historyDatabaseState(user.second)
        val replayed = listOf(body(visit(user.first, ctx, operation)), body(deleteHistory(user.first, article, 1, 0, operation)), body(clearHistory(user.first, 0, operation)))
        assertEquals(listOf(1, 2, 3), replayed.map { it["appliedVersion"].asInt() })
        assertTrue(replayed.all { it["replayed"].asBoolean() && it["current"]["value"]["version"].asInt() == 4 })
        for (replay in replayed.take(2)) assertEquals(fresh["current"], replay["current"])
        assertTrue(replayed.last()["current"]["value"]["entry"].isNull)
        assertEquals(before, historyDatabaseState(user.second))
        assertEquals(1, count("app.reading_history", "user_id", user.second))
    }

    /** 강조 상한은 이력 명령을 막지 않고 이력 집합 상한은 낮은 글별 경계와도 독립적으로 적용한다. */
    @Test
    fun historyIndependentCollectionCapacity() {
        val user = member()
        val article = story(user.second).first
        sql.update("INSERT INTO app.library_user_state(user_id,highlight_collection_version) VALUES(?,9007199254740991)", user.second)
        body(visit(user.first, historyContext(user.first, article)))
        body(deleteHistory(user.first, article, 1, 0))
        body(clearHistory(user.first, 0))
        assertEquals(9007199254740991L, sql.queryForObject("SELECT highlight_collection_version FROM app.library_user_state WHERE user_id=?", Long::class.java, user.second))
        sql.update("UPDATE app.library_user_state SET history_collection_version=9007199254740990 WHERE user_id=?", user.second)
        val ctx = historyContext(user.first, article)
        val operation = UUID.randomUUID()
        val last = body(visit(user.first, ctx, operation))
        assertEquals(9007199254740991L, last["appliedVersion"].asLong())
        assertEquals(3, last["current"]["value"]["boundaryVersion"].asInt())
        assertEquals(1, last["current"]["value"]["clearGeneration"].asInt())
        val next = historyContext(user.first, article)
        val before = historyDatabaseState(user.second)
        error(visit(user.first, next), 409, "VERSION_EXHAUSTED")
        error(deleteHistory(user.first, article, 3, 1), 409, "VERSION_EXHAUSTED")
        error(clearHistory(user.first, 1), 409, "VERSION_EXHAUSTED")
        assertTrue(body(visit(user.first, ctx, operation))["replayed"].asBoolean())
        assertEquals(before, historyDatabaseState(user.second))
    }

    /** 같은 계정의 새 세션은 개인 이력을 읽되 옛 방문 문맥은 재사용하지 못한다. */
    @Test
    fun historyFreshSessionAndFilterFailureClosed() {
        val user = member()
        val article = story(member().second).first
        val ctx = historyContext(user.first, article)
        val op = UUID.randomUUID()
        body(visit(user.first, ctx, op))
        val fresh = token(user.first, session = UUID.randomUUID())
        assertEquals(1, body(call(user.first, "/v1/me/reading-history", signed = fresh))["total"].asInt())
        error(call(user.first, "/v1/me/reading-visits", visitInput(ctx, op), "POST", signed = fresh), 401, "INVALID_SESSION")
        val next = historyContext(user.first, article)
        val before = historyDatabaseState(user.second)
        admin("REVOKE SELECT ON app.block FROM foundation_runtime")
        try {
            error(call(user.first, "/v1/me/reading-history"), 503, "FILTER_UNAVAILABLE")
            error(call(user.first, "/v1/me/reading-history?contextStoryId=$article"), 503, "FILTER_UNAVAILABLE")
            error(visit(user.first, next), 503, "FILTER_UNAVAILABLE")
            error(visit(user.first, ctx, op), 503, "FILTER_UNAVAILABLE")
        } finally {
            admin("GRANT SELECT ON app.block TO foundation_runtime")
        }
        assertEquals(before, historyDatabaseState(user.second))
    }

    /** 동일 삭제 operation의 같은 입력과 다른 대상 경쟁을 실제 중첩 연결로 구분한다. */
    @Test
    fun historyDeleteConcurrentSameOperationInputs() {
        for (same in listOf(true, false)) {
            val user = member()
            val first = story(user.second).first
            val second = if (same) first else story(user.second).first
            val op = UUID.randomUUID()
            val result = concurrent(user.second, listOf({ deleteHistory(user.first, first, 0, 0, op) }, { deleteHistory(user.first, second, 0, 0, op) }))
            assertEquals(if (same) listOf(200, 200) else listOf(200, 409), result.map { it.statusCode() }.sorted())
            if (same) assertEquals(1, result.count { body(it)["replayed"].asBoolean() }) else error(result.single { it.statusCode() == 409 }, 409, "OPERATION_CONFLICT")
            assertEquals(1, count("app.history_story_boundary", "user_id", user.second))
            assertEquals(1, body(call(user.first, "/v1/me/reading-history"))["version"].asInt())
        }
    }

    /** 문맥 조회 도중 확정된 clear는 이전 snapshot으로 서명된 늦은 방문도 막는다. */
    @Test
    fun historyContextSnapshotOverlapsClear() {
        val user = member()
        val article = story(user.second).first
        val ready = java.util.concurrent.CountDownLatch(1)
        val release = java.util.concurrent.CountDownLatch(1)
        val pool = Executors.newSingleThreadExecutor()
        try {
            com.kostolany.reading.ReadingJdbcObservation.beforeNextQuery.set(
                "SELECT story_id,visited_at,story_boundary_version FROM app.reading_history" to {
                    ready.countDown()
                    check(release.await(15, TimeUnit.SECONDS))
                },
            )
            val pending = pool.submit<HttpResponse<String>> { call(user.first, "/v1/me/reading-history?contextStoryId=$article") }
            assertTrue(ready.await(5, TimeUnit.SECONDS))
            assertFalse(pending.isDone)
            body(clearHistory(user.first, 0))
            release.countDown()
            val old = body(pending.get(15, TimeUnit.SECONDS))
            assertEquals(0, old["clearGeneration"].asInt())
            assertEquals(0, old["visitContext"]["clearGeneration"].asInt())
            error(visit(user.first, old["visitContext"]), 409, "HISTORY_BOUNDARY_CHANGED")
            body(visit(user.first, historyContext(user.first, article)))
        } finally {
            release.countDown()
            com.kostolany.reading.ReadingJdbcObservation.beforeNextQuery.set(null)
            pool.shutdownNow()
            assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS))
        }
        assertEquals(1L, sql.queryForObject("SELECT clear_generation FROM app.reading_history WHERE user_id=?", Long::class.java, user.second))
    }

    /** commit과 결과 구성 단계의 실패도 방문·경계·집합·receipt를 모두 되돌린다. */
    @Test
    fun historyDeferredCommitAndProjectionFailures() {
        for (kind in listOf("visit", "delete", "clear")) {
            for (deferred in listOf(true, false)) {
                val user = member()
                val article = story(user.second).first
                if (kind != "visit") body(visit(user.first, historyContext(user.first, article)))
                val ctx = historyContext(user.first, article)
                val op = UUID.randomUUID()

                /** 동일 입력을 실패 후 복구에도 그대로 사용한다. */
                val command: () -> HttpResponse<String> = {
                    when (kind) {
                        "visit" -> visit(user.first, ctx, op)
                        "delete" -> deleteHistory(user.first, article, 1, 0, op)
                        else -> clearHistory(user.first, 0, op)
                    }
                }
                val before = historyDatabaseState(user.second)
                if (deferred) {
                    admin("CREATE FUNCTION app.history_test_failure() RETURNS trigger LANGUAGE plpgsql AS 'BEGIN RAISE EXCEPTION USING ERRCODE=''23514'', MESSAGE=''synthetic deferred failure''; END'; CREATE CONSTRAINT TRIGGER history_test_failure AFTER INSERT ON app.command_receipt DEFERRABLE INITIALLY DEFERRED FOR EACH ROW WHEN (NEW.command_kind='library.history.$kind') EXECUTE FUNCTION app.history_test_failure()")
                } else {
                    admin("CREATE FUNCTION app.history_test_failure() RETURNS trigger LANGUAGE plpgsql SECURITY DEFINER SET search_path=pg_catalog AS 'BEGIN REVOKE SELECT ON app.library_user_state FROM foundation_runtime; RETURN NEW; END'; CREATE TRIGGER history_test_failure AFTER INSERT ON app.command_receipt FOR EACH ROW WHEN (NEW.command_kind='library.history.$kind') EXECUTE FUNCTION app.history_test_failure()")
                }
                try {
                    if (deferred) assertTrue(sql.queryForObject("SELECT tgdeferrable AND tginitdeferred FROM pg_trigger WHERE tgname='history_test_failure'", Boolean::class.java)!!)
                    error(command(), if (deferred) 500 else 503, if (deferred) "INTERNAL_ERROR" else "WRITE_RETRY_REQUIRED")
                } finally {
                    admin("DROP TRIGGER history_test_failure ON app.command_receipt; DROP FUNCTION app.history_test_failure(); GRANT SELECT ON app.library_user_state TO foundation_runtime")
                }
                assertEquals(before, historyDatabaseState(user.second))
                assertFalse(body(command())["replayed"].asBoolean())
                val committed = historyDatabaseState(user.second)
                admin("REVOKE SELECT ON app.library_user_state FROM foundation_runtime")
                try {
                    error(command(), 503, "WRITE_RETRY_REQUIRED")
                } finally {
                    admin("GRANT SELECT ON app.library_user_state TO foundation_runtime")
                }
                assertEquals(committed, historyDatabaseState(user.second))
                assertTrue(body(command())["replayed"].asBoolean())
            }
        }
    }

    /** 실제 잠금 시간 초과는 미확정 명령을 남기지 않고 같은 입력으로 복구한다. */
    @Test
    fun historyLockTimeoutThenSameOperationRecovery() {
        val user = member()
        val article = story(user.second).first
        val ctx = historyContext(user.first, article)
        val op = UUID.randomUUID()
        val before = historyDatabaseState(user.second)
        val pool = Executors.newSingleThreadExecutor()
        try {
            db.admin().use { guard ->
                guard.autoCommit = false
                try {
                    guard.createStatement().use { it.execute("SELECT id FROM app.app_user WHERE id='${user.second}' FOR NO KEY UPDATE") }
                    val pending = pool.submit<HttpResponse<String>> { visit(user.first, ctx, op) }
                    awaitLocks(guard, 1)
                    val failed = pending.get(15, TimeUnit.SECONDS)
                    error(failed, 503, "WRITE_RETRY_REQUIRED")
                    assertEquals("sameOperation", mapper.readTree(failed.body())["retry"].asText())
                } finally {
                    guard.rollback()
                }
            }
        } finally {
            pool.shutdownNow()
            assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS))
        }
        assertEquals(before, historyDatabaseState(user.second))
        assertFalse(body(visit(user.first, ctx, op))["replayed"].asBoolean())
    }

    /** 조회 snapshot과 쓰기를 latch로 실제 겹쳐 확정하고 후속 페이지의 혼합을 막는다. */
    @Test
    fun historyReadSnapshotOverlapsChanges() {
        for (change in listOf("visit", "delete", "clear", "block", "profile")) {
            val user = member()
            val author = member()
            val article = story(author.second).first
            fixtureHistory(user.second, article, Instant.parse("2026-12-01T00:00:00Z"))
            fixtureHistory(user.second, story(author.second).first, Instant.parse("2026-12-01T00:00:00Z"))
            val ctx = historyContext(user.first, article)
            val ready = java.util.concurrent.CountDownLatch(1)
            val release = java.util.concurrent.CountDownLatch(1)
            val pool = Executors.newSingleThreadExecutor()
            try {
                com.kostolany.reading.ReadingJdbcObservation.beforeNextQuery.set(
                    "SELECT story_id,visited_at,story_boundary_version FROM app.reading_history" to {
                        ready.countDown()
                        check(release.await(15, TimeUnit.SECONDS))
                    },
                )
                val pending = pool.submit<HttpResponse<String>> { call(user.first, "/v1/me/reading-history?limit=1") }
                assertTrue(ready.await(5, TimeUnit.SECONDS))
                assertFalse(pending.isDone)
                when (change) {
                    "visit" -> body(visit(user.first, ctx))
                    "delete" -> body(deleteHistory(user.first, article, 1, 0))
                    "clear" -> body(clearHistory(user.first, 0))
                    "block" -> body(block(user.first, author.second, 0, true))
                    else -> sql.update("UPDATE app.profile SET name='변경 이름',version=version+1 WHERE user_id=?", author.second)
                }
                release.countDown()
                val before = body(pending.get(15, TimeUnit.SECONDS))
                assertEquals(2, before["version"].asInt())
                assertEquals(2, before["total"].asInt())
                assertEquals("available", before["items"][0]["availability"].asText())
                assertEquals("초기 이름", before["items"][0]["story"]["author"]["name"].asText())
                error(call(user.first, "/v1/me/reading-history?limit=1&cursor=${before["nextCursor"].asText()}"), 409, "COLLECTION_CHANGED")
                val after = body(call(user.first, "/v1/me/reading-history"))
                assertEquals(if (change in listOf("block", "profile")) 2 else 3, after["version"].asInt())
                assertEquals(
                    if (change == "clear") {
                        0
                    } else if (change == "delete") {
                        1
                    } else {
                        2
                    },
                    after["total"].asInt(),
                )
            } finally {
                release.countDown()
                com.kostolany.reading.ReadingJdbcObservation.beforeNextQuery.set(null)
                pool.shutdownNow()
                assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS))
            }
        }
    }

    /** Story 변경을 먼저 확정한 뒤 잠금 대기 중인 방문이 새 revision을 재조회한다. */
    @Test
    fun historyVisitRevisionLockRechecksCurrentReference() {
        val user = member()
        val article = story(member().second)
        val ctx = historyContext(user.first, article.first)
        val replacement = UUID.randomUUID()
        val pool = Executors.newSingleThreadExecutor()
        try {
            db.admin().use { guard ->
                guard.autoCommit = false
                try {
                    guard.createStatement().use { statement ->
                        statement.execute("INSERT INTO app.published_revision(id,story_id,revision_number,kind,title,payload,presentation,content_hash,reading_minutes) VALUES('$replacement','${article.first}',2,'reference','변경 본문','{\"blocks\":[{\"kind\":\"text\",\"text\":\"본문\",\"bold\":false,\"highlight\":null}]}','{\"bodyCoverage\":\"captured\"}',decode(repeat('00',32),'hex'),1)")
                        statement.execute("UPDATE app.story SET current_revision_id='$replacement' WHERE id='${article.first}'")
                    }
                    val pending = pool.submit<HttpResponse<String>> { visit(user.first, ctx) }
                    awaitLocks(guard, 1)
                    assertFalse(pending.isDone)
                    guard.commit()
                    assertEquals("변경 본문", body(pending.get(15, TimeUnit.SECONDS))["current"]["value"]["entry"]["story"]["title"].asText())
                } finally {
                    guard.rollback()
                }
            }
        } finally {
            pool.shutdownNow()
            assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS))
        }
    }

    /** 강조와 이력은 같은 actor를 직렬화하되 서로의 집합 버전과 원본을 보존한다. */
    @Test
    fun historyAndHighlightsConcurrentCollections() {
        val user = member()
        val article = story(user.second)
        val ctx = historyContext(user.first, article.first)
        val added = concurrent(user.second, listOf({ visit(user.first, ctx) }, { highlight(user.first, highlightInput(article, 0)) }))
        added.forEach { body(it) }
        val item = body(call(user.first, "/v1/me/highlights"))["items"][0]
        assertEquals(1, body(call(user.first, "/v1/me/reading-history"))["version"].asInt())
        val deleted = concurrent(user.second, listOf({ clearHistory(user.first, 0) }, { deleteHighlight(user.first, UUID.fromString(item["id"].asText()), 1, 1) }))
        deleted.forEach { body(it) }
        val state = sql.queryForMap("SELECT * FROM app.library_user_state WHERE user_id=?", user.second)
        assertEquals(2L, state["highlight_collection_version"])
        assertEquals(2L, state["history_collection_version"])
        assertEquals(1L, state["history_clear_generation"])
    }

    /** 응답 본문 미소비 후 재전송은 commit 확인이며 실제 socket 단절 시험은 아니다. */
    @Test
    fun historyDiscardedResponseAndRecovery() {
        val user = member()
        val article = story(user.second).first
        val input = visitInput(historyContext(user.first, article))
        val request = HttpRequest.newBuilder(URI("http://127.0.0.1:$port/v1/me/reading-visits")).header("Authorization", "Bearer ${token(user.first)}").header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(input)).timeout(java.time.Duration.ofSeconds(20)).build()
        assertEquals(200, client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode())
        assertEquals(1, count("app.reading_history", "user_id", user.second))
        assertTrue(body(call(user.first, "/v1/me/reading-visits", input, "POST"))["replayed"].asBoolean())
        assertEquals(1, body(call(user.first, "/v1/me/reading-history"))["total"].asInt())
    }

    /** 실제 카드 Viewed는 방문과 삭제를 따르고 Mute와 숨김은 본인 이력 접근을 막지 않는다. */
    @Test
    fun historyViewedAndBusinessDataPreservation() {
        val user = member()
        val author = member()
        val article = story(author.second)
        val base = story(author.second).first
        sql.update("INSERT INTO app.discovery_placement(id,context_kind,context_story_id,slot,target_kind,story_id,position) VALUES(?,'story',?,'related','story',?,0)", UUID.randomUUID(), base, article.first)
        val list = UUID.fromString(body(call(user.first, "/v1/me/lists"))["items"][0]["id"].asText())
        val item = body(add(user.first, list, article.first, 1))["current"]["value"]["item"]
        body(note(user.first, list, article.first, UUID.fromString(item["incarnation"].asText()), 1, "보존 메모"))
        body(highlight(user.first, highlightInput(article, 0)))
        val protected = listOf("app_user", "profile", "reading_preference", "display_preference", "onboarding_progress", "story", "published_revision", "story_list", "list_item", "list_item_removal", "saved_list", "library_undo_scope", "follow", "mute", "block", "hidden_story", "highlight", "measurement_receipt", "recognized_measurement", "measurement_author_state", "measurement_intake_cut")
        val before = protected.associateWith { table -> sql.queryForObject("SELECT coalesce(jsonb_agg(to_jsonb(t) ORDER BY to_jsonb(t)::text),'[]'::jsonb)::text FROM app.$table t", String::class.java) }
        val path = "/v1/stories/$base/related-stories?section=related"
        assertFalse(body(call(user.first, path))["items"][0]["viewed"].asBoolean())
        val noGetWrite = historyDatabaseState(user.second)
        body(call(user.first, "/v1/stories/${article.first}"))
        val ctx = historyContext(user.first, article.first)
        assertEquals(noGetWrite, historyDatabaseState(user.second))
        body(visit(user.first, ctx))
        val card = body(call(user.first, path))["items"][0]
        assertTrue(card["viewed"].asBoolean())
        assertTrue(card["bookmarked"].asBoolean())
        body(clearHistory(user.first, 0))
        assertFalse(body(call(user.first, path))["items"][0]["viewed"].asBoolean())
        assertEquals(before, protected.associateWith { table -> sql.queryForObject("SELECT coalesce(jsonb_agg(to_jsonb(t) ORDER BY to_jsonb(t)::text),'[]'::jsonb)::text FROM app.$table t", String::class.java) })
        val lifetime = scope(user.first)
        body(call(user.first, "/v1/me/hidden-stories/${article.first}", """{"operationId":"${UUID.randomUUID()}","expectedVersion":0,"hidden":true,"scopeId":"$lifetime"}"""))
        body(call(user.first, "/v1/me/mutes/writer/${author.second}", """{"operationId":"${UUID.randomUUID()}","expectedVersion":0,"muted":true}"""))
        body(visit(user.first, historyContext(user.first, article.first)))
        assertEquals("available", body(call(user.first, "/v1/me/reading-history"))["items"][0]["availability"].asText())
        assertEquals(0, body(call(user.first, path))["items"].size())
    }

    /** 한 페이지의 카드 수를 늘려도 query는 일괄 조회하며 명시 Viewed는 입력 전체를 유지한다. */
    @Test
    fun historyBatchedCardsAndExplicitStates() {
        val user = member()
        val at = Instant.parse("2026-12-01T00:00:00Z")
        val articles = (1..100).map { story(user.second).first }
        articles.take(2).forEach { fixtureHistory(user.second, it, at) }
        com.kostolany.reading.ReadingJdbcObservation.queries.set(0)
        body(call(user.first, "/v1/me/reading-history?limit=100"))
        val small = com.kostolany.reading.ReadingJdbcObservation.queries.get()
        articles.drop(2).forEach { fixtureHistory(user.second, it, at) }
        com.kostolany.reading.ReadingJdbcObservation.queries.set(0)
        assertEquals(100, body(call(user.first, "/v1/me/reading-history?limit=100"))["items"].size())
        val large = com.kostolany.reading.ReadingJdbcObservation.queries.get()
        assertEquals(small, large)
        assertTrue(large in 1..20)
        body(deleteHistory(user.first, articles[0], 1, 0))
        val ids = listOf(UUID.randomUUID()) + articles.take(99)
        val explicit = body(call(user.first, "/v1/me/reading-history?storyIds=${ids.joinToString(",")}&limit=1"))
        assertEquals(ids.map { it.toString() }, explicit["viewedStates"].map { it["storyId"].asText() })
        assertEquals(0, explicit["viewedStates"][0]["boundaryVersion"].asInt())
        assertEquals(2, explicit["viewedStates"][1]["boundaryVersion"].asInt())
        assertFalse(explicit["viewedStates"][1]["viewed"].asBoolean())
        assertTrue(explicit["viewedStates"][2]["viewed"].asBoolean())
        assertEquals(1, explicit["items"].size())
        println("History SQL calls: two=$small hundred=$large; full candidate digest remains bounded only by actual stored history")
        db.admin().use { c ->
            c.createStatement().use { q ->
                q.executeQuery("EXPLAIN (FORMAT JSON) SELECT story_id FROM app.reading_history WHERE user_id='${user.second}' ORDER BY visited_at DESC,story_id ASC").use { r ->
                    r.next()
                    java.io.File("build/reports/history-explain.json").writeText(r.getString(1))
                }
            }
        }
    }

    /** 전송 한도와 Content-Type 및 조회 본문 금지는 업무 명령 전에 적용한다. */
    @Test
    fun historyTransportBoundaries() {
        val user = member()
        for (path in listOf("/v1/me/reading-visits", "/v1/me/reading-history/clear")) {
            error(call(user.first, path, """{"unused":"${"x".repeat(65536)}"}""", "POST"), 413, "PAYLOAD_TOO_LARGE")
            val request = HttpRequest.newBuilder(URI("http://127.0.0.1:$port$path")).header("Authorization", "Bearer ${token(user.first)}").header("Content-Type", "text/plain").POST(HttpRequest.BodyPublishers.ofString("{}")).build()
            error(client.send(request, HttpResponse.BodyHandlers.ofString()), 415, "UNSUPPORTED_MEDIA_TYPE")
        }
        error(call(user.first, "/v1/me/reading-history", "{}", "GET"), 400, "VALIDATION_FAILED")
        assertEquals(0, count("app.library_user_state", "user_id", user.second))
    }

    /** 별도 연결의 세 이력 원본과 최소 성공 표식을 비교한다. */
    private fun historyDatabaseState(actor: UUID): Map<String, String?> = listOf("reading_history" to "user_id", "history_story_boundary" to "user_id", "library_user_state" to "user_id", "command_receipt" to "actor_id").associate { (table, column) ->
        table to sql.queryForObject("SELECT coalesce(jsonb_agg(to_jsonb(t) ORDER BY to_jsonb(t)::text),'[]'::jsonb)::text FROM app.$table t WHERE $column=?", String::class.java, actor)
    }

    /** 전체 삭제는 모든 활성 방문을 지우되 글별 경계와 다른 사용자 및 강조 집합은 보존한다. */
    @Test
    fun historyClearAllAndPreservedBoundaries() {
        val user = member()
        val other = member()
        val articles = (1..22).map { story(user.second).first }
        articles.forEach { fixtureHistory(user.second, it, Instant.parse("2026-12-01T00:00:00Z")) }
        fixtureHistory(other.second, articles.first(), Instant.parse("2026-12-01T00:00:00Z"))
        sql.update("UPDATE app.library_user_state SET highlight_collection_version=7 WHERE user_id=?", user.second)
        val boundaries = sql.queryForList("SELECT * FROM app.history_story_boundary WHERE user_id=? ORDER BY story_id", user.second)
        val page = body(call(user.first, "/v1/me/reading-history?limit=1"))
        val result = body(clearHistory(user.first, 0))["current"]["value"]
        assertEquals(23, result["version"].asInt())
        assertEquals(1, result["clearGeneration"].asInt())
        for (field in listOf("storyId", "boundaryVersion", "entry")) assertTrue(result[field].isNull)
        assertEquals(0, count("app.reading_history", "user_id", user.second))
        assertEquals(1, count("app.reading_history", "user_id", other.second))
        assertEquals(boundaries, sql.queryForList("SELECT * FROM app.history_story_boundary WHERE user_id=? ORDER BY story_id", user.second))
        assertEquals(7, sql.queryForObject("SELECT highlight_collection_version FROM app.library_user_state WHERE user_id=?", Int::class.java, user.second))
        error(call(user.first, "/v1/me/reading-history?limit=1&cursor=${page["nextCursor"].asText()}"), 409, "COLLECTION_CHANGED")
    }

    /** 전체 삭제의 성공 재확인은 새 세대를 보존하고 미도착 옛 문맥은 재사용하지 못한다. */
    @Test
    fun historyClearEmptyLateVisitAndReplay() {
        val user = member()
        val article = story(user.second).first
        val old = historyContext(user.first, article)
        val operation = UUID.randomUUID()
        val first = body(clearHistory(user.first, 0, operation))
        assertEquals(1, first["appliedVersion"].asInt())
        error(visit(user.first, old), 409, "HISTORY_BOUNDARY_CHANGED")
        val fresh = historyContext(user.first, article)
        val visiting = UUID.randomUUID()
        body(visit(user.first, fresh, visiting))
        val replay = body(clearHistory(user.first, 0, operation))
        assertTrue(replay["replayed"].asBoolean())
        assertEquals(1, replay["appliedVersion"].asInt())
        assertEquals(2, replay["current"]["value"]["version"].asInt())
        assertEquals(1, count("app.reading_history", "user_id", user.second))
        error(clearHistory(user.first, 0), 409, "HISTORY_BOUNDARY_CHANGED")
        error(clearHistory(user.first, 1, operation), 409, "OPERATION_CONFLICT")
        body(clearHistory(user.first, 1))
        val priorVisit = body(visit(user.first, fresh, visiting))
        assertTrue(priorVisit["replayed"].asBoolean())
        assertTrue(priorVisit["current"]["value"]["entry"].isNull)
        body(clearHistory(user.first, 2))
        assertEquals(3, body(call(user.first, "/v1/me/reading-history"))["clearGeneration"].asInt())
    }

    /** 전체 삭제의 필수 세대와 인증 및 엄격한 입력을 검증한다. */
    @Test
    fun historyClearStrictInputs() {
        val user = member()
        val op = UUID.randomUUID()
        val valid = """{"operationId":"$op","expectedHistoryGeneration":0}"""
        for (input in listOf("{}", """{"operationId":"$op"}""", valid.replace(":0", ":null"), valid.replace(":0", ":-1"), valid.replace(":0", ":1.5"), valid.replace(":0", ":9007199254740992"), valid.replace(":0", ":true"), valid.replace("}", ",\"expectedHistoryGeneration\":0}"))) error(call(user.first, "/v1/me/reading-history/clear", input, "POST"), 400, "VALIDATION_FAILED")
        for (field in listOf("actor", "userId", "sessionId", "role", "expectedCollectionVersion")) error(call(user.first, "/v1/me/reading-history/clear", valid.dropLast(1) + ",\"$field\":0}", "POST"), 400, "VALIDATION_FAILED")
        error(call(null, "/v1/me/reading-history/clear", valid, "POST"), 401, "AUTH_REQUIRED")
        error(call(authUser(), "/v1/me/reading-history/clear", valid, "POST"), 409, "ACCOUNT_NOT_INITIALIZED")
        error(call(user.first, "/v1/me/reading-history/clear?actor=$op", valid, "POST"), 400, "VALIDATION_FAILED")
        assertEquals(0, count("app.library_user_state", "user_id", user.second))
    }

    /** 전체 삭제와 방문 및 개별 삭제는 실제 actor 잠금 대기로 선행 확정을 검증한다. */
    @Test
    fun historyClearOrderedVisitAndDeleteRaces() {
        for (clearFirst in listOf(true, false)) {
            for (deleting in listOf(true, false)) {
                val user = member()
                val article = story(user.second).first
                val ctx = historyContext(user.first, article)
                val kind = if (clearFirst) {
                    "library.history.clear"
                } else if (deleting) {
                    "library.history.delete"
                } else {
                    "library.history.visit"
                }

                /** 전체 삭제와 경쟁할 특정 글 명령을 고정한다. */
                val change: () -> HttpResponse<String> = { if (deleting) deleteHistory(user.first, article, 0, 0) else visit(user.first, ctx) }
                val result = ordered("command_receipt", "INSERT", "WHEN (NEW.command_kind='$kind')", { if (clearFirst) clearHistory(user.first, 0) else change() }, { if (clearFirst) change() else clearHistory(user.first, 0) })
                body(result.first)
                if (clearFirst) error(result.second, 409, "HISTORY_BOUNDARY_CHANGED") else body(result.second)
                assertEquals(0, count("app.reading_history", "user_id", user.second))
                val state = body(call(user.first, "/v1/me/reading-history"))
                assertEquals(1, state["clearGeneration"].asInt())
                assertEquals(if (clearFirst) 1 else 2, state["version"].asInt())
            }
        }
    }

    /** 같은 세대의 전체 삭제와 동일 명령 중복은 서로 다른 승인 규칙을 유지한다. */
    @Test
    fun historyClearConcurrentAndCapacityRollback() {
        for (same in listOf(false, true)) {
            val user = member()
            val op = UUID.randomUUID()
            val result = concurrent(user.second, listOf({ clearHistory(user.first, 0, op) }, { clearHistory(user.first, 0, if (same) op else UUID.randomUUID()) }))
            assertEquals(if (same) listOf(200, 200) else listOf(200, 409), result.map { it.statusCode() }.sorted())
            assertEquals(1, body(call(user.first, "/v1/me/reading-history"))["version"].asInt())
        }
        val user = member()
        val article = story(user.second).first
        body(visit(user.first, historyContext(user.first, article)))
        val op = UUID.randomUUID()
        failReceipt { clearHistory(user.first, 0, op) }
        assertEquals(1, count("app.reading_history", "user_id", user.second))
        assertEquals(0, body(call(user.first, "/v1/me/reading-history"))["clearGeneration"].asInt())
        body(clearHistory(user.first, 0, op))
        sql.update("UPDATE app.library_user_state SET history_collection_version=9007199254740990,history_clear_generation=9007199254740990 WHERE user_id=?", user.second)
        val last = UUID.randomUUID()
        assertEquals(9007199254740991L, body(clearHistory(user.first, 9007199254740990, last))["appliedVersion"].asLong())
        error(clearHistory(user.first, 9007199254740991), 409, "VERSION_EXHAUSTED")
        assertTrue(body(clearHistory(user.first, 9007199254740990, last))["replayed"].asBoolean())
    }

    /** 전체 삭제는 동일 operation과 원래 세대로 재확인한다. */
    private fun clearHistory(subject: UUID, generation: Long, operation: UUID = UUID.randomUUID()): HttpResponse<String> = call(subject, "/v1/me/reading-history/clear", """{"operationId":"$operation","expectedHistoryGeneration":$generation}""", "POST")

    /** 삭제된 방문의 성공 재전송과 아직 도착하지 않은 옛 방문을 모두 부활 없이 처리한다. */
    @Test
    fun historyDeleteReplayLateVisitAndNewVisit() {
        val user = member()
        val story = story(user.second).first
        val old = historyContext(user.first, story)
        val visitOperation = UUID.randomUUID()
        body(visit(user.first, old, visitOperation))
        val delayed = historyContext(user.first, story)
        val operation = UUID.randomUUID()
        val deleted = body(deleteHistory(user.first, story, 1, 0, operation))
        assertEquals(2, deleted["current"]["value"]["boundaryVersion"].asInt())
        assertTrue(deleted["current"]["value"]["entry"].isNull)
        assertTrue(body(visit(user.first, old, visitOperation))["current"]["value"]["entry"].isNull)
        error(visit(user.first, delayed), 409, "HISTORY_BOUNDARY_CHANGED")
        body(visit(user.first, historyContext(user.first, story)))
        val replay = body(deleteHistory(user.first, story, 1, 0, operation))
        assertTrue(replay["replayed"].asBoolean())
        assertEquals(2, replay["appliedVersion"].asInt())
        assertEquals(3, replay["current"]["value"]["boundaryVersion"].asInt())
        assertTrue(replay["current"]["value"]["entry"]["viewed"].asBoolean())
        error(deleteHistory(user.first, story, 1, 0), 409, "VERSION_CONFLICT")
        error(deleteHistory(user.first, story, 3, 1), 409, "HISTORY_BOUNDARY_CHANGED")
    }

    /** 빈 방문도 유효한 삭제로 경계를 남기며 Block과 원문 미가용은 개인 삭제를 막지 않는다. */
    @Test
    fun historyDeleteEmptyUnavailableAndActorIsolation() {
        val user = member()
        val other = member()
        val article = story(other.second).first
        val ctx = historyContext(user.first, article)
        body(visit(other.first, historyContext(other.first, article)))
        body(deleteHistory(user.first, article, 0, 0))
        error(visit(user.first, ctx), 409, "HISTORY_BOUNDARY_CHANGED")
        assertEquals(1, count("app.reading_history", "user_id", other.second))
        body(block(user.first, other.second, 0, true))
        body(deleteHistory(user.first, article, 1, 0))
        body(deleteHistory(user.first, article, 2, 0))
        assertEquals(3, body(call(user.first, "/v1/me/reading-history?storyIds=$article"))["viewedStates"][0]["boundaryVersion"].asInt())
        assertEquals(0, count("app.reading_history", "user_id", user.second))
        error(deleteHistory(user.first, UUID.randomUUID(), 0, 0), 404, "RESOURCE_UNAVAILABLE")
    }

    /** DELETE의 세 헤더와 본문 금지는 생략과 빈 값 및 중복 전송을 구분한다. */
    @Test
    fun historyDeleteHeadersAndAuthentication() {
        val user = member()
        val article = story(user.second).first
        val path = "/v1/me/reading-history/$article"
        val headers = mapOf("Idempotency-Key" to UUID.randomUUID().toString(), "X-Expected-Boundary-Version" to "0", "X-Expected-Clear-Generation" to "0")
        for (name in headers.keys) {
            error(call(user.first, path, method = "DELETE", headers = headers - name), 400, "VALIDATION_FAILED")
            for (invalid in listOf("", "null", "-1", "01", "+1", "1.0", "1e0", "9007199254740992")) error(call(user.first, path, method = "DELETE", headers = headers + (name to invalid)), 400, "VALIDATION_FAILED")
            val request = HttpRequest.newBuilder(URI("http://127.0.0.1:$port$path")).header("Authorization", "Bearer ${token(user.first)}")
            headers.forEach { (key, value) -> request.header(key, value) }
            request.header(name, headers.getValue(name))
            error(client.send(request.DELETE().build(), HttpResponse.BodyHandlers.ofString()), 400, "VALIDATION_FAILED")
        }
        error(call(user.first, path, "{}", "DELETE", headers), 400, "VALIDATION_FAILED")
        error(call(null, path, method = "DELETE", headers = headers), 401, "AUTH_REQUIRED")
        error(call(authUser(), path, method = "DELETE", headers = headers), 409, "ACCOUNT_NOT_INITIALIZED")
        assertEquals(0, count("app.history_story_boundary", "user_id", user.second))
    }

    /** 실제 actor 잠금 대기로 삭제 선행과 방문 선행 양쪽 경계 결과를 확인한다. */
    @Test
    fun historyDeleteVisitOrderedRaces() {
        for (deleteFirst in listOf(true, false)) {
            val user = member()
            val article = story(user.second).first
            val ctx = historyContext(user.first, article)
            val kind = if (deleteFirst) "library.history.delete" else "library.history.visit"

            /** 먼저 actor를 확보할 명령을 고정한다. */
            val first: () -> HttpResponse<String> = { if (deleteFirst) deleteHistory(user.first, article, 0, 0) else visit(user.first, ctx) }

            /** 실제 잠금 대기 뒤 실행할 후속 명령을 고정한다. */
            val second: () -> HttpResponse<String> = { if (deleteFirst) visit(user.first, ctx) else deleteHistory(user.first, article, 0, 0) }
            val result = ordered("command_receipt", "INSERT", "WHEN (NEW.command_kind='$kind')", first, second)
            body(result.first)
            error(result.second, 409, if (deleteFirst) "HISTORY_BOUNDARY_CHANGED" else "VERSION_CONFLICT")
            assertEquals(if (deleteFirst) 0 else 1, count("app.reading_history", "user_id", user.second))
            assertEquals(1, sql.queryForObject("SELECT version FROM app.history_story_boundary WHERE user_id=?", Int::class.java, user.second))
        }
    }

    /** 삭제의 receipt 실패는 방문과 두 경계를 보존하고 상한에서도 정상 replay는 확인된다. */
    @Test
    fun historyDeleteRollbackCapacityAndOperationConflict() {
        val user = member()
        val article = story(user.second).first
        body(visit(user.first, historyContext(user.first, article)))
        val operation = UUID.randomUUID()
        failReceipt { deleteHistory(user.first, article, 1, 0, operation) }
        assertEquals(1, count("app.reading_history", "user_id", user.second))
        assertEquals(1, sql.queryForObject("SELECT version FROM app.history_story_boundary WHERE user_id=?", Int::class.java, user.second))
        body(deleteHistory(user.first, article, 1, 0, operation))
        error(deleteHistory(user.first, article, 2, 0, operation), 409, "OPERATION_CONFLICT")
        sql.update("UPDATE app.library_user_state SET history_collection_version=9007199254740990 WHERE user_id=?", user.second)
        sql.update("UPDATE app.history_story_boundary SET version=9007199254740990 WHERE user_id=?", user.second)
        val last = UUID.randomUUID()
        assertEquals(9007199254740991L, body(deleteHistory(user.first, article, 9007199254740990, 0, last))["appliedVersion"].asLong())
        error(deleteHistory(user.first, article, 9007199254740991, 0), 409, "VERSION_EXHAUSTED")
        assertTrue(body(deleteHistory(user.first, article, 9007199254740990, 0, last))["replayed"].asBoolean())
    }

    /** 개별 삭제는 원문 본문 없이 정규 경계 헤더를 전달한다. */
    private fun deleteHistory(subject: UUID, story: UUID, boundary: Long, generation: Long, operation: UUID = UUID.randomUUID()): HttpResponse<String> = call(subject, "/v1/me/reading-history/$story", method = "DELETE", headers = mapOf("Idempotency-Key" to operation.toString(), "X-Expected-Boundary-Version" to boundary.toString(), "X-Expected-Clear-Generation" to generation.toString()))

    /** 서명 관측 시각으로 방문을 확정하고 재방문 및 성공 replay를 현재 상태와 구분한다. */
    @Test
    fun historyVisitConfirmedTimeAndReplay() {
        val user = member()
        val article = story(member().second).first
        val context = historyContext(user.first, article)
        val operation = UUID.randomUUID()
        val first = body(visit(user.first, context, operation))
        assertEquals(1, first["appliedVersion"].asInt())
        assertEquals(context["observedAt"], first["current"]["value"]["entry"]["visitedAt"])
        assertTrue(first["current"]["value"]["entry"]["story"]["viewed"].asBoolean())
        assertEquals(1, count("app.reading_history", "user_id", user.second))
        val next = historyContext(user.first, article)
        val second = body(visit(user.first, next))
        assertEquals(2, second["appliedVersion"].asInt())
        val replay = body(visit(user.first, context, operation))
        assertTrue(replay["replayed"].asBoolean())
        assertEquals(1, replay["appliedVersion"].asInt())
        assertEquals(second["current"], replay["current"])
        error(visit(user.first, next, operation), 409, "OPERATION_CONFLICT")
        error(visit(user.first, context), 409, "HISTORY_BOUNDARY_CHANGED")
        assertEquals(2, sql.queryForObject("SELECT version FROM app.history_story_boundary WHERE user_id=? AND story_id=?", Int::class.java, user.second, article))
        assertEquals(0, sql.queryForObject("SELECT highlight_collection_version FROM app.library_user_state WHERE user_id=?", Int::class.java, user.second))
    }

    /** MAC와 신원 검사는 receipt보다 먼저 수행하고 같은 세션의 JWT 갱신만 허용한다. */
    @Test
    fun historyVisitSignatureAndSessionBinding() {
        val user = member()
        val article = story(user.second).first
        val ctx = historyContext(user.first, article)
        val operation = UUID.randomUUID()
        val input = visitInput(ctx, operation)
        body(call(user.first, "/v1/me/reading-visits", input, "POST", signed = token(user.first)))
        assertTrue(body(call(user.first, "/v1/me/reading-visits", input, "POST", signed = token(user.first)))["replayed"].asBoolean())
        error(call(user.first, "/v1/me/reading-visits", input, "POST", signed = token(user.first, session = UUID.randomUUID())), 401, "INVALID_SESSION")
        error(call(member().first, "/v1/me/reading-visits", input, "POST"), 401, "INVALID_SESSION")
        for (kind in listOf("missingSession", "badSession", "service", "anonymous")) error(call(user.first, "/v1/me/reading-visits", input, "POST", signed = token(user.first, kind)), 401, "AUTH_INVALID")
        val original = ctx["token"].asText()
        for (value in listOf("x", original.replace(".test.", ".unknown."), original.dropLast(9) + "aaaaaaaaa", original + "=", "x".repeat(2049))) error(call(user.first, "/v1/me/reading-visits", mapper.writeValueAsString(mapOf("operationId" to UUID.randomUUID(), "visitContext" to value)), "POST"), 400, "VALIDATION_FAILED")
        assertEquals(1, count("app.reading_history", "user_id", user.second))
    }

    /** 금지된 입력과 신원은 원본이나 receipt를 만들지 않는다. */
    @Test
    fun historyVisitStrictInputs() {
        val user = member()
        val ctx = historyContext(user.first, story(user.second).first)
        val valid = visitInput(ctx)
        for (field in listOf("userId", "sessionId", "actor", "role", "storyId", "visitedAt")) error(call(user.first, "/v1/me/reading-visits", valid.dropLast(1) + ",\"$field\":\"x\"}", "POST"), 400, "VALIDATION_FAILED")
        for (value in listOf("{}", "{\"operationId\":null,\"visitContext\":\"x\"}", "{\"operationId\":\"${UUID.randomUUID()}\",\"visitContext\":null}", "{\"operationId\":\"${UUID.randomUUID()}\",\"visitContext\":false}", valid.dropLast(1) + ",\"visitContext\":\"x\"}")) error(call(user.first, "/v1/me/reading-visits", value, "POST"), 400, "VALIDATION_FAILED")
        error(call(null, "/v1/me/reading-visits", valid, "POST"), 401, "AUTH_REQUIRED")
        error(call(authUser(), "/v1/me/reading-visits", valid, "POST"), 409, "ACCOUNT_NOT_INITIALIZED")
        error(call(user.first, "/v1/me/reading-visits?actor=x", valid, "POST"), 400, "VALIDATION_FAILED")
        assertEquals(0, count("app.reading_history", "user_id", user.second))
    }

    /** 서로 다른 최초 방문은 글별 CAS 하나만 확정하고 동일 명령은 한 번만 실행한다. */
    @Test
    fun historyVisitConcurrentFirstAndSameOperations() {
        for (same in listOf(false, true)) {
            val user = member()
            val ctx = historyContext(user.first, story(user.second).first)
            val otherContext = if (same) ctx else historyContext(user.first, UUID.fromString(ctx["storyId"].asText()))
            val operation = UUID.randomUUID()
            val otherOperation = if (same) operation else UUID.randomUUID()
            val results = concurrent(user.second, listOf({ visit(user.first, ctx, operation) }, { visit(user.first, otherContext, otherOperation) }))
            assertEquals(if (same) listOf(200, 200) else listOf(200, 409), results.map { it.statusCode() }.sorted())
            if (same) assertEquals(1, results.count { mapper.readTree(it.body())["replayed"].asBoolean() })
            val stored = sql.queryForMap("SELECT visit_id,visited_at FROM app.reading_history WHERE user_id=?", user.second)
            val winner = if (stored["visit_id"] == operation) ctx else otherContext
            assertEquals(Instant.parse(winner["observedAt"].asText()), (stored["visited_at"] as java.sql.Timestamp).toInstant())
            assertEquals(1, count("app.reading_history", "user_id", user.second))
            assertEquals(1, sql.queryForObject("SELECT history_collection_version FROM app.library_user_state WHERE user_id=?", Int::class.java, user.second))
        }
    }

    /** 같은 operation의 다른 대상은 충돌하고 각 계정의 독립 명령은 격리된다. */
    @Test
    fun historyVisitConcurrentConflictAndActorIsolation() {
        val user = member()
        val other = member()
        val a = story(user.second).first
        val b = story(user.second).first
        val ca = historyContext(user.first, a)
        val cb = historyContext(user.first, b)
        val operation = UUID.randomUUID()
        val results = concurrent(user.second, listOf({ visit(user.first, ca, operation) }, { visit(user.first, cb, operation) }))
        assertEquals(listOf(200, 409), results.map { it.statusCode() }.sorted())
        error(results.single { it.statusCode() == 409 }, 409, "OPERATION_CONFLICT")
        body(visit(other.first, historyContext(other.first, a), operation))
        assertEquals(1, count("app.reading_history", "user_id", other.second))
        assertEquals(1, count("app.reading_history", "user_id", user.second))
    }

    /** Block 선행 확정 뒤 대기한 새 방문은 거절하며 이미 확정한 방문 replay는 원문을 숨긴다. */
    @Test
    fun historyVisitBlockSerializationAndCurrentResult() {
        val user = member()
        val author = member()
        val article = story(author.second).first
        val ctx = historyContext(user.first, article)
        val operation = UUID.randomUUID()
        body(visit(user.first, ctx, operation))
        val next = historyContext(user.first, article)
        val results = ordered("command_receipt", "INSERT", "WHEN (NEW.command_kind='community.block.set')", { block(user.first, author.second, 0, true) }, { visit(user.first, next) })
        body(results.first)
        error(results.second, 404, "RESOURCE_UNAVAILABLE")
        val replay = body(visit(user.first, ctx, operation))
        assertTrue(replay["replayed"].asBoolean())
        assertEquals("unavailable", replay["current"]["value"]["entry"]["availability"].asText())
        assertTrue(replay["current"]["value"]["entry"]["story"].isNull)
        assertEquals(1, count("app.reading_history", "user_id", user.second))
    }

    /** 첫 저장 뒤 receipt 오류는 경계와 singleton 생성까지 모두 되돌린다. */
    @Test
    fun historyVisitReceiptFailureAndCapacity() {
        val user = member()
        val article = story(user.second).first
        val ctx = historyContext(user.first, article)
        val operation = UUID.randomUUID()
        failReceipt { visit(user.first, ctx, operation) }
        for (table in listOf("reading_history", "history_story_boundary", "library_user_state")) assertEquals(0, count("app.$table", "user_id", user.second))
        body(visit(user.first, ctx, operation))
        sql.update("UPDATE app.library_user_state SET history_collection_version=9007199254740990 WHERE user_id=?", user.second)
        sql.update("UPDATE app.history_story_boundary SET version=9007199254740990 WHERE user_id=?", user.second)
        val last = historyContext(user.first, article)
        val lastOperation = UUID.randomUUID()
        assertEquals(9007199254740991L, body(visit(user.first, last, lastOperation))["appliedVersion"].asLong())
        error(visit(user.first, historyContext(user.first, article)), 409, "VERSION_EXHAUSTED")
        assertTrue(body(visit(user.first, last, lastOperation))["replayed"].asBoolean())
    }

    /** 실제 HTTP 명령을 고정된 문맥과 UUID로 보내며 재시도 때 문맥을 재발급하지 않는다. */
    private fun visit(subject: UUID, ctx: JsonNode, operation: UUID = UUID.randomUUID()): HttpResponse<String> = call(subject, "/v1/me/reading-visits", visitInput(ctx, operation), "POST")

    /** JSON 직렬화는 시험 token을 문자열로 전달하되 기록은 별도 마스킹한다. */
    private fun visitInput(ctx: JsonNode, operation: UUID = UUID.randomUUID()): String = mapper.writeValueAsString(mapOf("operationId" to operation, "visitContext" to ctx["token"].asText()))

    /** 토큰을 검증 표본이나 로그에 남기지 않고 문자열 형태만 보존한다. */
    private fun redactedHistory(value: JsonNode): JsonNode {
        val result = value.deepCopy<JsonNode>()
        if (result.isObject) {
            if (result.path("details").isTextual) {
                (result as com.fasterxml.jackson.databind.node.ObjectNode).put("details", "x".repeat(result.path("details").textValue().length))
            }
            val context = result.get("visitContext")
            if (context?.isTextual == true) (result as com.fasterxml.jackson.databind.node.ObjectNode).put("visitContext", "visit-v1.redacted")
            if (context?.isObject == true) (context as com.fasterxml.jackson.databind.node.ObjectNode).put("token", "visit-v1.redacted")
        }
        return result
    }

    /** 빈 집합과 백 개 명시 대상은 가상0이며 GET이 상태나 경계를 생성하지 않는다. */
    @Test
    fun historyQueryVirtualZeroAndExplicitTargets() {
        val user = member()
        val article = story(user.second, visibility = "unlisted", memberOnly = true).first
        val before = count("app.command_receipt", "actor_id", user.second)
        val empty = body(call(user.first, "/v1/me/reading-history"))
        assertEquals(0, empty["version"].asInt())
        assertEquals(0, empty["clearGeneration"].asInt())
        assertTrue(empty["visitContext"].isNull)
        val context = historyContext(user.first, article)
        assertEquals(article.toString(), context["storyId"].asText())
        assertEquals(0, context["storyBoundaryVersion"].asInt())
        val claims = this.context.getBean(com.kostolany.server.collections.infrastructure.VisitContexts::class.java).verify(context["token"].asText(), user.second, sessions.getValue(user.first))
        assertEquals(Instant.parse(context["observedAt"].asText()), claims.observedAt)
        val ids = listOf(article) + (1..99).map { UUID.randomUUID() }
        val explicit = body(call(user.first, "/v1/me/reading-history?storyIds=${ids.joinToString(",")}&limit=1"))
        assertEquals(ids.map(UUID::toString), explicit["viewedStates"].map { it["storyId"].asText() })
        assertTrue(explicit["viewedStates"].all { !it["viewed"].asBoolean() && it["boundaryVersion"].asInt() == 0 })
        assertEquals(0, count("app.library_user_state", "user_id", user.second))
        assertEquals(0, count("app.history_story_boundary", "user_id", user.second))
        assertEquals(0, count("app.reading_history", "user_id", user.second))
        assertEquals(before, count("app.command_receipt", "actor_id", user.second))
    }

    /** 현재 카드와 Block 뒤 미가용 행은 개인 시각을 보존하고 페이지는 원본 변경을 감지한다. */
    @Test
    fun historyQueryCardsBlockAndPages() {
        val user = member()
        val author = member()
        val articles = (1..3).map { story(author.second).first }.sortedBy(UUID::toString)
        val at = Instant.parse("2026-12-01T00:00:00Z")
        articles.forEach { fixtureHistory(user.second, it, at) }
        val first = body(call(user.first, "/v1/me/reading-history?limit=1"))
        assertEquals(3, first["total"].asInt())
        assertEquals(articles[0].toString(), first["items"][0]["storyId"].asText())
        assertTrue(first["items"][0]["story"]["viewed"].asBoolean())
        val cursor = first["nextCursor"].asText()
        val second = body(call(user.first, "/v1/me/reading-history?limit=1&cursor=$cursor"))
        assertEquals(articles[1].toString(), second["items"][0]["storyId"].asText())
        error(call(user.first, "/v1/me/reading-history?limit=2&cursor=$cursor"), 400, "INVALID_CURSOR")
        error(call(member().first, "/v1/me/reading-history?limit=1&cursor=$cursor"), 400, "INVALID_CURSOR")
        error(call(user.first, "/v1/me/reading-history?limit=1&cursor=${cursor.dropLast(8)}aaaaaaaa"), 400, "INVALID_CURSOR")
        body(block(user.first, author.second, 0, true))
        error(call(user.first, "/v1/me/reading-history?limit=1&cursor=$cursor"), 409, "COLLECTION_CHANGED")
        val blocked = body(call(user.first, "/v1/me/reading-history"))
        assertTrue(blocked["items"].all { it["story"].isNull && it["availability"].asText() == "unavailable" && it["viewed"].asBoolean() })
        error(call(user.first, "/v1/me/reading-history?contextStoryId=${articles[0]}"), 404, "RESOURCE_UNAVAILABLE")
        assertEquals(3, count("app.reading_history", "user_id", user.second))
    }

    /** 엄격한 query와 인증 실패는 빈 이력 성공으로 바꾸지 않는다. */
    @Test
    fun historyQueryInputsAndFailures() {
        val user = member()
        val id = UUID.randomUUID()
        for (query in listOf("actor=$id", "storyIds=", "storyIds=null", "storyIds=$id,$id", "storyIds=$id&cursor=x", "storyIds=$id&contextStoryId=$id", "contextStoryId=x", "contextStoryId=$id&contextStoryId=$id", "limit=0", "limit=101", "cursor=", "storyIds=${(1..101).joinToString(",") { UUID.randomUUID().toString() }}")) error(call(user.first, "/v1/me/reading-history?$query"), 400, "VALIDATION_FAILED")
        error(call(null, "/v1/me/reading-history"), 401, "AUTH_REQUIRED")
        error(call(user.first, "/v1/me/reading-history", signed = "invalid"), 401, "AUTH_INVALID")
        error(call(user.first, "/v1/me/reading-history?contextStoryId=$id"), 404, "RESOURCE_UNAVAILABLE")
        try {
            admin("REVOKE SELECT ON app.reading_history FROM foundation_runtime")
            error(call(user.first, "/v1/me/reading-history"), 503, "WRITE_RETRY_REQUIRED")
        } finally {
            admin("GRANT SELECT ON app.reading_history TO foundation_runtime")
        }
        assertTrue(body(call(user.first, "/v1/me/reading-history"))["items"].isEmpty)
    }

    /** 직접 조회 단위에서는 합성 방문만 준비하고 쓰기 API 성공으로 집계하지 않는다. */
    private fun fixtureHistory(actor: UUID, story: UUID, at: Instant) {
        val operation = UUID.randomUUID()
        sql.update("INSERT INTO app.history_story_boundary(user_id,story_id,version,last_operation_id) VALUES(?,?,1,?)", actor, story, operation)
        sql.update("INSERT INTO app.reading_history(user_id,story_id,visit_id,visited_at,clear_generation,story_boundary_version) VALUES(?,?,?,?,0,1)", actor, story, operation, java.sql.Timestamp.from(at))
        sql.update("INSERT INTO app.library_user_state(user_id,history_collection_version) VALUES(?,1) ON CONFLICT(user_id) DO UPDATE SET history_collection_version=app.library_user_state.history_collection_version+1", actor)
    }

    /** 실제 본문 접근 조회로 받은 문맥을 이후 같은 인증 수명의 방문 명령에 사용한다. */
    private fun historyContext(subject: UUID, story: UUID): JsonNode = body(call(subject, "/v1/me/reading-history?contextStoryId=$story"))["visitContext"]

    /** receipt 저장 뒤 현재 결과 조회가 실패해도 전체 변경을 되돌리고 확정된 명령의 조회 장애는 재적용하지 않는다. */
    @Test
    fun hCurrentProjectionFailureRollsBackAndReplayPreservesCommit() {
        for (deleting in listOf(false, true)) {
            val user = member()
            val article = story(user.second)
            val id = if (deleting) UUID.fromString(body(highlight(user.first, highlightInput(article, 0)))["current"]["value"]["item"]["id"].asText()) else UUID.randomUUID()
            val input = highlightInput(article, 0)
            val operation = UUID.randomUUID()
            val rows = sql.queryForList("SELECT * FROM app.highlight WHERE owner_id=?", user.second)
            val state = sql.queryForList("SELECT * FROM app.library_user_state WHERE user_id=?", user.second)
            val receipts = count("app.command_receipt", "actor_id", user.second)
            admin("CREATE FUNCTION app.highlight_result_reject() RETURNS trigger LANGUAGE plpgsql SECURITY DEFINER SET search_path=pg_catalog AS 'BEGIN REVOKE SELECT ON app.library_user_state FROM foundation_runtime; RETURN NEW; END'; CREATE TRIGGER highlight_result_reject AFTER INSERT ON app.command_receipt FOR EACH ROW WHEN (NEW.command_kind IN ('library.highlight.add','library.highlight.delete')) EXECUTE FUNCTION app.highlight_result_reject()")
            try {
                val failed = if (deleting) deleteHighlight(user.first, id, 1, 1, operation) else highlight(user.first, input)
                error(failed, 503, "WRITE_RETRY_REQUIRED")
                assertEquals("sameOperation", mapper.readTree(failed.body())["retry"].asText())
                assertTrue(sql.queryForObject("SELECT has_table_privilege('foundation_runtime','app.library_user_state','SELECT')", Boolean::class.java)!!)
            } finally {
                admin("DROP TRIGGER highlight_result_reject ON app.command_receipt; DROP FUNCTION app.highlight_result_reject(); GRANT SELECT ON app.library_user_state TO foundation_runtime")
            }
            assertEquals(rows, sql.queryForList("SELECT * FROM app.highlight WHERE owner_id=?", user.second))
            assertEquals(state, sql.queryForList("SELECT * FROM app.library_user_state WHERE user_id=?", user.second))
            assertEquals(receipts, count("app.command_receipt", "actor_id", user.second))
            val committed = body(if (deleting) deleteHighlight(user.first, id, 1, 1, operation) else highlight(user.first, input))
            assertFalse(committed["replayed"].asBoolean())
            val committedRows = sql.queryForList("SELECT * FROM app.highlight WHERE owner_id=?", user.second)
            val committedState = sql.queryForList("SELECT * FROM app.library_user_state WHERE user_id=?", user.second)
            try {
                admin("REVOKE SELECT ON app.library_user_state FROM foundation_runtime")
                error(if (deleting) deleteHighlight(user.first, id, 1, 1, operation) else highlight(user.first, input), 503, "WRITE_RETRY_REQUIRED")
            } finally {
                admin("GRANT SELECT ON app.library_user_state TO foundation_runtime")
            }
            assertEquals(committedRows, sql.queryForList("SELECT * FROM app.highlight WHERE owner_id=?", user.second))
            assertEquals(committedState, sql.queryForList("SELECT * FROM app.library_user_state WHERE user_id=?", user.second))
            assertEquals(receipts + 1, count("app.command_receipt", "actor_id", user.second))
            val replay = body(if (deleting) deleteHighlight(user.first, id, 1, 1, operation) else highlight(user.first, input))
            assertTrue(replay["replayed"].asBoolean())
            assertEquals(committed["appliedVersion"], replay["appliedVersion"])
            assertEquals(committed["current"], replay["current"])
        }
    }

    /** 실제 actor 잠금 시간 초과는 부분 저장 없이 끝나고 잠금 해제 뒤 같은 명령으로 한 번 확정된다. */
    @Test
    fun hLockTimeoutPreservesStateAndSameOperationRecovers() {
        for (deleting in listOf(false, true)) {
            val user = member()
            val article = story(user.second)
            val id = if (deleting) UUID.fromString(body(highlight(user.first, highlightInput(article, 0)))["current"]["value"]["item"]["id"].asText()) else UUID.randomUUID()
            val input = highlightInput(article, 0)
            val operation = UUID.randomUUID()
            val rows = sql.queryForList("SELECT * FROM app.highlight WHERE owner_id=?", user.second)
            val state = sql.queryForList("SELECT * FROM app.library_user_state WHERE user_id=?", user.second)
            val receipts = count("app.command_receipt", "actor_id", user.second)
            val pool = Executors.newSingleThreadExecutor()
            try {
                db.admin().use { guard ->
                    guard.autoCommit = false
                    try {
                        guard.prepareStatement("SELECT id FROM app.app_user WHERE id=? FOR NO KEY UPDATE").use {
                            it.setObject(1, user.second)
                            it.executeQuery().close()
                        }
                        val pending = pool.submit<HttpResponse<String>> { if (deleting) deleteHighlight(user.first, id, 1, 1, operation) else highlight(user.first, input) }
                        awaitLocks(guard, 1)
                        assertFalse(pending.isDone)
                        val failed = pending.get(15, TimeUnit.SECONDS)
                        error(failed, 503, "WRITE_RETRY_REQUIRED")
                        assertEquals("sameOperation", mapper.readTree(failed.body())["retry"].asText())
                    } finally {
                        guard.rollback()
                    }
                }
            } finally {
                pool.shutdownNow()
                assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS))
            }
            assertEquals(rows, sql.queryForList("SELECT * FROM app.highlight WHERE owner_id=?", user.second))
            assertEquals(state, sql.queryForList("SELECT * FROM app.library_user_state WHERE user_id=?", user.second))
            assertEquals(receipts, count("app.command_receipt", "actor_id", user.second))
            val recovered = body(if (deleting) deleteHighlight(user.first, id, 1, 1, operation) else highlight(user.first, input))
            assertFalse(recovered["replayed"].asBoolean())
            assertEquals(if (deleting) 2 else 1, recovered["appliedVersion"].asInt())
            assertTrue(body(if (deleting) deleteHighlight(user.first, id, 1, 1, operation) else highlight(user.first, input))["replayed"].asBoolean())
            assertEquals(receipts + 1, count("app.command_receipt", "actor_id", user.second))
        }
    }

    /** 글별 페이지도 본인 전체 집합 변경을 감지하며 타인 저장과 현재 이름 변경은 저장 snapshot을 바꾸지 않는다. */
    @Test
    fun hFilteredPageKeepsGlobalVersionAndSnapshotIsolation() {
        val user = member()
        val author = member()
        val other = member()
        val article = story(author.second, payload = """{"blocks":[{"kind":"text","text":"본문 다음","bold":false,"highlight":null}]}""")
        body(highlight(user.first, highlightInput(article, 0)))
        body(highlight(user.first, highlightInput(article, 1, "다음", 3)))
        val query = "/v1/me/highlights?storyId=${article.first}&contentVersion=cv1:${article.second}:body&limit=1"
        val page = body(call(user.first, query))
        val cursor = page["nextCursor"].asText()
        sql.update("UPDATE app.profile SET name='변경한 현재 이름',version=version+1 WHERE user_id=?", author.second)
        body(highlight(other.first, highlightInput(article, 0)))
        val unchanged = body(call(user.first, "$query&cursor=$cursor"))
        assertEquals(page["snapshot"], unchanged["snapshot"])
        assertEquals(2, unchanged["version"].asInt())
        assertEquals("초기 이름", unchanged["items"][0]["authorName"].asText())
        body(highlight(user.first, highlightInput(story(author.second), 2)))
        error(call(user.first, "$query&cursor=$cursor"), 409, "COLLECTION_CHANGED")
        val changed = body(call(user.first, query))
        assertEquals(3, changed["version"].asInt())
        assertEquals(2, changed["total"].asInt())
        assertNotEquals(page["snapshot"], changed["snapshot"])
        val otherPage = body(call(other.first, "/v1/me/highlights"))
        assertEquals(1, otherPage["version"].asInt())
        assertEquals(1, otherPage["total"].asInt())
    }

    /** commit에서 지연 제약이 실패해도 최초 저장과 삭제를 모두 rollback하고 같은 명령으로 복구한다. */
    @Test
    fun hDeferredCommitFailureRollsBackAndRetries() {
        for (deleting in listOf(false, true)) {
            val user = member()
            val article = story(user.second)
            val id = if (deleting) UUID.fromString(body(highlight(user.first, highlightInput(article, 0)))["current"]["value"]["item"]["id"].asText()) else UUID.randomUUID()
            val input = highlightInput(article, 0)
            val operation = UUID.randomUUID()
            val rows = sql.queryForList("SELECT * FROM app.highlight WHERE owner_id=?", user.second)
            val state = sql.queryForList("SELECT * FROM app.library_user_state WHERE user_id=?", user.second)
            val receipts = count("app.command_receipt", "actor_id", user.second)
            admin("CREATE FUNCTION app.highlight_commit_reject() RETURNS trigger LANGUAGE plpgsql AS 'BEGIN RAISE EXCEPTION USING ERRCODE=''23514'', MESSAGE=''synthetic deferred failure''; END'; CREATE CONSTRAINT TRIGGER highlight_commit_reject AFTER INSERT ON app.command_receipt DEFERRABLE INITIALLY DEFERRED FOR EACH ROW WHEN (NEW.command_kind IN ('library.highlight.add','library.highlight.delete')) EXECUTE FUNCTION app.highlight_commit_reject()")
            try {
                assertTrue(sql.queryForObject("SELECT tgdeferrable AND tginitdeferred FROM pg_trigger WHERE tgname='highlight_commit_reject'", Boolean::class.java)!!)
                error(if (deleting) deleteHighlight(user.first, id, 1, 1, operation) else highlight(user.first, input), 500, "INTERNAL_ERROR")
            } finally {
                admin("DROP TRIGGER highlight_commit_reject ON app.command_receipt; DROP FUNCTION app.highlight_commit_reject()")
            }
            assertEquals(rows, sql.queryForList("SELECT * FROM app.highlight WHERE owner_id=?", user.second))
            assertEquals(state, sql.queryForList("SELECT * FROM app.library_user_state WHERE user_id=?", user.second))
            assertEquals(receipts, count("app.command_receipt", "actor_id", user.second))
            val recovered = body(if (deleting) deleteHighlight(user.first, id, 1, 1, operation) else highlight(user.first, input))
            assertFalse(recovered["replayed"].asBoolean())
            assertEquals(if (deleting) 2 else 1, recovered["appliedVersion"].asInt())
            if (!deleting) assertTrue(sql.queryForObject("SELECT h.created_at=r.completed_at FROM app.highlight h JOIN app.command_receipt r ON r.result_id=h.id AND r.actor_id=h.owner_id WHERE h.owner_id=? AND r.operation_id=?", Boolean::class.java, user.second, UUID.fromString(mapper.readTree(input)["operationId"].asText()))!!)
        }
    }

    /** 조회 중 별도 삭제와 Block이 확정되어도 응답은 한 snapshot이고 후속 페이지는 변경을 감지한다. */
    @Test
    fun hQuerySnapshotOverlapsDeleteAndBlock() {
        for (deleting in listOf(true, false)) {
            val user = member()
            val author = member()
            body(highlight(user.first, highlightInput(story(author.second), 0)))
            val id = UUID.fromString(body(highlight(user.first, highlightInput(story(author.second), 1)))["current"]["value"]["item"]["id"].asText())
            val pool = Executors.newSingleThreadExecutor()
            try {
                db.admin().use { guard ->
                    guard.autoCommit = false
                    try {
                        guard.createStatement().use { it.execute("LOCK TABLE app.story IN ACCESS EXCLUSIVE MODE") }
                        val pending = pool.submit<HttpResponse<String>> { call(user.first, "/v1/me/highlights?limit=1") }
                        awaitLocks(guard, 1)
                        assertFalse(pending.isDone)
                        body(if (deleting) deleteHighlight(user.first, id, 1, 2) else block(user.first, author.second, 0, true))
                        guard.commit()
                        val before = body(pending.get(15, TimeUnit.SECONDS))
                        assertEquals(2, before["version"].asInt())
                        assertEquals(2, before["total"].asInt())
                        assertTrue(before["items"][0]["canOpen"].asBoolean())
                        error(call(user.first, "/v1/me/highlights?limit=1&cursor=${before["nextCursor"].asText()}"), 409, "COLLECTION_CHANGED")
                        val after = body(call(user.first, "/v1/me/highlights?limit=1"))
                        assertEquals(if (deleting) 3 else 2, after["version"].asInt())
                        assertEquals(if (deleting) 1 else 2, after["total"].asInt())
                        assertEquals(deleting, after["items"][0]["canOpen"].asBoolean())
                    } finally {
                        guard.rollback()
                    }
                }
            } finally {
                pool.shutdownNow()
                assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS))
            }
        }
    }

    /** 현재 revision 선행 변경 뒤 대기한 기존 Add와 Hide도 새 참조를 정상 재조회한다. */
    @Test
    fun hRevisionLockFixPreservesAddAndHide() {
        for (adding in listOf(true, false)) {
            val user = member()
            val article = story(member().second)
            val replacement = UUID.randomUUID()
            val list = UUID.fromString(body(call(user.first, "/v1/me/lists"))["items"][0]["id"].asText())
            val lifetime = scope(user.first)
            val pool = Executors.newSingleThreadExecutor()
            try {
                db.admin().use { guard ->
                    guard.autoCommit = false
                    try {
                        guard.createStatement().use { statement ->
                            statement.execute("INSERT INTO app.published_revision(id,story_id,revision_number,kind,title,payload,presentation,content_hash,reading_minutes) VALUES('$replacement','${article.first}',2,'reference','새 제목','{\"blocks\":[{\"kind\":\"text\",\"text\":\"새 본문\",\"bold\":false,\"highlight\":null}]}','{\"bodyCoverage\":\"captured\"}',decode(repeat('00',32),'hex'),1)")
                            statement.execute("UPDATE app.story SET current_revision_id='$replacement' WHERE id='${article.first}'")
                        }
                        val pending = pool.submit<HttpResponse<String>> { if (adding) add(user.first, list, article.first, 1) else call(user.first, "/v1/me/hidden-stories/${article.first}", """{"operationId":"${UUID.randomUUID()}","expectedVersion":0,"hidden":true,"scopeId":"$lifetime"}""") }
                        awaitLocks(guard, 1)
                        assertFalse(pending.isDone)
                        guard.commit()
                        body(pending.get(15, TimeUnit.SECONDS))
                    } finally {
                        guard.rollback()
                    }
                }
            } finally {
                pool.shutdownNow()
                assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS))
            }
            assertEquals(1, if (adding) count("app.list_item", "list_id", list) else count("app.hidden_story", "actor_id", user.second))
            assertEquals(replacement, sql.queryForObject("SELECT current_revision_id FROM app.story WHERE id=?", UUID::class.java, article.first))
        }
    }

    /** Mute와 숨김 및 scope 종료는 직접 구절 선택이나 다른 업무 원본을 삭제하지 않는다. */
    @Test
    fun hHighlightsPreserveOtherBusinessState() {
        val user = member()
        val author = member()
        val article = story(author.second, visibility = "unlisted", memberOnly = true)
        val list = UUID.fromString(body(call(user.first, "/v1/me/lists"))["items"][0]["id"].asText())
        val item = body(add(user.first, list, article.first, 1))["current"]["value"]["item"]
        body(note(user.first, list, article.first, UUID.fromString(item["incarnation"].asText()), 1, "목록 메모"))
        val lifetime = scope(user.first)
        body(call(user.first, "/v1/me/hidden-stories/${article.first}", """{"operationId":"${UUID.randomUUID()}","expectedVersion":0,"hidden":true,"scopeId":"$lifetime"}"""))
        body(call(user.first, "/v1/me/mutes/writer/${author.second}", """{"operationId":"${UUID.randomUUID()}","expectedVersion":0,"muted":true}"""))
        body(call(user.first, "/v1/me/library-scopes/$lifetime", """{"operationId":"${UUID.randomUUID()}","expectedVersion":1,"state":"ended"}"""))
        val tables = listOf("app_user", "profile", "reading_preference", "display_preference", "onboarding_progress", "story", "published_revision", "story_list", "list_item", "list_item_removal", "saved_list", "library_undo_scope", "follow", "mute", "block", "hidden_story", "reading_history", "history_story_boundary")
        val before = tables.associateWith { table -> sql.queryForObject("SELECT coalesce(jsonb_agg(to_jsonb(t) ORDER BY to_jsonb(t)::text),'[]'::jsonb)::text FROM app.$table t", String::class.java) }
        val bodyBefore = body(call(user.first, "/v1/stories/${article.first}"))
        val input = highlightInput(article, 0)
        val saved = body(highlight(user.first, input))["current"]["value"]["item"]
        assertTrue(saved["canOpen"].asBoolean())
        assertEquals(saved, body(call(user.first, "/v1/me/highlights"))["items"][0])
        body(deleteHighlight(user.first, UUID.fromString(saved["id"].asText()), 1, 1))
        assertEquals(bodyBefore, body(call(user.first, "/v1/stories/${article.first}")))
        assertEquals(before, tables.associateWith { table -> sql.queryForObject("SELECT coalesce(jsonb_agg(to_jsonb(t) ORDER BY to_jsonb(t)::text),'[]'::jsonb)::text FROM app.$table t", String::class.java) })
    }

    /** 응답 본문을 소비하지 않은 성공도 같은 operation과 현재 조회로 복구하며 socket 단절과 구분한다. */
    @Test
    fun hDiscardedResponseBodyAndRecovery() {
        val user = member()
        val input = highlightInput(story(user.second), 0)
        val request = HttpRequest.newBuilder(URI("http://127.0.0.1:$port/v1/me/highlights")).header("Authorization", "Bearer ${token(user.first)}").header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(input)).timeout(java.time.Duration.ofSeconds(20)).build()
        assertEquals(200, client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode())
        assertEquals(1, count("app.highlight", "owner_id", user.second))
        val repeated = body(highlight(user.first, input))
        assertTrue(repeated["replayed"].asBoolean())
        val id = UUID.fromString(repeated["current"]["value"]["item"]["id"].asText())
        val operation = UUID.randomUUID()
        val remove = HttpRequest.newBuilder(URI("http://127.0.0.1:$port/v1/me/highlights/$id")).header("Authorization", "Bearer ${token(user.first)}").header("Idempotency-Key", operation.toString()).header("X-Expected-Version", "1").header("X-Expected-Collection-Version", "1").DELETE().timeout(java.time.Duration.ofSeconds(20)).build()
        assertEquals(200, client.send(remove, HttpResponse.BodyHandlers.discarding()).statusCode())
        assertEquals(0, count("app.highlight", "owner_id", user.second))
        assertTrue(body(deleteHighlight(user.first, id, 1, 1, operation))["replayed"].asBoolean())
        assertEquals(0, body(call(user.first, "/v1/me/highlights"))["total"].asInt())
    }

    /** 필터를 포함한 조회는 전체 집합을 변경하지 않으며 항목마다 본문 쿼리를 늘리지 않는다. */
    @Test
    fun hHundredHighlightsUseBatchedReferences() {
        val user = member()
        repeat(2) { fixtureHighlight(user.second, story(user.second)) }
        com.kostolany.reading.ReadingJdbcObservation.queries.set(0)
        body(call(user.first, "/v1/me/highlights?limit=100"))
        val small = com.kostolany.reading.ReadingJdbcObservation.queries.get()
        repeat(98) { fixtureHighlight(user.second, story(user.second)) }
        val receipts = count("app.command_receipt", "actor_id", user.second)
        com.kostolany.reading.ReadingJdbcObservation.queries.set(0)
        assertEquals(100, body(call(user.first, "/v1/me/highlights?limit=100"))["items"].size())
        val large = com.kostolany.reading.ReadingJdbcObservation.queries.get()
        assertEquals(small, large)
        assertTrue(large in 1..12)
        assertEquals(0, count("app.library_user_state", "user_id", user.second))
        assertEquals(receipts, count("app.command_receipt", "actor_id", user.second))
        println("Highlights SQL calls: two=$small hundred=$large; candidate digest covers all matching snapshots")
        db.admin().use { c ->
            c.createStatement().use { q ->
                q.executeQuery("EXPLAIN (FORMAT JSON) SELECT id FROM app.highlight WHERE owner_id='${user.second}' ORDER BY created_at DESC,id ASC").use { r ->
                    r.next()
                    java.io.File("build/reports/highlights-explain.json").writeText(r.getString(1))
                }
            }
        }
    }

    /** 큰 snapshot 페이지는 잘라낸 성공 대신 명시 오류를 반환하며 작은 페이지로 재조회한다. */
    @Test
    fun hQueryResponseLimitPreservesData() {
        val user = member()
        val article = story(user.second, payload = mapper.writeValueAsString(mapOf("blocks" to listOf(mapOf("kind" to "text", "text" to "x".repeat(60000), "bold" to false, "highlight" to null)))))
        repeat(24) { index -> sql.update("INSERT INTO app.highlight(id,owner_id,story_id,revision_id,representation,start_utf16,end_utf16,quote,title_snapshot,author_name_snapshot) VALUES(?,?,?,?,'body',?,?,repeat('x',50000),'제목','작가')", UUID.randomUUID(), user.second, article.first, article.second, index, index + 50000) }
        error(call(user.first, "/v1/me/highlights?limit=100"), 413, "PAYLOAD_TOO_LARGE")
        assertEquals(1, body(call(user.first, "/v1/me/highlights?limit=1"))["items"].size())
        assertEquals(24, count("app.highlight", "owner_id", user.second))
        assertEquals(0, count("app.library_user_state", "user_id", user.second))
    }

    /** 같은 집합의 다른 구절 경쟁과 지연된 최초 요청은 새 승인 CAS를 우회하지 못한다. */
    @Test
    fun hDifferentPassageRaceAndLateFirstSave() {
        val user = member()
        val article = story(user.second)
        val late = highlightInput(article, 0)
        val results = concurrent(user.second, listOf({ highlight(user.first, highlightInput(article, 0, "본")) }, { highlight(user.first, highlightInput(article, 0, "문", 1)) }))
        assertEquals(listOf(200, 409), results.map { it.statusCode() }.sorted())
        val id = UUID.fromString(body(results.first { it.statusCode() == 200 })["current"]["value"]["item"]["id"].asText())
        body(deleteHighlight(user.first, id, 1, 1))
        error(highlight(user.first, late), 409, "VERSION_CONFLICT")
        assertEquals(0, count("app.highlight", "owner_id", user.second))
        assertEquals(2, body(call(user.first, "/v1/me/highlights"))["version"].asInt())
    }

    /** 삭제와 재저장 뒤 과거 저장·삭제의 결과 ID를 새 강조에 재적용하지 않는다. */
    @Test
    fun hDeleteRecreateAndOldCommands() {
        val user = member()
        val article = story(user.second)
        val input = highlightInput(article, 0)
        val saved = body(highlight(user.first, input))
        val id = UUID.fromString(saved["current"]["value"]["item"]["id"].asText())
        val operation = UUID.randomUUID()
        val removed = body(deleteHighlight(user.first, id, 1, 1, operation))
        assertEquals(2, removed["appliedVersion"].asInt())
        assertTrue(removed["current"]["value"]["item"].isNull)
        assertEquals(0, count("app.highlight", "owner_id", user.second))
        val recreated = body(highlight(user.first, highlightInput(article, 2)))["current"]["value"]["item"]
        assertNotEquals(id.toString(), recreated["id"].asText())
        for ((result, applied) in listOf(body(highlight(user.first, input)) to 1, body(deleteHighlight(user.first, id, 1, 1, operation)) to 2)) {
            assertTrue(result["replayed"].asBoolean())
            assertEquals(applied, result["appliedVersion"].asInt())
            assertEquals(3, result["current"]["value"]["version"].asInt())
            assertTrue(result["current"]["value"]["item"].isNull)
        }
        error(deleteHighlight(user.first, id, 1, 3), 404, "RESOURCE_UNAVAILABLE")
        error(deleteHighlight(user.first, UUID.fromString(recreated["id"].asText()), 1, 1, operation), 409, "OPERATION_CONFLICT")
        assertEquals(recreated, body(call(user.first, "/v1/me/highlights"))["items"][0])
        assertEquals(1, count("app.highlight", "owner_id", user.second))
    }

    /** 타인 snapshot은 공개하지 않고 원문 차단 뒤 본인의 삭제와 결과 확인은 허용한다. */
    @Test
    fun hDeleteOwnershipBlockAndIndependentVersions() {
        val user = member()
        val other = member()
        val author = member()
        val input = highlightInput(story(author.second), 0)
        val id = UUID.fromString(body(highlight(user.first, input))["current"]["value"]["item"]["id"].asText())
        error(deleteHighlight(other.first, id, 1, 1), 404, "RESOURCE_UNAVAILABLE")
        error(deleteHighlight(user.first, id, 0, 1), 409, "VERSION_CONFLICT")
        error(deleteHighlight(user.first, id, 1, 0), 409, "VERSION_CONFLICT")
        body(block(user.first, author.second, 0, true))
        assertFalse(body(call(user.first, "/v1/me/highlights"))["items"][0]["canOpen"].asBoolean())
        body(deleteHighlight(user.first, id, 1, 1))
        assertTrue(body(highlight(user.first, input))["current"]["value"]["item"].isNull)
        assertEquals(0, count("app.library_user_state", "user_id", other.second))
        assertEquals(1, count("app.block", "actor_id", user.second))
    }

    /** DELETE의 필수 단일 헤더와 엄격한 전송 및 인증 경계를 검사한다. */
    @Test
    fun hDeleteStrictHeadersAndIdentity() {
        val user = member()
        val id = UUID.fromString(body(highlight(user.first, highlightInput(story(user.second), 0)))["current"]["value"]["item"]["id"].asText())
        val path = "/v1/me/highlights/$id"
        val headers = mapOf("Idempotency-Key" to UUID.randomUUID().toString(), "X-Expected-Version" to "1", "X-Expected-Collection-Version" to "1")
        error(call(null, path, method = "DELETE", headers = headers), 401, "AUTH_REQUIRED")
        error(call(user.first, path, method = "DELETE", headers = headers, signed = "bad"), 401, "AUTH_INVALID")
        error(call(authUser(), path, method = "DELETE", headers = headers), 409, "ACCOUNT_NOT_INITIALIZED")
        for (kind in listOf("service", "anonymous", "missingSession", "badSession")) assertTrue(call(user.first, path, method = "DELETE", headers = headers, signed = token(user.first, kind)).statusCode() in setOf(401, 403))
        for (name in headers.keys) {
            error(call(user.first, path, method = "DELETE", headers = headers - name), 400, "VALIDATION_FAILED")
            for (value in listOf("", "null", "bad")) error(call(user.first, path, method = "DELETE", headers = headers + (name to value)), 400, "VALIDATION_FAILED")
            val request = HttpRequest.newBuilder(URI("http://127.0.0.1:$port$path")).header("Authorization", "Bearer ${token(user.first)}")
            headers.forEach { (key, value) -> request.header(key, value) }
            request.header(name, headers.getValue(name))
            error(client.send(request.DELETE().build(), HttpResponse.BodyHandlers.ofString()), 400, "VALIDATION_FAILED")
        }
        for (name in listOf("X-Expected-Version", "X-Expected-Collection-Version")) for (value in listOf("01", "-1", "+1", "1.0", "1e0", "9007199254740992")) error(call(user.first, path, method = "DELETE", headers = headers + (name to value)), 400, "VALIDATION_FAILED")
        for (query in listOf("actor=${user.second}", "role=admin", "scopeId=${UUID.randomUUID()}", "version=1&version=1")) error(call(user.first, "$path?$query", method = "DELETE", headers = headers), 400, "VALIDATION_FAILED")
        error(call(user.first, "/v1/me/highlights/bad", method = "DELETE", headers = headers), 400, "VALIDATION_FAILED")
        error(call(user.first, path, "{}", "DELETE", headers), 400, "VALIDATION_FAILED")
        assertEquals(1, count("app.highlight", "owner_id", user.second))
        body(call(user.first, path, method = "DELETE", headers = headers))
    }

    /** 삭제의 receipt 실패도 원문과 집합 및 이력 경계를 온전히 복구한다. */
    @Test
    fun hDeleteReceiptRollbackAndHistoryIsolation() {
        val user = member()
        val id = UUID.fromString(body(highlight(user.first, highlightInput(story(user.second), 0)))["current"]["value"]["item"]["id"].asText())
        sql.update("UPDATE app.library_user_state SET history_collection_version=14,history_clear_generation=7 WHERE user_id=?", user.second)
        val rows = sql.queryForList("SELECT * FROM app.highlight WHERE owner_id=?", user.second)
        val state = sql.queryForMap("SELECT * FROM app.library_user_state WHERE user_id=?", user.second)
        val receipts = count("app.command_receipt", "actor_id", user.second)
        val operation = UUID.randomUUID()
        failReceipt { deleteHighlight(user.first, id, 1, 1, operation) }
        assertEquals(rows, sql.queryForList("SELECT * FROM app.highlight WHERE owner_id=?", user.second))
        assertEquals(state, sql.queryForMap("SELECT * FROM app.library_user_state WHERE user_id=?", user.second))
        assertEquals(receipts, count("app.command_receipt", "actor_id", user.second))
        body(deleteHighlight(user.first, id, 1, 1, operation))
        val after = sql.queryForMap("SELECT * FROM app.library_user_state WHERE user_id=?", user.second)
        assertEquals(2L, after["highlight_collection_version"])
        assertEquals(14L, after["history_collection_version"])
        assertEquals(7L, after["history_clear_generation"])
    }

    /** 삭제 집합 상한과 항목 버전은 별개이며 상한 후에도 기존 성공을 재확인한다. */
    @Test
    fun hDeleteVersionMaximumAndReplay() {
        val user = member()
        val first = fixtureHighlight(user.second, story(user.second))
        val second = fixtureHighlight(user.second, story(user.second))
        val maximum = 9007199254740991L
        sql.update("INSERT INTO app.library_user_state(user_id,highlight_collection_version) VALUES(?,?)", user.second, maximum - 1)
        sql.update("UPDATE app.highlight SET version=? WHERE id=?", maximum, first)
        val operation = UUID.randomUUID()
        assertEquals(maximum, body(deleteHighlight(user.first, first, maximum, maximum - 1, operation))["appliedVersion"].asLong())
        error(deleteHighlight(user.first, second, 1, maximum), 409, "VERSION_EXHAUSTED")
        assertTrue(body(deleteHighlight(user.first, first, maximum, maximum - 1, operation))["replayed"].asBoolean())
        assertEquals(1, count("app.highlight", "owner_id", user.second))
    }

    /** 같은 삭제 명령은 한 번만 확정되고 다른 입력과 집합 경쟁은 기존 표식을 보존한다. */
    @Test
    fun hDeleteConcurrentOperationAndCollection() {
        for (mode in listOf("same", "payload", "collection")) {
            val user = member()
            val first = fixtureHighlight(user.second, story(user.second))
            val second = fixtureHighlight(user.second, story(user.second))
            sql.update("INSERT INTO app.library_user_state(user_id,highlight_collection_version) VALUES(?,2)", user.second)
            val operation = UUID.randomUUID()
            val results = concurrent(user.second, listOf({ deleteHighlight(user.first, first, 1, 2, operation) }, { deleteHighlight(user.first, if (mode == "same") first else second, 1, 2, if (mode == "collection") UUID.randomUUID() else operation) }))
            assertEquals(if (mode == "same") listOf(200, 200) else listOf(200, 409), results.map { it.statusCode() }.sorted())
            if (mode != "same") error(results.first { it.statusCode() == 409 }, 409, if (mode == "payload") "OPERATION_CONFLICT" else "VERSION_CONFLICT")
            assertEquals(1, count("app.highlight", "owner_id", user.second))
            assertEquals(3, body(call(user.first, "/v1/me/highlights"))["version"].asInt())
        }
    }

    /** 실제 actor 대기로 삭제와 저장의 선행 순서를 확정하고 옛 요청이 새 ID를 건드리지 않게 한다. */
    @Test
    fun hDeleteAndSaveRealLockOrder() {
        for (deleteFirst in listOf(true, false)) {
            val user = member()
            val article = story(user.second)
            val id = UUID.fromString(body(highlight(user.first, highlightInput(article, 0)))["current"]["value"]["item"]["id"].asText())
            val deleted = UUID.randomUUID()
            val added = highlightInput(article, 1)
            val result = if (deleteFirst) ordered("command_receipt", "INSERT", "WHEN (NEW.command_kind='library.highlight.delete')", { deleteHighlight(user.first, id, 1, 1, deleted) }, { highlight(user.first, added) }) else ordered("command_receipt", "INSERT", "WHEN (NEW.command_kind='library.highlight.add')", { highlight(user.first, added) }, { deleteHighlight(user.first, id, 1, 1, deleted) })
            body(result.first)
            error(result.second, 409, "VERSION_CONFLICT")
            assertEquals(if (deleteFirst) 0 else 1, count("app.highlight", "owner_id", user.second))
            if (deleteFirst) {
                val fresh = body(highlight(user.first, highlightInput(article, 2)))["current"]["value"]["item"]["id"].asText()
                assertNotEquals(id.toString(), fresh)
                assertTrue(body(deleteHighlight(user.first, id, 1, 1, deleted))["replayed"].asBoolean())
                assertEquals(fresh, body(call(user.first, "/v1/me/highlights"))["items"][0]["id"].asText())
            }
        }
    }

    /** 같은 operation 문자열은 actor와 명령 종류마다 격리하며 대상 변경은 충돌한다. */
    @Test
    fun hHighlightReceiptActorAndKindIsolation() {
        val first = member()
        val second = member()
        val article = story(first.second)
        val operation = UUID.randomUUID()
        val a = body(highlight(first.first, highlightInput(article, 0, operation = operation)))["current"]["value"]["item"]
        body(highlight(second.first, highlightInput(article, 0, operation = operation)))
        body(deleteHighlight(first.first, UUID.fromString(a["id"].asText()), 1, 1, operation))
        assertEquals(1, count("app.highlight", "owner_id", second.second))
        assertEquals(2, sql.queryForObject("SELECT count(*) FROM app.command_receipt WHERE actor_id=? AND operation_id=?", Int::class.java, first.second, operation))
        error(highlight(first.first, highlightInput(story(first.second), 0, operation = operation)), 409, "OPERATION_CONFLICT")
    }

    /** 삭제는 JSON 본문 대신 기존 명령 헤더만 전송한다. */
    private fun deleteHighlight(subject: UUID, id: UUID, version: Long, collection: Long, operation: UUID = UUID.randomUUID()): HttpResponse<String> = call(subject, "/v1/me/highlights/$id", method = "DELETE", headers = mapOf("Idempotency-Key" to operation.toString(), "X-Expected-Version" to version.toString(), "X-Expected-Collection-Version" to collection.toString()))

    /** 작성 사진의 참조 무결성과 비선택 placeholder를 기존 본문 조회와 동일하게 검사한다. */
    @Test
    fun hSaveImageReferenceAndWrittenPlaceholder() {
        val user = member()
        val asset = UUID.randomUUID()
        sql.update("INSERT INTO app.asset(id,uploader_id,purpose,origin,state,storage_bucket,storage_key,mime_type,byte_size,width,height,sha256,ready_at) VALUES(?,?,'editor','library','ready','synthetic',?,'image/png',1,10,20,decode(repeat('00',32),'hex'),CURRENT_TIMESTAMP)", asset, user.second, asset.toString())
        val document = """{"schemaVersion":3,"version":1,"title":"제목","body":"앞\n￼\n뒤","blocks":["paragraph","paragraph","paragraph"],"marks":[],"images":[{"id":"photo","offset":2,"assetId":"$asset","source":"library","description":"사진","credit":"","width":10,"height":20}],"mentions":[]}"""
        val article = story(user.second, "written", document, "{}")
        error(highlight(user.first, highlightInput(article, 0, "앞")), 500, "INTERNAL_ERROR")
        assertEquals(0, count("app.highlight", "owner_id", user.second))
        sql.update("INSERT INTO app.document_reference(id,revision_id,occurrence_key,kind,asset_id,start_offset) VALUES(?,?,'image:photo','image',?,2)", UUID.randomUUID(), article.second, asset)
        val selection = body(call(user.first, "/v1/stories/${article.first}"))["selection"]
        assertEquals("앞\n\n￼\n\n뒤", selection["text"].asText())
        error(highlight(user.first, highlightInput(article, 0, selection["text"].asText())), 409, "PASSAGE_CHANGED")
        error(highlight(user.first, highlightInput(article, 0, "￼", 3)), 409, "PASSAGE_CHANGED")
        body(highlight(user.first, highlightInput(article, 0, "뒤", 6)))
        val badCoverage = story(user.second, "leveled", """{"facts":["사실"],"interpretation":[]}""", """{"bodyCoverage":"captured"}""")
        error(highlight(user.first, highlightInput(badCoverage, 1, "사실")), 500, "INTERNAL_ERROR")
    }

    /** 현재 revision 변경이 먼저 잠그면 대기한 저장은 새 원문에서 옛 선택을 거절한다. */
    @Test
    fun hSaveWaitsForRevisionCommit() {
        val user = member()
        val article = story(user.second)
        val replacement = UUID.randomUUID()
        val pool = Executors.newSingleThreadExecutor()
        try {
            db.admin().use { guard ->
                guard.autoCommit = false
                try {
                    guard.createStatement().use { statement ->
                        statement.execute("INSERT INTO app.published_revision(id,story_id,revision_number,kind,title,payload,presentation,content_hash,reading_minutes) VALUES('$replacement','${article.first}',2,'reference','새 제목','{\"blocks\":[{\"kind\":\"text\",\"text\":\"새 본문\",\"bold\":false,\"highlight\":null}]}','{\"bodyCoverage\":\"captured\"}',decode(repeat('00',32),'hex'),1)")
                        statement.execute("UPDATE app.story SET current_revision_id='$replacement' WHERE id='${article.first}'")
                    }
                    val pending = pool.submit<HttpResponse<String>> { highlight(user.first, highlightInput(article, 0)) }
                    awaitLocks(guard, 1)
                    assertFalse(pending.isDone)
                    guard.commit()
                    error(pending.get(15, TimeUnit.SECONDS), 409, "PASSAGE_CHANGED")
                } finally {
                    guard.rollback()
                }
            }
        } finally {
            pool.shutdownNow()
            assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS))
        }
        assertEquals(0, count("app.highlight", "owner_id", user.second))
        body(highlight(user.first, highlightInput(article.first to replacement, 0, "새 본문")))
    }

    /** 서버 표시 snapshot과 동일 범위의 ID·시각 및 승인 집합 버전을 각각 보존한다. */
    @Test
    fun hSaveSnapshotSameRangeAndReplay() {
        val user = member()
        val writer = member()
        val article = story(writer.second)
        val input = highlightInput(article, 0)
        val first = body(highlight(user.first, input))
        val item = first["current"]["value"]["item"]
        assertEquals("제목", item["title"].asText())
        assertEquals("초기 이름", item["authorName"].asText())
        assertEquals(1, item["version"].asInt())
        sql.update("UPDATE app.profile SET name='이후 이름',version=version+1 WHERE user_id=?", writer.second)
        val second = body(highlight(user.first, highlightInput(article, 1)))
        assertEquals(item, second["current"]["value"]["item"])
        assertEquals(2, second["appliedVersion"].asInt())
        val replay = body(highlight(user.first, input))
        assertEquals(1, replay["appliedVersion"].asInt())
        assertEquals(2, replay["current"]["value"]["version"].asInt())
        assertTrue(replay["replayed"].asBoolean())
        error(highlight(user.first, input.replace("본문", "변조")), 409, "OPERATION_CONFLICT")
        error(highlight(user.first, highlightInput(article, 0)), 409, "VERSION_CONFLICT")
        assertEquals(1, count("app.highlight", "owner_id", user.second))
        assertEquals(item, body(call(user.first, "/v1/me/highlights"))["items"][0])
    }

    /** 조합형 한글과 이모지 및 문단 사이 두 LF를 정확하게 저장하고 정규화된 다른 원문은 거절한다. */
    @Test
    fun hSaveUnicodeAndParagraphBoundaries() {
        val user = member()
        val article = story(user.second, payload = """{"blocks":[{"kind":"text","text":"가 😀","bold":false,"highlight":null},{"kind":"text","text":"끝","bold":false,"highlight":null}]}""")
        val text = "가 😀\n\n끝"
        val value = body(highlight(user.first, highlightInput(article, 0, text)))
        assertEquals(text, value["current"]["value"]["item"]["passage"]["text"].asText())
        assertEquals(text.length, value["current"]["value"]["item"]["passage"]["end"].asInt())
        error(highlight(user.first, highlightInput(article, 1, "가 😀\n\n끝")), 409, "PASSAGE_CHANGED")
        error(highlight(user.first, highlightInput(article, 1, "x", 4, 5)), 409, "PASSAGE_CHANGED")
        error(highlight(user.first, highlightInput(article, 1, "\n\n끝", 5)), 409, "PASSAGE_CHANGED")
        error(highlight(user.first, highlightInput(article, 1, "가 😀\n", 0)), 409, "PASSAGE_CHANGED")
        error(highlight(user.first, highlightInput(article, 1, "본문", 4294967296)), 409, "PASSAGE_CHANGED")
        body(highlight(user.first, highlightInput(article, 1, "😀", 3)))
    }

    /** 이미지·구분선·미수록 안내를 가로지르는 선택과 정책 본문 저장을 거절한다. */
    @Test
    fun hSaveNonSelectableBlocksAndPolicy() {
        val user = member()
        for (block in listOf("""{"kind":"divider"}""", """{"kind":"missing"}""", """{"kind":"image","assetId":null,"bundleKey":"synthetic/cover","description":"사진","caption":"설명","width":10,"height":20}""")) {
            val article = story(user.second, payload = """{"blocks":[{"kind":"text","text":"앞","bold":false,"highlight":null},$block,{"kind":"text","text":"뒤","bold":false,"highlight":null}]}""")
            val selection = body(call(user.first, "/v1/stories/${article.first}"))["selection"]
            error(highlight(user.first, highlightInput(article, 0, selection["text"].asText())), 409, "PASSAGE_CHANGED")
            val middle = selection["blocks"][1]
            error(highlight(user.first, highlightInput(article, 0, middle["text"].asText(), middle["start"].asLong())), 409, "PASSAGE_CHANGED")
        }
        error(highlight(user.first, highlightInput(story(user.second, personal = false), 0)), 403, "ACTION_NOT_ALLOWED")
        val empty = story(user.second, payload = """{"blocks":[]}""")
        error(highlight(user.first, highlightInput(empty, 0, "제목")), 409, "PASSAGE_CHANGED")
        val summary = story(user.second, payload = """{"blocks":[]}""", presentation = """{"bodyCoverage":"summaryOnly","subtitle":"요약"}""")
        body(highlight(user.first, highlightInput(summary, 0, "요약")))
    }

    /** 작성 문서의 번호·불릿 표현과 수준별 설명은 실제 본문 조회의 선택 좌표와 일치한다. */
    @Test
    fun hSaveWrittenAndFourExplanationLevels() {
        val user = member()
        val written = story(user.second, "written", """{"schemaVersion":3,"version":0,"title":"제목","body":"8. 첫 😀\n99. 둘째\n• 항목","blocks":["numbered","numbered","bullet"],"marks":[],"images":[],"mentions":[]}""", "{}")
        val writtenText = "1. 첫 😀\n\n2. 둘째\n\n• 항목"
        assertEquals(writtenText, body(call(user.first, "/v1/stories/${written.first}"))["selection"]["text"].asText())
        body(highlight(user.first, highlightInput(written, 0, writtenText)))
        val leveled = story(user.second, "leveled", """{"facts":["사실 😀",""],"interpretation":["해석"]}""", "{}")
        body(highlight(user.first, highlightInput(leveled, 1, "사실 😀")))
        val preference = sql.queryForList("SELECT * FROM app.reading_preference WHERE user_id=?", user.second)
        for ((index, level) in listOf("elementary", "middle", "high", "adult").withIndex()) {
            sql.update("INSERT INTO app.level_content(revision_id,level,paragraphs,example,content_hash) VALUES(?,?,ARRAY['설명 😀','둘째'],?,decode(repeat('00',32),'hex'))", leveled.second, level, if (level == "adult") "" else "예시")
            val text = if (level == "adult") "설명 😀\n\n둘째" else "설명 😀\n\n둘째\n\n예시"
            val explanation = body(call(user.first, "/v1/stories/${leveled.first}/explanations/$level?revisionId=${leveled.second}"))
            assertEquals(text, explanation["selection"]["text"].asText())
            val result = body(highlight(user.first, highlightInput(leveled, index.toLong() + 2, text, representation = level)))
            assertEquals(explanation["contentVersion"], result["current"]["value"]["item"]["passage"]["contentVersion"])
        }
        assertEquals(preference, sql.queryForList("SELECT * FROM app.reading_preference WHERE user_id=?", user.second))
        error(highlight(user.first, highlightInput(story(user.second, "leveled", """{"facts":[],"interpretation":[]}""", "{}"), 6, "설명", representation = "adult")), 409, "PASSAGE_CHANGED")
    }

    /** 현재 revision과 Block만 새 저장을 제한하며 성공 replay는 개인 snapshot을 계속 확인한다. */
    @Test
    fun hSaveCurrentRevisionAccessAndReplay() {
        val user = member()
        val writer = member()
        val article = story(writer.second, visibility = "unlisted", memberOnly = true)
        val input = highlightInput(article, 0)
        body(highlight(user.first, input))
        val replacement = UUID.randomUUID()
        sql.update("INSERT INTO app.published_revision(id,story_id,revision_number,kind,title,payload,presentation,content_hash,reading_minutes) VALUES(?,?,2,'reference','새 제목','{\"blocks\":[{\"kind\":\"text\",\"text\":\"새 본문\",\"bold\":false,\"highlight\":null}]}','{\"bodyCoverage\":\"captured\"}',decode(repeat('00',32),'hex'),1)", replacement, article.first)
        sql.update("UPDATE app.story SET current_revision_id=? WHERE id=?", replacement, article.first)
        error(highlight(user.first, highlightInput(article, 1)), 409, "PASSAGE_CHANGED")
        error(highlight(user.first, highlightInput(article.first to story(writer.second).second, 1)), 409, "PASSAGE_CHANGED")
        body(block(user.first, writer.second, 0, true))
        error(highlight(user.first, highlightInput(article.first to replacement, 1, "새 본문")), 404, "RESOURCE_UNAVAILABLE")
        val replay = body(highlight(user.first, input))
        assertTrue(replay["replayed"].asBoolean())
        assertFalse(replay["current"]["value"]["item"]["canOpen"].asBoolean())
        error(highlight(user.first, highlightInput(UUID.randomUUID() to UUID.randomUUID(), 1)), 404, "RESOURCE_UNAVAILABLE")
    }

    /** 저장 요청은 신원 주입과 잘못된 타입·정수·Unicode를 정규화 없이 거절한다. */
    @Test
    fun hSaveStrictTransportAndIdentity() {
        val user = member()
        val input = highlightInput(story(user.second), 0)
        val path = "/v1/me/highlights"
        error(highlight(null, input), 401, "AUTH_REQUIRED")
        error(call(user.first, path, input, "POST", signed = "bad"), 401, "AUTH_INVALID")
        error(highlight(authUser(), input), 409, "ACCOUNT_NOT_INITIALIZED")
        for (kind in listOf("service", "anonymous")) assertTrue(call(user.first, path, input, "POST", signed = token(user.first, kind)).statusCode() in setOf(401, 403))
        for (field in listOf("operationId", "expectedCollectionVersion", "passage")) {
            val node = mapper.readTree(input) as com.fasterxml.jackson.databind.node.ObjectNode
            node.remove(field)
            error(highlight(user.first, node.toString()), 400, "VALIDATION_FAILED")
            node.putNull(field)
            error(highlight(user.first, node.toString()), 400, "VALIDATION_FAILED")
        }
        for (field in listOf("storyId", "contentVersion", "start", "end", "text")) {
            val node = mapper.readTree(input) as com.fasterxml.jackson.databind.node.ObjectNode
            val passage = node["passage"] as com.fasterxml.jackson.databind.node.ObjectNode
            passage.remove(field)
            error(highlight(user.first, node.toString()), 400, "VALIDATION_FAILED")
            passage.putNull(field)
            error(highlight(user.first, node.toString()), 400, "VALIDATION_FAILED")
        }
        for (bad in listOf(input.replace("\"start\":0", "\"start\":-1"), input.replace("\"end\":2", "\"end\":0"), input.replace("\"end\":2", "\"end\":1.5"), input.replace("\"end\":2", "\"end\":9007199254740992"), input.replace("본문", "\\uD800"), input.replace("본문", "\\u0000"), input.replace("본문", ""), input.replace("본문", "\\u00a0\\ufeff"), input.dropLast(1) + ",\"actor\":\"${user.second}\"}", input.dropLast(1) + ",\"expectedCollectionVersion\":0}")) error(highlight(user.first, bad), 400, "VALIDATION_FAILED")
        error(call(user.first, "$path?userId=${user.second}", input, "POST"), 400, "VALIDATION_FAILED")
        error(highlight(user.first, input.replace("본문", "x".repeat(65536))), 413, "PAYLOAD_TOO_LARGE")
        val request = HttpRequest.newBuilder(URI("http://127.0.0.1:$port$path")).header("Authorization", "Bearer ${token(user.first)}").header("Content-Type", "text/plain").POST(HttpRequest.BodyPublishers.ofString(input)).build()
        error(client.send(request, HttpResponse.BodyHandlers.ofString()), 415, "UNSUPPORTED_MEDIA_TYPE")
        assertEquals(0, count("app.highlight", "owner_id", user.second))
    }

    /** 저장 표식 실패는 최초 집합 생성과 강조 snapshot까지 함께 rollback한다. */
    @Test
    fun hSaveReceiptFailureAndHistoryIsolation() {
        val user = member()
        val input = highlightInput(story(user.second), 0)
        failReceipt { highlight(user.first, input) }
        assertEquals(0, count("app.highlight", "owner_id", user.second))
        assertEquals(0, count("app.library_user_state", "user_id", user.second))
        sql.update("INSERT INTO app.library_user_state(user_id,history_collection_version,history_clear_generation) VALUES(?,12,4)", user.second)
        body(highlight(user.first, input))
        val state = sql.queryForMap("SELECT * FROM app.library_user_state WHERE user_id=?", user.second)
        assertEquals(1L, state["highlight_collection_version"])
        assertEquals(12L, state["history_collection_version"])
        assertEquals(4L, state["history_clear_generation"])
    }

    /** 동일 범위와 operation 경쟁은 실제 actor 잠금 대기 후 중복 없이 한 승인에 수렴한다. */
    @Test
    fun hSaveConcurrentRangeOperationAndVersion() {
        for (mode in listOf("same", "payload", "version")) {
            val user = member()
            val article = story(user.second)
            val operation = UUID.randomUUID()
            val first = highlightInput(article, 0, operation = operation)
            val second = if (mode == "payload") highlightInput(article, 0, "본", operation = operation) else highlightInput(article, 0, operation = if (mode == "same") operation else UUID.randomUUID())
            val results = concurrent(user.second, listOf({ highlight(user.first, first) }, { highlight(user.first, second) }))
            assertEquals(if (mode == "same") listOf(200, 200) else listOf(200, 409), results.map { it.statusCode() }.sorted())
            if (mode != "same") error(results.first { it.statusCode() == 409 }, 409, if (mode == "payload") "OPERATION_CONFLICT" else "VERSION_CONFLICT")
            assertEquals(1, count("app.highlight", "owner_id", user.second))
            assertEquals(1, body(call(user.first, "/v1/me/highlights"))["version"].asInt())
        }
    }

    /** Block 선행 잠금 대기 뒤의 새 저장은 거절하며 반대 순서의 이미 확정된 snapshot은 보존한다. */
    @Test
    fun hSaveAndBlockRealLockOrder() {
        val user = member()
        val author = member()
        val input = highlightInput(story(author.second), 0)
        val results = ordered("block", "INSERT", "", { block(user.first, author.second, 0, true) }, { highlight(user.first, input) })
        body(results.first)
        error(results.second, 404, "RESOURCE_UNAVAILABLE")
        assertEquals(0, count("app.highlight", "owner_id", user.second))
        body(block(user.first, author.second, 1, false))
        val reversed = ordered("highlight", "INSERT", "", { highlight(user.first, input) }, { block(user.first, author.second, 2, true) })
        body(reversed.first)
        body(reversed.second)
        assertFalse(body(call(user.first, "/v1/me/highlights"))["items"][0]["canOpen"].asBoolean())
    }

    /** 집합 상한 직전 승인은 가능하고 상한의 새 저장은 거절하되 기존 성공 확인은 가능하다. */
    @Test
    fun hSaveVersionMaximumAndReplay() {
        val user = member()
        val article = story(user.second)
        val maximum = 9007199254740991L
        sql.update("INSERT INTO app.library_user_state(user_id,highlight_collection_version) VALUES(?,?)", user.second, maximum - 1)
        val input = highlightInput(article, maximum - 1)
        assertEquals(maximum, body(highlight(user.first, input))["appliedVersion"].asLong())
        error(highlight(user.first, highlightInput(article, maximum)), 409, "VERSION_EXHAUSTED")
        assertTrue(body(highlight(user.first, input))["replayed"].asBoolean())
    }

    /** 합성 구절 요청은 본문 표현을 명시하며 서버 표시 필드는 전송하지 않는다. */
    private fun highlightInput(article: Pair<UUID, UUID>, expected: Long, text: String = "본문", start: Long = 0, end: Long = start + text.length, representation: String = "body", operation: UUID = UUID.randomUUID()): String = mapper.writeValueAsString(mapOf("operationId" to operation, "expectedCollectionVersion" to expected, "passage" to mapOf("storyId" to article.first, "contentVersion" to "cv1:${article.second}:$representation", "start" to start, "end" to end, "text" to text)))

    /** 실제 저장 endpoint를 통과하며 직접 repository를 명령 대역으로 사용하지 않는다. */
    private fun highlight(subject: UUID?, input: String): HttpResponse<String> = call(subject, "/v1/me/highlights", input, "POST")

    /** 무행 강조 조회는 가상 집합 버전만 반환하고 다른 사용자 자료나 저장 행을 만들지 않는다. */
    @Test
    fun hQueryVirtualVersionAndIsolation() {
        val user = member()
        val other = member()
        fixtureHighlight(other.second, story(other.second))
        val receipts = count("app.command_receipt", "actor_id", user.second)
        val result = body(call(user.first, "/v1/me/highlights"))
        assertEquals(0, result["version"].asLong())
        assertEquals(0, result["total"].asInt())
        assertTrue(result["items"].isEmpty)
        assertTrue(result["nextCursor"].isNull)
        assertEquals(0, count("app.library_user_state", "user_id", user.second))
        assertEquals(receipts, count("app.command_receipt", "actor_id", user.second))
    }

    /** 개인 snapshot은 현재 제목과 차단에 지워지지 않고 원문 열기 가능 여부만 달라진다. */
    @Test
    fun hQuerySnapshotAndCurrentAccess() {
        val user = member()
        val author = member()
        val article = story(author.second, visibility = "unlisted", memberOnly = true)
        val id = fixtureHighlight(user.second, article)
        sql.update("UPDATE app.published_revision SET title='현재 제목' WHERE id=?", article.second)
        sql.update("UPDATE app.profile SET name='현재 이름',version=version+1 WHERE user_id=?", author.second)
        val initial = body(call(user.first, "/v1/me/highlights"))["items"][0]
        assertEquals(id.toString(), initial["id"].asText())
        assertEquals("저장 당시 제목", initial["title"].asText())
        assertEquals("저장 당시 작가", initial["authorName"].asText())
        assertEquals("본문", initial["passage"]["text"].asText())
        assertTrue(initial["canOpen"].asBoolean())
        body(block(user.first, author.second, 0, true))
        val blocked = body(call(user.first, "/v1/me/highlights"))["items"][0]
        assertFalse(blocked["canOpen"].asBoolean())
        assertEquals(initial["passage"], blocked["passage"])
        body(block(user.first, author.second, 1, false))
        assertTrue(body(call(user.first, "/v1/me/highlights"))["items"][0]["canOpen"].asBoolean())
    }

    /** 강조 페이지는 생성 역순과 동률 ID 순서 및 글별 필터에도 전체 집합 버전을 유지한다. */
    @Test
    fun hQueryOrderingFiltersAndCursor() {
        val user = member()
        val first = story(user.second)
        val second = story(user.second)
        val ids = listOf(fixtureHighlight(user.second, first), fixtureHighlight(user.second, second)).sortedBy { it.toString() }
        sql.update("UPDATE app.highlight SET created_at='2026-12-01T00:00:00Z' WHERE owner_id=?", user.second)
        sql.update("INSERT INTO app.library_user_state(user_id,highlight_collection_version) VALUES(?,7)", user.second)
        val page = body(call(user.first, "/v1/me/highlights?limit=1"))
        assertEquals(ids[0].toString(), page["items"][0]["id"].asText())
        assertEquals(7, page["version"].asInt())
        assertEquals(2, page["total"].asInt())
        val cursor = page["nextCursor"].asText()
        val end = body(call(user.first, "/v1/me/highlights?limit=1&cursor=$cursor"))
        assertEquals(ids[1].toString(), end["items"][0]["id"].asText())
        assertTrue(end["nextCursor"].isNull)
        assertEquals(page["snapshot"], end["snapshot"])
        val filtered = body(call(user.first, "/v1/me/highlights?storyId=${first.first}&contentVersion=cv1:${first.second}:body"))
        assertEquals(1, filtered["total"].asInt())
        assertEquals(7, filtered["version"].asInt())
        assertEquals(0, body(call(user.first, "/v1/me/highlights?storyId=${first.first}&contentVersion=unknown"))["total"].asInt())
        for (query in listOf("limit=2&cursor=$cursor", "storyId=${first.first}&limit=1&cursor=$cursor", "limit=1&cursor=${cursor}x")) {
            error(call(user.first, "/v1/me/highlights?$query"), 400, "INVALID_CURSOR")
        }
        error(call(member().first, "/v1/me/highlights?limit=1&cursor=$cursor"), 400, "INVALID_CURSOR")
        sql.update("UPDATE app.library_user_state SET highlight_collection_version=8 WHERE user_id=?", user.second)
        error(call(user.first, "/v1/me/highlights?limit=1&cursor=$cursor"), 409, "COLLECTION_CHANGED")
    }

    /** 현재 열기 권한 변경은 개인 구절을 보존하면서 과거 페이지 혼합을 차단한다. */
    @Test
    fun hQueryBlockInvalidatesCursor() {
        val user = member()
        val author = member()
        repeat(2) { fixtureHighlight(user.second, story(author.second)) }
        val cursor = body(call(user.first, "/v1/me/highlights?limit=1"))["nextCursor"].asText()
        body(block(user.first, author.second, 0, true))
        error(call(user.first, "/v1/me/highlights?limit=1&cursor=$cursor"), 409, "COLLECTION_CHANGED")
        assertEquals(2, body(call(user.first, "/v1/me/highlights"))["total"].asInt())
    }

    /** 조회의 인증과 엄격한 필터 입력은 정상 빈 집합과 구분한다. */
    @Test
    fun hQueryRejectsInvalidIdentityAndInput() {
        val user = member()
        val path = "/v1/me/highlights"
        error(call(null, path), 401, "AUTH_REQUIRED")
        error(call(user.first, path, signed = "bad"), 401, "AUTH_INVALID")
        error(call(authUser(), path), 409, "ACCOUNT_NOT_INITIALIZED")
        for (query in listOf("actor=${user.second}", "storyId=bad", "storyId=null", "storyId=", "contentVersion=body", "limit=0", "limit=101", "limit=1&limit=2", "cursor=", "contentVersion=")) {
            error(call(user.first, "$path?$query"), 400, "VALIDATION_FAILED")
        }
        error(call(user.first, path, "{}", "GET"), 400, "VALIDATION_FAILED")
    }

    /** 강조와 집합 및 개인 필터의 DB 장애는 빈 성공이나 열기 허용으로 바꾸지 않는다. */
    @Test
    fun hQueryFailsClosedForDatabaseErrors() {
        val user = member()
        fixtureHighlight(user.second, story(user.second))
        for (table in listOf("highlight", "library_user_state", "block", "story")) {
            try {
                admin("REVOKE SELECT ON app.$table FROM foundation_runtime")
                error(call(user.first, "/v1/me/highlights"), 503, if (table == "block") "FILTER_UNAVAILABLE" else "WRITE_RETRY_REQUIRED")
            } finally {
                admin("GRANT SELECT ON app.$table TO foundation_runtime")
            }
        }
    }

    /** 아직 쓰기 API를 사용하지 않는 조회 단위에만 합성 개인 snapshot을 준비한다. */
    private fun fixtureHighlight(actor: UUID, article: Pair<UUID, UUID>): UUID {
        val id = UUID.randomUUID()
        sql.update("INSERT INTO app.highlight(id,owner_id,story_id,revision_id,representation,start_utf16,end_utf16,quote,title_snapshot,author_name_snapshot) VALUES(?,?,?,?,'body',0,2,'본문','저장 당시 제목','저장 당시 작가')", id, actor, article.first, article.second)
        return id
    }

    /** 타인 저장의 집계 변경도 페이지를 무효화하며 본인 관계 버전과 Block의 표시 범위를 보존한다. */
    @Test
    fun rSavedOtherSaverChangesCountAndSnapshot() {
        val saver = member()
        val other = member()
        val owner = member()
        val lists = (1..2).map { fixtureList(owner.second).also { body(save(saver.first, it, 0, true)) } }
        val before = sql.queryForList("SELECT * FROM app.saved_list WHERE saver_id=? ORDER BY list_id", saver.second)
        val cursor = body(call(saver.first, "/v1/me/saved-lists?limit=1"))["nextCursor"].asText()
        body(save(other.first, lists[0], 0, true))
        error(call(saver.first, "/v1/me/saved-lists?limit=1&cursor=$cursor"), 409, "COLLECTION_CHANGED")
        val detail = body(call(saver.first, "/v1/lists/${lists[0]}"))
        assertEquals(2, detail["saveCount"].asInt())
        assertEquals(1, detail["savedVersion"].asInt())
        body(block(other.first, owner.second, 0, true))
        assertEquals(0, body(call(other.first, "/v1/me/saved-lists"))["total"].asInt())
        assertEquals(2, body(call(saver.first, "/v1/lists/${lists[0]}"))["saveCount"].asInt())
        val next = body(call(saver.first, "/v1/me/saved-lists?limit=1"))["nextCursor"].asText()
        body(save(other.first, lists[0], 1, false))
        error(call(saver.first, "/v1/me/saved-lists?limit=1&cursor=$next"), 409, "COLLECTION_CHANGED")
        assertEquals(1, body(call(saver.first, "/v1/lists/${lists[0]}"))["saveCount"].asInt())
        assertEquals(before, sql.queryForList("SELECT * FROM app.saved_list WHERE saver_id=? ORDER BY list_id", saver.second))
    }

    /** 새 공개 세대에 다시 저장한 뒤 옛 저장과 해제의 replay는 최신 의도를 되돌리지 않는다. */
    @Test
    fun rSavedOldUnsaveReplayAfterNewEpochSave() {
        val saver = member()
        val owner = member()
        val list = fixtureList(owner.second)
        val oldSave = UUID.randomUUID()
        val oldUnsave = UUID.randomUUID()
        body(save(saver.first, list, 0, true, operation = oldSave))
        body(save(saver.first, list, 1, false, operation = oldUnsave))
        body(visibility(owner.first, list, 1, "private"))
        body(visibility(owner.first, list, 2, "public"))
        body(save(saver.first, list, 2, true, epoch = 2))
        val before = sql.queryForList("SELECT * FROM app.saved_list WHERE saver_id=?", saver.second)
        val receipts = count("app.command_receipt", "actor_id", saver.second)
        val unsave = body(save(saver.first, list, 1, false, operation = oldUnsave))
        val saved = body(save(saver.first, list, 0, true, operation = oldSave))
        assertEquals(2, unsave["appliedVersion"].asInt())
        assertEquals(1, saved["appliedVersion"].asInt())
        for (result in listOf(unsave, saved)) {
            assertTrue(result["replayed"].asBoolean())
            assertEquals(3, result["current"]["value"]["version"].asInt())
            assertEquals(2, result["current"]["value"]["publicEpoch"].asInt())
            assertTrue(result["current"]["value"]["saved"].asBoolean())
        }
        error(save(saver.first, list, 0, true, epoch = 2, operation = oldSave), 409, "OPERATION_CONFLICT")
        assertEquals(before, sql.queryForList("SELECT * FROM app.saved_list WHERE saver_id=?", saver.second))
        assertEquals(receipts, count("app.command_receipt", "actor_id", saver.second))
        assertEquals(1, body(call(saver.first, "/v1/me/saved-lists"))["total"].asInt())
    }

    /** 지연 제약의 commit 실패도 저장과 receipt를 함께 취소하고 같은 명령의 안전한 재시도를 허용한다. */
    @Test
    fun rSavedDeferredCommitFailureRollsBackAndRetries() {
        for (initial in listOf(true, false)) {
            val saver = member()
            val list = fixtureList(member().second)
            if (!initial) body(save(saver.first, list, 0, true))
            val expected = if (initial) 0L else 1L
            val operation = UUID.randomUUID()
            val before = sql.queryForList("SELECT * FROM app.saved_list WHERE saver_id=?", saver.second)
            val original = sql.queryForList("SELECT * FROM app.story_list WHERE id=?", list)
            val receipts = count("app.command_receipt", "actor_id", saver.second)
            admin("CREATE FUNCTION app.saved_commit_reject() RETURNS trigger LANGUAGE plpgsql AS 'BEGIN RAISE EXCEPTION USING ERRCODE=''23514'', MESSAGE=''synthetic deferred failure''; END'; CREATE CONSTRAINT TRIGGER saved_commit_reject AFTER INSERT ON app.command_receipt DEFERRABLE INITIALLY DEFERRED FOR EACH ROW WHEN (NEW.command_kind='library.saved.set') EXECUTE FUNCTION app.saved_commit_reject()")
            try {
                assertTrue(sql.queryForObject("SELECT tgdeferrable AND tginitdeferred FROM pg_trigger WHERE tgname='saved_commit_reject'", Boolean::class.java)!!)
                error(save(saver.first, list, expected, initial, operation = operation), 500, "INTERNAL_ERROR")
            } finally {
                admin("DROP TRIGGER saved_commit_reject ON app.command_receipt; DROP FUNCTION app.saved_commit_reject()")
            }
            assertEquals(before, sql.queryForList("SELECT * FROM app.saved_list WHERE saver_id=?", saver.second))
            assertEquals(receipts, count("app.command_receipt", "actor_id", saver.second))
            val recovered = body(save(saver.first, list, expected, initial, operation = operation))
            assertFalse(recovered["replayed"].asBoolean())
            assertEquals(expected + 1, recovered["appliedVersion"].asLong())
            assertTrue(sql.queryForObject("SELECT s.updated_at=r.completed_at AND (NOT s.active OR s.saved_at=r.completed_at) FROM app.saved_list s JOIN app.command_receipt r ON r.actor_id=s.saver_id AND r.target_id=s.list_id WHERE s.saver_id=? AND r.command_kind='library.saved.set' AND r.operation_id=?", Boolean::class.java, saver.second, operation)!!)
            assertTrue(body(save(saver.first, list, expected, initial, operation = operation))["replayed"].asBoolean())
            assertEquals(original, sql.queryForList("SELECT * FROM app.story_list WHERE id=?", list))
        }
    }

    /** 실제 글 숨김은 저장 목록·공개 항목·메모를 숨기지 않고 목록 해제도 숨김 원본을 지우지 않는다. */
    @Test
    fun rSavedListAndHiddenStoryRemainIndependent() {
        val saver = member()
        val owner = member()
        val list = fixtureList(owner.second)
        val item = story(owner.second).first
        fixtureItem(list, item, 0, "공개 목록 메모")
        body(save(saver.first, list, 0, true))
        val before = body(call(saver.first, "/v1/me/saved-lists"))
        val scope = scope(saver.first)
        val hide = UUID.randomUUID()
        body(call(saver.first, "/v1/me/hidden-stories/$item", """{"operationId":"$hide","expectedVersion":0,"hidden":true,"scopeId":"$scope"}"""))
        assertEquals(before, body(call(saver.first, "/v1/me/saved-lists")))
        val items = body(call(saver.first, "/v1/lists/$list/items"))["items"]
        assertEquals(1, items.size())
        assertEquals("공개 목록 메모", items[0]["note"].asText())
        assertEquals(item.toString(), items[0]["story"]["id"].asText())
        assertFalse(items[0]["story"]["bookmarked"].asBoolean())
        val hidden = body(call(saver.first, "/v1/me/moderation-preferences?kind=hiddenStories&targetKind=story&targetIds=$item"))
        assertTrue(hidden["items"][0]["active"].asBoolean())
        body(save(saver.first, list, 1, false))
        assertEquals(hidden, body(call(saver.first, "/v1/me/moderation-preferences?kind=hiddenStories&targetKind=story&targetIds=$item")))
        body(save(saver.first, list, 2, true))
        assertEquals(hidden, body(call(saver.first, "/v1/me/moderation-preferences?kind=hiddenStories&targetKind=story&targetIds=$item")))
        assertEquals(1, body(call(saver.first, "/v1/me/saved-lists"))["items"][0]["itemCount"].asInt())
    }

    /** 실제 저장·같은 값 승인·해제·재저장은 관계 버전만 진행하며 원본 목록과 글 소속을 보존한다. */
    @Test
    fun savedCommandLifecycleAndReceiptRecovery() {
        val saver = member()
        val owner = member()
        val list = fixtureList(owner.second)
        val item = story(owner.second).first
        fixtureItem(list, item, 0, "원본 메모")
        val original = sql.queryForList("SELECT * FROM app.story_list WHERE id=?", list)
        val operation = UUID.randomUUID()
        save(saver.first, list, 0, true, operation = operation)
        val stored = sql.queryForMap("SELECT * FROM app.saved_list WHERE saver_id=? AND list_id=?", saver.second, list)
        val replay = body(save(saver.first, list, 0, true, operation = operation))
        assertTrue(replay["replayed"].asBoolean())
        assertEquals(1, replay["appliedVersion"].asInt())
        assertEquals(2, body(save(saver.first, list, 1, true))["appliedVersion"].asInt())
        val same = sql.queryForMap("SELECT * FROM app.saved_list WHERE saver_id=? AND list_id=?", saver.second, list)
        assertEquals(stored["saved_at"], same["saved_at"])
        assertEquals(stored["updated_at"], same["updated_at"])
        assertEquals(1, body(call(saver.first, "/v1/lists/$list"))["saveCount"].asInt())
        assertEquals(1, body(call(saver.first, "/v1/me/saved-lists"))["total"].asInt())
        assertFalse(body(call(saver.first, "/v1/me/story-memberships/query", """{"storyIds":["$item"]}""", "POST"))["items"][0]["bookmarked"].asBoolean())
        val removed = body(save(saver.first, list, 2, false))
        assertFalse(removed["current"]["value"]["saved"].asBoolean())
        assertEquals(3, removed["appliedVersion"].asInt())
        val old = body(save(saver.first, list, 0, true, operation = operation))
        assertEquals(1, old["appliedVersion"].asInt())
        assertEquals(3, old["current"]["value"]["version"].asInt())
        assertFalse(old["current"]["value"]["saved"].asBoolean())
        val inactive = sql.queryForMap("SELECT * FROM app.saved_list WHERE saver_id=? AND list_id=?", saver.second, list)
        assertEquals(null, inactive["saved_at"])
        assertEquals(null, inactive["saved_public_epoch"])
        body(save(saver.first, list, 3, false))
        assertEquals(inactive["updated_at"], sql.queryForMap("SELECT * FROM app.saved_list WHERE saver_id=? AND list_id=?", saver.second, list)["updated_at"])
        assertTrue(body(save(saver.first, list, 4, true))["current"]["value"]["saved"].asBoolean())
        assertEquals(original, sql.queryForList("SELECT * FROM app.story_list WHERE id=?", list))
        assertEquals("원본 메모", sql.queryForObject("SELECT note FROM app.list_item WHERE list_id=?", String::class.java, list))
        assertEquals(0, count("app.list_item", "list_id", UUID.fromString(body(call(saver.first, "/v1/me/lists"))["items"][0]["id"].asText())))
    }

    /** 공개 세대가 끝나면 옛 active 행은 남아도 재공개만으로 살아나지 않고 새 저장만 새 시각을 갖는다. */
    @Test
    fun savedCommandRequiresNewEpochAfterRepublication() {
        val saver = member()
        val owner = member()
        val list = fixtureList(owner.second)
        val operation = UUID.randomUUID()
        body(save(saver.first, list, 0, true, operation = operation))
        sql.update("UPDATE app.saved_list SET saved_at='2026-12-01T00:00:00Z',updated_at='2026-12-01T00:00:00Z' WHERE saver_id=? AND list_id=?", saver.second, list)
        body(visibility(owner.first, list, 1, "private"))
        val revoked = body(save(saver.first, list, 0, true, operation = operation))
        assertEquals("unavailable", revoked["current"]["status"].asText())
        assertFalse(revoked["current"].has("value"))
        body(visibility(owner.first, list, 2, "public"))
        val detail = body(call(saver.first, "/v1/lists/$list"))
        assertFalse(detail["saved"].asBoolean())
        assertEquals(1, detail["savedVersion"].asInt())
        assertEquals(0, detail["saveCount"].asInt())
        error(save(saver.first, list, 1, true), 409, "PUBLIC_SCOPE_CHANGED")
        error(save(saver.first, list, 0, true, 2), 409, "VERSION_CONFLICT")
        val refreshed = body(save(saver.first, list, 1, true, 2))
        assertEquals(2, refreshed["current"]["value"]["publicEpoch"].asInt())
        assertEquals(2, refreshed["appliedVersion"].asInt())
        assertTrue(sql.queryForObject("SELECT saved_at>'2026-12-01T00:00:00Z' FROM app.saved_list WHERE saver_id=? AND list_id=?", Boolean::class.java, saver.second, list)!!)
        assertEquals(1, body(call(saver.first, "/v1/me/saved-lists"))["total"].asInt())
    }

    /** 비공개·삭제·차단 이후 본인 참조 해제는 허용하지만 현재 세대와 목록 원문은 노출하지 않는다. */
    @Test
    fun savedCommandUnsaveAfterAccessWithdrawal() {
        for (mode in listOf("private", "deleted", "blocked")) {
            val saver = member()
            val owner = member()
            val list = fixtureList(owner.second)
            val operation = UUID.randomUUID()
            body(save(saver.first, list, 0, true, operation = operation))
            when (mode) {
                "private" -> body(visibility(owner.first, list, 1, "private"))
                "deleted" -> body(deleteList(owner.first, list, 1))
                else -> body(block(saver.first, owner.second, 0, true))
            }
            error(save(saver.first, list, 1, true), 404, "RESOURCE_UNAVAILABLE")
            val undo = UUID.randomUUID()
            val result = body(save(saver.first, list, 1, false, operation = undo))
            assertFalse(result["current"]["value"]["saved"].asBoolean())
            assertTrue(result["current"]["value"]["publicEpoch"].isNull)
            assertEquals(2, result["appliedVersion"].asInt())
            for ((op, expected, value) in listOf(Triple(operation, 0L, true), Triple(undo, 1L, false))) {
                val replay = body(save(saver.first, list, expected, value, operation = op))
                assertTrue(replay["replayed"].asBoolean())
                assertEquals("unavailable", replay["current"]["status"].asText())
                assertFalse(replay["current"].has("value"))
            }
            assertEquals(0, body(call(saver.first, "/v1/me/saved-lists"))["total"].asInt())
            assertEquals(2, sql.queryForObject("SELECT version FROM app.saved_list WHERE saver_id=? AND list_id=?", Int::class.java, saver.second, list))
        }
    }

    /** 차단은 저장 원본을 보존하며 해제 뒤 현재 세대의 저장만 다시 표시한다. */
    @Test
    fun savedCommandBlockAndMuteHaveDifferentEffects() {
        val saver = member()
        val owner = member()
        val list = fixtureList(owner.second)
        body(call(saver.first, "/v1/me/mutes/writer/${owner.second}", """{"operationId":"${UUID.randomUUID()}","expectedVersion":0,"muted":true}"""))
        body(save(saver.first, list, 0, true))
        val before = sql.queryForList("SELECT * FROM app.saved_list WHERE saver_id=?", saver.second)
        body(block(saver.first, owner.second, 0, true))
        assertEquals(0, body(call(saver.first, "/v1/me/saved-lists"))["total"].asInt())
        body(block(saver.first, owner.second, 1, false))
        assertEquals(1, body(call(saver.first, "/v1/me/saved-lists"))["total"].asInt())
        assertEquals(before, sql.queryForList("SELECT * FROM app.saved_list WHERE saver_id=?", saver.second))
    }

    /** 자기 목록과 Reading 보호를 유지하고 Publication 목록의 저장은 관리권을 부여하지 않는다. */
    @Test
    fun savedCommandOwnershipPublicationAndZeroMarkers() {
        val saver = member()
        val owner = member()
        error(save(saver.first, fixtureList(saver.second), 0, true), 403, "FORBIDDEN")
        val reading = UUID.fromString(body(call(owner.first, "/v1/me/lists"))["items"][0]["id"].asText())
        error(save(saver.first, reading, 0, true), 404, "RESOURCE_UNAVAILABLE")
        error(save(saver.first, reading, 0, false), 404, "RESOURCE_UNAVAILABLE")
        error(save(saver.first, UUID.randomUUID(), 0, false), 404, "RESOURCE_UNAVAILABLE")
        val publication = UUID.randomUUID()
        val list = UUID.randomUUID()
        sql.update("INSERT INTO app.publication(id,name,handle) VALUES(?,'출판물',?)", publication, "publication-$publication")
        sql.update("INSERT INTO app.story_list(id,owner_publication_id,kind,name,name_key,description,visibility) VALUES(?,?,'custom','출판물 목록','출판물 목록','','public')", list, publication)
        assertEquals(1, body(save(saver.first, list, 0, false))["appliedVersion"].asInt())
        body(save(saver.first, list, 1, true))
        val value = body(call(saver.first, "/v1/me/saved-lists"))["items"][0]
        assertFalse(value["canManage"].asBoolean())
        assertEquals("publication", value["owner"]["kind"].asText())
        assertEquals(2, value["savedVersion"].asInt())
    }

    /** 동일 명령은 대상과 정규 입력에 결속하며 다른 계정·명령 종류에는 독립적으로 사용할 수 있다. */
    @Test
    fun savedCommandOperationAndAccountIsolation() {
        val saver = member()
        val other = member()
        val owner = member()
        val list = fixtureList(owner.second)
        val operation = UUID.randomUUID()
        body(save(saver.first, list, 0, true, operation = operation))
        error(save(saver.first, list, 0, false, operation = operation), 409, "OPERATION_CONFLICT")
        error(save(saver.first, fixtureList(owner.second), 0, true, operation = operation), 409, "OPERATION_CONFLICT")
        assertFalse(body(save(other.first, list, 0, true, operation = operation))["replayed"].asBoolean())
        body(call(saver.first, "/v1/me/lists", """{"operationId":"$operation","name":"독립 명령"}""", "POST"))
        assertEquals(2, body(call(saver.first, "/v1/lists/$list"))["saveCount"].asInt())
        body(save(saver.first, list, 1, false))
        assertTrue(body(call(other.first, "/v1/lists/$list"))["saved"].asBoolean())
        assertEquals(1, body(call(other.first, "/v1/lists/$list"))["saveCount"].asInt())
    }

    /** 버전 상한에서도 과거 성공은 확인하며 실패한 receipt는 관계 변경을 함께 되돌린다. */
    @Test
    fun savedCommandVersionCeilingAndAtomicRollback() {
        val saver = member()
        val list = fixtureList(member().second)
        val operation = UUID.randomUUID()
        failReceipt { save(saver.first, list, 0, true, operation = operation) }
        assertEquals(0, count("app.saved_list", "saver_id", saver.second))
        body(save(saver.first, list, 0, true, operation = operation))
        val before = sql.queryForList("SELECT * FROM app.saved_list WHERE saver_id=?", saver.second)
        val receipts = count("app.command_receipt", "actor_id", saver.second)
        failReceipt { save(saver.first, list, 1, false) }
        assertEquals(before, sql.queryForList("SELECT * FROM app.saved_list WHERE saver_id=?", saver.second))
        assertEquals(receipts, count("app.command_receipt", "actor_id", saver.second))
        val maximum = 9007199254740991L
        sql.update("UPDATE app.saved_list SET version=? WHERE saver_id=? AND list_id=?", maximum - 1, saver.second, list)
        val last = UUID.randomUUID()
        assertEquals(maximum, body(save(saver.first, list, maximum - 1, false, operation = last))["appliedVersion"].asLong())
        error(save(saver.first, list, maximum, true), 409, "VERSION_EXHAUSTED")
        assertTrue(body(save(saver.first, list, maximum - 1, false, operation = last))["replayed"].asBoolean())
        assertEquals(maximum, body(save(saver.first, list, 0, true, operation = operation))["current"]["value"]["version"].asLong())
    }

    /** 저장 요청은 null·생략·타입·권한 필드·공개 세대의 조건부 필수를 엄격하게 구분한다. */
    @Test
    fun savedCommandStrictInputAndAuthentication() {
        val saver = member()
        val list = fixtureList(member().second)
        val path = "/v1/me/saved-lists/$list"
        val base = linkedMapOf<String, Any?>("operationId" to UUID.randomUUID().toString(), "expectedVersion" to 0, "saved" to true, "expectedPublicEpoch" to 1)
        val inputs = mutableListOf<Map<String, Any?>>()
        for (key in base.keys) {
            inputs.add(base - key)
            inputs.add(base + (key to null))
        }
        for (key in listOf("actor", "owner", "userId", "role", "sessionId")) inputs.add(base + (key to "injected"))
        for (bad in listOf(-1, 1.5, 9007199254740992L, "0", "", true)) inputs.add(base + ("expectedVersion" to bad))
        for (bad in listOf(0, -1, 1.5, 9007199254740992L, "1")) inputs.add(base + ("expectedPublicEpoch" to bad))
        for (bad in listOf("true", 1, "", "null")) inputs.add(base + ("saved" to bad))
        for (bad in listOf("", "null", "bad", 1)) inputs.add(base + ("operationId" to bad))
        inputs.add(base + ("saved" to false))
        inputs.forEach { error(call(saver.first, path, mapper.writeValueAsString(it)), 400, "VALIDATION_FAILED") }
        val valid = mapper.writeValueAsString(base)
        error(call(saver.first, path, valid.dropLast(1) + ",\"saved\":true}"), 400, "VALIDATION_FAILED")
        error(call(saver.first, "$path?actor=${saver.second}", valid), 400, "VALIDATION_FAILED")
        error(call(saver.first, "$path?limit=1&limit=1", valid), 400, "VALIDATION_FAILED")
        error(call(null, path, valid), 401, "AUTH_REQUIRED")
        assertEquals(401, call(saver.first, path, valid, signed = "invalid").statusCode())
        assertEquals(409, call(authUser(), path, valid).statusCode())
        for (kind in listOf("service", "anonymous")) assertTrue(call(saver.first, path, valid, signed = token(saver.first, kind)).statusCode() in setOf(401, 403))
        error(call(saver.first, "/v1/me/saved-lists/not-uuid", valid), 400, "VALIDATION_FAILED")
        assertEquals(0, count("app.saved_list", "saver_id", saver.second))
        body(call(saver.first, path, valid))
    }

    /** 개인 필터의 실패는 저장이나 공개 결과의 성공으로 낮추지 않으며 승인 원본을 보존한다. */
    @Test
    fun savedCommandFilterFailureIsClosed() {
        val saver = member()
        val list = fixtureList(member().second)
        try {
            admin("REVOKE SELECT ON app.block FROM foundation_runtime")
            error(save(saver.first, list, 0, true), 503, "FILTER_UNAVAILABLE")
        } finally {
            admin("GRANT SELECT ON app.block TO foundation_runtime")
        }
        assertEquals(0, count("app.saved_list", "saver_id", saver.second))
        body(save(saver.first, list, 0, true))
    }

    /** 최초 저장 경합은 하나의 관계를 만들고 동일 명령과 서로 다른 본문·CAS 충돌을 구분한다. */
    @Test
    fun savedConcurrentFirstCommandsAndConflictingIntent() {
        for (mode in listOf("same", "payload", "version", "unsave")) {
            val saver = member()
            val list = fixtureList(member().second)
            val operation = UUID.randomUUID()
            val expected = if (mode == "unsave") {
                body(save(saver.first, list, 0, true))
                1L
            } else {
                0L
            }
            val results = concurrent(saver.second, listOf({ save(saver.first, list, expected, true, operation = operation) }, { save(saver.first, list, expected, mode !in setOf("payload", "unsave"), operation = if (mode in setOf("version", "unsave")) UUID.randomUUID() else operation) }))
            assertEquals(if (mode == "same") listOf(200, 200) else listOf(200, 409), results.map { it.statusCode() }.sorted())
            if (mode == "same") {
                assertEquals(listOf(false, true), results.map { body(it)["replayed"].asBoolean() }.sorted())
            } else {
                error(results.first { it.statusCode() == 409 }, 409, if (mode == "payload") "OPERATION_CONFLICT" else "VERSION_CONFLICT")
            }
            val state = sql.queryForMap("SELECT * FROM app.saved_list WHERE saver_id=? AND list_id=?", saver.second, list)
            assertEquals(expected + 1, (state["version"] as Number).toLong())
            assertEquals(mapper.readTree(results.first { it.statusCode() == 200 }.body())["current"]["value"]["saved"].asBoolean(), state["active"])
            assertEquals(1, count("app.saved_list", "saver_id", saver.second))
        }
    }

    /** 서로 다른 저장자는 같은 목록 잠금에서 겹쳐 대기하고 각 관계와 집계를 정확히 확정한다. */
    @Test
    fun savedConcurrentMultipleActorsAndOwnerLockIndependence() {
        val owner = member()
        val list = fixtureList(owner.second)
        val savers = (1..3).map { member() }
        val pool = Executors.newFixedThreadPool(3)
        val ready = java.util.concurrent.CountDownLatch(3)
        val start = java.util.concurrent.CountDownLatch(1)
        try {
            db.admin().use { guard ->
                guard.autoCommit = false
                guard.prepareStatement("SELECT id FROM app.story_list WHERE id=? FOR NO KEY UPDATE").use {
                    it.setObject(1, list)
                    it.executeQuery().close()
                }
                val futures = savers.map { saver ->
                    pool.submit<HttpResponse<String>> {
                        ready.countDown()
                        check(start.await(5, TimeUnit.SECONDS))
                        save(saver.first, list, 0, true)
                    }
                }
                try {
                    assertTrue(ready.await(5, TimeUnit.SECONDS))
                    start.countDown()
                    awaitLocks(guard, 3)
                    assertTrue(futures.none { it.isDone })
                    guard.commit()
                    futures.forEach { body(it.get(15, TimeUnit.SECONDS)) }
                } finally {
                    guard.rollback()
                    start.countDown()
                }
            }
            assertEquals(3, body(call(owner.first, "/v1/lists/$list"))["saveCount"].asInt())
            assertEquals(3, count("app.saved_list", "list_id", list))
            db.admin().use { guard ->
                guard.autoCommit = false
                guard.prepareStatement("SELECT id FROM app.app_user WHERE id=? FOR NO KEY UPDATE").use {
                    it.setObject(1, owner.second)
                    it.executeQuery().close()
                }
                try {
                    body(pool.submit<HttpResponse<String>> { save(savers[0].first, list, 1, false) }.get(1, TimeUnit.SECONDS))
                } finally {
                    guard.rollback()
                }
            }
            assertEquals(2, body(call(owner.first, "/v1/lists/$list"))["saveCount"].asInt())
        } finally {
            pool.shutdownNow()
            assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS))
        }
    }

    /** 공개 철회·재공개와 저장의 실제 잠금 순서를 확인하고 옛 epoch를 재활성화하지 않는다. */
    @Test
    fun savedRacesVisibilityInBothCommitOrders() {
        for (mode in listOf("privateFirst", "saveFirst", "publicFirst")) {
            val saver = member()
            val owner = member()
            val list = fixtureList(owner.second)
            val result = when (mode) {
                "privateFirst" -> ordered("story_list", "UPDATE", "WHEN (NEW.visibility='private')", { visibility(owner.first, list, 1, "private") }, { save(saver.first, list, 0, true) })
                "saveFirst" -> ordered("saved_list", "INSERT", "", { save(saver.first, list, 0, true) }, { visibility(owner.first, list, 1, "private") })
                else -> {
                    body(visibility(owner.first, list, 1, "private"))
                    ordered("story_list", "UPDATE", "WHEN (NEW.visibility='public')", { visibility(owner.first, list, 2, "public") }, { save(saver.first, list, 0, true) })
                }
            }
            body(result.first)
            when (mode) {
                "saveFirst" -> body(result.second)
                "privateFirst" -> error(result.second, 404, "RESOURCE_UNAVAILABLE")
                else -> error(result.second, 409, "PUBLIC_SCOPE_CHANGED")
            }
            assertEquals(if (mode == "saveFirst") 1 else 0, count("app.saved_list", "saver_id", saver.second))
            assertEquals(0, body(call(saver.first, "/v1/me/saved-lists"))["total"].asInt())
        }
    }

    /** 삭제와 저장·해제는 목록 잠금에서 직렬화하고 삭제 뒤 본인 해제만 허용한다. */
    @Test
    fun savedRacesDeleteInBothCommitOrders() {
        for (mode in listOf("save", "unsave", "saveFirst")) {
            val saver = member()
            val owner = member()
            val list = fixtureList(owner.second)
            if (mode == "unsave") body(save(saver.first, list, 0, true))
            val result = if (mode == "saveFirst") ordered("saved_list", "INSERT", "", { save(saver.first, list, 0, true) }, { deleteList(owner.first, list, 1) }) else ordered("story_list", "UPDATE", "WHEN (NEW.deleted_at IS NOT NULL)", { deleteList(owner.first, list, 1) }, { save(saver.first, list, if (mode == "unsave") 1 else 0, mode != "unsave") })
            body(result.first)
            if (mode == "save") {
                error(result.second, 404, "RESOURCE_UNAVAILABLE")
            } else {
                val resultBody = body(result.second)
                if (mode == "unsave") assertTrue(resultBody["current"]["value"]["publicEpoch"].isNull)
            }
            assertEquals(0, body(call(saver.first, "/v1/me/saved-lists"))["total"].asInt())
            assertEquals(if (mode == "save") 0 else 1, count("app.saved_list", "saver_id", saver.second))
        }
    }

    /** Block 선행이면 대기한 저장을 거절하고 저장 선행이면 관계를 남긴 채 표시만 제외한다. */
    @Test
    fun savedRacesBlockInBothCommitOrders() {
        for (blockFirst in listOf(true, false)) {
            val saver = member()
            val owner = member()
            val list = fixtureList(owner.second)
            val results = if (blockFirst) ordered("block", "INSERT", "", { block(saver.first, owner.second, 0, true) }, { save(saver.first, list, 0, true) }) else ordered("saved_list", "INSERT", "", { save(saver.first, list, 0, true) }, { block(saver.first, owner.second, 0, true) })
            body(results.first)
            if (blockFirst) error(results.second, 404, "RESOURCE_UNAVAILABLE") else body(results.second)
            assertEquals(if (blockFirst) 0 else 1, count("app.saved_list", "saver_id", saver.second))
            assertEquals(0, body(call(saver.first, "/v1/me/saved-lists"))["total"].asInt())
        }
    }

    /** 저장·철회·삭제·차단·표시 변경 뒤 후속 페이지는 과거 snapshot을 섞지 않는다. */
    @Test
    fun savedPagesInvalidateAfterProductCommands() {
        for (mode in listOf("save", "unsave", "private", "delete", "block", "name")) {
            val saver = member()
            val owner = member()
            val lists = (1..2).map { fixtureList(owner.second).also { body(save(saver.first, it, 0, true)) } }
            val cursor = body(call(saver.first, "/v1/me/saved-lists?limit=1"))["nextCursor"].asText()
            when (mode) {
                "save" -> body(save(saver.first, fixtureList(owner.second), 0, true))
                "unsave" -> body(save(saver.first, lists[0], 1, false))
                "private" -> body(visibility(owner.first, lists[0], 1, "private"))
                "delete" -> body(deleteList(owner.first, lists[0], 1))
                "block" -> body(block(saver.first, owner.second, 0, true))
                else -> body(call(owner.first, "/v1/lists/${lists[0]}", """{"operationId":"${UUID.randomUUID()}","expectedVersion":1,"name":"새 제목"}""", "PATCH"))
            }
            error(call(saver.first, "/v1/me/saved-lists?limit=1&cursor=$cursor"), 409, "COLLECTION_CHANGED")
        }
    }

    /** 조회와 해제를 겹쳐 실행해 첫 snapshot은 일관된 과거 상태이고 다음 요청은 변경을 감지한다. */
    @Test
    fun savedReadOverlapsUnsaveCommit() {
        val saver = member()
        val owner = member()
        val lists = (1..2).map { fixtureList(owner.second).also { body(save(saver.first, it, 0, true)) } }
        val pool = Executors.newSingleThreadExecutor()
        try {
            db.admin().use { guard ->
                guard.autoCommit = false
                guard.createStatement().use { it.execute("LOCK TABLE app.list_item IN ACCESS EXCLUSIVE MODE") }
                val read = pool.submit<HttpResponse<String>> { call(saver.first, "/v1/me/saved-lists?limit=1") }
                try {
                    awaitLocks(guard, 1)
                    assertFalse(read.isDone)
                    body(save(saver.first, lists[0], 1, false))
                    guard.commit()
                    val old = body(read.get(15, TimeUnit.SECONDS))
                    assertEquals(2, old["total"].asInt())
                    assertTrue(old["items"][0]["saved"].asBoolean())
                    error(call(saver.first, "/v1/me/saved-lists?limit=1&cursor=${old["nextCursor"].asText()}"), 409, "COLLECTION_CHANGED")
                    assertEquals(1, body(call(saver.first, "/v1/me/saved-lists"))["total"].asInt())
                } finally {
                    guard.rollback()
                }
            }
        } finally {
            pool.shutdownNow()
            assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS))
        }
    }

    /** 저장 관계 원본 장애는 빈 성공으로 바꾸지 않으며 명령의 전송 한도를 따로 검증한다. */
    @Test
    fun savedReadFailureAndWriteTransportLimits() {
        val saver = member()
        val list = fixtureList(member().second)
        body(save(saver.first, list, 0, true))
        try {
            admin("REVOKE SELECT ON app.saved_list FROM foundation_runtime")
            val response = call(saver.first, "/v1/me/saved-lists")
            error(response, 503, "WRITE_RETRY_REQUIRED")
            assertEquals("later", mapper.readTree(response.body())["retry"].asText())
        } finally {
            admin("GRANT SELECT ON app.saved_list TO foundation_runtime")
        }
        val path = "/v1/me/saved-lists/$list"
        error(call(saver.first, path, """{"unused":"${"x".repeat(65536)}"}"""), 413, "PAYLOAD_TOO_LARGE")
        val request = HttpRequest.newBuilder(URI("http://127.0.0.1:$port$path")).header("Authorization", "Bearer ${token(saver.first)}").header("Content-Type", "text/plain").PUT(HttpRequest.BodyPublishers.ofString("{}")).build()
        error(client.send(request, HttpResponse.BodyHandlers.ofString()), 415, "UNSUPPORTED_MEDIA_TYPE")
        assertEquals(1, body(call(saver.first, "/v1/me/saved-lists"))["total"].asInt())
    }

    /** 목록 수 증가에도 SQL 호출 수는 일정하며 작은 합성 실행 계획을 운영 성능과 구분한다. */
    @Test
    fun savedHundredListsUseBatchedReferences() {
        val saver = member()
        val owner = member()
        val item = story(owner.second).first
        repeat(2) {
            val list = fixtureList(owner.second)
            fixtureItem(list, item, 0)
            body(save(saver.first, list, 0, true))
        }
        com.kostolany.reading.ReadingJdbcObservation.queries.set(0)
        body(call(saver.first, "/v1/me/saved-lists?limit=100"))
        val small = com.kostolany.reading.ReadingJdbcObservation.queries.get()
        repeat(98) {
            val list = fixtureList(owner.second)
            fixtureItem(list, item, 0)
            fixtureSave(saver.second, list)
        }
        com.kostolany.reading.ReadingJdbcObservation.queries.set(0)
        assertEquals(100, body(call(saver.first, "/v1/me/saved-lists?limit=100"))["items"].size())
        val large = com.kostolany.reading.ReadingJdbcObservation.queries.get()
        assertEquals(small, large)
        assertTrue(large in 1..25)
        println("Saved lists SQL calls: two=$small hundred=$large")
        db.admin().use { c ->
            c.createStatement().use { q ->
                q.executeQuery("EXPLAIN (FORMAT JSON) SELECT l.id FROM app.saved_list s JOIN app.story_list l ON l.id=s.list_id WHERE s.saver_id='${saver.second}' AND s.active AND s.saved_public_epoch=l.public_epoch AND l.visibility='public' AND l.deleted_at IS NULL ORDER BY s.saved_at,l.id").use { r ->
                    r.next()
                    java.io.File("build/reports/library-saved-explain.json").writeText(r.getString(1))
                }
            }
        }
    }

    /** 테스트 명령은 공개 세대를 저장 요청에만 넣고 실제 제품 HTTP로 전송한다. */
    private fun save(subject: UUID, list: UUID, expected: Long, value: Boolean, epoch: Long = 1, operation: UUID = UUID.randomUUID()): HttpResponse<String> = call(subject, "/v1/me/saved-lists/$list", mapper.writeValueAsString(mapOf("operationId" to operation, "expectedVersion" to expected, "saved" to value) + if (value) mapOf("expectedPublicEpoch" to epoch) else emptyMap()))

    /** 현재 viewer의 차단 변경도 기존 제품 명령으로만 수행한다. */
    private fun block(subject: UUID, writer: UUID, expected: Long, value: Boolean): HttpResponse<String> = call(subject, "/v1/me/blocks/$writer", """{"operationId":"${UUID.randomUUID()}","expectedVersion":$expected,"blocked":$value}""")

    /** 저장 시각 동률은 ID로 정렬하고 공개 수명·실제 집계와 원본 보관 숫자를 구분한다. */
    @Test
    fun savedQueryReadsCurrentEpochAndStablePagesWithoutWrites() {
        val saver = member()
        val owner = member()
        val other = member()
        val ids = (0..2).map { fixtureList(owner.second) }.sortedBy { it.toString() }
        ids.forEach { fixtureSave(saver.second, it) }
        fixtureSave(other.second, ids[0])
        sql.update("UPDATE app.story_list SET reference_display='{\"publishedLabel\":\"보관 날짜\",\"capturedStoryCount\":8,\"baselineSaves\":108,\"baselineClaps\":98,\"evidenceRef\":\"synthetic\"}'::jsonb WHERE id=?", ids[0])
        val invalid = fixtureList(owner.second)
        fixtureSave(saver.second, invalid)
        sql.update("UPDATE app.story_list SET public_epoch=2 WHERE id=?", invalid)
        val inactive = fixtureList(owner.second)
        sql.update("INSERT INTO app.saved_list(saver_id,list_id,version) VALUES(?,?,7)", saver.second, inactive)
        val before = sql.queryForList("SELECT * FROM app.saved_list WHERE saver_id=? ORDER BY list_id", saver.second)
        val receipts = count("app.command_receipt", "actor_id", saver.second)
        val page = body(call(saver.first, "/v1/me/saved-lists?limit=1"))
        assertEquals(3, page["total"].asInt())
        assertTrue(page["showTotal"].asBoolean())
        assertEquals(ids[0].toString(), page["items"][0]["id"].asText())
        assertEquals(2, page["items"][0]["saveCount"].asInt())
        assertEquals(108, page["items"][0]["referenceDisplay"]["baselineSaves"].asInt())
        assertTrue(page["items"][0]["saved"].asBoolean())
        assertEquals(1, page["items"][0]["savedVersion"].asInt())
        assertFalse(page["items"][0]["canManage"].asBoolean())
        val second = body(call(saver.first, "/v1/me/saved-lists?limit=1&cursor=${page["nextCursor"].asText()}"))
        val last = body(call(saver.first, "/v1/me/saved-lists?limit=1&cursor=${second["nextCursor"].asText()}"))
        assertEquals(ids[1].toString(), second["items"][0]["id"].asText())
        assertEquals(ids[2].toString(), last["items"][0]["id"].asText())
        assertEquals(page["snapshot"], last["snapshot"])
        assertTrue(last["nextCursor"].isNull)
        assertEquals(before, sql.queryForList("SELECT * FROM app.saved_list WHERE saver_id=? ORDER BY list_id", saver.second))
        assertEquals(receipts, count("app.command_receipt", "actor_id", saver.second))
        assertEquals(0, body(call(owner.first, "/v1/me/saved-lists"))["total"].asInt())
        assertFalse(body(call(saver.first, "/v1/lists/$inactive"))["saved"].asBoolean())
        assertEquals(7, body(call(saver.first, "/v1/lists/$inactive"))["savedVersion"].asInt())
    }

    /** 차단은 유효 저장의 표시만 숨기며 음소거와 글 숨김은 목록 참조나 소속을 지우지 않는다. */
    @Test
    fun savedQueryBlockAndPrivateHaveDifferentLifetimes() {
        val saver = member()
        val owner = member()
        val list = fixtureList(owner.second)
        val item = story(owner.second).first
        fixtureItem(list, item, 0, "다른 소유자의 메모")
        fixtureSave(saver.second, list)
        body(call(saver.first, "/v1/me/mutes/writer/${owner.second}", """{"operationId":"${UUID.randomUUID()}","expectedVersion":0,"muted":true}"""))
        assertEquals(1, body(call(saver.first, "/v1/me/saved-lists"))["total"].asInt())
        body(call(saver.first, "/v1/me/blocks/${owner.second}", """{"operationId":"${UUID.randomUUID()}","expectedVersion":0,"blocked":true}"""))
        assertEquals(0, body(call(saver.first, "/v1/me/saved-lists"))["total"].asInt())
        assertTrue(sql.queryForObject("SELECT active FROM app.saved_list WHERE saver_id=? AND list_id=?", Boolean::class.java, saver.second, list)!!)
        body(call(saver.first, "/v1/me/blocks/${owner.second}", """{"operationId":"${UUID.randomUUID()}","expectedVersion":1,"blocked":false}"""))
        assertEquals(1, body(call(saver.first, "/v1/me/saved-lists"))["total"].asInt())
        body(visibility(owner.first, list, 1, "private"))
        assertEquals(0, body(call(saver.first, "/v1/me/saved-lists"))["total"].asInt())
        body(visibility(owner.first, list, 2, "public"))
        assertEquals(0, body(call(saver.first, "/v1/me/saved-lists"))["total"].asInt())
        assertEquals(1, count("app.saved_list", "saver_id", saver.second))
        assertEquals(1, count("app.list_item", "list_id", list))
        assertFalse(body(call(saver.first, "/v1/me/story-memberships/query", """{"storyIds":["$item"]}""", "POST"))["items"][0]["bookmarked"].asBoolean())
    }

    /** Publication 저장도 관리권 없이 읽으며 공개 목록의 Unlisted 수는 글 저자에게만 포함한다. */
    @Test
    fun savedQueryPublicationAndUnlistedCounts() {
        val saver = member()
        val other = member()
        val publication = UUID.randomUUID()
        val list = UUID.randomUUID()
        sql.update("INSERT INTO app.publication(id,name,handle) VALUES(?,'출판물',?)", publication, "publication-$publication")
        sql.update("INSERT INTO app.story_list(id,owner_publication_id,kind,name,name_key,description,visibility) VALUES(?,?,'custom','출판물 목록','출판물 목록','','public')", list, publication)
        fixtureSave(saver.second, list)
        fixtureItem(list, story(saver.second, visibility = "unlisted").first, 0)
        fixtureItem(list, story(other.second, visibility = "unlisted").first, 1)
        fixtureItem(list, story(other.second).first, 2)
        val value = body(call(saver.first, "/v1/me/saved-lists"))["items"][0]
        assertEquals("publication", value["owner"]["kind"].asText())
        assertEquals(2, value["itemCount"].asInt())
        assertFalse(value["canManage"].asBoolean())
        assertEquals(value, body(call(saver.first, "/v1/lists/$list")))
    }

    /** 페이지는 계정·limit·현재 표시와 저장 원본 변경에 결속하여 다른 상태의 결과를 섞지 않는다. */
    @Test
    fun savedQueryCursorRejectsChangedContextAndSnapshot() {
        val saver = member()
        val owner = member()
        val ids = (0..1).map { fixtureList(owner.second) }
        ids.forEach { fixtureSave(saver.second, it) }
        val first = body(call(saver.first, "/v1/me/saved-lists?limit=1"))
        val cursor = first["nextCursor"].asText()
        error(call(member().first, "/v1/me/saved-lists?limit=1&cursor=$cursor"), 400, "INVALID_CURSOR")
        error(call(saver.first, "/v1/me/saved-lists?limit=2&cursor=$cursor"), 400, "INVALID_CURSOR")
        error(call(saver.first, "/v1/me/saved-lists?limit=1&cursor=${cursor.dropLast(5)}xxxxx"), 400, "INVALID_CURSOR")
        sql.update("UPDATE app.profile SET name='새 공개 이름',version=version+1 WHERE user_id=?", owner.second)
        error(call(saver.first, "/v1/me/saved-lists?limit=1&cursor=$cursor"), 409, "COLLECTION_CHANGED")
        val refreshed = body(call(saver.first, "/v1/me/saved-lists?limit=1"))["nextCursor"].asText()
        sql.update("UPDATE app.saved_list SET active=false,saved_at=null,saved_public_epoch=null,version=version+1 WHERE saver_id=? AND list_id=?", saver.second, ids[0])
        error(call(saver.first, "/v1/me/saved-lists?limit=1&cursor=$refreshed"), 409, "COLLECTION_CHANGED")
    }

    /** 저장 조회는 엄격한 인증·query·본문 경계를 유지하고 초기화나 관계 생성을 하지 않는다. */
    @Test
    fun savedQueryStrictInputsAndAuthentication() {
        val saver = member()
        val path = "/v1/me/saved-lists"
        error(call(null, path), 401, "AUTH_REQUIRED")
        assertEquals(401, call(saver.first, path, signed = "invalid").statusCode())
        assertEquals(409, call(authUser(), path).statusCode())
        for (kind in listOf("service", "anonymous")) assertTrue(call(saver.first, path, signed = token(saver.first, kind)).statusCode() in setOf(401, 403))
        for (query in listOf("limit=0", "limit=101", "limit=1.5", "limit=null", "cursor=", "limit=1&limit=1", "actor=${saver.second}", "userId=${saver.second}")) error(call(saver.first, "$path?$query"), 400, "VALIDATION_FAILED")
        error(call(saver.first, path, "{}", "GET"), 400, "VALIDATION_FAILED")
        assertEquals(0, body(call(saver.first, "$path?limit=100"))["total"].asInt())
        assertEquals(0, count("app.saved_list", "saver_id", saver.second))
    }

    /** 개인 차단 조회 장애를 빈 저장 목록 성공으로 낮추지 않고 권한 복구 후 재조회한다. */
    @Test
    fun savedQueryFilterFailureIsNotEmptySuccess() {
        val saver = member()
        val role = db.runtimeProperties().username
        try {
            admin("REVOKE SELECT ON app.block FROM $role")
            error(call(saver.first, "/v1/me/saved-lists"), 503, "FILTER_UNAVAILABLE")
        } finally {
            admin("GRANT SELECT ON app.block TO $role")
        }
        assertEquals(0, body(call(saver.first, "/v1/me/saved-lists"))["total"].asInt())
    }

    /** 합성 저장은 시험 DB에만 준비하고 제품 조회 경로에는 자동 삽입을 두지 않는다. */
    private fun fixtureSave(actor: UUID, list: UUID) {
        sql.update("INSERT INTO app.saved_list(saver_id,list_id,active,saved_public_epoch,saved_at,updated_at) VALUES(?,?,true,1,'2026-12-01T00:00:00Z','2026-12-01T00:00:00Z')", actor, list)
    }

    /** 항목 집합이 바뀐 뒤 과거 메모와 순서를 확인해도 제거한 항목이나 옛 순서를 되살리지 않는다. */
    @Test
    fun editingReplayAfterMembershipChangeKeepsCurrentAbsenceAndOrder() {
        val user = member()
        val list = fixtureList(user.second)
        val ids = (0..2).map { story(user.second).first }
        ids.take(2).forEachIndexed { index, id -> fixtureItem(list, id, index) }
        val incarnation = itemIncarnation(list, ids[0])
        val noteOperation = UUID.randomUUID()
        val orderOperation = UUID.randomUUID()
        body(note(user.first, list, ids[0], incarnation, 1, "이전 항목 메모", noteOperation))
        body(order(user.first, list, 1, ids.take(2).reversed(), orderOperation))
        body(remove(user.first, list, ids[0], 2, incarnation))
        body(add(user.first, list, ids[2], 3))
        val before = sql.queryForList("SELECT * FROM app.list_item WHERE list_id=? ORDER BY position", list)
        val listBefore = sql.queryForMap("SELECT * FROM app.story_list WHERE id=?", list)
        val receipts = count("app.command_receipt", "actor_id", user.second)
        val noteReplay = body(note(user.first, list, ids[0], incarnation, 1, "이전 항목 메모", noteOperation))
        assertTrue(noteReplay["replayed"].asBoolean())
        assertEquals(2, noteReplay["appliedVersion"].asInt())
        assertEquals(5, noteReplay["current"]["value"]["version"].asInt())
        assertTrue(noteReplay["current"]["value"]["item"].isNull)
        val orderReplay = body(order(user.first, list, 1, ids.take(2).reversed(), orderOperation))
        assertTrue(orderReplay["replayed"].asBoolean())
        assertEquals(3, orderReplay["appliedVersion"].asInt())
        assertEquals(5, orderReplay["current"]["value"]["version"].asInt())
        assertEquals(4, orderReplay["current"]["value"]["compositionVersion"].asInt())
        assertEquals(ids.drop(1).map { it.toString() }, orderReplay["current"]["value"]["storyIds"].map { it.asText() })
        assertEquals(before, sql.queryForList("SELECT * FROM app.list_item WHERE list_id=? ORDER BY position", list))
        assertEquals(listBefore, sql.queryForMap("SELECT * FROM app.story_list WHERE id=?", list))
        assertEquals(receipts, count("app.command_receipt", "actor_id", user.second))
    }

    /** 공백 메모는 같은 정규 명령으로 확인하되 내용이 있는 메모의 공백 차이는 충돌로 처리한다. */
    @Test
    fun noteFingerprintUsesBlankNormalizationWithoutTrimmingContent() {
        val user = member()
        val list = fixtureList(user.second)
        val story = story(user.second).first
        fixtureItem(list, story, 0, "지울 메모")
        val incarnation = itemIncarnation(list, story)
        val blankOperation = UUID.randomUUID()
        body(note(user.first, list, story, incarnation, 1, "\u00a0\uFEFF\r\n ", blankOperation))
        val cleared = sql.queryForMap("SELECT * FROM app.list_item WHERE list_id=?", list)
        val replay = body(note(user.first, list, story, incarnation, 1, "", blankOperation))
        assertTrue(replay["replayed"].asBoolean())
        assertEquals(2, replay["current"]["value"]["item"]["version"].asInt())
        assertEquals(cleared, sql.queryForMap("SELECT * FROM app.list_item WHERE list_id=?", list))
        error(note(user.first, list, story, incarnation, 1, "\u0085", blankOperation), 409, "OPERATION_CONFLICT")
        val textOperation = UUID.randomUUID()
        body(note(user.first, list, story, incarnation, 2, " 메모\r\n ", textOperation))
        error(note(user.first, list, story, incarnation, 2, "메모", textOperation), 409, "OPERATION_CONFLICT")
        assertEquals(" 메모\r\n ", sql.queryForObject("SELECT note FROM app.list_item WHERE list_id=?", String::class.java, list))
        assertEquals(2, sql.queryForObject("SELECT count(*) FROM app.command_receipt WHERE actor_id=? AND command_kind='library.item.note'", Int::class.java, user.second))
    }

    /** 메모 승인 뒤 카드 조회 장애는 원본과 receipt를 함께 되돌리며 성공 replay의 장애는 기존 성공을 보존한다. */
    @Test
    fun noteResultQueryFailureRollsBackAndPreservesSuccessfulReplay() {
        val user = member()
        val list = fixtureList(user.second)
        val story = story(user.second).first
        fixtureItem(list, story, 0, "이전 메모")
        val incarnation = itemIncarnation(list, story)
        val operation = UUID.randomUUID()
        val before = sql.queryForMap("SELECT * FROM app.list_item WHERE list_id=?", list)
        val listBefore = sql.queryForMap("SELECT * FROM app.story_list WHERE id=?", list)
        for (replay in listOf(false, true)) {
            admin("REVOKE SELECT ON app.story FROM foundation_runtime")
            try {
                val response = note(user.first, list, story, incarnation, 1, "저장 메모", operation)
                error(response, 503, "WRITE_RETRY_REQUIRED")
                assertEquals("sameOperation", mapper.readTree(response.body())["retry"].asText())
            } finally {
                admin("GRANT SELECT ON app.story TO foundation_runtime")
            }
            if (!replay) {
                assertEquals(before, sql.queryForMap("SELECT * FROM app.list_item WHERE list_id=?", list))
                assertEquals(listBefore, sql.queryForMap("SELECT * FROM app.story_list WHERE id=?", list))
                assertEquals(0, sql.queryForObject("SELECT count(*) FROM app.command_receipt WHERE actor_id=? AND operation_id=?", Int::class.java, user.second, operation))
            }
            val result = body(note(user.first, list, story, incarnation, 1, "저장 메모", operation))
            assertEquals(replay, result["replayed"].asBoolean())
            assertEquals(2, result["appliedVersion"].asInt())
            assertEquals(2, result["current"]["value"]["version"].asInt())
            assertEquals(2, result["current"]["value"]["item"]["version"].asInt())
            assertEquals("저장 메모", result["current"]["value"]["item"]["note"].asText())
            assertEquals(1, sql.queryForObject("SELECT count(*) FROM app.command_receipt WHERE actor_id=? AND operation_id=?", Int::class.java, user.second, operation))
        }
    }

    /** 메모와 재정렬은 독립 CAS를 사용하므로 실제 겹친 요청도 서로의 결과를 보존한다. */
    @Test
    fun editingNoteAndOrderCommitIndependently() {
        val user = member()
        val list = fixtureList(user.second)
        val ids = (0..2).map { story(user.second).first }
        ids.forEachIndexed { index, id -> fixtureItem(list, id, index, "이전 $index") }
        val incarnations = ids.associateWith { itemIncarnation(list, it) }
        val results = concurrent(user.second, listOf({ note(user.first, list, ids[0], incarnations.getValue(ids[0]), 1, "새 메모") }, { order(user.first, list, 1, ids.reversed()) }))
        results.forEach { body(it) }
        assertEquals(ids.reversed(), itemOrder(list))
        assertEquals("새 메모", sql.queryForObject("SELECT note FROM app.list_item WHERE list_id=? AND story_id=?", String::class.java, list, ids[0]))
        assertEquals(3, sql.queryForObject("SELECT version FROM app.story_list WHERE id=?", Int::class.java, list))
        assertEquals(2, sql.queryForObject("SELECT composition_version FROM app.story_list WHERE id=?", Int::class.java, list))
        for (id in ids) assertEquals(incarnations[id], itemIncarnation(list, id))
        assertEquals(listOf(2L, 1L, 1L), ids.map { sql.queryForObject("SELECT version FROM app.list_item WHERE list_id=? AND story_id=?", Long::class.java, list, it) })
    }

    /** 재추가나 복구가 먼저 확정돼도 옛 항목 수명으로 온 메모는 새 항목을 덮지 않는다. */
    @Test
    fun editingOldNoteRacesReaddAndRestore() {
        for (action in listOf("add", "restore")) {
            val user = member()
            val list = fixtureList(user.second)
            val story = story(user.second).first
            fixtureItem(list, story, 0, "복구할 메모")
            val old = itemIncarnation(list, story)
            val lifetime = scope(user.first)
            val removal = UUID.fromString(body(remove(user.first, list, story, 1, old, lifetime))["current"]["value"]["removalId"].asText())
            val results = ordered("list_item", "INSERT", "WHEN (NEW.list_id='$list')", { if (action == "add") add(user.first, list, story, 2) else restore(user.first, list, removal, lifetime) }, { note(user.first, list, story, old, 1, "옛 편집") })
            body(results.first)
            error(results.second, 409, "ITEM_CHANGED")
            assertNotEquals(old, itemIncarnation(list, story))
            assertEquals(if (action == "add") null else "복구할 메모", sql.queryForMap("SELECT note FROM app.list_item WHERE list_id=?", list)["note"])
            assertEquals(null, sql.queryForMap("SELECT note_snapshot FROM app.list_item_removal WHERE id=?", removal)["note_snapshot"])
        }
    }

    /** 재정렬과 추가·제거·복구는 실제 선행 잠금 순서대로 구성 충돌 또는 이웃 기반 복구를 확정한다. */
    @Test
    fun editingOrderRacesCompositionCommandsBothDirections() {
        for (action in listOf("add", "remove", "restore")) {
            for (orderFirst in listOf(true, false)) {
                val user = member()
                val list = fixtureList(user.second)
                val ids = (0..2).map { story(user.second).first }
                ids.forEachIndexed { index, id -> fixtureItem(list, id, index, "메모 $index") }
                val extra = story(user.second).first
                val lifetime = scope(user.first)
                val removal = if (action == "restore") UUID.fromString(body(remove(user.first, list, ids[1], 1, itemIncarnation(list, ids[1]), lifetime))["current"]["value"]["removalId"].asText()) else null
                val before = itemOrder(list)
                val expected = if (action == "restore") 2L else 1L
                val incarnation = itemIncarnation(list, before.first())

                /** 구성 명령은 각 API의 현재 기대 버전 또는 신뢰 제거 식별자를 사용한다. */
                val other: () -> HttpResponse<String> = {
                    when (action) {
                        "add" -> add(user.first, list, extra, expected)
                        "remove" -> remove(user.first, list, before.first(), expected, incarnation, lifetime)
                        else -> restore(user.first, list, removal!!, lifetime)
                    }
                }

                /** 순서 명령은 다른 요청 전의 전체 ID와 구성 버전을 제출한다. */
                val reorder: () -> HttpResponse<String> = { order(user.first, list, expected, before.reversed()) }
                val result = ordered("story_list", "UPDATE", "WHEN (NEW.id='$list')", if (orderFirst) reorder else other, if (orderFirst) other else reorder)
                body(result.first)
                if (orderFirst && action == "restore") {
                    body(result.second)
                    assertEquals(listOf(ids[1], ids[2], ids[0]), itemOrder(list))
                    assertEquals("메모 1", sql.queryForObject("SELECT note FROM app.list_item WHERE list_id=? AND story_id=?", String::class.java, list, ids[1]))
                } else {
                    error(result.second, 409, "COMPOSITION_CHANGED")
                    val expectedIds = if (orderFirst) {
                        before.reversed()
                    } else {
                        when (action) {
                            "add" -> before + extra
                            "remove" -> before.drop(1)
                            else -> ids
                        }
                    }
                    assertEquals(expectedIds, itemOrder(list))
                }
                assertEquals((0 until itemOrder(list).size).toList(), sql.queryForList("SELECT position FROM app.list_item WHERE list_id=? ORDER BY position", Int::class.java, list))
            }
        }
    }

    /** 삭제와 공개 변경이 먼저 확정된 경우에도 메모·순서 명령은 현재 상태와 각 버전 단위를 따른다. */
    @Test
    fun editingRacesDeleteAndVisibilityBothDirections() {
        for (command in listOf("note", "order")) {
            for (management in listOf("delete", "visibility")) {
                for (editFirst in listOf(true, false)) {
                    val user = member()
                    val list = fixtureList(user.second)
                    val ids = (0..1).map { story(user.second).first }
                    ids.forEachIndexed { index, id -> fixtureItem(list, id, index, "보존") }
                    val incarnation = itemIncarnation(list, ids[0])

                    /** 메모와 순서는 각각 항목 버전과 구성 버전으로 승인한다. */
                    val edit: () -> HttpResponse<String> = { if (command == "note") note(user.first, list, ids[0], incarnation, 1, "수정") else order(user.first, list, 1, ids.reversed()) }

                    /** 메타 공개 변경과 전체 삭제의 기대 버전은 독립적으로 제출한다. */
                    val manage: () -> HttpResponse<String> = { if (management == "delete") deleteList(user.first, list, 1) else visibility(user.first, list, 1, "private") }
                    val result = ordered("story_list", "UPDATE", "WHEN (NEW.id='$list')", if (editFirst) edit else manage, if (editFirst) manage else edit)
                    body(result.first)
                    if (management == "visibility") {
                        body(result.second)
                        assertEquals("private", sql.queryForObject("SELECT visibility FROM app.story_list WHERE id=?", String::class.java, list))
                        error(call(null, "/v1/lists/$list/items"), 404, "RESOURCE_UNAVAILABLE")
                        assertEquals(3, sql.queryForObject("SELECT version FROM app.story_list WHERE id=?", Int::class.java, list))
                    } else {
                        error(result.second, if (editFirst) 409 else 404, if (editFirst) "VERSION_CONFLICT" else "RESOURCE_UNAVAILABLE")
                        assertEquals(if (editFirst) 2 else 0, itemOrder(list).size)
                    }
                }
            }
        }
    }

    /** 변경 거래가 대기하는 동안 조회는 이전 상태를 읽고 확정 이후에는 옛 페이지 혼합을 거절한다. */
    @Test
    fun editingCommitBoundaryAndCursorInvalidation() {
        for (kind in listOf("note", "order")) {
            val user = member()
            val list = fixtureList(user.second)
            val ids = (0..1).map { story(user.second).first }
            ids.forEachIndexed { index, id -> fixtureItem(list, id, index, "이전") }
            val incarnation = itemIncarnation(list, ids[0])
            val path = "/v1/lists/$list/items?limit=1"
            val before = body(call(user.first, path))
            admin("CREATE FUNCTION app.list_test_pause() RETURNS trigger LANGUAGE plpgsql AS 'BEGIN PERFORM pg_advisory_xact_lock(71238); RETURN NEW; END'; CREATE TRIGGER list_test_pause BEFORE UPDATE ON app.story_list FOR EACH ROW WHEN (NEW.id='$list') EXECUTE FUNCTION app.list_test_pause()")
            val pool = Executors.newSingleThreadExecutor()
            try {
                db.admin().use { guard ->
                    guard.autoCommit = false
                    guard.createStatement().use { it.execute("SELECT pg_advisory_xact_lock(71238)") }
                    try {
                        val future = pool.submit<HttpResponse<String>> { if (kind == "note") note(user.first, list, ids[0], incarnation, 1, "이후") else order(user.first, list, 1, ids.reversed()) }
                        awaitLocks(guard, 1)
                        assertFalse(future.isDone)
                        assertEquals(before, body(call(user.first, path)))
                        body(call(user.first, "$path&cursor=${before["nextCursor"].asText()}"))
                        guard.commit()
                        body(future.get(15, TimeUnit.SECONDS))
                        error(call(user.first, "$path&cursor=${before["nextCursor"].asText()}"), 409, "COLLECTION_CHANGED")
                        val after = body(call(user.first, path))
                        if (kind == "note") assertEquals("이후", after["items"][0]["note"].asText()) else assertEquals(ids[1].toString(), after["items"][0]["storyId"].asText())
                    } finally {
                        guard.rollback()
                    }
                }
            } finally {
                pool.shutdownNow()
                assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS))
                admin("DROP TRIGGER list_test_pause ON app.story_list; DROP FUNCTION app.list_test_pause()")
            }
        }
    }

    /** 같은 operation은 명령 종류와 계정별로 격리되고 같은 종류의 다른 대상에는 재사용할 수 없다. */
    @Test
    fun editingReceiptActorTargetAndKindIsolation() {
        val a = member()
        val b = member()
        val list = fixtureList(a.second)
        val other = fixtureList(a.second)
        val foreign = fixtureList(b.second)
        val ids = (0..1).map { story(a.second).first }
        for (target in listOf(list, other, foreign)) ids.forEachIndexed { index, id -> fixtureItem(target, id, index, "보존") }
        val operation = UUID.randomUUID()
        val incarnation = itemIncarnation(list, ids[0])
        body(note(a.first, list, ids[0], incarnation, 1, "메모", operation))
        body(order(a.first, list, 1, ids.reversed(), operation))
        body(note(b.first, foreign, ids[0], itemIncarnation(foreign, ids[0]), 1, "다른 계정", operation))
        error(note(a.first, other, ids[0], itemIncarnation(other, ids[0]), 1, "메모", operation), 409, "OPERATION_CONFLICT")
        error(order(a.first, other, 1, ids.reversed(), operation), 409, "OPERATION_CONFLICT")
        error(note(a.first, list, ids[1], itemIncarnation(list, ids[1]), 1, "메모", operation), 409, "OPERATION_CONFLICT")
        assertEquals("보존", sql.queryForObject("SELECT note FROM app.list_item WHERE list_id=? AND story_id=?", String::class.java, other, ids[0]))
        assertEquals(3, sql.queryForObject("SELECT count(*) FROM app.command_receipt WHERE operation_id=?", Int::class.java, operation))
        val signed = token(a.first, session = UUID.randomUUID())
        val input = mapper.writeValueAsString(mapOf("operationId" to UUID.randomUUID(), "incarnation" to incarnation, "expectedItemVersion" to 2, "text" to "새 세션 편집"))
        body(call(a.first, "/v1/lists/$list/items/${ids[0]}/note", input, signed = signed))
        assertEquals(1, sql.queryForObject("SELECT metadata_version FROM app.story_list WHERE id=?", Int::class.java, list))
    }

    /** 성공 본문을 소비하지 못한 경우 같은 명령 재전송과 현재 조회로 확정 상태를 복구한다. */
    @Test
    fun editingDiscardedResponseBodyRecoversWithoutReapply() {
        val user = member()
        val list = fixtureList(user.second)
        val ids = (0..1).map { story(user.second).first }
        ids.forEachIndexed { index, id -> fixtureItem(list, id, index) }
        val operation = UUID.randomUUID()
        val input = mapper.writeValueAsString(mapOf("operationId" to operation, "expectedCompositionVersion" to 1, "storyIds" to ids.reversed()))
        val request = HttpRequest.newBuilder(URI("http://127.0.0.1:$port/v1/lists/$list/item-order")).header("Authorization", "Bearer ${token(user.first)}").header("Content-Type", "application/json").PUT(HttpRequest.BodyPublishers.ofString(input)).build()
        assertEquals(200, client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode())
        assertEquals(ids.reversed(), itemOrder(list))
        val replay = body(order(user.first, list, 1, ids.reversed(), operation))
        assertTrue(replay["replayed"].asBoolean())
        assertEquals(2, replay["appliedVersion"].asInt())
        assertEquals(2, body(call(user.first, "/v1/lists/$list/items?projection=ids"))["compositionVersion"].asInt())
        assertEquals(2, sql.queryForObject("SELECT version FROM app.story_list WHERE id=?", Int::class.java, list))
    }

    /** 재정렬 뒤 제거·복구는 최신 메모와 살아 있는 이웃을 사용하며 종료는 원문만 정리한다. */
    @Test
    fun editingNoteOrderRemovalAndScopeLifetimeConnect() {
        val user = member()
        val list = fixtureList(user.second)
        val ids = (0..2).map { story(user.second).first }
        ids.forEachIndexed { index, id -> fixtureItem(list, id, index) }
        val incarnation = itemIncarnation(list, ids[1])
        body(note(user.first, list, ids[1], incarnation, 1, "최신 메모"))
        body(order(user.first, list, 1, listOf(ids[2], ids[1], ids[0])))
        val lifetime = scope(user.first)
        val removal = UUID.fromString(body(remove(user.first, list, ids[1], 2, incarnation, lifetime))["current"]["value"]["removalId"].asText())
        body(order(user.first, list, 3, listOf(ids[0], ids[2])))
        val restored = body(restore(user.first, list, removal, lifetime))
        assertEquals(listOf(ids[1], ids[0], ids[2]), itemOrder(list))
        assertEquals("최신 메모", restored["current"]["value"]["item"]["note"].asText())
        val nextIncarnation = itemIncarnation(list, ids[1])
        assertNotEquals(incarnation, nextIncarnation)
        val lastRemoval = UUID.fromString(body(remove(user.first, list, ids[1], 5, nextIncarnation, lifetime))["current"]["value"]["removalId"].asText())
        body(call(user.first, "/v1/me/library-scopes/$lifetime", """{"operationId":"${UUID.randomUUID()}","expectedVersion":1,"state":"ended"}"""))
        assertEquals(null, sql.queryForMap("SELECT note_snapshot FROM app.list_item_removal WHERE id=?", lastRemoval)["note_snapshot"])
        error(restore(user.first, list, lastRemoval, lifetime), 409, "SCOPE_ENDED")
        assertEquals(listOf(ids[0], ids[2]), itemOrder(list))
    }

    /** 전체 순서 변경은 지연 위치 제약 안에서 교환되며 항목 원문과 독립 버전은 보존된다. */
    @Test
    fun orderSwapSameStateReplayAndIndependentVersions() {
        val user = member()
        val list = fixtureList(user.second)
        val ids = (0..2).map { story(user.second).first }
        ids.forEachIndexed { index, id -> fixtureItem(list, id, index, "메모 $index") }
        val original = sql.queryForList("SELECT story_id,incarnation,note,version,created_at,updated_at FROM app.list_item WHERE list_id=? ORDER BY story_id", list)
        val operation = UUID.randomUUID()
        val first = body(order(user.first, list, 1, ids.reversed(), operation))
        assertEquals(2, first["appliedVersion"].asInt())
        assertEquals(ids.reversed().map { it.toString() }, first["current"]["value"]["storyIds"].map { it.asText() })
        assertEquals(2, first["current"]["value"]["compositionVersion"].asInt())
        val timestamp = sql.queryForObject("SELECT updated_at FROM app.story_list WHERE id=?", java.sql.Timestamp::class.java, list)
        val same = body(order(user.first, list, 2, ids.reversed()))
        assertEquals(3, same["appliedVersion"].asInt())
        assertEquals(2, same["current"]["value"]["compositionVersion"].asInt())
        assertEquals(timestamp, sql.queryForObject("SELECT updated_at FROM app.story_list WHERE id=?", java.sql.Timestamp::class.java, list))
        body(order(user.first, list, 2, ids))
        val replay = body(order(user.first, list, 1, ids.reversed(), operation))
        assertTrue(replay["replayed"].asBoolean())
        assertEquals(2, replay["appliedVersion"].asInt())
        assertEquals(4, replay["current"]["value"]["version"].asInt())
        assertEquals(ids.map { it.toString() }, replay["current"]["value"]["storyIds"].map { it.asText() })
        assertEquals(original, sql.queryForList("SELECT story_id,incarnation,note,version,created_at,updated_at FROM app.list_item WHERE list_id=? ORDER BY story_id", list))
        assertEquals(mapOf("metadata_version" to 1L, "public_epoch" to 1L), sql.queryForMap("SELECT metadata_version,public_epoch FROM app.story_list WHERE id=?", list))
        assertEquals(listOf(0, 1, 2), sql.queryForList("SELECT position FROM app.list_item WHERE list_id=? ORDER BY position", Int::class.java, list))
    }

    /** 미가용 카드도 전체 ID에 포함하며 부분 페이지로 저장하면 구성 충돌로 거절한다. */
    @Test
    fun orderRequiresAllIdPagesAndKeepsUnavailableItems() {
        val user = member()
        val author = member()
        val list = fixtureList(user.second)
        val ids = (0..2).map { story(author.second).first }
        ids.forEachIndexed { index, id -> fixtureItem(list, id, index, "보존") }
        body(call(user.first, "/v1/me/blocks/${author.second}", """{"operationId":"${UUID.randomUUID()}","expectedVersion":0,"blocked":true}"""))
        val path = "/v1/lists/$list/items?view=library&projection=ids&limit=1"
        val collected = mutableListOf<UUID>()
        var next: String? = null
        do {
            val page = body(call(user.first, path + (next?.let { "&cursor=$it" } ?: "")))
            assertEquals(1, page["compositionVersion"].asInt())
            collected += page["items"].map { UUID.fromString(it.asText()) }
            next = page["nextCursor"].takeUnless { it.isNull }?.asText()
        } while (next != null)
        assertEquals(ids, collected)
        error(order(user.first, list, 1, collected.take(1)), 409, "COMPOSITION_CHANGED")
        error(order(user.first, list, 1, emptyList()), 409, "COMPOSITION_CHANGED")
        error(order(user.first, list, 1, collected.dropLast(1) + UUID.randomUUID()), 409, "COMPOSITION_CHANGED")
        body(order(user.first, list, 1, collected.reversed()))
        val cards = body(call(user.first, "/v1/lists/$list/items?view=library"))["items"]
        assertTrue(cards.all { it["availability"].asText() == "unavailable" && it["story"].isNull && it["note"].asText() == "보존" })
        error(order(user.first, list, 1, ids), 409, "COMPOSITION_CHANGED")
        assertEquals(ids.reversed(), itemOrder(list))
    }

    /** 빈 실제 목록의 빈 순열과 Reading 항목 순서를 허용하되 Publication 관리권은 부여하지 않는다. */
    @Test
    fun orderEmptyReadingAndPublicationOwnership() {
        val user = member()
        val reading = sql.queryForObject("SELECT id FROM app.story_list WHERE owner_user_id=? AND kind='reading'", UUID::class.java, user.second)!!
        val empty = body(order(user.first, reading, 1, emptyList()))
        assertEquals(2, empty["appliedVersion"].asInt())
        assertEquals(1, empty["current"]["value"]["compositionVersion"].asInt())
        val ids = (0..1).map { story(user.second).first }
        ids.forEachIndexed { index, id -> fixtureItem(reading, id, index) }
        body(order(user.first, reading, 1, ids.reversed()))
        val publication = UUID.randomUUID()
        val list = UUID.randomUUID()
        sql.update("INSERT INTO app.publication(id,name,handle) VALUES(?,'출판물',?)", publication, "p-$publication")
        sql.update("INSERT INTO app.story_list(id,owner_publication_id,kind,name,name_key,description) VALUES(?,?,'custom','출판물','출판물','')", list, publication)
        error(order(user.first, list, 1, emptyList()), 404, "RESOURCE_UNAVAILABLE")
    }

    /** 순서 요청은 엄격한 입력·전송·인증 경계를 사용하고 잘못된 배열을 저장하지 않는다. */
    @Test
    fun orderStrictInputsAndAuthentication() {
        val user = member()
        val list = fixtureList(user.second)
        val ids = (0..1).map { story(user.second).first }
        ids.forEachIndexed { index, id -> fixtureItem(list, id, index) }
        val path = "/v1/lists/$list/item-order"
        val input = mapper.writeValueAsString(mapOf("operationId" to UUID.randomUUID(), "expectedCompositionVersion" to 1, "storyIds" to ids))
        error(call(null, path, input), 401, "AUTH_REQUIRED")
        error(call(user.first, path, input, signed = "invalid"), 401, "AUTH_INVALID")
        for (kind in listOf("service", "anonymous")) assertTrue(call(user.first, path, input, signed = token(user.first, kind)).statusCode() in setOf(401, 403))
        error(call(authUser(), path, input), 409, "ACCOUNT_NOT_INITIALIZED")
        error(order(member().first, list, 1, ids), 404, "RESOURCE_UNAVAILABLE")
        for (field in listOf("operationId", "expectedCompositionVersion", "storyIds")) {
            val node = mapper.readTree(input) as com.fasterxml.jackson.databind.node.ObjectNode
            node.remove(field)
            error(call(user.first, path, node.toString()), 400, "VALIDATION_FAILED")
            node.putNull(field)
            error(call(user.first, path, node.toString()), 400, "VALIDATION_FAILED")
        }
        for (bad in listOf(input.replace("\"expectedCompositionVersion\":1", "\"expectedCompositionVersion\":-1"), input.replace("\"expectedCompositionVersion\":1", "\"expectedCompositionVersion\":1.5"), input.replace("\"expectedCompositionVersion\":1", "\"expectedCompositionVersion\":9007199254740992"), input.dropLast(1) + ",\"owner\":\"${user.second}\"}", input.dropLast(1) + ",\"storyIds\":[]}", input.replace(ids[0].toString(), "bad"), input.replace("\"${ids[0]}\"", "null"), input.replace("\"${ids[0]}\"", "false"))) error(call(user.first, path, bad), 400, "VALIDATION_FAILED")
        error(order(user.first, list, 1, listOf(ids[0], ids[0])), 400, "VALIDATION_FAILED")
        error(call(user.first, "$path?limit=1&limit=2", input), 400, "VALIDATION_FAILED")
        error(call(user.first, path, """{"storyIds":["${"x".repeat(2 * 1024 * 1024)}"]}"""), 413, "PAYLOAD_TOO_LARGE")
        val request = HttpRequest.newBuilder(URI("http://127.0.0.1:$port$path")).header("Authorization", "Bearer ${token(user.first)}").header("Content-Type", "text/plain").PUT(HttpRequest.BodyPublishers.ofString(input)).build()
        error(client.send(request, HttpResponse.BodyHandlers.ofString()), 415, "UNSUPPORTED_MEDIA_TYPE")
        assertEquals(ids, itemOrder(list))
        assertEquals(1, sql.queryForObject("SELECT version FROM app.story_list WHERE id=?", Int::class.java, list))
    }

    /** 순서 교환 후 receipt 실패는 위치와 목록 원본을 모두 되돌리며 재전송을 안전하게 허용한다. */
    @Test
    fun orderReceiptFailureRollsBackPositionsAndVersions() {
        val user = member()
        val list = fixtureList(user.second)
        val ids = (0..2).map { story(user.second).first }
        ids.forEachIndexed { index, id -> fixtureItem(list, id, index, "메모") }
        val original = sql.queryForList("SELECT * FROM app.list_item WHERE list_id=? ORDER BY position", list)
        val originalList = sql.queryForMap("SELECT * FROM app.story_list WHERE id=?", list)
        val operation = UUID.randomUUID()
        failReceipt { order(user.first, list, 1, ids.reversed(), operation) }
        assertEquals(original, sql.queryForList("SELECT * FROM app.list_item WHERE list_id=? ORDER BY position", list))
        assertEquals(originalList, sql.queryForMap("SELECT * FROM app.story_list WHERE id=?", list))
        assertEquals(0, sql.queryForObject("SELECT count(*) FROM app.command_receipt WHERE actor_id=? AND operation_id=?", Int::class.java, user.second, operation))
        body(order(user.first, list, 1, ids.reversed(), operation))
        assertEquals(ids.reversed(), itemOrder(list))
    }

    /** 승인 버전과 구성 버전 상한을 따로 검사하고 과거 성공과 같은 순열의 의미를 유지한다. */
    @Test
    fun orderVersionCeilingsAndSuccessfulReplay() {
        val maximum = 9007199254740991L
        for (column in listOf("version", "composition_version")) {
            val user = member()
            val list = fixtureList(user.second)
            val ids = (0..1).map { story(user.second).first }
            ids.forEachIndexed { index, id -> fixtureItem(list, id, index) }
            sql.update("UPDATE app.story_list SET $column=? WHERE id=?", maximum - 1, list)
            val expected = if (column == "composition_version") maximum - 1 else 1
            val operation = UUID.randomUUID()
            body(order(user.first, list, expected, ids.reversed(), operation))
            error(order(user.first, list, expected + 1, ids), 409, "VERSION_EXHAUSTED")
            assertTrue(body(order(user.first, list, expected, ids.reversed(), operation))["replayed"].asBoolean())
            if (column == "composition_version") {
                body(order(user.first, list, maximum, ids.reversed()))
            } else {
                error(order(user.first, list, expected + 1, ids.reversed()), 409, "VERSION_EXHAUSTED")
            }
            assertEquals(ids.reversed(), itemOrder(list))
        }
    }

    /** 동일 명령 동시 제출과 배열 순서가 다른 명령 충돌을 실제 잠금 대기 뒤 확인한다. */
    @Test
    fun orderConcurrentReplayConflictAndCompareAndSet() {
        for (mode in listOf("same", "conflict", "version")) {
            val user = member()
            val list = fixtureList(user.second)
            val ids = (0..2).map { story(user.second).first }
            ids.forEachIndexed { index, id -> fixtureItem(list, id, index) }
            val operation = UUID.randomUUID()
            val results = concurrent(user.second, listOf({ order(user.first, list, 1, ids.reversed(), operation) }, { order(user.first, list, 1, if (mode == "same") ids.reversed() else listOf(ids[1], ids[0], ids[2]), if (mode == "version") UUID.randomUUID() else operation) }))
            if (mode == "same") {
                assertEquals(1, results.map { body(it) }.count { it["replayed"].asBoolean() })
            } else {
                assertEquals(1, results.count { it.statusCode() == 200 })
                error(results.single { it.statusCode() != 200 }, 409, if (mode == "version") "COMPOSITION_CHANGED" else "OPERATION_CONFLICT")
            }
            assertEquals(2, sql.queryForObject("SELECT version FROM app.story_list WHERE id=?", Int::class.java, list))
            assertEquals(1, sql.queryForObject("SELECT count(*) FROM app.command_receipt WHERE actor_id=? AND command_kind='library.item.order'", Int::class.java, user.second))
        }
    }

    /** 삭제와 공개 철회 뒤에도 과거 순서는 재적용하지 않고 현재 소유권 아래 결과만 반환한다. */
    @Test
    fun orderReplayAfterPrivateAndDeletedKeepsCurrentState() {
        val user = member()
        val list = fixtureList(user.second)
        val ids = (0..1).map { story(user.second).first }
        ids.forEachIndexed { index, id -> fixtureItem(list, id, index) }
        val operation = UUID.randomUUID()
        body(order(user.first, list, 1, ids.reversed(), operation))
        body(visibility(user.first, list, 1, "private"))
        val replay = body(order(user.first, list, 1, ids.reversed(), operation))
        assertEquals(3, replay["current"]["value"]["version"].asInt())
        error(call(null, "/v1/lists/$list/items"), 404, "RESOURCE_UNAVAILABLE")
        body(deleteList(user.first, list, 3))
        assertEquals("deleted", body(order(user.first, list, 1, ids.reversed(), operation))["current"]["status"].asText())
        error(order(user.first, list, 3, ids), 404, "RESOURCE_UNAVAILABLE")
        assertTrue(itemOrder(list).isEmpty())
    }

    /** 실제 순서 명령은 배열 순서를 유지한 JSON으로 전송한다. */
    private fun order(subject: UUID, list: UUID, expected: Long, ids: List<UUID>, operation: UUID = UUID.randomUUID()): HttpResponse<String> = call(subject, "/v1/lists/$list/item-order", mapper.writeValueAsString(mapOf("operationId" to operation, "expectedCompositionVersion" to expected, "storyIds" to ids)))

    /** 명령 이후 별도 DB 연결에서 연속 위치의 전체 항목 ID를 확인한다. */
    private fun itemOrder(list: UUID): List<UUID> = sql.queryForList("SELECT story_id FROM app.list_item WHERE list_id=? ORDER BY position,story_id", UUID::class.java, list)

    /** 메모의 정규화와 새 승인 버전은 구성·수명·동일 내용 표시 시각과 독립적이다. */
    @Test
    fun noteNormalizationSameStateAndReplay() {
        val user = member()
        val list = fixtureList(user.second)
        val story = story(user.second).first
        fixtureItem(list, story, 0)
        val incarnation = itemIncarnation(list, story)
        val operation = UUID.randomUUID()
        val original = sql.queryForMap("SELECT * FROM app.story_list WHERE id=?", list)
        val first = body(note(user.first, list, story, incarnation, 1, " \uFEFF가\r\n😀 ", operation))
        assertEquals(" \uFEFF가\r\n😀 ", first["current"]["value"]["item"]["note"].asText())
        assertEquals(2, first["appliedVersion"].asInt())
        assertEquals(1, first["current"]["value"]["compositionVersion"].asInt())
        val timestamp = sql.queryForMap("SELECT updated_at FROM app.list_item WHERE list_id=?", list)
        val listTime = sql.queryForMap("SELECT updated_at FROM app.story_list WHERE id=?", list)
        val same = body(note(user.first, list, story, incarnation, 2, " \uFEFF가\r\n😀 "))
        assertEquals(3, same["current"]["value"]["item"]["version"].asInt())
        assertEquals(timestamp, sql.queryForMap("SELECT updated_at FROM app.list_item WHERE list_id=?", list))
        assertEquals(listTime, sql.queryForMap("SELECT updated_at FROM app.story_list WHERE id=?", list))
        val replay = body(note(user.first, list, story, incarnation, 1, " \uFEFF가\r\n😀 ", operation))
        assertTrue(replay["replayed"].asBoolean())
        assertEquals(2, replay["appliedVersion"].asInt())
        assertEquals(3, replay["current"]["value"]["version"].asInt())
        val after = sql.queryForMap("SELECT * FROM app.story_list WHERE id=?", list)
        for (key in listOf("metadata_version", "composition_version", "public_epoch", "name", "description")) assertEquals(original[key], after[key])
        assertEquals(incarnation, itemIncarnation(list, story))
        assertEquals(listTime["updated_at"], timestamp["updated_at"])
    }

    /** UTF-8 한도와 JSON 이스케이프는 별개이며 빈 메모 판정에 ECMAScript 공백을 적용한다. */
    @Test
    fun noteByteLimitsWhitespaceAndInvalidUnicode() {
        val user = member()
        val list = fixtureList(user.second)
        val story = story(user.second).first
        fixtureItem(list, story, 0)
        val incarnation = itemIncarnation(list, story)
        body(note(user.first, list, story, incarnation, 1, "😀".repeat(8192)))
        error(note(user.first, list, story, incarnation, 2, "😀".repeat(8192) + "a"), 400, "VALIDATION_FAILED")
        body(note(user.first, list, story, incarnation, 2, "가".repeat(10922) + "ab"))
        error(note(user.first, list, story, incarnation, 3, "가".repeat(10923)), 400, "VALIDATION_FAILED")
        val path = "/v1/lists/$list/items/$story/note"
        val escaped = """{"operationId":"${UUID.randomUUID()}","incarnation":"$incarnation","expectedItemVersion":3,"text":"${"\\u0061".repeat(32768)}"}"""
        assertEquals(32768, body(call(user.first, path, escaped))["current"]["value"]["item"]["note"].asText().length)
        for (bad in listOf("\\u0000", "\\ud800", "\\udc00")) error(call(user.first, path, """{"operationId":"${UUID.randomUUID()}","incarnation":"$incarnation","expectedItemVersion":4,"text":"$bad"}"""), 400, "VALIDATION_FAILED")
        assertTrue(body(note(user.first, list, story, incarnation, 4, "\u00a0\uFEFF\t\r\n "))["current"]["value"]["item"]["note"].isNull)
        assertTrue(body(note(user.first, list, story, incarnation, 5, ""))["current"]["value"]["item"]["note"].isNull)
        assertEquals("\u0085", body(note(user.first, list, story, incarnation, 6, "\u0085"))["current"]["value"]["item"]["note"].asText())
    }

    /** 정규화 전 바이트가 커도 NFC 이후 한도를 충족하면 원문 전송 한도 안에서 저장한다. */
    @Test
    fun noteNfcByteBoundary() {
        val user = member()
        val list = fixtureList(user.second)
        val story = story(user.second).first
        fixtureItem(list, story, 0)
        val text = "가".repeat(10922) + "ab"
        assertEquals(65534, text.toByteArray(Charsets.UTF_8).size)
        val result = body(note(user.first, list, story, itemIncarnation(list, story), 1, text))
        assertEquals("가".repeat(10922) + "ab", result["current"]["value"]["item"]["note"].asText())
        error(note(user.first, list, story, itemIncarnation(list, story), 2, text + "c"), 400, "VALIDATION_FAILED")
    }

    /** 메모 endpoint는 신원·소유권과 JSON 및 전송 경계를 실제 요청에서 검사한다. */
    @Test
    fun noteStrictInputAuthenticationAndOwnership() {
        val user = member()
        val other = member()
        val list = fixtureList(user.second)
        val story = story(user.second).first
        fixtureItem(list, story, 0)
        val incarnation = itemIncarnation(list, story)
        val path = "/v1/lists/$list/items/$story/note"
        val input = mapper.writeValueAsString(mapOf("operationId" to UUID.randomUUID(), "incarnation" to incarnation, "expectedItemVersion" to 1, "text" to "메모"))
        error(call(null, path, input), 401, "AUTH_REQUIRED")
        error(call(user.first, path, input, signed = "invalid"), 401, "AUTH_INVALID")
        for (kind in listOf("service", "anonymous", "missingSession", "badSession")) assertTrue(call(user.first, path, input, signed = token(user.first, kind)).statusCode() in setOf(401, 403))
        error(call(authUser(), path, input), 409, "ACCOUNT_NOT_INITIALIZED")
        error(call(other.first, path, input), 404, "RESOURCE_UNAVAILABLE")
        for (field in listOf("operationId", "incarnation", "expectedItemVersion", "text")) {
            val node = mapper.readTree(input) as com.fasterxml.jackson.databind.node.ObjectNode
            node.remove(field)
            error(call(user.first, path, node.toString()), 400, "VALIDATION_FAILED")
            node.putNull(field)
            error(call(user.first, path, node.toString()), 400, "VALIDATION_FAILED")
        }
        for (bad in listOf(input.replace("\"text\":\"메모\"", "\"text\":false"), input.replace("\"expectedItemVersion\":1", "\"expectedItemVersion\":1.5"), input.replace("\"expectedItemVersion\":1", "\"expectedItemVersion\":9007199254740992"), input.dropLast(1) + ",\"text\":\"중복\"}", input.dropLast(1) + ",\"actor\":\"${other.second}\"}")) error(call(user.first, path, bad), 400, "VALIDATION_FAILED")
        for (query in listOf("?actor=${other.second}", "?version=1&version=2")) error(call(user.first, path + query, input), 400, "VALIDATION_FAILED")
        error(call(user.first, path.replace(story.toString(), "bad"), input), 400, "VALIDATION_FAILED")
        error(call(user.first, path, """{"text":"${"x".repeat(2 * 1024 * 1024)}"}"""), 413, "PAYLOAD_TOO_LARGE")
        val request = HttpRequest.newBuilder(URI("http://127.0.0.1:$port$path")).header("Authorization", "Bearer ${token(user.first)}").header("Content-Type", "text/plain").PUT(HttpRequest.BodyPublishers.ofString(input)).build()
        error(client.send(request, HttpResponse.BodyHandlers.ofString()), 415, "UNSUPPORTED_MEDIA_TYPE")
        assertEquals(1, sql.queryForObject("SELECT version FROM app.list_item WHERE list_id=?", Int::class.java, list))
        val publication = UUID.randomUUID()
        val publicationList = UUID.randomUUID()
        sql.update("INSERT INTO app.publication(id,name,handle) VALUES(?,'합성 출판물',?)", publication, "fixture-$publication")
        sql.update("INSERT INTO app.story_list(id,owner_publication_id,kind,name,name_key,description) VALUES(?,?,'custom','출판물 목록','출판물 목록','')", publicationList, publication)
        fixtureItem(publicationList, story, 0)
        error(note(user.first, publicationList, story, itemIncarnation(publicationList, story), 1, "권한 없음"), 404, "RESOURCE_UNAVAILABLE")
    }

    /** Reading 항목과 차단된 원문의 자기 메모는 관리할 수 있고 공개 방문자에게만 현재 접근을 적용한다. */
    @Test
    fun noteReadingUnavailableAndPublicVisibility() {
        val user = member()
        val author = member()
        val story = story(author.second).first
        val reading = sql.queryForObject("SELECT id FROM app.story_list WHERE owner_user_id=? AND kind='reading'", UUID::class.java, user.second)!!
        val public = fixtureList(user.second)
        fixtureItem(reading, story, 0, "Reading 원문")
        fixtureItem(public, story, 0)
        val incarnation = itemIncarnation(public, story)
        body(note(user.first, public, story, incarnation, 1, "공개 메모"))
        assertEquals("공개 메모", body(call(null, "/v1/lists/$public/items?view=public"))["items"][0]["note"].asText())
        body(call(user.first, "/v1/me/blocks/${author.second}", """{"operationId":"${UUID.randomUUID()}","expectedVersion":0,"blocked":true}"""))
        val current = body(note(user.first, reading, story, itemIncarnation(reading, story), 1, "차단 뒤에도 관리"))["current"]["value"]["item"]
        assertEquals("unavailable", current["availability"].asText())
        assertTrue(current["story"].isNull)
        assertEquals("공개 메모", sql.queryForObject("SELECT note FROM app.list_item WHERE list_id=?", String::class.java, public))
        body(visibility(user.first, public, 1, "private"))
        error(call(null, "/v1/lists/$public/items?view=public"), 404, "RESOURCE_UNAVAILABLE")
        body(note(user.first, public, story, incarnation, 2, "비공개 자기 메모"))
    }

    /** 메모가 저장된 제거와 복구는 최신 원문을 보존하고 옛 incarnation 명령은 새 항목을 바꾸지 않는다. */
    @Test
    fun noteRemoveRestoreAndOldReplayPreserveNewIncarnation() {
        val user = member()
        val list = fixtureList(user.second)
        val story = story(user.second).first
        fixtureItem(list, story, 0)
        val incarnation = itemIncarnation(list, story)
        val operation = UUID.randomUUID()
        body(note(user.first, list, story, incarnation, 1, "최신 메모", operation))
        val lifetime = scope(user.first)
        val removal = UUID.fromString(body(remove(user.first, list, story, 1, incarnation, lifetime))["current"]["value"]["removalId"].asText())
        assertEquals("최신 메모", sql.queryForObject("SELECT note_snapshot FROM app.list_item_removal WHERE id=?", String::class.java, removal))
        error(note(user.first, list, story, incarnation, 2, "늦은 저장"), 409, "ITEM_CHANGED")
        val restored = body(restore(user.first, list, removal, lifetime))["current"]["value"]["item"]
        val replacement = UUID.fromString(restored["incarnation"].asText())
        assertNotEquals(incarnation, replacement)
        assertEquals("최신 메모", restored["note"].asText())
        body(note(user.first, list, story, replacement, 1, "새 수명 메모"))
        error(note(user.first, list, story, incarnation, 2, "옛 수명"), 409, "ITEM_CHANGED")
        val replay = body(note(user.first, list, story, incarnation, 1, "최신 메모", operation))
        assertTrue(replay["replayed"].asBoolean())
        assertEquals(2, replay["appliedVersion"].asInt())
        assertEquals("새 수명 메모", replay["current"]["value"]["item"]["note"].asText())
        assertEquals(null, sql.queryForMap("SELECT note_snapshot FROM app.list_item_removal WHERE id=?", removal)["note_snapshot"])
    }

    /** 같은 메모 명령과 충돌 입력은 실제 잠금 대기 뒤 각각 한 번만 승인된다. */
    @Test
    fun noteConcurrentReplayConflictAndCompareAndSet() {
        for (mode in listOf("same", "conflict", "version")) {
            val user = member()
            val list = fixtureList(user.second)
            val story = story(user.second).first
            fixtureItem(list, story, 0)
            val incarnation = itemIncarnation(list, story)
            val operation = UUID.randomUUID()
            val otherOperation = if (mode == "version") UUID.randomUUID() else operation
            val results = concurrent(user.second, listOf({ note(user.first, list, story, incarnation, 1, "하나", operation) }, { note(user.first, list, story, incarnation, 1, if (mode == "same") "하나" else "둘", otherOperation) }))
            if (mode == "same") {
                assertEquals(1, results.map { body(it) }.count { it["replayed"].asBoolean() })
            } else {
                assertEquals(1, results.count { it.statusCode() == 200 })
                error(results.single { it.statusCode() != 200 }, 409, if (mode == "conflict") "OPERATION_CONFLICT" else "ITEM_CHANGED")
            }
            assertEquals(2, sql.queryForObject("SELECT version FROM app.list_item WHERE list_id=?", Int::class.java, list))
            assertEquals(1, sql.queryForObject("SELECT count(*) FROM app.command_receipt WHERE actor_id=? AND command_kind='library.item.note'", Int::class.java, user.second))
        }
    }

    /** 메모와 제거의 확정 순서를 실제 잠금으로 고정하여 최신 snapshot과 늦은 저장 거절을 확인한다. */
    @Test
    fun noteAndRemovalSerializeBothDirections() {
        for (noteFirst in listOf(true, false)) {
            val user = member()
            val list = fixtureList(user.second)
            val story = story(user.second).first
            fixtureItem(list, story, 0, "이전")
            val incarnation = itemIncarnation(list, story)
            val lifetime = scope(user.first)

            /** 같은 수명의 메모 저장을 제거와 겹쳐 실행한다. */
            val write = { note(user.first, list, story, incarnation, 1, "최근") }

            /** 메모 독립 버전과 무관한 구성 CAS로 제거한다. */
            val erase = { remove(user.first, list, story, 1, incarnation, lifetime) }
            val results = ordered(if (noteFirst) "list_item" else "list_item_removal", if (noteFirst) "UPDATE" else "INSERT", "", if (noteFirst) write else erase, if (noteFirst) erase else write)
            body(results.first)
            if (noteFirst) body(results.second) else error(results.second, 409, "ITEM_CHANGED")
            assertEquals(if (noteFirst) "최근" else "이전", sql.queryForObject("SELECT note_snapshot FROM app.list_item_removal WHERE list_id=?", String::class.java, list))
            assertEquals(0, count("app.list_item", "list_id", list))
        }
    }

    /** 메모 실패는 원본과 승인 버전을 되돌리고 상한에서도 기존 성공은 재확인할 수 있다. */
    @Test
    fun noteRollbackCeilingsAndDeletedReplay() {
        val user = member()
        val list = fixtureList(user.second)
        val story = story(user.second).first
        fixtureItem(list, story, 0, "보존")
        val incarnation = itemIncarnation(list, story)
        val operation = UUID.randomUUID()
        val before = sql.queryForMap("SELECT * FROM app.list_item WHERE list_id=?", list)
        val originalList = sql.queryForMap("SELECT * FROM app.story_list WHERE id=?", list)
        failReceipt { note(user.first, list, story, incarnation, 1, "실패", operation) }
        assertEquals(before, sql.queryForMap("SELECT * FROM app.list_item WHERE list_id=?", list))
        assertEquals(originalList, sql.queryForMap("SELECT * FROM app.story_list WHERE id=?", list))
        assertEquals(0, sql.queryForObject("SELECT count(*) FROM app.command_receipt WHERE actor_id=? AND operation_id=?", Int::class.java, user.second, operation))
        body(note(user.first, list, story, incarnation, 1, "성공", operation))
        sql.update("UPDATE app.list_item SET version=9007199254740990 WHERE list_id=?", list)
        sql.update("UPDATE app.story_list SET composition_version=9007199254740991 WHERE id=?", list)
        body(note(user.first, list, story, incarnation, 9007199254740990, "상한"))
        error(note(user.first, list, story, incarnation, 9007199254740991, "상한"), 409, "VERSION_EXHAUSTED")
        assertTrue(body(note(user.first, list, story, incarnation, 1, "성공", operation))["replayed"].asBoolean())
        sql.update("UPDATE app.list_item SET version=1 WHERE list_id=?", list)
        sql.update("UPDATE app.story_list SET version=9007199254740990 WHERE id=?", list)
        body(note(user.first, list, story, incarnation, 1, "목록 상한"))
        error(note(user.first, list, story, incarnation, 2, "목록 상한"), 409, "VERSION_EXHAUSTED")
        sql.update("UPDATE app.story_list SET version=2,composition_version=1 WHERE id=?", list)
        body(deleteList(user.first, list, 2))
        assertEquals("deleted", body(note(user.first, list, story, incarnation, 1, "성공", operation))["current"]["status"].asText())
        error(note(user.first, list, story, incarnation, 2, "새 명령"), 404, "RESOURCE_UNAVAILABLE")
    }

    /** 실제 메모 요청은 정규 문자열과 기대 항목 수명을 그대로 전송한다. */
    private fun note(subject: UUID, list: UUID, story: UUID, incarnation: UUID, expected: Long, text: String, operation: UUID = UUID.randomUUID()): HttpResponse<String> = call(subject, "/v1/lists/$list/items/$story/note", mapper.writeValueAsString(mapOf("operationId" to operation, "incarnation" to incarnation, "expectedItemVersion" to expected, "text" to text)))

    /** 별도 연결에서 현재 저장된 항목 수명을 읽어 HTTP 요청과 대조한다. */
    private fun itemIncarnation(list: UUID, story: UUID): UUID = sql.queryForObject("SELECT incarnation FROM app.list_item WHERE list_id=? AND story_id=?", UUID::class.java, list, story)!!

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

    /** 각 시험의 시작 상태만 합성으로 준비하고 변경은 제품 HTTP로 검증한다. */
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

    /** 요청 도착 여유를 두되 실제 PostgreSQL 잠금 대기가 관측된 경우에만 통과한다. */
    private fun awaitLocks(connection: java.sql.Connection, expected: Int) {
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5)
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
                "app.visit-context.active-key-id" to "test", "app.visit-context.keys.test" to java.util.Base64.getEncoder().encodeToString(visitKey),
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
        if (code in setOf("COMPOSITION_CHANGED", "ITEM_CHANGED", "VERSION_CONFLICT", "PUBLIC_SCOPE_CHANGED", "PASSAGE_CHANGED", "HISTORY_BOUNDARY_CHANGED")) assertEquals("reload", value["retry"].asText())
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
        val historyQuery = if (response.statusCode() == 200 && (path.substringBefore('?') == "/v1/me/reading-history" || path.startsWith("/v1/discussions/") || path.startsWith("/v1/responses/"))) {
            path.substringAfter('?', "").split('&').filter { it.isNotEmpty() }.associate { entry ->
                val name = entry.substringBefore('=')
                val value = entry.substringAfter('=')
                name to when (name) {
                    "cursor" -> "redacted"
                    "limit" -> value.toLong()
                    "preview" -> value.toBooleanStrict()
                    "storyIds" -> value.split(',')
                    else -> value
                }
            }
        } else {
            null
        }
        observations.add(mapOf("query" to historyQuery, "path" to path.substringBefore('?'), "method" to method.lowercase(), "status" to response.statusCode(), "request" to input?.let { runCatching { redactedHistory(mapper.readTree(it)) }.getOrNull() }, "commandHeaders" to headers.filterKeys { it in setOf("Idempotency-Key", "X-Expected-Version", "X-Expected-Collection-Version", "X-Expected-Boundary-Version", "X-Expected-Clear-Generation") }, "response" to redactedHistory(mapper.readTree(response.body()))))
        return response
    }
}

/** 목록과 기존 업무 모듈을 제품과 동일한 방향으로 연결한다. */
@SpringBootConfiguration
@EnableAutoConfiguration
@org.springframework.context.annotation.Import(com.kostolany.reading.ReadingJdbcObservation::class)
@ComponentScan("com.kostolany.server.collections", "com.kostolany.server.reading", "com.kostolany.server.sharing", "com.kostolany.server.content", "com.kostolany.server.account", "com.kostolany.server.assets", "com.kostolany.server.library", "com.kostolany.server.shared", "com.kostolany.server.catalog", "com.kostolany.server.community", "com.kostolany.server.discovery", "com.kostolany.server.membership", "com.kostolany.server.onboarding")
@ConfigurationPropertiesScan("com.kostolany.server")
class LibraryTestApplication
