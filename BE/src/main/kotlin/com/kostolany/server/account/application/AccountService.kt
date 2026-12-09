package com.kostolany.server.account.application

import com.kostolany.server.account.domain.ProfileText
import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.shared.api.FieldError
import com.kostolany.server.shared.application.database
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import java.util.UUID

/** 외부 Auth 조회를 끝낸 뒤 짧은 앱 거래를 호출하고 공개 오류로 변환한다. */
@Service
class AccountService(private val auth: CurrentAuthUserPort, private val transactions: AccountTransactions) {
    /** 현재 이메일은 JWT claim 대신 공급자 조회 결과에서만 가져온다. */
    fun me(subject: UUID): MeResponse {
        val current = auth.current(subject)
        return database(false) { transactions.me(subject, current.email) }
    }

    /** 명시 입력과 공급자 표시명 후보의 검증을 구별하고 기존 프로필을 덮지 않는다. */
    fun bootstrap(subject: UUID, initialName: String?): MeResponse {
        val supplied = initialName?.let {
            val normalized = ProfileText.name(it)
            if (it.length > 40 || !ProfileText.valid(normalized, 1, 50)) invalid("/initialName", if (normalized.isEmpty()) "REQUIRED" else "INVALID_VALUE")
            normalized
        }
        val current = auth.current(subject)
        val candidate = supplied ?: current.displayNameCandidates.asSequence().map(ProfileText::name).firstOrNull { ProfileText.valid(it, 1, 50) }
        return database(true) { transactions.bootstrap(subject, current.email, candidate) }
    }
}

/** 입력 원문을 노출하지 않는 안정된 필드 오류를 생성한다. */
fun invalid(path: String, code: String = "INVALID_VALUE"): Nothing = throw ApiFailure(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "입력값을 확인해 주세요.", fields = listOf(FieldError(path, code, "입력값을 확인해 주세요.")))
