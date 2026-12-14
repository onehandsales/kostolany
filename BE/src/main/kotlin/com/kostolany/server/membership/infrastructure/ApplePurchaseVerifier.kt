package com.kostolany.server.membership.infrastructure

import com.apple.itunes.storekit.model.Environment
import com.apple.itunes.storekit.model.JWSTransactionDecodedPayload
import com.apple.itunes.storekit.verification.SignedDataVerifier
import com.apple.itunes.storekit.verification.VerificationException
import com.apple.itunes.storekit.verification.VerificationStatus
import com.kostolany.server.membership.application.ReconciliationIdentity
import com.kostolany.server.membership.application.StoreEvidence
import com.kostolany.server.membership.application.StorePlan
import com.kostolany.server.membership.application.StorePurchaseVerifier
import com.kostolany.server.membership.application.StoreScope
import com.kostolany.server.membership.application.StoreVerificationFailure
import com.kostolany.server.membership.application.VerifiedStoreItem
import com.kostolany.server.membership.application.VerifiedStorePurchase
import com.nimbusds.jose.JOSEException
import com.nimbusds.jose.JWSAlgorithm
import com.nimbusds.jose.JWSHeader
import com.nimbusds.jose.crypto.ECDSASigner
import com.nimbusds.jwt.JWTClaimsSet
import com.nimbusds.jwt.SignedJWT
import org.springframework.stereotype.Component
import java.io.ByteArrayInputStream
import java.math.BigDecimal
import java.security.KeyFactory
import java.security.interfaces.ECPrivateKey
import java.security.spec.PKCS8EncodedKeySpec
import java.time.Clock
import java.time.Instant
import java.util.Base64
import java.util.Date
import java.util.concurrent.ConcurrentHashMap

/** Apple 공식 검증기로 거래 서명을 확인하고 인증된 최신 구독 상태를 조회한다. */
@Component
internal class ApplePurchaseVerifier(private val config: VerificationProperties, private val http: StoreProviderHttp, private val clock: Clock) : StorePurchaseVerifier {
    override val provider = "apple"
    private val verifiers = ConcurrentHashMap<StoreScope, SignedDataVerifier>()

    /** 유효한 서명과 앱 환경을 확인한 뒤 안정된 거래 ID로 접수한다. */
    override fun identity(scope: StoreScope, evidence: StoreEvidence): String = transaction(scope, evidence.value, submitted = true).transactionId

    /** 같은 거래의 재서명과 같은 계열의 현재 구독을 별도로 식별한다. */
    override fun reconciliationIdentity(scope: StoreScope, evidence: StoreEvidence): ReconciliationIdentity = transaction(scope, evidence.value, submitted = true).let { ReconciliationIdentity(it.transactionId, it.originalTransactionId) }

    /** 제출 거래와 인증된 현재 상태를 대조하며 갱신 및 예약을 분리한다. */
    override fun verify(scope: StoreScope, evidence: StoreEvidence): VerifiedStorePurchase {
        val original = transaction(scope, evidence.value, submitted = true)
        return latest(scope, original.originalTransactionId, original)
    }

    /** 이미 검증한 구독 계열은 저장된 원래 키로 재동기화한다. */
    override fun verifyKnown(scope: StoreScope, key: String): VerifiedStorePurchase = latest(scope, key, null)

    /** 계열 키·현재 서명·앱 환경을 모두 확인한 최신 구독만 조합한다. */
    private fun latest(scope: StoreScope, key: String, original: JWSTransactionDecodedPayload?): VerifiedStorePurchase {
        val origin = config.appleLocalOrigin?.let(::localStoreOrigin)
            ?: if (scope.environment == "production") "https://api.storekit.apple.com" else "https://api.storekit-sandbox.apple.com"
        val result = try {
            http.json(origin, "/inApps/v1/subscriptions/${storeSegment(key)}", bearer(scope))
        } catch (failure: StoreHttpFailure) {
            throw StoreVerificationFailure("PROVIDER_UNAVAILABLE", retryAt = failure.retryAt)
        }
        if (result.path("bundleId").textValue() != scope.app || !result.path("environment").asText().equals(scope.environment, true) ||
            (scope.environment == "production" && (!result.path("appAppleId").isIntegralNumber || result.path("appAppleId").longValue() != config.appleAppId))
        ) {
            throw StoreVerificationFailure("PROVIDER_RESPONSE_INVALID")
        }
        val record = result.path("data").flatMap { group ->
            val items = group.path("lastTransactions")
            if (!items.isArray) throw StoreVerificationFailure("PROVIDER_RESPONSE_INVALID")
            items.filter { it.path("originalTransactionId").textValue() == key }.map { group to it }
        }.singleOrNull() ?: throw StoreVerificationFailure("PROVIDER_RESPONSE_INVALID")

        val (group, last) = record
        val current = transaction(scope, last.path("signedTransactionInfo").textValue(), submitted = false)
        if (current.originalTransactionId != key || (original != null && current.subscriptionGroupIdentifier != original.subscriptionGroupIdentifier) ||
            group.path("subscriptionGroupIdentifier").textValue() != current.subscriptionGroupIdentifier ||
            (original?.appAccountToken != null && current.appAccountToken != null && original.appAccountToken != current.appAccountToken)
        ) {
            throw StoreVerificationFailure("PROVIDER_RESPONSE_INVALID")
        }
        val renewal = last.path("signedRenewalInfo").textValue()?.let { signed ->
            try {
                verifier(scope).verifyAndDecodeRenewalInfo(signed).also {
                    if (it.originalTransactionId != current.originalTransactionId || it.productId != current.productId ||
                        (it.appAccountToken != null && current.appAccountToken != null && it.appAccountToken != current.appAccountToken)
                    ) {
                        throw StoreVerificationFailure("PROVIDER_RESPONSE_INVALID")
                    }
                }
            } catch (_: VerificationException) {
                throw StoreVerificationFailure("PROVIDER_RESPONSE_INVALID")
            }
        }
        val status = last.path("status").takeIf { it.isIntegralNumber }?.intValue() ?: 0
        val normalized = when (status) {
            1 -> if (current.isUpgraded == true) "inactive" else "active"
            2 -> "expired"
            3 -> "inactive"
            4 -> "grace"
            5 -> "revoked"
            else -> throw StoreVerificationFailure("PROVIDER_RESPONSE_INVALID")
        }
        val grace = if (normalized == "grace") {
            renewal?.gracePeriodExpiresDate?.let(Instant::ofEpochMilli)?.takeIf { it.toEpochMilli() >= current.expiresDate }
                ?: throw StoreVerificationFailure("PROVIDER_RESPONSE_INVALID")
        } else {
            null
        }
        val items = buildList {
            add(item(current).copy(grace = grace, autoRenew = renewal?.rawAutoRenewStatus?.let { it == 1 }))
            renewal?.autoRenewProductId?.takeIf { renewal.rawAutoRenewStatus == 1 && it != current.productId }?.let {
                add(VerifiedStoreItem(StorePlan(storeIdentifier(it), group = current.subscriptionGroupIdentifier), null, null, null, effective = renewal.renewalDate?.let(Instant::ofEpochMilli), scheduled = true))
            }
        }
        return VerifiedStorePurchase(key, (original?.appAccountToken ?: current.appAccountToken)?.toString(), null, normalized, "APPLE_$status", items, original?.let(::item), Instant.ofEpochMilli(current.signedDate))
    }

    /** 서명 성공 뒤에도 자동 갱신 상품의 식별자와 거래 시각을 검증한다. */
    private fun transaction(scope: StoreScope, signed: String?, submitted: Boolean): JWSTransactionDecodedPayload {
        val invalidCode = if (submitted) "PROOF_INVALID" else "PROVIDER_RESPONSE_INVALID"
        if (signed == null || signed.length > 256 * 1024 || !signed.matches(Regex("[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+"))) throw StoreVerificationFailure(invalidCode, submitted)
        val payload = try {
            verifier(scope).verifyAndDecodeTransaction(signed)
        } catch (failure: VerificationException) {
            if (failure.status == VerificationStatus.RETRYABLE_VERIFICATION_FAILURE) throw StoreVerificationFailure("PROVIDER_UNAVAILABLE")
            val code = if (submitted && failure.status in setOf(VerificationStatus.INVALID_APP_IDENTIFIER, VerificationStatus.INVALID_ENVIRONMENT)) "PURCHASE_PRODUCT_MISMATCH" else invalidCode
            throw StoreVerificationFailure(code, submitted)
        }
        if (payload.rawType != "Auto-Renewable Subscription" || payload.rawInAppOwnershipType != "PURCHASED" || (payload.quantity != null && payload.quantity != 1) ||
            payload.purchaseDate == null || payload.expiresDate == null || payload.signedDate == null || payload.purchaseDate >= payload.expiresDate ||
            payload.signedDate > clock.millis() + 300_000 || payload.purchaseDate > payload.signedDate
        ) {
            throw StoreVerificationFailure(invalidCode, submitted)
        }
        try {
            listOf(payload.transactionId, payload.originalTransactionId, payload.productId, payload.subscriptionGroupIdentifier).forEach { storeIdentifier(it) }
        } catch (_: StoreVerificationFailure) {
            throw StoreVerificationFailure(invalidCode, submitted)
        }
        return payload
    }

    /** Apple 가격은 서명된 milliunits와 통화가 함께 있을 때만 기록한다. */
    private fun item(value: JWSTransactionDecodedPayload): VerifiedStoreItem {
        val currency = value.currency?.takeIf { it.matches(Regex("[A-Z]{3}")) && (value.price ?: -1) >= 0 }
        return VerifiedStoreItem(
            StorePlan(value.productId, group = value.subscriptionGroupIdentifier),
            value.transactionId,
            Instant.ofEpochMilli(value.purchaseDate),
            Instant.ofEpochMilli(value.expiresDate),
            Instant.ofEpochMilli(value.purchaseDate),
            revoked = value.revocationDate?.let(Instant::ofEpochMilli),
            amount = currency?.let { BigDecimal.valueOf(value.price, 3) },
            currency = currency,
        )
    }

    /** 배포가 제공한 신뢰 루트만 사용하며 Apple의 검증 우회 환경은 허용하지 않는다. */
    private fun verifier(scope: StoreScope): SignedDataVerifier = verifiers.computeIfAbsent(scope) {
        try {
            require(config.appleRoots.isNotEmpty())
            require(scope.environment != "production" || (config.appleAppId ?: 0L) > 0L)
            val roots = config.appleRoots.map { ByteArrayInputStream(Base64.getDecoder().decode(it)) }.toSet()
            SignedDataVerifier(roots, scope.app, config.appleAppId, if (scope.environment == "production") Environment.PRODUCTION else Environment.SANDBOX, config.appleLocalOrigin == null)
        } catch (_: Exception) {
            throw StoreVerificationFailure("PROVIDER_NOT_CONFIGURED")
        }
    }

    /** 고정 Apple audience와 앱 bundle에 결속된 짧은 서버 요청 JWT를 만든다. */
    private fun bearer(scope: StoreScope): String {
        try {
            val key = decodeStoreKey("EC", requireNotNull(config.applePrivateKey)) as ECPrivateKey
            val now = clock.instant()
            return SignedJWT(
                JWSHeader.Builder(JWSAlgorithm.ES256).keyID(requireNotNull(config.appleKeyId)).build(),
                JWTClaimsSet.Builder().issuer(requireNotNull(config.appleIssuer)).audience("appstoreconnect-v1")
                    .issueTime(Date.from(now)).expirationTime(Date.from(now.plusSeconds(300))).claim("bid", scope.app).build(),
            ).apply { sign(ECDSASigner(key)) }.serialize()
        } catch (_: java.security.GeneralSecurityException) {
            throw StoreVerificationFailure("PROVIDER_NOT_CONFIGURED")
        } catch (_: JOSEException) {
            throw StoreVerificationFailure("PROVIDER_NOT_CONFIGURED")
        } catch (_: IllegalArgumentException) {
            throw StoreVerificationFailure("PROVIDER_NOT_CONFIGURED")
        }
    }
}

/** 환경 비밀로 주입된 PKCS8 개인 키를 전송 어댑터에서만 사용한다. */
internal fun decodeStoreKey(algorithm: String, value: String): java.security.PrivateKey = KeyFactory.getInstance(algorithm)
    .generatePrivate(PKCS8EncodedKeySpec(Base64.getDecoder().decode(value)))
