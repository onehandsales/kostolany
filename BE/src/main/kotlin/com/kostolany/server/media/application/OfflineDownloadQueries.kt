package com.kostolany.server.media.application

import com.kostolany.server.account.application.AccountAccess
import com.kostolany.server.assets.application.AssetReads
import com.kostolany.server.assets.application.OfflinePhoto
import com.kostolany.server.library.application.Lists
import com.kostolany.server.media.infrastructure.CheckedOfflineGrant
import com.kostolany.server.media.infrastructure.OfflineBundles
import com.kostolany.server.media.infrastructure.OfflineCursors
import com.kostolany.server.media.infrastructure.OfflineGrants
import com.kostolany.server.media.infrastructure.OfflineStoryClaims
import com.kostolany.server.membership.application.MembershipReads
import com.kostolany.server.membership.application.OfflineEntitlement
import com.kostolany.server.reading.application.ReadingQueries
import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.shared.api.RetryHint
import com.kostolany.server.shared.application.AccountMinuteQuota
import com.kostolany.server.shared.application.PageInput
import com.kostolany.server.shared.application.database
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.TransactionDefinition
import org.springframework.transaction.support.TransactionTemplate
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.util.UUID

private const val MANIFEST_BYTES = 2 * 1024 * 1024
private const val PACKAGE_BYTES = 8 * 1024 * 1024

/** 현재 다운로드 판단을 공유하는 소유자·목록·자격 시점이다. */
private class DownloadContext(val actor: UUID, val list: DownloadList, val entitlement: OfflineEntitlement, val asOf: Instant)

/** 거래 밖에서만 파일 서명을 수행할 수 있는 완전한 승인 원본이다. */
private class PackageApproval(val snapshot: DownloadSnapshot, val candidate: DownloadCandidate, val grant: CheckedOfflineGrant, val content: ContentPackage?, val bodyHash: String?) {
    val deadline: Instant = minOf(grant.expiresAt, snapshot.entitlement.endsAt)
}

/** 소유 원본의 읽기 경계를 조합하고 외부 서명 뒤 요청 전체를 다시 확인한다. */
@Service
internal class OfflineDownloadQueries(
    private val accounts: AccountAccess,
    private val lists: Lists,
    private val reading: ReadingQueries,
    private val assets: AssetReads,
    private val memberships: MembershipReads,
    private val bundles: OfflineBundles,
    private val grants: OfflineGrants,
    private val cursors: OfflineCursors,
    private val json: OfflineJson,
    private val clock: Clock,
    manager: PlatformTransactionManager,
) {
    private val read = TransactionTemplate(manager).apply {
        isReadOnly = true
        isolationLevel = TransactionDefinition.ISOLATION_REPEATABLE_READ
    }
    private val manifestQuota = AccountMinuteQuota(clock, 120, "잠시 후 목록을 다시 조회해 주세요.")
    private val packageQuota = AccountMinuteQuota(clock, 120, "잠시 후 다운로드 자료를 다시 조회해 주세요.")

    /** 전체 목록의 일관성을 확인하면서 반환할 페이지의 본문 해시만 계산한다. */
    fun manifest(subject: UUID, listId: UUID, knownVersion: Long?, input: PageInput): DownloadManifest {
        val (manifest, expiresAt) = inSnapshot {
            val context = context(subject, listId, manifestQuota)
            val expiresAt = Instant.ofEpochSecond(context.entitlement.endsAt.epochSecond)
            requireManifestWindow(expiresAt, context.asOf)
            if (knownVersion != null && knownVersion != context.list.version) changedDownloadList()
            val snapshot = snapshot(context)
            val offset = cursors.offset(input, snapshot)
            val token = grants.issue(snapshot, context.asOf, expiresAt)
            val base = DownloadManifest(1, context.actor, context.list, snapshot.id, context.asOf, emptyList(), snapshot.candidates.size, null, token)
            val page = manifestItems(snapshot, offset, input.limit, MANIFEST_BYTES - json.size(base) - 2048)
            val next = if (offset + page.size < snapshot.candidates.size) cursors.issue(input, snapshot, snapshot.candidates[offset + page.lastIndex]) else null
            base.copy(items = page, nextCursor = next) to expiresAt
        }
        requireManifestWindow(expiresAt, clock.instant())
        return manifest
    }

    /** 스냅샷 조회를 시작할 때와 마친 뒤에 초 단위 grant의 유효 기간을 보장한다. */
    private fun requireManifestWindow(expiresAt: Instant, now: Instant) {
        if (expiresAt <= now) {
            throw ApiFailure(HttpStatus.FORBIDDEN, "MEMBERSHIP_REQUIRED", "다운로드하려면 유효한 멤버십 기간이 필요해요.")
        }
    }

    /** 승인한 모든 파일을 받을 수 있고 최신 원본이 일치할 때만 자료를 반환한다. */
    fun download(subject: UUID, request: DownloadRequest): DownloadPackage {
        val first = inSnapshot { approve(subject, request, true) }
        val body = checkNotNull(first.content)
        val hash = checkNotNull(first.bodyHash)
        val files = deliverFiles(first)
        val latest = inSnapshot { approve(subject, request, false) }
        for (file in files) {
            val id = file.asset.assetId ?: continue
            if (first.snapshot.photos[id]?.sameFile(latest.snapshot.photos[id]) != true) changedDownloadList()
            val expiry = checkNotNull(file.expiresAt)
            if (expiry <= clock.instant() || expiry > latest.deadline) unavailableDownloadAssets()
        }
        val token = grants.issue(
            latest.snapshot,
            clock.instant(),
            latest.deadline,
            OfflineStoryClaims(request.storyId, request.incarnationId, request.contentVersion, hash, json.hash(latest.candidate.assets)),
        )
        val response = DownloadPackage(1, latest.snapshot.actor, request.listId, request.snapshotId, request.incarnationId, request.storyId, request.contentVersion, body, hash, files, token)
        if (json.size(response) > PACKAGE_BYTES) oversizedDownload()
        return response
    }

    /** 본인 현재 목록을 먼저 증명하고 공개 목록의 타인 다운로드도 제한한다. */
    private fun context(subject: UUID, listId: UUID, quota: AccountMinuteQuota?): DownloadContext {
        val actor = accounts.require(subject).id
        quota?.acquire(actor)
        val list = lists.find(listId)?.takeIf {
            it.ownerUser == actor && it.deletedAt == null && it.kind in setOf("reading", "custom")
        } ?: throw ApiFailure(HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND", "목록을 찾을 수 없어요.")
        val asOf = Instant.ofEpochMilli(clock.millis())
        val entitlement = memberships.offlineEntitlement(actor, asOf)
        val dto = DownloadList(list.id, list.version, list.compositionVersion, list.publicEpoch, checkNotNull(list.name), checkNotNull(list.description), list.visibility == "private")
        return DownloadContext(actor, dto, entitlement, asOf)
    }

    /** 충돌 감지에는 전체 소속과 작은 표시·파일 원본만 사용한다. */
    private fun snapshot(context: DownloadContext): DownloadSnapshot {
        val items = lists.offlineItems(context.list.id)
        if (items.isEmpty()) throw ApiFailure(HttpStatus.CONFLICT, "EMPTY_COLLECTION", "다운로드할 글이 없어요.", RetryHint.RELOAD)
        val stories = reading.offlineSources(context.actor, items.map { it.storyId }.toSet())
        val photos = assets.offlinePhotos(stories.values.flatMap { it.assetIds() }.toSet())
        val candidates = items.map { item ->
            val source = stories[item.storyId]
            val downloadAssets = source?.let { story ->
                story.assetIds().sortedBy(UUID::toString).map { id ->
                    val photo = photos[id] ?: unavailableDownloadAssets()
                    val purpose = if (id == story.author.photoAssetId) "profile" else "editor"
                    if (!photo.matchesReference(story.author.id, purpose) || (purpose == "profile" && story.references.any { it.assetId == id })) unavailableDownloadAssets()
                    photoAsset(photo)
                } +
                    story.bundles.map(bundles::asset)
            }.orEmpty()
            DownloadCandidate(item, source, downloadAssets)
        }
        val evidence = candidates.map { candidate ->
            val item = candidate.item
            listOf(item.storyId, item.incarnation, item.position, item.version, item.noteHash, candidate.status, candidate.source, candidate.assets)
        }
        val id = json.hash(listOf("offline-snapshot-v1", context.actor, context.list, evidence))
        return DownloadSnapshot(context.actor, context.list, context.entitlement, context.asOf, id, candidates, photos)
    }

    /** 본문은 소량씩만 읽고 한도 안에서 완전한 항목과 다음 위치를 반환한다. */
    private fun manifestItems(snapshot: DownloadSnapshot, offset: Int, limit: Int, budget: Int): List<ManifestItem> {
        val result = ArrayList<ManifestItem>(limit)
        var left = budget
        for (batch in snapshot.candidates.asSequence().drop(offset).take(limit).chunked(8)) {
            val contents = reading.offlineBodies(batch.mapNotNull { it.source }.associateBy { it.card.id })
            val notes = lists.offlineNotes(snapshot.list.id, contents.keys)
            for (candidate in batch) {
                val item = candidate.item
                val body = contents[item.storyId]?.let(::ContentPackage)
                val row = ManifestItem(item.storyId, item.incarnation, item.position, notes[item.storyId], body?.story?.contentVersion, candidate.status, body?.let(json::hash), candidate.assets)
                left -= json.size(row) + 1
                if (left < 0) {
                    if (result.isEmpty()) oversizedDownload()
                    return result
                }
                result.add(row)
            }
        }
        return result
    }

    /** 접근·소속·현재 버전과 서명 범위를 대조하고 요청 본문만 조회한다. */
    private fun approve(subject: UUID, request: DownloadRequest, includeBody: Boolean): PackageApproval {
        val context = context(subject, request.listId, packageQuota.takeIf { includeBody })
        val grant = grants.verify(context.actor, request, context.asOf)
        val snapshot = snapshot(context)
        val candidate = snapshot.candidates.firstOrNull { it.item.storyId == request.storyId }
        if (candidate == null) {
            if (snapshot.id != request.snapshotId) changedDownloadList()
            throw ApiFailure(HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND", "목록에 있는 글을 찾을 수 없어요.")
        }
        val source = candidate.source ?: throw ApiFailure(HttpStatus.FORBIDDEN, "STORY_ACCESS_DENIED", "이 글에 접근할 수 없어요.")
        if (candidate.item.incarnation != request.incarnationId) changedDownloadList()
        if (source.card.contentVersion() != request.contentVersion) throw ApiFailure(HttpStatus.CONFLICT, "CONTENT_CHANGED", "본문이 변경되어 다시 조회해 주세요.", RetryHint.RELOAD)
        if (candidate.status == "rightsUnverified") throw ApiFailure(HttpStatus.CONFLICT, "ASSET_OFFLINE_RIGHTS_UNVERIFIED", "일부 사진의 오프라인 보관 조건을 확인해야 해요.")
        if (snapshot.id != request.snapshotId || grant.listVersion != snapshot.list.version) changedDownloadList()
        if (grant.entitlementVersion != context.entitlement.version) invalidOfflineGrant()
        val body = if (includeBody) ContentPackage(reading.offlineBodies(mapOf(request.storyId to source)).getValue(request.storyId)) else null
        return PackageApproval(snapshot, candidate, grant, body, body?.let(json::hash))
    }

    /** 파일 하나라도 거절되면 받은 주소의 일부도 응답에 포함하지 않는다. */
    private fun deliverFiles(approval: PackageApproval): List<FileDelivery> {
        val timer = System.nanoTime()
        return approval.candidate.assets.map { asset ->
            val id = asset.assetId
            if (id == null) {
                FileDelivery(asset, null, null)
            } else {
                val remaining = Duration.ofSeconds(10).minusNanos(System.nanoTime() - timer)
                if (remaining.isZero || remaining.isNegative) unavailableDownloadAssets()
                val grant = try {
                    assets.signOffline(approval.snapshot.photos.getValue(id), approval.deadline, remaining)
                } catch (_: ApiFailure) {
                    unavailableDownloadAssets()
                }
                FileDelivery(asset, grant.url, checkNotNull(grant.expiresAt))
            }
        }
    }

    /** 영속 권리 확인 전에는 Unsplash에서 파일 전달을 승인하지 않는다. */
    private fun photoAsset(photo: OfflinePhoto): DownloadAsset {
        val data = photo.metadata
        if (data.origin == "unsplash") {
            val attribution = data.attribution ?: unavailableDownloadAssets()
            return DownloadAsset(
                data.assetId, null, data.version, "unsplash", data.byteSize, data.sha256, data.mimeType,
                DownloadAttribution(data.credit, attribution.photographerUrl, attribution.providerUrl), "providerConfirmationRequired", null,
            )
        }
        if (data.origin !in setOf("camera", "library") || data.byteSize == null || data.byteSize <= 0 ||
            data.sha256?.let(offlineHashPattern::matches) != true || data.mimeType !in setOf("image/jpeg", "image/png", "image/webp")
        ) {
            unavailableDownloadAssets()
        }
        return DownloadAsset(data.assetId, null, data.version, "local", data.byteSize, data.sha256, data.mimeType, null, "eligible", null)
    }

    /** 각 스냅샷의 계정·목록·자격·콘텐츠 조회를 하나의 반복 가능한 읽기로 묶는다. */
    private fun <T : Any> inSnapshot(action: () -> T): T = database(false) { checkNotNull(read.execute { action() }) }
}
