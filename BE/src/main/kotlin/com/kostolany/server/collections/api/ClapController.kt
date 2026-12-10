package com.kostolany.server.collections.api
import com.kostolany.server.catalog.application.Target
import com.kostolany.server.collections.application.ClapCommands
import com.kostolany.server.collections.application.ClapQueries
import com.kostolany.server.collections.application.ListMutation
import com.kostolany.server.community.application.Clap
import com.kostolany.server.shared.api.AppEndpointPolicy
import com.kostolany.server.shared.api.PageParameters
import com.kostolany.server.shared.api.queryInvalid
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
/** 박수 명령은 절대 기여 수 대신 한 번 추가 또는 본인 전체 초기화 의도를 받는다. */
data class ClapCommandRequest(val operationId: UUID, val expectedContributionVersion: Long, val action: String)

/** 박수 조회의 전송 입력만 해석하고 권한과 집계는 application에 위임한다. */
@RestController
class ClapController(private val queries: ClapQueries, private val commands: ClapCommands) {
    /** 엄격한 입력을 검사하고 실제 쓰기는 기존 제한된 거래 재시도 안에서 실행한다. */
    @PostMapping("/v1/reaction-targets/{kind}/{targetId}/clap-commands")
    fun command(@PathVariable kind: String, @PathVariable targetId: UUID, @AuthenticationPrincipal identity: VerifiedIdentity, @RequestBody body: ClapCommandRequest, request: HttpServletRequest): ListMutation {
        PageParameters(request, emptySet())
        val target = clapTarget(kind, targetId)
        listVersion(body.expectedContributionVersion, "/expectedContributionVersion")
        if (body.action !in setOf("addOne", "resetMine")) queryInvalid("/action")
        return database(true) { commands.command(identity.authSubject, target, body.operationId, body.expectedContributionVersion, body.action) }
    }

    /** 선택 인증에서도 잘못된 bearer는 guest로 낮추지 않는다. */
    @GetMapping("/v1/reaction-targets/{kind}/{targetId}/claps")
    fun read(@PathVariable kind: String, @PathVariable targetId: UUID, @AuthenticationPrincipal identity: VerifiedIdentity?, request: HttpServletRequest): Clap {
        PageParameters(request, emptySet())
        val target = clapTarget(kind, targetId)
        return database(false) { queries.read(identity?.authSubject, target) }
    }
}

/** 대상 종류는 정해진 두 값만 허용하며 같은 식별자를 다른 대상으로 합치지 않는다. */
fun clapTarget(kind: String, id: UUID): Target {
    if (kind !in setOf("story", "list")) queryInvalid("/kind")
    return Target(kind, id)
}

/** 제품 박수 경로의 인증과 전송 정책을 실제 보안 필터에 등록한다. */
@Configuration(proxyBeanMethods = false)
class ClapEndpoints {
    /** 추가와 초기화는 인증된 회원의 같은 명령 경로와 일반 본문 한도를 사용한다. */
    @Bean
    fun clapCommandPolicy() = AppEndpointPolicy("POST", "/v1/reaction-targets/{kind}/{targetId}/clap-commands", maxBodyBytes = 65536)

    /** 현재 공개 대상의 박수 조회는 guest를 허용하고 GET 본문은 거절한다. */
    @Bean
    fun clapReadPolicy() = AppEndpointPolicy("GET", "/v1/reaction-targets/{kind}/{targetId}/claps", authenticationRequired = false)
}
