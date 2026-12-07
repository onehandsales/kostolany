package com.kostolany.server.community.infrastructure
import com.kostolany.server.catalog.application.Target
import com.kostolany.server.community.application.Relationship
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.sql.Timestamp
import java.time.Instant
import java.util.UUID
/** 관계 원본의 실제 시각과 공개 projection을 분리한다. */
data class FollowRecord(val id: UUID, val value: Relationship, val updatedAt: Instant, val followedAt: Instant?)

/** 다른 대상 재사용까지 검출하도록 요청 지문을 키 전체로 찾는다. */
data class FollowReceipt(val fingerprint: ByteArray, val version: Long)

/** community 명령의 원본과 DB-SYS-01 성공 표식을 같은 거래에서 저장한다. */
@Repository
class FollowStorage(private val jdbc: JdbcTemplate) {
    /** 선택 종류를 허용 목록으로 제한한 후 관계 행을 잠그거나 조회한다. */
    fun find(actor: UUID, target: Target, lock: Boolean = false): FollowRecord? {
        require(target.kind in setOf("writer", "publication", "topic"))
        return jdbc.query("SELECT id,active,writer_email_enabled,version,updated_at,followed_at FROM app.follow WHERE actor_id=? AND target_kind=? AND ${target.kind}_id=?" + if (lock) " FOR UPDATE" else "", { r, _ -> FollowRecord(r.getObject(1, UUID::class.java), Relationship(target, r.getBoolean(2), r.getBoolean(3), r.getLong(4)), r.getTimestamp(5).toInstant(), r.getTimestamp(6)?.toInstant()) }, actor, target.kind, target.id).singleOrNull()
    }

    /** 저장 시각은 잠금 후 서버 시각과 이전 원본 시각 중 늦은 값으로 고정한다. */
    fun time(floor: Instant): Instant = checkNotNull(jdbc.queryForObject("SELECT greatest(clock_timestamp()::timestamptz(3),?::timestamptz)", Timestamp::class.java, Timestamp.from(floor))).toInstant()

    /** 같은 상태 명령은 버전만 승인하고 실제 상태 변경 때만 표시 시각을 갱신한다. */
    fun save(actor: UUID, target: Target, current: FollowRecord?, active: Boolean, at: Instant): Relationship {
        val before = current?.value ?: Relationship(target)
        val email = active && before.active && before.emailEnabled
        val followed = if (!active) null else current?.followedAt ?: at
        val updated = if (current != null && before.active == active && before.emailEnabled == email) current.updatedAt else at
        val version = before.version + 1
        if (current == null) {
            jdbc.update("INSERT INTO app.follow(id,actor_id,target_kind,${target.kind}_id,active,writer_email_enabled,version,updated_at,followed_at) VALUES(?,?,?,?,?,?,?,?,?)", UUID.randomUUID(), actor, target.kind, target.id, active, email, version, Timestamp.from(updated), followed?.let(Timestamp::from))
        } else {
            check(jdbc.update("UPDATE app.follow SET active=?,writer_email_enabled=?,version=?,updated_at=?,followed_at=? WHERE id=? AND actor_id=?", active, email, version, Timestamp.from(updated), followed?.let(Timestamp::from), current.id, actor) == 1)
        }
        return Relationship(target, active, email, version)
    }

    /** 이메일 선택은 현재 Follow만 변경하고 가입 시각과 같은 값의 표시 시각을 보존한다. */
    fun saveEmail(actor: UUID, current: FollowRecord, enabled: Boolean, at: Instant): Relationship {
        check(current.value.active && current.value.target.kind == "writer")
        val version = current.value.version + 1
        val updated = if (current.value.emailEnabled == enabled) current.updatedAt else at
        check(jdbc.update("UPDATE app.follow SET writer_email_enabled=?,version=?,updated_at=? WHERE actor_id=? AND id=?", enabled, version, Timestamp.from(updated), actor, current.id) == 1)
        return current.value.copy(emailEnabled = enabled, version = version)
    }

    /** actor·명령·operation의 원래 키로 찾아 대상 변경도 지문 충돌로 처리한다. */
    fun receipt(actor: UUID, operation: UUID): FollowReceipt? = jdbc.query("SELECT request_fingerprint,applied_version FROM app.command_receipt WHERE actor_id=? AND command_kind='community.follow.set' AND operation_id=?", { r, _ -> FollowReceipt(r.getBytes(1), r.getLong(2)) }, actor, operation).singleOrNull()

    /** 원문·이메일·토큰 없이 승인 버전과 지문만 기록한다. */
    fun receipt(actor: UUID, target: Target, operation: UUID, fingerprint: ByteArray, version: Long, at: Instant) {
        jdbc.update("INSERT INTO app.command_receipt(actor_id,command_kind,operation_id,target_id,request_fingerprint,applied_version,completed_at) VALUES (?,'community.follow.set',?,?,?,?,?)", actor, operation, target.id, fingerprint, version, Timestamp.from(at))
    }
}
