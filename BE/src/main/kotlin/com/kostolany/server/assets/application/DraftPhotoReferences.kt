package com.kostolany.server.assets.application

import com.kostolany.server.assets.infrastructure.AssetPreparationRepository
import com.kostolany.server.assets.infrastructure.PreparationProtection
import com.kostolany.server.assets.infrastructure.ReadingAssetRepository
import com.kostolany.server.shared.api.ApiFailure
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.util.UUID

/** 초안 저장 중 잠근 준비 보호와 확정 시각의 하한을 전달한다. */
class LockedDraftPreparations internal constructor(
    internal val protections: List<PreparationProtection>,
) {
    val timeFloor: Instant = protections.maxOfOrNull { it.updatedAt } ?: Instant.EPOCH
}

/** 작성 영역이 자산 저장소에 직접 접근하지 않고 사진 참조를 확정할 수 있게 한다. */
@Service
class DraftPhotoReferences(private val preparations: AssetPreparationRepository, private val repository: ReadingAssetRepository) {
    /** 카탈로그와 자산을 잠그기 전에 초안에 첨부할 준비 보호를 잠근다. */
    @Transactional(propagation = Propagation.MANDATORY)
    fun lockPreparations(actor: UUID, selected: Set<UUID>): LockedDraftPreparations = LockedDraftPreparations(preparations.lock(actor, selected, "editor").filter { it.active })

    /** 이전 참조와 새 참조의 자산을 UUID 순서로 잠근다. */
    @Transactional(propagation = Propagation.MANDATORY)
    fun lockAssets(ids: Set<UUID>): Map<UUID, ReadingAsset> = repository.read(ids, lock = true).associateBy { it.id }

    /** 문서 참조가 확정되는 거래에서만 준비 보호를 이전한다. */
    @Transactional(propagation = Propagation.MANDATORY)
    fun transfer(locked: LockedDraftPreparations, at: Instant) {
        if (locked.protections.any { it.version == 9007199254740991L }) {
            throw ApiFailure(HttpStatus.CONFLICT, "VERSION_EXHAUSTED", "저장 버전 한도에 도달했어요.")
        }
        preparations.transfer(locked.protections, at)
    }
}
