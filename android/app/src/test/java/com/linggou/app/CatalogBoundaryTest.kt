package com.linggou.app.core.local

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogBoundaryTest {

    @Test
    fun resolveSkills_preservesLinklessCustomSkillsAndSeedsDefaultsWithoutIdCollision() {
        val oldLinklessSeed = DesignSkillCatalog.materialDesign3Skill(id = 1).copy(
            slug = "legacy-linkless-seed",
            name = "旧无链接预置",
            targetUrl = "",
            isCustom = false,
        )
        val linklessCustomAtSeedId = DesignSkillCatalog.materialDesign3Skill(id = 1).copy(
            slug = "my-linkless-custom",
            name = "我的无链接自定义",
            targetUrl = "",
            isCustom = true,
        )
        val linklessCustomSameSlugM3 = DesignSkillCatalog.materialDesign3Skill(
            id = DesignSkillCatalog.MATERIAL_3_ID,
        ).copy(
            name = "无链接自定义M3",
            targetUrl = "",
            isCustom = true,
        )

        val resolved = DesignSkillCatalog.resolveSkills(
            listOf(oldLinklessSeed, linklessCustomAtSeedId, linklessCustomSameSlugM3),
        )

        assertEquals(resolved.size, resolved.map { it.id }.distinct().size)
        assertEquals(linklessCustomAtSeedId, DesignSkillCatalog.findSkillById(resolved, 1))
        assertEquals(
            linklessCustomSameSlugM3,
            DesignSkillCatalog.findSkillById(resolved, DesignSkillCatalog.MATERIAL_3_ID),
        )
        assertTrue(resolved.size >= LocalSeedData.defaultSkills().size + 2)

        val builtInM3 = resolved.firstOrNull { DesignSkillCatalog.isDefaultDesignSkill(it) }
        val builtInIos = resolved.firstOrNull {
            DesignSkillCatalog.isBuiltInDesignSkill(it) && !DesignSkillCatalog.isDefaultDesignSkill(it)
        }
        assertNotNull(builtInM3)
        assertNotNull(builtInIos)
        assertNotEquals(DesignSkillCatalog.MATERIAL_3_ID, builtInM3?.id)
        assertEquals(builtInM3, DesignSkillCatalog.defaultDesignSkill(resolved))
        assertEquals(resolved, DesignSkillCatalog.resolveSkills(resolved))
    }

    @Test
    fun resolveSkills_sameSlugCustomKeepsRecordAndIdWhileBuiltInsStayIndependent() {
        val legacyWithUrl = DesignSkillCatalog.materialDesign3Skill(id = 2).copy(
            slug = "legacy-existing",
            name = "正常旧库记录",
            targetUrl = "https://example.com/legacy",
            isCustom = false,
        )
        val customSameSlugM3 = DesignSkillCatalog.materialDesign3Skill(
            id = DesignSkillCatalog.MATERIAL_3_ID,
        ).copy(
            name = "自定义同名 M3",
            targetUrl = "https://example.com/custom-m3",
            isCustom = true,
        )
        val customSameSlugIos = DesignSkillCatalog.stringersIosSkill(
            id = DesignSkillCatalog.STRINGERS_IOS_ID,
        ).copy(
            name = "自定义同名 Stringers",
            targetUrl = "",
            isCustom = true,
        )

        val resolved = DesignSkillCatalog.resolveSkills(
            listOf(legacyWithUrl, customSameSlugM3, customSameSlugIos),
        )

        assertEquals(resolved.size, resolved.map { it.id }.distinct().size)
        assertEquals(legacyWithUrl, DesignSkillCatalog.findSkillById(resolved, 2))
        assertEquals(
            customSameSlugM3,
            DesignSkillCatalog.findSkillById(resolved, DesignSkillCatalog.MATERIAL_3_ID),
        )
        assertEquals(
            customSameSlugIos,
            DesignSkillCatalog.findSkillById(resolved, DesignSkillCatalog.STRINGERS_IOS_ID),
        )

        assertTrue(DesignSkillCatalog.isDefaultDesignSkill(resolved[0]))
        assertTrue(DesignSkillCatalog.isBuiltInDesignSkill(resolved[1]))
        assertFalse(resolved[0].isCustom)
        assertFalse(resolved[1].isCustom)
        assertNotEquals(DesignSkillCatalog.MATERIAL_3_ID, resolved[0].id)
        assertNotEquals(DesignSkillCatalog.STRINGERS_IOS_ID, resolved[1].id)

        assertEquals(resolved[0], DesignSkillCatalog.defaultDesignSkill(listOf(customSameSlugM3, resolved[0])))
        assertFalse(DesignSkillCatalog.defaultDesignSkill(listOf(customSameSlugM3)).isCustom)
        assertEquals(resolved, DesignSkillCatalog.resolveSkills(resolved))
    }

    @Test
    fun resolveSkills_builtInsYieldIdsToNormalLegacyEntriesAndStayIdempotent() {
        val legacyNine = DesignSkillCatalog.materialDesign3Skill(
            id = DesignSkillCatalog.MATERIAL_3_ID,
        ).copy(
            slug = "legacy-slot-9",
            name = "旧库占9号",
            targetUrl = "https://example.com/9",
            isCustom = false,
        )
        val legacyTen = DesignSkillCatalog.stringersIosSkill(
            id = DesignSkillCatalog.STRINGERS_IOS_ID,
        ).copy(
            slug = "legacy-slot-10",
            name = "旧库占10号",
            targetUrl = "https://example.com/10",
            isCustom = false,
        )

        val resolved = DesignSkillCatalog.resolveSkills(listOf(legacyNine, legacyTen))

        assertEquals(4, resolved.size)
        assertEquals(resolved.size, resolved.map { it.id }.distinct().size)
        assertEquals(legacyNine, DesignSkillCatalog.findSkillById(resolved, DesignSkillCatalog.MATERIAL_3_ID))
        assertEquals(legacyTen, DesignSkillCatalog.findSkillById(resolved, DesignSkillCatalog.STRINGERS_IOS_ID))
        assertTrue(DesignSkillCatalog.isDefaultDesignSkill(resolved[0]))
        assertTrue(DesignSkillCatalog.isBuiltInDesignSkill(resolved[1]))
        assertNotEquals(DesignSkillCatalog.MATERIAL_3_ID, resolved[0].id)
        assertNotEquals(DesignSkillCatalog.STRINGERS_IOS_ID, resolved[1].id)
        assertEquals(resolved, DesignSkillCatalog.resolveSkills(resolved))
    }

    @Test
    fun builtInAndDefaultChecks_neverMisclassifyCustomSkills() {
        val builtInM3 = DesignSkillCatalog.materialDesign3Skill()
        val builtInIos = DesignSkillCatalog.stringersIosSkill()
        val customM3 = builtInM3.copy(isCustom = true)
        val customM3Padded = builtInM3.copy(slug = " Material-Design-3 ", isCustom = true)
        val customIos = builtInIos.copy(isCustom = true)

        assertTrue(DesignSkillCatalog.isDefaultDesignSkill(builtInM3))
        assertTrue(DesignSkillCatalog.isBuiltInDesignSkill(builtInM3))
        assertFalse(DesignSkillCatalog.isDefaultDesignSkill(builtInIos))
        assertTrue(DesignSkillCatalog.isBuiltInDesignSkill(builtInIos))

        assertFalse(DesignSkillCatalog.isDefaultDesignSkill(customM3))
        assertFalse(DesignSkillCatalog.isBuiltInDesignSkill(customM3))
        assertFalse(DesignSkillCatalog.isDefaultDesignSkill(customM3Padded))
        assertFalse(DesignSkillCatalog.isBuiltInDesignSkill(customM3Padded))
        assertFalse(DesignSkillCatalog.isDefaultDesignSkill(customIos))
        assertFalse(DesignSkillCatalog.isBuiltInDesignSkill(customIos))
        assertFalse(DesignSkillCatalog.isDefaultDesignSkill(null))
        assertFalse(DesignSkillCatalog.isBuiltInDesignSkill(null))
    }

    @Test
    fun designMarkdown_defaultsToMaterial3WithoutObsidianHardcoding() {
        val md = LocalExportEngine.buildDesignMarkdown(
            projectName = "灵构课程助手",
            platform = "ANDROID",
            pageSkill = null,
            palette = emptyList(),
            paletteName = null,
            layoutName = null,
            layoutStructureCode = null,
        )

        assertTrue(md.contains("Google Material Design 3"))
        assertTrue(md.contains(DesignSkillCatalog.MATERIAL_3_SLUG))
        assertTrue(md.contains("MaterialTheme.colorScheme"))
        assertFalse(md.contains("Dark Obsidian Liquid Glass"))
        assertFalse(md.contains("暗黑烟熏液态玻璃"))
        assertFalse(md.contains("#171A20 @ 92%"))
    }

    @Test
    fun designMarkdown_respectsSelectedSkillAndPrioritizesProjectPaletteAndLayout() {
        val iosMd = LocalExportEngine.buildDesignMarkdown(
            projectName = "音频工作台",
            platform = "ANDROID",
            pageSkill = DesignSkillCatalog.stringersIosSkill(),
            palette = listOf("#112233", "#445566", "#778899", "#AABBCC"),
            paletteName = "晨雾青蓝",
            layoutName = "双栏工作台",
            layoutStructureCode = "SPLIT_2COL",
            layoutComponents = listOf("NavigationRail", "DetailPane"),
        )

        assertTrue(iosMd.contains("Stringers · iOS 液态玻璃"))
        assertTrue(iosMd.contains(DesignSkillCatalog.STRINGERS_IOS_SLUG))
        assertTrue(iosMd.contains("晨雾青蓝"))
        assertTrue(iosMd.contains("#112233"))
        assertTrue(iosMd.contains("#445566"))
        assertTrue(iosMd.contains("双栏工作台 (SPLIT_2COL)"))
        assertTrue(iosMd.contains("悬浮胶囊"))
        assertFalse(iosMd.contains("Dark Obsidian Liquid Glass"))

        val customSkill = DesignSkillCatalog.materialDesign3Skill(id = 42).copy(
            slug = "editorial-minimal",
            name = "极简编辑排版",
            isCustom = true,
            rules = listOf("正文固定 24dp 页边距并保持清晰字号对比"),
            antiPatterns = listOf("禁止堆叠多层半透明浮层遮挡阅读区"),
        )
        val customMd = LocalExportEngine.buildDesignMarkdown(
            projectName = "阅读清单",
            platform = "WEB",
            pageSkill = customSkill,
            palette = listOf("#D9480F", "#FAF8F5", "#1C1917", "#EFECE6"),
            paletteName = "暖纸朱砂",
            layoutName = "单栏阅读流",
            layoutStructureCode = "SINGLE_COL",
        )

        assertTrue(customMd.contains("极简编辑排版"))
        assertTrue(customMd.contains("editorial-minimal"))
        assertTrue(customMd.contains("自定义 Skill"))
        assertTrue(customMd.contains("暖纸朱砂"))
        assertTrue(customMd.contains("#D9480F"))
        assertTrue(customMd.contains("单栏阅读流 (SINGLE_COL)"))
        assertTrue(customMd.contains("正文固定 24dp 页边距并保持清晰字号对比"))
        assertTrue(customMd.contains("禁止堆叠多层半透明浮层遮挡阅读区"))
        assertFalse(customMd.contains("Dark Obsidian Liquid Glass"))
    }
}
