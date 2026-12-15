package com.kostolany.server.assets.infrastructure

import com.kostolany.server.assets.application.AssetPreparationInput
import com.kostolany.server.assets.application.FinalPhoto
import com.kostolany.server.assets.application.PhotoObject
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.sql.ResultSet
import java.sql.Timestamp
import java.time.Instant
import java.util.UUID

/** 사진 작업의 잠금 순서를 정할 때 쓰는 소유자와 준비 식별자다. */
internal data class LocalPhotoWorkKey(val actor: UUID, val id: UUID)

/** 외부 쓰기 전에 저장한 위치와 최종 바이트 신원이다. */
internal data class ReservedPhoto(val target: PhotoObject, val hash: ByteArray)

/** 한 번의 작업 판단에 필요한 준비·검증·임대 원본이다. */
internal data class LocalPhotoWork(
    val key: LocalPhotoWorkKey,
    val asset: UUID,
    val state: String,
    val version: Long,
    val source: PhotoObject,
    val declared: AssetPreparationInput.File,
    val declaredHash: ByteArray,
    val recoveredHash: ByteArray?,
    val transformVersion: Int,
    val reserved: ReservedPhoto?,
    val token: UUID?,
    val leaseUntil: Instant?,
    val nextAt: Instant?,
    val deadline: Instant,
    val attempts: Int,
)

/** 로컬 준비 행의 임대 및 최종 객체 예약을 영속화한다. */
@Repository
internal class LocalPhotoWorkRepository(private val jdbc: JdbcTemplate) {
    /** 기한이 도래한 로컬 확인만 기존 verifying 인덱스에서 찾는다. */
    fun due(): List<LocalPhotoWorkKey> = jdbc.query(
        """
        SELECT actor_id,id FROM app.asset_preparation
        WHERE state='verifying' AND next_attempt_at<=statement_timestamp()
          AND version<9007199254740991
          AND EXISTS (SELECT 1 FROM app.asset a WHERE a.id=asset_id AND a.version<9007199254740991)
          AND confirmation_operation_id IS NOT NULL AND (lease_until IS NULL OR lease_until<=statement_timestamp())
        ORDER BY next_attempt_at,id LIMIT 16
        """.trimIndent(),
        { row, _ -> LocalPhotoWorkKey(row.getObject(1, UUID::class.java), row.getObject(2, UUID::class.java)) },
    )

    /** 행위자 잠금 뒤에 본인 준비를 잠그고 복구 원본의 불변 해시를 읽는다. */
    fun lock(key: LocalPhotoWorkKey): LocalPhotoWork? = jdbc.query(
        """
        SELECT p.*,r.sha256 AS recovery_hash
        FROM app.asset_preparation p LEFT JOIN app.asset r ON r.id=p.recovery_asset_id
        WHERE p.actor_id=? AND p.id=? AND p.confirmation_operation_id IS NOT NULL
        FOR NO KEY UPDATE OF p
        """.trimIndent(),
        { row, _ -> work(key, row) },
        key.actor,
        key.id,
    ).singleOrNull()

    /** 잠긴 로컬 준비와 원본 검증값을 작업으로 투영한다. */
    private fun work(key: LocalPhotoWorkKey, row: ResultSet): LocalPhotoWork {
        val reserved = row.getString("reserved_final_key")?.let {
            ReservedPhoto(PhotoObject(row.getString("reserved_final_bucket"), it), row.getBytes("reserved_final_sha256"))
        }
        return LocalPhotoWork(
            key, row.getObject("asset_id", UUID::class.java), row.getString("state"), row.getLong("version"),
            PhotoObject(row.getString("staging_bucket"), row.getString("staging_key")),
            AssetPreparationInput.File(row.getString("declared_mime"), row.getLong("declared_size"), row.getLong("declared_width"), row.getLong("declared_height")),
            row.getBytes("declared_sha256"), row.getBytes("recovery_hash"), row.getInt("transform_version"), reserved,
            row.getObject("lease_token", UUID::class.java), row.getTimestamp("lease_until")?.toInstant(),
            row.getTimestamp("next_attempt_at")?.toInstant(), row.getTimestamp("deadline_at").toInstant(), row.getInt("attempts"),
        )
    }

    /** 최초 확보와 만료된 임대 회수에 새 토큰과 한 번의 시도 예산을 부여한다. */
    fun claim(id: UUID, token: UUID, until: Instant) {
        check(jdbc.update("UPDATE app.asset_preparation SET lease_token=?,lease_until=?,attempts=attempts+1 WHERE id=?", token, Timestamp.from(until), id) == 1)
    }

    /** 보유한 임대의 처리 기한만 연장한다. */
    fun renew(id: UUID, until: Instant) {
        check(jdbc.update("UPDATE app.asset_preparation SET lease_until=? WHERE id=?", Timestamp.from(until), id) == 1)
    }

    /** 외부 저장 전에 최초 결정한 위치와 해시를 기록한다. */
    fun reserve(id: UUID, objectToWrite: ReservedPhoto) {
        check(
            jdbc.update(
                "UPDATE app.asset_preparation SET reserved_final_bucket=?,reserved_final_key=?,reserved_final_sha256=? WHERE id=? AND reserved_final_key IS NULL",
                objectToWrite.target.bucket,
                objectToWrite.target.path,
                objectToWrite.hash,
                id,
            ) == 1,
        )
    }

    /** 재시도 가능 시각 또는 소진 결과를 공개 상태에 기록하고 임대를 놓는다. */
    fun retry(id: UUID, now: Instant, next: Instant?, error: String) {
        check(
            jdbc.update(
                """
            UPDATE app.asset_preparation
            SET lease_token=NULL,lease_until=NULL,next_attempt_at=?,error_code=?,updated_at=?,version=version+1
            WHERE id=?
                """.trimIndent(),
                next?.let(Timestamp::from),
                error,
                Timestamp.from(now),
                id,
            ) == 1,
        )
    }

    /** 준비 행 다음에 대응 자산을 잠그고 확정에 사용할 버전을 읽는다. */
    fun lockAsset(id: UUID): Long = checkNotNull(
        jdbc.queryForObject("SELECT version FROM app.asset WHERE id=? AND state='preparing' FOR NO KEY UPDATE", Long::class.javaObjectType, id),
    )

    /** 준비와 자산의 성공 또는 실패 결과를 같은 거래로 확정한다. */
    fun finish(work: LocalPhotoWork, at: Instant, error: String?, photo: FinalPhoto?) {
        val time = Timestamp.from(at)
        if (photo == null) {
            check(jdbc.update("UPDATE app.asset SET state='failed',version=version+1,updated_at=? WHERE id=? AND state='preparing'", time, work.asset) == 1)
        } else {
            val target = checkNotNull(work.reserved).target
            check(
                jdbc.update(
                    """
                UPDATE app.asset SET state='ready',version=version+1,storage_bucket=?,storage_key=?,
                  mime_type=?,byte_size=?,width=?,height=?,sha256=?,ready_at=?,updated_at=?
                WHERE id=? AND state='preparing'
                    """.trimIndent(),
                    target.bucket, target.path, photo.file.mimeType, photo.file.byteSize, photo.file.width, photo.file.height, photo.hash, time, time, work.asset,
                ) == 1,
            )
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
                lease_token=NULL,lease_until=NULL,next_attempt_at=NULL
            WHERE id=?
                """.trimIndent(),
                if (photo == null) "failed" else "ready",
                protection,
                error,
                time,
                time,
                if (photo == null) null else Timestamp.from(at.plusSeconds(7 * 86400)),
                work.key.id,
            ) == 1,
        )
    }
}
