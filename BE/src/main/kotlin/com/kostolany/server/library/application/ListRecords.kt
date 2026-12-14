package com.kostolany.server.library.application
import com.fasterxml.jackson.databind.JsonNode
import java.time.Instant
import java.util.UUID

/** 활성 공개 목록의 소유 관계와 현재 제목만 반환하는 이동 원본이다. */
data class PublicListDestination(val ownerUser: UUID?, val ownerPublication: UUID?, val name: String)

/** 목록 소유 모듈이 공개하는 현재 원본이며 삭제 표식도 권한 판정용으로 구분한다. */
data class ListRecord(val id: UUID, val ownerUser: UUID?, val ownerPublication: UUID?, val kind: String, val name: String?, val description: String?, val visibility: String, val version: Long, val metadataVersion: Long, val compositionVersion: Long, val publicEpoch: Long, val reference: JsonNode, val deletedAt: Instant?, val createdAt: Instant, val updatedAt: Instant)

/** 항목의 현재 incarnation과 메모를 불변 조회 값으로 전달한다. */
data class ItemRecord(val listId: UUID, val storyId: UUID, val incarnation: UUID, val position: Int, val note: String?, val version: Long)

/** 전체 다운로드 스냅샷의 소속과 메모 변경 근거를 전문 없이 전달한다. */
data class OfflineListItem(val storyId: UUID, val incarnation: UUID, val position: Int, val noteHash: String?, val version: Long)

/** 개인 저장 표식 버전과 현재 공개 epoch에서 효력이 있는 집계를 구분한다. */
data class ListSavedState(val saved: Boolean, val version: Long, val count: Long)

/** 저장 목록 페이지의 순서와 표식 변경을 현재 목록 원본에 결속한다. */
data class SavedListCandidate(val list: ListRecord, val savedAt: Instant, val version: Long, val updatedAt: Instant)

/** 저장 의도와 공개 세대 및 최소 관계 버전의 실제 원본을 구별한다. */
data class SavedListRecord(val active: Boolean, val publicEpoch: Long?, val savedAt: Instant?, val version: Long, val updatedAt: Instant)

/** 무행 소속에도 목록 구성 버전을 전달하여 부분 페이지를 전체 union으로 오해하지 않게 한다. */
data class ListMembership(val listId: UUID, val compositionVersion: Long, val incarnation: UUID?, val itemVersion: Long)

/** 요청한 글별로 모든 활성 소유 목록의 실제 소속만 반환한다. */
data class MembershipSummary(val storyId: UUID, val bookmarked: Boolean, val inReadingList: Boolean, val memberships: List<ListMembership>)

/** 복구 원문은 활성 제거에만 존재하고 소비 후 최소 결과 표식만 남는다. */
data class RemovalRecord(val id: UUID, val actor: UUID, val scope: UUID, val list: UUID, val story: UUID, val state: String, val note: String?, val previous: UUID?, val next: UUID?, val index: Int?, val restoredIncarnation: UUID?)
