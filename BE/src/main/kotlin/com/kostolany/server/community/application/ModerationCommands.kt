package com.kostolany.server.community.application
import com.kostolany.server.account.application.AccountAccess
import com.kostolany.server.catalog.application.CatalogQuery
import com.kostolany.server.catalog.application.Target
import com.kostolany.server.community.infrastructure.FollowReceipt
import com.kostolany.server.community.infrastructure.FollowStorage
import com.kostolany.server.community.infrastructure.ModerationStorage
import com.kostolany.server.community.infrastructure.PreferenceReceipts
import com.kostolany.server.shared.api.ApiFailure
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import java.security.MessageDigest
import java.time.Instant
import java.util.UUID
/** 현재 개인 설정의 조회 가능 상태를 명시적으로 구별한다. */
sealed interface ModerationCurrent

/** 본인 관리 조회가 허용되는 현재 원본을 반환한다. */
data class AvailableModeration(val value: ModerationEntry, val status: String = "available") : ModerationCurrent

/** 과거 성공 후 원본이 미가용하면 과거 설정 전문을 복원하지 않는다. */
data class UnavailableModeration(val id: UUID, val status: String = "unavailable") : ModerationCurrent

/** 승인 버전과 현재 표식의 버전을 구별한다. */
data class ModerationResult(val operationId: UUID, val appliedVersion: Long, val replayed: Boolean, val current: ModerationCurrent)

/** 개인 음소거·차단의 원본과 성공 표식을 동일 거래로 확정한다. */
@Service
class ModerationCommands(private val accounts: AccountAccess, private val catalog: CatalogQuery, private val storage: ModerationStorage, private val receipts: PreferenceReceipts, private val clock: FollowStorage) {
    /** 동일 actor 잠금으로 새 Follow·이메일 선택과 차단 확정을 직렬화한다. */
    @Transactional(rollbackFor = [Exception::class])
    fun block(subject: UUID, writer: UUID, operation: UUID, expected: Long, active: Boolean): ModerationResult {
        val actor = accounts.require(subject).id
        val target = Target("writer", writer)
        val kind = "community.block.set"
        val fingerprint = preferenceFingerprint(kind, target, expected, active)
        receipts.find(actor, kind, operation)?.let { return replay(actor, "blocks", target, operation, fingerprint, it) }
        accounts.require(subject, true)
        receipts.find(actor, kind, operation)?.let { return replay(actor, "blocks", target, operation, fingerprint, it) }
        val (saved, at) = changeBlock(actor, writer, expected, active)
        receipts.save(actor, kind, operation, writer, fingerprint, saved.version, at)
        return ModerationResult(operation, saved.version, false, AvailableModeration(saved))
    }

    /** 행위자를 잠근 신고 거래에서 동일 차단 규칙을 적용하고 접수에 쓸 시각을 반환한다. */
    @Transactional(propagation = Propagation.MANDATORY)
    fun blockForReport(actor: UUID, writer: UUID, expected: Long): Instant = changeBlock(actor, writer, expected, true).second

    /** 두 승인 경로에서 같은 차단 버전과 현재 작가 검사를 사용한다. */
    private fun changeBlock(actor: UUID, writer: UUID, expected: Long, active: Boolean): Pair<ModerationEntry, Instant> {
        val before = storage.block(actor, writer)
        preferenceVersion(before?.value?.version ?: 0, expected)
        if (actor == writer) throw ApiFailure(HttpStatus.FORBIDDEN, "SELF_BLOCK_NOT_ALLOWED", "본인을 차단할 수 없어요.")
        val target = Target("writer", writer)
        if (catalog.targets(setOf(target))[target]?.active != true) throw ApiFailure(HttpStatus.NOT_FOUND, "RESOURCE_UNAVAILABLE", "대상을 사용할 수 없어요.")
        val at = clock.time(before?.updatedAt ?: Instant.EPOCH)
        return storage.saveBlock(actor, writer, before, active, at) to at
    }

    /** 본인 음소거도 허용하고 기존 Follow·이메일 선택에는 쓰지 않는다. */
    @Transactional(rollbackFor = [Exception::class])
    fun mute(subject: UUID, target: Target, operation: UUID, expected: Long, active: Boolean): ModerationResult {
        val actor = accounts.require(subject).id
        val kind = "community.mute.set"
        val fingerprint = preferenceFingerprint(kind, target, expected, active)
        receipts.find(actor, kind, operation)?.let { return replay(actor, "mutes", target, operation, fingerprint, it) }
        accounts.require(subject, true)
        receipts.find(actor, kind, operation)?.let { return replay(actor, "mutes", target, operation, fingerprint, it) }
        catalog.lock(setOf(target))
        val before = storage.mute(actor, target)
        preferenceVersion(before?.value?.version ?: 0, expected)
        val display = catalog.targets(setOf(target))[target]
        if (display == null || active && !display.active) throw ApiFailure(HttpStatus.NOT_FOUND, "RESOURCE_UNAVAILABLE", "대상을 사용할 수 없어요.")
        val at = clock.time(before?.updatedAt ?: Instant.EPOCH)
        val saved = storage.saveMute(actor, target, before, active, at)
        receipts.save(actor, kind, operation, target.id, fingerprint, saved.version, at)
        return ModerationResult(operation, saved.version, false, AvailableModeration(saved))
    }

    /** 승인된 변경은 다시 쓰지 않고 현재 조회 가능한 원본만 반환한다. */
    private fun replay(actor: UUID, kind: String, target: Target, operation: UUID, fingerprint: ByteArray, receipt: FollowReceipt): ModerationResult {
        if (!MessageDigest.isEqual(fingerprint, receipt.fingerprint)) preferenceConflict("OPERATION_CONFLICT")
        val value = storage.read(actor, kind).firstOrNull { it.value.target == target }?.value
        val current = if (catalog.targets(setOf(target))[target]?.active == true && value != null) {
            check(value.version >= receipt.version)
            AvailableModeration(value)
        } else {
            UnavailableModeration(target.id)
        }
        return ModerationResult(operation, receipt.version, true, current)
    }
}
