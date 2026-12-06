package com.kostolany.server.account.application

import com.kostolany.server.account.domain.ProfileSnapshot
import java.util.UUID

/** 현재 Auth 이메일과 앱 초기화 상태를 서로 다른 근거에서 조합한다. */
data class MeResponse(val state: String, val userId: UUID?, val accountKind: String?, val email: String?, val profile: ProfileSnapshot?)

/** 공급자에서 확인한 현재 사용자 정보만 요청 수명 동안 전달한다. */
class CurrentAuthUser(val email: String?, val displayNameCandidates: List<String>)

/** 현재 사용자 조회가 필요한 계정 흐름과 외부 인증 공급자의 의존을 분리한다. */
fun interface CurrentAuthUserPort {
    /** 검증한 신원과 일치하는 현재 공급자 사용자만 반환한다. */
    fun current(subject: UUID): CurrentAuthUser
}
