package com.kostolany.server.reading.application
import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.node.JsonNodeFactory
import com.kostolany.server.account.application.AccountAccess
import com.kostolany.server.account.application.PublicProfiles
import com.kostolany.server.catalog.application.ReadingCatalog
import com.kostolany.server.catalog.application.Target
import com.kostolany.server.community.application.Relationships
import com.kostolany.server.community.application.StoryInteractions
import com.kostolany.server.content.application.PublishedContents
import com.kostolany.server.library.application.StoryLibraryStates
import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.shared.application.PageCandidate
import com.kostolany.server.shared.application.PageInput
import com.kostolany.server.shared.application.PageResult
import com.kostolany.server.shared.infrastructure.SnapshotPages
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Isolation
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.util.UUID
/** typed 공개 신원과 현재 사진을 제공하고 인증 원본을 노출하지 않는다. */
data class StoryIdentity(val kind: String, val id: UUID, val name: String, val handle: String?, val photoAssetId: UUID?, val avatarBundleKey: String?, val verified: Boolean)

/** 실제 집계와 보관 숫자를 구분하고 본문 전문 없이 카드 표시만 반환한다. */
data class StoryCard(val id: UUID, val kind: String, val title: String, val subtitle: String, val sourceName: String, val author: StoryIdentity, val publication: StoryIdentity?, val memberOnly: Boolean, val visibility: String, val publishedAt: Instant?, val publishedLabel: String?, val readingMinutes: Int, val contentVersion: String, val hero: JsonNode?, val claps: Long, val rootResponses: Long, val referenceDisplay: JsonNode?, val bookmarked: Boolean, val viewed: Boolean)

/** 원문 접근과 추천 필터·표시·집계를 한 snapshot에서 조율한다. */
@Service
class RelatedStories(private val accounts: AccountAccess, private val contents: PublishedContents, private val catalog: ReadingCatalog, private val relationships: Relationships, private val interactions: StoryInteractions, private val cards: StoryCards, private val pages: SnapshotPages) {
    /** 명시 슬롯에서 현재 노출 가능한 후보 전체를 같은 기준으로 페이지화한다. */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    fun read(subject: UUID?, storyId: UUID, section: String, input: PageInput): PageResult<StoryCard> {
        val actor = subject?.let { accounts.require(it).id }
        val base = contents.cards(setOf(storyId))[storyId] ?: throw ApiFailure(HttpStatus.NOT_FOUND, "RESOURCE_UNAVAILABLE", "자료를 확인할 수 없어요.")
        val relations = relationships.read(actor)
        if (base.authorId in relations.blocked) throw ApiFailure(HttpStatus.NOT_FOUND, "RESOURCE_UNAVAILABLE", "자료를 확인할 수 없어요.")
        val hidden = interactions.hidden(actor)
        val hiddenIds = hidden.filter { it.active }.map { it.id }.toSet()
        val placements = catalog.placements(storyId, section)
        val all = contents.cards(placements.map { it.target.id }.toSet())
        val stories = placements.mapNotNull { placement ->
            val s = checkNotNull(all[placement.target.id]) { "placement story integrity" }
            if (s.id == storyId || s.visibility != "public" || s.authorId in relations.blocked || Target("writer", s.authorId) in relations.muted || s.publicationId?.let { Target("publication", it) in relations.muted } == true || s.id in hiddenIds) null else s
        }
        val cards = cards.read(stories, actor, relations.blocked)
        val candidates = placements.mapNotNull { p -> cards[p.target.id]?.let { PageCandidate(p.id.toString(), it, listOf(p.position, p.version)) } }
        return pages.page(input, "related:$actor:$storyId:$section", candidates, listOf(base.revisionId, base.authorId, base.visibility, placements, relations.evidence, hidden))
    }
}
