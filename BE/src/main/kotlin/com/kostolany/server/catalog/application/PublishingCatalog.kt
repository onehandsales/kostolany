package com.kostolany.server.catalog.application

import com.kostolany.server.catalog.infrastructure.PublishingCatalogRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

/** 발행 토픽 사전의 검색 기준과 현재 공개 표시를 제공한다. */
data class PublishingTopic(val id: UUID, val name: String, val searchKey: String, val position: Int, val defaultRank: Int?, val followers: String?, val active: Boolean, val version: Long)

/** Publication 표시와 계정의 발행 자격을 각각 독립된 버전으로 제공한다. */
data class PublishingPublication(val id: UUID, val name: String, val avatarBundleKey: String?, val active: Boolean, val version: Long, val accessActive: Boolean, val accessVersion: Long)

/** 호출자의 읽기 트랜잭션 안에서 발행 카탈로그 원본을 제공한다. */
@Service
@Transactional(propagation = Propagation.MANDATORY, readOnly = true)
class PublishingCatalog(private val repository: PublishingCatalogRepository) {
    /** 비활성 행을 포함한 토픽 사전을 정해진 표시 순서로 읽는다. */
    fun topics(defaultOrder: Boolean): List<PublishingTopic> = repository.topics(defaultOrder)

    /** 본인 자격의 변경을 감지할 수 있도록 비활성 관계도 같은 읽기에서 함께 가져온다. */
    fun publications(actor: UUID): List<PublishingPublication> = repository.publications(actor)

    /** PostgreSQL이 현재 사용하는 영어 ICU 비교 버전을 제공한다. */
    fun sortVersion(): String = repository.sortVersion()
}
