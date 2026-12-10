package com.kostolany.server.content.infrastructure
import com.kostolany.server.content.application.StoryReference
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.util.UUID
/** 현재 본문 버전의 소속까지 확인하되 본문이나 카드 전문을 읽지 않는다. */
@Repository
class StoryReferenceRepository(private val jdbc: JdbcTemplate) {
    /** 개인 삭제 경계의 FK 대상만 보호하며 원문 공개 권한을 부여하지 않는다. */
    fun lockIdentity(id: UUID): Boolean = jdbc.queryForList("SELECT id FROM app.story WHERE id=? FOR KEY SHARE", UUID::class.java, id).isNotEmpty()

    /** 같은 글의 현재 발행 참조만 일괄 확인하고 구절마다 본문을 읽지 않는다. */
    fun read(ids: Set<UUID>): List<StoryReference> = if (ids.isEmpty()) emptyList() else jdbc.query("SELECT s.id,s.author_id,s.visibility,s.member_only FROM app.story s JOIN app.published_revision r ON r.id=s.current_revision_id AND r.story_id=s.id WHERE s.id=ANY(?::uuid[]) AND s.visibility IN ('public','unlisted')", { r, _ -> StoryReference(r.getObject(1, UUID::class.java), r.getObject(2, UUID::class.java), r.getString(3), r.getBoolean(4)) }, ids.joinToString(",", "{", "}"))

    /** 공개·Unlisted는 직접 접근 후보이며 memberOnly 표시는 새 유료 제한으로 사용하지 않는다. */
    fun find(id: UUID, lock: Boolean): StoryReference? {
        // 잠금 대기 중 교체된 revision을 이전 JOIN snapshot에서 부재로 판정하지 않는다.
        if (lock && jdbc.queryForList("SELECT id FROM app.story WHERE id=? FOR NO KEY UPDATE", UUID::class.java, id).isEmpty()) return null
        return jdbc.query("SELECT s.id,s.author_id,s.visibility,s.member_only FROM app.story s JOIN app.published_revision r ON r.id=s.current_revision_id AND r.story_id=s.id WHERE s.id=? AND s.visibility IN ('public','unlisted')", { r, _ -> StoryReference(r.getObject(1, UUID::class.java), r.getObject(2, UUID::class.java), r.getString(3), r.getBoolean(4)) }, id).singleOrNull()
    }
}
