package com.kostolany.server.content.infrastructure

import com.fasterxml.jackson.databind.ObjectMapper
import com.kostolany.server.content.application.DraftPublishing
import com.kostolany.server.content.application.PublishResult
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.sql.Timestamp
import java.util.UUID

/** 중복 확인에는 문서 대신 이미 확정한 초안 ID와 지문만 사용한다. */
data class PublicationReceiptKey(val draftId: UUID, val fingerprint: ByteArray)

/** 본인 초안의 종결 여부와 이미 확정된 발행 위치를 문서 없이 제공한다. */
data class PublicationDraftStatus(val operationId: UUID?, val storyId: UUID?)

/** 발행본과 초안의 종결 증거를 같은 콘텐츠 저장소에서 관리한다. */
@Repository
class PublicationRepository(private val jdbc: JdbcTemplate, private val mapper: ObjectMapper) {
    /** 본인 초안을 찾고 같은 시점의 성공 기록을 식별한다. */
    fun status(actor: UUID, draft: UUID): PublicationDraftStatus? = jdbc.query(
        """
        SELECT d.state,p.operation_id,p.story_id
        FROM app.draft d LEFT JOIN app.publish_receipt p ON p.draft_id=d.id AND p.actor_id=d.author_id
        WHERE d.id=? AND d.author_id=?
        """.trimIndent(),
        { row, _ ->
            val story = row.getObject(3, UUID::class.java)
            check((row.getString(1) == "published") == (story != null))
            PublicationDraftStatus(row.getObject(2, UUID::class.java), story)
        },
        draft,
        actor,
    ).singleOrNull()

    /** 행위자의 명령 키로 저장 전 충돌 여부를 비교한다. */
    fun receiptKey(actor: UUID, operation: UUID): PublicationReceiptKey? = jdbc.query(
        "SELECT draft_id,request_fingerprint FROM app.publish_receipt WHERE actor_id=? AND operation_id=?",
        { row, _ -> PublicationReceiptKey(row.getObject(1, UUID::class.java), row.getBytes(2)) },
        actor,
        operation,
    ).singleOrNull()

    /** 확정 증거에 연결된 불변 리비전과 발행 토픽에서 이전 결과를 복원한다. */
    fun result(actor: UUID, draft: UUID, operation: UUID): PublishResult? = jdbc.query(
        """
        SELECT p.id,p.story_id,p.revision_id,p.published_at,p.expected_stored_version,p.terminal_stored_version,
               r.payload,s.publication_id,s.visibility,
               ARRAY(SELECT topic_id FROM app.story_topic WHERE story_id=p.story_id ORDER BY position) AS topics
        FROM app.publish_receipt p
        JOIN app.published_revision r ON r.story_id=p.story_id AND r.id=p.revision_id
        JOIN app.story s ON s.id=p.story_id AND s.author_id=p.actor_id
        WHERE p.actor_id=? AND p.operation_id=? AND p.draft_id=?
        """.trimIndent(),
        { row, _ ->
            PublishResult(
                operation, row.getObject(1, UUID::class.java), draft, row.getObject(2, UUID::class.java), row.getObject(3, UUID::class.java), actor,
                row.getTimestamp(4).toInstant(), row.getLong(5), row.getLong(6), mapper.readTree(row.getString(7)),
                DraftPublishing((row.getArray(10).array as Array<*>).map { it as UUID }, row.getObject(8, UUID::class.java), row.getString(9) == "unlisted"),
                replayed = true,
            )
        },
        actor,
        operation,
        draft,
    ).singleOrNull()

    /** 선점한 글과 리비전 ID를 같은 처리 시각으로 기록하고 이미 검증한 초안 관계를 발행본에 연결한다. */
    fun insertStory(result: PublishResult, contentHash: ByteArray, readingMinutes: Int, referenceCount: Int) {
        val now = Timestamp.from(result.publishedAt)
        check(
            jdbc.update(
                "INSERT INTO app.story(id,author_id,publication_id,current_revision_id,kind,visibility,published_at,created_at) VALUES(?,?,?,?,'written',?,?,?)",
                result.storyId,
                result.ownerId,
                result.publishing.publicationId,
                result.revisionId,
                if (result.publishing.unlisted) "unlisted" else "public",
                now,
                now,
            ) == 1,
        )
        check(
            jdbc.update(
                "INSERT INTO app.published_revision(id,story_id,kind,title,payload,content_hash,reading_minutes,created_at) VALUES(?,?,'written',?,?::jsonb,?,?,?)",
                result.revisionId,
                result.storyId,
                result.document["title"].textValue(),
                mapper.writeValueAsString(result.document),
                contentHash,
                readingMinutes,
                now,
            ) == 1,
        )
        check(jdbc.update("INSERT INTO app.story_topic(story_id,topic_id,position) SELECT ?,topic_id,position FROM app.draft_topic WHERE draft_id=?", result.storyId, result.draftId) == result.publishing.topicIds.size)
        check(jdbc.update("UPDATE app.document_reference SET draft_id=NULL,revision_id=? WHERE draft_id=?", result.revisionId, result.draftId) == referenceCount)
    }

    /** 완성된 글과 리비전에 성공 키를 연결한 뒤 초안의 편집 자료를 정리한다. */
    fun finish(result: PublishResult, fingerprint: ByteArray, documentVersion: Long) {
        val now = Timestamp.from(result.publishedAt)
        check(
            jdbc.update(
                """
                INSERT INTO app.publish_receipt(id,draft_id,actor_id,operation_id,request_fingerprint,expected_stored_version,
                                                terminal_stored_version,document_version,story_id,revision_id,published_at)
                VALUES(?,?,?,?,?,?,?,?,?,?,?)
                """.trimIndent(),
                result.receiptId, result.draftId, result.ownerId, result.operationId, fingerprint, result.sourceStoredVersion,
                result.terminalStoredVersion, documentVersion, result.storyId, result.revisionId, now,
            ) == 1,
        )
        check(jdbc.update("DELETE FROM app.draft_topic WHERE draft_id=?", result.draftId) == result.publishing.topicIds.size)
        check(
            jdbc.update(
                """
                UPDATE app.draft SET state='published',document=NULL,publication_id=NULL,unlisted=false,
                                     stored_version=?,updated_at=?,terminal_at=?
                WHERE id=? AND author_id=? AND state='editable' AND stored_version=?
                """.trimIndent(),
                result.terminalStoredVersion,
                now,
                now,
                result.draftId,
                result.ownerId,
                result.sourceStoredVersion,
            ) == 1,
        )
    }
}
