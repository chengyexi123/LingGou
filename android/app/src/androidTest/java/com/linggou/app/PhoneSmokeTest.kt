package com.linggou.app

import android.app.Activity
import android.app.Instrumentation
import android.os.Bundle
import android.net.Uri
import com.linggou.app.core.local.DesignSkillCatalog
import com.linggou.app.core.local.SessionStore
import com.linggou.app.core.network.*
import com.linggou.app.feature.themes.planningBrief
import kotlinx.coroutines.runBlocking
import java.io.File

/** Run on a disposable emulator. Creates a test project and checks it after process restart. */
class PhoneSmokeTest : Instrumentation() {
    private var verifyOnly = false
    private var workspaceMode: String? = null

    override fun onCreate(arguments: Bundle?) {
        super.onCreate(arguments)
        verifyOnly = arguments?.getString("verify") == "true"
        workspaceMode = arguments?.getString("workspace")
        start()
    }

    override fun onStart() {
        val result = runCatching {
            runBlocking {
                val store = SessionStore(targetContext)
                check(store.current().offlineMode) { "请使用全新模拟器的手机后端模式" }
                val repo = LingGouRepository(targetContext, store)
                if (workspaceMode == "migration" || workspaceMode == "inspect") {
                    repo.fetchProjects().getOrThrow()
                    checkWorkspace(targetContext, migration = workspaceMode == "migration")
                    return@runBlocking
                }
                if (verifyOnly) {
                    val p = repo.fetchProjectDetail(store.current().activeProjectId).getOrThrow()
                    check(p.name == "手机后端测试" && p.progress == 100 && p.tasks.single().isDone)
                    check(p.moodboard.size == 1)
                    check("首版功能" in p.description && "自习 × 像素风" in p.description)
                    check(store.current().inspirations == listOf("自习", "像素风"))
                    check(p.pageSkill?.slug == DesignSkillCatalog.MATERIAL_3_SLUG)
                    return@runBlocking
                }
                check(repo.fetchGallery(null, null, null).getOrThrow().isNotEmpty())
                check(repo.fetchThemes(null, null, false).getOrThrow().isNotEmpty())
                check(repo.fetchPalettes(null, null).getOrThrow().isNotEmpty())
                val fetchedSkills = repo.fetchSkills(null, null).getOrThrow()
                check(fetchedSkills.isNotEmpty())
                check(fetchedSkills.size >= 2)
                check(fetchedSkills[0].slug == DesignSkillCatalog.MATERIAL_3_SLUG && fetchedSkills[0].installCmd.isEmpty())
                check(fetchedSkills[1].slug == DesignSkillCatalog.STRINGERS_IOS_SLUG && fetchedSkills[1].installCmd.isEmpty())
                val image = File(targetContext.cacheDir, "sample.svg")
                targetContext.assets.open("seed/course-login-1.svg").use { image.writeBytes(it.readBytes()) }
                val example = repo.uploadGalleryImage(Uri.fromFile(image), "手机测试图", "ANDROID", "LOGIN", "Compose").getOrThrow()
                val url = repo.resolveAssetUrl(example.coverImageUrl, store.current().baseUrl)
                check(url.startsWith("file:///") && File(java.net.URI(url)).readBytes().contentEquals(image.readBytes()))
                store.current().inspirations.forEach { store.removeInspiration(it) }
                check(store.addInspiration("自习"))
                check(!store.addInspiration(" 自习 "))
                check(store.addInspiration("像素风"))
                val keywords = store.current().inspirations.joinToString(" × ")
                val response = repo.aiRemixThemes(AiRemixRequest(keywords = keywords)).getOrThrow()
                check(response.mode == "fallback" && response.proposals.size == 3)
                val brief = response.proposals.first().planningBrief(keywords)
                val planBrief = """
                    方向　时间胶囊笔记
                    首版功能　写下此刻的判断、 、写下此刻的判断、选择解锁日期、到期对比两次想法、多余第四项
                """.trimIndent()
                val expectedFeatures = listOf("写下此刻的判断", "选择解锁日期", "到期对比两次想法")
                val teamProjectId = repo.createProject(
                    CreateProjectRequest("离线分工-小组", collabMode = "HUMAN_TEAM", description = planBrief)
                ).getOrThrow().id
                val teamPlan = repo.aiPlanTasks(teamProjectId, replace = false).getOrThrow()
                check(teamPlan.mode == "fallback" && teamPlan.project.tasks.size == expectedFeatures.size)
                val expectedOwners = teamPlan.project.members
                    .map { it.nickname.trim() }
                    .filter { it.isNotEmpty() }
                    .ifEmpty { listOf("待认领") }
                teamPlan.project.tasks.forEachIndexed { idx, item ->
                    check(expectedFeatures[idx] in item.title && item.title.length < 120)
                    check(item.assigneeLabel == expectedOwners[idx % expectedOwners.size])
                }
                check(teamPlan.project.tasks.none { "多余第四项" in it.title })

                val soloProjectId = repo.createProject(
                    CreateProjectRequest("离线分工-单人", collabMode = "SOLO_AGENTS", description = planBrief)
                ).getOrThrow().id
                val soloPlan = repo.aiPlanTasks(soloProjectId, replace = false).getOrThrow()
                check(soloPlan.mode == "fallback")
                check(soloPlan.project.tasks.map { it.assigneeLabel } == listOf("Architect", "Worker-A", "Worker-B", "Reviewer", "Integrator"))
                check(soloPlan.project.tasks.all { it.title.length < 120 })
                val dataTask = soloPlan.project.tasks.single { it.assigneeLabel == "Worker-A" }
                val uiTask = soloPlan.project.tasks.single { it.assigneeLabel == "Worker-B" }
                val dataBrief = checkNotNull(dataTask.agentBrief)
                val uiBrief = checkNotNull(uiTask.agentBrief)
                expectedFeatures.forEach { feature ->
                    check(feature in dataTask.title && feature in dataBrief)
                    check(feature in uiTask.title && feature in uiBrief)
                }
                check("[验收标准]" in dataBrief && "[验收标准]" in uiBrief)
                check("多余第四项" !in dataTask.title && "多余第四项" !in uiTask.title)

                val fallbackTemplateId = repo.createProject(
                    CreateProjectRequest("离线分工-无功能", collabMode = "HUMAN_TEAM", description = "仅背景描述，无首版功能行")
                ).getOrThrow().id
                val fallbackTemplatePlan = repo.aiPlanTasks(fallbackTemplateId, replace = false).getOrThrow()
                check(fallbackTemplatePlan.mode == "fallback" && fallbackTemplatePlan.project.tasks.size == 4)

                runAgentWorkSmoke(store, repo)

                val createdProject = repo.createProject(CreateProjectRequest("手机后端测试", description = brief)).getOrThrow()
                val id = createdProject.id
                check(createdProject.pageSkill?.slug == DesignSkillCatalog.MATERIAL_3_SLUG)
                val m3Skill = fetchedSkills.first { it.slug == DesignSkillCatalog.MATERIAL_3_SLUG }
                val stringersSkill = fetchedSkills.first { it.slug == DesignSkillCatalog.STRINGERS_IOS_SLUG }
                check(repo.patchProject(id, PatchProjectRequest(pageSkillId = -999)).isFailure)
                val switched = repo.patchProject(id, PatchProjectRequest(pageSkillId = stringersSkill.id)).getOrThrow()
                check(switched.pageSkill?.slug == DesignSkillCatalog.STRINGERS_IOS_SLUG)
                check(repo.fetchProjectDetail(id).getOrThrow().pageSkill?.slug == DesignSkillCatalog.STRINGERS_IOS_SLUG)
                val restored = repo.patchProject(id, PatchProjectRequest(pageSkillId = m3Skill.id)).getOrThrow()
                check(restored.pageSkill?.slug == DesignSkillCatalog.MATERIAL_3_SLUG)
                check(repo.fetchProjectDetail(id).getOrThrow().pageSkill?.slug == DesignSkillCatalog.MATERIAL_3_SLUG)
                repo.addToMoodboard(id, example.id).getOrThrow()
                val task = repo.createTask(id, CreateTaskRequest("测试任务")).getOrThrow().tasks.single()
                val project = repo.patchTask(id, task.id, PatchTaskRequest(isDone = true)).getOrThrow()
                check(project.progress == 100)
                check(repo.fetchProjects().getOrThrow().single { it.id == id }.progress == 100)
                check(brief in repo.exportProject(id, "agents_md").getOrThrow().content)
                check(repo.fetchProjectDetail(-1).isFailure)
                runPlanAssistSmoke(store, repo)
                runDesignAdviceBinderSmoke(store, repo)
            }
        }
        finish(if (result.isSuccess) Activity.RESULT_OK else Activity.RESULT_CANCELED, Bundle().apply {
            putString("stream", result.exceptionOrNull()?.stackTraceToString() ?: "PASS verifyOnly=$verifyOnly")
        })
    }
}
