package com.kostolany.server.collections.application
import com.fasterxml.jackson.databind.json.JsonMapper
import com.kostolany.server.account.application.AccountAccess
import com.kostolany.server.library.application.ListMutations
import com.kostolany.server.library.application.ListReceipt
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
fun listConflict(code: String): Nothing = throw ApiFailure(HttpStatus.CONFLICT, code, "현재 상태를 다시 확인해 주세요.", if (code in setOf("COMPOSITION_CHANGED", "ITEM_CHANGED")) RetryHint.RELOAD else RetryHint.NONE)
