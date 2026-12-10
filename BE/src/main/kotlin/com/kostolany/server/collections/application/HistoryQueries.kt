package com.kostolany.server.collections.application

import com.kostolany.server.account.application.AccountAccess
import com.kostolany.server.collections.infrastructure.VisitClaims
import com.kostolany.server.collections.infrastructure.VisitContexts
import com.kostolany.server.community.application.Relationships
import com.kostolany.server.content.application.PublishedContents
import com.kostolany.server.content.application.StoryReferences
import com.kostolany.server.library.application.Histories
import com.kostolany.server.library.application.HistoryRecord
import com.kostolany.server.library.application.ListMutations
import com.kostolany.server.reading.application.StoryCard
import com.kostolany.server.reading.application.StoryCards
import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.shared.application.PageCandidate
import com.kostolany.server.shared.application.PageInput
import com.kostolany.server.shared.application.VerifiedIdentity
import com.kostolany.server.shared.infrastructure.SnapshotPages
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Isolation
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.util.UUID

/** 본인 방문 시각과 현재 공개할 수 있는 카드를 분리한다. */
data class HistoryEntry(val storyId: UUID, val visitedAt: Instant, val boundaryVersion: Long, val story: StoryCard?, val availability: String, val viewed: Boolean = true)

/** 명시 대상은 미방문 글의 현재 삭제 경계도 반환한다. */
data class ViewedState(val storyId: UUID, val viewed: Boolean, val boundaryVersion: Long)

/** 서명 문맥 발급은 방문 확정이나 읽기 인정이 아니다. */
data class VisitContext(val token: String, val storyId: UUID, val observedAt: Instant, val clearGeneration: Long, val storyBoundaryVersion: Long)

/** 개인 이력 페이지와 전체 삭제 경계 및 명시 대상 상태를 구분한다. */
data class HistoryPage(val items: List<HistoryEntry>, val nextCursor: String?, val snapshot: String, val total: Long?, val showTotal: Boolean, val version: Long, val clearGeneration: Long, val visitContext: VisitContext?, val viewedStates: List<ViewedState>)

/** 카드와 이력 및 개인 접근을 같은 읽기 snapshot에서 투영한다. */
@Service
class HistoryQueries(private val accounts: AccountAccess, private val histories: Histories, private val references: StoryReferences, private val contents: PublishedContents, private val relationships: Relationships, private val cards: StoryCards, private val pages: SnapshotPages, private val contexts: VisitContexts, private val mutations: ListMutations) {
    /** 조회는 가상0을 보충 저장하지 않고 문맥 발급에만 현재 인증 세션을 사용한다. */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    fun read(identity: VerifiedIdentity, ids: List<UUID>?, contextStory: UUID?, input: PageInput): HistoryPage {
        val actor = accounts.require(identity.authSubject).id
        val state = histories.state(actor)
        val blocked = relationships.read(actor).blocked
        if (contextStory != null) accessible(actor, contextStory, false, blocked)
        val rows = histories.read(actor, ids)
        val entries = entries(actor, rows, blocked)
        val boundaries = histories.boundaries(actor, (ids.orEmpty() + listOfNotNull(contextStory)).toSet())
        val viewed = ids.orEmpty().map { id -> ViewedState(id, rows.any { it.storyId == id }, boundaries.getValue(id)) }
        val page = pages.page(input, "history:$actor:$ids:$contextStory:visitedAt-desc-storyId-asc", entries.map { PageCandidate(it.storyId.toString(), it, it) }, listOf(state, blocked.sorted(), viewed))
        val context = contextStory?.let { story ->
            val at = mutations.time()
            val boundary = boundaries.getValue(story)
            VisitContext(contexts.issue(VisitClaims(actor, identity.sessionId, story, at, state.clearGeneration, boundary)), story, at, state.clearGeneration, boundary)
        }
        return HistoryPage(page.items, page.nextCursor, page.snapshot, page.total, page.showTotal, state.version, state.clearGeneration, context, viewed)
    }

    /** 본문 접근에는 Block만 적용하며 Mute와 숨김은 본인 이력을 제거하지 않는다. */
    fun accessible(actor: UUID, story: UUID, lock: Boolean, blocked: Set<UUID>? = null) {
        val reference = references.find(story, lock)
        if (reference == null || reference.authorId in (blocked ?: relationships.read(actor).blocked)) throw ApiFailure(HttpStatus.NOT_FOUND, "RESOURCE_UNAVAILABLE", "글을 이용할 수 없습니다.")
    }

    /** 현재 접근할 수 없는 글은 개인 ID와 시각만 남기며 제목 snapshot을 만들지 않는다. */
    fun entries(actor: UUID, rows: List<HistoryRecord>, blocked: Set<UUID>? = null): List<HistoryEntry> {
        if (rows.isEmpty()) return emptyList()
        val currentBlocked = blocked ?: relationships.read(actor).blocked
        val sources = contents.cards(rows.map { it.storyId }.toSet()).values.filter { it.authorId !in currentBlocked }
        val projected = cards.read(sources, actor, currentBlocked)
        return rows.map { row -> HistoryEntry(row.storyId, row.visitedAt, row.boundaryVersion, projected[row.storyId], if (row.storyId in projected) "available" else "unavailable") }
    }
}
