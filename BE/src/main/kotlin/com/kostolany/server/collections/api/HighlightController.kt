package com.kostolany.server.collections.api

import com.kostolany.server.collections.application.HighlightCommands
import com.kostolany.server.collections.application.HighlightPassage
import com.kostolany.server.collections.application.HighlightQueries
import com.kostolany.server.collections.application.HighlightsPage
import com.kostolany.server.collections.application.ListMutation
import com.kostolany.server.shared.api.AppEndpointPolicy
import com.kostolany.server.shared.api.PageParameters
import com.kostolany.server.shared.api.queryInvalid
import com.kostolany.server.shared.application.VerifiedIdentity
import com.kostolany.server.shared.application.database
import jakarta.servlet.http.HttpServletRequest
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

/** 명령에는 구절과 집합 기대 버전만 받고 표시 snapshot은 서버가 결정한다. */
data class AddHighlightRequest(val operationId: UUID, val expectedCollectionVersion: Long, val passage: HighlightPassage)

/** 초기화된 본인의 개인 강조만 조회하며 필터에 신원을 주입할 수 없게 한다. */
@RestController
class HighlightController(private val queries: HighlightQueries, private val commands: HighlightCommands) {
    /** 삭제는 본문 없이 세 명령 헤더를 검증하고 현재 원문 접근을 요구하지 않는다. */
    @DeleteMapping("/v1/me/highlights/{highlightId}")
    fun delete(@PathVariable highlightId: UUID, @AuthenticationPrincipal identity: VerifiedIdentity, request: HttpServletRequest): ListMutation {
        PageParameters(request, emptySet())
        val operation = listUuid(checkNotNull(listHeader(request, "Idempotency-Key")), "/Idempotency-Key")
        val expected = listHeaderVersion(request, "X-Expected-Version")
        val collection = listHeaderVersion(request, "X-Expected-Collection-Version")
        return database(true) { commands.delete(identity, highlightId, operation, expected, collection) }
    }

    /** 입력 형식과 안전 정수를 검증한 후 원문 일치 판정은 읽기 application에 맡긴다. */
    @PostMapping("/v1/me/highlights")
    fun add(@AuthenticationPrincipal identity: VerifiedIdentity, @RequestBody body: AddHighlightRequest, request: HttpServletRequest): ListMutation {
        PageParameters(request, emptySet())
        listVersion(body.expectedCollectionVersion, "/expectedCollectionVersion")
        val passage = body.passage
        listVersion(passage.start, "/passage/start")
        listVersion(passage.end, "/passage/end")
        if (passage.end <= passage.start) queryInvalid("/passage/end")
        if (passage.contentVersion.length !in 1..96) queryInvalid("/passage/contentVersion")
        if (!highlightText(passage.contentVersion)) queryInvalid("/passage/contentVersion")
        if (!highlightText(passage.text) || Regex("[\\u0009-\\u000D\\u0020\\u00A0\\u1680\\u2000-\\u200A\\u2028\\u2029\\u202F\\u205F\\u3000\\uFEFF]*").matches(passage.text)) queryInvalid("/passage/text")
        return database(true) { commands.add(identity, body.operationId, body.expectedCollectionVersion, passage) }
    }

    /** 본문 버전 필터는 글 ID와 함께 사용하며 조회가 저장 행을 만들지 않는다. */
    @GetMapping("/v1/me/highlights")
    fun read(@AuthenticationPrincipal identity: VerifiedIdentity, request: HttpServletRequest): HighlightsPage {
        val query = PageParameters(request, setOf("storyId", "contentVersion", "cursor", "limit"))
        val story = query.value("storyId")?.let { listUuid(it, "/storyId") }
        val version = query.value("contentVersion")
        if (version != null && (story == null || version.length > 96)) queryInvalid("/contentVersion")
        if (version != null && !highlightText(version)) queryInvalid("/contentVersion")
        return database(false) { queries.read(identity.authSubject, story, version, query.page()) }
    }
}

/** 유효하지 않은 Unicode나 DB에 저장할 수 없는 NUL은 치환하거나 정규화하지 않는다. */
private fun highlightText(value: String): Boolean {
    var index = 0
    while (index < value.length) {
        val character = value[index]
        if (character == '\u0000' || Character.isLowSurrogate(character)) return false
        if (Character.isHighSurrogate(character)) {
            if (++index >= value.length || !Character.isLowSurrogate(value[index])) return false
        }
        index++
    }
    return true
}

/** 실제 제품 강조 경로에만 인증과 전송 정책을 등록한다. */
@Configuration(proxyBeanMethods = false)
class HighlightEndpoints {
    /** 본인 snapshot 삭제는 인증을 요구하고 DELETE 본문을 허용하지 않는다. */
    @Bean
    fun highlightsDeletePolicy() = AppEndpointPolicy("DELETE", "/v1/me/highlights/{highlightId}")

    /** 구절 저장은 일반 JSON 명령의 원문 전송 상한을 유지한다. */
    @Bean
    fun highlightsAddPolicy() = AppEndpointPolicy("POST", "/v1/me/highlights", maxBodyBytes = 65536)

    /** 개인 조회는 인증을 요구하고 GET 본문을 받지 않는다. */
    @Bean
    fun highlightsReadPolicy() = AppEndpointPolicy("GET", "/v1/me/highlights")
}
