package com.kostolany.server.shared.infrastructure

import org.flywaydb.core.Flyway

/** 앱 전용 migration history에서 기존 네 SQL의 신규 설치 순서를 관리한다. */
object DatabaseMigration {
    /** 명시된 migration 자격만 사용하며 clean·baseline·repair를 자동 수행하지 않는다. */
    fun configured(url: String, username: String, password: String, local: Boolean, locations: Array<String> = arrayOf("classpath:db/migration")): Flyway {
        require(validJdbcAddress(url, local)) { "Migration JDBC address invalid" }
        require(username.isNotBlank() && password.isNotBlank()) { "Migration credentials required" }
        return Flyway.configure()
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
    )
    migration.migrate()
}

/** 알 수 없는 migration 실행 모드를 원격 기본값으로 조용히 대체하지 않는다. */
fun migrationLocalMode(value: String?): Boolean = when (value) {
    null, "false" -> false
    "true" -> true
    else -> throw IllegalArgumentException("MIGRATION_LOCAL invalid")
}
