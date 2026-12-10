package com.kostolany.server.collections.api
import com.kostolany.server.collections.application.ItemsPage
import com.kostolany.server.collections.application.ListQueries
import com.kostolany.server.collections.application.ListView
import com.kostolany.server.collections.application.ListsPage
import com.kostolany.server.collections.application.MembershipsView
import com.kostolany.server.shared.api.AppEndpointPolicy
import com.kostolany.server.shared.api.PageParameters
import com.kostolany.server.shared.api.queryInvalid
import com.kostolany.server.shared.application.PageResult
import com.kostolany.server.shared.application.VerifiedIdentity
import com.kostolany.server.shared.application.database
import jakarta.servlet.http.HttpServletRequest
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RestController
import java.util.UUID
/** 소속 조회 배열은 전체 소유 목록을 기준으로 해석하며 쓰기 명령을 받지 않는다. */
data class MembershipRequest(val storyIds: List<UUID>)

/** 승인된 목록 읽기 경로만 공개하고 전송 입력을 application 호출 전에 검사한다. */
@RestController
class ListController(private val queries: ListQueries) {
    /** 본인의 유효한 타인 목록 저장을 조회하며 알 수 없는 개인 선택 query를 거절한다. */
    @GetMapping("/v1/me/saved-lists")
    fun saved(@AuthenticationPrincipal identity: VerifiedIdentity, request: HttpServletRequest): PageResult<ListView> {
        val query = PageParameters(request, setOf("cursor", "limit"))
        return database(false) { queries.saved(identity.authSubject, query.page()) }
    }

    /** 본인 목록 페이지와 해당 페이지의 선택적 소속 정보를 조회한다. */
    @GetMapping("/v1/me/lists")
    fun owned(@AuthenticationPrincipal identity: VerifiedIdentity, request: HttpServletRequest): ListsPage {
        val query = PageParameters(request, setOf("storyId", "cursor", "limit"))
        val story = query.value("storyId")?.let { listUuid(it, "/storyId") }
        return database(false) { queries.owned(identity.authSubject, story, query.page()) }
    }

    /** 현재 소유권에 따른 기본 view 또는 명시한 공개 view로 목록을 읽는다. */
    @GetMapping("/v1/lists/{listId}")
    fun detail(@PathVariable listId: UUID, @AuthenticationPrincipal identity: VerifiedIdentity?, request: HttpServletRequest): ListView {
        val query = PageParameters(request, setOf("view"))
        return database(false) { queries.detail(identity?.authSubject, listId, listView(query)) }
    }

    /** 카드와 전체 식별자 투영을 구분하고 페이지 문맥에 결속한다. */
    @GetMapping("/v1/lists/{listId}/items")
    fun items(@PathVariable listId: UUID, @AuthenticationPrincipal identity: VerifiedIdentity?, request: HttpServletRequest): ItemsPage {
        val query = PageParameters(request, setOf("view", "projection", "cursor", "limit"))
        val projection = query.value("projection") ?: "cards"
        if (projection !in setOf("cards", "ids")) queryInvalid("/projection")
        return database(false) { queries.items(identity?.authSubject, listId, listView(query), projection, query.page()) }
    }

    /** 입력 순서를 보존하며 중복 식별자와 허용 범위를 벗어난 배열을 거절한다. */
    @PostMapping("/v1/me/story-memberships/query")
    fun memberships(@AuthenticationPrincipal identity: VerifiedIdentity, @RequestBody body: MembershipRequest, request: HttpServletRequest): MembershipsView {
        PageParameters(request, emptySet())
        if (body.storyIds.size !in 1..100 || body.storyIds.distinct().size != body.storyIds.size) queryInvalid("/storyIds")
        return database(false) { queries.memberships(identity.authSubject, body.storyIds) }
    }

    /** 알 수 없는 view를 기본값으로 낮추지 않는다. */
    private fun listView(query: PageParameters): String? = query.value("view")?.also { if (it !in setOf("library", "public")) queryInvalid("/view") }
}

/** 헤더와 query의 UUID도 JSON과 같은 정규 식별자 형식으로 제한한다. */
fun listUuid(value: String, path: String): UUID {
    if (!value.matches(Regex("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-4[0-9a-fA-F]{3}-[89aAbB][0-9a-fA-F]{3}-[0-9a-fA-F]{12}"))) queryInvalid(path)
    return UUID.fromString(value)
}

/** 목록 읽기와 조회 전용 POST의 실제 보안·전송 경계를 등록한다. */
@Configuration(proxyBeanMethods = false)
class ListEndpoints {
    /** 타인 공개 목록을 저장한 개인 관계 조회는 인증된 본인에게만 제공한다. */
    @Bean
    fun savedListsPolicy() = AppEndpointPolicy("GET", "/v1/me/saved-lists")

    /** 본인 목록은 초기화된 회원에게만 제공한다. */
    @Bean
    fun ownedListsPolicy() = AppEndpointPolicy("GET", "/v1/me/lists")

    /** 공개 목록 조회는 선택 인증을 사용하되 잘못된 bearer를 거절한다. */
    @Bean
    fun listDetailPolicy() = AppEndpointPolicy("GET", "/v1/lists/{listId}", authenticationRequired = false)

    /** 공개 항목 조회의 실제 관리 권한은 application에서 다시 확인한다. */
    @Bean
    fun listItemsPolicy() = AppEndpointPolicy("GET", "/v1/lists/{listId}/items", authenticationRequired = false)

    /** 소속 조회는 읽기 POST지만 요청 본문의 일반 앱 검증을 적용한다. */
    @Bean
    fun listMembershipPolicy() = AppEndpointPolicy("POST", "/v1/me/story-memberships/query", maxBodyBytes = 65536)
}
