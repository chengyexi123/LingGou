package com.linggou.app.feature.project

import com.linggou.app.core.network.DynamicDraft
import com.linggou.app.core.network.DynamicPage
import com.linggou.app.core.network.LayoutTemplateDto
import com.linggou.app.core.network.ProjectDetailDto

internal const val PATH_DESIGN_DRAFT_JSON = "design/draft.json"

private const val DYNAMIC_PACK_PAGE_PREFIX = "design/page-"

internal const val DYNAMIC_PACK_NAV_TOKEN_WIDE_SIDEBAR = "wide-sidebar"
internal const val DYNAMIC_PACK_NAV_TOKEN_WIDE_TOP = "wide-top-nav"
internal const val DYNAMIC_PACK_NAV_PRECEDENCE =
    "当通用 Skill 示例文案与当前平台冲突时，以当前平台、用户选定布局与已导出 SVG 的实际绘制为准（当前平台用户选定布局与 SVG 优先）。"

private val DYNAMIC_PACK_MOBILE_PLATFORMS = setOf(
    "ANDROID",
    "IOS",
    "IPHONE",
    "IPAD",
    "MOBILE",
    "HARMONY",
    "HARMONYOS",
    "APP",
)

internal enum class DynamicPackNavigationPlacement(val id: String) {
    WIDE_SIDEBAR("wide-sidebar"),
    WIDE_TOP("wide-top-nav"),
    MOBILE_SKILL("mobile-skill"),
}

internal data class DynamicPackPageNavigation(
    val placement: DynamicPackNavigationPlacement,
    val token: String,
    val label: String,
    val style: String,
)

internal data class DynamicPackNavigation(
    val wide: Boolean,
    val placement: DynamicPackNavigationPlacement,
    val token: String,
    val label: String,
    val style: String,
    val precedence: String,
    val perPage: List<DynamicPackPageNavigation>,
) {
    val viewportId: String get() = if (wide) "wide" else "mobile"
    val placementId: String get() = placement.id
}

internal data class DynamicPackDesign(
    val draft: DynamicDraft,
    val blueprint: VisualDesignBlueprint,
    val featureTitles: List<String>,
    val palette: List<String>,
    val pageLayouts: List<String>,
    val platform: String = blueprint.platform,
    val layoutTemplate: LayoutTemplateDto? = null,
    val paletteName: String = "",
    val sourcePalette: List<String> = emptyList(),
)

internal fun dynamicPackFeatureId(index: Int): String =
    "F" + (index + 1).toString().padStart(2, '0')

internal fun dynamicPackPageSvgPath(pageIndex: Int): String =
    if (pageIndex <= 0) {
        PATH_DESIGN_PREVIEW_SVG
    } else {
        "$DYNAMIC_PACK_PAGE_PREFIX${(pageIndex + 1).toString().padStart(2, '0')}.svg"
    }

internal fun dynamicPackDesignPaths(pageCount: Int): List<String> = buildList {
    add(PATH_DESIGN_TOKENS)
    add(PATH_DESIGN_PAGES)
    add(PATH_DESIGN_UI_REVIEW)
    add(PATH_DESIGN_PREVIEW_SVG)
    for (index in 1 until pageCount.coerceAtLeast(1)) {
        add(dynamicPackPageSvgPath(index))
    }
    add(PATH_DESIGN_DRAFT_JSON)
}

internal fun isDynamicPackDesignPath(path: String, pageCount: Int): Boolean =
    path in dynamicPackDesignPaths(pageCount)

internal fun resolveDynamicPackDesign(
    project: ProjectDetailDto,
    features: List<String>,
    notes: PlanNotes,
    keywords: String = "",
): DynamicPackDesign? {
    if (notes.dynamicDraftJson.isBlank() || notes.dynamicDraftKey.isBlank()) return null
    val draft = matchingDynamicDraft(project, features, notes) ?: return null
    if (draft.pages.isEmpty()) return null
    val style = findVisualStyle(notes.visualStyleId) ?: return null

    val featureTitles = features.map { sanitizeDynamicPackInline(it) }
    val featureRefs = featureTitles.mapIndexed { index, title ->
        VisualFeatureRef(
            id = dynamicPackFeatureId(index),
            title = title.ifBlank { "功能 ${index + 1}" },
        )
    }
    val baseBlueprint = buildVisualDesignBlueprint(
        projectName = sanitizeDynamicPackInline(project.name).ifBlank { "未命名项目" },
        platform = project.platform,
        description = project.description,
        keywords = keywords,
        style = style,
        features = featureRefs,
        pageSkill = project.pageSkill,
    )
    val blueprint = adaptDynamicBlueprintPages(baseBlueprint, draft)
    val palette = dynamicDraftPalette(project, blueprint)
    val pageLayouts = draft.pages.map { page -> dynamicDraftLayout(project, page) }
    val selectedPalette = project.palette
        .map { sanitizeDynamicPackInline(it) }
        .filter { it.isNotEmpty() && dynParseHex(it) != null }
        .distinct()
    return DynamicPackDesign(
        draft = draft,
        blueprint = blueprint,
        featureTitles = featureTitles,
        palette = palette,
        pageLayouts = pageLayouts,
        platform = project.platform.trim(),
        layoutTemplate = project.layoutTemplate,
        paletteName = sanitizeDynamicPackInline(project.paletteName.orEmpty()),
        sourcePalette = selectedPalette,
    )
}

internal fun dynamicPackIsWidePlatform(rawPlatform: String): Boolean =
    rawPlatform.trim().uppercase() !in DYNAMIC_PACK_MOBILE_PLATFORMS

internal fun dynamicPackPageNavigation(
    design: DynamicPackDesign,
    pageIndex: Int,
): DynamicPackPageNavigation {
    val wide = dynamicPackIsWidePlatform(design.platform)
    val page = design.draft.pages.getOrNull(pageIndex)
    val layout = design.pageLayouts.getOrNull(pageIndex) ?: page?.layout.orEmpty()
    val skill = design.blueprint.skill
    if (!wide) {
        val token = skill.navigationChrome.tokenId
        val label = when (skill.navigationChrome) {
            VisualNavigationChrome.M3_BOTTOM_INDICATOR_BAR ->
                "底部 Material 3 活动指示器标签栏"
            VisualNavigationChrome.IOS_FLOATING_GLASS_SEGMENT ->
                "顶部浮动半透明液态玻璃分段胶囊导航"
            VisualNavigationChrome.PRESET_NATIVE ->
                "沿用预设原生导航（${sanitizeDynamicPackInline(design.blueprint.style.navigationStyle)}）"
        }
        return DynamicPackPageNavigation(
            placement = DynamicPackNavigationPlacement.MOBILE_SKILL,
            token = token,
            label = label,
            style = sanitizeDynamicPackInline(design.blueprint.effectiveNavigationStyle),
        )
    }
    if (layout == DYN_SVG_LAYOUT_SIDEBAR) {
        val style = when (skill.kind) {
            VisualSkillKind.MATERIAL_3 ->
                "宽屏桌面左侧侧栏导航（Material 3 左侧侧栏面板承载页签、当前页高亮与项目色板，顶栏仅保留品牌、项目名与当前页标题）"
            VisualSkillKind.STRINGERS_IOS ->
                "宽屏桌面左侧侧栏导航（iOS 液态玻璃侧栏面板承载页签与当前页高亮，顶栏仅保留品牌、项目名与当前页标题）"
            VisualSkillKind.CUSTOM ->
                "宽屏桌面左侧侧栏导航（左侧侧栏面板承载页签、当前页高亮与项目色板，顶栏仅保留品牌、项目名与当前页标题）"
        }
        return DynamicPackPageNavigation(
            placement = DynamicPackNavigationPlacement.WIDE_SIDEBAR,
            token = DYNAMIC_PACK_NAV_TOKEN_WIDE_SIDEBAR,
            label = "宽屏左侧侧栏导航",
            style = style,
        )
    }
    val style = when (skill.kind) {
        VisualSkillKind.MATERIAL_3 ->
            "宽屏顶部 Material 3 页签导航（顶栏承载页签与选中色调胶囊）"
        VisualSkillKind.STRINGERS_IOS ->
            "宽屏顶部 iOS 浮动液态玻璃分段胶囊导航（顶栏承载分段胶囊）"
        VisualSkillKind.CUSTOM ->
            "宽屏顶部预设原生页签导航（顶栏承载页签）"
    }
    return DynamicPackPageNavigation(
        placement = DynamicPackNavigationPlacement.WIDE_TOP,
        token = DYNAMIC_PACK_NAV_TOKEN_WIDE_TOP,
        label = "宽屏顶部导航",
        style = style,
    )
}

internal fun dynamicPackNavigation(design: DynamicPackDesign): DynamicPackNavigation {
    val pages = design.draft.pages
    val wide = dynamicPackIsWidePlatform(design.platform)
    val perPage = pages.indices.map { index -> dynamicPackPageNavigation(design, index) }
    if (perPage.isEmpty()) {
        val skillToken = design.blueprint.skill.navigationChrome.tokenId
        val token = if (wide) DYNAMIC_PACK_NAV_TOKEN_WIDE_TOP else skillToken
        val placement = if (wide) {
            DynamicPackNavigationPlacement.WIDE_TOP
        } else {
            DynamicPackNavigationPlacement.MOBILE_SKILL
        }
        return DynamicPackNavigation(
            wide = wide,
            placement = placement,
            token = token,
            label = if (wide) "宽屏顶部导航" else "设计 Skill 导航",
            style = sanitizeDynamicPackInline(design.blueprint.effectiveNavigationStyle),
            precedence = DYNAMIC_PACK_NAV_PRECEDENCE,
            perPage = emptyList(),
        )
    }
    val first = perPage.first()
    val distinctTokens = perPage.map { it.token }.distinct()
    val distinctLabels = perPage.map { it.label }.distinct()
    val distinctStyles = perPage.map { it.style }.distinct()
    val token = if (distinctTokens.size == 1) distinctTokens.first() else "mixed-per-page"
    val label = if (distinctLabels.size == 1) distinctLabels.first() else "按页面实际布局绘制导航"
    val style = if (distinctStyles.size == 1) {
        distinctStyles.first()
    } else {
        "按页面实际布局绘制导航：" + pages.indices.joinToString("；") { index ->
            val title = sanitizeDynamicPackInline(pages[index].title).ifBlank { "未命名页面" }
            "第 ${index + 1} 页「$title」${perPage[index].label}"
        }
    }
    return DynamicPackNavigation(
        wide = wide,
        placement = first.placement,
        token = token,
        label = label,
        style = style,
        precedence = DYNAMIC_PACK_NAV_PRECEDENCE,
        perPage = perPage,
    )
}

internal fun dynamicPackSkillComponentSummary(skill: VisualSkillProfile): String = when (skill.kind) {
    VisualSkillKind.MATERIAL_3 ->
        "Material 3 Expressive 大圆角实心按钮、色调选中底板、描边浮动标签输入与实体色调表面层级（液态玻璃仅用于 iOS Skill）"
    VisualSkillKind.STRINGERS_IOS ->
        "iOS 悬浮液态玻璃胶囊按钮、半透明玻璃内嵌输入与舒展大圆角留白"
    VisualSkillKind.CUSTOM -> skill.componentSummary
}

internal fun dynamicPackLayoutTemplateName(design: DynamicPackDesign): String =
    sanitizeDynamicPackInline(design.layoutTemplate?.name.orEmpty())

internal fun dynamicPackLayoutTemplateStructureCode(design: DynamicPackDesign): String =
    sanitizeDynamicPackInline(design.layoutTemplate?.structureCode.orEmpty())

internal fun dynamicPackSelectedPaletteName(design: DynamicPackDesign): String =
    sanitizeDynamicPackInline(design.paletteName)

internal fun dynamicPackOriginalPaletteColors(design: DynamicPackDesign): List<String> =
    design.sourcePalette
        .map { sanitizeDynamicPackInline(it) }
        .filter { it.isNotEmpty() && dynParseHex(it) != null }
        .distinct()

internal fun dynamicPackLayoutTemplateText(design: DynamicPackDesign): String {
    val name = dynamicPackLayoutTemplateName(design)
    val code = dynamicPackLayoutTemplateStructureCode(design)
    return when {
        name.isNotEmpty() && code.isNotEmpty() -> "$name（structureCode：$code）"
        name.isNotEmpty() -> name
        code.isNotEmpty() -> "structureCode：$code"
        else -> "未单独选定（按动态稿各页实际布局）"
    }
}

internal fun dynamicPackPaletteSelectionText(design: DynamicPackDesign): String {
    val name = dynamicPackSelectedPaletteName(design)
    val colors = dynamicPackOriginalPaletteColors(design)
    val colorPart = if (colors.isEmpty()) "" else "；原始色号：${colors.joinToString("、")}"
    return when {
        name.isNotEmpty() -> "$name$colorPart"
        colors.isNotEmpty() -> "未命名色板$colorPart"
        else -> "未单独选定（沿用视觉预设解析配色）"
    }
}

internal fun dynamicPackTouchCheckLine(design: DynamicPackDesign): String =
    if (dynamicPackIsWidePlatform(design.platform)) {
        "顶栏与导航区标题长文本正常省略、内容区与输入法弹出不遮挡主操作按钮，触控目标满足 48dp 触控基准。"
    } else {
        "顶栏标题长文本正常省略、底栏安全区与输入法弹出不遮挡主操作按钮，触控目标满足 48dp 触控基准。"
    }

internal fun dynamicPackActionPlacement(design: DynamicPackDesign): String {
    val base = sanitizeDynamicPackInline(design.blueprint.effectiveActionPlacement)
    if (!dynamicPackIsWidePlatform(design.platform)) return base
    return when (design.blueprint.skill.kind) {
        VisualSkillKind.MATERIAL_3 ->
            "内容区区块内承载操作入口（Material 3 大圆角实心按钮，按实际块布局定位）"
        VisualSkillKind.STRINGERS_IOS ->
            "内容区区块内承载操作入口（iOS 悬浮液态玻璃胶囊按钮，按实际块布局定位）"
        VisualSkillKind.CUSTOM ->
            "内容区区块内承载操作入口（沿用预设原生按钮，按实际块布局定位）"
    }
}

internal fun dynamicPackPaletteHex(design: DynamicPackDesign, index: Int): String {
    design.palette.getOrNull(index)?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
    val colors = design.blueprint.style.colors
    return when (index) {
        0 -> colors.background
        1 -> colors.surface
        2 -> colors.textPrimary
        3 -> colors.accent
        4 -> colors.onAccent
        else -> colors.textMuted
    }
}

internal fun dynamicPackPaletteColors(design: DynamicPackDesign): List<String> =
    (0..5).map { index -> dynamicPackPaletteHex(design, index) }

internal fun dynamicPackFeatureIndex(id: String): Int? {
    val trimmed = id.trim()
    if (!trimmed.startsWith("F")) return null
    val number = trimmed.drop(1).toIntOrNull() ?: return null
    if (number < 1) return null
    return number - 1
}

internal fun dynamicPackFeatureLabel(id: String, featureTitles: List<String>): String {
    val index = dynamicPackFeatureIndex(id)
    val title = index?.let { featureTitles.getOrNull(it) }.orEmpty()
    return if (title.isNotBlank()) "${id.trim()} $title" else id.trim()
}

internal fun formatDynamicPackFeatureRefs(ids: List<String>, featureTitles: List<String>): String =
    ids.map { it.trim() }.filter { it.isNotEmpty() }.distinct().joinToString("、") { id ->
        dynamicPackFeatureLabel(id, featureTitles)
    }

internal fun dynamicPackPageIndexesForFeature(design: DynamicPackDesign, featureId: String): List<Int> =
    design.draft.pages.withIndex().filter { (_, page) ->
        page.blocks.any { block -> block.featureIds.any { it.trim() == featureId } }
    }.map { it.index }

internal fun dynamicPackPageFeatureIds(page: DynamicPage): List<String> =
    page.blocks.flatMap { it.featureIds }.map { it.trim() }.filter { it.isNotEmpty() }.distinct()

internal fun dynamicPackFeatureRange(featureCount: Int): String {
    if (featureCount <= 0) return "无"
    if (featureCount == 1) return "F01"
    return "F01～${dynamicPackFeatureId(featureCount - 1)}"
}

internal fun sanitizeDynamicPackInline(raw: String): String = sanitizeDesignInline(raw)

internal fun escapeDynamicPackCell(raw: String): String =
    raw.replace("|", "\\|").replace("\n", " ")

internal fun buildDynamicUiDesignSectionLines(design: DynamicPackDesign): List<String> {
    val style = design.blueprint.style
    val skill = design.blueprint.skill
    val palette = dynamicPackPaletteColors(design)
    val pages = design.draft.pages
    val navigation = dynamicPackNavigation(design)
    val layoutTemplateText = dynamicPackLayoutTemplateText(design)
    val paletteSelectionText = dynamicPackPaletteSelectionText(design)
    val lines = mutableListOf<String>()
    lines += "界面设计采用已采纳的动态设计稿（按当前项目与首版功能指纹校验有效，用户主动确认后保存）。"
    lines += "设计 Skill：${skill.displayName} 主导全局视觉；视觉预设：${style.name}（${style.id}）。"
    lines += "实际导航（按当前平台与已导出 SVG 实际绘制）：${navigation.style}（导航 token：${navigation.token}）。"
    lines += "通用 Skill 示例冲突裁决：${DYNAMIC_PACK_NAV_PRECEDENCE}"
    lines += "真实选定布局模板：${layoutTemplateText}；真实选定色板：${paletteSelectionText}。"
    lines += "实际配色：背景 ${palette[0]}、表面 ${palette[1]}、主文 ${palette[2]}、强调 ${palette[3]}、强调前景 ${palette[4]}、辅助 ${palette[5]}（以上为六项语义角色解析色，与前述真实选定色板的原始色号区分使用）。"
    lines += "页面结构（共 ${pages.size} 页）："
    pages.forEachIndexed { index, page ->
        val layout = design.pageLayouts.getOrElse(index) { page.layout }
        val pageTitle = sanitizeDynamicPackInline(page.title).ifBlank { "未命名页面" }
        val pageNav = navigation.perPage.getOrNull(index) ?: dynamicPackPageNavigation(design, index)
        val pageRefs = dynamicPackPageFeatureIds(page)
        val refText = if (pageRefs.isEmpty()) "" else "；关联功能：${formatDynamicPackFeatureRefs(pageRefs, design.featureTitles)}"
        lines += "${index + 1}. $pageTitle（布局：$layout；导航：${pageNav.label}（${pageNav.token}）；${page.blocks.size} 块；静态预览：${dynamicPackPageSvgPath(index)}$refText）"
        page.blocks.forEach { block ->
            val blockTitle = sanitizeDynamicPackInline(block.title).ifBlank { "未命名块" }
            val items = block.items.map { sanitizeDynamicPackInline(it) }.filter { it.isNotEmpty() }
            val refs = block.featureIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            val itemText = if (items.isNotEmpty()) "；示例条目：${items.joinToString("、")}" else ""
            val refBlock = if (refs.isNotEmpty()) "；功能：${formatDynamicPackFeatureRefs(refs, design.featureTitles)}" else ""
            lines += "   - 块 ${block.type}「$blockTitle」$itemText$refBlock"
        }
    }
    lines += "首版功能页面映射："
    design.featureTitles.forEachIndexed { index, rawTitle ->
        val fid = dynamicPackFeatureId(index)
        val title = rawTitle.ifBlank { "功能 ${index + 1}" }
        val hostIndexes = dynamicPackPageIndexesForFeature(design, fid)
        val hostText = if (hostIndexes.isEmpty()) {
            "未落入具体页面块，请按首版功能清单核对"
        } else {
            hostIndexes.joinToString("、") { pageIndex ->
                val pageTitle = sanitizeDynamicPackInline(pages[pageIndex].title).ifBlank { "未命名页面" }
                "第 ${pageIndex + 1} 页「$pageTitle」（${dynamicPackPageSvgPath(pageIndex)}）"
            }
        }
        lines += "- $fid $title → $hostText"
    }
    lines += "示例边界：静态参考图与页面块中的示例条目仅为排版例子，不增加需求；功能范围仍以上方首版功能清单为准。"
    lines += "开发包同步：design/tokens.json、design/PAGES.md、design/UI_REVIEW.md、design/draft.json、design/preview.svg 与其余页面静态图。"
    return lines
}

internal fun buildDynamicPackDesignFiles(
    project: ProjectDetailDto,
    design: DynamicPackDesign,
    screenshotHint: String,
    buildCommand: String,
    testCommand: String,
): LinkedHashMap<String, String> {
    val files = LinkedHashMap<String, String>()
    files[PATH_DESIGN_TOKENS] = buildDynamicPackTokensJson(design)
    files[PATH_DESIGN_PAGES] = buildDynamicPackPagesMarkdown(design)
    files[PATH_DESIGN_UI_REVIEW] = buildDynamicPackUiReviewMarkdown(
        design = design,
        screenshotHint = screenshotHint,
        buildCommand = buildCommand,
        testCommand = testCommand,
    )
    val pages = design.draft.pages
    files[PATH_DESIGN_PREVIEW_SVG] = renderDynamicSvg(project, design.blueprint, pages.first())
    pages.forEachIndexed { index, page ->
        if (index > 0) {
            files[dynamicPackPageSvgPath(index)] = renderDynamicSvg(project, design.blueprint, page)
        }
    }
    files[PATH_DESIGN_DRAFT_JSON] = buildDynamicPackDraftJson(design.draft)
    return files
}
