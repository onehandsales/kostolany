package com.kostolany.server.community.infrastructure

import com.kostolany.server.catalog.application.Target
import com.kostolany.server.community.application.ResponseQuote
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.sql.Timestamp
import java.time.Instant
import java.util.UUID

/** 대상과 토론 잠금을 확보한 호출자의 거래에서 응답 원본만 변경한다. */
@Repository
class ResponseWriteRepository(private val jdbc: JdbcTemplate) {
    /** 개별 숨김만 변경하고 자식 원본과 본문 편집 시각 및 반응을 유지한다. */
    fun visibility(id: UUID, discussion: UUID, hidden: Boolean) {
        check(jdbc.update("UPDATE app.response SET hidden=?,version=version+1 WHERE id=? AND discussion_id=?", hidden, id, discussion) == 1)
        changed(discussion)
    }

    /** 상태 승인은 토론 상태 버전만 바꾸고 응답 조회 버전과 원본을 보존한다. */
    fun state(id: UUID, state: String, version: Long) {
        check(jdbc.update("UPDATE app.discussion SET state=?,version=? WHERE id=?", state, version, id) == 1)
    }

    /** 응답과 토론 잠금 아래 개인 반응의 최소 버전 표식을 보존한다. */
    fun react(actor: UUID, id: UUID, discussion: UUID, active: Boolean) {
        jdbc.update("INSERT INTO app.response_reaction(actor_id,response_id,active,version) VALUES(?,?,?,1) ON CONFLICT(actor_id,response_id) DO UPDATE SET active=EXCLUDED.active,version=response_reaction.version+1", actor, id, active)
        changed(discussion)
    }

    /** 같은 단계의 반응 행은 actor 식별자 순서로 잠그고 비활성 표식은 변경하지 않는다. */
    fun lockActiveReactions(id: UUID): List<Long> = jdbc.queryForList("SELECT version FROM app.response_reaction WHERE response_id=? AND active ORDER BY actor_id FOR NO KEY UPDATE", Long::class.java, id)

    /** 삭제 자리는 원문 없이 유지하고 인용과 반응 효력 및 조회 버전을 함께 확정한다. */
    fun delete(id: UUID, discussion: UUID) {
        check(jdbc.update("UPDATE app.response SET deleted=true,hidden=false,body=null,reference_display=reference_display-'baselineClaps',version=version+1 WHERE id=? AND discussion_id=?", id, discussion) == 1)
        jdbc.update("DELETE FROM app.response_quote WHERE response_id=?", id)
        jdbc.update("UPDATE app.response_reaction SET active=false,version=version+1 WHERE response_id=? AND active", id)
        changed(discussion)
    }

    /** 같은 내용은 표시 시각을 보존하고 실제 편집은 보관 날짜 대신 서버 편집 시각을 사용한다. */
    fun edit(id: UUID, discussion: UUID, body: String, at: Instant) {
        check(jdbc.update("UPDATE app.response SET edited_at=CASE WHEN body IS DISTINCT FROM ? THEN ? ELSE edited_at END, reference_display=CASE WHEN body IS DISTINCT FROM ? THEN reference_display-'dateLabel' ELSE reference_display END, body=?,version=version+1 WHERE id=? AND discussion_id=?", body, Timestamp.from(at), body, body, id, discussion) == 1)
        changed(discussion)
    }

    /** 토론을 잠근 뒤 같은 토론의 응답만 잠가 잘못된 외부 부모를 기다리지 않는다. */
    fun lock(id: UUID, discussion: UUID): Boolean = jdbc.queryForList("SELECT id FROM app.response WHERE id=? AND discussion_id=? FOR NO KEY UPDATE", UUID::class.java, id, discussion).isNotEmpty()

    /** 상위 대상 잠금으로 최초 생성 경쟁을 직렬화하고 실제 토론의 두 버전을 구분한다. */
    fun start(id: UUID, target: Target) {
        jdbc.update("INSERT INTO app.discussion(id,target_kind,story_id,list_id) VALUES (?,?,?,?)", id, target.kind, target.id.takeIf { target.kind == "story" }, target.id.takeIf { target.kind == "list" })
    }

    /** 작성자와 부모는 서버가 검증한 참조로 고정하고 본문과 인용을 원자 저장한다. */
    fun create(id: UUID, discussion: UUID, actor: UUID, parent: UUID?, body: String, quote: ResponseQuote?, at: Instant) {
        jdbc.update("INSERT INTO app.response(id,discussion_id,author_id,parent_id,body,created_at) VALUES (?,?,?,?,?,?)", id, discussion, actor, parent, body, Timestamp.from(at))
        if (quote != null) jdbc.update("INSERT INTO app.response_quote(response_id,story_id,revision_id,representation,start_utf16,end_utf16,text) VALUES (?,?,?,?,?,?,?)", id, quote.storyId, quote.revisionId, quote.representation, quote.start, quote.end, quote.text)
        changed(discussion)
    }

    /** 응답 조회 버전만 증가시키고 토론 상태 버전을 변경하지 않는다. */
    private fun changed(id: UUID) {
        check(jdbc.update("UPDATE app.discussion SET responses_version=responses_version+1 WHERE id=?", id) == 1)
    }
}
