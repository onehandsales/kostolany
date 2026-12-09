package com.kostolany.server.library.application

import com.kostolany.server.library.infrastructure.ScopeRepository
import com.kostolany.server.shared.api.ApiFailure
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.util.UUID

/** bootstrap의 account→library 방향을 유지하면서 검증된 계정 조회와 actor 잠금을 요청한다. */
interface ScopeActorAccess {
    /** 검증된 Auth subject의 초기화된 계정만 반환하며 요청한 경우 같은 거래에서 잠근다. */
    fun require(subject: UUID, lock: Boolean = false): UUID
}

/** 공개 응답에는 인증 세션이나 제거 원문 없이 작업 수명의 현재 상태만 담는다. */
data class ScopeSnapshot(val id: UUID, val state: String, val version: Long)

/** 모듈 간 확인에는 현재 scope와 처리 시각의 하한만 전달한다. */
data class ScopeContext(val value: ScopeSnapshot, val timeFloor: Instant)

/** community가 library 저장소를 직접 읽지 않고 동일 거래에서 수명 소유권을 확인한다. */
@Service
class ScopeAccess(private val repository: ScopeRepository) {
    /** 종료 여부와 독립적으로 actor·인증 세션 결속을 확인하여 과거 성공 확인을 허용한다. */
    @Transactional(propagation = Propagation.MANDATORY)
    fun find(actor: UUID, session: UUID, id: UUID, lock: Boolean = false): ScopeContext? {
        val row = repository.find(id, lock) ?: return null
        if (row.actor != actor || row.session != session) scopeUnavailable()
        return ScopeContext(row.value, row.endedAt ?: row.createdAt)
    }

    /** 새 숨김·Undo는 현재 인증 수명에 속한 활성 scope가 있어야 한다. */
    @Transactional(propagation = Propagation.MANDATORY)
    fun requireActive(actor: UUID, session: UUID, id: UUID): ScopeContext {
        val current = find(actor, session, id, true) ?: scopeUnavailable()
        if (current.value.state == "ended") throw ApiFailure(HttpStatus.CONFLICT, "SCOPE_ENDED", "종료된 작업은 다시 사용할 수 없어요.")
        return current
    }
}

/** 다른 계정·인증 세션의 수명 존재를 공개하지 않는다. */
fun scopeUnavailable(): Nothing = throw ApiFailure(HttpStatus.NOT_FOUND, "RESOURCE_UNAVAILABLE", "작업을 사용할 수 없어요.")
