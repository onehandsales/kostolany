package com.kostolany.server.collections.application

import com.fasterxml.jackson.databind.ObjectMapper
import com.kostolany.server.account.application.AccountAccess
import com.kostolany.server.community.application.Relationships
import com.kostolany.server.content.application.StoryReferences
import com.kostolany.server.library.application.HighlightRecord
import com.kostolany.server.library.application.Highlights
import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.shared.application.PageCandidate
import com.kostolany.server.shared.application.PageInput
import com.kostolany.server.shared.infrastructure.SnapshotPages
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Isolation
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.util.UUID

/** 구절은 서버 본문 표현의 UTF-16 좌표와 정규화하지 않은 문자열을 묶는다. */
data class HighlightPassage(val storyId: UUID, val contentVersion: String, val start: Long, val end: Long, val text: String)

/** 개인 저장 snapshot과 원문을 지금 열 수 있는 권한을 따로 반환한다. */
data class HighlightView(val id: UUID, val passage: HighlightPassage, val title: String, val authorName: String, val createdAt: Instant, val version: Long, val canOpen: Boolean)

/** 부분 페이지와 전체 강조 집합 버전을 구분한다. */
data class HighlightsPage(val items: List<HighlightView>, val nextCursor: String?, val snapshot: String, val total: Long?, val showTotal: Boolean, val version: Long)

/** 개인 구절 조회는 원문을 숨기는 대신 현재 열기 가능 여부를 같은 snapshot에서 계산한다. */
@Service
class HighlightQueries(private val accounts: AccountAccess, private val highlights: Highlights, private val references: StoryReferences, private val relationships: Relationships, private val pages: SnapshotPages, private val mapper: ObjectMapper) {
    /** 현재 원문 접근과 집합 버전 및 필터를 페이지 서명에 결속하고 업무 쓰기를 하지 않는다. */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    fun read(subject: UUID, story: UUID?, contentVersion: String?, input: PageInput): HighlightsPage {
        val actor = accounts.require(subject).id
        val version = highlights.version(actor)
        val rows = highlights.read(actor, story, contentVersion)
        val open = open(actor, rows)
        val page = pages.page(input, "highlights:$actor:$story:$contentVersion:createdAt-desc-id-asc", rows.map { PageCandidate(it.id.toString(), view(it, it.storyId in open), it) }, version)
        val result = HighlightsPage(page.items, page.nextCursor, page.snapshot, page.total, page.showTotal, version)
        if (mapper.writeValueAsBytes(result).size > 1048576) throw ApiFailure(HttpStatus.PAYLOAD_TOO_LARGE, "PAYLOAD_TOO_LARGE", "응답 범위를 줄여 다시 조회해 주세요.")
        return result
    }

    /** 현재 글을 여는 권한은 옛 구절 위치의 재현 성공이나 추천 노출을 뜻하지 않는다. */
    fun open(actor: UUID, rows: List<HighlightRecord>): Set<UUID> {
        val blocked = relationships.read(actor).blocked
        return references.read(rows.map { it.storyId }.toSet()).values.filter { it.authorId !in blocked }.map { it.id }.toSet()
    }

    /** 제목과 작가명 변경은 이미 저장한 개인 구절의 표시 원문을 덮어쓰지 않는다. */
    fun view(row: HighlightRecord, canOpen: Boolean): HighlightView = HighlightView(row.id, HighlightPassage(row.storyId, "cv1:${row.revisionId}:${row.representation}", row.start.toLong(), row.end.toLong(), row.quote), row.title, row.authorName, row.createdAt, row.version, canOpen)
}
