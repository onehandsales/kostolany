package com.kostolany.server.content.application
import com.kostolany.server.content.infrastructure.StoryReferenceRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import java.util.UUID
/** 본문 없이 현재 공개 신원과 표시 경계만 전달한다. */
data class StoryReference(val id: UUID, val authorId: UUID, val visibility: String, val memberOnly: Boolean)

/** 콘텐츠 원본 조회와 개인 Block 판정을 서로 다른 소유 모듈에 둔다. */
@Service
class StoryReferences(private val repository: StoryReferenceRepository) {
    /** 호출자 거래에 참여하여 새 상호작용의 현재 Story를 잠그거나 결과 공개를 위해 읽는다. */
    @Transactional(propagation = Propagation.MANDATORY)
    fun find(id: UUID, lock: Boolean = false): StoryReference? = repository.find(id, lock)
}
