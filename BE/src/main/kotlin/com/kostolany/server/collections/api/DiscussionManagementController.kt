package com.kostolany.server.collections.api

import com.kostolany.server.collections.application.DiscussionCommands
import com.kostolany.server.collections.application.DiscussionQueries
import com.kostolany.server.collections.application.ListMutation
import com.kostolany.server.collections.application.ResponseView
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
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

/** 반응은 토글 대신 원하는 상태와 개인 기여 버전을 명시한다. */
data class ResponseReactionRequest(val operationId: UUID, val expectedContributionVersion: Long, val active: Boolean)

/** 토론 상태의 기대 버전은 응답 조회 버전과 구분한다. */
data class DiscussionStateRequest(val operationId: UUID, val expectedVersion: Long, val state: String)

/** 숨김은 응답 버전과 원하는 개별 상태만 받는다. */
data class ResponseVisibilityRequest(val operationId: UUID, val expectedVersion: Long, val hidden: Boolean)

/** 토론 관리 입력만 해석하고 현재 권한과 거래는 application에 위임한다. */
@RestController
class DiscussionManagementController(private val commands: DiscussionCommands, private val queries: DiscussionQueries) {
    /** 숨김 관리 페이지는 정렬을 고정하고 허용된 페이지 query만 받는다. */
    @GetMapping("/v1/discussions/{kind}/{targetId}/hidden-responses")
    fun hidden(@PathVariable kind: String, @PathVariable targetId: UUID, @AuthenticationPrincipal identity: VerifiedIdentity, request: HttpServletRequest): PageResult<ResponseView> {
        val page = PageParameters(request, setOf("limit", "cursor")).page()
        return database(false) { queries.hidden(identity.authSubject, clapTarget(kind, targetId), page) }
    }

    /** 개별 숨김과 해제는 작성자 권한 대신 현재 토론 관리권으로 처리한다. */
    @PutMapping("/v1/responses/{responseId}/visibility")
    fun visibility(@PathVariable responseId: UUID, @AuthenticationPrincipal identity: VerifiedIdentity, @RequestBody body: ResponseVisibilityRequest, request: HttpServletRequest): ListMutation {
        PageParameters(request, emptySet())
        listVersion(body.expectedVersion, "/expectedVersion")
        return database(true) { commands.visibility(identity.authSubject, responseId, body.operationId, body.expectedVersion, body.hidden) }
    }

    /** 토론 상태 열거와 현재 저장 버전만 받아 관리 명령에 전달한다. */
    @PutMapping("/v1/discussions/{kind}/{targetId}/state")
    fun state(@PathVariable kind: String, @PathVariable targetId: UUID, @AuthenticationPrincipal identity: VerifiedIdentity, @RequestBody body: DiscussionStateRequest, request: HttpServletRequest): ListMutation {
        PageParameters(request, emptySet())
        listVersion(body.expectedVersion, "/expectedVersion")
        if (body.state !in setOf("open", "closed", "hidden")) queryInvalid("/state")
        return database(true) { commands.state(identity.authSubject, clapTarget(kind, targetId), body.operationId, body.expectedVersion, body.state) }
    }

    /** 타인 응답의 단일 반응을 엄격한 입력으로 설정한다. */
    @PutMapping("/v1/responses/{responseId}/my-reaction")
    fun react(@PathVariable responseId: UUID, @AuthenticationPrincipal identity: VerifiedIdentity, @RequestBody body: ResponseReactionRequest, request: HttpServletRequest): ListMutation {
        PageParameters(request, emptySet())
        listVersion(body.expectedContributionVersion, "/expectedContributionVersion")
        return database(true) { commands.react(identity.authSubject, responseId, body.operationId, body.expectedContributionVersion, body.active) }
    }
}

/** 관리 명령은 인증과 기존 JSON 요청 크기 제한을 적용한다. */
@Configuration(proxyBeanMethods = false)
class DiscussionManagementEndpoints {
    /** 관리 조회도 인증을 요구하며 GET 본문을 허용하지 않는다. */
    @Bean
    fun hiddenResponsesPolicy() = AppEndpointPolicy("GET", "/v1/discussions/{kind}/{targetId}/hidden-responses")

    /** 개별 숨김 관리에도 인증과 기존 요청 크기 제한을 적용한다. */
    @Bean
    fun responseVisibilityPolicy() = AppEndpointPolicy("PUT", "/v1/responses/{responseId}/visibility", maxBodyBytes = 65536)

    /** 상태 변경은 인증과 기존 요청 한도를 적용한다. */
    @Bean
    fun discussionStatePolicy() = AppEndpointPolicy("PUT", "/v1/discussions/{kind}/{targetId}/state", maxBodyBytes = 65536)

    /** 개인 반응은 인증된 주체만 변경한다. */
    @Bean
    fun responseReactionPolicy() = AppEndpointPolicy("PUT", "/v1/responses/{responseId}/my-reaction", maxBodyBytes = 65536)
}
