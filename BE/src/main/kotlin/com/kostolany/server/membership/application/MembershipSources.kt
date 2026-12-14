package com.kostolany.server.membership.application

import java.time.Instant
import java.util.UUID

/** 검증된 현재 오프라인 자격 버전과 연속 구간의 배타적 종료 시각이다. */
data class OfflineEntitlement(val version: Long, val endsAt: Instant)

/** 검증 기간과 독립 이력의 공개 시작 근거를 보관한다. */
internal data class MembershipPeriod(val tier: String, val start: Instant?, val end: Instant, val historyFrom: Instant?)

/** DB가 확인한 현재 항목의 자격 구간과 과거 확정 거래 식별자를 묶는다. */
internal data class MembershipTerm(
    val period: MembershipPeriod,
    val startsAt: Instant,
    val subscriptionId: UUID,
    val provider: String,
    val billingPeriod: String,
    val confirmationId: UUID,
    val requestId: UUID,
    val confirmedAt: Instant,
    val verifiedAt: Instant,
) {
    /** 같은 시각 규칙을 공개 프로필과 개인 회원 상태 및 Friend 발급에 사용한다. */
    fun activeAt(asOf: Instant): Boolean = startsAt <= asOf && asOf < period.end
}

/** 계정 결속값을 제외하고 현재 혜택과 갱신 상태에 필요한 근거만 읽는다. */
internal data class MembershipAccountState(val version: Long, val verifiedAt: Instant?, val processing: Boolean, val failed: Boolean)

/** 공급자가 확인한 예약은 현재 자격과 분리된 읽기 결과로 전달한다. */
data class ScheduledChange(val subscriptionId: UUID, val tier: String, val period: String, val effectiveAt: Instant?)

/** 활성 판매 원본에 있는 상품 식별자만 앱에 공개한다. */
data class StoreMapping(val provider: String, val productId: String, val basePlanId: String?, val offerId: String?, val subscriptionGroupId: String?)

/** 구매 선택과 사전 버전이 참조하는 판매 매핑의 불변 필드다. */
internal data class SaleMapping(val id: UUID, val mappingVersion: Long, val tier: String, val period: String, val store: StoreMapping)
