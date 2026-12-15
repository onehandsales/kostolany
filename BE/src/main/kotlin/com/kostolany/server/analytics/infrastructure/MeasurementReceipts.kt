package com.kostolany.server.analytics.infrastructure

import com.fasterxml.jackson.databind.ObjectMapper
import com.kostolany.server.analytics.application.MeasurementObservation
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.sql.Timestamp
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

/** 접수 재확인에는 독자 범위와 정규 입력 해시만 읽는다. */
internal data class MeasurementReceipt(val scope: ByteArray, val fingerprint: ByteArray)

/** 기존 ANA03과 ANA06을 사용해 최소 관찰 근거와 작성자별 순번을 저장한다. */
@Repository
internal class MeasurementReceipts(private val jdbc: JdbcTemplate, private val json: ObjectMapper) {
    /** 기존 접수에서 방문·관찰 원문과 처리 상태를 읽지 않는다. */
    fun find(eventId: UUID): MeasurementReceipt? = jdbc.query(
        "SELECT reader_scope_hash,payload_hash FROM app.measurement_receipt WHERE event_id=?",
        { row, _ -> MeasurementReceipt(row.getBytes(1), row.getBytes(2)) },
        eventId,
    ).singleOrNull()

    /** 잠근 작성자의 기존 종료 경계와 안전 정수 상한 아래에서만 순번을 할당한다. */
    fun nextSequence(author: UUID, observedDate: LocalDate): Long? {
        jdbc.update("INSERT INTO app.measurement_author_state(author_id) VALUES(?) ON CONFLICT (author_id) DO NOTHING", author)
        return jdbc.query(
            """
            UPDATE app.measurement_author_state
            SET last_intake_sequence=last_intake_sequence+1,updated_at=GREATEST(updated_at,statement_timestamp())
            WHERE author_id=? AND last_intake_sequence<9007199254740991
                AND (admission_closed_before IS NULL OR admission_closed_before<=?)
            RETURNING last_intake_sequence
            """.trimIndent(),
            { row, _ -> row.getLong(1) },
            author,
            observedDate,
        ).singleOrNull()
    }

    /** 발급 실패가 기존 정리 경계에 따른 것인지 확인한다. */
    fun closed(author: UUID, observedDate: LocalDate): Boolean = jdbc.queryForObject(
        "SELECT coalesce(admission_closed_before>?,false) FROM app.measurement_author_state WHERE author_id=?",
        Boolean::class.javaObjectType,
        observedDate,
        author,
    ) == true

    /** 다른 작성자와 접수 키가 경합하면 호출자가 같은 거래의 순번 갱신도 되돌린다. */
    fun insert(input: MeasurementObservation, scope: ByteArray, fingerprint: ByteArray, policy: String, author: UUID, intake: Long, receivedAt: Instant): Boolean = jdbc.update(
        """
        INSERT INTO app.measurement_receipt(event_id,reader_scope_hash,visit_id,visit_sequence,story_id,revision_id,payload_hash,
            policy_version,observed_at,received_at,evidence,author_id,intake_sequence)
        VALUES(?,?,?,?,?,?,?,?,?,?,?::jsonb,?,?) ON CONFLICT (event_id) DO NOTHING
        """.trimIndent(),
        input.eventId, scope, input.visitId, input.sequence, input.storyId, input.revisionId, fingerprint,
        policy, Timestamp.from(input.observedAt), Timestamp.from(receivedAt), json.writeValueAsString(input.evidence), author, intake,
    ) == 1
}
