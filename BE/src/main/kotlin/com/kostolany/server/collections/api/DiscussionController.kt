package com.kostolany.server.collections.api

import com.kostolany.server.collections.application.DiscussionQueries
import com.kostolany.server.collections.application.DiscussionView
import com.kostolany.server.collections.application.ResponseContextView
import com.kostolany.server.collections.application.ResponseView
import com.kostolany.server.collections.application.ResponsesPage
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

/** 토론 전송 계약만 해석하고 현재 권한과 읽기 거래는 application에 위임한다. */
@RestController
class DiscussionController(private val queries: DiscussionQueries) {
    /** 직접 응답 이동은 추가 query나 알림 읽음 입력을 받지 않는다. */
    @GetMapping("/v1/responses/{responseId}")
    fun detail(@PathVariable responseId: UUID, @AuthenticationPrincipal identity: VerifiedIdentity?, request: HttpServletRequest): ResponseContextView {
        PageParameters(request, emptySet())
        return database(false) { queries.detail(identity?.authSubject, responseId) }
    }

    /** 부모의 직접 자식 페이지에 필요한 입력만 받고 펼침 상태는 서버에 저장하지 않는다. */
    @GetMapping("/v1/responses/{responseId}/replies")
    fun replies(@PathVariable responseId: UUID, @AuthenticationPrincipal identity: VerifiedIdentity?, request: HttpServletRequest): PageResult<ResponseView> {
        val page = PageParameters(request, setOf("limit", "cursor")).page()
        return database(false) { queries.replies(identity?.authSubject, responseId, page) }
    }

    /** 미리보기와 정렬 및 페이지 입력은 허용한 query만 받는다. */
    @GetMapping("/v1/discussions/{kind}/{targetId}/responses")
    fun roots(@PathVariable kind: String, @PathVariable targetId: UUID, @AuthenticationPrincipal identity: VerifiedIdentity?, request: HttpServletRequest): ResponsesPage {
        val query = PageParameters(request, setOf("sort", "preview", "limit", "cursor"))
        val sort = query.value("sort") ?: "relevant"
        if (sort !in setOf("relevant", "recent")) queryInvalid("/sort")
        val preview = query.value("preview") ?: "false"
        if (preview !in setOf("true", "false")) queryInvalid("/preview")
        val target = clapTarget(kind, targetId)
        val page = query.page()
        return database(false) { queries.roots(identity?.authSubject, target, sort, preview == "true", page) }
    }

    /** guest를 허용하되 잘못된 bearer와 알 수 없는 입력은 기존 필터에서 거절한다. */
    @GetMapping("/v1/discussions/{kind}/{targetId}")
    fun read(@PathVariable kind: String, @PathVariable targetId: UUID, @AuthenticationPrincipal identity: VerifiedIdentity?, request: HttpServletRequest): DiscussionView {
        PageParameters(request, emptySet())
        val target = clapTarget(kind, targetId)
        return database(false) { queries.read(identity?.authSubject, target) }
    }
}

/** 토론 조회는 선택 인증과 본문 없는 GET 정책을 제품 필터에 등록한다. */
@Configuration(proxyBeanMethods = false)
class DiscussionEndpoints {
    /** 직접 응답 이동은 대상의 현재 공개 범위에 따라 선택 인증을 판정한다. */
    @Bean
    fun discussionDetailPolicy() = AppEndpointPolicy("GET", "/v1/responses/{responseId}", authenticationRequired = false)

    /** 답글 읽기도 선택 인증과 본문 없는 GET 정책을 따른다. */
    @Bean
    fun discussionRepliesPolicy() = AppEndpointPolicy("GET", "/v1/responses/{responseId}/replies", authenticationRequired = false)

    /** 루트와 미리보기는 같은 읽기 endpoint를 사용하고 추가 쓰기 권한을 만들지 않는다. */
    @Bean
    fun discussionRootsPolicy() = AppEndpointPolicy("GET", "/v1/discussions/{kind}/{targetId}/responses", authenticationRequired = false)

    /** 공개 대상의 토론 상태를 읽되 업무 쓰기는 허용하지 않는다. */
    @Bean
    fun discussionReadPolicy() = AppEndpointPolicy("GET", "/v1/discussions/{kind}/{targetId}", authenticationRequired = false)
}
