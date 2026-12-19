package com.linggou.app.feature.project

import com.linggou.app.core.network.DynamicBlock
import com.linggou.app.core.network.DynamicPage
import com.linggou.app.core.network.ProjectDetailDto

private val DYN_MOBILE_PLATFORMS = setOf(
    "ANDROID",
    "IOS",
    "IPHONE",
    "IPAD",
    "MOBILE",
    "HARMONY",
    "HARMONYOS",
    "APP",
)

private fun dynIsMobilePlatform(rawPlatform: String): Boolean =
    rawPlatform.trim().uppercase() in DYN_MOBILE_PLATFORMS

internal fun renderDynamicSvg(
    project: ProjectDetailDto,
    blueprint: VisualDesignBlueprint,
    page: DynamicPage,
): String {
    val wide = !dynIsMobilePlatform(project.platform)
    val width = dynViewportWidth(wide)
    val height = dynViewportHeight(wide)
    val theme = buildDynTheme(project, blueprint)
    val layout = dynamicDraftLayout(project, page)
    val templateCode = project.layoutTemplate?.structureCode?.trim()?.uppercase()
    val pageTitle = dynCleanText(page.title)
    val canvas = DynSvgCanvas(theme)

    canvas.rect(0, 0, width, height, fill = theme.background)

    // 仅宽屏侧栏作品墙尝试 editorial 通用组件；不适用时由新函数返回 false 并完整回退旧路径。
    val editorialGalleryDrawn = wide &&
        layout == DYN_SVG_LAYOUT_SIDEBAR &&
        dynDrawEditorialGallery(
            canvas = canvas,
            theme = theme,
            project = project,
            page = page,
            blueprint = blueprint,
        )

    if (!editorialGalleryDrawn) {
        val content = dynDrawChrome(
            canvas = canvas,
            project = project,
            blueprint = blueprint,
            page = page,
            theme = theme,
            layout = layout,
            templateCode = templateCode,
            wide = wide,
        )
        val sourceBlocks = page.blocks.take(6)
        val blocks = if (sourceBlocks.isEmpty()) {
            listOf(
                DynamicBlock(
                    type = "hero",
                    title = pageTitle.ifBlank { "静态设计稿" },
                    items = emptyList(),
                    featureIds = emptyList(),
                ),
            )
        } else {
            sourceBlocks
        }
        val slots = dynComputeSlots(
            layout = layout,
            content = content,
            blocks = blocks,
            wide = wide,
            templateCode = templateCode,
        )
        blocks.forEachIndexed { index, block ->
            val slot = slots.getOrNull(index) ?: return@forEachIndexed
            dynRenderBlock(
                DynBlockContext(
                    canvas = canvas,
                    theme = theme,
                    rect = slot,
                    block = block,
                    blockIndex = index,
                    pageTitle = pageTitle,
                    wide = wide,
                ),
            )
        }
    }

    val rootAttributes = buildString {
        append("data-skill=\"").append(escapeSvgXml(theme.skillToken)).append("\" ")
        val effectiveNav = when {
            wide && layout == DYN_SVG_LAYOUT_SIDEBAR -> "wide-sidebar"
            wide -> "wide-top-nav"
            else -> theme.navToken
        }
        append("data-nav=\"").append(escapeSvgXml(effectiveNav)).append("\" ")
        append("data-skill-nav=\"").append(escapeSvgXml(theme.navToken)).append("\" ")
        append("data-button=\"").append(escapeSvgXml(theme.buttonToken)).append("\" ")
        append("data-font=\"").append(escapeSvgXml(theme.fontToken)).append("\" ")
        append("data-layout=\"").append(escapeSvgXml(layout)).append("\" ")
        append("data-platform=\"").append(if (wide) "wide" else "mobile").append("\" ")
        append("data-style=\"").append(escapeSvgXml(theme.styleId)).append("\" ")
        append("data-size=\"").append(width).append('x').append(height).append('"')
        val safeTemplate = templateCode?.filter { it in 'A'..'Z' || it in '0'..'9' || it == '_' }.orEmpty()
        if (safeTemplate.isNotBlank()) {
            append(" data-template=\"").append(safeTemplate).append('"')
        }
    }
    val projectName = dynCleanText(project.name).ifBlank { "未命名项目" }
        .let { if (it.length > 60) it.take(59) + "…" else it }
    val ariaPageTitle = pageTitle.ifBlank { "静态设计稿" }
        .let { if (it.length > 60) it.take(59) + "…" else it }
    val ariaLabel = "$projectName $ariaPageTitle 静态设计稿"
    return canvas.finish(
        width = width,
        height = height,
        ariaLabel = ariaLabel,
        rootAttributes = rootAttributes,
    )
}
