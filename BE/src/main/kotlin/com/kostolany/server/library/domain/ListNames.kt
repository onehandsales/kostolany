package com.kostolany.server.library.domain
import java.text.Normalizer
import java.util.Locale
/** 목록 이름의 비교 키와 표시 문자열은 FE와 같은 유니코드 규칙으로 파생한다. */
object ListNames {
    private val spaces = Regex("[\\u0009-\\u000D\\u0020\\u00A0\\u1680\\u2000-\\u200A\\u2028\\u2029\\u202F\\u205F\\u3000\\uFEFF]+")

    /** 메모의 빈 여부는 ECMAScript 공백으로만 판정하고 원문을 잘라내지 않는다. */
    fun blank(value: String): Boolean = value.isEmpty() || spaces.matches(value)

    /** ECMAScript 공백만 통합하고 이름의 나머지 문자를 보존한다. */
    fun name(raw: String): String = spaces.replace(Normalizer.normalize(raw, Normalizer.Form.NFC), " ").trim(' ')

    /** 실행 기기의 locale과 독립적인 유니코드 소문자로 중복을 비교한다. */
    fun key(name: String): String = name.lowercase(Locale.ROOT)

    /** 설명은 공백과 줄바꿈을 보존하고 정규형만 맞춘다. */
    fun description(raw: String): String = Normalizer.normalize(raw, Normalizer.Form.NFC)

    /** UTF-16 코드 단위 대신 코드 포인트 수로 계약 길이를 검사한다. */
    fun length(value: String): Int = value.codePointCount(0, value.length)

    /** PostgreSQL 문자열에 저장할 수 없는 NUL과 단독 surrogate를 치환 없이 거절한다. */
    fun validText(value: String): Boolean {
        var index = 0
        while (index < value.length) {
            val char = value[index]
            if (char == '\u0000' || Character.isLowSurrogate(char)) return false
            if (Character.isHighSurrogate(char)) {
                if (index + 1 >= value.length || !Character.isLowSurrogate(value[index + 1])) return false
                index++
            }
            index++
        }
        return true
    }
}
