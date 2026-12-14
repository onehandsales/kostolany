package com.kostolany.server.notification.infrastructure

import com.kostolany.server.notification.application.InboxPosition
import com.kostolany.server.notification.application.NotificationOwner
import com.kostolany.server.notification.application.NotificationRecord
import com.kostolany.server.notification.application.NotificationTarget
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.sql.ResultSet
import java.sql.Timestamp
import java.time.Instant
import java.util.UUID

/** 알림의 명령 종류와 공통 receipt의 결과 종류를 결속한다. */
internal enum class NotificationCommand(val key: String, val resultKind: String) {
    READ("notification.read", "notification"),
    PREFERENCE_SET("notification.preference.set", "preference"),
    DEVICE_SET("notification.device.set", "device"),
    DEVICE_PENDING("notification.device.set", "challenge"),
    DEVICE_CONFIRM("notification.device.confirm", "device"),
    DEVICE_REMOVE("notification.device.remove", "device"),
}

/** 완료 결과 재확인에 필요한 최소 명령 기록이다. */
internal data class NotificationReceipt(val target: UUID, val fingerprint: ByteArray, val version: Long)

/** 알림 원본과 알림 명령의 최소 결과 표식을 저장한다. */
@Repository
internal class NotificationRepository(private val jdbc: JdbcTemplate) {
    private val columns = "id,actor_id,event_id,kind,target_kind,writer_id,story_id,list_id,list_owner_id,list_owner_kind,response_id,occurred_at,read_at,version"

    /** 목록 세대가 없으면 가상 버전 0이며, 읽기 경로에서는 쓰기를 만들지 않는다. */
    fun version(actor: UUID, lock: Boolean = false): Long = jdbc.query(
        "SELECT inbox_version FROM app.notification_account_state WHERE user_id=?" + if (lock) " FOR NO KEY UPDATE" else "",
        { r, _ -> r.getLong(1) },
        actor,
    ).singleOrNull() ?: 0

    /** 전체 미읽음 수는 페이지 필터 없이 partial index의 대상 조건으로 계산한다. */
    fun unread(actor: UUID): Long = checkNotNull(
        jdbc.queryForObject(
            "SELECT count(*) FROM app.notification WHERE recipient_id=? AND read_at IS NULL",
            Long::class.javaObjectType,
            actor,
        ),
    )

    /** 정렬 인덱스에서 다음 한 행까지 읽어 더 읽을 페이지가 있는지 확인한다. */
    fun page(actor: UUID, limit: Int, position: InboxPosition?): List<NotificationRecord> {
        val start = "SELECT $columns FROM app.notification WHERE recipient_id=?"
        val end = " ORDER BY occurred_at DESC,id LIMIT ?"
        if (position == null) return jdbc.query(start + end, { r, _ -> record(r) }, actor, limit + 1)
        val time = Timestamp.from(position.occurredAt)
        return jdbc.query(
            "$start AND occurred_at<=? AND (occurred_at<? OR id>?)$end",
            { r, _ -> record(r) },
            actor,
            time,
            time,
            position.id,
            limit + 1,
        )
    }

    /** 수신자 조건을 SQL에 포함하고 쓰기에서는 같은 행의 순서를 고정한다. */
    fun owned(actor: UUID, id: UUID, lock: Boolean = false): NotificationRecord? = jdbc.query(
        "SELECT $columns FROM app.notification WHERE recipient_id=? AND id=?" + if (lock) " FOR NO KEY UPDATE" else "",
        { r, _ -> record(r) },
        actor,
        id,
    ).singleOrNull()

    /** 처음 읽음에만 버전과 UTC 시각을 증가시키는 조건부 갱신이다. */
    fun mark(actor: UUID, row: NotificationRecord, time: Instant) {
        check(jdbc.update("UPDATE app.notification SET read_at=?,version=version+1 WHERE recipient_id=? AND id=? AND read_at IS NULL AND version=?", Timestamp.from(time), actor, row.id, row.version) == 1)
    }

    /** 보유한 수신자 잠금 아래 같은 거래에서 알림함 세대를 증가시킨다. */
    fun advance(actor: UUID, version: Long, time: Instant) {
        val changed = if (version == 0L) {
            jdbc.update("INSERT INTO app.notification_account_state(user_id,inbox_version,updated_at) VALUES(?,1,?)", actor, Timestamp.from(time))
        } else {
            jdbc.update("UPDATE app.notification_account_state SET inbox_version=inbox_version+1,updated_at=? WHERE user_id=? AND inbox_version=?", Timestamp.from(time), actor, version)
        }
        check(changed == 1)
    }

    /** 명령 처리 시각을 잠금 획득 이후 DB에서 결정한다. */
    fun time(): Instant = checkNotNull(jdbc.queryForObject("SELECT date_trunc('milliseconds',clock_timestamp())", Timestamp::class.java)).toInstant()

    /** 같은 수신자와 명령 종류가 남긴 확정 결과만 읽는다. */
    fun receipt(actor: UUID, command: NotificationCommand, operation: UUID): NotificationReceipt? = jdbc.query(
        "SELECT target_id,request_fingerprint,applied_version FROM app.command_receipt WHERE actor_id=? AND command_kind=? AND operation_id=?",
        { r, _ -> NotificationReceipt(r.getObject(1, UUID::class.java), r.getBytes(2), r.getLong(3)) },
        actor,
        command.key,
        operation,
    ).singleOrNull()

    /** proof나 응답 본문을 복제하지 않고 기존 명령 원본을 사용한다. */
    fun recordReceipt(actor: UUID, command: NotificationCommand, operation: UUID, target: UUID, fingerprint: ByteArray, version: Long, time: Instant, result: UUID = target) {
        check(
            jdbc.update(
                "INSERT INTO app.command_receipt(actor_id,command_kind,operation_id,target_id,request_fingerprint,applied_version,completed_at,result_id,result_kind) VALUES(?,?,?,?,?,?,?,?,?)",
                actor,
                command.key,
                operation,
                target,
                fingerprint,
                version,
                Timestamp.from(time),
                result,
                command.resultKind,
            ) == 1,
        )
    }

    /** DB의 목적지 판별 제약에 맞춰 필요한 필드만 읽는다. */
    private fun record(r: ResultSet): NotificationRecord {
        val target = when (val kind = r.getString("target_kind")) {
            "writer" -> NotificationTarget.Resource(kind, r.getObject("writer_id", UUID::class.java))
            "story" -> NotificationTarget.Resource(kind, r.getObject("story_id", UUID::class.java))
            "list" -> NotificationTarget.ListTarget(r.getObject("list_id", UUID::class.java), NotificationOwner(r.getString("list_owner_kind"), r.getObject("list_owner_id", UUID::class.java)))
            "response" -> NotificationTarget.Response(r.getObject("story_id", UUID::class.java), r.getObject("response_id", UUID::class.java))
            else -> error("Invalid notification target kind")
        }
        return NotificationRecord(r.getObject("id", UUID::class.java), r.getObject("actor_id", UUID::class.java), r.getObject("event_id", UUID::class.java), r.getString("kind"), target, r.getTimestamp("occurred_at").toInstant(), r.getTimestamp("read_at")?.toInstant(), r.getLong("version"))
    }
}
