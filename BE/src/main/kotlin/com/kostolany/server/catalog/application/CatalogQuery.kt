package com.kostolany.server.catalog.application
import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.node.JsonNodeFactory
import com.kostolany.server.account.application.PublicProfiles
import com.kostolany.server.catalog.infrastructure.CatalogRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import java.util.UUID
/** 종류와 ID를 함께 사용하여 같은 UUID나 이름의 다른 원본을 혼동하지 않는다. */
data class Target(val kind: String, val id: UUID) {
    /** 정렬 동률과 cursor에서 안정적인 종류별 식별자를 반환한다. */
    fun key(): String = "$kind:$id"
}

/** 현재 활성 토픽의 표시값과 카탈로그 순서를 반환한다. */
data class Topic(val id: UUID, val name: String, val catalogPosition: Int, val version: Long)

/** 공개 표시 원본의 버전과 사용 가능 여부를 내부 조회 계약으로 제공한다. */
data class TargetDisplay(val target: Target, val name: String, val bio: String?, val photoAssetId: UUID?, val avatarBundleKey: String?, val referenceDisplay: JsonNode?, val active: Boolean, val version: Long)

/** Publication의 공개 소개와 아바타 원본을 제공한다. */
data class PublicationProfile(val publication: ReadingPublication, val bio: String, val about: List<String>, val website: String?, val referenceDisplay: JsonNode?, val version: Long)

/** 문맥에 명시적으로 편성된 순서만 제공하며 미배치 대상을 보충하지 않는다. */
data class Placement(val id: UUID, val target: Target, val position: Int, val version: Long)

/** 카탈로그 소유 자료와 account 공개 프로필을 조합하는 내부 읽기 계약이다. */
@Service
class CatalogQuery(private val repository: CatalogRepository, private val profiles: PublicProfiles) {
    /** 모든 후보의 제한된 표시 원본을 한 거래에서 읽어 페이지 digest에 제공한다. */
    fun topics(): List<Topic> = repository.topics()

    /** 문맥별 명시 추천 배치를 기존 순서로 읽는다. */
    fun placements(context: String): List<Placement> = repository.placements(context)

    /** 개인 설정 관리에 쓰는 카탈로그 순서는 추천 슬롯과 분리한다. */
    fun managementOrder(): Map<Target, Placement> = repository.managementOrder().associateBy { it.target }

    /** 각 종류의 직접 소유 query를 일괄 호출하며 항목별 N+1 조회를 만들지 않는다. */
    fun targets(targets: Set<Target>): Map<Target, TargetDisplay> {
        val writers = profiles.read(targets.filter { it.kind == "writer" }.map { it.id }.toSet()).values.map { p ->
            val reference = p.metadata.path("reference")
            val avatar = if (p.photoAssetId != null) null else reference.path("avatarBundleKey").takeIf { it.isTextual }?.asText()
            TargetDisplay(Target("writer", p.id), p.name, p.bio, p.photoAssetId, avatar, reference(reference, false), true, p.version)
        }
        return (writers + repository.publications(targets.filter { it.kind == "publication" }.map { it.id }.toSet()) + repository.topicTargets(targets.filter { it.kind == "topic" }.map { it.id }.toSet())).associateBy { it.target }
    }

    /** 활성 Publication의 소개만 공개 신원 원본으로 제공한다. */
    fun publicationProfile(id: UUID): PublicationProfile? = repository.publicationProfile(id)

    /** 검색에 사용할 활성 Publication의 공개 소개를 일괄 제공한다. */
    fun publicationProfiles(): List<PublicationProfile> = repository.publicationProfiles()

    /** 신원별 고정 슬롯에서 명시한 Story 순서를 반환한다. */
    fun pinnedStories(owner: Target): List<Placement> = repository.pinnedStories(owner)

    /** 여러 공개 신원의 현재 고정 배치를 소유 종류별로 일괄 조회한다. */
    fun pinnedStories(owners: Set<Target>): Map<Target, List<Placement>> = repository.pinnedStories(owners)

    /** 기존 카탈로그의 명시 배치에 속한 후보만 순서 근거로 반환한다. */
    fun catalogOrder(kind: String, ids: Set<UUID>): Map<UUID, Placement> = repository.catalogOrder(kind, ids).associateBy { it.target.id }

    /** 현재 선택 허용 상태를 변경할 수 없도록 카탈로그 행을 정렬 잠금한다. */
    @Transactional(propagation = Propagation.MANDATORY)
    fun lock(targets: Set<Target>) {
        repository.lock(targets)
    }

    /** Publication과 계정의 발행 자격을 카탈로그 소유 경계에서 확인한다. */
    @Transactional(propagation = Propagation.MANDATORY)
    fun lockPublicationAccess(actor: UUID, publication: UUID): Boolean = repository.lockPublicationAccess(actor, publication)
}

/** 보관 표시 필드의 생략을 명시 null로 투영하고 근거 없는 표시를 만들지 않는다. */
fun reference(source: JsonNode, topic: Boolean): JsonNode? {
    if (!source.isObject || source.isEmpty) return null
    val fields = if (topic) listOf("followers", "storyCount", "evidenceRef") else listOf("followers", "followingCount", "memberSince", "friendSince", "friend", "evidenceRef")
    return JsonNodeFactory.instance.objectNode().also { out -> fields.forEach { out.set<JsonNode>(it, source.get(it) ?: JsonNodeFactory.instance.nullNode()) } }
}
