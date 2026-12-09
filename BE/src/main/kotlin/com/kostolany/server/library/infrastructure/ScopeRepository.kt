package com.kostolany.server.library.infrastructure

import com.kostolany.server.library.application.ScopeSnapshot
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.sql.Timestamp
import java.time.Instant
import java.util.UUID

/** scope의 불변 소유권과 종결 시각을 저장 계층 안에서 보존한다. */
data class ScopeRecord(val actor: UUID, val session: UUID, val value: ScopeSnapshot, val createdAt: Instant, val endedAt: Instant?)

/** scope 명령의 최소 성공 표식은 당시 승인 버전과 지문만 보존한다. */
data class ScopeReceipt(val fingerprint: ByteArray, val version: Long)

/** library 소유 scope와 제거 복구 원문을 같은 거래에서 변경한다. */
@Repository
class ScopeRepository(private val jdbc: JdbcTemplate) {
    /** 원본 소유권을 함께 읽으며 쓰기에서는 FK 참조와 양립하는 행 잠금을 사용한다. */
    fun find(id: UUID, lock: Boolean = false): ScopeRecord? = jdbc.query("SELECT actor_id,auth_session_id,state,version,created_at,ended_at FROM app.library_undo_scope WHERE id=?${if (lock) " FOR NO KEY UPDATE" else ""}", { r, _ -> ScopeRecord(r.getObject(1, UUID::class.java), r.getObject(2, UUID::class.java), ScopeSnapshot(id, r.getString(3), r.getLong(4)), r.getTimestamp(5).toInstant(), r.getTimestamp(6)?.toInstant()) }, id).singleOrNull()

    /** 다른 actor가 같은 UUID를 먼저 확보해도 실패한 거래에서 계속 조회하지 않는다. */
    fun insert(actor: UUID, session: UUID, value: ScopeSnapshot, at: Instant): Boolean = jdbc.update("INSERT INTO app.library_undo_scope(id,actor_id,auth_session_id,state,version,created_at,ended_at) VALUES(?,?,?,?,?,?,?) ON CONFLICT(id) DO NOTHING", value.id, actor, session, value.state, value.version, Timestamp.from(at), if (value.state == "ended") Timestamp.from(at) else null) == 1

    /** 동일 종결 상태의 새 명령도 버전만 증가시키고 최초 종결 시각은 유지한다. */
    fun update(value: ScopeSnapshot, before: ScopeRecord, at: Instant) {
        val ended = before.endedAt ?: if (value.state == "ended") at else null
        check(jdbc.update("UPDATE app.library_undo_scope SET state=?,version=?,ended_at=? WHERE id=?", value.state, value.version, ended?.let(Timestamp::from), value.id) == 1)
    }

    /** 활성 복구 자료만 종결하며 이미 복원·무효화된 최소 결과와 숨김 원본은 보존한다. */
    fun endRemovals(actor: UUID, scope: UUID) {
        jdbc.query("SELECT id FROM app.list_item_removal WHERE actor_id=? AND scope_id=? AND state='active' ORDER BY id FOR UPDATE", { r, _ -> r.getObject(1, UUID::class.java) }, actor, scope)
        jdbc.update("UPDATE app.list_item_removal SET state='ended',note_snapshot=NULL,previous_story_id=NULL,next_story_id=NULL,original_index=NULL WHERE actor_id=? AND scope_id=? AND state='active'", actor, scope)
    }

    /** 잠금을 얻은 뒤 DB 시각을 읽고 기존 원본보다 과거 시각으로 확정하지 않는다. */
    fun time(floor: Instant): Instant = jdbc.queryForObject("SELECT greatest(date_trunc('milliseconds',clock_timestamp()),?::timestamptz)", Timestamp::class.java, Timestamp.from(floor))!!.toInstant()

    /** scope 명령만 조회하며 같은 ID를 다른 대상으로 재사용한 경우도 찾는다. */
    fun receipt(actor: UUID, operation: UUID): ScopeReceipt? = jdbc.query("SELECT request_fingerprint,applied_version FROM app.command_receipt WHERE actor_id=? AND command_kind='library.scope.set' AND operation_id=?", { r, _ -> ScopeReceipt(r.getBytes(1), r.getLong(2)) }, actor, operation).singleOrNull()

    /** 원본 변경과 동일 거래에 입력 전문 없는 성공 표식을 저장한다. */
    fun receipt(actor: UUID, operation: UUID, target: UUID, fingerprint: ByteArray, version: Long, at: Instant) {
        jdbc.update("INSERT INTO app.command_receipt(actor_id,command_kind,operation_id,target_id,request_fingerprint,applied_version,completed_at) VALUES(?,'library.scope.set',?,?,?,?,?)", actor, operation, target, fingerprint, version, Timestamp.from(at))
    }
}
