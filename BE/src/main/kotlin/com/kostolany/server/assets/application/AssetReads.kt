package com.kostolany.server.assets.application

import com.kostolany.server.assets.infrastructure.AssetPreparationRepository
import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.shared.api.RetryHint
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import java.time.Duration
import java.time.Instant
import java.util.UUID

/** 확인한 자산의 공개 metadata와 읽기 권한만 반환한다. */
data class AssetAccessResult(val asset: PreparedAssetMetadata, val access: AssetReadCapability)

/** 자격이 담긴 주소를 보유하고 외부 URL에는 만료 시각을 두지 않는다. */
class AssetReadCapability(val kind: String, val url: String, val expiresAt: Instant?)

/** 현재 자산과 서버가 사용할 원본 위치를 한 조회에서 읽는다. */
internal data class AssetReadTarget(val metadata: PreparedAssetMetadata, val objectLocation: PhotoObject?, val externalUrl: String?, val owner: UUID)

/** 미준비와 정리 중 상태도 위치 정보 없이 구분할 수 있는 원본이다. */
internal data class AssetReadRecord(val state: String, val ready: AssetReadTarget?)

/** 검증된 공개 metadata와 외부 호출에만 쓰는 비공개 저장 위치를 결속한다. */
class OfflinePhoto internal constructor(val metadata: PreparedAssetMetadata, internal val location: PhotoObject?, private val owner: UUID) {
    /** 현재 글 또는 프로필에 허용된 소유자와 파일 목적을 대조한다. */
    fun matchesReference(actor: UUID, purpose: String): Boolean = owner == actor && metadata.purpose == purpose

    /** 외부 호출 이후 같은 객체와 검증 원본에 대한 승인인지 확인한다. */
    fun sameFile(latest: OfflinePhoto?): Boolean = latest != null && metadata == latest.metadata && location == latest.location && owner == latest.owner
}

/** 승인된 final 객체의 읽기 서명만 발급하는 공급자 경계다. */
internal interface AssetReadSigner {
    /** 읽기 대상이 서버의 비공개 final 버킷과 객체 형식에 맞는지 확인한다. */
    fun isFinalPhotoObject(target: PhotoObject): Boolean

    /** 지정된 객체 하나의 제한된 읽기 권한을 돌려준다. */
    fun signRead(target: PhotoObject, deadline: Instant? = null, budget: Duration = Duration.ofSeconds(10)): AssetReadCapability
}

/** 자산 원본의 상태와 버전을 확인하고 로컬 서명과 외부 참조를 조합한다. */
@Service
class AssetReads internal constructor(private val repository: AssetPreparationRepository, private val signer: AssetReadSigner) {
    /** 본문 접근을 확인한 조율 서비스에만 현재 ready 파일 원본을 일괄 제공한다. */
    fun offlinePhotos(ids: Set<UUID>): Map<UUID, OfflinePhoto> = repository.readTargets(ids).mapNotNull { (id, record) ->
        val target = record.ready ?: return@mapNotNull null
        val photo = OfflinePhoto(target.metadata, target.objectLocation, target.owner)
        if (photo.metadata.origin == "unsplash" || offlineLocation(photo) != null) id to photo else null
    }.toMap()

    /** 검증 해시와 연결된 비공개 final 객체 하나만 자격 종료 시각 안에서 서명한다. */
    fun signOffline(photo: OfflinePhoto, deadline: Instant, budget: Duration): AssetReadCapability {
        val location = offlineLocation(photo) ?: assetReadProviderFailure()
        return signer.signRead(location, deadline, budget)
    }

    /** 조합 단계부터 저장 위치와 파일 해시·MIME가 함께 검증된 객체만 승인한다. */
    private fun offlineLocation(photo: OfflinePhoto): PhotoObject? {
        val location = photo.location ?: return null
        val extension = when (photo.metadata.mimeType) {
            "image/jpeg" -> "jpg"
            "image/png" -> "png"
            "image/webp" -> "webp"
            else -> return null
        }
        return location.takeIf { signer.isFinalPhotoObject(it) && it.path.substringAfterLast('/') == "${photo.metadata.sha256}.$extension" }
    }

    /** 본인의 준비가 현재 가리키는 자산인지 확인한다. */
    fun preparationContains(actor: UUID, preparation: UUID, asset: UUID): Boolean = repository.preparationContains(actor, preparation, asset)

    /** 접근 가능한 부모에서 참조를 확인한 뒤 자산의 신원과 상태를 검사한다. */
    internal fun target(id: UUID, expectedVersion: Long?): AssetReadTarget {
        val record = repository.readTarget(id) ?: assetReadNotFound()
        if (record.state in setOf("deleting", "deleted")) assetReadNotFound()
        val target = record.ready ?: assetReadNotReady()
        if (expectedVersion != null && target.metadata.version != expectedVersion) assetReadVersionChanged()
        return target
    }

    /** 서버에 보존한 외부 사진 주소는 공식 이미지 호스트의 HTTPS로 제한한다. */
    internal fun grant(target: AssetReadTarget): AssetReadCapability {
        target.objectLocation?.let { return signer.signRead(it) }
        val value = target.externalUrl ?: invalidStoredAssetMetadata()
        if (unsplashHttpsAddress(value, UNSPLASH_IMAGE_HOSTS)?.rawPath.orEmpty().length <= 1) invalidStoredAssetMetadata()
        return AssetReadCapability("external", value, null)
    }
}

/** 접근할 수 없는 참조와 더 이상 제공할 수 없는 자산을 같은 오류로 표현한다. */
internal fun assetReadNotFound(): Nothing = throw ApiFailure(HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND", "사진을 찾을 수 없어요.")

/** 현재 참조의 사진 버전이 달라지면 다시 조회하도록 안내한다. */
internal fun assetReadVersionChanged(): Nothing = throw ApiFailure(HttpStatus.CONFLICT, "ASSET_VERSION_CHANGED", "사진이 변경되어 다시 조회해 주세요.", RetryHint.RELOAD)

/** 준비를 기다리는 동안 파일 위치를 노출하지 않는다. */
internal fun assetReadNotReady(): Nothing = throw ApiFailure(HttpStatus.CONFLICT, "ASSET_NOT_READY", "사진이 아직 준비되지 않았어요.", RetryHint.LATER)

/** 일관되지 않은 저장 metadata의 주소와 원문을 응답에서 제외한다. */
internal fun invalidStoredAssetMetadata(): Nothing = throw ApiFailure(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR", "사진 정보를 확인할 수 없어요.")

/** 읽기 발급 장애는 요청을 나중에 재시도하도록 안내하고 공급자 원문을 버린다. */
internal fun assetReadProviderFailure(retryAfter: Long? = null): Nothing = throw ApiFailure(HttpStatus.SERVICE_UNAVAILABLE, "PROVIDER_UNAVAILABLE", "사진 읽기 권한을 발급할 수 없어요.", RetryHint.LATER, retryAfterSeconds = retryAfter)
