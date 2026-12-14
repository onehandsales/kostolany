package com.kostolany.server.media.api

import com.kostolany.server.media.application.AudioPreparationView
import com.kostolany.server.media.application.AudioPreparations
import com.kostolany.server.media.application.PrepareAudio
import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.shared.api.AppEndpointPolicy
import com.kostolany.server.shared.api.FieldError
import com.kostolany.server.shared.api.PageParameters
import com.kostolany.server.shared.application.VerifiedIdentity
import jakarta.servlet.http.HttpServletRequest
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

private const val PREPARE_PATH = "/v1/me/audio-preparations"
private const val PREPARATION_PATH = "$PREPARE_PATH/{preparationId}"
private const val UUID_V4 = "[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}"
private val contentVersionPattern = Regex("cv1:$UUID_V4:(body|elementary|middle|high|adult)")

/** 현재 로그인 계정의 명시적 음원 준비와 읽기 전용 확인 경로다. */
@RestController
internal class AudioPreparationController(private val commands: AudioPreparations) {
    /** HTTP 입력을 검증하고 새 접수의 상태 코드를 반환한다. */
    @PostMapping(PREPARE_PATH, consumes = ["application/json"])
    fun prepare(@AuthenticationPrincipal identity: VerifiedIdentity, @RequestBody input: PrepareAudio, request: HttpServletRequest): ResponseEntity<AudioPreparationView> {
        PageParameters(request, emptySet())
        if (!contentVersionPattern.matches(input.contentVersion)) invalidAudioField("/contentVersion")
        if (input.voiceId.length !in 1..64 || input.voiceId.any { it.code !in 1..127 }) invalidAudioField("/voiceId")
        if (input.voiceCatalogVersion.length !in 1..64 || input.voiceCatalogVersion.any { it.code !in 1..127 }) invalidAudioField("/voiceCatalogVersion")
        val response = commands.prepare(identity.authSubject, input)
        return ResponseEntity.status(if (response.accepted) HttpStatus.ACCEPTED else HttpStatus.OK).body(response.result)
    }

    /** 정규 준비 식별자만 허용하고 현재 계정의 상태를 반환한다. */
    @GetMapping(PREPARATION_PATH)
    fun status(@AuthenticationPrincipal identity: VerifiedIdentity, @PathVariable preparationId: String, request: HttpServletRequest): AudioPreparationView {
        PageParameters(request, emptySet())
        if (!Regex(UUID_V4, RegexOption.IGNORE_CASE).matches(preparationId)) invalidAudioField("/preparationId")
        return commands.status(identity.authSubject, UUID.fromString(preparationId))
    }
}

/** 음원 경로에 공통 인증과 본문 경계를 적용한다. */
@Configuration(proxyBeanMethods = false)
internal class AudioPreparationEndpoints {
    /** 음원 바이트를 받지 않는 접수 본문의 최대 크기다. */
    @Bean
    fun prepareAudioPolicy() = AppEndpointPolicy("POST", PREPARE_PATH, maxBodyBytes = 8 * 1024)

    /** 결과 조회에 인증과 GET 본문 제한을 적용한다. */
    @Bean
    fun audioPreparationStatusPolicy() = AppEndpointPolicy("GET", PREPARATION_PATH)
}

/** 잘못된 입력의 원문이나 내부 파일 위치를 응답에 담지 않는다. */
private fun invalidAudioField(path: String): Nothing = throw ApiFailure(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "요청 입력을 확인해 주세요.", fields = listOf(FieldError(path, "INVALID", "허용 조건을 확인해 주세요.")))
