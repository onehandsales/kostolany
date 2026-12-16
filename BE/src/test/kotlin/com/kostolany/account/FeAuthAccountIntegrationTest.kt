package com.kostolany.account

import com.fasterxml.jackson.databind.ObjectMapper
import com.kostolany.foundation.IsolatedDatabase
import com.nimbusds.jose.JWSAlgorithm
import com.nimbusds.jose.JWSHeader
import com.nimbusds.jose.crypto.RSASSASigner
import com.nimbusds.jose.jwk.JWKSet
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator
import com.nimbusds.jwt.JWTClaimsSet
import com.nimbusds.jwt.SignedJWT
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.springframework.boot.SpringBootConfiguration
import org.springframework.boot.autoconfigure.EnableAutoConfiguration
import org.springframework.boot.builder.SpringApplicationBuilder
import org.springframework.boot.context.properties.ConfigurationPropertiesScan
import org.springframework.boot.web.servlet.context.ServletWebServerApplicationContext
import org.springframework.context.annotation.ComponentScan
import org.springframework.jdbc.core.JdbcTemplate
import java.net.InetSocketAddress
import java.nio.file.Path
import java.time.Instant
import java.util.Date
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/** FE 제품 adapter에서 실제 Spring 인증·bootstrap·온보딩 조회와 현재 기기 로그아웃까지 검증한다. */
@Tag("integration")
class FeAuthAccountIntegrationTest {
    /** 공급자만 대체하고 제품 FE와 HTTP·DB는 유지하여 응답 유실 뒤 자연키 복구를 확인한다. */
    @Test
    fun frontendRecoversCommittedBootstrapWithoutRepeatingOtp() = runFrontend(false)

    /** 관심사·팔로우·진행의 실제 커밋과 응답 유실·재시작 복구를 제품 FE로 확인한다. */
    @Test
    fun frontendResumesOnboardingAndRecoversLostWrites() = runFrontend(true)

    /** 프로필의 정규 값 저장·CAS·응답 유실과 앱 재시작 후 동일 명령 복구를 실제 HTTP로 확인한다. */
    @Test
    fun frontendSavesProfileAndRecoversCommittedWrites() = runFrontend(false, true)

    /** 같은 인증 대역과 전용 DB에서 선택한 FE 업무 시나리오만 실행한다. */
    private fun runFrontend(onboarding: Boolean, profile: Boolean = false) {
        val mapper = ObjectMapper()
        val subject = UUID.randomUUID()
        val key = RSAKeyGenerator(2048).keyID("fe-auth-isolated").generate()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val workers = Executors.newCachedThreadPool()
        val counts = ConcurrentHashMap<String, AtomicInteger>()
        val issuer = "http://127.0.0.1:${server.address.port}/auth/v1"
        val user = mapOf("id" to subject.toString(), "email" to "synthetic@example.test", "user_metadata" to mapOf("name" to "격리 연결 독자"))
        val jwt = SignedJWT(
            JWSHeader.Builder(JWSAlgorithm.RS256).keyID(key.keyID).build(),
            JWTClaimsSet.Builder()
                .subject(subject.toString()).issuer(issuer).audience("authenticated").claim("role", "authenticated")
                .claim("session_id", UUID.randomUUID().toString()).issueTime(Date()).expirationTime(Date.from(Instant.now().plusSeconds(3600))).build(),
        )
        jwt.sign(RSASSASigner(key))
        server.executor = workers
        server.createContext("/auth/v1/") { exchange ->
            val route = exchange.requestURI.path.removePrefix("/auth/v1/")
            counts.computeIfAbsent(route) { AtomicInteger() }.incrementAndGet()
            if (route != "keys" && exchange.requestHeaders.getFirst("apikey") != "sb_publishable_synthetic") {
                respond(exchange, 403, "{}")
            } else {
                when (route) {
                    "keys" -> respond(exchange, 200, JWKSet(key.toPublicJWK()).toString())
                    "otp" -> {
                        val body = mapper.readTree(exchange.requestBody)
                        assertEquals(true, body["create_user"].asBoolean())
                        respond(exchange, 200, "{}")
                    }
                    "verify" -> {
                        val body = mapper.readTree(exchange.requestBody)
                        if (body["token"].asText() != "123456" || body["type"].asText() != "email") {
                            respond(exchange, 400, "{}")
                        } else {
                            respond(
                                exchange,
                                200,
                                mapper.writeValueAsString(
                                    mapOf(
                                        "access_token" to jwt.serialize(),
                                        "refresh_token" to UUID.randomUUID().toString(),
                                        "expires_in" to 3600,
                                        "expires_at" to Instant.now().plusSeconds(3600).epochSecond,
                                        "token_type" to "bearer",
                                        "user" to user,
                                    ),
                                ),
                            )
                        }
                    }
                    "user" -> if (exchange.requestHeaders.getFirst("Authorization") != "Bearer ${jwt.serialize()}") {
                        respond(exchange, 401, "{}")
                    } else {
                        respond(exchange, 200, mapper.writeValueAsString(user))
                    }
                    "logout" -> {
                        assertEquals("scope=local", exchange.requestURI.query)
                        assertEquals("Bearer ${jwt.serialize()}", exchange.requestHeaders.getFirst("Authorization"))
                        respond(exchange, 204, "")
                    }
                    else -> respond(exchange, 404, "{}")
                }
            }
        }
        server.start()
        try {
            IsolatedDatabase().use { db ->
                db.install()
                db.admin().use { connection ->
                    connection.prepareStatement("INSERT INTO auth.users(id) VALUES (?)").use { statement ->
                        statement.setObject(1, subject)
                        statement.executeUpdate()
                    }
                }
                if (onboarding) {
                    val fixture = JdbcTemplate(db.runtime)
                    repeat(38) { index ->
                        fixture.update("INSERT INTO app.topic(id,name,publishing_search_key,catalog_position) VALUES(?,?,?,?)", UUID.randomUUID(), "격리 주제 $index", "topic$index", index)
                    }
                    val publication = UUID.randomUUID()
                    fixture.update("INSERT INTO app.publication(id,name) VALUES(?,?)", publication, "격리 발행물")
                    fixture.update("INSERT INTO app.discovery_placement(id,context_kind,slot,target_kind,publication_id,position) VALUES(?,'global','onboarding','publication',?,0)", UUID.randomUUID(), publication)
                }
                val properties = db.runtimeProperties()
                val context = SpringApplicationBuilder(FeAuthTestApplication::class.java).profiles("test").properties(
                    mapOf(
                        "server.port" to "0", "server.address" to "127.0.0.1", "spring.main.banner-mode" to "off",
                        "app.database.url" to properties.url, "app.database.username" to properties.username, "app.database.password" to properties.password,
                        "app.auth.issuer" to issuer, "app.auth.jwks" to "$issuer/keys", "app.auth.audience" to "authenticated", "app.auth.algorithms" to "RS256",
                        "app.pagination.signing-key" to java.util.Base64.getEncoder().encodeToString(java.security.SecureRandom().generateSeed(32)),
                        "app.auth-user.publishable-key" to "sb_publishable_synthetic",
                    ),
                ).run("--server.port=0", "--server.address=127.0.0.1") as ServletWebServerApplicationContext
                context.use {
                    println("FE connection fixture authAndJwks=127.0.0.1:${server.address.port} spring=127.0.0.1:${context.webServer.port}")
                    val root = Path.of(System.getProperty("project.root"))
                    val script = when {
                        profile -> "test/connectedProfileHttp.cjs"
                        onboarding -> "test/connectedOnboardingHttp.cjs"
                        else -> "test/connectedAuthHttp.cjs"
                    }
                    val process = ProcessBuilder("node", script).directory(root.resolve("../FE").toFile()).redirectErrorStream(true).start()
                    try {
                        process.outputStream.use { output ->
                            output.write(
                                mapper.writeValueAsBytes(
                                    mapOf(
                                        "authUrl" to "http://127.0.0.1:${server.address.port}",
                                        "apiOrigin" to "http://127.0.0.1:${context.webServer.port}",
                                        "publishableKey" to "sb_publishable_synthetic",
                                    ),
                                ),
                            )
                        }
                        assertTrue(process.waitFor(45, TimeUnit.SECONDS), "FE HTTP process exceeded its bounded deadline")
                        val report = process.inputStream.bufferedReader().readText()
                        assertEquals(0, process.exitValue(), report)
                        val result = mapper.readTree(report)
                        assertTrue(result["success"].asBoolean())
                        val sql = JdbcTemplate(db.runtime)
                        assertEquals(1, sql.queryForObject("SELECT count(*) FROM app.app_user WHERE auth_subject=?", Int::class.java, subject))
                        assertEquals(if (onboarding) 1 else 0, sql.queryForObject("SELECT count(*) FROM app.onboarding_progress", Int::class.java))
                        if (onboarding) {
                            assertEquals("complete", sql.queryForObject("SELECT step FROM app.onboarding_progress", String::class.java))
                            assertEquals(9, sql.queryForObject("SELECT count(*) FROM app.command_receipt", Int::class.java))
                        } else if (profile) {
                            assertEquals(5, sql.queryForObject("SELECT count(*) FROM app.command_receipt WHERE command_kind='account.profile.save'", Int::class.java))
                            assertEquals(6L, sql.queryForObject("SELECT version FROM app.profile", Long::class.java))
                            assertEquals("재시작 복구", sql.queryForObject("SELECT name FROM app.profile", String::class.java))
                            println("FE profile actual HTTP verification: ${result["profileSamples"]} samples, ${result["counterexamples"]} rejected counterexamples")
                        } else {
                            assertEquals(0, sql.queryForObject("SELECT count(*) FROM app.command_receipt", Int::class.java))
                        }
                        assertEquals(1, counts["otp"]?.get())
                        assertEquals(1, counts["verify"]?.get())
                        assertEquals(1, counts["logout"]?.get())
                        assertEquals(null, counts["token"])
                    } finally {
                        process.destroyForcibly()
                        assertTrue(process.waitFor(5, TimeUnit.SECONDS))
                    }
                }
            }
        } finally {
            server.stop(0)
            workers.shutdownNow()
            assertTrue(workers.awaitTermination(5, TimeUnit.SECONDS))
        }
    }

    /** 합성 공급자의 응답만 전송하고 토큰·사용자 원문을 출력하지 않는다. */
    private fun respond(exchange: HttpExchange, status: Int, body: String) {
        exchange.responseHeaders.add("Content-Type", "application/json")
        val bytes = body.toByteArray()
        exchange.sendResponseHeaders(status, if (status == 204) -1 else bytes.size.toLong())
        exchange.responseBody.use { if (status != 204) it.write(bytes) }
    }
}

/** 기존 계정과 온보딩의 제품 경계만 스캔하며 백그라운드 공급자 작업을 실행하지 않는다. */
@SpringBootConfiguration
@EnableAutoConfiguration
@org.springframework.context.annotation.Import(
    com.kostolany.server.discovery.api.DiscoveryController::class,
    com.kostolany.server.discovery.api.DiscoveryEndpoints::class,
    com.kostolany.server.discovery.application.DiscoveryQueries::class,
)
@ComponentScan("com.kostolany.server.content", "com.kostolany.server.catalog", "com.kostolany.server.community", "com.kostolany.server.account", "com.kostolany.server.onboarding", "com.kostolany.server.assets", "com.kostolany.server.library", "com.kostolany.server.shared")
@ConfigurationPropertiesScan("com.kostolany.server.account", "com.kostolany.server.shared", "com.kostolany.server.onboarding")
class FeAuthTestApplication
