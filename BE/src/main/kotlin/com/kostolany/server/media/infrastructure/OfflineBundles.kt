package com.kostolany.server.media.infrastructure

import com.kostolany.server.media.application.DownloadAsset
import com.kostolany.server.media.application.OFFLINE_SAFE_INTEGER
import com.kostolany.server.media.application.offlineHashPattern
import com.kostolany.server.media.application.unavailableDownloadAssets
import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.stereotype.Component

/** 검증한 앱 배포 파일의 동일 바이트를 확인할 메타데이터다. */
data class OfflineBundleFile(val key: String, val byteLength: Long, val sha256: String, val mimeType: String)

/** 운영 파일과 별개로 명시적으로 검증한 앱 bundle 배포 목록을 받는다. */
@ConfigurationProperties("app.offline-bundles", ignoreUnknownFields = false)
class OfflineBundleProperties(val version: Long? = null, val files: List<OfflineBundleFile> = emptyList()) {
    /** 배포 버전·중복 키·파일 크기·해시를 초기화 시 확인한다. */
    init {
        require(version == null || version in 1..OFFLINE_SAFE_INTEGER) { "app.offline-bundles.version invalid" }
        require(files.isEmpty() || version != null) { "app.offline-bundles.version required" }
        require(
            files.map { it.key }.distinct().size == files.size && files.all {
                it.key.matches(Regex("[A-Za-z0-9_./-]{1,256}")) && !it.key.contains("..") &&
                    it.byteLength in 1..OFFLINE_SAFE_INTEGER && offlineHashPattern.matches(it.sha256) &&
                    it.mimeType in setOf("image/jpeg", "image/png", "image/webp", "image/gif", "image/svg+xml", "image/avif")
            },
        ) { "app.offline-bundles.files invalid" }
    }
}

/** 확인된 배포 식별자만 응답에 넣으며 로컬 경로나 주소를 제공하지 않는다. */
@Component
internal class OfflineBundles(private val properties: OfflineBundleProperties) {
    private val files = properties.files.associateBy { it.key }

    /** 검증 자료가 없는 파일을 생략하거나 가짜 메타데이터로 대체하지 않는다. */
    fun asset(key: String): DownloadAsset {
        val file = files[key] ?: unavailableDownloadAssets()
        return DownloadAsset(null, key, checkNotNull(properties.version), "bundle", file.byteLength, file.sha256, file.mimeType, null, "eligible", null)
    }
}
