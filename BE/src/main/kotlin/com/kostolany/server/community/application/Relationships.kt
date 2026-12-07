package com.kostolany.server.community.application
import com.kostolany.server.catalog.application.Target
import com.kostolany.server.community.infrastructure.RelationshipRepository
import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.shared.api.RetryHint
import org.springframework.dao.DataAccessException
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import java.util.UUID
/** 작가 이메일 선택은 본인 관계 안에만 포함하며 무행은 가상 버전0이다. */
data class Relationship(val target: Target, val active: Boolean = false, val emailEnabled: Boolean = false, val version: Long = 0)

/** 현재 개인 필터는 추천 표시와 새 관계 명령에만 필요한 범위로 제공한다. */
data class RelationshipContext(val relationships: Map<Target, Relationship>, val muted: Set<Target>, val blocked: Set<UUID>, val evidence: List<String>) {
    /** 조회한 계정의 무행과 guest 기본 관계를 같은 명시 타입으로 반환한다. */
    fun at(target: Target): Relationship = relationships[target] ?: Relationship(target)

    /** 추천용 제외와 관계 관리 목록을 혼동하지 않도록 전용 판단을 제공한다. */
    fun excludes(target: Target): Boolean = target in muted || target.kind == "writer" && target.id in blocked
}

/** 여러 관계를 한 번에 조회하여 개인 필터 실패를 빈 성공으로 바꾸지 않는다. */
@Service
class Relationships(private val repository: RelationshipRepository) {
    /** guest에는 저장 접근 없이 기본 문맥을 제공하고 회원은 실제 원본을 읽는다. */
    fun read(actor: UUID?): RelationshipContext = if (actor == null) {
        RelationshipContext(emptyMap(), emptySet(), emptySet(), emptyList())
    } else {
        try {
            repository.context(actor)
        } catch (failure: DataAccessException) {
            throw ApiFailure(HttpStatus.SERVICE_UNAVAILABLE, "FILTER_UNAVAILABLE", "개인화 조건을 확인하지 못했어요.", RetryHint.LATER, cause = failure)
        }
    }
}
