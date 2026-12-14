package com.kostolany.server.notification.infrastructure

import com.kostolany.server.notification.application.NotificationPreferenceState
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.sql.ResultSet
import java.sql.Timestamp
import java.time.Instant
import java.util.UUID

/** 쓰기 거래가 확보한 필드와 새 처리 시각의 하한이다. */
internal class LockedNotificationPreference(val state: NotificationPreferenceState, val updatedAt: Instant)

/** 알림 모듈 소유의 필드별 수신 선호 원본을 사용한다. */
@Repository
internal class NotificationPreferenceRepository(private val jdbc: JdbcTemplate) {
    private val select = "SELECT preference_key,boolean_value,choice_value,version"
    private val owner = " FROM app.notification_preference WHERE user_id=?"

    /** 계정의 모든 저장 선호를 복합 기본 키의 선두 열로 한 번에 읽는다. */
    fun all(actor: UUID): Map<String, NotificationPreferenceState> = jdbc.query(select + owner, { row, _ -> state(actor, row) }, actor).associateBy { it.field }

    /** 확정된 명령을 복구할 때 본인의 현재 커밋값을 기본 키로 읽는다. */
    fun current(actor: UUID, key: String): NotificationPreferenceState? = jdbc.query(
        "$select$owner AND preference_key=?",
        { row, _ -> state(actor, row) },
        actor,
        key,
    ).singleOrNull()

    /** 새 명령에만 AppUser 다음 순서로 필드를 잠그고 처리 시각의 하한을 읽는다. */
    fun lock(actor: UUID, key: String): LockedNotificationPreference? = jdbc.query(
        "$select,updated_at$owner AND preference_key=? FOR NO KEY UPDATE",
        { row, _ -> LockedNotificationPreference(state(actor, row), row.getTimestamp("updated_at").toInstant()) },
        actor,
        key,
    ).singleOrNull()

    /** 초기 행만 삽입하고 기존 행은 같은 기대 버전 조건으로 갱신한다. */
    fun save(state: NotificationPreferenceState, expected: Long, time: Instant) {
        val boolean = state.value as? Boolean
        val choice = state.value as? String
        val changed = if (expected == 0L) {
            jdbc.update(
                "INSERT INTO app.notification_preference(user_id,preference_key,boolean_value,choice_value,version,updated_at) VALUES(?,?,?,?,?,?)",
                state.userId,
                state.field,
                boolean,
                choice,
                state.version,
                Timestamp.from(time),
            )
        } else {
            jdbc.update(
                "UPDATE app.notification_preference SET boolean_value=?,choice_value=?,version=?,updated_at=? WHERE user_id=? AND preference_key=? AND version=?",
                boolean,
                choice,
                state.version,
                Timestamp.from(time),
                state.userId,
                state.field,
                expected,
            )
        }
        check(changed == 1)
    }

    /** DB 제약에 맞게 nullable 두 원본 열에서 실제 저장값을 읽는다. */
    private fun state(actor: UUID, row: ResultSet): NotificationPreferenceState {
        val value = row.getObject("boolean_value", Boolean::class.javaObjectType) ?: checkNotNull(row.getString("choice_value"))
        return NotificationPreferenceState(actor, row.getString("preference_key"), value, row.getLong("version"))
    }
}
