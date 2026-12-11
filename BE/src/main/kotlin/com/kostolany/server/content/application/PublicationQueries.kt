package com.kostolany.server.content.application

import com.kostolany.server.account.application.AccountAccess
import com.kostolany.server.content.infrastructure.PublicationRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Isolation
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

/** 확정 결과와 아직 관찰되지 않은 명령을 구분한다. */
sealed interface PublicationOutcome

/** 같은 본인 명령의 이미 커밋된 결과를 제공한다. */
data class CommittedPublication(val result: PublishResult) : PublicationOutcome {
    val state = "committed"
}

/** 편집 가능한 초안에 성공 증거가 보이지 않을 때 사용하는 관측 상태다. */
data object UnresolvedPublication : PublicationOutcome {
    val state = "unresolved"
    val result: PublishResult? = null
}

/** 본인 초안의 상태와 성공 원본을 같은 읽기 기준으로 대조한다. */
@Service
class PublicationQueries(private val accounts: AccountAccess, private val publications: PublicationRepository) {
    /** 기존 성공만 복원하며 결과 조회에서 명령이나 리비전을 만들지 않는다. */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    fun outcome(subject: UUID, draft: UUID, operation: UUID): PublicationOutcome {
        val actor = accounts.require(subject).id
        val status = publications.status(actor, draft) ?: draftNotFound()
        val story = status.storyId ?: return UnresolvedPublication
        if (status.operationId != operation) alreadyPublished(story)
        return CommittedPublication(checkNotNull(publications.result(actor, draft, operation)))
    }
}
