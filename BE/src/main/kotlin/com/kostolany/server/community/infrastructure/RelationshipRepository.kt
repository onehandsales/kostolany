package com.kostolany.server.community.infrastructure
import com.fasterxml.jackson.databind.ObjectMapper
import com.kostolany.server.catalog.application.Target
import com.kostolany.server.community.application.Relationship
import com.kostolany.server.community.application.RelationshipContext
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.util.UUID
/** community 소유 관계·개인 필터만 읽고 소유자별로 완전히 분리한다. */
@Repository
class RelationshipRepository(private val jdbc: JdbcTemplate, private val mapper: ObjectMapper) {
    /** 비활성 최소 표식도 digest에 포함하여 재활성·철회를 놓치지 않는다. */
    fun context(actor: UUID): RelationshipContext {
        val evidence = mutableListOf<String>()
        val follows = jdbc.query("SELECT target_kind,coalesce(writer_id,publication_id,topic_id),active,writer_email_enabled,version FROM app.follow WHERE actor_id=? ORDER BY target_kind,coalesce(writer_id,publication_id,topic_id)", { r, _ -> Relationship(Target(r.getString(1), r.getObject(2, UUID::class.java)), r.getBoolean(3), r.getBoolean(4), r.getLong(5)) }, actor)
        val muted = jdbc.query("SELECT target_kind,coalesce(writer_id,publication_id),active,version FROM app.mute WHERE actor_id=? ORDER BY target_kind,coalesce(writer_id,publication_id)", { r, _ ->
            val target = Target(r.getString(1), r.getObject(2, UUID::class.java))
            evidence.add("mute:${target.key()}:${r.getBoolean(3)}:${r.getLong(4)}")
            if (r.getBoolean(3)) target else null
        }, actor).filterNotNull().toSet()
        val blocked = jdbc.query("SELECT writer_id,active,version FROM app.block WHERE actor_id=? ORDER BY writer_id", { r, _ ->
            val id = r.getObject(1, UUID::class.java)
            evidence.add("block:$id:${r.getBoolean(2)}:${r.getLong(3)}")
            if (r.getBoolean(2)) id else null
        }, actor).filterNotNull().toSet()
        evidence.addAll(follows.map { "${it.target.key()}:${it.version}:${it.active}:${it.emailEnabled}" })
        return RelationshipContext(follows.associateBy { it.target }, muted, blocked, evidence)
    }

    /** 고정 PostgreSQL ICU en 비교를 사용하며 문자열 정렬 원문을 로그에 남기지 않는다. */
    fun sort(names: Map<String, String>): List<String> = jdbc.query("SELECT key FROM jsonb_to_recordset(?::jsonb) AS r(key text,name text) ORDER BY name COLLATE \"en-x-icu\",key COLLATE \"C\"", { r, _ -> r.getString(1) }, mapper.writeValueAsString(names.map { mapOf("key" to it.key, "name" to it.value) }))

    /** 서버 ICU 버전을 cursor 근거에 포함하여 비교 체계 변경 후 페이지를 혼합하지 않는다. */
    fun sortVersion(): String = checkNotNull(jdbc.queryForObject("SELECT pg_collation_actual_version(oid) FROM pg_collation WHERE collname='en-x-icu' AND collnamespace='pg_catalog'::regnamespace", String::class.java))
}
