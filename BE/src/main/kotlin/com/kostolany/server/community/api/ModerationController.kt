package com.kostolany.server.community.api
import com.fasterxml.jackson.annotation.JsonProperty
import com.kostolany.server.account.application.database
import com.kostolany.server.account.application.invalid
import com.kostolany.server.catalog.application.Target
import com.kostolany.server.community.application.ModerationCommands
import com.kostolany.server.community.application.ModerationPage
import com.kostolany.server.community.application.ModerationQueries
import com.kostolany.server.community.application.ModerationResult
import com.kostolany.server.shared.api.AppEndpointPolicy
import com.kostolany.server.shared.api.PageParameters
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
/** 원하는 음소거 상태와 현재 대상 버전을 반드시 제공한다. */
data class MuteRequest(val operationId: UUID, @param:JsonProperty(required = true) val expectedVersion: Long, @param:JsonProperty(required = true) val muted: Boolean)

/** 원하는 차단 상태와 대상별 기대 버전을 필수 입력으로 받는다. */
data class BlockRequest(val operationId: UUID, @param:JsonProperty(required = true) val expectedVersion: Long, @param:JsonProperty(required = true) val blocked: Boolean)

/** 개인 설정의 종류별 페이지와 명시 대상 조회를 구분한다. */
@RestController
class ModerationController(private val queries: ModerationQueries, private val commands: ModerationCommands) {
    /** 본인 actor의 작가 차단만 변경하고 전역 계정 제재를 만들지 않는다. */
    @PutMapping("/v1/me/blocks/{writerId}")
    fun block(@AuthenticationPrincipal identity: VerifiedIdentity, @PathVariable writerId: UUID, @RequestBody input: BlockRequest, request: HttpServletRequest): ModerationResult {
        PageParameters(request, emptySet())
        if (input.expectedVersion !in 0..9007199254740991L) invalid("/expectedVersion")
        return database(true) { commands.block(identity.authSubject, writerId, input.operationId, input.expectedVersion, input.blocked) }
    }

    /** 지원하는 두 대상 종류의 음소거만 변경한다. */
    @PutMapping("/v1/me/mutes/{kind}/{targetId}")
    fun mute(@AuthenticationPrincipal identity: VerifiedIdentity, @PathVariable kind: String, @PathVariable targetId: UUID, @RequestBody input: MuteRequest, request: HttpServletRequest): ModerationResult {
        PageParameters(request, emptySet())
        if (kind !in setOf("writer", "publication")) invalid("/kind", "INVALID_ENUM")
        if (input.expectedVersion !in 0..9007199254740991L) invalid("/expectedVersion")
        return database(true) { commands.mute(identity.authSubject, Target(kind, targetId), input.operationId, input.expectedVersion, input.muted) }
    }

    /** 종류 조합과 입력 순서를 검증하고 인증된 본인의 설정만 조회한다. */
    @GetMapping("/v1/me/moderation-preferences")
    fun read(@AuthenticationPrincipal identity: VerifiedIdentity, request: HttpServletRequest): ModerationPage {
        val params = PageParameters(request, setOf("kind", "targetKind", "targetIds", "cursor", "limit"))
        val kind = params.value("kind") ?: invalid("/kind")
        val allowed = when (kind) {
            "mutes" -> setOf("writer", "publication")
            "blocks" -> setOf("writer")
            "hiddenStories" -> setOf("story")
            else -> invalid("/kind", "INVALID_ENUM")
        }
        val targetKind = params.value("targetKind")
        val ids = params.ids("targetIds")
        val page = params.page()
        if ((targetKind == null) != (ids == null)) invalid(if (targetKind == null) "/targetKind" else "/targetIds")
        if (targetKind != null && targetKind !in allowed) invalid("/targetKind", "INVALID_ENUM")
        if (ids != null && page.cursor != null) invalid("/cursor")
        return database(false) { queries.read(identity.authSubject, kind, targetKind, ids, page) }
    }
}

/** 구현된 개인 설정 조회만 인증 경로로 등록한다. */
@Configuration(proxyBeanMethods = false)
class ModerationEndpoints {
    /** 개인 설정은 익명 공개 조회로 노출하지 않는다. */
    @Bean
    fun moderationReadPolicy(): AppEndpointPolicy = AppEndpointPolicy("GET", "/v1/me/moderation-preferences")

    /** 원하는 음소거 상태 명령에 기존 입력 한도를 적용한다. */
    @Bean
    fun muteSetPolicy(): AppEndpointPolicy = AppEndpointPolicy("PUT", "/v1/me/mutes/{kind}/{targetId}", maxBodyBytes = 65536)

    /** 개인 차단 명령을 인증된 앱 경로로 한정한다. */
    @Bean
    fun blockSetPolicy(): AppEndpointPolicy = AppEndpointPolicy("PUT", "/v1/me/blocks/{writerId}", maxBodyBytes = 65536)
}
