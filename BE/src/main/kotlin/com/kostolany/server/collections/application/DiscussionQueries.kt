package com.kostolany.server.collections.application
import com.fasterxml.jackson.databind.ObjectMapper
import com.kostolany.server.account.application.AccountAccess
import com.kostolany.server.account.application.PublicProfiles
import com.kostolany.server.catalog.application.ReadingCatalog
import com.kostolany.server.catalog.application.Target
import com.kostolany.server.community.application.DiscussionRecord
import com.kostolany.server.community.application.Discussions
import com.kostolany.server.community.application.Relationships
import com.kostolany.server.community.application.ResponsePayload
import com.kostolany.server.community.application.ResponseReaction
import com.kostolany.server.community.application.ResponseTree
import com.kostolany.server.content.application.StoryReferences
import com.kostolany.server.reading.application.ReadingPresentation
import com.kostolany.server.reading.application.StoryIdentity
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

/** 토론 상태와 응답 집계 및 현재 권한을 같은 snapshot에서 반환한다. */
data class DiscussionView(val id: UUID?, val target: Target, val owner: StoryIdentity, val state: String, val version: Long, val responsesVersion: Long, val rootCount: Long, val referenceMissingRootCount: Long, val canWrite: Boolean, val canManage: Boolean)

/** 현재 응답과 고정 인용 및 실제 반응을 보관 표시와 분리해서 반환한다. */
data class ResponseView(val id: UUID, val discussionId: UUID, val parentId: UUID?, val author: StoryIdentity, val body: String?, val quote: HighlightPassage?, val deleted: Boolean, val hidden: Boolean, val createdAt: Instant, val editedAt: Instant?, val dateLabel: String?, val relevance: Int, val excerptOnly: Boolean, val referenceClaps: Long?, val version: Long, val reaction: ResponseReaction, val childCount: Long, val canReply: Boolean, val canEdit: Boolean, val canDelete: Boolean)

/** 루트 페이지와 토론 상태는 동일한 조회 거래에서 조립한다. */
data class ResponsesPage(val items: List<ResponseView>, val nextCursor: String?, val snapshot: String, val total: Long?, val showTotal: Boolean, val discussion: DiscussionView)

/** 직접 이동은 현재 응답과 전체 조상 경로를 반환하며 알림 상태를 변경하지 않는다. */
data class ResponseContextView(val response: ResponseView, val target: Target, val ancestorIds: List<UUID>)

/** 조회자가 보는 차단과 토론 소유권 및 현재 대상 원본을 분리해 유지한다. */
private data class DiscussionReadContext(val actor: UUID?, val blocked: Set<UUID>, val row: DiscussionRecord?, val view: DiscussionView, val source: Any)

/** 대상과 공개 신원은 소유 모듈의 계약으로 읽어 community와 reading의 순환을 피한다. */
@Service
class DiscussionQueries(private val accounts: AccountAccess, private val references: StoryReferences, private val lists: ListQueries, private val relationships: Relationships, private val discussions: Discussions, private val profiles: PublicProfiles, private val catalog: ReadingCatalog, private val presentation: ReadingPresentation, private val pages: SnapshotPages, private val mapper: ObjectMapper) {
    /** 명시 숨김 원본은 현재 소유자에게만 같은 snapshot의 관리 페이지로 반환한다. */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    fun hidden(subject: UUID, target: Target, input: PageInput): PageResult<ResponseView> {
        val context = context(subject, target)
        if (!context.view.canManage) throw ApiFailure(HttpStatus.FORBIDDEN, "ACTION_NOT_ALLOWED", "현재 이 작업을 할 수 없어요.")
        val tree = discussions.tree(context.row, context.blocked)
        return page(context, tree, null, "recent", input, "hidden", discussions.hiddenIds(context.row))
    }

    /** 숨김 관리 결과는 현재 소유자에게만 제공하며 차단이나 숨긴 조상으로 해제를 막지 않는다. */
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.MANDATORY)
    fun visibilityResult(actor: UUID, target: Target, id: UUID, available: Boolean): ListCurrent {
        if (!available) return MissingListResult(id, "unavailable")
        val context = targetContext(actor, target)
        if (!context.view.canManage) return MissingListResult(id, "unavailable")
        val payload = discussions.payloads(setOf(id)).getValue(id)
        if (payload.response.deleted) return MissingListResult(id, if (payload.response.authorId == actor) "deleted" else "unavailable")
        val tree = discussions.tree(context.row, context.blocked)
        return AvailableListResult(bounded(project(context, tree, payload, identities(setOf(payload.response.authorId)), discussions.reactions(setOf(id), actor), managed = true)))
    }

    /** 관리 성공의 현재 상태는 원본 소유권을 다시 확인하며 숨긴 토론도 소유자에게 반환한다. */
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.MANDATORY)
    fun stateResult(actor: UUID, target: Target, id: UUID, available: Boolean): ListCurrent {
        if (!available) return MissingListResult(id, "unavailable")
        val view = targetContext(actor, target).view
        check(view.id == id)
        return if (view.canManage) AvailableListResult(view) else MissingListResult(id, "unavailable")
    }

    /** 반응 성공 확인은 다시 쓰지 않고 현재 일반 표시 경계 아래 개인 상태만 공개한다. */
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.MANDATORY)
    fun reactionResult(actor: UUID, target: Target, id: UUID, available: Boolean): ListCurrent {
        if (!available) return MissingListResult(id, "unavailable")
        val context = targetContext(actor, target)
        val tree = discussions.tree(context.row, if (context.view.canManage) context.blocked else emptySet())
        val node = tree.byId[id]
        if (node == null || node.deleted || node.authorId in context.blocked) return MissingListResult(id, "unavailable")
        return AvailableListResult(discussions.reactions(setOf(id), actor)[id] ?: ResponseReaction(false, 0, 0))
    }

    /** 명령은 현재 소유권을 같은 거래에서 읽고 Publication 표시를 관리권으로 확대하지 않는다. */
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.MANDATORY)
    fun commandView(actor: UUID, target: Target): DiscussionView = targetContext(actor, target).view

    /** 성공 확인은 현재 공개 경계를 지키되 본인의 삭제 자리는 일반 목록의 표시 여부와 구분한다. */
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.MANDATORY)
    fun commandResult(actor: UUID, target: Target, id: UUID, available: Boolean): ListCurrent {
        if (!available) return MissingListResult(id, "unavailable")
        val context = targetContext(actor, target)
        val payload = checkNotNull(discussions.payloads(setOf(id))[id])
        val row = payload.response
        check(row.discussionId == context.row?.id && row.authorId == actor)
        val tree = discussions.tree(context.row, if (context.view.canManage) context.blocked else emptySet())
        if (id !in tree.byId) return MissingListResult(id, if (row.deleted) "deleted" else "unavailable")
        return AvailableListResult(bounded(project(context, tree, payload, identities(setOf(actor)), discussions.reactions(setOf(id), actor))))
    }

    /** 현재 루트 페이지와 무관하게 표시 가능한 응답 및 root부터 부모까지의 전체 맥락을 읽는다. */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    fun detail(subject: UUID?, id: UUID): ResponseContextView {
        val (context, tree) = responseContext(subject, id)
        if (!tree.displayed(tree.byId.getValue(id))) listUnavailable()
        val payload = discussions.payloads(setOf(id)).getValue(id)
        val response = project(context, tree, payload, identities(setOf(payload.response.authorId)), discussions.reactions(setOf(id), context.actor))
        return bounded(ResponseContextView(response, context.view.target, tree.ancestors(id)), context = true)
    }

    /** 삭제 부모의 기존 직접 자식은 읽되 숨긴 조상과 소유자 차단 하위는 거절한다. */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    fun replies(subject: UUID?, id: UUID, input: PageInput): PageResult<ResponseView> {
        val (context, tree) = responseContext(subject, id)
        return page(context, tree, id, "recent", input, "replies")
    }

    /** 신원 초기화를 먼저 확인하고 원본 토론에서 대상과 조상 표시 경계를 함께 도출한다. */
    private fun responseContext(subject: UUID?, id: UUID): Pair<DiscussionReadContext, ResponseTree> {
        val actor = subject?.let { accounts.require(it).id }
        val target = discussions.target(id) ?: listUnavailable()
        val context = targetContext(actor, target)
        val tree = discussions.tree(context.row, if (context.view.canManage) context.blocked else emptySet())
        if (id !in tree.byId) listUnavailable()
        return context to tree
    }

    /** 루트 정렬과 미리보기 한도를 적용하고 현재 표시 원본을 서명 페이지에 결속한다. */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    fun roots(subject: UUID?, target: Target, sort: String, preview: Boolean, input: PageInput): ResponsesPage {
        val context = context(subject, target)
        val tree = discussions.tree(context.row, if (context.view.canManage) context.blocked else emptySet())
        val page = page(context, tree, null, sort, input.copy(limit = if (preview) minOf(input.limit, 3) else input.limit), "roots:$preview:requestedLimit=${input.limit}")
        return bounded(ResponsesPage(page.items, page.nextCursor, page.snapshot, page.total, page.showTotal, context.view))
    }

    /** 현재 대상 접근을 먼저 확인하며 무행과 조회 장애를 서로 구분한다. */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    fun read(subject: UUID?, target: Target): DiscussionView = context(subject, target).view

    /** 모든 조회가 같은 현재 대상 접근과 공개 소유자 판정을 재사용한다. */
    private fun context(subject: UUID?, target: Target): DiscussionReadContext {
        val actor = subject?.let { accounts.require(it).id }
        return targetContext(actor, target)
    }

    /** 확인한 AppUser와 현재 대상을 기준으로 동일 거래의 상태와 권한을 조립한다. */
    private fun targetContext(actor: UUID?, target: Target): DiscussionReadContext {
        val blocked = relationships.read(actor).blocked
        val (owner, source) = owner(actor, target, blocked)
        val row = discussions.find(target)
        val state = row?.state ?: "open"
        val manages = actor != null && owner.kind == "writer" && actor == owner.id
        val view = DiscussionView(row?.id, target, owner, state, row?.version ?: 0, row?.responsesVersion ?: 0, discussions.roots(row, if (manages) blocked else emptySet()), if (state == "hidden") 0 else row?.missingRoots ?: 0, actor != null && state == "open", manages)
        return DiscussionReadContext(actor, blocked, row, view, source)
    }

    /** 후보 digest와 공개 표시를 한 번에 읽고 선택한 페이지의 원문만 추가 조회한다. */
    private fun page(context: DiscussionReadContext, tree: ResponseTree, parent: UUID?, sort: String, input: PageInput, mode: String, managedIds: Set<UUID>? = null): PageResult<ResponseView> {
        check(managedIds == null || context.view.canManage)
        val ids = managedIds ?: tree.candidates(parent).map { it.id }.toSet()
        val rows = discussions.candidates(ids)
        check(rows.size == ids.size)
        val authors = identities(rows.map { it.authorId }.toSet())
        val reactions = discussions.reactions(rows.map { it.id }.toSet(), context.actor)
        val ordering = if (sort == "relevant") compareByDescending<com.kostolany.server.community.application.ResponseCandidate> { it.authorId == context.actor }.thenByDescending { it.relevance }.thenByDescending { it.createdAt }.thenBy { it.id.toString() } else compareByDescending<com.kostolany.server.community.application.ResponseCandidate> { it.createdAt }.thenBy { it.id.toString() }
        val candidates = rows.sortedWith(ordering).map { r -> PageCandidate(r.id.toString(), r.id, listOf(r.digest, authors.getValue(r.authorId), reactions[r.id], tree.childCount(r.id))) }
        val page = pages.page(input, "responses:${context.actor}:${context.view.target}:$parent:$sort:$mode", candidates, listOf(context.view, context.source, context.blocked.sortedBy { it.toString() }, tree.nodes))
        val payloads = discussions.payloads(page.items.toSet())
        return bounded(PageResult(page.items.map { id -> project(context, tree, payloads.getValue(id), authors, reactions, managed = managedIds != null) }, page.nextCursor, page.snapshot, page.total, page.showTotal))
    }

    /** 삭제 자리에는 작성자만 남기고 본문과 구절 및 실제 반응 효력을 제거한다. */
    private fun project(context: DiscussionReadContext, tree: ResponseTree, payload: ResponsePayload, authors: Map<UUID, StoryIdentity>, reactions: Map<UUID, ResponseReaction>, managed: Boolean = false): ResponseView {
        val r = payload.response
        check(r.discussionId == context.row?.id && (r.id in tree.byId || managed && context.view.canManage))
        val quote = if (r.deleted) {
            null
        } else {
            payload.quote?.let { q ->
                check(context.view.target.kind == "story" && q.storyId == context.view.target.id)
                check(q.end.toLong() - q.start == q.text.length.toLong())
                HighlightPassage(q.storyId, "cv1:${q.revisionId}:${q.representation}", q.start.toLong(), q.end.toLong(), q.text)
            }
        }
        val reaction = reactions[r.id] ?: ResponseReaction(false, 0, 0)
        val own = context.actor != null && context.actor == r.authorId
        val writable = context.view.canWrite && !r.deleted && !r.hidden && r.id in tree.byId
        return ResponseView(r.id, r.discussionId, r.parentId, authors.getValue(r.authorId), if (r.deleted) null else r.body, quote, r.deleted, r.hidden, r.createdAt, r.editedAt, r.reference.path("dateLabel").takeIf { it.isTextual }?.textValue(), r.relevance, r.reference.path("excerptOnly").asBoolean(false), if (r.deleted) null else r.reference.path("baselineClaps").takeIf { it.isIntegralNumber }?.longValue(), r.version, if (r.deleted) reaction.copy(active = false, total = 0) else reaction, tree.childCount(r.id), writable && r.authorId !in context.blocked, writable && own, own && !r.deleted && !r.hidden)
    }

    /** 응답 한도를 넘으면 원문이나 조상을 잘라 정상 성공으로 바꾸지 않는다. */
    private fun <T> bounded(value: T, context: Boolean = false): T {
        if (mapper.writeValueAsBytes(value).size > 1048576) throw ApiFailure(HttpStatus.PAYLOAD_TOO_LARGE, if (context) "CONTEXT_TOO_LARGE" else "PAYLOAD_TOO_LARGE", "응답 범위를 줄여 다시 조회해 주세요.")
        return value
    }

    /** 개인 차단만 직접 접근에 적용하고 목록 저장 또는 Publication 표시를 관리권으로 바꾸지 않는다. */
    private fun owner(actor: UUID?, target: Target, blocked: Set<UUID>): Pair<StoryIdentity, Any> {
        val writer: UUID?
        val publication: UUID?
        val source: Any
        if (target.kind == "story") {
            val story = references.find(target.id) ?: listUnavailable()
            if (story.authorId in blocked) listUnavailable()
            writer = story.authorId
            publication = null
            source = story
        } else {
            val list = lists.accessible(actor, target.id)
            writer = list.ownerUser
            publication = list.ownerPublication
            source = list
        }
        if (writer != null) return identities(setOf(writer)).getValue(writer) to source
        val p = checkNotNull(catalog.publications(setOf(checkNotNull(publication)))[publication])
        presentation.bundle(p.avatarBundleKey)
        return StoryIdentity("publication", p.id, p.name, p.handle, null, p.avatarBundleKey, p.verified) to source
    }

    /** 현재 공개 프로필은 일괄 조회하며 과거 응답 본문에 저장된 표시와 섞지 않는다. */
    private fun identities(ids: Set<UUID>): Map<UUID, StoryIdentity> = profiles.read(ids).mapValues { (_, p) ->
        val bundle = if (p.photoAssetId == null) p.metadata.path("reference").path("avatarBundleKey").takeIf { it.isTextual }?.textValue() else null
        presentation.bundle(bundle)
        StoryIdentity("writer", p.id, p.name, p.metadata.path("handle").takeIf { it.isTextual }?.textValue(), p.photoAssetId, bundle, p.metadata.path("verified").asBoolean(false))
    }
}
