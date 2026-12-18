package com.linggou.app.feature.project

import com.linggou.app.core.network.ProjectDetailDto
import com.linggou.app.core.network.ProjectTaskDto
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

internal data class AgentWorkPlan(
    val tasks: List<ProjectTaskDto>,
    val reason: String,
    val lanes: Int,
    val added: Int,
    val changed: Int,
    val removed: Int,
    val unchanged: Boolean,
    val source: String,
)

@Serializable
internal data class AgentWorkInfo(
    val key: String,
    val dependencies: List<String>,
    val features: List<String>,
    val scope: String,
    val acceptance: String,
    val instruction: String,
    val source: String = "",
    val fingerprint: String = "",
    val sourceSnapshot: String = "",
)

@Serializable
private data class SourceSnapshot(
    val features: List<String> = emptyList(),
    val clauseHashes: List<String> = emptyList(),
    val techHash: String = "",
    val flowHash: String = "",
    val skillHash: String = "",
    val designHash: String = "",
    val desktopHash: String = "",
    val platform: String = "",
)

private data class SourceContent(
    val snapshot: SourceSnapshot,
    val clauses: List<String>,
    val tech: String,
    val flow: String,
    val design: String,
    val desktop: String,
)

private data class DraftUpdate(
    val drafts: List<DraftTask>,
    val featureSetChanged: Boolean = false,
)

private const val META_PREFIX = "LGWORK1:"
private const val KEY_CONVENTION = "work-convention"
private const val KEY_INTEGRATION = "work-integration"
private const val MAX_AI_TASKS = 20
private const val DESKTOP_PLATFORM = "DESKTOP"
private const val DESKTOP_PREFIX = "桌面交付："
private val DESIGN_MARKERS = listOf(
    "遵循设计 Skill「", "遵循视觉预设「", "沿用布局骨架「", "沿用配色方案「", "配色：",
)
private const val ROLE_MAIN = "主 Agent"
private const val ROLE_A = "实现者 A"
private const val ROLE_B = "实现者 B"
private const val ROLE_REVIEWER = "审查者"
private val ALLOWED_ROLES = setOf(ROLE_MAIN, ROLE_A, ROLE_B, ROLE_REVIEWER)
private val LEGACY_TEMPLATE_PRIORITIES = setOf("MVP", "BONUS")
private val LEGACY_TEMPLATE_TITLES = listOf(
    "P0 冻结 Spec 契约与目录所有权",
    "P1 并行切片 A/B",
    "P1 并行切片 A：数据与核心服务",
    "P1 并行切片 B：界面与交互动效",
    "P1 并行切片 A 数据服务：",
    "P1 并行切片 B 界面交互：",
    "P1 并行切片 A（数据）：",
    "P1 并行切片 B（界面）：",
    "P2 全新上下文对抗审查与挑刺",
    "P3 Worktree 合流、收口与 E2E",
)
private val LEGACY_BRIEF_MARKERS = listOf("[模式]", "[独占目录]", "[Worktree]", "[执行要求]")
private val LEGACY_ROLES = setOf(
    "architect", "worker-a", "workera", "worker-b", "workerb", "reviewer", "integrator",
)
private val PERSISTENCE_TERMS = listOf(
    "发布", "新增", "添加", "保存", "记录", "编辑", "删除", "收藏",
    "评论", "打卡", "预约", "上传", "导入", "下单", "支付", "注册", "登录",
    "登记", "审核", "签到", "同步",
)
private val FORM_TERMS = listOf(
    "发布", "新增", "添加", "保存", "编辑", "注册", "登录", "提交", "输入", "填写",
    "表单", "名称", "上传", "评论", "下单", "预约", "登记", "创建", "修改", "录入",
)
private val QUERY_TERMS = listOf("搜索", "查询", "筛选", "列表", "统计", "详情", "查找")
private val PERSISTENCE_CUES = listOf("刷新", "重开", "重启", "保留", "持久")
private val FORM_CUES = listOf("为空", "必填", "不能提交", "不能发布", "表单", "输入", "名称")
private val QUERY_CUES = listOf("无结果", "暂无", "搜不到", "异常", "失败", "匹配", "空状态")
private val QUERY_EMPTY_CUES = listOf("无结果", "暂无", "搜不到", "查不到", "空状态", "没有结果", "未找到", "空结果")
private val EXPORT_OPEN_CUES = listOf("打开", "可读")
private val EXPORT_CONTENT_CUES = listOf("内容", "包含", "完整", "记录", "字段")
private val ACTION_TERMS = listOf(
    "发布", "搜索", "查询", "导出", "导入", "登录", "注册", "列表", "详情", "编辑",
    "删除", "新增", "添加", "上传", "下载", "筛选", "排序", "统计", "收藏", "评论",
    "分享", "支付", "下单", "保存", "同步", "打卡", "预约", "提醒", "设置", "审核", "扫码", "签到",
)
private val ACTION_SHORT = mapOf(
    "搜索" to "搜", "查询" to "查", "删除" to "删", "导出" to "导", "导入" to "导",
)
private val workJson = Json { ignoreUnknownKeys = true; encodeDefaults = true }

internal fun agentWorkInfo(task: ProjectTaskDto): AgentWorkInfo? {
    val brief = task.agentBrief ?: return null
    val firstLine = brief.lineSequence().firstOrNull() ?: return null
    if (!firstLine.startsWith(META_PREFIX)) return null
    val payload = firstLine.removePrefix(META_PREFIX)
    return runCatching { workJson.decodeFromString<AgentWorkInfo>(payload) }
        .getOrNull()
        ?.takeIf { it.key.isNotBlank() }
}

internal fun workBriefText(task: ProjectTaskDto): String {
    val brief = task.agentBrief.orEmpty()
    val info = agentWorkInfo(task) ?: return brief
    val newline = brief.indexOf('\n')
    val body = if (newline >= 0) brief.substring(newline + 1).trim() else ""
    val base = body.ifBlank { info.instruction }
    if (info.source == "ai") return base
    val acceptance = info.acceptance.trim()
    if (acceptance.isBlank() || base.contains(acceptance)) return base
    return if (base.isBlank()) acceptance else "$base\n验收：$acceptance"
}

internal fun workBlockers(task: ProjectTaskDto, tasks: List<ProjectTaskDto>): List<String> {
    val blockers = mutableListOf<String>()
    val info = agentWorkInfo(task)
    if (info != null) {
        val byKey = tasks.mapNotNull { candidate ->
            agentWorkInfo(candidate)?.key?.let { it to candidate }
        }.toMap()
        info.dependencies.forEach { key ->
            val dep = byKey[key]
            if (dep != null && dep.id != task.id && !dep.isDone) blockers += dep.title
        }
    }
    val legacyId = task.dependsOnTaskId
    if (legacyId != null) {
        val dep = tasks.firstOrNull { it.id == legacyId }
        if (dep != null && dep.id != task.id && !dep.isDone) blockers += dep.title
    }
    return blockers.distinct()
}

internal fun planAgentWork(
    project: ProjectDetailDto,
    origin: PlanOrigin?,
    notes: PlanNotes,
    optimization: String? = null,
): AgentWorkPlan {
    if (project.collabMode != "SOLO_AGENTS") {
        val existingAgents = project.tasks.filter { it.assigneeType == "AGENT" }
            .sortedWith(compareBy<ProjectTaskDto>({ it.sortOrder }, { it.id }))
        return AgentWorkPlan(
            tasks = existingAgents,
            reason = "仅 SOLO_AGENTS 模式使用 AI 分工，保留现有任务",
            lanes = 1,
            added = 0,
            changed = 0,
            removed = 0,
            unchanged = true,
            source = "local",
        )
    }

    val context = resolveAgentPackPlanContext(project, origin, notes)
    val features = context.features.map { it.trim() }.filter { it.isNotBlank() }.distinct()
    val existingAgents = project.tasks.filter { it.assigneeType == "AGENT" }
    val sortedExisting = existingAgents.sortedWith(compareBy<ProjectTaskDto>({ it.sortOrder }, { it.id }))

    if (features.isEmpty()) {
        return AgentWorkPlan(
            tasks = sortedExisting,
            reason = "暂无可新增功能，保留现有任务",
            lanes = 1,
            added = 0,
            changed = 0,
            removed = 0,
            unchanged = true,
            source = "local",
        )
    }

    val featureIds = features.indices.map { "F${(it + 1).toString().padStart(2, '0')}" }
    val clauses = acceptanceClauses(context, notes)
    val sourceContent = buildSourceSnapshot(project, context, features, notes, clauses)
    val snapshot = sourceContent.snapshot
    val snapshotText = workJson.encodeToString(snapshot)
    val fingerprint = stableHash(snapshotText)
    val baseline = buildLocalDrafts(features, featureIds, context, notes, project)
    val rawOptimization = optimization?.takeIf { it.isNotBlank() }
    val parsedOptimization = rawOptimization?.let(::parseOptimization)
    val optimizedDrafts = parsedOptimization?.let {
        applyOptimization(it, baseline, features, featureIds)
    }?.let { ensureFinalAcceptance(it, featureIds, sourceContent.desktop) }
    val requestInvalid = rawOptimization != null && optimizedDrafts == null

    val existingInfos = sortedExisting.mapNotNull { task ->
        agentWorkInfo(task)?.let { info -> info to task }
    }
    val legacyTasks = sortedExisting.filter {
        agentWorkInfo(it) == null && isLegacyAgentTemplate(it)
    }
    val manualTasks = sortedExisting.filter {
        agentWorkInfo(it) == null && !isLegacyAgentTemplate(it)
    }
    val hasAiSource = existingInfos.any { it.first.source == "ai" }
    val hasOptimizedKeys = existingInfos.isNotEmpty() &&
        existingInfos.all { it.first.source.isBlank() } &&
        existingInfos.any { isOptimizedKey(it.first.key) }
    val aiPlan = hasAiSource || hasOptimizedKeys
    val anchorInfo = existingInfos.firstOrNull { it.first.fingerprint.isNotBlank() }?.first
        ?: existingInfos.firstOrNull { it.first.sourceSnapshot.isNotBlank() }?.first
        ?: existingInfos.lastOrNull { it.first.source == "ai" }?.first
    val storedFingerprint = anchorInfo?.fingerprint.orEmpty()
    val legacyAiPlan = aiPlan && storedFingerprint.isBlank()

    if (legacyAiPlan && optimizedDrafts == null) {
        val generated = existingInfos.mapIndexed { index, (_, task) -> task.copy(sortOrder = index) }
        val manualSorted = manualTasks.sortedWith(compareBy({ it.sortOrder }, { it.id }))
            .mapIndexed { index, task -> task.copy(sortOrder = generated.size + index) }
        val lanes = existingInfos.map { it.second.assigneeLabel }
            .filter { it == ROLE_A || it == ROLE_B }.distinct().size.coerceAtLeast(1)
        val removed = legacyTasks.size
        return AgentWorkPlan(
            tasks = generated + manualSorted,
            reason = "沿用已确认的AI分工方案",
            lanes = lanes,
            added = 0,
            changed = 0,
            removed = removed,
            unchanged = removed == 0,
            source = "ai",
        )
    }

    val source: String
    val drafts: List<DraftTask>
    val reason: String
    when {
        optimizedDrafts != null -> {
            source = "ai"
            drafts = optimizedDrafts
            reason = buildReason(features, countLanes(optimizedDrafts), optimized = true, fallback = false)
        }

        aiPlan -> {
            source = "ai"
            val restored = existingInfos.map { (info, task) ->
                DraftTask(
                    key = info.key,
                    title = task.title,
                    assignee = task.assigneeLabel,
                    dependencies = info.dependencies,
                    features = info.features,
                    scope = info.scope,
                    acceptance = info.acceptance,
                    instruction = info.instruction,
                    origin = info.source,
                    pending = false,
                )
            }
            if (storedFingerprint == fingerprint) {
                drafts = restored
                reason = "沿用已确认的AI分工方案"
            } else {
                val updated = updateAiDrafts(
                    restored,
                    decodeSnapshot(anchorInfo?.sourceSnapshot.orEmpty()),
                    sourceContent,
                    features,
                    featureIds,
                    baseline,
                )
                drafts = updated.drafts
                reason = when {
                    updated.featureSetChanged -> "沿用已确认的AI分工方案并按最新本地方案增删功能，变更待确认"
                    requestInvalid -> "优化建议不合法，按最新输入更新已确认的AI分工方案"
                    else -> "沿用已确认的AI分工方案并同步输入变更"
                }
            }
        }

        else -> {
            source = "local"
            drafts = baseline
            reason = buildReason(features, countLanes(baseline), optimized = false, fallback = requestInvalid)
        }
    }

    val finalIndex = finalDraftIndex(drafts, featureIds)
    fun briefAt(index: Int, draft: DraftTask): String {
        val isFinal = index == finalIndex
        val briefSource = when {
            draft.origin.isNotBlank() -> draft.origin
            source == "ai" -> "ai"
            isFinal -> "local"
            else -> ""
        }
        return buildBrief(
            draft = draft,
            source = briefSource,
            fingerprint = if (isFinal) fingerprint else "",
            snapshot = if (isFinal) snapshotText else "",
        )
    }

    val featureNamesById = featureIds.zip(features).toMap()
    val baselineByKey = baseline.associateBy { it.key }
    val usedExisting = BooleanArray(existingInfos.size)
    val exactKeyIndex = mutableMapOf<String, MutableList<Int>>()
    val identityIndex = mutableMapOf<String, MutableList<Int>>()
    existingInfos.forEachIndexed { index, (info, _) ->
        exactKeyIndex.getOrPut(info.key) { mutableListOf() }.add(index)
        // Existing feature IDs refer to their old snapshot, never reinterpret them with the new list.
        identityIndex.getOrPut(info.key) { mutableListOf() }.add(index)
        if (info.key == KEY_INTEGRATION) {
            identityIndex.getOrPut(KEY_INTEGRATION) { mutableListOf() }.add(index)
        }
        if (info.key == KEY_CONVENTION) {
            identityIndex.getOrPut(KEY_CONVENTION) { mutableListOf() }.add(index)
        }
    }
    fun findExisting(draft: DraftTask): Int? {
        exactKeyIndex[draft.key].orEmpty().firstOrNull { !usedExisting[it] }?.let { return it }
        val identities = draftIdentities(
            draft.key, draft.features, draft.dependencies, draft.assignee, featureNamesById, featureIds,
        )
        for (identity in identities) {
            identityIndex[identity].orEmpty().firstOrNull { !usedExisting[it] }?.let { return it }
        }
        return null
    }

    val usedIds = project.tasks.map { it.id }.toMutableSet()
    var nextNegative = -1
    fun newId(): Int {
        while (nextNegative in usedIds) nextNegative--
        val id = nextNegative
        usedIds += id
        nextNegative--
        return id
    }

    var added = 0
    var changed = 0
    val generatedTasks = drafts.mapIndexed { index, draft ->
        val brief = briefAt(index, draft)
        val existingIndex = findExisting(draft)
        if (existingIndex == null) {
            added++
            ProjectTaskDto(
                id = newId(),
                title = draft.title,
                priority = "MVP",
                isDone = false,
                assigneeType = "AGENT",
                assigneeUserId = null,
                assigneeLabel = draft.assignee,
                agentBrief = brief,
                dependsOnTaskId = null,
                sortOrder = index,
            )
        } else {
            usedExisting[existingIndex] = true
            val (info, existing) = existingInfos[existingIndex]
            val existingIsAi = aiPlan || info.source == "ai"
            val baselineDraft = baselineByKey[info.key]
            val targetTitle: String
            val targetAssignee: String
            if (existingIsAi) {
                targetTitle = existing.title.ifBlank { draft.title }
                targetAssignee = existing.assigneeLabel.ifBlank { draft.assignee }
            } else if (source == "ai") {
                val titleEdited = existing.title.isNotBlank() &&
                    (baselineDraft == null || existing.title.trim() != baselineDraft.title.trim())
                val assigneeEdited = existing.assigneeLabel.isNotBlank() &&
                    (baselineDraft == null || existing.assigneeLabel.trim() != baselineDraft.assignee.trim())
                targetTitle = if (titleEdited) existing.title else draft.title
                targetAssignee = if (assigneeEdited) existing.assigneeLabel else draft.assignee
            } else {
                targetTitle = existing.title.ifBlank { draft.title }
                targetAssignee = existing.assigneeLabel.ifBlank { draft.assignee }
            }
            val acceptanceChanged = info.acceptance.trim() != draft.acceptance.trim()
            val target = existing.copy(
                title = targetTitle,
                priority = existing.priority.ifBlank { "MVP" },
                isDone = if (acceptanceChanged || draft.pending) false else existing.isDone,
                assigneeType = "AGENT",
                assigneeUserId = null,
                assigneeLabel = targetAssignee,
                agentBrief = brief,
                dependsOnTaskId = null,
                sortOrder = index,
            )
            if (target.copy(sortOrder = existing.sortOrder) != existing) changed++
            target
        }
    }
    val removed = legacyTasks.size + existingInfos.indices.count { !usedExisting[it] }
    val generatedCount = generatedTasks.size
    val manualSorted = manualTasks.sortedWith(compareBy({ it.sortOrder }, { it.id }))
        .mapIndexed { index, task -> task.copy(sortOrder = generatedCount + index) }
    val allTasks = generatedTasks + manualSorted
    val unchanged = added == 0 && changed == 0 && removed == 0
    val planSource = if (drafts.any { it.origin == "local" }) "local" else source
    return AgentWorkPlan(allTasks, reason, countLanes(drafts), added, changed, removed, unchanged, planSource)
}

internal fun agentOptimizationPrompt(
    project: ProjectDetailDto,
    origin: PlanOrigin?,
    notes: PlanNotes,
): String {
    val context = resolveAgentPackPlanContext(project, origin, notes)
    val features = context.features.map { it.trim() }.filter { it.isNotBlank() }.distinct()
    val featureLine = if (features.isEmpty()) {
        "无"
    } else {
        features.mapIndexed { idx, feature ->
            "F${(idx + 1).toString().padStart(2, '0')} $feature"
        }.joinToString("；")
    }
    val clauses = acceptanceClauses(context, notes)
    val flow = notes.flow.trim().lines().filter { it.isNotBlank() }.joinToString(" ").take(160)
    val tech = notes.tech.trim().lines().filter { it.isNotBlank() }.joinToString(" ").take(120)
    val existing = project.tasks.filter { it.assigneeType == "AGENT" }.take(12)
    val existingLine = existing.joinToString("；") { task ->
        val key = agentWorkInfo(task)?.key ?: "手动"
        "$key:${task.title}(${task.assigneeLabel}${if (task.isDone) ",已完成" else ""})"
    }.take(280)

    return buildString {
        appendLine("只输出一个 JSON 对象，不要解释或 Markdown。为「${context.projectName}」优化 SOLO_AGENTS 分工。")
        appendLine("平台：${context.platformName}；周期：${context.durationName}")
        desktopAcceptanceText(project.platform, notes.tech)?.let { appendLine("桌面要求：$it") }
        appendLine("已确认功能：$featureLine")
        if (flow.isNotBlank()) appendLine("核心流程：$flow")
        if (tech.isNotBlank()) appendLine("技术约束：$tech")
        designAcceptanceText(project, notes, context)?.let { appendLine("设计/Skill：${it.take(200)}") }
        if (clauses.isNotEmpty()) appendLine("验收重点：${clauses.joinToString("；").take(200)}")
        if (existingLine.isNotBlank()) appendLine("现有任务：$existingLine")
        appendLine("约束：角色仅限 主 Agent、实现者 A、实现者 B、审查者；最多 2 位实现者；合流验收必需；依赖只引用任务 key 且无环；所有功能必须覆盖；不同实现者不得冲突修改同一功能；不复制环境文件或源码。")
        appendLine("""格式：{"tasks":[{"key":"稳定key","title":"交付内容","assignee":"主 Agent|实现者 A|实现者 B|审查者","dependencies":["前置key"],"features":["F01"],"scope":"改动范围","acceptance":"通过条件","instruction":"短指令"}]}""")
    }.trim()
}

private data class DraftTask(
    val key: String,
    val title: String,
    val assignee: String,
    val dependencies: List<String>,
    val features: List<String>,
    val scope: String,
    val acceptance: String,
    val instruction: String,
    val origin: String = "",
    val pending: Boolean = false,
)

private data class OptTask(
    val key: String?,
    val title: String?,
    val assignee: String?,
    val dependencies: List<String>?,
    val features: List<String>?,
    val scope: String?,
    val acceptance: String?,
    val instruction: String?,
)

private fun buildLocalDrafts(
    features: List<String>,
    featureIds: List<String>,
    context: AgentPackPlanContext,
    notes: PlanNotes,
    project: ProjectDetailDto,
): List<DraftTask> {
    val clauses = acceptanceClauses(context, notes)
    val parallelCats = features.map(::parallelCategory)
    val useParallel = features.size >= 2 && parallelCats.any { it != null } && parallelCats.any { it == null }
    val tiny = features.size == 1
    val drafts = mutableListOf<DraftTask>()

    if (!tiny) {
        drafts += DraftTask(
            key = KEY_CONVENTION,
            title = "确定数据字段与存储约定",
            assignee = ROLE_MAIN,
            dependencies = emptyList(),
            features = emptyList(),
            scope = "约定${features.joinToString("、")}共用的数据字段、存储格式与读取方式；公共入口与依赖配置统一由主 Agent 修改",
            acceptance = "字段、存储格式与异常约定一致，后续任务无需重复定义结构",
            instruction = "先确定数据字段、存储格式与读取方式，统一公共入口与依赖约定。",
        )
    }

    var prevA: String? = null
    var prevB: String? = null
    val featureKeys = mutableListOf<String>()
    val featureNameByKey = mutableMapOf<String, String>()
    val priorFeaturesByKey = mutableMapOf<String, Set<String>>()
    features.forEachIndexed { index, feature ->
        val key = featureKey(feature)
        val laneB = useParallel && parallelCats[index] != null
        val assignee = if (laneB) ROLE_B else ROLE_A
        val dependencies = if (tiny) {
            emptyList()
        } else {
            val prev = if (laneB) prevB else prevA
            listOf(prev ?: KEY_CONVENTION)
        }
        val prerequisiteFeatures = dependencies.flatMap { dep ->
            priorFeaturesByKey[dep].orEmpty() + listOfNotNull(featureNameByKey[dep])
        }.toSet()
        drafts += DraftTask(
            key = key,
            title = feature,
            assignee = assignee,
            dependencies = dependencies,
            features = listOf(featureIds[index]),
            scope = if (laneB) {
                "仅修改「$feature」独立模块，使用约定数据与固定测试数据，不改首页等公共入口"
            } else {
                "仅修改「$feature」相关页面与业务模块；共用数据格式沿用约定，公共入口由主 Agent 统一修改"
            },
            acceptance = buildFeatureAcceptance(feature, clauses, features, prerequisiteFeatures),
            instruction = if (laneB) {
                "实现独立模块「$feature」，用固定测试数据自测后交回改动文件、检查结果与阻塞。"
            } else {
                "按约定实现「$feature」，自测后交回改动文件、已执行检查与剩余阻塞。"
            },
        )
        featureNameByKey[key] = feature
        priorFeaturesByKey[key] = prerequisiteFeatures
        featureKeys += key
        if (laneB) prevB = key else prevA = key
    }

    val clauseText = clauses.joinToString("\n")
    val hasPersistence = features.any(::featureNeedsPersistence) ||
        PERSISTENCE_CUES.any { clauseText.contains(it) }
    val hasForm = features.any(::featureNeedsForm) || FORM_CUES.any { clauseText.contains(it) }
    val hasQuery = features.any(::featureNeedsQuery) || QUERY_CUES.any { clauseText.contains(it) }
    val allAcceptance = buildList {
        add("串起完整流程并对照设计稿")
        if (clauses.isNotEmpty()) addAll(clauses) else add("${features.sorted().joinToString("、")}主流程可复现")
        add("目标平台：${context.platformName}")
        techPhrase(notes.tech)?.let { add(it) }
        desktopAcceptanceText(project.platform, notes.tech)?.let { add(it) }
        flowPhrase(notes.flow)?.let { add(it) }
        designAcceptanceText(project, notes, context, concise = true)?.let { add(it) }
        if (hasForm) add("名称为空等必填值为空时不能提交或有明确提示")
        if (hasQuery) add("无结果与异常状态显示清晰")
        if (hasPersistence) add(restartCheckForPlatform(context.platformName))
        add("关键流程与界面截图留档")
    }.distinct().joinToString("；")
    val integrationInstruction = buildString {
        append("待所有前置通过后串起完整流程，对照设计稿验收")
        if (hasForm || hasQuery) append("，记录空值与异常实测结果")
        if (hasPersistence) append("，记录刷新或重启后的持久化实测结果")
        append("，并留存关键流程截图。")
    }
    drafts += DraftTask(
        key = KEY_INTEGRATION,
        title = "串起完整流程并对照设计稿",
        assignee = ROLE_MAIN,
        dependencies = featureKeys,
        features = featureIds,
        scope = "整合入口与完整流程联调，仅修验收阻塞问题；公共入口与依赖配置统一由主 Agent 修改",
        acceptance = allAcceptance,
        instruction = integrationInstruction,
    )
    return drafts
}

private fun buildFeatureAcceptance(
    feature: String,
    clauses: List<String>,
    allFeatures: List<String> = listOf(feature),
    prerequisiteFeatures: Collection<String> = emptyList(),
): String {
    val matched = clauses.filter { matchesFeature(it, feature, allFeatures, prerequisiteFeatures) }
    val persistenceCovered = matched.any { clause -> PERSISTENCE_CUES.any { clause.contains(it) } }
    val needsQuery = featureNeedsQuery(feature)
    val needsExport = featureNeedsExport(feature)
    val matchedText = matched.joinToString("；")
    return buildList {
        add("「$feature」主流程可完成")
        if (matched.isNotEmpty()) {
            addAll(matched)
        } else if (!needsQuery && !needsExport) {
            add(if (featureNeedsForm(feature)) "空值与异常输入有明确提示" else "界面状态与交互反馈正确")
        }
        if (needsQuery) {
            if (!matchedText.contains("匹配")) add("关键词匹配结果正确")
            if (!QUERY_EMPTY_CUES.any { matchedText.contains(it) }) add("无结果时显示空状态")
        }
        if (needsExport) {
            val openCovered = EXPORT_OPEN_CUES.any { matchedText.contains(it) }
            val contentCovered = EXPORT_CONTENT_CUES.any { matchedText.contains(it) }
            if (!openCovered || !contentCovered) add("导出文件可打开且内容完整")
        }
        if (featureNeedsPersistence(feature) && !persistenceCovered) {
            add("结果刷新页面或重开后仍可见")
        }
    }.distinct().joinToString("；")
}

private fun featureNeedsPersistence(feature: String): Boolean = PERSISTENCE_TERMS.any { feature.contains(it) }

private fun featureNeedsForm(feature: String): Boolean = FORM_TERMS.any { feature.contains(it) }

private fun featureNeedsQuery(feature: String): Boolean = QUERY_TERMS.any { feature.contains(it) }

private fun featureNeedsExport(feature: String): Boolean {
    val lower = feature.lowercase()
    return lower.contains("导出") || lower.contains("export")
}

private fun restartCheckForPlatform(platformName: String): String = when {
    platformName.contains("Web", ignoreCase = true) -> "关闭并重开浏览器后记录仍保留"
    platformName.contains("Android", ignoreCase = true) ||
        platformName.contains("iOS", ignoreCase = true) ||
        platformName.contains("HarmonyOS", ignoreCase = true) -> "重启应用后记录仍保留"

    else -> "重启后记录仍保留"
}

private fun normalizeInline(raw: String): String =
    raw.trim().lines().map { it.trim() }.filter { it.isNotBlank() }.joinToString(" ").replace(Regex("\\s+"), " ")

private fun techPhrase(raw: String): String? {
    val text = normalizeInline(raw)
    return text.takeIf { it.isNotBlank() }?.let { "满足技术约束：${it.take(120)}" }
}

private fun flowPhrase(raw: String): String? {
    val text = normalizeInline(raw)
    return text.takeIf { it.isNotBlank() }?.let { "核心流程按「${it.take(160)}」完整走通" }
}

private fun desktopAcceptanceText(platform: String, tech: String): String? {
    if (!platform.trim().equals(DESKTOP_PLATFORM, ignoreCase = true)) return null
    val spec = desktopSpec(tech)
    val os = spec.os.trim().ifBlank { "跨平台" }
    val stack = spec.stack.trim().ifBlank { "桌面技术栈" }
    val artifact = spec.artifact.trim().ifBlank { "可执行程序或安装包" }
    return "${DESKTOP_PREFIX}系统 $os，技术栈 $stack，交付物 $artifact"
}

private fun designAcceptanceText(
    project: ProjectDetailDto,
    notes: PlanNotes,
    context: AgentPackPlanContext,
    concise: Boolean = false,
): String? {
    val parts = mutableListOf<String>()
    project.pageSkill?.let { skill ->
        val name = skill.name.trim()
        if (name.isNotBlank()) {
            val details = if (concise) {
                skill.summary.trim().take(60)
            } else {
                listOf(
                    skill.summary.trim(),
                    skill.rules.joinToString("；"),
                    skill.antiPatterns.joinToString("；"),
                ).filter { it.isNotBlank() }.joinToString("；").take(160)
            }
            parts += if (details.isNotBlank()) "遵循设计 Skill「$name」规范：$details" else "遵循设计 Skill「$name」规范"
        }
    }
    val styleId = notes.visualStyleId.trim().ifBlank { context.visualStyleId }
    if (styleId.isNotBlank()) parts += "遵循视觉预设「$styleId」"
    project.layoutTemplate?.let { layout ->
        val name = layout.name.trim()
        if (name.isNotBlank()) {
            val code = layout.structureCode.trim()
            parts += if (code.isNotBlank()) "沿用布局骨架「$name」（$code）" else "沿用布局骨架「$name」"
        }
    }
    val paletteName = project.paletteName?.trim().orEmpty()
    if (paletteName.isNotBlank()) parts += "沿用配色方案「$paletteName」"
    val colors = project.palette.map { it.trim() }.filter { it.isNotBlank() }
    if (colors.isNotEmpty()) parts += "配色：${colors.joinToString("/")}"
    return parts.joinToString("；").takeIf { it.isNotBlank() }
}

private fun buildSourceSnapshot(
    project: ProjectDetailDto,
    context: AgentPackPlanContext,
    features: List<String>,
    notes: PlanNotes,
    clauses: List<String>,
): SourceContent {
    val skill = project.pageSkill
    val skillSig = listOf(
        skill?.slug.orEmpty(),
        skill?.name.orEmpty(),
        skill?.summary.orEmpty(),
        skill?.rules?.joinToString("|").orEmpty(),
        skill?.antiPatterns?.joinToString("|").orEmpty(),
    ).joinToString("::")
    val layoutSig = project.layoutTemplate?.let {
        listOf(it.id.toString(), it.name, it.structureCode, it.summary)
    }?.joinToString("::").orEmpty()
    val designSig = listOf(
        notes.visualStyleId.trim(),
        context.visualStyleId,
        layoutSig,
        project.paletteName.orEmpty(),
        project.palette.joinToString("/"),
        project.moodboard.joinToString("/") { "${it.title}:${it.note}" },
        notes.dynamicDraftKey.trim(),
        stableHash(notes.dynamicDraftJson),
    ).joinToString("|")
    val design = designAcceptanceText(project, notes, context, concise = true).orEmpty()
    val desktop = desktopAcceptanceText(project.platform, notes.tech).orEmpty()
    val snapshot = SourceSnapshot(
        features = features,
        clauseHashes = clauses.map(::stableHash),
        techHash = stableHash(normalizeInline(notes.tech)),
        flowHash = stableHash(normalizeInline(notes.flow)),
        skillHash = stableHash("$skillSig|$designSig"),
        designHash = stableHash(design),
        desktopHash = stableHash(desktop),
        platform = context.platformName,
    )
    return SourceContent(
        snapshot = snapshot,
        clauses = clauses,
        tech = notes.tech,
        flow = notes.flow,
        design = design,
        desktop = desktop,
    )
}

private fun decodeSnapshot(raw: String): SourceSnapshot? =
    raw.takeIf { it.isNotBlank() }?.let { parsed ->
        runCatching { workJson.decodeFromString<SourceSnapshot>(parsed) }.getOrNull()
    }

private fun countLanes(drafts: List<DraftTask>): Int =
    drafts.map { it.assignee }.filter { it == ROLE_A || it == ROLE_B }.distinct().size.coerceAtLeast(1)

private fun finalDraftIndex(drafts: List<DraftTask>, featureIds: List<String>): Int {
    val index = drafts.indexOfLast { draft ->
        featureIds.isNotEmpty() && draft.features.containsAll(featureIds) &&
            (draft.key == KEY_INTEGRATION || draft.assignee == ROLE_MAIN || draft.assignee == ROLE_REVIEWER)
    }
    return if (index >= 0) index else drafts.lastIndex
}

private fun draftIdentities(
    key: String,
    features: List<String>,
    dependencies: List<String>,
    assignee: String,
    featureNamesById: Map<String, String>,
    featureIds: List<String>,
): Set<String> {
    val identities = linkedSetOf(key)
    val isIntegration = featureIds.isNotEmpty() && features.containsAll(featureIds) &&
        (key == KEY_INTEGRATION || (dependencies.isNotEmpty() && (assignee == ROLE_MAIN || assignee == ROLE_REVIEWER)))
    if (isIntegration) identities += KEY_INTEGRATION
    val names = features.mapNotNull(featureNamesById::get)
    if (!isIntegration && names.size == 1) identities += featureKey(names[0])
    if (features.isEmpty() && dependencies.isEmpty()) identities += KEY_CONVENTION
    return identities
}

private fun isOptimizedKey(key: String): Boolean =
    key != KEY_CONVENTION && key != KEY_INTEGRATION && !key.startsWith("feature-")

private fun appendPhrase(base: String, phrase: String): String {
    val trimmed = phrase.trim()
    if (trimmed.isEmpty() || base.contains(trimmed)) return base
    return if (base.isBlank()) trimmed else "${base.trim()}；$trimmed"
}

private fun removeAcceptanceSegments(text: String, remove: (String) -> Boolean): String =
    text.split('；').map { it.trim() }.filter { it.isNotBlank() && !remove(it) }.joinToString("；")

private fun ensureFinalAcceptance(
    drafts: List<DraftTask>,
    featureIds: List<String>,
    desktop: String,
): List<DraftTask> {
    if (desktop.isBlank()) return drafts
    val finalIndex = finalDraftIndex(drafts, featureIds)
    return drafts.mapIndexed { index, draft ->
        if (index == finalIndex && !draft.acceptance.contains(desktop)) {
            draft.copy(acceptance = appendPhrase(draft.acceptance, desktop))
        } else {
            draft
        }
    }
}

private fun updateAiDrafts(
    drafts: List<DraftTask>,
    oldSnapshot: SourceSnapshot?,
    content: SourceContent,
    features: List<String>,
    featureIds: List<String>,
    baseline: List<DraftTask>,
): DraftUpdate {
    if (oldSnapshot == null) return DraftUpdate(drafts)
    val newSnapshot = content.snapshot
    val oldFeatureKeys = oldSnapshot.features.map(::featureKey).toSet()
    val newFeatureKeys = features.map(::featureKey).toSet()
    val featureSetChanged = oldSnapshot.features.isNotEmpty() && oldFeatureKeys != newFeatureKeys
    if (featureSetChanged) {
        return DraftUpdate(
            drafts = reconcileFeatureChange(drafts, oldSnapshot, content, features, featureIds, baseline),
            featureSetChanged = true,
        )
    }
    val featureNameById = featureIds.zip(features).toMap()
    val removedClauseHashes = oldSnapshot.clauseHashes.filter { it !in newSnapshot.clauseHashes }.toSet()
    val addedClauseHashes = newSnapshot.clauseHashes.filter { it !in oldSnapshot.clauseHashes }.toSet()
    val remapped = drafts.map { draft ->
        draft.copy(features = remapFeatures(draft.features, oldSnapshot.features, features, featureIds))
    }
    val finalIndex = finalDraftIndex(remapped, featureIds)
    val remappedByKey = remapped.associateBy { it.key }
    fun prerequisiteNames(draft: DraftTask): Set<String> {
        val result = mutableSetOf<String>()
        val visited = mutableSetOf<String>()
        fun walk(key: String) {
            if (!visited.add(key)) return
            val dep = remappedByKey[key] ?: return
            dep.features.mapNotNull(featureNameById::get).forEach { result += it }
            dep.dependencies.forEach(::walk)
        }
        draft.dependencies.forEach(::walk)
        return result
    }
    val result = remapped.mapIndexed { index, draft ->
        val featureNames = draft.features.mapNotNull(featureNameById::get)
        updateDraftAcceptance(
            draft = draft,
            isFinal = index == finalIndex,
            featureNames = featureNames,
            oldSnapshot = oldSnapshot,
            content = content,
            removedClauseHashes = removedClauseHashes,
            addedClauseHashes = addedClauseHashes,
            applyExtras = true,
            allFeatures = features,
            prerequisiteFeatures = prerequisiteNames(draft),
        )
    }
    return DraftUpdate(result)
}

private fun updateDraftAcceptance(
    draft: DraftTask,
    isFinal: Boolean,
    featureNames: List<String>,
    oldSnapshot: SourceSnapshot,
    content: SourceContent,
    removedClauseHashes: Set<String>,
    addedClauseHashes: Set<String>,
    applyExtras: Boolean,
    allFeatures: List<String> = content.snapshot.features,
    prerequisiteFeatures: Set<String> = emptySet(),
): DraftTask {
    var acceptance = draft.acceptance
    val clauseChanged = removedClauseHashes.isNotEmpty() || addedClauseHashes.isNotEmpty()
    if (clauseChanged) {
        if (removedClauseHashes.isNotEmpty()) {
            acceptance = removeAcceptanceSegments(acceptance) { stableHash(it) in removedClauseHashes }
        }
        if (isFinal) {
            content.clauses.forEach { clause ->
                if (!acceptance.contains(clause)) acceptance = appendPhrase(acceptance, clause)
            }
        } else {
            content.clauses.forEachIndexed { index, clause ->
                val hash = content.snapshot.clauseHashes.getOrNull(index).orEmpty()
                if (hash in addedClauseHashes) {
                    val matched = featureNames.any {
                        matchesFeature(clause, it, allFeatures, prerequisiteFeatures)
                    } || matchesFeature(clause, draft.title, allFeatures, prerequisiteFeatures)
                    if (matched && !acceptance.contains(clause)) acceptance = appendPhrase(acceptance, clause)
                }
            }
        }
    }
    if (isFinal && applyExtras) {
        val newSnapshot = content.snapshot
        if (oldSnapshot.platform != newSnapshot.platform) {
            acceptance = removeAcceptanceSegments(acceptance) { it.startsWith("目标平台：") }
            if (newSnapshot.platform.isNotBlank()) {
                acceptance = appendPhrase(acceptance, "目标平台：${newSnapshot.platform}")
            }
        }
        if (oldSnapshot.techHash != newSnapshot.techHash) {
            acceptance = removeAcceptanceSegments(acceptance) { it.startsWith("满足技术约束：") }
            techPhrase(content.tech)?.let { acceptance = appendPhrase(acceptance, it) }
        }
        if (oldSnapshot.flowHash != newSnapshot.flowHash) {
            acceptance = removeAcceptanceSegments(acceptance) { it.startsWith("核心流程按「") }
            flowPhrase(content.flow)?.let { acceptance = appendPhrase(acceptance, it) }
        }
        if (oldSnapshot.designHash != newSnapshot.designHash ||
            oldSnapshot.skillHash != newSnapshot.skillHash
        ) {
            acceptance = removeAcceptanceSegments(acceptance) { segment ->
                DESIGN_MARKERS.any { segment.startsWith(it) }
            }
            if (content.design.isNotBlank()) acceptance = appendPhrase(acceptance, content.design)
        }
        if (oldSnapshot.desktopHash != newSnapshot.desktopHash) {
            acceptance = removeAcceptanceSegments(acceptance) { it.startsWith(DESKTOP_PREFIX) }
            if (content.desktop.isNotBlank()) acceptance = appendPhrase(acceptance, content.desktop)
        }
    }
    return if (acceptance == draft.acceptance) draft else draft.copy(acceptance = acceptance)
}

private fun reconcileFeatureChange(
    drafts: List<DraftTask>,
    oldSnapshot: SourceSnapshot,
    content: SourceContent,
    features: List<String>,
    featureIds: List<String>,
    baseline: List<DraftTask>,
): List<DraftTask> {
    val oldFeatures = oldSnapshot.features
    val oldFeatureIds = oldFeatures.indices.map { "F${(it + 1).toString().padStart(2, '0')}" }
    val oldIdToName = oldFeatureIds.zip(oldFeatures).toMap()
    val oldIdSet = oldFeatureIds.toSet()
    val newIdByKey = features.mapIndexed { index, name -> featureKey(name) to featureIds[index] }.toMap()
    val featureNameById = featureIds.zip(features).toMap()
    val baselineConvention = baseline.firstOrNull { it.key == KEY_CONVENTION }
    val baselineIntegration = baseline.firstOrNull { it.key == KEY_INTEGRATION } ?: baseline.lastOrNull()
    val newSnapshot = content.snapshot
    val removedClauseHashes = oldSnapshot.clauseHashes.filter { it !in newSnapshot.clauseHashes }.toSet()
    val addedClauseHashes = newSnapshot.clauseHashes.filter { it !in oldSnapshot.clauseHashes }.toSet()
    val oldDraftKeys = drafts.map { it.key }.toSet()

    fun baselineFeatureDraft(id: String): DraftTask? =
        baseline.firstOrNull {
            it.key != KEY_INTEGRATION && it.key != KEY_CONVENTION && it.features.contains(id)
        } ?: baseline.firstOrNull { it.key != KEY_INTEGRATION && it.features.contains(id) }

    val conventionOutputs = mutableListOf<DraftTask>()
    val integrationInputs = mutableListOf<DraftTask>()
    val featureOutputsByKey = linkedMapOf<String, MutableList<DraftTask>>()
    val coveredFeatureKeys = mutableSetOf<String>()

    for (draft in drafts) {
        if (draft.features.isEmpty()) {
            if (baselineConvention != null) conventionOutputs += draft
            continue
        }
        val isIntegration = oldIdSet.isNotEmpty() && draft.features.containsAll(oldIdSet) &&
            (draft.key == KEY_INTEGRATION ||
                (draft.dependencies.isNotEmpty() &&
                    (draft.assignee == ROLE_MAIN || draft.assignee == ROLE_REVIEWER)))
        if (isIntegration) {
            integrationInputs += draft
            continue
        }
        val oldNames = draft.features.mapNotNull { oldIdToName[it] }
        val keptNames = oldNames.filter { featureKey(it) in newIdByKey }
        if (keptNames.isEmpty()) continue
        val mappedIds = keptNames.mapNotNull { newIdByKey[featureKey(it)] }.distinct()
        if (mappedIds.isEmpty()) continue
        val partialChange = keptNames.size != oldNames.size
        val mappedDraft = draft.copy(
            features = mappedIds,
            origin = if (partialChange) "local" else draft.origin,
            pending = draft.pending || partialChange,
        )
        val firstKey = featureKey(keptNames.first())
        featureOutputsByKey.getOrPut(firstKey) { mutableListOf() }.add(mappedDraft)
        keptNames.forEach { coveredFeatureKeys += featureKey(it) }
    }

    val featureOutputs = linkedMapOf<String, MutableList<DraftTask>>()
    features.forEachIndexed { index, name ->
        val fk = featureKey(name)
        val list = featureOutputsByKey[fk].orEmpty().toMutableList()
        if (fk !in coveredFeatureKeys) {
            baselineFeatureDraft(featureIds[index])?.let { base ->
                list += base.copy(origin = "local", pending = true)
            }
        }
        if (list.isNotEmpty()) featureOutputs[fk] = list
    }

    if (baselineConvention != null && conventionOutputs.isEmpty()) {
        conventionOutputs += baselineConvention.copy(origin = "local", pending = true)
    }

    val oldIntegration = integrationInputs.firstOrNull()
    val mergeBase: DraftTask? = when {
        oldIntegration != null -> oldIntegration.copy(features = featureIds, origin = "local", pending = true)
        baselineIntegration != null -> baselineIntegration.copy(origin = "local", pending = true)
        else -> null
    }

    val nonIntegrationKeys = (conventionOutputs + featureOutputs.values.flatten()).map { it.key }
    val outputKeys = (nonIntegrationKeys + listOfNotNull(mergeBase?.key)).toSet()
    val baselineToOutput = mutableMapOf<String, String>()
    baselineConvention?.let { baselineToOutput[KEY_CONVENTION] = conventionOutputs.firstOrNull()?.key ?: KEY_CONVENTION }
    features.forEach { name ->
        featureOutputs[featureKey(name)]?.firstOrNull()?.key?.let { baselineToOutput[featureKey(name)] = it }
    }
    mergeBase?.let { baselineToOutput[KEY_INTEGRATION] = it.key }

    fun mapBaselineDeps(deps: List<String>, selfKey: String): List<String> =
        deps.mapNotNull { token ->
            val mapped = baselineToOutput[token] ?: token.takeIf { it in outputKeys }
            mapped?.takeIf { it != selfKey }
        }.distinct()

    fun baselineDepsFor(draft: DraftTask): List<String> {
        val base = baseline.firstOrNull { it.key == draft.key }
            ?: baseline.firstOrNull {
                it.key != KEY_INTEGRATION && it.key != KEY_CONVENTION &&
                    draft.features.any { id -> it.features.contains(id) }
            }
        return base?.dependencies.orEmpty()
    }

    fun finalizeNonIntegration(draft: DraftTask): DraftTask {
        val isNewBaseline = draft.key !in oldDraftKeys
        val rawDeps = if (isNewBaseline) {
            baselineDepsFor(draft)
        } else {
            draft.dependencies.filter { it in outputKeys && it != draft.key }
        }
        var deps = if (isNewBaseline) {
            mapBaselineDeps(rawDeps, draft.key)
        } else {
            rawDeps.distinct()
        }
        if (deps.isEmpty()) {
            deps = mapBaselineDeps(baselineDepsFor(draft), draft.key)
        }
        val withDeps = draft.copy(dependencies = deps)
        val featureNames = withDeps.features.mapNotNull(featureNameById::get)
        val updated = updateDraftAcceptance(
            draft = withDeps,
            isFinal = false,
            featureNames = featureNames,
            oldSnapshot = oldSnapshot,
            content = content,
            removedClauseHashes = removedClauseHashes,
            addedClauseHashes = addedClauseHashes,
            applyExtras = false,
        )
        val acceptanceChanged = updated.acceptance != draft.acceptance
        return if (acceptanceChanged) updated.copy(origin = "local", pending = true) else updated
    }

    val orderedDrafts = mutableListOf<DraftTask>()
    conventionOutputs.forEach { orderedDrafts += finalizeNonIntegration(it) }
    features.forEach { name ->
        featureOutputs[featureKey(name)].orEmpty().forEach { orderedDrafts += finalizeNonIntegration(it) }
    }
    mergeBase?.let { base ->
        val featureTaskKeys = features.flatMap { name ->
            featureOutputs[featureKey(name)].orEmpty().map { it.key }
        }
        val deps = if (oldIntegration != null) {
            val preserved = base.dependencies.filter { it in outputKeys && it != base.key }
            (featureTaskKeys + preserved).distinct()
        } else {
            val baselineDeps = mapBaselineDeps(baselineIntegration?.dependencies.orEmpty(), base.key)
            (featureTaskKeys + baselineDeps).distinct()
        }
        val withDeps = base.copy(dependencies = deps)
        val updated = updateDraftAcceptance(
            draft = withDeps,
            isFinal = true,
            featureNames = features,
            oldSnapshot = oldSnapshot,
            content = content,
            removedClauseHashes = removedClauseHashes,
            addedClauseHashes = addedClauseHashes,
            applyExtras = true,
        )
        orderedDrafts += updated.copy(origin = "local", pending = true)
    }
    return orderedDrafts
}

private fun remapFeatures(
    current: List<String>,
    oldFeatures: List<String>,
    features: List<String>,
    featureIds: List<String>,
): List<String> {
    if (oldFeatures == features) return current
    val oldIdByName = oldFeatures.mapIndexed { index, feature ->
        "F${(index + 1).toString().padStart(2, '0')}" to feature
    }.toMap()
    val newIdByStable = features.mapIndexed { index, feature -> featureKey(feature) to featureIds[index] }.toMap()
    val validIds = featureIds.toSet()
    val mapped = current.mapNotNull { oldId ->
        val oldName = oldIdByName[oldId]
        if (oldName == null) {
            oldId.takeIf { it in validIds }
        } else {
            newIdByStable[featureKey(oldName)] ?: oldId.takeIf { it in validIds }
        }
    }.distinct()
    if (mapped.isEmpty()) return current.filter { it in validIds }
    val ordered = featureIds.filter { it in mapped }
    return ordered.ifEmpty { mapped }
}

private fun buildBrief(
    draft: DraftTask,
    source: String,
    fingerprint: String = "",
    snapshot: String = "",
): String {
    val info = AgentWorkInfo(
        key = draft.key,
        dependencies = draft.dependencies,
        features = draft.features,
        scope = draft.scope,
        acceptance = draft.acceptance,
        instruction = draft.instruction,
        source = source,
        fingerprint = fingerprint,
        sourceSnapshot = snapshot,
    )
    return "$META_PREFIX${workJson.encodeToString(info)}\n${draft.instruction}"
}

private fun buildReason(
    features: List<String>,
    lanes: Int,
    optimized: Boolean,
    fallback: Boolean,
): String {
    if (optimized) return "采用优化建议，${features.joinToString("、")} 分给 $lanes 位实现者并合流验收"
    val base = when {
        lanes > 1 -> "按独立模块拆分并行开发，${features.joinToString("、")} 分头实现后由主 Agent 合流验收"
        features.size == 1 -> "单功能项目顺序完成，不额外拆分数据层或多人"
        else -> "建议顺序开发，${features.joinToString("、")}由同一实现者串行完成，主 Agent 负责约定与验收"
    }
    return if (fallback) "$base（优化建议不合法，沿用本地方案）" else base
}

private fun parallelCategory(feature: String): String? {
    val lower = feature.lowercase()
    return when {
        lower.contains("导出") || lower.contains("export") -> "export"
        lower.contains("后端") || lower.contains("服务端") ||
            lower.contains("接口") || lower.contains("api") -> "backend"

        else -> null
    }
}

private fun acceptanceClauses(context: AgentPackPlanContext, notes: PlanNotes): List<String> {
    val noteClauses = splitClauses(notes.acceptance)
    val raw = if (noteClauses.isNotEmpty()) {
        noteClauses
    } else {
        (context.briefAcceptances + context.proposalAcceptances).flatMap(::splitClauses)
    }
    return raw.map { line ->
        line.trim().replace(Regex("""^(?:[-*•·]+|\d{1,2}[.、)）])\s*"""), "").trim()
    }.filter { it.isNotBlank() }.distinct()
}

private fun splitClauses(text: String): List<String> =
    text.lines().flatMap { line ->
        line.split('。', '；', ';').map { it.trim() }.filter { it.isNotBlank() }
    }

private fun matchesFeature(
    clause: String,
    feature: String,
    allFeatures: List<String> = listOf(feature),
    prerequisiteFeatures: Collection<String> = emptyList(),
): Boolean {
    val cleanFeature = feature.replace(Regex("""\s+"""), "")
    val featureActions = featureActionTerms(feature)
    if (featureActions.isEmpty()) {
        if (cleanFeature.isNotBlank() && clause.contains(cleanFeature)) return true
        return matchesByTokens(clause, cleanFeature)
    }
    val clauseActions = clauseActionTerms(clause)
    if (clauseActions.isEmpty()) return false
    val projectActions = allFeatures.flatMap(::featureActionTerms).toSet()
    val relevant = clauseActions.filter { it in projectActions }
    if (relevant.isEmpty()) return false
    val target = relevant.maxByOrNull { actionPosition(clause, it) } ?: return false
    if (target !in featureActions) return false
    val others = relevant.filter { it !in featureActions }.toSet()
    if (others.isEmpty()) return true
    val prerequisiteActions = prerequisiteFeatures.flatMap(::featureActionTerms).toSet()
    return others.all { it in prerequisiteActions }
}

private fun featureActionTerms(feature: String): List<String> =
    ACTION_TERMS.filter { feature.contains(it) }

private fun clauseActionTerms(clause: String): List<String> {
    val result = ACTION_TERMS.filter { clause.contains(it) }.toMutableList()
    ACTION_SHORT.forEach { (term, short) ->
        if (term in result || !clause.contains(short)) return@forEach
        val ambiguous = ACTION_TERMS.any { it != term && it.contains(short) && clause.contains(it) }
        if (!ambiguous) result += term
    }
    return result
}

private fun actionPosition(clause: String, term: String): Int {
    val longPos = clause.lastIndexOf(term)
    if (longPos >= 0) return longPos
    return ACTION_SHORT[term]?.let { clause.lastIndexOf(it) } ?: -1
}

private fun matchesByTokens(clause: String, cleanFeature: String): Boolean {
    val tokens = mutableSetOf<String>()
    for (idx in 0 until cleanFeature.length - 1) {
        tokens += cleanFeature.substring(idx, idx + 2)
    }
    ACTION_TERMS.filter { cleanFeature.contains(it) }.forEach { term ->
        tokens += term
        ACTION_SHORT[term]?.let { tokens += it }
    }
    return tokens.any { it.length >= 2 && clause.contains(it) } ||
        tokens.any { it.length == 1 && clause.contains(it) }
}

private fun featureKey(feature: String): String {
    val normalized = feature.trim().replace(Regex("""\s+"""), " ").lowercase()
    return "feature-${stableHash(normalized)}"
}

internal fun isLegacyAgentTemplate(task: ProjectTaskDto): Boolean {
    if (task.assigneeType != "AGENT") return false
    if (task.assigneeUserId != null) return false
    if (task.priority.trim().uppercase() !in LEGACY_TEMPLATE_PRIORITIES) return false
    val title = normalizeInline(task.title)
    if (LEGACY_TEMPLATE_TITLES.none { title == it || title.startsWith(it) }) return false
    val brief = task.agentBrief.orEmpty()
    if (LEGACY_BRIEF_MARKERS.none { brief.contains(it, ignoreCase = true) }) return false
    val roleKey = task.assigneeLabel.trim().lowercase().replace(" ", "").replace("_", "-")
    return roleKey in LEGACY_ROLES
}

private fun parseOptimization(text: String): List<OptTask>? {
    val root = runCatching { workJson.parseToJsonElement(stripJsonFence(text)) }.getOrNull() ?: return null
    val arrayEl = when (root) {
        is JsonArray -> root
        is JsonObject -> root["tasks"] as? JsonArray ?: return null
        else -> return null
    }
    if (arrayEl.isEmpty() || arrayEl.size > MAX_AI_TASKS) return null
    val result = mutableListOf<OptTask>()
    for (element in arrayEl) {
        val obj = element as? JsonObject ?: return null
        val key = obj.str("key")?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val title = obj.firstString("title", "name", "task")?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val assigneeRaw = obj.firstString("assignee", "assigneeLabel", "owner", "role") ?: return null
        val assignee = normalizeRole(assigneeRaw) ?: return null
        val dependencies = obj.firstList("dependencies", "dependsOn", "depends_on", "deps") ?: return null
        val features = obj.firstList("features", "feature") ?: return null
        val scope = obj.firstString("scope", "range")?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val acceptance = obj.firstString("acceptance", "verify", "validation")
            ?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val instruction = obj.firstString("instruction", "brief")?.trim()?.takeIf { it.isNotEmpty() }
            ?: return null
        result += OptTask(
            key = key,
            title = title,
            assignee = assignee,
            dependencies = dependencies,
            features = features,
            scope = scope,
            acceptance = acceptance,
            instruction = instruction,
        )
    }
    return result
}

private fun stripJsonFence(text: String): String {
    val trimmed = text.trim()
    if (!trimmed.startsWith("```")) return trimmed
    val lines = trimmed.lines()
    val inner = lines.dropWhile { it.trim().startsWith("```") }
        .dropLastWhile { it.trim().startsWith("```") }
    return inner.joinToString("\n").trim()
}

private fun applyOptimization(
    raw: List<OptTask>,
    baseline: List<DraftTask>,
    features: List<String>,
    featureIds: List<String>,
): List<DraftTask>? {
    val baselineByKey = baseline.associateBy { it.key }
    val baselineByTitle = baseline.associateBy { it.title }
    val patchMode = raw.any { it.key != null && baselineByKey.containsKey(it.key) }
    val drafts: List<DraftTask> = if (patchMode) {
        val byKey = linkedMapOf<String, DraftTask>()
        baseline.forEach { byKey[it.key] = it }
        for (opt in raw) {
            val base = opt.key?.let(baselineByKey::get) ?: opt.title?.let(baselineByTitle::get)
            val draft = toDraft(opt, base, features, featureIds) ?: return null
            byKey[draft.key] = draft
        }
        byKey.values.toList()
    } else {
        val result = mutableListOf<DraftTask>()
        for (opt in raw) {
            val base = opt.key?.let(baselineByKey::get) ?: opt.title?.let(baselineByTitle::get)
            val draft = toDraft(opt, base, features, featureIds) ?: return null
            result += draft
        }
        result
    }

    val keys = drafts.map { it.key }
    if (keys.size != keys.toSet().size) return null
    val keySet = keys.toSet()
    val titleToKey = drafts.associate { it.title to it.key }
    val featureToKey = mutableMapOf<String, String>()
    drafts.forEach { draft ->
        if (draft.features.size == 1) featureToKey.putIfAbsent(draft.features[0], draft.key)
    }
    val resolved = mutableListOf<DraftTask>()
    for (draft in drafts) {
        val deps = mutableListOf<String>()
        for (token in draft.dependencies) {
            val key = when {
                token in keySet -> token
                titleToKey.containsKey(token) -> titleToKey.getValue(token)
                featureToKey.containsKey(token) -> featureToKey.getValue(token)
                else -> return null
            }
            deps += key
        }
        resolved += draft.copy(dependencies = deps.distinct())
    }
    return if (validateDrafts(resolved, featureIds)) resolved else null
}

private fun toDraft(
    opt: OptTask,
    base: DraftTask?,
    features: List<String>,
    featureIds: List<String>,
): DraftTask? {
    val title = opt.title?.trim()?.takeIf { it.isNotEmpty() } ?: base?.title
        ?: features.firstOrNull { feature ->
            (opt.features?.any { it.trim() == feature } == true)
        }
        ?: return null
    val key = opt.key?.trim()?.takeIf { it.isNotEmpty() } ?: base?.key ?: run {
        val idx = features.indexOfFirst { it.equals(title, ignoreCase = true) }
        if (idx >= 0) featureKey(features[idx]) else "opt-${stableHash(title)}"
    }
    val assignedFeatures = if (opt.features != null) {
        resolveFeatureIds(opt.features, features, featureIds) ?: return null
    } else {
        base?.features ?: inferFeatureIds(title, features, featureIds)
    }
    val featureNames = features.filterIndexed { idx, _ -> featureIds[idx] in assignedFeatures }
    val dependencies = opt.dependencies?.map { it.trim() }?.filter { it.isNotEmpty() }
        ?: base?.dependencies
        ?: emptyList()
    return DraftTask(
        key = key,
        title = title,
        assignee = opt.assignee ?: base?.assignee ?: ROLE_A,
        dependencies = dependencies,
        features = assignedFeatures,
        scope = opt.scope ?: base?.scope
            ?: "仅修改「${featureNames.joinToString("、").ifBlank { title }}」相关模块，不改无关文件",
        acceptance = opt.acceptance ?: base?.acceptance
            ?: "「$title」主流程可完成，空值与异常有明确提示",
        instruction = opt.instruction ?: base?.instruction
            ?: "实现「$title」，自测后交回改动文件、检查结果与阻塞。",
        origin = "ai",
    )
}

private fun resolveFeatureIds(
    raw: List<String>,
    features: List<String>,
    featureIds: List<String>,
): List<String>? {
    val result = mutableListOf<String>()
    for (item in raw) {
        val parts = item.split(Regex("""[、,，;；]+""")).map { it.trim() }.filter { it.isNotEmpty() }
        for (token in parts) {
            val id = if (Regex("""^[Ff]\d{1,2}$""").matches(token)) {
                val num = token.drop(1).toIntOrNull() ?: return null
                val fid = "F${num.toString().padStart(2, '0')}"
                if (fid !in featureIds) return null
                fid
            } else {
                val exact = features.indexOfFirst { it.equals(token, ignoreCase = true) }
                if (exact >= 0) {
                    featureIds[exact]
                } else {
                    val matches = features.indices.filter { idx ->
                        features[idx].contains(token, ignoreCase = true) ||
                            token.contains(features[idx], ignoreCase = true)
                    }
                    if (matches.size == 1) featureIds[matches[0]] else return null
                }
            }
            result += id
        }
    }
    return result.distinct()
}

private fun inferFeatureIds(
    title: String,
    features: List<String>,
    featureIds: List<String>,
): List<String> = features.indices.filter { idx ->
    val feature = features[idx]
    title.contains(feature, ignoreCase = true) || feature.contains(title, ignoreCase = true)
}.map { featureIds[it] }

private fun validateDrafts(drafts: List<DraftTask>, featureIds: List<String>): Boolean {
    if (drafts.isEmpty() || drafts.size > MAX_AI_TASKS) return false
    if (drafts.any {
            it.key.isBlank() || it.title.isBlank() || it.scope.isBlank() ||
                it.acceptance.isBlank() || it.instruction.isBlank() || it.assignee !in ALLOWED_ROLES
        }
    ) {
        return false
    }
    val keys = drafts.map { it.key }
    if (keys.size != keys.toSet().size) return false
    val keySet = keys.toSet()
    val knownFeatures = featureIds.toSet()
    if (drafts.any { draft -> draft.features.any { it !in knownFeatures } }) return false
    val covered = drafts.filter { it.features.size < featureIds.size || featureIds.size == 1 }
        .flatMap { it.features }
        .toSet()
    if (!covered.containsAll(featureIds)) return false
    if (drafts.any { draft -> draft.dependencies.any { it == draft.key || it !in keySet } }) return false
    val indexByKey = keys.withIndex().associate { it.value to it.index }
    for ((index, draft) in drafts.withIndex()) {
        for (dep in draft.dependencies) {
            val depIndex = indexByKey[dep] ?: return false
            if (depIndex >= index) return false
        }
    }

    val depMap = drafts.associate { it.key to it.dependencies }
    val state = mutableMapOf<String, Int>()
    fun visit(key: String): Boolean {
        val mark = state[key]
        if (mark == 1) return false
        if (mark == 2) return true
        state[key] = 1
        for (dep in depMap[key].orEmpty()) if (!visit(dep)) return false
        state[key] = 2
        return true
    }
    if (keys.any { !visit(it) }) return false

    val last = drafts.last()
    if (last.assignee != ROLE_MAIN && last.assignee != ROLE_REVIEWER) return false
    if (!last.features.containsAll(featureIds)) return false
    val closures = keys.associateWith { depClosure(it, depMap) }
    val requiredPredecessors = keys.dropLast(1).toSet()
    if (!closures[last.key].orEmpty().containsAll(requiredPredecessors)) return false

    for (i in drafts.indices) {
        for (j in i + 1 until drafts.size) {
            val shared = drafts[i].features.intersect(drafts[j].features.toSet())
            if (shared.isEmpty()) continue
            val comparable = drafts[j].key in closures[drafts[i].key].orEmpty() ||
                drafts[i].key in closures[drafts[j].key].orEmpty()
            if (!comparable) return false
        }
    }
    return true
}

private fun depClosure(key: String, depMap: Map<String, List<String>>): Set<String> {
    val result = mutableSetOf<String>()
    fun walk(current: String) {
        depMap[current].orEmpty().forEach { dep ->
            if (result.add(dep)) walk(dep)
        }
    }
    walk(key)
    return result
}

private fun normalizeRole(raw: String): String? {
    val compact = raw.trim().lowercase().replace(" ", "")
    return when (compact) {
        "主agent", "main", "主" -> ROLE_MAIN
        "实现者a", "实现者1", "a", "implementera" -> ROLE_A
        "实现者b", "实现者2", "b", "implementerb" -> ROLE_B
        "审查者", "reviewer", "审查" -> ROLE_REVIEWER
        else -> raw.trim().takeIf { it in ALLOWED_ROLES }
    }
}

private fun stableHash(text: String): String {
    var hash = -0x340d631b7bdddcdbL
    for (byte in text.toByteArray(Charsets.UTF_8)) {
        hash = hash xor (byte.toLong() and 0xffL)
        hash *= 1099511628211L
    }
    return java.lang.Long.toHexString(hash).padStart(16, '0')
}

private fun JsonObject.str(name: String): String? =
    (this[name] as? JsonPrimitive)?.contentOrNull

private fun JsonObject.firstString(vararg names: String): String? {
    for (name in names) {
        val value = str(name)
        if (value != null) return value
    }
    return null
}

private fun JsonObject.firstList(vararg names: String): List<String>? {
    var element: JsonElement? = null
    for (name in names) {
        if (this[name] != null) {
            element = this[name]
            break
        }
    }
    return when (val value = element) {
        is JsonArray -> value.mapNotNull { item ->
            (item as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
        }

        is JsonPrimitive -> value.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }?.let { listOf(it) }
        else -> null
    }
}
