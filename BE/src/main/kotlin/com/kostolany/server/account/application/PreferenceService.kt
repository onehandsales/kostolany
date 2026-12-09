package com.kostolany.server.account.application
import com.kostolany.server.account.domain.DisplaySnapshot
import com.kostolany.server.account.domain.ReadingSnapshot
import com.kostolany.server.shared.application.database
import org.springframework.stereotype.Service
import java.util.UUID

/** 본문 임시 선택과 별개인 개인 기본 읽기·표시 설정의 입력을 검증한다. */
@Service
class PreferenceService(private val accounts: AccountTransactions, private val mutations: AccountMutations) {
    /** 실제 조회 장애를 가상 기본값의 성공으로 바꾸지 않는다. */
    fun display(subject: UUID): DisplaySnapshot = database(false) { accounts.display(subject) }

    /** 테마·서체·정수 간격과 전체 snapshot을 검증하고 원자적 저장에 전달한다. */
    fun saveDisplay(subject: UUID, operation: UUID, expected: Long, appTheme: String, readerTheme: String, fontScale: Int, fontFamily: String, highlights: Boolean): AccountWriteResult<DisplaySnapshot> {
        if (expected !in 0..9007199254740991L) invalid("/expectedVersion")
        if (appTheme !in setOf("system", "light", "dark")) invalid("/appTheme", "INVALID_ENUM")
        if (readerTheme !in setOf("system", "light", "dark")) invalid("/readerTheme", "INVALID_ENUM")
        if (fontScale !in 80..200) invalid("/fontScale")
        if (fontScale % 20 != 0) invalid("/fontScale", "INVALID_STEP")
        if (fontFamily !in setOf("default", "serif", "sans")) invalid("/fontFamily", "INVALID_ENUM")
        return database(true) { mutations.display(subject, operation, expected, appTheme, readerTheme, fontScale, fontFamily, highlights) }
    }

    /** 미저장 기본 수준은 가상값이며 조회만으로 행을 생성하지 않는다. */
    fun reading(subject: UUID): ReadingSnapshot = database(false) { accounts.reading(subject) }

    /** 허용된 설명 수준만 저장하며 나이·학교·본문을 수정하지 않는다. */
    fun saveReading(subject: UUID, operation: UUID, expected: Long, level: String): AccountWriteResult<ReadingSnapshot> {
        if (expected !in 0..9007199254740991L) invalid("/expectedVersion")
        if (level !in setOf("elementary", "middle", "high", "adult")) invalid("/defaultLevel", "INVALID_ENUM")
        return database(true) { mutations.reading(subject, operation, expected, level) }
    }
}
