package com.kostolany.server.shared.infrastructure

import org.springframework.boot.context.properties.ConfigurationPropertiesBindException
import org.springframework.boot.diagnostics.AbstractFailureAnalyzer
import org.springframework.boot.diagnostics.FailureAnalysis
import org.springframework.core.Ordered

/** 잘못된 설정의 값이 Boot 실패 설명에 출력되지 않도록 바인딩 진단을 제한한다. */
class SafeConfigurationFailureAnalyzer :
    AbstractFailureAnalyzer<ConfigurationPropertiesBindException>(),
    Ordered {
    /** 타입·미지 필드 실패는 설정 종류만 알리고 원문 값이나 내부 바인딩 객체를 공개하지 않는다. */
    override fun analyze(rootFailure: Throwable, cause: ConfigurationPropertiesBindException): FailureAnalysis = FailureAnalysis(
        "Application configuration could not be bound safely.",
        "Check the documented property names, required values and numeric units without printing secrets.",
        IllegalStateException("Configuration binding rejected"),
    )

    /** 값까지 보여주는 기본 분석기보다 먼저 적용한다. */
    override fun getOrder(): Int = Ordered.HIGHEST_PRECEDENCE
}
