package com.kostolany.server.community.application

import com.kostolany.server.catalog.application.Target
import com.kostolany.server.community.infrastructure.DiscussionRepository
import com.kostolany.server.community.infrastructure.ResponseRepository
import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.shared.api.RetryHint
import org.springframework.dao.DataAccessException
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

/** 토론 상태와 응답 조회 버전은 서로 다른 원본으로 전달한다. */
data class DiscussionRecord(val id: UUID, val target: Target, val state: String, val version: Long, val responsesVersion: Long, val missingRoots: Long)

/** 토론 원본은 community가 소유하고 현재 대상 접근은 상위 조율자가 결정한다. */
@Service
@Transactional(propagation = Propagation.MANDATORY)
class Discussions(private val repository: DiscussionRepository, private val responses: ResponseRepository) {
    /** 관리자는 토론 상태와 별도로 명시 숨김 후보를 조회한다. */
    fun hiddenIds(row: DiscussionRecord?): Set<UUID> = row?.let { responses.hiddenIds(it.id) }.orEmpty()

    /** 직접 이동에 필요한 상위 대상만 원본 관계에서 읽는다. */
    fun target(id: UUID): Target? = responses.target(id)

    /** 방문할 응답의 현재 글 소속과 표시 가능한 조상 경로를 본문 없이 확인한다. */
    fun visibleStoryResponses(ids: Set<UUID>, stories: Set<UUID>, viewerOwnedStories: Set<UUID>, blocked: Set<UUID>): Map<UUID, UUID> = responses.visibleStoryResponses(ids, stories, viewerOwnedStories, blocked)

    /** 전체 숨김은 비공개 관리 조회로 우회하지 않고 빈 표시 집합으로 유지한다. */
    fun tree(row: DiscussionRecord?, blocked: Set<UUID>): ResponseTree = ResponseTree(if (row == null || row.state == "hidden") emptyList() else responses.nodes(row.id, blocked))

    /** 현재 페이지 후보는 본문을 반환하지 않는 digest 투영을 사용한다. */
    fun candidates(ids: Set<UUID>): List<ResponseCandidate> = responses.candidates(ids)

    /** 선택된 응답 원문만 동일 거래 안에서 배치 조회한다. */
    fun payloads(ids: Set<UUID>): Map<UUID, ResponsePayload> = responses.payloads(ids)

    /** 반응 조회 실패를 영으로 대체하지 않고 집계 오류로 명시한다. */
    fun reactions(ids: Set<UUID>, actor: UUID?): Map<UUID, ResponseReaction> = try {
        responses.reactions(ids, actor).also { rows -> check(rows.values.all { it.total in 0..9007199254740991 }) }
    } catch (_: DataAccessException) {
        throw ApiFailure(HttpStatus.SERVICE_UNAVAILABLE, "COUNT_UNAVAILABLE", "응답 반응을 확인할 수 없어요.", RetryHint.LATER)
    }

    /** 없는 토론은 저장하지 않고 호출자가 가상 열린 상태로 투영한다. */
    fun find(target: Target, lock: Boolean = false): DiscussionRecord? = repository.find(target, lock)

    /** 실제 루트만 세며 소유자가 보는 차단을 다른 독자에게 전파하지 않는다. */
    fun roots(row: DiscussionRecord?, blocked: Set<UUID>): Long {
        if (row == null || row.state == "hidden") return 0
        return try {
            repository.roots(row.id, blocked).also { check(it in 0..9007199254740991) }
        } catch (_: DataAccessException) {
            throw ApiFailure(HttpStatus.SERVICE_UNAVAILABLE, "COUNT_UNAVAILABLE", "응답 수를 확인할 수 없어요.", RetryHint.LATER)
        }
    }
}
