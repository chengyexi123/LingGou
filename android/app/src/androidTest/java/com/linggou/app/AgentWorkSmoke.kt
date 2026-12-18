package com.linggou.app

import com.linggou.app.core.local.SessionStore
import com.linggou.app.core.network.CreateProjectRequest
import com.linggou.app.core.network.CreateTaskRequest
import com.linggou.app.core.network.LingGouRepository
import com.linggou.app.core.network.PatchTaskRequest
import com.linggou.app.core.network.ProjectDetailDto
import com.linggou.app.core.network.ProjectTaskDto
import com.linggou.app.feature.project.PlanNotes
import com.linggou.app.feature.project.agentWorkInfo
import com.linggou.app.feature.project.isLegacyAgentTemplate
import com.linggou.app.feature.project.planAgentWork
import com.linggou.app.feature.project.workBlockers

private fun agentSignature(tasks: List<ProjectTaskDto>): List<String> =
    tasks.filter { it.assigneeType == "AGENT" }
        .sortedBy { it.sortOrder }
        .map { "${it.id}|${it.title}|${it.assigneeLabel}|${it.agentBrief.orEmpty()}|${it.isDone}" }

private fun dependsOnKey(
    task: ProjectTaskDto,
    targetKey: String,
    taskByKey: Map<String, ProjectTaskDto>,
    visited: MutableSet<String> = HashSet(),
): Boolean {
    val info = agentWorkInfo(task) ?: return false
    for (depKey in info.dependencies) {
        if (depKey == targetKey) return true
        if (!visited.add(depKey)) continue
        val depTask = taskByKey[depKey] ?: continue
        if (dependsOnKey(depTask, targetKey, taskByKey, visited)) return true
    }
    return false
}

private suspend fun completeAllReadyAgents(repo: LingGouRepository, projectId: Int): ProjectDetailDto {
    repeat(50) {
        val detail = repo.fetchProjectDetail(projectId).getOrThrow()
        val pending = detail.tasks.filter { it.assigneeType == "AGENT" && !it.isDone }
        if (pending.isEmpty()) return detail
        val ready = pending.filter { workBlockers(it, detail.tasks).isEmpty() }
        check(ready.isNotEmpty()) { "存在依赖环，无法按先后顺序完成 Agent 任务" }
        for (task in ready) {
            repo.patchTask(projectId, task.id, PatchTaskRequest(isDone = true)).getOrThrow()
        }
    }
    error("Agent 任务未能在限定轮次内完成")
}

internal suspend fun runAgentWorkSmoke(store: SessionStore, repo: LingGouRepository) {
    check(store.current().offlineMode) { "Agent 工作冒烟测试仅允许手机离线后端模式" }
    val campusDescription = "方向　校园失物招领\n首版功能　发布失物、认领招领"
    val created = repo.createProject(
        CreateProjectRequest(
            name = "校园失物招领",
            description = campusDescription,
            collabMode = "SOLO_AGENTS",
        ),
    ).getOrThrow()
    val projectId = created.id
    val initial = repo.fetchProjectDetail(projectId).getOrThrow()
    val plan = planAgentWork(initial, origin = null, notes = PlanNotes())
    check(plan.tasks.isNotEmpty()) { "校园失物招领应生成 Agent 任务" }
    check(plan.tasks.all { it.assigneeType == "AGENT" })
    check(plan.added > 0 && !plan.unchanged)
    check(plan.tasks.count { it.id < 0 } == plan.added)
    for (feature in listOf("发布失物", "认领招领")) {
        check(plan.tasks.any { it.title.contains(feature) || it.agentBrief.orEmpty().contains(feature) }) {
            "规划未覆盖功能：$feature"
        }
    }

    // 保存、重新获取、再次规划与同步必须幂等。
    repo.syncAgentWork(initial, plan.tasks).getOrThrow()
    val savedDetail = repo.fetchProjectDetail(projectId).getOrThrow()
    val savedAgent = savedDetail.tasks.filter { it.assigneeType == "AGENT" }
    check(savedAgent.size == plan.tasks.size)
    check(savedAgent.all { it.id > 0 })
    check(savedAgent.none { isLegacyAgentTemplate(it) })
    check(savedAgent.any { agentWorkInfo(it) != null })
    val replan = planAgentWork(savedDetail, origin = null, notes = PlanNotes())
    check(replan.unchanged) { "已保存的 Agent 工作重复规划应保持不变" }
    check(replan.added == 0 && replan.removed == 0 && replan.changed == 0)
    val resaved = repo.syncAgentWork(savedDetail, replan.tasks).getOrThrow()
    check(agentSignature(resaved.tasks) == agentSignature(savedAgent)) { "重复保存 Agent 工作应幂等" }

    // 前置未满足时不能标记完成。
    val withBlockers = savedAgent.firstOrNull { workBlockers(it, savedDetail.tasks).isNotEmpty() }
        ?: error("规划应包含带前置依赖的任务")
    check(repo.patchTask(projectId, withBlockers.id, PatchTaskRequest(isDone = true)).isFailure) {
        "前置未完成时不应允许标记完成"
    }

    // 按依赖先后逐个完成。
    val completed = completeAllReadyAgents(repo, projectId)
    check(completed.tasks.filter { it.assigneeType == "AGENT" }.all { it.isDone })
    check(completed.progress == 100)

    // 手改指派后重新规划与同步应保留该指派。
    val editTarget = completed.tasks.first { it.assigneeType == "AGENT" && agentWorkInfo(it) != null }
    val customLabel = "质量验收员"
    repo.patchTask(projectId, editTarget.id, PatchTaskRequest(assigneeLabel = customLabel)).getOrThrow()
    val afterEdit = repo.fetchProjectDetail(projectId).getOrThrow()
    val editPlan = planAgentWork(afterEdit, origin = null, notes = PlanNotes())
    val afterEditSync = repo.syncAgentWork(afterEdit, editPlan.tasks).getOrThrow()
    check(afterEditSync.tasks.first { it.id == editTarget.id }.assigneeLabel == customLabel) {
        "手改指派应在重新规划与同步后保留"
    }

    // 手动任务保留且不能被同步静默删除。
    val createdManual = repo.createTask(
        projectId,
        CreateTaskRequest(
            title = "课堂演示与答辩准备",
            priority = "BONUS",
            assigneeType = "AGENT",
            assigneeLabel = "演示员",
            agentBrief = "整理演示流程与讲稿",
        ),
    ).getOrThrow()
    val manualTask = createdManual.tasks.first { it.title == "课堂演示与答辩准备" }
    check(!isLegacyAgentTemplate(manualTask) && agentWorkInfo(manualTask) == null)
    val withManual = repo.fetchProjectDetail(projectId).getOrThrow()
    val manualPlan = planAgentWork(withManual, origin = null, notes = PlanNotes())
    check(manualPlan.tasks.any { it.id == manualTask.id }) { "规划必须保留手动任务" }
    val manualSaved = repo.syncAgentWork(withManual, manualPlan.tasks).getOrThrow()
    val keptManual = manualSaved.tasks.firstOrNull { it.id == manualTask.id } ?: error("手动任务丢失")
    check(keptManual.title == manualTask.title && keptManual.priority == manualTask.priority)
    check(keptManual.assigneeLabel == manualTask.assigneeLabel && keptManual.agentBrief == manualTask.agentBrief)
    val omitManual = manualPlan.tasks.filterNot { it.id == manualTask.id }
    check(repo.syncAgentWork(manualSaved, omitManual).isFailure) { "手动任务不能被静默删除" }

    // 旧快照拒绝。
    val snapshot = repo.fetchProjectDetail(projectId).getOrThrow()
    val staleTask = snapshot.tasks.first { it.assigneeType == "AGENT" && agentWorkInfo(it) != null }
    repo.patchTask(projectId, staleTask.id, PatchTaskRequest(title = staleTask.title + "（已修订）")).getOrThrow()
    val staleTasks = snapshot.tasks.filter { it.assigneeType == "AGENT" }
    check(repo.syncAgentWork(snapshot, staleTasks).isFailure) { "旧快照应被拒绝" }

    // 撤销上游完成后，同步必须递归清空传递依赖它的下游自动任务。
    val revokeDetail = repo.fetchProjectDetail(projectId).getOrThrow()
    val agentTasks = revokeDetail.tasks.filter { it.assigneeType == "AGENT" }
    val taskByKey = agentTasks.mapNotNull { task -> agentWorkInfo(task)?.let { it.key to task } }.toMap()
    val candidates = agentTasks.mapNotNull { task ->
        val info = agentWorkInfo(task) ?: return@mapNotNull null
        val dependents = agentTasks.filter { other ->
            other.id != task.id && dependsOnKey(other, info.key, taskByKey)
        }
        if (dependents.isEmpty()) null else task to dependents
    }
    val (upstreamTask, dependents) = candidates.maxByOrNull { it.second.size }
        ?: error("规划应包含前置依赖关系")
    check(upstreamTask.isDone) { "上游任务应已完成" }
    repo.patchTask(projectId, upstreamTask.id, PatchTaskRequest(isDone = false)).getOrThrow()
    val afterRevokeFetch = repo.fetchProjectDetail(projectId).getOrThrow()
    check(!afterRevokeFetch.tasks.first { it.id == upstreamTask.id }.isDone) {
        "撤销上游完成后应清除其完成状态"
    }
    for (dependent in dependents) {
        check(!afterRevokeFetch.tasks.first { it.id == dependent.id }.isDone) {
            "撤销上游完成后下游任务「${dependent.title}」应立即被递归清空"
        }
    }
    val proposed = afterRevokeFetch.tasks.filter { it.assigneeType == "AGENT" }.map { task ->
        if (task.id == upstreamTask.id) task.copy(isDone = false) else task
    }
    val afterRevokeSync = repo.syncAgentWork(afterRevokeFetch, proposed).getOrThrow()
    check(!afterRevokeSync.tasks.first { it.id == upstreamTask.id }.isDone)
    for (dependent in dependents) {
        check(!afterRevokeSync.tasks.first { it.id == dependent.id }.isDone) {
            "上游撤销后下游任务「${dependent.title}」应被递归清空完成状态"
        }
    }

    // 历史五角色模板在确认后可被安全升级，且不误删手动任务。
    val legacyCreated = repo.createProject(
        CreateProjectRequest(
            name = "历史模板升级",
            description = "方向　旧项目\n首版功能　登记失物、查看招领",
            collabMode = "SOLO_AGENTS",
        ),
    ).getOrThrow()
    val seedPlan = repo.aiPlanTasks(legacyCreated.id, replace = false).getOrThrow()
    check(seedPlan.mode == "fallback")
    val legacyProject = repo.fetchProjectDetail(legacyCreated.id).getOrThrow()
    check(legacyProject.tasks.size == 5)
    check(legacyProject.tasks.all { isLegacyAgentTemplate(it) }) { "旧五角色模板应被识别" }
    repo.createTask(
        legacyCreated.id,
        CreateTaskRequest(
            title = "手工补充的验收清单",
            assigneeType = "AGENT",
            assigneeLabel = "助教",
            agentBrief = "人工补充说明，升级时必须保留",
        ),
    ).getOrThrow()
    val legacyWithManual = repo.fetchProjectDetail(legacyCreated.id).getOrThrow()
    val manualLegacy = legacyWithManual.tasks.first { it.title == "手工补充的验收清单" }
    val upgradePlan = planAgentWork(legacyWithManual, origin = null, notes = PlanNotes())
    check(!upgradePlan.unchanged && upgradePlan.tasks.isNotEmpty())
    val upgraded = repo.syncAgentWork(legacyWithManual, upgradePlan.tasks).getOrThrow()
    val upgradedAgents = upgraded.tasks.filter { it.assigneeType == "AGENT" }
    check(upgradedAgents.none { isLegacyAgentTemplate(it) }) { "历史五角色模板应被安全升级" }
    check(upgradedAgents.any { agentWorkInfo(it) != null })
    val keptLegacyManual = upgradedAgents.firstOrNull { it.id == manualLegacy.id }
        ?: error("升级时误删手动任务")
    check(keptLegacyManual.title == manualLegacy.title && keptLegacyManual.agentBrief == manualLegacy.agentBrief)
}
