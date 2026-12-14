package com.kostolany.server.notification.api

import com.kostolany.server.notification.application.DIGEST_CURSOR_MAX
import com.kostolany.server.notification.application.DigestDetail
import com.kostolany.server.notification.application.DigestIssues
import com.kostolany.server.notification.application.DigestQueries
import com.kostolany.server.notification.application.invalidDigestCursor
import com.kostolany.server.shared.api.AppEndpointPolicy
import com.kostolany.server.shared.api.PageParameters
import com.kostolany.server.shared.api.queryInvalid
import com.kostolany.server.shared.application.VerifiedIdentity
import jakarta.servlet.http.HttpServletRequest
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

private const val DIGEST_ISSUES = "/v1/me/digest-issues"
private const val DIGEST_ISSUE = "$DIGEST_ISSUES/{issueId}"

/** 검증된 계정과 조회 입력만 발행분 읽기 서비스에 전달한다. */
@RestController
internal class DigestController(private val digests: DigestQueries) {
    /** 최근 발행분의 개수와 조회 계정은 서버가 결정한다. */
    @GetMapping(DIGEST_ISSUES)
    fun issues(@AuthenticationPrincipal identity: VerifiedIdentity, request: HttpServletRequest): DigestIssues {
        PageParameters(request, emptySet())
        return digests.issues(identity)
    }

    /** 정규 UUID와 기존 페이지 입력 규격을 적용한다. */
    @GetMapping(DIGEST_ISSUE)
    fun issue(@AuthenticationPrincipal identity: VerifiedIdentity, @PathVariable issueId: String, request: HttpServletRequest): DigestDetail {
        val issue = runCatching { UUID.fromString(issueId) }.getOrNull()
        if (issue == null || issue.version() != 4 || issue.variant() != 2 || !issue.toString().equals(issueId, ignoreCase = true)) queryInvalid("/issueId")
        val input = PageParameters(request, setOf("limit", "cursor")).page(DIGEST_CURSOR_MAX, ::invalidDigestCursor)
        return digests.issue(identity, issue, input)
    }
}

/** 두 GET 경로에 앱 JWT와 공통 캐시 및 본문 거절 정책을 적용한다. */
@Configuration(proxyBeanMethods = false)
internal class DigestPolicies {
    /** 본인 Digest 목록을 공통 보호 경계에 등록한다. */
    @Bean
    fun digestIssuesPolicy() = AppEndpointPolicy("GET", DIGEST_ISSUES)

    /** 본인 Digest 내용 조회를 공통 보호 경계에 등록한다. */
    @Bean
    fun digestIssuePolicy() = AppEndpointPolicy("GET", DIGEST_ISSUE)
}
