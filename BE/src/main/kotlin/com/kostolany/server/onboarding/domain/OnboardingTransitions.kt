package com.kostolany.server.onboarding.domain
/** FE의 실제 왕복 흐름만 허용하며 저장·외부 SDK에 의존하지 않는 전이 규칙이다. */
object OnboardingTransitions {
    /** 표시 조건에 따른 현재 단계의 모든 허용 목적지를 반환한다. */
    fun allowed(current: String?, welcome: Boolean, membership: Boolean): Set<String> = when (current) {
        "welcome" -> if (welcome) setOf("welcome", "interests") else emptySet()
        "interests" -> setOf("interests", "following") + if (welcome) setOf("welcome") else emptySet()
        "following" -> setOf("following", "interests", "notifications")
        "notifications" -> setOf("notifications", "following", if (membership) "membership" else "complete")
        "membership" -> if (membership) setOf("membership", "notifications", "complete") else emptySet()
        else -> emptySet()
    }
}
