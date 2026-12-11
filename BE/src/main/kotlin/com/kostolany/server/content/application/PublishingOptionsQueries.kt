package com.kostolany.server.content.application

import com.kostolany.server.account.application.AccountAccess
import com.kostolany.server.catalog.application.PublishingCatalog
import com.kostolany.server.catalog.application.PublishingTopic
import com.kostolany.server.shared.application.EcmaText
import com.kostolany.server.shared.application.PageInput
import com.kostolany.server.shared.infrastructure.SnapshotPages
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Isolation
import org.springframework.transaction.annotation.Transactional
import java.text.Normalizer
import java.util.UUID

/** 발행 화면에서 토픽의 공통 ID와 선택에 필요한 표시만 제공한다. */
data class TopicSummary(val id: UUID, val name: String, val referenceFollowers: String?)

/** 현재 선택의 유효 여부를 페이지에 포함되지 않은 경우에도 전달한다. */
data class SelectedTopic(val id: UUID, val status: String, val topic: TopicSummary?)

/** 검색 페이지와 현재 선택의 상태를 동일한 사전 버전으로 반환한다. */
data class PublishingTopicsPage(val items: List<TopicSummary>, val nextCursor: String?, val catalogVersion: String, val selected: List<SelectedTopic>)

/** 작성 가능한 Publication의 선택 화면에 필요한 공개 표시만 반환한다. */
data class PublicationSummary(val id: UUID, val name: String, val avatarBundleKey: String?)

/** 발행 가능 목록과 함께 Publication 없이 발행하는 선택도 제공한다. */
data class PublishingPublicationsPage(val items: List<PublicationSummary>, val nextCursor: String?, val catalogVersion: String) {
    val allowNoPublication: Boolean = true
}

/** 초기화된 계정에 발행 사전과 선택 상태를 같은 읽기 기준으로 제공한다. */
@Service
class PublishingOptionsQueries(private val accounts: AccountAccess, private val catalog: PublishingCatalog, private val pages: SnapshotPages) {
    /** 토픽 전체의 버전을 계산하고 검색 페이지와 별도 선택 상태를 구성한다. */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    fun topics(subject: UUID, query: String, selectedIds: List<UUID>, input: PageInput): PublishingTopicsPage {
        val actor = accounts.require(subject).id
        val key = EcmaText.lowercase(Normalizer.normalize(query, Normalizer.Form.NFD).replace(publishingIgnored, ""))
        val topics = catalog.topics(defaultOrder = key.isEmpty())
        val version = pages.catalogVersion(listOf("publishing-topics-v1", catalog.sortVersion(), topics.sortedBy { it.position }))
        val active = topics.filter { it.active }.associateBy { it.id }
        val candidates = active.values.filter { key in it.searchKey }
        val (items, next) = pages.catalogPage(input, listOf("publishing-topics", actor, query, selectedIds.map(UUID::toString).sorted()), version, candidates, PublishingTopic::id)
        val selected = selectedIds.map { id ->
            val topic = active[id]?.summary()
            SelectedTopic(id, if (topic == null) "unavailable" else "valid", topic)
        }
        return PublishingTopicsPage(items.map { it.summary() }, next, version, selected)
    }

    /** 현재 자격과 대상의 두 활성 조건을 적용하고 동일한 읽기에서 페이지 버전을 계산한다. */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    fun publications(subject: UUID, input: PageInput): PublishingPublicationsPage {
        val actor = accounts.require(subject).id
        val rows = catalog.publications(actor)
        val version = pages.catalogVersion(listOf("publishing-publications-v1", catalog.sortVersion(), rows.sortedBy { it.id.toString() }))
        val candidates = rows.filter { it.active && it.accessActive }
        val (items, next) = pages.catalogPage(input, listOf("publishing-publications", actor), version, candidates) { it.id }
        return PublishingPublicationsPage(items.map { PublicationSummary(it.id, it.name, it.avatarBundleKey) }, next, version)
    }
}

/** 발행 검색에서 제거할 결합 부호와 ECMAScript 공백을 고정한다. */
private val publishingIgnored = Regex("[\\u0300-\\u036F${EcmaText.WHITESPACE_CHARACTERS}]+")

/** 내부 검색 키와 원본 버전을 응답에서 제외한다. */
private fun PublishingTopic.summary(): TopicSummary = TopicSummary(id, name, followers)
