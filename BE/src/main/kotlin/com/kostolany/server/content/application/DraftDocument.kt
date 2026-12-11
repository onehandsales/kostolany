package com.kostolany.server.content.application

import com.fasterxml.jackson.databind.JsonNode
import com.kostolany.server.shared.api.ApiFailure
import com.kostolany.server.shared.api.FieldError
import org.springframework.http.HttpStatus
import java.util.UUID

/** 최신 저장 문서의 사진이나 멘션에 직접 대응하는 참조다. */
data class DraftReference(
    val key: String,
    val asset: UUID?,
    val writer: UUID?,
    val start: Int,
    val end: Int?,
)

/** 자산 원본과 대조하는 문서의 사진 표시값이다. */
internal data class DraftImage(val reference: DraftReference, val source: String, val width: Long, val height: Long, val credit: String)

/** 작성 당시의 공개 이름과 handle을 위치 변경과 독립적으로 판별한다. */
internal data class DraftMention(val writer: UUID, val name: String, val handle: String)

/** 문서 검증 결과를 참조 생성과 현재 권한 검사에 함께 사용한다. */
internal class DraftDocument(val node: JsonNode) {
    val version = node["version"].longValue()
    val title: String = node["title"].textValue()
    val body: String = node["body"].textValue()
    val images = node["images"].map { image ->
        val reference = DraftReference("image:${image["id"].asText()}", UUID.fromString(image["assetId"].asText()), null, image["offset"].intValue(), null)
        DraftImage(reference, image["source"].asText(), image["width"].longValue(), image["height"].longValue(), image["credit"].asText())
    }
    val imageIds = images.map { checkNotNull(it.reference.asset) }.toSet()
    val mentions = node["mentions"].map { mention ->
        val target = mention["target"]
        DraftMention(UUID.fromString(target["id"].asText()), target["name"].asText(), target["handle"].asText())
    }
    val references = images.map { it.reference } + node["mentions"].mapIndexed { index, mention ->
        DraftReference("mention:$index", null, mentions[index].writer, mention["start"].intValue(), mention["end"].intValue())
    }

    /** 빈 초안 판정에만 편집기의 공백 기준을 사용한다. */
    fun empty(): Boolean = images.isEmpty() && title.all(::editorWhitespace) && body.all(::editorWhitespace)
}

/** 브라우저의 공백과 줄 구분 문자를 빈 문서 판정에 사용한다. */
internal fun editorWhitespace(value: Char): Boolean = value in '\u0009'..'\u000D' || value in '\u2000'..'\u200A' ||
    value in " \u00A0\u1680\u2028\u2029\u202F\u205F\u3000\uFEFF"

/** 편집과 발행의 동일한 문서 검사에서 안전한 필드 경로만 HTTP로 전달한다. */
internal fun parseDraftDocument(node: JsonNode): DraftDocument {
    try {
        PublishedDocumentIntegrity.validateDraft(node)
    } catch (failure: InvalidEditorDocument) {
        draftValidation("/document${failure.field}", failure.reason)
    }
    return DraftDocument(node)
}

/** 값이나 미등록 필드명을 포함하지 않은 입력 오류를 생성한다. */
internal fun draftValidation(field: String, reason: String, code: String = "VALIDATION_FAILED"): Nothing = throw ApiFailure(HttpStatus.BAD_REQUEST, code, "초안 입력을 확인해 주세요.", fields = listOf(FieldError(field, reason, "허용 조건을 확인해 주세요.")))

/** 검증된 문서의 객체 키만 정렬하고 배열·문자열·안전 정수의 의미를 보존한다. */
internal fun canonicalDraft(node: JsonNode): Any = when {
    node.isObject -> node.properties().asSequence().associate { it.key to canonicalDraft(it.value) }.toSortedMap()
    node.isArray -> node.map(::canonicalDraft)
    node.isIntegralNumber -> node.longValue()
    else -> checkNotNull(node.textValue())
}

/** 토픽 배열 순서와 Publication 미선택 상태를 명령 지문에 그대로 결속한다. */
internal fun DraftPublishing.canonicalOptions(): Map<String, Any?> = sortedMapOf(
    "topicIds" to topicIds.map(UUID::toString),
    "publicationId" to publicationId?.toString(),
    "unlisted" to unlisted,
)
