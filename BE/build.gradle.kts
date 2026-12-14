import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.security.MessageDigest
import java.time.Instant

plugins {
    kotlin("jvm") version "2.2.21"
    kotlin("plugin.spring") version "2.2.21"
    kotlin("plugin.jpa") version "2.2.21"
    kotlin("plugin.allopen") version "2.2.21"
    id("org.springframework.boot") version "3.5.16"
    id("io.spring.dependency-management") version "1.1.7"
}

group = "com.kostolany"
version = "0.1.0-SNAPSHOT"
extra["kotlin.version"] = "2.2.21"

repositories { mavenCentral() }

kotlin {
    jvmToolchain(21)
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_21)
        freeCompilerArgs.add("-Xjsr305=strict")
    }
}

allOpen {
    annotation("jakarta.persistence.Entity")
    annotation("jakarta.persistence.MappedSuperclass")
    annotation("jakarta.persistence.Embeddable")
}

val ktlint by configurations.creating

dependencies {
    implementation("org.springframework.boot:spring-boot-starter-web")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    implementation("org.springframework.boot:spring-boot-starter-oauth2-resource-server")
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation("com.fasterxml.jackson.module:jackson-module-kotlin")
    implementation("org.jetbrains.kotlin:kotlin-reflect")
    implementation("org.flywaydb:flyway-core")
    implementation("org.flywaydb:flyway-database-postgresql")
    implementation("org.apache.httpcomponents.client5:httpclient5")
    implementation("com.apple.itunes.storekit:app-store-server-library:5.2.0")
    runtimeOnly("com.twelvemonkeys.imageio:imageio-webp:3.15.0")
    runtimeOnly("org.postgresql:postgresql")
    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("org.springframework.security:spring-security-test")
    testImplementation("org.testcontainers:postgresql")
    testImplementation("org.testcontainers:junit-jupiter")
    testImplementation("com.tngtech.archunit:archunit:1.4.1")
    testImplementation("org.jetbrains.kotlin:kotlin-compiler-embeddable:2.2.21")
    testImplementation("org.bouncycastle:bcpkix-jdk18on:1.84")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    ktlint("com.pinterest.ktlint:ktlint-cli:1.7.1")
}

// 기존 통합 SQL의 외곽 transaction만 제거하고 나머지 내용을 그대로 실행 자원으로 만든다.
val prepareMigrations by tasks.registering {
    val sourceDirectory = rootDir.resolve("../AGENT/DESIGN/DB_API_INTEGRATION/ddl")
    val names = listOf("000_prerequisites", "010_confirmed_structure", "020_conditional_measurement", "030_internal_support")
    val destination = layout.buildDirectory.dir("generated/migration-resources/db/migration")
    inputs.files(names.map { sourceDirectory.resolve("$it.sql") })
    outputs.dir(destination)
    doLast {
        val directory = destination.get().asFile
        directory.mkdirs()
        names.forEachIndexed { index, name ->
            val original = sourceDirectory.resolve("$name.sql").readText()
            require(Regex("(?m)^BEGIN;$").findAll(original).count() == 1)
            require(Regex("(?m)^COMMIT;$").findAll(original).count() == 1)
            val sql = original.replace(Regex("(?m)^BEGIN;\\n"), "").replace(Regex("(?m)^COMMIT;\\n?"), "")
            directory.resolve("V${index + 1}__${name.substringAfter('_')}.sql").writeText(sql)
        }
    }
}

tasks.processResources {
    dependsOn(prepareMigrations)
    from(layout.buildDirectory.dir("generated/migration-resources"))
}

tasks.withType<Test>().configureEach {
    val verificationSources = files(
        fileTree("src") { include("**/*.kt", "**/*.kts", "**/*.yml", "**/spring.factories") },
        "build.gradle.kts",
        "settings.gradle.kts",
        "gradle.properties",
        "validation/docker",
        "validation/account-contract.cjs",
        "validation/onboarding-contract.cjs",
        "validation/relationship-contract.cjs",
        "validation/hidden-story-contract.cjs",
        "validation/reading-contract.cjs",
        "validation/library-contract.cjs",
        "validation/draft-contract.cjs",
        fileTree("../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY") { include("*.md") },
        "../AGENT/DESIGN/DB_API_DETAIL/ACCOUNT.md",
        "../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY.md",
        "../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS.md",
        fileTree("../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS") { include("*.md") },
        "../AGENT/DESIGN/DB_API_INTEGRATION/openapi/openapi.json",
        fileTree("../AGENT/DESIGN/DB_API_INTEGRATION/ddl") { include("*.sql") },
        fileTree("../AGENT/DESIGN/DB_API_INTEGRATION/validation") { include("*.sql", "*.cjs", "examples.json", "review-cases.json", "traceability.json", "openapi-3.0-schema-2024-10-18.json") },
    )
    inputs.files(verificationSources)
    inputs.property("databaseTestApproval", providers.environmentVariable("KOSTOLANY_DB_TEST_APPROVED").orElse("false"))
    doFirst {
        val directory = layout.buildDirectory.dir("reports/verification").get().asFile
        directory.mkdirs()
        directory.resolve("$name-started-at-utc.txt").writeText(Instant.now().toString())
        val manifest = verificationSources.files.filter { it.isFile }.sortedBy { it.absolutePath }.joinToString("\n") { file ->
            val digest = MessageDigest.getInstance("SHA-256").digest(file.readBytes()).joinToString("") { "%02x".format(it) }
            "$digest  ${file.relativeTo(rootDir).invariantSeparatorsPath}"
        }
        directory.resolve("$name-inputs.sha256").writeText(manifest + "\n")
    }
    useJUnitPlatform()
    maxParallelForks = 1
    systemProperty("project.root", rootDir.absolutePath)
    testLogging { events("failed", "skipped") }
}

tasks.test { useJUnitPlatform { excludeTags("architecture", "documentation", "integration", "migration", "schema", "supabase") } }

mapOf(
    "koreanDocCheck" to "documentation",
    "architectureTest" to "architecture",
    "integrationTest" to "integration",
    "migrationTest" to "migration",
    "schemaCommentTest" to "schema",
    "supabaseTest" to "supabase",
).forEach { (taskName, tag) ->
    tasks.register<Test>(taskName) {
        group = "verification"
        description = "선택한 $tag 계약을 실제 시험으로 확인한다."
        testClassesDirs = sourceSets.test.get().output.classesDirs
        classpath = sourceSets.test.get().runtimeClasspath
        useJUnitPlatform { includeTags(tag) }
        shouldRunAfter(tasks.test)
        if (tag in setOf("integration", "migration", "schema", "supabase")) {
            // Testcontainers의 사용자 설정 자동 저장을 실제 홈 대신 시험 산출물에 한정한다.
            val isolatedHome = layout.buildDirectory.dir("tmp/$taskName/testcontainers-home")
            systemProperty("user.home", isolatedHome.get().asFile.absolutePath)
            environment("DOCKER_CONFIG", isolatedHome.get().dir("docker-config").asFile.absolutePath)
            inputs.property("localDockerSocket", providers.environmentVariable("DOCKER_HOST").orElse("missing"))
            inputs.property("ryukDisabled", providers.environmentVariable("TESTCONTAINERS_RYUK_DISABLED").orElse("false"))
            outputs.upToDateWhen { false }
            doFirst { isolatedHome.get().asFile.mkdirs() }
        }
    }
}

tasks.register<JavaExec>("formatCheck") {
    group = "verification"
    classpath = ktlint
    mainClass.set("com.pinterest.ktlint.Main")
    args("src/**/*.kt", "*.gradle.kts")
}

tasks.register<JavaExec>("formatApply") {
    group = "formatting"
    classpath = ktlint
    mainClass.set("com.pinterest.ktlint.Main")
    args("--format", "src/**/*.kt", "*.gradle.kts")
}

tasks.register<Exec>("localEnvironmentGuardTest") {
    group = "verification"
    description = "로컬 Supabase 포트 제한과 보조 코드 한글 선언 주석을 실제 반례로 확인한다."
    commandLine("python3", "validation/docker", "--self-test")
}

tasks.named("koreanDocCheck") { dependsOn("localEnvironmentGuardTest") }

tasks.register<JavaExec>("migrateDatabase") {
    group = "database"
    description = "명시적으로 제공한 migration 전용 자격으로 신규 설치 SQL을 적용한다."
    classpath = sourceSets.main.get().runtimeClasspath
    mainClass.set("com.kostolany.server.shared.infrastructure.DatabaseMigrationKt")
}

tasks.check {
    dependsOn("formatCheck", "koreanDocCheck", "architectureTest", "integrationTest", "migrationTest", "schemaCommentTest")
}

springBoot { mainClass.set("com.kostolany.server.KostolanyApplicationKt") }
