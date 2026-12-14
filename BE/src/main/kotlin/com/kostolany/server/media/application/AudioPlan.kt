package com.kostolany.server.media.application

import com.kostolany.server.shared.api.ApiFailure
import org.springframework.http.HttpStatus
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.text.BreakIterator
import java.util.BitSet
import java.util.Locale
import java.util.UUID

internal const val AUDIO_PLAN_VERSION = "text-grapheme-1"
internal const val MAX_AUDIO_PARTS = 1024

/** 음원 세대와 순번에 속하는 비공개 조각 객체의 경로를 고정한다. */
internal fun audioPartLocator(resource: UUID, generation: Long, ordinal: Int): String = "audio/$resource/$generation/part-$ordinal.mp3"

/** 합성 API가 한 요청에서 확인한 문자 수와 UTF-8 경계다. */
internal data class AudioInputLimit(val codePoints: Int, val utf8Bytes: Int) {
    /** 빈 구간을 만들 수 있는 공급자 한도를 거절한다. */
    init {
        require(codePoints > 0 && utf8Bytes > 0)
    }
}

/** UTF-16 구간과 불변 입력 지문을 저장할 조각이다. */
internal data class AudioSlice(val start: Int, val end: Int, val hash: ByteArray)

/** 동일 표현의 추출 원문과 계획 버전을 결속하는 지문을 만든다. */
internal fun audioDigest(vararg text: String): ByteArray = MessageDigest.getInstance("SHA-256").run {
    for (part in text) {
        val bytes = part.toByteArray(Charsets.UTF_8)
        update(bytes.size.toString().toByteArray(Charsets.US_ASCII))
        update(0.toByte())
        update(bytes)
    }
    digest()
}

/** 문단과 문장을 우선하고 불가피하면 grapheme 경계에서 전체 본문을 나눈다. */
internal fun audioSlices(text: String, binding: String, limit: AudioInputLimit): List<AudioSlice> {
    if (text.isBlank() || !StandardCharsets.UTF_8.newEncoder().canEncode(text)) unsupportedAudio()
    val sentenceEnds = BitSet(text.length + 1)
    val sentences = BreakIterator.getSentenceInstance(Locale.ROOT).apply { setText(text) }
    var boundary = sentences.next()
    while (boundary != BreakIterator.DONE) {
        sentenceEnds.set(boundary)
        boundary = sentences.next()
    }
    val ends = Regex("\\X").findAll(text).map { it.range.last + 1 }.toList()
    val slices = mutableListOf<AudioSlice>()
    var cursor = 0
    var start = 0
    while (cursor < ends.size) {
        if (slices.size == MAX_AUDIO_PARTS) unsupportedAudio()
        var scan = cursor
        var points = 0
        var bytes = 0
        var paragraph = -1
        var sentence = -1
        while (scan < ends.size) {
            val end = ends[scan]
            val begin = if (scan == cursor) start else ends[scan - 1]
            points += text.codePointCount(begin, end)
            bytes += text.substring(begin, end).toByteArray(Charsets.UTF_8).size
            if (points > limit.codePoints || bytes > limit.utf8Bytes) break
            if (end >= 2 && text[end - 1] == '\n' && text[end - 2] == '\n') paragraph = scan
            if (sentenceEnds[end]) sentence = scan
            scan++
        }
        if (scan == cursor) unsupportedAudio()
        val selected = when {
            scan == ends.size -> scan - 1
            paragraph >= cursor -> paragraph
            sentence >= cursor -> sentence
            else -> scan - 1
        }
        val end = ends[selected]
        slices += AudioSlice(start, end, audioDigest(AUDIO_PLAN_VERSION, binding, text.substring(start, end)))
        start = end
        cursor = selected + 1
    }
    return slices
}

/** 공급자 한도 안에서 전체 입력을 표현할 수 없으면 명시적으로 거절한다. */
internal fun unsupportedAudio(): Nothing = throw ApiFailure(HttpStatus.UNPROCESSABLE_ENTITY, "AUDIO_INPUT_UNSUPPORTED", "이 본문을 선택한 음성으로 읽을 수 없어요.")
