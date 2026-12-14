package com.kostolany.server.membership.application

import com.fasterxml.jackson.databind.ObjectMapper
import com.kostolany.server.account.application.AccountAccess
import com.kostolany.server.membership.infrastructure.PublicMembershipRepository
import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.shared.application.AccountMinuteQuota
import com.kostolany.server.shared.application.database
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Isolation
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import java.security.MessageDigest
import java.time.Clock
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.UUID

/** 각 상품 혜택이 현재 연결되는 기능인지 설명 항목인지 전달한다. */
data class BenefitDescription(val code: String, val mode: String)

/** 가격 없이 정확한 판매 매핑과 현재 계정의 선택 가능성을 전달한다. */
data class Offer(val id: UUID, val mappingVersion: Long, val tier: String, val period: String, val store: StoreMapping, val selection: String, val benefits: List<BenefitDescription>)

/** 선택 상태와 독립적인 매핑 지문 및 현재 상품 목록이다. */
data class MembershipOffers(val offerVersion: String, val offers: List<Offer>)

/** 검증된 현재 등급으로 즉시 사용할 수 있는 기능만 전달한다. */
data class Capabilities(val audio: Boolean, val offline: Boolean, val customIcon: Boolean, val friendLinkForOthers: Boolean)

/** 현재 대표 상품과 최초 검증 거래의 불변 결과 신원을 전달한다. */
data class ConfirmedPlan(val tier: String, val period: String, val subscriptionId: UUID, val confirmationId: UUID, val requestId: UUID, val confirmedAt: Instant)

/** 본인 계정의 조회 시각과 검증된 현재 자격 및 예약 계획을 보여 준다. */
data class Membership(
    val userId: UUID,
    val entitlementVersion: Long,
    val asOf: Instant,
    val verifiedAt: Instant?,
    val validUntil: Instant?,
    val tier: String,
    val currentPlan: ConfirmedPlan?,
    val capabilities: Capabilities,
    val activeProviders: List<String>,
    val hasMultipleActiveSubscriptions: Boolean,
    val scheduledChange: ScheduledChange?,
    val refreshStatus: String,
)

/** 한 계정의 갱신 상태와 동일한 시각에 판정한 자격 근거다. */
internal data class MembershipFacts(val account: MembershipAccountState?, val terms: List<MembershipTerm>, val active: List<MembershipTerm>)

/** 상품과 현재 혜택을 멤버십 원본의 하나의 읽기 스냅샷에서 조합한다. */
@Service
class MembershipReads(
    private val accounts: AccountAccess,
    private val repository: PublicMembershipRepository,
    private val settings: MembershipStoreProperties,
    private val clock: Clock,
    private val mapper: ObjectMapper,
) {
    private val quota = AccountMinuteQuota(clock, 120, "잠시 후 멤버십을 다시 조회해 주세요.")

    /** 배포의 상품 매핑과 본인의 자격으로만 선택 가능성을 계산한다. */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    fun offers(subject: UUID, platform: String): MembershipOffers {
        val actor = actor(subject)
        val instant = asOf()
        val provider = if (platform == "ios") "apple" else "google"
        val appIdentifier = settings.checked().appIdentifier(provider)
        val mappings = appIdentifier?.let { repository.offers(provider, it) }.orEmpty()
        val facts = if (mappings.isEmpty()) null else facts(actor, instant)
        val offers = mappings.map { mapping ->
            val state = checkNotNull(facts)
            validate(mapping)
            Offer(mapping.id, mapping.mappingVersion, mapping.tier, mapping.period, mapping.store, selection(state, mapping), benefits(mapping.tier))
        }
        val canonical = mapper.writeValueAsBytes(listOf(platform, settings.environment, appIdentifier, mappings))
        val version = MessageDigest.getInstance("SHA-256").digest(canonical).joinToString("") { "%02x".format(it) }
        return bounded(MembershipOffers(version, offers))
    }

    /** 호출자와 같은 읽기 거래에서 정해진 시각의 듣기 혜택만 확인한다. */
    @Transactional(readOnly = true, propagation = Propagation.MANDATORY)
    fun requireAudioBenefit(actor: UUID, asOf: Instant, lock: Boolean = false): Instant {
        if (lock) repository.lockAudioAccount(actor)
        return audioBenefit(actor, asOf)
            ?: throw ApiFailure(HttpStatus.FORBIDDEN, "MEMBERSHIP_REQUIRED", "글을 들으려면 멤버십이 필요해요.")
    }

    /** 공유 작업은 자격을 잃은 신청자를 건너뛰고 다른 신청자의 자격을 확인할 수 있다. */
    @Transactional(readOnly = true, propagation = Propagation.MANDATORY)
    fun audioBenefitUntil(actor: UUID, asOf: Instant): Instant? = audioBenefit(actor, asOf)

    /** 각 스토어의 검증된 현재 구간 중 가장 늦게 끝나는 듣기 자격을 선택한다. */
    private fun audioBenefit(actor: UUID, asOf: Instant): Instant? = facts(actor, asOf).active.maxOfOrNull { it.period.end }

    /** 같은 읽기 스냅샷에서 현재 오프라인 혜택과 검증된 연속 기간의 끝을 반환한다. */
    @Transactional(readOnly = true, propagation = Propagation.MANDATORY)
    fun offlineEntitlement(actor: UUID, asOf: Instant): OfflineEntitlement {
        val facts = facts(actor, asOf)
        var end = facts.active.maxOfOrNull { it.period.end }
            ?: throw ApiFailure(HttpStatus.FORBIDDEN, "MEMBERSHIP_REQUIRED", "다운로드하려면 멤버십이 필요해요.")
        for (term in facts.terms.filter { it.verifiedAt <= asOf && it.confirmedAt <= asOf }.sortedBy { it.startsAt }) {
            if (term.startsAt > end) break
            end = maxOf(end, term.period.end)
        }
        return OfflineEntitlement(checkNotNull(facts.account).version, end)
    }

    /** 하나의 읽기 시점에서 현재 권한과 과거 확정 거래 및 검증된 예약을 조합한다. */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    fun current(subject: UUID): Membership {
        val actor = actor(subject)
        val instant = asOf()
        return bounded(snapshot(actor, instant, facts(actor, instant)))
    }

    /** 구매 준비와 GET에 같은 자격 투영과 시간 경계 규칙을 적용한다. */
    internal fun snapshot(actor: UUID, instant: Instant, facts: MembershipFacts): Membership {
        val scheduled = if (facts.account == null) emptyList() else repository.scheduled(actor, instant)
        val active = facts.active
        val plan = active.minWithOrNull(representative)
        val current = plan?.let { ConfirmedPlan(it.period.tier, it.billingPeriod, it.subscriptionId, it.confirmationId, it.requestId, it.confirmedAt) }
        val validUntil = if (plan == null) {
            null
        } else {
            sequenceOf(
                active.asSequence().map { it.period.end },
                facts.terms.asSequence().map { it.startsAt },
                scheduled.asSequence().mapNotNull { it.effectiveAt },
            ).flatten().filter { it > instant }.minOrNull()
        }
        val friend = current?.tier == "friend"
        return Membership(
            actor, facts.account?.version ?: 0L, instant,
            plan?.verifiedAt ?: facts.account?.verifiedAt?.takeIf { it <= instant }, validUntil,
            current?.tier ?: "free", current, Capabilities(hasAudioBenefit(facts), current != null, friend, friend),
            active.map { it.provider }.distinct().sorted(), active.map { it.subscriptionId }.distinct().size > 1,
            scheduled.firstOrNull(), refreshStatus(facts.account),
        )
    }

    /** 현재 검증 구간이 있는 경우에만 듣기 혜택을 인정한다. */
    private fun hasAudioBenefit(facts: MembershipFacts): Boolean = facts.active.isNotEmpty()

    /** Friend를 우선하고 유효 종료와 구독 및 거래 식별자로 대표값을 안정적으로 선택한다. */
    private val representative = compareByDescending<MembershipTerm> { it.period.tier == "friend" }
        .thenByDescending { it.period.end }.thenBy { it.subscriptionId.toString() }.thenBy { it.confirmationId.toString() }.thenBy { it.billingPeriod }

    /** 갱신 작업 상태는 여전히 효력이 있는 검증 기간과 별도로 표시한다. */
    private fun refreshStatus(account: MembershipAccountState?): String = when {
        account?.failed == true -> "error"
        account?.processing == true -> "processing"
        else -> "idle"
    }

    /** 읽기 거래 안에서 인증된 본인을 확인하고 두 조회의 공통 예산을 적용한다. */
    private fun actor(subject: UUID): UUID = accounts.require(subject).id.also(quota::acquire)

    /** 모든 판단에 적용할 UTC 밀리초 시각을 한 번만 얻는다. */
    private fun asOf(): Instant = clock.instant().truncatedTo(ChronoUnit.MILLIS)

    /** 기존 검증 기간을 재사용하고 미확정 조회를 확인된 무료 상태와 구분한다. */
    internal fun facts(actor: UUID, asOf: Instant): MembershipFacts {
        val account = repository.accountState(actor)
        val terms = repository.terms(setOf(actor), asOf)[actor].orEmpty()
        val active = terms.filter { it.activeAt(asOf) }
        if (active.isEmpty() && repository.unconfirmed(setOf(actor))) unavailable()
        return MembershipFacts(account, terms, active)
    }

    /** 확인된 개인 제한과 현재 판매 설정으로 선택 상태를 판정한다. */
    internal fun selection(facts: MembershipFacts, mapping: SaleMapping): String = when {
        facts.active.any { it.provider == mapping.store.provider && it.period.tier == mapping.tier && it.billingPeriod == mapping.period } -> "samePlan"
        mapping.tier == "member" && facts.active.any { it.period.tier == "friend" } -> "downgradeBlocked"
        facts.active.any { it.provider != mapping.store.provider } -> "managedElsewhere"
        facts.active.isNotEmpty() || facts.account?.processing == true -> "changeUnavailable"
        else -> "available"
    }

    /** 현재 화면에서 동작과 안내로 구분한 혜택을 계약의 코드 집합으로 제공한다. */
    private fun benefits(tier: String): List<BenefitDescription> {
        val member = listOf(
            BenefitDescription("reading", "executable"),
            BenefitDescription("authorSupport", "information"),
            BenefitDescription("earnings", "information"),
            BenefitDescription("audio", "executable"),
            BenefitDescription("offline", "executable"),
            BenefitDescription("mastodon", "information"),
            BenefitDescription("customDomain", "information"),
            BenefitDescription("publication", "information"),
        )
        return if (tier == "friend") member + listOf(BenefitDescription("friendLink", "executable"), BenefitDescription("customIcon", "executable")) else member
    }

    /** 검증 정보가 잘못된 매핑을 판매 가능하거나 빈 상품으로 바꾸지 않는다. */
    internal fun validate(mapping: SaleMapping) {
        val store = mapping.store
        if (listOfNotNull(store.productId, store.basePlanId, store.offerId, store.subscriptionGroupId).any { !it.isStoreIdentifier() }) unavailable()
    }

    /** 실제 JSON 전송 한도를 검사하고 목록을 잘라 성공시키지 않는다. */
    private fun <T> bounded(value: T): T {
        if (mapper.writeValueAsBytes(value).size > 2 * 1024 * 1024) {
            throw ApiFailure(HttpStatus.PAYLOAD_TOO_LARGE, "PAYLOAD_TOO_LARGE", "조회 응답의 허용 범위를 초과했어요.")
        }
        return value
    }
}

/** 읽기 거래의 획득과 종료를 포함한 DB 장애는 멤버십 계약의 오류를 사용한다. */
fun <T> membershipDatabase(action: () -> T): T = try {
    database(false, action)
} catch (failure: ApiFailure) {
    if (failure.code == "WRITE_RETRY_REQUIRED") unavailable(failure)
    throw failure
}
