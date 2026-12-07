package com.kostolany.server.shared.api
import com.kostolany.server.shared.application.PageInput
import jakarta.servlet.http.HttpServletRequest
import org.springframework.http.HttpStatus
import java.util.UUID
/** 중복 query와 잘못된 숫자를 조용히 첫 값으로 보정하지 않는 파서다. */
class PageParameters(private val request: HttpServletRequest, allowed: Set<String>) {
    /** 허용하지 않은 이름과 중복 단일값을 HTTP 경계에서 거절한다. */
    init {
        request.parameterMap.forEach { (key, values) -> if (key !in allowed || values.size != 1) queryInvalid(if (key in allowed) "/$key" else "/query") }
    }

    /** 명시한 빈 값과 문자열 null을 생략으로 취급하지 않는다. */
    fun value(name: String): String? = request.getParameter(name)?.also { if (it.isEmpty() || it == "null") queryInvalid("/$name") }

    /** 기본값도 서명 문맥에 포함될 수 있도록 실제 limit을 확정한다. */
    fun page(): PageInput {
        val text = value("limit")
        val limit = if (text == null) {
            20
        } else if (text.matches(Regex("-?[0-9]+"))) {
            text.toIntOrNull() ?: queryInvalid("/limit")
        } else {
            queryInvalid("/limit")
        }
        if (limit !in 1..100) queryInvalid("/limit")
        val cursor = value("cursor")
        if (cursor != null && (cursor.length > 2048 || cursor.any { it.code !in 33..126 })) queryInvalid("/cursor")
        return PageInput(limit, cursor)
    }

    /** UUID 집합은 OpenAPI의 쉼표 전송을 파싱하고 정규화 후 중복도 거절한다. */
    fun ids(name: String): List<UUID>? = value(name)?.split(',')?.map {
        if (!it.matches(Regex("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-4[0-9a-fA-F]{3}-[89aAbB][0-9a-fA-F]{3}-[0-9a-fA-F]{12}"))) queryInvalid("/$name")
        UUID.fromString(it)
    }?.also { if (it.size !in 1..100 || it.distinct().size != it.size) queryInvalid("/$name") }
}

/** query 원문이나 알 수 없는 필드명을 공개하지 않는 입력 오류다. */
fun queryInvalid(path: String): Nothing = throw ApiFailure(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "조회 입력을 확인해 주세요.", fields = listOf(FieldError(path, "INVALID", "허용 조건을 확인해 주세요.")))
