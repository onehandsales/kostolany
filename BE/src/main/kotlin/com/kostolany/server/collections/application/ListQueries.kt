package com.kostolany.server.collections.application
import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import com.kostolany.server.account.application.AccountAccess
import com.kostolany.server.account.application.PublicProfiles
import com.kostolany.server.catalog.application.ReadingCatalog
import com.kostolany.server.community.application.Relationships
import com.kostolany.server.content.application.PublishedCardSource
import com.kostolany.server.content.application.PublishedContents
import com.kostolany.server.library.application.ItemRecord
import com.kostolany.server.library.application.ListMembership
import com.kostolany.server.library.application.ListRecord
import com.kostolany.server.library.application.Lists
import com.kostolany.server.library.application.MembershipSummary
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
/** 목록의 버전 단위와 개인 저장 상태를 원본 의미 그대로 반환한다. */
data class ListView(val id: UUID, val owner: StoryIdentity, val kind: String, val name: String, val description: String, val visibility: String, val version: Long, val metadataVersion: Long, val compositionVersion: Long, val publicEpoch: Long, val itemCount: Int, val updatedAt: Instant, val canManage: Boolean, val saved: Boolean, val savedVersion: Long, val saveCount: Long, val referenceDisplay: JsonNode?)

/** 소유자의 미가용 글도 개인 메모와 incarnation을 보존한다. */
data class ListItemView(val storyId: UUID, val incarnation: UUID, val position: Int, val note: String?, val version: Long, val story: StoryCard?, val availability: String)

/** 목록 페이지의 소속은 해당 페이지에만 한정하고 전체 저장 union과 구분한다. */
data class ListsPage(val items: List<ListView>, val nextCursor: String?, val snapshot: String, val total: Long?, val showTotal: Boolean, val memberships: List<ListMembership>)

/** 카드와 식별자 투영 모두 같은 구성 버전과 전체 목록 버전을 전달한다. */
data class ItemsPage(val items: List<Any>, val nextCursor: String?, val snapshot: String, val total: Long?, val showTotal: Boolean, val compositionVersion: Long, val version: Long)

/** 개인 소속 조회는 입력 배열의 순서를 보존한다. */
data class MembershipsView(val items: List<MembershipSummary>)

/** 목록 조회는 모듈 공개 계약만 조율하고 추천 제외와 직접 읽기 접근을 구분한다. */
@Service
class ListQueries(private val accounts: AccountAccess, private val lists: Lists, private val profiles: PublicProfiles, private val catalog: ReadingCatalog, private val relationships: Relationships, private val contents: PublishedContents, private val cards: StoryCards, private val presentation: ReadingPresentation, private val pages: SnapshotPages, private val mapper: ObjectMapper) {
    /** 개인 차단과 공개 수명을 같은 snapshot에서 적용하고 저장 순서와 현재 표시를 커서에 묶는다. */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    fun saved(subject: UUID, input: PageInput): PageResult<ListView> {
        val actor = accounts.require(subject).id
        val relations = relationships.read(actor)
        val candidates = lists.savedCandidates(actor).filter { it.list.ownerUser !in relations.blocked }
        val rows = candidates.map { it.list }
        val references = lists.itemReferences(rows.map { it.id }.toSet())
        val values = project(rows, references, actor, "public")
        return bounded(pages.page(input, "saved-lists:$actor:savedAt-asc-listId-asc", candidates.map { PageCandidate(it.list.id.toString(), values.getValue(it.list.id), it) }, listOf(relations.evidence, references)))
    }

    /** 소유 목록의 전체 후보를 같은 snapshot에서 정렬하고 페이지별 소속을 결합한다. */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    fun owned(subject: UUID, story: UUID?, input: PageInput): ListsPage {
        val actor = accounts.require(subject).id
        val rows = lists.owned(actor)
        val items = lists.items(rows.map { it.id }.toSet())
        val values = project(rows, items, actor, "library")
        val page = pages.page(input, "lists:$actor:$story", rows.map { PageCandidate(it.id.toString(), values.getValue(it.id), it) }, items)
        val matching = items.filter { it.storyId == story }.associateBy { it.listId }
        return bounded(ListsPage(page.items, page.nextCursor, page.snapshot, page.total, page.showTotal, if (story == null) emptyList() else page.items.map { l -> ListMembership(l.id, l.compositionVersion, matching[l.id]?.incarnation, matching[l.id]?.version ?: 0) }))
    }

    /** 단건의 현재 접근을 먼저 확인하며 기본 view는 소유권으로 결정한다. */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    fun detail(subject: UUID?, id: UUID, requestedView: String?): ListView {
        val actor = subject?.let { accounts.require(it).id }
        val row = accessible(actor, id)
        val view = view(row, actor, requestedView)
        return bounded(project(listOf(row), lists.items(setOf(id)), actor, view).getValue(id))
    }

    /** 전체 식별자 투영은 소유자에게만 제공하고 공개 카드는 현재 원문 접근으로 걸러낸다. */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    fun items(subject: UUID?, id: UUID, requestedView: String?, projection: String, input: PageInput): ItemsPage {
        val actor = subject?.let { accounts.require(it).id }
        val row = accessible(actor, id)
        val view = view(row, actor, requestedView)
        if (projection == "ids" && !owns(row, actor)) listForbidden()
        val items = lists.items(setOf(id))
        val relations = relationships.read(actor)
        val visible = (if (projection == "ids") emptyMap() else contents.cards(items.map { it.storyId }.toSet())).filterValues {
            if (view == "library") it.authorId !in relations.blocked else publicListStoryVisible(it, actor, relations.blocked)
        }
        val rendered = if (projection == "cards") cards.read(visible.values.toList(), actor, relations.blocked) else emptyMap()
        val candidates = items.mapNotNull { item ->
            if (projection == "ids") {
                PageCandidate<Any>(item.storyId.toString(), item.storyId, item)
            } else if (view == "library" || item.storyId in visible) {
                PageCandidate<Any>(item.storyId.toString(), itemView(item, rendered[item.storyId]), item)
            } else {
                null
            }
        }
        val page = pages.page(input, "list-items:$actor:$id:$view:$projection", candidates, listOf(row, relations.evidence, visible))
        return bounded(ItemsPage(page.items, page.nextCursor, page.snapshot, page.total, page.showTotal, row.compositionVersion, row.version))
    }

    /** 본문 미가용 여부와 무관하게 본인의 소속만 조회하고 업무 행을 생성하지 않는다. */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    fun memberships(subject: UUID, stories: List<UUID>): MembershipsView = bounded(MembershipsView(lists.memberships(accounts.require(subject).id, stories)))

    /** 응답 보호 한도를 넘으면 항목이나 메모를 잘라내지 않고 전체 조회를 거절한다. */
    private fun <T> bounded(value: T): T {
        if (mapper.writeValueAsBytes(value).size > 1048576) throw ApiFailure(HttpStatus.PAYLOAD_TOO_LARGE, "PAYLOAD_TOO_LARGE", "응답 범위를 줄여 다시 조회해 주세요.")
        return value
    }

    /** 현재 목록 접근은 과거 cursor나 canManage 값으로 대체하지 않는다. */
    fun accessible(actor: UUID?, id: UUID): ListRecord = available(actor, id) ?: listUnavailable()

    /** 명령 replay는 현재 접근 철회만 미가용으로 투영하고 조회 실패는 그대로 전파한다. */
    fun available(actor: UUID?, id: UUID, lock: Boolean = false): ListRecord? {
        val row = lists.find(id, lock) ?: return null
        if (row.deletedAt != null || (row.visibility != "public" && !owns(row, actor)) || row.ownerUser in relationships.read(actor).blocked) return null
        return row
    }

    /** 명령 결과에도 현재 소유 원본의 공개 표시를 사용한다. */
    fun project(rows: List<ListRecord>, items: List<ItemRecord>, actor: UUID?, view: String): Map<UUID, ListView> = project(rows, items.groupBy({ it.listId }, { it.storyId }), actor, view)

    /** 목록 집계 투영은 최소 항목 참조를 사용하며 저장 목록에도 기존 공개 표시 계약을 적용한다. */
    fun project(rows: List<ListRecord>, items: Map<UUID, List<UUID>>, actor: UUID?, view: String, blocked: Set<UUID> = relationships.read(actor).blocked): Map<UUID, ListView> {
        val authors = profiles.read(rows.mapNotNull { it.ownerUser }.toSet())
        val publications = catalog.publications(rows.mapNotNull { it.ownerPublication }.toSet())
        val states = lists.saved(rows.map { it.id }.toSet(), actor)
        val sources = if (view == "public") contents.cards(items.values.flatten().toSet()) else emptyMap()
        return rows.associate { row ->
            val owner = row.ownerUser?.let { id ->
                val p = checkNotNull(authors[id])
                val bundle = if (p.photoAssetId == null) p.metadata.path("reference").path("avatarBundleKey").takeIf { it.isTextual }?.textValue() else null
                presentation.bundle(bundle)
                StoryIdentity("writer", id, p.name, p.metadata.path("handle").takeIf { it.isTextual }?.textValue(), p.photoAssetId, bundle, p.metadata.path("verified").asBoolean(false))
            } ?: checkNotNull(publications[row.ownerPublication]).let { p ->
                presentation.bundle(p.avatarBundleKey)
                StoryIdentity("publication", p.id, p.name, p.handle, null, p.avatarBundleKey, p.verified)
            }
            val count = items[row.id].orEmpty().count { id -> view == "library" || sources[id]?.let { publicListStoryVisible(it, actor, blocked) } == true }
            val state = states.getValue(row.id)
            if (state.count !in 0..9007199254740991) throw ApiFailure(HttpStatus.SERVICE_UNAVAILABLE, "COUNT_UNAVAILABLE", "집계를 확인할 수 없어요.", RetryHint.LATER)
            row.id to ListView(row.id, owner, row.kind, checkNotNull(row.name), checkNotNull(row.description), row.visibility, row.version, row.metadataVersion, row.compositionVersion, row.publicEpoch, count, row.updatedAt, owns(row, actor), state.saved, state.version, state.count, row.reference.takeUnless { it.isEmpty })
        }
    }

    /** 현재 항목의 원문 접근을 재확인하고 미가용이면 자기 메모만 유지한다. */
    fun currentItem(actor: UUID, item: ItemRecord): ListItemView {
        val blocked = relationships.read(actor).blocked
        val source = contents.cards(setOf(item.storyId)).values.filter { it.authorId !in blocked }
        return itemView(item, cards.read(source, actor, blocked)[item.storyId])
    }

    /** Publication의 null 사용자 소유자와 guest의 null 신원은 소유권 일치가 아니다. */
    private fun owns(row: ListRecord, actor: UUID?): Boolean = actor != null && row.ownerUser == actor

    /** 소유자의 기본 view와 명시한 공개 view를 구별한다. */
    private fun view(row: ListRecord, actor: UUID?, requested: String?): String {
        val value = requested ?: if (owns(row, actor)) "library" else "public"
        if (value == "library" && !owns(row, actor)) listForbidden()
        return value
    }

    /** 표시 가능한 원문이 없더라도 소유 항목의 실제 incarnation을 버리지 않는다. */
    private fun itemView(item: ItemRecord, story: StoryCard?): ListItemView = ListItemView(item.storyId, item.incarnation, item.position, item.note, item.version, story, if (story == null) "unavailable" else "available")
}

/** 공개 목록과 큐레이션에서 글의 현재 차단 및 Unlisted 저자 예외를 동일하게 적용한다. */
fun publicListStoryVisible(story: PublishedCardSource, actor: UUID?, blocked: Set<UUID>): Boolean = story.authorId !in blocked && (story.visibility == "public" || story.authorId == actor)

/** 타인의 비공개 또는 삭제 목록의 상세 존재를 숨긴다. */
fun listUnavailable(): Nothing = throw ApiFailure(HttpStatus.NOT_FOUND, "RESOURCE_UNAVAILABLE", "목록을 사용할 수 없어요.")

/** 공개 조회 권한을 개인 관리 투영 권한으로 확대하지 않는다. */
fun listForbidden(): Nothing = throw ApiFailure(HttpStatus.FORBIDDEN, "FORBIDDEN", "이 작업을 사용할 수 없어요.")
