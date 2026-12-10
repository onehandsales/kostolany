package com.kostolany.server.library.infrastructure
import com.kostolany.server.library.application.ItemRecord
import com.kostolany.server.library.application.ListReceipt
import com.kostolany.server.library.application.RemovalRecord
import com.kostolany.server.library.application.SavedListRecord
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.sql.Timestamp
import java.time.Instant
import java.util.UUID
/** 목록 명령의 실제 저장과 최소 성공 기록만 수행한다. */
@Repository
class ListMutationRepository(private val jdbc: JdbcTemplate) {
    /** 잠근 목록 아래 본인 저장 관계만 조회하고 무행을 가상 버전과 구별한다. */
    fun savedRelation(actor: UUID, list: UUID, lock: Boolean): SavedListRecord? = jdbc.query("SELECT active,saved_public_epoch,saved_at,version,updated_at FROM app.saved_list WHERE saver_id=? AND list_id=?${if (lock) " FOR NO KEY UPDATE" else ""}", { r, _ -> SavedListRecord(r.getBoolean(1), r.getObject(2, java.lang.Long::class.java)?.toLong(), r.getTimestamp(3)?.toInstant(), r.getLong(4), r.getTimestamp(5).toInstant()) }, actor, list).singleOrNull()

    /** 새 승인마다 버전은 증가하되 같은 유효 저장은 최초 저장 시각과 표시 시각을 유지한다. */
    fun saveRelation(actor: UUID, list: UUID, before: SavedListRecord?, active: Boolean, epoch: Long?, at: Instant): SavedListRecord {
        val same = before != null && before.active == active && before.publicEpoch == epoch
        val savedAt = if (!active) {
            null
        } else if (same) {
            before?.savedAt
        } else {
            at
        }
        val updatedAt = if (same) checkNotNull(before).updatedAt else at
        val version = (before?.version ?: 0) + 1
        if (before == null) {
            jdbc.update("INSERT INTO app.saved_list(saver_id,list_id,active,saved_public_epoch,saved_at,version,updated_at) VALUES(?,?,?,?,?,?,?)", actor, list, active, epoch, savedAt?.let(Timestamp::from), version, Timestamp.from(updatedAt))
        } else {
            check(jdbc.update("UPDATE app.saved_list SET active=?,saved_public_epoch=?,saved_at=?,version=?,updated_at=? WHERE saver_id=? AND list_id=? AND version=?", active, epoch, savedAt?.let(Timestamp::from), version, Timestamp.from(updatedAt), actor, list, before.version) == 1)
        }
        return SavedListRecord(active, epoch, savedAt, version, updatedAt)
    }

    /** 메모 CAS는 SQL 조건에서도 확인하고 같은 내용의 승인에는 표시 시각을 유지한다. */
    fun note(list: UUID, story: UUID, incarnation: UUID, expected: Long, text: String?, changed: Boolean, at: Instant) {
        check(jdbc.update("UPDATE app.list_item SET note=?,version=version+1,updated_at=CASE WHEN ? THEN ? ELSE updated_at END WHERE list_id=? AND story_id=? AND incarnation=? AND version=?", text, changed, Timestamp.from(at), list, story, incarnation, expected) == 1)
    }

    /** 목록 원문과 활성 Undo를 종결하되 이미 소비된 결과·타인 저장·discussion 참조는 보존한다. */
    fun delete(list: UUID, at: Instant) {
        check(jdbc.update("UPDATE app.story_list SET name=NULL,name_key=NULL,description=NULL,reference_display='{}'::jsonb,deleted_at=?,updated_at=?,version=version+1,metadata_version=metadata_version+1,composition_version=composition_version+1,public_epoch=public_epoch+1 WHERE id=?", Timestamp.from(at), Timestamp.from(at), list) == 1)
        jdbc.update("DELETE FROM app.list_item WHERE list_id=?", list)
        jdbc.query("SELECT id FROM app.list_item_removal WHERE list_id=? AND state='active' ORDER BY id FOR UPDATE", { r, _ -> r.getObject(1, UUID::class.java) }, list)
        jdbc.update("UPDATE app.list_item_removal SET state='invalidated',note_snapshot=NULL,previous_story_id=NULL,next_story_id=NULL,original_index=NULL WHERE list_id=? AND state='active'", list)
    }

    /** 조회 키의 명령 종류를 포함하여 다른 aggregate의 같은 operation을 섞지 않는다. */
    fun receipt(actor: UUID, kind: String, operation: UUID): ListReceipt? = jdbc.query("SELECT request_fingerprint,applied_version,target_id,result_id,result_kind FROM app.command_receipt WHERE actor_id=? AND command_kind=? AND operation_id=?", { r, _ -> ListReceipt(r.getBytes(1), r.getLong(2), r.getObject(3, UUID::class.java), r.getObject(4, UUID::class.java), r.getString(5)) }, actor, kind, operation).singleOrNull()

    /** 당시 응답 전문이나 메모는 성공 표식에 넣지 않는다. */
    fun receipt(actor: UUID, kind: String, operation: UUID, target: UUID, fingerprint: ByteArray, version: Long, result: UUID?, resultKind: String?, at: Instant) {
        jdbc.update("INSERT INTO app.command_receipt(actor_id,command_kind,operation_id,target_id,request_fingerprint,applied_version,result_id,result_kind,completed_at) VALUES(?,?,?,?,?,?,?,?,?)", actor, kind, operation, target, fingerprint, version, result, resultKind, Timestamp.from(at))
    }

    /** 신규 custom 목록만 만들며 기본 목록이나 기존 이름 원본을 덮어쓰지 않는다. */
    fun create(actor: UUID, id: UUID, name: String, key: String, description: String, visibility: String, at: Instant): Boolean = jdbc.update("INSERT INTO app.story_list(id,owner_user_id,kind,name,name_key,description,visibility,created_at,updated_at) VALUES(?,?,'custom',?,?,?,?,?,?) ON CONFLICT DO NOTHING", id, actor, name, key, description, visibility, Timestamp.from(at), Timestamp.from(at)) == 1

    /** actor 잠금 아래 이름 unique를 미리 검사하고 메타 버전만 추가로 증가시킨다. */
    fun edit(list: UUID, name: String, key: String, description: String, changed: Boolean, at: Instant): Boolean = jdbc.update("UPDATE app.story_list l SET name=?,name_key=?,description=?,version=version+1,metadata_version=metadata_version+1,updated_at=CASE WHEN ? THEN ? ELSE updated_at END WHERE id=? AND NOT EXISTS(SELECT 1 FROM app.story_list other WHERE other.owner_user_id=l.owner_user_id AND other.id<>l.id AND other.deleted_at IS NULL AND other.kind='custom' AND other.name_key=?)", name, key, description, changed, Timestamp.from(at), list, key) == 1

    /** 동일 공개 상태는 epoch와 표시 시각을 유지하고 메타 승인 버전만 증가시킨다. */
    fun visibility(list: UUID, visibility: String, revoke: Boolean, changed: Boolean, at: Instant) {
        check(jdbc.update("UPDATE app.story_list SET visibility=?,version=version+1,metadata_version=metadata_version+1,public_epoch=public_epoch+?,updated_at=CASE WHEN ? THEN ? ELSE updated_at END WHERE id=?", visibility, if (revoke) 1 else 0, changed, Timestamp.from(at), list) == 1)
    }

    /** 거래 시작 시각 대신 잠금 이후의 현재 DB 시각을 사용한다. */
    fun time(floor: Instant): Instant = jdbc.queryForObject("SELECT greatest(date_trunc('milliseconds',clock_timestamp()),?::timestamptz)", Timestamp::class.java, Timestamp.from(floor))!!.toInstant()

    /** 새 항목은 저장된 전체 순서의 끝이나 복구 위치에 하나만 삽입한다. */
    fun add(list: UUID, story: UUID, incarnation: UUID, position: Int, note: String?, at: Instant) {
        jdbc.update("INSERT INTO app.list_item(list_id,story_id,incarnation,position,note,created_at,updated_at) VALUES(?,?,?,?,?,?,?)", list, story, incarnation, position, note, Timestamp.from(at), Timestamp.from(at))
    }

    /** incarnation이 바뀐 항목을 옛 제거 명령으로 지우지 않는다. */
    fun remove(list: UUID, story: UUID, incarnation: UUID) {
        check(jdbc.update("DELETE FROM app.list_item WHERE list_id=? AND story_id=? AND incarnation=?", list, story, incarnation) == 1)
    }

    /** 위치 unique의 지연 제약 안에서 전체 위치를 한 번에 재배치한다. */
    fun positions(list: UUID, ids: List<UUID>) {
        jdbc.batchUpdate("UPDATE app.list_item SET position=? WHERE list_id=? AND story_id=?", ids.mapIndexed { index, id -> arrayOf<Any>(index, list, id) })
    }

    /** 승인 버전과 구성 변경 및 실제 내용 변경 시각을 각각 분리하여 확정한다. */
    fun advance(list: UUID, composition: Boolean, at: Instant, changed: Boolean) {
        check(jdbc.update("UPDATE app.story_list SET version=version+1,composition_version=composition_version+?,updated_at=CASE WHEN ? THEN ? ELSE updated_at END WHERE id=?", if (composition) 1 else 0, changed, Timestamp.from(at), list) == 1)
    }

    /** 현재 pair의 활성 제거 원문만 무효화하고 최소 결과 표식은 남긴다. */
    fun invalidate(list: UUID, story: UUID) {
        jdbc.query("SELECT id FROM app.list_item_removal WHERE list_id=? AND story_id=? AND state='active' ORDER BY id FOR UPDATE", { r, _ -> r.getObject(1, UUID::class.java) }, list, story)
        jdbc.update("UPDATE app.list_item_removal SET state='invalidated',note_snapshot=NULL,previous_story_id=NULL,next_story_id=NULL,original_index=NULL WHERE list_id=? AND story_id=? AND state='active'", list, story)
    }

    /** 제거 스냅샷은 receipt와 달리 현재 Undo 수명 동안만 원문을 보관한다. */
    fun removal(actor: UUID, operation: UUID, fingerprint: ByteArray, scope: UUID, item: ItemRecord, previous: UUID?, next: UUID?, version: Long, at: Instant): UUID {
        val id = UUID.randomUUID()
        jdbc.update("INSERT INTO app.list_item_removal(id,actor_id,operation_id,request_fingerprint,scope_id,list_id,story_id,removed_incarnation,state,note_snapshot,previous_story_id,next_story_id,original_index,applied_version,created_at) VALUES(?,?,?,?,?,?,?,?,'active',?,?,?,?,?,?)", id, actor, operation, fingerprint, scope, item.listId, item.storyId, item.incarnation, item.note, previous, next, item.position, version, Timestamp.from(at))
        return id
    }

    /** scope와 목록 잠금 다음에 제거 원본을 잠가 소비와 종료가 섞이지 않게 한다. */
    fun removal(id: UUID, lock: Boolean): RemovalRecord? = jdbc.query("SELECT id,actor_id,scope_id,list_id,story_id,state,note_snapshot,previous_story_id,next_story_id,original_index,restored_incarnation FROM app.list_item_removal WHERE id=?${if (lock) " FOR UPDATE" else ""}", { r, _ -> RemovalRecord(r.getObject(1, UUID::class.java), r.getObject(2, UUID::class.java), r.getObject(3, UUID::class.java), r.getObject(4, UUID::class.java), r.getObject(5, UUID::class.java), r.getString(6), r.getString(7), r.getObject(8, UUID::class.java), r.getObject(9, UUID::class.java), r.getObject(10) as Int?, r.getObject(11, UUID::class.java)) }, id).singleOrNull()

    /** 복구 원문과 결과 표식을 같은 변경으로 전이한다. */
    fun restored(id: UUID, incarnation: UUID) {
        check(jdbc.update("UPDATE app.list_item_removal SET state='restored',restored_incarnation=?,note_snapshot=NULL,previous_story_id=NULL,next_story_id=NULL,original_index=NULL WHERE id=? AND state='active'", incarnation, id) == 1)
    }

    /** 최초 확정 receipt의 버전만 읽고 과거 응답이나 메모를 복원하지 않는다. */
    fun restoredVersion(actor: UUID, list: UUID, incarnation: UUID): Long = checkNotNull(jdbc.queryForObject("SELECT min(applied_version) FROM app.command_receipt WHERE actor_id=? AND target_id=? AND command_kind='library.item.restore' AND result_kind='item' AND result_id=?", Long::class.java, actor, list, incarnation))
}
