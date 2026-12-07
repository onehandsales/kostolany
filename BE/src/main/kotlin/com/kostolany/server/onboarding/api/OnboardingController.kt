package com.kostolany.server.onboarding.api
import com.fasterxml.jackson.annotation.JsonProperty
import com.fasterxml.jackson.annotation.JsonSetter
import com.fasterxml.jackson.annotation.Nulls
import com.kostolany.server.account.application.AccountWriteResult
import com.kostolany.server.account.application.OnboardingSnapshot
import com.kostolany.server.account.application.database
import com.kostolany.server.account.application.invalid
import com.kostolany.server.onboarding.application.OnboardingService
import com.kostolany.server.shared.api.AppEndpointPolicy
import com.kostolany.server.shared.api.PageParameters
import com.kostolany.server.shared.application.VerifiedIdentity
import jakarta.servlet.http.HttpServletRequest
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RestController
import java.util.UUID
/** 선택 필드의 누락과 명시 null을 구별하고 서버 소유 표시 조건은 받지 않는다. */
data class TransitionRequest(val operationId: UUID, @param:JsonProperty(required = true) val expectedVersion: Long, val nextStep: String, @param:JsonSetter(nulls = Nulls.FAIL) val notificationChoice: String? = null, @param:JsonSetter(nulls = Nulls.FAIL, contentNulls = Nulls.FAIL) val selectedTopicIds: List<UUID>? = null)

/** 기존 bootstrap과 별개인 온보딩 조회·진행 저장 경계다. */
@RestController
class OnboardingController(private val service: OnboardingService) {
    /** 초기화된 본인 계정만 조회하고 GET을 시작 명령으로 해석하지 않는다. */
    @GetMapping("/v1/me/onboarding")
    fun read(@AuthenticationPrincipal identity: VerifiedIdentity, request: HttpServletRequest): OnboardingSnapshot {
        PageParameters(request, emptySet())
        return database(false) { service.read(identity.authSubject) }
    }

    /** 정적 입력만 먼저 검증하고 현재 상태 조건은 거래 안에서 영수증 이후 확인한다. */
    @PostMapping("/v1/me/onboarding/transitions")
    fun transition(@AuthenticationPrincipal identity: VerifiedIdentity, @RequestBody input: TransitionRequest, request: HttpServletRequest): AccountWriteResult<OnboardingSnapshot> {
        PageParameters(request, emptySet())
        if (input.expectedVersion !in 0..9007199254740991L) invalid("/expectedVersion")
        if (input.nextStep !in setOf("welcome", "interests", "following", "notifications", "membership", "complete")) invalid("/nextStep", "INVALID_ENUM")
        if (input.notificationChoice != null && input.notificationChoice !in setOf("enabled", "denied", "skipped")) invalid("/notificationChoice", "INVALID_ENUM")
        input.selectedTopicIds?.let {
            if (it.size < 3) invalid("/selectedTopicIds", "MIN_ITEMS")
            if (it.distinct().size != it.size) invalid("/selectedTopicIds", "DUPLICATE")
        }
        return database(true) { service.transition(identity.authSubject, input.operationId, input.expectedVersion, input.nextStep, input.notificationChoice, input.selectedTopicIds) }
    }
}

/** 구현한 두 온보딩 경로에만 인증과 전송 한도를 등록한다. */
@Configuration(proxyBeanMethods = false)
class OnboardingEndpoints {
    /** 조회는 bearer가 필요하지만 body를 받지 않는다. */
    @Bean
    fun onboardingReadPolicy(): AppEndpointPolicy = AppEndpointPolicy("GET", "/v1/me/onboarding")

    /** 명령의 선택 배열에도 기존64KiB 전체 전송 상한을 적용한다. */
    @Bean
    fun onboardingTransitionPolicy(): AppEndpointPolicy = AppEndpointPolicy("POST", "/v1/me/onboarding/transitions", maxBodyBytes = 65536)
}
