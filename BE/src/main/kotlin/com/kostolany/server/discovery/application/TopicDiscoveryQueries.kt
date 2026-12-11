package com.kostolany.server.discovery.application

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import com.kostolany.server.account.application.AccountAccess
import com.kostolany.server.account.application.PublicProfiles
import com.kostolany.server.catalog.application.ReadingCatalog
import com.kostolany.server.catalog.application.Target
import com.kostolany.server.catalog.application.Topic
import com.kostolany.server.catalog.application.TopicDiscoveryCatalog
import com.kostolany.server.collections.application.publicListStoryVisible
import com.kostolany.server.community.application.Relationships
import com.kostolany.server.community.application.StoryInteractions
import com.kostolany.server.content.application.PublishedContents
import com.kostolany.server.library.application.Lists
import com.kostolany.server.reading.application.ReadingPresentation
import com.kostolany.server.reading.application.StoryCard
import com.kostolany.server.reading.application.StoryCards
import com.kostolany.server.reading.application.StoryIdentity
import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.shared.api.RetryHint
import com.kostolany.server.shared.application.PageCandidate
import com.kostolany.server.shared.application.PageInput
import com.kostolany.server.shared.application.PageResult
import com.kostolany.server.shared.infrastructure.SnapshotPages
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Isolation
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

/** 토픽의 현재 공개 정보와 실제 집계 및 보관 표시를 구분한다. */
data class TopicDetail(val topic: Topic, val storyCount: Long, val followerCount: Long, val related: List<Topic>, val curationIds: List<UUID>, val referenceDisplay: JsonNode?)

/** 미리보기 배치와 전체 공개 목록이 같은 원본 목록을 가리킨다. */
data class Curation(val id: UUID, val title: String, val curator: StoryIdentity, val listId: UUID, val previewStories: List<StoryCard>)

/** 토픽 상세와 목록 접근을 같은 읽기 거래로 조합한다. */
@Service
class TopicDiscoveryQueries(
    private val catalog: TopicDiscoveryCatalog,
    private val accounts: AccountAccess,
    private val contents: PublishedContents,
    private val relationships: Relationships,
    private val lists: Lists,
    private val mapper: ObjectMapper,
    private val interactions: StoryInteractions,
    private val cards: StoryCards,
    private val pages: SnapshotPages,
    private val profiles: PublicProfiles,
    private val readingCatalog: ReadingCatalog,
    private val presentation: ReadingPresentation,
) {
    /** 토픽 집계와 큐레이션의 현재 공개 범위를 같은 snapshot에서 확인한다. */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    fun detail(subject: UUID?, id: UUID): TopicDetail {
        val actor = subject?.let { accounts.require(it).id }
        val source = catalog.topic(id) ?: topicDiscoveryUnavailable()
        val blocked = relationships.blocked(actor)
        val curations = catalog.curations(id)
        val readableLists = readablePublicLists(curations.map { it.listId }.toSet(), blocked)
        val storyCount = contents.publicTopicCount(id, blocked)
        val followerCount = relationships.publicCounts(Target("topic", id)).followers
        if (storyCount > 9007199254740991 || followerCount > 9007199254740991) {
            throw ApiFailure(HttpStatus.SERVICE_UNAVAILABLE, "COUNT_UNAVAILABLE", "집계를 확인할 수 없어요.", RetryHint.LATER)
        }
        val result = TopicDetail(source.topic, storyCount, followerCount, catalog.related(id), curations.filter { it.listId in readableLists }.map { it.id }, source.referenceDisplay)
        return bounded(result)
    }

    /** 현재 공개 목록 소속과 열람 가능한 미리보기 배치에서 최대 여섯 글을 돌려준다. */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    fun curation(subject: UUID?, id: UUID): Curation {
        val actor = subject?.let { accounts.require(it).id }
        val source = catalog.curation(id) ?: topicDiscoveryUnavailable()
        val blocked = relationships.blocked(actor)
        if (source.listId !in readablePublicLists(setOf(source.listId), blocked)) topicDiscoveryUnavailable()
        val members = lists.itemReferences(setOf(source.listId))[source.listId].orEmpty().toSet()
        val placements = catalog.previews(id).map { it.target.id }.filter { it in members }.distinct()
        val sources = contents.cards(placements.toSet())
        val preview = placements.mapNotNull(sources::get).filter { publicListStoryVisible(it, actor, blocked) }.take(6)
        val rendered = cards.read(preview, actor, blocked)
        return bounded(Curation(source.id, source.title, curator(source.curator), source.listId, preview.map { rendered.getValue(it.id) }))
    }

    /** 현재 공개이며 목록 소유자와의 차단으로 접근이 철회되지 않은 원본만 남긴다. */
    private fun readablePublicLists(ids: Set<UUID>, blocked: Set<UUID>): Set<UUID> = lists.publicOwners(ids).filterValues { it !in blocked }.keys

    /** 목록 소유권과 별개로 원본에 지정된 종류의 큐레이터 표시를 읽는다. */
    private fun curator(target: Target): StoryIdentity {
        if (target.kind == "publication") {
            val p = readingCatalog.publications(setOf(target.id)).getValue(target.id)
            presentation.bundle(p.avatarBundleKey)
            return StoryIdentity("publication", p.id, p.name, p.handle, null, p.avatarBundleKey, p.verified)
        }
        val p = profiles.read(setOf(target.id)).getValue(target.id)
        val bundle = if (p.photoAssetId == null) p.metadata.path("reference").path("avatarBundleKey").textValue() else null
        presentation.bundle(bundle)
        return StoryIdentity("writer", p.id, p.name, p.metadata.path("handle").textValue(), p.photoAssetId, bundle, p.metadata.path("verified").asBoolean(false))
    }

    /** 명시 토픽 배치와 현재 개인 제외 상태를 같은 snapshot으로 읽는다. */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    fun stories(subject: UUID?, id: UUID, input: PageInput): PageResult<StoryCard> {
        val actor = subject?.let { accounts.require(it).id }
        val source = catalog.topic(id) ?: topicDiscoveryUnavailable()
        val relations = relationships.read(actor)
        val hidden = interactions.hidden(actor)
        val hiddenIds = hidden.filter { it.active }.map { it.id }.toSet()
        val placements = catalog.stories(id).distinctBy { it.target.id }
        val sources = contents.cards(placements.map { it.target.id }.toSet())
        val visible = sources.values.filter { story ->
            story.visibility == "public" && story.id !in hiddenIds &&
                !relations.excludes(Target("writer", story.authorId)) &&
                story.publicationId?.let { relations.excludes(Target("publication", it)) } != true
        }
        val rendered = cards.read(visible, actor, relations.blocked)
        val candidates = placements.mapNotNull { placement ->
            rendered[placement.target.id]?.let { PageCandidate(it.id.toString(), it, placement) }
        }
        return bounded(pages.page(input, "topic-stories:$actor:$id", candidates, listOf(source.topic.version, placements, relations.evidence, hidden)))
    }

    /** 결과 크기 초과 시 관련 배열을 자르지 않고 요청을 거절한다. */
    private fun <T> bounded(result: T): T {
        if (mapper.writeValueAsBytes(result).size > 1048576) throw ApiFailure(HttpStatus.PAYLOAD_TOO_LARGE, "PAYLOAD_TOO_LARGE", "응답 범위가 너무 커요.")
        return result
    }
}

/** 공개 조회에서 부재와 권한으로 미가용한 상태를 같은 오류로 전달한다. */
private fun topicDiscoveryUnavailable(): Nothing = throw ApiFailure(HttpStatus.NOT_FOUND, "RESOURCE_UNAVAILABLE", "공개 자료를 확인할 수 없어요.")
