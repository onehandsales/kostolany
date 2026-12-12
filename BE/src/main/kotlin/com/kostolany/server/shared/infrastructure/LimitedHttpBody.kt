package com.kostolany.server.shared.infrastructure

import java.io.ByteArrayOutputStream
import java.net.http.HttpResponse
import java.nio.ByteBuffer
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CompletionStage
import java.util.concurrent.Flow

/** 공급자 응답이 정해진 바이트를 넘으면 수집을 중단했음을 전달한다. */
internal class HttpBodyLimitExceeded : IllegalStateException("Provider response size exceeded")

/** 외부 HTTP의 바이트 수를 실제 수신 중 제한하여 상한 초과 응답을 보관하지 않는다. */
internal class LimitedHttpBody(private val maximumBytes: Int) : HttpResponse.BodySubscriber<ByteArray> {
    private val result = CompletableFuture<ByteArray>()
    private val bytes = ByteArrayOutputStream()
    private lateinit var subscription: Flow.Subscription

    /** 완성된 바이트 또는 수집 실패를 HTTP future에 전달한다. */
    override fun getBody(): CompletionStage<ByteArray> = result

    /** 다음 묶음을 하나씩 요청해 메모리에 들어올 양을 제한한다. */
    override fun onSubscribe(value: Flow.Subscription) {
        subscription = value
        subscription.request(1)
    }

    /** 스트림 전체 크기를 확인하고 초과한 묶음에서는 추가 할당을 하지 않는다. */
    override fun onNext(items: List<ByteBuffer>) {
        if (bytes.size().toLong() + items.sumOf { it.remaining().toLong() } > maximumBytes) {
            subscription.cancel()
            result.completeExceptionally(HttpBodyLimitExceeded())
            return
        }
        items.forEach { buffer ->
            val chunk = ByteArray(buffer.remaining())
            buffer.get(chunk)
            bytes.write(chunk)
        }
        subscription.request(1)
    }

    /** 공급자 원문 없이 수집 실패를 호출자에게 전달한다. */
    override fun onError(failure: Throwable) {
        result.completeExceptionally(failure)
    }

    /** 완료한 응답만 파서에서 읽을 수 있게 한다. */
    override fun onComplete() {
        result.complete(bytes.toByteArray())
    }
}
