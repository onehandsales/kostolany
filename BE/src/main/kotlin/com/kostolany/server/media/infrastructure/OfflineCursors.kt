package com.kostolany.server.media.infrastructure

import com.fasterxml.jackson.core.JacksonException
import com.fasterxml.jackson.databind.ObjectMapper
import com.kostolany.server.media.application.DownloadCandidate
import com.kostolany.server.media.application.DownloadSnapshot
import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.shared.api.RetryHint
import com.kostolany.server.shared.application.PageInput
import com.kostolany.server.shared.infrastructure.HmacTokens
import com.kostolany.server.shared.infrastructure.PaginationProperties
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Component

/** 매 페이지의 정렬 위치와 전체 스냅샷을 요청 계정 및 목록에 결속한다. */
@Component
internal class OfflineCursors(settings: PaginationProperties, private val json: ObjectMapper) {
    private val tokens = HmacTokens(settings.key(), "offline-manifest-cursor-v1")

    /** 서명·계정·목록·페이지 크기 불일치와 갱신된 원본을 구별한다. */
    fun offset(input: PageInput, snapshot: DownloadSnapshot): Int {
        val token = input.cursor ?: return 0
        val raw = tokens.open(token, 2048) ?: invalidOfflineCursor()
        val fields = try {
            json.readTree(raw)
        } catch (_: JacksonException) {
            invalidOfflineCursor()
        }
        val scope = scope(input, snapshot)
        if (!fields.isArray || fields.size() != 7 || fields.any { !it.isTextual } || fields.take(3).map { it.textValue() } != scope) invalidOfflineCursor()
        if (fields[3].textValue() != snapshot.list.version.toString() || fields[4].textValue() != snapshot.id) {
            throw ApiFailure(HttpStatus.CONFLICT, "CURSOR_STALE", "목록이 변경되어 처음부터 다시 조회해 주세요.", RetryHint.RELOAD)
        }
        val index = snapshot.candidates.indexOfFirst { it.item.position.toString() == fields[5].textValue() && it.item.storyId.toString() == fields[6].textValue() }
        if (index < 0) invalidOfflineCursor()
        return index + 1
    }

    /** 메모·본문·서명 키를 노출하지 않고 다음 항목의 경계를 발급한다. */
    fun issue(input: PageInput, snapshot: DownloadSnapshot, last: DownloadCandidate): String = tokens.seal(json.writeValueAsBytes(scope(input, snapshot) + listOf(snapshot.list.version.toString(), snapshot.id, last.item.position.toString(), last.item.storyId.toString())))

    /** 같은 위치도 다른 계정이나 다른 목록에 적용할 수 없다. */
    private fun scope(input: PageInput, snapshot: DownloadSnapshot): List<String> = listOf(snapshot.actor.toString(), snapshot.list.id.toString(), input.limit.toString())
}

/** 잘못된 페이지 토큰의 원문과 내부 서명 판단을 노출하지 않는다. */
internal fun invalidOfflineCursor(): Nothing = throw ApiFailure(HttpStatus.BAD_REQUEST, "INVALID_CURSOR", "목록 조회 위치를 확인해 주세요.")
