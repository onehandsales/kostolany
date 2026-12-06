package com.kostolany.server.shared.api

import com.fasterxml.jackson.databind.JsonMappingException
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.slf4j.LoggerFactory
import org.springframework.http.HttpStatus
import org.springframework.http.converter.HttpMessageNotReadableException
import org.springframework.web.HttpMediaTypeNotAcceptableException
import org.springframework.web.HttpMediaTypeNotSupportedException
import org.springframework.web.bind.MethodArgumentNotValidException
import org.springframework.web.bind.MissingRequestHeaderException
import org.springframework.web.bind.MissingServletRequestParameterException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.method.annotation.HandlerMethodValidationException
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException

/** MVC 오류를 입력값이나 내부 예외 문자열 없이 기존 HTTP 계약으로 변환한다. */
@RestControllerAdvice
class ApiExceptionHandler(private val errors: ApiErrorWriter) {
    private val log = LoggerFactory.getLogger(javaClass)

    /** application에서 명시한 공개 오류와 재시도 힌트를 보존한다. */
    @ExceptionHandler(ApiFailure::class)
    fun application(failure: ApiFailure, request: HttpServletRequest, response: HttpServletResponse) {
        errors.write(request, response, failure)
    }

    /** Bean Validation의 입력 위치만 노출하고 rejectedValue나 공급자 메시지는 제외한다. */
    @ExceptionHandler(MethodArgumentNotValidException::class)
    fun validation(failure: MethodArgumentNotValidException, request: HttpServletRequest, response: HttpServletResponse) {
        val fields = failure.bindingResult.fieldErrors.map {
            FieldError("/" + it.field.replace(Regex("\\[(\\d+)]"), ".$1").split('.').joinToString("/") { part -> part.replace("~", "~0").replace("/", "~1") }, "INVALID_VALUE", "입력값을 확인해 주세요.")
        }
        errors.write(request, response, ApiFailure(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "입력값을 확인해 주세요.", fields = fields))
    }

    /** DTO에 실제 선언된 필드의 JSON 오류만 위치와 안전한 코드로 반환한다. */
    @ExceptionHandler(HttpMessageNotReadableException::class)
    fun json(failure: HttpMessageNotReadableException, request: HttpServletRequest, response: HttpServletResponse) {
        val mapping = generateSequence<Throwable>(failure) { it.cause }.filterIsInstance<JsonMappingException>().firstOrNull()
        val references = mapping?.path.orEmpty()
        var uuid = false
        val segments = references.map { reference ->
            val field = reference.fieldName
            if (field == null && reference.index >= 0) {
                reference.index.toString()
            } else {
                val type = (reference.from as? Class<*>) ?: reference.from?.javaClass
                val declared = type?.declaredFields?.firstOrNull { it.name == field && !java.lang.reflect.Modifier.isStatic(it.modifiers) }
                uuid = declared?.type == java.util.UUID::class.java
                declared?.name?.replace("~", "~0")?.replace("/", "~1")
            }
        }
        val fields = if (segments.isNotEmpty() && segments.none { it == null }) listOf(FieldError("/" + segments.joinToString("/"), if (uuid) "INVALID_FORMAT" else "INVALID_TYPE", "입력값 형식을 확인해 주세요.")) else emptyList()
        errors.write(request, response, ApiFailure(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "요청 형식을 확인해 주세요.", fields = fields))
    }

    /** query/header 오류는 확인되지 않은 필드나 원문 없이 잘못된 요청으로 처리한다. */
    @ExceptionHandler(MethodArgumentTypeMismatchException::class, MissingRequestHeaderException::class, MissingServletRequestParameterException::class)
    fun malformed(request: HttpServletRequest, response: HttpServletResponse) {
        errors.write(request, response, ApiFailure(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "요청 형식을 확인해 주세요."))
    }

    /** 입력 제약 실패와 서버 반환 계약 위반을 구분하여 내부 결함을400으로 숨기지 않는다. */
    @ExceptionHandler(HandlerMethodValidationException::class)
    fun methodValidation(failure: HandlerMethodValidationException, request: HttpServletRequest, response: HttpServletResponse) {
        if (failure.isForReturnValue) unexpected(failure, request, response) else malformed(request, response)
    }

    /** 지원하지 않는 본문 media type을 입력 오류와 구분한다. */
    @ExceptionHandler(HttpMediaTypeNotSupportedException::class)
    fun mediaType(request: HttpServletRequest, response: HttpServletResponse) {
        errors.write(request, response, ApiFailure(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "UNSUPPORTED_MEDIA_TYPE", "지원하지 않는 본문 형식이에요."))
    }

    /** 클라이언트의 응답 형식 요구가 지원 범위 밖이면 내부 오류 대신406을 반환한다. */
    @ExceptionHandler(HttpMediaTypeNotAcceptableException::class)
    fun responseType(request: HttpServletRequest, response: HttpServletResponse) {
        errors.write(request, response, ApiFailure(HttpStatus.NOT_ACCEPTABLE, "NOT_ACCEPTABLE", "JSON 응답을 받을 수 있도록 요청해 주세요."))
    }

    /** 예상하지 못한 실패는 원인 형식만 기록하고 원문·SQL·비밀을 응답이나 로그에 넣지 않는다. */
    @ExceptionHandler(Exception::class)
    fun unexpected(failure: Exception, request: HttpServletRequest, response: HttpServletResponse) {
        log.error("http failed requestId={} exceptionType={}", errors.requestId(request), failure.javaClass.name)
        errors.write(request, response, ApiFailure(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR", "요청을 처리하지 못했어요.", RetryHint.CHECK_OPERATION))
    }
}
