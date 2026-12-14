package com.kostolany.server.membership.application

import com.kostolany.server.account.application.AccountTransactions
import com.kostolany.server.membership.infrastructure.MAX_MEMBERSHIP_VERSION
import com.kostolany.server.membership.infrastructure.MembershipReconciliationRepository
import com.kostolany.server.membership.infrastructure.PurchaseEvidenceVault
import com.kostolany.server.membership.infrastructure.PurchaseRepository
import com.kostolany.server.membership.infrastructure.PurchaseWorkKey
import com.kostolany.server.membership.infrastructure.PurchaseWorkRepository
import com.kostolany.server.membership.infrastructure.ReconciliationJob
import com.kostolany.server.membership.infrastructure.ReconciliationJobKey
import com.kostolany.server.membership.infrastructure.ReconciliationRow
import com.kostolany.server.membership.infrastructure.VerificationAccount
import com.kostolany.server.membership.infrastructure.VerificationLease
import com.kostolany.server.membership.infrastructure.VerifiedPurchaseRepository
import com.kostolany.server.membership.infrastructure.increment
import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.shared.api.RetryHint
import com.kostolany.server.shared.application.database
import org.slf4j.LoggerFactory
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Duration
import java.time.Instant
import java.util.UUID

/** 외부 조회의 권한은 구매 작업과 동일한 계정 임대에 결속한다. */
internal class ClaimedReconciliation(val job: ReconciliationJob, val lease: VerificationLease)

/** 앱 증거와 서버가 이미 암호화한 구독 키의 조회 경로를 구분한다. */
internal class ReconciliationSource(val scope: StoreScope, val value: String, val known: Boolean)

/** 두 유스케이스 사이에도 현재 임대·세대와 PostgreSQL 잠금 순서를 공유한다. */
@Service
internal class ReconciliationWorkTransactions(
    private val accounts: AccountTransactions,
    private val purchases: PurchaseRepository,
    private val repository: MembershipReconciliationRepository,
    private val work: PurchaseWorkRepository,
    private val ledger: VerifiedPurchaseRepository,
    private val verifiedLedger: VerifiedSubscriptionLedger,
    private val vault: PurchaseEvidenceVault,
) {
    private val logger = LoggerFactory.getLogger(javaClass)

    /** 짧은 거래에서 처리할 원본과 발행된 임대를 읽고 외부 호출 전에 커밋한다. */
    @Transactional(rollbackFor = [Exception::class])
    fun claim(key: ReconciliationJobKey): ClaimedReconciliation? {
        val account = lockAccount(key) ?: return null
        val now = purchases.now()
        if (account.until?.isAfter(now) == true) return null
        val parent = repository.find(key.actor, key.parent, lock = true) ?: return null
        val job = repository.job(key, lock = true) ?: return null
        if (parent.complete || job.due == null || job.due > now || job.state !in setOf("pending", "unknown")) return null
        if (parent.version >= MAX_MEMBERSHIP_VERSION) {
            repository.parkVersionExhausted(key, now)
            logger.warn("Membership reconciliation item={} code=VERSION_EXHAUSTED", key.item)
            return null
        }
        val lease = work.claim(PurchaseWorkKey(key.actor, key.item), account, now)
        repository.claim(key, lease, now)
        return ClaimedReconciliation(job, lease)
    }

    /** 결과 반영 거래에서 소유·순서·상품을 재확인하고 canonical 거래 및 항목을 함께 확정한다. */
    @Transactional(rollbackFor = [Exception::class])
    fun apply(claim: ClaimedReconciliation, source: ReconciliationSource, observed: VerifiedStorePurchase) {
        val key = claim.job.key
        val account = lockAccount(key) ?: return
        val scope = source.scope
        val digest = vault.digest(scope, "subscription", observed.key)
        val priorDigest = observed.predecessor?.let { vault.digest(scope, "subscription", it) }
        ledger.lockOwned(key.actor, ledger.subscriptions(scope, digest, priorDigest).filter { it.actor == key.actor }.map { it.id })
        val parent = repository.find(key.actor, key.parent, lock = true) ?: return
        val job = repository.job(key, lock = true) ?: return
        val now = purchases.now()
        if (!accept(claim, account, job, now)) return
        val existing = ledger.subscription(scope, digest)
        val predecessor = priorDigest?.let { ledger.subscription(scope, it) }
        verifiedLedger.requireOwner(key.actor, account, scope, observed, existing, predecessor)
        if (observed.providerState == "SUBSCRIPTION_STATE_PENDING_PURCHASE_CANCELED" ||
            (existing != null && scope.provider == "google" && ledger.wasReplaced(existing.id, key.actor))
        ) {
            finish(parent, job, claim.lease, "noEntitlement", existing?.id, null, null, null, now)
            return
        }
        if (observed.state == "pending") {
            finish(parent, job, claim.lease, "pending", job.subscription?.id, null, null, retryTime(job.attempts, now, null), now)
            reportUnresolved(job, 0, "PROVIDER_PENDING", now)
            return
        }
        val mapped = verifiedLedger.mapItems(scope, observed.items)
        val id = existing?.id ?: UUID.randomUUID()
        val changed = verifiedLedger.persist(key.actor, scope, id, digest, existing, predecessor?.id, observed, mapped, now)
        val effective = mapped.filter { (item, _) ->
            !item.scheduled && item.order != null && item.start?.isAfter(now) != true &&
                (item.grace ?: item.end)?.isAfter(now) == true && item.revoked?.isAfter(now) != false
        }.takeIf { observed.state in setOf("active", "grace") }.orEmpty()
        // 제출한 Apple 과거 주문도 현재 구독을 덮지 않고 같은 원본 계열의 거래로만 확인한다.
        val canonical = observed.submitted?.let { submitted ->
            val offer = verifiedLedger.mapItems(scope, listOf(submitted)).single().second
            val order = checkNotNull(submitted.order)
            ledger.record(scope, key.actor, id, offer, submitted, null, vault.digest(scope, "order", order), now, refreshExisting = false)
        } ?: (effective.ifEmpty { mapped.filterNot { it.first.scheduled } }).firstNotNullOfOrNull { (item, _) ->
            item.order?.let { ledger.transaction(scope, it) }?.takeIf { it.actor == key.actor }
        }
        if (scope.provider == "google" && observed.ack == "pending" && effective.isNotEmpty()) ledger.scheduleAck(id, key.actor, observed.started, now)
        val replaced = predecessor != null && effective.any { (item, _) -> item.order?.let { ledger.transaction(scope, it)?.subscription } == id } &&
            ledger.retirePredecessor(predecessor.id, key.actor, now)
        finish(
            parent, job, claim.lease, if (effective.isEmpty()) "noEntitlement" else "applied", id, canonical?.id, null, null, now,
            changed = changed || replaced, observed = true,
        )
    }

    /** 계정 오류에 상대 원본을 남기지 않고 재시도 가능한 장애만 미확정으로 기록한다. */
    @Transactional(rollbackFor = [Exception::class])
    fun failed(claim: ClaimedReconciliation, source: ReconciliationSource?, failure: StoreVerificationFailure) {
        val key = claim.job.key
        val account = lockAccount(key) ?: return
        val unavailableLookup = failure.code == STORE_LOOKUP_UNAVAILABLE
        val endedSubscription = if (unavailableLookup && source?.scope?.provider == "google") {
            ledger.subscription(source.scope, vault.digest(source.scope, "subscription", source.value))?.takeIf { it.actor == key.actor }
        } else {
            null
        }
        if (endedSubscription != null) ledger.lockOwned(key.actor, listOf(endedSubscription.id))
        val parent = repository.find(key.actor, key.parent, lock = true) ?: return
        val job = repository.job(key, lock = true) ?: return
        val now = purchases.now()
        if (!accept(claim, account, job, now)) return
        if (endedSubscription != null) ledger.markLookupUnavailable(endedSubscription.id, key.actor, now)
        val mismatch = failure.code == "PURCHASE_ACCOUNT_MISMATCH"
        val state = when {
            mismatch -> "accountMismatch"
            failure.definitive || unavailableLookup -> "rejected"
            else -> "unknown"
        }
        val failedAttempts = if (job.state == "unknown") job.attempts else 1
        val retry = if (state == "unknown") retryTime(failedAttempts, now, failure.retryAt) else null
        finish(
            parent, job, claim.lease, state, job.subscription?.id?.takeUnless { mismatch }, null, failure.code, retry, now,
            attempts = failedAttempts.takeIf { retry != null },
        )
        if (retry != null) reportUnresolved(job, failedAttempts, failure.code, now)
    }

    /** 장기 미확정과 연속 실패는 조회 정책을 바꾸지 않고 비밀 없는 운영 경보로만 기록한다. */
    private fun reportUnresolved(job: ReconciliationJob, failures: Int, code: String, now: Instant) {
        val age = Duration.between(job.createdAt, now)
        if (failures >= 10 || age >= Duration.ofHours(1)) {
            logger.warn("Membership reconciliation item={} consecutiveFailures={} ageSeconds={} code={}", job.key.item, failures, age.seconds, code)
        }
    }

    /** 계정 임대가 교체되면 기존 작업은 결과 쓰기 권한을 잃는다. */
    private fun accept(claim: ClaimedReconciliation, account: VerificationAccount, job: ReconciliationJob, now: Instant): Boolean {
        val lease = claim.lease
        if (account.token != lease.token || account.claimed != lease.generation || account.until?.isAfter(now) != true || job.token != lease.token) return false
        if (account.generation == lease.generation) return true
        repository.abandon(job.key, now)
        work.release(job.key.actor, lease, now, advance = false)
        return false
    }

    /** 노출한 항목 판정이 달라질 때만 부모 페이지를 무효화하고 나머지 항목은 보존한다. */
    private fun finish(
        parent: ReconciliationRow,
        job: ReconciliationJob,
        lease: VerificationLease,
        state: String,
        subscription: UUID?,
        transaction: UUID?,
        error: String?,
        due: Instant?,
        now: Instant,
        changed: Boolean = false,
        observed: Boolean = false,
        attempts: Int? = null,
    ) {
        repository.finish(job, state, subscription, transaction, error, due, now, attempts)
        if (state != job.state || error != job.error || job.subscription?.id != subscription || transaction != null) {
            repository.summarize(job.key.actor, job.key.parent, increment(parent.version), now)
        }
        work.release(job.key.actor, lease, now, advance = true, changed = changed, observed = observed)
    }

    /** AppUser의 현재 권한을 확보한 뒤에만 공유 멤버십 행을 잠근다. */
    private fun lockAccount(key: ReconciliationJobKey): VerificationAccount? = if (accounts.lockActor(key.actor)) work.account(key.actor) else null
}

/** 복원 작업자는 커밋된 임대에서만 외부 조회를 실행하며 공급자 원문을 기록하지 않는다. */
@Service
internal class MembershipReconciliationWorker(
    private val repository: MembershipReconciliationRepository,
    private val transactions: ReconciliationWorkTransactions,
    private val settings: MembershipStoreProperties,
    private val stores: List<StorePurchaseVerifier>,
    private val vault: PurchaseEvidenceVault,
) {
    private val logger = LoggerFactory.getLogger(javaClass)

    /** 장애가 난 명령이 다른 계정 후보의 검증을 선점하지 않도록 저장된 작업을 재확인한다. */
    fun verifyOnce(): Boolean {
        if (!vault.configured()) return false
        for (candidate in database(false) { repository.due() }) {
            try {
                val claim = database(RetryHint.CHECK_OPERATION) { transactions.claim(candidate) } ?: continue
                var source: ReconciliationSource? = null
                try {
                    val resolved = source(claim.job)
                    source = resolved
                    val store = stores.single { it.provider == resolved.scope.provider }
                    val observed = if (resolved.known) store.verifyKnown(resolved.scope, resolved.value) else store.verify(resolved.scope, StoreEvidence(resolved.scope.provider, resolved.value))
                    database(RetryHint.CHECK_OPERATION) { transactions.apply(claim, resolved, observed) }
                } catch (failure: StoreVerificationFailure) {
                    database(RetryHint.CHECK_OPERATION) { transactions.failed(claim, source, failure) }
                    logger.info("Membership reconciliation item={} code={}", candidate.item, failure.code)
                } catch (failure: ApiFailure) {
                    database(RetryHint.CHECK_OPERATION) { transactions.failed(claim, source, StoreVerificationFailure("DB_APPLY_RETRY")) }
                    logger.warn("Membership reconciliation item={} code={}", candidate.item, failure.code)
                }
                return true
            } catch (failure: ApiFailure) {
                logger.warn("Membership reconciliation item={} code={}", candidate.item, failure.code)
            }
        }
        return false
    }

    /** 복호화된 제출 증거와 알려진 구독 키를 접수 당시 앱·환경 범위에서만 재조회한다. */
    private fun source(job: ReconciliationJob): ReconciliationSource {
        val subscription = job.subscription
        if (job.cipher == null && subscription != null) {
            if (subscription.scope != settings.scopeFor(subscription.scope.provider)) throw StoreVerificationFailure("PROVIDER_NOT_CONFIGURED")
            val encrypted = subscription.encrypted ?: throw StoreVerificationFailure(STORE_LOOKUP_UNAVAILABLE)
            return ReconciliationSource(subscription.scope, vault.open(subscription.id, "subscription", encrypted), true)
        }
        val scope = settings.scopeFor(if (job.platform == "ios") "apple" else "google")
        val fields = vault.open(job.key.item, "restore", checkNotNull(job.cipher)).split('\u0000', limit = 3)
        if (fields.size != 3 || fields[0] != scope.environment || fields[1] != scope.app) throw StoreVerificationFailure("PROVIDER_NOT_CONFIGURED")
        return ReconciliationSource(scope, fields[2], false)
    }
}

/** 기존 검증 스케줄과 같은 설정으로 복원 due 작업을 실행한다. */
@Service
@ConditionalOnProperty(name = ["app.membership.verification-scheduled"], matchIfMissing = true)
internal class MembershipReconciliationSchedule(private val worker: MembershipReconciliationWorker) {
    private val logger = LoggerFactory.getLogger(javaClass)

    /** 짧은 주기로 due 후보의 복구를 시도한다. */
    @Scheduled(fixedDelay = 1000)
    fun verify() {
        try {
            worker.verifyOnce()
        } catch (failure: ApiFailure) {
            logger.warn("Membership reconciliation poll code={}", failure.code)
        }
    }
}
