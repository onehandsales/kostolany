package com.kostolany.server.account.infrastructure
import com.fasterxml.jackson.databind.ObjectMapper
import com.kostolany.server.account.application.PublicProfile
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.util.UUID
/** account 소유 프로필의 제한된 공개 투영을 일괄 조회한다. */
@Repository
class PublicProfileRepository(private val jdbc: JdbcTemplate, private val mapper: ObjectMapper) {
    /** 인증 subject와 이메일을 선택하지 않고 검증된 ID 집합만 조회한다. */
    fun read(ids: Set<UUID>): List<PublicProfile> = if (ids.isEmpty()) emptyList() else jdbc.query("SELECT user_id,name,bio,photo_asset_id,public_metadata,version,pronouns FROM app.profile WHERE user_id=ANY(?::uuid[])", { r, _ -> PublicProfile(r.getObject(1, UUID::class.java), r.getString(2), r.getString(3), r.getObject(4, UUID::class.java), mapper.readTree(r.getString(5)), r.getLong(6), (r.getArray(7).array as Array<*>).map { it as String }) }, ids.joinToString(",", "{", "}"))
}
