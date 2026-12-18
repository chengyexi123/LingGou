package com.linggou.app.feature.project

import com.linggou.app.core.local.DesignSkillCatalog
import com.linggou.app.core.network.DynamicBlock
import com.linggou.app.core.network.DynamicDraft
import com.linggou.app.core.network.DynamicPage
import com.linggou.app.core.network.LayoutTemplateDto
import com.linggou.app.core.network.PageSkillDto
import com.linggou.app.core.network.ProjectDetailDto
import com.linggou.app.core.network.encodeDynamicDraft
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DynamicExportAlignmentTest {

    private val features = listOf("作品上传", "分类筛选", "照片详情")
    private val styleId = VISUAL_STYLE_EDITORIAL_PAPER

    private fun photoDraft(): DynamicDraft = DynamicDraft(
        pages = listOf(
            DynamicPage(
                title = "作品墙 · 光影集",
                layout = "grid",
                blocks = listOf(
                    DynamicBlock(
                        type = "gallery",
                        title = "摄影作品墙",
                        items = listOf("晨雾西湖 · 林屿"),
                        featureIds = listOf("F01"),
                    ),
                    DynamicBlock(
                        type = "filters",
                        title = "作品分类筛选",
                        items = listOf("风光", "人像"),
                        featureIds = listOf("F02"),
                    ),
                ),
            ),
            DynamicPage(
                title = "照片详情 · 晨雾西湖",
                layout = "detail",
                blocks = listOf(
                    DynamicBlock(
                        type = "detail",
                        title = "照片信息",
                        items = listOf("拍摄于西湖清晨"),
                        featureIds = listOf("F03"),
                    ),
                    DynamicBlock(
                        type = "action",
                        title = "收藏与分享",
                        items = listOf("收藏作品"),
                        featureIds = listOf("F01"),
                    ),
                ),
            ),
        ),
    )

    private fun photoProject(
        platform: String = "WEB",
        layoutCode: String? = "SIDEBAR_DASHBOARD",
        layoutName: String = "画册画廊侧栏布局",
        paletteName: String? = "暮色胶片",
        palette: List<String> = listOf("#1B1D24", "#F4EFE8", "#E8A24B"),
        skill: PageSkillDto? = DesignSkillCatalog.materialDesign3Skill(),
    ): ProjectDetailDto = ProjectDetailDto(
        id = 1207,
        name = "光影集摄影作品站",
        description = "面向校园摄影爱好者的作品展示与分类检索网站",
        platform = platform,
        durationTag = "COURSE_2W",
        collabMode = "SOLO_AGENTS",
        paletteName = paletteName,
        palette = palette,
        layoutTemplate = layoutCode?.let { code ->
            LayoutTemplateDto(
                id = 31,
                name = layoutName,
                platform = platform,
                structureCode = code,
                summary = "左侧分类侧栏搭配作品墙与照片详情",
                bestFor = "摄影作品展示与分类检索",
            )
        },
        pageSkill = skill,
    )

    private fun notesFor(
        project: ProjectDetailDto,
        draft: DynamicDraft,
        style: String = styleId,
    ): PlanNotes {
        val key = dynamicDraftKey(project, features, style)
        return PlanNotes(
            audience = "校园摄影爱好者",
            features = features.joinToString("\n"),
            flow = "浏览作品墙，按分类筛选，查看照片详情",
            tech = "TypeScript + Vite + React",
            acceptance = "作品墙与详情可正常展示，空输入有提示",
            visualStyleId = style,
            dynamicDraftJson = encodeDynamicDraft(draft),
            dynamicDraftKey = key,
        )
    }

    private fun tokensOf(files: Map<String, String>) =
        Json.parseToJsonElement(files.getValue(PATH_DESIGN_TOKENS)).jsonObject

    @Test
    fun wideSidebarPhotoPackAlignsNavigationTokensDocsAndChapterSeven() {
        val project = photoProject()
        val draft = photoDraft()
        val notes = notesFor(project, draft)
        val design = requireNotNull(resolveDynamicPackDesign(project, features, notes))
        val files = buildAgentPack(project, null, notes)

        // The actual SVG drawing uses the wide desktop sidebar.
        val homeSvg = files.getValue(PATH_DESIGN_PREVIEW_SVG)
        assertTrue(homeSvg.contains("data-layout=\"sidebar\""))
        assertTrue(homeSvg.contains(">导航</text>"))

        // tokens.json navigation fields follow the actual wide sidebar drawing.
        val tokens = tokensOf(files)
        val layout = tokens.getValue("layout").jsonObject
        val navigation = tokens.getValue("navigation").jsonObject
        assertEquals("wide", navigation.getValue("viewport").jsonPrimitive.content)
        assertEquals("wide-sidebar", navigation.getValue("placement").jsonPrimitive.content)
        assertEquals("wide-sidebar", navigation.getValue("token").jsonPrimitive.content)
        assertTrue(navigation.getValue("style").jsonPrimitive.content.contains("侧栏"))
        assertTrue(navigation.getValue("precedence").jsonPrimitive.content.contains("SVG"))
        assertTrue(navigation.getValue("precedence").jsonPrimitive.content.contains("优先"))

        val layoutNavStyle = layout.getValue("navigationStyle").jsonPrimitive.content
        assertTrue(layoutNavStyle.contains("侧栏"))
        assertFalse(layoutNavStyle.contains("底部"))
        assertFalse(layoutNavStyle.contains("m3-bottom-indicator-bar"))
        assertEquals("wide-sidebar", layout.getValue("navigationToken").jsonPrimitive.content)
        assertEquals("wide-sidebar", layout.getValue("navigationPlacement").jsonPrimitive.content)
        assertEquals("sidebar", layout.getValue("homeLayout").jsonPrimitive.content)
        assertEquals("sidebar", tokens.getValue("layoutName").jsonPrimitive.content)

        val skill = tokens.getValue("skill").jsonObject
        assertEquals(DesignSkillCatalog.MATERIAL_3_SLUG, skill.getValue("slug").jsonPrimitive.content)
        assertEquals("wide-sidebar", skill.getValue("navigationChrome").jsonPrimitive.content)
        assertFalse(files.getValue(PATH_DESIGN_TOKENS).contains("m3-bottom-indicator-bar"))

        val layoutPages = layout.getValue("pages").jsonArray.map { it.jsonObject }
        assertEquals(2, layoutPages.size)
        layoutPages.forEach { page ->
            assertEquals("sidebar", page.getValue("layout").jsonPrimitive.content)
            assertEquals("wide-sidebar", page.getValue("navigationToken").jsonPrimitive.content)
            assertTrue(page.getValue("navigationStyle").jsonPrimitive.content.contains("侧栏"))
        }

        // Real selected layout template and palette name/original codes stay distinct from six semantic roles.
        val template = tokens.getValue("layoutTemplate").jsonObject
        assertEquals("画册画廊侧栏布局", template.getValue("name").jsonPrimitive.content)
        assertEquals("SIDEBAR_DASHBOARD", template.getValue("structureCode").jsonPrimitive.content)
        assertEquals("画册画廊侧栏布局", layout.getValue("layoutTemplateName").jsonPrimitive.content)
        assertEquals("SIDEBAR_DASHBOARD", layout.getValue("layoutTemplateStructureCode").jsonPrimitive.content)
        assertEquals("暮色胶片", tokens.getValue("paletteName").jsonPrimitive.content)
        val originalPalette = tokens.getValue("originalPalette").jsonArray.map { it.jsonPrimitive.content }
        assertEquals(listOf("#1B1D24", "#F4EFE8", "#E8A24B"), originalPalette)
        val semanticPalette = tokens.getValue("palette").jsonArray.map { it.jsonPrimitive.content }
        assertEquals(dynamicPackPaletteColors(design), semanticPalette)
        assertEquals(6, semanticPalette.size)
        val paletteNotice = tokens.getValue("paletteRoleNotice").jsonPrimitive.content
        assertTrue(paletteNotice.contains("原始"))
        assertTrue(paletteNotice.contains("语义"))
        assertEquals(semanticPalette[0], tokens.getValue("colors").jsonObject.getValue("background").jsonPrimitive.content)
        assertEquals(styleId, tokens.getValue("styleId").jsonPrimitive.content)
        assertEquals(styleId, tokens.getValue("presetId").jsonPrimitive.content)

        // Docs and chapter 7 use the same navigation and real selected layout/palette facts.
        val designDoc = files.getValue("DESIGN.md")
        val pagesDoc = files.getValue(PATH_DESIGN_PAGES)
        val uiReview = files.getValue(PATH_DESIGN_UI_REVIEW)
        val agentsDoc = files.getValue("AGENTS.md")
        val claudeDoc = files.getValue("CLAUDE.md")
        val tasksDoc = files.getValue("TASKS.md")
        val acceptanceDoc = files.getValue("ACCEPTANCE.md")
        val chapter7 = buildPlan(project, null, notes).first { it.title == "界面设计" }.body

        listOf(designDoc, pagesDoc, uiReview, agentsDoc, claudeDoc, tasksDoc, acceptanceDoc, chapter7).forEach { doc ->
            assertTrue(doc.contains("侧栏"))
            assertTrue(doc.contains("画册画廊侧栏布局"))
            assertTrue(doc.contains("SIDEBAR_DASHBOARD"))
            assertTrue(doc.contains("暮色胶片"))
            assertTrue(doc.contains("#1B1D24"))
            assertTrue(doc.contains("#F4EFE8"))
            assertTrue(doc.contains("#E8A24B"))
            assertTrue(doc.contains("SVG"))
            assertTrue(doc.contains("优先"))
            assertFalse(doc.contains("底部标签栏"))
            assertFalse(doc.contains("底部活动指示器标签栏"))
            assertFalse(doc.contains("m3-bottom-indicator-bar"))
        }
        listOf(designDoc, pagesDoc, chapter7).forEach { doc ->
            assertFalse(doc.contains("底部"))
        }
        assertTrue(designDoc.contains("通用 Skill"))
        assertFalse(uiReview.contains("底栏"))
    }

    @Test
    fun wideTopNavigationDynamicPackUsesTopNavInsteadOfSidebar() {
        val project = photoProject(
            layoutCode = "BENTO_GRID",
            layoutName = "网格画廊布局",
        )
        val draft = photoDraft()
        val notes = notesFor(project, draft)
        val files = buildAgentPack(project, null, notes)

        val homeSvg = files.getValue(PATH_DESIGN_PREVIEW_SVG)
        assertTrue(homeSvg.contains("data-layout=\"grid\""))
        assertFalse(homeSvg.contains(">导航</text>"))

        val tokens = tokensOf(files)
        val navigation = tokens.getValue("navigation").jsonObject
        assertEquals("wide", navigation.getValue("viewport").jsonPrimitive.content)
        assertEquals("wide-top-nav", navigation.getValue("placement").jsonPrimitive.content)
        assertEquals("wide-top-nav", navigation.getValue("token").jsonPrimitive.content)
        assertTrue(navigation.getValue("style").jsonPrimitive.content.contains("顶部"))
        assertFalse(navigation.getValue("style").jsonPrimitive.content.contains("侧栏"))
        val layout = tokens.getValue("layout").jsonObject
        assertTrue(layout.getValue("navigationStyle").jsonPrimitive.content.contains("顶部"))
        assertFalse(layout.getValue("navigationStyle").jsonPrimitive.content.contains("底部"))
        assertEquals("wide-top-nav", layout.getValue("navigationToken").jsonPrimitive.content)
        assertEquals("wide-top-nav", tokens.getValue("skill").jsonObject.getValue("navigationChrome").jsonPrimitive.content)
        assertEquals("网格画廊布局", tokens.getValue("layoutTemplate").jsonObject.getValue("name").jsonPrimitive.content)
        assertEquals("BENTO_GRID", tokens.getValue("layoutTemplate").jsonObject.getValue("structureCode").jsonPrimitive.content)

        val designDoc = files.getValue("DESIGN.md")
        val pagesDoc = files.getValue(PATH_DESIGN_PAGES)
        val chapter7 = buildPlan(project, null, notes).first { it.title == "界面设计" }.body
        listOf(designDoc, pagesDoc, chapter7).forEach { doc ->
            assertTrue(doc.contains("顶部"))
            assertFalse(doc.contains("底部"))
            assertFalse(doc.contains("侧栏"))
        }
    }

    @Test
    fun mobileDynamicPackKeepsSkillNavigationEvenWithSidebarLayout() {
        val project = photoProject(platform = "ANDROID")
        val draft = photoDraft()
        val notes = notesFor(project, draft)
        val files = buildAgentPack(project, null, notes)

        val homeSvg = files.getValue(PATH_DESIGN_PREVIEW_SVG)
        assertTrue(homeSvg.contains("data-size=\"390x780\""))

        val tokens = tokensOf(files)
        val navigation = tokens.getValue("navigation").jsonObject
        assertEquals("mobile", navigation.getValue("viewport").jsonPrimitive.content)
        assertEquals("mobile-skill", navigation.getValue("placement").jsonPrimitive.content)
        assertEquals("m3-bottom-indicator-bar", navigation.getValue("token").jsonPrimitive.content)
        assertTrue(navigation.getValue("style").jsonPrimitive.content.contains("底部"))
        val layout = tokens.getValue("layout").jsonObject
        assertEquals("m3-bottom-indicator-bar", layout.getValue("navigationToken").jsonPrimitive.content)
        assertEquals("mobile-skill", layout.getValue("navigationPlacement").jsonPrimitive.content)
        assertTrue(layout.getValue("navigationStyle").jsonPrimitive.content.contains("底部活动指示器标签栏"))
        assertEquals(
            "m3-bottom-indicator-bar",
            tokens.getValue("skill").jsonObject.getValue("navigationChrome").jsonPrimitive.content,
        )
        val layoutPages = layout.getValue("pages").jsonArray.map { it.jsonObject }
        layoutPages.forEach { page ->
            assertEquals("sidebar", page.getValue("layout").jsonPrimitive.content)
            assertEquals("m3-bottom-indicator-bar", page.getValue("navigationToken").jsonPrimitive.content)
            assertTrue(page.getValue("navigationStyle").jsonPrimitive.content.contains("底部"))
        }

        val designDoc = files.getValue("DESIGN.md")
        val pagesDoc = files.getValue(PATH_DESIGN_PAGES)
        val chapter7 = buildPlan(project, null, notes).first { it.title == "界面设计" }.body
        listOf(designDoc, pagesDoc, chapter7).forEach { doc ->
            assertTrue(doc.contains("底部"))
            assertFalse(doc.contains("宽屏左侧侧栏导航"))
        }

        val iosProject = photoProject(
            platform = "IOS",
            skill = DesignSkillCatalog.stringersIosSkill(),
        )
        val iosFiles = buildAgentPack(iosProject, null, notesFor(iosProject, draft))
        val iosTokens = tokensOf(iosFiles)
        val iosNavigation = iosTokens.getValue("navigation").jsonObject
        assertEquals("mobile", iosNavigation.getValue("viewport").jsonPrimitive.content)
        assertEquals("ios-floating-glass-segment", iosNavigation.getValue("token").jsonPrimitive.content)
        assertTrue(iosNavigation.getValue("style").jsonPrimitive.content.contains("液态玻璃"))
    }

    @Test
    fun invalidOrStaleDraftFallsBackToOriginalStaticPath() {
        val project = photoProject()
        val draft = photoDraft()
        val notes = notesFor(project, draft)
        val staleNotes = notes.copy(dynamicDraftKey = "STALE-DRAFT-KEY-12345")
        val cleanNotes = notes.copy(dynamicDraftJson = "", dynamicDraftKey = "")

        val staleFiles = buildAgentPack(project, null, staleNotes)
        val cleanFiles = buildAgentPack(project, null, cleanNotes)
        assertEquals(cleanFiles, staleFiles)
        assertFalse(staleFiles.containsKey(PATH_DESIGN_DRAFT_JSON))
        assertFalse(staleFiles.containsKey("design/page-02.svg"))
        val staticTokens = staleFiles.getValue(PATH_DESIGN_TOKENS)
        assertFalse(staticTokens.contains("\"navigation\""))
        assertFalse(staticTokens.contains("\"originalPalette\""))
        assertFalse(staticTokens.contains("\"layoutTemplate\""))
        assertFalse(staticTokens.contains("\"paletteName\""))
        val chapter7 = buildPlan(project, null, staleNotes).first { it.title == "界面设计" }.body
        assertFalse(chapter7.contains("真实选定布局模板"))
    }
}
