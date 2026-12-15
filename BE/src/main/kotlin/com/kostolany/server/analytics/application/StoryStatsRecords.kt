package com.kostolany.server.analytics.application

import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.shared.api.FieldError
import com.kostolany.server.shared.api.RetryHint
import org.springframework.http.HttpStatus
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.UUID

internal const val STATS_CURSOR_MAX = 4096
internal const val STATS_COUNT_MAX = 9007199254740991L

/** 누적 수치 우선순위는 계약에 등록한 세 방식만 사용한다. */
internal enum class StatsSort(val value: String) {
    LATEST("latest"),
    VIEWS("views"),
    READS("reads"),
    ;

    /** 선택한 정렬에서 후속 커서에 넣을 첫 번째 정렬 키를 반환한다. */
    fun score(story: LifetimeStory): Long = when (this) {
        LATEST -> 0
        VIEWS -> story.views
        READS -> story.reads
    }
}

/** 월간 기간의 현재 기준 시각과 달력 경계를 표현한다. */
internal data class StatsPeriod(val start: Instant, val endExclusive: Instant, val asOf: Instant)

/** 집계되지 않은 날의 조회와 읽기 수를 함께 비워 둔다. */
internal data class StatsDay(val date: LocalDate, val views: Long?, val reads: Long?)

/** 완료 날짜와 선택한 집계 세대의 계산 시각을 제공한다. */
internal data class MonthlyAggregation(val snapshotId: UUID?, val calculatedAsOf: Instant?, val status: String, val completeDates: List<LocalDate>)

/** 작성자가 선택한 월의 날짜별 집계와 완료일 합계를 반환한다. */
internal data class MonthlyStats(val userId: UUID, val month: String, val period: StatsPeriod, val days: List<StatsDay>, val views: Long, val reads: Long, val aggregation: MonthlyAggregation)

/** 누적 응답에는 고정된 발행 정보와 검증한 정수 지표만 포함한다. */
internal data class LifetimeStory(val storyId: UUID, val title: String, val publishedAt: Instant, val unlisted: Boolean, val views: Long, val reads: Long)

/** 전체 보고서 최초 발행 시각은 현재 페이지의 행과 독립적으로 유지한다. */
internal data class LifetimeStats(val userId: UUID, val sort: String, val asOf: Instant, val firstPublishedAt: Instant?, val stories: List<LifetimeStory>, val nextCursor: String?, val snapshotId: UUID)

/** 조회 시각을 시스템 기본 시간대와 관계없이 UTC 달력에 대응시킨다. */
internal fun Instant.utcDate(): LocalDate = atOffset(ZoneOffset.UTC).toLocalDate()

/** 날짜 시작점을 UTC 자정으로 고정한다. */
internal fun LocalDate.utcStart(): Instant = atStartOfDay().toInstant(ZoneOffset.UTC)

/** PostgreSQL의 숫자 합계를 JSON 안전 정수로 정확하게 공개할 수 있는지 확인한다. */
internal fun BigDecimal.statsCount(): Long {
    if (signum() < 0 || this > BigDecimal.valueOf(STATS_COUNT_MAX)) statsUnavailable()
    return try {
        longValueExact()
    } catch (_: ArithmeticException) {
        statsUnavailable()
    }
}

/** 누락·비정규·미래 월은 같은 필드 계약으로 거절한다. */
internal fun invalidStatsMonth(): Nothing = throw ApiFailure(
    HttpStatus.BAD_REQUEST,
    "VALIDATION_FAILED",
    "조회할 월을 확인해 주세요.",
    fields = listOf(FieldError("/month", "INVALID_MONTH", "유효한 현재 또는 과거 월이 필요합니다.")),
)

/** 토큰 원문이나 다른 작성자 문맥을 노출하지 않는다. */
internal fun invalidStatsCursor(): Nothing = throw ApiFailure(HttpStatus.BAD_REQUEST, "CURSOR_INVALID", "통계 조회 위치를 확인해 주세요.")

/** 읽기 장애와 공개 정수 범위 위반은 빈 집계와 구분한다. */
internal fun statsUnavailable(cause: Throwable? = null): Nothing = throw ApiFailure(HttpStatus.SERVICE_UNAVAILABLE, "STATS_UNAVAILABLE", "통계를 확인할 수 없어요.", RetryHint.LATER, cause = cause)

/** 완료가 입증되지 않은 누적 보고서는 다시 조회하도록 안내한다. */
internal fun statsNotReady(): Nothing = throw ApiFailure(HttpStatus.SERVICE_UNAVAILABLE, "STATS_NOT_READY", "통계 집계를 아직 확인할 수 없어요.", RetryHint.LATER)

/** 세대가 정리되거나 조회 창이 끝났으면 최신 세대부터 다시 시작한다. */
internal fun statsSnapshotExpired(): Nothing = throw ApiFailure(HttpStatus.CONFLICT, "STATS_SNAPSHOT_EXPIRED", "통계를 처음부터 다시 조회해 주세요.", RetryHint.RELOAD)

/** 고정 보고서의 전체 내용을 더 이상 현재 작성자에게 제공할 수 없는 경우다. */
internal fun statsReportMissing(): Nothing = throw ApiFailure(HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND", "통계 보고서를 찾을 수 없어요.")
