package com.kostolany.discovery

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import com.kostolany.foundation.IsolatedDatabase
import com.kostolany.reading.ReadingJdbcObservation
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
import org.springframework.context.annotation.Import
import org.springframework.jdbc.core.JdbcTemplate
import java.io.File
import java.net.InetSocketAddress
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.security.SecureRandom
import java.time.Duration
import java.time.Instant
import java.util.Base64
import java.util.Date
import java.util.UUID
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/** 제품 공개 신원 경로를 실제 Spring 서버와 전용 PostgreSQL로 검증한다. */
@Tag("integration")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class PublicIdentityApiIntegrationTest {
    private val mapper = ObjectMapper()
    private val client = HttpClient.newHttpClient()
    private val key = RSAKeyGenerator(2048).keyID("public-identity-test").generate()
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
            app = SpringApplicationBuilder(PublicIdentityTestApplication::class.java).profiles("test").properties(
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
            println("Public identity endpoints: Spring=127.0.0.1:${protocol.localPort} JWKS=127.0.0.1:${jwks.address.port}")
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

    /** 같은 UUID의 작가와 Publication을 분리하고 About의 차단 예외를 지킨다. */
    @Test
    fun bTypedIdentityAndBlock() {
        val writer = member()
        val viewer = member()
        sql.update("UPDATE app.profile SET bio='짧은 소개',pronouns=ARRAY['they','them'],public_metadata=?::jsonb WHERE user_id=?", """{"handle":"writer","website":"https://example.test","about":["첫 문단","둘째 문단"],"reference":{"followers":"10K","evidenceRef":"synthetic"}}""", writer.second)
        sql.update("INSERT INTO app.publication(id,name,about,website,avatar_bundle_key,verified) VALUES(?,'출판물',ARRAY['출판물 소개'],'https://example.test/publication','synthetic/avatar',true)", writer.second)
        sql.update("INSERT INTO app.follow(id,actor_id,target_kind,writer_id,active,followed_at) VALUES(?,?,'writer',?,true,CURRENT_TIMESTAMP)", UUID.randomUUID(), viewer.second, writer.second)
        val path = "/v1/identities/writer/${writer.second}"
        val profile = ok(call(path))
        assertEquals("writer", profile["identity"]["kind"].asText())
        assertEquals("writer", profile["identity"]["handle"].asText())
        assertEquals("짧은 소개", profile["bio"].asText())
        assertEquals(listOf("첫 문단", "둘째 문단"), profile["about"].map(JsonNode::asText))
        assertEquals(listOf("they", "them"), profile["pronouns"].map(JsonNode::asText))
        assertEquals("10K", profile["referenceDisplay"]["followers"].asText())
        assertEquals(1, profile["followers"].asInt())
        assertFalse(profile["membership"]["member"].asBoolean())
        assertTrue(profile["membership"]["memberSince"].isNull)
        val pub = ok(call("/v1/identities/publication/${writer.second}"))
        assertEquals("출판물", pub["identity"]["name"].asText())
        assertEquals("synthetic/avatar", pub["identity"]["avatarBundleKey"].asText())
        assertTrue(pub["identity"]["verified"].asBoolean())
        assertTrue(pub["membership"].isNull)
        assertTrue(pub["pronouns"].isEmpty)
        assertEquals(0, pub["followers"].asInt())
        ok(call("/v1/me/blocks/${writer.second}", viewer.first, method = "PUT", input = """{"operationId":"${UUID.randomUUID()}","expectedVersion":0,"blocked":true}"""))
        val blocked = ok(call(path, viewer.first))
        assertEquals(profile["about"], blocked["about"])
        assertFalse(blocked["canReadLists"].asBoolean())
        assertFalse(blocked["canReadStories"].asBoolean())
        assertTrue(blocked["pinnedStoryIds"].isEmpty)
        assertTrue(ok(call("/v1/identities/publication/${writer.second}", viewer.first))["canReadStories"].asBoolean())
        sql.update("UPDATE app.publication SET active=false WHERE id=?", writer.second)
        expect(call("/v1/identities/publication/${writer.second}"), 404, "RESOURCE_UNAVAILABLE")
        assertEquals(0L, sql.queryForObject("SELECT count(*) FROM app.membership_account WHERE user_id=?", Long::class.java, writer.second))
    }

    /** 검증된 연속 Member와 Friend의 시작을 구별하고 과거 이력 없는 월을 추정하지 않는다. */
    @Test
    fun bCurrentMembershipUsesVerifiedPeriodsOnly() {
        val writer = member()
        val path = "/v1/identities/writer/${writer.second}"
        sql.update("INSERT INTO app.membership_account(user_id,apple_account_token,google_account_id) VALUES(?,?,repeat('b',43))", writer.second, UUID.randomUUID())
        val member = verifiedPeriod(writer.second, "member", "2026-08-01", "2026-11-20", false)
        val friend = verifiedPeriod(writer.second, "friend", "2026-11-20", "2099-01-01", true)
        verifiedPeriod(writer.second, "friend", "2026-05-01", "2026-07-18", false)
        verifiedPeriod(writer.second, "friend", "2020-01-01", "2099-01-01", true, "sandbox")
        val joined = ok(call(path))["membership"]
        assertTrue(joined["member"].asBoolean())
        assertTrue(joined["friend"].asBoolean())
        assertEquals("2026-08", joined["memberSince"].asText())
        assertEquals("2026-11", joined["friendSince"].asText())
        sql.update("UPDATE app.subscription_item SET access_from=NULL WHERE subscription_id=?", friend)
        assertEquals("2026-11", ok(call(path))["membership"]["friendSince"].asText())
        sql.update("UPDATE app.subscription SET history_from=NULL WHERE id=?", member)
        assertTrue(ok(call(path))["membership"]["memberSince"].isNull)
        sql.update("UPDATE app.subscription SET history_from=NULL WHERE id=?", friend)
        assertTrue(ok(call(path))["membership"]["friendSince"].isNull)
        sql.update("UPDATE app.subscription SET normalized_state='grace' WHERE id=?", friend)
        sql.update("UPDATE app.subscription_item SET access_until='2026-12-01',grace_until='2099-01-01' WHERE subscription_id=?", friend)
        assertTrue(ok(call(path))["membership"]["friend"].asBoolean())
        sql.update("UPDATE app.subscription_item SET revoked_at='2026-12-01' WHERE subscription_id=?", friend)
        assertFalse(ok(call(path))["membership"]["member"].asBoolean())
    }

    /** 항목에 시작이 없어도 검증 거래가 미래에 시작하면 현재 자격을 부여하지 않는다. */
    @Test
    fun reviewMembershipWaitsForVerifiedStart() {
        val writer = member()
        val path = "/v1/identities/writer/${writer.second}"
        sql.update("INSERT INTO app.membership_account(user_id,apple_account_token,google_account_id) VALUES(?,?,?)", writer.second, UUID.randomUUID(), "a" + "b".repeat(42))
        val friend = verifiedPeriod(writer.second, "friend", "2098-01-01", "2099-01-01", true)
        sql.update("UPDATE app.subscription_item SET access_from=NULL WHERE subscription_id=?", friend)
        val before = ok(call(path))["membership"]
        assertFalse(before["member"].asBoolean())
        assertFalse(before["friend"].asBoolean())
        assertTrue(before["friendSince"].isNull)
        sql.update("UPDATE app.subscription_item SET access_from=clock_timestamp()-interval '1 day' WHERE subscription_id=?", friend)
        assertFalse(ok(call(path))["membership"]["friend"].asBoolean())
        sql.update("UPDATE app.subscription_item SET access_from=NULL WHERE subscription_id=?", friend)
        sql.update("UPDATE app.verified_transaction SET period_start=NULL WHERE subscription_id=?", friend)
        val unknownStart = ok(call(path))["membership"]
        assertTrue(unknownStart["member"].asBoolean())
        assertTrue(unknownStart["friend"].asBoolean())
        assertTrue(unknownStart["friendSince"].isNull)
    }

    /** 같은 공급자와 환경이어도 다른 앱의 증명 거래로 회원 자격을 표시하지 않는다. */
    @Test
    fun reviewMembershipRejectsCrossAppProof() {
        val writer = member()
        val path = "/v1/identities/writer/${writer.second}"
        sql.update("INSERT INTO app.membership_account(user_id,apple_account_token,google_account_id) VALUES(?,?,?)", writer.second, UUID.randomUUID(), "a" + "c".repeat(42))
        val subscription = verifiedPeriod(writer.second, "friend", "2026-06-01", "2099-01-01", true)
        assertTrue(ok(call(path))["membership"]["friend"].asBoolean())
        val otherApp = UUID.randomUUID()
        sql.update("INSERT INTO app.product_offer(id,provider,environment,app_identifier,product_id,tier,period,subscription_group_id,configuration_ref) VALUES(?,'apple','production','different.app',?,'friend','monthly','group','synthetic')", otherApp, otherApp.toString())
        sql.update("UPDATE app.verified_transaction SET offer_id=? WHERE subscription_id=?", otherApp, subscription)
        expect(call(path), 503, "MEMBERSHIP_UNAVAILABLE", "later")
    }

    /** 시험 결제는 실행하지 않고 검증 완료 후의 합성 자격 구간만 DB에 준비한다. */
    private fun verifiedPeriod(writer: UUID, tier: String, start: String, end: String, current: Boolean, environment: String = "production"): UUID {
        val offer = UUID.randomUUID()
        val subscription = UUID.randomUUID()
        val proof = UUID.randomUUID()
        sql.update("INSERT INTO app.product_offer(id,provider,environment,app_identifier,product_id,tier,period,subscription_group_id,configuration_ref) VALUES(?,'apple',?,'synthetic.app',?,?,'monthly','group','synthetic')", offer, environment, offer.toString(), tier)
        sql.update(
            "INSERT INTO app.subscription(id,user_id,provider,environment,app_identifier,provider_key_digest,provider_key_ciphertext,provider_state,normalized_state,snapshot_digest,verified_at,history_from) VALUES(?,?,'apple',?,'synthetic.app',decode(replace(?,'-','')||repeat('00',16),'hex'),decode('00','hex'),'synthetic',?,decode(replace(?,'-','')||repeat('00',16),'hex'),CURRENT_TIMESTAMP,'2019-01-01')",
            subscription,
            writer,
            environment,
            subscription.toString(),
            if (current) "active" else "expired",
            subscription.toString(),
        )
        sql.update("INSERT INTO app.verified_transaction(id,user_id,subscription_id,provider,environment,provider_transaction_id,offer_id,period_start,period_end,evidence_digest,first_verified_at,last_verified_at) VALUES(?,?,?,'apple',?,?,?,?::timestamptz,?::timestamptz,decode(repeat('00',32),'hex'),CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)", proof, writer, subscription, environment, proof.toString(), offer, start + "T00:00:00Z", end + "T00:00:00Z")
        if (current) sql.update("INSERT INTO app.subscription_item(subscription_id,offer_id,item_role,access_from,access_until,proof_transaction_id) VALUES(?,?,'current',?::timestamptz,?::timestamptz,?)", subscription, offer, start + "T00:00:00Z", end + "T00:00:00Z", proof)
        return subscription
    }

    /** 실제 Profile Save의 이름과 소개·대명사가 공개 identity에 반영된다. */
    @Test
    fun bRealProfileSaveIsVisible() {
        val writer = member()
        val path = "/v1/identities/writer/${writer.second}"
        assertEquals("공개 이름", ok(call(path))["identity"]["name"].asText())
        ok(call("/v1/me/profile", writer.first, method = "PUT", input = """{"operationId":"${UUID.randomUUID()}","expectedVersion":1,"name":"새 공개 이름","bio":"새 소개","pronouns":["she","her"],"photoAssetId":null}"""))
        val photo = UUID.randomUUID()
        sql.update("INSERT INTO app.asset(id,uploader_id,purpose,origin,state,storage_bucket,storage_key,mime_type,byte_size,width,height,sha256,ready_at) VALUES (?,?,'profile','library','ready','synthetic',?,'image/png',1,1,1,decode(repeat('00',32),'hex'),CURRENT_TIMESTAMP)", photo, writer.second, photo.toString())
        sql.update("INSERT INTO app.asset_preparation(id,actor_id,asset_id,operation_id,request_fingerprint,purpose,state,staging_bucket,staging_key,declared_mime,declared_size,declared_width,declared_height,transform_version,deadline_at,protection_expires_at,completed_at) VALUES (?,?,?,?,decode(repeat('00',32),'hex'),'profile','ready','synthetic',?,'image/png',1,1,1,1,CURRENT_TIMESTAMP+interval '24 hours',CURRENT_TIMESTAMP+interval '7 days',CURRENT_TIMESTAMP)", UUID.randomUUID(), writer.second, photo, UUID.randomUUID(), photo.toString())
        ok(call("/v1/me/profile", writer.first, method = "PUT", input = """{"operationId":"${UUID.randomUUID()}","expectedVersion":2,"name":"새 공개 이름","bio":"새 소개","pronouns":["she","her"],"photoAssetId":"$photo"}"""))
        val after = ok(call(path))
        assertEquals(photo.toString(), after["identity"]["photoAssetId"].asText())
        assertTrue(after["identity"]["avatarBundleKey"].isNull)
        assertFalse(after.toString().contains("storageKey"))
        assertEquals("새 공개 이름", after["identity"]["name"].asText())
        assertEquals("새 소개", after["bio"].asText())
        assertEquals(listOf("she", "her"), after["pronouns"].map(JsonNode::asText))
    }

    /** 미확정 자격과 저장소 장애는 확인된 무료 상태로 반환되지 않는다. */
    @Test
    fun bMembershipFailureIsDistinctFromFree() {
        val writer = member()
        val path = "/v1/identities/writer/${writer.second}"
        assertFalse(ok(call(path))["membership"]["member"].asBoolean())
        val binding = UUID.randomUUID()
        sql.update("INSERT INTO app.membership_account(user_id,apple_account_token,google_account_id,last_error_code) VALUES(?,?,repeat('a',43),'synthetic-failure')", writer.second, binding)
        expect(call(path), 503, "MEMBERSHIP_UNAVAILABLE", "later")
        sql.update("DELETE FROM app.membership_account WHERE user_id=?", writer.second)
        admin("REVOKE SELECT ON app.subscription FROM foundation_runtime")
        try {
            expect(call(path), 503, "MEMBERSHIP_UNAVAILABLE", "later")
        } finally {
            admin("GRANT SELECT ON app.subscription TO foundation_runtime")
        }
        assertFalse(ok(call(path))["membership"]["member"].asBoolean())
    }

    /** 공개 라우트도 파라미터 검증과 인증 실패를 동일한 전송 경계로 처리한다. */
    @Test
    fun bAuthenticationAndStrictQuery() {
        val writer = member()
        val path = "/v1/identities/writer/${writer.second}"
        expect(call("/v1/identities/topic/${writer.second}"), 400, "VALIDATION_FAILED")
        expect(call("/v1/identities/writer/short"), 400, "VALIDATION_FAILED")
        expect(call("$path?unknown=1"), 400, "VALIDATION_FAILED")
        expect(call(path, bearer = "invalid"), 401, "AUTH_INVALID")
        expect(call(path, bearer = token(UUID.randomUUID(), "service_role")), 401, "AUTH_INVALID")
        expect(call(path, UUID.randomUUID()), 409, "ACCOUNT_NOT_INITIALIZED")
        val body = HttpRequest.newBuilder(URI("http://127.0.0.1:${app.webServer.port}$path")).method("GET", HttpRequest.BodyPublishers.ofString("{}")).build()
        val response = client.send(body, HttpResponse.BodyHandlers.ofString())
        assertEquals(400, response.statusCode())
        ok(call(path, writer.first))
    }

    /** 고정·작성·보관 자료를 안정 정렬하고 모든 페이지에서 공개 고정 ID를 유지한다. */
    @Test
    fun cStoryOrderAndCursor() {
        val writer = member()
        val author = writer.second
        val pinned = story(author)
        val first = story(author, kind = "written", publishedAt = "2026-12-01T00:00:00Z")
        val tie = story(author, kind = "written", publishedAt = "2026-12-01T00:00:00Z")
        val oldest = story(author, kind = "written", publishedAt = "2026-11-01T00:00:00Z")
        val reference = story(author)
        val fallback = story(author)
        val unlisted = story(author, visibility = "unlisted")
        val other = story(member().second)
        pin("writer", author, pinned, 100)
        pin("writer", author, unlisted, 101)
        pin("writer", author, other, 102)
        place("story", reference, 100)
        place("story", pinned, 101)
        val path = "/v1/identities/writer/$author/stories"
        val page = ok(call("$path?limit=1"))
        val cursor = page["nextCursor"].asText()
        assertEquals(listOf(pinned.toString()), ids(page))
        assertEquals(listOf(pinned.toString()), page["pinnedIds"].map(JsonNode::asText))
        assertEquals(6, page["total"].asInt())
        assertEquals(listOf(pinned.toString()), ok(call("/v1/identities/writer/$author"))["pinnedStoryIds"].map(JsonNode::asText))
        val expected = listOf(pinned.toString()) + listOf(first, tie).map(UUID::toString).sorted() + listOf(oldest, reference, fallback).map(UUID::toString)
        assertEquals(expected, ids(ok(call(path))))
        val next = ok(call("$path?limit=1&cursor=$cursor"))
        assertEquals(page["pinnedIds"], next["pinnedIds"])
        assertEquals(page["snapshot"], next["snapshot"])
        assertEquals(listOf(expected[1]), ids(next))
        expect(call("$path?limit=2&cursor=$cursor"), 400, "INVALID_CURSOR")
        expect(call("$path?limit=1&cursor=${cursor}A"), 400, "INVALID_CURSOR")
        expect(call("$path?limit=1&cursor=$cursor", writer.first), 400, "INVALID_CURSOR")
        expect(call("$path?limit=1&limit=2"), 400, "VALIDATION_FAILED")
        expect(call("$path?limit=101"), 400, "VALIDATION_FAILED")
        expect(call("$path?cursor="), 400, "VALIDATION_FAILED")
        expect(call("$path?visibility=private"), 400, "VALIDATION_FAILED")
        sql.update("UPDATE app.story SET visibility='unlisted' WHERE id=?", pinned)
        expect(call("$path?limit=1&cursor=$cursor"), 409, "COLLECTION_CHANGED", "reload")
        val owner = ok(call("$path?visibility=unlisted", writer.first))
        assertEquals(setOf(pinned.toString(), unlisted.toString()), ids(owner).toSet())
        assertTrue(owner["pinnedIds"].isEmpty)
        expect(call("$path?visibility=unlisted"), 403, "ACTION_NOT_ALLOWED")
        ok(call("/v1/stories/$unlisted"))
    }

    /** Publication은 소속 글만 표시하고 차단된 글 작성자를 다시 검사한다. */
    @Test
    fun cPublicationDoesNotCompromiseTypedAccess() {
        val writer = member()
        val visitor = member()
        val coauthor = member()
        sql.update("INSERT INTO app.publication(id,name) VALUES(?,'같은 UUID 출판물')", writer.second)
        val public = story(coauthor.second, writer.second)
        val unlisted = story(coauthor.second, writer.second, visibility = "unlisted")
        val outside = story(writer.second)
        val path = "/v1/identities/publication/${writer.second}/stories"
        pin("publication", writer.second, public, 120)
        pin("publication", writer.second, unlisted, 121)
        pin("publication", writer.second, outside, 122)
        assertEquals(listOf(public.toString()), ids(ok(call(path))))
        assertEquals(listOf(outside.toString()), ids(ok(call("/v1/identities/writer/${writer.second}/stories"))))
        expect(call("$path?visibility=unlisted", writer.first), 403, "ACTION_NOT_ALLOWED")
        block(visitor.first, coauthor.second, true, 0)
        assertTrue(ok(call(path, visitor.first))["pinnedIds"].isEmpty)
        assertTrue(ids(ok(call(path, visitor.first))).isEmpty())
        expect(call("/v1/identities/writer/${coauthor.second}/stories", visitor.first), 404, "RESOURCE_UNAVAILABLE")
        block(visitor.first, coauthor.second, false, 1)
        assertEquals(listOf(public.toString()), ids(ok(call(path, visitor.first))))
    }

    /** 기존 공개 List DTO와 저장 epoch를 쓰고 본인도 비공개 목록을 받지 않는다. */
    @Test
    fun dPublicListProjectionAndEpoch() {
        val writer = member()
        val visitor = member()
        val pinned = newList(writer.first, "보관 배치")
        val other = newList(writer.first, "신규")
        val privateList = newList(writer.first, "개인", "private")
        sql.update("INSERT INTO app.story_list(id,owner_user_id,kind,name,name_key,description,visibility) VALUES(?,?,'reading','읽기 목록','읽기 목록','','private')", UUID.randomUUID(), writer.second)
        place("list", pinned, 200)
        val publicStory = story(writer.second)
        val unlisted = story(writer.second, visibility = "unlisted")
        val visitorUnlisted = story(visitor.second, visibility = "unlisted")
        for ((position, id) in listOf(publicStory, unlisted, visitorUnlisted).withIndex()) {
            sql.update("INSERT INTO app.list_item(list_id,story_id,incarnation,position) VALUES(?,?,?,?)", pinned, id, UUID.randomUUID(), position)
        }
        val path = "/v1/identities/writer/${writer.second}/lists"
        assertEquals(listOf(pinned.toString(), other.toString()), ids(ok(call(path, writer.first))))
        val guest = ok(call(path))["items"][0]
        assertEquals(1, guest["itemCount"].asInt())
        val viewer = ok(call(path, visitor.first))["items"][0]
        assertEquals(2, viewer["itemCount"].asInt())
        assertEquals(viewer, ok(call("/v1/lists/$pinned?view=public", visitor.first)))
        assertTrue(ok(call(path, writer.first))["items"][0]["canManage"].asBoolean())
        assertFalse(viewer["canManage"].asBoolean())
        assertFalse(ids(ok(call(path))).contains(privateList.toString()))
        val save = """{"operationId":"${UUID.randomUUID()}","expectedVersion":0,"saved":true,"expectedPublicEpoch":1}"""
        ok(call("/v1/me/saved-lists/$pinned", visitor.first, method = "PUT", input = save))
        val saved = ok(call("$path?limit=1", visitor.first))
        assertTrue(saved["items"][0]["saved"].asBoolean())
        assertEquals(1, saved["items"][0]["saveCount"].asInt())
        val oldCursor = saved["nextCursor"].asText()
        listVisibility(writer.first, pinned, "private", 1)
        expect(call("$path?limit=1&cursor=$oldCursor", visitor.first), 409, "COLLECTION_CHANGED", "reload")
        assertEquals(listOf(other.toString()), ids(ok(call(path, visitor.first))))
        listVisibility(writer.first, pinned, "public", 2)
        val reopened = ok(call(path, visitor.first))["items"][0]
        assertFalse(reopened["saved"].asBoolean())
        assertEquals(1, reopened["savedVersion"].asInt())
        assertEquals(0, reopened["saveCount"].asInt())
        assertEquals(2, reopened["publicEpoch"].asInt())
        block(visitor.first, writer.second, true, 0)
        expect(call(path, visitor.first), 404, "RESOURCE_UNAVAILABLE")
        block(visitor.first, writer.second, false, 1)
        val beforeDelete = ok(call("$path?limit=1", visitor.first))
        ok(call("/v1/lists/$pinned", writer.first, method = "DELETE", headers = mapOf("Idempotency-Key" to UUID.randomUUID().toString(), "X-Expected-Version" to reopened["version"].asText())))
        expect(call("$path?limit=1&cursor=${beforeDelete["nextCursor"].asText()}", visitor.first), 409, "COLLECTION_CHANGED", "reload")
        assertEquals(listOf(other.toString()), ids(ok(call(path, visitor.first))))
    }

    /** 목록 소유자는 UUID 우연 일치와 무관하게 각각의 FK로 조회한다. */
    @Test
    fun dPublicationListsAreSeparate() {
        val writer = member()
        sql.update("INSERT INTO app.publication(id,name) VALUES(?,'출판물')", writer.second)
        val personal = newList(writer.first, "개인 공개 목록")
        val publicationList = UUID.randomUUID()
        sql.update("INSERT INTO app.story_list(id,owner_publication_id,kind,name,name_key,description,visibility) VALUES(?,?,'custom','출판물 공개','출판물 공개','','public')", publicationList, writer.second)
        val path = "/v1/identities/publication/${writer.second}/lists"
        val publication = ok(call(path, writer.first))["items"].single()
        assertEquals(publicationList.toString(), publication["id"].asText())
        assertEquals("publication", publication["owner"]["kind"].asText())
        assertFalse(publication["canManage"].asBoolean())
        assertEquals(listOf(personal.toString()), ids(ok(call("/v1/identities/writer/${writer.second}/lists"))))
        expect(call("$path?visibility=private"), 400, "VALIDATION_FAILED")
    }

    /** 실제 목록 생성 명령에서 발급한 UUID를 사용한다. */
    private fun newList(subject: UUID, name: String, visibility: String = "public"): UUID {
        val value = ok(call("/v1/me/lists", subject, method = "POST", input = """{"operationId":"${UUID.randomUUID()}","name":"$name","visibility":"$visibility"}"""))
        return UUID.fromString(value["current"]["value"]["id"].asText())
    }

    /** 현재 목록 메타 버전을 기존 공개 범위 변경 명령에 전달한다. */
    private fun listVisibility(subject: UUID, list: UUID, visibility: String, version: Int) {
        ok(call("/v1/lists/$list/visibility", subject, method = "PUT", input = """{"operationId":"${UUID.randomUUID()}","expectedVersion":$version,"visibility":"$visibility"}"""))
    }

    /** 공개 관계의 소유자와 별개로 조회자 자신의 버튼 상태만 반환한다. */
    @Test
    fun eTypedRelationshipsAndPrivateEmailIsolation() {
        val owner = member()
        val recommended = member()
        val unplaced = member()
        val viewer = member()
        val topic = UUID.randomUUID()
        sql.update("INSERT INTO app.publication(id,name) VALUES(?,'관계 출판물')", recommended.second)
        sql.update("INSERT INTO app.topic(id,name,publishing_search_key,catalog_position) VALUES(?,'토픽','토픽',401)", topic)
        follow(owner.first, "writer", unplaced.second)
        follow(owner.first, "writer", recommended.second)
        follow(owner.first, "publication", recommended.second)
        follow(owner.first, "topic", topic)
        email(owner.first, recommended.second, true, 1)
        val path = "/v1/identities/writer/${owner.second}/relationships"
        place("writer", recommended.second, 400)
        place("publication", recommended.second, 399)
        sql.update("UPDATE app.follow SET followed_at='2026-06-01T00:00:00Z' WHERE actor_id=?", owner.second)
        val first = ok(call("$path?direction=following&limit=2", viewer.first))
        assertEquals(listOf("publication:${recommended.second}", "writer:${recommended.second}"), relationshipKeys(first))
        assertEquals(4, first["total"].asInt())
        assertFalse(first["items"][1]["relationship"]["emailEnabled"].asBoolean())
        assertEquals(0, first["items"][1]["relationship"]["version"].asInt())
        val cursor = first["nextCursor"].asText()
        val second = ok(call("$path?direction=following&limit=2&cursor=$cursor", viewer.first))
        assertEquals(listOf("topic:$topic", "writer:${unplaced.second}"), relationshipKeys(second))
        assertTrue(second["nextCursor"].isNull)
        assertEquals(first["snapshot"], second["snapshot"])
        email(owner.first, recommended.second, false, 2)
        assertEquals(second, ok(call("$path?direction=following&limit=2&cursor=$cursor", viewer.first)))
        expect(call("$path?direction=followers&limit=2&cursor=$cursor", viewer.first), 400, "INVALID_CURSOR")
        expect(call("$path?direction=following&limit=2&cursor=$cursor", owner.first), 400, "INVALID_CURSOR")
        expect(call("$path?direction=following&limit=2&cursor=$cursor", member().first), 400, "INVALID_CURSOR")
        follow(viewer.first, "writer", recommended.second)
        email(viewer.first, recommended.second, true, 1)
        expect(call("$path?direction=following&limit=2&cursor=$cursor", viewer.first), 409, "COLLECTION_CHANGED", "reload")
        val personalized = ok(call("$path?direction=following", viewer.first))
        assertTrue(personalized["items"][1]["relationship"]["emailEnabled"].asBoolean())
        assertEquals(2, personalized["items"][1]["relationship"]["version"].asInt())
        assertFalse(ok(call("$path?direction=following"))["items"][1]["relationship"]["active"].asBoolean())
        block(viewer.first, owner.second, true, 0)
        assertEquals(4, ok(call("$path?direction=following", viewer.first))["total"].asInt())
        assertEquals(4, ok(call("/v1/identities/writer/${owner.second}"))["following"].asInt())
        expect(call(path), 400, "VALIDATION_FAILED")
        expect(call("$path?direction=followers&direction=following"), 400, "VALIDATION_FAILED")
        expect(call("$path?direction=other"), 400, "VALIDATION_FAILED")
    }

    /** 역관계의 typed 원본과 Publication 정관계의 실제 빈 상태를 확인한다. */
    @Test
    fun eFollowersByTypedTarget() {
        val writer = member()
        val follower = member()
        val publicationFollower = member()
        sql.update("INSERT INTO app.publication(id,name) VALUES(?,'같은 UUID')", writer.second)
        follow(follower.first, "writer", writer.second)
        follow(publicationFollower.first, "publication", writer.second)
        val writerPath = "/v1/identities/writer/${writer.second}/relationships"
        val pubPath = "/v1/identities/publication/${writer.second}/relationships"
        assertEquals(listOf("writer:${follower.second}"), relationshipKeys(ok(call("$writerPath?direction=followers"))))
        assertEquals(listOf("writer:${publicationFollower.second}"), relationshipKeys(ok(call("$pubPath?direction=followers"))))
        val empty = ok(call("$pubPath?direction=following"))
        assertTrue(empty["items"].isEmpty)
        assertEquals(0, empty["total"].asInt())
        assertTrue(empty["nextCursor"].isNull)
        assertEquals(1, ok(call("/v1/identities/publication/${writer.second}"))["followers"].asInt())
        follow(follower.first, "writer", writer.second, false, 1)
        assertEquals(0, ok(call("$writerPath?direction=followers"))["total"].asInt())
        assertEquals(1, ok(call("$pubPath?direction=followers"))["total"].asInt())
    }

    /** 활성 정관계와 역관계는 기존 제품 쓰기를 통해 실제 DB에 준비한다. */
    private fun follow(actor: UUID, kind: String, target: UUID, following: Boolean = true, version: Int = 0) {
        ok(call("/v1/me/follows/$kind/$target", actor, method = "PUT", input = """{"operationId":"${UUID.randomUUID()}","expectedVersion":$version,"following":$following}"""))
    }

    /** 이메일 선택은 관계 소유자의 실제 API에서만 바꾼다. */
    private fun email(actor: UUID, writer: UUID, enabled: Boolean, version: Int) {
        ok(call("/v1/me/writer-email-subscriptions/$writer", actor, method = "PUT", input = """{"operationId":"${UUID.randomUUID()}","expectedRelationshipVersion":$version,"enabled":$enabled}"""))
    }

    /** 관계 행의 안정 키에 대상 종류와 UUID를 모두 사용한다. */
    private fun relationshipKeys(body: JsonNode): List<String> = body["items"].map { "${it["target"]["kind"].asText()}:${it["target"]["id"].asText()}" }

    /** 기존 관련 글 카드와 실제 개인 상태·반응을 같은 원본에서 읽는다. */
    @Test
    fun fCardsAndExistingReadingProjectionAgree() {
        val writer = member()
        val viewer = member()
        val base = story(writer.second)
        val target = story(writer.second)
        val draft = UUID.randomUUID()
        sql.update("INSERT INTO app.draft(id,author_id,document,document_version,state) VALUES(?,?,?::jsonb,0,'editable')", draft, writer.second, """{"schemaVersion":3,"version":0,"title":"초안","body":"본문","blocks":["paragraph"],"marks":[],"images":[],"mentions":[]}""")
        sql.update("INSERT INTO app.discovery_placement(id,context_kind,context_story_id,slot,target_kind,story_id,position) VALUES(?,'story',?,'related','story',?,0)", UUID.randomUUID(), base, target)
        val list = newList(viewer.first, "내 읽을 글")
        sql.update("INSERT INTO app.list_item(list_id,story_id,incarnation,position) VALUES(?,?,?,0)", list, target, UUID.randomUUID())
        sql.update("INSERT INTO app.history_story_boundary(user_id,story_id,version,last_operation_id) VALUES(?,?,1,?)", viewer.second, target, UUID.randomUUID())
        sql.update("INSERT INTO app.reading_history(user_id,story_id,visit_id,visited_at,clear_generation,story_boundary_version) VALUES(?,?,?,CURRENT_TIMESTAMP,0,1)", viewer.second, target, UUID.randomUUID())
        sql.update("INSERT INTO app.clap_contribution(id,actor_id,target_kind,story_id,count) VALUES(?,?,'story',?,7)", UUID.randomUUID(), viewer.second, target)
        val discussion = UUID.randomUUID()
        sql.update("INSERT INTO app.discussion(id,target_kind,story_id) VALUES(?,'story',?)", discussion, target)
        sql.update("INSERT INTO app.response(id,discussion_id,author_id,body) VALUES(?,?,?,'실제 루트')", UUID.randomUUID(), discussion, viewer.second)
        val path = "/v1/identities/writer/${writer.second}/stories"
        val profilePage = ok(call(path, viewer.first))
        assertFalse(ids(profilePage).contains(draft.toString()))
        val card = profilePage["items"].single { it["id"].asText() == target.toString() }
        assertEquals(card, ok(call("/v1/stories/$base/related-stories?section=related", viewer.first))["items"].single())
        assertTrue(card["bookmarked"].asBoolean())
        assertTrue(card["viewed"].asBoolean())
        assertEquals(7, card["claps"].asInt())
        assertEquals(1, card["rootResponses"].asInt())
        assertEquals(30, card["referenceDisplay"]["claps"].asInt())
        assertEquals(20, card["referenceDisplay"]["roots"].asInt())
        ok(call("/v1/me/mutes/writer/${writer.second}", viewer.first, method = "PUT", input = """{"operationId":"${UUID.randomUUID()}","expectedVersion":0,"muted":true}"""))
        assertTrue(ids(ok(call(path, viewer.first))).contains(target.toString()))
    }

    /** 네 조회는 업무 행을 변경하지 않고 DB 오류는 빈 성공과 구분한다. */
    @Test
    fun fReadFailureAndNoBusinessWrites() {
        val writer = member()
        val viewer = member()
        val paths = listOf("", "/stories", "/lists", "/relationships?direction=followers").map { "/v1/identities/writer/${writer.second}$it" }
        val before = databaseFootprint()
        for (path in paths) ok(call(path, viewer.first))
        assertEquals(before, databaseFootprint())
        for ((table, path, code) in listOf(
            Triple("follow", paths[0], "WRITE_RETRY_REQUIRED"),
            Triple("story", paths[1], "WRITE_RETRY_REQUIRED"),
            Triple("story_list", paths[2], "WRITE_RETRY_REQUIRED"),
            Triple("follow", paths[3], "WRITE_RETRY_REQUIRED"),
            Triple("block", paths[1], "FILTER_UNAVAILABLE"),
        )) {
            admin("REVOKE SELECT ON app.$table FROM foundation_runtime")
            try {
                expect(call(path, viewer.first), 503, code, "later")
            } finally {
                admin("GRANT SELECT ON app.$table TO foundation_runtime")
            }
        }
        assertEquals(before, databaseFootprint())
    }

    /** 커밋된 합성 업무 행의 개수와 내용 변경을 독립 연결에서 확인한다. */
    private fun databaseFootprint(): Map<String, String?> {
        val tables = listOf("app_user", "profile", "membership_account", "follow", "block", "story", "story_list", "saved_list", "command_receipt", "report", "reading_history", "clap_contribution")
        return tables.associateWith {
            sql.queryForObject("SELECT md5(coalesce(string_agg(t::text,',' ORDER BY t::text),'')) FROM app.$it t", String::class.java)
        }
    }

    /** 겹쳐 실행된 Block과 Profile Save는 글 카드의 읽기 스냅숏을 섞지 않는다. */
    @Test
    fun fStoriesUseOneSnapshotAcrossBlockAndProfileCommits() {
        val writer = member()
        val viewer = member()
        story(writer.second)
        val path = "/v1/identities/writer/${writer.second}/stories"
        val during = overlap("SELECT s.id,s.author_id,s.publication_id", { ok(call(path, viewer.first)) }) {
            block(viewer.first, writer.second, true, 0)
            ok(call("/v1/me/profile", writer.first, method = "PUT", input = """{"operationId":"${UUID.randomUUID()}","expectedVersion":1,"name":"새 이름","bio":"","pronouns":[],"photoAssetId":null}"""))
        }
        assertEquals("공개 이름", during["items"].single()["author"]["name"].asText())
        assertTrue(sql.queryForObject("SELECT active FROM app.block WHERE actor_id=? AND writer_id=?", Boolean::class.java, viewer.second, writer.second)!!)
        expect(call(path, viewer.first), 404, "RESOURCE_UNAVAILABLE")
        block(viewer.first, writer.second, false, 1)
        assertEquals("새 이름", ok(call(path, viewer.first))["items"].single()["author"]["name"].asText())
    }

    /** 공개 철회가 진행 중인 목록 응답과 후속 페이지가 각자의 시점을 지킨다. */
    @Test
    fun fListsUseOneSnapshotAcrossVisibilityCommit() {
        val writer = member()
        val reader = member()
        val first = newList(writer.first, "보관 목록")
        newList(writer.first, "다음 목록")
        place("list", first, 250)
        val path = "/v1/identities/writer/${writer.second}/lists?limit=1"
        val during = overlap("SELECT list_id,story_id FROM app.list_item", { ok(call(path, reader.first)) }) {
            listVisibility(writer.first, first, "private", 1)
        }
        assertEquals(listOf(first.toString()), ids(during))
        assertEquals(2, during["total"].asInt())
        assertEquals("private", sql.queryForObject("SELECT visibility FROM app.story_list WHERE id=?", String::class.java, first))
        expect(call("$path&cursor=${during["nextCursor"].asText()}", reader.first), 409, "COLLECTION_CHANGED", "reload")
        assertEquals(1, ok(call(path, reader.first))["total"].asInt())
    }

    /** 읽기 중 실제 Unfollow가 커밋되면 다음 요청만 새 관계 집합을 본다. */
    @Test
    fun fRelationshipsUseOneSnapshotAcrossFollowCommit() {
        val owner = member()
        val first = member()
        val second = member()
        follow(owner.first, "writer", first.second)
        follow(owner.first, "writer", second.second)
        val path = "/v1/identities/writer/${owner.second}/relationships?direction=following&limit=1"
        val during = overlap("SELECT target_kind,coalesce(writer_id,publication_id,topic_id),followed_at", { ok(call(path)) }) {
            follow(owner.first, "writer", first.second, false, 1)
        }
        assertEquals(2, during["total"].asInt())
        assertFalse(sql.queryForObject("SELECT active FROM app.follow WHERE actor_id=? AND writer_id=?", Boolean::class.java, owner.second, first.second)!!)
        expect(call("$path&cursor=${during["nextCursor"].asText()}"), 409, "COLLECTION_CHANGED", "reload")
        assertEquals(listOf("writer:${second.second}"), relationshipKeys(ok(call(path))))
    }

    /** 제품 JDBC는 유지하고 지정한 읽기만 latch로 멈춰 실제 요청과 독립 커밋을 겹친다. */
    private fun overlap(prefix: String, read: () -> JsonNode, change: () -> Unit): JsonNode {
        val entered = CountDownLatch(1)
        val released = CountDownLatch(1)
        val workers = Executors.newSingleThreadExecutor()
        check(
            ReadingJdbcObservation.beforeNextQuery.compareAndSet(
                null,
                prefix to {
                    entered.countDown()
                    check(released.await(8, TimeUnit.SECONDS)) { "Snapshot reader was not released" }
                },
            ),
        )
        val reading = workers.submit<JsonNode> { read() }
        try {
            assertTrue(entered.await(6, TimeUnit.SECONDS), "actual JDBC read did not reach synchronization point")
            assertFalse(reading.isDone)
            change()
            assertFalse(reading.isDone)
            released.countDown()
            return reading.get(10, TimeUnit.SECONDS)
        } finally {
            released.countDown()
            ReadingJdbcObservation.beforeNextQuery.set(null)
            workers.shutdownNow()
            assertTrue(workers.awaitTermination(12, TimeUnit.SECONDS))
        }
    }

    /** 최대 페이지에서도 같은 수의 일괄 JDBC query를 사용하고 끝 페이지를 안정적으로 읽는다. */
    @Test
    fun fMaximumStoryPageUsesBulkQueries() {
        val writer = member()
        val reader = member()
        story(writer.second)
        val path = "/v1/identities/writer/${writer.second}/stories?limit=100"
        ReadingJdbcObservation.queries.set(0)
        assertEquals(1, ok(call(path, reader.first))["total"].asInt())
        val single = ReadingJdbcObservation.queries.get()
        repeat(100) { story(writer.second) }
        ReadingJdbcObservation.queries.set(0)
        val response = call(path, reader.first)
        val maximum = ReadingJdbcObservation.queries.get()
        val first = ok(response)
        assertEquals(100, first["items"].size())
        assertEquals(101, first["total"].asInt())
        assertTrue(single > 0)
        assertEquals(single, maximum)
        val last = ok(call("$path&cursor=${first["nextCursor"].asText()}", reader.first))
        assertEquals(1, last["items"].size())
        assertTrue(last["nextCursor"].isNull)
        assertFalse(ids(first).contains(ids(last).single()))
        assertNotEquals(first["items"], last["items"])
        println("Public identity maximum page: one=$single maximum=$maximum bytes=${response.body().toByteArray(Charsets.UTF_8).size}")
    }

    /** 네 경로의 GET 본문을 거절하고 페이지 cursor가 다른 공개 문맥으로 넘어가지 않게 한다. */
    @Test
    fun gTransportAndCrossPageScope() {
        val owner = member()
        val id = owner.second
        sql.update("INSERT INTO app.publication(id,name) VALUES(?,'공개 Publication')", id)
        val paths = listOf("", "/stories", "/lists", "/relationships?direction=followers")
        for (suffix in paths) {
            val path = "/v1/identities/writer/$id$suffix"
            expect(call(path, input = "{}"), 400, "VALIDATION_FAILED")
        }
        story(id)
        story(id)
        val path = "/v1/identities/writer/$id/stories?limit=1"
        val page = ok(call(path, owner.first))
        val cursor = page["nextCursor"].asText()
        expect(call("$path&visibility=unlisted&cursor=$cursor", owner.first), 400, "INVALID_CURSOR")
        expect(call("/v1/identities/publication/$id/stories?limit=1&cursor=$cursor", owner.first), 400, "INVALID_CURSOR")
        expect(call("/v1/identities/writer/$id/lists?limit=1&cursor=$cursor", owner.first), 400, "INVALID_CURSOR")
        expect(call("/v1/identities/writer/${member().second}/stories?limit=1&cursor=$cursor", owner.first), 400, "INVALID_CURSOR")
    }

    /** 이미 발행된 합성 카드와 현재 revision을 같은 커밋으로 준비한다. */
    private fun story(author: UUID, publication: UUID? = null, kind: String = "reference", visibility: String = "public", publishedAt: String? = null): UUID {
        val id = UUID.randomUUID()
        val revision = UUID.randomUUID()
        val payload = if (kind == "written") {
            """{"schemaVersion":3,"version":0,"title":"합성 제목","body":"본문","blocks":["paragraph"],"marks":[],"images":[],"mentions":[]}"""
        } else {
            """{"blocks":[{"kind":"text","text":"본문","bold":false,"highlight":null}]}"""
        }
        val presentation = if (kind == "written") "{}" else """{"bodyCoverage":"captured","interactionLabels":{"claps":30,"roots":20,"evidenceRef":"synthetic"}}"""
        database.admin().use { connection ->
            connection.autoCommit = false
            connection.prepareStatement("INSERT INTO app.story(id,author_id,publication_id,current_revision_id,kind,visibility,published_at) VALUES(?,?,?,?,?,?,?::timestamptz)").use {
                it.setObject(1, id)
                it.setObject(2, author)
                it.setObject(3, publication)
                it.setObject(4, revision)
                it.setString(5, kind)
                it.setString(6, visibility)
                it.setString(7, publishedAt)
                it.executeUpdate()
            }
            connection.prepareStatement("INSERT INTO app.published_revision(id,story_id,kind,title,payload,presentation,content_hash,reading_minutes) VALUES(?,?,?,'합성 제목',?::jsonb,?::jsonb,decode(repeat('00',32),'hex'),2)").use {
                it.setObject(1, revision)
                it.setObject(2, id)
                it.setString(3, kind)
                it.setString(4, payload)
                it.setString(5, presentation)
                it.executeUpdate()
            }
            connection.commit()
        }
        return id
    }

    /** 고정 슬롯의 두 소유권 종류를 만들고 UUID 단독 매칭을 검출한다. */
    private fun pin(kind: String, owner: UUID, story: UUID, position: Int) {
        sql.update("INSERT INTO app.discovery_placement(id,context_kind,context_user_id,context_publication_id,slot,target_kind,story_id,position) VALUES(?,?,?,?,'pinned','story',?,?)", UUID.randomUUID(), kind, owner.takeIf { kind == "writer" }, owner.takeIf { kind == "publication" }, story, position)
    }

    /** 기존 global catalog의 종류별 순서를 준비한다. */
    private fun place(kind: String, id: UUID, position: Int) {
        sql.update("INSERT INTO app.discovery_placement(id,context_kind,slot,target_kind,${kind}_id,position) VALUES(?,'global','catalog',?,?,?)", UUID.randomUUID(), kind, id, position)
    }

    /** 실제 Block 명령을 사용해 현재 공개 조회와의 연결을 확인한다. */
    private fun block(actor: UUID, writer: UUID, blocked: Boolean, version: Int) {
        ok(call("/v1/me/blocks/$writer", actor, method = "PUT", input = """{"operationId":"${UUID.randomUUID()}","expectedVersion":$version,"blocked":$blocked}"""))
    }

    /** HTTP 카드 배열의 순서를 그대로 확인한다. */
    private fun ids(body: JsonNode): List<String> = body["items"].map { it["id"].asText() }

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
        if (input != null) request.header("Content-Type", "application/json")
        request.method(method, if (input == null) HttpRequest.BodyPublishers.noBody() else HttpRequest.BodyPublishers.ofString(input))
        val response = client.send(request.build(), HttpResponse.BodyHandlers.ofString())
        if (uri.path.startsWith("/v1/identities/")) observations.add(mapOf("path" to uri.path, "query" to uri.rawQuery, "status" to response.statusCode(), "response" to mapper.readTree(response.body())))
        return response
    }

    /** 성공 응답의 공통 캐시·요청 식별자와 민감정보 비노출을 검사한다. */
    private fun ok(response: HttpResponse<String>): JsonNode {
        assertEquals(200, response.statusCode(), response.body())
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
        val process = ProcessBuilder("node", "validation/public-identity-contract.cjs")
            .directory(File(System.getProperty("project.root"))).redirectErrorStream(true).start()
        try {
            process.outputStream.use { it.write(mapper.writeValueAsBytes(observations.toList())) }
            assertTrue(process.waitFor(20, TimeUnit.SECONDS), "public identity OpenAPI verifier timeout")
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

/** 제품 구성 전부를 로드하고 아키텍처 반례 전용 Controller만 스캔에서 제외한다. */
@SpringBootConfiguration
@EnableAutoConfiguration
@Import(ReadingJdbcObservation::class)
@ComponentScan("com.kostolany.server.account", "com.kostolany.server.assets", "com.kostolany.server.catalog", "com.kostolany.server.collections", "com.kostolany.server.community", "com.kostolany.server.content", "com.kostolany.server.discovery", "com.kostolany.server.library", "com.kostolany.server.membership", "com.kostolany.server.onboarding", "com.kostolany.server.reading", "com.kostolany.server.shared", "com.kostolany.server.sharing")
@ConfigurationPropertiesScan("com.kostolany.server")
class PublicIdentityTestApplication
