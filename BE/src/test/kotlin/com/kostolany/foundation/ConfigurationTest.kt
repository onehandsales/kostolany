package com.kostolany.foundation

import com.kostolany.server.shared.infrastructure.AuthProperties
import com.kostolany.server.shared.infrastructure.DatabaseMigration
import com.kostolany.server.shared.infrastructure.RuntimeDatabaseProperties
import com.kostolany.server.shared.infrastructure.migrationLocalMode
import com.kostolany.server.shared.infrastructure.validJdbcAddress
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.net.URI
import java.nio.file.Files

/** 설정의 필수값·범위·비밀 비노출과 로컬 예외의 경계를 확인한다. */
class ConfigurationTest {
    /** migration의 별도 CA 설정이 JDBC에 전달되고 없는 파일·디렉터리는 연결 전에 거절되는지 확인한다. */
    @Test
    fun migrationCertificateConfigurationIsExplicit() {
        val directory = Files.createTempDirectory("migration-ca-")
        try {
            val certificate = Files.writeString(directory.resolve("fixture-ca.crt"), "configuration-fixture")
            val url = "jdbc:postgresql://db.example.test/app?sslmode=verify-full"
            val configured = DatabaseMigration.configured(url, "app_migration", "fixture", false, sslRootCertificatePath = certificate.toString())
            assertEquals(certificate.toString(), configured.configuration.jdbcProperties["sslrootcert"])
            assertEquals(url, configured.configuration.url)
            assertTrue(DatabaseMigration.configured(url, "app_migration", "fixture", false).configuration.jdbcProperties.isEmpty())
            for (invalid in listOf(directory.toString(), directory.resolve("private-marker-missing.crt").toString())) {
                val error = assertThrows(IllegalArgumentException::class.java) {
                    DatabaseMigration.configured(url, "app_migration", "fixture", false, sslRootCertificatePath = invalid)
                }
                assertEquals("Migration SSL root certificate path invalid", error.message)
            }
        } finally {
            Files.deleteIfExists(directory.resolve("fixture-ca.crt"))
            Files.deleteIfExists(directory)
        }
    }

    /** 공식 session pooler의 프로젝트 결속 계정은 허용하고 관리자·다른 주소·잘못된 결속은 거절한다. */
    @Test
    fun sessionPoolerRuntimeIdentityPreservesPrivilegeBoundary() {
        val url = "jdbc:postgresql://aws-0-ap-northeast-2.pooler.supabase.com:5432/postgres?sslmode=verify-full"
        val project = "abcdefghijklmnopqrst"
        RuntimeDatabaseProperties(url, "app_runtime.$project", "fixture").validate(false)
        for (username in listOf("postgres.$project", "supabase_admin.$project", "app_runtime", "app_runtime.", "app_runtime.$project.extra", "app_runtime.${project.uppercase()}", "app_runtime.${"a".repeat(21)}")) {
            val error = assertThrows(IllegalArgumentException::class.java) { RuntimeDatabaseProperties(url, username, "fixture").validate(false) }
            assertEquals("app.database.username invalid", error.message)
        }
        for (otherUrl in listOf(url.replace(":5432", ":6543"), url.replace("pooler.supabase.com", "pooler.supabase.com.example.test"), "jdbc:postgresql://127.0.0.1:5432/postgres")) {
            assertThrows(IllegalArgumentException::class.java) { RuntimeDatabaseProperties(otherUrl, "app_runtime.$project", "fixture").validate(true) }
        }
    }

    /** migration 모드 오타와 CA 디렉터리를 연결 시도 전에 안전한 설정 오류로 거절한다. */
    @Test
    fun migrationModeAndCertificatePathAreExplicit() {
        assertFalse(migrationLocalMode(null))
        assertFalse(migrationLocalMode("false"))
        assertTrue(migrationLocalMode("true"))
        for (value in listOf("", "TRUE", "unexpected-private-marker")) {
            val error = assertThrows(IllegalArgumentException::class.java) { migrationLocalMode(value) }
            assertEquals("MIGRATION_LOCAL invalid", error.message)
        }
        val error = assertThrows(IllegalArgumentException::class.java) {
            RuntimeDatabaseProperties("jdbc:postgresql://127.0.0.1/test", "app_runtime", "fixture", sslRootCertificatePath = System.getProperty("project.root")).validate(true)
        }
        assertEquals("app.database.ssl-root-certificate-path invalid", error.message)
    }

    /** 미지정·원격 Docker는 탐색 전에 막고 선택 대상 불일치는 시작 전에 거절한다. */
    @Test
    fun isolatedDockerGuardRunsBeforeDiscoveryAndStart() {
        val calls = mutableListOf<String>()
        for (host in listOf(null, "tcp://remote.test:2375", "tcp://127.0.0.1:2375", "unix://remote.test/docker.sock")) {
            assertThrows(IllegalStateException::class.java) {
                validateLocalDockerTarget(host, {
                    calls.add("transport")
                    URI("unix:///tmp/fixture.sock")
                }, {
                    calls.add("host")
                    "127.0.0.1"
                })
            }
        }
        assertTrue(calls.isEmpty())
        assertThrows(IllegalStateException::class.java) {
            validateLocalDockerTarget("unix:///tmp/fixture.sock", {
                calls.add("transport")
                URI("tcp://remote.test:2375")
            }, {
                calls.add("host")
                "127.0.0.1"
            })
        }
        assertEquals(listOf("transport"), calls)
        assertThrows(IllegalStateException::class.java) { validateLocalDockerTarget("unix:///tmp/fixture.sock", { URI("unix:///tmp/fixture.sock") }, { "remote.test" }) }
        validateLocalDockerTarget("unix:///tmp/fixture.sock", { URI("unix:///tmp/fixture.sock") }, { "127.0.0.1" })
    }

    /** 발급자·키·audience가 없으면 안전한 이름만 포함해 실패한다. */
    @Test
    fun missingAuthenticationConfigurationFails() {
        val error = assertThrows(IllegalArgumentException::class.java) { AuthProperties().validate(false) }
        assertEquals("app.auth.issuer invalid", error.message)
    }

    /** 승인하지 않은 주소·알고리즘·자원 상한을 시작 전에 거절한다. */
    @Test
    fun invalidAuthenticationSettingsFailWithoutEchoingSecrets() {
        val cases = listOf(
            AuthProperties("https://user:secret@example.test/auth", "https://example.test/keys", "authenticated", setOf("RS256")),
            AuthProperties("https://example.test/auth", "http://remote.test/keys", "authenticated", setOf("RS256")),
            AuthProperties("https://example.test/auth", "https://example.test/keys", "authenticated", setOf("HS256")),
            AuthProperties("https://example.test/auth", "https://example.test/keys", "authenticated", setOf("RS256"), clockSkewSeconds = 61),
            AuthProperties("https://example.test/auth", "https://example.test/keys", "authenticated", setOf("RS256"), connectTimeoutMillis = 0),
        )
        cases.forEach { settings ->
            val failure = assertThrows(IllegalArgumentException::class.java) { settings.validate(false) }
            assertFalse(failure.message.orEmpty().contains("secret"))
        }
        val local = AuthProperties("http://127.0.0.1/auth", "http://127.0.0.1/keys", "authenticated", setOf("RS256"))
        local.validate(true)
        assertThrows(IllegalArgumentException::class.java) { local.validate(false) }
    }

    /** 원격 TLS 검증을 강제하고 URL의 인증 비밀과 중복 옵션을 거절한다. */
    @Test
    fun jdbcAddressBoundaries() {
        assertTrue(validJdbcAddress("jdbc:postgresql://db.example.test/app?sslmode=verify-full", false))
        listOf("jdbc:postgresql://db.example.test/app", "jdbc:postgresql://db.example.test/app?sslmode=require", "jdbc:postgresql://user:secret@db.example.test/app?sslmode=verify-full", "jdbc:postgresql://db.example.test/app?password=secret&sslmode=verify-full", "jdbc:postgresql://db.example.test/app?sslmode=disable&sslmode=verify-full").forEach {
            assertFalse(validJdbcAddress(it, false))
        }
        assertTrue(validJdbcAddress("jdbc:postgresql://127.0.0.1:55432/test", true))
        assertFalse(validJdbcAddress("jdbc:postgresql://127.0.0.1:55432/test?loggerLevel=OFF", true))
        assertFalse(validJdbcAddress("jdbc:postgresql://remote.test/test", true))
    }

    /** 파서가 URI로 인정하더라도 사용할 수 없는 포트는 연결 시도 전에 거절한다. */
    @Test
    fun invalidPortsFailAtConfigurationBoundary() {
        for (port in listOf(0, 65536)) {
            assertFalse(validJdbcAddress("jdbc:postgresql://db.example.test:$port/app?sslmode=verify-full", false))
            assertThrows(IllegalArgumentException::class.java) {
                AuthProperties("https://example.test:$port/auth", "https://example.test/keys", "authenticated", setOf("RS256")).validate(false)
            }
        }
    }

    /** runtime 관리 계정·빈 비밀번호·잘못된 예산을 거절하고 객체 출력에 비밀을 남기지 않는다. */
    @Test
    fun databaseConfigurationIsBounded() {
        val valid = RuntimeDatabaseProperties("jdbc:postgresql://127.0.0.1/test", "app_runtime", "fixture-password")
        valid.validate(true)
        assertFalse(valid.toString().contains("fixture-password"))
        assertThrows(IllegalArgumentException::class.java) { RuntimeDatabaseProperties(valid.url, "postgres", "fixture").validate(true) }
        assertThrows(IllegalArgumentException::class.java) { RuntimeDatabaseProperties(valid.url, "app_runtime", "").validate(true) }
        assertThrows(IllegalArgumentException::class.java) { RuntimeDatabaseProperties(valid.url, "app_runtime", "fixture", maximumPoolSize = 21).validate(true) }
        assertThrows(IllegalArgumentException::class.java) { RuntimeDatabaseProperties(valid.url, "app_runtime", "fixture", lockTimeoutMillis = 6000).validate(true) }
    }
}
