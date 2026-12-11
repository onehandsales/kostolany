package com.kostolany.server.community.application

import com.kostolany.server.catalog.application.Target
import com.kostolany.server.community.domain.ResponseBodies
import com.kostolany.server.community.infrastructure.ResponseWriteRepository
import com.kostolany.server.shared.api.queryInvalid
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.util.UUID

/** 응답 저장은 community 원본에 한정하고 권한과 구절 표현은 조율 계층에서 확정한다. */
@Service
@Transactional(propagation = Propagation.MANDATORY)
class ResponseWrites(private val repository: ResponseWriteRepository) {
    /** 개별 숨김의 승인 버전과 응답 조회 버전을 함께 확정한다. */
    fun visibility(id: UUID, discussion: UUID, hidden: Boolean) = repository.visibility(id, discussion, hidden)

    /** 최초 생성의 버전 하나와 후속 상태 승인의 증가를 분리한다. */
    fun state(id: UUID, state: String, version: Long) = repository.state(id, state, version)

    /** 승인된 단일 반응과 조회 버전만 변경하고 응답 본문 버전은 유지한다. */
    fun react(actor: UUID, id: UUID, discussion: UUID, active: Boolean) = repository.react(actor, id, discussion, active)

    /** 활성 반응의 버전 상한은 정렬된 행 잠금 이후 판정한다. */
    fun lockActiveReactions(id: UUID): List<Long> = repository.lockActiveReactions(id)

    /** 응답 원문과 인용 및 유효 반응만 정리하고 작성자와 자식은 보존한다. */
    fun delete(id: UUID, discussion: UUID) = repository.delete(id, discussion)

    /** 실제 본문 변경 시각과 승인 버전을 구분하여 고정 인용을 보존한다. */
    fun edit(id: UUID, discussion: UUID, body: String, at: Instant) = repository.edit(id, discussion, body, at)

    /** 상위 토론 잠금 다음에 응답을 잠그고 불변 토론 소속을 재확인한다. */
    fun lock(id: UUID, discussion: UUID): Boolean = repository.lock(id, discussion)

    /** 원시 길이를 검사한 뒤 FE와 같은 양끝 공백만 제거하며 NFC 변환을 하지 않는다. */
    fun normalize(raw: String): String = ResponseBodies.normalize(raw) ?: queryInvalid("/body")

    /** 구절 입력의 Unicode 형식을 검증하고 실제 위치 일치는 reading 계약에 맡긴다. */
    fun quoteInput(version: String, start: Long, end: Long, text: String) {
        if (version.length !in 1..96 || !ResponseBodies.unicode(version)) queryInvalid("/quote/contentVersion")
        if (start !in 0..9007199254740991) queryInvalid("/quote/start")
        if (end !in 0..9007199254740991 || end <= start) queryInvalid("/quote/end")
        if (ResponseBodies.trim(text).isEmpty() || !ResponseBodies.unicode(text)) queryInvalid("/quote/text")
    }

    /** 대상 잠금 아래 없는 토론의 실제 초기 상태를 만든다. */
    fun start(target: Target): UUID = UUID.randomUUID().also { repository.start(it, target) }

    /** 서버 발급 식별자와 검증한 구절을 같은 거래로 저장한다. */
    fun create(id: UUID, discussion: UUID, actor: UUID, parent: UUID?, body: String, quote: ResponseQuote?, at: Instant) = repository.create(id, discussion, actor, parent, body, quote, at)
}
