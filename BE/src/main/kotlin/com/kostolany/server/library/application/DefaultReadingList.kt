package com.kostolany.server.library.application

import com.kostolany.server.library.infrastructure.DefaultReadingListRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.util.UUID

/** 계정 bootstrap이 소유한 거래에서 기본 비공개 목록만 한 번 보장한다. */
@Service
class DefaultReadingList(private val repository: DefaultReadingListRepository) {
    /** 기존 목록의 식별자·내용·버전은 그대로 두며 별도 목록 API를 노출하지 않는다. */
    @Transactional(propagation = Propagation.MANDATORY)
    fun ensure(actor: UUID, at: Instant) {
        repository.ensure(actor, at)
    }
}
