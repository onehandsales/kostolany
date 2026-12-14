package com.kostolany.server.membership.infrastructure

import com.kostolany.server.membership.application.StoreScope
import com.kostolany.server.membership.application.StoreVerificationFailure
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

/** 구매 원문을 인증 암호화하고 별도 고정 키로 공급자 식별자를 검색한다. */
@Component
internal class PurchaseEvidenceVault(private val config: VerificationProperties) {
    private val random = SecureRandom()

    /** 비밀이 연결된 배포에서만 자동 재처리를 시작한다. */
    fun configured(): Boolean = config.encryptionKeyId != null && config.identityKey != null

    /** 같은 공급자 증거의 검색값은 앱과 환경 및 용도까지 결속한다. */
    fun digest(scope: StoreScope, use: String, value: String): ByteArray {
        val searchKey = key(config.identityKey)
        val writeKey = key(config.encryptionKeys[config.encryptionKeyId])
        if (MessageDigest.isEqual(searchKey, writeKey)) unavailable()
        return Mac.getInstance("HmacSHA256").run {
            init(SecretKeySpec(searchKey, "HmacSHA256"))
            doFinal(listOf(scope.provider, scope.environment, scope.app, use, value).joinToString("\u0000").encodeToByteArray())
        }
    }

    /** 키 ID와 매번 새로운 nonce를 사용하고 행과 용도를 인증한다. */
    fun seal(id: UUID, use: String, value: String): ByteArray {
        val keyId = config.encryptionKeyId?.takeIf { it.matches(Regex("[A-Za-z0-9_-]{1,40}")) } ?: unavailable()
        val label = keyId.encodeToByteArray()
        val nonce = ByteArray(12).also(random::nextBytes)
        val secret = cipher(Cipher.ENCRYPT_MODE, id, use, keyId, nonce).doFinal(value.encodeToByteArray())
        return ByteBuffer.allocate(2 + label.size + nonce.size + secret.size).put(1).put(label.size.toByte()).put(label).put(nonce).put(secret).array()
    }

    /** 레코드 전용 인증 정보가 맞을 때만 저장된 증거를 복호화한다. */
    fun open(id: UUID, use: String, content: ByteArray): String = try {
        val buffer = ByteBuffer.wrap(content)
        require(buffer.get().toInt() == 1)
        val labelSize = buffer.get().toInt()
        require(labelSize in 1..40 && buffer.remaining() >= labelSize + 12 + 16)
        val label = ByteArray(labelSize).also { buffer.get(it) }.decodeToString()
        val nonce = ByteArray(12).also { buffer.get(it) }
        val secret = ByteArray(buffer.remaining()).also { buffer.get(it) }
        cipher(Cipher.DECRYPT_MODE, id, use, label, nonce).doFinal(secret).decodeToString(throwOnInvalidSequence = true)
    } catch (_: Exception) {
        unavailable()
    }

    /** 인증 태그는 암호문의 재배치와 헤더 변경도 검출한다. */
    private fun cipher(mode: Int, id: UUID, use: String, label: String, nonce: ByteArray): Cipher = Cipher.getInstance("AES/GCM/NoPadding").apply {
        init(mode, SecretKeySpec(key(config.encryptionKeys[label]), "AES"), GCMParameterSpec(128, nonce))
        updateAAD("membership/v1/$use/$id/$label".encodeToByteArray())
    }

    /** 256비트 환경 키의 누락이나 잘못된 형식은 입증 가능한 운영 장애다. */
    private fun key(value: String?): ByteArray = runCatching { Base64.getDecoder().decode(value.orEmpty()) }.getOrNull()?.takeIf { it.size == 32 } ?: unavailable()

    /** 저장 비밀의 상세 오류와 전문을 호출자에게 노출하지 않는다. */
    private fun unavailable(): Nothing = throw StoreVerificationFailure("PROVIDER_NOT_CONFIGURED")
}
