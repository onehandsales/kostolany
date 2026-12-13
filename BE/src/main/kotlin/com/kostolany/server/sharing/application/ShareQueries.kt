package com.kostolany.server.sharing.application

import com.fasterxml.jackson.databind.ObjectMapper
import com.kostolany.server.account.application.AccountAccess
import com.kostolany.server.catalog.application.CatalogQuery
import com.kostolany.server.catalog.application.Target
import com.kostolany.server.collections.application.ListQueries
import com.kostolany.server.library.application.ListRecord
import com.kostolany.server.reading.application.PassageReading
import com.kostolany.server.reading.application.ReadingPresentation
import com.kostolany.server.reading.application.ReadingQueries
import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.shared.api.RetryHint
import com.kostolany.server.shared.api.queryInvalid
import com.kostolany.server.shared.application.EcmaText
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Isolation
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

/** 서버가 확인한 동일 선택 표현과 UTF-16 구절 범위다. */
data class SharePassage(val storyId: UUID, val contentVersion: String, val start: Long, val end: Long, val text: String)

/** 기기에서 카드로 렌더링할 공개 표시이며 본문 이미지나 캡처 데이터를 담지 않는다. */
data class ShareCardData(val title: String, val subtitle: String, val authorName: String, val photoAssetId: UUID?, val readingMinutes: Int?, val avatarBundleKey: String?, val bodyImagesIncluded: Boolean = false)

/** 현재 공유 가능한 대상의 주소와 기기 전달 자료다. */
data class ShareAddress(val target: Target, val url: String, val title: String, val text: String, val card: ShareCardData, val passage: SharePassage?)

/** 검증 직후 대상 화면이 현재 권한을 다시 검사할 때 전달할 문맥이다. */
data class ResolvedLink(val target: Target, val friendLinkToken: String?, val passage: SharePassage?, val destination: String)

/** 여러 소유 모듈의 현재 접근과 공유 카드 원본을 한 읽기 시점에 조합한다. */
@Service
class ShareQueries(
    private val accounts: AccountAccess,
    private val catalog: CatalogQuery,
    private val lists: ListQueries,
    private val reading: ReadingQueries,
    private val passages: PassageReading,
    private val presentation: ReadingPresentation,
    private val urls: ShareUrls,
    private val friendLinks: FriendLinks,
    private val mapper: ObjectMapper,
) {
    /** 공유 조회 POST는 공개 표시와 주소만 만들고 데이터베이스에 효과를 남기지 않는다. */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    fun address(subject: UUID?, target: Target, passage: SharePassage?): ShareAddress {
        if (passage != null && (target.kind != "story" || target.id != passage.storyId)) queryInvalid("/passage")
        val actor = subject?.let { accounts.require(it).id }
        val card = card(actor, target)
        if (isBlankShareText(card.title)) throw ApiFailure(HttpStatus.FORBIDDEN, "SHARING_NOT_ALLOWED", "이 대상은 공유할 수 없어요.")
        val excerpt = passage?.let {
            val text = passages.shareText(it.storyId, it.contentVersion, it.start, it.end)
            if (text != it.text) passageChanged()
            it.copy(text = text)
        }
        val message = excerpt?.let { "“${it.text}”\n${card.title}" } ?: card.title
        val display = excerpt?.let { card.copy(subtitle = it.text) } ?: card
        return bounded(ShareAddress(target, urls.address(target, excerpt), card.title, message, display, excerpt))
    }

    /** 수신자의 현재 링크·부모 접근과 구절을 하나의 읽기 스냅샷에서 확인한다. */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    fun resolve(subject: UUID?, url: String): ResolvedLink {
        val actor = subject?.let { accounts.require(it).id }
        val (target, token, coordinates) = urls.parse(url)
        val destination = when (target.kind) {
            "story" -> {
                friendLinks.verify(token, target.id)
                reading.shareableCard(target.id, actor) ?: shareTargetUnavailable()
                "story"
            }
            "list" -> {
                publicList(actor, target.id, issuingAddress = false)
                "list"
            }
            else -> {
                currentTarget(target)
                if (target.kind == "topic") "topic" else "identity"
            }
        }
        val passage = coordinates?.let {
            val text = passages.shareText(target.id, it.contentVersion, it.start, it.end)
            if (isBlankShareText(text)) passageChanged()
            SharePassage(target.id, it.contentVersion, it.start, it.end, text)
        }
        return bounded(ResolvedLink(target, token, passage, destination))
    }

    /** 실제 직렬화한 UTF-8 응답 크기를 제한하고 구절이나 카드의 일부만 보내지 않는다. */
    private fun <T> bounded(value: T): T {
        if (mapper.writeValueAsBytes(value).size > 1_048_576) {
            throw ApiFailure(HttpStatus.PAYLOAD_TOO_LARGE, "PAYLOAD_TOO_LARGE", "응답 범위를 줄여 다시 조회해 주세요.")
        }
        return value
    }

    /** 오래되었거나 현재 공유할 수 없는 구절은 원문을 노출하지 않고 재선택을 안내한다. */
    private fun passageChanged(): Nothing = throw ApiFailure(HttpStatus.CONFLICT, "PASSAGE_CHANGED", "본문과 선택 범위를 다시 확인해 주세요.", RetryHint.RELOAD)

    /** 현재 대상만 조합하여 글과 목록의 공개 조건을 표시 투영에도 적용한다. */
    private fun card(actor: UUID?, target: Target): ShareCardData = when (target.kind) {
        "story" -> {
            val story = reading.shareableCard(target.id, actor) ?: shareTargetUnavailable()
            val author = identity(Target("writer", story.authorId))
            ShareCardData(story.title, presentation.optional(story.presentation, "subtitle") ?: "", author.name, author.photoAssetId, story.readingMinutes, author.avatarBundleKey)
        }
        "list" -> {
            val list = publicList(actor, target.id, issuingAddress = true)
            val owner = identity(list.ownerUser?.let { Target("writer", it) } ?: Target("publication", checkNotNull(list.ownerPublication)))
            ShareCardData(checkNotNull(list.name), checkNotNull(list.description), owner.name, owner.photoAssetId, null, owner.avatarBundleKey)
        }
        "writer", "publication", "topic" -> identity(target).let {
            ShareCardData(it.name, it.bio.orEmpty(), it.name, it.photoAssetId, null, it.avatarBundleKey)
        }
        else -> queryInvalid("/target/kind")
    }

    /** 공개 목록만 접근시키고 본인 주소 조회에서는 공유 금지를 따로 안내한다. */
    private fun publicList(actor: UUID?, id: UUID, issuingAddress: Boolean): ListRecord {
        val list = lists.available(actor, id) ?: shareTargetUnavailable()
        if (list.visibility == "public") return list
        if (issuingAddress) throw ApiFailure(HttpStatus.FORBIDDEN, "SHARING_NOT_ALLOWED", "이 목록은 공유할 수 없어요.")
        shareTargetUnavailable()
    }

    /** 카탈로그의 현재 공개 대상을 원래 종류와 UUID로 찾는다. */
    private fun currentTarget(target: Target) = catalog.targets(setOf(target))[target]?.takeIf { it.active } ?: shareTargetUnavailable()

    /** 현재 공개 표시와 프로필 사진 또는 허용된 보관 아바타를 읽는다. */
    private fun identity(target: Target) = currentTarget(target).also {
        presentation.bundle(it.avatarBundleKey)
    }
}

/** 화면의 공유 가능 판정과 같은 ECMAScript 공백 집합만 사용한다. */
private val shareWhitespace = Regex("[${EcmaText.WHITESPACE_CHARACTERS}]*")

/** 공유 문구를 자르지 않고 공백만 있는 값인지 확인한다. */
internal fun isBlankShareText(value: String): Boolean = shareWhitespace.matches(value)

/** 비공개·삭제·차단 등 접근 불가는 공유 응답에서 원인을 노출하지 않는다. */
internal fun shareTargetUnavailable(): Nothing = throw ApiFailure(HttpStatus.NOT_FOUND, "SHARE_TARGET_UNAVAILABLE", "공유 대상을 확인할 수 없어요.")
