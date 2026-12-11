package com.kostolany.server.content.api

import com.kostolany.server.content.application.PublishingOptionsQueries
import com.kostolany.server.content.application.PublishingPublicationsPage
import com.kostolany.server.content.application.PublishingTopicsPage
import com.kostolany.server.shared.api.AppEndpointPolicy
import com.kostolany.server.shared.api.PageParameters
import com.kostolany.server.shared.api.invalidCatalogCursor
import com.kostolany.server.shared.api.queryInvalid
import com.kostolany.server.shared.application.VerifiedIdentity
import com.kostolany.server.shared.application.database
import jakarta.servlet.http.HttpServletRequest
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RestController

/** 발행 전에 선택 가능한 토픽과 본인의 Publication을 조회하는 경로를 제공한다. */
@RestController
class PublishingOptionsController(private val queries: PublishingOptionsQueries) {
    /** 원시 검색어의 길이와 반복 선택 ID를 확인한 뒤 현재 사전을 조회한다. */
    @GetMapping("/v1/publishing/topics")
    fun topics(@AuthenticationPrincipal identity: VerifiedIdentity, request: HttpServletRequest): PublishingTopicsPage {
        val params = PageParameters(request, setOf("q", "selectedIds", "limit", "cursor"), repeated = setOf("selectedIds"))
        val q = request.getParameter("q").orEmpty()
        if (q.length > 100) queryInvalid("/q")
        val selectedIds = params.repeatedIds("selectedIds", 5)
        val input = params.page(::invalidCatalogCursor)
        return database(false) { queries.topics(identity.authSubject, q, selectedIds, input) }
    }

    /** 요청 계정으로 현재 작성 가능한 Publication 목록을 읽는다. */
    @GetMapping("/v1/me/publishing/publications")
    fun publications(@AuthenticationPrincipal identity: VerifiedIdentity, request: HttpServletRequest): PublishingPublicationsPage {
        val input = PageParameters(request, setOf("limit", "cursor")).page(::invalidCatalogCursor)
        return database(false) { queries.publications(identity.authSubject, input) }
    }
}

/** 발행 사전의 HTTP 경로에 기본 인증과 GET 본문 정책을 적용한다. */
@Configuration(proxyBeanMethods = false)
class PublishingOptionsEndpoints {
    /** 발행 토픽 사전의 인증 필수 경로를 등록한다. */
    @Bean
    fun publishingTopicsPolicy(): AppEndpointPolicy = AppEndpointPolicy("GET", "/v1/publishing/topics")

    /** 발행 가능 Publication 목록의 인증 필수 경로를 등록한다. */
    @Bean
    fun publishingPublicationsPolicy(): AppEndpointPolicy = AppEndpointPolicy("GET", "/v1/me/publishing/publications")
}
