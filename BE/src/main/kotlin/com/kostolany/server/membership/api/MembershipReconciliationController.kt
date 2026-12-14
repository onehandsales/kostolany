package com.kostolany.server.membership.api

import com.fasterxml.jackson.databind.JsonNode
import com.kostolany.server.membership.application.MembershipReconciliations
import com.kostolany.server.membership.application.Reconciliation
import com.kostolany.server.membership.application.ReconciliationResults
import com.kostolany.server.membership.application.invalidReconciliationCursor
import com.kostolany.server.membership.application.membershipDatabase
import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.shared.api.AppEndpointPolicy
import com.kostolany.server.shared.api.FieldError
import com.kostolany.server.shared.api.PageParameters
import com.kostolany.server.shared.application.VerifiedIdentity
import jakarta.servlet.http.HttpServletRequest
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

/** 인증된 계정의 복원 접수와 읽기 전용 결과를 기존 HTTP 규칙으로 공개한다. */
@RestController
internal class MembershipReconciliationController(private val commands: MembershipReconciliations, private val results: ReconciliationResults) {
    /** 한 플랫폼의 SDK 증거를 접수하되 구매 의도나 앱의 청구를 시작하지 않는다. */
    @PostMapping(RECONCILIATIONS, consumes = [MediaType.APPLICATION_JSON_VALUE])
    fun submit(@AuthenticationPrincipal identity: VerifiedIdentity, @RequestBody input: JsonNode, request: HttpServletRequest): ResponseEntity<Reconciliation> {
        PageParameters(request, emptySet())
        if (!input.isObject || input.size() != 3 || !input.has("proofs")) invalidRestore("/proofs")
        val id = input.path("operationId").textValue()?.takeIf { it.matches(Regex("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-4[0-9a-fA-F]{3}-[89aAbB][0-9a-fA-F]{3}-[0-9a-fA-F]{12}")) }
            ?.let(UUID::fromString) ?: invalidRestore("/operationId")
        val platform = input.path("platform").textValue()?.takeIf { it == "ios" || it == "android" } ?: invalidRestore("/platform")
        val proofs = input.path("proofs")
        if (!proofs.isArray || proofs.size() > 20) invalidRestore("/proofs")
        val expected = if (platform == "ios") "apple" else "google"
        val documents = proofs.mapIndexed { index, node ->
            storeProof(node, "/proofs/$index").also { if (it.provider != expected) invalidRestore("/proofs/$index/provider") }
        }
        val receipt = commands.submit(identity.authSubject, id, platform, documents)
        return ResponseEntity.status(if (receipt.accepted) HttpStatus.ACCEPTED else HttpStatus.OK).body(receipt.result)
    }

    /** 조정 상태를 본인에게만 조회하며 비동기 작업을 시작하지 않는다. */
    @GetMapping("$RECONCILIATIONS/{reconciliationId}")
    fun find(@AuthenticationPrincipal identity: VerifiedIdentity, @PathVariable reconciliationId: UUID, request: HttpServletRequest): Reconciliation {
        val parameters = PageParameters(request, setOf("limit", "cursor")).page(::invalidReconciliationCursor)
        results.admit(identity.authSubject)
        return membershipDatabase { results.find(identity.authSubject, reconciliationId, parameters) }
    }
}

/** 복원 경로에 공통 인증·본문 및 응답 보호 규칙을 적용한다. */
@Configuration(proxyBeanMethods = false)
internal class MembershipReconciliationEndpoints {
    /** 최대 20개의 증거 외곽을 포함해 2MiB까지만 읽는다. */
    @Bean
    fun reconciliationSubmitPolicy() = AppEndpointPolicy("POST", RECONCILIATIONS, maxBodyBytes = 2 * 1024 * 1024)

    /** 본인 조회 요청에는 인증이 필요하고 본문은 받지 않는다. */
    @Bean
    fun reconciliationReadPolicy() = AppEndpointPolicy("GET", "$RECONCILIATIONS/{reconciliationId}")
}

private const val RECONCILIATIONS = "/v1/me/membership-reconciliations"

/** 제출 증거와 알 수 없는 필드 이름은 입력 오류에 표시하지 않는다. */
private fun invalidRestore(path: String): Nothing = throw ApiFailure(
    HttpStatus.BAD_REQUEST,
    "VALIDATION_FAILED",
    "구매 복원 입력을 확인해 주세요.",
    fields = listOf(FieldError(path, "INVALID", "허용 조건을 확인해 주세요.")),
)
