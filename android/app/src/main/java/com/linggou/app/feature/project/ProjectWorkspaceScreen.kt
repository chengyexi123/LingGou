package com.linggou.app.feature.project

import android.content.Intent
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import com.linggou.app.core.network.toSummary
import com.linggou.app.core.network.visibleTasks
import com.linggou.app.core.network.computeProgress
import kotlinx.coroutines.ensureActive
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.linggou.app.core.designsystem.ApricotPrimaryButton
import com.linggou.app.core.designsystem.LingGouColors
import com.linggou.app.core.designsystem.LiquidGlassCircleButton
import com.linggou.app.core.designsystem.LiquidGlassSegmentedBar
import com.linggou.app.core.designsystem.PorcelainCard
import com.linggou.app.core.designsystem.StringersMotion
import com.linggou.app.core.designsystem.parseHexColor
import com.linggou.app.core.local.SessionState
import com.linggou.app.core.network.CreateProjectRequest
import com.linggou.app.core.network.CreateTaskRequest
import com.linggou.app.core.network.ExportResponseDto
import com.linggou.app.core.network.LingGouRepository
import com.linggou.app.core.network.PatchProjectRequest
import com.linggou.app.core.network.PatchTaskRequest
import com.linggou.app.core.network.ProjectDetailDto
import com.linggou.app.core.network.ProjectSummaryDto
import com.linggou.app.core.network.ProjectTaskDto
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val WorkspacePlatformOptions = listOf(
    "ANDROID" to "Android",
    "WEB" to "Web",
    "JAVA" to "Java",
    "DESKTOP" to "桌面",
)

@Composable
fun ProjectWorkspaceScreen(
    repo: LingGouRepository,
    session: SessionState,
    hazeState: HazeState,
    onRequireLogin: () -> Unit,
    onOpenGalleryItem: (Int) -> Unit,
    onOpenGallery: () -> Unit = {},
    pendingInterviewProjectId: Int? = null,
    onConsumePendingInterview: () -> Unit = {},
    onShowMessage: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current

    var projects by remember { mutableStateOf<List<ProjectSummaryDto>>(emptyList()) }
    var activeDetail by remember { mutableStateOf<ProjectDetailDto?>(null) }
    var loading by remember { mutableStateOf(false) }
    var aiPlanning by remember { mutableStateOf(false) }

    var showProjectMenu by remember { mutableStateOf(false) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var showJoinDialog by remember { mutableStateOf(false) }
    var showAddTaskDialog by remember { mutableStateOf(false) }
    var inspectedTask by remember { mutableStateOf<ProjectTaskDto?>(null) }
    var exportPreview by remember { mutableStateOf<ExportResponseDto?>(null) }
    var planBookProjectId by rememberSaveable { mutableStateOf<Int?>(null) }
    var agentPackProjectId by rememberSaveable { mutableStateOf<Int?>(null) }
    var featureEditorProjectId by rememberSaveable { mutableStateOf<Int?>(null) }
    var visualDesignProjectId by rememberSaveable { mutableStateOf<Int?>(null) }
    var designSkillProjectId by rememberSaveable { mutableStateOf<Int?>(null) }
    var planningInterviewProjectId by rememberSaveable { mutableStateOf<Int?>(null) }

    var planRevision by remember { mutableIntStateOf(0) }
    var workspacePlanProjectId by remember { mutableStateOf<Int?>(null) }
    var workspaceNotes by remember { mutableStateOf<PlanNotes?>(null) }
    var workspaceOrigin by remember { mutableStateOf<PlanOrigin?>(null) }
    var workspacePlanLoading by remember { mutableStateOf(false) }
    var workspacePlanError by remember { mutableStateOf<String?>(null) }
    var agentPlanning by remember { mutableStateOf(false) }
    var agentOptimizing by remember { mutableStateOf(false) }
    var agentSyncing by remember { mutableStateOf(false) }
    var agentPreview by remember { mutableStateOf<AgentWorkPreview?>(null) }
    var agentPlanToken by remember { mutableIntStateOf(0) }
    var visualDesignLoadedProjectId by remember { mutableStateOf<Int?>(null) }
    var visualDesignNotes by remember { mutableStateOf<PlanNotes?>(null) }
    var visualDesignOrigin by remember { mutableStateOf<PlanOrigin?>(null) }

    LaunchedEffect(activeDetail?.id) {
        val currentId = activeDetail?.id
        if (currentId != null && planBookProjectId != null && currentId != planBookProjectId) {
            planBookProjectId = null
        }
        if (currentId != null && agentPackProjectId != null && currentId != agentPackProjectId) {
            agentPackProjectId = null
        }
        if (currentId != null && featureEditorProjectId != null && currentId != featureEditorProjectId) {
            featureEditorProjectId = null
        }
        if (currentId != null && visualDesignProjectId != null && currentId != visualDesignProjectId) {
            visualDesignProjectId = null
        }
        if (currentId != null && designSkillProjectId != null && currentId != designSkillProjectId) {
            designSkillProjectId = null
        }
        if (currentId != null && planningInterviewProjectId != null && currentId != planningInterviewProjectId) {
            planningInterviewProjectId = null
        }
        agentPlanToken++
        agentPreview = null
        agentPlanning = false
        agentOptimizing = false
        agentSyncing = false
    }

    LaunchedEffect(session.offlineMode, session.baseUrl, session.userId) {
        visualDesignProjectId = null
        visualDesignLoadedProjectId = null
        visualDesignNotes = null
        visualDesignOrigin = null
        designSkillProjectId = null
        agentPlanToken++
        agentPreview = null
        agentPlanning = false
        agentOptimizing = false
        agentSyncing = false
    }

    LaunchedEffect(visualDesignProjectId, activeDetail?.id, session.offlineMode, session.baseUrl, session.userId) {
        val targetId = visualDesignProjectId
        if (targetId == null || activeDetail?.id != targetId) {
            visualDesignLoadedProjectId = null
            visualDesignNotes = null
            visualDesignOrigin = null
            return@LaunchedEffect
        }
        visualDesignLoadedProjectId = null
        visualDesignNotes = null
        visualDesignOrigin = null
        val (notesRes, originRes) = withContext(Dispatchers.IO) {
            PlanStore.loadNotes(context, session, targetId) to PlanStore.loadOrigin(context, session, targetId)
        }
        ensureActive()
        if (activeDetail?.id != targetId || visualDesignProjectId != targetId) return@LaunchedEffect
        val loadedNotes = notesRes.getOrNull()
        if (loadedNotes == null) {
            visualDesignProjectId = null
            workspacePlanProjectId = targetId
            workspaceNotes = null
            workspacePlanError = "读取本地规划草稿失败，请重试"
            onShowMessage("读取本地规划草稿失败，未打开界面设计，请重试")
            return@LaunchedEffect
        }
        val loadedOrigin = originRes.getOrNull()
        workspacePlanProjectId = targetId
        workspaceNotes = loadedNotes
        workspaceOrigin = loadedOrigin
        workspacePlanError = null
        visualDesignNotes = loadedNotes
        visualDesignOrigin = loadedOrigin
        visualDesignLoadedProjectId = targetId
    }

    LaunchedEffect(activeDetail?.id, pendingInterviewProjectId) {
        val currentId = activeDetail?.id ?: return@LaunchedEffect
        if (pendingInterviewProjectId == currentId) {
            onConsumePendingInterview()
            planningInterviewProjectId = currentId
        }
    }

    LaunchedEffect(activeDetail?.id, session.offlineMode, session.baseUrl, session.userId, planRevision) {
        val targetId = activeDetail?.id
        if (targetId == null) {
            workspacePlanProjectId = null
            workspaceNotes = null
            workspaceOrigin = null
            workspacePlanError = null
            workspacePlanLoading = false
            return@LaunchedEffect
        }
        if (workspacePlanProjectId != targetId) {
            workspaceNotes = null
            workspaceOrigin = null
        }
        workspacePlanLoading = true
        workspacePlanError = null
        val (notesRes, originRes) = withContext(Dispatchers.IO) {
            PlanStore.loadNotes(context, session, targetId) to PlanStore.loadOrigin(context, session, targetId)
        }
        ensureActive()
        if (activeDetail?.id != targetId) return@LaunchedEffect
        val loadedNotes = notesRes.getOrNull()
        workspacePlanProjectId = targetId
        workspaceOrigin = originRes.getOrNull()
        if (loadedNotes == null) {
            workspaceNotes = null
            workspacePlanError = "读取本地规划草稿失败，请重试"
        } else {
            workspaceNotes = loadedNotes
            workspacePlanError = null
        }
        workspacePlanLoading = false
    }

    fun applyUpdate(project: ProjectDetailDto) {
        if (activeDetail?.id != project.id) return
        activeDetail = project
        projects = projects.map { if (it.id == project.id) project.toSummary() else it }
    }

    fun requestAgentPlan(project: ProjectDetailDto) {
        if (agentPlanning || agentOptimizing || agentSyncing) return
        val notes = workspaceNotes
        if (workspacePlanProjectId != project.id || notes == null || workspacePlanLoading) {
            onShowMessage(
                workspacePlanError?.takeIf { workspacePlanProjectId == project.id }
                    ?: "规划草稿尚未就绪，请稍后重试",
            )
            return
        }
        val origin = workspaceOrigin.takeIf { workspacePlanProjectId == project.id }
        val projectId = project.id
        val projectSnapshot = agentProjectSnapshot(project)
        val requirementSnapshot = agentRequirementSnapshot(project, origin, notes)
        val requestId = ++agentPlanToken
        agentPlanning = true
        scope.launch {
            try {
                val plan = withContext(Dispatchers.Default) {
                    planAgentWork(project, origin, notes)
                }
                ensureActive()
                if (activeDetail?.id != projectId || requestId != agentPlanToken) return@launch
                val currentProject = activeDetail
                val currentOrigin = workspaceOrigin.takeIf { workspacePlanProjectId == projectId }
                val currentNotes = workspaceNotes.takeIf { workspacePlanProjectId == projectId }
                if (currentProject == null ||
                    agentProjectSnapshot(currentProject) != projectSnapshot ||
                    agentRequirementSnapshot(currentProject, currentOrigin, currentNotes) != requirementSnapshot
                ) {
                    agentPlanning = false
                    onShowMessage("项目或需求已变化，请重新生成分工")
                    return@launch
                }
                agentPlanning = false
                val existingTasks = agentTasksOf(currentProject)
                val canOptimizeCurrent = session.isAiConfigured && existingTasks.isNotEmpty() &&
                    hasProductFeatures(currentProject, currentOrigin, currentNotes)
                if (plan.unchanged && !canOptimizeCurrent) {
                    onShowMessage("分工无变化，无需更新")
                } else {
                    agentPreview = AgentWorkPreview(
                        projectId = projectId,
                        plan = plan,
                        baseTasks = existingTasks,
                        projectSnapshot = projectSnapshot,
                        requirementSnapshot = requirementSnapshot,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (activeDetail?.id == projectId && requestId == agentPlanToken) {
                    agentPlanning = false
                    onShowMessage(e.message ?: "生成分工失败")
                }
            }
        }
    }

    fun optimizeAgentPlan() {
        val preview = agentPreview ?: return
        val project = activeDetail ?: return
        if (preview.projectId != project.id) return
        if (agentOptimizing || agentSyncing || agentPlanning) return
        val notes = workspaceNotes
        if (workspacePlanProjectId != project.id || notes == null) {
            onShowMessage("规划草稿尚未就绪，无法 AI 优化")
            return
        }
        if (!session.isAiConfigured) {
            onShowMessage("尚未配置可用的 AI 模型")
            return
        }
        val origin = workspaceOrigin.takeIf { workspacePlanProjectId == project.id }
        if (agentProjectSnapshot(project) != preview.projectSnapshot ||
            agentRequirementSnapshot(project, origin, notes) != preview.requirementSnapshot
        ) {
            agentPreview = null
            onShowMessage("项目或需求已变化，请重新生成分工")
            return
        }
        val projectId = project.id
        val requestId = ++agentPlanToken
        agentOptimizing = true
        scope.launch {
            try {
                val prompt = withContext(Dispatchers.Default) {
                    agentOptimizationPrompt(project, origin, notes)
                }
                val aiJson = repo.optimizeAgentWork(prompt).getOrThrow()
                ensureActive()
                if (activeDetail?.id != projectId || requestId != agentPlanToken) return@launch
                val currentProject = activeDetail
                val currentOrigin = workspaceOrigin.takeIf { workspacePlanProjectId == projectId }
                val currentNotes = workspaceNotes.takeIf { workspacePlanProjectId == projectId }
                if (currentProject == null || currentNotes == null ||
                    agentProjectSnapshot(currentProject) != preview.projectSnapshot ||
                    agentRequirementSnapshot(currentProject, currentOrigin, currentNotes) != preview.requirementSnapshot
                ) {
                    agentOptimizing = false
                    agentPreview = null
                    onShowMessage("项目或需求已变化，请重新生成分工")
                    return@launch
                }
                val next = withContext(Dispatchers.Default) {
                    planAgentWork(currentProject, currentOrigin, currentNotes, optimization = aiJson)
                }
                ensureActive()
                if (activeDetail?.id != projectId || requestId != agentPlanToken) return@launch
                val latestProject = activeDetail
                val latestOrigin = workspaceOrigin.takeIf { workspacePlanProjectId == projectId }
                val latestNotes = workspaceNotes.takeIf { workspacePlanProjectId == projectId }
                if (latestProject == null || latestNotes == null ||
                    agentProjectSnapshot(latestProject) != preview.projectSnapshot ||
                    agentRequirementSnapshot(latestProject, latestOrigin, latestNotes) != preview.requirementSnapshot
                ) {
                    agentOptimizing = false
                    agentPreview = null
                    onShowMessage("项目或需求已变化，请重新生成分工")
                    return@launch
                }
                agentOptimizing = false
                if (next.source == "ai" && !next.unchanged) {
                    agentPreview = preview.copy(plan = next)
                    onShowMessage("已更新 AI 优化候选，请确认后同步")
                } else {
                    onShowMessage(
                        if (next.source == "ai") {
                            "AI 优化未提出新的调整，已保留当前候选"
                        } else {
                            "AI 优化结果未通过校验，已保留当前候选"
                        },
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (activeDetail?.id == projectId && requestId == agentPlanToken) {
                    agentOptimizing = false
                    val detailMessage = e.message?.takeIf { it.isNotBlank() }
                    onShowMessage(
                        if (detailMessage != null) {
                            "AI 优化失败：$detailMessage，已保留当前候选"
                        } else {
                            "AI 优化失败，已保留当前候选"
                        },
                    )
                }
            }
        }
    }

    fun confirmAgentSync() {
        val preview = agentPreview ?: return
        val project = activeDetail ?: return
        if (preview.projectId != project.id) {
            agentPreview = null
            return
        }
        if (agentSyncing || agentOptimizing || agentPlanning) return
        if (preview.plan.unchanged) return
        val origin = workspaceOrigin.takeIf { workspacePlanProjectId == project.id }
        val notes = workspaceNotes.takeIf { workspacePlanProjectId == project.id }
        if (agentProjectSnapshot(project) != preview.projectSnapshot ||
            agentRequirementSnapshot(project, origin, notes) != preview.requirementSnapshot
        ) {
            agentPreview = null
            onShowMessage("项目或需求已变化，请重新生成分工")
            return
        }
        val projectId = project.id
        val requestId = ++agentPlanToken
        agentSyncing = true
        scope.launch {
            try {
                val updated = repo.syncAgentWork(project, preview.plan.tasks).getOrThrow()
                ensureActive()
                if (activeDetail?.id != projectId || requestId != agentPlanToken) return@launch
                val currentProject = activeDetail
                val currentOrigin = workspaceOrigin.takeIf { workspacePlanProjectId == projectId }
                val currentNotes = workspaceNotes.takeIf { workspacePlanProjectId == projectId }
                if (currentProject == null ||
                    agentProjectSnapshot(currentProject) != preview.projectSnapshot ||
                    agentRequirementSnapshot(currentProject, currentOrigin, currentNotes) != preview.requirementSnapshot
                ) {
                    agentSyncing = false
                    agentPreview = null
                    onShowMessage("项目或需求已变化，请重新生成分工")
                    return@launch
                }
                applyUpdate(updated)
                agentSyncing = false
                agentPreview = null
                onShowMessage("已同步 ${preview.plan.tasks.size} 项任务分工")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (activeDetail?.id == projectId && requestId == agentPlanToken) {
                    agentSyncing = false
                    onShowMessage(e.message ?: "同步分工失败")
                }
            }
        }
    }

    LaunchedEffect(session.isLoggedIn, session.offlineMode, session.activeProjectId, session.baseUrl, session.userId) {
        projects = emptyList()
        activeDetail = null
        inspectedTask = null
        if (!session.isLoggedIn) return@LaunchedEffect
        loading = true
        try {
            val list = repo.fetchProjects().getOrThrow()
            ensureActive()
            projects = list
            val targetId = list.find { it.id == session.activeProjectId }?.id
                ?: list.firstOrNull()?.id ?: return@LaunchedEffect
            if (targetId != session.activeProjectId) {
                repo.sessionStore.setActiveProjectId(targetId)
                return@LaunchedEffect
            }
            val project = repo.fetchProjectDetail(targetId).getOrThrow()
            ensureActive()
            activeDetail = project
            applyUpdate(project)
        } catch (e: Exception) {
            ensureActive()
            onShowMessage(e.message ?: "加载项目失败")
        } finally {
            loading = false
        }
    }

    if (!session.isLoggedIn) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            PorcelainCard(cornerRadius = 26.dp, modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("项目工作台", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "登录后即可创建课设项目、邀请组员或切换「单人 + AI」协作编排并导出规范文档。",
                        fontSize = 13.sp,
                        color = LingGouColors.WarmTaupe,
                    )
                    Spacer(Modifier.height(18.dp))
                    ApricotPrimaryButton(text = "去登录 / 注册", onClick = onRequireLogin)
                }
            }
        }
        return
    }

    val detail = activeDetail
    val isSoloAgents = detail?.collabMode == "SOLO_AGENTS"

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 8.dp,
            bottom = 112.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Top Header + Mode Switcher
        item {
            Column(modifier = Modifier.statusBarsPadding()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (detail == null) {
                                "暂无活跃项目"
                            } else if (isSoloAgents) {
                                val agentTaskCount = agentTasksOf(detail).size
                                if (agentTaskCount > 0) "单人 + AI · 已分工 $agentTaskCount 项" else "单人 + AI"
                            } else {
                                "小组协作 · ${detail.members.size} 人"
                            },
                            fontSize = 12.sp,
                            color = LingGouColors.WarmTaupe,
                        )
                        Spacer(Modifier.height(2.dp))
                        Box {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(enabled = projects.isNotEmpty()) { showProjectMenu = true }
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = detail?.name ?: "新建你的首个项目",
                                    fontSize = 26.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = LingGouColors.EspressoInk,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (projects.isNotEmpty()) {
                                    Spacer(Modifier.width(4.dp))
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowDown,
                                        contentDescription = "切换项目",
                                        tint = LingGouColors.EspressoInk,
                                    )
                                }
                            }
                            DropdownMenu(
                                expanded = showProjectMenu,
                                onDismissRequest = { showProjectMenu = false },
                            ) {
                                projects.forEach { p ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = "${p.name} (${p.progress}%)",
                                                fontWeight = if (p.id == detail?.id) FontWeight.Bold else FontWeight.Normal,
                                            )
                                        },
                                        onClick = {
                                            showProjectMenu = false
                                            if (pendingInterviewProjectId != null && pendingInterviewProjectId != p.id) {
                                                onConsumePendingInterview()
                                            }
                                            scope.launch { repo.sessionStore.setActiveProjectId(p.id) }
                                        },
                                    )
                                }
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!session.offlineMode) LiquidGlassCircleButton(
                            hazeState = hazeState,
                            icon = Icons.Rounded.GroupAdd,
                            contentDescription = "邀请码进组",
                            onClick = { showJoinDialog = true },
                            size = 40.dp,
                        )
                        LiquidGlassCircleButton(
                            hazeState = hazeState,
                            icon = Icons.Rounded.Add,
                            contentDescription = "新建项目",
                            onClick = { showCreateDialog = true },
                            size = 40.dp,
                        )
                    }
                }

                if (detail != null) {
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        LiquidGlassSegmentedBar(
                            hazeState = hazeState,
                            options = listOf("小组协作", "单人 + AI"),
                            selectedIndex = if (isSoloAgents) 1 else 0,
                            onSelect = { idx ->
                                val nextMode = if (idx == 1) "SOLO_AGENTS" else "HUMAN_TEAM"
                                if (nextMode != detail.collabMode) {
                                    scope.launch {
                                        repo.patchProject(detail.id, PatchProjectRequest(collabMode = nextMode))
                                            .onSuccess { applyUpdate(it) }
                                            .onFailure { onShowMessage(it.message ?: "切换模式失败") }
                                    }
                                }
                            },
                            modifier = Modifier.width(178.dp),
                            height = 38.dp,
                        )

                        if (!session.offlineMode && !isSoloAgents) Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(LingGouColors.AlmondTile)
                                .clickable {
                                    clipboard.setText(AnnotatedString(detail.inviteCode))
                                    onShowMessage("已复制邀请码 ${detail.inviteCode}")
                                }
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                        ) {
                            Text(
                                text = "邀请码 ${detail.inviteCode}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = LingGouColors.WarmTaupe,
                            )
                        }
                    }
                }
            }
        }

        if (loading && detail == null) {
            item {
                Box(modifier = Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = LingGouColors.SunsetApricot)
                }
            }
        } else if (detail == null) {
            item {
                PorcelainCard(cornerRadius = 26.dp, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Text("还没有课程项目", fontSize = 17.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = if (session.offlineMode) "创建项目，整理设计参考和任务。" else "创建项目，或通过邀请码加入小组。",
                            fontSize = 13.sp,
                            color = LingGouColors.WarmTaupe,
                        )
                        Spacer(Modifier.height(14.dp))
                        ApricotPrimaryButton(text = "立即新建项目", onClick = { showCreateDialog = true })
                    }
                }
            }
        } else {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 52.dp)
                            .clip(CircleShape)
                            .background(LingGouColors.AlmondTile)
                            .border(
                                width = 1.dp,
                                color = LingGouColors.WarmTaupe.copy(alpha = 0.28f),
                                shape = CircleShape,
                            )
                            .clickable(role = Role.Button) { planBookProjectId = detail.id }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "项目规划书",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = LingGouColors.EspressoInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    ApricotPrimaryButton(
                        text = "AI 开发包",
                        leadingIcon = Icons.Rounded.AutoAwesome,
                        modifier = Modifier.weight(1f),
                        onClick = { agentPackProjectId = detail.id },
                    )
                }
            }
            item(key = "creation_progress_${detail.id}") {
                val matchedNotes = workspaceNotes.takeIf { workspacePlanProjectId == detail.id }
                val matchedOrigin = workspaceOrigin.takeIf { workspacePlanProjectId == detail.id }
                val matchedError = workspacePlanError.takeIf { workspacePlanProjectId == detail.id }
                CreationProgressCard(
                    project = detail,
                    notes = matchedNotes,
                    origin = matchedOrigin,
                    loading = workspacePlanLoading || workspacePlanProjectId != detail.id,
                    loadError = matchedError,
                    onRetryLoad = { planRevision++ },
                    onEditFeatures = {
                        if (matchedNotes != null) {
                            featureEditorProjectId = detail.id
                        } else {
                            planRevision++
                        }
                    },
                    onOpenPlanBook = { planBookProjectId = detail.id },
                    onOpenVisualDesign = {
                        if (matchedError != null) {
                            planRevision++
                            onShowMessage("规划草稿读取失败，请先重试读取")
                        } else if (matchedNotes != null) {
                            visualDesignProjectId = detail.id
                        } else {
                            planRevision++
                        }
                    },
                    onOpenDesignSkill = { designSkillProjectId = detail.id },
                    onOpenGallery = onOpenGallery,
                    onFillGaps = { planningInterviewProjectId = detail.id },
                    onExportAgentPack = { agentPackProjectId = detail.id },
                )
            }
            if (detail.description.isNotBlank()) {
                item {
                    PorcelainCard(cornerRadius = 24.dp, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("项目构想", fontSize = 17.sp, fontWeight = FontWeight.Bold,
                                color = LingGouColors.EspressoInk)
                            Text(detail.description, fontSize = 14.sp, lineHeight = 22.sp,
                                color = LingGouColors.WarmTaupe)
                        }
                    }
                }
            }
            // Card 1: Shared UI Moodboard & Design Tokens
            item {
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
                                text = "设计参考",
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "${detail.moodboard.size} 张参考",
                                fontSize = 12.sp,
                                color = LingGouColors.WarmTaupe,
                            )
                        }

                        Spacer(Modifier.height(10.dp))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(LingGouColors.ApricotWash)
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                            ) {
                                Text(
                                    text = "配色：${detail.paletteName ?: "默认黑白墨韵"}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = LingGouColors.SunsetApricot,
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(LingGouColors.AlmondTile)
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                            ) {
                                Text(
                                    text = "布局：${detail.layoutTemplate?.name ?: "未选定"}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = LingGouColors.EspressoInk,
                                )
                            }
                        }

                        Spacer(Modifier.height(12.dp))

                        if (detail.moodboard.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(LingGouColors.AlmondTile)
                                    .clickable(role = Role.Button, onClick = onOpenGallery)
                                    .padding(18.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "去「灵感」选一张界面案例，点「添加到项目」",
                                    fontSize = 12.sp,
                                    color = LingGouColors.WarmTaupe,
                                )
                            }
                        } else {
                            val pairs = detail.moodboard.take(4).chunked(2)
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                pairs.forEach { rowItems ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        rowItems.forEach { mb ->
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(92.dp)
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .background(LingGouColors.AlmondTile)
                                                    .clickable { onOpenGalleryItem(mb.uiExampleId) },
                                            ) {
                                                AsyncImage(
                                                    model = repo.resolveAssetUrl(mb.coverImageUrl, session.baseUrl),
                                                    imageLoader = repo.imageLoader,
                                                    contentDescription = mb.title,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize(),
                                                )
                                                Box(
                                                    modifier = Modifier
                                                        .align(Alignment.BottomStart)
                                                        .fillMaxWidth()
                                                        .background(Color.Black.copy(alpha = 0.45f))
                                                        .padding(horizontal = 8.dp, vertical = 3.dp),
                                                ) {
                                                    Text(
                                                        text = mb.title,
                                                        fontSize = 10.sp,
                                                        color = Color.White,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                }
                                            }
                                        }
                                        if (rowItems.size == 1) {
                                            Spacer(Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(12.dp))

                        // Palette Dots + Generate DESIGN.md / Color.kt
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(LingGouColors.AlmondTile)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                detail.palette.take(4).forEach { hex ->
                                    Box(
                                        modifier = Modifier
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .background(parseHexColor(hex))
                                            .border(0.75.dp, LingGouColors.HairlineInk, CircleShape)
                                            .clickable {
                                                clipboard.setText(AnnotatedString(hex))
                                                onShowMessage("已复制色号 $hex")
                                            },
                                    )
                                }
                            }

                            Text("点击色块复制", fontSize = 12.sp, color = LingGouColors.WarmTaupe)
                        }
                    }
                }
            }

            // Card 2: Tasks & Multi-Agent / Human Team Orchestration
            if (isSoloAgents) {
                item(key = "agent_work_${detail.id}") {
                    val matchedNotes = workspaceNotes.takeIf { workspacePlanProjectId == detail.id }
                    val matchedOrigin = workspaceOrigin.takeIf { workspacePlanProjectId == detail.id }
                    AgentWorkCard(
                        project = detail,
                        notes = matchedNotes,
                        origin = matchedOrigin,
                        planning = agentPlanning,
                        onPlan = { requestAgentPlan(detail) },
                        onFillFeatures = { featureEditorProjectId = detail.id },
                        onToggleDone = { task ->
                            scope.launch {
                                repo.patchTask(
                                    detail.id,
                                    task.id,
                                    PatchTaskRequest(isDone = !task.isDone),
                                ).onSuccess { applyUpdate(it) }
                                    .onFailure { onShowMessage(it.message ?: "更新任务失败") }
                            }
                        },
                        onInspect = { inspectedTask = it },
                        onAddTask = { showAddTaskDialog = true },
                        onBlockedMessage = { onShowMessage(it) },
                    )
                }
            } else {
                item {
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
                            )
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(LingGouColors.AlmondTile)
                                    .clickable(enabled = !aiPlanning) {
                                        scope.launch {
                                            aiPlanning = true
                                            repo.aiPlanTasks(detail.id, replace = false)
                                                .onSuccess { res ->
                                                    applyUpdate(res.project)
                                                    onShowMessage(
                                                        if (res.mode == "live") {
                                                            "已用 AI 生成任务"
                                                        } else {
                                                            "已按本地规则生成任务"
                                                        }
                                                    )
                                                }
                                                .onFailure { onShowMessage(it.message ?: "编排失败") }
                                            aiPlanning = false
                                        }
                                    }
                                    .padding(horizontal = 11.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = LingGouColors.SunsetApricot,
                                    modifier = Modifier.size(14.dp),
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = if (aiPlanning) "生成中..." else if (visibleTasks(detail.tasks, detail.collabMode).isEmpty()) "生成任务" else "追加任务",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = LingGouColors.EspressoInk,
                                )
                            }
                        }

                        Spacer(Modifier.height(10.dp))

                        // Role chips (Members in HUMAN_TEAM mode)
                        val memberOptions = remember(detail.members) {
                            val names = detail.members.map { it.nickname }
                            if (names.size <= 1) names + "待认领" else names
                        }
                        val visibleTasks = visibleTasks(detail.tasks, detail.collabMode)
                        val visibleProgress = computeProgress(detail.tasks, detail.collabMode)

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            val chips = memberOptions
                            chips.forEach { chip ->
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(LingGouColors.AlmondTile)
                                        .padding(horizontal = 10.dp, vertical = 5.dp),
                                ) {
                                    Text(
                                        text = chip,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = if (chip == "待认领") LingGouColors.WarmTaupe else LingGouColors.EspressoInk,
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(12.dp))

                        if (visibleTasks.isEmpty()) {
                            Text(
                                text = "暂无小组分工任务，点击右上角「生成任务」或下方「+ 添加任务」。",
                                fontSize = 12.sp,
                                color = LingGouColors.WarmTaupe,
                            )
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                visibleTasks.forEach { task ->
                                    TaskRowItem(
                                        task = task,
                                        onToggleDone = {
                                            scope.launch {
                                                repo.patchTask(
                                                    detail.id,
                                                    task.id,
                                                    PatchTaskRequest(isDone = !task.isDone),
                                                ).onSuccess { applyUpdate(it) }
                                                    .onFailure { onShowMessage(it.message ?: "更新任务失败") }
                                            }
                                        },
                                        onInspect = { inspectedTask = task },
                                    )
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
                                text = "完成度 $visibleProgress%",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = LingGouColors.JadeSignal,
                            )
                            TextButton(onClick = { showAddTaskDialog = true }) {
                                Text("+ 添加任务", color = LingGouColors.SunsetApricot, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                }
            }

            item {
                var showExport by remember(detail.id) { mutableStateOf(false) }
                ApricotPrimaryButton(
                    text = "导出项目文件",
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { showExport = true },
                )
                if (showExport) {
                    AlertDialog(
                        onDismissRequest = { showExport = false },
                        title = { Text("导出项目文件") },
                        text = {
                            Column {
                                val formats = listOf(
                                    "设计规范 · DESIGN.md" to "design_md",
                                    if (detail.platform == "WEB") "配色代码 · CSS" to "css"
                                    else "配色代码 · Color.kt" to "color_kt",
                                    if (isSoloAgents) "协作指南 · AGENTS.md" to "agents_md"
                                    else "项目说明 · README.md" to "readme_md",
                                )
                                formats.forEach { (label, type) ->
                                    TextButton(onClick = {
                                        showExport = false
                                        scope.launch {
                                            repo.exportProject(detail.id, type)
                                                .onSuccess { res ->
                                                    exportPreview = if (type == "agents_md") {
                                                        res.copy(content = filterNonModeTasksInAgentsMd(res.content, detail))
                                                    } else {
                                                        res
                                                    }
                                                }
                                                .onFailure { onShowMessage(it.message ?: "导出失败") }
                                        }
                                    }) { Text(label) }
                                }
                            }
                        },
                        confirmButton = {
                            TextButton(onClick = { showExport = false }) { Text("取消") }
                        },
                    )
                }
            }
        }
    }

    val planBookProject = activeDetail?.takeIf { it.id == planBookProjectId }
    if (planBookProject != null) {
        PlanBook(
            project = planBookProject,
            session = session,
            repo = repo,
            onDismiss = {
                planBookProjectId = null
                planRevision++
            },
        )
    }

    val featureEditorProject = activeDetail?.takeIf {
        it.id == featureEditorProjectId && workspacePlanProjectId == it.id && workspaceNotes != null
    }
    if (featureEditorProject != null) {
        FeatureStructureDialog(
            project = featureEditorProject,
            session = session,
            initialNotes = workspaceNotes ?: PlanNotes(),
            origin = workspaceOrigin,
            onDismiss = { featureEditorProjectId = null },
            onSaved = {
                featureEditorProjectId = null
                planRevision++
                onShowMessage("已保存功能结构")
            },
        )
    }

    val visualDesignProject = activeDetail?.takeIf {
        it.id == visualDesignProjectId && visualDesignLoadedProjectId == it.id && visualDesignNotes != null
    }
    val visualDesignFreshNotes = visualDesignNotes
    if (visualDesignProject != null && visualDesignFreshNotes != null) {
        VisualDesignFlowDialog(
            project = visualDesignProject,
            session = session,
            repo = repo,
            origin = visualDesignOrigin,
            notes = visualDesignFreshNotes,
            onSaved = { updatedNotes ->
                visualDesignProjectId = null
                visualDesignLoadedProjectId = null
                visualDesignNotes = null
                visualDesignOrigin = null
                if (activeDetail?.id == visualDesignProject.id) {
                    workspacePlanProjectId = visualDesignProject.id
                    workspaceNotes = updatedNotes
                    workspacePlanError = null
                }
                planRevision++
                val applied = findVisualStyle(updatedNotes.visualStyleId)
                onShowMessage(
                    if (applied != null) {
                        "已采用界面设计：${applied.name}"
                    } else {
                        "已更新界面设计设置"
                    },
                )
            },
            onDismiss = {
                visualDesignProjectId = null
                visualDesignLoadedProjectId = null
                visualDesignNotes = null
                visualDesignOrigin = null
            },
        )
    }

    val designSkillProject = activeDetail?.takeIf { it.id == designSkillProjectId }
    if (designSkillProject != null) {
        DesignSkillPickerDialog(
            project = designSkillProject,
            repo = repo,
            onDismiss = { designSkillProjectId = null },
            onSaved = { updated ->
                designSkillProjectId = null
                applyUpdate(updated)
                planRevision++
                val appliedName = designSkillRowDisplayName(updated.pageSkill)
                onShowMessage("已切换设计 Skill：$appliedName")
            },
        )
    }

    val planningInterviewProject = activeDetail?.takeIf { it.id == planningInterviewProjectId }
    if (planningInterviewProject != null) {
        InterviewGate(
            project = planningInterviewProject,
            session = session,
            repo = repo,
            mode = InterviewGateMode.PLANNING,
            onDismiss = {
                planningInterviewProjectId = null
                planRevision++
            },
            onComplete = { saved ->
                planningInterviewProjectId = null
                planRevision++
                if (saved) {
                    onShowMessage("已保存补充内容")
                }
            },
        )
    }

    val agentPackProject = activeDetail?.takeIf { it.id == agentPackProjectId }
    if (agentPackProject != null) {
        InterviewGate(
            project = agentPackProject,
            session = session,
            repo = repo,
            mode = InterviewGateMode.EXPORT,
            onDismiss = {
                agentPackProjectId = null
                planRevision++
            },
        ) {
            AgentPackExportDialog(
                project = agentPackProject,
                session = session,
                repo = repo,
                onDismiss = {
                    agentPackProjectId = null
                    planRevision++
                },
                onOpenPlanBook = {
                    val targetId = agentPackProject.id
                    agentPackProjectId = null
                    planRevision++
                    planBookProjectId = targetId
                },
                onShowMessage = onShowMessage,
            )
        }
    }

    val activeAgentPreview = agentPreview?.takeIf { it.projectId == activeDetail?.id }
    if (activeAgentPreview != null) {
        AgentWorkPreviewSheet(
            preview = activeAgentPreview,
            session = session,
            optimizing = agentOptimizing,
            syncing = agentSyncing,
            onDismissRequest = {
                if (!agentSyncing) {
                    agentPlanToken++
                    agentOptimizing = false
                    agentPreview = null
                }
            },
            onCancel = {
                if (!agentSyncing) {
                    agentPlanToken++
                    agentOptimizing = false
                    agentPreview = null
                }
            },
            onConfirm = { confirmAgentSync() },
            onAiOptimize = { optimizeAgentPlan() },
        )
    }

    // Create Project Dialog
    if (showCreateDialog) {
        var name by remember { mutableStateOf("") }
        var platform by remember { mutableStateOf("ANDROID") }
        var mode by remember { mutableStateOf("SOLO_AGENTS") }
        var creatingProject by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { if (!creatingProject) showCreateDialog = false },
            title = { Text("新建课程项目", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        enabled = !creatingProject,
                        label = { Text("项目名称") },
                        placeholder = { Text("如：实验室设备借用系统") },
                        singleLine = true,
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        WorkspacePlatformOptions.forEach { (code, label) ->
                            val sel = platform == code
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (sel) LingGouColors.ActivePillFill else LingGouColors.AlmondTile)
                                    .clickable(enabled = !creatingProject) { platform = code }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                            ) {
                                Text(label, fontSize = 12.sp, color = if (sel) Color.White else LingGouColors.WarmTaupe)
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("SOLO_AGENTS" to "单人 + AI", "HUMAN_TEAM" to "小组协作").forEach { (k, label) ->
                            val sel = mode == k
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (sel) LingGouColors.ActivePillFill else LingGouColors.AlmondTile)
                                    .clickable(enabled = !creatingProject) { mode = k }
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                Text(label, fontSize = 12.sp, color = if (sel) Color.White else LingGouColors.WarmTaupe)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !creatingProject,
                    onClick = {
                        if (creatingProject) return@TextButton
                        if (name.isBlank()) {
                            onShowMessage("请填写项目名称")
                            return@TextButton
                        }
                        creatingProject = true
                        scope.launch {
                            try {
                                repo.createProject(
                                    CreateProjectRequest(name = name.trim(), platform = platform, collabMode = mode),
                                ).onSuccess {
                                    activeDetail = it
                                    showCreateDialog = false
                                    projects = listOf(it.toSummary()) + projects.filterNot { p -> p.id == it.id }
                                    planningInterviewProjectId = it.id
                                    onShowMessage("项目创建成功！")
                                }.onFailure { onShowMessage(it.message ?: "创建失败") }
                            } finally {
                                creatingProject = false
                            }
                        }
                    },
                ) {
                    Text(if (creatingProject) "创建中..." else "创建", color = LingGouColors.SunsetApricot, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(enabled = !creatingProject, onClick = { showCreateDialog = false }) {
                    Text("取消", color = LingGouColors.WarmTaupe)
                }
            },
        )
    }

    // Join Project Dialog
    if (showJoinDialog && !session.offlineMode) {
        var code by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showJoinDialog = false },
            title = { Text("输入邀请码加入小组", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it },
                    label = { Text("6位邀请码") },
                    placeholder = { Text("如：TEAM88") },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        repo.joinProject(code.trim())
                            .onSuccess {
                                activeDetail = it
                                showJoinDialog = false
                                projects = listOf(it.toSummary()) + projects.filterNot { p -> p.id == it.id }
                                onShowMessage("已加入「${it.name}」")
                            }
                            .onFailure { onShowMessage(it.message ?: "加入失败") }
                    }
                }) {
                    Text("加入", color = LingGouColors.SunsetApricot, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showJoinDialog = false }) {
                    Text("取消", color = LingGouColors.WarmTaupe)
                }
            },
        )
    }

    // Add Task Dialog
    if (showAddTaskDialog && detail != null) {
        var taskTitle by remember { mutableStateOf("") }
        val options = if (isSoloAgents) {
            agentRoleOptions(detail)
        } else {
            val names = detail.members.map { it.nickname }
            if (names.size <= 1) names + "待认领" else names
        }
        var selectedAssignee by remember(detail.id, detail.collabMode) {
            mutableStateOf(options.firstOrNull() ?: if (isSoloAgents) "主 Agent" else "待认领")
        }
        AlertDialog(
            onDismissRequest = { showAddTaskDialog = false },
            title = { Text(if (isSoloAgents) "添加 AI 任务" else "添加小组任务", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = taskTitle,
                        onValueChange = { taskTitle = it },
                        label = { Text("任务标题") },
                        singleLine = true,
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        options.forEach { opt ->
                            val sel = selectedAssignee == opt
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (sel) LingGouColors.ActivePillFill else LingGouColors.AlmondTile)
                                    .clickable { selectedAssignee = opt }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                            ) {
                                Text(opt, fontSize = 11.sp, color = if (sel) Color.White else LingGouColors.WarmTaupe)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (taskTitle.isBlank()) return@TextButton
                    scope.launch {
                        val matchedMemberId = if (isSoloAgents) {
                            null
                        } else {
                            detail.members.firstOrNull { it.nickname == selectedAssignee }?.userId
                        }
                        repo.createTask(
                            detail.id,
                            CreateTaskRequest(
                                title = taskTitle.trim(),
                                assigneeType = if (isSoloAgents) "AGENT" else "HUMAN",
                                assigneeUserId = matchedMemberId,
                                assigneeLabel = selectedAssignee,
                            ),
                        ).onSuccess {
                            applyUpdate(it)
                            showAddTaskDialog = false
                        }.onFailure { onShowMessage(it.message ?: "添加任务失败") }
                    }
                }) {
                    Text("添加", color = LingGouColors.SunsetApricot, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddTaskDialog = false }) {
                    Text("取消", color = LingGouColors.WarmTaupe)
                }
            },
        )
    }

    // Inspect & Reassign Task Dialog
    inspectedTask?.let { t ->
        if (isSoloAgents) {
            if (detail != null) {
                val project = detail
                val orderedAgentTasks = agentTasksOf(project)
                val numberMap = agentTaskNumbers(orderedAgentTasks)
                val index = orderedAgentTasks.indexOfFirst { it.id == t.id }
                val number = numberMap[t.id] ?: if (index >= 0) taskNumber(index) else "T--"
                AgentTaskDetailDialog(
                    task = t,
                    number = number,
                    orderedTasks = orderedAgentTasks,
                    roleOptions = agentRoleOptions(project),
                    onReassign = { role ->
                        if (role != t.assigneeLabel) {
                            scope.launch {
                                repo.patchTask(
                                    project.id,
                                    t.id,
                                    PatchTaskRequest(
                                        assigneeType = "AGENT",
                                        assigneeLabel = role,
                                    ),
                                ).onSuccess { updated ->
                                    applyUpdate(updated)
                                    inspectedTask = updated.tasks.firstOrNull { it.id == t.id }
                                    onShowMessage("已调整负责人为 $role")
                                }.onFailure {
                                    onShowMessage(it.message ?: "改派失败")
                                }
                            }
                        }
                    },
                    onCopyBrief = {
                        clipboard.setText(AnnotatedString(agentTaskCopyText(t, number, orderedAgentTasks)))
                        onShowMessage("已复制任务指令")
                    },
                    onDismiss = { inspectedTask = null },
                )
            }
        } else {
            val assignOptions = if (detail == null) {
                emptyList()
            } else {
                val names = detail.members.map { it.nickname }
                if (names.size <= 1) names + "待认领" else names
            }
            AlertDialog(
                onDismissRequest = { inspectedTask = null },
                title = { Text(t.title, fontWeight = FontWeight.Bold, fontSize = 16.sp) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "负责组员：${t.assigneeLabel}",
                            fontSize = 13.sp,
                            color = LingGouColors.SunsetApricot,
                            fontWeight = FontWeight.SemiBold,
                        )
                        if (detail != null && assignOptions.isNotEmpty()) {
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                assignOptions.forEach { opt ->
                                    val selected = opt == t.assigneeLabel
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(if (selected) LingGouColors.ActivePillFill else LingGouColors.AlmondTile)
                                            .clickable {
                                                if (!selected) {
                                                    scope.launch {
                                                        repo.patchTask(
                                                            detail.id,
                                                            t.id,
                                                            PatchTaskRequest(
                                                                assigneeType = "HUMAN",
                                                                assigneeLabel = opt,
                                                            ),
                                                        ).onSuccess { updated ->
                                                            applyUpdate(updated)
                                                            inspectedTask = updated.tasks.firstOrNull { it.id == t.id }
                                                            onShowMessage("已重新指派给 $opt")
                                                        }.onFailure {
                                                            onShowMessage(it.message ?: "改派失败")
                                                        }
                                                    }
                                                }
                                            }
                                            .padding(horizontal = 10.dp, vertical = 5.dp),
                                    ) {
                                        Text(
                                            text = opt,
                                            fontSize = 11.sp,
                                            color = if (selected) Color.White else LingGouColors.WarmTaupe,
                                        )
                                    }
                                }
                            }
                        }
                        Text(
                            text = t.agentBrief ?: "点击上方成员标签可随时调整该任务负责人，也可点击「追加任务」补充更多小组任务。",
                            fontSize = 13.sp,
                            color = LingGouColors.EspressoInk,
                        )
                    }
                },
                confirmButton = {},
                dismissButton = {
                    TextButton(onClick = { inspectedTask = null }) {
                        Text("关闭", color = LingGouColors.WarmTaupe)
                    }
                },
            )
        }
    }

    // Export Preview & System Share Dialog
    exportPreview?.let { exp ->
        AlertDialog(
            onDismissRequest = { exportPreview = null },
            title = { Text("已生成 ${exp.filename}", fontWeight = FontWeight.Bold) },
            text = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(LingGouColors.AlmondTile)
                        .verticalScroll(rememberScrollState())
                        .padding(12.dp),
                ) {
                    Text(text = exp.content, fontSize = 11.sp, color = LingGouColors.EspressoInk)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, exp.filename)
                        putExtra(Intent.EXTRA_TEXT, exp.content)
                    }
                    context.startActivity(Intent.createChooser(shareIntent, "分享 ${exp.filename}"))
                }) {
                    Text("分享文件", color = LingGouColors.SunsetApricot, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        clipboard.setText(AnnotatedString(exp.content))
                        onShowMessage("已复制 ${exp.filename} 全部内容")
                    }) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp), tint = LingGouColors.EspressoInk)
                        Spacer(Modifier.width(4.dp))
                        Text("复制", color = LingGouColors.EspressoInk)
                    }
                    TextButton(onClick = { exportPreview = null }) {
                        Text("关闭", color = LingGouColors.WarmTaupe)
                    }
                }
            },
        )
    }
}

private fun filterNonModeTasksInAgentsMd(content: String, project: ProjectDetailDto): String {
    val visibleIds = visibleTasks(project.tasks, project.collabMode).map { it.id }.toSet()
    val hiddenTitles = project.tasks
        .filter { it.id !in visibleIds }
        .map { it.title.trim() }
        .filter { it.isNotEmpty() }
        .distinct()
    if (hiddenTitles.isEmpty()) return content
    return content.lineSequence()
        .filterNot { line -> hiddenTitles.any { title -> line.contains(title) } }
        .joinToString("\n")
}

@Composable
private fun TaskRowItem(
    task: ProjectTaskDto,
    onToggleDone: () -> Unit,
    onInspect: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onInspect)
            .padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .background(if (task.isDone) LingGouColors.JadeSignal else Color.Transparent)
                .border(
                    width = 1.5.dp,
                    color = if (task.isDone) LingGouColors.JadeSignal else LingGouColors.MutedTaupe,
                    shape = CircleShape,
                )
                .clickable(onClick = onToggleDone),
            contentAlignment = Alignment.Center,
        ) {
            if (task.isDone) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "完成",
                    tint = LingGouColors.OnPrimaryInk,
                    modifier = Modifier.size(13.dp),
                )
            }
        }

        Spacer(Modifier.width(10.dp))

        Text(
            text = task.title,
            fontSize = 13.sp,
            color = if (task.isDone) LingGouColors.WarmTaupe else LingGouColors.EspressoInk,
            textDecoration = if (task.isDone) TextDecoration.LineThrough else TextDecoration.None,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )

        Spacer(Modifier.width(8.dp))

        val badgeBg = if (task.assigneeLabel == "待认领") LingGouColors.ChipUnselectedBg else LingGouColors.JadeWash
        val badgeFg = if (task.assigneeLabel == "待认领") LingGouColors.WarmTaupe else LingGouColors.JadeSignal
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(badgeBg)
                .padding(horizontal = 9.dp, vertical = 4.dp),
        ) {
            Text(
                text = task.assigneeLabel,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = badgeFg,
            )
        }
    }
}
