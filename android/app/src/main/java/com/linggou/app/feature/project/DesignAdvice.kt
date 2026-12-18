package com.linggou.app.feature.project

import com.linggou.app.core.local.DEFAULT_DEEPSEEK_MODEL
import com.linggou.app.core.local.DEFAULT_DEEPSEEK_PROVIDER
import com.linggou.app.core.local.DesignSkillCatalog
import com.linggou.app.core.local.SessionState
import com.linggou.app.core.network.PageSkillDto
import com.linggou.app.core.network.PlanAssistRequest
import com.linggou.app.core.network.PlanAssistResult
import com.linggou.app.core.network.ProjectDetailDto
import com.linggou.app.core.network.VISUAL_ADVICE_FIELD
import com.linggou.app.core.network.VisualAdvicePayload
import com.linggou.app.core.network.parseVisualAdvice

internal const val AI_SETTINGS_ENTRY_PATH = "我的 → 设置 → AI 大模型 API"

internal data class DesignSkillPreviewMeta(
    val name: String,
    val badge: String,
    val effect: String,
    val isBuiltIn: Boolean,
    val isDefaultFallback: Boolean,
)

internal sealed interface VisualAdviceUiState {
    data object Idle : VisualAdviceUiState
    data object Consent : VisualAdviceUiState
    data class Loading(val modelLabel: String) : VisualAdviceUiState
    data class Ready(
        val advice: VisualAdvicePayload,
        val preset: VisualStylePreset,
        val modelLabel: String,
    ) : VisualAdviceUiState

    data class Unavailable(val reason: String) : VisualAdviceUiState
}

internal fun resolveDesignSkillPreviewMeta(pageSkill: PageSkillDto?): DesignSkillPreviewMeta {
    val defaultMaterial = DesignSkillCatalog.materialDesign3Skill()
    if (pageSkill == null) {
        return DesignSkillPreviewMeta(
            name = defaultMaterial.name,
            badge = "默认 · Material 3",
            effect = "Material 3 Expressive · 色调分层，大圆角操作。",
            isBuiltIn = true,
            isDefaultFallback = true,
        )
    }
    if (DesignSkillCatalog.isDefaultDesignSkill(pageSkill)) {
        return DesignSkillPreviewMeta(
            name = pageSkill.name.trim().ifBlank { defaultMaterial.name },
            badge = "内置规范",
            effect = "Material 3 Expressive · 色调分层，大圆角操作。",
            isBuiltIn = true,
            isDefaultFallback = false,
        )
    }
    if (DesignSkillCatalog.isBuiltInDesignSkill(pageSkill)) {
        val defaultStringers = DesignSkillCatalog.stringersIosSkill()
        return DesignSkillPreviewMeta(
            name = pageSkill.name.trim().ifBlank { defaultStringers.name },
            badge = "内置规范",
            effect = "悬浮分段导航、半透明输入框和胶囊按钮。",
            isBuiltIn = true,
            isDefaultFallback = false,
        )
    }
    return DesignSkillPreviewMeta(
        name = pageSkill.name.trim().ifBlank { "自定义设计 Skill" },
        badge = "仅文字参考",
        effect = "非内置 Skill 仅作文字参考，不改变当前预览样式，导出时保留其规则。",
        isBuiltIn = false,
        isDefaultFallback = false,
    )
}

internal fun formatVisualAdviceModelLabel(session: SessionState): String {
    val provider = session.aiProvider.trim().ifBlank { DEFAULT_DEEPSEEK_PROVIDER }
    val model = session.aiModel.trim().ifBlank { DEFAULT_DEEPSEEK_MODEL }
    return "$provider · $model"
}

internal fun describeVisualAdviceDisclosure(
    planCtx: AgentPackPlanContext,
    skillMeta: DesignSkillPreviewMeta,
    modelLabel: String,
): String {
    val featureHint = if (planCtx.features.isNotEmpty()) {
        "首版功能（${planCtx.features.size}项）"
    } else {
        "首版功能"
    }
    return "将向 $modelLabel 发送项目名、摘要、平台、工期、$featureHint、Skill（${skillMeta.name}）与 3 套预设；API Key 仅用于认证，不写进提示词。"
}

internal fun buildVisualAdviceRequest(
    project: ProjectDetailDto,
    planCtx: AgentPackPlanContext,
    selectedStyleId: String,
    allowAi: Boolean,
): PlanAssistRequest {
    val skillMeta = resolveDesignSkillPreviewMeta(project.pageSkill)
    val summary = planCtx.briefSummary.ifBlank {
        planCtx.selectedProposalSubtitle.ifBlank { project.description }
    }
    val variant = VisualDesignPresets.all.indexOfFirst { it.id == selectedStyleId }.coerceAtLeast(0)
    return PlanAssistRequest(
        field = VISUAL_ADVICE_FIELD,
        name = planCtx.projectName,
        summary = summary,
        platform = project.platform,
        durationTag = project.durationTag,
        features = planCtx.features,
        alternatives = VisualDesignPresets.all.map { "${it.id}:${it.name}" },
        current = skillMeta.name,
        variant = variant,
        allowAi = allowAi,
    )
}

internal fun resolveVisualAdviceUiState(
    result: Result<PlanAssistResult>,
    modelLabel: String,
): VisualAdviceUiState {
    val data = result.getOrElse { err ->
        val message = err.message?.trim().orEmpty()
        return VisualAdviceUiState.Unavailable(
            reason = if (message.isNotEmpty()) {
                "请求 AI 失败：$message，已保留本地推荐。"
            } else {
                "请求 AI 失败，已保留本地推荐。"
            },
        )
    }
    if (!data.live) {
        val reason = data.text.trim().ifBlank {
            "未获得有效的 AI 设计建议，已保留本地推荐。"
        }
        return VisualAdviceUiState.Unavailable(reason = reason)
    }
    val advice = parseVisualAdvice(data.text)
        ?: return VisualAdviceUiState.Unavailable(
            reason = "未获得有效的 AI 设计建议（结果校验未通过），已保留本地推荐。",
        )
    val preset = findVisualStyle(advice.styleId)
        ?: return VisualAdviceUiState.Unavailable(
            reason = "未获得有效的 AI 设计建议（预设不存在），已保留本地推荐。",
        )
    return VisualAdviceUiState.Ready(
        advice = advice,
        preset = preset,
        modelLabel = modelLabel,
    )
}
