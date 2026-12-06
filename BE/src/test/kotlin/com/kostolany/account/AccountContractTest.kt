package com.kostolany.account

import com.kostolany.server.account.domain.ProfileText
import com.kostolany.server.account.infrastructure.CurrentAuthUserProperties
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** 네트워크와 DB 없이 프로필 문자 및 Auth 설정의 경계값을 직접 검사한다. */
class AccountContractTest {
    /** Java 공백과 다른 NBSP·FEFF 및 결합 문자·고립 surrogate를 구별한다. */
    @Test
    fun profileUnicodeMatchesFrontendNormalization() {
        assertEquals("가 이름", ProfileText.name("\uFEFF가\u00A0 \t이름\uFEFF"))
        assertEquals("첫 줄\n둘째\n셋째", ProfileText.bio("\u00A0첫 줄\r\n둘째\r셋째\uFEFF"))
        assertTrue(ProfileText.valid(ProfileText.name("가".repeat(50)), 1, 50))
        assertTrue(ProfileText.valid("😀".repeat(50), 1, 50))
        assertFalse(ProfileText.valid("😀".repeat(51), 1, 50))
        assertFalse(ProfileText.valid("\uD800", 1, 50))
        assertFalse(ProfileText.valid("\uDC00", 1, 50))
        for (code in (0..31).filter { it != 9 && it != 10 } + 127) assertFalse(ProfileText.valid(code.toChar().toString(), 0, 160))
        assertTrue(ProfileText.valid("\t\n", 0, 160))
    }

    /** 현재 사용자 조회 설정은 비어 있거나 비밀 키 유형이면 안전하게 실패한다. */
    @Test
    fun authLookupRequiresExplicitPublishableKey() {
        CurrentAuthUserProperties("sb_publishable_synthetic").validate()
        for (key in listOf("", "sb_secret_private", "legacy-or-service-role", "sb_publishable_\nprivate")) {
            val failure = assertThrows(IllegalArgumentException::class.java) { CurrentAuthUserProperties(key).validate() }
            assertEquals("app.auth-user.publishable-key invalid", failure.message)
            assertFalse(CurrentAuthUserProperties(key).toString().contains("private"))
        }
    }
}
