package com.kostolany.server.collections.api
import com.kostolany.server.collections.application.ListCommands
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
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RestController
import java.util.UUID
/** 생략 기본값만 적용하고 명시 null과 권한 필드를 허용하지 않는다. */
data class CreateListRequest(val operationId: UUID, val name: String, val description: String = "", val visibility: String = "public")

/** 목록 생성의 입력 검증과 실제 application 호출만 담당한다. */
@RestController
class ListCommandController(private val commands: ListCommands) {
    /** 서버가 소유자와 최초 버전을 정하며 명령 성공은 기존 계약의 200으로 반환한다. */
    @PostMapping("/v1/me/lists")
    fun create(@AuthenticationPrincipal identity: VerifiedIdentity, @RequestBody body: CreateListRequest, request: HttpServletRequest): ListMutation {
        PageParameters(request, emptySet())
        if (body.visibility !in setOf("public", "private")) queryInvalid("/visibility")
        return database(true) { commands.create(identity, body.operationId, body.name, body.description, body.visibility) }
    }
}

/** 승인한 목록 생성 경로의 본문 한도를 명시한다. */
@Configuration(proxyBeanMethods = false)
class ListCommandEndpoints {
    /** 일반 앱 JSON 명령의 전송 검증을 연결한다. */
    @Bean
    fun createListPolicy() = AppEndpointPolicy("POST", "/v1/me/lists", maxBodyBytes = 65536)
}
