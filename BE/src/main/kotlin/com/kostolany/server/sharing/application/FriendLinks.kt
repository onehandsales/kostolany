package com.kostolany.server.sharing.application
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
/** 저장된 grant와 결속한 공유 문맥만 확인하며 회원 혜택이나 발급을 수행하지 않는다. */
@Service
class FriendLinks(private val repository: FriendGrantRepository, settings: FriendLinkProperties) {
    private val keys = settings.decoded()

    /** 서명 전 token의 주소나 권한을 신뢰하지 않고 고정 형식만 파싱한다. */
    fun verify(token: String?, story: UUID) {
        if (token == null) return
        if (keys.isEmpty()) throw ApiFailure(HttpStatus.SERVICE_UNAVAILABLE, "SHARE_KEY_UNAVAILABLE", "공유 링크 설정을 확인해 주세요.")
        val parts = token.split('.')
        if (parts.size != 4 || parts[0] != "fl1" || !parts[1].matches(Regex("[A-Za-z0-9_-]{1,64}")) || !parts[2].matches(Regex("[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}"))) unavailable()
        val key = keys[parts[1]] ?: unavailable()
        val signature = try {
            Base64.getUrlDecoder().decode(parts[3])
        } catch (_: IllegalArgumentException) {
            unavailable()
        }
        if (signature.size != 32 || Base64.getUrlEncoder().withoutPadding().encodeToString(signature) != parts[3]) unavailable()
        val mac = Mac.getInstance("HmacSHA256").apply { init(SecretKeySpec(key, "HmacSHA256")) }
        if (!MessageDigest.isEqual(mac.doFinal(("friend-link-v1\n" + parts[2] + "\n" + story).toByteArray(Charsets.US_ASCII)), signature)) unavailable()
        val grant = repository.find(UUID.fromString(parts[2])) ?: unavailable()
        if (grant.storyId != story || grant.keyId != parts[1] || !MessageDigest.isEqual(grant.digest, MessageDigest.getInstance("SHA-256").digest(token.toByteArray(Charsets.US_ASCII)))) unavailable()
    }

    /** 실패 원인을 token 원문과 함께 공개하지 않는다. */
    private fun unavailable(): Nothing = throw ApiFailure(HttpStatus.NOT_FOUND, "SHARE_TARGET_UNAVAILABLE", "공유 대상을 확인할 수 없어요.")
}
