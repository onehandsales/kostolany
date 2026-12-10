package com.kostolany.server.collections.application

import com.kostolany.server.account.application.AccountAccess
import com.kostolany.server.library.application.HighlightRecord
import com.kostolany.server.library.application.Highlights
import com.kostolany.server.library.application.ListMutations
import com.kostolany.server.reading.application.PassageReading
import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.shared.application.VerifiedIdentity
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.util.UUID

/** 강조 집합의 현재 버전과 해당 명령 결과 행의 현재 생존 여부를 구분한다. */
data class HighlightChange(val version: Long, val item: HighlightView?)

/** 현재 선택 검증과 개인 snapshot 및 집합 승인 표식을 하나의 거래로 조율한다. */
@Service
class HighlightCommands(private val accounts: AccountAccess, private val highlights: Highlights, private val mutations: ListMutations, private val reading: PassageReading, private val queries: HighlightQueries) {
    /** 본인 snapshot과 집합만 삭제하며 이전 성공은 새 범위 저장의 ID에 적용하지 않는다. */
    @Transactional(rollbackFor = [Exception::class])
    fun delete(identity: VerifiedIdentity, id: UUID, operation: UUID, expected: Long, collection: Long): ListMutation {
        val actor = accounts.require(identity.authSubject).id
        val kind = "library.highlight.delete"
        val fingerprint = listFingerprint(mapOf("actor" to actor, "commandKind" to kind, "highlightId" to id, "expectedVersion" to expected, "expectedCollectionVersion" to collection))
        mutations.receipt(actor, kind, operation)?.let { listFingerprintMatches(it, fingerprint) }
        accounts.require(identity.authSubject, true)
        mutations.receipt(actor, kind, operation)?.let {
            listFingerprintMatches(it, fingerprint)
            return ListMutation(operation, it.version, true, current(actor, checkNotNull(it.result)))
        }
        val row = highlights.find(actor, id) ?: throw ApiFailure(HttpStatus.NOT_FOUND, "RESOURCE_UNAVAILABLE", "강조를 이용할 수 없습니다.")
        if (row.version != expected) listConflict("VERSION_CONFLICT")
        capacity(actor, collection)
        val at = mutations.time(row.createdAt)
        highlights.delete(actor, id, expected)
        highlights.advance(actor, collection)
        mutations.receipt(actor, kind, operation, id, fingerprint, collection + 1, id, "highlight", at)
        return ListMutation(operation, collection + 1, false, current(actor, id))
    }

    /** 현재 권한 검사보다 성공 표식을 먼저 재확인하고 새 저장에만 현재 선택을 요구한다. */
    @Transactional(rollbackFor = [Exception::class])
    fun add(identity: VerifiedIdentity, operation: UUID, expected: Long, passage: HighlightPassage): ListMutation {
        val actor = accounts.require(identity.authSubject).id
        val kind = "library.highlight.add"
        val fingerprint = listFingerprint(mapOf("actor" to actor, "commandKind" to kind, "storyId" to passage.storyId, "contentVersion" to passage.contentVersion, "start" to passage.start, "end" to passage.end, "text" to passage.text, "expectedCollectionVersion" to expected))
        mutations.receipt(actor, kind, operation)?.let { listFingerprintMatches(it, fingerprint) }
        accounts.require(identity.authSubject, true)
        mutations.receipt(actor, kind, operation)?.let {
            listFingerprintMatches(it, fingerprint)
            return ListMutation(operation, it.version, true, current(actor, checkNotNull(it.result)))
        }
        capacity(actor, expected)
        val value = reading.resolve(actor, passage.storyId, passage.contentVersion, passage.start, passage.end, passage.text)
        val previous = highlights.range(actor, value.storyId, value.revisionId, value.representation, value.start, value.end)
        val at = mutations.time(previous?.createdAt ?: Instant.EPOCH)
        val row = previous ?: HighlightRecord(UUID.randomUUID(), value.storyId, value.revisionId, value.representation, value.start, value.end, value.text, value.title, value.authorName, 1, at).also { highlights.create(actor, it) }
        highlights.advance(actor, expected)
        mutations.receipt(actor, kind, operation, actor, fingerprint, expected + 1, row.id, "highlight", at)
        return ListMutation(operation, expected + 1, false, current(actor, row.id))
    }

    /** 집합 CAS와 상한은 같은 값의 새 승인에도 적용하고 정상 replay에는 재적용하지 않는다. */
    private fun capacity(actor: UUID, expected: Long) {
        if (highlights.version(actor) != expected) listConflict("VERSION_CONFLICT")
        if (expected == 9007199254740991L) listConflict("VERSION_EXHAUSTED")
    }

    /** 삭제된 결과를 같은 범위의 새 행으로 바꾸지 않으며 개인 snapshot은 Block 뒤에도 유지한다. */
    private fun current(actor: UUID, id: UUID): ListCurrent {
        val row = highlights.find(actor, id)
        val item = row?.let { queries.view(it, it.storyId in queries.open(actor, listOf(it))) }
        return AvailableListResult(HighlightChange(highlights.version(actor), item))
    }
}
