package com.kostolany.server.catalog.infrastructure
import com.fasterxml.jackson.databind.ObjectMapper
import com.kostolany.server.catalog.application.Placement
import com.kostolany.server.catalog.application.PublicationProfile
import com.kostolany.server.catalog.application.ReadingPublication
import com.kostolany.server.catalog.application.Target
import com.kostolany.server.catalog.application.TargetDisplay
import com.kostolany.server.catalog.application.Topic
import com.kostolany.server.catalog.application.reference
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.sql.ResultSet
import java.util.UUID
/** 토픽·Publication·명시 추천 배치의 소유 원본만 조회한다. */
@Repository
class CatalogRepository(private val jdbc: JdbcTemplate, private val mapper: ObjectMapper) {
    /** 활성 후보 전체의 작은 투영을 기존 순서로 읽어 snapshot 변경을 감지한다. */
    fun topics(): List<Topic> = jdbc.query("SELECT id,name,catalog_position,version FROM app.topic WHERE active ORDER BY catalog_position,id", { r, _ -> Topic(r.getObject(1, UUID::class.java), r.getString(2), r.getInt(3), r.getLong(4)) })

    /** 슬롯 이름은 검증한 문맥에서만 결정하며 데이터가 없으면 빈 목록을 유지한다. */
    fun placements(context: String): List<Placement> = jdbc.query("SELECT id,target_kind,coalesce(writer_id,publication_id,topic_id,story_id,list_id),position,version FROM app.discovery_placement WHERE context_kind='global' AND slot=? ORDER BY position,id", { r, _ -> Placement(r.getObject(1, UUID::class.java), Target(r.getString(2), r.getObject(3, UUID::class.java)), r.getInt(4), r.getLong(5)) }, if (context == "explore") "explore_suggestions" else context)

    /** 일반 카탈로그의 글·목록은 관계 관리 대상이 아니므로 종류를 원본 조회에서 한정한다. */
    fun managementOrder(): List<Placement> = jdbc.query("SELECT id,target_kind,coalesce(writer_id,publication_id),position,version FROM app.discovery_placement WHERE context_kind='global' AND slot='catalog' AND target_kind IN ('writer','publication') ORDER BY position,id", { r, _ -> Placement(r.getObject(1, UUID::class.java), Target(r.getString(2), r.getObject(3, UUID::class.java)), r.getInt(4), r.getLong(5)) })

    /** Publication 표시값에 존재하지 않는 사진 asset이나 권한을 합성하지 않는다. */
    fun publications(ids: Set<UUID>): List<TargetDisplay> = if (ids.isEmpty()) emptyList() else jdbc.query("SELECT id,name,bio,avatar_bundle_key,reference_labels,active,version FROM app.publication WHERE id=ANY(?::uuid[])", { r, _ -> TargetDisplay(Target("publication", r.getObject(1, UUID::class.java)), r.getString(2), r.getString(3), null, r.getString(4), reference(mapper.readTree(r.getString(5)), false), r.getBoolean(6), r.getLong(7)) }, ids.joinToString(",", "{", "}"))

    /** 비활성 원본도 내부 관리 관계에서는 식별할 수 있게 상태를 함께 반환한다. */
    fun topicTargets(ids: Set<UUID>): List<TargetDisplay> = if (ids.isEmpty()) emptyList() else jdbc.query("SELECT id,name,reference_labels,active,version FROM app.topic WHERE id=ANY(?::uuid[])", { r, _ -> TargetDisplay(Target("topic", r.getObject(1, UUID::class.java)), r.getString(2), null, null, null, reference(mapper.readTree(r.getString(3)), true), r.getBoolean(4), r.getLong(5)) }, ids.joinToString(",", "{", "}"))

    /** 공개 소개에는 활성 원본과 보관 표시만 조회한다. */
    fun publicationProfile(id: UUID): PublicationProfile? = jdbc.query(
        "SELECT id,name,handle,avatar_bundle_key,verified,bio,about,website,reference_labels,version FROM app.publication WHERE id=? AND active",
        { r, _ -> publicationProfileRow(r) },
        id,
    ).singleOrNull()

    /** 활성 Publication만 공개 검색 후보로 투영한다. */
    fun publicationProfiles(): List<PublicationProfile> = jdbc.query(
        "SELECT id,name,handle,avatar_bundle_key,verified,bio,about,website,reference_labels,version FROM app.publication WHERE active",
        { r, _ -> publicationProfileRow(r) },
    )

    /** 단건과 검색에서 동일한 공개 소개와 보관 필드를 사용한다. */
    private fun publicationProfileRow(r: ResultSet): PublicationProfile {
        val identity = ReadingPublication(r.getObject("id", UUID::class.java), r.getString("name"), r.getString("handle"), r.getString("avatar_bundle_key"), r.getBoolean("verified"))
        return PublicationProfile(identity, r.getString("bio"), (r.getArray("about").array as Array<*>).map { it as String }, r.getString("website"), reference(mapper.readTree(r.getString("reference_labels")), false), r.getLong("version"))
    }

    /** 동일 UUID를 가진 작가와 Publication의 고정 슬롯을 구별한다. */
    fun pinnedStories(owner: Target): List<Placement> {
        val ownerClause = if (owner.kind == "writer") "context_kind='writer' AND context_user_id=?" else "context_kind='publication' AND context_publication_id=?"
        return jdbc.query(
            "SELECT id,story_id,position,version FROM app.discovery_placement WHERE slot='pinned' AND $ownerClause ORDER BY position,id",
            { r, _ -> Placement(r.getObject(1, UUID::class.java), Target("story", r.getObject(2, UUID::class.java)), r.getInt(3), r.getLong(4)) },
            owner.id,
        )
    }

    /** 고정 배치는 동일 UUID의 서로 다른 종류를 구분해 일괄 읽는다. */
    fun pinnedStories(owners: Set<Target>): Map<Target, List<Placement>> = if (owners.isEmpty()) {
        emptyMap()
    } else {
        jdbc.query(
            "SELECT context_kind,coalesce(context_user_id,context_publication_id),id,story_id,position,version FROM app.discovery_placement WHERE slot='pinned' AND ((context_kind='writer' AND context_user_id=ANY(?::uuid[])) OR (context_kind='publication' AND context_publication_id=ANY(?::uuid[]))) ORDER BY position,id",
            { r, _ -> Target(r.getString(1), r.getObject(2, UUID::class.java)) to Placement(r.getObject(3, UUID::class.java), Target("story", r.getObject(4, UUID::class.java)), r.getInt(5), r.getLong(6)) },
            owners.filter { it.kind == "writer" }.joinToString(",", "{", "}") { it.id.toString() },
            owners.filter { it.kind == "publication" }.joinToString(",", "{", "}") { it.id.toString() },
        ).groupBy({ it.first }, { it.second })
    }

    /** 카탈로그 순서는 기존 슬롯에서 조회하고 미배치 원본에 새 순서를 저장하지 않는다. */
    fun catalogOrder(kind: String, ids: Set<UUID>): List<Placement> {
        if (ids.isEmpty()) return emptyList()
        val column = when (kind) {
            "story" -> "story_id"
            "list" -> "list_id"
            "writer" -> "writer_id"
            "publication" -> "publication_id"
            else -> error("Unsupported catalog order kind")
        }
        return jdbc.query(
            "SELECT id,$column,position,version FROM app.discovery_placement WHERE context_kind='global' AND slot='catalog' AND target_kind=? AND $column=ANY(?::uuid[])",
            { r, _ -> Placement(r.getObject(1, UUID::class.java), Target(kind, r.getObject(2, UUID::class.java)), r.getInt(3), r.getLong(4)) },
            kind,
            ids.joinToString(",", "{", "}"),
        )
    }

    /** 대상 타입이 섞여도 UUID 순서가 같도록 연속된 동종 대상만 묶어 잠근다. */
    fun lock(targets: Set<Target>) {
        val ordered = targets.filter { it.kind in setOf("publication", "topic") }
            .sortedWith(compareBy<Target> { it.id.toString() }.thenBy { it.kind })
        var offset = 0
        while (offset < ordered.size) {
            val kind = ordered[offset].kind
            val from = offset
            while (offset < ordered.size && ordered[offset].kind == kind) offset++
            val ids = ordered.subList(from, offset).joinToString(",", "{", "}") { it.id.toString() }
            jdbc.query("SELECT id FROM app.$kind WHERE id=ANY(?::uuid[]) ORDER BY id FOR NO KEY UPDATE", { r, _ -> r.getObject(1, UUID::class.java) }, ids)
        }
    }

    /** 현재 Publication 행을 잠근 호출자가 소유 계정의 자격까지 확인한다. */
    fun lockPublicationAccess(actor: UUID, publication: UUID): Boolean = jdbc.query(
        "SELECT a.active AND p.active FROM app.publication_write_access a JOIN app.publication p ON p.id=a.publication_id WHERE a.user_id=? AND a.publication_id=? FOR NO KEY UPDATE OF a",
        { row, _ -> row.getBoolean(1) },
        actor,
        publication,
    ).singleOrNull() == true
}
