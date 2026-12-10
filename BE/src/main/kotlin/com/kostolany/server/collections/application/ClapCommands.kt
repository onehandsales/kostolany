package com.kostolany.server.collections.application
import com.kostolany.server.account.application.AccountAccess
import com.kostolany.server.catalog.application.Target
import com.kostolany.server.community.application.Claps
import com.kostolany.server.community.application.preferenceVersion
import com.kostolany.server.library.application.ListMutations
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID
/** 본인 기여와 최소 성공 표식을 하나의 거래로 확정한다. */
@Service
class ClapCommands(private val accounts: AccountAccess, private val queries: ClapQueries, private val claps: Claps, private val mutations: ListMutations) {
    /** actor와 현재 대상 잠금 뒤 재전송·권한·버전·한도를 구분하여 한 번만 반영한다. */
    @Transactional(rollbackFor = [Exception::class])
    fun command(subject: UUID, target: Target, operation: UUID, expected: Long, action: String): ListMutation {
        require(action in setOf("addOne", "resetMine"))
        val actor = accounts.require(subject).id
        val kind = "community.clap.command"
        val fingerprint = listFingerprint(mapOf("actor" to actor, "commandKind" to kind, "target" to target, "action" to action, "expectedContributionVersion" to expected))
        mutations.receipt(actor, kind, operation)?.let { listFingerprintMatches(it, fingerprint) }
        accounts.require(subject, true)
        val available = queries.available(actor, target, true)
        mutations.receipt(actor, kind, operation)?.let {
            listFingerprintMatches(it, fingerprint)
            return ListMutation(operation, it.version, true, current(actor, target, available))
        }
        if (!available) listUnavailable()
        val before = claps.read(actor, target)
        preferenceVersion(before.version, expected)
        if (action == "addOne" && before.mine == 50) listConflict("CLAP_LIMIT_REACHED")
        val at = mutations.time()
        claps.save(actor, target, expected, if (action == "addOne") before.mine + 1 else 0)
        mutations.receipt(actor, kind, operation, target.id, fingerprint, expected + 1, null, null, at)
        return ListMutation(operation, expected + 1, false, current(actor, target, true))
    }

    /** 과거 성공은 다시 적용하지 않고 현재 접근 아래 최신 기여와 합계만 공개한다. */
    private fun current(actor: UUID, target: Target, available: Boolean): ListCurrent = if (available) AvailableListResult(claps.read(actor, target)) else MissingListResult(target.id, "unavailable")
}
