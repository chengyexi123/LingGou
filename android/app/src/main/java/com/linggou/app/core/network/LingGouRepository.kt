package com.linggou.app.core.network

import android.content.Context
import android.net.Uri
import coil.ImageLoader
import coil.decode.SvgDecoder
import com.linggou.app.backend.PhoneClient
import com.linggou.app.backend.PhoneRequest
import com.linggou.app.backend.neutralizeDesktopLayout
import com.linggou.app.core.local.DesignSkillCatalog
import com.linggou.app.core.local.SessionStore
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.serializer
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit

/**
 * Dual-engine repository:
 * - Online mode (`offlineMode == false`): connects to Node.js + Express + Prisma + MySQL backend via Retrofit.
 * - Offline mode (`offlineMode == true`): delegates to the private :backend process.
 */
class LingGouRepository(
    private val context: Context,
    val sessionStore: SessionStore,
) {
    private val phone = PhoneClient(context.applicationContext, sessionStore)

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    val imageLoader: ImageLoader by lazy {
        ImageLoader.Builder(context)
            .components {
                add(SvgDecoder.Factory())
            }
            .crossfade(true)
            .build()
    }

    @Volatile
    private var cachedBaseUrl: String = ""

    @Volatile
    private var cachedApi: LingGouApi? = null

    private fun api(): LingGouApi {
        val currentUrl = runBlocking { sessionStore.current().baseUrl }
        val existing = cachedApi
        if (existing != null && cachedBaseUrl == currentUrl) {
            return existing
        }

        val client = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(35, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val session = runBlocking { sessionStore.current() }
                val reqBuilder = chain.request().newBuilder()
                if (session.token.isNotBlank()) {
                    reqBuilder.header("Authorization", "Bearer ${session.token}")
                }
                if (session.isAiConfigured) {
                    reqBuilder.header("X-AI-Base-Url", session.aiBaseUrl.trim())
                    if (session.aiApiKey.isNotBlank()) {
                        reqBuilder.header("X-AI-Api-Key", session.aiApiKey.trim())
                    }
                    if (session.aiModel.isNotBlank()) {
                        reqBuilder.header("X-AI-Model", session.aiModel.trim())
                    }
                    val vision = session.aiVisionModel.trim().ifBlank { session.aiModel.trim() }
                    if (vision.isNotBlank()) {
                        reqBuilder.header("X-AI-Vision-Model", vision)
                    }
                }
                chain.proceed(reqBuilder.build())
            }
            .build()

        val retrofit = Retrofit.Builder()
            .baseUrl(currentUrl)
            .client(client)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()

        return retrofit.create(LingGouApi::class.java).also {
            cachedBaseUrl = currentUrl
            cachedApi = it
        }
    }

    private suspend fun isOffline(): Boolean = sessionStore.current().offlineMode

    fun resolveAssetUrl(relativeOrAbsolute: String, baseUrl: String): String {
        val trimmed = relativeOrAbsolute.trim()
        if (trimmed.startsWith("file:") || trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            return trimmed
        }
        val cleanBase = baseUrl.trimEnd('/')
        val cleanPath = if (trimmed.startsWith("/")) trimmed else "/$trimmed"
        return "$cleanBase$cleanPath"
    }

    private suspend fun <T> unwrap(block: suspend (LingGouApi) -> ApiEnvelope<T>): Result<T> {
        return try {
            val env = block(api())
            if (env.code == 0 && env.data != null) {
                Result.success(env.data)
            } else {
                Result.failure(IllegalStateException(env.message))
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: HttpException) {
            val errBody = e.response()?.errorBody()?.string()
            val msg = try {
                errBody?.let { json.decodeFromString<ApiEnvelope<Unit>>(it).message }
            } catch (_: Exception) {
                null
            } ?: "请求失败 (${e.code()})"
            Result.failure(IllegalStateException(msg))
        } catch (e: Exception) {
            Result.failure(IllegalStateException(e.message ?: "无法连接后端，可切换为手机离线模式"))
        }
    }

    private fun sanitizeProject(project: ProjectDetailDto): ProjectDetailDto {
        val layout = project.layoutTemplate ?: return project
        val sanitized = neutralizeDesktopLayout(layout, project.platform)
        return if (sanitized == layout) project else project.copy(layoutTemplate = sanitized)
    }

    private fun sanitizeLayouts(
        layouts: List<LayoutTemplateDto>,
        contextPlatform: String?,
    ): List<LayoutTemplateDto> = layouts.map { neutralizeDesktopLayout(it, contextPlatform) }

    // --- Auth (Online Backend Mode) ---

    suspend fun login(account: String, password: String): Result<AuthResponseDto> {
        val res = unwrap { it.login(LoginRequest(account, password)) }
        res.onSuccess {
            sessionStore.saveAuth(it.token, it.user.id, it.user.account, it.user.nickname)
        }
        return res
    }

    suspend fun register(account: String, password: String, nickname: String): Result<AuthResponseDto> {
        val res = unwrap { it.register(RegisterRequest(account, password, nickname)) }
        res.onSuccess {
            sessionStore.saveAuth(it.token, it.user.id, it.user.account, it.user.nickname)
        }
        return res
    }

    suspend fun fetchMe(): Result<UserDto> {
        if (!isOffline()) return unwrap { it.me() }
        return phone.request<UserDto>(PhoneRequest.FetchMe)
    }

    suspend fun resetLocalWorkspace(): Result<Unit> =
        phone.request<Unit>(PhoneRequest.ResetLocalWorkspace).onSuccess { sessionStore.setActiveProjectId(1) }

    suspend fun fetchGallery(
        platform: String?,
        category: String?,
        query: String?,
    ): Result<List<UiExampleDto>> {
        if (!isOffline()) return unwrap { it.getGallery(platform, category, query) }
        return phone.request<List<UiExampleDto>>(PhoneRequest.FetchGallery(platform, category, query))
    }

    suspend fun fetchExampleDetail(id: Int): Result<UiExampleDetailDto> {
        if (!isOffline()) return unwrap { it.getExampleDetail(id) }
        return phone.request<UiExampleDetailDto>(PhoneRequest.FetchExampleDetail(id))
    }

    suspend fun aiAnalyzeExample(id: Int): Result<AiAnalyzeResponseDto> {
        if (!isOffline()) return unwrap { it.aiAnalyzeExample(id) }
        return phone.request<AiAnalyzeResponseDto>(PhoneRequest.AiAnalyzeExample(id))
    }

    suspend fun aiDistillExampleSkill(id: Int): Result<AiDistillSkillResponseDto> {
        if (!isOffline()) return unwrap { it.aiDistillExampleSkill(id) }
        return phone.request<AiDistillSkillResponseDto>(PhoneRequest.AiDistillExampleSkill(id))
    }

    suspend fun uploadGalleryImage(
        uri: Uri,
        title: String,
        platform: String,
        category: String,
        techStack: String,
    ): Result<UiExampleDto> {
        if (!isOffline()) {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return Result.failure(IllegalStateException("无法读取所选图片"))
            val mime = context.contentResolver.getType(uri) ?: "image/png"
            val ext = when {
                mime.contains("jpeg") || mime.contains("jpg") -> "jpg"
                mime.contains("webp") -> "webp"
                else -> "png"
            }
            val imagePart = MultipartBody.Part.createFormData(
                "image",
                "upload_${System.currentTimeMillis()}.$ext",
                bytes.toRequestBody(mime.toMediaType()),
            )
            val textType = "text/plain".toMediaType()
            return unwrap {
                it.uploadExample(
                    image = imagePart,
                    title = title.toRequestBody(textType),
                    platform = platform.toRequestBody(textType),
                    category = category.toRequestBody(textType),
                    techStack = techStack.toRequestBody(textType),
                )
            }
        }
        return phone.request<UiExampleDto>(PhoneRequest.UploadGalleryImage(uri.toString(), title, platform, category, techStack))
    }

    suspend fun fetchThemes(
        duration: String?,
        platform: String?,
        antiCliche: Boolean,
    ): Result<List<ProjectThemeDto>> {
        if (!isOffline()) return unwrap { it.getThemes(duration, platform, antiCliche) }
        return phone.request<List<ProjectThemeDto>>(PhoneRequest.FetchThemes(duration, platform, antiCliche))
    }

    suspend fun aiRemixThemes(req: AiRemixRequest): Result<AiRemixResponseDto> {
        if (!isOffline()) return unwrap { it.aiRemixThemes(req) }
        return phone.request<AiRemixResponseDto>(PhoneRequest.AiRemixThemes(req))
    }

    internal suspend fun assistPlan(req: PlanAssistRequest): Result<PlanAssistResult> {
        return phone.request<PlanAssistResult>(PhoneRequest.AssistPlan(req))
    }

    suspend fun fetchProjects(): Result<List<ProjectSummaryDto>> {
        if (!isOffline()) return unwrap { it.getProjects() }
        return phone.request<List<ProjectSummaryDto>>(PhoneRequest.FetchProjects)
    }

    suspend fun createProject(req: CreateProjectRequest): Result<ProjectDetailDto> {
        if (!isOffline()) {
            val res = unwrap { it.createProject(req) }
            val ensured = res.map { created ->
                if (created.pageSkill != null) {
                    created
                } else {
                    val remoteDefault = unwrap { it.getSkills(null, null) }
                        .getOrNull()
                        ?.firstOrNull { it.slug.equals(DesignSkillCatalog.MATERIAL_3_SLUG, ignoreCase = true) }
                    val patched = remoteDefault?.let { skill ->
                        unwrap { it.patchProject(created.id, PatchProjectRequest(pageSkillId = skill.id)) }
                            .getOrNull()
                    }
                    patched ?: created.copy(pageSkill = remoteDefault ?: DesignSkillCatalog.materialDesign3Skill())
                }
            }
            val sanitized = ensured.map(::sanitizeProject)
            sanitized.onSuccess { sessionStore.setActiveProjectId(it.id) }
            return sanitized
        }
        return phone.request<ProjectDetailDto>(PhoneRequest.CreateProject(req))
            .map(::sanitizeProject)
            .onSuccess { sessionStore.setActiveProjectId(it.id) }
    }

    suspend fun joinProject(inviteCode: String): Result<ProjectDetailDto> {
        if (!isOffline()) {
            val res = unwrap { it.joinProject(JoinProjectRequest(inviteCode)) }
                .map { project ->
                    val withSkill = if (project.pageSkill != null) project
                    else project.copy(pageSkill = DesignSkillCatalog.materialDesign3Skill())
                    sanitizeProject(withSkill)
                }
            res.onSuccess { sessionStore.setActiveProjectId(it.id) }
            return res
        }
        return phone.request<ProjectDetailDto>(PhoneRequest.JoinProject(inviteCode))
            .map(::sanitizeProject)
            .onSuccess { sessionStore.setActiveProjectId(it.id) }
    }

    suspend fun fetchProjectDetail(id: Int): Result<ProjectDetailDto> {
        if (!isOffline()) {
            return unwrap { it.getProjectDetail(id) }.map { project ->
                val withSkill = if (project.pageSkill != null) project
                else project.copy(pageSkill = DesignSkillCatalog.materialDesign3Skill())
                sanitizeProject(withSkill)
            }
        }
        return phone.request<ProjectDetailDto>(PhoneRequest.FetchProjectDetail(id)).map(::sanitizeProject)
    }

    suspend fun patchProject(id: Int, req: PatchProjectRequest): Result<ProjectDetailDto> {
        if (!isOffline()) return unwrap { it.patchProject(id, req) }.map(::sanitizeProject)
        return phone.request<ProjectDetailDto>(PhoneRequest.PatchProject(id, req)).map(::sanitizeProject)
    }

    suspend fun addToMoodboard(projectId: Int, uiExampleId: Int, note: String = ""): Result<ProjectDetailDto> {
        if (!isOffline()) return unwrap { it.addToMoodboard(projectId, AddMoodboardRequest(uiExampleId, note)) }.map(::sanitizeProject)
        return phone.request<ProjectDetailDto>(PhoneRequest.AddToMoodboard(projectId, uiExampleId, note)).map(::sanitizeProject)
    }

    suspend fun removeFromMoodboard(projectId: Int, uiExampleId: Int): Result<ProjectDetailDto> {
        if (!isOffline()) return unwrap { it.removeFromMoodboard(projectId, uiExampleId) }.map(::sanitizeProject)
        return phone.request<ProjectDetailDto>(PhoneRequest.RemoveFromMoodboard(projectId, uiExampleId)).map(::sanitizeProject)
    }

    suspend fun createTask(projectId: Int, req: CreateTaskRequest): Result<ProjectDetailDto> {
        if (!isOffline()) return unwrap { it.createTask(projectId, req) }.map(::sanitizeProject)
        return phone.request<ProjectDetailDto>(PhoneRequest.CreateTask(projectId, req)).map(::sanitizeProject)
    }

    suspend fun patchTask(projectId: Int, taskId: Int, req: PatchTaskRequest): Result<ProjectDetailDto> {
        if (!isOffline()) return unwrap { it.patchTask(projectId, taskId, req) }.map(::sanitizeProject)
        return phone.request<ProjectDetailDto>(PhoneRequest.PatchTask(projectId, taskId, req)).map(::sanitizeProject)
    }

    suspend fun deleteTask(projectId: Int, taskId: Int): Result<ProjectDetailDto> {
        if (!isOffline()) return unwrap { it.deleteTask(projectId, taskId) }.map(::sanitizeProject)
        return phone.request<ProjectDetailDto>(PhoneRequest.DeleteTask(projectId, taskId)).map(::sanitizeProject)
    }

    suspend fun syncAgentWork(project: ProjectDetailDto, tasks: List<ProjectTaskDto>): Result<ProjectDetailDto> {
        val expected = project.tasks.filter { it.assigneeType == "AGENT" }
        if (!isOffline()) {
            return unwrap { it.syncAgentWork(project.id, AgentWorkRequest(expected = expected, tasks = tasks)) }
                .map(::sanitizeProject)
        }
        return phone.request<ProjectDetailDto>(
            PhoneRequest.SyncAgentWork(project.id, expected, tasks),
        ).map(::sanitizeProject)
    }

    suspend fun optimizeAgentWork(prompt: String): Result<String> {
        return phone.request<String>(PhoneRequest.OptimizeAgentWork(prompt))
    }

    suspend fun aiPlanTasks(projectId: Int, replace: Boolean = false): Result<AiPlanResponseDto> {
        if (!isOffline()) {
            return unwrap { it.aiPlanTasks(projectId, AiPlanRequest(replace)) }
                .map { response -> response.copy(project = sanitizeProject(response.project)) }
        }
        return phone.request<AiPlanResponseDto>(PhoneRequest.AiPlanTasks(projectId, replace))
            .map { response -> response.copy(project = sanitizeProject(response.project)) }
    }

    suspend fun exportProject(projectId: Int, type: String): Result<ExportResponseDto> {
        if (!isOffline()) return unwrap { it.exportProject(projectId, type) }
        return phone.request<ExportResponseDto>(PhoneRequest.ExportProject(projectId, type))
    }

    suspend fun fetchPalettes(source: String?, query: String?): Result<List<ColorPaletteDto>> {
        if (!isOffline()) return unwrap { it.getPalettes(source, query) }
        return phone.request<List<ColorPaletteDto>>(PhoneRequest.FetchPalettes(source, query))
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
        if (!isOffline()) {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return Result.failure(IllegalStateException("无法读取所选图片"))
            val mime = context.contentResolver.getType(uri) ?: "image/png"
            val ext = when {
                mime.contains("jpeg") || mime.contains("jpg") -> "jpg"
                mime.contains("webp") -> "webp"
                else -> "png"
            }
            val imagePart = MultipartBody.Part.createFormData(
                "image",
                "palette_${System.currentTimeMillis()}.$ext",
                bytes.toRequestBody(mime.toMediaType()),
            )
            val textType = "text/plain".toMediaType()
            val colorsJson = json.encodeToString(ListSerializer(serializer<String>()), colors)
            val ratiosJson = json.encodeToString(ListSerializer(serializer<Int>()), ratios)
            return unwrap {
                it.uploadPalette(
                    image = imagePart,
                    name = name.toRequestBody(textType),
                    subtitle = subtitle.toRequestBody(textType),
                    sourceCategory = sourceCategory.toRequestBody(textType),
                    artistOrHero = artistOrHero.toRequestBody(textType),
                    artworkTitle = name.toRequestBody(textType),
                    colorsJson = colorsJson.toRequestBody(textType),
                    ratiosJson = ratiosJson.toRequestBody(textType),
                )
            }
        }
        return phone.request<ColorPaletteDto>(PhoneRequest.UploadCustomPalette(uri.toString(), name, subtitle, sourceCategory, artistOrHero, colors, ratios))
    }

    suspend fun fetchLayouts(platform: String?): Result<List<LayoutTemplateDto>> {
        if (!isOffline()) {
            return unwrap { it.getLayouts(platform) }.map { sanitizeLayouts(it, platform) }
        }
        return phone.request<List<LayoutTemplateDto>>(PhoneRequest.FetchLayouts(platform))
            .map { sanitizeLayouts(it, platform) }
    }

    suspend fun fetchSkills(platform: String?, query: String?): Result<List<PageSkillDto>> {
        if (!isOffline()) return unwrap { it.getSkills(platform, query) }
        return phone.request<List<PageSkillDto>>(PhoneRequest.FetchSkills(platform, query))
    }

    suspend fun createSkill(req: CreatePageSkillRequest): Result<PageSkillDto> {
        if (!isOffline()) return unwrap { it.createSkill(req) }
        return phone.request<PageSkillDto>(PhoneRequest.CreateSkill(req))
    }

    suspend fun testAiConnection(
        baseUrl: String,
        apiKey: String,
        model: String,
    ): Result<AiTestResponseDto> {
        if (!isOffline()) {
            return unwrap { it.testAiConnection(AiTestRequest(baseUrl.trim(), apiKey.trim(), model.trim())) }
        }
        return phone.request<AiTestResponseDto>(PhoneRequest.TestAiConnection(baseUrl, apiKey, model))
    }
}
