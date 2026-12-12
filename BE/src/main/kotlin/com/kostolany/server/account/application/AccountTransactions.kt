package com.kostolany.server.account.application

import com.kostolany.server.account.domain.Account
import com.kostolany.server.account.domain.DisplaySnapshot
import com.kostolany.server.account.domain.ProfileSnapshot
import com.kostolany.server.account.domain.ReadingSnapshot
import com.kostolany.server.account.infrastructure.AccountRepository
import com.kostolany.server.library.application.DefaultReadingList
import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.shared.api.RetryHint
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

/** 외부 Auth 조회를 포함하지 않는 계정 초기화와 조회 거래를 소유한다. */
@Service
class AccountTransactions(private val repository: AccountRepository, private val readingList: DefaultReadingList) {
    /** 외부 인증 없이 현재 거래에서 이미 저장된 행위자 행을 잠근다. */
    fun lockActor(actor: UUID): Boolean = repository.lockActor(actor)

    /** 무행과 준비 완료를 구분하며 GET으로 어떤 행도 생성하지 않는다. */
    @Transactional(readOnly = true)
    fun me(subject: UUID, email: String?): MeResponse = response(repository.find(subject), email)

    /** 자연 키가 같은 경쟁 요청에서도 사용자와 프로필을 함께 한 번만 생성한다. */
    @Transactional(rollbackFor = [Exception::class])
    fun bootstrap(subject: UUID, email: String?, candidate: String?): MeResponse {
        repository.find(subject, true)?.let { return initialized(it, email) }
        if (candidate == null) throw ApiFailure(HttpStatus.CONFLICT, "INITIAL_NAME_REQUIRED", "초기 이름을 확인해 주세요.")
        val id = UUID.randomUUID()
        val at = repository.time()
        val inserted = repository.insert(subject, id, at)
        if (inserted) repository.insertProfile(id, candidate, at)
        return initialized(checkNotNull(repository.find(subject, true)), email, if (inserted) at else null)
    }

    /** 명시 bootstrap에서만 목록 모듈의 기본 목록을 같은 거래로 보장한다. */
    private fun initialized(account: Account, email: String?, at: java.time.Instant? = null): MeResponse {
        val current = response(account, email)
        readingList.ensure(account.id, at ?: repository.time(checkNotNull(current.profile).updatedAt))
        return current
    }

    /** 앱 사용자가 존재하지만 프로필이 없는 상태를 정상 초기화로 숨기지 않는다. */
    private fun response(account: Account?, email: String?): MeResponse = if (account == null) MeResponse("needsInitialization", null, null, email, null) else MeResponse("ready", account.id, account.accountKind, email, checkNotNull(repository.profile(account.id)) { "Account profile integrity failure" })

    /** 업무 변경 전 초기화된 본인 계정만 선택하며 다른 사용자 ID를 입력받지 않는다. */
    fun requireAccount(subject: UUID, lock: Boolean = false): Account = repository.find(subject, lock) ?: throw ApiFailure(HttpStatus.CONFLICT, "ACCOUNT_NOT_INITIALIZED", "계정 초기화가 필요해요.", RetryHint.NONE)

    /** 프로필 조회 실패를 빈 기본값으로 바꾸지 않는다. */
    @Transactional(readOnly = true)
    fun profile(subject: UUID): ProfileSnapshot = checkNotNull(repository.profile(requireAccount(subject).id)) { "Account profile integrity failure" }

    /** 기본 읽기 수준의 부재와 DB 조회 실패를 구분한다. */
    @Transactional(readOnly = true)
    fun reading(subject: UUID): ReadingSnapshot = repository.reading(requireAccount(subject).id)

    /** 표시 설정의 가상 기본값과 실제 저장 상태를 구분해 읽는다. */
    @Transactional(readOnly = true)
    fun display(subject: UUID): DisplaySnapshot = repository.display(requireAccount(subject).id)
}
