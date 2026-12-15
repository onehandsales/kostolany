package com.kostolany.server.analytics.api

import com.kostolany.server.analytics.application.LifetimeStats
import com.kostolany.server.analytics.application.MonthlyStats
import com.kostolany.server.analytics.application.STATS_CURSOR_MAX
import com.kostolany.server.analytics.application.StatsSort
import com.kostolany.server.analytics.application.StoryStatsQueries
import com.kostolany.server.analytics.application.invalidStatsCursor
import com.kostolany.server.shared.api.AppEndpointPolicy
import com.kostolany.server.shared.api.PageParameters
import com.kostolany.server.shared.api.queryInvalid
import com.kostolany.server.shared.application.VerifiedIdentity
import jakarta.servlet.http.HttpServletRequest
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RestController

private const val MONTHLY_STATS = "/v1/me/story-stats/monthly"
private const val LIFETIME_STATS = "/v1/me/story-stats/lifetime"

/** 인증된 작성자와 계약에 있는 조회 조건만 통계 서비스에 전달한다. */
@RestController
internal class StoryStatsController(private val stats: StoryStatsQueries) {
    /** 월간 조회는 월 하나만 받고 다른 계정이나 기기 선택 상태를 받지 않는다. */
    @GetMapping(MONTHLY_STATS)
    fun monthly(@AuthenticationPrincipal identity: VerifiedIdentity, request: HttpServletRequest): MonthlyStats {
        PageParameters(request, setOf("month"))
        return stats.monthly(identity, request.getParameter("month"))
    }

    /** 누적 조회의 정렬과 페이지 한도를 공통 HTTP 입력 검사와 함께 적용한다. */
    @GetMapping(LIFETIME_STATS)
    fun lifetime(@AuthenticationPrincipal identity: VerifiedIdentity, request: HttpServletRequest): LifetimeStats {
        val parameters = PageParameters(request, setOf("sort", "limit", "cursor"))
        val sort = parameters.value("sort") ?: "latest"
        val order = StatsSort.entries.firstOrNull { it.value == sort } ?: queryInvalid("/sort")
        return stats.lifetime(identity, order, parameters.page(STATS_CURSOR_MAX, ::invalidStatsCursor))
    }
}

/** 두 통계 GET에 기존 JWT·본문 거절·캐시 정책을 적용한다. */
@Configuration(proxyBeanMethods = false)
internal class StoryStatsPolicies {
    /** 본인 월간 조회를 공통 인증 경계에 등록한다. */
    @Bean
    fun monthlyStatsPolicy() = AppEndpointPolicy("GET", MONTHLY_STATS)

    /** 본인 누적 조회를 공통 인증 경계에 등록한다. */
    @Bean
    fun lifetimeStatsPolicy() = AppEndpointPolicy("GET", LIFETIME_STATS)
}
