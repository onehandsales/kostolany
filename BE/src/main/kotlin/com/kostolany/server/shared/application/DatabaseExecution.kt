package com.kostolany.server.shared.application
import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.shared.api.RetryHint
import org.springframework.dao.DataAccessException
import org.springframework.http.HttpStatus
import org.springframework.transaction.TransactionException
import java.sql.SQLException

/** 일반 쓰기와 읽기에 기존 재시도 안내를 적용한다. */
fun <T> database(write: Boolean, action: () -> T): T = database(if (write) RetryHint.SAME_OPERATION else RetryHint.LATER, action)

/** 재시도 가능한 DB 거래만 최대 두 번 실행하고 업무 경계에 맞는 재시도 안내를 반환한다. */
fun <T> database(retry: RetryHint, action: () -> T): T = database(retry, { false }, action)

/** 소유 기능이 식별한 유일 키 경합도 전체 거래 예산 안에서 다시 시도한다. */
internal fun <T> database(retry: RetryHint, retryContention: (Exception) -> Boolean, action: () -> T): T {
    repeat(2) { attempt ->
        try {
            return action()
        } catch (failure: Exception) {
            if (retryContention(failure)) {
                if (attempt == 0) return@repeat
                throw ApiFailure(HttpStatus.SERVICE_UNAVAILABLE, "WRITE_RETRY_REQUIRED", "잠시 후 다시 확인해 주세요.", retry)
            }
            if (failure !is DataAccessException && failure !is TransactionException) throw failure
            val state = generateSequence<Throwable>(failure) { it.cause }.filterIsInstance<SQLException>().firstOrNull()?.sqlState
            if (attempt == 0 && state in setOf("40P01", "40001")) return@repeat
            if (state?.startsWith("23") == true) throw ApiFailure(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR", "요청을 완료하지 못했어요.", RetryHint.CHECK_OPERATION)
            throw ApiFailure(HttpStatus.SERVICE_UNAVAILABLE, "WRITE_RETRY_REQUIRED", "잠시 후 다시 확인해 주세요.", retry)
        }
    }
    error("Database retry budget exhausted")
}
