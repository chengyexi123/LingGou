package com.linggou.app.backend

import android.net.Uri
import com.linggou.app.core.local.DesignSkillCatalog
import com.linggou.app.core.local.LocalExportEngine
import com.linggou.app.core.local.LocalWorkspaceStore
import com.linggou.app.core.local.SessionState
import com.linggou.app.core.network.*
import com.linggou.app.feature.project.isLegacyAgentTemplate
import com.linggou.app.feature.project.workBlockers
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject

private const val DESKTOP_PLATFORM = "DESKTOP"

/**
 * 仅当处于桌面端上下文时，将复用的桌面布局模板收敛为中性桌面说明，
 * 保留 id、结构 code 与难度，不携带任何特定技术栈信息。
 */
internal fun neutralizeDesktopLayout(
    layout: LayoutTemplateDto,
    contextPlatform: String? = layout.platform,
): LayoutTemplateDto {
    if (contextPlatform?.equals(DESKTOP_PLATFORM, ignoreCase = true) != true) return layout
    return when (layout.structureCode) {
        "DESKTOP_3PANE" -> layout.copy(
            name = "三栏工作台",
            platform = DESKTOP_PLATFORM,
            summary = "桌面端三栏式工作台布局：左侧导航、中间主工作区、右侧属性或详情面板，信息层级清晰。",
            bestFor = "适合桌面端工具类、管理台、编辑器等需要同时浏览导航、内容与详情的工作场景。",
            recommendedComponents = listOf(
                "左侧导航栏",
                "顶部工具栏",
                "主工作区",
                "右侧详情面板",
                "分栏拖拽分隔条",
                "状态栏",
            ),
        )
        "SPLIT_API_STUDIO" -> layout.copy(
            name = "分屏调试工作台",
            platform = DESKTOP_PLATFORM,
            summary = "桌面端左右分栏调试工作台布局：左侧配置与操作区域、右侧结果与数据展示区域，便于并排对照。",
            bestFor = "适合桌面端接口调试、数据查看、日志分析等需要左右并排操作与结果反馈的工作场景。",
            recommendedComponents = listOf(
                "顶部工具栏",
                "左侧配置面板",
                "右侧结果面板",
                "分栏拖拽分隔条",
                "标签页切换",
                "状态栏",
            ),
        )
        "COMMAND_DOCK_STUDIO" -> layout.copy(
            platform = DESKTOP_PLATFORM,
            recommendedComponents = listOf(
                "命令搜索框",
                "可调分屏",
                "悬浮工具栏",
                "多标签工作区",
                "状态栏",
            ),
        )
        else -> layout
    }
}

private data class WorkBriefMeta(val key: String, val dependencies: List<String>)

private fun isGeneratedWorkBrief(brief: String?): Boolean =
    brief?.lineSequence()?.firstOrNull()?.trim()?.startsWith("LGWORK1:") == true

private fun extractWorkBriefMeta(brief: String?): WorkBriefMeta? {
    if (!isGeneratedWorkBrief(brief)) return null
    val firstLine = brief?.lineSequence()?.firstOrNull()?.trim().orEmpty()
    val payload = firstLine.removePrefix("LGWORK1:").trim()
    check(payload.isNotEmpty()) { "任务 agentBrief 的 LGWORK1 标记缺少 JSON" }
    val obj = try {
        Json.parseToJsonElement(payload).jsonObject
    } catch (_: Exception) {
        error("任务 agentBrief 的 LGWORK1 JSON 格式无效")
    }
    val key = (obj["key"] as? JsonPrimitive)?.takeIf { it.isString }?.content?.trim().orEmpty()
    check(key.isNotEmpty()) { "任务 agentBrief 缺少有效的 key" }
    val depsElement = obj["dependencies"]
    check(depsElement is JsonArray) { "任务 agentBrief 的 dependencies 必须是字符串数组" }
    val deps = depsElement.map { el ->
        val prim = el as? JsonPrimitive
        check(prim != null && prim.isString) { "任务 agentBrief 的 dependencies 必须是字符串数组" }
        val dep = prim.content.trim()
        check(dep.isNotEmpty()) { "同任务依赖 key 不能为空" }
        dep
    }
    return WorkBriefMeta(key, deps)
}

private fun isSameAgentSnapshot(current: ProjectTaskDto, expected: ProjectTaskDto): Boolean =
    current.id == expected.id &&
        current.title == expected.title &&
        current.priority == expected.priority &&
        current.assigneeLabel == expected.assigneeLabel &&
        current.isDone == expected.isDone &&
        current.agentBrief == expected.agentBrief

/** 手工任务：既不是本次生成的 LGWORK1 元数据任务，也不是可升级的历史五角色模板。 */
private fun isManualAgentTask(task: ProjectTaskDto): Boolean =
    !isGeneratedWorkBrief(task.agentBrief) && !isLegacyAgentTemplate(task)

/**
 * 从被撤销完成（或未完成）的任务出发，沿前置依赖递归清空下游生成任务的完成状态。
 * 手动任务与独立分支不受影响。
 */
private fun rollbackDownstreamGeneratedTasks(
    tasks: List<ProjectTaskDto>,
    revokedIds: Set<Int>,
    manualIds: Set<Int> = emptySet(),
): List<ProjectTaskDto> {
    if (revokedIds.isEmpty()) return tasks
    val keyToTaskId = HashMap<String, Int>()
    for (task in tasks) {
        val meta = extractWorkBriefMeta(task.agentBrief) ?: continue
        keyToTaskId[meta.key] = task.id
    }
    val dependents = HashMap<Int, MutableList<Int>>()
    for (task in tasks) {
        val depIds = buildSet {
            task.dependsOnTaskId?.let { add(it) }
            extractWorkBriefMeta(task.agentBrief)?.dependencies?.forEach { depKey ->
                keyToTaskId[depKey]?.let { add(it) }
            }
        }
        for (depId in depIds) dependents.getOrPut(depId) { mutableListOf() } += task.id
    }
    val byId = tasks.associateBy { it.id }
    val cleared = HashSet<Int>()
    val visited = HashSet<Int>(revokedIds)
    val queue = ArrayDeque<Int>()
    queue.addAll(revokedIds)
    while (queue.isNotEmpty()) {
        val id = queue.removeFirst()
        for (dependentId in dependents[id].orEmpty()) {
            if (!visited.add(dependentId)) continue
            val dependent = byId[dependentId] ?: continue
            if (dependent.id in manualIds || isManualAgentTask(dependent)) {
                if (!dependent.isDone) queue.addLast(dependentId)
                continue
            }
            if (dependent.isDone) cleared += dependentId
            queue.addLast(dependentId)
        }
    }
    if (cleared.isEmpty()) return tasks
    return tasks.map { task -> if (task.id in cleared) task.copy(isDone = false) else task }
}

internal class PhoneService(
    private val localStore: LocalWorkspaceStore,
    private val directAi: DirectAiClient,
    private val session: SessionState,
) {
    private fun buildDefaultTasksForMode(
        project: ProjectDetailDto,
        targetMode: String,
        startTaskId: Int,
        startSortOrder: Int,
    ): List<ProjectTaskDto> {
        var nextId = startTaskId
        var sort = startSortOrder
        val refs = project.moodboard.joinToString("、") { it.title }.ifBlank { "项目情绪板" }
        return if (targetMode == "SOLO_AGENTS") {
            val roles = project.agentRoles.takeIf { it.size >= 5 }
                ?: listOf("Architect", "Worker-A", "Worker-B", "Reviewer", "Integrator")
            listOf(
                ProjectTaskDto(
                    id = nextId++,
                    title = "P0 冻结 Spec 契约与目录所有权",
                    priority = "MVP",
                    isDone = false,
                    assigneeType = "AGENT",
                    assigneeUserId = null,
                    assigneeLabel = roles[0],
                    agentBrief = "[模式] 主分支串行前置\n[独占目录] docs/SPEC.md, DESIGN.md\n[执行要求] 冻结「${project.name}」接口契约与数据模型，明确 Worker-A 与 Worker-B 互斥目录。\n[验收标准] 输出 SPEC.md 与接口 DTO 定义。",
                    sortOrder = sort++,
                ),
                ProjectTaskDto(
                    id = nextId++,
                    title = "P1 并行切片 A：数据与核心服务",
                    priority = "MVP",
                    isDone = false,
                    assigneeType = "AGENT",
                    assigneeUserId = null,
                    assigneeLabel = roles[1],
                    agentBrief = "[Worktree] claude --worktree wt-core-data (分支 wt/core-data，端口 3001)\n[独占目录] server/src/ 与 core/data/\n[执行要求] 按 SPEC.md 契约实现核心业务接口、状态管理与离线兜底逻辑。\n[验收标准] 跑通编译与核心接口冒烟测试，提交至 wt/core-data。",
                    sortOrder = sort++,
                ),
                ProjectTaskDto(
                    id = nextId++,
                    title = "P1 并行切片 B：界面与交互动效",
                    priority = "MVP",
                    isDone = false,
                    assigneeType = "AGENT",
                    assigneeUserId = null,
                    assigneeLabel = roles[2],
                    agentBrief = "[Worktree] claude --worktree wt-ui-flow (分支 wt/ui-flow，端口 3002)\n[独占目录] feature/ 与 designsystem/\n[执行要求] 按 DESIGN.md 与情绪板（$refs）在 ${project.platform} 端实现核心界面与交互。\n[验收标准] Debug 构建通过并截图自检，提交至 wt/ui-flow。",
                    sortOrder = sort++,
                ),
                ProjectTaskDto(
                    id = nextId++,
                    title = "P2 全新上下文对抗审查与挑刺",
                    priority = "MVP",
                    isDone = false,
                    assigneeType = "AGENT",
                    assigneeUserId = null,
                    assigneeLabel = roles[3],
                    agentBrief = "[模式] 开启全新无上下文只读会话（Read-Only）\n[审查范围] git diff main...wt/core-data 与 main...wt/ui-flow\n[执行要求] 对照 SPEC.md 和 DESIGN.md 核查字段错位、异常兜底与暗色对比度。\n[验收标准] 输出 P0/P1/P2 审查清单，无阻断缺陷后放行。",
                    sortOrder = sort++,
                ),
                ProjectTaskDto(
                    id = nextId++,
                    title = "P3 Worktree 合流、收口与 E2E",
                    priority = "BONUS",
                    isDone = false,
                    assigneeType = "AGENT",
                    assigneeUserId = null,
                    assigneeLabel = roles[4],
                    agentBrief = "[模式] 主仓库单点合流与依赖收口\n[执行要求] 顺序合并 wt/core-data 与 wt/ui-flow，统一收口 Lockfile，清理临时 worktree 并完成全量构建。\n[验收标准] 全量构建退出码 0，主链路实测无崩溃。",
                    sortOrder = sort++,
                ),
            )
        } else {
            val members = project.members
            val firstMember = members.getOrNull(0)
            val secondMember = members.getOrNull(1)
            val firstLabel = firstMember?.nickname ?: "组长"
            val firstUserId = firstMember?.userId
            val secondLabel = secondMember?.nickname ?: "待认领"
            val secondUserId = secondMember?.userId
            listOf(
                ProjectTaskDto(
                    id = nextId++,
                    title = "设计「${project.name}」数据结构与模块",
                    priority = "MVP",
                    isDone = false,
                    assigneeType = "HUMAN",
                    assigneeUserId = firstUserId,
                    assigneeLabel = firstLabel,
                    agentBrief = null,
                    sortOrder = sort++,
                ),
                ProjectTaskDto(
                    id = nextId++,
                    title = "复刻情绪板核心 UI 页面 (${project.platform})",
                    priority = "MVP",
                    isDone = false,
                    assigneeType = "HUMAN",
                    assigneeUserId = secondUserId,
                    assigneeLabel = secondLabel,
                    agentBrief = null,
                    sortOrder = sort++,
                ),
                ProjectTaskDto(
                    id = nextId++,
                    title = "完成核心交互与前后端数据联调",
                    priority = "MVP",
                    isDone = false,
                    assigneeType = "HUMAN",
                    assigneeUserId = firstUserId,
                    assigneeLabel = firstLabel,
                    agentBrief = null,
                    sortOrder = sort++,
                ),
                ProjectTaskDto(
                    id = nextId++,
                    title = "整理答辩 PPT 截图与演示文档",
                    priority = "BONUS",
                    isDone = false,
                    assigneeType = "HUMAN",
                    assigneeUserId = secondUserId,
                    assigneeLabel = secondLabel,
                    agentBrief = null,
                    sortOrder = sort++,
                ),
            )
        }
    }

    private fun generateInviteCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return (1..6).map { chars.random() }.joinToString("")
    }

    suspend fun fetchMe(): Result<UserDto> {
        return runCatching {
            val db = localStore.read(session.nickname)
            val userUploads = db.examples.count { it.sourceType == "USER_UPLOAD" } +
                db.palettes.count { it.sourceCategory == "USER_UPLOAD" }
            UserDto(
                id = 1,
                account = "手机独立离线模式",
                nickname = session.nickname,
                avatarColor = "#2ED39A",
                uploadedCount = userUploads,
                projectCount = db.projects.size,
            )
        }
    }

    suspend fun resetLocalWorkspace(): Result<Unit> = runCatching {
        localStore.resetToSeed(session.nickname)
        Unit
    }

    suspend fun fetchGallery(
        platform: String?,
        category: String?,
        query: String?,
    ): Result<List<UiExampleDto>> {
        return runCatching {
            val db = localStore.read(session.nickname)
            val q = query?.trim()?.lowercase().orEmpty()
            db.examples
                .filter { item ->
                    (platform == null || item.platform.equals(platform, ignoreCase = true)) &&
                        (category == null || item.category.equals(category, ignoreCase = true)) &&
                        (q.isEmpty() || item.title.lowercase().contains(q) || item.techStack.lowercase().contains(q))
                }
                .sortedWith(
                    compareByDescending<UiExampleDetailDto> { it.sourceType == "USER_UPLOAD" }
                        .thenBy { it.id },
                )
                .map { item ->
                    UiExampleDto(
                        id = item.id,
                        title = item.title,
                        platform = item.platform,
                        category = item.category,
                        techStack = item.techStack,
                        difficulty = item.difficulty,
                        coverImageUrl = item.coverImageUrl,
                        aspectRatio = item.aspectRatio,
                        palette = item.palette,
                        sourceType = item.sourceType,
                        screenCount = item.screens.size.coerceAtLeast(1),
                    )
                }
        }
    }

    suspend fun fetchExampleDetail(id: Int): Result<UiExampleDetailDto> {
        return runCatching {
            val db = localStore.read(session.nickname)
            db.examples.firstOrNull { it.id == id } ?: error("未找到该 UI 图例")
        }
    }

    suspend fun aiAnalyzeExample(id: Int): Result<AiAnalyzeResponseDto> {
        return runCatching {
            val db = localStore.read(session.nickname)
            val item = db.examples.firstOrNull { it.id == id } ?: error("未找到该 UI 图例")
            val response = directAi.analyzeUiExample(session, item)
            localStore.update(session.nickname) { state ->
                val updated = state.examples.map { ex ->
                    if (ex.id == id) {
                        ex.copy(
                            aiBreakdown = response.aiBreakdown,
                            palette = response.aiBreakdown.extractedPalette
                                .takeIf { it.size >= 4 } ?: ex.palette,
                        )
                    } else {
                        ex
                    }
                }
                state.copy(examples = updated) to response
            }
        }
    }

    suspend fun aiDistillExampleSkill(id: Int): Result<AiDistillSkillResponseDto> {
        return runCatching {
            val db = localStore.read(session.nickname)
            val item = db.examples.firstOrNull { it.id == id } ?: error("未找到该 UI 图例")
            val (mode, drafted) = directAi.distillUiSkill(session, item)
            val savedSkill = localStore.update(session.nickname) { state ->
                val existingSkills = DesignSkillCatalog.resolveSkills(state.skills)
                val newId = DesignSkillCatalog.nextAvailableSkillId(state.nextSkillId, existingSkills)
                val created = drafted.copy(id = newId, isCustom = true)
                state.copy(
                    skills = DesignSkillCatalog.sortCatalog(listOf(created) + existingSkills),
                    nextSkillId = newId + 1,
                ) to created
            }
            AiDistillSkillResponseDto(mode = mode, skill = savedSkill)
        }
    }

    suspend fun uploadGalleryImage(
        uri: Uri,
        title: String,
        platform: String,
        category: String,
        techStack: String,
    ): Result<UiExampleDto> {
        return runCatching {
            val savedUri = localStore.saveUserImage(uri, "ui")
            val defaultPalette = listOf("#2ED39A", "#0E1013", "#F3F5F8", "#20242C")
            localStore.update(session.nickname) { state ->
                val newId = state.nextExampleId
                val detail = UiExampleDetailDto(
                    id = newId,
                    title = title,
                    platform = platform,
                    category = category,
                    techStack = techStack,
                    difficulty = 2,
                    coverImageUrl = savedUri,
                    aspectRatio = 0.75f,
                    palette = defaultPalette,
                    sourceType = "USER_UPLOAD",
                    uploader = UploaderDto(1, session.nickname),
                    screens = listOf(UiScreenDto(newId * 10, newId, savedUri, title, 1)),
                )
                val dto = UiExampleDto(
                    id = newId,
                    title = title,
                    platform = platform,
                    category = category,
                    techStack = techStack,
                    difficulty = 2,
                    coverImageUrl = savedUri,
                    aspectRatio = 0.75f,
                    palette = defaultPalette,
                    sourceType = "USER_UPLOAD",
                    screenCount = 1,
                )
                state.copy(
                    examples = listOf(detail) + state.examples,
                    nextExampleId = newId + 1,
                ) to dto
            }
        }
    }

    suspend fun fetchThemes(
        duration: String?,
        platform: String?,
        antiCliche: Boolean,
    ): Result<List<ProjectThemeDto>> {
        return runCatching {
            val db = localStore.read(session.nickname)
            db.themes.filter { t ->
                (duration == null || t.durationTag.equals(duration, ignoreCase = true)) &&
                    (platform == null || t.platform.equals(platform, ignoreCase = true)) &&
                    (!antiCliche || t.isAntiCliche)
            }
        }
    }

    suspend fun aiRemixThemes(req: AiRemixRequest): Result<AiRemixResponseDto> {
        return runCatching {
            val db = localStore.read(session.nickname)
            val baseTitle = req.baseThemeId?.let { id -> db.themes.firstOrNull { it.id == id }?.title }
            directAi.remixThemes(session, req, baseTitle)
        }
    }

    suspend fun assistPlan(req: PlanAssistRequest): Result<PlanAssistResult> {
        return try {
            Result.success(directAi.assistPlan(session, req))
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Result.success(localPlanAssist(req).copy(live = false))
        }
    }

    suspend fun fetchProjects(): Result<List<ProjectSummaryDto>> {
        return runCatching {
            val db = localStore.read(session.nickname)
            db.projects.map { it.toSummary() }
        }
    }

    suspend fun createProject(req: CreateProjectRequest): Result<ProjectDetailDto> {
        return runCatching {
            val created = localStore.update(session.nickname) { state ->
                val newId = state.nextProjectId
                val catalog = DesignSkillCatalog.resolveSkills(state.skills)
                val defaultSkill = DesignSkillCatalog.defaultDesignSkill(catalog)
                val defaultLayout = if (req.platform.equals(DESKTOP_PLATFORM, ignoreCase = true)) {
                    state.layouts.firstOrNull { it.structureCode == "DESKTOP_3PANE" }
                        ?.let { neutralizeDesktopLayout(it, req.platform) }
                } else {
                    state.layouts.firstOrNull { it.platform == req.platform } ?: state.layouts.firstOrNull()
                }
                val project = ProjectDetailDto(
                    id = newId,
                    name = req.name.trim(),
                    description = req.description.trim(),
                    platform = req.platform,
                    durationTag = req.durationTag,
                    collabMode = req.collabMode,
                    inviteCode = generateInviteCode(),
                    ownerId = 1,
                    themeId = req.themeId,
                    paletteName = "暗夜曜石 · 默认",
                    layoutTemplate = defaultLayout,
                    pageSkill = defaultSkill,
                    agentRoles = emptyList(),
                    palette = listOf("#2ED39A", "#0E1013", "#F3F5F8", "#20242C"),
                    progress = 0,
                    members = listOf(ProjectMemberDto(1, session.nickname, "local@linggou.app", "#2ED39A", "OWNER")),
                    moodboard = emptyList(),
                    tasks = emptyList(),
                )
                state.copy(
                    projects = listOf(project) + state.projects,
                    skills = catalog,
                    nextProjectId = newId + 1,
                    nextSkillId = DesignSkillCatalog.nextAvailableSkillId(state.nextSkillId, catalog),
                ) to project
            }
            created
        }
    }

    suspend fun joinProject(inviteCode: String): Result<ProjectDetailDto> {
        return runCatching {
            val code = inviteCode.trim().uppercase()
            val db = localStore.read(session.nickname)
            val catalog = DesignSkillCatalog.resolveSkills(db.skills)
            val found = db.projects.firstOrNull { it.inviteCode.equals(code, ignoreCase = true) }
                ?: error("本机没有这个项目，跨设备加入需要切换到外部服务")
            DesignSkillCatalog.applyDefaultIfUnset(found, catalog)
        }
    }

    suspend fun fetchProjectDetail(id: Int): Result<ProjectDetailDto> {
        return runCatching {
            val db = localStore.read(session.nickname)
            val catalog = DesignSkillCatalog.resolveSkills(db.skills)
            val found = db.projects.firstOrNull { it.id == id } ?: error("项目不存在")
            DesignSkillCatalog.applyDefaultIfUnset(found, catalog)
                .copy(progress = computeProgress(found.tasks, found.collabMode))
        }
    }

    suspend fun patchProject(id: Int, req: PatchProjectRequest): Result<ProjectDetailDto> {
        return runCatching {
            localStore.update(session.nickname) { state ->
                val catalog = DesignSkillCatalog.resolveSkills(state.skills)
                val targetLayout = req.layoutTemplateId?.let { lid ->
                    state.layouts.firstOrNull { it.id == lid } ?: error("布局模板不存在")
                }
                val targetSkill = req.pageSkillId?.let { sid ->
                    DesignSkillCatalog.findSkillById(catalog, sid)
                        ?: error("未找到对应的设计 Skill (#$sid)")
                }
                var updatedProject: ProjectDetailDto? = null
                var nextTaskId = state.nextTaskId
                val nextProjects = state.projects.map { p ->
                    if (p.id == id) {
                        val nextMode = req.collabMode ?: p.collabMode
                        val targetType = if (nextMode == "SOLO_AGENTS") "AGENT" else "HUMAN"
                        val nextTasks = if (
                            req.collabMode != null &&
                            nextMode != "SOLO_AGENTS" &&
                            p.tasks.none { it.assigneeType == targetType }
                        ) {
                            val startSort = (p.tasks.maxOfOrNull { it.sortOrder } ?: 0) + 1
                            val seeded = buildDefaultTasksForMode(p, nextMode, nextTaskId, startSort)
                            nextTaskId += seeded.size
                            p.tasks + seeded
                        } else {
                            p.tasks
                        }
                        val np = p.copy(
                            name = req.name ?: p.name,
                            collabMode = nextMode,
                            agentRoles = req.agentRoles ?: p.agentRoles,
                            palette = req.palette ?: p.palette,
                            paletteName = req.paletteName ?: p.paletteName,
                            layoutTemplate = (if (req.layoutTemplateId != null) targetLayout else p.layoutTemplate)
                                ?.let { neutralizeDesktopLayout(it, p.platform) },
                            pageSkill = if (req.pageSkillId != null) targetSkill else p.pageSkill,
                            tasks = nextTasks,
                            progress = computeProgress(nextTasks, nextMode),
                        )
                        updatedProject = np
                        np
                    } else {
                        p
                    }
                }
                val resolvedUpdated = updatedProject?.let {
                    DesignSkillCatalog.applyDefaultIfUnset(it, catalog)
                } ?: error("项目不存在")
                val nextSkills = if (req.pageSkillId != null) catalog else state.skills
                state.copy(
                    projects = nextProjects,
                    skills = nextSkills,
                    nextTaskId = nextTaskId,
                    nextSkillId = DesignSkillCatalog.nextAvailableSkillId(state.nextSkillId, nextSkills),
                ) to resolvedUpdated
            }
        }
    }

    suspend fun addToMoodboard(projectId: Int, uiExampleId: Int, note: String = ""): Result<ProjectDetailDto> {
        return runCatching {
            localStore.update(session.nickname) { state ->
                val ex = state.examples.firstOrNull { it.id == uiExampleId } ?: error("UI 图例不存在")
                var updatedProject: ProjectDetailDto? = null
                var nextMbId = state.nextMoodboardId
                val nextProjects = state.projects.map { p ->
                    if (p.id == projectId) {
                        val exists = p.moodboard.any { it.uiExampleId == uiExampleId }
                        val newMoodboard = if (exists) {
                            p.moodboard.map { if (it.uiExampleId == uiExampleId) it.copy(note = note) else it }
                        } else {
                            p.moodboard + MoodboardItemDto(
                                id = nextMbId++,
                                uiExampleId = ex.id,
                                title = ex.title,
                                techStack = ex.techStack,
                                coverImageUrl = ex.coverImageUrl,
                                palette = ex.palette,
                                note = note,
                                addedBy = session.nickname,
                            )
                        }
                        val np = p.copy(moodboard = newMoodboard)
                        updatedProject = np
                        np
                    } else {
                        p
                    }
                }
                val resolved = updatedProject?.let {
                    DesignSkillCatalog.applyDefaultIfUnset(it, DesignSkillCatalog.resolveSkills(state.skills))
                } ?: error("项目不存在")
                state.copy(projects = nextProjects, nextMoodboardId = nextMbId) to resolved
            }
        }
    }

    suspend fun removeFromMoodboard(projectId: Int, uiExampleId: Int): Result<ProjectDetailDto> {
        return runCatching {
            localStore.update(session.nickname) { state ->
                var updatedProject: ProjectDetailDto? = null
                val nextProjects = state.projects.map { p ->
                    if (p.id == projectId) {
                        val np = p.copy(moodboard = p.moodboard.filterNot { it.uiExampleId == uiExampleId })
                        updatedProject = np
                        np
                    } else {
                        p
                    }
                }
                val resolved = updatedProject?.let {
                    DesignSkillCatalog.applyDefaultIfUnset(it, DesignSkillCatalog.resolveSkills(state.skills))
                } ?: error("项目不存在")
                state.copy(projects = nextProjects) to resolved
            }
        }
    }

    suspend fun createTask(projectId: Int, req: CreateTaskRequest): Result<ProjectDetailDto> {
        return runCatching {
            localStore.update(session.nickname) { state ->
                var updatedProject: ProjectDetailDto? = null
                var nextTaskId = state.nextTaskId
                val nextProjects = state.projects.map { p ->
                    if (p.id == projectId) {
                        val task = ProjectTaskDto(
                            id = nextTaskId++,
                            title = req.title.trim(),
                            priority = req.priority,
                            isDone = false,
                            assigneeType = req.assigneeType,
                            assigneeUserId = req.assigneeUserId,
                            assigneeLabel = req.assigneeLabel,
                            agentBrief = req.agentBrief,
                            sortOrder = (p.tasks.maxOfOrNull { it.sortOrder } ?: 0) + 1,
                        )
                        val tasks = p.tasks + task
                        val np = p.copy(tasks = tasks, progress = computeProgress(tasks, p.collabMode))
                        updatedProject = np
                        np
                    } else {
                        p
                    }
                }
                val resolved = updatedProject?.let {
                    DesignSkillCatalog.applyDefaultIfUnset(it, DesignSkillCatalog.resolveSkills(state.skills))
                } ?: error("项目不存在")
                state.copy(projects = nextProjects, nextTaskId = nextTaskId) to resolved
            }
        }
    }

    suspend fun patchTask(projectId: Int, taskId: Int, req: PatchTaskRequest): Result<ProjectDetailDto> {
        return runCatching {
            localStore.update(session.nickname) { state ->
                var updatedProject: ProjectDetailDto? = null
                val nextProjects = state.projects.map { p ->
                    if (p.id == projectId) {
                        val currentTarget = p.tasks.firstOrNull { it.id == taskId }
                        val patched = p.tasks.map { t ->
                            if (t.id == taskId) {
                                if (req.isDone == true && !t.isDone) {
                                    val blockers = workBlockers(t, p.tasks)
                                    check(blockers.isEmpty()) {
                                        "请先完成前置任务：${blockers.joinToString("、")}"
                                    }
                                }
                                t.copy(
                                    isDone = req.isDone ?: t.isDone,
                                    title = req.title ?: t.title,
                                    assigneeType = req.assigneeType ?: t.assigneeType,
                                    assigneeLabel = req.assigneeLabel ?: t.assigneeLabel,
                                    agentBrief = req.agentBrief ?: t.agentBrief,
                                )
                            } else {
                                t
                            }
                        }
                        val tasks = if (req.isDone == false && currentTarget?.isDone == true) {
                            rollbackDownstreamGeneratedTasks(patched, setOf(taskId))
                        } else {
                            patched
                        }
                        val np = p.copy(tasks = tasks, progress = computeProgress(tasks, p.collabMode))
                        updatedProject = np
                        np
                    } else {
                        p
                    }
                }
                val resolved = updatedProject?.let {
                    DesignSkillCatalog.applyDefaultIfUnset(it, DesignSkillCatalog.resolveSkills(state.skills))
                } ?: error("项目不存在")
                state.copy(projects = nextProjects) to resolved
            }
        }
    }

    suspend fun deleteTask(projectId: Int, taskId: Int): Result<ProjectDetailDto> {
        return runCatching {
            localStore.update(session.nickname) { state ->
                var updatedProject: ProjectDetailDto? = null
                val nextProjects = state.projects.map { p ->
                    if (p.id == projectId) {
                        val tasks = p.tasks.filterNot { it.id == taskId }
                        val np = p.copy(tasks = tasks, progress = computeProgress(tasks, p.collabMode))
                        updatedProject = np
                        np
                    } else {
                        p
                    }
                }
                val resolved = updatedProject?.let {
                    DesignSkillCatalog.applyDefaultIfUnset(it, DesignSkillCatalog.resolveSkills(state.skills))
                } ?: error("项目不存在")
                state.copy(projects = nextProjects) to resolved
            }
        }
    }

    suspend fun syncAgentWork(
        projectId: Int,
        expected: List<ProjectTaskDto>,
        tasks: List<ProjectTaskDto>,
    ): Result<ProjectDetailDto> {
        return runCatching {
            localStore.update(session.nickname) { state ->
                val project = state.projects.firstOrNull { it.id == projectId } ?: error("项目不存在")
                check(project.collabMode == "SOLO_AGENTS") { "仅单人多 Agent 模式允许同步 Agent 工作" }
                check(expected.all { it.assigneeType == "AGENT" }) { "expected 仅允许包含 AGENT 任务" }
                check(tasks.all { it.assigneeType == "AGENT" }) { "同步请求仅允许包含 AGENT 任务" }

                val currentAgent = project.tasks.filter { it.assigneeType == "AGENT" }
                val currentById = currentAgent.associateBy { it.id }
                val expectedIds = expected.map { it.id }
                check(expectedIds.size == expectedIds.toSet().size) { "任务列表已发生变化，请刷新后重试" }
                check(expectedIds.toSet() == currentById.keys) { "任务列表已发生变化，请刷新后重试" }
                for (item in expected) {
                    val current = currentById[item.id] ?: error("任务列表已发生变化，请刷新后重试")
                    check(isSameAgentSnapshot(current, item)) { "任务列表已发生变化，请刷新后重试" }
                }

                val proposedIds = tasks.map { it.id }
                check(proposedIds.all { it != 0 }) { "任务 id 无效" }
                check(proposedIds.size == proposedIds.toSet().size) { "任务 id 不能重复" }
                val proposedExistingIds = tasks.filter { it.id > 0 }.map { it.id }
                check(proposedExistingIds.all { currentById.containsKey(it) }) {
                    "原任务 id 不属于当前项目的 AGENT 任务"
                }
                val keptIds = proposedExistingIds.toSet()
                for (old in currentAgent) {
                    if (old.id !in keptIds) {
                        check(isGeneratedWorkBrief(old.agentBrief) || isLegacyAgentTemplate(old)) {
                            "手工任务「${old.title}」受保护，不能删除"
                        }
                    }
                }

                var nextTaskId = state.nextTaskId
                val idMap = HashMap<Int, Int>()
                val allocated = tasks.mapIndexed { index, raw ->
                    val finalId = if (raw.id < 0) {
                        val createdId = nextTaskId++
                        idMap[raw.id] = createdId
                        createdId
                    } else {
                        idMap[raw.id] = raw.id
                        raw.id
                    }
                    Triple(index, raw, finalId)
                }

                val builtTasks = allocated.map { (index, raw, finalId) ->
                    val existing = currentById[finalId]
                    val existingManual = existing != null && isManualAgentTask(existing)
                    val cleanTitle = raw.title.trim()
                    check(cleanTitle.isNotEmpty()) { "任务标题不能为空" }
                    val proposedBrief = raw.agentBrief?.takeIf { it.isNotBlank() }
                    val brief = when {
                        existingManual -> existing?.agentBrief
                        else -> proposedBrief ?: existing?.agentBrief
                    }
                    val resolvedIsDone = when {
                        existingManual -> existing?.isDone ?: false
                        // 生成任务仅允许被核心引擎按受影响范围回退（raw.isDone=false），绝不从 false 自动勾成完成。
                        else -> existing?.isDone == true && raw.isDone
                    }
                    val resolvedLabel = when {
                        existingManual -> existing?.assigneeLabel ?: raw.assigneeLabel
                        // 支持给原有项目更换分工；raw 未指定分工时保留现有指派。
                        else -> raw.assigneeLabel.ifBlank { existing?.assigneeLabel ?: "Agent" }
                    }
                    ProjectTaskDto(
                        id = finalId,
                        title = if (existingManual) existing?.title ?: cleanTitle else cleanTitle,
                        priority = if (existingManual) {
                            existing?.priority ?: "MVP"
                        } else {
                            raw.priority.trim().ifBlank { "MVP" }
                        },
                        isDone = resolvedIsDone,
                        assigneeType = "AGENT",
                        assigneeUserId = existing?.assigneeUserId,
                        assigneeLabel = resolvedLabel,
                        agentBrief = brief,
                        dependsOnTaskId = null,
                        sortOrder = index,
                    )
                }

                val preservedTasks = project.tasks.filter { it.assigneeType != "AGENT" }
                val finalIdSet = preservedTasks.map { it.id }.toSet() + builtTasks.map { it.id }
                val resolvedTasks = allocated.mapIndexed { idx, (_, raw, finalId) ->
                    val existing = currentById[finalId]
                    val existingManual = existing != null && isManualAgentTask(existing)
                    val rawDep = if (existingManual) existing?.dependsOnTaskId else raw.dependsOnTaskId
                    val resolvedDep = rawDep?.let { idMap[it] ?: it }
                    if (resolvedDep != null) {
                        check(resolvedDep != finalId) { "任务不能依赖自身" }
                        check(resolvedDep in finalIdSet) { "前置依赖任务不存在" }
                    }
                    builtTasks[idx].copy(dependsOnTaskId = resolvedDep)
                }

                val metaByKey = LinkedHashMap<String, WorkBriefMeta>()
                for (task in resolvedTasks) {
                    val meta = extractWorkBriefMeta(task.agentBrief) ?: continue
                    check(!metaByKey.containsKey(meta.key)) { "任务依赖 key 重复：${meta.key}" }
                    metaByKey[meta.key] = meta
                }
                for (meta in metaByKey.values) {
                    for (dep in meta.dependencies) {
                        check(metaByKey.containsKey(dep)) { "任务依赖不存在：$dep" }
                    }
                }
                val visitState = HashMap<String, Int>()
                fun visit(key: String) {
                    when (visitState[key]) {
                        1 -> error("任务依赖存在循环：$key")
                        2 -> return
                    }
                    visitState[key] = 1
                    for (dep in metaByKey[key]?.dependencies.orEmpty()) visit(dep)
                    visitState[key] = 2
                }
                for (key in metaByKey.keys) visit(key)

                val manualIds = allocated.mapNotNull { (_, _, finalId) ->
                    val existing = currentById[finalId]
                    if (existing != null && isManualAgentTask(existing)) finalId else null
                }.toSet()

                // 前置被撤销（raw.isDone=false）或需求变更退回时，递归清空传递依赖它的自动任务完成状态。
                val combinedTasks = preservedTasks + resolvedTasks
                val incompleteIds = combinedTasks.filter { !it.isDone }.map { it.id }.toSet()
                val nextTasks = rollbackDownstreamGeneratedTasks(combinedTasks, incompleteIds, manualIds)
                val np = project.copy(
                    tasks = nextTasks,
                    progress = computeProgress(nextTasks, project.collabMode),
                )
                val catalog = DesignSkillCatalog.resolveSkills(state.skills)
                val resolved = DesignSkillCatalog.applyDefaultIfUnset(np, catalog)
                state.copy(
                    projects = state.projects.map { if (it.id == projectId) resolved else it },
                    nextTaskId = nextTaskId,
                ) to resolved
            }
        }
    }

    suspend fun optimizeAgentWork(prompt: String): Result<String> {
        return directAi.optimizeAgentWork(session, prompt)
    }

    suspend fun aiPlanTasks(projectId: Int, replace: Boolean = false): Result<AiPlanResponseDto> {
        return runCatching {
            val db = localStore.read(session.nickname)
            val project = db.projects.firstOrNull { it.id == projectId } ?: error("项目不存在")
            val (mode, planned) = directAi.planProjectTasks(session, project)
            check(planned.isNotEmpty()) { "未生成有效任务，已保留原任务" }
            val updated = localStore.update(session.nickname) { state ->
                var updatedProject: ProjectDetailDto? = null
                var nextTaskId = state.nextTaskId
                val nextProjects = state.projects.map { p ->
                    if (p.id == projectId) {
                        val base = if (replace) emptyList() else p.tasks
                        var sortCursor = (base.maxOfOrNull { it.sortOrder } ?: 0) + 1
                        val added = planned.map { seed ->
                            ProjectTaskDto(
                                id = nextTaskId++,
                                title = seed.title,
                                priority = seed.priority,
                                isDone = false,
                                assigneeType = seed.assigneeType,
                                assigneeLabel = seed.assigneeLabel,
                                agentBrief = seed.agentBrief,
                                sortOrder = sortCursor++,
                            )
                        }
                        val tasks = base + added
                        val np = p.copy(tasks = tasks, progress = computeProgress(tasks, p.collabMode))
                        updatedProject = np
                        np
                    } else {
                        p
                    }
                }
                val resolved = updatedProject?.let {
                    DesignSkillCatalog.applyDefaultIfUnset(it, DesignSkillCatalog.resolveSkills(state.skills))
                } ?: error("项目不存在")
                state.copy(projects = nextProjects, nextTaskId = nextTaskId) to resolved
            }
            AiPlanResponseDto(mode = mode, project = updated)
        }
    }

    suspend fun exportProject(projectId: Int, type: String): Result<ExportResponseDto> {
        return runCatching {
            val db = localStore.read(session.nickname)
            val catalog = DesignSkillCatalog.resolveSkills(db.skills)
            val project = db.projects.firstOrNull { it.id == projectId } ?: error("项目不存在")
            LocalExportEngine.generate(DesignSkillCatalog.applyDefaultIfUnset(project, catalog), type)
        }
    }

    suspend fun fetchPalettes(source: String?, query: String?): Result<List<ColorPaletteDto>> {
        return runCatching {
            val db = localStore.read(session.nickname)
            val seedPalettes = com.linggou.app.core.local.LocalSeedData.createInitialState(session.nickname).palettes
            val seedByName = seedPalettes.associateBy { it.name }
            val refreshedDb = db.palettes.map { existing ->
                if (existing.sourceCategory != "USER_UPLOAD") {
                    seedByName[existing.name]?.copy(id = existing.id) ?: existing
                } else {
                    existing
                }
            }
            val existingNames = refreshedDb.mapTo(HashSet()) { it.name }
            val mergedPalettes = refreshedDb + seedPalettes.filterNot { it.name in existingNames }
            val q = query?.trim()?.lowercase().orEmpty()
            mergedPalettes
                .filter { p ->
                    (source == null || p.sourceCategory.equals(source, ignoreCase = true)) &&
                        (q.isEmpty() ||
                            p.name.lowercase().contains(q) ||
                            p.artistOrHero.lowercase().contains(q) ||
                            p.subtitle.lowercase().contains(q))
                }
                .sortedWith(
                    compareByDescending<ColorPaletteDto> { it.sourceCategory == "USER_UPLOAD" }
                        .thenBy { it.id },
                )
        }
    }

    suspend fun uploadCustomPalette(
        uri: Uri,
        name: String,
        subtitle: String,
        sourceCategory: String,
        artistOrHero: String,
        colors: List<String>,
        ratios: List<Int>,
    ): Result<ColorPaletteDto> {
        return runCatching {
            val savedUri = localStore.saveUserImage(uri, "palette")
            localStore.update(session.nickname) { state ->
                val newId = state.nextPaletteId
                val created = ColorPaletteDto(
                    id = newId,
                    name = name,
                    subtitle = subtitle,
                    sourceCategory = sourceCategory,
                    artistOrHero = artistOrHero,
                    artworkTitle = name,
                    coverImageUrl = savedUri,
                    colors = colors.take(4),
                    ratios = ratios.take(4),
                    moodTags = listOf("自定义取色", "本地存储"),
                )
                state.copy(
                    palettes = listOf(created) + state.palettes,
                    nextPaletteId = newId + 1,
                ) to created
            }
        }
    }

    suspend fun fetchLayouts(platform: String?): Result<List<LayoutTemplateDto>> {
        return runCatching {
            val db = localStore.read(session.nickname)
            val seedLayouts = com.linggou.app.core.local.LocalSeedData.createInitialState(session.nickname).layouts
            val seedByCode = seedLayouts.associateBy { it.structureCode }
            val refreshedDb = db.layouts.map { existing ->
                seedByCode[existing.structureCode]?.copy(id = existing.id) ?: existing
            }
            val existingCodes = refreshedDb.mapTo(HashSet()) { it.structureCode }
            val mergedLayouts = (refreshedDb + seedLayouts.filterNot { it.structureCode in existingCodes })
                .sortedBy { it.id }
            if (platform.equals(DESKTOP_PLATFORM, ignoreCase = true)) {
                mergedLayouts
                    .filter {
                        it.structureCode == "DESKTOP_3PANE" ||
                            it.structureCode == "SPLIT_API_STUDIO" ||
                            it.structureCode == "COMMAND_DOCK_STUDIO"
                    }
                    .map { neutralizeDesktopLayout(it, platform) }
            } else {
                mergedLayouts.filter { platform == null || it.platform.equals(platform, ignoreCase = true) }
            }
        }
    }

    suspend fun fetchSkills(platform: String?, query: String?): Result<List<PageSkillDto>> {
        return runCatching {
            val db = localStore.read(session.nickname)
            val baseSkills = DesignSkillCatalog.resolveSkills(db.skills)
            val q = query?.trim()?.lowercase().orEmpty()
            DesignSkillCatalog.sortCatalog(
                baseSkills.filter { sk ->
                    (platform == null || sk.platform.equals(platform, ignoreCase = true)) &&
                        (q.isEmpty() ||
                            sk.name.lowercase().contains(q) ||
                            sk.slug.lowercase().contains(q) ||
                            sk.summary.lowercase().contains(q) ||
                            sk.sourceRef.lowercase().contains(q) ||
                            sk.targetUrl.lowercase().contains(q))
                },
            )
        }
    }

    suspend fun createSkill(req: CreatePageSkillRequest): Result<PageSkillDto> {
        return runCatching {
            val baseSlug = req.name.lowercase()
                .replace(Regex("[^a-z0-9]+"), "-")
                .trim('-')
                .take(40)
                .ifBlank { "skill-relay" }
            val cleanUrl = req.targetUrl.trim()
            val hostLabel = req.sourceRef.trim().ifBlank {
                runCatching { java.net.URI(cleanUrl).host?.removePrefix("www.") }.getOrNull() ?: "外部站点"
            }
            localStore.update(session.nickname) { state ->
                val existingSkills = DesignSkillCatalog.resolveSkills(state.skills)
                val newId = DesignSkillCatalog.nextAvailableSkillId(state.nextSkillId, existingSkills)
                val existingSlugs = existingSkills.mapTo(HashSet()) { it.slug.lowercase() }
                var slug = "$baseSlug-${(System.currentTimeMillis() % 10000).toString(36)}"
                if (slug.lowercase() in existingSlugs) {
                    slug = "$baseSlug-$newId"
                }
                val created = PageSkillDto(
                    id = newId,
                    slug = slug,
                    name = req.name.trim(),
                    platform = req.platform,
                    sourceRef = hostLabel,
                    sourceBadge = req.sourceBadge.trim().ifBlank { "自建收录" },
                    targetUrl = cleanUrl,
                    installCmd = req.installCmd.trim(),
                    isFeatured = false,
                    summary = req.summary.trim().ifBlank { "收录自 $hostLabel 的外部 Skill 中转条目" },
                    triggers = req.triggers.ifEmpty { listOf(req.platform, "外部中转") },
                    rules = req.rules,
                    antiPatterns = req.antiPatterns,
                    skillMarkdown = req.skillMarkdown.trim(),
                    isCustom = true,
                )
                state.copy(
                    skills = DesignSkillCatalog.sortCatalog(listOf(created) + existingSkills),
                    nextSkillId = newId + 1,
                ) to created
            }
        }
    }

    suspend fun testAiConnection(
        baseUrl: String,
        apiKey: String,
        model: String,
    ): Result<AiTestResponseDto> {
        return runCatching {
            directAi.testConnection(baseUrl, apiKey, model)
        }
    }
}
