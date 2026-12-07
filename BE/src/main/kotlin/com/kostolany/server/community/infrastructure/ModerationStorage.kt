package com.kostolany.server.community.infrastructure
import com.kostolany.server.catalog.application.Target
import com.kostolany.server.community.application.ModerationEntry
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.sql.Timestamp
import java.time.Instant
import java.util.UUID
/** 개인 설정의 표시 시각과 공개 값의 수명을 구분한다. */
data class ModerationRecord(val value: ModerationEntry, val updatedAt: Instant)

/** community 소유의 세 개인 설정 원본만 읽고 타 모듈 원본은 수정하지 않는다. */
@Repository
class ModerationStorage(private val jdbc: JdbcTemplate) {
    /** 본인과 대상 작가의 차단 표식을 잠가 현재 버전을 반환한다. */
    fun block(actor: UUID, writer: UUID): ModerationRecord? = jdbc.query("SELECT active,version,updated_at FROM app.block WHERE actor_id=? AND writer_id=? FOR UPDATE", { r, _ -> ModerationRecord(ModerationEntry(Target("writer", writer), r.getBoolean(1), r.getLong(2)), r.getTimestamp(3).toInstant()) }, actor, writer).singleOrNull()

    /** 차단 해제도 버전 표식을 남기며 타 관계·댓글·저장 원본을 수정하지 않는다. */
    fun saveBlock(actor: UUID, writer: UUID, before: ModerationRecord?, active: Boolean, at: Instant): ModerationEntry {
        val value = ModerationEntry(Target("writer", writer), active, (before?.value?.version ?: 0) + 1)
        val updated = if (before?.value?.active == active) before.updatedAt else at
        if (before == null) {
            jdbc.update("INSERT INTO app.block(actor_id,writer_id,active,version,updated_at) VALUES(?,?,?,?,?)", actor, writer, active, value.version, Timestamp.from(updated))
        } else {
            check(jdbc.update("UPDATE app.block SET active=?,version=?,updated_at=? WHERE actor_id=? AND writer_id=?", active, value.version, Timestamp.from(updated), actor, writer) == 1)
        }
        return value
    }

    /** 대상별 음소거 행만 잠그고 종류를 SQL 허용 목록으로 제한한다. */
    fun mute(actor: UUID, target: Target): ModerationRecord? {
        require(target.kind in setOf("writer", "publication"))
        return jdbc.query("SELECT active,version,updated_at FROM app.mute WHERE actor_id=? AND target_kind=? AND ${target.kind}_id=? FOR UPDATE", { r, _ -> ModerationRecord(ModerationEntry(target, r.getBoolean(1), r.getLong(2)), r.getTimestamp(3).toInstant()) }, actor, target.kind, target.id).singleOrNull()
    }

    /** 해제도 최소 표식을 보존하며 상태 불변 명령은 표시 시각을 바꾸지 않는다. */
    fun saveMute(actor: UUID, target: Target, before: ModerationRecord?, active: Boolean, at: Instant): ModerationEntry {
        require(target.kind in setOf("writer", "publication"))
        val value = ModerationEntry(target, active, (before?.value?.version ?: 0) + 1)
        val updated = if (before?.value?.active == active) before.updatedAt else at
        if (before == null) {
            jdbc.update("INSERT INTO app.mute(id,actor_id,target_kind,${target.kind}_id,active,version,updated_at) VALUES(?,?,?,?,?,?,?)", UUID.randomUUID(), actor, target.kind, target.id, active, value.version, Timestamp.from(updated))
        } else {
            check(jdbc.update("UPDATE app.mute SET active=?,version=?,updated_at=? WHERE actor_id=? AND target_kind=? AND ${target.kind}_id=?", active, value.version, Timestamp.from(updated), actor, target.kind, target.id) == 1)
        }
        return value
    }

    /** 숨김의 scope 참조는 소유자 복합 외래키로 보장되며 종료 상태를 해제로 해석하지 않는다. */
    fun read(actor: UUID, kind: String): List<ModerationRecord> {
        val projection = when (kind) {
            "mutes" -> "SELECT target_kind,coalesce(writer_id,publication_id),active,version,NULL::uuid,NULL::uuid,updated_at FROM app.mute"
            "blocks" -> "SELECT 'writer',writer_id,active,version,NULL::uuid,NULL::uuid,updated_at FROM app.block"
            "hiddenStories" -> "SELECT 'story',story_id,active,version,hide_operation_id,scope_id,updated_at FROM app.hidden_story"
            else -> error("unsupported moderation kind")
        }
        return jdbc.query("$projection WHERE actor_id=?", { r, _ -> ModerationRecord(ModerationEntry(Target(r.getString(1), r.getObject(2, UUID::class.java)), r.getBoolean(3), r.getLong(4), r.getObject(5, UUID::class.java), r.getObject(6, UUID::class.java)), r.getTimestamp(7).toInstant()) }, actor)
    }
}
