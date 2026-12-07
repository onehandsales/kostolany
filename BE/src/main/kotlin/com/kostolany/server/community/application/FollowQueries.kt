package com.kostolany.server.community.application
import com.kostolany.server.account.application.AccountAccess
import com.kostolany.server.catalog.application.CatalogQuery
import com.kostolany.server.catalog.application.Target
import com.kostolany.server.community.infrastructure.RelationshipRepository
import com.kostolany.server.shared.application.PageCandidate
import com.kostolany.server.shared.application.PageInput
import com.kostolany.server.shared.application.PageResult
import com.kostolany.server.shared.infrastructure.SnapshotPages
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Isolation
import org.springframework.transaction.annotation.Transactional
import java.util.UUID
/** 관계 관리 목록은 추천 제외 조건으로 해제할 관계를 감추지 않는다. */
@Service
class FollowQueries(private val accounts: AccountAccess, private val repository: RelationshipRepository, private val catalog: CatalogQuery, private val pages: SnapshotPages) {
    /** 명시 조회는 입력 순서 전체를 반환하고 일반 목록은 현재 활성 관계만 페이지로 제공한다. */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    fun read(subject: UUID, kind: String?, ids: List<UUID>?, input: PageInput): PageResult<Relationship> {
        val actor = accounts.require(subject).id
        val context = repository.context(actor)
        if (ids != null) {
            val candidates = ids.map { Target(checkNotNull(kind), it) }.map { PageCandidate(it.key(), context.at(it), context.at(it).version) }
            return pages.page(PageInput(ids.size, null), "follows:$actor:$kind:targets:${ids.joinToString()}:requestedLimit=${input.limit}", candidates, "explicit-v1")
        }
        val active = context.relationships.values.filter { it.active && (kind == null || it.target.kind == kind) }.associateBy { it.target.key() }
        val displays = catalog.targets(active.values.map { it.target }.toSet())
        val names = active.mapValues { (_, r) -> checkNotNull(displays[r.target]) { "follow target integrity" }.name }
        val order = repository.sort(names)
        val values = order.map { key ->
            val r = active.getValue(key)
            PageCandidate(key, r, listOf(names.getValue(key), displays.getValue(r.target).version))
        }
        return pages.page(input, "follows:$actor:$kind:icu-en:${repository.sortVersion()}", values, "active-v1")
    }
}
