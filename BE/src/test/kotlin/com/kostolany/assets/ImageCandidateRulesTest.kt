package com.kostolany.assets

import com.fasterxml.jackson.databind.json.JsonMapper
import com.kostolany.server.assets.application.AssetAttribution
import com.kostolany.server.assets.application.ImageCandidateRateLimit
import com.kostolany.server.assets.application.UnsplashPhoto
import com.kostolany.server.assets.application.uploadExpiry
import com.kostolany.server.assets.infrastructure.UnsplashCapabilities
import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.shared.application.PageInput
import com.kostolany.server.shared.infrastructure.PaginationProperties
import com.kostolany.server.shared.infrastructure.SnapshotPages
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import java.security.SecureRandom
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Base64
import java.util.UUID
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/** 선택 토큰의 정확한 만료와 기존 커서의 서명 호환성을 검증한다. */
class ImageCandidateRulesTest {
    private val key = SecureRandom().generateSeed(32)
    private val settings = PaginationProperties(Base64.getEncoder().encodeToString(key))
    private val mapper = JsonMapper.builder().findAndAddModules().build()

    /** 선택 만료 직전의 정보는 보존하고 만료 시각과 같은 요청부터 재선택을 요구한다. */
    @Test
    fun selectionExpiresAtTheDeclaredMillisecond() {
        val actor = UUID.randomUUID()
        val issuedAt = Instant.parse("2026-12-12T00:00:00.123Z")
        val clock = Clock.fixed(issuedAt, ZoneOffset.UTC)
        val expires = issuedAt.plusSeconds(600)
        val photo = UnsplashPhoto("fixture", "https://images.unsplash.com/fixture", 640, 480, "합성 사진", "사진가", AssetAttribution("사진가", "https://unsplash.com/fixture", "Unsplash", "https://unsplash.com/"), "https://api.unsplash.com/photos/fixture/download?ixid=fixture")
        val token = UnsplashCapabilities(settings, mapper, clock).selection(actor, photo, expires)
        assertEquals(photo, UnsplashCapabilities(settings, mapper, Clock.offset(clock, Duration.ofMillis(599999))).verifySelection(token, actor, "editor"))
        val failure = assertThrows(ApiFailure::class.java) { UnsplashCapabilities(settings, mapper, Clock.offset(clock, Duration.ofMinutes(10))).verifySelection(token, actor, "editor") }
        assertEquals("SELECTION_EXPIRED", failure.code)
        assertEquals("reload", failure.retry.wire)
    }

    /** 분 경계를 지나면 성공을 허용하고 별개 actor의 요청 수는 섞지 않는다. */
    @Test
    fun rateLimitResetsAfterTheReportedBoundary() {
        val actor = UUID.randomUUID()
        val clock = MutableAssetClock(Instant.parse("2026-12-12T00:00:59.999Z"))
        val limiter = ImageCandidateRateLimit(clock)
        repeat(30) { limiter.acquire(actor) }
        assertEquals(1L, assertThrows(ApiFailure::class.java) { limiter.acquire(actor) }.retryAfterSeconds)
        limiter.acquire(UUID.randomUUID())
        clock.now = clock.now.plusMillis(1)
        limiter.acquire(actor)
    }

    /** 두 시간과 발급 예산이 마감에 정확히 도달하면 허용하고 일 밀리초를 넘으면 거절한다. */
    @Test
    fun uploadWindowIncludesExactBudgetBoundary() {
        val now = Instant.parse("2026-12-12T00:00:00.123Z")
        val deadline = now.plusSeconds(7210)
        assertEquals(now.minusMillis(1).plusSeconds(7200), uploadExpiry(now.minusMillis(1), deadline))
        assertEquals(now.plusSeconds(7200), uploadExpiry(now, deadline))
        val failure = assertThrows(ApiFailure::class.java) { uploadExpiry(now.plusMillis(1), deadline) }
        assertEquals("UPLOAD_WINDOW_CLOSED", failure.code)
        assertEquals("none", failure.retry.wire)
    }

    /** 공통 MAC 추출 뒤에도 종전의 페이지 payload와 서명을 같은 바이트로 재현한다. */
    @Test
    fun existingTimeBoundaryCursorRemainsWireCompatible() {
        val time = Instant.parse("2026-12-12T00:00:00.123Z")
        val id = UUID.randomUUID()
        val context = "test-legacy-cursor"
        val input = PageInput(20, null)
        val digest = java.security.MessageDigest.getInstance("SHA-256").digest("$context|limit=20|time-boundary-v1".toByteArray())
        val fields = listOf(digest.joinToString("") { "%02x".format(it) }, time.toString(), id.toString())
        val encoder = Base64.getUrlEncoder().withoutPadding()
        val body = encoder.encodeToString(mapper.writeValueAsBytes(fields))
        val signature = Mac.getInstance("HmacSHA256").run {
            init(SecretKeySpec(key, "HmacSHA256"))
            encoder.encodeToString(doFinal("cursor-v1:$body".toByteArray()))
        }
        val legacy = "$body.$signature"
        val pages = SnapshotPages(settings, mapper)
        assertEquals(legacy, pages.timeBoundary(input, context, time, id))
        assertEquals(time to id, pages.readTimeBoundary(input.copy(cursor = legacy), context))
    }
}

/** 한 limiter를 유지한 채 시험이 분 경계를 직접 전진시킬 수 있게 한다. */
private class MutableAssetClock(var now: Instant) : Clock() {
    /** 분 제한에 적용하는 UTC 영역을 반환한다. */
    override fun getZone(): ZoneOffset = ZoneOffset.UTC

    /** 현재 검증 시각을 지정 영역의 고정 시계로 제공한다. */
    override fun withZone(zone: ZoneId): Clock = Clock.fixed(now, zone)

    /** 실제 시간을 기다리지 않고 시험에서 지정한 절대 시각을 사용한다. */
    override fun instant(): Instant = now
}
