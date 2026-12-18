package com.linggou.app.feature.project

/**
 * Resolves the effective visual style used by a blueprint.
 *
 * Material 3 / Material 3 Expressive uses its own theme tokens (static expressive
 * palette, sans-serif type scale, large rounded shapes and surface hierarchy).
 * Stringers iOS, custom skills and the original visual presets stay untouched.
 */
internal fun resolveEffectiveVisualStyle(
    style: VisualStylePreset,
    skill: VisualSkillProfile,
): VisualStylePreset {
    if (skill.kind != VisualSkillKind.MATERIAL_3) return style
    val spacing = resolveEffectiveSpacing(style, skill)
    val radius = resolveEffectiveRadius(style, skill)
    val navigationStyle = resolveEffectiveNavigationStyle(style, skill)
    val actionPlacement = resolveEffectiveActionPlacement(style, skill)
    return when (style.id) {
        VISUAL_STYLE_EDITORIAL_PAPER -> style.copy(
            summary = "单栏留白、暖色插图与选中色块",
            layoutName = "大圆角插图陈列 + 色调选中底板",
            composition = "以明亮浅蓝白为底、靛蓝为主调的 Material 3 Expressive 版式：单栏留白搭配暖色几何插图，选中项以色调底板托起，表面色阶分层组织内容",
            typographyDesc = "几何黑体醒目字阶（Display 30sp / Headline 24sp / Title 17sp），600–700 粗字重与舒展行高形成清晰层级",
            rhythmDesc = "舒展留白（${spacing.pageHorizontalDp}dp 页边距 / ${spacing.cardPaddingDp}dp 卡片内距 / ${spacing.itemGapDp}dp 条目间距），大圆角容器营造柔和节奏",
            actionPlacement = actionPlacement,
            navigationStyle = navigationStyle,
            colors = VisualColorTokens(
                background = "#F8F9FF",
                surface = "#FFFFFF",
                surfaceAlt = "#E7ECFF",
                textPrimary = "#151B2C",
                textSecondary = "#414A61",
                textMuted = "#5D657B",
                accent = "#3657B3",
                onAccent = "#FFFFFF",
                border = "#CAD3EE",
                success = "#1D6B4E",
                warning = "#8A5A00",
                error = "#B3261E",
                spinePalette = listOf("#8C2F1E", "#1F4B3E", "#243A59", "#9A6222"),
            ),
            typography = VisualTypographyTokens(
                fontFamily = "sans-serif",
                fontKind = VisualFontKind.SANS,
                displaySp = 30,
                headlineSp = 24,
                titleSp = 17,
                bodySp = 14,
                captionSp = 12,
                lineHeightRatio = 1.5,
            ),
            spacing = spacing,
            radius = radius,
        )

        VISUAL_STYLE_CALM_UTILITY -> style.copy(
            summary = "薄荷青绿清爽表面与大圆角操作",
            layoutName = "分段切换 + 紧凑列表 + 底部大圆角主按钮",
            composition = "以薄荷青绿为强调色的 Material 3 Expressive 高效布局：紧凑列表行配大圆角容器，选中行使用色调选中底板，表面色阶清晰易扫读",
            typographyDesc = "无装饰黑体清晰字阶（Display 28sp / Headline 22sp / Title 16sp），字重对比明确、条目与状态对齐易读",
            rhythmDesc = "紧凑均衡（${spacing.pageHorizontalDp}dp 页边距 / ${spacing.cardPaddingDp}dp 卡片内距 / ${spacing.itemGapDp}dp 条目间距），单屏信息高效",
            actionPlacement = actionPlacement,
            navigationStyle = navigationStyle,
            colors = VisualColorTokens(
                background = "#F3FBF7",
                surface = "#FFFFFF",
                surfaceAlt = "#D5F2E6",
                textPrimary = "#11201B",
                textSecondary = "#3D5149",
                textMuted = "#5C7067",
                accent = "#006B5A",
                onAccent = "#FFFFFF",
                border = "#BFE3D5",
                success = "#1A6B4A",
                warning = "#8A5A00",
                error = "#B3261E",
                spinePalette = listOf("#1B56B5", "#1C6E5B", "#3A4E6C", "#7A4F2B"),
            ),
            typography = VisualTypographyTokens(
                fontFamily = "sans-serif",
                fontKind = VisualFontKind.SANS,
                displaySp = 28,
                headlineSp = 22,
                titleSp = 16,
                bodySp = 14,
                captionSp = 12,
                lineHeightRatio = 1.45,
            ),
            spacing = spacing,
            radius = radius,
        )

        VISUAL_STYLE_OBSIDIAN_FOCUS -> style.copy(
            summary = "深蓝紫聚焦舞台与清晰表面层次",
            layoutName = "大视觉聚焦舞台 + 大圆角主操作",
            composition = "深蓝紫底色的 Material 3 Expressive 聚焦舞台：当前主对象以暖色大插图与粗体大字突出，色调表面分层组织内容，次要项沉降到底部",
            typographyDesc = "黑体高对比大字阶（Display 32sp / Headline 24sp / Title 17sp），暗光下 700 字重标题与 1.45 行高保持清晰",
            rhythmDesc = "大圆角分层（${radius.cardDp}dp 卡片）与 ${spacing.pageHorizontalDp}dp 页边距，聚焦单一核心流",
            actionPlacement = actionPlacement,
            navigationStyle = navigationStyle,
            colors = VisualColorTokens(
                background = "#0E1024",
                surface = "#171A33",
                surfaceAlt = "#232746",
                textPrimary = "#F3F2FF",
                textSecondary = "#BFC2E0",
                textMuted = "#9296BE",
                accent = "#B0BCFF",
                onAccent = "#162057",
                border = "#343A63",
                success = "#6ED8B4",
                warning = "#F2C66D",
                error = "#FFB4AB",
                spinePalette = listOf("#1D6B5A", "#2C4D7E", "#8A4636", "#584478"),
            ),
            typography = VisualTypographyTokens(
                fontFamily = "sans-serif",
                fontKind = VisualFontKind.SANS,
                displaySp = 32,
                headlineSp = 24,
                titleSp = 17,
                bodySp = 15,
                captionSp = 12,
                lineHeightRatio = 1.45,
            ),
            spacing = spacing,
            radius = radius,
        )

        else -> style
    }
}
