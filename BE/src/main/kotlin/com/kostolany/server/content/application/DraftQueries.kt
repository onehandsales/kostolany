package com.kostolany.server.content.application

import com.fasterxml.jackson.annotation.JsonProperty
import com.fasterxml.jackson.databind.JsonNode
import com.kostolany.server.account.application.AccountAccess
import com.kostolany.server.content.infrastructure.DraftRepository
import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.shared.application.PageInput
import com.kostolany.server.shared.infrastructure.SnapshotPages
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Isolation
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.util.UUID

/** 편집기 목록에 필요한 저장 상태와 본문 일부를 제공한다. */
data class DraftSummary(val draftId: UUID, val title: String, val preview: String, val storedVersion: Long, val documentVersion: Long, val updatedAt: Instant)

/** 변경될 수 있는 초안 목록에서 다음 위치를 전달한다. */
data class DraftPage(val items: List<DraftSummary>, val nextCursor: String?)

/** 현재 초안의 판별 상태는 저장 응답과 재개 응답의 공통 계약이다. */
sealed interface DraftState

/** 편집 가능 초안의 저장된 문서와 옵션을 복원한다. */
data class EditableDraft(val draftId: UUID, val ownerId: UUID, val storedVersion: Long, val document: JsonNode, val publishing: DraftPublishing, val createdAt: Instant, val updatedAt: Instant) : DraftState {
    val state = "editable"
}

/** 발행된 초안에서 확정된 결과 참조만 반환한다. */
data class PublishedDraft(val draftId: UUID, val ownerId: UUID, val storedVersion: Long, val storyId: UUID, val revisionId: UUID, val publishedAt: Instant) : DraftState {
    val state = "published"
}

/** 저장된 토픽 순서와 Publication 및 공개 옵션을 표현한다. */
data class DraftPublishing(val topicIds: List<UUID>, @param:JsonProperty(required = true) val publicationId: UUID?, @param:JsonProperty(required = true) val unlisted: Boolean)

/** 현재 계정의 초안 원본을 읽기 전용 거래에서 조회한다. */
@Service
class DraftQueries(private val accounts: AccountAccess, private val drafts: DraftRepository, private val pages: SnapshotPages) {
    /** 수정 시각과 ID의 마지막 위치 뒤에서 현재 목록을 이어 읽는다. */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    fun list(subject: UUID, input: PageInput): DraftPage {
        val actor = accounts.require(subject).id
        val context = "drafts:$actor:updatedAt-desc:id-asc"
        val boundary = pages.readTimeBoundary(input, context)
        val rows = drafts.summaries(actor, boundary, input.limit + 1)
        val items = rows.take(input.limit)
        val next = if (rows.size > input.limit) {
            val last = items.last()
            pages.timeBoundary(input, context, last.updatedAt, last.draftId)
        } else {
            null
        }
        return DraftPage(items, next)
    }

    /** 사진의 파일 접근 문맥은 별도 자산 조회에 두고 본인 저장 문서를 그대로 복원한다. */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    fun read(subject: UUID, id: UUID): DraftState = drafts.verifiedCurrent(accounts.require(subject).id, id)

    /** 호출자의 읽기 거래에서 편집 가능한 본인 초안의 사진 참조를 검사한다. */
    @Transactional(propagation = Propagation.MANDATORY)
    fun containsImage(actor: UUID, draft: UUID, asset: UUID): Boolean = drafts.containsImage(actor, draft, asset)
}

/** 존재하지 않는 초안과 다른 사람의 초안에 같은 오류를 반환한다. */
internal fun draftNotFound(): Nothing = throw ApiFailure(HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND", "초안을 찾을 수 없어요.")

/** 문서와 확정 참조가 같은 원본인지 확인하고 접근 가능한 본인 상태를 복원한다. */
internal fun DraftRepository.verifiedCurrent(actor: UUID, id: UUID): DraftState {
    val state = current(actor, id) ?: draftNotFound()
    if (state is EditableDraft) {
        PublishedDocumentIntegrity.validateDraft(state.document)
        check(DraftDocument(state.document).references.toSet() == references(id).toSet())
    }
    return state
}
