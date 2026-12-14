package com.kostolany.server.media.application

import com.kostolany.server.account.application.AccountAccess
import com.kostolany.server.media.infrastructure.AudioVoiceCatalog
import com.kostolany.server.membership.application.MembershipReads
import com.kostolany.server.shared.application.AccountMinuteQuota
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Isolation
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.temporal.ChronoUnit
import java.util.UUID

/** 앱의 음성 표시와 확인된 설정의 준비 상태만 전달한다. */
internal data class AudioVoice(
    val id: String,
    val name: String,
    val gender: String,
    val section: String,
    val country: String,
    val countryCode: String,
    val availability: String = "unconfigured",
    val supportedLanguages: List<String> = emptyList(),
    val bindingVersion: String? = null,
)

/** 검색 결과에 전체 카탈로그 버전과 기본 선택을 함께 전달한다. */
internal data class AudioVoiceList(val catalogVersion: String, val defaultVoiceId: String, val items: List<AudioVoice>)

/** 현재 듣기 자격을 확인한 계정에게 배포 음성 사전의 검색 결과를 제공한다. */
@Service
internal class AudioVoices(
    private val accounts: AccountAccess,
    private val memberships: MembershipReads,
    private val catalog: AudioVoiceCatalog,
    private val clock: Clock,
) {
    private val quota = AccountMinuteQuota(clock, 120, "잠시 후 음성 목록을 다시 조회해 주세요.")

    /** 하나의 읽기 거래와 기준 시각을 계정과 멤버십 자격에 적용한다. */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    fun list(subject: UUID, query: String): AudioVoiceList {
        val actor = accounts.require(subject).id
        quota.acquire(actor)
        memberships.requireAudioBenefit(actor, clock.instant().truncatedTo(ChronoUnit.MILLIS))
        return catalog.search(query)
    }
}
