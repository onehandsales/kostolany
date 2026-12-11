package com.kostolany.server.content.application

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import com.kostolany.server.account.application.AccountAccess
import com.kostolany.server.account.application.PublicProfiles
import com.kostolany.server.assets.application.DraftPhotoReferences
import com.kostolany.server.assets.application.ReadingAsset
import com.kostolany.server.catalog.application.CatalogQuery
import com.kostolany.server.catalog.application.Target
import com.kostolany.server.content.infrastructure.DraftReceipt
import com.kostolany.server.content.infrastructure.DraftRepository
import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.shared.api.RetryHint
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.security.MessageDigest
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.UUID

/** 최초 적용 버전과 현재 초안 상태를 함께 제공한다. */
data class DraftSaveResult(val operationId: UUID, val appliedStoredVersion: Long, val replayed: Boolean, val current: DraftState)

/** 본인 초안의 전체 문서와 확정 참조를 한 거래에서 저장한다. */
@Service
class DraftCommands(
    private val accounts: AccountAccess,
    private val drafts: DraftRepository,
    private val catalog: CatalogQuery,
    private val photos: DraftPhotoReferences,
    private val profiles: PublicProfiles,
    private val mapper: ObjectMapper,
) {
    /** 형식과 소유권 검사 뒤 명령 지문을 확인하고 새 명령만 확정한다. */
    @Transactional
    fun save(subject: UUID, id: UUID, operation: UUID, expected: Long, node: JsonNode, options: DraftPublishing): DraftSaveResult {
        val actor = accounts.require(subject).id
        if (expected < 0) draftValidation("/expectedStoredVersion", "INVALID_VALUE")
        if (options.topicIds.size > 5 || options.topicIds.distinct().size != options.topicIds.size) draftValidation("/publishing/topicIds", "INVALID_VALUE")
        val document = parseDraftDocument(node)
        val fingerprint = fingerprint(actor, id, expected, node, options)
        checkOwner(actor, id)
        matchingReceipt(actor, id, operation, fingerprint)

        check(accounts.require(subject, lock = true).id == actor)
        val previous = if (drafts.lock(actor, id)) drafts.verifiedCurrent(actor, id) else null
        if (previous == null) checkOwner(actor, id)
        matchingReceipt(actor, id, operation, fingerprint)?.let { receipt ->
            return DraftSaveResult(operation, receipt.version, true, previous ?: draftNotFound())
        }
        if (previous is PublishedDraft) draftConflict("DRAFT_ALREADY_PUBLISHED", RetryHint.CHECK_OPERATION)
        val editable = previous as EditableDraft?
        val oldDocument = editable?.let { DraftDocument(it.document) }
        if ((editable?.storedVersion ?: 0) != expected) draftConflict("VERSION_CONFLICT", RetryHint.RELOAD)
        if (expected == 9007199254740991L) draftConflict("VERSION_EXHAUSTED", RetryHint.NONE)
        if (oldDocument != null && document.version <= oldDocument.version) draftConflict("DOCUMENT_VERSION_CONFLICT", RetryHint.RELOAD)
        if (editable == null && document.empty() && options == DraftPublishing(emptyList(), null, false)) {
            draftValidation("/document", "EMPTY", "EMPTY_NEW_DRAFT")
        }

        val payload = mapper.writeValueAsString(node)
        if (!drafts.fitsDocument(payload)) throw ApiFailure(HttpStatus.PAYLOAD_TOO_LARGE, "PAYLOAD_TOO_LARGE", "초안이 너무 커요.")
        val reservedAt = Instant.now().truncatedTo(ChronoUnit.MILLIS)
        if (editable == null && !drafts.create(actor, id, payload, document.version, options.unlisted, reservedAt)) {
            checkOwner(actor, id)
            draftConflict("VERSION_CONFLICT", RetryHint.RELOAD)
        }
        val protections = photos.lockPreparations(actor, document.imageIds)
        verifyCatalog(actor, options)
        val lockedAssets = photos.lockAssets(document.imageIds + oldDocument?.imageIds.orEmpty())
        verifyAssets(actor, document, lockedAssets)
        verifyMentions(document.mentions, oldDocument?.mentions.orEmpty())
        val at = maxOf(Instant.now().truncatedTo(ChronoUnit.MILLIS), editable?.updatedAt ?: reservedAt, protections.timeFloor)
        if (editable == null) {
            if (options.publicationId != null || at != reservedAt) drafts.finishCreation(id, options.publicationId, at)
        } else {
            drafts.update(id, expected, payload, document.version, options, at)
        }
        drafts.replaceRelations(id, options.topicIds, document.references)
        photos.transfer(protections, at)
        drafts.record(actor, id, operation, fingerprint, expected + 1, at)
        return DraftSaveResult(operation, expected + 1, false, drafts.verifiedCurrent(actor, id))
    }

    /** 타인의 초안은 요청의 버전이나 receipt에 관계없이 부재와 같은 경계를 적용한다. */
    private fun checkOwner(actor: UUID, id: UUID) {
        if (drafts.owner(id)?.let { it != actor } == true) draftNotFound()
    }

    /** 완료된 지문을 새 명령으로 덮지 않고 동일한 대상인지 확인한다. */
    private fun matchingReceipt(actor: UUID, id: UUID, operation: UUID, fingerprint: ByteArray): DraftReceipt? {
        val receipt = drafts.receipt(actor, operation) ?: return null
        if (receipt.target != id || !MessageDigest.isEqual(receipt.fingerprint, fingerprint)) draftConflict("OPERATION_CONFLICT", RetryHint.NONE)
        return receipt
    }

    /** 선택 토픽과 출판물의 현재 상태를 같은 잠금 순서 아래 확인한다. */
    private fun verifyCatalog(actor: UUID, options: DraftPublishing) {
        val topics = options.topicIds.map { Target("topic", it) }.toSet()
        val publication = options.publicationId?.let { Target("publication", it) }
        catalog.lock(topics + listOfNotNull(publication))
        if (catalog.targets(topics).values.count { it.active } != topics.size) {
            draftValidation("/publishing/topicIds", "INVALID_TOPIC", "INVALID_TOPIC")
        }
        if (publication != null && !catalog.lockPublicationAccess(actor, publication.id)) draftConflict("PUBLICATION_NOT_ALLOWED", RetryHint.RELOAD)
    }

    /** 잠근 새 사진이 현재 작성자와 문서의 메타데이터에 대응하는지 확인한다. */
    private fun verifyAssets(actor: UUID, document: DraftDocument, locked: Map<UUID, ReadingAsset>) {
        document.images.forEachIndexed { index, image ->
            val ready = locked[image.reference.asset]
            if (ready == null || ready.uploaderId != actor || ready.purpose != "editor" || ready.state != "ready") {
                draftConflict("ASSET_NOT_ATTACHABLE", RetryHint.RELOAD)
            }
            if (ready.origin != image.source || ready.width.toLong() != image.width || ready.height.toLong() != image.height || ready.credit != image.credit) {
                draftValidation("/document/images/$index", "METADATA_MISMATCH", "INVALID_ASSET_METADATA")
            }
        }
    }

    /** 현재 공개 프로필 또는 이전 문서의 동일한 표시를 재사용할 수 있다. */
    private fun verifyMentions(mentions: List<DraftMention>, old: List<DraftMention>) {
        val current = profiles.read(mentions.map { it.writer }.toSet())
        val previous = old.toSet()
        mentions.forEachIndexed { index, mention ->
            val profile = current[mention.writer]
            val handle = profile?.metadata?.get("handle")?.textValue() ?: mention.writer.toString()
            if (profile == null || (mention !in previous && (profile.name != mention.name || handle != mention.handle))) {
                draftValidation("/document/mentions/$index/target", "PROFILE_CHANGED", "MENTION_TARGET_CHANGED")
            }
        }
    }

    /** 문서 키 순서를 정규화하지만 배열과 문자열의 원문 순서는 보존한다. */
    private fun fingerprint(actor: UUID, id: UUID, expected: Long, node: JsonNode, options: DraftPublishing): ByteArray {
        val value = sortedMapOf(
            "actor" to actor.toString(),
            "commandKind" to "content.draft.save",
            "target" to id.toString(),
            "expectedStoredVersion" to expected,
            "document" to canonical(node),
            "publishing" to sortedMapOf(
                "topicIds" to options.topicIds.map(UUID::toString),
                "publicationId" to options.publicationId?.toString(),
                "unlisted" to options.unlisted,
            ),
        )
        return MessageDigest.getInstance("SHA-256").digest(mapper.writeValueAsBytes(value))
    }

    /** 문서 검사에서 허용한 값만 지문 입력으로 옮긴다. */
    private fun canonical(node: JsonNode): Any = when {
        node.isObject -> node.properties().asSequence().associate { it.key to canonical(it.value) }.toSortedMap()
        node.isArray -> node.map(::canonical)
        node.isIntegralNumber -> node.longValue()
        else -> checkNotNull(node.textValue())
    }
}

/** 쓰기 충돌에 원본 문서를 붙이지 않고 복구 방식만 제공한다. */
private fun draftConflict(code: String, retry: RetryHint): Nothing = throw ApiFailure(HttpStatus.CONFLICT, code, "초안 저장 상태를 확인해 주세요.", retry)
