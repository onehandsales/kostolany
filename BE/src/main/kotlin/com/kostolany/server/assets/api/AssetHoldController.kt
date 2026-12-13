package com.kostolany.server.assets.api

import com.kostolany.server.assets.application.AssetHoldWrite
import com.kostolany.server.assets.application.AssetHolds
import com.kostolany.server.assets.application.PutAssetHold
import com.kostolany.server.shared.api.AppEndpointPolicy
import com.kostolany.server.shared.api.PageParameters
import com.kostolany.server.shared.api.queryInvalid
import com.kostolany.server.shared.application.VerifiedIdentity
import jakarta.servlet.http.HttpServletRequest
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

private const val HOLD_PATH = "/v1/me/asset-holds/{holdId}"

/** 인증된 본인 보유의 갱신과 명시 해제만 제공한다. */
@RestController
class AssetHoldController(private val holds: AssetHolds) {
    /** 본문의 기대 버전과 현재 편집 세션에 보유 집합을 결속한다. */
    @PutMapping(HOLD_PATH, consumes = ["application/json"])
    fun put(@AuthenticationPrincipal identity: VerifiedIdentity, @PathVariable holdId: UUID, @RequestBody input: PutAssetHold, request: HttpServletRequest): AssetHoldWrite {
        PageParameters(request, emptySet())
        return holds.put(identity.authSubject, holdId, input)
    }

    /** 해제 재시도는 하나의 강한 버전 ETag와 명령 키만 받는다. */
    @DeleteMapping(HOLD_PATH)
    fun release(@AuthenticationPrincipal identity: VerifiedIdentity, @PathVariable holdId: UUID, request: HttpServletRequest): AssetHoldWrite {
        PageParameters(request, emptySet())
        val raw = header(request, "Idempotency-Key")
        val operation = runCatching { UUID.fromString(raw) }.getOrNull()
        if (operation == null || operation.version() != 4 || operation.variant() != 2 || !operation.toString().equals(raw, ignoreCase = true)) queryInvalid("/headers/Idempotency-Key")
        val match = Regex("\"([1-9][0-9]{0,15})\"").matchEntire(header(request, "If-Match"))
        val version = match?.groupValues?.get(1)?.toLongOrNull()?.takeIf { it <= 9007199254740991L } ?: queryInvalid("/headers/If-Match")
        return holds.release(identity.authSubject, holdId, operation, version)
    }

    /** 동일 이름이 반복된 헤더에서 임의의 첫 값을 선택하지 않는다. */
    private fun header(request: HttpServletRequest, name: String): String = request.getHeaders(name).toList().singleOrNull() ?: queryInvalid("/headers/$name")
}

/** 두 보유 명령의 회원 인증과 본문 전송 경계를 등록한다. */
@Configuration(proxyBeanMethods = false)
class AssetHoldEndpoints {
    /** 최대 사진 UUID 집합을 기존 JSON 명령의 크기 제한에서 처리한다. */
    @Bean
    fun putAssetHoldPolicy(): AppEndpointPolicy = AppEndpointPolicy("PUT", HOLD_PATH, maxBodyBytes = 64 * 1024)

    /** 본문 없는 해제에 공통 전송 검사를 적용한다. */
    @Bean
    fun releaseAssetHoldPolicy(): AppEndpointPolicy = AppEndpointPolicy("DELETE", HOLD_PATH)
}
