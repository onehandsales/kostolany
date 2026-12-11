package com.kostolany.server.assets.application

import com.kostolany.server.assets.infrastructure.AssetPreparationRepository
import com.kostolany.server.assets.infrastructure.PreparationProtection
import com.kostolany.server.assets.infrastructure.ProfileAssetRepository
import com.kostolany.server.shared.api.ApiFailure
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.util.UUID

/** account가 파일 내부 객체를 소비하지 않고 동일 거래에서 보호를 이전하도록 한다. */
class LockedProfilePhoto internal constructor(internal val preparation: PreparationProtection?) {
    val timeFloor: Instant = preparation?.updatedAt ?: Instant.EPOCH
}

/** 프로필 소유자가 이미 시작한 transaction에만 참여하는 최소 공개 파일 계약이다. */
@Service
class ProfilePhotoReferences(private val repository: ProfileAssetRepository, private val preparations: AssetPreparationRepository) {
    /** 부모 프로필 뒤에 준비와 정렬된 asset을 잠그고 새 참조 가능성을 검증한다. */
    @Transactional(propagation = Propagation.MANDATORY)
    fun lock(actor: UUID, previous: UUID?, selected: UUID?): LockedProfilePhoto {
        val preparation = selected?.let { preparations.lock(actor, setOf(it), "profile").singleOrNull() }
        if (!repository.lockAssets(actor, previous, selected)) throw ApiFailure(HttpStatus.CONFLICT, "ASSET_NOT_ATTACHABLE", "이 사진은 연결할 수 없어요.")
        if (preparation?.active == true && preparation.version == 9007199254740991L) throw ApiFailure(HttpStatus.CONFLICT, "VERSION_EXHAUSTED", "저장 버전 한도에 도달했어요.")
        return LockedProfilePhoto(preparation)
    }

    /** 프로필 원본 갱신과 같은 시각으로 준비 보호를 넘기며 별도 파일 삭제는 실행하지 않는다. */
    @Transactional(propagation = Propagation.MANDATORY)
    fun transfer(locked: LockedProfilePhoto, at: Instant) {
        preparations.transfer(listOfNotNull(locked.preparation?.takeIf { it.active }), at)
    }
}
