package com.kostolany.server.analytics.api

import com.kostolany.server.analytics.application.MAX_READER_CONTEXT_BYTES
import com.kostolany.server.analytics.application.MeasurementIntake
import com.kostolany.server.analytics.application.MeasurementObservation
import com.kostolany.server.analytics.application.MeasurementResult
import com.kostolany.server.shared.api.AppEndpointPolicy
import com.kostolany.server.shared.api.PageParameters
import com.kostolany.server.shared.api.queryInvalid
import com.kostolany.server.shared.application.VerifiedIdentity
import jakarta.servlet.http.HttpServletRequest
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

private const val MEASUREMENT_EVENTS = "/v1/measurement-events"

/** 접수에 허용한 관찰 후보만 업무 흐름으로 전달한다. */
@RestController
internal class MeasurementController(private val intake: MeasurementIntake) {
    /** 크기·숫자 범위와 요청 문맥을 검사한 후 접수 확인을 반환한다. */
    @PostMapping(MEASUREMENT_EVENTS, consumes = [MediaType.APPLICATION_JSON_VALUE])
    @ResponseStatus(HttpStatus.ACCEPTED)
    fun submit(@AuthenticationPrincipal identity: VerifiedIdentity?, @RequestBody input: MeasurementObservation, request: HttpServletRequest): MeasurementResult {
        PageParameters(request, emptySet())
        if (input.readerContext.length !in 1..MAX_READER_CONTEXT_BYTES || input.readerContext.any { it.code !in 1..127 }) queryInvalid("/readerContext")
        if (input.sequence < 1) queryInvalid("/sequence")
        if (input.evidence.visibleMillis !in 0..86400000L) queryInvalid("/evidence/visibleMillis")
        return intake.submit(identity, input)
    }
}

/** 잘못된 Bearer를 거절하고 승인되지 않은 guest는 application에서 판단한다. */
@Configuration(proxyBeanMethods = false)
internal class MeasurementPolicy {
    /** 관찰 후보 POST에 기존 64KiB JSON 전송 한도를 등록한다. */
    @Bean
    fun measurementEndpointPolicy() = AppEndpointPolicy("POST", MEASUREMENT_EVENTS, authenticationRequired = false, maxBodyBytes = 64 * 1024)
}
