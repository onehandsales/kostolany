package com.kostolany.server.assets.application

import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.shared.api.RetryHint
import org.springframework.http.HttpStatus
import java.time.Clock
import java.util.UUID

/** 한 인스턴스에서 사진 작업별 계정 호출량을 분 단위로 제한한다. */
internal class AssetMinuteQuota(private val clock: Clock, private val maximum: Int, private val message: String) {
    private var minute = Long.MIN_VALUE
    private val counts = mutableMapOf<UUID, Int>()

    /** 계정별 예산을 원자적으로 차감하고 초과하면 다음 분까지의 초를 안내한다. */
    @Synchronized
    fun acquire(actor: UUID) {
        val now = clock.instant().epochSecond
        val window = Math.floorDiv(now, 60L)
        if (window != minute) {
            minute = window
            counts.clear()
        }
        val count = counts.getOrDefault(actor, 0)
        if (count >= maximum) throw ApiFailure(HttpStatus.TOO_MANY_REQUESTS, "RATE_LIMITED", message, RetryHint.LATER, retryAfterSeconds = 60L - Math.floorMod(now, 60L))
        counts[actor] = count + 1
    }
}
