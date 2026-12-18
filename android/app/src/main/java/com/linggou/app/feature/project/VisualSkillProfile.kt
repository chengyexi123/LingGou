package com.linggou.app.feature.project

import com.linggou.app.core.local.DesignSkillCatalog
import com.linggou.app.core.network.PageSkillDto

internal enum class VisualSkillKind(
    val tokenId: String,
    val label: String,
) {
    MATERIAL_3(DesignSkillCatalog.MATERIAL_3_SLUG, "内置 Material 3"),
    STRINGERS_IOS(DesignSkillCatalog.STRINGERS_IOS_SLUG, "内置 Stringers iOS"),
    CUSTOM("custom", "自定义文字规范"),
}

internal enum class VisualNavigationChrome(
    val tokenId: String,
    val label: String,
) {
    M3_BOTTOM_INDICATOR_BAR("m3-bottom-indicator-bar", "底部 Material 3 活动指示器标签栏"),
    IOS_FLOATING_GLASS_SEGMENT("ios-floating-glass-segment", "顶部浮动半透明液态玻璃分段胶囊导航"),
    PRESET_NATIVE("preset-native", "沿用预设原生导航"),
}

internal enum class VisualButtonChrome(
    val tokenId: String,
    val label: String,
) {
    M3_FILLED_ROUNDED_RECT("m3-filled-rounded-rect", "Material 3 大圆角实心按钮"),
    IOS_GLASS_CAPSULE("ios-glass-capsule", "iOS 悬浮高对比液态玻璃胶囊按钮"),
    PRESET_NATIVE("preset-native", "沿用预设原生主按钮"),
}

internal enum class VisualInputChrome(
    val tokenId: String,
    val label: String,
) {
    M3_OUTLINED_FIELD("m3-outlined-field", "Material 3 描边浮动标签输入框"),
    IOS_FROSTED_INSET_FIELD("ios-frosted-inset-field", "iOS 半透明玻璃柔和圆角输入框"),
    PRESET_NATIVE("preset-native", "沿用预设原生输入框"),
}

internal enum class VisualSurfaceTreatment(
    val tokenId: String,
    val label: String,
) {
    M3_TONAL_SURFACE("m3-tonal-surface", "Material 3 实体色调表面、色调选中底板与清晰描边层级"),
    IOS_LIQUID_GLASS_CHROME("ios-liquid-glass-chrome", "iOS 浮层液态玻璃高光层次与实体正文留白"),
    PRESET_NATIVE("preset-native", "沿用预设实体表面层级"),
}

internal data class VisualSkillProfile(
    val kind: VisualSkillKind,
    val slug: String,
    val displayName: String,
    val isBuiltIn: Boolean,
    val isDefaultFallback: Boolean,
    val navigationChrome: VisualNavigationChrome,
    val buttonChrome: VisualButtonChrome,
    val inputChrome: VisualInputChrome,
    val surfaceTreatment: VisualSurfaceTreatment,
    val componentSummary: String,
    val customSummary: String = "",
    val customRules: List<String> = emptyList(),
    val customAntiPatterns: List<String> = emptyList(),
)

internal fun resolveVisualSkillProfile(pageSkill: PageSkillDto?): VisualSkillProfile {
    if (pageSkill == null) {
        return builtInMaterial3Profile(
            displayName = "Google Material Design 3",
            isDefaultFallback = true,
        )
    }
    if (!pageSkill.isCustom) {
        val normalizedSlug = pageSkill.slug.trim()
        if (normalizedSlug.equals(DesignSkillCatalog.MATERIAL_3_SLUG, ignoreCase = true)) {
            return builtInMaterial3Profile(
                displayName = cleanDesignLine(pageSkill.name).ifBlank { "Google Material Design 3" },
                isDefaultFallback = false,
            )
        }
        if (normalizedSlug.equals(DesignSkillCatalog.STRINGERS_IOS_SLUG, ignoreCase = true)) {
            return builtInStringersIosProfile(
                displayName = cleanDesignLine(pageSkill.name).ifBlank { "Stringers · iOS 液态玻璃" },
            )
        }
    }
    val safeName = cleanDesignLine(pageSkill.name).ifBlank { "自定义设计规范" }
    val safeSlug = cleanDesignLine(pageSkill.slug).ifBlank { "custom-skill" }
    val safeSummary = cleanDesignLine(pageSkill.summary)
    val safeRules = pageSkill.rules.map(::cleanDesignLine).filter { it.isNotBlank() }.distinct().take(6)
    val safeAntiPatterns = pageSkill.antiPatterns.map(::cleanDesignLine).filter { it.isNotBlank() }.distinct().take(4)
    return VisualSkillProfile(
        kind = VisualSkillKind.CUSTOM,
        slug = safeSlug,
        displayName = safeName,
        isBuiltIn = false,
        isDefaultFallback = false,
        navigationChrome = VisualNavigationChrome.PRESET_NATIVE,
        buttonChrome = VisualButtonChrome.PRESET_NATIVE,
        inputChrome = VisualInputChrome.PRESET_NATIVE,
        surfaceTreatment = VisualSurfaceTreatment.PRESET_NATIVE,
        componentSummary = if (safeSummary.isNotBlank()) {
            "保留自定义文字规范（$safeSummary），不冒充内置组件外壳"
        } else {
            "保留自定义文字规范与反模式约束，沿用预设基础组件骨架"
        },
        customSummary = safeSummary,
        customRules = safeRules,
        customAntiPatterns = safeAntiPatterns,
    )
}

private fun builtInMaterial3Profile(
    displayName: String,
    isDefaultFallback: Boolean,
): VisualSkillProfile = VisualSkillProfile(
    kind = VisualSkillKind.MATERIAL_3,
    slug = DesignSkillCatalog.MATERIAL_3_SLUG,
    displayName = displayName,
    isBuiltIn = true,
    isDefaultFallback = isDefaultFallback,
    navigationChrome = VisualNavigationChrome.M3_BOTTOM_INDICATOR_BAR,
    buttonChrome = VisualButtonChrome.M3_FILLED_ROUNDED_RECT,
    inputChrome = VisualInputChrome.M3_OUTLINED_FIELD,
    surfaceTreatment = VisualSurfaceTreatment.M3_TONAL_SURFACE,
    componentSummary = "Material 3 Expressive 底部活动指示器标签栏、大圆角实心按钮、色调选中底板、描边浮动标签输入与实体色调表面层级（液态玻璃仅用于 iOS Skill）",
)

private fun builtInStringersIosProfile(
    displayName: String,
): VisualSkillProfile = VisualSkillProfile(
    kind = VisualSkillKind.STRINGERS_IOS,
    slug = DesignSkillCatalog.STRINGERS_IOS_SLUG,
    displayName = displayName,
    isBuiltIn = true,
    isDefaultFallback = false,
    navigationChrome = VisualNavigationChrome.IOS_FLOATING_GLASS_SEGMENT,
    buttonChrome = VisualButtonChrome.IOS_GLASS_CAPSULE,
    inputChrome = VisualInputChrome.IOS_FROSTED_INSET_FIELD,
    surfaceTreatment = VisualSurfaceTreatment.IOS_LIQUID_GLASS_CHROME,
    componentSummary = "浮动半透明玻璃分段胶囊导航、悬浮玻璃描边胶囊按钮、柔和玻璃内嵌输入与舒展大圆角留白",
)

internal fun resolveEffectiveSpacing(
    style: VisualStylePreset,
    skill: VisualSkillProfile,
): VisualSpacingTokens = when (skill.kind) {
    VisualSkillKind.MATERIAL_3 -> when (style.id) {
        VISUAL_STYLE_EDITORIAL_PAPER -> VisualSpacingTokens(
            pageHorizontalDp = 16,
            sectionGapDp = 16,
            itemGapDp = 10,
            cardPaddingDp = 14,
            minTouchTargetDp = 48,
        )

        VISUAL_STYLE_CALM_UTILITY -> VisualSpacingTokens(
            pageHorizontalDp = 16,
            sectionGapDp = 12,
            itemGapDp = 8,
            cardPaddingDp = 12,
            minTouchTargetDp = 48,
        )

        else -> VisualSpacingTokens(
            pageHorizontalDp = 16,
            sectionGapDp = 14,
            itemGapDp = 10,
            cardPaddingDp = 14,
            minTouchTargetDp = 48,
        )
    }

    VisualSkillKind.STRINGERS_IOS -> when (style.id) {
        VISUAL_STYLE_EDITORIAL_PAPER -> VisualSpacingTokens(
            pageHorizontalDp = 22,
            sectionGapDp = 20,
            itemGapDp = 14,
            cardPaddingDp = 18,
            minTouchTargetDp = 48,
        )

        VISUAL_STYLE_CALM_UTILITY -> VisualSpacingTokens(
            pageHorizontalDp = 20,
            sectionGapDp = 18,
            itemGapDp = 12,
            cardPaddingDp = 16,
            minTouchTargetDp = 48,
        )

        else -> VisualSpacingTokens(
            pageHorizontalDp = 20,
            sectionGapDp = 20,
            itemGapDp = 14,
            cardPaddingDp = 18,
            minTouchTargetDp = 48,
        )
    }

    VisualSkillKind.CUSTOM -> style.spacing
}

internal fun resolveEffectiveRadius(
    style: VisualStylePreset,
    skill: VisualSkillProfile,
): VisualRadiusTokens = when (skill.kind) {
    VisualSkillKind.MATERIAL_3 -> when (style.id) {
        VISUAL_STYLE_EDITORIAL_PAPER -> VisualRadiusTokens(
            cardDp = 20,
            buttonDp = 22,
            chipDp = 12,
            inputDp = 16,
        )

        VISUAL_STYLE_CALM_UTILITY -> VisualRadiusTokens(
            cardDp = 18,
            buttonDp = 20,
            chipDp = 12,
            inputDp = 14,
        )

        else -> VisualRadiusTokens(
            cardDp = 24,
            buttonDp = 24,
            chipDp = 14,
            inputDp = 16,
        )
    }

    VisualSkillKind.STRINGERS_IOS -> when (style.id) {
        VISUAL_STYLE_EDITORIAL_PAPER -> VisualRadiusTokens(
            cardDp = 22,
            buttonDp = 28,
            chipDp = 20,
            inputDp = 18,
        )

        VISUAL_STYLE_CALM_UTILITY -> VisualRadiusTokens(
            cardDp = 22,
            buttonDp = 28,
            chipDp = 20,
            inputDp = 18,
        )

        else -> VisualRadiusTokens(
            cardDp = 26,
            buttonDp = 28,
            chipDp = 22,
            inputDp = 20,
        )
    }

    VisualSkillKind.CUSTOM -> style.radius
}

internal fun resolveEffectiveNavigationStyle(
    style: VisualStylePreset,
    skill: VisualSkillProfile,
): String = when (skill.navigationChrome) {
    VisualNavigationChrome.M3_BOTTOM_INDICATOR_BAR ->
        "Material 3 Expressive 底部活动指示器标签栏（选中项带胶囊指示器与图标，顶部保留简洁标题栏）"

    VisualNavigationChrome.IOS_FLOATING_GLASS_SEGMENT ->
        "iOS 浮动半透明液态玻璃分段胶囊导航（带顶边高光与滑动玻璃选中胶囊，底部配轻盈手势条）"

    VisualNavigationChrome.PRESET_NATIVE -> style.navigationStyle
}

internal fun resolveEffectiveActionPlacement(
    style: VisualStylePreset,
    skill: VisualSkillProfile,
): String {
    val radius = resolveEffectiveRadius(style, skill)
    return when (skill.buttonChrome) {
        VisualButtonChrome.M3_FILLED_ROUNDED_RECT -> when (style.id) {
            VISUAL_STYLE_CALM_UTILITY ->
                "底部全宽 Material 3 大圆角实心按钮（${radius.buttonDp}dp 圆角），位于底部标签栏上方"

            else ->
                "内容区右下 Material 3 大圆角实心按钮（${radius.buttonDp}dp 圆角），位于底部标签栏上方"
        }

        VisualButtonChrome.IOS_GLASS_CAPSULE -> when (style.id) {
            VISUAL_STYLE_CALM_UTILITY ->
                "底部全宽 iOS 悬浮液态玻璃胶囊按钮（全圆角胶囊，带微亮高光描边）"

            else ->
                "内容区右下 iOS 悬浮液态玻璃胶囊按钮（全圆角胶囊，带微亮高光描边）"
        }

        VisualButtonChrome.PRESET_NATIVE -> style.actionPlacement
    }
}
