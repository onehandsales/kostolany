package com.kostolany.server.shared.api
import com.kostolany.server.shared.application.PageInput
import jakarta.servlet.http.HttpServletRequest
import org.springframework.http.HttpStatus
import java.util.UUID
/** 중복 query와 잘못된 숫자를 조용히 첫 값으로 보정하지 않는 파서다. */
class PageParameters(private val request: HttpServletRequest, allowed: Set<String>, repeated: Set<String> = emptySet()) {
    /** 허용하지 않은 이름과 중복 단일값을 HTTP 경계에서 거절한다. */
    init {
        request.parameterMap.forEach { (key, values) ->
            if (key !in allowed || (key !in repeated && values.size != 1)) queryInvalid(if (key in allowed) "/$key" else "/query")
        }
    }

    /** 명시한 빈 값과 문자열 null을 생략으로 취급하지 않는다. */
    fun value(name: String): String? = request.getParameter(name)?.also { if (it.isEmpty() || it == "null") queryInvalid("/$name") }

    /** 기본값도 서명 문맥에 포함될 수 있도록 실제 limit을 확정한다. */
    fun page(onInvalidCursor: () -> Nothing = { queryInvalid("/cursor") }): PageInput = page(2048, onInvalidCursor)

    /** 명세에 별도 상한이 있는 경로도 공통 limit 검증을 사용한다. */
    fun page(maximumCursor: Int, onInvalidCursor: () -> Nothing): PageInput {
        val text = value("limit")
        val limit = if (text == null) {
            20
        } else if (text.matches(Regex("-?[0-9]+"))) {
            text.toIntOrNull() ?: queryInvalid("/limit")
        } else {
            queryInvalid("/limit")
        }
        if (limit !in 1..100) queryInvalid("/limit")
        val cursor = request.getParameter("cursor")
        if (cursor != null && (cursor.isEmpty() || cursor == "null" || cursor.length > maximumCursor || cursor.any { it.code !in 33..126 })) onInvalidCursor()
        return PageInput(limit, cursor)
    }

    /** UUID 집합은 OpenAPI의 쉼표 전송을 파싱하고 정규화 후 중복도 거절한다. */
    fun ids(name: String): List<UUID>? = value(name)?.split(',')?.let { parseIds(name, it, 100) }

    /** 반복 전송을 선언한 query의 UUID만 주어진 개수까지 읽는다. */
    fun repeatedIds(name: String, maximum: Int): List<UUID> = request.getParameterValues(name)?.let { parseIds(name, it.asList(), maximum) }.orEmpty()

    /** 전송 형식에 관계없이 같은 UUID의 중복과 유효하지 않은 값은 거절한다. */
    private fun parseIds(name: String, values: List<String>, maximum: Int): List<UUID> {
        if (values.size !in 1..maximum) queryInvalid("/$name")
        val ids = values.map {
            if (!it.matches(Regex("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-4[0-9a-fA-F]{3}-[89aAbB][0-9a-fA-F]{3}-[0-9a-fA-F]{12}"))) queryInvalid("/$name")
            UUID.fromString(it)
        }
        if (ids.distinct().size != ids.size) queryInvalid("/$name")
        return ids
    }
}

/** query 원문이나 알 수 없는 필드명을 공개하지 않는 입력 오류다. */
fun queryInvalid(path: String): Nothing = throw ApiFailure(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "조회 입력을 확인해 주세요.", fields = listOf(FieldError(path, "INVALID", "허용 조건을 확인해 주세요.")))

/** 사전 cursor의 원문 대신 확인할 입력 필드만 응답에 포함한다. */
fun invalidCatalogCursor(): Nothing = throw ApiFailure(
    HttpStatus.BAD_REQUEST,
    "INVALID_CURSOR",
    "사전 조회 위치를 확인해 주세요.",
    fields = listOf(FieldError("/cursor", "INVALID", "현재 조회 조건의 위치를 사용해 주세요.")),
)
