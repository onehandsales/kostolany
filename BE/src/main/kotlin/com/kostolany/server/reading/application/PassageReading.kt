package com.kostolany.server.reading.application

import com.kostolany.server.account.application.PublicProfiles
import com.kostolany.server.community.application.Relationships
import com.kostolany.server.content.application.PublishedContent
import com.kostolany.server.content.application.PublishedContents
import com.kostolany.server.content.application.SelectionDocument
import com.kostolany.server.content.application.StoryReferences
import com.kostolany.server.content.application.selectionDocument
import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.shared.api.RetryHint
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

/** 현재 본문에서 검증한 저장 구절과 서버 표시 원본만 전달한다. */
data class ResolvedPassage(val storyId: UUID, val revisionId: UUID, val representation: String, val start: Int, val end: Int, val text: String, val title: String, val authorName: String)

/** 개인 저장 명령은 기존 읽기 표현을 재사용하며 본문 소유 잠금 안에서 현재 선택을 확인한다. */
@Service
@Transactional(propagation = Propagation.MANDATORY)
class PassageReading(private val references: StoryReferences, private val contents: PublishedContents, private val relationships: Relationships, private val profiles: PublicProfiles, private val presentation: ReadingPresentation) {
    /** actor 잠금 이후 Story를 잠가 revision 변경과 직렬화하고 작성자는 배타 잠그지 않는다. */
    fun resolve(actor: UUID, id: UUID, version: String, start: Long, end: Long, text: String): ResolvedPassage {
        val reference = references.find(id, true) ?: throw ApiFailure(HttpStatus.NOT_FOUND, "RESOURCE_UNAVAILABLE", "자료를 확인할 수 없어요.")
        if (reference.authorId in relationships.read(actor).blocked) throw ApiFailure(HttpStatus.NOT_FOUND, "RESOURCE_UNAVAILABLE", "자료를 확인할 수 없어요.")
        val story = checkNotNull(contents.read(setOf(id))[id]) { "locked story integrity" }
        val (representation, document) = selection(story, version)
        val excerpt = selectedText(document, start, end)
        if (excerpt != text) changed()
        val author = checkNotNull(profiles.read(setOf(story.authorId))[story.authorId]) { "author profile integrity" }
        return ResolvedPassage(id, story.revisionId, representation, start.toInt(), end.toInt(), excerpt, story.title, author.name)
    }

    /** 현재 접근을 검사한 공유 조회와 같은 읽기 거래에서 구절 원문을 복원한다. */
    fun shareText(id: UUID, version: String, start: Long, end: Long): String {
        val story = checkNotNull(contents.read(setOf(id))[id]) { "shareable story integrity" }
        return selectedText(selection(story, version).second, start, end)
    }

    /** 현재 본문의 표현 버전과 선택 가능한 문서만 제공한다. */
    private fun selection(story: PublishedContent, version: String): Pair<String, SelectionDocument> {
        if (!story.personalPassage) throw ApiFailure(HttpStatus.FORBIDDEN, "ACTION_NOT_ALLOWED", "이 본문은 개인 구절 선택을 지원하지 않아요.")
        presentation.body(story)
        presentation.coverage(story)
        presentation.validateImages(listOf(story), contents.images(setOf(story.revisionId)))
        val representation = listOf("body", "elementary", "middle", "high", "adult").firstOrNull { version == story.contentVersion(it) } ?: changed()
        val document = if (representation == "body") {
            checkNotNull(presentation.selection(story))
        } else {
            if (story.kind != "leveled") changed()
            val explanation = contents.explanation(story.revisionId, representation) ?: changed()
            selectionDocument(version, (explanation.paragraphs + listOf(explanation.example).filter { it.isNotEmpty() }).map { it to true })
        }
        return representation to document
    }

    /** FE와 같은 UTF-16 경계와 두 LF 연결 및 비선택 블록 교차 규칙을 적용한다. */
    private fun selectedText(document: SelectionDocument, start: Long, end: Long): String {
        if (start < 0 || end <= start || end > document.text.length) changed()
        val from = start.toInt()
        val to = end.toInt()
        if (from > 0 && Character.isHighSurrogate(document.text[from - 1]) && Character.isLowSurrogate(document.text[from])) changed()
        if (to < document.text.length && Character.isHighSurrogate(document.text[to - 1]) && Character.isLowSurrogate(document.text[to])) changed()
        if (document.blocks.none { it.selectable && from >= it.start && from < it.end } ||
            document.blocks.none { it.selectable && to > it.start && to <= it.end } ||
            document.blocks.any { !it.selectable && from < it.end && to > it.start }
        ) {
            changed()
        }
        return document.text.substring(from, to)
    }

    /** 오래된 표현과 변조된 구절은 원문 재조회가 필요한 동일 충돌로 반환한다. */
    private fun changed(): Nothing = throw ApiFailure(HttpStatus.CONFLICT, "PASSAGE_CHANGED", "본문과 선택 범위를 다시 확인해 주세요.", RetryHint.RELOAD)
}
