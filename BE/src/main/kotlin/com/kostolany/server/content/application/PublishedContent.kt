package com.kostolany.server.content.application
import com.fasterxml.jackson.databind.JsonNode
import com.kostolany.server.content.infrastructure.PublishedContentRepository
import org.springframework.stereotype.Service
import java.time.Instant
import java.util.UUID
/** 같은 글의 현재 불변 버전과 표시 원본을 함께 제공한다. */
data class PublishedContent(val id: UUID, val authorId: UUID, val publicationId: UUID?, val revisionId: UUID, val kind: String, val visibility: String, val memberOnly: Boolean, val publishedAt: Instant?, val title: String, val payload: JsonNode, val presentation: JsonNode, val personalPassage: Boolean, val readingMinutes: Int) {
    /** 표현 알고리즘과 불변 버전을 결속하고 표시 이름은 식별자에서 제외한다. */
    fun contentVersion(level: String = "body"): String = "cv1:$revisionId:$level"
}

/** 카드용 조회는 본문 전문 대신 표시 원본과 첫 작성 사진만 전달한다. */
data class PublishedCardSource(val id: UUID, val authorId: UUID, val publicationId: UUID?, val revisionId: UUID, val kind: String, val visibility: String, val memberOnly: Boolean, val publishedAt: Instant?, val title: String, val presentation: JsonNode, val firstImage: JsonNode?, val readingMinutes: Int) {
    /** 카드가 가리키는 본문 버전은 실제 불변 revision에 결속한다. */
    fun contentVersion(level: String = "body"): String = "cv1:$revisionId:$level"
}

/** 원본에 존재하는 수준만 조회하며 빠진 설명을 생성하지 않는다. */
data class PublishedExplanation(val level: String, val paragraphs: List<String>, val example: String)

/** 현재 글의 목적지와 공개 표시를 확인하는 데 필요한 제목·소유·가시성 원본이다. */
data class PublishedStoryDestination(val id: UUID, val authorId: UUID, val visibility: String, val title: String)

/** 사진의 실제 문서 참조를 위치와 함께 확인하는 내부 원본이다. */
data class PublishedImageReference(val assetId: UUID, val occurrence: String, val start: Int)

/** 본문 소유 원본의 읽기만 제공하며 개인 접근은 조율 모듈에서 판정한다. */
@Service
class PublishedContents(private val repository: PublishedContentRepository) {
    /** 여러 현재 버전을 한 번에 읽어 카드별 원본 조회를 반복하지 않는다. */
    fun read(ids: Set<UUID>): Map<UUID, PublishedContent> = repository.read(ids).associateBy { it.id }

    /** 후보 수와 무관하게 본문 없이 카드 표시를 일괄 조회한다. */
    fun cards(ids: Set<UUID>): Map<UUID, PublishedCardSource> = repository.cards(ids).associateBy { it.id }

    /** 이동 검증에서는 카드의 사진과 부가 표시를 제외한 현재 대상만 일괄 조회한다. */
    fun destinations(ids: Set<UUID>): Map<UUID, PublishedStoryDestination> = repository.destinations(ids).associateBy { it.id }

    /** 공개 신원에 실제 소속된 현재 발행 카드만 같은 표시 원본에서 조회한다. */
    fun identityCards(id: UUID, publication: Boolean, visibility: String): List<PublishedCardSource> = repository.identityCards(id, publication, visibility)

    /** 토픽에 실제 소속된 공개 글의 수를 추천 배치와 별도로 센다. */
    fun publicTopicCount(topic: UUID, blocked: Set<UUID>): Long = repository.publicTopicCount(topic, blocked)

    /** 공개 작성 글의 현재 작가 이름을 다른 원본에서 일괄 확인할 수 있게 한다. */
    fun publicWrittenAuthors(blocked: Set<UUID>): Set<UUID> = repository.publicWrittenAuthors(blocked)

    /** 현재 공개 검색 필드만 판정에 전달하고 일치한 글 식별자만 반환한다. */
    fun searchPublicStories(blocked: Set<UUID>, matches: (UUID?, String) -> Boolean): Set<UUID> = repository.searchPublicStories(blocked, matches)

    /** 본문에는 지원 수준 이름만 반환하고 설명 전문을 함께 읽지 않는다. */
    fun levels(revision: UUID): List<String> = repository.levels(revision)

    /** 오프라인 후보 전체의 표시 수준을 본문 없이 읽는다. */
    fun offlineLevels(revisions: Set<UUID>): Map<UUID, List<String>> = repository.offlineLevels(revisions)

    /** 오프라인 후보 전체의 참조 본문 bundle 키를 읽는다. */
    fun offlineBundles(revisions: Set<UUID>): Map<UUID, List<String>> = repository.offlineBundles(revisions)

    /** 요청한 수준의 실제 자료만 읽고 누락을 다른 수준으로 대체하지 않는다. */
    fun explanation(revision: UUID, level: String): PublishedExplanation? = repository.explanation(revision, level)

    /** 발행 당시 토픽 순서를 보존한다. */
    fun topics(story: UUID): List<UUID> = repository.topics(story)

    /** 피드 후보의 실제 토픽 소속을 같은 읽기 거래에서 일괄 조회한다. */
    fun topics(stories: Set<UUID>): Map<UUID, List<UUID>> = repository.topics(stories)

    /** 문서 사진 참조를 버전별로 읽고 다른 버전의 보호를 재사용하지 않는다. */
    fun images(revisions: Set<UUID>): Map<UUID, List<PublishedImageReference>> = repository.images(revisions)

    /** 현재 본문으로 확인된 버전의 특정 사진 참조만 확인한다. */
    fun containsImage(revision: UUID, asset: UUID): Boolean = repository.containsImage(revision, asset)
}
