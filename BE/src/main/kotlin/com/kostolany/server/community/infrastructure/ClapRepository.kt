package com.kostolany.server.community.infrastructure
import com.kostolany.server.catalog.application.Target
import com.kostolany.server.community.application.Clap
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.util.UUID
/** 글과 목록의 동일 UUID를 대상 종류와 물리 FK로 분리한다. */
@Repository
class ClapRepository(private val jdbc: JdbcTemplate) {
    /** 최초 가상 버전만 삽입하고 영 기여도 삭제하지 않아 오래된 명령의 부활을 막는다. */
    fun save(actor: UUID, target: Target, expected: Long, count: Int) {
        val changed = if (expected == 0L) {
            jdbc.update("INSERT INTO app.clap_contribution(id,actor_id,target_kind,${column(target)},count,version) VALUES(?,?,?,?,?,1)", UUID.randomUUID(), actor, target.kind, target.id, count)
        } else {
            jdbc.update("UPDATE app.clap_contribution SET count=?,version=version+1 WHERE actor_id=? AND target_kind=? AND ${column(target)}=? AND version=?", count, actor, target.kind, target.id, expected)
        }
        check(changed == 1) { "Clap contribution CAS integrity" }
    }

    /** 본인 값과 모든 실제 기여의 합계를 하나의 SQL snapshot에서 읽는다. */
    fun read(actor: UUID?, target: Target): Clap = jdbc.query("SELECT coalesce(max(count) FILTER (WHERE actor_id=?),0),coalesce(sum(count),0),coalesce(max(version) FILTER (WHERE actor_id=?),0) FROM app.clap_contribution WHERE target_kind=? AND ${column(target)}=?", { r, _ -> Clap(target, r.getInt(1), r.getLong(2), r.getLong(3)) }, actor, actor, target.kind, target.id).single()

    /** SQL 식별자는 외부 문자열을 연결하지 않고 허용된 두 물리 열에서 선택한다. */
    private fun column(target: Target): String = when (target.kind) {
        "story" -> "story_id"
        "list" -> "list_id"
        else -> error("Unsupported reaction target")
    }
}
