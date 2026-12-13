package com.kostolany.server.assets.infrastructure

import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.sql.Timestamp
import java.time.Instant
import java.util.UUID

/** 한 번의 전송 상태 판단에 필요한 준비 원본을 투영한다. */
internal data class UnsplashUsageRow(
    val key: UnsplashWorkKey,
    val providerId: String,
    val selectedId: String?,
    val location: String?,
    val preparationTerminal: Boolean,
    val state: String,
    val created: Instant,
    val started: Instant?,
    val completed: Instant?,
    val firstFailure: Instant?,
    val next: Instant?,
    val token: UUID?,
    val attempts: Int,
    val closed: Boolean,
    val purged: Boolean,
)

/** 준비 원본에서 선택 기록에 해당하는 열만 변경한다. */
@Repository
internal class UnsplashUsageRepository(private val jdbc: JdbcTemplate) {
    /** 실제 전송 후보는 기존 pending 인덱스의 시간 순으로 찾는다. */
    fun due(): List<UnsplashWorkKey> = keys(
        """
        SELECT actor_id,id FROM app.asset_preparation
        WHERE provider_event_state='pending' AND provider_event_next_attempt_at<=statement_timestamp()
        ORDER BY provider_event_next_attempt_at,id LIMIT 16
        """.trimIndent(),
    )

    /** 기존 부분 인덱스에 해당하는 회수·종결·정리 후보를 조회한다. */
    fun maintenance(): List<UnsplashWorkKey> = keys(
        """
        SELECT actor_id,id FROM (
          (SELECT actor_id,id FROM app.asset_preparation WHERE provider_event_state='sending'
             AND provider_event_started_at<=statement_timestamp()-interval '30 seconds'
           ORDER BY provider_event_started_at,id LIMIT 16)
          UNION ALL
          (SELECT actor_id,id FROM app.asset_preparation WHERE provider_event_state IN ('unknown','blocked')
             AND provider_event_closed_at IS NULL AND state IN ('ready','failed')
             AND provider_event_first_failed_at<=statement_timestamp()-interval '30 days'
           ORDER BY provider_event_first_failed_at,id LIMIT 16)
          UNION ALL
          (SELECT actor_id,id FROM app.asset_preparation WHERE provider_event_state='sent'
             AND provider_selection_purged_at IS NULL AND state IN ('ready','failed')
             AND provider_event_completed_at<=statement_timestamp()-interval '30 days'
           ORDER BY provider_event_completed_at,id LIMIT 16)
          UNION ALL
          (SELECT actor_id,id FROM app.asset_preparation WHERE provider_event_state='pending'
             AND created_at<=statement_timestamp()-interval '30 days'
           ORDER BY provider_event_next_attempt_at,id LIMIT 16)
        ) maintenance
        """.trimIndent(),
    )

    /** 후보의 소유자와 준비를 하나의 키로 다룬다. */
    private fun keys(statement: String): List<UnsplashWorkKey> = jdbc.query(statement) { r, _ ->
        UnsplashWorkKey(r.getObject(1, UUID::class.java), r.getObject(2, UUID::class.java))
    }

    /** 소유자 잠금 다음에 선택 기록을 잠그고 전송에 필요한 필드만 읽는다. */
    fun lock(key: UnsplashWorkKey): UnsplashUsageRow? = jdbc.query(
        """
        SELECT a.provider_asset_id,p.provider_selection->>'providerAssetId',p.provider_selection->>'downloadLocation',
          p.state IN ('ready','failed'),p.provider_event_state,p.created_at,p.provider_event_started_at,
          p.provider_event_completed_at,p.provider_event_first_failed_at,p.provider_event_next_attempt_at,
          p.provider_event_token,p.provider_event_attempts,p.provider_event_closed_at IS NOT NULL,
          p.provider_selection_purged_at IS NOT NULL
        FROM app.asset_preparation p JOIN app.asset a ON a.id=p.asset_id
        WHERE p.id=? AND p.actor_id=? AND a.origin='unsplash' FOR NO KEY UPDATE OF p
        """.trimIndent(),
        { r, _ ->
            UnsplashUsageRow(
                key, r.getString(1), r.getString(2), r.getString(3), r.getBoolean(4), r.getString(5),
                r.getTimestamp(6).toInstant(), r.getTimestamp(7)?.toInstant(), r.getTimestamp(8)?.toInstant(),
                r.getTimestamp(9)?.toInstant(), r.getTimestamp(10)?.toInstant(),
                r.getObject(11, UUID::class.java), r.getInt(12), r.getBoolean(13), r.getBoolean(14),
            )
        },
        key.id,
        key.actor,
    ).singleOrNull()

    /** 전송 전에 시도 횟수와 이번 실행의 결과 반영 토큰을 확정한다. */
    fun claim(id: UUID, token: UUID, at: Instant) {
        check(
            jdbc.update(
                """
            UPDATE app.asset_preparation SET provider_event_state='sending',provider_event_token=?,
              provider_event_started_at=?,provider_event_next_attempt_at=NULL,provider_event_attempts=provider_event_attempts+1
            WHERE id=? AND provider_event_state='pending'
                """.trimIndent(),
                token,
                Timestamp.from(at),
                id,
            ) == 1,
        )
    }

    /** 첫 실패 시각과 현재 전송 상태를 저장하며 사용자 준비 정보에는 영향이 없다. */
    fun result(row: UnsplashUsageRow, state: String, error: String?, at: Instant, next: Instant? = null) {
        check(
            jdbc.update(
                """
            UPDATE app.asset_preparation SET provider_event_state=?,provider_event_error_code=?,
              provider_event_completed_at=?,provider_event_first_failed_at=COALESCE(provider_event_first_failed_at,?),
              provider_event_next_attempt_at=?,provider_event_token=?
            WHERE id=?
                """.trimIndent(),
                state,
                error,
                Timestamp.from(at).takeIf { state == "sent" },
                Timestamp.from(at).takeUnless { state == "sent" },
                next?.let(Timestamp::from),
                row.token.takeUnless { state == "pending" },
                row.key.id,
            ) == 1,
        )
    }

    /** 준비 종결 뒤 호출 원문만 버리고 최초 증거와 처리 상태는 유지한다. */
    fun purge(row: UnsplashUsageRow, at: Instant) {
        check(
            jdbc.update(
                """
            UPDATE app.asset_preparation SET provider_selection=NULL,provider_event_token=NULL,provider_event_next_attempt_at=NULL,
              provider_event_closed_at=?,provider_selection_purged_at=? WHERE id=?
                """.trimIndent(),
                Timestamp.from(at).takeUnless { row.state == "sent" },
                Timestamp.from(at),
                row.key.id,
            ) == 1,
        )
    }
}
