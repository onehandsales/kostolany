package com.kostolany.server.assets.api

import com.fasterxml.jackson.annotation.JsonSetter
import com.fasterxml.jackson.annotation.Nulls
import com.kostolany.server.assets.application.AssetPreparationInput
import com.kostolany.server.assets.application.AssetPreparationResult
import com.kostolany.server.assets.application.AssetPreparations
import com.kostolany.server.assets.infrastructure.StorageSigningProperties
import com.kostolany.server.shared.api.AppEndpointPolicy
import com.kostolany.server.shared.api.PageParameters
import com.kostolany.server.shared.application.VerifiedIdentity
import jakarta.servlet.http.HttpServletRequest
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

/** 로컬 사진 준비에서 크기와 치수의 선언값만 받는다. */
data class LocalPhotoRequest(val mimeType: String, val byteSize: Long, val width: Long, val height: Long)

/** 선택형 요청 필드는 생략만 허용하고 명시적인 널 값은 거절한다. */
class AssetPreparationRequest(
    val operationId: UUID,
    val purpose: String,
    val origin: String,
    @param:JsonSetter(nulls = Nulls.FAIL) val file: LocalPhotoRequest? = null,
    @param:JsonSetter(nulls = Nulls.FAIL) val selectionToken: String? = null,
    @param:JsonSetter(nulls = Nulls.FAIL) val recoveryOfAssetId: UUID? = null,
)

/** 인증된 본인의 자산 준비 명령을 접수한다. */
@RestController
class AssetPreparationController(private val preparations: AssetPreparations) {
    /** 요청을 명령으로 변환하고 최초 접수와 재확인의 상태 코드를 구분한다. */
    @PostMapping("/v1/me/asset-preparations", consumes = ["application/json"])
    fun prepare(@AuthenticationPrincipal identity: VerifiedIdentity, @RequestBody input: AssetPreparationRequest, request: HttpServletRequest): ResponseEntity<AssetPreparationResult> {
        PageParameters(request, emptySet())
        val file = input.file?.let { AssetPreparationInput.File(it.mimeType, it.byteSize, it.width, it.height) }
        val command = AssetPreparationInput(input.operationId, input.purpose, input.origin, file, input.selectionToken, input.recoveryOfAssetId)
        val result = preparations.prepare(identity.authSubject, command)
        return ResponseEntity.status(if (result.replayed) HttpStatus.OK else HttpStatus.CREATED).body(result)
    }
}

/** 자산 준비 경로에 인증과 명령 JSON 한도를 적용한다. */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(StorageSigningProperties::class)
class AssetPreparationEndpoints {
    /** 사진 바이트를 받지 않는 준비 명령의 요청 본문을 제한한다. */
    @Bean
    fun assetPreparationPolicy(): AppEndpointPolicy = AppEndpointPolicy("POST", "/v1/me/asset-preparations", maxBodyBytes = 64 * 1024)
}
