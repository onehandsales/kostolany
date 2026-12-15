package com.kostolany.reading

import com.fasterxml.jackson.databind.ObjectMapper
import com.kostolany.server.media.application.AudioInputLimit
import com.kostolany.server.media.application.AudioSynthesis
import com.kostolany.server.media.application.AudioSynthesizer
import com.kostolany.server.media.application.BoundAudioVoice
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.context.annotation.Bean
import org.springframework.core.env.Environment
import java.net.InetSocketAddress
import java.net.URI
import java.net.URLEncoder
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.file.Files
import java.nio.file.Path
import java.time.Duration
import java.time.Instant
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.Executor
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/** 실제 네트워크 경계에서 합성 접수와 비공개 Storage를 제어하는 시험 대역이다. */
internal class AudioHttpFixture(private val mapper: ObjectMapper) : AutoCloseable {
    private val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    private val accepted = ConcurrentHashMap.newKeySet<String>()
    val objects = ConcurrentHashMap<String, ByteArray>()
    val inputs = ConcurrentLinkedQueue<String>()
    val starts = AtomicInteger()
    val inspections = AtomicInteger()
    val signs = AtomicInteger()
    val creations = AtomicInteger()
    val origin = "http://127.0.0.1:${server.address.port}"
    var now: () -> Instant = Instant::now

    @Volatile var mode = "normal"

    @Volatile var beforeSign: (() -> Unit)? = null

    @Volatile var afterStart: (() -> Unit)? = null
    private val mpeg by lazy(::generateTone)

    /** 임시 포트의 시험 서버에 유료 전송과 객체 저장 경로를 등록한다. */
    fun start(executor: Executor) {
        check(mpeg.isNotEmpty())
        server.executor = executor
        server.createContext("/") { exchange -> exchange.use { respond(exchange) } }
        server.start()
    }

    /** 고정 오디오 fixture와 외부 호출 관측을 다음 시험에서 분리한다. */
    fun reset() {
        accepted.clear()
        objects.clear()
        inputs.clear()
        starts.set(0)
        inspections.set(0)
        signs.set(0)
        creations.set(0)
        mode = "normal"
        beforeSign = null
        afterStart = null
        now = Instant::now
    }

    /** 시험 자원이 열려 있는 동안에도 로컬 다이얼로그 밖의 주소는 사용하지 않는다. */
    private fun respond(exchange: HttpExchange) {
        val path = exchange.requestURI.path
        when {
            path == "/synthesis" && exchange.requestMethod == "POST" -> {
                val input = mapper.readTree(exchange.requestBody)
                val locator = input["locator"].asText()
                inputs.add(input["text"].asText())
                starts.incrementAndGet()
                if (mode !in setOf("unsent", "lost-no-proof")) accepted.add(locator)
                afterStart?.invoke()
                when (mode) {
                    "lost", "lost-no-proof" -> exchange.close()
                    "unsent" -> send(exchange, 503, "{}".encodeToByteArray())
                    "malformed" -> send(exchange, 200, "not-audio".encodeToByteArray(), "audio/mpeg")
                    "accepted", "still-pending" -> send(exchange, 202, """{"taskId":"confirmed-task"}""".encodeToByteArray())
                    else -> send(exchange, 200, mpeg, "audio/mpeg")
                }
            }
            path == "/synthesis/result" && exchange.requestMethod == "GET" -> {
                inspections.incrementAndGet()
                val query = exchange.requestURI.rawQuery?.substringAfter("locator=")?.substringBefore('&').orEmpty()
                val locator = java.net.URLDecoder.decode(query, Charsets.UTF_8)
                if (locator in accepted && mode == "still-pending") {
                    send(exchange, 202, """{"taskId":"confirmed-task"}""".encodeToByteArray())
                } else if (locator in accepted) {
                    send(exchange, 200, mpeg, "audio/mpeg")
                } else {
                    send(exchange, 404, "{}".encodeToByteArray())
                }
            }
            path.startsWith("/storage/v1/object/authenticated/private-audio/") -> {
                val bytes = objects[path.substringAfter("private-audio/")]
                if (bytes != null) {
                    send(exchange, 200, bytes, "audio/mpeg")
                } else {
                    send(exchange, 404, """{"code":"NoSuchKey"}""".encodeToByteArray())
                }
            }
            path.startsWith("/storage/v1/object/sign/private-audio/") || path.startsWith("/storage/v1/object/sign/private-final/") -> {
                val objectName = path.substringAfter("/storage/v1/object/sign/")
                val key = objectName.substringAfter('/')
                if (exchange.requestMethod == "GET") {
                    val bytes = checkNotNull(objects[key])
                    send(exchange, 200, bytes, "image/png")
                    return
                }
                signs.incrementAndGet()
                val ttl = mapper.readTree(exchange.requestBody)["expiresIn"].asLong()
                beforeSign?.invoke()
                check(ttl in 1..60)
                if (!objects.containsKey(key)) {
                    send(exchange, 404, """{"code":"NoSuchKey"}""".encodeToByteArray())
                } else {
                    val issued = now().epochSecond
                    val relative = path.removePrefix("/storage/v1")
                    val claims = """{"url":"$objectName","iat":$issued,"exp":${issued + ttl}}"""
                    val signer = Base64.getUrlEncoder().withoutPadding()
                    val token = signer.encodeToString("""{"alg":"HS256"}""".encodeToByteArray()) + "." + signer.encodeToString(claims.encodeToByteArray()) + ".test"
                    send(exchange, 200, mapper.writeValueAsBytes(mapOf("signedURL" to "$relative?token=$token")))
                }
            }
            path.startsWith("/storage/v1/object/private-audio/") && exchange.requestMethod == "POST" -> {
                check(exchange.requestHeaders.getFirst("x-upsert") == "false")
                creations.incrementAndGet()
                val inserted = objects.putIfAbsent(path.substringAfter("private-audio/"), exchange.requestBody.readBytes()) == null
                send(exchange, if (inserted) 201 else 409, "{}".encodeToByteArray())
            }
            else -> send(exchange, 404, "{}".encodeToByteArray())
        }
    }

    /** 제품 어댑터가 지정한 실제 HTTP 상태와 바이트를 돌려준다. */
    private fun send(exchange: HttpExchange, status: Int, bytes: ByteArray, type: String = "application/json") {
        exchange.responseHeaders.set("Content-Type", type)
        exchange.sendResponseHeaders(status, bytes.size.toLong())
        exchange.responseBody.use { it.write(bytes) }
    }

    /** 호출 횟수를 검증할 수 있도록 합성 음성 대신 공개되지 않는 시험 톤을 생성한다. */
    private fun generateTone(): ByteArray {
        val target = Files.createTempFile("kostolany-audio-test-", ".mp3")
        try {
            val process = ProcessBuilder(
                testFfmpeg(), "-nostdin", "-loglevel", "error", "-y", "-f", "lavfi", "-i",
                "sine=frequency=440:duration=0.12", "-codec:a", "libmp3lame", target.toString(),
            ).redirectError(ProcessBuilder.Redirect.DISCARD).start()
            try {
                check(process.waitFor(10, TimeUnit.SECONDS) && process.exitValue() == 0)
                return Files.readAllBytes(target)
            } finally {
                if (process.isAlive) process.destroyForcibly()
            }
        } finally {
            Files.deleteIfExists(target)
        }
    }

    /** 루프백 대역만 종료한다. */
    override fun close() = server.stop(0)
}

/** 시험에 설치된 실제 FFmpeg 경로를 정규화한다. */
internal fun testFfmpeg(): String = System.getenv("PATH").orEmpty().split(java.io.File.pathSeparator).map { Path.of(it, "ffmpeg") }
    .first { it.isAbsolute && Files.isExecutable(it) }.toString()

/** 제품에 포함되지 않는 제어 대역 어댑터만 별도 테스트 구성에 등록한다. */
@TestConfiguration(proxyBeanMethods = false)
@ConditionalOnProperty("app.test-audio.origin")
internal class ReadingAudioTestConfiguration {
    /** 루프백 계약으로 공급자 중립 음원 경계를 실제 HTTP와 연결한다. */
    @Bean
    fun fixtureAudioSynthesizer(environment: Environment, mapper: ObjectMapper): AudioSynthesizer = HttpFixtureSynthesizer(URI(environment.getRequiredProperty("app.test-audio.origin")), mapper)
}

/** 운영 어댑터의 가정을 추가하지 않고 합성 접수와 조회를 분리해 시험한다. */
private class HttpFixtureSynthesizer(private val origin: URI, private val mapper: ObjectMapper) : AudioSynthesizer {
    private val client = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER).build()

    /** 지정된 합성 실험에서 언어와 한도 미지원의 분기를 제어한다. */
    override fun limit(binding: BoundAudioVoice, text: String): AudioInputLimit? = AudioInputLimit(32, 96).takeIf { !text.contains("Unsupported fixture") }

    /** 합성 요청은 로컬 대역의 고정 주소에서 한 번만 실행한다. */
    override fun start(binding: String, text: String, outputLocator: String): AudioSynthesis = send(
        HttpRequest.newBuilder(origin.resolve("/synthesis")).timeout(Duration.ofSeconds(4)).header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofByteArray(mapper.writeValueAsBytes(mapOf("binding" to binding, "text" to text, "locator" to outputLocator)))).build(),
    )

    /** 식별자를 보존한 조회로만 예약 결과를 확인한다. */
    override fun inspect(taskId: String?, outputLocator: String): AudioSynthesis {
        val query = URLEncoder.encode(outputLocator, Charsets.UTF_8)
        return send(HttpRequest.newBuilder(origin.resolve("/synthesis/result?locator=$query&task=${taskId.orEmpty()}")).timeout(Duration.ofSeconds(4)).GET().build())
    }

    /** 성공 바이트, 접수 식별자, 미전송·결과 불명을 테스트에서 구분한다. */
    private fun send(request: HttpRequest): AudioSynthesis {
        val response = client.send(request, HttpResponse.BodyHandlers.ofByteArray())
        return when (response.statusCode()) {
            200 -> AudioSynthesis.Output(response.body())
            202 -> AudioSynthesis.Accepted(mapper.readTree(response.body())["taskId"].asText())
            503 -> AudioSynthesis.NotSent
            else -> AudioSynthesis.Uncertain
        }
    }
}
