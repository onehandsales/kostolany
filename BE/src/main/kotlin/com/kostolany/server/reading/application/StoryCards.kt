package com.kostolany.server.reading.application
import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.node.JsonNodeFactory
import com.kostolany.server.account.application.AccountAccess
import com.kostolany.server.account.application.PublicProfiles
import com.kostolany.server.catalog.application.ReadingCatalog
import com.kostolany.server.catalog.application.Target
import com.kostolany.server.community.application.Relationships
import com.kostolany.server.community.application.StoryInteractions
import com.kostolany.server.content.application.PublishedCardSource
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

/** 본문을 읽지 않고 목록과 관련 글이 공유하는 현재 카드 표시를 일괄 투영한다. */
@Service
class StoryCards(private val contents: PublishedContents, private val catalog: ReadingCatalog, private val profiles: PublicProfiles, private val interactions: StoryInteractions, private val library: StoryLibraryStates, private val presentation: ReadingPresentation) {
    /** 호출자가 결정한 접근 가능 후보에만 공개 신원·집계·개인 상태를 결합한다. */
    fun read(stories: List<PublishedCardSource>, actor: UUID?, blocked: Set<UUID>): Map<UUID, StoryCard> {
        val authors = profiles.read(stories.map { it.authorId }.toSet())
        val publications = catalog.publications(stories.mapNotNull { it.publicationId }.toSet())
        val counts = interactions.counts(stories.associate { it.id to it.authorId }, actor, blocked)
        val states = library.read(actor, stories.map { it.id }.toSet())
        presentation.validateCardImages(stories, contents.images(stories.map { it.revisionId }.toSet()))
        return stories.associate { s ->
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
    }

    /** 보관 총수와 실제 기여를 합산하지 않고 원래 근거를 별도로 반환한다. */
    private fun referenceCounts(source: JsonNode): JsonNode? {
        val counts = source.get("interactionLabels")?.takeUnless { it.isEmpty } ?: return null
        return JsonNodeFactory.instance.objectNode().also { out -> for (key in listOf("claps", "roots", "evidenceRef")) out.set<JsonNode>(key, counts.get(key) ?: JsonNodeFactory.instance.nullNode()) }
    }
}
