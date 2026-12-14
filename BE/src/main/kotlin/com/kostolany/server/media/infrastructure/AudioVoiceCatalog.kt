package com.kostolany.server.media.infrastructure

import com.fasterxml.jackson.databind.ObjectMapper
import com.kostolany.server.media.application.AudioVoice
import com.kostolany.server.media.application.AudioVoiceList
import com.kostolany.server.media.application.BoundAudioVoice
import com.kostolany.server.media.application.audioDigest
import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.shared.api.RetryHint
import com.kostolany.server.shared.application.EcmaText
import org.springframework.boot.context.properties.bind.BindHandler
import org.springframework.boot.context.properties.bind.Bindable
import org.springframework.boot.context.properties.bind.Binder
import org.springframework.boot.context.properties.bind.handler.NoUnboundElementsBindHandler
import org.springframework.boot.context.properties.source.ConfigurationPropertySources
import org.springframework.core.env.Environment
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Component
import java.security.MessageDigest
import java.text.Normalizer
import java.util.HexFormat
import java.util.Locale

private const val DEFAULT_VOICE_ID = "emma"

/** 검증된 배포 매핑에서 논리 음성의 공개 상태를 계산하는 설정이다. */
internal data class AudioVoiceBinding(val voiceId: String, val bindingId: String, val bindingVersion: String, val supportedLanguages: List<String>)

/** 공개 사전과 검증된 내부 매핑을 같은 불변 값에 유지한다. */
private data class VoiceSnapshot(val catalog: AudioVoiceList, val bindings: Map<String, BoundAudioVoice>)

/** 배포별 매핑과 FE에서 확인한 표시 사전을 하나의 불변 카탈로그로 구성한다. */
@Component
internal class AudioVoiceCatalog(environment: Environment, mapper: ObjectMapper) {
    private val trimWhitespace = Regex("^[${EcmaText.WHITESPACE_CHARACTERS}]+|[${EcmaText.WHITESPACE_CHARACTERS}]+$")
    private val voices = listOf(
        AudioVoice("emma", "Emma", "Female", "FEATURED", "United States", "US"),
        AudioVoice("matthew", "Matthew", "Male", "FEATURED", "United States", "US"),
        AudioVoice("salli", "Salli", "Female", "ENGLISH", "United States", "US"),
        AudioVoice("simon", "Simon", "Male", "ENGLISH", "United States", "US"),
        AudioVoice("lupe", "Lupe", "Female", "ENGLISH", "United States", "US"),
        AudioVoice("miguel", "Miguel", "Male", "ENGLISH", "United States", "US"),
        AudioVoice("diego", "Diego", "Male", "ENGLISH", "United States", "US"),
        AudioVoice("stephanie", "Stephanie", "Female", "ENGLISH", "United Kingdom", "GB"),
        AudioVoice("vicki", "Vicki", "Female", "GERMAN", "Germany", "DE"),
        AudioVoice("hans", "Hans", "Male", "GERMAN", "Germany", "DE"),
        AudioVoice("carla", "Carla", "Female", "ITALIAN", "Italy", "IT"),
        AudioVoice("giorgio", "Giorgio", "Male", "ITALIAN", "Italy", "IT"),
        AudioVoice("seoyeon", "Seoyeon", "Female", "KOREAN", "South Korea", "KR"),
        AudioVoice("camila", "Camila", "Female", "PORTUGUESE", "Brazil", "BR"),
        AudioVoice("ricardo", "Ricardo", "Male", "PORTUGUESE", "Brazil", "BR"),
    )
    private val snapshot = try {
        load(environment, mapper)
    } catch (_: Exception) {
        null
    }

    /** FE와 같은 표시 문자열의 리터럴 부분 일치로 사전 순서를 보존한다. */
    fun search(query: String): AudioVoiceList {
        val catalog = snapshot?.catalog ?: throw ApiFailure(HttpStatus.SERVICE_UNAVAILABLE, "VOICE_CATALOG_UNAVAILABLE", "음성 목록을 확인할 수 없어요.", RetryHint.LATER)
        val normalized = EcmaText.lowercase(Normalizer.normalize(query, Normalizer.Form.NFC).replace(trimWhitespace, ""))
        if (normalized.isEmpty()) return catalog
        return catalog.copy(
            items = catalog.items.filter {
                EcmaText.lowercase("${it.name} ${it.section} ${it.country}").contains(normalized)
            },
        )
    }

    /** 새 준비는 공개 조회에서 확인한 정확한 카탈로그 버전으로만 승인한다. */
    fun binding(voice: String, version: String): BoundAudioVoice {
        val current = snapshot ?: voiceUnavailable()
        if (version != current.catalog.catalogVersion) throw ApiFailure(HttpStatus.CONFLICT, "VOICE_CATALOG_CHANGED", "음성 목록을 다시 확인해 주세요.", RetryHint.RELOAD)
        return current.bindings[voice] ?: voiceUnavailable()
    }

    /** 과거 준비가 같은 불변 내부 식별자로만 합성되도록 확인한다. */
    fun workBinding(key: String): BoundAudioVoice? = snapshot?.bindings?.values?.firstOrNull { it.key == key }

    /** 배포 설정을 한 번 해석하고 검색어와 독립된 전체 사전 지문을 만든다. */
    private fun load(environment: Environment, mapper: ObjectMapper): VoiceSnapshot {
        val binder = Binder(ConfigurationPropertySources.get(environment)) { value ->
            if (value is String) environment.resolveRequiredPlaceholders(value) else value
        }
        val configured = binder.bind(
            "app.media.voice-bindings",
            Bindable.listOf(AudioVoiceBinding::class.java),
            NoUnboundElementsBindHandler(BindHandler.DEFAULT),
        ).orElse(emptyList())
        val bindings = configured.associateBy { it.voiceId }
        require(bindings.size == configured.size && voices.map { it.id }.containsAll(bindings.keys))
        require(configured.map { it.bindingId }.distinct().size == configured.size)
        val items = voices.map { voice ->
            val binding = bindings[voice.id] ?: return@map voice
            require(safeIdentifier(binding.bindingId, 128) && safeIdentifier(binding.bindingVersion, 64))
            val languages = binding.supportedLanguages.map(::languageTag).sorted()
            require(languages.isNotEmpty() && languages.distinct().size == languages.size)
            voice.copy(availability = "ready", supportedLanguages = languages, bindingVersion = binding.bindingVersion)
        }
        val input = mapper.writeValueAsBytes(listOf(DEFAULT_VOICE_ID, items.map { listOf(it, bindings[it.id]?.bindingId) }))
        val version = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(input))
        val catalog = AudioVoiceList(version, DEFAULT_VOICE_ID, items)
        require(mapper.writeValueAsBytes(catalog).size <= 2 * 1024 * 1024)
        val workBindings = items.mapNotNull { item ->
            bindings[item.id]?.let {
                val key = HexFormat.of().formatHex(audioDigest("voice-binding-1", it.bindingId, it.bindingVersion, item.supportedLanguages.joinToString(",")))
                item.id to BoundAudioVoice(it.bindingId, key, item.supportedLanguages)
            }
        }.toMap()
        return VoiceSnapshot(catalog, workBindings)
    }

    /** 내부 구성 누락을 음성 검색 성공과 구분해 반환한다. */
    private fun voiceUnavailable(): Nothing = throw ApiFailure(HttpStatus.SERVICE_UNAVAILABLE, "VOICE_NOT_CONFIGURED", "이 음성을 아직 준비할 수 없어요.", RetryHint.LATER)

    /** 버전과 불변 매핑 키에는 길이가 제한된 ASCII 식별자만 허용한다. */
    private fun safeIdentifier(value: String, maximum: Int): Boolean = value.length in 1..maximum && value.all { it.code in 33..126 }

    /** 발화 언어를 확인할 수 있는 BCP 47 태그만 정규화한다. */
    private fun languageTag(tag: String): String {
        val locale = Locale.Builder().setLanguageTag(tag).build()
        require(locale.language.isNotEmpty())
        return locale.toLanguageTag()
    }
}
