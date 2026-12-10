package com.kostolany.server.collections.application

import com.kostolany.server.account.application.AccountAccess
import com.kostolany.server.community.application.Relationships
import com.kostolany.server.library.application.ListMutations
import com.kostolany.server.library.application.ListRecord
import com.kostolany.server.library.application.Lists
import com.kostolany.server.library.application.SavedListRecord
import com.kostolany.server.shared.application.VerifiedIdentity
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.util.UUID

/** 본인의 저장 관계 버전과 현재 공개 가능한 목록 세대를 구분한다. */
data class SavedState(val listId: UUID, val saved: Boolean, val version: Long, val publicEpoch: Long?)

/** 저장자와 목록 잠금 아래 공개 수명·관계 CAS·최소 receipt를 원자적으로 확정한다. */
@Service
class SavedListCommands(private val accounts: AccountAccess, private val lists: Lists, private val mutations: ListMutations, private val relationships: Relationships) {
    /** 과거 성공을 먼저 확인하고 새 저장에만 현재 공개 접근과 공개 세대를 요구한다. */
    @Transactional(rollbackFor = [Exception::class])
    fun set(identity: VerifiedIdentity, id: UUID, operation: UUID, expected: Long, saved: Boolean, expectedEpoch: Long?): ListMutation {
        val actor = accounts.require(identity.authSubject).id
        val kind = "library.saved.set"
        val fingerprint = listFingerprint(mapOf("actor" to actor, "commandKind" to kind, "listId" to id, "saved" to saved, "expectedVersion" to expected, "expectedPublicEpoch" to expectedEpoch))
        mutations.receipt(actor, kind, operation)?.let { listFingerprintMatches(it, fingerprint) }
        accounts.require(identity.authSubject, true)
        val list = lists.find(id, true)
        mutations.receipt(actor, kind, operation)?.let {
            listFingerprintMatches(it, fingerprint)
            return ListMutation(operation, it.version, true, current(actor, id, list))
        }
        if (list == null) listUnavailable()
        val before = mutations.savedRelation(actor, id, true)
        val accessible = publicAccess(actor, list)
        if (saved) {
            if (list.ownerUser == actor) listForbidden()
            if (!accessible) listUnavailable()
        } else if (before == null && !accessible) {
            listUnavailable()
        }
        if ((before?.version ?: 0) != expected) listConflict("VERSION_CONFLICT")
        if (saved && list.publicEpoch != expectedEpoch) listConflict("PUBLIC_SCOPE_CHANGED")
        if (expected == 9007199254740991L) listConflict("VERSION_EXHAUSTED")
        val at = mutations.time(maxOf(list.updatedAt, before?.updatedAt ?: Instant.EPOCH))
        val value = mutations.saveRelation(actor, id, before, saved, if (saved) list.publicEpoch else null, at)
        mutations.receipt(actor, kind, operation, id, fingerprint, value.version, id, "list", at)
        return ListMutation(operation, value.version, false, AvailableListResult(state(id, list, value, accessible)))
    }

    /** 접근 철회 뒤 replay는 성공 사실만 확인하고 새 저장이나 공개 원문 반환을 하지 않는다. */
    private fun current(actor: UUID, id: UUID, list: ListRecord?): ListCurrent {
        if (list == null || !publicAccess(actor, list)) return MissingListResult(id, "unavailable")
        val value = mutations.savedRelation(actor, id) ?: return MissingListResult(id, "unavailable")
        return AvailableListResult(state(id, list, value, true))
    }

    /** Mute와 글 숨김을 목록 접근 제한으로 확대하지 않고 현재 viewer의 Block만 적용한다. */
    private fun publicAccess(actor: UUID, list: ListRecord): Boolean = list.deletedAt == null && list.visibility == "public" && list.ownerUser !in relationships.read(actor).blocked

    /** 접근 불가 해제는 본인 관계만 공개하고 목록의 현재 공개 세대는 숨긴다. */
    private fun state(id: UUID, list: ListRecord, value: SavedListRecord, accessible: Boolean): SavedState = SavedState(id, accessible && value.active && value.publicEpoch == list.publicEpoch, value.version, list.publicEpoch.takeIf { accessible })
}
