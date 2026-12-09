package com.kostolany.server.catalog.infrastructure
import com.kostolany.server.catalog.application.Placement
import com.kostolany.server.catalog.application.ReadingPublication
import com.kostolany.server.catalog.application.ReadingTopic
import com.kostolany.server.catalog.application.Target
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.util.UUID
/** 기존 카탈로그 테이블의 표시와 선정 순서를 읽는 저장 경계다. */
@Repository
class ReadingCatalogRepository(private val jdbc: JdbcTemplate) {
    /** 현재 공개 표시 필드만 반환하고 비공개 운영 정보를 투영하지 않는다. */
    fun publications(ids: Set<UUID>): List<ReadingPublication> = if (ids.isEmpty()) emptyList() else jdbc.query("SELECT id,name,handle,avatar_bundle_key,verified FROM app.publication WHERE id=ANY(?::uuid[])", { r, _ -> ReadingPublication(r.getObject(1, UUID::class.java), r.getString(2), r.getString(3), r.getString(4), r.getBoolean(5)) }, ids.joinToString(",", "{", "}"))

    /** 보관 follower 표시는 문자열 label로 유지한다. */
    fun topics(ids: Set<UUID>): List<ReadingTopic> = if (ids.isEmpty()) emptyList() else jdbc.query("SELECT id,name,reference_labels->>'followers' FROM app.topic WHERE id=ANY(?::uuid[])", { r, _ -> ReadingTopic(r.getObject(1, UUID::class.java), r.getString(2), r.getString(3)) }, ids.joinToString(",", "{", "}"))

    /** 정렬 동률에는 배치 식별자를 사용하며 미배치 후보를 보충하지 않는다. */
    fun placements(story: UUID, slot: String): List<Placement> = jdbc.query("SELECT id,story_id,position,version FROM app.discovery_placement WHERE context_kind='story' AND context_story_id=? AND slot=? AND target_kind='story' ORDER BY position,id", { r, _ -> Placement(r.getObject(1, UUID::class.java), Target("story", r.getObject(2, UUID::class.java)), r.getInt(3), r.getLong(4)) }, story, slot)
}
