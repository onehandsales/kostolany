package com.kostolany.server.notification.application

import com.fasterxml.jackson.annotation.JsonProperty
import com.fasterxml.jackson.annotation.JsonSubTypes
import com.fasterxml.jackson.annotation.JsonTypeInfo
import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.shared.api.RetryHint
import org.springframework.http.HttpStatus
import java.time.Instant
import java.util.Base64
import java.util.UUID

/** 등록과 확인에 허용되는 입력을 각각 정의하고 요청 원문을 진단 문자열에 담지 않는다. */
@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "action")
@JsonSubTypes(
    JsonSubTypes.Type(value = RegisterDevice::class, name = "register"),
    JsonSubTypes.Type(value = ConfirmDevice::class, name = "confirm"),
)
internal sealed interface DeviceCommand {
    val operationId: UUID
    val registrationGeneration: Long
}

/** OS 관찰과 대상 토큰을 새 설치 세대에 제출한다. */
internal class RegisterDevice(
    override val operationId: UUID,
    @param:JsonProperty(required = true) override val registrationGeneration: Long,
    val platform: String,
    val environment: String,
    val permission: String,
    @param:JsonProperty(required = true) val providerToken: String?,
) : DeviceCommand

/** 기기가 수신한 소유 확인 응답을 현재 설치 세대에 제출한다. */
internal class ConfirmDevice(
    override val operationId: UUID,
    @param:JsonProperty(required = true) override val registrationGeneration: Long,
    val challengeId: UUID,
    val nonce: String,
) : DeviceCommand

/** 해제하려는 현재 세대와 새로 승인할 세대를 분리한다. */
internal class RemoveDevice(val operationId: UUID, val expectedGeneration: Long, val generation: Long)

/** 설치의 검증값과 현재 수신자 결속만 저장 원본으로 전달한다. */
internal data class DeviceInstallation(
    val id: UUID,
    val proofDigest: ByteArray,
    val proofKeyVersion: Int,
    val generation: Long,
    val user: UUID?,
    val session: UUID?,
    val platform: String,
    val environment: String,
    val tokenDigest: ByteArray?,
    val tokenCiphertext: ByteArray?,
    val tokenKeyVersion: Int?,
    val permission: String,
    val state: String,
    val version: Long,
    val observedAt: Instant,
    val updatedAt: Instant,
)

/** 확인 대기 원본의 세대·소유권과 보호된 자료다. */
internal class DeviceChallengeRecord(
    val id: UUID,
    val installation: UUID,
    val user: UUID,
    val session: UUID,
    val generation: Long,
    val tokenDigest: ByteArray,
    val tokenCiphertext: ByteArray?,
    val nonceDigest: ByteArray,
    val nonceCiphertext: ByteArray?,
    val expiresAt: Instant,
    val state: String,
    val createdAt: Instant,
)

/** 앱에 반환할 challenge 참조와 만료 시각이다. */
internal class DeviceChallengeView(val id: UUID, val expiresAt: Instant)

/** 토큰과 다른 계정 식별자 없이 현재 설치 상태를 표현한다. */
internal class DeviceRegistration(
    val installationId: UUID,
    val registrationGeneration: Long,
    val version: Long,
    val state: String,
    val belongsToCurrentUser: Boolean,
    val canDispatch: Boolean,
    val permission: String,
    val challenge: DeviceChallengeView?,
)

/** 적용한 버전과 조회 시점의 현재 상태를 함께 전달한다. */
internal class DeviceWrite(val operationId: UUID, val appliedVersion: Long, val replayed: Boolean, val current: DeviceRegistration)

/** 활성 연결의 유일 키 또는 잠금 대상이 교체되어 새 거래에서 원본을 다시 읽어야 한다. */
internal class DeviceStateChanged : RuntimeException()

/** 설치 비밀의 원문이나 일치 여부에 대한 세부 사유를 노출하지 않는다. */
internal fun invalidInstallationProof(): Nothing = throw ApiFailure(HttpStatus.FORBIDDEN, "INSTALLATION_PROOF_INVALID", "기기 연결을 확인할 수 없어요.")

/** 새 결속을 오래된 등록이나 해제로 변경하지 않는다. */
internal fun registrationStale(): Nothing = throw ApiFailure(HttpStatus.CONFLICT, "REGISTRATION_STALE", "기기의 현재 연결 상태를 확인해 주세요.", RetryHint.RELOAD)

/** 유효한 현재 세대의 challenge만 활성 상태를 바꿀 수 있다. */
internal fun invalidDeviceChallenge(): Nothing = throw ApiFailure(HttpStatus.CONFLICT, "CHALLENGE_INVALID", "기기 확인을 다시 시작해 주세요.", RetryHint.RELOAD)

/** 안전 정수 상한에서 기존 설치 보호를 유지한다. */
internal fun nextDeviceVersion(version: Long): Long {
    if (version == NOTIFICATION_VERSION_MAX) throw ApiFailure(HttpStatus.CONFLICT, "VERSION_EXHAUSTED", "기기 연결 버전을 더 늘릴 수 없어요.")
    return version + 1
}

/** 32바이트 비밀의 패딩 없는 표준 Base64url 표기만 허용한다. */
internal fun deviceSecret(value: String): ByteArray? {
    if (!value.matches(Regex("[A-Za-z0-9_-]{43}"))) return null
    val bytes = runCatching { Base64.getUrlDecoder().decode(value) }.getOrNull() ?: return null
    return bytes.takeIf { it.size == 32 && Base64.getUrlEncoder().withoutPadding().encodeToString(it) == value }
}
