package com.kostolany.server.collections.application
import com.kostolany.server.account.application.AccountAccess
import com.kostolany.server.catalog.application.Target
import com.kostolany.server.community.application.Clap
import com.kostolany.server.community.application.Claps
import com.kostolany.server.community.application.Relationships
import com.kostolany.server.content.application.StoryReferences
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Isolation
import org.springframework.transaction.annotation.Transactional
import java.util.UUID
/** 대상 접근과 community 집계를 공개 계약으로 조율하여 모듈 순환을 만들지 않는다. */
@Service
class ClapQueries(private val accounts: AccountAccess, private val references: StoryReferences, private val relationships: Relationships, private val lists: ListQueries, private val claps: Claps) {
    /** 현재 읽기 권한과 실제 집계를 같은 읽기 snapshot에서 확인하며 업무 행을 생성하지 않는다. */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    fun read(subject: UUID?, target: Target): Clap {
        val actor = subject?.let { accounts.require(it).id }
        if (!available(actor, target)) listUnavailable()
        return claps.read(actor, target)
    }

    /** 직접 읽기에는 Block만 적용하고 Mute·숨김이나 memberOnly 표시는 새 제한으로 바꾸지 않는다. */
    fun available(actor: UUID?, target: Target, lock: Boolean = false): Boolean = when (target.kind) {
        "story" -> references.find(target.id, lock)?.let { it.authorId !in relationships.read(actor).blocked } ?: false
        "list" -> lists.available(actor, target.id, lock) != null
        else -> error("Unsupported reaction target")
    }
}
