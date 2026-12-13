package com.kostolany.server.reading.application

import com.kostolany.server.account.application.AccountAccess
import com.kostolany.server.account.application.PublicProfiles
import com.kostolany.server.assets.application.AssetAccessResult
import com.kostolany.server.assets.application.AssetReadTarget
import com.kostolany.server.assets.application.AssetReads
import com.kostolany.server.assets.application.assetReadNotFound
import com.kostolany.server.assets.application.assetReadProviderFailure
import com.kostolany.server.assets.application.assetReadVersionChanged
import com.kostolany.server.content.application.DraftQueries
import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.shared.api.RetryHint
import com.kostolany.server.shared.application.database
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.TransactionDefinition
import org.springframework.transaction.support.TransactionTemplate
import java.time.Clock
import java.util.UUID

/** 실제 사진 참조가 존재할 수 있는 공개 및 본인 문맥이다. */
internal enum class AssetReferenceContext { PROFILE, STORY, DRAFT, PREPARATION }

/** 부모 문맥과 그 문맥에 적용할 버전 및 공유 증명을 결속한다. */
internal class AssetAccessInput(val context: AssetReferenceContext, val contextId: UUID, val expectedAssetVersion: Long?, val contentVersion: String?, val friendLinkToken: String?)

/** 부모와 사진을 같은 읽기 기준에서 확인하고 외부 발급 뒤 다시 검증한다. */
@Service
class ReferencedAssetAccess(
    private val accounts: AccountAccess,
    private val profiles: PublicProfiles,
    private val stories: ReadingQueries,
    private val drafts: DraftQueries,
    private val assets: AssetReads,
    private val clock: Clock,
    manager: PlatformTransactionManager,
) {
    private val snapshot = TransactionTemplate(manager).apply {
        isReadOnly = true
        isolationLevel = TransactionDefinition.ISOLATION_REPEATABLE_READ
    }

    /** Storage 요청을 두 거래 사이에서 처리하며 철회 뒤 도착한 권한을 폐기한다. */
    internal fun read(subject: UUID?, id: UUID, input: AssetAccessInput): AssetAccessResult {
        val target = current(subject, id, input)
        val grant = assets.grant(target)
        grant.expiresAt?.let { expiry ->
            if (target != current(subject, id, input)) assetReadVersionChanged()
            if (!clock.instant().isBefore(expiry)) assetReadProviderFailure()
        }
        return AssetAccessResult(target.metadata, grant)
    }

    /** 자산 상태와 버전을 읽기 전에 현재 부모 권한과 실제 참조를 확인한다. */
    private fun current(subject: UUID?, id: UUID, input: AssetAccessInput): AssetReadTarget = database(false) {
        checkNotNull(
            snapshot.execute {
                val actor = subject?.let { accounts.require(it).id }
                val contextId = input.contextId
                val referenced = when (input.context) {
                    AssetReferenceContext.PROFILE -> profiles.read(setOf(contextId))[contextId]?.photoAssetId == id
                    AssetReferenceContext.STORY -> stories.containsImage(contextId, actor, id, checkNotNull(input.contentVersion), input.friendLinkToken)
                    AssetReferenceContext.DRAFT -> drafts.containsImage(requireMember(actor), contextId, id)
                    AssetReferenceContext.PREPARATION -> assets.preparationContains(requireMember(actor), contextId, id)
                }
                if (!referenced) assetReadNotFound()
                assets.target(id, input.expectedAssetVersion)
            },
        )
    }

    /** 공개 경로로 진입해도 본인 문맥에는 초기화된 로그인 계정만 허용한다. */
    private fun requireMember(actor: UUID?): UUID = actor ?: throw ApiFailure(HttpStatus.UNAUTHORIZED, "AUTH_REQUIRED", "로그인이 필요해요.", RetryHint.REAUTHENTICATE)
}
