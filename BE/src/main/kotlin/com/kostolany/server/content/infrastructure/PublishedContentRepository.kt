package com.kostolany.server.content.infrastructure
import com.fasterxml.jackson.databind.ObjectMapper
import com.kostolany.server.content.application.PublishedCardSource
import com.kostolany.server.content.application.PublishedContent
import com.kostolany.server.content.application.PublishedExplanation
import com.kostolany.server.content.application.PublishedImageReference
import com.kostolany.server.content.application.PublishedStoryDestination
import com.kostolany.server.shared.api.ApiFailure
import org.springframework.http.HttpStatus
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.core.PreparedStatementCreator
import org.springframework.jdbc.core.RowCallbackHandler
import org.springframework.stereotype.Repository
import java.sql.ResultSet
import java.util.UUID
/** 콘텐츠 소유 테이블만 조회하며 revision 소속과 종류 불일치를 성공으로 숨기지 않는다. */
@Repository
class PublishedContentRepository(private val jdbc: JdbcTemplate, private val mapper: ObjectMapper) {
    /** 승인된 불변 버전에서 해당 사진 참조가 하나라도 있는지만 확인한다. */
    fun containsImage(revision: UUID, asset: UUID): Boolean = jdbc.queryForObject(
        "SELECT EXISTS (SELECT 1 FROM app.document_reference WHERE revision_id=? AND kind='image' AND asset_id=?)",
        Boolean::class.javaObjectType,
        revision,
        asset,
    ) == true

    /** 카드 표지에 필요한 첫 사진만 추출하고 본문 문자열을 JDBC로 전송하지 않는다. */
    fun cards(ids: Set<UUID>): List<PublishedCardSource> = if (ids.isEmpty()) emptyList() else selectCards("s.id=ANY(?::uuid[])", ids.joinToString(",", "{", "}"))

    /** 글의 접근과 제목에 필요한 값만 읽고 현재 revision의 무결성은 기존 조회와 함께 검사한다. */
    fun destinations(ids: Set<UUID>): List<PublishedStoryDestination> = if (ids.isEmpty()) {
        emptyList()
    } else {
        jdbc.query(
            "SELECT s.id,s.author_id,s.kind,s.visibility,r.story_id AS revision_story,r.kind AS revision_kind,r.selection_schema_version,r.title FROM app.story s LEFT JOIN app.published_revision r ON r.id=s.current_revision_id WHERE s.id=ANY(?::uuid[])",
            { r, _ -> PublishedStoryDestination(currentStoryId(r), r.getObject("author_id", UUID::class.java), r.getString("visibility"), r.getString("title")) },
            ids.joinToString(",", "{", "}"),
        )
    }

    /** 작성자와 Publication 소속은 같은 UUID에서도 각 FK와 공개 상태로 읽는다. */
    fun identityCards(id: UUID, publication: Boolean, visibility: String): List<PublishedCardSource> {
        val ownerColumn = if (publication) "publication_id" else "author_id"
        return selectCards("s.$ownerColumn=? AND s.visibility=?", id, visibility)
    }

    /** 직접 조회와 공개 신원 목록이 같은 현재 카드와 revision 검증을 사용한다. */
    private fun selectCards(predicate: String, vararg arguments: Any): List<PublishedCardSource> = jdbc.query("SELECT s.id,s.author_id,s.publication_id,s.current_revision_id,s.kind,s.visibility,s.member_only,s.published_at,r.story_id AS revision_story,r.kind AS revision_kind,r.title,r.presentation::text,r.reading_minutes,r.selection_schema_version,CASE WHEN s.kind='written' THEN r.payload->'images'->0 ELSE NULL END AS first_image FROM app.story s LEFT JOIN app.published_revision r ON r.id=s.current_revision_id WHERE $predicate", { r, _ ->
        val id = currentStoryId(r)
        PublishedCardSource(id, r.getObject("author_id", UUID::class.java), r.getObject("publication_id", UUID::class.java), r.getObject("current_revision_id", UUID::class.java), r.getString("kind"), r.getString("visibility"), r.getBoolean("member_only"), r.getTimestamp("published_at")?.toInstant(), r.getString("title"), mapper.readTree(r.getString("presentation")), r.getString("first_image")?.let { mapper.readTree(it) }, r.getInt("reading_minutes"))
    }, *arguments)

    /** 같은 글의 현재 버전만 결합하고 누락된 참조는 무결성 오류로 거절한다. */
    fun read(ids: Set<UUID>): List<PublishedContent> = if (ids.isEmpty()) {
        emptyList()
    } else {
        jdbc.query("SELECT s.*,r.story_id AS revision_story,r.kind AS revision_kind,r.title,r.payload::text,r.presentation::text,r.personal_passage_enabled,r.reading_minutes,r.selection_schema_version FROM app.story s LEFT JOIN app.published_revision r ON r.id=s.current_revision_id WHERE s.id=ANY(?::uuid[])", { r, _ ->
            val id = currentStoryId(r)
            PublishedContent(id, r.getObject("author_id", UUID::class.java), r.getObject("publication_id", UUID::class.java), r.getObject("current_revision_id", UUID::class.java), r.getString("kind"), r.getString("visibility"), r.getBoolean("member_only"), r.getTimestamp("published_at")?.toInstant(), r.getString("title"), mapper.readTree(r.getString("payload")), mapper.readTree(r.getString("presentation")), r.getBoolean("personal_passage_enabled"), r.getInt("reading_minutes"))
        }, ids.joinToString(",", "{", "}"))
    }

    /** 본문·카드·이동 조회가 같은 현재 버전 소속·종류·선택 스키마를 검사한다. */
    private fun currentStoryId(r: ResultSet): UUID {
        val id = r.getObject("id", UUID::class.java)
        if (r.getObject("revision_story", UUID::class.java) != id || r.getString("kind") != r.getString("revision_kind") || r.getInt("selection_schema_version") != 1) {
            throw ApiFailure(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR", "본문 원본을 확인할 수 없어요.")
        }
        return id
    }

    /** 정식 토픽 소속의 공개 글만 집계하며 차단 작가의 글은 제외한다. */
    fun publicTopicCount(topic: UUID, blocked: Set<UUID>): Long = checkNotNull(
        jdbc.queryForObject(
            "SELECT count(*) FROM app.story_topic st JOIN app.story s ON s.id=st.story_id WHERE st.topic_id=? AND s.visibility='public' AND NOT (s.author_id=ANY(?::uuid[]))",
            Long::class.java,
            topic,
            blocked.joinToString(",", "{", "}"),
        ),
    )

    /** 차단되지 않은 공개 작성 글의 작가 식별자만 읽는다. */
    fun publicWrittenAuthors(blocked: Set<UUID>): Set<UUID> = jdbc.queryForList(
        "SELECT DISTINCT author_id FROM app.story WHERE visibility='public' AND kind='written' AND NOT(author_id=ANY(?::uuid[]))",
        UUID::class.java,
        blocked.joinToString(",", "{", "}"),
    ).toSet()

    /** 정확한 문자열 비교를 위해 현재 공개 원본을 소량씩 읽고 본문은 저장하지 않는다. */
    fun searchPublicStories(blocked: Set<UUID>, matches: (UUID?, String) -> Boolean): Set<UUID> {
        val statement = """
            SELECT s.id,s.author_id,s.kind,r.kind AS revision_kind,
              concat_ws(' ',r.title,CASE WHEN s.kind='written' THEN r.payload->>'body'
                ELSE concat_ws(' ',r.presentation->>'subtitle',r.presentation->>'sourceName') END) AS search_fields
            FROM app.story s JOIN app.published_revision r ON r.story_id=s.id AND r.id=s.current_revision_id
            WHERE s.visibility='public' AND NOT(s.author_id=ANY(?::uuid[]))
        """.trimIndent()
        val matching = mutableSetOf<UUID>()
        jdbc.query(
            PreparedStatementCreator { connection ->
                connection.prepareStatement(statement).apply {
                    fetchSize = 128
                    setString(1, blocked.joinToString(",", "{", "}"))
                }
            },
            RowCallbackHandler { row ->
                val kind = row.getString("kind")
                check(kind == row.getString("revision_kind")) { "search revision integrity" }
                val writtenAuthor = if (kind == "written") row.getObject("author_id", UUID::class.java) else null
                if (matches(writtenAuthor, row.getString("search_fields"))) matching.add(row.getObject("id", UUID::class.java))
            },
        )
        return matching
    }

    /** 네 단계의 지원 목록은 설명 본문을 전송하지 않고 순서만 조회한다. */
    fun levels(revision: UUID): List<String> = jdbc.query("SELECT level FROM app.level_content WHERE revision_id=? ORDER BY array_position(ARRAY['elementary','middle','high','adult'],level::text)", { r, _ -> r.getString(1) }, revision)

    /** 오프라인 후보의 지원 수준만 일괄 조회한다. */
    fun offlineLevels(revisions: Set<UUID>): Map<UUID, List<String>> = if (revisions.isEmpty()) {
        emptyMap()
    } else {
        jdbc.query(
            "SELECT revision_id,level FROM app.level_content WHERE revision_id=ANY(?::uuid[]) ORDER BY revision_id,array_position(ARRAY['elementary','middle','high','adult'],level::text)",
            { r, _ -> r.getObject(1, UUID::class.java) to r.getString(2) },
            revisions.joinToString(",", "{", "}"),
        ).groupBy({ it.first }, { it.second })
    }

    /** 참조 본문에서 이미지 bundle 키만 투영하여 페이지 밖 본문 전송을 피한다. */
    fun offlineBundles(revisions: Set<UUID>): Map<UUID, List<String>> = if (revisions.isEmpty()) {
        emptyMap()
    } else {
        jdbc.query(
            """
        SELECT r.id,b.block->>'bundleKey' FROM app.published_revision r
        CROSS JOIN LATERAL jsonb_array_elements(r.payload->'blocks') AS b(block)
        WHERE r.id=ANY(?::uuid[]) AND r.kind='reference' AND b.block->>'kind'='image' AND b.block->>'bundleKey' IS NOT NULL
            """.trimIndent(),
            { r, _ -> r.getObject(1, UUID::class.java) to r.getString(2) },
            revisions.joinToString(",", "{", "}"),
        ).groupBy({ it.first }, { it.second })
    }

    /** 요청한 하나의 설명을 PK 조건으로 읽고 원문 문자열을 보존한다. */
    fun explanation(revision: UUID, level: String): PublishedExplanation? = jdbc.query("SELECT level,paragraphs,example FROM app.level_content WHERE revision_id=? AND level=?", { r, _ -> PublishedExplanation(r.getString(1), (r.getArray(2).array as Array<*>).map { checkNotNull(it) as String }, r.getString(3)) }, revision, level).singleOrNull()

    /** 토픽 FK만 반환하여 표시 원본은 catalog 공개 계약으로 읽게 한다. */
    fun topics(story: UUID): List<UUID> = jdbc.query("SELECT topic_id FROM app.story_topic WHERE story_id=? ORDER BY position", { r, _ -> r.getObject(1, UUID::class.java) }, story)

    /** 명시 배치와 별개인 글의 토픽 소속만 일괄 읽는다. */
    fun topics(stories: Set<UUID>): Map<UUID, List<UUID>> = if (stories.isEmpty()) {
        emptyMap()
    } else {
        jdbc.query(
            "SELECT story_id,topic_id FROM app.story_topic WHERE story_id=ANY(?::uuid[]) ORDER BY story_id,position",
            { r, _ -> r.getObject(1, UUID::class.java) to r.getObject(2, UUID::class.java) },
            stories.joinToString(",", "{", "}"),
        ).groupBy({ it.first }, { it.second })
    }

    /** 콘텐츠가 소유한 참조만 조회하고 파일 위치나 공급자 객체를 반환하지 않는다. */
    fun images(revisions: Set<UUID>): Map<UUID, List<PublishedImageReference>> = if (revisions.isEmpty()) emptyMap() else jdbc.query("SELECT revision_id,asset_id,occurrence_key,start_offset FROM app.document_reference WHERE revision_id=ANY(?::uuid[]) AND kind='image'", { r, _ -> r.getObject(1, UUID::class.java) to PublishedImageReference(r.getObject(2, UUID::class.java), r.getString(3), r.getInt(4)) }, revisions.joinToString(",", "{", "}")).groupBy({ it.first }, { it.second })
}
