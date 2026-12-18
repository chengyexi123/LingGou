package com.linggou.app.feature.project

import com.linggou.app.core.network.DynamicPage
import com.linggou.app.core.network.ProjectDetailDto
import kotlin.math.max
import kotlin.math.min

private const val DYN_WIDE_WIDTH = 1200
private const val DYN_WIDE_HEIGHT = 800
private const val DYN_WIDE_TOP_BAR = 78
private const val DYN_MOBILE_WIDTH = 390
private const val DYN_MOBILE_HEIGHT = 780

internal fun dynViewportWidth(wide: Boolean): Int = if (wide) DYN_WIDE_WIDTH else DYN_MOBILE_WIDTH
internal fun dynViewportHeight(wide: Boolean): Int = if (wide) DYN_WIDE_HEIGHT else DYN_MOBILE_HEIGHT

internal fun dynResolveNavTabs(
    blueprint: VisualDesignBlueprint,
    page: DynamicPage,
): Pair<List<String>, Int> {
    val specs = blueprint.pages.take(DYNAMIC_NAV_MAX_PAGES)
    val tabs = specs.mapIndexed { index, spec ->
        val tab = dynCleanText(spec.tabLabel)
        if (tab.isNotBlank()) tab else dynamicNavTabLabel(spec.title).ifBlank { "页面${index + 1}" }
    }
    if (tabs.isEmpty()) {
        val single = dynamicNavTabLabel(page.title).ifBlank { "页面" }
        return listOf(single) to 0
    }
    val active = dynamicNavPageIndex(specs, page.title)
    if (active >= 0) return tabs to active
    // 未适配的静态页签与当前 AI 页面不匹配时，只显示当前页简称，避免混入旧标签。
    val single = dynamicNavTabLabel(page.title).ifBlank { tabs.first() }
    return listOf(single) to 0
}

internal fun dynDrawChrome(
    canvas: DynSvgCanvas,
    project: ProjectDetailDto,
    blueprint: VisualDesignBlueprint,
    page: DynamicPage,
    theme: DynTheme,
    layout: String,
    templateCode: String?,
    wide: Boolean,
): DynSvgRect {
    val tabsPair = dynResolveNavTabs(blueprint, page)
    val tabs = tabsPair.first
    val activeIndex = tabsPair.second
    val projectName = dynCleanText(project.name).ifBlank { "未命名项目" }
    val pageTitle = dynCleanText(page.title).ifBlank { "页面设计" }
    return if (wide) {
        dynDrawWideChrome(
            canvas = canvas,
            projectName = projectName,
            pageTitle = pageTitle,
            tabs = tabs,
            activeIndex = activeIndex,
            theme = theme,
            layout = layout,
            templateCode = templateCode,
        )
    } else {
        dynDrawMobileChrome(
            canvas = canvas,
            projectName = projectName,
            pageTitle = pageTitle,
            tabs = tabs,
            activeIndex = activeIndex,
            theme = theme,
            layout = layout,
            templateCode = templateCode,
        )
    }
}

private fun dynDrawWideChrome(
    canvas: DynSvgCanvas,
    projectName: String,
    pageTitle: String,
    tabs: List<String>,
    activeIndex: Int,
    theme: DynTheme,
    layout: String,
    templateCode: String?,
): DynSvgRect {
    val topH = DYN_WIDE_TOP_BAR
    val swatchColors = theme.swatches.take(6)
    val swatchDotR = 4
    val swatchStep = 11
    val swatchRight = DYN_WIDE_WIDTH - 44
    when {
        theme.isMaterial -> {
            canvas.rect(0, 0, DYN_WIDE_WIDTH, topH, fill = theme.surface)
            canvas.line(0, topH - 1, DYN_WIDE_WIDTH, topH - 1, theme.border, 0.9, 0.72)
            dynDrawBrandMark(canvas, theme, x = 44, y = 20, size = 38, radius = 12)
            val swatchLeft = dynDrawSwatches(canvas, swatchColors, swatchRight, 39, swatchDotR, swatchStep)
            val navEnd = swatchLeft - 28
            val titleMaxW = if (layout == DYN_SVG_LAYOUT_SIDEBAR) 360 else 280
            canvas.text(94, 36, dynFitText(projectName, 17.0, titleMaxW), 17.0, theme.ink, 700)
            canvas.text(94, 56, dynFitText(pageTitle, 10.5, titleMaxW), 10.5, theme.muted, 500)
            if (layout != DYN_SVG_LAYOUT_SIDEBAR) {
                dynDrawM3WideTabs(canvas, theme, tabs, activeIndex, startX = 430, maxX = navEnd)
            }
        }

        theme.isIos -> {
            val swatchLeft = dynDrawSwatches(canvas, swatchColors, swatchRight, 39, swatchDotR, swatchStep)
            val navEnd = swatchLeft - 26
            canvas.text(44, 36, dynFitText(projectName, 19.0, 340), 19.0, theme.ink, 700)
            canvas.text(44, 57, dynFitText(pageTitle, 10.5, 340), 10.5, theme.muted, 500)
            if (layout != DYN_SVG_LAYOUT_SIDEBAR) {
                val available = (navEnd - 410).coerceAtLeast(220)
                val capsuleW = min(380, available)
                val capsuleX = navEnd - capsuleW
                dynDrawIosGlassSegment(
                    canvas = canvas,
                    theme = theme,
                    rect = DynSvgRect(capsuleX, 19, capsuleW, 40),
                    tabs = tabs,
                    activeIndex = activeIndex,
                )
            }
        }

        else -> {
            canvas.rect(0, 0, DYN_WIDE_WIDTH, topH, fill = theme.surface)
            canvas.line(0, topH - 1, DYN_WIDE_WIDTH, topH - 1, theme.border, 0.9, 0.8)
            dynDrawBrandMark(canvas, theme, x = 44, y = 21, size = 36, radius = if (theme.isEditorial) 6 else 12)
            val swatchLeft = dynDrawSwatches(canvas, swatchColors, swatchRight, 39, swatchDotR, swatchStep)
            val navEnd = swatchLeft - 28
            val titleMaxW = if (layout == DYN_SVG_LAYOUT_SIDEBAR) 360 else 280
            canvas.text(94, 36, dynFitText(projectName, 17.5, titleMaxW), 17.5, theme.ink, 700)
            canvas.text(94, 56, dynFitText(pageTitle, 10.5, titleMaxW), 10.5, theme.muted, 500)
            if (layout != DYN_SVG_LAYOUT_SIDEBAR) {
                dynDrawPresetWideTabs(canvas, theme, tabs, activeIndex, startX = 430, maxX = navEnd)
            }
        }
    }

    var content: DynSvgRect
    if (layout == DYN_SVG_LAYOUT_SIDEBAR) {
        if (theme.isIos) {
            val panel = DynSvgRect(12, topH + 12, 196, DYN_WIDE_HEIGHT - topH - 24)
            dynDrawIosWideSidebar(canvas, theme, panel, tabs, activeIndex, pageTitle)
            content = DynSvgRect(panel.right + 26, topH + 26, DYN_WIDE_WIDTH - panel.right - 26 - 32, DYN_WIDE_HEIGHT - topH - 48)
        } else {
            val panel = DynSvgRect(0, topH, 214, DYN_WIDE_HEIGHT - topH)
            dynDrawM3WideSidebar(canvas, theme, panel, tabs, activeIndex, pageTitle)
            content = DynSvgRect(panel.right + 26, topH + 26, DYN_WIDE_WIDTH - panel.right - 26 - 32, DYN_WIDE_HEIGHT - topH - 48)
        }
    } else {
        content = if (layout == DYN_SVG_LAYOUT_CENTER) {
            DynSvgRect(220, topH + 26, 760, DYN_WIDE_HEIGHT - topH - 48)
        } else {
            DynSvgRect(44, topH + 26, DYN_WIDE_WIDTH - 88, DYN_WIDE_HEIGHT - topH - 48)
        }
    }

    if (layout == DYN_SVG_LAYOUT_SPLIT && templateCode == "SPLIT_API_STUDIO") {
        val stripH = 54
        val strip = DynSvgRect(content.x, content.y, content.w, stripH)
        dynDrawApiRequestStrip(canvas, theme, strip)
        val shiftedY = strip.bottom + 14
        content = DynSvgRect(content.x, shiftedY, content.w, (content.bottom - shiftedY).coerceAtLeast(40))
    }
    return content
}

private fun dynDrawM3WideTabs(
    canvas: DynSvgCanvas,
    theme: DynTheme,
    tabs: List<String>,
    activeIndex: Int,
    startX: Int,
    maxX: Int,
) {
    var cursorX = startX
    tabs.forEachIndexed { index, tab ->
        val active = index == activeIndex
        val label = dynFitText(tab, 12.5, 96)
        val tabW = (dynTextWidth(label, 12.5).toInt() + 32).coerceIn(56, 128)
        if (cursorX + tabW > maxX) return@forEachIndexed
        if (active) {
            canvas.rect(cursorX, 21, tabW, 36, rx = 18, fill = theme.accentSoft)
        }
        canvas.text(cursorX + tabW / 2, 43, label, 12.5, if (active) theme.accent else theme.muted, if (active) 700 else 500, anchor = "middle")
        cursorX += tabW + 6
    }
}

private fun dynDrawPresetWideTabs(
    canvas: DynSvgCanvas,
    theme: DynTheme,
    tabs: List<String>,
    activeIndex: Int,
    startX: Int,
    maxX: Int,
) {
    val totalW = min(maxX - startX, max(160, tabs.size * 88))
    if (theme.isEditorial) {
        var cursorX = startX
        tabs.forEachIndexed { index, tab ->
            val active = index == activeIndex
            val label = dynFitText(tab, 12.5, 86)
            val tabW = (dynTextWidth(label, 12.5).toInt() + 26).coerceIn(52, 112)
            if (cursorX + tabW > maxX) return@forEachIndexed
            canvas.text(cursorX + 4, 44, label, 12.5, if (active) theme.ink else theme.muted, if (active) 600 else 400)
            if (active) {
                canvas.rect(cursorX + 4, 53, 24, 2, rx = 1, fill = theme.accent)
            }
            cursorX += tabW
        }
    } else {
        val itemW = (totalW / tabs.size.coerceAtLeast(1)).coerceAtLeast(44)
        if (theme.isUtility) {
            canvas.rect(startX, 23, itemW * tabs.size, 34, rx = 10, fill = theme.surfaceAlt)
            tabs.forEachIndexed { index, tab ->
                val active = index == activeIndex
                val x = startX + index * itemW
                if (active) {
                    canvas.rect(x + 3, 26, itemW - 6, 28, rx = 8, fill = theme.surface, stroke = theme.border, strokeWidth = 0.9)
                }
                val label = dynFitText(tab, 12.0, itemW - 14)
                canvas.text(x + itemW / 2, 43, label, 12.0, if (active) theme.ink else theme.muted, if (active) 700 else 500, anchor = "middle")
            }
        } else {
            canvas.rect(startX, 23, itemW * tabs.size, 34, rx = 17, fill = theme.surfaceAlt, stroke = theme.border, strokeWidth = 1.0)
            tabs.forEachIndexed { index, tab ->
                val active = index == activeIndex
                val x = startX + index * itemW
                if (active) {
                    canvas.rect(x + 3, 26, itemW - 6, 28, rx = 14, fill = theme.accent)
                }
                val label = dynFitText(tab, 12.0, itemW - 14)
                canvas.text(x + itemW / 2, 43, label, 12.0, if (active) theme.onAccent else theme.muted, if (active) 700 else 500, anchor = "middle")
            }
        }
    }
}

private fun dynDrawM3WideSidebar(
    canvas: DynSvgCanvas,
    theme: DynTheme,
    panel: DynSvgRect,
    tabs: List<String>,
    activeIndex: Int,
    pageTitle: String,
) {
    val textColor = theme.textOn(theme.ink, listOf(theme.background, theme.surface, theme.onAccent, "#FFFFFF", "#000000"))
    canvas.rect(panel.x, panel.y, panel.w, panel.h, fill = theme.ink)
    canvas.rect(panel.x, panel.y, panel.w, 4, fill = theme.accent)
    val labelFs = 10.0
    canvas.text(panel.x + 26, panel.y + 36, "导航", labelFs, textColor, 600, fillOpacity = 0.62, letterSpacing = 1.0)
    val rowH = 42
    val rowStep = 48
    val rows = tabs.take(DYNAMIC_NAV_MAX_PAGES)
    rows.forEachIndexed { index, tab ->
        val active = index == activeIndex
        val row = DynSvgRect(panel.x + 14, panel.y + 50 + index * rowStep, panel.w - 28, rowH)
        if (active) {
            canvas.rect(row.x, row.y, row.w, row.h, rx = 15, fill = theme.accent)
        }
        val iconColor = if (active) theme.onAccent else textColor
        val iconCx = row.x + 21
        val iconCy = row.cy
        if (active) {
            canvas.rect(iconCx - 5, iconCy - 5, 10, 10, rx = 3, fill = theme.onAccent)
        } else {
            canvas.circle(iconCx, iconCy, 4, fill = "none", stroke = iconColor, strokeWidth = 1.3, strokeOpacity = 0.78)
        }
        val labelX = row.x + 42
        val maxW = (row.right - 12 - labelX).coerceAtLeast(20)
        canvas.text(labelX, row.cy + 4, dynFitText(tab, 12.5, maxW), 12.5, if (active) theme.onAccent else textColor, if (active) 700 else 500, fillOpacity = if (active) null else 0.82)
    }
    val swatchTitleY = panel.y + 50 + rows.size * rowStep + 22
    if (swatchTitleY + 40 < panel.bottom - 54) {
        canvas.line(panel.x + 24, swatchTitleY - 12, panel.right - 24, swatchTitleY - 12, textColor, 0.8, 0.18)
        canvas.text(panel.x + 26, swatchTitleY + 8, "项目色板", labelFs, textColor, 600, fillOpacity = 0.62, letterSpacing = 0.8)
        dynDrawSwatches(canvas, theme.swatches.take(6), panel.right - 24, swatchTitleY + 27, dotR = 5, step = 15)
    }
    val infoRect = DynSvgRect(panel.x + 16, panel.bottom - 62, panel.w - 32, 42)
    canvas.rect(infoRect.x, infoRect.y, infoRect.w, infoRect.h, rx = 13, fill = textColor, fillOpacity = 0.09)
    canvas.text(infoRect.x + 12, infoRect.cy + 4, dynFitText(pageTitle, 10.5, infoRect.w - 24), 10.5, textColor, 500, fillOpacity = 0.82)
}

private fun dynDrawIosWideSidebar(
    canvas: DynSvgCanvas,
    theme: DynTheme,
    panel: DynSvgRect,
    tabs: List<String>,
    activeIndex: Int,
    pageTitle: String,
) {
    val rx = 26
    val track = canvas.gradient("iosGlassTrack", listOf(0.0 to theme.surfaceAlt, 1.0 to theme.surface))
    val rim = canvas.verticalGradient("iosGlassRim", "#FFFFFF", theme.border)
    val sheen = canvas.gradient("iosGlassSheen", listOf(0.0 to "#FFFFFF", 1.0 to theme.surface))
    val thumb = canvas.verticalGradient("iosGlassThumb", theme.surfaceAlt, theme.surface)
    canvas.rect(panel.x, panel.y, panel.w, panel.h, rx = rx, fill = track, stroke = rim, strokeWidth = 1.1)
    canvas.rect(panel.x + 3, panel.y + 2, panel.w - 6, 26, rx = 13, fill = sheen, fillOpacity = 0.26)
    canvas.text(panel.x + 20, panel.y + 34, "导航", 10.0, theme.muted, 600, letterSpacing = 1.0)
    val rowStep = 46
    tabs.take(DYNAMIC_NAV_MAX_PAGES).forEachIndexed { index, tab ->
        val active = index == activeIndex
        val row = DynSvgRect(panel.x + 10, panel.y + 46 + index * rowStep, panel.w - 20, 40)
        if (active) {
            canvas.rect(row.x, row.y, row.w, row.h, rx = 20, fill = thumb, stroke = theme.accent, strokeWidth = 1.0, strokeOpacity = 0.58)
        }
        val iconColor = if (active) theme.accent else theme.muted
        val iconCx = row.x + 22
        val iconCy = row.cy
        canvas.circle(iconCx, iconCy, 4, fill = "none", stroke = iconColor, strokeWidth = 1.3)
        if (active) {
            canvas.circle(iconCx, iconCy, 2, fill = theme.accent)
        }
        val labelX = row.x + 40
        val maxW = (row.right - 12 - labelX).coerceAtLeast(20)
        canvas.text(labelX, row.cy + 4, dynFitText(tab, 12.5, maxW), 12.5, if (active) theme.ink else theme.muted, if (active) 700 else 500)
    }
    val swatchY = panel.bottom - 28
    if (panel.h >= 260) {
        canvas.line(panel.x + 20, swatchY - 24, panel.right - 20, swatchY - 24, theme.border, 0.8, 0.7)
        dynDrawSwatches(canvas, theme.swatches.take(6), panel.right - 22, swatchY, dotR = 5, step = 15)
        canvas.text(panel.x + 22, panel.bottom - 62, dynFitText(pageTitle, 10.0, panel.w - 44), 10.0, theme.muted, 500)
    }
}

private fun dynDrawApiRequestStrip(canvas: DynSvgCanvas, theme: DynTheme, rect: DynSvgRect) {
    canvas.rect(rect.x, rect.y, rect.w, rect.h, rx = min(theme.chipRadius + 6, rect.h / 2).coerceAtLeast(8), fill = theme.surface, stroke = theme.border, strokeWidth = 1.0)
    val pillH = rect.h - 20
    val pillW = 62
    val pillRx = if (theme.isIos) pillH / 2 else min(theme.buttonRadius, pillH / 2 - 2).coerceAtLeast(4)
    canvas.rect(rect.x + 10, rect.y + 10, pillW, pillH, rx = pillRx, fill = theme.accent)
    canvas.text(rect.x + 10 + pillW / 2, rect.cy + 3, "POST", 9.5, theme.onAccent, 700, anchor = "middle")
    val fieldX = rect.x + 10 + pillW + 10
    val actionW = 72
    val fieldW = (rect.right - 10 - actionW - 10 - fieldX).coerceAtLeast(40)
    val fieldH = rect.h - 20
    val fieldRx = if (theme.isIos) fieldH / 2 else min(theme.inputRadius, fieldH / 2)
    if (theme.isIos) {
        val track = canvas.verticalGradient("iosGlassTrack", theme.surface, theme.surfaceAlt)
        val rim = canvas.verticalGradient("iosGlassRim", "#FFFFFF", theme.border)
        canvas.rect(fieldX, rect.y + 10, fieldW, fieldH, rx = fieldRx, fill = track, stroke = rim, strokeWidth = 1.0)
    } else {
        canvas.rect(fieldX, rect.y + 10, fieldW, fieldH, rx = fieldRx, fill = theme.background, stroke = theme.border, strokeWidth = 1.2)
    }
    canvas.circle(fieldX + 16, rect.cy, 4, fill = "none", stroke = theme.accent, strokeWidth = 1.3)
    canvas.text(fieldX + 27, rect.cy + 3, dynFitText("输入请求地址与参数", 10.0, fieldW - 38), 10.0, theme.muted, 500)
    val actionX = rect.right - 10 - actionW
    val actionRx = if (theme.isIos) fieldH / 2 else min(theme.chipRadius + 2, fieldH / 2).coerceAtLeast(5)
    canvas.rect(actionX, rect.y + 10, actionW, fieldH, rx = actionRx, fill = theme.accentSoft)
    canvas.text(actionX + actionW / 2, rect.y + rect.h / 2 + 3, "运行", 10.0, theme.accent, 700, anchor = "middle")
}

private fun dynDrawMobileChrome(
    canvas: DynSvgCanvas,
    projectName: String,
    pageTitle: String,
    tabs: List<String>,
    activeIndex: Int,
    theme: DynTheme,
    layout: String,
    templateCode: String?,
): DynSvgRect {
    val swatchColors = theme.swatches.take(4)
    var baseContent: DynSvgRect
    when {
        theme.isMaterial -> {
            canvas.rect(0, 0, DYN_MOBILE_WIDTH, 68, fill = theme.surface)
            canvas.line(0, 67, DYN_MOBILE_WIDTH, 67, theme.border, 0.9, 0.72)
            dynDrawBrandMark(canvas, theme, x = 16, y = 17, size = 34, radius = 11)
            val avatarCx = 360
            val swatchLeft = dynDrawSwatches(canvas, swatchColors, avatarCx - 24, 34, dotR = 3, step = 8)
            val titleMaxW = (swatchLeft - 12 - 58).coerceIn(112, 238)
            canvas.text(58, 29, dynFitText(projectName, 11.0, titleMaxW), 11.0, theme.muted, 500)
            canvas.text(58, 50, dynFitText(pageTitle, 17.0, titleMaxW), 17.0, theme.ink, 700)
            canvas.circle(avatarCx, 34, 14, fill = theme.accentSoft)
            canvas.circle(avatarCx, 31, 4, fill = theme.accent)
            canvas.path("M ${avatarCx - 8} 42 Q $avatarCx 34 ${avatarCx + 8} 42 Z", fill = theme.accent)

            val barY = DYN_MOBILE_HEIGHT - 64
            canvas.rect(0, barY, DYN_MOBILE_WIDTH, 64, fill = theme.surface)
            canvas.line(0, barY, DYN_MOBILE_WIDTH, barY, theme.border, 0.9, 0.8)
            val tabCount = tabs.size.coerceAtLeast(1)
            val tabW = DYN_MOBILE_WIDTH / tabCount
            tabs.forEachIndexed { index, tab ->
                val active = index == activeIndex
                val cx = index * tabW + tabW / 2
                if (active) {
                    canvas.rect(cx - 28, barY + 6, 56, 28, rx = 14, fill = theme.accentSoft)
                }
                val iconColor = if (active) theme.accent else theme.muted
                dynDrawMobileNavGlyph(canvas, theme, index, cx, barY + 20, iconColor, active)
                val label = dynFitText(tab, 9.5, tabW - 8)
                canvas.text(cx, barY + 48, label, 9.5, if (active) theme.accent else theme.muted, if (active) 700 else 500, anchor = "middle")
            }
            baseContent = DynSvgRect(16, 80, DYN_MOBILE_WIDTH - 32, barY - 12 - 80)
        }

        theme.isIos -> {
            val swatchLeft = dynDrawSwatches(canvas, swatchColors, DYN_MOBILE_WIDTH - 18, 21, dotR = 3, step = 8)
            val titleMaxW = (swatchLeft - 12 - 20).coerceIn(150, 310)
            canvas.text(20, 22, dynFitText(projectName, 11.0, titleMaxW), 11.0, theme.muted, 500)
            canvas.text(20, 44, dynFitText(pageTitle, 17.5, titleMaxW), 17.5, theme.ink, 700)
            dynDrawIosGlassSegment(
                canvas = canvas,
                theme = theme,
                rect = DynSvgRect(16, 60, DYN_MOBILE_WIDTH - 32, 36),
                tabs = tabs,
                activeIndex = activeIndex,
            )
            canvas.rect(163, DYN_MOBILE_HEIGHT - 12, 64, 4, rx = 2, fill = theme.ink, fillOpacity = 0.22)
            baseContent = DynSvgRect(16, 110, DYN_MOBILE_WIDTH - 32, DYN_MOBILE_HEIGHT - 110 - 24)
        }

        else -> {
            canvas.rect(0, 0, DYN_MOBILE_WIDTH, 64, fill = theme.surface)
            canvas.line(0, 63, DYN_MOBILE_WIDTH, 63, theme.border, 0.9, 0.8)
            dynDrawBrandMark(canvas, theme, x = 16, y = 15, size = 32, radius = if (theme.isEditorial) 5 else 10)
            val swatchLeft = dynDrawSwatches(canvas, swatchColors, DYN_MOBILE_WIDTH - 18, 22, dotR = 3, step = 8)
            val titleMaxW = (swatchLeft - 12 - 58).coerceIn(130, 250)
            canvas.text(58, 27, dynFitText(projectName, 11.0, titleMaxW), 11.0, theme.muted, 500)
            canvas.text(58, 47, dynFitText(pageTitle, 16.5, titleMaxW), 16.5, theme.ink, 700)

            val barY = DYN_MOBILE_HEIGHT - 52
            canvas.rect(0, barY, DYN_MOBILE_WIDTH, 52, fill = theme.surface)
            canvas.line(0, barY, DYN_MOBILE_WIDTH, barY, theme.border, 0.9, 0.8)
            val tabCount = tabs.size.coerceAtLeast(1)
            val tabW = DYN_MOBILE_WIDTH / tabCount
            if (!theme.isEditorial) {
                val trackRx = if (theme.isIos) 18 else 12
                canvas.rect(14, barY + 7, DYN_MOBILE_WIDTH - 28, 34, rx = trackRx, fill = theme.surfaceAlt)
            }
            tabs.forEachIndexed { index, tab ->
                val active = index == activeIndex
                val cx = index * tabW + tabW / 2
                if (!theme.isEditorial) {
                    val itemW = (DYN_MOBILE_WIDTH - 28) / tabCount
                    val itemX = 14 + index * itemW
                    if (active) {
                        canvas.rect(itemX + 2, barY + 9, itemW - 4, 30, rx = if (theme.isIos) 15 else 9, fill = if (theme.isIos) theme.accent else theme.surface, stroke = if (theme.isIos) null else theme.border, strokeWidth = 0.9)
                    }
                    canvas.text(cx, barY + 29, dynFitText(tab, 11.5, itemW - 10), 11.5, if (active) (if (theme.isIos) theme.onAccent else theme.ink) else theme.muted, if (active) 700 else 500, anchor = "middle")
                } else {
                    canvas.text(cx, barY + 25, dynFitText(tab, 12.0, tabW - 10), 12.0, if (active) theme.ink else theme.muted, if (active) 600 else 400, anchor = "middle")
                    if (active) {
                        canvas.rect(cx - 12, barY + 34, 24, 2, rx = 1, fill = theme.accent)
                    }
                }
            }
            baseContent = DynSvgRect(16, 76, DYN_MOBILE_WIDTH - 32, barY - 10 - 76)
        }
    }

    var content = baseContent
    if (layout == DYN_SVG_LAYOUT_SIDEBAR) {
        val rail = DynSvgRect(content.x, content.y, 40, content.h)
        dynDrawMobileRail(canvas, theme, rail, tabs, activeIndex)
        val nextX = rail.right + 10
        content = DynSvgRect(nextX, content.y, (content.right - nextX).coerceAtLeast(24), content.h)
    }
    if (layout == DYN_SVG_LAYOUT_CENTER) {
        val insetX = 14
        content = DynSvgRect(content.x + insetX, content.y, (content.w - insetX * 2).coerceAtLeast(24), content.h)
    }
    if (layout == DYN_SVG_LAYOUT_SPLIT && templateCode == "SPLIT_API_STUDIO" && content.w >= 260 && content.h >= 122) {
        val stripH = 46
        val strip = DynSvgRect(content.x, content.y, content.w, stripH)
        dynDrawApiRequestStrip(canvas, theme, strip)
        val shiftedY = strip.bottom + 8
        content = DynSvgRect(content.x, shiftedY, content.w, (content.bottom - shiftedY).coerceAtLeast(40))
    }
    return content
}

private fun dynDrawMobileRail(
    canvas: DynSvgCanvas,
    theme: DynTheme,
    rail: DynSvgRect,
    tabs: List<String>,
    activeIndex: Int,
) {
    val rx = if (theme.isIos) rail.w / 2 else 16
    if (theme.isIos) {
        val track = canvas.verticalGradient("iosGlassTrack", theme.surfaceAlt, theme.surface)
        val rim = canvas.verticalGradient("iosGlassRim", "#FFFFFF", theme.border)
        canvas.rect(rail.x, rail.y, rail.w, rail.h, rx = rx, fill = track, stroke = rim, strokeWidth = 1.0)
    } else {
        canvas.rect(rail.x, rail.y, rail.w, rail.h, rx = rx, fill = theme.surfaceAlt, stroke = theme.border, strokeWidth = 0.9)
    }
    val visible = tabs.take(DYNAMIC_NAV_MAX_PAGES)
    val activeVisible = if (visible.isEmpty()) 0 else activeIndex.coerceIn(0, visible.lastIndex)
    val step = 34
    val startY = rail.y + 28
    visible.forEachIndexed { index, _ ->
        val cy = startY + index * step
        if (cy + 14 > rail.bottom) return@forEachIndexed
        val active = index == activeVisible
        val cx = rail.cx
        if (active) {
            canvas.circle(cx, cy, 12, fill = theme.accent)
        } else {
            canvas.circle(cx, cy, 10, fill = "none", stroke = theme.muted, strokeWidth = 1.0, strokeOpacity = 0.6)
        }
        val glyphColor = if (active) theme.onAccent else theme.muted
        when (index % 4) {
            0 -> {
                canvas.rect(cx - 5, cy - 4, 4, 8, rx = 1, fill = glyphColor)
                canvas.rect(cx + 1, cy - 5, 4, 9, rx = 1, fill = glyphColor)
            }

            1 -> {
                canvas.circle(cx, cy, 4, fill = "none", stroke = glyphColor, strokeWidth = 1.3)
                canvas.line(cx - 2, cy, cx + 2, cy, glyphColor, 1.3)
                canvas.line(cx, cy - 2, cx, cy + 2, glyphColor, 1.3)
            }

            2 -> {
                canvas.circle(cx - 1, cy - 1, 3, fill = "none", stroke = glyphColor, strokeWidth = 1.3)
                canvas.line(cx + 2, cy + 2, cx + 5, cy + 5, glyphColor, 1.4, lineCap = "round")
            }

            else -> {
                canvas.rect(cx - 4, cy - 4, 8, 8, rx = 2, fill = "none", stroke = glyphColor, strokeWidth = 1.3)
                canvas.circle(cx, cy, 1, fill = glyphColor)
            }
        }
    }
    val bottomDotY = rail.bottom - 16
    if (bottomDotY > startY + visible.size * step) {
        canvas.circle(rail.cx, bottomDotY, 3, fill = theme.accent, fillOpacity = 0.72)
    }
}

private fun dynDrawIosGlassSegment(
    canvas: DynSvgCanvas,
    theme: DynTheme,
    rect: DynSvgRect,
    tabs: List<String>,
    activeIndex: Int,
) {
    if (rect.w < 40 || rect.h < 16 || tabs.isEmpty()) return
    val rx = rect.h / 2
    val track = canvas.gradient("iosGlassTrack", listOf(0.0 to theme.surface, 1.0 to theme.surfaceAlt))
    val rim = canvas.verticalGradient("iosGlassRim", "#FFFFFF", theme.border)
    val sheen = canvas.gradient("iosGlassSheen", listOf(0.0 to "#FFFFFF", 1.0 to theme.surface))
    val thumb = canvas.verticalGradient("iosGlassThumb", theme.surfaceAlt, theme.surface)
    canvas.rect(rect.x, rect.y, rect.w, rect.h, rx = rx, fill = track, stroke = rim, strokeWidth = 1.1)
    val sheenH = (rect.h * 0.42).toInt().coerceAtLeast(5)
    canvas.rect(rect.x + 2, rect.y + 1, (rect.w - 4).coerceAtLeast(4), sheenH, rx = sheenH / 2, fill = sheen, fillOpacity = 0.32)
    val itemW = rect.w.toDouble() / tabs.size
    val thumbH = rect.h - 6
    tabs.forEachIndexed { index, tab ->
        val active = index == activeIndex
        val itemX = rect.x + (itemW * index).toInt()
        if (active) {
            val tx = itemX + 3
            val tw = (itemW - 6).toInt().coerceAtLeast(8)
            canvas.rect(tx, rect.y + 3, tw, thumbH, rx = thumbH / 2, fill = thumb, stroke = theme.accent, strokeWidth = 1.0, strokeOpacity = 0.56)
        }
        val fs = when {
            rect.h >= 38 -> 11.5
            rect.h >= 30 -> 10.5
            else -> 9.2
        }
        val label = dynFitText(tab, fs, (itemW - 12).toInt().coerceAtLeast(12))
        canvas.text(itemX + (itemW / 2).toInt(), rect.cy + (fs * 0.34).toInt(), label, fs, if (active) theme.ink else theme.muted, if (active) 700 else 500, anchor = "middle")
    }
}

private fun dynDrawBrandMark(
    canvas: DynSvgCanvas,
    theme: DynTheme,
    x: Int,
    y: Int,
    size: Int,
    radius: Int,
) {
    val rx = min(radius, size / 2)
    if (theme.isIos) {
        val track = canvas.gradient("iosGlassTrack", listOf(0.0 to theme.accent, 1.0 to theme.accentDeep))
        val rim = canvas.verticalGradient("iosGlassRim", "#FFFFFF", theme.border)
        canvas.rect(x, y, size, size, rx = rx, fill = track, stroke = rim, strokeWidth = 1.0)
    } else {
        canvas.rect(x, y, size, size, rx = rx, fill = theme.accent)
    }
    val glyphColor = theme.onAccent
    val barW = (size * 0.17).toInt().coerceAtLeast(3)
    val barH = (size * 0.42).toInt().coerceAtLeast(5)
    val gap = (size * 0.09).toInt().coerceAtLeast(2)
    val totalW = barW * 2 + gap
    val startX = x + (size - totalW) / 2
    val baseY = y + (size + barH) / 2
    canvas.rect(startX, baseY - barH, barW, barH, rx = barW / 2, fill = glyphColor)
    canvas.rect(startX + barW + gap, baseY - (barH * 0.72f).toInt(), barW, (barH * 0.72f).toInt().coerceAtLeast(3), rx = barW / 2, fill = glyphColor, fillOpacity = 0.82)
}

private fun dynDrawSwatches(
    canvas: DynSvgCanvas,
    colors: List<String>,
    right: Int,
    cy: Int,
    dotR: Int,
    step: Int,
): Int {
    if (colors.isEmpty()) return right
    val totalW = (colors.size - 1) * step + dotR * 2
    val startCx = right - totalW + dotR
    colors.forEachIndexed { index, color ->
        val ring = if (dynLuminance(color) > 0.55) "#000000" else "#FFFFFF"
        canvas.circle(
            startCx + index * step,
            cy,
            dotR,
            fill = color,
            stroke = ring,
            strokeWidth = 0.8,
            strokeOpacity = 0.26,
        )
    }
    return right - totalW
}

private fun dynDrawMobileNavGlyph(
    canvas: DynSvgCanvas,
    theme: DynTheme,
    index: Int,
    cx: Int,
    cy: Int,
    color: String,
    active: Boolean,
) {
    when (index % 4) {
        0 -> {
            canvas.rect(cx - 6, cy - 5, 5, 10, rx = 1, fill = if (active) color else "none", stroke = color, strokeWidth = 1.3)
            canvas.rect(cx + 1, cy - 4, 5, 9, rx = 1, fill = if (active) color else "none", stroke = color, strokeWidth = 1.3)
        }

        1 -> {
            canvas.circle(cx, cy, 5, fill = if (active) color else "none", stroke = color, strokeWidth = 1.3)
            if (active) {
                canvas.line(cx - 2, cy, cx + 2, cy, theme.onAccent, 1.4)
                canvas.line(cx, cy - 2, cx, cy + 2, theme.onAccent, 1.4)
            } else {
                canvas.line(cx - 2, cy, cx + 2, cy, color, 1.3)
                canvas.line(cx, cy - 2, cx, cy + 2, color, 1.3)
            }
        }

        2 -> {
            canvas.circle(cx - 1, cy - 1, 4, fill = "none", stroke = color, strokeWidth = 1.4)
            canvas.line(cx + 2, cy + 2, cx + 5, cy + 5, color, 1.5, lineCap = "round")
        }

        else -> {
            canvas.rect(cx - 5, cy - 5, 10, 10, rx = 2, fill = if (active) color else "none", stroke = color, strokeWidth = 1.3)
            if (active) {
                canvas.circle(cx, cy, 2, fill = theme.onAccent)
            } else {
                canvas.circle(cx, cy, 1, fill = color)
            }
        }
    }
}
