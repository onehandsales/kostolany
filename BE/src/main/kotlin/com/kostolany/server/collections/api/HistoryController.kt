package com.kostolany.server.collections.api

import com.kostolany.server.collections.application.HistoryCommands
import com.kostolany.server.collections.application.HistoryPage
import com.kostolany.server.collections.application.HistoryQueries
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

/** 방문 명령은 서버 문맥 외의 시각과 신원 입력을 받지 않는다. */
data class VisitRequest(val operationId: UUID, val visitContext: String)

/** 전체 삭제는 이력 집합 버전과 구별한 삭제 세대를 받는다. */
data class ClearHistoryRequest(val operationId: UUID, val expectedHistoryGeneration: Long)

/** 개인 이력과 방문 문맥의 조회 입력만 받고 행위자를 선택할 수 없게 한다. */
@RestController
class HistoryController(private val queries: HistoryQueries, private val commands: HistoryCommands) {
    /** 전체 삭제의 세대 입력과 불필요한 query를 검사한다. */
    @PostMapping("/v1/me/reading-history/clear")
    fun clear(@AuthenticationPrincipal identity: VerifiedIdentity, @RequestBody body: ClearHistoryRequest, request: HttpServletRequest): ListMutation {
        PageParameters(request, emptySet())
        listVersion(body.expectedHistoryGeneration, "/expectedHistoryGeneration")
        return database(true) { commands.clear(identity, body.operationId, body.expectedHistoryGeneration) }
    }

    /** 삭제는 정규 명령 헤더만 받아 글별 경계와 전체 세대를 구분한다. */
    @DeleteMapping("/v1/me/reading-history/{storyId}")
    fun delete(@PathVariable storyId: UUID, @AuthenticationPrincipal identity: VerifiedIdentity, request: HttpServletRequest): ListMutation {
        PageParameters(request, emptySet())
        val operation = listUuid(checkNotNull(listHeader(request, "Idempotency-Key")), "/Idempotency-Key")
        val boundary = listHeaderVersion(request, "X-Expected-Boundary-Version")
        val generation = listHeaderVersion(request, "X-Expected-Clear-Generation")
        return database(true) { commands.delete(identity, storyId, operation, boundary, generation) }
    }

    /** 방문 문맥 형식과 명령 본문만 받고 현재 접근은 application에서 검사한다. */
    @PostMapping("/v1/me/reading-visits")
    fun visit(@AuthenticationPrincipal identity: VerifiedIdentity, @RequestBody body: VisitRequest, request: HttpServletRequest): ListMutation {
        PageParameters(request, emptySet())
        if (body.visitContext.length !in 1..2048 || body.visitContext.any { it.code !in 33..126 }) queryInvalid("/visitContext")
        return database(true) { commands.visit(identity, body.operationId, body.visitContext) }
    }

    /** 일반 페이지와 명시 대상 및 본문 방문 문맥의 입력 조합을 검사한다. */
    @GetMapping("/v1/me/reading-history")
    fun read(@AuthenticationPrincipal identity: VerifiedIdentity, request: HttpServletRequest): HistoryPage {
        val query = PageParameters(request, setOf("storyIds", "contextStoryId", "cursor", "limit"))
        val ids = query.ids("storyIds")
        val story = query.value("contextStoryId")?.let { listUuid(it, "/contextStoryId") }
        val page = query.page()
        if (ids != null && (story != null || page.cursor != null)) queryInvalid("/storyIds")
        return database(false) { queries.read(identity, ids, story, page) }
    }
}

/** 개인 이력 경로에 인증과 본문 없는 조회 전송 정책을 등록한다. */
@Configuration(proxyBeanMethods = false)
class HistoryEndpoints {
    /** 전체 삭제는 인증된 JSON 명령이며 기존 본문 상한을 따른다. */
    @Bean
    fun historyClearPolicy() = AppEndpointPolicy("POST", "/v1/me/reading-history/clear", maxBodyBytes = 65536)

    /** 본인 이력 삭제는 본문 없는 명령 헤더 전송만 허용한다. */
    @Bean
    fun historyDeletePolicy() = AppEndpointPolicy("DELETE", "/v1/me/reading-history/{storyId}")

    /** 방문 JSON은 기존 명령 전송 크기와 인증 정책을 따른다. */
    @Bean
    fun historyVisitPolicy() = AppEndpointPolicy("POST", "/v1/me/reading-visits", maxBodyBytes = 65536)

    /** GET은 인증을 요구하며 원본 생성 요청을 허용하지 않는다. */
    @Bean
    fun historyReadPolicy() = AppEndpointPolicy("GET", "/v1/me/reading-history")
}
