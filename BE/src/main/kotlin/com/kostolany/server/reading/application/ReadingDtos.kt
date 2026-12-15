package com.kostolany.server.reading.application
import com.fasterxml.jackson.annotation.JsonInclude
import com.fasterxml.jackson.annotation.JsonUnwrapped
import com.fasterxml.jackson.databind.JsonNode
import com.kostolany.server.catalog.application.ReadingTopic
import com.kostolany.server.content.application.PublishedCardSource
import com.kostolany.server.content.application.PublishedImageReference
import com.kostolany.server.content.application.SelectionDocument
import java.time.Instant
import java.util.UUID
/** 작성자의 현재 공개 정보만 반환한다. */
data class StoryAuthor(val id: UUID, val name: String, val handle: String?, val photoAssetId: UUID?)

/** 본문에 연결된 Publication의 현재 공개 표시다. */
data class StoryPublication(val id: UUID, val name: String, val avatarBundleKey: String?)

/** 개인 구절 기능의 지원 여부와 측정 활성 여부를 혼동하지 않는다. */
data class StoryCapabilities(val personalPassage: Boolean)

/** 본문 원본과 현재 revision의 선택 표현을 함께 반환한다. */
data class StoryRead(val id: UUID, val revisionId: UUID, val kind: String, val title: String, val subtitle: String, val sourceName: String, val contentVersion: String, val hero: JsonNode?, val bodyCoverage: String, val referenceDisplay: JsonNode?, val author: StoryAuthor, val publication: StoryPublication?, val visibility: String, val memberOnly: Boolean, val publishedAt: Instant?, val publishedLabel: String?, val readingMinutes: Int, val topics: List<ReadingTopic>, val body: JsonNode, val selection: SelectionDocument?, val availableLevels: List<String>, val capabilities: StoryCapabilities)

/** 온라인 본문에만 서명 문맥을 평평하게 합치며 없으면 기존 응답 형태를 유지한다. */
data class OnlineStoryRead(
    @get:JsonUnwrapped val story: StoryRead,
    @get:JsonInclude(JsonInclude.Include.NON_NULL) val readerContext: String?,
)

/** 접근이 확인된 현재 글의 표시 원본과 전체 렌더 파일 참조를 본문 없이 전달한다. */
data class OfflineStorySource(
    val card: PublishedCardSource,
    val author: StoryAuthor,
    val publication: StoryPublication?,
    val topics: List<ReadingTopic>,
    val levels: List<String>,
    val references: List<PublishedImageReference>,
    val bundles: List<String>,
) {
    /** 본문 사진과 현재 프로필 사진의 중복 파일을 제거한다. */
    fun assetIds(): Set<UUID> = (references.map { it.assetId } + listOfNotNull(author.photoAssetId)).toSet()
}

/** 선택 수준의 불변 본문과 좌표를 동일 버전에 결속한다. */
data class ExplanationRead(val storyId: UUID, val revisionId: UUID, val level: String, val contentVersion: String, val paragraphs: List<String>, val example: String, val selection: SelectionDocument)
