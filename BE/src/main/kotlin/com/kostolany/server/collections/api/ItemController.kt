package com.kostolany.server.collections.api
import com.kostolany.server.collections.application.ItemCommands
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
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RestController
import java.util.Collections
import java.util.UUID
/** 소속 추가는 최종 true 상태만 허용하며 목록 구성 버전으로 충돌을 검사한다. */
data class AddItemRequest(val operationId: UUID, val expectedCompositionVersion: Long, val present: Boolean)

/** 복구 원문은 서버 제거 기록에서만 읽고 클라이언트의 위치나 메모를 받지 않는다. */
data class RestoreItemRequest(val operationId: UUID, val removalId: UUID, val scopeId: UUID)

/** 메모 명령은 현재 항목의 수명과 독립 버전을 함께 지정한다. */
data class NoteItemRequest(val operationId: UUID, val incarnation: UUID, val expectedItemVersion: Long, val text: String)

/** 순서 저장은 같은 구성 버전의 모든 항목 ID를 순서가 있는 배열로 받는다. */
data class OrderItemsRequest(val operationId: UUID, val expectedCompositionVersion: Long, val storyIds: List<UUID>)

/** 제거 헤더와 JSON 추가를 분리하여 기존 DELETE 전송 계약을 유지한다. */
@RestController
class ItemController(private val commands: ItemCommands) {
    /** 중복 ID는 입력 오류이며 빠진 항목과 외부 항목은 구성 충돌로 구분한다. */
    @PutMapping("/v1/lists/{listId}/item-order")
    fun order(@PathVariable listId: UUID, @AuthenticationPrincipal identity: VerifiedIdentity, @RequestBody body: OrderItemsRequest, request: HttpServletRequest): ListMutation {
        PageParameters(request, emptySet())
        listVersion(body.expectedCompositionVersion, "/expectedCompositionVersion")
        if (body.storyIds.size != body.storyIds.toSet().size) queryInvalid("/storyIds")
        return database(true) { commands.order(identity, listId, body.operationId, body.expectedCompositionVersion, body.storyIds) }
    }

    /** 메모 제거도 문자열 입력으로 받고 명시적 null은 허용하지 않는다. */
    @PutMapping("/v1/lists/{listId}/items/{storyId}/note")
    fun note(@PathVariable listId: UUID, @PathVariable storyId: UUID, @AuthenticationPrincipal identity: VerifiedIdentity, @RequestBody body: NoteItemRequest, request: HttpServletRequest): ListMutation {
        PageParameters(request, emptySet())
        listVersion(body.expectedItemVersion, "/expectedItemVersion")
        return database(true) { commands.note(identity, listId, storyId, body.operationId, body.incarnation, body.expectedItemVersion, body.text) }
    }

    /** false를 숨은 제거 명령으로 해석하지 않는다. */
    @PutMapping("/v1/lists/{listId}/items/{storyId}")
    fun add(@PathVariable listId: UUID, @PathVariable storyId: UUID, @AuthenticationPrincipal identity: VerifiedIdentity, @RequestBody body: AddItemRequest, request: HttpServletRequest): ListMutation {
        PageParameters(request, emptySet())
        if (!body.present) queryInvalid("/present")
        listVersion(body.expectedCompositionVersion, "/expectedCompositionVersion")
        return database(true) { commands.add(identity, listId, storyId, body.operationId, body.expectedCompositionVersion) }
    }

    /** 생략된 scope만 Undo 없음으로 처리하고 빈 값·중복 헤더를 거절한다. */
    @DeleteMapping("/v1/lists/{listId}/items/{storyId}")
    fun remove(@PathVariable listId: UUID, @PathVariable storyId: UUID, @AuthenticationPrincipal identity: VerifiedIdentity, request: HttpServletRequest): ListMutation {
        PageParameters(request, emptySet())
        val operation = listUuid(listHeader(request, "Idempotency-Key")!!, "/headers/Idempotency-Key")
        val version = listHeaderVersion(request, "X-Expected-Composition-Version")
        val incarnation = listUuid(listHeader(request, "X-Item-Incarnation")!!, "/headers/X-Item-Incarnation")
        val scope = listHeader(request, "X-Library-Scope-Id", false)?.let { listUuid(it, "/headers/X-Library-Scope-Id") }
        return database(true) { commands.remove(identity, listId, storyId, operation, version, incarnation, scope) }
    }

    /** 기존 제거의 식별자와 작업 수명만 받아 새로운 복구 명령을 실행한다. */
    @PostMapping("/v1/lists/{listId}/item-restorations")
    fun restore(@PathVariable listId: UUID, @AuthenticationPrincipal identity: VerifiedIdentity, @RequestBody body: RestoreItemRequest, request: HttpServletRequest): ListMutation {
        PageParameters(request, emptySet())
        return database(true) { commands.restore(identity, listId, body.operationId, body.removalId, body.scopeId) }
    }
}

/** 제거·목록 삭제 헤더 원문을 공개하지 않고 단일값 여부를 확인한다. */
fun listHeader(request: HttpServletRequest, name: String, required: Boolean = true): String? {
    val values = Collections.list(request.getHeaders(name))
    if (values.isEmpty() && !required) return null
    if (values.size != 1 || values[0].isEmpty() || values[0] == "null") queryInvalid("/headers/$name")
    return values.single()
}

/** DELETE의 기대 버전은 정규 십진 안전 정수 헤더로만 받는다. */
fun listHeaderVersion(request: HttpServletRequest, name: String): Long {
    val text = listHeader(request, name)!!
    if (!text.matches(Regex("0|[1-9][0-9]*"))) queryInvalid("/headers/$name")
    val version = text.toLongOrNull() ?: queryInvalid("/headers/$name")
    listVersion(version, "/headers/$name")
    return version
}

/** JSON과 헤더의 버전을 동일한 안전 정수 범위로 검사한다. */
fun listVersion(value: Long, path: String) {
    if (value !in 0..9007199254740991) queryInvalid(path)
}

/** 실제 항목 변경 경로에만 전송·인증 정책을 등록한다. */
@Configuration(proxyBeanMethods = false)
class ItemEndpoints {
    /** 전체 ID 배열은 기존 JSON 요청의 2MiB 상한을 적용한다. */
    @Bean
    fun itemOrderPolicy() = AppEndpointPolicy("PUT", "/v1/lists/{listId}/item-order", maxBodyBytes = 2 * 1024 * 1024)

    /** JSON 이스케이프 원문 한도와 정규 메모의 바이트 한도를 별도로 검사한다. */
    @Bean
    fun itemNotePolicy() = AppEndpointPolicy("PUT", "/v1/lists/{listId}/items/{storyId}/note", maxBodyBytes = 2 * 1024 * 1024)

    /** 추가 명령은 제한된 JSON 본문을 사용한다. */
    @Bean
    fun itemAddPolicy() = AppEndpointPolicy("PUT", "/v1/lists/{listId}/items/{storyId}", maxBodyBytes = 65536)

    /** 제거는 헤더만 사용하므로 본문을 허용하지 않는다. */
    @Bean
    fun itemRemovePolicy() = AppEndpointPolicy("DELETE", "/v1/lists/{listId}/items/{storyId}")

    /** 복구 명령의 JSON 본문만 제한된 크기로 허용한다. */
    @Bean
    fun itemRestorePolicy() = AppEndpointPolicy("POST", "/v1/lists/{listId}/item-restorations", maxBodyBytes = 65536)
}
