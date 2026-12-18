package com.linggou.app.feature.project

import com.linggou.app.core.local.DesignSkillCatalog
import com.linggou.app.core.network.PageSkillDto
import com.linggou.app.core.network.ProjectDetailDto
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MaterialExpressiveTest {

    private val featureTitles = listOf("按书名保存书籍", "按书名检索书籍")
    private val features = listOf(
        VisualFeatureRef("F01", "按书名保存书籍"),
        VisualFeatureRef("F02", "按书名检索书籍"),
    )
    private val projectName = "静读小书架"
    private val description = "离线个人藏书书架"

    private fun blueprint(
        preset: VisualStylePreset,
        skill: PageSkillDto?,
    ): VisualDesignBlueprint = buildVisualDesignBlueprint(
        projectName = projectName,
        platform = "ANDROID",
        description = description,
        keywords = "书架、阅读",
        style = preset,
        features = features,
        pageSkill = skill,
    )

    private fun projectWith(skill: PageSkillDto?): ProjectDetailDto = ProjectDetailDto(
        id = 900,
        name = projectName,
        description = description,
        platform = "ANDROID",
        durationTag = "COURSE_2W",
        pageSkill = skill,
    )

    private fun pack(
        preset: VisualStylePreset,
        skill: PageSkillDto?,
    ): Map<String, String> = buildAgentPack(
        project = projectWith(skill),
        origin = null,
        notes = PlanNotes(
            features = featureTitles.joinToString("\n"),
            visualStyleId = preset.id,
        ),
    )

    private fun chapter7(
        preset: VisualStylePreset,
        skill: PageSkillDto?,
    ): String = buildPlan(
        project = projectWith(skill),
        origin = null,
        notes = PlanNotes(
            features = featureTitles.joinToString("\n"),
            visualStyleId = preset.id,
        ),
    ).first { it.title == "界面设计" }.body

    @Test
    fun materialOverridesAllThreePresetsWithExpressiveSansAndStaticSemanticTheme() {
        val materialSkill = DesignSkillCatalog.materialDesign3Skill()
        val materialBlueprints = VisualDesignPresets.all.map { preset -> blueprint(preset, materialSkill) }

        materialBlueprints.forEachIndexed { idx, bp ->
            val preset = VisualDesignPresets.all[idx]
            assertEquals(preset.id, bp.style.id)
            assertEquals(preset.name, bp.style.name)
            assertEquals(VisualSkillKind.MATERIAL_3, bp.skill.kind)
            assertNotEquals("Material must not reuse raw preset palette for ${preset.id}", preset.colors, bp.style.colors)
            assertEquals(VisualFontKind.SANS, bp.style.typography.fontKind)
            assertEquals("sans-serif", bp.style.typography.fontFamily)
            assertTrue(bp.style.colors.spinePalette.isNotEmpty())

            val tokens = Json.parseToJsonElement(buildDesignTokensJson(bp)).jsonObject
            val colors = tokens.getValue("colors").jsonObject
            assertEquals(bp.style.colors.background, colors.getValue("background").jsonPrimitive.content)
            assertEquals(bp.style.colors.accent, colors.getValue("accent").jsonPrimitive.content)
            assertEquals(bp.style.colors.surface, colors.getValue("surface").jsonPrimitive.content)
            assertEquals(bp.style.colors.error, colors.getValue("error").jsonPrimitive.content)
            val typography = tokens.getValue("typography").jsonObject
            assertEquals("sans-serif", typography.getValue("fontFamily").jsonPrimitive.content)
            assertEquals("sans-serif", typography.getValue("fontKind").jsonPrimitive.content)

            val governance = tokens.getValue("governance").jsonObject
            assertTrue(governance.getValue("materialExpressive").jsonPrimitive.boolean)
            assertTrue(governance.getValue("globalVisualOwner").jsonPrimitive.content.contains("主导全局视觉"))
            assertTrue(governance.getValue("presetRole").jsonPrimitive.content.contains("只细化构图、密度和色彩倾向"))
            val direction = governance.getValue("skillVisualDirection").jsonPrimitive.content
            assertTrue(direction.contains("Material 3 Expressive"))
            assertTrue(direction.contains("无衬线"))
            assertTrue(direction.contains("语义色"))
            assertTrue(governance.getValue("staticPreviewNotice").jsonPrimitive.content.contains("未读取壁纸动态色"))
            val semanticColors = governance.getValue("semanticColors").jsonArray.map { it.jsonPrimitive.content }
            assertTrue(semanticColors.contains("primary=${bp.style.colors.accent}"))
            assertTrue(semanticColors.contains("error=${bp.style.colors.error}"))
            assertTrue(semanticColors.contains("onSurface=${bp.style.colors.textPrimary}"))
        }

        val editorial = materialBlueprints[0]
        assertEquals("#F8F9FF", editorial.style.colors.background)
        assertEquals("#3657B3", editorial.style.colors.accent)
        assertFalse(editorial.style.isDarkCanvas)
        assertFalse(materialBlueprints[1].style.isDarkCanvas)
        assertTrue(materialBlueprints[2].style.isDarkCanvas)
        assertEquals(3, materialBlueprints.map { it.style.colors.background }.distinct().size)
        assertEquals(3, materialBlueprints.map { it.style.colors.accent }.distinct().size)
    }

    @Test
    fun materialDocumentsAndSvgShareResolvedThemeAndExpressiveGovernance() {
        val materialSkill = DesignSkillCatalog.materialDesign3Skill()
        VisualDesignPresets.all.forEach { preset ->
            val bp = blueprint(preset, materialSkill)
            val files = pack(preset, materialSkill)
            val tokensRaw = files.getValue(PATH_DESIGN_TOKENS)
            val pages = files.getValue(PATH_DESIGN_PAGES)
            val design = files.getValue("DESIGN.md")
            val agents = files.getValue("AGENTS.md")
            val claude = files.getValue("CLAUDE.md")
            val uiReview = files.getValue(PATH_DESIGN_UI_REVIEW)
            val svg = files.getValue(PATH_DESIGN_PREVIEW_SVG)
            val plan = chapter7(preset, materialSkill)

            listOf(pages, design, agents, claude, uiReview, plan).forEach { doc ->
                assertTrue(doc.contains(preset.name))
                assertTrue(doc.contains("主导全局视觉"))
                assertTrue(doc.contains("只细化构图、密度和色彩倾向"))
                assertTrue(doc.contains("Material 3 Expressive"))
                assertTrue(doc.contains("无衬线"))
                assertTrue(doc.contains("语义色"))
                assertTrue(doc.contains("动态色"))
                assertTrue(doc.contains("静态"))
                assertTrue(doc.contains(bp.style.colors.background))
                assertTrue(doc.contains(bp.style.colors.accent))
                assertFalse(doc.contains("最高视觉执行标准"))
            }

            val tokens = Json.parseToJsonElement(tokensRaw).jsonObject
            assertEquals(preset.id, tokens.getValue("styleId").jsonPrimitive.content)
            assertEquals(bp.style.colors.background, tokens.getValue("colors").jsonObject.getValue("background").jsonPrimitive.content)
            assertEquals(bp.style.colors.accent, tokens.getValue("colors").jsonObject.getValue("accent").jsonPrimitive.content)
            assertEquals("sans-serif", tokens.getValue("typography").jsonObject.getValue("fontFamily").jsonPrimitive.content)
            assertTrue(tokensRaw.contains("主导全局视觉"))
            assertTrue(tokensRaw.contains("只细化构图、密度和色彩倾向"))
            assertTrue(tokensRaw.contains("Material 3 Expressive"))
            assertTrue(tokensRaw.contains("未读取壁纸动态色"))

            assertTrue(svg.contains(bp.style.colors.background))
            assertTrue(svg.contains(bp.style.colors.accent))
            assertTrue(svg.contains("Material 3 Expressive"))
            assertTrue(svg.contains("未读取壁纸动态色"))
            assertTrue(svg.contains("sans-serif"))
            assertFalse(svg.contains("Georgia"))
            assertFalse(svg.contains("Noto Serif"))
            assertFalse(svg.contains("iosGlassTrack"))
            assertTrue(svg.contains("""data-design="material3-expressive""""))
            assertTrue(svg.contains("""data-skill="material-design-3""""))

            if (preset.id == VISUAL_STYLE_EDITORIAL_PAPER) {
                assertEquals("#F8F9FF", bp.style.colors.background)
                assertEquals("#3657B3", bp.style.colors.accent)
                listOf(tokensRaw, pages, design, agents, claude, uiReview, plan, svg).forEach { doc ->
                    assertTrue(doc.contains("#F8F9FF"))
                    assertTrue(doc.contains("#3657B3"))
                    assertFalse(doc.contains("#F7F3EC"))
                    assertFalse(doc.contains("#A63D22"))
                }
            }
        }
    }

    @Test
    fun materialBookshelfSvgRendersExpressiveTitleSearchBarSolidIconDockExtendedCtaAndInput() {
        val materialSkill = DesignSkillCatalog.materialDesign3Skill()
        val editorialBp = blueprint(VisualDesignPresets.EditorialPaper, materialSkill)
        val editorialSvg = buildDesignPreviewSvg(editorialBp)
        val editorialContentW = 276 - 2 * editorialBp.effectiveSpacing.pageHorizontalDp
        val searchRx = maxOf(editorialBp.effectiveRadius.inputDp, 22)

        assertTrue(editorialSvg.contains("""font-size="21" font-weight="700""""))
        assertTrue(editorialSvg.contains("搜索书架藏书"))
        assertTrue(editorialSvg.contains("""width="$editorialContentW" height="44" rx="$searchRx""""))
        assertTrue(editorialSvg.contains("""width="156" height="46""""))
        assertTrue(editorialSvg.contains("录入新书"))
        assertTrue(editorialSvg.contains(editorialBp.preview.actionInputLabel))
        assertTrue(editorialSvg.contains("""width="56" height="30" rx="15" fill="${editorialBp.style.colors.surfaceAlt}""""))
        assertTrue(editorialSvg.contains("找到 "))
        assertTrue(editorialSvg.contains("""data-nav="m3-bottom-indicator-bar""""))
        assertFalse(editorialSvg.contains("iosGlass"))

        val calmBp = blueprint(VisualDesignPresets.CalmUtility, materialSkill)
        val calmSvg = buildDesignPreviewSvg(calmBp)
        val calmContentW = 276 - 2 * calmBp.effectiveSpacing.pageHorizontalDp
        assertTrue(calmSvg.contains("全部书目"))
        assertTrue(calmSvg.contains("""width="$calmContentW" height="46""""))

        val obsidianSvg = buildDesignPreviewSvg(blueprint(VisualDesignPresets.ObsidianFocus, materialSkill))
        assertTrue(obsidianSvg.contains("""width="184" height="46""""))
        assertTrue(obsidianSvg.contains("""stroke-opacity="0.6""""))

        assertNotEquals(editorialSvg, calmSvg)
        assertNotEquals(calmSvg, obsidianSvg)
        assertNotEquals(editorialSvg, obsidianSvg)
    }

    @Test
    fun threePresetsAcrossMaterialAndIosKeepTokensSvgPlanAndAgentConsistent() {
        val skills = listOf(
            DesignSkillCatalog.materialDesign3Skill() to VisualSkillKind.MATERIAL_3,
            DesignSkillCatalog.stringersIosSkill() to VisualSkillKind.STRINGERS_IOS,
        )
        VisualDesignPresets.all.forEach { preset ->
            val exportedBlueprints = skills.map { (skill, expectedKind) ->
                val bp = blueprint(preset, skill)
                assertEquals(expectedKind, bp.skill.kind)
                val files = pack(preset, skill)
                val tokens = Json.parseToJsonElement(files.getValue(PATH_DESIGN_TOKENS)).jsonObject
                val colors = tokens.getValue("colors").jsonObject
                assertEquals(bp.style.colors.background, colors.getValue("background").jsonPrimitive.content)
                assertEquals(bp.style.colors.accent, colors.getValue("accent").jsonPrimitive.content)
                assertEquals(bp.style.colors.surface, colors.getValue("surface").jsonPrimitive.content)
                assertEquals(bp.style.colors.success, colors.getValue("success").jsonPrimitive.content)
                assertEquals(bp.style.colors.error, colors.getValue("error").jsonPrimitive.content)
                val typography = tokens.getValue("typography").jsonObject
                assertEquals(bp.style.typography.fontFamily, typography.getValue("fontFamily").jsonPrimitive.content)
                val expectedFontKind = if (bp.style.typography.fontKind == VisualFontKind.SANS) "sans-serif" else "serif"
                assertEquals(expectedFontKind, typography.getValue("fontKind").jsonPrimitive.content)

                val pages = files.getValue(PATH_DESIGN_PAGES)
                val design = files.getValue("DESIGN.md")
                val agents = files.getValue("AGENTS.md")
                val svg = files.getValue(PATH_DESIGN_PREVIEW_SVG)
                val plan = chapter7(preset, skill)
                listOf(pages, design, agents, plan).forEach { doc ->
                    assertTrue(doc.contains(bp.style.colors.background))
                    assertTrue(doc.contains(bp.style.colors.accent))
                    assertTrue(doc.contains(bp.style.typography.fontFamily))
                    assertTrue(doc.contains("主导全局视觉"))
                    assertTrue(doc.contains("只细化构图、密度和色彩倾向"))
                }
                assertTrue(svg.contains(bp.style.colors.background))
                assertTrue(svg.contains(bp.style.colors.accent))
                if (bp.style.typography.fontKind == VisualFontKind.SERIF) {
                    assertTrue(svg.contains("Georgia"))
                } else {
                    assertTrue(svg.contains("sans-serif"))
                    assertFalse(svg.contains("Georgia"))
                }
                if (expectedKind == VisualSkillKind.MATERIAL_3) {
                    assertEquals(VisualFontKind.SANS, bp.style.typography.fontKind)
                    assertEquals("sans-serif", bp.style.typography.fontFamily)
                    assertTrue(tokens.getValue("governance").jsonObject.getValue("materialExpressive").jsonPrimitive.boolean)
                    listOf(pages, design, agents, plan, svg).forEach { doc ->
                        assertTrue(doc.contains("Material 3 Expressive"))
                        assertTrue(doc.contains("语义色"))
                    }
                    assertFalse(svg.contains("Georgia"))
                } else {
                    assertEquals(preset.colors, bp.style.colors)
                    assertEquals(preset.typography, bp.style.typography)
                    assertFalse(tokens.getValue("governance").jsonObject.getValue("materialExpressive").jsonPrimitive.boolean)
                    listOf(pages, design, agents, plan).forEach { doc ->
                        assertTrue(doc.contains("液态玻璃"))
                        assertFalse(doc.contains("Material 3 Expressive"))
                    }
                    assertTrue(svg.contains("iosGlassTrack"))
                    assertFalse(svg.contains("Material 3 Expressive"))
                }
                bp
            }
            val m3Bp = exportedBlueprints[0]
            val iosBp = exportedBlueprints[1]
            assertNotEquals(m3Bp.style.colors, iosBp.style.colors)
            assertEquals(VisualFontKind.SANS, m3Bp.style.typography.fontKind)
            if (preset.id == VISUAL_STYLE_EDITORIAL_PAPER) {
                assertEquals(VisualFontKind.SERIF, iosBp.style.typography.fontKind)
                assertEquals("#F7F3EC", iosBp.style.colors.background)
                assertEquals("#A63D22", iosBp.style.colors.accent)
            }
            assertNotEquals(pack(preset, DesignSkillCatalog.materialDesign3Skill()).getValue(PATH_DESIGN_TOKENS), pack(preset, DesignSkillCatalog.stringersIosSkill()).getValue(PATH_DESIGN_TOKENS))
            assertNotEquals(pack(preset, DesignSkillCatalog.materialDesign3Skill()).getValue(PATH_DESIGN_PAGES), pack(preset, DesignSkillCatalog.stringersIosSkill()).getValue(PATH_DESIGN_PAGES))
            assertNotEquals(chapter7(preset, DesignSkillCatalog.materialDesign3Skill()), chapter7(preset, DesignSkillCatalog.stringersIosSkill()))
        }
    }

    @Test
    fun nullLegacyMaterialAndSameSlugCustomStayIsolatedWithPreservedOriginalBranches() {
        val editorial = VisualDesignPresets.EditorialPaper
        val materialSkill = DesignSkillCatalog.materialDesign3Skill()

        val legacyBp = blueprint(editorial, null)
        assertEquals(VisualSkillKind.MATERIAL_3, legacyBp.skill.kind)
        assertTrue(legacyBp.skill.isDefaultFallback)
        assertEquals("#F8F9FF", legacyBp.style.colors.background)
        assertEquals("#3657B3", legacyBp.style.colors.accent)
        assertEquals(VisualFontKind.SANS, legacyBp.style.typography.fontKind)
        assertEquals(blueprint(editorial, materialSkill).style, legacyBp.style)

        val legacyFiles = pack(editorial, null)
        val legacyTokens = Json.parseToJsonElement(legacyFiles.getValue(PATH_DESIGN_TOKENS)).jsonObject
        assertEquals("#F8F9FF", legacyTokens.getValue("colors").jsonObject.getValue("background").jsonPrimitive.content)
        assertEquals("#3657B3", legacyTokens.getValue("colors").jsonObject.getValue("accent").jsonPrimitive.content)
        listOf(
            legacyFiles.getValue(PATH_DESIGN_PAGES),
            legacyFiles.getValue("DESIGN.md"),
            legacyFiles.getValue("AGENTS.md"),
            chapter7(editorial, null),
            legacyFiles.getValue(PATH_DESIGN_PREVIEW_SVG),
        ).forEach { doc ->
            assertTrue(doc.contains("Material 3 Expressive"))
            assertFalse(doc.contains("#F7F3EC"))
            assertFalse(doc.contains("#A63D22"))
        }

        // Legacy project with null Skill and empty visualStyleId keeps original 9-file pack untouched
        val legacyProject = ProjectDetailDto(id = 951, name = projectName, platform = "ANDROID", pageSkill = null)
        val legacyNine = buildAgentPack(
            project = legacyProject,
            origin = null,
            notes = PlanNotes(features = featureTitles.joinToString("\n")),
        )
        assertEquals(9, legacyNine.size)
        assertFalse(legacyNine.containsKey(PATH_DESIGN_TOKENS))
        assertFalse(legacyNine.containsKey(PATH_DESIGN_PAGES))
        assertTrue(legacyNine.keys.none { it.startsWith("skills/") })

        // Same-slug custom skill stays strictly custom and preserves original preset palette/serif
        val customRule = "仅保留单栏线框与暖纸标题"
        val sameSlugCustom = PageSkillDto(
            id = 880,
            slug = DesignSkillCatalog.MATERIAL_3_SLUG,
            name = "我的自建同名材质规范",
            platform = "ANDROID",
            summary = "自建极简规则",
            rules = listOf(customRule),
            isCustom = true,
        )
        val customBp = blueprint(editorial, sameSlugCustom)
        assertEquals(VisualSkillKind.CUSTOM, customBp.skill.kind)
        assertEquals(editorial, customBp.style)
        val customFiles = pack(editorial, sameSlugCustom)
        val customTokens = Json.parseToJsonElement(customFiles.getValue(PATH_DESIGN_TOKENS)).jsonObject
        assertEquals("#F7F3EC", customTokens.getValue("colors").jsonObject.getValue("background").jsonPrimitive.content)
        assertEquals("#A63D22", customTokens.getValue("colors").jsonObject.getValue("accent").jsonPrimitive.content)
        assertEquals("serif", customTokens.getValue("typography").jsonObject.getValue("fontKind").jsonPrimitive.content)
        assertFalse(customTokens.getValue("governance").jsonObject.getValue("materialExpressive").jsonPrimitive.boolean)
        listOf(
            customFiles.getValue(PATH_DESIGN_PAGES),
            customFiles.getValue("DESIGN.md"),
            customFiles.getValue("AGENTS.md"),
            chapter7(editorial, sameSlugCustom),
        ).forEach { doc ->
            assertTrue(doc.contains("我的自建同名材质规范"))
            assertTrue(doc.contains("自定义"))
            assertFalse(doc.contains("Material 3 Expressive"))
        }
        assertTrue(customFiles.getValue(PATH_DESIGN_PAGES).contains(customRule))
        val customSvg = customFiles.getValue(PATH_DESIGN_PREVIEW_SVG)
        assertTrue(customSvg.contains("#F7F3EC"))
        assertTrue(customSvg.contains("#A63D22"))
        assertTrue(customSvg.contains("Georgia"))
        assertFalse(customSvg.contains("Material 3 Expressive"))
        assertFalse(customSvg.contains("iosGlass"))
        assertFalse(customSvg.contains("m3-bottom-indicator-bar"))

        // iOS keeps original preset behavior and liquid glass branch
        val iosSkill = DesignSkillCatalog.stringersIosSkill()
        val iosBp = blueprint(editorial, iosSkill)
        assertEquals(VisualSkillKind.STRINGERS_IOS, iosBp.skill.kind)
        assertEquals(editorial, iosBp.style)
        val iosFiles = pack(editorial, iosSkill)
        val iosSvg = iosFiles.getValue(PATH_DESIGN_PREVIEW_SVG)
        assertTrue(iosSvg.contains("#F7F3EC"))
        assertTrue(iosSvg.contains("#A63D22"))
        assertTrue(iosSvg.contains("Georgia"))
        assertTrue(iosSvg.contains("iosGlassTrack"))
        assertFalse(iosSvg.contains("Material 3 Expressive"))
        listOf(
            iosFiles.getValue(PATH_DESIGN_PAGES),
            iosFiles.getValue("DESIGN.md"),
            iosFiles.getValue("AGENTS.md"),
            chapter7(editorial, iosSkill),
        ).forEach { doc ->
            assertTrue(doc.contains("液态玻璃"))
            assertFalse(doc.contains("Material 3 Expressive"))
        }
    }
}
