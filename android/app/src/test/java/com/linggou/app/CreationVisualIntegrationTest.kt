package com.linggou.app.feature.project

import com.linggou.app.core.network.MoodboardItemDto
import com.linggou.app.core.network.ProjectDetailDto
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CreationVisualIntegrationTest {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private fun sampleMoodboardItem() = MoodboardItemDto(
        id = 101,
        uiExampleId = 1,
        title = "极简账本卡片",
        techStack = "Compose",
        coverImageUrl = "/seed/demo.svg",
    )

    private fun readyNotes(visualStyleId: String = "") = PlanNotes(
        features = "记录每日支出\n按月查看分类统计",
        flow = "首页点击记一笔填写金额和分类，保存后更新当月账单与图表",
        acceptance = "新增支出后重启应用，记录与月度总额保持一致",
        tech = "Android Jetpack Compose + Room 本地离线存储",
        visualStyleId = visualStyleId,
    )

    @Test
    fun gapsAlwaysTakePriorityOverVisualDesignSelection() {
        val emptyProj = ProjectDetailDto(
            id = 1,
            name = "课堂笔记",
            description = "记录课堂内容",
            moodboard = listOf(sampleMoodboardItem()),
        )
        val missingFeaturesProgress = buildCreationProgress(
            project = emptyProj,
            origin = null,
            notes = PlanNotes(visualStyleId = VISUAL_STYLE_EDITORIAL_PAPER),
        )
        assertEquals(CreationNextAction.EDIT_FEATURES, missingFeaturesProgress.nextAction)
        assertTrue(missingFeaturesProgress.gaps.any { it.field == "features" })

        val missingFlowProgress = buildCreationProgress(
            project = emptyProj,
            origin = null,
            notes = PlanNotes(
                features = "扫码录入课堂板书\n按课程标签筛选笔记",
                visualStyleId = VISUAL_STYLE_EDITORIAL_PAPER,
            ),
        )
        assertEquals(CreationNextAction.FILL_GAPS, missingFlowProgress.nextAction)
        assertTrue(missingFlowProgress.gaps.isNotEmpty())
        assertFalse(missingFlowProgress.statusSummary.contains("审核通过"))
    }

    @Test
    fun noGapsWithoutDesignOrReferenceRecommendsVisualDesignAndSwitchesToExportAfterConfirm() {
        val project = ProjectDetailDto(
            id = 2,
            name = "校园记账",
            description = "记录学生日常开销",
        )

        val beforeDesign = buildCreationProgress(project, null, readyNotes())
        assertTrue(beforeDesign.gaps.isEmpty())
        assertEquals(CreationNextAction.OPEN_VISUAL_DESIGN, beforeDesign.nextAction)
        assertEquals("预览设计", beforeDesign.nextStepActionLabel)
        assertNull(beforeDesign.visualStyleName)
        assertTrue(beforeDesign.statusSummary.contains("需求已明确"))
        assertFalse(beforeDesign.statusSummary.contains("审核通过"))

        // Unknown style ID must not count as a confirmed design
        val unknownStyle = buildCreationProgress(project, null, readyNotes(visualStyleId = "unknown-style"))
        assertEquals(CreationNextAction.OPEN_VISUAL_DESIGN, unknownStyle.nextAction)
        assertNull(unknownStyle.visualStyleName)

        // Confirming a valid preset switches next step to export even with 0 moodboard references
        val confirmedStyle = findVisualStyle(VISUAL_STYLE_EDITORIAL_PAPER)
        assertNotNull(confirmedStyle)
        val afterDesign = buildCreationProgress(project, null, readyNotes(visualStyleId = VISUAL_STYLE_EDITORIAL_PAPER))
        assertTrue(afterDesign.gaps.isEmpty())
        assertEquals(CreationNextAction.EXPORT_AGENT_PACK, afterDesign.nextAction)
        assertEquals("导出开发包", afterDesign.nextStepActionLabel)
        assertEquals(confirmedStyle?.name, afterDesign.visualStyleName)
        assertTrue(afterDesign.statusSummary.contains("需求已明确"))
        assertTrue(afterDesign.statusSummary.contains(confirmedStyle!!.name))

        // Switching preset updates displayed style name and keeps export ready
        val switchedStyle = findVisualStyle(VISUAL_STYLE_CALM_UTILITY)
        assertNotNull(switchedStyle)
        val afterSwitch = buildCreationProgress(project, null, readyNotes(visualStyleId = VISUAL_STYLE_CALM_UTILITY))
        assertEquals(CreationNextAction.EXPORT_AGENT_PACK, afterSwitch.nextAction)
        assertEquals(switchedStyle?.name, afterSwitch.visualStyleName)
    }

    @Test
    fun legacyProjectWithoutVisualStyleRemainsExportableWhenMoodboardExists() {
        val legacyProject = ProjectDetailDto(
            id = 3,
            name = "校园记账",
            description = "记录学生日常开销\n首版功能　记录每日支出、按月查看分类统计",
            moodboard = listOf(sampleMoodboardItem()),
        )
        val legacyNotes = readyNotes(visualStyleId = "")

        val progress = buildCreationProgress(legacyProject, null, legacyNotes)
        assertTrue(progress.gaps.isEmpty())
        assertNull(progress.visualStyleName)
        assertEquals(1, progress.moodboardCount)
        assertEquals(CreationNextAction.EXPORT_AGENT_PACK, progress.nextAction)
        assertTrue(progress.statusSummary.contains("需求已明确"))
        assertTrue(progress.statusSummary.contains("1 张参考"))
        assertFalse(progress.statusSummary.contains("审核通过"))

        val pack = buildAgentPack(legacyProject, null, legacyNotes)
        assertTrue(pack.isNotEmpty())
        assertFalse(pack.containsKey(PATH_DESIGN_TOKENS))
    }

    @Test
    fun ideaInputLimitIs400RejectsOverLimitAndPreservesExistingLongDraft() {
        assertEquals(400, MAX_IDEA_INPUT_CHARS)
        assertEquals(MAX_PLAN_NOTE_CHARS, MAX_IDEA_INPUT_CHARS)

        assertTrue(validateIdeaInput("   ") is IdeaValidationResult.Invalid)

        val exact400 = "记".repeat(MAX_IDEA_INPUT_CHARS)
        assertEquals(IdeaValidationResult.Valid, validateIdeaInput(exact400))
        val parsed400 = parseIdeaInput(exact400)
        assertEquals(exact400, parsed400.notes.background)
        assertEquals(MAX_PROJECT_DESC_CHARS, parsed400.description.length)

        val over401 = "记".repeat(MAX_IDEA_INPUT_CHARS + 1)
        val invalidResult = validateIdeaInput(over401)
        assertTrue(invalidResult is IdeaValidationResult.Invalid)
        assertTrue((invalidResult as IdeaValidationResult.Invalid).message.contains("400"))

        // Existing long draft from earlier 800-char limit must round-trip without silent truncation
        val legacyLongDraft = IdeaDraft(idea = "想".repeat(520), customName = "旧草稿", platform = "ANDROID")
        val encoded = json.encodeToString(IdeaDraft.serializer(), legacyLongDraft)
        val decoded = json.decodeFromString(IdeaDraft.serializer(), encoded)
        assertEquals(520, decoded.idea.length)
        assertEquals(legacyLongDraft, decoded)
        assertTrue(validateIdeaInput(decoded.idea) is IdeaValidationResult.Invalid)
    }

    @Test
    fun directIdeaCreationOutcomeKeepsDraftAndExplainsRecoveryWhenSaveNotesFails() {
        val success = resolveDirectIdeaCreationOutcome("自习钟", notesSaved = true)
        assertTrue(success.shouldClearDraft)
        assertTrue(success.shouldNavigateImmediately)
        assertTrue(success.message.contains("自习钟"))

        val failedNotes = resolveDirectIdeaCreationOutcome("自习钟", notesSaved = false)
        assertFalse(failedNotes.shouldClearDraft)
        assertFalse(failedNotes.shouldNavigateImmediately)
        assertTrue(failedNotes.message.contains("自习钟"))
        assertTrue(failedNotes.message.contains("已创建"))
        assertTrue(failedNotes.message.contains("保留"))
    }

    @Test
    fun interviewSupplementsAndFeatureEditsPreserveConfirmedVisualStyle() {
        val original = PlanNotes(
            background = "自习专注记录工具",
            features = "启动25分钟计时\n查看每周专注统计",
            visualStyleId = VISUAL_STYLE_OBSIDIAN_FOCUS,
        )

        val afterAudience = applyInterviewAnswer(original, "audience", "需要备考的在校大学生")
        val afterFlow = applyInterviewAnswer(afterAudience, "flow", "首页点击开始专注，结束后自动写入记录")
        val afterTech = applyInterviewAnswer(afterFlow, "tech", "Kotlin Compose + Room 本地存储")
        val afterAcceptance = applyInterviewAnswer(afterTech, "acceptance", "强停重开后专注记录完整保留")
        val afterFeaturesInterview = applyInterviewAnswer(
            afterAcceptance,
            "features",
            "启动25分钟专注计时\n保存每次专注记录\n按周查看统计",
        )
        assertEquals(VISUAL_STYLE_OBSIDIAN_FOCUS, afterFeaturesInterview.visualStyleId)

        val initialItems = listOf("启动25分钟专注计时", "保存每次专注记录")
        val added = (addFeatureItem(initialItems, "导出本周专注记录") as FeatureEditResult.Success).items
        val renamed = (renameFeatureItem(added, 1, "保存每次专注与中断记录") as FeatureEditResult.Success).items
        val reordered = moveFeatureItem(renamed, 2, 0)
        val removed = removeFeatureItem(reordered, 1)

        val updated = applyUpdatedFeaturesToNotes(afterFeaturesInterview, removed)
        assertEquals(VISUAL_STYLE_OBSIDIAN_FOCUS, updated.visualStyleId)
        assertEquals(afterFeaturesInterview.audience, updated.audience)
        assertEquals(afterFeaturesInterview.flow, updated.flow)
        assertEquals(afterFeaturesInterview.tech, updated.tech)
        assertEquals(afterFeaturesInterview.acceptance, updated.acceptance)
        assertEquals(serializeFeatures(removed), updated.features)
    }
}
