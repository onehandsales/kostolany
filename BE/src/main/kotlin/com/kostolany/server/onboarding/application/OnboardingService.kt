package com.kostolany.server.onboarding.application
import com.fasterxml.jackson.databind.json.JsonMapper
import com.kostolany.server.account.application.AccountAccess
import com.kostolany.server.account.application.AccountContext
import com.kostolany.server.account.application.AccountWriteResult
import com.kostolany.server.account.application.OnboardingReceipt
import com.kostolany.server.account.application.OnboardingSnapshot
import com.kostolany.server.account.application.OnboardingStore
import com.kostolany.server.account.application.invalid
import com.kostolany.server.community.application.ConfirmedTopics
import com.kostolany.server.onboarding.domain.OnboardingTransitions
import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.shared.api.RetryHint
import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Isolation
import org.springframework.transaction.annotation.Transactional
import java.security.MessageDigest
import java.time.Instant
import java.util.UUID
/** 기본 표시 조건만 서버 설정으로 제공하고 구매·실험 배정 정책은 추가하지 않는다. */
@ConfigurationProperties("app.onboarding", ignoreUnknownFields = false)
data class OnboardingProperties(val showWelcome: Boolean = true, val showMembership: Boolean = true)

/** 독립 소유 모듈의 공개 계약을 조율하여 진행과 영수증만 함께 확정한다. */
@Service
class OnboardingService(private val accounts: AccountAccess, private val store: OnboardingStore, private val topics: ConfirmedTopics, private val policy: OnboardingProperties) {
    private val mapper = JsonMapper.builder().build()

    /** 가상 조회도 일관된 읽기 snapshot에서 수행하며 관계나 진행을 생성하지 않는다. */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    fun read(subject: UUID): OnboardingSnapshot = store.read(accounts.require(subject), policy.showWelcome, policy.showMembership)

    /** 저장된 표시 조건과 현재 관계를 검증하며 외부 권한·구매 효과는 만들지 않는다. */
    @Transactional(rollbackFor = [Exception::class])
    fun transition(subject: UUID, operation: UUID, expected: Long, next: String, choice: String?, selected: List<UUID>?): AccountWriteResult<OnboardingSnapshot> {
        val account = accounts.require(subject)
        val fingerprint = MessageDigest.getInstance("SHA-256").digest(mapper.writeValueAsBytes(sortedMapOf("commandKind" to "account.onboarding.transition", "targetId" to account.id.toString(), "expectedVersion" to expected, "nextStep" to next, "notificationChoice" to choice, "selectedTopicIds" to selected?.map { it.toString() }?.sorted())))
        store.receipt(account.id, operation)?.let { return replay(account, operation, fingerprint, it) }
        val locked = accounts.require(subject, true)
        val current = store.read(locked, policy.showWelcome, policy.showMembership, true)
        store.receipt(account.id, operation)?.let { return replay(locked, operation, fingerprint, it) }
        if (current.version != expected) conflict("VERSION_CONFLICT")
        if (current.version == 9007199254740991L) throw ApiFailure(HttpStatus.CONFLICT, "VERSION_EXHAUSTED", "저장 버전 한도에 도달했어요.")
        if (!current.eligible || next !in OnboardingTransitions.allowed(current.step, current.showWelcome, current.showMembership)) conflict("INVALID_TRANSITION")
        val interests = current.step == "interests" && next == "following"
        if (interests && selected == null) invalid("/selectedTopicIds", "REQUIRED")
        if (!interests && selected != null) invalid("/selectedTopicIds")
        if (current.step == "notifications" && next in setOf("membership", "complete") && choice == null) invalid("/notificationChoice", "REQUIRED")
        val floor = if (interests) topics.lockAndCheck(account.id, checkNotNull(selected)) else Instant.EPOCH
        val saved = store.save(locked, current, next, choice ?: current.notificationChoice, operation, fingerprint, floor)
        return AccountWriteResult(operation, saved.version, false, saved)
    }

    /** 완료나 관심사 변경 이후에도 과거 성공을 재적용하지 않고 현재 진행을 돌려준다. */
    private fun replay(account: AccountContext, operation: UUID, fingerprint: ByteArray, receipt: OnboardingReceipt): AccountWriteResult<OnboardingSnapshot> {
        if (!MessageDigest.isEqual(fingerprint, receipt.fingerprint)) throw ApiFailure(HttpStatus.CONFLICT, "OPERATION_CONFLICT", "같은 명령 ID의 입력이 달라요.")
        val current = store.read(account, policy.showWelcome, policy.showMembership)
        check(current.version >= receipt.version)
        return AccountWriteResult(operation, receipt.version, true, current)
    }

    /** 무효 전이와 버전 충돌은 저장 없이 재조회를 요구한다. */
    private fun conflict(code: String): Nothing = throw ApiFailure(HttpStatus.CONFLICT, code, "진행 상태를 다시 확인해 주세요.", RetryHint.RELOAD)
}
