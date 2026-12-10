package com.kostolany.server.collections.application

import com.kostolany.server.account.application.AccountAccess
import com.kostolany.server.catalog.application.Target
import com.kostolany.server.community.application.Discussions
import com.kostolany.server.community.application.Relationships
import com.kostolany.server.community.application.ResponseQuote
import com.kostolany.server.community.application.ResponseWrites
import com.kostolany.server.library.application.ListMutations
import com.kostolany.server.reading.application.PassageReading
import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.shared.api.queryInvalid
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

/** 응답 명령은 actor와 대상 및 토론을 잠가 현재 권한과 원본 및 성공 표식을 함께 확정한다. */
@Service
class ResponseCommands(private val accounts: AccountAccess, private val access: ClapQueries, private val queries: DiscussionQueries, private val discussions: Discussions, private val relationships: Relationships, private val writes: ResponseWrites, private val passages: PassageReading, private val mutations: ListMutations) {
    /** 전체 토론 숨김과 닫힘에서도 본인 원문은 정리하되 현재 상위 접근은 검사한다. */
    @Transactional(rollbackFor = [Exception::class])
    fun delete(subject: UUID, id: UUID, operation: UUID, expected: Long): ListMutation {
        val actor = accounts.require(subject).id
        val kind = "community.response.delete"
        val fingerprint = listFingerprint(mapOf("actor" to actor, "commandKind" to kind, "responseId" to id, "expectedVersion" to expected))
        mutations.receipt(actor, kind, operation)?.let { listFingerprintMatches(it, fingerprint) }
        accounts.require(subject, true)
        val target = discussions.target(id) ?: listUnavailable()
        val available = access.available(actor, target, true)
        val discussion = checkNotNull(discussions.find(target, true))
        mutations.receipt(actor, kind, operation)?.let {
            listFingerprintMatches(it, fingerprint)
            check(it.resultKind == "response" && it.result == id)
            return ListMutation(operation, it.version, true, queries.commandResult(actor, target, id, available))
        }
        if (!available) listUnavailable()
        check(writes.lock(id, discussion.id))
        val row = checkNotNull(discussions.payloads(setOf(id))[id]).response
        if (row.authorId != actor) forbidden()
        if (row.deleted) listConflict("RESPONSE_REMOVED")
        if (row.hidden) listConflict("RESPONSE_NOT_WRITABLE")
        if (row.version != expected) listConflict("VERSION_CONFLICT")
        if (row.version == 9007199254740991 || discussion.responsesVersion == 9007199254740991) listConflict("VERSION_EXHAUSTED")
        if (writes.lockActiveReactions(id).any { it == 9007199254740991 }) listConflict("VERSION_EXHAUSTED")
        val at = mutations.time(maxOf(row.createdAt, row.editedAt ?: row.createdAt))
        writes.delete(id, discussion.id)
        mutations.receipt(actor, kind, operation, id, fingerprint, row.version + 1, id, "response", at)
        return ListMutation(operation, row.version + 1, false, queries.commandResult(actor, target, id, true))
    }

    /** 본인 응답의 승인 버전만 CAS하며 과거 성공은 현재 결과만 확인한다. */
    @Transactional(rollbackFor = [Exception::class])
    fun edit(subject: UUID, id: UUID, operation: UUID, expected: Long, raw: String): ListMutation {
        val body = writes.normalize(raw)
        val actor = accounts.require(subject).id
        val kind = "community.response.edit"
        val fingerprint = listFingerprint(mapOf("actor" to actor, "commandKind" to kind, "responseId" to id, "expectedVersion" to expected, "body" to body))
        mutations.receipt(actor, kind, operation)?.let { listFingerprintMatches(it, fingerprint) }
        accounts.require(subject, true)
        val target = discussions.target(id) ?: listUnavailable()
        val available = access.available(actor, target, true)
        val discussion = checkNotNull(discussions.find(target, true))
        mutations.receipt(actor, kind, operation)?.let {
            listFingerprintMatches(it, fingerprint)
            check(it.resultKind == "response" && it.result == id)
            return ListMutation(operation, it.version, true, queries.commandResult(actor, target, id, available))
        }
        if (!available) listUnavailable()
        check(writes.lock(id, discussion.id))
        val row = checkNotNull(discussions.payloads(setOf(id))[id]).response
        if (row.authorId != actor) forbidden()
        if (row.deleted) listConflict("RESPONSE_REMOVED")
        if (row.hidden || discussion.state != "open") listConflict("RESPONSE_NOT_WRITABLE")
        if (row.version != expected) listConflict("VERSION_CONFLICT")
        if (row.version == 9007199254740991 || discussion.responsesVersion == 9007199254740991) listConflict("VERSION_EXHAUSTED")
        val at = mutations.time(maxOf(row.createdAt, row.editedAt ?: row.createdAt))
        writes.edit(id, discussion.id, body, at)
        mutations.receipt(actor, kind, operation, id, fingerprint, row.version + 1, id, "response", at)
        return ListMutation(operation, row.version + 1, false, queries.commandResult(actor, target, id, true))
    }

    /** 같은 작성 명령은 생성 식별자를 재사용하며 늦은 재전송에 현재 본문을 다시 적용하지 않는다. */
    @Transactional(rollbackFor = [Exception::class])
    fun create(subject: UUID, target: Target, operation: UUID, raw: String, parent: UUID?, quote: HighlightPassage?): ListMutation {
        val body = writes.normalize(raw)
        quote?.let { writes.quoteInput(it.contentVersion, it.start, it.end, it.text) }
        if (quote != null && (target.kind != "story" || quote.storyId != target.id)) queryInvalid("/quote")
        val actor = accounts.require(subject).id
        val kind = "community.response.create"
        val fingerprint = listFingerprint(mapOf("actor" to actor, "commandKind" to kind, "target" to target, "body" to body, "parentId" to parent, "quote" to quote))
        mutations.receipt(actor, kind, operation)?.let { listFingerprintMatches(it, fingerprint) }
        accounts.require(subject, true)
        val available = access.available(actor, target, true)
        mutations.receipt(actor, kind, operation)?.let {
            listFingerprintMatches(it, fingerprint)
            check(it.resultKind == "response")
            discussions.find(target, true)
            return ListMutation(operation, it.version, true, queries.commandResult(actor, target, checkNotNull(it.result), available))
        }
        if (!available) listUnavailable()
        val resolved = quote?.let { passages.resolve(actor, it.storyId, it.contentVersion, it.start, it.end, it.text) }
        val row = discussions.find(target, true) ?: run {
            writes.start(target)
            checkNotNull(discussions.find(target, true))
        }
        if (row.state != "open") listConflict("RESPONSE_NOT_WRITABLE")
        val view = queries.commandView(actor, target)
        val blocked = relationships.read(actor).blocked
        if (parent != null) {
            if (!writes.lock(parent, row.id)) listConflict("RESPONSE_NOT_WRITABLE")
            val tree = discussions.tree(row, if (view.canManage) blocked else emptySet())
            val node = tree.byId[parent]
            if (node == null || node.deleted) listConflict("RESPONSE_NOT_WRITABLE")
            if (node.authorId in blocked) forbidden()
        }
        if (row.responsesVersion == 9007199254740991) listConflict("VERSION_EXHAUSTED")
        val id = UUID.randomUUID()
        val at = mutations.time()
        writes.create(id, row.id, actor, parent, body, resolved?.let { ResponseQuote(it.storyId, it.revisionId, it.representation, it.start, it.end, it.text) }, at)
        mutations.receipt(actor, kind, operation, target.id, fingerprint, 1, id, "response", at)
        return ListMutation(operation, 1, false, queries.commandResult(actor, target, id, true))
    }

    /** 응답 계약의 권한 오류는 목록 관리의 FORBIDDEN과 구분한다. */
    private fun forbidden(): Nothing = throw ApiFailure(HttpStatus.FORBIDDEN, "ACTION_NOT_ALLOWED", "이 응답 작업을 수행할 수 없어요.")
}
