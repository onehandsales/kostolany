package com.kostolany.server.assets.infrastructure

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import com.kostolany.server.assets.application.AssetAttribution
import com.kostolany.server.assets.application.AssetPreparation
import com.kostolany.server.assets.application.AssetPreparationInput
import com.kostolany.server.assets.application.AssetReadRecord
import com.kostolany.server.assets.application.AssetReadTarget
import com.kostolany.server.assets.application.PhotoObject
import com.kostolany.server.assets.application.PreparedAssetMetadata
import com.kostolany.server.assets.application.UNSPLASH_ATTRIBUTION_HOSTS
import com.kostolany.server.assets.application.UnsplashPhoto
import com.kostolany.server.assets.application.invalidStoredAssetMetadata
import com.kostolany.server.assets.application.unsplashHttpsAddress
import com.kostolany.server.shared.api.ApiFailure
import org.springframework.http.HttpStatus
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.sql.ResultSet
import java.sql.Timestamp
import java.time.Instant
import java.util.UUID

/** 사진을 확정 참조로 옮길 때 필요한 준비 보호 상태를 표현한다. */
data class PreparationProtection(val id: UUID, val active: Boolean, val version: Long, val updatedAt: Instant)

/** 원본 자산의 소유권 범위 안에서 복구할 검증 정보를 읽는다. */
data class RecoveryPhoto(val purpose: String, val origin: String, val state: String, val verified: Boolean, val file: AssetPreparationInput.File?, val description: String, val credit: String)

/** 준비 응답과 외부로 노출하지 않을 요청 지문과 staging 위치를 보존한다. */
data class StoredPreparation(val preparation: AssetPreparation, val fingerprint: ByteArray, val bucket: String?, val path: String?, val confirmationFingerprint: ByteArray? = null)

/** 준비 접수와 보호 이전에 쓰는 자산 원본을 같은 거래에서 유지한다. */
@Repository
class AssetPreparationRepository(private val jdbc: JdbcTemplate, private val mapper: ObjectMapper) {
    /** 행 잠금 획득 이후 업무 판정에 사용할 밀리초 DB 시각을 읽는다. */
    fun now(): Instant = checkNotNull(jdbc.queryForObject("SELECT date_trunc('milliseconds',clock_timestamp())", Timestamp::class.java)).toInstant()

    /** 본인의 operation 유일 키로 명령 지문과 현재 사진 가용성을 읽는다. */
    fun find(actor: UUID, operation: UUID, lock: Boolean = false): StoredPreparation? = select(actor, operation, "p.operation_id", lock)

    /** 준비 식별자로 본인의 현재 준비 및 자산 상태를 함께 읽는다. */
    fun byId(actor: UUID, id: UUID, lock: Boolean = false): StoredPreparation? = select(actor, id, "p.id", lock)

    /** 서버가 선택한 열과 같은 소유 범위로 두 준비 조회를 수행한다. */
    private fun select(actor: UUID, id: UUID, key: String, lock: Boolean): StoredPreparation? {
        val lockClause = if (lock) " FOR NO KEY UPDATE OF p" else ""
        return jdbc.query(
            """
            SELECT p.id,p.operation_id,p.confirmation_operation_id,p.asset_id,p.purpose,p.state,p.version,
                   p.error_code,p.next_attempt_at,p.protection_state,p.deadline_at,p.protection_expires_at,
                   p.request_fingerprint,p.confirmation_fingerprint,p.staging_bucket,p.staging_key,a.state AS asset_state,
                   a.version AS asset_version,a.origin,a.width,a.height,a.mime_type,a.byte_size,
                   encode(a.sha256,'hex') AS sha256,a.description,a.credit,a.provider_metadata
            FROM app.asset_preparation p JOIN app.asset a ON a.id=p.asset_id
            WHERE p.actor_id=? AND $key=?
            """.trimIndent() + lockClause,
            { row, _ -> stored(row) },
            actor,
            id,
        ).singleOrNull()
    }

    /** 본인에게 이미 귀속된 확인 명령의 준비 식별자를 조회한다. */
    fun confirmationTarget(actor: UUID, operation: UUID): UUID? = jdbc.query(
        "SELECT id FROM app.asset_preparation WHERE actor_id=? AND confirmation_operation_id=?",
        { row, _ -> row.getObject(1, UUID::class.java) },
        actor,
        operation,
    ).singleOrNull()

    /** 최초 확인의 명령 증거와 검증 가능 시점을 같은 변경으로 저장한다. */
    fun confirm(current: AssetPreparation, operation: UUID, fingerprint: ByteArray, sha256: ByteArray, now: Instant): AssetPreparation {
        if (current.version == 9007199254740991L) versionExhausted()
        val at = Timestamp.from(now)
        check(
            jdbc.update(
                """
            UPDATE app.asset_preparation
            SET confirmation_operation_id=?,confirmation_fingerprint=?,declared_sha256=?,
                state='verifying',next_attempt_at=?,updated_at=?,version=version+1
            WHERE id=? AND state='awaiting_upload' AND version=?
                """.trimIndent(),
                operation,
                fingerprint,
                sha256,
                at,
                at,
                current.preparationId,
                current.version,
            ) == 1,
        )
        return current.copy(confirmationOperationId = operation, state = "verifying", retryAt = now, version = current.version + 1)
    }

    /** 다른 계정의 사진은 잠그지 않고 본인의 복구 원본만 지정한 순서로 잠근다. */
    fun recovery(actor: UUID, asset: UUID): RecoveryPhoto? = jdbc.query(
        """
        SELECT purpose,origin,state,ready_at,sha256,mime_type,byte_size,width,height,description,credit
        FROM app.asset WHERE id=? AND uploader_id=? FOR NO KEY UPDATE
        """.trimIndent(),
        { row, _ ->
            val type = row.getString("mime_type")
            val file = type?.let { AssetPreparationInput.File(it, row.getLong("byte_size"), row.getLong("width"), row.getLong("height")) }
            RecoveryPhoto(row.getString("purpose"), row.getString("origin"), row.getString("state"), row.getTimestamp("ready_at") != null && row.getBytes("sha256") != null, file, row.getString("description"), row.getString("credit"))
        },
        asset,
        actor,
    ).singleOrNull()

    /** 새 자산과 준비 및 선택 사용 기록의 최초 상태를 함께 저장한다. */
    fun create(actor: UUID, input: AssetPreparationInput, fingerprint: ByteArray, stagingBucket: String, selection: UnsplashPhoto?, recovery: RecoveryPhoto?, now: Instant): StoredPreparation {
        val id = UUID.randomUUID()
        val asset = UUID.randomUUID()
        val deadline = now.plusSeconds(86400)
        val created = Timestamp.from(now)
        val end = Timestamp.from(deadline)
        val external = selection != null
        val bucket = if (external) null else stagingBucket
        val path = if (external) null else "staging/$id/source"
        val state = if (external) "verifying" else "awaiting_upload"
        val pendingAt = if (external) created else null
        check(
            jdbc.update(
                """
                INSERT INTO app.asset(id,uploader_id,purpose,origin,provider_asset_id,description,credit,created_at,updated_at)
                VALUES (?,?,?,?,?,?,?,?,?)
                """.trimIndent(),
                asset, actor, input.purpose, input.origin, selection?.providerAssetId, recovery?.description.orEmpty(), recovery?.credit.orEmpty(), created, created,
            ) == 1,
        )
        check(
            jdbc.update(
                """
                INSERT INTO app.asset_preparation(
                    id,actor_id,asset_id,operation_id,recovery_asset_id,request_fingerprint,purpose,state,
                    staging_bucket,staging_key,declared_mime,declared_size,declared_width,declared_height,
                    transform_version,provider_selection,provider_event_state,provider_event_next_attempt_at,
                    next_attempt_at,deadline_at,protection_expires_at,created_at,updated_at
                ) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?::jsonb,?,?,?,?,?,?,?)
                """.trimIndent(),
                id, actor, asset, input.operationId, input.recoveryOfAssetId, fingerprint, input.purpose, state,
                bucket, path, input.file?.mimeType, input.file?.byteSize, input.file?.width, input.file?.height,
                if (external) null else 1, selection?.let { mapper.writeValueAsString(it) }, if (external) "pending" else "not_required", pendingAt,
                pendingAt, end, end, created, created,
            ) == 1,
        )
        return StoredPreparation(
            AssetPreparation(id, input.operationId, null, asset, input.purpose, state, 1L, "pending", null, null, pendingAt?.toInstant(), "active", deadline, deadline),
            fingerprint,
            bucket,
            path,
        )
    }

    /** 이미 예약한 긴 보호는 유지하며 외부 발급보다 앞서 staging 보호를 확정한다. */
    fun protectUpload(row: StoredPreparation, until: Instant) {
        val preparation = row.preparation
        check(
            jdbc.update(
                """
                UPDATE app.asset_preparation SET upload_not_after=GREATEST(upload_not_after,?)
                WHERE id=? AND version=? AND state='awaiting_upload'
                """.trimIndent(),
                Timestamp.from(until),
                preparation.preparationId,
                preparation.version,
            ) == 1,
        )
    }

    /** 준비 행을 잠근 상태에서 자산·보호·만료 결과를 원자적으로 종결한다. */
    fun expire(row: StoredPreparation, now: Instant): AssetPreparation {
        val preparation = row.preparation
        val timestamp = Timestamp.from(now)
        if (preparation.version >= 9007199254740991L) versionExhausted()
        val assetVersion = jdbc.queryForObject("SELECT version FROM app.asset WHERE id=? FOR NO KEY UPDATE", Long::class.javaObjectType, preparation.assetId)
        if (checkNotNull(assetVersion) >= 9007199254740991L) versionExhausted()
        check(jdbc.update("UPDATE app.asset SET state='failed',version=version+1,updated_at=? WHERE id=? AND state='preparing'", timestamp, preparation.assetId) == 1)
        check(
            jdbc.update(
                """
                UPDATE app.asset_preparation
                SET state='failed',protection_state='expired',error_code='PREPARATION_EXPIRED',version=version+1,
                    updated_at=?,completed_at=?,next_attempt_at=NULL,lease_token=NULL,lease_until=NULL
                WHERE id=? AND version=? AND state IN ('awaiting_upload','verifying')
                """.trimIndent(),
                timestamp,
                timestamp,
                preparation.preparationId,
                preparation.version,
            ) == 1,
        )
        return preparation.copy(state = "failed", version = preparation.version + 1, errorCode = "PREPARATION_EXPIRED", retryAt = null, protection = "expired", assetAvailability = "unavailable")
    }

    /** 준비의 상태와 같은 읽기 시점에서 현재 자산 가용성을 계산한다. */
    private fun stored(row: ResultSet): StoredPreparation {
        val state = row.getString("state")
        val asset = row.getObject("asset_id", UUID::class.java)
        val purpose = row.getString("purpose")
        val available = state == "ready" && row.getString("asset_state") == "ready"
        val availability = when {
            available -> "available"
            state in setOf("awaiting_upload", "verifying") -> "pending"
            else -> "unavailable"
        }
        val snapshot = AssetPreparation(
            row.getObject("id", UUID::class.java), row.getObject("operation_id", UUID::class.java), row.getObject("confirmation_operation_id", UUID::class.java),
            asset, purpose, state, row.getLong("version"),
            availability,
            if (available) metadata(row, asset, purpose) else null,
            if (state == "ready" && !available) "ASSET_UNAVAILABLE" else row.getString("error_code"), row.getTimestamp("next_attempt_at")?.toInstant(), row.getString("protection_state"),
            row.getTimestamp("deadline_at").toInstant(), row.getTimestamp("protection_expires_at").toInstant(),
        )
        return StoredPreparation(snapshot, row.getBytes("request_fingerprint"), row.getString("staging_bucket"), row.getString("staging_key"), row.getBytes("confirmation_fingerprint"))
    }

    /** 준비 원본에서 접근 주체와 자산 FK를 함께 확인한다. */
    internal fun preparationContains(actor: UUID, preparation: UUID, asset: UUID): Boolean = jdbc.queryForObject(
        "SELECT EXISTS (SELECT 1 FROM app.asset_preparation WHERE id=? AND actor_id=? AND asset_id=?)",
        Boolean::class.javaObjectType,
        preparation,
        actor,
        asset,
    ) == true

    private val readTargetColumns = """
        SELECT state,version AS asset_version,purpose,origin,width,height,mime_type,byte_size,encode(sha256,'hex') AS sha256,
               description,credit,provider_metadata,storage_bucket,storage_key,id,uploader_id
        FROM app.asset
    """.trimIndent()

    /** 기존 단건 접근은 PK equality 조회로 현재 준비 상태를 확인한다. */
    internal fun readTarget(id: UUID): AssetReadRecord? = jdbc.query(
        "$readTargetColumns WHERE id=?",
        { row, _ -> readTargetRow(row) },
        id,
    ).singleOrNull()

    /** 승인 후보의 현재 사진 메타데이터를 한 번에 읽는다. */
    internal fun readTargets(ids: Set<UUID>): Map<UUID, AssetReadRecord> = if (ids.isEmpty()) {
        emptyMap()
    } else {
        jdbc.query(
            "$readTargetColumns WHERE id=ANY(?::uuid[])",
            { row, _ -> row.getObject("id", UUID::class.java) to readTargetRow(row) },
            ids.joinToString(",", "{", "}"),
        ).toMap()
    }

    /** 단건과 일괄 조회에서 검증된 원본만 동일하게 투영한다. */
    private fun readTargetRow(row: ResultSet): AssetReadRecord {
        val state = row.getString("state")
        if (state != "ready") return AssetReadRecord(state, null)
        val id = row.getObject("id", UUID::class.java)
        val source = row.getString("provider_metadata")?.let { mapper.readTree(it) }
        val details = metadata(row, id, row.getString("purpose"), source)
        val owner = row.getObject("uploader_id", UUID::class.java)
        val target = if (details.origin == "unsplash") {
            AssetReadTarget(details, null, source?.path("imageUrl")?.textValue() ?: invalidStoredAssetMetadata(), owner)
        } else {
            AssetReadTarget(details, PhotoObject(row.getString("storage_bucket"), row.getString("storage_key")), null, owner)
        }
        return AssetReadRecord(state, target)
    }

    /** 외부 출처의 식별 자료 중 공개 응답에 허용된 출처만 투영한다. */
    private fun metadata(row: ResultSet, asset: UUID, purpose: String, source: JsonNode? = row.getString("provider_metadata")?.let { mapper.readTree(it) }): PreparedAssetMetadata {
        val attribution = source?.let(::attribution)
        return PreparedAssetMetadata(
            asset, row.getLong("asset_version"), "ready", purpose, row.getString("origin"), row.getLong("width"), row.getLong("height"),
            row.getString("mime_type"), row.getObject("byte_size", Long::class.javaObjectType), row.getString("sha256"),
            row.getString("description"), row.getString("credit"), attribution,
        )
    }

    /** 저장된 출처의 값 타입과 공식 링크를 검사하고 검증된 원문을 반환한다. */
    private fun attribution(source: JsonNode): AssetAttribution {
        val photographer = source.attributionText("photographerName")
        val photographerUrl = source.attributionText("photographerUrl")
        val provider = source.attributionText("providerName")
        val providerUrl = source.attributionText("providerUrl")
        if (unsplashHttpsAddress(photographerUrl, UNSPLASH_ATTRIBUTION_HOSTS)?.rawPath.orEmpty().length <= 1 ||
            unsplashHttpsAddress(providerUrl, UNSPLASH_ATTRIBUTION_HOSTS) == null
        ) {
            invalidStoredAssetMetadata()
        }
        return AssetAttribution(photographer, photographerUrl, provider, providerUrl)
    }

    /** 숫자나 비어 있는 값을 출처 문자열로 보정하지 않는다. */
    private fun JsonNode.attributionText(field: String): String = path(field).textValue()?.takeIf { it.isNotBlank() } ?: invalidStoredAssetMetadata()

    /** 안전 정수 상한에 도달한 준비의 보호 상태를 그대로 보존한다. */
    private fun versionExhausted(): Nothing = throw ApiFailure(HttpStatus.CONFLICT, "VERSION_EXHAUSTED", "사진 상태를 변경할 수 없어요.")

    /** 참조할 본인 준비를 준비 ID 순으로 잠그고 다른 목적의 준비는 제외한다. */
    fun lock(actor: UUID, assets: Set<UUID>, purpose: String): List<PreparationProtection> {
        if (assets.isEmpty()) return emptyList()
        return jdbc.query(
            """
            SELECT id,protection_state,version,updated_at
            FROM app.asset_preparation
            WHERE actor_id=? AND purpose=? AND asset_id=ANY(?::uuid[])
            ORDER BY id FOR NO KEY UPDATE
            """.trimIndent(),
            { row, _ -> PreparationProtection(row.getObject(1, UUID::class.java), row.getString(2) == "active", row.getLong(3), row.getTimestamp(4).toInstant()) },
            actor,
            purpose,
            assets.joinToString(",", "{", "}"),
        )
    }

    /** 이미 잠근 활성 준비만 확정 참조의 보호로 이전한다. */
    fun transfer(protections: List<PreparationProtection>, at: Instant) {
        if (protections.isEmpty()) return
        val modified = jdbc.batchUpdate(
            "UPDATE app.asset_preparation SET protection_state='transferred',version=version+1,updated_at=? WHERE id=? AND version=? AND protection_state='active'",
            protections.map { arrayOf<Any>(Timestamp.from(at), it.id, it.version) },
        )
        check(modified.all { it == 1 })
    }
}
