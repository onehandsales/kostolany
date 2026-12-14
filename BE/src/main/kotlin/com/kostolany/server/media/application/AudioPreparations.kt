package com.kostolany.server.media.application

import com.kostolany.server.account.application.AccountAccess
import com.kostolany.server.assets.application.PrivateAudioStorage
import com.kostolany.server.media.infrastructure.AudioRepository
import com.kostolany.server.media.infrastructure.AudioVoiceCatalog
import com.kostolany.server.media.infrastructure.StoredAudio
import com.kostolany.server.media.infrastructure.StoredAudioPreparation
import com.kostolany.server.membership.application.MembershipReads
import com.kostolany.server.membership.application.membershipDatabase
import com.kostolany.server.reading.application.ReadingQueries
import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.shared.api.RetryHint
import com.kostolany.server.shared.application.AccountMinuteQuota
import com.kostolany.server.shared.application.database
import org.springframework.beans.factory.ObjectProvider
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.TransactionDefinition
import org.springframework.transaction.support.TransactionTemplate
import java.time.Clock
import java.time.Instant
import java.util.HexFormat
import java.util.UUID

/** 기기가 확인한 본문 표현과 음성 버전에 대한 명시적 준비 명령이다. */
internal data class PrepareAudio(val operationId: UUID, val storyId: UUID, val contentVersion: String, val voiceId: String, val voiceCatalogVersion: String)

/** 검증 완료한 단일 세대의 파일을 현재 요청에만 전달한다. */
internal data class AudioDelivery(val id: UUID, val generation: Long, val durationMs: Long, val byteLength: Long, val sha256: String, val mimeType: String, val streamUrl: String, val expiresAt: Instant)

/** 소유자의 준비 상태와 현재 발급한 재생 권한을 담는다. */
internal data class AudioPreparationView(
    val preparationId: UUID,
    val userId: UUID,
    val storyId: UUID,
    val contentVersion: String,
    val voiceId: String,
    val version: Long,
    val status: String,
    val resource: AudioDelivery?,
    val errorCode: String?,
    val nextPollAfterSeconds: Int?,
)

/** 첫 비동기 접수와 동일 결과 재확인을 구분한다. */
internal data class AudioPreparationResult(val accepted: Boolean, val result: AudioPreparationView)

/** 거래 내 현재 준비 상태와 서명 승인 범위다. */
private data class AudioAccess(val preparation: StoredAudioPreparation, val status: String, val deadline: Instant?) {
    /** 권한이 유효한 경우에만 완전한 파일의 메타데이터와 주소를 조합한다. */
    fun view(delivery: AudioDelivery? = null): AudioPreparationView = AudioPreparationView(
        preparation.id, preparation.actor, preparation.story, "cv1:${preparation.revision}:${preparation.representation}", preparation.voice, preparation.version,
        status, delivery, if (status == "unavailable") "AUDIO_RESOURCE_UNAVAILABLE" else preparation.resource?.error,
        if (status in setOf("preparing", "unknown")) 2 else null,
    )
}

/** 명시적 접수와 읽기 승인 사이에서 음원 권한과 업무 거래를 조율한다. */
@Service
internal class AudioPreparations(
    private val accounts: AccountAccess,
    private val memberships: MembershipReads,
    private val reading: ReadingQueries,
    private val catalog: AudioVoiceCatalog,
    private val repository: AudioRepository,
    private val storage: PrivateAudioStorage,
    private val providers: ObjectProvider<AudioSynthesizer>,
    private val codec: AudioCodec,
    private val clock: Clock,
    manager: PlatformTransactionManager,
) {
    private val write = TransactionTemplate(manager)
    private val read = TransactionTemplate(manager).apply {
        isReadOnly = true
        isolationLevel = TransactionDefinition.ISOLATION_REPEATABLE_READ
    }
    private val prepareQuota = AccountMinuteQuota(clock, 20, "잠시 후 다시 준비해 주세요.")
    private val readQuota = AccountMinuteQuota(clock, 120, "잠시 후 다시 조회해 주세요.")

    /** 접수를 먼저 커밋하고 재사용 가능한 파일만 거래 밖에서 서명한다. */
    fun prepare(subject: UUID, input: PrepareAudio): AudioPreparationResult {
        var counted = false
        val accepted = database(true) {
            checkNotNull(
                write.execute {
                    val actor = accounts.require(subject, lock = true).id
                    if (!counted) {
                        prepareQuota.acquire(actor)
                        counted = true
                    }
                    admit(actor, input)
                },
            )
        }
        return AudioPreparationResult(accepted, deliver(subject, input.operationId, false))
    }

    /** 조회는 임대와 보호의 갱신, 새 합성 접수를 만들지 않는다. */
    fun status(subject: UUID, id: UUID): AudioPreparationView = deliver(subject, id, true)

    /** 현재 접근을 잠금 순서에서 확인하고 같은 의도의 기존 준비를 보존한다. */
    private fun admit(actor: UUID, input: PrepareAudio): Boolean {
        val now = Instant.ofEpochMilli(clock.millis())
        memberships.requireAudioBenefit(actor, now, lock = true)
        val revision = reading.audioRevision(actor, input.storyId, lock = true)
        val fingerprint = audioDigest(actor.toString(), input.storyId.toString(), input.contentVersion, input.voiceId, input.voiceCatalogVersion)
        repository.preparation(input.operationId, actor)?.let {
            if (!it.fingerprint.contentEquals(fingerprint)) conflictAudio()
            return false
        }
        val representation = input.contentVersion.substringAfterLast(':')
        if (input.contentVersion != "cv1:$revision:$representation") audioContentChanged()
        val voice = catalog.binding(input.voiceId, input.voiceCatalogVersion)
        val text = reading.audioText(input.storyId, revision, representation) ?: audioContentChanged()
        val provider = providers.getIfAvailable() ?: audioNotConfigured()
        if (!storage.audioConfigured || !codec.configured) audioNotConfigured()
        val slices = audioSlices(text, voice.key, provider.limit(voice, text) ?: unsupportedAudio())
        val digest = planDigest(text, voice.key, slices.map { it.end })
        val (existing, created) = repository.ensureResource(
            UUID.randomUUID(), input.storyId, revision, representation, digest,
            voice.key, AUDIO_PLAN_VERSION, slices.size, text.length, now,
        )
        val audio = if (existing.state == "deleted") {
            if (existing.generation >= 9007199254740991) throw ApiFailure(HttpStatus.CONFLICT, "VERSION_EXHAUSTED", "음원 세대의 한도에 도달했어요.")
            repository.restartDeleted(existing, now)
        } else {
            existing
        }
        if (created || audio.generation != existing.generation) repository.insertParts(audio, slices, now)
        if (!repository.insertPreparation(input.operationId, actor, audio, input.voiceId, input.voiceCatalogVersion, fingerprint, now)) conflictAudio()
        if (audio.state !in setOf("deleting", "deleted")) repository.protect(audio, now)
        return audio.state == "preparing" || audio.state == "unknown"
    }

    /** 같은 세대와 현재 권한을 서명 전후 각각 검사한다. */
    private fun deliver(subject: UUID, id: UUID, count: Boolean): AudioPreparationView {
        var counted = !count
        val initial = current(subject, id) { actor ->
            if (!counted) {
                readQuota.acquire(actor)
                counted = true
            }
        }
        if (initial.status != "ready") return initial.view()
        val audio = checkNotNull(initial.preparation.resource)
        val capability = try {
            storage.signAudio(checkNotNull(audio.key), checkNotNull(initial.deadline))
        } catch (_: Exception) {
            throw ApiFailure(HttpStatus.SERVICE_UNAVAILABLE, "PROVIDER_UNAVAILABLE", "음원 재생 권한을 발급할 수 없어요.", RetryHint.LATER)
        }
        val latest = current(subject, id) {}
        if (latest.status != "ready") return latest.view()
        val rechecked = checkNotNull(latest.preparation.resource)
        if (capability == null || !sameAudioFile(audio, rechecked)) return latest.copy(status = "unavailable").view()
        val expires = checkNotNull(capability.expiresAt)
        if (expires > checkNotNull(latest.deadline) || expires <= clock.instant()) return latest.copy(status = "unavailable").view()
        val file = checkNotNull(audio.file)
        return latest.view(AudioDelivery(audio.id, audio.generation, file.durationMs, file.bytes, HexFormat.of().formatHex(file.sha256), "audio/mpeg", capability.url, expires))
    }

    /** 업무 데이터를 갱신하지 않고 소유권, 자격, 원본 및 기술 보호를 확인한다. */
    private fun current(subject: UUID, id: UUID, quota: (UUID) -> Unit): AudioAccess = membershipDatabase {
        checkNotNull(
            read.execute {
                val actor = accounts.require(subject).id
                quota(actor)
                val stored = repository.preparation(id, actor) ?: throw ApiFailure(HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND", "준비 자료를 찾을 수 없어요.")
                val now = clock.instant()
                val benefitUntil = memberships.requireAudioBenefit(actor, now)
                val currentRevision = reading.audioRevision(actor, stored.story)
                val audio = stored.resource
                val deadline = audio?.protectedUntil?.let { minOf(it, benefitUntil) }
                val sameObject = audio?.file?.let { audio.key == finalAudioKey(audio, it) } == true
                val state = if (stored.revision != currentRevision || audio == null || audio.generation != stored.resourceGeneration ||
                    audio.state in setOf("deleted", "deleting") || deadline == null || deadline <= now || (audio.state == "ready" && !sameObject)
                ) {
                    "unavailable"
                } else {
                    audio.state
                }
                AudioAccess(stored, state, deadline)
            },
        )
    }
}

/** 표준화한 입력 전체, 경계 규칙 및 조각 끝 위치를 함께 결속한다. */
internal fun planDigest(text: String, binding: String, ends: List<Int>): ByteArray = audioDigest(AUDIO_PLAN_VERSION, binding, ends.joinToString(","), text)

/** 준비 세대와 검증 해시로 유일한 최종 파일 키를 계산한다. */
internal fun finalAudioKey(audio: StoredAudio, file: VerifiedAudio): String = "audio/${audio.id}/${audio.generation}/${HexFormat.of().formatHex(file.sha256)}.mp3"

/** 같은 generation과 검증한 객체의 증거에 대해서만 기존 서명을 반환한다. */
private fun sameAudioFile(first: StoredAudio, second: StoredAudio): Boolean = first.id == second.id && first.generation == second.generation && first.key == second.key && first.file?.sha256.contentEquals(second.file?.sha256)

/** 같은 명령 키에 다른 의도를 저장하지 않는다. */
private fun conflictAudio(): Nothing = throw ApiFailure(HttpStatus.CONFLICT, "OPERATION_CONFLICT", "같은 요청 식별자로 다른 음원을 준비할 수 없어요.")

/** 현재 본문과 다른 표현을 새 음원 준비에 사용하지 않는다. */
private fun audioContentChanged(): Nothing = throw ApiFailure(HttpStatus.CONFLICT, "CONTENT_CHANGED", "본문을 다시 확인해 주세요.", RetryHint.RELOAD)

/** 실제로 연결된 합성·파일 경계가 없으면 접수 또는 청구를 시작하지 않는다. */
private fun audioNotConfigured(): Nothing = throw ApiFailure(HttpStatus.SERVICE_UNAVAILABLE, "VOICE_NOT_CONFIGURED", "이 음성을 아직 준비할 수 없어요.", RetryHint.LATER)
