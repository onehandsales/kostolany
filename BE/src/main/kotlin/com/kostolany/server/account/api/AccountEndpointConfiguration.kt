package com.kostolany.server.account.api

import com.kostolany.server.shared.api.AppEndpointPolicy
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

/** 구현한 계정 API에만 기존 인증 필터와 본문 제한을 연결한다. */
@Configuration(proxyBeanMethods = false)
class AccountEndpointConfiguration {
    /** 현재 계정 조회는 인증 필수이며 본문을 허용하지 않는다. */
    @Bean
    fun mePolicy(): AppEndpointPolicy = AppEndpointPolicy("GET", "/v1/me")

    /** bootstrap 본문에는 기존 64KiB 전송 상한을 적용한다. */
    @Bean
    fun bootstrapPolicy(): AppEndpointPolicy = AppEndpointPolicy("PUT", "/v1/me/bootstrap", maxBodyBytes = 65536)

    /** 본인 프로필 조회에 인증과 본문 없음 계약을 적용한다. */
    @Bean
    fun profileReadPolicy(): AppEndpointPolicy = AppEndpointPolicy("GET", "/v1/me/profile")

    /** 최종 프로필 Save에 인증과 작은 JSON 본문 상한을 적용한다. */
    @Bean
    fun profileSavePolicy(): AppEndpointPolicy = AppEndpointPolicy("PUT", "/v1/me/profile", maxBodyBytes = 65536)

    /** 기본 읽기 수준 조회는 인증 필수이고 요청 본문을 받지 않는다. */
    @Bean
    fun readingReadPolicy(): AppEndpointPolicy = AppEndpointPolicy("GET", "/v1/me/preferences/reading")

    /** 기본 수준 변경은 기존 계정 JSON 전송 한도를 따른다. */
    @Bean
    fun readingSavePolicy(): AppEndpointPolicy = AppEndpointPolicy("PUT", "/v1/me/preferences/reading", maxBodyBytes = 65536)

    /** 표시 설정의 본인 조회만 인증 경로로 등록한다. */
    @Bean
    fun displayReadPolicy(): AppEndpointPolicy = AppEndpointPolicy("GET", "/v1/me/preferences/display")

    /** 전체 표시 snapshot의 저장에 기존 인증과 본문 상한을 적용한다. */
    @Bean
    fun displaySavePolicy(): AppEndpointPolicy = AppEndpointPolicy("PUT", "/v1/me/preferences/display", maxBodyBytes = 65536)
}
