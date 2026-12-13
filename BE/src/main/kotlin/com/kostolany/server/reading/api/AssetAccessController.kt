package com.kostolany.server.reading.api

import com.kostolany.server.assets.application.AssetAccessResult
import com.kostolany.server.reading.application.AssetAccessInput
import com.kostolany.server.reading.application.AssetReferenceContext
import com.kostolany.server.reading.application.ReferencedAssetAccess
import com.kostolany.server.shared.api.AppEndpointPolicy
import com.kostolany.server.shared.api.PageParameters
import com.kostolany.server.shared.api.queryInvalid
import com.kostolany.server.shared.application.VerifiedIdentity
import jakarta.servlet.http.HttpServletRequest
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

/** 자산 읽기에는 문맥의 식별자와 확인한 버전만 받는다. */
@RestController
class AssetAccessController(private val access: ReferencedAssetAccess) {
    /** 필수 버전과 공유 링크는 글 문맥에만 허용한다. */
    @GetMapping("/v1/assets/{assetId}/access")
    fun read(
        @PathVariable assetId: UUID,
        @RequestParam contextId: UUID,
        @RequestParam(required = false) expectedAssetVersion: Long?,
        @AuthenticationPrincipal identity: VerifiedIdentity?,
        request: HttpServletRequest,
    ): AssetAccessResult {
        val query = PageParameters(request, setOf("context", "contextId", "expectedAssetVersion", "contentVersion", "friendLinkToken"))
        val context = when (query.value("context")) {
            "profile" -> AssetReferenceContext.PROFILE
            "story" -> AssetReferenceContext.STORY
            "draft" -> AssetReferenceContext.DRAFT
            "preparation" -> AssetReferenceContext.PREPARATION
            else -> queryInvalid("/query/context")
        }
        if (expectedAssetVersion != null && expectedAssetVersion < 1) queryInvalid("/query/expectedAssetVersion")
        val version = query.value("contentVersion")
        val friend = friendToken(query)
        if (context == AssetReferenceContext.STORY) {
            if (version == null || version.length > 96) queryInvalid("/query/contentVersion")
        } else {
            if (version != null) queryInvalid("/query/contentVersion")
            if (friend != null) queryInvalid("/query/friendLinkToken")
        }
        return access.read(identity?.authSubject, assetId, AssetAccessInput(context, contextId, expectedAssetVersion, version, friend))
    }
}

/** 사진 조회의 선택 인증과 공통 본문 검사에 제품 경로를 등록한다. */
@Configuration(proxyBeanMethods = false)
class AssetAccessEndpoint {
    /** 공개 문맥의 guest를 허용하며 전달된 bearer는 공통 경계에서 검증한다. */
    @Bean
    fun assetAccessPolicy(): AppEndpointPolicy = AppEndpointPolicy("GET", "/v1/assets/{assetId}/access", authenticationRequired = false)
}
