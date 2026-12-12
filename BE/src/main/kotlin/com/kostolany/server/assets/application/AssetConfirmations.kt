package com.kostolany.server.assets.application

import com.kostolany.server.assets.infrastructure.AssetPreparationRepository
import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.shared.api.RetryHint
import com.kostolany.server.shared.application.database
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.support.TransactionTemplate
import java.security.MessageDigest
import java.util.HexFormat
import java.util.UUID

/** 본인의 업로드 확인을 접수하고 현재 준비 결과를 읽는다. */
@Service
class AssetConfirmations(
    private val accounts: AssetActorAccess,
    private val preparations: AssetPreparationRepository,
    manager: PlatformTransactionManager,
) {
    private val transactions = TransactionTemplate(manager)
    private val hexSha256 = Regex("[0-9a-f]{64}")

    /** 최초 확인만 현재 준비를 큐에 등록하고 재전송은 같은 명령 증거를 확인한다. */
    fun confirm(subject: UUID, id: UUID, operation: UUID, sha256: String): AssetPreparation {
        if (!hexSha256.matches(sha256)) preparationValidation("/sha256")
        val bytes = HexFormat.of().parseHex(sha256)
        val fingerprint = MessageDigest.getInstance("SHA-256").digest("asset-confirmation-v1:$id:$sha256".toByteArray(Charsets.UTF_8))
        return database(true) {
            checkNotNull(
                transactions.execute {
                    val actor = accounts.require(subject, lock = true)
                    val row = preparations.byId(actor, id, lock = true) ?: missingPreparation()
                    if (row.path == null) {
                        throw ApiFailure(HttpStatus.CONFLICT, "CONFIRMATION_NOT_REQUIRED", "이 사진은 서버에서 준비 중이에요.", RetryHint.CHECK_OPERATION)
                    }
                    val current = row.preparation
                    val target = preparations.confirmationTarget(actor, operation)
                    if (target != null && (target != id || !MessageDigest.isEqual(row.confirmationFingerprint, fingerprint))) {
                        throw ApiFailure(HttpStatus.CONFLICT, "OPERATION_CONFLICT", "이미 사용한 요청 식별자예요.")
                    }
                    if (current.confirmationOperationId != null && current.confirmationOperationId != operation) {
                        throw ApiFailure(HttpStatus.CONFLICT, "CONFIRMATION_ALREADY_STARTED", "이미 사진 확인을 시작했어요.", RetryHint.CHECK_OPERATION)
                    }
                    if (current.state in setOf("ready", "failed")) return@execute current
                    val now = preparations.now()
                    if (!now.isBefore(current.deadlineAt)) return@execute preparations.expire(row, now)
                    if (target == id) return@execute current
                    preparations.confirm(current, operation, fingerprint, bytes, now)
                },
            )
        }
    }

    /** 본인의 준비와 자산 가용성만 읽고 진행 중인 작업을 변경하지 않는다. */
    fun status(subject: UUID, id: UUID): AssetPreparation = database(false) {
        preparations.byId(accounts.require(subject), id)?.preparation ?: missingPreparation()
    }

    /** 없는 준비와 타인 준비에는 동일한 오류를 반환한다. */
    private fun missingPreparation(): Nothing = throw ApiFailure(HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND", "사진 준비를 찾을 수 없어요.")
}
