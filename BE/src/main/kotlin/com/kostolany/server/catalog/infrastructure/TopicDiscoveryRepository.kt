package com.kostolany.server.catalog.infrastructure

import com.fasterxml.jackson.databind.ObjectMapper
import com.kostolany.server.catalog.application.CurationSource
import com.kostolany.server.catalog.application.Placement
import com.kostolany.server.catalog.application.Target
import com.kostolany.server.catalog.application.Topic
import com.kostolany.server.catalog.application.TopicSource
import com.kostolany.server.catalog.application.reference
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.sql.ResultSet
import java.util.UUID

/** 토픽과 큐레이션의 카탈로그 원본만 조회한다. */
@Repository
class TopicDiscoveryRepository(private val jdbc: JdbcTemplate, private val mapper: ObjectMapper) {
    /** 보관 숫자와 토픽의 현재 표시 정보를 독립적으로 읽는다. */
    fun topic(id: UUID): TopicSource? = jdbc.query(
        "SELECT id,name,catalog_position,version,reference_labels FROM app.topic WHERE id=? AND active",
        { r, _ -> TopicSource(topicRow(r), reference(mapper.readTree(r.getString("reference_labels")), true)) },
        id,
    ).singleOrNull()

    /** 방향 관계만 합치고 자기 칩을 포함한 전체를 카탈로그 순으로 읽는다. */
    fun related(id: UUID): List<Topic> = jdbc.query(
        "SELECT id,name,catalog_position,version FROM app.topic WHERE active AND (id=? OR id IN (SELECT target_topic_id FROM app.related_topic WHERE source_topic_id=?)) ORDER BY catalog_position,id",
        { r, _ -> topicRow(r) },
        id,
        id,
    )

    /** 현재 토픽에 연동한 큐레이션만 연결 position으로 읽는다. */
    fun curations(topic: UUID): List<CurationSource> = jdbc.query(
        "SELECT c.id,c.title,c.story_list_id,c.curator_user_id,c.curator_publication_id FROM app.topic_curation tc JOIN app.curation c ON c.id=tc.curation_id WHERE tc.topic_id=? ORDER BY tc.position,c.id",
        { r, _ -> curationRow(r) },
        topic,
    )

    /** 직접 요청한 큐레이션의 현재 원본 목록과 큐레이터를 읽는다. */
    fun curation(id: UUID): CurationSource? = jdbc.query(
        "SELECT id,title,story_list_id,curator_user_id,curator_publication_id FROM app.curation WHERE id=?",
        { r, _ -> curationRow(r) },
        id,
    ).singleOrNull()

    /** 현재 토픽의 명시 stories 슬롯만 지정된 순서로 읽는다. */
    fun stories(id: UUID): List<Placement> = placements(
        "context_kind='topic' AND context_topic_id=? AND slot='stories'",
        id,
    )

    /** 큐레이션 preview 슬롯만 지정된 순서로 읽는다. */
    fun previews(id: UUID): List<Placement> = placements(
        "context_kind='curation' AND context_curation_id=? AND slot='preview'",
        id,
    )

    /** 두 고정 문맥에서만 공통 배치 행을 읽는다. */
    private fun placements(context: String, id: UUID): List<Placement> = jdbc.query(
        "SELECT id,story_id,position,version FROM app.discovery_placement WHERE $context AND target_kind='story' ORDER BY position,id",
        { r, _ -> Placement(r.getObject(1, UUID::class.java), Target("story", r.getObject(2, UUID::class.java)), r.getInt(3), r.getLong(4)) },
        id,
    )

    /** 동명 토픽도 각각의 UUID와 버전으로 표현한다. */
    private fun topicRow(r: ResultSet): Topic = Topic(r.getObject("id", UUID::class.java), r.getString("name"), r.getInt("catalog_position"), r.getLong("version"))

    /** 큐레이터의 종류는 목록 소유자와 무관한 카탈로그 FK에서 얻는다. */
    private fun curationRow(r: ResultSet): CurationSource {
        val curator = r.getObject("curator_user_id", UUID::class.java)?.let { Target("writer", it) }
            ?: Target("publication", r.getObject("curator_publication_id", UUID::class.java))
        return CurationSource(r.getObject("id", UUID::class.java), r.getString("title"), r.getObject("story_list_id", UUID::class.java), curator)
    }
}
