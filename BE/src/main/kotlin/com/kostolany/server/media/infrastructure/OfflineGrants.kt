package com.kostolany.server.media.infrastructure

import com.fasterxml.jackson.core.StreamReadFeature
import com.fasterxml.jackson.databind.DeserializationFeature
import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.json.JsonMapper
import com.kostolany.server.media.application.DownloadRequest
import com.kostolany.server.media.application.DownloadSnapshot
import com.kostolany.server.media.application.OFFLINE_SAFE_INTEGER
import com.kostolany.server.media.application.invalidOfflineGrant
import com.kostolany.server.media.application.unavailableDownloadAssets
import com.nimbusds.jose.JOSEException
import com.nimbusds.jose.JOSEObjectType
import com.nimbusds.jose.JWSAlgorithm
import com.nimbusds.jose.JWSHeader
import com.nimbusds.jose.JWSObject
import com.nimbusds.jose.Payload
import com.nimbusds.jose.crypto.ECDSASigner
import com.nimbusds.jose.crypto.ECDSAVerifier
import com.nimbusds.jose.jwk.Curve
import com.nimbusds.jose.jwk.ECKey
import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.stereotype.Component
import java.time.Instant
import java.util.Base64
import java.util.UUID

private const val TYPE = "kostolany-offline+jwt"
private const val AUDIENCE = "kostolany-offline"
internal const val OFFLINE_GRANT_LIMIT = 16384
private val keyIdPattern = Regex("[A-Za-z0-9_-]{1,64}")
private val compactToken = Regex("[A-Za-z0-9_-]+")
private val manifestClaims = setOf("iss", "aud", "sub", "scope", "snapshotId", "listId", "listVersion", "entitlementVersion", "iat", "exp")

/** 발급 키는 비밀 배포 설정으로 전달하고 회전 중 기존 공개 키도 허용한다. */
@ConfigurationProperties("app.offline-grants", ignoreUnknownFields = false)
class OfflineGrantProperties(val issuer: String? = null, val signingJwk: String? = null, val previousPublicJwks: List<String> = emptyList())

/** 현재 요청에 유효한 manifest 증명의 버전과 종료 시각이다. */
internal data class CheckedOfflineGrant(val listVersion: Long, val entitlementVersion: Long, val expiresAt: Instant)

/** story 범위에만 넣는 불변 소속과 본문·파일 집합 증거다. */
internal data class OfflineStoryClaims(val storyId: UUID, val incarnationId: UUID, val contentVersion: String, val bodyHash: String, val assetSetHash: String)

/** 서비스 전용 유형과 목적을 확인하여 다른 JWT의 재사용을 막는다. */
@Component
internal class OfflineGrants(private val properties: OfflineGrantProperties) {
    private val json = JsonMapper.builder().enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION).enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS).build()
    private val signingKey = properties.signingJwk?.let { configuredKey(it, true) }
    private val keys = (properties.previousPublicJwks.map { configuredKey(it, false) } + listOfNotNull(signingKey?.toPublicJWK())).associateBy { it.keyID }

    /** 키나 issuer가 잘못된 경우 원문을 출력하지 않고 배포를 거절한다. */
    init {
        require(keys.size == properties.previousPublicJwks.size + if (signingKey == null) 0 else 1) { "app.offline-grants duplicate key id" }
        require(
            (signingKey == null && keys.isEmpty() && properties.issuer == null) ||
                (signingKey != null && properties.issuer?.let { it.length in 1..256 && it.all { c -> c.code in 33..126 } } == true),
        ) { "app.offline-grants configuration invalid" }
    }

    /** 자격과 선택한 자료를 계약의 초 단위 시각으로 서명한다. */
    fun issue(snapshot: DownloadSnapshot, asOf: Instant, deadline: Instant, story: OfflineStoryClaims? = null): String {
        val key = signingKey ?: unavailableDownloadAssets()
        if (deadline.epochSecond <= asOf.epochSecond) invalidOfflineGrant()
        val values = linkedMapOf(
            "iss" to properties.issuer, "aud" to AUDIENCE, "sub" to snapshot.actor,
            "scope" to if (story == null) "manifest" else "story",
            "snapshotId" to snapshot.id, "listId" to snapshot.list.id, "listVersion" to snapshot.list.version,
            "entitlementVersion" to snapshot.entitlement.version, "iat" to asOf.epochSecond, "exp" to deadline.epochSecond,
        )
        if (story != null) values.putAll(mapOf("storyId" to story.storyId, "incarnationId" to story.incarnationId, "contentVersion" to story.contentVersion, "bodyHash" to story.bodyHash, "assetSetHash" to story.assetSetHash))
        try {
            return signed(key, Payload(json.writeValueAsBytes(values))).serialize()
                .also { if (it.length > OFFLINE_GRANT_LIMIT) unavailableDownloadAssets() }
        } catch (_: JOSEException) {
            unavailableDownloadAssets()
        }
    }

    /** 같은 ES256 헤더와 서명 경로를 발급과 배포 키 검사에서 사용한다. */
    private fun signed(key: ECKey, payload: Payload): JWSObject {
        val header = JWSHeader.Builder(JWSAlgorithm.ES256).type(JOSEObjectType(TYPE)).keyID(key.keyID).build()
        return JWSObject(header, payload).apply { sign(ECDSASigner(key)) }
    }

    /** 서명과 키를 먼저 확인한 뒤 manifest 범위와 요청 문맥을 대조한다. */
    fun verify(actor: UUID, request: DownloadRequest, asOf: Instant): CheckedOfflineGrant {
        try {
            val parts = request.grant.split('.')
            if (request.grant.length > OFFLINE_GRANT_LIMIT || parts.size != 3) invalidOfflineGrant()
            val header = json.readTree(decode(parts[0]))?.takeIf { it.isObject } ?: invalidOfflineGrant()
            val payload = decode(parts[1])
            if (decode(parts[2]).size != 64 || header.fieldNames().asSequence().toSet() != setOf("alg", "kid", "typ") ||
                header.path("alg").textValue() != "ES256" || header.path("typ").textValue() != TYPE
            ) {
                invalidOfflineGrant()
            }
            val key = keys[header.path("kid").textValue()] ?: invalidOfflineGrant()
            if (!JWSObject.parse(request.grant).verify(ECDSAVerifier(key))) invalidOfflineGrant()
            val claims = json.readTree(payload)?.takeIf { it.isObject } ?: invalidOfflineGrant()
            if (claims.fieldNames().asSequence().toSet() != manifestClaims || claims.path("iss").textValue() != properties.issuer ||
                claims.path("aud").textValue() != AUDIENCE || claims.path("scope").textValue() != "manifest" ||
                claims.path("sub").textValue() != actor.toString() || claims.path("listId").textValue() != request.listId.toString() ||
                claims.path("snapshotId").textValue() != request.snapshotId
            ) {
                invalidOfflineGrant()
            }
            val issued = number(claims["iat"])
            val expires = number(claims["exp"])
            if (issued > asOf.epochSecond || expires <= asOf.epochSecond || issued >= expires) invalidOfflineGrant()
            return CheckedOfflineGrant(number(claims["listVersion"]), number(claims["entitlementVersion"]), Instant.ofEpochSecond(expires))
        } catch (_: java.text.ParseException) {
            invalidOfflineGrant()
        } catch (_: com.fasterxml.jackson.core.JacksonException) {
            invalidOfflineGrant()
        } catch (_: JOSEException) {
            invalidOfflineGrant()
        } catch (_: IllegalArgumentException) {
            invalidOfflineGrant()
        }
    }

    /** 패딩과 중복 인코딩을 허용하지 않는 compact JWS 구성요소를 읽는다. */
    private fun decode(part: String): ByteArray {
        if (!compactToken.matches(part)) invalidOfflineGrant()
        return Base64.getUrlDecoder().decode(part).also {
            if (Base64.getUrlEncoder().withoutPadding().encodeToString(it) != part) invalidOfflineGrant()
        }
    }

    /** 실수나 잘린 버전으로 유효한 자격을 만들지 않는다. */
    private fun number(node: JsonNode): Long = node.longValue().also {
        if (!node.isIntegralNumber || !node.canConvertToLong() || it !in 1..OFFLINE_SAFE_INTEGER) invalidOfflineGrant()
    }

    /** 배포 키의 곡선과 역할을 고정하며 파싱 예외에 설정 원문을 담지 않는다. */
    private fun configuredKey(value: String, privateKey: Boolean): ECKey {
        val key = try {
            ECKey.parse(value)
        } catch (_: java.text.ParseException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
        require(
            key != null && key.curve == Curve.P_256 && key.isPrivate == privateKey && key.keyID?.let(keyIdPattern::matches) == true &&
                (key.algorithm == null || key.algorithm == JWSAlgorithm.ES256),
        ) { "app.offline-grants key invalid" }
        require(!privateKey || matchesSigningPair(key)) { "app.offline-grants key invalid" }
        return key
    }

    /** 배포 비공개 키로 만든 서명이 같은 JWK의 공개 좌표로 검증되는지 확인한다. */
    private fun matchesSigningPair(key: ECKey): Boolean = try {
        signed(key, Payload("offline-key-check")).verify(ECDSAVerifier(key.toPublicJWK()))
    } catch (_: JOSEException) {
        false
    } catch (_: IllegalArgumentException) {
        false
    }
}
