package com.kostolany.server.media.application

import com.kostolany.server.assets.application.PrivateAudioStorage
import com.kostolany.server.media.infrastructure.AudioClaim
import com.kostolany.server.media.infrastructure.AudioRepository
import com.kostolany.server.media.infrastructure.AudioVoiceCatalog
import com.kostolany.server.media.infrastructure.StoredAudioPart
import com.kostolany.server.membership.application.MembershipReads
import com.kostolany.server.reading.application.ReadingQueries
import com.kostolany.server.shared.api.ApiFailure
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.ObjectProvider
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.context.annotation.Configuration
import org.springframework.http.HttpStatus
import org.springframework.scheduling.annotation.EnableScheduling
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.TransactionDefinition
import org.springframework.transaction.support.TransactionTemplate
import java.time.Clock
import java.time.Instant
import java.util.UUID

private const val AUDIO_RECOVERY_PASSES = 40

/** 다른 worker나 세대에 의해 잃은 작업 권한은 정상적인 조기 종료다. */
private class StaleAudioClaim : RuntimeException()

/** 이미 승인된 자원만 읽고 유료 전송 상태와 검증 결과를 짧은 거래에서 확정한다. */
@Component
internal class AudioWorker(
    private val repository: AudioRepository,
    private val memberships: MembershipReads,
    private val reading: ReadingQueries,
    private val catalog: AudioVoiceCatalog,
    private val providers: ObjectProvider<AudioSynthesizer>,
    private val codec: AudioCodec,
    private val storage: PrivateAudioStorage,
    private val clock: Clock,
    manager: PlatformTransactionManager,
) {
    private val write = TransactionTemplate(manager)
    private val read = TransactionTemplate(manager).apply {
        isReadOnly = true
        isolationLevel = TransactionDefinition.ISOLATION_REPEATABLE_READ
    }
    private val log = LoggerFactory.getLogger(javaClass)

    /** 하나의 현재 작업을 찾아 요청을 다시 시작하지 않는 안전한 단계만 진행한다. */
    fun runOne() {
        val provider = providers.getIfAvailable() ?: return
        if (!codec.configured || !storage.audioConfigured) return
        val claim = write.execute { repository.claim(Instant.ofEpochMilli(clock.millis()), UUID.randomUUID()) } ?: return
        try {
            when {
                claim.audio.protectedUntil?.isAfter(clock.instant()) != true -> defer(claim, null)
                !currentlyAllowed(claim) -> defer(claim, 300)
                else -> process(claim, provider)
            }
        } catch (_: StaleAudioClaim) {
            // 만료한 작업자는 어떤 결과도 덮어쓰지 않는다.
        } catch (_: InvalidAudio) {
            finish(claim, "failed", "AUDIO_FILE_INVALID", null)
        } catch (_: Exception) {
            log.warn("Audio work delayed; resource={} generation={}", claim.audio.id, claim.audio.generation)
            // sending 단계의 외부 접수 여부를 바꾸지 않고 현재 결과만 나중에 확인한다.
            if (recoveryExhausted(claim)) {
                finish(claim, "unknown", "AUDIO_RESULT_UNKNOWN", null)
            } else {
                finish(claim, claim.audio.state, claim.audio.error, 15)
            }
        }
    }

    /** 현재 권한이 있는 신청자 한 명 이상과 동일한 본문 원본이 있을 때만 작업을 계속한다. */
    private fun currentlyAllowed(claim: AudioClaim): Boolean = read.execute {
        val now = clock.instant()
        repository.requesters(claim.audio).any { actor ->
            try {
                memberships.audioBenefitUntil(actor, now) != null &&
                    reading.audioRevision(actor, claim.audio.story) == claim.audio.revision
            } catch (failure: ApiFailure) {
                if (failure.status != HttpStatus.FORBIDDEN && failure.status != HttpStatus.NOT_FOUND) throw failure
                false
            }
        }
    } == true

    /** 본문과 저장된 구간을 다시 대조하고 다음 조각 또는 최종 객체를 처리한다. */
    private fun process(claim: AudioClaim, provider: AudioSynthesizer) {
        val audio = claim.audio
        val text = read.execute { reading.audioText(audio.story, audio.revision, audio.representation) } ?: throw InvalidAudio()
        val parts = read.execute { repository.parts(audio) }.orEmpty()
        validatePlan(claim, text, parts)
        val next = parts.firstOrNull { it.state != "ready" }
        if (next == null) {
            complete(claim, parts)
        } else {
            processPart(claim, next, text, parts, provider)
        }
    }

    /** 조각의 연속 구간과 정확한 부분 지문을 다시 검증한다. */
    private fun validatePlan(claim: AudioClaim, text: String, parts: List<StoredAudioPart>) {
        val audio = claim.audio
        if (audio.planVersion != AUDIO_PLAN_VERSION || parts.size != audio.count || text.length != audio.length ||
            !audio.digest.contentEquals(planDigest(text, audio.binding, parts.map { it.end }))
        ) {
            throw InvalidAudio()
        }
        var cursor = 0
        for ((ordinal, part) in parts.withIndex()) {
            if (part.ordinal != ordinal || part.start != cursor || part.end !in (cursor + 1)..text.length ||
                part.locator != audioPartLocator(audio.id, audio.generation, ordinal) ||
                !part.hash.contentEquals(audioDigest(AUDIO_PLAN_VERSION, audio.binding, text.substring(part.start, part.end)))
            ) {
                throw InvalidAudio()
            }
            cursor = part.end
        }
        if (cursor != text.length) throw InvalidAudio()
    }

    /** sending 또는 unknown 조각에서 기존 작업이나 객체만 확인한다. */
    private fun processPart(claim: AudioClaim, part: StoredAudioPart, text: String, parts: List<StoredAudioPart>, provider: AudioSynthesizer) {
        val result = when (part.state) {
            "pending" -> {
                val binding = catalog.workBinding(claim.audio.binding)
                val limit = binding?.let { provider.limit(it, text) }
                if (binding == null || limit == null) {
                    defer(claim, 300)
                    return
                }
                if (parts.any { text.codePointCount(it.start, it.end) > limit.codePoints || text.substring(it.start, it.end).toByteArray(Charsets.UTF_8).size > limit.utf8Bytes }) {
                    transition(claim, part, "failed", "failed", null, error = "AUDIO_INPUT_UNSUPPORTED")
                    return
                }
                owned(claim) { now -> repository.startPart(claim, part, now) }
                if (!currentlyAllowed(claim)) {
                    transition(claim, part, "pending", "preparing", 300)
                    return
                }
                renew(claim)
                try {
                    provider.start(binding.id, text.substring(part.start, part.end), part.locator)
                } catch (_: Exception) {
                    AudioSynthesis.Uncertain
                }
            }
            "sending", "unknown" -> {
                val existing = storage.audioBytes(part.locator)
                if (existing == null) provider.inspect(part.task, part.locator) else AudioSynthesis.Output(existing)
            }
            else -> AudioSynthesis.Failed
        }
        when (result) {
            is AudioSynthesis.Accepted -> {
                if (result.taskId.length !in 1..255 || result.taskId.any { it.code !in 33..126 } ||
                    (part.task != null && part.task != result.taskId)
                ) {
                    unknown(claim, part)
                } else if (recoveryExhausted(claim)) {
                    unknown(claim, part, result.taskId)
                } else {
                    transition(claim, part, "sending", "preparing", 2, result.taskId)
                }
            }
            is AudioSynthesis.Output -> storePart(claim, part, result.bytes)
            AudioSynthesis.Uncertain -> unknown(claim, part)
            AudioSynthesis.NotSent -> {
                if (part.state != "pending") {
                    unknown(claim, part)
                } else if (part.attempts >= 2) {
                    transition(claim, part, "failed", "failed", null, error = "AUDIO_SYNTHESIS_UNAVAILABLE")
                } else {
                    transition(claim, part, "pending", "preparing", 2)
                }
            }
            AudioSynthesis.Failed -> transition(claim, part, "failed", "failed", null, error = "AUDIO_SYNTHESIS_FAILED")
        }
    }

    /** 불명 결과의 재확인은 새 공급자 POST와 분리하며 오래 미확정이면 운영 로그를 남긴다. */
    private fun unknown(claim: AudioClaim, part: StoredAudioPart, task: String? = null) {
        val stop = recoveryExhausted(claim)
        if (stop) log.warn("Audio synthesis remains unknown; resource={} generation={} part={}", claim.audio.id, claim.audio.generation, part.ordinal)
        transition(claim, part, "unknown", "unknown", if (stop) null else 15, task, "AUDIO_RESULT_UNKNOWN")
    }

    /** 이번 회차를 포함해 현재 조각이나 완성 파일에서 진전 없이 반복한 작업 예산을 제한한다. */
    private fun recoveryExhausted(claim: AudioClaim): Boolean = claim.audio.attempts >= AUDIO_RECOVERY_PASSES - 1

    /** 실제 디코딩을 마친 조각만 불변 객체와 검증 증거를 결속한다. */
    private fun storePart(claim: AudioClaim, part: StoredAudioPart, bytes: ByteArray) {
        val file = codec.inspect(bytes)
        renew(claim)
        storeExact(part.locator, bytes)
        owned(claim) { now ->
            repository.finishPart(claim, part, "ready", now, file = file)
            repository.finish(claim, "preparing", now, now, null, attempts = 0)
        }
    }

    /** 완성 파일의 기존 예약부터 복구하여 업로드 직후 실패가 재합성을 유발하지 않게 한다. */
    private fun complete(claim: AudioClaim, parts: List<StoredAudioPart>) {
        val audio = claim.audio
        if (audio.key != null && audio.key != finalAudioKey(audio, checkNotNull(audio.file))) throw InvalidAudio()
        val existing = audio.key?.let(storage::audioBytes)
        if (existing != null) {
            verifyFile(checkNotNull(audio.file), existing)
        } else {
            val assembled = codec.assemble(
                parts.asSequence().map { part ->
                    renew(claim)
                    val bytes = storage.audioBytes(part.locator) ?: throw InvalidAudio()
                    verifyFile(checkNotNull(part.file), bytes)
                    bytes
                },
            )
            renew(claim)
            val file = codec.inspect(assembled)
            val key = audio.key ?: finalAudioKey(audio, file)
            if (audio.key == null) {
                owned(claim) { now -> repository.reserve(claim, key, file, now) }
            } else {
                verifyFile(checkNotNull(audio.file), assembled)
            }
            renew(claim)
            storeExact(key, assembled)
        }
        if (currentlyAllowed(claim)) {
            finish(claim, "ready", null, null)
        } else {
            defer(claim, 300)
        }
    }

    /** 같은 경로에 기록된 기존 파일의 실제 내용이 같을 때만 재사용한다. */
    private fun storeExact(key: String, bytes: ByteArray) {
        if (!storage.createAudio(key, bytes)) {
            if (!bytes.contentEquals(storage.audioBytes(key))) throw InvalidAudio()
        }
    }

    /** 검증 완료한 길이와 해시가 이후 다시 읽은 바이트에 일치하는지 확인한다. */
    private fun verifyFile(expected: VerifiedAudio, bytes: ByteArray) {
        val sha = java.security.MessageDigest.getInstance("SHA-256").digest(bytes)
        if (expected.bytes != bytes.size.toLong() || !expected.sha256.contentEquals(sha)) throw InvalidAudio()
    }

    /** 조각과 부모의 상태를 동일 커밋으로 반영한다. */
    private fun transition(claim: AudioClaim, part: StoredAudioPart, state: String, parent: String, delay: Long?, task: String? = null, error: String? = null) = owned(claim) { now ->
        repository.finishPart(claim, part, state, now, task)
        repository.finish(claim, parent, now, delay?.let(now::plusSeconds), error)
    }

    /** 현재 권한이나 배포 조건을 기다리는 회차에는 공급자 확인 예산을 차감하지 않는다. */
    private fun defer(claim: AudioClaim, delay: Long?) = owned(claim) { now ->
        repository.finish(claim, claim.audio.state, now, delay?.let(now::plusSeconds), claim.audio.error, claim.audio.attempts)
    }

    /** 현재 소유자만 다음 시도 시각 또는 종결을 기록한다. */
    private fun finish(claim: AudioClaim, state: String, error: String?, delay: Long?) {
        try {
            owned(claim) { now -> repository.finish(claim, state, now, delay?.let(now::plusSeconds), error) }
        } catch (_: StaleAudioClaim) {
            // 끝난 세대나 다른 소유자에는 반영하지 않는다.
        }
    }

    /** 장시간의 다음 파일 작업 전에 작업 권한을 갱신한다. */
    private fun renew(claim: AudioClaim) = owned(claim) { repository.renew(claim) }

    /** 부모의 실제 DB 토큰, 세대, 기한을 확인한 짧은 거래에서만 쓴다. */
    private fun owned(claim: AudioClaim, action: (Instant) -> Unit) {
        write.executeWithoutResult {
            val now = Instant.ofEpochMilli(clock.millis())
            if (!repository.owns(claim)) throw StaleAudioClaim()
            action(now)
        }
    }
}

/** 공급자와 파일 경계를 구성한 배포에서만 주기적으로 준비 원본을 재발견한다. */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
@ConditionalOnProperty("app.media.audio-worker-enabled", havingValue = "true")
internal class AudioWorkerSchedule(private val worker: AudioWorker) {
    /** 한 회차의 실패는 다음 예약 회차와 독립적이다. */
    @Scheduled(fixedDelayString = "\${app.media.audio-worker-interval-ms:1000}")
    fun process() = worker.runOne()
}
