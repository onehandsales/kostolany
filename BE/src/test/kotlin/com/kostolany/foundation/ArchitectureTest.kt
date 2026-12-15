package com.kostolany.foundation

import com.tngtech.archunit.core.importer.ClassFileImporter
import com.tngtech.archunit.core.importer.ImportOption
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test

/** 실제 bytecode 의존성과 위반 fixture로 모듈·계층 경계를 검증한다. */
@Tag("architecture")
class ArchitectureTest {
    /** 제품 코드의 domain 순수성과 Controller·다른 모듈 내부 의존을 확인한다. */
    @Test
    fun productionDependenciesRespectBoundaries() {
        val classes = ClassFileImporter().withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS).importPackages("com.kostolany.server")
        assertTrue(classes.size > 0)
        val edges = classes.flatMap { type -> type.directDependenciesFromSelf.map { it.originClass.name to it.targetClass.name } }
        val controllers = classes.filter { it.isAnnotatedWith("org.springframework.web.bind.annotation.RestController") || it.isAnnotatedWith("org.springframework.stereotype.Controller") }.map { it.name }.toSet()
        assertEquals(emptyList<String>(), architectureViolations(edges, controllers))
        assertFalse(classes.any { it.name.contains("Fixture") || it.name.contains("_test") })
        assertTrue(controllers.isNotEmpty())
        assertTrue(controllers.all { name -> setOf("account", "analytics", "assets", "discovery", "community", "onboarding", "library", "reading", "collections", "content", "sharing", "membership", "media", "notification").any { name.startsWith("com.kostolany.server.$it.api.") } })
    }

    /** 컴파일한 실제 반례의 bytecode도 본 검사와 같은 수집 경로에서 실패해야 한다. */
    @Test
    fun compiledFixturesAreNotOnlyStringChecks() {
        val classes = ClassFileImporter().importClasses(com.kostolany.server.reviewfixture.domain.InvalidDomain::class.java, com.kostolany.server.reviewfixture.api.InvalidEndpoint::class.java)
        val edges = classes.flatMap { type -> type.directDependenciesFromSelf.map { it.originClass.name to it.targetClass.name } }
        val controllers = classes.filter { it.isAnnotatedWith("org.springframework.web.bind.annotation.RestController") }.map { it.name }.toSet()
        val failures = architectureViolations(edges, controllers)
        assertTrue(failures.any { it.startsWith("domain dependency") })
        assertTrue(failures.any { it.startsWith("controller dependency") })
    }

    /** 금지 방향·모듈 순환을 각각 검출하고 같은 모듈의 단순 application 저장 접근은 허용한다. */
    @Test
    fun forbiddenDependenciesActuallyFail() {
        val prefix = "com.kostolany.server."
        val bad = listOf(
            "alpha.api.AccountController" to "alpha.infrastructure.AccountRepository",
            "alpha.domain.Account" to "org.springframework.context.ApplicationContext",
            "alpha.domain.Account" to "jakarta.persistence.Entity",
            "alpha.domain.Account" to "org.hibernate.Session",
            "alpha.application.Service" to "beta.infrastructure.OtherRepository",
            "shared.application.SharedService" to "alpha.application.Service",
        ).map { (source, target) -> prefix + source to if (target.startsWith("org.") || target.startsWith("jakarta.")) target else prefix + target }
        bad.forEach { assertTrue(architectureViolations(listOf(it)).isNotEmpty(), it.toString()) }
        assertEquals(emptyList<String>(), architectureViolations(listOf(prefix + "alpha.application.Service" to prefix + "alpha.infrastructure.AccountRepository", prefix + "beta.application.Service" to prefix + "alpha.application.Query")))
        assertTrue(architectureViolations(listOf(prefix + "alpha.application.Service" to prefix + "beta.application.Query", prefix + "beta.application.Service" to prefix + "alpha.application.Query")).any { "cycle" in it })
    }
}

/** 같은 모듈 저장 접근은 보존하고 공개 application/query 외 타 모듈 내부 참조와 순환을 거절한다. */
fun architectureViolations(edges: List<Pair<String, String>>, controllers: Set<String> = emptySet()): List<String> {
    val prefix = "com.kostolany.server."
    val failures = mutableListOf<String>()
    val graph = mutableMapOf<String, MutableSet<String>>()
    for ((source, target) in edges) {
        val from = source.removePrefix(prefix).split('.')
        val to = target.removePrefix(prefix).split('.')
        if ("domain" in from && (target.startsWith("org.springframework.") || target.startsWith("jakarta.persistence.") || target.startsWith("org.hibernate.") || target.startsWith("java.net.http.") || target.startsWith("com.nimbusds."))) failures.add("domain dependency: $source -> $target")
        if ((source in controllers || source.substringAfterLast('.').endsWith("Controller")) && (target.contains(".infrastructure.") || target.contains("Repository") || target.startsWith("com.nimbusds.") || target.startsWith("java.net.http."))) failures.add("controller dependency: $source -> $target")
        if (source.startsWith(prefix) && target.startsWith(prefix) && from.size > 2 && to.size > 2 && from[0] != to[0]) {
            graph.getOrPut(from[0]) { mutableSetOf() }.add(to[0])
            if (from[0] == "shared" || (to[0] != "shared" && to[1] !in setOf("application", "query"))) failures.add("module internal dependency: $source -> $target")
        }
    }
    /** 방문 중인 모듈을 다시 만나면 실제 의존 방향의 순환으로 판정한다. */
    fun visit(module: String, active: Set<String>): Boolean {
        if (module in active) return true
        return graph[module].orEmpty().any { visit(it, active + module) }
    }
    graph.keys.filter { visit(it, emptySet()) }.forEach { failures.add("module cycle: $it") }
    return failures.distinct()
}
