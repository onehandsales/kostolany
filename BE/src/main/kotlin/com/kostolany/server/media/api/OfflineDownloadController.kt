package com.kostolany.server.media.api

import com.kostolany.server.media.application.DownloadManifest
import com.kostolany.server.media.application.DownloadPackage
import com.kostolany.server.media.application.DownloadRequest
import com.kostolany.server.media.application.OFFLINE_SAFE_INTEGER
import com.kostolany.server.media.application.OfflineDownloadQueries
import com.kostolany.server.media.application.offlineHashPattern
import com.kostolany.server.media.infrastructure.OFFLINE_GRANT_LIMIT
import com.kostolany.server.media.infrastructure.invalidOfflineCursor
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
import org.springframework.web.bind.annotation.RestController
import java.util.Collections
import java.util.UUID

private const val MANIFEST_PATH = "/v1/me/lists/{listId}/download-manifest"
private const val PACKAGE_PATH = "/v1/me/lists/{listId}/download-stories/{storyId}"
private const val OFFLINE_UUID = "[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}"
private val uuidSyntax = Regex(OFFLINE_UUID, RegexOption.IGNORE_CASE)
private val bodyVersion = Regex("cv1:$OFFLINE_UUID:(body|elementary|middle|high|adult)")

/** 현재 본인 목록의 오프라인 manifest와 한 글의 완전한 자료를 반환한다. */
@RestController
internal class OfflineDownloadController(private val downloads: OfflineDownloadQueries) {
    /** 목록 조회 조건과 서명 페이지 형식을 검증한다. */
    @GetMapping(MANIFEST_PATH)
    fun manifest(@AuthenticationPrincipal identity: VerifiedIdentity, @PathVariable listId: String, request: HttpServletRequest): DownloadManifest {
        val params = PageParameters(request, setOf("knownListVersion", "limit", "cursor"))
        val version = params.value("knownListVersion")?.let {
            it.takeIf { value -> value.matches(Regex("[0-9]+")) }?.toLongOrNull()?.takeIf { number -> number in 1..OFFLINE_SAFE_INTEGER }
                ?: queryInvalid("/knownListVersion")
        }
        return downloads.manifest(identity.authSubject, pathId(listId, "/listId"), version, params.page(::invalidOfflineCursor))
    }

    /** 토큰은 지정 헤더에서만 읽으며 중복 값과 내부 오류 원문을 허용하지 않는다. */
    @GetMapping(PACKAGE_PATH)
    fun download(@AuthenticationPrincipal identity: VerifiedIdentity, @PathVariable listId: String, @PathVariable storyId: String, request: HttpServletRequest): DownloadPackage {
        val params = PageParameters(request, setOf("snapshotId", "incarnationId", "contentVersion"))
        val snapshot = params.value("snapshotId")?.takeIf(offlineHashPattern::matches) ?: queryInvalid("/snapshotId")
        val incarnation = pathId(params.value("incarnationId"), "/incarnationId")
        val version = params.value("contentVersion")?.takeIf(bodyVersion::matches) ?: queryInvalid("/contentVersion")
        val grant = Collections.list(request.getHeaders("X-Offline-Grant")).singleOrNull()
            ?.takeIf { it.length in 1..OFFLINE_GRANT_LIMIT && it.all { c -> c.code in 33..126 && c != ',' } } ?: queryInvalid("/X-Offline-Grant")
        return downloads.download(identity.authSubject, DownloadRequest(pathId(listId, "/listId"), pathId(storyId, "/storyId"), snapshot, incarnation, version, grant))
    }

    /** 축약 UUID를 표준 경로와 동일한 자원으로 취급하지 않는다. */
    private fun pathId(value: String?, name: String): UUID = value?.takeIf(uuidSyntax::matches)?.let(UUID::fromString) ?: queryInvalid(name)
}

/** 두 조회에 공통 보호 정책과 입력 본문 거절을 적용한다. */
@Configuration(proxyBeanMethods = false)
internal class OfflineDownloadEndpoints {
    /** manifest에는 초기화 계정 인증이 필요하다. */
    @Bean
    fun offlineManifestPolicy() = AppEndpointPolicy("GET", MANIFEST_PATH)

    /** 자료 전달은 별도의 grant가 있어도 공통 앱 인증을 요구한다. */
    @Bean
    fun offlinePackagePolicy() = AppEndpointPolicy("GET", PACKAGE_PATH)
}
