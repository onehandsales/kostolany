package com.kostolany.foundation

import com.kostolany.server.shared.infrastructure.DatabaseConfiguration
import com.kostolany.server.shared.infrastructure.RuntimeDatabaseProperties
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EntityManager
import jakarta.persistence.EntityManagerFactory
import jakarta.persistence.Id
import jakarta.persistence.Table
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.springframework.aop.support.AopUtils
import org.springframework.context.annotation.AnnotationConfigApplicationContext
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.mock.env.MockEnvironment
import org.springframework.orm.jpa.JpaTransactionManager
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean
import org.springframework.orm.jpa.SharedEntityManagerCreator
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.EnableTransactionManagement
import org.springframework.transaction.annotation.Transactional
import org.springframework.transaction.support.TransactionSynchronizationManager
import java.io.IOException
import java.sql.SQLException
import java.util.UUID
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CyclicBarrier
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import javax.sql.DataSource

/** 실제 Spring 프록시·runtime 역할·PostgreSQL 연결로 원자성과 경합을 검증한다. */
@Tag("integration")
class DatabaseIntegrationTest {
    /** 관리 스키마 CREATE만 부여되거나 앱 함수 소유자가 된 runtime도 시작 단계에서 거절한다. */
    @Test
    fun privilegedRuntimeCannotStart() {
        IsolatedDatabase().use { database ->
            database.install()
            database.admin().use { connection ->
                connection.createStatement().use { statement -> statement.execute("GRANT CREATE ON SCHEMA auth TO foundation_runtime") }
                val createFailure = assertThrows(IllegalStateException::class.java) { DatabaseConfiguration().dataSource(database.runtimeProperties(), MockEnvironment().apply { setActiveProfiles("test") }) }
                assertEquals("Runtime database role is privileged", createFailure.cause?.message)
                connection.createStatement().use { statement ->
                    statement.execute("REVOKE CREATE ON SCHEMA auth FROM foundation_runtime")
                    statement.execute("ALTER FUNCTION app.utf16_length(text) OWNER TO foundation_runtime")
                }
                val ownerFailure = assertThrows(IllegalStateException::class.java) { DatabaseConfiguration().dataSource(database.runtimeProperties(), MockEnvironment().apply { setActiveProfiles("test") }) }
                assertEquals("Runtime database role is privileged", ownerFailure.cause?.message)
            }
        }
    }

    /** 같은 transaction에 참여한 JPA/JDBC의 commit과 중간·flush·commit 실패 rollback을 별도 연결에서 관측한다. */
    @Test
    fun springProxyCommitAndRollbackAreObservedOutsideTransaction() {
        IsolatedDatabase().use { database ->
            database.install()
            context(database).use { context ->
                val service = context.getBean(TransactionFixtureService::class.java)
                assertTrue(AopUtils.isAopProxy(service))
                assertFalse(TransactionSynchronizationManager.isActualTransactionActive())
                service.pairedWrite("success")
                database.runtime.connection.use { assertEquals(2, scalar(it, "SELECT count(*) FROM foundation_fixture.probe")) }
                for (mode in listOf("runtime", "error", "checked", "flush", "commit")) {
                    val failure = assertThrows(Throwable::class.java) { service.pairedWrite(mode) }
                    when (mode) {
                        "runtime" -> assertTrue(failure is IllegalStateException)
                        "error" -> assertTrue(failure is AssertionError)
                        "checked" -> assertTrue(failure is IOException)
                        else -> assertEquals(if (mode == "flush") "23505" else "23503", generateSequence(failure) { it.cause }.filterIsInstance<SQLException>().firstOrNull()?.sqlState)
                    }
                    database.runtime.connection.use { assertEquals(2, scalar(it, "SELECT count(*) FROM foundation_fixture.probe"), mode) }
                }
                assertFalse(TransactionSynchronizationManager.isActualTransactionActive())
            }
        }
    }

    /** 두 독립 연결이 동시에 UNIQUE와 version 조건에 도달하고 최종 저장 결과가 하나로 수렴하는지 확인한다. */
    @Test
    fun overlappingTransactionsEnforceUniqueAndVersion() {
        IsolatedDatabase().use { database ->
            database.install()
            context(database).use { context ->
                val service = context.getBean(TransactionFixtureService::class.java)
                val barrier = CyclicBarrier(2)
                val connections = ConcurrentLinkedQueue<Int>()
                val workers = Executors.newFixedThreadPool(2)
                try {
                    val futures = (1..2).map {
                        workers.submit<String> {
                            try {
                                service.racingInsert(barrier, connections)
                                "commit"
                            } catch (failure: Exception) {
                                val sql = generateSequence<Throwable>(failure) { it.cause }.filterIsInstance<SQLException>().firstOrNull()
                                sql?.sqlState ?: throw failure
                            }
                        }
                    }
                    assertEquals(listOf("23505", "commit"), futures.map { it.get(15, TimeUnit.SECONDS) }.sorted())
                    assertEquals(2, connections.distinct().size)
                    database.runtime.connection.use { assertEquals(1, scalar(it, "SELECT count(*) FROM foundation_fixture.probe WHERE label='race'")) }
                    val versionBarrier = CyclicBarrier(2)
                    connections.clear()
                    val updates = (1..2).map { workers.submit<Int> { service.racingVersion(versionBarrier, connections) } }
                    assertEquals(listOf(0, 1), updates.map { it.get(15, TimeUnit.SECONDS) }.sorted())
                    assertEquals(2, connections.distinct().size)
                    database.runtime.connection.use { assertEquals(2, scalar(it, "SELECT version FROM foundation_fixture.probe WHERE label='race'")) }
                } finally {
                    workers.shutdownNow()
                    assertTrue(workers.awaitTermination(10, TimeUnit.SECONDS))
                }
            }
        }
    }

    /** runtime의 앱 DML·필요 함수만 허용하고 DDL·Auth 관리·SQL NULL 우회와 참조 오류를 거절한다. */
    @Test
    fun runtimePrivilegesAndActualAppConstraints() {
        IsolatedDatabase().use { database ->
            database.install()
            val subject = UUID.randomUUID()
            val user = UUID.randomUUID()
            database.admin().use { connection ->
                connection.prepareStatement("INSERT INTO auth.users(id) VALUES (?)").use {
                    it.setObject(1, subject)
                    it.executeUpdate()
                }
            }
            database.runtime.connection.use { connection ->
                connection.prepareStatement("INSERT INTO app.app_user(id,auth_subject) VALUES (?,?)").use {
                    it.setObject(1, user)
                    it.setObject(2, subject)
                    assertEquals(1, it.executeUpdate())
                }
                connection.prepareStatement("INSERT INTO app.profile(user_id,name) VALUES (?,?)").use {
                    it.setObject(1, user)
                    it.setString(2, "검증 계정")
                    assertEquals(1, it.executeUpdate())
                }
                assertEquals(2, scalar(connection, "SELECT app.utf16_length('😀')"))
                val denied = listOf(
                    "CREATE TABLE app.forbidden(id integer)",
                    "ALTER TABLE app.app_user ADD COLUMN forbidden integer",
                    "INSERT INTO auth.users(id) VALUES (gen_random_uuid())",
                    "CREATE TABLE auth.forbidden(id integer)",
                    "SELECT * FROM app_migrations.flyway_schema_history",
                )
                denied.forEach { sql -> assertEquals("42501", assertThrows(SQLException::class.java) { connection.createStatement().use { it.execute(sql) } }.sqlState) }
                assertEquals("23502", assertThrows(SQLException::class.java) { connection.createStatement().use { it.execute("UPDATE app.profile SET name=NULL") } }.sqlState)
                assertEquals("23514", assertThrows(SQLException::class.java) { connection.createStatement().use { it.execute("UPDATE app.profile SET version=0") } }.sqlState)
                assertEquals("23503", assertThrows(SQLException::class.java) { connection.createStatement().use { it.execute("INSERT INTO app.app_user(id,auth_subject) VALUES (gen_random_uuid(),gen_random_uuid())") } }.sqlState)
                assertEquals(1, scalar(connection, "SELECT count(*) FROM app.profile WHERE version=1"))
            }
            context(database).use { context ->
                val pool = context.getBean(DataSource::class.java)
                pool.connection.use { connection ->
                    assertEquals(0, scalar(connection, "SELECT count(*) FROM pg_roles WHERE rolname=current_user AND (rolsuper OR rolbypassrls)"))
                    connection.createStatement().use { statement ->
                        statement.executeQuery("SHOW statement_timeout").use { rows ->
                            rows.next()
                            assertEquals("5s", rows.getString(1))
                        }
                    }
                }
            }
        }
    }

    /** 두 격리 환경에서 같은 제품 연결 팩토리와 시험 transaction 구성을 사용한다. */
    private fun context(database: IsolatedDatabase): AnnotationConfigApplicationContext = transactionFixtureContext(database.runtimeProperties())
}

/** 시험 전용 테이블만 매핑하며 제품 Entity나 업무 모델을 미리 생성하지 않는다. */
@Entity
@Table(name = "probe", schema = "foundation_fixture")
class TransactionProbe(@Id var id: UUID, @Column(nullable = false) var label: String)

/** Hibernate 자동 DDL 없이 같은 DataSource의 JPA와 JDBC를 하나의 transaction manager로 묶는다. */
@Configuration(proxyBeanMethods = false)
@EnableTransactionManagement
class TransactionFixtureConfiguration {
    /** 시험 Entity만 검색하고 운영 스키마 자동 생성은 금지한다. */
    @Bean
    fun entityManagerFactory(dataSource: DataSource): LocalContainerEntityManagerFactoryBean = LocalContainerEntityManagerFactoryBean().apply {
        setDataSource(dataSource)
        setPackagesToScan("com.kostolany.foundation")
        jpaVendorAdapter = HibernateJpaVendorAdapter()
        setJpaPropertyMap(mapOf("hibernate.hbm2ddl.auto" to "none", "hibernate.show_sql" to "false"))
    }

    /** JDBC도 동일한 Spring transaction에 참여하도록 DataSource를 명시한다. */
    @Bean
    fun transactionManager(factory: EntityManagerFactory, dataSource: DataSource): JpaTransactionManager = JpaTransactionManager(factory).apply { setDataSource(dataSource) }

    /** 주입용 EntityManager는 현재 transaction의 실제 EntityManager로 위임한다. */
    @Bean
    fun entityManager(factory: EntityManagerFactory): EntityManager = SharedEntityManagerCreator.createSharedEntityManager(factory)

    /** 제품과 동일한 JDBC 자원 결합 동작을 사용한다. */
    @Bean
    fun jdbc(dataSource: DataSource): JdbcTemplate = JdbcTemplate(dataSource)
}

/** 실패 주입과 경합만 수행하는 시험 전용 application service다. */
@Service
class TransactionFixtureService(private val entityManager: EntityManager, private val jdbc: JdbcTemplate) {
    /** JPA 첫 쓰기 이후 JDBC·flush·commit 실패가 모든 변경을 롤백하는지 시험한다. */
    @Transactional(rollbackFor = [Exception::class])
    fun pairedWrite(mode: String) {
        check(TransactionSynchronizationManager.isActualTransactionActive())
        entityManager.persist(TransactionProbe(UUID.randomUUID(), "$mode-jpa"))
        entityManager.flush()
        when (mode) {
            "runtime" -> throw IllegalStateException("Synthetic rollback")
            "error" -> throw AssertionError("Synthetic rollback")
            "checked" -> throw IOException("Synthetic checked rollback")
            "flush" -> {
                entityManager.persist(TransactionProbe(UUID.randomUUID(), "$mode-jpa"))
                entityManager.flush()
            }
            "commit" -> jdbc.update("INSERT INTO foundation_fixture.probe(id,label,parent_id) VALUES (?,?,?)", UUID.randomUUID(), "$mode-jdbc", UUID.randomUUID())
            else -> jdbc.update("INSERT INTO foundation_fixture.probe(id,label) VALUES (?,?)", UUID.randomUUID(), "$mode-jdbc")
        }
    }

    /** 두 transaction이 연결을 확보한 뒤 같은 업무 키로 실제 UNIQUE 충돌을 일으킨다. */
    @Transactional
    fun racingInsert(barrier: CyclicBarrier, connections: ConcurrentLinkedQueue<Int>) {
        connections.add(requireNotNull(jdbc.queryForObject("SELECT pg_backend_pid()", Int::class.java)))
        barrier.await(5, TimeUnit.SECONDS)
        jdbc.update("INSERT INTO foundation_fixture.probe(id,label) VALUES (?,?)", UUID.randomUUID(), "race")
    }

    /** 같은 예상 버전의 두 변경 중 하나만 저장되는지 독립 transaction에서 확인한다. */
    @Transactional
    fun racingVersion(barrier: CyclicBarrier, connections: ConcurrentLinkedQueue<Int>): Int {
        connections.add(requireNotNull(jdbc.queryForObject("SELECT pg_backend_pid()", Int::class.java)))
        jdbc.queryForObject("SELECT txid_current()", Long::class.java)
        barrier.await(5, TimeUnit.SECONDS)
        return jdbc.update("UPDATE foundation_fixture.probe SET version=version+1 WHERE label='race' AND version=1")
    }
}

/** 일반 PostgreSQL과 로컬 Supabase에서 동일한 제품 연결·Spring 프록시 구성을 사용한다. */
fun transactionFixtureContext(properties: RuntimeDatabaseProperties): AnnotationConfigApplicationContext {
    val context = AnnotationConfigApplicationContext()
    val environment = MockEnvironment().withProperty("spring.profiles.active", "test")
    environment.setActiveProfiles("test")
    context.registerBean("dataSource", DataSource::class.java, java.util.function.Supplier { DatabaseConfiguration().dataSource(properties, environment) })
    context.register(TransactionFixtureConfiguration::class.java, TransactionFixtureService::class.java)
    try {
        context.refresh()
        return context
    } catch (failure: Throwable) {
        context.close()
        throw failure
    }
}
