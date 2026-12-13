package com.kostolany.server.membership.infrastructure

import com.kostolany.server.membership.application.MembershipPeriod
import com.kostolany.server.membership.application.unavailable
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.sql.Timestamp
import java.time.Instant
import java.util.UUID

/** 검증된 운영 환경의 자격 원본에서 공개 표시 계산에 필요한 기간만 읽는다. */
@Repository
class PublicMembershipRepository(private val jdbc: JdbcTemplate) {
    /** 현재 검증 사실을 발급 기록에 결속할 자격 버전을 읽는다. */
    internal fun entitlementVersion(actor: UUID): Long? = jdbc.query(
        "SELECT entitlement_version FROM app.membership_account WHERE user_id=?",
        { r, _ -> r.getLong(1) },
        actor,
    ).singleOrNull()

    /** 현재 구간에만 효력을 부여하고 상품과 거래가 같은 구독 및 등급에 속하는지 확인한다. */
    internal fun current(writers: Set<UUID>, asOf: Instant): Map<UUID, List<MembershipPeriod>> = jdbc.query(
        """
        SELECT s.user_id,o.tier,coalesce(i.access_from, CASE WHEN p.offer_id=i.offer_id AND p.period_end>=i.access_until
                          THEN p.period_start END) AS access_from,s.history_from,p.period_start AS proof_start,
               least(CASE WHEN s.normalized_state='grace' THEN i.grace_until ELSE i.access_until END,
                     i.revoked_at,p.revoked_at) AS ends_at,
               o.provider=s.provider AND o.environment=s.environment AND o.app_identifier=s.app_identifier
                   AND p.subscription_id=s.id AND p.user_id=s.user_id AND p.provider=s.provider AND p.environment=s.environment
                   AND proof_offer.app_identifier=s.app_identifier AND proof_offer.tier=o.tier AS bound
        FROM app.subscription s
        JOIN app.subscription_item i ON i.subscription_id=s.id AND i.item_role='current'
        JOIN app.product_offer o ON o.id=i.offer_id
        JOIN app.verified_transaction p ON p.id=i.proof_transaction_id
        JOIN app.product_offer proof_offer ON proof_offer.id=p.offer_id
        WHERE s.user_id=ANY(?::uuid[]) AND s.environment='production' AND s.normalized_state IN ('active','grace')
          AND (i.access_from IS NULL OR i.access_from<=?)
          AND (CASE WHEN s.normalized_state='grace' THEN i.grace_until ELSE i.access_until END)>?
        """.trimIndent(),
        { r, _ ->
            if (!r.getBoolean("bound")) unavailable()
            val proofStart = r.getTimestamp("proof_start")?.toInstant()
            val end = r.getTimestamp("ends_at").toInstant()
            if (asOf >= end || (proofStart != null && asOf < proofStart)) {
                null
            } else {
                r.getObject("user_id", UUID::class.java) to MembershipPeriod(r.getString("tier"), r.getTimestamp("access_from")?.toInstant(), end, r.getTimestamp("history_from")?.toInstant())
            }
        },
        writers.joinToString(",", "{", "}"),
        Timestamp.from(asOf),
        Timestamp.from(asOf),
    ).filterNotNull().groupBy({ it.first }, { it.second })

    /** 미확정 운영 자격이나 검증 실패가 남았으면 무료 성공을 조립하지 않는다. */
    internal fun unconfirmed(writers: Set<UUID>): Boolean = checkNotNull(
        jdbc.queryForObject(
            """
            SELECT EXISTS (SELECT 1 FROM app.subscription s WHERE s.user_id=ANY(?::uuid[]) AND s.environment='production'
              AND (s.normalized_state='unknown' OR s.normalized_state IN ('active','grace') AND NOT EXISTS
                (SELECT 1 FROM app.subscription_item i WHERE i.subscription_id=s.id AND i.item_role='current'
                  AND (s.normalized_state<>'grace' OR i.grace_until IS NOT NULL))))
              OR EXISTS (SELECT 1 FROM app.membership_account a WHERE a.user_id=ANY(?::uuid[]) AND a.last_error_code IS NOT NULL)
            """.trimIndent(),
            Boolean::class.java,
            writers.joinToString(",", "{", "}"),
            writers.joinToString(",", "{", "}"),
        ),
    )

    /** 현재 자격과 연결할 수 있는 검증 거래 기간을 철회 시점까지 읽는다. */
    internal fun history(writers: Set<UUID>, asOf: Instant): Map<UUID, List<MembershipPeriod>> = jdbc.query(
        """
        SELECT p.user_id,o.tier,p.period_start,least(p.period_end,p.revoked_at) AS ends_at,s.history_from
        FROM app.verified_transaction p
        JOIN app.subscription s ON s.id=p.subscription_id AND s.user_id=p.user_id
        JOIN app.product_offer o ON o.id=p.offer_id AND o.app_identifier=s.app_identifier
        WHERE p.user_id=ANY(?::uuid[]) AND p.environment='production' AND p.period_end IS NOT NULL
          AND (p.period_start IS NULL OR (p.period_start<=? AND p.period_start<least(p.period_end,p.revoked_at)))
        """.trimIndent(),
        { r, _ -> r.getObject("user_id", UUID::class.java) to MembershipPeriod(r.getString("tier"), r.getTimestamp("period_start")?.toInstant(), r.getTimestamp("ends_at").toInstant(), r.getTimestamp("history_from")?.toInstant()) },
        writers.joinToString(",", "{", "}"),
        Timestamp.from(asOf),
    ).groupBy({ it.first }, { it.second })
}
