package com.kostolany.server.catalog.infrastructure

import com.kostolany.server.catalog.application.PublishingPublication
import com.kostolany.server.catalog.application.PublishingTopic
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.util.UUID

/** 발행 사전의 원본 행과 버전 계산에 필요한 컬럼만 읽는다. */
@Repository
class PublishingCatalogRepository(private val jdbc: JdbcTemplate) {
    /** 요청 모드의 고정 정렬을 사용하고 사전 전체를 한 번에 조회한다. */
    fun topics(defaultOrder: Boolean): List<PublishingTopic> {
        val order = if (defaultOrder) "publishing_default_rank NULLS LAST,name COLLATE pg_catalog.\"en-x-icu\",id" else "catalog_position,id"
        return jdbc.query(
            "SELECT id,name,publishing_search_key,catalog_position,publishing_default_rank,reference_labels->>'followers',active,version FROM app.topic ORDER BY $order",
        ) { row, _ ->
            PublishingTopic(row.getObject(1, UUID::class.java), row.getString(2), row.getString(3), row.getInt(4), row.getObject(5) as Int?, row.getString(6), row.getBoolean(7), row.getLong(8))
        }
    }

    /** 본인 자격을 출발점으로 대상의 현재 상태와 표시를 영어 ICU 순서로 읽는다. */
    fun publications(actor: UUID): List<PublishingPublication> = jdbc.query(
        """
        SELECT p.id,p.name,p.avatar_bundle_key,p.active,p.version,a.active AS access_active,a.version AS access_version
        FROM app.publication_write_access a JOIN app.publication p ON p.id=a.publication_id
        WHERE a.user_id=? ORDER BY p.name COLLATE pg_catalog."en-x-icu",p.id
        """.trimIndent(),
        { row, _ -> PublishingPublication(row.getObject(1, UUID::class.java), row.getString(2), row.getString(3), row.getBoolean(4), row.getLong(5), row.getBoolean(6), row.getLong(7)) },
        actor,
    )

    /** 배포 시 ICU 버전이 달라지면 과거 페이지가 같은 사전으로 간주되지 않도록 한다. */
    fun sortVersion(): String = checkNotNull(
        jdbc.queryForObject("SELECT pg_collation_actual_version(oid) FROM pg_collation WHERE collname='en-x-icu' AND collnamespace='pg_catalog'::regnamespace", String::class.java),
    )
}
