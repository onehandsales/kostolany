package com.kostolany.server.media.infrastructure

import com.kostolany.server.media.application.AudioSlice
import com.kostolany.server.media.application.VerifiedAudio
import com.kostolany.server.media.application.audioPartLocator
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.core.RowMapper
import org.springframework.stereotype.Repository
import java.sql.ResultSet
import java.sql.Timestamp
import java.time.Instant
import java.util.UUID

/** 준비 레코드가 고정한 승인과 현재 음원 세대를 함께 읽은 결과다. */
internal data class StoredAudioPreparation(
    val id: UUID,
    val actor: UUID,
    val story: UUID,
    val revision: UUID,
    val representation: String,
    val voice: String,
    val fingerprint: ByteArray,
    val version: Long,
    val resourceGeneration: Long?,
    val resource: StoredAudio?,
)

/** 공용 음원 한 세대와 확인된 파일 또는 예약 상태다. */
internal data class StoredAudio(
    val id: UUID,
    val story: UUID,
    val revision: UUID,
    val representation: String,
    val digest: ByteArray,
    val binding: String,
    val state: String,
    val generation: Long,
    val key: String?,
    val file: VerifiedAudio?,
    val protectedUntil: Instant?,
    val count: Int,
    val length: Int,
    val planVersion: String,
    val error: String?,
    val attempts: Int,
)

/** 조각별 전송 상태와 파일 검증 증거를 읽은 결과다. */
internal data class StoredAudioPart(
    val ordinal: Int,
    val start: Int,
    val end: Int,
    val hash: ByteArray,
    val state: String,
    val task: String?,
    val locator: String,
    val file: VerifiedAudio?,
    val attempts: Int,
)

/** 부모 리소스와 동일 세대를 갱신할 임시 권한이다. */
internal data class AudioClaim(val audio: StoredAudio, val token: UUID)

/** AUD 원본의 유일성, generation, 작업 lease와 동일 거래 내 반영을 담당한다. */
@Repository
internal class AudioRepository(private val jdbc: JdbcTemplate) {
    /** 준비 소유권과 최신 자원 상태를 한 SELECT에서 판정할 자료를 읽는다. */
    fun preparation(id: UUID, actor: UUID): StoredAudioPreparation? = jdbc.query(
        """
        SELECT p.id AS preparation_id,p.user_id,p.story_id AS requested_story,p.revision_id AS requested_revision,
               p.representation AS requested_representation,p.voice_id,p.request_fingerprint,p.version,
               p.resource_generation,r.*
        FROM app.audio_preparation p LEFT JOIN app.audio_resource r ON p.resource_id=r.id
        WHERE p.id=? AND p.user_id=?
        """.trimIndent(),
        { row, _ ->
            StoredAudioPreparation(
                row.uuid("preparation_id"), row.uuid("user_id"), row.uuid("requested_story"), row.uuid("requested_revision"),
                row.getString("requested_representation"), row.getString("voice_id"), row.getBytes("request_fingerprint"),
                row.getLong("version"), row.getObject("resource_generation", Long::class.javaObjectType),
                row.getObject("id", UUID::class.java)?.let { resource(row) },
            )
        },
        id,
        actor,
    ).singleOrNull()

    /** 다른 계정의 같은 명령 키와도 충돌하되 기존 원본을 반환하지 않는다. */
    fun insertPreparation(id: UUID, actor: UUID, audio: StoredAudio, voice: String, version: String, fingerprint: ByteArray, at: Instant): Boolean = jdbc.update(
        """
            INSERT INTO app.audio_preparation(id,user_id,story_id,revision_id,representation,voice_id,voice_catalog_version,
               request_fingerprint,resource_id,resource_generation,state,last_error_code,created_at,updated_at)
            VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?) ON CONFLICT (id) DO NOTHING
        """.trimIndent(),
        id, actor, audio.story, audio.revision, audio.representation, voice, version, fingerprint, audio.id, audio.generation,
        if (audio.state in setOf("deleted", "deleting")) "unavailable" else audio.state, audio.error, at.sql(), at.sql(),
    ) == 1

    /** 동일 입력의 새 자원을 생성하거나 기존 유일 원본에서 직렬화한다. */
    fun ensureResource(id: UUID, story: UUID, revision: UUID, representation: String, digest: ByteArray, binding: String, plan: String, count: Int, length: Int, now: Instant): Pair<StoredAudio, Boolean> {
        val inserted = jdbc.update(
            """
            INSERT INTO app.audio_resource(id,story_id,revision_id,representation,input_digest,voice_binding_id,
                segmentation_version,segment_count,input_utf16_length,next_attempt_at,created_at,updated_at)
            VALUES (?,?,?,?,?,?,?,?,?,?,?,?)
            ON CONFLICT (revision_id,representation,input_digest,voice_binding_id) DO NOTHING
            """.trimIndent(),
            id, story, revision, representation, digest, binding, plan, count, length, now.sql(), now.sql(), now.sql(),
        ) == 1
        return jdbc.query(
            "SELECT * FROM app.audio_resource WHERE revision_id=? AND representation=? AND input_digest=? AND voice_binding_id=? FOR NO KEY UPDATE",
            RowMapper { row, _ -> resource(row) },
            revision,
            representation,
            digest,
            binding,
        ).single() to inserted
    }

    /** 삭제 완료한 자원만 새 키를 사용할 수 있도록 generation을 전진시킨다. */
    fun restartDeleted(audio: StoredAudio, now: Instant): StoredAudio {
        val next = audio.generation + 1
        check(
            jdbc.update(
                """
            UPDATE app.audio_resource SET generation=?,state='preparing',provider_task_id=NULL,output_locator=NULL,storage_key=NULL,
              duration_ms=NULL,byte_length=NULL,sha256=NULL,mime_type=NULL,lease_token=NULL,lease_until=NULL,
              attempts=0,next_attempt_at=?,last_error_code=NULL,updated_at=GREATEST(updated_at,?)
            WHERE id=? AND generation=? AND state='deleted'
                """.trimIndent(),
                next,
                now.sql(),
                now.sql(),
                audio.id,
                audio.generation,
            ) == 1,
        )
        return audio.copy(generation = next, state = "preparing", key = null, file = null, error = null, attempts = 0)
    }

    /** 새 명시적 승인에서만 전달 보호를 갱신한다. */
    fun protect(audio: StoredAudio, at: Instant) {
        check(
            jdbc.update(
                """
            UPDATE app.audio_resource SET protected_until=GREATEST(protected_until,?),last_access_granted_at=GREATEST(last_access_granted_at,?),
              next_attempt_at=CASE WHEN state IN ('preparing','unknown') THEN COALESCE(next_attempt_at,?) ELSE next_attempt_at END,
              updated_at=GREATEST(updated_at,?) WHERE id=? AND generation=?
                """.trimIndent(),
                at.plusSeconds(86400).sql(),
                at.sql(),
                at.sql(),
                at.sql(),
                audio.id,
                audio.generation,
            ) == 1,
        )
    }

    /** 전체 구간은 부모 확정과 같은 거래의 배치로 보존한다. */
    fun insertParts(audio: StoredAudio, slices: List<AudioSlice>, at: Instant) {
        jdbc.batchUpdate(
            """
            INSERT INTO app.audio_segment(resource_id,resource_generation,ordinal,start_utf16,end_utf16,input_hash,output_locator,updated_at)
            VALUES (?,?,?,?,?,?,?,?)
            """.trimIndent(),
            slices.mapIndexed { ordinal, slice ->
                arrayOf(audio.id, audio.generation, ordinal, slice.start, slice.end, slice.hash, audioPartLocator(audio.id, audio.generation, ordinal), at.sql())
            },
        )
    }

    /** 준비 승인 계정들 중 현재 권한이 있는 계정을 찾는 데 필요한 식별자만 읽는다. */
    fun requesters(audio: StoredAudio): List<UUID> = jdbc.queryForList(
        "SELECT DISTINCT user_id FROM app.audio_preparation WHERE resource_id=? AND resource_generation=? ORDER BY user_id",
        UUID::class.java,
        audio.id,
        audio.generation,
    )

    /** 다음 작업 후보를 인덱스 순서로 확보하고 이미 잠긴 원본은 건너뛴다. */
    fun claim(now: Instant, token: UUID): AudioClaim? {
        val audio = jdbc.query(
            """
            SELECT * FROM app.audio_resource WHERE next_attempt_at<=? AND state IN ('preparing','unknown')
              AND (lease_until IS NULL OR lease_until<=clock_timestamp())
            ORDER BY next_attempt_at,id LIMIT 1 FOR UPDATE SKIP LOCKED
            """.trimIndent(),
            RowMapper { row, _ -> resource(row) },
            now.sql(),
        ).singleOrNull() ?: return null
        check(jdbc.update("UPDATE app.audio_resource SET lease_token=?,lease_until=clock_timestamp()+interval '60 seconds' WHERE id=?", token, audio.id) == 1)
        return AudioClaim(audio, token)
    }

    /** 현재 세대와 유효한 token 아래 부모 행을 먼저 잠근다. */
    fun owns(claim: AudioClaim): Boolean = jdbc.queryForList(
        "SELECT id FROM app.audio_resource WHERE id=? AND generation=? AND lease_token=? AND lease_until>clock_timestamp() AND state IN ('preparing','unknown') FOR NO KEY UPDATE",
        UUID::class.java,
        claim.audio.id,
        claim.audio.generation,
        claim.token,
    ).isNotEmpty()

    /** 긴 조립을 진행하는 작업자만 부모 임대 기한을 갱신한다. */
    fun renew(claim: AudioClaim) {
        check(jdbc.update("UPDATE app.audio_resource SET lease_until=clock_timestamp()+interval '60 seconds' WHERE id=?", claim.audio.id) == 1)
    }

    /** 분할 전체를 순번대로 읽어 누락을 검사하고 이미 검증한 조각을 재사용한다. */
    fun parts(audio: StoredAudio): List<StoredAudioPart> = jdbc.query(
        "SELECT * FROM app.audio_segment WHERE resource_id=? AND resource_generation=? ORDER BY ordinal",
        { row, _ ->
            StoredAudioPart(
                row.getInt("ordinal"), row.getInt("start_utf16"), row.getInt("end_utf16"), row.getBytes("input_hash"), row.getString("state"),
                row.getString("provider_task_id"), row.getString("output_locator"), file(row), row.getInt("attempts"),
            )
        },
        audio.id,
        audio.generation,
    )

    /** 새 공급자 POST 전에 해당 조각의 sending과 토큰을 기록한다. */
    fun startPart(claim: AudioClaim, part: StoredAudioPart, now: Instant) {
        check(
            jdbc.update(
                """
            UPDATE app.audio_segment SET state='sending',attempts=attempts+1,lease_token=?,lease_until=?,updated_at=GREATEST(updated_at,?)
            WHERE resource_id=? AND resource_generation=? AND ordinal=? AND state='pending'
                """.trimIndent(),
                claim.token,
                now.plusSeconds(60).sql(),
                now.sql(),
                claim.audio.id,
                claim.audio.generation,
                part.ordinal,
            ) == 1,
        )
    }

    /** 조각 상태를 현재 부모 임대 아래에서만 전환한다. */
    fun finishPart(claim: AudioClaim, part: StoredAudioPart, state: String, now: Instant, task: String? = null, file: VerifiedAudio? = null) {
        check(
            jdbc.update(
                """
            UPDATE app.audio_segment SET state=?,provider_task_id=COALESCE(?,provider_task_id),sha256=?,duration_ms=?,byte_length=?,
              lease_token=?,lease_until=?,updated_at=GREATEST(updated_at,?)
            WHERE resource_id=? AND resource_generation=? AND ordinal=?
                """.trimIndent(),
                state, task, file?.sha256, file?.durationMs, file?.bytes, claim.token.takeIf { state == "sending" },
                now.plusSeconds(60).sql().takeIf { state == "sending" }, now.sql(), claim.audio.id, claim.audio.generation, part.ordinal,
            ) == 1,
        )
    }

    /** 완성 파일의 검증 증거와 불변 객체 위치를 외부 쓰기에 앞서 보존한다. */
    fun reserve(claim: AudioClaim, key: String, file: VerifiedAudio, now: Instant) {
        check(
            jdbc.update(
                """
            UPDATE app.audio_resource SET storage_key=?,sha256=?,duration_ms=?,byte_length=?,mime_type='audio/mpeg',updated_at=GREATEST(updated_at,?)
            WHERE id=? AND storage_key IS NULL
                """.trimIndent(),
                key,
                file.sha256,
                file.durationMs,
                file.bytes,
                now.sql(),
                claim.audio.id,
            ) == 1,
        )
    }

    /** 자원 상태와 그 세대를 사용하는 준비 응답 버전을 함께 확정한다. */
    fun finish(claim: AudioClaim, state: String, now: Instant, next: Instant?, error: String?, attempts: Int = claim.audio.attempts.coerceAtMost(Int.MAX_VALUE - 1) + 1) {
        check(
            jdbc.update(
                """
            UPDATE app.audio_resource SET state=?,lease_token=NULL,lease_until=NULL,next_attempt_at=?,last_error_code=?,
              attempts=?,updated_at=GREATEST(updated_at,?) WHERE id=?
                """.trimIndent(),
                state,
                next?.sql(),
                error,
                attempts,
                now.sql(),
                claim.audio.id,
            ) == 1,
        )
        jdbc.update(
            """
            UPDATE app.audio_preparation SET state=?,last_error_code=?,version=version+1,updated_at=GREATEST(updated_at,?)
            WHERE resource_id=? AND resource_generation=? AND version<9007199254740991
              AND (state<>? OR last_error_code IS DISTINCT FROM ?::varchar)
            """.trimIndent(),
            state,
            error,
            now.sql(),
            claim.audio.id,
            claim.audio.generation,
            state,
            error,
        )
    }

    /** 자원의 파일은 검증 필드가 모두 존재할 때만 구성한다. */
    private fun file(row: ResultSet): VerifiedAudio? = row.getBytes("sha256")?.let { VerifiedAudio(row.getLong("duration_ms"), row.getLong("byte_length"), it) }

    /** SQL 행의 현재 상태와 보존 기한을 값으로 변환한다. */
    private fun resource(row: ResultSet): StoredAudio = StoredAudio(
        row.uuid("id"), row.uuid("story_id"), row.uuid("revision_id"), row.getString("representation"),
        row.getBytes("input_digest"), row.getString("voice_binding_id"), row.getString("state"), row.getLong("generation"),
        row.getString("storage_key"), file(row), row.getTimestamp("protected_until")?.toInstant(),
        row.getInt("segment_count"), row.getInt("input_utf16_length"), row.getString("segmentation_version"), row.getString("last_error_code"), row.getInt("attempts"),
    )

    /** PostgreSQL UUID의 타입을 그대로 유지한다. */
    private fun ResultSet.uuid(name: String): UUID = getObject(name, UUID::class.java)

    /** 타입 손실 없이 UTC 시각을 JDBC로 전달한다. */
    private fun Instant.sql(): Timestamp = Timestamp.from(this)
}
