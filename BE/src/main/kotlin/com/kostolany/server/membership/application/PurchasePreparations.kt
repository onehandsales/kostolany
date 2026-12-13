package com.kostolany.server.membership.application

import com.fasterxml.jackson.databind.ObjectMapper
import com.kostolany.server.account.application.AccountAccess
import com.kostolany.server.membership.infrastructure.PublicMembershipRepository
import com.kostolany.server.membership.infrastructure.PurchaseRepository
import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.shared.api.RetryHint
import com.kostolany.server.shared.application.AccountMinuteQuota
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.math.BigDecimal
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.Clock
import java.time.Instant
import java.util.Base64
import java.util.UUID

/** 화면에서 승인한 구매 조건으로 한 명령을 식별한다. */
data class PreparePurchaseCommand(
    val operationId: UUID,
    val offerId: UUID,
    val mappingVersion: Long,
    val expectedEntitlementVersion: Long,
    val displayedAmount: BigDecimal,
    val displayedCurrency: String,
    val locale: String,
    val storefront: String,
)

/** 원래 의도에 대한 확인 거래를 현재 자격과 별도로 전달한다. */
data class PurchaseConfirmation(val confirmationId: UUID, val requestId: UUID, val userId: UUID, val tier: String, val period: String, val confirmedAt: Instant)

/** 구매 의도의 저장 상태와 요청 시점의 자격을 함께 보여 준다. */
data class Purchase(
    val operationId: UUID,
    val userId: UUID,
    val version: Long,
    val offerId: UUID,
    val state: String,
    val result: PurchaseConfirmation?,
    val scheduledChange: ScheduledChange?,
    val rejectionCode: String?,
    val current: Membership,
    val nextPollAfterSeconds: Int? = null,
)

/** 확인된 본인의 해당 스토어에 필요한 구매자 결속만 전달한다. */
class PurchaseBinding(
    val provider: String,
    val appAccountToken: UUID?,
    val obfuscatedAccountId: String?,
    val replacementMode: String? = null,
    val existingPurchaseToken: String? = null,
)

/** 최초 접수와 복구에서 동일한 응답 형식을 사용한다. */
data class PreparedPurchase(val purchase: Purchase, val binding: PurchaseBinding)

/** 저장 여부로 최초 응답과 복구 응답의 HTTP 상태를 고른다. */
data class PurchasePreparation(val value: PreparedPurchase, val created: Boolean)

/** 계정 결속과 구매 의도를 한 거래에서 확정하며 공급자 청구와 분리한다. */
@Service
class PurchasePreparations(
    private val accounts: AccountAccess,
    private val memberships: MembershipReads,
    private val catalog: PublicMembershipRepository,
    private val purchases: PurchaseRepository,
    private val mapper: ObjectMapper,
    clock: Clock,
) {
    private val quota = AccountMinuteQuota(clock, 10, "잠시 후 구매 준비를 다시 확인해 주세요.")
    private val random = SecureRandom()

    /** 검증된 주체별로 HTTP 요청 한 번의 준비 호출 예산을 차감한다. */
    fun admit(subject: UUID) = quota.acquire(subject)

    /** 계정 잠금으로 준비를 직렬화하고 같은 명령은 저장된 의도로 복구한다. */
    @Transactional(rollbackFor = [Exception::class])
    fun prepare(subject: UUID, command: PreparePurchaseCommand): PurchasePreparation {
        val actor = accounts.require(subject, lock = true).id
        val fingerprint = fingerprint(actor, command)
        val binding = purchases.lockBinding(actor)
        val existing = purchases.find(actor, command.operationId)
        if (existing != null) {
            if (!MessageDigest.isEqual(existing.fingerprint, fingerprint)) conflict("OPERATION_CONFLICT")
            if ((existing.state == "confirmed" && existing.result == null) || (existing.state == "scheduled" && existing.scheduled == null)) unavailable()
            val asOf = purchases.now()
            val current = memberships.snapshot(actor, asOf, memberships.facts(actor, asOf))
            val purchase = Purchase(command.operationId, actor, existing.version, existing.offerId, existing.state, existing.result, existing.scheduled, existing.rejection, current)
            return PurchasePreparation(PreparedPurchase(purchase, checkNotNull(binding).forProvider(existing.provider)), false)
        }

        val sale = catalog.lockSale(command.offerId)
        if (sale == null || sale.mappingVersion != command.mappingVersion) conflict("OFFER_CHANGED", RetryHint.RELOAD)
        memberships.validate(sale)
        if ((binding?.version ?: 0L) != command.expectedEntitlementVersion) conflict("VERSION_CONFLICT", RetryHint.RELOAD)
        if (purchases.hasUnresolvedProof(actor)) conflict("PURCHASE_IN_PROGRESS", RetryHint.CHECK_OPERATION)
        val asOf = purchases.now()
        val facts = memberships.facts(actor, asOf)
        when (memberships.selection(facts, sale)) {
            "samePlan" -> conflict("PLAN_ALREADY_ACTIVE", RetryHint.RELOAD)
            "downgradeBlocked" -> conflict("PLAN_CHANGE_NOT_ALLOWED")
            "managedElsewhere" -> conflict("SUBSCRIPTION_MANAGED_ELSEWHERE")
            "available" -> Unit
            else -> conflict("PLAN_CHANGE_UNCONFIGURED")
        }
        val confirmedBinding = binding ?: purchases.createBinding(actor, UUID.randomUUID(), Base64.getUrlEncoder().withoutPadding().encodeToString(ByteArray(32).also(random::nextBytes)))
        if (!purchases.insert(actor, command, fingerprint)) conflict("OPERATION_CONFLICT")
        val current = memberships.snapshot(actor, asOf, facts).copy(entitlementVersion = confirmedBinding.version)
        return PurchasePreparation(
            PreparedPurchase(Purchase(command.operationId, actor, 1L, sale.id, "prepared", null, null, null, current), confirmedBinding.forProvider(sale.store.provider)),
            true,
        )
    }

    /** 소수의 불필요한 끝자리와 JSON 키 순서를 제거하고 승인 조건을 지문에 결속한다. */
    private fun fingerprint(actor: UUID, command: PreparePurchaseCommand): ByteArray = MessageDigest.getInstance("SHA-256").digest(
        mapper.writeValueAsBytes(
            listOf(
                "membership.purchase.prepare", actor, command.operationId, command.offerId, command.mappingVersion, command.expectedEntitlementVersion,
                command.displayedAmount.stripTrailingZeros().toPlainString(), command.displayedCurrency, command.locale, command.storefront,
            ),
        ),
    )

    /** 충돌 이유와 복구 경로만 공개하고 다른 구매 시도의 정보는 전달하지 않는다. */
    private fun conflict(code: String, retry: RetryHint = RetryHint.NONE): Nothing = throw ApiFailure(HttpStatus.CONFLICT, code, "구매 준비 조건을 다시 확인해 주세요.", retry)
}
