package com.linggou.app.feature.project

import com.linggou.app.core.network.ProjectDetailDto
import com.linggou.app.core.network.ProjectTaskDto
import com.linggou.app.core.network.visibleTasks

internal data class AgentWorkDisplayTask(
    val number: String,
    val task: ProjectTaskDto,
    val title: String,
    val assignee: String,
    val features: List<String>,
    val dependencyNumbers: List<String>,
    val blockerTitles: List<String>,
    val scope: String,
    val acceptance: List<String>,
    val instruction: String,
    val isMarked: Boolean,
    val isDone: Boolean,
)

internal data class AgentWorkDisplay(
    val tasks: List<AgentWorkDisplayTask>,
    val plan: AgentWorkPlan,
    val hasConfirmedTasks: Boolean,
    val hasAppliedMarkedPlan: Boolean,
    val pendingUpdate: Boolean,
)

private val AGENT_WORK_LEGACY_AUTO_TITLES = setOf(
    "工作区检查与基础工程骨架搭建",
    "核心数据模型与本地持久化实现",
    "业务服务与调用边界封装",
    "界面打磨、主流程串联与边界兜底",
    "全量构建测试、验收核对与交付产物整理",
)
private val AGENT_WORK_LEGACY_FEATURE_TITLE_REGEX = Regex("""^实现\s*F\d+\s*[:：]""")
private val AGENT_WORK_FEATURE_ID_REGEX = Regex("""^F\d{1,3}$""")
private val AGENT_WORK_METADATA_HINT_REGEX = Regex("""LGWORK1|"version"\s*:|"tasks"\s*:""")
private val AGENT_WORK_CONTROL_CHARS_REGEX = Regex("""[\u0000-\u0008\u000B\u000C\u000E-\u001F\u007F]""")
private val AGENT_WORK_WHITESPACE_REGEX = Regex("""\s+""")

internal fun buildAgentWorkDisplay(
    project: ProjectDetailDto,
    plan: AgentWorkPlan,
): AgentWorkDisplay {
    val visible = visibleTasks(project.tasks, project.collabMode)
        .filter { it.assigneeType == "AGENT" }
    val hasConfirmedTasks = visible.isNotEmpty()
    val hasAppliedMarkedPlan = visible.any { agentWorkInfo(it) != null }

    val keptTasks = plan.tasks.filter { task ->
        val info = agentWorkInfo(task)
        when {
            info != null -> true
            hasAppliedMarkedPlan -> task.assigneeType == "AGENT" && !isLegacyAutoTemplateTask(task)
            else -> false
        }
    }

    val numbersById = LinkedHashMap<Int, String>()
    val numbersByKey = LinkedHashMap<String, String>()
    keptTasks.forEachIndexed { index, task ->
        val number = formatAgentWorkNumber("T", index + 1)
        if (!numbersById.containsKey(task.id)) numbersById[task.id] = number
        val key = agentWorkInfo(task)?.key.orEmpty()
        if (key.isNotBlank() && !numbersByKey.containsKey(key)) numbersByKey[key] = number
    }

    val rawItems = keptTasks.mapIndexed { index, task ->
        val info = agentWorkInfo(task)
        val number = formatAgentWorkNumber("T", index + 1)
        val dependencyNumbers = LinkedHashSet<String>()
        if (info != null) {
            info.dependencies.forEach { key ->
                numbersByKey[key]?.let { dependencyNumbers.add(it) }
            }
        }
        task.dependsOnTaskId?.let { depId ->
            numbersById[depId]?.let { dependencyNumbers.add(it) }
        }
        dependencyNumbers.remove(number)

        val title = agentWorkInline(task.title).ifBlank { "未命名任务" }
        val assignee = agentWorkInline(task.assigneeLabel).ifBlank { "未指派" }
        val features = info?.features.orEmpty()
            .map { agentWorkInline(it) }
            .filter { AGENT_WORK_FEATURE_ID_REGEX.matches(it) }
            .distinct()
        val scope = agentWorkInline(info?.scope.orEmpty()).ifBlank {
            if (info != null) "按 TASKS.md 约束完成本任务，不修改无关模块与公共边界。"
            else "仅完成该手动补充任务，不扩展无关范围。"
        }
        val acceptance = if (info != null) {
            splitAgentWorkLines(info.acceptance).ifEmpty {
                listOf(
                    "实际完成「$title」并通过对应验证。",
                    "相关构建与测试通过并留存结果。",
                )
            }
        } else {
            listOf(
                "实际完成「$title」的正常与异常场景并留存验证结果。",
                "相关构建与测试通过，不跳过实际开发验收。",
            )
        }
        val instruction = if (info != null) {
            stripAgentWorkMetadata(workBriefText(task)).ifBlank {
                stripAgentWorkMetadata(info.instruction)
            }
        } else {
            ""
        }

        AgentWorkDisplayTask(
            number = number,
            task = task,
            title = title,
            assignee = assignee,
            features = features,
            dependencyNumbers = dependencyNumbers.toList(),
            blockerTitles = emptyList(),
            scope = scope,
            acceptance = acceptance,
            instruction = instruction,
            isMarked = info != null,
            isDone = task.isDone,
        )
    }

    val byNumber = rawItems.associateBy { it.number }
    val items = rawItems.map { item ->
        val blockers = item.dependencyNumbers.mapNotNull { depNumber ->
            byNumber[depNumber]?.takeIf { !it.isDone }?.title
        }.distinct()
        item.copy(blockerTitles = blockers)
    }

    return AgentWorkDisplay(
        tasks = items,
        plan = plan,
        hasConfirmedTasks = hasConfirmedTasks,
        hasAppliedMarkedPlan = hasAppliedMarkedPlan,
        pendingUpdate = hasConfirmedTasks && !plan.unchanged,
    )
}

internal fun formatAgentWorkNumber(prefix: String, number: Int): String =
    "$prefix${number.toString().padStart(2, '0')}"

internal fun agentWorkSourceText(source: String): String = when (source.trim().lowercase()) {
    "ai" -> "AI 优化建议"
    "local" -> "本地规则"
    else -> agentWorkInline(source).ifBlank { "本地规则" }
}

internal fun agentWorkInline(raw: String): String =
    agentWorkBlock(raw)
        .replace(AGENT_WORK_WHITESPACE_REGEX, " ")
        .trim()

internal fun agentWorkBlock(raw: String): String {
    if (raw.isBlank()) return ""
    return raw
        .replace("\r\n", "\n")
        .replace("\r", "\n")
        .replace(AGENT_WORK_CONTROL_CHARS_REGEX, "")
        .lines()
        .map { it.trimEnd() }
        .dropWhile { it.isBlank() }
        .dropLastWhile { it.isBlank() }
        .joinToString("\n")
}

internal fun splitAgentWorkLines(raw: String): List<String> =
    agentWorkBlock(raw)
        .lines()
        .map { agentWorkInline(it) }
        .filter { it.isNotBlank() }
        .distinct()

private fun stripAgentWorkMetadata(raw: String): String =
    agentWorkBlock(raw)
        .lines()
        .filterNot { AGENT_WORK_METADATA_HINT_REGEX.containsMatchIn(it) }
        .joinToString("\n")
        .trim()

private fun isLegacyAutoTemplateTask(task: ProjectTaskDto): Boolean {
    val title = agentWorkInline(task.title)
    if (title.isBlank()) return true
    if (title in AGENT_WORK_LEGACY_AUTO_TITLES) return true
    if (AGENT_WORK_LEGACY_FEATURE_TITLE_REGEX.containsMatchIn(title)) return true
    if (title.startsWith("旧任务")) return true
    return false
}
