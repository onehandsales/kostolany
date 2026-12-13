package com.kostolany.server.assets.application

import com.kostolany.server.assets.infrastructure.AssetPreparationRepository
import com.kostolany.server.assets.infrastructure.UnsplashUsageRepository
import com.kostolany.server.assets.infrastructure.UnsplashUsageRow
import com.kostolany.server.assets.infrastructure.UnsplashWorkKey
import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.shared.application.database
import org.slf4j.LoggerFactory
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.context.annotation.Configuration
import org.springframework.scheduling.annotation.EnableScheduling
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component
import org.springframework.stereotype.Service
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.support.TransactionTemplate
import java.time.Instant
import java.util.UUID
import java.util.concurrent.ConcurrentLinkedQueue

private const val EVENT_TTL = 30 * 86400L
private const val CONFIRMATION_BACKLOG_LIMIT = 16

/** 외부 호출에 필요한 한 준비의 기록 토큰과 검증 대상 주소다. */
internal data class UnsplashUsageClaim(val key: UnsplashWorkKey, val token: UUID, val providerId: String, val selectedId: String?, val location: String?)

/** 사용 기록 전송 결과와 미전송 입증 여부를 DB 전이와 분리한다. */
internal sealed interface UnsplashUsageResult {
    /** 확인한 최종 HTTP 200이다. */
    data object Accepted : UnsplashUsageResult

    /** 연결 수립 실패처럼 요청을 쓰기 전 발생한 장애다. */
    data object NotSent : UnsplashUsageResult

    /** 공급자 결과를 확정할 근거가 부족한 장애다. */
    data class Unknown(val code: String) : UnsplashUsageResult

    /** 명확한 거절이나 보존된 주소의 검증 실패다. */
    data class Blocked(val code: String, val retryAfter: Long? = null) : UnsplashUsageResult
}

/** 자동 재실행을 사용하지 않는 선택 기록 전송 경계다. */
internal interface UnsplashUsageTransport {
    val configured: Boolean

    /** 현재 하나의 전송 결과만 반환하고 사진 바이트를 내려받지 않는다. */
    fun send(claim: UnsplashUsageClaim): UnsplashUsageResult
}

/** 선택 기록의 개별 DB 전이를 소유하고 외부 효과 이전에 token을 확정한다. */
@Service
internal class UnsplashUsage(
    private val accounts: AssetActorAccess,
    private val clock: AssetPreparationRepository,
    private val rows: UnsplashUsageRepository,
    manager: PlatformTransactionManager,
) {
    private val transactions = TransactionTemplate(manager)

    /** 기한에 도달한 전송 후보를 읽고 각 행의 현재 소유권을 다시 판단한다. */
    fun due(): List<UnsplashWorkKey> = database(false, rows::due)

    /** 전송 효과를 만들지 않는 회수와 자료 정리 후보를 조회한다. */
    fun maintenance(): List<UnsplashWorkKey> = database(false, rows::maintenance)

    /** 커밋된 한 시도에만 발송 권한을 부여한다. */
    fun claim(key: UnsplashWorkKey): UnsplashUsageClaim? = locked(key) { row, now ->
        if (row.state != "pending" || row.next?.isAfter(now) != false || row.attempts >= UNSPLASH_MAX_ATTEMPTS || pendingExpired(row, now)) return@locked null
        val token = UUID.randomUUID()
        rows.claim(key.id, token, now)
        UnsplashUsageClaim(key, token, row.providerId, row.selectedId, row.location)
    }

    /** 같은 token의 발송 결과만 저장하고 지연된 수신 성공의 예외를 다룬다. */
    fun complete(claim: UnsplashUsageClaim, result: UnsplashUsageResult): String? = locked(claim.key) { row, now ->
        if (row.token != claim.token || row.closed || row.purged) return@locked null
        if (row.state != "sending" && !(row.state == "unknown" && result == UnsplashUsageResult.Accepted)) return@locked null
        when (result) {
            UnsplashUsageResult.Accepted -> {
                rows.result(row, "sent", null, now)
                null
            }
            UnsplashUsageResult.NotSent -> {
                if (row.attempts >= UNSPLASH_MAX_ATTEMPTS) {
                    rows.result(row, "blocked", "EVENT_RETRY_EXHAUSTED", now)
                    "EVENT_RETRY_EXHAUSTED"
                } else {
                    rows.result(row, "pending", "EVENT_NOT_SENT", now, now.plusSeconds(unsplashRetrySeconds[row.attempts - 1]))
                    null
                }
            }
            is UnsplashUsageResult.Unknown -> {
                rows.result(row, "unknown", result.code, now)
                result.code
            }
            is UnsplashUsageResult.Blocked -> {
                val allowed = result.retryAfter?.takeIf { it <= 200000L * 365 * 86400 }?.let(now::plusSeconds)
                rows.result(row, "blocked", result.code, now, allowed)
                result.code
            }
        }
    }

    /** 만료된 실행을 재발송 없이 회수하고 준비가 종결된 기록만 정리한다. */
    fun maintain(key: UnsplashWorkKey): String? = locked(key) { row, now ->
        when {
            pendingExpired(row, now) -> {
                rows.result(row, "blocked", "EVENT_DISPATCH_EXPIRED", now)
                "EVENT_DISPATCH_EXPIRED"
            }
            row.state == "sending" && row.started?.plusSeconds(30)?.isAfter(now) == false -> {
                rows.result(row, "unknown", "EVENT_SENDER_LOST", now)
                "EVENT_SENDER_LOST"
            }
            row.preparationTerminal && !row.closed && !row.purged && pastRetention(row, now) -> {
                rows.purge(row, now)
                null
            }
            else -> null
        }
    }

    /** 오래 중단된 미발송 기록에는 새 외부 호출을 부여하지 않는다. */
    private fun pendingExpired(row: UnsplashUsageRow, now: Instant): Boolean = row.state == "pending" && !row.created.plusSeconds(EVENT_TTL).isAfter(now)

    /** 성공과 확인 불가 종결에 각각 원본의 보존 시점을 적용한다. */
    private fun pastRetention(row: UnsplashUsageRow, now: Instant): Boolean {
        val start = when (row.state) {
            "sent" -> row.completed
            "unknown", "blocked" -> row.firstFailure
            else -> null
        }
        return start?.plusSeconds(EVENT_TTL)?.isAfter(now) == false
    }

    /** 행위자와 준비를 차례로 잠근 뒤 DB 처리 시각을 읽는다. */
    private fun <T> locked(key: UnsplashWorkKey, action: (UnsplashUsageRow, Instant) -> T?): T? = database(true) {
        transactions.execute {
            if (!accounts.lockActor(key.actor)) return@execute null
            val row = rows.lock(key) ?: return@execute null
            action(row, clock.now())
        }
    }
}

/** 외부 전송과 결과 기록을 분리해 DB 지연이 추가 전송을 만들지 않도록 한다. */
@Component
internal class UnsplashUsageWorker(private val usage: UnsplashUsage, private val transport: UnsplashUsageTransport) {
    private val logger = LoggerFactory.getLogger(javaClass)
    private val confirmations = ConcurrentLinkedQueue<Pair<UnsplashUsageClaim, UnsplashUsageResult>>()

    /** 확인 실패 한 건이 다른 발송을 막지 않되 미확정 결과가 쌓이면 신규 전송을 늦춘다. */
    fun runOnce(): Boolean {
        val previous = confirmations.poll()
        if (previous != null && confirm(previous)) return true
        if (!transport.configured || confirmations.size >= CONFIRMATION_BACKLOG_LIMIT) return previous != null
        val claim = usage.due().firstNotNullOfOrNull(::claim) ?: return previous != null
        confirm(claim to transport.send(claim))
        return true
    }

    /** 외부 요청을 재전송하지 않고 DB에서 회수 및 보존 판정을 진행한다. */
    fun maintain() {
        usage.maintenance().forEach(::maintain)
    }

    /** 해당 후보의 발송 권한이 커밋됐다고 확인하지 못하면 다음 후보를 검사한다. */
    private fun claim(key: UnsplashWorkKey): UnsplashUsageClaim? = try {
        usage.claim(key)
    } catch (failure: ApiFailure) {
        report(key, failure.code)
        null
    }

    /** 회수 거래의 실패를 기록하고 다른 독립 기록의 보존 판정을 계속한다. */
    private fun maintain(key: UnsplashWorkKey) {
        try {
            usage.maintain(key)?.let { report(key, it) }
        } catch (failure: ApiFailure) {
            report(key, failure.code)
        }
    }

    /** DB 장애 뒤 이미 받은 결과와 동일 token만 다음 실행에 넘긴다. */
    private fun confirm(delivery: Pair<UnsplashUsageClaim, UnsplashUsageResult>): Boolean {
        val (claim, result) = delivery
        try {
            usage.complete(claim, result)?.let { report(claim.key, it) }
            return true
        } catch (failure: ApiFailure) {
            confirmations.add(delivery)
            report(claim.key, failure.code)
            return false
        }
    }

    /** 호출 위치나 자격 증명 없이 준비 식별자와 안전한 분류만 남긴다. */
    private fun report(key: UnsplashWorkKey, code: String) {
        logger.warn("Unsplash usage event preparation={} code={}", key.id, code)
    }
}

/** 선택 사용 기록과 자료 정리의 실행 주기를 제공한다. */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
@ConditionalOnProperty(name = ["app.asset-verification.scheduled", "app.asset-verification.unsplash-scheduled"], matchIfMissing = true)
internal class UnsplashUsageSchedule(private val worker: UnsplashUsageWorker) {
    private val logger = LoggerFactory.getLogger(javaClass)

    /** 한 번의 발송 작업을 실행하고 거래 실패를 발송 주기에 남긴다. */
    @Scheduled(fixedDelay = 1000)
    fun poll() {
        try {
            worker.runOnce()
        } catch (failure: ApiFailure) {
            logger.warn("Unsplash usage dispatch transaction: {}", failure.code)
        }
    }

    /** 발송 거래의 결과와 독립적으로 회수와 증거 정리를 예약한다. */
    @Scheduled(fixedDelay = 1000)
    fun maintain() {
        try {
            worker.maintain()
        } catch (failure: ApiFailure) {
            logger.warn("Unsplash usage maintenance transaction: {}", failure.code)
        }
    }
}
