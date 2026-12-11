package com.kostolany.server.shared.api

import com.fasterxml.jackson.annotation.JsonInclude
import com.fasterxml.jackson.annotation.JsonValue
import org.springframework.http.HttpStatus
import java.util.UUID

/** 재시도 힌트를 명령 성공이나 rollback 판정과 분리해서 직렬화한다. */
enum class RetryHint(@get:JsonValue val wire: String) {
    NONE("none"),
    SAME_OPERATION("sameOperation"),
    RELOAD("reload"),
    REAUTHENTICATE("reauthenticate"),
    LATER("later"),
    CHECK_OPERATION("checkOperation"),
}

/** 입력 원문 없이 JSON Pointer와 안정된 필드 오류를 반환한다. */
data class FieldError(val path: String, val code: String, val message: String)

/** HTTP 실패의 공통 계약을 정상 자원 상태의 errorCode와 구분한다. */
data class ApiError(
    val code: String,
    val message: String,
    val requestId: UUID,
    val fieldErrors: List<FieldError> = emptyList(),
    val retry: RetryHint = RetryHint.NONE,
    @get:JsonInclude(JsonInclude.Include.NON_NULL) val existingStoryId: UUID? = null,
)

/** 명시된 공개 오류만 HTTP로 변환하며 예외 원인은 내부에서 보존한다. */
class ApiFailure(
    val status: HttpStatus,
    val code: String,
    val publicMessage: String,
    val retry: RetryHint = RetryHint.NONE,
    val fields: List<FieldError> = emptyList(),
    val retryAfterSeconds: Long? = null,
    cause: Throwable? = null,
    val existingStoryId: UUID? = null,
) : RuntimeException(code, cause) {
    /** 일시 오류 외에 복구 시각을 강제하거나 잘못된 대기 시간을 공개하지 않는다. */
    init {
        require(status.isError)
        require(retryAfterSeconds == null || (retryAfterSeconds > 0 && status.value() in setOf(429, 502, 503)))
        require(existingStoryId == null || (status == HttpStatus.CONFLICT && code == "DRAFT_ALREADY_PUBLISHED"))
    }
}
