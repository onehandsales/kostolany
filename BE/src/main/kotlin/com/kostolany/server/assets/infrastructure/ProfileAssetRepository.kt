package com.kostolany.server.assets.infrastructure

import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.util.UUID

/** 파일 모듈이 소유하는 최소 사진 잠금과 준비 보호 저장만 담당한다. */
@Repository
class ProfileAssetRepository(private val jdbc: JdbcTemplate) {
    /** 새 사진과 이전 사진을 UUID 문자열 순으로 잠가 정리 확보와 교차하지 않게 한다. */
    fun lockAssets(actor: UUID, previous: UUID?, selected: UUID?): Boolean {
        var attachable = selected == null
        listOfNotNull(previous, selected).distinct().sortedBy { it.toString() }.forEach { id ->
            val valid = jdbc.query("SELECT uploader_id=? AND purpose='profile' AND state='ready' FROM app.asset WHERE id=? FOR UPDATE", { row, _ -> row.getBoolean(1) }, actor, id).singleOrNull() ?: false
            if (id == selected) attachable = valid
        }
        return attachable
    }
}
