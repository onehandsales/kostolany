package com.kostolany.server.content.api

import com.kostolany.server.content.application.MentionCandidateQueries
import com.kostolany.server.content.application.MentionCandidatesPage
import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.shared.api.AppEndpointPolicy
import com.kostolany.server.shared.api.FieldError
import com.kostolany.server.shared.api.PageParameters
import com.kostolany.server.shared.api.invalidCatalogCursor
import com.kostolany.server.shared.api.queryInvalid
import com.kostolany.server.shared.application.EcmaText
import com.kostolany.server.shared.application.VerifiedIdentity
import com.kostolany.server.shared.application.database
import jakarta.servlet.http.HttpServletRequest
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.HttpStatus
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RestController

/** 인증된 편집기가 멘션 후보를 검색하는 HTTP 경로를 제공한다. */
@RestController
class MentionCandidatesController(private val queries: MentionCandidateQueries) {
    /** 원시 검색어와 페이지 조건을 검증한 뒤 공개 작가 사전을 읽는다. */
    @GetMapping("/v1/mention-candidates")
    fun candidates(@AuthenticationPrincipal identity: VerifiedIdentity, request: HttpServletRequest): MentionCandidatesPage {
        val params = PageParameters(request, setOf("q", "limit", "cursor"))
        val query = request.getParameter("q").orEmpty()
        if (query.isEmpty()) {
            throw ApiFailure(HttpStatus.BAD_REQUEST, "QUERY_REQUIRED", "멘션할 작가의 검색어를 입력해 주세요.", fields = listOf(FieldError("/query/q", "REQUIRED", "검색어가 필요합니다.")))
        }
        if (query.length > 100 || forbiddenMentionQuery.containsMatchIn(query)) queryInvalid("/query/q")
        val input = params.page(::invalidCatalogCursor)
        return database(false) { queries.candidates(identity.authSubject, query, input) }
    }
}

/** 편집기에서 멘션 검색어를 끝내는 공백과 앳 기호를 판별한다. */
private val forbiddenMentionQuery = Regex("[@${EcmaText.WHITESPACE_CHARACTERS}]")

/** 멘션 후보 경로에 인증과 공통 읽기 요청 정책을 등록한다. */
@Configuration(proxyBeanMethods = false)
class MentionCandidatesEndpoint {
    /** 신원이 확인된 요청에만 멘션 후보 조회를 허용한다. */
    @Bean
    fun mentionCandidatesPolicy(): AppEndpointPolicy = AppEndpointPolicy("GET", "/v1/mention-candidates")
}
