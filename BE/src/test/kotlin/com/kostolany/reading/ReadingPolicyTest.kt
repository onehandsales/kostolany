package com.kostolany.reading
import com.fasterxml.jackson.databind.ObjectMapper
import com.kostolany.server.content.application.PublishedDocumentIntegrity
import com.kostolany.server.content.application.selectionDocument
import com.kostolany.server.content.application.writtenSelection
import com.kostolany.server.reading.application.ReadingProperties
import com.kostolany.server.sharing.infrastructure.FriendLinkProperties
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
/** 표현 규칙과 신규 설정의 경계를 작은 반례로 확인한다. */
class ReadingPolicyTest {
    /** 조합형·이모지·빈 문단의 좌표는 코드 포인트가 아닌 UTF-16이다. */
    @Test
    fun utf16AndEmptyParagraphsAreStable() {
        val result = selectionDocument("cv1:00000000-0000-4000-8000-000000000001:body", listOf("가😀" to true, "" to true, "사진" to false, "끝" to true))
        assertEquals(listOf(0, 6, 8, 12), result.blocks.map { it.start })
        assertEquals(listOf(4, 6, 10, 13), result.blocks.map { it.end })
        assertEquals("가😀\n\n\n\n사진\n\n끝", result.text)
        assertEquals(result, selectionDocument(result.contentVersion, listOf("가😀" to true, "" to true, "사진" to false, "끝" to true)))
    }

    /** 이미지·구분선은 번호 순서를 끊고 후행 빈 줄도 보존한다. */
    @Test
    fun writtenPicturesAndListsMatchReaderBlocks() {
        val document = ObjectMapper().readTree("""{"body":"9. 첫\n4. 둘\n￼\n7. 새\n• 항목\n","blocks":["numbered","numbered","paragraph","numbered","bullet","paragraph"],"images":[{"offset":10}]}""")
        val blocks = writtenSelection(document)
        assertEquals(listOf("1. 첫", "2. 둘", "￼", "1. 새", "• 항목", ""), blocks.map { it.first })
        assertFalse(blocks[2].second)
    }

    /** 키 누락은 명시적 빈 설정이고 잘못된 키는 값을 노출하지 않고 거절된다. */
    @Test
    fun friendKeyConfigurationHasNoFallbackSecret() {
        assertTrue(FriendLinkProperties().decoded().isEmpty())
        for (value in listOf("private-marker", java.util.Base64.getEncoder().encodeToString(ByteArray(31)), java.util.Base64.getEncoder().encodeToString(ByteArray(65)))) {
            val error = assertThrows(IllegalArgumentException::class.java) { FriendLinkProperties(mapOf("test" to value)).decoded() }
            assertEquals("app.friend-links.keys invalid", error.message)
        }
        val key = java.util.Base64.getEncoder().encodeToString(java.security.SecureRandom().generateSeed(32))
        assertEquals(32, FriendLinkProperties(mapOf("current" to key, "previous" to key)).decoded()["previous"]!!.size)
        assertThrows(IllegalArgumentException::class.java) { FriendLinkProperties(mapOf("invalid/key" to key)).decoded() }
    }

    /** 배포 manifest는 명시 식별자만 허용하고 주소나 상위 경로를 받지 않는다. */
    @Test
    fun bundleConfigurationDoesNotBecomeRemoteUrl() {
        assertTrue(ReadingProperties().bundleKeys.isEmpty())
        for (key in listOf("https://example.test/file", "../file", "private key", "")) assertThrows(IllegalArgumentException::class.java) { ReadingProperties(setOf(key)) }
        assertEquals(setOf("medium/cover"), ReadingProperties(setOf("medium/cover")).bundleKeys)
    }

    /** 중첩 구절의 surrogate 경계와 과거 멘션 원문을 현재 이름 없이 검증한다. */
    @Test
    fun writtenNestedRangesAndMentionSnapshots() {
        val mapper = ObjectMapper()
        val source = """{"title":"제목","body":"😀 옛 이름","blocks":["paragraph"],"marks":[{"kind":"bold","start":0,"end":2}],"images":[],"mentions":[{"start":3,"end":7,"target":{"id":"00000000-0000-4000-8000-000000000001","name":"옛 이름","handle":"old"}}]}"""
        PublishedDocumentIntegrity.validate(mapper.readTree(source))
        for (invalid in listOf(source.replace("\"start\":0", "\"start\":1"), source.replace("\"name\":\"옛 이름\"", "\"name\":\"새 이름\""), source.replace("\"kind\":\"bold\"", "\"kind\":\"bold\",\"url\":\"https://example.test\""), source.replace("😀", "\\ud83d"))) {
            assertThrows(IllegalStateException::class.java) { PublishedDocumentIntegrity.validate(mapper.readTree(invalid)) }
        }
    }

    /** 보관 링크의 주소 형식을 검사하되 네트워크 조회나 보정은 실행하지 않는다. */
    @Test
    fun writtenLinksRejectUnsafeSources() {
        val mapper = ObjectMapper()
        for (url in listOf("javascript:alert(1)", "https://user:password@example.test", "https://", "https://example.test/with space")) {
            val source = mapper.readTree("""{"title":"제목","body":"본문","blocks":["paragraph"],"marks":[{"kind":"link","start":0,"end":2,"url":"$url"}],"images":[],"mentions":[]}""")
            assertThrows(IllegalStateException::class.java) { PublishedDocumentIntegrity.validate(source) }
        }
    }
}
