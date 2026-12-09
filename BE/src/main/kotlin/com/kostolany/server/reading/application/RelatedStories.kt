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
class RelatedStories(private val accounts: AccountAccess, private val contents: PublishedContents, private val catalog: ReadingCatalog, private val profiles: PublicProfiles, private val relationships: Relationships, private val interactions: StoryInteractions, private val library: StoryLibraryStates, private val presentation: ReadingPresentation, private val pages: SnapshotPages) {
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
        val authors = profiles.read(stories.map { it.authorId }.toSet())
        val publications = catalog.publications(stories.mapNotNull { it.publicationId }.toSet())
        val counts = interactions.counts(stories.associate { it.id to it.authorId }, actor, relations.blocked)
        val states = library.read(actor, stories.map { it.id }.toSet())
        presentation.validateCardImages(stories, contents.images(stories.map { it.revisionId }.toSet()))
        val cards = stories.associate { s ->
            val author = checkNotNull(authors[s.authorId])
            val avatar = if (author.photoAssetId == null) author.metadata.path("reference").path("avatarBundleKey").takeIf { it.isTextual }?.textValue() else null
            presentation.bundle(avatar)
            val publication = s.publicationId?.let { checkNotNull(publications[it]) }
            presentation.bundle(publication?.avatarBundleKey)
            val count = checkNotNull(counts[s.id])
            val state = checkNotNull(states[s.id])
            check(count.claps in 0..9007199254740991 && count.rootResponses in 0..9007199254740991)
            s.id to StoryCard(s.id, s.kind, s.title, presentation.optional(s.presentation, "subtitle") ?: "", if (s.kind == "written") author.name else presentation.optional(s.presentation, "sourceName") ?: "", StoryIdentity("writer", author.id, author.name, author.metadata.path("handle").takeIf { it.isTextual }?.textValue(), author.photoAssetId, avatar, author.metadata.path("verified").asBoolean(false)), publication?.let { StoryIdentity("publication", it.id, it.name, it.handle, null, it.avatarBundleKey, it.verified) }, s.memberOnly, s.visibility, s.publishedAt, presentation.optional(s.presentation, "publishedLabel"), s.readingMinutes, s.contentVersion(), presentation.hero(s), count.claps, count.rootResponses, referenceCounts(s.presentation), state.bookmarked, state.viewed)
        }
        val candidates = placements.mapNotNull { p -> cards[p.target.id]?.let { PageCandidate(p.id.toString(), it, listOf(p.position, p.version)) } }
        return pages.page(input, "related:$actor:$storyId:$section", candidates, listOf(base.revisionId, base.authorId, base.visibility, placements, relations.evidence, hidden))
    }

    /** 보관 총수와 실제 기여를 합산하지 않고 원래 근거를 별도로 반환한다. */
    private fun referenceCounts(source: JsonNode): JsonNode? {
        val counts = source.get("interactionLabels")?.takeUnless { it.isEmpty } ?: return null
        return JsonNodeFactory.instance.objectNode().also { out -> for (key in listOf("claps", "roots", "evidenceRef")) out.set<JsonNode>(key, counts.get(key) ?: JsonNodeFactory.instance.nullNode()) }
    }
}
