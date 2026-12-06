package com.kostolany.server.account.api

import com.fasterxml.jackson.annotation.JsonProperty
import com.kostolany.server.account.application.AccountWriteResult
import com.kostolany.server.account.application.ProfileService
import com.kostolany.server.account.domain.ProfileSnapshot
import com.kostolany.server.shared.application.VerifiedIdentity
import jakarta.servlet.http.HttpServletRequest
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

/** 전체 프로필 snapshot을 요구하며 명시적인 사진 null만 제거로 해석한다. */
data class ProfileRequest(val operationId: UUID, val expectedVersion: Long, val name: String, val bio: String, val pronouns: List<String>, @param:JsonProperty(required = true) val photoAssetId: UUID?)

/** 본인 프로필의 조회와 최종 Save만 제공하며 공개 작가 조회와 파일 업로드를 만들지 않는다. */
@RestController
class ProfileController(private val service: ProfileService) {
    /** 미초기화 계정과 무결성 실패를 application 계약대로 구분한다. */
    @GetMapping("/v1/me/profile")
    fun read(@AuthenticationPrincipal identity: VerifiedIdentity, request: HttpServletRequest): ProfileSnapshot {
        noQuery(request)
        return service.read(identity.authSubject)
    }

    /** 입력의 소유자를 받지 않고 검증한 현재 신원의 전체 snapshot만 저장한다. */
    @PutMapping("/v1/me/profile")
    fun save(@AuthenticationPrincipal identity: VerifiedIdentity, @RequestBody input: ProfileRequest, request: HttpServletRequest): AccountWriteResult<ProfileSnapshot> {
        noQuery(request)
        return service.save(identity.authSubject, input.operationId, input.expectedVersion, input.name, input.bio, input.pronouns, input.photoAssetId)
    }
}
