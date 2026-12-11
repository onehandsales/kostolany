package com.kostolany.server.shared.api

import com.fasterxml.jackson.databind.ObjectMapper
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.http.MediaType
import org.springframework.stereotype.Component
import java.util.UUID

/** Security와 MVC의 실패를 동일한 JSON·요청 식별자·캐시 계약으로 전달한다. */
@Component
class ApiErrorWriter(private val mapper: ObjectMapper) {
    /** 요청에서 서버가 만든 식별자만 재사용하며 클라이언트 헤더를 신뢰하지 않는다. */
    fun requestId(request: HttpServletRequest): UUID = (request.getAttribute(REQUEST_ID) as? UUID) ?: UUID.randomUUID().also { request.setAttribute(REQUEST_ID, it) }

    /** 응답이 확정되기 전에 안전한 공통 오류와 조건부 대기 헤더를 기록한다. */
    fun write(request: HttpServletRequest, response: HttpServletResponse, failure: ApiFailure) {
        request.setAttribute("app.errorCode", failure.code)
        if (response.isCommitted) return
        response.resetBuffer()
        val id = requestId(request)
        response.status = failure.status.value()
        response.contentType = MediaType.APPLICATION_JSON_VALUE
        response.characterEncoding = "UTF-8"
        response.setHeader("X-Request-Id", id.toString())
        response.setHeader("Cache-Control", "private, no-store")
        response.setHeader("Retry-After", failure.retryAfterSeconds?.toString())
        mapper.writeValue(response.outputStream, ApiError(failure.code, failure.publicMessage, id, failure.fields, failure.retry, failure.existingStoryId))
    }

    /** servlet 내부에서만 사용하는 식별자 키를 HTTP 입력과 구별한다. */
    companion object {
        const val REQUEST_ID = "com.kostolany.requestId"
    }
}
