package com.kostolany.server.collections.application
import com.kostolany.server.account.application.AccountAccess
import com.kostolany.server.community.application.Relationships
import com.kostolany.server.content.application.StoryReferences
import com.kostolany.server.library.application.ListMutations
import com.kostolany.server.library.application.ListRecord
import com.kostolany.server.library.application.Lists
import com.kostolany.server.library.application.ScopeAccess
import com.kostolany.server.library.application.scopeUnavailable
import com.kostolany.server.shared.application.VerifiedIdentity
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID
/** 항목 명령의 승인 버전은 전체 목록 버전이며 구성 CAS와 분리한다. */
data class ItemChange(val version: Long, val listId: UUID, val compositionVersion: Long, val item: ListItemView?, val removalId: UUID?)

/** 순서 결과는 전체 목록 승인 버전과 구성 버전 및 전체 ID를 구분한다. */
data class OrderChange(val version: Long, val compositionVersion: Long, val storyIds: List<UUID>)

/** 목록 소속과 원문 접근·인증 수명·성공 표식을 동일 거래에서 조율한다. */
@Service
class ItemCommands(private val accounts: AccountAccess, private val lists: Lists, private val mutations: ListMutations, private val scopes: ScopeAccess, private val stories: StoryReferences, private val relationships: Relationships, private val queries: ListQueries) {
    /** 전체 순열만 잠근 목록에 적용하고 메모와 항목별 수명·버전은 보존한다. */
    @Transactional(rollbackFor = [Exception::class])
    fun order(identity: VerifiedIdentity, list: UUID, operation: UUID, expected: Long, ids: List<UUID>): ListMutation {
        val actor = accounts.require(identity.authSubject).id
        val kind = "library.item.order"
        val fingerprint = listFingerprint(mapOf("actor" to actor, "commandKind" to kind, "list" to list, "expectedCompositionVersion" to expected, "storyIds" to ids))
        mutations.receipt(actor, kind, operation)?.let { listFingerprintMatches(it, fingerprint) }
        accounts.require(identity.authSubject, true)
        val row = lists.find(list, true)
        mutations.receipt(actor, kind, operation)?.let {
            listFingerprintMatches(it, fingerprint)
            return ListMutation(operation, it.version, true, currentOrder(actor, list))
        }
        val owned = owned(actor, row)
        if (owned.compositionVersion != expected) listConflict("COMPOSITION_CHANGED")
        val before = lists.itemIds(list)
        if (before.size != ids.size || before.toSet() != ids.toSet()) listConflict("COMPOSITION_CHANGED")
        val changed = before != ids
        capacity(owned, changed)
        val at = mutations.time(owned.updatedAt)
        if (changed) mutations.positions(list, ids)
        mutations.advance(list, changed, at)
        mutations.receipt(actor, kind, operation, list, fingerprint, owned.version + 1, list, "list", at)
        return ListMutation(operation, owned.version + 1, false, currentOrder(actor, list))
    }

    /** 과거 순서를 복원하지 않고 현재 소유권 아래 전체 ID 또는 삭제 표식을 반환한다. */
    private fun currentOrder(actor: UUID, list: UUID): ListCurrent {
        val row = lists.find(list) ?: return MissingListResult(list, "unavailable")
        if (row.ownerUser != actor) return MissingListResult(list, "unavailable")
        if (row.deletedAt != null) return MissingListResult(list, "deleted")
        return AvailableListResult(OrderChange(row.version, row.compositionVersion, lists.itemIds(list)))
    }

    /** 메모는 원문 접근과 별개인 본인 항목 관리이며 교체된 incarnation을 덮어쓰지 않는다. */
    @Transactional(rollbackFor = [Exception::class])
    fun note(identity: VerifiedIdentity, list: UUID, story: UUID, operation: UUID, incarnation: UUID, expected: Long, rawText: String): ListMutation {
        val actor = accounts.require(identity.authSubject).id
        val text = mutations.normalizeNote(rawText)
        val kind = "library.item.note"
        val fingerprint = listFingerprint(mapOf("actor" to actor, "commandKind" to kind, "list" to list, "story" to story, "incarnation" to incarnation, "expectedItemVersion" to expected, "text" to text))
        mutations.receipt(actor, kind, operation)?.let { listFingerprintMatches(it, fingerprint) }
        accounts.require(identity.authSubject, true)
        val row = lists.find(list, true)
        mutations.receipt(actor, kind, operation)?.let {
            listFingerprintMatches(it, fingerprint)
            return ListMutation(operation, it.version, true, current(actor, list, story, null))
        }
        val owned = owned(actor, row)
        val item = lists.item(list, story) ?: listConflict("ITEM_CHANGED")
        if (item.incarnation != incarnation || item.version != expected) listConflict("ITEM_CHANGED")
        capacity(owned, false)
        if (item.version >= 9007199254740991) listConflict("VERSION_EXHAUSTED")
        val changed = item.note != text
        val at = mutations.time(owned.updatedAt)
        mutations.note(list, story, incarnation, expected, text, changed, at)
        mutations.advance(list, false, at, changed)
        mutations.receipt(actor, kind, operation, list, fingerprint, owned.version + 1, incarnation, "item", at)
        return ListMutation(operation, owned.version + 1, false, current(actor, list, story, null))
    }

    /** 새로운 추가는 현재 원문 접근을 검사하고 같은 활성 소속의 메모와 incarnation을 유지한다. */
    @Transactional(rollbackFor = [Exception::class])
    fun add(identity: VerifiedIdentity, list: UUID, story: UUID, operation: UUID, expected: Long): ListMutation {
        val actor = accounts.require(identity.authSubject).id
        val kind = "library.item.add"
        val fingerprint = listFingerprint(mapOf("actor" to actor, "commandKind" to kind, "list" to list, "story" to story, "present" to true, "expectedCompositionVersion" to expected))
        mutations.receipt(actor, kind, operation)?.let { listFingerprintMatches(it, fingerprint) }
        accounts.require(identity.authSubject, true)
        val row = lists.find(list, true)
        mutations.receipt(actor, kind, operation)?.let {
            listFingerprintMatches(it, fingerprint)
            return ListMutation(operation, it.version, true, current(actor, list, story, null))
        }
        val owned = owned(actor, row)
        accessible(actor, story)
        if (owned.compositionVersion != expected) listConflict("COMPOSITION_CHANGED")
        val items = lists.items(setOf(list))
        val before = items.find { it.storyId == story }
        capacity(owned, before == null)
        val at = mutations.time(owned.updatedAt)
        mutations.invalidate(list, story)
        if (before == null) mutations.add(list, story, UUID.randomUUID(), items.size, null, at)
        mutations.advance(list, before == null, at)
        mutations.receipt(actor, kind, operation, list, fingerprint, owned.version + 1, story, "item", at)
        return ListMutation(operation, owned.version + 1, false, current(actor, list, story, null))
    }

    /** 제거는 현재 원문이 미가용이어도 허용하며 선택한 scope가 있을 때만 복구 원문을 남긴다. */
    @Transactional(rollbackFor = [Exception::class])
    fun remove(identity: VerifiedIdentity, list: UUID, story: UUID, operation: UUID, expected: Long, incarnation: UUID, scope: UUID?): ListMutation {
        val actor = accounts.require(identity.authSubject).id
        val kind = "library.item.remove"
        val fingerprint = listFingerprint(mapOf("actor" to actor, "commandKind" to kind, "list" to list, "story" to story, "expectedCompositionVersion" to expected, "incarnation" to incarnation, "scope" to scope, "session" to scope?.let { identity.sessionId }))
        if (scope != null) scopes.find(actor, identity.sessionId, scope)
        mutations.receipt(actor, kind, operation)?.let { listFingerprintMatches(it, fingerprint) }
        accounts.require(identity.authSubject, true)
        if (scope != null) scopes.find(actor, identity.sessionId, scope, true) ?: scopeUnavailable()
        val row = lists.find(list, true)
        mutations.receipt(actor, kind, operation)?.let {
            listFingerprintMatches(it, fingerprint)
            return ListMutation(operation, it.version, true, current(actor, list, story, if (it.resultKind == "removal") it.result else null))
        }
        val lifetime = scope?.let { scopes.requireActive(actor, identity.sessionId, it) }
        val owned = owned(actor, row)
        if (owned.compositionVersion != expected) listConflict("COMPOSITION_CHANGED")
        val items = lists.items(setOf(list))
        val index = items.indexOfFirst { it.storyId == story }
        val item = items.getOrNull(index) ?: listConflict("ITEM_CHANGED")
        if (item.incarnation != incarnation) listConflict("ITEM_CHANGED")
        capacity(owned, true)
        val at = mutations.time(maxOf(owned.updatedAt, lifetime?.timeFloor ?: java.time.Instant.EPOCH))
        mutations.invalidate(list, story)
        val removal = scope?.let { mutations.removal(actor, operation, fingerprint, it, item, items.getOrNull(index - 1)?.storyId, items.getOrNull(index + 1)?.storyId, owned.version + 1, at) }
        mutations.remove(list, story, incarnation)
        mutations.positions(list, items.filter { it.storyId != story }.map { it.storyId })
        mutations.advance(list, true, at)
        mutations.receipt(actor, kind, operation, list, fingerprint, owned.version + 1, removal ?: story, if (removal == null) "item" else "removal", at)
        return ListMutation(operation, owned.version + 1, false, current(actor, list, story, removal))
    }

    /** 특정 제거의 신뢰 원문만 복구하며 새 추가나 종료된 작업의 늦은 Undo를 거절한다. */
    @Transactional(rollbackFor = [Exception::class])
    fun restore(identity: VerifiedIdentity, list: UUID, operation: UUID, removalId: UUID, scope: UUID): ListMutation {
        val actor = accounts.require(identity.authSubject).id
        val kind = "library.item.restore"
        val fingerprint = listFingerprint(mapOf("actor" to actor, "commandKind" to kind, "list" to list, "removal" to removalId, "scope" to scope, "session" to identity.sessionId))
        scopes.find(actor, identity.sessionId, scope)
        mutations.receipt(actor, kind, operation)?.let { listFingerprintMatches(it, fingerprint) }
        accounts.require(identity.authSubject, true)
        scopes.find(actor, identity.sessionId, scope, true) ?: scopeUnavailable()
        val row = lists.find(list, true)
        val receipt = mutations.receipt(actor, kind, operation)
        if (receipt != null) listFingerprintMatches(receipt, fingerprint)
        val removal = mutations.removal(removalId) ?: listUnavailable()
        if (removal.actor != actor || removal.scope != scope || removal.list != list) listUnavailable()
        if (receipt != null) return ListMutation(operation, receipt.version, true, current(actor, list, removal.story, removalId))
        val lifetime = scopes.requireActive(actor, identity.sessionId, scope)
        val owned = owned(actor, row)
        if (removal.state == "restored") {
            val incarnation = checkNotNull(removal.restoredIncarnation)
            val version = mutations.restoredVersion(actor, list, incarnation)
            mutations.receipt(actor, kind, operation, list, fingerprint, version, incarnation, "item", mutations.time(maxOf(owned.updatedAt, lifetime.timeFloor)))
            return ListMutation(operation, version, false, current(actor, list, removal.story, removalId))
        }
        if (removal.state != "active") listConflict("UNDO_INVALIDATED")
        accessible(actor, removal.story)
        checkNotNull(mutations.removal(removalId, true))
        val items = lists.items(setOf(list))
        if (items.any { it.storyId == removal.story }) listConflict("UNDO_INVALIDATED")
        capacity(owned, true)
        val next = items.indexOfFirst { it.storyId == removal.next }
        val previous = items.indexOfFirst { it.storyId == removal.previous }
        val position = if (next >= 0) {
            next
        } else if (previous >= 0) {
            previous + 1
        } else {
            minOf(checkNotNull(removal.index), items.size)
        }
        val incarnation = UUID.randomUUID()
        val at = mutations.time(maxOf(owned.updatedAt, lifetime.timeFloor))
        mutations.add(list, removal.story, incarnation, position, removal.note, at)
        val order = items.map { it.storyId }.toMutableList().also { it.add(position, removal.story) }
        mutations.positions(list, order)
        mutations.advance(list, true, at)
        mutations.restored(removalId, incarnation)
        mutations.receipt(actor, kind, operation, list, fingerprint, owned.version + 1, incarnation, "item", at)
        return ListMutation(operation, owned.version + 1, false, current(actor, list, removal.story, removalId))
    }

    /** 이전 성공은 재실행하지 않고 현재 목록·항목 상태만 반환한다. */
    private fun current(actor: UUID, list: UUID, story: UUID, removal: UUID?): ListCurrent {
        val row = lists.find(list) ?: return MissingListResult(list, "unavailable")
        if (row.ownerUser != actor) return MissingListResult(list, "unavailable")
        if (row.deletedAt != null) return MissingListResult(list, "deleted")
        val item = lists.item(list, story)?.let { queries.currentItem(actor, it) }
        return AvailableListResult(ItemChange(row.version, list, row.compositionVersion, item, removal))
    }

    /** 현재 활성 개인 소유 목록만 변경하고 Publication 관리 권한을 만들지 않는다. */
    private fun owned(actor: UUID, row: ListRecord?): ListRecord {
        if (row == null || row.deletedAt != null || row.ownerUser != actor) listUnavailable()
        return row
    }

    /** 원문 잠금은 현재 revision 관계를 확인하며 상대 작성자를 배타 잠그지 않는다. */
    private fun accessible(actor: UUID, story: UUID) {
        val value = stories.find(story, true) ?: listUnavailable()
        if (value.authorId in relationships.read(actor).blocked) listUnavailable()
    }

    /** 증가하는 각 버전의 안전 정수 상한을 변경 전에 검사한다. */
    private fun capacity(row: ListRecord, composition: Boolean) {
        if (row.version >= 9007199254740991 || (composition && row.compositionVersion >= 9007199254740991)) listConflict("VERSION_EXHAUSTED")
    }
}
