package com.kostolany.server.collections.api

import com.fasterxml.jackson.annotation.JsonProperty
import com.fasterxml.jackson.annotation.JsonSetter
import com.fasterxml.jackson.annotation.Nulls
import com.kostolany.server.catalog.application.Target
import com.kostolany.server.collections.application.ReportAcceptance
import com.kostolany.server.collections.application.ReportCommands
import com.kostolany.server.community.application.ReportResult
import com.kostolany.server.community.application.ReportSubmission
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
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

/** 선택 입력의 생략을 명시 null과 구분하는 신고 전송 계약이다. */
data class ReportRequest(
    val operationId: UUID,
    val target: Target,
    val reason: String,
    @param:JsonProperty(required = true) val alsoBlock: Boolean,
    @param:JsonSetter(nulls = Nulls.FAIL) val parent: Target? = null,
    val details: String = "",
    @param:JsonSetter(nulls = Nulls.FAIL) val expectedBlockVersion: Long? = null,
)

/** 신고 전송 계약을 적용하고 접수 거래를 application에 위임한다. */
@RestController
class ReportController(private val commands: ReportCommands) {
    /** 현재 신고자만 원래 명령의 확정 결과를 확인한다. */
    @GetMapping("/v1/me/report-operations/{operationId}")
    fun result(@AuthenticationPrincipal identity: VerifiedIdentity, @PathVariable operationId: UUID, request: HttpServletRequest): ReportResult {
        PageParameters(request, emptySet())
        return database(false) { commands.result(identity.authSubject, operationId) }
    }

    /** 대상과 조건부 입력을 확인하고 설명을 받은 그대로 전달한다. */
    @PostMapping("/v1/me/reports")
    fun submit(@AuthenticationPrincipal identity: VerifiedIdentity, @RequestBody body: ReportRequest, request: HttpServletRequest): ReportAcceptance {
        PageParameters(request, emptySet())
        if (body.target.kind !in setOf("story", "writer", "list", "response")) queryInvalid("/target/kind")
        if (body.target.kind == "response") {
            if (body.parent == null || body.parent.kind !in setOf("story", "list")) queryInvalid("/parent")
        } else if (body.parent != null) {
            queryInvalid("/parent")
        }
        if (body.reason !in setOf("spam", "harassment", "rulesViolation", "aiGenerated")) queryInvalid("/reason")
        if (body.alsoBlock && body.expectedBlockVersion == null) queryInvalid("/expectedBlockVersion")
        body.expectedBlockVersion?.let { listVersion(it, "/expectedBlockVersion") }
        return database(true) {
            commands.submit(identity.authSubject, ReportSubmission(body.operationId, body.target, body.parent, body.reason, body.details, body.alsoBlock, body.expectedBlockVersion))
        }
    }
}

/** 신고에는 검증된 인증과 제한된 JSON 본문을 요구한다. */
@Configuration(proxyBeanMethods = false)
class ReportEndpoints {
    /** 기존 쓰기 경계에서 신고 HTTP 전송 크기를 제한한다. */
    @Bean
    fun reportPolicy() = AppEndpointPolicy("POST", "/v1/me/reports", maxBodyBytes = 65536)

    /** 확정 조회는 인증을 요구하고 본문을 받지 않는다. */
    @Bean
    fun reportResultPolicy() = AppEndpointPolicy("GET", "/v1/me/report-operations/{operationId}")
}
