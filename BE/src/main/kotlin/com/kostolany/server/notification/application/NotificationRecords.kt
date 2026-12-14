package com.kostolany.server.notification.application

import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.shared.api.RetryHint
import org.springframework.http.HttpStatus
import java.time.Instant
import java.util.UUID

internal const val INBOX_CURSOR_MAX = 4096
internal const val READ_PROOF_MAX = 2048
internal const val NOTIFICATION_VERSION_MAX = 9007199254740991L

/** 현재 공개 소유자의 종류와 식별자를 함께 보존한다. */
internal data class NotificationOwner(val kind: String, val id: UUID)

/** 목적지 종류마다 허용한 식별자만 직렬화한다. */
internal sealed interface NotificationTarget {
    val kind: String

    /** 프로필과 본문 이동에는 대상 ID만 필요하다. */
    data class Resource(override val kind: String, val id: UUID) : NotificationTarget

    /** 목록을 열 때 현재 소유 종류도 확인한다. */
    data class ListTarget(val id: UUID, val owner: NotificationOwner, override val kind: String = "list") : NotificationTarget

    /** 응답과 상위 글을 함께 확인하는 목적지다. */
    data class Response(val storyId: UUID, val responseId: UUID, override val kind: String = "response") : NotificationTarget
}

/** 수신자 행의 현재 읽음 상태와 불변 사건을 보존한다. */
internal data class NotificationRecord(val id: UUID, val actor: UUID, val event: UUID, val kind: String, val target: NotificationTarget, val occurredAt: Instant, val readAt: Instant?, val version: Long)

/** 발생 시각 동률에서 다음 조회 기준이 되는 행 식별자를 유지한다. */
internal data class InboxPosition(val occurredAt: Instant, val id: UUID)

/** 현재 공개 프로필에서 허용한 최소 표시 자료다. */
internal data class NotificationActor(val id: UUID, val name: String, val photoAssetId: UUID?, val avatarBundleKey: String?)

/** 목적지가 사라져도 사건과 읽음 원본을 페이지에 유지한다. */
internal data class NotificationRow(val id: UUID, val eventId: UUID, val occurredAt: Instant, val read: Boolean, val readAt: Instant?, val version: Long, val availability: String, val kind: String, val actor: NotificationActor?, val subject: String?, val target: NotificationTarget?)

/** 같은 스냅샷의 페이지를 전달하고 진단 문자열에서 목록과 커서를 숨긴다. */
internal class NotificationInbox(val userId: UUID, val version: Long, val notifications: List<NotificationRow>, val unreadCount: Long, val nextCursor: String?)

/** 현재 목적지와 세션 전용 증거를 JSON으로 전달하고 진단 문자열에서 숨긴다. */
internal class NotificationDestination(val notificationId: UUID, val target: NotificationTarget, val readProof: String)

/** 읽음 명령이 확정한 시각과 현재 알림함 세대를 함께 반환한다. */
internal data class NotificationReadState(val notificationId: UUID, val version: Long, val read: Boolean, val readAt: Instant, val inboxVersion: Long, val unreadCount: Long)

/** 과거 명령의 적용 버전과 현재 읽음 결과를 구분한다. */
internal data class NotificationReadResult(val operationId: UUID, val appliedVersion: Long, val replayed: Boolean, val current: NotificationReadState)

/** 타인의 행과 없는 행을 같은 실패로 표현한다. */
internal fun notificationMissing(): Nothing = throw ApiFailure(HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND", "알림을 찾을 수 없어요.")

/** 본인 알림의 상세 제한 사유와 비공개 자료를 숨긴다. */
internal fun destinationUnavailable(): Nothing = throw ApiFailure(HttpStatus.NOT_FOUND, "DESTINATION_UNAVAILABLE", "대상을 열 수 없어요.", RetryHint.RELOAD)

/** 서명이나 사용 문맥이 맞지 않는 페이지 위치를 거절한다. */
internal fun invalidInboxCursor(): Nothing = throw ApiFailure(HttpStatus.BAD_REQUEST, "CURSOR_INVALID", "알림 조회 위치를 확인해 주세요.")

/** 원본 세대가 바뀌거나 조회 창이 끝나면 첫 페이지를 요구한다. */
internal fun inboxChanged(): Nothing = throw ApiFailure(HttpStatus.CONFLICT, "INBOX_CHANGED", "알림을 새로 불러와 주세요.", RetryHint.RELOAD)

/** 서명 원문 대신 읽음 전용 상태 갱신을 안내한다. */
internal fun invalidReadProof(): Nothing = throw ApiFailure(HttpStatus.CONFLICT, "READ_PROOF_INVALID", "알림의 이동 상태를 다시 확인해 주세요.", RetryHint.RELOAD)
