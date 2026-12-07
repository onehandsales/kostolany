package com.kostolany.server.discovery.api
import com.kostolany.server.account.application.database
import com.kostolany.server.catalog.application.Topic
import com.kostolany.server.discovery.application.DiscoveryQueries
import com.kostolany.server.discovery.application.Recommendation
import com.kostolany.server.shared.api.AppEndpointPolicy
import com.kostolany.server.shared.api.PageParameters
import com.kostolany.server.shared.application.PageResult
import com.kostolany.server.shared.application.VerifiedIdentity
import jakarta.servlet.http.HttpServletRequest
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RestController
/** 공개 조회에도 잘못된 bearer를 허용하지 않는 기존 인증 경계를 적용한다. */
@RestController
class DiscoveryController(private val queries: DiscoveryQueries) {
    /** 토픽 GET은 실제 카탈로그만 읽고 개인 선택이나 진행을 생성하지 않는다. */
    @GetMapping("/v1/topics")
    fun topics(@AuthenticationPrincipal identity: VerifiedIdentity?, request: HttpServletRequest): PageResult<Topic> {
        val input = PageParameters(request, setOf("limit", "cursor")).page()
        return database(false) { queries.topics(input, identity?.authSubject) }
    }

    /** 추천의 문맥·종류·페이지를 명시적으로 파싱하고 공개 query에 전달한다. */
    @GetMapping("/v1/recommendations")
    fun recommendations(@AuthenticationPrincipal identity: VerifiedIdentity?, request: HttpServletRequest): PageResult<Recommendation> {
        val params = PageParameters(request, setOf("limit", "cursor", "context", "kind"))
        return database(false) { queries.recommendations(params.page(), identity?.authSubject, params.value("context") ?: "explore", params.value("kind") ?: "all") }
    }
}

/** 구현한 두 공개 GET만 보안 정책에 등록하고 다른 탐색 경로는 열지 않는다. */
@Configuration(proxyBeanMethods = false)
class DiscoveryEndpoints {
    /** 공개 토픽 조회는 요청 본문 없이 처리한다. */
    @Bean
    fun topicsPolicy(): AppEndpointPolicy = AppEndpointPolicy("GET", "/v1/topics", authenticationRequired = false)

    /** 추천 조회의 인증 선택은 잘못된 토큰을 guest로 강등하지 않는다. */
    @Bean
    fun recommendationsPolicy(): AppEndpointPolicy = AppEndpointPolicy("GET", "/v1/recommendations", authenticationRequired = false)
}
