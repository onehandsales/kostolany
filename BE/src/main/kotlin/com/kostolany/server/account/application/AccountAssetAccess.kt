package com.kostolany.server.account.application

import com.kostolany.server.assets.application.AssetActorAccess
import org.springframework.stereotype.Service
import java.util.UUID

/** 기존 account에서 assets로 향하는 의존으로 초기화된 사진 조회 계정을 제공한다. */
@Service
class AccountAssetAccess(private val accounts: AccountAccess, private val transactions: AccountTransactions) : AssetActorAccess {
    /** 인증 서버를 재호출하지 않고 필요한 계정 행 잠금까지 기존 경계에 위임한다. */
    override fun require(subject: UUID, lock: Boolean): UUID = accounts.require(subject, lock).id

    /** 사용자 식별자로 저장된 작업의 행위자를 잠근다. */
    override fun lockActor(actor: UUID): Boolean = transactions.lockActor(actor)
}
