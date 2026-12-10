package com.kostolany.server.library.infrastructure

import com.kostolany.server.library.application.HistoryRecord
import com.kostolany.server.library.application.HistoryState
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.sql.Timestamp
import java.time.Instant
import java.util.UUID

/** library 원본만 읽으며 원문 접근과 카드 투영은 조율 계층에 맡긴다. */
@Repository
class HistoryRepository(private val jdbc: JdbcTemplate) {
    /** 페이지와 무관하게 본인의 모든 활성 방문을 삭제한다. */
    fun clear(actor: UUID) {
        jdbc.update("DELETE FROM app.reading_history WHERE user_id=?", actor)
    }

    /** 본인의 지정 글 방문만 물리 삭제하고 글별 경계는 남긴다. */
    fun delete(actor: UUID, story: UUID) {
        jdbc.update("DELETE FROM app.reading_history WHERE user_id=? AND story_id=?", actor, story)
    }

    /** 방문 또는 명시 삭제가 확정한 새 경계를 원본 CAS로 보존한다. */
    fun boundary(actor: UUID, story: UUID, expected: Long, operation: UUID) {
        check(jdbc.update("INSERT INTO app.history_story_boundary(user_id,story_id,version,last_operation_id) VALUES(?,?,?,?) ON CONFLICT(user_id,story_id) DO UPDATE SET version=EXCLUDED.version,last_operation_id=EXCLUDED.last_operation_id WHERE app.history_story_boundary.version=?", actor, story, expected + 1, operation, expected) == 1)
    }

    /** 방문 시각은 서명된 관측값이며 같은 글의 활성 행만 갱신한다. */
    fun visit(actor: UUID, story: UUID, operation: UUID, at: Instant, generation: Long, boundary: Long) {
        check(jdbc.update("INSERT INTO app.reading_history(user_id,story_id,visit_id,visited_at,clear_generation,story_boundary_version) VALUES(?,?,?,?,?,?) ON CONFLICT(user_id,story_id) DO UPDATE SET visit_id=EXCLUDED.visit_id,visited_at=EXCLUDED.visited_at,clear_generation=EXCLUDED.clear_generation,story_boundary_version=EXCLUDED.story_boundary_version", actor, story, operation, Timestamp.from(at), generation, boundary) == 1)
    }

    /** 이력 승인만 증가시키고 개인 강조 집합 버전은 보존한다. */
    fun advance(actor: UUID, expected: HistoryState, generation: Long = expected.clearGeneration) {
        jdbc.update("INSERT INTO app.library_user_state(user_id) VALUES(?) ON CONFLICT(user_id) DO NOTHING", actor)
        check(jdbc.update("UPDATE app.library_user_state SET history_collection_version=history_collection_version+1,history_clear_generation=? WHERE user_id=? AND history_collection_version=? AND history_clear_generation=?", generation, actor, expected.version, expected.clearGeneration) == 1)
    }

    /** 집합 행이 없을 때만 가상0을 사용한다. */
    fun state(actor: UUID): HistoryState = jdbc.query("SELECT history_collection_version,history_clear_generation FROM app.library_user_state WHERE user_id=?", { r, _ -> HistoryState(r.getLong(1), r.getLong(2)) }, actor).singleOrNull() ?: HistoryState()

    /** 명시 대상의 삭제 경계를 한 번에 읽고 없는 대상은 가상0으로 채운다. */
    fun boundaries(actor: UUID, stories: Set<UUID>): Map<UUID, Long> {
        if (stories.isEmpty()) return emptyMap()
        val stored = jdbc.query("SELECT story_id,version FROM app.history_story_boundary WHERE user_id=? AND story_id=ANY(?::uuid[])", { r, _ -> r.getObject(1, UUID::class.java) to r.getLong(2) }, actor, stories.joinToString(",", "{", "}")).toMap()
        return stories.associateWith { stored[it] ?: 0 }
    }

    /** 필터는 DB에 적용하며 원문이 미가용해도 본인 방문 원본을 제거하지 않는다. */
    fun read(actor: UUID, stories: List<UUID>?): List<HistoryRecord> = jdbc.query("SELECT story_id,visited_at,story_boundary_version FROM app.reading_history WHERE user_id=? AND (?::uuid[] IS NULL OR story_id=ANY(?::uuid[])) ORDER BY visited_at DESC,story_id ASC", { r, _ -> HistoryRecord(r.getObject(1, UUID::class.java), r.getTimestamp(2).toInstant(), r.getLong(3)) }, actor, stories?.joinToString(",", "{", "}"), stories?.joinToString(",", "{", "}"))
}
