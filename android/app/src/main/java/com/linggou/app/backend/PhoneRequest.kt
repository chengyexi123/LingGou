package com.linggou.app.backend

import android.net.Uri
import com.linggou.app.core.network.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

internal val wire = Json { classDiscriminator = "_operation" }

private inline fun <reified T> Result<T>.reply() =
    wire.encodeToString(ApiEnvelope(0, "OK", getOrThrow()))

@Serializable
internal sealed interface PhoneRequest {
    suspend fun execute(service: PhoneService): String

    @Serializable
    data object FetchMe : PhoneRequest {
        override suspend fun execute(service: PhoneService) = service.fetchMe().reply()
    }

    @Serializable
    data object ResetLocalWorkspace : PhoneRequest {
        override suspend fun execute(service: PhoneService) = service.resetLocalWorkspace().reply()
    }

    @Serializable
    data class FetchGallery(val platform: String?, val category: String?, val query: String?) : PhoneRequest {
        override suspend fun execute(service: PhoneService) = service.fetchGallery(platform, category, query).reply()
    }

    @Serializable
    data class FetchExampleDetail(val id: Int) : PhoneRequest {
        override suspend fun execute(service: PhoneService) = service.fetchExampleDetail(id).reply()
    }

    @Serializable
    data class AiAnalyzeExample(val id: Int) : PhoneRequest {
        override suspend fun execute(service: PhoneService) = service.aiAnalyzeExample(id).reply()
    }

    @Serializable
    data class AiDistillExampleSkill(val id: Int) : PhoneRequest {
        override suspend fun execute(service: PhoneService) = service.aiDistillExampleSkill(id).reply()
    }

    @Serializable
    data class UploadGalleryImage(val uri: String, val title: String, val platform: String, val category: String, val techStack: String) : PhoneRequest {
        override suspend fun execute(service: PhoneService) = service.uploadGalleryImage(Uri.parse(uri), title, platform, category, techStack).reply()
    }

    @Serializable
    data class FetchThemes(val duration: String?, val platform: String?, val antiCliche: Boolean) : PhoneRequest {
        override suspend fun execute(service: PhoneService) = service.fetchThemes(duration, platform, antiCliche).reply()
    }

    @Serializable
    data class AiRemixThemes(val req: AiRemixRequest) : PhoneRequest {
        override suspend fun execute(service: PhoneService) = service.aiRemixThemes(req).reply()
    }

    @Serializable
    data class AssistPlan(val req: PlanAssistRequest) : PhoneRequest {
        override suspend fun execute(service: PhoneService) = service.assistPlan(req).reply()
    }

    @Serializable
    data object FetchProjects : PhoneRequest {
        override suspend fun execute(service: PhoneService) = service.fetchProjects().reply()
    }

    @Serializable
    data class CreateProject(val req: CreateProjectRequest) : PhoneRequest {
        override suspend fun execute(service: PhoneService) = service.createProject(req).reply()
    }

    @Serializable
    data class JoinProject(val inviteCode: String) : PhoneRequest {
        override suspend fun execute(service: PhoneService) = service.joinProject(inviteCode).reply()
    }

    @Serializable
    data class FetchProjectDetail(val id: Int) : PhoneRequest {
        override suspend fun execute(service: PhoneService) = service.fetchProjectDetail(id).reply()
    }

    @Serializable
    data class PatchProject(val id: Int, val req: PatchProjectRequest) : PhoneRequest {
        override suspend fun execute(service: PhoneService) = service.patchProject(id, req).reply()
    }

    @Serializable
    data class AddToMoodboard(val projectId: Int, val uiExampleId: Int, val note: String) : PhoneRequest {
        override suspend fun execute(service: PhoneService) = service.addToMoodboard(projectId, uiExampleId, note).reply()
    }

    @Serializable
    data class RemoveFromMoodboard(val projectId: Int, val uiExampleId: Int) : PhoneRequest {
        override suspend fun execute(service: PhoneService) = service.removeFromMoodboard(projectId, uiExampleId).reply()
    }

    @Serializable
    data class CreateTask(val projectId: Int, val req: CreateTaskRequest) : PhoneRequest {
        override suspend fun execute(service: PhoneService) = service.createTask(projectId, req).reply()
    }

    @Serializable
    data class PatchTask(val projectId: Int, val taskId: Int, val req: PatchTaskRequest) : PhoneRequest {
        override suspend fun execute(service: PhoneService) = service.patchTask(projectId, taskId, req).reply()
    }

    @Serializable
    data class DeleteTask(val projectId: Int, val taskId: Int) : PhoneRequest {
        override suspend fun execute(service: PhoneService) = service.deleteTask(projectId, taskId).reply()
    }

    @Serializable
    data class SyncAgentWork(
        val projectId: Int,
        val expected: List<ProjectTaskDto>,
        val tasks: List<ProjectTaskDto>,
    ) : PhoneRequest {
        override suspend fun execute(service: PhoneService) = service.syncAgentWork(projectId, expected, tasks).reply()
    }

    @Serializable
    data class OptimizeAgentWork(val prompt: String) : PhoneRequest {
        override suspend fun execute(service: PhoneService) = service.optimizeAgentWork(prompt).reply()
    }

    @Serializable
    data class AiPlanTasks(val projectId: Int, val replace: Boolean) : PhoneRequest {
        override suspend fun execute(service: PhoneService) = service.aiPlanTasks(projectId, replace).reply()
    }

    @Serializable
    data class ExportProject(val projectId: Int, val type: String) : PhoneRequest {
        override suspend fun execute(service: PhoneService) = service.exportProject(projectId, type).reply()
    }

    @Serializable
    data class FetchPalettes(val source: String?, val query: String?) : PhoneRequest {
        override suspend fun execute(service: PhoneService) = service.fetchPalettes(source, query).reply()
    }

    @Serializable
    data class UploadCustomPalette(val uri: String, val name: String, val subtitle: String, val sourceCategory: String, val artistOrHero: String, val colors: List<String>, val ratios: List<Int>) : PhoneRequest {
        override suspend fun execute(service: PhoneService) = service.uploadCustomPalette(Uri.parse(uri), name, subtitle, sourceCategory, artistOrHero, colors, ratios).reply()
    }

    @Serializable
    data class FetchLayouts(val platform: String?) : PhoneRequest {
        override suspend fun execute(service: PhoneService) = service.fetchLayouts(platform).reply()
    }

    @Serializable
    data class FetchSkills(val platform: String?, val query: String?) : PhoneRequest {
        override suspend fun execute(service: PhoneService) = service.fetchSkills(platform, query).reply()
    }

    @Serializable
    data class CreateSkill(val req: CreatePageSkillRequest) : PhoneRequest {
        override suspend fun execute(service: PhoneService) = service.createSkill(req).reply()
    }

    @Serializable
    data class TestAiConnection(val baseUrl: String, val apiKey: String, val model: String) : PhoneRequest {
        override suspend fun execute(service: PhoneService) = service.testAiConnection(baseUrl, apiKey, model).reply()
    }
}
