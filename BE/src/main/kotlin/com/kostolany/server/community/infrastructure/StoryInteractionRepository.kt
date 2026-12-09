package com.kostolany.server.community.infrastructure
import com.kostolany.server.community.application.StoryCounts
import com.kostolany.server.community.application.StoryHiddenState
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.util.UUID
/** 반응과 토론·숨김 테이블만 읽으며 Story 원본을 직접 조회하지 않는다. */
@Repository
class StoryInteractionRepository(private val jdbc: JdbcTemplate) {
    /** 비활성 최소 표식도 포함하여 숨김·Undo 후 페이지 변화를 식별한다. */
    fun hidden(actor: UUID): List<StoryHiddenState> = jdbc.query("SELECT story_id,active,version FROM app.hidden_story WHERE actor_id=? ORDER BY story_id", { r, _ -> StoryHiddenState(r.getObject(1, UUID::class.java), r.getBoolean(2), r.getLong(3)) }, actor)

    /** 실제 집계가 없는 경우에만 영을 반환하고 DB 실패를 기본값으로 바꾸지 않는다. */
    fun counts(owners: Map<UUID, UUID>, actor: UUID?, blocked: Set<UUID>): Map<UUID, StoryCounts> {
        if (owners.isEmpty()) return emptyMap()
        val ids = owners.keys.joinToString(",", "{", "}")
        val claps = jdbc.query("SELECT story_id,sum(count)::bigint FROM app.clap_contribution WHERE target_kind='story' AND story_id=ANY(?::uuid[]) GROUP BY story_id", { r, _ -> r.getObject(1, UUID::class.java) to r.getLong(2) }, ids).toMap()
        val ownerStories = owners.filterValues { it == actor }.keys.joinToString(",", "{", "}")
        val roots = jdbc.query("SELECT d.story_id,count(*) FROM app.discussion d JOIN app.response r ON r.discussion_id=d.id WHERE d.target_kind='story' AND d.story_id=ANY(?::uuid[]) AND d.state<>'hidden' AND r.parent_id IS NULL AND NOT r.deleted AND NOT r.hidden AND NOT(d.story_id=ANY(?::uuid[]) AND r.author_id=ANY(?::uuid[])) GROUP BY d.story_id", { r, _ -> r.getObject(1, UUID::class.java) to r.getLong(2) }, ids, ownerStories, blocked.joinToString(",", "{", "}")).toMap()
        return owners.keys.associateWith { StoryCounts(claps[it] ?: 0, roots[it] ?: 0) }
    }
}
