package com.kostolany.assets

import com.kostolany.server.assets.application.AssetHold
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.UUID

/** DB의 밀리초 기준 보유 만료와 종결의 비교를 검증한다. */
class AssetHoldTest {
    /** 활성 보유는 기한 직전까지 유효하고 동일 시각부터 만료된다. */
    @Test
    fun expiryWinsAtTheExactDeadline() {
        val deadline = Instant.parse("2026-12-13T00:00:00Z")
        val hold = AssetHold(UUID.randomUUID(), UUID.randomUUID(), "editor", "active", 1, emptyList(), deadline, deadline.minus(30, ChronoUnit.DAYS))
        assertFalse(hold.isDue(deadline.minusMillis(1)))
        assertTrue(hold.isDue(deadline))
        assertTrue(hold.isDue(deadline.plusMillis(1)))
        assertFalse(hold.copy(state = "released").isDue(deadline))
        assertFalse(hold.copy(state = "expired").isDue(deadline))
    }
}
