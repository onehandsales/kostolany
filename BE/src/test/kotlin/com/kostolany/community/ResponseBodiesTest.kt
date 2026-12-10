package com.kostolany.community

import com.kostolany.server.community.domain.ResponseBodies
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** 본문 정리는 FE의 공백 집합과 문자열 경계를 따르고 비공백 제어문자 주변을 보존한다. */
class ResponseBodiesTest {
    /** Java 줄 끝 표식에 포함돼도 ECMAScript 공백이 아닌 NEL 앞의 공백은 원문이다. */
    @Test
    fun preservesSpacesBeforeNonEcmascriptLineTerminator() {
        for (ending in listOf("\u0085", "\u180e", "\u200b", "\u001c")) {
            val expected = "본문 $ending"
            assertEquals(expected, ResponseBodies.normalize("\t$expected"))
            assertEquals(expected, ResponseBodies.normalize("\uFEFF$expected\u00a0"))
            assertEquals(ending, ResponseBodies.normalize(ending))
        }
        assertEquals("본문", ResponseBodies.normalize("\uFEFF\t본문 \r\n\u2028\u2029"))
    }
}
