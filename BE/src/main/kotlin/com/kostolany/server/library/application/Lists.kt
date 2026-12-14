package com.kostolany.server.library.application
import com.kostolany.server.library.infrastructure.ListRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import java.util.UUID
/** 조율 모듈에 목록과 소속의 소유 경계를 제공하며 호출자의 동일 거래에 참여한다. */
@Service
@Transactional(propagation = Propagation.MANDATORY)
class Lists(private val repository: ListRepository) {
    /** 현재 목록 또는 삭제 표식을 읽고 명령에서 요청한 잠금을 적용한다. */
    fun find(id: UUID, lock: Boolean = false): ListRecord? = repository.find(id, lock)

    /** 활성 소유 목록 전체를 반환하여 페이지와 전체 소속 union이 다른 범위임을 유지한다. */
    fun owned(actor: UUID): List<ListRecord> = repository.owned(actor)

    /** 공개 신원에 직접 소속된 현재 공개 일반 목록을 반환한다. */
    fun publicOwned(id: UUID, publication: Boolean): List<ListRecord> = repository.publicOwned(id, publication)

    /** 현재 공개 목록 검색에 사용하는 접근 가능한 원본만 읽는다. */
    fun searchable(blocked: Set<UUID>): List<ListRecord> = repository.searchable(blocked)

    /** 연결 목록의 현재 공개 여부와 개인 소유자만 일괄 확인한다. */
    fun publicOwners(ids: Set<UUID>): Map<UUID, UUID?> = repository.publicOwners(ids)

    /** 알림 같은 외부 이동 경로에는 공개 목록의 최소 원본만 일괄 제공한다. */
    fun publicDestinations(ids: Set<UUID>): Map<UUID, PublicListDestination> = repository.publicDestinations(ids)

    /** 공개 epoch와 저장 시각을 포함한 후보에 호출자가 현재 개인 접근을 적용한다. */
    fun savedCandidates(actor: UUID): List<SavedListCandidate> = repository.savedCandidates(actor)

    /** 목록 표시 집계는 항목 메모 없이 최소 소속 참조만 일괄 읽는다. */
    fun itemReferences(ids: Set<UUID>): Map<UUID, List<UUID>> = repository.itemReferences(ids)

    /** 단건 항목 명령은 해당 원본만 읽고 다른 메모를 불러오지 않는다. */
    fun item(list: UUID, story: UUID): ItemRecord? = repository.item(list, story)

    /** 순서 명령의 전체집합은 카드 필터 없이 식별자만 조회한다. */
    fun itemIds(list: UUID): List<UUID> = repository.itemIds(list)

    /** 목록별 호출을 반복하지 않고 현재 항목 전체를 일괄 조회한다. */
    fun items(ids: Set<UUID>): List<ItemRecord> = repository.items(ids)

    /** 다운로드 전체 소속의 위치와 메모 지문만 같은 읽기 거래에서 확인한다. */
    fun offlineItems(list: UUID): List<OfflineListItem> = repository.offlineItems(list)

    /** 승인한 페이지 항목의 메모 전문만 제공한다. */
    fun offlineNotes(list: UUID, stories: Set<UUID>): Map<UUID, String?> = repository.offlineNotes(list, stories)

    /** 현재 저장 상태와 실제 유효 저장 수를 같은 snapshot에서 읽는다. */
    fun saved(ids: Set<UUID>, actor: UUID?): Map<UUID, ListSavedState> = repository.saved(ids, actor)

    /** 원문 접근과 독립적으로 본인의 활성 목록 소속만 입력 순서대로 반환한다. */
    fun memberships(actor: UUID, stories: List<UUID>): List<MembershipSummary> {
        val lists = owned(actor)
        val items = items(lists.map { it.id }.toSet()).groupBy { it.storyId }
        return stories.map { story ->
            val members = items[story].orEmpty().associateBy { it.listId }
            MembershipSummary(story, members.isNotEmpty(), lists.any { it.kind == "reading" && it.id in members }, lists.mapNotNull { l -> members[l.id]?.let { ListMembership(l.id, l.compositionVersion, it.incarnation, it.version) } })
        }
    }
}
