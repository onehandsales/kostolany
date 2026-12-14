package com.kostolany.server.notification.infrastructure

import com.kostolany.server.notification.application.deviceSecret
import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.shared.api.RetryHint
import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Component
import java.nio.ByteBuffer
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/** 설치 검증 키의 회전과 환경별 토큰 검색 키를 배포에서 주입한다. */
@ConfigurationProperties("app.notification-device", ignoreUnknownFields = false)
class NotificationDeviceProperties(
    val environment: String? = null,
    val keyVersion: Int = 1,
    val keys: Map<Int, String> = emptyMap(),
    val tokenLookupKey: String? = null,
    val localChallengeEndpoint: String? = null,
    val runLocalChallengeWorker: Boolean = false,
)

/** 검증값에 사용한 키 버전과 HMAC을 함께 보관한다. */
internal class DeviceProofDigest(val version: Int, val digest: ByteArray)

/** 암호화에 쓴 키 버전과 행에 결속한 보호 자료를 반환한다. */
internal class DeviceCiphertext(val version: Int, val bytes: ByteArray)

/** 설치 proof·토큰 검색·인증 암호화의 키 용도를 구분하고 비밀 원문을 출력하지 않는다. */
@Component
internal class DeviceSecrets(private val settings: NotificationDeviceProperties) {
    private val random = SecureRandom()

    /** 서명과 저장에 사용할 배포 환경이 명시됐는지 확인한다. */
    fun environment(): String = settings.environment?.takeIf { it in setOf("development", "production") } ?: unavailable()

    /** 새 proof를 쓰기 키와 설치 UUID에 결속한다. */
    fun proof(installation: UUID, secret: ByteArray): DeviceProofDigest {
        val version = settings.keyVersion
        return DeviceProofDigest(version, proof(installation, version, secret))
    }

    /** 기존 설치는 저장된 키 버전과 같은 설치 문맥에서만 확인한다. */
    fun verifiesProof(installation: UUID, version: Int, secret: ByteArray, digest: ByteArray): Boolean = MessageDigest.isEqual(proof(installation, version, secret), digest)

    /** 암호화 키 회전 중에도 같은 환경·공급자의 토큰 충돌을 기존 인덱스로 찾는다. */
    fun tokenDigest(environment: String, token: String): ByteArray {
        val searchKey = decodeKey(settings.tokenLookupKey)
        val root = rootKey(settings.keyVersion)
        if (MessageDigest.isEqual(searchKey, root)) unavailable()
        return hmac(searchKey, "notification-device/token/expo/$environment/$token".encodeToByteArray())
    }

    /** challenge용 256비트 난수를 표준 Base64url로 표현한다. */
    fun nonce(): String = Base64.getUrlEncoder().withoutPadding().encodeToString(ByteArray(32).also(random::nextBytes))

    /** 기기 응답은 표준 Base64url의 실제 바이트를 해시하여 비교한다. */
    fun nonceDigest(nonce: String): ByteArray = MessageDigest.getInstance("SHA-256").digest(checkNotNull(deviceSecret(nonce)))

    /** 행 식별자·용도·버전을 인증 자료로 결속한 AES-GCM envelope를 저장한다. */
    fun seal(id: UUID, use: String, secret: String): DeviceCiphertext {
        val version = settings.keyVersion
        val nonce = ByteArray(12).also(random::nextBytes)
        val encrypted = cipher(Cipher.ENCRYPT_MODE, id, use, version, nonce).doFinal(secret.encodeToByteArray())
        return DeviceCiphertext(version, ByteBuffer.allocate(5 + nonce.size + encrypted.size).put(1).putInt(version).put(nonce).put(encrypted).array())
    }

    /** 검증한 행과 용도에서만 암호문을 복원하고 키·태그 오류는 안전한 장애로 변환한다. */
    fun open(id: UUID, use: String, encrypted: ByteArray, expectedVersion: Int? = null): String = try {
        val buffer = ByteBuffer.wrap(encrypted)
        require(buffer.remaining() >= 33 && buffer.get().toInt() == 1)
        val version = buffer.int
        require(expectedVersion == null || version == expectedVersion)
        val nonce = ByteArray(12).also { buffer.get(it) }
        val bytes = ByteArray(buffer.remaining()).also { buffer.get(it) }
        cipher(Cipher.DECRYPT_MODE, id, use, version, nonce).doFinal(bytes).decodeToString(throwOnInvalidSequence = true)
    } catch (_: Exception) {
        unavailable()
    }

    /** 설치마다 proof의 HMAC 문맥을 분리한다. */
    private fun proof(id: UUID, version: Int, secret: ByteArray): ByteArray = hmac(derive(version, "proof"), "notification-device/proof/$id/".encodeToByteArray() + secret)

    /** 암호문을 다른 행이나 용도로 옮기면 인증이 실패한다. */
    private fun cipher(mode: Int, id: UUID, use: String, version: Int, nonce: ByteArray): Cipher = Cipher.getInstance("AES/GCM/NoPadding").apply {
        init(mode, SecretKeySpec(derive(version, "seal"), "AES"), GCMParameterSpec(128, nonce))
        updateAAD("notification-device/v1/$use/$id/$version".encodeToByteArray())
    }

    /** 검증과 암호화가 같은 원시 키를 직접 공유하지 않게 한다. */
    private fun derive(version: Int, use: String): ByteArray = hmac(rootKey(version), "notification-device/v1/key/$use".encodeToByteArray())

    /** 배포에서 보존한 양수 키 버전만 조회한다. */
    private fun rootKey(version: Int): ByteArray = decodeKey(settings.keys[version].takeIf { version > 0 })

    /** 고정 256비트 비밀만 사용하는 배포 키 검증이다. */
    private fun decodeKey(value: String?): ByteArray = runCatching { Base64.getDecoder().decode(value.orEmpty()) }.getOrNull()?.takeIf { it.size == 32 } ?: unavailable()

    /** 서명 용도에서 공통으로 사용하는 HMAC-SHA256 연산이다. */
    private fun hmac(key: ByteArray, message: ByteArray): ByteArray = Mac.getInstance("HmacSHA256").run {
        init(SecretKeySpec(key, "HmacSHA256"))
        doFinal(message)
    }

    /** 구성이나 보호 자료 오류는 비밀 없는 실패로 처리한다. */
    private fun unavailable(): Nothing = throw ApiFailure(HttpStatus.SERVICE_UNAVAILABLE, "DEVICE_REGISTRATION_UNAVAILABLE", "기기 연결을 지금 확인할 수 없어요.", RetryHint.LATER)
}
