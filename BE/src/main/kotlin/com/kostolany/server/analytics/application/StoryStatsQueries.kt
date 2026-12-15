package com.kostolany.server.analytics.application

import com.kostolany.server.account.application.AccountAccess
import com.kostolany.server.analytics.infrastructure.StatsCoverage
import com.kostolany.server.analytics.infrastructure.StatsDayAggregate
import com.kostolany.server.analytics.infrastructure.StatsManifest
import com.kostolany.server.analytics.infrastructure.StoryStatsCursors
import com.kostolany.server.analytics.infrastructure.StoryStatsRepository
import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.shared.application.AccountMinuteQuota
import com.kostolany.server.shared.application.PageInput
import com.kostolany.server.shared.application.VerifiedIdentity
import com.kostolany.server.shared.application.database
import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.stereotype.Service
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.TransactionDefinition
import org.springframework.transaction.support.TransactionTemplate
import java.math.BigDecimal
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import java.util.UUID

/** 확인된 글·독자·일 중복 범위의 버전만 작성자 합산에 허용한다. */
@ConfigurationProperties("app.story-stats", ignoreUnknownFields = false)
class StoryStatsProperties(val storyDayPolicyVersions: Set<String> = emptySet())

/** 작성자와 공개 집계 세대를 같은 읽기 스냅샷에서 검증한다. */
@Service
internal class StoryStatsQueries(
    private val accounts: AccountAccess,
    private val repository: StoryStatsRepository,
    private val cursors: StoryStatsCursors,
    private val settings: StoryStatsProperties,
    private val clock: Clock,
    manager: PlatformTransactionManager,
) {
    private val transaction = TransactionTemplate(manager).apply {
        isReadOnly = true
        isolationLevel = TransactionDefinition.ISOLATION_REPEATABLE_READ
    }
    private val quota = AccountMinuteQuota(clock, 120, "잠시 후 통계를 다시 조회해 주세요.")
    private val monthSyntax = Regex("[0-9]{4}-(0[1-9]|1[0-2])")

    /** 완료 날짜만 월간 합계에 포함하며 응답 시각을 집계 시각으로 바꾸지 않는다. */
    fun monthly(identity: VerifiedIdentity, input: String?): MonthlyStats = read(identity) { actor, now ->
        val month = input?.takeIf(monthSyntax::matches)?.let(YearMonth::parse) ?: invalidStatsMonth()
        if (month > YearMonth.from(now.utcDate())) invalidStatsMonth()
        val start = month.atDay(1)
        val end = minOf(month.plusMonths(1).atDay(1), now.utcDate().plusDays(1))
        val period = StatsPeriod(start.utcStart(), end.utcStart(), now)
        val coverage = repository.coverage(actor, now)
        val manifest = coverage?.let { repository.manifest(actor, it.id, now) }
        val dates = start.datesUntil(end).toList()
        val days = if (coverage == null || manifest == null || !shapeMatches(coverage, manifest) || !currentMatches(manifest)) {
            dates.map { StatsDay(it, null, null) }
        } else {
            monthlyDays(coverage, manifest, dates, end)
        }
        val complete = days.mapNotNull { it.date.takeIf { _ -> it.views != null } }
        val aggregation = MonthlyAggregation(
            coverage?.id,
            coverage?.asOf,
            when {
                coverage == null -> "unavailable"
                complete.size == days.size -> "complete"
                else -> "partial"
            },
            complete,
        )
        MonthlyStats(actor, month.toString(), period, days, BigDecimal.valueOf(days.sumOf { it.views ?: 0 }).statsCount(), BigDecimal.valueOf(days.sumOf { it.reads ?: 0 }).statsCount(), aggregation)
    }

    /** 월간 스냅샷이 포함하는 날짜만 수집 범위와 대상 글별 완료 셀로 확인한다. */
    private fun monthlyDays(coverage: StatsCoverage, manifest: StatsManifest, dates: List<LocalDate>, end: LocalDate): List<StatsDay> {
        val from = maxOf(dates.first(), coverage.start)
        val until = minOf(end, coverage.end)
        val emptyDays = dates.map { StatsDay(it, null, null) }
        if (from >= until) return emptyDays
        if (manifest.count == 0L) {
            return dates.map { date -> if (date >= from && date < until) StatsDay(date, 0, 0) else StatsDay(date, null, null) }
        }
        if (coverage.policy !in settings.storyDayPolicyVersions || !verifiedCut(coverage)) return emptyDays
        val values = repository.monthly(coverage.id, from, until, coverage.asOf).associateBy { it.date }
        if (values.values.sumOf { it.complete } > coverage.complete) statsUnavailable()
        return dates.map { date -> monthlyDay(date, values[date], coverage, manifest.firstPublishedAt) }
    }

    /** 발행 이후의 유효 구간과 하루에 필요한 모든 글을 확인한 경우에만 수치를 공개한다. */
    private fun monthlyDay(date: LocalDate, value: StatsDayAggregate?, coverage: StatsCoverage, first: Instant?): StatsDay {
        if (value == null || value.complete != value.expected) return StatsDay(date, null, null)
        val start = date.utcStart()
        val until = minOf(date.plusDays(1).utcStart(), coverage.asOf)
        val from = first?.takeIf { it >= start && it <= until } ?: start
        val hasVerifiedInterval = until > from || (until == from && from == first)
        val completed = hasVerifiedInterval &&
            checkNotNull(coverage.coveredFrom) <= from && checkNotNull(coverage.coveredUntil) >= until
        return if (completed) StatsDay(date, value.views.statsCount(), value.reads.statsCount()) else StatsDay(date, null, null)
    }

    /** 고정 세대의 수치와 현재 소유권을 모두 확인한 후 최대 한 페이지를 반환한다. */
    fun lifetime(identity: VerifiedIdentity, sort: StatsSort, input: PageInput): LifetimeStats {
        val (response, deadline) = read(identity) { actor, now ->
            val cursor = input.cursor?.let { cursors.open(it, actor, sort, input.limit, now) }
            val coverage = repository.coverage(actor, now, cursor?.snapshot)
            if (coverage == null) {
                if (cursor != null) statsSnapshotExpired()
                if (repository.hasPublishedStories(actor, now)) statsNotReady()
                return@read emptyLifetime(actor, sort, now, UUID.randomUUID()) to null
            }
            val window = minOf(cursor?.deadline ?: now.plus(Duration.ofMinutes(15)), coverage.expiresAt ?: Instant.MAX)
            if (now >= window) statsSnapshotExpired()
            val manifest = repository.manifest(actor, coverage.id, now)
            if (!shapeMatches(coverage, manifest)) statsNotReady()
            if (cursor == null && !currentMatches(manifest)) {
                if (manifest.currentCount == 0L) return@read emptyLifetime(actor, sort, now, UUID.randomUUID()) to null
                statsNotReady()
            }
            if (manifest.owned != manifest.count) statsReportMissing()
            if (manifest.count == 0L) return@read emptyLifetime(actor, sort, coverage.asOf, coverage.id) to window
            val first = checkNotNull(manifest.firstPublishedAt)
            if (coverage.complete != coverage.expected ||
                !verifiedCut(coverage) || checkNotNull(coverage.coveredFrom) > first || coverage.coveredUntil != coverage.asOf
            ) {
                statsNotReady()
            }
            val totals = repository.lifetime(coverage.id, sort, input.limit + 1, cursor)
            if (totals.incomplete) statsNotReady()
            if (totals.overflow) statsUnavailable()
            val page = totals.stories.take(input.limit).map { row ->
                if (row.title.isBlank() || !representable(row.publishedAt)) statsUnavailable()
                LifetimeStory(row.id, row.title, row.publishedAt, row.unlisted, row.views.statsCount(), row.reads.statsCount())
            }
            val next = if (totals.stories.size > input.limit) cursors.seal(actor, sort, input.limit, coverage.id, page.last(), window) else null
            LifetimeStats(actor, sort.value, coverage.asOf, first, page, next, coverage.id) to window
        }
        if (deadline != null && clock.instant() >= deadline) statsSnapshotExpired()
        return response
    }

    /** 검증한 빈 원본은 다음 페이지 없이 조회 시점의 결과로 반환한다. */
    private fun emptyLifetime(actor: UUID, sort: StatsSort, asOf: Instant, id: UUID): LifetimeStats = LifetimeStats(actor, sort.value, asOf, null, emptyList(), null, id)

    /** 공개 기간과 실제로 필요한 셀 수가 계산 시각과 저장된 요약에 맞는지 확인한다. */
    private fun shapeMatches(coverage: StatsCoverage, manifest: StatsManifest): Boolean {
        if (!representable(coverage.asOf) || !representable(coverage.publishedAt) || coverage.publishedAt < coverage.asOf ||
            manifest.firstPublishedAt?.let { !representable(it) } == true
        ) {
            statsUnavailable()
        }
        return coverage.end == coverage.asOf.utcDate().plusDays(1) && manifest.count == coverage.storyCount.toLong() &&
            manifest.invalid == 0L && manifest.expected.compareTo(BigDecimal.valueOf(coverage.expected)) == 0
    }

    /** 새 조회는 현재 발행 집합의 글·버전·공개 범위가 모두 일치해야 수치를 공개한다. */
    private fun currentMatches(manifest: StatsManifest): Boolean = manifest.count == manifest.currentCount && manifest.matches == manifest.count

    /** 잘못된 저장 시각을 공개 UTC 문자열로 직렬화하지 않는다. */
    private fun representable(time: Instant): Boolean = time.utcDate().year in 0..9999

    /** 고정된 수집 구간과 완료 확인 시각이 보고서에 속하는지 대조한다. */
    private fun verifiedCut(coverage: StatsCoverage): Boolean {
        val seal = coverage.sealedAt ?: return false
        val from = coverage.coveredFrom ?: return false
        val until = coverage.coveredUntil ?: return false
        return from <= until && until <= coverage.asOf && seal >= coverage.asOf && seal <= coverage.publishedAt
    }

    /** 계정당 조회 한도를 한 번 차감하고 저장 장애를 빈 성공으로 변환하지 않는다. */
    private fun <T : Any> read(identity: VerifiedIdentity, action: (UUID, Instant) -> T): T {
        var admitted: UUID? = null
        return try {
            database(false) {
                checkNotNull(
                    transaction.execute {
                        val actor = accounts.require(identity.authSubject).id
                        if (actor != admitted) {
                            quota.acquire(actor)
                            admitted = actor
                        }
                        action(actor, clock.instant().truncatedTo(ChronoUnit.MILLIS))
                    },
                )
            }
        } catch (failure: ApiFailure) {
            if (failure.code == "WRITE_RETRY_REQUIRED") statsUnavailable(failure)
            throw failure
        }
    }
}
