package com.kostolany.server.reading.api
import com.kostolany.server.reading.application.ExplanationRead
import com.kostolany.server.reading.application.ReadingQueries
import com.kostolany.server.reading.application.StoryRead
import com.kostolany.server.shared.api.AppEndpointPolicy
import com.kostolany.server.shared.api.PageParameters
import com.kostolany.server.shared.api.queryInvalid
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
/** 세션이 선택적인 읽기에서도 잘못된 bearer는 기존 보안 경계가 거절한다. */
@RestController
class ReadingController(private val queries: ReadingQueries) {
    /** 허용한 선택 공유 문맥만 파싱하고 본문 조회에 전달한다. */
    @GetMapping("/v1/stories/{storyId}")
    fun story(@PathVariable storyId: UUID, @AuthenticationPrincipal identity: VerifiedIdentity?, request: HttpServletRequest): StoryRead {
        val query = PageParameters(request, setOf("friendLinkToken"))
        return database(false) { queries.story(identity?.authSubject, storyId, friendToken(query)) }
    }

    /** 현재 본문에서 확인한 버전을 요구하고 알려지지 않은 수준은 거절한다. */
    @GetMapping("/v1/stories/{storyId}/explanations/{level}")
    fun explanation(@PathVariable storyId: UUID, @PathVariable level: String, @AuthenticationPrincipal identity: VerifiedIdentity?, request: HttpServletRequest): ExplanationRead {
        val query = PageParameters(request, setOf("revisionId", "friendLinkToken"))
        if (level !in setOf("elementary", "middle", "high", "adult")) queryInvalid("/path/level")
        val revision = query.value("revisionId") ?: queryInvalid("/query/revisionId")
        if (!revision.matches(Regex("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-4[0-9a-fA-F]{3}-[89aAbB][0-9a-fA-F]{3}-[0-9a-fA-F]{12}"))) queryInvalid("/query/revisionId")
        return database(false) { queries.explanation(identity?.authSubject, storyId, UUID.fromString(revision), level, friendToken(query)) }
    }

    /** token은 제한된 문자열로만 전달하고 주소를 조회하거나 로그에 남기지 않는다. */
    private fun friendToken(query: PageParameters): String? = query.value("friendLinkToken")?.also { if (it.length > 4096 || it.any { c -> c.code !in 1..127 }) queryInvalid("/query/friendLinkToken") }
}

/** 실제 구현한 두 읽기 경로만 공개 인증 선택 정책에 연결한다. */
@Configuration(proxyBeanMethods = false)
class ReadingEndpoints {
    /** 본문 GET은 body 없이 기존 전송 검사를 적용한다. */
    @Bean
    fun storyReadPolicy(): AppEndpointPolicy = AppEndpointPolicy("GET", "/v1/stories/{storyId}", authenticationRequired = false)

    /** 설명 GET도 같은 인증·오류 경계를 사용한다. */
    @Bean
    fun explanationReadPolicy(): AppEndpointPolicy = AppEndpointPolicy("GET", "/v1/stories/{storyId}/explanations/{level}", authenticationRequired = false)
}
