package com.kostolany.server.library.infrastructure

import com.kostolany.server.library.application.HighlightRecord
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.sql.ResultSet
import java.sql.Timestamp
import java.util.UUID

/** library 소유 강조와 개인 집합 버전만 조회하며 원문 접근은 소유 모듈에 맡긴다. */
@Repository
class HighlightRepository(private val jdbc: JdbcTemplate) {
    /** 소유권과 항목 CAS를 원본 삭제에도 결속하며 집합과 receipt는 같은 거래에서 확정한다. */
    fun delete(actor: UUID, id: UUID, expected: Long) {
        check(jdbc.update("DELETE FROM app.highlight WHERE owner_id=? AND id=? AND version=?", actor, id, expected) == 1)
    }

    /** 결과 ID는 현재 같은 범위의 다른 강조가 아니라 최초 승인한 행만 가리킨다. */
    fun find(actor: UUID, id: UUID): HighlightRecord? = jdbc.query("SELECT * FROM app.highlight WHERE owner_id=? AND id=?", { r, _ -> record(r) }, actor, id).singleOrNull()

    /** actor와 Story 잠금 아래 활성 범위의 자연 중복을 확인한다. */
    fun range(actor: UUID, story: UUID, revision: UUID, representation: String, start: Int, end: Int): HighlightRecord? = jdbc.query("SELECT * FROM app.highlight WHERE owner_id=? AND story_id=? AND revision_id=? AND representation=? AND start_utf16=? AND end_utf16=?", { r, _ -> record(r) }, actor, story, revision, representation, start, end).singleOrNull()

    /** 최초 강조의 저장 시각과 서버 표시 snapshot을 같은 원본 행에 보관한다. */
    fun create(actor: UUID, row: HighlightRecord) {
        check(jdbc.update("INSERT INTO app.highlight(id,owner_id,story_id,revision_id,representation,start_utf16,end_utf16,quote,title_snapshot,author_name_snapshot,version,created_at) VALUES(?,?,?,?,?,?,?,?,?,?,?,?)", row.id, actor, row.storyId, row.revisionId, row.representation, row.start, row.end, row.quote, row.title, row.authorName, row.version, Timestamp.from(row.createdAt)) == 1)
    }

    /** 무행 최초 명령을 생성하되 강조 집합 외의 이력 버전과 세대를 보존한다. */
    fun advance(actor: UUID, expected: Long) {
        jdbc.update("INSERT INTO app.library_user_state(user_id) VALUES(?) ON CONFLICT(user_id) DO NOTHING", actor)
        check(jdbc.update("UPDATE app.library_user_state SET highlight_collection_version=highlight_collection_version+1 WHERE user_id=? AND highlight_collection_version=?", actor, expected) == 1)
    }

    /** 집합 무행과 조회 장애를 구분하고 무행에만 가상0을 적용한다. */
    fun version(actor: UUID): Long = jdbc.queryForList("SELECT highlight_collection_version FROM app.library_user_state WHERE user_id=?", Long::class.java, actor).singleOrNull() ?: 0

    /** 필터와 정렬을 실제 DB에 적용하고 저장 snapshot은 현재 원문 필터로 제거하지 않는다. */
    fun read(actor: UUID, story: UUID?, version: String?): List<HighlightRecord> = jdbc.query("SELECT * FROM app.highlight WHERE owner_id=? AND (?::uuid IS NULL OR story_id=?) AND (?::text IS NULL OR 'cv1:'||revision_id::text||':'||representation=?) ORDER BY created_at DESC,id ASC", { r, _ -> record(r) }, actor, story, story, version, version)

    /** 저장 당시 구절 문자열은 정규화하거나 현재 본문으로 바꾸지 않는다. */
    private fun record(r: ResultSet): HighlightRecord = HighlightRecord(r.getObject("id", UUID::class.java), r.getObject("story_id", UUID::class.java), r.getObject("revision_id", UUID::class.java), r.getString("representation"), r.getInt("start_utf16"), r.getInt("end_utf16"), r.getString("quote"), r.getString("title_snapshot"), r.getString("author_name_snapshot"), r.getLong("version"), r.getTimestamp("created_at").toInstant())
}
