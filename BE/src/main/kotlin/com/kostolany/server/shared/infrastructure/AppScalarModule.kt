package com.kostolany.server.shared.infrastructure

import com.fasterxml.jackson.core.JsonGenerator
import com.fasterxml.jackson.core.JsonParser
import com.fasterxml.jackson.core.JsonToken
import com.fasterxml.jackson.databind.DeserializationContext
import com.fasterxml.jackson.databind.JsonMappingException
import com.fasterxml.jackson.databind.SerializerProvider
import com.fasterxml.jackson.databind.deser.std.StdDeserializer
import com.fasterxml.jackson.databind.module.SimpleModule
import com.fasterxml.jackson.databind.ser.std.StdSerializer
import org.springframework.stereotype.Component
import java.time.Instant
import java.time.format.DateTimeFormatterBuilder
import java.time.temporal.ChronoUnit
import java.util.UUID

/** 앱 공통 UUID·UTC 밀리초·안전 정수 계약을 JSON 경계에서 유지한다. */
@Component
class AppScalarModule : SimpleModule("app-scalars") {
    /** 외부 공급자 원문용 별도 파서와 구별되는 앱 scalar 처리를 등록한다. */
    init {
        addDeserializer(UUID::class.java, AppUuidDeserializer())
        addDeserializer(Instant::class.java, AppInstantDeserializer())
        addSerializer(Instant::class.java, AppInstantSerializer())
        addDeserializer(Long::class.java, SafeLongDeserializer())
        addDeserializer(Long::class.javaObjectType, SafeLongDeserializer())
        addSerializer(Long::class.javaObjectType, SafeLongSerializer())
    }
}

/** 축약 UUID와 다른 버전을 거절하고 기존 대소문자 정규화만 허용한다. */
private class AppUuidDeserializer : StdDeserializer<UUID>(UUID::class.java) {
    /** 문자열 형식과 v4/variant를 검사한 UUID만 반환한다. */
    override fun deserialize(parser: JsonParser, context: DeserializationContext): UUID {
        val value = if (parser.currentToken == JsonToken.VALUE_STRING) parser.text else ""
        val uuid = runCatching { UUID.fromString(value) }.getOrNull()
        if (uuid == null || uuid.version() != 4 || uuid.variant() != 2 || !uuid.toString().equals(value, true)) {
            throw JsonMappingException.from(parser, "UUID format invalid")
        }
        return uuid
    }
}

/** 앱 시각 입력은 밀리초 UTC 형식으로 제한하고 잘못된 값을 보정하지 않는다. */
private class AppInstantDeserializer : StdDeserializer<Instant>(Instant::class.java) {
    private val formatter = DateTimeFormatterBuilder().appendInstant(3).toFormatter()

    /** 형식과 달력 유효성을 모두 확인한 시각을 반환한다. */
    override fun deserialize(parser: JsonParser, context: DeserializationContext): Instant {
        val text = if (parser.currentToken == JsonToken.VALUE_STRING) parser.text else ""
        if (!text.matches(Regex("^\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}\\.\\d{3}Z$"))) throw JsonMappingException.from(parser, "UTC millisecond time required")
        val value = runCatching { Instant.parse(text) }.getOrElse { throw JsonMappingException.from(parser, "Time invalid") }
        if (formatter.format(value) != text) throw JsonMappingException.from(parser, "Time normalization not allowed")
        return value
    }
}

/** 응답 시각을 밀리초로 출력하되 더 정밀한 값의 조용한 잘라내기를 금지한다. */
private class AppInstantSerializer : StdSerializer<Instant>(Instant::class.java) {
    private val formatter = DateTimeFormatterBuilder().appendInstant(3).toFormatter()

    /** 원본 정밀도가 계약에 맞는 경우에만 UTC 시각을 직렬화한다. */
    override fun serialize(value: Instant, generator: JsonGenerator, provider: SerializerProvider) {
        require(value.truncatedTo(ChronoUnit.MILLIS) == value) { "App time precision invalid" }
        val text = formatter.format(value)
        require(text.matches(Regex("^\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}\\.\\d{3}Z$"))) { "App time range invalid" }
        generator.writeString(text)
    }
}

/** JSON Long 입력의 부동소수 변환과 JavaScript 안전 범위 초과를 거절한다. */
private class SafeLongDeserializer : StdDeserializer<Long>(Long::class.java) {
    /** 정수 token과 표현 가능 범위를 모두 검사한다. */
    override fun deserialize(parser: JsonParser, context: DeserializationContext): Long {
        if (parser.currentToken != JsonToken.VALUE_NUMBER_INT) throw JsonMappingException.from(parser, "Integer required")
        val value = parser.bigIntegerValue
        if (value.abs() > java.math.BigInteger.valueOf(9007199254740991L)) throw JsonMappingException.from(parser, "Safe integer required")
        return value.toLong()
    }
}

/** 서버의 큰 정수를 반올림해 정상 응답으로 내보내지 않는다. */
private class SafeLongSerializer : StdSerializer<Long>(Long::class.javaObjectType) {
    /** 안전 정수 범위의 원본 값만 출력한다. */
    override fun serialize(value: Long, generator: JsonGenerator, provider: SerializerProvider) {
        require(value in -9007199254740991L..9007199254740991L) { "App integer range invalid" }
        generator.writeNumber(value)
    }
}
