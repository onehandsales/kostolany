package com.kostolany.server.content.application

import com.fasterxml.jackson.databind.JsonNode
import java.net.URI

/** 문서 원문을 포함하지 않고 검증에 사용한 경로와 실패 이유만 전달한다. */
internal class InvalidEditorDocument(val field: String, val reason: String) : IllegalStateException("Invalid editor document")

/** 저장 문서와 발행 원본에 공통인 중첩 필드와 UTF-16 경계를 검증한다. */
object PublishedDocumentIntegrity {
    private const val SAFE_MAX = 9007199254740991L
    private val uuid = Regex("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-4[0-9a-fA-F]{3}-[89aAbB][0-9a-fA-F]{3}-[0-9a-fA-F]{12}")
    private val blockKinds = setOf("paragraph", "heading", "subheading", "quote", "pullquote", "bullet", "numbered", "divider", "code")

    /** 전체 초안 요청의 최상위 형식과 버전을 확인한 뒤 공용 표현을 검사한다. */
    internal fun validateDraft(document: JsonNode) {
        keys(document, "", setOf("schemaVersion", "version", "title", "body", "blocks", "marks", "images", "mentions"))
        integer(document.path("schemaVersion"), "/schemaVersion", 3, 3)
        integer(document.path("version"), "/version", 0, SAFE_MAX)
        validate(document)
    }

    /** 발행 원본의 문서 구조와 표현 좌표를 기존 읽기 계약대로 검사한다. */
    fun validate(document: JsonNode) {
        val title = text(document.path("title"), "/title", 10000, utf16 = true)
        val body = text(document.path("body"), "/body", 500000, utf16 = true)
        verify('\r' !in title, "/title", "LINE_ENDING")
        verify('\r' !in body, "/body", "LINE_ENDING")
        val blocks = array(document, "blocks", 50001)
        verify(blocks.size() == body.count { it == '\n' } + 1, "/blocks", "LINE_COUNT")
        blocks.forEachIndexed { index, kind -> verify(kind.isTextual && kind.textValue() in blockKinds, "/blocks/$index") }
        array(document, "marks", 10000).forEachIndexed { index, mark -> mark(mark, "/marks/$index", body) }
        images(array(document, "images", 200), body)
        array(document, "mentions", 2000).forEachIndexed { index, mention -> mention(mention, "/mentions/$index", body) }
    }

    /** 서식 종류별 필드와 안전한 저장 URL 및 문자 범위를 검사한다. */
    private fun mark(mark: JsonNode, path: String, body: String) {
        val kind = mark.path("kind").textValue()
        verify(kind in setOf("bold", "italic", "link"), "$path/kind")
        keys(mark, path, if (kind == "link") setOf("kind", "start", "end", "url") else setOf("kind", "start", "end"))
        range(mark, path, body)
        if (kind == "link") {
            val url = text(mark.path("url"), "$path/url", 4096, minimum = 1)
            val uri = runCatching { URI(url) }.getOrNull()
            verify(
                uri?.host?.isNotEmpty() == true && uri.rawUserInfo == null && uri.scheme?.lowercase() in setOf("https", "http") &&
                    url.none { it.isWhitespace() || Character.isSpaceChar(it) || Character.isISOControl(it) || it == '\uFEFF' },
                "$path/url",
                "UNSAFE_LINK",
            )
        }
    }

    /** 사진의 식별자와 독립 placeholder 줄이 문서 내에서 일대일인지 검사한다. */
    private fun images(images: JsonNode, body: String) {
        val ids = mutableSetOf<String>()
        val offsets = mutableSetOf<Int>()
        images.forEachIndexed { index, image ->
            val path = "/images/$index"
            keys(image, path, setOf("id", "offset", "assetId", "source", "description", "credit", "width", "height"))
            val id = text(image.path("id"), "$path/id", 64, minimum = 1)
            verify(id.all { it.code in 1..127 } && ids.add(id), "$path/id")
            verifyUuid(image.path("assetId"), "$path/assetId")
            verify(image.path("source").textValue() in setOf("camera", "library", "unsplash"), "$path/source")
            text(image.path("description"), "$path/description", 4096)
            text(image.path("credit"), "$path/credit", 512)
            integer(image.path("width"), "$path/width", 1, SAFE_MAX)
            integer(image.path("height"), "$path/height", 1, SAFE_MAX)
            val offset = integer(image.path("offset"), "$path/offset", 0, body.length.toLong()).toInt()
            verify(
                offsets.add(offset) && body.getOrNull(offset) == '\uFFFC' &&
                    (offset == 0 || body[offset - 1] == '\n') && body.getOrNull(offset + 1) == '\n',
                "$path/offset",
                "IMAGE_PLACEHOLDER",
            )
        }
        verify(body.count { it == '\uFFFC' } == offsets.size, "/images", "IMAGE_PLACEHOLDER")
    }

    /** 멘션의 당시 표시값이 실제 본문 범위와 일치하는지 검사한다. */
    private fun mention(mention: JsonNode, path: String, body: String) {
        keys(mention, path, setOf("start", "end", "target"))
        val (start, end) = range(mention, path, body)
        val target = mention.path("target")
        keys(target, "$path/target", setOf("id", "name", "handle"))
        verifyUuid(target.path("id"), "$path/target/id")
        val name = text(target.path("name"), "$path/target/name", 256, minimum = 1)
        text(target.path("handle"), "$path/target/handle", 256, minimum = 1)
        verify(body.substring(start, end) == name, "$path/target/name", "TEXT_MISMATCH")
    }

    /** 배열의 타입과 최대 항목 수를 확인한다. */
    private fun array(node: JsonNode, field: String, limit: Int): JsonNode {
        val value = node.path(field)
        verify(value.isArray && value.size() <= limit, "/$field")
        return value
    }

    /** 누락과 null은 선언 필드에서 검사하고 미등록 이름은 응답에 싣지 않는다. */
    private fun keys(node: JsonNode, path: String, expected: Set<String>) {
        verify(node.isObject, path)
        expected.forEach { field -> verify(node.hasNonNull(field), "$path/$field", "REQUIRED") }
        verify(node.size() == expected.size, path, "UNKNOWN_FIELD")
    }

    /** 저장 문자열을 바꾸지 않고 지정한 길이 단위와 Unicode 유효성을 확인한다. */
    private fun text(node: JsonNode, path: String, maximum: Int, minimum: Int = 0, utf16: Boolean = false): String {
        verify(node.isTextual, path)
        val value = node.textValue()
        val length = if (utf16) value.length else value.codePointCount(0, value.length)
        verify(length in minimum..maximum, path, "LENGTH")
        verify(
            value.indices.all { index ->
                val char = value[index]
                char != '\u0000' && (!char.isHighSurrogate() || value.getOrNull(index + 1)?.isLowSurrogate() == true) &&
                    (!char.isLowSurrogate() || value.getOrNull(index - 1)?.isHighSurrogate() == true)
            },
            path,
            "INVALID_UNICODE",
        )
        return value
    }

    /** 정수 범위를 먼저 확인하여 큰 숫자가 잘려서 허용되는 일을 막는다. */
    private fun integer(node: JsonNode, path: String, minimum: Long, maximum: Long): Long {
        verify(node.isIntegralNumber && node.canConvertToLong() && node.longValue() in minimum..maximum, path)
        return node.longValue()
    }

    /** 선택 범위가 본문 안에 있으며 surrogate 쌍을 쪼개지 않는지 검사한다. */
    private fun range(node: JsonNode, path: String, body: String): Pair<Int, Int> {
        val start = integer(node.path("start"), "$path/start", 0, body.length.toLong()).toInt()
        val end = integer(node.path("end"), "$path/end", start.toLong() + 1, body.length.toLong()).toInt()
        verify(boundary(body, start), "$path/start", "UTF16_BOUNDARY")
        verify(boundary(body, end), "$path/end", "UTF16_BOUNDARY")
        return start to end
    }

    /** UTF-16 좌표를 문자 쌍의 내부와 구분한다. */
    private fun boundary(text: String, offset: Int): Boolean = offset == 0 || offset == text.length || !(text[offset - 1].isHighSurrogate() && text[offset].isLowSurrogate())

    /** 문서 참조의 UUID v4를 공통 전송 형식으로 검증한다. */
    private fun verifyUuid(node: JsonNode, path: String) {
        verify(node.isTextual && uuid.matches(node.textValue()), path, "INVALID_UUID")
    }

    /** 실패 원문을 보존하지 않고 계약 위치만 예외로 전달한다. */
    private fun verify(ok: Boolean, path: String, reason: String = "INVALID_VALUE") {
        if (!ok) throw InvalidEditorDocument(path, reason)
    }
}
