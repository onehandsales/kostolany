package com.kostolany.server.membership.infrastructure

import com.kostolany.server.membership.application.StoreScope
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.time.Instant
import java.util.UUID

/** 페이지 재시작에 필요한 범위와 암호화된 진행값을 보관한다. */
internal class AppleHistoryScan(
    val id: UUID,
    val scope: StoreScope,
    val kind: String,
    val subscription: UUID?,
    val actor: UUID?,
    val start: Instant?,
    val end: Instant?,
    val completed: Instant?,
    val cursor: ByteArray?,
    val version: Long,
    val token: UUID?,
    val until: Instant?,
    val attempts: Int,
    val firstFailed: Instant?,
    val due: Instant?,
)

/** 이력 조회 진행은 기존 자격·거래 원본과 분리한 최소 작업 원본이다. */
@Repository
internal class AppleHistoryRepository(private val jdbc: JdbcTemplate) {
    /** 명시한 최초 구간은 같은 앱·환경의 원래 시작점을 덮어쓰지 않는다. */
    fun seedNotifications(scope: StoreScope, start: Instant, end: Instant) {
        jdbc.update(
            "INSERT INTO app.apple_history_scan(id,app_identifier,environment,kind,window_start,window_end,next_attempt_at) VALUES(?,?,?,'notifications',?,?,?) ON CONFLICT DO NOTHING",
            UUID.randomUUID(),
            scope.app,
            scope.environment,
            start.sql(),
            end.sql(),
            end.sql(),
        )
    }

    /** 기존 소유가 확인된 Apple 구독만 거래 이력 후보로 읽는다. */
    fun missingSubscriptions(scope: StoreScope): List<PurchaseWorkKey> = jdbc.query(
        """
        SELECT s.id,s.user_id FROM app.subscription s WHERE s.provider='apple' AND s.environment=? AND s.app_identifier=?
        AND NOT EXISTS(SELECT 1 FROM app.apple_history_scan h WHERE h.subscription_id=s.id AND h.kind='transactions') ORDER BY s.id LIMIT 24
        """.trimIndent(),
        { r, _ -> PurchaseWorkKey(r.uuid("user_id")!!, r.uuid("id")!!) },
        scope.environment,
        scope.app,
    )

    /** 구독과 계정 잠금 아래 기존 소유 범위에만 빈 revision을 초기화한다. */
    fun seedTransaction(source: RefreshSubscription, now: Instant) {
        jdbc.update(
            "INSERT INTO app.apple_history_scan(id,app_identifier,environment,kind,subscription_id,user_id,next_attempt_at) VALUES(?,?,?,'transactions',?,?,?) ON CONFLICT DO NOTHING",
            UUID.randomUUID(),
            source.scope.app,
            source.scope.environment,
            source.key.id,
            source.key.actor,
            now.sql(),
        )
    }

    /** 후보 조회는 현재 배포 범위와 임대 종료를 함께 확인한다. */
    fun due(scope: StoreScope): List<UUID> = jdbc.query(
        """
        SELECT h.id FROM app.apple_history_scan h LEFT JOIN app.membership_account a ON a.user_id=h.user_id
        WHERE h.app_identifier=? AND h.environment=? AND h.next_attempt_at<=CURRENT_TIMESTAMP
          AND (h.lease_until IS NULL OR h.lease_until<=CURRENT_TIMESTAMP)
          AND (h.user_id IS NULL OR a.lease_until IS NULL OR a.lease_until<=CURRENT_TIMESTAMP)
        ORDER BY h.next_attempt_at,h.id LIMIT 24
        """.trimIndent(),
        { r, _ -> r.uuid("id")!! },
        scope.app,
        scope.environment,
    )

    /** 소유 조회는 잠금 순서를 정하는 용도이며 잠금 뒤 같은 원본을 재확인한다. */
    fun scan(id: UUID, lock: Boolean): AppleHistoryScan? = jdbc.query(
        "SELECT * FROM app.apple_history_scan WHERE id=?" + if (lock) " FOR NO KEY UPDATE" else "",
        { r, _ ->
            AppleHistoryScan(
                id, StoreScope("apple", r.getString("environment"), r.getString("app_identifier")), r.getString("kind"), r.uuid("subscription_id"), r.uuid("user_id"),
                r.instant("window_start"), r.instant("window_end"), r.instant("completed_through"), r.getBytes("cursor_ciphertext"), r.getLong("version"), r.uuid("lease_token"), r.instant("lease_until"), r.getInt("attempts"), r.instant("first_failed_at"), r.instant("next_attempt_at"),
            )
        },
        id,
    ).singleOrNull()

    /** 구간과 임대는 페이지를 요청하기 전에 함께 확정한다. */
    fun claim(scan: AppleHistoryScan, token: UUID, until: Instant, start: Instant?, end: Instant?, now: Instant) {
        jdbc.update(
            """
            UPDATE app.apple_history_scan SET lease_token=?,lease_until=?,next_attempt_at=?,window_start=?,window_end=?,updated_at=?,
              attempts=least(attempts::bigint+1,2147483647),
              first_failed_at=CASE WHEN lease_token IS NOT NULL THEN coalesce(first_failed_at,lease_until) ELSE first_failed_at END WHERE id=?
            """.trimIndent(),
            token,
            until.sql(),
            until.sql(),
            start?.sql(),
            end?.sql(),
            now.sql(),
            scan.id,
        )
    }

    /** 페이지 전부가 영속 처리된 뒤에만 다음 cursor와 완료 시각을 이동한다. */
    fun complete(scan: AppleHistoryScan, cursor: ByteArray?, more: Boolean, now: Instant) {
        jdbc.update(
            """
            UPDATE app.apple_history_scan SET cursor_ciphertext=?,completed_through=?,window_start=?,window_end=?,version=?,
              lease_token=NULL,lease_until=NULL,attempts=0,first_failed_at=NULL,last_error_code=NULL,next_attempt_at=?,updated_at=? WHERE id=?
            """.trimIndent(),
            cursor, (if (more) scan.completed else scan.end ?: now)?.sql(), scan.start?.takeIf { more }?.sql(), scan.end?.takeIf { more }?.sql(),
            increment(scan.version), (if (more) now else now.plusSeconds(900)).sql(), now.sql(), scan.id,
        )
    }

    /** 실패 시 완결 페이지와 원래 구간을 보존하고 잘못된 cursor만 안전하게 재시작한다. */
    fun failed(scan: AppleHistoryScan, code: String, due: Instant?, now: Instant, reset: Boolean = false) {
        jdbc.update(
            """
            UPDATE app.apple_history_scan SET lease_token=NULL,lease_until=NULL,
              first_failed_at=coalesce(first_failed_at,?),last_error_code=?,next_attempt_at=?,updated_at=?,
              cursor_ciphertext=CASE WHEN ? THEN NULL ELSE cursor_ciphertext END WHERE id=?
            """.trimIndent(),
            now.sql(),
            code,
            due?.sql(),
            now.sql(),
            reset,
            scan.id,
        )
    }
}
