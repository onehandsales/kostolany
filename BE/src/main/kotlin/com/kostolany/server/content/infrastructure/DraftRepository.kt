package com.kostolany.server.content.infrastructure

import com.fasterxml.jackson.databind.ObjectMapper
import com.kostolany.server.content.application.DraftPublishing
import com.kostolany.server.content.application.DraftReference
import com.kostolany.server.content.application.DraftState
import com.kostolany.server.content.application.DraftSummary
import com.kostolany.server.content.application.EditableDraft
import com.kostolany.server.content.application.PublishedDraft
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.sql.Timestamp
import java.time.Instant
import java.util.UUID

/** 초안 저장소는 계정과 마지막 정렬 위치로 목록 범위를 한정한다. */
@Repository
class DraftRepository(private val jdbc: JdbcTemplate, private val mapper: ObjectMapper) {
    /** 문서를 복원하지 않고 본인 편집 가능 초안의 확정된 사진 참조를 확인한다. */
    fun containsImage(actor: UUID, draft: UUID, asset: UUID): Boolean = jdbc.queryForObject(
        """
        SELECT EXISTS (SELECT 1 FROM app.draft d JOIN app.document_reference r ON r.draft_id=d.id
          WHERE d.id=? AND d.author_id=? AND d.state='editable' AND r.kind='image' AND r.asset_id=?)
        """.trimIndent(),
        Boolean::class.javaObjectType,
        draft,
        actor,
        asset,
    ) == true

    /** 인덱스 순서로 최대 한 페이지를 읽고 사진 표시 문자를 제외한 미리보기를 투영한다. */
    fun summaries(actor: UUID, boundary: Pair<Instant, UUID>?, limit: Int): List<DraftSummary> {
        val editable = "FROM app.draft WHERE author_id = ? AND state = 'editable'"
        val orderedPage = "ORDER BY updated_at DESC, id ASC LIMIT ?"
        val (source, args) = if (boundary == null) {
            editable to arrayOf<Any>(actor, limit)
        } else {
            val updatedAt = Timestamp.from(boundary.first)
            val rows = "SELECT id, document, stored_version, document_version, updated_at $editable"
            // 같은 시각과 이전 시각을 별도 범위로 읽어 이미 반환한 동률 행의 재검사를 피한다.
            """
            FROM (
                ($rows AND updated_at = ? AND id > ? $orderedPage)
                UNION ALL
                ($rows AND updated_at < ? $orderedPage)
            ) AS candidates
            """.trimIndent() to arrayOf<Any>(actor, updatedAt, boundary.second, limit, actor, updatedAt, limit, limit)
        }
        return jdbc.query(
            """
            SELECT id, document->>'title', left(replace(document->>'body', chr(65532), ''), 160),
                   stored_version, document_version, updated_at
            $source $orderedPage
            """.trimIndent(),
            { row, _ -> DraftSummary(row.getObject(1, UUID::class.java), row.getString(2), row.getString(3), row.getLong(4), row.getLong(5), row.getTimestamp(6).toInstant()) },
            *args,
        )
    }

    /** 본인 초안과 저장 옵션 또는 발행 확정 참조를 같은 SQL에서 조회한다. */
    fun current(actor: UUID, id: UUID): DraftState? = jdbc.query(
        """
        SELECT d.*, r.story_id, r.revision_id, r.published_at, r.terminal_stored_version,
               ARRAY(SELECT topic_id FROM app.draft_topic WHERE draft_id=d.id ORDER BY position) AS topics
        FROM app.draft d LEFT JOIN app.publish_receipt r ON r.draft_id=d.id AND r.actor_id=d.author_id
        WHERE d.id=? AND d.author_id=?
        """.trimIndent(),
        { row, _ ->
            val version = row.getLong("stored_version")
            if (row.getString("state") == "published") {
                val published = checkNotNull(row.getTimestamp("published_at"))
                check(version == row.getLong("terminal_stored_version") && published == row.getTimestamp("terminal_at"))
                PublishedDraft(id, actor, version, checkNotNull(row.getObject("story_id", UUID::class.java)), checkNotNull(row.getObject("revision_id", UUID::class.java)), published.toInstant())
            } else {
                val document = mapper.readTree(row.getString("document"))
                val topics = (row.getArray("topics").array as Array<*>).map { it as UUID }
                val options = DraftPublishing(topics, row.getObject("publication_id", UUID::class.java), row.getBoolean("unlisted"))
                EditableDraft(id, actor, version, document, options, row.getTimestamp("created_at").toInstant(), row.getTimestamp("updated_at").toInstant())
            }
        },
        id,
        actor,
    ).singleOrNull()

    /** 소유권 판단에는 문서 원문을 읽지 않는다. */
    fun owner(id: UUID): UUID? = jdbc.query(
        "SELECT author_id FROM app.draft WHERE id=?",
        { row, _ -> row.getObject(1, UUID::class.java) },
        id,
    ).singleOrNull()

    /** 본인 초안을 잠그되 부재 시 다른 사용자의 초안은 잠그지 않는다. */
    fun lock(actor: UUID, id: UUID): Boolean = jdbc.query(
        "SELECT id FROM app.draft WHERE id=? AND author_id=? FOR NO KEY UPDATE",
        { row, _ -> row.getObject(1, UUID::class.java) },
        id,
        actor,
    ).isNotEmpty()

    /** DB JSONB의 유효 크기를 같은 CHECK 함수로 판정한다. */
    fun fitsDocument(document: String): Boolean = jdbc.queryForObject("SELECT app.editor_document_valid(?::jsonb)", Boolean::class.java, document) == true

    /** 없는 ID를 PK로 확정하며 다른 계정과의 경쟁을 중단된 SQL 거래 없이 판별한다. */
    fun create(actor: UUID, id: UUID, document: String, version: Long, unlisted: Boolean, at: Instant): Boolean = jdbc.update(
        "INSERT INTO app.draft(id,author_id,document,document_version,unlisted,created_at,updated_at) VALUES(?,?,?::jsonb,?,?,?,?) ON CONFLICT(id) DO NOTHING",
        id,
        actor,
        document,
        version,
        unlisted,
        Timestamp.from(at),
        Timestamp.from(at),
    ) == 1

    /** 신규 PK가 예약된 뒤 카탈로그와 자산 잠금 아래 최초 확정 시각을 기록한다. */
    fun finishCreation(id: UUID, publication: UUID?, at: Instant) {
        val now = Timestamp.from(at)
        check(jdbc.update("UPDATE app.draft SET publication_id=?,created_at=?,updated_at=? WHERE id=?", publication, now, now, id) == 1)
    }

    /** 잠근 원본의 저장 버전을 조건으로 새 전체 snapshot을 확정한다. */
    fun update(id: UUID, expected: Long, document: String, documentVersion: Long, options: DraftPublishing, at: Instant) {
        check(
            jdbc.update(
                "UPDATE app.draft SET document=?::jsonb,document_version=?,publication_id=?,unlisted=?,stored_version=stored_version+1,updated_at=? WHERE id=? AND state='editable' AND stored_version=?",
                document,
                documentVersion,
                options.publicationId,
                options.unlisted,
                Timestamp.from(at),
                id,
                expected,
            ) == 1,
        )
    }

    /** 본문과 별도로 저장된 검증된 사진 및 멘션 occurrence를 읽는다. */
    fun references(id: UUID): List<DraftReference> = jdbc.query(
        "SELECT occurrence_key,asset_id,mentioned_user_id,start_offset,end_offset FROM app.document_reference WHERE draft_id=?",
        { row, _ -> DraftReference(row.getString(1), row.getObject(2, UUID::class.java), row.getObject(3, UUID::class.java), row.getInt(4), row.getObject(5, Int::class.javaObjectType)) },
        id,
    )

    /** 토픽 순서와 모든 occurrence를 잠긴 초안의 최신 문서로 교체한다. */
    fun replaceRelations(id: UUID, topics: List<UUID>, references: List<DraftReference>) {
        jdbc.update("DELETE FROM app.draft_topic WHERE draft_id=?", id)
        jdbc.update("DELETE FROM app.document_reference WHERE draft_id=?", id)
        if (topics.isNotEmpty()) {
            jdbc.batchUpdate(
                "INSERT INTO app.draft_topic(draft_id,topic_id,position) VALUES(?,?,?)",
                topics.mapIndexed { index, topic -> arrayOf<Any>(id, topic, index) },
            )
        }
        if (references.isNotEmpty()) {
            jdbc.batchUpdate(
                "INSERT INTO app.document_reference(id,draft_id,occurrence_key,kind,asset_id,mentioned_user_id,start_offset,end_offset) VALUES(?,?,?,?,?,?,?,?)",
                references.map { reference ->
                    arrayOf<Any?>(UUID.randomUUID(), id, reference.key, if (reference.asset == null) "mention" else "image", reference.asset, reference.writer, reference.start, reference.end)
                },
            )
        }
    }

    /** 과거 적용 버전과 일치 검사에 필요한 정보만 조회한다. */
    fun receipt(actor: UUID, operation: UUID): DraftReceipt? = jdbc.query(
        "SELECT target_id,request_fingerprint,applied_version FROM app.command_receipt WHERE actor_id=? AND command_kind='content.draft.save' AND operation_id=?",
        { row, _ -> DraftReceipt(row.getObject(1, UUID::class.java), row.getBytes(2), row.getLong(3)) },
        actor,
        operation,
    ).singleOrNull()

    /** 적용한 명령의 최소 지문을 같은 거래에서 보존한다. */
    fun record(actor: UUID, id: UUID, operation: UUID, fingerprint: ByteArray, version: Long, at: Instant) {
        check(
            jdbc.update(
                "INSERT INTO app.command_receipt(actor_id,command_kind,operation_id,target_id,request_fingerprint,applied_version,completed_at) VALUES(?,'content.draft.save',?,?,?,?,?)",
                actor,
                operation,
                id,
                fingerprint,
                version,
                Timestamp.from(at),
            ) == 1,
        )
    }
}

/** 문서 전문 없이 과거 명령의 대상과 적용 버전만 보존한다. */
data class DraftReceipt(val target: UUID, val fingerprint: ByteArray, val version: Long)
