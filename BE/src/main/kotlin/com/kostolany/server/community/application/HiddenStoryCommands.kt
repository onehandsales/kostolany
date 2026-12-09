package com.kostolany.server.community.application
import com.fasterxml.jackson.databind.json.JsonMapper
import com.kostolany.server.account.application.AccountAccess
import com.kostolany.server.catalog.application.Target
import com.kostolany.server.community.infrastructure.FollowReceipt
import com.kostolany.server.community.infrastructure.FollowStorage
import com.kostolany.server.community.infrastructure.HiddenStoryStorage
import com.kostolany.server.community.infrastructure.PreferenceReceipts
import com.kostolany.server.content.application.StoryReferences
import com.kostolany.server.library.application.ScopeAccess
import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.shared.application.VerifiedIdentity
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.security.MessageDigest
import java.time.Instant
import java.util.UUID
/** 특정 숨김의 Undo와 과거 성공 확인을 서로 다른 경로로 처리한다. */
@Service
class HiddenStoryCommands(private val accounts: AccountAccess, private val scopes: ScopeAccess, private val stories: StoryReferences, private val relationships: Relationships, private val storage: HiddenStoryStorage, private val receipts: PreferenceReceipts, private val clock: FollowStorage) {
    /** actor와 scope와 Story 순으로 잠근 뒤 원본·시각·최소 성공 표식을 함께 확정한다. */
    @Transactional(rollbackFor = [Exception::class])
    fun set(identity: VerifiedIdentity, story: UUID, scope: UUID, operation: UUID, expected: Long, hidden: Boolean, hideOperation: UUID?): ModerationResult {
        val actor = accounts.require(identity.authSubject).id
        val kind = "community.hidden.set"
        val fingerprint = MessageDigest.getInstance("SHA-256").digest(JsonMapper.builder().build().writeValueAsBytes(sortedMapOf("actor" to actor.toString(), "commandKind" to kind, "storyId" to story.toString(), "scopeId" to scope.toString(), "authSessionId" to identity.sessionId.toString(), "expectedVersion" to expected, "hidden" to hidden, "hideOperationId" to hideOperation?.toString())))
        scopes.find(actor, identity.sessionId, scope)
        val observed = receipts.find(actor, kind, operation)
        if (observed != null && !MessageDigest.isEqual(fingerprint, observed.fingerprint)) preferenceConflict("OPERATION_CONFLICT")
        accounts.require(identity.authSubject, true)
        scopes.find(actor, identity.sessionId, scope, true)
        receipts.find(actor, kind, operation)?.let { return replay(actor, identity.sessionId, story, scope, operation, fingerprint, it) }
        val lifetime = scopes.requireActive(actor, identity.sessionId, scope)
        if (!accessible(actor, story, true)) unavailable()
        val before = storage.find(actor, story, true)
        preferenceVersion(before?.value?.version ?: 0, expected)
        if (!hidden && (before?.value?.active != true || before.value.hideOperationId != hideOperation || before.value.scopeId != scope)) preferenceConflict("UNDO_INVALIDATED")
        val at = clock.time(maxOf(before?.updatedAt ?: Instant.EPOCH, lifetime.timeFloor))
        val value = ModerationEntry(Target("story", story), hidden, (before?.value?.version ?: 0) + 1, if (hidden) operation else null, if (hidden) scope else null)
        storage.save(actor, value, at)
        receipts.save(actor, kind, operation, story, fingerprint, value.version, at)
        return ModerationResult(operation, value.version, false, AvailableModeration(value))
    }

    /** 종료 여부는 재적용 조건이지만 세션 소유권은 과거 성공 공개에도 필수다. */
    private fun replay(actor: UUID, session: UUID, story: UUID, scope: UUID, operation: UUID, fingerprint: ByteArray, receipt: FollowReceipt): ModerationResult {
        if (!MessageDigest.isEqual(fingerprint, receipt.fingerprint)) preferenceConflict("OPERATION_CONFLICT")
        checkNotNull(scopes.find(actor, session, scope))
        val value = storage.find(actor, story)?.value
        val current = if (accessible(actor, story, false) && value != null) {
            check(value.version >= receipt.version)
            AvailableModeration(value)
        } else {
            UnavailableModeration(story)
        }
        return ModerationResult(operation, receipt.version, true, current)
    }

    /** Mute·HiddenStory는 직접 접근 금지가 아니며 개인 필터 조회 실패를 허용으로 바꾸지 않는다. */
    private fun accessible(actor: UUID, story: UUID, lock: Boolean): Boolean {
        val current = stories.find(story, lock) ?: return false
        return current.authorId !in relationships.read(actor).blocked
    }

    /** 현재 접근 불가인 글의 상세 존재를 공개하지 않는다. */
    private fun unavailable(): Nothing = throw ApiFailure(HttpStatus.NOT_FOUND, "RESOURCE_UNAVAILABLE", "글을 사용할 수 없어요.")
}
