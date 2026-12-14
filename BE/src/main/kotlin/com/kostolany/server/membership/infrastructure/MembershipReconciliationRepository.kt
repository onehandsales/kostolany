package com.kostolany.server.membership.infrastructure

import com.kostolany.server.membership.application.MembershipStoreProperties
import com.kostolany.server.membership.application.ReconciliationItem
import com.kostolany.server.membership.application.StoreScope
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.time.Instant
import java.util.UUID

/** 본인 명령의 페이지 버전과 다음 폴링에 필요한 영속 상태를 읽는다. */
internal class ReconciliationRow(val fingerprint: ByteArray, val version: Long, val state: String, val complete: Boolean, val pending: Boolean)

/** 검증된 구독만 현재 배포 범위와 저장된 공급자 키에 연결한다. */
internal class KnownStoreSubscription(val id: UUID, val scope: StoreScope, val digest: ByteArray, val encrypted: ByteArray?)

/** 작업자가 보유할 항목과 부모 명령을 같은 소유자에 결속한다. */
internal data class ReconciliationJobKey(val actor: UUID, val parent: UUID, val item: UUID)

/** 항목에 저장된 원문과 기존 구독 키는 외부 상태 조회에만 사용한다. */
internal class ReconciliationJob(
    val key: ReconciliationJobKey,
    val platform: String,
    val cipher: ByteArray?,
    val subscription: KnownStoreSubscription?,
    val state: String,
    val error: String?,
    val attempts: Int,
    val createdAt: Instant,
    val due: Instant?,
    val token: UUID?,
)

/** 부모·항목과 같은 계정의 구독 연결을 기존 복원 스키마 안에서만 관리한다. */
@Repository
internal class MembershipReconciliationRepository(private val jdbc: JdbcTemplate, private val settings: MembershipStoreProperties) {
    /** 본인 명령의 존재와 버전만 확인하며 잠금은 명령 쓰기에만 사용한다. */
    fun find(actor: UUID, id: UUID, lock: Boolean = false): ReconciliationRow? = jdbc.query(
        """
        SELECT r.request_fingerprint,r.version,r.state,r.completed_at IS NOT NULL AS complete,
            EXISTS (SELECT 1 FROM app.membership_reconciliation_item i
                    WHERE i.reconciliation_id=r.id AND i.user_id=r.user_id AND i.state='pending') AS pending
        FROM app.membership_reconciliation r WHERE r.id=? AND r.user_id=?
        """.trimIndent() + if (lock) " FOR NO KEY UPDATE OF r" else "",
        { r, _ -> ReconciliationRow(r.getBytes("request_fingerprint"), r.getLong("version"), r.getString("state"), r.getBoolean("complete"), r.getBoolean("pending")) },
        id,
        actor,
    ).singleOrNull()

    /** 가입 DB의 UUID 비교 순서로 필요한 항목 한 페이지만 읽는다. */
    fun page(actor: UUID, id: UUID, after: UUID?, limit: Int): List<ReconciliationItem> = jdbc.query(
        """
        SELECT id,state,subscription_id,result_transaction_id,last_error_code
        FROM app.membership_reconciliation_item WHERE reconciliation_id=? AND user_id=?
          AND id>?::uuid ORDER BY id LIMIT ?
        """.trimIndent(),
        { r, _ -> ReconciliationItem(r.uuid("id")!!, r.getString("state"), r.uuid("subscription_id"), r.uuid("result_transaction_id"), r.getString("last_error_code")) },
        id,
        actor,
        after ?: UUID(0, 0),
        limit,
    )

    /** 다른 앱이나 환경을 섞지 않고 본인의 양 스토어 구독을 UUID 순으로 잠근다. */
    fun known(actor: UUID): List<KnownStoreSubscription> = jdbc.query(
        """
        SELECT id,provider,environment,app_identifier,provider_key_digest,
           CASE WHEN query_unavailable_at IS NULL THEN provider_key_ciphertext END AS encrypted
        FROM app.subscription WHERE user_id=? AND environment=?
          AND ((provider='apple' AND app_identifier=?) OR (provider='google' AND app_identifier=?))
        ORDER BY id FOR NO KEY UPDATE
        """.trimIndent(),
        { r, _ -> KnownStoreSubscription(r.uuid("id")!!, r.scope(), r.getBytes("provider_key_digest"), r.getBytes("encrypted")) },
        actor,
        settings.checked().environment,
        settings.appleAppIdentifier,
        settings.googleAppIdentifier,
    )

    /** 전역 ID가 이미 쓰였으면 원래 계정이나 지문을 응답에 노출하지 않는다. */
    fun insert(actor: UUID, id: UUID, platform: String, fingerprint: ByteArray, now: Instant): Boolean = jdbc.update(
        """
        INSERT INTO app.membership_reconciliation(id,user_id,platform,request_fingerprint,created_at,updated_at)
        VALUES (?,?,?,?,?,?) ON CONFLICT (id) DO NOTHING
        """.trimIndent(),
        id,
        actor,
        platform,
        fingerprint,
        now.sql(),
        now.sql(),
    ) == 1

    /** 증거 배열과 기존 구독을 정규화한 고정 집합을 한 번에 저장한다. */
    fun insertItems(actor: UUID, parent: UUID, rows: List<NewReconciliationItem>, now: Instant) {
        if (rows.isEmpty()) return
        jdbc.batchUpdate(
            """
            INSERT INTO app.membership_reconciliation_item(id,reconciliation_id,user_id,identity_digest,proof_ciphertext,subscription_id,
               state,last_error_code,completed_at,next_attempt_at,created_at,updated_at)
            VALUES(?,?,?,?,?,?,?,?,?,?,?,?)
            """.trimIndent(),
            rows.map { row ->
                arrayOf<Any?>(
                    row.id, parent, actor, row.digest, row.cipher, row.subscription, if (row.error == null) "pending" else "rejected",
                    row.error, now.sql().takeIf { row.error != null }, now.sql().takeIf { row.error == null }, now.sql(), now.sql(),
                )
            },
        )
    }

    /** 항목 집합에서 부모 상태를 도출하고 노출 결과가 바뀌었을 때만 페이지 버전을 증가시킨다. */
    fun summarize(actor: UUID, id: UUID, version: Long, now: Instant) {
        check(
            jdbc.update(
                """
                WITH tally AS (
                  SELECT count(*) FILTER (WHERE state IN ('pending','unknown')) AS open,
                         count(*) FILTER (WHERE state IN ('applied','noEntitlement')) AS good,
                         count(*) FILTER (WHERE state IN ('accountMismatch','rejected')) AS bad
                  FROM app.membership_reconciliation_item WHERE reconciliation_id=? AND user_id=?
                )
                UPDATE app.membership_reconciliation r SET version=?,updated_at=?,
                    completed_at=CASE WHEN tally.open=0 THEN coalesce(r.completed_at,?) ELSE NULL END,
                    state=CASE
                        WHEN tally.open=0 AND tally.bad=0 THEN 'complete'
                        WHEN tally.open=0 AND tally.good=0 THEN 'failed'
                        WHEN tally.good+tally.bad=0 THEN 'processing'
                        ELSE 'partial' END
                FROM tally WHERE r.id=? AND r.user_id=?
                """.trimIndent(),
                id,
                actor,
                version,
                now.sql(),
                now.sql(),
                id,
                actor,
            ) == 1,
        )
    }

    /** 전용 인덱스에서 분배 가능한 항목만 골라 계정 하나의 유효 임대를 존중한다. */
    fun due(): List<ReconciliationJobKey> = jdbc.query(
        """
        SELECT i.user_id,i.reconciliation_id,i.id
        FROM app.membership_reconciliation_item i JOIN app.membership_account a ON a.user_id=i.user_id
        WHERE i.state IN ('pending','unknown') AND i.next_attempt_at<=CURRENT_TIMESTAMP
          AND (a.lease_until IS NULL OR a.lease_until<=CURRENT_TIMESTAMP)
        ORDER BY i.next_attempt_at,i.id LIMIT 24
        """.trimIndent(),
        { r, _ -> ReconciliationJobKey(r.uuid("user_id")!!, r.uuid("reconciliation_id")!!, r.uuid("id")!!) },
    )

    /** 현재 상태를 확인하되 연결된 구독의 키는 해당 계정에서만 읽는다. */
    fun job(key: ReconciliationJobKey, lock: Boolean): ReconciliationJob? = jdbc.query(
        """
        SELECT i.*,r.platform,s.id AS known_id,s.provider,s.environment,s.app_identifier,s.provider_key_digest,
            CASE WHEN s.query_unavailable_at IS NULL THEN s.provider_key_ciphertext END AS encrypted
        FROM app.membership_reconciliation_item i
        JOIN app.membership_reconciliation r ON r.id=i.reconciliation_id AND r.user_id=i.user_id
        LEFT JOIN app.subscription s ON s.id=i.subscription_id AND s.user_id=i.user_id
        WHERE i.id=? AND i.reconciliation_id=? AND i.user_id=?
        """.trimIndent() + if (lock) " FOR NO KEY UPDATE OF i" else "",
        { r, _ ->
            val known = r.uuid("known_id")?.let { KnownStoreSubscription(it, r.scope(), r.getBytes("provider_key_digest"), r.getBytes("encrypted")) }
            ReconciliationJob(
                key, r.getString("platform"), r.getBytes("proof_ciphertext"), known, r.getString("state"), r.getString("last_error_code"),
                r.getInt("attempts"), checkNotNull(r.instant("created_at")), r.instant("next_attempt_at"), r.uuid("lease_token"),
            )
        },
        key.item,
        key.parent,
        key.actor,
    ).singleOrNull()

    /** 임대 중에는 복구 시각을 임대 만료까지 미루고 원래 암호문을 보존한다. */
    fun claim(key: ReconciliationJobKey, lease: VerificationLease, now: Instant) {
        check(
            jdbc.update(
                """
            UPDATE app.membership_reconciliation_item SET lease_token=?,lease_until=?,next_attempt_at=?,
                attempts=least(attempts::bigint+1,2147483647),updated_at=? WHERE id=? AND user_id=?
                """.trimIndent(),
                lease.token,
                lease.until.sql(),
                lease.until.sql(),
                now.sql(),
                key.item,
                key.actor,
            ) == 1,
        )
    }

    /** 요청 세대가 바뀐 경우 적용 없이 원래 항목을 다시 확인할 수 있게 한다. */
    fun abandon(key: ReconciliationJobKey, now: Instant) {
        check(
            jdbc.update(
                "UPDATE app.membership_reconciliation_item SET lease_token=NULL,lease_until=NULL,next_attempt_at=?,updated_at=? WHERE id=? AND user_id=?",
                now.sql(),
                now.sql(),
                key.item,
                key.actor,
            ) == 1,
        )
    }

    /** 버전을 더 발급할 수 없는 항목은 공개 결과와 입력을 보존하고 자동 선택만 멈춘다. */
    fun parkVersionExhausted(key: ReconciliationJobKey, now: Instant) {
        check(
            jdbc.update(
                "UPDATE app.membership_reconciliation_item SET lease_token=NULL,lease_until=NULL,next_attempt_at=NULL,updated_at=? WHERE id=? AND user_id=?",
                now.sql(),
                key.item,
                key.actor,
            ) == 1,
        )
    }

    /** 현재 항목 결과와 다음 시도 및 완료 증거의 정리를 한 변경으로 확정한다. */
    fun finish(job: ReconciliationJob, state: String, subscription: UUID?, transaction: UUID?, error: String?, due: Instant?, now: Instant, attempts: Int? = null) {
        val terminal = state != "pending" && state != "unknown"
        check(
            jdbc.update(
                """
            UPDATE app.membership_reconciliation_item SET state=?,subscription_id=?,result_transaction_id=?,
                last_error_code=?,completed_at=?,next_attempt_at=?,lease_token=NULL,lease_until=NULL,updated_at=?,attempts=coalesce(?,attempts),
                proof_ciphertext=CASE WHEN ? THEN NULL ELSE proof_ciphertext END
            WHERE id=? AND user_id=?
                """.trimIndent(),
                state, subscription, transaction, error, now.sql().takeIf { terminal }, due?.sql(), now.sql(), attempts, terminal, job.key.item, job.key.actor,
            ) == 1,
        )
    }
}

/** 새 항목의 암호문과 결과는 명령 접수 거래에서만 저장된다. */
internal class NewReconciliationItem(val id: UUID, val digest: ByteArray, val cipher: ByteArray?, val subscription: UUID?, val error: String?)
