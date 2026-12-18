package com.linggou.app.feature.project

import com.linggou.app.core.local.DesignSkillCatalog
import com.linggou.app.core.network.PageSkillDto
import com.linggou.app.core.network.ProjectDetailDto

internal sealed interface DynamicDraftPhase {
    data object Idle : DynamicDraftPhase
    data class Loading(val modelLabel: String) : DynamicDraftPhase
}

private val DYNAMIC_DRAFT_MOBILE_PLATFORMS = setOf(
    "ANDROID",
    "IOS",
    "IPHONE",
    "IPAD",
    "MOBILE",
    "HARMONY",
    "HARMONYOS",
    "APP",
)

internal const val DYNAMIC_DRAFT_LAYOUT_AI_ARRANGED = "由 AI 安排"
internal const val DYNAMIC_DRAFT_MIN_ZOOM = 1f
internal const val DYNAMIC_DRAFT_ZOOM_STEP = 0.5f
private const val DYNAMIC_DRAFT_SKILL_SUMMARY_MAX_CHARS = 100

/**
 * 设计稿 SVG 的宽高比：移动端为 390x780，其余（含 Web、桌面与 JAVA 等）为 1200x800。
 * 与 DynamicSvgRenderer 的 dynIsMobilePlatform 判定及 renderDynamicSvg 输出的 viewBox 保持一致。
 */
internal fun dynamicDraftAspectRatio(platform: String): Float {
    val normalized = platform.trim().uppercase()
    return if (normalized in DYNAMIC_DRAFT_MOBILE_PLATFORMS) {
        390f / 780f
    } else {
        1200f / 800f
    }
}

internal fun dynamicDraftMaxZoom(platform: String): Float {
    val normalized = platform.trim().uppercase()
    return if (normalized in DYNAMIC_DRAFT_MOBILE_PLATFORMS) 3f else 4f
}

internal fun dynamicDraftNextZoom(
    current: Float,
    zoomIn: Boolean,
    maxZoom: Float,
): Float {
    val safeMax = maxZoom.coerceAtLeast(DYNAMIC_DRAFT_MIN_ZOOM)
    val safeCurrent = current.coerceIn(DYNAMIC_DRAFT_MIN_ZOOM, safeMax)
    return if (zoomIn) {
        (safeCurrent + DYNAMIC_DRAFT_ZOOM_STEP).coerceAtMost(safeMax)
    } else {
        (safeCurrent - DYNAMIC_DRAFT_ZOOM_STEP).coerceAtLeast(DYNAMIC_DRAFT_MIN_ZOOM)
    }
}

internal data class DynamicDraftFitSize(
    val widthPx: Float,
    val heightPx: Float,
)

internal fun dynamicDraftFitSize(
    viewportWidthPx: Int,
    viewportHeightPx: Int,
    aspectRatio: Float,
): DynamicDraftFitSize {
    if (viewportWidthPx <= 0 || viewportHeightPx <= 0 || aspectRatio <= 0f) {
        return DynamicDraftFitSize(0f, 0f)
    }
    val viewportAspect = viewportWidthPx.toFloat() / viewportHeightPx.toFloat()
    return if (viewportAspect > aspectRatio) {
        val height = viewportHeightPx.toFloat()
        DynamicDraftFitSize(widthPx = height * aspectRatio, heightPx = height)
    } else {
        val width = viewportWidthPx.toFloat()
        DynamicDraftFitSize(widthPx = width, heightPx = width / aspectRatio)
    }
}

internal fun clampDynamicDraftOffset(
    offsetX: Float,
    offsetY: Float,
    scale: Float,
    fitWidthPx: Float,
    fitHeightPx: Float,
    viewportWidthPx: Float,
    viewportHeightPx: Float,
): Pair<Float, Float> {
    val maxX = ((fitWidthPx * scale - viewportWidthPx) / 2f).coerceAtLeast(0f)
    val maxY = ((fitHeightPx * scale - viewportHeightPx) / 2f).coerceAtLeast(0f)
    return offsetX.coerceIn(-maxX, maxX) to offsetY.coerceIn(-maxY, maxY)
}

internal fun dynamicDraftLayoutDisplay(project: ProjectDetailDto): String =
    project.layoutTemplate?.name?.trim()?.takeIf { it.isNotEmpty() }
        ?: DYNAMIC_DRAFT_LAYOUT_AI_ARRANGED

internal fun dynamicDraftOriginalPalette(palette: List<String>): List<String> =
    palette.asSequence()
        .mapNotNull { raw -> dynParseHex(raw)?.let(::dynHex) }
        .distinct()
        .toList()

internal fun dynamicDraftPaletteFallbackText(presetName: String?): String {
    val clean = presetName?.trim().orEmpty()
    return if (clean.isNotEmpty()) {
        "未指定原色，沿用预设「$clean」配色"
    } else {
        "未指定原色，沿用项目原方案配色"
    }
}

internal fun dynamicDraftSkillRuleSummary(pageSkill: PageSkillDto?): String {
    val meta = resolveDesignSkillPreviewMeta(pageSkill)
    val profile = resolveVisualSkillProfile(pageSkill)
    val sourceSkill = pageSkill ?: DesignSkillCatalog.materialDesign3Skill()
    val detail = buildList {
        if (profile.customSummary.isNotBlank()) add(profile.customSummary)
        sourceSkill.rules.asSequence()
            .map(::cleanDesignLine)
            .filter { it.isNotEmpty() }
            .take(2)
            .forEach { add(it) }
    }.distinct().joinToString("；")
    val base = meta.effect.trim()
    val combined = when {
        base.isBlank() -> detail
        detail.isBlank() -> base
        else -> "$base $detail"
    }.trim()
    if (combined.isEmpty()) return "内置默认组件与交互约束"
    return if (combined.length <= DYNAMIC_DRAFT_SKILL_SUMMARY_MAX_CHARS) {
        combined
    } else {
        combined.take(DYNAMIC_DRAFT_SKILL_SUMMARY_MAX_CHARS - 1).trimEnd() + "…"
    }
}

internal fun dynamicDraftLayoutDisplayName(layout: String): String = when (layout.trim().lowercase()) {
    "grid" -> "网格"
    "feed" -> "信息流"
    "sidebar" -> "侧栏"
    "split" -> "分栏"
    "detail" -> "详情"
    "center" -> "居中"
    else -> layout.trim().ifBlank { DYNAMIC_DRAFT_LAYOUT_AI_ARRANGED }
}

internal fun describeDynamicDraftDisclosure(
    planCtx: AgentPackPlanContext,
    skillMeta: DesignSkillPreviewMeta,
    styleName: String,
    layoutName: String,
): String {
    val featureHint = if (planCtx.features.isNotEmpty()) {
        "首版功能 ${planCtx.features.size} 项名称"
    } else {
        "首版功能"
    }
    val safeStyle = styleName.trim().ifBlank { "当前视觉预设" }
    val safeLayout = layoutName.trim().ifBlank { DYNAMIC_DRAFT_LAYOUT_AI_ARRANGED }
    return "项目名「${planCtx.projectName}」、项目摘要、平台、工期、$featureHint、" +
        "实际 Skill「${skillMeta.name}」的规则摘要、视觉预设「$safeStyle」、布局「$safeLayout」、" +
        "项目色板名与原始色值；API Key 仅用于认证，不写入提示词。"
}

internal fun resolveDynamicDraftFailureNotice(
    detail: String,
    hasPreviousDraft: Boolean,
): String {
    val kept = if (hasPreviousDraft) "已保留上次有效 AI 稿" else "已保留当前本地风格示意"
    val cleanDetail = detail
        .lineSequence()
        .map { it.trim() }
        .firstOrNull { it.isNotBlank() }
        .orEmpty()
        .take(48)
    return if (cleanDetail.isNotBlank()) {
        "AI 生成失败：$cleanDetail。$kept，可重新生成或回到本地稿。"
    } else {
        "AI 生成失败，$kept，可重新生成或回到本地稿。"
    }
}
