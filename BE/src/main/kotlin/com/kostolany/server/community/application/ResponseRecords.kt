package com.kostolany.server.community.application

import com.fasterxml.jackson.databind.JsonNode
import java.time.Instant
import java.util.UUID

/** 표시 경계 계산에는 응답 본문 없이 부모와 작성자 및 삭제 상태만 읽는다. */
data class ResponseNode(val id: UUID, val parentId: UUID?, val authorId: UUID, val deleted: Boolean)

/** 선택한 부모 범위의 응답 원본은 현재 프로필과 별도로 전달한다. */
data class ResponseRecord(val id: UUID, val discussionId: UUID, val parentId: UUID?, val authorId: UUID, val body: String?, val deleted: Boolean, val hidden: Boolean, val createdAt: Instant, val editedAt: Instant?, val relevance: Int, val reference: JsonNode, val version: Long)

/** 저장된 구절은 생성 당시 불변 표현을 가리키며 개인 강조를 읽지 않는다. */
data class ResponseQuote(val storyId: UUID, val revisionId: UUID, val representation: String, val start: Int, val end: Int, val text: String)

/** 응답 반응은 단일 선택과 실제 활성 관계 수이며 보관 박수와 구별한다. */
data class ResponseReaction(val active: Boolean, val total: Long, val version: Long)

/** 페이지 후보는 본문과 구절 원문 대신 DB에서 계산한 digest를 전달한다. */
data class ResponseCandidate(val id: UUID, val authorId: UUID, val createdAt: Instant, val relevance: Int, val digest: String)

/** 선택한 페이지의 실제 본문과 고정 구절을 한 번에 읽는다. */
data class ResponsePayload(val response: ResponseRecord, val quote: ResponseQuote?)

/** 필터 적용 후 직접 자식 후보를 계산하며 삭제된 하위 전체를 재귀 축약하지 않는다. */
class ResponseTree(val nodes: List<ResponseNode>) {
    val byId = nodes.associateBy { it.id }
    private val children = nodes.groupBy { it.parentId }

    /** 표시 트리가 순환하거나 부모 원본이 빠졌으면 일부 결과를 정상 반환하지 않는다. */
    init {
        val pending = ArrayDeque(children[null].orEmpty())
        var visited = 0
        while (pending.isNotEmpty()) {
            val next = pending.removeFirst()
            visited++
            pending.addAll(children[next.id].orEmpty())
        }
        check(visited == nodes.size) { "Invalid response ancestry" }
    }

    /** 삭제된 직접 자식은 자기 직접 자식이 존재할 때 후보로 센다. */
    fun childCount(id: UUID): Long = children[id].orEmpty().count { !it.deleted || children.containsKey(it.id) }.toLong()

    /** 실제 응답 행은 삭제 자리의 직접 후보가 없는 경우에만 생략한다. */
    fun displayed(node: ResponseNode): Boolean = !node.deleted || childCount(node.id) > 0

    /** 페이지 후보는 지정 부모의 직접 자식으로 한정한다. */
    fun candidates(parent: UUID?): List<ResponseNode> = children[parent].orEmpty().filter { displayed(it) }

    /** 조상은 반복 탐색으로 모으며 깊은 트리에서 JVM 호출 스택을 소모하지 않는다. */
    fun ancestors(id: UUID): List<UUID> {
        val values = mutableListOf<UUID>()
        var parent = byId.getValue(id).parentId
        while (parent != null) {
            values.add(parent)
            parent = byId.getValue(parent).parentId
        }
        return values.asReversed()
    }
}
