package com.kostolany.server.community.application
import com.kostolany.server.catalog.application.Target
import com.kostolany.server.community.infrastructure.RelationshipRepository
import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.shared.api.RetryHint
import org.springframework.dao.DataAccessException
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import java.time.Instant
import java.util.UUID
/** 작가 이메일 선택은 본인 관계 안에만 포함하며 무행은 가상 버전0이다. */
data class Relationship(val target: Target, val active: Boolean = false, val emailEnabled: Boolean = false, val version: Long = 0)

/** 실제 활성 관계 수를 보관 표시 숫자와 독립적으로 반환한다. */
data class PublicFollowCounts(val followers: Long, val following: Long)

/** 공개 관계 행의 대상과 성립 시각만 제공한다. */
data class PublicFollowLink(val target: Target, val followedAt: Instant)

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
    /** 공개 신원의 양방향 활성 관계를 같은 읽기 거래에서 센다. */
    fun publicCounts(target: Target): PublicFollowCounts = repository.publicCounts(target)

    /** 공개 검색 신원의 실제 관계 집계를 한 번에 읽는다. */
    fun publicCounts(targets: Set<Target>): Map<Target, PublicFollowCounts> = repository.publicCounts(targets)

    /** 역관계에서 활성 팔로워의 공개 신원만 조회한다. */
    fun publicFollowers(target: Target): List<PublicFollowLink> = repository.publicFollowers(target)

    /** 작가의 활성 관계에서 이메일과 내부 버전을 제거한 공개 대상을 제공한다. */
    fun publicFollowing(writer: UUID): List<PublicFollowLink> = repository.publicFollowing(writer)

    /** 공개 신원의 읽기 권한에는 현재 차단 원본만 사용한다. */
    fun blocked(actor: UUID?): Set<UUID> {
        if (actor == null) return emptySet()
        return try {
            repository.blocked(actor)
        } catch (failure: DataAccessException) {
            throw ApiFailure(HttpStatus.SERVICE_UNAVAILABLE, "FILTER_UNAVAILABLE", "차단 상태를 확인하지 못했어요.", RetryHint.LATER, cause = failure)
        }
    }

    /** 공개 목록 버튼은 조회자 본인과 실제 반환 대상만의 관계를 읽는다. */
    fun states(actor: UUID?, targets: Set<Target>): Map<Target, Relationship> {
        if (actor == null || targets.isEmpty()) return emptyMap()
        return try {
            repository.states(actor, targets).associateBy { it.target }
        } catch (failure: DataAccessException) {
            throw ApiFailure(HttpStatus.SERVICE_UNAVAILABLE, "FILTER_UNAVAILABLE", "개인화 조건을 확인하지 못했어요.", RetryHint.LATER, cause = failure)
        }
    }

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
