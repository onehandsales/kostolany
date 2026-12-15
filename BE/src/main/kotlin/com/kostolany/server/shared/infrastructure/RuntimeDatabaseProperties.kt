package com.kostolany.server.shared.infrastructure

import org.springframework.boot.context.properties.ConfigurationProperties
import java.net.URI

/** runtime 전용 자격과 연결 예산을 보관하고 자동 생성 문자열에 비밀을 포함하지 않는다. */
@ConfigurationProperties("app.database", ignoreUnknownFields = false)
class RuntimeDatabaseProperties(
    val url: String = "",
    val username: String = "",
    val password: String = "",
    val maximumPoolSize: Int = 5,
    val connectionTimeoutMillis: Long = 3000,
    val statementTimeoutMillis: Int = 5000,
    val lockTimeoutMillis: Int = 2000,
    val connectTimeoutSeconds: Int = 3,
    val socketTimeoutSeconds: Int = 40,
    val sslRootCertificatePath: String? = null,
) {
    /** 원격 연결의 TLS 검증과 비밀 분리를 강제하며 잘못된 값은 이름만 포함해 거절한다. */
    fun validate(local: Boolean) {
        require(validJdbcAddress(url, local)) { "app.database.url invalid" }
        require(validRuntimeDatabaseUsername(username, url)) { "app.database.username invalid" }
        require(password.isNotBlank()) { "app.database.password required" }
        require(maximumPoolSize in 1..20) { "app.database.maximum-pool-size invalid" }
        require(connectionTimeoutMillis in 250..30000) { "app.database.connection-timeout-millis invalid" }
        require(lockTimeoutMillis in 1..10000 && statementTimeoutMillis in lockTimeoutMillis..30000) { "app.database SQL timeout invalid" }
        require(connectTimeoutSeconds in 1..10 && socketTimeoutSeconds in (statementTimeoutMillis / 1000 + 5)..120) { "app.database network timeout invalid" }
        require(
            sslRootCertificatePath == null || runCatching {
                val path = java.nio.file.Path.of(sslRootCertificatePath)
                java.nio.file.Files.isRegularFile(path) && java.nio.file.Files.isReadable(path)
            }.getOrDefault(false),
        ) { "app.database.ssl-root-certificate-path invalid" }
    }
}

/** 공식 session pooler의 역할·프로젝트 결속을 허용하되 관리 역할과 다른 주소의 복합 계정은 거절한다. */
private fun validRuntimeDatabaseUsername(value: String, jdbcUrl: String): Boolean {
    val uri = URI(jdbcUrl.removePrefix("jdbc:"))
    val pooler = uri.host.endsWith(".pooler.supabase.com")
    val parts = value.split('.')
    if (pooler) {
        if (uri.port !in setOf(-1, 5432) || parts.size != 2 || !parts[1].matches(Regex("[a-z0-9]{20}"))) return false
    } else if (parts.size != 1) {
        return false
    }
    val role = parts[0]
    return role.matches(Regex("[a-zA-Z_][a-zA-Z0-9_]{0,62}")) && role !in setOf("postgres", "supabase_admin")
}

/** 명시적인 PostgreSQL 주소만 허용하고 query나 user-info의 인증 비밀을 거절한다. */
fun validJdbcAddress(value: String, local: Boolean): Boolean = runCatching {
    if (!value.startsWith("jdbc:postgresql://")) return false
    val uri = URI(value.removePrefix("jdbc:"))
    val parameters = uri.rawQuery.orEmpty().split('&').filter { it.isNotEmpty() }.map { it.substringBefore('=') to it.substringAfter('=', "") }
    val loopback = uri.host in setOf("localhost", "127.0.0.1", "[::1]")
    uri.host != null && (uri.port == -1 || uri.port in 1..65535) && uri.rawUserInfo == null && uri.fragment == null && uri.path.length > 1 &&
        parameters.map { it.first }.distinct().size == parameters.size &&
        parameters.all { it.first in setOf("sslmode", "ApplicationName") } &&
        ((local && loopback) || parameters.contains("sslmode" to "verify-full"))
}.getOrDefault(false)
