package com.kostolany.server.assets.infrastructure

import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.sql.Timestamp
import java.time.Instant
import java.util.UUID

/** 프로필 참조로 이전할 준비 보호의 현재 상태를 표현한다. */
data class PreparationProtection(val id: UUID, val active: Boolean, val version: Long, val updatedAt: Instant)

/** 파일 모듈이 소유하는 최소 사진 잠금과 준비 보호 저장만 담당한다. */
@Repository
class ProfileAssetRepository(private val jdbc: JdbcTemplate) {
    /** 참조하려는 본인 준비를 asset보다 먼저 잠근다. */
    fun preparation(actor: UUID, asset: UUID): PreparationProtection? = jdbc.query("SELECT id,protection_state,version,updated_at FROM app.asset_preparation WHERE actor_id=? AND asset_id=? AND purpose='profile' FOR NO KEY UPDATE", { row, _ -> PreparationProtection(row.getObject(1, UUID::class.java), row.getString(2) == "active", row.getLong(3), row.getTimestamp(4).toInstant()) }, actor, asset).singleOrNull()

    /** 새 사진과 이전 사진을 UUID 문자열 순으로 잠가 정리 확보와 교차하지 않게 한다. */
    fun lockAssets(actor: UUID, previous: UUID?, selected: UUID?): Boolean {
        var attachable = selected == null
        listOfNotNull(previous, selected).distinct().sortedBy { it.toString() }.forEach { id ->
            val valid = jdbc.query("SELECT uploader_id=? AND purpose='profile' AND state='ready' FROM app.asset WHERE id=? FOR UPDATE", { row, _ -> row.getBoolean(1) }, actor, id).singleOrNull() ?: false
            if (id == selected) attachable = valid
        }
        return attachable
    }

    /** 원래 준비의 보호만 참조로 이전하고 다른 hold나 파일 상태는 변경하지 않는다. */
    fun transfer(protection: PreparationProtection, at: Instant) {
        check(jdbc.update("UPDATE app.asset_preparation SET protection_state='transferred',version=version+1,updated_at=? WHERE id=? AND version=? AND protection_state='active'", Timestamp.from(at), protection.id, protection.version) == 1)
    }
}
