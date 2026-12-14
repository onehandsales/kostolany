package com.kostolany.media

import com.kostolany.server.media.application.AudioInputLimit
import com.kostolany.server.media.application.audioSlices
import com.kostolany.server.shared.api.ApiFailure
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** 긴 본문의 전체 커버리지와 공급자별 바이트 한도를 순수 계산에서 검증한다. */
class AudioPlanTest {
    /** 최대 작성 길이 규모에서 UTF-16 전체와 원래 공백을 복원할 수 있어야 한다. */
    @Test
    fun coversLongInputInOrder() {
        val input = "한글과 단어가 포함된 문장입니다. ".repeat(24000)
        val limits = AudioInputLimit(2000, 4096)
        val plan = audioSlices(input, "synthetic", limits)
        assertTrue(plan.size > 100)
        assertEquals(0, plan.first().start)
        assertEquals(input.length, plan.last().end)
        assertTrue(plan.zipWithNext().all { (current, next) -> current.end == next.start })
        val chunks = plan.map { input.substring(it.start, it.end) }
        assertTrue(chunks.all { it.codePointCount(0, it.length) <= limits.codePoints && it.toByteArray(Charsets.UTF_8).size <= limits.utf8Bytes })
        assertEquals(input, chunks.joinToString(""))
    }

    /** 결합 글자와 ZWJ 표현은 경계에서 잘리거나 부분 성공으로 처리하지 않는다. */
    @Test
    fun rejectsGraphemeLargerThanWireBudget() {
        val grapheme = "👩‍👧"
        val failure = assertThrows(ApiFailure::class.java) { audioSlices(grapheme, "synthetic", AudioInputLimit(10, 10)) }
        assertEquals("AUDIO_INPUT_UNSUPPORTED", failure.code)
        val input = "각 $grapheme 끝"
        val plan = audioSlices(input, "synthetic", AudioInputLimit(3, 11))
        assertTrue(plan.any { input.substring(it.start, it.end) == grapheme })
        assertEquals(input, plan.joinToString("") { input.substring(it.start, it.end) })
    }
}
