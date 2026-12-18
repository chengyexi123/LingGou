package com.linggou.app

import com.linggou.app.core.local.DesignSkillCatalog
import com.linggou.app.core.local.LocalExportEngine
import com.linggou.app.core.local.LocalSeedData
import com.linggou.app.core.network.PageSkillDto
import com.linggou.app.core.network.ProjectDetailDto
import com.linggou.app.feature.project.PlanNotes
import com.linggou.app.feature.project.VISUAL_STYLE_EDITORIAL_PAPER
import com.linggou.app.feature.project.buildAgentPack
import com.linggou.app.feature.project.buildDesignSkillPickerOptions
import com.linggou.app.feature.project.writeAgentPack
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

class DesignSkillTest {

    @Test
    fun builtInSkillsArePinnedWithRealSourcesNoFakeInstallCmdAndExecutableChineseRules() {
        val defaults = LocalSeedData.defaultSkills()
        assertEquals(10, defaults.size)
        assertEquals(defaults.size, defaults.map { it.id }.toSet().size)
        assertEquals(defaults.size, defaults.map { it.slug }.toSet().size)

        val material = defaults[0]
        val stringers = defaults[1]

        assertEquals(DesignSkillCatalog.MATERIAL_3_SLUG, material.slug)
        assertEquals("ANDROID", material.platform)
        assertEquals(
            "https://developer.android.com/develop/ui/compose/designsystems/material3",
            material.targetUrl,
        )
        assertTrue("Built-in Material 3 must not fabricate installCmd", material.installCmd.isEmpty())
        assertTrue(material.sourceRef.contains("灵构整理"))
        assertTrue(material.rules.size >= 5)
        assertTrue(material.antiPatterns.isNotEmpty())
        assertTrue(material.skillMarkdown.isNotBlank())

        val materialBlob = (material.rules + material.antiPatterns + material.skillMarkdown).joinToString("\n")
        listOf("语义色", "字阶", "形状", "状态", "动态色", "回退", "自适应", "48dp", "对比度").forEach { kw ->
            assertTrue("Material 3 rules should cover $kw", materialBlob.contains(kw))
        }

        assertEquals(DesignSkillCatalog.STRINGERS_IOS_SLUG, stringers.slug)
        assertEquals("ANDROID", stringers.platform)
        assertEquals("https://stringers.io/", stringers.targetUrl)
        assertTrue("Built-in Stringers iOS must not fabricate installCmd", stringers.installCmd.isEmpty())
        assertTrue(stringers.sourceRef.contains("灵构整理"))
        assertTrue(stringers.rules.size >= 5)
        assertTrue(stringers.antiPatterns.isNotEmpty())
        assertTrue(stringers.skillMarkdown.isNotBlank())

        val stringersBlob = (stringers.rules + stringers.antiPatterns + stringers.skillMarkdown).joinToString("\n")
        listOf("悬浮胶囊", "分段", "按压反馈", "液态玻璃", "降低透明度", "留白", "48dp").forEach { kw ->
            assertTrue("Stringers iOS rules should cover $kw", stringersBlob.contains(kw))
        }

        // Legacy 8 curated skills must remain intact
        val legacyIds = (1..8).toSet()
        assertTrue(defaults.map { it.id }.containsAll(legacyIds))
    }

    @Test
    fun legacyDatabaseUpgradeAddsBuiltInSkillsAvoidsIdAndSlugCollisionsAndPreservesCustomEntries() {
        val legacyEight = LocalSeedData.defaultSkills().filter { it.id in 1..8 }
        val customCollidingId = PageSkillDto(
            id = DesignSkillCatalog.MATERIAL_3_ID,
            slug = "campus-custom-ui",
            name = "校园自建暗色卡片 Skill",
            platform = "ANDROID",
            sourceRef = "自建",
            targetUrl = "https://example.edu/campus-skill",
            rules = listOf("保留原有自定义规则"),
            isCustom = true,
        )
        val legacyStored = legacyEight + customCollidingId

        val resolved = DesignSkillCatalog.resolveSkills(legacyStored)

        // Built-ins pinned first and second
        assertEquals(DesignSkillCatalog.MATERIAL_3_SLUG, resolved[0].slug)
        assertEquals(DesignSkillCatalog.STRINGERS_IOS_SLUG, resolved[1].slug)
        // All IDs unique and custom entry preserved intact
        assertEquals(resolved.size, resolved.map { it.id }.toSet().size)
        val preservedCustom = resolved.firstOrNull { it.slug == "campus-custom-ui" }
        assertNotNull(preservedCustom)
        assertEquals(DesignSkillCatalog.MATERIAL_3_ID, preservedCustom?.id)
        assertNotEquals(preservedCustom?.id, resolved[0].id)
        // Unified lookup matches catalog and rejects invalid IDs
        assertEquals(resolved[0], DesignSkillCatalog.findSkillById(resolved, resolved[0].id))
        assertEquals(resolved[1], DesignSkillCatalog.findSkillById(resolved, resolved[1].id))
        assertNull(DesignSkillCatalog.findSkillById(resolved, -1))
        assertNull(DesignSkillCatalog.findSkillById(resolved, 99999))

        // Custom entry with the same slug must NOT overwrite or be overwritten by the built-in entry
        val customSameSlug = PageSkillDto(
            id = 108,
            slug = DesignSkillCatalog.STRINGERS_IOS_SLUG,
            name = "我的自定义液态玻璃",
            platform = "ANDROID",
            targetUrl = "https://example.edu/my-glass",
            rules = listOf("我的专属自定义规则"),
            isCustom = true,
        )
        val resolvedWithSameSlug = DesignSkillCatalog.resolveSkills(legacyEight + customSameSlug)
        val keptSameSlug = resolvedWithSameSlug.single { it.slug == DesignSkillCatalog.STRINGERS_IOS_SLUG && it.isCustom }
        assertTrue(keptSameSlug.isCustom)
        assertEquals(108, keptSameSlug.id)
        assertEquals("我的自定义液态玻璃", keptSameSlug.name)
        assertEquals(listOf("我的专属自定义规则"), keptSameSlug.rules)

        val builtInSameSlug = resolvedWithSameSlug.single { it.slug == DesignSkillCatalog.STRINGERS_IOS_SLUG && !it.isCustom }
        assertEquals(false, builtInSameSlug.isCustom)
        assertEquals(DesignSkillCatalog.STRINGERS_IOS_SLUG, builtInSameSlug.slug)
        assertTrue(builtInSameSlug.id != keptSameSlug.id)
        assertTrue(builtInSameSlug.name.isNotBlank())
        assertTrue(builtInSameSlug.name != keptSameSlug.name)
        assertTrue(builtInSameSlug.rules.isNotEmpty())
        assertTrue(builtInSameSlug.rules != keptSameSlug.rules)
    }

    @Test
    fun defaultBindingAppliesToUnsetLegacyProjectsWithoutOverwritingExistingOrCustomSelection() {
        val catalog = DesignSkillCatalog.resolveSkills(LocalSeedData.defaultSkills())
        val initialSeed = LocalSeedData.createInitialState()
        assertTrue(initialSeed.projects.all { it.pageSkill?.slug == DesignSkillCatalog.MATERIAL_3_SLUG })

        // Legacy project with pageSkill == null gets Material 3 on read
        val legacyProject = ProjectDetailDto(
            id = 41,
            name = "旧版历史作品",
            platform = "ANDROID",
            pageSkill = null,
        )
        val hydrated = DesignSkillCatalog.applyDefaultIfUnset(legacyProject, catalog)
        assertEquals(DesignSkillCatalog.MATERIAL_3_SLUG, hydrated.pageSkill?.slug)

        // Project with user-selected custom skill must NEVER be overwritten
        val customSkill = PageSkillDto(
            id = 120,
            slug = "my-custom-style",
            name = "自定义学术风",
            platform = "WEB",
            targetUrl = "https://example.edu/custom",
            rules = listOf("自定义衬线标题"),
            isCustom = true,
        )
        val customProject = ProjectDetailDto(
            id = 42,
            name = "自定义作品",
            platform = "WEB",
            pageSkill = customSkill,
        )
        val preserved = DesignSkillCatalog.applyDefaultIfUnset(customProject, catalog)
        assertEquals(customSkill, preserved.pageSkill)

        // Picker keeps built-in two first and preserves current custom option
        val pickerOptions = buildDesignSkillPickerOptions(catalog, customSkill)
        assertEquals(DesignSkillCatalog.MATERIAL_3_SLUG, pickerOptions[0].slug)
        assertEquals(DesignSkillCatalog.STRINGERS_IOS_SLUG, pickerOptions[1].slug)
        assertTrue(pickerOptions.any { it.id == customSkill.id && it.slug == customSkill.slug })
    }

    @Test
    fun agentPackZipIncludesSelectedBuiltInSkillAndKeepsVisualPresetPriorityAndLegacyNullBehavior() {
        val notes = PlanNotes(
            features = "记录每日专注\n查看本周统计",
            tech = "Kotlin + Jetpack Compose",
            audience = "在校学生",
            acceptance = "断网可用且重启保留记录",
        )

        // 1. Default Material 3 project ZIP
        val m3Skill = DesignSkillCatalog.materialDesign3Skill()
        val m3Project = ProjectDetailDto(
            id = 201,
            name = "专注时钟",
            description = "离线专注计时应用",
            platform = "ANDROID",
            pageSkill = m3Skill,
        )
        val m3Files = buildAgentPack(m3Project, origin = null, notes = notes)
        val m3Zip = zipAndReadEntries(m3Files)
        val m3SkillPath = "skills/${DesignSkillCatalog.MATERIAL_3_SLUG}/SKILL.md"
        assertTrue("Expected $m3SkillPath in ZIP", m3Zip.containsKey(m3SkillPath))
        val m3Doc = m3Zip.getValue(m3SkillPath)
        assertTrue(m3Doc.contains("Google Material Design 3"))
        assertTrue(m3Doc.contains("语义色角色"))
        assertTrue(m3Doc.contains("需避免的反模式"))
        assertFalse("Offline SKILL.md should not leak raw external URL", m3Doc.contains("https://developer.android.com"))
        assertTrue(m3Zip.getValue("AGENTS.md").contains(m3SkillPath))
        assertTrue(m3Zip.getValue("CLAUDE.md").contains(m3SkillPath))

        // 2. Switched to Stringers iOS liquid glass ZIP
        val stringersSkill = DesignSkillCatalog.stringersIosSkill()
        val stringersProject = m3Project.copy(pageSkill = stringersSkill)
        val stringersFiles = buildAgentPack(stringersProject, origin = null, notes = notes)
        val stringersZip = zipAndReadEntries(stringersFiles)
        val stringersSkillPath = "skills/${DesignSkillCatalog.STRINGERS_IOS_SLUG}/SKILL.md"
        assertTrue("Expected $stringersSkillPath in ZIP", stringersZip.containsKey(stringersSkillPath))
        assertFalse(stringersZip.containsKey(m3SkillPath))
        val stringersDoc = stringersZip.getValue(stringersSkillPath)
        assertTrue(stringersDoc.contains("Stringers · iOS 液态玻璃"))
        assertTrue(stringersDoc.contains("悬浮胶囊"))
        assertTrue(stringersDoc.contains("降低透明度"))
        assertFalse("Offline SKILL.md should not leak raw external URL", stringersDoc.contains("https://stringers.io"))

        // 3. Explicit visual preset remains highest priority while keeping selected SKILL.md
        val presetNotes = notes.copy(visualStyleId = VISUAL_STYLE_EDITORIAL_PAPER)
        val presetFiles = buildAgentPack(stringersProject, origin = null, notes = presetNotes)
        assertTrue(presetFiles.containsKey("design/tokens.json"))
        assertTrue(presetFiles.containsKey("design/PAGES.md"))
        assertTrue(presetFiles.containsKey(stringersSkillPath))
        assertTrue(presetFiles.getValue("DESIGN.md").contains("本视觉预设与配套设计文件"))
        assertTrue(presetFiles.getValue("DESIGN.md").contains(stringersSkillPath))

        // 4. Legacy DTO with pageSkill == null keeps original 9-file behavior
        val nullSkillProject = m3Project.copy(pageSkill = null)
        val legacyFiles = buildAgentPack(nullSkillProject, origin = null, notes = notes)
        assertEquals(9, legacyFiles.size)
        assertTrue(legacyFiles.keys.none { it.startsWith("skills/") })
    }

    @Test
    fun localExportEngineExportsBothBuiltInDesignSkillsWithNonEmptyRules() {
        val m3Export = LocalExportEngine.generate(
            project = ProjectDetailDto(
                id = 301,
                name = "课表助手",
                platform = "ANDROID",
                pageSkill = DesignSkillCatalog.materialDesign3Skill(),
            ),
            type = "skill_md",
        )
        assertEquals("SKILL.md", m3Export.filename)
        assertTrue(m3Export.content.contains("name: ${DesignSkillCatalog.MATERIAL_3_SLUG}"))
        assertTrue(m3Export.content.contains("语义色角色"))
        assertTrue(m3Export.content.contains("反模式") || m3Export.content.contains("Anti-Patterns"))

        val stringersExport = LocalExportEngine.generate(
            project = ProjectDetailDto(
                id = 302,
                name = "灵感记事",
                platform = "ANDROID",
                pageSkill = DesignSkillCatalog.stringersIosSkill(),
            ),
            type = "skill_md",
        )
        assertEquals("SKILL.md", stringersExport.filename)
        assertTrue(stringersExport.content.contains("name: ${DesignSkillCatalog.STRINGERS_IOS_SLUG}"))
        assertTrue(stringersExport.content.contains("悬浮胶囊"))
        assertTrue(stringersExport.content.contains("降低透明度"))
    }

    private fun zipAndReadEntries(files: Map<String, String>): Map<String, String> {
        val out = ByteArrayOutputStream()
        writeAgentPack(out, files)
        val extracted = linkedMapOf<String, String>()
        ZipInputStream(ByteArrayInputStream(out.toByteArray())).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                extracted[entry.name] = zip.readBytes().toString(Charsets.UTF_8)
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
        return extracted
    }
}
