package com.kostolany.server.account.application
import com.kostolany.server.account.infrastructure.AccountReceiptRepository
import com.kostolany.server.account.infrastructure.AccountRepository
import com.kostolany.server.account.infrastructure.OnboardingRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.util.UUID
/** 신원·가상 진행과 저장 진행을 같은 공개 snapshot에서 명시적으로 구별한다. */
data class OnboardingSnapshot(val accountKind: String, val eligible: Boolean, val started: Boolean, val step: String?, val showWelcome: Boolean, val showMembership: Boolean, val notificationChoice: String?, val version: Long, val startedAt: Instant?, val updatedAt: Instant?, val completedAt: Instant?)

/** 계정 소유 저장소의 내부 객체를 노출하지 않는 온보딩 영수증 투영이다. */
data class OnboardingReceipt(val fingerprint: ByteArray, val version: Long)

/** account 소유 진행과 표식을 공개 application 계약으로 제공하며 상위 조율 거래에 참여한다. */
@Service
@Transactional(propagation = Propagation.MANDATORY)
class OnboardingStore(private val repository: OnboardingRepository, private val receipts: AccountReceiptRepository, private val accounts: AccountRepository) {
    /** 무행 조회는 가상값만 반환하고 실제 시작 행을 생성하지 않는다. */
    fun read(account: AccountContext, welcome: Boolean, membership: Boolean, lock: Boolean = false): OnboardingSnapshot {
        val saved = repository.read(account, lock)
        if (saved != null) return saved
        val eligible = account.accountKind == "new"
        return OnboardingSnapshot(
            account.accountKind, eligible, false,
            if (eligible) {
                if (welcome) "welcome" else "interests"
            } else {
                null
            },
            eligible && welcome, eligible && membership, null, 0, null, null, null,
        )
    }

    /** actor와 명령 종류에 고정한 성공 표식만 반환한다. */
    fun receipt(actor: UUID, operation: UUID): OnboardingReceipt? = receipts.find(actor, "account.onboarding.transition", operation)?.let { OnboardingReceipt(it.fingerprint, it.version) }

    /** 모든 필요한 잠금 획득 뒤 한 번 취한 시각을 원본과 영수증에 함께 적용한다. */
    fun save(account: AccountContext, current: OnboardingSnapshot, next: String, choice: String?, operation: UUID, fingerprint: ByteArray, floor: Instant): OnboardingSnapshot {
        val at = accounts.time(maxOf(current.updatedAt ?: Instant.EPOCH, floor))
        val saved = current.copy(eligible = next != "complete", started = true, step = next, notificationChoice = choice, version = current.version + 1, startedAt = current.startedAt ?: at, updatedAt = at, completedAt = if (next == "complete") at else null)
        repository.save(account.id, saved, current.version == 0L)
        receipts.insert(account.id, "account.onboarding.transition", operation, fingerprint, saved.version, at)
        return saved
    }
}
