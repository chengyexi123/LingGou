package com.linggou.app.feature.project

import com.linggou.app.core.local.DesignSkillCatalog
import com.linggou.app.core.network.DynamicBlock
import com.linggou.app.core.network.DynamicPage
import com.linggou.app.core.network.LayoutTemplateDto
import com.linggou.app.core.network.PageSkillDto
import com.linggou.app.core.network.ProjectDetailDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.ByteArrayInputStream
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.math.pow

class DynamicSvgTest {

    private val hexPattern = Regex("""^#[0-9A-F]{6}$""")

    @Test
    fun layoutTemplateOverridesAiLayoutWithAllEightKnownStructureCodes() {
        val blocks = sampleBlocks().take(2)
        val baseProject = project(platform = "ANDROID")
        val feedPage = DynamicPage("首页", "feed", blocks)
        val gridPage = DynamicPage("网格", "GRID", blocks)

        assertEquals("feed", dynamicDraftLayout(baseProject, feedPage))
        assertEquals("grid", dynamicDraftLayout(baseProject, gridPage))
        assertEquals("feed", dynamicDraftLayout(baseProject, DynamicPage("兜底", "unknown-layout", blocks)))

        val expectedByCode = listOf(
            "BENTO_GRID" to "grid",
            "MASONRY_2COL" to "feed",
            "LIQUID_4TAB" to "feed",
            "DETAIL_PAGER_CTA" to "detail",
            "SIDEBAR_DASHBOARD" to "sidebar",
            "CENTER_FLASHCARD" to "center",
            "DESKTOP_3PANE" to "split",
            "SPLIT_API_STUDIO" to "split",
        )
        expectedByCode.forEach { (code, expected) ->
            val project = baseProject.copy(layoutTemplate = template(code))
            assertEquals(code, expected, dynamicDraftLayout(project, DynamicPage("AI 布局", "center", blocks)))
        }

        val legacy = baseProject.copy(layoutTemplate = template("LEGACY_TAB4"))
        assertEquals("feed", dynamicDraftLayout(legacy, feedPage))
    }

    @Test
    fun wideAndMobilePlatformsUseDeclaredCanvasDimensions() {
        val page = DynamicPage("首页", "feed", sampleBlocks().take(3))
        listOf("WEB", "JAVA").forEach { platform ->
            val svg = renderDynamicSvg(project(platform = platform), blueprintFor(platform), page)
            assertTrue("$platform should be wide", svg.contains("width=\"1200\""))
            assertTrue("$platform should be wide", svg.contains("height=\"800\""))
            assertTrue(svg.contains("viewBox=\"0 0 1200 800\""))
            assertTrue(svg.contains("data-platform=\"wide\""))
            assertTrue(svg.trimStart().startsWith("<svg "))
            assertTrue(svg.trimEnd().endsWith("</svg>"))
        }
        listOf("ANDROID", "IOS").forEach { platform ->
            val svg = renderDynamicSvg(project(platform = platform), blueprintFor(platform), page)
            assertTrue("$platform should be mobile", svg.contains("width=\"390\""))
            assertTrue("$platform should be mobile", svg.contains("height=\"780\""))
            assertTrue(svg.contains("viewBox=\"0 0 390 780\""))
            assertTrue(svg.contains("data-platform=\"mobile\""))
        }
    }

    @Test
    fun layoutTemplateChangesActualGeometryAndEightTemplatesStayDistinctInSvg() {
        val blocks = sampleBlocks().take(4)
        val baseProject = project(platform = "WEB")
        val gridSvg = renderDynamicSvg(baseProject, blueprintFor("WEB"), DynamicPage("首页", "grid", blocks))
        val splitSvg = renderDynamicSvg(baseProject, blueprintFor("WEB"), DynamicPage("首页", "split", blocks))
        val centerSvg = renderDynamicSvg(baseProject, blueprintFor("WEB"), DynamicPage("首页", "center", blocks))
        val gridRect = firstBlockRect(gridSvg)
        val splitRect = firstBlockRect(splitSvg)
        val centerRect = firstBlockRect(centerSvg)

        assertTrue(gridSvg.contains("data-layout=\"grid\""))
        assertTrue(splitSvg.contains("data-layout=\"split\""))
        assertTrue(centerSvg.contains("data-layout=\"center\""))
        assertNotEquals("Grid and split must use different big geometry", gridRect[2], splitRect[2])
        assertTrue("Centered layout should indent content", centerRect[0] > gridRect[0])

        val sidebarProject = baseProject.copy(layoutTemplate = template("SIDEBAR_DASHBOARD"))
        val sidebarSvg = renderDynamicSvg(sidebarProject, blueprintFor("WEB"), DynamicPage("首页", "grid", blocks))
        assertTrue(sidebarSvg.contains("data-layout=\"sidebar\""))
        assertTrue(sidebarSvg.contains("data-template=\"SIDEBAR_DASHBOARD\""))
        assertTrue(sidebarSvg.contains(">导航</text>"))
        assertNotEquals(gridSvg, sidebarSvg)
        assertNotEquals(gridRect[2], firstBlockRect(sidebarSvg)[2])

        val templateExpectations = listOf(
            "BENTO_GRID" to "grid",
            "MASONRY_2COL" to "feed",
            "LIQUID_4TAB" to "feed",
            "DETAIL_PAGER_CTA" to "detail",
            "SIDEBAR_DASHBOARD" to "sidebar",
            "CENTER_FLASHCARD" to "center",
            "DESKTOP_3PANE" to "split",
            "SPLIT_API_STUDIO" to "split",
        )
        val renderedByLayout = mutableMapOf<String, String>()
        templateExpectations.forEach { (code, expectedLayout) ->
            val svg = renderDynamicSvg(
                project(platform = "WEB", templateCode = code),
                blueprintFor("WEB"),
                DynamicPage("首页", "feed", sampleBlocks().take(3)),
            )
            assertTrue("$code should map to $expectedLayout", svg.contains("data-layout=\"$expectedLayout\""))
            assertTrue("$code should keep its template tag", svg.contains("data-template=\"$code\""))
            assertWellFormed(svg)
            renderedByLayout[code] = svg
        }
        assertEquals("BENTO_GRID and MASONRY_2COL should differ in big layout", false, renderedByLayout.getValue("BENTO_GRID") == renderedByLayout.getValue("MASONRY_2COL"))
        assertNotEquals(renderedByLayout.getValue("MASONRY_2COL"), renderedByLayout.getValue("LIQUID_4TAB"))
        assertNotEquals(renderedByLayout.getValue("DESKTOP_3PANE"), renderedByLayout.getValue("SPLIT_API_STUDIO"))
    }

    @Test
    fun projectPaletteWinsWithAccessibleRolesAndAllSelectedColorsAreUsed() {
        val paletteInput = listOf("#C84B24", "#1F6E7A", "#E5B567", "#F7F1E5")
        val project = project(platform = "WEB", palette = paletteInput)
        val blueprint = blueprintFor("WEB")
        val roles = dynamicDraftPalette(project, blueprint)
        assertEquals(6, roles.size)
        roles.forEach { hex -> assertTrue("Invalid color $hex", hexPattern.matches(hex)) }
        assertEquals("#C84B24", roles[3])
        assertTrue("Ink on background must be highly readable", contrastRatio(roles[2], roles[0]) >= 7.0)
        assertTrue("Accent foreground must be readable", contrastRatio(roles[4], roles[3]) >= 4.5)
        assertTrue("Muted text must stay readable", contrastRatio(roles[5], roles[0]) >= 4.5)
        assertNotEquals(roles[0], roles[1])

        val svg = renderDynamicSvg(
            project,
            blueprint,
            DynamicPage("调色板", "grid", listOf(sampleBlocks()[0], sampleBlocks()[1], sampleBlocks()[2], sampleBlocks()[5])),
        )
        assertTrue(svg.contains(roles[3]))
        assertTrue(svg.contains(roles[2]))
        paletteInput.forEach { color ->
            assertTrue("Selected project color $color should appear in the design", svg.contains(color.uppercase()))
        }
    }

    @Test
    fun emptyProjectPaletteFallsBackToBlueprintStyleColors() {
        val blueprint = blueprintFor("ANDROID", style = VisualDesignPresets.CalmUtility)
        val project = project(platform = "ANDROID")
        val roles = dynamicDraftPalette(project, blueprint)
        val styleColors = blueprint.style.colors
        assertEquals(
            listOf(
                styleColors.background.uppercase(),
                styleColors.surface.uppercase(),
                styleColors.textPrimary.uppercase(),
                styleColors.accent.uppercase(),
                styleColors.onAccent.uppercase(),
                styleColors.textMuted.uppercase(),
            ),
            roles,
        )
        val svg = renderDynamicSvg(project, blueprint, DynamicPage("风格回退", "feed", sampleBlocks().take(3)))
        assertTrue(svg.contains(roles[3]))
        assertTrue(svg.contains(roles[0]))
    }

    @Test
    fun materialAndStringersIosDifferInTypographyRadiusNavigationAndButtons() {
        val materialSkill = DesignSkillCatalog.materialDesign3Skill()
        val iosSkill = DesignSkillCatalog.stringersIosSkill()
        val style = VisualDesignPresets.EditorialPaper
        val materialBlueprint = blueprintFor("ANDROID", style = style, skill = materialSkill)
        val iosBlueprint = blueprintFor("ANDROID", style = style, skill = iosSkill)
        val materialProject = project(platform = "ANDROID", skill = materialSkill)
        val iosProject = project(platform = "ANDROID", skill = iosSkill)
        val page = DynamicPage(
            "首页",
            "feed",
            listOf(sampleBlocks()[0], sampleBlocks()[3], sampleBlocks()[5], sampleBlocks()[6]),
        )

        val materialTheme = buildDynTheme(materialProject, materialBlueprint)
        val iosTheme = buildDynTheme(iosProject, iosBlueprint)
        assertNotEquals(materialTheme.fontStack, iosTheme.fontStack)
        assertNotEquals(materialTheme.fontToken, iosTheme.fontToken)
        assertTrue(materialTheme.cardRadius < iosTheme.cardRadius)
        assertTrue(materialTheme.buttonRadius < iosTheme.buttonRadius)
        assertTrue(materialTheme.chipRadius < iosTheme.chipRadius)
        assertTrue(materialTheme.inputRadius < iosTheme.inputRadius)

        val materialSvg = renderDynamicSvg(materialProject, materialBlueprint, page)
        val iosSvg = renderDynamicSvg(iosProject, iosBlueprint, page)
        assertNotEquals(materialSvg, iosSvg)
        assertTrue(materialSvg.contains("data-skill=\"material-design-3\""))
        assertTrue(materialSvg.contains("data-nav=\"m3-bottom-indicator-bar\""))
        assertTrue(materialSvg.contains("data-button=\"m3-filled-rounded-rect\""))
        assertTrue(materialSvg.contains("Roboto"))
        assertFalse(materialSvg.contains("iosGlass"))
        assertTrue(iosSvg.contains("data-skill=\"stringers-ios\""))
        assertTrue(iosSvg.contains("data-nav=\"ios-floating-glass-segment\""))
        assertTrue(iosSvg.contains("data-button=\"ios-glass-capsule\""))
        assertTrue(iosSvg.contains("Georgia"))
        assertTrue(iosSvg.contains("iosGlassTrack"))
        assertTrue(iosSvg.contains("iosGlassRim"))

        val materialWide = renderDynamicSvg(materialProject.copy(platform = "WEB"), blueprintFor("WEB", style = style, skill = materialSkill), page)
        val iosWide = renderDynamicSvg(iosProject.copy(platform = "WEB"), blueprintFor("WEB", style = style, skill = iosSkill), page)
        assertTrue(materialWide.contains("Roboto"))
        assertTrue(iosWide.contains("Georgia"))
        assertTrue(iosWide.contains("iosGlassTrack"))
        assertFalse(materialWide.contains("iosGlass"))
        assertNotEquals(materialWide, iosWide)
    }

    @Test
    fun allElevenBlockTypesRenderWithModelCopyAndGalleryUsesOriginalIllustration() {
        val types = listOf("hero", "gallery", "filters", "list", "stats", "chart", "form", "player", "calendar", "detail", "action")
        val blocks = sampleBlocks()
        assertEquals(types, blocks.map { it.type })

        blocks.forEach { block ->
            val page = DynamicPage(
                block.title,
                "grid",
                listOf(block, DynamicBlock("action", "继续", listOf("确认"))),
            )
            val svg = renderDynamicSvg(project(platform = "WEB"), blueprintFor("WEB"), page)
            assertTrue("Missing block ${block.type}", svg.contains("data-block=\"${block.type}\""))
            assertTrue("Missing block title ${block.title}", svg.contains(block.title))
            assertWellFormed(svg)
        }

        val gallerySvg = renderDynamicSvg(
            project(platform = "WEB"),
            blueprintFor("WEB"),
            DynamicPage("山海相册", "sidebar", listOf(sampleBlocks()[1], sampleBlocks()[10])),
        )
        val galleryRoot = parseXml(gallerySvg)
        assertTrue(gallerySvg.contains("data-block=\"gallery\""))
        assertTrue("Gallery should contain original illustrations", gallerySvg.contains("dynArt"))
        assertTrue("Gallery needs rich vector artwork", galleryRoot.getElementsByTagName("path").length >= 24)
        assertTrue("Gallery needs layered shapes", galleryRoot.getElementsByTagName("circle").length >= 8)
        assertTrue("Gallery should define local gradients", galleryRoot.getElementsByTagName("linearGradient").length >= 1)
        listOf("晨读长廊", "湖畔晚风", "钟楼剪影", "雨后操场", "图书馆窗", "落日天台").forEach { caption ->
            assertTrue("Gallery caption missing: $caption", gallerySvg.contains(caption))
        }

        val mobileGroups = listOf(
            blocks.take(6),
            listOf(blocks[6], blocks[7], blocks[8], blocks[9], blocks[10], blocks[0]),
        )
        mobileGroups.forEach { group ->
            val svg = renderDynamicSvg(project(platform = "ANDROID"), blueprintFor("ANDROID"), DynamicPage("手机设计稿", "feed", group))
            group.forEach { block -> assertTrue(svg.contains("data-block=\"${block.type}\"")) }
            assertWellFormed(svg)
        }
    }

    @Test
    fun hostileCopyIsXmlEscapedLinksRemovedAndFeatureIdsNeverRendered() {
        val hostileProject = ProjectDetailDto(
            id = 99,
            name = """<script>alert("x")</script> & 书架 "A&B" 'C'""",
            description = "测试 https://evil.example.com/inject.png",
            platform = "WEB",
        )
        val hostileBlock = DynamicBlock(
            type = "list",
            title = """F01 <svg onload=alert(1)> & 列表""",
            items = listOf(
                "F02 需求清单 <img src=x onerror=1>",
                "https://evil.example.com/a.png 外链",
                "javascript:alert(1) 链接",
                """A&B < > "引号" '单引号'""",
            ),
            featureIds = listOf("F01", "F02"),
        )
        val page = DynamicPage(
            """F03 <script>title</script> & 首页""",
            "feed",
            listOf(hostileBlock, DynamicBlock("detail", "F04 详情", listOf("F05 说明"))),
        )
        val svg = renderDynamicSvg(hostileProject, blueprintFor("WEB"), page)
        assertTrue(svg.contains("&lt;script&gt;"))
        assertTrue(svg.contains("&amp;"))
        assertFalse(svg.contains("<script", ignoreCase = true))
        assertFalse(svg.contains("<image", ignoreCase = true))
        assertFalse(svg.contains("<foreignObject", ignoreCase = true))
        assertFalse(svg.contains("evil.example.com", ignoreCase = true))
        assertFalse(svg.contains("onload=", ignoreCase = true))
        assertFalse(svg.contains("onerror=", ignoreCase = true))
        assertFalse(svg.contains("href=", ignoreCase = true))
        assertFalse(svg.contains("javascript:", ignoreCase = true))
        assertFalse(svg.contains("F01"))
        assertFalse(svg.contains("F02"))
        assertFalse(svg.contains("F03"))
        assertFalse(svg.contains("F04"))
        assertFalse(svg.contains("F05"))
        assertFalse(svg.contains("需求清单"))
        assertFalse(svg.contains("功能清单"))
        assertWellFormed(svg)
    }

    @Test
    fun longChineseCopyStaysBoundedAndEveryLayoutPassesXmlAndGeometryChecks() {
        val longTitle = "超长中文标题用于验证排版换行截断与容器边界不会溢出".repeat(5)
        val longItems = listOf(
            "这是一段非常长的中文条目内容用于验证列表和画廊卡片不会把文字撑破容器边界".repeat(4),
            "第二项同样很长的说明文字包含标点符号、数字 1234567890 与英文 words without spaces",
            "第三项：保持简洁但字号较大",
            "第四项内容用于填满六个模块时的排版压力测试",
            "第五项继续测试换行与省略号",
            "第六项结束",
        )
        val stressBlocks = listOf(
            DynamicBlock("hero", longTitle, longItems.take(3)),
            DynamicBlock("gallery", longTitle, longItems),
            DynamicBlock("filters", longTitle, longItems.take(4)),
            DynamicBlock("list", longTitle, longItems.take(5)),
            DynamicBlock("stats", longTitle, longItems.take(4)),
            DynamicBlock("chart", longTitle, longItems.take(6)),
        )
        val layouts = listOf("grid", "feed", "sidebar", "split", "detail", "center")
        listOf("WEB", "ANDROID").forEach { platform ->
            val wide = platform == "WEB"
            val width = if (wide) 1200 else 390
            val height = if (wide) 800 else 780
            val blueprint = blueprintFor(platform)
            layouts.forEach { layout ->
                val svg = renderDynamicSvg(
                    project(platform = platform),
                    blueprint,
                    DynamicPage(longTitle, layout, stressBlocks),
                )
                assertWellFormed(svg)
                assertGeometryInsideViewport(svg, width, height, "$platform/$layout")
                assertFalse(
                    "Feature ids must never leak into rendered copy",
                    Regex("""(?i)(?<![A-Za-z0-9])F0[1-9](?![A-Za-z0-9])""").containsMatchIn(svg),
                )
            }
        }

        val mixedMobileBlocks = listOf(
            DynamicBlock("form", longTitle, longItems.take(6)),
            DynamicBlock("player", longTitle, longItems.take(4)),
            DynamicBlock("calendar", longTitle, longItems.take(6)),
            DynamicBlock("detail", longTitle, longItems.take(6)),
            DynamicBlock("action", longTitle, longItems.take(6)),
            DynamicBlock("hero", longTitle, longItems.take(3)),
        )
        listOf("grid", "feed", "sidebar", "split", "detail", "center").forEach { layout ->
            val svg = renderDynamicSvg(
                project(platform = "ANDROID"),
                blueprintFor("ANDROID"),
                DynamicPage(longTitle, layout, mixedMobileBlocks),
            )
            assertWellFormed(svg)
            assertGeometryInsideViewport(svg, 390, 780, "ANDROID/$layout/media")
        }
    }

    private fun assertWellFormed(svg: String) {
        val root = parseXml(svg)
        assertEquals("svg", root.tagName)
    }

    private fun assertGeometryInsideViewport(svg: String, width: Int, height: Int, label: String) {
        val root = parseXml(svg)
        val rects = root.getElementsByTagName("rect")
        for (index in 0 until rects.length) {
            val rect = rects.item(index) as? Element ?: continue
            val x = rect.getAttribute("x").toDoubleOrNull() ?: continue
            val y = rect.getAttribute("y").toDoubleOrNull() ?: continue
            val w = rect.getAttribute("width").toDoubleOrNull() ?: continue
            val h = rect.getAttribute("height").toDoubleOrNull() ?: continue
            assertTrue("$label rect x<0 at $index: $x", x >= -0.6)
            assertTrue("$label rect y<0 at $index: $y", y >= -0.6)
            assertTrue("$label rect exceeds width at $index: ${x + w}", x + w <= width + 1.0)
            assertTrue("$label rect exceeds height at $index: ${y + h}", y + h <= height + 1.0)
        }
        val circles = root.getElementsByTagName("circle")
        for (index in 0 until circles.length) {
            val circle = circles.item(index) as? Element ?: continue
            val cx = circle.getAttribute("cx").toDoubleOrNull() ?: continue
            val cy = circle.getAttribute("cy").toDoubleOrNull() ?: continue
            val r = circle.getAttribute("r").toDoubleOrNull() ?: continue
            assertTrue("$label circle exceeds left at $index", cx - r >= -1.0)
            assertTrue("$label circle exceeds top at $index", cy - r >= -1.0)
            assertTrue("$label circle exceeds right at $index", cx + r <= width + 1.0)
            assertTrue("$label circle exceeds bottom at $index", cy + r <= height + 1.0)
        }
    }

    private fun firstBlockRect(svg: String): List<Double> {
        val root = parseXml(svg)
        val groups = root.getElementsByTagName("g")
        for (index in 0 until groups.length) {
            val group = groups.item(index) as? Element ?: continue
            if (!group.hasAttribute("data-block")) continue
            val children = group.childNodes
            for (childIndex in 0 until children.length) {
                val child = children.item(childIndex) as? Element ?: continue
                if (child.tagName != "rect") continue
                return listOf(
                    child.getAttribute("x").toDouble(),
                    child.getAttribute("y").toDouble(),
                    child.getAttribute("width").toDouble(),
                    child.getAttribute("height").toDouble(),
                )
            }
        }
        error("No block rect found in SVG")
    }

    private fun parseXml(svg: String): Element {
        val factory = DocumentBuilderFactory.newInstance()
        factory.isNamespaceAware = false
        val builder = factory.newDocumentBuilder()
        return builder.parse(ByteArrayInputStream(svg.toByteArray(Charsets.UTF_8))).documentElement
    }

    private fun contrastRatio(first: String, second: String): Double {
        val a = luminance(first)
        val b = luminance(second)
        val lighter = maxOf(a, b)
        val darker = minOf(a, b)
        return (lighter + 0.05) / (darker + 0.05)
    }

    private fun luminance(hex: String): Double {
        val clean = hex.removePrefix("#")
        val value = clean.toInt(16)
        val channels = listOf((value shr 16) and 0xFF, (value shr 8) and 0xFF, value and 0xFF)
        fun linear(channel: Int): Double {
            val s = channel / 255.0
            return if (s <= 0.03928) s / 12.92 else ((s + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * linear(channels[0]) + 0.7152 * linear(channels[1]) + 0.0722 * linear(channels[2])
    }

    private fun template(code: String): LayoutTemplateDto = LayoutTemplateDto(
        id = 1,
        name = "模板 $code",
        platform = "WEB",
        structureCode = code,
        summary = "测试布局",
        bestFor = "测试",
    )

    private fun project(
        platform: String,
        palette: List<String> = emptyList(),
        templateCode: String? = null,
        skill: PageSkillDto? = null,
        name: String = "夜航自习室",
    ): ProjectDetailDto = ProjectDetailDto(
        id = 7,
        name = name,
        description = "离线学习计划与专注记录工具",
        platform = platform,
        durationTag = "COURSE_2W",
        collabMode = "SOLO_AGENTS",
        paletteName = if (palette.isEmpty()) null else "项目色板",
        palette = palette,
        layoutTemplate = templateCode?.let(::template),
        pageSkill = skill,
    )

    private fun blueprintFor(
        platform: String,
        style: VisualStylePreset = VisualDesignPresets.EditorialPaper,
        skill: PageSkillDto = DesignSkillCatalog.materialDesign3Skill(),
    ): VisualDesignBlueprint = buildVisualDesignBlueprint(
        projectName = "静读空间",
        platform = platform,
        description = "离线个人阅读与灵感收藏工具",
        keywords = "阅读、书架、灵感",
        style = style,
        features = listOf(
            VisualFeatureRef("F01", "书架浏览"),
            VisualFeatureRef("F02", "扫码录入"),
            VisualFeatureRef("F03", "阅读统计"),
        ),
        pageSkill = skill,
    )

    private fun sampleBlocks(): List<DynamicBlock> = listOf(
        DynamicBlock("hero", "夜航自习室", listOf("专注此刻", "记录每一次进步")),
        DynamicBlock("gallery", "校园光影", listOf("晨读长廊", "湖畔晚风", "钟楼剪影", "雨后操场", "图书馆窗", "落日天台")),
        DynamicBlock("filters", "分类筛选", listOf("全部", "自习", "阅读", "运动", "音乐")),
        DynamicBlock("list", "今日安排", listOf("高数错题复盘", "英语听力精听", "专业课笔记整理")),
        DynamicBlock("stats", "学习概览", listOf("专注时长 128 分钟", "连续打卡 12 天", "正确率 86%")),
        DynamicBlock("chart", "一周趋势", listOf("周一", "周二", "周三", "周四", "周五", "周六")),
        DynamicBlock("form", "新建自习计划", listOf("计划名称", "开始时间", "专注目标")),
        DynamicBlock("player", "夜航电台", listOf("Side A · 海浪白噪", "Side B · 雨落窗台")),
        DynamicBlock("calendar", "五月日程", listOf("高数模拟考", "英语角", "项目答辩")),
        DynamicBlock("detail", "自习室详情", listOf("安静区 · 三层东侧", "开放至 22:30", "提供插座与台灯")),
        DynamicBlock("action", "开启专注模式", listOf("屏蔽通知", "记录专注时长", "生成复盘摘要")),
    )
}
