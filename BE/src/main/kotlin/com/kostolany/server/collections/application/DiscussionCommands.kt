package com.kostolany.server.collections.application

import com.kostolany.server.account.application.AccountAccess
import com.kostolany.server.catalog.application.Target
import com.kostolany.server.community.application.Discussions
import com.kostolany.server.community.application.Relationships
import com.kostolany.server.community.application.ResponseWrites
import com.kostolany.server.community.application.preferenceVersion
import com.kostolany.server.library.application.ListMutations
import com.kostolany.server.shared.api.ApiFailure
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

/** 토론 관리와 개인 반응은 원본 소유 모듈의 공개 계약으로 한 거래에 확정한다. */
@Service
class DiscussionCommands(private val accounts: AccountAccess, private val access: ClapQueries, private val queries: DiscussionQueries, private val discussions: Discussions, private val relationships: Relationships, private val writes: ResponseWrites, private val mutations: ListMutations) {
    /** 현재 토론 소유자는 개별 숨김만 승인하며 자식과 차단 원본은 변경하지 않는다. */
    @Transactional(rollbackFor = [Exception::class])
    fun visibility(subject: UUID, id: UUID, operation: UUID, expected: Long, hidden: Boolean): ListMutation {
        val actor = accounts.require(subject).id
        val kind = "community.response.visibility"
        val fingerprint = listFingerprint(mapOf("actor" to actor, "commandKind" to kind, "response" to id, "hidden" to hidden, "expectedVersion" to expected))
        mutations.receipt(actor, kind, operation)?.let { listFingerprintMatches(it, fingerprint) }
        accounts.require(subject, true)
        val target = discussions.target(id) ?: listUnavailable()
        val available = access.available(actor, target, true)
        val discussion = checkNotNull(discussions.find(target, true))
        mutations.receipt(actor, kind, operation)?.let {
            listFingerprintMatches(it, fingerprint)
            check(it.resultKind == "response" && it.result == id)
            return ListMutation(operation, it.version, true, queries.visibilityResult(actor, target, id, available))
        }
        if (!available) listUnavailable()
        if (!queries.commandView(actor, target).canManage) forbidden()
        check(writes.lock(id, discussion.id))
        val row = discussions.payloads(setOf(id)).getValue(id).response
        if (row.deleted) listConflict("RESPONSE_REMOVED")
        preferenceVersion(row.version, expected)
        if (discussion.responsesVersion == 9007199254740991) listConflict("VERSION_EXHAUSTED")
        val at = mutations.time(maxOf(row.createdAt, row.editedAt ?: row.createdAt))
        writes.visibility(id, discussion.id, hidden)
        mutations.receipt(actor, kind, operation, id, fingerprint, expected + 1, id, "response", at)
        return ListMutation(operation, expected + 1, false, queries.visibilityResult(actor, target, id, true))
    }

    /** 현재 소유자가 토론 상태를 승인하며 최초 작성과 동일한 대상 잠금을 사용한다. */
    @Transactional(rollbackFor = [Exception::class])
    fun state(subject: UUID, target: Target, operation: UUID, expected: Long, state: String): ListMutation {
        require(state in setOf("open", "closed", "hidden"))
        val actor = accounts.require(subject).id
        val kind = "community.discussion.state"
        val fingerprint = listFingerprint(mapOf("actor" to actor, "commandKind" to kind, "target" to target, "state" to state, "expectedVersion" to expected))
        mutations.receipt(actor, kind, operation)?.let { listFingerprintMatches(it, fingerprint) }
        accounts.require(subject, true)
        val available = access.available(actor, target, true)
        val before = discussions.find(target, true)
        mutations.receipt(actor, kind, operation)?.let {
            listFingerprintMatches(it, fingerprint)
            check(it.resultKind == "discussion" && it.result == before?.id)
            return ListMutation(operation, it.version, true, queries.stateResult(actor, target, checkNotNull(it.result), available))
        }
        if (!available) listUnavailable()
        if (!queries.commandView(actor, target).canManage) forbidden()
        preferenceVersion(before?.version ?: 0, expected)
        val at = mutations.time()
        val id = before?.id ?: writes.start(target)
        writes.state(id, state, expected + 1)
        mutations.receipt(actor, kind, operation, target.id, fingerprint, expected + 1, id, "discussion", at)
        return ListMutation(operation, expected + 1, false, queries.stateResult(actor, target, id, true))
    }

    /** 소유자만의 관리 권한을 응답 작성권과 구분해 거절한다. */
    private fun forbidden(): Nothing = throw ApiFailure(HttpStatus.FORBIDDEN, "ACTION_NOT_ALLOWED", "현재 이 작업을 할 수 없어요.")

    /** 개인 반응은 전체 토론 상태와 개별 응답 접근을 구분하고 삭제와 같은 잠금으로 직렬화한다. */
    @Transactional(rollbackFor = [Exception::class])
    fun react(subject: UUID, id: UUID, operation: UUID, expected: Long, active: Boolean): ListMutation {
        val actor = accounts.require(subject).id
        val kind = "community.response.react"
        val fingerprint = listFingerprint(mapOf("actor" to actor, "commandKind" to kind, "response" to id, "active" to active, "expectedContributionVersion" to expected))
        mutations.receipt(actor, kind, operation)?.let { listFingerprintMatches(it, fingerprint) }
        accounts.require(subject, true)
        val target = discussions.target(id) ?: listUnavailable()
        val available = access.available(actor, target, true)
        val discussion = checkNotNull(discussions.find(target, true))
        mutations.receipt(actor, kind, operation)?.let {
            listFingerprintMatches(it, fingerprint)
            return ListMutation(operation, it.version, true, queries.reactionResult(actor, target, id, available))
        }
        if (!available) listUnavailable()
        check(writes.lock(id, discussion.id))
        val row = discussions.payloads(setOf(id)).getValue(id).response
        if (row.authorId == actor) throw ApiFailure(HttpStatus.FORBIDDEN, "SELF_REACTION_NOT_ALLOWED", "본인 응답에는 반응할 수 없어요.")
        if (row.authorId in relationships.read(actor).blocked) throw ApiFailure(HttpStatus.FORBIDDEN, "ACTION_NOT_ALLOWED", "현재 이 작업을 할 수 없어요.")
        if (row.deleted) listConflict("RESPONSE_REMOVED")
        if (row.hidden) listConflict("RESPONSE_NOT_WRITABLE")
        preferenceVersion(discussions.reactions(setOf(id), actor)[id]?.version ?: 0, expected)
        if (discussion.responsesVersion == 9007199254740991) listConflict("VERSION_EXHAUSTED")
        val at = mutations.time()
        writes.react(actor, id, discussion.id, active)
        mutations.receipt(actor, kind, operation, id, fingerprint, expected + 1, null, null, at)
        return ListMutation(operation, expected + 1, false, queries.reactionResult(actor, target, id, true))
    }
}
