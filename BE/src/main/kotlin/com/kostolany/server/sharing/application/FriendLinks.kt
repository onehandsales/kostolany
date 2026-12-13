package com.kostolany.server.sharing.application
import com.kostolany.server.reading.application.FriendLinkVerification
import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.sharing.infrastructure.FriendGrantRepository
import com.kostolany.server.sharing.infrastructure.FriendLinkProperties
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import java.security.MessageDigest
import java.util.Base64
import java.util.UUID
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
/** 새 발급과 본문 검증이 같은 토큰 형식과 용도별 키를 사용하게 한다. */
@Service
class FriendLinks(private val repository: FriendGrantRepository, settings: FriendLinkProperties) : FriendLinkVerification {
    private val keys = settings.decoded()
    private val issuingKeyId = settings.issuingKeyId

    /** 서명 전 token의 주소나 권한을 신뢰하지 않고 고정 형식만 파싱한다. */
    override fun verify(token: String?, story: UUID) {
        if (token == null) return
        if (keys.isEmpty()) keyUnavailable()
        val parts = token.split('.')
        if (parts.size != 4 || parts[0] != "fl1" || !parts[1].matches(Regex("[A-Za-z0-9_-]{1,64}")) || !parts[2].matches(Regex("[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}"))) unavailable()
        val key = keys[parts[1]] ?: unavailable()
        val receivedSignature = try {
            Base64.getUrlDecoder().decode(parts[3])
        } catch (_: IllegalArgumentException) {
            unavailable()
        }
        if (receivedSignature.size != 32 || Base64.getUrlEncoder().withoutPadding().encodeToString(receivedSignature) != parts[3]) unavailable()
        val id = UUID.fromString(parts[2])
        if (!MessageDigest.isEqual(signature(key, id, story), receivedSignature)) unavailable()
        val grant = repository.find(id) ?: unavailable()
        if (grant.storyId != story || grant.keyId != parts[1] || !MessageDigest.isEqual(grant.digest, digest(token))) unavailable()
    }

    /** 신규 발급에는 설정에서 명시한 키만 사용한다. */
    internal fun issuingKey(): String = issuingKeyId?.takeIf { it in keys } ?: keyUnavailable()

    /** 최초 발급과 복구에서 저장된 대상과 키 식별자로 동일 토큰을 재구성한다. */
    internal fun token(keyId: String, id: UUID, story: UUID): String {
        val key = keys[keyId] ?: keyUnavailable()
        return "fl1.$keyId.$id." + Base64.getUrlEncoder().withoutPadding().encodeToString(signature(key, id, story))
    }

    /** 원문 토큰과 분리한 고정 길이 검증 증거를 계산한다. */
    internal fun digest(token: String): ByteArray = MessageDigest.getInstance("SHA-256").digest(token.toByteArray(Charsets.US_ASCII))

    /** 기존 읽기 토큰과 동일한 전체 HMAC을 고정 형식으로 계산한다. */
    private fun signature(key: ByteArray, id: UUID, story: UUID): ByteArray {
        val mac = Mac.getInstance("HmacSHA256").apply { init(SecretKeySpec(key, "HmacSHA256")) }
        return mac.doFinal("friend-link-v1\n$id\n$story".toByteArray(Charsets.US_ASCII))
    }

    /** 필요한 키가 없을 때 검증하거나 발급한 것처럼 처리하지 않는다. */
    private fun keyUnavailable(): Nothing = throw ApiFailure(HttpStatus.SERVICE_UNAVAILABLE, "SHARE_KEY_UNAVAILABLE", "공유 링크 설정을 확인해 주세요.")

    /** 실패 원인을 token 원문과 함께 공개하지 않는다. */
    private fun unavailable(): Nothing = throw ApiFailure(HttpStatus.NOT_FOUND, "SHARE_TARGET_UNAVAILABLE", "공유 대상을 확인할 수 없어요.")
}
