package com.kostolany.server.community.infrastructure

import com.kostolany.server.community.application.ReportRecord
import com.kostolany.server.community.application.ReportResult
import com.kostolany.server.community.application.ReportSubmission
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.sql.ResultSet
import java.sql.Timestamp
import java.util.UUID

/** 신고 원본과 최초 결과를 하나의 행에서 관리한다. */
@Repository
class ReportRepository(private val jdbc: JdbcTemplate) {
    /** 신고 설명과 대상 본문을 결과 조회에서 읽지 않는다. */
    fun find(actor: UUID, operation: UUID): ReportRecord? = jdbc.query(
        "SELECT id,operation_id,blocked_writer_id,created_at,request_fingerprint FROM app.report WHERE actor_id=? AND operation_id=?",
        { row, _ -> ReportRecord(result(row), row.getBytes("request_fingerprint")) },
        actor,
        operation,
    ).singleOrNull()

    /** 실제 대상 종류에 해당하는 외래키만 기록하고 원본 행의 접수 결과를 반환한다. */
    fun insert(actor: UUID, input: ReportSubmission, fingerprint: ByteArray, discussion: UUID?, receipt: ReportResult): ReportResult = jdbc.query(
        """
        INSERT INTO app.report(id,actor_id,operation_id,request_fingerprint,target_kind,story_id,writer_id,list_id,response_id,discussion_id,reason,details,also_block,blocked_writer_id,created_at)
        VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)
        RETURNING id,operation_id,blocked_writer_id,created_at
        """.trimIndent(),
        { row, _ -> result(row) },
        receipt.id, actor, input.operationId, fingerprint, input.target.kind,
        input.target.id.takeIf { input.target.kind == "story" },
        input.target.id.takeIf { input.target.kind == "writer" },
        input.target.id.takeIf { input.target.kind == "list" },
        input.target.id.takeIf { input.target.kind == "response" },
        discussion, input.reason, input.details, input.alsoBlock, receipt.blockedWriterId, Timestamp.from(receipt.createdAt),
    ).single()

    /** 확정 결과에는 작성 당시의 식별자와 시각만 포함한다. */
    private fun result(row: ResultSet): ReportResult = ReportResult(
        row.getObject("id", UUID::class.java),
        row.getObject("operation_id", UUID::class.java),
        row.getObject("blocked_writer_id", UUID::class.java),
        row.getTimestamp("created_at").toInstant(),
    )
}
