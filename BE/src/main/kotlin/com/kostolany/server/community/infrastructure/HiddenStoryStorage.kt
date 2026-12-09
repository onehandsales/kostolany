package com.kostolany.server.community.infrastructure
import com.kostolany.server.catalog.application.Target
import com.kostolany.server.community.application.ModerationEntry
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.sql.Timestamp
import java.time.Instant
import java.util.UUID
/** 글별 숨김의 현재 특정 명령과 작업 수명 참조를 원자적으로 저장한다. */
@Repository
class HiddenStoryStorage(private val jdbc: JdbcTemplate) {
    /** 무행과 해제 후 버전 표식을 구별하며 쓰기에는 행 잠금을 사용한다. */
    fun find(actor: UUID, story: UUID, lock: Boolean = false): ModerationRecord? = jdbc.query("SELECT active,version,hide_operation_id,scope_id,updated_at FROM app.hidden_story WHERE actor_id=? AND story_id=?${if (lock) " FOR UPDATE" else ""}", { r, _ -> ModerationRecord(ModerationEntry(Target("story", story), r.getBoolean(1), r.getLong(2), r.getObject(3, UUID::class.java), r.getObject(4, UUID::class.java)), r.getTimestamp(5).toInstant()) }, actor, story).singleOrNull()

    /** 해제도 행을 유지하며 새 숨김은 새로운 Undo 대상 명령과 수명으로 교체한다. */
    fun save(actor: UUID, value: ModerationEntry, at: Instant) {
        jdbc.update("INSERT INTO app.hidden_story(actor_id,story_id,active,version,hide_operation_id,scope_id,updated_at) VALUES(?,?,?,?,?,?,?) ON CONFLICT(actor_id,story_id) DO UPDATE SET active=excluded.active,version=excluded.version,hide_operation_id=excluded.hide_operation_id,scope_id=excluded.scope_id,updated_at=excluded.updated_at", actor, value.target.id, value.active, value.version, value.hideOperationId, value.scopeId, Timestamp.from(at))
    }
}
