package com.kostolany.server.library.application

import com.kostolany.server.library.infrastructure.HighlightRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.util.UUID

/** 저장 당시 원문과 표시 정보는 현재 본문 접근 결과와 독립된 개인 원본이다. */
data class HighlightRecord(val id: UUID, val storyId: UUID, val revisionId: UUID, val representation: String, val start: Int, val end: Int, val quote: String, val title: String, val authorName: String, val version: Long, val createdAt: Instant)

/** 개인 강조 원본은 조율 서비스의 같은 거래에 참여하며 조회로 집합 행을 만들지 않는다. */
@Service
@Transactional(propagation = Propagation.MANDATORY)
class Highlights(private val repository: HighlightRepository) {
    /** 삭제된 ID를 재사용하지 않고 원문 snapshot을 제거한다. */
    fun delete(actor: UUID, id: UUID, expected: Long) = repository.delete(actor, id, expected)

    /** 과거 성공의 정확한 결과 행을 현재 개인 원본에서 찾는다. */
    fun find(actor: UUID, id: UUID): HighlightRecord? = repository.find(actor, id)

    /** 같은 활성 범위의 기존 ID와 시각을 보존할 수 있도록 조회한다. */
    fun range(actor: UUID, story: UUID, revision: UUID, representation: String, start: Int, end: Int): HighlightRecord? = repository.range(actor, story, revision, representation, start, end)

    /** 현재 본문에서 검증된 snapshot만 최초 행으로 저장한다. */
    fun create(actor: UUID, row: HighlightRecord) = repository.create(actor, row)

    /** 동일 값의 새 승인도 집합 버전을 증가시키며 이력 경계는 변경하지 않는다. */
    fun advance(actor: UUID, expected: Long) = repository.advance(actor, expected)

    /** 무행은 가상 집합 버전0이며 이력 경계는 읽거나 변경하지 않는다. */
    fun version(actor: UUID): Long = repository.version(actor)

    /** 본인의 저장 구절만 생성 시각 내림차순과 UUID 동률 순서로 읽는다. */
    fun read(actor: UUID, story: UUID?, version: String?): List<HighlightRecord> = repository.read(actor, story, version)
}
