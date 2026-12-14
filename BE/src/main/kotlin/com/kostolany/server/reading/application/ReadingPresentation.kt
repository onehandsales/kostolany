package com.kostolany.server.reading.application
import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.node.JsonNodeFactory
import com.kostolany.server.assets.application.ReadingAsset
import com.kostolany.server.assets.application.ReadingAssets
import com.kostolany.server.content.application.PublishedCardSource
import com.kostolany.server.content.application.PublishedContent
import com.kostolany.server.content.application.PublishedDocumentIntegrity
import com.kostolany.server.content.application.PublishedImageReference
import com.kostolany.server.content.application.SelectionDocument
import com.kostolany.server.content.application.selectionDocument
import com.kostolany.server.content.application.writtenSelection
import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.stereotype.Component
import java.util.UUID
/** 배포 자료로 확인한 bundle 식별자만 허용하며 파일 경로나 주소를 만들지 않는다. */
@ConfigurationProperties("app.reading", ignoreUnknownFields = false)
class ReadingProperties(val bundleKeys: Set<String> = emptySet()) {
    /** manifest에 사용하는 식별자는 명시한 ASCII 키로 제한한다. */
    init {
        require(bundleKeys.all { it.matches(Regex("[A-Za-z0-9_./-]{1,256}")) && !it.contains("..") }) { "app.reading.bundle-keys invalid" }
    }
}

/** 본문 union과 선택 표현을 원본 그대로 투영하고 무결성 오류는 성공으로 보정하지 않는다. */
@Component
class ReadingPresentation(private val assets: ReadingAssets, private val settings: ReadingProperties) {
    private val nodes = JsonNodeFactory.instance

    /** 현재 허용 manifest에 없는 자산을 임의 URL로 해석하지 않는다. */
    fun bundle(key: String?) {
        if (key != null) check(key in settings.bundleKeys) { "bundle manifest integrity" }
    }

    /** 미제공 nullable 문자열과 명시된 문자열을 구분한다. */
    fun optional(node: JsonNode, key: String): String? = node.get(key)?.also { check(it.isTextual && it.textValue().codePointCount(0, it.textValue().length) <= 4096) { "presentation type integrity" } }?.textValue()

    /** 본문과 표지의 사진을 실제 참조 및 준비 상태와 일괄 대조한다. */
    fun validateImages(stories: List<PublishedContent>, references: Map<UUID, List<PublishedImageReference>>) {
        val expected = stories.associateWith { s ->
            val images = when (s.kind) {
                "written" -> s.payload["images"].map { Triple(UUID.fromString(it["assetId"].textValue()), imageOffset(it), it) }
                "reference" -> s.payload["blocks"].mapIndexedNotNull { index, it -> if (it.path("kind").asText() == "image" && !it.path("assetId").isNull) Triple(UUID.fromString(it["assetId"].textValue()), index, it) else null }
                else -> emptyList()
            }.toMutableList()
            val hero = s.presentation.get("hero")
            if (hero?.path("kind")?.asText() == "asset") images.add(Triple(UUID.fromString(hero["assetId"].textValue()), -1, hero))
            images
        }
        val stored = assets.read(expected.values.flatten().map { it.first }.toSet())
        expected.forEach { (story, images) ->
            images.forEach { (id, offset, node) ->
                val occurrence = if (offset == -1) {
                    "hero"
                } else if (story.kind == "written") {
                    "image:${node["id"].textValue()}"
                } else {
                    "block:$offset"
                }
                validateImage(story.authorId, story.kind == "written" && offset >= 0, id, node, occurrence, maxOf(0, offset), offset >= 0, stored, references[story.revisionId].orEmpty())
            }
        }
    }

    /** 카드에 쓰는 표지만 확인하며 보이지 않는 본문 사진을 전부 읽지 않는다. */
    fun validateCardImages(stories: List<PublishedCardSource>, references: Map<UUID, List<PublishedImageReference>>) {
        val images = stories.mapNotNull { story ->
            val node = if (story.kind == "written") story.firstImage else story.presentation.get("hero")?.takeIf { it.path("kind").asText() == "asset" }
            node?.let { Triple(story, UUID.fromString(it["assetId"].textValue()), it) }
        }
        val stored = assets.read(images.map { it.second }.toSet())
        images.forEach { (story, id, node) ->
            val written = story.kind == "written"
            validateImage(story.authorId, written, id, node, if (written) "image:${node["id"].textValue()}" else "hero", if (written) imageOffset(node) else 0, written, stored, references[story.revisionId].orEmpty())
        }
    }

    /** 사진 좌표는 정수 형식과 본문 한도를 확인한 뒤 변환하여 잘림을 차단한다. */
    private fun imageOffset(image: JsonNode): Int {
        val value = image["offset"]
        check(value.isIntegralNumber && value.canConvertToInt() && value.intValue() in 0..500000) { "image offset integrity" }
        return value.intValue()
    }

    /** 표지와 본문이 같은 준비 사진과 정확한 문서 참조를 소비하는지 확인한다. */
    private fun validateImage(author: UUID, written: Boolean, id: UUID, node: JsonNode, occurrence: String, start: Int, dimensions: Boolean, stored: Map<UUID, ReadingAsset>, references: List<PublishedImageReference>) {
        val asset = checkNotNull(stored[id]) { "asset reference integrity" }
        check(asset.state == "ready" && asset.purpose == "editor" && asset.uploaderId == author) { "asset access integrity" }
        check(references.any { it.assetId == id && it.occurrence == occurrence && it.start == start }) { "document reference integrity" }
        if (written) check(node["source"].textValue() == asset.origin && node["credit"].textValue() == asset.credit) { "asset metadata integrity" }
        if (dimensions) {
            for (key in listOf("width", "height")) {
                val value = node[key]
                check(value.isIntegralNumber && value.canConvertToLong() && value.longValue() in 1..9007199254740991) { "image dimension integrity" }
            }
            check(node["width"].longValue() == asset.width?.toLong() && node["height"].longValue() == asset.height?.toLong()) { "asset metadata integrity" }
        }
    }

    /** 세 본문 종류를 정확한 discriminator와 필드로 반환한다. */
    fun body(story: PublishedContent): JsonNode {
        val p = story.payload
        val out = nodes.objectNode().put("kind", story.kind)
        when (story.kind) {
            "written" -> {
                check(p.path("schemaVersion").asInt() == 3 && p.path("title").asText() == story.title)
                PublishedDocumentIntegrity.validate(p)
                out.set<JsonNode>("document", p)
            }
            "reference" -> {
                check(p.isObject && p.fieldNames().asSequence().toSet() == setOf("blocks") && p["blocks"].isArray)
                p["blocks"].forEach { block ->
                    when (block.path("kind").asText()) {
                        "text" -> {
                            check(block["text"].isTextual && block["text"].textValue().length <= 50000 && block["bold"].isBoolean && (block["highlight"].isNull || block["highlight"].isTextual && block["text"].textValue().contains(block["highlight"].textValue())))
                            check(block.fieldNames().asSequence().toSet() == setOf("kind", "text", "bold", "highlight"))
                        }
                        "divider", "missing" -> check(block.size() == 1)
                        "image" -> {
                            check(block.fieldNames().asSequence().toSet() == setOf("kind", "assetId", "bundleKey", "description", "caption", "width", "height"))
                            check(optional(block, "description") != null && optional(block, "caption") != null)
                            check(block["width"].isIntegralNumber && block["width"].canConvertToLong() && block["width"].longValue() in 1..9007199254740991 && block["height"].isIntegralNumber && block["height"].canConvertToLong() && block["height"].longValue() in 1..9007199254740991)
                            check(block["assetId"].isNull != block["bundleKey"].isNull)
                            if (!block["bundleKey"].isNull) {
                                check(block["bundleKey"].isTextual)
                                bundle(block["bundleKey"].textValue())
                            }
                        }
                        else -> error("reference block integrity")
                    }
                }
                out.set<JsonNode>("blocks", p["blocks"])
            }
            "leveled" -> {
                check(p.fieldNames().asSequence().toSet() == setOf("facts", "interpretation"))
                for (key in listOf("facts", "interpretation")) {
                    check(p[key].isArray && p[key].all { it.isTextual })
                    out.set<JsonNode>(key, p[key])
                }
            }
            else -> error("story kind integrity")
        }
        return out
    }

    /** 표지는 저장 caption과 첫 작성 사진의 파생 규칙을 따른다. */
    fun hero(story: PublishedContent): JsonNode? = hero(story.kind, story.presentation, if (story.kind == "written") story.payload["images"].firstOrNull() else null)

    /** 카드 표지는 본문 전문 대신 전용 조회가 추출한 첫 사진으로 파생한다. */
    fun hero(story: PublishedCardSource): JsonNode? = hero(story.kind, story.presentation, story.firstImage)

    /** 표지의 종류별 필드와 표시 문자열을 보정 없이 확인한다. */
    private fun hero(kind: String, presentation: JsonNode, firstImage: JsonNode?): JsonNode? {
        val caption = optional(presentation, "caption") ?: ""
        if (kind == "written") {
            check(!presentation.has("hero")) { "written hero integrity" }
            val image = firstImage ?: return null
            return nodes.objectNode().put("kind", "asset").put("assetId", image["assetId"].textValue()).put("description", optional(image, "description") ?: error("image description integrity")).put("caption", caption)
        }
        val source = presentation.get("hero") ?: return null
        val type = source["kind"].textValue()
        check(source.size() == 3 && source["description"].isTextual)
        val out = nodes.objectNode().put("kind", type).put("description", optional(source, "description")).put("caption", caption)
        when (type) {
            "asset" -> out.put("assetId", UUID.fromString(source["assetId"].textValue()).toString())
            "bundle" -> {
                check(source["bundleKey"].isTextual)
                bundle(source["bundleKey"].textValue())
                out.put("bundleKey", source["bundleKey"].textValue())
            }
            "illustration" -> {
                check(source["variant"].asText() in setOf("city", "coins"))
                out.put("variant", source["variant"].textValue())
            }
            else -> error("hero integrity")
        }
        return out
    }

    /** 보관 표시의 nullable 필드를 빠짐없이 반환하고 실제 집계로 변환하지 않는다. */
    fun reference(story: PublishedContent): JsonNode? = reference(story.presentation)

    /** 같은 참조 표시 필드를 본문 없는 후보에서도 검사한다. */
    fun reference(presentation: JsonNode): JsonNode? {
        val source = presentation.get("referenceDisplay") ?: return null
        check(source.isObject && source.fieldNames().asSequence().all { it in setOf("authorFollowers", "authorFollowing", "authorBio", "avatarBundleKey") })
        return nodes.objectNode().also { out ->
            listOf("authorFollowers", "authorFollowing", "authorBio", "avatarBundleKey").forEach { key ->
                val value = source.get(key)
                check(value == null || value.isNull || value.isTextual && value.textValue().codePointCount(0, value.textValue().length) <= if (key == "authorBio") 4096 else 256)
                if (key == "avatarBundleKey" && value?.isTextual == true) bundle(value.textValue())
                out.set<JsonNode>(key, value ?: nodes.nullNode())
            }
        }
    }

    /** 보관 범위와 미수록 본문을 구분하여 없는 뒷문단을 만들지 않는다. */
    fun coverage(story: PublishedContent): String = (optional(story.presentation, "bodyCoverage") ?: if (story.kind == "reference") error("reference coverage integrity") else "complete").also {
        check(if (story.kind == "reference") it in setOf("captured", "summaryOnly") else it == "complete")
        if (it == "summaryOnly") check(story.payload["blocks"].isEmpty)
    }

    /** 원문과 비선택 안내의 순서를 유지한 UTF-16 선택 표현이다. */
    fun selection(story: PublishedContent): SelectionDocument? {
        if (!story.personalPassage) return null
        val values = when (story.kind) {
            "written" -> writtenSelection(story.payload)
            "leveled" -> story.payload["facts"].map { it.textValue() to true }
            else -> if (coverage(story) == "summaryOnly") {
                listOf((optional(story.presentation, "subtitle")?.takeIf { it.isNotEmpty() } ?: story.title) to true)
            } else {
                story.payload["blocks"].map { block ->
                    when (block["kind"].asText()) {
                        "text" -> block["text"].textValue() to true
                        "image" -> block["caption"].textValue() to false
                        "divider" -> "· · ·" to false
                        "missing" -> "[Uncaptured paragraphs omitted]" to false
                        else -> error("selection integrity")
                    }
                }
            }
        }
        return selectionDocument(story.contentVersion(), values)
    }
}
