package com.kostolany.server.library.application
import com.kostolany.server.library.infrastructure.StoryLibraryStateRepository
import org.springframework.stereotype.Service
import java.util.UUID
/** 현재 모든 활성 소유 목록의 소속과 활성 방문 원본을 구분한다. */
data class StoryLibraryState(val bookmarked: Boolean, val viewed: Boolean)

/** 카드가 필요한 저장·방문 상태만 읽고 방문이나 목록을 생성하지 않는다. */
@Service
class StoryLibraryStates(private val repository: StoryLibraryStateRepository) {
    /** guest의 비개인 상태와 회원의 실제 조회 결과를 명시적으로 구분한다. */
    fun read(actor: UUID?, ids: Set<UUID>): Map<UUID, StoryLibraryState> = if (actor == null) ids.associateWith { StoryLibraryState(false, false) } else repository.read(actor, ids)
}
