package com.kostolany.server.assets.application

import com.kostolany.server.assets.infrastructure.AssetPreparationRepository
import com.kostolany.server.assets.infrastructure.UnsplashPreparationRepository
import com.kostolany.server.assets.infrastructure.UnsplashPreparationWork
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
import java.time.Duration
import java.time.Instant
import java.util.UUID

internal const val UNSPLASH_MAX_ATTEMPTS = 5
internal val unsplashRetrySeconds = listOf(1L, 5L, 30L, 300L)
private const val MAX_VERSION = 9007199254740991L

/** 단일 선택 사진의 공개 메타데이터만 확인하는 공급자 경계다. */
internal interface UnsplashPhotoDetails {
    val configured: Boolean

    /** 서버가 접수한 식별자로 최신 메타데이터를 확인한다. */
    fun details(id: String): UnsplashPhoto
}

/** 외부 HTTP와 분리된 준비 거래에서 임대와 자산 결과의 소유권을 통제한다. */
@Service
internal class UnsplashPreparation(
    private val accounts: AssetActorAccess,
    private val clock: AssetPreparationRepository,
    private val rows: UnsplashPreparationRepository,
    manager: PlatformTransactionManager,
) {
    private val transactions = TransactionTemplate(manager)
    private val logger = LoggerFactory.getLogger(javaClass)

    /** 로컬 업로드를 제외한 외부 사진 준비 후보를 조회한다. */
    fun due(configured: Boolean): List<UnsplashWorkKey> = database(false) {
        if (configured) rows.due() else rows.expired()
    }

    /** 준비가 만료됐으면 종결하고 처리 가능한 작업에만 새 임대를 부여한다. */
    fun claim(key: UnsplashWorkKey, configured: Boolean): UnsplashPreparationWork? = locked(key) { row, now ->
        if (!now.isBefore(row.deadline)) {
            finish(row, null, "PREPARATION_EXPIRED")
            return@locked null
        }
        if (!configured || row.next?.isAfter(now) != false || row.until?.isAfter(now) == true) return@locked null
        if (row.attempts >= UNSPLASH_MAX_ATTEMPTS) {
            stall(row, now)
            return@locked null
        }
        val token = UUID.randomUUID()
        val until = minOf(now.plusSeconds(30), row.deadline)
        rows.claim(key.id, token, until)
        row.copy(token = token, until = until, attempts = row.attempts + 1)
    }

    /** 선택과 동일한 사진만 현재 임대가 유효한 동안 반영한다. */
    fun ready(claim: UnsplashPreparationWork, photo: UnsplashPhoto) {
        locked(claim.key, claim.token) { row, _ -> finish(row, photo, null) }
    }

    /** 최초 기한과 시도 예산을 유지하면서 일시 장애 또는 검증 실패를 기록한다. */
    fun fail(claim: UnsplashPreparationWork, failure: ApiFailure) {
        locked(claim.key, claim.token) { row, now ->
            when {
                !now.isBefore(row.deadline) -> finish(row, null, "PREPARATION_EXPIRED")
                failure.status.value() !in setOf(429, 503) -> finish(row, null, failure.code)
                row.attempts >= UNSPLASH_MAX_ATTEMPTS -> stall(row, now)
                else -> {
                    val delay = maxOf(unsplashRetrySeconds[row.attempts - 1], failure.retryAfterSeconds ?: 0)
                    val remaining = Duration.between(now, row.deadline).seconds
                    val next = if (delay > remaining) row.deadline else now.plusSeconds(delay)
                    rows.retry(row.key.id, failure.code, now, next)
                }
            }
        }
    }

    /** 시도 소진은 선택 기록을 보존하고 자동 재전송 없이 안전하게 경보한다. */
    private fun stall(row: UnsplashPreparationWork, now: Instant) {
        rows.retry(row.key.id, "PREPARATION_STALLED", now, null)
        logger.warn("Unsplash preparation={} attempts={} code=PREPARATION_STALLED", row.key.id, row.attempts)
    }

    /** 자산 잠금 뒤 다시 읽은 DB 시각으로 기한과 임대를 판정한다. */
    private fun finish(row: UnsplashPreparationWork, photo: UnsplashPhoto?, error: String?) {
        val assetVersion = rows.lockAsset(row) ?: return
        if (assetVersion >= MAX_VERSION) return
        val at = clock.now()
        if (!at.isBefore(row.deadline)) {
            rows.finish(row, at, null, "PREPARATION_EXPIRED")
        } else if (row.until?.isAfter(at) == true) {
            rows.finish(row, at, photo, error)
        }
    }

    /** 소유자와 준비 순서로 잠그고 다른 실행의 결과 반영을 차단한다. */
    private fun <T> locked(key: UnsplashWorkKey, token: UUID? = null, action: (UnsplashPreparationWork, Instant) -> T?): T? = database(true) {
        transactions.execute {
            if (!accounts.lockActor(key.actor)) return@execute null
            val row = rows.lock(key) ?: return@execute null
            if (row.version >= MAX_VERSION) return@execute null
            val now = clock.now()
            if (token != null && (row.token != token || (now.isBefore(row.deadline) && row.until?.isAfter(now) != true))) return@execute null
            action(row, now)
        }
    }
}

/** 전용 공급자 조회를 DB 거래 밖에서 실행하고 현재 임대의 결과를 확정한다. */
@Component
internal class UnsplashPreparationWorker(private val preparation: UnsplashPreparation, private val photos: UnsplashPhotoDetails) {
    private val logger = LoggerFactory.getLogger(javaClass)

    /** 다음 외부 준비를 처리하며 미설정 시에도 이미 경과한 작업은 종결할 수 있다. */
    fun runOnce(): Boolean {
        val configured = photos.configured
        val claim = preparation.due(configured).firstNotNullOfOrNull { claim(it, configured) } ?: return false
        val verified = try {
            if (claim.selectedId != claim.providerId) invalidImageProviderResponse()
            photos.details(claim.providerId)
        } catch (failure: ApiFailure) {
            preparation.fail(claim, failure)
            return true
        }
        preparation.ready(claim, verified)
        return true
    }

    /** 해당 후보의 임대 거래가 실패하면 외부 조회 없이 다음 후보를 검사한다. */
    private fun claim(key: UnsplashWorkKey, configured: Boolean): UnsplashPreparationWork? = try {
        preparation.claim(key, configured)
    } catch (failure: ApiFailure) {
        logger.warn("Unsplash preparation claim preparation={} code={}", key.id, failure.code)
        null
    }
}

/** 기존 사진 작업 실행 설정으로 외부 사진 준비를 주기적으로 처리한다. */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
@ConditionalOnProperty(name = ["app.asset-verification.scheduled", "app.asset-verification.unsplash-scheduled"], matchIfMissing = true)
internal class UnsplashPreparationSchedule(private val worker: UnsplashPreparationWorker) {
    private val logger = LoggerFactory.getLogger(javaClass)

    /** 전용 HTTP 호출이 끝난 뒤 다음 준비 주기를 연다. */
    @Scheduled(fixedDelay = 1000)
    fun poll() {
        try {
            worker.runOnce()
        } catch (failure: ApiFailure) {
            logger.warn("Unsplash preparation transaction: {}", failure.code)
        }
    }
}
