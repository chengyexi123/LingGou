package com.linggou.app.core.network

import okhttp3.MultipartBody
import okhttp3.RequestBody
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query

interface LingGouApi {
    @POST("api/v1/auth/register")
    suspend fun register(@Body body: RegisterRequest): ApiEnvelope<AuthResponseDto>

    @POST("api/v1/auth/login")
    suspend fun login(@Body body: LoginRequest): ApiEnvelope<AuthResponseDto>

    @GET("api/v1/auth/me")
    suspend fun me(): ApiEnvelope<UserDto>

    @GET("api/v1/gallery")
    suspend fun getGallery(
        @Query("platform") platform: String? = null,
        @Query("category") category: String? = null,
        @Query("q") query: String? = null,
    ): ApiEnvelope<List<UiExampleDto>>

    @GET("api/v1/gallery/{id}")
    suspend fun getExampleDetail(@Path("id") id: Int): ApiEnvelope<UiExampleDetailDto>

    @Multipart
    @POST("api/v1/gallery/upload")
    suspend fun uploadExample(
        @Part image: MultipartBody.Part,
        @Part("title") title: RequestBody,
        @Part("platform") platform: RequestBody,
        @Part("category") category: RequestBody,
        @Part("techStack") techStack: RequestBody,
    ): ApiEnvelope<UiExampleDto>

    @POST("api/v1/gallery/{id}/ai-analyze")
    suspend fun aiAnalyzeExample(@Path("id") id: Int): ApiEnvelope<AiAnalyzeResponseDto>

    @POST("api/v1/gallery/{id}/ai-skill")
    suspend fun aiDistillExampleSkill(@Path("id") id: Int): ApiEnvelope<AiDistillSkillResponseDto>

    @GET("api/v1/themes")
    suspend fun getThemes(
        @Query("duration") duration: String? = null,
        @Query("platform") platform: String? = null,
        @Query("antiCliche") antiCliche: Boolean = true,
    ): ApiEnvelope<List<ProjectThemeDto>>

    @POST("api/v1/themes/ai-remix")
    suspend fun aiRemixThemes(@Body body: AiRemixRequest): ApiEnvelope<AiRemixResponseDto>

    @GET("api/v1/projects")
    suspend fun getProjects(): ApiEnvelope<List<ProjectSummaryDto>>

    @POST("api/v1/projects")
    suspend fun createProject(@Body body: CreateProjectRequest): ApiEnvelope<ProjectDetailDto>

    @POST("api/v1/projects/join")
    suspend fun joinProject(@Body body: JoinProjectRequest): ApiEnvelope<ProjectDetailDto>

    @GET("api/v1/projects/{id}")
    suspend fun getProjectDetail(@Path("id") id: Int): ApiEnvelope<ProjectDetailDto>

    @PATCH("api/v1/projects/{id}")
    suspend fun patchProject(
        @Path("id") id: Int,
        @Body body: PatchProjectRequest,
    ): ApiEnvelope<ProjectDetailDto>

    @POST("api/v1/projects/{id}/moodboard")
    suspend fun addToMoodboard(
        @Path("id") projectId: Int,
        @Body body: AddMoodboardRequest,
    ): ApiEnvelope<ProjectDetailDto>

    @DELETE("api/v1/projects/{id}/moodboard/{uiExampleId}")
    suspend fun removeFromMoodboard(
        @Path("id") projectId: Int,
        @Path("uiExampleId") uiExampleId: Int,
    ): ApiEnvelope<ProjectDetailDto>

    @POST("api/v1/projects/{id}/tasks")
    suspend fun createTask(
        @Path("id") projectId: Int,
        @Body body: CreateTaskRequest,
    ): ApiEnvelope<ProjectDetailDto>

    @PATCH("api/v1/projects/{id}/tasks/{taskId}")
    suspend fun patchTask(
        @Path("id") projectId: Int,
        @Path("taskId") taskId: Int,
        @Body body: PatchTaskRequest,
    ): ApiEnvelope<ProjectDetailDto>

    @DELETE("api/v1/projects/{id}/tasks/{taskId}")
    suspend fun deleteTask(
        @Path("id") projectId: Int,
        @Path("taskId") taskId: Int,
    ): ApiEnvelope<ProjectDetailDto>

    @POST("api/v1/projects/{id}/agent-work")
    suspend fun syncAgentWork(
        @Path("id") projectId: Int,
        @Body body: AgentWorkRequest,
    ): ApiEnvelope<ProjectDetailDto>

    @POST("api/v1/projects/{id}/ai-plan")
    suspend fun aiPlanTasks(
        @Path("id") projectId: Int,
        @Body body: AiPlanRequest,
    ): ApiEnvelope<AiPlanResponseDto>

    @GET("api/v1/projects/{id}/export")
    suspend fun exportProject(
        @Path("id") projectId: Int,
        @Query("type") type: String,
    ): ApiEnvelope<ExportResponseDto>

    @GET("api/v1/inspiration/palettes")
    suspend fun getPalettes(
        @Query("source") source: String? = null,
        @Query("q") query: String? = null,
    ): ApiEnvelope<List<ColorPaletteDto>>

    @Multipart
    @POST("api/v1/inspiration/palettes/upload")
    suspend fun uploadPalette(
        @Part image: MultipartBody.Part,
        @Part("name") name: RequestBody,
        @Part("subtitle") subtitle: RequestBody,
        @Part("sourceCategory") sourceCategory: RequestBody,
        @Part("artistOrHero") artistOrHero: RequestBody,
        @Part("artworkTitle") artworkTitle: RequestBody,
        @Part("colorsJson") colorsJson: RequestBody,
        @Part("ratiosJson") ratiosJson: RequestBody,
    ): ApiEnvelope<ColorPaletteDto>

    @GET("api/v1/inspiration/layouts")
    suspend fun getLayouts(
        @Query("platform") platform: String? = null,
    ): ApiEnvelope<List<LayoutTemplateDto>>

    @GET("api/v1/inspiration/skills")
    suspend fun getSkills(
        @Query("platform") platform: String? = null,
        @Query("q") query: String? = null,
    ): ApiEnvelope<List<PageSkillDto>>

    @POST("api/v1/inspiration/skills")
    suspend fun createSkill(@Body body: CreatePageSkillRequest): ApiEnvelope<PageSkillDto>

    @POST("api/v1/ai/test")
    suspend fun testAiConnection(@Body body: AiTestRequest): ApiEnvelope<AiTestResponseDto>
}
