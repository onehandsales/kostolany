package com.kostolany.foundation

import com.github.dockerjava.api.model.ExposedPort
import com.github.dockerjava.api.model.Ports
import com.kostolany.server.shared.infrastructure.DatabaseMigration
import com.kostolany.server.shared.infrastructure.RuntimeDatabaseProperties
import org.flywaydb.core.Flyway
import org.springframework.jdbc.datasource.DriverManagerDataSource
import org.testcontainers.DockerClientFactory
import org.testcontainers.containers.PostgreSQLContainer
import java.net.URI
import java.sql.Connection
import java.util.UUID

/** 승인된 전용 컨테이너에만 합성 Auth 선행 객체와 서로 다른 DB 역할을 만든다. */
class IsolatedDatabase : AutoCloseable {
    private val container = PostgreSQLContainer("postgres:17.12-bookworm")
    private val migrationPassword = UUID.randomUUID().toString()
    private val runtimePassword = UUID.randomUUID().toString()
    private lateinit var jdbcUrl: String
    lateinit var migration: Flyway
        private set
    lateinit var runtime: DriverManagerDataSource
        private set

    /** Docker 미승인·정지 상태를 skip하지 않고 명시적으로 실패시키며 loopback에만 포트를 연다. */
    init {
        check(System.getenv("KOSTOLANY_DB_TEST_APPROVED") == "true") { "Dedicated Docker database test approval required; no database check was skipped" }
        check(System.getenv("TESTCONTAINERS_RYUK_DISABLED") == "true") { "Use explicit test-owned container cleanup; do not start an unscoped Ryuk listener" }
        validateLocalDockerTarget(
            System.getenv("DOCKER_HOST"),
            { DockerClientFactory.instance().transportConfig.dockerHost },
            { DockerClientFactory.instance().dockerHostIpAddress() },
        )
        container.withDatabaseName("kostolany_integration_stage7")
            .withUsername("fixture_admin")
            .withPassword(UUID.randomUUID().toString())
            .withCreateContainerCmdModifier { command ->
                command.hostConfig?.withPortBindings(Ports(ExposedPort.tcp(5432), Ports.Binding.bindIpAndPort("127.0.0.1", 0)))
            }
        try {
            container.start()
            check(container.host in setOf("localhost", "127.0.0.1")) { "Remote Docker database host is not allowed" }
            // Testcontainers의 loggerLevel 옵션을 제품 연결 설정에 전달하지 않는다.
            jdbcUrl = "jdbc:postgresql://127.0.0.1:${container.getMappedPort(5432)}/${container.databaseName}"
            admin().use { connection ->
                connection.createStatement().use { sql ->
                    sql.executeQuery("SELECT current_database(),current_user,current_setting('server_version'),current_setting('server_encoding')").use { rows ->
                        check(rows.next())
                        println("Dedicated database id=${container.containerId} host=127.0.0.1 port=${container.getMappedPort(5432)} database=${rows.getString(1)} bootstrapRole=${rows.getString(2)} version=${rows.getString(3)} encoding=${rows.getString(4)} image=${container.dockerImageName}")
                    }
                    sql.execute("CREATE ROLE foundation_migration LOGIN PASSWORD '$migrationPassword'")
                    sql.execute("CREATE ROLE foundation_runtime LOGIN PASSWORD '$runtimePassword'")
                    sql.execute("GRANT CREATE ON DATABASE kostolany_integration_stage7 TO foundation_migration")
                    sql.execute("CREATE SCHEMA auth; CREATE TABLE auth.users(id uuid PRIMARY KEY)")
                    sql.execute("GRANT USAGE ON SCHEMA auth TO foundation_migration; GRANT REFERENCES ON auth.users TO foundation_migration")
                }
            }
            migration = DatabaseMigration.configured(jdbcUrl, "foundation_migration", migrationPassword, true)
            runtime = DriverManagerDataSource(jdbcUrl, "foundation_runtime", runtimePassword)
        } catch (failure: Throwable) {
            container.stop()
            throw failure
        }
    }

    /** 컨테이너가 발급한 전용 주소만 사용하며 외부 URL 입력 경로는 제공하지 않는다. */
    fun admin(): Connection = DriverManagerDataSource(jdbcUrl, container.username, container.password).connection

    /** 제품 연결 팩토리에도 전용 runtime 자격만 전달하며 비밀 문자열을 결과에 출력하지 않는다. */
    fun runtimeProperties(): RuntimeDatabaseProperties = RuntimeDatabaseProperties(url = jdbcUrl, username = "foundation_runtime", password = runtimePassword)

    /** 기존 검증 SQL을 변경하지 않고 전용 컨테이너의 Unix socket으로 실행한다. */
    fun validateExistingSql() {
        val path = java.nio.file.Path.of(System.getProperty("project.root"), "../AGENT/DESIGN/DB_API_INTEGRATION/validation/validate_database.sql").normalize()
        container.copyFileToContainer(org.testcontainers.utility.MountableFile.forHostPath(path), "/tmp/kostolany-validation.sql")
        val result = container.execInContainer("psql", "-U", container.username, "-d", container.databaseName, "-v", "ON_ERROR_STOP=1", "-f", "/tmp/kostolany-validation.sql")
        check(result.exitCode == 0) { "Existing SQL validation failed: ${result.stderr}" }
    }

    /** 신규 설치 뒤 앱 DML과 함수 실행만 runtime에 허용하고 관리 객체 권한은 주지 않는다. */
    fun install() {
        migration.migrate()
        admin().use { connection ->
            connection.createStatement().use { sql ->
                sql.execute("GRANT USAGE ON SCHEMA app TO foundation_runtime; GRANT SELECT, INSERT, UPDATE, DELETE ON ALL TABLES IN SCHEMA app TO foundation_runtime; GRANT EXECUTE ON ALL FUNCTIONS IN SCHEMA app TO foundation_runtime")
                sql.execute("CREATE SCHEMA foundation_fixture; CREATE TABLE foundation_fixture.probe(id uuid PRIMARY KEY, label text NOT NULL UNIQUE, version bigint NOT NULL DEFAULT 1 CHECK (version > 0), parent_id uuid REFERENCES foundation_fixture.probe(id) DEFERRABLE INITIALLY DEFERRED)")
                sql.execute("GRANT USAGE ON SCHEMA foundation_fixture TO foundation_runtime; GRANT SELECT, INSERT, UPDATE, DELETE ON foundation_fixture.probe TO foundation_runtime")
            }
        }
    }

    /** 다른 컨테이너나 볼륨에 접근하지 않고 이 시험이 생성한 컨테이너만 종료한다. */
    override fun close() {
        val id = container.containerId
        container.stop()
        println("Dedicated database stopped id=$id")
    }
}

/** 이미지 pull이나 컨테이너 생성 전에 승인한 로컬 Unix socket과 loopback 대상만 확인한다. */
fun validateLocalDockerTarget(configured: String?, selectedTransport: () -> URI, selectedHost: () -> String) {
    val expected = runCatching { URI(requireNotNull(configured)) }.getOrNull()
    check(expected != null && expected.scheme == "unix" && expected.rawAuthority == null && expected.path.startsWith("/") && expected.path.length > 1 && expected.rawQuery == null && expected.rawFragment == null) { "Explicit local Docker Unix socket required" }
    check(selectedTransport() == expected) { "Docker transport differs from approved local socket" }
    check(selectedHost() in setOf("localhost", "127.0.0.1")) { "Remote Docker database host is not allowed" }
}
