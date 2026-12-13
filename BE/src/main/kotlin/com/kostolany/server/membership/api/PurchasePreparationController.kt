package com.kostolany.server.membership.api

import com.kostolany.server.membership.application.PreparePurchaseCommand
import com.kostolany.server.membership.application.PreparedPurchase
import com.kostolany.server.membership.application.PurchasePreparations
import com.kostolany.server.shared.api.AppEndpointPolicy
import com.kostolany.server.shared.api.PageParameters
import com.kostolany.server.shared.application.VerifiedIdentity
import com.kostolany.server.shared.application.database
import jakarta.servlet.http.HttpServletRequest
import jakarta.validation.Valid
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.Pattern
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

/** 앱 스토어에서 표시한 정확한 소수 문자열과 통화만 받는다. */
data class DisplayedPurchasePrice(
    @field:Pattern(regexp = "(?:0|[1-9][0-9]{0,14})(?:\\.[0-9]{1,9})?") val amount: String,
    @field:Pattern(regexp = "[A-Z]{3}") val currency: String,
)

/** 구매 의도에 필요한 선택과 버전 및 표시 조건만 받는다. */
data class PurchasePreparationRequest(
    val operationId: UUID,
    val offerId: UUID,
    @field:Min(1) val mappingVersion: Long,
    @field:Min(0) val expectedEntitlementVersion: Long,
    @field:Valid val displayedPrice: DisplayedPurchasePrice,
    @field:Pattern(regexp = "[\\x01-\\x7F]{1,64}") val locale: String,
    @field:Pattern(regexp = "[\\x01-\\x7F]{1,64}") val storefront: String,
) {
    /** 검증된 표시 금액을 부동소수 변환 없이 구매 명령으로 넘긴다. */
    fun command(): PreparePurchaseCommand = PreparePurchaseCommand(operationId, offerId, mappingVersion, expectedEntitlementVersion, displayedPrice.amount.toBigDecimal(), displayedPrice.currency, locale, storefront)
}

/** 본인 구매 준비의 HTTP 계약을 트랜잭션 서비스에 연결한다. */
@RestController
class PurchasePreparationController(private val preparations: PurchasePreparations) {
    /** 같은 의도의 복구와 신규 접수 상태를 구별해 반환한다. */
    @PostMapping("/v1/me/purchase-operations", consumes = [MediaType.APPLICATION_JSON_VALUE])
    fun prepare(@AuthenticationPrincipal identity: VerifiedIdentity, @Valid @RequestBody input: PurchasePreparationRequest, request: HttpServletRequest): ResponseEntity<PreparedPurchase> {
        PageParameters(request, emptySet())
        preparations.admit(identity.authSubject)
        val command = input.command()
        val result = database(true) { preparations.prepare(identity.authSubject, command) }
        return ResponseEntity.status(if (result.created) HttpStatus.CREATED else HttpStatus.OK).body(result.value)
    }
}

/** 구매 준비를 공통 JWT 및 제한된 JSON 입력 경로로 등록한다. */
@Configuration(proxyBeanMethods = false)
class PurchasePreparationEndpoint {
    /** 일반 멤버십 본문의 상한을 64KiB로 적용한다. */
    @Bean
    fun purchasePreparationPolicy() = AppEndpointPolicy("POST", "/v1/me/purchase-operations", maxBodyBytes = 64 * 1024)
}
