package com.kostolany.server.discovery.api

import com.kostolany.server.discovery.application.Curation
import com.kostolany.server.discovery.application.TopicDetail
import com.kostolany.server.discovery.application.TopicDiscoveryQueries
import com.kostolany.server.reading.application.StoryCard
import com.kostolany.server.shared.api.AppEndpointPolicy
import com.kostolany.server.shared.api.PageParameters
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

/** 현재 카탈로그의 토픽 읽기 경로를 제공한다. */
@RestController
class TopicDiscoveryController(private val queries: TopicDiscoveryQueries) {
    /** 단건 요청의 잘못된 입력을 전송 경계에서 확인한다. */
    @GetMapping("/v1/topics/{topicId}")
    fun detail(@AuthenticationPrincipal identity: VerifiedIdentity?, @PathVariable topicId: UUID, request: HttpServletRequest): TopicDetail {
        PageParameters(request, emptySet())
        return database(false) { queries.detail(identity?.authSubject, topicId) }
    }

    /** 커서를 현재 토픽의 공개 추천 목록에 연결한다. */
    @GetMapping("/v1/topics/{topicId}/stories")
    fun stories(@AuthenticationPrincipal identity: VerifiedIdentity?, @PathVariable topicId: UUID, request: HttpServletRequest): PageResult<StoryCard> {
        val input = PageParameters(request, setOf("cursor", "limit")).page()
        return database(false) { queries.stories(identity?.authSubject, topicId, input) }
    }

    /** 현재 공개 원본 목록과 연결된 미리보기를 반환한다. */
    @GetMapping("/v1/curations/{curationId}")
    fun curation(@AuthenticationPrincipal identity: VerifiedIdentity?, @PathVariable curationId: UUID, request: HttpServletRequest): Curation {
        PageParameters(request, emptySet())
        return database(false) { queries.curation(identity?.authSubject, curationId) }
    }
}

/** 제품에 등록한 공개 읽기 경로의 인증과 빈 본문 정책을 설정한다. */
@Configuration(proxyBeanMethods = false)
class TopicDiscoveryEndpoints {
    /** guest를 허용하고 전달받은 인증은 검증한다. */
    @Bean
    fun topicDetailPolicy(): AppEndpointPolicy = AppEndpointPolicy("GET", "/v1/topics/{topicId}", authenticationRequired = false)

    /** 토픽 글 목록에도 같은 공개 인증과 GET 본문 정책을 적용한다. */
    @Bean
    fun topicStoriesPolicy(): AppEndpointPolicy = AppEndpointPolicy("GET", "/v1/topics/{topicId}/stories", authenticationRequired = false)

    /** 큐레이션 미리보기에도 선택 인증과 GET 본문 검사를 적용한다. */
    @Bean
    fun curationPreviewPolicy(): AppEndpointPolicy = AppEndpointPolicy("GET", "/v1/curations/{curationId}", authenticationRequired = false)
}
