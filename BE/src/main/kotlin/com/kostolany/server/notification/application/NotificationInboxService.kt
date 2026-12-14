package com.kostolany.server.notification.application

import com.kostolany.server.account.application.AccountAccess
import com.kostolany.server.account.application.AccountTransactions
import com.kostolany.server.notification.infrastructure.NotificationRepository
import com.kostolany.server.notification.infrastructure.NotificationTokens
import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.shared.api.RetryHint
import com.kostolany.server.shared.application.AccountMinuteQuota
import com.kostolany.server.shared.application.PageInput
import com.kostolany.server.shared.application.VerifiedIdentity
import com.kostolany.server.shared.application.database
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.TransactionDefinition
import org.springframework.transaction.support.TransactionTemplate
import java.security.MessageDigest
import java.time.Clock
import java.util.UUID

/** 알림 목록·이동 검증의 읽기 스냅샷과 개인 읽음 확정을 조율한다. */
@Service
internal class NotificationInboxService(
    private val accounts: AccountAccess,
    private val accountTransactions: AccountTransactions,
    private val repository: NotificationRepository,
    private val destinations: NotificationDestinations,
    private val tokens: NotificationTokens,
    private val clock: Clock,
    manager: PlatformTransactionManager,
) {
    private val snapshot = TransactionTemplate(manager).apply {
        isReadOnly = true
        isolationLevel = TransactionDefinition.ISOLATION_REPEATABLE_READ
    }
    private val write = TransactionTemplate(manager).apply { timeout = 5 }
    private val reads = AccountMinuteQuota(clock, 120, "잠시 후 알림을 다시 확인해 주세요.")
    private val writes = AccountMinuteQuota(clock, 60, "잠시 후 읽음 상태를 다시 확인해 주세요.")

    /** 본인 페이지와 전체 미읽음을 같은 원본 세대에서 읽고 현재 비공개 대상을 가린다. */
    fun inbox(identity: VerifiedIdentity, input: PageInput): NotificationInbox {
        val (inbox, window) = readSnapshot(identity) { actor ->
            val version = repository.version(actor)
            val cursor = input.cursor?.let { tokens.position(it, actor, version, input.limit) }
            val candidates = repository.page(actor, input.limit, cursor?.first)
            val page = candidates.take(input.limit)
            val visible = destinations.visible(actor, page.map { it.target }.toSet())
            val actors = destinations.actors(page.filter { it.target in visible }.map { it.actor }.toSet())
            val rows = page.map { row ->
                val subject = visible[row.target]
                val shownActor = actors[row.actor]
                val available = subject != null && shownActor != null
                NotificationRow(row.id, row.event, row.occurredAt, row.readAt != null, row.readAt, row.version, if (available) "available" else "unavailable", row.kind, shownActor.takeIf { available }, subject.takeIf { available }, row.target.takeIf { available })
            }
            val count = unread(actor)
            val issuedAt = cursor?.second ?: clock.instant()
            val next = if (candidates.size > input.limit) {
                val last = page.last()
                tokens.cursor(actor, version, input.limit, InboxPosition(last.occurredAt, last.id), issuedAt)
            } else {
                null
            }
            NotificationInbox(actor, version, rows, count, next) to issuedAt.takeIf { cursor != null || next != null }
        }
        window?.let(tokens::requireCursorWindow)
        return inbox
    }

    /** 현재 표시 가능한 목적지만 검증하고 실제 목적지 조회나 읽음에는 손대지 않는다. */
    fun destination(identity: VerifiedIdentity, id: UUID): NotificationDestination = readSnapshot(identity) { actor ->
        val row = repository.owned(actor, id) ?: notificationMissing()
        if (row.target !in destinations.visible(actor, setOf(row.target))) destinationUnavailable()
        NotificationDestination(id, row.target, tokens.proof(actor, identity.sessionId, id, row.target))
    }

    /** 수신자 잠금 순서로 한 번만 읽음 처리하고 원래 적용 결과를 복구한다. */
    fun mark(identity: VerifiedIdentity, id: UUID, operation: UUID, proof: String): NotificationReadResult {
        val actor = database(true) { accounts.require(identity.authSubject).id }
        writes.acquire(actor)
        val fingerprint = tokens.fingerprint(actor, id, proof)
        return database(true) { checkNotNull(write.execute { applyRead(identity, actor, id, operation, proof, fingerprint) }) }
    }

    /** 수신자와 세대 및 알림 행을 잠근 뒤 확정 명령을 proof 재검사보다 먼저 복구한다. */
    private fun applyRead(identity: VerifiedIdentity, actor: UUID, id: UUID, operation: UUID, proof: String, fingerprint: ByteArray): NotificationReadResult {
        if (!accountTransactions.lockActor(actor)) notificationMissing()
        val version = repository.version(actor, lock = true)
        val row = repository.owned(actor, id, lock = true) ?: notificationMissing()
        repository.receipt(actor, operation)?.let {
            if (it.target != id || !MessageDigest.isEqual(it.fingerprint, fingerprint)) {
                throw ApiFailure(HttpStatus.CONFLICT, "OPERATION_CONFLICT", "이미 다른 읽음 요청에 사용한 식별자예요.")
            }
            return NotificationReadResult(operation, it.version, true, current(actor, row, version))
        }
        if (!tokens.verifies(proof, actor, identity.sessionId, id, row.target)) invalidReadProof()
        val now = repository.time()
        if (row.readAt != null) {
            repository.recordReceipt(actor, operation, row, fingerprint, now)
            return NotificationReadResult(operation, row.version, false, current(actor, row, version))
        }
        if (version == NOTIFICATION_VERSION_MAX || row.version == NOTIFICATION_VERSION_MAX) {
            throw ApiFailure(HttpStatus.CONFLICT, "VERSION_EXHAUSTED", "알림 버전을 더 늘릴 수 없어요.")
        }
        repository.mark(actor, row, now)
        repository.advance(actor, version, now)
        val applied = row.copy(readAt = now, version = row.version + 1)
        repository.recordReceipt(actor, operation, applied, fingerprint, now)
        return NotificationReadResult(operation, applied.version, false, current(actor, applied, version + 1))
    }

    /** 이미 확정한 읽음 시각과 현재 전체 미읽음 수를 반환한다. */
    private fun current(actor: UUID, row: NotificationRecord, version: Long): NotificationReadState {
        check(version > 0)
        return NotificationReadState(row.id, row.version, true, checkNotNull(row.readAt), version, unread(actor))
    }

    /** 공개 안전 정수 범위에서 미읽음 수를 확인한다. */
    private fun unread(actor: UUID): Long = repository.unread(actor).also { check(it in 0..NOTIFICATION_VERSION_MAX) }

    /** 권한은 재시도하는 읽기 거래에서 다시 확인하고 계정 요청 예산은 한 번만 차감한다. */
    private fun <T : Any> readSnapshot(identity: VerifiedIdentity, action: (UUID) -> T): T {
        var admittedActor: UUID? = null
        return try {
            database(false) {
                checkNotNull(
                    snapshot.execute {
                        val actor = accounts.require(identity.authSubject).id
                        if (actor != admittedActor) {
                            reads.acquire(actor)
                            admittedActor = actor
                        }
                        action(actor)
                    },
                )
            }
        } catch (failure: ApiFailure) {
            if (failure.code !in setOf("WRITE_RETRY_REQUIRED", "FILTER_UNAVAILABLE")) throw failure
            throw ApiFailure(HttpStatus.SERVICE_UNAVAILABLE, "READ_UNAVAILABLE", "알림을 확인할 수 없어요.", RetryHint.LATER, cause = failure)
        }
    }
}
