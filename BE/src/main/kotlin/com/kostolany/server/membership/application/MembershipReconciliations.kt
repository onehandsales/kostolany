package com.kostolany.server.membership.application

import com.fasterxml.jackson.databind.ObjectMapper
import com.kostolany.server.account.application.AccountAccess
import com.kostolany.server.membership.infrastructure.MembershipReconciliationRepository
import com.kostolany.server.membership.infrastructure.NewReconciliationItem
import com.kostolany.server.membership.infrastructure.PurchaseEvidenceVault
import com.kostolany.server.membership.infrastructure.PurchaseRepository
import com.kostolany.server.membership.infrastructure.PurchaseWorkRepository
import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.shared.api.FieldError
import com.kostolany.server.shared.api.RetryHint
import com.kostolany.server.shared.application.AccountMinuteQuota
import com.kostolany.server.shared.application.PageInput
import com.kostolany.server.shared.application.database
import com.kostolany.server.shared.infrastructure.HmacTokens
import com.kostolany.server.shared.infrastructure.PaginationProperties
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Component
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Isolation
import org.springframework.transaction.annotation.Transactional
import java.security.MessageDigest
import java.time.Clock
import java.util.Base64
import java.util.UUID

/** 공개 항목은 확인 거래 및 본인 구독과 안전한 진단만 담는다. */
internal data class ReconciliationItem(val id: UUID, val state: String, val subscriptionId: UUID?, val confirmationId: UUID?, val errorCode: String?)

/** 과거 조정 결과와 현재 자격을 한 스냅샷에서 독립적으로 반환한다. */
internal data class Reconciliation(
    val operationId: UUID,
    val userId: UUID,
    val version: Long,
    val state: String,
    val items: List<ReconciliationItem>,
    val nextCursor: String?,
    val current: Membership,
    val nextPollAfterSeconds: Int?,
)

/** 최초 접수와 종결된 동일 명령의 재확인을 구별한다. */
internal data class ReconciliationAcceptance(val result: Reconciliation, val accepted: Boolean)

/** 검증한 계열 키는 알려진 구독 중복 제거에만 사용하고 명령은 거래 identity에 결속한다. */
internal class ReconciliationProof(val row: NewReconciliationItem, val subscriptionKey: ByteArray?)

/** 복원 요청마다 기존 증거 인증과 암호화를 사용하며 공급자 HTTP는 작업자에게 맡긴다. */
@Service
internal class MembershipReconciliations(
    private val accounts: AccountAccess,
    private val settings: MembershipStoreProperties,
    private val vault: PurchaseEvidenceVault,
    private val stores: List<StorePurchaseVerifier>,
    private val commands: ReconciliationCommands,
    private val results: ReconciliationResults,
    clock: Clock,
) {
    private val quota = AccountMinuteQuota(clock, 10, "잠시 후 구매 복원을 다시 시도해 주세요.")

    /** 기존 계정의 증거를 고정 집합으로 접수하고 같은 명령의 결과를 복구한다. */
    fun submit(subject: UUID, id: UUID, platform: String, documents: List<StoreEvidence>): ReconciliationAcceptance {
        quota.acquire(subject)
        database(false) { accounts.require(subject) }
        val provider = if (platform == "ios") "apple" else "google"
        val proofs = try {
            if (documents.isEmpty()) {
                emptyList()
            } else {
                val scope = settings.scopeFor(provider)
                val store = stores.single { it.provider == provider }
                documents.map { prepare(scope, store, it) }
            }
        } catch (failure: StoreVerificationFailure) {
            throw verificationError(failure.code)
        }
        if (proofs.map { digestText(it.row.digest) }.distinct().size != proofs.size) {
            throw ApiFailure(
                HttpStatus.BAD_REQUEST,
                "VALIDATION_FAILED",
                "중복 구매 증거를 제외해 주세요.",
                fields = listOf(FieldError("/proofs", "DUPLICATE", "같은 거래는 한 번만 제출해 주세요.")),
            )
        }
        val inserted = database(RetryHint.CHECK_OPERATION) { commands.receive(subject, id, platform, proofs) }
        val view = database(RetryHint.CHECK_OPERATION) { results.find(subject, id, PageInput(20, null)) }
        return ReconciliationAcceptance(view, inserted || view.nextPollAfterSeconds != null)
    }

    /** 서명이나 거래가 잘못된 개별 입력은 원문 없이 판정하고 다른 항목을 보존한다. */
    private fun prepare(scope: StoreScope, store: StorePurchaseVerifier, evidence: StoreEvidence): ReconciliationProof {
        val id = UUID.randomUUID()
        return try {
            val identity = store.reconciliationIdentity(scope, evidence)
            val cipher = vault.seal(id, "restore", listOf(scope.environment, scope.app, evidence.value).joinToString("\u0000"))
            ReconciliationProof(
                NewReconciliationItem(id, vault.digest(scope, "proof", identity.transaction), cipher, null, null),
                vault.digest(scope, "subscription", identity.subscription),
            )
        } catch (failure: StoreVerificationFailure) {
            if (!failure.definitive) throw failure
            ReconciliationProof(NewReconciliationItem(id, vault.digest(scope, "restore-rejected", evidence.value), null, null, failure.code), null)
        }
    }
}

/** 접수는 계정과 관련 구독을 먼저 잠근 뒤 부모와 고정 항목을 함께 저장한다. */
@Service
internal class ReconciliationCommands(
    private val accounts: AccountAccess,
    private val purchases: PurchaseRepository,
    private val work: PurchaseWorkRepository,
    private val repository: MembershipReconciliationRepository,
    private val mapper: ObjectMapper,
) {
    /** 커밋된 명령은 항목을 재생성하거나 세대를 증가시키지 않고 확인한다. */
    @Transactional(rollbackFor = [Exception::class])
    fun receive(subject: UUID, id: UUID, platform: String, proofs: List<ReconciliationProof>): Boolean {
        val actor = accounts.require(subject, lock = true).id
        val account = work.account(actor)
        val fingerprint = MessageDigest.getInstance("SHA-256").digest(
            mapper.writeValueAsBytes(listOf(actor, platform, proofs.map { digestText(it.row.digest) }.sorted())),
        )
        val existing = repository.find(actor, id)
        if (existing != null) {
            if (!MessageDigest.isEqual(existing.fingerprint, fingerprint)) throw verificationError("OPERATION_CONFLICT")
            return false
        }
        if (account == null) purchases.createBinding(actor)
        val known = repository.known(actor)
        val now = purchases.now()
        if (!repository.insert(actor, id, platform, fingerprint, now)) reconciliationNotFound()
        val submittedKeys = proofs.mapNotNull { it.subscriptionKey?.let(::digestText) }.toSet()
        val extra = known.filterNot { digestText(it.digest) in submittedKeys }.map {
            NewReconciliationItem(UUID.randomUUID(), it.digest, null, it.id, STORE_LOOKUP_UNAVAILABLE.takeIf { _ -> it.encrypted == null })
        }
        val rows = proofs.map { it.row } + extra
        repository.insertItems(actor, id, rows, now)
        repository.summarize(actor, id, 1L, now)
        if (rows.any { it.error == null }) work.requestVerification(actor, (account ?: checkNotNull(work.account(actor))).generation, now)
        return true
    }
}

/** 본인 복원 결과는 한 읽기 스냅샷에서 고정 페이지와 현재 자격을 조합한다. */
@Service
internal class ReconciliationResults(
    private val accounts: AccountAccess,
    private val purchases: PurchaseRepository,
    private val memberships: MembershipReads,
    private val repository: MembershipReconciliationRepository,
    private val cursor: ReconciliationCursor,
    clock: Clock,
) {
    private val quota = AccountMinuteQuota(clock, 120, "잠시 후 복원 결과를 확인해 주세요.")

    /** 본인 결과 폴링의 읽기 예산을 거래 밖에서 검사한다. */
    fun admit(subject: UUID) = quota.acquire(subject)

    /** 종결된 명령도 같은 시점에 계산한 현재 자격과 함께 읽기만 한다. */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    fun find(subject: UUID, id: UUID, input: PageInput): Reconciliation {
        val actor = accounts.require(subject).id
        val original = repository.find(actor, id) ?: reconciliationNotFound()
        val after = cursor.read(input, actor, id, original.version)
        val items = repository.page(actor, id, after, input.limit + 1)
        val page = items.take(input.limit)
        val next = if (items.size > input.limit) cursor.write(input.limit, actor, id, original.version, page.last().id) else null
        val at = purchases.now()
        val current = memberships.snapshot(actor, at, memberships.facts(actor, at))
        return Reconciliation(
            id,
            actor,
            original.version,
            original.state,
            page,
            next,
            current,
            if (original.complete) {
                null
            } else if (original.pending) {
                2
            } else {
                10
            },
        )
    }
}

/** 마지막 UUID와 부모 버전을 함께 서명하며 다른 계정이나 경로의 cursor를 받지 않는다. */
@Component
internal class ReconciliationCursor(properties: PaginationProperties) {
    private val tokens = HmacTokens(properties.key(), "membership-reconciliation-v1")

    /** 검증한 마지막 항목만 다음 페이지의 위치로 인코딩한다. */
    fun write(limit: Int, actor: UUID, id: UUID, version: Long, after: UUID): String = tokens.seal(listOf(actor, id, limit, version, after).joinToString("|").encodeToByteArray())

    /** 잘못된 문맥을 먼저 거절한 뒤 유효한 옛 버전에만 재시작을 요청한다. */
    fun read(input: PageInput, actor: UUID, id: UUID, version: Long): UUID? {
        val value = input.cursor ?: return null
        val position = tokens.open(value, 2048)?.decodeToString()?.split('|') ?: invalidReconciliationCursor()
        if (position.size != 5 || position[0] != actor.toString() || position[1] != id.toString() || position[2] != input.limit.toString()) invalidReconciliationCursor()
        if (position[3] != version.toString()) throw ApiFailure(HttpStatus.CONFLICT, "CURSOR_STALE", "구매 복원 결과가 바뀌었어요. 처음부터 다시 확인해 주세요.", RetryHint.RELOAD)
        return runCatching { UUID.fromString(position[4]) }.getOrElse { invalidReconciliationCursor() }
    }
}

/** 배포 범위 밖 공급자 요청이 만들어지지 않도록 앱 설정을 사용한다. */
internal fun MembershipStoreProperties.scopeFor(provider: String): StoreScope = StoreScope(provider, checked().environment, appIdentifier(provider) ?: throw StoreVerificationFailure("PROVIDER_NOT_CONFIGURED"))

/** 지문 계산에서는 같은 바이트가 항상 같은 정렬 키를 생성한다. */
private fun digestText(value: ByteArray): String = Base64.getUrlEncoder().withoutPadding().encodeToString(value)

/** 타인의 결과와 존재하지 않는 결과를 동일하게 숨긴다. */
internal fun reconciliationNotFound(): Nothing = throw ApiFailure(HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND", "구매 복원 기록을 찾을 수 없어요.")

/** 변조되거나 다른 문맥인 페이지 위치는 원문 없이 거절한다. */
internal fun invalidReconciliationCursor(): Nothing = throw ApiFailure(HttpStatus.BAD_REQUEST, "INVALID_CURSOR", "구매 복원 조회 위치를 확인해 주세요.")
