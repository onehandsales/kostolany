package com.kostolany.server.community.application
import com.kostolany.server.community.infrastructure.StoryInteractionRepository
import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.shared.api.RetryHint
import org.springframework.dao.DataAccessException
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import java.util.UUID
/** 실제 기여와 현재 표시되는 미삭제 root 수이며 보관 숫자를 포함하지 않는다. */
data class StoryCounts(val claps: Long, val rootResponses: Long)

/** 숨김 원본의 버전과 활성 상태를 페이지 근거로 함께 전달한다. */
data class StoryHiddenState(val id: UUID, val active: Boolean, val version: Long)

/** community 소유 개인 필터와 실제 집계의 최소 공개 읽기다. */
@Service
class StoryInteractions(private val repository: StoryInteractionRepository) {
    /** 숨김 조회 실패를 숨김 없음으로 바꾸지 않는다. */
    fun hidden(actor: UUID?): List<StoryHiddenState> = if (actor == null) {
        emptyList()
    } else {
        try {
            repository.hidden(actor)
        } catch (failure: DataAccessException) {
            throw ApiFailure(HttpStatus.SERVICE_UNAVAILABLE, "FILTER_UNAVAILABLE", "개인 설정을 확인하지 못했어요.", RetryHint.LATER, cause = failure)
        }
    }

    /** 조회한 글의 현재 작성자와 viewer 문맥으로 공개 root 경계를 적용한다. */
    fun counts(owners: Map<UUID, UUID>, actor: UUID?, blocked: Set<UUID>): Map<UUID, StoryCounts> = try {
        repository.counts(owners, actor, blocked)
    } catch (failure: DataAccessException) {
        throw ApiFailure(HttpStatus.SERVICE_UNAVAILABLE, "COUNT_UNAVAILABLE", "반응 집계를 확인하지 못했어요.", RetryHint.LATER, cause = failure)
    }
}
