package com.kostolany.server.membership.application

import com.fasterxml.jackson.databind.ObjectMapper
import com.kostolany.server.membership.infrastructure.LedgerOffer
import com.kostolany.server.membership.infrastructure.LedgerSubscription
import com.kostolany.server.membership.infrastructure.PurchaseEvidenceVault
import com.kostolany.server.membership.infrastructure.SubscriptionItemChange
import com.kostolany.server.membership.infrastructure.VerificationAccount
import com.kostolany.server.membership.infrastructure.VerifiedPurchaseRepository
import com.kostolany.server.membership.infrastructure.increment
import org.springframework.stereotype.Component
import java.security.MessageDigest
import java.time.Instant
import java.util.UUID

/** 구매 의도의 증거만 실제 청구의 최초 연결 원본이 될 수 있다. */
internal data class PurchaseOrigin(val id: UUID, val offer: UUID, val order: String?)

/** 구매와 복원이 같은 상품 매핑 및 거래 유일성과 자격 원본을 사용하게 한다. */
@Component
internal class VerifiedSubscriptionLedger(
    private val ledger: VerifiedPurchaseRepository,
    private val vault: PurchaseEvidenceVault,
    private val mapper: ObjectMapper,
) {
    /** 검증된 결속과 기존 구독 소유의 모순을 어느 명령에서도 허용하지 않는다. */
    fun requireOwner(actor: UUID, account: VerificationAccount, scope: StoreScope, observed: VerifiedStorePurchase, existing: LedgerSubscription?, predecessor: LedgerSubscription?, signedBuyer: String? = null) {
        val expected = if (scope.provider == "apple") account.apple.toString() else account.google
        if ((existing != null && existing.actor != actor) || (predecessor != null && predecessor.actor != actor) ||
            (observed.buyer != null && observed.buyer != expected) ||
            (observed.buyer == null && signedBuyer != expected && existing?.actor != actor && predecessor?.actor != actor)
        ) {
            throw StoreVerificationFailure("PURCHASE_ACCOUNT_MISMATCH", true)
        }
        if (existing?.signedAt != null && observed.signedAt?.isBefore(existing.signedAt) == true) throw StoreVerificationFailure("STALE_PROVIDER_OBSERVATION")
    }

    /** 활성 판매 여부와 무관하게 검증한 항목의 상품 의미를 기존 매핑으로 복원한다. */
    fun mapItems(scope: StoreScope, items: List<VerifiedStoreItem>, selected: LedgerOffer? = null): List<Pair<VerifiedStoreItem, LedgerOffer>> {
        val mappings = ledger.offers(scope, (items.map { it.plan.product } + listOfNotNull(selected?.plan?.product)).toSet())
        val mapped = items.map { it to mapping(it, selected, mappings) }.distinct()
        if (mapped.groupBy { (item, offer) -> offer.id to item.scheduled }.any { it.value.size > 1 }) throw StoreVerificationFailure("PROVIDER_RESPONSE_INVALID")
        if (mapped.any { (item, _) -> !item.scheduled && (item.end == null || item.order == null) }) throw StoreVerificationFailure("PROVIDER_RESPONSE_INVALID")
        return mapped
    }

    /** 과거 여러 주문의 상품은 한 번에 조회하되 현재 항목의 중복 제한과 구별한다. */
    fun mapHistory(scope: StoreScope, items: List<VerifiedStoreItem>): List<Pair<VerifiedStoreItem, LedgerOffer>> {
        if (items.isEmpty()) return emptyList()
        if (items.any { it.scheduled || it.order == null || it.end == null }) throw StoreVerificationFailure("PROVIDER_RESPONSE_INVALID")
        val mappings = ledger.offers(scope, items.map { it.plan.product }.toSet())
        return items.map { it to mapping(it, null, mappings) }
    }

    /** 현재 관측의 구독·거래·전체 항목을 한 거래에서 반영하고 변화 여부를 돌려준다. */
    fun persist(
        actor: UUID,
        scope: StoreScope,
        id: UUID,
        providerKey: ByteArray,
        existing: LedgerSubscription?,
        predecessor: UUID?,
        observed: VerifiedStorePurchase,
        mapped: List<Pair<VerifiedStoreItem, LedgerOffer>>,
        now: Instant,
        origin: PurchaseOrigin? = null,
    ): Boolean {
        val snapshot = digest(observed.state, mapped)
        if (existing == null) {
            val encrypted = vault.seal(id, "subscription", observed.key)
            if (!ledger.insertSubscription(id, actor, scope, providerKey, encrypted, predecessor, observed, snapshot, now)) {
                if (ledger.subscription(scope, providerKey)?.actor != actor) throw StoreVerificationFailure("PURCHASE_ACCOUNT_MISMATCH", true)
                throw StoreVerificationFailure("PROVIDER_UNAVAILABLE")
            }
        }
        val changed = existing == null || !MessageDigest.isEqual(existing.digest, snapshot)
        if (existing != null) {
            val refreshAt = if (observed.state in setOf("active", "grace", "unknown")) nextRefresh(now, observed.items) else null
            ledger.observeSubscription(id, actor, observed, snapshot, if (changed) increment(existing.version) else existing.version, now, refreshAt)
        }

        val proofs = mapped.mapNotNull { (item, offer) ->
            val order = item.order
            val proof = order?.let {
                val historical = predecessor?.let { ledger.transaction(scope, order) }
                if (historical != null && historical.subscription == predecessor) {
                    val oldOffer = ledger.offer(historical.offer)
                    if (historical.actor != actor || oldOffer?.plan != offer.plan || oldOffer.tier != offer.tier || oldOffer.period != offer.period || origin?.order == order) {
                        throw StoreVerificationFailure("PURCHASE_PRODUCT_MISMATCH", true)
                    }
                    return@mapNotNull null
                }
                val submittedOrder = origin?.order == order && offer.id == origin.offer
                ledger.record(scope, actor, id, offer, item, origin?.id?.takeIf { submittedOrder }, vault.digest(scope, "order", order), now)
            }
            SubscriptionItemChange(proof?.offer ?: offer.id, item, proof?.id)
        }
        if (changed) ledger.replaceItems(id, proofs)
        return changed
    }

    /** 같은 외부 상품의 매핑 버전 차이는 허용하되 모호한 예약 후보를 추정하지 않는다. */
    private fun mapping(item: VerifiedStoreItem, selected: LedgerOffer?, mappings: List<LedgerOffer>): LedgerOffer {
        val matches = if (item.scheduled && item.plan.basePlan == null && item.plan.group == null) {
            mappings.filter { it.plan.product == item.plan.product }.distinctBy { Triple(it.plan, it.tier, it.period) }
        } else {
            mappings.filter { it.plan == item.plan }.distinctBy { Triple(it.plan, it.tier, it.period) }
        }
        val resolved = matches.singleOrNull() ?: throw StoreVerificationFailure("PROVIDER_RESPONSE_INVALID")
        return if (resolved.plan == selected?.plan && resolved.tier == selected.tier && resolved.period == selected.period) selected else resolved
    }

    /** 효력·예약·증명 주문이 같은 응답은 자격 버전을 다시 바꾸지 않는다. */
    private fun digest(state: String, items: List<Pair<VerifiedStoreItem, LedgerOffer>>): ByteArray = MessageDigest.getInstance("SHA-256").digest(
        mapper.writeValueAsBytes(
            listOf(
                state,
                items.sortedWith(compareBy({ it.second.id }, { it.first.scheduled })).map { (item, offer) ->
                    listOf(
                        offer.plan.product, offer.plan.basePlan, offer.plan.offer, offer.plan.group, offer.tier, offer.period, item.scheduled, item.order,
                        item.start, item.end, item.grace, item.revoked, item.autoRenew, item.effective,
                    )
                },
            ),
        ),
    )
}
