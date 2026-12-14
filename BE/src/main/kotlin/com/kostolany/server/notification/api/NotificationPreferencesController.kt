package com.kostolany.server.notification.api

import com.fasterxml.jackson.annotation.JsonProperty
import com.fasterxml.jackson.databind.JsonNode
import com.kostolany.server.notification.application.NotificationPreferenceResult
import com.kostolany.server.notification.application.NotificationPreferences
import com.kostolany.server.notification.application.NotificationPreferencesSnapshot
import com.kostolany.server.notification.application.PreferenceField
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
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

private const val PREFERENCES_PATH = "/v1/me/notification-preferences"
private const val PREFERENCE_PATH = "$PREFERENCES_PATH/{field}"

/** 선호 값의 JSON 타입을 보존하고 진단 문자열에 요청 값을 싣지 않는다. */
internal class SetNotificationPreference(val operationId: UUID, @param:JsonProperty(required = true) val expectedFieldVersion: Long, val value: JsonNode)

/** 본인 수신 선호 조회와 한 필드 변경을 알림 application에 위임한다. */
@RestController
internal class NotificationPreferencesController(private val preferences: NotificationPreferences) {
    /** 쿼리를 받지 않고 인증 대상의 전체 필드를 반환한다. */
    @GetMapping(PREFERENCES_PATH)
    fun read(@AuthenticationPrincipal identity: VerifiedIdentity, request: HttpServletRequest): NotificationPreferencesSnapshot {
        PageParameters(request, emptySet())
        return preferences.read(identity)
    }

    /** 허용 키와 값의 조합 및 음수 기대 버전을 HTTP 경계에서 거절한다. */
    @PutMapping(PREFERENCE_PATH)
    fun set(@AuthenticationPrincipal identity: VerifiedIdentity, @PathVariable field: String, @RequestBody body: SetNotificationPreference, request: HttpServletRequest): NotificationPreferenceResult {
        PageParameters(request, emptySet())
        val key = PreferenceField.find(field) ?: queryInvalid("/field")
        if (body.expectedFieldVersion < 0) queryInvalid("/expectedFieldVersion")
        val value = when {
            body.value.isBoolean -> body.value.booleanValue()
            body.value.isTextual -> body.value.textValue()
            else -> queryInvalid("/value")
        }
        if (!key.type.accepts(value)) queryInvalid("/value")
        return preferences.set(identity, body.operationId, key, body.expectedFieldVersion, value)
    }
}

/** 수신 선호 요청을 기존 앱 JWT·본문 크기·캐시 정책에 등록한다. */
@Configuration(proxyBeanMethods = false)
internal class NotificationPreferencePolicies {
    /** 전체 선호 GET은 본문을 허용하지 않는다. */
    @Bean
    fun notificationPreferencesGetPolicy() = AppEndpointPolicy("GET", PREFERENCES_PATH)

    /** 단일 필드 PUT은 공통 64KiB JSON 한도를 사용한다. */
    @Bean
    fun notificationPreferenceSetPolicy() = AppEndpointPolicy("PUT", PREFERENCE_PATH, maxBodyBytes = 64 * 1024)
}
