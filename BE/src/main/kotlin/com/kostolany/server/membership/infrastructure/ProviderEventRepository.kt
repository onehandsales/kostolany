package com.kostolany.server.membership.infrastructure

import com.kostolany.server.membership.application.PreparedProviderEvent
import com.kostolany.server.membership.application.ProviderSignal
import com.kostolany.server.membership.application.StoreScope
import org.slf4j.LoggerFactory
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.security.MessageDigest
import java.time.Instant
import java.util.UUID

/** 외부 전달 ID의 원래 지문을 비교하기 위한 최소 수신 증거다. */
internal class InboxReceipt(val id: UUID, val digest: ByteArray)

/** 영속 통지의 원문과 임대는 공급자 작업에만 사용한다. */
internal class InboxEvent(
    val id: UUID,
    val provider: String,
    val app: String,
    val environment: String?,
    val actor: UUID?,
    val generation: Long?,
    val state: String,
    val ciphertext: ByteArray?,
    val token: UUID?,
    val until: Instant?,
    val due: Instant?,
    val attempts: Int,
    val createdAt: Instant,
)

/** 공급자 전달 중복과 결과 상태를 기존 수신함에서 관리한다. */
@Repository
internal class ProviderEventRepository(private val jdbc: JdbcTemplate) {
    private val logger = LoggerFactory.getLogger(javaClass)

    /** 전달 범위의 원래 지문만 반환하고 다른 공급자나 앱과 혼합하지 않는다. */
    fun receipt(signal: ProviderSignal): InboxReceipt? = jdbc.query(
        "SELECT id,payload_digest FROM app.provider_event WHERE provider=? AND app_identifier=? AND provider_event_id=?",
        { r, _ -> InboxReceipt(checkNotNull(r.uuid("id")), r.getBytes("payload_digest")) },
        signal.provider,
        signal.app,
        signal.deliveryId,
    ).singleOrNull()

    /** 충돌한 전문은 저장하지 않고 원래 수신 상태에 조사 표시를 남긴다. */
    fun compare(prior: InboxReceipt, digest: ByteArray) {
        if (MessageDigest.isEqual(prior.digest, digest)) return
        if (jdbc.update("UPDATE app.provider_event SET last_error_code='EVENT_ID_COLLISION' WHERE id=? AND last_error_code IS DISTINCT FROM 'EVENT_ID_COLLISION'", prior.id) == 1) {
            logger.warn("Provider event id={} code=EVENT_ID_COLLISION", prior.id)
        }
    }

    /** 검증된 신호만 영속 수신하며 이미 기록한 지문과 소유자는 변경하지 않는다. */
    fun insert(input: PreparedProviderEvent, actor: UUID?, generation: Long?, now: Instant): Boolean {
        val signal = input.signal
        val state = when {
            signal.ignored -> "ignored"
            signal.key == null -> "quarantined"
            else -> "received"
        }
        return (
            jdbc.update(
                """
            INSERT INTO app.provider_event(id,provider,environment,app_identifier,provider_event_id,payload_digest,payload_ciphertext,
              event_type,occurred_at,received_at,user_id,requested_generation,state,completed_at,next_attempt_at,last_error_code,created_at,updated_at)
            VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?) ON CONFLICT(provider,app_identifier,provider_event_id) DO NOTHING
                """.trimIndent(),
                input.id, signal.provider, signal.environment, signal.app, signal.deliveryId, input.digest, input.ciphertext,
                signal.type, signal.occurredAt.sql(), now.sql(), actor, generation, state, now.sql().takeIf { state == "ignored" },
                now.sql().takeIf { state == "received" }, "EVENT_TYPE_UNSUPPORTED".takeIf { state == "quarantined" }, now.sql(), now.sql(),
            ) == 1
            ).also {
            if (it && state == "quarantined") logger.warn("Provider event id={} code=EVENT_TYPE_UNSUPPORTED", input.id)
        }
    }

    /** 다른 계정의 유효 임대를 후보에서 제외하고 기존 due 인덱스의 키 순서로 제한한다. */
    fun due(): List<UUID> = jdbc.query(
        """
        SELECT e.id FROM app.provider_event e LEFT JOIN app.membership_account a ON a.user_id=e.user_id
        WHERE e.state='received' AND e.next_attempt_at<=CURRENT_TIMESTAMP
          AND (a.lease_until IS NULL OR a.lease_until<=CURRENT_TIMESTAMP)
        ORDER BY e.next_attempt_at,e.id LIMIT 24
        """.trimIndent(),
        { row, _ -> checkNotNull(row.uuid("id")) },
    )

    /** AppUser 선행 잠금을 위한 계정만 읽고 암호문은 가져오지 않는다. */
    fun actor(id: UUID): UUID? = jdbc.query(
        "SELECT user_id FROM app.provider_event WHERE id=?",
        { row, _ -> row.uuid("user_id") },
        id,
    ).singleOrNull()

    /** 사건 행을 잠그며 공급자 호출에 실제 필요한 경우에만 암호문을 읽는다. */
    fun lock(id: UUID, readCiphertext: Boolean = false): InboxEvent? = jdbc.query(
        """
        SELECT id,provider,app_identifier,environment,user_id,requested_generation,state,
          ${if (readCiphertext) "payload_ciphertext" else "NULL::bytea AS payload_ciphertext"},
          lease_token,lease_until,next_attempt_at,attempts,created_at FROM app.provider_event WHERE id=? FOR NO KEY UPDATE
        """.trimIndent(),
        { r, _ ->
            InboxEvent(
                id, r.getString("provider"), r.getString("app_identifier"), r.getString("environment"), r.uuid("user_id"),
                r.getObject("requested_generation", Long::class.javaObjectType), r.getString("state"), r.getBytes("payload_ciphertext"),
                r.uuid("lease_token"), r.instant("lease_until"), r.instant("next_attempt_at"), r.getInt("attempts"), checkNotNull(r.instant("created_at")),
            )
        },
        id,
    ).singleOrNull()

    /** 최초 수신 세대를 보존하고 별도 작업 임대와 다음 실행 시각을 기록한다. */
    fun claim(id: UUID, token: UUID, until: Instant, now: Instant) {
        check(
            jdbc.update(
                """
            UPDATE app.provider_event SET lease_token=?,lease_until=?,next_attempt_at=?,
              attempts=least(attempts::bigint+1,2147483647),updated_at=? WHERE id=?
                """.trimIndent(),
                token,
                until.sql(),
                until.sql(),
                now.sql(),
                id,
            ) == 1,
        )
    }

    /** 소유자를 알아낸 통지는 현재 원본을 다시 읽는 계정 작업으로 연결한다. */
    fun bind(id: UUID, scope: StoreScope, actor: UUID, generation: Long, now: Instant) {
        check(
            jdbc.update(
                """
            UPDATE app.provider_event SET user_id=?,requested_generation=?,environment=?,next_attempt_at=?,lease_token=NULL,lease_until=NULL,updated_at=?
            WHERE id=?
                """.trimIndent(),
                actor,
                generation,
                scope.environment,
                now.sql(),
                now.sql(),
                id,
            ) == 1,
        )
    }

    /** 현재 처리 결과만 확정하고 성공·무관 사건의 전문을 같은 커밋에서 정리한다. */
    fun finish(event: InboxEvent, state: String, environment: String?, subscription: UUID?, error: String?, next: Instant?, now: Instant) {
        val completed = state in setOf("applied", "ignored")
        check(
            jdbc.update(
                """
            UPDATE app.provider_event SET state=?,environment=coalesce(?,environment),subscription_id=?,
              payload_ciphertext=CASE WHEN ? THEN NULL ELSE payload_ciphertext END,completed_at=?,next_attempt_at=?,lease_token=NULL,lease_until=NULL,
              last_error_code=CASE WHEN last_error_code='EVENT_ID_COLLISION' THEN last_error_code ELSE ? END,updated_at=?
            WHERE id=?
                """.trimIndent(),
                state, environment, subscription, completed, now.sql().takeIf { completed }, next?.sql(), error, now.sql(), event.id,
            ) == 1,
        )
    }

    /** 현재 카탈로그가 배정한 무작위 결속 값으로만 앱 계정을 고른다. */
    fun owner(provider: String, buyer: String): UUID? {
        return if (provider == "apple") {
            val token = runCatching { UUID.fromString(buyer) }.getOrNull() ?: return null
            jdbc.query("SELECT user_id FROM app.membership_account WHERE apple_account_token=?", { r, _ -> r.uuid("user_id") }, token).singleOrNull()
        } else {
            jdbc.query("SELECT user_id FROM app.membership_account WHERE google_account_id=?", { r, _ -> r.uuid("user_id") }, buyer).singleOrNull()
        }
    }
}
