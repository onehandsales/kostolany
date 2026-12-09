package com.kostolany.server.sharing.infrastructure
import org.springframework.boot.context.properties.ConfigurationProperties
import java.util.Base64
/** 일반 읽기는 키 없이 허용하되 선택한 공유 token의 검증은 독립 키를 요구한다. */
@ConfigurationProperties("app.friend-links", ignoreUnknownFields = false)
class FriendLinkProperties(val keys: Map<String, String> = emptyMap()) {
    /** 잘못된 키 설정은 비밀값을 포함하지 않은 오류로 시작을 거절한다. */
    fun decoded(): Map<String, ByteArray> = keys.mapValues { (id, value) ->
        require(id.matches(Regex("[A-Za-z0-9_-]{1,64}"))) { "app.friend-links.keys invalid" }
        val bytes = try {
            Base64.getDecoder().decode(value)
        } catch (_: IllegalArgumentException) {
            byteArrayOf()
        }
        require(bytes.size in 32..64) { "app.friend-links.keys invalid" }
        bytes
    }
}
