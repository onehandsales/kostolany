package com.kostolany.server.library.application

import com.fasterxml.jackson.databind.json.JsonMapper
import com.kostolany.server.library.infrastructure.ScopeReceipt
import com.kostolany.server.library.infrastructure.ScopeRepository
import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.shared.api.RetryHint
import com.kostolany.server.shared.application.VerifiedIdentity
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.security.MessageDigest
import java.time.Instant
import java.util.UUID

/** 현재 인증 수명에 속한 scope만 성공 응답에 공개한다. */
data class AvailableScope(val value: ScopeSnapshot, val status: String = "available")

/** 최초 승인 버전과 현재 종결 상태를 구분한다. */
data class ScopeResult(val operationId: UUID, val appliedVersion: Long, val replayed: Boolean, val current: AvailableScope)

/** 작업 수명과 제거 원문 정리와 영수증을 동일 application 거래에서 확정한다. */
@Service
class ScopeCommands(private val actors: ScopeActorAccess, private val scopes: ScopeAccess, private val repository: ScopeRepository) {
    /** 첫 종료도 표식을 남기며 다른 세션은 성공 재전송 경로에서도 차단한다. */
    @Transactional(rollbackFor = [Exception::class])
    fun set(identity: VerifiedIdentity, id: UUID, operation: UUID, expected: Long, state: String): ScopeResult {
        val actor = actors.require(identity.authSubject)
        val fingerprint = MessageDigest.getInstance("SHA-256").digest(JsonMapper.builder().build().writeValueAsBytes(sortedMapOf("actor" to actor.toString(), "commandKind" to "library.scope.set", "scopeId" to id.toString(), "authSessionId" to identity.sessionId.toString(), "expectedVersion" to expected, "state" to state)))
        scopes.find(actor, identity.sessionId, id)
        repository.receipt(actor, operation)?.let { return replay(actor, identity.sessionId, id, operation, fingerprint, it) }
        actors.require(identity.authSubject, true)
        val before = repository.find(id, true)
        if (before != null && (before.actor != actor || before.session != identity.sessionId)) scopeUnavailable()
        repository.receipt(actor, operation)?.let { return replay(actor, identity.sessionId, id, operation, fingerprint, it) }
        if (before?.value?.state == "ended" && state == "active") throw ApiFailure(HttpStatus.CONFLICT, "SCOPE_ENDED", "종료된 작업은 다시 사용할 수 없어요.")
        val version = before?.value?.version ?: 0
        if (version != expected) throw ApiFailure(HttpStatus.CONFLICT, "VERSION_CONFLICT", "작업 상태를 다시 확인해 주세요.", RetryHint.RELOAD)
        if (version == 9007199254740991L) throw ApiFailure(HttpStatus.CONFLICT, "VERSION_EXHAUSTED", "저장 버전 한도에 도달했어요.")
        val at = repository.time(before?.endedAt ?: before?.createdAt ?: Instant.EPOCH)
        val saved = ScopeSnapshot(id, state, version + 1)
        if (before == null) {
            if (!repository.insert(actor, identity.sessionId, saved, at)) scopeUnavailable()
        } else {
            repository.update(saved, before, at)
        }
        if (state == "ended") repository.endRemovals(actor, id)
        repository.receipt(actor, operation, id, fingerprint, saved.version, at)
        return ScopeResult(operation, saved.version, false, AvailableScope(saved))
    }

    /** 과거 active 성공도 현재 ended를 반환하며 수명을 재활성화하지 않는다. */
    private fun replay(actor: UUID, session: UUID, id: UUID, operation: UUID, fingerprint: ByteArray, receipt: ScopeReceipt): ScopeResult {
        if (!MessageDigest.isEqual(fingerprint, receipt.fingerprint)) throw ApiFailure(HttpStatus.CONFLICT, "OPERATION_CONFLICT", "같은 명령 ID의 입력이 달라요.")
        val value = checkNotNull(scopes.find(actor, session, id)).value
        check(value.version >= receipt.version)
        return ScopeResult(operation, receipt.version, true, AvailableScope(value))
    }
}
