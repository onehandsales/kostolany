package com.kostolany.server.analytics.infrastructure

import com.kostolany.server.analytics.application.MAX_READER_CONTEXT_BYTES
import com.kostolany.server.analytics.application.MeasurementAdmission
import com.kostolany.server.analytics.application.MeasurementIntakePolicy
import com.kostolany.server.reading.application.ReadingMeasurementContext
import com.kostolany.server.reading.application.StoryRead
import com.kostolany.server.shared.application.VerifiedIdentity
import com.kostolany.server.shared.infrastructure.HmacTokens
import org.springframework.beans.factory.ObjectProvider
import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.stereotype.Component
import java.security.MessageDigest
import java.time.Clock
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.Base64
import java.util.HexFormat
import java.util.UUID
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/** 서명 키와 독자 범위 키를 독립적으로 제공하며 값 없는 제품 구성에서 발급하지 않는다. */
@ConfigurationProperties("app.measurement", ignoreUnknownFields = false)
class MeasurementKeyProperties(val signingKey: String? = null, val scopeKey: String? = null)

/** 서명한 본문·정책·시각·독자와 세션의 불투명 확인값이다. */
internal data class ReaderContextClaims(val story: UUID, val revision: UUID, val version: String, val issuedAt: Instant, val expiresAt: Instant, val session: String)

/** 온라인 본문의 선택 문맥을 발급하고 저장 없이 서명·독자·세션 결속을 검사한다. */
@Component
internal class MeasurementContexts(settings: MeasurementKeyProperties, private val policy: ObjectProvider<MeasurementIntakePolicy>, private val clock: Clock) : ReadingMeasurementContext {
    private val signingKey = decodeKey(settings.signingKey)
    private val scopeKey = decodeKey(settings.scopeKey)
    private val tokens = signingKey?.let { HmacTokens(it, "analytics.reader-context.v2") }

    /** 동일 비밀을 두 용도에 설정하는 구성을 시작 시 거절한다. */
    init {
        require(signingKey == null || scopeKey == null || !MessageDigest.isEqual(signingKey, scopeKey)) { "Measurement keys must be distinct" }
    }

    /** 정책과 키가 준비된 경우에만 신규 접수 범위를 연다. */
    fun active(): MeasurementAdmission? = if (tokens != null && scopeKey != null) policy.ifAvailable?.active() else null

    /** 이미 권한을 확인한 발행 작성 글에만 일시 문맥을 붙인다. */
    override fun issue(identity: VerifiedIdentity, actor: UUID, story: StoryRead): String? {
        val admission = active() ?: return null
        if (story.kind != "written" || story.publishedAt == null) return null
        val issued = clock.instant().truncatedTo(ChronoUnit.MILLIS)
        if (story.publishedAt > issued) return null
        val head = "${story.id}|${story.revisionId}|${admission.version}|$issued|${issued.plus(admission.lifetime)}"
        val reader = checkNotNull(tag("reader:$head:${identity.authSubject}:$actor"))
        val session = checkNotNull(tag("session:$head:${identity.authSubject}:$actor:${identity.sessionId}"))
        return checkNotNull(tokens).seal("$head|${HexFormat.of().formatHex(reader)}|${HexFormat.of().formatHex(session)}".encodeToByteArray())
    }

    /** 서명이 유효해도 현재 독자 확인값과 다르면 문맥을 반환하지 않는다. */
    fun open(value: String, identity: VerifiedIdentity, actor: UUID): ReaderContextClaims? {
        val fields = tokens?.open(value, MAX_READER_CONTEXT_BYTES)?.decodeToString()?.split('|') ?: return null
        if (fields.size != 7 || !matches(fields[5], tag("reader:${fields.take(5).joinToString("|")}:${identity.authSubject}:$actor"))) return null
        return runCatching {
            ReaderContextClaims(UUID.fromString(fields[0]), UUID.fromString(fields[1]), fields[2], Instant.parse(fields[3]), Instant.parse(fields[4]), fields[6])
        }.getOrNull()
    }

    /** 새 입력에는 발급 당시 세션을 요구하며 기존 접수 확인에는 적용하지 않는다. */
    fun sameSession(claims: ReaderContextClaims, identity: VerifiedIdentity, actor: UUID): Boolean {
        val head = "${claims.story}|${claims.revision}|${claims.version}|${claims.issuedAt}|${claims.expiresAt}"
        return matches(claims.session, tag("session:$head:${identity.authSubject}:$actor:${identity.sessionId}"))
    }

    /** 같은 인증 계정의 재접수 확인에만 쓸 고정 다이제스트를 만든다. */
    fun scope(identity: VerifiedIdentity, actor: UUID): ByteArray? = tag("receipt:${identity.authSubject}:$actor")

    /** 토큰의 육각 확인값을 일정 시간 비교하며 비정규 입력은 실패시킨다. */
    private fun matches(text: String, expected: ByteArray?): Boolean = expected != null && text.length == 64 &&
        runCatching { MessageDigest.isEqual(expected, HexFormat.of().parseHex(text)) }.getOrDefault(false)

    /** 확인값 용도마다 고정 접두어를 적용하고 원래 식별자를 토큰에서 숨긴다. */
    private fun tag(value: String): ByteArray? = scopeKey?.let { key ->
        Mac.getInstance("HmacSHA256").run {
            init(SecretKeySpec(key, "HmacSHA256"))
            doFinal("analytics-reader/v2:$value".encodeToByteArray())
        }
    }

    /** 입력된 비밀을 로그에 남기지 않고 정확한 길이의 Base64 구성만 허용한다. */
    private fun decodeKey(value: String?): ByteArray? = value?.let {
        requireNotNull(runCatching { Base64.getDecoder().decode(it) }.getOrNull()?.takeIf { bytes -> bytes.size == 32 }) { "Invalid measurement key configuration" }
    }
}
