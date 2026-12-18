package com.linggou.app.feature.project

import com.linggou.app.core.network.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InterviewContractTest {

    private val sampleName = "校园记账助手"
    private val sampleInvite = "INVITE-9988"
    private val sampleOldDesc = "旧项目简介不应直接带入"

    private fun sampleProject(
        name: String = sampleName,
        inviteCode: String = sampleInvite,
        description: String = sampleOldDesc
    ) = ProjectDetailDto(id = 1, name = name, inviteCode = inviteCode, description = description)

    private fun sampleNotes() = PlanNotes(
        audience = "在校大学生",
        features = "记录日常支出\n查看月度统计",
        flow = "首页点记一笔输入金额后返回刷新列表",
        tech = "Android 本地 Room 离线存储",
        acceptance = "新增账单后重启应用仍完整显示",
        background = "原背景",
        reason = "原原因",
        innovation = "原创新",
        schedule = "原排期",
        risk = "原风险"
    )

    @Test
    fun applyInterviewAnswer_updatesOnlyTargetFieldAndTruncatesAt400() {
        assertEquals(listOf("audience", "features", "flow", "tech", "acceptance"), interviewFields)
        val initial = sampleNotes()
        val updated = applyInterviewAnswer(initial, "flow", "新操作路径")
        assertEquals("新操作路径", updated.flow)
        assertEquals("新操作路径", interviewAnswer(updated, "flow"))
        assertEquals(initial.copy(flow = "新操作路径"), updated)

        val truncated = applyInterviewAnswer(initial, "tech", "技".repeat(450))
        assertEquals(400, truncated.tech.length)
        assertEquals(400, interviewAnswer(truncated, "tech").length)
        assertEquals(initial.copy(tech = truncated.tech), truncated)
    }

    @Test
    fun buildInterviewRequest_excludesInviteCodeAlternativesAndOldDescription() {
        val project = sampleProject()
        val notes = sampleNotes()
        val req = buildInterviewRequest(project, notes, "flow", allowAi = false)

        assertEquals("interview:flow", req.field)
        assertEquals(sampleName, req.name)
        assertEquals(notes.flow, req.current)
        assertFalse(req.allowAi)
        assertTrue(req.alternatives.isEmpty())
        assertTrue(req.features.any { "记录日常支出" in it } && req.features.any { "查看月度统计" in it })
        assertTrue("在校大学生" in req.summary)
        assertFalse(sampleInvite in req.summary)
        assertFalse(sampleInvite in req.current)
        assertFalse(sampleOldDesc in req.summary)
        assertFalse(sampleOldDesc in req.current)
        assertTrue(buildInterviewRequest(project, notes, "tech", allowAi = true).allowAi)
    }

    @Test
    fun localPlanAssist_andPrompt_andQuestionValidation() {
        val project = sampleProject()
        val notes = sampleNotes()
        interviewFields.forEach { field ->
            val res = localPlanAssist(buildInterviewRequest(project, notes, field, allowAi = false))
            assertFalse(res.live)
            assertTrue(res.text.isNotBlank())
            assertTrue(validInterviewQuestion(res.text))
        }

        val prompt = planAssistPrompt(buildInterviewRequest(project, notes, "flow", allowAi = true))
        assertTrue(sampleName in prompt)
        assertTrue(notes.flow in prompt)
        assertFalse(sampleInvite in prompt)

        assertTrue(validInterviewQuestion("用户进入首页后第一步点击什么并期望看到什么结果？"))
        assertFalse(validInterviewQuestion("用户第一步点击哪里？提交失败时怎么提示？"))
        assertFalse(validInterviewQuestion("1. 目标用户是谁？\n2. 核心功能有哪些？"))
        assertFalse(validInterviewQuestion("首版支持离线记账并按月统计支出。"))
        assertFalse(validInterviewQuestion(""))
    }

    @Test
    fun buildAgentPack_tasksMdContainsConfirmedFlowTechAndAcceptance() {
        val project = sampleProject(description = "校园记账工具")
        val notes = sampleNotes()
        val tasksMd = extractPackFile(buildAgentPack(project, null, notes), "TASKS.md")
        assertTrue(notes.flow in tasksMd)
        assertTrue(notes.tech in tasksMd)
        assertTrue(notes.acceptance in tasksMd)
    }

    @Test
    fun nextInterviewGap_granularityDecisions() {
        val emptyProj = ProjectDetailDto(id = 1, name = "校园工具", description = "给同学用的小工具")
        val missingFeature = requireNotNull(nextInterviewGap(emptyProj, null, PlanNotes()))
        assertEquals("features", missingFeature.field)
        assertTrue(missingFeature.question.isNotBlank())

        val mgmtProj = ProjectDetailDto(id = 1, name = "社团管理系统", description = "管理系统")
        assertEquals("features", nextInterviewGap(mgmtProj, null, PlanNotes(features = "管理系统"))?.field)

        val vagueProj = ProjectDetailDto(id = 1, name = "自习助手", description = "优化体验")
        assertEquals("features", nextInterviewGap(vagueProj, null, PlanNotes(features = "优化体验"))?.field)

        val simpleProj = ProjectDetailDto(id = 1, name = "时钟按钮", description = "点击按钮显示当前时间")
        assertNull(nextInterviewGap(simpleProj, null, PlanNotes(features = "点击按钮显示当前时间")))

        val syncProj = ProjectDetailDto(id = 1, name = "小组笔记", description = "小组成员同步笔记")
        val syncNotes = PlanNotes(
            audience = "课程小组成员",
            features = "小组成员同步笔记",
            flow = "成员编辑笔记并保存后其他人刷新可见",
            acceptance = "两人编辑后重新进入都能看到最新内容"
        )
        val techGap = requireNotNull(nextInterviewGap(syncProj, null, syncNotes))
        assertEquals("tech", techGap.field)
        assertTrue(techGap.question.isNotBlank())

        assertNull(nextInterviewGap(syncProj, null, syncNotes.copy(tech = "Android 调用现有后端接口同步")))
        assertNull(nextInterviewGap(emptyProj, null, PlanNotes(), skipped = interviewFields.toSet()))
    }

    private fun extractPackFile(pack: Any, target: String): String {
        when (pack) {
            is Map<*, *> -> pack.entries.firstOrNull { it.key?.toString()?.endsWith(target, true) == true }
                ?.value?.toString()?.let { return it }
            is Iterable<*> -> pack.forEach { item ->
                if (item is Pair<*, *> && item.first?.toString()?.endsWith(target, true) == true) return item.second.toString()
                if (item != null && readProp(item, "path", "name", "fileName", "filename")?.endsWith(target, true) == true) {
                    return readProp(item, "content", "body", "text").orEmpty()
                }
            }
            else -> {
                readAnyProp(pack, "files", "entries", "items")?.let { return extractPackFile(it, target) }
                readProp(pack, "tasksMd", "tasks")?.let { return it }
            }
        }
        error("Missing $target in ${pack.javaClass.name}")
    }

    private fun readAnyProp(obj: Any, vararg names: String): Any? {
        val methods = obj.javaClass.methods + obj.javaClass.declaredMethods
        return names.firstNotNullOfOrNull { n ->
            val p = "get${n.replaceFirstChar { it.uppercase() }}"
            methods.firstOrNull { it.parameterCount == 0 && (it.name == p || it.name.startsWith("$p$")) }
                ?.apply { runCatching { isAccessible = true } }?.invoke(obj)
        }
    }

    private fun readProp(obj: Any, vararg names: String): String? = readAnyProp(obj, *names)?.toString()
}
