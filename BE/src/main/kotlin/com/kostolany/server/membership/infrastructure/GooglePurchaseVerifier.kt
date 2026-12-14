package com.kostolany.server.membership.infrastructure

import com.fasterxml.jackson.databind.JsonNode
import com.kostolany.server.membership.application.STORE_LOOKUP_UNAVAILABLE
import com.kostolany.server.membership.application.StoreAcknowledgements
import com.kostolany.server.membership.application.StoreEvidence
import com.kostolany.server.membership.application.StorePlan
import com.kostolany.server.membership.application.StorePurchaseVerifier
import com.kostolany.server.membership.application.StoreScope
import com.kostolany.server.membership.application.StoreVerificationFailure
import com.kostolany.server.membership.application.VerifiedStoreItem
import com.kostolany.server.membership.application.VerifiedStorePurchase
import com.nimbusds.jose.JWSAlgorithm
import com.nimbusds.jose.JWSHeader
import com.nimbusds.jose.crypto.RSASSASigner
import com.nimbusds.jwt.JWTClaimsSet
import com.nimbusds.jwt.SignedJWT
import org.springframework.core.env.Environment
import org.springframework.stereotype.Component
import java.time.Clock
import java.time.Instant
import java.util.Date

/** Google subscriptionsv2 응답의 현재 구독과 실제 확인된 주문을 변환한다. */
@Component
internal class GooglePurchaseVerifier(private val config: VerificationProperties, private val http: StoreProviderHttp, private val clock: Clock, private val environment: Environment) :
    StorePurchaseVerifier,
    StoreAcknowledgements {
    override val provider = "google"
    private var authorization: GoogleAccess? = null

    /** 불투명한 토큰의 원문을 바꾸지 않고 의도의 확인 대기 식별자로 사용한다. */
    override fun identity(scope: StoreScope, evidence: StoreEvidence): String = evidence.value

    /** 고정 앱의 공급자 조회에서 본 환경·구매자·토큰 연결을 사용한다. */
    override fun verify(scope: StoreScope, evidence: StoreEvidence): VerifiedStorePurchase = decode(scope, evidence.value, read(scope, evidence.value))

    /** RTDN의 환경은 동일한 인증 조회의 testPurchase에서만 결정한다. */
    fun verifyNotification(app: String, key: String): Pair<StoreScope, VerifiedStorePurchase> {
        val response = read(StoreScope(provider, "production", app), key)
        val test = response.get("testPurchase")
        if (test != null && !test.isObject) malformed()
        val scope = StoreScope(provider, if (test == null) "production" else "sandbox", app)
        return scope to decode(scope, key, response)
    }

    /** 확정된 토큰의 현재 acknowledge 상태와 상품을 검사한 뒤에만 단일 호출한다. */
    override fun acknowledge(scope: StoreScope, key: String, plan: String, buyer: String, maySend: () -> Boolean) {
        val purchase = decode(scope, key, read(scope, key))
        if (purchase.buyer != null && purchase.buyer != buyer) throw StoreVerificationFailure("ACK_ACCOUNT_MISMATCH")
        if (purchase.ack == "acknowledged") return
        if (purchase.state !in setOf("active", "grace") || purchase.items.none { !it.scheduled && it.plan.product == plan && it.order != null && (it.grace ?: it.end)?.isAfter(clock.instant()) == true }) {
            throw StoreVerificationFailure("ACK_NOT_CURRENT")
        }
        val access = bearer()
        if (!maySend()) throw StoreVerificationFailure("ACK_LEASE_LOST")
        providerCall { http.json(origin(), "/androidpublisher/v3/applications/${storeSegment(scope.app)}/purchases/subscriptions/${storeSegment(plan)}/tokens/${storeSegment(key)}:acknowledge", access, write = true) }
    }

    /** Android Publisher API가 해당 package에서 확인한 구독만 가져온다. */
    private fun read(scope: StoreScope, key: String): JsonNode = providerCall {
        val access = bearer()
        try {
            http.json(origin(), "/androidpublisher/v3/applications/${storeSegment(scope.app)}/purchases/subscriptionsv2/tokens/${storeSegment(key)}", access)
        } catch (failure: StoreHttpFailure) {
            if (failure.status == 410 && failure.reasons.any { it == "purchaseTokenNoLongerValid" || it == "subscriptionNoLongerAvailable" }) {
                throw StoreVerificationFailure(STORE_LOOKUP_UNAVAILABLE)
            }
            throw failure
        }
    }

    /** 외부 응답의 판정과 nullable 필드를 상품 및 작업 계약에 맞게 제한한다. */
    private fun decode(scope: StoreScope, key: String, response: JsonNode): VerifiedStorePurchase {
        if (response.path("kind").textValue() != "androidpublisher#subscriptionPurchaseV2") malformed()
        val test = response.get("testPurchase")
        if (test != null && !test.isObject) malformed()
        if ((test != null) != (scope.environment == "sandbox")) throw StoreVerificationFailure("PURCHASE_PRODUCT_MISMATCH", true)
        val providerState = storeIdentifier(response.path("subscriptionState").textValue(), 64)
        val state = when (providerState) {
            "SUBSCRIPTION_STATE_ACTIVE", "SUBSCRIPTION_STATE_CANCELED" -> "active"
            "SUBSCRIPTION_STATE_IN_GRACE_PERIOD" -> "grace"
            "SUBSCRIPTION_STATE_PAUSED", "SUBSCRIPTION_STATE_ON_HOLD" -> "inactive"
            "SUBSCRIPTION_STATE_EXPIRED" -> "expired"
            "SUBSCRIPTION_STATE_PENDING", "SUBSCRIPTION_STATE_PENDING_PURCHASE_CANCELED" -> "pending"
            else -> malformed()
        }
        val ack = when (response.path("acknowledgementState").textValue()) {
            "ACKNOWLEDGEMENT_STATE_PENDING" -> "pending"
            "ACKNOWLEDGEMENT_STATE_ACKNOWLEDGED" -> "acknowledged"
            else -> malformed()
        }
        val start = timestamp(response, "startTime")
        val lines = response.path("lineItems")
        if (!lines.isArray || lines.isEmpty || lines.size() > 64) malformed()
        val rawItems = lines.map { line -> lineItem(line, start, state, providerState == "SUBSCRIPTION_STATE_CANCELED") }
        val deferred = lines.zip(rawItems).mapNotNull { (line, item) ->
            line.get("deferredItemReplacement")?.let { storeIdentifier(it.path("productId").textValue()) to item.end }
        }.distinct().groupBy({ it.first }, { it.second })
        val items = rawItems.map { item ->
            if (item.scheduled) item.copy(effective = deferred[item.plan.product]?.singleOrNull()) else item
        } + deferred.filterKeys { product -> rawItems.none { it.scheduled && it.plan.product == product } }.map { (product, dates) ->
            VerifiedStoreItem(StorePlan(product), null, null, null, effective = dates.singleOrNull(), scheduled = true)
        }
        if (deferred.any { (product, dates) -> dates.size != 1 || rawItems.count { it.scheduled && it.plan.product == product } > 1 }) malformed()
        val buyer = response.path("externalAccountIdentifiers").nullableText("obfuscatedExternalAccountId", 64)
        val predecessor = response.nullableText("linkedPurchaseToken", 4096)
        if (predecessor == key) malformed()
        return VerifiedStorePurchase(key, buyer, predecessor, state, providerState, items, ack = ack, started = start)
    }

    /** 주문의 시작·가격을 추측하지 않고 공급자가 반환한 현재와 예약 항목을 보관한다. */
    private fun lineItem(line: JsonNode, subscriptionStart: Instant?, state: String, canceled: Boolean): VerifiedStoreItem {
        val product = storeIdentifier(line.path("productId").textValue())
        val details = line.path("offerDetails")
        val plan = StorePlan(product, storeIdentifier(details.path("basePlanId").textValue()), details.nullableText("offerId"))
        val order = line.nullableText("latestSuccessfulOrderId")
        val end = timestamp(line, "expiryTime")
        val autoRenew = line.path("autoRenewingPlan").path("autoRenewEnabled")
        if (!autoRenew.isMissingNode && !autoRenew.isBoolean) malformed()
        if (!line.path("prepaidPlan").isMissingNode) malformed()
        val scheduled = end == null && state != "pending"
        if (scheduled && order != null) malformed()
        return VerifiedStoreItem(
            plan,
            order,
            subscriptionStart?.takeIf { !scheduled && (end == null || it < end) },
            end,
            grace = end.takeIf { state == "grace" },
            autoRenew = if (canceled) false else autoRenew.booleanValue().takeIf { autoRenew.isBoolean },
            scheduled = scheduled,
        )
    }

    /** 외부 시각은 잘못된 형식의 값을 미제공으로 처리하지 않는다. */
    private fun timestamp(node: JsonNode, name: String): Instant? = node.nullableText(name, 64)?.let {
        runCatching { Instant.parse(it).truncatedTo(java.time.temporal.ChronoUnit.MILLIS) }.getOrElse { malformed() }
    }

    /** 운영 원점은 고정하고 격리 시험 대역은 숫자 루프백으로 제한한다. */
    private fun origin(): String = config.googleLocalOrigin?.let { localStoreOrigin(it, environment) } ?: "https://androidpublisher.googleapis.com"

    /** 서비스 계정 OAuth만 사용하며 유효 기간 안에서 짧게 발급 결과를 재사용한다. */
    @Synchronized
    private fun bearer(): String {
        val now = clock.instant()
        authorization?.takeIf { it.expires > now.plusSeconds(30) }?.let { return it.token }
        val oauthOrigin = config.googleLocalOrigin?.let { localStoreOrigin(it, environment) } ?: "https://oauth2.googleapis.com"
        val jwt = try {
            val signer = RSASSASigner(decodeStoreKey("RSA", requireNotNull(config.googlePrivateKey)))
            SignedJWT(
                JWSHeader(JWSAlgorithm.RS256),
                JWTClaimsSet.Builder().issuer(requireNotNull(config.googleAccount))
                    .audience("https://oauth2.googleapis.com/token").issueTime(Date.from(now)).expirationTime(Date.from(now.plusSeconds(300)))
                    .claim("scope", "https://www.googleapis.com/auth/androidpublisher").build(),
            ).apply { sign(signer) }.serialize()
        } catch (_: Exception) {
            throw StoreVerificationFailure("PROVIDER_NOT_CONFIGURED")
        }
        val value = providerCall { http.json(oauthOrigin, "/token", form = "grant_type=urn%3Aietf%3Aparams%3Aoauth%3Agrant-type%3Ajwt-bearer&assertion=${storeSegment(jwt)}") }
        val lifetime = value.path("expires_in").takeIf { it.isIntegralNumber && it.canConvertToInt() }?.intValue()?.takeIf { it in 1..3600 } ?: malformed()
        val token = storeIdentifier(value.path("access_token").textValue(), 8192)
        if (!value.path("token_type").asText().equals("Bearer", true)) malformed()
        authorization = GoogleAccess(token, now.plusSeconds(lifetime.toLong()))
        return token
    }

    /** 조회 실패를 구매 거절로 오인하지 않고 공급자 재확인 시각만 전달한다. */
    private fun <T> providerCall(action: () -> T): T = try {
        action()
    } catch (error: StoreHttpFailure) {
        if (error.status == 401) synchronized(this) { authorization = null }
        throw StoreVerificationFailure("PROVIDER_UNAVAILABLE", retryAt = error.retryAt)
    }

    /** 공급자 선택 필드는 없을 때만 null로 보고 제공한 값은 검증한다. */
    private fun JsonNode.nullableText(name: String, length: Int = 255): String? = get(name)?.let { storeIdentifier(it.textValue(), length) }

    /** 해석할 수 없는 외부 응답은 현재 자격을 만들지 않는다. */
    private fun malformed(): Nothing = throw StoreVerificationFailure("PROVIDER_RESPONSE_INVALID")
}

/** 공급자 권한은 어댑터 메모리에서 만료 전까지만 사용한다. */
private class GoogleAccess(val token: String, val expires: Instant)
