package com.kostolany.server.catalog.application

import com.fasterxml.jackson.databind.JsonNode
import com.kostolany.server.catalog.infrastructure.TopicDiscoveryRepository
import org.springframework.stereotype.Service
import java.util.UUID

/** 활성 토픽의 공개 정보와 보관 근거를 함께 전달한다. */
data class TopicSource(val topic: Topic, val referenceDisplay: JsonNode?)

/** 큐레이션과 독립된 원본 목록 및 typed 큐레이터를 연결한다. */
data class CurationSource(val id: UUID, val title: String, val listId: UUID, val curator: Target)

/** 카탈로그가 소유하는 토픽과 큐레이션의 공개 조회 경계를 제공한다. */
@Service
class TopicDiscoveryCatalog(private val repository: TopicDiscoveryRepository) {
    /** 현재 활성 토픽만 상세 진입 대상으로 조회한다. */
    fun topic(id: UUID): TopicSource? = repository.topic(id)

    /** 본인 칩과 활성인 방향 관계를 카탈로그 순서로 가져온다. */
    fun related(id: UUID): List<Topic> = repository.related(id)

    /** 같은 토픽의 명시 큐레이션을 연결 순서로 가져온다. */
    fun curations(topic: UUID): List<CurationSource> = repository.curations(topic)

    /** 큐레이션의 원본 목록을 별도 접근 검사에 전달한다. */
    fun curation(id: UUID): CurationSource? = repository.curation(id)

    /** 토픽 태그와 독립된 추천 배치만 가져온다. */
    fun stories(topic: UUID): List<Placement> = repository.stories(topic)

    /** 목록의 실제 항목 순서와 독립된 미리보기 배치를 가져온다. */
    fun previews(curation: UUID): List<Placement> = repository.previews(curation)
}
