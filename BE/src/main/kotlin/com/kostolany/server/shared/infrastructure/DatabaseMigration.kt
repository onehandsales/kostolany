package com.kostolany.server.shared.infrastructure

import org.flywaydb.core.Flyway

/** 앱 전용 이력에서 원본 SQL과 승인된 후속 migration의 적용 순서를 관리한다. */
object DatabaseMigration {
    /** 명시된 migration 자격만 사용하며 clean·baseline·repair를 자동 수행하지 않는다. */
    fun configured(url: String, username: String, password: String, local: Boolean, locations: Array<String> = arrayOf("classpath:db/migration"), sslRootCertificatePath: String? = null): Flyway {
        require(validJdbcAddress(url, local)) { "Migration JDBC address invalid" }
        require(username.isNotBlank() && password.isNotBlank()) { "Migration credentials required" }
        require(
            sslRootCertificatePath == null || runCatching {
                val path = java.nio.file.Path.of(sslRootCertificatePath)
                java.nio.file.Files.isRegularFile(path) && java.nio.file.Files.isReadable(path)
            }.getOrDefault(false),
        ) { "Migration SSL root certificate path invalid" }
        return Flyway.configure()
            .jdbcProperties(sslRootCertificatePath?.let { mapOf("sslrootcert" to it) } ?: emptyMap())
            .dataSource(url, username, password)
            .defaultSchema("app_migrations")
            .schemas("app_migrations")
            .locations(*locations)
            .cleanDisabled(true)
            .baselineOnMigrate(false)
            .validateOnMigrate(true)
            .validateMigrationNaming(true)
            .load()
    }
}

/** 별도 명령으로만 migration을 실행하며 runtime 서버에 migration 비밀을 요구하지 않는다. */
fun main() {
    val local = migrationLocalMode(System.getenv("MIGRATION_LOCAL"))
    val migration = DatabaseMigration.configured(
        System.getenv("MIGRATION_JDBC_URL").orEmpty(),
        System.getenv("MIGRATION_USERNAME").orEmpty(),
        System.getenv("MIGRATION_PASSWORD").orEmpty(),
        local,
        sslRootCertificatePath = System.getenv("MIGRATION_SSLROOTCERTIFICATEPATH"),
    )
    migration.migrate()
}

/** 알 수 없는 migration 실행 모드를 원격 기본값으로 조용히 대체하지 않는다. */
fun migrationLocalMode(value: String?): Boolean = when (value) {
    null, "false" -> false
    "true" -> true
    else -> throw IllegalArgumentException("MIGRATION_LOCAL invalid")
}
