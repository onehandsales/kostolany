package com.kostolany.server.community.application
import com.kostolany.server.catalog.application.Target
import com.kostolany.server.community.infrastructure.ClapRepository
import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.shared.api.RetryHint
import org.springframework.dao.DataAccessException
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import java.util.UUID
/** 실제 기여 합계와 본인 기여 버전을 구분하며 보관 표시 숫자는 포함하지 않는다. */
data class Clap(val target: Target, val mine: Int, val total: Long, val version: Long)

/** 반응 원본은 community가 소유하며 조율자의 동일 거래에 참여한다. */
@Service
@Transactional(propagation = Propagation.MANDATORY)
class Claps(private val repository: ClapRepository) {
    /** 조율자가 actor와 대상 잠금·기여 CAS를 확인한 뒤 본인 기여만 갱신한다. */
    fun save(actor: UUID, target: Target, expected: Long, count: Int) = repository.save(actor, target, expected, count)

    /** 무행과 guest의 본인 값만 가상 영으로 투영하며 조회 장애는 빈 성공으로 바꾸지 않는다. */
    fun read(actor: UUID?, target: Target): Clap = try {
        repository.read(actor, target).also {
            if (it.total !in it.mine.toLong()..9007199254740991) throw ApiFailure(HttpStatus.SERVICE_UNAVAILABLE, "COUNT_UNAVAILABLE", "반응 집계를 확인하지 못했어요.", RetryHint.LATER)
        }
    } catch (failure: DataAccessException) {
        throw ApiFailure(HttpStatus.SERVICE_UNAVAILABLE, "COUNT_UNAVAILABLE", "반응 집계를 확인하지 못했어요.", RetryHint.LATER, cause = failure)
    }
}
