package com.kostolany.server.community.application

import com.kostolany.server.catalog.application.Target
import com.kostolany.server.community.domain.ResponseBodies
import com.kostolany.server.community.infrastructure.FollowStorage
import com.kostolany.server.community.infrastructure.ReportRepository
import com.kostolany.server.shared.api.queryInvalid
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.util.UUID

/** 최초 신고 접수의 제한된 결과만 공개한다. */
data class ReportResult(val id: UUID, val operationId: UUID, val blockedWriterId: UUID?, val createdAt: Instant, val state: String = "accepted")

/** 신고 원본 행에서 입력 지문과 최초 접수 결과만 읽는다. */
data class ReportRecord(val result: ReportResult, val fingerprint: ByteArray)

/** 유형별 신고 대상과 클라이언트가 승인한 차단 의도를 전달한다. */
data class ReportSubmission(val operationId: UUID, val target: Target, val parent: Target?, val reason: String, val details: String, val alsoBlock: Boolean, val expectedBlockVersion: Long?) {
    /** 저장 가능한 원시 UTF-16 설명만 허용하고 내용을 바꾸지 않는다. */
    init {
        if (details.length > 2000 || !ResponseBodies.unicode(details)) queryInvalid("/details")
    }
}

/** 커뮤니티 소유의 신고 원본을 호출자의 거래 안에서 확정한다. */
@Service
@Transactional(propagation = Propagation.MANDATORY)
class Reports(private val repository: ReportRepository, private val clock: FollowStorage) {
    /** 행위자와 명령 식별자가 일치하는 접수만 읽는다. */
    fun find(actor: UUID, operation: UUID): ReportRecord? = repository.find(actor, operation)

    /** 실제로 확정된 차단과 신고 원본을 같은 거래에 기록한다. */
    fun accept(actor: UUID, input: ReportSubmission, fingerprint: ByteArray, discussion: UUID?, blockedWriter: UUID?, blockTime: Instant?): ReportResult {
        val result = ReportResult(UUID.randomUUID(), input.operationId, blockedWriter, blockTime ?: clock.time(Instant.EPOCH))
        return repository.insert(actor, input, fingerprint, discussion, result)
    }
}
