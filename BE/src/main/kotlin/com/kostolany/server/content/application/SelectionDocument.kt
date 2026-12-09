package com.kostolany.server.content.application
import com.fasterxml.jackson.databind.JsonNode
/** 비선택 표시와 UTF-16 좌표를 함께 반환하는 불변 선택 블록이다. */
data class SelectionBlock(val text: String, val selectable: Boolean, val start: Int, val end: Int)

/** 화면 표시 식별자와 선택 기준 텍스트를 묶는다. */
data class SelectionDocument(val contentVersion: String, val text: String, val blocks: List<SelectionBlock>)

/** 문단 사이 두 LF를 포함하여 자바 문자열의 UTF-16 길이로 좌표를 만든다. */
fun selectionDocument(version: String, values: List<Pair<String, Boolean>>): SelectionDocument {
    var offset = 0
    val blocks = values.map { (text, selectable) -> SelectionBlock(text, selectable, offset, offset + text.length).also { offset = it.end + 2 } }
    return SelectionDocument(version, values.joinToString("\n\n") { it.first }, blocks)
}

/** 현재 FE의 줄 목록과 사진·번호 표현을 원문을 정규화하지 않고 재현한다. */
fun writtenSelection(document: JsonNode): List<Pair<String, Boolean>> {
    val body = document["body"].textValue()
    val lines = body.split('\n')
    val kinds = document["blocks"]
    check(lines.size == kinds.size()) { "document lines integrity" }
    val images = document["images"].map { it["offset"].intValue() }.toSet()
    var start = 0
    var number = 0
    return lines.mapIndexed { index, line ->
        val kind = if (start in images) "image" else kinds[index].textValue()
        start += line.length + 1
        number = if (kind == "numbered") number + 1 else 0
        when (kind) {
            "image" -> "\uFFFC" to false
            "divider" -> "· · ·" to false
            "bullet" -> ("• " + line.removePrefix("• ")) to true
            "numbered" -> ("$number. " + line.replaceFirst(Regex("^[0-9]+\\. "), "")) to true
            else -> line to true
        }
    }
}
