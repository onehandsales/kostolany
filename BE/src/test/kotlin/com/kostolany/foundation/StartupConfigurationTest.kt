package com.kostolany.foundation

import com.kostolany.server.shared.infrastructure.AuthProperties
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.springframework.boot.WebApplicationType
import org.springframework.boot.builder.SpringApplicationBuilder
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.boot.test.system.CapturedOutput
import org.springframework.boot.test.system.OutputCaptureExtension
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.core.env.StandardEnvironment

/** 실제 Boot 시작 경계에서 설정 실패와 비밀값 비노출을 확인한다. */
@ExtendWith(OutputCaptureExtension::class)
class StartupConfigurationTest {
    /** 유효 설정만 시작하며 미지 필드·숫자 형식 오류의 값은 실패 로그에 남기지 않는다. */
    @Test
    fun bindingFailuresDoNotEchoValues(output: CapturedOutput) {
        val defaults = arrayOf(
            "--app.auth.issuer=https://example.test/auth",
            "--app.auth.jwks=https://example.test/keys",
            "--app.auth.audience=authenticated",
            "--app.auth.algorithms=RS256",
        )
        builder().run(*defaults).use { assertTrue(it.isActive) }
        assertThrows(Exception::class.java) { builder().run() }
        assertThrows(Exception::class.java) { builder().run(*defaults, "--app.auth.unexpected=private-binding-marker") }
        assertThrows(Exception::class.java) { builder().run(*defaults, "--app.auth.read-timeout-millis=private-binding-marker") }
        assertThrows(Exception::class.java) { builder().run(*defaults, "--app.auth.read-timeout-millis=3s") }
        assertThrows(Exception::class.java) { builder().run(*defaults, "--app.auth.clock-skew-seconds=90") }
        assertFalse(output.all.contains("private-binding-marker"))
        assertTrue(output.all.contains("could not be bound safely"))
    }

    /** 네트워크 없이 설정 로딩과 실패 진단만 실제 Boot 경로로 실행한다. */
    private fun builder(): SpringApplicationBuilder {
        val environment = StandardEnvironment()
        environment.propertySources.remove(StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME)
        environment.propertySources.remove(StandardEnvironment.SYSTEM_PROPERTIES_PROPERTY_SOURCE_NAME)
        return SpringApplicationBuilder(ConfigurationFixture::class.java).environment(environment).web(WebApplicationType.NONE).logStartupInfo(false).properties("spring.main.banner-mode=off")
    }
}

/** 제품 설정 타입을 실제로 바인딩하되 DB·Auth 서버에는 연결하지 않는다. */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(AuthProperties::class)
class ConfigurationFixture {
    /** 누락·범위 오류는 객체 생성 시 즉시 거절한다. */
    @Bean
    fun validated(properties: AuthProperties): String {
        properties.validate(false)
        return "validated"
    }
}
