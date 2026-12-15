package com.kostolany.server.membership.application

import com.kostolany.server.account.application.AccountTransactions
import com.kostolany.server.membership.infrastructure.AppleHistoryRepository
import com.kostolany.server.membership.infrastructure.AppleHistoryScan
import com.kostolany.server.membership.infrastructure.ApplePurchaseVerifier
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
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.scheduling.annotation.EnableScheduling
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Duration
import java.time.Instant
import java.util.UUID

/** 통지는 사건 임대만, 본인 거래 이력은 공유 계정 임대도 사용한다. */
internal class AppleHistoryClaim(val scan: AppleHistoryScan, val token: UUID, val lease: VerificationLease?, val subscription: RefreshSubscription?)

/** 고정 구간과 페이지 checkpoint를 영속 처리보다 먼저 전진시키지 않는다. */
@Service
internal class AppleHistoryTransactions(
    private val accounts: AccountTransactions,
    private val purchases: PurchaseRepository,
    private val work: PurchaseWorkRepository,
    private val refresh: MembershipRefreshRepository,
    private val history: AppleHistoryRepository,
    private val ledger: VerifiedPurchaseRepository,
    private val verified: VerifiedSubscriptionLedger,
    private val vault: PurchaseEvidenceVault,
) {
    private val logger = LoggerFactory.getLogger(javaClass)

    /** 명시한 통지 시작점은 공급자 보존 범위 안에서만 최초 초기화한다. */
    @Transactional(rollbackFor = [Exception::class])
    fun seed(scope: StoreScope, start: Instant) {
        val now = purchases.now()
        require(scope.provider == "apple" && start < now)
        history.seedNotifications(scope, start, now)
    }

    /** 새 소유 구독을 발견하더라도 계정과 구독 잠금 순서를 생략하지 않는다. */
    @Transactional(rollbackFor = [Exception::class])
    fun seedSubscription(key: PurchaseWorkKey, scope: StoreScope) {
        if (!accounts.lockActor(key.actor)) return
        work.account(key.actor) ?: return
        val source = refresh.lock(key) ?: return
        if (source.scope == scope) history.seedTransaction(source, purchases.now())
    }

    /** 임대 확보와 재시작 구간 확정은 외부 HTTP 전에 커밋한다. */
    @Transactional(rollbackFor = [Exception::class])
    fun claim(id: UUID): AppleHistoryClaim? {
        val hint = history.scan(id, false) ?: return null
        val account = hint.actor?.let { lockAccount(it) ?: return null }
        val subscription = hint.actor?.let { refresh.lock(PurchaseWorkKey(it, checkNotNull(hint.subscription))) ?: return null }
        val scan = history.scan(id, true) ?: return null
        val now = purchases.now()
        if (scan.actor != hint.actor || scan.subscription != hint.subscription || scan.due?.isAfter(now) != false || scan.until?.isAfter(now) == true || account?.until?.isAfter(now) == true) return null
        if (scan.version >= MAX_MEMBERSHIP_VERSION || account?.version == MAX_MEMBERSHIP_VERSION || subscription?.version == MAX_MEMBERSHIP_VERSION) {
            history.failed(scan, "VERSION_EXHAUSTED", null, now)
            logger.warn("Apple history id={} code=VERSION_EXHAUSTED", id)
            return null
        }
        val lease = scan.actor?.let { work.claim(PurchaseWorkKey(it, id), checkNotNull(account), now) }
        val token = lease?.token ?: UUID.randomUUID()
        val start = if (scan.kind == "notifications") scan.start ?: scan.completed else null
        val end = if (scan.kind == "notifications") scan.end ?: now else null
        history.claim(scan, token, lease?.until ?: now.plusSeconds(60), start, end, now)
        val unresolved = scan.firstFailed ?: scan.until.takeIf { scan.token != null }
        if (scan.attempts >= 9 || (unresolved != null && Duration.between(unresolved, now) >= Duration.ofHours(1))) {
            logger.warn("Apple history id={} attempts={} code=HISTORY_UNRESOLVED", id, scan.attempts.toLong() + 1)
        }
        return AppleHistoryClaim(checkNotNull(history.scan(id, false)), token, lease, subscription)
    }

    /** 외부 통지를 개별 접수하기 전 현재 사건 임대가 여전히 유효한지 확인한다. */
    @Transactional(readOnly = true)
    fun active(claim: AppleHistoryClaim): Boolean {
        val scan = history.scan(claim.scan.id, false) ?: return false
        return scan.token == claim.token && scan.version == claim.scan.version && scan.until?.isAfter(purchases.now()) == true
    }

    /** 모든 통지의 접수 커밋을 확인한 뒤 페이지를 진행한다. */
    @Transactional(rollbackFor = [Exception::class])
    fun notifications(claim: AppleHistoryClaim, page: AppleNotificationPage) {
        val scan = history.scan(claim.scan.id, true) ?: return
        val now = purchases.now()
        if (!accept(claim, scan, null, now)) return
        val cursor = page.cursor?.takeIf { page.more }?.let { vault.seal(scan.id, "apple-history", it) }
        history.complete(scan, cursor, page.more, now)
    }

    /** 과거 거래는 최초 확인 원본만 보충하고 현재 항목·효력·구독 소유는 변경하지 않는다. */
    @Transactional(rollbackFor = [Exception::class])
    fun transactions(claim: AppleHistoryClaim, page: AppleTransactionPage) {
        val actor = checkNotNull(claim.scan.actor)
        val account = lockAccount(actor) ?: return
        val source = refresh.lock(PurchaseWorkKey(actor, checkNotNull(claim.scan.subscription))) ?: return
        val scan = history.scan(claim.scan.id, true) ?: return
        val now = purchases.now()
        if (!accept(claim, scan, account, now)) return
        if (source.scope != scan.scope) throw StoreVerificationFailure("PURCHASE_PRODUCT_MISMATCH", true)
        val providerKey = vault.open(source.key.id, "subscription", source.encrypted)
        for (entry in page.transactions) {
            if (entry.key != providerKey || (entry.buyer != null && entry.buyer != account.apple.toString())) throw StoreVerificationFailure("PURCHASE_ACCOUNT_MISMATCH", true)
        }
        for ((entry, mapped) in page.transactions.zip(verified.mapHistory(source.scope, page.transactions.map { it.item }))) {
            ledger.record(source.scope, actor, source.key.id, mapped.second, mapped.first, null, vault.digest(source.scope, "order", checkNotNull(entry.item.order)), now, refreshExisting = false)
        }
        history.complete(scan, vault.seal(scan.id, "apple-history", page.cursor), page.more, now)
        refresh.reserve(source.key, now)
        work.release(actor, checkNotNull(claim.lease), now, advance = false)
    }

    /** 장애와 장기 미확정을 기록하며 원래 페이지와 확인된 앞부분을 보존한다. */
    @Transactional(rollbackFor = [Exception::class])
    fun failed(claim: AppleHistoryClaim, failure: StoreVerificationFailure) {
        val actor = claim.scan.actor
        val account = actor?.let { lockAccount(it) ?: return }
        actor?.let { refresh.lock(PurchaseWorkKey(it, checkNotNull(claim.scan.subscription))) ?: return }
        val scan = history.scan(claim.scan.id, true) ?: return
        val now = purchases.now()
        if (!accept(claim, scan, account, now)) return
        val attempts = scan.attempts
        val stop = failure.definitive || failure.code == "HISTORY_WINDOW_UNAVAILABLE"
        history.failed(scan, failure.code, if (stop) null else retryTime(attempts, now, failure.retryAt), now, failure.code == "HISTORY_CURSOR_INVALID")
        if (actor != null) work.release(actor, checkNotNull(claim.lease), now, advance = false)
        if (stop || attempts >= 10 || Duration.between(scan.firstFailed ?: now, now) >= Duration.ofHours(1)) logger.warn("Apple history id={} attempts={} code={}", scan.id, attempts, failure.code)
    }

    /** 계정 세대가 바뀌면 같은 페이지를 다시 읽어 최신 작업 뒤에서만 보충한다. */
    private fun accept(claim: AppleHistoryClaim, scan: AppleHistoryScan, account: VerificationAccount?, now: Instant): Boolean {
        if (scan.token != claim.token || scan.version != claim.scan.version || scan.until?.isAfter(now) != true) return false
        val lease = claim.lease ?: return account == null
        if (account?.token != lease.token || account.claimed != lease.generation || account.until?.isAfter(now) != true) return false
        if (account.generation == lease.generation) return true
        history.failed(scan, "WORK_GENERATION_CHANGED", now, now)
        work.release(checkNotNull(scan.actor), lease, now, advance = false)
        return false
    }

    /** 모든 멤버십 작업과 동일한 계정 선행 잠금을 사용한다. */
    private fun lockAccount(actor: UUID): VerificationAccount? = if (accounts.lockActor(actor)) work.account(actor) else null
}

/** 통지 이력과 본인 거래 이력은 검증된 공급자 페이지를 기존 원본에 합류시킨다. */
@Service
internal class AppleHistoryWorker(
    private val history: AppleHistoryRepository,
    private val transactions: AppleHistoryTransactions,
    private val apple: ApplePurchaseVerifier,
    private val ingest: ProviderEventIngest,
    private val settings: MembershipStoreProperties,
    private val vault: PurchaseEvidenceVault,
) {
    private val logger = LoggerFactory.getLogger(javaClass)

    /** 명시적인 운영 시작 구간이 있을 때만 초기 원본을 준비한다. */
    fun initialize(start: Instant) {
        if (!vault.configured()) return
        val scope = settings.scopeFor("apple")
        database(RetryHint.CHECK_OPERATION) { transactions.seed(scope, start) }
        for (key in database(false) { history.missingSubscriptions(scope) }) {
            try {
                database(RetryHint.CHECK_OPERATION) { transactions.seedSubscription(key, scope) }
            } catch (failure: ApiFailure) {
                logger.warn("Apple history seed id={} code={}", key.id, failure.code)
            }
        }
    }

    /** 페이지의 검증이나 커밋 실패가 다음 독립 후보 처리를 막지 않는다. */
    fun verifyOnce(): Boolean {
        if (!vault.configured()) return false
        for (id in database(false) { history.due(settings.scopeFor("apple")) }) {
            try {
                val claim = database(RetryHint.CHECK_OPERATION) { transactions.claim(id) } ?: continue
                process(claim)
                return true
            } catch (failure: ApiFailure) {
                logger.warn("Apple history id={} code={}", id, failure.code)
            }
        }
        return false
    }

    /** DB 거래 밖에서 페이지를 읽고 접수 완료 후 진행 위치를 확정한다. */
    private fun process(claim: AppleHistoryClaim) {
        try {
            val scan = claim.scan
            val cursor = scan.cursor?.let { vault.open(scan.id, "apple-history", it) }
            if (scan.kind == "notifications") {
                val page = apple.notificationHistory(scan.scope, checkNotNull(scan.start), checkNotNull(scan.end), cursor)
                for (signal in page.signals) {
                    if (!database(false) { transactions.active(claim) }) return
                    ingest.accept(signal)
                }
                database(RetryHint.CHECK_OPERATION) { transactions.notifications(claim, page) }
            } else {
                val source = checkNotNull(claim.subscription)
                val key = vault.open(source.key.id, "subscription", source.encrypted)
                val page = apple.transactionHistory(scan.scope, key, cursor)
                database(RetryHint.CHECK_OPERATION) { transactions.transactions(claim, page) }
            }
        } catch (failure: StoreVerificationFailure) {
            database(RetryHint.CHECK_OPERATION) { transactions.failed(claim, failure) }
        } catch (_: ApiFailure) {
            database(RetryHint.CHECK_OPERATION) { transactions.failed(claim, StoreVerificationFailure("HISTORY_APPLY_RETRY")) }
        }
    }
}

/** 실제 이력 복구는 명시적인 활성화와 최초 시작 시각을 모두 요구한다. */
@Service
@EnableScheduling
@ConditionalOnProperty(name = ["app.membership.history-scheduled"], havingValue = "true")
internal class AppleHistorySchedule(private val worker: AppleHistoryWorker, @param:Value("\${app.membership.history-start}") private val start: Instant) {
    private val logger = LoggerFactory.getLogger(javaClass)

    /** 재시작은 원래 고정 구간과 암호화된 페이지 진행을 재사용한다. */
    @Scheduled(fixedDelay = 1000)
    fun recover() {
        try {
            worker.initialize(start)
            worker.verifyOnce()
        } catch (failure: ApiFailure) {
            logger.warn("Apple history poll code={}", failure.code)
        }
    }
}
