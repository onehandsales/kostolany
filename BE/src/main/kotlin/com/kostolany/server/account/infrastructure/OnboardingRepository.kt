package com.kostolany.server.account.infrastructure
import com.kostolany.server.account.application.AccountContext
import com.kostolany.server.account.application.OnboardingSnapshot
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.sql.Timestamp
import java.util.UUID
/** account 모듈만 진행 원본을 읽고 변경하며 Follow 원본은 직접 접근하지 않는다. */
@Repository
class OnboardingRepository(private val jdbc: JdbcTemplate) {
    /** 행 존재를 started의 원본으로 사용하고 계정 종류를 진행 표에 복제하지 않는다. */
    fun read(account: AccountContext, lock: Boolean): OnboardingSnapshot? = jdbc.query("SELECT step,show_welcome,show_membership,notification_choice,version,started_at,updated_at,completed_at FROM app.onboarding_progress WHERE user_id=?" + if (lock) " FOR UPDATE" else "", { r, _ -> OnboardingSnapshot(account.accountKind, account.accountKind == "new" && r.getString(1) != "complete", true, r.getString(1), r.getBoolean(2), r.getBoolean(3), r.getString(4), r.getLong(5), r.getTimestamp(6).toInstant(), r.getTimestamp(7).toInstant(), r.getTimestamp(8)?.toInstant()) }, account.id).singleOrNull()

    /** 첫 저장과 기존 갱신을 구별하고 이미 존재하는 진행을 조용히 덮어쓰지 않는다. */
    fun save(actor: UUID, value: OnboardingSnapshot, insert: Boolean) {
        val fields = arrayOf<Any?>(value.step, value.showWelcome, value.showMembership, value.notificationChoice, value.version, Timestamp.from(value.startedAt), Timestamp.from(value.updatedAt), value.completedAt?.let(Timestamp::from), actor)
        if (insert) {
            jdbc.update("INSERT INTO app.onboarding_progress(step,show_welcome,show_membership,notification_choice,version,started_at,updated_at,completed_at,user_id) VALUES(?,?,?,?,?,?,?,?,?)", *fields)
        } else {
            check(jdbc.update("UPDATE app.onboarding_progress SET step=?,show_welcome=?,show_membership=?,notification_choice=?,version=?,started_at=?,updated_at=?,completed_at=? WHERE user_id=?", *fields) == 1)
        }
    }
}
