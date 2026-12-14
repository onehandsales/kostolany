package com.kostolany.server.membership.application

import com.kostolany.server.account.application.AccountAccess
import com.kostolany.server.membership.infrastructure.PurchaseEvidenceVault
import com.kostolany.server.membership.infrastructure.PurchaseRepository
import com.kostolany.server.membership.infrastructure.PurchaseWorkKey
import com.kostolany.server.membership.infrastructure.PurchaseWorkRepository
import com.kostolany.server.membership.infrastructure.StoredPurchase
import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.shared.api.FieldError
import com.kostolany.server.shared.api.RetryHint
import com.kostolany.server.shared.application.AccountMinuteQuota
import com.kostolany.server.shared.application.database
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Isolation
import org.springframework.transaction.annotation.Transactional
import java.security.MessageDigest
import java.time.Clock
import java.time.Instant
import java.util.UUID

/** 구매 준비 재전송과 증거 결과 조회가 동일한 원본 판별과 현재 자격을 사용한다. */
@Service
class PurchaseResultProjection(private val memberships: MembershipReads, private val purchases: PurchaseRepository) {
    /** 일치하는 확인·예약 원본과 같은 시점의 현재 회원 자격만 응답에 포함한다. */
    internal fun view(actor: UUID, id: UUID, stored: StoredPurchase, at: Instant = purchases.now()): Purchase {
        if ((stored.state == "confirmed" && stored.result == null) || (stored.state == "scheduled" && stored.scheduled == null)) unavailable()
        val current = memberships.snapshot(actor, at, memberships.facts(actor, at))
        val poll = if (!stored.hasNextAttempt) {
            null
        } else {
            when (stored.state) {
                "verifying" -> 2
                "pending", "scheduled" -> 5
                "unknown" -> 10
                else -> null
            }
        }
        return Purchase(id, actor, stored.version, stored.offerId, stored.state, stored.result, stored.scheduled, stored.rejection, current, poll)
    }
}

/** 본인 의도의 결과를 같은 읽기 스냅샷으로 복구하고 아무 작업도 확보하지 않는다. */
@Service
internal class PurchaseResults(
    private val accounts: AccountAccess,
    private val purchases: PurchaseRepository,
    private val work: PurchaseWorkRepository,
    private val projection: PurchaseResultProjection,
    clock: Clock,
) {
    private val quota = AccountMinuteQuota(clock, 120, "잠시 후 구매 결과를 확인해 주세요.")

    /** 구매 결과 폴링은 계정별 읽기 예산을 사용한다. */
    fun admit(subject: UUID) = quota.acquire(subject)

    /** GET 결과는 기존 구매 의도와 현재 자격을 포착한 읽기 전용 값이다. */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    fun find(subject: UUID, id: UUID): Purchase {
        val actor = accounts.require(subject).id
        return projection.view(actor, id, purchases.find(actor, id, lock = false) ?: purchaseNotFound())
    }

    /** 증거 검사 전에 본인의 원래 공급자 범위만 조회하고 DB 거래를 닫는다. */
    @Transactional(readOnly = true)
    fun scope(subject: UUID, id: UUID): StoreScope {
        val actor = accounts.require(subject).id
        return work.work(PurchaseWorkKey(actor, id), false)?.scope ?: purchaseNotFound()
    }
}

/** 서명 확인과 증거 암호화는 외부 작업과 분리하여 접수 경계를 짧게 유지한다. */
@Service
internal class PurchaseVerification(
    private val results: PurchaseResults,
    private val receipts: PurchaseEvidenceReceipts,
    private val vault: PurchaseEvidenceVault,
    private val stores: List<StorePurchaseVerifier>,
    private val settings: MembershipStoreProperties,
    clock: Clock,
) {
    private val quota = AccountMinuteQuota(clock, 10, "잠시 후 구매 확인을 다시 시도해 주세요.")

    /** 기존 본인 의도에 최초 증거만 접수하고 동일한 증거의 재전송은 결과를 복구한다. */
    fun submit(subject: UUID, id: UUID, proof: StoreEvidence): Purchase {
        quota.acquire(subject)
        val scope = database(false) { results.scope(subject, id) }
        if (scope.provider != proof.provider) throw verificationError("PURCHASE_PRODUCT_MISMATCH")
        if (settings.checked().environment != scope.environment || settings.appIdentifier(scope.provider) != scope.app) throw verificationError("PROVIDER_UNAVAILABLE")
        try {
            val identity = stores.single { it.provider == proof.provider }.identity(scope, proof)
            val digest = vault.digest(scope, "proof", identity)
            val cipher = vault.seal(id, "proof", proof.value)
            database(RetryHint.CHECK_OPERATION) { receipts.receive(subject, id, scope, digest, cipher) }
        } catch (failure: StoreVerificationFailure) {
            throw verificationError(failure.code)
        }
        return database(RetryHint.CHECK_OPERATION) { results.find(subject, id) }
    }
}

/** 접수 상태와 요청 세대만 원자적으로 바꾸며 외부 공급자를 기다리지 않는다. */
@Service
internal class PurchaseEvidenceReceipts(private val accounts: AccountAccess, private val work: PurchaseWorkRepository, private val purchases: PurchaseRepository) {
    /** 동일 경제 증거를 다시 제출해도 기존 암호문이나 업무 상태를 덮어쓰지 않는다. */
    @Transactional(rollbackFor = [Exception::class])
    fun receive(subject: UUID, id: UUID, scope: StoreScope, digest: ByteArray, cipher: ByteArray) {
        val actor = accounts.require(subject, lock = true).id
        val account = work.account(actor) ?: purchaseNotFound()
        val current = work.work(PurchaseWorkKey(actor, id), true) ?: purchaseNotFound()
        if (current.scope != scope) throw verificationError("PURCHASE_PRODUCT_MISMATCH")
        if (current.digest != null) {
            if (!MessageDigest.isEqual(current.digest, digest)) throw verificationError("OPERATION_CONFLICT")
            return
        }
        if (current.state != "prepared") throw verificationError("OPERATION_CONFLICT")
        work.receive(current, account, digest, cipher, purchases.now())
    }
}

/** 같은 계정에 속하지 않거나 없는 의도에 동일한 공개 오류를 반환한다. */
internal fun purchaseNotFound(): Nothing = throw ApiFailure(HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND", "구매 기록을 찾을 수 없어요.")

/** 검증 상세나 증거 전문을 포함하지 않는 고정 오류를 반환한다. */
internal fun verificationError(code: String): ApiFailure = when (code) {
    "PROOF_INVALID" -> ApiFailure(HttpStatus.BAD_REQUEST, code, "구매 증거를 확인할 수 없어요.", RetryHint.CHECK_OPERATION, listOf(FieldError("/proof", "INVALID_PROOF", "스토어 구매 결과를 다시 확인해 주세요.")))
    "PURCHASE_PRODUCT_MISMATCH" -> ApiFailure(HttpStatus.CONFLICT, code, "구매 상품을 다시 확인해 주세요.", RetryHint.RELOAD)
    "PURCHASE_ACCOUNT_MISMATCH", "OPERATION_CONFLICT" -> ApiFailure(HttpStatus.CONFLICT, code, "구매 기록을 다시 확인해 주세요.")
    else -> ApiFailure(HttpStatus.SERVICE_UNAVAILABLE, "PROVIDER_UNAVAILABLE", "구매 확인을 다시 시도해 주세요.", RetryHint.CHECK_OPERATION)
}
