package com.kostolany.server.catalog.infrastructure
import com.fasterxml.jackson.databind.ObjectMapper
import com.kostolany.server.catalog.application.Placement
import com.kostolany.server.catalog.application.Target
import com.kostolany.server.catalog.application.TargetDisplay
import com.kostolany.server.catalog.application.Topic
import com.kostolany.server.catalog.application.reference
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.util.UUID
/** 토픽·Publication·명시 추천 배치의 소유 원본만 조회한다. */
@Repository
class CatalogRepository(private val jdbc: JdbcTemplate, private val mapper: ObjectMapper) {
    /** 활성 후보 전체의 작은 투영을 기존 순서로 읽어 snapshot 변경을 감지한다. */
    fun topics(): List<Topic> = jdbc.query("SELECT id,name,catalog_position,version FROM app.topic WHERE active ORDER BY catalog_position,id", { r, _ -> Topic(r.getObject(1, UUID::class.java), r.getString(2), r.getInt(3), r.getLong(4)) })

    /** 슬롯 이름은 검증한 문맥에서만 결정하며 데이터가 없으면 빈 목록을 유지한다. */
    fun placements(context: String): List<Placement> = jdbc.query("SELECT id,target_kind,coalesce(writer_id,publication_id,topic_id),position,version FROM app.discovery_placement WHERE context_kind='global' AND slot=? ORDER BY position,id", { r, _ -> Placement(r.getObject(1, UUID::class.java), Target(r.getString(2), r.getObject(3, UUID::class.java)), r.getInt(4), r.getLong(5)) }, if (context == "explore") "explore_suggestions" else context)

    /** 일반 카탈로그의 글·목록은 관계 관리 대상이 아니므로 종류를 원본 조회에서 한정한다. */
    fun managementOrder(): List<Placement> = jdbc.query("SELECT id,target_kind,coalesce(writer_id,publication_id),position,version FROM app.discovery_placement WHERE context_kind='global' AND slot='catalog' AND target_kind IN ('writer','publication') ORDER BY position,id", { r, _ -> Placement(r.getObject(1, UUID::class.java), Target(r.getString(2), r.getObject(3, UUID::class.java)), r.getInt(4), r.getLong(5)) })

    /** Publication 표시값에 존재하지 않는 사진 asset이나 권한을 합성하지 않는다. */
    fun publications(ids: Set<UUID>): List<TargetDisplay> = if (ids.isEmpty()) emptyList() else jdbc.query("SELECT id,name,bio,avatar_bundle_key,reference_labels,active,version FROM app.publication WHERE id=ANY(?::uuid[])", { r, _ -> TargetDisplay(Target("publication", r.getObject(1, UUID::class.java)), r.getString(2), r.getString(3), null, r.getString(4), reference(mapper.readTree(r.getString(5)), false), r.getBoolean(6), r.getLong(7)) }, ids.joinToString(",", "{", "}"))

    /** 비활성 원본도 내부 관리 관계에서는 식별할 수 있게 상태를 함께 반환한다. */
    fun topicTargets(ids: Set<UUID>): List<TargetDisplay> = if (ids.isEmpty()) emptyList() else jdbc.query("SELECT id,name,reference_labels,active,version FROM app.topic WHERE id=ANY(?::uuid[])", { r, _ -> TargetDisplay(Target("topic", r.getObject(1, UUID::class.java)), r.getString(2), null, null, null, reference(mapper.readTree(r.getString(3)), true), r.getBoolean(4), r.getLong(5)) }, ids.joinToString(",", "{", "}"))

    /** 동일 종류의 다수 행은 UUID 순으로 잠그고 비활성 갱신과 확정을 직렬화한다. */
    fun lock(targets: Set<Target>) {
        for (kind in listOf("publication", "topic")) {
            val ids = targets.filter { it.kind == kind }.map { it.id }.toSet()
            if (ids.isNotEmpty()) jdbc.query("SELECT id FROM app.$kind WHERE id=ANY(?::uuid[]) ORDER BY id FOR NO KEY UPDATE", { r, _ -> r.getObject(1, UUID::class.java) }, ids.joinToString(",", "{", "}"))
        }
    }
}
