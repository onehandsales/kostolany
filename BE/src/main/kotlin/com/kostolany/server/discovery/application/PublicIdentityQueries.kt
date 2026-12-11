package com.kostolany.server.discovery.application

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import com.kostolany.server.account.application.AccountAccess
import com.kostolany.server.account.application.PublicProfile
import com.kostolany.server.account.application.PublicProfiles
import com.kostolany.server.catalog.application.CatalogQuery
import com.kostolany.server.catalog.application.PublicationProfile
import com.kostolany.server.catalog.application.Target
import com.kostolany.server.catalog.application.reference
import com.kostolany.server.collections.application.ListQueries
import com.kostolany.server.collections.application.ListView
import com.kostolany.server.community.application.PublicFollowLink
import com.kostolany.server.community.application.Relationship
import com.kostolany.server.community.application.Relationships
import com.kostolany.server.content.application.PublishedCardSource
import com.kostolany.server.content.application.PublishedContents
import com.kostolany.server.library.application.ListRecord
import com.kostolany.server.library.application.Lists
import com.kostolany.server.membership.application.PublicMembership
import com.kostolany.server.membership.application.PublicMemberships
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
import java.time.Instant
import java.util.UUID

/** 공개 소개와 현재 탭 접근을 한 읽기 기준으로 반환한다. */
data class PublicIdentity(
    val identity: StoryIdentity,
    val bio: String,
    val about: List<String>,
    val website: String?,
    val pronouns: List<String>,
    val membership: PublicMembership?,
    val followers: Long,
    val following: Long,
    val pinnedStoryIds: List<UUID>,
    val referenceDisplay: JsonNode?,
    val canReadStories: Boolean,
    val canReadLists: Boolean,
)

/** 페이지별 StoryCard와 공개 고정 글 전체의 순서를 함께 반환한다. */
data class IdentityStories(val items: List<StoryCard>, val nextCursor: String?, val snapshot: String, val total: Long?, val showTotal: Boolean, val pinnedIds: List<UUID>)

/** 공개 신원 조회에 필요한 같은 원본의 소개와 표시 버전을 보관한다. */
private data class IdentitySource(val identity: StoryIdentity, val bio: String, val about: List<String>, val website: String?, val pronouns: List<String>, val referenceDisplay: JsonNode?, val version: Long)

/** 공개 신원의 직접 접근과 같은 snapshot의 표시를 소유 모듈에서 조합한다. */
@Service
class PublicIdentityQueries(
    private val accounts: AccountAccess,
    private val profiles: PublicProfiles,
    private val catalog: CatalogQuery,
    private val relationships: Relationships,
    private val contents: PublishedContents,
    private val membership: PublicMemberships,
    private val presentation: ReadingPresentation,
    private val cards: StoryCards,
    private val pages: SnapshotPages,
    private val mapper: ObjectMapper,
    private val lists: Lists,
    private val listQueries: ListQueries,
) {
    /** 차단된 작가의 About은 유지하고 접근할 수 없는 고정 글은 반환하지 않는다. */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    fun profile(subject: UUID?, target: Target): PublicIdentity {
        val actor = subject?.let { accounts.require(it).id }
        val source = source(target)
        val blocked = relationships.blocked(actor)
        return bounded(projectProfiles(listOf(source), blocked).single())
    }

    /** 검색 후보의 공개 작가 소개를 단건과 동일한 필드로 조합한다. */
    fun writerProfiles(values: List<PublicProfile>, blocked: Set<UUID>): List<PublicIdentity> = projectProfiles(values.map(::source), blocked)

    /** 검색 후보의 공개 Publication 소개에도 같은 집계와 고정 글 판정을 적용한다. */
    fun publicationProfiles(values: List<PublicationProfile>, blocked: Set<UUID>): List<PublicIdentity> = projectProfiles(values.map(::source), blocked)

    /** 공개 신원 수와 무관하게 집계·회원·고정 글 원본을 일괄 읽는다. */
    private fun projectProfiles(sources: List<IdentitySource>, blocked: Set<UUID>): List<PublicIdentity> {
        val targets = sources.map { Target(it.identity.kind, it.identity.id) }.toSet()
        val readable = targets.filter { it.kind != "writer" || it.id !in blocked }.toSet()
        val placements = catalog.pinnedStories(readable)
        val pinnedSources = contents.cards(placements.values.flatten().map { it.target.id }.toSet())
        val counts = relationships.publicCounts(targets)
        val memberships = membership.read(targets.filter { it.kind == "writer" }.map { it.id }.toSet(), Instant.now())
        return sources.map { source ->
            val target = Target(source.identity.kind, source.identity.id)
            val count = counts.getValue(target)
            if (count.followers > 9007199254740991 || count.following > 9007199254740991) {
                throw ApiFailure(HttpStatus.SERVICE_UNAVAILABLE, "COUNT_UNAVAILABLE", "집계를 확인할 수 없어요.", RetryHint.LATER)
            }
            val pins = placements[target].orEmpty().mapNotNull { placement ->
                pinnedSources[placement.target.id]?.takeIf { ownsStory(target, it) && it.visibility == "public" && it.authorId !in blocked }?.id
            }
            val canRead = target in readable
            val publicMembership = if (target.kind == "writer") memberships.getValue(target.id) else null
            PublicIdentity(source.identity, source.bio, source.about, source.website, source.pronouns, publicMembership, count.followers, count.following, pins, source.referenceDisplay, canRead, canRead)
        }
    }

    /** 글 전체의 현재 접근과 고정·작성·보관 순서를 같은 snapshot에서 조합한다. */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    fun stories(subject: UUID?, target: Target, visibility: String, input: PageInput): IdentityStories {
        val actor = subject?.let { accounts.require(it).id }
        val source = source(target)
        val blocked = relationships.blocked(actor)
        if (target.kind == "writer" && target.id in blocked) identityUnavailable()
        if (visibility == "unlisted" && (target.kind != "writer" || target.id != actor)) {
            throw ApiFailure(HttpStatus.FORBIDDEN, "ACTION_NOT_ALLOWED", "이 글 목록을 볼 수 없어요.")
        }
        val stories = contents.identityCards(target.id, target.kind == "publication", visibility).filter { it.authorId !in blocked }
        val byId = stories.associateBy { it.id }
        val pins = if (visibility == "public") catalog.pinnedStories(target).filter { it.target.id in byId } else emptyList()
        val pinnedIds = pins.map { it.target.id }
        val pinnedSet = pinnedIds.toSet()
        val remaining = stories.filterNot { it.id in pinnedSet }
        val written = remaining.filter { it.kind == "written" }.sortedWith(compareBy<PublishedCardSource, Instant?>(nullsLast(reverseOrder())) { it.publishedAt }.thenBy { it.id.toString() })
        val archived = remaining.filter { it.kind != "written" }
        val order = catalog.catalogOrder("story", archived.map { it.id }.toSet())
        val references = archived.sortedWith(compareBy<PublishedCardSource, Int?>(nullsLast(naturalOrder())) { order[it.id]?.position }.thenBy { it.id.toString() })
        val sorted = pinnedIds.map { byId.getValue(it) } + written + references
        val rendered = cards.read(sorted, actor, blocked)
        val candidates = sorted.map { PageCandidate(it.id.toString(), rendered.getValue(it.id), listOf(order[it.id])) }
        val page = pages.page(input, "identity-stories:$actor:${target.key()}:$visibility", candidates, listOf(source.version, pins))
        return bounded(IdentityStories(page.items, page.nextCursor, page.snapshot, page.total, page.showTotal, pinnedIds))
    }

    /** 공개 목록을 같은 권한·epoch의 기존 List projection으로 반환한다. */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    fun lists(subject: UUID?, target: Target, input: PageInput): PageResult<ListView> {
        val actor = subject?.let { accounts.require(it).id }
        val source = source(target)
        val blocked = relationships.blocked(actor)
        if (target.kind == "writer" && target.id in blocked) identityUnavailable()
        val rows = lists.publicOwned(target.id, target.kind == "publication")
        val ids = rows.map { it.id }.toSet()
        val placements = catalog.catalogOrder("list", ids)
        val sorted = rows.sortedWith(compareBy<ListRecord, Int?>(nullsLast(naturalOrder())) { placements[it.id]?.position }.thenBy { it.createdAt }.thenBy { it.id.toString() })
        val references = lists.itemReferences(ids)
        val display = listQueries.project(sorted, references, actor, "public", blocked)
        val candidates = sorted.map { row -> PageCandidate(row.id.toString(), display.getValue(row.id), listOf(row, placements[row.id], references[row.id])) }
        return bounded(pages.page(input, "identity-lists:$actor:${target.key()}", candidates, listOf(source.version, blocked.map(UUID::toString).sorted())))
    }

    /** 공개 관계와 조회자 자신의 관계 버튼 상태를 서로 다른 소유권으로 계산한다. */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    fun relationships(subject: UUID?, target: Target, direction: String, input: PageInput): PageResult<Recommendation> {
        val actor = subject?.let { accounts.require(it).id }
        val source = source(target)
        val links = when {
            direction == "followers" -> relationships.publicFollowers(target)
            target.kind == "writer" -> relationships.publicFollowing(target.id)
            else -> emptyList()
        }
        val targets = links.map { it.target }.toSet()
        val displays = catalog.targets(targets)
        val viewer = relationships.states(actor, targets)
        val order = listOf("writer", "publication").flatMap { kind ->
            catalog.catalogOrder(kind, targets.filter { it.kind == kind }.map { it.id }.toSet()).values
        }.associateBy { it.target }
        val sorted = links.sortedWith(
            compareBy<PublicFollowLink, Int?>(nullsLast(naturalOrder())) { order[it.target]?.position }
                .thenBy { if (it.target in order) null else it.followedAt }
                .thenBy { it.target.key() },
        )
        val candidates = sorted.map { link ->
            val d = checkNotNull(displays[link.target]) { "public follow integrity" }
            presentation.bundle(d.avatarBundleKey)
            val value = Recommendation(d.target, d.name, d.bio, d.photoAssetId, d.avatarBundleKey, viewer[d.target] ?: Relationship(d.target), d.referenceDisplay)
            PageCandidate(d.target.key(), value, listOf(d.version, d.active, link.followedAt, order[d.target]))
        }
        return bounded(pages.page(input, "identity-relationships:$actor:${target.key()}:$direction", candidates, source.version))
    }

    /** 응답 보호 한도에 걸리면 후보를 잘라내는 대신 명시 오류를 반환한다. */
    private fun <T> bounded(value: T): T {
        if (mapper.writeValueAsBytes(value).size > 1048576) throw ApiFailure(HttpStatus.PAYLOAD_TOO_LARGE, "PAYLOAD_TOO_LARGE", "응답 범위를 줄여 다시 조회해 주세요.")
        return value
    }

    /** 실제 저자와 Publication 소속을 서로 다른 식별 기준으로 확인한다. */
    private fun ownsStory(target: Target, story: PublishedCardSource): Boolean = if (target.kind == "writer") story.authorId == target.id else story.publicationId == target.id

    /** 개인 계정과 Publication의 공개 원본을 같은 UUID에서도 분리한다. */
    private fun source(target: Target): IdentitySource {
        if (target.kind == "publication") {
            return source(catalog.publicationProfile(target.id) ?: identityUnavailable())
        }
        return source(profiles.read(setOf(target.id))[target.id] ?: identityUnavailable())
    }

    /** 현재 Publication의 공개 사진과 소개 원본을 대조한다. */
    private fun source(row: PublicationProfile): IdentitySource {
        val p = row.publication
        presentation.bundle(p.avatarBundleKey)
        return IdentitySource(StoryIdentity("publication", p.id, p.name, p.handle, null, p.avatarBundleKey, p.verified), row.bio, row.about, row.website, emptyList(), row.referenceDisplay, row.version)
    }

    /** 현재 작가의 공개 사진과 소개를 다른 계정 정보와 구분한다. */
    private fun source(p: PublicProfile): IdentitySource {
        val archive = p.metadata.path("reference")
        val avatar = if (p.photoAssetId == null) archive.path("avatarBundleKey").textValue() else null
        presentation.bundle(avatar)
        return IdentitySource(StoryIdentity("writer", p.id, p.name, p.metadata.path("handle").textValue(), p.photoAssetId, avatar, p.metadata.path("verified").asBoolean(false)), p.bio, p.metadata.path("about").map { it.textValue() }, p.metadata.path("website").textValue(), p.pronouns, reference(archive, false), p.version)
    }
}

/** 공개 신원이 없거나 현재 읽을 수 없을 때 내부 존재 여부를 공개하지 않는다. */
private fun identityUnavailable(): Nothing = throw ApiFailure(HttpStatus.NOT_FOUND, "RESOURCE_UNAVAILABLE", "공개 자료를 확인할 수 없어요.")
