package com.kostolany.server.assets.application

import com.fasterxml.jackson.databind.ObjectMapper
import com.kostolany.server.assets.infrastructure.AssetPreparationRepository
import com.kostolany.server.assets.infrastructure.StoredPreparation
import com.kostolany.server.assets.infrastructure.UnsplashCapabilities
import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.shared.api.FieldError
import com.kostolany.server.shared.api.RetryHint
import com.kostolany.server.shared.application.AccountMinuteQuota
import com.kostolany.server.shared.application.database
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.support.TransactionTemplate
import java.security.MessageDigest
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.util.UUID

/** 자산 준비에 고정하는 입력으로 파일 바이트와 외부 경로는 받지 않는다. */
class AssetPreparationInput(
    val operationId: UUID,
    val purpose: String,
    val origin: String,
    val file: File?,
    val selectionToken: String?,
    val recoveryOfAssetId: UUID?,
) {
    /** 업로드 검증 전에 확인할 로컬 파일의 선언값이다. */
    data class File(val mimeType: String, val byteSize: Long, val width: Long, val height: Long)

    /** 지원하는 목적과 출처별 배타적 입력만 명령 지문으로 넘긴다. */
    internal fun validate() {
        if (purpose !in setOf("editor", "profile")) preparationValidation("/purpose")
        when (origin) {
            "unsplash" -> {
                if (purpose != "editor") preparationValidation("/purpose")
                if (file != null) preparationValidation("/file")
                if (recoveryOfAssetId != null) preparationValidation("/recoveryOfAssetId")
                if (selectionToken == null || selectionToken.length !in 1..8192 || selectionToken.any { it.code !in 1..127 }) preparationValidation("/selectionToken")
            }
            "camera", "library" -> {
                if (selectionToken != null) preparationValidation("/selectionToken")
                val declared = file ?: preparationValidation("/file")
                if (declared.mimeType !in setOf("image/jpeg", "image/png", "image/webp")) preparationValidation("/file/mimeType")
                if (declared.byteSize !in 1..6291456) preparationValidation("/file/byteSize")
                if (declared.width !in 1..8192) preparationValidation("/file/width")
                if (declared.height !in 1..8192) preparationValidation("/file/height")
                if (declared.width * declared.height > 16000000) preparationValidation("/file")
            }
            else -> preparationValidation("/origin")
        }
    }
}

/** 준비 성공 이력과 현재 파일 가용성을 함께 반환한다. */
data class AssetPreparation(
    val preparationId: UUID,
    val operationId: UUID,
    val confirmationOperationId: UUID?,
    val assetId: UUID,
    val purpose: String,
    val state: String,
    val version: Long,
    val assetAvailability: String,
    val asset: PreparedAssetMetadata?,
    val errorCode: String?,
    val retryAt: Instant?,
    val protection: String,
    val deadlineAt: Instant,
    val protectionExpiresAt: Instant,
)

/** 현재 사용할 수 있는 검증된 자산의 공개 metadata만 반환한다. */
data class PreparedAssetMetadata(
    val assetId: UUID,
    val version: Long,
    val state: String,
    val purpose: String,
    val origin: String,
    val width: Long,
    val height: Long,
    val mimeType: String?,
    val byteSize: Long?,
    val sha256: String?,
    val description: String,
    val credit: String,
    val attribution: AssetAttribution?,
)

/** 한 준비 경로에 쓰기만 허용하는 단기 권한이며 DB에 저장하지 않는다. */
class UploadCapability(val adapter: String, val bucket: String, val path: String, val token: String, val expiresAt: Instant, val upsert: Boolean)

/** 재확인 여부와 현재 발급 가능한 업로드 권한을 구분한다. */
data class AssetPreparationResult(val preparation: AssetPreparation, val upload: UploadCapability?, val replayed: Boolean)

/** 저장 위치는 서버가 정하고 서명 공급자는 정해진 한 경로의 토큰만 반환한다. */
interface StorageUploadSigner {
    val bucket: String

    /** 외부 처리 예산 안에 덮어쓰기 금지 권한을 요청한다. */
    fun sign(bucket: String, path: String, budget: Duration): String
}

/** 커밋한 준비와 외부 서명에 사용할 기한을 결속한다. */
private data class AcceptedPreparation(val result: AssetPreparationResult, val bucket: String? = null, val path: String? = null, val expiresAt: Instant? = null)

/** 자산과 명령을 먼저 확정하고 외부 응답을 기다리는 동안 DB 연결과 잠금을 보유하지 않는다. */
@Service
class AssetPreparations(
    private val accounts: AssetActorAccess,
    private val repository: AssetPreparationRepository,
    private val selections: UnsplashCapabilities,
    private val signer: StorageUploadSigner,
    private val mapper: ObjectMapper,
    manager: PlatformTransactionManager,
    clock: Clock,
) {
    private val transactions = TransactionTemplate(manager)
    private val quota = AccountMinuteQuota(clock, 10, "잠시 후 사진을 다시 준비해 주세요.")

    /** 성공 재확인에서는 이전 접수 증거를 사용하고 필요한 현재 권한만 새로 발급한다. */
    fun prepare(subject: UUID, input: AssetPreparationInput): AssetPreparationResult {
        input.validate()
        val actor = database(false) { accounts.require(subject) }
        quota.acquire(actor)
        val fingerprint = fingerprint(input)
        val started = System.nanoTime()
        val accepted = database(true) {
            checkNotNull(
                transactions.execute {
                    check(accounts.require(subject, lock = true) == actor)
                    val existing = repository.find(actor, input.operationId, lock = true)
                    if (existing != null && !MessageDigest.isEqual(existing.fingerprint, fingerprint)) {
                        throw ApiFailure(HttpStatus.CONFLICT, "OPERATION_CONFLICT", "이미 사용한 요청 식별자예요.")
                    }
                    val row = existing ?: create(actor, input, fingerprint)
                    reserve(row, existing != null)
                },
            )
        }
        val expiresAt = accepted.expiresAt ?: return accepted.result
        val path = checkNotNull(accepted.path)
        val bucket = checkNotNull(accepted.bucket)
        val budget = Duration.ofSeconds(UPLOAD_SIGNING_BUDGET_SECONDS).minusNanos(System.nanoTime() - started)
        if (budget.isZero || budget.isNegative) preparationProviderFailure(HttpStatus.SERVICE_UNAVAILABLE, "PROVIDER_UNAVAILABLE")
        val token = signer.sign(bucket, path, budget)
        val current = checkNotNull(database(RetryHint.CHECK_OPERATION) { repository.find(actor, input.operationId) }).preparation
        val upload = if (current.state == "awaiting_upload" && current.version == accepted.result.preparation.version) {
            UploadCapability("supabaseSignedUpload", bucket, path, token, expiresAt, false)
        } else {
            null
        }
        return accepted.result.copy(preparation = current, upload = upload)
    }

    /** 고정한 순서로 입력을 해시하여 DTO가 달라져도 기존 명령의 지문을 보존한다. */
    private fun fingerprint(input: AssetPreparationInput): ByteArray {
        val file = input.file
        val fields = listOf("asset-preparation-v1", input.purpose, input.origin, input.recoveryOfAssetId, file?.mimeType, file?.byteSize, file?.width, file?.height, input.selectionToken)
        return MessageDigest.getInstance("SHA-256").digest(mapper.writeValueAsBytes(fields))
    }

    /** 현재 복구 원본 또는 서명 선택을 확인하고 준비에 필요한 원본을 한 번만 만든다. */
    private fun create(actor: UUID, input: AssetPreparationInput, fingerprint: ByteArray): StoredPreparation {
        val recovered = input.recoveryOfAssetId?.let { id ->
            val source = repository.recovery(actor, id) ?: throw ApiFailure(HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND", "사진을 찾을 수 없어요.")
            if (
                source.purpose != input.purpose || source.origin != input.origin || source.state !in setOf("ready", "deleting", "deleted") ||
                !source.verified || source.file != input.file
            ) {
                preparationValidation("/recoveryOfAssetId")
            }
            source
        }
        val photo = input.selectionToken?.let { selections.verifySelection(it, actor, input.purpose) }
        return repository.create(actor, input, fingerprint, signer.bucket, photo, recovered, repository.now())
    }

    /** 현재 상태와 시각을 잠금 안에서 확인하고 발급 가능한 최종 시각을 먼저 보호한다. */
    private fun reserve(row: StoredPreparation, replayed: Boolean): AcceptedPreparation {
        val preparation = row.preparation
        if (preparation.state !in setOf("awaiting_upload", "verifying")) return AcceptedPreparation(AssetPreparationResult(preparation, null, replayed))
        val now = repository.now()
        if (!now.isBefore(preparation.deadlineAt)) {
            return AcceptedPreparation(AssetPreparationResult(repository.expire(row, now), null, replayed))
        }
        val result = AssetPreparationResult(preparation, null, replayed)
        if (preparation.state != "awaiting_upload") return AcceptedPreparation(result)
        val expiresAt = uploadExpiry(now, preparation.deadlineAt)
        repository.protectUpload(row, expiresAt.plusSeconds(UPLOAD_SIGNING_BUDGET_SECONDS))
        return AcceptedPreparation(result, checkNotNull(row.bucket), checkNotNull(row.path), expiresAt)
    }
}

private const val UPLOAD_SIGNING_BUDGET_SECONDS = 10L

/** 서명 수명과 전체 발급 예산이 준비 마감에 들어가는지 판정한다. */
internal fun uploadExpiry(now: Instant, deadline: Instant): Instant {
    val expiresAt = now.plusSeconds(7200)
    if (expiresAt.plusSeconds(UPLOAD_SIGNING_BUDGET_SECONDS).isAfter(deadline)) {
        throw ApiFailure(HttpStatus.CONFLICT, "UPLOAD_WINDOW_CLOSED", "사진을 다시 선택해 주세요.")
    }
    return expiresAt
}

/** 준비 계약에 선언한 필드만 안전한 오류 위치로 노출한다. */
internal fun preparationValidation(field: String): Nothing = throw ApiFailure(
    HttpStatus.BAD_REQUEST,
    "VALIDATION_FAILED",
    "사진 준비 입력을 확인해 주세요.",
    fields = listOf(FieldError(field, "INVALID_VALUE", "허용 조건을 확인해 주세요.")),
)

/** 접수된 준비의 공급자 장애를 동일 명령 재확인으로 안내한다. */
internal fun preparationProviderFailure(status: HttpStatus, code: String, retryAfter: Long? = null): Nothing = throw ApiFailure(
    status,
    code,
    "사진 업로드 권한을 확인할 수 없어요.",
    RetryHint.CHECK_OPERATION,
    retryAfterSeconds = retryAfter,
)
