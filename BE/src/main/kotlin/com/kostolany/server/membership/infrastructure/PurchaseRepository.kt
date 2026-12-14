package com.kostolany.server.membership.infrastructure

import com.kostolany.server.membership.application.MembershipStoreProperties
import com.kostolany.server.membership.application.PreparePurchaseCommand
import com.kostolany.server.membership.application.PurchaseBinding
import com.kostolany.server.membership.application.PurchaseConfirmation
import com.kostolany.server.membership.application.ScheduledChange
import com.kostolany.server.membership.application.unavailable
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.security.SecureRandom
import java.sql.ResultSet
import java.sql.Timestamp
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.Base64
import java.util.UUID

/** 잠긴 계정의 결속을 보관하고 선택한 스토어에 해당하는 값만 투영한다. */
internal class BuyerBinding(val version: Long, private val apple: UUID, private val google: String) {
    /** 확정된 상품 스토어의 결속만 응답으로 구성한다. */
    fun forProvider(provider: String): PurchaseBinding = when (provider) {
        "apple" -> PurchaseBinding(provider, apple, null)
        "google" -> PurchaseBinding(provider, null, google)
        else -> unavailable()
    }
}

/** 저장한 구매 의도와 이후 상태에 연결된 최소한의 검증 결과를 묶는다. */
internal data class StoredPurchase(
    val offerId: UUID,
    val provider: String,
    val fingerprint: ByteArray,
    val version: Long,
    val state: String,
    val result: PurchaseConfirmation?,
    val scheduled: ScheduledChange?,
    val rejection: String?,
    val hasNextAttempt: Boolean,
)

/** 구매 의도와 결속의 저장 및 본인 조회를 멤버십 스키마에 한정한다. */
@Repository
class PurchaseRepository(private val jdbc: JdbcTemplate, private val settings: MembershipStoreProperties) {
    private val random = SecureRandom()

    /** 대기한 잠금을 얻은 후 DB 시각으로 구매 자격의 기준을 정한다. */
    internal fun now(): Instant = checkNotNull(jdbc.queryForObject("SELECT clock_timestamp()", Timestamp::class.java)).toInstant().truncatedTo(ChronoUnit.MILLIS)

    /** 행위자 잠금 이후 저장된 계정 결속과 자격 버전을 함께 잠근다. */
    internal fun lockBinding(actor: UUID): BuyerBinding? = jdbc.query(
        "SELECT entitlement_version,apple_account_token,google_account_id FROM app.membership_account WHERE user_id=? FOR NO KEY UPDATE",
        { r, _ -> BuyerBinding(r.getLong(1), r.getObject(2, UUID::class.java), r.getString(3)) },
        actor,
    ).singleOrNull()

    /** 첫 승인 거래에서만 계정의 스토어별 고정 결속을 만든다. */
    internal fun createBinding(actor: UUID): BuyerBinding {
        val apple = UUID.randomUUID()
        val google = Base64.getUrlEncoder().withoutPadding().encodeToString(ByteArray(32).also(random::nextBytes))
        val version = checkNotNull(
            jdbc.queryForObject(
                "INSERT INTO app.membership_account(user_id,apple_account_token,google_account_id) VALUES (?,?,?) RETURNING entitlement_version",
                Long::class.java,
                actor,
                apple,
                google,
            ),
        )
        return BuyerBinding(version, apple, google)
    }

    /** 동일 계정의 결과를 복구하고 쓰기 명령만 의도 행을 잠근다. */
    internal fun find(actor: UUID, operation: UUID, lock: Boolean = true): StoredPurchase? = jdbc.query(
        """
        SELECT p.user_id,p.offer_id,o.provider,o.tier,o.period,p.request_fingerprint,p.version,p.state,p.rejection_code,
               s.id AS matched_subscription_id,p.result_transaction_id,coalesce(t.origin_operation_id,t.id) AS request_id,t.first_verified_at,
               proof_offer.id IS NOT NULL AS confirmation_matches,i.effective_at,p.next_attempt_at IS NOT NULL AS has_next_attempt
        FROM app.purchase_operation p
        JOIN app.product_offer o ON o.id=p.offer_id
        LEFT JOIN app.subscription s ON s.id=p.subscription_id AND s.user_id=p.user_id
          AND s.provider=o.provider AND s.environment=o.environment AND s.app_identifier=o.app_identifier
        LEFT JOIN app.verified_transaction t ON t.id=p.result_transaction_id AND t.user_id=p.user_id
          AND t.subscription_id=s.id AND t.first_verified_at=p.confirmed_at
        LEFT JOIN app.product_offer proof_offer ON proof_offer.id=t.offer_id
          AND ROW(proof_offer.provider,proof_offer.environment,proof_offer.app_identifier,proof_offer.product_id,
                  proof_offer.base_plan_id,proof_offer.store_offer_id,proof_offer.subscription_group_id,proof_offer.tier,proof_offer.period)
            IS NOT DISTINCT FROM ROW(o.provider,o.environment,o.app_identifier,o.product_id,
                  o.base_plan_id,o.store_offer_id,o.subscription_group_id,o.tier,o.period)
        LEFT JOIN app.subscription_item i ON i.subscription_id=s.id AND i.offer_id=p.offer_id
          AND i.item_role='scheduled' AND p.state='scheduled'
        WHERE p.user_id=? AND p.id=?
        """.trimIndent() + if (lock) " FOR NO KEY UPDATE OF p" else "",
        { r, _ -> storedPurchase(r) },
        actor,
        operation,
    ).singleOrNull()

    /** 구매나 복원에서 이미 제출된 미확정 증거만 새 의도와의 충돌로 확인한다. */
    internal fun hasUnresolvedProof(actor: UUID): Boolean = checkNotNull(
        jdbc.queryForObject(
            """
            SELECT EXISTS (SELECT 1 FROM app.purchase_operation p JOIN app.product_offer o ON o.id=p.offer_id
              WHERE p.user_id=? AND p.state IN ('verifying','pending','unknown') AND p.proof_digest IS NOT NULL
                AND o.environment=? AND o.app_identifier=coalesce(CASE WHEN o.provider='apple' THEN ?::text ELSE ?::text END,o.app_identifier))
              OR EXISTS (SELECT 1 FROM app.membership_reconciliation r
                JOIN app.membership_reconciliation_item i ON i.reconciliation_id=r.id AND i.user_id=r.user_id
                WHERE r.user_id=? AND r.state IN ('processing','partial')
                  AND i.state IN ('pending','unknown') AND i.proof_ciphertext IS NOT NULL)
            """.trimIndent(),
            Boolean::class.java,
            actor,
            settings.checked().environment,
            settings.appleAppIdentifier,
            settings.googleAppIdentifier,
            actor,
        ),
    )

    /** 여러 계정이 같은 UUID를 사용해도 전역 키에서 기존 의도를 덮어쓰지 않는다. */
    internal fun insert(actor: UUID, command: PreparePurchaseCommand, fingerprint: ByteArray): Boolean = jdbc.update(
        """
        INSERT INTO app.purchase_operation(id,user_id,offer_id,request_fingerprint,expected_entitlement_version,displayed_amount,displayed_currency,display_locale,storefront)
        VALUES (?,?,?,?,?,?,?,?,?) ON CONFLICT (id) DO NOTHING
        """.trimIndent(),
        command.operationId, actor, command.offerId, fingerprint, command.expectedEntitlementVersion,
        command.displayedAmount, command.displayedCurrency, command.locale, command.storefront,
    ) == 1

    /** 원래 상품과 일치하는 구독 및 확인 거래로 예약과 확정 결과를 복구한다. */
    private fun storedPurchase(r: ResultSet): StoredPurchase {
        val state = r.getString("state")
        val tier = r.getString("tier")
        val period = r.getString("period")
        val result = if (state == "confirmed" && r.getBoolean("confirmation_matches")) {
            PurchaseConfirmation(r.getObject("result_transaction_id", UUID::class.java), r.getObject("request_id", UUID::class.java), r.getObject("user_id", UUID::class.java), tier, period, r.getTimestamp("first_verified_at").toInstant())
        } else {
            null
        }
        val subscription = r.getObject("matched_subscription_id", UUID::class.java)
        val scheduled = if (state == "scheduled" && subscription != null) ScheduledChange(subscription, tier, period, r.getTimestamp("effective_at")?.toInstant()) else null
        return StoredPurchase(r.getObject("offer_id", UUID::class.java), r.getString("provider"), r.getBytes("request_fingerprint"), r.getLong("version"), state, result, scheduled, r.getString("rejection_code"), r.getBoolean("has_next_attempt"))
    }
}
