package com.linggou.app.feature.project

import com.linggou.app.core.network.ProjectDetailDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DetailTest {

    private val project = ProjectDetailDto(id = 1, name = "X", description = "简要项目介绍")

    @Test
    fun networkStrategyDoesNotAssertCollaborationForLoginOnlyFeature() {
        val notes = PlanNotes(features = "点击登录后查看个人收藏")
        val agentsMd = buildAgentPack(project, null, notes).getValue("AGENTS.md")

        assertFalse(agentsMd.contains("首版完全离线"))
        assertFalse(agentsMd.contains("已明确涉及协作"))
        assertFalse(agentsMd.contains("须实际实现对应的协作/同步"))
        assertTrue(agentsMd.contains("PRD.md"))
        assertTrue(agentsMd.contains("协作/同步"))
        assertTrue(agentsMd.contains("离线模拟仅供开发演示"))
        assertTrue(agentsMd.contains("标明"))
    }

    @Test
    fun independentActionAndFeedbackFeaturesPassDirectlyInChineseAndEnglish() {
        val chineseNotes = PlanNotes(features = "点击按钮显示当前时间\n点击开关切换深色模式")
        assertNull(nextInterviewGap(project, null, chineseNotes))

        val englishNotes = PlanNotes(
            features = "Tap a button to show current time\nTap a switch to toggle dark mode",
        )
        assertNull(nextInterviewGap(project, null, englishNotes))
    }

    @Test
    fun independentActionAndFeedbackFeaturesStillCheckTechDependency() {
        val notes = PlanNotes(features = "点击按钮显示当前时间\n点击登录后显示个人主页")
        val gap = checkNotNull(nextInterviewGap(project, null, notes))

        assertEquals("tech", gap.field)
    }

    @Test
    fun multiFeatureCrudAndMixedListsStillAskPlainFlowAndAcceptanceQuestions() {
        val crudNotes = PlanNotes(features = "添加书籍\n搜索书籍")
        val flowGap = checkNotNull(nextInterviewGap(project, null, crudNotes))
        assertEquals("flow", flowGap.field)
        assertFalse(flowGap.question.contains("空状态"))
        assertFalse(flowGap.question.contains("失败分支"))

        val acceptanceGap = checkNotNull(
            nextInterviewGap(project, null, crudNotes, skipped = setOf("flow")),
        )
        assertEquals("acceptance", acceptanceGap.field)
        assertFalse(acceptanceGap.question.contains("空状态"))
        assertFalse(acceptanceGap.question.contains("失败分支"))
        assertFalse(acceptanceGap.question.contains("边界校验"))

        val mixedNotes = PlanNotes(features = "点击按钮显示当前时间\n添加书籍")
        val mixedGap = checkNotNull(nextInterviewGap(project, null, mixedNotes))
        assertEquals("flow", mixedGap.field)
    }

    @Test
    fun objectOnlyFeaturesAreFlaggedWhileReviewAndStatsAreAccepted() {
        for (objectOnly in listOf("课程表", "校园二手书")) {
            val gap = nextInterviewGap(project, null, PlanNotes(features = objectOnly))
            assertNotNull("Object-only feature should ask for concrete actions: $objectOnly", gap)
            assertEquals("features", gap?.field)
        }

        for (accepted in listOf("七日回顾", "心情统计")) {
            val gap = nextInterviewGap(project, null, PlanNotes(features = accepted))
            assertNull("Concise review/stats feature should be accepted: $accepted", gap)
        }
    }
}
