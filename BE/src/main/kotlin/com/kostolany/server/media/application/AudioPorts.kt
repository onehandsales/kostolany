package com.kostolany.server.media.application

/** 버전이 고정된 논리 음성의 실제 작업 경계에 쓰이는 배포 설정이다. */
internal data class BoundAudioVoice(val id: String, val key: String, val languages: List<String>)

/** 외부 작업에서 확인할 수 있는 사실만 반환한다. */
internal sealed interface AudioSynthesis {
    /** 공급자가 접수를 인정하고 확인 키를 반환했다. */
    data class Accepted(val taskId: String) : AudioSynthesis

    /** 지정한 작업이나 예약 출력에 해당하는 MPEG 후보 바이트다. */
    data class Output(val bytes: ByteArray) : AudioSynthesis

    /** 전송 또는 완료 여부가 아직 확정되지 않았다. */
    data object Uncertain : AudioSynthesis

    /** 공급자가 작업을 접수하지 않았음이 확인됐다. */
    data object NotSent : AudioSynthesis

    /** 해당 작업의 실패가 확인됐으며 결과를 사용할 수 없다. */
    data object Failed : AudioSynthesis
}

/** 사용 승인과 한도가 확인된 배포 공급자가 구현할 유료 합성과 무과금 확인 경계다. */
internal interface AudioSynthesizer {
    /** 외부 I/O 없이 검증된 배포 설정과 입력만으로 언어 및 합성 한도를 판정한다. */
    fun limit(binding: BoundAudioVoice, text: String): AudioInputLimit?

    /** 호출 전에 해당 세대의 예약 위치와 전송 상태가 영속화되어 있어야 한다. */
    fun start(binding: String, text: String, outputLocator: String): AudioSynthesis

    /** 작업 식별자나 예약 경로에서만 읽으며 새로운 합성을 실행하지 않는다. */
    fun inspect(taskId: String?, outputLocator: String): AudioSynthesis
}

/** 최종 파일을 검증한 실제 길이와 내용 지문이다. */
internal data class VerifiedAudio(val durationMs: Long, val bytes: Long, val sha256: ByteArray)

/** 실제 MPEG 디코딩과 전체 순서의 재인코딩을 담당한다. */
internal interface AudioCodec {
    val configured: Boolean

    /** 공급자 보고값과 분리해 파일 내용을 실제로 디코딩한다. */
    fun inspect(bytes: ByteArray): VerifiedAudio

    /** 검증된 조각을 순차적으로 디코딩해 완성 MP3로 다시 인코딩한다. */
    fun assemble(parts: Sequence<ByteArray>): ByteArray
}

/** 파싱이나 실제 디코딩에 실패한 음원은 공개하지 않는다. */
internal class InvalidAudio : RuntimeException("Audio could not be verified")
