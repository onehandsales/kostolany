package com.kostolany.server.media.application

import com.kostolany.server.assets.application.OfflinePhoto
import com.kostolany.server.library.application.OfflineListItem
import com.kostolany.server.membership.application.OfflineEntitlement
import com.kostolany.server.reading.application.OfflineStorySource
import com.kostolany.server.reading.application.StoryRead
import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.shared.api.RetryHint
import org.springframework.http.HttpStatus
import java.time.Instant
import java.util.UUID

/** 목록과 현재 구성 버전을 같은 승인 범위로 전달한다. */
internal data class DownloadList(val id: UUID, val version: Long, val compositionVersion: Long, val publicEpoch: Long, val name: String, val description: String, val isPrivate: Boolean)

/** 오프라인 자료에 필요한 원래 사진 출처 표시다. */
internal data class DownloadAttribution(val text: String, val photographerUrl: String?, val providerUrl: String?)

/** 원본 파일의 확인 근거와 오프라인 권리 상태다. */
internal data class DownloadAsset(
    val assetId: UUID?,
    val bundleKey: String?,
    val version: Long,
    val origin: String,
    val byteLength: Long?,
    val sha256: String?,
    val mimeType: String?,
    val attribution: DownloadAttribution?,
    val offlineDisposition: String,
    val evidenceRef: String?,
)

/** 한 목록 소속의 현재 표현과 전달할 수 있는 범위다. */
internal data class ManifestItem(val storyId: UUID, val incarnationId: UUID, val position: Int, val note: String?, val contentVersion: String?, val status: String, val bodyHash: String?, val assets: List<DownloadAsset>)

/** 모든 페이지를 같은 목록 스냅샷과 서명된 자격에 결속한다. */
internal data class DownloadManifest(val schemaVersion: Int, val userId: UUID, val list: DownloadList, val snapshotId: String, val issuedAt: Instant, val items: List<ManifestItem>, val totalItems: Int, val nextCursor: String?, val offlineGrant: String)

/** 기존 Story 응답을 기기에서 확인할 해시 범위로 묶는다. */
internal data class ContentPackage(val story: StoryRead)

/** 동일 bundle 자료 또는 현재 승인된 비공개 파일 하나의 전달 정보다. */
internal data class FileDelivery(val asset: DownloadAsset, val url: String?, val expiresAt: Instant?)

/** 현재 소속과 본문 및 전체 파일 집합의 다운로드 응답이다. */
internal data class DownloadPackage(
    val schemaVersion: Int,
    val userId: UUID,
    val listId: UUID,
    val snapshotId: String,
    val incarnationId: UUID,
    val storyId: UUID,
    val contentVersion: String,
    val body: ContentPackage,
    val bodyHash: String,
    val files: List<FileDelivery>,
    val offlineGrant: String,
)

/** 일반 로그인에 추가로 확인할 목록·소속·버전·manifest 증명이다. */
internal class DownloadRequest(val listId: UUID, val storyId: UUID, val snapshotId: String, val incarnationId: UUID, val contentVersion: String, val grant: String)

/** 전체 fingerprint에 사용하는 현재 소속과 검증된 접근 및 파일 원본이다. */
internal data class DownloadCandidate(val item: OfflineListItem, val source: OfflineStorySource?, val assets: List<DownloadAsset>) {
    val status = when {
        source == null -> "unavailable"
        assets.any { it.offlineDisposition == "providerConfirmationRequired" } -> "rightsUnverified"
        else -> "eligible"
    }
}

/** 현재 소유·자격과 전체 후보를 한 읽기 거래에서 확정한 결과다. */
internal class DownloadSnapshot(
    val actor: UUID,
    val list: DownloadList,
    val entitlement: OfflineEntitlement,
    val asOf: Instant,
    val id: String,
    val candidates: List<DownloadCandidate>,
    val photos: Map<UUID, OfflinePhoto>,
)

/** 본문에 필요한 파일 metadata나 전달 권한을 확보하지 못한 경우다. */
internal fun unavailableDownloadAssets(): Nothing = throw ApiFailure(HttpStatus.SERVICE_UNAVAILABLE, "ASSET_METADATA_UNAVAILABLE", "다운로드 파일 자료를 확인할 수 없어요.", RetryHint.LATER)

/** 목록의 현재 원본으로 다시 시작하도록 안내한다. */
internal fun changedDownloadList(): Nothing = throw ApiFailure(HttpStatus.CONFLICT, "COLLECTION_CHANGED", "목록이 변경되어 다시 조회해 주세요.", RetryHint.RELOAD)

/** 오프라인 증명 원문을 그대로 반환하거나 기록하지 않는다. */
internal fun invalidOfflineGrant(): Nothing = throw ApiFailure(HttpStatus.CONFLICT, "OFFLINE_GRANT_INVALID", "다운로드 권한을 다시 확인해 주세요.", RetryHint.RELOAD)

/** 자료 완전성을 유지하며 응답 한도를 넘긴 경우다. */
internal fun oversizedDownload(): Nothing = throw ApiFailure(HttpStatus.PAYLOAD_TOO_LARGE, "PAYLOAD_TOO_LARGE", "다운로드 자료가 응답 한도를 넘었어요.")
