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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.ByteArrayInputStream
import javax.xml.parsers.DocumentBuilderFactory

class DynamicEditorialTest {

    private val features = listOf("浏览作品墙", "按主题筛选", "查看作品详情")
    private val styleId = VISUAL_STYLE_EDITORIAL_PAPER

    private val galleryItems = listOf(
        "青石巷口的晨光 · 沈禾",
        "盐田落日 · 顾遥",
        "旧码头薄雾 · 许汀",
        "松林雪线 · 周岚",
    )
    private val filterItems = listOf("街巷", "海岸", "山野", "雪原")

    @Test
    fun wideSidebarGalleryAndFiltersRenderEditorialGalleryWithThemeColorsAndRealCopy() {
        val project = editorialProject()
        val blueprint = blueprintFor("WEB")
        val page = galleryPage()
        val theme = buildDynTheme(project, blueprint)

        // Direct contract: the generic component accepts this exact two-block draft.
        val probeCanvas = DynSvgCanvas(theme)
        probeCanvas.rect(0, 0, 1200, 800, fill = theme.background)
        assertTrue(
            "gallery(3..6)+filters on wide sidebar must be handled by the editorial component",
            dynDrawEditorialGallery(probeCanvas, theme, project, page, blueprint),
        )

        val svg = renderDynamicSvg(project, blueprint, page)
        assertWellFormed(svg)
        assertTrue(svg.contains("width=\"1200\""))
        assertTrue(svg.contains("height=\"800\""))
        assertTrue(svg.contains("data-layout=\"sidebar\""))
        assertTrue(svg.contains("data-platform=\"wide\""))
        assertTrue(svg.contains("data-block=\"gallery\""))
        assertTrue(svg.contains("data-block=\"filters\""))
        assertTrue(svg.contains(page.title))
        assertTrue(svg.contains(page.blocks[0].title))
        assertTrue(svg.contains(page.blocks[1].title))
        galleryItems.forEach { item ->
            assertTrue("Editorial gallery must print real gallery copy: $item", svg.contains(item))
        }
        filterItems.forEach { item ->
            assertTrue("Editorial gallery must print real filter copy: $item", svg.contains(item))
        }

        val roles = dynamicDraftPalette(project, blueprint)
        val usedRoles = roles.count { svg.contains(it, ignoreCase = true) }
        assertTrue("Editorial gallery should paint with theme roles, used=$usedRoles svg=$svg", usedRoles >= 4)
        assertFalse("Editorial branch must skip the legacy sidebar chrome", svg.contains(">导航</text>"))
    }

    @Test
    fun editorialGalleryKeepsVisibleTitlesAuthorsSeparatedAndDrawsSecondNavTab() {
        val project = editorialProject()
        val baseBlueprint = blueprintFor("WEB")
        val page = galleryPage()
        val blueprint = baseBlueprint.copy(
            pages = listOf(
                VisualPageSpec(
                    index = 0,
                    id = "gallery-page",
                    tabLabel = dynamicNavTabLabel(page.title),
                    title = page.title,
                    purpose = "",
                    layoutPattern = baseBlueprint.style.layoutName,
                    featureRefs = baseBlueprint.features,
                    primaryAction = "",
                    interactionFeedback = "",
                    emptyState = "",
                    errorState = "",
                ),
                VisualPageSpec(
                    index = 1,
                    id = "detail-page",
                    tabLabel = "作品详情",
                    title = "作品详情",
                    purpose = "",
                    layoutPattern = baseBlueprint.style.layoutName,
                    featureRefs = baseBlueprint.features,
                    primaryAction = "",
                    interactionFeedback = "",
                    emptyState = "",
                    errorState = "",
                ),
            ),
        )

        val svg = renderDynamicSvg(project, blueprint, page)
        assertWellFormed(svg)
        val root = parseXml(svg)
        val textNodes = root.getElementsByTagName("text")
        val visibleTexts = (0 until textNodes.length).mapNotNull { index ->
            (textNodes.item(index) as? Element)?.textContent
        }
        galleryItems.forEach { item ->
            val parts = item.split(" · ", limit = 2)
            val title = parts[0].trim()
            val author = parts.getOrNull(1)?.trim().orEmpty()
            assertTrue("Visible gallery title node missing: $title", visibleTexts.contains(title))
            assertTrue("Visible author node missing: $author", visibleTexts.contains(author))
            assertFalse(
                "Title and author must stay separated in visible text: $item",
                visibleTexts.any { it.trim() == item },
            )
        }
        val navTabs = dynResolveNavTabs(blueprint, page).first
        assertTrue("Expected at least two resolved nav tabs, got $navTabs", navTabs.size >= 2)
        assertTrue("Second nav tab must be visible: ${navTabs[1]}", visibleTexts.contains(navTabs[1]))

        val groups = root.getElementsByTagName("g")
        val labels = (0 until groups.length).mapNotNull { index ->
            (groups.item(index) as? Element)?.getAttribute("aria-label")?.takeIf { it.isNotBlank() }
        }
        galleryItems.forEach { item ->
            assertTrue("Per-frame aria-label must keep raw entry: $item", labels.contains(item))
        }
    }

    @Test
    fun inapplicableContentOrLayoutFallsBackToLegacyRoute() {
        val project = editorialProject()
        val webBlueprint = blueprintFor("WEB")
        val theme = buildDynTheme(project, webBlueprint)

        val twoImages = galleryPage(items = galleryItems.take(2))
        val sevenImages = galleryPage(items = (1..7).map { "作品第${it}号 · 摄影师" })
        val missingFilters = DynamicPage(
            "作品墙",
            "sidebar",
            listOf(
                DynamicBlock("gallery", "本期作品", galleryItems, listOf("F01")),
                DynamicBlock("list", "拍摄手记", listOf("清晨蹲守", "午后补光"), listOf("F02")),
            ),
        )
        val extraBlock = DynamicPage(
            "作品墙",
            "sidebar",
            galleryPage().blocks + DynamicBlock("list", "拍摄手记", listOf("清晨蹲守"), listOf("F03")),
        )

        listOf(
            "two gallery images" to twoImages,
            "seven gallery images" to sevenImages,
            "gallery without filters" to missingFilters,
            "extra third block" to extraBlock,
        ).forEach { (label, page) ->
            val canvas = DynSvgCanvas(theme)
            canvas.rect(0, 0, 1200, 800, fill = theme.background)
            assertFalse(
                "Editorial component must reject: $label",
                dynDrawEditorialGallery(canvas, theme, project, page, webBlueprint),
            )
            val svg = renderDynamicSvg(project, webBlueprint, page)
            assertWellFormed(svg)
            assertTrue("Legacy wide-sidebar chrome missing for $label", svg.contains(">导航</text>"))
        }

        // Non-sidebar wide layouts never attempt the editorial sidebar gallery; legacy raster/blocks stay.
        val gridProject = project.copy(
            layoutTemplate = LayoutTemplateDto(
                id = 9,
                name = "网格画廊布局",
                platform = "WEB",
                structureCode = "BENTO_GRID",
                summary = "顶部导航网格画廊",
                bestFor = "多作品并排展示",
            ),
        )
        val gridPage = DynamicPage("作品墙", "grid", galleryPage().blocks)
        val gridBlueprint = blueprintFor("WEB")
        val gridSvg = renderDynamicSvg(gridProject, gridBlueprint, gridPage)
        assertWellFormed(gridSvg)
        assertTrue(gridSvg.contains("data-layout=\"grid\""))
        assertTrue(gridSvg.contains("data-block=\"gallery\""))
        assertFalse("Grid layout must keep the legacy top navigation", gridSvg.contains(">导航</text>"))

        // Mobile must keep its original route even when the page looks applicable.
        val mobileProject = project.copy(platform = "ANDROID")
        val mobileBlueprint = blueprintFor("ANDROID")
        val mobileTheme = buildDynTheme(mobileProject, mobileBlueprint)
        val mobileSvg = renderDynamicSvg(mobileProject, mobileBlueprint, galleryPage())
        assertWellFormed(mobileSvg)
        assertTrue(mobileSvg.contains("width=\"390\""))
        assertTrue(mobileSvg.contains("height=\"780\""))
        assertTrue(mobileSvg.contains("data-platform=\"mobile\""))
        assertTrue(mobileSvg.contains("data-nav=\"${mobileTheme.navToken}\""))
        assertTrue(mobileSvg.contains("data-block=\"gallery\""))
        assertTrue(mobileSvg.contains("data-block=\"filters\""))
        galleryItems.forEach { item -> assertTrue(mobileSvg.contains(item)) }
        filterItems.forEach { item -> assertTrue(mobileSvg.contains(item)) }
    }

    @Test
    fun renamingAndRecoloringProjectChangesEditorialOutput() {
        val first = editorialProject(
            name = "青岚影像志",
            palette = listOf("#7A3E2B", "#F4EDE1", "#22303C", "#D7A24C"),
        )
        val second = editorialProject(
            name = "北岸胶片社",
            palette = listOf("#1F5F6B", "#F1F6F5", "#2A1B33", "#E06C5A"),
        )
        val blueprint = blueprintFor("WEB")
        val page = galleryPage()

        val firstSvg = renderDynamicSvg(first, blueprint, page)
        val secondSvg = renderDynamicSvg(second, blueprint, page)
        assertWellFormed(firstSvg)
        assertWellFormed(secondSvg)
        assertNotEquals(firstSvg, secondSvg)

        assertTrue(firstSvg.contains("青岚影像志"))
        assertFalse(firstSvg.contains("北岸胶片社"))
        assertTrue(secondSvg.contains("北岸胶片社"))
        assertFalse(secondSvg.contains("青岚影像志"))

        val firstRoles = dynamicDraftPalette(first, blueprint)
        val secondRoles = dynamicDraftPalette(second, blueprint)
        assertNotEquals(firstRoles[3], secondRoles[3])
        assertTrue(
            "Renamed project must still paint its own accent",
            firstSvg.contains(firstRoles[3], ignoreCase = true) &&
                secondSvg.contains(secondRoles[3], ignoreCase = true),
        )
        assertFalse(
            "Second project accent must not leak into the first rendering",
            firstSvg.contains(secondRoles[3], ignoreCase = true),
        )
        assertFalse(
            "First project accent must not leak into the second rendering",
            secondSvg.contains(firstRoles[3], ignoreCase = true),
        )
    }

    @Test
    fun editorialGalleryEscapesHostileCopyAndNeverLeaksFeatureIds() {
        val hostileProject = editorialProject(
            name = """<script>alert("x")</script> & "松烟" '影像'""",
        )
        val hostilePage = DynamicPage(
            title = """<script>title</script> & 作品墙""",
            layout = "sidebar",
            blocks = listOf(
                DynamicBlock(
                    type = "gallery",
                    title = """本期作品 <svg onload=alert(1)> & 精选""",
                    items = listOf(
                        """晨雾 <img src=x onerror=1> & 湖岸""",
                        """A&B < > "引号" '单引号'""",
                        """盐田落日 · 顾遥""",
                        """松林雪线 · 周岚""",
                    ),
                    featureIds = listOf("F01"),
                ),
                DynamicBlock(
                    type = "filters",
                    title = """题材 <b>筛选</b> & 分类""",
                    items = listOf(
                        """街巷 & 巷口""",
                        """<i>海岸</i>""",
                        """山野 "远景" 分类""",
                        """javascript:alert(1) 雪原""",
                    ),
                    featureIds = listOf("F02"),
                ),
            ),
        )

        val svg = renderDynamicSvg(hostileProject, blueprintFor("WEB"), hostilePage)
        assertWellFormed(svg)
        assertTrue("Angle brackets must be escaped", svg.contains("&lt;"))
        assertTrue("Ampersands must be escaped", svg.contains("&amp;"))
        assertFalse(svg.contains("<script", ignoreCase = true))
        assertFalse(svg.contains("<image", ignoreCase = true))
        assertFalse(svg.contains("<foreignObject", ignoreCase = true))
        assertFalse(svg.contains("onload=", ignoreCase = true))
        assertFalse(svg.contains("onerror=", ignoreCase = true))
        assertFalse(svg.contains("href=", ignoreCase = true))
        assertFalse(svg.contains("javascript:", ignoreCase = true))
        assertFalse(
            "Feature ids must never leak into rendered SVG",
            Regex("""(?<![A-Za-z0-9])F0[1-9](?![A-Za-z0-9])""").containsMatchIn(svg),
        )
    }

    @Test
    fun longTitlesAndRealUserCopyStayBoundedInsideEditorialFrame() {
        val longTitle = "周末城市漫步与旧港夜色摄影作品精选集".repeat(4)
        val realGalleryItems = listOf(
            "苏州河夜跑 · 阿澈",
            "花莲海岸线 · 小满",
            "雨后菜市场 · 季禾",
            "旧城电车 · 白川",
        )
        val realFilterItems = listOf("街拍", "人像", "风光", "35mm 胶片")
        val project = editorialProject(name = "潮汐记录馆")
        val blueprint = blueprintFor("WEB")
        val page = DynamicPage(
            title = longTitle,
            layout = "sidebar",
            blocks = listOf(
                DynamicBlock("gallery", longTitle, realGalleryItems, listOf("F01")),
                DynamicBlock("filters", longTitle, realFilterItems, listOf("F02")),
            ),
        )

        val svg = renderDynamicSvg(project, blueprint, page)
        assertWellFormed(svg)
        assertGeometryInsideViewport(svg, 1200, 800, "editorial-long-title")
        assertTrue(svg.contains("data-block=\"gallery\""))
        assertTrue(svg.contains("data-block=\"filters\""))
        assertTrue("Long title should keep its leading real copy", svg.contains("周末城市漫步"))
        realGalleryItems.forEach { item ->
            assertTrue("Real user gallery text missing: $item", svg.contains(item))
        }
        realFilterItems.forEach { item ->
            assertTrue("Real user filter text missing: $item", svg.contains(item))
        }
        val roles = dynamicDraftPalette(project, blueprint)
        assertTrue(roles.count { svg.contains(it, ignoreCase = true) } >= 4)
    }

    @Test
    fun filtersDefaultToSingleAllChipAndReuseExistingAllLabel() {
        val project = editorialProject()
        val blueprint = blueprintFor("WEB")
        fun filterTexts(items: List<String>): List<String> {
            val page = DynamicPage(
                title = "作品墙 · 光影记",
                layout = "sidebar",
                blocks = listOf(
                    DynamicBlock("gallery", "本期作品", galleryItems, listOf("F01")),
                    DynamicBlock("filters", "题材筛选", items, listOf("F02")),
                ),
            )
            val svg = renderDynamicSvg(project, blueprint, page)
            assertWellFormed(svg)
            val root = parseXml(svg)
            val groups = root.getElementsByTagName("g")
            val filterGroup = (0 until groups.length)
                .mapNotNull { groups.item(it) as? Element }
                .firstOrNull { it.getAttribute("data-block") == "filters" }
            assertTrue("Filters group missing in $svg", filterGroup != null)
            val nodes = filterGroup?.getElementsByTagName("text") ?: return emptyList()
            return (0 until nodes.length).map { (nodes.item(it) as? Element)?.textContent?.trim().orEmpty() }
        }

        val generated = filterTexts(filterItems)
        assertTrue(
            "Filters without an all label must prepend 全部 once and keep every category: $generated",
            generated == listOf("题材筛选", "全部", "街巷", "海岸", "山野", "雪原"),
        )
        val existingAll = filterTexts(listOf("街巷", "全部", "海岸", "山野", "雪原"))
        assertTrue(
            "Existing 全部 must be reused as the single default chip: $existingAll",
            existingAll == listOf("题材筛选", "全部", "街巷", "海岸", "山野", "雪原"),
        )
        val existingEnglishAll = filterTexts(listOf("街巷", "All", "海岸", "山野", "雪原"))
        assertTrue(
            "Existing All must be reused as the single default chip: $existingEnglishAll",
            existingEnglishAll == listOf("题材筛选", "All", "街巷", "海岸", "山野", "雪原"),
        )
    }

    @Test
    fun draftDetailPageRendersEditorialHeroRealInfoAndNumberedNotes() {
        val project = editorialProject()
        val blueprint = blueprintWithPages(listOf("作品墙" to "作品墙", "作品详情" to "作品详情"))
        val page = draftDetailPage()
        val theme = buildDynTheme(project, blueprint)

        val probe = DynSvgCanvas(theme)
        probe.rect(0, 0, 1200, 800, fill = theme.background)
        assertTrue(
            "detail(>=2 items)+list on an artwork page must be handled by the editorial component",
            dynDrawEditorialGallery(probe, theme, project, page, blueprint),
        )

        val svg = renderDynamicSvg(project, blueprint, page)
        assertWellFormed(svg)
        assertGeometryInsideViewport(svg, 1200, 800, "editorial-detail-draft")
        assertTrue(svg.contains("width=\"1200\""))
        assertTrue(svg.contains("height=\"800\""))
        assertTrue(svg.contains("data-platform=\"wide\""))
        assertTrue(svg.contains("data-block=\"detail\""))
        assertTrue(svg.contains("data-block=\"list\""))
        assertFalse("Editorial detail must skip the legacy sidebar chrome", svg.contains(">导航</text>"))

        val root = parseXml(svg)
        val texts = visibleTexts(root)
        listOf(
            "作品大图", "拍摄手记",
            "晨雾西湖", "林屿", "杭州西湖", "2024年11月",
            "凌晨四点抵达北山街", "等待湖面起雾", "长焦压缩远山层次",
            "01", "02", "03",
        ).forEach { copy ->
            assertTrue("Editorial detail must print real copy: $copy", texts.contains(copy))
        }
        assertFalse(
            "Title and author must stay separated from the raw <title> · <author> string",
            texts.contains("晨雾西湖 · 林屿"),
        )
        assertFalse("Raw gallery-style item text must not be printed for notes", texts.contains("凌晨四点抵达北山街 ·"))

        val navTabs = dynResolveNavTabs(blueprint, page).first
        assertTrue("Expected at least two resolved nav tabs, got $navTabs", navTabs.size >= 2)
        assertTrue("First nav tab must stay visible: ${navTabs[0]}", texts.contains(navTabs[0]))
        assertTrue("Second nav tab must stay visible: ${navTabs[1]}", texts.contains(navTabs[1]))
        val detailTab = textElements(root).firstOrNull { it.textContent == navTabs[1] }
        assertNotNull("Active detail nav tab node missing", detailTab)
        assertEquals("Active detail nav tab must be highlighted", "700", detailTab?.getAttribute("font-weight"))

        val listGroup = blockGroup(root, "list")
        assertNotNull("List block group missing", listGroup)
        val listRects = listGroup?.getElementsByTagName("rect")?.length ?: -1
        assertEquals("Notes list must not draw thumbnails or decorative frames", 0, listRects)
    }

    @Test
    fun answerStyleDetailStripsFieldPrefixesAndDrawsRelatedArtworkThumbnails() {
        val project = editorialProject(name = "候鸟栖境影像馆")
        val blueprint = blueprintWithPages(listOf("自然画作" to "自然画作", "作品详情" to "作品详情"))
        val page = answerDetailPage()
        val theme = buildDynTheme(project, blueprint)

        val probe = DynSvgCanvas(theme)
        probe.rect(0, 0, 1200, 800, fill = theme.background)
        assertTrue(dynDrawEditorialGallery(probe, theme, project, page, blueprint))

        val svg = renderDynamicSvg(project, blueprint, page)
        assertWellFormed(svg)
        assertGeometryInsideViewport(svg, 1200, 800, "editorial-detail-answer")
        assertTrue(svg.contains("data-block=\"detail\""))
        assertTrue(svg.contains("data-block=\"list\""))
        assertFalse(svg.contains(">导航</text>"))

        val root = parseXml(svg)
        val texts = visibleTexts(root)
        listOf(
            "画作信息", "其他画作",
            "霜苇渡鹤", "林栖", "地点", "鄱阳湖湿地", "主题", "芦苇湿地",
            "潮隙礁痕", "周屿", "雪脊归鸿", "沈岚", "雾汀鹭影", "顾蘅", "暮泽雁阵", "许澜",
        ).forEach { copy ->
            assertTrue("Editorial detail must print real copy: $copy", texts.contains(copy))
        }
        assertFalse("题名 prefix must be stripped from the visible title", texts.contains("题名：霜苇渡鹤"))
        assertFalse("作者 prefix must be stripped from the visible author", texts.contains("作者：林栖"))
        assertFalse("Raw related work must stay split into title and author", texts.contains("潮隙礁痕 · 周屿"))

        val relatedLabels = groupLabels(root)
        answerDetailPage().blocks[1].items.forEach { item ->
            assertTrue("Related artwork thumbnail must keep raw aria-label: $item", relatedLabels.contains(item))
        }
        val navTabs = dynResolveNavTabs(blueprint, page).first
        assertTrue(texts.contains(navTabs[0]))
        val detailTab = textElements(root).firstOrNull { it.textContent == navTabs[1] }
        assertNotNull(detailTab)
        assertEquals("700", detailTab?.getAttribute("font-weight"))

        val listGroup = blockGroup(root, "list")
        assertNotNull(listGroup)
        val listRects = listGroup?.getElementsByTagName("rect")?.length ?: 0
        assertTrue("Related artwork list should draw real thumbnails, rects=$listRects", listRects >= 4)
    }

    @Test
    fun detailHeroArtworkMatchesGalleryArtworkForSameTitleAndAuthor() {
        val project = editorialProject()
        val blueprint = blueprintWithPages(listOf("作品墙" to "作品墙", "作品详情" to "作品详情"))
        val detailSvg = renderDynamicSvg(project, blueprint, draftDetailPage())
        assertWellFormed(detailSvg)
        val detailFingerprint = artworkFingerprint(detailSvg, "晨雾西湖 · 林屿")
        assertTrue("Detail hero artwork must contain drawing elements", detailFingerprint.isNotBlank())

        val matchingGallery = renderDynamicSvg(
            project,
            blueprint,
            galleryPage(items = listOf("晨雾西湖 · 林屿", "盐田落日 · 顾遥", "旧码头薄雾 · 许汀")),
        )
        assertWellFormed(matchingGallery)
        assertEquals(
            "Detail hero must reuse the exact gallery artwork for the same title and author",
            artworkFingerprint(matchingGallery, "晨雾西湖 · 林屿"),
            detailFingerprint,
        )

        val wrongAuthorGallery = renderDynamicSvg(
            project,
            blueprint,
            galleryPage(items = listOf("晨雾西湖 · 周岚", "盐田落日 · 顾遥", "旧码头薄雾 · 许汀")),
        )
        assertWellFormed(wrongAuthorGallery)
        assertNotEquals(
            "Detail hero must not redraw the artwork with a mismatched author seed",
            artworkFingerprint(wrongAuthorGallery, "晨雾西湖 · 周岚"),
            detailFingerprint,
        )
    }

    @Test
    fun nonArtOrMobileDetailPagesStayOnLegacyRoute() {
        val project = editorialProject()
        val webBlueprint = blueprintWithPages(listOf("作品墙" to "作品墙", "作品详情" to "作品详情"))
        val theme = buildDynTheme(project, webBlueprint)

        val businessBlueprint = blueprintWithPages(listOf("客户管理" to "客户管理", "订单详情" to "订单详情"))
        val businessPage = DynamicPage(
            title = "订单详情",
            layout = "sidebar",
            blocks = listOf(
                DynamicBlock("detail", "订单信息", listOf("订单编号：A-1024", "客户：张三", "金额：128.00"), listOf("F03")),
                DynamicBlock("list", "处理记录", listOf("已创建", "待发货", "已签收"), listOf("F03")),
            ),
        )
        val singleItemPage = DynamicPage(
            title = "作品详情",
            layout = "sidebar",
            blocks = listOf(
                DynamicBlock("detail", "作品大图", listOf("晨雾西湖"), listOf("F03")),
                DynamicBlock("list", "拍摄手记", listOf("等待湖面起雾", "长焦压缩远山层次"), listOf("F03")),
            ),
        )
        listOf(
            "business order detail" to (businessPage to businessBlueprint),
            "art detail with one item" to (singleItemPage to webBlueprint),
        ).forEach { (label, pair) ->
            val (page, blueprint) = pair
            val canvas = DynSvgCanvas(theme)
            canvas.rect(0, 0, 1200, 800, fill = theme.background)
            assertFalse(
                "Editorial component must reject: $label",
                dynDrawEditorialGallery(canvas, theme, project, page, blueprint),
            )
            val svg = renderDynamicSvg(project, blueprint, page)
            assertWellFormed(svg)
            assertTrue("Legacy wide-sidebar chrome missing for $label", svg.contains(">导航</text>"))
        }

        val mobileProject = project.copy(platform = "ANDROID")
        val mobileBlueprint = blueprintFor("ANDROID")
        val mobileTheme = buildDynTheme(mobileProject, mobileBlueprint)
        val mobileSvg = renderDynamicSvg(mobileProject, mobileBlueprint, draftDetailPage())
        assertWellFormed(mobileSvg)
        assertTrue(mobileSvg.contains("width=\"390\""))
        assertTrue(mobileSvg.contains("height=\"780\""))
        assertTrue(mobileSvg.contains("data-platform=\"mobile\""))
        assertTrue(mobileSvg.contains("data-nav=\"${mobileTheme.navToken}\""))
        assertFalse(mobileSvg.contains("width=\"1200\""))
    }

    @Test
    fun editorialDetailEscapesHostileCopyAndNeverLeaksFeatureIds() {
        val project = editorialProject()
        val blueprint = blueprintWithPages(listOf("作品墙" to "作品墙", "作品详情" to "作品详情"))
        val page = DynamicPage(
            title = "作品详情",
            layout = "sidebar",
            blocks = listOf(
                DynamicBlock(
                    type = "detail",
                    title = """画作信息 <svg onload=alert(1)> & 精选""",
                    items = listOf(
                        """题名：霜苇 <img src=x onerror=1> & 渡鹤""",
                        """作者：林栖 <script>alert("x")</script>""",
                        """地点：<foreignObject>鄱阳湖</foreignObject>""",
                        """主题：javascript:alert(1) & 湿地""",
                    ),
                    featureIds = listOf("F03"),
                ),
                DynamicBlock(
                    type = "list",
                    title = """拍摄手记 <b>记录</b>""",
                    items = listOf(
                        """凌晨 <a href="https://evil.example">四点</a> 抵达""",
                        """等待 "湖面" 起雾 & 补光""",
                        """长焦 '压缩' 远山""",
                    ),
                    featureIds = listOf("F03"),
                ),
            ),
        )
        val svg = renderDynamicSvg(project, blueprint, page)
        assertWellFormed(svg)
        assertTrue(svg.contains("data-block=\"detail\""))
        assertTrue(svg.contains("data-block=\"list\""))
        assertTrue("Angle brackets must be escaped", svg.contains("&lt;"))
        assertTrue("Ampersands must be escaped", svg.contains("&amp;"))
        assertFalse(svg.contains("<script", ignoreCase = true))
        assertFalse(svg.contains("<image", ignoreCase = true))
        assertFalse(svg.contains("<foreignObject", ignoreCase = true))
        assertFalse(svg.contains("onload=", ignoreCase = true))
        assertFalse(svg.contains("onerror=", ignoreCase = true))
        assertFalse(svg.contains("href=", ignoreCase = true))
        assertFalse(svg.contains("javascript:", ignoreCase = true))
        assertFalse(
            "Feature ids must never leak into rendered SVG",
            Regex("""(?<![A-Za-z0-9])F0[1-9](?![A-Za-z0-9])""").containsMatchIn(svg),
        )
    }

    private fun draftDetailPage(): DynamicPage = DynamicPage(
        title = "作品详情",
        layout = "sidebar",
        blocks = listOf(
            DynamicBlock(
                type = "detail",
                title = "作品大图",
                items = listOf("晨雾西湖", "林屿", "杭州西湖", "2024年11月"),
                featureIds = listOf("F03"),
            ),
            DynamicBlock(
                type = "list",
                title = "拍摄手记",
                items = listOf("凌晨四点抵达北山街", "等待湖面起雾", "长焦压缩远山层次"),
                featureIds = listOf("F03"),
            ),
        ),
    )

    private fun answerDetailPage(): DynamicPage = DynamicPage(
        title = "作品详情",
        layout = "sidebar",
        blocks = listOf(
            DynamicBlock(
                type = "detail",
                title = "画作信息",
                items = listOf("题名：霜苇渡鹤", "作者：林栖", "地点：鄱阳湖湿地", "主题：芦苇湿地"),
                featureIds = listOf("F03"),
            ),
            DynamicBlock(
                type = "list",
                title = "其他画作",
                items = listOf("潮隙礁痕 · 周屿", "雪脊归鸿 · 沈岚", "雾汀鹭影 · 顾蘅", "暮泽雁阵 · 许澜"),
                featureIds = listOf("F01"),
            ),
        ),
    )

    private fun blueprintWithPages(pages: List<Pair<String, String>>): VisualDesignBlueprint {
        val base = blueprintFor("WEB")
        return base.copy(
            pages = pages.mapIndexed { index, (tabLabel, title) ->
                VisualPageSpec(
                    index = index,
                    id = if (index == 0) "gallery-page" else "detail-page",
                    tabLabel = tabLabel,
                    title = title,
                    purpose = "",
                    layoutPattern = base.style.layoutName,
                    featureRefs = base.features,
                    primaryAction = "",
                    interactionFeedback = "",
                    emptyState = "",
                    errorState = "",
                )
            },
        )
    }

    private fun visibleTexts(root: Element): List<String> =
        textElements(root).map { it.textContent.orEmpty() }

    private fun textElements(root: Element): List<Element> {
        val nodes = root.getElementsByTagName("text")
        return (0 until nodes.length).mapNotNull { nodes.item(it) as? Element }
    }

    private fun groupLabels(root: Element): List<String> {
        val groups = root.getElementsByTagName("g")
        return (0 until groups.length).mapNotNull { index ->
            (groups.item(index) as? Element)?.getAttribute("aria-label")?.takeIf { it.isNotBlank() }
        }
    }

    private fun blockGroup(root: Element, block: String): Element? {
        val groups = root.getElementsByTagName("g")
        return (0 until groups.length)
            .mapNotNull { groups.item(it) as? Element }
            .firstOrNull { it.getAttribute("data-block") == block }
    }

    private val artworkDrawingTags = setOf("path", "rect", "circle", "line", "ellipse", "polygon", "polyline")

    private fun artworkFingerprint(svg: String, ariaLabel: String): String {
        val root = parseXml(svg)
        val groups = root.getElementsByTagName("g")
        val group = (0 until groups.length)
            .mapNotNull { groups.item(it) as? Element }
            .firstOrNull { it.getAttribute("aria-label") == ariaLabel }
        assertNotNull("Artwork group missing for label: $ariaLabel", group)
        val nodes = group?.getElementsByTagName("*") ?: return ""
        val builder = StringBuilder()
        var frameX: Int? = null
        var frameW: Int? = null
        var sunCx: Int? = null
        for (index in 0 until nodes.length) {
            val element = nodes.item(index) as? Element ?: continue
            val tag = element.tagName.lowercase()
            if (tag !in artworkDrawingTags) continue
            builder.append(tag).append('|')
                .append(element.getAttribute("fill")).append('|')
                .append(element.getAttribute("fill-opacity")).append('|')
                .append(element.getAttribute("stroke")).append('|')
                .append(element.getAttribute("stroke-opacity")).append('|')
                .append(element.getAttribute("stroke-width")).append(';')
            if (tag == "rect" && element.getAttribute("fill") == "none" && element.getAttribute("stroke").isNotBlank()) {
                frameX = element.getAttribute("x").toIntOrNull()
                frameW = element.getAttribute("width").toIntOrNull()
            }
            if (tag == "circle" && sunCx == null) {
                sunCx = element.getAttribute("cx").toIntOrNull()
            }
        }
        val fx = frameX
        val fw = frameW
        val scx = sunCx
        if (fx != null && fw != null && fw > 0 && scx != null) {
            val ratio = (scx - fx).toDouble() / fw
            val offsets = (0..6).map { 0.74 + (it - 3) * 0.011 }
            val nearest = offsets.indices.minByOrNull { Math.abs(offsets[it] - ratio) } ?: 0
            builder.append("sunOffset=").append(nearest).append(';')
        }
        return builder.toString()
    }

    private fun galleryPage(items: List<String> = galleryItems): DynamicPage = DynamicPage(
        title = "作品墙 · 光影记",
        layout = "sidebar",
        blocks = listOf(
            DynamicBlock(
                type = "gallery",
                title = "本期作品",
                items = items,
                featureIds = listOf("F01"),
            ),
            DynamicBlock(
                type = "filters",
                title = "题材筛选",
                items = filterItems,
                featureIds = listOf("F02"),
            ),
        ),
    )

    private fun editorialProject(
        name: String = "山海光影馆",
        platform: String = "WEB",
        palette: List<String> = listOf("#7A3E2B", "#F4EDE1", "#22303C", "#D7A24C"),
    ): ProjectDetailDto = ProjectDetailDto(
        id = 943,
        name = name,
        description = "面向本地摄影爱好者的作品展示与题材筛选站点",
        platform = platform,
        durationTag = "COURSE_2W",
        collabMode = "SOLO_AGENTS",
        paletteName = "山茶暮色",
        palette = palette,
        layoutTemplate = LayoutTemplateDto(
            id = 17,
            name = "画册画廊侧栏布局",
            platform = platform,
            structureCode = "SIDEBAR_DASHBOARD",
            summary = "左侧分类侧栏搭配作品墙与照片详情",
            bestFor = "摄影作品展示与分类检索",
        ),
        pageSkill = DesignSkillCatalog.materialDesign3Skill(),
    )

    private fun blueprintFor(
        platform: String,
        style: VisualStylePreset = findVisualStyle(styleId) ?: VisualDesignPresets.EditorialPaper,
        skill: PageSkillDto = DesignSkillCatalog.materialDesign3Skill(),
    ): VisualDesignBlueprint = buildVisualDesignBlueprint(
        projectName = "光影记事本",
        platform = platform,
        description = "记录城市光影与日常摄影作品",
        keywords = "摄影、作品墙、题材筛选",
        style = style,
        features = features.mapIndexed { index, title ->
            VisualFeatureRef("F" + (index + 1).toString().padStart(2, '0'), title)
        },
        pageSkill = skill,
    )

    private fun assertWellFormed(svg: String) {
        val root = parseXml(svg)
        assertTrue(svg.trimStart().startsWith("<svg "))
        assertTrue(svg.trimEnd().endsWith("</svg>"))
        assertTrue(root.tagName == "svg")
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

    private fun parseXml(svg: String): Element {
        val factory = DocumentBuilderFactory.newInstance()
        factory.isNamespaceAware = false
        val builder = factory.newDocumentBuilder()
        return builder.parse(ByteArrayInputStream(svg.toByteArray(Charsets.UTF_8))).documentElement
    }
}
