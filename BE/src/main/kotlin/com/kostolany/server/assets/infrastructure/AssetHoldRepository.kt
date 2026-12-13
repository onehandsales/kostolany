package com.kostolany.server.assets.infrastructure

import com.kostolany.server.assets.application.AssetHold
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.sql.Timestamp
import java.time.Instant
import java.util.UUID

/** 성공한 보유 명령의 비교와 과거 적용 버전에 필요한 최소 정보다. */
internal data class HoldReceipt(val target: UUID, val fingerprint: ByteArray, val version: Long)

/** 보유 부모·항목·명령 표식을 같은 자산 거래에서 관리한다. */
@Repository
class AssetHoldRepository(private val jdbc: JdbcTemplate) {
    /** 타인 ID와 최초 생성 경합을 구분하되 타인의 행을 잠그지 않는다. */
    fun owner(id: UUID): UUID? = jdbc.query("SELECT actor_id FROM app.asset_hold WHERE id=?", { r, _ -> r.getObject(1, UUID::class.java) }, id).singleOrNull()

    /** 본인 보유를 먼저 잠근 뒤 그 아래의 정렬된 사진 집합을 읽는다. */
    fun lock(actor: UUID, id: UUID): AssetHold? = jdbc.query(
        "SELECT editing_session_id,purpose,state,version,expires_at,updated_at FROM app.asset_hold WHERE id=? AND actor_id=? FOR NO KEY UPDATE",
        { r, _ -> AssetHold(id, r.getObject(1, UUID::class.java), r.getString(2), r.getString(3), r.getLong(4), emptyList(), r.getTimestamp(5).toInstant(), r.getTimestamp(6).toInstant()) },
        id,
        actor,
    ).singleOrNull()?.let { hold ->
        hold.copy(assetIds = jdbc.queryForList("SELECT asset_id FROM app.asset_hold_item WHERE hold_id=? ORDER BY asset_id", UUID::class.java, id))
    }

    /** 최초 요청은 사진을 잠그기 전에 보유 ID를 같은 트랜잭션에서 확보한다. */
    fun create(actor: UUID, hold: AssetHold): Boolean = jdbc.update(
        "INSERT INTO app.asset_hold(id,actor_id,editing_session_id,purpose,created_at,updated_at,expires_at) VALUES(?,?,?,?,?,?,?) ON CONFLICT (id) DO NOTHING",
        hold.holdId,
        actor,
        hold.editingSessionId,
        hold.purpose,
        Timestamp.from(hold.updatedAt),
        Timestamp.from(hold.updatedAt),
        Timestamp.from(hold.expiresAt),
    ) == 1

    /** 본인과 용도로 한정한 자산만 UUID 순서로 잠그고 그 시점의 ready 여부를 읽는다. */
    fun lockAssets(actor: UUID, purpose: String, ids: Set<UUID>): Set<UUID> {
        if (ids.isEmpty()) return emptySet()
        return jdbc.query(
            "SELECT id,state FROM app.asset WHERE uploader_id=? AND purpose=? AND id=ANY(?::uuid[]) ORDER BY id FOR UPDATE",
            { r, _ -> r.getObject(1, UUID::class.java).takeIf { r.getString(2) == "ready" } },
            actor,
            purpose,
            ids.joinToString(",", "{", "}"),
        ).filterNotNull().toSet()
    }

    /** 확정한 집합에서 빠지거나 추가된 항목을 집합 SQL로 반영한다. */
    fun replaceItems(actor: UUID, hold: AssetHold, removed: Set<UUID>, added: Set<UUID>) {
        if (removed.isNotEmpty()) {
            check(
                jdbc.update(
                    "DELETE FROM app.asset_hold_item WHERE hold_id=? AND asset_id=ANY(?::uuid[])",
                    hold.holdId,
                    removed.joinToString(",", "{", "}"),
                ) == removed.size,
            )
        }
        if (added.isNotEmpty()) {
            check(
                jdbc.update(
                    "INSERT INTO app.asset_hold_item(hold_id,asset_id,actor_id,purpose) SELECT ?, asset_id, ?, ? FROM unnest(?::uuid[]) AS item(asset_id)",
                    hold.holdId,
                    actor,
                    hold.purpose,
                    added.joinToString(",", "{", "}"),
                ) == added.size,
            )
        }
    }

    /** 기존 버전을 대조하며 마지막 기한과 종결 시각을 한 행에 확정한다. */
    fun update(previous: AssetHold, next: AssetHold) {
        val at = Timestamp.from(next.updatedAt)
        check(
            jdbc.update(
                "UPDATE app.asset_hold SET state=?,version=?,updated_at=?,expires_at=?,released_at=?,expired_at=? WHERE id=? AND version=? AND state='active'",
                next.state, next.version, at, Timestamp.from(next.expiresAt), at.takeIf { next.state == "released" }, at.takeIf { next.state == "expired" }, previous.holdId, previous.version,
            ) == 1,
        )
    }

    /** 종류와 계정에 결속된 명령의 과거 적용 버전을 조회한다. */
    internal fun receipt(actor: UUID, kind: String, operation: UUID): HoldReceipt? = jdbc.query(
        "SELECT target_id,request_fingerprint,applied_version FROM app.command_receipt WHERE actor_id=? AND command_kind=? AND operation_id=?",
        { r, _ -> HoldReceipt(r.getObject(1, UUID::class.java), r.getBytes(2), r.getLong(3)) },
        actor,
        kind,
        operation,
    ).singleOrNull()

    /** 과거 항목 목록 없이 성공한 명령의 표식만 보유 변경과 함께 기록한다. */
    fun record(actor: UUID, kind: String, operation: UUID, hold: AssetHold, fingerprint: ByteArray, at: Instant) {
        check(
            jdbc.update(
                "INSERT INTO app.command_receipt(actor_id,command_kind,operation_id,target_id,request_fingerprint,applied_version,completed_at) VALUES(?,?,?,?,?,?,?)",
                actor,
                kind,
                operation,
                hold.holdId,
                fingerprint,
                hold.version,
                Timestamp.from(at),
            ) == 1,
        )
    }
}
