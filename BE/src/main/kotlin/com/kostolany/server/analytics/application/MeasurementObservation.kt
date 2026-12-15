package com.kostolany.server.analytics.application

import com.fasterxml.jackson.annotation.JsonProperty
import com.kostolany.server.shared.api.ApiFailure
import org.springframework.http.HttpStatus
import java.time.Duration
import java.time.Instant
import java.util.UUID

internal const val MAX_READER_CONTEXT_BYTES = 4096

/** 확정된 관찰값 세 가지만 보관하며 누락된 숫자나 불리언을 기본값으로 채우지 않는다. */
internal class MeasurementEvidence(
    @param:JsonProperty(required = true) val visibleMillis: Long,
    @param:JsonProperty(required = true) val foreground: Boolean,
    @param:JsonProperty(required = true) val bodyPresented: Boolean,
)

/** 관찰 후보 요청이며 서명 원문을 진단 문자열이나 응답에 복제하지 않는다. */
internal class MeasurementObservation(
    val eventId: UUID,
    val readerContext: String,
    val storyId: UUID,
    val revisionId: UUID,
    val observedAt: Instant,
    val visitId: UUID,
    @param:JsonProperty(required = true) val sequence: Long,
    val evidence: MeasurementEvidence,
)

/** 접수 확인만 제공하며 인정 여부나 실제 카운트는 반환하지 않는다. */
internal data class MeasurementResult(val eventId: UUID, val receiptStatus: String, val aggregationStatus: String = "pending")

/** 승인된 후보 접수의 버전과 시각 허용 범위이며 인정 시간 규칙을 뜻하지 않는다. */
internal data class MeasurementAdmission(val version: String, val lifetime: Duration, val maximumAge: Duration, val futureTolerance: Duration) {
    /** 서명 필드의 구분자와 운영 시각 상한에 맞는 명시 구성만 허용한다. */
    init {
        require(version.matches(Regex("[a-zA-Z0-9][a-zA-Z0-9._-]{0,63}")))
        require(lifetime.toMillis() > 0 && maximumAge.toMillis() > 0 && !futureTolerance.isNegative)
    }
}

/** 승인된 수집 정책이 존재할 때에만 결과를 내는 서버 내부 경계다. */
internal fun interface MeasurementIntakePolicy {
    /** 신규 접수와 문맥 발급에 적용할 현재 정책을 확인한다. */
    fun active(): MeasurementAdmission?
}

/** 기본 제품 구성의 신규 접수를 저장 전에 차단한다. */
internal fun measurementNotConfigured(): Nothing = throw ApiFailure(HttpStatus.SERVICE_UNAVAILABLE, "MEASUREMENT_NOT_CONFIGURED", "측정 수집이 준비되지 않았어요.")

/** guest 측정 범위가 승인되지 않은 요청을 거절한다. */
internal fun measurementScopeUnavailable(): Nothing = throw ApiFailure(HttpStatus.FORBIDDEN, "MEASUREMENT_SCOPE_UNAVAILABLE", "이 읽기 범위에서는 측정을 접수할 수 없어요.")

/** 다른 독자·세션·본문이나 무효 문맥을 같은 공개 오류로 처리한다. */
internal fun measurementScopeMissing(): Nothing = throw ApiFailure(HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND", "측정을 접수할 수 있는 읽기 문맥을 찾을 수 없어요.")
