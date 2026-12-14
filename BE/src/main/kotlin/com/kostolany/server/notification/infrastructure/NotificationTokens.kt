package com.kostolany.server.notification.infrastructure

import com.fasterxml.jackson.core.JacksonException
import com.fasterxml.jackson.databind.ObjectMapper
import com.kostolany.server.notification.application.INBOX_CURSOR_MAX
import com.kostolany.server.notification.application.InboxPosition
import com.kostolany.server.notification.application.NotificationTarget
import com.kostolany.server.notification.application.READ_PROOF_MAX
import com.kostolany.server.notification.application.inboxChanged
import com.kostolany.server.notification.application.invalidInboxCursor
import com.kostolany.server.shared.infrastructure.HmacTokens
import com.kostolany.server.shared.infrastructure.PaginationProperties
import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.stereotype.Component
import java.security.MessageDigest
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.format.DateTimeParseException
import java.util.Base64
import java.util.HexFormat
import java.util.UUID

/** 배포에 사용한 비밀 키와 회전 중 유지할 기존 증거 검증 키를 주입받는다. */
@ConfigurationProperties("app.notification-read-proof", ignoreUnknownFields = false)
class NotificationProofProperties(val keyId: String = "v1", val signingKey: String? = null, val previousKeys: Map<String, String> = emptyMap())

/** 알림 조회 위치와 읽음 증거를 서로 다른 HMAC 용도에 결속한다. */
@Component
internal class NotificationTokens(pagination: PaginationProperties, settings: NotificationProofProperties, private val json: ObjectMapper, private val clock: Clock) {
    private val cursors = HmacTokens(pagination.key(), "notification.inbox.v1")
    private val keyId = settings.keyId
    private val proofs: Map<String, HmacTokens>

    /** 회전 설정이 모호하면 키 원문 없이 시작 단계에서 거절한다. */
    init {
        val keyPattern = Regex("[a-z0-9_-]{1,32}")
        require(keyPattern.matches(keyId) && settings.previousKeys.keys.all(keyPattern::matches) && keyId !in settings.previousKeys) { "app.notification-read-proof key id invalid" }
        val active = settings.signingKey?.let(::key) ?: pagination.key()
        proofs = (settings.previousKeys.mapValues { key(it.value) } + (keyId to active)).mapValues { HmacTokens(it.value, "notification.read:${it.key}") }
    }

    /** 첫 페이지의 발급 시각은 후속 페이지에서도 계속 사용한다. */
    fun cursor(actor: UUID, version: Long, limit: Int, last: InboxPosition, issuedAt: Instant): String = cursors.seal(json.writeValueAsBytes(listOf(actor.toString(), version.toString(), limit.toString(), last.occurredAt.toString(), last.id.toString(), issuedAt.toString())))

    /** 계정·페이지 크기·세대·15분 조회 창을 검사한 뒤에만 이어 읽는다. */
    fun position(token: String, actor: UUID, version: Long, limit: Int): Pair<InboxPosition, Instant> {
        val fields = fields(cursors.open(token, INBOX_CURSOR_MAX)) ?: invalidInboxCursor()
        if (fields.size != 6 || fields[0] != actor.toString() || fields[2] != limit.toString()) invalidInboxCursor()
        val issuedAt: Instant
        val position: InboxPosition
        try {
            issuedAt = Instant.parse(fields[5])
            position = InboxPosition(Instant.parse(fields[3]), UUID.fromString(fields[4]))
        } catch (_: DateTimeParseException) {
            invalidInboxCursor()
        } catch (_: IllegalArgumentException) {
            invalidInboxCursor()
        }
        requireCursorWindow(issuedAt)
        if (fields[1] != version.toString()) inboxChanged()
        return position to issuedAt
    }

    /** 조회 시작과 거래 종료 시에 같은 발급 시각의 15분 창을 확인한다. */
    fun requireCursorWindow(issuedAt: Instant) {
        val now = clock.instant()
        if (issuedAt > now) invalidInboxCursor()
        if (Duration.between(issuedAt, now) >= Duration.ofMinutes(15)) inboxChanged()
    }

    /** 현재 세션과 대상 문맥만 서명하고 저장소에 증거를 적재하지 않는다. */
    fun proof(actor: UUID, session: UUID, notification: UUID, target: NotificationTarget): String {
        val fields = listOf(actor.toString(), session.toString(), notification.toString(), digest(target), clock.instant().epochSecond.toString())
        return "$keyId.${proofs.getValue(keyId).seal(json.writeValueAsBytes(fields))}"
    }

    /** 살아 있는 JWT의 세션만 사용하며 이미 이동한 같은 세션에는 분 단위 만료를 추가하지 않는다. */
    fun verifies(token: String, actor: UUID, session: UUID, notification: UUID, target: NotificationTarget): Boolean {
        if (token.length > READ_PROOF_MAX) return false
        val separator = token.indexOf('.')
        if (separator < 1) return false
        val signer = proofs[token.substring(0, separator)] ?: return false
        val fields = fields(signer.open(token.substring(separator + 1), READ_PROOF_MAX)) ?: return false
        return fields.size == 5 && fields.take(4) == listOf(actor.toString(), session.toString(), notification.toString(), digest(target)) &&
            fields[4].toLongOrNull()?.let { it in 0..clock.instant().epochSecond } == true
    }

    /** 수신자와 실제 읽음 요청을 결속하고 원래 proof는 receipt에 저장하지 않는다. */
    fun fingerprint(actor: UUID, id: UUID, proof: String): ByteArray = hash(listOf("notification.read", actor.toString(), id.toString(), "true", proof))

    /** 목적지의 공개 표시값 대신 고정 관계의 정규 지문만 발급한다. */
    private fun digest(target: NotificationTarget): String {
        val values = when (target) {
            is NotificationTarget.Resource -> listOf(target.kind, target.id.toString())
            is NotificationTarget.ListTarget -> listOf(target.kind, target.id.toString(), target.owner.kind, target.owner.id.toString())
            is NotificationTarget.Response -> listOf(target.kind, target.storyId.toString(), target.responseId.toString())
        }
        return HexFormat.of().formatHex(hash(values))
    }

    /** 문자열 배열을 직렬화해 값의 결합 경계가 모호해지지 않게 한다. */
    private fun hash(values: List<String>): ByteArray = MessageDigest.getInstance("SHA-256").digest(json.writeValueAsBytes(values))

    /** 서명값을 파싱할 수 없어도 입력 원문을 예외로 돌려주지 않는다. */
    private fun fields(bytes: ByteArray?): List<String>? {
        if (bytes == null) return null
        return try {
            val values = json.readTree(bytes)
            values.takeIf { it.isArray && it.all { node -> node.isTextual } }?.map { it.textValue() }
        } catch (_: JacksonException) {
            null
        }
    }

    /** 명시한 배포 키에는 기존 HMAC 키와 같은 크기 계약을 적용한다. */
    private fun key(value: String): ByteArray {
        val bytes = try {
            Base64.getDecoder().decode(value)
        } catch (_: IllegalArgumentException) {
            byteArrayOf()
        }
        require(bytes.size in 32..64) { "app.notification-read-proof key invalid" }
        return bytes
    }
}
