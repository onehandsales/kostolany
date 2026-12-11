package com.kostolany.server.shared.application

/** 화면의 문자열과 서버 비교에 공통인 유니코드 규칙을 제공한다. */
object EcmaText {
    /** ECMAScript에서 공백이나 줄 구분자로 취급하는 문자 범위를 표현한다. */
    const val WHITESPACE_CHARACTERS = "\\u0009-\\u000D\\u0020\\u00A0\\u1680\\u2000-\\u200A\\u2028\\u2029\\u202F\\u205F\\u3000\\uFEFF"

    /** 영어 로캘의 소문자 변환과 대문자 시그마의 유니코드 문맥을 적용한다. */
    fun lowercase(value: String): String {
        if ('Σ' !in value) return value.lowercase()
        val points = value.codePoints().toArray()
        val result = StringBuilder(value.length)
        var casedBefore = false
        for ((index, point) in points.withIndex()) {
            if (point == 'Σ'.code) {
                var next = index + 1
                while (next < points.size && caseIgnorable(points[next])) next++
                val casedAfter = next < points.size && cased(points[next])
                result.append(if (casedBefore && !casedAfter) 'ς' else 'σ')
            } else {
                result.appendCodePoint(point)
            }
            if (!caseIgnorable(point)) casedBefore = cased(point)
        }
        return result.toString().lowercase()
    }

    /** 유니코드 대소문자 문맥에서 건너뛰는 범주와 문장부호를 판별한다. */
    private fun caseIgnorable(point: Int): Boolean = when (Character.getType(point)) {
        Character.NON_SPACING_MARK.toInt(),
        Character.ENCLOSING_MARK.toInt(),
        Character.FORMAT.toInt(),
        Character.MODIFIER_LETTER.toInt(),
        Character.MODIFIER_SYMBOL.toInt(),
        -> true
        else -> point in caseIgnorablePunctuation
    }

    /** 일반 범주 외에 유니코드 Case Ignorable에 해당하는 문장부호를 보관한다. */
    private val caseIgnorablePunctuation = intArrayOf(
        0x0027, 0x002E, 0x003A, 0x00B7, 0x0387, 0x055F, 0x05F4, 0x2018, 0x2019, 0x2024, 0x2027,
        0xFE13, 0xFE52, 0xFE55, 0xFF07, 0xFF0E, 0xFF1A,
    )

    /** 시그마의 앞뒤 문맥에 쓰이는 대소문자 유무를 확인한다. */
    private fun cased(point: Int): Boolean = Character.isUpperCase(point) || Character.isLowerCase(point) || Character.isTitleCase(point)
}
