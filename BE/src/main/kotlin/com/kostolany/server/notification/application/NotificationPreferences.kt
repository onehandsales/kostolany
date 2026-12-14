package com.kostolany.server.notification.application

import com.fasterxml.jackson.databind.json.JsonMapper
import com.kostolany.server.account.application.AccountAccess
import com.kostolany.server.notification.infrastructure.NotificationCommand
import com.kostolany.server.notification.infrastructure.NotificationPreferenceRepository
import com.kostolany.server.notification.infrastructure.NotificationReceipt
import com.kostolany.server.notification.infrastructure.NotificationRepository
import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.shared.api.RetryHint
import com.kostolany.server.shared.application.VerifiedIdentity
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import java.security.MessageDigest
import java.util.UUID

/** 지정된 선호 종류의 가상 기본값과 허용 값을 정의한다. */
internal enum class PreferenceType(val defaultValue: Any, private val choices: Set<String> = emptySet()) {
    TOGGLE(true),
    ACTIVITY("tailored", setOf("tailored", "all", "off")),
    FREQUENCY("daily", setOf("daily", "weekly", "off")),
    ;

    /** JSON boolean과 문자열 열거값을 필드 종류에 따라 확인한다. */
    fun accepts(value: Any?): Boolean = if (this == TOGGLE) value is Boolean else value is String && value in choices
}

/** API와 DB가 사용하는 열일곱 선호 키와 값 종류다. */
internal enum class PreferenceField(val key: String, val type: PreferenceType = PreferenceType.TOGGLE) {
    DIGEST_PUSH("digestPush"),
    TOP_STORY("topStory"),
    EDITORS("editors"),
    FEATURED("featured"),
    APPLAUSE("applause"),
    SAVES("saves"),
    WRITERS("writers", PreferenceType.ACTIVITY),
    CLAPS("claps", PreferenceType.ACTIVITY),
    HIGHLIGHTS("highlights", PreferenceType.ACTIVITY),
    RESPONSES("responses", PreferenceType.ACTIVITY),
    MENTIONS("mentions", PreferenceType.ACTIVITY),
    EMAIL_ENABLED("emailEnabled"),
    EMAIL_DIGEST("emailDigest"),
    EMAIL_WRITERS("emailWriters"),
    EMAIL_SOCIAL("emailSocial"),
    DIGEST_FREQUENCY("digestFrequency", PreferenceType.FREQUENCY),
    EMAIL_FREQUENCY("emailFrequency", PreferenceType.FREQUENCY),
    ;

    /** 등록된 키를 정확한 전송 문자열로 찾을 수 있게 보관한다. */
    companion object {
        private val byKey = entries.associateBy(PreferenceField::key)

        /** 대소문자와 공백을 보정하지 않고 등록된 선호 키만 찾는다. */
        fun find(key: String): PreferenceField? = byKey[key]
    }
}

/** 한 스냅샷에서 합성한 본인 선호와 각 필드의 현재 버전이다. */
internal class NotificationPreferencesSnapshot(val userId: UUID, val preferences: Map<String, Any>, val fieldVersions: Map<String, Long>)

/** 변경 대상 한 필드의 현재 값과 버전이다. */
internal class NotificationPreferenceState(val userId: UUID, val field: String, val value: Any, val version: Long)

/** 동일 명령의 적용 버전과 재확인 시점의 현재 필드를 구분한다. */
internal class NotificationPreferenceResult(val operationId: UUID, val appliedVersion: Long, val replayed: Boolean, val current: NotificationPreferenceState)

/** 가상 기본값을 읽고 단일 필드와 최소 명령 증거를 원자적으로 저장한다. */
@Service
internal class NotificationPreferences(
    private val accounts: AccountAccess,
    private val requests: NotificationRequests,
    private val preferences: NotificationPreferenceRepository,
    private val receipts: NotificationRepository,
) {
    private val mapper = JsonMapper.builder().build()
    private val command = NotificationCommand.PREFERENCE_SET

    /** 본인 계정과 저장된 필드를 하나의 스냅샷에서 읽고 빠진 필드만 기본값을 사용한다. */
    fun read(identity: VerifiedIdentity): NotificationPreferencesSnapshot = requests.read(identity, "수신 설정을 불러오지 못했어요.") { actor ->
        val rows = preferences.all(actor)
        val values = PreferenceField.entries.associate { it.key to (rows[it.key]?.value ?: it.type.defaultValue) }
        val versions = PreferenceField.entries.associate { it.key to (rows[it.key]?.version ?: 0L) }
        NotificationPreferencesSnapshot(actor, values, versions)
    }

    /** 최초 조회에 확정 근거가 없을 때만 잠금을 잡고 명령과 필드 버전을 다시 검사한다. */
    fun set(identity: VerifiedIdentity, operation: UUID, field: PreferenceField, expected: Long, value: Any): NotificationPreferenceResult = requests.write(identity) { actor ->
        val fingerprint = fingerprint(actor, field, expected, value)
        receipts.receipt(actor, command, operation)?.let { return@write replay(actor, operation, field, it, fingerprint) }
        check(accounts.require(identity.authSubject, lock = true).id == actor)
        receipts.receipt(actor, command, operation)?.let { return@write replay(actor, operation, field, it, fingerprint) }
        val current = preferences.lock(actor, field.key)
        val version = current?.state?.version ?: 0L
        if (version != expected) throw ApiFailure(HttpStatus.CONFLICT, "VERSION_CONFLICT", "이 항목의 최신 설정을 확인해 주세요.", RetryHint.RELOAD)
        if (version == NOTIFICATION_VERSION_MAX) throw ApiFailure(HttpStatus.CONFLICT, "VERSION_EXHAUSTED", "이 항목의 버전을 더 늘릴 수 없어요.")
        val applied = NotificationPreferenceState(actor, field.key, value, version + 1)
        val now = receipts.time()
        val time = current?.let { maxOf(now, it.updatedAt) } ?: now
        preferences.save(applied, version, time)
        receipts.recordReceipt(actor, command, operation, actor, fingerprint, applied.version, time)
        NotificationPreferenceResult(operation, applied.version, false, applied)
    }

    /** 같은 계정의 확정 명령을 대조하고 현재 커밋된 필드를 쓰기 잠금 없이 반환한다. */
    private fun replay(actor: UUID, operation: UUID, field: PreferenceField, receipt: NotificationReceipt, fingerprint: ByteArray): NotificationPreferenceResult {
        if (receipt.target != actor || !MessageDigest.isEqual(receipt.fingerprint, fingerprint)) {
            throw ApiFailure(HttpStatus.CONFLICT, "OPERATION_CONFLICT", "이미 다른 수신 설정 요청에 사용한 식별자예요.")
        }
        val current = checkNotNull(preferences.current(actor, field.key))
        check(current.version >= receipt.version)
        return NotificationPreferenceResult(operation, receipt.version, true, current)
    }

    /** 명령 종류와 대상·기대 버전·타입을 보존한 값을 키 순으로 직렬화해 해시한다. */
    private fun fingerprint(actor: UUID, field: PreferenceField, expected: Long, value: Any): ByteArray {
        val evidence = sortedMapOf(
            "commandKind" to command.key,
            "targetId" to actor.toString(),
            "field" to field.key,
            "expectedFieldVersion" to expected,
            "value" to value,
        )
        return MessageDigest.getInstance("SHA-256").digest(mapper.writeValueAsBytes(evidence))
    }
}
