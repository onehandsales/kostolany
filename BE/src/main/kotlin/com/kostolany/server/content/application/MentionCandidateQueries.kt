package com.kostolany.server.content.application

import com.kostolany.server.account.application.AccountAccess
import com.kostolany.server.account.application.PublicProfiles
import com.kostolany.server.account.application.writerMentionHandle
import com.kostolany.server.catalog.application.CatalogQuery
import com.kostolany.server.shared.application.EcmaText
import com.kostolany.server.shared.application.PageInput
import com.kostolany.server.shared.infrastructure.SnapshotPages
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Isolation
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

/** 편집기에서 표시하고 문서의 대상에 기록할 공개 작가 정보만 제공한다. */
data class MentionCandidate(val writerId: UUID, val name: String, val handle: String, val photoAssetId: UUID?)

/** 멘션 후보 페이지와 같은 스냅샷에서 계산한 사전 버전을 제공한다. */
data class MentionCandidatesPage(val items: List<MentionCandidate>, val nextCursor: String?, val catalogVersion: String)

/** 초기화된 계정에 공개 작가와 현재 배치를 같은 읽기 기준으로 제공한다. */
@Service
class MentionCandidateQueries(private val accounts: AccountAccess, private val profiles: PublicProfiles, private val catalog: CatalogQuery, private val pages: SnapshotPages) {
    /** 전체 사전을 기준으로 페이지 만료를 판정하고 배치가 앞선 검색 결과를 제공한다. */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    fun candidates(subject: UUID, query: String, input: PageInput): MentionCandidatesPage {
        val actor = accounts.require(subject).id
        val writers = profiles.mentionDirectory().associateBy { it.id }
        val placements = catalog.placements("mention_directory")
        val order = (placements.map { it.target.id } + writers.keys).distinct()
        val key = searchKey(query)
        val candidates = order.mapNotNull(writers::get).mapNotNull { writer ->
            val handle = writerMentionHandle(writer.id, writer.handle)
            val label = "${writer.name} $handle"
            if (key in searchKey(label)) MentionCandidate(writer.id, writer.name, handle, writer.photoAssetId) else null
        }
        val version = pages.catalogVersion(listOf("mention-directory-v1", placements, writers.values.toList()))
        val (items, next) = pages.catalogPage(input, listOf("mention-candidates", actor, query), version, candidates, MentionCandidate::writerId)
        return MentionCandidatesPage(items, next, version)
    }

    /** 편집기와 일치하는 영문 소문자 변환과 두 문장부호 제거만 적용한다. */
    private fun searchKey(text: String): String = EcmaText.lowercase(text).replace(".", "").replace("-", "")
}
