package com.kostolany.server.account.api

import com.fasterxml.jackson.annotation.JsonProperty
import com.kostolany.server.account.application.AccountWriteResult
import com.kostolany.server.account.application.PreferenceService
import com.kostolany.server.account.domain.DisplaySnapshot
import com.kostolany.server.account.domain.ReadingSnapshot
import com.kostolany.server.shared.application.VerifiedIdentity
import jakarta.servlet.http.HttpServletRequest
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

/** 가상 버전0도 명시 입력이 필요하며 primitive 기본값으로 누락을 보정하지 않는다. */
data class ReadingRequest(val operationId: UUID, @param:JsonProperty(required = true) val expectedVersion: Long, val defaultLevel: String)

/** 모든 표시 필드를 요구하고 생략한 boolean을 false로 보정하지 않는다. */
data class DisplayRequest(val operationId: UUID, @param:JsonProperty(required = true) val expectedVersion: Long, val appTheme: String, val readerTheme: String, @param:JsonProperty(required = true) val fontScale: Int, val fontFamily: String, @param:JsonProperty(required = true) val showHighlights: Boolean)

/** 본인의 기본 설정만 조회·저장하고 연결된 다른 설정 메뉴는 구현하지 않는다. */
@RestController
class PreferenceController(private val service: PreferenceService) {
    /** 사용자 저장값을 반환하며 system을 현재 OS 테마로 치환하지 않는다. */
    @GetMapping("/v1/me/preferences/display")
    fun display(@AuthenticationPrincipal identity: VerifiedIdentity, request: HttpServletRequest): DisplaySnapshot {
        noQuery(request)
        return service.display(identity.authSubject)
    }

    /** 다섯 표시 필드와 기대 버전 전체를 하나의 명령으로 전달한다. */
    @PutMapping("/v1/me/preferences/display")
    fun saveDisplay(@AuthenticationPrincipal identity: VerifiedIdentity, @RequestBody input: DisplayRequest, request: HttpServletRequest): AccountWriteResult<DisplaySnapshot> {
        noQuery(request)
        return service.saveDisplay(identity.authSubject, input.operationId, input.expectedVersion, input.appTheme, input.readerTheme, input.fontScale, input.fontFamily, input.showHighlights)
    }

    /** 설명 수준 조회를 인증된 사용자 소유 범위로 전달한다. */
    @GetMapping("/v1/me/preferences/reading")
    fun reading(@AuthenticationPrincipal identity: VerifiedIdentity, request: HttpServletRequest): ReadingSnapshot {
        noQuery(request)
        return service.reading(identity.authSubject)
    }

    /** 다음 본문에서 사용할 기본 수준을 명령 ID와 기준 버전에 결합한다. */
    @PutMapping("/v1/me/preferences/reading")
    fun saveReading(@AuthenticationPrincipal identity: VerifiedIdentity, @RequestBody input: ReadingRequest, request: HttpServletRequest): AccountWriteResult<ReadingSnapshot> {
        noQuery(request)
        return service.saveReading(identity.authSubject, input.operationId, input.expectedVersion, input.defaultLevel)
    }
}
