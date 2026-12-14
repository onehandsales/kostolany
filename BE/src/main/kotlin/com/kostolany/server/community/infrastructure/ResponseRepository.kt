package com.kostolany.server.community.infrastructure

import com.fasterxml.jackson.databind.ObjectMapper
import com.kostolany.server.catalog.application.Target
import com.kostolany.server.community.application.ResponseCandidate
import com.kostolany.server.community.application.ResponseNode
import com.kostolany.server.community.application.ResponsePayload
import com.kostolany.server.community.application.ResponseQuote
import com.kostolany.server.community.application.ResponseReaction
import com.kostolany.server.community.application.ResponseRecord
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.util.UUID

/** 응답 원본과 반응을 배치로 조회하며 다른 모듈의 저장소를 참조하지 않는다. */
@Repository
class ResponseRepository(private val jdbc: JdbcTemplate, private val mapper: ObjectMapper) {
    /** 관리 후보는 개별 숨김 원본만 읽으며 조상이나 차단의 파생 비노출을 포함하지 않는다. */
    fun hiddenIds(discussion: UUID): Set<UUID> = jdbc.queryForList("SELECT id FROM app.response WHERE discussion_id=? AND hidden AND NOT deleted ORDER BY id", UUID::class.java, discussion).toSet()

    /** 숨긴 조상의 하위를 재귀 제외하고 중복 제거로 손상된 순환에서도 종료한다. */
    fun nodes(discussion: UUID, blocked: Set<UUID>): List<ResponseNode> = jdbc.query(
        """
        WITH RECURSIVE excluded(id) AS (
          SELECT id FROM app.response WHERE discussion_id=? AND (hidden OR author_id=ANY(?::uuid[]))
          UNION
          SELECT child.id FROM app.response child JOIN excluded parent ON child.parent_id=parent.id WHERE child.discussion_id=?
        )
        SELECT id,parent_id,author_id,deleted FROM app.response
        WHERE discussion_id=? AND id NOT IN(SELECT id FROM excluded) ORDER BY id
        """.trimIndent(),
        { r, _ -> ResponseNode(r.getObject("id", UUID::class.java), r.getObject("parent_id", UUID::class.java), r.getObject("author_id", UUID::class.java), r.getBoolean("deleted")) },
        discussion,
        array(blocked),
        discussion,
        discussion,
    )

    /** 정렬과 변경 감지용 최소 후보만 운반하고 전체 후보의 긴 본문은 DB에 둔다. */
    fun candidates(ids: Set<UUID>): List<ResponseCandidate> {
        if (ids.isEmpty()) return emptyList()
        return jdbc.query("SELECT r.id,r.author_id,r.created_at,r.relevance,encode(sha256(convert_to(jsonb_build_array(to_jsonb(r),to_jsonb(q))::text,'UTF8')),'hex') AS digest FROM app.response r LEFT JOIN app.response_quote q ON q.response_id=r.id WHERE r.id=ANY(?::uuid[]) ORDER BY r.id", { r, _ -> ResponseCandidate(r.getObject("id", UUID::class.java), r.getObject("author_id", UUID::class.java), r.getTimestamp("created_at").toInstant(), r.getInt("relevance"), r.getString("digest")) }, array(ids))
    }

    /** 실제 단일 반응 합계와 조회자의 비활성 표식 버전도 함께 읽는다. */
    fun reactions(ids: Set<UUID>, actor: UUID?): Map<UUID, ResponseReaction> {
        if (ids.isEmpty()) return emptyMap()
        return jdbc.query("SELECT response_id,count(*) FILTER(WHERE active) AS total,coalesce(bool_or(active) FILTER(WHERE actor_id=?),false) AS mine,coalesce(max(version) FILTER(WHERE actor_id=?),0) AS version FROM app.response_reaction WHERE response_id=ANY(?::uuid[]) GROUP BY response_id", { r, _ -> r.getObject("response_id", UUID::class.java) to ResponseReaction(r.getBoolean("mine"), r.getLong("total"), r.getLong("version")) }, actor, actor, array(ids)).toMap()
    }

    /** 선택된 페이지의 본문과 구절만 조립하며 삭제 원문의 반환은 상위 투영에서 다시 막는다. */
    fun payloads(ids: Set<UUID>): Map<UUID, ResponsePayload> {
        if (ids.isEmpty()) return emptyMap()
        return jdbc.query("SELECT r.*,q.story_id AS quote_story,q.revision_id AS quote_revision,q.representation,q.start_utf16,q.end_utf16,q.text AS quote_text FROM app.response r LEFT JOIN app.response_quote q ON q.response_id=r.id WHERE r.id=ANY(?::uuid[])", { r, _ ->
            val row = ResponseRecord(r.getObject("id", UUID::class.java), r.getObject("discussion_id", UUID::class.java), r.getObject("parent_id", UUID::class.java), r.getObject("author_id", UUID::class.java), r.getString("body"), r.getBoolean("deleted"), r.getBoolean("hidden"), r.getTimestamp("created_at").toInstant(), r.getTimestamp("edited_at")?.toInstant(), r.getInt("relevance"), mapper.readTree(r.getString("reference_display")), r.getLong("version"))
            val quote = r.getObject("quote_story", UUID::class.java)?.let { ResponseQuote(it, r.getObject("quote_revision", UUID::class.java), r.getString("representation"), r.getInt("start_utf16"), r.getInt("end_utf16"), r.getString("quote_text")) }
            row.id to ResponsePayload(row, quote)
        }, array(ids)).toMap()
    }

    /** 직접 이동의 대상은 응답이 소유한 토론의 typed target에서만 도출한다. */
    fun target(id: UUID): Target? = jdbc.query("SELECT d.target_kind,d.story_id,d.list_id FROM app.response r JOIN app.discussion d ON d.id=r.discussion_id WHERE r.id=?", { r, _ -> Target(r.getString("target_kind"), r.getObject(if (r.getString("target_kind") == "story") "story_id" else "list_id", UUID::class.java)) }, id).singleOrNull()

    /** 선택된 응답에서 루트까지만 검사하며 숨긴 조상과 소유자 차단을 동일하게 적용한다. */
    internal fun visibleStoryResponses(ids: Set<UUID>, stories: Set<UUID>, viewerOwnedStories: Set<UUID>, blocked: Set<UUID>): Map<UUID, UUID> {
        if (ids.isEmpty() || stories.isEmpty()) return emptyMap()
        return jdbc.query(
            """
            WITH RECURSIVE displayed(candidate,story_id,discussion_id,parent_id,owner_view) AS (
              SELECT r.id,d.story_id,r.discussion_id,r.parent_id,d.story_id=ANY(?::uuid[])
              FROM app.response r JOIN app.discussion d ON d.id=r.discussion_id
              WHERE r.id=ANY(?::uuid[]) AND d.target_kind='story' AND d.story_id=ANY(?::uuid[])
                AND d.state<>'hidden' AND NOT r.deleted AND NOT r.hidden
                AND NOT (d.story_id=ANY(?::uuid[]) AND r.author_id=ANY(?::uuid[]))
              UNION
              SELECT c.candidate,c.story_id,c.discussion_id,p.parent_id,c.owner_view
              FROM displayed c JOIN app.response p ON p.id=c.parent_id AND p.discussion_id=c.discussion_id
              WHERE NOT p.hidden AND NOT (c.owner_view AND p.author_id=ANY(?::uuid[]))
            )
            SELECT candidate,story_id FROM displayed WHERE parent_id IS NULL
            """.trimIndent(),
            { r, _ -> r.getObject(1, UUID::class.java) to r.getObject(2, UUID::class.java) },
            array(viewerOwnedStories),
            array(ids),
            array(stories),
            array(viewerOwnedStories),
            array(blocked),
            array(blocked),
        ).toMap()
    }

    /** 검증된 UUID 집합만 PostgreSQL 배열로 바인딩하며 SQL에 사용자 원문을 연결하지 않는다. */
    private fun array(ids: Set<UUID>): String = ids.joinToString(",", "{", "}")
}
