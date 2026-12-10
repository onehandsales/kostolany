package com.kostolany.server.collections.infrastructure

import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.shared.api.RetryHint
import com.kostolany.server.shared.api.queryInvalid
import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Component
import java.security.MessageDigest
import java.time.Instant
import java.util.Base64
import java.util.UUID
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/** 방문 문맥 키는 JWT와 cursor 및 공유 링크 키와 독립적으로 주입한다. */
@ConfigurationProperties("app.visit-context", ignoreUnknownFields = false)
class VisitContextProperties(val activeKeyId: String = "", val keys: Map<String, String> = emptyMap()) {
    /** 잘못된 설정은 비밀값 없이 시작을 거절하고 미설정 일반 조회는 허용한다. */
    fun decoded(): Map<String, ByteArray> {
        require(activeKeyId.isEmpty() && keys.isEmpty() || activeKeyId in keys) { "app.visit-context active key invalid" }
        return keys.mapValues { (id, value) ->
            require(id.matches(Regex("[A-Za-z0-9_-]{1,64}"))) { "app.visit-context key id invalid" }
            val bytes = try {
                Base64.getDecoder().decode(value)
            } catch (_: IllegalArgumentException) {
                byteArrayOf()
            }
            require(bytes.size in 32..64) { "app.visit-context key invalid" }
            bytes
        }
    }
}

/** 검증된 방문 문맥은 사용자와 인증 수명 및 두 삭제 경계를 결속한다. */
data class VisitClaims(val actor: UUID, val session: UUID, val story: UUID, val observedAt: Instant, val generation: Long, val boundary: Long)

/** 고정 wire 버전과 독립 키 식별자로 서버 관측 문맥을 인증하며 임의 TTL을 추가하지 않는다. */
@Component
class VisitContexts(private val properties: VisitContextProperties) {
    private val keys = properties.decoded()
    private val encoder = Base64.getUrlEncoder().withoutPadding()
    private val decoder = Base64.getUrlDecoder()

    /** 현재 서버 snapshot에서 확인한 값만 서명하고 토큰 원문을 저장하지 않는다. */
    fun issue(claims: VisitClaims): String {
        val key = keys[properties.activeKeyId] ?: unavailable()
        val value = listOf(claims.actor, claims.session, claims.story, claims.observedAt.toEpochMilli(), claims.generation, claims.boundary).joinToString("|")
        val signed = "visit-v1.${properties.activeKeyId}.${encoder.encodeToString(value.toByteArray(Charsets.US_ASCII))}"
        return "$signed.${encoder.encodeToString(mac(key, signed))}"
    }

    /** MAC를 먼저 확인한 뒤 정규 payload와 현재 인증 주체를 검사한다. */
    fun verify(token: String, actor: UUID, session: UUID): VisitClaims {
        if (keys.isEmpty()) unavailable()
        if (token.length !in 1..2048 || !token.matches(Regex("visit-v1\\.[A-Za-z0-9_-]{1,64}\\.[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]{43}"))) invalid()
        val parts = token.split('.')
        val key = keys[parts[1]] ?: invalid()
        val signature = decode(parts[3])
        if (!MessageDigest.isEqual(mac(key, parts.take(3).joinToString(".")), signature)) invalid()
        val bytes = decode(parts[2])
        if (bytes.any { it.toInt() !in 32..126 }) invalid()
        val values = bytes.toString(Charsets.US_ASCII).split('|')
        if (values.size != 6) invalid()
        val claims = VisitClaims(uuid(values[0]), uuid(values[1]), uuid(values[2]), Instant.ofEpochMilli(number(values[3])), number(values[4]), number(values[5]))
        if (claims.actor != actor || claims.session != session) throw ApiFailure(HttpStatus.UNAUTHORIZED, "INVALID_SESSION", "현재 인증 수명에 속한 방문 문맥이 필요합니다.")
        return claims
    }

    /** 비정규 base64 표현을 같은 명령의 별도 문자열로 허용하지 않는다. */
    private fun decode(text: String): ByteArray {
        val result = try {
            decoder.decode(text)
        } catch (_: IllegalArgumentException) {
            invalid()
        }
        if (encoder.encodeToString(result) != text) invalid()
        return result
    }

    /** 발급 형식의 UUID만 받아 서명 payload 해석을 고정한다. */
    private fun uuid(value: String): UUID {
        if (!value.matches(Regex("[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}"))) invalid()
        return UUID.fromString(value)
    }

    /** 삭제 경계와 관측 밀리초는 정규 안전 정수로 해석한다. */
    private fun number(value: String): Long {
        if (!value.matches(Regex("0|[1-9][0-9]{0,15}"))) invalid()
        return value.toLongOrNull()?.takeIf { it <= 9007199254740991L } ?: invalid()
    }

    /** wire 버전을 포함한 전체 문맥을 독립 HMAC 키로 인증한다. */
    private fun mac(key: ByteArray, value: String): ByteArray = Mac.getInstance("HmacSHA256").apply { init(SecretKeySpec(key, "HmacSHA256")) }.doFinal(value.toByteArray(Charsets.US_ASCII))

    /** 검증 오류는 토큰과 payload를 공개하지 않는다. */
    private fun invalid(): Nothing = queryInvalid("/visitContext")

    /** 키 미설정을 정상 방문이나 일반 링크 성공으로 바꾸지 않는다. */
    private fun unavailable(): Nothing = throw ApiFailure(HttpStatus.SERVICE_UNAVAILABLE, "WRITE_RETRY_REQUIRED", "방문 문맥을 사용할 수 없습니다.", RetryHint.LATER)
}
