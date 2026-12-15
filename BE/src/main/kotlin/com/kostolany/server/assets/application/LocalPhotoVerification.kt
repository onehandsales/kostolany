package com.kostolany.server.assets.application

import com.kostolany.server.assets.infrastructure.AssetPreparationRepository
import com.kostolany.server.assets.infrastructure.LocalPhotoWork
import com.kostolany.server.assets.infrastructure.LocalPhotoWorkKey
import com.kostolany.server.assets.infrastructure.LocalPhotoWorkRepository
import com.kostolany.server.assets.infrastructure.ReservedPhoto
import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.shared.application.database
import jakarta.annotation.PreDestroy
import org.slf4j.LoggerFactory
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.context.annotation.Configuration
import org.springframework.scheduling.annotation.EnableScheduling
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component
import org.springframework.stereotype.Service
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.support.TransactionTemplate
import java.security.MessageDigest
import java.time.Instant
import java.util.HexFormat
import java.util.UUID
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

internal const val LOCAL_PHOTO_BYTES = 6 * 1024 * 1024
private const val LEASE_SECONDS = 30L
private const val HEARTBEAT_SECONDS = 5L
private const val MAX_ATTEMPTS = 5
private const val MAX_VERSION = 9007199254740991L
private val retrySeconds = listOf(1L, 5L, 30L, 300L)

/** 검증된 최종 바이트와 그 바이트에서 확정한 메타데이터다. */
internal data class FinalPhoto(val bytes: ByteArray, val file: AssetPreparationInput.File, val hash: ByteArray)

/** 서버가 지정한 전용 사진 객체의 위치다. */
internal data class PhotoObject(val bucket: String, val path: String)

/** 사진 검증에 실패했을 때 외부로 내보낼 코드의 범위를 제한한다. */
internal class LocalPhotoFailure(val code: String, val retry: Boolean = false) : RuntimeException()

/** 지정된 사진 객체를 읽고 한 번만 쓰는 저장소의 경계다. */
internal interface LocalPhotoStorage {
    val finalBucket: String
    val configured: Boolean

    /** 공급자의 확인된 부재는 널로 반환한다. */
    fun read(target: PhotoObject): ByteArray?

    /** 이미 존재하는 key는 그대로 두고 호출자에게 실제 바이트 대조를 맡긴다. */
    fun create(target: PhotoObject, photo: FinalPhoto): Boolean
}

/** 저장 기록과 현재 임대에 따라 실제 사진을 검증한다. */
internal interface LocalPhotoDecoder {
    /** 신규 입력을 검증해 최종 바이트를 만들고 복구 입력은 검증 뒤 원문을 유지한다. */
    fun validate(declared: AssetPreparationInput.File, declaredHash: ByteArray, recoveryHash: ByteArray?, bytes: ByteArray): FinalPhoto

    /** 외부에 이미 저장된 예약 객체의 내용을 다시 확인한다. */
    fun validateReserved(declared: AssetPreparationInput.File, expectedHash: ByteArray, recovering: Boolean, bytes: ByteArray): FinalPhoto
}

/** 짧은 DB 거래에서 작업 소유권과 결과를 조율한다. */
@Service
internal class LocalPhotoVerification(
    private val accounts: AssetActorAccess,
    private val preparations: AssetPreparationRepository,
    private val work: LocalPhotoWorkRepository,
    manager: PlatformTransactionManager,
) {
    private val transactions = TransactionTemplate(manager)
    private val logger = LoggerFactory.getLogger(javaClass)

    /** 실행 후보는 잠금 없이 읽고 개별 거래에서 조건을 재검사한다. */
    fun due(): List<LocalPhotoWorkKey> = database(false, work::due)

    /** 살아 있는 작업 임대는 건드리지 않고 만료 작업만 회수한다. */
    fun claim(key: LocalPhotoWorkKey): LocalPhotoWork? = locked(key) { row, now ->
        val next = row.nextAt
        val lease = row.leaseUntil
        if (next == null || now.isBefore(next) || (lease != null && now.isBefore(lease))) return@locked null
        if (row.attempts >= MAX_ATTEMPTS) {
            stall(row, now)
            return@locked null
        }
        val token = UUID.randomUUID()
        val until = minOf(now.plusSeconds(LEASE_SECONDS), row.deadline)
        work.claim(key.id, token, until)
        row.copy(token = token, leaseUntil = until, attempts = row.attempts + 1)
    }

    /** 같은 살아 있는 임대만 마감 전에 연장한다. */
    fun renew(claim: LocalPhotoWork): Boolean = locked(claim.key, claim.token) { row, now ->
        work.renew(claim.key.id, minOf(now.plusSeconds(LEASE_SECONDS), row.deadline))
        true
    } ?: false

    /** 같은 바이트가 결정한 최초 위치만 외부 저장에 사용할 수 있게 한다. */
    fun reserve(claim: LocalPhotoWork, bucket: String, photo: FinalPhoto): ReservedPhoto? = locked(claim.key, claim.token) { row, _ ->
        val extension = when (photo.file.mimeType) {
            "image/jpeg" -> "jpg"
            "image/png" -> "png"
            "image/webp" -> "webp"
            else -> error("Unsupported final MIME")
        }
        val hash = HexFormat.of().formatHex(photo.hash)
        val existing = row.reserved
        if (existing != null) {
            if (existing.target.path != "final/${row.key.id}/${row.transformVersion}/$hash.$extension" || !MessageDigest.isEqual(existing.hash, photo.hash)) {
                throw LocalPhotoFailure("TRANSFORM_RESULT_CONFLICT")
            }
            return@locked existing
        }
        val reserved = ReservedPhoto(PhotoObject(bucket, "final/${row.key.id}/${row.transformVersion}/$hash.$extension"), photo.hash)
        work.reserve(row.key.id, reserved)
        reserved
    }

    /** 현재 임대를 보유한 작업의 검증 결과만 자산에 반영한다. */
    fun ready(claim: LocalPhotoWork, photo: FinalPhoto) {
        locked(claim.key, claim.token) { row, _ ->
            check(MessageDigest.isEqual(checkNotNull(row.reserved).hash, photo.hash))
            finish(row, photo = photo)
        }
    }

    /** 재시도 횟수와 기한을 관리하고 영구 검증 오류를 원자적으로 확정한다. */
    fun fail(claim: LocalPhotoWork, failure: LocalPhotoFailure) {
        locked(claim.key, claim.token) { row, now ->
            when {
                !failure.retry -> finish(row, error = failure.code)
                row.attempts == MAX_ATTEMPTS -> stall(row, now)
                else -> work.retry(row.key.id, now, minOf(now.plusSeconds(retrySeconds[row.attempts - 1]), row.deadline), failure.code)
            }
        }
    }

    /** 소진된 준비는 보호와 원본을 유지하고 재처리 대상을 비밀 없는 경보로 남긴다. */
    private fun stall(row: LocalPhotoWork, now: Instant) {
        work.retry(row.key.id, now, null, "PREPARATION_STALLED")
        logger.warn("Local photo preparation={} attempts={} code=PREPARATION_STALLED", row.key.id, row.attempts)
    }

    /** 원본 자산까지 잠근 뒤 기준 시각과 현재 임대의 유효성을 확인한다. */
    private fun finish(row: LocalPhotoWork, photo: FinalPhoto? = null, error: String? = null) {
        check(work.lockAsset(row.asset) < MAX_VERSION)
        val at = preparations.now()
        if (!at.isBefore(row.deadline)) {
            work.finish(row, at, "PREPARATION_EXPIRED", null)
        } else if (row.leaseUntil?.let(at::isBefore) != false) {
            work.finish(row, at, error, photo)
        }
    }

    /** 행위자와 준비 순으로 잠그고 처리 권한이 살아 있는 경우에만 동작을 실행한다. */
    private fun <T> locked(key: LocalPhotoWorkKey, token: UUID? = null, action: (LocalPhotoWork, Instant) -> T?): T? = database(true) {
        transactions.execute {
            if (!accounts.lockActor(key.actor)) return@execute null
            val row = work.lock(key) ?: return@execute null
            if (row.state != "verifying" || row.version >= MAX_VERSION) return@execute null
            val now = preparations.now()
            if (token != null && (row.token != token || row.leaseUntil?.let(now::isBefore) != true)) return@execute null
            if (!now.isBefore(row.deadline)) {
                finish(row, error = "PREPARATION_EXPIRED")
                return@execute null
            }
            action(row, now)
        }
    }
}

/** DB 잠금 밖에서 로컬 사진을 읽고 처리하며 외부 저장의 늦은 결과를 분리한다. */
@Component
internal class LocalPhotoVerificationWorker(
    private val verification: LocalPhotoVerification,
    private val storage: LocalPhotoStorage,
    private val decoder: LocalPhotoDecoder,
) {
    private val logger = LoggerFactory.getLogger(javaClass)
    private val heartbeat = Executors.newSingleThreadScheduledExecutor()

    /** 사용 가능한 한 작업을 실행하고 지연 중에도 현재 임대의 소유권을 확인한다. */
    fun runOnce(): Boolean {
        if (!storage.configured) return false
        val claim = verification.due().firstNotNullOfOrNull(::claim) ?: return false
        val ticker = heartbeat.scheduleWithFixedDelay({ renew(claim) }, HEARTBEAT_SECONDS, HEARTBEAT_SECONDS, TimeUnit.SECONDS)
        try {
            process(claim)
        } catch (failure: LocalPhotoFailure) {
            verification.fail(claim, failure)
        } finally {
            ticker.cancel(false)
        }
        return true
    }

    /** 한 후보의 거래가 실패하면 rollback 뒤 다음 후보를 별도 거래에서 검사한다. */
    private fun claim(key: LocalPhotoWorkKey): LocalPhotoWork? = try {
        verification.claim(key)
    } catch (failure: ApiFailure) {
        logger.warn("Local photo claim preparation={} code={}", key.id, failure.code)
        null
    }

    /** 최종 객체 재확인이나 신규 변환을 수행하고 현재 임대의 결과만 확정한다. */
    private fun process(claim: LocalPhotoWork) {
        val reserved = claim.reserved
        if (reserved != null) {
            val existing = storage.read(reserved.target)
            if (existing != null) {
                val validated = decoder.validateReserved(claim.declared, reserved.hash, claim.recoveredHash != null, existing)
                verification.ready(claim, validated)
                return
            }
        }
        val bytes = storage.read(claim.source) ?: throw LocalPhotoFailure("UPLOAD_NOT_OBSERVED", retry = true)
        val photo = decoder.validate(claim.declared, claim.declaredHash, claim.recoveredHash, bytes)
        val destination = verification.reserve(claim, storage.finalBucket, photo) ?: return
        if (!storage.create(destination.target, photo)) {
            if (!verification.renew(claim)) return
            val existing = storage.read(destination.target) ?: throw LocalPhotoFailure("PROVIDER_UNAVAILABLE", retry = true)
            if (!MessageDigest.isEqual(photo.hash, MessageDigest.getInstance("SHA-256").digest(existing))) {
                throw LocalPhotoFailure("TRANSFORM_RESULT_CONFLICT")
            }
        }
        verification.ready(claim, photo)
    }

    /** 일시적인 DB 장애는 다음 임대 검사에서 다시 판단할 수 있게 안전한 코드만 기록한다. */
    private fun renew(claim: LocalPhotoWork) {
        try {
            verification.renew(claim)
        } catch (failure: ApiFailure) {
            logger.warn("Local photo worker heartbeat: {}", failure.code)
        }
    }

    /** 종료할 때 임대 갱신 스레드를 정리한다. */
    @PreDestroy
    fun close() {
        heartbeat.shutdownNow()
    }
}

/** 자동 검증 주기를 설정하고 임대 처리만 실행한다. */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
@ConditionalOnProperty(name = ["app.asset-verification.scheduled"], matchIfMissing = true)
internal class LocalPhotoVerificationSchedule(private val worker: LocalPhotoVerificationWorker) {
    private val logger = LoggerFactory.getLogger(javaClass)

    /** 외부 저장소가 구성된 경우에만 다음 로컬 작업을 처리한다. */
    @Scheduled(fixedDelay = 1000)
    fun poll() {
        try {
            worker.runOnce()
        } catch (failure: ApiFailure) {
            logger.warn("Local photo worker transaction: {}", failure.code)
        }
    }
}
