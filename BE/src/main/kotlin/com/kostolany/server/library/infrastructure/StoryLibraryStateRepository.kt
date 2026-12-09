package com.kostolany.server.library.infrastructure
import com.kostolany.server.library.application.StoryLibraryState
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.util.UUID
/** 소유 모듈의 활성 목록과 방문 테이블을 읽어 개인 상태를 투영한다. */
@Repository
class StoryLibraryStateRepository(private val jdbc: JdbcTemplate) {
    /** 페이지 일부 합집합 없이 요청한 글의 전체 활성 소속을 확인한다. */
    fun read(actor: UUID, ids: Set<UUID>): Map<UUID, StoryLibraryState> {
        if (ids.isEmpty()) return emptyMap()
        val values = ids.joinToString(",", "{", "}")
        val saved = jdbc.query("SELECT DISTINCT i.story_id FROM app.list_item i JOIN app.story_list l ON l.id=i.list_id WHERE l.owner_user_id=? AND l.deleted_at IS NULL AND i.story_id=ANY(?::uuid[])", { r, _ -> r.getObject(1, UUID::class.java) }, actor, values).toSet()
        val viewed = jdbc.query("SELECT story_id FROM app.reading_history WHERE user_id=? AND story_id=ANY(?::uuid[])", { r, _ -> r.getObject(1, UUID::class.java) }, actor, values).toSet()
        return ids.associateWith { StoryLibraryState(it in saved, it in viewed) }
    }
}
