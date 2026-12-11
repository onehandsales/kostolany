package com.kostolany.server.content.application

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import com.kostolany.server.account.application.AccountAccess
import com.kostolany.server.account.application.PublicProfiles
import com.kostolany.server.assets.application.DraftPhotoReferences
import com.kostolany.server.catalog.application.CatalogQuery
import com.kostolany.server.content.infrastructure.DraftRepository
import com.kostolany.server.content.infrastructure.PublicationRepository
import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.shared.api.RetryHint
import com.kostolany.server.shared.application.EcmaText
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.security.MessageDigest
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.UUID

/** 최초 발행과 재확인에서 같은 글·리비전·종결 버전을 제공한다. */
data class PublishResult(
    val operationId: UUID,
    val receiptId: UUID,
    val draftId: UUID,
    val storyId: UUID,
    val revisionId: UUID,
    val ownerId: UUID,
    val publishedAt: Instant,
    val sourceStoredVersion: Long,
    val terminalStoredVersion: Long,
    val document: JsonNode,
    val publishing: DraftPublishing,
    val replayed: Boolean,
)

/** 저장 완료된 문서만 발행 원본으로 전환하며 성공 증거와 초안 종결을 함께 확정한다. */
@Service
class PublicationCommands(
    private val accounts: AccountAccess,
    private val drafts: DraftRepository,
    private val publications: PublicationRepository,
    private val catalog: CatalogQuery,
    private val photos: DraftPhotoReferences,
    private val profiles: PublicProfiles,
    private val mapper: ObjectMapper,
) {
    /** 본인 초안과 명령 지문을 잠금 전후 비교하고 새 명령의 현재 자격만 다시 검증한다. */
    @Transactional
    fun publish(subject: UUID, draft: UUID, operation: UUID, expected: Long, node: JsonNode, options: DraftPublishing): PublishResult {
        val actor = accounts.require(subject).id
        if (expected < 1) draftValidation("/expectedStoredVersion", "INVALID_VALUE")
        options.requireValidTopics()
        val document = parseDraftDocument(node)
        if (drafts.owner(draft) != actor) draftNotFound()
        val canonical = canonicalDraft(node)
        val fingerprint = digest(
            sortedMapOf(
                "actor" to actor.toString(),
                "commandKind" to "content.draft.publish",
                "target" to draft.toString(),
                "expectedStoredVersion" to expected,
                "document" to canonical,
                "publishing" to options.canonicalOptions(),
            ),
        )
        matchesReceipt(actor, draft, operation, fingerprint)

        check(accounts.require(subject, lock = true).id == actor)
        if (!drafts.lock(actor, draft)) draftNotFound()
        if (matchesReceipt(actor, draft, operation, fingerprint)) {
            return checkNotNull(publications.result(actor, draft, operation))
        }
        val previous = when (val state = drafts.verifiedCurrent(actor, draft)) {
            is PublishedDraft -> alreadyPublished(state.storyId)
            is EditableDraft -> state
        }
        if (previous.storedVersion != expected) publicationConflict("VERSION_CONFLICT", RetryHint.RELOAD)
        if (expected == SAFE_VERSION_MAX) publicationConflict("VERSION_EXHAUSTED", RetryHint.NONE)
        if (previous.publishing != options || canonicalDraft(previous.document) != canonical) publicationConflict("UNSAVED_DOCUMENT", RetryHint.RELOAD)
        val body = document.body.replace("\uFFFC", "").trim(::editorWhitespace)
        if (document.title.all(::editorWhitespace)) draftValidation("/document/title", "REQUIRED")
        if (body.isEmpty() && document.images.isEmpty()) draftValidation("/document/body", "REQUIRED")
        checkNotNull(profiles.read(setOf(actor))[actor]) { "Missing public author profile" }

        val preparations = photos.lockPreparations(actor, document.imageIds)
        catalog.verifyDraftCatalog(actor, options)
        document.verifyDraftAssets(actor, photos.lockAssets(document.imageIds))
        val at = maxOf(Instant.now().truncatedTo(ChronoUnit.MILLIS), previous.updatedAt, preparations.timeFloor)
        val result = PublishResult(
            operationId = operation,
            receiptId = UUID.randomUUID(),
            draftId = draft,
            storyId = UUID.randomUUID(),
            revisionId = UUID.randomUUID(),
            ownerId = actor,
            publishedAt = at,
            sourceStoredVersion = expected,
            terminalStoredVersion = expected + 1,
            document = previous.document,
            publishing = options,
            replayed = false,
        )
        val contentHash = digest(
            sortedMapOf(
                "kind" to "written",
                "title" to document.title,
                "payload" to canonical,
                "presentation" to emptyMap<String, Any>(),
                "selection_schema_version" to 1,
                "personal_passage_enabled" to true,
            ),
        )
        val readingMinutes = (EDITING_WORD_SEPARATOR.split(body).size + 199) / 200
        publications.insertStory(result, contentHash, readingMinutes, document.references.size)
        photos.transfer(preparations, at)
        publications.finish(result, fingerprint, document.version)
        return result
    }

    /** 다른 초안이나 다른 내용에 이미 사용한 키를 현재 저장 상태와 무관하게 거절한다. */
    private fun matchesReceipt(actor: UUID, draft: UUID, operation: UUID, fingerprint: ByteArray): Boolean {
        val receipt = publications.receiptKey(actor, operation) ?: return false
        if (receipt.draftId != draft || !MessageDigest.isEqual(receipt.fingerprint, fingerprint)) publicationConflict("OPERATION_CONFLICT", RetryHint.NONE)
        return true
    }

    /** 정렬된 키와 보존된 배열·문자열을 SHA-256으로 계산한다. */
    private fun digest(value: Map<String, Any?>): ByteArray = MessageDigest.getInstance("SHA-256").digest(mapper.writeValueAsBytes(value))
}

/** 다른 발행 명령으로 확정된 본인 초안의 복구 위치를 반환한다. */
internal fun alreadyPublished(story: UUID): Nothing = throw ApiFailure(HttpStatus.CONFLICT, "DRAFT_ALREADY_PUBLISHED", "이미 발행된 초안이에요.", RetryHint.CHECK_OPERATION, existingStoryId = story)

/** 저장 원문을 담지 않고 현재 초안과 재확인 조건을 알린다. */
private fun publicationConflict(code: String, retry: RetryHint): Nothing = throw ApiFailure(HttpStatus.CONFLICT, code, "발행할 초안 상태를 확인해 주세요.", retry)

private const val SAFE_VERSION_MAX = 9007199254740991L
private val EDITING_WORD_SEPARATOR = Regex("[${EcmaText.WHITESPACE_CHARACTERS}]+")
