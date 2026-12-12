package com.kostolany.server.assets.infrastructure

import com.fasterxml.jackson.core.JacksonException
import com.fasterxml.jackson.databind.ObjectMapper
import com.kostolany.server.assets.application.UnsplashPhoto
import com.kostolany.server.assets.application.invalidImageProviderResponse
import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.shared.api.RetryHint
import com.kostolany.server.shared.api.invalidCatalogCursor
import com.kostolany.server.shared.infrastructure.HmacTokens
import com.kostolany.server.shared.infrastructure.PaginationProperties
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Component
import java.security.MessageDigest
import java.time.Clock
import java.time.Instant
import java.util.Base64
import java.util.UUID

/** 후속 준비에 전달할 소유자·용도·만료와 검증된 사진 정보를 담는다. */
private data class UnsplashSelection(val actor: UUID, val purpose: String, val expiresAt: Instant, val photo: UnsplashPhoto)

/** 기존 서명 키를 사용하고 Unsplash 페이지와 선택 토큰의 MAC 용도를 분리한다. */
@Component
class UnsplashCapabilities(settings: PaginationProperties, private val mapper: ObjectMapper, private val clock: Clock) {
    private val paging = HmacTokens(settings.key(), "unsplash-page-v1")
    private val selections = HmacTokens(settings.key(), "unsplash-selection-v1")

    /** 현재 계정의 동일한 검색과 페이지 크기에 서명된 페이지 번호만 읽는다. */
    fun page(cursor: String?, actor: UUID, query: String, limit: Int): Int {
        if (cursor == null) return 1
        val bytes = paging.open(cursor, 2048) ?: invalidCatalogCursor()
        val fields = bytes.toString(Charsets.UTF_8).split(':', limit = 2)
        if (fields.size != 2 || fields[0] != context(actor, query, limit)) invalidCatalogCursor()
        return fields[1].toIntOrNull()?.takeIf { it >= 2 } ?: invalidCatalogCursor()
    }

    /** 공급자 URL 대신 서버가 생성한 다음 번호와 검색 문맥 해시를 서명한다. */
    fun next(actor: UUID, query: String, limit: Int, number: Int): String = paging.seal("${context(actor, query, limit)}:$number".toByteArray(Charsets.UTF_8))

    /** 검색어 없이 선택에 필요한 공급자 자료 전체를 8,192자 이하로 서명한다. */
    fun selection(actor: UUID, photo: UnsplashPhoto, expiresAt: Instant): String {
        val value = UnsplashSelection(actor, "editor", expiresAt, photo)
        return selections.seal(mapper.writeValueAsBytes(value)).takeIf { it.length <= 8192 } ?: invalidImageProviderResponse()
    }

    /** 유효한 서명·소유자·용도·만료를 확인하고 저장에 사용할 원본 선택을 돌려준다. */
    internal fun verifySelection(token: String, actor: UUID, purpose: String): UnsplashPhoto {
        val bytes = selections.open(token, 8192) ?: invalidSelection()
        val value = try {
            mapper.readValue(bytes, UnsplashSelection::class.java)
        } catch (_: JacksonException) {
            invalidSelection()
        }
        if (value.actor != actor || value.purpose != purpose) invalidSelection()
        if (!clock.instant().isBefore(value.expiresAt)) throw ApiFailure(HttpStatus.BAD_REQUEST, "SELECTION_EXPIRED", "사진을 다시 검색해 선택해 주세요.", RetryHint.RELOAD)
        return value.photo
    }

    /** 검색 원문과 행위자 ID를 커서에 노출하지 않으면서 현재 문맥에 결속한다. */
    private fun context(actor: UUID, query: String, limit: Int): String {
        val hash = MessageDigest.getInstance("SHA-256").digest(mapper.writeValueAsBytes(listOf(actor, query, limit)))
        return Base64.getUrlEncoder().withoutPadding().encodeToString(hash)
    }

    /** 토큰의 원문이나 소유자 정보 없이 선택 오류를 반환한다. */
    private fun invalidSelection(): Nothing = throw ApiFailure(HttpStatus.BAD_REQUEST, "INVALID_SELECTION", "사진 선택 정보를 확인해 주세요.")
}
