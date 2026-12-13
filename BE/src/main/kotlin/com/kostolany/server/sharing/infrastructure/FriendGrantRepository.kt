package com.kostolany.server.sharing.infrastructure
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.sql.Timestamp
import java.time.Instant
import java.util.UUID
/** grant의 대상·키·digest만 보관하여 과거 URL이나 개인 자료를 반환하지 않는다. */
data class VerifiedFriendGrant(val storyId: UUID, val keyId: String, val digest: ByteArray)

/** 원래 명령의 링크 재확인에 필요한 고정 근거만 복구한다. */
internal data class IssuedFriendGrant(val id: UUID, val storyId: UUID, val fingerprint: ByteArray, val keyId: String, val digest: ByteArray, val origin: String, val issuedAt: Instant)

/** 토큰 원문 없이 공유 소유의 발급·검증 증거를 저장한다. */
@Repository
class FriendGrantRepository(private val jdbc: JdbcTemplate) {
    /** MAC을 확인한 식별자에 해당하는 최소 검증 근거만 조회한다. */
    fun find(id: UUID): VerifiedFriendGrant? = jdbc.query("SELECT story_id,key_id,token_digest FROM app.friend_link_grant WHERE id=?", { r, _ -> VerifiedFriendGrant(r.getObject(1, UUID::class.java), r.getString(2), r.getBytes(3)) }, id).singleOrNull()

    /** 행위자와 명령 유일 키로 그 계정의 고정 발급 근거만 읽는다. */
    internal fun find(actor: UUID, operation: UUID): IssuedFriendGrant? = jdbc.query(
        "SELECT id,story_id,request_fingerprint,key_id,token_digest,issued_origin,issued_at FROM app.friend_link_grant WHERE issuer_id=? AND operation_id=?",
        { r, _ -> IssuedFriendGrant(r.getObject(1, UUID::class.java), r.getObject(2, UUID::class.java), r.getBytes(3), r.getString(4), r.getBytes(5), r.getString(6), r.getTimestamp(7).toInstant()) },
        actor,
        operation,
    ).singleOrNull()

    /** 새 grant와 자격 근거를 호출자의 단일 발급 거래에 남긴다. */
    internal fun insert(actor: UUID, operation: UUID, grant: IssuedFriendGrant, friendVersion: Long?) {
        check(
            jdbc.update(
                """
            INSERT INTO app.friend_link_grant(id,issuer_id,story_id,operation_id,request_fingerprint,key_id,token_digest,issued_origin,qualification,entitlement_version,issued_at)
            VALUES(?,?,?,?,?,?,?,?,?,?,?)
                """.trimIndent(),
                grant.id, actor, grant.storyId, operation, grant.fingerprint, grant.keyId, grant.digest, grant.origin,
                if (friendVersion == null) "author" else "friend", friendVersion, Timestamp.from(grant.issuedAt),
            ) == 1,
        )
    }

    /** 잠금 획득 이후 같은 밀리초 시각을 자격 검사와 발급에 사용한다. */
    internal fun now(): Instant = checkNotNull(jdbc.queryForObject("SELECT date_trunc('milliseconds', clock_timestamp())", Timestamp::class.java)).toInstant()
}
