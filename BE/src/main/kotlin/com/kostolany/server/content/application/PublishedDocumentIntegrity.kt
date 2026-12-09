package com.kostolany.server.content.application

import com.fasterxml.jackson.databind.JsonNode
import java.net.URI

/** 발행 원본의 중첩 필드와 UTF-16 경계를 검증하며 손상된 문서를 보정하지 않는다. */
object PublishedDocumentIntegrity {
    /** DB의 최상위 제약과 별도로 실제 조회하는 문서의 표현 계약을 확인한다. */
    fun validate(document: JsonNode) {
        val title = text(document["title"], 10000, utf16 = true)
        val body = text(document["body"], 500000, utf16 = true)
        check(validUnicode(title) && validUnicode(body) && '\r' !in title && '\r' !in body)
        check(document["blocks"].size() in 1..50001 && document["marks"].size() <= 10000 && document["images"].size() <= 200 && document["mentions"].size() <= 2000)
        document["marks"].forEach { mark ->
            val kind = mark.path("kind").asText()
            check(kind in setOf("bold", "italic", "link"))
            keys(mark, if (kind == "link") setOf("kind", "start", "end", "url") else setOf("kind", "start", "end"))
            range(mark, body)
            if (kind == "link") {
                val url = text(mark["url"], 4096, minimum = 1)
                check(url.startsWith("https://") || url.startsWith("http://"))
                check(url.none { it.isWhitespace() || it.code <= 32 || it.code == 127 })
                val uri = runCatching { URI(url) }.getOrNull()
                check(uri?.host?.isNotEmpty() == true && uri.rawUserInfo == null)
            }
        }
        val imageIds = mutableSetOf<String>()
        val offsets = mutableSetOf<Int>()
        document["images"].forEach { image ->
            keys(image, setOf("id", "offset", "assetId", "source", "description", "credit", "width", "height"))
            val id = text(image["id"], 64, minimum = 1)
            check(id.all { it.code in 1..127 } && imageIds.add(id))
            uuid(image["assetId"])
            check(image["source"].asText() in setOf("camera", "library", "unsplash"))
            text(image["description"], 4096)
            text(image["credit"], 512)
            integer(image["width"], 1, 9007199254740991)
            integer(image["height"], 1, 9007199254740991)
            val offset = integer(image["offset"], 0, body.length.toLong()).toInt()
            check(offsets.add(offset) && body.getOrNull(offset) == '\uFFFC' && (offset == 0 || body[offset - 1] == '\n') && body.getOrNull(offset + 1) == '\n')
        }
        check(body.indices.filter { body[it] == '\uFFFC' }.toSet() == offsets)
        document["mentions"].forEach { mention ->
            keys(mention, setOf("start", "end", "target"))
            val (start, end) = range(mention, body)
            val target = mention["target"]
            keys(target, setOf("id", "name", "handle"))
            uuid(target["id"])
            val name = text(target["name"], 256, minimum = 1)
            text(target["handle"], 256, minimum = 1)
            check(body.substring(start, end) == name)
        }
    }

    /** 누락·null·알 수 없는 중첩 필드를 정상 원본으로 취급하지 않는다. */
    private fun keys(node: JsonNode, expected: Set<String>) {
        check(node.isObject && node.fieldNames().asSequence().toSet() == expected && node.none { it.isNull })
    }

    /** 문자열의 원문을 보존하며 정해진 길이 단위로 한도만 확인한다. */
    private fun text(node: JsonNode, maximum: Int, minimum: Int = 0, utf16: Boolean = false): String {
        check(node.isTextual)
        return node.textValue().also { check((if (utf16) it.length else it.codePointCount(0, it.length)) in minimum..maximum && validUnicode(it)) }
    }

    /** 숫자 형식과 범위를 먼저 확인하여 큰 정수의 잘림을 방지한다. */
    private fun integer(node: JsonNode, minimum: Long, maximum: Long): Long {
        check(node.isIntegralNumber && node.canConvertToLong() && node.longValue() in minimum..maximum)
        return node.longValue()
    }

    /** 원문 구절 범위는 surrogate 쌍 중간을 가리킬 수 없다. */
    private fun range(node: JsonNode, body: String): Pair<Int, Int> {
        val start = integer(node["start"], 0, body.length.toLong()).toInt()
        val end = integer(node["end"], start.toLong() + 1, body.length.toLong()).toInt()
        check(boundary(body, start) && boundary(body, end))
        return start to end
    }

    /** 자바 문자열의 경계가 UTF-16 문자 중간인지 확인한다. */
    private fun boundary(text: String, offset: Int): Boolean = offset == 0 || offset == text.length || !(text[offset - 1].isHighSurrogate() && text[offset].isLowSurrogate())

    /** NUL과 단독 surrogate를 거절하며 조합형 한글을 정규화하지 않는다. */
    private fun validUnicode(text: String): Boolean = text.indices.all { index ->
        val char = text[index]
        char != '\u0000' && (!char.isHighSurrogate() || text.getOrNull(index + 1)?.isLowSurrogate() == true) && (!char.isLowSurrogate() || text.getOrNull(index - 1)?.isHighSurrogate() == true)
    }

    /** 문서 참조 식별자는 전송 계약의 UUID v4 형식을 유지한다. */
    private fun uuid(node: JsonNode) {
        check(node.isTextual && node.textValue().matches(Regex("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-4[0-9a-fA-F]{3}-[89aAbB][0-9a-fA-F]{3}-[0-9a-fA-F]{12}")))
    }
}
