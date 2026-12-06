package com.kostolany.server.shared.api

import jakarta.servlet.http.HttpServletRequest
import org.springframework.http.server.PathContainer
import org.springframework.web.util.pattern.PathPatternParser

/** 실제 구현한 앱 endpoint만 인증·입력 크기 정책에 연결하며 공급자 수신은 등록하지 않는다. */
data class AppEndpointPolicy(
    val method: String,
    val path: String,
    val authenticationRequired: Boolean = true,
    val maxBodyBytes: Int? = null,
) {
    private val pattern = PathPatternParser.defaultInstance.parse(path)

    /** 정책의 잘못된 경로·크기를 시작 시 거절하여 암묵적인 공개 경로를 만들지 않는다. */
    init {
        require(path.startsWith("/") && !path.startsWith("/v1/provider-events/"))
        require(method in setOf("GET", "POST", "PUT", "PATCH", "DELETE"))
        require(maxBodyBytes == null || maxBodyBytes in 1 until Int.MAX_VALUE)
    }

    /** method와 구조화한 경로를 함께 대조하여 다른 명령에 정책을 재사용하지 않는다. */
    fun matches(request: HttpServletRequest): Boolean = request.method == method && pattern.matches(PathContainer.parsePath(request.servletPath.ifEmpty { request.requestURI }))
}
