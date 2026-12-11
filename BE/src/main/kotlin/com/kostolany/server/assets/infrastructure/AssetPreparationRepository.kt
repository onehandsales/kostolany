package com.kostolany.server.assets.infrastructure

import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.sql.Timestamp
import java.time.Instant
import java.util.UUID

/** 사진을 확정 참조로 옮길 때 필요한 준비 보호 상태를 표현한다. */
data class PreparationProtection(val id: UUID, val active: Boolean, val version: Long, val updatedAt: Instant)

/** 프로필과 작성 저장에서 사용하는 준비 보호의 잠금과 이전을 소유한다. */
@Repository
class AssetPreparationRepository(private val jdbc: JdbcTemplate) {
    /** 참조할 본인 준비를 준비 ID 순으로 잠그고 다른 목적의 준비는 제외한다. */
    fun lock(actor: UUID, assets: Set<UUID>, purpose: String): List<PreparationProtection> {
        if (assets.isEmpty()) return emptyList()
        return jdbc.query(
            """
            SELECT id,protection_state,version,updated_at
            FROM app.asset_preparation
            WHERE actor_id=? AND purpose=? AND asset_id=ANY(?::uuid[])
            ORDER BY id FOR NO KEY UPDATE
            """.trimIndent(),
            { row, _ -> PreparationProtection(row.getObject(1, UUID::class.java), row.getString(2) == "active", row.getLong(3), row.getTimestamp(4).toInstant()) },
            actor,
            purpose,
            assets.joinToString(",", "{", "}"),
        )
    }

    /** 이미 잠근 활성 준비만 확정 참조의 보호로 이전한다. */
    fun transfer(protections: List<PreparationProtection>, at: Instant) {
        if (protections.isEmpty()) return
        val modified = jdbc.batchUpdate(
            "UPDATE app.asset_preparation SET protection_state='transferred',version=version+1,updated_at=? WHERE id=? AND version=? AND protection_state='active'",
            protections.map { arrayOf<Any>(Timestamp.from(at), it.id, it.version) },
        )
        check(modified.all { it == 1 })
    }
}
