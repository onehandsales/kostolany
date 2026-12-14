package com.kostolany.server.membership.api

import com.fasterxml.jackson.databind.JsonNode
import com.kostolany.server.membership.application.Purchase
import com.kostolany.server.membership.application.PurchaseResults
import com.kostolany.server.membership.application.PurchaseVerification
import com.kostolany.server.membership.application.StoreEvidence
import com.kostolany.server.membership.infrastructure.VerificationProperties
import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.shared.api.AppEndpointPolicy
import com.kostolany.server.shared.api.FieldError
import com.kostolany.server.shared.api.PageParameters
import com.kostolany.server.shared.application.VerifiedIdentity
import com.kostolany.server.shared.application.database
import jakarta.servlet.http.HttpServletRequest
import org.springframework.boot.context.properties.EnableConfigurationProperties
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

/** 구매 증거 접수와 저장된 본인 결과 읽기를 공개 계약에 연결한다. */
@RestController
internal class PurchaseVerificationController(private val verification: PurchaseVerification, private val results: PurchaseResults) {
    /** 지정한 공급자의 증거를 같은 구매 의도에만 영속 접수한다. */
    @PostMapping("/v1/me/purchase-operations/{purchaseOperationId}/verification", consumes = [MediaType.APPLICATION_JSON_VALUE])
    fun submit(
        @AuthenticationPrincipal identity: VerifiedIdentity,
        @PathVariable purchaseOperationId: UUID,
        @RequestBody input: JsonNode,
        request: HttpServletRequest,
    ): ResponseEntity<Purchase> {
        PageParameters(request, emptySet())
        val result = verification.submit(identity.authSubject, purchaseOperationId, proof(input))
        return ResponseEntity.status(if (result.state in setOf("confirmed", "rejected")) HttpStatus.OK else HttpStatus.ACCEPTED).body(result)
    }

    /** 기존 의도의 결과만 읽어 응답 유실을 새 청구 없이 복구한다. */
    @GetMapping("/v1/me/purchase-operations/{purchaseOperationId}")
    fun result(
        @AuthenticationPrincipal identity: VerifiedIdentity,
        @PathVariable purchaseOperationId: UUID,
        request: HttpServletRequest,
    ): Purchase {
        PageParameters(request, emptySet())
        results.admit(identity.authSubject)
        return database(false) { results.find(identity.authSubject, purchaseOperationId) }
    }

    /** 공급자 판별형의 필드와 문자·바이트 상한을 원문 변경 없이 검사한다. */
    private fun proof(input: JsonNode): StoreEvidence {
        if (!input.isObject || input.size() != 1 || !input.has("proof")) invalid("/proof")
        return storeProof(input.path("proof"), "/proof")
    }
}

/** 공급자 증거의 필드와 바이트 경계를 구매와 복원 요청에서 동일하게 적용한다. */
internal fun storeProof(proof: JsonNode, path: String): StoreEvidence {
    if (!proof.isObject) invalid(path)
    val provider = proof.path("provider").textValue()
    val name = when (provider) {
        "apple" -> "signedTransaction"
        "google" -> "purchaseToken"
        else -> invalid("$path/provider")
    }
    if (proof.size() != 2) invalid(path)
    val value = proof.path(name).textValue() ?: invalid("$path/$name")
    if (provider == "apple") {
        if (value.isEmpty() || value.length > 256 * 1024 || value.toByteArray(Charsets.UTF_8).size > 256 * 1024) invalid("$path/$name")
    } else if (value.length !in 1..4096 || value.any { it.code !in 1..127 }) {
        invalid("$path/$name")
    }
    return StoreEvidence(provider, value)
}

/** 잘못 입력한 경로만 표시하고 증거 내용이나 알 수 없는 키를 반환하지 않는다. */
private fun invalid(field: String): Nothing = throw ApiFailure(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "구매 증거 입력을 확인해 주세요.", fields = listOf(FieldError(field, "INVALID", "허용 조건을 확인해 주세요.")))

/** 구매의 두 경로에 기존 인증 설정과 검증 요청 크기 제한을 적용한다. */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(VerificationProperties::class)
internal class PurchaseVerificationEndpoints {
    /** Apple 증거와 JSON 외곽을 포함한 검증 요청 크기에 상한을 적용한다. */
    @Bean
    fun verificationPolicy() = AppEndpointPolicy("POST", "/v1/me/purchase-operations/{purchaseOperationId}/verification", maxBodyBytes = 320 * 1024)

    /** 구매 결과 GET에는 인증을 요구하고 본문을 허용하지 않는다. */
    @Bean
    fun purchaseResultPolicy() = AppEndpointPolicy("GET", "/v1/me/purchase-operations/{purchaseOperationId}")
}
