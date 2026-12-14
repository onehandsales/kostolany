package com.kostolany.server.reading.application
import com.kostolany.server.account.application.AccountAccess
import com.kostolany.server.account.application.PublicProfiles
import com.kostolany.server.catalog.application.ReadingCatalog
import com.kostolany.server.community.application.Relationships
import com.kostolany.server.content.application.PublishedCardSource
import com.kostolany.server.content.application.PublishedContent
import com.kostolany.server.content.application.PublishedContents
import com.kostolany.server.content.application.StoryReferences
import com.kostolany.server.content.application.selectionDocument
import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.shared.api.RetryHint
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Isolation
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

/** 본문 조회가 받는 공유 토큰을 해당 글에 결속하는 읽기 경계다. */
interface FriendLinkVerification {
    /** 토큰이 제공된 경우에만 서명과 저장된 발급 근거를 확인한다. */
    fun verify(token: String?, story: UUID)
}

/** 읽기 유스케이스가 각 모듈 공개 query를 같은 snapshot에서 조율한다. */
@Service
class ReadingQueries(private val contents: PublishedContents, private val accounts: AccountAccess, private val profiles: PublicProfiles, private val catalog: ReadingCatalog, private val relationships: Relationships, private val friends: FriendLinkVerification, private val presentation: ReadingPresentation, private val references: StoryReferences) {
    /** 음원 준비와 전달에도 현재 본문과 동일한 공개·차단 규칙을 적용한다. */
    fun audioRevision(actor: UUID, id: UUID, lock: Boolean = false): UUID {
        if (lock && references.find(id, true) == null) throw ApiFailure(HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND", "자료를 찾을 수 없어요.")
        val story = currentCard(id, null)
        checkAccess(story.authorId, story.visibility, relationships.blocked(actor))
        return story.revisionId
    }

    /** 확인한 불변 표현에서 음성으로 읽을 제목과 텍스트만 순서대로 꺼낸다. */
    fun audioText(id: UUID, revision: UUID, representation: String): String? {
        val story = contents.read(setOf(id))[id]?.takeIf { it.revisionId == revision } ?: return null
        val body = presentation.body(story)
        val parts = when {
            representation != "body" -> {
                if (story.kind != "leveled") return null
                val explanation = contents.explanation(revision, representation) ?: return null
                explanation.paragraphs + listOf(explanation.example).filter { it.isNotEmpty() }
            }
            story.kind == "written" -> {
                val document = body["document"]
                val kinds = document["blocks"]
                listOf(
                    document["body"].textValue().split('\n').mapIndexedNotNull { index, line ->
                        when {
                            line == "\uFFFC" -> null
                            kinds[index].textValue() == "divider" -> ""
                            kinds[index].textValue() == "bullet" -> line.removePrefix("• ")
                            kinds[index].textValue() == "numbered" -> line.replaceFirst(Regex("^[0-9]+\\. "), "")
                            else -> line
                        }
                    }.joinToString("\n"),
                )
            }
            story.kind == "reference" -> body["blocks"].filter { it["kind"].textValue() == "text" }.map { it["text"].textValue() }
            else -> (body["facts"] + body["interpretation"]).map { it.textValue() }
        }
        return (listOf(story.title) + parts).joinToString("\n\n")
    }

    /** 본문·표시·지원 수준을 한 읽기 거래에서 확정하며 어떠한 방문도 기록하지 않는다. */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    fun story(subject: UUID?, id: UUID, friend: String?): StoryRead {
        val actor = subject?.let { accounts.require(it).id }
        val story = accessible(id, actor, friend)
        val author = checkNotNull(profiles.read(setOf(story.authorId))[story.authorId]) { "author profile integrity" }
        val publication = story.publicationId?.let { checkNotNull(catalog.publications(setOf(it))[it]) }
        presentation.bundle(publication?.avatarBundleKey)
        val topicIds = contents.topics(id)
        val topics = catalog.topics(topicIds.toSet())
        presentation.validateImages(listOf(story), contents.images(setOf(story.revisionId)))
        val body = presentation.body(story)
        val levels = contents.levels(story.revisionId)
        check(levels.isEmpty() || story.kind == "leveled") { "explanation kind integrity" }
        return StoryRead(id, story.revisionId, story.kind, story.title, presentation.optional(story.presentation, "subtitle") ?: "", if (story.kind == "written") author.name else presentation.optional(story.presentation, "sourceName") ?: "", story.contentVersion(), presentation.hero(story), presentation.coverage(story), presentation.reference(story), StoryAuthor(author.id, author.name, author.metadata.path("handle").takeIf { it.isTextual }?.textValue(), author.photoAssetId), publication?.let { StoryPublication(it.id, it.name, it.avatarBundleKey) }, story.visibility, story.memberOnly, story.publishedAt, presentation.optional(story.presentation, "publishedLabel"), story.readingMinutes, topicIds.map { checkNotNull(topics[it]) }, body, presentation.selection(story), levels, StoryCapabilities(story.personalPassage))
    }

    /** 설명은 요청이 확인한 현재 버전에서만 반환하고 다른 수준으로 대체하지 않는다. */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    fun explanation(subject: UUID?, id: UUID, revision: UUID, level: String, friend: String?): ExplanationRead {
        val actor = subject?.let { accounts.require(it).id }
        val story = currentCard(id, friend)
        checkAccess(story.authorId, story.visibility, relationships.read(actor).blocked)
        if (story.revisionId != revision) throw ApiFailure(HttpStatus.CONFLICT, "CONTENT_VERSION_CHANGED", "본문이 변경되어 다시 조회해 주세요.", RetryHint.RELOAD)
        val explanation = contents.explanation(revision, level) ?: throw ApiFailure(HttpStatus.NOT_FOUND, "EXPLANATION_NOT_FOUND", "해당 설명 자료가 없어요.")
        check(story.kind == "leveled") { "explanation kind integrity" }
        val version = story.contentVersion(level)
        return ExplanationRead(id, revision, level, version, explanation.paragraphs, explanation.example, selectionDocument(version, (explanation.paragraphs + listOf(explanation.example).filter { it.isNotEmpty() }).map { it to true }))
    }

    /** 공유 및 직접 읽기 권한을 유지하면서 본문 버전과 승인된 사진 참조를 확인한다. */
    internal fun containsImage(id: UUID, actor: UUID?, asset: UUID, version: String, friend: String?): Boolean {
        val story = currentCard(id, friend)
        checkAccess(story.authorId, story.visibility, relationships.blocked(actor))
        if (!contents.containsImage(story.revisionId, asset)) return false
        if (version != story.contentVersion()) throw ApiFailure(HttpStatus.CONFLICT, "CONTENT_VERSION_CHANGED", "본문이 변경되어 다시 조회해 주세요.", RetryHint.RELOAD)
        return true
    }

    /** 공유 주소는 본문 전문 없이 동일한 현재 발행·차단 조건으로 판정한다. */
    fun shareableCard(id: UUID, actor: UUID?): PublishedCardSource? = contents.cards(setOf(id))[id]?.takeIf {
        permitsReading(it.authorId, it.visibility, relationships.blocked(actor))
    }

    /** 공유 문맥과 현재 버전의 카드 원본을 본문 전문 없이 조회한다. */
    private fun currentCard(id: UUID, friend: String?): PublishedCardSource {
        friends.verify(friend, id)
        return contents.cards(setOf(id))[id] ?: throw ApiFailure(HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND", "자료를 찾을 수 없어요.")
    }

    /** 공유 token은 현재 직접 접근을 우회하지 않으며 개인 추천 필터는 읽기 금지가 아니다. */
    private fun accessible(id: UUID, actor: UUID?, friend: String?): PublishedContent {
        friends.verify(friend, id)
        val story = contents.read(setOf(id))[id] ?: throw ApiFailure(HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND", "자료를 찾을 수 없어요.")
        checkAccess(story.authorId, story.visibility, relationships.read(actor).blocked)
        return story
    }

    /** 본문과 설명에 동일한 현재 접근을 적용하고 추천 제외와 분리한다. */
    private fun checkAccess(author: UUID, visibility: String, blocked: Set<UUID>) {
        if (!permitsReading(author, visibility, blocked)) throw ApiFailure(HttpStatus.FORBIDDEN, "STORY_ACCESS_DENIED", "이 글에 접근할 수 없어요.")
    }

    /** 공개·Unlisted 직접 읽기에는 현재 차단만 적용한다. */
    private fun permitsReading(author: UUID, visibility: String, blocked: Set<UUID>): Boolean {
        check(visibility in setOf("public", "unlisted"))
        return author !in blocked
    }
}
