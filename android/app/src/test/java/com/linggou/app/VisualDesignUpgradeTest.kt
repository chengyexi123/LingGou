package com.linggou.app.feature.project

import com.linggou.app.core.network.LayoutTemplateDto
import com.linggou.app.core.network.MoodboardItemDto
import com.linggou.app.core.network.PageSkillDto
import com.linggou.app.core.network.ProjectDetailDto
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream

class VisualDesignUpgradeTest {

    private val compatJson = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    @Test
    fun legacyPlanNotesJsonDeserializesWithEmptyVisualStyleAndPreservesExistingFields() {
        val legacyRaw = """
            {
              "audience": "高校阅读爱好者",
              "reason": "轻量离线书架",
              "features": "扫码录书\n书摘整理",
              "tech": "Kotlin Compose + Room"
            }
        """.trimIndent()

        val decoded = compatJson.decodeFromString(PlanNotes.serializer(), legacyRaw)
        assertEquals("", decoded.visualStyleId)
        assertEquals("高校阅读爱好者", decoded.audience)
        assertEquals("轻量离线书架", decoded.reason)
        assertEquals("扫码录书\n书摘整理", decoded.features)
        assertEquals("Kotlin Compose + Room", decoded.tech)

        val updated = decoded.copy(visualStyleId = VISUAL_STYLE_EDITORIAL_PAPER)
        val roundTrip = compatJson.decodeFromString(
            PlanNotes.serializer(),
            compatJson.encodeToString(PlanNotes.serializer(), updated),
        )
        assertEquals(updated, roundTrip)
        assertEquals("高校阅读爱好者", roundTrip.audience)
        assertEquals("扫码录书\n书摘整理", roundTrip.features)
    }

    @Test
    fun unselectedOrUnknownStylePreservesLegacyNineFilesAndOriginalChapterSeven() {
        val project = sampleRichProject()
        val baseNotes = PlanNotes(features = "书架浏览\n扫码录入")

        val defaultPack = buildAgentPack(project, origin = null, notes = baseNotes)
        val unknownPack = buildAgentPack(
            project,
            origin = null,
            notes = baseNotes.copy(visualStyleId = "non-existent-preset"),
        )

        assertFalse(defaultPack.containsKey(PATH_DESIGN_TOKENS))
        assertFalse(defaultPack.containsKey(PATH_DESIGN_PAGES))
        assertFalse(defaultPack.containsKey(PATH_DESIGN_UI_REVIEW))
        assertFalse(defaultPack.containsKey(PATH_DESIGN_PREVIEW_SVG))
        assertEquals(defaultPack.keys, unknownPack.keys)

        val defaultUiBody = buildPlan(project, origin = null, notes = baseNotes)
            .first { it.title == "界面设计" }.body
        assertTrue(defaultUiBody.contains("旧底栏四格"))
        assertTrue(defaultUiBody.contains("LEGACY_TAB4"))
        assertTrue(defaultUiBody.contains("#F25A1C"))
        assertNull(findVisualStyle(""))
        assertNull(findVisualStyle("unknown"))
    }

    @Test
    fun localRecommendationMatchesDomainsAndThreeStylesAreDistinct() {
        val bookshelfRec = recommendVisualStyle(
            projectName = "静读私藏书架",
            description = "管理个人阅读书单与书摘笔记",
            keywords = "阅读、书架",
            features = listOf("扫码录入图书", "阅读进度追踪"),
            platform = "ANDROID",
        )
        assertEquals(VisualDomain.BOOKSHELF, bookshelfRec.domain)
        assertEquals(VISUAL_STYLE_EDITORIAL_PAPER, bookshelfRec.styleId)

        val financeRec = recommendVisualStyle(
            projectName = "轻简校园账本",
            description = "记录每日支出与月度预算",
            keywords = "记账、预算",
            features = listOf("快速记一笔", "月度收支统计"),
            platform = "ANDROID",
        )
        assertEquals(VisualDomain.FINANCE, financeRec.domain)
        assertEquals(VISUAL_STYLE_CALM_UTILITY, financeRec.styleId)

        val studyFocusRec = recommendVisualStyle(
            projectName = "夜航考研专注计时",
            description = "夜间自习番茄计时与错题复习",
            keywords = "学习、专注、番茄",
            features = listOf("番茄专注计时", "错题复习"),
            platform = "ANDROID",
        )
        assertEquals(VisualDomain.STUDY, studyFocusRec.domain)
        assertEquals(VISUAL_STYLE_OBSIDIAN_FOCUS, studyFocusRec.styleId)

        val generalRec = recommendVisualStyle(
            projectName = "社团物资登记台",
            description = "登记日常社团设备状态",
            keywords = "社团、物资",
            features = listOf("设备登记", "状态查询"),
            platform = "ANDROID",
        )
        assertEquals(VisualDomain.GENERAL, generalRec.domain)
        assertNotNull(findVisualStyle(generalRec.styleId))

        // Verify the 3 presets are genuinely distinct in palette, typography, canvas, layout & action placement
        val presets = VisualDesignPresets.all
        assertEquals(3, presets.size)
        assertEquals(3, presets.map { it.colors.background }.distinct().size)
        assertEquals(3, presets.map { it.colors.accent }.distinct().size)
        assertEquals(3, presets.map { it.layoutName }.distinct().size)
        assertEquals(3, presets.map { it.actionPlacement }.distinct().size)
        assertEquals(VisualFontKind.SERIF, VisualDesignPresets.EditorialPaper.typography.fontKind)
        assertEquals(VisualFontKind.SANS, VisualDesignPresets.CalmUtility.typography.fontKind)
        assertFalse(VisualDesignPresets.EditorialPaper.isDarkCanvas)
        assertFalse(VisualDesignPresets.CalmUtility.isDarkCanvas)
        assertTrue(VisualDesignPresets.ObsidianFocus.isDarkCanvas)
    }

    @Test
    fun confirmedPresetSynchronizesPlanBookChapterSevenAndAgentPackWithoutConflicts() {
        val project = sampleRichProject()
        val notes = PlanNotes(
            features = "书架浏览与筛选\n扫码录入新书\n阅读进度与书摘统计",
            visualStyleId = VISUAL_STYLE_EDITORIAL_PAPER,
        )

        // Chapter 7 sync & plain-text PDF safety & no conflicting legacy palette/layout
        val sections = buildPlan(project, origin = null, notes = notes)
        val chapter5 = sections.first { it.title == "首版功能及产品结构树" }.body
        val chapter7 = sections.first { it.title == "界面设计" }.body

        assertTrue(chapter5.contains("暖纸墨迹"))
        assertFalse(chapter5.contains("LEGACY_TAB4"))

        assertTrue(chapter7.contains("暖纸墨迹"))
        assertTrue(chapter7.contains(VISUAL_STYLE_EDITORIAL_PAPER))
        assertTrue(chapter7.contains("#F7F3EC"))
        assertTrue(chapter7.contains("覆盖默认布局骨架与配色方案"))
        // Legacy conflicting palette hex & layout code must not remain as active spec
        assertFalse("Conflicting legacy palette leaked", chapter7.contains("#F25A1C"))
        assertFalse("Conflicting legacy layout code leaked", chapter7.contains("LEGACY_TAB4"))
        // Moodboard & pageSkill must be preserved
        assertTrue(chapter7.contains("极简书架情绪参考"))
        assertTrue(chapter7.contains("书架排版规范"))
        // Plain text PDF requirement
        assertFalse(chapter7.contains("**"))
        assertFalse(chapter7.contains("```"))
        assertFalse(chapter7.contains("## "))

        // Upgraded AgentPack outputs
        val pack = buildAgentPack(project, origin = null, notes = notes)
        assertTrue(pack.containsKey(PATH_DESIGN_TOKENS))
        assertTrue(pack.containsKey(PATH_DESIGN_PAGES))
        assertTrue(pack.containsKey(PATH_DESIGN_UI_REVIEW))
        assertTrue(pack.containsKey(PATH_DESIGN_PREVIEW_SVG))
        assertTrue(pack.containsKey("references/README.md"))
        assertTrue(pack.keys.any { it.startsWith("skills/") && it.endsWith("/SKILL.md") })

        // Cross-document references & priority statements
        val agentsDoc = pack.getValue("AGENTS.md")
        val claudeDoc = pack.getValue("CLAUDE.md")
        val designDoc = pack.getValue("DESIGN.md")
        val tasksDoc = pack.getValue("TASKS.md")
        val acceptanceDoc = pack.getValue("ACCEPTANCE.md")
        val uiReviewDoc = pack.getValue(PATH_DESIGN_UI_REVIEW)

        listOf(PATH_DESIGN_TOKENS, PATH_DESIGN_PAGES, PATH_DESIGN_UI_REVIEW, PATH_DESIGN_PREVIEW_SVG).forEach { path ->
            assertTrue("AGENTS.md should cite $path", agentsDoc.contains(path))
            assertTrue("DESIGN.md should cite $path", designDoc.contains(path))
        }
        assertTrue(claudeDoc.contains(PATH_DESIGN_UI_REVIEW))
        assertTrue(tasksDoc.contains(PATH_DESIGN_TOKENS))
        assertTrue(tasksDoc.contains(PATH_DESIGN_UI_REVIEW))
        assertTrue(acceptanceDoc.contains(PATH_DESIGN_UI_REVIEW))

        // UI_REVIEW workflow rules
        assertTrue(uiReviewDoc.contains("先截图验证界面"))
        assertTrue(uiReviewDoc.contains("返修"))
        assertTrue(uiReviewDoc.contains("复测"))
        assertTrue(uiReviewDoc.contains("卡片套卡片"))
        assertTrue(uiReviewDoc.contains("中英文重复标签"))
        assertTrue(uiReviewDoc.contains("几何线条书封或书脊"))
        assertTrue(uiReviewDoc.contains("出版物留白层次"))
        assertTrue(uiReviewDoc.contains("内容优先的单栏编辑版式"))
        assertTrue(uiReviewDoc.contains("内容区右下胶囊按钮，不抢夺主视觉"))
        assertTrue(uiReviewDoc.contains("48dp 触控基准"))

        // Tokens JSON validity & single-source consistency with Chapter 7 & SVG
        val tokensRoot = Json.parseToJsonElement(pack.getValue(PATH_DESIGN_TOKENS)).jsonObject
        assertEquals(VISUAL_STYLE_EDITORIAL_PAPER, tokensRoot["styleId"]?.jsonPrimitive?.content)
        val bgHex = tokensRoot["colors"]?.jsonObject?.get("background")?.jsonPrimitive?.content
        assertEquals("#F7F3EC", bgHex)
        assertTrue(pack.getValue(PATH_DESIGN_PREVIEW_SVG).contains("#F7F3EC"))

        // No sensitive reference image URL or conflicting legacy hex leaks across pack
        val fullPackText = pack.values.joinToString("\n")
        assertFalse(fullPackText.contains("https://example.com/bookshelf-ref.png"))
        assertFalse(pack.getValue("DESIGN.md").contains("#F25A1C"))
        assertFalse(pack.getValue(PATH_DESIGN_TOKENS).contains("#F25A1C"))

        // ZIP preview descriptions & kickoff prompt & valid ZIP roundtrip
        assertTrue(describePackFile(PATH_DESIGN_TOKENS).contains("JSON"))
        assertTrue(describePackFile(PATH_DESIGN_PAGES).contains("逐页面"))
        assertTrue(describePackFile(PATH_DESIGN_UI_REVIEW).contains("截图"))
        assertTrue(describePackFile(PATH_DESIGN_PREVIEW_SVG).contains("视觉参考"))
        assertTrue(buildKickoffPrompt(pack).contains(PATH_DESIGN_UI_REVIEW))

        val zipBytes = ByteArrayOutputStream()
        writeAgentPack(zipBytes, pack)
        val extracted = linkedMapOf<String, String>()
        ZipInputStream(ByteArrayInputStream(zipBytes.toByteArray())).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                extracted[entry.name] = zip.readBytes().toString(Charsets.UTF_8)
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
        assertEquals(pack.keys, extracted.keys)
        assertEquals(pack.getValue(PATH_DESIGN_TOKENS), extracted.getValue(PATH_DESIGN_TOKENS))

        // Reverting back to original restores legacy 9 + skill + references without design/*
        val revertedPack = buildAgentPack(project, origin = null, notes = notes.copy(visualStyleId = ""))
        assertFalse(revertedPack.containsKey(PATH_DESIGN_TOKENS))
        assertFalse(revertedPack.containsKey(PATH_DESIGN_PAGES))
    }

    @Test
    fun featureMappingCoversAllRealFeaturesWithoutOmissionOrFabrication() {
        val project = ProjectDetailDto(
            id = 22,
            name = "校园记账本",
            platform = "ANDROID",
            durationTag = "COURSE_2W",
        )

        // Single feature case: F01 mapped, no F02 fabricated
        val singlePack = buildAgentPack(
            project = project,
            origin = null,
            notes = PlanNotes(features = "快速记一笔", visualStyleId = VISUAL_STYLE_CALM_UTILITY),
        )
        val singlePages = singlePack.getValue(PATH_DESIGN_PAGES)
        assertTrue(singlePages.contains("F01"))
        assertTrue(singlePages.contains("快速记一笔"))
        assertFalse("Must not fabricate F02", singlePages.contains("F02"))

        // Multi-feature case (5 features): every F01..F05 mapped, no F06 fabricated
        val fiveFeatures = listOf("账单列表浏览", "快速记一笔", "编辑账单分类", "月度支出统计", "预算超支提醒")
        val multiPack = buildAgentPack(
            project = project,
            origin = null,
            notes = PlanNotes(
                features = fiveFeatures.joinToString("\n"),
                visualStyleId = VISUAL_STYLE_OBSIDIAN_FOCUS,
            ),
        )
        val multiPages = multiPack.getValue(PATH_DESIGN_PAGES)
        (1..5).forEach { idx ->
            val fid = "F0$idx"
            assertTrue("Missing $fid in PAGES.md", multiPages.contains(fid))
            assertTrue("Missing feature title in PAGES.md", multiPages.contains(fiveFeatures[idx - 1]))
        }
        assertFalse("Must not fabricate F06", multiPages.contains("F06"))

        // Distinct token outputs between CalmUtility and ObsidianFocus
        val calmJson = Json.parseToJsonElement(singlePack.getValue(PATH_DESIGN_TOKENS)).jsonObject
        val darkJson = Json.parseToJsonElement(multiPack.getValue(PATH_DESIGN_TOKENS)).jsonObject
        assertNotEquals(
            calmJson["colors"]?.jsonObject?.get("background")?.jsonPrimitive?.content,
            darkJson["colors"]?.jsonObject?.get("background")?.jsonPrimitive?.content,
        )
        assertNotEquals(singlePack.getValue(PATH_DESIGN_PREVIEW_SVG), multiPack.getValue(PATH_DESIGN_PREVIEW_SVG))
    }

    @Test
    fun specialCharactersAndUrlsAreEscapedInTokensJsonPagesAndStaticSvg() {
        val maliciousProject = ProjectDetailDto(
            id = 33,
            name = """<script>alert("xss")</script> & 书架 "A&B" 'C'""",
            description = "测试特殊字符 https://evil.example.com/inject.png",
            platform = "WEB",
            durationTag = "SPRINT_3D",
        )
        val notes = PlanNotes(
            features = "录入 <img src=x onerror=1> | 书目\n查看 & 导出 https://evil.example.com/a",
            visualStyleId = VISUAL_STYLE_EDITORIAL_PAPER,
        )

        val pack = buildAgentPack(maliciousProject, origin = null, notes = notes)
        val tokensRaw = pack.getValue(PATH_DESIGN_TOKENS)
        val pagesRaw = pack.getValue(PATH_DESIGN_PAGES)
        val svgRaw = pack.getValue(PATH_DESIGN_PREVIEW_SVG)

        // Valid JSON parsing succeeds even with quotes, slashes, angle brackets
        val parsed = Json.parseToJsonElement(tokensRaw).jsonObject
        assertTrue(parsed["projectName"]?.jsonPrimitive?.content?.contains("书架") == true)

        // SVG is self-contained, static, and strictly XML-escaped
        assertTrue(svgRaw.trimStart().startsWith("<svg "))
        assertTrue(svgRaw.trimEnd().endsWith("</svg>"))
        assertFalse("Unescaped script tag in SVG", svgRaw.contains("<script", ignoreCase = true))
        assertFalse("External image tag in SVG", svgRaw.contains("<image", ignoreCase = true))
        assertFalse("ForeignObject in SVG", svgRaw.contains("<foreignObject", ignoreCase = true))
        assertFalse("External URL leaked in SVG", svgRaw.contains("evil.example.com"))
        assertTrue("XML escaping applied in SVG", svgRaw.contains("&lt;script&gt;"))

        // Markdown table pipe escaped & external URL stripped
        assertTrue(pagesRaw.contains("\\|"))
        assertFalse(pagesRaw.contains("https://evil.example.com/a"))
    }

    private fun sampleRichProject(): ProjectDetailDto = ProjectDetailDto(
        id = 10,
        name = "静读小书架",
        description = "个人藏书与阅读书摘工具",
        platform = "ANDROID",
        durationTag = "COURSE_2W",
        collabMode = "SOLO_AGENTS",
        paletteName = "旧橙色板",
        palette = listOf("#F25A1C", "#111827"),
        layoutTemplate = LayoutTemplateDto(
            id = 1,
            name = "旧底栏四格",
            platform = "ANDROID",
            structureCode = "LEGACY_TAB4",
            summary = "旧布局说明",
            bestFor = "常规移动应用",
        ),
        moodboard = listOf(
            MoodboardItemDto(
                id = 2,
                uiExampleId = 20,
                title = "极简书架情绪参考",
                techStack = "Compose",
                coverImageUrl = "https://example.com/bookshelf-ref.png",
                palette = listOf("#F7F3EC", "#1E1B18"),
                note = "保留纸张呼吸感",
            ),
        ),
        pageSkill = PageSkillDto(
            id = 3,
            slug = "bookshelf-clean",
            name = "书架排版规范",
            platform = "ANDROID",
            summary = "优先展示封面与书脊",
            rules = listOf("首屏展示书架内容"),
            antiPatterns = listOf("避免机械数字卡片"),
        ),
    )
}
