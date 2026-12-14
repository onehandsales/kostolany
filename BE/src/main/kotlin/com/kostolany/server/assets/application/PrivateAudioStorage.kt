package com.kostolany.server.assets.application

import java.time.Instant

/** 별도 비공개 음원 버킷의 최대 단일 객체 크기다. */
const val PRIVATE_AUDIO_BYTES = 32 * 1024 * 1024

/** media가 서버 생성 음원 객체만 읽고 쓰는 공개 Storage 경계다. */
interface PrivateAudioStorage {
    val audioConfigured: Boolean

    /** 존재하는 객체의 바이트를 크기 상한 안에서 가져온다. */
    fun audioBytes(path: String): ByteArray?

    /** 기존 객체에는 덮어쓰지 않고 충돌 여부를 제공한다. */
    fun createAudio(path: String, bytes: ByteArray): Boolean

    /** 기한 안에서 한 음원만 서명하고 객체가 실제로 없으면 null을 반환한다. */
    fun signAudio(path: String, deadline: Instant): AssetReadCapability?
}
