package com.kostolany.server.assets.api

import com.kostolany.server.assets.application.ImageCandidates
import com.kostolany.server.assets.application.ImageCandidatesPage
import com.kostolany.server.assets.infrastructure.UnsplashProperties
import com.kostolany.server.shared.api.AppEndpointPolicy
import com.kostolany.server.shared.api.PageParameters
import com.kostolany.server.shared.api.invalidCatalogCursor
import com.kostolany.server.shared.api.queryInvalid
import com.kostolany.server.shared.application.EcmaText
import com.kostolany.server.shared.application.VerifiedIdentity
import jakarta.servlet.http.HttpServletRequest
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RestController
import java.text.Normalizer

/** 인증된 편집기에 Unsplash 사진 후보만 조회하는 HTTP 경로를 제공한다. */
@RestController
class ImageCandidatesController(private val candidates: ImageCandidates) {
    private val trimWhitespace = Regex("^[${EcmaText.WHITESPACE_CHARACTERS}]+|[${EcmaText.WHITESPACE_CHARACTERS}]+$")

    /** 원시 UTF-16 길이와 페이지를 확인하고 공급자 조회용 검색어를 만든다. */
    @GetMapping("/v1/assets/image-candidates")
    fun read(@AuthenticationPrincipal identity: VerifiedIdentity, request: HttpServletRequest): ImageCandidatesPage {
        val parameters = PageParameters(request, setOf("provider", "q", "limit", "cursor"))
        if (parameters.value("provider") != "unsplash") queryInvalid("/provider")
        val rawQuery = request.getParameter("q").orEmpty()
        if (rawQuery.length > 100) queryInvalid("/q")
        val input = parameters.page(::invalidCatalogCursor)
        if (input.limit > 30) queryInvalid("/limit")
        val query = Normalizer.normalize(rawQuery, Normalizer.Form.NFC).replace(trimWhitespace, "")
        return candidates.read(identity.authSubject, query, input)
    }
}

/** 후보 조회 경로와 공급자 비밀 설정만 등록한다. */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(UnsplashProperties::class)
class ImageCandidateEndpoints {
    /** 사진 후보 GET에 인증과 본문 거절 정책을 적용한다. */
    @Bean
    fun imageCandidatesPolicy(): AppEndpointPolicy = AppEndpointPolicy("GET", "/v1/assets/image-candidates")
}
