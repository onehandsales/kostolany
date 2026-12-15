package com.kostolany.server.analytics.infrastructure

import com.kostolany.server.analytics.application.STATS_COUNT_MAX
import com.kostolany.server.analytics.application.StatsSort
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.core.ResultSetExtractor
import org.springframework.stereotype.Repository
import java.math.BigDecimal
import java.sql.ResultSet
import java.sql.Timestamp
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

/** 공개한 보고서와 같은 작성자의 수집 완료 근거를 함께 읽는다. */
internal data class StatsCoverage(
    val id: UUID,
    val policy: String,
    val asOf: Instant,
    val start: LocalDate,
    val end: LocalDate,
    val publishedAt: Instant,
    val expiresAt: Instant?,
    val storyCount: Int,
    val expected: Long,
    val complete: Long,
    val coveredFrom: Instant?,
    val coveredUntil: Instant?,
    val sealedAt: Instant?,
)

/** 같은 세대의 전체 글 수, 현재 소유권과 원본 일치, 필요한 셀 수를 보관한다. */
internal data class StatsManifest(
    val count: Long,
    val owned: Long,
    val matches: Long,
    val currentCount: Long,
    val invalid: Long,
    val expected: BigDecimal,
    val firstPublishedAt: Instant?,
)

/** 월간 하루 전체 대상의 완료 여부를 합계와 함께 검증한다. */
internal data class StatsDayAggregate(val date: LocalDate, val expected: Long, val complete: Long, val views: BigDecimal, val reads: BigDecimal)

/** 누적 합계는 공개 안전 정수 검사 전까지 정확한 숫자로 유지한다. */
internal data class StatsStoryTotal(val id: UUID, val title: String, val publishedAt: Instant, val unlisted: Boolean, val views: BigDecimal, val reads: BigDecimal)

/** 보고서 전체의 완료와 오버플로 판정을 현재 페이지와 함께 반환한다. */
internal data class StatsTotalsPage(val incomplete: Boolean, val overflow: Boolean, val stories: List<StatsStoryTotal>)

/** 작성자 통계 원본을 읽으며 현재 권한은 콘텐츠 소유 정보를 통해 대조한다. */
@Repository
internal class StoryStatsRepository(private val jdbc: JdbcTemplate) {
    /** 신규 조회는 최신 공개 세대를 고르고 후속 조회는 서명된 세대만 조회한다. */
    fun coverage(actor: UUID, now: Instant, snapshot: UUID? = null): StatsCoverage? {
        val selection = if (snapshot == null) "AND c.expires_at IS NULL" else "AND c.id=?"
        val parameters = listOf(actor, Timestamp.from(now), Timestamp.from(now)) + listOfNotNull(snapshot)
        return jdbc.query(
            """
            SELECT c.id,c.policy_version,c.as_of,c.start_date,c.end_date_exclusive,c.published_at,c.expires_at,
                c.story_count,c.expected_cell_count,c.complete_cell_count,
                t.covered_from,t.covered_until,
                CASE WHEN t.pending_count=0 AND t.quarantined_count=0 AND t.gap_count=0
                    AND t.collector_evidence_hash IS NOT NULL AND length(btrim(t.collector_version))>0 THEN t.sealed_at END AS sealed_at
            FROM app.aggregation_coverage c
            LEFT JOIN app.measurement_intake_cut t ON t.coverage_id=c.id AND t.author_id=c.user_id
            WHERE c.user_id=? AND c.state='ready' AND c.as_of<=? AND c.published_at<=? $selection
            ORDER BY c.generation DESC LIMIT 1
            """.trimIndent(),
            { row, _ -> coverage(row) },
            *parameters.toTypedArray(),
        ).singleOrNull()
    }

    /** 저장 보고서가 없는 경우에도 실제 소유 범위가 비었는지 확인한다. */
    fun hasPublishedStories(actor: UUID, now: Instant): Boolean = jdbc.queryForObject(
        "SELECT EXISTS(SELECT 1 FROM app.story WHERE author_id=? AND kind='written' AND visibility IN ('public','unlisted') AND published_at<=?)",
        Boolean::class.javaObjectType,
        actor,
        Timestamp.from(now),
    ) == true

    /** 현재 권한과 최신 조회의 원본 일치를 구분하며 모든 글의 필요 셀을 확인한다. */
    fun manifest(actor: UUID, coverage: UUID, now: Instant): StatsManifest = checkNotNull(
        jdbc.queryForObject(
            """
            WITH current_stories AS MATERIALIZED (
                SELECT id,current_revision_id,published_at,visibility FROM app.story
                WHERE author_id=? AND kind='written' AND visibility IN ('public','unlisted') AND published_at<=?
            )
            SELECT count(*) AS stories, count(s.id) AS owned, (SELECT count(*) FROM current_stories) AS current_count,
                count(*) FILTER (WHERE s.current_revision_id=m.revision_id AND s.published_at=m.published_at
                    AND (s.visibility='unlisted')=m.unlisted) AS matches,
                count(*) FILTER (WHERE r.title IS DISTINCT FROM m.title OR m.published_at>c.as_of OR (m.published_at AT TIME ZONE 'UTC')::date<c.start_date
                    OR (m.published_at AT TIME ZONE 'UTC')::date>=c.end_date_exclusive) AS invalid,
                coalesce(sum(c.end_date_exclusive-(m.published_at AT TIME ZONE 'UTC')::date),0) AS expected,
                min(m.published_at) AS first_published_at
            FROM app.aggregation_story m JOIN app.aggregation_coverage c ON c.id=m.coverage_id
            LEFT JOIN app.published_revision r ON r.story_id=m.story_id AND r.id=m.revision_id
            LEFT JOIN current_stories s ON s.id=m.story_id
            WHERE m.coverage_id=?
            """.trimIndent(),
            { row, _ ->
                StatsManifest(row.getLong("stories"), row.getLong("owned"), row.getLong("matches"), row.getLong("current_count"), row.getLong("invalid"), row.getBigDecimal("expected"), row.getTimestamp("first_published_at")?.toInstant())
            },
            actor,
            Timestamp.from(now),
            coverage,
        ),
    )

    /** 월의 필요한 날짜에서 계산 시각에 처음 발행된 글은 검증된 0 셀만 인정한다. */
    fun monthly(coverage: UUID, start: LocalDate, end: LocalDate, asOf: Instant): List<StatsDayAggregate> = jdbc.query(
        """
        WITH dates AS (
            SELECT ?::date + n AS day FROM generate_series(0,(?::date - ?::date)-1) n
        ), expected AS (
            SELECT d.day,count(m.story_id) AS stories
            FROM dates d LEFT JOIN app.aggregation_story m ON m.coverage_id=? AND (m.published_at AT TIME ZONE 'UTC')::date<=d.day
            GROUP BY d.day
        ), completed AS (
            SELECT a.utc_date,count(*) AS stories,sum(a.views) AS views,sum(a.reads) AS reads
            FROM app.story_day_aggregate a JOIN app.aggregation_story m ON m.coverage_id=a.coverage_id AND m.story_id=a.story_id
            WHERE a.coverage_id=? AND a.complete AND a.utc_date>=? AND a.utc_date<?
                AND a.utc_date>=(m.published_at AT TIME ZONE 'UTC')::date
                AND (m.published_at<? OR (a.views=0 AND a.reads=0))
            GROUP BY a.utc_date
        )
        SELECT e.day,e.stories AS expected,coalesce(c.stories,0) AS complete,coalesce(c.views,0) AS views,coalesce(c.reads,0) AS reads
        FROM expected e LEFT JOIN completed c ON c.utc_date=e.day ORDER BY e.day
        """.trimIndent(),
        { row, _ -> StatsDayAggregate(row.getObject("day", LocalDate::class.java), row.getLong("expected"), row.getLong("complete"), row.getBigDecimal("views"), row.getBigDecimal("reads")) },
        start, end, start, coverage, coverage, start, end, Timestamp.from(asOf),
    )

    /** 전체 세대의 셀과 합계를 대조한 뒤 임의 페이지의 최대 크기만 JDBC로 전달한다. */
    fun lifetime(coverage: UUID, sort: StatsSort, limit: Int, after: StatsPosition?): StatsTotalsPage {
        val score = when (sort) {
            StatsSort.LATEST -> "0"
            StatsSort.VIEWS -> "sum(a.views)"
            StatsSort.READS -> "sum(a.reads)"
        }
        val boundary = if (after == null) {
            ""
        } else {
            "WHERE score<? OR (score=? AND (published_at<? OR (published_at=? AND story_id>?)))"
        }
        val parameters = mutableListOf<Any>(coverage)
        if (after != null) {
            val publishedAt = Timestamp.from(after.publishedAt)
            parameters.addAll(listOf(after.score, after.score, publishedAt, publishedAt, after.story))
        }
        parameters.add(limit)
        return checkNotNull(
            jdbc.query(
                """
                WITH totals AS MATERIALIZED (
                    SELECT m.story_id,m.title,m.published_at,m.unlisted,sum(a.views) AS views,sum(a.reads) AS reads,$score AS score,
                        count(a.utc_date)<>c.end_date_exclusive-(m.published_at AT TIME ZONE 'UTC')::date OR
                            NOT coalesce(bool_and(a.complete AND a.utc_date>=(m.published_at AT TIME ZONE 'UTC')::date
                                AND a.utc_date<c.end_date_exclusive
                                AND (m.published_at<c.as_of OR (a.views=0 AND a.reads=0))),false) AS incomplete
                    FROM app.aggregation_story m JOIN app.aggregation_coverage c ON c.id=m.coverage_id
                    LEFT JOIN app.story_day_aggregate a ON a.coverage_id=m.coverage_id AND a.story_id=m.story_id
                    WHERE m.coverage_id=?
                    GROUP BY m.story_id,m.title,m.published_at,m.unlisted,c.end_date_exclusive
                ), health AS (
                    SELECT coalesce(bool_or(incomplete),false) AS incomplete,
                        coalesce(bool_or(views>$STATS_COUNT_MAX OR reads>$STATS_COUNT_MAX),false) AS overflow
                    FROM totals
                )
                SELECT h.incomplete,h.overflow,p.story_id,p.title,p.published_at,p.unlisted,p.views,p.reads
                FROM health h LEFT JOIN LATERAL (
                    SELECT * FROM totals $boundary ORDER BY score DESC,published_at DESC,story_id ASC LIMIT ?
                ) p ON NOT h.incomplete AND NOT h.overflow
                ORDER BY p.score DESC,p.published_at DESC,p.story_id ASC
                """.trimIndent(),
                ResultSetExtractor { rows ->
                    check(rows.next())
                    val incomplete = rows.getBoolean("incomplete")
                    val overflow = rows.getBoolean("overflow")
                    val stories = buildList {
                        do {
                            val id = rows.getObject("story_id", UUID::class.java) ?: break
                            add(StatsStoryTotal(id, rows.getString("title"), rows.getTimestamp("published_at").toInstant(), rows.getBoolean("unlisted"), rows.getBigDecimal("views"), rows.getBigDecimal("reads")))
                        } while (rows.next())
                    }
                    StatsTotalsPage(incomplete, overflow, stories)
                },
                *parameters.toTypedArray(),
            ),
        )
    }

    /** 수집 원문을 읽지 않고 고정 세대의 상태와 검증 시각만 매핑한다. */
    private fun coverage(row: ResultSet): StatsCoverage = StatsCoverage(
        row.getObject("id", UUID::class.java), row.getString("policy_version"), row.getTimestamp("as_of").toInstant(),
        row.getObject("start_date", LocalDate::class.java), row.getObject("end_date_exclusive", LocalDate::class.java),
        row.getTimestamp("published_at").toInstant(), row.getTimestamp("expires_at")?.toInstant(),
        row.getInt("story_count"), row.getLong("expected_cell_count"), row.getLong("complete_cell_count"),
        row.getTimestamp("covered_from")?.toInstant(), row.getTimestamp("covered_until")?.toInstant(), row.getTimestamp("sealed_at")?.toInstant(),
    )
}
