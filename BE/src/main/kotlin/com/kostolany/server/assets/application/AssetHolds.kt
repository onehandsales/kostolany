package com.kostolany.server.assets.application

import com.fasterxml.jackson.annotation.JsonProperty
import com.fasterxml.jackson.annotation.JsonSetter
import com.fasterxml.jackson.annotation.Nulls
import com.fasterxml.jackson.databind.ObjectMapper
import com.kostolany.server.assets.infrastructure.AssetHoldRepository
import com.kostolany.server.assets.infrastructure.AssetPreparationRepository
import com.kostolany.server.assets.infrastructure.HoldReceipt
import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.shared.api.RetryHint
import com.kostolany.server.shared.api.queryInvalid
import com.kostolany.server.shared.application.database
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.annotation.Isolation
import org.springframework.transaction.support.TransactionTemplate
import java.security.MessageDigest
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.UUID

private const val MAX_HOLD_VERSION = 9007199254740991L

/** 편집과 제출이 함께 보호할 사진 집합 및 변경 기준이다. */
data class PutAssetHold(
    val operationId: UUID,
    @param:JsonProperty(required = true) val expectedVersion: Long,
    val editingSessionId: UUID,
    val purpose: String,
    @param:JsonSetter(contentNulls = Nulls.FAIL) val assetIds: List<UUID>,
)

/** 소유 세션 및 현재 확정 집합을 마지막 임대 기한과 함께 전달한다. */
data class AssetHold(val holdId: UUID, val editingSessionId: UUID, val purpose: String, val state: String, val version: Long, val assetIds: List<UUID>, val expiresAt: Instant, val updatedAt: Instant) {
    /** 기한과 같은 처리 시각부터 활성 보유의 만료가 우선한다. */
    internal fun isDue(at: Instant): Boolean = state == "active" && at >= expiresAt
}

/** 과거 명령의 적용 버전과 현재 보유 원본을 함께 제공한다. */
data class AssetHoldWrite(val operationId: UUID, val appliedVersion: Long, val replayed: Boolean, val current: AssetHold)

/** 준비 보호 이전과 보유 수명 및 명령 표식을 같은 DB 거래에서 확정한다. */
@Service
class AssetHolds(
    private val accounts: AssetActorAccess,
    private val holds: AssetHoldRepository,
    private val preparations: AssetPreparationRepository,
    private val mapper: ObjectMapper,
    manager: PlatformTransactionManager,
) {
    private val transactions = TransactionTemplate(manager).apply { isolationLevel = Isolation.READ_COMMITTED.value() }

    /** 입력 집합을 먼저 검증하고 UUID 순서로 정규화해 같은 명령에 결속한다. */
    fun put(subject: UUID, id: UUID, input: PutAssetHold): AssetHoldWrite {
        if (input.expectedVersion !in 0..MAX_HOLD_VERSION) queryInvalid("/expectedVersion")
        if (input.purpose !in setOf("editor", "profile")) queryInvalid("/purpose")
        if (input.assetIds.size > 1000 || input.assetIds.toSet().size != input.assetIds.size) queryInvalid("/assetIds")
        val sorted = input.copy(assetIds = input.assetIds.sortedBy(UUID::toString))
        return execute(subject, id, sorted.operationId, sorted.expectedVersion, sorted)
    }

    /** 본인 hold만 현재 버전과 대조하여 해제하거나 이전 결과를 반환한다. */
    fun release(subject: UUID, id: UUID, operation: UUID, expected: Long): AssetHoldWrite = execute(subject, id, operation, expected, null)

    /** 만료를 확정한 뒤에만 그 결과에 해당하는 HTTP 충돌을 발생시킨다. */
    private fun execute(subject: UUID, id: UUID, operation: UUID, expected: Long, input: PutAssetHold?): AssetHoldWrite = database(true) {
        checkNotNull(
            transactions.execute {
                val actor = accounts.require(subject)
                val kind = if (input == null) "assets.hold.release" else "assets.hold.put"
                val fingerprint = fingerprint(actor, kind, id, expected, input)
                requireOwner(actor, id, allowMissing = input != null)
                matchingReceipt(actor, kind, operation, id, fingerprint)

                check(accounts.require(subject, lock = true) == actor)
                val existing = holds.lock(actor, id)
                if (existing == null) requireOwner(actor, id, allowMissing = input != null)
                val receipt = matchingReceipt(actor, kind, operation, id, fingerprint)
                if (receipt != null) {
                    val current = existing ?: assetReadNotFound()
                    val present = if (current.version < MAX_HOLD_VERSION) expireIfDue(actor, current) else current
                    return@execute Result.success(AssetHoldWrite(operation, receipt.version, true, present))
                }

                val before = existing ?: reserve(actor, id, input ?: assetReadNotFound())
                val current = if (existing == null) before else expireIfDue(actor, before)
                if (input == null) {
                    releaseCurrent(actor, current, operation, expected, kind, fingerprint)
                } else if (current.state == "active") {
                    replace(actor, current, existing == null, input, kind, fingerprint)
                } else {
                    Result.failure(terminalPut(current))
                }
            },
        )
    }.getOrThrow()

    /** 존재하지 않는 보유 ID를 선점하고 다른 소유자와의 최초 요청 경합을 감춘다. */
    private fun reserve(actor: UUID, id: UUID, input: PutAssetHold): AssetHold {
        if (input.expectedVersion != 0L) throw versionConflict()
        val at = preparations.now()
        val hold = AssetHold(id, input.editingSessionId, input.purpose, "active", 1, emptyList(), at.plus(30, ChronoUnit.DAYS), at)
        if (!holds.create(actor, hold)) {
            requireOwner(actor, id)
            throw versionConflict()
        }
        return hold
    }

    /** 이미 기한을 지난 보유는 요청에 새로 들어온 자산을 잠그기 전에 종결한다. */
    private fun expireIfDue(actor: UUID, hold: AssetHold): AssetHold {
        if (hold.state != "active" || !hold.isDue(preparations.now())) return hold
        val version = nextVersion(hold)
        holds.lockAssets(actor, hold.purpose, hold.assetIds.toSet())
        val at = preparations.now()
        return if (hold.isDue(at)) finish(actor, hold, version, "expired", at) else hold
    }

    /** 현재 세대에서 준비 보호와 새 항목을 함께 확정하고 기한을 갱신한다. */
    private fun replace(actor: UUID, hold: AssetHold, created: Boolean, input: PutAssetHold, kind: String, fingerprint: ByteArray): Result<AssetHoldWrite> {
        if (!created && hold.version != input.expectedVersion) throw versionConflict()
        if (hold.editingSessionId != input.editingSessionId) queryInvalid("/editingSessionId")
        if (hold.purpose != input.purpose) queryInvalid("/purpose")
        val version = if (created) 1 else nextVersion(hold)
        val previous = hold.assetIds.toSet()
        val selected = input.assetIds.toSet()
        val added = selected - previous
        val protections = preparations.lock(actor, added, hold.purpose).filter { it.active }
        val ready = holds.lockAssets(actor, hold.purpose, previous + selected)
        val at = preparations.now()
        if (!created && hold.isDue(at)) {
            return Result.failure(terminalPut(finish(actor, hold, version, "expired", at)))
        }
        if (!ready.containsAll(selected)) throw holdConflict("ASSET_NOT_ATTACHABLE", RetryHint.RELOAD)
        if (protections.any { it.version == MAX_HOLD_VERSION }) throw versionExhausted()
        val updated = hold.copy(version = version, assetIds = input.assetIds, expiresAt = at.plus(30, ChronoUnit.DAYS), updatedAt = at)
        holds.update(hold, updated)
        holds.replaceItems(actor, updated, previous - selected, added)
        preparations.transfer(protections, maxOf(at, protections.maxOfOrNull { it.updatedAt } ?: at))
        return Result.success(record(actor, kind, input.operationId, updated, fingerprint, at))
    }

    /** 종결 결과를 보존하고 이미 만료를 커밋해야 하는 요청에는 충돌을 따로 반환한다. */
    private fun releaseCurrent(actor: UUID, hold: AssetHold, operation: UUID, expected: Long, kind: String, fingerprint: ByteArray): Result<AssetHoldWrite> {
        if (hold.version != expected) return Result.failure(versionConflict())
        if (hold.state != "active") return Result.success(record(actor, kind, operation, hold, fingerprint, preparations.now()))
        val version = nextVersion(hold)
        holds.lockAssets(actor, hold.purpose, hold.assetIds.toSet())
        val at = preparations.now()
        if (hold.isDue(at)) {
            finish(actor, hold, version, "expired", at)
            return Result.failure(versionConflict())
        }
        val released = finish(actor, hold, version, "released", at)
        return Result.success(record(actor, kind, operation, released, fingerprint, at))
    }

    /** 보유 항목만 해제하고 마지막 기한과 종결 원본을 보존한다. */
    private fun finish(actor: UUID, hold: AssetHold, version: Long, state: String, at: Instant): AssetHold {
        val finished = hold.copy(state = state, version = version, assetIds = emptyList(), updatedAt = at)
        holds.update(hold, finished)
        holds.replaceItems(actor, finished, hold.assetIds.toSet(), emptySet())
        return finished
    }

    /** 외부 응답 없이 현재 변경과 같은 거래의 최소 성공 증거를 남긴다. */
    private fun record(actor: UUID, kind: String, operation: UUID, hold: AssetHold, fingerprint: ByteArray, at: Instant): AssetHoldWrite {
        holds.record(actor, kind, operation, hold, fingerprint, at)
        return AssetHoldWrite(operation, hold.version, false, hold)
    }

    /** 타인 또는 해제할 보유가 없으면 명령 표식을 조회하기 전에 같은 오류를 반환한다. */
    private fun requireOwner(actor: UUID, id: UUID, allowMissing: Boolean = false) {
        val owner = holds.owner(id)
        if (owner != actor && (owner != null || !allowMissing)) assetReadNotFound()
    }

    /** 같은 키로 다른 집합이나 기대 버전을 사용한 요청은 다시 실행하지 않는다. */
    private fun matchingReceipt(actor: UUID, kind: String, operation: UUID, target: UUID, fingerprint: ByteArray): HoldReceipt? {
        val receipt = holds.receipt(actor, kind, operation) ?: return null
        if (receipt.target != target || !MessageDigest.isEqual(receipt.fingerprint, fingerprint)) throw holdConflict("OPERATION_CONFLICT", RetryHint.NONE)
        return receipt
    }

    /** 동등한 집합과 동일 세대만 정규 JSON의 같은 지문을 얻는다. */
    private fun fingerprint(actor: UUID, kind: String, id: UUID, expected: Long, input: PutAssetHold?): ByteArray {
        val fields = sortedMapOf<String, Any>("actor" to actor, "commandKind" to kind, "target" to id, "expectedVersion" to expected)
        if (input != null) {
            fields["editingSessionId"] = input.editingSessionId
            fields["purpose"] = input.purpose
            fields["assetIds"] = input.assetIds
        }
        return MessageDigest.getInstance("SHA-256").digest(mapper.writeValueAsBytes(fields))
    }

    /** 안전 정수 한도에 도달한 사진 보호는 세대를 넘겨 해제하지 않는다. */
    private fun nextVersion(hold: AssetHold): Long = if (hold.version == MAX_HOLD_VERSION) throw versionExhausted() else hold.version + 1

    /** 명시 해제와 시간 만료는 각각 기존 복구 안내를 제공한다. */
    private fun terminalPut(hold: AssetHold): ApiFailure = if (hold.state == "expired") holdConflict("HOLD_EXPIRED", RetryHint.RELOAD) else holdConflict("HOLD_RELEASED", RetryHint.NONE)

    /** 늦은 요청의 기대 버전을 현재 값으로 덮지 않는다. */
    private fun versionConflict(): ApiFailure = holdConflict("VERSION_CONFLICT", RetryHint.RELOAD)

    /** 세대 상한에서 이전 보유와 참조를 그대로 유지한다. */
    private fun versionExhausted(): ApiFailure = holdConflict("VERSION_EXHAUSTED", RetryHint.NONE)

    /** 보유나 사진의 내부 원본을 충돌 응답에 포함하지 않는다. */
    private fun holdConflict(code: String, retry: RetryHint): ApiFailure = ApiFailure(HttpStatus.CONFLICT, code, "사진 보유 상태를 다시 확인해 주세요.", retry)
}
