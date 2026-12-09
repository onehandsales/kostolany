package com.kostolany.server.assets.application
import com.kostolany.server.assets.infrastructure.ReadingAssetRepository
import org.springframework.stereotype.Service
import java.util.UUID
/** 파일 전송 없이 현재 검증된 사진 metadata만 조회한다. */
data class ReadingAsset(val id: UUID, val uploaderId: UUID, val purpose: String, val state: String, val width: Int, val height: Int, val description: String, val version: Long, val origin: String, val credit: String)

/** 콘텐츠가 검증한 참조와 별개로 파일 소유 모듈의 현재 상태를 제공한다. */
@Service
class ReadingAssets(private val repository: ReadingAssetRepository) {
    /** 여러 사진을 한 조회로 읽으며 없는 파일을 가짜 ready 자료로 대체하지 않는다. */
    fun read(ids: Set<UUID>): Map<UUID, ReadingAsset> = repository.read(ids).associateBy { it.id }
}
