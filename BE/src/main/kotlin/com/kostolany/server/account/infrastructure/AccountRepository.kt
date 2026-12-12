package com.kostolany.server.account.infrastructure

import com.kostolany.server.account.domain.Account
import com.kostolany.server.account.domain.DisplaySnapshot
import com.kostolany.server.account.domain.ProfileSnapshot
import com.kostolany.server.account.domain.ReadingSnapshot
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.sql.ResultSet
import java.sql.Timestamp
import java.time.Instant
import java.util.UUID

/** account 소유 행만 명시적인 SQL로 조회하고 같은 거래의 잠금 순서를 유지한다. */
@Repository
class AccountRepository(private val jdbc: JdbcTemplate) {
    /** 검증된 Auth subject에 대응하는 앱 계정을 찾고 필요할 때 비키 잠금을 획득한다. */
    fun find(subject: UUID, lock: Boolean = false): Account? = jdbc.query("SELECT id, account_kind FROM app.app_user WHERE auth_subject=?" + if (lock) " FOR NO KEY UPDATE" else "", { row, _ -> Account(row.getObject("id", UUID::class.java), row.getString("account_kind")) }, subject).singleOrNull()

    /** 인증 주체를 재해석하지 않고 소유자 행의 쓰기 순서를 확보한다. */
    fun lockActor(actor: UUID): Boolean = jdbc.query("SELECT id FROM app.app_user WHERE id=? FOR NO KEY UPDATE", { _, _ -> true }, actor).isNotEmpty()

    /** 프로필의 내부 메타데이터를 응답에 섞지 않고 확정된 전체 snapshot을 읽는다. */
    fun profile(userId: UUID, lock: Boolean = false): ProfileSnapshot? = jdbc.query("SELECT user_id,name,bio,pronouns,photo_asset_id,version,created_at,updated_at FROM app.profile WHERE user_id=?" + if (lock) " FOR NO KEY UPDATE" else "", { row, _ -> profile(row) }, userId).singleOrNull()

    /** PostgreSQL 배열과 UTC 밀리초를 변경 없이 읽기 모델로 변환한다. */
    private fun profile(row: ResultSet): ProfileSnapshot = ProfileSnapshot(row.getObject("user_id", UUID::class.java), row.getString("name"), row.getString("bio"), (row.getArray("pronouns").array as Array<*>).map { it as String }, row.getObject("photo_asset_id", UUID::class.java), row.getLong("version"), row.getTimestamp("created_at").toInstant(), row.getTimestamp("updated_at").toInstant())

    /** Auth 자연 키 경쟁에서 기존 사용자를 덮어쓰지 않고 이번 삽입 여부만 반환한다. */
    fun insert(subject: UUID, id: UUID, at: Instant): Boolean = jdbc.update("INSERT INTO app.app_user(id,auth_subject,account_kind,created_at) VALUES (?,?,'new',?) ON CONFLICT (auth_subject) DO NOTHING", id, subject, Timestamp.from(at)) == 1

    /** 신규 프로필을 같은 거래 안에서만 생성하며 기본 설정 행은 생성하지 않는다. */
    fun insertProfile(userId: UUID, name: String, at: Instant) {
        jdbc.update("INSERT INTO app.profile(user_id,name,created_at,updated_at) VALUES (?,?,?,?)", userId, name, Timestamp.from(at), Timestamp.from(at))
    }

    /** 편집 가능한 프로필 열만 수정하고 공개 메타데이터는 그대로 보존한다. */
    fun saveProfile(userId: UUID, name: String, bio: String, pronouns: List<String>, photo: UUID?, version: Long, at: Instant) {
        check(jdbc.update("UPDATE app.profile SET name=?,bio=?,pronouns=?::text[],photo_asset_id=?,version=?,updated_at=? WHERE user_id=? AND version=?", name, bio, "{" + pronouns.joinToString(",") + "}", photo, version, Timestamp.from(at), userId, version - 1) == 1)
    }

    /** 잠금 이후 처리 시각을 한 번 읽고 기존 저장 시각보다 뒤로 가지 않게 한다. */
    fun time(floor: Instant = Instant.EPOCH): Instant = maxOf(floor, jdbc.queryForObject("SELECT clock_timestamp()::timestamptz(3)", Timestamp::class.java)!!.toInstant())

    /** 읽기 설정 무행은 조회만으로 저장하지 않고 adult·가상 버전0을 반환한다. */
    fun reading(actor: UUID, lock: Boolean = false): ReadingSnapshot = jdbc.query("SELECT default_level,version,updated_at FROM app.reading_preference WHERE user_id=?" + if (lock) " FOR NO KEY UPDATE" else "", { row, _ -> ReadingSnapshot(row.getString(1), row.getLong(2), row.getTimestamp(3).toInstant()) }, actor).singleOrNull() ?: ReadingSnapshot()

    /** AppUser 잠금 아래 최초 설정을 만들거나 기존 설정을 버전 조건으로 변경한다. */
    fun saveReading(actor: UUID, level: String, version: Long, at: Instant) {
        val changed = if (version == 1L) jdbc.update("INSERT INTO app.reading_preference(user_id,default_level,version,created_at,updated_at) VALUES (?,?,?,?,?)", actor, level, version, Timestamp.from(at), Timestamp.from(at)) else jdbc.update("UPDATE app.reading_preference SET default_level=?,version=?,updated_at=? WHERE user_id=? AND version=?", level, version, Timestamp.from(at), actor, version - 1)
        check(changed == 1)
    }

    /** 표시 설정은 정확한 본인 단건만 읽고 무행 가상 기본값을 저장하지 않는다. */
    fun display(actor: UUID, lock: Boolean = false): DisplaySnapshot = jdbc.query("SELECT app_theme,reader_theme,font_scale,font_family,show_highlights,version,updated_at FROM app.display_preference WHERE user_id=?" + if (lock) " FOR NO KEY UPDATE" else "", { row, _ -> DisplaySnapshot(row.getString(1), row.getString(2), row.getInt(3), row.getString(4), row.getBoolean(5), row.getLong(6), row.getTimestamp(7).toInstant()) }, actor).singleOrNull() ?: DisplaySnapshot()

    /** 다섯 필드를 함께 확정하며 다른 개인 설정이나 highlight 원본을 수정하지 않는다. */
    fun saveDisplay(actor: UUID, appTheme: String, readerTheme: String, fontScale: Int, fontFamily: String, highlights: Boolean, version: Long, at: Instant) {
        val changed = if (version == 1L) jdbc.update("INSERT INTO app.display_preference(user_id,app_theme,reader_theme,font_scale,font_family,show_highlights,version,created_at,updated_at) VALUES (?,?,?,?,?,?,?,?,?)", actor, appTheme, readerTheme, fontScale, fontFamily, highlights, version, Timestamp.from(at), Timestamp.from(at)) else jdbc.update("UPDATE app.display_preference SET app_theme=?,reader_theme=?,font_scale=?,font_family=?,show_highlights=?,version=?,updated_at=? WHERE user_id=? AND version=?", appTheme, readerTheme, fontScale, fontFamily, highlights, version, Timestamp.from(at), actor, version - 1)
        check(changed == 1)
    }
}
