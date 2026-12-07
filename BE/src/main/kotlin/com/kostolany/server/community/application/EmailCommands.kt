package com.kostolany.server.community.application
import com.fasterxml.jackson.databind.json.JsonMapper
import com.kostolany.server.account.application.AccountAccess
import com.kostolany.server.catalog.application.CatalogQuery
import com.kostolany.server.catalog.application.Target
import com.kostolany.server.community.infrastructure.FollowReceipt
import com.kostolany.server.community.infrastructure.FollowStorage
import com.kostolany.server.community.infrastructure.PreferenceReceipts
import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.shared.api.RetryHint
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.security.MessageDigest
import java.util.UUID
/** 작가 이메일 선택을 기존 Follow 행의 버전과 거래로 확정한다. */
@Service
class EmailCommands(private val accounts: AccountAccess, private val catalog: CatalogQuery, private val relationships: Relationships, private val follows: FollowStorage, private val receipts: PreferenceReceipts) {
    /** 정상 재전송은 현재 Follow·차단 조건보다 먼저 확인하여 과거 변경을 재적용하지 않는다. */
    @Transactional(rollbackFor = [Exception::class])
    fun set(subject: UUID, writer: UUID, operation: UUID, expected: Long, enabled: Boolean): FollowResult {
        val actor = accounts.require(subject).id
        val target = Target("writer", writer)
        val kind = "community.email.set"
        val fingerprint = preferenceFingerprint(kind, target, expected, enabled)
        receipts.find(actor, kind, operation)?.let { return replay(actor, target, operation, fingerprint, it) }
        accounts.require(subject, true)
        receipts.find(actor, kind, operation)?.let { return replay(actor, target, operation, fingerprint, it) }
        val before = follows.find(actor, target, true)
        preferenceVersion(before?.value?.version ?: 0, expected)
        if (writer == actor || catalog.targets(setOf(target))[target]?.active != true || writer in relationships.read(actor).blocked) throw ApiFailure(HttpStatus.NOT_FOUND, "RESOURCE_UNAVAILABLE", "대상을 사용할 수 없어요.")
        if (before?.value?.active != true) preferenceConflict("FOLLOW_REQUIRED", RetryHint.RELOAD)
        val at = follows.time(before.updatedAt)
        val saved = follows.saveEmail(actor, before, enabled, at)
        receipts.save(actor, kind, operation, writer, fingerprint, saved.version, at)
        return FollowResult(operation, saved.version, false, AvailableRelationship(saved))
    }

    /** 성공 당시 버전과 현재 관계를 분리하고 현재 차단이나 해제를 되돌리지 않는다. */
    private fun replay(actor: UUID, target: Target, operation: UUID, fingerprint: ByteArray, receipt: FollowReceipt): FollowResult {
        if (!MessageDigest.isEqual(fingerprint, receipt.fingerprint)) preferenceConflict("OPERATION_CONFLICT")
        val value = follows.find(actor, target)?.value
        val current = if (catalog.targets(setOf(target))[target]?.active == true && value != null) {
            check(value.version >= receipt.version)
            AvailableRelationship(value)
        } else {
            UnavailableRelationship(target.id)
        }
        return FollowResult(operation, receipt.version, true, current)
    }
}

/** 세 관계 명령의 고정 필드만 정렬하여 토큰·요청 식별자 없는 지문을 만든다. */
fun preferenceFingerprint(kind: String, target: Target, expected: Long, desired: Boolean): ByteArray = MessageDigest.getInstance("SHA-256").digest(JsonMapper.builder().build().writeValueAsBytes(sortedMapOf("commandKind" to kind, "targetKind" to target.kind, "targetId" to target.id.toString(), "expectedVersion" to expected, "desired" to desired)))

/** 무행 버전과 승인 상한을 검사하며 실패한 명령의 표식을 만들지 않는다. */
fun preferenceVersion(current: Long, expected: Long) {
    if (current != expected) preferenceConflict("VERSION_CONFLICT", RetryHint.RELOAD)
    if (current == 9007199254740991L) preferenceConflict("VERSION_EXHAUSTED")
}

/** 개인 원문 없는 공통 충돌 응답을 반환한다. */
fun preferenceConflict(code: String, retry: RetryHint = RetryHint.NONE): Nothing = throw ApiFailure(HttpStatus.CONFLICT, code, "현재 상태를 확인해 주세요.", retry)
