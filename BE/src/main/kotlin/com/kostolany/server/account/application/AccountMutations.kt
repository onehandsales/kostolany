package com.kostolany.server.account.application

import com.fasterxml.jackson.databind.json.JsonMapper
import com.kostolany.server.account.domain.AccountSnapshot
import com.kostolany.server.account.domain.DisplaySnapshot
import com.kostolany.server.account.domain.ProfileSnapshot
import com.kostolany.server.account.domain.ReadingSnapshot
import com.kostolany.server.account.infrastructure.AccountReceipt
import com.kostolany.server.account.infrastructure.AccountReceiptRepository
import com.kostolany.server.account.infrastructure.AccountRepository
import com.kostolany.server.assets.application.ProfilePhotoReferences
import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.shared.api.RetryHint
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.security.MessageDigest
import java.util.UUID

/** 과거 성공 버전과 현재 snapshot을 구별하는 계정 쓰기 응답이다. */
data class AccountWriteResult<T>(val operationId: UUID, val appliedVersion: Long, val replayed: Boolean, val current: T)

/** 계정 세 종류 명령에 한정한 영수증·잠금·CAS 원자적 저장을 소유한다. */
@Service
class AccountMutations(private val accounts: AccountTransactions, private val repository: AccountRepository, private val receipts: AccountReceiptRepository, private val photos: ProfilePhotoReferences) {
    private val mapper = JsonMapper.builder().build()

    /** 표시 다섯 필드의 전체 snapshot과 독립 명령 영수증을 함께 확정한다. */
    @Transactional(rollbackFor = [Exception::class])
    fun display(subject: UUID, operation: UUID, expected: Long, appTheme: String, readerTheme: String, fontScale: Int, fontFamily: String, highlights: Boolean): AccountWriteResult<DisplaySnapshot> = apply(subject, "account.display.save", operation, expected, sortedMapOf("appTheme" to appTheme, "readerTheme" to readerTheme, "fontScale" to fontScale, "fontFamily" to fontFamily, "showHighlights" to highlights), repository::display) { actor, current ->
        val at = repository.time(current.updatedAt ?: java.time.Instant.EPOCH)
        repository.saveDisplay(actor, appTheme, readerTheme, fontScale, fontFamily, highlights, current.version + 1, at)
        repository.display(actor)
    }

    /** 가상 버전0에서 시작하는 기본 수준 저장과 영수증을 원자적으로 확정한다. */
    @Transactional(rollbackFor = [Exception::class])
    fun reading(subject: UUID, operation: UUID, expected: Long, level: String): AccountWriteResult<ReadingSnapshot> = apply(subject, "account.reading.save", operation, expected, sortedMapOf("defaultLevel" to level), repository::reading) { actor, current ->
        val at = repository.time(current.updatedAt ?: java.time.Instant.EPOCH)
        repository.saveReading(actor, level, current.version + 1, at)
        repository.reading(actor)
    }

    /** 사진 보호 이전과 프로필 변경과 성공 표식을 하나의 실제 Spring transaction으로 확정한다. */
    @Transactional(rollbackFor = [Exception::class])
    fun profile(subject: UUID, operation: UUID, expected: Long, name: String, bio: String, pronouns: List<String>, photo: UUID?): AccountWriteResult<ProfileSnapshot> = apply(subject, "account.profile.save", operation, expected, sortedMapOf("bio" to bio, "name" to name, "photoAssetId" to photo?.toString(), "pronouns" to pronouns), { actor, lock -> checkNotNull(repository.profile(actor, lock)) }) { actor, current ->
        val locked = photos.lock(actor, current.photoAssetId, photo)
        val at = repository.time(maxOf(current.updatedAt, locked.timeFloor))
        repository.saveProfile(actor, name, bio, pronouns, photo, current.version + 1, at)
        photos.transfer(locked, at)
        checkNotNull(repository.profile(actor))
    }

    /** 이미 확정한 명령은 가변 상태 검증 전에 반환하고 새 명령만 잠금 후 CAS를 수행한다. */
    private fun <T : AccountSnapshot> apply(subject: UUID, kind: String, operation: UUID, expected: Long, input: Map<String, Any?>, read: (UUID, Boolean) -> T, save: (UUID, T) -> T): AccountWriteResult<T> {
        val actor = accounts.requireAccount(subject).id
        val canonical = sortedMapOf("action" to "save", "commandKind" to kind, "expectedVersion" to expected, "input" to input, "targetId" to actor.toString())
        val fingerprint = MessageDigest.getInstance("SHA-256").digest(mapper.writeValueAsBytes(canonical))
        receipts.find(actor, kind, operation)?.let { return replay(it, fingerprint, operation, read(actor, false)) }
        check(accounts.requireAccount(subject, true).id == actor)
        val current = read(actor, true)
        receipts.find(actor, kind, operation)?.let { return replay(it, fingerprint, operation, current) }
        if (expected != current.version) throw ApiFailure(HttpStatus.CONFLICT, "VERSION_CONFLICT", "최신 값을 확인한 뒤 다시 저장해 주세요.", RetryHint.RELOAD)
        if (current.version == 9007199254740991L) throw ApiFailure(HttpStatus.CONFLICT, "VERSION_EXHAUSTED", "저장 버전 한도에 도달했어요.")
        val saved = save(actor, current)
        check(saved.version == current.version + 1)
        receipts.insert(actor, kind, operation, fingerprint, saved.version, checkNotNull(saved.updatedAt))
        return AccountWriteResult(operation, saved.version, false, saved)
    }

    /** 동일 ID의 입력 충돌을 구분하고 성공 당시 값을 현재값인 것처럼 반환하지 않는다. */
    private fun <T : AccountSnapshot> replay(receipt: AccountReceipt, fingerprint: ByteArray, operation: UUID, current: T): AccountWriteResult<T> {
        if (!MessageDigest.isEqual(receipt.fingerprint, fingerprint)) throw ApiFailure(HttpStatus.CONFLICT, "OPERATION_CONFLICT", "같은 명령 ID의 입력이 달라요.")
        check(current.version >= receipt.version)
        return AccountWriteResult(operation, receipt.version, true, current)
    }
}
