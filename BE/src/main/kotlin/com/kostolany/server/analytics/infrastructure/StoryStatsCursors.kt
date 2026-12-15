package com.kostolany.server.analytics.infrastructure

import com.kostolany.server.analytics.application.LifetimeStory
import com.kostolany.server.analytics.application.STATS_COUNT_MAX
import com.kostolany.server.analytics.application.STATS_CURSOR_MAX
import com.kostolany.server.analytics.application.StatsSort
import com.kostolany.server.analytics.application.invalidStatsCursor
import com.kostolany.server.analytics.application.statsSnapshotExpired
import com.kostolany.server.shared.infrastructure.HmacTokens
import com.kostolany.server.shared.infrastructure.PaginationProperties
import org.springframework.stereotype.Component
import java.time.Instant
import java.util.UUID

/** 해당 세대에서 마지막으로 반환한 값과 갱신하지 않는 조회 기한을 보관한다. */
internal data class StatsPosition(val snapshot: UUID, val score: Long, val publishedAt: Instant, val story: UUID, val deadline: Instant)

/** 다른 페이지 계약과 용도를 분리해 누적 통계 커서의 문맥을 서명한다. */
@Component
internal class StoryStatsCursors(settings: PaginationProperties) {
    private val tokens = HmacTokens(settings.key(), "analytics.lifetime.v1")

    /** 수치·발행 시각·ID를 모두 결속해 동률을 빠뜨리지 않는다. */
    fun seal(actor: UUID, sort: StatsSort, limit: Int, snapshot: UUID, last: LifetimeStory, deadline: Instant): String = tokens.seal("$actor|${sort.value}|$limit|$snapshot|${sort.score(last)}|${last.publishedAt}|${last.storyId}|$deadline".encodeToByteArray())

    /** 계정·정렬·크기·서명을 확인한 뒤에만 고정 세대를 찾을 수 있게 한다. */
    fun open(token: String, actor: UUID, sort: StatsSort, limit: Int, now: Instant): StatsPosition {
        val fields = tokens.open(token, STATS_CURSOR_MAX)?.decodeToString()?.split('|') ?: invalidStatsCursor()
        if (fields.size != 8 || fields[0] != actor.toString() || fields[1] != sort.value || fields[2] != limit.toString()) invalidStatsCursor()
        val position = runCatching {
            StatsPosition(UUID.fromString(fields[3]), fields[4].toLong(), Instant.parse(fields[5]), UUID.fromString(fields[6]), Instant.parse(fields[7]))
        }.getOrNull() ?: invalidStatsCursor()
        if (position.score !in 0..STATS_COUNT_MAX || sort == StatsSort.LATEST && position.score != 0L) invalidStatsCursor()
        if (now >= position.deadline) statsSnapshotExpired()
        return position
    }
}
