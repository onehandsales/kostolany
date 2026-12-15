package com.kostolany.server.assets.infrastructure

import com.fasterxml.jackson.databind.ObjectMapper
import com.kostolany.server.assets.application.UnsplashPhoto
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.sql.Timestamp
import java.time.Instant
import java.util.UUID

/** 소유자 잠금과 준비 잠금을 같은 순서로 획득하는 작업 식별자다. */
internal data class UnsplashWorkKey(val actor: UUID, val id: UUID)

/** 외부 사진 준비의 상태와 현재 임대만 보존하는 읽기 투영이다. */
internal data class UnsplashPreparationWork(
    val key: UnsplashWorkKey,
    val asset: UUID,
    val providerId: String,
    val selectedId: String?,
    val version: Long,
    val deadline: Instant,
    val next: Instant?,
    val token: UUID?,
    val until: Instant?,
    val attempts: Int,
)

/** 공유 준비 원본에서 외부 사진에 필요한 임대와 결과만 처리한다. */
@Repository
internal class UnsplashPreparationRepository(private val jdbc: JdbcTemplate, private val mapper: ObjectMapper) {
    /** 일반 후보와 재시도를 멈춘 기한 경과 후보를 유한하게 조회한다. */
    fun due(): List<UnsplashWorkKey> = jdbc.query(
        """
        SELECT actor_id,id FROM (
          (SELECT actor_id,id,next_attempt_at AS due_at FROM app.asset_preparation
           WHERE state='verifying' AND provider_event_state<>'not_required'
             AND version<9007199254740991
             AND EXISTS (SELECT 1 FROM app.asset a WHERE a.id=asset_id AND a.version<9007199254740991)
             AND next_attempt_at<=statement_timestamp() AND (lease_until IS NULL OR lease_until<=statement_timestamp())
           ORDER BY next_attempt_at,id LIMIT 16)
          UNION ALL
          (SELECT actor_id,id,deadline_at AS due_at FROM app.asset_preparation
           WHERE state='verifying' AND provider_event_state<>'not_required'
             AND version<9007199254740991
             AND EXISTS (SELECT 1 FROM app.asset a WHERE a.id=asset_id AND a.version<9007199254740991)
             AND next_attempt_at IS NULL AND deadline_at<=statement_timestamp()
           ORDER BY deadline_at,id LIMIT 16)
        ) candidates ORDER BY due_at,id LIMIT 16
        """.trimIndent(),
        { r, _ -> UnsplashWorkKey(r.getObject(1, UUID::class.java), r.getObject(2, UUID::class.java)) },
    )

    /** 공급자 미설정 시에도 준비 마감이 지난 작업만 제한적으로 조회한다. */
    fun expired(): List<UnsplashWorkKey> = jdbc.query(
        """
        SELECT actor_id,id FROM app.asset_preparation WHERE state='verifying'
          AND version<9007199254740991
          AND EXISTS (SELECT 1 FROM app.asset a WHERE a.id=asset_id AND a.version<9007199254740991)
          AND provider_event_state<>'not_required' AND deadline_at<=statement_timestamp()
        ORDER BY deadline_at,id LIMIT 16
        """.trimIndent(),
        { r, _ -> UnsplashWorkKey(r.getObject(1, UUID::class.java), r.getObject(2, UUID::class.java)) },
    )

    /** 소유자 다음에 외부 준비의 현재 상태를 잠그고 선택 식별자를 읽는다. */
    fun lock(key: UnsplashWorkKey): UnsplashPreparationWork? = jdbc.query(
        """
        SELECT a.id,a.provider_asset_id,p.provider_selection->>'providerAssetId',p.version,p.deadline_at,
               p.next_attempt_at,p.lease_token,p.lease_until,p.attempts
        FROM app.asset_preparation p JOIN app.asset a ON a.id=p.asset_id
        WHERE p.actor_id=? AND p.id=? AND p.state='verifying' AND a.origin='unsplash'
        FOR NO KEY UPDATE OF p
        """.trimIndent(),
        { r, _ ->
            UnsplashPreparationWork(
                key, r.getObject(1, UUID::class.java), r.getString(2), r.getString(3), r.getLong(4),
                r.getTimestamp(5).toInstant(), r.getTimestamp(6)?.toInstant(), r.getObject(7, UUID::class.java),
                r.getTimestamp(8)?.toInstant(), r.getInt(9),
            )
        },
        key.actor,
        key.id,
    ).singleOrNull()

    /** 임대 토큰을 새로 발급하고 준비 시도 예산을 한 번 소비한다. */
    fun claim(id: UUID, token: UUID, until: Instant) {
        check(jdbc.update("UPDATE app.asset_preparation SET lease_token=?,lease_until=?,attempts=attempts+1 WHERE id=?", token, Timestamp.from(until), id) == 1)
    }

    /** 일시 장애의 재시도 시각을 공개 준비 버전과 함께 기록한다. */
    fun retry(id: UUID, error: String, at: Instant, next: Instant?) {
        check(
            jdbc.update(
                """
            UPDATE app.asset_preparation SET lease_token=NULL,lease_until=NULL,next_attempt_at=?,error_code=?,
              updated_at=?,version=version+1 WHERE id=?
                """.trimIndent(),
                next?.let(Timestamp::from),
                error,
                Timestamp.from(at),
                id,
            ) == 1,
        )
    }

    /** 준비 다음에 외부 자산을 잠그고 변경 가능한 버전을 읽는다. */
    fun lockAsset(row: UnsplashPreparationWork): Long? = jdbc.query(
        "SELECT version FROM app.asset WHERE id=? AND uploader_id=? AND state='preparing' AND origin='unsplash' FOR NO KEY UPDATE",
        { r, _ -> r.getLong(1) },
        row.asset,
        row.key.actor,
    ).singleOrNull()

    /** 공급자 URL과 준비의 종결을 하나의 거래에서 확정한다. */
    fun finish(row: UnsplashPreparationWork, at: Instant, photo: UnsplashPhoto?, error: String?) {
        val time = Timestamp.from(at)
        if (photo != null) {
            val attribution = photo.attribution
            val metadata = mapper.createObjectNode().put("imageUrl", photo.previewUrl)
                .put("photographerName", attribution.photographerName).put("photographerUrl", attribution.photographerUrl)
                .put("providerName", attribution.providerName).put("providerUrl", attribution.providerUrl)
            check(
                jdbc.update(
                    """
                UPDATE app.asset SET state='ready',version=version+1,provider_metadata=?::jsonb,width=?,height=?,
                    description=?,credit=?,ready_at=?,updated_at=? WHERE id=? AND state='preparing'
                    """.trimIndent(),
                    metadata.toString(), photo.width.toInt(), photo.height.toInt(), photo.description, photo.credit, time, time, row.asset,
                ) == 1,
            )
        } else {
            check(jdbc.update("UPDATE app.asset SET state='failed',version=version+1,updated_at=? WHERE id=? AND state='preparing'", time, row.asset) == 1)
        }
        val protection = when {
            photo != null -> "active"
            error == "PREPARATION_EXPIRED" -> "expired"
            else -> "released"
        }
        check(
            jdbc.update(
                """
            UPDATE app.asset_preparation SET state=?,protection_state=?,error_code=?,completed_at=?,updated_at=?,
              protection_expires_at=COALESCE(?,protection_expires_at),version=version+1,
              lease_token=NULL,lease_until=NULL,next_attempt_at=NULL WHERE id=?
                """.trimIndent(),
                if (photo != null) "ready" else "failed",
                protection,
                error,
                time,
                time,
                photo?.let { Timestamp.from(at.plusSeconds(7 * 86400L)) },
                row.key.id,
            ) == 1,
        )
    }
}
