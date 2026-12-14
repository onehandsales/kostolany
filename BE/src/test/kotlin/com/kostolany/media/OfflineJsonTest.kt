package com.kostolany.media

import com.fasterxml.jackson.databind.ObjectMapper
import com.kostolany.server.media.application.OfflineJson
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import java.security.MessageDigest
import java.util.HexFormat

/** 오프라인 JSON 정규화의 UTF-16 정렬과 안전 숫자 경계를 확인한다. */
class OfflineJsonTest {
    private val json = OfflineJson(ObjectMapper())

    /** 배열 순서와 Unicode 원문을 보존하며 소문자 제어 문자 이스케이프를 적용한다. */
    @Test
    fun canonicalBytesMatchIndependentDigest() {
        val value = linkedMapOf("\uE000" to "\u000b", "😀" to listOf(2, 1), "a" to "e\u0301\n")
        val canonical = """{"a":"é\n","😀":[2,1],"":"\u000b"}"""
        val expected = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(canonical.toByteArray(Charsets.UTF_8)))
        assertEquals(expected, json.hash(value))
        assertEquals(expected, json.hash(value.entries.reversed().associate { it.toPair() }))
    }

    /** 정의된 DTO 범위를 벗어난 숫자와 잘못된 Unicode를 해시하지 않는다. */
    @Test
    fun invalidValuesAreRejected() {
        for (value in listOf(9007199254740992L, Double.NaN, 0.1, "\uD800")) {
            assertThrows(IllegalStateException::class.java) { json.hash(value) }
        }
    }
}
