package com.kostolany.server.library.application

import com.kostolany.server.library.infrastructure.HistoryRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.util.UUID

/** 이력 집합 버전과 전체 삭제 세대는 강조 집합과 독립된 원본이다. */
data class HistoryState(val version: Long = 0, val clearGeneration: Long = 0)

/** 활성 방문에는 서버 관측 시각과 확정한 글별 경계만 보관한다. */
data class HistoryRecord(val storyId: UUID, val visitedAt: Instant, val boundaryVersion: Long)

/** 이력과 삭제 경계의 공개 계약은 호출자의 동일 거래에 참여한다. */
@Service
@Transactional(propagation = Propagation.MANDATORY)
class Histories(private val repository: HistoryRepository) {
    /** 전체 삭제는 활성 방문만 제거하고 글별 경계를 보존한다. */
    fun clear(actor: UUID) = repository.clear(actor)

    /** 원문 접근과 무관하게 본인의 활성 방문만 삭제한다. */
    fun delete(actor: UUID, story: UUID) = repository.delete(actor, story)

    /** 현재 actor와 Story 잠금 아래 새 경계를 원본 CAS로 확정한다. */
    fun boundary(actor: UUID, story: UUID, expected: Long, operation: UUID) = repository.boundary(actor, story, expected, operation)

    /** 서명된 관측 시각과 경계를 활성 방문 원본에 함께 기록한다. */
    fun visit(actor: UUID, story: UUID, operation: UUID, at: Instant, generation: Long, boundary: Long) = repository.visit(actor, story, operation, at, generation, boundary)

    /** 이력 집합과 필요 세대를 증가시키되 강조 집합은 건드리지 않는다. */
    fun advance(actor: UUID, expected: HistoryState, generation: Long = expected.clearGeneration) = repository.advance(actor, expected, generation)

    /** 무행 집합은 쓰기 없이 가상0으로 반환한다. */
    fun state(actor: UUID): HistoryState = repository.state(actor)

    /** 무행 글의 경계는 가상0이며 실패를 무행으로 바꾸지 않는다. */
    fun boundaries(actor: UUID, stories: Set<UUID>): Map<UUID, Long> = repository.boundaries(actor, stories)

    /** 본인의 활성 방문만 서버 관측 시각과 글 ID 순으로 읽는다. */
    fun read(actor: UUID, stories: List<UUID>? = null): List<HistoryRecord> = repository.read(actor, stories)
}
