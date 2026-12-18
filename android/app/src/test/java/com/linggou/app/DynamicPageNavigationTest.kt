package com.linggou.app.feature.project

import com.linggou.app.core.network.DynamicBlock
import com.linggou.app.core.network.DynamicDraft
import com.linggou.app.core.network.DynamicPage
import com.linggou.app.core.network.ProjectDetailDto
import com.linggou.app.core.network.encodeDynamicDraft
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DynamicPageNavigationTest {

    private val features = listOf("作品上传", "分类筛选", "照片详情")
    private val featureRefs = listOf(
        VisualFeatureRef("F01", "作品上传"),
        VisualFeatureRef("F02", "分类筛选"),
        VisualFeatureRef("F03", "照片详情"),
    )
    private val titles = listOf(
        "作品墙 · 光影集",
        "照片详情 · 晨雾西湖",
        "播放主页 · 夜航电台",
        "专辑与歌单 · 深夜通勤",
        "我的收藏夹 · 精选",
        "超出上限的页面",
    )

    private fun sampleProject(platform: String = "WEB"): ProjectDetailDto = ProjectDetailDto(
        id = 811,
        name = "光影集摄影作品站",
        description = "面向校园摄影爱好者的作品展示与分类检索网站",
        platform = platform,
        palette = listOf("#1B1D24", "#F4EFE8", "#E8A24B"),
    )

    private fun baseBlueprint() = buildVisualDesignBlueprint(
        projectName = "光影集摄影作品站",
        platform = "WEB",
        description = "面向校园摄影爱好者的作品展示与分类检索网站",
        keywords = "",
        style = VisualDesignPresets.EditorialPaper,
        features = featureRefs,
    )

    private fun page(index: Int, title: String): DynamicPage = DynamicPage(
        title = title,
        layout = "grid",
        blocks = listOf(
            DynamicBlock(
                type = "hero",
                title = "页面区块 ${index + 1} 主区",
                items = listOf("示例内容 ${index + 1}-1"),
                featureIds = listOf(dynamicPackFeatureId(index % features.size)),
            ),
            DynamicBlock(
                type = "list",
                title = "页面区块 ${index + 1} 次区",
                items = listOf("示例内容 ${index + 1}-2"),
                featureIds = listOf(dynamicPackFeatureId((index + 1) % features.size)),
            ),
        ),
    )

    private fun draftWith(titles: List<String>): DynamicDraft = DynamicDraft(
        pages = titles.mapIndexed { index, title -> page(index, title) },
    )

    @Test
    fun aspectRatioMatchesRendererForMobileAndDesktopPlatforms() {
        val wide = 1200f / 800f
        val mobile = 390f / 780f
        listOf("WEB", "DESKTOP", "JAVA", "WINDOWS", "MAC", " web ", "UNKNOWN").forEach { platform ->
            assertEquals("$platform should be wide", wide, dynamicDraftAspectRatio(platform), 0.0001f)
        }
        listOf("ANDROID", "IOS", "IPHONE", "IPAD", "MOBILE", "HARMONY", "HARMONYOS", "APP", " android ").forEach { platform ->
            assertEquals("$platform should be mobile", mobile, dynamicDraftAspectRatio(platform), 0.0001f)
        }

        val draft = draftWith(titles.take(1))
        val blueprint = adaptDynamicBlueprintPages(baseBlueprint(), draft)
        val javaSvg = renderDynamicSvg(sampleProject("JAVA"), blueprint, draft.pages[0])
        val androidSvg = renderDynamicSvg(sampleProject("ANDROID"), blueprint, draft.pages[0])
        assertTrue(javaSvg.contains("data-size=\"1200x800\""))
        assertTrue(androidSvg.contains("data-size=\"390x780\""))
    }

    @Test
    fun layoutDisplayNamesAvoidEnglishTechnicalParentheses() {
        val displayNames = listOf("grid", "feed", "sidebar", "split", "detail", "center").map(::dynamicDraftLayoutDisplayName)
        assertEquals(listOf("网格", "信息流", "侧栏", "分栏", "详情", "居中"), displayNames)
        displayNames.forEach { name ->
            assertFalse(name.contains("("))
            assertFalse(name.contains("（"))
        }
    }

    @Test
    fun adaptsOneToFivePagesWithAiTitlesShortTabsAndActiveIndex() {
        for (count in 1..5) {
            val selected = titles.take(count)
            val draft = draftWith(selected)
            val adapted = adaptDynamicBlueprintPages(baseBlueprint(), draft)

            assertEquals(count, adapted.pages.size)
            val expectedTabs = adapted.pages.map { it.tabLabel }
            assertEquals(count, expectedTabs.size)
            selected.forEachIndexed { index, title ->
                val spec = adapted.pages[index]
                assertEquals(title, spec.title)
                assertEquals(index, spec.index)
                assertTrue("tab must not be blank", spec.tabLabel.isNotBlank())
                assertTrue("tab must stay short: ${spec.tabLabel}", spec.tabLabel.length <= 4)
                assertFalse(spec.tabLabel == "首页" || spec.tabLabel == "操作" || spec.tabLabel == "检索")

                val (navTabs, active) = dynResolveNavTabs(adapted, draft.pages[index])
                assertEquals("page $index should show all tabs", expectedTabs, navTabs)
                assertEquals("page $index should be active", index, active)
            }
        }
    }

    @Test
    fun exactFullTitleWinsOverSharedShortTabLabel() {
        val draft = draftWith(listOf("作品墙 · 光影集", "作品墙 · 城市漫步"))
        val adapted = adaptDynamicBlueprintPages(baseBlueprint(), draft)
        assertEquals(2, adapted.pages.size)
        assertEquals("作品墙", adapted.pages[0].tabLabel)
        assertEquals("作品墙", adapted.pages[1].tabLabel)

        val (_, firstActive) = dynResolveNavTabs(adapted, draft.pages[0])
        val (_, secondActive) = dynResolveNavTabs(adapted, draft.pages[1])
        assertEquals(0, firstActive)
        assertEquals(1, secondActive)
    }

    @Test
    fun capsNavigationAtFivePagesAndNeverFallsBackToStaticLabels() {
        val sixPageDraft = draftWith(titles)
        val adapted = adaptDynamicBlueprintPages(baseBlueprint(), sixPageDraft)
        assertEquals(5, adapted.pages.size)
        assertEquals(titles.take(5), adapted.pages.map { it.title })

        val (adaptedTabs, _) = dynResolveNavTabs(adapted, sixPageDraft.pages.first())
        assertEquals(5, adaptedTabs.size)

        val unadaptedTabs = dynResolveNavTabs(baseBlueprint(), page(0, "作品墙 · 光影集"))
        assertEquals(listOf("作品墙"), unadaptedTabs.first)
        assertEquals(0, unadaptedTabs.second)
        assertFalse(unadaptedTabs.first.any { it == "首页" || it == "操作" || it == "检索" || it == "发现" || it == "我的" })
    }

    @Test
    fun dynamicPackBlueprintIsAdaptedAndRendersAiNavigation() {
        val project = sampleProject("WEB")
        val draft = draftWith(titles.take(2))
        val notes = PlanNotes(
            features = features.joinToString("\n"),
            visualStyleId = VISUAL_STYLE_EDITORIAL_PAPER,
            dynamicDraftJson = encodeDynamicDraft(draft),
            dynamicDraftKey = dynamicDraftKey(project, features, VISUAL_STYLE_EDITORIAL_PAPER),
        )
        val design = resolveDynamicPackDesign(project, features, notes)
        assertNotNull(design)
        val resolved = requireNotNull(design)

        assertEquals(titles.take(2), resolved.blueprint.pages.map { it.title })
        assertEquals(listOf("作品墙", "照片详情"), resolved.blueprint.pages.map { it.tabLabel })
        draft.pages.forEachIndexed { index, dynamicPage ->
            val (_, active) = dynResolveNavTabs(resolved.blueprint, dynamicPage)
            assertEquals(index, active)
            val svg = renderDynamicSvg(project, resolved.blueprint, dynamicPage)
            assertFalse(svg.contains(">首页<"))
            assertFalse(svg.contains(">操作<"))
            assertFalse(svg.contains(">检索<"))
        }
    }
}
