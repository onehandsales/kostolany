package com.kostolany.server.membership.infrastructure

import com.kostolany.server.membership.application.MembershipStoreProperties
import com.kostolany.server.membership.application.StorePlan
import com.kostolany.server.membership.application.StoreScope
import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.shared.api.RetryHint
import org.springframework.http.HttpStatus
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.sql.ResultSet
import java.sql.Timestamp
import java.time.Instant
import java.util.UUID

/** 작업용 키는 업무 원문 없이 내부 의도와 계정을 식별한다. */
internal data class PurchaseWorkKey(val actor: UUID, val id: UUID)

/** 구매 준비에서 확정한 상품과 검증 상태를 같은 의도에서 읽는다. */
internal class PurchaseWork(
    val key: PurchaseWorkKey,
    val offer: UUID,
    val scope: StoreScope,
    val plan: StorePlan,
    val state: String,
    val version: Long,
    val digest: ByteArray?,
    val encrypted: ByteArray?,
    val attempts: Int,
    val due: Instant?,
    val lease: UUID?,
    val subscription: UUID?,
    val scheduledAt: Instant?,
    val createdAt: Instant,
    val lastError: String?,
)

/** 외부 조회 중에는 잠금을 놓고 같은 세대와 토큰에서만 결과를 반영한다. */
internal data class VerificationLease(val token: UUID, val generation: Long, val until: Instant)

/** 계정 비교와 작업 세대에 필요한 DB 원본이며 응답으로 반환하지 않는다. */
internal class VerificationAccount(
    val apple: UUID,
    val google: String,
    val version: Long,
    val generation: Long,
    val claimed: Long?,
    val token: UUID?,
    val until: Instant?,
)

/** Google 확인 대상은 이미 제공한 구독에 연결된 파일 없는 업무 원본이다. */
internal class AcknowledgementWork(
    val key: PurchaseWorkKey,
    val scope: StoreScope,
    val encrypted: ByteArray,
    val product: String,
    val attempts: Int,
    val due: Instant,
    val deadline: Instant?,
)

/** 구매 의도와 계정의 처리 세대를 기존 작업 열로 관리한다. */
@Repository
internal class PurchaseWorkRepository(private val jdbc: JdbcTemplate, private val settings: MembershipStoreProperties) {
    /** 한 계정의 공급자 응답을 적용하는 작업끼리 DB 행에서 직렬화한다. */
    fun account(actor: UUID): VerificationAccount? = jdbc.query(
        "SELECT * FROM app.membership_account WHERE user_id=? FOR NO KEY UPDATE",
        { r, _ -> VerificationAccount(r.uuid("apple_account_token")!!, r.getString("google_account_id"), r.getLong("entitlement_version"), r.getLong("requested_generation"), r.getObject("claimed_generation", Long::class.javaObjectType), r.uuid("lease_token"), r.instant("lease_until")) },
        actor,
    ).singleOrNull()

    /** 원래 계정·상품 범위를 적용하고 필요한 경우에만 구매 의도 행을 잠근다. */
    fun work(key: PurchaseWorkKey, lock: Boolean): PurchaseWork? = jdbc.query(
        """
        SELECT p.*,o.provider,o.environment,o.app_identifier,o.product_id,o.base_plan_id,o.store_offer_id,o.subscription_group_id,i.effective_at
        FROM app.purchase_operation p JOIN app.product_offer o ON o.id=p.offer_id
        LEFT JOIN app.subscription_item i ON i.subscription_id=p.subscription_id AND i.offer_id=p.offer_id AND i.item_role='scheduled' AND p.state='scheduled'
        WHERE p.user_id=? AND p.id=?
        """.trimIndent() + if (lock) " FOR NO KEY UPDATE OF p" else "",
        { r, _ ->
            PurchaseWork(
                key, r.uuid("offer_id")!!, r.scope(), r.plan(), r.getString("state"), r.getLong("version"),
                r.getBytes("proof_digest"), r.getBytes("proof_ciphertext"), r.getInt("attempts"), r.instant("next_attempt_at"), r.uuid("lease_token"),
                r.uuid("subscription_id"), r.instant("effective_at"), checkNotNull(r.instant("created_at")), r.getString("last_error_code"),
            )
        },
        key.actor,
        key.id,
    ).singleOrNull()

    /** 최초 증거 접수와 새 요청 세대를 같은 거래에서 저장한다. */
    fun receive(work: PurchaseWork, account: VerificationAccount, digest: ByteArray, cipher: ByteArray, now: Instant) {
        check(
            jdbc.update(
                "UPDATE app.purchase_operation SET state='verifying',proof_digest=?,proof_ciphertext=?,version=?,next_attempt_at=?,updated_at=? WHERE user_id=? AND id=? AND proof_digest IS NULL",
                digest,
                cipher,
                increment(work.version),
                now.sql(),
                now.sql(),
                work.key.actor,
                work.key.id,
            ) == 1,
        )
        requestVerification(work.key.actor, account.generation, now)
    }

    /** 구매와 복원의 새 증거가 이전 작업 결과를 무효화하도록 계정 세대를 올린다. */
    fun requestVerification(actor: UUID, generation: Long, now: Instant) {
        check(
            jdbc.update(
                "UPDATE app.membership_account SET requested_generation=?,updated_at=? WHERE user_id=?",
                increment(generation),
                now.sql(),
                actor,
            ) == 1,
        )
    }

    /** 작업 인덱스에서 아직 임대되지 않은 구매 의도 후보를 제한하여 읽는다. */
    fun duePurchases(): List<PurchaseWorkKey> = jdbc.query(
        """
        SELECT p.user_id,p.id FROM app.purchase_operation p
        JOIN app.product_offer o ON o.id=p.offer_id
        JOIN app.membership_account a ON a.user_id=p.user_id
        WHERE p.next_attempt_at<=CURRENT_TIMESTAMP AND p.proof_ciphertext IS NOT NULL
          AND p.state IN ('verifying','pending','unknown','scheduled')
          AND (a.lease_until IS NULL OR a.lease_until<=CURRENT_TIMESTAMP)
          AND o.environment=? AND ((o.provider='apple' AND o.app_identifier=?) OR (o.provider='google' AND o.app_identifier=?))
        ORDER BY p.next_attempt_at,p.id LIMIT 24
        """.trimIndent(),
        { r, _ -> PurchaseWorkKey(r.uuid("user_id")!!, r.uuid("id")!!) },
        settings.checked().environment,
        settings.appleAppIdentifier,
        settings.googleAppIdentifier,
    )

    /** 버전 상한의 의도는 원문과 공개 상태를 보존하고 후보 창 밖에서 운영 확인을 기다린다. */
    fun parkVersionExhausted(work: PurchaseWork, now: Instant) {
        check(
            jdbc.update(
                "UPDATE app.purchase_operation SET next_attempt_at=NULL,lease_token=NULL,lease_until=NULL,last_error_code='VERSION_EXHAUSTED',updated_at=? WHERE id=? AND user_id=? AND version=?",
                now.sql(),
                work.key.id,
                work.key.actor,
                MAX_MEMBERSHIP_VERSION,
            ) == 1,
        )
    }

    /** 공급자 호출 전에 기존 계정 세대와 작업 임대를 영속적으로 확보한다. */
    fun claim(key: PurchaseWorkKey, account: VerificationAccount, now: Instant): VerificationLease = VerificationLease(UUID.randomUUID(), account.generation, now.plusSeconds(60)).also { lease ->
        check(
            jdbc.update(
                "UPDATE app.membership_account SET claimed_generation=?,lease_token=?,lease_until=?,updated_at=? WHERE user_id=?",
                lease.generation,
                lease.token,
                lease.until.sql(),
                now.sql(),
                key.actor,
            ) == 1,
        )
    }

    /** 이 의도의 시도 횟수와 복구 가능 시각을 임대의 일부로 저장한다. */
    fun markPurchaseClaim(work: PurchaseWork, lease: VerificationLease, now: Instant) {
        check(
            jdbc.update(
                "UPDATE app.purchase_operation SET attempts=least(attempts::bigint+1,2147483647),lease_token=?,lease_until=?,next_attempt_at=?,updated_at=? WHERE id=? AND user_id=?",
                lease.token,
                lease.until.sql(),
                lease.until.sql(),
                now.sql(),
                work.key.id,
                work.key.actor,
            ) == 1,
        )
    }

    /** 결과 기록 실패가 없을 때만 현재 작업 상태와 복구 근거를 바꾼다. */
    fun finishPurchase(
        work: PurchaseWork,
        state: String,
        subscription: UUID?,
        transaction: LedgerTransaction?,
        rejection: String?,
        diagnostic: String?,
        due: Instant?,
        now: Instant,
        scheduledAt: Instant? = work.scheduledAt,
        attempts: Int? = null,
    ) {
        val changed = work.state != state || (work.due == null) != (due == null) ||
            (state == "scheduled" && (work.subscription != subscription || work.scheduledAt != scheduledAt))
        val version = if (changed) increment(work.version) else work.version
        check(
            jdbc.update(
                """
            UPDATE app.purchase_operation SET state=?,version=?,subscription_id=?,result_transaction_id=?,confirmed_at=?,rejection_code=?,
                last_error_code=?,next_attempt_at=?,attempts=coalesce(?,attempts),lease_token=NULL,lease_until=NULL,
                proof_ciphertext=CASE WHEN ? IN ('confirmed','rejected') THEN NULL ELSE proof_ciphertext END,updated_at=?
            WHERE id=? AND user_id=?
                """.trimIndent(),
                state, version, subscription, transaction?.id, transaction?.confirmed?.sql(), rejection, diagnostic, due?.sql(), attempts, state, now.sql(), work.key.id, work.key.actor,
            ) == 1,
        )
    }

    /** 새 세대가 들어온 작업의 원문은 보존하고 다시 조회할 수 있게 한다. */
    fun abandon(work: PurchaseWork, now: Instant) {
        jdbc.update(
            "UPDATE app.purchase_operation SET lease_token=NULL,lease_until=NULL,next_attempt_at=?,updated_at=? WHERE id=? AND user_id=?",
            now.sql(),
            now.sql(),
            work.key.id,
            work.key.actor,
        )
    }

    /** 같은 토큰의 임대만 해제하고 실제 검증 변화가 있을 때만 자격 버전을 바꾼다. */
    fun release(actor: UUID, lease: VerificationLease, now: Instant, advance: Boolean, changed: Boolean = false, observed: Boolean = false) {
        check(
            jdbc.update(
                """
            UPDATE app.membership_account SET lease_token=NULL,lease_until=NULL,claimed_generation=NULL,
              completed_generation=CASE WHEN ? THEN greatest(completed_generation,?) ELSE completed_generation END,
              entitlement_version=entitlement_version+CASE WHEN ? THEN 1 ELSE 0 END,
              last_verified_at=CASE WHEN ? THEN ? ELSE last_verified_at END,updated_at=?
            WHERE user_id=? AND lease_token=? AND (NOT ? OR entitlement_version<9007199254740991)
                """.trimIndent(),
                advance, lease.generation, changed, observed, now.sql(), now.sql(), actor, lease.token, changed,
            ) == 1,
        ) { "Membership lease or entitlement version exhausted" }
    }

    /** 이미 확정하여 제공한 Google 구독의 확인 대기 후보만 찾는다. */
    fun dueAcknowledgements(): List<PurchaseWorkKey> = jdbc.query(
        """
        SELECT s.user_id,s.id FROM app.subscription s JOIN app.membership_account a ON a.user_id=s.user_id
        WHERE s.provider='google' AND s.environment=? AND s.app_identifier=?
          AND s.ack_state IN ('pending','unknown') AND s.ack_next_at<=CURRENT_TIMESTAMP
          AND (a.lease_until IS NULL OR a.lease_until<=CURRENT_TIMESTAMP)
        ORDER BY s.ack_next_at,s.id LIMIT 24
        """.trimIndent(),
        { r, _ -> PurchaseWorkKey(r.uuid("user_id")!!, r.uuid("id")!!) },
        settings.checked().environment,
        settings.googleAppIdentifier,
    )

    /** 외부 확인 요청에 필요한 토큰은 기존 확정 거래가 있는 활성 구독에서만 읽는다. */
    fun acknowledgement(key: PurchaseWorkKey): AcknowledgementWork? = jdbc.query(
        """
        SELECT s.provider,s.environment,s.app_identifier,s.provider_key_ciphertext,s.ack_attempts,s.ack_next_at,s.ack_due_at,o.product_id
        FROM app.subscription s
        JOIN LATERAL (
            SELECT current_offer.product_id FROM app.subscription_item i
            JOIN app.product_offer current_offer ON current_offer.id=i.offer_id
              AND current_offer.provider=s.provider AND current_offer.environment=s.environment AND current_offer.app_identifier=s.app_identifier
            JOIN app.verified_transaction t ON t.id=i.proof_transaction_id AND t.subscription_id=i.subscription_id AND t.user_id=s.user_id
            WHERE i.subscription_id IN (s.id,s.predecessor_id) AND i.item_role='current'
            ORDER BY (i.subscription_id=s.id) DESC,i.access_until DESC,i.offer_id LIMIT 1
        ) o ON true
        WHERE s.id=? AND s.user_id=? AND s.provider='google' AND s.ack_state IN ('pending','unknown') AND s.ack_next_at IS NOT NULL
          AND (EXISTS (SELECT 1 FROM app.purchase_operation p WHERE p.user_id=s.user_id AND p.subscription_id=s.id AND p.state IN ('confirmed','scheduled'))
            OR EXISTS (SELECT 1 FROM app.membership_reconciliation_item i WHERE i.user_id=s.user_id AND i.subscription_id=s.id AND i.state='applied')
            OR EXISTS (SELECT 1 FROM app.provider_event e WHERE e.user_id=s.user_id AND e.subscription_id=s.id AND e.state='applied'))
        FOR NO KEY UPDATE OF s
        """.trimIndent(),
        { r, _ -> AcknowledgementWork(key, r.scope(), r.getBytes("provider_key_ciphertext"), r.getString("product_id"), r.getInt("ack_attempts"), r.instant("ack_next_at")!!, r.instant("ack_due_at")) },
        key.id,
        key.actor,
    ).singleOrNull()

    /** 확인 작업의 시도와 다음 재확인 시각은 구독 자체에 저장한다. */
    fun markAckClaim(key: PurchaseWorkKey, lease: VerificationLease, now: Instant) {
        jdbc.update("UPDATE app.subscription SET ack_attempts=least(ack_attempts::bigint+1,2147483647),ack_next_at=?,updated_at=? WHERE id=? AND user_id=?", lease.until.sql(), now.sql(), key.id, key.actor)
    }

    /** 현재 작업만 확인 성공이나 결과 불명 상태를 저장한다. */
    fun finishAck(key: PurchaseWorkKey, success: Boolean, due: Instant?, now: Instant) {
        jdbc.update("UPDATE app.subscription SET ack_state=?,ack_next_at=?,updated_at=? WHERE id=? AND user_id=?", if (success) "acknowledged" else "unknown", due?.sql(), now.sql(), key.id, key.actor)
    }
}

internal const val MAX_MEMBERSHIP_VERSION = 9_007_199_254_740_991L

/** 안전 정수의 범위를 넘기는 상태 갱신은 명시적 충돌로 중단한다. */
internal fun increment(version: Long): Long {
    if (version >= MAX_MEMBERSHIP_VERSION) throw ApiFailure(HttpStatus.CONFLICT, "VERSION_EXHAUSTED", "구매 기록을 더 변경할 수 없어요.", RetryHint.NONE)
    return version + 1
}

/** DB UUID 읽기에는 드라이버의 전용 타입을 사용한다. */
internal fun ResultSet.uuid(name: String): UUID? = getObject(name, UUID::class.java)

/** UTC DB 시각은 로컬 시간 문자열로 바꾸지 않는다. */
internal fun ResultSet.instant(name: String): Instant? = getTimestamp(name)?.toInstant()

/** JDBC의 UTC instant 바인딩을 기존 timestamp 변환과 일치시킨다. */
internal fun Instant.sql(): Timestamp = Timestamp.from(this)

/** 공급자 원본의 배포 범위를 세 필드 모두로 복원한다. */
internal fun ResultSet.scope(): StoreScope = StoreScope(getString("provider"), getString("environment"), getString("app_identifier"))

/** Apple group과 Google base plan 및 offer를 보존한 상품 선택이다. */
internal fun ResultSet.plan(): StorePlan = StorePlan(getString("product_id"), getString("base_plan_id"), getString("store_offer_id"), getString("subscription_group_id"))
