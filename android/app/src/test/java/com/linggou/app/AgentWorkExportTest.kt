package com.linggou.app.feature.project

import com.linggou.app.core.network.MoodboardItemDto
import com.linggou.app.core.network.PageSkillDto
import com.linggou.app.core.network.ProjectDetailDto
import com.linggou.app.core.network.ProjectMemberDto
import com.linggou.app.core.network.ProjectTaskDto
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AgentWorkExportTest {

    @Test
    fun confirmedAssigneeChangeStaysConsistentBetweenAgentPackAndPlanChapter() {
        val notes = PlanNotes(
            features = "发布失物信息\n按关键词搜索",
            acceptance = "名称为空时不能发布，合法记录刷新后可见",
        )
        val base = createProject(description = "校园失物招领工具")
        val firstPlan = planAgentWork(base, null, notes)
        assertTrue("Expected local plan tasks", firstPlan.tasks.isNotEmpty())

        val reassigned = firstPlan.tasks.mapIndexed { index, task ->
            if (index == 0) task.copy(assigneeLabel = "复核负责人-改派") else task
        }
        val applied = base.copy(tasks = reassigned)
        val files = buildAgentPack(applied, null, notes)
        val scheduleBody = buildPlan(applied, null, notes)
            .first { it.title == "排期与分工" }
            .body

        val tasksDoc = files.getValue("TASKS.md")
        assertTrue(tasksDoc.contains("复核负责人-改派"))
        assertTrue(scheduleBody.contains("复核负责人-改派"))

        val firstTitle = reassigned.first().title.trim()
        assertTrue(tasksDoc.contains(firstTitle))
        assertTrue(scheduleBody.contains(firstTitle))
        assertTrue(tasksDoc.contains("T01"))
        assertTrue(scheduleBody.contains("T01"))
    }

    @Test
    fun tasksAndPlanShowMultipleDependenciesWithMatchingTaskNumbers() {
        val notes = PlanNotes(features = "发布失物信息\n按关键词搜索")
        val base = createProject(description = "校园失物招领工具")
        val applied = base.copy(tasks = planAgentWork(base, null, notes).tasks)
        val files = buildAgentPack(applied, null, notes)
        val scheduleBody = buildPlan(applied, null, notes)
            .first { it.title == "排期与分工" }
            .body

        val tasksDoc = files.getValue("TASKS.md")
        assertTrue(tasksDoc.contains("T01"))
        assertTrue(tasksDoc.contains("前置依赖：T") || tasksDoc.contains("**前置依赖**：T"))
        assertTrue(scheduleBody.contains("前置依赖："))
        val acceptanceDoc = files.getValue("ACCEPTANCE.md")
        assertTrue(acceptanceDoc.contains("T01"))
        assertTrue(acceptanceDoc.contains("按任务编号验收"))
    }

    @Test
    fun markedPlanIncludesManualTaskTitleAndAssigneeWithoutSecretsOrMetadata() {
        val notes = PlanNotes(features = "发布失物信息\n按关键词搜索")
        val base = createProject(
            description = "校园失物招领工具",
            members = listOf(
                ProjectMemberDto(
                    userId = 77,
                    nickname = "成员隐私昵称",
                    account = "private_member_acct",
                ),
            ),
        )
        val applied = base.copy(tasks = planAgentWork(base, null, notes).tasks)
        val manualTask = ProjectTaskDto(
            id = 9001,
            title = "人工补充验收脚本",
            assigneeType = "AGENT",
            assigneeLabel = "同学小李",
            agentBrief = "SECRET_MANUAL_BRIEF_DO_NOT_EXPORT",
            dependsOnTaskId = applied.tasks.first().id,
            sortOrder = 999,
        )
        val withManual = applied.copy(tasks = applied.tasks + manualTask)

        val files = buildAgentPack(withManual, null, notes)
        val scheduleBody = buildPlan(withManual, null, notes)
            .first { it.title == "排期与分工" }
            .body
        val tasksDoc = files.getValue("TASKS.md")
        val allContent = files.values.joinToString("\n") + "\n" + scheduleBody

        assertTrue(tasksDoc.contains("人工补充验收脚本"))
        assertTrue(tasksDoc.contains("同学小李"))
        assertTrue(scheduleBody.contains("人工补充验收脚本"))
        assertTrue(scheduleBody.contains("同学小李"))

        listOf(
            "SECRET_MANUAL_BRIEF_DO_NOT_EXPORT",
            "LGWORK1",
            "成员隐私昵称",
            "private_member_acct",
        ).forEach { forbidden ->
            assertFalse("Should not export: $forbidden", allContent.contains(forbidden))
        }
        withManual.tasks.forEach { task ->
            val rawBrief = task.agentBrief.orEmpty()
            if (rawBrief.isNotBlank()) {
                assertFalse("Raw agentBrief leaked", allContent.contains(rawBrief))
            }
        }
    }

    @Test
    fun legacyUnmarkedTaskDoesNotEnterAgentPack() {
        val notes = PlanNotes(features = "发布失物信息\n按关键词搜索")
        val project = createProject(
            tasks = listOf(
                ProjectTaskDto(
                    id = 11,
                    title = "旧任务初始化脚手架",
                    agentBrief = "旧任务指令BRIEF_LEGACY_99",
                ),
            ),
        )

        val files = buildAgentPack(project, null, notes)
        val allContent = files.values.joinToString("\n")
        assertFalse(allContent.contains("旧任务初始化脚手架"))
        assertFalse(allContent.contains("旧任务指令BRIEF_LEGACY_99"))
        assertFalse(allContent.contains("LGWORK1"))
    }

    @Test
    fun noConfirmedTasksUsesLocalDefaultInPackAndMarksPlanAsNoVisibleTasks() {
        val notes = PlanNotes(features = "发布失物信息\n按关键词搜索")
        val project = createProject(description = "校园失物招领工具")

        val files = buildAgentPack(project, null, notes)
        val tasksDoc = files.getValue("TASKS.md")
        val scheduleBody = buildPlan(project, null, notes)
            .first { it.title == "排期与分工" }
            .body

        assertTrue(tasksDoc.contains("T01"))
        assertTrue(tasksDoc.contains("本地默认分工"))
        assertTrue(scheduleBody.contains("暂无可见任务"))
    }

    @Test
    fun changedFeaturesShowPendingUpdatePreviewInsteadOfPretendingConfirmed() {
        val notes = PlanNotes(features = "发布失物信息\n按关键词搜索")
        val base = createProject(description = "校园失物招领工具")
        val applied = base.copy(tasks = planAgentWork(base, null, notes).tasks)
        val changedNotes = PlanNotes(features = "发布失物信息\n按关键词搜索\n导出失物清单")

        val files = buildAgentPack(applied, null, changedNotes)
        val tasksDoc = files.getValue("TASKS.md")
        val scheduleBody = buildPlan(applied, null, changedNotes)
            .first { it.title == "排期与分工" }
            .body

        assertTrue(tasksDoc.contains("待更新"))
        assertTrue(scheduleBody.contains("待更新"))
    }

    private fun createProject(
        id: Int = 1,
        name: String = "校园失物招领",
        description: String = "",
        platform: String = "ANDROID",
        tasks: List<ProjectTaskDto> = emptyList(),
        members: List<ProjectMemberDto> = emptyList(),
        moodboard: List<MoodboardItemDto> = emptyList(),
        pageSkill: PageSkillDto? = null,
    ): ProjectDetailDto = ProjectDetailDto(
        id = id,
        name = name,
        description = description,
        platform = platform,
        collabMode = "SOLO_AGENTS",
        tasks = tasks,
        members = members,
        moodboard = moodboard,
        pageSkill = pageSkill,
    )
}
