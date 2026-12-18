package com.linggou.app.core.network

import kotlinx.serialization.Serializable

@Serializable
data class ApiEnvelope<T>(
    val code: Int,
    val message: String,
    val data: T? = null,
)

@Serializable
data class UserDto(
    val id: Int,
    val account: String,
    val nickname: String,
    val avatarColor: String = "#F25A1C",
    val uploadedCount: Int = 0,
    val projectCount: Int = 0,
)

@Serializable
data class AuthResponseDto(
    val token: String,
    val user: UserDto,
)

@Serializable
data class LoginRequest(
    val account: String,
    val password: String,
)

@Serializable
data class RegisterRequest(
    val account: String,
    val password: String,
    val nickname: String,
)

@Serializable
data class UiExampleDto(
    val id: Int,
    val title: String,
    val platform: String,
    val category: String,
    val techStack: String,
    val difficulty: Int,
    val coverImageUrl: String,
    val aspectRatio: Float,
    val palette: List<String> = emptyList(),
    val sourceType: String = "CURATED",
    val screenCount: Int = 1,
)

@Serializable
data class UiScreenDto(
    val id: Int,
    val exampleId: Int,
    val imageUrl: String,
    val caption: String,
    val sortOrder: Int = 0,
)

@Serializable
data class AiBreakdownDto(
    val layoutSkeleton: String,
    val recommendedComponents: List<String> = emptyList(),
    val courseAdaptation: String,
    val extractedPalette: List<String> = emptyList(),
)

@Serializable
data class UploaderDto(
    val id: Int,
    val nickname: String,
)

@Serializable
data class UiExampleDetailDto(
    val id: Int,
    val title: String,
    val platform: String,
    val category: String,
    val techStack: String,
    val difficulty: Int,
    val coverImageUrl: String,
    val aspectRatio: Float,
    val palette: List<String> = emptyList(),
    val aiBreakdown: AiBreakdownDto? = null,
    val sourceType: String = "CURATED",
    val uploader: UploaderDto? = null,
    val screens: List<UiScreenDto> = emptyList(),
)

@Serializable
data class AiAnalyzeResponseDto(
    val mode: String,
    val aiBreakdown: AiBreakdownDto,
)

@Serializable
data class ProjectThemeDto(
    val id: Int,
    val title: String,
    val subtitle: String,
    val platform: String,
    val durationTag: String,
    val badge: String,
    val difficulty: Int,
    val isAntiCliche: Boolean = true,
    val highlights: List<String> = emptyList(),
    val pitfalls: String = "",
    val previewImages: List<String> = emptyList(),
)

@Serializable
data class AiRemixRequest(
    val baseThemeId: Int? = null,
    val platform: String = "ANDROID",
    val durationTag: String = "COURSE_2W",
    val keywords: String = "",
    val alternate: Boolean = false,
)

@Serializable
data class AiThemeProposalDto(
    val title: String,
    val subtitle: String,
    val platform: String,
    val durationTag: String,
    val highlights: List<String> = emptyList(),
    val pitfalls: String = "",
    val comparison: String = "",
)

@Serializable
data class AiRemixResponseDto(
    val mode: String,
    val proposals: List<AiThemeProposalDto> = emptyList(),
)

@Serializable
data class ProjectSummaryDto(
    val id: Int,
    val name: String,
    val platform: String,
    val durationTag: String,
    val collabMode: String,
    val inviteCode: String,
    val progress: Int,
    val taskCount: Int,
    val doneCount: Int,
    val memberCount: Int,
    val moodboardCount: Int,
)

@Serializable
data class ProjectMemberDto(
    val userId: Int,
    val nickname: String,
    val account: String,
    val avatarColor: String = "#F25A1C",
    val role: String = "MEMBER",
)

@Serializable
data class MoodboardItemDto(
    val id: Int,
    val uiExampleId: Int,
    val title: String,
    val techStack: String,
    val coverImageUrl: String,
    val palette: List<String> = emptyList(),
    val note: String = "",
    val addedBy: String = "",
)

@Serializable
data class ProjectTaskDto(
    val id: Int,
    val title: String,
    val priority: String = "MVP",
    val isDone: Boolean = false,
    val assigneeType: String = "AGENT",
    val assigneeUserId: Int? = null,
    val assigneeLabel: String = "UI Agent",
    val agentBrief: String? = null,
    val dependsOnTaskId: Int? = null,
    val sortOrder: Int = 0,
)

@Serializable
data class ColorPaletteDto(
    val id: Int,
    val name: String,
    val subtitle: String,
    val sourceCategory: String,
    val artistOrHero: String,
    val artworkTitle: String,
    val coverImageUrl: String,
    val colors: List<String> = emptyList(),
    val ratios: List<Int> = emptyList(),
    val moodTags: List<String> = emptyList(),
)

@Serializable
data class LayoutTemplateDto(
    val id: Int,
    val name: String,
    val platform: String,
    val structureCode: String,
    val summary: String,
    val bestFor: String,
    val difficulty: Int = 2,
    val recommendedComponents: List<String> = emptyList(),
)

@Serializable
data class PageSkillDto(
    val id: Int,
    val slug: String,
    val name: String,
    val platform: String = "WEB",
    val sourceRef: String = "外部站点",
    val sourceBadge: String = "社区精选",
    val targetUrl: String = "",
    val installCmd: String = "",
    val isFeatured: Boolean = false,
    val summary: String = "",
    val triggers: List<String> = emptyList(),
    val rules: List<String> = emptyList(),
    val antiPatterns: List<String> = emptyList(),
    val skillMarkdown: String = "",
    val isCustom: Boolean = false,
)

@Serializable
data class CreatePageSkillRequest(
    val name: String,
    val platform: String = "WEB",
    val sourceRef: String = "自定义投稿",
    val sourceBadge: String = "自建收录",
    val targetUrl: String,
    val installCmd: String = "",
    val summary: String = "",
    val triggers: List<String> = emptyList(),
    val rules: List<String> = emptyList(),
    val antiPatterns: List<String> = emptyList(),
    val skillMarkdown: String = "",
)

@Serializable
data class AiDistillSkillResponseDto(
    val mode: String,
    val skill: PageSkillDto,
)

@Serializable
data class ProjectDetailDto(
    val id: Int,
    val name: String,
    val description: String = "",
    val platform: String = "ANDROID",
    val durationTag: String = "COURSE_2W",
    val collabMode: String = "SOLO_AGENTS",
    val inviteCode: String = "",
    val ownerId: Int = 0,
    val themeId: Int? = null,
    val paletteName: String? = null,
    val layoutTemplate: LayoutTemplateDto? = null,
    val pageSkill: PageSkillDto? = null,
    val agentRoles: List<String> = emptyList(),
    val palette: List<String> = emptyList(),
    val progress: Int = 0,
    val members: List<ProjectMemberDto> = emptyList(),
    val moodboard: List<MoodboardItemDto> = emptyList(),
    val tasks: List<ProjectTaskDto> = emptyList(),
)

@Serializable
data class CreateProjectRequest(
    val name: String,
    val description: String = "",
    val platform: String = "ANDROID",
    val durationTag: String = "COURSE_2W",
    val collabMode: String = "SOLO_AGENTS",
    val themeId: Int? = null,
)

@Serializable
data class JoinProjectRequest(
    val inviteCode: String,
)

@Serializable
data class PatchProjectRequest(
    val name: String? = null,
    val collabMode: String? = null,
    val agentRoles: List<String>? = null,
    val palette: List<String>? = null,
    val paletteName: String? = null,
    val layoutTemplateId: Int? = null,
    val pageSkillId: Int? = null,
)

@Serializable
data class AddMoodboardRequest(
    val uiExampleId: Int,
    val note: String = "",
)

@Serializable
data class CreateTaskRequest(
    val title: String,
    val priority: String = "MVP",
    val assigneeType: String = "AGENT",
    val assigneeUserId: Int? = null,
    val assigneeLabel: String = "UI Agent",
    val agentBrief: String? = null,
)

@Serializable
data class PatchTaskRequest(
    val isDone: Boolean? = null,
    val title: String? = null,
    val assigneeType: String? = null,
    val assigneeLabel: String? = null,
    val agentBrief: String? = null,
)

@Serializable
data class AgentWorkRequest(
    val expected: List<ProjectTaskDto> = emptyList(),
    val tasks: List<ProjectTaskDto> = emptyList(),
)

@Serializable
data class AiPlanRequest(
    val replace: Boolean = false,
)

@Serializable
data class AiPlanResponseDto(
    val mode: String,
    val project: ProjectDetailDto,
)

@Serializable
data class ExportResponseDto(
    val type: String,
    val filename: String,
    val content: String,
)

@Serializable
data class AiTestRequest(
    val baseUrl: String,
    val apiKey: String,
    val model: String,
)

@Serializable
data class AiTestResponseDto(
    val ok: Boolean,
    val latencyMs: Int = 0,
    val models: List<String> = emptyList(),
    val message: String = "",
    val endpoint: String = "",
)
