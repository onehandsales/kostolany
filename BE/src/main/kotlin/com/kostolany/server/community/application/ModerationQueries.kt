package com.kostolany.server.community.application
import com.kostolany.server.account.application.AccountAccess
import com.kostolany.server.catalog.application.CatalogQuery
import com.kostolany.server.catalog.application.Target
import com.kostolany.server.community.infrastructure.ModerationStorage
import com.kostolany.server.shared.application.PageCandidate
import com.kostolany.server.shared.application.PageInput
import com.kostolany.server.shared.infrastructure.SnapshotPages
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Isolation
import org.springframework.transaction.annotation.Transactional
import java.util.UUID
/** 개인 설정의 대상별 표식과 숨김 명령 참조만 공개한다. */
data class ModerationEntry(val target: Target, val active: Boolean = false, val version: Long = 0, val hideOperationId: UUID? = null, val scopeId: UUID? = null)

/** 마지막 페이지 표시는 이번 종류의 조회 범위에만 적용한다. */
data class ModerationPage(val items: List<ModerationEntry>, val nextCursor: String?, val snapshot: String, val total: Long?, val showTotal: Boolean, val complete: Boolean)

/** 추천 제외와 별도로 본인의 저장된 개인 설정을 조회한다. */
@Service
class ModerationQueries(private val accounts: AccountAccess, private val storage: ModerationStorage, private val catalog: CatalogQuery, private val pages: SnapshotPages) {
    /** 종료된 scope도 숨김을 유지하며 명시 대상의 무행과 비활성 표식을 구분한다. */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    fun read(subject: UUID, kind: String, targetKind: String?, ids: List<UUID>?, input: PageInput): ModerationPage {
        val actor = accounts.require(subject).id
        val rows = storage.read(actor, kind).associateBy { it.value.target }
        val candidates: List<PageCandidate<ModerationEntry>>
        val scope: Any
        if (ids != null) {
            candidates = ids.map { Target(checkNotNull(targetKind), it) }.map { target ->
                val row = rows[target]
                PageCandidate(target.key(), row?.value ?: ModerationEntry(target), listOf(row?.updatedAt))
            }
            scope = "explicit-v1"
        } else {
            val active = rows.values.filter { it.value.active }
            val order = if (kind == "mutes") catalog.managementOrder() else emptyMap()
            val displays = if (kind == "hiddenStories") emptyMap() else catalog.targets(active.map { it.value.target }.toSet())
            val sorted = if (kind == "mutes") active.sortedWith(compareBy({ order[it.value.target] == null }, { order[it.value.target]?.position }, { it.value.target.key() })) else active.sortedWith(compareBy({ it.updatedAt }, { it.value.target.key() }))
            candidates = sorted.map { row -> PageCandidate(row.value.target.key(), row.value, listOf(row.updatedAt, order[row.value.target], displays[row.value.target])) }
            scope = "active-v1"
        }
        val page = pages.page(if (ids == null) input else PageInput(ids.size, null), "moderation:$actor:$kind:$targetKind:${ids?.joinToString()}:requestedLimit=${input.limit}", candidates, scope)
        return ModerationPage(page.items, page.nextCursor, page.snapshot, page.total, page.showTotal, page.nextCursor == null)
    }
}
