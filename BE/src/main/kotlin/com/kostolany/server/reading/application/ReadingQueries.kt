package com.kostolany.server.reading.application
import com.kostolany.server.account.application.AccountAccess
import com.kostolany.server.account.application.PublicProfile
import com.kostolany.server.account.application.PublicProfiles
import com.kostolany.server.catalog.application.ReadingCatalog
import com.kostolany.server.catalog.application.ReadingPublication
import com.kostolany.server.catalog.application.ReadingTopic
import com.kostolany.server.community.application.Relationships
import com.kostolany.server.content.application.PublishedCardSource
import com.kostolany.server.content.application.PublishedContent
import com.kostolany.server.content.application.PublishedContents
import com.kostolany.server.content.application.PublishedStoryDestination
import com.kostolany.server.content.application.StoryReferences
import com.kostolany.server.content.application.selectionDocument
import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.shared.api.RetryHint
import com.kostolany.server.shared.application.VerifiedIdentity
import org.springframework.beans.factory.ObjectProvider
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Isolation
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.util.UUID

/** 이미 허용한 온라인 본문에만 선택적인 측정 문맥을 붙이는 확장 경계다. */
fun interface ReadingMeasurementContext {
    /** 승인된 독자와 본문에 사용할 수 있는 문맥을 발급하거나 생략한다. */
    fun issue(identity: VerifiedIdentity, actor: UUID, story: StoryRead): String?
}

/** 후보 접수에 필요한 현재 발행 버전과 확정 발행 시각이다. */
data class MeasurementStorySource(val author: UUID, val revision: UUID, val publishedAt: Instant)

/** 본문 조회가 받는 공유 토큰을 해당 글에 결속하는 읽기 경계다. */
interface FriendLinkVerification {
    /** 토큰이 제공된 경우에만 서명과 저장된 발급 근거를 확인한다. */
    fun verify(token: String?, story: UUID)
}

/** 읽기 유스케이스가 각 모듈 공개 query를 같은 snapshot에서 조율한다. */
@Service
class ReadingQueries(private val contents: PublishedContents, private val accounts: AccountAccess, private val profiles: PublicProfiles, private val catalog: ReadingCatalog, private val relationships: Relationships, private val friends: FriendLinkVerification, private val presentation: ReadingPresentation, private val references: StoryReferences, private val measurement: ObjectProvider<ReadingMeasurementContext>) {
    /** 호출자의 쓰기 거래에서 현재 본문 게시 상태와 직접 읽기 권한을 다시 확인한다. */
    @Transactional(propagation = Propagation.MANDATORY)
    fun measurementSource(actor: UUID, id: UUID): MeasurementStorySource? {
        if (references.find(id, lock = true) == null) return null
        val story = contents.cards(setOf(id))[id] ?: return null
        if (story.kind != "written" || !permitsReading(story.authorId, story.visibility, relationships.blocked(actor))) return null
        return story.publishedAt?.let { MeasurementStorySource(story.authorId, story.revisionId, it) }
    }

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

    /** 본문 접근과 서명에 사용할 AppUser를 같은 읽기 기준으로 확정한다. */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    fun story(identity: VerifiedIdentity?, id: UUID, friend: String?): OnlineStoryRead {
        val actor = identity?.let { accounts.require(it.authSubject).id }
        val story = accessible(id, actor, friend)
        val author = checkNotNull(profiles.read(setOf(story.authorId))[story.authorId]) { "author profile integrity" }
        val publication = story.publicationId?.let { checkNotNull(catalog.publications(setOf(it))[it]) }
        val topicIds = contents.topics(id)
        val topics = catalog.topics(topicIds.toSet())
        presentation.validateImages(listOf(story), contents.images(setOf(story.revisionId)))
        val levels = contents.levels(story.revisionId)
        val result = project(story, author.summary(), publication?.summary(), topicIds.map { checkNotNull(topics[it]) }, levels)
        val context = if (identity != null && actor != null) measurement.ifAvailable?.issue(identity, actor, result) else null
        return OnlineStoryRead(result, context)
    }

    /** 모든 후보를 같은 글 접근 규칙으로 거르고 현재 공개 표시와 파일 식별자만 일괄 조회한다. */
    @Transactional(readOnly = true, propagation = Propagation.MANDATORY)
    fun offlineSources(actor: UUID, ids: Set<UUID>): Map<UUID, OfflineStorySource> {
        val blocked = relationships.blocked(actor)
        val cards = contents.cards(ids).values.filter { permitsReading(it.authorId, it.visibility, blocked) }
        val authorIndex = profiles.read(cards.map { it.authorId }.toSet())
        val publicationIndex = catalog.publications(cards.mapNotNull { it.publicationId }.toSet())
        val topicIds = contents.topics(cards.map { it.id }.toSet())
        val topics = catalog.topics(topicIds.values.flatten().toSet())
        val revisions = cards.map { it.revisionId }.toSet()
        val images = contents.images(revisions)
        val levels = contents.offlineLevels(revisions)
        val bundles = contents.offlineBundles(cards.filter { it.kind == "reference" }.map { it.revisionId }.toSet())
        return cards.associate { card ->
            val author = checkNotNull(authorIndex[card.authorId]).summary()
            val publication = card.publicationId?.let { checkNotNull(publicationIndex[it]).summary() }
            val hero = presentation.hero(card)?.path("bundleKey")?.textValue()
            val reference = presentation.reference(card.presentation)?.path("avatarBundleKey")?.textValue()
            val bundleKeys = (bundles[card.revisionId].orEmpty() + listOfNotNull(hero, reference, publication?.avatarBundleKey)).distinct().sorted()
            val refs = images[card.revisionId].orEmpty().sortedBy { it.occurrence }
            card.id to OfflineStorySource(card, author, publication, topicIds[card.id].orEmpty().map { checkNotNull(topics[it]) }, levels[card.revisionId].orEmpty(), refs, bundleKeys)
        }
    }

    /** 같은 읽기 거래에서 승인한 후보의 기존 본문 DTO를 현재 페이지에만 만든다. */
    @Transactional(readOnly = true, propagation = Propagation.MANDATORY)
    fun offlineBodies(sources: Map<UUID, OfflineStorySource>): Map<UUID, StoryRead> {
        val stories = contents.read(sources.keys)
        check(stories.keys == sources.keys)
        presentation.validateImages(stories.values.toList(), sources.values.associate { it.card.revisionId to it.references })
        return stories.mapValues { (id, story) ->
            val source = sources.getValue(id)
            check(story.revisionId == source.card.revisionId)
            val dto = project(story, source.author, source.publication, source.topics, source.levels)
            val referenced = when (dto.kind) {
                "reference" -> dto.body.path("blocks").mapNotNull { it.path("assetId").textValue() }
                "written" -> dto.body.path("document").path("images").map { it.path("assetId").asText() }
                else -> emptyList()
            } + listOfNotNull(dto.hero?.path("assetId")?.textValue())
            check(referenced.toSet() == source.references.map { it.assetId.toString() }.toSet()) { "offline image reference integrity" }
            dto
        }
    }

    /** 온라인과 오프라인에서 공개 작성자 필드를 동일하게 투영한다. */
    private fun PublicProfile.summary() = StoryAuthor(id, name, metadata.path("handle").textValue(), photoAssetId)

    /** 온라인과 오프라인에서 공개 Publication 필드를 동일하게 투영한다. */
    private fun ReadingPublication.summary() = StoryPublication(id, name, avatarBundleKey)

    /** 동일한 공개 글 자료와 표현을 온라인 본문과 오프라인 자료에 제공한다. */
    private fun project(story: PublishedContent, author: StoryAuthor, publication: StoryPublication?, topics: List<ReadingTopic>, levels: List<String>): StoryRead {
        presentation.bundle(publication?.avatarBundleKey)
        val body = presentation.body(story)
        check(levels.isEmpty() || story.kind == "leveled") { "explanation kind integrity" }
        return StoryRead(story.id, story.revisionId, story.kind, story.title, presentation.optional(story.presentation, "subtitle") ?: "", if (story.kind == "written") author.name else presentation.optional(story.presentation, "sourceName") ?: "", story.contentVersion(), presentation.hero(story), presentation.coverage(story), presentation.reference(story), author, publication, story.visibility, story.memberOnly, story.publishedAt, presentation.optional(story.presentation, "publishedLabel"), story.readingMinutes, topics, body, presentation.selection(story), levels, StoryCapabilities(story.personalPassage))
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

    /** 조율 모듈이 같은 차단 스냅샷으로 현재 글 목적지와 제목만 한 번에 확인한다. */
    @Transactional(readOnly = true, propagation = Propagation.MANDATORY)
    fun accessibleDestinations(ids: Set<UUID>, blocked: Set<UUID>): Map<UUID, PublishedStoryDestination> = contents.destinations(ids).filterValues {
        permitsReading(it.authorId, it.visibility, blocked)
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
