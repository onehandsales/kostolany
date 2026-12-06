package com.kostolany.server.account.domain

import java.text.Normalizer
import java.time.Instant
import java.util.UUID

/** Auth 신원과 구별되는 서비스 사용자 식별자와 가입 구분을 표현한다. */
data class Account(val id: UUID, val accountKind: String)

/** 현재 확정된 프로필만 표현하고 저장 entity나 파일 URL을 노출하지 않는다. */
data class ProfileSnapshot(val userId: UUID, val name: String, val bio: String, val pronouns: List<String>, val photoAssetId: UUID?, override val version: Long, val createdAt: Instant, override val updatedAt: Instant) : AccountSnapshot

/** 세 종류 계정 저장 결과의 버전과 처리 시각만 공통으로 표현한다. */
interface AccountSnapshot {
    val version: Long
    val updatedAt: Instant?
}

/** 행이 없을 때의 가상 기본값과 저장된 읽기 수준을 같은 조회 형식으로 표현한다. */
data class ReadingSnapshot(val defaultLevel: String = "adult", override val version: Long = 0, override val updatedAt: Instant? = null) : AccountSnapshot

/** OS 계산 결과 대신 사용자가 저장한 다섯 표시 설정과 독립 버전을 표현한다. */
data class DisplaySnapshot(val appTheme: String = "system", val readerTheme: String = "system", val fontScale: Int = 100, val fontFamily: String = "default", val showHighlights: Boolean = true, override val version: Long = 0, override val updatedAt: Instant? = null) : AccountSnapshot

/** 이름과 소개의 정규화 및 코드 포인트 제한을 FE와 같은 의미로 적용한다. */
object ProfileText {
    private val whitespace = Regex("[\\u0009-\\u000D\\u0020\\u00A0\\u1680\\u2000-\\u200A\\u2028\\u2029\\u202F\\u205F\\u3000\\uFEFF]+")
    val pronounValues = setOf("he", "her", "him", "it", "she", "them", "they", "xe", "xem", "xer", "ze", "zem", "zim")

    /** ECMAScript 공백 집합으로 양 끝만 정리한다. */
    private fun trim(value: String): String = value.replace(Regex("^${whitespace.pattern}|${whitespace.pattern}$"), "")

    /** 조합형을 NFC로 만든 뒤 이름 안의 연속 공백을 한 칸으로 합친다. */
    fun name(value: String): String = trim(Normalizer.normalize(value, Normalizer.Form.NFC)).replace(whitespace, " ")

    /** 소개의 줄바꿈을 LF로 통일하고 내부 공백과 줄바꿈은 유지한다. */
    fun bio(value: String): String = trim(Normalizer.normalize(value, Normalizer.Form.NFC).replace("\r\n", "\n").replace('\r', '\n'))

    /** UTF-16 단위 수와 구별하여 코드 포인트와 허용 제어 문자를 검사한다. */
    fun valid(value: String, minimum: Int, maximum: Int): Boolean = value.codePointCount(0, value.length) in minimum..maximum && value.codePoints().allMatch { it !in 0..8 && it !in 11..31 && it != 127 && it !in 0xD800..0xDFFF }
}
