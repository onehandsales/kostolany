package com.kostolany.reading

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
class ReadingApiIntegrationTest {
    /** 방문 키 미설정은 일반 조회를 허용하되 문맥 발급과 방문 기록을 닫는다. */
    @Test
    fun historyWithoutVisitKeysFailsClosedOnlyWhenNeeded() {
        val user = member()
        val article = story(user.second).first
        assertEquals(0, body(call(user.first, "/v1/me/reading-history"))["version"].asInt())
        error(call(user.first, "/v1/me/reading-history?contextStoryId=$article"), 503, "WRITE_RETRY_REQUIRED")
        val input = """{"operationId":"${UUID.randomUUID()}","visitContext":"visit-v1.redacted"}"""
        val request = HttpRequest.newBuilder(URI("http://127.0.0.1:$port/v1/me/reading-visits")).header("Authorization", "Bearer ${token(user.first)}").header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(input)).timeout(java.time.Duration.ofSeconds(15)).build()
        error(client.send(request, HttpResponse.BodyHandlers.ofString()), 503, "WRITE_RETRY_REQUIRED")
        assertEquals(0, count("app.library_user_state", "user_id", user.second))
        assertEquals(0, count("app.history_story_boundary", "user_id", user.second))
    }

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
            if (::context.isInitialized && observations.isNotEmpty()) verifyOpenApi()
        } finally {
            if (::context.isInitialized) context.close()
            authServer.stop(0)
            workers.shutdownNow()
            workers.awaitTermination(5, TimeUnit.SECONDS)
            if (::db.isInitialized) db.close()
        }
    }

    /** 실제 보관 본문의 원문과 고정 강조·미수록·선택 좌표를 검증한다. */
    @Test
    fun bReferenceBodyAndSelection() {
        val author = member()
        val payload = """{"blocks":[{"kind":"text","text":"가 😀\n원문","bold":true,"highlight":"😀"},{"kind":"divider"},{"kind":"missing"},{"kind":"image","assetId":null,"bundleKey":"synthetic/cover","description":"사진","caption":"설명","width":10,"height":20}]}"""
        val story = story(author.second, payload = payload, presentation = """{"bodyCoverage":"captured","subtitle":"부제","publishedLabel":"보관 날짜","hero":{"kind":"illustration","variant":"city","description":"도시"},"caption":"표지 설명","referenceDisplay":{"authorFollowers":"1K"}}""")
        val value = body(get(story.first))
        assertEquals(mapper.readTree(payload)["blocks"], value["body"]["blocks"])
        assertEquals("가 😀\n원문\n\n· · ·\n\n[Uncaptured paragraphs omitted]\n\n설명", value["selection"]["text"].asText())
        assertEquals(8, value["selection"]["blocks"][0]["end"].asInt())
        assertFalse(value["selection"]["blocks"][3]["selectable"].asBoolean())
        assertTrue(value["publishedAt"].isNull)
        assertEquals("보관 날짜", value["publishedLabel"].asText())
        assertTrue(value["referenceDisplay"]["authorBio"].isNull)
        assertFalse(value.has("readerContext"))
    }

    /** 실제로 비어 있는 보관 본문에는 제목이나 요약을 선택 원문으로 삽입하지 않는다. */
    @Test
    fun hEmptyCapturedBodyIsNotSummaryOnly() {
        val author = member().second
        val captured = story(author, payload = """{"blocks":[]}""", presentation = """{"bodyCoverage":"captured","subtitle":"선택 원문이 아닌 부제"}""")
        val value = body(get(captured.first))
        assertEquals("captured", value["bodyCoverage"].asText())
        assertEquals("", value["selection"]["text"].asText())
        assertEquals(0, value["selection"]["blocks"].size())
        assertEquals(0, value["body"]["blocks"].size())
        val summary = story(author, payload = """{"blocks":[]}""", presentation = """{"bodyCoverage":"summaryOnly"}""")
        val summaryValue = body(get(summary.first))
        assertEquals(summaryValue["title"].asText(), summaryValue["selection"]["text"].asText())
    }

    /** 본문 종류와 맞지 않는 보관 범위를 정상 원본처럼 공개하지 않는다. */
    @Test
    fun hCoverageMustMatchBodyKind() {
        val author = member().second
        val reference = story(author, presentation = """{"bodyCoverage":"complete"}""")
        error(get(reference.first), 500, "INTERNAL_ERROR")
        val leveled = story(author, "leveled", """{"facts":[],"interpretation":[]}""", """{"bodyCoverage":"captured"}""")
        error(get(leveled.first), 500, "INTERNAL_ERROR")
    }

    /** 요약만 있는 자료와 개인 구절을 지원하지 않는 정책 본문을 구분한다. */
    @Test
    fun bSummaryAndPolicyRemainDistinct() {
        val author = member().second
        val summary = story(author, payload = """{"blocks":[]}""", presentation = """{"bodyCoverage":"summaryOnly","subtitle":"요약"}""")
        assertEquals("요약", body(get(summary.first))["selection"]["text"].asText())
        val policy = story(author, personal = false)
        val value = body(get(policy.first))
        assertTrue(value["selection"].isNull)
        assertFalse(value["capabilities"]["personalPassage"].asBoolean())
        assertEquals(1, value["body"]["blocks"].size())
    }

    /** 작성 문서는 줄 번호와 원래 멘션을 보존하고 현재 작성자 표시만 갱신한다. */
    @Test
    fun bWrittenDocumentAndCurrentAuthor() {
        val author = member()
        val document = """{"schemaVersion":3,"version":0,"title":"제목","body":"8. 첫 😀\n99. 둘째\n• 항목\n\n마지막","blocks":["numbered","numbered","bullet","divider","paragraph"],"marks":[],"images":[],"mentions":[]}"""
        val story = story(author.second, "written", document, "{}")
        val value = body(get(story.first))
        assertEquals(mapper.readTree(document), value["body"]["document"])
        assertEquals("1. 첫 😀\n\n2. 둘째\n\n• 항목\n\n· · ·\n\n마지막", value["selection"]["text"].asText())
        sql.update("UPDATE app.profile SET name='현재 이름',version=version+1 WHERE user_id=?", author.second)
        val after = body(get(story.first))
        assertEquals("현재 이름", after["sourceName"].asText())
        assertEquals(value["selection"], after["selection"])
        assertEquals(value["contentVersion"], after["contentVersion"])
    }

    /** 공개·Unlisted와 표시 배지는 읽기를 허용하고 개인 Block만 직접 접근에 반영한다. */
    @Test
    fun bDirectAccessIsNotRecommendationFiltering() {
        val author = member().second
        val viewer = member()
        val story = story(author, visibility = "unlisted", memberOnly = true)
        body(get(story.first))
        sql.update("INSERT INTO app.mute(id,actor_id,target_kind,writer_id,active) VALUES(?,?,'writer',?,true)", UUID.randomUUID(), viewer.second, author)
        body(get(story.first, viewer.first))
        sql.update("INSERT INTO app.block(actor_id,writer_id,active) VALUES(?,?,true)", viewer.second, author)
        error(get(story.first, viewer.first), 403, "STORY_ACCESS_DENIED")
        body(get(story.first))
        error(get(UUID.randomUUID()), 404, "RESOURCE_NOT_FOUND")
    }

    /** 인증·중복 query·경로·지원하지 않는 신원과 미초기화를 실제 전송에서 거절한다. */
    @Test
    fun bStrictInputsAndAuthentication() {
        val viewer = member()
        val story = story(viewer.second).first
        for (query in listOf("?userId=${viewer.second}", "?friendLinkToken=", "?friendLinkToken=null", "?friendLinkToken=a&friendLinkToken=b")) error(get(story, viewer.first, query), 400, "VALIDATION_FAILED")
        error(call(viewer.first, "/v1/stories/$story", signed = "bad"), 401, "AUTH_INVALID")
        error(call(viewer.first, "/v1/stories/$story", signed = token(viewer.first, "service")), 401, "AUTH_INVALID")
        error(call(viewer.first, "/v1/stories/$story", signed = token(viewer.first, "anonymous")), 401, "AUTH_INVALID")
        error(get(story, authUser()), 409, "ACCOUNT_NOT_INITIALIZED")
        error(call(viewer.first, "/v1/stories/not-uuid"), 400, "VALIDATION_FAILED")
    }

    /** 서로 다른 수준과 버전은 별도 선택 표현이며 조회가 기본 설정을 쓰지 않는다. */
    @Test
    fun cLeveledExplanationsAndRevisionConflicts() {
        val viewer = member()
        val story = story(viewer.second, "leveled", """{"facts":["사실 😀",""],"interpretation":["해석"]}""", "{}")
        for (level in listOf("elementary", "middle", "high", "adult")) sql.update("INSERT INTO app.level_content(revision_id,level,paragraphs,example,content_hash) VALUES(?,?,ARRAY['설명 😀',''],?,decode(repeat('00',32),'hex'))", story.second, level, if (level == "adult") "" else "예시")
        val value = body(get(story.first, viewer.first))
        assertEquals("사실 😀\n\n", value["selection"]["text"].asText())
        assertEquals(4, value["availableLevels"].size())
        for (level in listOf("elementary", "middle", "high", "adult")) {
            val response = body(call(viewer.first, "/v1/stories/${story.first}/explanations/$level?revisionId=${story.second}"))
            assertEquals("cv1:${story.second}:$level", response["contentVersion"].asText())
            assertEquals(if (level == "adult") 2 else 3, response["selection"]["blocks"].size())
        }
        assertEquals(0, count("app.reading_preference", "user_id", viewer.second))
        error(call(viewer.first, "/v1/stories/${story.first}/explanations/adult?revisionId=${UUID.randomUUID()}"), 409, "CONTENT_VERSION_CHANGED")
        error(call(viewer.first, "/v1/stories/${story.first}/explanations/adult"), 400, "VALIDATION_FAILED")
        error(call(viewer.first, "/v1/stories/${story.first}/explanations/new?revisionId=${story.second}"), 400, "VALIDATION_FAILED")
        val missing = story(viewer.second, "leveled", """{"facts":[],"interpretation":[]}""", "{}")
        error(call(viewer.first, "/v1/stories/${missing.first}/explanations/adult?revisionId=${missing.second}"), 404, "EXPLANATION_NOT_FOUND")
    }

    /** 실제 MAC과 저장 digest·Story 결속을 확인하고 변조를 일반 링크로 낮추지 않는다. */
    @Test
    fun cFriendLinksVerifySignatureAndGrant() {
        val author = member().second
        val story = story(author).first
        val grant = UUID.randomUUID()
        val payload = "fl1.test.$grant"
        val mac = javax.crypto.Mac.getInstance("HmacSHA256").apply { init(javax.crypto.spec.SecretKeySpec(friendKey, "HmacSHA256")) }
        val token = payload + "." + java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(mac.doFinal(("friend-link-v1\n$grant\n$story").toByteArray()))
        sql.update("INSERT INTO app.friend_link_grant(id,issuer_id,story_id,operation_id,request_fingerprint,key_id,token_digest,issued_origin,qualification) VALUES(?,?,?,?,decode(repeat('00',32),'hex'),'test',?,'https://example.test','author')", grant, author, story, UUID.randomUUID(), java.security.MessageDigest.getInstance("SHA-256").digest(token.toByteArray()))
        body(get(story, query = "?friendLinkToken=$token"))
        for (value in listOf(token.dropLast(1) + if (token.last() == 'A') "B" else "A", token.replace("fl1.test.", "fl1.unknown."), "broken")) error(get(story, query = "?friendLinkToken=$value"), 404, "SHARE_TARGET_UNAVAILABLE")
        error(get(story(author).first, query = "?friendLinkToken=$token"), 404, "SHARE_TARGET_UNAVAILABLE")
    }

    /** 무결성이 잘못된 원본을 빈 성공으로 바꾸거나 원문을 노출하지 않는다. */
    @Test
    fun bInvalidSourceFailsWithoutRawLeak() {
        val author = member().second
        val story = story(author, payload = """{"blocks":[{"kind":"text","text":"원문","bold":false,"highlight":"없음"}]}""")
        error(get(story.first), 500, "INTERNAL_ERROR")
        val wrong = story(author)
        sql.update("UPDATE app.story SET kind='leveled' WHERE id=?", wrong.first)
        error(get(wrong.first), 500, "INTERNAL_ERROR")
    }

    /** 두 명시 슬롯의 순서와 기준 글·Unlisted 제외 및 필수 페이지 계약을 검증한다. */
    @Test
    fun dRelatedSlotsAndPagination() {
        val author = member().second
        val base = story(author).first
        val first = story(author).first
        val second = story(author).first
        val unlisted = story(author, visibility = "unlisted").first
        placement(base, base, 0)
        placement(base, first, 1)
        placement(base, unlisted, 2)
        placement(base, second, 3)
        placement(base, second, 0, "more_from_author")
        val page = body(related(base, query = "&limit=1"))
        assertEquals(2, page["total"].asInt())
        assertTrue(page["showTotal"].asBoolean())
        assertEquals(first.toString(), page["items"][0]["id"].asText())
        val cursor = page["nextCursor"].asText()
        val last = body(related(base, query = "&limit=1&cursor=$cursor"))
        assertEquals(second.toString(), last["items"][0]["id"].asText())
        assertTrue(last["nextCursor"].isNull)
        assertEquals(second.toString(), body(related(base, section = "moreFromAuthor"))["items"][0]["id"].asText())
        error(related(base, query = "&limit=2&cursor=$cursor"), 400, "INVALID_CURSOR")
        error(related(base, section = "moreFromAuthor", query = "&limit=1&cursor=$cursor"), 400, "INVALID_CURSOR")
        error(related(story(author).first, query = "&limit=1&cursor=$cursor"), 400, "INVALID_CURSOR")
        error(related(base, member().first, query = "&limit=1&cursor=$cursor"), 400, "INVALID_CURSOR")
        error(related(base, query = "&limit=1&cursor=broken"), 400, "INVALID_CURSOR")
        for (q in listOf("", "?section=", "?section=bad", "?section=related&section=related", "?section=related&limit=101", "?section=related&limit=1.2", "?section=related&cursor=", "?section=related&actor=x")) error(call(UUID.randomUUID(), "/v1/stories/$base/related-stories$q", signed = ""), 400, "VALIDATION_FAILED")
        assertEquals(0, body(related(story(author).first))["items"].size())
        error(related(UUID.randomUUID()), 404, "RESOURCE_UNAVAILABLE")
    }

    /** 실제 반응과 공개 root 집계·전체 개인 저장·방문은 보관 표시와 별개다. */
    @Test
    fun dActualCountsLibraryAndReferenceValues() {
        val viewer = member()
        val writer = member().second
        val responder = member().second
        val base = story(writer).first
        val candidate = story(writer, presentation = """{"bodyCoverage":"captured","interactionLabels":{"claps":120,"roots":18,"evidenceRef":"synthetic"}}""").first
        placement(base, candidate, 0)
        val list = sql.queryForObject("SELECT id FROM app.story_list WHERE owner_user_id=? AND kind='reading'", UUID::class.java, viewer.second)!!
        sql.update("INSERT INTO app.list_item(list_id,story_id,incarnation,position) VALUES(?,?,?,0)", list, candidate, UUID.randomUUID())
        sql.update("INSERT INTO app.history_story_boundary(user_id,story_id,version,last_operation_id) VALUES(?,?,1,?)", viewer.second, candidate, UUID.randomUUID())
        sql.update("INSERT INTO app.reading_history(user_id,story_id,visit_id,visited_at,clear_generation,story_boundary_version) VALUES(?,?,?,CURRENT_TIMESTAMP,0,1)", viewer.second, candidate, UUID.randomUUID())
        for (actor in listOf(viewer.second, responder)) sql.update("INSERT INTO app.clap_contribution(id,actor_id,target_kind,story_id,count) VALUES(?,?,'story',?,7)", UUID.randomUUID(), actor, candidate)
        val discussion = UUID.randomUUID()
        sql.update("INSERT INTO app.discussion(id,target_kind,story_id,reference_missing_roots,reference_evidence) VALUES(?,'story',?,9,'synthetic')", discussion, candidate)
        val root = UUID.randomUUID()
        sql.update("INSERT INTO app.response(id,discussion_id,author_id,body) VALUES(?,?,?,'응답')", root, discussion, responder)
        sql.update("INSERT INTO app.response(id,discussion_id,author_id,parent_id,body) VALUES(?,?,?,?,'답글')", UUID.randomUUID(), discussion, responder, root)
        sql.update("INSERT INTO app.response(id,discussion_id,author_id,body,hidden) VALUES(?,?,?,'숨김',true)", UUID.randomUUID(), discussion, responder)
        sql.update("INSERT INTO app.response(id,discussion_id,author_id,deleted) VALUES(?,?,?,true)", UUID.randomUUID(), discussion, responder)
        val card = body(related(base, viewer.first))["items"][0]
        assertEquals(14, card["claps"].asInt())
        assertEquals(1, card["rootResponses"].asInt())
        assertEquals(120, card["referenceDisplay"]["claps"].asInt())
        assertEquals(18, card["referenceDisplay"]["roots"].asInt())
        assertTrue(card["bookmarked"].asBoolean())
        assertTrue(card["viewed"].asBoolean())
        val guest = body(related(base))["items"][0]
        assertFalse(guest["bookmarked"].asBoolean())
        assertFalse(guest["viewed"].asBoolean())
        sql.update("UPDATE app.discussion SET state='hidden' WHERE id=?", discussion)
        assertEquals(0, body(related(base, viewer.first))["items"][0]["rootResponses"].asInt())
    }

    /** 숨김과 Undo는 남은 Mute·Block을 우회하지 않으며 직접 읽기와 관리 조회를 보존한다. */
    @Test
    fun dHideUndoMuteBlockAndScopeConnections() {
        val viewer = member()
        val writer = member().second
        val base = story(member().second).first
        val candidate = story(writer).first
        val other = story(member().second).first
        placement(base, candidate, 0)
        placement(base, other, 1)
        val scope = UUID.randomUUID()
        body(call(viewer.first, "/v1/me/library-scopes/$scope", """{"operationId":"${UUID.randomUUID()}","expectedVersion":0,"state":"active"}"""))
        val page = body(related(base, viewer.first, query = "&limit=1"))
        val cursor = page["nextCursor"].asText()
        val hide = UUID.randomUUID()
        body(call(viewer.first, "/v1/me/hidden-stories/$candidate", """{"operationId":"$hide","expectedVersion":0,"hidden":true,"scopeId":"$scope"}"""))
        assertEquals(other.toString(), body(related(base, viewer.first))["items"][0]["id"].asText())
        error(related(base, viewer.first, query = "&limit=1&cursor=$cursor"), 409, "COLLECTION_CHANGED")
        body(get(candidate, viewer.first))
        val mute = "/v1/me/mutes/writer/$writer"
        body(call(viewer.first, mute, """{"operationId":"${UUID.randomUUID()}","expectedVersion":0,"muted":true}"""))
        body(call(viewer.first, "/v1/me/hidden-stories/$candidate", """{"operationId":"${UUID.randomUUID()}","expectedVersion":1,"hidden":false,"scopeId":"$scope","hideOperationId":"$hide"}"""))
        assertEquals(1, body(related(base, viewer.first))["total"].asInt())
        body(call(viewer.first, mute, """{"operationId":"${UUID.randomUUID()}","expectedVersion":1,"muted":false}"""))
        assertEquals(2, body(related(base, viewer.first))["total"].asInt())
        body(call(viewer.first, "/v1/me/blocks/$writer", """{"operationId":"${UUID.randomUUID()}","expectedVersion":0,"blocked":true}"""))
        assertEquals(1, body(related(base, viewer.first))["total"].asInt())
        error(get(candidate, viewer.first), 403, "STORY_ACCESS_DENIED")
        error(related(candidate, viewer.first), 404, "RESOURCE_UNAVAILABLE")
        assertEquals(2, body(related(base))["total"].asInt())
        body(call(viewer.first, "/v1/me/library-scopes/$scope", """{"operationId":"${UUID.randomUUID()}","expectedVersion":1,"state":"ended"}"""))
        assertEquals(1, body(related(base, viewer.first))["total"].asInt())
    }

    /** 원본 이름·배치·관계 변경을 후속 페이지의 이전 snapshot과 혼합하지 않는다. */
    @Test
    fun dProfilePlacementAndPersonalPageChanges() {
        val viewer = member()
        val author = member().second
        val base = story(author).first
        val first = story(author).first
        val second = story(author).first
        placement(base, first, 0)
        placement(base, second, 1)
        val page = body(related(base, viewer.first, query = "&limit=1"))
        sql.update("UPDATE app.profile SET name='바뀐 표시',version=version+1 WHERE user_id=?", author)
        error(related(base, viewer.first, query = "&limit=1&cursor=${page["nextCursor"].asText()}"), 409, "COLLECTION_CHANGED")
        val fresh = body(related(base, viewer.first, query = "&limit=1"))
        sql.update("UPDATE app.discovery_placement SET version=version+1 WHERE context_story_id=?", base)
        error(related(base, viewer.first, query = "&limit=1&cursor=${fresh["nextCursor"].asText()}"), 409, "COLLECTION_CHANGED")
    }

    /** 조회 도중 발행 버전이 바뀌어도 본문과 설명은 시작 snapshot에서 일관된다. */
    @Test
    fun eConcurrentRevisionReadSnapshot() {
        val viewer = member()
        val source = story(viewer.second, "leveled", """{"facts":["이전"],"interpretation":[]}""", "{}")
        sql.update("INSERT INTO app.level_content(revision_id,level,paragraphs,example,content_hash) VALUES(?,'adult',ARRAY['이전 설명'],'',decode(repeat('00',32),'hex'))", source.second)
        val replacement = UUID.randomUUID()
        val response = overlapRead("level_content", { get(source.first, viewer.first) }) {
            sql.update("INSERT INTO app.published_revision(id,story_id,revision_number,kind,title,payload,content_hash,reading_minutes) VALUES(?,?,2,'leveled','새 제목','{\"facts\":[\"새 본문\"],\"interpretation\":[]}',decode(repeat('00',32),'hex'),1)", replacement, source.first)
            sql.update("UPDATE app.story SET current_revision_id=? WHERE id=?", replacement, source.first)
        }
        val old = body(response)
        assertEquals(source.second.toString(), old["revisionId"].asText())
        assertEquals(1, old["availableLevels"].size())
        val fresh = body(get(source.first, viewer.first))
        assertEquals(replacement.toString(), fresh["revisionId"].asText())
        assertEquals(0, fresh["availableLevels"].size())
        error(call(viewer.first, "/v1/stories/${source.first}/explanations/adult?revisionId=${source.second}"), 409, "CONTENT_VERSION_CHANGED")
    }

    /** Block가 겹친 조회는 한 시점의 접근을 유지하고 다음 요청은 철회를 반영한다. */
    @Test
    fun eConcurrentBlockAndBody() {
        val viewer = member()
        val author = member().second
        val source = story(author).first
        val old = overlapRead("level_content", { get(source, viewer.first) }) { sql.update("INSERT INTO app.block(actor_id,writer_id,active) VALUES(?,?,true)", viewer.second, author) }
        body(old)
        error(get(source, viewer.first), 403, "STORY_ACCESS_DENIED")
    }

    /** 카드 조회와 이름·개인 필터 변경이 실제 겹쳐도 응답은 한 snapshot이고 후속 cursor는 거절된다. */
    @Test
    fun eConcurrentRelatedProfileAndMute() {
        val viewer = member()
        val author = member().second
        val base = story(author).first
        placement(base, story(author).first, 0)
        placement(base, story(author).first, 1)
        val old = overlapRead("discovery_placement", { related(base, viewer.first, query = "&limit=1") }) {
            sql.update("UPDATE app.profile SET name='동시 변경',version=version+1 WHERE user_id=?", author)
            sql.update("INSERT INTO app.mute(id,actor_id,target_kind,writer_id,active) VALUES(?,?,'writer',?,true)", UUID.randomUUID(), viewer.second, author)
        }
        val page = body(old)
        assertEquals(2, page["total"].asInt())
        assertEquals("초기 이름", page["items"][0]["author"]["name"].asText())
        error(related(base, viewer.first, query = "&limit=1&cursor=${page["nextCursor"].asText()}"), 409, "COLLECTION_CHANGED")
        assertEquals(0, body(related(base, viewer.first))["items"].size())
    }

    /** 설명 조회 중 버전과 Block이 바뀌어도 한 snapshot이며 다음 요청은 각각 철회·충돌을 확인한다. */
    @Test
    fun eConcurrentExplanationRevisionAndBlock() {
        val viewer = member()
        val author = member().second
        val source = story(author, "leveled", """{"facts":["사실"],"interpretation":[]}""", "{}")
        sql.update("INSERT INTO app.level_content(revision_id,level,paragraphs,example,content_hash) VALUES(?,'adult',ARRAY['기존 설명'],'',decode(repeat('00',32),'hex'))", source.second)
        val replacement = UUID.randomUUID()
        val path = "/v1/stories/${source.first}/explanations/adult?revisionId=${source.second}"
        val old = overlapRead("level_content", { call(viewer.first, path) }) {
            sql.update("INSERT INTO app.published_revision(id,story_id,revision_number,kind,title,payload,content_hash,reading_minutes) VALUES(?,?,2,'leveled','새 제목','{\"facts\":[\"새 본문\"],\"interpretation\":[]}',decode(repeat('00',32),'hex'),1)", replacement, source.first)
            sql.update("UPDATE app.story SET current_revision_id=? WHERE id=?", replacement, source.first)
            body(call(viewer.first, "/v1/me/blocks/$author", """{"operationId":"${UUID.randomUUID()}","expectedVersion":0,"blocked":true}"""))
        }
        val result = body(old)
        assertEquals(source.second.toString(), result["revisionId"].asText())
        assertEquals("기존 설명", result["paragraphs"][0].asText())
        error(call(viewer.first, path), 403, "STORY_ACCESS_DENIED")
        body(call(viewer.first, "/v1/me/blocks/$author", """{"operationId":"${UUID.randomUUID()}","expectedVersion":1,"blocked":false}"""))
        error(call(viewer.first, path), 409, "CONTENT_VERSION_CHANGED")
    }

    /** 배치 추가가 카드 집계 조회와 실제 겹쳐도 페이지 중간에 새 후보가 섞이지 않는다. */
    @Test
    fun eConcurrentPlacementAndRelatedSnapshot() {
        val viewer = member()
        val author = member().second
        val base = story(author).first
        val first = story(author).first
        placement(base, first, 0)
        placement(base, story(author).first, 1)
        val added = story(author).first
        val old = overlapRead("clap_contribution", { related(base, viewer.first, query = "&limit=1") }) { placement(base, added, 2) }
        val page = body(old)
        assertEquals(2, page["total"].asInt())
        assertEquals(first.toString(), page["items"][0]["id"].asText())
        error(related(base, viewer.first, query = "&limit=1&cursor=${page["nextCursor"].asText()}"), 409, "COLLECTION_CHANGED")
        val fresh = body(related(base, viewer.first))
        assertEquals(3, fresh["total"].asInt())
        assertEquals(added.toString(), fresh["items"][2]["id"].asText())
    }

    /** 개인 필터와 집계 장애는 명시 오류이며 복구 뒤 조회가 원래 값을 반환한다. */
    @Test
    fun eReadFailuresAreNotEmptySuccess() {
        val viewer = member()
        val author = member().second
        val base = story(author).first
        placement(base, story(author).first, 0)
        for ((table, code) in listOf("hidden_story" to "FILTER_UNAVAILABLE", "clap_contribution" to "COUNT_UNAVAILABLE")) {
            admin("REVOKE SELECT ON app.$table FROM foundation_runtime")
            try {
                error(related(base, viewer.first), 503, code)
            } finally {
                admin("GRANT SELECT ON app.$table TO foundation_runtime")
            }
        }
        assertEquals(1, body(related(base, viewer.first))["items"].size())
    }

    /** 세 GET은 거래 원본·방문·측정·설정·명령 표식을 생성하지 않는다. */
    @Test
    fun eGetsHaveNoBusinessWrites() {
        val viewer = member()
        val base = story(viewer.second).first
        placement(base, story(viewer.second).first, 0)
        val tables = listOf("command_receipt", "reading_history", "reading_preference", "display_preference", "hidden_story", "follow", "mute", "block", "library_undo_scope", "list_item", "story_day_aggregate")
        val before = tables.associateWith { sql.queryForObject("SELECT count(*) FROM app.$it", Long::class.java) }
        repeat(2) {
            body(get(base, viewer.first))
            body(related(base, viewer.first))
            body(get(base))
            body(related(base))
        }
        assertEquals(before, tables.associateWith { sql.queryForObject("SELECT count(*) FROM app.$it", Long::class.java) })
    }

    /** 원본 SQL 잠금 대기를 관측한 뒤 독립 연결 변경을 확정하여 실제 중첩을 만든다. */
    private fun overlapRead(table: String, request: () -> HttpResponse<String>, change: () -> Unit): HttpResponse<String> {
        val pool = Executors.newSingleThreadExecutor()
        db.admin().use { lock ->
            lock.autoCommit = false
            lock.createStatement().use { it.execute("LOCK TABLE app.$table IN ACCESS EXCLUSIVE MODE") }
            val future = pool.submit<HttpResponse<String>> { request() }
            try {
                val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(8)
                var observed = false
                while (System.nanoTime() < deadline) {
                    lock.createStatement().use { q ->
                        q.executeQuery("SELECT count(*) FROM pg_locks l JOIN pg_stat_activity a ON a.pid=l.pid WHERE a.usename='foundation_runtime' AND l.relation='app.$table'::regclass AND NOT l.granted").use { r ->
                            r.next()
                            observed = r.getInt(1) > 0
                        }
                    }
                    if (observed) break
                    Thread.sleep(10)
                }
                assertTrue(observed, "actual runtime table lock wait")
                assertFalse(future.isDone)
                change()
                lock.commit()
                return future.get(12, TimeUnit.SECONDS)
            } finally {
                lock.rollback()
                pool.shutdownNow()
                assertTrue(pool.awaitTermination(15, TimeUnit.SECONDS))
            }
        }
    }

    /** 관련 글의 두 문맥과 개인 인증을 실제 제품 endpoint로 조회한다. */
    private fun related(base: UUID, subject: UUID? = null, section: String = "related", query: String = ""): HttpResponse<String> = call(subject ?: UUID.randomUUID(), "/v1/stories/$base/related-stories?section=$section$query", signed = subject?.let { token(it) } ?: "")

    /** 운영 편성 시스템을 추가하지 않고 전용 DB에 명시 슬롯만 준비한다. */
    private fun placement(base: UUID, story: UUID, position: Int, slot: String = "related") {
        sql.update("INSERT INTO app.discovery_placement(id,context_kind,context_story_id,slot,target_kind,story_id,position) VALUES(?,'story',?,?,'story',?,?)", UUID.randomUUID(), base, slot, story, position)
    }

    /** 본문 사진은 같은 버전의 정확한 참조·소유·metadata를 확인하고 URL을 만들지 않는다. */
    @Test
    fun fAssetMetadataAndReferenceIntegrity() {
        val author = member().second
        val asset = UUID.randomUUID()
        sql.update("INSERT INTO app.asset(id,uploader_id,purpose,origin,state,storage_bucket,storage_key,mime_type,byte_size,width,height,sha256,ready_at) VALUES(?,?,'editor','library','ready','synthetic',?,'image/png',1,10,20,decode(repeat('00',32),'hex'),CURRENT_TIMESTAMP)", asset, author, asset.toString())
        val document = """{"schemaVersion":3,"version":1,"title":"제목","body":"앞\n￼\n뒤","blocks":["paragraph","paragraph","paragraph"],"marks":[],"images":[{"id":"photo","offset":2,"assetId":"$asset","source":"library","description":"선택 때 설명","credit":"","width":10,"height":20}],"mentions":[]}"""
        val source = story(author, "written", document, "{}")
        error(get(source.first), 500, "INTERNAL_ERROR")
        sql.update("INSERT INTO app.document_reference(id,revision_id,occurrence_key,kind,asset_id,start_offset) VALUES(?,?,'image:photo','image',?,2)", UUID.randomUUID(), source.second, asset)
        val value = body(get(source.first))
        assertEquals(asset.toString(), value["hero"]["assetId"].asText())
        assertEquals("선택 때 설명", value["hero"]["description"].asText())
        assertEquals("앞\n\n￼\n\n뒤", value["selection"]["text"].asText())
        assertFalse(value.toString().contains("storage_key"))
        assertFalse(value.toString().contains("http"))
        sql.update("UPDATE app.document_reference SET occurrence_key='image:wrong' WHERE revision_id=?", source.second)
        error(get(source.first), 500, "INTERNAL_ERROR")
        sql.update("UPDATE app.document_reference SET occurrence_key='image:photo' WHERE revision_id=?", source.second)
        sql.update("UPDATE app.asset SET width=11 WHERE id=?", asset)
        error(get(source.first), 500, "INTERNAL_ERROR")
    }

    /** 카드 첫 사진의 큰 offset을 잘린 정수로 정상 참조와 일치시키지 않는다. */
    @Test
    fun hCardImageOffsetDoesNotWrap() {
        invalidCardImage("4294967298", "10")
    }

    /** 카드 사진의 소수 치수를 잘라 저장된 정수 metadata와 일치시키지 않는다. */
    @Test
    fun hCardImageDimensionsDoNotTruncate() {
        invalidCardImage("2", "10.5")
    }

    /** 손상된 첫 사진만 바꾼 원본으로 실제 카드 조회의 검증 경계를 확인한다. */
    private fun invalidCardImage(offset: String, width: String) {
        val author = member().second
        val base = story(author).first
        val asset = UUID.randomUUID()
        sql.update("INSERT INTO app.asset(id,uploader_id,purpose,origin,state,storage_bucket,storage_key,mime_type,byte_size,width,height,sha256,ready_at) VALUES(?,?,'editor','library','ready','synthetic',?,'image/png',1,10,20,decode(repeat('00',32),'hex'),CURRENT_TIMESTAMP)", asset, author, asset.toString())
        val document = """{"schemaVersion":3,"version":1,"title":"제목","body":"앞\n￼\n뒤","blocks":["paragraph","paragraph","paragraph"],"marks":[],"images":[{"id":"photo","offset":$offset,"assetId":"$asset","source":"library","description":"설명","credit":"","width":$width,"height":20}],"mentions":[]}"""
        val source = story(author, "written", document, "{}")
        sql.update("INSERT INTO app.document_reference(id,revision_id,occurrence_key,kind,asset_id,start_offset) VALUES(?,?,'image:photo','image',?,2)", UUID.randomUUID(), source.second, asset)
        placement(base, source.first, 0)
        error(related(base), 500, "INTERNAL_ERROR")
    }

    /** Publication·토픽 표시와 Publication 음소거를 작성자 차단과 구분한다. */
    @Test
    fun fPublicationTopicsAndMute() {
        val viewer = member()
        val author = member().second
        val publication = UUID.randomUUID()
        val topic = UUID.randomUUID()
        sql.update("INSERT INTO app.publication(id,name,handle,verified,avatar_bundle_key) VALUES(?,'매체','publication',true,'synthetic/avatar')", publication)
        sql.update("INSERT INTO app.topic(id,name,publishing_search_key,catalog_position,reference_labels) VALUES(?,'주제','주제',910001,'{\"followers\":\"1K\",\"evidenceRef\":\"synthetic\"}')", topic)
        val base = story(author).first
        val candidate = story(author)
        sql.update("UPDATE app.story SET publication_id=? WHERE id=?", publication, candidate.first)
        sql.update("INSERT INTO app.story_topic(story_id,topic_id,position) VALUES(?,?,0)", candidate.first, topic)
        placement(base, candidate.first, 0)
        val value = body(get(candidate.first))
        assertEquals(publication.toString(), value["publication"]["id"].asText())
        assertEquals("1K", value["topics"][0]["referenceFollowers"].asText())
        val card = body(related(base, viewer.first))["items"][0]
        assertTrue(card["publication"]["verified"].asBoolean())
        assertEquals("publication", card["publication"]["handle"].asText())
        body(call(viewer.first, "/v1/me/mutes/publication/$publication", """{"operationId":"${UUID.randomUUID()}","expectedVersion":0,"muted":true}"""))
        assertEquals(0, body(related(base, viewer.first))["total"].asInt())
        body(get(candidate.first, viewer.first))
    }

    /** 댓글 소유자에게만 적용되는 Block root 필터를 일반 독자에 확산하지 않는다. */
    @Test
    fun fRootCountOwnerVisibility() {
        val owner = member()
        val commenter = member().second
        val base = story(owner.second).first
        val candidate = story(owner.second).first
        placement(base, candidate, 0)
        val discussion = UUID.randomUUID()
        sql.update("INSERT INTO app.discussion(id,target_kind,story_id) VALUES(?,'story',?)", discussion, candidate)
        sql.update("INSERT INTO app.response(id,discussion_id,author_id,body) VALUES(?,?,?,'보이는 응답')", UUID.randomUUID(), discussion, commenter)
        sql.update("INSERT INTO app.block(actor_id,writer_id,active) VALUES(?,?,true)", owner.second, commenter)
        assertEquals(0, body(related(base, owner.first))["items"][0]["rootResponses"].asInt())
        assertEquals(1, body(related(base))["items"][0]["rootResponses"].asInt())
    }

    /** 일반 읽기는 공유 키 없이도 가능하지만 제공한 token을 무시하지 않는다. */
    @Test
    fun fMissingFriendKeyDoesNotDisableOrdinaryRead() {
        val author = member().second
        val source = story(author).first
        context.close()
        try {
            launch(withFriendKeys = false)
            body(get(source))
            error(get(source, query = "?friendLinkToken=provided"), 503, "SHARE_KEY_UNAVAILABLE")
        } finally {
            context.close()
            launch()
        }
    }

    /** 숨김과 복구가 조회 도중 확정돼도 이전 후보와 새 필터가 혼합되지 않는다. */
    @Test
    fun fConcurrentHideUndoAndRelatedSnapshot() {
        val viewer = member()
        val base = story(member().second).first
        val candidate = story(member().second).first
        val scope = UUID.randomUUID()
        placement(base, candidate, 0)
        body(call(viewer.first, "/v1/me/library-scopes/$scope", """{"operationId":"${UUID.randomUUID()}","expectedVersion":0,"state":"active"}"""))
        val hide = UUID.randomUUID()
        val old = overlapRead("discovery_placement", { related(base, viewer.first) }) { body(call(viewer.first, "/v1/me/hidden-stories/$candidate", """{"operationId":"$hide","expectedVersion":0,"hidden":true,"scopeId":"$scope"}""")) }
        assertEquals(1, body(old)["items"].size())
        assertEquals(0, body(related(base, viewer.first))["items"].size())
        val hidden = overlapRead("discovery_placement", { related(base, viewer.first) }) { body(call(viewer.first, "/v1/me/hidden-stories/$candidate", """{"operationId":"${UUID.randomUUID()}","expectedVersion":1,"hidden":false,"scopeId":"$scope","hideOperationId":"$hide"}""")) }
        assertEquals(0, body(hidden)["items"].size())
        assertEquals(1, body(related(base, viewer.first))["items"].size())
    }

    /** 실제 제품 bootstrap을 통과한 시험 신원과 앱 식별자를 분리한다. */
    private fun member(): Pair<UUID, UUID> {
        val subject = authUser()
        return subject to UUID.fromString(bootstrap(subject)["userId"].asText())
    }

    /** 최대 페이지에서도 카드별 추가 SQL 없이 일괄 query 수와 응답 크기를 확인한다. */
    @Test
    fun gMaximumPageUsesBulkQueries() {
        val viewer = member()
        val author = member().second
        val base = story(author).first
        placement(base, story(author).first, 0)
        ReadingJdbcObservation.queries.set(0)
        body(related(base, viewer.first, query = "&limit=100"))
        val single = ReadingJdbcObservation.queries.get()
        for (index in 1..100) placement(base, story(author).first, index)
        ReadingJdbcObservation.queries.set(0)
        val response = related(base, viewer.first, query = "&limit=100")
        val maximum = ReadingJdbcObservation.queries.get()
        val result = body(response)
        assertEquals(100, result["items"].size())
        assertEquals(101, result["total"].asInt())
        assertFalse(result["nextCursor"].isNull)
        assertTrue(single > 0)
        assertEquals(single, maximum)
        val last = body(related(base, viewer.first, query = "&limit=100&cursor=${result["nextCursor"].asText()}"))
        assertEquals(1, last["items"].size())
        assertTrue(last["nextCursor"].isNull)
        println("Related maximum-page fixture: candidates=101, limit=100, JDBC business query calls=$maximum (one candidate=$single), UTF8 response bytes=${response.body().toByteArray(Charsets.UTF_8).size}")
    }

    /** DB가 위임한 작성 문서 중첩 검사를 실제 본문 응답에서도 수행한다. */
    @Test
    fun gMalformedWrittenMarkFailsWithoutCorrection() {
        val author = member().second
        val document = """{"schemaVersion":3,"version":0,"title":"제목","body":"😀 본문","blocks":["paragraph"],"marks":[{"kind":"bold","start":1,"end":2}],"images":[],"mentions":[]}"""
        val source = story(author, "written", document, "{}")
        error(get(source.first), 500, "INTERNAL_ERROR")
        assertEquals(1, sql.queryForObject("SELECT (payload->'marks'->0->>'start')::int FROM app.published_revision WHERE id=?", Int::class.java, source.second))
    }

    /** 보관 payload의 전송 한도와 nullable 집계 표시를 성공으로 보정하지 않는다. */
    @Test
    fun gSourceBoundariesAndCardProjection() {
        val author = member().second
        val base = story(author).first
        val longText = "😀".repeat(25001)
        val source = story(author, payload = mapper.writeValueAsString(mapOf("blocks" to listOf(mapOf("kind" to "text", "text" to longText, "bold" to false, "highlight" to null)))), presentation = """{"bodyCoverage":"captured","interactionLabels":{}}""")
        error(get(source.first), 500, "INTERNAL_ERROR")
        placement(base, source.first, 0)
        val card = body(related(base))["items"][0]
        assertEquals(source.first.toString(), card["id"].asText())
        assertTrue(card["referenceDisplay"].isNull)
        assertFalse(card.has("body"))
        val cardSource = context.getBean(com.kostolany.server.content.application.PublishedContents::class.java).cards(setOf(source.first)).getValue(source.first)
        assertFalse(mapper.writeValueAsString(cardSource).contains(longText))
        val plan = sql.queryForList("EXPLAIN (ANALYZE, BUFFERS, FORMAT JSON) SELECT p.story_id FROM app.discovery_placement p WHERE p.context_kind='story' AND p.context_story_id=? AND p.slot='related' ORDER BY p.position,p.id", base).first().values.first().toString()
        assertTrue(plan.contains("Actual Rows"))
        println("Related slot small-fixture plan: $plan")
    }

    /** 새 GET의 전송 정책과 제품 등록 경로를 실제 Spring에 연결한다. */
    @Test
    fun gGetBodyAndProductMappings() {
        val author = member().second
        val source = story(author)
        for (path in listOf("/v1/stories/${source.first}", "/v1/stories/${source.first}/explanations/adult?revisionId=${source.second}", "/v1/stories/${source.first}/related-stories?section=related")) {
            val request = HttpRequest.newBuilder(URI("http://127.0.0.1:$port$path")).header("Content-Type", "application/json").method("GET", HttpRequest.BodyPublishers.ofString("{}")).build()
            error(client.send(request, HttpResponse.BodyHandlers.ofString()), 400, "VALIDATION_FAILED")
        }
        val mappings = context.getBean(org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping::class.java).handlerMethods.keys.flatMap { info -> info.patternValues.filter { it.startsWith("/v1/") }.flatMap { path -> info.methodsCondition.methods.map { it.name to path } } }
        assertEquals(85, mappings.size)
        assertEquals(85, mappings.toSet().size)
        assertTrue(mappings.contains("PUT" to "/v1/me/asset-holds/{holdId}"))
        assertTrue(mappings.contains("DELETE" to "/v1/me/asset-holds/{holdId}"))
        assertTrue(mappings.contains("GET" to "/v1/assets/image-candidates"))
        assertTrue(mappings.contains("GET" to "/v1/assets/{assetId}/access"))
        assertTrue(mappings.contains("POST" to "/v1/me/asset-preparations"))
        assertTrue(mappings.contains("POST" to "/v1/me/asset-preparations/{preparationId}/confirmation"))
        assertTrue(mappings.contains("GET" to "/v1/me/asset-preparations/{preparationId}"))
        assertTrue(mappings.contains("GET" to "/v1/mention-candidates"))
        assertTrue(mappings.containsAll(listOf("GET" to "/v1/me/drafts", "GET" to "/v1/me/drafts/{draftId}", "PUT" to "/v1/me/drafts/{draftId}")))
        assertTrue(mappings.containsAll(listOf("POST" to "/v1/me/drafts/{draftId}/publications", "GET" to "/v1/me/drafts/{draftId}/publications/{operationId}")))
        assertTrue(mappings.containsAll(listOf("GET" to "/v1/publishing/topics", "GET" to "/v1/me/publishing/publications")))
        assertTrue(mappings.containsAll(listOf("/v1/feed", "/v1/explore", "/v1/search").map { "GET" to it }))
        assertTrue(mappings.containsAll(listOf("/v1/topics/{topicId}", "/v1/topics/{topicId}/stories", "/v1/curations/{curationId}").map { "GET" to it }))
        val identity = "/v1/identities/{kind}/{identityId}"
        assertTrue(mappings.containsAll(listOf("", "/stories", "/lists", "/relationships").map { "GET" to "$identity$it" }))
        assertTrue(mappings.containsAll(listOf("POST" to "/v1/me/reports", "GET" to "/v1/me/report-operations/{operationId}")))
        assertTrue(mappings.containsAll(listOf("PUT" to "/v1/responses/{responseId}/my-reaction", "PUT" to "/v1/discussions/{kind}/{targetId}/state", "PUT" to "/v1/responses/{responseId}/visibility", "GET" to "/v1/discussions/{kind}/{targetId}/hidden-responses")))
        assertTrue(mappings.containsAll(listOf("GET" to "/v1/stories/{storyId}", "GET" to "/v1/stories/{storyId}/explanations/{level}", "GET" to "/v1/stories/{storyId}/related-stories")))
    }

    /** 두 키의 검증과 저장 grant 결속 및 현재 접근을 본문과 설명 모두에서 확인한다. */
    @Test
    fun gFriendRotationAndExplanationAccess() {
        val author = member().second
        val viewer = member()
        val source = story(author, "leveled", """{"facts":[],"interpretation":[]}""", "{}")
        sql.update("INSERT INTO app.level_content(revision_id,level,paragraphs,example,content_hash) VALUES(?,'adult',ARRAY['설명'],'',decode(repeat('00',32),'hex'))", source.second)
        for ((keyId, bytes) in listOf("test" to friendKey, "rotated" to rotatedKey)) {
            val grant = UUID.randomUUID()
            val mac = javax.crypto.Mac.getInstance("HmacSHA256").apply { init(javax.crypto.spec.SecretKeySpec(bytes, "HmacSHA256")) }
            val signed = "fl1.$keyId.$grant." + java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(mac.doFinal(("friend-link-v1\n$grant\n${source.first}").toByteArray(Charsets.US_ASCII)))
            error(get(source.first, query = "?friendLinkToken=$signed"), 404, "SHARE_TARGET_UNAVAILABLE")
            sql.update("INSERT INTO app.friend_link_grant(id,issuer_id,story_id,operation_id,request_fingerprint,key_id,token_digest,issued_origin,qualification) VALUES(?,?,?,?,decode(repeat('00',32),'hex'),?,?,'https://example.test','author')", grant, author, source.first, UUID.randomUUID(), keyId, java.security.MessageDigest.getInstance("SHA-256").digest(signed.toByteArray(Charsets.US_ASCII)))
            body(get(source.first, query = "?friendLinkToken=$signed"))
            body(call(viewer.first, "/v1/stories/${source.first}/explanations/adult?revisionId=${source.second}&friendLinkToken=$signed"))
            sql.update("INSERT INTO app.block(actor_id,writer_id,active,version) VALUES(?,?,true,1)", viewer.second, author)
            try {
                error(get(source.first, viewer.first, "?friendLinkToken=$signed"), 403, "STORY_ACCESS_DENIED")
                error(call(viewer.first, "/v1/stories/${source.first}/explanations/adult?revisionId=${source.second}&friendLinkToken=$signed"), 403, "STORY_ACCESS_DENIED")
            } finally {
                sql.update("DELETE FROM app.block WHERE actor_id=? AND writer_id=?", viewer.second, author)
            }
            sql.update("UPDATE app.friend_link_grant SET token_digest=? WHERE id=?", java.security.MessageDigest.getInstance("SHA-256").digest(("mismatched:$grant").toByteArray()), grant)
            error(get(source.first, query = "?friendLinkToken=$signed"), 404, "SHARE_TARGET_UNAVAILABLE")
        }
    }

    /** guest와 회원 요청을 같은 실제 HTTP 전송 경계로 실행한다. */
    private fun get(id: UUID, subject: UUID? = null, query: String = ""): HttpResponse<String> = call(subject ?: UUID.randomUUID(), "/v1/stories/$id$query", signed = subject?.let { token(it) } ?: "")

    /** 본문 자료는 시험 전용 관리 연결에서만 만들고 제품 발행 API를 추가하지 않는다. */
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
        context = SpringApplicationBuilder(ReadingTestApplication::class.java).profiles("test").properties(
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

    /** 실제 HTTP 표본 전체를 기존 OpenAPI와 검사하고 의도적 반례도 거절되는지 확인한다. */
    private fun verifyOpenApi() {
        val process = ProcessBuilder("node", "validation/reading-contract.cjs").directory(java.io.File(System.getProperty("project.root"))).redirectErrorStream(true).start()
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
                    path.substringBefore('?').endsWith("/related-stories") -> "/v1/stories/{storyId}/related-stories"
                    path.contains("/explanations/") -> "/v1/stories/{storyId}/explanations/{level}"
                    path.startsWith("/v1/stories/") -> "/v1/stories/{storyId}"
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
}

/** 실제 업무 모듈만 스캔하여 시험 fixture가 제품 경로로 등록되지 않게 한다. */
@SpringBootConfiguration
@EnableAutoConfiguration
@org.springframework.context.annotation.Import(ReadingJdbcObservation::class)
@ComponentScan("com.kostolany.server.collections", "com.kostolany.server.reading", "com.kostolany.server.sharing", "com.kostolany.server.content", "com.kostolany.server.account", "com.kostolany.server.assets", "com.kostolany.server.library", "com.kostolany.server.shared", "com.kostolany.server.catalog", "com.kostolany.server.community", "com.kostolany.server.discovery", "com.kostolany.server.membership", "com.kostolany.server.onboarding")
@ConfigurationPropertiesScan("com.kostolany.server.collections", "com.kostolany.server.reading", "com.kostolany.server.sharing", "com.kostolany.server.account", "com.kostolany.server.shared", "com.kostolany.server.onboarding")
class ReadingTestApplication

/** 실제 JDBC 실행을 유지하면서 시험 서버 업무 query 호출 수만 관측한다. */
class ReadingJdbcObservation : org.springframework.beans.factory.config.BeanPostProcessor {
    /** 각 HTTP 시험 구간의 횟수만 세며 SQL·인자·개인 원문은 저장하지 않는다. */
    companion object {
        val queries = java.util.concurrent.atomic.AtomicInteger()
        val updates = java.util.concurrent.atomic.AtomicInteger()
        val batches = java.util.concurrent.atomic.AtomicInteger()

        /** 지정한 조회 한 건만 latch로 멈추며 SQL 인자와 원문을 보관하지 않는다. */
        val beforeNextQuery = java.util.concurrent.atomic.AtomicReference<Pair<String, () -> Unit>?>()

        /** 실행 계획을 확인할 시험에만 성공한 JDBC 조회와 바인딩을 바로 전달한다. */
        val afterSuccessfulQuery = java.util.concurrent.atomic.AtomicReference<((String, Array<out Any?>) -> Unit)?>()
    }

    /** 제품 JdbcTemplate을 호출하면서 조회 시도 횟수와 성공 관측 지점을 제공한다. */
    override fun postProcessAfterInitialization(bean: Any, beanName: String): Any {
        if (bean !is JdbcTemplate) return bean
        val factory = org.springframework.aop.framework.ProxyFactory(bean)
        factory.isProxyTargetClass = true
        factory.addAdvice(
            org.aopalliance.intercept.MethodInterceptor { invocation ->
                val query = invocation.method.name.startsWith("query")
                if (invocation.method.name == "update") updates.incrementAndGet()
                if (invocation.method.name == "batchUpdate") batches.incrementAndGet()
                val statement = invocation.arguments.firstOrNull() as? String
                if (query) {
                    queries.incrementAndGet()
                    val gate = beforeNextQuery.get()
                    if (gate != null && statement?.startsWith(gate.first) == true && beforeNextQuery.compareAndSet(gate, null)) gate.second()
                }
                val result = invocation.proceed()
                if (query && statement != null) afterSuccessfulQuery.get()?.invoke(statement, invocation.arguments)
                result
            },
        )
        return factory.proxy
    }
}
