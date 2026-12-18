package com.linggou.app.feature.project

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.linggou.app.core.designsystem.ApricotPrimaryButton
import com.linggou.app.core.designsystem.LingGouColors
import com.linggou.app.core.designsystem.PorcelainCard
import com.linggou.app.core.designsystem.StringersMotion
import com.linggou.app.core.local.SessionState
import com.linggou.app.core.network.ProjectDetailDto
import com.linggou.app.core.network.ProjectTaskDto
import com.linggou.app.core.network.computeProgress
import com.linggou.app.core.network.visibleTasks

internal data class AgentWorkPreview(
    val projectId: Int,
    val plan: AgentWorkPlan,
    val baseTasks: List<ProjectTaskDto>,
    val projectSnapshot: String,
    val requirementSnapshot: String,
)

private val FIXED_AGENT_ROLES = listOf("主 Agent", "实现者 A", "实现者 B", "审查者")
private const val AGENT_WORK_META_PREFIX = "LGWORK1:"

internal fun agentRoleOptions(project: ProjectDetailDto): List<String> {
    val existing = buildList {
        addAll(project.agentRoles)
        project.tasks
            .filter { it.assigneeType == "AGENT" }
            .forEach { add(it.assigneeLabel) }
    }.map { it.trim() }.filter { it.isNotBlank() }
    return (FIXED_AGENT_ROLES + existing).distinct()
}

internal fun agentTasksOf(project: ProjectDetailDto): List<ProjectTaskDto> =
    visibleTasks(project.tasks, project.collabMode)
        .filter { it.assigneeType == "AGENT" }
        .sortedWith(compareBy<ProjectTaskDto>({ it.sortOrder }, { it.id }))

internal fun taskNumber(index: Int): String = "T" + (index + 1).toString().padStart(2, '0')

internal fun agentTaskNumbers(tasks: List<ProjectTaskDto>): Map<Int, String> =
    tasks.mapIndexed { index, task -> task.id to taskNumber(index) }.toMap()

internal fun hasProductFeatures(
    project: ProjectDetailDto,
    origin: PlanOrigin?,
    notes: PlanNotes?,
): Boolean {
    if (notes == null) return false
    return runCatching {
        resolveAgentPackPlanContext(project, origin, notes).features.any { it.isNotBlank() }
    }.getOrDefault(false)
}

internal fun agentProjectSnapshot(project: ProjectDetailDto): String {
    val tasks = project.tasks.sortedWith(compareBy<ProjectTaskDto>({ it.sortOrder }, { it.id }))
    return buildString {
        append(project.id).append('|')
            .append(project.name).append('|')
            .append(project.platform).append('|')
            .append(project.collabMode).append('|')
            .append(project.description)
        tasks.forEach { task ->
            append('\n').append(task.id).append('|')
                .append(task.title).append('|')
                .append(task.priority).append('|')
                .append(task.isDone).append('|')
                .append(task.assigneeType).append('|')
                .append(task.assigneeLabel).append('|')
                .append(task.dependsOnTaskId).append('|')
                .append(task.sortOrder).append('|')
                .append(task.agentBrief)
        }
    }
}

internal fun agentRequirementSnapshot(
    project: ProjectDetailDto,
    origin: PlanOrigin?,
    notes: PlanNotes?,
): String {
    if (notes == null) return ""
    val context = runCatching { resolveAgentPackPlanContext(project, origin, notes) }.getOrNull()
        ?: return ""
    return buildString {
        append(context.projectName).append('|')
            .append(context.platformName).append('|')
            .append(context.durationName).append('|')
            .append(context.features.joinToString("\u001f")).append('|')
            .append(context.briefAcceptances.joinToString("\u001f")).append('|')
            .append(context.proposalAcceptances.joinToString("\u001f")).append('|')
            .append(notes.features).append('|')
            .append(notes.flow).append('|')
            .append(notes.tech).append('|')
            .append(notes.acceptance).append('|')
            .append(notes.visualStyleId)
    }
}

internal fun agentTaskCopyText(
    task: ProjectTaskDto,
    number: String,
    orderedTasks: List<ProjectTaskDto>,
): String {
    val info = agentWorkInfo(task)
    val rawBrief = workBriefText(task).trim()
    val brief = rawBrief.lineSequence()
        .dropWhile { it.trimStart().startsWith(AGENT_WORK_META_PREFIX) }
        .joinToString("\n")
        .trim()
    val acceptance = info?.acceptance?.trim().orEmpty()
    val scope = info?.scope?.trim().orEmpty().ifBlank { "未注明" }
    val instruction = brief.ifBlank {
        info?.instruction?.trim().orEmpty().ifBlank { "暂无指令" }
    }
    return buildList {
        add("$number · ${task.title}")
        add("前置：${dependencyLabel(task, orderedTasks)}")
        add("范围：$scope")
        add("指令：$instruction")
        if (acceptance.isBlank()) {
            add("验收：未注明")
        } else if (!instruction.contains(acceptance)) {
            add("验收：$acceptance")
        }
    }.joinToString("\n")
}

private fun dependencyNumbers(task: ProjectTaskDto, orderedTasks: List<ProjectTaskDto>): List<String> {
    val info = agentWorkInfo(task) ?: return emptyList()
    if (info.dependencies.isEmpty()) return emptyList()
    val keyToNumber = buildMap {
        orderedTasks.forEachIndexed { index, item ->
            val key = agentWorkInfo(item)?.key
            if (!key.isNullOrBlank()) put(key, taskNumber(index))
        }
    }
    val mapped = info.dependencies.mapNotNull { keyToNumber[it] }.distinct()
    val unknown = info.dependencies.count { it !in keyToNumber }
    return mapped + if (unknown > 0) listOf("另有 $unknown 项前置") else emptyList()
}

internal fun dependencyLabel(task: ProjectTaskDto, orderedTasks: List<ProjectTaskDto>): String {
    val info = agentWorkInfo(task)
    if (info != null) {
        return dependencyNumbers(task, orderedTasks).joinToString("、").ifBlank { "无" }
    }
    val dependencyId = task.dependsOnTaskId ?: return "无"
    val index = orderedTasks.indexOfFirst { it.id == dependencyId }
    return if (index >= 0) taskNumber(index) else "无"
}

@Composable
internal fun AgentWorkCard(
    project: ProjectDetailDto,
    notes: PlanNotes?,
    origin: PlanOrigin?,
    planning: Boolean,
    onPlan: () -> Unit,
    onFillFeatures: () -> Unit,
    onToggleDone: (ProjectTaskDto) -> Unit,
    onInspect: (ProjectTaskDto) -> Unit,
    onAddTask: () -> Unit,
    onBlockedMessage: (String) -> Unit,
) {
    val tasks = remember(project.tasks, project.collabMode) { agentTasksOf(project) }
    val blockersByTask = remember(tasks) {
        tasks.associate { it.id to workBlockers(it, tasks) }
    }
    val numbersById = remember(tasks) { agentTaskNumbers(tasks) }
    val available = remember(tasks, blockersByTask) {
        tasks.filter { !it.isDone && blockersByTask[it.id].orEmpty().isEmpty() }
    }
    val upcoming = remember(tasks, blockersByTask) {
        tasks.filter { !it.isDone && blockersByTask[it.id].orEmpty().isNotEmpty() }
    }
    val completed = remember(tasks) { tasks.filter { it.isDone } }
    val progress = remember(project.tasks, project.collabMode) {
        computeProgress(project.tasks, project.collabMode)
    }
    val evaluatedPlan = remember(project, notes, origin) {
        if (notes == null) {
            null
        } else {
            runCatching { planAgentWork(project, origin, notes) }.getOrNull()
        }
    }
    val reason = remember(evaluatedPlan, tasks) {
        val plan = evaluatedPlan ?: return@remember ""
        when {
            plan.reason.isBlank() -> ""
            tasks.isNotEmpty() && !plan.unchanged -> "需求有变化，请更新分工"
            else -> plan.reason
        }
    }
    val featuresMissing = remember(project, notes, origin) {
        notes != null && !hasProductFeatures(project, origin, notes)
    }
    var showUpcoming by remember(project.id) { mutableStateOf(false) }
    var showCompleted by remember(project.id) { mutableStateOf(false) }

    PorcelainCard(
        cornerRadius = 26.dp,
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = StringersMotion.ContentSizeSpring),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "任务分工",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = LingGouColors.EspressoInk,
                )
                Row(
                    modifier = Modifier
                        .heightIn(min = 40.dp)
                        .clip(CircleShape)
                        .background(LingGouColors.AlmondTile)
                        .clickable(enabled = !planning, role = Role.Button, onClick = onPlan)
                        .padding(horizontal = 11.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (!planning) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = LingGouColors.SunsetApricot,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                    }
                    Text(
                        text = when {
                            planning -> "生成中..."
                            tasks.isNotEmpty() -> "更新分工"
                            else -> "生成分工"
                        },
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (planning) LingGouColors.WarmTaupe else LingGouColors.EspressoInk,
                    )
                }
            }

            if (reason.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = reason,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = LingGouColors.WarmTaupe,
                )
            }

            if (featuresMissing) {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(LingGouColors.AlmondTile)
                        .padding(start = 10.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "尚未填写首版功能，补充后分工更准确",
                        fontSize = 12.sp,
                        color = LingGouColors.WarmTaupe,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onFillFeatures) {
                        Text("补充功能", color = LingGouColors.SunsetApricot, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            if (tasks.isEmpty()) {
                Text(
                    text = "暂无 AI 分工任务，点击「生成分工」或「+ 添加任务」。",
                    fontSize = 12.sp,
                    color = LingGouColors.WarmTaupe,
                )
            } else {
                if (available.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        available.forEach { task ->
                            AgentTaskRow(
                                number = numbersById[task.id] ?: "T--",
                                task = task,
                                blockers = emptyList(),
                                onToggleDone = { onToggleDone(task) },
                                onInspect = { onInspect(task) },
                                onBlockedToggle = {},
                            )
                        }
                    }
                } else {
                    Text(
                        text = "当前暂无可做任务，可展开下方分组查看。",
                        fontSize = 12.sp,
                        color = LingGouColors.WarmTaupe,
                    )
                }

                if (upcoming.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    AgentSectionHeader(
                        title = "后续任务 · ${upcoming.size} 项",
                        expanded = showUpcoming,
                        onClick = { showUpcoming = !showUpcoming },
                    )
                    if (showUpcoming) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            upcoming.forEach { task ->
                                val blockers = blockersByTask[task.id].orEmpty()
                                AgentTaskRow(
                                    number = numbersById[task.id] ?: "T--",
                                    task = task,
                                    blockers = blockers,
                                    onToggleDone = { onToggleDone(task) },
                                    onInspect = { onInspect(task) },
                                    onBlockedToggle = {
                                        onBlockedMessage("需先完成：${blockers.joinToString("、")}")
                                    },
                                )
                            }
                        }
                    }
                }

                if (completed.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    AgentSectionHeader(
                        title = "已完成 · ${completed.size} 项",
                        expanded = showCompleted,
                        onClick = { showCompleted = !showCompleted },
                    )
                    if (showCompleted) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            completed.forEach { task ->
                                AgentTaskRow(
                                    number = numbersById[task.id] ?: "T--",
                                    task = task,
                                    blockers = emptyList(),
                                    onToggleDone = { onToggleDone(task) },
                                    onInspect = { onInspect(task) },
                                    onBlockedToggle = {},
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "完成度 $progress%",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = LingGouColors.JadeSignal,
                )
                TextButton(onClick = onAddTask) {
                    Text("+ 添加任务", color = LingGouColors.SunsetApricot, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun AgentSectionHeader(
    title: String,
    expanded: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = if (expanded) Icons.Rounded.KeyboardArrowDown else Icons.Rounded.KeyboardArrowRight,
            contentDescription = if (expanded) "收起" else "展开",
            tint = LingGouColors.WarmTaupe,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = title,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = LingGouColors.WarmTaupe,
        )
    }
}

@Composable
private fun AgentTaskRow(
    number: String,
    task: ProjectTaskDto,
    blockers: List<String>,
    onToggleDone: () -> Unit,
    onInspect: () -> Unit,
    onBlockedToggle: () -> Unit,
) {
    val isBlocked = !task.isDone && blockers.isNotEmpty()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClick = onInspect)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .clickable(role = Role.Checkbox) {
                    if (isBlocked) onBlockedToggle() else onToggleDone()
                },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(if (task.isDone) LingGouColors.JadeSignal else Color.Transparent)
                    .border(
                        width = 1.5.dp,
                        color = when {
                            task.isDone -> LingGouColors.JadeSignal
                            isBlocked -> LingGouColors.MutedTaupe.copy(alpha = 0.55f)
                            else -> LingGouColors.MutedTaupe
                        },
                        shape = CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (task.isDone) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "完成",
                        tint = LingGouColors.OnPrimaryInk,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
        }
        Text(
            text = number,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (task.isDone) LingGouColors.MutedTaupe else LingGouColors.JadeSignal,
            modifier = Modifier.width(30.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = task.title,
                fontSize = 13.sp,
                color = if (task.isDone) LingGouColors.WarmTaupe else LingGouColors.EspressoInk,
                textDecoration = if (task.isDone) TextDecoration.LineThrough else TextDecoration.None,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (isBlocked) {
                Text(
                    text = "需先完成：${blockers.joinToString("、")}",
                    fontSize = 10.sp,
                    color = LingGouColors.MutedTaupe,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        AgentRoleBadge(task.assigneeLabel)
    }
}

@Composable
internal fun AgentRoleBadge(label: String, modifier: Modifier = Modifier) {
    val (background, foreground) = when {
        label == "主 Agent" || label == "AI 优化" -> LingGouColors.ApricotWash to LingGouColors.SunsetApricot
        label == "审查者" -> LingGouColors.JadeWash to LingGouColors.JadeSignal
        label.startsWith("实现者") -> LingGouColors.ActivePillFill to Color.White
        else -> LingGouColors.AlmondTile to LingGouColors.WarmTaupe
    }
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(background)
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            color = foreground,
            maxLines = 1,
        )
    }
}

@Composable
internal fun AgentTaskDetailDialog(
    task: ProjectTaskDto,
    number: String,
    orderedTasks: List<ProjectTaskDto>,
    roleOptions: List<String>,
    onReassign: (String) -> Unit,
    onCopyBrief: () -> Unit,
    onDismiss: () -> Unit,
) {
    val info = agentWorkInfo(task)
    val briefText = workBriefText(task).trim()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = task.title,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("负责人", fontSize = 11.sp, color = LingGouColors.WarmTaupe)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    roleOptions.forEach { option ->
                        val selected = option == task.assigneeLabel
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(
                                    if (selected) LingGouColors.ActivePillFill else LingGouColors.AlmondTile,
                                )
                                .clickable(enabled = !selected, role = Role.Button) { onReassign(option) }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = option,
                                fontSize = 11.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (selected) Color.White else LingGouColors.WarmTaupe,
                                maxLines = 1,
                            )
                        }
                    }
                }
                AgentDetailField("编号", number)
                AgentDetailField("依赖", dependencyLabel(task, orderedTasks))
                if (info != null) {
                    AgentDetailField("负责范围", info.scope.ifBlank { "未注明" })
                    AgentDetailField("验收", info.acceptance.ifBlank { "未注明" })
                }
                AgentDetailField("指令", briefText.ifBlank { "暂无指令" })
            }
        },
        confirmButton = {
            if (briefText.isNotBlank()) {
                TextButton(onClick = {
                    onCopyBrief()
                    onDismiss()
                }) {
                    Text("复制指令", color = LingGouColors.SunsetApricot, fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("关闭", color = LingGouColors.WarmTaupe)
            }
        },
    )
}

@Composable
private fun AgentDetailField(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, fontSize = 11.sp, color = LingGouColors.WarmTaupe)
        Text(value, fontSize = 13.sp, lineHeight = 19.sp, color = LingGouColors.EspressoInk)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AgentWorkPreviewSheet(
    preview: AgentWorkPreview,
    session: SessionState,
    optimizing: Boolean,
    syncing: Boolean,
    onDismissRequest: () -> Unit,
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
    onAiOptimize: () -> Unit,
) {
    val plan = preview.plan
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var confirmRemoval by remember(plan) { mutableStateOf(false) }
    var showAiNotice by remember { mutableStateOf(false) }
    val removedNumbers = remember(preview.baseTasks) { agentTaskNumbers(preview.baseTasks) }
    val removedTasks = remember(preview.baseTasks, plan.tasks) {
        preview.baseTasks.filter { base -> plan.tasks.none { it.id == base.id } }
    }
    val baseById = remember(preview.baseTasks) { preview.baseTasks.associateBy { it.id } }
    val hasChanges = !plan.unchanged
    val needsRemovalConfirm = plan.removed > 0 || removedTasks.isNotEmpty()
    val busy = optimizing || syncing
    val canConfirm = !busy && hasChanges && (!needsRemovalConfirm || confirmRemoval)
    val maxSheetHeight = (LocalConfiguration.current.screenHeightDp * 0.82f).dp

    ModalBottomSheet(
        onDismissRequest = { if (!syncing) onDismissRequest() },
        sheetState = sheetState,
        containerColor = LingGouColors.CardSolid,
        contentColor = LingGouColors.EspressoInk,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .heightIn(max = maxSheetHeight)
                .padding(horizontal = 18.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "确认分工",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = LingGouColors.EspressoInk,
                )
                AgentRoleBadge(if (plan.source == "ai") "AI 优化" else "本地规则")
            }

            if (plan.reason.isNotBlank()) {
                Text(
                    text = plan.reason,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = LingGouColors.WarmTaupe,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                AgentStatChip(if (plan.lanes <= 1) "顺序开发" else "并行 ${plan.lanes} 路")
                if (plan.added > 0) AgentStatChip("新增 ${plan.added}")
                if (plan.changed > 0) AgentStatChip("调整 ${plan.changed}")
                if (plan.removed > 0) AgentStatChip("移除 ${plan.removed}", danger = true)
                if (!hasChanges) AgentStatChip("无变化")
            }

            if (session.isAiConfigured) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier
                            .heightIn(min = 40.dp)
                            .clip(CircleShape)
                            .background(LingGouColors.AlmondTile)
                            .border(1.dp, LingGouColors.HairlineInk, CircleShape)
                            .clickable(enabled = !busy, role = Role.Button) { showAiNotice = true }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (!optimizing) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = LingGouColors.SunsetApricot,
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(Modifier.width(5.dp))
                        }
                        Text(
                            text = when {
                                optimizing -> "AI 优化中..."
                                plan.source == "ai" -> "再次 AI 优化"
                                else -> "AI 优化"
                            },
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (busy) LingGouColors.MutedTaupe else LingGouColors.EspressoInk,
                        )
                    }
                    Text(
                        text = "点击后确认授权范围",
                        fontSize = 11.sp,
                        color = LingGouColors.WarmTaupe,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            Text(
                text = "任务 · ${plan.tasks.size} 项",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = LingGouColors.WarmTaupe,
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                plan.tasks.forEachIndexed { index, task ->
                    val base = baseById[task.id]
                    PreviewTaskRow(
                        number = taskNumber(index),
                        task = task,
                        dependencies = dependencyNumbers(task, plan.tasks),
                        isChanged = base != null && base != task,
                    )
                }

                if (needsRemovalConfirm) {
                    Spacer(Modifier.height(6.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(LingGouColors.DangerSignal.copy(alpha = 0.12f))
                            .border(1.dp, LingGouColors.DangerSignal.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = if (plan.removed > 0) "将移除 ${plan.removed} 项任务" else "将移除 ${removedTasks.size} 项任务",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = LingGouColors.DangerSignal,
                        )
                        removedTasks.forEach { base ->
                            val number = removedNumbers[base.id]
                            Text(
                                text = if (number != null) "$number · ${base.title}" else base.title,
                                fontSize = 12.sp,
                                color = LingGouColors.EspressoInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(enabled = !busy, role = Role.Checkbox) { confirmRemoval = !confirmRemoval }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .background(if (confirmRemoval) LingGouColors.DangerSignal else Color.Transparent)
                                    .border(1.5.dp, LingGouColors.DangerSignal, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (confirmRemoval) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = LingGouColors.OnPrimaryInk,
                                        modifier = Modifier.size(13.dp),
                                    )
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "确认移除以上任务",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = LingGouColors.EspressoInk,
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(enabled = !syncing, onClick = onCancel) {
                    Text("取消", color = LingGouColors.WarmTaupe)
                }
                if (canConfirm) {
                    ApricotPrimaryButton(
                        text = if (needsRemovalConfirm) "确认移除并同步" else "确认同步分工",
                        modifier = Modifier.weight(1f),
                        onClick = onConfirm,
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 52.dp)
                            .clip(CircleShape)
                            .background(LingGouColors.AlmondTile),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = when {
                                syncing -> "同步中..."
                                optimizing -> "AI 优化中..."
                                !hasChanges -> "无变化可同步"
                                else -> "请先确认移除"
                            },
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = LingGouColors.MutedTaupe,
                        )
                    }
                }
            }
        }
    }

    if (showAiNotice) {
        AlertDialog(
            onDismissRequest = { if (!optimizing) showAiNotice = false },
            title = { Text("AI 优化分工", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    text = "将把以下项目内容发送给已配置的 AI 模型用于优化分工：功能流程、技术验收、设计要求、任务名、分工与进度；不会上传项目原文件。仅生成候选建议，确认同步后才会写入。",
                    fontSize = 13.sp,
                    lineHeight = 20.sp,
                    color = LingGouColors.WarmTaupe,
                )
            },
            confirmButton = {
                TextButton(
                    enabled = !busy,
                    onClick = {
                        showAiNotice = false
                        onAiOptimize()
                    },
                ) {
                    Text("发送并优化", color = LingGouColors.SunsetApricot, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(enabled = !optimizing, onClick = { showAiNotice = false }) {
                    Text("取消", color = LingGouColors.WarmTaupe)
                }
            },
        )
    }
}

@Composable
private fun PreviewTaskRow(
    number: String,
    task: ProjectTaskDto,
    dependencies: List<String>,
    isChanged: Boolean,
) {
    val info = agentWorkInfo(task)
    var expanded by remember(task) { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(LingGouColors.AlmondTile)
            .clickable(enabled = info != null, role = Role.Button) { expanded = !expanded }
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = number,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = LingGouColors.JadeSignal,
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = task.title,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = LingGouColors.EspressoInk,
                modifier = Modifier.weight(1f),
            )
            if (isChanged) {
                Spacer(Modifier.width(6.dp))
                AgentMicroChip("调整")
            }
            Spacer(Modifier.width(6.dp))
            AgentRoleBadge(task.assigneeLabel)
            if (info != null) {
                Spacer(Modifier.width(4.dp))
                Icon(
                    imageVector = if (expanded) Icons.Rounded.KeyboardArrowDown else Icons.Rounded.KeyboardArrowRight,
                    contentDescription = if (expanded) "收起" else "展开",
                    tint = LingGouColors.WarmTaupe,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
        if (dependencies.isNotEmpty()) {
            Text(
                text = "前置：${dependencies.joinToString("、")}",
                fontSize = 11.sp,
                color = LingGouColors.WarmTaupe,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (expanded && info != null) {
            Text(
                text = "范围：${info.scope.ifBlank { "未注明" }}",
                fontSize = 11.sp,
                lineHeight = 17.sp,
                color = LingGouColors.WarmTaupe,
            )
            Text(
                text = "验收：${info.acceptance.ifBlank { "未注明" }}",
                fontSize = 11.sp,
                lineHeight = 17.sp,
                color = LingGouColors.WarmTaupe,
            )
        }
    }
}

@Composable
private fun AgentStatChip(text: String, danger: Boolean = false) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(
                if (danger) LingGouColors.DangerSignal.copy(alpha = 0.14f) else LingGouColors.AlmondTile,
            )
            .padding(horizontal = 9.dp, vertical = 4.dp),
    ) {
        Text(
            text = text,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (danger) LingGouColors.DangerSignal else LingGouColors.WarmTaupe,
        )
    }
}

@Composable
private fun AgentMicroChip(text: String) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(LingGouColors.ApricotWash)
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(
            text = text,
            fontSize = 9.sp,
            fontWeight = FontWeight.SemiBold,
            color = LingGouColors.SunsetApricot,
        )
    }
}
