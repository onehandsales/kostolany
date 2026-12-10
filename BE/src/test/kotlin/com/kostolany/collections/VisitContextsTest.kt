package com.kostolany.collections

import com.kostolany.server.collections.infrastructure.VisitClaims
import com.kostolany.server.collections.infrastructure.VisitContextProperties
import com.kostolany.server.collections.infrastructure.VisitContexts
import com.kostolany.server.shared.api.ApiFailure
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import java.security.SecureRandom
import java.time.Instant
import java.util.Base64
import java.util.UUID
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/** 독립 방문 서명의 설정과 키 교체 및 정규 payload 해석을 검증한다. */
class VisitContextsTest {
    private val key = SecureRandom().generateSeed(32)
    private val encoded = Base64.getEncoder().encodeToString(key)
    private val claims = VisitClaims(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), Instant.parse("2026-12-10T00:00:00.123Z"), 4, 7)

    /** 발급 키 교체 시 보존된 검증 키만 과거 문맥을 계속 확인한다. */
    @Test
    fun rotationAndSessionBinding() {
        val old = VisitContexts(VisitContextProperties("old", mapOf("old" to encoded)))
        val nextKey = Base64.getEncoder().encodeToString(SecureRandom().generateSeed(32))
        val next = VisitContexts(VisitContextProperties("next", mapOf("old" to encoded, "next" to nextKey)))
        val token = old.issue(claims)
        assertEquals(claims, next.verify(token, claims.actor, claims.session))
        assertNotEquals(token, next.issue(claims))
        val removed = VisitContexts(VisitContextProperties("next", mapOf("next" to nextKey)))
        assertEquals("VALIDATION_FAILED", assertThrows(ApiFailure::class.java) { removed.verify(token, claims.actor, claims.session) }.code)
        assertEquals("INVALID_SESSION", assertThrows(ApiFailure::class.java) { next.verify(token, claims.actor, UUID.randomUUID()) }.code)
        assertEquals("INVALID_SESSION", assertThrows(ApiFailure::class.java) { next.verify(token, UUID.randomUUID(), claims.session) }.code)
    }

    /** MAC가 유효해도 비정규 UUID와 숫자 및 목적이 다른 문맥은 거절한다. */
    @Test
    fun signedMalformedPayloadsAndPurpose() {
        val verifier = VisitContexts(VisitContextProperties("test", mapOf("test" to encoded)))
        val valid = listOf(claims.actor.toString(), claims.session.toString(), claims.story.toString(), claims.observedAt.toEpochMilli().toString(), "4", "7")
        for ((index, bad) in listOf(0 to "not-uuid", 1 to "AAAAAAAA-0000-4000-8000-000000000000", 3 to "-1", 4 to "01", 5 to "9007199254740992", 5 to "1e0", 2 to "개인 문맥")) {
            val parts = valid.toMutableList().apply { this[index] = bad }
            assertEquals("VALIDATION_FAILED", assertThrows(ApiFailure::class.java) { verifier.verify(signed(parts.joinToString("|")), claims.actor, claims.session) }.code)
        }
        for (payload in listOf(valid.dropLast(1).joinToString("|"), valid.joinToString("|") + "|extra")) assertThrows(ApiFailure::class.java) { verifier.verify(signed(payload), claims.actor, claims.session) }
        val token = verifier.issue(claims)
        for (malformed in listOf(token + "=", token.replace("visit-v1", "friend-v1"), token.replace(".test.", ".unknown."), token.dropLast(1), "x".repeat(2049))) assertThrows(ApiFailure::class.java) { verifier.verify(malformed, claims.actor, claims.session) }
        val max = claims.copy(generation = 9007199254740991L, boundary = 9007199254740991L)
        assertEquals(max, verifier.verify(verifier.issue(max), max.actor, max.session))
    }

    /** 키 미설정은 발급과 검증을 닫으며 잘못된 설정 오류에 비밀값을 넣지 않는다. */
    @Test
    fun missingAndInvalidConfiguration() {
        val missing = VisitContexts(VisitContextProperties())
        assertEquals("WRITE_RETRY_REQUIRED", assertThrows(ApiFailure::class.java) { missing.issue(claims) }.code)
        assertEquals("WRITE_RETRY_REQUIRED", assertThrows(ApiFailure::class.java) { missing.verify("unused", claims.actor, claims.session) }.code)
        for (properties in listOf(VisitContextProperties("absent", mapOf("test" to encoded)), VisitContextProperties("bad.id", mapOf("bad.id" to encoded)), VisitContextProperties("test", mapOf("test" to "private-invalid-value")), VisitContextProperties("test", mapOf("test" to Base64.getEncoder().encodeToString(ByteArray(31)))))) {
            val failure = assertThrows(IllegalArgumentException::class.java) { VisitContexts(properties) }
            assertFalse(failure.message.orEmpty().contains(encoded))
            assertFalse(failure.message.orEmpty().contains("private-invalid-value"))
        }
    }

    /** 시험 키로 malformed payload를 직접 서명하여 MAC 이후 검사까지 도달한다. */
    private fun signed(payload: String): String {
        val encoder = Base64.getUrlEncoder().withoutPadding()
        val value = "visit-v1.test.${encoder.encodeToString(payload.toByteArray(Charsets.UTF_8))}"
        val signature = Mac.getInstance("HmacSHA256").apply { init(SecretKeySpec(key, "HmacSHA256")) }.doFinal(value.toByteArray(Charsets.US_ASCII))
        return "$value.${encoder.encodeToString(signature)}"
    }
}
