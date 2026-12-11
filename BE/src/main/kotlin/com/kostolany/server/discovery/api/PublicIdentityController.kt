package com.kostolany.server.discovery.api

import com.kostolany.server.catalog.application.Target
import com.kostolany.server.collections.application.ListView
import com.kostolany.server.discovery.application.IdentityStories
import com.kostolany.server.discovery.application.PublicIdentity
import com.kostolany.server.discovery.application.PublicIdentityQueries
import com.kostolany.server.discovery.application.Recommendation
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
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

/** 신원 경로의 종류와 입력을 검증한 뒤 제품 공개 조회에 전달한다. */
@RestController
class PublicIdentityController(private val queries: PublicIdentityQueries) {
    /** 공개 About과 현재 탭 접근을 같은 신원 원본으로 조회한다. */
    @GetMapping("/v1/identities/{kind}/{identityId}")
    fun profile(@AuthenticationPrincipal identity: VerifiedIdentity?, @PathVariable kind: String, @PathVariable identityId: UUID, request: HttpServletRequest): PublicIdentity {
        PageParameters(request, emptySet())
        val target = target(kind, identityId)
        return database(false) { queries.profile(identity?.authSubject, target) }
    }

    /** 요청 공개 범위를 검증한 뒤 현재 발행 카드 목록을 조회한다. */
    @GetMapping("/v1/identities/{kind}/{identityId}/stories")
    fun stories(@AuthenticationPrincipal identity: VerifiedIdentity?, @PathVariable kind: String, @PathVariable identityId: UUID, request: HttpServletRequest): IdentityStories {
        val params = PageParameters(request, setOf("cursor", "limit", "visibility"))
        val visibility = params.value("visibility") ?: "public"
        if (visibility !in setOf("public", "unlisted")) queryInvalid("/visibility")
        val input = params.page()
        val target = target(kind, identityId)
        return database(false) { queries.stories(identity?.authSubject, target, visibility, input) }
    }

    /** 공개 목록 요청에는 정해진 페이지 입력만 허용한다. */
    @GetMapping("/v1/identities/{kind}/{identityId}/lists")
    fun lists(@AuthenticationPrincipal identity: VerifiedIdentity?, @PathVariable kind: String, @PathVariable identityId: UUID, request: HttpServletRequest): PageResult<ListView> {
        val input = PageParameters(request, setOf("cursor", "limit")).page()
        val target = target(kind, identityId)
        return database(false) { queries.lists(identity?.authSubject, target, input) }
    }

    /** 공개 역관계 또는 정관계를 조회하고 방향 생략을 허용하지 않는다. */
    @GetMapping("/v1/identities/{kind}/{identityId}/relationships")
    fun relationships(@AuthenticationPrincipal identity: VerifiedIdentity?, @PathVariable kind: String, @PathVariable identityId: UUID, request: HttpServletRequest): PageResult<Recommendation> {
        val params = PageParameters(request, setOf("cursor", "limit", "direction"))
        val direction = params.value("direction")
        if (direction == null || direction !in setOf("followers", "following")) queryInvalid("/direction")
        val input = params.page()
        val target = target(kind, identityId)
        return database(false) { queries.relationships(identity?.authSubject, target, direction, input) }
    }

    /** writer와 Publication 외의 종류는 종류 추측 없이 거절한다. */
    private fun target(kind: String, id: UUID): Target {
        if (kind !in setOf("writer", "publication")) queryInvalid("/kind")
        return Target(kind, id)
    }
}

/** 공개 신원의 제품 GET만 명시적으로 인증과 본문 정책에 등록한다. */
@Configuration(proxyBeanMethods = false)
class PublicIdentityEndpoints {
    /** guest는 허용하되 전달한 bearer는 기존 검증을 거친다. */
    @Bean
    fun publicIdentityPolicy(): AppEndpointPolicy = AppEndpointPolicy("GET", "/v1/identities/{kind}/{identityId}", authenticationRequired = false)

    /** 공개 글 경로의 소유자 전용 투영은 application에서 다시 제한한다. */
    @Bean
    fun publicIdentityStoriesPolicy(): AppEndpointPolicy = AppEndpointPolicy("GET", "/v1/identities/{kind}/{identityId}/stories", authenticationRequired = false)

    /** 공개 목록 GET도 body와 bearer 검증 정책에 등록한다. */
    @Bean
    fun publicIdentityListsPolicy(): AppEndpointPolicy = AppEndpointPolicy("GET", "/v1/identities/{kind}/{identityId}/lists", authenticationRequired = false)

    /** 공개 관계의 조회자 개인정보는 application에서 해당 actor로 제한한다. */
    @Bean
    fun publicIdentityRelationshipsPolicy(): AppEndpointPolicy = AppEndpointPolicy("GET", "/v1/identities/{kind}/{identityId}/relationships", authenticationRequired = false)
}
