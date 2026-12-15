package com.kostolany.reading

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.databind.node.ObjectNode
import com.kostolany.foundation.IsolatedDatabase
import com.kostolany.server.analytics.application.MeasurementAdmission
import com.kostolany.server.analytics.application.MeasurementIntakePolicy
import com.kostolany.server.assets.application.LocalPhotoStorage
import com.kostolany.server.assets.application.PrivateAudioStorage
import com.kostolany.server.media.application.AudioWorker
import com.kostolany.server.membership.application.AppleHistoryTransactions
import com.kostolany.server.membership.application.AppleHistoryWorker
import com.kostolany.server.membership.application.MembershipProviderEventWorker
import com.kostolany.server.membership.application.MembershipReconciliationWorker
import com.kostolany.server.membership.application.MembershipRefreshWorker
import com.kostolany.server.membership.application.PurchaseVerificationWorker
import com.kostolany.server.membership.application.StoreScope
import com.kostolany.server.membership.application.StoreVerificationFailure
import com.kostolany.server.membership.application.SubscriptionRefreshTransactions
import com.kostolany.server.membership.infrastructure.ApplePurchaseVerifier
import com.kostolany.server.membership.infrastructure.ProviderEventRepository
import com.kostolany.server.membership.infrastructure.PurchaseWorkKey
import com.nimbusds.jose.JWSAlgorithm
import com.nimbusds.jose.JWSHeader
import com.nimbusds.jose.crypto.ECDSAVerifier
import com.nimbusds.jose.crypto.RSASSASigner
import com.nimbusds.jose.jwk.Curve
import com.nimbusds.jose.jwk.ECKey
import com.nimbusds.jose.jwk.JWKSet
import com.nimbusds.jose.jwk.gen.ECKeyGenerator
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator
import com.nimbusds.jwt.JWTClaimsSet
import com.nimbusds.jwt.SignedJWT
import com.sun.net.httpserver.HttpServer
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNotNull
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
import java.net.URLEncoder
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import java.util.Base64
import java.util.Date
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/** 제품 Controller와 application을 실제 HTTP·서명·전용 PostgreSQL에 연결한다. */
@Tag("integration")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ReadingApiIntegrationTest {
    private val measurementPath = "/v1/measurement-events"
    private val voicePath = "/v1/audio/voices"
    private val audioPath = "/v1/me/audio-preparations"
    private val appleEvents = "/v1/provider-events/apple/subscriptions"
    private val googleEvents = "/v1/provider-events/google/subscriptions"
    private val pushAudience = "https://events.example.test/google"
    private val pushAccount = "test-push@example.test"
    private val pushSubscription = "projects/test/subscriptions/test-push"
    private val reconcilePath = "/v1/me/membership-reconciliations"

    /** 실제 구매 HTTP와 서명 검증으로 만든 구독을 주기 재검증의 원본으로 사용한다. */
    private data class RefreshFixture(val owner: Pair<UUID, UUID>, val offer: UUID, val operation: UUID, val subscription: UUID, val provider: String, val key: String, val order: String, val buyer: String, val now: Instant, val signed: String)

    /** 선행 합성 예약은 격리하고 새로운 구독만 이번 worker 후보로 만든다. */
    private fun refreshFixture(provider: String = "apple", owner: Pair<UUID, UUID> = member()): RefreshFixture {
        sql.update("UPDATE app.subscription SET refresh_next_at=NULL,refresh_error_code='TEST_PAUSED'")
        sql.update("UPDATE app.apple_history_scan SET next_attempt_at=NULL")
        val offer = offerFixture(provider, if (provider == "apple") "synthetic.app" else "synthetic.google", "member", "monthly")
        val operation = UUID.randomUUID()
        val version = sql.queryForList("SELECT entitlement_version FROM app.membership_account WHERE user_id=?", Long::class.java, owner.second).singleOrNull() ?: 0
        val prepared = purchaseBody(purchaseCall(owner.first, purchaseInput(offer, operation, version = version)), 201)
        val buyer = prepared["binding"][if (provider == "apple") "appAccountToken" else "obfuscatedAccountId"].asText()
        val key = UUID.randomUUID().toString()
        val order = UUID.randomUUID().toString()
        val now = Instant.now().truncatedTo(ChronoUnit.MILLIS)
        val signed = if (provider == "apple") storeFixture.apple(key, order, "synthetic.$offer", UUID.fromString(buyer), now) else key
        if (provider == "apple") storeFixture.appleStatus(key, signed) else storeFixture.google(key, buyer, "synthetic.$offer", order, now, acknowledged = true)
        purchaseBody(submitProof(owner.first, operation, provider, signed), 202)
        assertTrue(purchaseWorker().verifyOnce())
        assertEquals("confirmed", body(call(owner.first, "$purchasePath/$operation"))["state"].asText())
        val subscription = sql.queryForObject("SELECT subscription_id FROM app.purchase_operation WHERE id=?", UUID::class.java, operation)!!
        return RefreshFixture(owner, offer, operation, subscription, provider, key, order, buyer, now, signed)
    }

    /** 시각 이동은 전용 DB 예약에만 적용하고 자격과 작업 세대를 변경하지 않는다. */
    private fun dueRefresh(f: RefreshFixture) {
        sql.update("UPDATE app.subscription SET refresh_next_at=clock_timestamp()-interval '1 second' WHERE id=?", f.subscription)
    }

    /** 테스트 종료 뒤 다른 시나리오가 이 공급자 예약을 소비하지 못하게 한다. */
    private fun finishRefresh(f: RefreshFixture) {
        silencePurchaseWork(f.owner.second, f.offer)
        sql.update("UPDATE app.subscription SET refresh_next_at=NULL,refresh_error_code='TEST_PAUSED' WHERE user_id=?", f.owner.second)
        sql.update("UPDATE app.apple_history_scan SET next_attempt_at=NULL WHERE user_id=? OR kind='notifications'", f.owner.second)
    }

    /** 제품의 실제 Spring 프록시를 통해 주기 작업을 실행한다. */
    private fun refreshWorker() = context.getBean(MembershipRefreshWorker::class.java)

    /** 원래 검증 구독의 현재 효력과 원본 거래를 함께 관측한다. */
    private fun refreshRow(f: RefreshFixture) = sql.queryForMap("SELECT normalized_state,version,refresh_next_at,refresh_attempts,refresh_first_failed_at,refresh_error_code,query_unavailable_at FROM app.subscription WHERE id=?", f.subscription)

    /** 주기 작업은 동일 관측을 재적용해도 거래·자격을 늘리지 않고 미수신 갱신은 반영한다. */
    @Test
    fun membershipRefreshReusesLedgerAndRecoversMissingRenewal() {
        val f = refreshFixture()
        try {
            val initial = body(call(f.owner.first, "/v1/me/membership"))
            val reads = ReadingJdbcObservation.queries.get()
            val writes = ReadingJdbcObservation.updates.get()
            val calls = storeFixture.requests.get()
            assertTrue(refreshWorker().verifyOnce())
            println("R01 refresh reads=${ReadingJdbcObservation.queries.get() - reads} writes=${ReadingJdbcObservation.updates.get() - writes} providerCalls=${storeFixture.requests.get() - calls}")
            assertEquals(1, storeFixture.requests.get() - calls)
            assertEquals(initial["entitlementVersion"], body(call(f.owner.first, "/v1/me/membership"))["entitlementVersion"])
            assertEquals(1, count("app.verified_transaction", "user_id", f.owner.second))
            assertFalse(refreshWorker().verifyOnce())
            val renewal = storeFixture.apple(f.key, UUID.randomUUID().toString(), "synthetic.${f.offer}", UUID.fromString(f.buyer), f.now.plusMillis(2), signedOffset = 2)
            storeFixture.appleStatus(f.key, renewal)
            dueRefresh(f)
            assertTrue(refreshWorker().verifyOnce())
            val result = body(call(f.owner.first, "/v1/me/membership"))
            assertEquals(initial["entitlementVersion"].asLong() + 1, result["entitlementVersion"].asLong())
            assertEquals("member", result["tier"].asText())
            assertEquals(2, count("app.verified_transaction", "user_id", f.owner.second))
            val expires = sql.queryForObject("SELECT refresh_next_at-verified_at FROM app.subscription WHERE id=?", String::class.java, f.subscription)
            assertEquals("00:15:00", expires)
            assertEquals(1, count("app.purchase_operation", "user_id", f.owner.second))
        } finally {
            finishRefresh(f)
        }
    }

    /** 일시 장애와 제한은 기존 효력을 보존하고 조회 종료만 자동 재시도를 멈춘다. */
    @Test
    fun membershipRefreshClassifiesFailuresAndPreservesVerifiedAccess() {
        val f = refreshFixture("google")
        try {
            storeFixture.googleFailure(f.key, 429, "120")
            assertTrue(refreshWorker().verifyOnce())
            val first = refreshRow(f)
            assertEquals(1, first["refresh_attempts"])
            assertTrue((first["refresh_next_at"] as java.sql.Timestamp).toInstant() > Instant.now().plusSeconds(110))
            val membership = body(call(f.owner.first, "/v1/me/membership"))
            assertEquals("member", membership["tier"].asText())
            assertEquals("error", membership["refreshStatus"].asText())
            storeFixture.googleFailure(f.key, 503)
            dueRefresh(f)
            assertTrue(refreshWorker().verifyOnce())
            assertEquals(first["refresh_first_failed_at"], refreshRow(f)["refresh_first_failed_at"])
            assertEquals(2, refreshRow(f)["refresh_attempts"])
            storeFixture.google(f.key, f.buyer, "synthetic.${f.offer}", f.order, f.now, acknowledged = true)
            dueRefresh(f)
            assertTrue(refreshWorker().verifyOnce())
            assertEquals(0, refreshRow(f)["refresh_attempts"])
            assertEquals(null, refreshRow(f)["refresh_first_failed_at"])
            storeFixture.googleFailure(f.key, 410, reason = "subscriptionNoLongerAvailable")
            dueRefresh(f)
            assertTrue(refreshWorker().verifyOnce())
            assertNotNull(refreshRow(f)["query_unavailable_at"])
            assertEquals(null, refreshRow(f)["refresh_next_at"])
            val calls = storeFixture.requests.get()
            assertFalse(refreshWorker().verifyOnce())
            assertEquals(calls, storeFixture.requests.get())
            assertEquals(0, storeFixture.acknowledgements(f.key))
        } finally {
            finishRefresh(f)
        }
    }

    /** 동일 구독의 복원이 현재 상태를 확인하면 이전 주기 실패 표시만 해소한다. */
    @Test
    fun membershipRefreshRestorationClearsResolvedFailure() {
        val f = refreshFixture("google")
        val restoration = UUID.randomUUID()
        try {
            storeFixture.googleFailure(f.key, 503)
            assertTrue(refreshWorker().verifyOnce())
            assertEquals("error", body(call(f.owner.first, "/v1/me/membership"))["refreshStatus"].asText())
            storeFixture.google(f.key, f.buyer, "synthetic.${f.offer}", f.order, f.now, acknowledged = true)
            assertEquals(202, call(f.owner.first, "/v1/me/membership-reconciliations", reconcileInput(restoration, "android", listOf(f.key))).statusCode())
            assertTrue(reconcileWorker().verifyOnce())
            val restored = body(call(f.owner.first, "/v1/me/membership-reconciliations/$restoration"))
            assertEquals("complete", restored["state"].asText())
            val membership = body(call(f.owner.first, "/v1/me/membership"))
            assertEquals("member", membership["tier"].asText())
            assertEquals("idle", membership["refreshStatus"].asText())
            assertEquals(0, refreshRow(f)["refresh_attempts"])
            assertEquals(null, refreshRow(f)["refresh_first_failed_at"])
            assertEquals(1, count("app.verified_transaction", "user_id", f.owner.second))
            assertEquals(0, storeFixture.acknowledgements(f.key))
        } finally {
            silenceReconciliation(restoration)
            finishRefresh(f)
        }
    }

    /** 두 worker의 최초 경쟁은 실제 계정 행 대기 뒤 한 임대와 한 HTTP만 만든다. */
    @Test
    fun membershipRefreshClaimsOnceUnderPostgresContention() {
        val f = refreshFixture()
        val workers = Executors.newFixedThreadPool(2)
        val calls = storeFixture.requests.get()
        try {
            db.admin().use { blocker ->
                blocker.autoCommit = false
                val pid = lockPurchaseFixture(blocker, "app.app_user", f.owner.second)
                val barrier = java.util.concurrent.CyclicBarrier(2)
                val jobs = (1..2).map {
                    workers.submit<Boolean> {
                        barrier.await(10, TimeUnit.SECONDS)
                        refreshWorker().verifyOnce()
                    }
                }
                awaitPurchaseBlock(pid)
                blocker.commit()
                val outcomes = jobs.map { it.get(20, TimeUnit.SECONDS) }
                assertEquals(1, outcomes.count { it })
            }
            assertEquals(1, storeFixture.requests.get() - calls)
            assertEquals(1, count("app.verified_transaction", "user_id", f.owner.second))
        } finally {
            workers.shutdownNow()
            assertTrue(workers.awaitTermination(10, TimeUnit.SECONDS))
            finishRefresh(f)
        }
    }

    /** 외부 호출 중 DB 거래는 닫혀 있고 새 검증 세대가 이전 응답의 반영을 막는다. */
    @Test
    fun membershipRefreshDiscardsLateGenerationWithoutHoldingDatabase() {
        val f = refreshFixture("google")
        val entered = java.util.concurrent.CountDownLatch(1)
        val release = java.util.concurrent.CountDownLatch(1)
        val worker = Executors.newSingleThreadExecutor()
        try {
            storeFixture.google(f.key, f.buyer, "synthetic.${f.offer}", UUID.randomUUID().toString(), f.now, acknowledged = true, before = {
                entered.countDown()
                check(release.await(15, TimeUnit.SECONDS))
            })
            val job = worker.submit<Boolean> { refreshWorker().verifyOnce() }
            assertTrue(entered.await(10, TimeUnit.SECONDS))
            assertEquals(0, sql.queryForObject("SELECT count(*) FROM pg_stat_activity WHERE usename='foundation_runtime' AND state='idle in transaction'", Int::class.java))
            db.admin().use { connection ->
                connection.autoCommit = false
                connection.createStatement().use { it.execute("SET LOCAL lock_timeout='1s'") }
                lockPurchaseFixture(connection, "app.app_user", f.owner.second)
                connection.prepareStatement("UPDATE app.membership_account SET requested_generation=requested_generation+1 WHERE user_id=?").use {
                    it.setObject(1, f.owner.second)
                    assertEquals(1, it.executeUpdate())
                }
                connection.commit()
            }
            release.countDown()
            assertTrue(job.get(20, TimeUnit.SECONDS))
            assertEquals(1, count("app.verified_transaction", "user_id", f.owner.second))
            assertTrue(refreshWorker().verifyOnce())
            assertEquals(2, count("app.verified_transaction", "user_id", f.owner.second))
        } finally {
            release.countDown()
            worker.shutdownNow()
            assertTrue(worker.awaitTermination(10, TimeUnit.SECONDS))
            finishRefresh(f)
        }
    }

    /** commit 실패는 거래·항목·자격을 함께 롤백하고 동일 현재 조회로 복구한다. */
    @Test
    fun membershipRefreshRecoversAfterCommitFailure() {
        val f = refreshFixture()
        val next = UUID.randomUUID().toString()
        try {
            storeFixture.appleStatus(f.key, storeFixture.apple(f.key, next, "synthetic.${f.offer}", UUID.fromString(f.buyer), f.now, signedOffset = 1))
            admin("CREATE FUNCTION foundation_fixture.reject_refresh_commit() RETURNS trigger LANGUAGE plpgsql AS $$ BEGIN IF NEW.provider_transaction_id='$next' THEN RAISE EXCEPTION 'isolated refresh commit failure'; END IF; RETURN NEW; END $$")
            admin("CREATE CONSTRAINT TRIGGER reject_refresh_commit AFTER INSERT ON app.verified_transaction DEFERRABLE INITIALLY DEFERRED FOR EACH ROW EXECUTE FUNCTION foundation_fixture.reject_refresh_commit()")
            try {
                assertTrue(refreshWorker().verifyOnce())
                assertEquals("DB_APPLY_RETRY", refreshRow(f)["refresh_error_code"])
                assertEquals(1, count("app.verified_transaction", "user_id", f.owner.second))
                assertEquals(1L, refreshRow(f)["version"])
            } finally {
                admin("DROP TRIGGER reject_refresh_commit ON app.verified_transaction; DROP FUNCTION foundation_fixture.reject_refresh_commit()")
            }
            dueRefresh(f)
            assertTrue(refreshWorker().verifyOnce())
            assertEquals(2, count("app.verified_transaction", "user_id", f.owner.second))
        } finally {
            finishRefresh(f)
        }
    }

    /** 버전 상한과 장기 실패 후보를 지나 다른 계정도 처리하며 경보 근거를 보존한다. */
    @Test
    fun membershipRefreshDoesNotStarveBehindExhaustedAccount() {
        val blocked = refreshFixture()
        val healthy = refreshFixture("google")
        try {
            sql.update("UPDATE app.membership_account SET entitlement_version=9007199254740991 WHERE user_id=?", blocked.owner.second)
            dueRefresh(blocked)
            sql.update("UPDATE app.subscription SET refresh_next_at=clock_timestamp()-interval '1 day' WHERE id=?", blocked.subscription)
            assertTrue(refreshWorker().verifyOnce())
            assertEquals("VERSION_EXHAUSTED", refreshRow(blocked)["refresh_error_code"])
            assertEquals(null, refreshRow(blocked)["refresh_next_at"])
            assertNotNull(refreshRow(healthy)["refresh_next_at"])
            sql.update("UPDATE app.subscription SET refresh_attempts=9,refresh_first_failed_at=clock_timestamp()-interval '2 hours' WHERE id=?", healthy.subscription)
            storeFixture.googleFailure(healthy.key, 503)
            dueRefresh(healthy)
            assertTrue(refreshWorker().verifyOnce())
            assertEquals(10, refreshRow(healthy)["refresh_attempts"])
            assertEquals("active", refreshRow(healthy)["normalized_state"])
            assertTrue((refreshRow(healthy)["refresh_next_at"] as java.sql.Timestamp).toInstant() > Instant.now().plusSeconds(890))
        } finally {
            finishRefresh(blocked)
            finishRefresh(healthy)
        }
    }

    /** 이력 페이지 대역은 실제 URL과 고정 필터를 확인한 뒤 서명된 합성 원본만 돌려준다. */
    private fun transactionPage(f: RefreshFixture, proofs: List<String>, revision: String, more: Boolean = false, entered: (() -> Unit)? = null) {
        storeFixture.appleRoute("/inApps/v2/history/${f.key}") { exchange ->
            check(exchange.requestMethod == "GET")
            check(exchange.requestURI.rawQuery.contains("productType=AUTO_RENEWABLE&inAppOwnershipType=PURCHASED&sort=ASCENDING"))
            entered?.invoke()
            storeFixture.reply(exchange, 200, mapOf("bundleId" to "synthetic.app", "environment" to "Production", "appAppleId" to 4321L, "hasMore" to more, "revision" to revision, "signedTransactions" to proofs))
        }
    }

    /** 본인 구독 이력만 초기화하여 통지 페이지와 독립적으로 시험한다. */
    private fun historyFor(f: RefreshFixture): UUID {
        context.getBean(AppleHistoryTransactions::class.java).seedSubscription(PurchaseWorkKey(f.owner.second, f.subscription), StoreScope("apple", "production", "synthetic.app"))
        return sql.queryForObject("SELECT id FROM app.apple_history_scan WHERE subscription_id=?", UUID::class.java, f.subscription)!!
    }

    /** 제품 이력 worker는 같은 암호문과 checkpoint를 재시작에 사용한다. */
    private fun historyWorker() = context.getBean(AppleHistoryWorker::class.java)

    /** 중단된 거래 페이지를 같은 revision으로 재개하고 과거 관측은 현재 자격을 되돌리지 않는다. */
    @Test
    fun membershipRefreshHistoryResumesPagesAndPreservesCurrentState() {
        val f = refreshFixture()
        try {
            val id = historyFor(f)
            val before = refreshRow(f)
            val old = storeFixture.apple(f.key, UUID.randomUUID().toString(), "synthetic.${f.offer}", UUID.fromString(f.buyer), f.now.minusSeconds(200))
            transactionPage(f, listOf(old), "page-one", true)
            assertTrue(historyWorker().verifyOnce())
            assertEquals(2, count("app.verified_transaction", "user_id", f.owner.second))
            assertEquals(before["version"], refreshRow(f)["version"])
            assertEquals(before["normalized_state"], refreshRow(f)["normalized_state"])
            val encrypted = sql.queryForObject("SELECT cursor_ciphertext FROM app.apple_history_scan WHERE id=?", ByteArray::class.java, id)!!
            assertFalse(encrypted.contentEquals("page-one".toByteArray()))
            storeFixture.appleRoute("/inApps/v2/history/${f.key}") { exchange ->
                check(exchange.requestURI.rawQuery.endsWith("revision=page-one"))
                storeFixture.reply(exchange, 503, emptyMap<String, String>())
            }
            assertTrue(historyWorker().verifyOnce())
            assertEquals(null, sql.queryForObject("SELECT completed_through FROM app.apple_history_scan WHERE id=?", java.sql.Timestamp::class.java, id))
            assertTrue(encrypted.contentEquals(sql.queryForObject("SELECT cursor_ciphertext FROM app.apple_history_scan WHERE id=?", ByteArray::class.java, id)!!))
            val last = storeFixture.apple(f.key, UUID.randomUUID().toString(), "synthetic.${f.offer}", UUID.fromString(f.buyer), f.now.minusSeconds(100))
            transactionPage(f, listOf(old, last), "page-two")
            sql.update("UPDATE app.apple_history_scan SET next_attempt_at=clock_timestamp() WHERE id=?", id)
            assertTrue(historyWorker().verifyOnce())
            assertEquals(3, count("app.verified_transaction", "user_id", f.owner.second))
            assertNotNull(sql.queryForObject("SELECT completed_through FROM app.apple_history_scan WHERE id=?", java.sql.Timestamp::class.java, id))
            assertEquals(before["version"], refreshRow(f)["version"])
            assertEquals("member", body(call(f.owner.first, "/v1/me/membership"))["tier"].asText())
            assertFalse(historyWorker().verifyOnce())
        } finally {
            finishRefresh(f)
        }
    }

    /** 누락 통지의 접수 커밋 뒤 checkpoint 실패는 중복 inbox를 만들지 않고 복구한다. */
    @Test
    fun membershipRefreshNotificationHistoryRecoversPageCommitLoss() {
        val f = refreshFixture()
        val eventId = UUID.randomUUID()
        try {
            val scope = StoreScope("apple", "production", "synthetic.app")
            context.getBean(AppleHistoryTransactions::class.java).seed(scope, f.now.minusSeconds(300))
            val id = sql.queryForObject("SELECT id FROM app.apple_history_scan WHERE kind='notifications'", UUID::class.java)!!
            sql.update("UPDATE app.apple_history_scan SET next_attempt_at=clock_timestamp() WHERE id=?", id)
            sql.update("UPDATE app.apple_history_scan SET window_start=?,window_end=?,completed_through=NULL,cursor_ciphertext=NULL WHERE id=?", java.sql.Timestamp.from(f.now.minusSeconds(300)), java.sql.Timestamp.from(f.now), id)
            val requestBody = java.util.concurrent.atomic.AtomicReference<String>()
            val notice = storeFixture.appleNotification(eventId, "DID_RENEW", f.signed)
            storeFixture.appleRoute("/inApps/v1/notifications/history") { exchange ->
                check(exchange.requestMethod == "POST")
                val actual = exchange.requestBody.readAllBytes().decodeToString()
                if (!requestBody.compareAndSet(null, actual)) check(actual == requestBody.get())
                storeFixture.reply(exchange, 200, mapOf("hasMore" to false, "notificationHistory" to listOf(mapOf("signedPayload" to notice))))
            }
            admin("CREATE FUNCTION foundation_fixture.reject_history_commit() RETURNS trigger LANGUAGE plpgsql AS $$ BEGIN IF NEW.id='$id' AND NEW.completed_through IS NOT NULL THEN RAISE EXCEPTION 'isolated history commit failure'; END IF; RETURN NEW; END $$")
            admin("CREATE CONSTRAINT TRIGGER reject_history_commit AFTER UPDATE ON app.apple_history_scan DEFERRABLE INITIALLY DEFERRED FOR EACH ROW EXECUTE FUNCTION foundation_fixture.reject_history_commit()")
            try {
                assertTrue(historyWorker().verifyOnce())
                assertEquals(1, sql.queryForObject("SELECT count(*) FROM app.provider_event WHERE provider_event_id=?", Int::class.java, eventId.toString()))
                assertEquals(null, sql.queryForObject("SELECT completed_through FROM app.apple_history_scan WHERE id=?", java.sql.Timestamp::class.java, id))
            } finally {
                admin("DROP TRIGGER reject_history_commit ON app.apple_history_scan; DROP FUNCTION foundation_fixture.reject_history_commit()")
            }
            sql.update("UPDATE app.apple_history_scan SET next_attempt_at=clock_timestamp() WHERE id=?", id)
            assertTrue(historyWorker().verifyOnce())
            assertEquals(1, sql.queryForObject("SELECT count(*) FROM app.provider_event WHERE provider_event_id=?", Int::class.java, eventId.toString()))
            assertNotNull(sql.queryForObject("SELECT completed_through FROM app.apple_history_scan WHERE id=?", java.sql.Timestamp::class.java, id))
            assertTrue(context.getBean(MembershipProviderEventWorker::class.java).verifyOnce())
            assertEquals("applied", inboxRow(eventId.toString())["state"])
        } finally {
            sql.update("UPDATE app.provider_event SET next_attempt_at=NULL WHERE provider_event_id=?", eventId.toString())
            finishRefresh(f)
        }
    }

    /** 서명·환경·페이지 형식·소유 모순은 기존 거래와 계정을 변경하지 못한다. */
    @Test
    fun membershipRefreshHistoryRejectsUntrustedPagesAndForeignOwner() {
        val f = refreshFixture()
        try {
            val id = historyFor(f)
            transactionPage(f, listOf(storeFixture.apple(f.key, UUID.randomUUID().toString(), "synthetic.${f.offer}", UUID.fromString(f.buyer), f.now, untrusted = true)), "bad")
            assertTrue(historyWorker().verifyOnce())
            assertEquals(1, count("app.verified_transaction", "user_id", f.owner.second))
            assertEquals(1L, sql.queryForObject("SELECT version FROM app.apple_history_scan WHERE id=?", Long::class.java, id))
            transactionPage(f, listOf(storeFixture.apple(f.key, UUID.randomUUID().toString(), "synthetic.${f.offer}", UUID.randomUUID(), f.now)), "foreign")
            sql.update("UPDATE app.apple_history_scan SET next_attempt_at=clock_timestamp() WHERE id=?", id)
            assertTrue(historyWorker().verifyOnce())
            assertEquals("PURCHASE_ACCOUNT_MISMATCH", sql.queryForObject("SELECT last_error_code FROM app.apple_history_scan WHERE id=?", String::class.java, id))
            assertEquals(null, sql.queryForObject("SELECT next_attempt_at FROM app.apple_history_scan WHERE id=?", java.sql.Timestamp::class.java, id))
            assertEquals(1, count("app.verified_transaction", "user_id", f.owner.second))
        } finally {
            finishRefresh(f)
        }
    }

    /** 본인 거래 페이지도 임대 교체 후 도착하면 거래와 checkpoint를 확정하지 않는다. */
    @Test
    fun membershipRefreshHistoryFencesReplacedLease() {
        val f = refreshFixture()
        val entered = java.util.concurrent.CountDownLatch(1)
        val release = java.util.concurrent.CountDownLatch(1)
        val worker = Executors.newSingleThreadExecutor()
        try {
            val id = historyFor(f)
            transactionPage(f, listOf(storeFixture.apple(f.key, UUID.randomUUID().toString(), "synthetic.${f.offer}", UUID.fromString(f.buyer), f.now.minusSeconds(10))), "late", entered = {
                entered.countDown()
                check(release.await(15, TimeUnit.SECONDS))
            })
            val result = worker.submit<Boolean> { historyWorker().verifyOnce() }
            assertTrue(entered.await(10, TimeUnit.SECONDS))
            sql.update("UPDATE app.membership_account SET lease_token=gen_random_uuid() WHERE user_id=?", f.owner.second)
            release.countDown()
            assertTrue(result.get(20, TimeUnit.SECONDS))
            assertEquals(1, count("app.verified_transaction", "user_id", f.owner.second))
            assertEquals(1L, sql.queryForObject("SELECT version FROM app.apple_history_scan WHERE id=?", Long::class.java, id))
            sql.update("UPDATE app.membership_account SET lease_token=NULL,lease_until=NULL,claimed_generation=NULL WHERE user_id=?", f.owner.second)
            sql.update("UPDATE app.apple_history_scan SET lease_until=clock_timestamp()-interval '1 second',next_attempt_at=clock_timestamp() WHERE id=?", id)
            assertTrue(historyWorker().verifyOnce())
            assertEquals(2, count("app.verified_transaction", "user_id", f.owner.second))
        } finally {
            release.countDown()
            worker.shutdownNow()
            assertTrue(worker.awaitTermination(10, TimeUnit.SECONDS))
            finishRefresh(f)
        }
    }

    /** 같은 계정의 두 스토어 중 한쪽 장애나 종료가 다른 쪽의 검증 구간을 없애지 않는다. */
    @Test
    fun membershipRefreshPreservesOtherStoreAndWarnsWithoutRepeatingAcknowledgement() {
        val f = refreshFixture()
        val offer = offerFixture("google", "synthetic.google", "friend", "monthly")
        val restoration = UUID.randomUUID()
        val key = UUID.randomUUID().toString()
        try {
            val buyer = sql.queryForObject("SELECT google_account_id FROM app.membership_account WHERE user_id=?", String::class.java, f.owner.second)!!
            storeFixture.google(key, buyer, "synthetic.$offer", UUID.randomUUID().toString(), f.now, acknowledged = true)
            assertEquals(202, call(f.owner.first, "/v1/me/membership-reconciliations", reconcileInput(restoration, "android", listOf(key))).statusCode())
            repeat(4) { reconcileWorker().verifyOnce() }
            assertEquals("friend", body(call(f.owner.first, "/v1/me/membership"))["tier"].asText())
            val googleId = sql.queryForObject("SELECT id FROM app.subscription WHERE user_id=? AND provider='google'", UUID::class.java, f.owner.second)!!
            storeFixture.googleFailure(key, 503)
            sql.update("UPDATE app.subscription SET refresh_next_at=clock_timestamp()-interval '1 day' WHERE id=?", googleId)
            assertTrue(refreshWorker().verifyOnce())
            val revoked = storeFixture.apple(f.key, f.order, "synthetic.${f.offer}", UUID.fromString(f.buyer), f.now, signedOffset = 1, revoked = f.now)
            storeFixture.appleStatus(f.key, revoked, status = 5)
            dueRefresh(f)
            assertTrue(refreshWorker().verifyOnce())
            val membership = body(call(f.owner.first, "/v1/me/membership"))
            assertEquals("friend", membership["tier"].asText())
            assertEquals("error", membership["refreshStatus"].asText())
            assertEquals(0, storeFixture.acknowledgements(key))
            assertEquals("confirmed", body(call(f.owner.first, "$purchasePath/${f.operation}"))["state"].asText())
        } finally {
            silenceReconciliation(restoration)
            sql.update("UPDATE app.product_offer SET sale_enabled=false WHERE id=?", offer)
            finishRefresh(f)
        }
    }

    /** 공급자가 보낸 응답을 잃으면 유효 구간을 보존하고 재조회만 다시 수행한다. */
    @Test
    fun membershipRefreshRecoversTransportLossAndRespectsExpiryBoundary() {
        val f = refreshFixture("google")
        try {
            storeFixture.googleRoute(f.key) { it.close() }
            assertTrue(refreshWorker().verifyOnce())
            assertEquals(1, refreshRow(f)["refresh_attempts"])
            assertEquals("active", refreshRow(f)["normalized_state"])
            val boundary = Instant.now().plusSeconds(150).truncatedTo(ChronoUnit.MILLIS)
            storeFixture.google(f.key, f.buyer, "synthetic.${f.offer}", f.order, f.now, acknowledged = true, expires = boundary)
            dueRefresh(f)
            assertTrue(refreshWorker().verifyOnce())
            assertEquals(boundary.minusSeconds(60), (refreshRow(f)["refresh_next_at"] as java.sql.Timestamp).toInstant())
            val worker = context.getBean(SubscriptionRefreshTransactions::class.java)
            dueRefresh(f)
            val first = worker.claim(PurchaseWorkKey(f.owner.second, f.subscription))!!
            sql.update("UPDATE app.membership_account SET lease_until=clock_timestamp()-interval '1 second' WHERE user_id=?", f.owner.second)
            dueRefresh(f)
            val replacement = worker.claim(PurchaseWorkKey(f.owner.second, f.subscription))!!
            worker.failed(first, StoreVerificationFailure("LATE_FAILURE"))
            assertEquals(replacement.lease.token, sql.queryForObject("SELECT lease_token FROM app.membership_account WHERE user_id=?", UUID::class.java, f.owner.second))
            worker.failed(replacement, StoreVerificationFailure("PROVIDER_UNAVAILABLE"))
            assertEquals("PROVIDER_UNAVAILABLE", refreshRow(f)["refresh_error_code"])
        } finally {
            finishRefresh(f)
        }
    }

    /** 통지의 두 페이지는 동일 구간을 유지하고 마지막 페이지에서만 완료 경계를 이동한다. */
    @Test
    fun membershipRefreshNotificationHistoryKeepsFixedWindowAndRejectsInvalidCursor() {
        val f = refreshFixture()
        try {
            val tx = context.getBean(AppleHistoryTransactions::class.java)
            tx.seed(StoreScope("apple", "production", "synthetic.app"), f.now.minusSeconds(300))
            val id = sql.queryForObject("SELECT id FROM app.apple_history_scan WHERE kind='notifications'", UUID::class.java)!!
            sql.update("UPDATE app.apple_history_scan SET window_start=?,window_end=?,completed_through=NULL,cursor_ciphertext=NULL,next_attempt_at=clock_timestamp() WHERE id=?", java.sql.Timestamp.from(f.now.minusSeconds(300)), java.sql.Timestamp.from(f.now), id)
            val fixed = java.util.concurrent.atomic.AtomicReference<String>()
            val firstId = UUID.randomUUID()
            val secondId = UUID.randomUUID()
            storeFixture.appleRoute("/inApps/v1/notifications/history") { exchange ->
                val request = exchange.requestBody.readAllBytes().decodeToString()
                if (!fixed.compareAndSet(null, request)) check(fixed.get() == request)
                val second = exchange.requestURI.rawQuery == "paginationToken=next-page"
                storeFixture.reply(exchange, 200, mapOf("hasMore" to !second, "paginationToken" to "next-page".takeUnless { second }, "notificationHistory" to listOf(mapOf("signedPayload" to storeFixture.appleNotification(if (second) secondId else firstId, "TEST")))))
            }
            assertTrue(historyWorker().verifyOnce())
            assertEquals(null, sql.queryForObject("SELECT completed_through FROM app.apple_history_scan WHERE id=?", java.sql.Timestamp::class.java, id))
            assertTrue(historyWorker().verifyOnce())
            assertEquals(2, sql.queryForObject("SELECT count(*) FROM app.provider_event WHERE provider_event_id IN (?,?)", Int::class.java, firstId.toString(), secondId.toString()))
            assertEquals(f.now, sql.queryForObject("SELECT completed_through FROM app.apple_history_scan WHERE id=?", java.sql.Timestamp::class.java, id)!!.toInstant())
            val verifier = context.getBean(ApplePurchaseVerifier::class.java)
            storeFixture.appleRoute("/inApps/v1/notifications/history") { exchange -> storeFixture.reply(exchange, 200, mapOf("hasMore" to false, "paginationToken" to 7, "notificationHistory" to emptyList<String>())) }
            val failure = org.junit.jupiter.api.Assertions.assertThrows(StoreVerificationFailure::class.java) { verifier.notificationHistory(StoreScope("apple", "production", "synthetic.app"), f.now.minusSeconds(100), f.now, null) }
            assertEquals("PROVIDER_RESPONSE_INVALID", failure.code)
        } finally {
            finishRefresh(f)
        }
    }

    /** 대표 미래 예약 사이의 due 조회와 초기 후보 비용을 실제 실행 계획으로 남긴다. */
    @Test
    fun membershipRefreshMeasuresDueQueriesWithRepresentativeData() {
        val f = refreshFixture()
        try {
            sql.update(
                """INSERT INTO app.subscription(id,user_id,provider,environment,app_identifier,provider_key_digest,provider_key_ciphertext,provider_state,normalized_state,snapshot_digest,verified_at,refresh_next_at)
                SELECT gen_random_uuid(),user_id,provider,environment,app_identifier,decode(md5(n::text)||md5(n::text),'hex'),provider_key_ciphertext,provider_state,normalized_state,snapshot_digest,verified_at,clock_timestamp()+interval '1 day'
                FROM app.subscription CROSS JOIN generate_series(1,2000) n WHERE id=?""",
                f.subscription,
            )
            sql.update("INSERT INTO app.apple_history_scan(id,app_identifier,environment,kind,subscription_id,user_id,next_attempt_at) SELECT gen_random_uuid(),app_identifier,environment,'transactions',id,user_id,clock_timestamp()+interval '1 day' FROM app.subscription WHERE user_id=? ON CONFLICT DO NOTHING", f.owner.second)
            val historyId = sql.queryForObject("SELECT id FROM app.apple_history_scan WHERE subscription_id=?", UUID::class.java, f.subscription)!!
            sql.update("UPDATE app.apple_history_scan SET next_attempt_at=clock_timestamp() WHERE id=?", historyId)
            admin("ANALYZE app.subscription; ANALYZE app.membership_account; ANALYZE app.apple_history_scan")
            val captured = mutableListOf<Pair<String, Array<*>>>()
            ReadingJdbcObservation.afterSuccessfulQuery.set { statement, args ->
                if ((statement.contains("SELECT s.user_id,s.id FROM app.subscription") || statement.contains("SELECT h.id FROM app.apple_history_scan")) && !statement.startsWith("EXPLAIN")) captured.add(statement to (args.last() as Array<*>))
            }
            try {
                context.getBean(com.kostolany.server.membership.infrastructure.MembershipRefreshRepository::class.java).due()
                context.getBean(com.kostolany.server.membership.infrastructure.AppleHistoryRepository::class.java).due(StoreScope("apple", "production", "synthetic.app"))
            } finally {
                ReadingJdbcObservation.afterSuccessfulQuery.set(null)
            }
            assertEquals(2, captured.size)
            val plans = captured.map { (query, args) -> sql.queryForObject("EXPLAIN (ANALYZE,BUFFERS,FORMAT JSON) $query", String::class.java, *args)!! }
            val directory = java.nio.file.Path.of(System.getProperty("project.root"), "build/reports/membership-refresh-stage7")
            java.nio.file.Files.createDirectories(directory)
            java.nio.file.Files.writeString(directory.resolve("query-plans.json"), mapper.writeValueAsString(plans.map(mapper::readTree)))
            assertEquals(1, context.getBean(com.kostolany.server.membership.infrastructure.MembershipRefreshRepository::class.java).due().size)
        } finally {
            ReadingJdbcObservation.afterSuccessfulQuery.set(null)
            sql.update("DELETE FROM app.apple_history_scan WHERE user_id=?", f.owner.second)
            sql.update("DELETE FROM app.subscription WHERE user_id=? AND id<>?", f.owner.second, f.subscription)
            finishRefresh(f)
        }
    }

    /** 두 이력 worker는 계정 잠금 대기 뒤 한 페이지의 소유만 확보한다. */
    @Test
    fun membershipRefreshHistoryClaimsPageOnceUnderContention() {
        val f = refreshFixture()
        val workers = Executors.newFixedThreadPool(2)
        try {
            val id = historyFor(f)
            transactionPage(f, listOf(f.signed), "stable")
            val calls = storeFixture.requests.get()
            db.admin().use { blocker ->
                blocker.autoCommit = false
                val pid = lockPurchaseFixture(blocker, "app.app_user", f.owner.second)
                val barrier = java.util.concurrent.CyclicBarrier(2)
                val jobs = (1..2).map {
                    workers.submit<Boolean> {
                        barrier.await(10, TimeUnit.SECONDS)
                        historyWorker().verifyOnce()
                    }
                }
                awaitPurchaseBlock(pid)
                blocker.commit()
                val outcomes = jobs.map { it.get(20, TimeUnit.SECONDS) }
                assertEquals(1, outcomes.count { it })
            }
            assertEquals(1, storeFixture.requests.get() - calls)
            assertEquals(2L, sql.queryForObject("SELECT version FROM app.apple_history_scan WHERE id=?", Long::class.java, id))
            assertEquals(1, count("app.verified_transaction", "user_id", f.owner.second))
        } finally {
            workers.shutdownNow()
            assertTrue(workers.awaitTermination(10, TimeUnit.SECONDS))
            finishRefresh(f)
        }
    }

    /** 작업 중 프로세스 소실이 반복돼도 시도와 최초 미확정 시각이 사라지지 않는다. */
    @Test
    fun membershipRefreshRetainsAttemptsAcrossLostWorkers() {
        val f = refreshFixture()
        try {
            val tx = context.getBean(SubscriptionRefreshTransactions::class.java)
            val key = PurchaseWorkKey(f.owner.second, f.subscription)
            assertNotNull(tx.claim(key))
            sql.update("UPDATE app.membership_account SET lease_until=clock_timestamp()-interval '1 second' WHERE user_id=?", f.owner.second)
            dueRefresh(f)
            val replacement = tx.claim(key)!!
            assertEquals(2, refreshRow(f)["refresh_attempts"])
            assertNotNull(refreshRow(f)["refresh_first_failed_at"])
            val firstFailed = refreshRow(f)["refresh_first_failed_at"]
            sql.update("UPDATE app.membership_account SET requested_generation=requested_generation+1 WHERE user_id=?", f.owner.second)
            tx.failed(replacement, StoreVerificationFailure("PROVIDER_UNAVAILABLE"))
            assertEquals(firstFailed, refreshRow(f)["refresh_first_failed_at"])
            assertEquals(2, refreshRow(f)["refresh_attempts"])
            val id = historyFor(f)
            val historyTx = context.getBean(AppleHistoryTransactions::class.java)
            assertNotNull(historyTx.claim(id))
            sql.update("UPDATE app.membership_account SET lease_until=clock_timestamp()-interval '1 second' WHERE user_id=?", f.owner.second)
            sql.update("UPDATE app.apple_history_scan SET lease_until=clock_timestamp()-interval '1 second',next_attempt_at=clock_timestamp() WHERE id=?", id)
            val next = historyTx.claim(id)!!
            assertEquals(2, sql.queryForObject("SELECT attempts FROM app.apple_history_scan WHERE id=?", Int::class.java, id))
            assertNotNull(sql.queryForObject("SELECT first_failed_at FROM app.apple_history_scan WHERE id=?", java.sql.Timestamp::class.java, id))
            historyTx.failed(next, StoreVerificationFailure("PROVIDER_UNAVAILABLE"))
        } finally {
            sql.update("UPDATE app.membership_account SET lease_token=NULL,lease_until=NULL,claimed_generation=NULL WHERE user_id=?", f.owner.second)
            finishRefresh(f)
        }
    }

    /** 최대 거래 페이지에서도 상품 매핑을 한 번만 읽고 서명 거래 스무 건을 합류한다. */
    @Test
    fun membershipRefreshHistoryBatchesMappingForFullPage() {
        val f = refreshFixture()
        try {
            historyFor(f)
            val entries = (1..20).map { storeFixture.apple(f.key, UUID.randomUUID().toString(), "synthetic.${f.offer}", UUID.fromString(f.buyer), f.now.minusSeconds(it.toLong())) }
            transactionPage(f, entries, "twenty")
            val catalogQueries = java.util.concurrent.atomic.AtomicInteger()
            val reads = ReadingJdbcObservation.queries.get()
            val writes = ReadingJdbcObservation.updates.get()
            val calls = storeFixture.requests.get()
            ReadingJdbcObservation.afterSuccessfulQuery.set { statement, _ ->
                if (statement.contains("FROM app.product_offer WHERE provider=")) catalogQueries.incrementAndGet()
            }
            try {
                assertTrue(historyWorker().verifyOnce())
            } finally {
                ReadingJdbcObservation.afterSuccessfulQuery.set(null)
            }
            assertEquals(21, count("app.verified_transaction", "user_id", f.owner.second))
            println("R01 history page=20 reads=${ReadingJdbcObservation.queries.get() - reads} writes=${ReadingJdbcObservation.updates.get() - writes} providerCalls=${storeFixture.requests.get() - calls} mappingQueries=${catalogQueries.get()}")
            assertEquals(1, catalogQueries.get())
            assertEquals(1, storeFixture.requests.get() - calls)
        } finally {
            ReadingJdbcObservation.afterSuccessfulQuery.set(null)
            finishRefresh(f)
        }
    }

    /** 큰 정수의 하위 비트가 앱 식별자와 같아도 이력의 앱 결속을 통과하지 못한다. */
    @Test
    fun membershipRefreshHistoryRejectsOverflowedAppId() {
        val key = UUID.randomUUID().toString()
        val path = "/inApps/v2/history/$key"
        val scope = StoreScope("apple", "production", "synthetic.app")
        val verifier = context.getBean(ApplePurchaseVerifier::class.java)
        for (appId in listOf(java.math.BigInteger.valueOf(4321), java.math.BigInteger.ONE.shiftLeft(64).add(java.math.BigInteger.valueOf(4321)))) {
            storeFixture.appleRoute(path) { exchange ->
                storeFixture.reply(exchange, 200, mapOf("bundleId" to scope.app, "environment" to "Production", "appAppleId" to appId, "revision" to "empty", "hasMore" to false, "signedTransactions" to emptyList<String>()))
            }
            if (appId == java.math.BigInteger.valueOf(4321)) {
                assertTrue(verifier.transactionHistory(scope, key, null).transactions.isEmpty())
            } else {
                val failure = org.junit.jupiter.api.Assertions.assertThrows(StoreVerificationFailure::class.java) { verifier.transactionHistory(scope, key, null) }
                assertEquals("PROVIDER_RESPONSE_INVALID", failure.code)
            }
        }
    }

    /** 운영 Google과 동일한 토큰 클레임을 합성하여 제품 검증기를 사용한다. */
    private fun pushToken(audience: String = pushAudience, email: String = pushAccount, verified: Boolean = true, seconds: Long = 180): String {
        val claims = JWTClaimsSet.Builder().issuer("https://accounts.google.com").audience(audience).subject("synthetic-push")
            .expirationTime(Date.from(Instant.now().plusSeconds(seconds))).claim("email", email).claim("email_verified", verified).build()
        return SignedJWT(JWSHeader.Builder(JWSAlgorithm.RS256).keyID(key.keyID).build(), claims).apply { sign(RSASSASigner(key)) }.serialize()
    }

    /** 실제 Pub/Sub wrapper와 구독 통지의 합성 전달 식별자를 생성한다. */
    private fun pushInput(id: String, purchase: String = "synthetic-store-proof", type: Int = 2, subscription: String = pushSubscription, app: String = "synthetic.google"): String = pushEnvelope(id, """{"version":"1.0","packageName":"$app","eventTimeMillis":"${Instant.now().toEpochMilli()}","subscriptionNotification":{"version":"1.0","notificationType":$type,"purchaseToken":"$purchase"}}""", subscription)

    /** Pub/Sub과 같은 표준 base64를 사용하고 인증값은 요청에만 보존한다. */
    private fun pushEnvelope(id: String, data: String, subscription: String = pushSubscription): String = """{"message":{"messageId":"$id","data":"${Base64.getEncoder().encodeToString(data.encodeToByteArray())}","attributes":{"new":"value"}},"subscription":"$subscription"}"""

    /** 수신 성공은 정확한 ACK와 요청 식별자 및 캐시 차단을 포함한다. */
    private fun expectProviderAck(response: HttpResponse<String>) {
        assertEquals(200, response.statusCode(), response.body())
        assertEquals("""{"received":true}""", response.body())
        assertTrue(response.headers().firstValue("X-Request-Id").isPresent)
        assertEquals("private, no-store", response.headers().firstValue("Cache-Control").orElse(""))
    }

    /** 영속 사건에는 전송 지문·시각과 별도로 공급자 검증 상태가 남는다. */
    private fun inboxRow(id: String) = sql.queryForMap(
        """SELECT id,user_id,subscription_id,requested_generation,environment,state,last_error_code,next_attempt_at,attempts,
            payload_ciphertext IS NOT NULL AS retained,encode(payload_digest,'hex') AS digest
            FROM app.provider_event WHERE provider_event_id=?
        """.trimIndent(),
        id,
    )

    /** Apple의 기본 신뢰 검사와 Google의 별도 push 신뢰 경계를 실제 HTTP로 검증한다. */
    @Test
    fun providerAuthenticatesReceiptsAndSeparatesEnvelopeErrors() {
        val before = sql.queryForObject("SELECT count(*) FROM app.provider_event", Int::class.java)!!
        val id = UUID.randomUUID()
        val appSubject = UUID.randomUUID()
        error(call(appSubject, appleEvents, "{}", ""), 400, "PROVIDER_PAYLOAD_INVALID")
        error(call(appSubject, appleEvents, """{"signedPayload":"bad"}""", ""), 400, "PROVIDER_PAYLOAD_INVALID")
        val original = storeFixture.appleNotification(id, "TEST")
        val signature = original.substringAfterLast('.')
        val first = if (signature.first() == 'A') 'B' else 'A'
        val tampered = original.substringBeforeLast('.') + "." + first + signature.drop(1)
        for (signed in listOf(
            tampered,
            storeFixture.appleNotification(id, "TEST", untrusted = true),
            storeFixture.appleNotification(id, "TEST", app = "foreign.app"),
            storeFixture.appleNotification(id, "TEST", environment = "Sandbox"),
        )) {
            error(call(appSubject, appleEvents, mapper.writeValueAsString(mapOf("signedPayload" to signed)), ""), 403, "PROVIDER_AUTH_INVALID")
        }
        val valid = pushInput(id.toString())
        error(call(appSubject, googleEvents, valid.replace("\"attributes\":{\"new\":\"value\"}", "\"attributes\":{\"new\":5}"), pushToken()), 400, "PROVIDER_PAYLOAD_INVALID")
        error(call(appSubject, googleEvents, valid.replace("\"attributes\"", "\"publishTime\":null,\"attributes\""), pushToken()), 400, "PROVIDER_PAYLOAD_INVALID")
        for (bearer in listOf("", token(appSubject), pushToken(audience = "wrong"), pushToken(email = "wrong@example.test"), pushToken(verified = false), pushToken(seconds = -1))) {
            error(call(appSubject, googleEvents, valid, bearer), 403, "PROVIDER_AUTH_INVALID")
        }
        error(call(appSubject, googleEvents, pushInput(id.toString(), app = "foreign.app"), pushToken()), 403, "PROVIDER_AUTH_INVALID")
        error(call(appSubject, googleEvents, pushInput(id.toString(), subscription = "projects/test/subscriptions/different"), pushToken()), 403, "PROVIDER_AUTH_INVALID")
        error(call(appSubject, googleEvents, """{"message":{"messageId":"abc","data":"AAAA"}}""", pushToken()), 400, "PROVIDER_PAYLOAD_INVALID")
        for (bad in listOf("bad!", "/w==", "e30")) {
            error(call(appSubject, googleEvents, """{"message":{"messageId":"abc","data":"$bad"},"subscription":"$pushSubscription"}""", pushToken()), 400, "PROVIDER_PAYLOAD_INVALID")
        }
        error(call(appSubject, googleEvents, valid.replace("\"messageId\"", "\"messageId\":\"second\",\"messageId\""), pushToken()), 400, "PROVIDER_PAYLOAD_INVALID")
        assertEquals(before, sql.queryForObject("SELECT count(*) FROM app.provider_event", Int::class.java))
        val noAppleOrder = storeFixture.appleNotification(id, "TEST")
        expectProviderAck(call(appSubject, appleEvents, mapper.writeValueAsString(mapOf("signedPayload" to noAppleOrder)), ""))
        assertEquals("ignored", inboxRow(id.toString())["state"])
        assertEquals(false, inboxRow(id.toString())["retained"])
        val ignored = UUID.randomUUID().toString()
        val time = Instant.now().toEpochMilli()
        expectProviderAck(call(appSubject, googleEvents, pushEnvelope(ignored, """{"version":"1.0","packageName":"synthetic.google","eventTimeMillis":"$time","testNotification":{"version":"1.0"}}"""), pushToken()))
        assertEquals("ignored", inboxRow(ignored)["state"])
        assertEquals(null, inboxRow(ignored)["environment"])
        val unknown = UUID.randomUUID().toString()
        expectProviderAck(call(appSubject, googleEvents, pushInput(unknown, type = 999), pushToken()))
        assertEquals("quarantined", inboxRow(unknown)["state"])
        assertEquals(true, inboxRow(unknown)["retained"])
    }

    /** 공급자 전송 한도를 앱 인증과 별개로 실제 HTTP 요청에 적용한다. */
    @Test
    fun providerEnforcesCommonBodyAndMediaLimits() {
        for (path in listOf(appleEvents, googleEvents)) {
            val uri = URI("http://127.0.0.1:$port$path")
            for ((mime, description, status, code) in listOf(
                listOf("text/plain", "{}", "415", "UNSUPPORTED_MEDIA_TYPE"),
                listOf("application/x-www-form-urlencoded", "signedPayload=synthetic", "415", "UNSUPPORTED_MEDIA_TYPE"),
                listOf("application/json", " ".repeat(2 * 1024 * 1024 + 1), "413", "PAYLOAD_TOO_LARGE"),
            )) {
                val request = HttpRequest.newBuilder(uri).header("Content-Type", mime).POST(HttpRequest.BodyPublishers.ofString(description))
                if (path == googleEvents) request.header("Authorization", "Bearer ${pushToken()}")
                error(client.send(request.build(), HttpResponse.BodyHandlers.ofString()), status.toInt(), code)
            }
        }
    }

    /** 동시에 도착한 통지의 단일 수신과 커밋 전 ACK 차단을 PostgreSQL에서 확인한다. */
    @Test
    fun providerReceiptsSurviveRedeliveryAndRejectCommitFailure() {
        val subject = UUID.randomUUID()
        val id = UUID.randomUUID().toString()
        val payload = pushInput(id, type = 999)
        val bearer = pushToken()
        val fixture = UUID.randomUUID().toString()
        try {
            admin("CREATE FUNCTION app.reject_event_commit() RETURNS trigger LANGUAGE plpgsql AS $$ BEGIN IF NEW.provider_event_id='$fixture' THEN RAISE EXCEPTION 'isolated inbox commit failure'; END IF; RETURN NEW; END $$")
            admin("CREATE CONSTRAINT TRIGGER reject_event_commit AFTER INSERT ON app.provider_event DEFERRABLE INITIALLY DEFERRED FOR EACH ROW EXECUTE FUNCTION app.reject_event_commit()")
            val measuredReads = ReadingJdbcObservation.queries.get()
            val measuredWrites = ReadingJdbcObservation.updates.get()
            val storeCalls = storeFixture.requests.get()
            val start = java.util.concurrent.CountDownLatch(1)
            val tasks = (1..2).map {
                workers.submit<HttpResponse<String>> {
                    check(start.await(5, TimeUnit.SECONDS))
                    call(subject, googleEvents, payload, bearer)
                }
            }
            start.countDown()
            tasks.forEach { expectProviderAck(it.get(10, TimeUnit.SECONDS)) }
            println("Provider event receipts=2 jdbcReads=${ReadingJdbcObservation.queries.get() - measuredReads} jdbcWrites=${ReadingJdbcObservation.updates.get() - measuredWrites} storeCalls=${storeFixture.requests.get() - storeCalls} bytes=17")
            val original = inboxRow(id)
            expectProviderAck(call(subject, googleEvents, pushInput(id, type = 998), bearer))
            assertEquals(original["digest"], inboxRow(id)["digest"])
            assertEquals(original["id"], inboxRow(id)["id"])
            assertEquals("EVENT_ID_COLLISION", inboxRow(id)["last_error_code"])
            val retry = pushInput(fixture, type = 999)
            error(call(subject, googleEvents, retry, bearer), 503, "PROVIDER_INGEST_UNAVAILABLE")
            assertEquals(0, sql.queryForObject("SELECT count(*) FROM app.provider_event WHERE provider_event_id=?", Int::class.java, fixture))
            admin("DROP TRIGGER reject_event_commit ON app.provider_event")
            expectProviderAck(call(subject, googleEvents, retry, bearer))
            assertEquals("quarantined", inboxRow(fixture)["state"])
        } finally {
            admin("DROP TRIGGER IF EXISTS reject_event_commit ON app.provider_event")
            admin("DROP FUNCTION IF EXISTS app.reject_event_commit()")
        }
    }

    /** 검증된 두 스토어가 하나의 자격 원본으로 합류하고 늦은 통지는 현재 상태를 조회한다. */
    @Test
    fun providerRevalidatesBothStoresAndMergesPurchaseLedger() {
        val (subject, actor) = member()
        val apple = offerFixture("apple", "synthetic.app", "member", "monthly")
        val google = offerFixture("google", "synthetic.google", "friend", "monthly")
        val appleOp = UUID.randomUUID()
        val restoreId = UUID.randomUUID()
        val googleOp = UUID.randomUUID()
        val original = UUID.randomUUID().toString()
        val order = UUID.randomUUID().toString()
        val googleKey = UUID.randomUUID().toString()
        val googleOrder = UUID.randomUUID().toString()
        val now = Instant.now().minusSeconds(1)
        val appleId = UUID.randomUUID()
        val googleId = UUID.randomUUID().toString()
        val late = UUID.randomUUID()
        val worker = context.getBean(MembershipProviderEventWorker::class.java)
        try {
            val applePreparation = purchaseBody(purchaseCall(subject, purchaseInput(apple, appleOp)), 201)
            val googlePreparation = purchaseBody(purchaseCall(subject, purchaseInput(google, googleOp, version = 1)), 201)
            val appleBuyer = UUID.fromString(applePreparation["binding"]["appAccountToken"].asText())
            val googleBuyer = googlePreparation["binding"]["obfuscatedAccountId"].asText()
            val proof = storeFixture.apple(original, order, "synthetic.$apple", appleBuyer, now)
            storeFixture.appleStatus(original, proof)
            val raw = mapper.writeValueAsString(mapOf("signedPayload" to storeFixture.appleNotification(appleId, "DID_RENEW", proof)))
            expectProviderAck(call(subject, appleEvents, raw, ""))
            assertEquals("received", inboxRow(appleId.toString())["state"])
            assertEquals(0, count("app.verified_transaction", "user_id", actor))
            assertTrue(worker.verifyOnce())
            assertTrue(worker.verifyOnce())
            assertEquals("applied", inboxRow(appleId.toString())["state"])
            assertEquals(false, inboxRow(appleId.toString())["retained"])
            assertEquals(1, count("app.verified_transaction", "user_id", actor))
            purchaseBody(submitProof(subject, appleOp, "apple", proof), 202)
            assertTrue(purchaseWorker().verifyOnce())
            val result = purchaseBody(call(subject, "$purchasePath/$appleOp"), 200)
            assertEquals("confirmed", result["state"].asText())
            assertEquals(1, count("app.verified_transaction", "user_id", actor))

            purchaseBody(call(subject, reconcilePath, reconcileInput(restoreId, "ios", listOf(proof))), 202)
            assertTrue(reconcileWorker().verifyOnce())
            val recovery = purchaseBody(call(subject, "$reconcilePath/$restoreId"), 200)
            assertEquals(result["result"]["confirmationId"], recovery["items"][0]["confirmationId"])
            assertEquals(1, count("app.verified_transaction", "user_id", actor))

            storeFixture.google(googleKey, googleBuyer, "synthetic.$google", null, now, state = "PENDING")
            expectProviderAck(call(subject, googleEvents, pushInput(googleId, googleKey), pushToken()))
            assertEquals(null, inboxRow(googleId)["environment"])
            val reads = ReadingJdbcObservation.queries.get()
            val writes = ReadingJdbcObservation.updates.get()
            val calls = storeFixture.requests.get()
            assertTrue(worker.verifyOnce())
            assertTrue(worker.verifyOnce())
            assertEquals("received", inboxRow(googleId)["state"])
            assertEquals("PROVIDER_PENDING", inboxRow(googleId)["last_error_code"])
            assertEquals(0, storeFixture.acknowledgements(googleKey))
            assertEquals(1, count("app.verified_transaction", "user_id", actor))
            sql.update("UPDATE app.provider_event SET next_attempt_at=clock_timestamp() WHERE provider_event_id=?", googleId)
            storeFixture.google(googleKey, googleBuyer, "synthetic.$google", googleOrder, now)
            storeFixture.acknowledgement(googleKey) { exchange ->
                storeFixture.google(googleKey, googleBuyer, "synthetic.$google", googleOrder, now, acknowledged = true)
                exchange.close()
            }
            assertTrue(worker.verifyOnce())
            println("Provider event costs phase=pending-to-active reads=${ReadingJdbcObservation.queries.get() - reads} writes=${ReadingJdbcObservation.updates.get() - writes} storeCalls=${storeFixture.requests.get() - calls}")
            assertEquals("applied", inboxRow(googleId)["state"])
            assertEquals("production", inboxRow(googleId)["environment"])
            assertEquals(0, storeFixture.acknowledgements(googleKey))
            assertTrue(purchaseWorker().acknowledgeOnce())
            assertEquals(1, storeFixture.acknowledgements(googleKey))
            assertEquals("unknown", sql.queryForObject("SELECT ack_state FROM app.subscription WHERE user_id=? AND provider='google'", String::class.java, actor))
            sql.update("UPDATE app.subscription SET ack_next_at=clock_timestamp() WHERE user_id=? AND provider='google'", actor)
            assertTrue(purchaseWorker().acknowledgeOnce())
            assertEquals(1, storeFixture.acknowledgements(googleKey))
            assertEquals("acknowledged", sql.queryForObject("SELECT ack_state FROM app.subscription WHERE user_id=? AND provider='google'", String::class.java, actor))
            assertEquals("friend", purchaseBody(call(subject, "/v1/me/membership"), 200)["tier"].asText())

            val revoked = storeFixture.apple(original, order, "synthetic.$apple", appleBuyer, now, signedOffset = 1, revoked = now)
            storeFixture.appleStatus(original, revoked, status = 5)
            val lateBody = mapper.writeValueAsString(mapOf("signedPayload" to storeFixture.appleNotification(late, "DID_RENEW", proof)))
            expectProviderAck(call(subject, appleEvents, lateBody, ""))
            assertTrue(worker.verifyOnce())
            assertEquals("applied", inboxRow(late.toString())["state"])
            assertEquals(2, count("app.verified_transaction", "user_id", actor))
            val membership = purchaseBody(call(subject, "/v1/me/membership"), 200)
            assertEquals("friend", membership["tier"].asText())
            assertEquals(listOf("google"), membership["activeProviders"].map { it.asText() })
        } finally {
            sql.update("DELETE FROM app.provider_event WHERE provider_event_id IN (?,?,?)", appleId.toString(), googleId, late.toString())
            silenceReconciliation(restoreId)
            silencePurchaseWork(actor, apple)
            silencePurchaseWork(actor, google)
        }
    }

    /** Google push는 환경을 추정하지 않으며 일시 장애의 재호출 시각을 보존한다. */
    @Test
    fun providerIsolatesGoogleEnvironmentsAndRetainsRetryEvidence() {
        val (subject, actor) = member()
        val plan = offerFixture("google", "synthetic.google", "member", "monthly")
        val prepared = purchaseBody(purchaseCall(subject, purchaseInput(plan, UUID.randomUUID())), 201)
        val buyer = prepared["binding"]["obfuscatedAccountId"].asText()
        val key = UUID.randomUUID().toString()
        val id = UUID.randomUUID().toString()
        val worker = context.getBean(MembershipProviderEventWorker::class.java)
        try {
            storeFixture.googleFailure(key, 429, "120")
            expectProviderAck(call(subject, googleEvents, pushInput(id, key), pushToken()))
            assertTrue(worker.verifyOnce())
            val retry = inboxRow(id)
            assertEquals("received", retry["state"])
            assertEquals(true, retry["retained"])
            assertTrue((retry["next_attempt_at"] as java.sql.Timestamp).toInstant().isAfter(Instant.now().plusSeconds(90)))
            assertFalse(worker.verifyOnce())
            sql.update("UPDATE app.provider_event SET next_attempt_at=clock_timestamp() WHERE id=?", retry["id"])
            storeFixture.google(key, buyer, "synthetic.$plan", UUID.randomUUID().toString(), Instant.now(), test = true)
            assertTrue(worker.verifyOnce())
            assertEquals("sandbox", inboxRow(id)["environment"])
            assertEquals("ignored", inboxRow(id)["state"])
            assertEquals(false, inboxRow(id)["retained"])
            assertEquals(0, count("app.verified_transaction", "user_id", actor))
            assertEquals(0, storeFixture.acknowledgements(key))
        } finally {
            sql.update("DELETE FROM app.provider_event WHERE provider_event_id=?", id)
            silencePurchaseWork(actor, plan)
        }
    }

    /** 저장된 임대를 다른 후보가 재사용하지 않고 새 통지가 늦은 응답을 무효화한다. */
    @Test
    fun providerFencesLateResultsAndDoesNotHoldDatabaseDuringLookup() {
        val (subject, actor) = member()
        val plan = offerFixture("google", "synthetic.google", "member", "monthly")
        val prep = purchaseBody(purchaseCall(subject, purchaseInput(plan, UUID.randomUUID())), 201)
        val buyer = prep["binding"]["obfuscatedAccountId"].asText()
        val key = UUID.randomUUID().toString()
        val activeOrder = UUID.randomUUID().toString()
        val staleOrder = UUID.randomUUID().toString()
        val first = UUID.randomUUID().toString()
        val unavailable = UUID.randomUUID().toString()
        val slow = UUID.randomUUID().toString()
        val newer = UUID.randomUUID().toString()
        val entered = java.util.concurrent.CountDownLatch(1)
        val release = java.util.concurrent.CountDownLatch(1)
        val worker = context.getBean(MembershipProviderEventWorker::class.java)
        val now = Instant.now().minusSeconds(1)
        var pending: java.util.concurrent.Future<Boolean>? = null
        try {
            /** 같은 토큰의 서로 다른 전달을 실제 수신 경로로 보낸다. */
            fun send(id: String, type: Int) {
                expectProviderAck(call(subject, googleEvents, pushInput(id, key, type), pushToken()))
            }

            storeFixture.google(key, buyer, "synthetic.$plan", activeOrder, now, acknowledged = true)
            send(first, 4)
            assertTrue(worker.verifyOnce())
            assertTrue(worker.verifyOnce())

            storeFixture.googleFailure(key, 503)
            send(unavailable, 2)
            assertTrue(worker.verifyOnce())
            assertEquals("received", inboxRow(unavailable)["state"])
            assertEquals(null, inboxRow(unavailable)["environment"])
            sql.update("UPDATE app.provider_event SET next_attempt_at=clock_timestamp()+interval '1 hour' WHERE provider_event_id=?", unavailable)

            storeFixture.google(key, buyer, "synthetic.$plan", staleOrder, now, before = {
                entered.countDown()
                check(release.await(7, TimeUnit.SECONDS))
            }, acknowledged = true)
            val delivery = pushInput(slow, key, 3)
            val bearer = pushToken()
            db.admin().use { connection ->
                connection.autoCommit = false
                val blocker = lockPurchaseFixture(connection, "app.app_user", actor)
                java.net.Socket().use { socket ->
                    socket.connect(InetSocketAddress("127.0.0.1", port), 2000)
                    socket.setSoLinger(true, 0)
                    val bytes = delivery.encodeToByteArray()
                    val headers = "POST $googleEvents HTTP/1.1\r\nHost: 127.0.0.1:$port\r\nAuthorization: Bearer $bearer\r\n" +
                        "Content-Type: application/json\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n"
                    socket.getOutputStream().apply {
                        write(headers.encodeToByteArray())
                        write(bytes)
                        flush()
                    }
                    awaitPurchaseBlock(blocker)
                }
                connection.commit()
            }
            waitForSharingState("provider receipt survives TCP reset") {
                sql.queryForObject("SELECT count(*) FROM app.provider_event WHERE provider_event_id=?", Int::class.java, slow) == 1
            }
            val originalReceipt = inboxRow(slow)
            val lostAckReceipt = originalReceipt["id"]
            expectProviderAck(call(subject, googleEvents, delivery, bearer))
            assertEquals(lostAckReceipt, inboxRow(slow)["id"])
            pending = workers.submit<Boolean> { worker.verifyOnce() }
            assertTrue(entered.await(5, TimeUnit.SECONDS))
            assertFalse(worker.verifyOnce())
            val token = sql.queryForObject("SELECT lease_token FROM app.membership_account WHERE user_id=?", UUID::class.java, actor)
            assertTrue(token != null)
            db.admin().use { connection ->
                connection.autoCommit = false
                try {
                    val blocker = lockPurchaseFixture(connection, "app.app_user", actor)
                    val request = workers.submit<Unit> { send(newer, 21) }
                    awaitPurchaseBlock(blocker)
                    connection.commit()
                    request.get(6, TimeUnit.SECONDS)
                } finally {
                    connection.rollback()
                }
            }
            // 응답을 풀기 전에 새 세대가 커밋된 상태를 별도 연결에서 확인한다.
            val raised = sql.queryForObject("SELECT requested_generation>claimed_generation FROM app.membership_account WHERE user_id=?", Boolean::class.java, actor)
            assertEquals(true, raised)
            release.countDown()
            assertTrue(pending.get(7, TimeUnit.SECONDS))
            assertEquals("received", inboxRow(slow)["state"])
            assertEquals(1, count("app.verified_transaction", "user_id", actor))
            storeFixture.google(key, buyer, "synthetic.$plan", activeOrder, now, acknowledged = true)
            assertTrue(worker.verifyOnce())
            assertTrue(worker.verifyOnce())
            assertEquals("applied", inboxRow(slow)["state"])
            assertEquals(originalReceipt["requested_generation"], inboxRow(slow)["requested_generation"])
            assertEquals("applied", inboxRow(newer)["state"])
            assertEquals(1, count("app.verified_transaction", "user_id", actor))
            assertEquals(0, storeFixture.acknowledgements(key))
        } finally {
            release.countDown()
            pending?.get(10, TimeUnit.SECONDS)
            sql.update("DELETE FROM app.provider_event WHERE provider_event_id IN (?,?,?,?)", first, unavailable, slow, newer)
            silencePurchaseWork(actor, plan)
        }
    }

    /** 검사된 inbox 반영 거래가 실패하면 구독과 확정 기록을 같이 롤백한다. */
    @Test
    fun providerRollsBackSubscriptionAndRetriesUnresolvedWorker() {
        val (subject, actor) = member()
        val plan = offerFixture("google", "synthetic.google", "member", "monthly")
        val prep = purchaseBody(purchaseCall(subject, purchaseInput(plan, UUID.randomUUID())), 201)
        val buyer = prep["binding"]["obfuscatedAccountId"].asText()
        val key = UUID.randomUUID().toString()
        val id = UUID.randomUUID().toString()
        val order = UUID.randomUUID().toString()
        val worker = context.getBean(MembershipProviderEventWorker::class.java)
        try {
            storeFixture.google(key, buyer, "synthetic.$plan", order, Instant.now(), acknowledged = true)
            expectProviderAck(call(subject, googleEvents, pushInput(id, key), pushToken()))
            assertTrue(worker.verifyOnce())
            admin("CREATE FUNCTION app.reject_event_apply() RETURNS trigger LANGUAGE plpgsql AS $$ BEGIN IF NEW.provider_event_id='$id' AND NEW.state='applied' THEN RAISE EXCEPTION 'isolated event application failure'; END IF; RETURN NEW; END $$")
            admin("CREATE CONSTRAINT TRIGGER reject_event_apply AFTER UPDATE ON app.provider_event DEFERRABLE INITIALLY DEFERRED FOR EACH ROW EXECUTE FUNCTION app.reject_event_apply()")
            assertTrue(worker.verifyOnce())
            assertEquals(0, count("app.subscription", "user_id", actor))
            assertEquals(0, count("app.verified_transaction", "user_id", actor))
            assertEquals("DB_APPLY_RETRY", inboxRow(id)["last_error_code"])
            assertEquals(true, inboxRow(id)["retained"])
            admin("DROP TRIGGER reject_event_apply ON app.provider_event")
            sql.update("UPDATE app.provider_event SET next_attempt_at=clock_timestamp() WHERE provider_event_id=?", id)
            assertTrue(worker.verifyOnce())
            assertEquals("applied", inboxRow(id)["state"])
            assertEquals(1, count("app.subscription", "user_id", actor))
            assertEquals(1, count("app.verified_transaction", "user_id", actor))
        } finally {
            admin("DROP TRIGGER IF EXISTS reject_event_apply ON app.provider_event")
            admin("DROP FUNCTION IF EXISTS app.reject_event_apply()")
            sql.update("DELETE FROM app.provider_event WHERE provider_event_id=?", id)
            silencePurchaseWork(actor, plan)
        }
    }

    /** 대표 수신함에서 제품 후보와 전달 키 조회의 실제 SQL 비용을 확인한다. */
    @Test
    fun providerMeasuresInboxQueriesAndWorkerCandidates() {
        val id = UUID.randomUUID().toString()
        val seed = UUID.randomUUID().toString()
        val subject = UUID.randomUUID()
        val body = pushInput(id, type = 999)
        val bearer = pushToken()
        try {
            sql.update(
                """INSERT INTO app.provider_event(id,provider,app_identifier,provider_event_id,payload_digest,event_type,state,completed_at)
                   SELECT gen_random_uuid(),'google','synthetic.google',? || '-' || idx,decode(repeat('00',32),'hex'),'TEST','ignored',now()
                   FROM generate_series(1,1600) idx""",
                seed,
            )
            expectProviderAck(call(subject, googleEvents, body, bearer))
            admin("ANALYZE app.provider_event")
            val store = storeFixture.requests.get()

            /** 수신함 단계별 실제 SQL을 재사용해 실행 계획만 보존한다. */
            fun measure(label: String, pattern: String, action: () -> Unit) {
                val query = java.util.concurrent.atomic.AtomicReference<Pair<String, Array<*>>>()
                val reads = ReadingJdbcObservation.queries.get()
                val writes = ReadingJdbcObservation.updates.get()
                check(
                    ReadingJdbcObservation.afterSuccessfulQuery.compareAndSet(null) { statement, args ->
                        if (statement.startsWith(pattern)) {
                            val bindings = args.lastOrNull() as? Array<*> ?: emptyArray<Any>()
                            check(query.compareAndSet(null, statement to bindings))
                        }
                    },
                )
                try {
                    action()
                } finally {
                    ReadingJdbcObservation.afterSuccessfulQuery.set(null)
                }
                val plan = membershipPlan(checkNotNull(query.get()), readOnly = true)
                println("Provider event costs phase=$label reads=${ReadingJdbcObservation.queries.get() - reads} writes=${ReadingJdbcObservation.updates.get() - writes} storeCalls=${storeFixture.requests.get() - store}")
                println("Provider event plan phase=$label $plan")
                assertEquals(store, storeFixture.requests.get())
            }

            measure("duplicate", "SELECT id,payload_digest FROM app.provider_event") { expectProviderAck(call(subject, googleEvents, body, bearer)) }
            sql.update(
                """UPDATE app.provider_event SET state='received',completed_at=NULL,next_attempt_at=clock_timestamp()
                   WHERE provider_event_id IN (SELECT ? || '-' || idx FROM generate_series(1,40) idx)""",
                seed,
            )
            admin("ANALYZE app.provider_event")
            measure("due", "SELECT e.id FROM app.provider_event") {
                assertEquals(24, context.getBean(ProviderEventRepository::class.java).due().size)
            }
        } finally {
            sql.update("DELETE FROM app.provider_event WHERE provider_event_id=? OR provider_event_id LIKE ?", id, "$seed-%")
        }
    }

    /** 수신 용량을 이미 사용 중이면 공급자 재전달 오류를 반환하고 요청을 쓰지 않는다. */
    @Test
    fun providerBackpressureLeavesCapacityForOtherDatabaseWork() {
        val subject = UUID.randomUUID()
        val held = java.util.concurrent.CountDownLatch(4)
        val release = java.util.concurrent.CountDownLatch(1)
        val rejects = UUID.randomUUID().toString()
        val bearer = pushToken()
        check(
            ReadingJdbcObservation.afterSuccessfulQuery.compareAndSet(null) { statement, _ ->
                if (statement.startsWith("SELECT id,payload_digest FROM app.provider_event")) {
                    held.countDown()
                    check(release.await(6, TimeUnit.SECONDS))
                }
            },
        )
        val tasks = (1..4).map {
            val id = UUID.randomUUID().toString()
            val input = pushInput(id, type = 999)
            workers.submit<HttpResponse<String>> { call(subject, googleEvents, input, bearer) }
        }
        try {
            assertTrue(held.await(4, TimeUnit.SECONDS))
            error(call(subject, googleEvents, pushInput(rejects, type = 999), bearer), 503, "PROVIDER_INGEST_UNAVAILABLE")
            assertEquals(0, sql.queryForObject("SELECT count(*) FROM app.provider_event WHERE provider_event_id=?", Int::class.java, rejects))
        } finally {
            release.countDown()
            ReadingJdbcObservation.afterSuccessfulQuery.set(null)
            tasks.forEach { expectProviderAck(it.get(8, TimeUnit.SECONDS)) }
        }
    }

    /** 구입 검증 대기 중 공급자 통지와 복원이 합류하며 교체 후 이전 키가 부활하지 않는지 확인한다. */
    @Test
    fun providerConvergesWithInFlightPurchaseRestoreAndLinkedGoogleReplacement() {
        val (subject, actor) = member()
        val memberOffer = offerFixture("google", "synthetic.google", "member", "monthly")
        val friendOffer = offerFixture("google", "synthetic.google", "friend", "annually")
        val purchase = UUID.randomUUID()
        val restore = UUID.randomUUID()
        val first = UUID.randomUUID().toString()
        val replacement = UUID.randomUUID().toString()
        val oldSignal = UUID.randomUUID().toString()
        val mismatched = UUID.randomUUID().toString()
        val oldToken = UUID.randomUUID().toString()
        val newToken = UUID.randomUUID().toString()
        val order = UUID.randomUUID().toString()
        val entered = java.util.concurrent.CountDownLatch(1)
        val release = java.util.concurrent.CountDownLatch(1)
        val now = Instant.now().minusSeconds(1)
        val worker = context.getBean(MembershipProviderEventWorker::class.java)
        var pending: java.util.concurrent.Future<Boolean>? = null
        try {
            val initial = purchaseBody(purchaseCall(subject, purchaseInput(memberOffer, purchase)), 201)
            val buyer = initial["binding"]["obfuscatedAccountId"].asText()
            purchaseBody(submitProof(subject, purchase, "google", oldToken), 202)
            storeFixture.google(oldToken, buyer, "synthetic.$memberOffer", order, now, acknowledged = true, before = {
                entered.countDown()
                check(release.await(8, TimeUnit.SECONDS))
            })
            pending = workers.submit<Boolean> { purchaseWorker().verifyOnce() }
            assertTrue(entered.await(5, TimeUnit.SECONDS))
            storeFixture.google(oldToken, buyer, "synthetic.$memberOffer", order, now, acknowledged = true)
            expectProviderAck(call(subject, googleEvents, pushInput(first, oldToken, 4), pushToken()))
            assertTrue(worker.verifyOnce())
            assertEquals(actor, inboxRow(first)["user_id"])
            assertFalse(worker.verifyOnce())
            purchaseBody(call(subject, reconcilePath, reconcileInput(restore, "android", listOf(oldToken))), 202)
            release.countDown()
            assertTrue(pending.get(8, TimeUnit.SECONDS))
            assertEquals(0, count("app.verified_transaction", "user_id", actor))

            assertTrue(worker.verifyOnce())
            assertTrue(purchaseWorker().verifyOnce())
            assertTrue(reconcileWorker().verifyOnce())
            val purchased = purchaseBody(call(subject, "$purchasePath/$purchase"), 200)
            val restored = purchaseBody(call(subject, "$reconcilePath/$restore"), 200)
            assertEquals("confirmed", purchased["state"].asText())
            assertEquals(purchased["result"]["confirmationId"], restored["items"][0]["confirmationId"])
            assertEquals(1, count("app.verified_transaction", "user_id", actor))
            val oldSubscription = sql.queryForObject("SELECT id FROM app.subscription WHERE user_id=?", UUID::class.java, actor)

            storeFixture.google(newToken, null, "synthetic.$friendOffer", UUID.randomUUID().toString(), now, acknowledged = true, predecessor = oldToken)
            expectProviderAck(call(subject, googleEvents, pushInput(replacement, newToken, 4), pushToken()))
            assertTrue(worker.verifyOnce())
            assertTrue(worker.verifyOnce())
            assertEquals(oldSubscription, sql.queryForObject("SELECT predecessor_id FROM app.subscription WHERE user_id=? AND predecessor_id IS NOT NULL", UUID::class.java, actor))
            assertEquals("friend", purchaseBody(call(subject, "/v1/me/membership"), 200)["tier"].asText())

            expectProviderAck(call(subject, googleEvents, pushInput(oldSignal, oldToken, 2), pushToken()))
            assertTrue(worker.verifyOnce())
            assertEquals("ignored", inboxRow(oldSignal)["state"])
            storeFixture.google(newToken, "different-store-account", "synthetic.$friendOffer", UUID.randomUUID().toString(), now, acknowledged = true)
            expectProviderAck(call(subject, googleEvents, pushInput(mismatched, newToken, 2), pushToken()))
            assertTrue(worker.verifyOnce())
            assertEquals("quarantined", inboxRow(mismatched)["state"])
            assertEquals("PURCHASE_ACCOUNT_MISMATCH", inboxRow(mismatched)["last_error_code"])
            assertEquals("friend", purchaseBody(call(subject, "/v1/me/membership"), 200)["tier"].asText())
            assertEquals(2, count("app.verified_transaction", "user_id", actor))
            assertEquals(0, storeFixture.acknowledgements(newToken))
        } finally {
            release.countDown()
            pending?.get(10, TimeUnit.SECONDS)
            sql.update("DELETE FROM app.provider_event WHERE provider_event_id IN (?,?,?,?)", first, replacement, oldSignal, mismatched)
            silenceReconciliation(restore)
            silencePurchaseWork(actor, memberOffer)
            silencePurchaseWork(actor, friendOffer)
        }
    }

    /** 결제가 취소된 신규 토큰은 제공 기록 없이 통지와 제출 증거를 종결한다. */
    @Test
    fun providerClosesCanceledPendingGooglePurchase() {
        val (subject, actor) = member()
        val plan = offerFixture("google", "synthetic.google", "member", "monthly")
        val operation = UUID.randomUUID()
        val delivery = UUID.randomUUID().toString()
        val key = UUID.randomUUID().toString()
        val worker = context.getBean(MembershipProviderEventWorker::class.java)
        try {
            val prepared = purchaseBody(purchaseCall(subject, purchaseInput(plan, operation)), 201)
            val buyer = prepared["binding"]["obfuscatedAccountId"].asText()
            storeFixture.google(key, buyer, "synthetic.$plan", null, Instant.now(), state = "PENDING_PURCHASE_CANCELED")
            purchaseBody(submitProof(subject, operation, "google", key), 202)
            expectProviderAck(call(subject, googleEvents, pushInput(delivery, key, 20), pushToken()))
            assertTrue(worker.verifyOnce())
            assertEquals("ignored", inboxRow(delivery)["state"])
            assertEquals(null, inboxRow(delivery)["next_attempt_at"])
            assertEquals(false, inboxRow(delivery)["retained"])
            assertTrue(purchaseWorker().verifyOnce())
            assertEquals("rejected", purchaseBody(call(subject, "$purchasePath/$operation"), 200)["state"].asText())
            assertEquals("free", purchaseBody(call(subject, "/v1/me/membership"), 200)["tier"].asText())
            assertEquals(0, count("app.verified_transaction", "user_id", actor))
            assertEquals(0, storeFixture.acknowledgements(key))
        } finally {
            sql.update("DELETE FROM app.provider_event WHERE provider_event_id=?", delivery)
            silencePurchaseWork(actor, plan)
        }
    }

    /** 교체 결제 취소는 실제 이전 토큰을 재조회하고 현재 확인된 효력만 반영한다. */
    @Test
    fun providerRefreshesLinkedSubscriptionAfterPendingCancellation() {
        val (subject, actor) = member()
        val plan = offerFixture("google", "synthetic.google", "member", "monthly")
        val first = UUID.randomUUID().toString()
        val canceled = UUID.randomUUID().toString()
        val key = UUID.randomUUID().toString()
        val replacement = UUID.randomUUID().toString()
        val order = UUID.randomUUID().toString()
        val now = Instant.now().minusSeconds(1)
        val worker = context.getBean(MembershipProviderEventWorker::class.java)
        try {
            val prepared = purchaseBody(purchaseCall(subject, purchaseInput(plan, UUID.randomUUID())), 201)
            val buyer = prepared["binding"]["obfuscatedAccountId"].asText()
            storeFixture.google(key, buyer, "synthetic.$plan", order, now, acknowledged = true)
            expectProviderAck(call(subject, googleEvents, pushInput(first, key, 4), pushToken()))
            assertTrue(worker.verifyOnce())
            assertTrue(worker.verifyOnce())
            assertEquals("member", purchaseBody(call(subject, "/v1/me/membership"), 200)["tier"].asText())

            storeFixture.google(replacement, null, "synthetic.$plan", null, now, state = "PENDING_PURCHASE_CANCELED", predecessor = key)
            storeFixture.google(key, buyer, "synthetic.$plan", order, now, state = "EXPIRED", acknowledged = true, expires = now.minusSeconds(1))
            expectProviderAck(call(subject, googleEvents, pushInput(canceled, replacement, 20), pushToken()))
            assertTrue(worker.verifyOnce())
            assertTrue(worker.verifyOnce())
            val row = inboxRow(canceled)
            assertEquals("applied", row["state"])
            assertEquals(sql.queryForObject("SELECT id FROM app.subscription WHERE user_id=?", UUID::class.java, actor), row["subscription_id"])
            assertEquals(null, row["next_attempt_at"])
            assertEquals(false, row["retained"])
            assertEquals("free", purchaseBody(call(subject, "/v1/me/membership"), 200)["tier"].asText())
            assertEquals(1, count("app.verified_transaction", "user_id", actor))
            assertEquals(0, storeFixture.acknowledgements(replacement))
        } finally {
            sql.update("DELETE FROM app.provider_event WHERE provider_event_id IN (?,?)", first, canceled)
            silencePurchaseWork(actor, plan)
        }
    }

    /** 공급자별 증거를 실제 클라이언트 JSON의 배열로 조합한다. */
    private fun reconcileInput(id: UUID, platform: String, evidence: List<String> = emptyList()): String {
        val provider = if (platform == "ios") "apple" else "google"
        val field = if (provider == "apple") "signedTransaction" else "purchaseToken"
        return mapper.writeValueAsString(mapOf("operationId" to id, "platform" to platform, "proofs" to evidence.map { mapOf("provider" to provider, field to it) }))
    }

    /** 테스트에서도 제품에 등록된 실제 재동기화 작업자를 사용한다. */
    private fun reconcileWorker() = context.getBean(MembershipReconciliationWorker::class.java)

    /** 전용 DB의 미확정 합성 작업을 다른 시험이 처리하지 않도록 종료한다. */
    private fun silenceReconciliation(id: UUID) {
        sql.update("DELETE FROM app.membership_reconciliation_item WHERE reconciliation_id=?", id)
        sql.update("DELETE FROM app.membership_reconciliation WHERE id=?", id)
    }

    /** 신규 빈 명령과 완료 replay를 구분하고 인증·검증·계정 격리를 적용한다. */
    @Test
    fun reconciliationChecksEmptyReceiptAndHttpBoundaries() {
        val (subject, actor) = member()
        val outsider = member()
        val operation = UUID.randomUUID()
        val input = reconcileInput(operation, "ios")
        val path = "$reconcilePath/$operation"
        error(call(subject, reconcilePath, input, ""), 401, "AUTH_REQUIRED")
        error(call(subject, reconcilePath, input, "invalid"), 401, "AUTH_INVALID")
        error(call(authUser(), reconcilePath, input), 409, "ACCOUNT_NOT_INITIALIZED")
        val first = purchaseBody(call(subject, reconcilePath, input), 202)
        assertEquals("complete", first["state"].asText())
        assertEquals(0, first["items"].size())
        assertTrue(first["nextPollAfterSeconds"].isNull)
        assertEquals(1, first["current"]["entitlementVersion"].asInt())
        assertEquals(first["version"], purchaseBody(call(subject, reconcilePath, input), 200)["version"])
        assertEquals(actor.toString(), purchaseBody(call(subject, path), 200)["userId"].asText())
        error(call(outsider.first, path), 404, "RESOURCE_NOT_FOUND")
        error(call(outsider.first, reconcilePath, input), 404, "RESOURCE_NOT_FOUND")
        assertEquals(0, count("app.membership_account", "user_id", outsider.second))
        error(call(subject, reconcilePath, reconcileInput(operation, "android")), 409, "OPERATION_CONFLICT")
        error(call(subject, reconcilePath, input.replace("\"proofs\":[]", "\"proofs\":null")), 400, "VALIDATION_FAILED")
        error(call(subject, reconcilePath, input.replace("\"proofs\":[]", "\"proofs\":[],\"proofs\":[]")), 400, "VALIDATION_FAILED")
        error(call(subject, reconcilePath, """{"operationId":"$operation","platform":"ios","proofs":[{"provider":"google","purchaseToken":"synthetic"}]}"""), 400, "VALIDATION_FAILED")
        error(call(subject, "$path?limit=1&limit=2"), 400, "VALIDATION_FAILED")
        error(call(subject, "$path?cursor=invalid"), 400, "INVALID_CURSOR")
        assertEquals(0, count("app.verified_transaction", "user_id", actor))
    }

    /** 서명 거래의 재서명과 계열 중복을 처리하고 구매 검증에 같은 경제 거래를 제공한다. */
    @Test
    fun reconciliationSharesAppleLedgerAndResyncsKnownStores() {
        val (subject, actor) = member()
        val apple = offerFixture("apple", "synthetic.app", "member", "monthly")
        val google = offerFixture("google", "synthetic.google", "friend", "monthly")
        val applePurchase = UUID.randomUUID()
        val googlePurchase = UUID.randomUUID()
        val operation = UUID.randomUUID()
        val resync = UUID.randomUUID()
        val appleKey = UUID.randomUUID().toString()
        val appleOrder = UUID.randomUUID().toString()
        val googleKey = UUID.randomUUID().toString()
        val now = Instant.now().minusSeconds(1).truncatedTo(ChronoUnit.MILLIS)
        try {
            val applePrepared = purchaseBody(purchaseCall(subject, purchaseInput(apple, applePurchase)), 201)
            val googlePrepared = purchaseBody(purchaseCall(subject, purchaseInput(google, googlePurchase, version = 1)), 201)
            val appleBuyer = UUID.fromString(applePrepared["binding"]["appAccountToken"].asText())
            val googleBuyer = googlePrepared["binding"]["obfuscatedAccountId"].asText()
            val proof = storeFixture.apple(appleKey, appleOrder, "synthetic.$apple", appleBuyer, now)
            val resign = storeFixture.apple(appleKey, appleOrder, "synthetic.$apple", appleBuyer, now, signedOffset = 1)
            val untrusted = storeFixture.apple(appleKey, appleOrder, "synthetic.$apple", appleBuyer, now, untrusted = true)
            storeFixture.appleStatus(appleKey, proof)
            storeFixture.google(googleKey, googleBuyer, "synthetic.$google", UUID.randomUUID().toString(), now, acknowledged = true)
            purchaseBody(submitProof(subject, googlePurchase, "google", googleKey), 202)
            assertTrue(purchaseWorker().verifyOnce())
            val accepted = purchaseBody(call(subject, reconcilePath, reconcileInput(operation, "ios", listOf(proof, untrusted))), 202)
            assertEquals(3, accepted["items"].size())
            val replay = purchaseBody(call(subject, reconcilePath, reconcileInput(operation, "ios", listOf(untrusted, resign))), 202)
            assertEquals(accepted["items"], replay["items"])
            error(call(subject, reconcilePath, reconcileInput(operation, "ios", listOf(proof, resign))), 400, "VALIDATION_FAILED")
            repeat(2) { assertTrue(reconcileWorker().verifyOnce()) }
            val checked = purchaseBody(call(subject, "$reconcilePath/$operation"), 200)
            assertEquals("partial", checked["state"].asText())
            assertTrue(checked["nextPollAfterSeconds"].isNull)
            assertEquals(listOf("applied", "applied", "rejected"), checked["items"].map { it["state"].asText() }.sorted())
            assertEquals("friend", checked["current"]["tier"].asText())
            val canonical = sql.queryForObject("SELECT id FROM app.verified_transaction WHERE provider_transaction_id=?", UUID::class.java, appleOrder)
            assertTrue(checked["items"].any { it["confirmationId"].asText() == canonical.toString() })
            purchaseBody(submitProof(subject, applePurchase, "apple", resign), 202)
            assertTrue(purchaseWorker().verifyOnce())
            assertEquals(canonical.toString(), body(call(subject, "$purchasePath/$applePurchase"))["result"]["confirmationId"].asText())
            assertEquals(2, count("app.verified_transaction", "user_id", actor))

            val before = storeFixture.requests.get()
            val fresh = purchaseBody(call(subject, reconcilePath, reconcileInput(resync, "android")), 202)
            assertEquals(2, fresh["items"].size())
            repeat(2) { assertTrue(reconcileWorker().verifyOnce()) }
            assertEquals(2, storeFixture.requests.get() - before)
            assertEquals("complete", purchaseBody(call(subject, "$reconcilePath/$resync"), 200)["state"].asText())
            assertEquals(2, count("app.verified_transaction", "user_id", actor))
        } finally {
            silenceReconciliation(operation)
            silenceReconciliation(resync)
            silencePurchaseWork(actor, apple)
            silencePurchaseWork(actor, google)
        }
    }

    /** 부분 확인과 일시 장애는 이미 유효한 다른 구독 및 부모 페이지의 일관성을 보존한다. */
    @Test
    fun reconciliationPaginatesPartialResultsAndStopsUnavailableGoogle() {
        val (subject, actor) = member()
        val outsider = member()
        val offer = offerFixture("google", "synthetic.google", "member", "monthly")
        val prepared = UUID.randomUUID()
        val operation = UUID.randomUUID()
        val valid = UUID.randomUUID().toString()
        val denied = UUID.randomUUID().toString()
        val unavailable = UUID.randomUUID().toString()
        try {
            val buyer = purchaseBody(purchaseCall(subject, purchaseInput(offer, prepared)), 201)["binding"]["obfuscatedAccountId"].asText()
            val product = "synthetic.$offer"
            storeFixture.google(valid, buyer, product, "GPA.${UUID.randomUUID()}", Instant.now(), acknowledged = true)
            storeFixture.google(denied, null, product, "GPA.${UUID.randomUUID()}", Instant.now(), acknowledged = true)
            storeFixture.googleFailure(unavailable, 429, "120")
            val path = "$reconcilePath/$operation"
            purchaseBody(call(subject, reconcilePath, reconcileInput(operation, "android", listOf(valid, denied, unavailable))), 202)
            val receipt = purchaseBody(call(subject, "$path?limit=1"), 200)
            val stale = receipt["nextCursor"].asText()
            error(call(subject, "$path?limit=2&cursor=$stale"), 400, "INVALID_CURSOR")
            error(call(outsider.first, "$path?limit=1&cursor=$stale"), 404, "RESOURCE_NOT_FOUND")
            repeat(3) { assertTrue(reconcileWorker().verifyOnce()) }
            val partial = purchaseBody(call(subject, path), 200)
            assertEquals("partial", partial["state"].asText())
            assertEquals("member", partial["current"]["tier"].asText())
            assertEquals(listOf("accountMismatch", "applied", "unknown"), partial["items"].map { it["state"].asText() }.sorted())
            assertTrue(partial["items"].first { it["state"].asText() == "accountMismatch" }["confirmationId"].isNull)
            assertTrue(partial["nextPollAfterSeconds"].isInt)
            assertEquals(1, count("app.verified_transaction", "user_id", actor))
            assertTrue(sql.queryForObject("SELECT next_attempt_at>clock_timestamp()+interval '100 seconds' FROM app.membership_reconciliation_item WHERE reconciliation_id=? AND state='unknown'", Boolean::class.java, operation)!!)
            error(call(subject, "$path?limit=1&cursor=$stale"), 409, "CURSOR_STALE")
            val first = purchaseBody(call(subject, "$path?limit=1"), 200)
            val second = purchaseBody(call(subject, "$path?limit=1&cursor=${first["nextCursor"].asText()}"), 200)
            assertNotEquals(first["items"][0]["id"], second["items"][0]["id"])
            val writes = ReadingJdbcObservation.updates.get()
            val requests = storeFixture.requests.get()
            purchaseBody(call(subject, "$path?limit=100"), 200)
            assertEquals(writes, ReadingJdbcObservation.updates.get())
            assertEquals(requests, storeFixture.requests.get())

            storeFixture.googleFailure(unavailable, 410, reason = "subscriptionNoLongerAvailable")
            sql.update("UPDATE app.membership_reconciliation_item SET next_attempt_at=clock_timestamp() WHERE reconciliation_id=? AND state='unknown'", operation)
            assertTrue(reconcileWorker().verifyOnce())
            val ended = purchaseBody(call(subject, path), 200)
            assertTrue(ended["nextPollAfterSeconds"].isNull)
            assertEquals("member", ended["current"]["tier"].asText())
            assertEquals("PROVIDER_LOOKUP_UNAVAILABLE", ended["items"].first { it["state"].asText() == "rejected" }["errorCode"].asText())
            assertFalse(reconcileWorker().verifyOnce())
        } finally {
            silenceReconciliation(operation)
            silencePurchaseWork(actor, offer)
        }
    }

    /** 분리된 연결의 실제 잠금 대기와 교체된 요청 세대가 동시 복원을 중복 반영하지 않음을 확인한다. */
    @Test
    fun reconciliationSerializesReceiptAndDiscardsOutdatedPurchaseObservation() {
        val (subject, actor) = member()
        val offer = offerFixture("google", "synthetic.google", "member", "monthly")
        val operation = UUID.randomUUID()
        val purchase = UUID.randomUUID()
        val proof = UUID.randomUUID().toString()
        val incoming = java.util.concurrent.CountDownLatch(1)
        val release = java.util.concurrent.CountDownLatch(1)
        val now = Instant.now()
        val product = "synthetic.$offer"
        try {
            val buyer = purchaseBody(purchaseCall(subject, purchaseInput(offer, purchase)), 201)["binding"]["obfuscatedAccountId"].asText()
            val input = reconcileInput(operation, "android", listOf(proof))
            db.admin().use { blocker ->
                blocker.autoCommit = false
                val pid = lockPurchaseFixture(blocker, "app.app_user", actor)
                val one = workers.submit<HttpResponse<String>> { call(subject, reconcilePath, input) }
                val two = workers.submit<HttpResponse<String>> { call(subject, reconcilePath, input) }
                try {
                    awaitPurchaseBlock(pid)
                } finally {
                    blocker.commit()
                }
                assertEquals(purchaseBody(one.get(8, TimeUnit.SECONDS), 202)["items"], purchaseBody(two.get(8, TimeUnit.SECONDS), 202)["items"])
            }
            assertEquals(1, count("app.membership_reconciliation_item", "reconciliation_id", operation))
            assertEquals(1, sql.queryForObject("SELECT requested_generation FROM app.membership_account WHERE user_id=?", Int::class.java, actor))
            val oldOrder = "GPA.${UUID.randomUUID()}"
            storeFixture.google(proof, buyer, product, oldOrder, now, acknowledged = true, before = {
                incoming.countDown()
                check(release.await(5, TimeUnit.SECONDS))
            })
            val older = workers.submit<Boolean> { reconcileWorker().verifyOnce() }
            try {
                assertTrue(incoming.await(5, TimeUnit.SECONDS))
                purchaseBody(submitProof(subject, purchase, "google", proof), 202)
                assertFalse(purchaseWorker().verifyOnce())
                assertEquals(0, count("app.verified_transaction", "user_id", actor))
            } finally {
                release.countDown()
                assertTrue(older.get(10, TimeUnit.SECONDS))
            }
            assertEquals(0, count("app.verified_transaction", "user_id", actor))
            assertEquals("processing", body(call(subject, "$reconcilePath/$operation"))["state"].asText())
            val newOrder = "GPA.${UUID.randomUUID()}"
            storeFixture.google(proof, buyer, product, newOrder, now, acknowledged = true)
            assertTrue(purchaseWorker().verifyOnce())
            assertTrue(reconcileWorker().verifyOnce())
            val confirmed = body(call(subject, "$purchasePath/$purchase"))["result"]["confirmationId"]
            val restored = body(call(subject, "$reconcilePath/$operation"))["items"][0]["confirmationId"]
            assertEquals(confirmed, restored)
            assertEquals(1, count("app.verified_transaction", "user_id", actor))
            assertEquals(0, sql.queryForObject("SELECT count(*) FROM app.verified_transaction WHERE provider_transaction_id=?", Int::class.java, oldOrder))
        } finally {
            release.countDown()
            silenceReconciliation(operation)
            silencePurchaseWork(actor, offer)
        }
    }

    /** 유실된 HTTP 응답은 재조회로 살리고 지연 커밋 실패가 공급자 제공 확인으로 이어지지 않음을 검증한다. */
    @Test
    fun reconciliationRecoversSocketLossAndDeferredCommitBeforeAcknowledging() {
        val (subject, actor) = member()
        val offer = offerFixture("google", "synthetic.google", "member", "monthly")
        val operation = UUID.randomUUID()
        val proof = UUID.randomUUID().toString()
        val product = "synthetic.$offer"
        try {
            val buyer = purchaseBody(purchaseCall(subject, purchaseInput(offer)), 201)["binding"]["obfuscatedAccountId"].asText()
            val payload = reconcileInput(operation, "android", listOf(proof))
            val bytes = payload.encodeToByteArray()
            db.admin().use { blocker ->
                blocker.autoCommit = false
                val pid = lockPurchaseFixture(blocker, "app.app_user", actor)
                java.net.Socket().use { socket ->
                    socket.connect(InetSocketAddress("127.0.0.1", port), 2000)
                    socket.setSoLinger(true, 0)
                    val headers = "POST $reconcilePath HTTP/1.1\r\nHost: 127.0.0.1:$port\r\nAuthorization: Bearer ${token(subject)}\r\n" +
                        "Content-Type: application/json\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n"
                    socket.getOutputStream().apply {
                        write(headers.encodeToByteArray())
                        write(bytes)
                        flush()
                    }
                    awaitPurchaseBlock(pid)
                }
                blocker.commit()
            }
            waitForSharingState("restore survives TCP reset") { count("app.membership_reconciliation_item", "reconciliation_id", operation) == 1 }
            val path = "$reconcilePath/$operation"
            assertEquals("processing", purchaseBody(call(subject, path), 200)["state"].asText())
            error(purchaseCall(subject, purchaseInput(offer, version = 1)), 409, "PURCHASE_IN_PROGRESS")
            val order = "GPA.${UUID.randomUUID()}"
            storeFixture.google(proof, buyer, product, order, Instant.now())
            admin(
                """
                CREATE FUNCTION foundation_fixture.fail_restore_commit() RETURNS trigger LANGUAGE plpgsql AS $$
                BEGIN RAISE EXCEPTION 'synthetic' USING ERRCODE='23514'; END $$;
                CREATE CONSTRAINT TRIGGER fail_restore_commit AFTER INSERT ON app.verified_transaction DEFERRABLE INITIALLY DEFERRED
                  FOR EACH ROW WHEN (NEW.user_id='$actor') EXECUTE FUNCTION foundation_fixture.fail_restore_commit();
                """.trimIndent(),
            )
            try {
                assertTrue(reconcileWorker().verifyOnce())
                val failed = purchaseBody(call(subject, path), 200)
                assertEquals("unknown", failed["items"][0]["state"].asText())
                assertEquals("free", failed["current"]["tier"].asText())
                assertEquals(1, failed["current"]["entitlementVersion"].asInt())
                assertEquals(0, count("app.verified_transaction", "user_id", actor))
                assertEquals(0, count("app.subscription", "user_id", actor))
                assertFalse(purchaseWorker().acknowledgeOnce())
                assertEquals(0, storeFixture.acknowledgements(proof))
            } finally {
                admin("DROP TRIGGER fail_restore_commit ON app.verified_transaction; DROP FUNCTION foundation_fixture.fail_restore_commit()")
            }
            purchaseBody(call(subject, reconcilePath, payload), 202)
            sql.update("UPDATE app.membership_reconciliation_item SET next_attempt_at=clock_timestamp() WHERE reconciliation_id=?", operation)
            assertTrue(reconcileWorker().verifyOnce())
            assertEquals("complete", purchaseBody(call(subject, reconcilePath, payload), 200)["state"].asText())
            assertEquals(1, count("app.verified_transaction", "user_id", actor))
            assertEquals(0, sql.queryForObject("SELECT count(*) FROM app.membership_reconciliation_item WHERE reconciliation_id=? AND proof_ciphertext IS NOT NULL", Int::class.java, operation))
            storeFixture.acknowledgement(proof) { exchange -> exchange.close() }
            assertTrue(purchaseWorker().acknowledgeOnce())
            assertEquals(1, storeFixture.acknowledgements(proof))
            storeFixture.google(proof, buyer, product, order, Instant.now(), acknowledged = true)
            sql.update("UPDATE app.subscription SET ack_next_at=clock_timestamp() WHERE user_id=?", actor)
            assertTrue(purchaseWorker().acknowledgeOnce())
            assertEquals(1, storeFixture.acknowledgements(proof))
            sql.update("UPDATE app.subscription SET normalized_state='revoked' WHERE user_id=?", actor)
            val after = purchaseBody(call(subject, path), 200)
            assertEquals("applied", after["items"][0]["state"].asText())
            assertEquals("free", after["current"]["tier"].asText())
        } finally {
            silenceReconciliation(operation)
            silencePurchaseWork(actor, offer)
        }
    }

    /** 증거 개수 및 바이트 한도와 기본·최대 페이지에서 조회 비용의 항목별 증가가 없는지 확인한다. */
    @Test
    fun reconciliationMeasuresPagesAndProofLimits() {
        val (subject, actor) = member()
        val setup = UUID.randomUUID()
        val operation = UUID.randomUUID()
        val tokens = List(20) { UUID.randomUUID().toString() }
        try {
            error(call(subject, reconcilePath, reconcileInput(operation, "android", tokens + UUID.randomUUID().toString())), 400, "VALIDATION_FAILED")
            error(call(subject, reconcilePath, reconcileInput(operation, "ios", listOf("x".repeat(256 * 1024 + 1)))), 400, "VALIDATION_FAILED")
            error(call(subject, reconcilePath, reconcileInput(operation, "ios", List(9) { "x".repeat(256 * 1024) })), 413, "PAYLOAD_TOO_LARGE")

            purchaseBody(call(subject, reconcilePath, reconcileInput(setup, "android")), 202)
            sql.update(
                """
                INSERT INTO app.subscription(id,user_id,provider,environment,app_identifier,provider_key_digest,provider_key_ciphertext,
                    provider_state,normalized_state,snapshot_digest,verified_at)
                SELECT gen_random_uuid(),?,'google','production','synthetic.google',sha256(uuid_send(gen_random_uuid())),
                    decode('01','hex'),'SYNTHETIC','expired',decode(repeat('00',32),'hex'),clock_timestamp()
                FROM generate_series(1,101)
                """.trimIndent(),
                actor,
            )
            val path = "$reconcilePath/$operation"
            val captured = java.util.concurrent.atomic.AtomicReference<Pair<String, Array<*>>>()
            val costs = linkedMapOf<String, List<Int>>()
            for ((label, input, query, status) in listOf(
                listOf("receive", reconcileInput(operation, "android", tokens), "", "202"),
                listOf("replay", reconcileInput(operation, "android", tokens.reversed()), "", "202"),
                listOf("small", null, "?limit=1", "200"),
                listOf("default", null, "", "200"),
                listOf("maximum", null, "?limit=100", "200"),
            )) {
                val reads = ReadingJdbcObservation.queries.get()
                val writes = ReadingJdbcObservation.updates.get()
                val requests = storeFixture.requests.get()
                val batches = ReadingJdbcObservation.batches.get()
                ReadingJdbcObservation.afterSuccessfulQuery.set { statement, args ->
                    if (statement.contains("AND id>?::uuid ORDER BY id LIMIT ?")) captured.set(statement to (args.last() as Array<*>))
                }
                val response = try {
                    call(subject, if (input == null) path + query else reconcilePath, input)
                } finally {
                    ReadingJdbcObservation.afterSuccessfulQuery.set(null)
                }
                val result = purchaseBody(response, status!!.toInt())
                assertEquals(
                    when (label) {
                        "small" -> 1
                        "maximum" -> 100
                        else -> 20
                    },
                    result["items"].size(),
                )
                assertFalse(result["nextCursor"].isNull)
                costs[checkNotNull(label)] = listOf(
                    ReadingJdbcObservation.queries.get() - reads,
                    ReadingJdbcObservation.updates.get() - writes,
                    storeFixture.requests.get() - requests,
                    response.body().encodeToByteArray().size,
                    ReadingJdbcObservation.batches.get() - batches,
                )
                if (label == "maximum") {
                    val followup = purchaseBody(call(subject, "$path?limit=100&cursor=${result["nextCursor"].asText()}"), 200)
                    assertEquals(21, followup["items"].size())
                    assertTrue(followup["nextCursor"].isNull)
                    assertTrue(result["items"].map { it["id"] }.intersect(followup["items"].map { it["id"] }.toSet()).isEmpty())
                }
            }
            val plan = membershipPlan(checkNotNull(captured.get()), readOnly = true)
            val duePlan = membershipPlan(
                """
                SELECT i.user_id,i.reconciliation_id,i.id FROM app.membership_reconciliation_item i
                JOIN app.membership_account a ON a.user_id=i.user_id
                WHERE i.state IN ('pending','unknown') AND i.next_attempt_at<=CURRENT_TIMESTAMP
                  AND (a.lease_until IS NULL OR a.lease_until<=CURRENT_TIMESTAMP)
                ORDER BY i.next_attempt_at,i.id LIMIT 24
                """.trimIndent() to emptyArray<Any>(),
                readOnly = true,
            )
            assertEquals(costs.getValue("small").take(3), costs.getValue("maximum").take(3))
            assertEquals(listOf(0, 0), costs.getValue("maximum").subList(1, 3))
            assertTrue(costs.getValue("maximum")[3] > costs.getValue("small")[3])
            println("Reconciliation costs reads,writes,provider,bytes,batches=$costs")
            println("Reconciliation page plan $plan")
            println("Reconciliation due plan $duePlan")
        } finally {
            silenceReconciliation(operation)
            silenceReconciliation(setup)
            sql.update("DELETE FROM app.subscription WHERE user_id=?", actor)
        }
    }

    /** 성공한 Google 교체 뒤 알려진 이전 토큰의 오래된 active 응답은 혜택을 복구하지 않는다. */
    @Test
    fun reconciliationPreservesReplacementAndCanceledPending() {
        val (subject, actor) = member()
        val oldOffer = offerFixture("google", "synthetic.google", "member", "monthly")
        val newOffer = offerFixture("google", "synthetic.google", "friend", "annually")
        val old = UUID.randomUUID()
        val replacement = UUID.randomUUID()
        val refresh = UUID.randomUUID()
        val oldToken = UUID.randomUUID().toString()
        val newToken = UUID.randomUUID().toString()
        val canceled = UUID.randomUUID().toString()
        val now = Instant.now()
        try {
            val buyer = purchaseBody(purchaseCall(subject, purchaseInput(oldOffer)), 201)["binding"]["obfuscatedAccountId"].asText()
            storeFixture.google(oldToken, buyer, "synthetic.$oldOffer", "GPA.${UUID.randomUUID()}", now, acknowledged = true)
            storeFixture.google(newToken, null, "synthetic.$newOffer", "GPA.${UUID.randomUUID()}", now, acknowledged = true, predecessor = oldToken)
            storeFixture.google(canceled, buyer, "synthetic.$newOffer", null, now, state = "PENDING_PURCHASE_CANCELED")
            purchaseBody(call(subject, reconcilePath, reconcileInput(old, "android", listOf(oldToken))), 202)
            assertTrue(reconcileWorker().verifyOnce())
            val oldId = UUID.fromString(body(call(subject, "$reconcilePath/$old"))["items"][0]["subscriptionId"].asText())

            purchaseBody(call(subject, reconcilePath, reconcileInput(replacement, "android", listOf(newToken, canceled))), 202)
            repeat(3) { assertTrue(reconcileWorker().verifyOnce()) }
            val changed = purchaseBody(call(subject, "$reconcilePath/$replacement"), 200)
            assertEquals("complete", changed["state"].asText())
            assertTrue(changed["items"].any { it["state"].asText() == "noEntitlement" })
            assertEquals("friend", changed["current"]["tier"].asText())
            assertFalse(changed["current"]["hasMultipleActiveSubscriptions"].asBoolean())
            assertEquals(2, count("app.verified_transaction", "user_id", actor))

            purchaseBody(call(subject, reconcilePath, reconcileInput(refresh, "android")), 202)
            repeat(2) { assertTrue(reconcileWorker().verifyOnce()) }
            val refreshed = purchaseBody(call(subject, "$reconcilePath/$refresh"), 200)
            assertEquals("noEntitlement", refreshed["items"].first { it["subscriptionId"].asText() == oldId.toString() }["state"].asText())
            assertEquals("expired", sql.queryForObject("SELECT normalized_state FROM app.subscription WHERE id=?", String::class.java, oldId))
            assertEquals(2, count("app.verified_transaction", "user_id", actor))
        } finally {
            silenceReconciliation(old)
            silenceReconciliation(replacement)
            silenceReconciliation(refresh)
            silencePurchaseWork(actor, oldOffer)
            silencePurchaseWork(actor, newOffer)
        }
    }

    /** 진행 중 읽기는 부모·항목·현재 자격을 같은 PostgreSQL 스냅샷에서 유지한다. */
    @Test
    fun reconciliationReadKeepsItsSnapshotDuringCommit() {
        val (subject, actor) = member()
        val offer = offerFixture("google", "synthetic.google", "member", "monthly")
        val operation = UUID.randomUUID()
        val storeToken = UUID.randomUUID().toString()
        val arrived = java.util.concurrent.CountDownLatch(1)
        val release = java.util.concurrent.CountDownLatch(1)
        try {
            val buyer = purchaseBody(purchaseCall(subject, purchaseInput(offer)), 201)["binding"]["obfuscatedAccountId"].asText()
            storeFixture.google(storeToken, buyer, "synthetic.$offer", "GPA.${UUID.randomUUID()}", Instant.now(), acknowledged = true)
            val receipt = purchaseBody(call(subject, reconcilePath, reconcileInput(operation, "android", listOf(storeToken))), 202)
            val intercepted = java.util.concurrent.atomic.AtomicBoolean()
            ReadingJdbcObservation.afterSuccessfulQuery.set { statement, _ ->
                if (statement.contains("AS pending") && statement.contains("r.request_fingerprint") && intercepted.compareAndSet(false, true)) {
                    arrived.countDown()
                    check(release.await(5, TimeUnit.SECONDS))
                }
            }
            val result = workers.submit<HttpResponse<String>> { call(subject, "$reconcilePath/$operation") }
            try {
                assertTrue(arrived.await(5, TimeUnit.SECONDS))
                assertTrue(reconcileWorker().verifyOnce())
                assertEquals(1, count("app.verified_transaction", "user_id", actor))
            } finally {
                release.countDown()
                ReadingJdbcObservation.afterSuccessfulQuery.set(null)
            }
            val before = purchaseBody(result.get(8, TimeUnit.SECONDS), 200)
            assertEquals(receipt["version"], before["version"])
            assertEquals("pending", before["items"][0]["state"].asText())
            assertEquals("free", before["current"]["tier"].asText())
            val after = purchaseBody(call(subject, "$reconcilePath/$operation"), 200)
            assertEquals("applied", after["items"][0]["state"].asText())
            assertEquals("member", after["current"]["tier"].asText())
            assertTrue(after["version"].asLong() > before["version"].asLong())
        } finally {
            release.countDown()
            ReadingJdbcObservation.afterSuccessfulQuery.set(null)
            silenceReconciliation(operation)
            silencePurchaseWork(actor, offer)
        }
    }

    /** 제출 당시 서명이 성공이었어도 최신 서명이 철회를 확인하면 경제 거래의 철회를 유지한다. */
    @Test
    fun reconciliationOldAppleProofKeepsSignedRevocation() {
        val (subject, actor) = member()
        val offer = offerFixture("apple", "synthetic.app", "member", "monthly")
        val operation = UUID.randomUUID()
        val series = UUID.randomUUID().toString()
        val order = UUID.randomUUID().toString()
        val now = Instant.now().minusSeconds(5).truncatedTo(ChronoUnit.MILLIS)
        try {
            val prepared = purchaseBody(purchaseCall(subject, purchaseInput(offer)), 201)
            val buyer = UUID.fromString(prepared["binding"]["appAccountToken"].asText())
            val old = storeFixture.apple(series, order, "synthetic.$offer", buyer, now)
            val revoked = storeFixture.apple(series, order, "synthetic.$offer", buyer, now, signedOffset = 2, revoked = now.plusSeconds(1))
            storeFixture.appleStatus(series, revoked, status = 5)
            purchaseBody(call(subject, reconcilePath, reconcileInput(operation, "ios", listOf(old))), 202)
            assertTrue(reconcileWorker().verifyOnce())
            val result = purchaseBody(call(subject, "$reconcilePath/$operation"), 200)
            assertEquals("noEntitlement", result["items"][0]["state"].asText())
            assertEquals("free", result["current"]["tier"].asText())
            assertEquals(1, sql.queryForObject("SELECT count(*) FROM app.verified_transaction WHERE user_id=? AND revoked_at IS NOT NULL", Int::class.java, actor))
        } finally {
            silenceReconciliation(operation)
            silencePurchaseWork(actor, offer)
        }
    }

    /** 복원의 쓰기 호출 예산은 새 청구 횟수와 별개이며 다른 계정에 적용하지 않는다. */
    @Test
    fun reconciliationLimitsSubmissionAndReplayPerAccount() {
        val (subject, _) = member()
        val other = member()
        val clock = context.getBean(ReadingMembershipClock::class.java)
        val instant = Instant.now().truncatedTo(ChronoUnit.MINUTES).plusSeconds(25)
        val id = UUID.randomUUID()
        val original = reconcileInput(id, "android")
        try {
            clock.fixed.set(instant)
            purchaseBody(call(subject, reconcilePath, original), 202)
            repeat(9) { purchaseBody(call(subject, reconcilePath, original), 200) }
            val limited = call(subject, reconcilePath, original)
            error(limited, 429, "RATE_LIMITED", retryAfter = "35")
            purchaseBody(call(other.first, reconcilePath, reconcileInput(UUID.randomUUID(), "android")), 202)
            assertEquals("complete", purchaseBody(call(subject, "$reconcilePath/$id"), 200)["state"].asText())
            clock.fixed.set(instant.plusSeconds(35))
            purchaseBody(call(subject, reconcilePath, original), 200)
        } finally {
            clock.fixed.set(null)
        }
    }

    /** 복원 결과 저장소에서 장애가 나면 본인 읽기 계약의 안전한 503으로 안내한다. */
    @Test
    fun reconciliationGetUsesMembershipUnavailableForDatabaseFailure() {
        val (subject, _) = member()
        val id = UUID.randomUUID()
        val path = "$reconcilePath/$id"
        purchaseBody(call(subject, reconcilePath, reconcileInput(id, "ios")), 202)
        val requests = storeFixture.requests.get()
        admin("REVOKE SELECT ON app.membership_reconciliation_item FROM foundation_runtime")
        try {
            val response = call(subject, path)
            error(response, 503, "MEMBERSHIP_UNAVAILABLE")
            assertEquals("later", mapper.readTree(response.body())["retry"].asText())
        } finally {
            admin("GRANT SELECT ON app.membership_reconciliation_item TO foundation_runtime")
        }
        assertEquals("complete", purchaseBody(call(subject, path), 200)["state"].asText())
        assertEquals(requests, storeFixture.requests.get())
    }

    /** 버전 상한으로 확정을 보류한 복원이 정상 계정의 다음 작업을 계속 가로막지 않게 한다. */
    @Test
    fun reconciliationParksVersionExhaustedItemsWithoutStarvingOtherAccounts() {
        val (blockedSubject, blockedActor) = member()
        val (readySubject, readyActor) = member()
        val offer = offerFixture("google", "synthetic.google", "member", "monthly")
        val blocked = UUID.randomUUID()
        val ready = UUID.randomUUID()
        val blockedProofs = List(20) { UUID.randomUUID().toString() }
        val readyProof = UUID.randomUUID().toString()
        try {
            val buyer = purchaseBody(purchaseCall(readySubject, purchaseInput(offer)), 201)["binding"]["obfuscatedAccountId"].asText()
            purchaseBody(call(blockedSubject, reconcilePath, reconcileInput(blocked, "android", blockedProofs)), 202)
            sql.update(
                """
                INSERT INTO app.membership_reconciliation_item(id,reconciliation_id,user_id,identity_digest,proof_ciphertext,next_attempt_at)
                SELECT gen_random_uuid(),?,?,sha256(uuid_send(gen_random_uuid())),decode('01','hex'),clock_timestamp()
                FROM generate_series(1,4)
                """.trimIndent(),
                blocked,
                blockedActor,
            )
            sql.update("UPDATE app.membership_reconciliation SET version=9007199254740991 WHERE id=?", blocked)
            sql.update("UPDATE app.membership_reconciliation_item SET next_attempt_at=clock_timestamp()-interval '1 minute' WHERE reconciliation_id=?", blocked)
            purchaseBody(call(readySubject, reconcilePath, reconcileInput(ready, "android", listOf(readyProof))), 202)
            storeFixture.google(readyProof, buyer, "synthetic.$offer", "GPA.${UUID.randomUUID()}", Instant.now(), acknowledged = true)
            val before = storeFixture.requests.get()
            assertFalse(reconcileWorker().verifyOnce())
            assertEquals(before, storeFixture.requests.get())
            assertTrue(reconcileWorker().verifyOnce(), "The next account must not be starved by exhausted receipts")
            val last = purchaseBody(call(blockedSubject, "$reconcilePath/$blocked?limit=100"), 200)
            assertEquals(9007199254740991L, last["version"].asLong())
            assertEquals("processing", last["state"].asText())
            assertTrue(last["items"].all { it["state"].asText() == "pending" })
            assertEquals(
                24,
                sql.queryForObject(
                    "SELECT count(*) FROM app.membership_reconciliation_item WHERE reconciliation_id=? AND next_attempt_at IS NULL AND proof_ciphertext IS NOT NULL",
                    Int::class.java,
                    blocked,
                ),
            )
            assertEquals(0, count("app.verified_transaction", "user_id", blockedActor))
            assertEquals("applied", purchaseBody(call(readySubject, "$reconcilePath/$ready"), 200)["items"][0]["state"].asText())
            assertEquals(1, count("app.verified_transaction", "user_id", readyActor))
        } finally {
            silenceReconciliation(blocked)
            silenceReconciliation(ready)
            silencePurchaseWork(readyActor, offer)
        }
    }

    /** 장기 미확정과 연속 실패 임계값은 증거 없이 경보만 남기고 재시도 가능 상태를 보존한다. */
    @Test
    fun reconciliationReportsRetryAgeAndAttemptsWithoutLeakingEvidence() {
        val (subject, actor) = member()
        val operation = UUID.randomUUID()
        val proof = UUID.randomUUID().toString()
        val events = ch.qos.logback.core.read.ListAppender<ch.qos.logback.classic.spi.ILoggingEvent>()
        val logger = org.slf4j.LoggerFactory.getLogger("com.kostolany.server.membership.application.ReconciliationWorkTransactions") as ch.qos.logback.classic.Logger
        events.start()
        logger.addAppender(events)
        try {
            purchaseBody(call(subject, reconcilePath, reconcileInput(operation, "android", listOf(proof))), 202)
            storeFixture.googleFailure(proof, 503)
            sql.update("UPDATE app.membership_reconciliation_item SET attempts=9 WHERE reconciliation_id=?", operation)
            assertTrue(reconcileWorker().verifyOnce())
            assertEquals(1, sql.queryForObject("SELECT attempts FROM app.membership_reconciliation_item WHERE reconciliation_id=?", Int::class.java, operation))
            assertTrue(events.list.none { it.level == ch.qos.logback.classic.Level.WARN })
            sql.update("UPDATE app.membership_reconciliation_item SET attempts=9,next_attempt_at=clock_timestamp() WHERE reconciliation_id=?", operation)
            assertTrue(reconcileWorker().verifyOnce())
            assertEquals(1, events.list.count { it.level == ch.qos.logback.classic.Level.WARN && it.formattedMessage.contains("consecutiveFailures=10") })
            sql.update(
                "UPDATE app.membership_reconciliation_item SET attempts=0,created_at=clock_timestamp()-interval '61 minutes',next_attempt_at=clock_timestamp() WHERE reconciliation_id=?",
                operation,
            )
            assertTrue(reconcileWorker().verifyOnce())
            assertEquals(1, events.list.count { it.level == ch.qos.logback.classic.Level.WARN && it.formattedMessage.contains("consecutiveFailures=1 ") })
            assertTrue(events.list.none { it.formattedMessage.contains(proof) })
            val view = purchaseBody(call(subject, "$reconcilePath/$operation"), 200)
            assertEquals("unknown", view["items"][0]["state"].asText())
            assertTrue(view["nextPollAfterSeconds"].isInt)
            assertEquals(0, count("app.verified_transaction", "user_id", actor))
        } finally {
            logger.detachAppender(events)
            events.stop()
            silenceReconciliation(operation)
        }
    }

    /** 구매 재조회 실패의 연속 횟수와 장기 미확정 경보는 증거와 종결 상태를 노출하거나 바꾸지 않는다. */
    @Test
    fun purchaseVerificationReportsRetryAgeAndAttemptsWithoutLeakingEvidence() {
        val (subject, actor) = member()
        val offer = offerFixture("google", "synthetic.google", "member", "monthly")
        val operation = UUID.randomUUID()
        val proof = UUID.randomUUID().toString()
        val events = ch.qos.logback.core.read.ListAppender<ch.qos.logback.classic.spi.ILoggingEvent>()
        val logger = org.slf4j.LoggerFactory.getLogger("com.kostolany.server.membership.application.PurchaseVerificationTransactions") as ch.qos.logback.classic.Logger
        events.start()
        logger.addAppender(events)
        try {
            purchaseBody(purchaseCall(subject, purchaseInput(offer, operation)), 201)
            purchaseBody(submitProof(subject, operation, "google", proof), 202)
            storeFixture.googleFailure(proof, 503)
            sql.update("UPDATE app.purchase_operation SET attempts=9 WHERE id=?", operation)
            assertTrue(purchaseWorker().verifyOnce())
            assertEquals(1, sql.queryForObject("SELECT attempts FROM app.purchase_operation WHERE id=?", Int::class.java, operation))
            assertTrue(events.list.none { it.level == ch.qos.logback.classic.Level.WARN })
            sql.update("UPDATE app.purchase_operation SET attempts=9,next_attempt_at=clock_timestamp() WHERE id=?", operation)
            assertTrue(purchaseWorker().verifyOnce())
            assertEquals(1, events.list.count { it.level == ch.qos.logback.classic.Level.WARN && it.formattedMessage.contains("consecutiveFailures=10") })
            sql.update("UPDATE app.purchase_operation SET attempts=0,created_at=clock_timestamp()-interval '61 minutes',next_attempt_at=clock_timestamp() WHERE id=?", operation)
            assertTrue(purchaseWorker().verifyOnce())
            assertEquals(1, events.list.count { it.level == ch.qos.logback.classic.Level.WARN && it.formattedMessage.contains("consecutiveFailures=1 ") })
            assertTrue(events.list.none { it.formattedMessage.contains(proof) })
            val view = purchaseBody(call(subject, "$purchasePath/$operation"), 200)
            assertEquals("unknown", view["state"].asText())
            assertTrue(view["nextPollAfterSeconds"].isInt)
            assertEquals(0, count("app.verified_transaction", "user_id", actor))
        } finally {
            logger.detachAppender(events)
            events.stop()
            silencePurchaseWork(actor, offer)
        }
    }

    /** 상한 구매 의도가 후보 창을 독점하지 않고 원문과 현재 결과를 보존한 채 다른 계정을 진행시킨다. */
    @Test
    fun purchaseVerificationParksExhaustedVersionsWithoutStarvingOtherAccounts() {
        val blocked = member()
        val ready = member()
        val offer = offerFixture("google", "synthetic.google", "member", "monthly")
        val blockedOperation = UUID.randomUUID()
        val readyOperation = UUID.randomUUID()
        val token = UUID.randomUUID().toString()
        try {
            purchaseBody(purchaseCall(blocked.first, purchaseInput(offer, blockedOperation)), 201)
            purchaseBody(submitProof(blocked.first, blockedOperation, "google", UUID.randomUUID().toString()), 202)
            // 복제 암호문은 해독 성공의 fixture가 아니며 상한 작업이 외부 검증 전에 멈추는지만 확인한다.
            sql.update(
                """
                INSERT INTO app.purchase_operation(id,user_id,offer_id,request_fingerprint,expected_entitlement_version,
                  state,displayed_currency,displayed_amount,display_locale,storefront,proof_digest,proof_ciphertext,version,next_attempt_at)
                SELECT gen_random_uuid(),user_id,offer_id,request_fingerprint,expected_entitlement_version,
                  state,displayed_currency,displayed_amount,display_locale,storefront,proof_digest,proof_ciphertext,9007199254740991,
                  clock_timestamp()-interval '1 minute' FROM app.purchase_operation CROSS JOIN generate_series(1,23) WHERE id=?
                """.trimIndent(),
                blockedOperation,
            )
            sql.update("UPDATE app.purchase_operation SET version=9007199254740991,next_attempt_at=clock_timestamp()-interval '1 minute' WHERE user_id=?", blocked.second)
            val prepared = purchaseBody(purchaseCall(ready.first, purchaseInput(offer, readyOperation)), 201)
            val buyer = prepared["binding"]["obfuscatedAccountId"].asText()
            purchaseBody(submitProof(ready.first, readyOperation, "google", token), 202)
            storeFixture.google(token, buyer, "synthetic.$offer", "GPA.${UUID.randomUUID()}", Instant.now(), acknowledged = true)
            val before = storeFixture.requests.get()
            assertFalse(purchaseWorker().verifyOnce())
            assertEquals(before, storeFixture.requests.get())
            assertTrue(purchaseWorker().verifyOnce(), "Exhausted purchase versions must not starve the next account")
            assertEquals(
                24,
                sql.queryForObject(
                    """
                    SELECT count(*) FROM app.purchase_operation WHERE user_id=? AND state='verifying' AND version=9007199254740991
                      AND next_attempt_at IS NULL AND lease_token IS NULL AND lease_until IS NULL AND proof_ciphertext IS NOT NULL
                      AND last_error_code='VERSION_EXHAUSTED'
                    """.trimIndent(),
                    Int::class.java,
                    blocked.second,
                ),
            )
            assertEquals(0, count("app.verified_transaction", "user_id", blocked.second))
            assertEquals(1, sql.queryForObject("SELECT entitlement_version FROM app.membership_account WHERE user_id=?", Int::class.java, blocked.second))
            assertEquals("verifying", purchaseBody(call(blocked.first, "$purchasePath/$blockedOperation"), 200)["state"].asText())
            assertEquals("confirmed", purchaseBody(call(ready.first, "$purchasePath/$readyOperation"), 200)["state"].asText())
            assertEquals(1, count("app.verified_transaction", "user_id", ready.second))
        } finally {
            silencePurchaseWork(blocked.second, offer)
            silencePurchaseWork(ready.second, offer)
        }
    }

    /** Apple의 검증된 원래 주문을 같은 서명 재제출 및 별도 의도에도 한 번만 확정한다. */
    @Test
    fun purchaseVerificationRecoversAppleOrderAndHistoricalResult() {
        val owner = member()
        val outsider = member()
        val offer = offerFixture("apple", "synthetic.app", "member", "monthly")
        val first = UUID.randomUUID()
        val second = UUID.randomUUID()
        val now = Instant.now().truncatedTo(ChronoUnit.MILLIS)
        val plan = "synthetic.$offer"
        val original = UUID.randomUUID().toString()
        val order = UUID.randomUUID().toString()
        try {
            val prepared = purchaseBody(purchaseCall(owner.first, purchaseInput(offer, first, amount = "0.99")), 201)
            val buyer = UUID.fromString(prepared["binding"]["appAccountToken"].asText())
            purchaseBody(purchaseCall(owner.first, purchaseInput(offer, second, version = 1)), 201)
            val proof = storeFixture.apple(original, order, plan, buyer, now)
            val resign = storeFixture.apple(original, order, plan, buyer, now, signedOffset = 1)
            val untrusted = storeFixture.apple(original, order, plan, buyer, now, untrusted = true)
            observeVerification("reject", { submitProof(owner.first, first, "apple", untrusted) }) { error(it, 400, "PROOF_INVALID") }
            error(submitProof(owner.first, first, "apple", storeFixture.apple(original, order, plan, buyer, now, environment = "Sandbox")), 409, "PURCHASE_PRODUCT_MISMATCH")
            error(submitProof(owner.first, first, "apple", storeFixture.apple(original, order, plan, buyer, now, app = "another.app")), 409, "PURCHASE_PRODUCT_MISMATCH")
            error(submitProof(outsider.first, first, "apple", proof), 404, "RESOURCE_NOT_FOUND")
            error(call(outsider.first, "$purchasePath/$first"), 404, "RESOURCE_NOT_FOUND")
            assertEquals("prepared", body(call(owner.first, "$purchasePath/$first"))["state"].asText())

            val accepted = observeVerification("receipt", { submitProof(owner.first, first, "apple", proof) }) { purchaseBody(it, 202) }
            val acceptedAgain = purchaseBody(submitProof(owner.first, first, "apple", resign), 202)
            assertEquals("verifying", accepted["state"].asText())
            assertEquals(accepted["version"], acceptedAgain["version"])
            assertEquals("free", accepted["current"]["tier"].asText())
            assertTrue(accepted["result"].isNull)
            error(submitProof(owner.first, first, "apple", storeFixture.apple(original, UUID.randomUUID().toString(), plan, buyer, now)), 409, "OPERATION_CONFLICT")
            val sealed = sql.queryForObject("SELECT proof_ciphertext FROM app.purchase_operation WHERE id=?", ByteArray::class.java, first)!!
            assertFalse(sealed.contentEquals(proof.encodeToByteArray()))
            assertEquals(1, sealed[0].toInt())
            storeFixture.appleStatus(original, proof)
            observeVerification("apply", { purchaseWorker().verifyOnce() }, ::assertTrue)
            val confirmed = body(call(owner.first, "$purchasePath/$first"))
            assertEquals("confirmed", confirmed["state"].asText())
            assertEquals("member", confirmed["current"]["tier"].asText())
            assertEquals(first.toString(), confirmed["result"]["requestId"].asText())
            assertEquals(0, sql.queryForObject("SELECT count(*) FROM app.purchase_operation WHERE id=? AND proof_ciphertext IS NOT NULL", Int::class.java, first))
            val counts = sql.queryForMap("SELECT amount,currency,amount_source FROM app.verified_transaction WHERE user_id=?", owner.second)
            assertEquals(0, (counts["amount"] as java.math.BigDecimal).compareTo(java.math.BigDecimal("6.980")))
            assertEquals("appleTransaction", counts["amount_source"])
            assertEquals("SGD", counts["currency"])

            purchaseBody(submitProof(owner.first, second, "apple", resign), 202)
            assertTrue(purchaseWorker().verifyOnce())
            val recovered = observeVerification("replay", { submitProof(owner.first, second, "apple", resign) }) { purchaseBody(it, 200) }
            assertEquals(confirmed["result"], recovered["result"])
            assertEquals(confirmed["current"]["entitlementVersion"], recovered["current"]["entitlementVersion"])
            assertEquals(1, count("app.verified_transaction", "user_id", owner.second))
            assertEquals(1, count("app.subscription", "user_id", owner.second))

            sql.update("UPDATE app.subscription SET normalized_state='revoked' WHERE user_id=?", owner.second)
            val before = storeFixture.requests.get()
            val historical = observePurchaseGet(owner.first, first)
            assertEquals("free", historical["current"]["tier"].asText())
            assertEquals(confirmed["result"], historical["result"])
            assertEquals(confirmed["version"], historical["version"])
            assertFalse(historical.has("binding"))
            assertEquals(before, storeFixture.requests.get())
        } finally {
            silencePurchaseWork(owner.second, offer)
        }
    }

    /** 확인 통지의 불명·경과 기한과 공급자 실패를 경보하되 원래 제공 결과를 되돌리지 않는다. */
    @Test
    fun purchaseAcknowledgementReportsUnknownDeadlineAndProviderFailure() {
        val (subject, actor) = member()
        val offer = offerFixture("google", "synthetic.google", "member", "monthly")
        val operation = UUID.randomUUID()
        val proof = UUID.randomUUID().toString()
        val order = "GPA.${UUID.randomUUID()}"
        val now = Instant.now()
        val events = ch.qos.logback.core.read.ListAppender<ch.qos.logback.classic.spi.ILoggingEvent>()
        val logger = org.slf4j.LoggerFactory.getLogger("com.kostolany.server.membership") as ch.qos.logback.classic.Logger
        events.start()
        logger.addAppender(events)
        try {
            val prepared = purchaseBody(purchaseCall(subject, purchaseInput(offer, operation)), 201)
            val buyer = prepared["binding"]["obfuscatedAccountId"].asText()
            storeFixture.google(proof, buyer, "synthetic.$offer", order, now)
            purchaseBody(submitProof(subject, operation, "google", proof), 202)
            assertTrue(purchaseWorker().verifyOnce())
            sql.update("UPDATE app.subscription SET ack_due_at=NULL WHERE user_id=?", actor)
            storeFixture.googleFailure(proof, 503)
            assertTrue(purchaseWorker().acknowledgeOnce())
            assertTrue(events.list.any { it.level == ch.qos.logback.classic.Level.WARN && it.formattedMessage.contains("ACK_DEADLINE_UNKNOWN") })
            assertTrue(events.list.any { it.level == ch.qos.logback.classic.Level.WARN && it.formattedMessage.contains("code=PROVIDER_UNAVAILABLE") })
            assertEquals("unknown", sql.queryForObject("SELECT ack_state FROM app.subscription WHERE user_id=?", String::class.java, actor))
            assertEquals(0, storeFixture.acknowledgements(proof))
            storeFixture.google(proof, buyer, "synthetic.$offer", order, now, acknowledged = true)
            sql.update("UPDATE app.subscription SET ack_due_at=clock_timestamp()-interval '1 second',ack_next_at=clock_timestamp() WHERE user_id=?", actor)
            assertTrue(purchaseWorker().acknowledgeOnce())
            assertTrue(events.list.any { it.level == ch.qos.logback.classic.Level.WARN && it.formattedMessage.contains("ACK_DEADLINE_ELAPSED") })
            assertEquals("acknowledged", sql.queryForObject("SELECT ack_state FROM app.subscription WHERE user_id=?", String::class.java, actor))
            assertEquals(0, storeFixture.acknowledgements(proof))
            assertEquals("confirmed", purchaseBody(call(subject, "$purchasePath/$operation"), 200)["state"].asText())
            assertTrue(events.list.none { it.formattedMessage.contains(proof) || it.formattedMessage.contains(buyer) })
        } finally {
            logger.detachAppender(events)
            events.stop()
            silencePurchaseWork(actor, offer)
        }
    }

    /** Google 대기에는 혜택이 없고 제공 커밋 뒤의 유실은 기존 토큰 상태로 확인한다. */
    @Test
    fun purchaseVerificationGooglePendingAndAcknowledgementRecovery() {
        val owner = member()
        val outsider = member()
        val offer = offerFixture("google", "synthetic.google", "member", "monthly")
        val operation = UUID.randomUUID()
        val copied = UUID.randomUUID()
        val token = UUID.randomUUID().toString()
        val order = UUID.randomUUID().toString()
        val plan = "synthetic.$offer"
        val now = Instant.now().truncatedTo(ChronoUnit.MILLIS)
        try {
            val prepared = purchaseBody(purchaseCall(owner.first, purchaseInput(offer, operation)), 201)
            val buyer = prepared["binding"]["obfuscatedAccountId"].asText()
            purchaseBody(purchaseCall(outsider.first, purchaseInput(offer, copied)), 201)
            storeFixture.google(token, buyer, plan, null, now, state = "PENDING")
            purchaseBody(submitProof(owner.first, operation, "google", token), 202)
            assertTrue(purchaseWorker().verifyOnce())
            val pending = body(call(owner.first, "$purchasePath/$operation"))
            assertEquals("pending", pending["state"].asText())
            assertEquals("free", pending["current"]["tier"].asText())
            assertEquals("processing", pending["current"]["refreshStatus"].asText())
            assertEquals(0, count("app.verified_transaction", "user_id", owner.second))
            assertEquals(0, storeFixture.acknowledgements(token))
            assertFalse(purchaseWorker().acknowledgeOnce())
            assertTrue(pending["result"].isNull)
            error(purchaseCall(owner.first, purchaseInput(offer, version = 1)), 409, "PURCHASE_IN_PROGRESS")

            storeFixture.google(token, buyer, plan, order, now)
            duePurchase(operation)
            assertTrue(purchaseWorker().verifyOnce())
            val confirmed = body(call(owner.first, "$purchasePath/$operation"))
            assertEquals("confirmed", confirmed["state"].asText())
            assertEquals("member", confirmed["current"]["tier"].asText())
            assertEquals(0, storeFixture.acknowledgements(token))
            assertEquals(1, count("app.verified_transaction", "user_id", owner.second))
            assertEquals(0, sql.queryForObject("SELECT count(*) FROM app.verified_transaction WHERE user_id=? AND (amount IS NOT NULL OR purchased_at IS NOT NULL)", Int::class.java, owner.second))

            storeFixture.google(token, "inconsistent-account", plan, order, now)
            assertTrue(purchaseWorker().acknowledgeOnce())
            assertEquals(0, storeFixture.acknowledgements(token))
            assertEquals("unknown", sql.queryForObject("SELECT ack_state FROM app.subscription WHERE user_id=?", String::class.java, owner.second))
            sql.update("UPDATE app.subscription SET ack_next_at=clock_timestamp() WHERE user_id=?", owner.second)
            storeFixture.google(token, buyer, plan, order, now)
            storeFixture.acknowledgement(token) { exchange ->
                check(count("app.verified_transaction", "user_id", owner.second) == 1)
                check(sql.queryForObject("SELECT state FROM app.purchase_operation WHERE id=?", String::class.java, operation) == "confirmed")
                storeFixture.google(token, buyer, plan, order, now, acknowledged = true)
                exchange.close()
            }
            assertTrue(purchaseWorker().acknowledgeOnce())
            assertEquals(1, storeFixture.acknowledgements(token))
            assertEquals("unknown", sql.queryForObject("SELECT ack_state FROM app.subscription WHERE user_id=?", String::class.java, owner.second))
            sql.update("UPDATE app.subscription SET ack_next_at=clock_timestamp() WHERE user_id=?", owner.second)
            assertTrue(purchaseWorker().acknowledgeOnce())
            assertEquals(1, storeFixture.acknowledgements(token))
            assertEquals("acknowledged", sql.queryForObject("SELECT ack_state FROM app.subscription WHERE user_id=?", String::class.java, owner.second))

            purchaseBody(submitProof(outsider.first, copied, "google", token), 202)
            assertTrue(purchaseWorker().verifyOnce())
            val rejected = purchaseBody(submitProof(outsider.first, copied, "google", token), 200)
            assertEquals("rejected", rejected["state"].asText())
            assertEquals("PURCHASE_ACCOUNT_MISMATCH", rejected["rejectionCode"].asText())
            assertTrue(rejected["result"].isNull)
            assertEquals(0, count("app.subscription", "user_id", outsider.second))
            assertEquals(confirmed["result"], body(call(owner.first, "$purchasePath/$operation"))["result"])
        } finally {
            silencePurchaseWork(outsider.second, offer)
            silencePurchaseWork(owner.second, offer)
        }
    }

    /** Google 상태 조회 도중 새 증거가 접수되면 이전 작업은 확인 통지를 보낼 수 없다. */
    @Test
    fun purchaseVerificationChecksAcknowledgementGenerationBeforeSend() {
        val owner = member()
        val offer = offerFixture("google", "synthetic.google", "member", "monthly")
        val first = UUID.randomUUID()
        val second = UUID.randomUUID()
        val token = UUID.randomUUID().toString()
        val order = UUID.randomUUID().toString()
        val plan = "synthetic.$offer"
        val now = Instant.now().truncatedTo(ChronoUnit.MILLIS)
        val entered = java.util.concurrent.CountDownLatch(1)
        val release = java.util.concurrent.CountDownLatch(1)
        try {
            val prepared = purchaseBody(purchaseCall(owner.first, purchaseInput(offer, first)), 201)
            val buyer = prepared["binding"]["obfuscatedAccountId"].asText()
            purchaseBody(purchaseCall(owner.first, purchaseInput(offer, second, version = 1)), 201)
            storeFixture.google(token, buyer, plan, order, now)
            purchaseBody(submitProof(owner.first, first, "google", token), 202)
            assertTrue(purchaseWorker().verifyOnce())
            assertEquals("confirmed", body(call(owner.first, "$purchasePath/$first"))["state"].asText())
            storeFixture.google(token, buyer, plan, order, now, before = {
                entered.countDown()
                check(release.await(5, TimeUnit.SECONDS))
            })
            storeFixture.acknowledgement(token) { exchange -> exchange.sendResponseHeaders(204, -1) }
            val previous = workers.submit<Boolean> { purchaseWorker().acknowledgeOnce() }
            try {
                assertTrue(entered.await(5, TimeUnit.SECONDS))
                purchaseBody(submitProof(owner.first, second, "google", UUID.randomUUID().toString()), 202)
            } finally {
                release.countDown()
                assertTrue(previous.get(10, TimeUnit.SECONDS))
            }
            assertEquals(0, storeFixture.acknowledgements(token))
            assertTrue(purchaseWorker().acknowledgeOnce())
            assertEquals(1, storeFixture.acknowledgements(token))
            assertEquals("acknowledged", sql.queryForObject("SELECT ack_state FROM app.subscription WHERE user_id=?", String::class.java, owner.second))
        } finally {
            release.countDown()
            silencePurchaseWork(owner.second, offer)
        }
    }

    /** 공급자가 조금씩 응답해도 전체 호출 시간 제한 뒤 구매 상태는 미확정으로 남는다. */
    @Test
    fun purchaseVerificationBoundsProviderBodyDeadline() {
        val owner = member()
        val offer = offerFixture("google", "synthetic.google", "member", "monthly")
        val id = UUID.randomUUID()
        val token = UUID.randomUUID().toString()
        val entered = java.util.concurrent.CountDownLatch(1)
        val release = java.util.concurrent.CountDownLatch(1)
        try {
            purchaseBody(purchaseCall(owner.first, purchaseInput(offer, id)), 201)
            storeFixture.googleTrickle(token, entered, release)
            purchaseBody(submitProof(owner.first, id, "google", token), 202)
            val running = workers.submit<Boolean> { purchaseWorker().verifyOnce() }
            try {
                assertTrue(entered.await(5, TimeUnit.SECONDS))
                assertTrue(running.get(13, TimeUnit.SECONDS))
                val result = body(call(owner.first, "$purchasePath/$id"))
                assertEquals("unknown", result["state"].asText())
                assertEquals("free", result["current"]["tier"].asText())
                assertEquals("PROVIDER_UNAVAILABLE", sql.queryForObject("SELECT last_error_code FROM app.purchase_operation WHERE id=?", String::class.java, id))
                assertEquals(0, count("app.verified_transaction", "user_id", owner.second))
            } finally {
                release.countDown()
                assertTrue(running.get(5, TimeUnit.SECONDS))
            }
        } finally {
            release.countDown()
            silencePurchaseWork(owner.second, offer)
        }
    }

    /** 공급자가 종료한 토큰은 재조회 중단 표식을 남기고 이전 권리와 결과를 보존한다. */
    @Test
    fun purchaseVerificationStopsUnavailableGoogleTokenPolling() {
        val owner = member()
        val offer = offerFixture("google", "synthetic.google", "member", "monthly")
        val first = UUID.randomUUID()
        val followup = UUID.randomUUID()
        val token = UUID.randomUUID().toString()
        try {
            val prepared = purchaseBody(purchaseCall(owner.first, purchaseInput(offer, first)), 201)
            val buyer = prepared["binding"]["obfuscatedAccountId"].asText()
            purchaseBody(purchaseCall(owner.first, purchaseInput(offer, followup, version = 1)), 201)
            storeFixture.google(token, buyer, "synthetic.$offer", UUID.randomUUID().toString(), Instant.now())
            purchaseBody(submitProof(owner.first, first, "google", token), 202)
            assertTrue(purchaseWorker().verifyOnce())
            val confirmed = body(call(owner.first, "$purchasePath/$first"))
            storeFixture.googleFailure(token, 410)
            purchaseBody(submitProof(owner.first, followup, "google", token), 202)
            assertTrue(purchaseWorker().verifyOnce())
            val retrying = body(call(owner.first, "$purchasePath/$followup"))
            assertEquals(10, retrying["nextPollAfterSeconds"].asInt())
            assertEquals(0, sql.queryForObject("SELECT count(*) FROM app.subscription WHERE user_id=? AND query_unavailable_at IS NOT NULL", Int::class.java, owner.second))
            storeFixture.googleFailure(token, 410, reason = "subscriptionNoLongerAvailable")
            duePurchase(followup)
            assertTrue(purchaseWorker().verifyOnce())
            val unresolved = body(call(owner.first, "$purchasePath/$followup"))
            assertEquals("unknown", unresolved["state"].asText())
            assertTrue(unresolved["nextPollAfterSeconds"].isNull)
            assertEquals(retrying["version"].asLong() + 1L, unresolved["version"].asLong())
            assertEquals(retrying["current"]["entitlementVersion"], unresolved["current"]["entitlementVersion"])
            assertEquals("member", unresolved["current"]["tier"].asText())
            assertEquals(confirmed["result"], body(call(owner.first, "$purchasePath/$first"))["result"])
            assertEquals(1, sql.queryForObject("SELECT count(*) FROM app.subscription WHERE user_id=? AND query_unavailable_at IS NOT NULL", Int::class.java, owner.second))
            assertEquals(1, sql.queryForObject("SELECT count(*) FROM app.purchase_operation WHERE id=? AND proof_ciphertext IS NOT NULL AND next_attempt_at IS NULL", Int::class.java, followup))
            val seen = storeFixture.requests.get()
            assertFalse(purchaseWorker().verifyOnce())
            assertFalse(purchaseWorker().acknowledgeOnce())
            assertEquals(seen, storeFixture.requests.get())
        } finally {
            silencePurchaseWork(owner.second, offer)
        }
    }

    /** 나중에 발효되는 Google 항목은 현재 플랜과 거래가 달라 예약으로만 표시한다. */
    @Test
    fun purchaseVerificationSeparatesScheduledAndCurrentItems() {
        val owner = member()
        val currentOffer = offerFixture("google", "synthetic.google", "member", "monthly")
        val replacement = offerFixture("google", "synthetic.google", "friend", "annually")
        val operation = UUID.randomUUID()
        val token = UUID.randomUUID().toString()
        val oldOrder = UUID.randomUUID().toString()
        val now = Instant.now().truncatedTo(ChronoUnit.MILLIS)
        try {
            val prepared = purchaseBody(purchaseCall(owner.first, purchaseInput(replacement, operation)), 201)
            val buyer = prepared["binding"]["obfuscatedAccountId"].asText()
            storeFixture.google(
                token,
                buyer,
                "synthetic.$currentOffer",
                oldOrder,
                now,
                acknowledged = true,
                deferred = "synthetic.$replacement",
                replacement = "synthetic.$replacement",
            )
            purchaseBody(submitProof(owner.first, operation, "google", token), 202)
            assertTrue(purchaseWorker().verifyOnce())
            val scheduled = body(call(owner.first, "$purchasePath/$operation"))
            assertEquals("scheduled", scheduled["state"].asText())
            assertEquals("member", scheduled["current"]["tier"].asText())
            assertEquals("friend", scheduled["scheduledChange"]["tier"].asText())
            assertFalse(scheduled["current"]["capabilities"]["friendLinkForOthers"].asBoolean())
            assertTrue(scheduled["result"].isNull)
            assertEquals(1, count("app.verified_transaction", "user_id", owner.second))

            val later = now.plusSeconds(90_000)
            storeFixture.google(
                token, buyer, "synthetic.$currentOffer", oldOrder, now, acknowledged = true,
                deferred = "synthetic.$replacement", replacement = "synthetic.$replacement", expires = later,
            )
            duePurchase(operation)
            assertTrue(purchaseWorker().verifyOnce())
            val rescheduled = body(call(owner.first, "$purchasePath/$operation"))
            assertEquals("scheduled", rescheduled["state"].asText())
            assertEquals(later, Instant.parse(rescheduled["scheduledChange"]["effectiveAt"].asText()))
            assertEquals(scheduled["version"].asLong() + 1L, rescheduled["version"].asLong())
            assertEquals(1, count("app.verified_transaction", "user_id", owner.second))

            storeFixture.google(token, buyer, "synthetic.$replacement", UUID.randomUUID().toString(), now, acknowledged = true)
            duePurchase(operation)
            assertTrue(purchaseWorker().verifyOnce())
            val confirmed = body(call(owner.first, "$purchasePath/$operation"))
            assertEquals("confirmed", confirmed["state"].asText())
            assertEquals("friend", confirmed["current"]["tier"].asText())
            assertTrue(confirmed["scheduledChange"].isNull)
            assertTrue(confirmed["current"]["capabilities"]["friendLinkForOthers"].asBoolean())
            assertEquals(2, count("app.verified_transaction", "user_id", owner.second))
            assertEquals(0, storeFixture.acknowledgements(token))
        } finally {
            silencePurchaseWork(owner.second, currentOffer)
            silencePurchaseWork(owner.second, replacement)
        }
    }

    /** 이전 Google 토큰의 같은 주문은 이전 구독에 두고 새 항목의 발효 뒤에만 효력을 교체한다. */
    @Test
    fun purchaseVerificationKeepsLinkedOrderAndAcknowledgesDeferredTokenOnce() {
        val owner = member()
        val currentOffer = offerFixture("google", "synthetic.google", "member", "monthly")
        val replacement = offerFixture("google", "synthetic.google", "friend", "annually")
        val older = UUID.randomUUID()
        val operation = UUID.randomUUID()
        val priorToken = UUID.randomUUID().toString()
        val newToken = UUID.randomUUID().toString()
        val oldOrder = UUID.randomUUID().toString()
        val now = Instant.now().truncatedTo(ChronoUnit.MILLIS)
        try {
            val prepared = purchaseBody(purchaseCall(owner.first, purchaseInput(currentOffer, older)), 201)
            val buyer = prepared["binding"]["obfuscatedAccountId"].asText()
            purchaseBody(purchaseCall(owner.first, purchaseInput(replacement, operation, version = 1)), 201)
            storeFixture.google(priorToken, buyer, "synthetic.$currentOffer", oldOrder, now, acknowledged = true)
            purchaseBody(submitProof(owner.first, older, "google", priorToken), 202)
            assertTrue(purchaseWorker().verifyOnce())
            val previous = body(call(owner.first, "$purchasePath/$older"))
            val oldSubscription = previous["current"]["currentPlan"]["subscriptionId"].asText()

            storeFixture.google(
                newToken,
                null,
                "synthetic.$currentOffer",
                oldOrder,
                now,
                deferred = "synthetic.$replacement",
                replacement = "synthetic.$replacement",
                predecessor = priorToken,
            )
            purchaseBody(submitProof(owner.first, operation, "google", newToken), 202)
            assertTrue(purchaseWorker().verifyOnce())
            val deferred = body(call(owner.first, "$purchasePath/$operation"))
            assertEquals("scheduled", deferred["state"].asText())
            assertEquals(oldSubscription, deferred["current"]["currentPlan"]["subscriptionId"].asText())
            assertEquals("member", deferred["current"]["tier"].asText())
            assertEquals(1, count("app.verified_transaction", "user_id", owner.second))
            assertEquals(0, storeFixture.acknowledgements(newToken))
            storeFixture.acknowledgement(newToken) { exchange -> exchange.sendResponseHeaders(204, -1) }
            assertTrue(purchaseWorker().acknowledgeOnce())
            assertEquals(1, storeFixture.acknowledgements(newToken))

            storeFixture.google(
                newToken,
                null,
                "synthetic.$replacement",
                UUID.randomUUID().toString(),
                now,
                predecessor = priorToken,
                previous = "synthetic.$currentOffer" to oldOrder,
            )
            duePurchase(operation)
            assertTrue(purchaseWorker().verifyOnce())
            val activated = body(call(owner.first, "$purchasePath/$operation"))
            assertEquals("confirmed", activated["state"].asText())
            assertEquals("friend", activated["current"]["tier"].asText())
            assertFalse(activated["current"]["hasMultipleActiveSubscriptions"].asBoolean())
            assertEquals("expired", sql.queryForObject("SELECT normalized_state FROM app.subscription WHERE id=?", String::class.java, UUID.fromString(oldSubscription)))
            assertEquals(previous["result"], body(call(owner.first, "$purchasePath/$older"))["result"])
            assertEquals(2, count("app.verified_transaction", "user_id", owner.second))
            assertFalse(purchaseWorker().acknowledgeOnce())
            assertEquals(1, storeFixture.acknowledgements(newToken))
        } finally {
            silencePurchaseWork(owner.second, currentOffer)
            silencePurchaseWork(owner.second, replacement)
        }
    }

    /** 실제 공급자 읽기 시간 초과와 5xx가 기존 타 스토어의 확인된 권리를 지우지 않는다. */
    @Test
    fun purchaseVerificationPreservesOtherStoreDuringTimeoutAndServerFailure() {
        val owner = member()
        val offer = offerFixture("google", "synthetic.google", "member", "monthly")
        val operation = UUID.randomUUID()
        val token = UUID.randomUUID().toString()
        val now = Instant.now().truncatedTo(ChronoUnit.MILLIS)
        val entered = java.util.concurrent.CountDownLatch(1)
        val release = java.util.concurrent.CountDownLatch(1)
        try {
            val prepared = purchaseBody(purchaseCall(owner.first, purchaseInput(offer, operation)), 201)
            val buyer = prepared["binding"]["obfuscatedAccountId"].asText()
            shareEntitlement(owner.second, "friend")
            storeFixture.google(token, buyer, "synthetic.$offer", UUID.randomUUID().toString(), now, acknowledged = true, before = {
                entered.countDown()
                check(release.await(15, TimeUnit.SECONDS))
            })
            purchaseBody(submitProof(owner.first, operation, "google", token), 202)
            val timeout = workers.submit<Boolean> { purchaseWorker().verifyOnce() }
            try {
                assertTrue(entered.await(5, TimeUnit.SECONDS))
                assertTrue(timeout.get(13, TimeUnit.SECONDS))
            } finally {
                release.countDown()
            }
            val unknown = body(call(owner.first, "$purchasePath/$operation"))
            assertEquals("unknown", unknown["state"].asText())
            assertEquals("friend", unknown["current"]["tier"].asText())
            assertEquals("error", unknown["current"]["refreshStatus"].asText())
            assertEquals(listOf("apple"), unknown["current"]["activeProviders"].map { it.asText() })
            assertEquals(1, count("app.verified_transaction", "user_id", owner.second))

            storeFixture.googleFailure(token, 503)
            duePurchase(operation)
            assertTrue(purchaseWorker().verifyOnce())
            assertEquals("unknown", body(call(owner.first, "$purchasePath/$operation"))["state"].asText())

            storeFixture.google(token, buyer, "synthetic.$offer", UUID.randomUUID().toString(), now, acknowledged = true)
            duePurchase(operation)
            assertTrue(purchaseWorker().verifyOnce())
            val current = body(call(owner.first, "$purchasePath/$operation"))
            assertEquals("confirmed", current["state"].asText())
            assertEquals("friend", current["current"]["tier"].asText())
            assertEquals(listOf("apple", "google"), current["current"]["activeProviders"].map { it.asText() })
            assertEquals(2, count("app.verified_transaction", "user_id", owner.second))
        } finally {
            release.countDown()
            silencePurchaseWork(owner.second, offer)
        }
    }

    /** 동일 계정이라도 Google의 샌드박스와 다른 판매 상품을 운영 구매로 확정하지 않는다. */
    @Test
    fun purchaseVerificationRejectsGoogleEnvironmentAndProductMismatch() {
        val owner = member()
        val offer = offerFixture("google", "synthetic.google", "member", "monthly")
        val now = Instant.now().truncatedTo(ChronoUnit.MILLIS)
        try {
            for (sandbox in listOf(true, false)) {
                val operation = UUID.randomUUID()
                val token = UUID.randomUUID().toString()
                val prepared = purchaseBody(purchaseCall(owner.first, purchaseInput(offer, operation, version = if (sandbox) 0 else 1)), 201)
                val buyer = prepared["binding"]["obfuscatedAccountId"].asText()
                storeFixture.google(token, buyer, if (sandbox) "synthetic.$offer" else "foreign.product", UUID.randomUUID().toString(), now, test = sandbox)
                purchaseBody(submitProof(owner.first, operation, "google", token), 202)
                assertTrue(purchaseWorker().verifyOnce())
                val rejected = body(call(owner.first, "$purchasePath/$operation"))
                assertEquals("rejected", rejected["state"].asText())
                assertEquals("PURCHASE_PRODUCT_MISMATCH", rejected["rejectionCode"].asText())
                assertEquals("free", rejected["current"]["tier"].asText())
                assertTrue(rejected["result"].isNull)
                assertEquals(0, storeFixture.acknowledgements(token))
            }
            assertEquals(0, count("app.verified_transaction", "user_id", owner.second))
            assertEquals(0, count("app.subscription", "user_id", owner.second))
        } finally {
            silencePurchaseWork(owner.second, offer)
        }
    }

    /** 커밋 시점 실패 뒤 같은 증거로 원자적으로 복구하고 전송 후 유실도 조회로 확인한다. */
    @Test
    fun purchaseVerificationRollsBackAndRecoversFromSocketLoss() {
        val owner = member()
        val offer = offerFixture("google", "synthetic.google", "member", "monthly")
        val operation = UUID.randomUUID()
        val storeToken = UUID.randomUUID().toString()
        val now = Instant.now().truncatedTo(ChronoUnit.MILLIS)
        try {
            val prepared = purchaseBody(purchaseCall(owner.first, purchaseInput(offer, operation)), 201)
            val buyer = prepared["binding"]["obfuscatedAccountId"].asText()
            val submitted = proofInput("google", storeToken).encodeToByteArray()
            db.admin().use { blocker ->
                blocker.autoCommit = false
                val pid = lockPurchaseFixture(blocker, "app.app_user", owner.second)
                java.net.Socket().use { socket ->
                    socket.connect(InetSocketAddress("127.0.0.1", port), 2000)
                    socket.setSoLinger(true, 0)
                    val headers = "POST $purchasePath/$operation/verification HTTP/1.1\r\nHost: 127.0.0.1:$port\r\nAuthorization: Bearer ${token(owner.first)}\r\n" +
                        "Content-Type: application/json\r\nContent-Length: ${submitted.size}\r\nConnection: close\r\n\r\n"
                    socket.getOutputStream().apply {
                        write(headers.encodeToByteArray())
                        write(submitted)
                        flush()
                    }
                    awaitPurchaseBlock(pid)
                }
                blocker.commit()
            }
            waitForSharingState("proof receipt survives TCP reset") { sql.queryForObject("SELECT state FROM app.purchase_operation WHERE id=?", String::class.java, operation) == "verifying" }
            assertEquals("verifying", body(call(owner.first, "$purchasePath/$operation"))["state"].asText())
            storeFixture.google(storeToken, buyer, "synthetic.$offer", UUID.randomUUID().toString(), now, acknowledged = true)
            admin(
                """
                CREATE FUNCTION foundation_fixture.fail_verification_commit() RETURNS trigger LANGUAGE plpgsql AS $$
                BEGIN RAISE EXCEPTION 'synthetic' USING ERRCODE='23514'; END $$;
                CREATE CONSTRAINT TRIGGER fail_verification_commit AFTER INSERT ON app.verified_transaction DEFERRABLE INITIALLY DEFERRED
                  FOR EACH ROW WHEN (NEW.user_id='${owner.second}') EXECUTE FUNCTION foundation_fixture.fail_verification_commit();
                """.trimIndent(),
            )
            try {
                assertTrue(purchaseWorker().verifyOnce())
                assertEquals("unknown", body(call(owner.first, "$purchasePath/$operation"))["state"].asText())
                assertEquals(0, count("app.verified_transaction", "user_id", owner.second))
                assertEquals(0, count("app.subscription", "user_id", owner.second))
                assertEquals(1, sql.queryForObject("SELECT entitlement_version FROM app.membership_account WHERE user_id=?", Int::class.java, owner.second))
                assertEquals(0, storeFixture.acknowledgements(storeToken))
            } finally {
                admin("DROP TRIGGER fail_verification_commit ON app.verified_transaction; DROP FUNCTION foundation_fixture.fail_verification_commit()")
            }
            purchaseBody(submitProof(owner.first, operation, "google", storeToken), 202)
            duePurchase(operation)
            assertTrue(purchaseWorker().verifyOnce())
            assertEquals("confirmed", body(call(owner.first, "$purchasePath/$operation"))["state"].asText())
            assertEquals(1, count("app.verified_transaction", "user_id", owner.second))
            assertEquals(1, count("app.subscription", "user_id", owner.second))
        } finally {
            silencePurchaseWork(owner.second, offer)
        }
    }

    /** 만료된 임대의 늦은 응답을 버리고 더 최신 세대의 재조회만 적용한다. */
    @Test
    fun purchaseVerificationDiscardsStaleWorkerAndHonorsRetryAfter() {
        val owner = member()
        val offer = offerFixture("google", "synthetic.google", "member", "monthly")
        val first = UUID.randomUUID()
        val second = UUID.randomUUID()
        val slowToken = UUID.randomUUID().toString()
        val late = UUID.randomUUID().toString()
        val entered = java.util.concurrent.CountDownLatch(1)
        val release = java.util.concurrent.CountDownLatch(1)
        val now = Instant.now().truncatedTo(ChronoUnit.MILLIS)
        try {
            val original = purchaseBody(purchaseCall(owner.first, purchaseInput(offer, first)), 201)
            val buyer = original["binding"]["obfuscatedAccountId"].asText()
            purchaseBody(purchaseCall(owner.first, purchaseInput(offer, second, version = 1)), 201)
            val plan = "synthetic.$offer"
            storeFixture.google(slowToken, buyer, plan, UUID.randomUUID().toString(), now, acknowledged = true, before = {
                entered.countDown()
                check(release.await(5, TimeUnit.SECONDS))
            })
            purchaseBody(submitProof(owner.first, first, "google", slowToken), 202)
            val slow = workers.submit<Boolean> { purchaseWorker().verifyOnce() }
            try {
                assertTrue(entered.await(5, TimeUnit.SECONDS))
                purchaseBody(submitProof(owner.first, second, "google", late), 202)
                assertEquals("free", body(call(owner.first, "$purchasePath/$first"))["current"]["tier"].asText())
                assertEquals(0, count("app.verified_transaction", "user_id", owner.second))
                sql.update("UPDATE app.membership_account SET lease_until=clock_timestamp()-interval '1 second' WHERE user_id=?", owner.second)
                storeFixture.googleFailure(late, 429, "120")
                assertTrue(purchaseWorker().verifyOnce())
                assertEquals("unknown", body(call(owner.first, "$purchasePath/$second"))["state"].asText())
                assertEquals(1, sql.queryForObject("SELECT count(*) FROM app.purchase_operation WHERE id=? AND next_attempt_at>clock_timestamp()+interval '100 seconds'", Int::class.java, second))
            } finally {
                release.countDown()
                assertTrue(slow.get(10, TimeUnit.SECONDS))
            }
            assertEquals(0, count("app.verified_transaction", "user_id", owner.second))
            assertEquals("verifying", body(call(owner.first, "$purchasePath/$first"))["state"].asText())
            val before = storeFixture.requests.get()
            assertFalse(purchaseWorker().verifyOnce())
            assertEquals(before, storeFixture.requests.get())
            storeFixture.google(slowToken, buyer, plan, UUID.randomUUID().toString(), now, acknowledged = true)
            duePurchase(first)
            assertTrue(purchaseWorker().verifyOnce())
            assertEquals("confirmed", body(call(owner.first, "$purchasePath/$first"))["state"].asText())
            assertEquals(1, count("app.verified_transaction", "user_id", owner.second))
        } finally {
            release.countDown()
            silencePurchaseWork(owner.second, offer)
        }
    }

    /** 결과를 조회하거나 거절된 입력을 보낼 때 공급자와 업무 원본을 호출하지 않는다. */
    @Test
    fun purchaseVerificationGuardsInputAndReadOnlyResult() {
        val owner = member()
        val offer = offerFixture("google", "synthetic.google", "member", "monthly")
        val operation = UUID.randomUUID()
        val token = UUID.randomUUID().toString()
        try {
            purchaseBody(purchaseCall(owner.first, purchaseInput(offer, operation)), 201)
            val path = "$purchasePath/$operation/verification"
            val before = storeFixture.requests.get()
            error(call(owner.first, path, proofInput("google", token), ""), 401, "AUTH_REQUIRED")
            error(call(owner.first, "$path?actor=${owner.second}", proofInput("google", token)), 400, "VALIDATION_FAILED")
            error(call(owner.first, "$purchasePath/${UUID.randomUUID()}/verification", proofInput("google", token)), 404, "RESOURCE_NOT_FOUND")
            for (input in listOf(
                "{}",
                "{\"proof\":null}",
                "{\"proof\":{\"provider\":\"google\",\"purchaseToken\":4}}",
                "{\"proof\":{\"provider\":\"google\",\"purchaseToken\":\"한\"}}",
                "{\"proof\":{\"provider\":\"google\",\"purchaseToken\":\"a\",\"signedTransaction\":\"b\"}}",
                "{\"proof\":{\"provider\":\"google\",\"purchaseToken\":\"a\",\"purchaseToken\":\"b\"}}",
            )) {
                error(call(owner.first, path, input), 400, "VALIDATION_FAILED")
            }
            error(call(owner.first, path, proofInput("apple", "a".repeat(256 * 1024 + 1))), 400, "VALIDATION_FAILED")
            error(call(owner.first, path, proofInput("apple", "a".repeat(321 * 1024))), 413, "PAYLOAD_TOO_LARGE")
            error(call(owner.first, "$purchasePath/$operation?userId=${owner.second}"), 400, "VALIDATION_FAILED")
            val getWithBody = HttpRequest.newBuilder(URI("http://127.0.0.1:$port$purchasePath/$operation"))
                .header("Authorization", "Bearer ${token(owner.first)}").header("Content-Type", "application/json")
                .method("GET", HttpRequest.BodyPublishers.ofString("{}")).build()
            error(client.send(getWithBody, HttpResponse.BodyHandlers.ofString()), 400, "VALIDATION_FAILED")
            val result = observePurchaseGet(owner.first, operation)
            assertEquals("prepared", result["state"].asText())
            assertEquals(1, result["version"].asInt())
            assertEquals(0, sql.queryForObject("SELECT requested_generation FROM app.membership_account WHERE user_id=?", Int::class.java, owner.second))
            assertEquals(before, storeFixture.requests.get())
            assertEquals(0, count("app.verified_transaction", "user_id", owner.second))
        } finally {
            silencePurchaseWork(owner.second, offer)
        }
    }

    /** 실제 제품 작업자를 호출하여 운영과 동일한 트랜잭션 프록시를 사용한다. */
    private fun purchaseWorker(): PurchaseVerificationWorker = context.getBean(PurchaseVerificationWorker::class.java)

    /** 공급자 판별형 JSON은 시험에서만 조립하며 원문을 보고서에 쓰지 않는다. */
    private fun proofInput(provider: String, proof: String): String = mapper.writeValueAsString(mapOf("proof" to mapOf("provider" to provider, (if (provider == "apple") "signedTransaction" else "purchaseToken") to proof)))

    /** 구매 증거 제출은 준비 ID 경로로 실제 HTTP를 사용한다. */
    private fun submitProof(subject: UUID, id: UUID, provider: String, proof: String): HttpResponse<String> = call(subject, "$purchasePath/$id/verification", proofInput(provider, proof))

    /** 대기 시간의 경과를 전용 DB에서만 재현하고 제품 코드의 시계를 변경하지 않는다. */
    private fun duePurchase(id: UUID) {
        sql.update("UPDATE app.purchase_operation SET next_attempt_at=clock_timestamp()-interval '1 second' WHERE id=?", id)
    }

    /** 합성 작업이 다른 통합 사례의 공급자 호출 수에 영향을 주지 않게 한다. */
    private fun silencePurchaseWork(actor: UUID, offer: UUID) {
        sql.update("UPDATE app.purchase_operation SET next_attempt_at=NULL WHERE user_id=?", actor)
        sql.update("UPDATE app.subscription SET ack_next_at=NULL WHERE user_id=?", actor)
        sql.update("UPDATE app.product_offer SET sale_enabled=false WHERE id=?", offer)
    }

    /** 저장된 결과 조회의 JDBC 비용과 실제 실행 계획을 같은 연결 역할에서 확인한다. */
    private fun observePurchaseGet(subject: UUID, id: UUID): JsonNode {
        val reads = ReadingJdbcObservation.queries.get()
        val writes = ReadingJdbcObservation.updates.get()
        val observed = java.util.concurrent.atomic.AtomicReference<Pair<String, Array<*>>>()
        check(
            ReadingJdbcObservation.afterSuccessfulQuery.compareAndSet(null) { statement, args ->
                if (statement.contains("AS confirmation_matches")) observed.set(statement to (args.last() as Array<*>))
            },
        )
        val result = try {
            call(subject, "$purchasePath/$id")
        } finally {
            ReadingJdbcObservation.afterSuccessfulQuery.set(null)
        }
        assertEquals(writes, ReadingJdbcObservation.updates.get())
        val plan = membershipPlan(checkNotNull(observed.get()), readOnly = true)
        println("Purchase result JDBC reads=${ReadingJdbcObservation.queries.get() - reads} writes=0 bytes=${result.body().encodeToByteArray().size} indexes=${plan.findValues("Index Name")}")
        println("Purchase result plan $plan")
        return body(result)
    }

    /** 접수·확정·재전송에 소요된 SQL과 네트워크 호출 수를 제품 경로에서 기록한다. */
    private fun <T, R> observeVerification(phase: String, request: () -> T, check: (T) -> R): R {
        val reads = ReadingJdbcObservation.queries.get()
        val writes = ReadingJdbcObservation.updates.get()
        val external = storeFixture.requests.get()
        val observed = java.util.concurrent.atomic.AtomicReference<Pair<String, Array<*>>>()
        check(
            ReadingJdbcObservation.afterSuccessfulQuery.compareAndSet(null) { statement, args ->
                val capture = if (phase == "apply") statement.contains("p.next_attempt_at<=CURRENT_TIMESTAMP") else statement.contains("SELECT p.*,o.provider")
                if (capture) observed.compareAndSet(null, statement to (args.last() as Array<*>))
            },
        )
        val response = try {
            request()
        } finally {
            ReadingJdbcObservation.afterSuccessfulQuery.set(null)
        }
        val result = check(response)
        val size = (response as? HttpResponse<*>)?.body()?.toString()?.encodeToByteArray()?.size
        println("Purchase verification JDBC phase=$phase reads=${ReadingJdbcObservation.queries.get() - reads} writes=${ReadingJdbcObservation.updates.get() - writes} provider=${storeFixture.requests.get() - external} bytes=$size")
        observed.get()?.let { statement ->
            println("Purchase verification plan phase=$phase ${membershipPlan(statement, readOnly = !statement.first.contains("FOR NO KEY UPDATE"))}")
        }
        return result
    }

    /** 최초 준비와 재전송에서 같은 계정 결속을 스토어별로 분리한다. */
    @Test
    fun purchasePreparationBindsBothStoresAndRecoversOriginalIntent() {
        val owner = member()
        val outsider = member()
        val apple = offerFixture("apple", "synthetic.app", "member", "monthly")
        val google = offerFixture("google", "synthetic.google", "member", "monthly")
        val id = UUID.randomUUID()
        try {
            assertEquals(0, body(call(owner.first, "/v1/me/membership"))["entitlementVersion"].asInt())
            val before = listOf("provider_event", "verified_transaction", "outbox_event").associateWith { sql.queryForObject("SELECT count(*) FROM app.$it", Long::class.java) }
            val input = purchaseInput(apple, id)
            val first = purchaseBody(purchaseCall(owner.first, input), 201)
            val firstPurchase = first["purchase"]
            assertEquals(id.toString(), firstPurchase["operationId"].asText())
            assertEquals(owner.second.toString(), firstPurchase["userId"].asText())
            assertEquals("prepared", firstPurchase["state"].asText())
            assertTrue(listOf("result", "scheduledChange", "rejectionCode", "nextPollAfterSeconds").all { firstPurchase[it].isNull })
            assertEquals(1, firstPurchase["version"].asInt())
            assertEquals(1, firstPurchase["current"]["entitlementVersion"].asInt())
            assertEquals("free", firstPurchase["current"]["tier"].asText())
            assertTrue(firstPurchase["current"]["capabilities"].none { it.asBoolean() })
            val binding = first["binding"]
            assertEquals("apple", binding["provider"].asText())
            val appAccountToken = UUID.fromString(binding["appAccountToken"].asText())
            assertEquals(4, appAccountToken.version())
            assertNotEquals(owner.second, appAccountToken)
            assertTrue(binding["obfuscatedAccountId"].isNull && binding["replacementMode"].isNull && binding["existingPurchaseToken"].isNull)
            sql.update("UPDATE app.product_offer SET sale_enabled=false WHERE id=?", apple)
            val replay = purchaseBody(purchaseCall(owner.first, purchaseInput(apple, id, amount = "6.980")), 200)
            assertEquals(binding, replay["binding"])
            assertEquals(firstPurchase["current"]["entitlementVersion"], replay["purchase"]["current"]["entitlementVersion"])
            error(purchaseCall(owner.first, purchaseInput(apple, id, amount = "6.99")), 409, "OPERATION_CONFLICT")
            error(purchaseCall(outsider.first, purchaseInput(google, id)), 409, "OPERATION_CONFLICT")
            assertEquals(0, count("app.membership_account", "user_id", outsider.second))
            assertEquals(1, count("app.purchase_operation", "id", id))
            val source = sql.queryForMap("SELECT displayed_amount,displayed_currency,display_locale,storefront,proof_digest,next_attempt_at FROM app.purchase_operation WHERE id=?", id)
            assertEquals("6.980000000", source["displayed_amount"].toString())
            assertEquals("SGD", source["displayed_currency"])
            assertEquals("en-SG", source["display_locale"])
            assertEquals("SGP", source["storefront"])
            assertEquals(null, source["proof_digest"])
            assertEquals(null, source["next_attempt_at"])
            val other = purchaseBody(purchaseCall(owner.first, purchaseInput(google, version = 1)), 201)
            val googleBinding = other["binding"]
            assertEquals("google", googleBinding["provider"].asText())
            assertTrue(googleBinding["appAccountToken"].isNull && googleBinding["replacementMode"].isNull && googleBinding["existingPurchaseToken"].isNull)
            assertTrue(googleBinding["obfuscatedAccountId"].asText().matches(Regex("[A-Za-z0-9_-]{43}")))
            assertEquals(1, other["purchase"]["current"]["entitlementVersion"].asInt())
            assertEquals(1, count("app.membership_account", "user_id", owner.second))
            assertEquals(before, before.keys.associateWith { sql.queryForObject("SELECT count(*) FROM app.$it", Long::class.java) })
        } finally {
            sql.update("UPDATE app.product_offer SET sale_enabled=false WHERE id IN (?,?)", apple, google)
        }
    }

    /** 인증되지 않거나 계약에 맞지 않는 요청은 구매 행을 만들 수 없다. */
    @Test
    fun purchasePreparationRejectsUnauthorizedOrMalformedIntent() {
        val owner = member()
        val id = UUID.randomUUID()
        val input = purchaseInput(UUID.randomUUID(), id)
        error(purchaseCall(owner.first, input, signed = ""), 401, "AUTH_REQUIRED")
        error(purchaseCall(owner.first, input, signed = "invalid"), 401, "AUTH_INVALID")
        error(purchaseCall(authUser(), input), 409, "ACCOUNT_NOT_INITIALIZED")
        for (bad in listOf(
            input.dropLast(1) + ",\"provider\":\"apple\"}",
            input.dropLast(1) + ",\"userId\":\"${owner.second}\"}",
            input.dropLast(1) + ",\"locale\":\"en-SG\"}",
            input.replace("\"expectedEntitlementVersion\":0", "\"expectedEntitlementVersion\":null"),
            input.replace("\"expectedEntitlementVersion\":0", "\"expectedEntitlementVersion\":9007199254740992"),
            input.replace("\"expectedEntitlementVersion\":0", "\"expectedEntitlementVersion\":-1"),
            input.replace("\"mappingVersion\":1", "\"mappingVersion\":1.0"),
            input.replace("\"mappingVersion\":1", "\"mappingVersion\":0"),
            input.replace(",\"mappingVersion\":1", ""),
            input.replace(id.toString(), "00000000-0000-1000-8000-000000000000"),
            input.replace("\"6.98\"", "6.98"),
            input.replace("\"6.98\"", "\"00.98\""),
            input.replace("6.98", "1.0000000001"),
            input.replace("6.98", "1234567890123456"),
            input.replace("SGD", "sgd"),
            input.replace("en-SG", "한"),
            input.replace("SGP", ""),
        )) {
            error(purchaseCall(owner.first, bad), 400, "VALIDATION_FAILED")
        }
        error(call(owner.first, "$purchasePath?environment=sandbox", input), 400, "VALIDATION_FAILED")
        error(purchaseCall(owner.first, input.replace("en-SG", "x".repeat(64 * 1024))), 413, "PAYLOAD_TOO_LARGE")
        val media = HttpRequest.newBuilder(URI("http://127.0.0.1:$port$purchasePath"))
            .header("Content-Type", "text/plain").header("Authorization", "Bearer ${token(owner.first)}")
            .POST(HttpRequest.BodyPublishers.ofString(input)).build()
        error(client.send(media, HttpResponse.BodyHandlers.ofString()), 415, "UNSUPPORTED_MEDIA_TYPE")
        assertEquals(0, count("app.membership_account", "user_id", owner.second))
        assertEquals(0, count("app.purchase_operation", "id", id))
    }

    /** 현재 상품과 같은 자격 버전 안의 만료 및 스토어 변경 제한을 다시 검사한다. */
    @Test
    fun purchasePreparationRechecksCatalogAndTimedEligibility() {
        val free = member()
        val appleOwner = member()
        val friend = member()
        val googleOwner = member()
        val subscription = shareEntitlement(appleOwner.second, "member")
        shareEntitlement(friend.second, "friend")
        shareEntitlement(googleOwner.second, "member", provider = "google")
        val apple = offerFixture("apple", "synthetic.app", "member", "monthly")
        val upgrade = offerFixture("apple", "synthetic.app", "friend", "annually")
        val sandbox = offerFixture("apple", "synthetic.app", "member", "monthly", environment = "sandbox")
        val foreign = offerFixture("google", "another.app", "friend", "annually")
        val unavailable = offerFixture("google", "synthetic.google", "friend", "annually", enabled = false)
        try {
            for (id in listOf(sandbox, foreign, unavailable, UUID.randomUUID())) error(purchaseCall(free.first, purchaseInput(id)), 409, "OFFER_CHANGED")
            error(purchaseCall(free.first, purchaseInput(apple, mappingVersion = 2)), 409, "OFFER_CHANGED")
            error(purchaseCall(free.first, purchaseInput(apple, version = 1)), 409, "VERSION_CONFLICT")
            error(purchaseCall(appleOwner.first, purchaseInput(apple, version = 7)), 409, "PLAN_ALREADY_ACTIVE")
            error(purchaseCall(friend.first, purchaseInput(apple, version = 7)), 409, "PLAN_CHANGE_NOT_ALLOWED")
            error(purchaseCall(googleOwner.first, purchaseInput(apple, version = 7)), 409, "SUBSCRIPTION_MANAGED_ELSEWHERE")
            error(purchaseCall(appleOwner.first, purchaseInput(upgrade, version = 7)), 409, "PLAN_CHANGE_UNCONFIGURED")
            assertEquals(0, count("app.membership_account", "user_id", free.second))
            assertEquals(0, count("app.purchase_operation", "user_id", appleOwner.second))
            sql.update("UPDATE app.subscription_item SET access_until=clock_timestamp()-interval '1 second' WHERE subscription_id=?", subscription)
            val expired = purchaseBody(purchaseCall(appleOwner.first, purchaseInput(apple, version = 7)), 201)["purchase"]["current"]
            assertEquals("free", expired["tier"].asText())
            assertEquals(7, expired["entitlementVersion"].asInt())
        } finally {
            for (id in listOf(apple, upgrade, sandbox, foreign)) sql.update("UPDATE app.product_offer SET sale_enabled=false WHERE id=?", id)
        }
    }

    /** 제출 후 미해결 상태는 새 구매를 차단하고 원래 의도의 복구를 허용한다. */
    @Test
    fun purchasePreparationBlocksOnlyUnresolvedSubmittedEvidence() {
        val owner = member()
        val offer = offerFixture("apple", "synthetic.app", "member", "monthly")
        val id = UUID.randomUUID()
        val input = purchaseInput(offer, id)
        try {
            purchaseBody(purchaseCall(owner.first, input), 201)
            for (state in listOf("verifying", "pending", "unknown")) {
                sql.update("UPDATE app.purchase_operation SET state=?,proof_digest=decode(repeat('ff',32),'hex') WHERE id=?", state, id)
                val rejected = purchaseCall(owner.first, purchaseInput(offer, version = 1))
                error(rejected, 409, "PURCHASE_IN_PROGRESS")
                assertEquals("checkOperation", mapper.readTree(rejected.body())["retry"].asText())
                assertEquals(state, purchaseBody(purchaseCall(owner.first, input), 200)["purchase"]["state"].asText())
            }
            assertEquals(1, count("app.purchase_operation", "user_id", owner.second))
            sql.update("UPDATE app.purchase_operation SET state='prepared',proof_digest=NULL,created_at=now()-interval '90 days' WHERE id=?", id)
            purchaseBody(purchaseCall(owner.first, purchaseInput(offer, version = 1)), 201)
            assertEquals(2, count("app.purchase_operation", "user_id", owner.second))
        } finally {
            sql.update("UPDATE app.product_offer SET sale_enabled=false WHERE id=?", offer)
        }
    }

    /** 복원에 제출한 미확정 증거는 기존 의도 복구를 막지 않고 새 구매만 보류한다. */
    @Test
    fun purchasePreparationBlocksUnresolvedRestoreProof() {
        val owner = member()
        val offer = offerFixture("apple", "synthetic.app", "member", "monthly")
        val original = purchaseInput(offer)
        val batch = UUID.randomUUID()
        val item = UUID.randomUUID()
        try {
            purchaseBody(purchaseCall(owner.first, original), 201)
            sql.update("INSERT INTO app.membership_reconciliation(id,user_id,platform,request_fingerprint) VALUES(?,?,'ios',decode(repeat('00',32),'hex'))", batch, owner.second)
            purchaseBody(purchaseCall(owner.first, purchaseInput(offer, version = 1)), 201)
            sql.update(
                "INSERT INTO app.membership_reconciliation_item(id,reconciliation_id,user_id,identity_digest,proof_ciphertext) VALUES(?,?,?,decode(repeat('00',32),'hex'),decode('00','hex'))",
                item,
                batch,
                owner.second,
            )
            for (state in listOf("pending", "unknown")) {
                sql.update("UPDATE app.membership_reconciliation_item SET state=? WHERE id=?", state, item)
                val blocked = purchaseCall(owner.first, purchaseInput(offer, version = 1))
                error(blocked, 409, "PURCHASE_IN_PROGRESS")
                assertEquals("checkOperation", mapper.readTree(blocked.body())["retry"].asText())
                purchaseBody(purchaseCall(owner.first, original), 200)
            }
            assertEquals(2, count("app.purchase_operation", "user_id", owner.second))
            sql.update("UPDATE app.membership_reconciliation_item SET state='rejected',completed_at=now(),proof_ciphertext=NULL WHERE id=?", item)
            sql.update("UPDATE app.membership_reconciliation SET state='failed',completed_at=now() WHERE id=?", batch)
            purchaseBody(purchaseCall(owner.first, purchaseInput(offer, version = 1)), 201)
        } finally {
            sql.update("UPDATE app.product_offer SET sale_enabled=false WHERE id=?", offer)
        }
    }

    /** 실제 계정 잠금 대기 뒤 중복 HTTP 요청이 준비와 결속 하나로 수렴한다. */
    @Test
    fun purchasePreparationSerializesConcurrentReplay() {
        val owner = member()
        val offer = offerFixture("apple", "synthetic.app", "member", "monthly")
        val id = UUID.randomUUID()
        val input = purchaseInput(offer, id)
        val pool = Executors.newFixedThreadPool(3)
        val start = java.util.concurrent.CountDownLatch(1)
        try {
            db.admin().use { holder ->
                holder.autoCommit = false
                val pid = lockPurchaseFixture(holder, "app.app_user", owner.second)
                val (a, b, changed) = listOf(input, input, purchaseInput(offer, id, amount = "7.01")).map { payload ->
                    pool.submit<HttpResponse<String>> {
                        check(start.await(3, TimeUnit.SECONDS))
                        purchaseCall(owner.first, payload)
                    }
                }
                start.countDown()
                awaitPurchaseBlock(pid)
                assertEquals(0, count("app.membership_account", "user_id", owner.second))
                assertEquals(0, count("app.purchase_operation", "id", id))
                holder.commit()
                val replies = listOf(a, b, changed).map { it.get(8, TimeUnit.SECONDS) }
                assertEquals(1, replies.count { it.statusCode() == 201 })
                assertTrue(replies.any { it.statusCode() == 409 })
                val created = purchaseBody(replies.first { it.statusCode() == 201 }, 201)
                val winner = if (replies[2].statusCode() == 201) purchaseInput(offer, id, amount = "7.01") else input
                val replay = purchaseBody(purchaseCall(owner.first, winner), 200)
                assertEquals(created["binding"], replay["binding"])
                assertEquals(created["purchase"]["operationId"], replay["purchase"]["operationId"])
                for (response in replies.filter { it.statusCode() == 409 }) error(response, 409, "OPERATION_CONFLICT")
            }
            assertEquals(1, count("app.membership_account", "user_id", owner.second))
            assertEquals(1, count("app.purchase_operation", "id", id))
        } finally {
            start.countDown()
            pool.shutdownNow()
            assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS))
            sql.update("UPDATE app.product_offer SET sale_enabled=false WHERE id=?", offer)
        }
    }

    /** 상품 및 계정 잠금 대기 이후 승인 조건과 DB 시각을 재평가한다. */
    @Test
    fun purchasePreparationUsesCurrentSaleAndExpiryAfterLockWait() {
        val free = member()
        val owner = member()
        val subscription = shareEntitlement(owner.second, "member")
        val obsolete = offerFixture("apple", "synthetic.app", "friend", "annually")
        val active = offerFixture("apple", "synthetic.app", "member", "monthly")
        val pool = Executors.newSingleThreadExecutor()
        try {
            db.admin().use { holder ->
                holder.autoCommit = false
                val pid = lockPurchaseFixture(holder, "app.product_offer", obsolete)
                val pending = pool.submit<HttpResponse<String>> { purchaseCall(free.first, purchaseInput(obsolete)) }
                awaitPurchaseBlock(pid)
                holder.prepareStatement("UPDATE app.product_offer SET sale_enabled=false WHERE id=?").use { s ->
                    s.setObject(1, obsolete)
                    s.executeUpdate()
                }
                holder.commit()
                error(pending.get(8, TimeUnit.SECONDS), 409, "OFFER_CHANGED")
            }
            assertEquals(0, count("app.membership_account", "user_id", free.second))
            db.admin().use { holder ->
                holder.autoCommit = false
                val pid = lockPurchaseFixture(holder, "app.app_user", owner.second)
                val pending = pool.submit<HttpResponse<String>> { purchaseCall(owner.first, purchaseInput(active, version = 7)) }
                awaitPurchaseBlock(pid)
                holder.prepareStatement("UPDATE app.subscription_item SET access_until=clock_timestamp()-interval '1 second' WHERE subscription_id=?").use { s ->
                    s.setObject(1, subscription)
                    s.executeUpdate()
                }
                holder.commit()
                val state = purchaseBody(pending.get(8, TimeUnit.SECONDS), 201)["purchase"]["current"]
                assertEquals("free", state["tier"].asText())
                assertEquals(7, state["entitlementVersion"].asInt())
            }
        } finally {
            pool.shutdownNow()
            assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS))
            sql.update("UPDATE app.product_offer SET sale_enabled=false WHERE id IN (?,?)", obsolete, active)
        }
    }

    /** 커밋 실패 시 두 원본이 롤백되고 응답 유실 시 원래 명령으로 복구된다. */
    @Test
    fun purchasePreparationRecoversFromCommitFailureAndSocketLoss() {
        val owner = member()
        val offer = offerFixture("apple", "synthetic.app", "member", "monthly")
        val id = UUID.randomUUID()
        val input = purchaseInput(offer, id)
        try {
            admin(
                """
                CREATE FUNCTION foundation_fixture.fail_purchase_commit() RETURNS trigger LANGUAGE plpgsql AS $$
                BEGIN RAISE EXCEPTION 'synthetic' USING ERRCODE='23514'; END $$;
                CREATE CONSTRAINT TRIGGER fail_purchase_commit AFTER INSERT ON app.purchase_operation DEFERRABLE INITIALLY DEFERRED
                    FOR EACH ROW WHEN (NEW.id='$id') EXECUTE FUNCTION foundation_fixture.fail_purchase_commit();
                """.trimIndent(),
            )
            try {
                val failed = purchaseCall(owner.first, input)
                error(failed, 500, "INTERNAL_ERROR")
                assertEquals("checkOperation", mapper.readTree(failed.body())["retry"].asText())
                assertEquals(0, count("app.purchase_operation", "id", id))
                assertEquals(0, count("app.membership_account", "user_id", owner.second))
            } finally {
                admin("DROP TRIGGER fail_purchase_commit ON app.purchase_operation; DROP FUNCTION foundation_fixture.fail_purchase_commit()")
            }
            db.admin().use { holder ->
                holder.autoCommit = false
                val pid = lockPurchaseFixture(holder, "app.app_user", owner.second)
                val bytes = input.toByteArray(Charsets.UTF_8)
                java.net.Socket().use { socket ->
                    socket.connect(InetSocketAddress("127.0.0.1", port), 2000)
                    socket.setSoLinger(true, 0)
                    val headers = "POST $purchasePath HTTP/1.1\r\nHost: 127.0.0.1:$port\r\nAuthorization: Bearer ${token(owner.first)}\r\n" +
                        "Content-Type: application/json\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n"
                    socket.getOutputStream().apply {
                        write(headers.toByteArray(Charsets.US_ASCII))
                        write(bytes)
                        flush()
                    }
                    awaitPurchaseBlock(pid)
                }
                holder.commit()
            }
            waitForSharingState("purchase preparation committed after disconnect") { count("app.purchase_operation", "id", id) == 1 }
            val replay = purchaseBody(purchaseCall(owner.first, input), 200)
            assertEquals(id.toString(), replay["purchase"]["operationId"].asText())
            assertEquals(1, count("app.membership_account", "user_id", owner.second))
            assertEquals(1, count("app.purchase_operation", "id", id))
        } finally {
            sql.update("UPDATE app.product_offer SET sale_enabled=false WHERE id=?", offer)
        }
    }

    /** 준비와 재전송이 동일한 계정별 분당 한도를 사용한다. */
    @Test
    fun purchasePreparationCountsReplayInAccountQuota() {
        val owner = member()
        val outsider = member()
        val offer = offerFixture("google", "synthetic.google", "friend", "annually")
        val clock = context.getBean(ReadingMembershipClock::class.java)
        val instant = Instant.now().truncatedTo(ChronoUnit.MINUTES).plusSeconds(30)
        val input = purchaseInput(offer)
        try {
            clock.fixed.set(instant)
            purchaseBody(purchaseCall(owner.first, input), 201)
            repeat(9) { purchaseBody(purchaseCall(owner.first, input), 200) }
            val limited = purchaseCall(owner.first, input)
            assertEquals(429, limited.statusCode())
            assertEquals("RATE_LIMITED", mapper.readTree(limited.body())["code"].asText())
            assertEquals("30", limited.headers().firstValue("Retry-After").orElseThrow())
            purchaseBody(purchaseCall(outsider.first, purchaseInput(offer)), 201)
            clock.fixed.set(instant.plusSeconds(30))
            purchaseBody(purchaseCall(owner.first, input), 200)
            assertEquals(1, count("app.purchase_operation", "user_id", owner.second))
        } finally {
            clock.fixed.set(null)
            sql.update("UPDATE app.product_offer SET sale_enabled=false WHERE id=?", offer)
        }
    }

    /** 보존한 확인 거래는 현재 효력이 끝난 뒤에도 같은 구매 의도의 결과로 복구된다. */
    @Test
    fun purchasePreparationRecoversConfirmedIntentWithoutRevivingEntitlement() {
        val owner = member()
        val offer = offerFixture("apple", "synthetic.app", "member", "monthly")
        val id = UUID.randomUUID()
        val input = purchaseInput(offer, id)
        try {
            val first = purchaseBody(purchaseCall(owner.first, input), 201)
            val subscription = shareEntitlement(owner.second, "member")
            val proof = sql.queryForObject("SELECT id FROM app.verified_transaction WHERE subscription_id=?", UUID::class.java, subscription)!!
            sql.update("UPDATE app.verified_transaction SET offer_id=?,origin_operation_id=?,period_end=now()-interval '1 minute' WHERE id=?", offer, id, proof)
            sql.update("UPDATE app.purchase_operation SET state='confirmed',version=2,subscription_id=?,result_transaction_id=?,confirmed_at=(SELECT first_verified_at FROM app.verified_transaction WHERE id=?) WHERE id=?", subscription, proof, proof, id)
            val replay = purchaseBody(purchaseCall(owner.first, input), 200)
            assertEquals(first["binding"], replay["binding"])
            val purchase = replay["purchase"]
            assertEquals("confirmed", purchase["state"].asText())
            assertEquals(2, purchase["version"].asInt())
            assertEquals(proof.toString(), purchase["result"]["confirmationId"].asText())
            assertEquals(id.toString(), purchase["result"]["requestId"].asText())
            assertEquals("free", purchase["current"]["tier"].asText())
            assertTrue(purchase["current"]["currentPlan"].isNull)
        } finally {
            sql.update("UPDATE app.product_offer SET sale_enabled=false WHERE id=?", offer)
        }
    }

    /** 복구 응답은 다른 상품의 거래나 다른 확정 시각을 원래 명령의 성공으로 반환하지 않는다. */
    @Test
    fun purchasePreparationRejectsInconsistentConfirmedEvidence() {
        val owner = member()
        val offer = offerFixture("apple", "synthetic.app", "member", "monthly")
        val equivalentOffer = UUID.randomUUID()
        val id = UUID.randomUUID()
        val input = purchaseInput(offer, id)
        try {
            purchaseBody(purchaseCall(owner.first, input), 201)
            val subscription = shareEntitlement(owner.second, "member")
            val proof = sql.queryForObject("SELECT id FROM app.verified_transaction WHERE subscription_id=?", UUID::class.java, subscription)!!
            sql.update("UPDATE app.verified_transaction SET period_end=now()-interval '1 minute' WHERE id=?", proof)
            sql.update("UPDATE app.purchase_operation SET state='confirmed',version=2,subscription_id=?,result_transaction_id=?,confirmed_at=(SELECT first_verified_at FROM app.verified_transaction WHERE id=?) WHERE id=?", subscription, proof, proof, id)
            val wrongProduct = purchaseCall(owner.first, input)
            error(purchaseCall(owner.first, purchaseInput(offer, id, amount = "6.99")), 409, "OPERATION_CONFLICT")

            sql.update(
                """
                INSERT INTO app.product_offer(id,provider,environment,app_identifier,product_id,tier,period,subscription_group_id,mapping_version,configuration_ref)
                SELECT ?,provider,environment,app_identifier,product_id,tier,period,subscription_group_id,2,configuration_ref FROM app.product_offer WHERE id=?
                """.trimIndent(),
                equivalentOffer,
                offer,
            )
            sql.update("UPDATE app.verified_transaction SET offer_id=? WHERE id=?", equivalentOffer, proof)
            assertEquals(proof.toString(), purchaseBody(purchaseCall(owner.first, input), 200)["purchase"]["result"]["confirmationId"].asText())

            sql.update("UPDATE app.purchase_operation SET confirmed_at=confirmed_at+interval '1 minute' WHERE id=?", id)
            val wrongTime = purchaseCall(owner.first, input)
            assertEquals(listOf(503, 503), listOf(wrongProduct.statusCode(), wrongTime.statusCode()))
            for (response in listOf(wrongProduct, wrongTime)) {
                error(response, 503, "MEMBERSHIP_UNAVAILABLE")
                assertFalse(response.body().contains(proof.toString()))
            }
            assertEquals(1, count("app.purchase_operation", "id", id))
        } finally {
            sql.update("UPDATE app.product_offer SET sale_enabled=false WHERE id=?", offer)
        }
    }

    /** 같은 계정이어도 다른 앱의 구독을 원래 구매 의도의 예약으로 반환하지 않는다. */
    @Test
    fun purchasePreparationRejectsScheduledSubscriptionFromAnotherApp() {
        val owner = member()
        val offer = offerFixture("apple", "synthetic.app", "member", "annually")
        val id = UUID.randomUUID()
        val input = purchaseInput(offer, id)
        try {
            purchaseBody(purchaseCall(owner.first, input), 201)
            val subscription = shareEntitlement(owner.second, "member")
            sql.update("INSERT INTO app.subscription_item(subscription_id,offer_id,item_role,effective_at) VALUES (?,?,'scheduled',now()+interval '1 day')", subscription, offer)
            sql.update("UPDATE app.purchase_operation SET state='scheduled',version=2,subscription_id=? WHERE id=?", subscription, id)
            val purchase = purchaseBody(purchaseCall(owner.first, input), 200)["purchase"]
            assertEquals("scheduled", purchase["state"].asText())
            assertEquals(subscription.toString(), purchase["scheduledChange"]["subscriptionId"].asText())
            assertEquals("annually", purchase["scheduledChange"]["period"].asText())
            assertFalse(purchase["scheduledChange"]["effectiveAt"].isNull)

            sql.update("UPDATE app.subscription SET app_identifier='another.app' WHERE id=?", subscription)
            val inconsistent = purchaseCall(owner.first, input)
            error(inconsistent, 503, "MEMBERSHIP_UNAVAILABLE")
            assertFalse(inconsistent.body().contains(subscription.toString()))
        } finally {
            sql.update("UPDATE app.product_offer SET sale_enabled=false WHERE id=?", offer)
        }
    }

    /** 직렬화 실패 때 같은 명령을 새 거래에서 한 번 재시도하고 한 행만 확정한다. */
    @Test
    fun purchasePreparationRetriesTransientSerializationFailure() {
        val owner = member()
        val offer = offerFixture("apple", "synthetic.app", "member", "monthly")
        val id = UUID.randomUUID()
        val input = purchaseInput(offer, id)
        admin(
            """
            CREATE SEQUENCE foundation_fixture.purchase_retry_attempt;
            GRANT USAGE, SELECT ON SEQUENCE foundation_fixture.purchase_retry_attempt TO foundation_runtime;
            CREATE FUNCTION foundation_fixture.retry_purchase_once() RETURNS trigger LANGUAGE plpgsql AS $$
            BEGIN
              IF nextval('foundation_fixture.purchase_retry_attempt')=1 THEN RAISE EXCEPTION 'synthetic' USING ERRCODE='40001'; END IF;
              RETURN NEW;
            END $$;
            CREATE CONSTRAINT TRIGGER retry_purchase_once AFTER INSERT ON app.purchase_operation DEFERRABLE INITIALLY DEFERRED
                FOR EACH ROW WHEN (NEW.id='$id') EXECUTE FUNCTION foundation_fixture.retry_purchase_once();
            """.trimIndent(),
        )
        try {
            val first = purchaseBody(purchaseCall(owner.first, input), 201)
            assertEquals(2L, sql.queryForObject("SELECT last_value FROM foundation_fixture.purchase_retry_attempt", Long::class.java))
            assertEquals(1, count("app.membership_account", "user_id", owner.second))
            assertEquals(1, count("app.purchase_operation", "id", id))
            assertEquals(first["binding"], purchaseBody(purchaseCall(owner.first, input), 200)["binding"])
        } finally {
            admin("DROP TRIGGER retry_purchase_once ON app.purchase_operation; DROP FUNCTION foundation_fixture.retry_purchase_once(); DROP SEQUENCE foundation_fixture.purchase_retry_attempt")
            sql.update("UPDATE app.product_offer SET sale_enabled=false WHERE id=?", offer)
        }
    }

    /** 세 가지 실제 응답의 비용과 원본 접근 계획을 같은 runtime 역할에서 기록한다. */
    @Test
    fun purchasePreparationMeasuresCreateRejectAndReplay() {
        val owner = member()
        val offer = offerFixture("apple", "synthetic.app", "member", "monthly")
        val input = purchaseInput(offer)
        try {
            val created = measureMembership(owner.first, purchasePath, "FOR SHARE", input, 201)
            sql.update(
                """
                INSERT INTO app.purchase_operation(id,user_id,offer_id,request_fingerprint,expected_entitlement_version,displayed_amount,displayed_currency,display_locale,storefront)
                SELECT gen_random_uuid(),?,?,decode(repeat('00',32),'hex'),1,1,'SGD','en-SG','SGP' FROM generate_series(1,1000)
                """.trimIndent(),
                owner.second,
                offer,
            )
            admin("ANALYZE app.purchase_operation; ANALYZE app.product_offer")
            val replay = measureMembership(owner.first, purchasePath, "FOR NO KEY UPDATE OF p", input, 200)
            val rejected = measureMembership(owner.first, purchasePath, "FOR SHARE", purchaseInput(offer), 409)
            assertTrue(created.first > replay.first)
            assertTrue(replay.first > rejected.first)
            assertEquals(2, created.second)
            assertEquals(0, replay.second)
            assertEquals(0, rejected.second)
        } finally {
            sql.update("UPDATE app.product_offer SET sale_enabled=false WHERE id=?", offer)
        }
    }

    /** 전용 DB의 계정 또는 판매 행을 다른 연결에서 잠그고 서버 PID를 반환한다. */
    private fun lockPurchaseFixture(connection: java.sql.Connection, table: String, id: UUID): Int = connection.prepareStatement("SELECT pg_backend_pid() FROM $table WHERE id=? FOR NO KEY UPDATE").use { statement ->
        statement.setObject(1, id)
        statement.executeQuery().use { rows ->
            check(rows.next())
            rows.getInt(1)
        }
    }

    /** 구매 요청이 시험 연결의 실제 PostgreSQL 잠금에 막혔는지 확인한다. */
    private fun awaitPurchaseBlock(pid: Int) = waitForSharingState("purchase preparation waits on PostgreSQL row lock") {
        sql.queryForObject("SELECT EXISTS(SELECT 1 FROM pg_stat_activity WHERE ?=ANY(pg_blocking_pids(pid)))", Boolean::class.java, pid) == true
    }

    private val purchasePath = "/v1/me/purchase-operations"

    /** OS에서 확인한 조건을 나타내는 합성 구매 JSON을 구성한다. */
    private fun purchaseInput(offer: UUID, id: UUID = UUID.randomUUID(), version: Long = 0, amount: String = "6.98", mappingVersion: Long = 1): String = """{"operationId":"$id","offerId":"$offer","mappingVersion":$mappingVersion,"expectedEntitlementVersion":$version,"displayedPrice":{"amount":"$amount","currency":"SGD"},"locale":"en-SG","storefront":"SGP"}"""

    /** 고정 경로에 실제 구매 준비 HTTP 요청을 보낸다. */
    private fun purchaseCall(subject: UUID, input: String, signed: String = token(subject)): HttpResponse<String> = call(subject, purchasePath, input, signed)

    /** 구매 준비 응답의 HTTP 상태와 캐시 금지 및 요청 ID를 검증한다. */
    private fun purchaseBody(response: HttpResponse<String>, status: Int): JsonNode {
        assertEquals(status, response.statusCode(), "Purchase preparation returned an unexpected status")
        assertEquals("private, no-store", response.headers().firstValue("Cache-Control").orElse(""))
        UUID.fromString(response.headers().firstValue("X-Request-Id").orElseThrow())
        return mapper.readTree(response.body())
    }

    private val offlineManifestPath = "/v1/me/lists/{listId}/download-manifest"
    private val offlinePackagePath = "/v1/me/lists/{listId}/download-stories/{storyId}"
    private val downloadKey by lazy { ECKeyGenerator(Curve.P_256).keyID("offline-a").generate() }
    private val rotatedDownloadKey by lazy { ECKeyGenerator(Curve.P_256).keyID("offline-b").generate() }

    /** 목록 소유·현재 자격·정규 입력·미설정 키를 실제 HTTP 경계에서 구분한다. */
    @Test
    fun offlineDownloadRequiresOwnerAndMembership() = withOffline {
        val owner = member()
        val other = member()
        val list = offlineList(owner.second)
        error(offlineHttp(owner.first, list, signed = ""), 401, "AUTH_REQUIRED")
        error(offlineHttp(owner.first, list, signed = "invalid"), 401, "AUTH_INVALID")
        error(offlineHttp(authUser(), list), 409, "ACCOUNT_NOT_INITIALIZED")
        error(offlineHttp(other.first, list), 404, "RESOURCE_NOT_FOUND")
        error(offlineHttp(owner.first, list), 403, "MEMBERSHIP_REQUIRED")
        shareEntitlement(owner.second, "member")
        error(offlineHttp(owner.first, list), 409, "EMPTY_COLLECTION")
        val article = story(owner.second)
        offlineItem(list, article.first, 0)
        for (query in listOf("?limit=0", "?limit=101", "?limit=1&limit=2", "?knownListVersion=9007199254740992", "?unknown=x")) {
            error(offlineHttp(owner.first, list, query = query), 400, "VALIDATION_FAILED")
        }
        error(offlineHttp(owner.first, list, query = "?cursor=invalid"), 400, "INVALID_CURSOR")
        error(offlineHttp(owner.first, list, query = "?knownListVersion=9007199254740991"), 409, "COLLECTION_CHANGED")
        error(offlineHttp(owner.first, list, withBody = true), 400, "VALIDATION_FAILED")
        assertTrue(body(offlineHttp(owner.first, list))["list"]["isPrivate"].asBoolean())
        context.close()
        launch()
        error(offlineHttp(owner.first, list), 503, "ASSET_METADATA_UNAVAILABLE")
    }

    /** 전체 descriptor를 결속하고 응답 한도에 맞춰 완전한 항목만 페이지로 반환한다. */
    @Test
    fun offlineDownloadUsesBoundedPagesAndDetectsOffPageChanges() = withOffline {
        val owner = member()
        shareEntitlement(owner.second, "friend")
        val list = offlineList(owner.second)
        val ids = List(101) { index -> story(owner.second, title = "오프라인 ${index + 1}").first }
        ids.forEachIndexed { index, id -> offlineItem(list, id, index) }
        val attempted = ReadingJdbcObservation.queries.get()
        val short = body(offlineHttp(owner.first, list, query = "?limit=1"))
        val small = ReadingJdbcObservation.queries.get() - attempted
        val statement = java.util.concurrent.atomic.AtomicReference<Pair<String, Array<*>>>()
        ReadingJdbcObservation.afterSuccessfulQuery.set { text, args ->
            if (text.contains(" AS note_hash")) statement.compareAndSet(null, text to (args.last() as Array<*>))
        }
        val before = ReadingJdbcObservation.queries.get()
        val wide = try {
            offlineHttp(owner.first, list, query = "?limit=100")
        } finally {
            ReadingJdbcObservation.afterSuccessfulQuery.set(null)
        }
        val wideCount = ReadingJdbcObservation.queries.get() - before
        val maximum = body(wide)
        val large = wide.body().toByteArray(Charsets.UTF_8).size
        assertEquals(100, maximum["items"].size())
        assertEquals(101, maximum["totalItems"].asInt())
        assertEquals(short["snapshotId"], maximum["snapshotId"])
        assertTrue(wideCount <= small + 25)
        println("Offline manifest JDBC small=$small maximum=$wideCount bytes=$large candidates=101")
        println("Offline manifest plan ${membershipPlan(checkNotNull(statement.get()), readOnly = true)}")
        val tail = body(offlineHttp(owner.first, list, query = "?limit=100&cursor=${maximum["nextCursor"].asText()}"))
        assertEquals(ids.last().toString(), tail["items"][0]["storyId"].asText())
        assertTrue(tail["nextCursor"].isNull)
        val cursor = short["nextCursor"].asText()
        error(offlineHttp(owner.first, list, query = "?limit=2&cursor=$cursor"), 400, "INVALID_CURSOR")
        error(offlineHttp(owner.first, list, query = "?limit=1&cursor=${corruptOffline(cursor)}"), 400, "INVALID_CURSOR")
        sql.update("UPDATE app.list_item SET note='페이지 밖 변경' WHERE list_id=? AND story_id=?", list, ids.last())
        error(offlineHttp(owner.first, list, query = "?limit=1&cursor=$cursor"), 409, "CURSOR_STALE")
        val notes = "n".repeat(32768)
        sql.update("UPDATE app.list_item SET note=? WHERE list_id=?", notes, list)
        val limited = offlineHttp(owner.first, list, query = "?limit=100")
        val page = body(limited)
        assertTrue(page["items"].size() in 1..99)
        assertTrue(limited.body().toByteArray(Charsets.UTF_8).size < 2 * 1024 * 1024)
        val rest = body(offlineHttp(owner.first, list, query = "?limit=100&cursor=${page["nextCursor"].asText()}"))
        assertEquals(page["items"].size(), rest["items"][0]["position"].asInt())
        assertEquals(page["snapshotId"], rest["snapshotId"])
    }

    /** 기존 본문·bundle·실제 로컬 파일을 모두 결속하고 GET은 원본을 변경하지 않는다. */
    @Test
    fun offlineDownloadBindsExactBodyAndAllFiles() = withOffline {
        val owner = member()
        val subscription = shareEntitlement(owner.second, "member")
        val list = offlineList(owner.second)
        val photo = offlinePhoto(owner.second)
        val additional = offlinePhoto(owner.second)
        val original = story(
            owner.second,
            "reference",
            """{"blocks":[{"kind":"image","assetId":"${photo.first}","bundleKey":null,"description":"설명","caption":"사진","width":1,"height":1},{"kind":"image","assetId":"${additional.first}","bundleKey":null,"description":"둘째 파일","caption":"","width":1,"height":1},{"kind":"image","assetId":null,"bundleKey":"synthetic/cover","description":"번들","caption":"","width":1,"height":1}]}""",
            """{"bodyCoverage":"captured","hero":{"kind":"asset","assetId":"${photo.first}","description":"표지"}}""",
        )
        imageReference(original.second, photo.first, "hero", 0)
        imageReference(original.second, photo.first, "block:0", 0)
        imageReference(original.second, additional.first, "block:1", 1)
        offlineItem(list, original.first, 0, "내 비공개 메모")
        val exact = body(get(original.first, owner.first))
        val writes = ReadingJdbcObservation.updates.get()
        val manifest = body(offlineHttp(owner.first, list))
        assertEquals(0, audioFixture.signs.get())
        assertEquals("eligible", manifest["items"][0]["status"].asText())
        val before = ReadingJdbcObservation.queries.get()
        val captured = java.util.concurrent.atomic.AtomicReference<Pair<String, Array<*>>>()
        ReadingJdbcObservation.afterSuccessfulQuery.set { statement, args ->
            if (statement.startsWith("SELECT s.*,r.story_id AS revision_story")) captured.compareAndSet(null, statement to (args.last() as Array<*>))
        }
        val response = try {
            packageHttp(owner.first, list, manifest, 0)
        } finally {
            ReadingJdbcObservation.afterSuccessfulQuery.set(null)
        }
        val pack = body(response)
        val queries = ReadingJdbcObservation.queries.get() - before
        println("Offline package JDBC queries=$queries bytes=${response.body().toByteArray(Charsets.UTF_8).size} signs=${audioFixture.signs.get()}")
        println("Offline package plan ${membershipPlan(checkNotNull(captured.get()), readOnly = true)}")
        assertEquals(writes, ReadingJdbcObservation.updates.get())
        assertEquals(exact, pack["body"]["story"])
        assertEquals(manifest["items"][0]["bodyHash"], pack["bodyHash"])
        assertEquals(independentOfflineHash(pack["body"]), pack["bodyHash"].asText())
        assertFalse(pack.toString().contains("내 비공개 메모"))
        val grant = checkedGrant(pack["offlineGrant"].asText(), downloadKey)
        assertEquals(pack["bodyHash"].asText(), grant.getStringClaim("bodyHash"))
        assertEquals(original.first.toString(), grant.getStringClaim("storyId"))
        assertEquals("story", grant.getStringClaim("scope"))
        assertEquals(independentOfflineHash(mapper.valueToTree(pack["files"].map { it["asset"] })), grant.getStringClaim("assetSetHash"))
        assertEquals(3, pack["files"].size())
        assertEquals(2, audioFixture.signs.get())
        val bundle = pack["files"].first { it["asset"]["origin"].asText() == "bundle" }
        assertTrue(bundle["url"].isNull && bundle["expiresAt"].isNull)
        assertEquals(offlineBundleBytes.size, bundle["asset"]["byteLength"].asInt())
        assertEquals(photoDigest(offlineBundleBytes), bundle["asset"]["sha256"].asText())
        val local = pack["files"].first { it["asset"]["origin"].asText() == "local" }
        val url = URI(local["url"].asText())
        val storage = HttpRequest.newBuilder(URI("http://${url.rawAuthority}${url.rawPath}?${url.rawQuery}")).GET().build()
        val bytes = client.send(storage, HttpResponse.BodyHandlers.ofByteArray()).body()
        assertEquals(local["asset"]["byteLength"].asInt(), bytes.size)
        assertEquals(local["asset"]["sha256"].asText(), photoDigest(bytes))
        assertEquals("image/png", local["asset"]["mimeType"].asText())
        assertTrue(Instant.parse(local["expiresAt"].asText()) <= Instant.now().plusSeconds(60))
        val short = Instant.now().plusSeconds(20).truncatedTo(ChronoUnit.SECONDS)
        sql.update("UPDATE app.subscription_item SET access_until=? WHERE subscription_id=?", java.sql.Timestamp.from(short), subscription)
        val narrowed = body(packageHttp(owner.first, list, manifest, 0))
        assertTrue(narrowed["files"].filter { it["expiresAt"].isTextual }.all { Instant.parse(it["expiresAt"].asText()) <= short })
        val last = listOf(photo, additional).maxBy { it.first.toString() }
        audioFixture.objects.remove(last.second)
        val signs = audioFixture.signs.get()
        val failed = packageHttp(owner.first, list, manifest, 0)
        error(failed, 503, "ASSET_METADATA_UNAVAILABLE")
        assertEquals(signs + 2, audioFixture.signs.get())
        assertFalse(failed.body().contains("private-final"))
    }

    /** 사진 권리 미확인과 차단된 글은 전체 완료로 표현하지 않는다. */
    @Test
    fun offlineDownloadSeparatesRightsAndUnavailableItems() = withOffline {
        val owner = member()
        val writer = member()
        shareEntitlement(owner.second, "member")
        val list = offlineList(owner.second)
        val asset = UUID.randomUUID()
        val metadata = """{"imageUrl":"https://images.unsplash.com/fixture","photographerName":"사진가","photographerUrl":"https://unsplash.com/@fixture","providerName":"Unsplash","providerUrl":"https://unsplash.com/"}"""
        sql.update("INSERT INTO app.asset(id,uploader_id,purpose,origin,state,provider_asset_id,width,height,provider_metadata,ready_at) VALUES(?,?,'editor','unsplash','ready',?,1,1,?::jsonb,CURRENT_TIMESTAMP)", asset, owner.second, asset.toString(), metadata)
        val source = story(owner.second, "leveled", """{"facts":["자료"],"interpretation":[]}""", """{"hero":{"kind":"asset","assetId":"$asset","description":"설명"}}""")
        imageReference(source.second, asset, "hero", 0)
        val blocked = story(writer.second)
        offlineItem(list, source.first, 0)
        offlineItem(list, blocked.first, 1, "비노출 메모")
        sql.update("INSERT INTO app.block(actor_id,writer_id,active) VALUES(?,?,true)", owner.second, writer.second)
        val manifest = body(offlineHttp(owner.first, list))
        assertEquals("rightsUnverified", manifest["items"][0]["status"].asText())
        assertEquals("providerConfirmationRequired", manifest["items"][0]["assets"][0]["offlineDisposition"].asText())
        assertTrue(manifest["items"][0]["assets"][0]["evidenceRef"].isNull)
        assertEquals("unavailable", manifest["items"][1]["status"].asText())
        assertTrue(manifest["items"][1]["note"].isNull)
        error(packageHttp(owner.first, list, manifest, 0), 409, "ASSET_OFFLINE_RIGHTS_UNVERIFIED")
        error(packageHttp(owner.first, list, manifest, 1, version = "cv1:${blocked.second}:body"), 403, "STORY_ACCESS_DENIED")
        assertEquals(0, audioFixture.signs.get())
        context.close()
        launchOffline(downloadKey, includeBundle = false)
        val bundle = story(owner.second, presentation = """{"bodyCoverage":"captured","hero":{"kind":"bundle","bundleKey":"synthetic/cover","description":""}}""")
        val missing = offlineList(owner.second)
        offlineItem(missing, bundle.first, 0)
        error(offlineHttp(owner.first, missing), 503, "ASSET_METADATA_UNAVAILABLE")
    }

    /** 전체 목록을 읽는 동안 자격이 끝나면 이미 만료된 manifest를 반환하지 않는다. */
    @Test
    fun offlineDownloadRejectsManifestThatExpiresDuringRead() = withOffline {
        val owner = member()
        val subscription = shareEntitlement(owner.second, "member")
        val list = offlineList(owner.second)
        offlineItem(list, story(owner.second).first, 0)
        val cutoff = Instant.now().plusSeconds(40).truncatedTo(ChronoUnit.SECONDS)
        sql.update("UPDATE app.subscription_item SET access_until=? WHERE subscription_id=?", java.sql.Timestamp.from(cutoff), subscription)
        val clock = context.getBean(ReadingMembershipClock::class.java)
        clock.fixed.set(cutoff.minusSeconds(1))
        val response = withMembershipReadPaused("AS revision_story", { offlineHttp(owner.first, list) }) {
            clock.fixed.set(cutoff)
        }
        error(response, 403, "MEMBERSHIP_REQUIRED")
        assertEquals(0, audioFixture.signs.get())
    }

    /** 확인 해시와 다른 final 키가 있으면 양쪽 경로에서 서명 전에 실패한다. */
    @Test
    fun offlineDownloadRejectsInconsistentFinalObjectBeforeAnySigning() = withOffline {
        val owner = member()
        shareEntitlement(owner.second, "member")
        val list = offlineList(owner.second)
        val photo = offlinePhoto(owner.second)
        val article = story(owner.second, presentation = """{"bodyCoverage":"captured","hero":{"kind":"asset","assetId":"${photo.first}","description":"표지"}}""")
        imageReference(article.second, photo.first, "hero", 0)
        offlineItem(list, article.first, 0)
        val first = body(offlineHttp(owner.first, list))
        val otherPath = "final/${photo.first}/1/${"a".repeat(64)}.png"
        assertEquals(1, sql.update("UPDATE app.asset SET storage_key=? WHERE id=?", otherPath, photo.first))
        error(offlineHttp(owner.first, list), 503, "ASSET_METADATA_UNAVAILABLE")
        error(packageHttp(owner.first, list, first, 0), 503, "ASSET_METADATA_UNAVAILABLE")
        assertEquals(1, sql.update("UPDATE app.asset SET storage_bucket='private-staging',storage_key=? WHERE id=?", photo.second, photo.first))
        error(offlineHttp(owner.first, list), 503, "ASSET_METADATA_UNAVAILABLE")
        error(packageHttp(owner.first, list, first, 0), 503, "ASSET_METADATA_UNAVAILABLE")
        assertEquals(0, audioFixture.signs.get())
    }

    /** 각 다운로드 조회의 요청 예산이 계정별로 격리되고 다음 분에 회복하는지 확인한다. */
    @Test
    fun offlineDownloadLimitsEachAccountAndRecoversNextMinute() = withOffline {
        val owner = member()
        val other = member()
        shareEntitlement(owner.second, "member")
        shareEntitlement(other.second, "friend")
        val article = story(owner.second).first
        val list = offlineList(owner.second).also { offlineItem(it, article, 0) }
        val otherList = offlineList(other.second).also { offlineItem(it, article, 0) }
        val clock = context.getBean(ReadingMembershipClock::class.java)
        val window = Instant.now().truncatedTo(ChronoUnit.MINUTES).plusSeconds(120)
        clock.fixed.set(window)
        val first = body(offlineHttp(owner.first, list))
        repeat(119) { body(offlineHttp(owner.first, list)) }
        error(offlineHttp(owner.first, list), 429, "RATE_LIMITED", "60")
        val otherManifest = body(offlineHttp(other.first, otherList))
        repeat(120) { body(packageHttp(owner.first, list, first, 0)) }
        error(packageHttp(owner.first, list, first, 0), 429, "RATE_LIMITED", "60")
        body(packageHttp(other.first, otherList, otherManifest, 0))
        clock.fixed.set(window.plusSeconds(59))
        error(offlineHttp(owner.first, list), 429, "RATE_LIMITED", "1")
        error(packageHttp(owner.first, list, first, 0), 429, "RATE_LIMITED", "1")
        clock.fixed.set(window.plusSeconds(60))
        val renewed = body(offlineHttp(owner.first, list))
        assertEquals(first["snapshotId"], renewed["snapshotId"])
        body(packageHttp(owner.first, list, renewed, 0))
        assertEquals(0, audioFixture.signs.get())
    }

    /** 현재 자격의 연속 구간과 이전 공개 키, 잘못된 scope·문맥·만료를 확인한다. */
    @Test
    fun offlineDownloadChecksGrantRotationAndContinuousTerm() = withOffline {
        val owner = member()
        val first = shareEntitlement(owner.second, "friend")
        val second = shareEntitlement(owner.second, "member", provider = "google")
        val list = offlineList(owner.second)
        val original = story(owner.second)
        offlineItem(list, original.first, 0)
        val end = Instant.now().plusSeconds(85).truncatedTo(ChronoUnit.SECONDS).plusMillis(700)
        val extended = end.plusSeconds(60)
        assertEquals(1, sql.update("UPDATE app.subscription_item SET access_until=? WHERE subscription_id=?", java.sql.Timestamp.from(end), first))
        assertEquals(1, sql.update("UPDATE app.subscription_item SET access_from=?,access_until=? WHERE subscription_id=?", java.sql.Timestamp.from(end), java.sql.Timestamp.from(extended), second))
        val manifest = body(offlineHttp(owner.first, list))
        val originalToken = manifest["offlineGrant"].asText()
        val claims = checkedGrant(originalToken, downloadKey)
        assertEquals(extended.truncatedTo(ChronoUnit.SECONDS), claims.expirationTime.toInstant())
        val otro = offlineList(owner.second)
        offlineItem(otro, original.first, 0)
        error(packageHttp(owner.first, otro, manifest, 0), 409, "OFFLINE_GRANT_INVALID")
        error(packageHttp(owner.first, list, manifest, 0, grant = corruptOffline(originalToken)), 409, "OFFLINE_GRANT_INVALID")
        error(packageHttp(owner.first, list, manifest, 0, grant = "a".repeat(16385)), 400, "VALIDATION_FAILED")
        val pack = body(packageHttp(owner.first, list, manifest, 0))
        error(packageHttp(owner.first, list, manifest, 0, grant = pack["offlineGrant"].asText()), 409, "OFFLINE_GRANT_INVALID")
        context.close()
        launchOffline(rotatedDownloadKey, previous = downloadKey)
        val rotated = body(packageHttp(owner.first, list, manifest, 0))
        assertEquals("story", checkedGrant(rotated["offlineGrant"].asText(), rotatedDownloadKey).getStringClaim("scope"))
        context.close()
        launchOffline(rotatedDownloadKey)
        error(packageHttp(owner.first, list, manifest, 0), 409, "OFFLINE_GRANT_INVALID")
        sql.update("UPDATE app.subscription_item SET access_from=? WHERE subscription_id=?", java.sql.Timestamp.from(end.plusSeconds(1)), second)
        val gap = body(offlineHttp(owner.first, list))
        assertEquals(end.truncatedTo(ChronoUnit.SECONDS), checkedGrant(gap["offlineGrant"].asText(), rotatedDownloadKey).expirationTime.toInstant())
        val testClock = context.getBean(ReadingMembershipClock::class.java)
        testClock.fixed.set(end.minusMillis(100))
        error(offlineHttp(owner.first, list), 403, "MEMBERSHIP_REQUIRED")
        testClock.fixed.set(end.plusSeconds(1))
        error(packageHttp(owner.first, list, gap, 0), 409, "OFFLINE_GRANT_INVALID")
        assertNotNull(body(offlineHttp(owner.first, list))["offlineGrant"].textValue())
    }

    /** 파일 서명 동안 거래를 잡지 않고 늦은 승인 결과를 현재 목록·자격에 다시 대조한다. */
    @Test
    fun offlineDownloadDiscardsLateStorageAuthorization() = withOffline {
        val owner = member()
        val subscription = shareEntitlement(owner.second, "member")
        val list = offlineList(owner.second)
        val photo = offlinePhoto(owner.second)
        val source = story(owner.second, presentation = """{"bodyCoverage":"captured","hero":{"kind":"asset","assetId":"${photo.first}","description":""}}""")
        imageReference(source.second, photo.first, "hero", 0)
        offlineItem(list, source.first, 0)
        /** 외부 서명 요청이 도착한 뒤 독립 DB 거래에서 변경을 확정한다. */
        fun suspendSigning(change: () -> Unit): HttpResponse<String> {
            val manifest = body(offlineHttp(owner.first, list))
            val entered = CountDownLatch(1)
            val release = CountDownLatch(1)
            audioFixture.beforeSign = {
                entered.countDown()
                check(release.await(5, TimeUnit.SECONDS))
            }
            val future = workers.submit<HttpResponse<String>> { packageHttp(owner.first, list, manifest, 0) }
            try {
                assertTrue(entered.await(5, TimeUnit.SECONDS))
                db.admin().use { connection ->
                    connection.createStatement().use { statement ->
                        statement.executeQuery("SELECT count(*) FROM pg_stat_activity WHERE datname=current_database() AND usename='foundation_runtime' AND state='idle in transaction'").use {
                            assertTrue(it.next())
                            assertEquals(0, it.getInt(1))
                        }
                    }
                }
                change()
                release.countDown()
                return future.get(10, TimeUnit.SECONDS)
            } finally {
                release.countDown()
                if (!future.isDone) future.get(10, TimeUnit.SECONDS)
                audioFixture.beforeSign = null
            }
        }
        val changed = suspendSigning { assertEquals(1, sql.update("UPDATE app.list_item SET incarnation=? WHERE list_id=?", UUID.randomUUID(), list)) }
        error(changed, 409, "COLLECTION_CHANGED")
        val revoked = suspendSigning { assertEquals(1, sql.update("UPDATE app.subscription SET normalized_state='revoked' WHERE id=?", subscription)) }
        error(revoked, 403, "MEMBERSHIP_REQUIRED")
        assertFalse(revoked.body().contains("signedURL"))
    }

    /** 불변 본문과 별개로 현재 공개 표시·사진 버전·목록 구성이 바뀌면 이전 자료를 거절한다. */
    @Test
    fun offlineDownloadInvalidatesOldPublicAndAssetEvidence() = withOffline {
        val owner = member()
        shareEntitlement(owner.second, "member")
        val list = offlineList(owner.second)
        val photo = offlinePhoto(owner.second)
        val document = """{"schemaVersion":3,"version":1,"title":"제목","body":"앞\n￼\n뒤","blocks":["paragraph","paragraph","paragraph"],"marks":[],"images":[{"id":"photo","offset":2,"assetId":"${photo.first}","source":"library","description":"표시","credit":"","width":1,"height":1}],"mentions":[]}"""
        val (story, revision) = story(owner.second, "written", document, "{}")
        imageReference(revision, photo.first, "image:photo", 2)
        offlineItem(list, story, 0)
        val first = body(offlineHttp(owner.first, list))
        assertEquals("written", body(packageHttp(owner.first, list, first, 0))["body"]["story"]["kind"].asText())
        val avatar = offlinePhoto(owner.second, "profile")
        sql.update("UPDATE app.profile SET name='현재 오프라인 작가',photo_asset_id=?,version=version+1 WHERE user_id=?", avatar.first, owner.second)
        error(packageHttp(owner.first, list, first, 0), 409, "COLLECTION_CHANGED")
        val second = body(offlineHttp(owner.first, list))
        assertEquals(first["items"][0]["contentVersion"], second["items"][0]["contentVersion"])
        assertNotEquals(first["items"][0]["bodyHash"], second["items"][0]["bodyHash"])
        assertTrue(body(packageHttp(owner.first, list, second, 0))["files"].any { it["asset"]["assetId"].asText() == avatar.first.toString() })
        sql.update("UPDATE app.asset SET version=version+1 WHERE id=?", photo.first)
        error(packageHttp(owner.first, list, second, 0), 409, "COLLECTION_CHANGED")
        val third = body(offlineHttp(owner.first, list))
        assertNotEquals(second["snapshotId"], third["snapshotId"])
        error(packageHttp(owner.first, list, third, 0, version = "cv1:$revision:adult"), 409, "CONTENT_CHANGED")
        val leveled = story(owner.second, "leveled", """{"facts":["사실"],"interpretation":["해석"]}""", "{}")
        offlineItem(list, leveled.first, 1)
        db.admin().use { connection ->
            connection.createStatement().use { it.execute("INSERT INTO app.level_content (revision_id,level,paragraphs,example,content_hash) VALUES ('${leveled.second}','adult',ARRAY['설명'],'',decode(repeat('00',32),'hex'))") }
        }
        val fourth = body(offlineHttp(owner.first, list))
        val selected = body(packageHttp(owner.first, list, fourth, 1))["body"]["story"]
        assertEquals("leveled", selected["kind"].asText())
        assertEquals("사실", selected["body"]["facts"][0].asText())
        assertEquals("adult", selected["availableLevels"][0].asText())
        error(packageHttp(owner.first, list, third, 0), 409, "COLLECTION_CHANGED")
        val scope = UUID.randomUUID()
        body(call(owner.first, "/v1/me/library-scopes/$scope", """{"operationId":"${UUID.randomUUID()}","expectedVersion":0,"state":"active"}"""))
        val incarnation = fourth["items"][0]["incarnationId"].asText()
        val removed = offlineListCommand(
            owner.first,
            "/v1/lists/$list/items/$story",
            "DELETE",
            headers = mapOf(
                "Idempotency-Key" to UUID.randomUUID().toString(),
                "X-Expected-Composition-Version" to fourth["list"]["compositionVersion"].asText(),
                "X-Item-Incarnation" to incarnation,
                "X-Library-Scope-Id" to scope.toString(),
            ),
        )["current"]["value"]["removalId"].asText()
        val restored = offlineListCommand(owner.first, "/v1/lists/$list/item-restorations", "POST", """{"operationId":"${UUID.randomUUID()}","removalId":"$removed","scopeId":"$scope"}""")["current"]["value"]["item"]
        assertNotEquals(incarnation, restored["incarnation"].asText())
        error(packageHttp(owner.first, list, fourth, 0), 409, "COLLECTION_CHANGED")
        val fresh = body(offlineHttp(owner.first, list))
        assertEquals(restored["incarnation"], fresh["items"][0]["incarnationId"])
    }

    /** 별도 외부 계정 없이 시계·서명·Storage를 현재 시험 서버에 결속한다. */
    private fun withOffline(run: () -> Unit) {
        context.close()
        audioFixture.reset()
        launchOffline(downloadKey)
        audioFixture.now = { context.getBean(ReadingMembershipClock::class.java).instant() }
        try {
            run()
        } finally {
            context.close()
            audioFixture.reset()
            launch()
        }
    }

    /** 검증된 bundle 자료와 회전 전 공개 키만 현재 합성 배포에 제공한다. */
    private fun launchOffline(key: ECKey, previous: ECKey? = null, includeBundle: Boolean = true) {
        val properties = mutableMapOf(
            "app.offline-grants.issuer" to "https://offline.example.test",
            "app.offline-grants.signing-jwk" to key.toJSONString(),
            "app.storage-signing.origin" to audioFixture.origin,
            "app.storage-signing.api-key" to "sb_secret_synthetic",
        )
        if (includeBundle) {
            properties.putAll(
                mapOf(
                    "app.offline-bundles.version" to "1",
                    "app.offline-bundles.files[0].key" to "synthetic/cover",
                    "app.offline-bundles.files[0].sha256" to photoDigest(offlineBundleBytes),
                    "app.offline-bundles.files[0].byte-length" to offlineBundleBytes.size.toString(),
                    "app.offline-bundles.files[0].mime-type" to "image/png",
                ),
            )
        }
        if (previous != null) properties["app.offline-grants.previous-public-jwks[0]"] = previous.toPublicJWK().toJSONString()
        launch(voiceProperties = properties)
    }

    private val offlineBundleBytes by lazy {
        java.io.ByteArrayOutputStream().use {
            check(javax.imageio.ImageIO.write(java.awt.image.BufferedImage(1, 1, java.awt.image.BufferedImage.TYPE_INT_RGB), "png", it))
            it.toByteArray()
        }
    }

    /** 본인 private 목록을 시험 전용 DB에 구성한다. */
    private fun offlineList(owner: UUID): UUID = UUID.randomUUID().also {
        sql.update("INSERT INTO app.story_list(id,owner_user_id,kind,name,name_key,description,visibility) VALUES(?,?,'custom',?,?,?,'private')", it, owner, "오프라인 $it", "오프라인 $it", "")
    }

    /** 위치와 incarnation을 고정한 현재 소속을 준비한다. */
    private fun offlineItem(list: UUID, story: UUID, position: Int, note: String? = null) {
        sql.update("INSERT INTO app.list_item(list_id,story_id,incarnation,position,note) VALUES(?,?,?,?,?)", list, story, UUID.randomUUID(), position, note)
    }

    /** 시험 사진 파일의 바이트와 AST의 확인 해시를 실제로 일치시킨다. */
    private fun offlinePhoto(owner: UUID, purpose: String = "editor"): Pair<UUID, String> {
        val asset = UUID.randomUUID()
        val hash = photoDigest(offlineBundleBytes)
        val path = "final/$asset/1/$hash.png"
        audioFixture.objects[path] = offlineBundleBytes
        sql.update("INSERT INTO app.asset(id,uploader_id,purpose,origin,state,storage_bucket,storage_key,mime_type,byte_size,width,height,sha256,ready_at) VALUES(?,?,?,'library','ready','private-final',?,'image/png',?,1,1,decode(?,'hex'),CURRENT_TIMESTAMP)", asset, owner, purpose, path, offlineBundleBytes.size, hash)
        return asset to path
    }

    /** 발행 본문의 실제 사진 보호 참조를 작성한다. */
    private fun imageReference(revision: UUID, asset: UUID, occurrence: String, offset: Int) {
        sql.update("INSERT INTO app.document_reference(id,revision_id,occurrence_key,kind,asset_id,start_offset) VALUES(?,?,?,'image',?,?)", UUID.randomUUID(), revision, occurrence, asset, offset)
    }

    /** 시험 클라이언트에서 내려받은 실제 파일의 SHA-256을 확인한다. */
    private fun photoDigest(value: ByteArray): String = java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(value))

    /** 실제 목록 제거 및 복구 API로 오프라인 소속의 교체를 재현한다. */
    private fun offlineListCommand(subject: UUID, path: String, method: String, input: String? = null, headers: Map<String, String> = emptyMap()): JsonNode {
        val request = HttpRequest.newBuilder(URI("http://127.0.0.1:$port$path")).timeout(java.time.Duration.ofSeconds(10))
            .header("Authorization", "Bearer ${token(subject)}")
        headers.forEach(request::header)
        val data = if (input == null) {
            HttpRequest.BodyPublishers.noBody()
        } else {
            request.header("Content-Type", "application/json")
            HttpRequest.BodyPublishers.ofString(input)
        }
        return body(client.send(request.method(method, data).build(), HttpResponse.BodyHandlers.ofString()))
    }

    /** 실제 응답의 본문과 파일 집합을 ECMAScript 순서로 독립 해시한다. */
    private fun independentOfflineHash(value: JsonNode): String {
        val script = """
            const value = JSON.parse(require('fs').readFileSync(0, 'utf8'));
            function canon(value) {
              if (Array.isArray(value)) return '[' + value.map(canon).join(',') + ']';
              if (value !== null && typeof value === 'object') return '{' + Object.keys(value).sort().map(key => JSON.stringify(key) + ':' + canon(value[key])).join(',') + '}';
              return JSON.stringify(value);
            }
            console.log(require('crypto').createHash('sha256').update(canon(value)).digest('hex'));
        """.trimIndent()
        val node = ProcessBuilder("node", "-e", script).redirectErrorStream(true).start()
        try {
            node.outputStream.use { it.write(mapper.writeValueAsBytes(value)) }
            assertTrue(node.waitFor(5, TimeUnit.SECONDS))
            assertEquals(0, node.exitValue())
            return node.inputStream.bufferedReader().readText().trim()
        } finally {
            node.destroyForcibly()
        }
    }

    /** 시험 클라이언트가 가진 공개 키로 실제 ES256 서명을 독립 검증한다. */
    private fun checkedGrant(token: String, key: ECKey): JWTClaimsSet {
        val jwt = SignedJWT.parse(token)
        assertEquals(JWSAlgorithm.ES256, jwt.header.algorithm)
        assertEquals("kostolany-offline+jwt", jwt.header.type.type)
        assertTrue(jwt.verify(ECDSAVerifier(key.toPublicJWK())))
        return jwt.jwtClaimsSet
    }

    /** compact 값의 서명 시작 문자를 교체해 확실한 바이트 변조를 만든다. */
    private fun corruptOffline(token: String): String {
        val start = token.lastIndexOf('.') + 1
        return token.replaceRange(start, start + 1, if (token[start] == 'A') "B" else "A")
    }

    /** 현재 manifest의 소속으로 다운로드를 요청하고 필요 시 반례만 치환한다. */
    private fun packageHttp(subject: UUID, list: UUID, manifest: JsonNode, index: Int, version: String? = null, grant: String = manifest["offlineGrant"].asText()): HttpResponse<String> {
        val item = manifest["items"][index]
        val content = version ?: item["contentVersion"].asText()
        val query = "?snapshotId=${manifest["snapshotId"].asText()}&incarnationId=${item["incarnationId"].asText()}&contentVersion=$content"
        return offlineHttp(subject, list, item["storyId"].asText(), query, grant)
    }

    /** 실제 루프백 HTTP를 호출하고 검사기에 공급할 합성 표본에서 권한 원문을 제거한다. */
    private fun offlineHttp(subject: UUID, list: UUID, story: String? = null, query: String = "", grant: String? = null, signed: String = token(subject), withBody: Boolean = false): HttpResponse<String> {
        val template = if (story == null) offlineManifestPath else offlinePackagePath
        val path = template.replace("{listId}", list.toString()).replace("{storyId}", story.orEmpty())
        val request = HttpRequest.newBuilder(URI("http://127.0.0.1:$port$path$query")).timeout(java.time.Duration.ofSeconds(15))
        if (signed.isNotEmpty()) request.header("Authorization", "Bearer $signed")
        if (grant != null) request.header("X-Offline-Grant", grant)
        if (withBody) request.header("Content-Type", "application/json").method("GET", HttpRequest.BodyPublishers.ofString("{}")) else request.GET()
        val response = client.send(request.build(), HttpResponse.BodyHandlers.ofString())
        val captured = mapper.readTree(response.body()) as ObjectNode
        if (captured.has("offlineGrant")) captured.put("offlineGrant", "synthetic-redacted")
        captured.path("files").forEach { if (it.path("url").isTextual) (it as ObjectNode).put("url", "https://storage.example.test/redacted") }
        observations.add(mapOf("path" to template, "method" to "get", "status" to response.statusCode(), "request" to null, "response" to captured))
        return response
    }

    /** 실제 분할·합성·조립·서명 뒤 두 계정이 독립 준비에서 같은 음원을 사용한다. */
    @Test
    fun audioPreparationAssemblesAndReusesVerifiedResource() = withAudioFixture {
        val first = member()
        val second = member()
        shareEntitlement(first.second, "member")
        shareEntitlement(second.second, "friend")
        val text = "첫 문단 á 👩‍👧 입니다. ".repeat(5) + "\n\n마지막 문단을 포함해요."
        val article = story(first.second, payload = referenceAudio(text))
        val command = prepareAudioCommand(first.first, article)
        val prepareQueries = ReadingJdbcObservation.queries.get()
        val initialResponse = call(first.first, audioPath, command)
        val initial = audioResponse(initialResponse, 202)
        println("Audio preparation accept JDBC=${ReadingJdbcObservation.queries.get() - prepareQueries} bytes=${initialResponse.body().toByteArray(Charsets.UTF_8).size} starts=${audioFixture.starts.get()}")
        val id = UUID.fromString(initial["preparationId"].asText())
        val shared = prepareAudioCommand(second.first, article)
        assertEquals("preparing", audioResponse(call(second.first, audioPath, shared), 202)["status"].asText())
        val resource = sql.queryForObject("SELECT resource_id FROM app.audio_preparation WHERE id=?", UUID::class.java, id)!!
        val protection = sql.queryForObject("SELECT protected_until FROM app.audio_resource WHERE id=?", java.sql.Timestamp::class.java, resource)
        assertEquals(0, audioFixture.starts.get())
        val replayQueries = ReadingJdbcObservation.queries.get()
        val replay = call(first.first, audioPath, command)
        assertEquals("preparing", audioResponse(replay, 200)["status"].asText())
        println("Audio preparation replay JDBC=${ReadingJdbcObservation.queries.get() - replayQueries} bytes=${replay.body().toByteArray(Charsets.UTF_8).size} starts=${audioFixture.starts.get()}")
        assertEquals(protection, sql.queryForObject("SELECT protected_until FROM app.audio_resource WHERE id=?", java.sql.Timestamp::class.java, resource))
        error(call(second.first, "$audioPath/$id"), 404, "RESOURCE_NOT_FOUND")
        val count = sql.queryForObject("SELECT count(*) FROM app.audio_segment WHERE resource_id=?", Int::class.java, resource)!!
        assertTrue(count > 1)
        val claimPlan = java.util.concurrent.atomic.AtomicReference<Pair<String, Array<*>>>()
        ReadingJdbcObservation.afterSuccessfulQuery.set { statement, args ->
            if (statement.contains("FROM app.audio_resource WHERE next_attempt_at")) claimPlan.compareAndSet(null, statement to (args.last() as Array<*>))
        }
        try {
            audioWorker()
        } finally {
            ReadingJdbcObservation.afterSuccessfulQuery.set(null)
        }
        println("Audio preparation due plan ${membershipPlan(checkNotNull(claimPlan.get()), readOnly = false)}")
        repeat(count - 1) { audioWorker() }
        assertEquals("preparing", body(call(first.first, "$audioPath/$id"))["status"].asText())
        assertEquals(0, audioFixture.signs.get())
        audioWorker()
        assertEquals("제목\n\n$text", audioFixture.inputs.joinToString(""))
        val signs = audioFixture.signs.get()
        val writes = ReadingJdbcObservation.updates.get()
        val queries = ReadingJdbcObservation.queries.get()
        val planInput = java.util.concurrent.atomic.AtomicReference<Pair<String, Array<*>>>()
        ReadingJdbcObservation.afterSuccessfulQuery.set { statement, args ->
            if (statement.contains("LEFT JOIN app.audio_resource")) planInput.compareAndSet(null, statement to (args.last() as Array<*>))
        }
        val readyResponse = try {
            call(first.first, "$audioPath/$id")
        } finally {
            ReadingJdbcObservation.afterSuccessfulQuery.set(null)
        }
        val ready = body(readyResponse)["resource"]
        val queried = ReadingJdbcObservation.queries.get() - queries
        assertEquals(writes, ReadingJdbcObservation.updates.get())
        assertEquals(signs + 1, audioFixture.signs.get())
        assertTrue(queried in 1..16)
        println("Audio preparation poll JDBC=$queried bytes=${readyResponse.body().toByteArray(Charsets.UTF_8).size} signing=1")
        println("Audio preparation lookup plan ${membershipPlan(checkNotNull(planInput.get()), readOnly = true)}")
        assertEquals(resource.toString(), ready["id"].asText())
        assertTrue(ready["durationMs"].asLong() >= count * 100L)
        val stream = ready["streamUrl"].asText()
        assertTrue(stream.startsWith("https://127.0.0.1:") && stream.contains("/private-audio/audio/$resource/1/"))
        val finalPath = URI(stream).path.substringAfter("private-audio/")
        val bytes = checkNotNull(audioFixture.objects[finalPath])
        assertEquals(bytes.size.toLong(), ready["byteLength"].asLong())
        assertEquals(java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(bytes)), ready["sha256"].asText())
        val secondPrepared = audioResponse(call(second.first, audioPath, shared), 200)
        assertEquals(resource.toString(), secondPrepared["resource"]["id"].asText())
        assertEquals(count, audioFixture.starts.get())
        assertEquals(protection, sql.queryForObject("SELECT protected_until FROM app.audio_resource WHERE id=?", java.sql.Timestamp::class.java, resource))
        val clock = context.getBean(ReadingMembershipClock::class.java)
        val initialNow = clock.instant()
        clock.fixed.set(initialNow.plusSeconds(61))
        val refreshed = body(call(first.first, "$audioPath/$id"))["resource"]
        assertTrue(Instant.parse(refreshed["expiresAt"].asText()) > Instant.parse(ready["expiresAt"].asText()))
        sql.update("UPDATE app.audio_resource SET protected_until=? WHERE id=?", java.sql.Timestamp.from(clock.instant().plusSeconds(5)), resource)
        val short = body(call(first.first, "$audioPath/$id"))["resource"]
        assertTrue(Instant.parse(short["expiresAt"].asText()) <= clock.instant().plusSeconds(5))
        clock.fixed.set(clock.instant().plusSeconds(5))
        assertEquals("unavailable", body(call(first.first, "$audioPath/$id"))["status"].asText())
        val replacement = prepareAudioCommand(first.first, article)
        assertEquals("ready", audioResponse(call(first.first, audioPath, replacement), 200)["status"].asText())
        val beforeInvalidKey = audioFixture.signs.get()
        sql.update("UPDATE app.audio_resource SET storage_key=? WHERE id=?", "audio/$resource/1/part-0.mp3", resource)
        assertEquals("unavailable", body(call(first.first, "$audioPath/$id"))["status"].asText())
        assertEquals(beforeInvalidKey, audioFixture.signs.get())
        sql.update("UPDATE app.audio_resource SET storage_key=? WHERE id=?", finalPath, resource)
        audioFixture.objects.remove(finalPath)
        assertEquals("unavailable", body(call(first.first, "$audioPath/$id"))["status"].asText())
        assertEquals(count, audioFixture.starts.get())
    }

    /** 전송 후 응답 유실·결과 미확정·잘못된 파일을 서로 다른 결과로 보존한다. */
    @Test
    fun audioPreparationDoesNotChargeAgainAfterLostStart() = withAudioFixture {
        val actor = member()
        shareEntitlement(actor.second, "member")
        val command = prepareAudioCommand(actor.first, story(actor.second))
        val id = audioResponse(call(actor.first, audioPath, command), 202)["preparationId"].asText()
        audioFixture.mode = "lost"
        audioWorker()
        assertEquals("unknown", body(call(actor.first, "$audioPath/$id"))["status"].asText())
        assertEquals("unknown", audioResponse(call(actor.first, audioPath, command), 200)["status"].asText())
        audioAdvance(15)
        audioWorker()
        audioWorker()
        assertEquals("ready", body(call(actor.first, "$audioPath/$id"))["status"].asText())
        val first = audioFixture.starts.get()
        assertTrue(first in 1..2, "Only the original external starts may occur")
        assertEquals(1, audioFixture.inspections.get())

        audioFixture.mode = "lost-no-proof"
        val absent = audioResponse(call(actor.first, audioPath, prepareAudioCommand(actor.first, story(actor.second))), 202)["preparationId"].asText()
        audioWorker()
        audioAdvance(15)
        audioWorker()
        assertEquals("unknown", body(call(actor.first, "$audioPath/$absent"))["status"].asText())
        assertEquals(first + 1, audioFixture.starts.get())
        assertEquals(2, audioFixture.inspections.get())

        audioFixture.mode = "malformed"
        val malformed = audioResponse(call(actor.first, audioPath, prepareAudioCommand(actor.first, story(actor.second))), 202)["preparationId"].asText()
        audioWorker()
        val failed = body(call(actor.first, "$audioPath/$malformed"))
        assertEquals("failed", failed["status"].asText())
        assertEquals("AUDIO_FILE_INVALID", failed["errorCode"].asText())
        assertTrue(failed["resource"].isNull)
    }

    /** 실제 actor 잠금 경합에서 동일 명령을 합류시키고 서명 중 철회를 재검사한다. */
    @Test
    fun audioPreparationSerializesReplayAndDiscardsRevokedGrant() = withAudioFixture {
        val actor = member()
        val other = member()
        val subscription = shareEntitlement(actor.second, "member")
        shareEntitlement(other.second, "member")
        val article = story(other.second)
        val command = prepareAudioCommand(actor.first, article)
        val entered = java.util.concurrent.CountDownLatch(2)
        val both = db.admin().use { locking ->
            locking.autoCommit = false
            val pid = locking.createStatement().use { st ->
                st.executeQuery("SELECT pg_backend_pid()").use { rs ->
                    rs.next()
                    rs.getInt(1)
                }
            }
            locking.prepareStatement("SELECT id FROM app.app_user WHERE id=? FOR NO KEY UPDATE").use { st ->
                st.setObject(1, actor.second)
                st.executeQuery().close()
            }
            val tasks = List(2) {
                workers.submit<HttpResponse<String>> {
                    entered.countDown()
                    call(actor.first, audioPath, command)
                }
            }
            try {
                assertTrue(entered.await(5, TimeUnit.SECONDS))
                waitForSharingState("audio requests are waiting for the owner") {
                    sql.queryForObject("SELECT count(*) FROM pg_stat_activity WHERE ?=ANY(pg_blocking_pids(pid))", Int::class.java, pid)!! > 0
                }
                locking.commit()
                tasks.map { it.get(10, TimeUnit.SECONDS) }
            } finally {
                locking.rollback()
                tasks.forEach { it.cancel(true) }
            }
        }
        assertEquals(listOf(200, 202), both.map { it.statusCode() }.sorted())
        val id = audioResponse(both.first { it.statusCode() == 202 }, 202)["preparationId"].asText()
        error(call(other.first, audioPath, command), 409, "OPERATION_CONFLICT")
        error(call(actor.first, audioPath, command.replace("\"voiceId\":\"emma\"", "\"voiceId\":\"hans\"")), 409, "OPERATION_CONFLICT")
        audioWorker()
        audioWorker()
        sql.update("INSERT INTO app.block(actor_id,writer_id,active) VALUES(?,?,true)", actor.second, other.second)
        error(call(actor.first, "$audioPath/$id"), 403, "STORY_ACCESS_DENIED")
        assertEquals(0, audioFixture.signs.get())
        sql.update("DELETE FROM app.block WHERE actor_id=? AND writer_id=?", actor.second, other.second)
        val enteredSigner = java.util.concurrent.CountDownLatch(1)
        val resumeSigner = java.util.concurrent.CountDownLatch(1)
        audioFixture.beforeSign = {
            enteredSigner.countDown()
            check(resumeSigner.await(5, TimeUnit.SECONDS))
        }
        val pending = workers.submit<HttpResponse<String>> { call(actor.first, "$audioPath/$id") }
        try {
            assertTrue(enteredSigner.await(5, TimeUnit.SECONDS))
            sql.update("UPDATE app.verified_transaction SET revoked_at=clock_timestamp() WHERE subscription_id=?", subscription)
            resumeSigner.countDown()
            val result = pending.get(10, TimeUnit.SECONDS)
            error(result, 403, "MEMBERSHIP_REQUIRED")
            assertFalse(result.body().contains("streamUrl"))
        } finally {
            resumeSigner.countDown()
            pending.cancel(true)
            audioFixture.beforeSign = null
        }
        assertEquals(1, audioFixture.starts.get())
    }

    /** 다음 generation으로 넘어간 후 옛 외부 결과를 객체나 준비에 반영하지 않는다. */
    @Test
    fun audioPreparationRejectsLateGeneration() = withAudioFixture {
        val actor = member()
        shareEntitlement(actor.second, "member")
        val id = UUID.fromString(audioResponse(call(actor.first, audioPath, prepareAudioCommand(actor.first, story(actor.second))), 202)["preparationId"].asText())
        val resource = sql.queryForObject("SELECT resource_id FROM app.audio_preparation WHERE id=?", UUID::class.java, id)!!
        val waiting = java.util.concurrent.CountDownLatch(1)
        val release = java.util.concurrent.CountDownLatch(1)
        audioFixture.afterStart = {
            waiting.countDown()
            check(release.await(5, TimeUnit.SECONDS))
        }
        val task = workers.submit { audioWorker() }
        try {
            assertTrue(waiting.await(5, TimeUnit.SECONDS))
            assertEquals("sending", sql.queryForObject("SELECT state FROM app.audio_segment WHERE resource_id=?", String::class.java, resource))
            sql.update("UPDATE app.audio_resource SET generation=generation+1,next_attempt_at=NULL,lease_token=NULL,lease_until=NULL WHERE id=?", resource)
            release.countDown()
            task.get(10, TimeUnit.SECONDS)
            assertEquals("unavailable", body(call(actor.first, "$audioPath/$id"))["status"].asText())
            assertEquals(0, audioFixture.creations.get())
        } finally {
            release.countDown()
            task.cancel(true)
            audioFixture.afterStart = null
        }
    }

    /** 임대가 끝난 작업의 응답은 폐기하고 새 작업자는 이미 접수한 결과만 읽는다. */
    @Test
    fun audioPreparationRecoversAfterLeaseExpiryWithoutAnotherStart() = withAudioFixture {
        val actor = member()
        shareEntitlement(actor.second, "member")
        val id = UUID.fromString(audioResponse(call(actor.first, audioPath, prepareAudioCommand(actor.first, story(actor.second))), 202)["preparationId"].asText())
        val resource = sql.queryForObject("SELECT resource_id FROM app.audio_preparation WHERE id=?", UUID::class.java, id)!!
        val entered = java.util.concurrent.CountDownLatch(1)
        val resume = java.util.concurrent.CountDownLatch(1)
        audioFixture.afterStart = {
            entered.countDown()
            check(resume.await(5, TimeUnit.SECONDS))
        }
        val first = workers.submit { audioWorker() }
        try {
            assertTrue(entered.await(5, TimeUnit.SECONDS))
            sql.update("UPDATE app.audio_resource SET lease_until=clock_timestamp()-interval '1 second' WHERE id=?", resource)
            audioWorker()
            assertEquals(1, audioFixture.inspections.get())
            resume.countDown()
            first.get(10, TimeUnit.SECONDS)
            audioWorker()
            assertEquals("ready", body(call(actor.first, "$audioPath/$id"))["status"].asText())
            assertEquals(1, audioFixture.starts.get())
            assertEquals(2, audioFixture.creations.get())
        } finally {
            resume.countDown()
            first.cancel(true)
            audioFixture.afterStart = null
        }
    }

    /** 최종 객체 저장과 DB 결과 커밋 사이의 실패를 같은 객체에서 복구한다. */
    @Test
    fun audioPreparationRecoversObjectAfterCommitFailure() = withAudioFixture {
        val actor = member()
        shareEntitlement(actor.second, "member")
        val id = UUID.fromString(audioResponse(call(actor.first, audioPath, prepareAudioCommand(actor.first, story(actor.second))), 202)["preparationId"].asText())
        audioWorker()
        val resource = sql.queryForObject("SELECT resource_id FROM app.audio_preparation WHERE id=?", UUID::class.java, id)!!
        admin(
            """CREATE FUNCTION app.test_fail_audio_ready() RETURNS trigger LANGUAGE plpgsql AS
            'BEGIN IF NEW.id = ''$resource''::uuid AND NEW.state = ''ready'' THEN RAISE EXCEPTION ''synthetic audio commit failure''; END IF; RETURN NEW; END'""",
        )
        try {
            admin("CREATE CONSTRAINT TRIGGER test_fail_audio_ready AFTER UPDATE ON app.audio_resource DEFERRABLE INITIALLY DEFERRED FOR EACH ROW EXECUTE FUNCTION app.test_fail_audio_ready()")
            audioWorker()
            assertEquals("preparing", body(call(actor.first, "$audioPath/$id"))["status"].asText())
            val reserved = sql.queryForObject("SELECT storage_key FROM app.audio_resource WHERE id=?", String::class.java, resource)
            assertTrue(audioFixture.objects.containsKey(reserved))
        } finally {
            admin("DROP TRIGGER IF EXISTS test_fail_audio_ready ON app.audio_resource")
            admin("DROP FUNCTION IF EXISTS app.test_fail_audio_ready()")
        }
        val creations = audioFixture.creations.get()
        audioAdvance(15)
        audioWorker()
        assertEquals("ready", body(call(actor.first, "$audioPath/$id"))["status"].asText())
        assertEquals(1, audioFixture.starts.get())
        assertEquals(creations, audioFixture.creations.get())
    }

    /** 준비 입력의 정규 계약과 현재 버전·듣기 자격을 적용한다. */
    @Test
    fun audioPreparationRejectsStaleUnconfiguredAndUnentitledRequests() = withAudioFixture {
        val actor = member()
        val free = member()
        shareEntitlement(actor.second, "member")
        val article = story(actor.second)
        val command = prepareAudioCommand(actor.first, article)
        error(call(actor.first, audioPath, command, signed = ""), 401, "AUTH_REQUIRED")
        error(call(actor.first, audioPath, command, signed = "invalid"), 401, "AUTH_INVALID")
        error(call(free.first, audioPath, command), 403, "MEMBERSHIP_REQUIRED")
        error(call(actor.first, audioPath, command.dropLast(1) + ",\"storage_key\":\"injected\"}"), 400, "VALIDATION_FAILED")
        error(call(actor.first, audioPath, command.replace(article.second.toString(), UUID.randomUUID().toString())), 409, "CONTENT_CHANGED")
        error(call(actor.first, audioPath, command.replace(Regex("[0-9a-f]{64}"), "old")), 409, "VOICE_CATALOG_CHANGED")
        error(call(actor.first, audioPath, command.replace("\"voiceId\":\"emma\"", "\"voiceId\":\"hans\"")), 503, "VOICE_NOT_CONFIGURED")
        val oversized = story(actor.second, title = "Unsupported fixture")
        error(call(actor.first, audioPath, prepareAudioCommand(actor.first, oversized)), 422, "AUDIO_INPUT_UNSUPPORTED")
        assertEquals(0, audioFixture.starts.get())
        val nextMinute = context.getBean(ReadingMembershipClock::class.java)
        nextMinute.fixed.set(nextMinute.instant().truncatedTo(ChronoUnit.MINUTES).plusSeconds(60))
        val signed = token(actor.first)
        val accepted = audioResponse(call(actor.first, audioPath, command, signed), 202)
        repeat(19) { audioResponse(call(actor.first, audioPath, command, signed), 200) }
        error(call(actor.first, audioPath, command, signed), 429, "RATE_LIMITED", "60")
        val resultPath = "$audioPath/${accepted["preparationId"].asText()}"
        repeat(120) { body(call(actor.first, resultPath, signed = signed)) }
        error(call(actor.first, resultPath, signed = signed), 429, "RATE_LIMITED", "60")
        assertEquals(0, audioFixture.starts.get())
    }

    /** 작성 문서의 제어 표시와 수준별 본문의 합성 범위를 실제 공급자 입력에서 확인한다. */
    @Test
    fun audioPreparationExtractsExactPublishedRepresentation() = withAudioFixture {
        val actor = member()
        shareEntitlement(actor.second, "member")
        val document = """{"schemaVersion":3,"version":0,"title":"제목","body":"8. 첫 😀\n99. 둘째\n• 항목\n\n마지막","blocks":["numbered","numbered","bullet","divider","paragraph"],"marks":[],"images":[],"mentions":[]}"""
        val written = story(actor.second, "written", document, "{}")
        val leveled = story(actor.second, "leveled", """{"facts":["사실"],"interpretation":["해석"]}""", "{}")
        sql.update("INSERT INTO app.level_content(revision_id,level,paragraphs,example,content_hash) VALUES(?,'adult',ARRAY['설명 😀',''], '예시',decode(repeat('00',32),'hex'))", leveled.second)
        for ((source, representation, expected) in listOf(
            Triple(written, "body", "제목\n\n첫 😀\n둘째\n항목\n\n마지막"),
            Triple(leveled, "body", "제목\n\n사실\n\n해석"),
            Triple(leveled, "adult", "제목\n\n설명 😀\n\n\n\n예시"),
        )) {
            audioFixture.inputs.clear()
            val command = prepareAudioCommand(actor.first, source).replace(":body\"", ":$representation\"")
            val id = UUID.fromString(audioResponse(call(actor.first, audioPath, command), 202)["preparationId"].asText())
            val parts = sql.queryForObject("SELECT r.segment_count FROM app.audio_preparation p JOIN app.audio_resource r ON r.id=p.resource_id WHERE p.id=?", Int::class.java, id)!!
            repeat(parts + 1) { audioWorker() }
            assertEquals(expected, audioFixture.inputs.joinToString(""))
            assertEquals("ready", body(call(actor.first, "$audioPath/$id"))["status"].asText())
        }
    }

    /** 동일 공급자 ID의 배포 버전이 바뀌어도 과거 파일을 새 매핑의 결과로 사용하지 않는다. */
    @Test
    fun audioPreparationSeparatesChangedVoiceBinding() = withAudioFixture {
        val owner = member()
        shareEntitlement(owner.second, "member")
        val article = story(owner.second)
        val first = audioResponse(call(owner.first, audioPath, prepareAudioCommand(owner.first, article)), 202)["preparationId"].asText()
        audioFixture.mode = "accepted"
        audioWorker()
        assertEquals("confirmed-task", sql.queryForObject("SELECT s.provider_task_id FROM app.audio_segment s JOIN app.audio_preparation p ON p.resource_id=s.resource_id WHERE p.id=?", String::class.java, UUID.fromString(first)))
        audioAdvance(2)
        audioWorker()
        audioWorker()
        val original = body(call(owner.first, "$audioPath/$first"))["resource"]["id"].asText()
        assertEquals(1, audioFixture.starts.get())
        assertEquals(1, audioFixture.inspections.get())
        context.close()
        launchAudio("2")
        audioFixture.mode = "normal"
        val second = audioResponse(call(owner.first, audioPath, prepareAudioCommand(owner.first, article)), 202)["preparationId"].asText()
        assertEquals(original, body(call(owner.first, "$audioPath/$first"))["resource"]["id"].asText())
        audioWorker()
        audioWorker()
        val newResource = body(call(owner.first, "$audioPath/$second"))["resource"]["id"].asText()
        assertTrue(newResource.isNotEmpty())
        assertNotEquals(original, newResource)
        assertEquals(2, audioFixture.starts.get())
    }

    /** 다른 음원 세대의 형식상 유효한 경로도 작업 전송과 파일 쓰기에 쓰지 않는다. */
    @Test
    fun audioPreparationRejectsCorruptedSegmentLocatorBeforeExternalWork() = withAudioFixture {
        val owner = member()
        shareEntitlement(owner.second, "member")
        val id = UUID.fromString(audioResponse(call(owner.first, audioPath, prepareAudioCommand(owner.first, story(owner.second))), 202)["preparationId"].asText())
        val locator = "audio/${UUID.randomUUID()}/1/part-0.mp3"
        assertEquals(1, sql.update("UPDATE app.audio_segment s SET output_locator=? FROM app.audio_preparation p WHERE p.id=? AND s.resource_id=p.resource_id AND s.ordinal=0", locator, id))
        audioWorker()
        val status = body(call(owner.first, "$audioPath/$id"))
        assertEquals("failed", status["status"].asText())
        assertEquals("AUDIO_FILE_INVALID", status["errorCode"].asText())
        assertTrue(status["resource"].isNull)
        assertEquals(0, audioFixture.starts.get())
        assertEquals(0, audioFixture.inspections.get())
        assertEquals(0, audioFixture.creations.get())
    }

    /** 접수된 작업이 계속 처리 중이면 자동 확인을 멈추고 명시적 재확인에서 같은 작업을 조회한다. */
    @Test
    fun audioPreparationStopsUnboundedAcceptedPolling() = withAudioFixture {
        val owner = member()
        shareEntitlement(owner.second, "member")
        val article = story(owner.second)
        val id = UUID.fromString(audioResponse(call(owner.first, audioPath, prepareAudioCommand(owner.first, article)), 202)["preparationId"].asText())
        audioFixture.mode = "still-pending"
        audioWorker()
        sql.update("UPDATE app.audio_resource r SET attempts=39 FROM app.audio_preparation p WHERE p.id=? AND p.resource_id=r.id", id)
        audioAdvance(2)
        audioWorker()
        assertEquals("unknown", body(call(owner.first, "$audioPath/$id"))["status"].asText())
        assertTrue(sql.queryForObject("SELECT r.next_attempt_at IS NULL FROM app.audio_resource r JOIN app.audio_preparation p ON p.resource_id=r.id WHERE p.id=?", Boolean::class.java, id) == true)
        audioAdvance(60)
        audioWorker()
        assertEquals(1, audioFixture.starts.get())
        assertEquals(1, audioFixture.inspections.get())
        audioFixture.mode = "normal"
        audioResponse(call(owner.first, audioPath, prepareAudioCommand(owner.first, article)), 202)
        audioWorker()
        audioWorker()
        assertEquals("ready", body(call(owner.first, "$audioPath/$id"))["status"].asText())
        assertEquals(1, audioFixture.starts.get())
        assertEquals(2, audioFixture.inspections.get())
    }

    /** 조각 검증에 성공하면 다음 조각은 소진 직전의 자동 확인 예산을 물려받지 않는다. */
    @Test
    fun audioPreparationResetsRecoveryBudgetAfterVerifiedPart() = withAudioFixture {
        val owner = member()
        shareEntitlement(owner.second, "member")
        val article = story(owner.second, payload = referenceAudio("다음 조각으로 이어지는 본문입니다. ".repeat(5)))
        val id = UUID.fromString(audioResponse(call(owner.first, audioPath, prepareAudioCommand(owner.first, article)), 202)["preparationId"].asText())
        val resource = sql.queryForObject("SELECT resource_id FROM app.audio_preparation WHERE id=?", UUID::class.java, id)!!
        audioFixture.mode = "accepted"
        audioWorker()
        sql.update("UPDATE app.audio_resource SET attempts=39 WHERE id=?", resource)
        audioAdvance(2)
        audioWorker()
        assertEquals(0, sql.queryForObject("SELECT attempts FROM app.audio_resource WHERE id=?", Int::class.java, resource))
        assertEquals("ready", sql.queryForObject("SELECT state FROM app.audio_segment WHERE resource_id=? AND ordinal=0", String::class.java, resource))
        assertEquals("pending", sql.queryForObject("SELECT state FROM app.audio_segment WHERE resource_id=? AND ordinal=1", String::class.java, resource))
        audioFixture.mode = "still-pending"
        audioWorker()
        audioAdvance(2)
        audioWorker()
        assertEquals("preparing", body(call(owner.first, "$audioPath/$id"))["status"].asText())
        assertEquals(2, audioFixture.starts.get())
        assertEquals(2, audioFixture.inspections.get())
    }

    /** 먼저 조회되는 신청자의 자격을 잃어도 다른 신청자의 승인으로 공용 음원을 준비한다. */
    @Test
    fun audioPreparationKeepsWorkingForRemainingEligibleRequester() = withAudioFixture {
        val (first, second) = listOf(member(), member()).sortedBy { it.second.toString() }
        val firstSubscription = shareEntitlement(first.second, "member")
        val secondSubscription = shareEntitlement(second.second, "member")
        val article = story(second.second)
        val firstId = audioResponse(call(first.first, audioPath, prepareAudioCommand(first.first, article)), 202)["preparationId"].asText()
        val secondId = audioResponse(call(second.first, audioPath, prepareAudioCommand(second.first, article)), 202)["preparationId"].asText()
        val resource = sql.queryForObject("SELECT resource_id FROM app.audio_preparation WHERE id=?", UUID::class.java, UUID.fromString(secondId))!!
        sql.update("UPDATE app.subscription SET normalized_state='revoked' WHERE id IN (?,?)", firstSubscription, secondSubscription)
        audioWorker()
        assertEquals(0, audioFixture.starts.get())
        assertEquals(0, sql.queryForObject("SELECT attempts FROM app.audio_resource WHERE id=?", Int::class.java, resource))
        sql.update("UPDATE app.subscription SET normalized_state='active' WHERE id=?", secondSubscription)
        audioAdvance(300)
        audioWorker()
        audioWorker()
        assertEquals(1, audioFixture.starts.get())
        val expiresAt = context.getBean(ReadingMembershipClock::class.java).instant().plusSeconds(180)
        assertEquals("ready", body(call(second.first, "$audioPath/$secondId", signed = token(second.first, expiresAt = expiresAt)))["status"].asText())
        error(call(first.first, "$audioPath/$firstId", signed = token(first.first, expiresAt = expiresAt)), 403, "MEMBERSHIP_REQUIRED")
        assertEquals(1, audioFixture.signs.get())
    }

    /** 음원과 기존 사진 버킷이 충돌하면 음원 준비만 사용 불가 상태로 유지한다. */
    @Test
    fun audioPreparationDisablesAudioWhenBucketCollidesWithPhotos() = withAudioFixture {
        val owner = member()
        shareEntitlement(owner.second, "member")
        val article = story(owner.second)
        context.close()
        launchAudio("1", audioBucket = "private-final")
        assertTrue(context.getBean(LocalPhotoStorage::class.java).configured)
        assertFalse(context.getBean(PrivateAudioStorage::class.java).audioConfigured)
        assertEquals("member", body(call(owner.first, "/v1/me/membership"))["tier"].asText())
        error(call(owner.first, audioPath, prepareAudioCommand(owner.first, article)), 503, "VOICE_NOT_CONFIGURED")
        assertEquals(0, count("app.audio_preparation", "user_id", owner.second))
        assertEquals(0, audioFixture.starts.get())
    }

    /** 검증된 합성 설정은 해당 시험 컨텍스트에만 등록한다. */
    private fun withAudioFixture(run: () -> Unit) {
        context.close()
        audioFixture.reset()
        launchAudio("1")
        audioFixture.now = { context.getBean(ReadingMembershipClock::class.java).instant() }
        try {
            run()
        } finally {
            context.close()
            sql.update("UPDATE app.audio_resource SET next_attempt_at=NULL WHERE next_attempt_at IS NOT NULL")
            audioFixture.reset()
            launch()
        }
    }

    /** 동일한 공급자 음성에 다른 배포 버전을 붙여 재사용 경계를 검증한다. */
    private fun launchAudio(version: String, audioBucket: String = "private-audio") = launch(
        voiceProperties = mapOf(
            "app.test-audio.origin" to audioFixture.origin,
            "app.media.ffmpeg-path" to testFfmpeg(),
            "app.storage-signing.origin" to audioFixture.origin,
            "app.storage-signing.api-key" to "sb_secret_synthetic",
            "app.storage-signing.audio-bucket" to audioBucket,
            "app.media.voice-bindings[0].voice-id" to "emma",
            "app.media.voice-bindings[0].binding-id" to "synthetic-audio",
            "app.media.voice-bindings[0].binding-version" to version,
            "app.media.voice-bindings[0].supported-languages[0]" to "ko",
        ),
    )

    /** 명시한 두 번째 시각을 실제 DB와 같은 테스트 시계에서 재현한다. */
    private fun audioAdvance(seconds: Long) {
        val clock = context.getBean(ReadingMembershipClock::class.java)
        clock.fixed.set(clock.instant().plusSeconds(seconds).truncatedTo(ChronoUnit.MILLIS).plusNanos(700000))
    }

    /** 스케줄러 대신 동일한 제품 worker 회차를 결정적으로 실행한다. */
    private fun audioWorker() = context.getBean(AudioWorker::class.java).runOne()

    /** 기존 원본의 참조 본문 타입으로 합성할 텍스트를 만든다. */
    private fun referenceAudio(text: String): String = mapper.writeValueAsString(mapOf("blocks" to listOf(mapOf("kind" to "text", "text" to text, "bold" to false, "highlight" to null))))

    /** MED-001의 실제 카탈로그 버전으로 음원 준비 요청을 만든다. */
    private fun prepareAudioCommand(subject: UUID, story: Pair<UUID, UUID>): String {
        val version = body(call(subject, voicePath))["catalogVersion"].asText()
        return """{"operationId":"${UUID.randomUUID()}","storyId":"${story.first}","contentVersion":"cv1:${story.second}:body","voiceId":"emma","voiceCatalogVersion":"$version"}"""
    }

    /** 준비 응답의 HTTP 상태와 개인 캐시 정책을 검증한다. */
    private fun audioResponse(response: HttpResponse<String>, status: Int): JsonNode {
        assertEquals(status, response.statusCode(), response.body())
        assertEquals("private, no-store", response.headers().firstValue("Cache-Control").orElse(""))
        assertTrue(UUID.fromString(response.headers().firstValue("X-Request-Id").orElseThrow()).version() > 0)
        return mapper.readTree(response.body())
    }

    /** 전체 음성의 순서와 기본값을 보존하고 원시 입력 및 공통 인증 경계를 적용한다. */
    @Test
    fun audioVoicesSearchUsesOrderedLiteralDisplayFields() {
        val standard = member()
        val friend = member()
        val free = member()
        shareEntitlement(standard.second, "member")
        shareEntitlement(friend.second, "friend")
        val response = call(standard.first, voicePath)
        UUID.fromString(response.headers().firstValue("X-Request-Id").orElseThrow())
        val catalog = body(response)
        assertTrue(catalog["catalogVersion"].asText().matches(Regex("[0-9a-f]{64}")))
        assertEquals("emma", catalog["defaultVoiceId"].asText())
        assertEquals("emma matthew salli simon lupe miguel diego stephanie vicki hans carla giorgio seoyeon camila ricardo".split(' '), catalog["items"].map { it["id"].asText() })
        assertTrue(catalog["items"].all { it["availability"].asText() == "unconfigured" && it["supportedLanguages"].isEmpty && it["bindingVersion"].isNull })
        assertEquals("FEATURED", catalog["items"][0]["section"].asText())
        assertEquals("DE", catalog["items"][9]["countryCode"].asText())
        assertEquals(catalog, body(call(friend.first, voicePath)))
        for (q in listOf("", " \u00a0\ufeff\t ")) assertEquals(catalog, body(searchVoices(standard.first, q)))
        for ((q, expected) in listOf(
            "  iTaLiAn " to listOf("carla", "giorgio"),
            "salli english" to listOf("salli"),
            "South Korea" to listOf("seoyeon"),
            "ENGLISH UNITED KINGDOM" to listOf("stephanie"),
            "%" to emptyList(),
            "_" to emptyList(),
            "한국" to emptyList(),
            "a\u0301" to emptyList(),
            "á" to emptyList(),
            "🎧".repeat(50) to emptyList(),
        )) {
            val result = body(searchVoices(standard.first, q))
            assertEquals(expected, result["items"].map { it["id"].asText() })
            assertEquals(catalog["catalogVersion"], result["catalogVersion"])
            assertEquals(catalog["defaultVoiceId"], result["defaultVoiceId"])
        }
        assertEquals(catalog, body(searchVoices(standard.first, " ".repeat(100))))
        for (q in listOf(" ".repeat(101), "🎧".repeat(50) + "a", "\u0000")) {
            error(searchVoices(standard.first, q), 400, "VALIDATION_FAILED")
        }
        error(call(standard.first, "$voicePath?q=x&q="), 400, "VALIDATION_FAILED")
        error(call(standard.first, "$voicePath?limit=1"), 400, "VALIDATION_FAILED")
        val getWithBody = HttpRequest.newBuilder(URI("http://127.0.0.1:$port$voicePath"))
            .header("Authorization", "Bearer ${token(standard.first)}")
            .header("Content-Type", "application/json")
            .method("GET", HttpRequest.BodyPublishers.ofString("{}")).build()
        error(client.send(getWithBody, HttpResponse.BodyHandlers.ofString()), 400, "VALIDATION_FAILED")
        error(call(standard.first, voicePath, signed = ""), 401, "AUTH_REQUIRED")
        error(call(standard.first, voicePath, signed = "broken"), 401, "AUTH_INVALID")
        error(call(authUser(), voicePath), 409, "ACCOUNT_NOT_INITIALIZED")
        error(call(free.first, voicePath), 403, "MEMBERSHIP_REQUIRED")
        assertEquals(0, count("app.membership_account", "user_id", free.second))
    }

    /** 시각에 따른 자격·검증된 유예·다른 스토어의 자격·미확정 원본을 구분한다. */
    @Test
    fun audioVoicesRecheckCurrentVerifiedBenefit() {
        val owner = member()
        val apple = shareEntitlement(owner.second, "friend")
        val google = shareEntitlement(owner.second, "member", provider = "google")
        val boundary = Instant.now().truncatedTo(ChronoUnit.MILLIS).plusSeconds(5)
        val clock = context.getBean(ReadingMembershipClock::class.java)
        val expires = java.sql.Timestamp.from(boundary)
        sql.update("UPDATE app.subscription SET normalized_state='grace' WHERE id=?", apple)
        sql.update("UPDATE app.subscription_item SET access_until=?,grace_until=? WHERE subscription_id=?", java.sql.Timestamp.from(boundary.minusSeconds(2)), expires, apple)
        sql.update("UPDATE app.verified_transaction SET period_end=? WHERE subscription_id=?", java.sql.Timestamp.from(boundary.minusSeconds(2)), apple)
        sql.update("UPDATE app.subscription_item SET access_until=?,auto_renew=false WHERE subscription_id=?", java.sql.Timestamp.from(boundary.plusSeconds(1)), google)
        try {
            clock.fixed.set(boundary.minusMillis(1))
            val before = body(call(owner.first, "/v1/me/membership"))
            assertEquals("friend", before["tier"].asText())
            assertTrue(before["capabilities"]["audio"].asBoolean())
            body(call(owner.first, voicePath))
            clock.fixed.set(boundary)
            assertEquals("member", body(call(owner.first, "/v1/me/membership"))["tier"].asText())
            body(call(owner.first, voicePath))
            clock.fixed.set(boundary.plusSeconds(1))
            val ended = body(call(owner.first, "/v1/me/membership"))
            assertEquals(before["entitlementVersion"], ended["entitlementVersion"])
            assertEquals("free", ended["tier"].asText())
            error(call(owner.first, voicePath), 403, "MEMBERSHIP_REQUIRED")
            sql.update("UPDATE app.subscription SET normalized_state='pending' WHERE id=?", google)
            error(call(owner.first, voicePath), 403, "MEMBERSHIP_REQUIRED")
            sql.update("UPDATE app.subscription SET normalized_state='unknown' WHERE id=?", google)
            error(call(owner.first, voicePath), 503, "MEMBERSHIP_UNAVAILABLE")
        } finally {
            clock.fixed.set(null)
        }
    }

    /** 읽기 도중 다른 연결의 철회를 커밋해도 한 응답에 두 자격 스냅샷을 섞지 않는다. */
    @Test
    fun audioVoicesUseOneReadSnapshotAndDistinguishSourceFailure() {
        val owner = member()
        val subscription = shareEntitlement(owner.second, "member")
        val before = withMembershipReadPaused("AS processing", { call(owner.first, voicePath) }) {
            assertEquals(1, sql.update("UPDATE app.verified_transaction SET revoked_at=now() WHERE subscription_id=?", subscription))
        }
        body(before)
        error(call(owner.first, voicePath), 403, "MEMBERSHIP_REQUIRED")
        assertTrue(sql.queryForObject("SELECT revoked_at IS NOT NULL FROM app.verified_transaction WHERE subscription_id=?", Boolean::class.java, subscription) == true)
        admin("REVOKE SELECT ON app.product_offer FROM foundation_runtime")
        try {
            error(call(owner.first, voicePath), 503, "MEMBERSHIP_UNAVAILABLE")
        } finally {
            admin("GRANT SELECT ON app.product_offer TO foundation_runtime")
        }
    }

    /** 배포별 카탈로그 버전·언어 태그·공개 필드와 잘못된 설정의 응답을 확인한다. */
    @Test
    fun audioVoiceBindingsControlCatalogVersionWithoutExposingProvider() {
        val owner = member()
        shareEntitlement(owner.second, "member")
        val unconfigured = body(call(owner.first, voicePath))
        val key = "app.media.voice-bindings[0]"
        val properties = mapOf(
            "$key.voice-id" to "emma",
            "$key.binding-id" to "synthetic-private-binding",
            "$key.binding-version" to "test-v1",
            "$key.supported-languages[0]" to "EN-us",
            "$key.supported-languages[1]" to "en-GB",
        )
        try {
            context.close()
            launch(voiceProperties = properties)
            val response = call(owner.first, voicePath)
            assertFalse(response.body().contains("synthetic-private-binding"))
            val configured = body(response)
            val ready = configured["items"].first()
            assertEquals("ready", ready["availability"].asText())
            assertEquals("test-v1", ready["bindingVersion"].asText())
            assertEquals(listOf("en-GB", "en-US"), ready["supportedLanguages"].map { it.asText() })
            assertTrue(configured["items"].drop(1).all { it["availability"].asText() == "unconfigured" })
            assertNotEquals(unconfigured["catalogVersion"], configured["catalogVersion"])
            assertEquals(configured["catalogVersion"], body(searchVoices(owner.first, "missing"))["catalogVersion"])
            assertEquals(configured, body(call(owner.first, voicePath)))
            context.close()
            launch(voiceProperties = properties + mapOf("$key.binding-version" to "\${test.voice-binding-version}", "test.voice-binding-version" to "test-v2"))
            val updated = body(call(owner.first, voicePath))
            assertEquals("test-v2", updated["items"].first()["bindingVersion"].asText())
            assertNotEquals(configured["catalogVersion"], updated["catalogVersion"])
            context.close()
            launch(voiceProperties = properties + ("$key.supported-languages[0]" to "en_US"))
            val unavailable = call(owner.first, voicePath)
            error(unavailable, 503, "VOICE_CATALOG_UNAVAILABLE")
            assertFalse(unavailable.body().contains("en_US"))
            assertEquals("member", body(call(owner.first, "/v1/me/membership"))["tier"].asText())
            context.close()
            launch(voiceProperties = properties + ("$key.binding-version" to "\${test.missing-voice-binding-version}"))
            val unresolved = call(owner.first, voicePath)
            error(unresolved, 503, "VOICE_CATALOG_UNAVAILABLE")
            assertFalse(unresolved.body().contains("missing-voice-binding-version"))
            assertEquals("member", body(call(owner.first, "/v1/me/membership"))["tier"].asText())
        } finally {
            context.close()
            launch()
        }
    }

    /** 한 계정의 분당 음성 조회 예산과 새 구간의 복구를 실제 HTTP에서 확인한다. */
    @Test
    fun audioVoiceQuotaSeparatesAccountsAndResetsAtNextMinute() {
        val owner = member()
        val other = member()
        shareEntitlement(owner.second, "member")
        shareEntitlement(other.second, "member")
        val clock = context.getBean(ReadingMembershipClock::class.java)
        val at = Instant.now().truncatedTo(ChronoUnit.MINUTES).plusSeconds(60)
        val auth = token(owner.first)
        val path = "$voicePath?q=emma"
        try {
            clock.fixed.set(at)
            repeat(120) { body(call(owner.first, path, signed = auth)) }
            error(call(owner.first, path, signed = auth), 429, "RATE_LIMITED", "60")
            body(call(other.first, path))
            clock.fixed.set(at.plusSeconds(59))
            error(call(owner.first, path, signed = auth), 429, "RATE_LIMITED", "1")
            clock.fixed.set(at.plusSeconds(60))
            body(call(owner.first, path, signed = auth))
        } finally {
            clock.fixed.set(null)
        }
    }

    /** 대표 조회의 JDBC와 외부 호출을 세고 기존 자격 조회 계획과 쓰기 없는 경계를 확인한다. */
    @Test
    fun audioVoicesKeepBoundedReadCost() {
        val owner = member()
        val free = member()
        shareEntitlement(owner.second, "member")
        val tables = listOf("membership_account", "subscription", "subscription_item", "verified_transaction", "audio_preparation", "audio_resource", "audio_segment")
        val before = tables.map { sql.queryForObject("SELECT count(*) FROM app.$it", Long::class.java) }
        val supplierCalls = storeFixture.requests.get()
        val writes = ReadingJdbcObservation.updates.get() to ReadingJdbcObservation.batches.get()
        val terms = java.util.concurrent.atomic.AtomicReference<Pair<String, Array<*>>>()
        for ((stage, path) in listOf("all" to voicePath, "one" to "$voicePath?q=emma", "empty" to "$voicePath?q=absent", "denied" to voicePath)) {
            val queries = java.util.concurrent.atomic.AtomicInteger()
            ReadingJdbcObservation.afterSuccessfulQuery.set { statement, arguments ->
                queries.incrementAndGet()
                if (statement.contains("AS starts_at")) terms.compareAndSet(null, statement to (arguments.last() as Array<*>))
            }
            val attempts = ReadingJdbcObservation.queries.get()
            val response = try {
                call(if (stage == "denied") free.first else owner.first, path)
            } finally {
                ReadingJdbcObservation.afterSuccessfulQuery.set(null)
            }
            if (stage == "denied") error(response, 403, "MEMBERSHIP_REQUIRED") else body(response)
            val attempted = ReadingJdbcObservation.queries.get() - attempts
            assertEquals(if (stage == "denied") 4 else 3, queries.get())
            assertEquals(queries.get(), attempted)
            println("Audio voices JDBC phase=$stage attempted=$attempted successful=${queries.get()} bytes=${response.body().toByteArray(Charsets.UTF_8).size} providerCalls=${storeFixture.requests.get() - supplierCalls}")
        }
        println("Audio voices existing entitlement plan ${membershipPlan(checkNotNull(terms.get()), readOnly = true)}")
        assertEquals(supplierCalls, storeFixture.requests.get())
        assertEquals(writes, ReadingJdbcObservation.updates.get() to ReadingJdbcObservation.batches.get())
        assertEquals(before, tables.map { sql.queryForObject("SELECT count(*) FROM app.$it", Long::class.java) })
    }

    /** 검색어를 UTF-8로 보내되 서버가 원시 UTF-16 길이를 검사하게 한다. */
    private fun searchVoices(subject: UUID, query: String): HttpResponse<String> = call(subject, "$voicePath?q=${URLEncoder.encode(query, Charsets.UTF_8)}")

    /** 현재 상품은 플랫폼과 배포 앱으로 필터링하고 계정 제한과 매핑 지문을 독립적으로 계산한다. */
    @Test
    fun membershipOffersFilterAndClassifyVerifiedPlans() {
        val free = member()
        val standard = member()
        val friend = member()
        shareEntitlement(standard.second, "member")
        shareEntitlement(friend.second, "friend")
        val pages = "/v1/membership/offers"
        val active = listOf(
            offerFixture("apple", "synthetic.app", "friend", "annually"),
            offerFixture("apple", "synthetic.app", "member", "monthly"),
            offerFixture("apple", "synthetic.app", "member", "annually"),
            offerFixture("apple", "synthetic.app", "friend", "monthly"),
            offerFixture("google", "synthetic.google", "member", "monthly"),
        )
        val outside = listOf(
            offerFixture("apple", "other.app", "member", "monthly", environment = "sandbox"),
            offerFixture("google", "other.app", "friend", "annually"),
            offerFixture("apple", "synthetic.app", "friend", "annually", enabled = false),
        )
        try {
            val initial = body(call(free.first, "$pages?platform=ios&locale=en-SG&storefront=SGP"))
            val entries = initial["offers"].toList()
            assertEquals(listOf(active[1], active[2], active[3], active[0]).map(UUID::toString), entries.map { it["id"].asText() })
            assertTrue(entries.all { it["selection"].asText() == "available" && !it.has("price") })
            val apple = entries.first()["store"]
            assertTrue(apple["basePlanId"].isNull && apple["offerId"].isNull && apple["subscriptionGroupId"].isTextual)
            assertTrue(entries.first()["benefits"].any { it["code"].asText() == "earnings" && it["mode"].asText() == "information" })
            assertTrue(entries.last()["benefits"].any { it["code"].asText() == "friendLink" && it["mode"].asText() == "executable" })
            val memberOffers = body(call(standard.first, "$pages?platform=ios"))
            assertEquals(initial["offerVersion"], memberOffers["offerVersion"])
            assertEquals(listOf("samePlan", "changeUnavailable", "changeUnavailable", "changeUnavailable"), memberOffers["offers"].map { it["selection"].asText() })
            val friendOffers = body(call(friend.first, "$pages?platform=ios"))["offers"]
            assertEquals(listOf("downgradeBlocked", "downgradeBlocked", "samePlan", "changeUnavailable"), friendOffers.map { it["selection"].asText() })
            val android = body(call(standard.first, "$pages?platform=android"))["offers"].single()
            assertEquals(active.last().toString(), android["id"].asText())
            assertEquals("managedElsewhere", android["selection"].asText())
            assertTrue(android["store"]["basePlanId"].isTextual && android["store"]["subscriptionGroupId"].isNull)
            assertEquals(0, count("app.membership_account", "user_id", free.second))
            sql.update("UPDATE app.product_offer SET sale_enabled=false WHERE id=?", active.first())
            assertNotEquals(initial["offerVersion"], body(call(free.first, "$pages?platform=ios"))["offerVersion"])
        } finally {
            (active + outside).forEach { sql.update("UPDATE app.product_offer SET sale_enabled=false WHERE id=?", it) }
        }
        assertTrue(body(call(free.first, "$pages?platform=android"))["offers"].isEmpty)
    }

    /** 상품 조회는 공개 요청이나 사용자가 고른 판매 환경을 허용하지 않는다. */
    @Test
    fun membershipOffersRejectInvalidRequest() {
        val owner = member()
        val path = "/v1/membership/offers"
        error(call(owner.first, "$path?platform=ios", signed = ""), 401, "AUTH_REQUIRED")
        error(call(owner.first, "$path?platform=ios", signed = "broken"), 401, "AUTH_INVALID")
        error(call(authUser(), "$path?platform=ios"), 409, "ACCOUNT_NOT_INITIALIZED")
        for (query in listOf("", "?platform=IOS", "?platform=ios&platform=android", "?platform=ios&locale=", "?platform=ios&storefront=%EA%B0%80", "?platform=ios&locale=${"a".repeat(65)}", "?platform=ios&environment=sandbox")) {
            error(call(owner.first, "$path$query"), 400, "VALIDATION_FAILED")
        }
    }

    /** 무구독·미확정·읽기 장애를 구분하며 다른 계정이나 환경의 자격을 가져오지 않는다. */
    @Test
    fun membershipCurrentIsPrivateAndUsesVerifiedFacts() {
        val free = member()
        val other = member()
        shareEntitlement(other.second, "friend")
        val path = "/v1/me/membership"
        val response = call(free.first, path)
        val value = body(response)
        UUID.fromString(response.headers().firstValue("X-Request-Id").orElseThrow())
        assertEquals(free.second.toString(), value["userId"].asText())
        assertEquals("free", value["tier"].asText())
        assertEquals(0, value["entitlementVersion"].asInt())
        assertTrue(value["currentPlan"].isNull && value["validUntil"].isNull && value["verifiedAt"].isNull)
        assertTrue(value["activeProviders"].isEmpty && value["capabilities"].none { it.asBoolean() })
        assertEquals(0, count("app.membership_account", "user_id", free.second))
        assertEquals(7, body(call(other.first, path))["entitlementVersion"].asInt())
        error(call(free.first, "$path?userId=${other.second}"), 400, "VALIDATION_FAILED")
        error(call(free.first, path, signed = ""), 401, "AUTH_REQUIRED")
        error(call(free.first, path, signed = "broken"), 401, "AUTH_INVALID")
        error(call(authUser(), path), 409, "ACCOUNT_NOT_INITIALIZED")
        val getWithBody = HttpRequest.newBuilder(URI("http://127.0.0.1:$port$path"))
            .header("Authorization", "Bearer ${token(free.first)}")
            .header("Content-Type", "application/json")
            .method("GET", HttpRequest.BodyPublishers.ofString("{}")).build()
        error(client.send(getWithBody, HttpResponse.BodyHandlers.ofString()), 400, "VALIDATION_FAILED")

        val unrelated = shareEntitlement(free.second, "friend", environment = "sandbox")
        assertEquals("free", body(call(free.first, path))["tier"].asText())
        sql.update("UPDATE app.subscription SET normalized_state='unknown' WHERE id=?", unrelated)
        assertEquals("free", body(call(free.first, path))["tier"].asText())
        val uncertain = shareEntitlement(free.second, "member")
        sql.update("UPDATE app.subscription SET normalized_state='pending' WHERE id=?", uncertain)
        val pending = body(call(free.first, path))
        assertEquals("processing", pending["refreshStatus"].asText())
        assertTrue(pending["currentPlan"].isNull && pending["capabilities"].none { it.asBoolean() })
        sql.update("UPDATE app.subscription SET normalized_state='unknown' WHERE id=?", uncertain)
        error(call(free.first, path), 503, "MEMBERSHIP_UNAVAILABLE")
    }

    /** 예약은 현재 플랜을 바꾸지 않고 같은 버전에서도 시각 경계에서 자격을 다시 평가한다. */
    @Test
    fun membershipCurrentUsesOneTimeAndPreservesConfirmedPurchase() {
        val owner = member()
        val subscription = shareEntitlement(owner.second, "member")
        val proof = sql.queryForObject("SELECT id FROM app.verified_transaction WHERE subscription_id=?", UUID::class.java, subscription)!!
        val offered = sql.queryForObject("SELECT offer_id FROM app.verified_transaction WHERE id=?", UUID::class.java, proof)!!
        val operation = UUID.randomUUID()
        sql.update(
            """INSERT INTO app.purchase_operation(id,user_id,offer_id,request_fingerprint,expected_entitlement_version,displayed_currency,displayed_amount,display_locale,storefront)
               VALUES(?,?,?,decode(repeat('00',32),'hex'),0,'SGD',1,'en-SG','SGP')""",
            operation,
            owner.second,
            offered,
        )
        sql.update("UPDATE app.verified_transaction SET origin_operation_id=? WHERE id=?", operation, proof)
        val confirmed = sql.queryForObject("SELECT first_verified_at FROM app.verified_transaction WHERE id=?", java.sql.Timestamp::class.java, proof)!!.toInstant()
        val scheduledOffer = offerFixture("apple", "synthetic.app", "friend", "annually", enabled = false)
        val laterOffer = offerFixture("apple", "synthetic.app", "member", "annually", enabled = false)
        val unscheduledOffer = offerFixture("apple", "synthetic.app", "friend", "monthly", enabled = false)
        val asOf = Instant.now().truncatedTo(ChronoUnit.MILLIS).plusSeconds(2)
        val effective = asOf.plusSeconds(1)
        val ends = asOf.plusSeconds(2)
        sql.update("UPDATE app.subscription_item SET auto_renew=false,access_until=? WHERE subscription_id=? AND item_role='current'", java.sql.Timestamp.from(ends), subscription)
        sql.update("INSERT INTO app.subscription_item(subscription_id,offer_id,item_role,effective_at) VALUES(?,?,'scheduled',?)", subscription, scheduledOffer, java.sql.Timestamp.from(effective))
        sql.update(
            "INSERT INTO app.subscription_item(subscription_id,offer_id,item_role,effective_at) VALUES(?,?,'scheduled',?),(?,?,'scheduled',NULL)",
            subscription,
            laterOffer,
            java.sql.Timestamp.from(ends.plusSeconds(1)),
            subscription,
            unscheduledOffer,
        )
        val clock = context.getBean(ReadingMembershipClock::class.java)
        val path = "/v1/me/membership"
        try {
            clock.fixed.set(asOf)
            val before = body(call(owner.first, path))
            assertEquals(asOf, Instant.parse(before["asOf"].asText()))
            assertEquals("member", before["tier"].asText())
            assertEquals(effective, Instant.parse(before["validUntil"].asText()))
            assertEquals("friend", before["scheduledChange"]["tier"].asText())
            assertEquals("annually", before["scheduledChange"]["period"].asText())
            assertEquals(effective, Instant.parse(before["scheduledChange"]["effectiveAt"].asText()))
            assertEquals(proof.toString(), before["currentPlan"]["confirmationId"].asText())
            assertEquals(operation.toString(), before["currentPlan"]["requestId"].asText())
            assertEquals(confirmed, Instant.parse(before["currentPlan"]["confirmedAt"].asText()))
            clock.fixed.set(effective)
            val atChange = body(call(owner.first, path))
            assertEquals("member", atChange["tier"].asText())
            assertEquals(ends, Instant.parse(atChange["validUntil"].asText()))
            clock.fixed.set(ends)
            val atEnd = body(call(owner.first, path))
            assertEquals("free", atEnd["tier"].asText())
            assertEquals(before["entitlementVersion"], atEnd["entitlementVersion"])
            sql.update("UPDATE app.verified_transaction SET period_start=? WHERE id=?", java.sql.Timestamp.from(ends.plusSeconds(1)), proof)
            sql.update("UPDATE app.subscription_item SET access_until=? WHERE subscription_id=? AND item_role='current'", java.sql.Timestamp.from(ends.plusSeconds(4)), subscription)
            val beforeStart = body(call(owner.first, path))
            assertEquals("free", beforeStart["tier"].asText())
            assertTrue(beforeStart["validUntil"].isNull)
            clock.fixed.set(ends.plusSeconds(1))
            assertEquals("member", body(call(owner.first, path))["tier"].asText())
        } finally {
            clock.fixed.set(null)
        }
    }

    /** 유예 기간과 복수 스토어의 검증 사실을 합치고 한쪽의 철회 후에도 다른 자격을 보존한다. */
    @Test
    fun membershipCurrentKeepsRemainingProviderAndLastKnownRights() {
        val owner = member()
        val apple = shareEntitlement(owner.second, "friend")
        val google = shareEntitlement(owner.second, "member", provider = "google")
        val path = "/v1/me/membership"
        val proof = sql.queryForObject("SELECT id FROM app.verified_transaction WHERE subscription_id=?", UUID::class.java, apple)!!
        sql.update("UPDATE app.subscription SET normalized_state='grace' WHERE id=?", apple)
        sql.update("UPDATE app.subscription_item SET access_until=now()-interval '1 hour',grace_until=now()+interval '1 hour' WHERE subscription_id=?", apple)
        sql.update("UPDATE app.verified_transaction SET period_end=now()-interval '1 hour' WHERE id=?", proof)
        sql.update("UPDATE app.membership_account SET last_error_code='fixture' WHERE user_id=?", owner.second)
        val grace = body(call(owner.first, path))
        assertEquals("friend", grace["tier"].asText())
        assertEquals(listOf("apple", "google"), grace["activeProviders"].map { it.asText() })
        assertTrue(grace["hasMultipleActiveSubscriptions"].asBoolean())
        assertTrue(grace["capabilities"].all { it.asBoolean() })
        assertEquals("error", grace["refreshStatus"].asText())
        sql.update("UPDATE app.verified_transaction SET revoked_at=now() WHERE id=?", proof)
        val member = body(call(owner.first, path))
        assertEquals("member", member["tier"].asText())
        assertEquals(listOf("google"), member["activeProviders"].map { it.asText() })
        assertFalse(member["hasMultipleActiveSubscriptions"].asBoolean())
        assertFalse(member["capabilities"]["friendLinkForOthers"].asBoolean())
        assertTrue(member["capabilities"]["offline"].asBoolean())
        sql.update("UPDATE app.subscription SET normalized_state='inactive',provider_state='hold' WHERE id=?", google)
        error(call(owner.first, path), 503, "MEMBERSHIP_UNAVAILABLE")
        sql.update("UPDATE app.membership_account SET last_error_code=NULL WHERE user_id=?", owner.second)
        assertEquals("free", body(call(owner.first, path))["tier"].asText())
    }

    /** 다른 앱에 결속된 예약이 본인의 검증 플랜과 유효한 예약을 가리지 않아야 한다. */
    @Test
    fun membershipCurrentIsolatesIncompatibleScheduledOffer() {
        val owner = member()
        val subscription = shareEntitlement(owner.second, "member")
        val incompatible = offerFixture("apple", "different.app", "friend", "monthly", enabled = false)
        val compatible = offerFixture("apple", "synthetic.app", "member", "annually", enabled = false)
        val asOf = Instant.now().truncatedTo(ChronoUnit.MILLIS).plusSeconds(2)
        val effective = asOf.plusSeconds(120)
        sql.update(
            "INSERT INTO app.subscription_item(subscription_id,offer_id,item_role,effective_at) VALUES(?,?,'scheduled',?),(?,?,'scheduled',?)",
            subscription,
            incompatible,
            java.sql.Timestamp.from(asOf.plusSeconds(60)),
            subscription,
            compatible,
            java.sql.Timestamp.from(effective),
        )
        val clock = context.getBean(ReadingMembershipClock::class.java)
        try {
            clock.fixed.set(asOf)
            val path = "/v1/me/membership"
            val result = body(call(owner.first, path))
            assertEquals("member", result["tier"].asText())
            assertEquals("monthly", result["currentPlan"]["period"].asText())
            assertEquals("annually", result["scheduledChange"]["period"].asText())
            assertEquals(effective, Instant.parse(result["validUntil"].asText()))
            sql.update("DELETE FROM app.subscription_item WHERE subscription_id=? AND offer_id=? AND item_role='scheduled'", subscription, compatible)
            val withoutCompatible = body(call(owner.first, path))
            assertEquals(result["entitlementVersion"], withoutCompatible["entitlementVersion"])
            assertEquals(result["currentPlan"], withoutCompatible["currentPlan"])
            assertTrue(withoutCompatible["scheduledChange"].isNull)
            assertTrue(Instant.parse(withoutCompatible["validUntil"].asText()) > effective)
            assertEquals(1, count("app.subscription_item", "offer_id", incompatible))
        } finally {
            clock.fixed.set(null)
        }
    }

    /** 두 읽기 응답이 상품과 자격의 변경 전후 원본을 섞지 않는지 확인한다. */
    @Test
    fun membershipReadUsesConsistentProductAndEntitlementSnapshots() {
        val owner = member()
        val subscription = shareEntitlement(owner.second, "member")
        val listing = offerFixture("apple", "synthetic.app", "member", "monthly")
        val offers = "/v1/membership/offers?platform=ios"
        val current = "/v1/me/membership"
        try {
            val first = withMembershipReadPaused("AND sale_enabled", { call(owner.first, offers) }) {
                db.runtime.connection.use { connection ->
                    connection.autoCommit = false
                    connection.prepareStatement("UPDATE app.product_offer SET sale_enabled=false WHERE id=?").use {
                        it.setObject(1, listing)
                        assertEquals(1, it.executeUpdate())
                    }
                    connection.prepareStatement("UPDATE app.subscription SET normalized_state='revoked' WHERE id=?").use {
                        it.setObject(1, subscription)
                        assertEquals(1, it.executeUpdate())
                    }
                    connection.commit()
                }
            }
            assertEquals("samePlan", body(first)["offers"].single()["selection"].asText())
            assertTrue(body(call(owner.first, offers))["offers"].isEmpty)
            assertEquals("free", body(call(owner.first, current))["tier"].asText())
            sql.update("UPDATE app.subscription SET normalized_state='active' WHERE id=?", subscription)
            val second = withMembershipReadPaused("AS processing", { call(owner.first, current) }) {
                sql.update("UPDATE app.subscription SET normalized_state='revoked' WHERE id=?", subscription)
            }
            assertEquals("member", body(second)["tier"].asText())
            assertEquals("free", body(call(owner.first, current))["tier"].asText())
            assertEquals("revoked", sql.queryForObject("SELECT normalized_state FROM app.subscription WHERE id=?", String::class.java, subscription))
        } finally {
            sql.update("UPDATE app.product_offer SET sale_enabled=false WHERE id=?", listing)
        }
    }

    /** 제품의 지정 조회가 완료된 뒤 독립 연결의 커밋을 기다리도록 시험 경계를 건다. */
    private fun withMembershipReadPaused(fragment: String, request: () -> HttpResponse<String>, change: () -> Unit): HttpResponse<String> {
        val queryFinished = java.util.concurrent.CountDownLatch(1)
        val resumed = java.util.concurrent.CountDownLatch(1)
        val matched = java.util.concurrent.atomic.AtomicBoolean()
        check(
            ReadingJdbcObservation.afterSuccessfulQuery.compareAndSet(null) { statement, _ ->
                if (statement.contains(fragment) && matched.compareAndSet(false, true)) {
                    queryFinished.countDown()
                    check(resumed.await(5, TimeUnit.SECONDS))
                }
            },
        )
        val worker = Executors.newSingleThreadExecutor()
        val response = worker.submit<HttpResponse<String>> { request() }
        try {
            check(queryFinished.await(5, TimeUnit.SECONDS))
            change()
            resumed.countDown()
            return response.get(5, TimeUnit.SECONDS)
        } finally {
            resumed.countDown()
            worker.shutdownNow()
            assertTrue(worker.awaitTermination(10, TimeUnit.SECONDS))
            ReadingJdbcObservation.afterSuccessfulQuery.set(null)
        }
    }

    /** 빈 카탈로그와 저장소 장애를 구분하며 기존 확정 상태를 실패 요청이 변경하지 않는다. */
    @Test
    fun membershipReadDistinguishesCatalogAndDatabaseFailures() {
        val owner = member()
        val subscription = shareEntitlement(owner.second, "friend")
        val path = "/v1/me/membership"
        val offers = "/v1/membership/offers?platform=ios"
        admin("REVOKE SELECT ON app.product_offer FROM foundation_runtime")
        try {
            error(call(owner.first, path), 503, "MEMBERSHIP_UNAVAILABLE")
            error(call(owner.first, offers), 503, "MEMBERSHIP_UNAVAILABLE")
        } finally {
            admin("GRANT SELECT ON app.product_offer TO foundation_runtime")
        }
        assertEquals(subscription.toString(), body(call(owner.first, path))["currentPlan"]["subscriptionId"].asText())
        assertTrue(body(call(owner.first, offers))["offers"].isEmpty)
    }

    /** DB 접속을 얻지 못할 때도 두 경로는 같은 안전한 멤버십 오류를 반환한다. */
    @Test
    fun membershipReadMapsTransactionStartFailure() {
        val owner = member()
        val pool = context.getBean(com.zaxxer.hikari.HikariDataSource::class.java)
        val paths = listOf("/v1/me/membership", "/v1/membership/offers?platform=ios")
        admin("ALTER ROLE foundation_runtime NOLOGIN")
        try {
            pool.hikariPoolMXBean.softEvictConnections()
            val results = paths.map { call(owner.first, it) }
            for (result in results) error(result, 503, "MEMBERSHIP_UNAVAILABLE")
        } finally {
            try {
                admin("ALTER ROLE foundation_runtime LOGIN")
            } finally {
                context.close()
                launch()
            }
        }
        for (path in paths) body(call(owner.first, path))
    }

    /** 배포 앱이 생략된 조회는 빈 매핑을 반환하며 잘못된 설정은 안전하게 실패한다. */
    @Test
    fun membershipReadHandlesMissingAndInvalidStoreConfiguration() {
        val owner = member()
        val listing = offerFixture("apple", "synthetic.app", "member", "monthly")
        try {
            context.close()
            launch(membershipAppleApp = null)
            assertTrue(body(call(owner.first, "/v1/membership/offers?platform=ios"))["offers"].isEmpty)
            context.close()
            launch(membershipAppleApp = "invalid app")
            error(call(owner.first, "/v1/membership/offers?platform=ios"), 503, "MEMBERSHIP_UNAVAILABLE")
        } finally {
            context.close()
            launch()
            sql.update("UPDATE app.product_offer SET sale_enabled=false WHERE id=?", listing)
        }
    }

    /** 두 종류의 읽기 예산은 본인 계정에만 공유하며 다음 분에 회복한다. */
    @Test
    fun membershipReadSharesAnAccountMinuteQuota() {
        val owner = member()
        val other = member()
        val clock = context.getBean(ReadingMembershipClock::class.java)
        val instant = Instant.now().truncatedTo(ChronoUnit.MINUTES).plusSeconds(25)
        val current = "/v1/me/membership"
        val offers = "/v1/membership/offers?platform=ios"
        try {
            clock.fixed.set(instant)
            repeat(119) { body(call(owner.first, offers)) }
            body(call(owner.first, current))
            val limited = call(owner.first, offers)
            assertEquals(429, limited.statusCode())
            assertEquals("RATE_LIMITED", mapper.readTree(limited.body())["code"].asText())
            assertEquals("35", limited.headers().firstValue("Retry-After").orElse(""))
            body(call(other.first, current))
            clock.fixed.set(instant.plusSeconds(35))
            body(call(owner.first, current))
        } finally {
            clock.fixed.set(null)
        }
    }

    /** 큰 판매 매핑은 일부 상품 성공 대신 응답 상한의 표준 오류를 반환한다. */
    @Test
    fun membershipOffersRejectOversizedCatalog() {
        val owner = member()
        val path = "/v1/membership/offers?platform=android"
        try {
            sql.update(
                """
                INSERT INTO app.product_offer(id,provider,environment,app_identifier,product_id,base_plan_id,store_offer_id,tier,period,sale_enabled,configuration_ref)
                SELECT id,'google','production','synthetic.google',id::text||repeat('p',210),repeat('b',240),id::text||repeat('o',210),
                       'friend','annually',true,'membership-size-fixture'
                FROM (SELECT gen_random_uuid() AS id FROM generate_series(1,2000)) fixture
                """.trimIndent(),
            )
            error(call(owner.first, path), 413, "PAYLOAD_TOO_LARGE")
        } finally {
            sql.update("DELETE FROM app.product_offer WHERE configuration_ref='membership-size-fixture'")
        }
        assertTrue(body(call(owner.first, path))["offers"].isEmpty)
    }

    /** 실제 HTTP 호출 수와 제품과 같은 SQL의 실행 계획을 별도 runtime 연결에서 측정한다. */
    @Test
    fun membershipReadUsesIndexedBoundedQueriesWithoutWrites() {
        val owner = member()
        val unrelated = member()
        shareEntitlement(owner.second, "member")
        shareEntitlement(unrelated.second, "member")
        val sale = offerFixture("apple", "synthetic.app", "member", "annually")
        try {
            db.runtime.connection.use { connection ->
                connection.createStatement().use { statement ->
                    statement.executeQuery(
                        """
                        SELECT current_database(),current_user,current_setting('server_version'),current_setting('server_encoding'),current_setting('TimeZone'),
                               has_table_privilege(current_user,'app.product_offer','SELECT'),has_schema_privilege(current_user,'app','CREATE'),
                               has_schema_privilege(current_user,'auth','USAGE')
                        """.trimIndent(),
                    ).use { rows ->
                        check(rows.next())
                        assertTrue(rows.getBoolean(6))
                        assertFalse(rows.getBoolean(7))
                        assertFalse(rows.getBoolean(8))
                        println("Membership DB ${(1..8).joinToString("|") { rows.getString(it) }}")
                    }
                }
            }
            sql.update(
                """
                INSERT INTO app.product_offer(id,provider,environment,app_identifier,product_id,tier,period,subscription_group_id,configuration_ref)
                SELECT id,'apple','production','synthetic.app',id::text,'friend','monthly','group','plan-fixture'
                FROM (SELECT gen_random_uuid() AS id FROM generate_series(1,1200)) fixture
                """.trimIndent(),
            )
            sql.update(
                """
                INSERT INTO app.subscription(id,user_id,provider,environment,app_identifier,provider_key_digest,provider_key_ciphertext,provider_state,normalized_state,snapshot_digest,verified_at)
                SELECT id,?,'apple','production','synthetic.app',decode(replace(id::text,'-','')||repeat('00',16),'hex'),
                decode('00','hex'),'hold','inactive',decode(repeat('00',32),'hex'),now()
                FROM (SELECT gen_random_uuid() AS id FROM generate_series(1,1200)) fixture
                """.trimIndent(),
                unrelated.second,
            )
            admin("ANALYZE app.product_offer; ANALYZE app.subscription; ANALYZE app.subscription_item")
            val tracked = listOf("product_offer", "membership_account", "subscription", "subscription_item", "verified_transaction", "purchase_operation", "command_receipt", "friend_link_grant")
            val before = tracked.associateWith { sql.queryForObject("SELECT count(*) FROM app.$it", Long::class.java) }
            val current = "/v1/me/membership"
            val readBefore = measureMembership(owner.first, current, "AS starts_at")
            val offer = measureMembership(owner.first, "/v1/membership/offers?platform=ios", "AND sale_enabled")
            assertEquals(before, tracked.associateWith { sql.queryForObject("SELECT count(*) FROM app.$it", Long::class.java) })
            repeat(8) { shareEntitlement(owner.second, "member") }
            val readMany = measureMembership(owner.first, current, "AS starts_at")
            assertEquals(readBefore.first, readMany.first)
            assertEquals(0, offer.second)
            assertEquals(0, readBefore.second)
            assertEquals(0, readMany.second)
        } finally {
            sql.update("UPDATE app.product_offer SET sale_enabled=false WHERE id=?", sale)
        }
    }

    /** SQL과 바인딩을 시험 메모리에서만 재사용하고 계획의 계측값을 기록한다. */
    private fun measureMembership(subject: UUID, path: String, filter: String, input: String? = null, status: Int = 200): Pair<Int, Int> {
        val attempts = ReadingJdbcObservation.queries.get()
        val writes = ReadingJdbcObservation.updates.get()
        val successes = java.util.concurrent.atomic.AtomicInteger()
        val returningWrites = java.util.concurrent.atomic.AtomicInteger()
        val captured = java.util.concurrent.atomic.AtomicReference<Pair<String, Array<*>>>()
        val proofCheck = java.util.concurrent.atomic.AtomicReference<Pair<String, Array<*>>>()
        check(
            ReadingJdbcObservation.afterSuccessfulQuery.compareAndSet(null) { statement, arguments ->
                successes.incrementAndGet()
                if (statement.startsWith("INSERT INTO")) returningWrites.incrementAndGet()
                if (statement.contains(filter)) check(captured.compareAndSet(null, statement to (arguments.last() as Array<*>)))
                if (status == 201 && statement.contains("OR EXISTS (SELECT 1 FROM app.membership_reconciliation r")) {
                    check(proofCheck.compareAndSet(null, statement to (arguments.last() as Array<*>)))
                }
            },
        )
        val response = try {
            call(subject, path, input).also {
                if (status == 409) error(it, 409, "VERSION_CONFLICT") else purchaseBody(it, status)
            }
        } finally {
            ReadingJdbcObservation.afterSuccessfulQuery.set(null)
        }
        val queries = ReadingJdbcObservation.queries.get() - attempts
        assertEquals(successes.get(), queries)
        val plan = membershipPlan(checkNotNull(captured.get()), readOnly = input == null)
        val writeCount = ReadingJdbcObservation.updates.get() - writes + returningWrites.get()
        val label = if (input == null) "Membership" else "Purchase"
        println("$label JDBC path=${path.substringBefore('?')} status=$status queries=$queries writes=$writeCount returningWrites=${returningWrites.get()} responseBytes=${response.body().toByteArray(Charsets.UTF_8).size} planIndexes=${plan.findValues("Index Name")} actualRows=${plan["Actual Rows"]} sharedHits=${plan["Shared Hit Blocks"]}")
        println("$label plan path=${path.substringBefore('?')} status=$status $plan")
        if (status == 201) println("Purchase proof plan path=$path ${membershipPlan(checkNotNull(proofCheck.get()), readOnly = true)}")
        return queries to writeCount
    }

    /** 실제 SQL과 파라미터를 동일 런타임 연결에서 사용해 계획을 얻는다. */
    private fun membershipPlan(captured: Pair<String, Array<*>>, readOnly: Boolean): JsonNode = db.runtime.connection.use { connection ->
        val (statement, bindings) = captured
        connection.isReadOnly = readOnly
        connection.prepareStatement("EXPLAIN (ANALYZE, BUFFERS, FORMAT JSON) $statement").use { query ->
            bindings.forEachIndexed { index, value -> query.setObject(index + 1, value) }
            query.executeQuery().use { rows ->
                check(rows.next())
                mapper.readTree(rows.getString(1)).single()["Plan"]
            }
        }
    }

    /** 운영 가격을 저장하지 않고 공급자별 판매 매핑의 가시성만 준비한다. */
    private fun offerFixture(provider: String, app: String, tier: String, period: String, environment: String = "production", enabled: Boolean = true): UUID {
        val id = UUID.randomUUID()
        sql.update(
            """INSERT INTO app.product_offer
                (id,provider,environment,app_identifier,product_id,base_plan_id,subscription_group_id,tier,period,sale_enabled,configuration_ref)
                VALUES(?,?,?,?,?,?,?,?,?,?, 'fixture')""",
            id, provider, environment, app, "synthetic.$id", "base".takeIf { provider == "google" }, "group".takeIf { provider == "apple" }, tier, period, enabled,
        )
        return id
    }

    /** 작성자 예외와 실제 Friend 근거를 적용하고 replay에서는 현재 읽기 권한을 다시 확인한다. */
    @Test
    fun sharingFriendGrantUsesVerifiedEligibilityAndReplay() {
        val author = member()
        val friend = member()
        val standard = member()
        val sandbox = member()
        val pending = member()
        val story = story(author.second, memberOnly = true).first
        val general = story(author.second).first
        val otherStory = story(author.second, memberOnly = true).first
        val friendSubscription = shareEntitlement(friend.second, "friend")
        shareEntitlement(standard.second, "member")
        shareEntitlement(sandbox.second, "friend", "sandbox")
        sql.update("INSERT INTO app.membership_account(user_id,apple_account_token,google_account_id,last_error_code) VALUES(?,?,?,'fixture')", pending.second, UUID.randomUUID(), UUID.randomUUID().toString().replace("-", "") + "a".repeat(11))

        error(grantCall(story, UUID.randomUUID()), 401, "AUTH_REQUIRED")
        error(grantCall(general, UUID.randomUUID(), author.first), 409, "USE_GENERAL_LINK")
        error(grantCall(story, UUID.randomUUID(), standard.first), 403, "FRIEND_LINK_NOT_ALLOWED")
        error(grantCall(story, UUID.randomUUID(), sandbox.first), 403, "FRIEND_LINK_NOT_ALLOWED")
        error(grantCall(story, UUID.randomUUID(), pending.first), 503, "MEMBERSHIP_UNAVAILABLE")
        val operation = UUID.randomUUID()
        val own = body(grantCall(story, operation, author.first))
        val granted = body(grantCall(story, operation, friend.first))
        assertNotEquals(own["grantId"], granted["grantId"])
        val grantId = UUID.fromString(granted["grantId"].asText())
        assertEquals(7L, sql.queryForObject("SELECT entitlement_version FROM app.friend_link_grant WHERE id=?", Long::class.javaObjectType, grantId))
        assertEquals("author", sql.queryForObject("SELECT qualification FROM app.friend_link_grant WHERE id=?", String::class.java, UUID.fromString(own["grantId"].asText())))
        val url = granted["current"]["value"]["url"].asText()
        val token = URI(url).rawQuery.substringAfter("friend=")
        assertEquals(story.toString(), body(get(story, query = "?friendLinkToken=$token"))["id"].asText())
        error(grantCall(otherStory, operation, friend.first), 409, "OPERATION_CONFLICT")

        sql.update("UPDATE app.subscription SET normalized_state='expired' WHERE id=?", friendSubscription)
        val replay = body(grantCall(story, operation, friend.first))
        assertTrue(replay["replayed"].asBoolean())
        assertTrue(url == replay["current"]["value"]["url"].asText())
        error(grantCall(story, UUID.randomUUID(), friend.first), 403, "FRIEND_LINK_NOT_ALLOWED")
        sql.update("INSERT INTO app.block(actor_id,writer_id,active,version) VALUES(?,?,true,1)", friend.second, author.second)
        val unavailable = body(grantCall(story, operation, friend.first))
        assertEquals("unavailable", unavailable["current"]["status"].asText())
        assertEquals(granted["grantId"], unavailable["current"]["id"])
        assertFalse(unavailable["current"].has("value"))
        assertEquals(2, count("app.friend_link_grant", "story_id", story))
    }

    /** 같은 구독 안에서도 Member 거래를 Friend 자격으로 사용하면 발급을 거절한다. */
    @Test
    fun sharingFriendGrantRejectsMismatchedTierProof() {
        val author = member()
        val reader = member()
        val id = story(author.second, memberOnly = true).first
        val subscription = shareEntitlement(reader.second, "member")
        val friendOffer = UUID.randomUUID()
        sql.update(
            "INSERT INTO app.product_offer(id,provider,environment,app_identifier,product_id,tier,period,subscription_group_id,configuration_ref) VALUES(?,'apple','production','synthetic.app',?,'friend','monthly','group','synthetic')",
            friendOffer,
            friendOffer.toString(),
        )
        sql.update("UPDATE app.subscription_item SET offer_id=? WHERE subscription_id=? AND item_role='current'", friendOffer, subscription)
        error(call(reader.first, "/v1/me/membership"), 503, "MEMBERSHIP_UNAVAILABLE")
        error(grantCall(id, UUID.randomUUID(), reader.first), 503, "MEMBERSHIP_UNAVAILABLE")
        assertEquals(0, count("app.friend_link_grant", "story_id", id))
    }

    /** 실제 사용자 잠금에서 대기한 두 명령이 하나의 grant만 만들고 실패한 커밋은 롤백한다. */
    @Test
    fun sharingConcurrentGrantAndCommitFailure() {
        val author = member()
        val story = story(author.second, memberOnly = true).first
        val operation = UUID.randomUUID()
        val pool = Executors.newFixedThreadPool(2)
        try {
            db.admin().use { c ->
                c.autoCommit = false
                try {
                    val blocker = c.prepareStatement("SELECT pg_backend_pid() FROM app.app_user WHERE id=? FOR NO KEY UPDATE").use { s ->
                        s.setObject(1, author.second)
                        s.executeQuery().use {
                            check(it.next())
                            it.getInt(1)
                        }
                    }
                    val first = pool.submit<HttpResponse<String>> { grantCall(story, operation, author.first) }
                    val second = pool.submit<HttpResponse<String>> { grantCall(story, operation, author.first) }
                    val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5)
                    var waiting = false
                    while (!waiting && System.nanoTime() < deadline) {
                        waiting = sql.queryForObject("SELECT EXISTS(SELECT 1 FROM pg_stat_activity WHERE ?=ANY(pg_blocking_pids(pid)))", Boolean::class.java, blocker) == true
                        if (!waiting) java.util.concurrent.locks.LockSupport.parkNanos(TimeUnit.MILLISECONDS.toNanos(10))
                    }
                    assertTrue(waiting)
                    assertFalse(first.isDone || second.isDone)
                    assertEquals(0, count("app.friend_link_grant", "story_id", story))
                    c.commit()
                    val results = listOf(body(first.get(10, TimeUnit.SECONDS)), body(second.get(10, TimeUnit.SECONDS)))
                    assertEquals(listOf(false, true), results.map { it["replayed"].asBoolean() }.sorted())
                    assertEquals(1, results.map { it["grantId"] }.distinct().size)
                    assertTrue(results[0]["current"]["value"]["url"] == results[1]["current"]["value"]["url"])
                } finally {
                    c.rollback()
                }
            }
        } finally {
            pool.shutdownNow()
            assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS))
        }
        assertEquals(1, count("app.friend_link_grant", "story_id", story))

        val fails = UUID.randomUUID()
        admin(
            """
            CREATE FUNCTION foundation_fixture.fail_grant_commit() RETURNS trigger LANGUAGE plpgsql AS $$
            BEGIN RAISE EXCEPTION 'synthetic' USING ERRCODE='23514'; END $$;
            CREATE CONSTRAINT TRIGGER fail_grant_commit AFTER INSERT ON app.friend_link_grant DEFERRABLE INITIALLY DEFERRED
                FOR EACH ROW WHEN (NEW.operation_id='$fails') EXECUTE FUNCTION foundation_fixture.fail_grant_commit();
            """.trimIndent(),
        )
        try {
            error(grantCall(story, fails, author.first), 500, "INTERNAL_ERROR")
            assertEquals(0, count("app.friend_link_grant", "operation_id", fails))
        } finally {
            admin("DROP TRIGGER fail_grant_commit ON app.friend_link_grant; DROP FUNCTION foundation_fixture.fail_grant_commit()")
        }
        assertFalse(body(grantCall(story, fails, author.first))["replayed"].asBoolean())
        assertEquals(1, count("app.friend_link_grant", "operation_id", fails))
    }

    /** PostgreSQL 잠금 대기 중 클라이언트 소켓을 끊고 원래 발급 결과를 복구한다. */
    @Test
    fun sharingGrantRecoversAfterSocketDisconnect() {
        val author = member()
        val id = story(author.second, memberOnly = true).first
        val operation = UUID.randomUUID()
        val payload = """{"operationId":"$operation"}""".toByteArray()
        db.admin().use { holder ->
            holder.autoCommit = false
            try {
                val pid = holder.prepareStatement("SELECT pg_backend_pid() FROM app.app_user WHERE id=? FOR NO KEY UPDATE").use { statement ->
                    statement.setObject(1, author.second)
                    statement.executeQuery().use {
                        check(it.next())
                        it.getInt(1)
                    }
                }
                java.net.Socket().use { socket ->
                    socket.connect(InetSocketAddress("127.0.0.1", port), 2000)
                    socket.setSoLinger(true, 0)
                    val head = "POST /v1/stories/$id/friend-links HTTP/1.1\r\nHost: 127.0.0.1:$port\r\nAuthorization: Bearer ${token(author.first)}\r\n" +
                        "Content-Type: application/json\r\nContent-Length: ${payload.size}\r\nConnection: close\r\n\r\n"
                    socket.getOutputStream().apply {
                        write(head.toByteArray(Charsets.US_ASCII))
                        write(payload)
                        flush()
                    }
                    waitForSharingState("grant transaction waits on actor lock") {
                        sql.queryForObject("SELECT EXISTS(SELECT 1 FROM pg_stat_activity WHERE ?=ANY(pg_blocking_pids(pid)))", Boolean::class.java, pid) == true
                    }
                }
                holder.commit()
            } finally {
                holder.rollback()
            }
        }
        waitForSharingState("original grant committed after disconnect") { count("app.friend_link_grant", "operation_id", operation) == 1 }
        val replay = body(grantCall(id, operation, author.first))
        assertTrue(replay["replayed"].asBoolean())
        assertEquals(id.toString(), body(resolveShare(replay["current"]["value"]["url"].asText()))["target"]["id"].asText())
        assertEquals(1, count("app.friend_link_grant", "operation_id", operation))
    }

    /** 제한 시간 안에 실제 DB에서 대기나 커밋 조건이 보이는지 확인한다. */
    private fun waitForSharingState(message: String, observed: () -> Boolean) {
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(6)
        while (System.nanoTime() < deadline) {
            if (observed()) return
            java.util.concurrent.locks.LockSupport.parkNanos(TimeUnit.MILLISECONDS.toNanos(10))
        }
        assertTrue(false, message)
    }

    /** 발급 origin과 키 회전 뒤에도 이전 확정 링크는 원래 형태로 복원한다. */
    @Test
    fun sharingGrantKeepsOriginalKeyAndOrigin() {
        val author = member()
        val id = story(author.second, memberOnly = true).first
        val operation = UUID.randomUUID()
        val url = body(grantCall(id, operation, author.first))["current"]["value"]["url"].asText()
        context.close()
        try {
            launch(origin = "https://new.example.test", issuingKey = "rotated", allowedOrigin = "https://share.example.test")
            val replay = body(grantCall(id, operation, author.first))
            assertTrue(replay["current"]["value"]["url"].asText() == url)
            val fresh = body(grantCall(id, UUID.randomUUID(), author.first))["current"]["value"]["url"].asText()
            assertTrue(fresh.startsWith("https://new.example.test/article/$id?friend=fl1.rotated."))
            assertEquals(id.toString(), body(get(id, query = "?friendLinkToken=" + URI(url).rawQuery.substringAfter("friend=")))["id"].asText())
            assertEquals(id.toString(), body(resolveShare(url))["target"]["id"].asText())
            assertEquals(id.toString(), body(resolveShare(fresh))["target"]["id"].asText())
            context.close()
            launch(origin = null)
            error(shareCall("/v1/share-addresses/query", shareInput("story", id)), 503, "SHARE_ORIGIN_NOT_CONFIGURED")
            error(grantCall(id, UUID.randomUUID(), author.first), 503, "SHARE_ORIGIN_NOT_CONFIGURED")
            error(resolveShare(url), 503, "SHARE_ORIGIN_NOT_CONFIGURED")
        } finally {
            context.close()
            launch()
        }
    }

    /** 공개 대상 다섯 종류와 인용의 주소·카드를 읽고 소유 목록의 비공개 경계를 확인한다. */
    @Test
    fun sharingAddressesAndExactPassages() {
        val author = member()
        val reader = member()
        val (id, revision) = story(author.second, payload = """{"blocks":[{"kind":"text","text":"가😀나","bold":false,"highlight":null}]}""", visibility = "unlisted")
        val publication = UUID.randomUUID()
        val topic = UUID.randomUUID()
        val list = UUID.randomUUID()
        sql.update("INSERT INTO app.publication(id,name) VALUES(?,'공개 출판물')", publication)
        sql.update("INSERT INTO app.topic(id,name,publishing_search_key,catalog_position) VALUES(?,'공유 토픽','공유토픽',0)", topic)
        sql.update("INSERT INTO app.story_list(id,owner_user_id,kind,name,name_key,description,visibility) VALUES(?,?,'custom','공유 목록','공유 목록','','public')", list, author.second)
        for ((kind, target) in mapOf("story" to id, "writer" to author.second, "publication" to publication, "topic" to topic, "list" to list)) {
            val input = shareInput(kind, target)
            val result = body(shareCall("/v1/share-addresses/query", input))
            val route = if (kind == "story") "article" else kind
            assertEquals("https://share.example.test/$route/$target", result["url"].asText())
            assertEquals(kind, result["target"]["kind"].asText())
            assertTrue(result["passage"].isNull)
            assertFalse(result["card"]["bodyImagesIncluded"].asBoolean())
            val opened = body(resolveShare(result["url"].asText()))
            assertEquals(result["target"], opened["target"])
            assertEquals(if (kind in setOf("writer", "publication")) "identity" else kind, opened["destination"].asText())
            assertTrue(opened["friendLinkToken"].isNull && opened["passage"].isNull)
            val current = when (opened["destination"].asText()) {
                "story" -> body(get(target))["id"]
                "identity" -> body(call(reader.first, "/v1/identities/$kind/$target"))["identity"]["id"]
                "topic" -> body(call(reader.first, "/v1/topics/$target"))["topic"]["id"]
                else -> body(call(reader.first, "/v1/lists/$target?view=public"))["id"]
            }
            assertEquals(target.toString(), current.asText())
        }
        val quoted = shareInput("story", id, """{"storyId":"$id","contentVersion":"cv1:$revision:body","start":1,"end":3,"text":"😀"}""")
        val result = body(shareCall("/v1/share-addresses/query", quoted, reader.first))
        assertEquals("https://share.example.test/article/$id#cv=cv1%3A$revision%3Abody&start=1&end=3", result["url"].asText())
        assertEquals("😀", result["passage"]["text"].asText())
        assertEquals("😀", result["card"]["subtitle"].asText())
        val url = result["url"].asText()
        assertEquals(result["passage"], body(resolveShare(url, reader.first))["passage"])
        error(resolveShare(url.replace("start=1", "start=2")), 409, "PASSAGE_CHANGED")
        error(resolveShare(url.replace(revision.toString(), UUID.randomUUID().toString())), 409, "PASSAGE_CHANGED")
        error(shareCall("/v1/share-addresses/query", quoted.replace("😀", "가")), 409, "PASSAGE_CHANGED")
        error(shareCall("/v1/share-addresses/query", quoted.replace("\"start\":1", "\"start\":2")), 409, "PASSAGE_CHANGED")
        error(shareCall("/v1/share-addresses/query", quoted.replace(revision.toString(), UUID.randomUUID().toString())), 409, "PASSAGE_CHANGED")
        error(shareCall("/v1/share-addresses/query", shareInput("story", id).replace(",\"passage\":null", "")), 400, "VALIDATION_FAILED")
        error(call(reader.first, "/v1/share-addresses/query", shareInput("story", id), "invalid"), 401, "AUTH_INVALID")
        sql.update("UPDATE app.story_list SET visibility='private' WHERE id=?", list)
        error(shareCall("/v1/share-addresses/query", shareInput("list", list), author.first), 403, "SHARING_NOT_ALLOWED")
        error(resolveShare("https://share.example.test/list/$list", author.first), 404, "SHARE_TARGET_UNAVAILABLE")
        error(resolveShare("https://share.example.test/list/$list"), 404, "SHARE_TARGET_UNAVAILABLE")
        sql.update("INSERT INTO app.block(actor_id,writer_id,active,version) VALUES(?,?,true,1)", reader.second, author.second)
        error(shareCall("/v1/share-addresses/query", shareInput("story", id), reader.first), 404, "SHARE_TARGET_UNAVAILABLE")
        error(resolveShare(url, reader.first), 404, "SHARE_TARGET_UNAVAILABLE")
        assertEquals(0, count("app.friend_link_grant", "story_id", id))
    }

    /** 주소 조회는 공백뿐인 인용, NUL, 짝이 없는 서러게이트를 입력 오류로 반환한다. */
    @Test
    fun sharingAddressRejectsBlankQuoteAndInvalidUnicode() {
        val author = member()
        val (id, revision) = story(author.second, payload = """{"blocks":[{"kind":"text","text":"가 \u00a0\ufeff 나","bold":false,"highlight":null}]}""")
        for (invalid in listOf(" \\u00a0\\ufeff ", "\\u0000", "\\ud800", "\\udc00")) {
            val passage = """{"storyId":"$id","contentVersion":"cv1:$revision:body","start":1,"end":5,"text":"$invalid"}"""
            fieldError(shareCall("/v1/share-addresses/query", shareInput("story", id, passage)), "/passage/text", "INVALID")
        }
        val badVersion = """{"storyId":"$id","contentVersion":"cv1:\u0000:body","start":0,"end":1,"text":"가"}"""
        fieldError(shareCall("/v1/share-addresses/query", shareInput("story", id, badVersion)), "/passage/contentVersion", "INVALID")
        val reversed = """{"storyId":"$id","contentVersion":"cv1:$revision:body","start":2,"end":1,"text":"가"}"""
        fieldError(shareCall("/v1/share-addresses/query", shareInput("story", id, reversed)), "/passage/end", "INVALID")
        val valid = """{"storyId":"$id","contentVersion":"cv1:$revision:body","start":0,"end":5,"text":"가 \u00a0\ufeff "}"""
        assertEquals("가 \u00a0\ufeff ", body(shareCall("/v1/share-addresses/query", shareInput("story", id, valid)))["passage"]["text"].asText())
    }

    /** 공백만 있는 원본 제목은 공유 카드나 일반 주소를 만들 수 없다. */
    @Test
    fun sharingAddressRejectsBlankTitle() {
        val author = member()
        val (blankTitle, _) = story(author.second, title = " \u00a0\ufeff ")
        error(shareCall("/v1/share-addresses/query", shareInput("story", blankTitle)), 403, "SHARING_NOT_ALLOWED")
    }

    /** 선택 원문이 공백뿐이면 링크에서 구절을 복원하지 않으며 유효 구절의 공백은 보존한다. */
    @Test
    fun sharingResolveRejectsBlankPassage() {
        val author = member()
        val (id, revision) = story(author.second, payload = """{"blocks":[{"kind":"text","text":"가 \u00a0\ufeff 나","bold":false,"highlight":null}]}""")
        val quoteLink = "https://share.example.test/article/$id#cv=cv1%3A$revision%3Abody&start=1&end=5"
        error(resolveShare(quoteLink), 409, "PASSAGE_CHANGED")
        assertEquals("가 \u00a0\ufeff ", body(resolveShare(quoteLink.replace("start=1", "start=0")))["passage"]["text"].asText())
    }

    /** 짧은 URL에서 조합한 큰 구절은 응답 UTF-8 상한을 넘으면 부분 공개 없이 실패한다. */
    @Test
    fun sharingResolveBoundsJsonResponse() {
        val author = member()
        val text = "가".repeat(45_000)
        val block = """{"kind":"text","text":"$text","bold":false,"highlight":null}"""
        val (id, revision) = story(author.second, payload = """{"blocks":[${List(8) { block }.joinToString(",")}]}""")
        val url = "https://share.example.test/article/$id#cv=cv1%3A$revision%3Abody&start=0&end="
        assertEquals("가", body(resolveShare(url + "1"))["passage"]["text"].asText())
        error(resolveShare(url + (text.length * 8 + 14)), 413, "PAYLOAD_TOO_LARGE")
    }

    /** 허용 origin과 경로·query·fragment의 모호한 입력은 외부 HTTP 없이 거절한다. */
    @Test
    fun sharingResolveRejectsInvalidUrlAndInput() {
        val reader = member()
        val id = story(reader.second).first
        val address = "https://share.example.test/article/$id"
        val received = redirectedRequests.get()
        for (invalid in listOf(
            "$issuer/redirect-target", address.replace(".example.", ".outside."), address.replace(".test/", ".test:444/"),
            address.replace("/article/", "/article//"), "$address/", "$address?preview=friend", "$address?friend=a&friend=b",
            "$address?friend=%ZZ", "$address?", "$address#cv=body&start=1&start=2", "$address#cv=x&start=0&end=1&text=private",
            "$address#cv=body&start=0&end=9007199254740992", "https://share.example.test/topic/$id#cv=x&start=0&end=1",
            address + "😀".repeat(8193 - address.length),
        )) {
            val response = resolveShare(invalid)
            error(response, 400, "INVALID_SHARE_URL")
            assertEquals("/url", mapper.readTree(response.body())["fieldErrors"].first()["path"].asText())
            assertFalse(response.body().contains(invalid))
        }
        assertEquals(received, redirectedRequests.get())
        assertEquals(id.toString(), body(resolveShare(address.replace(".test/", ".test:443/")))["target"]["id"].asText())
        assertEquals(id.toString(), body(resolveShare("HTTPS://SHARE.EXAMPLE.TEST/article/${id.toString().uppercase()}"))["target"]["id"].asText())
        error(resolveShare(address.replace(id.toString(), "00000000-0000-1000-8000-000000000000")), 400, "INVALID_SHARE_URL")
        error(resolveShare("https://share.example.test/topic/$id"), 404, "SHARE_TARGET_UNAVAILABLE")
        error(call(reader.first, "/v1/share-links/resolve", resolveInput(address), "invalid"), 401, "AUTH_INVALID")
        for (input in listOf("{}", """{"url":null}""", """{"url":123}""", """{"url":"$address","url":"$address"}""", """{"url":"$address","target":{}}""")) {
            error(shareCall("/v1/share-links/resolve", input), 400, "VALIDATION_FAILED")
        }
        error(shareCall("/v1/share-links/resolve?preview=friend", resolveInput(address)), 400, "VALIDATION_FAILED")
    }

    /** 발급·수신·본문·설명·사진의 범위와 차단 뒤 재진입을 같은 실제 grant로 확인한다. */
    @Test
    fun sharingResolvedFriendScopeSurvivesOnlyCurrentAccess() {
        val author = member()
        val recipient = member()
        val asset = UUID.randomUUID()
        val metadata = """{"imageUrl":"https://images.unsplash.com/fixture-photo","photographerName":"사진가","photographerUrl":"https://unsplash.com/@fixture","providerName":"Unsplash","providerUrl":"https://unsplash.com/"}"""
        sql.update("INSERT INTO app.asset(id,uploader_id,purpose,origin,state,provider_asset_id,width,height,provider_metadata,ready_at) VALUES(?,?,'editor','unsplash','ready',?,10,20,?::jsonb,CURRENT_TIMESTAMP)", asset, author.second, asset.toString(), metadata)
        val (id, revision) = story(author.second, "leveled", """{"facts":[],"interpretation":[]}""", """{"hero":{"kind":"asset","assetId":"$asset","description":"설명"}}""", memberOnly = true)
        sql.update("INSERT INTO app.document_reference(id,revision_id,occurrence_key,kind,asset_id,start_offset) VALUES(?,?,'hero','image',?,0)", UUID.randomUUID(), revision, asset)
        sql.update("INSERT INTO app.level_content(revision_id,level,paragraphs,example,content_hash) VALUES(?,'adult',ARRAY['가😀나'],'',decode(repeat('00',32),'hex'))", revision)
        val grant = body(grantCall(id, UUID.randomUUID(), author.first))
        val url = grant["current"]["value"]["url"].asText()
        val grantId = UUID.fromString(grant["grantId"].asText())
        val opened = body(resolveShare(url, recipient.first))
        val friend = opened["friendLinkToken"].asText()
        assertTrue(url.endsWith("?friend=$friend"))
        assertTrue(opened["passage"].isNull)
        val photoPath = "/v1/assets/$asset/access?context=story&contextId=$id&contentVersion=cv1:$revision:body&friendLinkToken=$friend"
        assertEquals(id.toString(), body(get(id, recipient.first, "?friendLinkToken=$friend"))["id"].asText())
        val explanationPath = "/v1/stories/$id/explanations/adult?revisionId=$revision&friendLinkToken=$friend"
        assertEquals("가😀나", body(call(recipient.first, explanationPath))["paragraphs"].first().asText())
        assertEquals("external", body(call(recipient.first, photoPath))["access"]["kind"].asText())
        assertEquals(id.toString(), body(resolveShare(url))["target"]["id"].asText())
        val other = story(author.second).first
        error(resolveShare(url.replace(id.toString(), other.toString())), 404, "SHARE_TARGET_UNAVAILABLE")
        error(call(recipient.first, photoPath.replace("contextId=$id", "contextId=$other")), 404, "SHARE_TARGET_UNAVAILABLE")
        val wrongSignature = friend.dropLast(1) + if (friend.last() == 'A') "E" else "A"
        val tampered = resolveShare(url.substringBefore("?") + "?friend=$wrongSignature")
        error(tampered, 404, "SHARE_TARGET_UNAVAILABLE")
        assertFalse(tampered.body().contains(wrongSignature))
        val quoted = "$url#cv=cv1%3A$revision%3Aadult&start=1&end=3"
        val beforeBlock = overlapRead("level_content", { resolveShare(quoted, recipient.first) }) {
            sql.update("INSERT INTO app.block(actor_id,writer_id,active) VALUES(?,?,true)", recipient.second, author.second)
        }
        assertEquals("😀", body(beforeBlock)["passage"]["text"].asText())
        assertEquals(1, count("app.block", "actor_id", recipient.second))
        error(resolveShare(url, recipient.first), 404, "SHARE_TARGET_UNAVAILABLE")
        error(get(id, recipient.first, "?friendLinkToken=$friend"), 403, "STORY_ACCESS_DENIED")
        error(call(recipient.first, explanationPath), 403, "STORY_ACCESS_DENIED")
        error(call(recipient.first, photoPath), 403, "STORY_ACCESS_DENIED")
        sql.update("UPDATE app.friend_link_grant SET token_digest=decode(repeat('00',32),'hex') WHERE id=?", grantId)
        error(resolveShare(url), 404, "SHARE_TARGET_UNAVAILABLE")
        sql.update("DELETE FROM app.friend_link_grant WHERE id=?", grantId)
        error(resolveShare(url), 404, "SHARE_TARGET_UNAVAILABLE")
    }

    /** 해석 중 목록 공개 철회나 본문 교체가 확정돼도 그 요청은 한 스냅샷만 사용한다. */
    @Test
    fun sharingResolveSeesOneSnapshotAndRechecksTheNextRequest() {
        val author = member()
        val reader = member()
        val list = UUID.randomUUID()
        sql.update("INSERT INTO app.story_list(id,owner_user_id,kind,name,name_key,description,visibility) VALUES(?,?,'custom','공개 목록','공개 목록','','public')", list, author.second)
        val listUrl = "https://share.example.test/list/$list"
        val previousList = overlapRead("block", { resolveShare(listUrl, reader.first) }) {
            sql.update("UPDATE app.story_list SET visibility='private' WHERE id=?", list)
        }
        assertEquals("list", body(previousList)["destination"].asText())
        error(resolveShare(listUrl, reader.first), 404, "SHARE_TARGET_UNAVAILABLE")
        sql.update("UPDATE app.story_list SET name=NULL,name_key=NULL,description=NULL,deleted_at=CURRENT_TIMESTAMP WHERE id=?", list)
        error(resolveShare(listUrl), 404, "SHARE_TARGET_UNAVAILABLE")

        val (id, version) = story(author.second, "leveled", """{"facts":["사실"],"interpretation":[]}""", "{}")
        sql.update("INSERT INTO app.level_content(revision_id,level,paragraphs,example,content_hash) VALUES(?,'adult',ARRAY['이전 설명'],'',decode(repeat('00',32),'hex'))", version)
        val url = "https://share.example.test/article/$id#cv=cv1%3A$version%3Aadult&start=0&end=2"
        val newVersion = UUID.randomUUID()
        val previousStory = overlapRead("level_content", { resolveShare(url, reader.first) }) {
            sql.update("INSERT INTO app.published_revision(id,story_id,revision_number,kind,title,payload,content_hash,reading_minutes) VALUES(?,?,2,'leveled','새 제목','{\"facts\":[\"새 본문\"],\"interpretation\":[]}',decode(repeat('00',32),'hex'),1)", newVersion, id)
            sql.update("UPDATE app.story SET current_revision_id=? WHERE id=?", newVersion, id)
        }
        assertEquals("이전", body(previousStory)["passage"]["text"].asText())
        assertEquals(newVersion, sql.queryForObject("SELECT current_revision_id FROM app.story WHERE id=?", UUID::class.java, id))
        error(resolveShare(url, reader.first), 409, "PASSAGE_CHANGED")
        assertEquals(id.toString(), body(resolveShare(url.substringBefore('#')))["target"]["id"].asText())
    }

    /** 실제 HTTP 조회·발급·재확인의 JDBC 횟수와 기존 grant 인덱스 계획을 함께 관측한다. */
    @Test
    fun sharingQueryCostAndGrantIndex() {
        val author = member()
        val (id, _) = story(author.second, memberOnly = true)
        val operation = UUID.randomUUID()
        sql.update(
            """
            INSERT INTO app.friend_link_grant(id,issuer_id,story_id,operation_id,request_fingerprint,key_id,token_digest,issued_origin,qualification)
            SELECT id,?,?,gen_random_uuid(),decode(repeat('00',32),'hex'),'fixture',
            decode(replace(id::text,'-','')||repeat('00',16),'hex'),'https://share.example.test','author'
            FROM (SELECT gen_random_uuid() AS id FROM generate_series(1,1200)) fixtures
            """.trimIndent(),
            author.second,
            id,
        )
        admin("ANALYZE app.friend_link_grant")
        val tables = listOf("command_receipt", "reading_history", "story", "published_revision", "profile")
        val before = tables.associateWith { sql.queryForObject("SELECT count(*) FROM app.$it", Long::class.java) }
        val observed = linkedMapOf<String, List<Int>>()

        /** 실제 HTTP 한 건의 JDBC 시도·성공·쓰기 호출 차이만 집계한다. */
        fun measure(label: String, request: () -> HttpResponse<String>): HttpResponse<String> {
            val queries = ReadingJdbcObservation.queries.get()
            val updates = ReadingJdbcObservation.updates.get()
            val success = java.util.concurrent.atomic.AtomicInteger()
            ReadingJdbcObservation.afterSuccessfulQuery.set { _, _ -> success.incrementAndGet() }
            return try {
                request().also {
                    observed[label] = listOf(ReadingJdbcObservation.queries.get() - queries, success.get(), ReadingJdbcObservation.updates.get() - updates, it.body().toByteArray(Charsets.UTF_8).size)
                }
            } finally {
                ReadingJdbcObservation.afterSuccessfulQuery.set(null)
            }
        }
        val address = body(measure("address") { shareCall("/v1/share-addresses/query", shareInput("story", id)) })
        val grant = body(measure("issue") { grantCall(id, operation, author.first) })
        assertTrue(body(measure("replay") { grantCall(id, operation, author.first) })["replayed"].asBoolean())
        val url = grant["current"]["value"]["url"].asText()
        body(measure("resolve") { resolveShare(url) })
        error(measure("denied") { resolveShare("${address["url"].asText()}?preview=friend") }, 400, "INVALID_SHARE_URL")
        assertEquals(1201, count("app.friend_link_grant", "story_id", id))
        assertEquals(before, tables.associateWith { sql.queryForObject("SELECT count(*) FROM app.$it", Long::class.java) })
        assertEquals(listOf(0, 1, 0, 0, 0), observed.values.map { it[2] })
        assertTrue(observed.values.all { it[0] == it[1] })
        val plans = listOf(
            sql.queryForList("EXPLAIN (ANALYZE, BUFFERS, FORMAT JSON) SELECT id,story_id,request_fingerprint,key_id,token_digest,issued_origin,issued_at FROM app.friend_link_grant WHERE issuer_id=? AND operation_id=?", author.second, operation),
            sql.queryForList("EXPLAIN (ANALYZE, BUFFERS, FORMAT JSON) SELECT story_id,key_id,token_digest FROM app.friend_link_grant WHERE id=?", UUID.fromString(grant["grantId"].asText())),
        ).map { rows -> mapper.readTree(rows.single().values.single().toString())[0]["Plan"] }
        assertEquals(listOf("db_shr_01_5", "db_shr_01_4"), plans.map { it["Index Name"].asText() })
        assertTrue(plans.all { it["Actual Rows"].asInt() == 1 })
        println("Sharing JDBC [queries, successes, updates, response bytes]: $observed. Existing grant plans: ${plans.map { listOf(it["Node Type"], it["Index Name"], it["Actual Rows"], it["Shared Hit Blocks"]) }}")
    }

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

    private val deviceKey = java.util.Base64.getEncoder().encodeToString(java.security.SecureRandom().generateSeed(32))
    private val deviceLookupKey = java.util.Base64.getEncoder().encodeToString(java.security.SecureRandom().generateSeed(32))
    private val devicePushes = ConcurrentHashMap<String, JsonNode>()
    private val devicePushThrottled = ConcurrentHashMap.newKeySet<String>()
    private val devicePushFailures = ConcurrentHashMap.newKeySet<String>()
    private val devicePushGate = java.util.concurrent.atomic.AtomicReference<Triple<String, CountDownLatch, CountDownLatch>?>()
    private val friendKey = java.security.SecureRandom().generateSeed(32)
    private val rotatedKey = java.security.SecureRandom().generateSeed(32)
    private val key = RSAKeyGenerator(2048).keyID("account-test").generate()
    private val client = HttpClient.newHttpClient()
    private val mapper = ObjectMapper()
    private val storeFixture = PurchaseStoreFixture(mapper)
    private val audioFixture = AudioHttpFixture(mapper)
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
        authServer.createContext("/jwks") { exchange ->
            val payload = JWKSet(key.toPublicJWK()).toString().encodeToByteArray()
            exchange.responseHeaders.set("Content-Type", "application/json")
            exchange.sendResponseHeaders(200, payload.size.toLong())
            exchange.responseBody.use { it.write(payload) }
        }
        authServer.createContext("/--/api/v2/push/send") { exchange ->
            val packet = exchange.requestBody.use { mapper.readTree(it.readNBytes(8192)) }
            val id = packet.path("data").path("challengeId").asText()
            devicePushes[id] = packet
            devicePushGate.get()?.takeIf { it.first == id }?.let { (_, sent, release) ->
                sent.countDown()
                check(release.await(4, TimeUnit.SECONDS))
            }
            if (devicePushThrottled.remove(id)) {
                exchange.responseHeaders.set("Retry-After", "60")
                val oversized = ByteArray(9 * 1024)
                exchange.sendResponseHeaders(429, oversized.size.toLong())
                runCatching { exchange.responseBody.use { it.write(oversized) } }
                return@createContext
            }
            val failed = devicePushFailures.remove(id)
            val payload = """{"data":{"status":"ok","id":"synthetic-ticket"}}""".encodeToByteArray()
            exchange.responseHeaders.set("Content-Type", "application/json")
            exchange.sendResponseHeaders(if (failed) 503 else 200, payload.size.toLong())
            exchange.responseBody.use { it.write(payload) }
        }
        authServer.start()
        try {
            storeFixture.start(workers)
            audioFixture.start(workers)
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
            storeFixture.close()
            audioFixture.close()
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
        val author = member()
        val source = story(author.second, memberOnly = true).first
        context.close()
        try {
            launch(withFriendKeys = false)
            body(get(source))
            error(get(source, query = "?friendLinkToken=provided"), 503, "SHARE_KEY_UNAVAILABLE")
            error(grantCall(source, UUID.randomUUID(), author.first), 503, "SHARE_KEY_UNAVAILABLE")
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

    private val notificationsPath = "/v1/me/notifications"
    private val preferencesPath = "/v1/me/notification-preferences"
    private val devicePath = "/v1/me/device-registrations"

    /** 인증과 입력 오류를 기존 빈 알림함의 정상 결과와 구별한다. */
    @Test
    fun notificationInboxEnforcesAuthenticationAndHttpBoundaries() {
        val owner = member()
        val id = UUID.randomUUID()
        error(noticeHttp(owner.first, signed = ""), 401, "AUTH_REQUIRED")
        error(noticeHttp(owner.first, signed = token(owner.first, kind = "badSession")), 401, "AUTH_INVALID")
        error(noticeHttp(authUser()), 409, "ACCOUNT_NOT_INITIALIZED")
        val empty = body(noticeHttp(owner.first))
        assertEquals(0, empty["version"].asInt())
        assertEquals(0, empty["unreadCount"].asInt())
        assertTrue(empty["notifications"].isEmpty && empty["nextCursor"].isNull)
        assertEquals(0, count("app.notification_account_state", "user_id", owner.second))
        for (query in listOf("?limit=0", "?limit=101", "?limit=1&limit=2", "?actor=$id")) {
            error(noticeHttp(owner.first, query), 400, "VALIDATION_FAILED")
        }
        for (cursor in listOf("", "null", "x".repeat(4097))) error(noticeHttp(owner.first, "?cursor=$cursor"), 400, "CURSOR_INVALID")
        error(noticeHttp(owner.first, "/bad/destination"), 400, "VALIDATION_FAILED")
        error(noticeHttp(owner.first, "/$id/destination?next=foreign"), 400, "VALIDATION_FAILED")
        error(noticeHttp(owner.first, "/$id/destination"), 404, "RESOURCE_NOT_FOUND")
        error(noticeHttp(owner.first, "/$id/read", noticeInput("synthetic")), 404, "RESOURCE_NOT_FOUND")
        for (input in listOf(noticeInput("x").replace("true", "false"), noticeInput("x").replace("true", "null"), noticeInput("x").replace("true", "\"true\""), "{}", noticeInput("x").dropLast(1) + ",\"read\":true}", noticeInput("x").dropLast(1) + ",\"userId\":\"$id\"}", noticeInput("x".repeat(2049)))) {
            error(noticeHttp(owner.first, "/$id/read", input), 400, "VALIDATION_FAILED")
        }
        error(noticeHttp(owner.first, "/$id/read", noticeInput("x".repeat(65536))), 413, "PAYLOAD_TOO_LARGE")
        error(noticeHttp(owner.first, "/$id/read", noticeInput("x"), mime = "text/plain"), 415, "UNSUPPORTED_MEDIA_TYPE")
        error(noticeHttp(owner.first, withBody = true), 400, "VALIDATION_FAILED")
    }

    /** 네 목적지 종류의 현재 공개 상태와 다섯 알림 종류 및 동률 순서를 확인한다. */
    @Test
    fun notificationInboxMasksUnavailableRowsAndChecksTypedDestinations() {
        val recipient = member()
        val writer = member()
        val other = member()
        val article = story(writer.second, title = "합성 표제").first
        val replyArticle = story(recipient.second, title = "답글이 있는 글").first
        val list = offlineList(writer.second)
        sql.update("UPDATE app.story_list SET visibility='public' WHERE id=?", list)
        val publication = UUID.randomUUID()
        val publicList = UUID.randomUUID()
        sql.update("INSERT INTO app.publication(id,name) VALUES(?,'합성 매체')", publication)
        sql.update("INSERT INTO app.story_list(id,owner_publication_id,kind,name,name_key,description,visibility) VALUES(?,?,'custom','출판물 목록','출판물 목록','','public')", publicList, publication)
        val thread = UUID.randomUUID()
        val root = UUID.randomUUID()
        val reply = UUID.randomUUID()
        sql.update("INSERT INTO app.discussion(id,target_kind,story_id) VALUES(?,'story',?)", thread, replyArticle)
        sql.update("INSERT INTO app.response(id,discussion_id,author_id,body) VALUES(?,?,?,'숨겨질 조상 원문')", root, thread, other.second)
        sql.update("INSERT INTO app.response(id,discussion_id,author_id,parent_id,body) VALUES(?,?,?,?,'비공개 미리보기 금지')", reply, thread, writer.second, root)
        val fixed = Instant.parse("2026-12-04T01:00:00Z")
        val follow = seedNotice(recipient.second, writer.second, occurred = fixed)
        val clap = seedNotice(recipient.second, writer.second, "clap", "story", story = article, occurred = fixed)
        val listStory = seedNotice(recipient.second, writer.second, "list-story", "list", list = list, listOwner = writer.second, occurred = fixed.minusSeconds(1))
        val listClap = seedNotice(recipient.second, writer.second, "clap", "list", list = publicList, listOwner = publication, ownerKind = "publication", occurred = fixed.minusSeconds(2))
        val response = seedNotice(recipient.second, writer.second, "response", "response", story = replyArticle, response = reply, occurred = fixed.minusSeconds(3))
        val mention = seedNotice(recipient.second, writer.second, "mention", "story", story = article, occurred = fixed.minusSeconds(4))
        val wrongParent = seedNotice(recipient.second, writer.second, "mention", "response", story = article, response = reply, occurred = fixed.minusSeconds(5))
        val wrongOwner = seedNotice(recipient.second, writer.second, "list-story", "list", list = publicList, listOwner = writer.second, occurred = fixed.minusSeconds(6))
        val first = body(noticeHttp(recipient.first, "?limit=2"))
        assertEquals(listOf(follow.toString(), clap.toString()).sorted(), first["notifications"].map { it["id"].asText() })
        assertEquals(8, first["unreadCount"].asInt())
        assertEquals(8, first["version"].asInt())
        val cursor = first["nextCursor"].asText()
        error(noticeHttp(other.first, "?limit=2&cursor=$cursor"), 400, "CURSOR_INVALID")
        error(noticeHttp(recipient.first, "?limit=3&cursor=$cursor"), 400, "CURSOR_INVALID")
        error(noticeHttp(recipient.first, "?limit=2&cursor=${corruptOffline(cursor)}"), 400, "CURSOR_INVALID")
        val found = body(noticeHttp(recipient.first))["notifications"].associateBy { it["id"].asText() }
        for ((id, kind) in listOf(follow to "writer", clap to "story", listStory to "list", listClap to "list", response to "response", mention to "story")) {
            val destination = body(noticeHttp(recipient.first, "/$id/destination"))
            assertEquals(kind, destination["target"]["kind"].asText())
            assertEquals(found.getValue(id.toString())["target"], destination["target"])
            assertTrue(destination["readProof"].isTextual)
        }
        assertEquals("publication", found.getValue(listClap.toString())["target"]["owner"]["kind"].asText())
        assertEquals("답글이 있는 글", found.getValue(response.toString())["subject"].asText())
        for (id in listOf(wrongParent, wrongOwner)) error(noticeHttp(recipient.first, "/$id/destination"), 404, "DESTINATION_UNAVAILABLE")
        error(noticeHttp(other.first, "/$clap/destination"), 404, "RESOURCE_NOT_FOUND")
        sql.update("UPDATE app.story_list SET visibility='private' WHERE id=?", list)
        sql.update("UPDATE app.response SET hidden=true WHERE id=?", root)
        sql.update("INSERT INTO app.block(actor_id,writer_id,active) VALUES(?,?,true)", recipient.second, writer.second)
        val second = body(noticeHttp(recipient.first, "?limit=2&cursor=$cursor"))
        assertEquals(8, second["unreadCount"].asInt())
        assertEquals(listStory.toString(), second["notifications"][0]["id"].asText())
        val latest = body(noticeHttp(recipient.first))["notifications"].associateBy { it["id"].asText() }
        for (id in listOf(clap, listStory, mention, response, wrongOwner, wrongParent)) {
            val row = latest.getValue(id.toString())
            assertEquals("unavailable", row["availability"].asText())
            assertTrue(listOf("actor", "subject", "target").all { row[it].isNull })
            error(noticeHttp(recipient.first, "/$id/destination"), 404, "DESTINATION_UNAVAILABLE")
        }
        body(noticeHttp(recipient.first, "/$follow/destination"))
        error(get(article, recipient.first), 403, "STORY_ACCESS_DENIED")
        assertEquals(0, sql.queryForObject("SELECT count(*) FROM app.notification WHERE recipient_id=? AND read_at IS NOT NULL", Int::class.java, recipient.second))
        assertEquals(0, sql.queryForObject("SELECT count(*) FROM app.command_receipt WHERE actor_id=? AND command_kind='notification.read'", Int::class.java, recipient.second))
    }

    /** 두 읽기 응답이 각각 원본 세대와 미읽음 수를 일관되게 관찰한다. */
    @Test
    fun notificationInboxKeepsOneSnapshotAndRejectsChangedOrExpiredCursor() {
        val recipient = member()
        val writer = member()
        val firstId = seedNotice(recipient.second, writer.second)
        seedNotice(recipient.second, writer.second)
        val proof = body(noticeHttp(recipient.first, "/$firstId/destination"))["readProof"].asText()
        val before = withMembershipReadPaused("SELECT inbox_version FROM app.notification_account_state", { noticeHttp(recipient.first, "?limit=1") }) {
            seedNotice(recipient.second, writer.second, occurred = Instant.parse("2025-01-01T00:00:00Z"))
        }
        val view = body(before)
        assertEquals(2, view["unreadCount"].asInt())
        assertEquals(2, view["version"].asInt())
        error(noticeHttp(recipient.first, "?limit=1&cursor=${view["nextCursor"].asText()}"), 409, "INBOX_CHANGED")
        val fresh = body(noticeHttp(recipient.first, "?limit=1"))
        val read = body(noticeHttp(recipient.first, "/$firstId/read", noticeInput(proof)))
        assertEquals(2, read["current"]["unreadCount"].asInt())
        error(noticeHttp(recipient.first, "?limit=1&cursor=${fresh["nextCursor"].asText()}"), 409, "INBOX_CHANGED")
        val clock = context.getBean(ReadingMembershipClock::class.java)
        val at = Instant.now().plusSeconds(1)
        val signed = token(recipient.first, expiresAt = at.plusSeconds(2000))
        try {
            clock.fixed.set(at)
            val initial = body(noticeHttp(recipient.first, "?limit=1", signed = signed))
            clock.fixed.set(at.plusSeconds(899))
            val continued = body(noticeHttp(recipient.first, "?limit=1&cursor=${initial["nextCursor"].asText()}", signed = signed))
            clock.fixed.set(at.plusSeconds(900))
            error(noticeHttp(recipient.first, "?limit=1&cursor=${continued["nextCursor"].asText()}", signed = signed), 409, "INBOX_CHANGED")
        } finally {
            clock.fixed.set(null)
        }
    }

    /** 후속 페이지를 읽는 동안 커서가 만료되면 진행분을 성공으로 반환하지 않는다. */
    @Test
    fun notificationInboxChecksCursorExpiryAfterSnapshotRead() {
        val recipient = member()
        val writer = member()
        repeat(3) { seedNotice(recipient.second, writer.second) }
        val clock = context.getBean(ReadingMembershipClock::class.java)
        val at = Instant.now().plusSeconds(1)
        val signed = token(recipient.first, expiresAt = at.plusSeconds(2000))
        try {
            clock.fixed.set(at)
            val initial = body(noticeHttp(recipient.first, "?limit=1", signed = signed))
            clock.fixed.set(at.plusSeconds(899))
            val response = withMembershipReadPaused("ORDER BY occurred_at DESC,id LIMIT", {
                noticeHttp(recipient.first, "?limit=1&cursor=${initial["nextCursor"].asText()}", signed = signed)
            }) {
                clock.fixed.set(at.plusSeconds(900))
            }
            error(response, 409, "INBOX_CHANGED")
            assertEquals(3, body(noticeHttp(recipient.first, signed = signed))["unreadCount"].asInt())
        } finally {
            clock.fixed.set(null)
        }
    }

    /** DB가 한 읽기를 재시도해도 계정 예산은 실제 HTTP 요청 한 번만 차감한다. */
    @Test
    fun notificationInboxInternalRetryUsesOneRequestSlot() {
        val recipient = member()
        val writer = member()
        val other = member()
        val id = seedNotice(recipient.second, writer.second)
        val digest = seedDigest(recipient.second)
        val clock = context.getBean(ReadingMembershipClock::class.java)
        val at = Instant.now().truncatedTo(ChronoUnit.MINUTES).plusSeconds(120)
        val signed = token(recipient.first, expiresAt = at.plusSeconds(240))
        val otherToken = token(other.first, expiresAt = at.plusSeconds(240))
        val jdbc = context.getBean(JdbcTemplate::class.java)
        try {
            clock.fixed.set(at)
            repeat(115) { body(noticeHttp(recipient.first, signed = signed)) }
            body(call(recipient.first, preferencesPath, signed = signed))
            body(noticeHttp(recipient.first, "/$id/destination", signed = signed))
            body(digestHttp(recipient.first, signed = signed))
            body(digestHttp(recipient.first, "/$digest", signed))
            ReadingJdbcObservation.beforeNextQuery.set(
                "SELECT count(*) FROM app.notification" to {
                    jdbc.execute("DO ${'$'}${'$'} BEGIN RAISE EXCEPTION 'synthetic read serialization conflict' USING ERRCODE='40001'; END ${'$'}${'$'}")
                },
            )
            val recovered = noticeHttp(recipient.first, signed = signed)
            assertEquals(null, ReadingJdbcObservation.beforeNextQuery.get())
            assertEquals(1, body(recovered)["unreadCount"].asInt())
            error(noticeHttp(recipient.first, "/$id/destination", signed = signed), 429, "RATE_LIMITED", "60")
            error(call(recipient.first, preferencesPath, signed = signed), 429, "RATE_LIMITED", "60")
            error(digestHttp(recipient.first, signed = signed), 429, "RATE_LIMITED", "60")
            error(digestHttp(recipient.first, "/$digest", signed), 429, "RATE_LIMITED", "60")
            body(noticeHttp(other.first, signed = otherToken))
            assertTrue(body(digestHttp(other.first, signed = otherToken))["issues"].isEmpty)
            clock.fixed.set(at.plusSeconds(60))
            body(noticeHttp(recipient.first, signed = signed))
        } finally {
            ReadingJdbcObservation.beforeNextQuery.set(null)
            clock.fixed.set(null)
        }
    }

    /** proof 발급 이후 철회는 읽음과 현재 목적지 접근에 각각 적용한다. */
    @Test
    fun notificationReadBindsProofButRecoversConfirmedCommandsAcrossSessions() {
        val recipient = member()
        val writer = member()
        val other = member()
        val article = story(writer.second).first
        val id = seedNotice(recipient.second, writer.second, "clap", "story", story = article)
        val second = seedNotice(recipient.second, writer.second)
        val proof = body(noticeHttp(recipient.first, "/$id/destination"))["readProof"].asText()
        val newSession = token(recipient.first, session = UUID.randomUUID())
        error(noticeHttp(other.first, "/$id/read", noticeInput(proof)), 404, "RESOURCE_NOT_FOUND")
        error(noticeHttp(recipient.first, "/$second/read", noticeInput(proof)), 409, "READ_PROOF_INVALID")
        error(noticeHttp(recipient.first, "/$id/read", noticeInput(corruptOffline(proof))), 409, "READ_PROOF_INVALID")
        error(noticeHttp(recipient.first, "/$id/read", noticeInput(proof), signed = newSession), 409, "READ_PROOF_INVALID")
        val input = noticeInput(proof)
        sql.update("INSERT INTO app.block(actor_id,writer_id,active) VALUES(?,?,true)", recipient.second, writer.second)
        error(noticeHttp(recipient.first, "/$id/destination"), 404, "DESTINATION_UNAVAILABLE")
        val first = body(noticeHttp(recipient.first, "/$id/read", input))
        assertFalse(first["replayed"].asBoolean())
        assertEquals(2, first["appliedVersion"].asInt())
        assertEquals(3, first["current"]["inboxVersion"].asInt())
        assertEquals(1, first["current"]["unreadCount"].asInt())
        error(noticeHttp(recipient.first, "/$id/destination"), 404, "DESTINATION_UNAVAILABLE")
        val replay = body(noticeHttp(recipient.first, "/$id/read", input, signed = newSession))
        assertTrue(replay["replayed"].asBoolean())
        assertEquals(first["current"], replay["current"])
        val op = UUID.fromString(first["operationId"].asText())
        error(noticeHttp(recipient.first, "/$id/read", noticeInput("different", op)), 409, "OPERATION_CONFLICT")
        val newCommand = body(noticeHttp(recipient.first, "/$id/read", noticeInput(proof)))
        assertFalse(newCommand["replayed"].asBoolean())
        assertEquals(first["current"], newCommand["current"])
        assertEquals(0, count("app.reading_history", "user_id", recipient.second))
        assertEquals(0, count("app.measurement_receipt", "story_id", article))
        assertEquals(0, count("app.story_day_aggregate", "story_id", article))
    }

    /** DB 잠금에 대기한 동시 읽음에서 미읽음이 한 번만 감소하는지 확인한다. */
    @Test
    fun notificationReadSerializesConcurrentCommandsAndKeepsOriginalReceipt() {
        val recipient = member()
        val writer = member()
        val id = seedNotice(recipient.second, writer.second)
        val proof = body(noticeHttp(recipient.first, "/$id/destination"))["readProof"].asText()
        val input = noticeInput(proof)
        val workers = Executors.newFixedThreadPool(3)
        val start = CountDownLatch(1)
        try {
            val requests = db.admin().use { holder ->
                holder.autoCommit = false
                val pid = lockPurchaseFixture(holder, "app.app_user", recipient.second)
                val futures = listOf(input, input, noticeInput(proof)).map { payload ->
                    workers.submit<HttpResponse<String>> {
                        check(start.await(5, TimeUnit.SECONDS))
                        noticeHttp(recipient.first, "/$id/read", payload)
                    }
                }
                start.countDown()
                try {
                    waitForSharingState("notification commands wait on the recipient row") {
                        sql.queryForObject(
                            "WITH RECURSIVE waiting(pid) AS (VALUES (?::integer) UNION SELECT a.pid FROM pg_stat_activity a JOIN waiting w ON w.pid=ANY(pg_blocking_pids(a.pid))) SELECT count(*) FROM waiting",
                            Int::class.java,
                            pid,
                        )!! >= 3
                    }
                    holder.commit()
                } finally {
                    holder.rollback()
                }
                futures
            }
            val done = requests.map { body(it.get(10, TimeUnit.SECONDS)) }
            assertEquals(1, done.count { it["replayed"].asBoolean() })
            assertTrue(done.all { it["current"] == done.first()["current"] && it["appliedVersion"].asInt() == 2 })
            assertEquals(0, done.first()["current"]["unreadCount"].asInt())
            assertEquals(2, done.first()["current"]["inboxVersion"].asInt())
            assertEquals(2, count("app.command_receipt", "target_id", id))
            val later = seedNotice(recipient.second, writer.second)
            assertEquals(1, body(noticeHttp(recipient.first))["unreadCount"].asInt())
            val retry = body(noticeHttp(recipient.first, "/$id/read", input))
            assertEquals(2, retry["appliedVersion"].asInt())
            assertEquals(3, retry["current"]["inboxVersion"].asInt())
            assertEquals(done.first()["current"]["readAt"], retry["current"]["readAt"])
            assertTrue(body(noticeHttp(recipient.first))["notifications"].any { it["id"].asText() == later.toString() && !it["read"].asBoolean() })
        } finally {
            start.countDown()
            workers.shutdownNow()
            assertTrue(workers.awaitTermination(10, TimeUnit.SECONDS))
        }
    }

    /** 커밋 실패는 세 원본을 함께 되돌리고 실제 클라이언트 단절 뒤 원 명령을 복구한다. */
    @Test
    fun notificationReadRollsBackCommitFailureAndRecoversAfterDisconnect() {
        val recipient = member()
        val writer = member()
        val id = seedNotice(recipient.second, writer.second)
        val operation = UUID.randomUUID()
        val proof = body(noticeHttp(recipient.first, "/$id/destination"))["readProof"].asText()
        val input = noticeInput(proof, operation)
        admin(
            """
            CREATE FUNCTION app.fail_notice_commit() RETURNS trigger LANGUAGE plpgsql AS ${'$'}${'$'}
            BEGIN IF NEW.operation_id='$operation' THEN RAISE EXCEPTION 'synthetic commit fault' USING ERRCODE='XX000'; END IF; RETURN NEW; END;
            ${'$'}${'$'};
            CREATE CONSTRAINT TRIGGER fail_notice_commit AFTER INSERT ON app.command_receipt DEFERRABLE INITIALLY DEFERRED
            FOR EACH ROW EXECUTE FUNCTION app.fail_notice_commit();
            """.trimIndent(),
        )
        try {
            error(noticeHttp(recipient.first, "/$id/read", input), 503, "WRITE_RETRY_REQUIRED")
            assertEquals(0, count("app.command_receipt", "operation_id", operation))
            val restored = body(noticeHttp(recipient.first))
            assertEquals(1, restored["version"].asInt())
            assertEquals(1, restored["unreadCount"].asInt())
            assertTrue(restored["notifications"].first()["readAt"].isNull)
        } finally {
            admin("DROP TRIGGER fail_notice_commit ON app.command_receipt; DROP FUNCTION app.fail_notice_commit()")
        }
        val payload = input.encodeToByteArray()
        db.admin().use { holder ->
            holder.autoCommit = false
            try {
                val pid = lockPurchaseFixture(holder, "app.app_user", recipient.second)
                java.net.Socket().use { socket ->
                    socket.connect(InetSocketAddress("127.0.0.1", port), 2000)
                    socket.setSoLinger(true, 0)
                    val head = "PUT $notificationsPath/$id/read HTTP/1.1\r\nHost: 127.0.0.1:$port\r\nAuthorization: Bearer ${token(recipient.first)}\r\n" +
                        "Content-Type: application/json\r\nContent-Length: ${payload.size}\r\nConnection: close\r\n\r\n"
                    socket.getOutputStream().apply {
                        write(head.toByteArray(Charsets.US_ASCII))
                        write(payload)
                        flush()
                    }
                    waitForSharingState("disconnected notification request reached the recipient lock") {
                        sql.queryForObject("SELECT EXISTS(SELECT 1 FROM pg_stat_activity WHERE ?=ANY(pg_blocking_pids(pid)))", Boolean::class.java, pid) == true
                    }
                }
                holder.commit()
            } finally {
                holder.rollback()
            }
        }
        waitForSharingState("read receipt committed after socket disconnect") { count("app.command_receipt", "operation_id", operation) == 1 }
        val recovered = body(noticeHttp(recipient.first, "/$id/read", input))
        assertTrue(recovered["replayed"].asBoolean())
        assertEquals(2, recovered["current"]["inboxVersion"].asInt())
        assertEquals(0, recovered["current"]["unreadCount"].asInt())
    }

    /** 회전한 키와 예전 검증 키를 분리하고 보호된 상태 버전 상한을 확인한다. */
    @Test
    fun notificationReadRotatesVerificationKeysAndPreservesVersionLimit() {
        val recipient = member()
        val writer = member()
        val readId = seedNotice(recipient.second, writer.second)
        val pending = seedNotice(recipient.second, writer.second)
        val key = Base64.getEncoder().encodeToString(java.security.SecureRandom().generateSeed(32))
        val next = Base64.getEncoder().encodeToString(java.security.SecureRandom().generateSeed(32))
        val prefix = "app.notification-read-proof"
        val nextSettings = mapOf("$prefix.key-id" to "second", "$prefix.signing-key" to next)
        context.close()
        try {
            launch(voiceProperties = mapOf("$prefix.key-id" to "first", "$prefix.signing-key" to key))
            val prior = body(noticeHttp(recipient.first, "/$readId/destination"))["readProof"].asText()
            val priorPending = body(noticeHttp(recipient.first, "/$pending/destination"))["readProof"].asText()
            val original = noticeInput(prior)
            context.close()
            launch(voiceProperties = nextSettings + ("$prefix.previous-keys.first" to key))
            val approved = body(noticeHttp(recipient.first, "/$readId/read", original))
            assertTrue(body(noticeHttp(recipient.first, "/$pending/destination"))["readProof"].asText().startsWith("second."))
            context.close()
            launch(voiceProperties = nextSettings)
            error(noticeHttp(recipient.first, "/$pending/read", noticeInput(priorPending)), 409, "READ_PROOF_INVALID")
            assertEquals(approved["current"], body(noticeHttp(recipient.first, "/$readId/read", original))["current"])
            val valid = body(noticeHttp(recipient.first, "/$pending/destination"))["readProof"].asText()
            sql.update("UPDATE app.notification_account_state SET inbox_version=9007199254740991 WHERE user_id=?", recipient.second)
            error(noticeHttp(recipient.first, "/$pending/read", noticeInput(valid)), 409, "VERSION_EXHAUSTED")
            assertEquals(1, body(noticeHttp(recipient.first))["unreadCount"].asInt())
            assertEquals(0, count("app.command_receipt", "target_id", pending))
        } finally {
            context.close()
            launch()
        }
    }

    /** 최대 페이지가 행 수에 비례하는 SQL을 만들지 않으며 조회 장애를 노출하지 않는다. */
    @Test
    fun notificationInboxMeasuresBoundedQueriesAndReportsDatabaseFailure() {
        val recipient = member()
        val writer = member()
        val otherWriter = member()
        val article = story(writer.second).first
        val replyThread = UUID.randomUUID()
        val reply = UUID.randomUUID()
        val list = offlineList(writer.second)
        sql.update("UPDATE app.story_list SET visibility='public' WHERE id=?", list)
        sql.update("INSERT INTO app.discussion(id,target_kind,story_id) VALUES(?,'story',?)", replyThread, article)
        sql.update("INSERT INTO app.response(id,discussion_id,author_id,body) VALUES(?,?,?,'본문 미조회')", reply, replyThread, otherWriter.second)
        val start = Instant.parse("2026-12-04T01:00:00Z")
        repeat(101) { i ->
            val occurred = start.plusSeconds(i.toLong())
            when (i % 3) {
                0 -> seedNotice(recipient.second, writer.second, "clap", "story", story = article, occurred = occurred)
                1 -> seedNotice(recipient.second, writer.second, "list-story", "list", list = list, listOwner = writer.second, occurred = occurred)
                else -> seedNotice(recipient.second, otherWriter.second, "response", "response", story = article, response = reply, occurred = occurred)
            }
        }
        val before = ReadingJdbcObservation.queries.get()
        body(noticeHttp(recipient.first, "?limit=3"))
        val small = ReadingJdbcObservation.queries.get() - before
        val statements = java.util.concurrent.ConcurrentHashMap<String, Pair<String, Array<*>>>()
        ReadingJdbcObservation.afterSuccessfulQuery.set { statement, args ->
            if (statement.contains("FROM app.notification WHERE recipient_id=") || statement.startsWith("WITH RECURSIVE displayed") || statement.contains("FROM app.story s LEFT JOIN app.published_revision r")) {
                statements[statement] = statement to (args.last() as Array<*>)
            }
        }
        val initial = ReadingJdbcObservation.queries.get()
        val maximum = try {
            noticeHttp(recipient.first, "?limit=100")
        } finally {
            ReadingJdbcObservation.afterSuccessfulQuery.set(null)
        }
        val measured = ReadingJdbcObservation.queries.get() - initial
        val page = body(maximum)
        assertEquals(100, page["notifications"].size())
        assertEquals(101, page["unreadCount"].asInt())
        assertEquals(small, measured)
        assertTrue(measured <= 10)
        val tail = body(noticeHttp(recipient.first, "?limit=100&cursor=${page["nextCursor"].asText()}"))
        assertEquals(1, tail["notifications"].size())
        assertTrue(tail["nextCursor"].isNull)
        println("Notification inbox JDBC small=$small maximum=$measured bytes=${maximum.body().toByteArray().size} candidates=101")
        assertEquals(4, statements.size)
        val projection = statements.keys.single { it.contains("FROM app.story s LEFT JOIN app.published_revision r") }
        assertFalse(projection.contains("r.presentation") || projection.contains("r.payload"), "The notification story lookup should not read card images or presentation")
        for ((statement, captured) in statements.toSortedMap()) {
            val label = when {
                statement == projection -> "story"
                statement.startsWith("WITH RECURSIVE") -> "response"
                statement.contains("count(*)") -> "unread"
                else -> "page"
            }
            val plan = membershipPlan(captured, readOnly = true)
            assertTrue(plan.toString().contains("Actual Rows"))
            println("Notification $label plan $plan")
        }
        admin("REVOKE SELECT ON app.block FROM foundation_runtime")
        try {
            error(noticeHttp(recipient.first), 503, "READ_UNAVAILABLE")
        } finally {
            admin("GRANT SELECT ON app.block TO foundation_runtime")
        }
    }

    /** 합성 업무 사건과 알림을 함께 저장해 존재하는 DB 제약을 통과한다. */
    private fun seedNotice(recipient: UUID, actor: UUID, kind: String = "follow", targetKind: String = "writer", story: UUID? = null, list: UUID? = null, listOwner: UUID? = null, ownerKind: String = "writer", response: UUID? = null, occurred: Instant = Instant.parse("2026-12-04T01:00:00Z")): UUID {
        val id = UUID.randomUUID()
        val event = UUID.randomUUID()
        val task = UUID.randomUUID()
        db.runtime.connection.use { c ->
            c.autoCommit = false
            val time = java.sql.Timestamp.from(occurred)
            c.prepareStatement("INSERT INTO app.outbox_event(id,producer,event_id,consumer,scope_id,source_id,source_version,occurred_at,payload_hash,state,next_attempt_at,completed_at) VALUES(?,'community',?,'notification.create',?,?,1,?,decode(repeat('00',32),'hex'),'done',NULL,?)").use { p ->
                listOf(task, event, recipient, id, time, time).forEachIndexed { i, value -> p.setObject(i + 1, value) }
                check(p.executeUpdate() == 1)
            }
            c.prepareStatement("INSERT INTO app.notification(id,recipient_id,actor_id,event_id,source_task_id,kind,target_kind,writer_id,story_id,list_id,list_owner_id,list_owner_kind,response_id,occurred_at) VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?)").use { p ->
                listOf(id, recipient, actor, event, task, kind, targetKind, actor.takeIf { targetKind == "writer" }, story, list, listOwner, ownerKind.takeIf { list != null }, response, time).forEachIndexed { i, value -> p.setObject(i + 1, value) }
                check(p.executeUpdate() == 1)
            }
            c.prepareStatement("INSERT INTO app.notification_account_state(user_id) VALUES(?) ON CONFLICT(user_id) DO UPDATE SET inbox_version=app.notification_account_state.inbox_version+1,updated_at=CURRENT_TIMESTAMP").use { p ->
                p.setObject(1, recipient)
                check(p.executeUpdate() == 1)
            }
            c.commit()
        }
        return id
    }

    /** 시험 명령을 증거 원문을 출력하지 않는 JSON 요청으로 만든다. */
    private fun noticeInput(proof: String, operation: UUID = UUID.randomUUID()): String = mapper.writeValueAsString(mapOf("operationId" to operation, "read" to true, "readProof" to proof))

    /** 루프백 HTTP를 호출하고 OpenAPI 표본에서 현재 proof와 cursor를 제거한다. */
    private fun noticeHttp(subject: UUID, suffix: String = "", input: String? = null, signed: String = token(subject), withBody: Boolean = false, mime: String = "application/json"): HttpResponse<String> {
        val request = HttpRequest.newBuilder(URI("http://127.0.0.1:$port$notificationsPath$suffix")).timeout(java.time.Duration.ofSeconds(15))
        if (signed.isNotEmpty()) request.header("Authorization", "Bearer $signed")
        val method = if (input == null) "GET" else "PUT"
        val payload = input ?: "{}".takeIf { withBody }
        if (payload == null) request.GET() else request.header("Content-Type", mime).method(method, HttpRequest.BodyPublishers.ofString(payload))
        val response = client.send(request.build(), HttpResponse.BodyHandlers.ofString())
        val addressed = when {
            method == "PUT" -> "$notificationsPath/{notificationId}/read"
            suffix.substringBefore('?').endsWith("/destination") -> "$notificationsPath/{notificationId}/destination"
            else -> notificationsPath
        }
        val envelope = mapper.readTree(response.body()) as ObjectNode
        if (envelope.has("readProof")) envelope.put("readProof", "synthetic-redacted")
        if (envelope.path("nextCursor").isTextual) envelope.put("nextCursor", "synthetic-redacted")
        val bodySample = input?.takeIf { response.statusCode() == 200 }?.let { (mapper.readTree(it) as ObjectNode).put("readProof", "synthetic-redacted") }
        observations.add(mapOf("path" to addressed, "method" to method.lowercase(), "status" to response.statusCode(), "request" to bodySample, "response" to envelope))
        return response
    }

    /** 저장하지 않은 열일곱 필드는 정확한 타입과 가상 버전을 반환한다. */
    @Test
    fun notificationPreferencesReadsDefaultsWithoutMaterializingRows() {
        val account = member()
        val other = member()
        val original = body(call(account.first, preferencesPath))
        val toggles = listOf("digestPush", "topStory", "editors", "featured", "applause", "saves", "emailEnabled", "emailDigest", "emailWriters", "emailSocial")
        val activities = listOf("writers", "claps", "highlights", "responses", "mentions")
        val frequencies = listOf("digestFrequency", "emailFrequency")
        val keys = (toggles + activities + frequencies).toSet()
        assertEquals(setOf("userId", "preferences", "fieldVersions"), original.fieldNames().asSequence().toSet())
        assertEquals(account.second.toString(), original["userId"].asText())
        assertEquals(keys, original["preferences"].fieldNames().asSequence().toSet())
        assertEquals(keys, original["fieldVersions"].fieldNames().asSequence().toSet())
        toggles.forEach { assertEquals(mapper.valueToTree<JsonNode>(true), original["preferences"][it]) }
        activities.forEach { assertEquals("tailored", original["preferences"][it].textValue()) }
        frequencies.forEach { assertEquals("daily", original["preferences"][it].textValue()) }
        keys.forEach { assertEquals(0, original["fieldVersions"][it].intValue()) }
        assertEquals(0, count("app.notification_preference", "user_id", account.second))
        assertEquals(0, count("app.command_receipt", "actor_id", account.second))
        assertEquals(0, count("app.notification_account_state", "user_id", account.second))
        val command = preferenceInput("all")
        body(call(account.first, "$preferencesPath/writers", command))
        val mixed = original.deepCopy<ObjectNode>()
        (mixed["preferences"] as ObjectNode).put("writers", "all")
        (mixed["fieldVersions"] as ObjectNode).put("writers", 1)
        assertEquals(mixed, body(call(account.first, preferencesPath)))
        (mixed["preferences"] as ObjectNode).put("writers", "tailored")
        (mixed["fieldVersions"] as ObjectNode).put("writers", 0)
        mixed.put("userId", other.second.toString())
        assertEquals(mixed, body(call(other.first, preferencesPath)))
        val otherWrite = body(call(other.first, "$preferencesPath/writers", command))
        assertFalse(otherWrite["replayed"].asBoolean())
        assertEquals(other.second.toString(), otherWrite["current"]["userId"].asText())
        assertEquals(1, count("app.notification_preference", "user_id", other.second))
    }

    /** 인증·본문·쿼리·허용 필드와 키별 JSON 형식 오류를 공개 입력 경계에서 거절한다. */
    @Test
    fun notificationPreferencesRejectsInvalidIdentityAndFieldInput() {
        val account = member()
        val operation = UUID.randomUUID()
        val endpoint = "$preferencesPath/topStory"
        val valid = preferenceInput(false, operation)
        error(call(account.first, preferencesPath, signed = ""), 401, "AUTH_REQUIRED")
        error(call(account.first, endpoint, valid, signed = "invalid"), 401, "AUTH_INVALID")
        error(call(authUser(), preferencesPath), 409, "ACCOUNT_NOT_INITIALIZED")
        error(call(authUser(), endpoint, valid), 409, "ACCOUNT_NOT_INITIALIZED")
        error(call(account.first, "$preferencesPath?userId=${UUID.randomUUID()}"), 400, "VALIDATION_FAILED")
        error(call(account.first, "$endpoint?field=x&field=y", valid), 400, "VALIDATION_FAILED")
        error(call(account.first, "$preferencesPath/TopStory", valid), 400, "VALIDATION_FAILED")
        val getWithBody = HttpRequest.newBuilder(URI("http://127.0.0.1:$port$preferencesPath"))
            .header("Authorization", "Bearer ${token(account.first)}").header("Content-Type", "application/json")
            .method("GET", HttpRequest.BodyPublishers.ofString("{}")).build()
        error(client.send(getWithBody, HttpResponse.BodyHandlers.ofString()), 400, "VALIDATION_FAILED")
        for ((key, value) in listOf("writers" to true, "digestFrequency" to "all", "mentions" to "weekly", "topStory" to "true", "saves" to 1, "emailSocial" to null, "claps" to listOf("all"))) {
            val response = call(account.first, "$preferencesPath/$key", preferenceInput(value))
            error(response, 400, "VALIDATION_FAILED")
            assertEquals("/value", mapper.readTree(response.body())["fieldErrors"].single()["path"].asText())
        }
        val invalid = listOf(
            """{"operationId":"$operation","value":false}""",
            """{"operationId":"$operation","expectedFieldVersion":0}""",
            """{"expectedFieldVersion":0,"value":false}""",
            """{"operationId":null,"expectedFieldVersion":0,"value":false}""",
            """{"operationId":"$operation","expectedFieldVersion":null,"value":false}""",
            valid.replace(operation.toString(), "00000000-0000-0000-8000-000000000000"),
            valid.replace("\"expectedFieldVersion\":0", "\"expectedFieldVersion\":-1"),
            valid.replace("\"expectedFieldVersion\":0", "\"expectedFieldVersion\":0.0"),
            valid.replace("\"expectedFieldVersion\":0", "\"expectedFieldVersion\":\"0\""),
            valid.replace("\"expectedFieldVersion\":0", "\"expectedFieldVersion\":9007199254740992"),
            valid.dropLast(1) + ""","value":true}""",
            valid.dropLast(1) + ""","userId":"${account.second}"}""",
            valid + "{}",
        )
        invalid.forEach { error(call(account.first, endpoint, it), 400, "VALIDATION_FAILED") }
        error(call(account.first, endpoint, valid + " ".repeat(64 * 1024 - valid.length + 1)), 413, "PAYLOAD_TOO_LARGE")
        val wrongType = HttpRequest.newBuilder(URI("http://127.0.0.1:$port$endpoint"))
            .header("Authorization", "Bearer ${token(account.first)}").header("Content-Type", "text/plain")
            .PUT(HttpRequest.BodyPublishers.ofString(valid)).build()
        error(client.send(wrongType, HttpResponse.BodyHandlers.ofString()), 415, "UNSUPPORTED_MEDIA_TYPE")
        assertEquals(0, count("app.notification_preference", "user_id", account.second))
        assertEquals(0, count("app.command_receipt", "actor_id", account.second))
    }

    /** 다른 필드·작가 Follow·개별 이메일을 보존하고 과거 명령은 현재 값과 함께 복구한다. */
    @Test
    fun notificationPreferencesKeepsIndependentFieldsAndRecoversOriginalCommand() {
        val account = member()
        val writer = member()
        body(call(account.first, "/v1/me/follows/writer/${writer.second}", """{"operationId":"${UUID.randomUUID()}","expectedVersion":0,"following":true}"""))
        body(call(account.first, "/v1/me/writer-email-subscriptions/${writer.second}", """{"operationId":"${UUID.randomUUID()}","expectedRelationshipVersion":1,"enabled":true}"""))
        val followSql = "SELECT active,writer_email_enabled,version,updated_at FROM app.follow WHERE actor_id=? AND writer_id=?"
        val follow = sql.queryForMap(followSql, account.second, writer.second)
        assertEquals(true, follow["active"])
        assertEquals(true, follow["writer_email_enabled"])
        val operation = UUID.randomUUID()
        val first = preferenceInput(false, operation)
        val approved = body(call(account.first, "$preferencesPath/emailEnabled", first))
        assertEquals(1, approved["appliedVersion"].intValue())
        assertFalse(approved["replayed"].asBoolean())
        assertFalse(approved["current"]["value"].booleanValue())
        body(call(account.first, "$preferencesPath/emailDigest", preferenceInput(false)))
        body(call(account.first, "$preferencesPath/digestFrequency", preferenceInput("weekly")))
        body(call(account.first, "$preferencesPath/emailFrequency", preferenceInput("off")))
        val disabled = body(call(account.first, preferencesPath))
        assertFalse(disabled["preferences"]["emailEnabled"].booleanValue())
        assertFalse(disabled["preferences"]["emailDigest"].booleanValue())
        assertTrue(disabled["preferences"]["emailWriters"].booleanValue())
        assertEquals("weekly", disabled["preferences"]["digestFrequency"].textValue())
        assertEquals("off", disabled["preferences"]["emailFrequency"].textValue())
        for (key in listOf("emailEnabled", "emailDigest", "digestFrequency", "emailFrequency")) assertEquals(1, disabled["fieldVersions"][key].intValue())
        assertEquals(0, disabled["fieldVersions"]["emailWriters"].intValue())
        error(call(account.first, "$preferencesPath/emailEnabled", preferenceInput(true)), 409, "VERSION_CONFLICT")
        body(call(account.first, "$preferencesPath/emailEnabled", preferenceInput(true, expected = 1)))
        val replay = body(call(account.first, "$preferencesPath/emailEnabled", first))
        assertEquals(operation.toString(), replay["operationId"].textValue())
        assertTrue(replay["replayed"].booleanValue())
        assertEquals(1, replay["appliedVersion"].intValue())
        assertEquals(2, replay["current"]["version"].intValue())
        assertTrue(replay["current"]["value"].booleanValue())
        error(call(account.first, "$preferencesPath/topStory", first), 409, "OPERATION_CONFLICT")
        error(call(account.first, "$preferencesPath/emailEnabled", preferenceInput(true, operation)), 409, "OPERATION_CONFLICT")
        error(call(account.first, "$preferencesPath/emailEnabled", preferenceInput(false, operation, 2)), 409, "OPERATION_CONFLICT")
        val receipt = sql.queryForMap("SELECT command_kind,target_id,result_id,result_kind,applied_version,octet_length(request_fingerprint) AS bytes FROM app.command_receipt WHERE actor_id=? AND operation_id=?", account.second, operation)
        assertEquals(mapOf("command_kind" to "notification.preference.set", "target_id" to account.second, "result_id" to account.second, "result_kind" to "preference", "applied_version" to 1L, "bytes" to 32), receipt)
        assertEquals(5, sql.queryForObject("SELECT count(*) FROM app.command_receipt WHERE actor_id=? AND command_kind='notification.preference.set'", Int::class.java, account.second))
        assertEquals(0, count("app.notification_account_state", "user_id", account.second))
        assertEquals(follow, sql.queryForMap(followSql, account.second, writer.second))
        assertEquals(disabled["preferences"]["emailDigest"], body(call(account.first, preferencesPath))["preferences"]["emailDigest"])
    }

    /** 가상 버전 0의 같은 필드 경쟁과 다른 필드 명령이 모두 DB 잠금을 거치는지 확인한다. */
    @Test
    fun notificationPreferencesSerializesFirstWriteAtDatabaseLock() {
        val account = member()
        val first = preferenceInput(false)
        val second = preferenceInput(true)
        val independent = preferenceInput("weekly")
        val inputs = listOf("topStory" to first, "topStory" to first, "topStory" to second, "emailFrequency" to independent)
        val workers = Executors.newFixedThreadPool(inputs.size)
        val start = CountDownLatch(1)
        try {
            val futures = db.admin().use { holder ->
                holder.autoCommit = false
                try {
                    val pid = lockPurchaseFixture(holder, "app.app_user", account.second)
                    val requests = inputs.map { (key, input) ->
                        workers.submit<HttpResponse<String>> {
                            check(start.await(5, TimeUnit.SECONDS))
                            call(account.first, "$preferencesPath/$key", input)
                        }
                    }
                    start.countDown()
                    waitForSharingState("preference writes reach the AppUser lock") {
                        sql.queryForObject(
                            "WITH RECURSIVE waiting(pid) AS (VALUES (?::integer) UNION SELECT a.pid FROM pg_stat_activity a JOIN waiting w ON w.pid=ANY(pg_blocking_pids(a.pid))) SELECT count(*) FROM waiting",
                            Int::class.java,
                            pid,
                        )!! == inputs.size + 1
                    }
                    holder.commit()
                    requests
                } finally {
                    holder.rollback()
                }
            }
            val results = futures.map { it.get(10, TimeUnit.SECONDS) }
            assertEquals(200, results.last().statusCode())
            val writes = results.take(3).filter { it.statusCode() == 200 }.map(::body)
            assertEquals(1, writes.count { !it["replayed"].asBoolean() })
            assertTrue(writes.all { it["appliedVersion"].intValue() == 1 && it["current"] == writes.first()["current"] })
            results.take(3).filter { it.statusCode() != 200 }.forEach { error(it, 409, "VERSION_CONFLICT") }
            val observed = body(call(account.first, preferencesPath))
            assertEquals(writes.first()["current"]["value"], observed["preferences"]["topStory"])
            assertEquals(1, observed["fieldVersions"]["topStory"].intValue())
            assertEquals(1, observed["fieldVersions"]["emailFrequency"].intValue())
            assertEquals(2, count("app.notification_preference", "user_id", account.second))
            assertEquals(2, count("app.command_receipt", "actor_id", account.second))
        } finally {
            start.countDown()
            workers.shutdownNow()
            assertTrue(workers.awaitTermination(10, TimeUnit.SECONDS))
        }
    }

    /** 필드 삽입 후 receipt 커밋 실패를 롤백하고 TCP 단절 뒤 동일 명령을 복구한다. */
    @Test
    fun notificationPreferencesRollsBackAndRecoversAfterLostResponse() {
        val account = member()
        val operation = UUID.randomUUID()
        val input = preferenceInput(false, operation)
        val endpoint = "$preferencesPath/digestPush"
        admin(
            """
            CREATE FUNCTION app.fail_preference_commit() RETURNS trigger LANGUAGE plpgsql AS ${'$'}${'$'}
            BEGIN IF NEW.operation_id='$operation' THEN RAISE EXCEPTION 'synthetic commit fault' USING ERRCODE='XX000'; END IF; RETURN NEW; END;
            ${'$'}${'$'};
            CREATE CONSTRAINT TRIGGER fail_preference_commit AFTER INSERT ON app.command_receipt DEFERRABLE INITIALLY DEFERRED
            FOR EACH ROW EXECUTE FUNCTION app.fail_preference_commit();
            """.trimIndent(),
        )
        try {
            val failed = call(account.first, endpoint, input)
            error(failed, 503, "WRITE_RETRY_REQUIRED")
            assertEquals("sameOperation", mapper.readTree(failed.body())["retry"].asText())
            assertFalse(failed.body().contains("synthetic commit fault"))
            assertEquals(0, count("app.command_receipt", "operation_id", operation))
            assertEquals(0, count("app.notification_preference", "user_id", account.second))
            assertTrue(body(call(account.first, preferencesPath))["preferences"]["digestPush"].booleanValue())
        } finally {
            admin("DROP TRIGGER fail_preference_commit ON app.command_receipt; DROP FUNCTION app.fail_preference_commit()")
        }
        val payload = input.encodeToByteArray()
        db.admin().use { holder ->
            holder.autoCommit = false
            try {
                val pid = lockPurchaseFixture(holder, "app.app_user", account.second)
                java.net.Socket().use { socket ->
                    socket.connect(InetSocketAddress("127.0.0.1", port), 2000)
                    socket.setSoLinger(true, 0)
                    val head = "PUT $endpoint HTTP/1.1\r\nHost: 127.0.0.1:$port\r\nAuthorization: Bearer ${token(account.first)}\r\n" +
                        "Content-Type: application/json\r\nContent-Length: ${payload.size}\r\nConnection: close\r\n\r\n"
                    socket.getOutputStream().apply {
                        write(head.toByteArray(Charsets.US_ASCII))
                        write(payload)
                        flush()
                    }
                    awaitPurchaseBlock(pid)
                }
                holder.commit()
            } finally {
                holder.rollback()
            }
        }
        waitForSharingState("preference receipt committed after socket disconnect") { count("app.command_receipt", "operation_id", operation) == 1 }
        val recovered = body(call(account.first, endpoint, input))
        assertTrue(recovered["replayed"].booleanValue())
        assertEquals(1, recovered["appliedVersion"].intValue())
        assertEquals(1, recovered["current"]["version"].intValue())
        assertFalse(recovered["current"]["value"].booleanValue())
        assertEquals(1, count("app.notification_preference", "user_id", account.second))
    }

    /** 한 읽기 스냅샷의 값과 버전을 보존하고 DB 실패와 저장 버전 상한을 구분한다. */
    @Test
    fun notificationPreferencesReadsConsistentPairsAndFailsClosed() {
        val account = member()
        val initial = preferenceInput(true)
        val endpoint = "$preferencesPath/editors"
        assertEquals(1, body(call(account.first, endpoint, initial))["appliedVersion"].intValue())
        val snapshot = withMembershipReadPaused("SELECT id, account_kind FROM app.app_user WHERE auth_subject=", { call(account.first, preferencesPath) }) {
            body(call(account.first, endpoint, preferenceInput(false, expected = 1)))
        }
        val previous = body(snapshot)
        assertTrue(previous["preferences"]["editors"].booleanValue())
        assertEquals(1, previous["fieldVersions"]["editors"].intValue())
        val current = body(call(account.first, preferencesPath))
        assertFalse(current["preferences"]["editors"].booleanValue())
        assertEquals(2, current["fieldVersions"]["editors"].intValue())
        admin("REVOKE SELECT ON app.notification_preference FROM foundation_runtime")
        try {
            val failure = call(account.first, preferencesPath)
            error(failure, 503, "READ_UNAVAILABLE")
            assertEquals("later", mapper.readTree(failure.body())["retry"].asText())
            assertFalse(failure.body().contains("notification_preference"))
            error(call(account.first, endpoint, preferenceInput(true, expected = 2)), 503, "WRITE_RETRY_REQUIRED")
        } finally {
            admin("GRANT SELECT ON app.notification_preference TO foundation_runtime")
        }
        assertEquals(current, body(call(account.first, preferencesPath)))
        sql.update("UPDATE app.notification_preference SET version=9007199254740991 WHERE user_id=? AND preference_key='editors'", account.second)
        val overflow = call(account.first, endpoint, preferenceInput(true, expected = 9007199254740991))
        error(overflow, 409, "VERSION_EXHAUSTED")
        val replay = body(call(account.first, endpoint, initial))
        assertEquals(1, replay["appliedVersion"].intValue())
        assertEquals(9007199254740991, replay["current"]["version"].longValue())
        assertFalse(replay["current"]["value"].booleanValue())
        assertEquals(2, count("app.command_receipt", "actor_id", account.second))
    }

    /** 읽음과 선호 변경이 같은 쓰기 예산을 쓰되 같은 ID의 명령 종류는 각각 복구한다. */
    @Test
    fun notificationPreferencesSharesAccountWriteBudgetWithInbox() {
        val account = member()
        val writer = member()
        val other = member()
        val id = seedNotice(account.second, writer.second)
        val clock = context.getBean(ReadingMembershipClock::class.java)
        val at = Instant.now().truncatedTo(ChronoUnit.MINUTES).plusSeconds(120)
        val signed = token(account.first, expiresAt = at.plusSeconds(240))
        val operation = UUID.randomUUID()
        val input = preferenceInput(false, operation)
        val path = "$preferencesPath/editors"
        try {
            clock.fixed.set(at)
            val proof = body(noticeHttp(account.first, "/$id/destination", signed = signed))["readProof"].asText()
            val readInput = noticeInput(proof, operation)
            body(noticeHttp(account.first, "/$id/read", readInput, signed = signed))
            assertFalse(body(call(account.first, path, input, signed = signed))["replayed"].asBoolean())
            repeat(58) { assertTrue(body(call(account.first, path, input, signed = signed))["replayed"].asBoolean()) }
            error(noticeHttp(account.first, "/$id/read", readInput, signed = signed), 429, "RATE_LIMITED", "60")
            error(call(account.first, path, input, signed = signed), 429, "RATE_LIMITED", "60")
            body(call(other.first, path, input))
            clock.fixed.set(at.plusSeconds(60))
            assertTrue(body(call(account.first, path, input, signed = signed))["replayed"].asBoolean())
            assertEquals(2, count("app.command_receipt", "actor_id", account.second))
        } finally {
            clock.fixed.set(null)
        }
    }

    /** DB 시계가 뒤로 가도 필드와 명령의 처리 시각은 이전 시각을 하한으로 공유한다. */
    @Test
    fun notificationPreferencesPreservesStoredTimeFloor() {
        val account = member()
        val field = "topStory"
        val endpoint = "$preferencesPath/$field"
        body(call(account.first, endpoint, preferenceInput(false)))
        val stored = java.sql.Timestamp.from(Instant.parse("2099-04-03T02:01:00.789Z"))
        sql.update("UPDATE app.notification_preference SET updated_at=? WHERE user_id=? AND preference_key=?", stored, account.second, field)
        val operation = UUID.randomUUID()
        val accepted = body(call(account.first, endpoint, preferenceInput(true, operation, 1)))
        assertEquals(2L, accepted["appliedVersion"].longValue())
        val times = sql.queryForMap(
            "SELECT p.updated_at,r.completed_at FROM app.notification_preference p JOIN app.command_receipt r ON r.actor_id=p.user_id WHERE p.user_id=? AND p.preference_key=? AND r.operation_id=?",
            account.second,
            field,
            operation,
        )
        assertEquals(mapOf("updated_at" to stored, "completed_at" to stored), times)
    }

    /** 정렬된 JSON으로 계산한 지문을 저장하고 값 정규화가 같은 요청은 복구한다. */
    @Test
    fun notificationPreferencesUsesCanonicalCommandFingerprint() {
        val account = member()
        val operation = UUID.randomUUID()
        val endpoint = "$preferencesPath/emailFrequency"
        val input = """{"value":"weekly","expectedFieldVersion":0,"operationId":"${operation.toString().uppercase(java.util.Locale.ROOT)}"}"""
        val accepted = body(call(account.first, endpoint, input))
        assertFalse(accepted["replayed"].booleanValue())
        val canonical = """{"commandKind":"notification.preference.set","expectedFieldVersion":0,"field":"emailFrequency","targetId":"${account.second}","value":"weekly"}"""
        val expected = java.security.MessageDigest.getInstance("SHA-256").digest(canonical.encodeToByteArray())
        val actual = sql.queryForObject(
            "SELECT request_fingerprint FROM app.command_receipt WHERE actor_id=? AND command_kind='notification.preference.set' AND operation_id=?",
            ByteArray::class.java,
            account.second,
            operation,
        )
        assertTrue(expected.contentEquals(actual))
        assertTrue(body(call(account.first, endpoint, preferenceInput("weekly", operation)))["replayed"].booleanValue())
    }

    /** 새 쓰기가 계정과 필드를 잠가도 확정 명령은 최신 커밋값과 함께 복구한다. */
    @Test
    fun notificationPreferencesReplaysWithoutTakingWriteLocks() {
        val account = member()
        val operation = UUID.randomUUID()
        val endpoint = "$preferencesPath/digestPush"
        val input = preferenceInput(false, operation)
        body(call(account.first, endpoint, input))
        body(call(account.first, endpoint, preferenceInput(true, expected = 1)))
        db.admin().use { holder ->
            holder.autoCommit = false
            try {
                lockPurchaseFixture(holder, "app.app_user", account.second)
                holder.prepareStatement("SELECT version FROM app.notification_preference WHERE user_id=? AND preference_key='digestPush' FOR NO KEY UPDATE").use { lock ->
                    lock.setObject(1, account.second)
                    lock.executeQuery().use { assertTrue(it.next()) }
                }
                val replay = body(call(account.first, endpoint, input))
                assertTrue(replay["replayed"].booleanValue())
                assertEquals(1L, replay["appliedVersion"].longValue())
                assertEquals(2L, replay["current"]["version"].longValue())
                assertTrue(replay["current"]["value"].booleanValue())
                error(call(account.first, endpoint, preferenceInput(true, operation)), 409, "OPERATION_CONFLICT")
            } finally {
                holder.rollback()
            }
        }
        assertEquals(2, count("app.command_receipt", "actor_id", account.second))
        assertEquals(1, count("app.notification_preference", "user_id", account.second))
    }

    /** 기본값·전체 저장값·접수·복구의 실제 HTTP/JDBC 비용과 기존 복합 키 사용을 기록한다. */
    @Test
    fun notificationPreferencesMeasuresBoundedSqlAndPlans() {
        val account = member()
        val path = "$preferencesPath/saves"
        val observed = java.util.concurrent.ConcurrentHashMap<String, Pair<String, Array<*>>>()
        ReadingJdbcObservation.afterSuccessfulQuery.set { statement, args ->
            if (statement.contains("FROM app.notification_preference") || statement.contains("FROM app.command_receipt")) {
                observed[statement] = statement to (args.last() as Array<*>)
            }
        }
        try {
            val defaults = measurePreferences("defaults") { call(account.first, preferencesPath) }
            val command = preferenceInput(false)
            measurePreferences("create") { call(account.first, path, command) }
            measurePreferences("update") { call(account.first, path, preferenceInput(true, expected = 1)) }
            measurePreferences("replay") { call(account.first, path, command) }
            for ((key, value) in defaults.first["preferences"].properties().filter { it.key != "saves" }) {
                body(call(account.first, "$preferencesPath/$key", preferenceInput(value)))
            }
            val full = measurePreferences("full") { call(account.first, preferencesPath) }
            assertTrue(full.first["fieldVersions"].all { it.longValue() > 0 })
            assertEquals(defaults.second, full.second)
            assertEquals(2, full.second)
        } finally {
            ReadingJdbcObservation.afterSuccessfulQuery.set(null)
        }
        assertEquals(4, observed.size)
        for ((statement, query) in observed.toSortedMap()) {
            val label = when {
                statement.contains("command_receipt") -> "receipt"
                statement.contains("FOR NO KEY UPDATE") -> "field"
                statement.contains("AND preference_key=?") -> "current"
                else -> "all"
            }
            val plan = membershipPlan(query, readOnly = label != "field")
            assertTrue(plan.has("Actual Rows"))
            println("Notification preferences $label plan $plan")
        }
    }

    /** 루프백 응답 크기와 제품 연결의 조회·갱신 호출 수를 함께 측정한다. */
    private fun measurePreferences(label: String, request: () -> HttpResponse<String>): Pair<JsonNode, Int> {
        val queries = ReadingJdbcObservation.queries.get()
        val writes = ReadingJdbcObservation.updates.get()
        val response = request()
        val value = body(response)
        val reads = ReadingJdbcObservation.queries.get() - queries
        val changes = ReadingJdbcObservation.updates.get() - writes
        val expectedReads = when (label) {
            "create", "update" -> 6
            "replay" -> 3
            else -> 2
        }
        assertEquals(expectedReads, reads)
        assertEquals(if (label in setOf("create", "update")) 2 else 0, changes)
        println("Notification preferences JDBC phase=$label queries=$reads writes=$changes bytes=${response.body().encodeToByteArray().size}")
        return value to reads
    }

    /** 같은 명령의 식별자와 기대 버전을 정규 JSON으로 전달한다. */
    private fun preferenceInput(value: Any?, operation: UUID = UUID.randomUUID(), expected: Long = 0): String = mapper.writeValueAsString(mapOf("operationId" to operation, "expectedFieldVersion" to expected, "value" to value))

    /** 최초 접수·소유 확인·복구·해제를 같은 설치와 다른 계정에서 검증한다. */
    @Test
    fun notificationDeviceCompletesChallengeAndRestoresCurrentBinding() {
        val account = member()
        val other = member()
        val id = UUID.randomUUID()
        val proof = installationSecret()
        val providerToken = syntheticDeviceToken()
        val operation = UUID.randomUUID()
        val register = deviceRegister(4, providerToken, operation)
        val pending = deviceBody(deviceHttp(account.first, id, proof, "PUT", register), 202)
        val state = pending["current"]
        val challenge = UUID.fromString(state["challenge"]["id"].asText())
        assertEquals("pending", state["state"].asText())
        assertTrue(state["belongsToCurrentUser"].booleanValue())
        assertFalse(state["canDispatch"].booleanValue())
        assertFalse(pending.toString().contains(providerToken) || pending.toString().contains(proof))
        assertEquals(state, body(deviceHttp(account.first, id, proof)))
        val masked = body(deviceHttp(other.first, id, proof))
        assertFalse(masked["belongsToCurrentUser"].booleanValue())
        assertFalse(masked["canDispatch"].booleanValue())
        assertTrue(masked["challenge"].isNull)
        assertFalse(masked.has("userId") || masked.has("authSessionId"))
        val receipt = sql.queryForMap("SELECT result_id,result_kind FROM app.command_receipt WHERE actor_id=? AND operation_id=?", account.second, operation)
        assertEquals(mapOf("result_id" to challenge, "result_kind" to "challenge"), receipt)
        assertEquals(mapper.valueToTree<JsonNode>(mapOf("challengeId" to challenge)), mapper.readTree(sql.queryForObject("SELECT payload::text FROM app.outbox_event WHERE source_id=?", String::class.java, challenge)))
        assertTrue(deviceBody(deviceHttp(account.first, id, proof, "PUT", register), 202)["replayed"].booleanValue())
        assertEquals(1, count("app.outbox_event", "source_id", challenge))
        assertEquals(1, count("app.device_binding_challenge", "installation_id", id))
        val packet = deliveredDeviceChallenge(challenge)
        assertEquals(setOf("to", "ttl", "data", "contentAvailable"), packet.fieldNames().asSequence().toSet())
        assertTrue(packet["to"].asText() == providerToken)
        assertEquals(setOf("installationId", "challengeId", "registrationGeneration", "nonce"), packet["data"].fieldNames().asSequence().toSet())
        assertEquals(4L, packet["data"]["registrationGeneration"].longValue())
        assertTrue(packet["ttl"].longValue() in 1..600)
        assertEquals("pending", body(deviceHttp(account.first, id, proof))["state"].asText())
        val nonce = packet["data"]["nonce"].asText()
        error(deviceHttp(account.first, id, proof, "PUT", deviceConfirm(4, challenge, installationSecret())), 409, "CHALLENGE_INVALID")
        val confirm = deviceConfirm(4, challenge, nonce)
        error(deviceHttp(account.first, id, proof, "PUT", confirm, signed = token(account.first, session = UUID.randomUUID())), 409, "CHALLENGE_INVALID")
        val activated = body(deviceHttp(account.first, id, proof, "PUT", confirm))
        assertEquals("active", activated["current"]["state"].asText())
        assertTrue(activated["current"]["canDispatch"].booleanValue())
        assertTrue(activated["current"]["challenge"].isNull)
        assertFalse(activated.toString().contains(nonce))
        val repeatProof = body(deviceHttp(account.first, id, proof, "PUT", deviceConfirm(4, challenge, nonce)))
        assertEquals(activated["current"], repeatProof["current"])
        assertFalse(repeatProof["replayed"].booleanValue())
        val encrypted = sql.queryForObject("SELECT token_ciphertext FROM app.device_registration WHERE installation_id=?", ByteArray::class.java, id)!!
        assertFalse(encrypted.decodeToString().contains(providerToken))
        assertEquals(1, sql.queryForObject("SELECT count(*) FROM app.device_binding_challenge WHERE id=? AND state='confirmed' AND nonce_ciphertext IS NULL AND token_ciphertext IS NULL", Int::class.java, challenge))
        val remove = deviceRemoveHeaders(4, 5)
        error(deviceHttp(account.first, id, proof, "DELETE", headers = remove, signed = token(account.first, session = UUID.randomUUID())), 409, "REGISTRATION_STALE")
        val removed = body(deviceHttp(account.first, id, proof, "DELETE", headers = remove))
        assertEquals("unbound", removed["current"]["state"].asText())
        assertEquals(5L, removed["current"]["registrationGeneration"].longValue())
        assertFalse(removed["current"]["canDispatch"].booleanValue())
        assertTrue(body(deviceHttp(account.first, id, proof, "DELETE", headers = remove))["replayed"].booleanValue())
        val oldConfirm = body(deviceHttp(account.first, id, proof, "PUT", confirm))
        assertTrue(oldConfirm["replayed"].booleanValue())
        assertEquals(activated["appliedVersion"], oldConfirm["appliedVersion"])
        assertEquals(removed["current"], body(deviceHttp(account.first, id, proof)))
        assertEquals(1, sql.queryForObject("SELECT count(*) FROM app.device_registration WHERE installation_id=? AND user_id IS NULL AND auth_session_id IS NULL AND token_ciphertext IS NULL AND octet_length(proof_digest)=32", Int::class.java, id))
        assertEquals(0, count("app.notification_preference", "user_id", account.second))
    }

    /** 헤더·본문·JWT와 도전 형식의 경계를 실제 HTTP에서 검증한다. */
    @Test
    fun notificationDeviceRejectsMalformedInputsAndUnverifiedInstallations() {
        val account = member()
        val id = UUID.randomUUID()
        val proof = installationSecret()
        val providerToken = syntheticDeviceToken()
        val valid = deviceRegister(1, providerToken)
        error(deviceHttp(account.first, id, proof, signed = ""), 401, "AUTH_REQUIRED")
        error(deviceHttp(account.first, id, proof, signed = "invalid"), 401, "AUTH_INVALID")
        error(deviceHttp(authUser(), id, proof), 409, "ACCOUNT_NOT_INITIALIZED")
        error(deviceHttp(account.first, id, null), 400, "VALIDATION_FAILED")
        error(deviceHttp(account.first, id, "not-base64"), 403, "INSTALLATION_PROOF_INVALID")
        error(deviceHttp(account.first, id, proof), 404, "RESOURCE_NOT_FOUND")
        error(deviceHttp(account.first, id, proof, query = "?userId=foreign"), 400, "VALIDATION_FAILED")
        error(deviceHttp(account.first, id, proof, "GET", "{}"), 400, "VALIDATION_FAILED")
        error(deviceHttp(account.first, id, proof, "PUT", valid, mime = "text/plain"), 415, "UNSUPPORTED_MEDIA_TYPE")
        error(deviceHttp(account.first, id, proof, "PUT", valid + " ".repeat(65_536)), 413, "PAYLOAD_TOO_LARGE")
        val malformed = listOf(
            valid.replace("\"registrationGeneration\":1", "\"registrationGeneration\":0"),
            valid.replace("\"registrationGeneration\":1", "\"registrationGeneration\":1.0"),
            valid.replace("\"registrationGeneration\":1", "\"registrationGeneration\":9007199254740992"),
            valid.replace("\"registrationGeneration\":1", "\"registrationGeneration\":1,\"registrationGeneration\":2"),
            valid.dropLast(1) + ""","nonce":"unexpected"}""",
            valid.dropLast(1) + ""","userId":"${UUID.randomUUID()}"}""",
            valid.replace("\"action\":\"register\"", "\"action\":\"unlisted\""),
            valid.replace(",\"providerToken\":\"${providerToken}\"", ""),
            deviceRegister(1, providerToken, permission = "denied"),
            deviceRegister(1, null, permission = "granted"),
            deviceConfirm(1, UUID.randomUUID(), "invalid"),
        )
        malformed.forEach { input -> error(deviceHttp(account.first, id, proof, "PUT", input), 400, "VALIDATION_FAILED") }
        error(deviceHttp(account.first, id, proof, "PUT", deviceRegister(1, providerToken, environment = "development")), 409, "REGISTRATION_STALE")
        assertEquals(0, count("app.device_registration", "installation_id", id))
        assertEquals(0, count("app.command_receipt", "actor_id", account.second))
        deviceBody(deviceHttp(account.first, id, proof, "PUT", valid), 202)
        error(deviceHttp(account.first, id, installationSecret()), 403, "INSTALLATION_PROOF_INVALID")
        error(deviceHttp(account.first, id, proof, "GET", headers = listOf("X-Installation-Proof" to proof)), 400, "VALIDATION_FAILED")
        error(deviceHttp(account.first, id, proof, "DELETE", "{}", headers = deviceRemoveHeaders(1, 2)), 400, "VALIDATION_FAILED")
        error(deviceHttp(account.first, id, proof, "DELETE", headers = deviceRemoveHeaders(1, 2) + ("X-Registration-Generation" to "2")), 400, "VALIDATION_FAILED")
        val badGeneration = deviceRemoveHeaders(1, 2).map { (name, value) -> name to if (name == "X-Registration-Generation") "02" else value }
        error(deviceHttp(account.first, id, proof, "DELETE", headers = badGeneration), 400, "VALIDATION_FAILED")
        body(deviceHttp(account.first, id, proof, "DELETE", headers = deviceRemoveHeaders(1, 2)))
    }

    /** A→B→A의 세대가 늦은 쓰기 및 권한 철회와 독립적인 다른 설치를 보호한다. */
    @Test
    fun notificationDeviceFencesOldSessionsAndRevokesOnlyTheCurrentBinding() {
        val a = member()
        val b = member()
        val id = UUID.randomUUID()
        val proof = installationSecret()
        val tokenValue = syntheticDeviceToken()
        val first = deviceBody(deviceHttp(a.first, id, proof, "PUT", deviceRegister(4, tokenValue)), 202)
        val challenge = UUID.fromString(first["current"]["challenge"]["id"].asText())
        val nonce = deliveredDeviceChallenge(challenge)["data"]["nonce"].asText()
        body(deviceHttp(a.first, id, proof, "PUT", deviceConfirm(4, challenge, nonce)))
        val exchange = body(deviceHttp(b.first, id, proof, "PUT", deviceRegister(5, tokenValue)))
        assertTrue(exchange["current"]["canDispatch"].booleanValue())
        assertFalse(body(deviceHttp(a.first, id, proof))["belongsToCurrentUser"].booleanValue())
        val nextSession = token(a.first, session = UUID.randomUUID())
        val returned = body(deviceHttp(a.first, id, proof, "PUT", deviceRegister(6, tokenValue), signed = nextSession))
        assertTrue(returned["current"]["canDispatch"].booleanValue())
        val oldSession = body(deviceHttp(a.first, id, proof))
        assertTrue(oldSession["belongsToCurrentUser"].booleanValue())
        assertFalse(oldSession["canDispatch"].booleanValue())
        error(deviceHttp(a.first, id, proof, "PUT", deviceRegister(4, tokenValue)), 409, "REGISTRATION_STALE")
        error(deviceHttp(a.first, id, proof, "PUT", deviceConfirm(4, challenge, nonce)), 409, "REGISTRATION_STALE")
        error(deviceHttp(a.first, id, proof, "DELETE", headers = deviceRemoveHeaders(4, 7)), 409, "REGISTRATION_STALE")
        error(deviceHttp(b.first, id, proof, "DELETE", headers = deviceRemoveHeaders(5, 7)), 409, "REGISTRATION_STALE")
        val revoked = body(deviceHttp(a.first, id, proof, "PUT", deviceRegister(7, null, permission = "denied"), signed = nextSession))
        assertEquals("unbound", revoked["current"]["state"].asText())
        assertEquals("denied", revoked["current"]["permission"].asText())
        assertFalse(revoked["current"]["canDispatch"].booleanValue())
        assertEquals(1, count("app.device_binding_challenge", "installation_id", id))
        assertEquals(1, count("app.outbox_event", "scope_id", id))
        assertEquals(1, sql.queryForObject("SELECT count(*) FROM app.device_registration WHERE installation_id=? AND user_id IS NULL AND token_digest IS NULL AND token_key_version IS NULL", Int::class.java, id))
    }

    /** 동일 토큰의 두 설치가 확인을 경합해도 검증 전에 이전 연결을 가로채지 않는다. */
    @Test
    fun notificationDeviceSerializesCompetingTokenClaims() {
        val first = member()
        val second = member()
        val tokenValue = syntheticDeviceToken()
        val ids = listOf(UUID.randomUUID(), UUID.randomUUID())
        val proofs = listOf(installationSecret(), installationSecret())
        val owners = listOf(first.first, second.first)
        val challenges = owners.indices.map { i ->
            val pending = deviceBody(deviceHttp(owners[i], ids[i], proofs[i], "PUT", deviceRegister(1, tokenValue)), 202)
            UUID.fromString(pending["current"]["challenge"]["id"].asText())
        }
        val submissions = challenges.map { id -> deviceConfirm(1, id, deliveredDeviceChallenge(id)["data"]["nonce"].asText()) }
        val executor = Executors.newFixedThreadPool(2)
        val finalLookup = CountDownLatch(2)
        val count = java.util.concurrent.ConcurrentHashMap.newKeySet<Long>()
        val lookups = java.util.concurrent.ConcurrentHashMap<Long, java.util.concurrent.atomic.AtomicInteger>()
        ReadingJdbcObservation.afterSuccessfulQuery.set { statement, _ ->
            if (statement.startsWith("SELECT installation_id FROM app.device_registration WHERE provider=")) {
                val thread = Thread.currentThread().threadId()
                if (lookups.computeIfAbsent(thread) { java.util.concurrent.atomic.AtomicInteger() }.incrementAndGet() == 2 && count.add(thread)) {
                    finalLookup.countDown()
                    check(finalLookup.await(5, TimeUnit.SECONDS))
                }
            }
        }
        try {
            val requests = owners.indices.map { i -> executor.submit<HttpResponse<String>> { deviceHttp(owners[i], ids[i], proofs[i], "PUT", submissions[i]) } }
            requests.forEach { response -> body(response.get(12, TimeUnit.SECONDS)) }
            assertEquals(2, count.size)
        } finally {
            ReadingJdbcObservation.afterSuccessfulQuery.set(null)
            executor.shutdownNow()
            assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS))
        }
        val states = ids.indices.map { i -> body(deviceHttp(owners[i], ids[i], proofs[i])) }
        assertEquals(setOf("active", "invalid"), states.map { it["state"].asText() }.toSet())
        assertEquals(1, states.count { it["canDispatch"].booleanValue() })
        assertEquals(2L, states.single { it["state"].asText() == "invalid" }["registrationGeneration"].longValue())
        assertEquals(2, challenges.sumOf { id -> sql.queryForObject("SELECT count(*) FROM app.device_binding_challenge WHERE id=? AND state='confirmed' AND nonce_ciphertext IS NULL", Int::class.java, id)!! })
    }

    /** 설치의 기존 수정 시각이 미래여도 challenge는 DB 현재 시각 이후 10분으로 제한한다. */
    @Test
    fun notificationDeviceSeparatesChallengeExpiryFromStoredTimeFloor() {
        val account = member()
        val id = UUID.randomUUID()
        val proof = installationSecret()
        body(deviceHttp(account.first, id, proof, "PUT", deviceRegister(1, null, permission = "denied")))
        val future = java.sql.Timestamp.from(Instant.parse("2099-04-03T02:01:00.789Z"))
        sql.update("UPDATE app.device_registration SET updated_at=? WHERE installation_id=?", future, id)
        val initial = deviceBody(deviceHttp(account.first, id, proof, "PUT", deviceRegister(2, syntheticDeviceToken())), 202)
        val challenge = UUID.fromString(initial["current"]["challenge"]["id"].asText())
        assertEquals(
            1,
            sql.queryForObject("SELECT count(*) FROM app.device_binding_challenge WHERE id=? AND expires_at<=CURRENT_TIMESTAMP+interval '10 minutes' AND expires_at>CURRENT_TIMESTAMP", Int::class.java, challenge),
        )
        val nonce = deliveredDeviceChallenge(challenge)["data"]["nonce"].asText()
        val confirmed = body(deviceHttp(account.first, id, proof, "PUT", deviceConfirm(2, challenge, nonce)))
        assertTrue(confirmed["current"]["canDispatch"].booleanValue())
        assertEquals(future, sql.queryForObject("SELECT updated_at FROM app.device_registration WHERE installation_id=?", java.sql.Timestamp::class.java, id))
    }

    /** 설치 등록 예산을 공유하면서도 같은 계정의 연결 해제는 일반 쓰기 예산 안에서 처리한다. */
    @Test
    fun notificationDeviceLimitsRegistrationAndPreservesRelease() {
        val account = member()
        val other = member()
        val id = UUID.randomUUID()
        val proof = installationSecret()
        val input = deviceRegister(1, syntheticDeviceToken())
        val clock = context.getBean(ReadingMembershipClock::class.java)
        val at = Instant.now().truncatedTo(ChronoUnit.MINUTES).plusSeconds(120)
        val signed = token(account.first, expiresAt = at.plusSeconds(600))
        try {
            clock.fixed.set(at)
            deviceBody(deviceHttp(account.first, id, proof, "PUT", input, signed = signed), 202)
            repeat(9) {
                assertTrue(deviceBody(deviceHttp(account.first, id, proof, "PUT", input, signed = signed), 202)["replayed"].booleanValue())
            }
            error(deviceHttp(account.first, id, proof, "PUT", input, signed = signed), 429, "RATE_LIMITED", "60")
            body(deviceHttp(other.first, UUID.randomUUID(), installationSecret(), "PUT", deviceRegister(1, null, permission = "denied")))
            val removed = body(deviceHttp(account.first, id, proof, "DELETE", headers = deviceRemoveHeaders(1, 2), signed = signed))
            assertEquals("unbound", removed["current"]["state"].asText())
            clock.fixed.set(at.plusSeconds(60))
            body(deviceHttp(account.first, id, proof, "PUT", deviceRegister(3, null, permission = "denied"), signed = signed))
        } finally {
            clock.fixed.set(null)
        }
    }

    /** 만료 GET의 무변경과 실패한 전송의 재시도 및 기간 종료를 확인한다. */
    @Test
    fun notificationDeviceExpiresChallengeWithoutActivatingIt() {
        val account = member()
        val id = UUID.randomUUID()
        val proof = installationSecret()
        val registration = deviceBody(deviceHttp(account.first, id, proof, "PUT", deviceRegister(1, syntheticDeviceToken())), 202)
        val challenge = UUID.fromString(registration["current"]["challenge"]["id"].asText())
        devicePushFailures.add(challenge.toString())
        val packet = deliveredDeviceChallenge(challenge)
        assertEquals("pending", sql.queryForObject("SELECT state FROM app.outbox_event WHERE source_id=?", String::class.java, challenge))
        val nonce = packet["data"]["nonce"].asText()
        sql.update("UPDATE app.device_binding_challenge SET created_at=CURRENT_TIMESTAMP(3)-interval '11 minutes', expires_at=CURRENT_TIMESTAMP(3)-interval '1 minute' WHERE id=?", challenge)
        val status = body(deviceHttp(account.first, id, proof))
        assertEquals("pending", status["state"].asText())
        assertTrue(status["challenge"].isNull)
        assertFalse(status["canDispatch"].booleanValue())
        assertEquals("pending", sql.queryForObject("SELECT state FROM app.device_binding_challenge WHERE id=?", String::class.java, challenge))
        error(deviceHttp(account.first, id, proof, "PUT", deviceConfirm(1, challenge, nonce)), 409, "CHALLENGE_INVALID")
        context.getBean(com.kostolany.server.notification.application.DeviceChallengeDelivery::class.java).dispatchNext()
        assertEquals(1, sql.queryForObject("SELECT count(*) FROM app.device_binding_challenge WHERE id=? AND state='expired' AND token_ciphertext IS NULL AND nonce_ciphertext IS NULL", Int::class.java, challenge))
        assertEquals("suppressed", sql.queryForObject("SELECT state FROM app.outbox_event WHERE source_id=?", String::class.java, challenge))
    }

    /** 외부 대역에서 늦게 온 ticket이 새 세대로 취소한 작업을 다시 완료하지 못한다. */
    @Test
    fun notificationDeviceFencesLateChallengeDelivery() {
        val account = member()
        val id = UUID.randomUUID()
        val proof = installationSecret()
        val pending = deviceBody(deviceHttp(account.first, id, proof, "PUT", deviceRegister(1, syntheticDeviceToken())), 202)
        val challenge = UUID.fromString(pending["current"]["challenge"]["id"].asText())
        val sent = CountDownLatch(1)
        val release = CountDownLatch(1)
        val executor = Executors.newSingleThreadExecutor()
        devicePushGate.set(Triple(challenge.toString(), sent, release))
        try {
            val inFlight = executor.submit<JsonNode> { deliveredDeviceChallenge(challenge) }
            assertTrue(sent.await(6, TimeUnit.SECONDS))
            assertEquals("processing", sql.queryForObject("SELECT state FROM app.outbox_event WHERE source_id=?", String::class.java, challenge))
            body(deviceHttp(account.first, id, proof, "PUT", deviceRegister(2, null, permission = "denied")))
            release.countDown()
            val nonce = inFlight.get(8, TimeUnit.SECONDS)["data"]["nonce"].asText()
            assertEquals("suppressed", sql.queryForObject("SELECT state FROM app.outbox_event WHERE source_id=?", String::class.java, challenge))
            assertEquals("superseded", sql.queryForObject("SELECT state FROM app.device_binding_challenge WHERE id=?", String::class.java, challenge))
            error(deviceHttp(account.first, id, proof, "PUT", deviceConfirm(1, challenge, nonce)), 409, "REGISTRATION_STALE")
        } finally {
            devicePushGate.set(null)
            release.countDown()
            executor.shutdownNow()
            assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS))
        }
    }

    /** 큰 오류 본문보다 공급자가 지정한 재전송 시각을 우선한다. */
    @Test
    fun notificationDevicePreservesThrottledRetryAfter() {
        val account = member()
        val id = UUID.randomUUID()
        val proof = installationSecret()
        val pending = deviceBody(deviceHttp(account.first, id, proof, "PUT", deviceRegister(1, syntheticDeviceToken())), 202)
        val challenge = UUID.fromString(pending["current"]["challenge"]["id"].asText())
        devicePushThrottled.add(challenge.toString())
        try {
            deliveredDeviceChallenge(challenge)
            assertEquals(
                1,
                sql.queryForObject(
                    """SELECT count(*) FROM app.outbox_event WHERE source_id=? AND state='pending'
                        AND last_error_code='CHALLENGE_HTTP_429' AND attempts=1 AND next_attempt_at>clock_timestamp()+interval '45 seconds'""",
                    Int::class.java,
                    challenge,
                ),
            )
        } finally {
            devicePushThrottled.remove(challenge.toString())
            body(deviceHttp(account.first, id, proof, "DELETE", headers = deviceRemoveHeaders(1, 2)))
        }
    }

    /** 한 계정의 만료 정리가 잠겨도 다른 계정의 대기 작업은 통제 대역에 도달한다. */
    @Test
    fun notificationDeviceDispatchesWhileAnotherAccountExpiryIsLocked() {
        val expiredOwner = member()
        val expiredInstallation = UUID.randomUUID()
        val expiredProof = installationSecret()
        val expired = deviceBody(deviceHttp(expiredOwner.first, expiredInstallation, expiredProof, "PUT", deviceRegister(1, syntheticDeviceToken())), 202)
        val expiredId = UUID.fromString(expired["current"]["challenge"]["id"].asText())
        deliveredDeviceChallenge(expiredId)
        sql.update("UPDATE app.device_binding_challenge SET created_at=CURRENT_TIMESTAMP(3)-interval '11 minutes', expires_at=CURRENT_TIMESTAMP(3)-interval '1 minute' WHERE id=?", expiredId)
        val nextOwner = member()
        val nextInstallation = UUID.randomUUID()
        val nextProof = installationSecret()
        val next = deviceBody(deviceHttp(nextOwner.first, nextInstallation, nextProof, "PUT", deviceRegister(1, syntheticDeviceToken())), 202)
        val nextId = UUID.fromString(next["current"]["challenge"]["id"].asText())
        val worker = context.getBean(com.kostolany.server.notification.application.DeviceChallengeDelivery::class.java)
        val executor = Executors.newSingleThreadExecutor()
        try {
            db.admin().use { holder ->
                holder.autoCommit = false
                try {
                    val pid = lockPurchaseFixture(holder, "app.app_user", expiredOwner.second)
                    val pending = executor.submit<JsonNode> { deliveredDeviceChallenge(nextId) }
                    awaitPurchaseBlock(pid)
                    assertEquals(nextId.toString(), pending.get(8, TimeUnit.SECONDS)["data"]["challengeId"].asText())
                    assertEquals("pending", sql.queryForObject("SELECT state FROM app.device_binding_challenge WHERE id=?", String::class.java, expiredId))
                } finally {
                    holder.rollback()
                }
            }
            worker.dispatchNext()
            assertEquals(1, sql.queryForObject("SELECT count(*) FROM app.device_binding_challenge WHERE id=? AND state='expired' AND token_ciphertext IS NULL AND nonce_ciphertext IS NULL", Int::class.java, expiredId))
        } finally {
            executor.shutdownNow()
            assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS))
            body(deviceHttp(nextOwner.first, nextInstallation, nextProof, "DELETE", headers = deviceRemoveHeaders(1, 2)))
            body(deviceHttp(expiredOwner.first, expiredInstallation, expiredProof, "DELETE", headers = deviceRemoveHeaders(1, 2)))
        }
    }

    /** 결과 행에서 실제로 대기하다가 임대가 끝난 전송 응답을 거절한다. */
    @Test
    fun notificationDeviceFencesLeaseExpiringWhileResultWaits() {
        val account = member()
        val id = UUID.randomUUID()
        val proof = installationSecret()
        val pending = deviceBody(deviceHttp(account.first, id, proof, "PUT", deviceRegister(1, syntheticDeviceToken())), 202)
        val challenge = UUID.fromString(pending["current"]["challenge"]["id"].asText())
        val sent = CountDownLatch(1)
        val release = CountDownLatch(1)
        val executor = Executors.newSingleThreadExecutor()
        devicePushGate.set(Triple(challenge.toString(), sent, release))
        try {
            val inFlight = executor.submit<JsonNode> { deliveredDeviceChallenge(challenge) }
            assertTrue(sent.await(6, TimeUnit.SECONDS))
            val event = checkNotNull(sql.queryForObject("SELECT id FROM app.outbox_event WHERE source_id=?", UUID::class.java, challenge))
            assertEquals(1, sql.update("UPDATE app.outbox_event SET lease_until=clock_timestamp()+interval '1300 milliseconds' WHERE id=?", event))
            db.admin().use { holder ->
                holder.autoCommit = false
                try {
                    val pid = lockPurchaseFixture(holder, "app.outbox_event", event)
                    release.countDown()
                    awaitPurchaseBlock(pid)
                    waitForSharingState("outbox lease ends while its row is locked") {
                        sql.queryForObject("SELECT lease_until<=clock_timestamp() FROM app.outbox_event WHERE id=?", Boolean::class.java, event) == true
                    }
                } finally {
                    holder.rollback()
                }
            }
            inFlight.get(8, TimeUnit.SECONDS)
            assertEquals(1, sql.queryForObject("SELECT count(*) FROM app.outbox_event WHERE id=? AND state='processing' AND completed_at IS NULL", Int::class.java, event))
        } finally {
            devicePushGate.set(null)
            release.countDown()
            executor.shutdownNow()
            assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS))
            body(deviceHttp(account.first, id, proof, "DELETE", headers = deviceRemoveHeaders(1, 2)))
        }
    }

    /** receipt 제약으로 동시 적재를 롤백하고 연결 유실 뒤 동일 등록을 재생한다. */
    @Test
    fun notificationDeviceRollsBackAndRecoversLostRegistration() {
        val account = member()
        val id = UUID.randomUUID()
        val proof = installationSecret()
        val operation = UUID.randomUUID()
        val input = deviceRegister(1, syntheticDeviceToken(), operation)
        admin(
            """
            CREATE FUNCTION app.fail_device_commit() RETURNS trigger LANGUAGE plpgsql AS ${'$'}${'$'}
            BEGIN IF NEW.operation_id='$operation' THEN RAISE EXCEPTION 'synthetic commit fault' USING ERRCODE='XX000'; END IF; RETURN NEW; END;
            ${'$'}${'$'};
            CREATE CONSTRAINT TRIGGER fail_device_commit AFTER INSERT ON app.command_receipt DEFERRABLE INITIALLY DEFERRED
            FOR EACH ROW EXECUTE FUNCTION app.fail_device_commit();
            """.trimIndent(),
        )
        try {
            error(deviceHttp(account.first, id, proof, "PUT", input), 503, "WRITE_RETRY_REQUIRED")
            assertEquals(0, count("app.device_registration", "installation_id", id))
            assertEquals(0, count("app.device_binding_challenge", "installation_id", id))
            assertEquals(0, count("app.outbox_event", "scope_id", id))
            assertEquals(0, count("app.command_receipt", "operation_id", operation))
        } finally {
            admin("DROP TRIGGER fail_device_commit ON app.command_receipt; DROP FUNCTION app.fail_device_commit()")
        }
        db.admin().use { holder ->
            holder.autoCommit = false
            try {
                val pid = lockPurchaseFixture(holder, "app.app_user", account.second)
                java.net.Socket().use { socket ->
                    socket.connect(InetSocketAddress("127.0.0.1", port), 2000)
                    socket.setSoLinger(true, 0)
                    val bytes = input.encodeToByteArray()
                    val head = "PUT $devicePath/$id HTTP/1.1\r\nHost: 127.0.0.1:$port\r\nAuthorization: Bearer ${token(account.first)}\r\n" +
                        "X-Installation-Proof: $proof\r\nContent-Type: application/json\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n"
                    socket.getOutputStream().apply {
                        write(head.toByteArray(Charsets.US_ASCII))
                        write(bytes)
                        flush()
                    }
                    awaitPurchaseBlock(pid)
                }
                holder.commit()
            } finally {
                holder.rollback()
            }
        }
        waitForSharingState("device register receipt survives socket disconnect") { count("app.command_receipt", "operation_id", operation) == 1 }
        val recovered = deviceBody(deviceHttp(account.first, id, proof, "PUT", input), 202)
        assertTrue(recovered["replayed"].booleanValue())
        assertEquals(recovered["current"], body(deviceHttp(account.first, id, proof)))
        assertEquals(1, count("app.device_binding_challenge", "installation_id", id))
        assertEquals(1, count("app.outbox_event", "scope_id", id))
        body(deviceHttp(account.first, id, proof, "DELETE", headers = deviceRemoveHeaders(1, 2)))
    }

    /** 대표 등록·복구·조회 비용과 기존 인덱스의 실제 계획을 측정한다. */
    @Test
    fun notificationDeviceMeasuresLookupPaths() {
        val account = member()
        val id = UUID.randomUUID()
        val proof = installationSecret()
        val input = deviceRegister(1, syntheticDeviceToken())
        val captures = java.util.concurrent.ConcurrentHashMap<String, Pair<String, Array<*>>>()
        ReadingJdbcObservation.afterSuccessfulQuery.set { statement, args ->
            if ((statement.startsWith("SELECT installation_id,proof_digest") && !statement.endsWith("FOR NO KEY UPDATE")) ||
                statement.startsWith("SELECT id,expires_at FROM app.device_binding_challenge")
            ) {
                captures[statement] = statement to (args.last() as Array<*>)
            }
        }
        try {
            measureDevice("register", 202, 4) { deviceHttp(account.first, id, proof, "PUT", input) }
            measureDevice("get", 200, 0) { deviceHttp(account.first, id, proof) }
            measureDevice("replay", 202, 0) { deviceHttp(account.first, id, proof, "PUT", input) }
        } finally {
            ReadingJdbcObservation.afterSuccessfulQuery.set(null)
        }
        assertEquals(2, captures.size)
        for ((statement, captured) in captures.toSortedMap()) {
            val name = if (statement.contains("app.device_registration")) "installation" else "challenge"
            val plan = membershipPlan(captured, readOnly = true)
            assertEquals(1, plan["Actual Rows"].asInt())
            println("Notification device $name plan $plan")
        }
        body(deviceHttp(account.first, id, proof, "DELETE", headers = deviceRemoveHeaders(1, 2)))
    }

    /** 제품 연결의 JDBC 호출 수와 실제 HTTP 응답 크기를 함께 출력한다. */
    private fun measureDevice(label: String, status: Int, writes: Int, request: () -> HttpResponse<String>) {
        val initial = ReadingJdbcObservation.queries.get()
        val updates = ReadingJdbcObservation.updates.get()
        val response = request()
        deviceBody(response, status)
        val reads = ReadingJdbcObservation.queries.get() - initial
        val actual = ReadingJdbcObservation.updates.get() - updates
        assertTrue(reads in 3..12)
        assertEquals(writes, actual)
        println("Notification device JDBC phase=$label queries=$reads writes=$actual bytes=${response.body().encodeToByteArray().size}")
    }

    /** 격리 작업자를 호출하고 대역이 실제로 받은 challenge의 내용만 반환한다. */
    private fun deliveredDeviceChallenge(challenge: UUID): JsonNode {
        val worker = context.getBean(com.kostolany.server.notification.application.DeviceChallengeDelivery::class.java)
        repeat(30) {
            devicePushes[challenge.toString()]?.let { return it }
            if (!worker.dispatchNext()) error("No due local challenge")
        }
        error("Expected local challenge was not transmitted")
    }

    /** 실제 응답의 요청 ID와 캐시를 확인하고 성공 JSON을 반환한다. */
    private fun deviceBody(response: HttpResponse<String>, status: Int): JsonNode {
        assertEquals(status, response.statusCode(), response.body())
        assertEquals("private, no-store", response.headers().firstValue("Cache-Control").orElse(""))
        assertTrue(response.headers().firstValue("X-Request-Id").isPresent)
        return mapper.readTree(response.body())
    }

    /** 설치 등록의 JSON 입력을 만들어 합성 토큰만 전송한다. */
    private fun deviceRegister(generation: Long, target: String?, operation: UUID = UUID.randomUUID(), permission: String = "granted", environment: String = "production"): String = mapper.writeValueAsString(mapOf("action" to "register", "operationId" to operation, "registrationGeneration" to generation, "platform" to "ios", "environment" to environment, "permission" to permission, "providerToken" to target))

    /** 기기 대역에서 받은 도전 비밀을 현재 세대와 함께 올린다. */
    private fun deviceConfirm(generation: Long, challenge: UUID, nonce: String): String = mapper.writeValueAsString(mapOf("action" to "confirm", "operationId" to UUID.randomUUID(), "registrationGeneration" to generation, "challengeId" to challenge, "nonce" to nonce))

    /** 명시 해제의 세 헤더를 전송하며 본문을 만들지 않는다. */
    private fun deviceRemoveHeaders(expected: Long, next: Long): List<Pair<String, String>> = listOf("Idempotency-Key" to UUID.randomUUID().toString(), "X-Expected-Registration-Generation" to expected.toString(), "X-Registration-Generation" to next.toString())

    /** 설치 proof나 nonce의 검증 길이와 동일한 합성 난수를 만든다. */
    private fun installationSecret(): String = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(java.security.SecureRandom().generateSeed(32))

    /** 실제 공급자가 발급한 값과 연결될 수 없는 합성 토큰이다. */
    private fun syntheticDeviceToken(): String = "ExponentPushToken[synthetic-${UUID.randomUUID()}]"

    /** 실제 설치 HTTP를 호출하고 OpenAPI 표본에는 원문 대신 같은 스키마의 고정값을 남긴다. */
    private fun deviceHttp(
        subject: UUID,
        id: UUID,
        proof: String?,
        method: String = "GET",
        input: String? = null,
        headers: List<Pair<String, String>> = emptyList(),
        signed: String = token(subject),
        query: String = "",
        mime: String = "application/json",
    ): HttpResponse<String> {
        val request = HttpRequest.newBuilder(URI("http://127.0.0.1:$port$devicePath/$id$query")).timeout(java.time.Duration.ofSeconds(15))
        if (signed.isNotEmpty()) request.header("Authorization", "Bearer $signed")
        if (proof != null) request.header("X-Installation-Proof", proof)
        headers.forEach { (name, value) -> request.header(name, value) }
        if (input != null) request.header("Content-Type", mime)
        request.method(method, input?.let(HttpRequest.BodyPublishers::ofString) ?: HttpRequest.BodyPublishers.noBody())
        val response = client.send(request.build(), HttpResponse.BodyHandlers.ofString())
        val sample = input?.takeIf { response.statusCode() in listOf(200, 202) }?.let {
            (mapper.readTree(it) as ObjectNode).apply {
                if (path("providerToken").isTextual) put("providerToken", "ExpoPushToken[synthetic-schema]")
                if (has("nonce")) put("nonce", "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA")
            }
        }
        val envelope = mapper.readTree(response.body())
        val arguments = mapOf("path" to "$devicePath/{installationId}", "method" to method.lowercase(), "status" to response.statusCode(), "request" to sample, "response" to envelope)
        observations.add(arguments)
        return response
    }

    private val digestPath = "/v1/me/digest-issues"

    /** 발행 시각 동률과 같은 표시 날짜를 분리하며 열한 번째 호도 본인에게 조회된다. */
    @Test
    fun digestShowsRecentTenAndKeepsOwnedOlderIssue() {
        val owner = member()
        val other = member()
        val at = Instant.parse("2026-12-03T01:00:00Z")
        val date = java.time.LocalDate.parse("2026-12-08")
        assertTrue(body(digestHttp(owner.first))["issues"].isEmpty)
        val older = seedDigest(owner.second, published = at.minusSeconds(1), date = date)
        val middle = List(7) { seedDigest(owner.second, published = at.plusSeconds(it.toLong() + 1), date = date.minusDays(it * 3L)) }.reversed()
        val firstTie = UUID.fromString("60000000-0000-4000-8000-000000000001")
        val secondTie = UUID.fromString("80000000-0000-4000-8000-000000000001")
        seedDigest(owner.second, published = at, date = date, id = secondTie)
        seedDigest(owner.second, published = at, date = date, id = firstTie)
        seedDigest(other.second, published = at.plusSeconds(30))
        val initial = body(digestHttp(owner.first))
        assertEquals((middle + listOf(firstTie, secondTie, older)).map(UUID::toString), initial["issues"].map { it["id"].asText() })
        val latest = seedDigest(owner.second, published = at.plusSeconds(8))
        val next = body(digestHttp(owner.first))
        assertEquals(owner.second.toString(), next["userId"].asText())
        assertEquals((listOf(latest) + middle + listOf(firstTie, secondTie)).map(UUID::toString), next["issues"].map { it["id"].asText() })
        assertEquals(listOf(date.toString(), date.toString()), next["issues"].map { it["date"].asText() }.takeLast(2))
        val previous = body(digestHttp(owner.first, "/$older"))
        assertEquals(older.toString(), previous["digest"]["id"].asText())
        assertEquals(date.toString(), previous["digest"]["date"].asText())
        assertTrue(previous["digest"]["articleIds"].isEmpty && previous["nextCursor"].isNull)
        val foreign = digestHttp(other.first, "/$older")
        val missing = digestHttp(other.first, "/${UUID.randomUUID()}")
        error(foreign, 404, "RESOURCE_NOT_FOUND")
        error(missing, 404, "RESOURCE_NOT_FOUND")
        assertEquals(mapper.readTree(foreign.body())["message"], mapper.readTree(missing.body())["message"])
        assertEquals(11, count("app.digest_issue", "recipient_id", owner.second))
    }

    /** 명시한 인증과 입력 형식만 받아들이고 본문이나 다른 사용자 키를 거절한다. */
    @Test
    fun digestRejectsInvalidIdentityAndInput() {
        val owner = member()
        val issue = seedDigest(owner.second)
        for (suffix in listOf("", "/$issue")) {
            error(digestHttp(owner.first, suffix, signed = ""), 401, "AUTH_REQUIRED")
            error(digestHttp(owner.first, suffix, signed = token(owner.first, kind = "badSession")), 401, "AUTH_INVALID")
            error(digestHttp(authUser(), suffix), 409, "ACCOUNT_NOT_INITIALIZED")
            error(digestHttp(owner.first, suffix, withBody = true), 400, "VALIDATION_FAILED")
        }
        for (suffix in listOf("?limit=1", "?userId=${owner.second}", "/$issue?limit=0", "/$issue?limit=101", "/$issue?limit=1&limit=2", "/$issue?userId=${owner.second}", "/$issue?cursor=x&cursor=y", "/1-1-4-8-1", "/00000000-0000-0000-0000-000000000000")) {
            error(digestHttp(owner.first, suffix), 400, "VALIDATION_FAILED")
        }
        for (cursor in listOf("", "null", "%00", "%EB%AC%B8", "x".repeat(4097))) {
            error(digestHttp(owner.first, "/$issue?cursor=$cursor"), 400, "CURSOR_INVALID")
        }
    }

    /** 현재 접근으로 필터한 뒤 편성 위치를 전진시키고 이전 페이지를 자동으로 보충하지 않는다. */
    @Test
    fun digestRechecksCurrentAccessAndExcludesOnlyDigestFilters() {
        val owner = member()
        val writer = member()
        val otherWriter = member()
        val publication = UUID.randomUUID()
        sql.update("INSERT INTO app.publication(id,name,handle) VALUES(?,'합성 매체',?)", publication, "digest-${publication.toString().take(8)}")
        val first = story(owner.second).first
        val revoked = story(writer.second).first
        val writerMuted = story(otherWriter.second).first
        val publicationMuted = story(writer.second).first
        val blockedWriter = member()
        val blocked = story(blockedWriter.second).first
        val ownUnlisted = story(owner.second, visibility = "unlisted").first
        val otherUnlisted = story(writer.second, visibility = "unlisted").first
        val hidden = story(writer.second, memberOnly = true).first
        sql.update("UPDATE app.story SET publication_id=? WHERE id=?", publication, publicationMuted)
        val issue = seedDigest(owner.second, listOf(first, revoked, writerMuted, publicationMuted, blocked, otherUnlisted, ownUnlisted, hidden))
        val initial = body(digestHttp(owner.first, "/$issue?limit=1"))
        assertEquals(listOf(first.toString()), initial["digest"]["articleIds"].map(JsonNode::asText))
        sql.update("UPDATE app.story SET visibility='unlisted' WHERE id=?", revoked)
        body(call(owner.first, "/v1/me/blocks/${blockedWriter.second}", """{"operationId":"${UUID.randomUUID()}","expectedVersion":0,"blocked":true}"""))
        body(call(owner.first, "/v1/me/mutes/writer/${otherWriter.second}", """{"operationId":"${UUID.randomUUID()}","expectedVersion":0,"muted":true}"""))
        body(call(owner.first, "/v1/me/mutes/publication/$publication", """{"operationId":"${UUID.randomUUID()}","expectedVersion":0,"muted":true}"""))
        val scope = UUID.randomUUID()
        body(call(owner.first, "/v1/me/library-scopes/$scope", """{"operationId":"${UUID.randomUUID()}","expectedVersion":0,"state":"active"}"""))
        body(call(owner.first, "/v1/me/hidden-stories/$hidden", """{"operationId":"${UUID.randomUUID()}","expectedVersion":0,"hidden":true,"scopeId":"$scope"}"""))
        val second = body(digestHttp(owner.first, "/$issue?limit=1&cursor=${initial["nextCursor"].asText()}"))
        assertEquals(listOf(ownUnlisted.toString()), second["digest"]["articleIds"].map(JsonNode::asText))
        body(call(owner.first, "/v1/me/mutes/writer/${otherWriter.second}", """{"operationId":"${UUID.randomUUID()}","expectedVersion":1,"muted":false}"""))
        val tail = body(digestHttp(owner.first, "/$issue?cursor=${second["nextCursor"].asText()}"))
        assertEquals(listOf(hidden.toString()), tail["digest"]["articleIds"].map(JsonNode::asText))
        assertTrue(tail["nextCursor"].isNull)
        val fresh = body(digestHttp(owner.first, "/$issue"))
        assertEquals(listOf(first, writerMuted, ownUnlisted, hidden).map(UUID::toString), fresh["digest"]["articleIds"].map(JsonNode::asText))
        assertTrue(body(digestHttp(owner.first, "/${seedDigest(owner.second, listOf(revoked, blocked, publicationMuted))}"))["digest"]["articleIds"].isEmpty)
        error(get(blocked, owner.first), 403, "STORY_ACCESS_DENIED")
        body(get(otherUnlisted, owner.first))
        body(get(publicationMuted, owner.first))
        assertEquals(8, count("app.digest_entry", "issue_id", issue))
    }

    /** 서명·수신자·호·버전과 첫 페이지부터 계산한 조회 창을 검사한다. */
    @Test
    fun digestRejectsForgedOrStaleCursorAndKeepsOriginalExpiry() {
        val owner = member()
        val other = member()
        val entries = List(3) { story(owner.second).first }
        val issue = seedDigest(owner.second, entries)
        val alternative = seedDigest(owner.second, entries)
        val otherIssue = seedDigest(other.second, entries)
        val clock = context.getBean(ReadingMembershipClock::class.java)
        val at = Instant.now()
        val signed = token(owner.first, expiresAt = at.plusSeconds(2000))
        try {
            clock.fixed.set(at)
            val first = body(digestHttp(owner.first, "/$issue?limit=1", signed))
            val cursor = first["nextCursor"].asText()
            val modified = (if (cursor.first() == 'A') 'B' else 'A') + cursor.drop(1)
            error(digestHttp(owner.first, "/$issue?cursor=$modified", signed), 400, "CURSOR_INVALID")
            error(digestHttp(owner.first, "/$alternative?cursor=$cursor", signed), 400, "CURSOR_INVALID")
            error(digestHttp(other.first, "/$otherIssue?cursor=$cursor"), 400, "CURSOR_INVALID")
            error(digestHttp(other.first, "/$issue?cursor=$cursor"), 404, "RESOURCE_NOT_FOUND")
            val codec = context.getBean(com.kostolany.server.notification.infrastructure.DigestCursors::class.java)
            val oldVersion = codec.seal(owner.second, issue, 2, 0, at)
            error(digestHttp(owner.first, "/$issue?cursor=$oldVersion", signed), 409, "DIGEST_SELECTION_CHANGED")
            clock.fixed.set(at.plusSeconds(900).minusNanos(1))
            val second = body(digestHttp(owner.first, "/$issue?limit=1&cursor=$cursor", signed))
            val expired = withMembershipReadPaused("SELECT e.story_id,e.position", {
                digestHttp(owner.first, "/$issue?cursor=${second["nextCursor"].asText()}", signed)
            }) {
                clock.fixed.set(at.plusSeconds(900))
            }
            error(expired, 409, "DIGEST_SELECTION_CHANGED")
            error(digestHttp(owner.first, "/$issue?cursor=$cursor", signed), 409, "DIGEST_SELECTION_CHANGED")
            assertEquals(3, body(digestHttp(owner.first, "/$issue", signed))["digest"]["articleIds"].size())
        } finally {
            clock.fixed.set(null)
        }
    }

    /** 진행 중인 요청과 다음 요청이 각각 같은 스냅샷을 사용하고 저장 장애를 빈 성공으로 바꾸지 않는다. */
    @Test
    fun digestKeepsReadSnapshotAndReportsDatabaseFailure() {
        val owner = member()
        val writer = member()
        val a = story(owner.second).first
        val b = story(writer.second).first
        val issue = seedDigest(owner.second, listOf(a, b))
        val before = withMembershipReadPaused("SELECT id,published_at,issue_date,version FROM app.digest_issue", { digestHttp(owner.first, "/$issue") }) {
            sql.update("UPDATE app.story SET visibility='unlisted' WHERE id=?", b)
        }
        assertEquals(listOf(a, b).map(UUID::toString), body(before)["digest"]["articleIds"].map(JsonNode::asText))
        assertEquals(listOf(a.toString()), body(digestHttp(owner.first, "/$issue"))["digest"]["articleIds"].map(JsonNode::asText))
        admin("REVOKE SELECT ON app.digest_issue FROM foundation_runtime")
        try {
            val failed = digestHttp(owner.first)
            error(failed, 503, "READ_UNAVAILABLE")
            assertEquals("later", mapper.readTree(failed.body())["retry"].asText())
            error(digestHttp(owner.first, "/$issue"), 503, "READ_UNAVAILABLE")
        } finally {
            admin("GRANT SELECT ON app.digest_issue TO foundation_runtime")
        }
        admin("REVOKE SELECT ON app.mute FROM foundation_runtime")
        try {
            error(digestHttp(owner.first, "/$issue"), 503, "READ_UNAVAILABLE")
            assertEquals(1, body(digestHttp(owner.first))["issues"].size())
        } finally {
            admin("GRANT SELECT ON app.mute TO foundation_runtime")
        }
        assertEquals(2, count("app.digest_entry", "issue_id", issue))
    }

    /** 공개 형식으로 표현할 수 없는 DB 날짜와 발행 시각을 정상 응답에서 제외한다. */
    @Test
    fun digestRejectsInvalidStoredPublicationTimes() {
        val owner = member()
        val other = member()
        val issue = seedDigest(owner.second)
        assertEquals("2026-12-04", body(digestHttp(owner.first, "/$issue"))["digest"]["date"].asText())
        try {
            sql.update("UPDATE app.digest_issue SET issue_date=DATE '10000-01-01' WHERE id=?", issue)
            val invalidDates = listOf(digestHttp(owner.first), digestHttp(owner.first, "/$issue"))
            sql.update("UPDATE app.digest_issue SET issue_date=DATE '2026-12-04', published_at='infinity'::timestamptz WHERE id=?", issue)
            val invalidTimes = listOf(digestHttp(owner.first), digestHttp(owner.first, "/$issue"))
            val failed = invalidDates + invalidTimes
            assertEquals(listOf(503, 503, 503, 503), failed.map(HttpResponse<String>::statusCode))
            failed.forEach { error(it, 503, "READ_UNAVAILABLE") }
            error(digestHttp(other.first, "/$issue"), 404, "RESOURCE_NOT_FOUND")
            assertTrue(body(digestHttp(other.first))["issues"].isEmpty)
        } finally {
            sql.update("UPDATE app.digest_issue SET issue_date=DATE '2026-12-04', published_at=TIMESTAMPTZ '2026-12-04 01:00:00Z' WHERE id=?", issue)
        }
        assertEquals(issue.toString(), body(digestHttp(owner.first))["issues"].single()["id"].asText())
    }

    /** 접근 가능한 글의 현재 본문이 손상되면 페이지를 빈 성공으로 확정하지 않는다. */
    @Test
    fun digestReportsBrokenCurrentRevisionOnlyForVisibleEntry() {
        val owner = member()
        val writer = member()
        val first = story(owner.second).first
        val (next, revision) = story(writer.second)
        val issue = seedDigest(owner.second, listOf(first, next))
        val head = body(digestHttp(owner.first, "/$issue?limit=1"))
        val tail = "/$issue?limit=1&cursor=${head["nextCursor"].asText()}"
        assertEquals(next.toString(), body(digestHttp(owner.first, tail))["digest"]["articleIds"].single().asText())
        sql.update("UPDATE app.published_revision SET kind='leveled' WHERE id=?", revision)
        try {
            error(get(next, owner.first), 500, "INTERNAL_ERROR")
            error(digestHttp(owner.first, tail), 503, "READ_UNAVAILABLE")
            sql.update("UPDATE app.story SET visibility='unlisted' WHERE id=?", next)
            val filtered = body(digestHttp(owner.first, tail))
            assertTrue(filtered["digest"]["articleIds"].isEmpty && filtered["nextCursor"].isNull)
        } finally {
            sql.update("UPDATE app.published_revision SET kind='reference' WHERE id=?", revision)
            sql.update("UPDATE app.story SET visibility='public' WHERE id=?", next)
        }
        assertEquals(next.toString(), body(digestHttp(owner.first, tail))["digest"]["articleIds"].single().asText())
    }

    /** 대표 페이지를 실제로 읽어 쿼리 수와 실행 계획을 기록하고 업무 무변경을 확인한다. */
    @Test
    fun digestMeasuresBoundedPageQueriesAndWritesNothing() {
        val owner = member()
        val writer = member()
        val entries = List(106) { story(writer.second, visibility = if (it < 5) "unlisted" else "public").first }
        val issue = seedDigest(owner.second, entries)
        val statements = java.util.concurrent.ConcurrentHashMap<String, Pair<String, Array<*>>>()
        val probes = listOf(
            DigestProbe("recent", "", 1, 2),
            DigestProbe("default", "/$issue", 20, 3),
            DigestProbe("maximum", "/$issue?limit=100", 100, 3),
        )
        for ((label, path, expectedSize, expectedQueries) in probes) {
            val queries = ReadingJdbcObservation.queries.get()
            val updates = ReadingJdbcObservation.updates.get()
            ReadingJdbcObservation.afterSuccessfulQuery.set { statement, args ->
                if (statement.contains("ORDER BY published_at DESC,id ASC") || label == "maximum" && statement.startsWith("SELECT e.story_id,e.position")) {
                    statements[statement] = statement to (args.last() as Array<*>)
                }
            }
            val response = try {
                digestHttp(owner.first, path)
            } finally {
                ReadingJdbcObservation.afterSuccessfulQuery.set(null)
            }
            val result = body(response)
            val rows = if (label == "recent") result["issues"] else result["digest"]["articleIds"]
            assertEquals(expectedSize, rows.size())
            if (label != "recent") assertEquals(entries.drop(5).take(expectedSize).map(UUID::toString), rows.map(JsonNode::asText))
            assertEquals(expectedQueries, ReadingJdbcObservation.queries.get() - queries)
            assertEquals(0, ReadingJdbcObservation.updates.get() - updates)
            if (label == "maximum") {
                val tail = body(digestHttp(owner.first, "/$issue?limit=100&cursor=${result["nextCursor"].asText()}"))
                assertEquals(listOf(entries.last().toString()), tail["digest"]["articleIds"].map(JsonNode::asText))
                assertTrue(tail["nextCursor"].isNull)
            }
            println("Digest JDBC phase=$label queries=$expectedQueries writes=0 bytes=${response.body().encodeToByteArray().size}")
        }
        assertEquals(2, statements.size)
        for ((statement, capture) in statements) {
            val label = if (statement.startsWith("SELECT e.story_id,e.position")) "entries" else "recent"
            val plan = membershipPlan(capture, readOnly = true)
            assertEquals(if (label == "entries") 101 else 1, plan["Actual Rows"].asInt())
            println("Digest $label plan $plan")
        }
        assertEquals(106, count("app.digest_entry", "issue_id", issue))
        assertEquals(1, count("app.outbox_event", "source_id", issue))
        assertEquals(0, count("app.notification_account_state", "user_id", owner.second))
    }

    /** 대표 HTTP 입력과 기대하는 조회 비용을 같은 관측 구간에 묶는다. */
    private data class DigestProbe(val label: String, val path: String, val expectedSize: Int, val expectedQueries: Int)

    /** 확정된 합성 발행분만 기존 DDL에 맞춰 원자적으로 적재한다. */
    private fun seedDigest(
        recipient: UUID,
        articles: List<UUID> = emptyList(),
        published: Instant = Instant.parse("2026-12-04T01:00:00Z"),
        date: java.time.LocalDate = java.time.LocalDate.parse("2026-12-04"),
        id: UUID = UUID.randomUUID(),
    ): UUID {
        val task = UUID.randomUUID()
        val time = java.sql.Timestamp.from(published)
        db.runtime.connection.use { connection ->
            connection.autoCommit = false
            connection.prepareStatement(
                """INSERT INTO app.outbox_event(id,producer,event_id,consumer,scope_id,source_id,source_version,occurred_at,payload_hash,state,next_attempt_at,completed_at)
                    VALUES(?,'notification',?,'digest.publish',?,?,1,?,decode(repeat('00',32),'hex'),'done',NULL,?)""",
            ).use { statement ->
                listOf(task, UUID.randomUUID(), recipient, id, time, time).forEachIndexed { index, value -> statement.setObject(index + 1, value) }
                check(statement.executeUpdate() == 1)
            }
            connection.prepareStatement(
                "INSERT INTO app.digest_issue(id,recipient_id,source_task_id,issue_date,published_at,policy_version) VALUES(?,?,?,?,?,'fixture')",
            ).use { statement ->
                listOf(id, recipient, task, date, time).forEachIndexed { index, value -> statement.setObject(index + 1, value) }
                check(statement.executeUpdate() == 1)
            }
            connection.prepareStatement("INSERT INTO app.digest_entry(issue_id,story_id,position) VALUES(?,?,?)").use { statement ->
                articles.forEachIndexed { index, article ->
                    statement.setObject(1, id)
                    statement.setObject(2, article)
                    statement.setInt(3, index)
                    statement.addBatch()
                }
                statement.executeBatch()
            }
            connection.commit()
        }
        return id
    }

    /** 실제 HTTP의 보호 헤더를 확인하고 서명 커서를 제거한 계약 표본을 남긴다. */
    private fun digestHttp(subject: UUID, suffix: String = "", signed: String = token(subject), withBody: Boolean = false): HttpResponse<String> {
        val request = HttpRequest.newBuilder(URI("http://127.0.0.1:$port$digestPath$suffix")).timeout(java.time.Duration.ofSeconds(15))
        if (signed.isNotEmpty()) request.header("Authorization", "Bearer $signed")
        if (withBody) request.header("Content-Type", "application/json").method("GET", HttpRequest.BodyPublishers.ofString("{}")) else request.GET()
        val response = client.send(request.build(), HttpResponse.BodyHandlers.ofString())
        assertEquals("private, no-store", response.headers().firstValue("Cache-Control").orElse(""))
        assertTrue(response.headers().firstValue("X-Request-Id").isPresent)
        val sample = mapper.readTree(response.body()) as ObjectNode
        if (sample["nextCursor"]?.isTextual == true) sample.put("nextCursor", "synthetic")
        observations.add(mapOf("path" to if (suffix.startsWith('/')) "$digestPath/{issueId}" else digestPath, "method" to "get", "status" to response.statusCode(), "request" to null, "response" to sample))
        return response
    }

    private val measurementTime = Instant.parse("2026-12-14T12:34:15Z")

    /** 정책이 꺼진 기본 경로와 인증 오류에서 원본 및 본문 응답이 유지되는지 확인한다. */
    @Test
    fun measurementDefaultRejectsNewIntakeAndLeavesReadingUnchanged() {
        val owner = member()
        val reader = member()
        val id = measurementStory(owner.second)
        val before = measurementCounts()
        val first = body(get(id, reader.first))
        assertFalse(first.has("readerContext"))
        assertEquals(first, body(get(id, reader.first)))
        val input = measurementInput(id, UUID.fromString(first["revisionId"].textValue()), "unissued")
        val unavailable = call(reader.first, measurementPath, input.toString())
        error(unavailable, 503, "MEASUREMENT_NOT_CONFIGURED")
        assertEquals("none", mapper.readTree(unavailable.body())["retry"].textValue())
        error(call(reader.first, measurementPath, input.toString(), ""), 403, "MEASUREMENT_SCOPE_UNAVAILABLE")
        error(call(reader.first, measurementPath, input.toString(), "invalid"), 401, "AUTH_INVALID")
        error(call(reader.first, measurementPath, input.toString(), token(reader.first, kind = "missingSession")), 401, "AUTH_INVALID")
        error(call(authUser(), measurementPath, input.toString()), 409, "ACCOUNT_NOT_INITIALIZED")
        assertEquals(before, measurementCounts())
        assertEquals(0, count("app.measurement_author_state", "author_id", owner.second))
    }

    /** 엄격한 JSON과 상한 위반은 활성 정책에서도 행을 만들지 않는다. */
    @Test
    fun measurementRejectsMalformedBodiesAndObservationWindow() = withMeasurement {
        val owner = member()
        val reader = member()
        val target = measurementStory(owner.second)
        val input = measurementInput(reader.first, target)
        val before = measurementCounts()
        for (bad in listOf(
            input.deepCopy().apply { remove("sequence") }.toString(),
            input.deepCopy().apply { putNull("sequence") }.toString(),
            input.deepCopy().put("sequence", 9007199254740992L).toString(),
            input.deepCopy().put("sequence", 0).toString(),
            input.deepCopy().put("sequence", "1").toString(),
            input.deepCopy().put("readerContext", "x".repeat(4097)).toString(),
            input.deepCopy().put("readerContext", "합성").toString(),
            input.deepCopy().put("observedAt", "2026-12-14T12:34:15Z").toString(),
            input.deepCopy().put("observedAt", "2026-12-14T12:34:14.999Z").toString(),
            input.deepCopy().put("observedAt", "2026-12-14T12:34:17.001Z").toString(),
            input.deepCopy().put("userId", reader.second.toString()).toString(),
            input.deepCopy().apply { (get("evidence") as ObjectNode).remove("foreground") }.toString(),
            input.deepCopy().apply { (get("evidence") as ObjectNode).putNull("bodyPresented") }.toString(),
            input.deepCopy().apply { (get("evidence") as ObjectNode).put("visibleMillis", 86400001) }.toString(),
            input.deepCopy().apply { (get("evidence") as ObjectNode).put("reads", 1) }.toString(),
            input.toString().replace("\"sequence\":1", "\"sequence\":1,\"sequence\":2"),
            "[$input]",
        )) {
            error(call(reader.first, measurementPath, bad), 400, "VALIDATION_FAILED")
        }
        error(call(reader.first, "$measurementPath?scope=guest", input.toString()), 400, "VALIDATION_FAILED")
        error(call(reader.first, measurementPath, "{}" + " ".repeat(65534)), 400, "VALIDATION_FAILED")
        error(call(reader.first, measurementPath, " ".repeat(65537)), 413, "PAYLOAD_TOO_LARGE")
        val text = HttpRequest.newBuilder(URI("http://127.0.0.1:$port$measurementPath"))
            .header("Authorization", "Bearer ${token(reader.first)}").header("Content-Type", "text/plain")
            .POST(HttpRequest.BodyPublishers.ofString(input.toString())).build()
        val mediaError = client.send(text, HttpResponse.BodyHandlers.ofString())
        error(mediaError, 415, "UNSUPPORTED_MEDIA_TYPE")
        observations.add(mapOf("path" to measurementPath, "method" to "post", "status" to 415, "request" to null, "response" to mapper.readTree(mediaError.body())))
        assertEquals(before, measurementCounts())
    }

    /** 읽기 새로고침은 수집하지 않으며 접수 확인은 세션 교체와 정책 중단 뒤에도 복구한다. */
    @Test
    fun measurementReceivesAndReplaysWithoutRecognizing() = withMeasurement {
        val owner = member()
        val reader = member()
        val another = member()
        val id = measurementStory(owner.second, "unlisted")
        val before = measurementCounts()
        val input = measurementInput(reader.first, id)
        assertFalse(body(get(id)).has("readerContext"))
        assertFalse(body(get(story(owner.second).first, reader.first)).has("readerContext"))
        assertEquals(input["readerContext"].textValue(), body(get(id, reader.first))["readerContext"].textValue())
        assertEquals(before, measurementCounts())

        val reads = ReadingJdbcObservation.queries.get()
        val writes = ReadingJdbcObservation.updates.get()
        val select = java.util.concurrent.atomic.AtomicReference<Pair<String, Array<*>>>()
        ReadingJdbcObservation.afterSuccessfulQuery.set { statement, args ->
            if (statement.startsWith("SELECT reader_scope_hash,payload_hash")) select.compareAndSet(null, statement to (args.last() as Array<*>))
        }
        val first = try {
            call(reader.first, measurementPath, input.toString())
        } finally {
            ReadingJdbcObservation.afterSuccessfulQuery.set(null)
        }
        println("Measurement JDBC phase=receive queries=${ReadingJdbcObservation.queries.get() - reads} updates=${ReadingJdbcObservation.updates.get() - writes} bytes=${first.body().encodeToByteArray().size}")
        measurementReceipt(first, input, "received")
        val plan = membershipPlan(checkNotNull(select.get()), readOnly = true)
        assertEquals(1, plan["Actual Rows"].intValue())
        println("Measurement receipt plan $plan")
        val event = UUID.fromString(input["eventId"].textValue())
        val stored = sql.queryForMap("SELECT reader_scope_hash,payload_hash,visit_id,visit_sequence,author_id,intake_sequence,state,policy_version,result_code FROM app.measurement_receipt WHERE event_id=?", event)
        assertEquals(32, (stored["reader_scope_hash"] as ByteArray).size)
        assertEquals(32, (stored["payload_hash"] as ByteArray).size)
        assertEquals(input["visitId"].textValue(), stored["visit_id"].toString())
        assertEquals(1L, stored["visit_sequence"])
        assertEquals(owner.second, stored["author_id"])
        assertEquals(1L, stored["intake_sequence"])
        assertEquals("pending", stored["state"])
        assertEquals("synthetic-admission-v1", stored["policy_version"])
        assertEquals(null, stored["result_code"])
        val after = measurementCounts()
        assertEquals(listOf(before[0] + 1, before[1] + 1) + before.drop(2), after)

        val reordered = mapper.createObjectNode().apply { input.fieldNames().asSequence().toList().asReversed().forEach { set<JsonNode>(it, input[it]) } }
        measurementReceipt(call(reader.first, measurementPath, reordered.toString()), input, "duplicate")
        error(call(reader.first, measurementPath, input.deepCopy().put("sequence", 2).toString()), 409, "MEASUREMENT_CONFLICT")
        error(call(another.first, measurementPath, input.toString()), 404, "RESOURCE_NOT_FOUND")
        val newSession = token(reader.first, session = UUID.randomUUID())
        measurementReceipt(call(reader.first, measurementPath, input.toString(), newSession), input, "duplicate")
        val fresh = input.deepCopy().put("eventId", UUID.randomUUID().toString())
        error(call(reader.first, measurementPath, fresh.toString(), newSession), 404, "RESOURCE_NOT_FOUND")

        sql.update("INSERT INTO app.block(actor_id,writer_id,active,version) VALUES(?,?,true,1)", reader.second, owner.second)
        error(get(id, reader.first), 403, "STORY_ACCESS_DENIED")
        error(call(reader.first, measurementPath, fresh.toString()), 404, "RESOURCE_NOT_FOUND")
        context.getBean(ReadingMembershipClock::class.java).fixed.set(measurementTime.plusSeconds(120))
        context.getBean(ReadingMeasurementFixture::class.java).enabled.set(false)
        measurementReceipt(call(reader.first, measurementPath, input.toString(), newSession), input, "duplicate")
        error(call(reader.first, measurementPath, fresh.toString()), 503, "MEASUREMENT_NOT_CONFIGURED")
        assertEquals(after, measurementCounts())
    }

    /** 서명 변조와 현재 글·리비전 교체 및 만료의 정확한 경계를 거절한다. */
    @Test
    fun measurementRejectsTamperingRevisionChangeAndExactExpiry() = withMeasurement {
        val author = member()
        val reader = member()
        val id = measurementStory(author.second)
        val other = measurementStory(author.second)
        val input = measurementInput(reader.first, id)
        val before = measurementCounts()
        val original = input["readerContext"].textValue()
        val sig = original.substringAfter('.')
        val replacement = (if (sig[0] == 'A') 'B' else 'A') + sig.drop(1)
        val altered = input.deepCopy().put("readerContext", original.substringBefore('.') + "." + replacement)
        error(call(reader.first, measurementPath, altered.toString()), 404, "RESOURCE_NOT_FOUND")
        error(call(reader.first, measurementPath, input.deepCopy().put("storyId", other.toString()).toString()), 404, "RESOURCE_NOT_FOUND")
        error(call(reader.first, measurementPath, input.deepCopy().put("revisionId", UUID.randomUUID().toString()).toString()), 404, "RESOURCE_NOT_FOUND")
        val old = UUID.fromString(input["revisionId"].textValue())
        val current = UUID.randomUUID()
        sql.update(
            """
            INSERT INTO app.published_revision(id,story_id,revision_number,kind,title,payload,presentation,content_hash,reading_minutes,personal_passage_enabled)
            SELECT ?,story_id,revision_number+1,kind,title,payload,presentation,content_hash,reading_minutes,personal_passage_enabled FROM app.published_revision WHERE id=?
            """.trimIndent(),
            current,
            old,
        )
        sql.update("UPDATE app.story SET current_revision_id=? WHERE id=?", current, id)
        error(call(reader.first, measurementPath, input.toString()), 404, "RESOURCE_NOT_FOUND")
        val refreshed = measurementInput(reader.first, id)
        assertEquals(current.toString(), refreshed["revisionId"].textValue())
        context.getBean(ReadingMembershipClock::class.java).fixed.set(measurementTime.plusSeconds(120))
        error(call(reader.first, measurementPath, refreshed.toString()), 404, "RESOURCE_NOT_FOUND")
        assertEquals(before, measurementCounts())
    }

    /** 독립 연결이 작성자 잠금을 보유한 상태에서 PostgreSQL 대기와 단일 순번을 관측한다. */
    @Test
    fun measurementConcurrentReplayWaitsAndAllocatesOneSequence() = withMeasurement {
        val author = member()
        val reader = member()
        val id = measurementStory(author.second)
        val input = measurementInput(reader.first, id)
        val gate = CountDownLatch(1)
        db.admin().use { holder ->
            holder.autoCommit = false
            val pid = lockPurchaseFixture(holder, "app.app_user", author.second)
            val requests = (1..2).map {
                workers.submit<HttpResponse<String>> {
                    check(gate.await(5, TimeUnit.SECONDS))
                    call(reader.first, measurementPath, input.toString())
                }
            }
            try {
                gate.countDown()
                awaitPurchaseBlock(pid)
                assertTrue(requests.none { it.isDone })
                holder.commit()
            } finally {
                holder.rollback()
            }
            val results = requests.map { it.get(10, TimeUnit.SECONDS) }
            assertEquals(setOf("received", "duplicate"), results.map { mapper.readTree(it.body())["receiptStatus"].textValue() }.toSet())
            results.forEach { assertEquals(202, it.statusCode()) }
        }
        assertEquals(1, count("app.measurement_receipt", "author_id", author.second))
        assertEquals(1L, sql.queryForObject("SELECT last_intake_sequence FROM app.measurement_author_state WHERE author_id=?", Long::class.java, author.second))
    }

    /** 신규 접수가 잠금을 기다리는 동안 비활성화된 정책은 접수에 사용하지 않는다. */
    @Test
    fun measurementRechecksPolicyAfterPostgresWait() = withMeasurement {
        val owner = member()
        val reader = member()
        val input = measurementInput(reader.first, measurementStory(owner.second))
        val before = measurementCounts()
        db.admin().use { holder ->
            holder.autoCommit = false
            val pid = lockPurchaseFixture(holder, "app.app_user", owner.second)
            val response = workers.submit<HttpResponse<String>> { call(reader.first, measurementPath, input.toString()) }
            try {
                awaitPurchaseBlock(pid)
                context.getBean(ReadingMeasurementFixture::class.java).enabled.set(false)
                holder.commit()
            } finally {
                holder.rollback()
            }
            error(response.get(10, TimeUnit.SECONDS), 503, "MEASUREMENT_NOT_CONFIGURED")
        }
        assertEquals(before, measurementCounts())
    }

    /** 같은 Auth 주체여도 다른 AppUser로 연결되면 옛 접수와 새 제출을 모두 거절한다. */
    @Test
    fun measurementRejectsPreviousAppUserAfterMappingChanges() = withMeasurement {
        val author = member()
        val reader = member()
        val replacement = member()
        val spareSubject = authUser()
        val story = measurementStory(author.second)
        val input = measurementInput(reader.first, story)
        measurementReceipt(call(reader.first, measurementPath, input.toString()), input, "received")
        db.admin().use { connection ->
            connection.autoCommit = false
            replaceMeasurementReader(connection, reader, replacement.second, spareSubject)
            connection.commit()
        }
        val fresh = input.deepCopy().put("eventId", UUID.randomUUID().toString())
        val replay = call(reader.first, measurementPath, input.toString())
        val oldContext = call(reader.first, measurementPath, fresh.toString())
        org.junit.jupiter.api.Assertions.assertAll(
            { error(replay, 404, "RESOURCE_NOT_FOUND") },
            { error(oldContext, 404, "RESOURCE_NOT_FOUND") },
            { assertEquals(1, count("app.measurement_receipt", "author_id", author.second)) },
        )
        val current = measurementInput(reader.first, story)
        measurementReceipt(call(reader.first, measurementPath, current.toString()), current, "received")
        assertEquals(2, count("app.measurement_receipt", "author_id", author.second))
    }

    /** 잠금을 기다리는 동안 현재 계정 연결이 바뀌어도 옛 독자 범위로 접수하지 않는다. */
    @Test
    fun measurementRechecksAppUserAfterPostgresWait() = withMeasurement {
        val author = member()
        val reader = member()
        val replacement = member()
        val spareSubject = authUser()
        val input = measurementInput(reader.first, measurementStory(author.second))
        val before = measurementCounts()
        db.admin().use { connection ->
            connection.autoCommit = false
            val pid = lockPurchaseFixture(connection, "app.app_user", reader.second)
            val response = workers.submit<HttpResponse<String>> { call(reader.first, measurementPath, input.toString()) }
            try {
                awaitPurchaseBlock(pid)
                replaceMeasurementReader(connection, reader, replacement.second, spareSubject)
                connection.commit()
            } finally {
                connection.rollback()
            }
            error(response.get(10, TimeUnit.SECONDS), 404, "RESOURCE_NOT_FOUND")
        }
        assertEquals(before, measurementCounts())
    }

    /** 격리 DB에서만 Auth 주체가 이전 AppUser에서 다른 AppUser로 연결된 상태를 재현한다. */
    private fun replaceMeasurementReader(connection: java.sql.Connection, reader: Pair<UUID, UUID>, replacement: UUID, spareSubject: UUID) {
        connection.prepareStatement("UPDATE app.app_user SET auth_subject=? WHERE id=?").use { statement ->
            for ((subject, actor) in listOf(spareSubject to reader.second, reader.first to replacement)) {
                statement.setObject(1, subject)
                statement.setObject(2, actor)
                check(statement.executeUpdate() == 1)
            }
        }
    }

    /** 접수 키가 다른 작성자와 경합하면 패자의 순번 발급도 거래에서 되돌린다. */
    @Test
    fun measurementUnrelatedAuthorsRaceOnGlobalEventKey() = withMeasurement {
        val first = member()
        val second = member()
        val readerA = member()
        val readerB = member()
        val event = UUID.randomUUID()
        val left = measurementInput(readerA.first, measurementStory(first.second)).put("eventId", event.toString())
        val right = measurementInput(readerB.first, measurementStory(second.second)).put("eventId", event.toString())
        val reachFirstLookup = CountDownLatch(2)
        val calls = java.util.concurrent.atomic.AtomicInteger()
        ReadingJdbcObservation.afterSuccessfulQuery.set { statement, _ ->
            if (statement.startsWith("SELECT reader_scope_hash,payload_hash") && calls.getAndIncrement() < 2) {
                reachFirstLookup.countDown()
                check(reachFirstLookup.await(5, TimeUnit.SECONDS))
            }
        }
        val requests = listOf(readerA.first to left, readerB.first to right).map { (reader, value) ->
            workers.submit<HttpResponse<String>> { call(reader, measurementPath, value.toString()) }
        }
        try {
            val results = requests.map { it.get(12, TimeUnit.SECONDS) }
            assertEquals(setOf(202, 404), results.map { it.statusCode() }.toSet())
            error(results.single { it.statusCode() == 404 }, 404, "RESOURCE_NOT_FOUND")
            val winningAuthor = sql.queryForObject("SELECT author_id FROM app.measurement_receipt WHERE event_id=?", UUID::class.java, event)
            val losingAuthor = setOf(first.second, second.second).single { it != winningAuthor }
            assertEquals(1, count("app.measurement_author_state", "author_id", checkNotNull(winningAuthor)))
            assertEquals(0, count("app.measurement_author_state", "author_id", losingAuthor))
        } finally {
            ReadingJdbcObservation.afterSuccessfulQuery.set(null)
        }
    }

    /** 커밋 실패와 응답 유실을 분리하고 종료한 접수 구간에서 새 입력을 차단한다. */
    @Test
    fun measurementCommitFailureDoesNotAdvanceIntakeAndRetransmits() = withMeasurement {
        val author = member()
        val reader = member()
        val id = measurementStory(author.second)
        val input = measurementInput(reader.first, id)
        val event = UUID.fromString(input["eventId"].textValue())
        val before = measurementCounts()
        admin(
            """
            CREATE FUNCTION app.fail_measurement_commit() RETURNS trigger LANGUAGE plpgsql AS ${'$'}${'$'}
            BEGIN IF NEW.event_id='$event' THEN RAISE EXCEPTION 'synthetic-commit-fault' USING ERRCODE='XX000'; END IF; RETURN NEW; END;
            ${'$'}${'$'};
            CREATE CONSTRAINT TRIGGER fail_measurement_commit AFTER INSERT ON app.measurement_receipt DEFERRABLE INITIALLY DEFERRED
            FOR EACH ROW EXECUTE FUNCTION app.fail_measurement_commit();
            """.trimIndent(),
        )
        try {
            val failed = call(reader.first, measurementPath, input.toString())
            error(failed, 503, "WRITE_RETRY_REQUIRED")
            assertFalse(failed.body().contains("synthetic-commit-fault"))
            assertEquals(before, measurementCounts())
        } finally {
            admin("DROP TRIGGER fail_measurement_commit ON app.measurement_receipt; DROP FUNCTION app.fail_measurement_commit()")
        }
        val payload = input.toString().encodeToByteArray()
        db.admin().use { holder ->
            holder.autoCommit = false
            try {
                val pid = lockPurchaseFixture(holder, "app.app_user", author.second)
                java.net.Socket().use { socket ->
                    socket.connect(InetSocketAddress("127.0.0.1", port), 2000)
                    socket.setSoLinger(true, 0)
                    val headers = "POST $measurementPath HTTP/1.1\r\nHost: 127.0.0.1:$port\r\nAuthorization: Bearer ${token(reader.first)}\r\n" +
                        "Content-Type: application/json\r\nContent-Length: ${payload.size}\r\nConnection: close\r\n\r\n"
                    socket.getOutputStream().apply {
                        write(headers.toByteArray(Charsets.US_ASCII))
                        write(payload)
                        flush()
                    }
                    awaitPurchaseBlock(pid)
                }
                holder.commit()
            } finally {
                holder.rollback()
            }
        }
        waitForSharingState("measurement receipt commits after socket disconnect") { count("app.measurement_receipt", "event_id", event) == 1 }
        measurementReceipt(call(reader.first, measurementPath, input.toString()), input, "duplicate")
        assertEquals(1L, sql.queryForObject("SELECT intake_sequence FROM app.measurement_receipt WHERE event_id=?", Long::class.java, event))
        sql.update("UPDATE app.measurement_author_state SET admission_closed_before=DATE '2026-12-15',closure_policy_version='synthetic-fence' WHERE author_id=?", author.second)
        error(call(reader.first, measurementPath, input.deepCopy().put("eventId", UUID.randomUUID().toString()).toString()), 404, "RESOURCE_NOT_FOUND")
        measurementReceipt(call(reader.first, measurementPath, input.toString()), input, "duplicate")
        assertEquals(1L, sql.queryForObject("SELECT last_intake_sequence FROM app.measurement_author_state WHERE author_id=?", Long::class.java, author.second))
    }

    /** 확인된 독자 계정의 분당 예산은 재전송에도 적용한다. */
    @Test
    fun measurementRateLimitsOneReaderAndResetsNextMinute() = withMeasurement {
        val author = member()
        val reader = member()
        val other = member()
        val id = measurementStory(author.second)
        val input = measurementInput(reader.first, id)
        val signed = token(reader.first)
        measurementReceipt(call(reader.first, measurementPath, input.toString(), signed), input, "received")
        repeat(59) { measurementReceipt(call(reader.first, measurementPath, input.toString(), signed), input, "duplicate") }
        error(call(reader.first, measurementPath, input.toString(), signed), 429, "RATE_LIMITED", "45")
        val otherInput = measurementInput(other.first, id)
        measurementReceipt(call(other.first, measurementPath, otherInput.toString()), otherInput, "received")
        context.getBean(ReadingMembershipClock::class.java).fixed.set(measurementTime.plusSeconds(45))
        measurementReceipt(call(reader.first, measurementPath, input.toString(), signed), input, "duplicate")
        assertEquals(2, count("app.measurement_receipt", "author_id", author.second))
    }

    /** 각 합성 정책 시험을 실제 요청에만 적용하고 종료 시 기본 차단으로 되돌린다. */
    private fun withMeasurement(action: () -> Unit) {
        val policy = context.getBean(ReadingMeasurementFixture::class.java)
        val clock = context.getBean(ReadingMembershipClock::class.java)
        clock.fixed.set(measurementTime)
        policy.enabled.set(true)
        try {
            action()
        } finally {
            policy.enabled.set(false)
            clock.fixed.set(null)
        }
    }

    /** 작성 본문과 표시를 실제 읽기 계약에 맞는 합성 원본으로 저장한다. */
    private fun measurementStory(author: UUID, visibility: String = "public"): UUID {
        val written = """{"schemaVersion":3,"version":0,"title":"제목","body":"합성 본문","blocks":["paragraph"],"marks":[],"images":[],"mentions":[]}"""
        return story(author, kind = "written", payload = written, presentation = "{}", visibility = visibility).first
    }

    /** 실제 본문 응답의 문맥과 불변 버전만 해당 후보에 넣는다. */
    private fun measurementInput(reader: UUID, story: UUID): ObjectNode {
        val source = body(get(story, reader))
        val readerContext = checkNotNull(source["readerContext"]?.textValue()) { "Test reader context missing" }
        return measurementInput(story, UUID.fromString(source["revisionId"].textValue()), readerContext)
    }

    /** 형식 검사용 후보에는 임의 이용자 정보와 요청 경로를 넣지 않는다. */
    private fun measurementInput(story: UUID, revision: UUID, readerContext: String): ObjectNode = mapper.createObjectNode()
        .put("eventId", UUID.randomUUID().toString()).put("readerContext", readerContext).put("storyId", story.toString())
        .put("revisionId", revision.toString()).put("observedAt", "2026-12-14T12:34:15.000Z").put("visitId", UUID.randomUUID().toString()).put("sequence", 1)
        .set<ObjectNode>("evidence", mapper.createObjectNode().put("visibleMillis", 10000).put("foreground", true).put("bodyPresented", true))

    /** 접수와 미확정 상태만 포함하고 문맥 원문을 돌려주지 않는지 검사한다. */
    private fun measurementReceipt(response: HttpResponse<String>, input: JsonNode, status: String) {
        assertEquals(202, response.statusCode(), "Expected measurement receipt")
        assertEquals("private, no-store", response.headers().firstValue("Cache-Control").orElse(""))
        assertNotNull(UUID.fromString(response.headers().firstValue("X-Request-Id").orElseThrow()))
        val value = mapper.readTree(response.body())
        assertEquals(setOf("eventId", "receiptStatus", "aggregationStatus"), value.fieldNames().asSequence().toSet())
        assertEquals(input["eventId"], value["eventId"])
        assertEquals(status, value["receiptStatus"].textValue())
        assertEquals("pending", value["aggregationStatus"].textValue())
    }

    /** 관찰 후보와 별개인 인정·집계·작업 원본의 행 수를 실제 DB에서 비교한다. */
    private fun measurementCounts(): List<Long> = listOf("measurement_receipt", "measurement_author_state", "recognized_measurement", "aggregation_coverage", "story_day_aggregate", "outbox_event")
        .map { table -> checkNotNull(sql.queryForObject("SELECT count(*) FROM app.$table", Long::class.java)) }

    private val monthlyStatsPath = "/v1/me/story-stats/monthly"
    private val lifetimeStatsPath = "/v1/me/story-stats/lifetime"
    private val statsPolicy = "synthetic-story-day-v1"

    /** 통계의 인증·본문·입력 경계와 윤년 및 UTC 월 전환을 실제 HTTP에서 확인한다. */
    @Test
    fun storyStatsValidatesAuthMonthAndUtcCalendar() {
        val owner = member()
        for (path in listOf("$monthlyStatsPath?month=2024-02", lifetimeStatsPath)) {
            error(statsHttp(owner.first, path, signed = ""), 401, "AUTH_REQUIRED")
            error(statsHttp(owner.first, path, signed = "invalid"), 401, "AUTH_INVALID")
            error(statsHttp(authUser(), path), 409, "ACCOUNT_NOT_INITIALIZED")
            error(statsHttp(owner.first, path, withBody = true), 400, "VALIDATION_FAILED")
        }
        val clock = context.getBean(ReadingMembershipClock::class.java)
        try {
            clock.fixed.set(Instant.parse("2024-02-29T23:59:59.999Z"))
            val february = body(statsHttp(owner.first, "$monthlyStatsPath?month=2024-02"))
            assertEquals(29, february["days"].size())
            assertEquals("2024-02-29", february["days"].last()["date"].asText())
            assertEquals("2024-03-01T00:00:00.000Z", february["period"]["endExclusive"].asText())
            assertEquals("unavailable", february["aggregation"]["status"].asText())
            assertTrue(february["days"].all { it["views"].isNull && it["reads"].isNull })
            for (path in listOf(monthlyStatsPath, "$monthlyStatsPath?month=2024-03", "$monthlyStatsPath?month=2024-13", "$monthlyStatsPath?month=2024-2", "$monthlyStatsPath?month=")) {
                val failed = statsHttp(owner.first, path)
                error(failed, 400, "VALIDATION_FAILED")
                assertEquals("INVALID_MONTH", mapper.readTree(failed.body())["fieldErrors"][0]["code"].asText())
            }
            for (path in listOf("$monthlyStatsPath?month=2024-02&month=2024-02", "$monthlyStatsPath?month=2024-02&userId=${owner.second}", "$lifetimeStatsPath?sort=popular", "$lifetimeStatsPath?limit=101", "$lifetimeStatsPath?limit=0")) {
                error(statsHttp(owner.first, path), 400, "VALIDATION_FAILED")
            }
            clock.fixed.set(Instant.parse("2024-03-01T00:00:00Z"))
            val march = body(statsHttp(owner.first, "$monthlyStatsPath?month=2024-03"))
            assertEquals("2024-03-02T00:00:00.000Z", march["period"]["endExclusive"].asText())
            assertEquals(1, march["days"].size())
        } finally {
            clock.fixed.set(null)
        }
    }

    /** 승인된 글별 중복 범위와 수집 구간 안에서만 검증 0과 부분합을 반환한다. */
    @Test
    fun storyStatsMonthlyKeepsUnverifiedDatesNullAndSumsCompleteDates() {
        val owner = member()
        val first = statsStory(owner.second, "2026-02-02T10:00:00Z")
        val second = statsStory(owner.second, "2026-02-03T00:00:00Z", visibility = "unlisted")
        story(owner.second)
        statsStory(owner.second, "2099-01-01T00:00:00Z")
        statsStory(member().second, "2026-02-02T00:00:00Z")
        val cut = "2026-02-04T10:00:00Z"
        val base = seedStats(
            owner.second,
            listOf(first, second),
            "2026-02-01",
            cut,
            listOf(
                StatsCell(first, "2026-02-02", 0, 0),
                StatsCell(first, "2026-02-03", 5, 7),
                StatsCell(second, "2026-02-03", 2, 1),
                StatsCell(first, "2026-02-04", 9, 4),
                StatsCell(second, "2026-02-04", null, null),
            ),
        )
        val path = "$monthlyStatsPath?month=2026-02"
        val limited = body(statsHttp(owner.first, path))
        assertEquals(28, limited["days"].size())
        assertEquals("2026-03-01T00:00:00.000Z", limited["period"]["endExclusive"].asText())
        assertNotEquals(limited["period"]["asOf"], limited["aggregation"]["calculatedAsOf"])
        assertEquals(base.toString(), limited["aggregation"]["snapshotId"].asText())
        assertEquals("2026-02-04T10:00:00.000Z", limited["aggregation"]["calculatedAsOf"].asText())
        assertEquals("partial", limited["aggregation"]["status"].asText())
        assertEquals(listOf("2026-02-01", "2026-02-02", "2026-02-03"), limited["aggregation"]["completeDates"].map(JsonNode::asText))
        assertEquals(0, limited["days"][1]["views"].asInt())
        assertEquals(7, limited["views"].asInt())
        assertEquals(8, limited["reads"].asInt())
        assertTrue(limited["days"].drop(3).all { it["views"].isNull && it["reads"].isNull })
        error(statsHttp(owner.first, lifetimeStatsPath), 503, "STATS_NOT_READY")

        sql.update("UPDATE app.aggregation_coverage SET policy_version='synthetic-unconfirmed' WHERE id=?", base)
        val unapproved = body(statsHttp(owner.first, path))
        assertTrue(unapproved["days"].all { it["views"].isNull && it["reads"].isNull })
        sql.update("UPDATE app.aggregation_coverage SET policy_version=? WHERE id=?", statsPolicy, base)
        sql.update("UPDATE app.measurement_intake_cut SET covered_from=TIMESTAMPTZ '2026-02-03 00:00:00Z' WHERE coverage_id=?", base)
        val shortened = body(statsHttp(owner.first, path))
        assertEquals(listOf("2026-02-03"), shortened["aggregation"]["completeDates"].map(JsonNode::asText))
        sql.update("UPDATE app.measurement_intake_cut SET sealed_at=NULL,pending_count=1 WHERE coverage_id=?", base)
        assertTrue(body(statsHttp(owner.first, path))["days"].all { it["views"].isNull && it["reads"].isNull })
    }

    /** 빈 작성자, 기존의 빈 공개 보고서, 실제 조회 장애와 미집계 글을 구분한다. */
    @Test
    fun storyStatsDistinguishesEmptyLifetimeFromIncompleteOrDatabaseFailure() {
        val owner = member()
        val other = member()
        story(owner.second)
        val empty = body(statsHttp(owner.first, lifetimeStatsPath))
        assertEquals(owner.second.toString(), empty["userId"].asText())
        assertTrue(empty["firstPublishedAt"].isNull && empty["nextCursor"].isNull && empty["stories"].isEmpty)
        assertEquals(4, UUID.fromString(empty["snapshotId"].asText()).version())
        assertEquals(0, count("app.aggregation_coverage", "user_id", owner.second))
        val snapshot = seedStats(owner.second, emptyList(), "2026-02-01", "2026-02-28T23:59:59Z", emptyList(), sealed = false)
        assertEquals(snapshot.toString(), body(statsHttp(owner.first, lifetimeStatsPath))["snapshotId"].asText())
        val zero = body(statsHttp(owner.first, "$monthlyStatsPath?month=2026-02"))
        assertEquals("complete", zero["aggregation"]["status"].asText())
        assertTrue(zero["days"].all { it["views"].isIntegralNumber && it["reads"].isIntegralNumber && it["views"].intValue() == 0 && it["reads"].intValue() == 0 })
        sql.update("UPDATE app.aggregation_coverage SET end_date_exclusive=DATE '2026-04-01' WHERE id=?", snapshot)
        val outside = body(statsHttp(owner.first, "$monthlyStatsPath?month=2026-03"))
        assertTrue(outside["days"].all { it["views"].isNull && it["reads"].isNull })
        error(statsHttp(owner.first, lifetimeStatsPath), 503, "STATS_NOT_READY")
        sql.update("UPDATE app.aggregation_coverage SET end_date_exclusive=DATE '2026-03-01' WHERE id=?", snapshot)
        statsStory(other.second, "2026-02-01T00:00:00Z")
        error(statsHttp(other.first, lifetimeStatsPath), 503, "STATS_NOT_READY")
        admin("REVOKE SELECT ON app.aggregation_coverage FROM foundation_runtime")
        try {
            error(statsHttp(owner.first, lifetimeStatsPath), 503, "STATS_UNAVAILABLE")
            error(statsHttp(owner.first, "$monthlyStatsPath?month=2026-02"), 503, "STATS_UNAVAILABLE")
        } finally {
            admin("GRANT SELECT ON app.aggregation_coverage TO foundation_runtime")
        }
    }

    /** 정렬 동률과 전체 최초 발행 시각을 고정하며 다음 요청에서 소유권을 다시 확인한다. */
    @Test
    fun storyStatsLifetimeOrdersAndKeepsPublishedGeneration() {
        val owner = member()
        val other = member()
        val older = statsStory(owner.second, "2026-02-01T01:00:00Z")
        val ties = List(2) { statsStory(owner.second, "2026-02-02T01:00:00Z", visibility = "unlisted") }.sortedBy(UUID::toString)
        val (firstTie, secondTie) = ties
        val complete = listOf(
            StatsCell(older, "2026-02-01", 3, 1),
            StatsCell(older, "2026-02-02", 10, 1),
            StatsCell(firstTie, "2026-02-02", 9, 6),
            StatsCell(secondTie, "2026-02-02", 9, 6),
        )
        val source = seedStats(owner.second, listOf(older) + ties, "2026-02-01", "2026-02-02T12:00:00Z", complete)
        for ((sort, order) in mapOf("latest" to ties + older, "views" to listOf(older) + ties, "reads" to ties + older)) {
            val head = body(statsHttp(owner.first, "$lifetimeStatsPath?sort=$sort&limit=1"))
            assertEquals("2026-02-01T01:00:00.000Z", head["firstPublishedAt"].asText())
            assertEquals(source.toString(), head["snapshotId"].asText())
            assertEquals(order.first().toString(), head["stories"][0]["storyId"].asText())
            val second = body(statsHttp(owner.first, "$lifetimeStatsPath?sort=$sort&limit=1&cursor=${head["nextCursor"].asText()}"))
            assertEquals(order[1].toString(), second["stories"][0]["storyId"].asText())
            val third = body(statsHttp(owner.first, "$lifetimeStatsPath?sort=$sort&limit=1&cursor=${second["nextCursor"].asText()}"))
            assertEquals(order.last().toString(), third["stories"][0]["storyId"].asText())
            assertTrue(third["nextCursor"].isNull)
            assertEquals(head["firstPublishedAt"], third["firstPublishedAt"])
        }
        val head = body(statsHttp(owner.first, "$lifetimeStatsPath?limit=1"))
        val token = head["nextCursor"].asText()
        val newStory = statsStory(owner.second, "2026-02-02T14:00:00Z")
        assertEquals("partial", body(statsHttp(owner.first, "$monthlyStatsPath?month=2026-02"))["aggregation"]["status"].asText())
        error(statsHttp(owner.first, lifetimeStatsPath), 503, "STATS_NOT_READY")
        val position = "$lifetimeStatsPath?limit=1&cursor=$token"
        val still = body(statsHttp(owner.first, position))
        assertEquals(head["asOf"], still["asOf"])
        assertEquals(source.toString(), still["snapshotId"].asText())
        val newer = seedStats(owner.second, listOf(older, newStory) + ties, "2026-02-01", "2026-02-02T16:00:00Z", complete + StatsCell(newStory, "2026-02-02", 11, 7), generation = 2)
        sql.update("UPDATE app.aggregation_coverage SET expires_at=CURRENT_TIMESTAMP(3)+interval '10 minutes' WHERE id=?", source)
        assertEquals(newer.toString(), body(statsHttp(owner.first, lifetimeStatsPath))["snapshotId"].asText())
        assertEquals(source.toString(), body(statsHttp(owner.first, position))["snapshotId"].asText())
        sql.update("UPDATE app.aggregation_story SET title='합성 잘못된 제목' WHERE coverage_id=? AND story_id=?", source, secondTie)
        error(statsHttp(owner.first, position), 503, "STATS_NOT_READY")
        sql.update("UPDATE app.aggregation_story m SET title=r.title FROM app.published_revision r WHERE r.id=m.revision_id AND m.coverage_id=? AND m.story_id=?", source, secondTie)
        sql.update("UPDATE app.story SET author_id=? WHERE id=?", other.second, older)
        error(statsHttp(owner.first, position), 404, "RESOURCE_NOT_FOUND")
    }

    /** 서명 조작과 계정·정렬·한도 혼용을 막으며 후속 조회가 기한을 연장하지 않는다. */
    @Test
    fun storyStatsRejectsForgedAndExpiredLifetimeCursors() {
        val owner = member()
        val other = member()
        val stories = List(3) { statsStory(owner.second, "2026-02-01T01:00:00Z") }
        val source = seedStats(owner.second, stories, "2026-02-01", "2026-02-01T12:00:00Z", stories.map { StatsCell(it, "2026-02-01", 1, 2) })
        val clock = context.getBean(ReadingMembershipClock::class.java)
        val current = Instant.now().truncatedTo(ChronoUnit.MILLIS)
        val signed = token(owner.first, expiresAt = current.plusSeconds(1800))
        try {
            clock.fixed.set(current)
            val first = body(statsHttp(owner.first, "$lifetimeStatsPath?limit=1", signed))
            val cursor = first["nextCursor"].asText()
            val changed = (if (cursor.first() == 'A') 'B' else 'A') + cursor.drop(1)
            for (suffix in listOf("limit=1&cursor=$changed", "limit=2&cursor=$cursor", "sort=reads&limit=1&cursor=$cursor", "cursor=${"a".repeat(4097)}")) {
                error(statsHttp(owner.first, "$lifetimeStatsPath?$suffix", signed), 400, "CURSOR_INVALID")
            }
            error(statsHttp(other.first, "$lifetimeStatsPath?limit=1&cursor=$cursor"), 400, "CURSOR_INVALID")
            clock.fixed.set(current.plusSeconds(899))
            val accepted = body(statsHttp(owner.first, "$lifetimeStatsPath?limit=1&cursor=$cursor", signed))
            val continued = accepted["nextCursor"].asText()
            val late = withMembershipReadPaused("WITH totals AS MATERIALIZED", {
                statsHttp(owner.first, "$lifetimeStatsPath?limit=1&cursor=$continued", signed)
            }) { clock.fixed.set(current.plusSeconds(900)) }
            error(late, 409, "STATS_SNAPSHOT_EXPIRED")
            clock.fixed.set(current)
            sql.update("UPDATE app.aggregation_coverage SET expires_at=? WHERE id=?", java.sql.Timestamp.from(current.plusSeconds(2)), source)
            clock.fixed.set(current.plusSeconds(2))
            error(statsHttp(owner.first, "$lifetimeStatsPath?limit=1&cursor=$cursor", signed), 409, "STATS_SNAPSHOT_EXPIRED")
        } finally {
            clock.fixed.set(null)
        }
    }

    /** 일부 날이 정상이어도 월간 합계나 범위 밖 누적 수치는 안전 정수로 잘라 보내지 않는다. */
    @Test
    fun storyStatsFailsClosedOnUnsafeSums() {
        val owner = member()
        val id = statsStory(owner.second, "2026-02-01T01:00:00Z")
        val safe = 9007199254740991L
        seedStats(
            owner.second,
            listOf(id),
            "2026-02-01",
            "2026-02-02T12:00:00Z",
            listOf(
                StatsCell(id, "2026-02-01", safe, 0),
                StatsCell(id, "2026-02-02", 1, 0),
            ),
        )
        error(statsHttp(owner.first, "$monthlyStatsPath?month=2026-02"), 503, "STATS_UNAVAILABLE")
        error(statsHttp(owner.first, "$lifetimeStatsPath?limit=1"), 503, "STATS_UNAVAILABLE")
    }

    /** 계산 시각에 처음 발행된 글의 양수 셀은 제외하고 검증된 0은 반환한다. */
    @Test
    fun storyStatsRejectsPositiveCountsAtFirstPublicationCut() {
        val owner = member()
        val cutoff = "2026-02-02T12:00:00Z"
        val older = statsStory(owner.second, "2026-02-01T01:00:00Z")
        val latest = statsStory(owner.second, cutoff)
        val report = seedStats(
            owner.second,
            listOf(older, latest),
            "2026-02-01",
            cutoff,
            listOf(StatsCell(older, "2026-02-01", 3, 1), StatsCell(older, "2026-02-02", 1, 2), StatsCell(latest, "2026-02-02", 2, 0)),
        )
        val month = "$monthlyStatsPath?month=2026-02"
        val partial = body(statsHttp(owner.first, month))
        val lifetime = statsHttp(owner.first, lifetimeStatsPath)
        org.junit.jupiter.api.Assertions.assertAll(
            { assertEquals(listOf("2026-02-01"), partial["aggregation"]["completeDates"].map(JsonNode::asText)) },
            { assertTrue(partial["days"][1]["views"].isNull && partial["days"][1]["reads"].isNull) },
            { error(lifetime, 503, "STATS_NOT_READY") },
        )
        sql.update("UPDATE app.story_day_aggregate SET views=0 WHERE coverage_id=? AND story_id=?", report, latest)
        val completed = body(statsHttp(owner.first, month))
        assertEquals(1, completed["days"][1]["views"].intValue())
        assertEquals(2, completed["days"][1]["reads"].intValue())
        assertEquals(0, body(statsHttp(owner.first, lifetimeStatsPath))["stories"][0]["views"].intValue())

        val newAuthor = member()
        val first = statsStory(newAuthor.second, cutoff)
        val firstReport = seedStats(newAuthor.second, listOf(first), "2026-02-02", cutoff, listOf(StatsCell(first, "2026-02-02", 0, 0)))
        sql.update("UPDATE app.measurement_intake_cut SET covered_from=covered_until WHERE coverage_id=?", firstReport)
        val firstDay = body(statsHttp(newAuthor.first, month))["days"][1]
        assertTrue(firstDay["views"].isIntegralNumber && firstDay["reads"].isIntegralNumber)
        assertEquals(0, firstDay["views"].intValue())
        assertEquals(0, firstDay["reads"].intValue())
    }

    /** 스냅샷 중간에 새 글이 발행되어도 확인 중인 읽기에 현재 집합을 섞지 않는다. */
    @Test
    fun storyStatsKeepsOneReadSnapshotAcrossPublication() {
        val owner = member()
        val first = statsStory(owner.second, "2026-02-01T01:00:00Z")
        val report = seedStats(owner.second, listOf(first), "2026-02-01", "2026-02-01T12:00:00Z", listOf(StatsCell(first, "2026-02-01", 2, 1)))
        val result = withMembershipReadPaused("FROM app.aggregation_coverage c", { statsHttp(owner.first, lifetimeStatsPath) }) {
            statsStory(owner.second, "2026-02-01T15:00:00Z")
        }
        assertEquals(report.toString(), body(result)["snapshotId"].asText())
        assertEquals(listOf(first.toString()), body(result)["stories"].map { it["storyId"].asText() })
        error(statsHttp(owner.first, lifetimeStatsPath), 503, "STATS_NOT_READY")
    }

    /** 최대 페이지와 대표 월간 조회의 실제 호출 수 및 계획을 기록한다. */
    @Test
    fun storyStatsMeasuresReadPlansAndDoesNotWrite() {
        val owner = member()
        val ids = List(101) { statsStory(owner.second, "2026-02-01T01:00:00Z") }
        val report = seedStats(owner.second, ids, "2026-02-01", "2026-02-01T12:00:00Z", ids.map { StatsCell(it, "2026-02-01", 1, 0) })
        val captured = java.util.concurrent.ConcurrentHashMap<String, Pair<String, Array<*>>>()
        for ((phase, path) in listOf("monthly" to "$monthlyStatsPath?month=2026-02", "lifetime" to "$lifetimeStatsPath?sort=views&limit=100")) {
            val queries = ReadingJdbcObservation.queries.get()
            val updates = ReadingJdbcObservation.updates.get()
            val batches = ReadingJdbcObservation.batches.get()
            ReadingJdbcObservation.afterSuccessfulQuery.set { statement, args ->
                val query = when {
                    statement.startsWith("WITH dates AS") -> "monthly"
                    statement.startsWith("WITH totals AS MATERIALIZED") -> "lifetime"
                    statement.startsWith("WITH current_stories AS MATERIALIZED") -> "scope"
                    statement.contains("FROM app.aggregation_coverage c") -> "coverage"
                    else -> null
                }
                if (query != null) captured[query] = statement to (args.last() as Array<*>)
            }
            val response = try {
                statsHttp(owner.first, path)
            } finally {
                ReadingJdbcObservation.afterSuccessfulQuery.set(null)
            }
            val value = body(response)
            if (phase == "monthly") {
                assertEquals(101, value["views"].asInt())
            } else {
                assertEquals(100, value["stories"].size())
                assertTrue(value["nextCursor"].isTextual)
            }
            assertEquals(4, ReadingJdbcObservation.queries.get() - queries)
            assertEquals(0, ReadingJdbcObservation.updates.get() - updates)
            assertEquals(0, ReadingJdbcObservation.batches.get() - batches)
            println("Story stats JDBC phase=$phase queries=4 writes=0 bytes=${response.body().encodeToByteArray().size}")
        }
        assertEquals(4, captured.size)
        for ((label, input) in captured.toSortedMap()) {
            val plan = membershipPlan(input, readOnly = true)
            assertTrue(plan["Actual Rows"].asInt() > 0)
            println("Story stats $label plan $plan")
        }
        assertEquals(101, count("app.story_day_aggregate", "coverage_id", report))
        assertEquals(1, count("app.aggregation_coverage", "user_id", owner.second))
        assertEquals(0, count("app.measurement_receipt", "author_id", owner.second))
        assertEquals(0, count("app.recognized_measurement", "author_id", owner.second))
    }

    /** 발행된 작성 글만 기존 Story 제약을 통해 만든다. */
    private fun statsStory(owner: UUID, published: String, visibility: String = "public"): UUID {
        val title = "합성 글"
        val document = """{"schemaVersion":3,"version":0,"title":"합성 글","body":"합성 본문","blocks":["paragraph"],"marks":[],"images":[],"mentions":[]}"""
        val id = story(owner, kind = "written", payload = document, title = title, visibility = visibility).first
        sql.update("UPDATE app.story SET published_at=? WHERE id=?", java.sql.Timestamp.from(Instant.parse(published)), id)
        return id
    }

    /** 합성 완료 셀의 두 값과 미완료 셀을 같은 입력에 넣는다. */
    private data class StatsCell(val story: UUID, val day: String, val views: Long?, val reads: Long?)

    /** 기존 DDL에서 공개한 세대와 근거를 합성하며 집계 제품 작업은 실행하지 않는다. */
    private fun seedStats(owner: UUID, articles: List<UUID>, start: String, asOf: String, cells: List<StatsCell>, generation: Int = 1, sealed: Boolean = true): UUID {
        val id = UUID.randomUUID()
        val at = java.sql.Timestamp.from(Instant.parse(asOf))
        val startDate = java.time.LocalDate.parse(start)
        val end = Instant.parse(asOf).atOffset(ZoneOffset.UTC).toLocalDate().plusDays(1)
        val ids = articles.joinToString(",", "{", "}")
        val fingerprint = checkNotNull(
            sql.queryForObject(
                "SELECT coalesce(jsonb_agg(jsonb_build_array(id,author_id,current_revision_id,published_at,visibility) ORDER BY id)::text,'[]') FROM app.story WHERE id=ANY(?::uuid[])",
                String::class.java,
                ids,
            ),
        )
        val hash = java.security.MessageDigest.getInstance("SHA-256").digest(fingerprint.encodeToByteArray())
        val expected = checkNotNull(sql.queryForObject("SELECT coalesce(sum(?::date-(published_at AT TIME ZONE 'UTC')::date),0) FROM app.story WHERE id=ANY(?::uuid[])", Long::class.java, end, ids))
        db.runtime.connection.use { c ->
            c.autoCommit = false
            c.prepareStatement(
                """INSERT INTO app.aggregation_coverage(id,user_id,generation,state,policy_version,as_of,start_date,end_date_exclusive,source_watermark,story_set_hash,story_count,expected_cell_count,complete_cell_count,published_at)
                    VALUES(?,?,?,'ready',?,?,?,?,0,?,?,?,?,?)""",
            ).use { p ->
                listOf(id, owner, generation, statsPolicy, at, startDate, end, hash, articles.size, expected, cells.count { it.views != null }, at).forEachIndexed { i, arg -> p.setObject(i + 1, arg) }
                check(p.executeUpdate() == 1)
            }
            c.prepareStatement(
                """INSERT INTO app.aggregation_story(coverage_id,story_id,revision_id,title,published_at,unlisted)
                    SELECT ?,s.id,s.current_revision_id,r.title,s.published_at,s.visibility='unlisted'
                    FROM app.story s JOIN app.published_revision r ON r.id=s.current_revision_id WHERE s.id=ANY(?::uuid[])""",
            ).use { p ->
                p.setObject(1, id)
                p.setString(2, ids)
                check(p.executeUpdate() == articles.size)
            }
            c.prepareStatement("INSERT INTO app.story_day_aggregate(coverage_id,story_id,utc_date,views,reads,complete) VALUES(?,?,?,?,?,?)").use { p ->
                for (cell in cells) {
                    listOf(id, cell.story, java.time.LocalDate.parse(cell.day), cell.views, cell.reads, cell.views != null).forEachIndexed { i, arg -> p.setObject(i + 1, arg) }
                    p.addBatch()
                }
                p.executeBatch()
            }
            if (sealed) {
                c.prepareStatement("INSERT INTO app.measurement_author_state(author_id) VALUES(?) ON CONFLICT DO NOTHING").use { p ->
                    p.setObject(1, owner)
                    p.executeUpdate()
                }
                c.prepareStatement(
                    """INSERT INTO app.measurement_intake_cut(coverage_id,author_id,intake_watermark,covered_from,covered_until,collector_version,collector_evidence_hash,pending_count,quarantined_count,gap_count,sealed_at,created_at)
                        VALUES(?,?,0,?,?,'synthetic',decode(repeat('ab',32),'hex'),0,0,0,?,?)""",
                ).use { p ->
                    listOf(id, owner, java.sql.Timestamp.from(startDate.atStartOfDay().toInstant(ZoneOffset.UTC)), at, at, at).forEachIndexed { i, arg -> p.setObject(i + 1, arg) }
                    check(p.executeUpdate() == 1)
                }
            }
            c.commit()
        }
        return id
    }

    /** 실제 Spring HTTP 결과를 모으되 서명 커서 원문은 검증 자료에 담지 않는다. */
    private fun statsHttp(subject: UUID, path: String, signed: String = token(subject), withBody: Boolean = false): HttpResponse<String> {
        val request = HttpRequest.newBuilder(URI("http://127.0.0.1:$port$path")).timeout(java.time.Duration.ofSeconds(15))
        if (signed.isNotEmpty()) request.header("Authorization", "Bearer $signed")
        if (withBody) request.header("Content-Type", "application/json").method("GET", HttpRequest.BodyPublishers.ofString("{}")) else request.GET()
        val response = client.send(request.build(), HttpResponse.BodyHandlers.ofString())
        val sample = mapper.readTree(response.body()) as ObjectNode
        if (sample["nextCursor"]?.isTextual == true) sample.put("nextCursor", "synthetic")
        observations.add(mapOf("path" to path.substringBefore('?'), "method" to "get", "status" to response.statusCode(), "request" to null, "response" to sample))
        return response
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
        assertEquals(115, mappings.size)
        assertEquals(115, mappings.toSet().size)
        val specification = mapper.readTree(java.nio.file.Path.of(System.getProperty("project.root")).parent.resolve("AGENT/DESIGN/DB_API_INTEGRATION/openapi/openapi.json").toFile())
        val methods = setOf("get", "post", "put", "delete", "patch", "head", "options")
        val contracted = specification["paths"].properties().asSequence().flatMap { (path, item) ->
            item.fieldNames().asSequence().filter { it in methods }.map { it.uppercase(java.util.Locale.ROOT) to path }
        }.toSet()
        assertEquals(contracted, mappings.toSet(), "Every contract method and path must be registered exactly")
        assertTrue("POST" to measurementPath in mappings)
        assertTrue(mappings.containsAll(listOf("GET" to monthlyStatsPath, "GET" to lifetimeStatsPath)))
        assertTrue(mappings.containsAll(listOf("GET" to digestPath, "GET" to "$digestPath/{issueId}")))
        assertTrue(mappings.containsAll(listOf("GET" to "/v1/me/notifications", "GET" to "/v1/me/notifications/{notificationId}/destination", "PUT" to "/v1/me/notifications/{notificationId}/read")))
        assertTrue(mappings.containsAll(listOf("GET" to preferencesPath, "PUT" to "$preferencesPath/{field}")))
        assertTrue(listOf("GET", "PUT", "DELETE").all { it to "$devicePath/{installationId}" in mappings })
        assertTrue(mappings.containsAll(listOf("GET" to offlineManifestPath, "GET" to offlinePackagePath)))
        assertTrue(mappings.contains("GET" to voicePath))
        assertTrue(mappings.containsAll(listOf("POST" to audioPath, "GET" to "$audioPath/{preparationId}")))
        assertTrue(mappings.containsAll(listOf("POST" to appleEvents, "POST" to googleEvents)))
        assertTrue(mappings.contains("POST" to purchasePath))
        assertTrue(mappings.containsAll(listOf("POST" to reconcilePath, "GET" to "$reconcilePath/{reconciliationId}")))
        assertTrue(mappings.contains("GET" to "/v1/membership/offers"))
        assertTrue(mappings.contains("GET" to "/v1/me/membership"))
        assertTrue(mappings.contains("POST" to "/v1/share-addresses/query"))
        assertTrue(mappings.contains("POST" to "/v1/stories/{storyId}/friend-links"))
        assertTrue(mappings.contains("POST" to "/v1/share-links/resolve"))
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
    private fun story(author: UUID, kind: String = "reference", payload: String = """{"blocks":[{"kind":"text","text":"본문","bold":false,"highlight":null}]}""", presentation: String = """{"bodyCoverage":"captured"}""", personal: Boolean = true, visibility: String = "public", memberOnly: Boolean = false, title: String = "제목"): Pair<UUID, UUID> {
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
            c.prepareStatement("INSERT INTO app.published_revision(id,story_id,kind,title,payload,presentation,content_hash,reading_minutes,personal_passage_enabled) VALUES(?,?,?,?,?::jsonb,?::jsonb,decode(repeat('00',32),'hex'),1,?)").use { p ->
                p.setObject(1, revision)
                p.setObject(2, id)
                p.setString(3, kind)
                p.setString(4, title)
                p.setString(5, payload)
                p.setString(6, presentation)
                p.setBoolean(7, personal)
                p.executeUpdate()
            }
            c.commit()
        }
        return id to revision
    }

    /** 동일 격리 DB에 서버 표시 설정만 바꾸어 제품 HTTP 분기를 시험한다. */
    private fun launch(withFriendKeys: Boolean = true, origin: String? = "https://share.example.test", issuingKey: String = "test", allowedOrigin: String? = null, membershipAppleApp: String? = "synthetic.app", voiceProperties: Map<String, String> = emptyMap()) {
        val properties = db.runtimeProperties()
        context = SpringApplicationBuilder(ReadingTestApplication::class.java, ReadingMembershipTimeConfiguration::class.java, ReadingAudioTestConfiguration::class.java).profiles("test").properties(
            mapOf(
                "server.port" to "0", "server.address" to "127.0.0.1", "spring.main.banner-mode" to "off",
                "app.database.url" to properties.url, "app.database.username" to properties.username, "app.database.password" to properties.password,
                "app.auth.issuer" to issuer, "app.auth.jwks" to "$issuer/keys", "app.auth.audience" to "authenticated", "app.auth.algorithms" to "RS256",
                "app.pagination.signing-key" to java.util.Base64.getEncoder().encodeToString(java.security.SecureRandom().generateSeed(32)),
                "app.story-stats.story-day-policy-versions[0]" to statsPolicy,
                "app.measurement.signing-key" to Base64.getEncoder().encodeToString(java.security.SecureRandom().generateSeed(32)),
                "app.measurement.scope-key" to Base64.getEncoder().encodeToString(java.security.SecureRandom().generateSeed(32)),
                "app.notification-device.environment" to "production",
                "app.notification-device.keys.1" to deviceKey,
                "app.notification-device.token-lookup-key" to deviceLookupKey,
                "app.notification-device.local-challenge-endpoint" to "http://127.0.0.1:${authServer.address.port}/--/api/v2/push/send",
                "app.reading.bundle-keys" to "synthetic/cover,synthetic/avatar",
                "app.membership.store.google-app-identifier" to "synthetic.google",
                "app.membership.google-push.local-origin" to "http://127.0.0.1:${authServer.address.port}",
                "app.membership.google-push.audience" to pushAudience,
                "app.membership.google-push.email" to pushAccount,
                "app.membership.google-push.subscription" to pushSubscription,
                "app.auth.read-timeout-millis" to "1000", "app.auth-user.publishable-key" to "sb_publishable_synthetic",
            ).plus(storeFixture.properties()).plus(voiceProperties).let { if (origin == null) it else it + ("app.sharing.origin" to origin) }
                .let { if (allowedOrigin == null) it else it + ("app.sharing.allowed-origins" to allowedOrigin) }
                .let { if (membershipAppleApp == null) it else it + ("app.membership.store.apple-app-identifier" to membershipAppleApp) }
                .let { if (withFriendKeys) it + mapOf("app.friend-links.issuing-key-id" to issuingKey, "app.friend-links.keys.test" to java.util.Base64.getEncoder().encodeToString(friendKey), "app.friend-links.keys.rotated" to java.util.Base64.getEncoder().encodeToString(rotatedKey)) else it },
        ).run("--server.port=0", "--server.address=127.0.0.1") as ServletWebServerApplicationContext
        port = context.webServer.port
        val protocol = (context.webServer as org.springframework.boot.web.embedded.tomcat.TomcatWebServer).tomcat.connector.protocolHandler as org.apache.coyote.AbstractProtocol<*>
        assertEquals("127.0.0.1", protocol.address.hostAddress)
        assertEquals(port, protocol.localPort)
        assertEquals("0", context.environment.getProperty("server.port"))
        assertEquals("127.0.0.1", context.environment.getProperty("server.address"))
        println("Reading fixture endpoints: Spring=127.0.0.1:$port Auth/JWKS=127.0.0.1:${authServer.address.port} Store=127.0.0.1:${storeFixture.port} Audio=${audioFixture.origin}")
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
    private fun token(subject: UUID, kind: String = "valid", session: UUID = sessions.computeIfAbsent(subject) { UUID.randomUUID() }, expiresAt: Instant = Instant.now().plusSeconds(180)): String {
        val claims = JWTClaimsSet.Builder().subject(subject.toString()).issuer(issuer).audience("authenticated").expirationTime(Date.from(expiresAt)).claim(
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
        val method = if (input == null) {
            "GET"
        } else if (path.substringBefore('?') in setOf(purchasePath, reconcilePath, audioPath, measurementPath) || path.startsWith("$purchasePath/") || path.startsWith("/v1/provider-events/") || path.endsWith("/transitions") || path.endsWith("/friend-links") || path.startsWith("/v1/share-addresses/") || path.startsWith("/v1/share-links/")) {
            "POST"
        } else {
            "PUT"
        }
        if (input == null) request.GET() else request.header("Content-Type", "application/json").method(method, HttpRequest.BodyPublishers.ofString(input))
        val response = client.send(request.build(), HttpResponse.BodyHandlers.ofString())
        val sample = mapper.readTree(response.body())
        if (sample["readerContext"]?.isTextual == true) (sample as ObjectNode).put("readerContext", "synthetic-redacted")
        observations.add(
            mapOf(
                "path" to when {
                    path.startsWith("$purchasePath/") && path.substringBefore('?').endsWith("/verification") -> "$purchasePath/{purchaseOperationId}/verification"
                    path.startsWith("$purchasePath/") -> "$purchasePath/{purchaseOperationId}"
                    path.startsWith("$reconcilePath/") -> "$reconcilePath/{reconciliationId}"
                    path.startsWith("$preferencesPath/") -> "$preferencesPath/{field}"
                    path.startsWith("$audioPath/") -> "$audioPath/{preparationId}"
                    path.endsWith("/friend-links") -> "/v1/stories/{storyId}/friend-links"
                    path.substringBefore('?').endsWith("/related-stories") -> "/v1/stories/{storyId}/related-stories"
                    path.contains("/explanations/") -> "/v1/stories/{storyId}/explanations/{level}"
                    path.startsWith("/v1/stories/") -> "/v1/stories/{storyId}"
                    path.startsWith("/v1/assets/") -> "/v1/assets/{assetId}/access"
                    path.startsWith("/v1/identities/") -> "/v1/identities/{kind}/{identityId}"
                    path.startsWith("/v1/topics/") -> "/v1/topics/{topicId}"
                    path.startsWith("/v1/lists/") -> "/v1/lists/{listId}"
                    path.startsWith("/v1/me/library-scopes/") -> "/v1/me/library-scopes/{scopeId}"
                    path.startsWith("/v1/me/hidden-stories/") -> "/v1/me/hidden-stories/{storyId}"
                    path.startsWith("/v1/me/follows/") -> "/v1/me/follows/{kind}/{targetId}"
                    path.startsWith("/v1/me/writer-email-subscriptions/") -> "/v1/me/writer-email-subscriptions/{writerId}"
                    path.startsWith("/v1/me/mutes/") -> "/v1/me/mutes/{kind}/{targetId}"
                    path.startsWith("/v1/me/blocks/") -> "/v1/me/blocks/{writerId}"
                    else -> path.substringBefore('?')
                },
                "method" to method.lowercase(),
                "status" to response.statusCode(),
                "request" to observedRequest(path.substringBefore('?'), input, response.statusCode()),
                "response" to sample,
            ),
        )
        return response
    }

    /** 공급자 표본의 envelope를 보존하고 JWS·토큰이 든 data는 스키마 검사용 값으로 바꾼다. */
    private fun observedRequest(path: String, input: String?, status: Int): JsonNode? {
        if (path == measurementPath) {
            return if (status == 202) (mapper.readTree(input) as ObjectNode).put("readerContext", "synthetic-redacted") else null
        }
        val parsed = input?.let { runCatching { mapper.readTree(it) }.getOrNull() }
        if (path !in setOf(appleEvents, googleEvents)) return parsed
        if (status != 200) return null
        val wrapper = parsed as ObjectNode
        if (path == appleEvents) wrapper.put("signedPayload", "synthetic-redacted") else (wrapper["message"] as ObjectNode).put("data", "e30=")
        return wrapper
    }

    /** 일반 주소 요청에는 서버가 확인할 대상과 구절만 넣는다. */
    private fun shareInput(kind: String, id: UUID, passage: String = "null"): String = """{"target":{"kind":"$kind","id":"$id"},"passage":$passage}"""

    /** 공유 POST를 실제 서버로 보내고 고정 경로로만 관측한다. */
    private fun shareCall(path: String, input: String, subject: UUID? = null): HttpResponse<String> = call(subject ?: UUID.randomUUID(), path, input, subject?.let { token(it) } ?: "")

    /** 발급 명령은 조회와 달리 같은 operation을 원래 Story에 결속한다. */
    private fun grantCall(id: UUID, operation: UUID, subject: UUID? = null): HttpResponse<String> = shareCall("/v1/stories/$id/friend-links", """{"operationId":"$operation"}""", subject)

    /** 공급받은 전체 링크는 쿼리스트링 대신 JSON의 문자열 값에 넣는다. */
    private fun resolveInput(url: String): String = mapper.createObjectNode().put("url", url).toString()

    /** 공개 해석 요청은 같은 프로필의 현재 세션을 선택적으로 사용한다. */
    private fun resolveShare(url: String, subject: UUID? = null): HttpResponse<String> = shareCall("/v1/share-links/resolve", resolveInput(url), subject)

    /** 공급자에 접속하지 않고 고정된 검증 근거·현재 구간·버전을 같은 계정에 조합한다. */
    private fun shareEntitlement(actor: UUID, tier: String, environment: String = "production", provider: String = "apple"): UUID {
        val offer = UUID.randomUUID()
        val subscription = UUID.randomUUID()
        val proof = UUID.randomUUID()
        val binding = UUID.randomUUID()
        val app = if (provider == "apple") "synthetic.app" else "synthetic.google"
        sql.update("INSERT INTO app.membership_account(user_id,apple_account_token,google_account_id,entitlement_version) VALUES(?,?,?,7) ON CONFLICT(user_id) DO NOTHING", actor, binding, binding.toString().replace("-", "") + "b".repeat(11))
        sql.update("INSERT INTO app.product_offer(id,provider,environment,app_identifier,product_id,tier,period,base_plan_id,subscription_group_id,configuration_ref) VALUES(?,?,?,?,?,?,'monthly',?,?,'synthetic')", offer, provider, environment, app, offer.toString(), tier, "base".takeIf { provider == "google" }, "group".takeIf { provider == "apple" })
        sql.update("INSERT INTO app.subscription(id,user_id,provider,environment,app_identifier,provider_key_digest,provider_key_ciphertext,provider_state,normalized_state,snapshot_digest,verified_at) VALUES(?,?,?,?,?,decode(replace(?,'-','')||repeat('00',16),'hex'),decode('00','hex'),'synthetic','active',decode(replace(?,'-','')||repeat('00',16),'hex'),CURRENT_TIMESTAMP)", subscription, actor, provider, environment, app, subscription.toString(), subscription.toString())
        sql.update("INSERT INTO app.verified_transaction(id,user_id,subscription_id,provider,environment,provider_transaction_id,offer_id,period_start,period_end,evidence_digest,first_verified_at,last_verified_at) VALUES(?,?,?,?,?,?,?,CURRENT_TIMESTAMP-interval '1 day',CURRENT_TIMESTAMP+interval '1 day',decode(repeat('00',32),'hex'),CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)", proof, actor, subscription, provider, environment, proof.toString(), offer)
        sql.update("INSERT INTO app.subscription_item(subscription_id,offer_id,item_role,access_from,access_until,proof_transaction_id) SELECT ?,?,'current',period_start,period_end,id FROM app.verified_transaction WHERE id=?", subscription, offer, proof)
        return subscription
    }

    /** 정상 응답 헤더를 확인한 뒤 업무 JSON을 읽는다. */
    private fun body(response: HttpResponse<String>): JsonNode {
        assertEquals(200, response.statusCode(), response.body())
        assertEquals("private, no-store", response.headers().firstValue("Cache-Control").orElse(""))
        return mapper.readTree(response.body())
    }

    /** 오류 본문과 요청 식별자·캐시 헤더·안전한 메시지를 실제 HTTP에서 검사한다. */
    private fun error(response: HttpResponse<String>, status: Int, code: String, retryAfter: String? = null) {
        assertEquals(status, response.statusCode(), "Expected safe API error $code")
        val value = mapper.readTree(response.body())
        assertEquals(code, value["code"].asText())
        assertEquals(response.headers().firstValue("X-Request-Id").orElse(""), value["requestId"].asText())
        assertEquals("private, no-store", response.headers().firstValue("Cache-Control").orElse(""))
        assertTrue(value["fieldErrors"].isArray)
        assertFalse(response.body().contains("current@example.test"))
        assertFalse(Regex("""\bSELECT\s+""", RegexOption.IGNORE_CASE).containsMatchIn(response.body()))
        assertEquals(retryAfter, response.headers().firstValue("Retry-After").orElse(null))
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
@ComponentScan("com.kostolany.server.analytics", "com.kostolany.server.collections", "com.kostolany.server.reading", "com.kostolany.server.sharing", "com.kostolany.server.content", "com.kostolany.server.account", "com.kostolany.server.assets", "com.kostolany.server.library", "com.kostolany.server.shared", "com.kostolany.server.catalog", "com.kostolany.server.community", "com.kostolany.server.discovery", "com.kostolany.server.membership", "com.kostolany.server.onboarding", "com.kostolany.server.media", "com.kostolany.server.notification")
@ConfigurationPropertiesScan("com.kostolany.server.analytics", "com.kostolany.server.collections", "com.kostolany.server.reading", "com.kostolany.server.sharing", "com.kostolany.server.account", "com.kostolany.server.shared", "com.kostolany.server.onboarding", "com.kostolany.server.media", "com.kostolany.server.notification")
class ReadingTestApplication

/** 멤버십 읽기 시험에만 시각 제어를 등록해 공용 시험 설정을 유지한다. */
@org.springframework.boot.test.context.TestConfiguration(proxyBeanMethods = false)
class ReadingMembershipTimeConfiguration {
    /** 실제 HTTP 흐름에서 밀리초 경계를 고정할 수 있는 시험 시계다. */
    @org.springframework.context.annotation.Bean
    @org.springframework.context.annotation.Primary
    fun readingMembershipClock(): ReadingMembershipClock = ReadingMembershipClock()

    /** 합성 후보 정책은 이 시험 서버에서만 명시적으로 켤 수 있다. */
    @org.springframework.context.annotation.Bean
    internal fun readingMeasurementFixture() = ReadingMeasurementFixture()
}

/** 실제 배포 값을 가정하지 않고 시험의 접수 가능 구간만 고정한다. */
internal class ReadingMeasurementFixture : MeasurementIntakePolicy {
    val enabled = java.util.concurrent.atomic.AtomicBoolean()

    /** 검증을 위해 명시적으로 켠 경우에만 합성 정책을 제공한다. */
    override fun active(): MeasurementAdmission? = if (enabled.get()) MeasurementAdmission("synthetic-admission-v1", Duration.ofSeconds(120), Duration.ofSeconds(90), Duration.ofSeconds(2)) else null
}

/** 일반 시험에는 시스템 시각을 주고 경계 검증에서만 동일한 시각을 고정한다. */
class ReadingMembershipClock(
    val fixed: java.util.concurrent.atomic.AtomicReference<Instant?> = java.util.concurrent.atomic.AtomicReference(),
    private val timeZone: ZoneId = ZoneOffset.UTC,
) : Clock() {
    /** 변환에 사용할 시계의 시간대를 제공한다. */
    override fun getZone(): ZoneId = timeZone

    /** 같은 시각 제어점을 보존하고 다른 시간대로 투영한다. */
    override fun withZone(zone: ZoneId): Clock = ReadingMembershipClock(fixed, zone)

    /** 고정 경계가 없는 요청은 실제 서버 시각을 사용한다. */
    override fun instant(): Instant = fixed.get() ?: Instant.now()
}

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
