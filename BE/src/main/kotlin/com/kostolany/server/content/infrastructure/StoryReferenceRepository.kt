package com.kostolany.server.content.infrastructure
import com.kostolany.server.content.application.StoryReference
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.util.UUID
/** 현재 본문 버전의 소속까지 확인하되 본문이나 카드 전문을 읽지 않는다. */
@Repository
class StoryReferenceRepository(private val jdbc: JdbcTemplate) {
    /** 공개·Unlisted는 직접 접근 후보이며 memberOnly 표시는 새 유료 제한으로 사용하지 않는다. */
    fun find(id: UUID, lock: Boolean): StoryReference? = jdbc.query("SELECT s.id,s.author_id,s.visibility,s.member_only FROM app.story s JOIN app.published_revision r ON r.id=s.current_revision_id AND r.story_id=s.id WHERE s.id=? AND s.visibility IN ('public','unlisted')${if (lock) " FOR NO KEY UPDATE OF s" else ""}", { r, _ -> StoryReference(r.getObject(1, UUID::class.java), r.getObject(2, UUID::class.java), r.getString(3), r.getBoolean(4)) }, id).singleOrNull()
}
