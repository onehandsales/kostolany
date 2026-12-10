package com.kostolany.server.collections.application

import com.kostolany.server.account.application.AccountAccess
import com.kostolany.server.collections.infrastructure.VisitContexts
import com.kostolany.server.content.application.StoryReferences
import com.kostolany.server.library.application.Histories
import com.kostolany.server.library.application.ListMutations
import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.shared.application.VerifiedIdentity
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

/** 현재 이력 집합과 특정 글의 경계를 최초 승인 버전과 분리한다. */
data class HistoryChange(val version: Long, val clearGeneration: Long, val storyId: UUID?, val boundaryVersion: Long?, val entry: HistoryEntry?)

/** 인증 수명과 삭제 경계를 결속하여 늦은 방문이 삭제를 되돌리지 못하게 한다. */
@Service
class HistoryCommands(private val accounts: AccountAccess, private val histories: Histories, private val mutations: ListMutations, private val contexts: VisitContexts, private val queries: HistoryQueries, private val references: StoryReferences) {
    /** 전체 삭제 세대를 증가시키며 성공 replay는 새 세대의 방문을 제거하지 않는다. */
    @Transactional(rollbackFor = [Exception::class])
    fun clear(identity: VerifiedIdentity, operation: UUID, expectedGeneration: Long): ListMutation {
        val actor = accounts.require(identity.authSubject).id
        val kind = "library.history.clear"
        val fingerprint = listFingerprint(mapOf("actor" to actor, "commandKind" to kind, "expectedHistoryGeneration" to expectedGeneration))
        mutations.receipt(actor, kind, operation)?.let { listFingerprintMatches(it, fingerprint) }
        accounts.require(identity.authSubject, true)
        mutations.receipt(actor, kind, operation)?.let {
            listFingerprintMatches(it, fingerprint)
            return ListMutation(operation, it.version, true, current(actor, null))
        }
        val state = histories.state(actor)
        if (state.clearGeneration != expectedGeneration) listConflict("HISTORY_BOUNDARY_CHANGED")
        capacity(state.version, state.clearGeneration)
        val at = mutations.time()
        histories.clear(actor)
        histories.advance(actor, state, state.clearGeneration + 1)
        mutations.receipt(actor, kind, operation, actor, fingerprint, state.version + 1, null, null, at)
        return ListMutation(operation, state.version + 1, false, current(actor, null))
    }

    /** 이력이 없어도 명시 삭제는 새 경계를 확정하며 원문 접근을 요구하지 않는다. */
    @Transactional(rollbackFor = [Exception::class])
    fun delete(identity: VerifiedIdentity, story: UUID, operation: UUID, expectedBoundary: Long, expectedGeneration: Long): ListMutation {
        val actor = accounts.require(identity.authSubject).id
        val kind = "library.history.delete"
        val fingerprint = listFingerprint(mapOf("actor" to actor, "commandKind" to kind, "storyId" to story, "expectedBoundaryVersion" to expectedBoundary, "expectedClearGeneration" to expectedGeneration))
        mutations.receipt(actor, kind, operation)?.let { listFingerprintMatches(it, fingerprint) }
        accounts.require(identity.authSubject, true)
        mutations.receipt(actor, kind, operation)?.let {
            listFingerprintMatches(it, fingerprint)
            return ListMutation(operation, it.version, true, current(actor, it.target))
        }
        val state = histories.state(actor)
        val boundary = histories.boundaries(actor, setOf(story)).getValue(story)
        if (state.clearGeneration != expectedGeneration) listConflict("HISTORY_BOUNDARY_CHANGED")
        if (boundary != expectedBoundary) listConflict("VERSION_CONFLICT")
        if (!references.lockIdentity(story)) throw ApiFailure(HttpStatus.NOT_FOUND, "RESOURCE_UNAVAILABLE", "대상을 이용할 수 없습니다.")
        capacity(state.version, boundary)
        val at = mutations.time()
        histories.delete(actor, story)
        histories.boundary(actor, story, boundary, operation)
        histories.advance(actor, state)
        mutations.receipt(actor, kind, operation, story, fingerprint, state.version + 1, story, "history", at)
        return ListMutation(operation, state.version + 1, false, current(actor, story))
    }

    /** 과거 성공은 현재 경계와 접근 변경 뒤에도 재적용 없이 현재 결과만 확인한다. */
    @Transactional(rollbackFor = [Exception::class])
    fun visit(identity: VerifiedIdentity, operation: UUID, token: String): ListMutation {
        val actor = accounts.require(identity.authSubject).id
        val claims = contexts.verify(token, actor, identity.sessionId)
        val kind = "library.history.visit"
        val fingerprint = listFingerprint(mapOf("actor" to actor, "commandKind" to kind, "storyId" to claims.story, "visitContext" to token))
        mutations.receipt(actor, kind, operation)?.let { listFingerprintMatches(it, fingerprint) }
        accounts.require(identity.authSubject, true)
        mutations.receipt(actor, kind, operation)?.let {
            listFingerprintMatches(it, fingerprint)
            return ListMutation(operation, it.version, true, current(actor, it.target))
        }
        val state = histories.state(actor)
        val boundary = histories.boundaries(actor, setOf(claims.story)).getValue(claims.story)
        if (state.clearGeneration != claims.generation || boundary != claims.boundary) listConflict("HISTORY_BOUNDARY_CHANGED")
        queries.accessible(actor, claims.story, true)
        capacity(state.version, boundary)
        val at = mutations.time()
        histories.boundary(actor, claims.story, boundary, operation)
        histories.visit(actor, claims.story, operation, claims.observedAt, state.clearGeneration, boundary + 1)
        histories.advance(actor, state)
        mutations.receipt(actor, kind, operation, claims.story, fingerprint, state.version + 1, claims.story, "history", at)
        return ListMutation(operation, state.version + 1, false, current(actor, claims.story))
    }

    /** 증가할 원본만 상한을 검사하며 기존 성공 표식 확인에는 재적용하지 않는다. */
    private fun capacity(vararg versions: Long) {
        if (versions.any { it == 9007199254740991L }) listConflict("VERSION_EXHAUSTED")
    }

    /** 본인의 방문 결과는 원문 접근 철회 뒤에도 허용된 개인 경계와 함께 조회한다. */
    private fun current(actor: UUID, story: UUID?): ListCurrent {
        val state = histories.state(actor)
        val boundary = story?.let { histories.boundaries(actor, setOf(it)).getValue(it) }
        val entry = story?.let { queries.entries(actor, histories.read(actor, listOf(it))).singleOrNull() }
        return AvailableListResult(HistoryChange(state.version, state.clearGeneration, story, boundary, entry))
    }
}
