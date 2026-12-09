package com.kostolany.server.community.api
import com.fasterxml.jackson.annotation.JsonProperty
import com.fasterxml.jackson.annotation.JsonSetter
import com.fasterxml.jackson.annotation.Nulls
import com.kostolany.server.account.application.invalid
import com.kostolany.server.community.application.HiddenStoryCommands
import com.kostolany.server.community.application.ModerationResult
import com.kostolany.server.shared.api.AppEndpointPolicy
import com.kostolany.server.shared.api.PageParameters
import com.kostolany.server.shared.application.VerifiedIdentity
import com.kostolany.server.shared.application.database
import jakarta.servlet.http.HttpServletRequest
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RestController
import java.util.UUID
/** 특정 숨김 명령은 생략만 허용하며 명시적 null은 어느 행동에서도 받지 않는다. */
data class HiddenStoryRequest(val operationId: UUID, @param:JsonProperty(required = true) val expectedVersion: Long, @param:JsonProperty(required = true) val hidden: Boolean, val scopeId: UUID, @param:JsonSetter(nulls = Nulls.FAIL) val hideOperationId: UUID? = null)

/** 검증된 세션의 개인 숨김과 특정 명령 Undo만 전달한다. */
@RestController
class HiddenStoryController(private val commands: HiddenStoryCommands) {
    /** 종류별 필수·금지 필드를 구별하고 사용자 제공 인증 문맥은 받지 않는다. */
    @PutMapping("/v1/me/hidden-stories/{storyId}")
    fun set(@AuthenticationPrincipal identity: VerifiedIdentity, @PathVariable storyId: UUID, @RequestBody input: HiddenStoryRequest, request: HttpServletRequest): ModerationResult {
        PageParameters(request, emptySet())
        if (input.expectedVersion !in 0..9007199254740991L) invalid("/expectedVersion")
        if (input.hidden && input.hideOperationId != null || !input.hidden && input.hideOperationId == null) invalid("/hideOperationId")
        return database(true) { commands.set(identity, storyId, input.scopeId, input.operationId, input.expectedVersion, input.hidden, input.hideOperationId) }
    }
}

/** 구현한 숨김 명령만 인증 필수 경로에 등록한다. */
@Configuration(proxyBeanMethods = false)
class HiddenStoryEndpoints {
    /** 기존 앱 쓰기 본문 한도와 인증 경계를 사용한다. */
    @Bean
    fun hiddenStorySetPolicy(): AppEndpointPolicy = AppEndpointPolicy("PUT", "/v1/me/hidden-stories/{storyId}", maxBodyBytes = 65536)
}
