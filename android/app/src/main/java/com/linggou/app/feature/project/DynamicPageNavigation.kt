package com.linggou.app.feature.project

import com.linggou.app.core.network.DynamicDraft
import com.linggou.app.core.network.DynamicPage

internal const val DYNAMIC_NAV_MAX_PAGES = 5
private const val DYNAMIC_NAV_TAB_MAX_CHARS = 4

private val DYNAMIC_NAV_TITLE_SEPARATORS =
    Regex("""\s*[·•|｜/／—–:：、,，]\s*|\s+-\s+|\s+""")

/**
 * 从 AI 页面标题提炼短导航标签：优先取主标题，最长 4 个字。
 */
internal fun dynamicNavTabLabel(rawTitle: String): String {
    val clean = dynCleanText(rawTitle)
    if (clean.isBlank()) return ""
    val primary = clean
        .split(DYNAMIC_NAV_TITLE_SEPARATORS)
        .firstOrNull { it.isNotBlank() }
        .orEmpty()
        .trim()
        .trim('。', '.', '!', '！', '?', '？', '"', '\'', '“', '”', '《', '》')
    val source = primary.ifBlank { clean }
    return source.take(DYNAMIC_NAV_TAB_MAX_CHARS).trim()
}

/**
 * 动态稿专用：把静态 blueprint 的页签列表替换为 AI 真实页面标题与短标签。
 * 只处理 1~5 页，超出部分忽略；不会修改静态设计稿使用的原 blueprint。
 */
internal fun adaptDynamicBlueprintPages(
    blueprint: VisualDesignBlueprint,
    draft: DynamicDraft,
): VisualDesignBlueprint {
    val pages = draft.pages.take(DYNAMIC_NAV_MAX_PAGES)
    if (pages.isEmpty()) return blueprint
    val templates = blueprint.pages
    val adapted = pages.mapIndexed { index, page ->
        val title = dynCleanText(page.title).ifBlank { "页面 ${index + 1}" }
        val tab = dynamicNavTabLabel(title).ifBlank { "页面${index + 1}" }
        val template = templates.getOrNull(index)
        if (template != null) {
            template.copy(
                index = index,
                tabLabel = tab,
                title = title,
            )
        } else {
            val base = templates.lastOrNull()
            if (base != null) {
                base.copy(
                    index = index,
                    id = "page-${index + 1}",
                    tabLabel = tab,
                    title = title,
                )
            } else {
                VisualPageSpec(
                    index = index,
                    id = "page-${index + 1}",
                    tabLabel = tab,
                    title = title,
                    purpose = "",
                    layoutPattern = blueprint.style.layoutName,
                    featureRefs = blueprint.features,
                    primaryAction = "",
                    interactionFeedback = "",
                    emptyState = "",
                    errorState = "",
                )
            }
        }
    }
    return blueprint.copy(pages = adapted)
}

/**
 * 按当前页定位导航激活索引：先完整标题精确匹配，再退化到短标签/包含匹配。
 */
internal fun dynamicNavPageIndex(pages: List<VisualPageSpec>, page: DynamicPage): Int =
    dynamicNavPageIndex(pages, page.title)

internal fun dynamicNavPageIndex(pages: List<VisualPageSpec>, rawPageTitle: String): Int {
    val pageTitle = dynCleanText(rawPageTitle)
    if (pageTitle.isBlank() || pages.isEmpty()) return -1
    val exact = pages.indexOfFirst { dynCleanText(it.title) == pageTitle }
    if (exact >= 0) return exact
    val byTab = pages.indexOfFirst { spec ->
        val tab = dynCleanText(spec.tabLabel).ifBlank { dynamicNavTabLabel(spec.title) }
        tab.isNotBlank() && (pageTitle == tab || pageTitle.contains(tab))
    }
    if (byTab >= 0) return byTab
    return pages.indexOfFirst { spec ->
        val title = dynCleanText(spec.title)
        title.isNotBlank() && (pageTitle.contains(title) || title.contains(pageTitle))
    }
}
