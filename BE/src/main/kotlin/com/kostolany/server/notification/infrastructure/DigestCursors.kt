package com.kostolany.server.notification.infrastructure

import com.kostolany.server.notification.application.DIGEST_CURSOR_MAX
import com.kostolany.server.notification.application.digestSelectionChanged
import com.kostolany.server.notification.application.invalidDigestCursor
import com.kostolany.server.shared.infrastructure.HmacTokens
import com.kostolany.server.shared.infrastructure.PaginationProperties
import org.springframework.stereotype.Component
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.util.UUID

/** 다음 페이지의 배타적 편성 위치와 첫 페이지의 발급 시각을 유지한다. */
internal data class DigestPosition(val last: Int, val issuedAt: Instant)

/** 다른 조회 토큰과 용도를 분리한 서명으로 본인 발행분의 페이지를 연결한다. */
@Component
internal class DigestCursors(pagination: PaginationProperties, private val clock: Clock) {
    private val tokens = HmacTokens(pagination.key(), "notification.digest.v1")

    /** 페이지가 바뀌어도 처음 정한 조회 창은 연장하지 않는다. */
    fun seal(actor: UUID, issue: UUID, version: Long, last: Int, issuedAt: Instant): String = tokens.seal("$actor|$issue|$version|$last|$issuedAt".encodeToByteArray())

    /** 계정과 발행분을 일치시킨 뒤 현재 버전과 조회 위치를 검사한다. */
    fun open(token: String, actor: UUID, issue: UUID, version: Long): DigestPosition {
        val fields = tokens.open(token, DIGEST_CURSOR_MAX)?.decodeToString()?.split('|') ?: invalidDigestCursor()
        if (fields.size != 5 || fields[0] != actor.toString() || fields[1] != issue.toString()) invalidDigestCursor()
        val storedVersion = fields[2].toLongOrNull()?.takeIf { it > 0 } ?: invalidDigestCursor()
        val last = fields[3].toIntOrNull()?.takeIf { it >= 0 } ?: invalidDigestCursor()
        val issuedAt = runCatching { Instant.parse(fields[4]) }.getOrNull() ?: invalidDigestCursor()
        requireWindow(issuedAt)
        if (storedVersion != version) digestSelectionChanged()
        return DigestPosition(last, issuedAt)
    }

    /** 처리 도중 만료한 커서도 응답에서 다시 사용할 수 없게 한다. */
    fun requireWindow(issuedAt: Instant) {
        val now = clock.instant()
        if (issuedAt > now) invalidDigestCursor()
        if (Duration.between(issuedAt, now) >= Duration.ofMinutes(15)) digestSelectionChanged()
    }
}
