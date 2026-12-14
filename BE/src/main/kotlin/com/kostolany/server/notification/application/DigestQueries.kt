package com.kostolany.server.notification.application

import com.kostolany.server.notification.infrastructure.DigestCursors
import com.kostolany.server.notification.infrastructure.DigestRepository
import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.shared.api.RetryHint
import com.kostolany.server.shared.application.PageInput
import com.kostolany.server.shared.application.VerifiedIdentity
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

internal const val DIGEST_CURSOR_MAX = 4096

/** 발행 시 고정한 달력 날짜와 정렬 기준인 실제 발행 시각을 제공한다. */
internal data class DigestIssue(val id: UUID, val publishedAt: Instant, val date: LocalDate)

/** 인증 계정의 최근 발행분만 반환하며 발행이 없으면 목록이 비어 있다. */
internal data class DigestIssues(val userId: UUID, val issues: List<DigestIssue>)

/** 발행 구성의 버전과 현재 페이지에서 읽을 수 있는 글의 식별자를 분리한다. */
internal data class DigestContent(val id: UUID, val date: LocalDate, val publishedAt: Instant, val version: Long, val articleIds: List<UUID>)

/** 본인 호의 현재 페이지와 다음 조회 위치를 함께 반환한다. */
internal data class DigestDetail(val userId: UUID, val digest: DigestContent, val nextCursor: String?)

/** 발행된 원본과 현재 접근 범위를 읽기 거래 안에서 조합한다. */
@Service
internal class DigestQueries(
    private val requests: NotificationRequests,
    private val repository: DigestRepository,
    private val cursors: DigestCursors,
    private val clock: Clock,
) {
    /** 목록 제한과 무관하게 원본 발행 일시 및 표시 날짜를 유지한다. */
    fun issues(identity: VerifiedIdentity): DigestIssues = requests.read(identity, "Digest 목록을 불러오지 못했어요.") { actor ->
        DigestIssues(actor, repository.recent(actor))
    }

    /** 소유권과 필터를 같은 스냅샷에서 확인하고 후속 페이지에서 다시 확인한다. */
    fun issue(identity: VerifiedIdentity, issueId: UUID, input: PageInput): DigestDetail {
        val (detail, window) = requests.read(identity, "Digest 내용을 불러오지 못했어요.") { actor ->
            val stored = repository.owned(actor, issueId) ?: throw ApiFailure(HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND", "발행된 Digest를 찾을 수 없어요.")
            val position = input.cursor?.let { cursors.open(it, actor, issueId, stored.version) }
            val candidates = repository.visibleEntries(actor, issueId, position?.last ?: -1, input.limit + 1)
            val page = candidates.take(input.limit)
            val issuedAt = position?.issuedAt ?: clock.instant()
            val next = if (candidates.size > input.limit) cursors.seal(actor, issueId, stored.version, page.last().position, issuedAt) else null
            val issue = stored.issue
            DigestDetail(actor, DigestContent(issue.id, issue.date, issue.publishedAt, stored.version, page.map { it.storyId }), next) to
                issuedAt.takeIf { position != null || next != null }
        }
        window?.let(cursors::requireWindow)
        return detail
    }
}

/** 검증할 수 없는 커서 값은 원문이나 다른 계정의 문맥을 공개하지 않는다. */
internal fun invalidDigestCursor(): Nothing = throw ApiFailure(HttpStatus.BAD_REQUEST, "CURSOR_INVALID", "Digest 조회 위치를 확인해 주세요.")

/** 발행 버전 또는 조회 창이 끝나면 최신 목록부터 다시 요청하게 한다. */
internal fun digestSelectionChanged(): Nothing = throw ApiFailure(HttpStatus.CONFLICT, "DIGEST_SELECTION_CHANGED", "현재 Digest 목록을 다시 확인해 주세요.", RetryHint.RELOAD)
