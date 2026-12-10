package com.kostolany.server.community.infrastructure

import com.kostolany.server.catalog.application.Target
import com.kostolany.server.community.application.DiscussionRecord
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.util.UUID

/** 토론 조회는 community 원본만 읽으며 업무 행이나 기본 상태를 만들지 않는다. */
@Repository
class DiscussionRepository(private val jdbc: JdbcTemplate) {
    /** 대상 종류와 식별자를 함께 조회하여 같은 식별자의 글과 목록을 격리한다. */
    fun find(target: Target, lock: Boolean = false): DiscussionRecord? = jdbc.query("SELECT id,state,version,responses_version,reference_missing_roots FROM app.discussion WHERE target_kind=? AND ${if (target.kind == "story") "story_id" else "list_id"}=?${if (lock) " FOR NO KEY UPDATE" else ""}", { r, _ -> DiscussionRecord(r.getObject("id", UUID::class.java), target, r.getString("state"), r.getLong("version"), r.getLong("responses_version"), r.getLong("reference_missing_roots")) }, target.kind, target.id).singleOrNull()

    /** 삭제 자리는 루트 수에 포함하지 않고 보관 미수록 수도 별도로 둔다. */
    fun roots(id: UUID, blocked: Set<UUID>): Long = checkNotNull(jdbc.queryForObject("SELECT count(*) FROM app.response WHERE discussion_id=? AND parent_id IS NULL AND NOT deleted AND NOT hidden AND NOT(author_id=ANY(?::uuid[]))", Long::class.java, id, blocked.joinToString(",", "{", "}")))
}
