package com.kostolany.server.membership.infrastructure

import com.kostolany.server.membership.application.MembershipAccountState
import com.kostolany.server.membership.application.MembershipPeriod
import com.kostolany.server.membership.application.MembershipStoreProperties
import com.kostolany.server.membership.application.MembershipTerm
import com.kostolany.server.membership.application.SaleMapping
import com.kostolany.server.membership.application.ScheduledChange
import com.kostolany.server.membership.application.StoreMapping
import com.kostolany.server.membership.application.unavailable
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.sql.ResultSet
import java.sql.Timestamp
import java.time.Instant
import java.util.UUID

/** 검증된 구독·거래와 판매 매핑을 멤버십 소유 원본에서 읽는다. */
@Repository
class PublicMembershipRepository(private val jdbc: JdbcTemplate, private val settings: MembershipStoreProperties) {

    /** 음원 준비를 멤버십 원본 갱신과 같은 계정 잠금 순서에서 직렬화한다. */
    internal fun lockAudioAccount(actor: UUID) {
        jdbc.queryForList("SELECT user_id FROM app.membership_account WHERE user_id=? FOR NO KEY UPDATE", UUID::class.java, actor)
    }

    /** 현재 진입이 가능한 판매 매핑만 고정된 플랜 순으로 읽는다. */
    internal fun offers(provider: String, appIdentifier: String): List<SaleMapping> = jdbc.query(
        """
        SELECT id,mapping_version,tier,period,provider,product_id,base_plan_id,store_offer_id,subscription_group_id
        FROM app.product_offer
        WHERE provider=? AND environment=? AND app_identifier=? AND sale_enabled
        ORDER BY CASE tier WHEN 'member' THEN 0 ELSE 1 END,
                 CASE period WHEN 'monthly' THEN 0 ELSE 1 END,mapping_version,id
        """.trimIndent(),
        { r, _ -> saleMapping(r) },
        provider,
        settings.checked().environment,
        appIdentifier,
    )

    /** 구매 승인 시 판매 가능한 배포 매핑을 잠그고 판매 구성 변경과 순서를 맞춘다. */
    internal fun lockSale(id: UUID): SaleMapping? = jdbc.query(
        """
        SELECT id,mapping_version,tier,period,provider,product_id,base_plan_id,store_offer_id,subscription_group_id
        FROM app.product_offer
        WHERE id=? AND environment=? AND sale_enabled
          AND ((provider='apple' AND app_identifier=?) OR (provider='google' AND app_identifier=?))
        FOR SHARE
        """.trimIndent(),
        { r, _ -> saleMapping(r) },
        id,
        settings.checked().environment,
        settings.appleAppIdentifier,
        settings.googleAppIdentifier,
    ).singleOrNull()

    /** 두 진입점에서 판매 상품 필드를 동일한 형식으로 읽는다. */
    private fun saleMapping(r: ResultSet): SaleMapping = SaleMapping(
        r.getObject("id", UUID::class.java),
        r.getLong("mapping_version"),
        r.getString("tier"),
        r.getString("period"),
        StoreMapping(r.getString("provider"), r.getString("product_id"), r.getString("base_plan_id"), r.getString("store_offer_id"), r.getString("subscription_group_id")),
    )

    /** 구매 계정의 결속 문자열을 읽지 않고 버전 및 동기화 결과만 조회한다. */
    internal fun accountState(actor: UUID): MembershipAccountState? = jdbc.query(
        """
        SELECT a.entitlement_version,a.last_verified_at,
               a.requested_generation>a.completed_generation OR EXISTS
                 (SELECT 1 FROM app.subscription s WHERE s.user_id=a.user_id AND $storeScope AND (s.normalized_state='pending' OR s.refresh_error_code='REFRESH_IN_PROGRESS'))
                 OR receipts.processing OR reconciliation.processing AS processing,
               a.last_error_code IS NOT NULL OR receipts.failed OR reconciliation.failed OR EXISTS
                 (SELECT 1 FROM app.subscription s WHERE s.user_id=a.user_id AND $storeScope AND s.refresh_first_failed_at IS NOT NULL) AS failed
        FROM app.membership_account a
        CROSS JOIN LATERAL (
            SELECT coalesce(bool_or(p.next_attempt_at IS NOT NULL),false) AS processing,
                   coalesce(bool_or(p.state='unknown' AND p.last_error_code IS NOT NULL),false) AS failed
            FROM app.purchase_operation p JOIN app.product_offer s ON s.id=p.offer_id
            WHERE p.user_id=a.user_id AND $storeScope AND p.proof_digest IS NOT NULL
              AND p.state IN ('verifying','pending','unknown')
        ) receipts
        CROSS JOIN LATERAL (
            SELECT coalesce(bool_or(i.next_attempt_at IS NOT NULL),false) AS processing,
                   coalesce(bool_or(i.state='unknown' AND i.last_error_code IS NOT NULL),false) AS failed
            FROM app.membership_reconciliation r JOIN app.membership_reconciliation_item i ON i.reconciliation_id=r.id AND i.user_id=r.user_id
            WHERE r.user_id=a.user_id AND r.completed_at IS NULL AND i.state IN ('pending','unknown')
        ) reconciliation
        WHERE a.user_id=?
        """.trimIndent(),
        { r, _ -> MembershipAccountState(r.getLong("entitlement_version"), r.getTimestamp("last_verified_at")?.toInstant(), r.getBoolean("processing"), r.getBoolean("failed")) },
        settings.checked().environment,
        settings.appleAppIdentifier,
        settings.googleAppIdentifier,
        settings.environment,
        settings.appleAppIdentifier,
        settings.googleAppIdentifier,
        settings.environment,
        settings.appleAppIdentifier,
        settings.googleAppIdentifier,
        actor,
    ).singleOrNull()

    /** 현재 검증 사실을 발급 기록에 결속할 자격 버전을 읽는다. */
    internal fun entitlementVersion(actor: UUID): Long? = jdbc.query(
        "SELECT entitlement_version FROM app.membership_account WHERE user_id=?",
        { r, _ -> r.getLong(1) },
        actor,
    ).singleOrNull()

    /** 동일한 원본의 활성 기간만 공개 표시와 Friend 발급에 전달한다. */
    internal fun current(writers: Set<UUID>, asOf: Instant): Map<UUID, List<MembershipPeriod>> = terms(writers, asOf)
        .mapValues { (_, terms) -> terms.filter { it.activeAt(asOf) }.map { it.period } }
        .filterValues { it.isNotEmpty() }

    /** 종료되지 않은 기간과 다음 시작 시각을 같은 검증 거래로 결속해 읽는다. */
    internal fun terms(writers: Set<UUID>, asOf: Instant): Map<UUID, List<MembershipTerm>> = jdbc.query(
        """
        SELECT s.user_id,s.id AS subscription_id,s.provider,o.tier,o.period,
               s.verified_at,s.history_from,p.id AS confirmation_id,coalesce(p.origin_operation_id,p.id) AS request_id,p.first_verified_at,
               coalesce(i.access_from, CASE WHEN p.offer_id=i.offer_id AND p.period_end>=i.access_until THEN p.period_start END) AS access_from,
               greatest(i.access_from,p.period_start,s.verified_at,p.first_verified_at) AS starts_at,
               b.ends_at,
               o.provider=s.provider AND o.environment=s.environment AND o.app_identifier=s.app_identifier
                   AND p.subscription_id=s.id AND p.user_id=s.user_id AND p.provider=s.provider AND p.environment=s.environment
                   AND proof_offer.app_identifier=s.app_identifier AND proof_offer.tier=o.tier AS bound
        FROM app.subscription s
        JOIN app.subscription_item i ON i.subscription_id=s.id AND i.item_role='current'
        JOIN app.product_offer o ON o.id=i.offer_id
        JOIN app.verified_transaction p ON p.id=i.proof_transaction_id
        JOIN app.product_offer proof_offer ON proof_offer.id=p.offer_id
        CROSS JOIN LATERAL (
          SELECT least(CASE WHEN s.normalized_state='grace' THEN i.grace_until ELSE least(i.access_until,p.period_end) END,
                       i.revoked_at,p.revoked_at) AS ends_at
        ) b
        WHERE s.user_id=ANY(?::uuid[]) AND $storeScope AND s.normalized_state IN ('active','grace')
          AND (s.normalized_state<>'grace' OR i.grace_until IS NOT NULL) AND b.ends_at>?
        """.trimIndent(),
        { r, _ ->
            if (!r.getBoolean("bound")) unavailable()
            r.getObject("user_id", UUID::class.java) to MembershipTerm(
                MembershipPeriod(r.getString("tier"), r.getTimestamp("access_from")?.toInstant(), r.getTimestamp("ends_at").toInstant(), r.getTimestamp("history_from")?.toInstant()),
                r.getTimestamp("starts_at").toInstant(), r.getObject("subscription_id", UUID::class.java), r.getString("provider"),
                r.getString("period"), r.getObject("confirmation_id", UUID::class.java),
                r.getObject("request_id", UUID::class.java), r.getTimestamp("first_verified_at").toInstant(), r.getTimestamp("verified_at").toInstant(),
            )
        },
        writers.joinToString(",", "{", "}"),
        settings.checked().environment,
        settings.appleAppIdentifier,
        settings.googleAppIdentifier,
        Timestamp.from(asOf),
    ).filter { it.second.startsAt < it.second.period.end }.groupBy({ it.first }, { it.second })

    /** 구독과 결속된 예약 플랜만 현재 플랜과 별도로 조회한다. */
    internal fun scheduled(actor: UUID, asOf: Instant): List<ScheduledChange> = jdbc.query(
        """
        SELECT s.id,o.tier,o.period,i.effective_at
        FROM app.subscription s
        JOIN app.subscription_item i ON i.subscription_id=s.id AND i.item_role='scheduled'
        JOIN app.product_offer o ON o.id=i.offer_id
          AND o.provider=s.provider AND o.environment=s.environment AND o.app_identifier=s.app_identifier
        WHERE s.user_id=? AND $storeScope AND s.normalized_state IN ('active','grace')
          AND s.verified_at<=? AND (i.revoked_at IS NULL OR i.revoked_at>?)
        ORDER BY i.effective_at NULLS LAST,s.id,o.id
        """.trimIndent(),
        { r, _ -> ScheduledChange(r.getObject("id", UUID::class.java), r.getString("tier"), r.getString("period"), r.getTimestamp("effective_at")?.toInstant()) },
        actor,
        settings.checked().environment,
        settings.appleAppIdentifier,
        settings.googleAppIdentifier,
        Timestamp.from(asOf),
        Timestamp.from(asOf),
    )

    /** 미확정 운영 자격이나 검증 실패가 남았으면 무료 성공을 조립하지 않는다. */
    internal fun unconfirmed(writers: Set<UUID>): Boolean = checkNotNull(
        jdbc.queryForObject(
            """
            SELECT EXISTS (SELECT 1 FROM app.subscription s WHERE s.user_id=ANY(?::uuid[]) AND $storeScope
              AND (s.normalized_state='unknown' OR s.normalized_state IN ('active','grace') AND NOT EXISTS
                (SELECT 1 FROM app.subscription_item i WHERE i.subscription_id=s.id AND i.item_role='current'
                  AND (s.normalized_state<>'grace' OR i.grace_until IS NOT NULL))))
              OR EXISTS (SELECT 1 FROM app.membership_account a WHERE a.user_id=ANY(?::uuid[]) AND a.last_error_code IS NOT NULL)
            """.trimIndent(),
            Boolean::class.java,
            writers.joinToString(",", "{", "}"),
            settings.checked().environment,
            settings.appleAppIdentifier,
            settings.googleAppIdentifier,
            writers.joinToString(",", "{", "}"),
        ),
    )

    /** 기준 시각까지 확인된 거래의 유효 기간으로 공개 이력을 계산한다. */
    internal fun history(writers: Set<UUID>, asOf: Instant): Map<UUID, List<MembershipPeriod>> = jdbc.query(
        """
        SELECT p.user_id,o.tier,p.period_start,least(p.period_end,p.revoked_at) AS ends_at,s.history_from
        FROM app.verified_transaction p
        JOIN app.subscription s ON s.id=p.subscription_id AND s.user_id=p.user_id
        JOIN app.product_offer o ON o.id=p.offer_id AND o.app_identifier=s.app_identifier
        WHERE p.user_id=ANY(?::uuid[]) AND $storeScope AND p.first_verified_at<=? AND p.period_end IS NOT NULL
          AND (p.period_start IS NULL OR (p.period_start<=? AND p.period_start<least(p.period_end,p.revoked_at)))
        """.trimIndent(),
        { r, _ -> r.getObject("user_id", UUID::class.java) to MembershipPeriod(r.getString("tier"), r.getTimestamp("period_start")?.toInstant(), r.getTimestamp("ends_at").toInstant(), r.getTimestamp("history_from")?.toInstant()) },
        writers.joinToString(",", "{", "}"),
        settings.checked().environment,
        settings.appleAppIdentifier,
        settings.googleAppIdentifier,
        Timestamp.from(asOf),
        Timestamp.from(asOf),
    ).groupBy({ it.first }, { it.second })

    /** 서버가 지정한 환경과 앱의 원본만 자격 조회에 사용한다. */
    private val storeScope = "s.environment=? AND s.app_identifier=coalesce(CASE WHEN s.provider='apple' THEN ?::text ELSE ?::text END,s.app_identifier)"
}
