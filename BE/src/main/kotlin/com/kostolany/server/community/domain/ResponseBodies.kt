package com.kostolany.server.community.domain

/** 응답의 원시 UTF-16 길이와 ECMAScript 공백을 구분하며 본문을 정규화하지 않는다. */
object ResponseBodies {
    private val whitespace = Regex("\\A[\\u0009-\\u000D\\u0020\\u00A0\\u1680\\u2000-\\u200A\\u2028\\u2029\\u202F\\u205F\\u3000\\uFEFF]+|[\\u0009-\\u000D\\u0020\\u00A0\\u1680\\u2000-\\u200A\\u2028\\u2029\\u202F\\u205F\\u3000\\uFEFF]+\\z")

    /** 저장 가능한 Unicode를 확인한 뒤 양끝 공백만 제거하고 내부 줄바꿈은 보존한다. */
    fun normalize(raw: String): String? {
        if (raw.length > 5000 || !unicode(raw)) return null
        return trim(raw).takeIf { it.isNotEmpty() }
    }

    /** 문자열의 절대 양끝만 정리하여 공백이 아닌 마지막 줄 구분자 앞의 원문을 보존한다. */
    fun trim(value: String): String = value.replace(whitespace, "")

    /** 치환 문자로 손실시키지 않고 NUL과 짝이 없는 surrogate 입력을 거절한다. */
    fun unicode(value: String): Boolean {
        var index = 0
        while (index < value.length) {
            val c = value[index]
            if (c == '\u0000' || Character.isLowSurrogate(c)) return false
            if (Character.isHighSurrogate(c) && (++index >= value.length || !Character.isLowSurrogate(value[index]))) return false
            index++
        }
        return true
    }
}
