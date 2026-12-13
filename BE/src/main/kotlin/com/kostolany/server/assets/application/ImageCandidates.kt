package com.kostolany.server.assets.application

import com.kostolany.server.assets.infrastructure.UnsplashCapabilities
import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.shared.api.RetryHint
import com.kostolany.server.shared.application.AccountMinuteQuota
import com.kostolany.server.shared.application.PageInput
import com.kostolany.server.shared.application.database
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Component
import org.springframework.stereotype.Service
import java.net.URI
import java.net.URISyntaxException
import java.time.Clock
import java.time.Instant
import java.time.format.DateTimeFormatterBuilder
import java.time.temporal.ChronoUnit
import java.util.UUID

internal val UNSPLASH_IMAGE_HOSTS = setOf("images.unsplash.com", "plus.unsplash.com")
internal val UNSPLASH_ATTRIBUTION_HOSTS = setOf("unsplash.com")

/** 검색 응답과 저장된 사진에 같은 Unsplash HTTPS 주소 경계를 사용한다. */
internal fun unsplashHttpsAddress(value: String, hosts: Set<String>): URI? {
    if (value.length > 4096) return null
    val uri = try {
        URI(value)
    } catch (_: URISyntaxException) {
        return null
    }
    return uri.takeIf {
        it.toASCIIString() == value && it.scheme == "https" && it.host?.lowercase() in hosts &&
            it.rawUserInfo == null && it.port in setOf(-1, 443) && it.rawFragment == null
    }
}

/** 미리보기와 실제 사용에 필요한 사진가 및 Unsplash 출처를 전달한다. */
data class AssetAttribution(val photographerName: String, val photographerUrl: String, val providerName: String, val providerUrl: String)

/** 선택 전 검증한 공급자 메타데이터이며 앱의 Asset 식별자를 만들지 않는다. */
data class UnsplashPhoto(
    val providerAssetId: String,
    val previewUrl: String,
    val width: Long,
    val height: Long,
    val description: String,
    val credit: String,
    val attribution: AssetAttribution,
    val downloadLocation: String,
)

/** 공급자의 순서와 다음 페이지 신호를 그대로 조율 계층에 제공한다. */
data class UnsplashPhotoPage(val photos: List<UnsplashPhoto>, val hasNext: Boolean)

/** 검색과 목록에 필요한 읽기만 제공하며 사진 바이트나 사용 기록을 요청하지 않는다. */
interface UnsplashPhotos {
    /** 정규화된 검색어와 페이지로 검증된 공급자 후보를 조회한다. */
    fun page(query: String, number: Int, limit: Int): UnsplashPhotoPage
}

/** account 소유 모듈에서 확인한 본인 AppUser ID만 사진 조회에 전달한다. */
interface AssetActorAccess {
    /** 검증된 Auth subject로 초기화된 계정의 식별자를 반환한다. */
    fun require(subject: UUID, lock: Boolean = false): UUID

    /** 백그라운드 작업이 이미 저장된 행위자의 잠금을 획득한다. */
    fun lockActor(actor: UUID): Boolean
}

/** 편집기 후보 응답은 공개 표시와 한시적 선택 권한을 전달한다. */
data class ImageCandidate(
    val provider: String,
    val providerAssetId: String,
    val previewUrl: String,
    val width: Long,
    val height: Long,
    val description: String,
    val credit: String,
    val attribution: AssetAttribution,
    val selectionToken: String,
    val selectionExpiresAt: String,
)

/** 외부 후보의 순서를 보존하고 이어서 읽을 위치만 노출한다. */
data class ImageCandidatesPage(val items: List<ImageCandidate>, val nextCursor: String?)

/** 인증된 계정 조회를 끝낸 뒤 사진 공급자와 통신하고 한시적 선택 권한을 발급한다. */
@Service
class ImageCandidates(private val accounts: AssetActorAccess, private val photos: UnsplashPhotos, private val capabilities: UnsplashCapabilities, private val limit: ImageCandidateRateLimit, private val clock: Clock) {
    private val timeFormat = DateTimeFormatterBuilder().appendInstant(3).toFormatter()

    /** 외부 호출 전에 계정과 커서를 검증하고 공급자 결과 순서로 페이지를 만든다. */
    fun read(subject: UUID, query: String, input: PageInput): ImageCandidatesPage {
        val actor = database(false) { accounts.require(subject) }
        val number = capabilities.page(input.cursor, actor, query, input.limit)
        limit.acquire(actor)
        val source = photos.page(query, number, input.limit)
        val expiresAt = clock.instant().truncatedTo(ChronoUnit.MILLIS).plusSeconds(600)
        val expiry = timeFormat.format(expiresAt)
        val items = source.photos.map { photo ->
            val token = capabilities.selection(actor, photo, expiresAt)
            ImageCandidate("unsplash", photo.providerAssetId, photo.previewUrl, photo.width, photo.height, photo.description, photo.credit, photo.attribution, token, expiry)
        }
        val next = if (source.hasNext && number < Int.MAX_VALUE) capabilities.next(actor, query, input.limit, number + 1) else null
        return ImageCandidatesPage(items, next)
    }
}

/** 현재 애플리케이션 인스턴스에서 계정별 사진 공급자 호출을 분당 30회로 제한한다. */
@Component
class ImageCandidateRateLimit(private val clock: Clock) {
    private val quota = AccountMinuteQuota(clock, 30, "잠시 후 사진을 다시 검색해 주세요.")

    /** 사진 후보의 계정별 호출 예산을 차감한다. */
    fun acquire(actor: UUID) = quota.acquire(actor)
}

/** 공급자 원문을 포함하지 않고 검증을 통과하지 못한 외부 결과를 거절한다. */
internal fun invalidImageProviderResponse(): Nothing = throw ApiFailure(HttpStatus.BAD_GATEWAY, "PROVIDER_RESPONSE_INVALID", "사진 검색 응답을 확인할 수 없어요.", RetryHint.LATER)

/** 앱 또는 공급자가 지정한 다음 호출 가능 시점을 초 단위로 안내한다. */
internal fun imageProviderRateLimited(seconds: Long): Nothing = throw ApiFailure(HttpStatus.TOO_MANY_REQUESTS, "RATE_LIMITED", "잠시 후 사진을 다시 검색해 주세요.", RetryHint.LATER, retryAfterSeconds = seconds)
