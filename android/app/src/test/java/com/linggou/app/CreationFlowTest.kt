package com.linggou.app.feature.project

import com.linggou.app.core.network.MoodboardItemDto
import com.linggou.app.core.network.ProjectDetailDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CreationFlowTest {

    @Test
    fun extractSafeProjectName_handlesCustomLeadInPunctuationAndFallback() {
        assertEquals("自习专注钟", extractSafeProjectName("随便写点什么", customName = "  自习专注钟  "))
        assertEquals("校园二手书工具", extractSafeProjectName("我想做一个校园二手书工具，支持扫码录入书籍"))
        assertEquals("每日喝水打卡", extractSafeProjectName("\n  - 每日喝水打卡\n  - 统计达标天数"))
        assertEquals("未命名作品", extractSafeProjectName("   !!!  "))
        assertEquals("未命名作品", extractSafeProjectName(""))

        val emojiPrefix = "a".repeat(MAX_PROJECT_NAME_CHARS - 1) + "🚀"
        val clipped = extractSafeProjectName(emojiPrefix)
        assertTrue(clipped.length <= MAX_PROJECT_NAME_CHARS)
        assertFalse(clipped.last().isHighSurrogate())
    }

    @Test
    fun parseIdeaInput_extractsConcreteFeaturesAndKeepsLongOrVagueTextInBackgroundOnly() {
        val multiLine = """
            面向在校大学生的轻量化自习记录工具
            - 点击开始按钮启动25分钟专注计时
            - 计时结束后保存专注记录
            - 按周查看专注时长统计
            - 按周查看专注时长统计
        """.trimIndent()
        val parsedMulti = parseIdeaInput(multiLine)
        assertEquals("面向在校大学生的轻量化自习记录工具", parsedMulti.projectName)
        assertTrue(parsedMulti.notes.background.contains("轻量化自习记录工具"))
        assertEquals(
            listOf(
                "点击开始按钮启动25分钟专注计时",
                "计时结束后保存专注记录",
                "按周查看专注时长统计",
            ),
            parsedMulti.extractedFeatures,
        )
        assertEquals(parsedMulti.extractedFeatures.joinToString("\n"), parsedMulti.notes.features)

        // Single concise concrete action + feedback sentence needs no follow-up interview gap
        val simpleParsed = parseIdeaInput("点击按钮显示当前时间")
        assertEquals(listOf("点击按钮显示当前时间"), simpleParsed.extractedFeatures)
        val simpleProj = ProjectDetailDto(id = 1, name = simpleParsed.projectName, description = simpleParsed.description)
        assertNull(nextInterviewGap(simpleProj, null, simpleParsed.notes))

        // Long narrative paragraph must NOT become a single feature item
        val longNarrative = "我想做一个给大学生用的校园生活助手，因为大家平时课程表和作业信息太分散，经常忘记重要截止时间，希望能用一个简单好用的工具提升日常效率，以后还可以加入更多社交玩法等等。"
        val parsedLong = parseIdeaInput(longNarrative)
        assertTrue(parsedLong.extractedFeatures.isEmpty())
        assertEquals("", parsedLong.notes.features)
        assertTrue(parsedLong.notes.background.isNotBlank())
        assertTrue(parsedLong.description.length <= MAX_PROJECT_DESC_CHARS)
        val longProj = ProjectDetailDto(id = 2, name = parsedLong.projectName, description = parsedLong.description)
        assertEquals("features", nextInterviewGap(longProj, null, parsedLong.notes)?.field)

        // Vague short text stays in background only
        val parsedVague = parseIdeaInput("做一个校园管理系统，优化体验等等")
        assertTrue(parsedVague.extractedFeatures.isEmpty())
        assertEquals("", parsedVague.notes.features)
        assertTrue(parsedVague.notes.background.contains("校园管理系统"))
    }

    @Test
    fun featureEditorOperations_validateDeduplicateReorderAndPreserveOtherNotes() {
        val start = listOf("扫码录入课程笔记", "按课程标签筛选笔记")

        val added = addFeatureItem(start, " - 导出本周复习清单 ")
        assertTrue(added is FeatureEditResult.Success)
        val afterAdd = (added as FeatureEditResult.Success).items
        assertEquals(listOf("扫码录入课程笔记", "按课程标签筛选笔记", "导出本周复习清单"), afterAdd)

        assertTrue(addFeatureItem(afterAdd, "  ") is FeatureEditResult.Invalid)
        assertTrue(addFeatureItem(afterAdd, "记") is FeatureEditResult.Invalid)
        assertTrue(addFeatureItem(afterAdd, "功".repeat(MAX_FEATURE_ITEM_LENGTH + 1)) is FeatureEditResult.Invalid)
        assertTrue(addFeatureItem(afterAdd, "扫码录入课程笔记") is FeatureEditResult.Invalid)

        val renamed = renameFeatureItem(afterAdd, 1, "按学院与课程筛选笔记")
        assertTrue(renamed is FeatureEditResult.Success)
        val afterRename = (renamed as FeatureEditResult.Success).items
        assertEquals("按学院与课程筛选笔记", afterRename[1])
        assertTrue(renameFeatureItem(afterRename, 1, "扫码录入课程笔记") is FeatureEditResult.Invalid)
        assertTrue(renameFeatureItem(afterRename, 0, "扫码录入课程笔记") is FeatureEditResult.Success)

        val moved = moveFeatureItem(afterRename, 2, 0)
        assertEquals(listOf("导出本周复习清单", "扫码录入课程笔记", "按学院与课程筛选笔记"), moved)
        assertTrue(hasFeatureChanges(afterRename, moved))
        assertEquals(moved, moveFeatureItem(moved, 0, -1))

        val removed = removeFeatureItem(moved, 1)
        assertEquals(listOf("导出本周复习清单", "按学院与课程筛选笔记"), removed)
        assertEquals(removed, removeFeatureItem(removed, 9))

        // Total 400-char cap enforcement
        val fullItems = (1..8).map { idx -> "功能$idx" + "a".repeat(45) }
        assertTrue(addFeatureItem(fullItems, "超出总上限的新功能项") is FeatureEditResult.Invalid)

        // Writing back features preserves all other PlanNotes fields
        val originalNotes = PlanNotes(
            audience = "在校本科生",
            reason = "轻量可控",
            innovation = "离线优先",
            flow = "扫码后自动归档到对应课程",
            tech = "Android Room 本地存储",
            schedule = "第一周完成核心录入",
            acceptance = "重启后历史笔记完整保留",
            risk = "图片体积过大",
            background = "整理课堂板书笔记",
            features = serializeFeatures(start),
        )
        val updatedNotes = originalNotes.copy(features = serializeFeatures(removed))
        assertEquals(originalNotes.copy(features = "导出本周复习清单\n按学院与课程筛选笔记"), updatedNotes)
    }

    @Test
    fun creationProgress_reflectsRealGapsLegacyBriefAndNextSteps() {
        // 1. Empty project -> EDIT_FEATURES
        val emptyProj = ProjectDetailDto(id = 1, name = "课堂助手", description = "给同学用的小工具")
        val emptyProgress = buildCreationProgress(emptyProj, null, PlanNotes())
        assertEquals(CreationNextAction.EDIT_FEATURES, emptyProgress.nextAction)
        assertTrue(emptyProgress.gaps.any { it.field == "features" })

        // 2. Legacy project with brief features only -> loads effective features and detects real flow/acceptance gaps
        val legacyProj = ProjectDetailDto(
            id = 2,
            name = "校园记账",
            description = "记录学生日常开销\n首版功能　记录支出金额、查看月度统计",
        )
        val legacyProgress = buildCreationProgress(legacyProj, null, PlanNotes())
        assertEquals(listOf("记录支出金额", "查看月度统计"), legacyProgress.features)
        assertEquals(AgentPackFeatureSource.BRIEF, legacyProgress.featureSource)
        assertEquals(CreationNextAction.FILL_GAPS, legacyProgress.nextAction)
        assertEquals(listOf("flow", "acceptance"), legacyProgress.gaps.map { it.field })

        // 3. Ready planning without moodboard -> OPEN_VISUAL_DESIGN
        val completeNotes = PlanNotes(
            features = "记录支出金额\n查看月度统计",
            flow = "首页点击记一笔输入金额并保存后刷新月度图表",
            acceptance = "新增支出后重启应用列表与总额保持一致",
            tech = "Android Room 本地离线存储",
        )
        val visualProgress = buildCreationProgress(legacyProj, null, completeNotes)
        assertTrue(visualProgress.gaps.isEmpty())
        assertEquals(CreationNextAction.OPEN_VISUAL_DESIGN, visualProgress.nextAction)

        // 4. Ready planning with moodboard -> EXPORT_AGENT_PACK
        val withMoodboard = legacyProj.copy(
            moodboard = listOf(
                MoodboardItemDto(
                    id = 10,
                    uiExampleId = 1,
                    title = "极简账本卡片",
                    techStack = "Compose",
                    coverImageUrl = "/seed/demo.svg",
                ),
            ),
        )
        val readyProgress = buildCreationProgress(withMoodboard, null, completeNotes)
        assertTrue(readyProgress.gaps.isEmpty())
        assertEquals(CreationNextAction.EXPORT_AGENT_PACK, readyProgress.nextAction)
    }

    @Test
    fun draftScopeKey_isolatesOfflineOnlineUrlsAndUsers() {
        val offline = draftScopeKey(offlineMode = true, baseUrl = "http://10.0.2.2:3000/", userId = 1)
        val onlineA1 = draftScopeKey(offlineMode = false, baseUrl = "http://10.0.2.2:3000/", userId = 1)
        val onlineA1Normalized = draftScopeKey(offlineMode = false, baseUrl = "HTTP://10.0.2.2:3000", userId = 1)
        val onlineA2 = draftScopeKey(offlineMode = false, baseUrl = "http://10.0.2.2:3000/", userId = 2)
        val onlineB1 = draftScopeKey(offlineMode = false, baseUrl = "https://api.example.com/", userId = 1)

        assertEquals("offline", offline)
        assertEquals(onlineA1, onlineA1Normalized)
        assertTrue(onlineA1 != offline)
        assertTrue(onlineA1 != onlineA2)
        assertTrue(onlineA1 != onlineB1)
    }
}
