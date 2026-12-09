package com.kostolany.server.catalog.application
import com.kostolany.server.catalog.infrastructure.ReadingCatalogRepository
import org.springframework.stereotype.Service
import java.util.UUID
/** 현재 Publication의 공개 신원만 반환한다. */
data class ReadingPublication(val id: UUID, val name: String, val handle: String?, val avatarBundleKey: String?, val verified: Boolean)

/** 발행 당시 연결된 토픽은 이후 비활성 상태여도 본문의 표시로 보존한다. */
data class ReadingTopic(val id: UUID, val name: String, val referenceFollowers: String?)

/** 본문과 관련 글이 소비하는 카탈로그의 최소 공개 조회다. */
@Service
class ReadingCatalog(private val repository: ReadingCatalogRepository) {
    /** Publication을 묶어서 조회하여 글마다 원본을 반복 조회하지 않는다. */
    fun publications(ids: Set<UUID>): Map<UUID, ReadingPublication> = repository.publications(ids).associateBy { it.id }

    /** 요청한 토픽 신원의 현재 표시를 조회한다. */
    fun topics(ids: Set<UUID>): Map<UUID, ReadingTopic> = repository.topics(ids).associateBy { it.id }

    /** 해당 Story 슬롯에 실제 배치된 글만 반환한다. */
    fun placements(story: UUID, section: String): List<Placement> = repository.placements(story, if (section == "moreFromAuthor") "more_from_author" else "related")
}
