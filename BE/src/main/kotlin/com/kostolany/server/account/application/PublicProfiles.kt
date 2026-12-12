package com.kostolany.server.account.application
import com.fasterxml.jackson.databind.JsonNode
import com.kostolany.server.account.infrastructure.PublicProfileRepository
import org.springframework.stereotype.Service
import java.time.Instant
import java.util.UUID
/** 공개 추천에 필요한 프로필만 제공하며 Auth 정보는 포함하지 않는다. */
data class PublicProfile(val id: UUID, val name: String, val bio: String, val photoAssetId: UUID?, val metadata: JsonNode, val version: Long, val pronouns: List<String>)

/** 멘션 사전에 필요한 공개 표시와 가입 순서 및 프로필 버전만 제공한다. */
data class PublicWriterMention(val id: UUID, val name: String, val handle: String?, val photoAssetId: UUID?, val version: Long, val joinedAt: Instant)

/** 공개 handle이 누락되거나 빈 문자열이면 저장에 사용할 작가 UUID를 반환한다. */
fun writerMentionHandle(id: UUID, handle: String?): String = handle?.takeIf { it.isNotEmpty() } ?: id.toString()

/** 여러 작가를 한 번에 조회하여 추천 항목 수만큼 저장소를 반복 호출하지 않는다. */
@Service
class PublicProfiles(private val repository: PublicProfileRepository) {
    /** 요청한 서비스 사용자 ID의 공개 표시만 일괄 조회한다. */
    fun read(ids: Set<UUID>): Map<UUID, PublicProfile> = repository.read(ids).associateBy { it.id }

    /** 공개 검색에 사용할 표시 원본에서 현재 차단된 작가를 제외한다. */
    fun searchable(blocked: Set<UUID>): List<PublicProfile> = repository.searchable(blocked)

    /** 멘션에 사용할 전체 공개 작가 원본을 가입 시각과 UUID 순으로 읽는다. */
    fun mentionDirectory(): List<PublicWriterMention> = repository.mentionDirectory()
}
