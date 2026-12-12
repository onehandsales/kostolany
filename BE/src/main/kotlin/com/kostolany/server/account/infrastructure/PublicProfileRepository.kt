package com.kostolany.server.account.infrastructure
import com.fasterxml.jackson.databind.ObjectMapper
import com.kostolany.server.account.application.PublicProfile
import com.kostolany.server.account.application.PublicWriterMention
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.sql.ResultSet
import java.util.UUID
/** account 소유 프로필의 제한된 공개 투영을 일괄 조회한다. */
@Repository
class PublicProfileRepository(private val jdbc: JdbcTemplate, private val mapper: ObjectMapper) {
    /** 인증 subject와 이메일을 선택하지 않고 검증된 ID 집합만 조회한다. */
    fun read(ids: Set<UUID>): List<PublicProfile> = if (ids.isEmpty()) emptyList() else select("user_id=ANY(?::uuid[])", ids)

    /** 검색에서는 같은 공개 필드만 사용하며 차단한 ID는 후보에서 제거한다. */
    fun searchable(blocked: Set<UUID>): List<PublicProfile> = select("NOT(user_id=ANY(?::uuid[]))", blocked)

    /** 공개 프로필에 대응하는 계정 가입 시각만 조합하며 인증 필드는 읽지 않는다. */
    fun mentionDirectory(): List<PublicWriterMention> = jdbc.query(
        """
        SELECT p.user_id,p.name,p.public_metadata->>'handle',p.photo_asset_id,p.version,u.created_at
          FROM app.profile p JOIN app.app_user u ON u.id=p.user_id
         ORDER BY u.created_at,p.user_id
        """.trimIndent(),
    ) { row, _ ->
        PublicWriterMention(row.getObject(1, UUID::class.java), row.getString(2), row.getString(3), row.getObject(4, UUID::class.java), row.getLong(5), row.getTimestamp(6).toInstant())
    }

    /** 검증된 내부 조건으로만 공개 투영을 읽는다. */
    private fun select(predicate: String, ids: Set<UUID>): List<PublicProfile> = jdbc.query(
        "SELECT user_id,name,bio,photo_asset_id,public_metadata,version,pronouns FROM app.profile WHERE $predicate",
        { r, _ -> row(r) },
        ids.joinToString(",", "{", "}"),
    )

    /** 공개 표시 배열과 기존 nullable 사진을 원본 그대로 변환한다. */
    private fun row(r: ResultSet): PublicProfile = PublicProfile(r.getObject(1, UUID::class.java), r.getString(2), r.getString(3), r.getObject(4, UUID::class.java), mapper.readTree(r.getString(5)), r.getLong(6), (r.getArray(7).array as Array<*>).map { it as String })
}
