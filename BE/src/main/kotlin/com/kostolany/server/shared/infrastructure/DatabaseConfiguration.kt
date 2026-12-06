package com.kostolany.server.shared.infrastructure

import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.core.env.Environment

/** API 프로세스에는 runtime 자격만 주입하며 migration 자동 실행을 하지 않는다. */
@Configuration(proxyBeanMethods = false)
class DatabaseConfiguration {
    /** 연결을 제한하고 현재 실행 역할에 관리 권한이 있으면 시작을 거절한다. */
    @Bean(destroyMethod = "close")
    fun dataSource(properties: RuntimeDatabaseProperties, environment: Environment): HikariDataSource {
        properties.validate(environment.activeProfiles.any { it in setOf("local", "test") })
        val config = HikariConfig()
        config.jdbcUrl = properties.url
        config.username = properties.username
        config.password = properties.password
        config.maximumPoolSize = properties.maximumPoolSize
        config.minimumIdle = 0
        config.connectionTimeout = properties.connectionTimeoutMillis
        config.validationTimeout = minOf(1000L, properties.connectionTimeoutMillis)
        config.addDataSourceProperty("connectTimeout", properties.connectTimeoutSeconds)
        config.addDataSourceProperty("socketTimeout", properties.socketTimeoutSeconds)
        properties.sslRootCertificatePath?.let { config.addDataSourceProperty("sslrootcert", it) }
        config.connectionInitSql = "SET statement_timeout = ${properties.statementTimeoutMillis}; SET lock_timeout = ${properties.lockTimeoutMillis}"
        config.poolName = "kostolany-runtime"
        val pool = HikariDataSource(config)
        try {
            pool.connection.use { connection ->
                connection.createStatement().use { statement ->
                    statement.executeQuery(
                        """
                        SELECT rolsuper OR rolcreatedb OR rolcreaterole OR rolbypassrls,
                          has_database_privilege(current_user,current_database(),'CREATE') OR EXISTS(
                            SELECT 1 FROM pg_namespace n WHERE n.nspname IN ('app','auth','storage','app_migrations')
                            AND (has_schema_privilege(current_user,n.oid,'CREATE') OR pg_has_role(current_user,n.nspowner,'MEMBER'))),
                          EXISTS(SELECT 1 FROM pg_class c JOIN pg_namespace n ON n.oid=c.relnamespace
                            WHERE n.nspname IN ('app','auth','storage','app_migrations') AND pg_has_role(current_user,c.relowner,'MEMBER')) OR
                          EXISTS(SELECT 1 FROM pg_proc p JOIN pg_namespace n ON n.oid=p.pronamespace
                            WHERE n.nspname IN ('app','auth','storage','app_migrations') AND pg_has_role(current_user,p.proowner,'MEMBER')) OR
                          EXISTS(SELECT 1 FROM pg_roles r WHERE (r.rolsuper OR r.rolcreatedb OR r.rolcreaterole OR r.rolbypassrls)
                            AND pg_has_role(current_user,r.oid,'MEMBER'))
                        FROM pg_roles WHERE rolname = current_user
                        """.trimIndent(),
                    ).use { rows ->
                        check(rows.next() && !rows.getBoolean(1) && !rows.getBoolean(2) && !rows.getBoolean(3)) { "Runtime database role is privileged" }
                    }
                }
            }
        } catch (failure: Exception) {
            pool.close()
            throw IllegalStateException("Runtime database connection/role validation failed", failure)
        }
        return pool
    }
}
