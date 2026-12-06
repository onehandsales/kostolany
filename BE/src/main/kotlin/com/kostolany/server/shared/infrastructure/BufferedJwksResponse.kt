package com.kostolany.server.shared.infrastructure

import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatusCode
import org.springframework.http.client.ClientHttpResponse
import java.io.ByteArrayInputStream
import java.io.InputStream

/** 제한된 크기로 읽고 검증한 JWKS만 다시 읽을 수 있게 전달한다. */
class BufferedJwksResponse(private val original: ClientHttpResponse, private val bytes: ByteArray) : ClientHttpResponse {
    /** 검증한 응답의 상태 코드를 그대로 유지한다. */
    override fun getStatusCode(): HttpStatusCode = original.statusCode

    /** 공급자 상태 설명을 호출자 로그에 추가하지 않고 인터페이스에만 전달한다. */
    override fun getStatusText(): String = original.statusText

    /** 반복 파싱 시에도 이미 제한한 바이트 밖의 네트워크 입력을 읽지 않는다. */
    override fun getBody(): InputStream = ByteArrayInputStream(bytes)

    /** 원본 응답의 헤더를 별도 변경 없이 제공한다. */
    override fun getHeaders(): HttpHeaders = original.headers

    /** RestTemplate 소비가 끝나면 원본 연결 자원을 해제한다. */
    override fun close() {
        original.close()
    }
}
