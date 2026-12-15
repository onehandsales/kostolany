package com.kostolany.server.membership.application

import com.kostolany.server.account.application.AccountTransactions
import com.kostolany.server.membership.infrastructure.ApplePurchaseVerifier
import com.kostolany.server.membership.infrastructure.GooglePurchaseVerifier
import com.kostolany.server.membership.infrastructure.MAX_MEMBERSHIP_VERSION
import com.kostolany.server.membership.infrastructure.MembershipRefreshRepository
import com.kostolany.server.membership.infrastructure.PurchaseEvidenceVault
import com.kostolany.server.membership.infrastructure.PurchaseRepository
import com.kostolany.server.membership.infrastructure.PurchaseWorkKey
import com.kostolany.server.membership.infrastructure.PurchaseWorkRepository
import com.kostolany.server.membership.infrastructure.RefreshSubscription
import com.kostolany.server.membership.infrastructure.VerificationAccount
import com.kostolany.server.membership.infrastructure.VerificationLease
import com.kostolany.server.membership.infrastructure.VerifiedPurchaseRepository
import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.shared.api.RetryHint
import com.kostolany.server.shared.application.database
import org.slf4j.LoggerFactory
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.scheduling.annotation.EnableScheduling
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Duration
import java.time.Instant

/** 재조회는 구매와 같은 계정 임대를 사용하며 구독별로 실패를 격리한다. */
internal class SubscriptionRefreshClaim(val subscription: RefreshSubscription, val lease: VerificationLease)

/** 현재 상태의 재조회 반영을 기존 거래 원본과 자격 세대에 원자적으로 연결한다. */
@Service
internal class SubscriptionRefreshTransactions(
    private val accounts: AccountTransactions,
    private val purchases: PurchaseRepository,
    private val work: PurchaseWorkRepository,
    private val refresh: MembershipRefreshRepository,
    private val ledger: VerifiedPurchaseRepository,
    private val verified: VerifiedSubscriptionLedger,
    private val vault: PurchaseEvidenceVault,
) {
    private val logger = LoggerFactory.getLogger(javaClass)

    /** 계정과 구독을 순서대로 잠근 뒤 외부 호출 전 소유 세대를 확정한다. */
    @Transactional(rollbackFor = [Exception::class])
    fun claim(key: PurchaseWorkKey): SubscriptionRefreshClaim? {
        if (!accounts.lockActor(key.actor)) return null
        val account = work.account(key.actor) ?: return null
        val subscription = refresh.lock(key) ?: return null
        val now = purchases.now()
        if (subscription.due?.isAfter(now) == true || account.until?.isAfter(now) == true) return null
        if (subscription.due == null && (subscription.error != null || subscription.state !in setOf("active", "grace", "pending", "unknown"))) return null
        if (subscription.ended != null || account.version >= MAX_MEMBERSHIP_VERSION || subscription.version >= MAX_MEMBERSHIP_VERSION) {
            val code = if (subscription.ended != null) STORE_LOOKUP_UNAVAILABLE else "VERSION_EXHAUSTED"
            refresh.finish(key, null, subscription.attempts, subscription.failedAt ?: now, code, now)
            logger.warn("Membership refresh id={} code={}", key.id, code)
            return null
        }
        val lease = work.claim(key, account, now)
        refresh.begin(key, lease.until, now)
        val unresolved = subscription.failedAt ?: subscription.due.takeIf { subscription.error == "REFRESH_IN_PROGRESS" }
        if (subscription.attempts >= 9 || (unresolved != null && Duration.between(unresolved, now) >= Duration.ofHours(1))) {
            logger.warn("Membership refresh id={} attempts={} code=REFRESH_UNRESOLVED", key.id, subscription.attempts.toLong() + 1)
        }
        return SubscriptionRefreshClaim(subscription, lease)
    }

    /** 전체 관측을 같은 임대에서만 반영하고 이력 조회와 청구를 새로 시작하지 않는다. */
    @Transactional(rollbackFor = [Exception::class])
    fun apply(claim: SubscriptionRefreshClaim, observed: VerifiedStorePurchase) {
        val original = claim.subscription
        val key = original.key
        if (!accounts.lockActor(key.actor)) return
        val account = work.account(key.actor) ?: return
        val scope = original.scope
        val digest = vault.digest(scope, "subscription", observed.key)
        val existing = ledger.subscription(scope, digest) ?: throw StoreVerificationFailure("PURCHASE_ACCOUNT_MISMATCH", true)
        val predecessor = observed.predecessor?.let { ledger.subscription(scope, vault.digest(scope, "subscription", it)) }
        ledger.lockOwned(key.actor, (listOf(key.id) + listOfNotNull(predecessor?.takeIf { it.actor == key.actor }?.id)).distinct())
        val subscription = refresh.lock(key) ?: return
        val now = purchases.now()
        if (!accept(claim, account, now)) return
        if (existing.id != key.id) throw StoreVerificationFailure("PURCHASE_ACCOUNT_MISMATCH", true)
        verified.requireOwner(key.actor, account, scope, observed, existing, predecessor)
        if (subscription.ended != null || (scope.provider == "google" && ledger.wasReplaced(key.id, key.actor))) {
            refresh.finish(key, null, 0, null, "SUBSCRIPTION_REPLACED", now)
            work.release(key.actor, claim.lease, now, advance = true)
            return
        }
        if (observed.state == "pending") throw StoreVerificationFailure("PROVIDER_PENDING")
        val mapped = verified.mapItems(scope, observed.items)
        val changed = verified.persist(key.actor, scope, key.id, digest, existing, predecessor?.id, observed, mapped, now)
        val effective = mapped.filter { (item, _) -> !item.scheduled && item.start?.isAfter(now) != true && (item.grace ?: item.end)?.isAfter(now) == true && item.revoked?.isAfter(now) != false }
            .takeIf { observed.state in setOf("active", "grace") }.orEmpty()
        if (scope.provider == "google" && observed.ack == "pending" && effective.isNotEmpty()) ledger.scheduleAck(key.id, key.actor, observed.started, now)
        val retired = predecessor != null && effective.any { (item, _) -> item.order?.let { ledger.transaction(scope, it)?.subscription } == key.id } && ledger.retirePredecessor(predecessor.id, key.actor, now)
        val next = if (observed.state in setOf("active", "grace", "unknown")) nextRefresh(now, observed.items) else null
        refresh.finish(key, next, 0, null, "REFRESH_COMPLETE".takeIf { next == null }, now)
        work.release(key.actor, claim.lease, now, advance = true, changed = changed || retired, observed = true)
    }

    /** 미확정은 이전 검증 구간을 보존하고 확정 조회 종료만 자동 예약을 멈춘다. */
    @Transactional(rollbackFor = [Exception::class])
    fun failed(claim: SubscriptionRefreshClaim, failure: StoreVerificationFailure) {
        val key = claim.subscription.key
        if (!accounts.lockActor(key.actor)) return
        val account = work.account(key.actor) ?: return
        val current = refresh.lock(key) ?: return
        val now = purchases.now()
        if (!accept(claim, account, now)) return
        val count = current.attempts
        val first = current.failedAt ?: now
        val stop = failure.definitive || failure.code in setOf(STORE_LOOKUP_UNAVAILABLE, "VERSION_EXHAUSTED")
        if (failure.code == STORE_LOOKUP_UNAVAILABLE) ledger.markLookupUnavailable(key.id, key.actor, now)
        refresh.finish(key, if (stop) null else retryTime(count, now, failure.retryAt), count, first, failure.code, now)
        work.release(key.actor, claim.lease, now, advance = stop)
        if (stop || count >= 10 || Duration.between(first, now) >= Duration.ofHours(1)) logger.warn("Membership refresh id={} attempts={} code={}", key.id, count, failure.code)
    }

    /** 교체된 임대와 새 검증 요청 이전의 응답은 현재 자격을 덮지 못한다. */
    private fun accept(claim: SubscriptionRefreshClaim, account: VerificationAccount, now: Instant): Boolean {
        val lease = claim.lease
        if (account.token != lease.token || account.claimed != lease.generation || account.until?.isAfter(now) != true) return false
        if (account.generation == lease.generation) return true
        refresh.defer(claim.subscription.key, now)
        work.release(claim.subscription.key.actor, lease, now, advance = false)
        return false
    }
}

/** 종료 직전 확인을 한 번 예약하고 이미 지난 경계에서는 짧은 무한 반복을 피한다. */
internal fun nextRefresh(now: Instant, items: List<VerifiedStoreItem>): Instant = items.filter { !it.scheduled }.mapNotNull { it.grace ?: it.end }
    .map { it.minusSeconds(60) }.filter { it > now }.minOrNull()?.let { minOf(it, now.plusSeconds(900)) } ?: now.plusSeconds(900)

/** 이미 검증된 구독 키만 조회하며 외부 통신과 DB 재시도를 분리한다. */
@Service
internal class MembershipRefreshWorker(
    private val repository: MembershipRefreshRepository,
    private val transactions: SubscriptionRefreshTransactions,
    private val vault: PurchaseEvidenceVault,
    private val apple: ApplePurchaseVerifier,
    private val google: GooglePurchaseVerifier,
) {
    private val logger = LoggerFactory.getLogger(javaClass)

    /** 한 후보의 장애가 다음 계정의 재검증을 막지 않는다. */
    fun verifyOnce(): Boolean {
        if (!vault.configured()) return false
        for (key in database(false) { repository.due() }) {
            try {
                val claim = database(RetryHint.CHECK_OPERATION) { transactions.claim(key) } ?: continue
                try {
                    val source = claim.subscription
                    val token = vault.open(key.id, "subscription", source.encrypted)
                    val verifier: StorePurchaseVerifier = if (source.scope.provider == "apple") apple else google
                    val observed = verifier.verifyKnown(source.scope, token)
                    database(RetryHint.CHECK_OPERATION) { transactions.apply(claim, observed) }
                } catch (failure: StoreVerificationFailure) {
                    database(RetryHint.CHECK_OPERATION) { transactions.failed(claim, failure) }
                } catch (_: ApiFailure) {
                    database(RetryHint.CHECK_OPERATION) { transactions.failed(claim, StoreVerificationFailure("DB_APPLY_RETRY")) }
                }
                return true
            } catch (failure: ApiFailure) {
                logger.warn("Membership refresh id={} code={}", key.id, failure.code)
            }
        }
        return false
    }
}

/** 주기 재검증은 명시적으로 활성화한 배포에서만 실행한다. */
@Service
@EnableScheduling
@ConditionalOnProperty(name = ["app.membership.refresh-scheduled"], havingValue = "true")
internal class MembershipRefreshSchedule(private val worker: MembershipRefreshWorker) {
    private val logger = LoggerFactory.getLogger(javaClass)

    /** 매 호출은 최대 한 구독의 짧은 조회와 원자적 반영만 수행한다. */
    @Scheduled(fixedDelay = 1000)
    fun refresh() {
        try {
            worker.verifyOnce()
        } catch (failure: ApiFailure) {
            logger.warn("Membership refresh poll code={}", failure.code)
        }
    }
}
