package com.kostolany.server.sharing.application

import com.kostolany.server.account.application.AccountAccess
import com.kostolany.server.community.application.Relationships
import com.kostolany.server.content.application.StoryReferences
import com.kostolany.server.membership.application.PublicMemberships
import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.sharing.infrastructure.FriendGrantRepository
import com.kostolany.server.sharing.infrastructure.IssuedFriendGrant
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.security.MessageDigest
import java.time.Instant
import java.util.UUID

/** 현재 원문 접근이 허용된 발급 결과를 표시한다. */
data class FriendGrant(val id: UUID, val storyId: UUID, val url: String, val issuedAt: Instant)

/** 과거 발급 사실과 현재 재조회할 수 있는 URL을 구별한다. */
sealed interface CurrentFriendGrant

/** 원래 링크를 현재 요청에 제공할 수 있는 발급 상태다. */
data class AvailableFriendGrant(val value: FriendGrant, val status: String = "available") : CurrentFriendGrant

/** 접근 철회 후에는 확정했던 grant 식별자만 반환한다. */
data class UnavailableFriendGrant(val id: UUID, val status: String = "unavailable") : CurrentFriendGrant

/** 첫 발급과 현재 권한 아래 이루어지는 멱등 재확인을 구분한다. */
data class FriendGrantResult(val operationId: UUID, val replayed: Boolean, val grantId: UUID, val current: CurrentFriendGrant)

/** 행위자와 원문을 직렬화하고 혜택 판정과 고정 grant를 한 거래에 확정한다. */
@Service
class FriendLinkIssuance(
    private val accounts: AccountAccess,
    private val stories: StoryReferences,
    private val relationships: Relationships,
    private val memberships: PublicMemberships,
    private val grants: FriendGrantRepository,
    private val links: FriendLinks,
    private val urls: ShareUrls,
) {
    /** 같은 계정의 명령을 잠금 안에서 확인하고 최초 명령에만 발급 자격을 요구한다. */
    @Transactional(rollbackFor = [Exception::class])
    fun issue(subject: UUID, storyId: UUID, operation: UUID): FriendGrantResult {
        val actor = accounts.require(subject, lock = true).id
        val fingerprint = MessageDigest.getInstance("SHA-256").digest("sharing.friend-link.issue\n$storyId".toByteArray(Charsets.US_ASCII))
        grants.find(actor, operation)?.let { return replay(actor, operation, fingerprint, it) }
        val story = stories.find(storyId, lock = true)?.takeUnless { it.authorId in relationships.blocked(actor) } ?: shareTargetUnavailable()
        if (!story.memberOnly) throw ApiFailure(HttpStatus.CONFLICT, "USE_GENERAL_LINK", "이 글은 일반 공유 주소를 사용해 주세요.")
        val now = grants.now()
        val version = if (story.authorId == actor) {
            null
        } else {
            memberships.friendVersion(actor, now)
                ?: throw ApiFailure(HttpStatus.FORBIDDEN, "FRIEND_LINK_NOT_ALLOWED", "이 글의 Friend Link를 발급할 수 없어요.")
        }
        val origin = urls.origin()
        val id = UUID.randomUUID()
        val keyId = links.issuingKey()
        val token = links.token(keyId, id, storyId)
        val grant = IssuedFriendGrant(id, storyId, fingerprint, keyId, links.digest(token), origin, now)
        grants.insert(actor, operation, grant, version)
        return FriendGrantResult(operation, false, id, available(grant, token))
    }

    /** 최초 발급 자격을 소비하지 않고 현재 열 수 있는 결과만 복원한다. */
    private fun replay(actor: UUID, operation: UUID, fingerprint: ByteArray, grant: IssuedFriendGrant): FriendGrantResult {
        if (!MessageDigest.isEqual(grant.fingerprint, fingerprint)) throw ApiFailure(HttpStatus.CONFLICT, "OPERATION_CONFLICT", "같은 작업 번호에 다른 요청을 사용할 수 없어요.")
        val story = stories.find(grant.storyId, lock = true)
        val current = if (story == null || story.authorId in relationships.blocked(actor)) {
            UnavailableFriendGrant(grant.id)
        } else {
            val token = links.token(grant.keyId, grant.id, grant.storyId)
            if (!MessageDigest.isEqual(grant.digest, links.digest(token))) shareTargetUnavailable()
            available(grant, token)
        }
        return FriendGrantResult(operation, true, grant.id, current)
    }

    /** 발급 때 저장한 origin과 대상에서만 링크를 조합한다. */
    private fun available(grant: IssuedFriendGrant, token: String): AvailableFriendGrant = AvailableFriendGrant(
        FriendGrant(grant.id, grant.storyId, urls.friendAddress(grant.origin, grant.storyId, token), grant.issuedAt),
    )
}
