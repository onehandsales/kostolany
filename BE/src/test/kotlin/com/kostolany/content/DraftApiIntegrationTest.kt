package com.kostolany.content

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.databind.node.ArrayNode
import com.fasterxml.jackson.databind.node.ObjectNode
import com.kostolany.foundation.IsolatedDatabase
import com.kostolany.reading.ReadingJdbcObservation
import com.kostolany.reading.ReadingTestApplication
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
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.springframework.boot.builder.SpringApplicationBuilder
import org.springframework.boot.web.servlet.context.ServletWebServerApplicationContext
import org.springframework.jdbc.core.JdbcTemplate
import java.io.File
import java.net.InetSocketAddress
import java.net.URI
import java.net.URLEncoder
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.file.Files
import java.nio.file.Path
import java.security.SecureRandom
import java.sql.Connection
import java.sql.Statement
import java.time.Duration
import java.time.Instant
import java.util.Base64
import java.util.Date
import java.util.UUID
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import java.util.concurrent.locks.LockSupport

/** 제품 초안 경로를 실제 Spring 서버와 전용 PostgreSQL로 검증한다. */
@Tag("integration")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class DraftApiIntegrationTest {
    private val mapper = ObjectMapper()
    private val client = HttpClient.newHttpClient()
    private val key = RSAKeyGenerator(2048).keyID("draft-test").generate()
    private val jwks = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    private val issuer = "http://127.0.0.1:${jwks.address.port}/auth/v1"
    private val observations = ConcurrentLinkedQueue<Map<String, Any?>>()
    private lateinit var database: IsolatedDatabase
    private lateinit var sql: JdbcTemplate
    private lateinit var app: ServletWebServerApplicationContext

    /** 고정 migration과 runtime 역할을 사용하고 Spring과 JWKS의 loopback 바인딩을 확인한다. */
    @BeforeAll
    fun start() {
        jwks.createContext("/auth/v1/keys") { exchange ->
            val bytes = JWKSet(key.toPublicJWK()).toString().toByteArray()
            exchange.responseHeaders.set("Content-Type", "application/json")
            exchange.sendResponseHeaders(200, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        jwks.start()
        try {
            database = IsolatedDatabase()
            database.install()
            sql = JdbcTemplate(database.runtime)
            val db = database.runtimeProperties()
            app = SpringApplicationBuilder(ReadingTestApplication::class.java, PublishingFingerprintProbe::class.java).profiles("test").properties(
                mapOf(
                    "app.database.url" to db.url, "app.database.username" to db.username, "app.database.password" to db.password,
                    "app.auth.issuer" to issuer, "app.auth.jwks" to "$issuer/keys",
                    "app.auth.audience" to "authenticated", "app.auth.algorithms" to "RS256",
                    "app.auth-user.publishable-key" to "sb_publishable_synthetic",
                    "app.pagination.signing-key" to Base64.getEncoder().encodeToString(SecureRandom().generateSeed(32)),
                    "app.reading.bundle-keys" to "synthetic/avatar",
                ),
            ).run("--server.port=0", "--server.address=127.0.0.1") as ServletWebServerApplicationContext
            val protocol = (app.webServer as org.springframework.boot.web.embedded.tomcat.TomcatWebServer).tomcat.connector.protocolHandler as org.apache.coyote.AbstractProtocol<*>
            assertEquals("127.0.0.1", protocol.address.hostAddress)
            assertEquals(app.webServer.port, protocol.localPort)
            println("Draft endpoints: Spring=127.0.0.1:${protocol.localPort} JWKS=127.0.0.1:${jwks.address.port}")
        } catch (failure: Throwable) {
            stop()
            throw failure
        }
    }

    /** 이 시험에서 생성한 서버·JWKS·DB만 정리한다. */
    @AfterAll
    fun stop() {
        try {
            if (observations.isNotEmpty()) verifyOpenApi()
        } finally {
            if (::app.isInitialized) app.close()
            jwks.stop(0)
            if (::database.isInitialized) database.close()
        }
    }

    /** 인증과 원시 UTF-16 입력을 확인하고 편집기의 리터럴 검색 규칙을 대조한다. */
    @Test
    fun mentionCandidatesValidateInputAndSearchPublicFields() {
        val (subject, _) = member()
        val (_, writer) = member()
        val endpoint = "/v1/mention-candidates"
        val path = "$endpoint?q=alias01"
        val name = "멘션별칭 Étoile 🚀 %_"
        sql.update("UPDATE app.profile SET name=?,bio='비공개검색근거',public_metadata=?::jsonb WHERE user_id=?", name, """{"handle":"Alias-0.1"}""", writer)
        publishingPublication("Mention Publication Alias01")
        val before = draftListStorageFingerprint()
        val notifications = sql.queryForObject("SELECT count(*) FROM app.notification", Int::class.java)

        expect(call(path), 401, "AUTH_REQUIRED")
        expect(call(path, bearer = "invalid"), 401, "AUTH_INVALID")
        expect(call(path, bearer = token(subject, "service_role")), 401, "AUTH_INVALID")
        expect(call(path, UUID.randomUUID()), 409, "ACCOUNT_NOT_INITIALIZED")
        expect(call(endpoint, subject), 400, "QUERY_REQUIRED")
        expect(call("$endpoint?q=", subject), 400, "QUERY_REQUIRED")
        for (query in listOf("alias 01", "\u00a0alias", "alias\ufeff", "alias\n01", "@alias", "🚀".repeat(51))) {
            val response = call("$endpoint?q=${encoded(query)}", subject)
            expect(response, 400, "VALIDATION_FAILED")
            assertEquals("/query/q", mapper.readTree(response.body())["fieldErrors"][0]["path"].asText())
        }
        for (query in listOf("q=a&q=b", "q=a&actor=$writer", "q=a&limit=0", "q=a&limit=101", "q=a&limit=1&limit=2")) {
            expect(call("$endpoint?$query", subject), 400, "VALIDATION_FAILED")
        }
        for (cursor in listOf("", "tampered")) expect(call("$path&cursor=$cursor", subject), 400, "INVALID_CURSOR")
        expect(call(path, subject, input = "{}"), 400, "VALIDATION_FAILED")
        for (query in listOf("Alias.01", "éTOILE", "멘션별칭", "🚀", "%_")) {
            assertEquals(listOf(writer.toString()), mentionIds(ok(call("$endpoint?q=${encoded(query)}", subject))))
        }
        for (query in listOf("etoile", "e\u0301toile", "_X", "hidden", "비공개검색근거", "Publication", "🚀".repeat(50))) {
            assertEquals(emptyList<String>(), mentionIds(ok(call("$endpoint?q=${encoded(query)}", subject))))
        }
        val punctuation = ok(call("$endpoint?q=.-&limit=100", subject))
        assertTrue(punctuation["items"].size() >= 2)
        assertEquals(ok(call(path, subject))["catalogVersion"], punctuation["catalogVersion"])
        assertEquals(listOf(writer.toString()), mentionIds(ok(call(path, subject))))
        assertEquals(before, draftListStorageFingerprint())
        assertEquals(notifications, sql.queryForObject("SELECT count(*) FROM app.notification", Int::class.java))
    }

    /** 공개 프로필과 배치의 전체 지문을 요청 문맥 및 실제 읽기 스냅샷에 결속한다. */
    @Test
    fun mentionCandidatesPageAndInvalidateOnConcurrentChanges() {
        val (subject, _) = member()
        val (other, older) = member()
        val (_, tieA) = member()
        val (_, tieB) = member()
        val (_, earlyPlacement) = member()
        val (_, latePlacement) = member()
        val (_, unrelated) = member()
        val endpoint = "/v1/mention-candidates"
        val path = "$endpoint?q=pagewriter24&limit=1"
        for (writer in listOf(older, tieA, tieB, earlyPlacement, latePlacement)) {
            val joined = if (writer == older) "2026-01-01" else "2026-02-01"
            sql.update("UPDATE app.app_user SET created_at=?::timestamptz WHERE id=?", joined, writer)
            sql.update("UPDATE app.profile SET name='PageWriter24 같은 이름',public_metadata=?::jsonb WHERE user_id=?", """{"handle":"same-handle24"}""", writer)
        }
        val photo = asset(earlyPlacement, "profile")
        sql.update("UPDATE app.profile SET photo_asset_id=? WHERE user_id=?", photo, earlyPlacement)
        sql.update("UPDATE app.profile SET public_metadata='{}'::jsonb WHERE user_id=?", older)
        mentionPlacement(earlyPlacement, 24001)
        mentionPlacement(latePlacement, 24002)

        val first = ok(call(path, subject))
        assertEquals(photo.toString(), first["items"][0]["photoAssetId"].asText())
        val cursor = first["nextCursor"].asText()
        assertFalse(String(Base64.getUrlDecoder().decode(cursor.substringBefore('.')), Charsets.UTF_8).contains("pagewriter24"))
        val (second, third, fourth, last) = (1..4).runningFold(first) { page, _ -> ok(call("$path&cursor=${page["nextCursor"].asText()}", subject)) }.drop(1)
        val pages = listOf(first, second, third, fourth, last)
        assertEquals(listOf(earlyPlacement, latePlacement, older).map(UUID::toString) + listOf(tieA.toString(), tieB.toString()).sorted(), pages.flatMap(::mentionIds))
        assertEquals(1, pages.map { it["catalogVersion"] }.distinct().size)
        assertEquals(older.toString(), third["items"][0]["handle"].asText())
        assertTrue(third["items"][0]["photoAssetId"].isNull)
        assertTrue(last["nextCursor"].isNull)

        val next = "$path&cursor=$cursor"
        val signature = cursor.substringAfter('.')
        val alteredSignature = (if (signature.first() == 'A') 'B' else 'A') + signature.drop(1)
        expect(call("$path&cursor=${cursor.substringBefore('.')}.$alteredSignature", subject), 400, "INVALID_CURSOR")
        expect(call(next, other), 400, "INVALID_CURSOR")
        expect(call(next.replace("pagewriter24", "PAGEWRITER24"), subject), 400, "INVALID_CURSOR")
        expect(call(next.replace("limit=1", "limit=2"), subject), 400, "INVALID_CURSOR")
        expect(call("/v1/publishing/topics?q=pagewriter24&limit=1&cursor=$cursor", subject), 400, "INVALID_CURSOR")
        val beforeChange = afterAccountRead("SELECT p.user_id,p.name,p.public_metadata", { call(next, subject) }) {
            admin("UPDATE app.profile SET name='검색 밖 프로필 변경',version=version+1 WHERE user_id='$unrelated'")
        }
        assertEquals(second, ok(beforeChange))
        assertEquals("검색 밖 프로필 변경", sql.queryForObject("SELECT name FROM app.profile WHERE user_id=?", String::class.java, unrelated))
        expect(call(next, subject), 409, "CATALOG_CHANGED", "reload")

        val current = ok(call(path, subject))
        val currentNext = "$path&cursor=${current["nextCursor"].asText()}"
        val beforeReorder = afterAccountRead("SELECT id,target_kind,coalesce", { call(currentNext, subject) }) {
            admin("UPDATE app.discovery_placement SET position=24000,version=version+1 WHERE writer_id='$latePlacement' AND slot='mention_directory'")
        }
        assertEquals(listOf(latePlacement.toString()), mentionIds(ok(beforeReorder)))
        assertEquals(24000, sql.queryForObject("SELECT position FROM app.discovery_placement WHERE writer_id=? AND slot='mention_directory'", Int::class.java, latePlacement))
        expect(call(currentNext, subject), 409, "CATALOG_CHANGED", "reload")
        assertEquals(listOf(latePlacement.toString()), mentionIds(ok(call(path, subject))))

        try {
            admin("REVOKE SELECT ON app.profile FROM foundation_runtime")
            expect(call(path, subject), 503, "WRITE_RETRY_REQUIRED", "later")
        } finally {
            admin("GRANT SELECT ON app.profile TO foundation_runtime")
        }
        ok(call(path, subject))
    }

    /** 실제 프로필 사진 제거가 겹쳐도 진행 중인 멘션 페이지와 새 사전의 표시를 일관되게 반환한다. */
    @Test
    fun mentionCandidatesRefreshAfterCommittedProfilePhotoRemoval() {
        val (subject, firstWriter) = member()
        val (editor, secondWriter) = member()
        val name = "PhotoReviewMention24"
        val photo = asset(secondWriter, "profile")
        sql.update("UPDATE app.profile SET name=? WHERE user_id IN (?,?)", name, firstWriter, secondWriter)
        sql.update("UPDATE app.profile SET photo_asset_id=? WHERE user_id=?", photo, secondWriter)
        mentionPlacement(firstWriter, 24009)
        mentionPlacement(secondWriter, 24010)
        val path = "/v1/mention-candidates?q=photoreviewmention24&limit=1"
        val first = ok(call(path, subject))
        assertEquals(listOf(firstWriter.toString()), mentionIds(first))
        val next = "$path&cursor=${first["nextCursor"].asText()}"
        val removingPhoto = mapper.createObjectNode().put("operationId", UUID.randomUUID().toString()).put("expectedVersion", 1)
            .put("name", name).put("bio", "").putNull("photoAssetId")
        removingPhoto.putArray("pronouns")

        val inFlight = afterAccountRead("SELECT p.user_id,p.name,p.public_metadata", { call(next, subject) }) {
            val changed = ok(call("/v1/me/profile", editor, method = "PUT", input = removingPhoto.toString()))["current"]
            assertEquals(2, changed["version"].asInt())
            assertTrue(changed["photoAssetId"].isNull)
            assertEquals(null, sql.queryForObject("SELECT photo_asset_id FROM app.profile WHERE user_id=?", UUID::class.java, secondWriter))
        }
        val oldPage = ok(inFlight)
        assertEquals(first["catalogVersion"], oldPage["catalogVersion"])
        assertEquals(listOf(secondWriter.toString()), mentionIds(oldPage))
        assertEquals(photo.toString(), oldPage["items"][0]["photoAssetId"].asText())
        expect(call(next, subject), 409, "CATALOG_CHANGED", "reload")

        val fresh = ok(call(path, subject))
        assertFalse(first["catalogVersion"] == fresh["catalogVersion"])
        assertEquals(mentionIds(first), mentionIds(fresh))
        val last = ok(call("$path&cursor=${fresh["nextCursor"].asText()}", subject))
        assertEquals(mentionIds(oldPage), mentionIds(last))
        assertTrue(last["items"][0]["photoAssetId"].isNull)
        assertTrue(last["nextCursor"].isNull)
    }

    /** 멘션 사전 배치에 합성 공개 작가를 기존 제약과 함께 추가한다. */
    private fun mentionPlacement(writer: UUID, position: Int) {
        sql.update("INSERT INTO app.discovery_placement(id,context_kind,slot,target_kind,writer_id,position) VALUES(?,'global','mention_directory','writer',?,?)", UUID.randomUUID(), writer, position)
    }

    /** 멘션 응답에서 같은 이름의 작가를 UUID로 구별한다. */
    private fun mentionIds(page: JsonNode): List<String> = page["items"].map { it["writerId"].asText() }

    /** 후보의 공개 표시가 기존 초안에 저장되고 발행 후에는 같은 작가의 현재 신원으로 이어지는지 확인한다. */
    @Test
    fun mentionCandidateFlowsThroughSnapshotAndPublication() {
        val (subject, _) = member()
        val (_, writer) = member()
        sql.update("UPDATE app.profile SET name='편집후보24',public_metadata=?::jsonb WHERE user_id=?", """{"handle":""}""", writer)
        val query = "/v1/mention-candidates?q="
        val notifications = sql.queryForMap("SELECT (SELECT count(*) FROM app.notification) AS notifications,(SELECT count(*) FROM app.outbox_event) AS events")
        val candidate = ok(call(query + encoded("편집후보24"), subject))["items"].single()
        assertEquals(writer.toString(), candidate["writerId"].asText())
        assertEquals(writer.toString(), candidate["handle"].asText())
        val prefix = "🚀앞 "
        val name = candidate["name"].asText()
        val doc = document(body = "$prefix$name 뒤")
        val mention = doc.withArray("mentions").addObject().put("start", prefix.length).put("end", prefix.length + name.length)
        mention.putObject("target").put("id", candidate["writerId"].asText()).put("name", name).put("handle", candidate["handle"].asText())
        val draft = UUID.randomUUID()
        assertEquals(doc, ok(save(subject, draft, command(doc = doc)))["current"]["document"])
        val offsets = mapOf("mentioned_user_id" to writer, "start_offset" to 4, "end_offset" to 4 + name.length)
        val referenceFields = "SELECT mentioned_user_id,start_offset,end_offset FROM app.document_reference"
        assertEquals(offsets, sql.queryForMap("$referenceFields WHERE draft_id=?", draft))

        sql.update("UPDATE app.profile SET name='현재후보24',public_metadata=?::jsonb,version=version+1 WHERE user_id=?", """{"handle":"current-handle24"}""", writer)
        assertTrue(ok(call(query + encoded(name), subject))["items"].isEmpty)
        val current = ok(call(query + "currenthandle24", subject))["items"].single()
        assertEquals(candidate["writerId"], current["writerId"])
        assertEquals("현재후보24", current["name"].asText())
        assertEquals(doc, ok(call("/v1/me/drafts/$draft", subject))["document"])
        expect(save(subject, UUID.randomUUID(), command(doc = doc)), 400, "MENTION_TARGET_CHANGED")
        val updated = doc.deepCopy().put("version", 1).put("title", "멘션이 포함된 발행 원문")
        assertEquals(updated, ok(save(subject, draft, command(1, updated)))["current"]["document"])
        assertEquals(offsets, sql.queryForMap("$referenceFields WHERE draft_id=?", draft))
        assertEquals(notifications, sql.queryForMap("SELECT (SELECT count(*) FROM app.notification) AS notifications,(SELECT count(*) FROM app.outbox_event) AS events"))

        val input = command(2, updated)
        val published = ok(publishDraft(subject, draft, input), 201)
        val story = published["storyId"].asText()
        val revision = UUID.fromString(published["revisionId"].asText())
        val outcome = ok(call("/v1/me/drafts/$draft/publications/${input["operationId"].asText()}", subject))
        assertEquals("committed", outcome["state"].asText())
        assertEquals(updated, outcome["result"]["document"])
        assertEquals(offsets, sql.queryForMap("$referenceFields WHERE revision_id=?", revision))
        assertEquals(0, sql.queryForObject("SELECT count(*) FROM app.document_reference WHERE draft_id=?", Int::class.java, draft))
        val body = ok(call("/v1/stories/$story"))["body"]["document"]
        assertEquals(updated, body)
        val identity = ok(call("/v1/identities/writer/${body["mentions"][0]["target"]["id"].asText()}"))["identity"]
        assertEquals(candidate["writerId"], identity["id"])
        assertEquals(current["name"], identity["name"])
    }

    /** 소량 사전과 대표 사전의 기본·최대·후속 페이지를 실제 SQL과 응답 크기로 대조한다. */
    @Test
    fun mentionCandidatesMeasureDirectoryAndPages() {
        val (subject, writer) = member()
        val base = "/v1/mention-candidates?q=metricmention24"
        sql.update("UPDATE app.profile SET name='MetricMention24 reader' WHERE user_id=?", writer)
        val small = sql.queryForMap("SELECT (SELECT count(*) FROM app.profile) AS profiles,(SELECT count(*) FROM app.discovery_placement WHERE slot='mention_directory') AS placements")
        val metrics = mutableMapOf<String, Map<String, Any>>()
        assertEquals(listOf(writer.toString()), mentionIds(measureMentions("small", base, subject, metrics)))

        admin(
            """
            WITH inserted_auth AS (
                INSERT INTO auth.users(id)
                SELECT ('24000000-0000-4000-8000-' || lpad(to_hex(n),12,'0'))::uuid FROM generate_series(1,1200) n RETURNING id
            ), inserted_members AS (
                INSERT INTO app.app_user(id,auth_subject,created_at)
                SELECT ('24010000' || substring(id::text from 9))::uuid,id,'2026-03-01'::timestamptz FROM inserted_auth RETURNING id
            )
            INSERT INTO app.profile(user_id,name,public_metadata)
            SELECT id,CASE WHEN get_byte(uuid_send(id),15)%3=0 THEN 'Unmatched writer ' ELSE 'MetricMention24 ' END || right(id::text,4),
                   CASE WHEN get_byte(uuid_send(id),15)%5=0 THEN '{}'::jsonb ELSE jsonb_build_object('handle','metric-' || right(id::text,4)) END
              FROM inserted_members;
            INSERT INTO app.discovery_placement(id,context_kind,slot,target_kind,writer_id,position)
            SELECT ('24020000-0000-4000-8000-' || lpad(to_hex(n),12,'0'))::uuid,'global',
                   CASE WHEN n<=240 THEN 'mention_directory' ELSE 'suggested_writers' END,'writer',
                   ('24010000-0000-4000-8000-' || lpad(to_hex(n),12,'0'))::uuid,25000+n FROM generate_series(1,720) n;
            ANALYZE app.profile; ANALYZE app.app_user; ANALYZE app.discovery_placement;
            """.trimIndent(),
        )
        val default = measureMentions("default20", base, subject, metrics)
        val maximum = measureMentions("maximum100", "$base&limit=100", subject, metrics)
        val next = measureMentions("next100", "$base&limit=100&cursor=${maximum["nextCursor"].asText()}", subject, metrics)
        assertEquals(20, mentionIds(default).size)
        assertEquals(100, mentionIds(maximum).size)
        assertEquals(100, mentionIds(next).size)
        assertEquals(mentionIds(default), mentionIds(maximum).take(20))
        assertTrue(mentionIds(maximum).intersect(mentionIds(next).toSet()).isEmpty())
        assertEquals(maximum["catalogVersion"], next["catalogVersion"])

        val environment = sql.queryForMap(
            """
            SELECT current_database() AS database,current_user AS role,current_setting('server_version') AS version,
                   current_setting('server_encoding') AS encoding,(SELECT count(*) FROM app.profile) AS profiles,
                   (SELECT count(*) FROM app.profile WHERE name LIKE 'MetricMention24%') AS matches,
                   (SELECT count(*) FROM app.discovery_placement WHERE context_kind='global' AND slot='mention_directory') AS placements,
                   (SELECT count(*) FROM app.discovery_placement) AS all_placements,
                   pg_relation_size('app.db_cat_05_ix_31') AS placement_index_bytes,
                   has_table_privilege(current_user,'app.profile','SELECT') AND has_table_privilege(current_user,'app.discovery_placement','SELECT') AS directory_read,
                   has_schema_privilege(current_user,'app','CREATE') AS app_create,has_schema_privilege(current_user,'auth','USAGE') AS auth_usage
            """.trimIndent(),
        )
        assertEquals(true, environment["directory_read"])
        assertEquals(false, environment["app_create"])
        assertEquals(false, environment["auth_usage"])
        val output = Path.of(System.getProperty("project.root"), "build", "reports", "mention-stage7", "measurement.json")
        Files.createDirectories(output.parent)
        mapper.writerWithDefaultPrettyPrinter().writeValue(output.toFile(), mapOf("environment" to environment, "small" to small, "requests" to metrics))
    }

    /** 실제 요청에서 성공한 조회를 포착하고 두 사전 SQL을 전용 읽기 연결에서 설명한다. */
    private fun measureMentions(label: String, path: String, subject: UUID, metrics: MutableMap<String, Map<String, Any>>): JsonNode {
        val calls = ConcurrentLinkedQueue<Pair<String, Array<*>>>()
        val fingerprint = ConcurrentLinkedQueue<Long>()
        val reading = ReadingJdbcObservation.afterSuccessfulQuery.compareAndSet(null) { statement, args ->
            calls.add(statement to (args.lastOrNull() as? Array<*> ?: emptyArray<Any>()))
        }
        check(reading)
        val attempts = ReadingJdbcObservation.queries.get()
        val started = System.nanoTime()
        val response = try {
            check(PublishingFingerprintProbe.elapsed.compareAndSet(null) { fingerprint.add(it) })
            call(path, subject)
        } finally {
            ReadingJdbcObservation.afterSuccessfulQuery.set(null)
            PublishingFingerprintProbe.elapsed.set(null)
        }
        val elapsed = System.nanoTime() - started
        val page = ok(response)
        val attempted = ReadingJdbcObservation.queries.get() - attempts
        assertEquals(3, attempted)
        assertEquals(attempted, calls.size)
        assertEquals(1, fingerprint.size)
        val plans = mapOf("profiles" to "SELECT p.user_id,p.name,p.public_metadata", "placements" to "SELECT id,target_kind,coalesce").mapValues { (_, prefix) ->
            val (statement, args) = calls.single { it.first.startsWith(prefix) }
            database.runtime.connection.use { connection ->
                connection.isReadOnly = true
                connection.prepareStatement("EXPLAIN (ANALYZE, BUFFERS, FORMAT JSON) $statement").use { query ->
                    args.forEachIndexed { index, value -> query.setObject(index + 1, value) }
                    query.executeQuery().use { rows ->
                        check(rows.next())
                        mapper.readTree(rows.getString(1)).single()
                    }
                }
            }
        }
        metrics[label] = mapOf(
            "items" to page["items"].size(),
            "queryAttempts" to attempted,
            "successfulQueries" to calls.size,
            "bodyBytes" to response.body().toByteArray(Charsets.UTF_8).size,
            "fingerprintNanos" to fingerprint.single(),
            "clientNanos" to elapsed,
            "explain" to plans,
        )
        return page
    }

    /** 발행본과 종결된 초안이 같은 확정 결과를 유지하고 사진 및 멘션 참조를 이전하는지 검증한다. */
    @Test
    fun publishStoredDocumentAndReplay() {
        val (subject, actor) = member()
        val (other, mentioned) = member()
        sql.update("UPDATE app.profile SET name='작가',public_metadata=?::jsonb WHERE user_id=?", """{"handle":"author"}""", mentioned)
        val image = asset(actor)
        val first = topic(42_010)
        val second = topic(42_011)
        val publication = publishingPublication("Publication for a stored draft")
        grantPublishing(actor, publication)
        val doc = pictured(image, mentioned).put("title", "  공개 원문  ")
        val options = publishing(listOf(second, first), publication)
        val draft = UUID.randomUUID()
        val saved = command(doc = doc, options = options)
        ok(save(subject, draft, saved))
        val input = command(1, doc, options)
        sql.update("UPDATE app.profile SET name='나중 이름' WHERE user_id=?", mentioned)

        val firstResult = ok(publishDraft(subject, draft, input), 201)
        val story = UUID.fromString(firstResult["storyId"].asText())
        val revision = UUID.fromString(firstResult["revisionId"].asText())
        assertFalse(firstResult["replayed"].asBoolean())
        assertEquals(draft.toString(), firstResult["draftId"].asText())
        assertEquals(actor.toString(), firstResult["ownerId"].asText())
        assertEquals(1, firstResult["sourceStoredVersion"].asInt())
        assertEquals(2, firstResult["terminalStoredVersion"].asInt())
        assertEquals(doc, firstResult["document"])
        assertEquals(options, firstResult["publishing"])
        assertEquals(0, sql.queryForObject("SELECT count(*) FROM app.document_reference WHERE draft_id=?", Int::class.java, draft))
        assertEquals(2, sql.queryForObject("SELECT count(*) FROM app.document_reference WHERE revision_id=?", Int::class.java, revision))
        assertEquals(listOf(second, first), sql.queryForList("SELECT topic_id FROM app.story_topic WHERE story_id=? ORDER BY position", UUID::class.java, story))
        assertEquals(1, sql.queryForObject("SELECT count(*) FROM app.story s JOIN app.published_revision r ON r.story_id=s.id AND r.id=s.current_revision_id JOIN app.publish_receipt p ON p.revision_id=r.id JOIN app.draft d ON d.id=p.draft_id WHERE s.id=? AND s.published_at=r.created_at AND s.published_at=p.published_at AND p.published_at=d.terminal_at AND d.document IS NULL AND d.publication_id IS NULL AND octet_length(r.content_hash)=32", Int::class.java, story))

        sql.update("UPDATE app.publication_write_access SET active=false WHERE user_id=? AND publication_id=?", actor, publication)
        val reordered = mapper.readTree("""{"publishing":$options,"document":$doc,"expectedStoredVersion":1,"operationId":${input["operationId"]}}""") as ObjectNode
        assertEquals((firstResult as ObjectNode).deepCopy().put("replayed", true), ok(publishDraft(subject, draft, reordered)))
        val changed = input.deepCopy()
        (changed["document"] as ObjectNode).put("title", "다른 원문")
        expect(publishDraft(subject, draft, changed), 409, "OPERATION_CONFLICT")
        val otherDraft = UUID.randomUUID()
        ok(save(subject, otherDraft, command()))
        expect(publishDraft(subject, otherDraft, input), 409, "OPERATION_CONFLICT")
        expect(publishDraft(other, draft, input), 404, "RESOURCE_NOT_FOUND")
        val duplicate = publishDraft(subject, draft, command(1, doc, options))
        expect(duplicate, 409, "DRAFT_ALREADY_PUBLISHED", "checkOperation")
        assertEquals(story.toString(), mapper.readTree(duplicate.body())["existingStoryId"].asText())
        assertEquals(1, sql.queryForObject("SELECT count(*) FROM app.story WHERE author_id=?", Int::class.java, actor))
    }

    /** 발행 입력과 저장본의 버전·내용·옵션·현재 자격을 각각 거절한다. */
    @Test
    fun publishRejectsInvalidOrUnsavedInput() {
        val (subject, actor) = member()
        val draft = UUID.randomUUID()
        val path = "/v1/me/drafts/$draft/publications"
        val doc = document()
        val publication = publishingPublication("Revoked before publication")
        val topic = topic(42_012)
        grantPublishing(actor, publication)
        val options = publishing(listOf(topic), publication)
        val input = command(1, doc, options)
        ok(save(subject, draft, command(doc = doc, options = options)))
        expect(call(path, method = "POST", input = input.toString()), 401, "AUTH_REQUIRED")
        expect(call(path, bearer = "invalid", method = "POST", input = input.toString()), 401, "AUTH_INVALID")
        expect(publishDraft(UUID.randomUUID(), draft, input), 409, "ACCOUNT_NOT_INITIALIZED")
        expect(call("$path?ownerId=$actor", subject, method = "POST", input = input.toString()), 400, "VALIDATION_FAILED")
        expect(call("/v1/me/drafts/invalid/publications", subject, method = "POST", input = input.toString()), 400, "VALIDATION_FAILED")
        expect(call(path, subject, method = "POST", input = input.toString(), headers = mapOf("Content-Type" to "text/plain")), 415, "UNSUPPORTED_MEDIA_TYPE")
        expect(call(path, subject, method = "POST", input = " ".repeat(2 * 1024 * 1024 + 1)), 413, "PAYLOAD_TOO_LARGE")
        for (field in listOf("operationId", "expectedStoredVersion", "document", "publishing")) {
            val missing = input.deepCopy()
            missing.remove(field)
            expect(publishDraft(subject, draft, missing), 400, "VALIDATION_FAILED")
            expect(publishDraft(subject, draft, input.deepCopy().putNull(field)), 400, "VALIDATION_FAILED")
        }
        expect(publishDraft(subject, draft, input.deepCopy().put("authorName", "위조")), 400, "VALIDATION_FAILED")
        expect(call(path, subject, method = "POST", input = """{"expectedStoredVersion":1,${input.toString().drop(1)}"""), 400, "VALIDATION_FAILED")
        expect(publishDraft(subject, draft, input.deepCopy().put("expectedStoredVersion", 0)), 400, "VALIDATION_FAILED")
        expect(publishDraft(subject, draft, input.deepCopy().put("expectedStoredVersion", 9007199254740992L)), 400, "VALIDATION_FAILED")
        expect(publishDraft(subject, draft, input.deepCopy().put("expectedStoredVersion", 2)), 409, "VERSION_CONFLICT")
        expect(publishDraft(subject, draft, command(1, doc.deepCopy().put("title", "미저장 변경"), options)), 409, "UNSAVED_DOCUMENT")
        expect(publishDraft(subject, draft, command(1, doc, publishing())), 409, "UNSAVED_DOCUMENT")
        expect(publishDraft(subject, draft, command(1, doc, publishing(List(6) { UUID.randomUUID() }))), 400, "VALIDATION_FAILED")
        sql.update("UPDATE app.topic SET active=false WHERE id=?", topic)
        expect(publishDraft(subject, draft, input), 400, "INVALID_TOPIC")
        sql.update("UPDATE app.topic SET active=true WHERE id=?", topic)
        sql.update("UPDATE app.publication_write_access SET active=false WHERE user_id=? AND publication_id=?", actor, publication)
        expect(publishDraft(subject, draft, input), 409, "PUBLICATION_NOT_ALLOWED", "reload")
        for ((blank, field) in listOf(document(title = "\uFEFF ") to "/document/title", document(body = "\u00A0 ") to "/document/body")) {
            val blankDraft = UUID.randomUUID()
            ok(save(subject, blankDraft, command(doc = blank)))
            val response = publishDraft(subject, blankDraft, command(1, blank))
            expect(response, 400, "VALIDATION_FAILED")
            assertEquals(field, mapper.readTree(response.body())["fieldErrors"][0]["path"].asText())
        }
        assertEquals("editable", ok(call("/v1/me/drafts/$draft", subject))["state"].asText())
        assertEquals(0, sql.queryForObject("SELECT count(*) FROM app.publish_receipt WHERE actor_id=?", Int::class.java, actor))
        assertEquals(0, sql.queryForObject("SELECT count(*) FROM app.story WHERE author_id=?", Int::class.java, actor))
    }

    /** 결과 조회가 본인 명령의 미관찰과 성공을 구분하고 어떤 상태도 새로 쓰지 않는지 검증한다. */
    @Test
    fun publicationOutcomeIsOwnerScopedAndReadOnly() {
        val (subject, actor) = member()
        val (other, otherActor) = member()
        val draft = UUID.randomUUID()
        val otherDraft = UUID.randomUUID()
        ok(save(subject, draft, command()))
        ok(save(other, otherDraft, command()))
        val input = command(1)
        val operation = input["operationId"].asText()
        val path = "/v1/me/drafts/$draft/publications/$operation"
        val before = publicationState(actor, draft)
        val pending = ok(call(path, subject))
        assertEquals("unresolved", pending["state"].asText())
        assertTrue(pending["result"].isNull)
        assertEquals(before, publicationState(actor, draft))
        assertEquals("unresolved", ok(call("/v1/me/drafts/$otherDraft/publications/$operation", other))["state"].asText())
        expect(call(path), 401, "AUTH_REQUIRED")
        expect(call(path, bearer = "invalid"), 401, "AUTH_INVALID")
        expect(call(path, UUID.randomUUID()), 409, "ACCOUNT_NOT_INITIALIZED")
        expect(call(path, other), 404, "RESOURCE_NOT_FOUND")
        expect(call("/v1/me/drafts/${UUID.randomUUID()}/publications/$operation", subject), 404, "RESOURCE_NOT_FOUND")
        expect(call("/v1/me/drafts/$draft/publications/invalid", subject), 400, "VALIDATION_FAILED")
        expect(call("$path?draftId=$otherDraft", subject), 400, "VALIDATION_FAILED")
        expect(call(path, subject, input = "{}"), 400, "VALIDATION_FAILED")

        val published = ok(publishDraft(subject, draft, input), 201) as ObjectNode
        val finalState = publicationState(actor, draft)
        val proof = ok(call(path, subject))
        assertEquals("committed", proof["state"].asText())
        assertEquals(published.deepCopy().put("replayed", true), proof["result"])
        val otherOperation = call("/v1/me/drafts/$draft/publications/${UUID.randomUUID()}", subject)
        expect(otherOperation, 409, "DRAFT_ALREADY_PUBLISHED", "checkOperation")
        assertEquals(published["storyId"], mapper.readTree(otherOperation.body())["existingStoryId"])
        val denied = call(path, other)
        expect(denied, 404, "RESOURCE_NOT_FOUND")
        assertFalse(mapper.readTree(denied.body()).has("existingStoryId"))

        val otherResult = ok(publishDraft(other, otherDraft, input), 201)
        assertEquals(otherActor.toString(), otherResult["ownerId"].asText())
        assertFalse(otherResult["storyId"] == published["storyId"])
        try {
            admin("REVOKE SELECT ON app.publish_receipt FROM foundation_runtime")
            expect(call(path, subject), 503, "WRITE_RETRY_REQUIRED", "later")
        } finally {
            admin("GRANT SELECT ON app.publish_receipt TO foundation_runtime")
        }
        assertEquals(proof, ok(call(path, subject)))
        assertEquals(finalState, publicationState(actor, draft))
    }

    /** 발행 원본 삽입 이후의 오류와 지연 FK 오류가 초안과 기존 참조를 그대로 남기는지 확인한다. */
    @Test
    fun publicationRollsBackWriteAndDeferredForeignKeyFailures() {
        val (subject, actor) = member()
        val (_, writer) = member()
        sql.update("UPDATE app.profile SET name='작가',public_metadata=?::jsonb WHERE user_id=?", """{"handle":"author"}""", writer)
        val photo = asset(actor)
        val draft = UUID.randomUUID()
        val doc = pictured(photo, writer)
        val opts = publishing(listOf(topic(42_013)))
        ok(save(subject, draft, command(doc = doc, options = opts)))
        val before = publicationState(actor, draft)
        val input = command(1, doc, opts)
        val missed = UUID.randomUUID()

        try {
            admin(
                """
                CREATE FUNCTION app.test_publish_receipt_block() RETURNS trigger LANGUAGE plpgsql AS $$
                BEGIN RAISE EXCEPTION USING ERRCODE='23514', MESSAGE='synthetic publication failure'; END; $$;
                CREATE TRIGGER test_publish_receipt_block BEFORE INSERT ON app.publish_receipt FOR EACH ROW
                WHEN (NEW.draft_id='$draft') EXECUTE FUNCTION app.test_publish_receipt_block()
                """.trimIndent(),
            )
            expect(publishDraft(subject, draft, input), 500, "INTERNAL_ERROR")
            assertEquals(before, publicationState(actor, draft))
        } finally {
            admin("DROP TRIGGER IF EXISTS test_publish_receipt_block ON app.publish_receipt; DROP FUNCTION IF EXISTS app.test_publish_receipt_block()")
        }
        try {
            admin(
                """
                CREATE FUNCTION app.test_publish_bad_current() RETURNS trigger LANGUAGE plpgsql AS $$
                BEGIN NEW.current_revision_id := '$missed'; RETURN NEW; END; $$;
                CREATE TRIGGER test_publish_bad_current BEFORE INSERT ON app.story FOR EACH ROW
                WHEN (NEW.author_id='$actor') EXECUTE FUNCTION app.test_publish_bad_current()
                """.trimIndent(),
            )
            expect(publishDraft(subject, draft, input), 500, "INTERNAL_ERROR")
            assertEquals(before, publicationState(actor, draft))
            assertEquals("unresolved", ok(call("/v1/me/drafts/$draft/publications/${input["operationId"].asText()}", subject))["state"].asText())
        } finally {
            admin("DROP TRIGGER IF EXISTS test_publish_bad_current ON app.story; DROP FUNCTION IF EXISTS app.test_publish_bad_current()")
        }
        val published = ok(publishDraft(subject, draft, input), 201)
        assertEquals(2, sql.queryForObject("SELECT count(*) FROM app.document_reference WHERE revision_id=?", Int::class.java, UUID.fromString(published["revisionId"].asText())))
        assertEquals(1, sql.queryForObject("SELECT count(*) FROM app.story WHERE author_id=?", Int::class.java, actor))
    }

    /** 같은 명령과 지연 저장이 잠금 아래 직렬화되고 확정 전에 GET이 계속 읽히는지 검사한다. */
    @Test
    fun publicationOverlapsReplayAndLateSave() {
        val (subject, actor) = member()
        val draft = UUID.randomUUID()
        val topic = topic(42_014)
        val opts = publishing(listOf(topic))
        ok(save(subject, draft, command(options = opts)))
        val input = command(1, options = opts)
        val path = "/v1/me/drafts/$draft/publications/${input["operationId"].asText()}"
        val requests = overlap(
            { it.execute("SELECT id FROM app.topic WHERE id='$topic' FOR NO KEY UPDATE") },
            { publishDraft(subject, draft, input) },
            { publishDraft(subject, draft, input) },
            { save(subject, draft, command(1, document(1), opts)) },
            whileBlocked = {
                val observed = ok(call(path, subject))
                assertEquals("unresolved", observed["state"].asText())
                assertTrue(observed["result"].isNull)
            },
        )
        val created = ok(requests[0], 201) as ObjectNode
        assertEquals(created.deepCopy().put("replayed", true), ok(requests[1]))
        expect(requests[2], 409, "DRAFT_ALREADY_PUBLISHED", "checkOperation")
        assertEquals(created.deepCopy().put("replayed", true), ok(call(path, subject))["result"])
        assertEquals(1, sql.queryForObject("SELECT count(*) FROM app.story WHERE author_id=?", Int::class.java, actor))
        assertEquals(1, sql.queryForObject("SELECT count(*) FROM app.publish_receipt WHERE actor_id=?", Int::class.java, actor))
    }

    /** 저장이 먼저 확정되면 기다리던 발행이 이전 버전으로 글을 생성하지 않는지 검증한다. */
    @Test
    fun publicationRejectsStaleVersionAfterConcurrentSave() {
        val (subject, actor) = member()
        val draft = UUID.randomUUID()
        val topic = topic(42_015)
        val opts = publishing(listOf(topic))
        ok(save(subject, draft, command(options = opts)))
        val stale = command(1, options = opts)
        val updated = document(1, title = "새로 저장한 제목")
        val requests = overlap(
            { it.execute("SELECT id FROM app.topic WHERE id='$topic' FOR NO KEY UPDATE") },
            { save(subject, draft, command(1, updated, opts)) },
            { publishDraft(subject, draft, stale) },
        )
        assertEquals(2L, ok(requests[0])["appliedStoredVersion"].asLong())
        expect(requests[1], 409, "VERSION_CONFLICT", "reload")
        val current = ok(call("/v1/me/drafts/$draft", subject))
        assertEquals("editable", current["state"].asText())
        assertEquals(updated, current["document"])
        assertEquals(0, sql.queryForObject("SELECT count(*) FROM app.story WHERE author_id=?", Int::class.java, actor))
        assertEquals(0, sql.queryForObject("SELECT count(*) FROM app.publish_receipt WHERE draft_id=?", Int::class.java, draft))
        val refreshed = ok(publishDraft(subject, draft, command(2, updated, opts)), 201)
        assertEquals(updated, refreshed["document"])
        assertEquals(2L, refreshed["sourceStoredVersion"].asLong())
    }

    /** 서로 다른 명령은 버전 상한까지 한 번만 발행하고 이전 성공은 계속 복원하는지 확인한다. */
    @Test
    fun distinctPublicationCommandsSerializeAtVersionLimit() {
        val (subject, actor) = member()
        val lastVersion = 9007199254740991L
        val draft = UUID.randomUUID()
        val exhausted = UUID.randomUUID()
        ok(save(subject, draft, command()))
        ok(save(subject, exhausted, command()))
        sql.update("UPDATE app.draft SET stored_version=? WHERE id=?", lastVersion - 1, draft)
        sql.update("UPDATE app.draft SET stored_version=? WHERE id=?", lastVersion, exhausted)
        val first = command(lastVersion - 1)
        val second = command(lastVersion - 1)
        val responses = overlap(
            { it.execute("SELECT id FROM app.draft WHERE id='$draft' FOR NO KEY UPDATE") },
            { publishDraft(subject, draft, first) },
            { publishDraft(subject, draft, second) },
        )
        val created = ok(responses[0], 201) as ObjectNode
        assertEquals(lastVersion, created["terminalStoredVersion"].asLong())
        expect(responses[1], 409, "DRAFT_ALREADY_PUBLISHED", "checkOperation")
        assertEquals(created["storyId"], mapper.readTree(responses[1].body())["existingStoryId"])
        val replayed = created.deepCopy().put("replayed", true)
        assertEquals(replayed, ok(publishDraft(subject, draft, first)))
        assertEquals(replayed, ok(call("/v1/me/drafts/$draft/publications/${first["operationId"].asText()}", subject))["result"])
        val before = publicationState(actor, exhausted)
        expect(publishDraft(subject, exhausted, command(lastVersion)), 409, "VERSION_EXHAUSTED", "none")
        assertEquals(before, publicationState(actor, exhausted))
        assertEquals(1, sql.queryForObject("SELECT count(*) FROM app.story WHERE author_id=?", Int::class.java, actor))
    }

    /** 커밋 직전 직렬화 오류 뒤 새 거래로 한 번만 재시도하고 실패 시 전체 원본을 지키는지 검증한다. */
    @Test
    fun publicationRetriesCommitSerializationWithinBudget() {
        val (subject, actor) = member()
        val recovered = UUID.randomUUID()
        val exhausted = UUID.randomUUID()
        ok(save(subject, recovered, command()))
        ok(save(subject, exhausted, command()))
        try {
            admin(
                """
                CREATE SEQUENCE app.test_publish_attempt;
                GRANT USAGE, SELECT ON app.test_publish_attempt TO foundation_runtime;
                CREATE FUNCTION app.test_publish_retry() RETURNS trigger LANGUAGE plpgsql AS $$
                DECLARE attempt bigint;
                BEGIN
                    attempt := nextval('app.test_publish_attempt');
                    IF attempt=1 OR NEW.draft_id='$exhausted' THEN
                        RAISE EXCEPTION USING ERRCODE='40001', MESSAGE='synthetic publication commit retry';
                    END IF;
                    RETURN NEW;
                END; $$;
                CREATE CONSTRAINT TRIGGER test_publish_retry AFTER INSERT ON app.publish_receipt
                DEFERRABLE INITIALLY DEFERRED FOR EACH ROW WHEN (NEW.draft_id IN ('$recovered','$exhausted'))
                EXECUTE FUNCTION app.test_publish_retry()
                """.trimIndent(),
            )
            val input = command(1)
            val published = ok(publishDraft(subject, recovered, input), 201) as ObjectNode
            assertEquals(2L, sql.queryForObject("SELECT last_value FROM app.test_publish_attempt", Long::class.java))
            assertEquals(published.deepCopy().put("replayed", true), ok(publishDraft(subject, recovered, input)))
            val before = publicationState(actor, exhausted)
            val pending = command(1)
            expect(publishDraft(subject, exhausted, pending), 503, "WRITE_RETRY_REQUIRED", "sameOperation")
            assertEquals(4L, sql.queryForObject("SELECT last_value FROM app.test_publish_attempt", Long::class.java))
            assertEquals(before, publicationState(actor, exhausted))
            assertEquals("unresolved", ok(call("/v1/me/drafts/$exhausted/publications/${pending["operationId"].asText()}", subject))["state"].asText())
            assertEquals(1, sql.queryForObject("SELECT count(*) FROM app.publish_receipt WHERE actor_id=?", Int::class.java, actor))
        } finally {
            admin("DROP TRIGGER IF EXISTS test_publish_retry ON app.publish_receipt; DROP FUNCTION IF EXISTS app.test_publish_retry(); DROP SEQUENCE IF EXISTS app.test_publish_attempt")
        }
    }

    /** 잠금 대기에서 깨어난 발행이 철회된 작성권과 정리 중인 사진을 거절하는지 확인한다. */
    @Test
    fun publicationRechecksGrantAndAssetAfterLockWait() {
        val (subject, actor) = member()
        val (_, otherActor) = member()
        val publication = publishingPublication("Granted at draft save")
        grantPublishing(actor, publication)
        val image = asset(actor)
        val doc = document(body = "\uFFFC\n")
        doc.set<JsonNode>("images", mapper.readTree("""[{"id":"photo-only","offset":0,"assetId":"$image","source":"library","description":"","credit":"","width":64,"height":64}]"""))
        val opts = publishing(publication = publication)
        val draft = UUID.randomUUID()
        ok(save(subject, draft, command(doc = doc, options = opts)))
        val before = publicationState(actor, draft)
        val input = command(1, doc, opts)
        val revoked = overlap(
            { it.execute("UPDATE app.publication_write_access SET active=false WHERE user_id='$actor' AND publication_id='$publication'") },
            { publishDraft(subject, draft, input) },
        ).single()
        expect(revoked, 409, "PUBLICATION_NOT_ALLOWED", "reload")
        assertEquals(before, publicationState(actor, draft))

        sql.update("UPDATE app.publication_write_access SET active=true WHERE user_id=? AND publication_id=?", actor, publication)
        val deleteToken = UUID.randomUUID()
        val deleting = overlap(
            { it.execute("UPDATE app.asset SET state='deleting',delete_token='$deleteToken',delete_lease_until=now()+interval '30 seconds' WHERE id='$image'") },
            { publishDraft(subject, draft, input) },
        ).single()
        expect(deleting, 409, "ASSET_NOT_ATTACHABLE", "reload")
        assertEquals(before, publicationState(actor, draft))

        sql.update("UPDATE app.asset SET state='ready',delete_token=NULL,delete_lease_until=NULL,uploader_id=? WHERE id=?", otherActor, image)
        expect(publishDraft(subject, draft, input), 409, "ASSET_NOT_ATTACHABLE", "reload")
        assertEquals(before, publicationState(actor, draft))
    }

    /** 실제 소켓 단절 뒤에도 커밋된 명령을 동일 결과로 회수하는지 검증한다. */
    @Test
    fun publicationRecoversAfterSocketDisconnect() {
        val (subject, actor) = member()
        val draft = UUID.randomUUID()
        ok(save(subject, draft, command()))
        val input = command(1)
        val path = "/v1/me/drafts/$draft/publications"
        val operation = input["operationId"].asText()
        database.admin().use { holder ->
            holder.autoCommit = false
            try {
                holder.createStatement().use { it.execute("SELECT id FROM app.draft WHERE id='$draft' FOR NO KEY UPDATE") }
                val body = input.toString().toByteArray(Charsets.UTF_8)
                val port = app.webServer.port
                java.net.Socket().use { socket ->
                    socket.connect(InetSocketAddress("127.0.0.1", port), 2000)
                    socket.setSoLinger(true, 0)
                    val header = "POST $path HTTP/1.1\r\nHost: 127.0.0.1:$port\r\nAuthorization: Bearer ${token(subject)}\r\n" +
                        "Content-Type: application/json\r\nContent-Length: ${body.size}\r\nConnection: close\r\n\r\n"
                    socket.getOutputStream().apply {
                        write(header.toByteArray(Charsets.US_ASCII))
                        write(body)
                        flush()
                    }
                    awaitBlocked(1)
                }
                holder.commit()
            } finally {
                holder.rollback()
            }
        }
        awaitPublicationReceipt(draft)
        val result = ok(call("$path/$operation", subject))["result"]
        assertEquals(result, ok(publishDraft(subject, draft, input)))
        assertEquals(1, sql.queryForObject("SELECT count(*) FROM app.story WHERE author_id=?", Int::class.java, actor))
    }

    /** 소켓을 닫은 뒤 독립 조회가 성공 기록을 실제로 볼 때까지 제한 시간 안에서 확인한다. */
    private fun awaitPublicationReceipt(draft: UUID) {
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(6)
        while (System.nanoTime() < deadline) {
            if (sql.queryForObject("SELECT count(*) FROM app.publish_receipt WHERE draft_id=?", Int::class.java, draft) == 1) return
            LockSupport.parkNanos(TimeUnit.MILLISECONDS.toNanos(10))
        }
        error("Publication commit was not observed after disconnect")
    }

    /** 사진만 있는 글과 공개 범위가 읽기·검색·프로필·초안의 기존 경로에 연결되는지 확인한다. */
    @Test
    fun publicationConnectsPublicAndUnlistedReaders() {
        val (subject, actor) = member()
        val draft = UUID.randomUUID()
        val hiddenDraft = UUID.randomUUID()
        val image = asset(actor)
        val hold = UUID.randomUUID()
        sql.update("INSERT INTO app.asset_hold(id,actor_id,editing_session_id,purpose,expires_at) VALUES(?,?,?,'editor',now()+interval '30 days')", hold, actor, UUID.randomUUID())
        sql.update("INSERT INTO app.asset_hold_item(hold_id,asset_id,actor_id,purpose) VALUES(?,?,?,'editor')", hold, image, actor)
        val doc = document(title = "Stage23 visible photograph", body = "\uFFFC\n")
        doc.set<JsonNode>("images", mapper.readTree("""[{"id":"photo-only","offset":0,"assetId":"$image","source":"library","description":"","credit":"","width":64,"height":64}]"""))
        val topics = (42_020..42_024).map(::topic)
        val publicOptions = publishing(topics)
        val saved = command(doc = doc, options = publicOptions)
        ok(save(subject, draft, saved))
        val visible = ok(publishDraft(subject, draft, command(1, doc, publicOptions)), 201)
        val hiddenDoc = document(title = "Stage23 hidden text", body = List(201) { "word" }.joinToString("\u00a0"))
        val unlisted = publishing(unlisted = true)
        ok(save(subject, hiddenDraft, command(doc = hiddenDoc, options = unlisted)))
        val hidden = ok(publishDraft(subject, hiddenDraft, command(1, hiddenDoc, unlisted)), 201)
        assertEquals(1, sql.queryForObject("SELECT count(*) FROM app.asset_hold_item WHERE hold_id=? AND asset_id=?", Int::class.java, hold, image))
        assertEquals("ready", sql.queryForObject("SELECT state FROM app.asset WHERE id=?", String::class.java, image))
        val visibleId = visible["storyId"].asText()
        val hiddenId = hidden["storyId"].asText()

        val visibleRead = ok(call("/v1/stories/$visibleId"))
        assertEquals(visible["revisionId"], visibleRead["revisionId"])
        assertEquals(doc["title"], visibleRead["title"])
        assertEquals(1, visibleRead["readingMinutes"].asInt())
        assertEquals(topics.map(UUID::toString), visibleRead["topics"].map { it["id"].asText() })
        assertEquals("unlisted", ok(call("/v1/stories/$hiddenId"))["visibility"].asText())
        assertEquals(2, ok(call("/v1/stories/$hiddenId"))["readingMinutes"].asInt())
        val search = ok(call("/v1/search?kind=stories&q=Stage23"))
        assertEquals(listOf(visibleId), search["items"].map { it["id"].asText() })
        val profile = "/v1/identities/writer/$actor/stories"
        assertEquals(listOf(visibleId), ok(call(profile))["items"].map { it["id"].asText() })
        assertEquals(listOf(hiddenId), ok(call("$profile?visibility=unlisted", subject))["items"].map { it["id"].asText() })
        expect(call("$profile?visibility=unlisted"), 403, "ACTION_NOT_ALLOWED")
        assertTrue(ok(call("/v1/me/drafts", subject))["items"].isEmpty)
        val terminal = ok(call("/v1/me/drafts/$draft", subject))
        assertEquals("published", terminal["state"].asText())
        assertEquals(visible["storyId"], terminal["storyId"])
        assertFalse(terminal.has("document"))
        val savedReplay = ok(save(subject, draft, saved))
        assertTrue(savedReplay["replayed"].asBoolean())
        assertEquals(terminal, savedReplay["current"])
    }

    /** 실제 결과 조회의 SQL 호출 수와 확정 원본 복원의 실행 계획을 같은 역할로 확인한다. */
    @Test
    fun publicationOutcomeMeasuresCommittedProjection() {
        val (subject, _) = member()
        val draft = UUID.randomUUID()
        val doc = document(body = "결과 복원에 필요한 저장 텍스트 ".repeat(600))
        ok(save(subject, draft, command(doc = doc)))
        val input = command(1, doc)
        val path = "/v1/me/drafts/$draft/publications/${input["operationId"].asText()}"
        val captured = ConcurrentLinkedQueue<Pair<String, Array<*>>>()
        val hook = ReadingJdbcObservation.afterSuccessfulQuery.compareAndSet(null) { sql, args ->
            captured.add(sql to (args.lastOrNull() as? Array<*> ?: emptyArray<Any>()))
        }
        check(hook)
        val attempts = ReadingJdbcObservation.queries.get()
        val pending: HttpResponse<String>
        val pendingAttempts: Int
        val committed: HttpResponse<String>
        val committedAttempts: Int
        try {
            pending = call(path, subject)
            pendingAttempts = ReadingJdbcObservation.queries.get() - attempts
            assertEquals("unresolved", ok(pending)["state"].asText())
            assertEquals(2, pendingAttempts)
            assertEquals(pendingAttempts, captured.size)
            captured.clear()
            ok(publishDraft(subject, draft, input), 201)
            captured.clear()
            val beforeRead = ReadingJdbcObservation.queries.get()
            committed = call(path, subject)
            committedAttempts = ReadingJdbcObservation.queries.get() - beforeRead
            assertEquals(doc, ok(committed)["result"]["document"])
            assertEquals(3, committedAttempts)
            assertEquals(committedAttempts, captured.size)
        } finally {
            ReadingJdbcObservation.afterSuccessfulQuery.set(null)
        }
        val plans = captured.filter { (sql, _) -> "app.publish_receipt" in sql }.map { (sql, args) ->
            database.runtime.connection.use { connection ->
                connection.isReadOnly = true
                connection.prepareStatement("EXPLAIN (ANALYZE, BUFFERS, FORMAT JSON) $sql").use { statement ->
                    args.forEachIndexed { index, value -> statement.setObject(index + 1, value) }
                    statement.executeQuery().use { rows ->
                        check(rows.next())
                        mapper.readTree(rows.getString(1)).single()
                    }
                }
            }
        }
        assertEquals(2, plans.size)
        assertTrue(plans.all { it["Plan"]["Actual Rows"].asInt() == 1 })
        val environment = sql.queryForMap(
            """
            SELECT current_database() AS database,current_user AS role,current_setting('server_version') AS version,
                   current_setting('server_encoding') AS encoding,
                   has_table_privilege(current_user,'app.publish_receipt','SELECT') AS receipt_read,
                   has_schema_privilege(current_user,'app','CREATE') AS schema_create
            """.trimIndent(),
        )
        assertEquals(true, environment["receipt_read"])
        assertEquals(false, environment["schema_create"])
        val file = Path.of(System.getProperty("project.root"), "build", "reports", "publish-stage7", "measurement.json")
        Files.createDirectories(file.parent)
        mapper.writerWithDefaultPrettyPrinter().writeValue(
            file.toFile(),
            mapOf(
                "environment" to environment,
                "drafts" to sql.queryForObject("SELECT count(*) FROM app.draft", Int::class.java),
                "receipts" to sql.queryForObject("SELECT count(*) FROM app.publish_receipt", Int::class.java),
                "pendingAttempts" to pendingAttempts,
                "committedAttempts" to committedAttempts,
                "pendingBytes" to pending.body().toByteArray(Charsets.UTF_8).size,
                "committedBytes" to committed.body().toByteArray(Charsets.UTF_8).size,
                "plans" to plans,
            ),
        )
    }

    /** 공개 응답 밖에서 본인 초안과 글·결과·참조의 확정 상태를 독립 연결로 비교한다. */
    private fun publicationState(actor: UUID, draft: UUID): Map<String, Any> = sql.queryForMap(
        """
        SELECT (SELECT md5(to_jsonb(d)::text) FROM app.draft d WHERE id=?) AS draft,
               (SELECT count(*) FROM app.story WHERE author_id=?) AS stories,
               (SELECT count(*) FROM app.publish_receipt WHERE draft_id=?) AS receipts,
               (SELECT count(*) FROM app.draft_topic WHERE draft_id=?) AS topics,
               (SELECT count(*) FROM app.document_reference WHERE draft_id=?) AS draft_refs,
               (SELECT count(*) FROM app.document_reference WHERE revision_id IN(SELECT revision_id FROM app.publish_receipt WHERE draft_id=?)) AS revision_refs
        """.trimIndent(),
        draft,
        actor,
        draft,
        draft,
        draft,
        draft,
    )

    /** 발행 토픽의 검색 정규화와 페이지 밖 선택을 실제 응답에서 함께 확인한다. */
    @Test
    fun publishingTopicSearchAndSelection() {
        val (subject, _) = member()
        val (other, _) = member()
        val base = "/v1/publishing/topics"
        val zulu = publishingTopic("Zulu S7", "zulus7", 40_010, rank = 1)
        val accent = publishingTopic("Éclair S7", "eclairs7", 40_011, rank = 1)
        val duplicateAccent = publishingTopic("Éclair S7", "eclairs7", 40_012, rank = 1)
        val secondMusic = publishingTopic("Músic S7", "musics7", 40_014)
        val firstMusic = publishingTopic("M u s i c S7", "musics7", 40_013, followers = "합성 표시")
        val inactive = publishingTopic("Músic inactive", "musicinactive", 40_015, active = false)
        val literal = publishingTopic("Publish%_S7", "publish%_s7", 40_016)
        val korean = publishingTopic("발행Σ S7", "발행σs7", 40_017)
        val missing = UUID.randomUUID()

        expect(call(base), 401, "AUTH_REQUIRED")
        expect(call(base, bearer = "invalid"), 401, "AUTH_INVALID", "reauthenticate")
        expect(call(base, UUID.randomUUID()), 409, "ACCOUNT_NOT_INITIALIZED")
        expect(call("$base?q=&q=music", subject), 400, "VALIDATION_FAILED")
        expect(call("$base?userId=$other", subject), 400, "VALIDATION_FAILED")
        expect(call("$base?selectedIds=invalid", subject), 400, "VALIDATION_FAILED")
        expect(call("$base?selectedIds=$accent,$zulu", subject), 400, "VALIDATION_FAILED")
        expect(call("$base?selectedIds=$accent&selectedIds=${accent.toString().uppercase()}", subject), 400, "VALIDATION_FAILED")
        val six = List(6) { "selectedIds=${UUID.randomUUID()}" }.joinToString("&")
        expect(call("$base?$six", subject), 400, "VALIDATION_FAILED")
        expect(call("$base?q=${encoded("😀".repeat(51))}", subject), 400, "VALIDATION_FAILED")
        assertTrue(ok(call("$base?q=${encoded("😀".repeat(50))}", subject))["items"].isEmpty)
        expect(call("$base?limit=0", subject), 400, "VALIDATION_FAILED")
        expect(call("$base?limit=101", subject), 400, "VALIDATION_FAILED")
        expect(call("$base?cursor=", subject), 400, "INVALID_CURSOR")
        expect(call(base, subject, input = "{}"), 400, "VALIDATION_FAILED")
        val first = ok(call("$base?q=&limit=3", subject))
        val ranked = listOf(accent, duplicateAccent).sortedBy(UUID::toString) + zulu
        assertEquals(ranked.map(UUID::toString), optionIds(first))
        assertEquals(optionIds(first), optionIds(ok(call("$base?q=${encoded("\t\u00A0\uFEFF")}&limit=3", subject))))
        val query = "$base?q=${encoded("  MÚ s ic\uFEFF")}&limit=1"
        val selections = "&selectedIds=$secondMusic&selectedIds=$inactive&selectedIds=$missing&selectedIds=$zulu&selectedIds=$accent"
        val search = ok(call(query + selections, subject))
        assertEquals(listOf(firstMusic.toString()), optionIds(search))
        assertEquals("합성 표시", search["items"][0]["referenceFollowers"].asText())
        assertEquals(first["catalogVersion"], search["catalogVersion"])
        assertEquals(listOf("valid", "unavailable", "unavailable", "valid", "valid"), search["selected"].map { it["status"].asText() })
        assertEquals(secondMusic.toString(), search["selected"][0]["topic"]["id"].asText())
        assertTrue(search["selected"][1]["topic"].isNull)
        assertTrue(search["selected"][2]["topic"].isNull)
        val cursor = search["nextCursor"].asText()
        val tail = ok(call("$query&cursor=$cursor$selections", subject))
        assertEquals(listOf(secondMusic.toString()), optionIds(tail))
        assertTrue(tail["nextCursor"].isNull)
        val reversed = selections.split('&').filter { it.isNotEmpty() }.reversed().joinToString("&", prefix = "&")
        val reordered = ok(call("$query&cursor=$cursor$reversed", subject))
        assertEquals(optionIds(tail), optionIds(reordered))
        assertEquals(tail["selected"].toList().reversed(), reordered["selected"].toList())
        expect(call("$query&cursor=$cursor$selections", other), 400, "INVALID_CURSOR")
        expect(call("$base?q=music&limit=1&cursor=$cursor$selections", subject), 400, "INVALID_CURSOR")
        expect(call("${query.replace("limit=1", "limit=2")}&cursor=$cursor$selections", subject), 400, "INVALID_CURSOR")
        expect(call("$query&cursor=$cursor&selectedIds=$zulu", subject), 400, "INVALID_CURSOR")
        expect(call("$query&cursor=$cursor.x$selections", subject), 400, "INVALID_CURSOR")
        assertEquals(listOf(literal.toString()), optionIds(ok(call("$base?q=${encoded("%_")}", subject))))
        assertEquals(listOf(korean.toString()), optionIds(ok(call("$base?q=${encoded("발행Σ")}", subject))))
        assertEquals(search["selected"], ok(call("$base?q=no-such-topic$selections", subject))["selected"])
        sql.update("UPDATE app.topic SET version=version+1 WHERE id=?", inactive)
        expect(call("$query&cursor=$cursor$selections", subject), 409, "CATALOG_CHANGED", "reload")
        val refreshed = ok(call(query + selections, subject))
        sql.update("UPDATE app.topic SET reference_labels=jsonb_set(reference_labels,'{followers}',to_jsonb(?::text)) WHERE id=?", "수정된 합성 표시", firstMusic)
        expect(call("$query&cursor=${refreshed["nextCursor"].asText()}$selections", subject), 409, "CATALOG_CHANGED", "reload")
        assertEquals("수정된 합성 표시", ok(call(query + selections, subject))["items"][0]["referenceFollowers"].asText())
    }

    /** 발행 권한을 계정별로 조회하고 철회 뒤에는 저장에서 현재 자격을 재검사한다. */
    @Test
    fun publishingPublicationsRequireCurrentWriteAccess() {
        val (subject, actor) = member()
        val (other, otherActor) = member()
        val base = "/v1/me/publishing/publications"
        val accent = publishingPublication("Éclair S7", bundleKey = "synthetic/avatar")
        val zulu = publishingPublication("Zulu S7")
        val inactivePublication = publishingPublication("Inactive S7", active = false)
        val denied = publishingPublication("Public only S7")
        val revoked = publishingPublication("Revoked S7")
        val empty = ok(call(base, subject))
        assertTrue(empty["allowNoPublication"].asBoolean())
        assertTrue(empty["items"].isEmpty)
        assertTrue(empty["nextCursor"].isNull)

        grantPublishing(actor, accent)
        grantPublishing(actor, zulu)
        grantPublishing(actor, inactivePublication)
        grantPublishing(actor, revoked, active = false)
        grantPublishing(otherActor, denied)
        assertEquals(listOf(denied.toString()), optionIds(ok(call(base, other))))
        expect(call(base), 401, "AUTH_REQUIRED")
        expect(call(base, bearer = "invalid"), 401, "AUTH_INVALID", "reauthenticate")
        expect(call(base, UUID.randomUUID()), 409, "ACCOUNT_NOT_INITIALIZED")
        expect(call("$base?q=ignored", subject), 400, "VALIDATION_FAILED")
        expect(call("$base?limit=1&limit=2", subject), 400, "VALIDATION_FAILED")
        expect(call(base, subject, input = "{}"), 400, "VALIDATION_FAILED")
        expect(call("$base?cursor=broken", subject), 400, "INVALID_CURSOR")

        val first = ok(call("$base?limit=1", subject))
        assertEquals(listOf(accent.toString()), optionIds(first))
        assertEquals("synthetic/avatar", first["items"][0]["avatarBundleKey"].asText())
        val cursor = first["nextCursor"].asText()
        val tail = ok(call("$base?limit=1&cursor=$cursor", subject))
        assertEquals(listOf(zulu.toString()), optionIds(tail))
        assertTrue(tail["items"][0]["avatarBundleKey"].isNull)
        assertTrue(tail["nextCursor"].isNull)
        assertEquals(first["catalogVersion"], tail["catalogVersion"])
        expect(call("$base?limit=1&cursor=$cursor", other), 400, "INVALID_CURSOR")
        expect(call("/v1/publishing/topics?limit=1&cursor=$cursor", subject), 400, "INVALID_CURSOR")

        val draft = UUID.randomUUID()
        ok(save(subject, draft, command(options = publishing(publication = accent))))
        sql.update("UPDATE app.publication_write_access SET active=false,version=version+1 WHERE user_id=? AND publication_id=?", actor, accent)
        expect(call("$base?limit=1&cursor=$cursor", subject), 409, "CATALOG_CHANGED", "reload")
        val afterRevocation = ok(call(base, subject))
        assertEquals(listOf(zulu.toString()), optionIds(afterRevocation))
        expect(save(subject, draft, command(1, document(1), publishing(publication = accent))), 409, "PUBLICATION_NOT_ALLOWED", "reload")
        assertEquals(accent, sql.queryForObject("SELECT publication_id FROM app.draft WHERE id=?", UUID::class.java, draft))
        assertEquals(1L, sql.queryForObject("SELECT stored_version FROM app.draft WHERE id=?", Long::class.java, draft))
        sql.update("UPDATE app.publication_write_access SET active=true,version=version+1 WHERE user_id=? AND publication_id=?", actor, accent)
        val restored = ok(call(base, subject))
        assertEquals(listOf(accent.toString(), zulu.toString()), optionIds(restored))
        assertFalse(first["catalogVersion"] == restored["catalogVersion"])
        ok(save(subject, draft, command(1, document(1), publishing(publication = accent))))
        val renewed = ok(call("$base?limit=1", subject))
        sql.update("UPDATE app.publication SET name=? WHERE id=?", "Alpha renamed S7", zulu)
        expect(call("$base?limit=1&cursor=${renewed["nextCursor"].asText()}", subject), 409, "CATALOG_CHANGED", "reload")
        assertEquals(listOf(zulu.toString(), accent.toString()), optionIds(ok(call(base, subject))))
    }

    /** 삽입과 삭제가 이전 토픽 페이지를 무효화하고 동명 Publication이 UUID로 이어지는지 확인한다. */
    @Test
    fun publishingPagesFollowCatalogMembershipAndStableTies() {
        val (subject, actor) = member()
        val (_, otherActor) = member()
        val initial = publishingTopic("Rereview22 first", "rereview22first", 41_020)
        val last = publishingTopic("Rereview22 last", "rereview22last", 41_022)
        val topics = "/v1/publishing/topics?q=rereview22&limit=1"
        val beforeInsert = ok(call(topics, subject))
        assertEquals(listOf(initial.toString()), optionIds(beforeInsert))
        val inserted = publishingTopic("Rereview22 middle", "rereview22middle", 41_021)
        expect(call("$topics&cursor=${beforeInsert["nextCursor"].asText()}", subject), 409, "CATALOG_CHANGED", "reload")

        val withSelection = "$topics&selectedIds=$inserted"
        val current = ok(call(withSelection, subject))
        assertEquals("valid", current["selected"][0]["status"].asText())
        val middle = ok(call("$withSelection&cursor=${current["nextCursor"].asText()}", subject))
        assertEquals(listOf(inserted.toString()), optionIds(middle))
        sql.update("DELETE FROM app.topic WHERE id=?", inserted)
        expect(call("$withSelection&cursor=${current["nextCursor"].asText()}", subject), 409, "CATALOG_CHANGED", "reload")
        val afterDelete = ok(call(withSelection, subject))
        assertEquals("unavailable", afterDelete["selected"][0]["status"].asText())
        assertTrue(afterDelete["selected"][0]["topic"].isNull)
        val tail = ok(call("$withSelection&cursor=${afterDelete["nextCursor"].asText()}", subject))
        assertEquals(listOf(last.toString()), optionIds(tail))
        assertTrue(tail["nextCursor"].isNull)

        val publications = "/v1/me/publishing/publications?limit=1"
        val tied = List(2) { publishingPublication("Rereview22 tie") }.sortedBy(UUID::toString)
        tied.reversed().forEach { grantPublishing(actor, it) }
        val first = ok(call(publications, subject))
        assertEquals(listOf(tied.first().toString()), optionIds(first))
        grantPublishing(otherActor, publishingPublication("Rereview22 other"))
        val continuation = ok(call("$publications&cursor=${first["nextCursor"].asText()}", subject))
        assertEquals(first["catalogVersion"], continuation["catalogVersion"])
        assertEquals(listOf(tied.last().toString()), optionIds(continuation))
        assertTrue(continuation["nextCursor"].isNull)
    }

    /** 독립 commit과 겹친 사전 읽기에서 이전 결과와 버전이 서로 섞이지 않는지 확인한다. */
    @Test
    fun publishingOptionsUseOneSnapshotAndPropagateOutages() {
        val (subject, actor) = member()
        val selectedTopic = publishingTopic("Race22 A", "race22a", 40_048)
        val remainingTopic = publishingTopic("Race22 B", "race22b", 40_049)
        val publication = publishingPublication("Race22 A")
        val remainingPublication = publishingPublication("Race22 B")
        grantPublishing(actor, publication)
        grantPublishing(actor, remainingPublication)
        val topics = "/v1/publishing/topics?q=race22&limit=1&selectedIds=$selectedTopic"
        val publications = "/v1/me/publishing/publications?limit=1"
        val originalTopics = ok(call(topics, subject))
        val originalPublications = ok(call(publications, subject))
        val draft = UUID.randomUUID()
        ok(save(subject, draft, command(options = publishing(listOf(selectedTopic), publication))))

        val racedTopics = afterAccountRead("SELECT id,name,publishing_search_key", { call(topics, subject) }) {
            admin("UPDATE app.topic SET active=false,version=version+1 WHERE id='$selectedTopic'")
        }
        assertEquals(originalTopics, ok(racedTopics))
        expect(call("$topics&cursor=${originalTopics["nextCursor"].asText()}", subject), 409, "CATALOG_CHANGED", "reload")
        val currentTopics = ok(call(topics, subject))
        assertEquals(listOf(remainingTopic.toString()), optionIds(currentTopics))
        assertEquals("unavailable", currentTopics["selected"][0]["status"].asText())
        expect(save(subject, draft, command(1, document(1), publishing(listOf(selectedTopic), publication))), 400, "INVALID_TOPIC")

        val racedPublications = afterAccountRead("SELECT p.id,p.name,p.avatar_bundle_key", { call(publications, subject) }) {
            admin("UPDATE app.publication_write_access SET active=false,version=version+1 WHERE user_id='$actor' AND publication_id='$publication'")
        }
        assertEquals(originalPublications, ok(racedPublications))
        expect(call("$publications&cursor=${originalPublications["nextCursor"].asText()}", subject), 409, "CATALOG_CHANGED", "reload")
        assertEquals(listOf(remainingPublication.toString()), optionIds(ok(call(publications, subject))))

        val before = publishingStorageCounts()
        try {
            admin("REVOKE SELECT ON app.topic, app.publication_write_access FROM foundation_runtime")
            expect(call(topics, subject), 503, "WRITE_RETRY_REQUIRED", "later")
            expect(call(publications, subject), 503, "WRITE_RETRY_REQUIRED", "later")
        } finally {
            admin("GRANT SELECT ON app.topic, app.publication_write_access TO foundation_runtime")
        }
        ok(call(topics, subject))
        ok(call(publications, subject))
        assertEquals(before, publishingStorageCounts())
    }

    /** 계정 조회 뒤 사전 읽기를 멈춰 별도 연결의 commit이 먼저 끝나게 한다. */
    private fun afterAccountRead(prefix: String, request: () -> HttpResponse<String>, commit: () -> Unit): HttpResponse<String> {
        val reached = CountDownLatch(1)
        val resume = CountDownLatch(1)
        val executor = Executors.newSingleThreadExecutor()
        val pause = prefix to {
            reached.countDown()
            check(resume.await(10, TimeUnit.SECONDS))
        }
        try {
            check(ReadingJdbcObservation.beforeNextQuery.compareAndSet(null, pause))
            val response = executor.submit<HttpResponse<String>> { request() }
            assertTrue(reached.await(10, TimeUnit.SECONDS), "Catalog SQL was not reached")
            commit()
            resume.countDown()
            return response.get(15, TimeUnit.SECONDS)
        } finally {
            resume.countDown()
            ReadingJdbcObservation.beforeNextQuery.compareAndSet(pause, null)
            executor.shutdownNow()
            assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS))
        }
    }

    /** 조회 전후에 바뀌면 안 되는 기존 업무 테이블을 원문 없이 대조한다. */
    private fun publishingStorageCounts(): Map<String, Any> = sql.queryForMap(
        """
        SELECT (SELECT md5(string_agg(md5(to_jsonb(t)::text),'' ORDER BY id)) FROM app.topic t) AS topics,
               (SELECT md5(string_agg(md5(to_jsonb(p)::text),'' ORDER BY id)) FROM app.publication p) AS publications,
               (SELECT md5(string_agg(md5(to_jsonb(a)::text),'' ORDER BY user_id,publication_id)) FROM app.publication_write_access a) AS grants,
               (SELECT md5(string_agg(md5(to_jsonb(f)::text),'' ORDER BY md5(to_jsonb(f)::text))) FROM app.follow f) AS follows,
               (SELECT md5(string_agg(md5(to_jsonb(o)::text),'' ORDER BY draft_id,position)) FROM app.draft_topic o) AS options,
               (SELECT md5(string_agg(md5(to_jsonb(r)::text),'' ORDER BY actor_id,command_kind,operation_id)) FROM app.command_receipt r) AS receipts
        """.trimIndent(),
    ) + draftListStorageFingerprint()

    /** 사전 크기와 페이지 크기를 달리하여 JDBC 횟수와 실제 지문 비용을 측정한다. */
    @Test
    fun publishingOptionsMeasureWholeCatalogAndPages() {
        val (subject, actor) = member()
        val (_, other) = member()
        val baseTopics = "/v1/publishing/topics"
        val basePublications = "/v1/me/publishing/publications"
        val topicSql = "FROM app.topic"
        val publicationSql = "FROM app.publication_write_access"
        publishingTopic("Small metric22", "smallmetric22", 64_999)
        grantPublishing(actor, publishingPublication("Small metric22"))
        val smallTopics = sql.queryForObject("SELECT count(*) FROM app.topic", Int::class.java)
        val measurements = mutableMapOf<String, Map<String, Any>>()
        measurePublishing("topicSmall", "$baseTopics?limit=1", subject, topicSql, measurements)
        measurePublishing("publicationSmall", "$basePublications?limit=1", subject, publicationSql, measurements)

        admin(
            """
            INSERT INTO app.topic(id,name,publishing_search_key,catalog_position,publishing_default_rank,active)
            SELECT ('22008000-0000-4000-8000-' || lpad(to_hex(n),12,'0'))::uuid,
                   'Metric22 topic ' || n,'metric22topic' || n,65_000+n,CASE WHEN n%8=0 THEN 20 END,n%12<>0
            FROM generate_series(1,640) n;
            WITH inserted AS (
                INSERT INTO app.publication(id,name)
                SELECT ('22009000-0000-4000-8000-' || lpad(to_hex(n),12,'0'))::uuid,'Metric22 publication ' || lpad(n::text,4,'0')
                FROM generate_series(1,800) n RETURNING id,name
            )
            INSERT INTO app.publication_write_access(user_id,publication_id,active)
            SELECT CASE WHEN name<'Metric22 publication 0481' THEN '$actor'::uuid ELSE '$other'::uuid END,id,true FROM inserted;
            ANALYZE app.topic; ANALYZE app.publication; ANALYZE app.publication_write_access;
            """.trimIndent(),
        )

        val firstTopics = measurePublishing("topic100", "$baseTopics?limit=100", subject, topicSql, measurements)
        val firstPublications = measurePublishing("publication100", "$basePublications?limit=100", subject, publicationSql, measurements)
        assertEquals(100, optionIds(firstTopics).size)
        assertEquals(100, optionIds(firstPublications).size)
        assertEquals(20, optionIds(measurePublishing("topic20", baseTopics, subject, topicSql, measurements)).size)
        assertEquals(20, optionIds(measurePublishing("publication20", basePublications, subject, publicationSql, measurements)).size)
        val search = measurePublishing("topicSearch100", "$baseTopics?q=${encoded("Metric22 topic")}&limit=100", subject, topicSql, measurements)
        assertEquals(100, optionIds(search).size)
        val topicTail = measurePublishing("topicNext100", "$baseTopics?limit=100&cursor=${firstTopics["nextCursor"].asText()}", subject, topicSql, measurements)
        val publicationTail = measurePublishing("publicationNext100", "$basePublications?limit=100&cursor=${firstPublications["nextCursor"].asText()}", subject, publicationSql, measurements)
        assertEquals(100, optionIds(topicTail).size)
        assertEquals(100, optionIds(publicationTail).size)
        assertTrue(optionIds(firstTopics).intersect(optionIds(topicTail).toSet()).isEmpty())
        assertTrue(optionIds(firstPublications).intersect(optionIds(publicationTail).toSet()).isEmpty())

        val output = Path.of(System.getProperty("project.root"), "build", "reports", "publishing-options-stage7", "measurement.json")
        Files.createDirectories(output.parent)
        val environment = sql.queryForMap(
            """
            SELECT current_database() AS database,current_user AS role,current_setting('server_version') AS version,
                   current_setting('server_encoding') AS encoding,(SELECT count(*) FROM app.topic) AS topics,
                   (SELECT count(*) FROM app.publication_write_access) AS grants,
                   pg_collation_actual_version('pg_catalog."en-x-icu"'::regcollation) AS icu_version,
                   pg_relation_size('app.db_cat_03_ix_1') AS topic_index_bytes,
                   pg_relation_size('app.db_cat_02_2') AS access_index_bytes,
                   has_table_privilege(current_user,'app.topic','SELECT') AS topic_read,
                   has_table_privilege(current_user,'app.publication_write_access','SELECT') AS access_read,
                   has_schema_privilege(current_user,'app','CREATE') AS app_create,
                   has_schema_privilege(current_user,'auth','USAGE') AS auth_usage
            """.trimIndent(),
        )
        assertEquals(true, environment["topic_read"])
        assertEquals(true, environment["access_read"])
        assertEquals(false, environment["app_create"])
        assertEquals(false, environment["auth_usage"])
        val actorGrants = sql.queryForObject("SELECT count(*) FROM app.publication_write_access WHERE user_id=?", Int::class.java, actor)
        mapper.writerWithDefaultPrettyPrinter().writeValue(output.toFile(), mapOf("environment" to environment, "smallTopics" to smallTopics, "smallActorGrants" to 1, "largeActorGrants" to actorGrants, "requests" to measurements))
    }

    /** 한 HTTP 요청의 실제 JDBC 호출과 버전 계산을 관측하고 같은 SQL의 실행 계획을 읽는다. */
    private fun measurePublishing(label: String, path: String, subject: UUID, sqlNeedle: String, measurements: MutableMap<String, Map<String, Any>>): JsonNode {
        val target = AtomicReference<Pair<String, Array<*>>>()
        val calls = ConcurrentLinkedQueue<String>()
        val fingerprint = ConcurrentLinkedQueue<Long>()
        val observation = ReadingJdbcObservation.afterSuccessfulQuery.compareAndSet(null) { statement, args ->
            calls.add(statement)
            if (sqlNeedle in statement) check(target.compareAndSet(null, statement to (args.lastOrNull() as? Array<*> ?: emptyArray<Any>())))
        }
        check(observation)
        val attempts = ReadingJdbcObservation.queries.get()
        val started = System.nanoTime()
        val response = try {
            val timing = PublishingFingerprintProbe.elapsed.compareAndSet(null) { fingerprint.add(it) }
            check(timing)
            call(path, subject)
        } finally {
            PublishingFingerprintProbe.elapsed.set(null)
            ReadingJdbcObservation.afterSuccessfulQuery.set(null)
        }
        val elapsed = System.nanoTime() - started
        val page = ok(response)
        val queryAttempts = ReadingJdbcObservation.queries.get() - attempts
        assertEquals(3, queryAttempts)
        assertEquals(queryAttempts, calls.size)
        assertEquals(1, fingerprint.size)
        val (statement, args) = checkNotNull(target.get())
        val plan = database.runtime.connection.use { connection ->
            connection.isReadOnly = true
            connection.prepareStatement("EXPLAIN (ANALYZE, BUFFERS, FORMAT JSON) $statement").use { query ->
                args.forEachIndexed { index, value -> query.setObject(index + 1, value) }
                query.executeQuery().use { rows ->
                    check(rows.next())
                    mapper.readTree(rows.getString(1)).single()
                }
            }
        }
        measurements[label] = mapOf(
            "items" to page["items"].size(),
            "queryAttempts" to queryAttempts,
            "successfulQueries" to calls.size,
            "bodyBytes" to response.body().toByteArray(Charsets.UTF_8).size,
            "fingerprintNanos" to fingerprint.single(),
            "clientNanos" to elapsed,
            "explain" to plan,
        )
        return page
    }

    /** 공개 신원과 작성 자격은 독립적으로 시험 원본에 구성한다. */
    private fun publishingPublication(name: String, active: Boolean = true, bundleKey: String? = null): UUID {
        val id = UUID.randomUUID()
        sql.update("INSERT INTO app.publication(id,name,active,avatar_bundle_key) VALUES(?,?,?,?)", id, name, active, bundleKey)
        return id
    }

    /** 계정별 작성권을 현재 카탈로그의 실제 관계에만 저장한다. */
    private fun grantPublishing(actor: UUID, publication: UUID, active: Boolean = true) {
        sql.update("INSERT INTO app.publication_write_access(user_id,publication_id,active) VALUES(?,?,?)", actor, publication, active)
    }

    /** 보관 표시와 활성 상태를 갖는 발행 토픽을 기존 카탈로그에 준비한다. */
    private fun publishingTopic(name: String, key: String, position: Int, rank: Int? = null, active: Boolean = true, followers: String? = null): UUID {
        val id = UUID.randomUUID()
        val labels = if (followers == null) "{}" else mapper.writeValueAsString(mapOf("followers" to followers, "evidenceRef" to "fixture:publishing"))
        sql.update(
            "INSERT INTO app.topic(id,name,publishing_search_key,catalog_position,publishing_default_rank,active,reference_labels) VALUES(?,?,?,?,?,?,?::jsonb)",
            id,
            name,
            key,
            position,
            rank,
            active,
            labels,
        )
        return id
    }

    /** 실제 조회 결과의 순서를 공통 UUID로 비교한다. */
    private fun optionIds(response: JsonNode): List<String> = response["items"].map { it["id"].asText() }

    /** 공백과 특수 문자를 실제 HTTP query에 보존한다. */
    private fun encoded(query: String): String = URLEncoder.encode(query, Charsets.UTF_8)

    /** 초안 목록의 소유권과 서명 위치 및 UTF-8 미리보기를 실제 DB에서 검사한다. */
    @Test
    fun draftListUsesOwnerAndMovingKeyset() {
        val (subject, owner) = member()
        val (other, otherOwner) = member()
        val first = UUID.fromString("11111111-1111-4111-8111-111111111111")
        val second = UUID.fromString("22222222-2222-4222-8222-222222222222")
        val third = UUID.randomUUID()
        val base = "/v1/me/drafts"
        assertTrue(ok(call(base, subject))["items"].isEmpty)
        expect(call(base), 401, "AUTH_REQUIRED")
        expect(call("$base?limit=0", subject), 400, "VALIDATION_FAILED")
        expect(call("$base?limit=101", subject), 400, "VALIDATION_FAILED")
        expect(call("$base?limit=1&limit=2", subject), 400, "VALIDATION_FAILED")
        expect(call("$base?ownerId=$owner", subject), 400, "VALIDATION_FAILED")
        val photo = asset(owner)
        val previewDoc = document(body = "\uFFFC\n" + "😀".repeat(160))
        previewDoc.set<JsonNode>("images", mapper.readTree("""[{"id":"preview","offset":0,"assetId":"$photo","source":"library","description":"","credit":"","width":64,"height":64}]"""))
        seedDraft(first, owner, "2026-12-04T00:00:00Z", previewDoc)
        sql.update("INSERT INTO app.document_reference(id,draft_id,occurrence_key,kind,asset_id,start_offset) VALUES(?,?,'image:preview','image',?,0)", UUID.randomUUID(), first, photo)
        seedDraft(second, owner, "2026-12-04T00:00:00Z")
        seedDraft(third, owner, "2026-12-03T00:00:00Z")
        seedDraft(UUID.randomUUID(), otherOwner, "2026-12-05T00:00:00Z")
        val page = ok(call("$base?limit=1", subject))
        assertEquals(setOf("items", "nextCursor"), page.fieldNames().asSequence().toSet())
        val item = page["items"].single()
        assertEquals(first.toString(), item["draftId"].asText())
        assertEquals("\n" + "😀".repeat(159), item["preview"].asText())
        val cursor = page["nextCursor"].asText()
        expect(call("$base?limit=1&cursor=${cursor}x", subject), 400, "INVALID_CURSOR")
        expect(call("$base?limit=1&cursor=$cursor", other), 400, "INVALID_CURSOR")
        expect(call("$base?limit=2&cursor=$cursor", subject), 400, "INVALID_CURSOR")
        val next = ok(call("$base?limit=1&cursor=$cursor", subject))
        assertEquals(second.toString(), next["items"].single()["draftId"].asText())
        sql.update("UPDATE app.draft SET updated_at='2026-12-06' WHERE id=?", third)
        assertTrue(ok(call("$base?limit=1&cursor=${next["nextCursor"].asText()}", subject))["items"].isEmpty)
        assertEquals(third.toString(), ok(call("$base?limit=1", subject))["items"].single()["draftId"].asText())
        assertEquals(3, sql.queryForObject("SELECT count(*) FROM app.draft WHERE author_id=?", Int::class.java, owner))
        assertEquals(0, sql.queryForObject("SELECT count(*) FROM app.command_receipt WHERE actor_id=?", Int::class.java, owner))
    }

    /** 같은 시각의 남은 행과 더 오래된 행을 합칠 때 시각이 UUID보다 앞서는 순서를 확인한다. */
    @Test
    fun draftListMergesTheTwoCursorRangesByTimeBeforeId() {
        val (subject, owner) = member()
        val newest = UUID.fromString("f0000000-0000-4000-8000-000000000001")
        val firstTie = UUID.fromString("90000000-0000-4000-8000-000000000001")
        val secondTie = UUID.fromString("90000000-0000-4000-8000-000000000002")
        val older = UUID.fromString("10000000-0000-4000-8000-000000000002")
        val oldest = UUID.fromString("10000000-0000-4000-8000-000000000001")
        seedDraft(newest, owner, "2026-12-04T12:00:00.124Z")
        seedDraft(firstTie, owner, "2026-12-04T12:00:00.123Z")
        seedDraft(secondTie, owner, "2026-12-04T12:00:00.123Z")
        seedDraft(older, owner, "2026-12-04T12:00:00.122Z")
        seedDraft(oldest, owner, "2026-12-04T12:00:00.121Z")

        val base = "/v1/me/drafts?limit=2"
        val first = ok(call(base, subject))
        assertEquals(listOf(newest.toString(), firstTie.toString()), draftIds(first))
        val mixed = ok(call("$base&cursor=${first["nextCursor"].asText()}", subject))
        assertEquals(listOf(secondTie.toString(), older.toString()), draftIds(mixed))
        assertEquals(listOf("2026-12-04T12:00:00.123Z", "2026-12-04T12:00:00.122Z"), mixed["items"].map { it["updatedAt"].asText() })
        val last = ok(call("$base&cursor=${mixed["nextCursor"].asText()}", subject))
        assertEquals(listOf(oldest.toString()), draftIds(last))
        assertTrue(last["nextCursor"].isNull)
    }

    /** 빈 목록과 동률이 밀집한 여러 페이지에서 응답 크기와 실제 조회 비용을 확인한다. */
    @Test
    fun draftListMeasuresProductionQueryAcrossPages() {
        val (emptySubject, _) = member()
        val (smallSubject, smallOwner) = member()
        val (subject, owner) = member()
        val base = "/v1/me/drafts"
        seedListDrafts(smallOwner, ownerSlot = 1, size = 3)
        seedListDrafts(owner, ownerSlot = 2, size = 1042, variedDocuments = true)
        for (ownerSlot in 3..6) seedListDrafts(member().second, ownerSlot, size = 1536)

        val photo = asset(owner)
        val photoDraft = UUID.fromString("44000000-0000-4000-8000-000000000001")
        val photoDocument = document(body = "\uFFFC\n" + "😀".repeat(170))
        photoDocument.set<JsonNode>("images", mapper.readTree("""[{"id":"cost-photo","offset":0,"assetId":"$photo","source":"library","description":"","credit":"","width":64,"height":64}]"""))
        seedDraft(photoDraft, owner, "2026-12-04T12:01:00Z", photoDocument)
        sql.update("INSERT INTO app.document_reference(id,draft_id,occurrence_key,kind,asset_id,start_offset) VALUES(?,?,'image:cost-photo','image',?,0)", UUID.randomUUID(), photoDraft, photo)
        val terminal = UUID.fromString("44000000-0000-4000-8000-000000000002")
        seedDraft(terminal, owner, "2026-12-04T12:02:00Z")
        publishFixture(terminal, owner)
        admin("ANALYZE app.draft; ANALYZE app.app_user")

        val expected = listOf(photoDraft.toString()) + (1..1042).map { listFixtureId(it, ownerSlot = 2) }
        val before = draftListStorageFingerprint()
        val measurements = mutableMapOf<String, Map<String, Any>>()
        assertEquals(emptyList<String>(), draftIds(measureDraftList("empty20", base, emptySubject, measurements)))
        val small = measureDraftList("small20", base, smallSubject, measurements)
        assertEquals((1..3).map { listFixtureId(it, ownerSlot = 1) }, draftIds(small))
        assertTrue(small["nextCursor"].isNull)
        val first = measureDraftList("first1", "$base?limit=1", subject, measurements)
        assertEquals(expected.take(1), draftIds(first))
        assertEquals("\n" + "😀".repeat(159), first["items"][0]["preview"].asText())
        assertEquals(expected.take(20), draftIds(measureDraftList("first20", base, subject, measurements)))
        var page = measureDraftList("first100", "$base?limit=100", subject, measurements)
        assertEquals(expected.take(100), draftIds(page))
        val firstCursor = page["nextCursor"].asText()
        expect(call("$base?limit=100&cursor=$firstCursor", smallSubject), 400, "INVALID_CURSOR")
        expect(call("$base?limit=20&cursor=$firstCursor", subject), 400, "INVALID_CURSOR")
        for (consumed in 100..1000 step 100) {
            val next = "$base?limit=100&cursor=${page["nextCursor"].asText()}"
            page = when (consumed) {
                100, 700, 900, 1000 -> measureDraftList("after${consumed}At100", next, subject, measurements)
                else -> ok(call(next, subject))
            }
            assertEquals(expected.drop(consumed).take(100), draftIds(page))
        }
        assertTrue(page["nextCursor"].isNull)
        assertEquals(before, draftListStorageFingerprint())
        val deepTiePage = measurements.getValue("after700At100")
        assertTrue((deepTiePage.getValue("filteredRows") as Int) < (deepTiePage.getValue("items") as Int), "Previously returned rows must not dominate the tied page scan")

        val runtime = sql.queryForMap(
            """
            SELECT current_database() AS database, current_user AS role,
                   current_setting('server_version') AS version, current_setting('server_encoding') AS encoding,
                   has_table_privilege(current_user,'app.draft','SELECT') AS draft_select,
                   has_schema_privilege(current_user,'app','CREATE') AS app_create,
                   has_schema_privilege(current_user,'auth','USAGE') AS auth_usage,
                   pg_relation_size('app.db_cnt_01_ix_1') AS index_bytes
            """.trimIndent(),
        )
        assertEquals("kostolany_integration_stage7", runtime["database"])
        assertEquals("foundation_runtime", runtime["role"])
        assertEquals("UTF8", runtime["encoding"])
        assertEquals(true, runtime["draft_select"])
        assertEquals(false, runtime["app_create"])
        assertEquals(false, runtime["auth_usage"])

        val output = Path.of(System.getProperty("project.root"), "build", "reports", "draft-stage7", "query-cost", "measurement.json")
        Files.createDirectories(output.parent)
        mapper.writerWithDefaultPrettyPrinter().writeValue(output.toFile(), mapOf("runtime" to runtime, "requests" to measurements))
    }

    /** 다른 계정의 UUID가 목록 ID 사이에 섞이도록 초안과 동률 수정 시각을 생성한다. */
    private fun seedListDrafts(owner: UUID, ownerSlot: Int, size: Int, variedDocuments: Boolean = false) {
        sql.update(
            """
            INSERT INTO app.draft(id,author_id,document,document_version,created_at,updated_at)
            SELECT ('42000000-0000-4000-8000-' || lpad(to_hex(n*8+?),12,'0'))::uuid, ?,
                   jsonb_build_object('schemaVersion',3,'version',0,'title','합성 초안 ' || n,
                       'body',repeat('합성😀x',CASE WHEN NOT ? THEN 12 WHEN n%257=0 THEN 2048 WHEN n%4=0 THEN 256 ELSE 12 END),
                       'blocks',jsonb_build_array('paragraph'),'marks','[]'::jsonb,'images','[]'::jsonb,'mentions','[]'::jsonb),
                   0, TIMESTAMPTZ '2026-12-04 11:00:00+00', TIMESTAMPTZ '2026-12-04 12:00:00+00'
                       - (CASE WHEN n<=120 THEN (n-1)/4 WHEN n<=820 THEN 30 ELSE 31+(n-821)/4 END) * INTERVAL '1 second'
            FROM generate_series(1,?) n
            """.trimIndent(),
            ownerSlot,
            owner,
            variedDocuments,
            size,
        )
    }

    /** 고정된 삽입 식과 같은 UUID로 계정별 기대 순서를 대조한다. */
    private fun listFixtureId(ordinal: Int, ownerSlot: Int): String = "42000000-0000-4000-8000-${(ordinal * 8 + ownerSlot).toString(16).padStart(12, '0')}"

    /** HTTP에서 성공한 조회를 세고 제품과 같은 SQL과 바인딩으로 실행 계획을 확인한다. */
    private fun measureDraftList(label: String, path: String, subject: UUID, measurements: MutableMap<String, Map<String, Any>>): JsonNode {
        val statements = ConcurrentLinkedQueue<String>()
        val listQuery = AtomicReference<Pair<String, Array<*>>>()
        val installed = ReadingJdbcObservation.afterSuccessfulQuery.compareAndSet(null) { statement, arguments ->
            statements.add(statement)
            if (statement.contains("FROM app.draft")) check(listQuery.compareAndSet(null, statement to (arguments.last() as Array<*>)))
        }
        check(installed)
        val attemptsBeforeRequest = ReadingJdbcObservation.queries.get()
        val response = try {
            call(path, subject)
        } finally {
            ReadingJdbcObservation.afterSuccessfulQuery.set(null)
        }
        val page = ok(response)
        val queryAttempts = ReadingJdbcObservation.queries.get() - attemptsBeforeRequest
        assertEquals(statements.size, queryAttempts, "The request must not hide a failed JDBC query attempt")
        assertEquals(2, statements.size)
        assertEquals(1, statements.count { it.contains("FROM app.app_user") })
        assertTrue(response.headers().firstValue("Content-Encoding").isEmpty)
        val (statement, bindings) = checkNotNull(listQuery.get())
        val plan = database.runtime.connection.use { connection ->
            connection.isReadOnly = true
            connection.transactionIsolation = Connection.TRANSACTION_REPEATABLE_READ
            connection.prepareStatement("EXPLAIN (ANALYZE, BUFFERS, FORMAT JSON) $statement").use { query ->
                bindings.forEachIndexed { index, value -> query.setObject(index + 1, value) }
                query.executeQuery().use { rows ->
                    check(rows.next())
                    mapper.readTree(rows.getString(1)).single()
                }
            }
        }
        measurements[label] = mapOf(
            "items" to page["items"].size(),
            "sqlQueries" to statements.size,
            "queryAttempts" to queryAttempts,
            "bodyBytes" to response.body().toByteArray(Charsets.UTF_8).size,
            "filteredRows" to plan["Plan"].findValues("Rows Removed by Filter").sumOf { it.asInt() },
            "explain" to plan,
        )
        return page
    }

    /** 응답 순서를 비교할 때 서버가 보낸 ID만 읽는다. */
    private fun draftIds(page: JsonNode): List<String> = page["items"].map { it["draftId"].asText() }

    /** 읽기 전후의 원본과 참조 및 명령 확정 행을 원문 노출 없이 비교한다. */
    private fun draftListStorageFingerprint(): Map<String, Any> = sql.queryForMap(
        """
        SELECT (SELECT md5(string_agg(md5(to_jsonb(r)::text),'' ORDER BY id)) FROM app.draft r) AS drafts,
               (SELECT md5(string_agg(md5(to_jsonb(r)::text),'' ORDER BY id)) FROM app.document_reference r) AS references,
               (SELECT md5(string_agg(md5(to_jsonb(r)::text),'' ORDER BY actor_id,command_kind,operation_id)) FROM app.command_receipt r) AS commands,
               (SELECT md5(string_agg(md5(to_jsonb(r)::text),'' ORDER BY id)) FROM app.publish_receipt r) AS publications
        """.trimIndent(),
    )

    /** 본인만 저장 문서를 재개하며 종결 초안은 발행 참조만 받는다. */
    @Test
    fun draftResumeDistinguishesEditableAndPublished() {
        val (subject, owner) = member()
        val (other, _) = member()
        val id = UUID.randomUUID()
        val path = "/v1/me/drafts/$id"
        seedDraft(id, owner, "2026-12-04T00:00:00Z")
        val draft = ok(call(path, subject))
        assertEquals("editable", draft["state"].asText())
        assertEquals("본문", draft["document"]["body"].asText())
        assertEquals(owner.toString(), draft["ownerId"].asText())
        assertTrue(draft["publishing"]["publicationId"].isNull)
        assertEquals(false, draft["publishing"]["unlisted"].asBoolean())
        expect(call(path, other), 404, "RESOURCE_NOT_FOUND")
        expect(call("/v1/me/drafts/${UUID.randomUUID()}", subject), 404, "RESOURCE_NOT_FOUND")
        expect(call("/v1/me/drafts/bad", subject), 400, "VALIDATION_FAILED")
        expect(call("$path?ownerId=$owner", subject), 400, "VALIDATION_FAILED")
        val (story, revision) = publishFixture(id, owner)
        val terminal = ok(call(path, subject))
        assertEquals("published", terminal["state"].asText())
        assertEquals(2, terminal["storedVersion"].asInt())
        assertEquals(story.toString(), terminal["storyId"].asText())
        assertEquals(revision.toString(), terminal["revisionId"].asText())
        assertFalse(terminal.has("document"))
        assertFalse(terminal.has("publishing"))
        assertTrue(ok(call("/v1/me/drafts", subject))["items"].isEmpty)
        expect(call(path, other), 404, "RESOURCE_NOT_FOUND")
        try {
            admin("REVOKE SELECT ON app.draft FROM foundation_runtime")
            expect(call(path, subject), 503, "WRITE_RETRY_REQUIRED", "later")
            expect(call("/v1/me/drafts", subject), 503, "WRITE_RETRY_REQUIRED", "later")
        } finally {
            admin("GRANT SELECT ON app.draft TO foundation_runtime")
        }
        assertEquals(terminal, ok(call(path, subject)))
    }

    /** 이미 발행된 초안을 재현하되 발행 경로는 호출하거나 등록하지 않는다. */
    private fun publishFixture(draft: UUID, owner: UUID): Pair<UUID, UUID> {
        val story = UUID.randomUUID()
        val revision = UUID.randomUUID()
        val operation = UUID.randomUUID()
        val receipt = UUID.randomUUID()
        database.admin().use { connection ->
            connection.autoCommit = false
            connection.createStatement().use { statement ->
                statement.executeUpdate("INSERT INTO app.story(id,author_id,current_revision_id,kind,published_at) VALUES('$story','$owner','$revision','written','2090-12-07T00:00:00Z')")
                statement.executeUpdate("INSERT INTO app.published_revision(id,story_id,revision_number,kind,title,payload,reading_minutes,selection_schema_version,personal_passage_enabled,content_hash) SELECT '$revision','$story',1,'written',document->>'title',document,1,1,true,decode(repeat('01',32),'hex') FROM app.draft WHERE id='$draft'")
                statement.executeUpdate("INSERT INTO app.publish_receipt(id,draft_id,actor_id,operation_id,request_fingerprint,expected_stored_version,terminal_stored_version,document_version,story_id,revision_id,published_at) SELECT '$receipt',id,'$owner','$operation',decode(repeat('01',32),'hex'),stored_version,stored_version+1,document_version,'$story','$revision','2090-12-07T00:00:00Z' FROM app.draft WHERE id='$draft'")
                statement.executeUpdate("UPDATE app.draft SET state='published', document=NULL, stored_version=stored_version+1, updated_at='2090-12-07T00:00:00Z', terminal_at='2090-12-07T00:00:00Z' WHERE id='$draft'")
            }
            connection.commit()
        }
        return story to revision
    }

    /** 최초 저장과 후속 버전 및 종결 뒤의 재전송을 한 흐름으로 확인한다. */
    @Test
    fun draftSaveVersionsReplayAndTerminal() {
        val (subject, owner) = member()
        val (other, _) = member()
        val id = UUID.randomUUID()
        val path = "/v1/me/drafts/$id"
        expect(save(subject, id, command(expected = 1)), 409, "VERSION_CONFLICT", "reload")
        val empty = document(title = "", body = " \uFEFF")
        expect(save(subject, id, command(doc = empty)), 400, "EMPTY_NEW_DRAFT")
        val first = command()
        val written = ok(save(subject, id, first))
        assertEquals(first["operationId"], written["operationId"])
        assertEquals(1, written["appliedStoredVersion"].asInt())
        assertEquals(0, written["current"]["document"]["version"].asInt())
        assertFalse(written["replayed"].asBoolean())
        assertEquals(written["current"], ok(call(path, subject)))
        expect(save(other, id, first), 404, "RESOURCE_NOT_FOUND")
        expect(save(subject, UUID.randomUUID(), first), 409, "OPERATION_CONFLICT", "none")
        expect(save(subject, id, first.deepCopy().put("expectedStoredVersion", 1)), 409, "OPERATION_CONFLICT", "none")
        expect(save(subject, id, command(doc = document(version = 1))), 409, "VERSION_CONFLICT", "reload")
        expect(save(subject, id, command(expected = 1, doc = document(title = "다른 내용"))), 409, "DOCUMENT_VERSION_CONFLICT", "reload")

        val cleared = ok(save(subject, id, command(expected = 1, doc = document(version = 7, title = "", body = ""))))
        assertEquals(2, cleared["appliedStoredVersion"].asInt())
        assertEquals("", cleared["current"]["document"]["body"].asText())
        assertEquals(7, cleared["current"]["document"]["version"].asInt())
        val restored = ok(save(subject, id, command(expected = 2, doc = document(version = 8))))
        val keysReversed = mapper.createObjectNode()
        first.properties().asSequence().toList().reversed().forEach { (key, value) -> keysReversed.set<JsonNode>(key, value) }
        val reversedDocument = mapper.createObjectNode()
        first["document"].properties().asSequence().toList().reversed().forEach { (key, value) -> reversedDocument.set<JsonNode>(key, value) }
        keysReversed.set<JsonNode>("document", reversedDocument)
        val replay = ok(save(subject, id, keysReversed))
        assertTrue(replay["replayed"].asBoolean())
        assertEquals(1, replay["appliedStoredVersion"].asInt())
        assertEquals(restored["current"], replay["current"])
        publishFixture(id, owner)
        val terminal = ok(save(subject, id, first))
        assertEquals(1, terminal["appliedStoredVersion"].asInt())
        assertTrue(terminal["replayed"].asBoolean())
        assertEquals("published", terminal["current"]["state"].asText())
        assertEquals(4, terminal["current"]["storedVersion"].asInt())
        expect(save(subject, id, command(expected = 4, doc = document(version = 9))), 409, "DRAFT_ALREADY_PUBLISHED", "checkOperation")
    }

    /** 서버가 보존할 서식과 현재 토픽·자격·사진·이전 멘션을 검증한다. */
    @Test
    fun draftSaveVerifiesCurrentReferencesAndPreservesSnapshots() {
        val (subject, owner) = member()
        val (_, writer) = member()
        val (_, otherOwner) = member()
        val firstTopic = topic(51001)
        val secondTopic = topic(51002)
        val publication = UUID.randomUUID()
        val id = UUID.randomUUID()
        val photo = asset(owner)
        val foreign = asset(otherOwner)
        val profilePhoto = asset(owner, "profile")
        val unreadyPhoto = asset(owner, state = "preparing")
        sql.update("INSERT INTO app.publication(id,name) VALUES(?,'합성 출판물')", publication)
        sql.update("UPDATE app.profile SET name='작가',public_metadata=?::jsonb WHERE user_id=?", """{"handle":"author"}""", writer)
        val options = publishing(listOf(secondTopic, firstTopic), publication, true)
        val doc = pictured(photo, writer)
        expect(save(subject, id, command(doc = doc, options = options)), 409, "PUBLICATION_NOT_ALLOWED", "reload")
        assertEquals(0, sql.queryForObject("SELECT count(*) FROM app.draft WHERE id=?", Int::class.java, id))
        sql.update("INSERT INTO app.publication_write_access(user_id,publication_id) VALUES(?,?)", owner, publication)
        sql.update("UPDATE app.topic SET active=false WHERE id=?", firstTopic)
        expect(save(subject, id, command(doc = doc, options = options)), 400, "INVALID_TOPIC")
        sql.update("UPDATE app.topic SET active=true WHERE id=?", firstTopic)
        for (ineligible in listOf(foreign, profilePhoto, unreadyPhoto)) {
            expect(save(subject, id, command(doc = pictured(ineligible, writer), options = options)), 409, "ASSET_NOT_ATTACHABLE", "reload")
        }
        val wrongMetadata = pictured(photo, writer)
        (wrongMetadata["images"][0] as ObjectNode).put("width", 48)
        expect(save(subject, id, command(doc = wrongMetadata, options = options)), 400, "INVALID_ASSET_METADATA")
        val first = command(doc = doc, options = options)
        val initial = ok(save(subject, id, first))["current"]
        assertEquals(doc, initial["document"])
        assertEquals(options, initial["publishing"])
        assertEquals(2, sql.queryForObject("SELECT count(*) FROM app.document_reference WHERE draft_id=?", Int::class.java, id))
        assertEquals(0, sql.queryForObject("SELECT count(*) FROM app.story WHERE author_id=?", Int::class.java, owner))

        sql.update("UPDATE app.profile SET name='바뀐 작가' WHERE user_id=?", writer)
        val moved = doc.deepCopy().put("version", 1).put("body", "😀작가\n\uFFFC\n")
        (moved["images"][0] as ObjectNode).put("offset", 5)
        (moved["mentions"][0] as ObjectNode).put("start", 2).put("end", 4)
        ok(save(subject, id, command(expected = 1, doc = moved, options = options)))
        expect(save(subject, UUID.randomUUID(), command(doc = doc)), 400, "MENTION_TARGET_CHANGED")
        sql.update("UPDATE app.publication_write_access SET active=false WHERE user_id=? AND publication_id=?", owner, publication)
        sql.update("UPDATE app.asset SET state='deleting',delete_token=?,delete_lease_until=now()+interval '1 hour' WHERE id=?", UUID.randomUUID(), photo)
        val replay = ok(save(subject, id, first))
        assertEquals(1, replay["appliedStoredVersion"].asInt())
        assertEquals(moved, replay["current"]["document"])
        val replaced = ok(save(subject, id, command(expected = 2, doc = document(version = 2))))
        assertEquals(3, replaced["appliedStoredVersion"].asInt())
        assertEquals(0, sql.queryForObject("SELECT count(*) FROM app.document_reference WHERE draft_id=?", Int::class.java, id))
        assertEquals(0, sql.queryForObject("SELECT count(*) FROM app.draft_topic WHERE draft_id=?", Int::class.java, id))
        assertEquals("deleting", sql.queryForObject("SELECT state FROM app.asset WHERE id=?", String::class.java, photo))
    }

    /** 하나의 준비 사진이 여러 위치에 쓰여도 보호는 한 번만 옮기며 재전송에 다시 쓰지 않는다. */
    @Test
    fun draftTransfersPhotoPreparationOnce() {
        val (subject, owner) = member()
        val (_, writer) = member()
        sql.update("UPDATE app.profile SET name='작가',public_metadata=?::jsonb WHERE user_id=?", """{"handle":"author"}""", writer)
        val photo = asset(owner)
        val ready = preparation(owner, photo, version = 4)
        val draft = UUID.randomUUID()
        val doc = pictured(photo, writer).put("body", "작가\n\uFFFC\n\uFFFC\n")
        (doc["blocks"] as ArrayNode).add("paragraph")
        val images = doc["images"] as ArrayNode
        images.add((images[0] as ObjectNode).deepCopy().put("id", "second").put("offset", 5))
        val first = command(doc = doc)
        val state = ok(save(subject, draft, first))["current"]
        val transferred = preparationState(ready)
        assertEquals("transferred", transferred["protection_state"])
        assertEquals(5L, transferred["version"])
        assertEquals("ready", transferred["state"])
        assertEquals(state["updatedAt"].asText(), transferred["updated_at"])
        assertEquals(2, sql.queryForObject("SELECT count(*) FROM app.document_reference WHERE draft_id=? AND asset_id=?", Int::class.java, draft, photo))

        val replay = ok(save(subject, draft, first))
        assertTrue(replay["replayed"].asBoolean())
        assertEquals(transferred, preparationState(ready))
        ok(save(subject, draft, command(expected = 1, doc = doc.deepCopy().put("version", 1))))
        assertEquals(transferred, preparationState(ready))

        val exhaustedPhoto = asset(owner)
        val exhausted = preparation(owner, exhaustedPhoto, version = 9007199254740991L)
        val absent = UUID.randomUUID()
        expect(save(subject, absent, command(doc = pictured(exhaustedPhoto, writer))), 409, "VERSION_EXHAUSTED", "none")
        assertEquals("active", preparationState(exhausted)["protection_state"])
        assertEquals(0, sql.queryForObject("SELECT count(*) FROM app.draft WHERE id=?", Int::class.java, absent))
    }

    /** 참조와 보호 이전은 receipt의 지연 실패와 함께 원상 복구된다. */
    @Test
    fun draftRollsBackPhotoPreparationTransfer() {
        val (subject, owner) = member()
        val (_, writer) = member()
        sql.update("UPDATE app.profile SET name='작가',public_metadata=?::jsonb WHERE user_id=?", """{"handle":"author"}""", writer)
        val photo = asset(owner)
        val ready = preparation(owner, photo, version = 8)
        val active = preparationState(ready)
        val draft = UUID.randomUUID()
        val topic = topic(51005)
        val first = command(doc = pictured(photo, writer), options = publishing(listOf(topic)))
        val operation = UUID.fromString(first["operationId"].asText())
        try {
            admin("CREATE FUNCTION app.draft_preparation_commit_test() RETURNS trigger LANGUAGE plpgsql AS 'BEGIN RAISE EXCEPTION USING ERRCODE=''23514'', MESSAGE=''synthetic commit failure''; END'; CREATE CONSTRAINT TRIGGER draft_preparation_commit_test AFTER INSERT ON app.command_receipt DEFERRABLE INITIALLY DEFERRED FOR EACH ROW WHEN (NEW.target_id='$draft') EXECUTE FUNCTION app.draft_preparation_commit_test()")
            expect(save(subject, draft, first), 500, "INTERNAL_ERROR", "checkOperation")
            assertEquals(active, preparationState(ready))
            assertEquals(0, sql.queryForObject("SELECT count(*) FROM app.draft WHERE id=?", Int::class.java, draft))
            assertEquals(0, sql.queryForObject("SELECT count(*) FROM app.document_reference WHERE draft_id=?", Int::class.java, draft))
            assertEquals(0, sql.queryForObject("SELECT count(*) FROM app.command_receipt WHERE actor_id=? AND operation_id=?", Int::class.java, owner, operation))
        } finally {
            admin("DROP TRIGGER IF EXISTS draft_preparation_commit_test ON app.command_receipt; DROP FUNCTION IF EXISTS app.draft_preparation_commit_test()")
        }
        val result = overlap(
            { it.executeUpdate("UPDATE app.asset_preparation SET updated_at=updated_at WHERE id='$ready'") },
            { save(subject, draft, first) },
            whileBlocked = {
                database.admin().use { observer ->
                    observer.autoCommit = false
                    try {
                        observer.createStatement().use { statement ->
                            statement.executeQuery("SELECT id FROM app.topic WHERE id='$topic' FOR NO KEY UPDATE NOWAIT").use { assertTrue(it.next()) }
                            statement.executeQuery("SELECT id FROM app.asset WHERE id='$photo' FOR UPDATE NOWAIT").use { assertTrue(it.next()) }
                        }
                    } finally {
                        observer.rollback()
                    }
                }
            },
        ).single()
        ok(result)
        assertEquals("transferred", preparationState(ready)["protection_state"])
        assertEquals(9L, preparationState(ready)["version"])
    }

    /** 검증된 사진에 연결한 합성 준비 보호를 제약이 활성화된 DB에 저장한다. */
    private fun preparation(owner: UUID, asset: UUID, version: Long): UUID {
        val id = UUID.randomUUID()
        sql.update(
            """
            INSERT INTO app.asset_preparation(
                id,actor_id,asset_id,operation_id,request_fingerprint,purpose,state,version,
                staging_bucket,staging_key,declared_mime,declared_size,declared_width,declared_height,transform_version,
                deadline_at,protection_expires_at,completed_at
            ) VALUES(?,?,?,?,decode(repeat('03',32),'hex'),'editor','ready',?,
                'synthetic-staging',?,'image/jpeg',100,64,64,1,now()+interval '24 hours',now()+interval '2 days',now())
            """.trimIndent(),
            id,
            owner,
            asset,
            UUID.randomUUID(),
            version,
            "staging/$id",
        )
        return id
    }

    /** 준비 상태와 버전 및 확정 시각만 독립 연결에서 비교한다. */
    private fun preparationState(id: UUID): Map<String, Any> = sql.queryForMap(
        "SELECT protection_state,version,state,to_char(updated_at AT TIME ZONE 'UTC','YYYY-MM-DD\"T\"HH24:MI:SS.MS\"Z\"') AS updated_at FROM app.asset_preparation WHERE id=?",
        id,
    )

    /** 입력의 존재와 타입 및 문서 표현 경계를 HTTP 요청으로 거절한다. */
    @Test
    fun draftInputBoundariesAndTransport() {
        val (subject, owner) = member()
        val id = UUID.randomUUID()
        val path = "/v1/me/drafts/$id"
        val valid = command()
        expect(call(path, bearer = "bad"), 401, "AUTH_INVALID")
        expect(call(path, UUID.randomUUID()), 409, "ACCOUNT_NOT_INITIALIZED")
        expect(call(path, subject, method = "GET", input = "{}"), 400, "VALIDATION_FAILED")
        expect(call(path, subject, method = "PUT", input = valid.toString(), headers = mapOf("Content-Type" to "text/plain")), 415, "UNSUPPORTED_MEDIA_TYPE")
        expect(call("$path?debug=1", subject, method = "PUT", input = valid.toString()), 400, "VALIDATION_FAILED")
        for (field in listOf("operationId", "expectedStoredVersion", "document", "publishing")) {
            expect(save(subject, id, valid.deepCopy().apply { remove(field) }), 400, "VALIDATION_FAILED")
            expect(save(subject, id, valid.deepCopy().putNull(field)), 400, "VALIDATION_FAILED")
        }
        for (invalid in listOf(
            valid.deepCopy().put("expectedStoredVersion", -1),
            valid.deepCopy().put("expectedStoredVersion", 9007199254740992L),
            valid.deepCopy().put("expectedStoredVersion", "0"),
            valid.deepCopy().put("operationId", "short"),
            valid.deepCopy().put("ownerId", owner.toString()),
            valid.deepCopy().apply { (get("publishing") as ObjectNode).remove("publicationId") },
            valid.deepCopy().apply { (get("publishing") as ObjectNode).set<JsonNode>("topicIds", mapper.createArrayNode().addNull()) },
            valid.deepCopy().apply { (get("publishing") as ObjectNode).put("unlisted", "false") },
        )) {
            expect(save(subject, id, invalid), 400, "VALIDATION_FAILED")
        }
        expect(call(path, subject, method = "PUT", input = valid.toString().replace("\"schemaVersion\":3", "\"schemaVersion\":3,\"schemaVersion\":3")), 400, "VALIDATION_FAILED")
        val invalidDocs = listOf(
            document().put("schemaVersion", 2), document(body = "\r\n"), document(body = "\u0000"), document(body = "\uFFFC\n"),
            document(title = "😀".repeat(5001)), document(body = "😀".repeat(250001)),
            document().apply { set<JsonNode>("blocks", mapper.createArrayNode()) },
            document(body = "😀").apply { set<JsonNode>("marks", mapper.readTree("""[{"kind":"bold","start":1,"end":2}]""")) },
            document().apply { set<JsonNode>("marks", mapper.readTree("""[{"kind":"link","start":0,"end":1,"url":"https://user@example.test"}]""")) },
            document().apply { set<JsonNode>("marks", mapper.readTree("""[{"kind":"bold","start":0,"end":1,"url":null}]""")) },
        )
        invalidDocs.forEach { expect(save(subject, id, command(doc = it)), 400, "VALIDATION_FAILED") }
        val lone = valid.toString().replace("본문", "\\ud800")
        expect(call(path, subject, method = "PUT", input = lone), 400, "VALIDATION_FAILED")
        expect(call(path, subject, method = "PUT", input = " ".repeat(2 * 1024 * 1024 + 1)), 413, "PAYLOAD_TOO_LARGE")
        assertEquals(0, sql.queryForObject("SELECT count(*) FROM app.draft WHERE author_id=?", Int::class.java, owner))
        val original = document(title = "  e\u0301 😀  ", body = "안녕\n끝")
        (original["blocks"] as ArrayNode).set(0, mapper.nodeFactory.textNode("quote"))
        original.set<JsonNode>("marks", mapper.readTree("""[{"kind":"link","start":0,"end":2,"url":"https://example.test/path?q=1"}]"""))
        assertEquals(original, ok(save(subject, id, command(doc = original)))["current"]["document"])
        sql.update("UPDATE app.draft SET stored_version=9007199254740991 WHERE id=?", id)
        expect(save(subject, id, command(expected = 9007199254740991, doc = document(version = 1))), 409, "VERSION_EXHAUSTED", "none")
    }

    /** 실제 계정 잠금 뒤에서 대기한 최초 저장과 버전 충돌을 확인한다. */
    @Test
    fun draftSameActorCommandsWaitAndResolveOnce() {
        val (subject, owner) = member()
        val id = UUID.randomUUID()
        val first = command()
        val same = overlap(
            { it.executeUpdate("UPDATE app.app_user SET account_kind=account_kind WHERE id='$owner'") },
            { save(subject, id, first) },
            { save(subject, id, first) },
        ).map(::ok)
        assertEquals(listOf(false, true), same.map { it["replayed"].asBoolean() }.sorted())
        assertTrue(same.all { it["appliedStoredVersion"].asInt() == 1 })
        val operation = command(expected = 1, doc = document(version = 1, title = "첫 경쟁"))
        val different = operation.deepCopy().apply { (get("document") as ObjectNode).put("title", "둘째 경쟁") }
        val conflict = overlap(
            { it.executeUpdate("UPDATE app.app_user SET account_kind=account_kind WHERE id='$owner'") },
            { save(subject, id, operation) },
            { save(subject, id, different) },
        )
        assertEquals(listOf(200, 409), conflict.map { it.statusCode() }.sorted())
        expect(conflict.single { it.statusCode() == 409 }, 409, "OPERATION_CONFLICT", "none")
        val stale = overlap(
            { it.executeUpdate("UPDATE app.app_user SET account_kind=account_kind WHERE id='$owner'") },
            { save(subject, id, command(expected = 2, doc = document(version = 2, title = "변경 A"))) },
            { save(subject, id, command(expected = 2, doc = document(version = 2, title = "변경 B"))) },
        )
        assertEquals(listOf(200, 409), stale.map { it.statusCode() }.sorted())
        expect(stale.single { it.statusCode() == 409 }, 409, "VERSION_CONFLICT", "reload")
        assertEquals(3, sql.queryForObject("SELECT stored_version FROM app.draft WHERE id=?", Int::class.java, id))
        assertEquals(3, sql.queryForObject("SELECT count(*) FROM app.command_receipt WHERE actor_id=?", Int::class.java, owner))
    }

    /** 두 계정의 최초 저장은 커밋된 PK 소유자를 변경할 수 없다. */
    @Test
    fun draftFirstInsertRaceKeepsOriginalOwner() {
        val (subject, owner) = member()
        val (other, otherOwner) = member()
        val id = UUID.randomUUID()
        try {
            admin("CREATE FUNCTION app.draft_test_pause() RETURNS trigger LANGUAGE plpgsql AS 'BEGIN PERFORM pg_advisory_xact_lock(74329); RETURN NEW; END'; CREATE TRIGGER draft_test_pause AFTER INSERT ON app.draft FOR EACH ROW WHEN (NEW.id='$id' AND NEW.author_id='$owner') EXECUTE FUNCTION app.draft_test_pause()")
            val results = overlap(
                { it.executeQuery("SELECT pg_advisory_xact_lock(74329)").close() },
                { save(subject, id, command()) },
                { save(other, id, command()) },
            )
            ok(results.first())
            expect(results.last(), 404, "RESOURCE_NOT_FOUND")
            assertEquals(owner, sql.queryForObject("SELECT author_id FROM app.draft WHERE id=?", UUID::class.java, id))
            assertEquals(0, sql.queryForObject("SELECT count(*) FROM app.command_receipt WHERE actor_id=?", Int::class.java, otherOwner))
        } finally {
            admin("DROP TRIGGER IF EXISTS draft_test_pause ON app.draft; DROP FUNCTION IF EXISTS app.draft_test_pause()")
        }
    }

    /** 토픽 철회와 사진 삭제 상태가 먼저 확정되면 쓰기의 현재 조건이 실패한다. */
    @Test
    fun draftCurrentCatalogAndAssetWaitForTheirWriters() {
        val (subject, owner) = member()
        val (_, writer) = member()
        val topic = topic(51003)
        val photo = asset(owner)
        val id = UUID.randomUUID()
        sql.update("UPDATE app.profile SET name='작가',public_metadata=?::jsonb WHERE user_id=?", """{"handle":"author"}""", writer)
        val withdrawn = overlap(
            { it.executeUpdate("UPDATE app.topic SET active=false WHERE id='$topic'") },
            { save(subject, id, command(options = publishing(listOf(topic)))) },
        ).single()
        expect(withdrawn, 400, "INVALID_TOPIC")
        val deleting = overlap(
            { it.executeUpdate("UPDATE app.asset SET state='deleting',delete_token='${UUID.randomUUID()}',delete_lease_until=now()+interval '1 hour' WHERE id='$photo'") },
            { save(subject, id, command(doc = pictured(photo, writer))) },
        ).single()
        expect(deleting, 409, "ASSET_NOT_ATTACHABLE", "reload")
        assertEquals(0, sql.queryForObject("SELECT count(*) FROM app.draft WHERE id=?", Int::class.java, id))
        assertEquals(0, sql.queryForObject("SELECT count(*) FROM app.command_receipt WHERE actor_id=?", Int::class.java, owner))
    }

    /** 조회가 대기하더라도 이미 정한 읽기 거래의 문서와 목록 결과를 유지한다. */
    @Test
    fun draftReadersObserveAWholeCommittedState() {
        val (subject, _) = member()
        val id = UUID.randomUUID()
        val path = "/v1/me/drafts/$id"
        ok(save(subject, id, command()))
        val results = overlap(
            {
                it.execute("LOCK TABLE app.draft IN ACCESS EXCLUSIVE MODE")
                it.executeUpdate("UPDATE app.draft SET document=jsonb_set(document,'{title}','\"커밋 후\"'),updated_at=now() WHERE id='$id'")
            },
            { call(path, subject) },
            { call("/v1/me/drafts?limit=1", subject) },
        ).map(::ok)
        assertEquals("제목", results[0]["document"]["title"].asText())
        assertEquals("제목", results[1]["items"].single()["title"].asText())
        assertEquals("커밋 후", ok(call(path, subject))["document"]["title"].asText())
    }

    /** receipt 쓰기와 결과 구성 및 지연 제약의 실패가 본문과 참조를 함께 되돌린다. */
    @Test
    fun draftRollbackAndResponseRecoveryShareOneCommit() {
        val (subject, owner) = member()
        val (_, writer) = member()
        val photo = asset(owner)
        val topic = topic(51004)
        val id = UUID.randomUUID()
        val path = "/v1/me/drafts/$id"
        sql.update("UPDATE app.profile SET name='작가',public_metadata=?::jsonb WHERE user_id=?", """{"handle":"author"}""", writer)
        val baseline = ok(save(subject, id, command()))["current"]
        val update = command(expected = 1, doc = pictured(photo, writer).put("version", 1), options = publishing(listOf(topic)))
        for (phase in listOf("receipt", "projection", "commit")) {
            val trigger = when (phase) {
                "receipt" -> "CREATE TRIGGER draft_test_reject BEFORE INSERT ON app.command_receipt"
                "projection" -> "CREATE TRIGGER draft_test_reject AFTER INSERT ON app.command_receipt"
                else -> "CREATE CONSTRAINT TRIGGER draft_test_reject AFTER INSERT ON app.command_receipt DEFERRABLE INITIALLY DEFERRED"
            }
            val action = if (phase == "projection") "DELETE FROM app.document_reference WHERE draft_id=NEW.target_id; RETURN NEW;" else "RAISE EXCEPTION USING ERRCODE=''23514'', MESSAGE=''draft test failure'';"
            try {
                admin("CREATE FUNCTION app.draft_test_reject() RETURNS trigger LANGUAGE plpgsql AS 'BEGIN $action END'; $trigger FOR EACH ROW WHEN (NEW.target_id='$id' AND NEW.applied_version=2) EXECUTE FUNCTION app.draft_test_reject()")
                expect(save(subject, id, update), 500, "INTERNAL_ERROR", "checkOperation")
                assertEquals(baseline, ok(call(path, subject)))
                assertEquals(0, sql.queryForObject("SELECT count(*) FROM app.draft_topic WHERE draft_id=?", Int::class.java, id))
                assertEquals(0, sql.queryForObject("SELECT count(*) FROM app.document_reference WHERE draft_id=?", Int::class.java, id))
                assertEquals(1, sql.queryForObject("SELECT count(*) FROM app.command_receipt WHERE actor_id=?", Int::class.java, owner))
            } finally {
                admin("DROP TRIGGER IF EXISTS draft_test_reject ON app.command_receipt; DROP FUNCTION IF EXISTS app.draft_test_reject()")
            }
        }

        val request = HttpRequest.newBuilder(URI("http://127.0.0.1:${app.webServer.port}$path"))
            .timeout(Duration.ofSeconds(15)).header("Authorization", "Bearer ${token(subject)}")
            .header("Content-Type", "application/json").PUT(HttpRequest.BodyPublishers.ofString(update.toString())).build()
        assertEquals(200, client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode())
        val recovered = ok(save(subject, id, update))
        assertTrue(recovered["replayed"].asBoolean())
        assertEquals(2, recovered["appliedStoredVersion"].asInt())
        assertEquals(recovered["current"], ok(call(path, subject)))
        assertEquals(2, sql.queryForObject("SELECT count(*) FROM app.document_reference WHERE draft_id=?", Int::class.java, id))
        assertEquals(2, sql.queryForObject("SELECT count(*) FROM app.command_receipt WHERE actor_id=?", Int::class.java, owner))
    }

    /** 별도 연결이 잠금을 유지하는 동안 실제 대기 세션을 관찰한 뒤에만 확정한다. */
    private fun overlap(prepare: (Statement) -> Unit, vararg work: () -> HttpResponse<String>, whileBlocked: () -> Unit = {}): List<HttpResponse<String>> {
        val workers = Executors.newFixedThreadPool(work.size)
        try {
            database.admin().use { holder ->
                holder.autoCommit = false
                try {
                    holder.createStatement().use(prepare)
                    val pending = work.mapIndexed { index, request ->
                        val ready = CountDownLatch(1)
                        val invoked = workers.submit<HttpResponse<String>> {
                            ready.countDown()
                            request()
                        }
                        assertTrue(ready.await(5, TimeUnit.SECONDS))
                        awaitBlocked(index + 1)
                        assertFalse(invoked.isDone, "HTTP completed before the blocking transaction committed")
                        invoked
                    }
                    whileBlocked()
                    holder.commit()
                    return pending.map { it.get(15, TimeUnit.SECONDS) }
                } finally {
                    holder.rollback()
                }
            }
        } finally {
            workers.shutdownNow()
            assertTrue(workers.awaitTermination(10, TimeUnit.SECONDS))
        }
    }

    /** PostgreSQL이 보고한 잠금 대기만 순서의 증거로 사용한다. */
    private fun awaitBlocked(expected: Int) {
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5)
        database.admin().use { observer ->
            observer.createStatement().use { statement ->
                while (System.nanoTime() < deadline) {
                    val blocked = statement.executeQuery("SELECT count(*) FROM pg_stat_activity WHERE datname=current_database() AND usename='foundation_runtime' AND wait_event_type='Lock' AND cardinality(pg_blocking_pids(pid))>0").use {
                        it.next()
                        it.getInt(1)
                    }
                    if (blocked >= expected) return
                    LockSupport.parkNanos(TimeUnit.MILLISECONDS.toNanos(10))
                }
            }
        }
        error("Did not observe $expected blocked draft database sessions")
    }

    /** 유효한 편집 문서를 만든 뒤 시험별로 한 조건만 바꾼다. */
    private fun document(version: Int = 0, title: String = "제목", body: String = "본문"): ObjectNode {
        val value = mapper.createObjectNode().put("schemaVersion", 3).put("version", version).put("title", title).put("body", body)
        val blocks = value.putArray("blocks")
        body.split('\n').forEach { blocks.add("paragraph") }
        value.putArray("marks")
        value.putArray("images")
        value.putArray("mentions")
        return value
    }

    /** 계약의 명시적인 null과 토픽 순서를 포함한 옵션을 구성한다. */
    private fun publishing(topics: List<UUID> = emptyList(), publication: UUID? = null, unlisted: Boolean = false): ObjectNode {
        val value = mapper.createObjectNode().put("publicationId", publication?.toString()).put("unlisted", unlisted)
        val ids = value.putArray("topicIds")
        topics.forEach { ids.add(it.toString()) }
        return value
    }

    /** UUID가 고정된 저장 명령을 동일 입력으로 다시 보낼 수 있게 생성한다. */
    private fun command(expected: Long = 0, doc: ObjectNode = document(), options: ObjectNode = publishing()): ObjectNode {
        val value = mapper.createObjectNode().put("operationId", UUID.randomUUID().toString()).put("expectedStoredVersion", expected)
        value.set<JsonNode>("document", doc)
        value.set<JsonNode>("publishing", options)
        return value
    }

    /** 제품 저장 경로에 JSON 명령을 전송한다. */
    private fun save(subject: UUID, draft: UUID, input: ObjectNode): HttpResponse<String> = call("/v1/me/drafts/$draft", subject, method = "PUT", input = input.toString())

    /** 저장본 발행 명령을 실제 제품 경로에 전송한다. */
    private fun publishDraft(subject: UUID, draft: UUID, input: ObjectNode): HttpResponse<String> = call("/v1/me/drafts/$draft/publications", subject, method = "POST", input = input.toString())

    /** 실제 등록 카탈로그의 활성 상태와 순서를 시험에 사용한다. */
    private fun topic(position: Int): UUID {
        val id = UUID.randomUUID()
        sql.update("INSERT INTO app.topic(id,name,catalog_position,publishing_search_key) VALUES(?,'합성 주제',?,'synthetic topic')", id, position)
        return id
    }

    /** 검증된 파일 정보에 해당하는 전용 DB 행만 생성한다. */
    private fun asset(owner: UUID, purpose: String = "editor", state: String = "ready"): UUID {
        val id = UUID.randomUUID()
        sql.update("INSERT INTO app.asset(id,uploader_id,purpose,origin,state,storage_bucket,storage_key,mime_type,byte_size,width,height,sha256,ready_at) VALUES(?,?,?,'library',?,'synthetic',?,'image/jpeg',100,64,64,decode(repeat('02',32),'hex'),CASE WHEN ?='ready' THEN now() ELSE NULL END)", id, owner, purpose, state, id.toString(), state)
        return id
    }

    /** 사진과 멘션이 섞인 최소 문서를 입력으로 준비한다. */
    private fun pictured(photo: UUID, writer: UUID): ObjectNode {
        val doc = document(body = "작가\n\uFFFC\n")
        doc.set<JsonNode>("images", mapper.readTree("""[{"id":"photo","offset":3,"assetId":"$photo","source":"library","description":"당시 사진 설명","credit":"","width":64,"height":64}]"""))
        doc.set<JsonNode>("mentions", mapper.readTree("""[{"start":0,"end":2,"target":{"id":"$writer","name":"작가","handle":"author"}}]"""))
        return doc
    }

    /** 목록과 재개에 필요한 합성 초안만 제약을 적용한 실제 테이블에 추가한다. */
    private fun seedDraft(id: UUID, owner: UUID, time: String, doc: ObjectNode = document()) {
        sql.update("INSERT INTO app.draft(id, author_id, document, document_version, created_at, updated_at) VALUES(?,?,?::jsonb,0,?::timestamptz,?::timestamptz)", id, owner, doc.toString(), time, time)
    }

    /** 제품 입력을 우회해 합성 Auth와 이미 초기화된 사용자만 전용 DB에 만든다. */
    private fun member(): Pair<UUID, UUID> {
        val subject = UUID.randomUUID()
        val id = UUID.randomUUID()
        admin("INSERT INTO auth.users(id) VALUES ('$subject')")
        sql.update("INSERT INTO app.app_user(id,auth_subject,account_kind) VALUES(?,?,'existing')", id, subject)
        sql.update("INSERT INTO app.profile(user_id,name) VALUES(?,'공개 이름')", id)
        return subject to id
    }

    /** 실제 제품 검증기가 확인할 짧은 수명의 시험 인증을 만든다. */
    private fun token(subject: UUID, role: String = "authenticated"): String {
        val claims = JWTClaimsSet.Builder().issuer(issuer).subject(subject.toString()).audience("authenticated")
            .expirationTime(Date.from(Instant.now().plusSeconds(180))).claim("session_id", UUID.randomUUID().toString())
            .claim("role", role).claim("is_anonymous", false).claim("email", "hidden@example.test").build()
        return SignedJWT(JWSHeader.Builder(JWSAlgorithm.RS256).keyID(key.keyID).build(), claims).also { it.sign(RSASSASigner(key)) }.serialize()
    }

    /** 제품 경로에 실제로 요청하고 공개 스키마 검증용 응답만 수집한다. */
    private fun call(path: String, subject: UUID? = null, bearer: String? = subject?.let { token(it) }, method: String = "GET", input: String? = null, headers: Map<String, String> = emptyMap()): HttpResponse<String> {
        val uri = URI("http://127.0.0.1:${app.webServer.port}$path")
        val request = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(15))
        bearer?.let { request.header("Authorization", "Bearer $it") }
        headers.forEach { (name, value) -> request.header(name, value) }
        if (input != null && "Content-Type" !in headers) request.header("Content-Type", "application/json")
        request.method(method, if (input == null) HttpRequest.BodyPublishers.noBody() else HttpRequest.BodyPublishers.ofString(input))
        val response = client.send(request.build(), HttpResponse.BodyHandlers.ofString())
        if (uri.path.startsWith("/v1/me/drafts") || uri.path in setOf("/v1/publishing/topics", "/v1/me/publishing/publications", "/v1/mention-candidates")) {
            observations.add(mapOf("path" to uri.path, "query" to uri.rawQuery, "method" to method.lowercase(), "status" to response.statusCode(), "request" to input?.takeIf { response.statusCode() in 200..201 }?.let { runCatching { mapper.readTree(it) }.getOrNull() }, "response" to mapper.readTree(response.body())))
        }
        return response
    }

    /** 성공 응답의 공통 캐시·요청 식별자와 민감정보 비노출을 검사한다. */
    private fun ok(response: HttpResponse<String>, status: Int = 200): JsonNode {
        assertEquals(status, response.statusCode(), response.body())
        assertEquals("private, no-store", response.headers().firstValue("Cache-Control").orElse(""))
        assertTrue(response.headers().firstValue("X-Request-Id").isPresent)
        assertFalse(response.body().contains("hidden@example.test"))
        return mapper.readTree(response.body())
    }

    /** 오류 상태·재시도 힌트와 안전한 전송 헤더를 확인한다. */
    private fun expect(response: HttpResponse<String>, status: Int, code: String, retry: String? = null) {
        assertEquals(status, response.statusCode(), response.body())
        val error = mapper.readTree(response.body())
        assertEquals(code, error["code"].asText())
        if (retry != null) assertEquals(retry, error["retry"].asText())
        assertEquals(response.headers().firstValue("X-Request-Id").orElse(""), error["requestId"].asText())
        assertEquals("private, no-store", response.headers().firstValue("Cache-Control").orElse(""))
        assertFalse(response.headers().firstValue("Retry-After").isPresent)
        assertTrue(error["fieldErrors"].isArray)
        assertFalse(response.body().contains("hidden@example.test"))
        assertFalse(response.body().contains("SELECT"))
    }

    /** 실제 응답 전체와 검사기의 위반 반례를 기존 OpenAPI에 대조한다. */
    private fun verifyOpenApi() {
        val process = ProcessBuilder("node", "validation/draft-contract.cjs")
            .directory(File(System.getProperty("project.root"))).redirectErrorStream(true).start()
        try {
            process.outputStream.use { it.write(mapper.writeValueAsBytes(observations.toList())) }
            assertTrue(process.waitFor(20, TimeUnit.SECONDS), "draft OpenAPI verifier timeout")
            val output = process.inputStream.bufferedReader().readText()
            assertEquals(0, process.exitValue(), output)
            println(output.trim())
        } finally {
            process.destroyForcibly()
        }
    }

    /** 권한 상태와 시험 원본의 준비는 독립된 전용 관리 연결에서만 실행한다. */
    private fun admin(statement: String) {
        database.admin().use { connection -> connection.createStatement().use { it.execute(statement) } }
    }
}
