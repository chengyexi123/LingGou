package com.linggou.app.feature.project

import com.linggou.app.core.local.DesignSkillCatalog
import com.linggou.app.core.network.DynamicDraft
import com.linggou.app.core.network.LayoutTemplateDto
import com.linggou.app.core.network.PageSkillDto
import com.linggou.app.core.network.ProjectDetailDto
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Document
import org.w3c.dom.Element
import org.w3c.dom.Node
import org.xml.sax.InputSource
import java.io.File
import java.io.StringReader
import javax.xml.parsers.DocumentBuilderFactory

class WebGalleryExampleTest {

    @Test
    fun webGalleryExampleRendersAndMatchesRealSample() {
        val tokensRaw = readResource("tokens.json")
        val draftRaw = readResource("draft.json")
        val tokens = Json.parseToJsonElement(tokensRaw).jsonObject
        val draftJson = Json.parseToJsonElement(draftRaw).jsonObject
        val draft = Json { ignoreUnknownKeys = true }
            .decodeFromString(DynamicDraft.serializer(), draftRaw)

        assertEquals("真实 Web 样本应保留两页动态稿", 2, draft.pages.size)

        val project = restoreProject(tokens)
        val blueprint = restoreBlueprint(tokens, project, draft)
        val adaptedBlueprint = adaptDynamicBlueprintPages(blueprint, draft)

        val outputDir = File("build/reports/gallery-example").apply { mkdirs() }
        val outputNames = listOf("preview.svg", "page-02.svg")
        val renderedSvgs = draft.pages.mapIndexed { index, page ->
            val svg = renderDynamicSvg(project, adaptedBlueprint, page)
            assertTrue("第 ${index + 1} 页未生成 SVG", svg.trimStart().startsWith("<svg"))
            val target = File(outputDir, outputNames[index])
            target.writeText(svg, Charsets.UTF_8)
            assertTrue("未写出 ${target.path}", target.isFile && target.length() > 0L)
            svg
        }

        verifyFirstPage(parseSvg(renderedSvgs.first()), tokens, draftJson)
    }

    private fun verifyFirstPage(document: Document, tokens: JsonObject, draftJson: JsonObject) {
        val pages = draftPages(draftJson)
        val pageTitles = pages.map { it.text("title") }
        val projectName = tokens.text("projectName")
        assertTrue("原稿应包含两页标题", pageTitles.size == 2 && pageTitles.all { it.isNotBlank() })
        assertTrue("原稿缺少项目名", projectName.isNotBlank())

        val allTexts = visibleTexts(document.documentElement)
        assertTrue("首屏缺少项目名：$projectName", allTexts.any { it.contains(projectName) })
        assertSidebar(document, pageTitles)

        val galleryItems = pageBlockItems(pages.first(), "gallery")
        assertTrue("原稿缺少作品墙条目", galleryItems.isNotEmpty())
        galleryItems.forEach { item ->
            val parts = item.split(Regex("[·•]"), limit = 2).map { it.trim() }
            assertEquals("作品条目应包含作品名与作者：$item", 2, parts.size)
            parts.forEach { part ->
                assertTrue("首屏缺少独立可见文本：$part", allTexts.any { it == part })
            }
        }

        val filterItems = pageBlockItems(pages.first(), "filters")
        assertTrue("原稿缺少筛选词", filterItems.isNotEmpty())
        filterItems.forEach { word ->
            assertTrue("首屏缺少筛选词：$word", allTexts.any { it == word })
        }

        assertPaletteApplied(document, tokens)
        assertNoExternalResourcesOrScript(document)
    }

    private fun assertSidebar(document: Document, pageTitles: List<String>) {
        val markers = allElements(document).filter { element ->
            listOf("id", "class", "aria-label", "data-role", "data-section", "data-component")
                .any { attr -> element.getAttribute(attr).contains("sidebar", ignoreCase = true) }
        }
        val markerTexts = markers.flatMap { visibleTexts(it) }
        val sidebarTexts = if (markerTexts.isNotEmpty()) markerTexts else visibleTexts(document.documentElement)
        pageTitles.forEach { title ->
            assertTrue("侧栏未显示页签标题：$title", sidebarTexts.any { it.contains(title) })
        }
    }

    private fun assertPaletteApplied(document: Document, tokens: JsonObject) {
        val originalPalette = tokens.stringList("originalPalette")
        val accent = tokens["colors"]?.jsonObject?.text("accent").orEmpty()
        val candidates = listOfNotNull(originalPalette.firstOrNull(), accent)
            .filter { it.isNotBlank() }
        assertTrue("缺少原始色板首色与强调色令牌", candidates.isNotEmpty())

        val paintAttributes = listOf("fill", "stroke", "stop-color", "color", "style", "flood-color")
        val applied = allElements(document).any { element ->
            paintAttributes.any { attr ->
                val value = element.getAttribute(attr).lowercase()
                value.isNotEmpty() && candidates.any { color -> value.contains(color.lowercase()) }
            }
        }
        assertTrue("原始色板首色或强调色未实际应用：$candidates", applied)
    }

    private fun assertNoExternalResourcesOrScript(document: Document) {
        assertTrue("SVG 不应包含 script 元素", elementsByLocalName(document, "script").isEmpty())
        allElements(document).forEach { element ->
            val tag = localNameOf(element)
            val hrefs = listOf(
                element.getAttribute("href"),
                element.getAttribute("xlink:href"),
                element.getAttributeNS("http://www.w3.org/1999/xlink", "href").orEmpty(),
            ).filter { it.isNotBlank() }
            hrefs.forEach { href ->
                val lower = href.lowercase()
                val isExternal = lower.startsWith("http://") ||
                    lower.startsWith("https://") ||
                    lower.startsWith("file:") ||
                    lower.startsWith("//")
                assertTrue("SVG 含外部引用：$href", !isExternal)
                if (tag == "image") {
                    val allowed = lower.startsWith("data:") || lower.startsWith("#")
                    assertTrue("SVG 图片仅允许内联或文档内引用：$href", allowed)
                }
            }
        }
    }

    private fun parseSvg(svg: String): Document {
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
            runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
            runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
            runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
            setExpandEntityReferences(false)
        }
        return factory.newDocumentBuilder().parse(InputSource(StringReader(svg)))
    }

    private fun visibleTexts(scope: Node): List<String> =
        elementsByLocalName(scope, "text")
            .filterNot(::isHidden)
            .map { normalizeText(it.textContent) }
            .filter { it.isNotEmpty() }

    private fun isHidden(node: Node): Boolean {
        var current: Node? = node
        while (current != null) {
            if (current is Element) {
                val tag = localNameOf(current)
                if (tag in setOf("defs", "clippath", "mask", "symbol", "marker", "pattern")) return true
                if (current.getAttribute("display").equals("none", ignoreCase = true)) return true
                if (current.getAttribute("visibility").equals("hidden", ignoreCase = true)) return true
                if (current.getAttribute("opacity").toDoubleOrNull() == 0.0) return true
                val compactStyle = current.getAttribute("style").lowercase().replace(Regex("\\s+"), "")
                if (compactStyle.contains("display:none") || compactStyle.contains("visibility:hidden")) return true
            }
            current = current.parentNode
        }
        return false
    }

    private fun allElements(node: Node): List<Element> {
        val list = when (node) {
            is Document -> node.getElementsByTagName("*")
            is Element -> node.getElementsByTagName("*")
            else -> return emptyList()
        }
        return List(list.length) { list.item(it) as? Element }.filterNotNull()
    }

    private fun elementsByLocalName(node: Node, name: String): List<Element> =
        allElements(node).filter { localNameOf(it).equals(name, ignoreCase = true) }

    private fun localNameOf(element: Element): String =
        (element.localName ?: element.tagName.substringAfter(':')).lowercase()

    private fun normalizeText(text: String): String =
        text.replace(Regex("\\s+"), " ").trim()

    private fun readResource(fileName: String): String {
        val stream = javaClass.classLoader?.getResourceAsStream("gallery-example/$fileName")
            ?: error("classpath 缺少资源：gallery-example/$fileName")
        return stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
    }

    private fun draftPages(draftJson: JsonObject): List<JsonObject> =
        (draftJson["pages"] as? JsonArray)?.mapNotNull { it as? JsonObject }.orEmpty()

    private fun pageBlockItems(page: JsonObject, blockType: String): List<String> {
        val blocks = (page["blocks"] as? JsonArray)?.mapNotNull { it as? JsonObject }.orEmpty()
        return blocks.firstOrNull { it.text("type") == blockType }?.stringList("items").orEmpty()
    }

    private fun restoreProject(tokens: JsonObject): ProjectDetailDto {
        val platform = tokens.text("platform").ifBlank { "WEB" }
        val layoutTokens = tokens["layout"]?.jsonObject
        val templateTokens = tokens["layoutTemplate"]?.jsonObject
        val templateName = templateTokens?.text("name").orEmpty()
            .ifBlank { layoutTokens?.text("layoutTemplateName").orEmpty() }
        val templateCode = templateTokens?.text("structureCode").orEmpty()
            .ifBlank { layoutTokens?.text("layoutTemplateStructureCode").orEmpty() }
        val template = if (templateName.isNotBlank() || templateCode.isNotBlank()) {
            LayoutTemplateDto(
                id = 0,
                name = templateName.ifBlank { templateCode },
                platform = platform,
                structureCode = templateCode,
                summary = layoutTokens?.text("composition").orEmpty(),
                bestFor = layoutTokens?.text("navigationStyle").orEmpty(),
            )
        } else {
            null
        }

        val originalPalette = tokens.stringList("originalPalette")
        val palette = originalPalette.ifEmpty { tokens.stringList("palette") }
        val paletteName = tokens.text("paletteName").takeIf { it.isNotBlank() }

        return ProjectDetailDto(
            id = 0,
            name = tokens.text("projectName").ifBlank { "未命名项目" },
            description = layoutTokens?.text("composition").orEmpty()
                .ifBlank { tokens.text("resolvedTheme") },
            platform = platform,
            durationTag = "COURSE_2W",
            collabMode = "SOLO_AGENTS",
            paletteName = paletteName,
            palette = palette,
            layoutTemplate = template,
            pageSkill = restoreSkill(tokens),
        )
    }

    private fun restoreSkill(tokens: JsonObject): PageSkillDto? {
        val skillTokens = tokens["skill"]?.jsonObject ?: return null
        val slug = skillTokens.text("slug").ifBlank { skillTokens.text("kind") }
        val name = skillTokens.text("name")
        return when (slug) {
            "material-design-3" -> DesignSkillCatalog.materialDesign3Skill()
            "stringers-ios" -> DesignSkillCatalog.stringersIosSkill()
            else -> PageSkillDto(
                id = 0,
                slug = slug,
                name = name.ifBlank { slug },
                platform = tokens.text("platform"),
                summary = skillTokens.text("governance"),
            )
        }
    }

    private fun restoreBlueprint(
        tokens: JsonObject,
        project: ProjectDetailDto,
        draft: DynamicDraft,
    ): VisualDesignBlueprint {
        val presetId = tokens.text("presetId").ifBlank { tokens.text("styleId") }
        val style = findVisualStyle(presetId) ?: VisualDesignPresets.EditorialPaper
        val featureTitles = LinkedHashMap<String, String>()
        draft.pages.forEach { page ->
            page.blocks.forEach { block ->
                block.featureIds.forEach { featureId ->
                    featureTitles.putIfAbsent(featureId, featureId)
                }
            }
        }
        val layoutTokens = tokens["layout"]?.jsonObject
        return buildVisualDesignBlueprint(
            projectName = project.name,
            platform = project.platform,
            description = project.description,
            keywords = layoutTokens?.text("composition").orEmpty(),
            style = style,
            features = featureTitles.map { (id, title) -> VisualFeatureRef(id, title) },
            pageSkill = project.pageSkill,
        )
    }

    private fun JsonObject.text(key: String): String =
        (this[key] as? JsonPrimitive)?.content.orEmpty()

    private fun JsonObject.stringList(key: String): List<String> =
        (this[key] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.content }.orEmpty()
}
