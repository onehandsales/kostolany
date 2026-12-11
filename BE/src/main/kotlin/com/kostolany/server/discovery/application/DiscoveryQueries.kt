package com.kostolany.server.discovery.application
import com.fasterxml.jackson.databind.JsonNode
import com.kostolany.server.account.application.AccountAccess
import com.kostolany.server.account.application.invalid
import com.kostolany.server.catalog.application.CatalogQuery
import com.kostolany.server.catalog.application.Placement
import com.kostolany.server.catalog.application.Target
import com.kostolany.server.catalog.application.TargetDisplay
import com.kostolany.server.catalog.application.Topic
import com.kostolany.server.community.application.Relationship
import com.kostolany.server.community.application.RelationshipContext
import com.kostolany.server.community.application.Relationships
import com.kostolany.server.shared.application.PageCandidate
import com.kostolany.server.shared.application.PageInput
import com.kostolany.server.shared.application.PageResult
import com.kostolany.server.shared.application.database
import com.kostolany.server.shared.infrastructure.SnapshotPages
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Isolation
import org.springframework.transaction.annotation.Transactional
import java.util.UUID
/** 실제 관계와 보관 표시를 구분하여 추천 화면에 필요한 값만 제공한다. */
data class Recommendation(val target: Target, val name: String, val bio: String?, val photoAssetId: UUID?, val avatarBundleKey: String?, val relationship: Relationship, val referenceDisplay: JsonNode?)

/** 공개 토픽과 개인 추천을 각 소유 모듈의 공개 query로 조합한다. */
@Service
class DiscoveryQueries(private val catalog: CatalogQuery, private val accounts: AccountAccess, private val relationships: Relationships, private val pages: SnapshotPages) {
    /** 한 snapshot의 토픽 순서와 표시 버전을 이용해 페이지를 만든다. */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    fun topics(input: PageInput, subject: UUID?): PageResult<Topic> {
        val values = catalog.topics()
        return pages.page(input, "topics:$subject", values.map { PageCandidate(it.id.toString(), it, it.version) }, "catalog-v1")
    }

    /** 모든 문맥의 명시 편성과 개인 필터를 같은 읽기 거래에서 대조한다. */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    fun recommendations(input: PageInput, subject: UUID?, context: String, kind: String): PageResult<Recommendation> {
        if (context !in setOf("explore", "onboarding", "refine")) invalid("/context", "INVALID_ENUM")
        if (kind !in setOf("all", "writers", "publications", "topics")) invalid("/kind", "INVALID_ENUM")
        val actor = subject?.let { accounts.require(it).id }
        val placements = catalog.placements(context).filter { kind == "all" || it.target.kind + "s" == kind }
        val relations = relationships.read(actor)
        val targets = recommendationTargets(placements, relations, actor.takeUnless { context == "explore" })
        val candidates = placements.mapNotNull { placement ->
            val d = targets[placement.target] ?: return@mapNotNull null
            PageCandidate(placement.id.toString(), d.recommendation(relations), listOf(placement.position, placement.version, d.version))
        }
        return pages.page(input, "recommendations:$actor:$context:$kind", candidates, listOf(placements, relations.evidence))
    }

    /** Explore 요약과 더 보기는 같은 활성 대상 및 개인 추천 경계를 사용한다. */
    fun recommendationTargets(placements: List<Placement>, relations: RelationshipContext, excludedWriter: UUID? = null): Map<Target, TargetDisplay> {
        val keys = placements.map { it.target }.toSet()
        val targets = catalog.targets(keys)
        check(targets.keys == keys) { "placement target integrity" }
        return targets.filterValues { it.active && !relations.excludes(it.target) && !(it.target.kind == "writer" && it.target.id == excludedWriter) }
    }
}

/** 실제 관계와 보관 표시를 동일한 추천 DTO로 변환한다. */
internal fun TargetDisplay.recommendation(relations: RelationshipContext): Recommendation = Recommendation(target, name, bio, photoAssetId, avatarBundleKey, relations.at(target), referenceDisplay)
