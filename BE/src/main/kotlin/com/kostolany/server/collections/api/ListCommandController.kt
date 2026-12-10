package com.kostolany.server.collections.api
import com.fasterxml.jackson.annotation.JsonSetter
import com.fasterxml.jackson.annotation.Nulls
import com.kostolany.server.collections.application.ListCommands
import com.kostolany.server.collections.application.ListMutation
import com.kostolany.server.collections.application.SavedListCommands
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
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RestController
import java.util.UUID
/** 생략 기본값만 적용하고 명시 null과 권한 필드를 허용하지 않는다. */
data class CreateListRequest(val operationId: UUID, val name: String, val description: String = "", val visibility: String = "public")

/** 부분 갱신의 생략은 유지이며 명시 null은 역직렬화 경계에서 거절한다. */
data class EditListRequest(val operationId: UUID, val expectedVersion: Long, @param:JsonSetter(nulls = Nulls.FAIL) val name: String? = null, @param:JsonSetter(nulls = Nulls.FAIL) val description: String? = null)

/** 공개 선택과 메타 기대 버전만 받고 공개 epoch는 서버가 결정한다. */
data class ListVisibilityRequest(val operationId: UUID, val expectedVersion: Long, val visibility: String)

/** 저장할 때만 공개 세대를 요구하며 생략과 명시 null을 구분한다. */
data class SaveListRequest(val operationId: UUID, val expectedVersion: Long, val saved: Boolean, @param:JsonSetter(nulls = Nulls.FAIL) val expectedPublicEpoch: Long? = null)

/** 목록 생성·메타 수정·공개 변경·삭제의 전송 검사와 application 호출을 담당한다. */
@RestController
class ListCommandController(private val commands: ListCommands, private val savedLists: SavedListCommands) {
    /** 타인 목록 참조 변경은 목록 전체 버전과 별개인 본인 저장 버전을 소비한다. */
    @PutMapping("/v1/me/saved-lists/{listId}")
    fun saved(@PathVariable listId: UUID, @AuthenticationPrincipal identity: VerifiedIdentity, @RequestBody body: SaveListRequest, request: HttpServletRequest): ListMutation {
        PageParameters(request, emptySet())
        listVersion(body.expectedVersion, "/expectedVersion")
        if (body.saved != (body.expectedPublicEpoch != null)) queryInvalid("/expectedPublicEpoch")
        body.expectedPublicEpoch?.let {
            listVersion(it, "/expectedPublicEpoch")
            if (it == 0L) queryInvalid("/expectedPublicEpoch")
        }
        return database(true) { savedLists.set(identity, listId, body.operationId, body.expectedVersion, body.saved, body.expectedPublicEpoch) }
    }

    /** 전체 삭제는 본문 없이 명령 ID와 목록 전체 기대 버전 헤더만 소비한다. */
    @DeleteMapping("/v1/lists/{listId}")
    fun delete(@PathVariable listId: UUID, @AuthenticationPrincipal identity: VerifiedIdentity, request: HttpServletRequest): ListMutation {
        PageParameters(request, emptySet())
        val operation = listUuid(listHeader(request, "Idempotency-Key")!!, "/headers/Idempotency-Key")
        val expected = listHeaderVersion(request, "X-Expected-Version")
        return database(true) { commands.delete(identity, listId, operation, expected) }
    }

    /** 공개 전환은 이름 수정과 같은 메타 버전 경계를 소비한다. */
    @PutMapping("/v1/lists/{listId}/visibility")
    fun visibility(@PathVariable listId: UUID, @AuthenticationPrincipal identity: VerifiedIdentity, @RequestBody body: ListVisibilityRequest, request: HttpServletRequest): ListMutation {
        PageParameters(request, emptySet())
        listVersion(body.expectedVersion, "/expectedVersion")
        if (body.visibility !in setOf("public", "private")) queryInvalid("/visibility")
        return database(true) { commands.visibility(identity, listId, body.operationId, body.expectedVersion, body.visibility) }
    }

    /** 메타 버전을 검사하는 부분 수정만 허용한다. */
    @PatchMapping("/v1/lists/{listId}")
    fun edit(@PathVariable listId: UUID, @AuthenticationPrincipal identity: VerifiedIdentity, @RequestBody body: EditListRequest, request: HttpServletRequest): ListMutation {
        PageParameters(request, emptySet())
        listVersion(body.expectedVersion, "/expectedVersion")
        return database(true) { commands.edit(identity, listId, body.operationId, body.expectedVersion, body.name, body.description) }
    }

    /** 서버가 소유자와 최초 버전을 정하며 명령 성공은 기존 계약의 200으로 반환한다. */
    @PostMapping("/v1/me/lists")
    fun create(@AuthenticationPrincipal identity: VerifiedIdentity, @RequestBody body: CreateListRequest, request: HttpServletRequest): ListMutation {
        PageParameters(request, emptySet())
        if (body.visibility !in setOf("public", "private")) queryInvalid("/visibility")
        return database(true) { commands.create(identity, body.operationId, body.name, body.description, body.visibility) }
    }
}

/** 승인한 목록 관리 경로의 본문 허용 여부와 한도를 명시한다. */
@Configuration(proxyBeanMethods = false)
class ListCommandEndpoints {
    /** 저장 참조 변경에는 일반 JSON 한도와 엄격한 회원 인증을 적용한다. */
    @Bean
    fun saveListPolicy() = AppEndpointPolicy("PUT", "/v1/me/saved-lists/{listId}", maxBodyBytes = 65536)

    /** 전체 삭제는 항목 제거와 마찬가지로 body를 허용하지 않는다. */
    @Bean
    fun deleteListPolicy() = AppEndpointPolicy("DELETE", "/v1/lists/{listId}")

    /** 공개 범위 설정에도 기존 명령의 JSON 전송 검사를 적용한다. */
    @Bean
    fun listVisibilityPolicy() = AppEndpointPolicy("PUT", "/v1/lists/{listId}/visibility", maxBodyBytes = 65536)

    /** 부분 수정도 기존 일반 명령의 JSON 한도를 사용한다. */
    @Bean
    fun editListPolicy() = AppEndpointPolicy("PATCH", "/v1/lists/{listId}", maxBodyBytes = 65536)

    /** 일반 앱 JSON 명령의 전송 검증을 연결한다. */
    @Bean
    fun createListPolicy() = AppEndpointPolicy("POST", "/v1/me/lists", maxBodyBytes = 65536)
}
