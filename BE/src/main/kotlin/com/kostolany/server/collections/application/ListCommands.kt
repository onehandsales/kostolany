package com.kostolany.server.collections.application
import com.fasterxml.jackson.databind.json.JsonMapper
import com.kostolany.server.account.application.AccountAccess
import com.kostolany.server.library.application.ListMutations
import com.kostolany.server.library.application.ListReceipt
import com.kostolany.server.library.application.ListRecord
import com.kostolany.server.library.application.Lists
import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.shared.api.RetryHint
import com.kostolany.server.shared.api.queryInvalid
import com.kostolany.server.shared.application.VerifiedIdentity
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.security.MessageDigest
import java.util.UUID
/** 목록 명령의 현재 결과는 당시 응답 전문을 저장하지 않는 판별 union이다. */
sealed interface ListCurrent

/** 현재 권한 아래 읽은 결과만 반환한다. */
data class AvailableListResult(val value: Any, val status: String = "available") : ListCurrent

/** 삭제 또는 접근 철회 시 과거 내용 대신 식별자만 반환한다. */
data class MissingListResult(val id: UUID, val status: String) : ListCurrent

/** 과거 승인 버전과 현재 snapshot을 구별하는 목록 영역 명령 응답이다. */
data class ListMutation(val operationId: UUID, val appliedVersion: Long, val replayed: Boolean, val current: ListCurrent)

/** actor 직렬화와 원본·receipt의 원자성을 소유하는 목록 명령 조율 서비스다. */
@Service
class ListCommands(private val accounts: AccountAccess, private val lists: Lists, private val mutations: ListMutations, private val queries: ListQueries) {
    /** 전체 버전 CAS로 삭제를 종결하고 목록·항목·복구 원문·receipt를 함께 확정한다. */
    @Transactional(rollbackFor = [Exception::class])
    fun delete(identity: VerifiedIdentity, id: UUID, operation: UUID, expected: Long): ListMutation {
        val actor = accounts.require(identity.authSubject).id
        val kind = "library.list.delete"
        val fingerprint = listFingerprint(mapOf("actor" to actor, "commandKind" to kind, "listId" to id, "expectedVersion" to expected))
        lockActor(identity, actor, kind, operation, fingerprint)
        val row = lists.find(id, true)
        replay(actor, kind, operation, fingerprint)?.let { return it }
        val managed = managed(row, actor)
        if (managed.version != expected) listConflict("VERSION_CONFLICT")
        capacity(managed.version, managed.metadataVersion, managed.compositionVersion, managed.publicEpoch)
        val at = mutations.time(managed.updatedAt)
        mutations.delete(id, at)
        mutations.receipt(actor, kind, operation, id, fingerprint, managed.version + 1, id, "list", at)
        return ListMutation(operation, managed.version + 1, false, current(actor, id))
    }

    /** 실제 비공개 전환에서만 공개 수명을 끝내며 재공개로 옛 저장 관계를 부활시키지 않는다. */
    @Transactional(rollbackFor = [Exception::class])
    fun visibility(identity: VerifiedIdentity, id: UUID, operation: UUID, expected: Long, visibility: String): ListMutation {
        val actor = accounts.require(identity.authSubject).id
        val kind = "library.list.visibility"
        val fingerprint = listFingerprint(mapOf("actor" to actor, "commandKind" to kind, "listId" to id, "expectedVersion" to expected, "visibility" to visibility))
        lockActor(identity, actor, kind, operation, fingerprint)
        val row = lists.find(id, true)
        replay(actor, kind, operation, fingerprint)?.let { return it }
        val managed = managed(row, actor)
        if (managed.metadataVersion != expected) listConflict("VERSION_CONFLICT")
        val revoke = managed.visibility == "public" && visibility == "private"
        capacity(managed.version, managed.metadataVersion)
        if (revoke) capacity(managed.publicEpoch)
        val at = mutations.time(managed.updatedAt)
        mutations.visibility(id, visibility, revoke, visibility != managed.visibility, at)
        mutations.receipt(actor, kind, operation, id, fingerprint, managed.version + 1, id, "list", at)
        return ListMutation(operation, managed.version + 1, false, current(actor, id))
    }

    /** 생략 필드는 유지하고 명시된 정규 입력에만 지문을 결속하여 후속 수정 뒤에도 재확인한다. */
    @Transactional(rollbackFor = [Exception::class])
    fun edit(identity: VerifiedIdentity, id: UUID, operation: UUID, expected: Long, rawName: String?, rawDescription: String?): ListMutation {
        if (rawName == null && rawDescription == null) queryInvalid("/name")
        val name = rawName?.let { mutations.normalizeName(it) }
        val description = rawDescription?.let { mutations.normalizeDescription(it) }
        val actor = accounts.require(identity.authSubject).id
        val kind = "library.list.edit"
        val fingerprint = listFingerprint(mapOf("actor" to actor, "commandKind" to kind, "listId" to id, "expectedVersion" to expected, "name" to name, "description" to description))
        lockActor(identity, actor, kind, operation, fingerprint)
        val row = lists.find(id, true)
        replay(actor, kind, operation, fingerprint)?.let { return it }
        val managed = managed(row, actor)
        if (managed.metadataVersion != expected) listConflict("VERSION_CONFLICT")
        capacity(managed.version, managed.metadataVersion)
        val finalName = name ?: checkNotNull(managed.name)
        val finalDescription = description ?: checkNotNull(managed.description)
        val at = mutations.time(managed.updatedAt)
        if (!mutations.edit(id, finalName, finalDescription, finalName != managed.name || finalDescription != managed.description, at)) listConflict("LIST_NAME_CONFLICT")
        mutations.receipt(actor, kind, operation, id, fingerprint, managed.version + 1, id, "list", at)
        return ListMutation(operation, managed.version + 1, false, current(actor, id))
    }

    /** 잠금 전 충돌을 확인하고 동일 소유자의 목록·scope 명령과 직렬화한다. */
    private fun lockActor(identity: VerifiedIdentity, actor: UUID, kind: String, operation: UUID, fingerprint: ByteArray) {
        mutations.receipt(actor, kind, operation)?.let { listFingerprintMatches(it, fingerprint) }
        accounts.require(identity.authSubject, true)
    }

    /** 목록 잠금 뒤 성공 표식을 재확인하며 현재 삭제·공개 상태로 결과를 투영한다. */
    private fun replay(actor: UUID, kind: String, operation: UUID, fingerprint: ByteArray): ListMutation? = mutations.receipt(actor, kind, operation)?.let {
        listFingerprintMatches(it, fingerprint)
        ListMutation(operation, it.version, true, current(actor, it.target))
    }

    /** 기본 목록과 Publication을 관리 권한으로 승격하지 않는다. */
    private fun managed(row: ListRecord?, actor: UUID): ListRecord {
        if (row == null || row.ownerUser != actor || row.deletedAt != null) throw ApiFailure(HttpStatus.NOT_FOUND, "RESOURCE_UNAVAILABLE", "목록을 이용할 수 없습니다.")
        if (row.kind == "reading") throw ApiFailure(HttpStatus.FORBIDDEN, "PROTECTED_READING_LIST", "기본 읽기 목록은 변경할 수 없습니다.")
        return row
    }

    /** 증가할 버전만 검사하며 성공 표식 재확인에는 새 버전을 요구하지 않는다. */
    private fun capacity(vararg versions: Long) {
        if (versions.any { it >= 9007199254740991 }) listConflict("VERSION_EXHAUSTED")
    }

    /** 정규화된 이름을 자연 중복 키로 검사하고 생성한 식별자를 성공 표식과 함께 확정한다. */
    @Transactional(rollbackFor = [Exception::class])
    fun create(identity: VerifiedIdentity, operation: UUID, rawName: String, rawDescription: String, visibility: String): ListMutation {
        val (name, key, description) = mutations.normalize(rawName, rawDescription)
        val actor = accounts.require(identity.authSubject).id
        val kind = "library.list.create"
        val fingerprint = listFingerprint(mapOf("actor" to actor, "commandKind" to kind, "name" to name, "description" to description, "visibility" to visibility))
        mutations.receipt(actor, kind, operation)?.let { listFingerprintMatches(it, fingerprint) }
        accounts.require(identity.authSubject, true)
        mutations.receipt(actor, kind, operation)?.let {
            listFingerprintMatches(it, fingerprint)
            return ListMutation(operation, it.version, true, current(actor, it.target))
        }
        val id = UUID.randomUUID()
        val at = mutations.time()
        if (!mutations.create(actor, id, name, key, description, visibility, at)) listConflict("LIST_NAME_CONFLICT")
        mutations.receipt(actor, kind, operation, id, fingerprint, 1, id, "list", at)
        return ListMutation(operation, 1, false, current(actor, id))
    }

    /** 과거 생성 성공도 삭제·현재 소유권을 다시 확인한 결과만 공개한다. */
    private fun current(actor: UUID, id: UUID): ListCurrent {
        val row = lists.find(id) ?: return MissingListResult(id, "unavailable")
        if (row.ownerUser != actor) return MissingListResult(id, "unavailable")
        if (row.deletedAt != null) return MissingListResult(id, "deleted")
        return AvailableListResult(queries.project(listOf(row), lists.items(setOf(id)), actor, "library").getValue(id))
    }
}

/** 입력 순서가 아닌 정규 필드 순서로 목록 명령의 SHA-256 지문을 만든다. */
fun listFingerprint(fields: Map<String, Any?>): ByteArray = MessageDigest.getInstance("SHA-256").digest(JsonMapper.builder().build().writeValueAsBytes(fields.toSortedMap()))

/** 같은 명령 ID에 다른 정규 입력을 섞는 요청은 재적용 없이 거절한다. */
fun listFingerprintMatches(receipt: ListReceipt, fingerprint: ByteArray) {
    if (!MessageDigest.isEqual(receipt.fingerprint, fingerprint)) listConflict("OPERATION_CONFLICT")
}

/** 안정된 업무 충돌 코드를 사용하고 원문이나 DB 오류를 공개하지 않는다. */
fun listConflict(code: String): Nothing = throw ApiFailure(HttpStatus.CONFLICT, code, "현재 상태를 다시 확인해 주세요.", if (code in setOf("COMPOSITION_CHANGED", "ITEM_CHANGED", "VERSION_CONFLICT", "PUBLIC_SCOPE_CHANGED", "HISTORY_BOUNDARY_CHANGED")) RetryHint.RELOAD else RetryHint.NONE)
