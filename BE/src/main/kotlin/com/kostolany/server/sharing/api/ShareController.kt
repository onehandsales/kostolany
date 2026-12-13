package com.kostolany.server.sharing.api

import com.fasterxml.jackson.annotation.JsonProperty
import com.kostolany.server.catalog.application.Target
import com.kostolany.server.shared.api.AppEndpointPolicy
import com.kostolany.server.shared.api.PageParameters
import com.kostolany.server.shared.api.queryInvalid
import com.kostolany.server.shared.application.VerifiedIdentity
import com.kostolany.server.shared.application.database
import com.kostolany.server.sharing.application.FriendGrantResult
import com.kostolany.server.sharing.application.FriendLinkIssuance
import com.kostolany.server.sharing.application.ResolvedLink
import com.kostolany.server.sharing.application.ShareAddress
import com.kostolany.server.sharing.application.SharePassage
import com.kostolany.server.sharing.application.ShareQueries
import com.kostolany.server.sharing.application.isBlankShareText
import jakarta.servlet.http.HttpServletRequest
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

/** 공유 주소는 타입이 있는 대상과 누락할 수 없는 nullable 구절만 받는다. */
data class ShareAddressRequest(val target: Target, @param:JsonProperty(required = true) val passage: SharePassage?)

/** Friend Link는 최초 의도를 식별하는 명령 ID만 본문으로 받는다. */
data class FriendLinkRequest(val operationId: UUID)

/** 링크의 query와 fragment를 포함한 전체 주소를 JSON 본문으로 전달한다. */
data class ResolveShareRequest(val url: String)

/** 주소 조회는 인증을 선택하되 잘못된 세션을 익명으로 해석하지 않는다. */
@RestController
class ShareController(private val queries: ShareQueries, private val friendLinks: FriendLinkIssuance) {
    /** 허용 입력만 현재 대상과 구절 조회에 전달한다. */
    @PostMapping("/v1/share-addresses/query")
    fun address(@AuthenticationPrincipal identity: VerifiedIdentity?, @RequestBody input: ShareAddressRequest, request: HttpServletRequest): ShareAddress {
        PageParameters(request, emptySet())
        input.passage?.let {
            if (it.contentVersion.length !in 1..96 || isBlankShareText(it.contentVersion) || !validShareInput(it.contentVersion)) queryInvalid("/passage/contentVersion")
            if (it.start < 0) queryInvalid("/passage/start")
            if (it.end <= it.start) queryInvalid("/passage/end")
            if (isBlankShareText(it.text) || !validShareInput(it.text)) queryInvalid("/passage/text")
        }
        return database(false) { queries.address(identity?.authSubject, input.target, input.passage) }
    }

    /** 실제 최초 발급과 응답 유실 후 재호출을 같은 명령으로 처리한다. */
    @PostMapping("/v1/stories/{storyId}/friend-links")
    fun issue(@PathVariable storyId: UUID, @AuthenticationPrincipal identity: VerifiedIdentity, @RequestBody input: FriendLinkRequest, request: HttpServletRequest): FriendGrantResult {
        PageParameters(request, emptySet())
        return database(true) { friendLinks.issue(identity.authSubject, storyId, input.operationId) }
    }

    /** 채널에서 받은 링크는 수신자의 현재 공개 및 개인 접근 경계로 다시 검증한다. */
    @PostMapping("/v1/share-links/resolve")
    fun resolve(@AuthenticationPrincipal identity: VerifiedIdentity?, @RequestBody input: ResolveShareRequest, request: HttpServletRequest): ResolvedLink {
        PageParameters(request, emptySet())
        return database(false) { queries.resolve(identity?.authSubject, input.url) }
    }
}

/** JSON의 NUL과 짝이 없는 서러게이트를 입력 단계에서 거절한다. */
private fun validShareInput(value: String): Boolean = value.codePoints().noneMatch { it == 0 || it in 0xD800..0xDFFF }

/** 공개 공유 조회를 기존 인증 및 JSON 전송 한도에 연결한다. */
@Configuration(proxyBeanMethods = false)
class ShareEndpoints {
    /** 주소 조회 POST는 게스트를 허용하고 크기가 제한된 본문을 요구한다. */
    @Bean
    fun shareAddressPolicy() = AppEndpointPolicy("POST", "/v1/share-addresses/query", authenticationRequired = false, maxBodyBytes = 65536)

    /** 발급에는 인증 계정과 크기가 제한된 본문이 필요하다. */
    @Bean
    fun friendLinkPolicy() = AppEndpointPolicy("POST", "/v1/stories/{storyId}/friend-links", maxBodyBytes = 65536)

    /** 수신자 확인은 게스트도 크기가 제한된 URL 본문으로 수행한다. */
    @Bean
    fun resolveSharePolicy() = AppEndpointPolicy("POST", "/v1/share-links/resolve", authenticationRequired = false, maxBodyBytes = 65536)
}
