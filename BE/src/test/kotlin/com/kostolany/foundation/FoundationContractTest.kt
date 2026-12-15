package com.kostolany.foundation

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.databind.node.ArrayNode
import com.fasterxml.jackson.databind.node.ObjectNode
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.TimeUnit
import kotlin.io.path.readText

/** 기존 통합 계약의 변경을 제한하고 기존 정적 검사 결과는 별도 build 경로에 보존한다. */
class FoundationContractTest {
    /** 실제 실행하는 모든 로컬 계약 검사기가 재실행 판단과 검증 입력 해시에 포함되어야 한다. */
    @Test
    fun executedContractScriptsAreRecordedInputs() {
        val root = Path.of(System.getProperty("project.root"))
        val required = Files.list(root.resolve("validation")).use { files ->
            files.filter { it.fileName.toString().endsWith(".cjs") }.map { root.relativize(it).toString() }.toList().toSet()
        }
        val recorded = root.resolve("build/reports/verification/test-inputs.sha256").readText().lineSequence()
            .filter { it.isNotBlank() }.map { it.substringAfter("  ") }.toSet()
        assertTrue("validation/public-identity-contract.cjs" in required)
        assertEquals(emptySet<String>(), required - recorded)
        val omitted = "validation/public-identity-contract.cjs"
        assertEquals(setOf(omitted), required - (recorded - omitted))
    }

    /** 검토한 입력과 사진 응답 수정만 허용하고 인계 OpenAPI의 나머지 계약을 보존한다. */
    @Test
    fun onlyReviewedCorrectionsChangeTheSpecification() {
        val root = Path.of(System.getProperty("project.root")).parent
        val relative = "AGENT/DESIGN/DB_API_INTEGRATION/openapi/openapi.json"
        val process = ProcessBuilder("git", "show", "b307c4ae61d6c4668eed42f615e54359e1a5b991:$relative").directory(root.toFile()).start()
        val original = process.inputStream.bufferedReader().readText()
        assertTrue(process.waitFor(10, TimeUnit.SECONDS))
        assertEquals(0, process.exitValue(), "Handoff commit must be available for contract comparison")
        val mapper = ObjectMapper()
        val before = mapper.readTree(original)
        val after = mapper.readTree(root.resolve(relative).toFile())
        val pattern = "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-4[0-9a-fA-F]{3}-[89abAB][0-9a-fA-F]{3}-[0-9a-fA-F]{12}$"
        assertEquals(pattern, after["components"]["schemas"]["UUID"]["pattern"].asText())
        (before["components"]["schemas"]["UUID"] as ObjectNode).put("pattern", pattern)
        for ((field, maximum) in listOf("name" to 50, "bio" to 160)) {
            val property = before["components"]["schemas"]["ACC004Request"]["properties"][field] as ObjectNode
            property.remove("maxLength")
            property.put("x-normalized-maxLength", maximum)
            property.put("x-normalization", "profile-$field")
            property.put("description", "NFC 및 ACCOUNT의 공백/줄바꿈 정규화 후 최대 $maximum Unicode 코드 포인트다. 요청 원문은 공통 UTF-8 JSON 64KiB 본문 상한으로 제한하며 정규화 전 코드 포인트 수를 표시 길이로 사용하지 않는다.")
        }
        val note = before["components"]["schemas"]["LIB011Request"]["properties"]["text"] as ObjectNode
        note.remove("maxLength")
        note.remove("x-length-unit")
        note.put("x-normalized-maxLength", 32768)
        note.put("x-normalization", "note-utf8")
        note.put("description", "NFC 정규화 후 최대 32768 UTF-8 bytes다. 공백뿐인 입력도 정규 바이트 한도 검사 후 null로 저장한다. 요청 JSON 원문은 2MiB 상한으로 별도 제한한다.")
        val preparationResponses = before["paths"]["/v1/me/asset-preparations"]["post"]["responses"] as ObjectNode
        val invalidSigningResponse = preparationResponses["500"].deepCopy<ObjectNode>()
        invalidSigningResponse.put("description", "준비가 접수됐지만 Storage 서명 응답을 검증하지 못했다. 같은 명령으로 준비를 재확인한다.")
        preparationResponses.set<ObjectNode>("502", invalidSigningResponse)
        val access = before["paths"]["/v1/assets/{assetId}/access"]["get"]["parameters"] as ArrayNode
        access.remove(3)
        access.insert(3, mapper.readTree("""{"name":"expectedAssetVersion","in":"query","required":false,"schema":{"type":"integer","minimum":1,"maximum":9007199254740991}}"""))
        access.insert(4, mapper.readTree("""{"name":"contentVersion","in":"query","required":false,"description":"story 문맥에서 필수이며 다른 문맥에서는 허용하지 않는다.","schema":{"type":"string","minLength":1,"maxLength":96}}"""))
        (access[5] as ObjectNode).put("description", "story 문맥에서만 허용하며 CNT-001의 검증을 적용한다.")
        (before["components"]["schemas"]["AssetAccess"] as ObjectNode).set<JsonNode>(
            "oneOf",
            mapper.readTree("""[{"properties":{"kind":{"enum":["signed"]},"expiresAt":{"${'$'}ref":"#/components/schemas/Time"}}},{"properties":{"kind":{"enum":["external"]},"expiresAt":{"type":"string","nullable":true,"enum":[null]}}}]"""),
        )
        assertEquals(before, after)
        val accepts = Regex(pattern)
        assertTrue(accepts.matches("FFFFFFFF-FFFF-4FFF-8FFF-FFFFFFFFFFFF"))
        assertTrue(accepts.matches("ffffffff-ffff-4fff-8fff-ffffffffffff"))
        assertFalse(accepts.matches("ffffffff-ffff-1fff-8fff-ffffffffffff"))
        assertFalse(accepts.matches("1-1-1-1-1"))
        assertTrue(root.resolve("AGENT/DESIGN/DB_API_DETAIL/ACCOUNT.md").readText().contains("대소문자는 수신 시 정규화"))
    }

    /** 기존 AJV 검사기의 원본·예시·참조 검사를 실행하되 과거 검증 결과 파일은 덮어쓰지 않는다. */
    @Test
    fun integratedOpenApiValidatorWritesOnlyBuildOutput() {
        val root = Path.of(System.getProperty("project.root"))
        val directory = root.resolve("../AGENT/DESIGN/DB_API_INTEGRATION/validation").normalize()
        val output = root.resolve("build/reports/contracts/openapi-result.json")
        Files.createDirectories(output.parent)
        val script = """
            const fs = require('fs');
            const path = require('path');
            const originalWrite = fs.writeFileSync;
            // 기존 검사기의 결과 쓰기만 이번 build 경로로 돌리고 다른 쓰기는 거절한다.
            fs.writeFileSync = (target, data) => {
              if (path.resolve(target) !== path.join(path.dirname(process.argv[1]), 'openapi-result.json')) throw new Error('Unexpected validation write');
              const result = JSON.parse(data);
              result.sourceValidatorDate = result.date;
              delete result.date;
              result.executedAtUTC = new Date().toISOString();
              originalWrite(process.argv[2], JSON.stringify(result, null, 2));
            };
            require(process.argv[1]);
        """.trimIndent()
        val process = ProcessBuilder("node", "-e", script, directory.resolve("validate_openapi.cjs").toString(), output.toString())
            .directory(root.parent.toFile()).redirectErrorStream(true).redirectOutput(root.resolve("build/reports/contracts/openapi-console.txt").toFile()).start()
        try {
            assertTrue(process.waitFor(60, TimeUnit.SECONDS), "OpenAPI validation timeout")
            assertEquals(0, process.exitValue(), "See build/reports/contracts/openapi-console.txt")
            val result = ObjectMapper().readTree(output.toFile())
            assertEquals("passed", result["result"].asText())
            assertEquals(115, result["operations"].asInt())
            assertTrue(result["negativeCases"].asInt() > 0)
        } finally {
            if (process.isAlive) process.destroyForcibly().waitFor(5, TimeUnit.SECONDS)
        }
    }
}
