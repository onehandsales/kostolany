package com.kostolany.server.community.api
import com.fasterxml.jackson.annotation.JsonProperty
import com.kostolany.server.account.application.database
import com.kostolany.server.account.application.invalid
import com.kostolany.server.catalog.application.Target
import com.kostolany.server.community.application.FollowCommands
import com.kostolany.server.community.application.FollowQueries
import com.kostolany.server.community.application.FollowResult
import com.kostolany.server.community.application.Relationship
import com.kostolany.server.shared.api.AppEndpointPolicy
import com.kostolany.server.shared.api.PageParameters
import com.kostolany.server.shared.application.PageResult
import com.kostolany.server.shared.application.VerifiedIdentity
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
/** 토글이 아니라 원하는 최종 상태와 기대 버전을 반드시 명시한다. */
data class FollowRequest(val operationId: UUID, @param:JsonProperty(required = true) val expectedVersion: Long, @param:JsonProperty(required = true) val following: Boolean)

/** 이번 범위의 관계 조회와 저장만 등록하고 이메일·차단 변경 endpoint는 추가하지 않는다. */
@RestController
class FollowController(private val queries: FollowQueries, private val commands: FollowCommands) {
    /** 대상 지정 조회와 관리 페이지의 상호 배타 입력을 HTTP 경계에서 확인한다. */
    @GetMapping("/v1/me/follows")
    fun read(@AuthenticationPrincipal identity: VerifiedIdentity, request: HttpServletRequest): PageResult<Relationship> {
        val params = PageParameters(request, setOf("kind", "targetIds", "limit", "cursor"))
        val kind = params.value("kind")?.also { validateKind(it) }
        val ids = params.ids("targetIds")
        val page = params.page()
        if (ids != null && kind == null) invalid("/kind")
        if (ids != null && page.cursor != null) invalid("/cursor")
        return database(false) { queries.read(identity.authSubject, kind, ids, page) }
    }

    /** 인증 주체만 명령 행위자로 사용하며 client가 대상을 다른 종류로 위장하지 못하게 한다. */
    @PutMapping("/v1/me/follows/{kind}/{targetId}")
    fun set(@AuthenticationPrincipal identity: VerifiedIdentity, @PathVariable kind: String, @PathVariable targetId: UUID, @RequestBody input: FollowRequest, request: HttpServletRequest): FollowResult {
        PageParameters(request, emptySet())
        validateKind(kind)
        if (input.expectedVersion !in 0..9007199254740991L) invalid("/expectedVersion")
        return database(true) { commands.set(identity.authSubject, Target(kind, targetId), input.operationId, input.expectedVersion, input.following) }
    }

    /** 종류 이름을 SQL 식별자나 다른 원본으로 임의 확장하지 않는다. */
    private fun validateKind(kind: String) {
        if (kind !in setOf("writer", "publication", "topic")) invalid("/kind", "INVALID_ENUM")
    }
}

/** 제품에 구현한 두 관계 경로의 인증과 입력 크기만 등록한다. */
@Configuration(proxyBeanMethods = false)
class FollowEndpoints {
    /** 본인 관계 조회는 초기화된 회원 application 검증으로 이어진다. */
    @Bean
    fun followReadPolicy(): AppEndpointPolicy = AppEndpointPolicy("GET", "/v1/me/follows")

    /** Follow와 Unfollow의 같은 명령 경로에 기존64KiB 한도를 적용한다. */
    @Bean
    fun followSetPolicy(): AppEndpointPolicy = AppEndpointPolicy("PUT", "/v1/me/follows/{kind}/{targetId}", maxBodyBytes = 65536)
}
