package com.kostolany.server.membership.application

import com.kostolany.server.membership.infrastructure.PublicMembershipRepository
import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.shared.api.RetryHint
import org.springframework.dao.DataAccessException
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneOffset
import java.util.UUID

/** 공개 프로필에 허용된 현재 자격과 검증된 시작 월만 전달한다. */
data class PublicMembership(val member: Boolean, val friend: Boolean, val memberSince: String?, val friendSince: String?)

/** 자격 원본에 저장된 구간과 검증 이력이 완전한 시작을 표현한다. */
internal data class MembershipPeriod(val tier: String, val start: Instant?, val end: Instant, val historyFrom: Instant?)

/** 공급자 거래 정보를 노출하지 않고 검증된 DB 원본의 공개 표시만 계산한다. */
@Service
class PublicMemberships(private val repository: PublicMembershipRepository) {
    /** 현재 효력이 있는 자격만 선택하고 독립 이력으로 확인한 시작 월을 계산한다. */
    fun read(writer: UUID, asOf: Instant): PublicMembership = try {
        val current = repository.current(writer, asOf)
        if (current.isEmpty()) {
            if (repository.unconfirmed(writer)) unavailable()
            PublicMembership(false, false, null, null)
        } else {
            val history = repository.history(writer, asOf)
            val friends = current.filter { it.tier == "friend" }
            PublicMembership(true, friends.isNotEmpty(), since(current, history), since(friends, history.filter { it.tier == "friend" }))
        }
    } catch (failure: DataAccessException) {
        unavailable(failure)
    }

    /** 현재 구간에 닿는 검증 기간만 연결하고 시작 직전의 이력이 불명확하면 월을 비운다. */
    private fun since(current: List<MembershipPeriod>, history: List<MembershipPeriod>): String? {
        if (current.isEmpty() || current.any { it.start == null }) return null
        var boundary = current.minOf { checkNotNull(it.start) }
        for (period in history.sortedByDescending { it.end }) {
            if (period.end < boundary) break
            val start = period.start ?: return null
            boundary = minOf(boundary, start)
        }
        if ((current + history).none { it.start == boundary && it.historyFrom?.isBefore(boundary) == true }) return null
        return YearMonth.from(boundary.atOffset(ZoneOffset.UTC)).toString()
    }
}

/** 저장소 장애나 미확정 자격을 확인된 무료 상태와 구분한다. */
internal fun unavailable(cause: Throwable? = null): Nothing = throw ApiFailure(HttpStatus.SERVICE_UNAVAILABLE, "MEMBERSHIP_UNAVAILABLE", "회원 표시를 확인할 수 없어요.", RetryHint.LATER, cause = cause)
