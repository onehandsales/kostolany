package com.kostolany.foundation

import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import com.kostolany.server.shared.api.ApiErrorWriter
import com.kostolany.server.shared.api.RequestContextFilter
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.slf4j.MDC
import org.springframework.mock.web.MockHttpServletRequest
import org.springframework.mock.web.MockHttpServletResponse

/** 요청 전후의 MDC 소유권과 실패 정리를 직접 검증한다. */
class RequestContextTest {
    /** 예외 종료에도 요청 문맥을 제거하고 기존 호출 문맥만 복원한다. */
    @Test
    fun exceptionAndFollowingRequestDoNotLeakContext() {
        val filter = RequestContextFilter(ApiErrorWriter(jacksonObjectMapper()))
        MDC.clear()
        MDC.put("outer", "preserved")
        try {
            val request = MockHttpServletRequest("GET", "/_test/public")
            request.addHeader("X-Request-Id", "untrusted-client-id")
            val response = MockHttpServletResponse()
            assertThrows(IllegalStateException::class.java) {
                filter.doFilter(request, response) { _, _ ->
                    assertNull(MDC.get("outer"))
                    assertNotEquals("untrusted-client-id", MDC.get("requestId"))
                    throw IllegalStateException("fixture failure")
                }
            }
            assertNull(MDC.get("requestId"))
            assertEquals("preserved", MDC.get("outer"))
            val next = MockHttpServletResponse()
            filter.doFilter(MockHttpServletRequest("GET", "/_test/public"), next) { _, _ -> assertEquals(next.getHeader("X-Request-Id"), MDC.get("requestId")) }
            assertNotEquals(response.getHeader("X-Request-Id"), next.getHeader("X-Request-Id"))
            assertNull(MDC.get("requestId"))
        } finally {
            MDC.clear()
        }
    }
}
