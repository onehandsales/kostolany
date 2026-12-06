package com.kostolany.server.shared.api

import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.slf4j.LoggerFactory
import org.slf4j.MDC
import org.springframework.web.filter.OncePerRequestFilter

/** 요청의 상관관계와 캐시 제한을 적용하고 정상·예외 종료 모두에서 로그 문맥을 정리한다. */
class RequestContextFilter(private val errors: ApiErrorWriter) : OncePerRequestFilter() {
    private val log = LoggerFactory.getLogger(javaClass)

    /** 입력 URL·토큰·본문을 기록하지 않고 식별자·상태·소요 시간만 남긴다. */
    override fun doFilterInternal(request: HttpServletRequest, response: HttpServletResponse, chain: FilterChain) {
        val previous = MDC.getCopyOfContextMap()
        val start = System.nanoTime()
        val id = errors.requestId(request)
        MDC.clear()
        MDC.put("requestId", id.toString())
        response.setHeader("X-Request-Id", id.toString())
        response.setHeader("Cache-Control", "private, no-store")
        var completed = false
        try {
            chain.doFilter(request, response)
            completed = true
        } finally {
            log.info("http finished requestId={} outcome={} status={} code={} elapsedMs={}", id, if (completed) "response" else "exception", response.status, request.getAttribute("app.errorCode") ?: "none", (System.nanoTime() - start) / 1000000)
            MDC.clear()
            if (previous != null) MDC.setContextMap(previous)
        }
    }
}
