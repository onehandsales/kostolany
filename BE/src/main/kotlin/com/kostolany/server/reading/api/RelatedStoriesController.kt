package com.kostolany.server.reading.api
import com.kostolany.server.reading.application.RelatedStories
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
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RestController
import java.util.UUID
/** 관련 글 조회의 필수 section과 페이지 입력을 경계에서 검사한다. */
@RestController
class RelatedStoriesController(private val queries: RelatedStories) {
    /** 원문별 두 슬롯을 지원하고 다른 탐색 API로 범위를 넓히지 않는다. */
    @GetMapping("/v1/stories/{storyId}/related-stories")
    fun read(@PathVariable storyId: UUID, @AuthenticationPrincipal identity: VerifiedIdentity?, request: HttpServletRequest): PageResult<StoryCard> {
        val query = PageParameters(request, setOf("section", "cursor", "limit"))
        val section = query.value("section") ?: queryInvalid("/query/section")
        if (section !in setOf("moreFromAuthor", "related")) queryInvalid("/query/section")
        return database(false) { queries.read(identity?.authSubject, storyId, section, query.page()) }
    }
}

/** 실제 관련 글 경로 하나만 기존 공개 인증 선택 정책에 연결한다. */
@Configuration(proxyBeanMethods = false)
class RelatedStoryEndpoints {
    /** 잘못된 bearer를 guest로 낮추지 않고 GET body 정책을 유지한다. */
    @Bean
    fun relatedStoryPolicy(): AppEndpointPolicy = AppEndpointPolicy("GET", "/v1/stories/{storyId}/related-stories", authenticationRequired = false)
}
