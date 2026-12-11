package com.kostolany.server.shared.infrastructure
import com.fasterxml.jackson.databind.ObjectMapper
import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.shared.api.RetryHint
import com.kostolany.server.shared.api.invalidCatalogCursor
import com.kostolany.server.shared.application.PageCandidate
import com.kostolany.server.shared.application.PageInput
import com.kostolany.server.shared.application.PageResult
import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Component
import java.security.MessageDigest
import java.time.Instant
import java.time.format.DateTimeParseException
import java.util.Base64
import java.util.UUID
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
/** 모든 서버가 공유하는 페이지 서명 키를 환경에서 주입하며 기본 비밀값을 만들지 않는다. */
@ConfigurationProperties("app.pagination", ignoreUnknownFields = false)
class PaginationProperties(val signingKey: String? = null) {
    /** 값 자체를 오류에 포함하지 않고 최소256비트의 명시 키를 검증한다. */
    fun key(): ByteArray {
        val bytes = try {
            Base64.getDecoder().decode(signingKey ?: "")
        } catch (_: IllegalArgumentException) {
            byteArrayOf()
        }
        require(bytes.size in 32..64) { "app.pagination.signing-key invalid" }
        return bytes
    }
}

/** 후보 digest와 문맥·마지막 키를 HMAC으로 결속하며 페이지 사이 거래를 보유하지 않는다. */
@Component
class SnapshotPages(settings: PaginationProperties, private val mapper: ObjectMapper) {
    private val key = settings.key()
    private val encoder = Base64.getUrlEncoder().withoutPadding()

    /** 고정 후보 순서와 관련 원본 근거를 계산하고 변동된 페이지는 재조회를 요구한다. */
    fun <T> page(input: PageInput, context: String, candidates: List<PageCandidate<T>>, scope: Any): PageResult<T> {
        val bound = "$context|limit=${input.limit}|page-v1"
        val snapshot = hash(mapper.writeValueAsBytes(listOf(bound, scope, candidates.map { listOf(it.key, it.evidence, it.value) })))
        var start = 0
        if (input.cursor != null) {
            val payload = decode(input.cursor)
            if (payload[0] != hash(bound.toByteArray())) invalid()
            if (payload[1] != snapshot) throw ApiFailure(HttpStatus.CONFLICT, "COLLECTION_CHANGED", "목록이 변경되어 다시 조회해 주세요.", RetryHint.RELOAD)
            val index = candidates.indexOfFirst { it.key == payload[2] }
            if (index < 0) invalid()
            start = index + 1
        }
        val selected = candidates.drop(start).take(input.limit)
        val next = if (start + selected.size < candidates.size) encode(listOf(hash(bound.toByteArray()), snapshot, selected.last().key)) else null
        return PageResult(selected.map { it.value }, next, snapshot, candidates.size.toLong(), true)
    }

    /** 정렬된 사전 원본과 비교 규칙 버전을 고정 길이 식별자로 계산한다. */
    fun catalogVersion(orderedEvidence: List<Any?>): String = hash(mapper.writeValueAsBytes(orderedEvidence))

    /** 사전 버전과 조회 조건을 별개로 비교해 만료와 잘못된 요청을 구분한다. */
    fun <T> catalogPage(input: PageInput, context: List<Any?>, version: String, candidates: List<T>, id: (T) -> UUID): Pair<List<T>, String?> {
        val bound = catalogVersion(listOf("catalog-page-v1", input.limit, context))
        val start = input.cursor?.let { token ->
            val (owner, previousVersion, lastId) = decode(token, ::invalidCatalogCursor)
            if (owner != bound) invalidCatalogCursor()
            if (previousVersion != version) throw ApiFailure(HttpStatus.CONFLICT, "CATALOG_CHANGED", "사전이 변경되어 다시 조회해 주세요.", RetryHint.RELOAD)
            val index = candidates.indexOfFirst { id(it).toString() == lastId }
            if (index < 0) invalidCatalogCursor()
            index + 1
        } ?: 0
        val selected = candidates.subList(start, start + minOf(input.limit, candidates.size - start))
        val next = if (start + selected.size < candidates.size) encode(listOf(bound, version, id(selected.last()).toString())) else null
        return selected to next
    }

    /** 변경 가능한 목록의 마지막 시각과 ID를 고정 문맥에 서명한다. */
    fun timeBoundary(input: PageInput, context: String, time: Instant, id: UUID): String = encode(listOf(timeBoundaryContext(input, context), time.toString(), id.toString()))

    /** 요청자와 페이지 크기가 같은 서명 위치만 읽는다. */
    fun readTimeBoundary(input: PageInput, context: String): Pair<Instant, UUID>? {
        val cursor = input.cursor ?: return null
        val payload = decode(cursor)
        if (payload[0] != timeBoundaryContext(input, context)) invalid()
        return try {
            Instant.parse(payload[1]) to UUID.fromString(payload[2])
        } catch (_: DateTimeParseException) {
            invalid()
        } catch (_: IllegalArgumentException) {
            invalid()
        }
    }

    /** 고정 집합 cursor와 시각 위치 cursor의 문맥을 분리한다. */
    private fun timeBoundaryContext(input: PageInput, context: String): String = hash("$context|limit=${input.limit}|time-boundary-v1".toByteArray())

    /** canonical 표현의 SHA256을 계산하며 공개 fingerprint에 개인 원문을 싣지 않는다. */
    private fun hash(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    /** payload는 해시와 마지막 식별자만 담고 용도 구분을 MAC에 포함한다. */
    private fun encode(values: List<String>): String {
        val payload = encoder.encodeToString(mapper.writeValueAsBytes(values))
        return payload + "." + encoder.encodeToString(mac(payload))
    }

    /** 서명을 먼저 확인한 후에만 제한된 payload를 해석한다. */
    private fun decode(token: String, onInvalid: () -> Nothing = ::invalid): List<String> {
        try {
            if (token.length > 2048) onInvalid()
            val parts = token.split('.')
            if (parts.size != 2) onInvalid()
            val signature = Base64.getUrlDecoder().decode(parts[1])
            if (!MessageDigest.isEqual(mac(parts[0]), signature) || encoder.encodeToString(signature) != parts[1]) onInvalid()
            val bytes = Base64.getUrlDecoder().decode(parts[0])
            if (encoder.encodeToString(bytes) != parts[0]) onInvalid()
            val node = mapper.readTree(bytes)
            if (!node.isArray || node.size() != 3 || node.any { !it.isTextual }) onInvalid()
            return node.map { it.asText() }
        } catch (_: IllegalArgumentException) {
            onInvalid()
        } catch (_: com.fasterxml.jackson.core.JacksonException) {
            onInvalid()
        }
    }

    /** 요청마다 독립 MAC 객체를 사용하여 동시 조회 간 내부 상태가 섞이지 않게 한다. */
    private fun mac(payload: String): ByteArray = Mac.getInstance("HmacSHA256").run {
        init(SecretKeySpec(key, "HmacSHA256"))
        doFinal(("cursor-v1:" + payload).toByteArray())
    }

    /** cursor 원문을 출력하지 않고 형식·서명·문맥 불일치를 같은 오류로 거절한다. */
    private fun invalid(): Nothing = throw ApiFailure(HttpStatus.BAD_REQUEST, "INVALID_CURSOR", "목록 조회 위치를 확인해 주세요.")
}
