package com.kostolany.server.discovery.application

import com.fasterxml.jackson.databind.ObjectMapper
import com.kostolany.server.account.application.AccountAccess
import com.kostolany.server.account.application.PublicProfiles
import com.kostolany.server.catalog.application.CatalogQuery
import com.kostolany.server.catalog.application.Topic
import com.kostolany.server.collections.application.ListQueries
import com.kostolany.server.collections.application.ListView
import com.kostolany.server.community.application.Relationships
import com.kostolany.server.content.application.PublishedCardSource
import com.kostolany.server.content.application.PublishedContents
import com.kostolany.server.library.application.ListRecord
import com.kostolany.server.library.application.Lists
import com.kostolany.server.reading.application.StoryCard
import com.kostolany.server.reading.application.StoryCards
import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.shared.application.PageCandidate
import com.kostolany.server.shared.application.PageInput
import com.kostolany.server.shared.application.PageResult
import com.kostolany.server.shared.infrastructure.SnapshotPages
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Isolation
import org.springframework.transaction.annotation.Transactional
import java.text.Normalizer
import java.time.Instant
import java.util.UUID

/** 다섯 종류 검색은 현재 접근과 표시 원본을 하나의 읽기 거래에서 조합한다. */
@Service
class SearchQueries(
    private val accounts: AccountAccess,
    private val profiles: PublicProfiles,
    private val catalog: CatalogQuery,
    private val relationships: Relationships,
    private val contents: PublishedContents,
    private val cards: StoryCards,
    private val identities: PublicIdentityQueries,
    private val lists: Lists,
    private val listQueries: ListQueries,
    private val pages: SnapshotPages,
    private val mapper: ObjectMapper,
) {
    /** 정규화 검색어와 종류를 현재 공개 결과 집합의 문맥으로 서명한다. */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    fun read(subject: UUID?, kind: String, query: String, input: PageInput): PageResult<*> {
        val actor = subject?.let { accounts.require(it).id }
        val text = SearchText(query)
        val context = "search:$actor:$kind:${text.normalized}"
        if (text.normalized.isEmpty()) return pages.page<Any>(input, context, emptyList(), "empty")
        val blocked = relationships.blocked(actor)
        val candidates = when (kind) {
            "stories" -> stories(text, actor, blocked)
            "people" -> people(text, blocked)
            "publications" -> publications(text, blocked)
            "topics" -> topics(text)
            "lists" -> lists(text, actor, blocked)
            else -> error("Unsupported search kind")
        }
        val countVisible = candidates.none { it.value is StoryCard && it.value.kind != "written" }
        val page = pages.page(input, context, candidates, listOf(blocked.map(UUID::toString).sorted(), countVisible)).copy(showTotal = countVisible)
        if (mapper.writeValueAsBytes(page).size > 1048576) {
            throw ApiFailure(HttpStatus.PAYLOAD_TOO_LARGE, "PAYLOAD_TOO_LARGE", "응답 범위를 줄여 다시 조회해 주세요.")
        }
        return page
    }

    /** 작성 글의 현재 본문과 작가 이름을 검색하고 보관 글은 카드 필드만 사용한다. */
    private fun stories(text: SearchText, actor: UUID?, blocked: Set<UUID>): List<PageCandidate<StoryCard>> {
        val authors = profiles.read(contents.publicWrittenAuthors(blocked))
        val matches = contents.searchPublicStories(blocked) { author, fields ->
            if (author == null) text.matches(fields) else text.matches("$fields ${authors.getValue(author).name}")
        }
        val sources = contents.cards(matches).values.toList()
        val order = catalog.catalogOrder("story", sources.filter { it.kind != "written" }.map { it.id }.toSet())
        val written = sources.filter { it.kind == "written" }.sortedWith(compareBy<PublishedCardSource, Instant?>(nullsLast(reverseOrder())) { it.publishedAt }.thenBy { it.id.toString() })
        val archived = sources.filterNot { it.kind == "written" }.sortedWith(compareBy<PublishedCardSource, Int?>(nullsLast(naturalOrder())) { order[it.id]?.position }.thenBy { it.id.toString() })
        val ordered = written + archived
        val rendered = cards.read(ordered, actor, blocked)
        return ordered.map { PageCandidate(it.id.toString(), rendered.getValue(it.id), listOf(order[it.id])) }
    }

    /** 차단되지 않은 현재 작가의 이름과 소개에서 검색한다. */
    private fun people(text: SearchText, blocked: Set<UUID>): List<PageCandidate<PublicIdentity>> {
        val matches = profiles.searchable(blocked).filter { text.matches("${it.name} ${it.bio}") }.associateBy { it.id }
        val order = catalog.catalogOrder("writer", matches.keys)
        val sorted = matches.keys.sortedWith(compareBy<UUID, Int?>(nullsLast(naturalOrder())) { order[it]?.position }.thenBy(UUID::toString))
        return identities.writerProfiles(sorted.map(matches::getValue), blocked).map {
            PageCandidate(it.identity.id.toString(), it, listOf(order[it.identity.id], matches.getValue(it.identity.id).version))
        }
    }

    /** 활성 Publication의 검색과 표시를 개인 작가 원본에서 분리한다. */
    private fun publications(text: SearchText, blocked: Set<UUID>): List<PageCandidate<PublicIdentity>> {
        val matches = catalog.publicationProfiles().filter { text.matches("${it.publication.name} ${it.bio}") }.associateBy { it.publication.id }
        val order = catalog.catalogOrder("publication", matches.keys)
        val sorted = matches.keys.sortedWith(compareBy<UUID, Int?>(nullsLast(naturalOrder())) { order[it]?.position }.thenBy(UUID::toString))
        return identities.publicationProfiles(sorted.map(matches::getValue), blocked).map {
            PageCandidate(it.identity.id.toString(), it, listOf(order[it.identity.id], matches.getValue(it.identity.id).version))
        }
    }

    /** 활성 토픽을 사전 순서대로 이름만 검색한다. */
    private fun topics(text: SearchText): List<PageCandidate<Topic>> = catalog.topics().filter { text.matches(it.name) }
        .map { PageCandidate(it.id.toString(), it, it.version) }

    /** 목록 명칭과 소개를 검색하고 같은 공용 접근의 카드와 저장 상태를 반환한다. */
    private fun lists(text: SearchText, actor: UUID?, blocked: Set<UUID>): List<PageCandidate<ListView>> {
        val matches = lists.searchable(blocked).filter { text.matches("${it.name} ${it.description}") }
        val ids = matches.map { it.id }.toSet()
        val order = catalog.catalogOrder("list", ids)
        val sorted = matches.sortedWith(compareBy<ListRecord, Int?>(nullsLast(naturalOrder())) { order[it.id]?.position }.thenBy { it.createdAt }.thenBy { it.id.toString() })
        val items = lists.itemReferences(ids)
        val rendered = listQueries.project(sorted, items, actor, "public", blocked)
        return sorted.map { PageCandidate(it.id.toString(), rendered.getValue(it.id), listOf(order[it.id], items[it.id])) }
    }
}

/** 검색에 사용하는 정규화와 문자열 비교를 기존 FE 규칙으로 고정한다. */
private class SearchText(query: String) {
    val normalized = normalize(query)
    private val terms = normalized.split(' ')

    /** 같은 후보 안에서 모든 검색 단어의 리터럴 포함 여부를 확인한다. */
    fun matches(fields: String): Boolean {
        val value = normalize(fields)
        return terms.all { it in value }
    }
}

/** 기기 검색에서 사용하는 ECMAScript 공백 문자만 포함한다. */
private val searchWhitespace = Regex("[\\u0009-\\u000D\\u0020\\u00A0\\u1680\\u2000-\\u200A\\u2028\\u2029\\u202F\\u205F\\u3000\\uFEFF]+")

/** NFC와 ECMAScript 공백 집합을 사용하고 문자열 문맥에 따라 소문자화한다. */
private fun normalize(value: String): String {
    val spaced = Normalizer.normalize(value, Normalizer.Form.NFC).replace(searchWhitespace, " ").trim(' ')
    return if ('Σ' in spaced) lowercaseSigma(spaced) else spaced.lowercase()
}

/** 그리스어 대문자 시그마의 소문자는 앞뒤의 대소문자 문맥으로 고른다. */
private fun lowercaseSigma(value: String): String {
    val points = value.codePoints().toArray()
    val result = StringBuilder(value.length)
    var casedBefore = false
    for ((index, point) in points.withIndex()) {
        if (point == 'Σ'.code) {
            var next = index + 1
            while (next < points.size && caseIgnorable(points[next])) next++
            val casedAfter = next < points.size && cased(points[next])
            result.append(if (casedBefore && !casedAfter) 'ς' else 'σ')
        } else {
            result.appendCodePoint(point)
        }
        if (!caseIgnorable(point)) casedBefore = cased(point)
    }
    return result.toString().lowercase()
}

/** 유니코드 대소문자 문맥에서 건너뛰는 범주와 문장부호를 판별한다. */
private fun caseIgnorable(point: Int): Boolean = when (Character.getType(point)) {
    Character.NON_SPACING_MARK.toInt(),
    Character.ENCLOSING_MARK.toInt(),
    Character.FORMAT.toInt(),
    Character.MODIFIER_LETTER.toInt(),
    Character.MODIFIER_SYMBOL.toInt(),
    -> true
    else -> point in caseIgnorablePunctuation
}

/** 일반 범주 외에 유니코드 Case Ignorable에 해당하는 문장부호를 보관한다. */
private val caseIgnorablePunctuation = intArrayOf(
    0x0027, 0x002E, 0x003A, 0x00B7, 0x0387, 0x055F, 0x05F4, 0x2018, 0x2019, 0x2024, 0x2027,
    0xFE13, 0xFE52, 0xFE55, 0xFF07, 0xFF0E, 0xFF1A,
)

/** 시그마의 앞뒤 문맥에 쓰이는 대소문자 유무를 확인한다. */
private fun cased(point: Int): Boolean = Character.isUpperCase(point) || Character.isLowerCase(point) || Character.isTitleCase(point)
