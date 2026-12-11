package com.kostolany.server.community.infrastructure
import com.fasterxml.jackson.databind.ObjectMapper
import com.kostolany.server.catalog.application.Target
import com.kostolany.server.community.application.PublicFollowCounts
import com.kostolany.server.community.application.PublicFollowLink
import com.kostolany.server.community.application.Relationship
import com.kostolany.server.community.application.RelationshipContext
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.sql.ResultSet
import java.util.UUID
/** community 소유 관계·개인 필터만 읽고 소유자별로 완전히 분리한다. */
@Repository
class RelationshipRepository(private val jdbc: JdbcTemplate, private val mapper: ObjectMapper) {
    /** 비활성 최소 표식도 digest에 포함하여 재활성·철회를 놓치지 않는다. */
    fun context(actor: UUID): RelationshipContext {
        val evidence = mutableListOf<String>()
        val follows = jdbc.query("SELECT target_kind,coalesce(writer_id,publication_id,topic_id),active,writer_email_enabled,version FROM app.follow WHERE actor_id=? ORDER BY target_kind,coalesce(writer_id,publication_id,topic_id)", { r, _ -> state(r) }, actor)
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

    /** 조회 신원의 종류에 맞는 역관계와 작가의 활성 정관계를 구분한다. */
    fun publicCounts(target: Target): PublicFollowCounts {
        val column = when (target.kind) {
            "writer" -> "writer_id"
            "publication" -> "publication_id"
            "topic" -> "topic_id"
            else -> error("Unsupported public follow count kind")
        }
        val followers = checkNotNull(jdbc.queryForObject("SELECT count(*) FROM app.follow WHERE active AND target_kind=? AND $column=?", Long::class.java, target.kind, target.id))
        val following = if (target.kind == "writer") checkNotNull(jdbc.queryForObject("SELECT count(*) FROM app.follow WHERE actor_id=? AND active", Long::class.java, target.id)) else 0L
        return PublicFollowCounts(followers, following)
    }

    /** 작가와 Publication의 실제 집계를 타입별 FK로 구분한다. */
    fun publicCounts(targets: Set<Target>): Map<Target, PublicFollowCounts> = if (targets.isEmpty()) {
        emptyMap()
    } else {
        jdbc.query(
            """
            SELECT t.kind,t.id,
              (SELECT count(*) FROM app.follow f WHERE f.active AND f.target_kind=t.kind
                AND ((t.kind='writer' AND f.writer_id=t.id) OR (t.kind='publication' AND f.publication_id=t.id))),
              CASE WHEN t.kind='writer' THEN (SELECT count(*) FROM app.follow f WHERE f.active AND f.actor_id=t.id) ELSE 0 END
            FROM jsonb_to_recordset(?::jsonb) AS t(kind text,id uuid)
            """.trimIndent(),
            { r, _ -> Target(r.getString(1), r.getObject(2, UUID::class.java)) to PublicFollowCounts(r.getLong(3), r.getLong(4)) },
            mapper.writeValueAsString(targets),
        ).toMap()
    }

    /** 차단 액션은 본인 정책에 필요한 writer 키만 읽는다. */
    fun blocked(actor: UUID): Set<UUID> = jdbc.query("SELECT writer_id FROM app.block WHERE actor_id=? AND active", { r, _ -> r.getObject(1, UUID::class.java) }, actor).toSet()

    /** 역관계에서 조회 신원과 같은 종류를 실제 FK 조건으로 사용한다. */
    fun publicFollowers(target: Target): List<PublicFollowLink> {
        val column = if (target.kind == "writer") "writer_id" else "publication_id"
        return jdbc.query(
            "SELECT actor_id,followed_at FROM app.follow WHERE active AND target_kind=? AND $column=?",
            { r, _ -> PublicFollowLink(Target("writer", r.getObject(1, UUID::class.java)), r.getTimestamp(2).toInstant()) },
            target.kind,
            target.id,
        )
    }

    /** 다른 계정의 이메일 선택이나 비활성 명령 표식은 공개 관계에 읽지 않는다. */
    fun publicFollowing(writer: UUID): List<PublicFollowLink> = jdbc.query(
        "SELECT target_kind,coalesce(writer_id,publication_id,topic_id),followed_at FROM app.follow WHERE actor_id=? AND active",
        { r, _ -> PublicFollowLink(Target(r.getString(1), r.getObject(2, UUID::class.java)), r.getTimestamp(3).toInstant()) },
        writer,
    )

    /** 실제 후보와 조회자가 일치하는 관계 값만 묶어서 읽는다. */
    fun states(actor: UUID, targets: Set<Target>): List<Relationship> = jdbc.query(
        """
        SELECT target_kind,coalesce(writer_id,publication_id,topic_id),active,writer_email_enabled,version
        FROM app.follow WHERE actor_id=? AND (writer_id=ANY(?::uuid[]) OR publication_id=ANY(?::uuid[]) OR topic_id=ANY(?::uuid[]))
        """.trimIndent(),
        { r, _ -> state(r) },
        actor,
        targets.filter { it.kind == "writer" }.joinToString(",", "{", "}") { it.id.toString() },
        targets.filter { it.kind == "publication" }.joinToString(",", "{", "}") { it.id.toString() },
        targets.filter { it.kind == "topic" }.joinToString(",", "{", "}") { it.id.toString() },
    )

    /** 관계 전송 타입에 현재 원본 버전과 이메일 상태를 보존한다. */
    private fun state(r: ResultSet): Relationship = Relationship(Target(r.getString(1), r.getObject(2, UUID::class.java)), r.getBoolean(3), r.getBoolean(4), r.getLong(5))

    /** 고정 PostgreSQL ICU en 비교를 사용하며 문자열 정렬 원문을 로그에 남기지 않는다. */
    fun sort(names: Map<String, String>): List<String> = jdbc.query("SELECT key FROM jsonb_to_recordset(?::jsonb) AS r(key text,name text) ORDER BY name COLLATE \"en-x-icu\",key COLLATE \"C\"", { r, _ -> r.getString(1) }, mapper.writeValueAsString(names.map { mapOf("key" to it.key, "name" to it.value) }))

    /** 서버 ICU 버전을 cursor 근거에 포함하여 비교 체계 변경 후 페이지를 혼합하지 않는다. */
    fun sortVersion(): String = checkNotNull(jdbc.queryForObject("SELECT pg_collation_actual_version(oid) FROM pg_collation WHERE collname='en-x-icu' AND collnamespace='pg_catalog'::regnamespace", String::class.java))
}
