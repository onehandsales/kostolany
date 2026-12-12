package com.kostolany.server.shared.infrastructure

import java.security.MessageDigest
import java.util.Base64
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/** 토큰의 용도를 MAC에 결속하고 정규 base64url만 받아들인다. */
internal class HmacTokens(key: ByteArray, private val purpose: String) {
    private val key = SecretKeySpec(key, "HmacSHA256")
    private val encoder = Base64.getUrlEncoder().withoutPadding()
    private val decoder = Base64.getUrlDecoder()

    /** 검증할 바이트와 해당 용도에서만 유효한 서명을 결합한다. */
    fun seal(bytes: ByteArray): String {
        val payload = encoder.encodeToString(bytes)
        return "$payload.${encoder.encodeToString(mac(payload))}"
    }

    /** 입력 크기와 서명을 확인한 뒤에만 본문을 해석할 바이트로 돌려준다. */
    fun open(token: String, maximum: Int): ByteArray? {
        if (token.length !in 1..maximum) return null
        val separator = token.indexOf('.')
        if (separator <= 0 || separator != token.lastIndexOf('.')) return null
        val payload = token.substring(0, separator)
        val signature = token.substring(separator + 1)
        return try {
            val bytes = decoder.decode(signature)
            if (!MessageDigest.isEqual(mac(payload), bytes) || encoder.encodeToString(bytes) != signature) return null
            decoder.decode(payload).takeIf { encoder.encodeToString(it) == payload }
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    /** 호출별 MAC을 생성해 동시에 서명하는 요청의 상태를 분리한다. */
    private fun mac(payload: String): ByteArray = Mac.getInstance("HmacSHA256").run {
        init(key)
        doFinal("$purpose:$payload".toByteArray(Charsets.UTF_8))
    }
}
