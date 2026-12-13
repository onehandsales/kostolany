package com.kostolany.server.sharing.application

import com.kostolany.server.catalog.application.Target
import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.shared.api.FieldError
import com.kostolany.server.shared.api.RetryHint
import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Component
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.Locale
import java.util.UUID

/** 주소 생성용 HTTPS origin과 배포에서 계속 허용할 origin을 명시한다. */
@ConfigurationProperties("app.sharing", ignoreUnknownFields = false)
class SharingProperties(val origin: String? = null, val allowedOrigins: Set<String> = emptySet())

/** 공유 주소의 구절에서 받은 표시 버전과 UTF-16 범위를 보관한다. */
internal data class ShareCoordinates(val contentVersion: String, val start: Long, val end: Long)

/** 로컬에서 구문을 검증한 주소와 아직 권한을 확인하지 않은 문맥이다. */
internal data class ParsedShareUrl(val target: Target, val friendToken: String?, val passage: ShareCoordinates?)

/** 공유 주소는 요청 서버나 FE 미리보기 대신 설정된 HTTPS origin에서 만든다. */
@Component
class ShareUrls(settings: SharingProperties) {
    private val configured = settings.origin?.let(::configuredOrigin)
    private val allowed = settings.allowedOrigins.map(::configuredOrigin).toSet() + setOfNotNull(configured)

    /** 새 발급은 현재 설정을 요구하며 예시 origin을 대신 사용하지 않는다. */
    fun origin(): String = configured ?: throw ApiFailure(HttpStatus.SERVICE_UNAVAILABLE, "SHARE_ORIGIN_NOT_CONFIGURED", "공유 주소 설정을 확인해 주세요.", RetryHint.LATER)

    /** 일반 글과 인용은 같은 경로를 쓰고 fragment에는 검증 좌표만 넣는다. */
    fun address(target: Target, passage: SharePassage?): String {
        val base = origin() + path(target)
        return if (passage == null) base else "$base#cv=${URLEncoder.encode(passage.contentVersion, Charsets.UTF_8)}&start=${passage.start}&end=${passage.end}"
    }

    /** 발급 당시 origin이 현재 발급 주소와 달라져도 같은 grant 주소를 보존한다. */
    internal fun friendAddress(issuedOrigin: String, story: UUID, token: String): String = configuredOrigin(issuedOrigin) + path(Target("story", story)) + "?friend=$token"

    /** 설정된 HTTPS origin에서 같은 다섯 경로만 읽고 네트워크 요청 없이 문맥을 분리한다. */
    internal fun parse(value: String): ParsedShareUrl {
        if (value.isEmpty() || value.codePointCount(0, value.length) > 8192) invalid()
        val uri = runCatching { URI(value) }.getOrNull() ?: invalid()
        val origin = originOf(uri) ?: invalid()
        if (allowed.isEmpty()) origin()
        if (origin !in allowed) invalid()
        val parts = route.matchEntire(uri.rawPath.orEmpty())?.groupValues ?: invalid()
        val kind = if (parts[1] == "article") "story" else parts[1]
        if (kind != "story" && (uri.rawQuery != null || uri.rawFragment != null)) invalid()
        val token = uri.rawQuery?.let {
            val fields = parameters(it, setOf("friend"))
            decoded(fields.getValue("friend"), 4096)
        }
        val passage = uri.rawFragment?.let {
            val fields = parameters(it, setOf("cv", "start", "end"))
            ShareCoordinates(decoded(fields.getValue("cv"), 96), offset(fields.getValue("start"), 0), offset(fields.getValue("end"), 1))
        }
        return ParsedShareUrl(Target(kind, UUID.fromString(parts[2])), token, passage)
    }

    /** 값에서만 인코딩을 해석하고 키와 값의 개수 및 중복을 확인한다. */
    private fun parameters(source: String, names: Set<String>): Map<String, String> {
        val fields = mutableMapOf<String, String>()
        for (piece in source.split('&')) {
            val separator = piece.indexOf('=')
            if (separator <= 0) invalid()
            val name = piece.substring(0, separator)
            val value = piece.substring(separator + 1)
            if (name !in names || value.isEmpty() || fields.putIfAbsent(name, value) != null) invalid()
        }
        if (fields.keys != names) invalid()
        return fields
    }

    /** 토큰과 현재 본문 버전에 쓰이는 인쇄 가능한 ASCII 값만 허용한다. */
    private fun decoded(value: String, limit: Int): String {
        val text = runCatching { URLDecoder.decode(value, Charsets.UTF_8) }.getOrNull() ?: invalid()
        if (text.length !in 1..limit || text.any { it.code !in 33..126 }) invalid()
        return text
    }

    /** 좌표는 손실 없이 전달 가능한 십진수 정수만 인정한다. */
    private fun offset(value: String, minimum: Long): Long {
        if (!decimal.matches(value)) invalid()
        return value.toLongOrNull()?.takeIf { it in minimum..9_007_199_254_740_991L } ?: invalid()
    }

    /** 입력 주소나 토큰을 오류 응답에 포함하지 않는다. */
    private fun invalid(): Nothing = throw ApiFailure(
        HttpStatus.BAD_REQUEST,
        "INVALID_SHARE_URL",
        "입력 또는 현재 상태를 확인해 주세요.",
        fields = listOf(FieldError("/url", "INVALID", "허용 조건을 확인해 주세요.")),
    )

    /** 각 대상 종류와 UUID를 고정 경로에 대응시킨다. */
    private fun path(target: Target): String = "/${if (target.kind == "story") "article" else target.kind}/${target.id}"

    /** 설정에는 자체 경로·인증 정보·query가 없는 실제 HTTPS origin만 허용한다. */
    private fun configuredOrigin(value: String): String {
        val uri = runCatching { URI(value) }.getOrNull() ?: error("app.sharing origin invalid")
        require(uri.rawPath == "" || uri.rawPath == "/") { "app.sharing origin invalid" }
        require(uri.rawQuery == null && uri.rawFragment == null && value.length <= 4096) { "app.sharing origin invalid" }
        val address = originOf(uri) ?: error("app.sharing origin invalid")
        require(!uri.host.lowercase(Locale.ROOT).trimEnd('.').endsWith(".invalid")) { "app.sharing origin invalid" }
        return address
    }

    /** 주소가 실제 HTTPS authority에 결속되는지 확인하고 기본 포트를 정규화한다. */
    private fun originOf(uri: URI): String? {
        val host = uri.host?.lowercase(Locale.ROOT) ?: return null
        if (!"https".equals(uri.scheme, ignoreCase = true) || uri.rawUserInfo != null || uri.port !in -1..65535 || uri.port == 0) return null
        if (!uri.rawAuthority.equals(host + if (uri.port == -1) "" else ":${uri.port}", ignoreCase = true)) return null
        return "https://$host" + if (uri.port in setOf(-1, 443)) "" else ":${uri.port}"
    }

    private val route = Regex("/(article|writer|publication|topic|list)/([0-9a-fA-F]{8}-[0-9a-fA-F]{4}-4[0-9a-fA-F]{3}-[89aAbB][0-9a-fA-F]{3}-[0-9a-fA-F]{12})")
    private val decimal = Regex("0|[1-9][0-9]{0,15}")
}
