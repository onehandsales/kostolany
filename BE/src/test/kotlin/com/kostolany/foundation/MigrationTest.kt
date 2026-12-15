package com.kostolany.foundation

import org.flywaydb.core.api.FlywayException
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import java.nio.file.Path
import java.sql.Connection
import java.sql.SQLException
import kotlin.io.path.readText

/** 기존 SQL의 적용 순서·원자성·재실행·주석을 신규 전용 PostgreSQL에서 확인한다. */
@Tag("migration")
class MigrationTest {
    /** 다섯 migration의 신규 설치와 두 번째 무변경 실행 및 실제 테이블·컬럼 수를 확인한다. */
    @Test
    fun installationAndReplayPreserveSourceDdl() {
        IsolatedDatabase().use { database ->
            val previous = org.flywaydb.core.Flyway.configure().configuration(database.migration.configuration).target("4").load()
            assertEquals(4, previous.migrate().migrationsExecuted)
            database.validateExistingSql()
            assertEquals(1, database.migration.migrate().migrationsExecuted)
            assertEquals(0, database.migration.migrate().migrationsExecuted)
            database.admin().use { connection ->
                assertEquals(74, scalar(connection, "SELECT count(*) FROM pg_tables WHERE schemaname='app'"))
                assertEquals(854, scalar(connection, "SELECT count(*) FROM information_schema.columns WHERE table_schema='app'"))
                assertEquals(5, scalar(connection, "SELECT count(*) FROM app_migrations.flyway_schema_history WHERE success AND type='SQL'"))
                assertEquals(0, scalar(connection, "SELECT count(*) FROM pg_roles WHERE rolname='foundation_runtime' AND (rolsuper OR rolcreatedb OR rolcreaterole OR rolbypassrls)"))
            }
            val cleanFailure = assertThrows(FlywayException::class.java) { database.migration.clean() }
            assertTrue(cleanFailure.message.orEmpty().contains("cleanDisabled"))
        }
    }

    /** V4 기존 값과 checksum을 보존하는 확장 및 실제 위반 반례를 확인한다. */
    @Test
    fun membershipRefreshUpgradePreservesDataAndRejectsInvalidStates() {
        IsolatedDatabase().use { database ->
            val previous = org.flywaydb.core.Flyway.configure().configuration(database.migration.configuration).target("4").load()
            assertEquals(4, previous.migrate().migrationsExecuted)
            val actor = java.util.UUID.randomUUID()
            val subscription = java.util.UUID.randomUUID()
            database.admin().use { connection ->
                connection.createStatement().use { statement ->
                    statement.execute("INSERT INTO auth.users(id) VALUES('$actor'); INSERT INTO app.app_user(id,auth_subject) VALUES('$actor','$actor')")
                    statement.execute("INSERT INTO app.membership_account(user_id,apple_account_token,google_account_id) VALUES('$actor',gen_random_uuid(),repeat('A',43))")
                    statement.execute("INSERT INTO app.subscription(id,user_id,provider,environment,app_identifier,provider_key_digest,provider_key_ciphertext,provider_state,normalized_state,snapshot_digest,verified_at) VALUES('$subscription','$actor','apple','production','synthetic.app',decode(repeat('01',32),'hex'),decode('0102','hex'),'SUBSCRIBED','active',decode(repeat('02',32),'hex'),CURRENT_TIMESTAMP)")
                }
            }
            val checksums = database.admin().use { connection ->
                connection.createStatement().use { statement ->
                    statement.executeQuery("SELECT string_agg(version || ':' || checksum,',' ORDER BY version) FROM app_migrations.flyway_schema_history WHERE success AND type='SQL'").use {
                        it.next()
                        it.getString(1)
                    }
                }
            }
            assertEquals(1, database.migration.migrate().migrationsExecuted)
            database.admin().use { connection ->
                assertEquals(1, scalar(connection, "SELECT count(*) FROM app.subscription WHERE id='$subscription' AND normalized_state='active' AND version=1 AND refresh_next_at IS NULL AND refresh_attempts=0 AND refresh_first_failed_at IS NULL AND refresh_error_code IS NULL AND provider_key_ciphertext=decode('0102','hex')"))
                connection.createStatement().use { statement ->
                    statement.executeQuery("SELECT string_agg(version || ':' || checksum,',' ORDER BY version) FROM app_migrations.flyway_schema_history WHERE success AND type='SQL' AND version::int<=4").use {
                        it.next()
                        assertEquals(checksums, it.getString(1))
                    }
                }
                val id = java.util.UUID.randomUUID()
                connection.createStatement().use { it.execute("INSERT INTO app.apple_history_scan(id,app_identifier,environment,kind,subscription_id,user_id) VALUES('$id','synthetic.app','production','transactions','$subscription','$actor')") }
                val controls = listOf(
                    "UPDATE app.subscription SET refresh_attempts=-1 WHERE id='$subscription'" to "23514",
                    "UPDATE app.apple_history_scan SET version=0 WHERE id='$id'" to "23514",
                    "UPDATE app.apple_history_scan SET version=9007199254740992 WHERE id='$id'" to "23514",
                    "UPDATE app.apple_history_scan SET lease_token=gen_random_uuid() WHERE id='$id'" to "23514",
                    "UPDATE app.apple_history_scan SET cursor_ciphertext=decode(repeat('01',16385),'hex') WHERE id='$id'" to "23514",
                    "UPDATE app.apple_history_scan SET window_start=CURRENT_TIMESTAMP WHERE id='$id'" to "23514",
                    "UPDATE app.apple_history_scan SET environment='other' WHERE id='$id'" to "23514",
                    "UPDATE app.apple_history_scan SET user_id=gen_random_uuid() WHERE id='$id'" to "23503",
                    "UPDATE app.apple_history_scan SET kind='notifications' WHERE id='$id'" to "23514",
                    "INSERT INTO app.apple_history_scan(id,app_identifier,environment,kind,subscription_id,user_id) SELECT gen_random_uuid(),app_identifier,environment,kind,subscription_id,user_id FROM app.apple_history_scan WHERE id='$id'" to "23505",
                )
                for ((sql, expected) in controls) {
                    val failure = assertThrows(SQLException::class.java) { connection.createStatement().use { it.execute(sql) } }
                    assertEquals(expected, failure.sqlState)
                }
                connection.createStatement().use { it.execute("INSERT INTO app.apple_history_scan(id,app_identifier,environment,kind) VALUES(gen_random_uuid(),'synthetic.app','production','notifications')") }
                assertEquals("23505", assertThrows(SQLException::class.java) { connection.createStatement().use { it.execute("INSERT INTO app.apple_history_scan(id,app_identifier,environment,kind) VALUES(gen_random_uuid(),'synthetic.app','production','notifications')") } }.sqlState)
                assertEquals(emptyList<String>(), schemaCommentViolations(connection))
            }
            assertEquals(0, database.migration.migrate().migrationsExecuted)
        }
    }

    /** 기존 app 스키마와 데이터가 있으면 신규 설치를 거절하며 자동 baseline이나 삭제를 하지 않는다. */
    @Test
    fun existingAppSchemaIsNotAnUpgradeTarget() {
        IsolatedDatabase().use { database ->
            database.admin().use { it.createStatement().use { sql -> sql.execute("CREATE SCHEMA app; CREATE TABLE app.keep(value integer); INSERT INTO app.keep VALUES (7)") } }
            val failure = assertThrows(FlywayException::class.java) { database.migration.migrate() }
            assertEquals("P0001", sqlFailureState(failure))
            assertTrue(failure.message.orEmpty().contains("Existing app schema requires a separate upgrade migration"))
            database.admin().use { assertEquals(7, scalar(it, "SELECT value FROM app.keep")) }
        }
    }

    /** 파일 안 실패는 전체 파일을 롤백하고 먼저 확정한 migration과 이력을 보존한다. */
    @Test
    fun failedFileRollsBackWithoutRepair() {
        IsolatedDatabase().use { database ->
            val first = org.flywaydb.core.Flyway.configure().configuration(database.migration.configuration).target("1").load()
            assertEquals(1, first.migrate().migrationsExecuted)
            database.admin().use { connection ->
                connection.createStatement().use { it.execute("CREATE TABLE app.profile(blocker integer)") }
            }
            val failure = assertThrows(FlywayException::class.java) { database.migration.migrate() }
            assertEquals("42P07", sqlFailureState(failure))
            database.admin().use { connection ->
                assertEquals(1, scalar(connection, "SELECT count(*) FROM app_migrations.flyway_schema_history WHERE success AND type='SQL'"))
                assertEquals(0, scalar(connection, "SELECT count(*) FROM pg_tables WHERE schemaname='app' AND tablename='app_user'"))
                assertEquals(1, scalar(connection, "SELECT count(*) FROM pg_tables WHERE schemaname='app' AND tablename='profile'"))
                connection.createStatement().use { it.execute("DROP TABLE app.profile") }
            }
            assertEquals(4, database.migration.migrate().migrationsExecuted)
        }
    }

    /** 이미 적용한 파일의 변경을 checksum 실패로 검출하며 history를 자동 repair하지 않는다. */
    @Test
    fun appliedChecksumCannotBeSilentlyChanged() {
        val directory = Path.of(System.getProperty("project.root"), "build", "tmp", "migration-checksum")
        java.nio.file.Files.createDirectories(directory)
        val isolated = java.nio.file.Files.createTempDirectory(directory, "case-")
        val names = listOf("V1__prerequisites.sql", "V2__confirmed_structure.sql", "V3__conditional_measurement.sql", "V4__internal_support.sql")
        names.forEach { name ->
            requireNotNull(javaClass.getResourceAsStream("/db/migration/$name")).use { input -> java.nio.file.Files.copy(input, isolated.resolve(name)) }
        }
        IsolatedDatabase().use { database ->
            val migration = org.flywaydb.core.Flyway.configure().configuration(database.migration.configuration).locations("filesystem:$isolated").load()
            assertEquals(4, migration.migrate().migrationsExecuted)
            java.nio.file.Files.writeString(isolated.resolve(names.last()), "\n-- 의도적인 checksum 변경 반례다.\n", java.nio.file.StandardOpenOption.APPEND)
            val failure = assertThrows(FlywayException::class.java) { migration.migrate() }
            assertTrue(failure.message.orEmpty().contains("checksum mismatch"))
            database.admin().use { assertEquals(4, scalar(it, "SELECT count(*) FROM app_migrations.flyway_schema_history WHERE success AND type='SQL'")) }
        }
    }
}

/** 다른 SQL 오류를 예상한 거절로 오인하지 않도록 원인 사슬의 SQLSTATE를 확인한다. */
fun sqlFailureState(failure: Throwable): String? = generateSequence(failure) { it.cause }.filterIsInstance<SQLException>().firstOrNull()?.sqlState

/** 생성 자원이 원본의 외곽 BEGIN/COMMIT 외에는 변경되지 않았는지 DB 없이 확인한다. */
class MigrationSourceTest {
    /** SQL 원본 순서·본문·주석이 Flyway 실행 자원과 정확히 대응해야 한다. */
    @Test
    fun generatedMigrationsOnlyRemoveOuterTransaction() {
        val root = Path.of(System.getProperty("project.root"))
        val names = listOf("000_prerequisites", "010_confirmed_structure", "020_conditional_measurement", "030_internal_support", "040_membership_refresh")
        names.forEachIndexed { index, name ->
            val source = root.resolve("../AGENT/DESIGN/DB_API_INTEGRATION/ddl/$name.sql").readText()
            val resource = javaClass.getResourceAsStream("/db/migration/V${index + 1}__${name.substringAfter('_')}.sql")
            assertNotNull(resource)
            val expected = source.replace(Regex("(?m)^BEGIN;\\n"), "").replace(Regex("(?m)^COMMIT;\\n?"), "")
            assertEquals(expected, resource?.bufferedReader()?.use { it.readText() })
        }
    }
}

/** 전체 테이블·컬럼 주석과 작은 주석 위반이 실제 catalog 검사에서 실패하는지 확인한다. */
@Tag("schema")
class SchemaCommentTest {
    /** null·공백·영문 주석을 거절하고 rollback 뒤 기존 주석이 복원되는지 확인한다. */
    @Test
    fun commentsAndNegativeControls() {
        IsolatedDatabase().use { database ->
            database.install()
            database.admin().use { connection ->
                assertEquals(emptyList<String>(), schemaCommentViolations(connection))
                for (comment in listOf("NULL", "''", "'English only'", "E'한글\\n여러 줄'")) {
                    connection.autoCommit = false
                    connection.createStatement().use { sql ->
                        sql.execute("COMMENT ON TABLE app.app_user IS $comment")
                        sql.execute("COMMENT ON COLUMN app.app_user.id IS $comment")
                    }
                    assertEquals(2, schemaCommentViolations(connection).size)
                    connection.rollback()
                    connection.autoCommit = true
                }
                assertEquals(emptyList<String>(), schemaCommentViolations(connection))
            }
        }
    }
}

/** 모든 앱 일반/partitioned 테이블과 사용자 컬럼의 실제 주석을 조회한다. */
fun schemaCommentViolations(connection: Connection): List<String> {
    val sql = """
        SELECT c.relname AS name, obj_description(c.oid, 'pg_class') AS description
        FROM pg_class c JOIN pg_namespace n ON n.oid=c.relnamespace WHERE n.nspname='app' AND c.relkind IN ('r','p')
        UNION ALL
        SELECT c.relname || '.' || a.attname, col_description(c.oid,a.attnum)
        FROM pg_attribute a JOIN pg_class c ON c.oid=a.attrelid JOIN pg_namespace n ON n.oid=c.relnamespace
        WHERE n.nspname='app' AND c.relkind IN ('r','p') AND a.attnum>0 AND NOT a.attisdropped
    """.trimIndent()
    val violations = mutableListOf<String>()
    var inspected = 0
    connection.createStatement().use { statement ->
        statement.executeQuery(sql).use { rows ->
            while (rows.next()) {
                inspected++
                val comment = rows.getString("description")
                if (comment.isNullOrBlank() || !Regex("[가-힣]").containsMatchIn(comment) || '\n' in comment || '\r' in comment) violations.add(rows.getString("name"))
            }
        }
    }
    check(inspected > 0) { "No application schema comment targets found" }
    return violations
}

/** 독립 JDBC 연결에서 최종 상태를 숫자로 관측한다. */
fun scalar(connection: Connection, sql: String): Int = connection.createStatement().use { statement ->
    statement.executeQuery(sql).use { rows ->
        check(rows.next())
        rows.getInt(1)
    }
}
