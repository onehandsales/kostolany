package com.kostolany.server.membership.infrastructure

import com.kostolany.server.membership.application.MembershipStoreProperties
import com.kostolany.server.membership.application.StoreScope
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.time.Instant
import java.util.UUID

/** 구독별 재조회 예약은 구매 의도와 확인 통지 예약에 영향을 주지 않는다. */
internal class RefreshSubscription(val key: PurchaseWorkKey, val scope: StoreScope, val encrypted: ByteArray, val due: Instant?, val attempts: Int, val failedAt: Instant?, val version: Long, val ended: Instant?, val state: String, val error: String?)

/** 현재 구독의 재조회 비용과 실패를 구독 단위로 격리한다. */
@Repository
internal class MembershipRefreshRepository(private val jdbc: JdbcTemplate, private val settings: MembershipStoreProperties) {
    /** 공유 계정 임대를 가진 후보를 제외하고 예약 시각과 식별자 순서로 읽는다. */
    fun due(): List<PurchaseWorkKey> = jdbc.query(
        """
        SELECT s.user_id,s.id FROM app.subscription s JOIN app.membership_account a ON a.user_id=s.user_id
        WHERE (s.refresh_next_at<=CURRENT_TIMESTAMP OR (s.refresh_next_at IS NULL AND s.refresh_error_code IS NULL
          AND s.query_unavailable_at IS NULL AND s.normalized_state IN ('active','grace','pending','unknown'))) AND (a.lease_until IS NULL OR a.lease_until<=CURRENT_TIMESTAMP)
          AND s.environment=? AND ((s.provider='apple' AND s.app_identifier=?) OR (s.provider='google' AND s.app_identifier=?))
        ORDER BY coalesce(s.refresh_next_at,s.verified_at),s.id LIMIT 24
        """.trimIndent(),
        { r, _ -> PurchaseWorkKey(r.uuid("user_id")!!, r.uuid("id")!!) },
        settings.checked().environment,
        settings.appleAppIdentifier,
        settings.googleAppIdentifier,
    )

    /** 계정 다음 구독 잠금을 잡고 공급자 조회에 필요한 암호문만 읽는다. */
    fun lock(key: PurchaseWorkKey): RefreshSubscription? = jdbc.query(
        "SELECT * FROM app.subscription WHERE id=? AND user_id=? FOR NO KEY UPDATE",
        { r, _ -> RefreshSubscription(key, r.scope(), r.getBytes("provider_key_ciphertext"), r.instant("refresh_next_at"), r.getInt("refresh_attempts"), r.instant("refresh_first_failed_at"), r.getLong("version"), r.instant("query_unavailable_at"), r.getString("normalized_state"), r.getString("refresh_error_code")) },
        key.id,
        key.actor,
    ).singleOrNull()

    /** 작업 중단도 임대가 끝난 뒤 같은 구독을 다시 확인할 수 있게 한다. */
    fun reserve(key: PurchaseWorkKey, until: Instant) {
        jdbc.update("UPDATE app.subscription SET refresh_next_at=? WHERE id=? AND user_id=?", until.sql(), key.id, key.actor)
    }

    /** 새 요청 세대로 넘길 때 이미 확정한 시도와 최초 실패를 보존한다. */
    fun defer(key: PurchaseWorkKey, now: Instant) {
        jdbc.update("UPDATE app.subscription SET refresh_next_at=?,refresh_error_code='WORK_GENERATION_CHANGED',updated_at=? WHERE id=? AND user_id=?", now.sql(), now.sql(), key.id, key.actor)
    }

    /** 호출 전 시도를 영속화하고 이전 worker 소실은 만료한 임대 시각부터 보존한다. */
    fun begin(key: PurchaseWorkKey, until: Instant, now: Instant) {
        jdbc.update(
            """
            UPDATE app.subscription SET refresh_next_at=?,refresh_attempts=least(refresh_attempts::bigint+1,2147483647),
              refresh_first_failed_at=CASE WHEN refresh_error_code='REFRESH_IN_PROGRESS'
                THEN coalesce(refresh_first_failed_at,refresh_next_at,?) ELSE refresh_first_failed_at END,
              refresh_error_code='REFRESH_IN_PROGRESS' WHERE id=? AND user_id=?
            """.trimIndent(),
            until.sql(),
            now.sql(),
            key.id,
            key.actor,
        )
    }

    /** 독립 구독의 관측과 오류를 갱신하고 다른 구독의 오류를 지우지 않는다. */
    fun finish(key: PurchaseWorkKey, due: Instant?, attempts: Int, failedAt: Instant?, code: String?, now: Instant) {
        jdbc.update(
            "UPDATE app.subscription SET refresh_next_at=?,refresh_attempts=?,refresh_first_failed_at=?,refresh_error_code=?,updated_at=? WHERE id=? AND user_id=?",
            due?.sql(),
            attempts,
            failedAt?.sql(),
            code,
            now.sql(),
            key.id,
            key.actor,
        )
    }
}
