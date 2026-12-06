package com.kostolany.server.library.infrastructure

import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.sql.Timestamp
import java.time.Instant
import java.util.UUID

/** 목록 모듈 소유의 Reading list 자연 키를 사용하고 다른 목록 행은 변경하지 않는다. */
@Repository
class DefaultReadingListRepository(private val jdbc: JdbcTemplate) {
    /** 소유자의 기본 목록이 이미 있으면 덮어쓰지 않고 생성 경쟁도 unique로 제한한다. */
    fun ensure(actor: UUID, at: Instant) {
        jdbc.update("INSERT INTO app.story_list(id,owner_user_id,kind,name,name_key,description,visibility,created_at,updated_at) VALUES (?,?,'reading','읽기 목록','읽기 목록','','private',?,?) ON CONFLICT (owner_user_id) WHERE kind='reading' DO NOTHING", UUID.randomUUID(), actor, Timestamp.from(at), Timestamp.from(at))
    }
}
