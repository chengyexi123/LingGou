package com.linggou.app.feature.project

import com.linggou.app.core.local.DesignSkillCatalog
import com.linggou.app.core.network.PageSkillDto
import com.linggou.app.core.network.ProjectDetailDto
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VisualSkillTest {

    private val bookshelfFeatures = listOf(
        VisualFeatureRef("F01", "按书名保存书籍"),
        VisualFeatureRef("F02", "按书名检索书籍"),
    )

    @Test
    fun sameBookshelfAndSamePresetProduceDistinctMaterialAndStringersBlueprintsAndExportsAcrossAllThreePresets() {
        val materialSkill = DesignSkillCatalog.materialDesign3Skill()
        val stringersSkill = DesignSkillCatalog.stringersIosSkill()

        VisualDesignPresets.all.forEach { preset ->
            val m3 = buildVisualDesignBlueprint(
                projectName = "静读小书架",
                platform = "ANDROID",
                description = "离线个人藏书书架",
                keywords = "书架、阅读",
                style = preset,
                features = bookshelfFeatures,
                pageSkill = materialSkill,
            )
            val ios = buildVisualDesignBlueprint(
                projectName = "静读小书架",
                platform = "ANDROID",
                description = "离线个人藏书书架",
                keywords = "书架、阅读",
                style = preset,
                features = bookshelfFeatures,
                pageSkill = stringersSkill,
            )

            // Same preset id/name, domain, and bookshelf items are preserved; Material resolves M3 Expressive theme while iOS keeps raw preset
            assertEquals(preset.id, m3.style.id)
            assertEquals(preset.id, ios.style.id)
            assertEquals(preset.name, m3.style.name)
            assertEquals(preset.name, ios.style.name)
            assertNotEquals("Material must resolve its own M3 Expressive palette instead of raw preset colors", preset.colors, m3.style.colors)
            assertEquals("iOS keeps original preset palette", preset.colors, ios.style.colors)
            assertEquals(VisualFontKind.SANS, m3.style.typography.fontKind)
            assertEquals("sans-serif", m3.style.typography.fontFamily)
            assertEquals("iOS keeps original preset typography", preset.typography, ios.style.typography)
            assertEquals(VisualDomain.BOOKSHELF, m3.domain)
            assertEquals(VisualDomain.BOOKSHELF, ios.domain)
            assertEquals(m3.preview.books, ios.preview.books)
            assertEquals(VisualResultMode.SEARCH, m3.preview.resultMode)
            assertEquals(VisualResultMode.SEARCH, ios.preview.resultMode)

            // Distinct Skill component chrome, radius, spacing, navigation & action placement
            assertEquals(VisualSkillKind.MATERIAL_3, m3.skill.kind)
            assertEquals(VisualSkillKind.STRINGERS_IOS, ios.skill.kind)
            assertEquals(VisualNavigationChrome.M3_BOTTOM_INDICATOR_BAR, m3.skill.navigationChrome)
            assertEquals(VisualNavigationChrome.IOS_FLOATING_GLASS_SEGMENT, ios.skill.navigationChrome)
            assertEquals(VisualButtonChrome.M3_FILLED_ROUNDED_RECT, m3.skill.buttonChrome)
            assertEquals(VisualButtonChrome.IOS_GLASS_CAPSULE, ios.skill.buttonChrome)
            assertEquals(VisualInputChrome.M3_OUTLINED_FIELD, m3.skill.inputChrome)
            assertEquals(VisualInputChrome.IOS_FROSTED_INSET_FIELD, ios.skill.inputChrome)
            assertEquals(VisualSurfaceTreatment.M3_TONAL_SURFACE, m3.skill.surfaceTreatment)
            assertEquals(VisualSurfaceTreatment.IOS_LIQUID_GLASS_CHROME, ios.skill.surfaceTreatment)

            assertNotEquals("Radius must differ for ${preset.id}", m3.effectiveRadius, ios.effectiveRadius)
            assertTrue(m3.effectiveRadius.buttonDp < ios.effectiveRadius.buttonDp)
            assertTrue(m3.effectiveRadius.inputDp < ios.effectiveRadius.inputDp)
            assertTrue(m3.effectiveRadius.cardDp < ios.effectiveRadius.cardDp)
            assertTrue(m3.effectiveRadius.chipDp < ios.effectiveRadius.chipDp)

            assertNotEquals("Spacing must differ for ${preset.id}", m3.effectiveSpacing, ios.effectiveSpacing)
            assertTrue(m3.effectiveSpacing.pageHorizontalDp < ios.effectiveSpacing.pageHorizontalDp)
            assertTrue(m3.effectiveSpacing.sectionGapDp < ios.effectiveSpacing.sectionGapDp)
            assertTrue(m3.effectiveSpacing.itemGapDp < ios.effectiveSpacing.itemGapDp)
            assertTrue(m3.effectiveSpacing.cardPaddingDp < ios.effectiveSpacing.cardPaddingDp)

            assertNotEquals(m3.effectiveNavigationStyle, ios.effectiveNavigationStyle)
            assertNotEquals(m3.effectiveActionPlacement, ios.effectiveActionPlacement)

            // Exported tokens.json reflects resolved Material palette/font vs preserved iOS palette/font
            val m3Tokens = Json.parseToJsonElement(buildDesignTokensJson(m3)).jsonObject
            val iosTokens = Json.parseToJsonElement(buildDesignTokensJson(ios)).jsonObject

            assertEquals(preset.id, m3Tokens["styleId"]?.jsonPrimitive?.content)
            assertEquals(preset.id, iosTokens["styleId"]?.jsonPrimitive?.content)
            assertEquals(
                m3.style.colors.background,
                m3Tokens["colors"]?.jsonObject?.get("background")?.jsonPrimitive?.content,
            )
            assertEquals(
                m3.style.colors.accent,
                m3Tokens["colors"]?.jsonObject?.get("accent")?.jsonPrimitive?.content,
            )
            assertEquals(
                preset.colors.background,
                iosTokens["colors"]?.jsonObject?.get("background")?.jsonPrimitive?.content,
            )
            assertEquals(
                preset.colors.accent,
                iosTokens["colors"]?.jsonObject?.get("accent")?.jsonPrimitive?.content,
            )
            assertNotEquals(
                m3Tokens["colors"]?.jsonObject?.get("background")?.jsonPrimitive?.content,
                iosTokens["colors"]?.jsonObject?.get("background")?.jsonPrimitive?.content,
            )
            assertNotEquals(
                m3Tokens["colors"]?.jsonObject?.get("accent")?.jsonPrimitive?.content,
                iosTokens["colors"]?.jsonObject?.get("accent")?.jsonPrimitive?.content,
            )
            assertEquals(
                "sans-serif",
                m3Tokens["typography"]?.jsonObject?.get("fontFamily")?.jsonPrimitive?.content,
            )
            assertEquals(
                preset.typography.fontFamily,
                iosTokens["typography"]?.jsonObject?.get("fontFamily")?.jsonPrimitive?.content,
            )

            val m3SkillObj = m3Tokens.getValue("skill").jsonObject
            val iosSkillObj = iosTokens.getValue("skill").jsonObject
            assertEquals(DesignSkillCatalog.MATERIAL_3_SLUG, m3SkillObj["kind"]?.jsonPrimitive?.content)
            assertEquals(DesignSkillCatalog.STRINGERS_IOS_SLUG, iosSkillObj["kind"]?.jsonPrimitive?.content)
            assertEquals("m3-bottom-indicator-bar", m3SkillObj["navigationChrome"]?.jsonPrimitive?.content)
            assertEquals("ios-floating-glass-segment", iosSkillObj["navigationChrome"]?.jsonPrimitive?.content)
            assertEquals("m3-filled-rounded-rect", m3SkillObj["buttonChrome"]?.jsonPrimitive?.content)
            assertEquals("ios-glass-capsule", iosSkillObj["buttonChrome"]?.jsonPrimitive?.content)
            assertEquals("m3-outlined-field", m3SkillObj["inputChrome"]?.jsonPrimitive?.content)
            assertEquals("ios-frosted-inset-field", iosSkillObj["inputChrome"]?.jsonPrimitive?.content)
            assertTrue(m3SkillObj["isBuiltIn"]?.jsonPrimitive?.boolean == true)
            assertTrue(iosSkillObj["isBuiltIn"]?.jsonPrimitive?.boolean == true)

            assertNotEquals(
                m3Tokens.getValue("radius").jsonObject["buttonDp"]?.jsonPrimitive?.int,
                iosTokens.getValue("radius").jsonObject["buttonDp"]?.jsonPrimitive?.int,
            )
            assertNotEquals(
                m3Tokens.getValue("radius").jsonObject["inputDp"]?.jsonPrimitive?.int,
                iosTokens.getValue("radius").jsonObject["inputDp"]?.jsonPrimitive?.int,
            )
            assertNotEquals(
                m3Tokens.getValue("spacing").jsonObject["pageHorizontalDp"]?.jsonPrimitive?.int,
                iosTokens.getValue("spacing").jsonObject["pageHorizontalDp"]?.jsonPrimitive?.int,
            )

            // Exported SVG adopts the same resolved Material vs preserved iOS colors and chrome differences
            val m3Svg = buildDesignPreviewSvg(m3)
            val iosSvg = buildDesignPreviewSvg(ios)
            assertNotEquals("SVG must differ for ${preset.id}", m3Svg, iosSvg)
            assertTrue(m3Svg.contains(m3.style.colors.background))
            assertTrue(iosSvg.contains(preset.colors.background))
            assertTrue(m3Svg.contains(m3.style.colors.accent))
            assertTrue(iosSvg.contains(preset.colors.accent))
            assertFalse(m3Svg.contains("#F7F3EC"))
            assertFalse(m3Svg.contains("#A63D22"))

            assertTrue(m3Svg.contains("""data-nav="m3-bottom-indicator-bar""""))
            assertFalse(m3Svg.contains("iosGlassTrack"))
            assertFalse(m3Svg.contains("iosGlassRim"))

            assertTrue(iosSvg.contains("""data-nav="ios-floating-glass-segment""""))
            assertTrue(iosSvg.contains("""<linearGradient id="iosGlassTrack""""))
            assertTrue(iosSvg.contains("url(#iosGlassTrack)"))
            assertTrue(iosSvg.contains("url(#iosGlassRim)"))
            assertTrue(iosSvg.contains("""rx="20""""))
            assertTrue(iosSvg.contains("""rx="19""""))
        }
    }

    @Test
    fun legacyNullPageSkillFallsBackToMaterial3WithoutBreakingLegacyAgentPack() {
        val explicitM3 = buildVisualDesignBlueprint(
            projectName = "旧书架",
            platform = "ANDROID",
            description = "",
            keywords = "",
            style = VisualDesignPresets.EditorialPaper,
            features = bookshelfFeatures,
            pageSkill = DesignSkillCatalog.materialDesign3Skill(),
        )
        val legacyNull = buildVisualDesignBlueprint(
            projectName = "旧书架",
            platform = "ANDROID",
            description = "",
            keywords = "",
            style = VisualDesignPresets.EditorialPaper,
            features = bookshelfFeatures,
            pageSkill = null,
        )

        assertEquals(VisualSkillKind.MATERIAL_3, legacyNull.skill.kind)
        assertTrue(legacyNull.skill.isBuiltIn)
        assertTrue(legacyNull.skill.isDefaultFallback)
        assertFalse(explicitM3.skill.isDefaultFallback)
        assertEquals("Null Skill must resolve the same Material 3 Expressive style as explicit Material", explicitM3.style, legacyNull.style)
        assertEquals("#F8F9FF", legacyNull.style.colors.background)
        assertEquals("#3657B3", legacyNull.style.colors.accent)
        assertEquals(VisualFontKind.SANS, legacyNull.style.typography.fontKind)
        assertEquals("sans-serif", legacyNull.style.typography.fontFamily)
        assertEquals(explicitM3.skill.navigationChrome, legacyNull.skill.navigationChrome)
        assertEquals(explicitM3.skill.buttonChrome, legacyNull.skill.buttonChrome)
        assertEquals(explicitM3.skill.inputChrome, legacyNull.skill.inputChrome)
        assertEquals(explicitM3.effectiveRadius, legacyNull.effectiveRadius)
        assertEquals(explicitM3.effectiveSpacing, legacyNull.effectiveSpacing)

        // Legacy project with null pageSkill and empty visualStyleId keeps 9-file export untouched
        val legacyProject = ProjectDetailDto(
            id = 501,
            name = "旧书架",
            platform = "ANDROID",
            pageSkill = null,
        )
        val pack = buildAgentPack(
            project = legacyProject,
            origin = null,
            notes = PlanNotes(features = "按书名保存书籍\n按书名检索书籍"),
        )
        assertEquals(9, pack.size)
        assertTrue(pack.keys.none { it.startsWith("skills/") || it.startsWith("design/") })
    }

    @Test
    fun customSkillWithSameBuiltInSlugNeverImpersonatesBuiltInAndPreservesTextRules() {
        val customSameSlugIos = PageSkillDto(
            id = 880,
            slug = DesignSkillCatalog.STRINGERS_IOS_SLUG,
            name = "我的自建同名玻璃规范",
            platform = "ANDROID",
            summary = "仅用于个人实验记录的文字规范",
            rules = listOf("正文固定 20dp 留白且严禁花哨渐变", "主操作按钮保持高对比文字"),
            antiPatterns = listOf("禁止叠加多层浮层"),
            isCustom = true,
        )
        val customSameSlugM3 = PageSkillDto(
            id = 881,
            slug = " Material-Design-3 ",
            name = "我的自建同名材质规范",
            platform = "ANDROID",
            summary = "自建极简线性规则",
            rules = listOf("页面仅保留单栏线框"),
            isCustom = true,
        )

        val preset = VisualDesignPresets.ObsidianFocus
        listOf(customSameSlugIos, customSameSlugM3).forEach { customSkill ->
            val bp = buildVisualDesignBlueprint(
                projectName = "静读小书架",
                platform = "ANDROID",
                description = "离线书架",
                keywords = "书架",
                style = preset,
                features = bookshelfFeatures,
                pageSkill = customSkill,
            )

            // Strictly isolated: never impersonates built-in Material 3 or Stringers iOS
            assertEquals(VisualSkillKind.CUSTOM, bp.skill.kind)
            assertFalse(bp.skill.isBuiltIn)
            assertFalse(bp.skill.isDefaultFallback)
            assertEquals(VisualNavigationChrome.PRESET_NATIVE, bp.skill.navigationChrome)
            assertEquals(VisualButtonChrome.PRESET_NATIVE, bp.skill.buttonChrome)
            assertEquals(VisualInputChrome.PRESET_NATIVE, bp.skill.inputChrome)
            assertEquals(VisualSurfaceTreatment.PRESET_NATIVE, bp.skill.surfaceTreatment)
            assertEquals(preset.radius, bp.effectiveRadius)
            assertEquals(preset.spacing, bp.effectiveSpacing)
            assertEquals(customSkill.name, bp.skill.displayName)
            assertEquals(customSkill.rules, bp.skill.customRules)

            // tokens.json preserves custom metadata & rules and never claims built-in chrome
            val tokensObj = Json.parseToJsonElement(buildDesignTokensJson(bp)).jsonObject
            val skillObj = tokensObj.getValue("skill").jsonObject
            assertEquals("custom", skillObj["kind"]?.jsonPrimitive?.content)
            assertFalse(skillObj["isBuiltIn"]?.jsonPrimitive?.boolean == true)
            assertEquals("preset-native", skillObj["navigationChrome"]?.jsonPrimitive?.content)
            assertEquals("preset-native", skillObj["buttonChrome"]?.jsonPrimitive?.content)
            assertEquals("preset-native", skillObj["inputChrome"]?.jsonPrimitive?.content)
            val exportedRules = skillObj.getValue("customRules").jsonArray.map { it.jsonPrimitive.content }
            assertEquals(customSkill.rules, exportedRules)

            // SVG does NOT emit built-in Stringers glass or M3 bottom indicator bar
            val svg = buildDesignPreviewSvg(bp)
            assertTrue(svg.contains("""data-skill="custom""""))
            assertTrue(svg.contains("""data-nav="preset-native""""))
            assertFalse(svg.contains("iosGlassTrack"))
            assertFalse(svg.contains("m3-bottom-indicator-bar"))
            assertFalse(svg.contains("ios-floating-glass-segment"))

            // PAGES.md preserves custom text rules
            val pagesMd = buildDesignPagesMarkdown(bp)
            assertTrue(pagesMd.contains(customSkill.name))
            assertTrue(pagesMd.contains(customSkill.rules.first()))
        }
    }

    @Test
    fun planChapterSevenPagesDesignAndAgentsClarifyPresetAndSkillDivisionWithoutMutualOverride() {
        val baseProject = ProjectDetailDto(
            id = 601,
            name = "静读小书架",
            description = "离线个人藏书管理",
            platform = "ANDROID",
            durationTag = "COURSE_2W",
        )
        val notes = PlanNotes(
            features = "按书名保存书籍\n按书名检索书籍",
            visualStyleId = VISUAL_STYLE_EDITORIAL_PAPER,
        )

        val m3Project = baseProject.copy(pageSkill = DesignSkillCatalog.materialDesign3Skill())
        val iosProject = baseProject.copy(pageSkill = DesignSkillCatalog.stringersIosSkill())

        val m3Pack = buildAgentPack(m3Project, origin = null, notes = notes)
        val iosPack = buildAgentPack(iosProject, origin = null, notes = notes)

        // Switching Skill on same preset changes exported tokens, PAGES, and preview SVG
        assertNotEquals(m3Pack.getValue(PATH_DESIGN_TOKENS), iosPack.getValue(PATH_DESIGN_TOKENS))
        assertNotEquals(m3Pack.getValue(PATH_DESIGN_PAGES), iosPack.getValue(PATH_DESIGN_PAGES))
        assertNotEquals(m3Pack.getValue(PATH_DESIGN_PREVIEW_SVG), iosPack.getValue(PATH_DESIGN_PREVIEW_SVG))

        // Division of responsibility is clear and broken override wording is gone
        val iosAgents = iosPack.getValue("AGENTS.md")
        val iosDesign = iosPack.getValue("DESIGN.md")
        val iosPages = iosPack.getValue(PATH_DESIGN_PAGES)
        val iosChapter7 = buildPlan(iosProject, origin = null, notes = notes)
            .first { it.title == "界面设计" }.body
        val m3Agents = m3Pack.getValue("AGENTS.md")
        val m3Design = m3Pack.getValue("DESIGN.md")
        val m3Pages = m3Pack.getValue(PATH_DESIGN_PAGES)
        val m3Chapter7 = buildPlan(m3Project, origin = null, notes = notes)
            .first { it.title == "界面设计" }.body

        assertNotEquals(m3Chapter7, iosChapter7)

        listOf(iosAgents, iosDesign, iosPages).forEach { doc ->
            assertTrue("Should clarify preset refines content layout/composition", doc.contains("视觉预设") && doc.contains("内容布局"))
            assertTrue("Should clarify Skill leads global visual and navigation", doc.contains("设计 Skill") && doc.contains("导航") && doc.contains("主导全局视觉"))
            assertTrue("Should clarify preset only refines composition/density/color tendency", doc.contains("只细化构图、密度和色彩倾向"))
            assertTrue("Should explicitly remove mutual override", doc.contains("互不覆盖") || doc.contains("解除互相覆盖"))
            assertFalse("Must remove broken highest-priority override wording", doc.contains("最高视觉执行标准"))
            assertTrue("iOS docs keep liquid glass guidance", doc.contains("液态玻璃"))
            assertFalse("iOS docs must not claim Material 3 Expressive", doc.contains("Material 3 Expressive"))
        }
        listOf(m3Agents, m3Design, m3Pages, m3Chapter7).forEach { doc ->
            assertTrue("Material docs must name Material 3 Expressive", doc.contains("Material 3 Expressive"))
            assertTrue("Material docs must name sans-serif", doc.contains("无衬线"))
            assertTrue("Material docs must mention semantic colors", doc.contains("语义色"))
            assertTrue("Material docs must state static preview did not read wallpaper dynamic color", doc.contains("未读取壁纸动态色"))
            assertTrue(doc.contains("#F8F9FF"))
            assertTrue(doc.contains("#3657B3"))
            assertTrue(doc.contains("主导全局视觉"))
            assertTrue(doc.contains("只细化构图、密度和色彩倾向"))
        }

        // Backward compatibility for existing tests & plain-text PDF Chapter 7
        assertTrue(iosDesign.contains("本视觉预设与配套设计文件"))
        assertTrue(iosDesign.contains("skills/${DesignSkillCatalog.STRINGERS_IOS_SLUG}/SKILL.md"))
        assertTrue(iosChapter7.contains("覆盖默认布局骨架与配色方案"))
        assertTrue(iosChapter7.contains("Stringers · iOS 液态玻璃"))
        assertTrue(iosChapter7.contains("互不覆盖"))
        assertFalse(iosChapter7.contains("**"))
        assertFalse(iosChapter7.contains("```"))
        assertFalse(iosChapter7.contains("## "))
    }
}
