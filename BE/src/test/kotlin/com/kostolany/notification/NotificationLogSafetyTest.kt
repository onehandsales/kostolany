package com.kostolany.notification

import com.kostolany.server.notification.api.MarkNotificationRead
import com.kostolany.server.notification.application.NotificationActor
import com.kostolany.server.notification.application.NotificationDestination
import com.kostolany.server.notification.application.NotificationInbox
import com.kostolany.server.notification.application.NotificationRow
import com.kostolany.server.notification.application.NotificationTarget
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Test
import org.springframework.core.log.LogFormatUtils
import java.time.Instant
import java.util.UUID

/** 알림 요청·응답을 진단 문자열로 바꿀 때 개인 데이터와 읽음 증거가 나타나지 않는지 확인한다. */
class NotificationLogSafetyTest {
    /** Spring MVC의 DEBUG·TRACE 본문 포매터에서 합성 증거와 알림 원문을 숨긴다. */
    @Test
    fun mvcLoggerOmitsReadProofCursorAndInboxSubject() {
        val id = UUID.randomUUID()
        val proof = "synthetic-private-read-proof"
        val cursor = "synthetic-private-page-cursor"
        val subject = "synthetic-private-subject"
        val author = NotificationActor(id, "synthetic-private-author", null, null)
        val target = NotificationTarget.Resource("story", id)
        val row = NotificationRow(id, id, Instant.EPOCH, false, null, 1, "available", "clap", author, subject, target)
        val payloads = listOf(MarkNotificationRead(id, true, proof), NotificationDestination(id, target, proof), NotificationInbox(id, 1, listOf(row), 1, cursor))
        val protected = listOf(proof, cursor, subject, author.name, id.toString())
        for (payload in payloads) {
            for (limitLength in listOf(true, false)) {
                val message = LogFormatUtils.formatValue(payload, limitLength)
                assertFalse(protected.any(message::contains))
            }
        }
    }
}
