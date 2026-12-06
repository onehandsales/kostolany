package com.kostolany.foundation

import com.github.dockerjava.api.model.ExposedPort
import com.kostolany.server.shared.infrastructure.DatabaseMigration
import com.kostolany.server.shared.infrastructure.RuntimeDatabaseProperties
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.springframework.aop.support.AopUtils
import org.springframework.jdbc.datasource.DriverManagerDataSource
import org.testcontainers.DockerClientFactory
import java.sql.SQLException
import java.util.UUID
import java.util.concurrent.TimeUnit

/** 고정된 로컬 Supabase 프로젝트의 실제 관리 객체와 제품 연결 경계를 검증한다. */
@Tag("supabase")
class SupabaseCompatibilityTest {
    /** 관리 스키마를 재생성하지 않고 신규 migration·권한·Auth FK·Spring 원자성을 확인한다. */
    @Test
    fun managedSchemasMigrationAndSpringBoundary() {
        val database = LocalSupabaseDatabase()
        val migrationPassword = UUID.randomUUID().toString()
        val runtimePassword = UUID.randomUUID().toString()
        assertEquals("17|UTF8|postgres|0|0", database.sql("SELECT current_setting('server_version_num')::int/10000,current_setting('server_encoding'),current_database(),(SELECT count(*) FROM auth.users),(SELECT count(*) FROM storage.objects)"))
        val managedBefore = database.sql("SELECT nspname,pg_get_userbyid(nspowner) FROM pg_namespace WHERE nspname IN ('auth','storage') ORDER BY nspname")
        assertEquals("auth|supabase_admin\nstorage|supabase_admin", managedBefore)
        val managedTablesBefore = database.sql("SELECT n.nspname,c.relname,pg_get_userbyid(c.relowner) FROM pg_class c JOIN pg_namespace n ON n.oid=c.relnamespace WHERE (n.nspname,c.relname) IN (('auth','users'),('storage','objects')) ORDER BY n.nspname")
        assertEquals("auth|users|supabase_auth_admin\nstorage|objects|supabase_storage_admin", managedTablesBefore)
        assertEquals("0", database.sql("SELECT count(*) FROM pg_namespace WHERE nspname IN ('app','app_migrations','foundation_fixture')"))
        assertEquals("0", database.sql("SELECT count(*) FROM pg_roles WHERE rolname IN ('foundation_migration','foundation_runtime')"))
        println("Local Supabase preflight: " + database.sql("SELECT current_setting('server_version'),current_setting('server_encoding'),current_database(),current_user"))
        println("Managed schema owners: $managedBefore")
        println("Extensions: " + database.sql("SELECT extname,extversion FROM pg_extension ORDER BY extname"))
        database.sql(
            """
            CREATE ROLE foundation_migration LOGIN PASSWORD '$migrationPassword';
            CREATE ROLE foundation_runtime LOGIN PASSWORD '$runtimePassword';
            GRANT CREATE ON DATABASE postgres TO foundation_migration;
            GRANT USAGE ON SCHEMA auth TO foundation_migration;
            GRANT REFERENCES ON auth.users TO foundation_migration;
            """.trimIndent(),
        )
        val url = "jdbc:postgresql://127.0.0.1:55432/postgres"
        val migration = DatabaseMigration.configured(url, "foundation_migration", migrationPassword, true)
        assertEquals(4, migration.migrate().migrationsExecuted)
        assertEquals(0, migration.migrate().migrationsExecuted)
        assertEquals("73|831", database.sql("SELECT (SELECT count(*) FROM pg_tables WHERE schemaname='app'),(SELECT count(*) FROM information_schema.columns WHERE table_schema='app')"))
        database.sql(
            """
            GRANT USAGE ON SCHEMA app TO foundation_runtime;
            GRANT SELECT,INSERT,UPDATE,DELETE ON ALL TABLES IN SCHEMA app TO foundation_runtime;
            GRANT EXECUTE ON ALL FUNCTIONS IN SCHEMA app TO foundation_runtime;
            CREATE SCHEMA foundation_fixture;
            CREATE TABLE foundation_fixture.probe(id uuid PRIMARY KEY,label text NOT NULL UNIQUE,version bigint NOT NULL DEFAULT 1 CHECK(version>0),parent_id uuid REFERENCES foundation_fixture.probe(id) DEFERRABLE INITIALLY DEFERRED);
            GRANT USAGE ON SCHEMA foundation_fixture TO foundation_runtime;
            GRANT SELECT,INSERT,UPDATE,DELETE ON foundation_fixture.probe TO foundation_runtime;
            """.trimIndent(),
        )
        val properties = RuntimeDatabaseProperties(url, "foundation_runtime", runtimePassword)
        val runtime = DriverManagerDataSource(url, "foundation_runtime", runtimePassword)
        runtime.connection.use { connection ->
            assertEquals(emptyList<String>(), schemaCommentViolations(connection))
            assertEquals(2, scalar(connection, "SELECT app.utf16_length('😀')"))
            for (sql in listOf("CREATE TABLE app.forbidden(id integer)", "CREATE TABLE auth.forbidden(id integer)", "CREATE TABLE storage.forbidden(id integer)", "SELECT * FROM app_migrations.flyway_schema_history")) {
                assertEquals("42501", assertThrows(SQLException::class.java) { connection.createStatement().use { it.execute(sql) } }.sqlState)
            }
            assertEquals("23503", assertThrows(SQLException::class.java) { connection.createStatement().use { it.execute("INSERT INTO app.app_user(id,auth_subject) VALUES (gen_random_uuid(),gen_random_uuid())") } }.sqlState)
        }
        val subject = UUID.randomUUID()
        val user = UUID.randomUUID()
        // 관리 API 성공을 주장하지 않는 전용 합성 Auth 행이며 실제 계정·메일을 만들지 않는다.
        database.sql("INSERT INTO auth.users(id) VALUES ('$subject')")
        try {
            runtime.connection.use { connection ->
                connection.createStatement().use { it.execute("INSERT INTO app.app_user(id,auth_subject) VALUES ('$user','$subject')") }
                assertEquals(1, scalar(connection, "SELECT count(*) FROM app.app_user WHERE id='$user'"))
            }
            transactionFixtureContext(properties).use { context ->
                val service = context.getBean(TransactionFixtureService::class.java)
                assertTrue(AopUtils.isAopProxy(service))
                service.pairedWrite("success")
                runtime.connection.use { assertEquals(2, scalar(it, "SELECT count(*) FROM foundation_fixture.probe")) }
                for (mode in listOf("runtime", "error", "checked", "flush", "commit")) {
                    val failure = assertThrows(Throwable::class.java) { service.pairedWrite(mode) }
                    when (mode) {
                        "runtime" -> assertTrue(failure is IllegalStateException)
                        "error" -> assertTrue(failure is AssertionError)
                        "checked" -> assertTrue(failure is java.io.IOException)
                        "flush" -> assertEquals("23505", sqlFailureState(failure))
                        "commit" -> assertEquals("23503", sqlFailureState(failure))
                    }
                    runtime.connection.use { assertEquals(2, scalar(it, "SELECT count(*) FROM foundation_fixture.probe"), mode) }
                }
            }
        } finally {
            runtime.connection.use { connection -> connection.createStatement().use { it.execute("DELETE FROM app.app_user WHERE id='$user'") } }
            database.sql("DELETE FROM auth.users WHERE id='$subject'")
        }
        assertEquals(managedBefore, database.sql("SELECT nspname,pg_get_userbyid(nspowner) FROM pg_namespace WHERE nspname IN ('auth','storage') ORDER BY nspname"))
        assertEquals(managedTablesBefore, database.sql("SELECT n.nspname,c.relname,pg_get_userbyid(c.relowner) FROM pg_class c JOIN pg_namespace n ON n.oid=c.relnamespace WHERE (n.nspname,c.relname) IN (('auth','users'),('storage','objects')) ORDER BY n.nspname"))
        assertEquals("0|0", database.sql("SELECT (SELECT count(*) FROM auth.users),(SELECT count(*) FROM storage.objects)"))
        println("Local Supabase migration=4/replay=0, tables=73/columns=831, runtime grants/denials, Auth FK, Spring commit/rollback verified; managed user fixture removed")
    }
}

/** 임의 URL 대신 이름·이미지·네트워크·포트가 확인된 전용 컨테이너에만 접속한다. */
class LocalSupabaseDatabase {
    private val socket = requireNotNull(System.getenv("DOCKER_HOST"))
    private val containerName = "supabase_db_kostolany-stage7"
    private val containerId: String

    /** Docker 탐색 전에 승인을 확인하고 실제 고정 프로젝트·loopback 바인딩을 검사한다. */
    init {
        check(System.getenv("KOSTOLANY_DB_TEST_APPROVED") == "true") { "Dedicated Docker database test approval required" }
        check(System.getenv("TESTCONTAINERS_RYUK_DISABLED") == "true") { "Unscoped cleanup not allowed" }
        validateLocalDockerTarget(socket, { DockerClientFactory.instance().transportConfig.dockerHost }, { DockerClientFactory.instance().dockerHostIpAddress() })
        val inspected = DockerClientFactory.instance().client().inspectContainerCmd(containerName).exec()
        check(inspected.name == "/$containerName" && inspected.state.running == true) { "Dedicated Supabase database is not running" }
        check(inspected.config.image == "public.ecr.aws/supabase/postgres:17.12.0.006") { "Unreviewed Supabase PostgreSQL image" }
        val labels = checkNotNull(inspected.config.labels) { "Supabase project labels missing" }
        check(labels["com.supabase.cli.project"] == "kostolany-stage7") { "Unexpected Supabase project label" }
        check(labels["com.supabase.cli.workdir"] == java.nio.file.Path.of(System.getProperty("project.root"), "build/supabase-stage7").toString()) { "Unexpected Supabase project directory" }
        check(inspected.networkSettings.networks.keys == setOf("kostolany-stage7-local")) { "Unexpected Supabase network" }
        val bindings = inspected.networkSettings.ports.bindings[ExposedPort.tcp(5432)]
        check(bindings?.size == 1 && bindings[0].hostIp == "127.0.0.1" && bindings[0].hostPortSpec == "55432") { "Supabase port must be loopback 55432" }
        containerId = inspected.id
        println("Dedicated Supabase id=$containerId host=127.0.0.1 port=55432 database=postgres image=${inspected.config.image}")
    }

    /** SQL과 임시 역할 비밀을 argv나 보고서에 넣지 않고 전용 컨테이너의 stdin으로 전달한다. */
    fun sql(statement: String): String {
        val process = ProcessBuilder("docker", "--host", socket, "exec", "-i", containerId, "psql", "-X", "-qAt", "-U", "supabase_admin", "-d", "postgres", "-v", "ON_ERROR_STOP=1").redirectErrorStream(true).start()
        try {
            process.outputStream.bufferedWriter().use { it.write(statement + ";\n") }
            check(process.waitFor(30, TimeUnit.SECONDS)) { "Local Supabase SQL timed out" }
            val output = process.inputStream.bufferedReader().readText()
            check(process.exitValue() == 0) { "Local Supabase bootstrap SQL failed; raw SQL output withheld" }
            return output.trim()
        } finally {
            if (process.isAlive) {
                process.destroyForcibly()
                check(process.waitFor(5, TimeUnit.SECONDS)) { "Local Supabase SQL process did not stop" }
            }
        }
    }
}
