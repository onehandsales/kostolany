package com.kostolany.server.collections.application

import com.fasterxml.jackson.annotation.JsonUnwrapped
import com.kostolany.server.account.application.AccountAccess
import com.kostolany.server.account.application.PublicProfiles
import com.kostolany.server.catalog.application.Target
import com.kostolany.server.community.application.Discussions
import com.kostolany.server.community.application.ModerationCommands
import com.kostolany.server.community.application.Relationships
import com.kostolany.server.community.application.ReportRecord
import com.kostolany.server.community.application.ReportResult
import com.kostolany.server.community.application.ReportSubmission
import com.kostolany.server.community.application.Reports
import com.kostolany.server.community.application.ResponseWrites
import com.kostolany.server.content.application.StoryReferences
import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.shared.api.RetryHint
import com.kostolany.server.shared.api.queryInvalid
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.security.MessageDigest
import java.util.UUID

/** 접수 결과의 최상위 필드에 이번 응답의 재전송 여부를 추가한다. */
data class ReportAcceptance(@get:JsonUnwrapped val result: ReportResult, val replayed: Boolean)

/** 대상 접근과 서버 작성자를 검사하여 신고와 선택 차단을 함께 확정한다. */
@Service
class ReportCommands(
    private val accounts: AccountAccess,
    private val profiles: PublicProfiles,
    private val stories: StoryReferences,
    private val lists: ListQueries,
    private val discussions: Discussions,
    private val responses: ResponseWrites,
    private val relationships: Relationships,
    private val moderation: ModerationCommands,
    private val reports: Reports,
) {
    /** 신고자 소유의 최초 결과만 읽으며 조회 중에는 업무 원본을 변경하지 않는다. */
    @Transactional(readOnly = true)
    fun result(subject: UUID, operation: UUID): ReportResult {
        val actor = accounts.require(subject).id
        return reports.find(actor, operation)?.result
            ?: throw ApiFailure(HttpStatus.NOT_FOUND, "OPERATION_NOT_FOUND", "확정된 신고를 아직 확인할 수 없어요.", RetryHint.CHECK_OPERATION)
    }

    /** 같은 명령을 먼저 확인하고 새 신고만 대상과 차단의 현재 조건을 검사한다. */
    @Transactional(rollbackFor = [Exception::class])
    fun submit(subject: UUID, input: ReportSubmission): ReportAcceptance {
        val actor = accounts.require(subject).id
        val fingerprint = listFingerprint(
            mapOf(
                "target" to input.target.key(),
                "parent" to input.parent?.key(),
                "reason" to input.reason,
                "details" to input.details,
                "alsoBlock" to input.alsoBlock,
                "expectedBlockVersion" to input.expectedBlockVersion,
            ),
        )
        reports.find(actor, input.operationId)?.let { return replay(it, fingerprint) }
        accounts.require(subject, lock = true)
        reports.find(actor, input.operationId)?.let { return replay(it, fingerprint) }

        val (writer, discussion) = destination(actor, input)
        if (writer == actor) throw ApiFailure(HttpStatus.FORBIDDEN, "ACTION_NOT_ALLOWED", "본인 대상을 신고할 수 없어요.")
        val blockedWriter = if (input.alsoBlock) writer ?: queryInvalid("/alsoBlock") else null
        val at = blockedWriter?.let { moderation.blockForReport(actor, it, checkNotNull(input.expectedBlockVersion)) }
        return ReportAcceptance(reports.accept(actor, input, fingerprint, discussion, blockedWriter, at), false)
    }

    /** 내용이 달라진 같은 식별자를 거절하고 최초 접수의 결과만 반환한다. */
    private fun replay(record: ReportRecord, fingerprint: ByteArray): ReportAcceptance {
        if (!MessageDigest.isEqual(record.fingerprint, fingerprint)) listConflict("OPERATION_CONFLICT")
        return ReportAcceptance(record.result, true)
    }

    /** 토론 소속과 현재 화면에서 신고할 수 있는 응답 작성자를 서버에서 확인한다. */
    private fun destination(actor: UUID, input: ReportSubmission): Pair<UUID?, UUID?> {
        val target = input.target
        if (target.kind != "response") return targetWriter(actor, target) to null
        val parent = discussions.target(target.id) ?: unavailable()
        val owner = targetWriter(actor, parent)
        val discussion = discussions.find(parent, lock = true) ?: unavailable()
        if (!responses.lock(target.id, discussion.id)) unavailable()
        val ownerBlocks = if (owner == actor) relationships.read(actor).blocked else emptySet()
        val node = discussions.tree(discussion, ownerBlocks).byId[target.id]?.takeUnless { it.deleted } ?: unavailable()
        if (parent != input.parent) queryInvalid("/parent")
        return node.authorId to discussion.id
    }

    /** 실제 개인 작가만 반환하고 출판물 목록의 공개 소유자를 개인으로 해석하지 않는다. */
    private fun targetWriter(actor: UUID, target: Target): UUID? = when (target.kind) {
        "story" -> {
            val story = stories.find(target.id, lock = true) ?: unavailable()
            if (story.authorId in relationships.read(actor).blocked) unavailable()
            story.authorId
        }
        "list" -> (lists.available(actor, target.id, lock = true) ?: unavailable()).ownerUser
        "writer" -> profiles.read(setOf(target.id))[target.id]?.id ?: unavailable()
        else -> error("Unsupported report target")
    }

    /** 현재 신고할 수 없는 대상의 상세 상태를 공개하지 않는다. */
    private fun unavailable(): Nothing = throw ApiFailure(HttpStatus.NOT_FOUND, "RESOURCE_UNAVAILABLE", "신고 대상을 사용할 수 없어요.")
}
