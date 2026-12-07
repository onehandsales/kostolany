package com.kostolany.server.account.application
import com.kostolany.server.account.infrastructure.AccountRepository
import org.springframework.stereotype.Service
import java.util.UUID
/** 다른 모듈이 내부 저장 모델 대신 사용할 초기화된 계정 문맥이다. */
data class AccountContext(val id: UUID, val accountKind: String)

/** 신원 매핑과 행위자 잠금을 account 소유 공개 계약으로 제공한다. */
@Service
class AccountAccess(private val transactions: AccountTransactions) {
    /** 검증된 subject의 본인 계정만 선택하며 외부 Auth 요청을 만들지 않는다. */
    fun require(subject: UUID, lock: Boolean = false): AccountContext = transactions.requireAccount(subject, lock).let { AccountContext(it.id, it.accountKind) }
}
