package com.kostolany.server.shared.api

import jakarta.servlet.http.HttpServletRequest
import org.springframework.beans.factory.ObjectProvider
import org.springframework.web.bind.WebDataBinder
import org.springframework.web.bind.annotation.ControllerAdvice
import org.springframework.web.bind.annotation.InitBinder
import java.beans.PropertyEditorSupport
import java.util.UUID

/** 등록한 앱 요청의 scalar를 엄격히 바인딩하여 Spring 기본 editor의 관대한 재변환을 막는다. */
@ControllerAdvice
class ScalarParameterBinding(private val policies: ObjectProvider<AppEndpointPolicy>) {
    /** 각 요청의 독립 editor를 만들고 공급자 수신이나 다른 경로에는 적용하지 않는다. */
    @InitBinder
    fun bind(binder: WebDataBinder, request: HttpServletRequest) {
        if (policies.orderedStream().noneMatch { it.matches(request) }) return
        binder.registerCustomEditor(
            UUID::class.java,
            StrictScalarEditor { text ->
                val uuid = UUID.fromString(text)
                require(uuid.version() == 4 && uuid.variant() == 2 && uuid.toString().equals(text, true)) { "UUID format invalid" }
                uuid
            },
        )
        for (type in listOf(Long::class.java, Long::class.javaObjectType)) {
            binder.registerCustomEditor(
                type,
                StrictScalarEditor { text ->
                    require(text.matches(Regex("-?[0-9]+"))) { "Decimal integer required" }
                    val number = text.toLong()
                    require(number in -9007199254740991L..9007199254740991L) { "Safe integer required" }
                    number
                },
            )
        }
        for (type in listOf(Int::class.java, Int::class.javaObjectType)) {
            binder.registerCustomEditor(
                type,
                StrictScalarEditor { text ->
                    require(text.matches(Regex("-?[0-9]+"))) { "Decimal integer required" }
                    text.toInt()
                },
            )
        }
    }
}

/** 요청마다 생성되는 변환 상태를 사용하고 원문을 오류 메시지로 복사하지 않는다. */
private class StrictScalarEditor(private val parse: (String) -> Any) : PropertyEditorSupport() {
    /** 실패한 입력을 기본 UUID/숫자 editor로 다시 성공시키지 않는다. */
    override fun setAsText(text: String?) {
        require(text != null) { "Scalar value required" }
        value = parse(text)
    }
}
