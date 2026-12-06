package com.kostolany.foundation

import org.jetbrains.kotlin.cli.jvm.compiler.EnvironmentConfigFiles
import org.jetbrains.kotlin.cli.jvm.compiler.KotlinCoreEnvironment
import org.jetbrains.kotlin.com.intellij.openapi.util.Disposer
import org.jetbrains.kotlin.com.intellij.psi.PsiElement
import org.jetbrains.kotlin.com.intellij.psi.PsiErrorElement
import org.jetbrains.kotlin.com.intellij.psi.PsiWhiteSpace
import org.jetbrains.kotlin.com.intellij.psi.util.PsiTreeUtil
import org.jetbrains.kotlin.config.CompilerConfiguration
import org.jetbrains.kotlin.kdoc.psi.api.KDoc
import org.jetbrains.kotlin.psi.KtClassInitializer
import org.jetbrains.kotlin.psi.KtClassOrObject
import org.jetbrains.kotlin.psi.KtDeclaration
import org.jetbrains.kotlin.psi.KtEnumEntry
import org.jetbrains.kotlin.psi.KtLambdaExpression
import org.jetbrains.kotlin.psi.KtNamedDeclaration
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtObjectLiteralExpression
import org.jetbrains.kotlin.psi.KtProperty
import org.jetbrains.kotlin.psi.KtPropertyAccessor
import org.jetbrains.kotlin.psi.KtPsiFactory
import org.jetbrains.kotlin.psi.KtSecondaryConstructor
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import java.nio.file.Path
import kotlin.io.path.readText

/** 실제 Kotlin 구문 트리로 선언과 인접 KDoc을 연결하고 검사기의 거절 능력을 확인한다. */
@Tag("documentation")
class KoreanDocumentationTest {
    /** 운영·테스트·빌드 소스 전체를 검사하고 생성 Wrapper 외 수동 파일은 제외하지 않는다. */
    @Test
    fun allManualKotlinHasAdjacentKoreanDocumentation() {
        val root = Path.of(System.getProperty("project.root"))
        val paths = root.resolve("src").toFile().walkTopDown().filter { it.isFile && it.extension in setOf("kt", "kts") }.map { it.toPath() }.toList() +
            listOf(root.resolve("build.gradle.kts"), root.resolve("settings.gradle.kts"))
        assertTrue(paths.isNotEmpty())
        val violations = paths.flatMap { path -> documentationViolations(path.readText(), root.relativize(path).toString()) }
        assertEquals(emptyList<String>(), violations)
    }

    /** 접근 제한·어노테이션·지역/확장 함수·보조 생성자·accessor·init도 검사 대상인지 확인한다. */
    @Test
    fun declarationFixturesRejectMissingEmptyAndEnglishComments() {
        val declarations = listOf(
            "class Sample", "interface Sample", "enum class Sample { ONE }", "object Sample",
            "private fun sample() = Unit", "fun String.sample() = this",
            "@Deprecated(\"old\") private fun sample() = Unit",
            "/** 바깥 함수의 검사 범위를 유지한다. */ fun outer() { fun inner() = Unit }",
            "/** 클래스의 생성 경계를 설명한다. */ class Sample { constructor(value: Int) }",
            "/** 클래스의 초기화를 설명한다. */ class Sample { init { } }",
            "/** 클래스의 접근자를 포함한다. */ class Sample { val value: Int get() = 1 }",
            "/** 클래스의 재정의 함수를 포함한다. */ class Sample { override fun toString() = \"a\" }",
            "val callback = { value: Int -> value + 1 }",
            "val item = object { /** 결과를 반환한다. */ fun call() = 1 }",
        )
        declarations.forEach { assertTrue(documentationViolations(it, "fixture.kt").isNotEmpty(), it) }
        listOf("/** */ fun sample() = Unit", "/** English only. */ fun sample() = Unit", "// 한글 설명이 있지만 KDoc이 아니다.\nfun sample() = Unit", "/** 첫 문장이\n * 두 줄로 나뉜다. */ fun sample() = Unit").forEach {
            assertTrue(documentationViolations(it, "fixture.kt").isNotEmpty(), it)
        }
        val valid = """
            /** 첫 문장을 한 줄로 설명한다. */
            class Sample {
                /** 초기화 시 입력 상태를 확인한다. */
                init { }
                /** 보조 생성자의 입력을 보존한다. */
                constructor(value: Int)
                val value: Int
                    /** 현재 값을 계산해서 반환한다. */
                    get() = 1
                /** 재정의한 결과를 반환한다. */
                override fun toString() = "sample"
                /** 지역 함수의 소유 범위를 보존한다. */
                private fun outer() {
                    /** 지역 호출의 결과를 반환한다. */
                    fun inner() = Unit
                }
            }
            /** 이름 있는 함수형 값의 입력을 보존한다. */
            val callback = { value: Int -> value }
            /** 어노테이션 위에서 함수의 책임을 설명한다. */
            @Deprecated("old") private fun String.sample() = this
        """.trimIndent()
        assertEquals(emptyList<String>(), documentationViolations(valid, "fixture.kt"))
        assertTrue(documentationViolations("fun missing() = Unit", "src/generated/Manual.kt").isNotEmpty())
        assertTrue(documentationViolations("fun missing() = Unit", "build/Manual.kt").isNotEmpty())
    }
}

/** Kotlin PSI 선언을 순회하며 문자열 안의 한글이나 다른 선언의 주석을 인정하지 않는다. */
fun documentationViolations(source: String, filename: String): List<String> {
    val disposable = Disposer.newDisposable()
    try {
        val environment = KotlinCoreEnvironment.createForProduction(disposable, CompilerConfiguration(), EnvironmentConfigFiles.JVM_CONFIG_FILES)
        val file = KtPsiFactory(environment.project).createFile(filename, source)
        val errors = mutableListOf<String>()
        PsiTreeUtil.collectElementsOfType(file, PsiErrorElement::class.java).forEach { errors.add("$filename: syntax error ${it.errorDescription}") }
        val elements = PsiTreeUtil.collectElements(file) { element ->
            (element is KtClassOrObject && element !is KtEnumEntry) || element is KtNamedFunction || element is KtSecondaryConstructor ||
                (element is KtPropertyAccessor && element.hasBody()) || element is KtClassInitializer ||
                (element is KtProperty && (element.initializer is KtLambdaExpression || element.initializer is KtNamedFunction))
        }
        for (element in elements) {
            val declaration = element as KtDeclaration
            val comment = declaration.docComment ?: adjacentDoc(element) ?: if (element.parent is KtObjectLiteralExpression) adjacentDoc(element.parent) ?: (element.parent.parent as? KtProperty)?.docComment else null
            val content = comment?.text?.removePrefix("/**")?.removeSuffix("*/")?.lines()?.map { it.trim().removePrefix("*").trim() }?.filter { it.isNotEmpty() }.orEmpty()
            val first = content.firstOrNull()
            if (first == null || !Regex("[가-힣]").containsMatchIn(first) || !first.endsWith(".")) {
                val line = source.take(element.textOffset).count { it == '\n' } + 1
                errors.add("$filename:$line: ${(declaration as? KtNamedDeclaration)?.name ?: declaration.javaClass.simpleName}: 한 줄 한글 KDoc 필요")
            }
        }
        return errors
    } finally {
        Disposer.dispose(disposable)
    }
}

/** init과 접근자처럼 주석 소유가 별도인 노드에서도 바로 앞 KDoc만 인정한다. */
private fun adjacentDoc(element: PsiElement): KDoc? {
    var previous = element.prevSibling
    while (previous is PsiWhiteSpace) previous = previous.prevSibling
    if (previous is KDoc) return previous
    var leaf = PsiTreeUtil.prevLeaf(element)
    while (leaf is PsiWhiteSpace) leaf = PsiTreeUtil.prevLeaf(leaf)
    return leaf?.let { PsiTreeUtil.getParentOfType(it, KDoc::class.java, false) }
}
