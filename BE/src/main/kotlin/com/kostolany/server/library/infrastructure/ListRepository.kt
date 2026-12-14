package com.kostolany.server.library.infrastructure
import com.fasterxml.jackson.databind.ObjectMapper
import com.kostolany.server.library.application.ItemRecord
import com.kostolany.server.library.application.ListRecord
import com.kostolany.server.library.application.ListSavedState
import com.kostolany.server.library.application.OfflineListItem
import com.kostolany.server.library.application.PublicListDestination
import com.kostolany.server.library.application.SavedListCandidate
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.sql.ResultSet
import java.util.UUID
/** 목록 소유 원본을 묶어서 조회하며 앱 GET에서 초기화나 보충 쓰기를 하지 않는다. */
@Repository
class ListRepository(private val jdbc: JdbcTemplate, private val mapper: ObjectMapper) {
    /** 삭제 원본은 명령 replay의 현재 결과 판정에만 사용한다. */
    fun find(id: UUID, lock: Boolean = false): ListRecord? = jdbc.query("SELECT * FROM app.story_list WHERE id=?${if (lock) " FOR NO KEY UPDATE" else ""}", { r, _ -> list(r) }, id).singleOrNull()

    /** 기본 목록을 먼저 두고 생성 시각과 식별자로 소유 목록 순서를 고정한다. */
    fun owned(actor: UUID): List<ListRecord> = jdbc.query("SELECT * FROM app.story_list WHERE owner_user_id=? AND deleted_at IS NULL ORDER BY CASE kind WHEN 'reading' THEN 0 ELSE 1 END,created_at,id", { r, _ -> list(r) }, actor)

    /** 공개 목록만 FK 종류별로 조회하며 비공개와 삭제 원문은 투영하지 않는다. */
    fun publicOwned(id: UUID, publication: Boolean): List<ListRecord> {
        val ownerColumn = if (publication) "owner_publication_id" else "owner_user_id"
        return jdbc.query("SELECT * FROM app.story_list WHERE $ownerColumn=? AND visibility='public' AND kind='custom' AND deleted_at IS NULL ORDER BY created_at,id", { r, _ -> list(r) }, id)
    }

    /** 공개 목록 검색의 접근 불가 행과 개인용 원문을 조회하지 않는다. */
    fun searchable(blocked: Set<UUID>): List<ListRecord> = jdbc.query(
        "SELECT * FROM app.story_list WHERE visibility='public' AND kind='custom' AND deleted_at IS NULL AND (owner_user_id IS NULL OR NOT(owner_user_id=ANY(?::uuid[])))",
        { r, _ -> list(r) },
        blocked.joinToString(",", "{", "}"),
    )

    /** 현재 공개 목록의 식별자와 차단 판정에 필요한 개인 소유자만 읽는다. */
    fun publicOwners(ids: Set<UUID>): Map<UUID, UUID?> = if (ids.isEmpty()) {
        emptyMap()
    } else {
        jdbc.query(
            "SELECT id,owner_user_id FROM app.story_list WHERE id=ANY(?::uuid[]) AND visibility='public' AND deleted_at IS NULL",
            { r, _ -> r.getObject(1, UUID::class.java) to r.getObject(2, UUID::class.java) },
            ids.joinToString(",", "{", "}"),
        ).toMap()
    }

    /** 현재 활성 공개 목록의 제목과 개인·출판물 소유자를 일괄 확인한다. */
    fun publicDestinations(ids: Set<UUID>): Map<UUID, PublicListDestination> = if (ids.isEmpty()) {
        emptyMap()
    } else {
        jdbc.query(
            "SELECT id,owner_user_id,owner_publication_id,name FROM app.story_list WHERE id=ANY(?::uuid[]) AND kind='custom' AND visibility='public' AND deleted_at IS NULL",
            { r, _ -> r.getObject(1, UUID::class.java) to PublicListDestination(r.getObject(2, UUID::class.java), r.getObject(3, UUID::class.java), r.getString(4)) },
            ids.joinToString(",", "{", "}"),
        ).toMap()
    }

    /** 현재 공개 수명과 일치하는 본인 저장 후보만 저장 시각과 ID 순서로 읽는다. */
    fun savedCandidates(actor: UUID): List<SavedListCandidate> = jdbc.query("SELECT l.*,s.saved_at,s.version AS saved_version,s.updated_at AS saved_updated_at FROM app.saved_list s JOIN app.story_list l ON l.id=s.list_id WHERE s.saver_id=? AND s.active AND s.saved_public_epoch=l.public_epoch AND l.visibility='public' AND l.deleted_at IS NULL ORDER BY s.saved_at,l.id", { r, _ -> SavedListCandidate(list(r), r.getTimestamp("saved_at").toInstant(), r.getLong("saved_version"), r.getTimestamp("saved_updated_at").toInstant()) }, actor)

    /** 목록 표시 집계에 필요한 글 식별자만 읽고 저장 메모 전문은 불러오지 않는다. */
    fun itemReferences(ids: Set<UUID>): Map<UUID, List<UUID>> {
        if (ids.isEmpty()) return emptyMap()
        return jdbc.query("SELECT list_id,story_id FROM app.list_item WHERE list_id IN (${ids.joinToString { "?" }}) ORDER BY list_id,position,story_id", { r, _ -> r.getObject(1, UUID::class.java) to r.getObject(2, UUID::class.java) }, *ids.toTypedArray()).groupBy({ it.first }, { it.second })
    }

    /** 단건 명령의 현재 항목은 다른 항목의 메모 전문을 읽지 않고 조회한다. */
    fun item(list: UUID, story: UUID): ItemRecord? = jdbc.query("SELECT list_id,story_id,incarnation,position,note,version FROM app.list_item WHERE list_id=? AND story_id=?", { r, _ -> item(r) }, list, story).singleOrNull()

    /** 전체 순열 확인에는 본문이나 메모 없이 위치순 식별자만 읽는다. */
    fun itemIds(list: UUID): List<UUID> = jdbc.queryForList("SELECT story_id FROM app.list_item WHERE list_id=? ORDER BY position,story_id", UUID::class.java, list)

    /** 고정 크기 메모 지문만 전송하여 페이지 밖 개인 자료 조회량을 제한한다. */
    fun offlineItems(list: UUID): List<OfflineListItem> = jdbc.query(
        "SELECT story_id,incarnation,position,encode(sha256(convert_to(note,'UTF8')),'hex') AS note_hash,version FROM app.list_item WHERE list_id=? ORDER BY position,story_id",
        { r, _ -> OfflineListItem(r.getObject(1, UUID::class.java), r.getObject(2, UUID::class.java), r.getInt(3), r.getString(4), r.getLong(5)) },
        list,
    )

    /** 페이지 안에서 접근 가능한 글의 메모만 목록에 결속해 읽는다. */
    fun offlineNotes(list: UUID, stories: Set<UUID>): Map<UUID, String?> = if (stories.isEmpty()) {
        emptyMap()
    } else {
        jdbc.query(
            "SELECT story_id,note FROM app.list_item WHERE list_id=? AND story_id=ANY(?::uuid[])",
            { r, _ -> r.getObject(1, UUID::class.java) to r.getString(2) },
            list,
            stories.joinToString(",", "{", "}"),
        ).toMap()
    }

    /** 항목 원본의 nullable 메모와 독립 수명을 공개 내부 값에 보존한다. */
    private fun item(r: ResultSet): ItemRecord = ItemRecord(r.getObject(1, UUID::class.java), r.getObject(2, UUID::class.java), r.getObject(3, UUID::class.java), r.getInt(4), r.getString(5), r.getLong(6))

    /** 여러 목록의 항목을 한 쿼리로 읽고 현재 위치 순서를 유지한다. */
    fun items(ids: Set<UUID>): List<ItemRecord> {
        if (ids.isEmpty()) return emptyList()
        return jdbc.query("SELECT list_id,story_id,incarnation,position,note,version FROM app.list_item WHERE list_id IN (${ids.joinToString { "?" }}) ORDER BY list_id,position,story_id", { r, _ -> item(r) }, *ids.toTypedArray())
    }

    /** 만료된 공개 epoch의 저장 의도는 집계에서 제외하되 개인 버전 표식은 보존한다. */
    fun saved(ids: Set<UUID>, actor: UUID?): Map<UUID, ListSavedState> {
        if (ids.isEmpty()) return emptyMap()
        return jdbc.query("SELECT l.id,coalesce(bool_or(s.saver_id=? AND s.active AND s.saved_public_epoch=l.public_epoch AND l.visibility='public' AND l.deleted_at IS NULL),false),coalesce(max(s.version) FILTER (WHERE s.saver_id=?),0),count(*) FILTER (WHERE s.active AND s.saved_public_epoch=l.public_epoch AND l.visibility='public' AND l.deleted_at IS NULL) FROM app.story_list l LEFT JOIN app.saved_list s ON s.list_id=l.id WHERE l.id IN (${ids.joinToString { "?" }}) GROUP BY l.id", { r, _ -> r.getObject(1, UUID::class.java) to ListSavedState(r.getBoolean(2), r.getLong(3), r.getLong(4)) }, actor, actor, *ids.toTypedArray()).toMap()
    }

    /** DB 원본을 내부 조회 값으로 변환하며 nullable 삭제 필드를 임의 기본값으로 만들지 않는다. */
    private fun list(r: ResultSet): ListRecord = ListRecord(r.getObject("id", UUID::class.java), r.getObject("owner_user_id", UUID::class.java), r.getObject("owner_publication_id", UUID::class.java), r.getString("kind"), r.getString("name"), r.getString("description"), r.getString("visibility"), r.getLong("version"), r.getLong("metadata_version"), r.getLong("composition_version"), r.getLong("public_epoch"), mapper.readTree(r.getString("reference_display")), r.getTimestamp("deleted_at")?.toInstant(), r.getTimestamp("created_at").toInstant(), r.getTimestamp("updated_at").toInstant())
}
