package com.kostolany.server.notification.infrastructure

import com.fasterxml.jackson.databind.ObjectMapper
import com.kostolany.server.notification.application.DeviceChallengeRecord
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.security.MessageDigest
import java.sql.Timestamp
import java.time.Instant
import java.util.UUID

/** 한 전송 시도의 lease 세대와 검증에 필요한 원본 참조다. */
internal class DeviceChallengeClaim(val id: UUID, val challenge: UUID, val installation: UUID, val sourceVersion: Long, val generation: Long, val attempts: Int, val payloadHash: ByteArray, val payloadId: String?)

/** 설치 검증 전송에 사용하는 SYS02 행만 적재하고 확보한다. */
@Repository
internal class DeviceChallengeOutbox(private val jdbc: JdbcTemplate, private val mapper: ObjectMapper) {
    /** 보호 원본과 같은 거래에 비밀 없는 challenge 참조만 기록한다. */
    fun enqueue(challenge: DeviceChallengeRecord, version: Long) {
        val payload = payload(challenge.id)
        check(
            jdbc.update(
                """INSERT INTO app.outbox_event(id,producer,event_id,consumer,scope_id,source_id,source_version,occurred_at,payload,payload_hash,next_attempt_at,created_at)
                    VALUES(?,'notification',?,'device.challenge',?,?,?,?,?::jsonb,?,?,?)""",
                UUID.randomUUID(), challenge.id, challenge.installation, challenge.id, version, Timestamp.from(challenge.createdAt), payload.decodeToString(),
                hash(payload), Timestamp.from(challenge.createdAt), Timestamp.from(challenge.createdAt),
            ) == 1,
        )
    }

    /** 현재 claim이 취소된 경우 늦은 전송 결과가 상태를 바꾸지 못하게 한다. */
    fun suppress(challenge: UUID, now: Instant) {
        jdbc.update(
            """UPDATE app.outbox_event SET state='suppressed',payload=NULL,completed_at=?,next_attempt_at=NULL,lease_until=NULL
                WHERE producer='notification' AND source_id=? AND consumer='device.challenge' AND state IN ('pending','processing')""",
            Timestamp.from(now),
            challenge,
        )
    }

    /** 기한이 지난 작업을 전송하지 않고 종결해 재시도 예산을 넘지 않는다. */
    fun finishExhausted(now: Instant) {
        jdbc.update(
            """UPDATE app.outbox_event SET state='quarantined',payload=NULL,completed_at=?,next_attempt_at=NULL,lease_until=NULL,last_error_code='CHALLENGE_SEND_EXHAUSTED'
                WHERE id IN (SELECT id FROM app.outbox_event WHERE producer='notification' AND consumer='device.challenge'
                AND state IN ('pending','processing') AND attempts>=8 AND next_attempt_at<=? ORDER BY next_attempt_at,id FOR UPDATE SKIP LOCKED LIMIT 10)""",
            Timestamp.from(now),
            Timestamp.from(now),
        )
    }

    /** 후보의 원본 세대와 시도 예산을 확인하며 살아 있는 다른 lease는 인수하지 않는다. */
    fun claim(now: Instant): DeviceChallengeClaim? = jdbc.query(
        """WITH due AS (
            SELECT id FROM app.outbox_event
            WHERE producer='notification' AND consumer='device.challenge' AND state IN ('pending','processing')
            AND attempts<8 AND next_attempt_at<=? AND (lease_until IS NULL OR lease_until<=?)
            ORDER BY next_attempt_at,id FOR UPDATE SKIP LOCKED LIMIT 1
        )
        UPDATE app.outbox_event o SET state='processing',generation=generation+1,attempts=attempts+1,lease_until=?,next_attempt_at=?
        FROM due WHERE o.id=due.id
        RETURNING o.id,o.source_id,o.scope_id,o.source_version,o.generation,o.attempts,o.payload_hash,o.payload->>'challengeId'""",
        { r, _ ->
            DeviceChallengeClaim(r.getObject(1, UUID::class.java), r.getObject(2, UUID::class.java), r.getObject(3, UUID::class.java), r.getLong(4), r.getLong(5), r.getInt(6), r.getBytes(7), r.getString(8))
        },
        Timestamp.from(now),
        Timestamp.from(now),
        Timestamp.from(now.plusSeconds(15)),
        Timestamp.from(now.plusSeconds(15)),
    ).singleOrNull()

    /** 전송 직전에 확보한 작업의 세대와 실제 lease 유효성을 확인한다. */
    fun owns(claim: DeviceChallengeClaim, now: Instant): Boolean = jdbc.queryForObject(
        "SELECT EXISTS(SELECT 1 FROM app.outbox_event WHERE id=? AND state='processing' AND generation=? AND lease_until>?)",
        Boolean::class.javaObjectType,
        claim.id,
        claim.generation,
        Timestamp.from(now),
    ) == true

    /** 결과 행을 잠근 뒤 DB의 현재 시각으로 같은 lease가 유효할 때만 반영한다. */
    fun finish(claim: DeviceChallengeClaim, state: String, now: Instant, next: Instant?, failure: String?) {
        jdbc.update(
            """WITH owned AS MATERIALIZED (
                SELECT id,lease_until FROM app.outbox_event
                WHERE id=? AND state='processing' AND generation=? FOR NO KEY UPDATE
            )
            UPDATE app.outbox_event o SET state=?,next_attempt_at=?,lease_until=NULL,completed_at=?,last_error_code=?,
                payload=CASE WHEN ? THEN o.payload ELSE NULL END
                FROM owned WHERE o.id=owned.id AND owned.lease_until>clock_timestamp()""",
            claim.id,
            claim.generation,
            state,
            next?.let(Timestamp::from),
            if (next == null) Timestamp.from(now) else null,
            failure,
            next != null,
        )
    }

    /** 적재된 자료가 현재 원본 ID의 정규 payload인지 재검사한다. */
    fun matches(claim: DeviceChallengeClaim): Boolean = claim.payloadId == claim.challenge.toString() && MessageDigest.isEqual(claim.payloadHash, hash(payload(claim.challenge)))

    /** 업무 원본의 식별자 하나만 전송 작업에 전달한다. */
    private fun payload(id: UUID): ByteArray = mapper.writeValueAsBytes(mapOf("challengeId" to id))

    /** 보존된 참조값과 원래 적재 지문을 비교할 수 있게 한다. */
    private fun hash(value: ByteArray): ByteArray = MessageDigest.getInstance("SHA-256").digest(value)
}
