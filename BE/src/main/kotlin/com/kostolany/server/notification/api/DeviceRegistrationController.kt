package com.kostolany.server.notification.api

import com.kostolany.server.notification.application.ConfirmDevice
import com.kostolany.server.notification.application.DeviceCommand
import com.kostolany.server.notification.application.DeviceRegistration
import com.kostolany.server.notification.application.DeviceRegistrations
import com.kostolany.server.notification.application.DeviceWrite
import com.kostolany.server.notification.application.NOTIFICATION_VERSION_MAX
import com.kostolany.server.notification.application.RegisterDevice
import com.kostolany.server.notification.application.RemoveDevice
import com.kostolany.server.notification.application.deviceSecret
import com.kostolany.server.notification.application.invalidInstallationProof
import com.kostolany.server.shared.api.AppEndpointPolicy
import com.kostolany.server.shared.api.PageParameters
import com.kostolany.server.shared.api.queryInvalid
import com.kostolany.server.shared.application.VerifiedIdentity
import jakarta.servlet.http.HttpServletRequest
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

private const val DEVICE_PATH = "/v1/me/device-registrations/{installationId}"
private const val INSTALLATION_PROOF = "X-Installation-Proof"

/** 검증된 AppUser와 설치 비밀을 함께 요구하는 기기 등록 API다. */
@RestController
internal class DeviceRegistrationController(private val devices: DeviceRegistrations) {
    /** 서로 다른 JSON 명령을 검증하고 pending 접수와 확정 응답을 구분한다. */
    @PutMapping(DEVICE_PATH)
    fun put(@AuthenticationPrincipal identity: VerifiedIdentity, @PathVariable installationId: String, @RequestBody command: DeviceCommand, request: HttpServletRequest): ResponseEntity<DeviceWrite> {
        PageParameters(request, emptySet())
        val id = uuid(installationId, "/installationId")
        val proof = proof(request)
        if (command.registrationGeneration <= 0) queryInvalid("/registrationGeneration")
        val result = when (command) {
            is RegisterDevice -> {
                validate(command)
                devices.register(identity, id, proof, command)
            }
            is ConfirmDevice -> {
                if (deviceSecret(command.nonce) == null) queryInvalid("/nonce")
                devices.confirm(identity, id, proof, command)
            }
        }
        return ResponseEntity.status(if (command is RegisterDevice && result.current.challenge != null) 202 else 200).body(result)
    }

    /** 본문 없는 해제 명령은 검증된 단일 헤더만 사용한다. */
    @DeleteMapping(DEVICE_PATH)
    fun remove(@AuthenticationPrincipal identity: VerifiedIdentity, @PathVariable installationId: String, request: HttpServletRequest): DeviceWrite {
        PageParameters(request, emptySet())
        val id = uuid(installationId, "/installationId")
        val proof = proof(request)
        val operation = uuid(header(request, "Idempotency-Key"), "/headers/Idempotency-Key")
        val expected = generation(request, "X-Expected-Registration-Generation")
        val next = generation(request, "X-Registration-Generation")
        return devices.remove(identity, id, proof, RemoveDevice(operation, expected, next))
    }

    /** 현재 앱 계정과 설치 비밀로 복구 조회를 제한한다. */
    @GetMapping(DEVICE_PATH)
    fun get(@AuthenticationPrincipal identity: VerifiedIdentity, @PathVariable installationId: String, request: HttpServletRequest): DeviceRegistration {
        PageParameters(request, emptySet())
        return devices.get(identity, uuid(installationId, "/installationId"), proof(request))
    }

    /** 배포 환경과 OS 관찰의 허용 값 및 토큰의 nullable 관계를 검증한다. */
    private fun validate(input: RegisterDevice) {
        if (input.platform !in setOf("ios", "android")) queryInvalid("/platform")
        if (input.environment !in setOf("development", "production")) queryInvalid("/environment")
        if (input.permission !in setOf("granted", "denied", "undetermined", "unsupported")) queryInvalid("/permission")
        val token = input.providerToken
        if (input.permission == "granted") {
            if (token == null || token.length !in 1..4096 || token.any { it.code !in 1..127 }) queryInvalid("/providerToken")
        } else if (token != null) {
            queryInvalid("/providerToken")
        }
    }

    /** 실제 32바이트 설치 비밀만 검증에 전달한다. */
    private fun proof(request: HttpServletRequest): ByteArray = deviceSecret(header(request, INSTALLATION_PROOF)) ?: invalidInstallationProof()

    /** 축약 UUID와 v4가 아닌 식별자를 거절한다. */
    private fun uuid(raw: String, path: String): UUID = runCatching { UUID.fromString(raw) }.getOrNull()
        ?.takeIf { it.version() == 4 && it.variant() == 2 && it.toString().equals(raw, true) } ?: queryInvalid(path)

    /** 정규 십진 양의 안전 정수 세대만 허용한다. */
    private fun generation(request: HttpServletRequest, name: String): Long = header(request, name)
        .takeIf { it.matches(Regex("[1-9][0-9]{0,15}")) }?.toLongOrNull()?.takeIf { it <= NOTIFICATION_VERSION_MAX } ?: queryInvalid("/headers/$name")

    /** 빈 값과 중복 값을 하나의 요청 헤더로 보정하지 않는다. */
    private fun header(request: HttpServletRequest, name: String): String = request.getHeaders(name).toList().singleOrNull()
        ?.takeIf { it.isNotEmpty() } ?: queryInvalid("/headers/$name")
}

/** 기기 API 세 경로에 앱 JWT와 공통 전송 제한을 적용한다. */
@Configuration(proxyBeanMethods = false)
internal class DeviceRegistrationPolicies {
    /** 등록과 확인은 공통 64KiB 이내의 JSON만 받는다. */
    @Bean
    fun devicePutPolicy() = AppEndpointPolicy("PUT", DEVICE_PATH, maxBodyBytes = 64 * 1024)

    /** 명시 해제 명령에 본문을 허용하지 않는다. */
    @Bean
    fun deviceRemovePolicy() = AppEndpointPolicy("DELETE", DEVICE_PATH)

    /** 설치 복구 조회에 본문을 허용하지 않는다. */
    @Bean
    fun deviceGetPolicy() = AppEndpointPolicy("GET", DEVICE_PATH)
}
