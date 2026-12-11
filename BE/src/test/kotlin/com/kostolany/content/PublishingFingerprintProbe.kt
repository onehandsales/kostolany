package com.kostolany.content

import com.kostolany.server.shared.infrastructure.SnapshotPages
import org.aopalliance.intercept.MethodInterceptor
import org.springframework.aop.framework.ProxyFactory
import org.springframework.beans.factory.config.BeanPostProcessor
import java.util.concurrent.atomic.AtomicReference

/** 실제 사전 지문 생성 시간을 초안 시험 컨텍스트에서만 관측한다. */
class PublishingFingerprintProbe : BeanPostProcessor {
    /** 단일 HTTP 요청의 측정 동안만 경과 시간을 수집하는 연결점이다. */
    companion object {
        val elapsed = AtomicReference<((Long) -> Unit)?>()
    }

    /** 제품 지문 호출을 그대로 실행하며 활성화된 시험에서만 시간을 전달한다. */
    override fun postProcessAfterInitialization(bean: Any, beanName: String): Any {
        if (bean !is SnapshotPages) return bean
        val factory = ProxyFactory(bean)
        factory.isProxyTargetClass = true
        factory.addAdvice(
            MethodInterceptor { invocation ->
                val receiver = elapsed.get()
                if (receiver == null || invocation.method.name != "catalogVersion") return@MethodInterceptor invocation.proceed()
                val started = System.nanoTime()
                invocation.proceed().also { receiver(System.nanoTime() - started) }
            },
        )
        return factory.proxy
    }
}
