package com.kostolany.server.sharing.infrastructure
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.util.UUID
/** grant의 대상·키·digest만 보관하여 과거 URL이나 개인 자료를 반환하지 않는다. */
data class VerifiedFriendGrant(val storyId: UUID, val keyId: String, val digest: ByteArray)

/** 공유 소유 원본을 읽으며 grant 생성이나 임의 만료 처리를 하지 않는다. */
@Repository
class FriendGrantRepository(private val jdbc: JdbcTemplate) {
    /** MAC을 확인한 식별자에 해당하는 최소 검증 근거만 조회한다. */
    fun find(id: UUID): VerifiedFriendGrant? = jdbc.query("SELECT story_id,key_id,token_digest FROM app.friend_link_grant WHERE id=?", { r, _ -> VerifiedFriendGrant(r.getObject(1, UUID::class.java), r.getString(2), r.getBytes(3)) }, id).singleOrNull()
}
