package com.linggou.app.feature.project

import com.linggou.app.core.network.ProjectDetailDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PrecisionTest {

    private val project = ProjectDetailDto(id = 1, name = "X", description = "简要项目介绍")

    @Test
    fun englishSyncFeatureExportsNetworkStrategyInsteadOfOfflineOnly() {
        val notes = PlanNotes(features = "Sync notes between group members")
        val agentsMd = buildAgentPack(project, null, notes).getValue("AGENTS.md")

        assertFalse("English sync feature should not be marked offline-only", agentsMd.contains("首版完全离线"))
        assertTrue(agentsMd.contains("协作/同步"))
        assertTrue(agentsMd.contains("离线模拟仅供开发演示"))
        assertTrue(agentsMd.contains("标明"))
    }

    @Test
    fun networkSignalsCoverChineseAndEnglishSyncCollaborationBackendAndLogin() {
        val cases = listOf(
            "小组成员共享笔记并实时协作",
            "Shared workspace with real-time backend",
            "点击登录后查看个人收藏",
        )
        for (feature in cases) {
            val agentsMd = buildAgentPack(project, null, PlanNotes(features = feature)).getValue("AGENTS.md")
            assertFalse("Expected network strategy for: $feature", agentsMd.contains("首版完全离线"))
        }
    }

    @Test
    fun emptyFeaturesAsksFeaturesInsteadOfFallingBackToBriefSummary() {
        val gap = nextInterviewGap(project, null, PlanNotes())
        assertNotNull(gap)
        assertEquals("features", gap!!.field)

        val concreteDescProject = ProjectDetailDto(
            id = 1,
            name = "X",
            description = "点击提交按钮后保存记录并显示编号",
        )
        val gapWithConcreteDesc = nextInterviewGap(concreteDescProject, null, PlanNotes())
        assertNotNull(gapWithConcreteDesc)
        assertEquals("features", gapWithConcreteDesc!!.field)
    }

    @Test
    fun vagueFeaturesAreFlaggedWhileConcreteManagementSystemFeaturePasses() {
        val vagueCases = listOf(
            "随便",
            "等等",
            "待定",
            "做一个软件",
            "随便做一个",
            "something",
            "TBD",
            "学生管理系统",
        )
        for (vague in vagueCases) {
            val gap = nextInterviewGap(project, null, PlanNotes(features = vague))
            assertNotNull("Expected vague feature gap for: $vague", gap)
            assertEquals("features", gap!!.field)
        }

        val concreteGap = nextInterviewGap(
            project,
            null,
            PlanNotes(features = "在管理系统中点击保存后显示编号"),
        )
        assertNull("Concrete action in management system should not be flagged as vague", concreteGap)
    }

    @Test
    fun negatedConstraintsAreNotTreatedAsDependenciesOrNetworkRequirements() {
        val negatedCases = listOf(
            "记录学习笔记，无需登录",
            "记录学习笔记，不需要登录",
            "本地记录任务，不做多人同步",
            "Create and save notes without login",
        )
        for (feature in negatedCases) {
            val notes = PlanNotes(features = feature)
            val gap = nextInterviewGap(project, null, notes)
            assertNull("Negated constraint should not trigger gap: $feature", gap)

            val agentsMd = buildAgentPack(project, null, notes).getValue("AGENTS.md")
            assertTrue("Negated constraint should keep offline strategy: $feature", agentsMd.contains("首版完全离线"))
        }
    }

    @Test
    fun negatedLoginWithAffirmativeSyncOnlyTriggersSyncQuestion() {
        val notes = PlanNotes(features = "Sync notes between group members without login")
        val gap = nextInterviewGap(project, null, notes)

        assertNotNull(gap)
        assertEquals("tech", gap!!.field)
        assertTrue(gap.question.contains("Sync notes between group members"))
        assertTrue(gap.question.contains("保留哪一版"))
        assertFalse(gap.question.contains("未登录"))
    }

    @Test
    fun techQuestionsAreConcreteSingleQuestionsKeepingTriggerItem() {
        val syncGap = nextInterviewGap(project, null, PlanNotes(features = "Sync notes between group members"))
        assertNotNull(syncGap)
        assertEquals("tech", syncGap!!.field)
        assertTrue(syncGap.question.contains("Sync notes between group members"))
        assertTrue(syncGap.question.contains("保留哪一版"))
        assertFalse(syncGap.question.contains("、"))

        val loginGap = nextInterviewGap(project, null, PlanNotes(features = "点击登录后查看个人清单"))
        assertNotNull(loginGap)
        assertEquals("tech", loginGap!!.field)
        assertTrue(loginGap.question.contains("点击登录后查看个人清单"))
        assertFalse(loginGap.question.contains("、"))

        val payGap = nextInterviewGap(project, null, PlanNotes(features = "点击提交订单并完成支付"))
        assertNotNull(payGap)
        assertEquals("tech", payGap!!.field)
        assertTrue(payGap.question.contains("点击提交订单并完成支付"))
        assertFalse(payGap.question.contains("、"))
    }
}
