package com.kostolany.server.community.infrastructure
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.sql.Timestamp
import java.time.Instant
import java.util.UUID
/** 이번 네 개인 설정 명령의 성공 표식만 저장하고 업무 상태 검증은 application에 둔다. */
@Repository
class PreferenceReceipts(private val jdbc: JdbcTemplate) {
    /** 대상 ID가 달라도 같은 actor·명령·operation을 찾아 입력 충돌을 검출한다. */
    fun find(actor: UUID, kind: String, operation: UUID): FollowReceipt? {
        require(kind in setOf("community.email.set", "community.mute.set", "community.block.set", "community.hidden.set"))
        return jdbc.query("SELECT request_fingerprint,applied_version FROM app.command_receipt WHERE actor_id=? AND command_kind=? AND operation_id=?", { r, _ -> FollowReceipt(r.getBytes(1), r.getLong(2)) }, actor, kind, operation).singleOrNull()
    }

    /** 승인 시각과 최소 결과만 원본 변경의 같은 거래에 기록한다. */
    fun save(actor: UUID, kind: String, operation: UUID, target: UUID, fingerprint: ByteArray, version: Long, at: Instant) {
        require(kind in setOf("community.email.set", "community.mute.set", "community.block.set", "community.hidden.set"))
        jdbc.update("INSERT INTO app.command_receipt(actor_id,command_kind,operation_id,target_id,request_fingerprint,applied_version,completed_at) VALUES(?,?,?,?,?,?,?)", actor, kind, operation, target, fingerprint, version, Timestamp.from(at))
    }
}
