package com.kostolany.server.community.application
import com.fasterxml.jackson.databind.json.JsonMapper
import com.kostolany.server.account.application.AccountAccess
import com.kostolany.server.catalog.application.CatalogQuery
import com.kostolany.server.catalog.application.Target
import com.kostolany.server.community.infrastructure.FollowReceipt
import com.kostolany.server.community.infrastructure.FollowStorage
import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.shared.api.RetryHint
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import java.security.MessageDigest
import java.time.Instant
import java.util.UUID
/** 현재 조회 가능 여부를 판별 union으로 반환하고 계정 snapshot 응답과 구별한다. */
sealed interface RelationshipCurrent

/** 현재 개인 관계를 읽을 수 있는 성공 결과다. */
data class AvailableRelationship(val value: Relationship, val status: String = "available") : RelationshipCurrent

/** 과거 성공 후 원본이 사라지거나 비활성화된 경우 과거 본문을 복원하지 않는다. */
data class UnavailableRelationship(val id: UUID, val status: String = "unavailable") : RelationshipCurrent

/** 성공 당시 승인 버전과 현재 관계의 버전을 분리한다. */
data class FollowResult(val operationId: UUID, val appliedVersion: Long, val replayed: Boolean, val current: RelationshipCurrent)

/** 팔로우 원하는 최종 상태와 영수증을 같은 잠금·거래 경계에서 확정한다. */
@Service
class FollowCommands(private val accounts: AccountAccess, private val catalog: CatalogQuery, private val relationships: Relationships, private val storage: FollowStorage) {
    private val mapper = JsonMapper.builder().build()

    /** actor 잠금으로 무행 경쟁을 직렬화하고 과거 성공을 가변 조건보다 먼저 확인한다. */
    @Transactional(rollbackFor = [Exception::class])
    fun set(subject: UUID, target: Target, operation: UUID, expected: Long, following: Boolean): FollowResult {
        val actor = accounts.require(subject).id
        val fingerprint = MessageDigest.getInstance("SHA-256").digest(mapper.writeValueAsBytes(sortedMapOf("commandKind" to "community.follow.set", "targetKind" to target.kind, "targetId" to target.id.toString(), "expectedVersion" to expected, "following" to following)))
        storage.receipt(actor, operation)?.let { return replay(actor, target, operation, fingerprint, it) }
        accounts.require(subject, true)
        storage.receipt(actor, operation)?.let { return replay(actor, target, operation, fingerprint, it) }
        catalog.lock(setOf(target))
        val before = storage.find(actor, target, true)
        val current = before?.value ?: Relationship(target)
        if (current.version != expected) conflict("VERSION_CONFLICT", RetryHint.RELOAD)
        if (current.version == 9007199254740991L) conflict("VERSION_EXHAUSTED")
        if (target.kind == "writer" && target.id == actor) throw ApiFailure(HttpStatus.FORBIDDEN, "SELF_FOLLOW_NOT_ALLOWED", "본인을 팔로우할 수 없어요.")
        val display = catalog.targets(setOf(target))[target]
        if (display == null || following && (!display.active || target.kind == "writer" && target.id in relationships.read(actor).blocked)) throw ApiFailure(HttpStatus.NOT_FOUND, "RESOURCE_UNAVAILABLE", "대상을 사용할 수 없어요.")
        val at = storage.time(before?.updatedAt ?: Instant.EPOCH)
        val saved = storage.save(actor, target, before, following, at)
        storage.receipt(actor, target, operation, fingerprint, saved.version, at)
        return FollowResult(operation, saved.version, false, AvailableRelationship(saved))
    }

    /** 이미 승인된 명령을 다시 적용하지 않고 현재 원본만 반환한다. */
    private fun replay(actor: UUID, target: Target, operation: UUID, fingerprint: ByteArray, receipt: FollowReceipt): FollowResult {
        if (!MessageDigest.isEqual(fingerprint, receipt.fingerprint)) conflict("OPERATION_CONFLICT")
        val display = catalog.targets(setOf(target))[target]
        val value = storage.find(actor, target)?.value
        val current = if (display?.active == true && value != null) {
            check(value.version >= receipt.version)
            AvailableRelationship(value)
        } else {
            UnavailableRelationship(target.id)
        }
        return FollowResult(operation, receipt.version, true, current)
    }

    /** 공개 오류로만 충돌을 전달하며 내부 입력 지문은 노출하지 않는다. */
    private fun conflict(code: String, retry: RetryHint = RetryHint.NONE): Nothing = throw ApiFailure(HttpStatus.CONFLICT, code, "현재 상태를 확인해 주세요.", retry)
}

/** 온보딩의 선택 확인은 호출자의 같은 거래에서 카탈로그 다음 관계 순으로 잠근다. */
@Service
class ConfirmedTopics(private val catalog: CatalogQuery, private val storage: FollowStorage) {
    /** 선택집합 전체의 현재 활성 원본과 저장 관계를 확인하고 처리 시각 하한을 돌려준다. */
    @Transactional(propagation = Propagation.MANDATORY)
    fun lockAndCheck(actor: UUID, ids: List<UUID>): Instant {
        val targets = ids.sortedBy { it.toString() }.map { Target("topic", it) }.toSet()
        catalog.lock(targets)
        val displays = catalog.targets(targets)
        var floor = Instant.EPOCH
        for (target in targets) {
            val row = storage.find(actor, target, true)
            if (displays[target]?.active != true || row?.value?.active != true) throw ApiFailure(HttpStatus.CONFLICT, "TOPICS_NOT_CONFIRMED", "관심사 저장 상태를 다시 확인해 주세요.", RetryHint.RELOAD)
            floor = maxOf(floor, row.updatedAt)
        }
        return floor
    }
}
