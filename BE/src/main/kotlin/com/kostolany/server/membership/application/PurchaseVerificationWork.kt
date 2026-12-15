package com.kostolany.server.membership.application

import com.kostolany.server.account.application.AccountTransactions
import com.kostolany.server.membership.infrastructure.AcknowledgementWork
import com.kostolany.server.membership.infrastructure.LedgerSubscription
import com.kostolany.server.membership.infrastructure.MAX_MEMBERSHIP_VERSION
import com.kostolany.server.membership.infrastructure.PurchaseEvidenceVault
import com.kostolany.server.membership.infrastructure.PurchaseRepository
import com.kostolany.server.membership.infrastructure.PurchaseWork
import com.kostolany.server.membership.infrastructure.PurchaseWorkKey
import com.kostolany.server.membership.infrastructure.PurchaseWorkRepository
import com.kostolany.server.membership.infrastructure.VerificationAccount
import com.kostolany.server.membership.infrastructure.VerificationLease
import com.kostolany.server.membership.infrastructure.VerifiedPurchaseRepository
import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.shared.api.RetryHint
import com.kostolany.server.shared.application.database
import org.slf4j.LoggerFactory
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.context.annotation.Configuration
import org.springframework.scheduling.annotation.EnableScheduling
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Duration
import java.time.Instant
import java.util.UUID

/** 외부 호출이 사용할 원래 증거와 거래에서 확보한 세대를 분리해 보유한다. */
internal class ClaimedVerification(val work: PurchaseWork, val lease: VerificationLease)

/** 이미 구매를 제공한 토큰에 대해 확인 통지를 시도할 수 있는 작업이다. */
internal class ClaimedAcknowledgement(val work: AcknowledgementWork, val lease: VerificationLease, val buyer: String)

/** 권한이 같은 결과만 DB 단위로 확정하고 원본 잠금 획득 순서를 유지한다. */
@Service
internal class PurchaseVerificationTransactions(
    private val accounts: AccountTransactions,
    private val purchases: PurchaseRepository,
    private val work: PurchaseWorkRepository,
    private val ledger: VerifiedPurchaseRepository,
    private val vault: PurchaseEvidenceVault,
    private val verifiedLedger: VerifiedSubscriptionLedger,
) {
    private val logger = LoggerFactory.getLogger(javaClass)

    /** 기존 의도의 증거를 읽을 작업 하나를 임대하고 거래를 닫는다. */
    @Transactional(rollbackFor = [Exception::class])
    fun claim(key: PurchaseWorkKey): ClaimedVerification? {
        val account = lockAccount(key) ?: return null
        val job = work.work(key, true) ?: return null
        val now = purchases.now()
        if (account.until?.isAfter(now) == true || job.due == null || job.due > now || job.encrypted == null || job.state !in setOf("verifying", "pending", "unknown", "scheduled")) return null
        if (job.version >= MAX_MEMBERSHIP_VERSION) {
            work.parkVersionExhausted(job, now)
            logger.warn("Purchase verification operation={} code=VERSION_EXHAUSTED", key.id)
            return null
        }
        val lease = work.claim(key, account, now)
        work.markPurchaseClaim(job, lease, now)
        return ClaimedVerification(job, lease)
    }

    /** 검증된 공급자 결과를 현재 계정 임대와 의도에 맞을 때만 전부 적용한다. */
    @Transactional(rollbackFor = [Exception::class])
    fun apply(claim: ClaimedVerification, verified: VerifiedStorePurchase) {
        val key = claim.work.key
        val account = lockAccount(key) ?: return
        val scope = claim.work.scope
        val providerKey = vault.digest(scope, "subscription", verified.key)
        val predecessorKey = verified.predecessor?.let { vault.digest(scope, "subscription", it) }
        ledger.lockOwned(key.actor, ledger.subscriptions(scope, providerKey, predecessorKey).filter { it.actor == key.actor }.map { it.id })
        val job = work.work(key, true) ?: return
        val now = purchases.now()
        if (!acceptLease(claim, account, job, now)) return

        val existing = ledger.subscription(scope, providerKey)
        val predecessor = predecessorKey?.let { ledger.subscription(scope, it) }
        verifiedLedger.requireOwner(key.actor, account, scope, verified, existing, predecessor)
        if (verified.state == "pending") {
            if (verified.items.none { it.plan == job.plan }) throw StoreVerificationFailure("PURCHASE_PRODUCT_MISMATCH", true)
            val canceled = verified.pendingPurchaseCanceled
            work.finishPurchase(
                job,
                if (canceled) "rejected" else "pending",
                null,
                null,
                "PURCHASE_NOT_EFFECTIVE".takeIf { canceled },
                null,
                if (canceled) null else retryTime(job.attempts, now, null),
                now,
            )
            work.release(key.actor, claim.lease, now, advance = true)
            if (!canceled) reportUnresolved(job, 0, "PURCHASE_PENDING", now)
            return
        }
        applyVerified(claim, job, verified, existing, predecessor?.id, providerKey, now)
    }

    /** 공급자 장애 또는 적용 롤백 뒤에도 같은 증거를 안전하게 재조회할 수 있게 한다. */
    @Transactional(rollbackFor = [Exception::class])
    fun failed(claim: ClaimedVerification, failure: StoreVerificationFailure) {
        val account = lockAccount(claim.work.key) ?: return
        val lookupUnavailable = failure.code == STORE_LOOKUP_UNAVAILABLE
        val subscription = if (lookupUnavailable && claim.work.scope.provider == "google") {
            val job = claim.work
            val token = vault.open(job.key.id, "proof", checkNotNull(job.encrypted))
            ledger.subscription(job.scope, vault.digest(job.scope, "subscription", token))?.takeIf { it.actor == job.key.actor }
        } else {
            null
        }
        if (subscription != null) ledger.lockOwned(claim.work.key.actor, listOf(subscription.id))
        val job = work.work(claim.work.key, true) ?: return
        val now = purchases.now()
        if (!acceptLease(claim, account, job, now)) return
        if (subscription != null) ledger.markLookupUnavailable(subscription.id, job.key.actor, now)
        val failedAttempts = if (job.lastError == null) 1 else job.attempts
        val next = if (failure.definitive || lookupUnavailable) null else retryTime(failedAttempts, now, failure.retryAt)
        val preserveSchedule = job.state == "scheduled" && !failure.definitive
        work.finishPurchase(
            job,
            if (failure.definitive) {
                "rejected"
            } else if (preserveSchedule) {
                "scheduled"
            } else {
                "unknown"
            },
            if (preserveSchedule) purchases.find(job.key.actor, job.key.id, lock = false)?.scheduled?.subscriptionId else null,
            null,
            failure.code.takeIf { failure.definitive },
            failure.code,
            next,
            now,
            attempts = failedAttempts.takeIf { next != null },
        )
        work.release(job.key.actor, claim.lease, now, advance = true)
        if (next != null) reportUnresolved(job, failedAttempts, failure.code, now)
    }

    /** 연속 실패와 장기 미확정은 상태를 종결하지 않고 비밀 없는 운영 경보로 기록한다. */
    private fun reportUnresolved(job: PurchaseWork, failures: Int, code: String, now: Instant) {
        val age = Duration.between(job.createdAt, now)
        if (failures >= 10 || age >= Duration.ofHours(1)) {
            logger.warn("Purchase verification operation={} consecutiveFailures={} ageSeconds={} code={}", job.key.id, failures, age.seconds, code)
        }
    }

    /** 커밋된 Google 구독에 대해서만 별도의 영속 확인 작업을 확보한다. */
    @Transactional(rollbackFor = [Exception::class])
    fun claimAcknowledgement(key: PurchaseWorkKey): ClaimedAcknowledgement? {
        val account = lockAccount(key) ?: return null
        val job = work.acknowledgement(key) ?: return null
        val now = purchases.now()
        if (account.until?.isAfter(now) == true || job.due > now) return null
        when {
            job.deadline == null -> logger.warn("Purchase acknowledgement subscription={} code=ACK_DEADLINE_UNKNOWN", key.id)
            !job.deadline.isAfter(now) -> logger.warn("Purchase acknowledgement subscription={} code=ACK_DEADLINE_ELAPSED", key.id)
        }
        val lease = work.claim(key, account, now)
        work.markAckClaim(key, lease, now)
        return ClaimedAcknowledgement(job, lease, account.google)
    }

    /** 공급자 상태를 확인한 뒤 실제 전송에 필요한 시간과 현재 작업 권한을 다시 확인한다. */
    @Transactional(rollbackFor = [Exception::class])
    fun maySendAcknowledgement(claim: ClaimedAcknowledgement): Boolean {
        val key = claim.work.key
        val account = lockAccount(key) ?: return false
        val job = work.acknowledgement(key) ?: return false
        val deadline = purchases.now().plusSeconds(STORE_HTTP_BUDGET_SECONDS + 1)
        return account.token == claim.lease.token && account.claimed == claim.lease.generation && account.generation == claim.lease.generation &&
            account.until?.isAfter(deadline) == true && account.google == claim.buyer && job.scope == claim.work.scope &&
            job.product == claim.work.product && job.encrypted.contentEquals(claim.work.encrypted)
    }

    /** 확인 통지 결과를 같은 작업 소유자에게만 반영하고 불명 결과는 다시 조회한다. */
    @Transactional(rollbackFor = [Exception::class])
    fun completeAcknowledgement(claim: ClaimedAcknowledgement, failure: StoreVerificationFailure?) {
        val key = claim.work.key
        val account = lockAccount(key) ?: return
        val job = work.acknowledgement(key) ?: return
        val now = purchases.now()
        if (account.token != claim.lease.token || account.until?.isAfter(now) != true || account.claimed != claim.lease.generation) return
        if (account.generation == claim.lease.generation) {
            if (failure?.code == STORE_LOOKUP_UNAVAILABLE) {
                ledger.markLookupUnavailable(key.id, key.actor, now)
            } else {
                work.finishAck(key, failure == null, failure?.let { retryTime(job.attempts, now, it.retryAt) }, now)
            }
        } else {
            work.finishAck(key, false, now, now)
        }
        work.release(key.actor, claim.lease, now, advance = false)
    }

    /** 사용자 원본과 계정 임대의 순서를 공급자 작업 전체에서 유지한다. */
    private fun lockAccount(key: PurchaseWorkKey): VerificationAccount? = if (accounts.lockActor(key.actor)) work.account(key.actor) else null

    /** 만료되거나 교체된 임대는 결과를 쓰지 않고 더 새 요청은 재조회하도록 양보한다. */
    private fun acceptLease(claim: ClaimedVerification, account: VerificationAccount, job: PurchaseWork, now: Instant): Boolean {
        val lease = claim.lease
        if (account.token != lease.token || account.until?.isAfter(now) != true || account.claimed != lease.generation || job.lease != lease.token) return false
        if (account.generation == lease.generation) return true
        work.abandon(job, now)
        work.release(job.key.actor, lease, now, advance = false)
        return false
    }

    /** 상품과 검증 거래를 결속하고 주문·효력·예약 및 작업 결과를 한 번에 저장한다. */
    private fun applyVerified(
        claim: ClaimedVerification,
        job: PurchaseWork,
        observed: VerifiedStorePurchase,
        existing: LedgerSubscription?,
        predecessor: UUID?,
        providerKey: ByteArray,
        now: Instant,
    ) {
        val selected = ledger.offer(job.offer) ?: throw StoreVerificationFailure("PURCHASE_PRODUCT_MISMATCH", true)
        val containsSelection = observed.submitted?.plan == selected.plan || observed.items.any { item ->
            item.plan == selected.plan || (item.scheduled && item.plan == StorePlan(selected.plan.product))
        }
        if (!containsSelection) throw StoreVerificationFailure("PURCHASE_PRODUCT_MISMATCH", true)
        val mapped = verifiedLedger.mapItems(job.scope, observed.items, selected)
        val scheduled = mapped.firstOrNull { (item, mappedOffer) -> item.scheduled && mappedOffer.id == selected.id }?.first
        val selectedCurrent = mapped.firstOrNull { (item, mappedOffer) -> !item.scheduled && mappedOffer.id == selected.id }?.first
        val submitted = observed.submitted?.takeIf { it.plan == selected.plan }
        if (observed.submitted != null && submitted == null && scheduled == null) throw StoreVerificationFailure("PURCHASE_PRODUCT_MISMATCH", true)
        if (submitted == null && selectedCurrent == null && scheduled == null) throw StoreVerificationFailure("PURCHASE_PRODUCT_MISMATCH", true)

        val scope = job.scope
        val actor = job.key.actor
        val id = existing?.id ?: UUID.randomUUID()
        val effect = observed.state in setOf("active", "grace") && selectedCurrent != null && selectedCurrent.start?.isAfter(now) != true &&
            (selectedCurrent.grace ?: selectedCurrent.end)?.isAfter(now) == true && selectedCurrent.revoked?.isAfter(now) != false
        val candidate = submitted ?: selectedCurrent
        val recognized = candidate?.order?.let { ledger.transaction(scope, it) }
        if (recognized != null && recognized.actor != actor) throw StoreVerificationFailure("PURCHASE_ACCOUNT_MISMATCH", true)
        // 이전 Apple 청구가 최신 구독 항목과 같은 주문일 때만 이번 작업의 신규 확정 후보가 된다.
        val currentlyBought = if (effect && candidate?.order == selectedCurrent?.order) candidate else null
        val previousConfirmation = recognized?.takeIf { it.subscription == id && currentlyBought == null && ledger.wasConfirmed(actor, it.id) }?.also {
            val mappedOffer = ledger.offer(it.offer)
            if (mappedOffer?.plan != selected.plan || mappedOffer.tier != selected.tier || mappedOffer.period != selected.period) throw StoreVerificationFailure("PURCHASE_PRODUCT_MISMATCH", true)
        }
        val canConfirm = previousConfirmation != null || currentlyBought != null

        val origin = currentlyBought?.let { PurchaseOrigin(job.key.id, selected.id, it.order) }
        val changed = verifiedLedger.persist(actor, scope, id, providerKey, existing, predecessor, observed, mapped, now, origin)
        val confirmation = if (canConfirm) {
            previousConfirmation ?: checkNotNull(candidate?.order?.let { ledger.transaction(scope, it) })
        } else {
            null
        }
        val state = when {
            confirmation != null -> "confirmed"
            scheduled != null -> "scheduled"
            observed.state in setOf("expired", "revoked") -> "rejected"
            else -> "pending"
        }
        val carriedAccess = state == "scheduled" && observed.state in setOf("active", "grace") && mapped.any { (item, _) ->
            !item.scheduled && item.order != null && item.start?.isAfter(now) != true && (item.grace ?: item.end)?.isAfter(now) == true
        }
        if (scope.provider == "google" && observed.ack == "pending" && ((confirmation != null && effect) || carriedAccess)) ledger.scheduleAck(id, actor, observed.started, now)
        val retired = predecessor != null && currentlyBought != null && ledger.retirePredecessor(predecessor, actor, now)
        work.finishPurchase(
            job,
            state,
            id,
            confirmation,
            "PURCHASE_NOT_EFFECTIVE".takeIf { state == "rejected" },
            null,
            retryTime(job.attempts, now, null).takeIf { state in setOf("pending", "scheduled") },
            now,
            scheduledAt = scheduled?.effective,
        )
        work.release(actor, claim.lease, now, advance = true, changed = changed || retired, observed = true)
        if (state in setOf("pending", "scheduled")) reportUnresolved(job, 0, "PURCHASE_NOT_EFFECTIVE", now)
    }
}

/** 공급자 호출과 DB 적용을 분리하고 실패한 작업을 영속 큐로 되돌린다. */
@Service
internal class PurchaseVerificationWorker(
    private val jobs: PurchaseWorkRepository,
    private val transactions: PurchaseVerificationTransactions,
    private val stores: List<StorePurchaseVerifier>,
    private val google: StoreAcknowledgements,
    private val vault: PurchaseEvidenceVault,
) {
    private val logger = LoggerFactory.getLogger(javaClass)

    /** 저장된 증거를 짧게 확보한 뒤 별도 공급자 실행과 DB 결과 반영을 진행한다. */
    fun verifyOnce(): Boolean {
        if (!vault.configured()) return false
        for (candidate in database(false) { jobs.duePurchases() }) {
            try {
                val claim = database(RetryHint.CHECK_OPERATION) { transactions.claim(candidate) } ?: continue
                try {
                    val job = claim.work
                    val evidence = StoreEvidence(job.scope.provider, vault.open(job.key.id, "proof", checkNotNull(job.encrypted)))
                    val observed = stores.single { it.provider == job.scope.provider }.verify(job.scope, evidence)
                    database(RetryHint.CHECK_OPERATION) { transactions.apply(claim, observed) }
                } catch (failure: StoreVerificationFailure) {
                    database(RetryHint.CHECK_OPERATION) { transactions.failed(claim, failure) }
                    logger.info("Purchase verification operation={} code={}", candidate.id, failure.code)
                } catch (failure: ApiFailure) {
                    database(RetryHint.CHECK_OPERATION) { transactions.failed(claim, StoreVerificationFailure("DB_APPLY_RETRY")) }
                    logger.warn("Purchase verification operation={} code={}", candidate.id, failure.code)
                }
                return true
            } catch (failure: ApiFailure) {
                logger.warn("Purchase verification operation={} code={}", candidate.id, failure.code)
            }
        }
        return false
    }

    /** 확인 요청 전에 금액을 청구하지 않는 공급자 상태 조회로 외부 결과를 조정한다. */
    fun acknowledgeOnce(): Boolean {
        if (!vault.configured()) return false
        for (candidate in database(false) { jobs.dueAcknowledgements() }) {
            try {
                val claim = database(RetryHint.CHECK_OPERATION) { transactions.claimAcknowledgement(candidate) } ?: continue
                val failure = try {
                    val job = claim.work
                    google.acknowledge(job.scope, vault.open(job.key.id, "subscription", job.encrypted), job.product, claim.buyer) {
                        database(RetryHint.CHECK_OPERATION) { transactions.maySendAcknowledgement(claim) }
                    }
                    null
                } catch (error: StoreVerificationFailure) {
                    logger.warn("Purchase acknowledgement subscription={} code={}", candidate.id, error.code)
                    error
                }
                database(RetryHint.CHECK_OPERATION) { transactions.completeAcknowledgement(claim, failure) }
                return true
            } catch (failure: ApiFailure) {
                logger.warn("Purchase acknowledgement subscription={} code={}", candidate.id, failure.code)
            }
        }
        return false
    }
}

/** 계약의 초기 지연과 공급자가 요청한 나중 시각 중 더 늦은 값을 적용한다. */
internal fun retryTime(attempt: Int, now: Instant, external: Instant?): Instant {
    val seconds = listOf(1L, 5L, 30L, 300L).getOrElse((attempt - 1).coerceAtLeast(0)) { 900L }
    return maxOf(now.plusSeconds(seconds), external ?: now)
}

/** DB에 남은 구매 검증과 제공 확인을 실제 제품 실행에서 재발견한다. */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
@ConditionalOnProperty(name = ["app.membership.verification-scheduled"], matchIfMissing = true)
internal class PurchaseVerificationSchedule(private val worker: PurchaseVerificationWorker) {
    private val logger = LoggerFactory.getLogger(javaClass)

    /** 구매 검증은 공급자 호출마다 임대를 확보하고 결과를 반영한다. */
    @Scheduled(fixedDelay = 1000)
    fun verify() {
        try {
            worker.verifyOnce()
        } catch (failure: ApiFailure) {
            logger.warn("Purchase verification poll code={}", failure.code)
        }
    }

    /** Google 제공 확인은 검증 커밋 이후의 별도 영속 작업으로 운영한다. */
    @Scheduled(fixedDelay = 1000)
    fun acknowledge() {
        try {
            worker.acknowledgeOnce()
        } catch (failure: ApiFailure) {
            logger.warn("Purchase acknowledgement poll code={}", failure.code)
        }
    }
}
