package com.kostolany.server.notification.api

import com.kostolany.server.notification.application.INBOX_CURSOR_MAX
import com.kostolany.server.notification.application.NotificationDestination
import com.kostolany.server.notification.application.NotificationInbox
import com.kostolany.server.notification.application.NotificationInboxService
import com.kostolany.server.notification.application.NotificationReadResult
import com.kostolany.server.notification.application.READ_PROOF_MAX
import com.kostolany.server.notification.application.invalidInboxCursor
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

private const val INBOX = "/v1/me/notifications"
private const val DESTINATION = "$INBOX/{notificationId}/destination"
private const val MARK_READ = "$INBOX/{notificationId}/read"

/** 읽음 목적과 증거를 검증하되 진단 문자열에 요청 값을 싣지 않는다. */
internal class MarkNotificationRead(val operationId: UUID, val read: Boolean, val readProof: String)

/** HTTP 경계에서 알림 조회와 읽음 입력을 검사하고 상태 변경은 서비스에 맡긴다. */
@RestController
internal class NotificationInboxController(private val notifications: NotificationInboxService) {
    /** 공통 페이지 파서에 알림함의 별도 cursor 한도를 적용한다. */
    @GetMapping(INBOX)
    fun inbox(@AuthenticationPrincipal identity: VerifiedIdentity, request: HttpServletRequest): NotificationInbox = notifications.inbox(identity, PageParameters(request, setOf("limit", "cursor")).page(INBOX_CURSOR_MAX, ::invalidInboxCursor))

    /** 허용하지 않은 query를 막고 검증된 현재 세션을 전달한다. */
    @GetMapping(DESTINATION)
    fun destination(@AuthenticationPrincipal identity: VerifiedIdentity, @PathVariable notificationId: UUID, request: HttpServletRequest): NotificationDestination {
        PageParameters(request, emptySet())
        return notifications.destination(identity, notificationId)
    }

    /** 읽음 해제나 증거 원문이 누락된 명령을 저장하지 않는다. */
    @PutMapping(MARK_READ)
    fun read(@AuthenticationPrincipal identity: VerifiedIdentity, @PathVariable notificationId: UUID, @RequestBody body: MarkNotificationRead, request: HttpServletRequest): NotificationReadResult {
        PageParameters(request, emptySet())
        if (!body.read) queryInvalid("/read")
        if (body.readProof.length !in 1..READ_PROOF_MAX || body.readProof.any { it.code !in 1..127 }) queryInvalid("/readProof")
        return notifications.mark(identity, notificationId, body.operationId, body.readProof)
    }
}

/** 세 경로를 앱 JWT와 공통 본문·캐시 검사에 등록한다. */
@Configuration(proxyBeanMethods = false)
internal class NotificationInboxPolicies {
    /** 알림함 GET 요청에는 본문을 허용하지 않는다. */
    @Bean
    fun notificationInboxPolicy() = AppEndpointPolicy("GET", INBOX)

    /** 목적지 GET 요청은 현재 본인 인증이 필요하다. */
    @Bean
    fun notificationDestinationPolicy() = AppEndpointPolicy("GET", DESTINATION)

    /** 읽음 명령에 기존 64KiB JSON 상한을 적용한다. */
    @Bean
    fun notificationReadPolicy() = AppEndpointPolicy("PUT", MARK_READ, maxBodyBytes = 64 * 1024)
}
