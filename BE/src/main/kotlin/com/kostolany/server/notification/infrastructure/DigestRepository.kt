package com.kostolany.server.notification.infrastructure

import com.kostolany.server.notification.application.DigestIssue
import org.springframework.dao.DataRetrievalFailureException
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.sql.ResultSet
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.UUID

/** 소유권을 확인한 발행분의 공개 필드와 불변 구성 버전을 보관한다. */
internal data class StoredDigestIssue(val issue: DigestIssue, val version: Long)

/** 읽을 수 있는 글의 편성 위치는 커서 발급에만 사용한다. */
internal data class DigestEntry(val storyId: UUID, val position: Int)

/** 발행분과 현재 공개 및 개인 필터 원본을 조회 전용으로 결합한다. */
@Repository
internal class DigestRepository(private val jdbc: JdbcTemplate) {
    /** 발행 시각과 UUID의 기존 복합 인덱스로 최근 열 호까지만 읽는다. */
    fun recent(actor: UUID): List<DigestIssue> = jdbc.query(
        "SELECT id,published_at,issue_date FROM app.digest_issue WHERE recipient_id=? ORDER BY published_at DESC,id ASC LIMIT 10",
        { row, _ -> issue(row) },
        actor,
    )

    /** 최근 열 호를 벗어난 발행분도 실제 소유자가 같으면 조회한다. */
    fun owned(actor: UUID, id: UUID): StoredDigestIssue? = jdbc.query(
        "SELECT id,published_at,issue_date,version FROM app.digest_issue WHERE id=? AND recipient_id=?",
        { row, _ -> StoredDigestIssue(issue(row), row.getLong("version")) },
        id,
        actor,
    ).singleOrNull()

    /** 현재 발행·차단·음소거 조건을 적용한 뒤 편성 순서로 다음 페이지 표식 한 건까지 읽는다. */
    fun visibleEntries(actor: UUID, id: UUID, after: Int, count: Int): List<DigestEntry> = jdbc.query(
        """
        SELECT e.story_id,e.position,coalesce(r.kind=s.kind AND r.selection_schema_version=1,false) AS revision_valid
        FROM app.digest_entry e
        JOIN app.digest_issue i ON i.id=e.issue_id
        JOIN app.story s ON s.id=e.story_id
        LEFT JOIN app.published_revision r ON r.id=s.current_revision_id AND r.story_id=s.id
        WHERE e.issue_id=? AND i.recipient_id=? AND e.position>?
          AND (s.visibility='public' OR (s.visibility='unlisted' AND s.author_id=i.recipient_id))
          AND NOT EXISTS (SELECT 1 FROM app.block b WHERE b.actor_id=i.recipient_id AND b.writer_id=s.author_id AND b.active)
          AND NOT EXISTS (SELECT 1 FROM app.mute m WHERE m.actor_id=i.recipient_id AND m.writer_id=s.author_id AND m.active)
          AND NOT EXISTS (SELECT 1 FROM app.mute m WHERE m.actor_id=i.recipient_id AND m.publication_id=s.publication_id AND m.active)
        ORDER BY e.position ASC
        LIMIT ?
        """.trimIndent(),
        { row, _ ->
            if (!row.getBoolean("revision_valid")) throw DataRetrievalFailureException("Invalid current Digest story revision")
            DigestEntry(row.getObject("story_id", UUID::class.java), row.getInt("position"))
        },
        id,
        actor,
        after,
        count,
    )

    /** 저장된 날짜와 UTC 발행 시각이 공개 형식으로 표현되는지 확인한다. */
    private fun issue(row: ResultSet): DigestIssue {
        val date = row.getObject("issue_date", LocalDate::class.java)
        val publishedAt = row.getTimestamp("published_at").toInstant()
        if (date.year !in 0..9999 || publishedAt.atOffset(ZoneOffset.UTC).year !in 0..9999) {
            throw DataRetrievalFailureException("Invalid stored Digest publication time")
        }
        return DigestIssue(row.getObject("id", UUID::class.java), publishedAt, date)
    }
}
