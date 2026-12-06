package com.kostolany.server.account.infrastructure

import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.sql.Timestamp
import java.time.Instant
import java.util.UUID

/** 성공 명령의 지문과 버전만 보관하고 개인 입력이나 과거 응답을 복제하지 않는다. */
data class AccountReceipt(val fingerprint: ByteArray, val version: Long)

/** 통합 DDL의 DB-SYS-01 물리 이름을 사용해 계정 명령의 최소 근거를 저장한다. */
@Repository
class AccountReceiptRepository(private val jdbc: JdbcTemplate) {
    /** 사용자·명령 종류·ID를 모두 조건에 넣어 다른 명령의 성공을 재사용하지 않는다. */
    fun find(actor: UUID, kind: String, operation: UUID): AccountReceipt? = jdbc.query("SELECT request_fingerprint,applied_version FROM app.command_receipt WHERE actor_id=? AND command_kind=? AND operation_id=? AND target_id=?", { row, _ -> AccountReceipt(row.getBytes(1), row.getLong(2)) }, actor, kind, operation, actor).singleOrNull()

    /** 원본과 동일 transaction에서 성공 표식만 삽입한다. */
    fun insert(actor: UUID, kind: String, operation: UUID, fingerprint: ByteArray, version: Long, at: Instant) {
        jdbc.update("INSERT INTO app.command_receipt(actor_id,command_kind,operation_id,target_id,request_fingerprint,applied_version,completed_at) VALUES (?,?,?,?,?,?,?)", actor, kind, operation, actor, fingerprint, version, Timestamp.from(at))
    }
}
