package com.kostolany.server.notification.infrastructure

import com.kostolany.server.notification.application.DeviceChallengeRecord
import com.kostolany.server.notification.application.DeviceInstallation
import com.kostolany.server.notification.application.DeviceStateChanged
import org.springframework.dao.DuplicateKeyException
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.sql.ResultSet
import java.sql.Timestamp
import java.time.Instant
import java.util.UUID

/** 설치와 challenge 원본의 잠금·조회·원자적 상태 전이를 담당한다. */
@Repository
internal class DeviceRegistrationRepository(private val jdbc: JdbcTemplate) {
    private val installations = "SELECT installation_id,proof_digest,proof_key_version,generation,user_id,auth_session_id,platform,environment,token_digest,token_ciphertext,token_key_version,permission,state,version,last_observed_at,updated_at FROM app.device_registration"
    private val challenges = "SELECT id,installation_id,user_id,auth_session_id,generation,token_digest,token_ciphertext,nonce_digest,nonce_ciphertext,expires_at,state,created_at FROM app.device_binding_challenge"

    /** 설치 PK로 현재 proof와 결속을 읽는다. */
    fun find(id: UUID): DeviceInstallation? = jdbc.query("$installations WHERE installation_id=?", { row, _ -> installation(row) }, id).singleOrNull()

    /** 토큰 소유 이전 시 관련 설치를 PostgreSQL UUID 순서로 먼저 잠근다. */
    fun lock(id: UUID, previous: UUID? = null): Map<UUID, DeviceInstallation> {
        if (previous == null || previous == id) {
            return jdbc.query("$installations WHERE installation_id=? FOR NO KEY UPDATE", { row, _ -> installation(row) }, id).associateBy(DeviceInstallation::id)
        }
        return jdbc.query("$installations WHERE installation_id IN (?,?) ORDER BY installation_id FOR NO KEY UPDATE", { row, _ -> installation(row) }, id, previous).associateBy(DeviceInstallation::id)
    }

    /** 기존 활성 연결의 ID를 조회하고 실제 교체는 잠근 원본에서 다시 확인한다. */
    fun tokenOwner(environment: String, digest: ByteArray): UUID? = jdbc.query(
        "SELECT installation_id FROM app.device_registration WHERE provider='expo' AND environment=? AND token_digest=?",
        { row, _ -> row.uuid(1) },
        environment,
        digest,
    ).singleOrNull()

    /** 같은 ID의 동시 최초 저장은 데이터베이스 유일 키가 판정한다. */
    fun insert(row: DeviceInstallation) {
        val count = jdbc.update(
            """INSERT INTO app.device_registration(installation_id,proof_digest,proof_key_version,generation,user_id,auth_session_id,platform,environment,permission,state,version,last_observed_at,updated_at)
                VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?) ON CONFLICT(installation_id) DO NOTHING""",
            row.id, row.proofDigest, row.proofKeyVersion, row.generation, row.user, row.session, row.platform, row.environment, row.permission,
            row.state, row.version, Timestamp.from(row.observedAt), Timestamp.from(row.updatedAt),
        )
        if (count != 1) throw DeviceStateChanged()
    }

    /** 잠근 설치의 버전이 같을 때 전이하고 활성 토큰 유일 키 경합은 새 거래에서 다시 확인한다. */
    fun save(before: DeviceInstallation, next: DeviceInstallation) {
        val count = try {
            jdbc.update(
                """UPDATE app.device_registration SET proof_digest=?,proof_key_version=?,generation=?,user_id=?,auth_session_id=?,platform=?,environment=?,
                    token_digest=?,token_ciphertext=?,token_key_version=?,permission=?,state=?,version=?,last_observed_at=?,updated_at=? WHERE installation_id=? AND version=?""",
                next.proofDigest, next.proofKeyVersion, next.generation, next.user, next.session, next.platform, next.environment,
                next.tokenDigest, next.tokenCiphertext, next.tokenKeyVersion, next.permission, next.state, next.version,
                Timestamp.from(next.observedAt), Timestamp.from(next.updatedAt), before.id, before.version,
            )
        } catch (_: DuplicateKeyException) {
            // 이 갱신은 PK를 변경하지 않으므로 활성 토큰의 유일 키만 경합할 수 있다.
            throw DeviceStateChanged()
        }
        check(count == 1)
    }

    /** challenge의 고정 문맥을 읽고 상태 변경에서는 설치 뒤에 잠근다. */
    fun challenge(id: UUID, lock: Boolean = false): DeviceChallengeRecord? = jdbc.query("$challenges WHERE id=?" + if (lock) " FOR NO KEY UPDATE" else "", { row, _ -> challenge(row) }, id).singleOrNull()

    /** 현재 설치의 유효한 challenge 공개 필드만 반환한다. */
    fun visibleChallenge(installation: UUID, generation: Long, actor: UUID, session: UUID, now: Instant): Pair<UUID, Instant>? = jdbc.query(
        """SELECT id,expires_at FROM app.device_binding_challenge
            WHERE installation_id=? AND generation=? AND user_id=? AND auth_session_id=? AND state='pending' AND expires_at>?""",
        { row, _ -> row.uuid(1) to row.getTimestamp(2).toInstant() },
        installation,
        generation,
        actor,
        session,
        Timestamp.from(now),
    ).singleOrNull()

    /** 새 설치 세대의 비밀은 challenge에만 암호문으로 기록한다. */
    fun insertChallenge(challenge: DeviceChallengeRecord) {
        check(
            jdbc.update(
                """INSERT INTO app.device_binding_challenge(id,installation_id,user_id,auth_session_id,generation,token_digest,token_ciphertext,nonce_digest,nonce_ciphertext,expires_at,created_at)
                    VALUES(?,?,?,?,?,?,?,?,?,?,?)""",
                challenge.id, challenge.installation, challenge.user, challenge.session, challenge.generation, challenge.tokenDigest, challenge.tokenCiphertext,
                challenge.nonceDigest, challenge.nonceCiphertext, Timestamp.from(challenge.expiresAt), Timestamp.from(challenge.createdAt),
            ) == 1,
        )
    }

    /** 종료된 challenge의 검증표식은 남기고 토큰 및 nonce 암호문을 지운다. */
    fun finishChallenge(id: UUID, state: String): Boolean = jdbc.update(
        "UPDATE app.device_binding_challenge SET state=?,token_ciphertext=NULL,nonce_ciphertext=NULL WHERE id=? AND state='pending'",
        state,
        id,
    ) == 1

    /** 새 등록이나 해제보다 앞선 소유 확인을 종료하고 해당 전송의 참조를 반환한다. */
    fun supersede(installation: UUID): UUID? = jdbc.query(
        "UPDATE app.device_binding_challenge SET state='superseded',token_ciphertext=NULL,nonce_ciphertext=NULL WHERE installation_id=? AND state='pending' RETURNING id",
        { row, _ -> row.uuid(1) },
        installation,
    ).singleOrNull()

    /** 기한에 도달한 확인 후보를 하나만 선택하며 상태는 설치 잠금 뒤 다시 확인한다. */
    fun expiring(now: Instant): UUID? = jdbc.query(
        "SELECT id FROM app.device_binding_challenge WHERE state='pending' AND expires_at<=? ORDER BY expires_at LIMIT 1",
        { row, _ -> row.uuid(1) },
        Timestamp.from(now),
    ).singleOrNull()

    /** 설치 DB 행을 공개 응답과 구별되는 내부 원본으로 복원한다. */
    private fun installation(row: ResultSet): DeviceInstallation = DeviceInstallation(
        row.getObject("installation_id", UUID::class.java), row.getBytes("proof_digest"), row.getInt("proof_key_version"), row.getLong("generation"),
        row.getObject("user_id", UUID::class.java), row.getObject("auth_session_id", UUID::class.java), row.getString("platform"), row.getString("environment"),
        row.getBytes("token_digest"), row.getBytes("token_ciphertext"), row.getObject("token_key_version", Int::class.javaObjectType),
        row.getString("permission"), row.getString("state"), row.getLong("version"), row.getTimestamp("last_observed_at").toInstant(), row.getTimestamp("updated_at").toInstant(),
    )

    /** challenge 행에서 해당 설치와 세션에 결속한 원본만 복원한다. */
    private fun challenge(row: ResultSet): DeviceChallengeRecord = DeviceChallengeRecord(
        row.getObject("id", UUID::class.java), row.getObject("installation_id", UUID::class.java), row.getObject("user_id", UUID::class.java),
        row.getObject("auth_session_id", UUID::class.java), row.getLong("generation"), row.getBytes("token_digest"), row.getBytes("token_ciphertext"),
        row.getBytes("nonce_digest"), row.getBytes("nonce_ciphertext"), row.getTimestamp("expires_at").toInstant(), row.getString("state"), row.getTimestamp("created_at").toInstant(),
    )

    /** 필수 UUID 열을 형식 보정 없이 PostgreSQL 값으로 직접 읽는다. */
    private fun ResultSet.uuid(index: Int): UUID = getObject(index, UUID::class.java)
}
