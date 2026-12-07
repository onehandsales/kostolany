package com.kostolany.server.community.api
import com.fasterxml.jackson.annotation.JsonProperty
import com.kostolany.server.account.application.database
import com.kostolany.server.account.application.invalid
import com.kostolany.server.community.application.EmailCommands
import com.kostolany.server.community.application.FollowResult
import com.kostolany.server.shared.api.AppEndpointPolicy
import com.kostolany.server.shared.api.PageParameters
import com.kostolany.server.shared.application.VerifiedIdentity
import jakarta.servlet.http.HttpServletRequest
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RestController
import java.util.UUID
/** 이메일은 별도 버전 대신 현재 Follow 버전을 요구한다. */
data class EmailRequest(val operationId: UUID, @param:JsonProperty(required = true) val expectedRelationshipVersion: Long, @param:JsonProperty(required = true) val enabled: Boolean)

/** 작가별 수신 선택 저장만 제공하며 실제 발송을 실행하지 않는다. */
@RestController
class EmailController(private val commands: EmailCommands) {
    /** 인증된 actor와 명시한 작가 관계의 기대 버전으로 선택을 확정한다. */
    @PutMapping("/v1/me/writer-email-subscriptions/{writerId}")
    fun set(@AuthenticationPrincipal identity: VerifiedIdentity, @PathVariable writerId: UUID, @RequestBody input: EmailRequest, request: HttpServletRequest): FollowResult {
        PageParameters(request, emptySet())
        if (input.expectedRelationshipVersion !in 0..9007199254740991L) invalid("/expectedRelationshipVersion")
        return database(true) { commands.set(identity.authSubject, writerId, input.operationId, input.expectedRelationshipVersion, input.enabled) }
    }
}

/** 구현된 이메일 선택 저장 경로만 등록한다. */
@Configuration(proxyBeanMethods = false)
class EmailEndpoints {
    /** 기존 앱 명령 입력 한도를 적용하고 발송 공급자 경로와 분리한다. */
    @Bean
    fun emailSetPolicy(): AppEndpointPolicy = AppEndpointPolicy("PUT", "/v1/me/writer-email-subscriptions/{writerId}", maxBodyBytes = 65536)
}
