package com.kostolany.server.account.application

import com.kostolany.server.assets.application.AssetActorAccess
import org.springframework.stereotype.Service
import java.util.UUID

/** 기존 account에서 assets로 향하는 의존으로 초기화된 사진 조회 계정을 제공한다. */
@Service
class AccountAssetAccess(private val accounts: AccountAccess) : AssetActorAccess {
    /** 인증 서버 재호출이나 행 잠금 없이 기존 계정 조회를 재사용한다. */
    override fun require(subject: UUID): UUID = accounts.require(subject).id
}
