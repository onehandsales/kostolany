package com.kostolany.server.membership.application

import java.math.BigDecimal
import java.time.Instant

internal const val STORE_HTTP_BUDGET_SECONDS = 10L
internal const val STORE_LOOKUP_UNAVAILABLE = "PROVIDER_LOOKUP_UNAVAILABLE"

/** 증거 전문은 외부 검증과 암호화 저장에만 사용한다. */
internal class StoreEvidence(val provider: String, val value: String)

/** 제출 거래와 알고 있는 구독의 검색 키를 분리해 검증과 중복 제거에 사용한다. */
internal data class ReconciliationIdentity(val transaction: String, val subscription: String)

/** 배포가 허용한 공급자 앱과 환경은 구매 준비의 원래 선택과 일치해야 한다. */
internal data class StoreScope(val provider: String, val environment: String, val app: String)

/** 검증된 공급자 항목을 기존 상품 사전에 대응하는 불변 키로 표현한다. */
internal data class StorePlan(val product: String, val basePlan: String? = null, val offer: String? = null, val group: String? = null)

/** 구독 항목의 효력과 경제적 거래를 공급자 응답 근거만으로 전달한다. */
internal data class VerifiedStoreItem(
    val plan: StorePlan,
    val order: String?,
    val start: Instant?,
    val end: Instant?,
    val purchased: Instant? = null,
    val grace: Instant? = null,
    val revoked: Instant? = null,
    val autoRenew: Boolean? = null,
    val effective: Instant? = null,
    val amount: BigDecimal? = null,
    val currency: String? = null,
    val scheduled: Boolean = false,
)

/** 확인한 소유권과 구독 상태는 개인 원문을 앱 응답으로 반환하지 않는다. */
internal class VerifiedStorePurchase(
    val key: String,
    val buyer: String?,
    val predecessor: String?,
    val state: String,
    val providerState: String,
    val items: List<VerifiedStoreItem>,
    val submitted: VerifiedStoreItem? = null,
    val signedAt: Instant? = null,
    val ack: String = "notApplicable",
    val started: Instant? = null,
) {
    /** Google이 결제 대기를 취소한 토큰은 후속 결제 대기로 처리하지 않는다. */
    val pendingPurchaseCanceled: Boolean = providerState == "SUBSCRIPTION_STATE_PENDING_PURCHASE_CANCELED"
}

/** 공급자 실패의 확정성 및 안전한 재시도 시각만 업무 경계로 전달한다. */
internal class StoreVerificationFailure(val code: String, val definitive: Boolean = false, val retryAt: Instant? = null) : RuntimeException(code)

/** 증거 해석과 외부 상태 조회를 분리해 DB 작업에서 네트워크 호출을 피한다. */
internal interface StorePurchaseVerifier {
    val provider: String

    /** 구매 시도에 결속할 공급자 증거의 안정된 식별자를 확인한다. */
    fun identity(scope: StoreScope, evidence: StoreEvidence): String

    /** 서명된 거래의 식별자와 구독 계열을 안전하게 대조한다. */
    fun reconciliationIdentity(scope: StoreScope, evidence: StoreEvidence): ReconciliationIdentity = identity(scope, evidence).let { ReconciliationIdentity(it, it) }

    /** 저장된 구독의 키로 공급자의 최신 사실을 다시 확인한다. */
    fun verifyKnown(scope: StoreScope, key: String): VerifiedStorePurchase = verify(scope, StoreEvidence(scope.provider, key))

    /** 원래 앱과 환경에서 공급자가 확인한 최신 상태를 조회한다. */
    fun verify(scope: StoreScope, evidence: StoreEvidence): VerifiedStorePurchase
}

/** 구매 확정 이후에만 동일한 Google 토큰의 서비스 제공을 통지한다. */
internal interface StoreAcknowledgements {
    /** 현재 상태를 조회한 뒤 작업 권한이 아직 있는 경우에만 통지한다. */
    fun acknowledge(scope: StoreScope, key: String, plan: String, buyer: String, maySend: () -> Boolean)
}
