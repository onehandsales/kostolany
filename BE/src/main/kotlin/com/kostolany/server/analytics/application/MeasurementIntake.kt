package com.kostolany.server.analytics.application

import com.fasterxml.jackson.databind.ObjectMapper
import com.kostolany.server.account.application.AccountAccess
import com.kostolany.server.account.application.AccountTransactions
import com.kostolany.server.analytics.infrastructure.MeasurementContexts
import com.kostolany.server.analytics.infrastructure.MeasurementReceipt
import com.kostolany.server.analytics.infrastructure.MeasurementReceipts
import com.kostolany.server.content.application.StoryReferences
import com.kostolany.server.reading.application.ReadingQueries
import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.shared.api.RetryHint
import com.kostolany.server.shared.api.queryInvalid
import com.kostolany.server.shared.application.AccountMinuteQuota
import com.kostolany.server.shared.application.VerifiedIdentity
import com.kostolany.server.shared.application.database
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.support.TransactionTemplate
import java.security.MessageDigest
import java.time.Clock
import java.time.temporal.ChronoUnit
import java.util.UUID

/** 순번과 접수 키를 확보한 거래를 함께 되돌린 뒤 중복을 재확인한다. */
private class ReceiptKeyRace : RuntimeException()

/** 접수와 결과 재확인을 조율하며 인정이나 공개 집계를 변경하지 않는다. */
@Service
internal class MeasurementIntake(
    private val accounts: AccountAccess,
    private val locks: AccountTransactions,
    private val stories: StoryReferences,
    private val reading: ReadingQueries,
    private val contexts: MeasurementContexts,
    private val receipts: MeasurementReceipts,
    private val clock: Clock,
    private val json: ObjectMapper,
    manager: PlatformTransactionManager,
) {
    private val transaction = TransactionTemplate(manager)
    private val quota = AccountMinuteQuota(clock, 60, "잠시 후 측정을 다시 제출해 주세요.")

    /** 재전송 결과는 현재 독자에게만 반환하고 거래 내부 재시도는 한 번만 한도를 차감한다. */
    fun submit(identity: VerifiedIdentity?, input: MeasurementObservation): MeasurementResult {
        val reader = identity ?: measurementScopeUnavailable()
        var limited: UUID? = null
        return database(RetryHint.SAME_OPERATION, { it is ReceiptKeyRace }) {
            checkNotNull(
                transaction.execute {
                    val actor = accounts.require(reader.authSubject).id
                    if (limited != actor) {
                        quota.acquire(actor)
                        limited = actor
                    }
                    receive(reader, actor, input)
                },
            )
        }
    }

    /** 새 입력에만 현재 정책·세션·접근을 확인하며 본문 잠금 후 시각을 검사한다. */
    private fun receive(identity: VerifiedIdentity, actor: UUID, input: MeasurementObservation): MeasurementResult {
        val scope = contexts.scope(identity, actor) ?: measurementNotConfigured()
        val stored = receipts.find(input.eventId)
        val policy = contexts.active()
        if (policy == null && (stored == null || !MessageDigest.isEqual(stored.scope, scope))) measurementNotConfigured()
        val claims = contexts.open(input.readerContext, identity, actor) ?: measurementScopeMissing()
        val fingerprint = fingerprint(input)
        if (stored != null) return duplicate(stored, scope, fingerprint, input.eventId)

        checkNotNull(policy)
        if (claims.story != input.storyId || claims.revision != input.revisionId || claims.version != policy.version || !contexts.sameSession(claims, identity, actor)) measurementScopeMissing()
        val reference = stories.find(input.storyId) ?: measurementScopeMissing()
        for (account in setOf(actor, reference.authorId).sortedBy(UUID::toString)) {
            if (!locks.lockActor(account)) measurementScopeMissing()
        }
        if (accounts.require(identity.authSubject).id != actor) measurementScopeMissing()
        receipts.find(input.eventId)?.let { return duplicate(it, scope, fingerprint, input.eventId) }
        val current = reading.measurementSource(actor, input.storyId) ?: measurementScopeMissing()
        val currentPolicy = contexts.active() ?: measurementNotConfigured()
        if (currentPolicy != policy) measurementScopeMissing()
        val now = clock.instant().truncatedTo(ChronoUnit.MILLIS)
        if (current.author != reference.authorId || current.revision != input.revisionId || now < claims.issuedAt || now >= claims.expiresAt) measurementScopeMissing()
        if (input.observedAt < maxOf(claims.issuedAt, current.publishedAt, now.minus(currentPolicy.maximumAge)) ||
            input.observedAt >= claims.expiresAt || input.observedAt > now.plus(currentPolicy.futureTolerance)
        ) {
            queryInvalid("/observedAt")
        }

        val observedDate = input.observedAt.utcDate()
        val sequence = receipts.nextSequence(current.author, observedDate) ?: if (receipts.closed(current.author, observedDate)) {
            measurementScopeMissing()
        } else {
            throw ApiFailure(HttpStatus.SERVICE_UNAVAILABLE, "WRITE_RETRY_REQUIRED", "잠시 후 다시 확인해 주세요.", RetryHint.SAME_OPERATION)
        }
        if (!receipts.insert(input, scope, fingerprint, currentPolicy.version, current.author, sequence, now)) throw ReceiptKeyRace()
        return MeasurementResult(input.eventId, "received")
    }

    /** 다른 독자의 저장 결과를 숨기고 같은 독자의 변경 입력만 충돌로 응답한다. */
    private fun duplicate(receipt: MeasurementReceipt, scope: ByteArray, fingerprint: ByteArray, event: UUID): MeasurementResult {
        if (!MessageDigest.isEqual(receipt.scope, scope)) measurementScopeMissing()
        if (!MessageDigest.isEqual(receipt.fingerprint, fingerprint)) throw ApiFailure(HttpStatus.CONFLICT, "MEASUREMENT_CONFLICT", "이미 사용한 측정 입력 식별자예요.")
        return MeasurementResult(event, "duplicate")
    }

    /** 필드 순서와 UUID 표시 차이를 제거하고 문맥을 포함한 입력 전체를 해시에 결속한다. */
    private fun fingerprint(input: MeasurementObservation): ByteArray = MessageDigest.getInstance("SHA-256").digest(
        json.writeValueAsBytes(
            listOf(
                "measurement-input-v1", input.eventId, input.readerContext, input.storyId, input.revisionId,
                input.observedAt, input.visitId, input.sequence, input.evidence.visibleMillis, input.evidence.foreground, input.evidence.bodyPresented,
            ),
        ),
    )
}
