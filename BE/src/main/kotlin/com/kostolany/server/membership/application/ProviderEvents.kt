package com.kostolany.server.membership.application

import com.kostolany.server.account.application.AccountTransactions
import com.kostolany.server.membership.infrastructure.ApplePurchaseVerifier
import com.kostolany.server.membership.infrastructure.GooglePushAuthentication
import com.kostolany.server.membership.infrastructure.MAX_MEMBERSHIP_VERSION
import com.kostolany.server.membership.infrastructure.ProviderEventRepository
import com.kostolany.server.membership.infrastructure.PurchaseEvidenceVault
import com.kostolany.server.membership.infrastructure.PurchaseRepository
import com.kostolany.server.membership.infrastructure.PurchaseWorkRepository
import com.kostolany.server.membership.infrastructure.VerifiedPurchaseRepository
import com.kostolany.server.membership.infrastructure.increment
import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.shared.api.RetryHint
import com.kostolany.server.shared.application.database
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.security.MessageDigest
import java.time.Instant
import java.util.UUID
import java.util.concurrent.Semaphore

/** 공급자가 인증한 전달 신호와 처리 전 보존할 원문을 묶는다. */
internal class ProviderSignal(
    val provider: String,
    val app: String,
    val environment: String?,
    val deliveryId: String,
    val type: String,
    val occurredAt: Instant,
    val raw: String,
    val key: String? = null,
    val buyer: String? = null,
    val ignored: Boolean = false,
)

/** 원문 암호화가 완료된 신호만 접수 거래에 넘긴다. */
internal class PreparedProviderEvent(val id: UUID, val signal: ProviderSignal, val digest: ByteArray, val ciphertext: ByteArray?)

/** 별도 공급자 인증을 통과한 접수만 커밋된 응답으로 바꾼다. */
@Service
internal class ProviderEventIngest(
    private val receipts: ProviderEventReceipts,
    private val settings: MembershipStoreProperties,
    private val apple: ApplePurchaseVerifier,
    private val google: GooglePushAuthentication,
) {
    private val capacity = Semaphore(4)

    /** 신뢰한 Apple의 통지만 영속 접수 경계로 보낸다. */
    fun acceptApple(signed: String) = accept(apple.notification(scope("apple"), signed))

    /** 푸시 전용 인증으로 허용된 Google subscription을 확인한다. */
    fun authenticateGoogle(headers: List<String>): String = google.authenticate(headers)

    /** Google 메시지의 packageName을 서버가 구성한 앱 범위와 비교한다. */
    fun requireGoogleApp(app: String) {
        if (scope("google").app != app) providerAuthInvalid()
    }

    /** 앱 범위를 준비하지 못한 수신기는 공급자에게 재전달을 요청한다. */
    private fun scope(provider: String): StoreScope = try {
        settings.scopeFor(provider)
    } catch (_: StoreVerificationFailure) {
        providerIngestUnavailable()
    }

    /** 전달 식별자와 지문을 보존하고 저장 실패를 공급자 재전달 오류로 변환한다. */
    fun accept(signal: ProviderSignal) {
        if (!capacity.tryAcquire()) providerIngestUnavailable()
        try {
            val digest = MessageDigest.getInstance("SHA-256").digest(signal.raw.encodeToByteArray())
            database(RetryHint.LATER) { receipts.insert(signal, digest) }
        } catch (_: StoreVerificationFailure) {
            providerIngestUnavailable()
        } catch (_: ApiFailure) {
            providerIngestUnavailable()
        } finally {
            capacity.release()
        }
    }
}

/** 수신 원본과 이미 확인된 계정의 동기화 세대를 같은 거래에서 확정한다. */
@Service
internal class ProviderEventReceipts(
    private val accounts: AccountTransactions,
    private val purchases: PurchaseRepository,
    private val work: PurchaseWorkRepository,
    private val events: ProviderEventRepository,
    private val subscriptions: VerifiedPurchaseRepository,
    private val settings: MembershipStoreProperties,
    private val vault: PurchaseEvidenceVault,
) {
    /** 동일 ID의 충돌은 원래 수신 행을 유지하며 진단만 남긴다. */
    @Transactional(rollbackFor = [Exception::class])
    fun insert(signal: ProviderSignal, digest: ByteArray) {
        val prior = events.receipt(signal)
        if (prior != null) {
            events.compare(prior, digest)
            return
        }
        val id = UUID.randomUUID()
        val ciphertext = if (signal.ignored) null else vault.seal(id, "provider-event", listOf(signal.key.orEmpty(), signal.buyer.orEmpty(), signal.raw).joinToString("\u0000"))
        val input = PreparedProviderEvent(id, signal, digest, ciphertext)
        val scope = settings.scopeFor(signal.provider)
        val existing = signal.key?.let { subscriptions.subscription(scope, vault.digest(scope, "subscription", it)) }
        val owner = existing?.actor?.takeIf { accounts.lockActor(it) }
        val account = owner?.let(work::account)
        val now = purchases.now()
        val generation = account?.generation?.takeIf { it < MAX_MEMBERSHIP_VERSION }?.let(::increment)
        val created = events.insert(input, owner.takeIf { generation != null }, generation, now)
        if (!created) {
            events.compare(checkNotNull(events.receipt(signal)), digest)
        } else if (generation != null) {
            work.requestVerification(owner, account.generation, now)
        }
    }
}

/** 공급자 요청의 구조 오류를 원문 없이 반환한다. */
internal fun providerPayloadInvalid(): Nothing = throw ApiFailure(HttpStatus.BAD_REQUEST, "PROVIDER_PAYLOAD_INVALID", "공급자 통지 형식을 확인해 주세요.")

/** 공급자 인증 분기의 내부 단서를 공개하지 않는다. */
internal fun providerAuthInvalid(): Nothing = throw ApiFailure(HttpStatus.FORBIDDEN, "PROVIDER_AUTH_INVALID", "공급자 통지를 인증할 수 없어요.")

/** 영속 응답이 보장되지 않으면 공급자의 HTTP 재전달을 요청한다. */
internal fun providerIngestUnavailable(): Nothing = throw ApiFailure(HttpStatus.SERVICE_UNAVAILABLE, "PROVIDER_INGEST_UNAVAILABLE", "공급자 통지를 접수할 수 없어요.", RetryHint.LATER)
