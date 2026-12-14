package com.kostolany.server.media.api

import com.kostolany.server.media.application.AudioVoiceList
import com.kostolany.server.media.application.AudioVoices
import com.kostolany.server.membership.application.membershipDatabase
import com.kostolany.server.shared.api.AppEndpointPolicy
import com.kostolany.server.shared.api.PageParameters
import com.kostolany.server.shared.api.queryInvalid
import com.kostolany.server.shared.application.VerifiedIdentity
import jakarta.servlet.http.HttpServletRequest
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RestController

private const val AUDIO_VOICES_PATH = "/v1/audio/voices"

/** 검증된 앱 계정에서 현재 선택 가능한 논리 음성 사전을 조회한다. */
@RestController
internal class AudioVoicesController(private val voices: AudioVoices) {
    /** 원시 검색어를 제한하고 빈 값과 생략을 전체 사전 조회로 처리한다. */
    @GetMapping(AUDIO_VOICES_PATH)
    fun list(@AuthenticationPrincipal identity: VerifiedIdentity, request: HttpServletRequest): AudioVoiceList {
        PageParameters(request, setOf("q"))
        val query = request.getParameter("q").orEmpty()
        if (query.length > 100 || '\u0000' in query || !Charsets.UTF_8.newEncoder().canEncode(query)) queryInvalid("/q")
        return membershipDatabase { voices.list(identity.authSubject, query) }
    }
}

/** 음성 목록에 공통 JWT 검증, 본문 제한, 요청 식별과 캐시 정책을 적용한다. */
@Configuration(proxyBeanMethods = false)
internal class AudioVoicesEndpoints {
    /** GET 음성 목록의 인증 필수 경로를 등록한다. */
    @Bean
    fun audioVoicesPolicy() = AppEndpointPolicy("GET", AUDIO_VOICES_PATH)
}
