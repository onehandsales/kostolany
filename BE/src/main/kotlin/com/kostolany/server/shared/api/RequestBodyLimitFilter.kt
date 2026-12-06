package com.kostolany.server.shared.api

import jakarta.servlet.FilterChain
import jakarta.servlet.ReadListener
import jakarta.servlet.ServletInputStream
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletRequestWrapper
import jakarta.servlet.http.HttpServletResponse
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.web.filter.OncePerRequestFilter
import java.io.BufferedReader
import java.io.ByteArrayInputStream
import java.io.InputStreamReader

/** 실제 등록한 endpoint별 본문 한도를 검사하여 큰 계약에 공통64KiB를 강제하지 않는다. */
class RequestBodyLimitFilter(private val policies: List<AppEndpointPolicy>, private val errors: ApiErrorWriter) : OncePerRequestFilter() {
    /** Content-Length를 신뢰하지 않고 최대 한도보다 한 바이트만 더 읽어 과대 입력을 거절한다. */
    override fun doFilterInternal(request: HttpServletRequest, response: HttpServletResponse, chain: FilterChain) {
        val policy = policies.firstOrNull { it.matches(request) }
        if (policy == null) {
            chain.doFilter(request, response)
            return
        }
        try {
            val limit = policy.maxBodyBytes ?: 0
            if (request.getHeader("Content-Encoding")?.let { it != "identity" } == true) {
                throw ApiFailure(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "UNSUPPORTED_MEDIA_TYPE", "지원하지 않는 본문 인코딩이에요.")
            }
            if (request.contentLengthLong > limit) throw oversized(limit)
            val bytes = request.inputStream.readNBytes(limit + 1)
            if (bytes.size > limit) throw oversized(limit)
            if (bytes.isNotEmpty()) {
                val validType = runCatching {
                    val type = MediaType.parseMediaType(request.contentType ?: "")
                    type.type == "application" && type.subtype == "json" && (type.charset == null || type.charset == Charsets.UTF_8)
                }.getOrDefault(false)
                if (!validType) {
                    throw ApiFailure(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "UNSUPPORTED_MEDIA_TYPE", "JSON 본문이 필요해요.")
                }
            }
            chain.doFilter(BufferedBodyRequest(request, bytes), response)
        } catch (failure: ApiFailure) {
            errors.write(request, response, failure)
        }
    }

    /** 본문 없는 명령의 입력 오류와 크기 제한 초과를 구별한다. */
    private fun oversized(limit: Int): ApiFailure = if (limit == 0) {
        ApiFailure(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "이 요청에는 본문을 보낼 수 없어요.")
    } else {
        ApiFailure(HttpStatus.PAYLOAD_TOO_LARGE, "PAYLOAD_TOO_LARGE", "요청 본문이 너무 커요.")
    }
}

/** 제한된 bytes만 MVC에 전달하며 다른 계층에서 원본 stream을 다시 소비하지 않게 한다. */
private class BufferedBodyRequest(request: HttpServletRequest, private val bytes: ByteArray) : HttpServletRequestWrapper(request) {
    /** 검증한 bytes의 길이를 반환한다. */
    override fun getContentLength(): Int = bytes.size

    /** 검증한 bytes의 길이를 긴 정수로 반환한다. */
    override fun getContentLengthLong(): Long = bytes.size.toLong()

    /** JSON 처리에 필요한 UTF8 reader를 검증한 본문에서 생성한다. */
    override fun getReader(): BufferedReader = BufferedReader(InputStreamReader(inputStream, Charsets.UTF_8))

    /** blocking MVC에서만 사용하는 독립 본문 stream을 반환한다. */
    override fun getInputStream(): ServletInputStream = BufferedBodyStream(bytes)
}

/** 메모리에 한정된 본문을 읽으며 임의의 비동기 servlet 사용을 허용하지 않는다. */
private class BufferedBodyStream(bytes: ByteArray) : ServletInputStream() {
    private val stream = ByteArrayInputStream(bytes)

    /** 본문에서 한 바이트를 읽는다. */
    override fun read(): Int = stream.read()

    /** 검증한 본문이 모두 소비됐는지 반환한다. */
    override fun isFinished(): Boolean = stream.available() == 0

    /** 메모리 읽기는 항상 준비된 상태임을 반환한다. */
    override fun isReady(): Boolean = true

    /** 승인하지 않은 비동기 실행 모델로 전환되지 않도록 명시적으로 거절한다. */
    override fun setReadListener(listener: ReadListener?): Unit = throw UnsupportedOperationException("blocking MVC request body")
}
