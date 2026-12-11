package com.kostolany.server.discovery.application

import com.fasterxml.jackson.databind.ObjectMapper
import com.kostolany.server.account.application.AccountAccess
import com.kostolany.server.catalog.application.CatalogQuery
import com.kostolany.server.catalog.application.Placement
import com.kostolany.server.catalog.application.Target
import com.kostolany.server.catalog.application.Topic
import com.kostolany.server.community.application.RelationshipContext
import com.kostolany.server.community.application.Relationships
import com.kostolany.server.community.application.StoryInteractions
import com.kostolany.server.content.application.PublishedCardSource
import com.kostolany.server.content.application.PublishedContents
import com.kostolany.server.reading.application.StoryCard
import com.kostolany.server.reading.application.StoryCards
import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.shared.application.PageCandidate
import com.kostolany.server.shared.application.PageInput
import com.kostolany.server.shared.application.PageResult
import com.kostolany.server.shared.infrastructure.SnapshotPages
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Isolation
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

/** 전체 토픽 사전과 실제 섹션 편성 및 추가 추천 여부를 반환한다. */
data class Explore(val topics: List<Topic>, val trending: List<StoryCard>, val staffPicks: List<StoryCard>, val recommended: List<StoryCard>, val writers: List<Recommendation>, val publications: List<Recommendation>, val more: ExploreMore)

/** 같은 현재 권한의 더 보기 후보가 요약 밖에 있는지 표현한다. */
data class ExploreMore(val recommendations: Boolean, val publications: Boolean, val topics: Boolean)

/** 명시 편성의 현재 공개 카드와 개인 필터를 같은 읽기 거래로 조합한다. */
@Service
class BrowseQueries(
    private val accounts: AccountAccess,
    private val catalog: CatalogQuery,
    private val contents: PublishedContents,
    private val relationships: Relationships,
    private val interactions: StoryInteractions,
    private val cards: StoryCards,
    private val pages: SnapshotPages,
    private val mapper: ObjectMapper,
    private val discovery: DiscoveryQueries,
) {
    /** 현재 홈 탭의 실제 배치와 개인 관계를 하나의 페이지 문맥으로 결속한다. */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    fun feed(subject: UUID?, view: String, input: PageInput): PageResult<StoryCard> {
        val actor = subject?.let { accounts.require(it).id }
        val relations = relationships.read(actor)
        val hidden = interactions.hidden(actor)
        val slot = when (view) {
            "forYou" -> "for_you"
            "following" -> "following_seed"
            "featured" -> "featured"
            else -> error("Unsupported feed view")
        }
        val placements = if (view == "following" && actor == null) emptyList() else catalog.placements(slot)
        val sources = visibleStories(placements, relations, hidden.filter { it.active }.map { it.id }.toSet())
        val followed = relations.relationships.filterValues { it.active }.keys
        val topicMemberships = if (view == "following" && followed.any { it.kind == "topic" }) contents.topics(sources.map { it.id }.toSet()) else emptyMap()
        val matched = if (view == "following") {
            sources.filter { story ->
                Target("writer", story.authorId) in followed ||
                    story.publicationId?.let { Target("publication", it) in followed } == true ||
                    topicMemberships[story.id].orEmpty().any { Target("topic", it) in followed }
            }
        } else {
            sources
        }
        val projection = cards.read(matched, actor, relations.blocked)
        val candidates = placements.mapNotNull { p ->
            projection[p.target.id]?.let { PageCandidate(it.id.toString(), it, p) }
        }.distinctBy { it.key }
        return bounded(pages.page(input, "feed:$actor:$view", candidates, listOf(placements, relations.evidence, hidden, topicMemberships)))
    }

    /** 현재 공개 편성 전체와 더 보기 후보를 하나의 읽기 거래에서 비교한다. */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    fun explore(subject: UUID?): Explore {
        val actor = subject?.let { accounts.require(it).id }
        val relations = relationships.read(actor)
        val hidden = interactions.hidden(actor).filter { it.active }.map { it.id }.toSet()
        val topics = catalog.topics()
        val trending = catalog.placements("trending")
        val picks = catalog.placements("staff_picks")
        val recommended = catalog.placements("explore_recommended")
        val sources = visibleStories(trending + picks + recommended, relations, hidden)
        val projection = cards.read(sources, actor, relations.blocked)
        val writerSlots = catalog.placements("suggested_writers")
        val publicationSlots = catalog.placements("recommended_publications")
        val suggestions = catalog.placements("explore")
        val targets = discovery.recommendationTargets(writerSlots + publicationSlots + suggestions, relations)
        val writers = writerSlots.mapNotNull { targets[it.target]?.recommendation(relations) }
        val publications = publicationSlots.mapNotNull { targets[it.target]?.recommendation(relations) }
        val shown = (writers + publications).map { it.target }.toSet()
        val extra = suggestions.map { it.target }.filter { it in targets && it !in shown }
        // DIS-004와 동일한 사전 전체를 응답하므로 토픽 요약 밖의 활성 항목은 없다.
        return bounded(
            Explore(
                topics,
                trending.mapNotNull { projection[it.target.id] },
                picks.mapNotNull { projection[it.target.id] },
                recommended.mapNotNull { projection[it.target.id] },
                writers,
                publications,
                ExploreMore(extra.isNotEmpty(), extra.any { it.kind == "publication" }, false),
            ),
        )
    }

    /** 공개 관련 카드에만 적용되는 추천 제외 조건을 사용한다. */
    private fun visibleStories(placements: List<Placement>, relations: RelationshipContext, hidden: Set<UUID>): List<PublishedCardSource> = contents.cards(placements.map { it.target.id }.toSet()).values.filter { story ->
        story.visibility == "public" && story.id !in hidden &&
            !relations.excludes(Target("writer", story.authorId)) &&
            story.publicationId?.let { relations.excludes(Target("publication", it)) } != true
    }

    /** 응답 보호 한도를 넘으면 배치 항목을 누락시키지 않고 오류로 반환한다. */
    private fun <T> bounded(value: T): T {
        if (mapper.writeValueAsBytes(value).size > 1048576) throw ApiFailure(HttpStatus.PAYLOAD_TOO_LARGE, "PAYLOAD_TOO_LARGE", "응답 범위를 줄여 다시 조회해 주세요.")
        return value
    }
}
