package com.kostolany.server.account.application

import com.kostolany.server.library.application.ScopeActorAccess
import org.springframework.stereotype.Service
import java.util.UUID

/** 기존 account→library 방향에서 scope가 필요한 최소 계정 접근만 제공한다. */
@Service
class AccountScopeAccess(private val accounts: AccountAccess) : ScopeActorAccess {
    /** 별도 거래나 Auth 네트워크 호출 없이 기존 계정 원본과 actor 잠금을 재사용한다. */
    override fun require(subject: UUID, lock: Boolean): UUID = accounts.require(subject, lock).id
}
