package com.kostolany.onboarding

import com.fasterxml.jackson.databind.ObjectMapper
import com.kostolany.server.onboarding.application.OnboardingProperties
import com.kostolany.server.onboarding.domain.OnboardingTransitions
import com.kostolany.server.shared.infrastructure.PaginationProperties
import com.kostolany.server.shared.infrastructure.SnapshotPages
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.boot.test.context.runner.ApplicationContextRunner
import org.springframework.context.annotation.Configuration
import java.security.SecureRandom
import java.util.Base64

/** 공개 전이표와 새 설정의 안전한 바인딩을 순수 규칙·실제 Boot 바인딩으로 검증한다. */
class OnboardingRulesTest {
    /** FE 왕복 표의 모든 목적지와 표시 조합을 명시 행렬로 대조한다. */
    @Test
    fun allowedTransitionsMatchAllDisplayBranches() {
        val states = listOf("welcome", "interests", "following", "notifications", "membership", "complete")
        val base = mapOf("welcome" to setOf("welcome", "interests"), "interests" to setOf("welcome", "interests", "following"), "following" to setOf("interests", "following", "notifications"), "notifications" to setOf("following", "notifications", "membership"), "membership" to setOf("notifications", "membership", "complete"), "complete" to emptySet())
        for (welcome in listOf(false, true)) {
            for (membership in listOf(false, true)) {
                for (state in states) {
                    var expected = base.getValue(state)
                    if (!welcome) expected = if (state == "welcome") emptySet() else expected - "welcome"
                    if (!membership) {
                        expected = when (state) {
                            "membership" -> emptySet()
                            "notifications" -> setOf("following", "notifications", "complete")
                            else -> expected
                        }
                    }
                    assertEquals(expected, OnboardingTransitions.allowed(state, welcome, membership), "$state/$welcome/$membership")
                }
            }
        }
        assertEquals(emptySet<String>(), OnboardingTransitions.allowed(null, true, true))
    }

    /** 페이지 비밀은 필수이며 오류 메시지에 원문을 담지 않고 모든 유효 길이를 허용한다. */
    @Test
    fun paginationKeyIsExplicitAndSafe() {
        for (value in listOf(null, "", "private-invalid-key", Base64.getEncoder().encodeToString(ByteArray(31)), Base64.getEncoder().encodeToString(ByteArray(65)))) {
            val failure = assertThrows(IllegalArgumentException::class.java) { SnapshotPages(PaginationProperties(value), ObjectMapper()) }
            assertEquals("app.pagination.signing-key invalid", failure.message)
        }
        for (size in listOf(32, 64)) assertEquals(size, PaginationProperties(Base64.getEncoder().encodeToString(SecureRandom().generateSeed(size))).key().size)
    }

    /** 알 수 없는 새 설정과 잘못된 boolean은 기본값으로 보정되지 않는다. */
    @Test
    fun typedSettingsRejectUnknownOrMalformedValues() {
        val runner = ApplicationContextRunner().withUserConfiguration(OnboardingSettingsFixture::class.java)
        runner.run { c -> assertEquals(OnboardingProperties(), c.getBean(OnboardingProperties::class.java)) }
        for (property in listOf("app.onboarding.unknown=true", "app.onboarding.show-welcome=unexpected", "app.pagination.unknown=private-marker")) runner.withPropertyValues(property).run { c -> assertFalse(c.startupFailure == null) }
        runner.withPropertyValues("app.onboarding.show-welcome=false", "app.onboarding.show-membership=false").run { c -> assertEquals(OnboardingProperties(false, false), c.getBean(OnboardingProperties::class.java)) }
    }
}

/** 제품 DB나 공급자 없이 실제 설정 바인딩만 실행하는 시험 구성이다. */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(OnboardingProperties::class, PaginationProperties::class)
class OnboardingSettingsFixture
