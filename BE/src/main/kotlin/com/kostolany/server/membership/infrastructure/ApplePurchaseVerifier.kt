package com.kostolany.server.membership.infrastructure

import com.apple.itunes.storekit.model.Environment
import com.apple.itunes.storekit.model.JWSTransactionDecodedPayload
import com.apple.itunes.storekit.verification.SignedDataVerifier
import com.apple.itunes.storekit.verification.VerificationException
import com.apple.itunes.storekit.verification.VerificationStatus
import com.fasterxml.jackson.databind.JsonNode
import com.kostolany.server.membership.application.AppleHistoricalTransaction
import com.kostolany.server.membership.application.AppleNotificationPage
import com.kostolany.server.membership.application.AppleTransactionPage
import com.kostolany.server.membership.application.ProviderSignal
import com.kostolany.server.membership.application.ReconciliationIdentity
import com.kostolany.server.membership.application.StoreEvidence
import com.kostolany.server.membership.application.StorePlan
import com.kostolany.server.membership.application.StorePurchaseVerifier
import com.kostolany.server.membership.application.StoreScope
import com.kostolany.server.membership.application.StoreVerificationFailure
import com.kostolany.server.membership.application.VerifiedStoreItem
import com.kostolany.server.membership.application.VerifiedStorePurchase
import com.kostolany.server.membership.application.providerAuthInvalid
import com.kostolany.server.membership.application.providerIngestUnavailable
import com.kostolany.server.membership.application.providerPayloadInvalid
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
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import org.springframework.core.env.Environment as SpringEnvironment

/** Apple 공식 검증기로 거래 서명을 확인하고 인증된 최신 구독 상태를 조회한다. */
@Component
internal class ApplePurchaseVerifier(private val config: VerificationProperties, private val http: StoreProviderHttp, private val clock: Clock, private val springEnvironment: SpringEnvironment) : StorePurchaseVerifier {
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

    /** 고정 조회 구간을 모든 페이지에 유지하고 서명 검증을 통과한 통지만 반환한다. */
    fun notificationHistory(scope: StoreScope, start: Instant, end: Instant, cursor: String?): AppleNotificationPage {
        if (!start.isBefore(end) || end.isAfter(clock.instant()) ||
            start.isBefore(clock.instant().minusSeconds((if (scope.environment == "production") 180L else 30L) * 86400))
        ) {
            throw StoreVerificationFailure("HISTORY_WINDOW_UNAVAILABLE")
        }
        val query = cursor?.let { "?paginationToken=${storeSegment(historyCursor(it))}" }.orEmpty()
        val body = "{\"startDate\":${start.toEpochMilli()},\"endDate\":${end.toEpochMilli()}}"
        val page = historyRequest(scope, "/inApps/v1/notifications/history$query", body)
        val more = historyMore(page)
        val rawNext = page.path("paginationToken").takeUnless { it.isMissingNode || it.isNull }
        if (rawNext != null && !rawNext.isTextual) throw StoreVerificationFailure("PROVIDER_RESPONSE_INVALID")
        val next = rawNext?.textValue()?.let(::historyCursor)
        if (more && (next == null || next == cursor)) throw StoreVerificationFailure("PROVIDER_RESPONSE_INVALID")
        val entries = page.path("notificationHistory")
        if (!entries.isArray || entries.size() > 20 || (more && entries.isEmpty)) throw StoreVerificationFailure("PROVIDER_RESPONSE_INVALID")
        val signals = entries.map {
            val signed = it.path("signedPayload").textValue()?.takeIf { value -> value.length in 1..256 * 1024 }
                ?: throw StoreVerificationFailure("PROVIDER_RESPONSE_INVALID")
            notification(scope, signed)
        }
        return AppleNotificationPage(signals, next, more)
    }

    /** Apple의 고객 이력에서 해당 구독 계열의 서명 거래만 추려 현재 상태와 분리한다. */
    fun transactionHistory(scope: StoreScope, key: String, cursor: String?): AppleTransactionPage {
        val query = "?productType=AUTO_RENEWABLE&inAppOwnershipType=PURCHASED&sort=ASCENDING" +
            cursor?.let { "&revision=${storeSegment(historyCursor(it))}" }.orEmpty()
        val page = historyRequest(scope, "/inApps/v2/history/${storeSegment(storeIdentifier(key))}$query")
        if (page.path("bundleId").textValue() != scope.app || !page.path("environment").asText().equals(scope.environment, true) ||
            (scope.environment == "production" && (!page.path("appAppleId").isIntegralNumber || !page.path("appAppleId").canConvertToLong() || page.path("appAppleId").longValue() != config.appleAppId))
        ) {
            throw StoreVerificationFailure("PROVIDER_RESPONSE_INVALID")
        }
        val more = historyMore(page)
        val next = historyCursor(page.path("revision").textValue())
        val entries = page.path("signedTransactions")
        if (!entries.isArray || entries.size() > 20 || (more && (next == cursor || entries.isEmpty))) throw StoreVerificationFailure("PROVIDER_RESPONSE_INVALID")
        val items = entries.map { transaction(scope, it.textValue(), submitted = false) }
            .filter { it.originalTransactionId == key }
            .map { AppleHistoricalTransaction(it.originalTransactionId, it.appAccountToken?.toString(), item(it), Instant.ofEpochMilli(it.signedDate)) }
        return AppleTransactionPage(items, next, more)
    }

    /** 자동 재시도 없이 제한된 JSON 페이지를 조회하고 안전한 장애 분류만 전달한다. */
    private fun historyRequest(scope: StoreScope, path: String, body: String? = null): JsonNode = try {
        http.json(origin(scope), path, bearer(scope), jsonBody = body, maxBytes = 6 * 1024 * 1024)
    } catch (failure: StoreHttpFailure) {
        throw StoreVerificationFailure(if (failure.status == 400) "HISTORY_CURSOR_INVALID" else "PROVIDER_UNAVAILABLE", retryAt = failure.retryAt)
    }

    /** 페이지 종료는 실제 boolean 필드로만 판정한다. */
    private fun historyMore(page: JsonNode): Boolean = page.path("hasMore").takeIf { it.isBoolean }?.booleanValue()
        ?: throw StoreVerificationFailure("PROVIDER_RESPONSE_INVALID")

    /** 불투명 페이지 식별자는 경로가 아닌 제한된 ASCII query 값으로만 사용한다. */
    private fun historyCursor(value: String?): String = storeIdentifier(value, 4096)

    /** 앱이 지정한 임의 원점 대신 배포 환경의 Apple 호스트 또는 시험용 루프백만 사용한다. */
    private fun origin(scope: StoreScope): String = config.appleLocalOrigin?.let { localStoreOrigin(it, springEnvironment) }
        ?: if (scope.environment == "production") "https://api.storekit.apple.com" else "https://api.storekit-sandbox.apple.com"

    /** 외부 통지의 Apple 인증과 구독 계열 추출을 같은 공식 검증에서 수행한다. */
    fun notification(scope: StoreScope, signed: String): ProviderSignal {
        val header = try {
            com.nimbusds.jose.JWSObject.parse(signed).header
        } catch (_: java.text.ParseException) {
            providerPayloadInvalid()
        }
        if (header.algorithm != JWSAlgorithm.ES256 || header.includedParams.any { it in setOf("jku", "x5u", "jwk") }) providerAuthInvalid()
        val notice = try {
            verifier(scope).verifyAndDecodeNotification(signed)
        } catch (failure: VerificationException) {
            if (failure.status == VerificationStatus.RETRYABLE_VERIFICATION_FAILURE) providerIngestUnavailable()
            providerAuthInvalid()
        } catch (_: StoreVerificationFailure) {
            providerIngestUnavailable()
        }
        val id = notice.notificationUUID?.takeIf { raw -> runCatching { UUID.fromString(raw).toString().equals(raw, true) }.getOrDefault(false) }
            ?.lowercase() ?: providerPayloadInvalid()
        val type = notice.rawNotificationType?.takeIf { it.matches(Regex("[A-Z0-9_]{1,128}")) } ?: providerPayloadInvalid()
        val at = notice.signedDate?.takeIf { it > 0 && it <= clock.millis() + 300_000 }?.let(Instant::ofEpochMilli) ?: providerPayloadInvalid()
        if (notice.version != "2.0" || notice.rawSubtype?.matches(Regex("[A-Z0-9_]{1,128}")) == false) providerPayloadInvalid()
        if (type == "TEST") return ProviderSignal(scope.provider, scope.app, scope.environment, id, type, at, signed, ignored = true)
        val supported = type in setOf(
            "SUBSCRIBED", "DID_RENEW", "OFFER_REDEEMED", "DID_FAIL_TO_RENEW", "GRACE_PERIOD_EXPIRED",
            "EXPIRED", "REFUND", "REFUND_REVERSED", "REVOKE", "DID_CHANGE_RENEWAL_STATUS", "DID_CHANGE_RENEWAL_PREF", "RENEWAL_EXTENDED",
        )
        if (!supported) return ProviderSignal(scope.provider, scope.app, scope.environment, id, type, at, signed)
        val data = notice.data ?: providerPayloadInvalid()
        val source = data.signedTransactionInfo ?: providerPayloadInvalid()
        try {
            val decoded = verifier(scope).verifyAndDecodeTransaction(source)
            if (decoded.rawType != "Auto-Renewable Subscription" || decoded.rawInAppOwnershipType == "FAMILY_SHARED") {
                return ProviderSignal(scope.provider, scope.app, scope.environment, id, type, at, signed, ignored = true)
            }
            validateTransaction(decoded, "PROOF_INVALID", submitted = true)
            val renewal = data.signedRenewalInfo?.let { verifier(scope).verifyAndDecodeRenewalInfo(it) }
            if (renewal != null && (
                    renewal.originalTransactionId != decoded.originalTransactionId ||
                        (renewal.appAccountToken != null && decoded.appAccountToken != null && renewal.appAccountToken != decoded.appAccountToken)
                    )
            ) {
                providerAuthInvalid()
            }
            return ProviderSignal(scope.provider, scope.app, scope.environment, id, type, at, signed, decoded.originalTransactionId, decoded.appAccountToken?.toString())
        } catch (failure: VerificationException) {
            if (failure.status == VerificationStatus.RETRYABLE_VERIFICATION_FAILURE) providerIngestUnavailable()
            providerAuthInvalid()
        } catch (failure: StoreVerificationFailure) {
            if (!failure.definitive) providerIngestUnavailable()
            providerAuthInvalid()
        }
    }

    /** 계열 키·현재 서명·앱 환경을 모두 확인한 최신 구독만 조합한다. */
    private fun latest(scope: StoreScope, key: String, original: JWSTransactionDecodedPayload?): VerifiedStorePurchase {
        val result = try {
            http.json(origin(scope), "/inApps/v1/subscriptions/${storeSegment(key)}", bearer(scope))
        } catch (failure: StoreHttpFailure) {
            throw StoreVerificationFailure("PROVIDER_UNAVAILABLE", retryAt = failure.retryAt)
        }
        if (result.path("bundleId").textValue() != scope.app || !result.path("environment").asText().equals(scope.environment, true) ||
            (scope.environment == "production" && (!result.path("appAppleId").isIntegralNumber || !result.path("appAppleId").canConvertToLong() || result.path("appAppleId").longValue() != config.appleAppId))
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
        return validateTransaction(payload, invalidCode, submitted)
    }

    /** 자동 갱신 거래만 구매와 구독 상태 재조회에 연결한다. */
    private fun validateTransaction(payload: JWSTransactionDecodedPayload, invalidCode: String, submitted: Boolean): JWSTransactionDecodedPayload {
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
            val local = config.appleLocalOrigin?.let { localStoreOrigin(it, springEnvironment) }
            SignedDataVerifier(roots, scope.app, config.appleAppId, if (scope.environment == "production") Environment.PRODUCTION else Environment.SANDBOX, local == null)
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
