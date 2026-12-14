package com.kostolany.server.media.application

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import org.springframework.stereotype.Component
import java.io.OutputStream
import java.io.OutputStreamWriter
import java.security.DigestOutputStream
import java.security.MessageDigest
import java.util.HexFormat

internal const val OFFLINE_SAFE_INTEGER = 9007199254740991L
internal val offlineHashPattern = Regex("[0-9a-f]{64}")

/** 오프라인 계약의 정수 JSON을 RFC 8785 표현으로 해시한다. */
@Component
internal class OfflineJson(private val mapper: ObjectMapper) {
    /** 해시 입력을 UTF-8로 스트리밍하여 정규 문자열 사본 전체를 만들지 않는다. */
    fun hash(value: Any?): String {
        val digest = MessageDigest.getInstance("SHA-256")
        OutputStreamWriter(DigestOutputStream(OutputStream.nullOutputStream(), digest), Charsets.UTF_8).use { out ->
            write(mapper.valueToTree(value), out)
        }
        return HexFormat.of().formatHex(digest.digest())
    }

    /** 실제 HTTP JSON 직렬화와 같은 바이트 수를 계산한다. */
    fun size(value: Any): Int = mapper.writeValueAsBytes(value).size

    /** 계약에 속한 값만 받아 UTF-16 키 순서와 원래 배열 순서를 보존한다. */
    private fun write(node: JsonNode, out: Appendable) {
        when {
            node.isObject -> {
                out.append('{')
                node.properties().sortedBy { it.key }.forEachIndexed { index, field ->
                    if (index > 0) out.append(',')
                    quoted(field.key, out)
                    out.append(':')
                    write(field.value, out)
                }
                out.append('}')
            }
            node.isArray -> {
                out.append('[')
                node.forEachIndexed { index, element ->
                    if (index > 0) out.append(',')
                    write(element, out)
                }
                out.append(']')
            }
            node.isTextual -> quoted(node.textValue(), out)
            node.isNull || node.isBoolean -> out.append(node.asText())
            node.isIntegralNumber && node.canConvertToLong() && node.longValue() in -OFFLINE_SAFE_INTEGER..OFFLINE_SAFE_INTEGER -> out.append(node.longValue().toString())
            else -> error("offline JSON value integrity")
        }
    }

    /** 제어 문자는 정규 이스케이프로 쓰고 잘못된 surrogate를 거절한다. */
    private fun quoted(value: String, out: Appendable) {
        out.append('"')
        value.forEachIndexed { index, char ->
            when {
                char.isHighSurrogate() -> {
                    check(value.getOrNull(index + 1)?.isLowSurrogate() == true)
                    out.append(char)
                }
                char.isLowSurrogate() -> {
                    check(value.getOrNull(index - 1)?.isHighSurrogate() == true)
                    out.append(char)
                }
                char == '"' || char == '\\' -> out.append('\\').append(char)
                char == '\b' -> out.append("\\b")
                char == '\t' -> out.append("\\t")
                char == '\n' -> out.append("\\n")
                char == '\r' -> out.append("\\r")
                char == '\u000c' -> out.append("\\f")
                char.code < 32 -> out.append("\\u").append(char.code.toString(16).padStart(4, '0'))
                else -> out.append(char)
            }
        }
        out.append('"')
    }
}
