package com.kostolany.server.discovery.api

import com.kostolany.server.discovery.application.BrowseQueries
import com.kostolany.server.discovery.application.Explore
import com.kostolany.server.discovery.application.SearchQueries
import com.kostolany.server.reading.application.StoryCard
import com.kostolany.server.shared.api.AppEndpointPolicy
import com.kostolany.server.shared.api.PageParameters
import com.kostolany.server.shared.api.queryInvalid
import com.kostolany.server.shared.application.PageResult
import com.kostolany.server.shared.application.VerifiedIdentity
import com.kostolany.server.shared.application.database
import jakarta.servlet.http.HttpServletRequest
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RestController

/** 홈과 탐색 및 검색의 요청을 검증하고 해당 공개 읽기에 전달한다. */
@RestController
class BrowseController(private val queries: BrowseQueries, private val searches: SearchQueries) {
    /** 탭 값과 공통 페이지 조건을 확인한다. */
    @GetMapping("/v1/feed")
    fun feed(@AuthenticationPrincipal identity: VerifiedIdentity?, request: HttpServletRequest): PageResult<StoryCard> {
        val parameters = PageParameters(request, setOf("view", "cursor", "limit"))
        val view = parameters.value("view") ?: "forYou"
        if (view !in setOf("forYou", "following", "featured")) queryInvalid("/view")
        val input = parameters.page()
        return database(false) { queries.feed(identity?.authSubject, view, input) }
    }

    /** 조건 없는 탐색 요청에 현재 섹션을 반환한다. */
    @GetMapping("/v1/explore")
    fun explore(@AuthenticationPrincipal identity: VerifiedIdentity?, request: HttpServletRequest): Explore {
        PageParameters(request, emptySet())
        return database(false) { queries.explore(identity?.authSubject) }
    }

    /** 명시한 빈 검색어를 허용하고 정규화 전에 원시 UTF-16 한도를 확인한다. */
    @GetMapping("/v1/search")
    fun search(@AuthenticationPrincipal identity: VerifiedIdentity?, request: HttpServletRequest): PageResult<*> {
        val parameters = PageParameters(request, setOf("q", "kind", "cursor", "limit"))
        val query = request.getParameter("q") ?: queryInvalid("/q")
        if (query.length > 100) queryInvalid("/q")
        val kind = parameters.value("kind") ?: queryInvalid("/kind")
        if (kind !in setOf("stories", "people", "publications", "topics", "lists")) queryInvalid("/kind")
        val input = parameters.page()
        return database(false) { searches.read(identity?.authSubject, kind, query, input) }
    }
}

/** 홈과 탐색 및 검색에 선택 인증과 빈 요청 본문 정책을 설정한다. */
@Configuration(proxyBeanMethods = false)
class BrowseEndpoints {
    /** guest 요청은 허용하며 전달된 자격은 기존 검증 경계를 지난다. */
    @Bean
    fun feedPolicy(): AppEndpointPolicy = AppEndpointPolicy("GET", "/v1/feed", authenticationRequired = false)

    /** 탐색에도 선택 인증과 공통 조회 정책을 적용한다. */
    @Bean
    fun explorePolicy(): AppEndpointPolicy = AppEndpointPolicy("GET", "/v1/explore", authenticationRequired = false)

    /** 검색의 요청 본문과 선택 인증도 공통 정책으로 검사한다. */
    @Bean
    fun searchPolicy(): AppEndpointPolicy = AppEndpointPolicy("GET", "/v1/search", authenticationRequired = false)
}
