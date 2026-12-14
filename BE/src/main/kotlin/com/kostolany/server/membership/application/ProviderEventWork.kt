package com.kostolany.server.membership.application

import com.kostolany.server.account.application.AccountTransactions
import com.kostolany.server.membership.infrastructure.ApplePurchaseVerifier
import com.kostolany.server.membership.infrastructure.GooglePurchaseVerifier
import com.kostolany.server.membership.infrastructure.InboxEvent
import com.kostolany.server.membership.infrastructure.LedgerSubscription
import com.kostolany.server.membership.infrastructure.MAX_MEMBERSHIP_VERSION
import com.kostolany.server.membership.infrastructure.ProviderEventRepository
import com.kostolany.server.membership.infrastructure.PurchaseEvidenceVault
import com.kostolany.server.membership.infrastructure.PurchaseRepository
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
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Duration
import java.time.Instant
import java.util.UUID

/** 공급자 재조회가 사용할 사건 임대와 이미 확인된 계정의 임대를 묶는다. */
internal class ProviderEventClaim(val event: InboxEvent, val token: UUID, val lease: VerificationLease?)

/** 검증된 현재 구독과 앞서 확인한 구매자 결속을 같은 범위에서 대조한다. */
internal class ProviderObservation(val scope: StoreScope, val purchase: VerifiedStorePurchase, val noticeBuyer: String?)

/** 공유 계정 임대와 수신함을 사용해 관측의 순서와 거래 반영을 보호한다. */
@Service
internal class ProviderEventTransactions(
    private val accounts: AccountTransactions,
    private val purchases: PurchaseRepository,
    private val work: PurchaseWorkRepository,
    private val inbox: ProviderEventRepository,
    private val ledger: VerifiedPurchaseRepository,
    private val verifiedLedger: VerifiedSubscriptionLedger,
    private val vault: PurchaseEvidenceVault,
) {
    private val logger = LoggerFactory.getLogger(javaClass)

    /** 소유자를 아는 사건은 계정 임대를 함께 확보하며 모든 외부 조회 전에 커밋한다. */
    @Transactional(rollbackFor = [Exception::class])
    fun claim(id: UUID): ProviderEventClaim? {
        val actor = inbox.actor(id)
        val account = actor?.let { lockAccount(it) ?: return null }
        val event = inbox.lock(id, readCiphertext = true) ?: return null
        val now = purchases.now()
        if (event.actor != actor || event.state != "received" || event.due?.isAfter(now) != false || account?.until?.isAfter(now) == true) return null
        val lease = actor?.let { work.claim(PurchaseWorkKey(it, id), checkNotNull(account), now) }
        if (actor != null && account != null && account.version >= MAX_MEMBERSHIP_VERSION) {
            finish(event, "quarantined", null, null, "VERSION_EXHAUSTED", null, now)
            work.release(actor, checkNotNull(lease), now, advance = true)
            return null
        }
        val token = lease?.token ?: UUID.randomUUID()
        inbox.claim(id, token, lease?.until ?: now.plusSeconds(60), now)
        return ProviderEventClaim(event, token, lease)
    }

    /** 미결속 사건은 소유 후보만 발견하고 다음 계정 임대에서 현재 상태를 다시 읽는다. */
    @Transactional(rollbackFor = [Exception::class])
    fun discover(claim: ProviderEventClaim, observation: ProviderObservation) {
        val (existing, predecessor) = subscriptions(observation)
        val noticeBuyer = observation.noticeBuyer
        val buyer = observation.purchase.buyer
        if (noticeBuyer != null && buyer != null && noticeBuyer != buyer) throw StoreVerificationFailure("PURCHASE_ACCOUNT_MISMATCH", true)
        val verifiedBuyer = buyer ?: noticeBuyer.takeIf { observation.scope.provider == "apple" }
        val binding = verifiedBuyer?.let { inbox.owner(observation.scope.provider, it) }
        val observedOwners = listOfNotNull(existing?.actor, predecessor?.actor, binding).distinct()
        if (observedOwners.size > 1) throw StoreVerificationFailure("PURCHASE_ACCOUNT_MISMATCH", true)
        val actor = observedOwners.singleOrNull() ?: throw StoreVerificationFailure("EVENT_OWNER_UNRESOLVED")
        val account = lockAccount(actor) ?: throw StoreVerificationFailure("EVENT_OWNER_UNRESOLVED")
        val event = inbox.lock(claim.event.id) ?: return
        val now = purchases.now()
        if (!accept(claim, event, null, now)) return
        val (current, linked) = subscriptions(observation)
        requireOwner(actor, account, observation, current, linked)
        if (account.generation >= MAX_MEMBERSHIP_VERSION) {
            finish(event, "quarantined", observation.scope.environment, null, "VERSION_EXHAUSTED", null, now)
            return
        }
        work.requestVerification(actor, account.generation, now)
        inbox.bind(event.id, observation.scope, actor, account.generation + 1, now)
    }

    /** 현재 계정 임대에서만 기존 거래의 유일성과 구독 원본을 반영한다. */
    @Transactional(rollbackFor = [Exception::class])
    fun apply(claim: ProviderEventClaim, observation: ProviderObservation) {
        val actor = checkNotNull(claim.event.actor)
        val account = lockAccount(actor) ?: return
        val scope = observation.scope
        val purchase = observation.purchase
        val (unlocked, linked) = subscriptions(observation)
        ledger.lockOwned(actor, listOfNotNull(unlocked, linked).filter { it.actor == actor }.map { it.id })
        val event = inbox.lock(claim.event.id) ?: return
        val now = purchases.now()
        if (!accept(claim, event, account, now)) return
        val lease = checkNotNull(claim.lease)
        val (existing, predecessor) = subscriptions(observation)
        requireOwner(actor, account, observation, existing, predecessor)
        if (existing != null && scope.provider == "google" && ledger.wasReplaced(existing.id, actor)) {
            finish(event, "ignored", scope.environment, existing.id, null, null, now)
            work.release(actor, lease, now, advance = true)
            return
        }
        if (purchase.state == "pending") {
            finish(event, "received", scope.environment, null, "PROVIDER_PENDING", retryTime(event.attempts, now, null), now)
            work.release(actor, lease, now, advance = false)
            return
        }
        if (existing != null && existing.version >= MAX_MEMBERSHIP_VERSION) {
            finish(event, "quarantined", scope.environment, null, "VERSION_EXHAUSTED", null, now)
            work.release(actor, lease, now, advance = true)
            return
        }
        val mapped = verifiedLedger.mapItems(scope, purchase.items)
        val id = existing?.id ?: UUID.randomUUID()
        val key = vault.digest(scope, "subscription", purchase.key)
        val changed = verifiedLedger.persist(actor, scope, id, key, existing, predecessor?.id, purchase, mapped, now)
        val effective = mapped.filter { (item, _) ->
            !item.scheduled && item.order != null &&
                item.start?.isAfter(now) != true && (item.grace ?: item.end)?.isAfter(now) == true && item.revoked?.isAfter(now) != false
        }.takeIf { purchase.state in setOf("active", "grace") }.orEmpty()
        if (scope.provider == "google" && purchase.ack == "pending" && effective.isNotEmpty()) ledger.scheduleAck(id, actor, purchase.started, now)
        val retired = predecessor != null && effective.any { (item, _) ->
            item.order?.let { ledger.transaction(scope, it)?.subscription } == id
        } && ledger.retirePredecessor(predecessor.id, actor, now)
        finish(event, "applied", scope.environment, id, null, null, now)
        work.release(actor, lease, now, advance = true, changed = changed || retired, observed = true)
    }

    /** 공급자 범위 격리와 재시도 가능 여부를 현재 사건 임대에서만 기록한다. */
    @Transactional(rollbackFor = [Exception::class])
    fun finishWithoutPurchase(
        claim: ProviderEventClaim,
        scope: StoreScope?,
        key: String?,
        failure: StoreVerificationFailure?,
        knownLookupScope: StoreScope? = null,
        ignoredCode: String = "EVENT_ENVIRONMENT_EXCLUDED",
    ) {
        val actor = claim.event.actor
        val account = actor?.let { lockAccount(it) ?: return }
        val ended = if (knownLookupScope?.provider == "google" && actor != null && key != null && failure?.code == STORE_LOOKUP_UNAVAILABLE) {
            ledger.subscription(knownLookupScope, vault.digest(knownLookupScope, "subscription", key))?.takeIf { it.actor == actor }
        } else {
            null
        }
        if (ended != null) ledger.lockOwned(checkNotNull(actor), listOf(ended.id))
        val event = inbox.lock(claim.event.id) ?: return
        val now = purchases.now()
        if (!accept(claim, event, account, now)) return
        if (ended != null) ledger.markLookupUnavailable(ended.id, checkNotNull(actor), now)
        val state = when {
            failure == null -> "ignored"
            failure.definitive || failure.code == STORE_LOOKUP_UNAVAILABLE -> "quarantined"
            else -> "received"
        }
        val next = if (state == "received") retryTime(event.attempts, now, failure?.retryAt) else null
        finish(event, state, scope?.environment, null, failure?.code ?: ignoredCode, next, now)
        if (actor != null) work.release(actor, checkNotNull(claim.lease), now, advance = next == null)
    }

    /** 계정 또는 사건 임대가 교체되면 오래된 결과를 폐기하고 최신 세대에서 다시 읽는다. */
    private fun accept(claim: ProviderEventClaim, event: InboxEvent, account: VerificationAccount?, now: Instant): Boolean {
        if (event.state != "received" || event.token != claim.token || event.until?.isAfter(now) != true || event.actor != claim.event.actor) return false
        val lease = claim.lease ?: return account == null
        if (event.generation != claim.event.generation || account?.token != lease.token ||
            account.claimed != lease.generation || account.until?.isAfter(now) != true
        ) {
            return false
        }
        if (account.generation == lease.generation) return true
        inbox.finish(event, "received", null, null, null, now, now)
        work.release(checkNotNull(event.actor), lease, now, advance = false)
        return false
    }

    /** 실제 구독 키와 검증된 교체 키를 같은 앱·환경에서 확인한다. */
    private fun subscriptions(observation: ProviderObservation): Pair<LedgerSubscription?, LedgerSubscription?> {
        val scope = observation.scope
        val current = ledger.subscription(scope, vault.digest(scope, "subscription", observation.purchase.key))
        val predecessor = observation.purchase.predecessor?.let { ledger.subscription(scope, vault.digest(scope, "subscription", it)) }
        return current to predecessor
    }

    /** 서명 통지의 구매자와 현재 상태가 모순되면 원래 계정과 혜택을 유지한다. */
    private fun requireOwner(actor: UUID, account: VerificationAccount, observation: ProviderObservation, existing: LedgerSubscription?, predecessor: LedgerSubscription?) {
        val purchase = observation.purchase
        val noticeBuyer = observation.noticeBuyer
        val apple = observation.scope.provider == "apple"
        val expectedBuyer = if (apple) account.apple.toString() else account.google
        if (noticeBuyer != null && (noticeBuyer != expectedBuyer || (purchase.buyer != null && noticeBuyer != purchase.buyer))) {
            throw StoreVerificationFailure("PURCHASE_ACCOUNT_MISMATCH", true)
        }
        verifiedLedger.requireOwner(actor, account, observation.scope, purchase, existing, predecessor, noticeBuyer.takeIf { apple })
    }

    /** 원문 없는 경보로 장기 미확정과 조사가 필요한 사건을 식별한다. */
    private fun finish(event: InboxEvent, state: String, environment: String?, id: UUID?, error: String?, due: Instant?, now: Instant) {
        inbox.finish(event, state, environment, id, error, due, now)
        if (state == "quarantined" || (due != null && (event.attempts >= 10 || Duration.between(event.createdAt, now) >= Duration.ofHours(1)))) {
            logger.warn("Provider event id={} attempts={} code={}", event.id, event.attempts, error)
        }
    }

    /** 모든 계정 작업과 동일하게 AppUser 다음 멤버십 계정을 잠근다. */
    private fun lockAccount(actor: UUID): VerificationAccount? = if (accounts.lockActor(actor)) work.account(actor) else null
}

/** 수신 후 재조회와 DB 반영을 거래 밖에서 연결하며 실패 후보에 갇히지 않는다. */
@Service
internal class MembershipProviderEventWorker(
    private val inbox: ProviderEventRepository,
    private val transactions: ProviderEventTransactions,
    private val settings: MembershipStoreProperties,
    private val apple: ApplePurchaseVerifier,
    private val google: GooglePurchaseVerifier,
    private val vault: PurchaseEvidenceVault,
) {
    private val logger = LoggerFactory.getLogger(javaClass)

    /** 현재 처리 가능한 후보 하나의 공급자 상태를 확인한다. */
    fun verifyOnce(): Boolean {
        if (!vault.configured()) return false
        for (id in database(false) { inbox.due() }) {
            try {
                val claim = database(RetryHint.CHECK_OPERATION) { transactions.claim(id) } ?: continue
                process(claim)
                return true
            } catch (failure: ApiFailure) {
                logger.warn("Provider event id={} code={}", id, failure.code)
            }
        }
        return false
    }

    /** 복호화한 키와 배포 앱 범위만 재조회에 사용하고 오류 원문을 저장하지 않는다. */
    private fun process(claim: ProviderEventClaim) {
        val event = claim.event
        var scope: StoreScope? = null
        var knownLookupScope: StoreScope? = null
        var key: String? = null
        try {
            val fields = vault.open(event.id, "provider-event", checkNotNull(event.ciphertext)).split('\u0000', limit = 3)
            if (fields.size != 3 || fields[0].isEmpty()) throw StoreVerificationFailure("EVENT_PROOF_INVALID", true)
            key = fields[0]
            val configured = settings.scopeFor(event.provider)
            if (configured.app != event.app || (event.provider == "apple" && configured.environment != event.environment)) {
                throw StoreVerificationFailure("PROVIDER_NOT_CONFIGURED")
            }
            knownLookupScope = configured.takeIf { event.provider == "google" && event.actor != null }
            scope = configured.takeIf { event.provider == "apple" }
            val (verifiedScope, result) = if (event.provider == "google") {
                google.verifyNotification(configured.app, key)
            } else {
                configured to apple.verifyKnown(configured, key)
            }
            scope = verifiedScope
            if (verifiedScope != configured) {
                database(RetryHint.CHECK_OPERATION) { transactions.finishWithoutPurchase(claim, verifiedScope, null, null) }
                return
            }
            val observation = if (result.pendingPurchaseCanceled) {
                val linked = result.predecessor
                if (linked == null) {
                    database(RetryHint.CHECK_OPERATION) {
                        transactions.finishWithoutPurchase(claim, verifiedScope, null, null, ignoredCode = "PROVIDER_PENDING_CANCELED")
                    }
                    return
                }
                key = linked
                val (linkedScope, current) = google.verifyNotification(verifiedScope.app, linked)
                if (linkedScope != verifiedScope || current.pendingPurchaseCanceled) {
                    throw StoreVerificationFailure("PROVIDER_RESPONSE_INVALID")
                }
                ProviderObservation(verifiedScope, current, result.buyer)
            } else {
                ProviderObservation(verifiedScope, result, fields[1].ifEmpty { null })
            }
            database(RetryHint.CHECK_OPERATION) {
                if (event.actor == null) transactions.discover(claim, observation) else transactions.apply(claim, observation)
            }
        } catch (failure: StoreVerificationFailure) {
            database(RetryHint.CHECK_OPERATION) { transactions.finishWithoutPurchase(claim, scope, key, failure, knownLookupScope) }
        } catch (_: ApiFailure) {
            database(RetryHint.CHECK_OPERATION) { transactions.finishWithoutPurchase(claim, scope, key, StoreVerificationFailure("DB_APPLY_RETRY")) }
        }
    }
}

/** 기존 공급자 검증 예약 설정으로 수신함을 재처리한다. */
@Service
@ConditionalOnProperty(name = ["app.membership.verification-scheduled"], matchIfMissing = true)
internal class ProviderEventSchedule(private val worker: MembershipProviderEventWorker) {
    private val logger = LoggerFactory.getLogger(javaClass)

    /** 짧은 주기로 due 후보를 처리하되 DB 장애를 안전한 코드로 남긴다. */
    @Scheduled(fixedDelay = 1000)
    fun verify() {
        try {
            worker.verifyOnce()
        } catch (failure: ApiFailure) {
            logger.warn("Provider event poll code={}", failure.code)
        }
    }
}
