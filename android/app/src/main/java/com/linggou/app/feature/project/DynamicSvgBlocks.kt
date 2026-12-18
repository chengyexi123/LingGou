package com.linggou.app.feature.project

import kotlin.math.min

internal fun dynRenderBlock(ctx: DynBlockContext) {
    val rect = ctx.rect
    if (rect.w < 12 || rect.h < 12) return
    val attrs = "data-block=\"${dynSafeToken(ctx.type)}\" data-index=\"${ctx.blockIndex}\""
    ctx.canvas.beginGroup(attrs)
    when (ctx.type) {
        "hero" -> dynRenderHeroBlock(ctx)
        "gallery" -> dynRenderGalleryBlock(ctx)
        "filters" -> dynRenderFiltersBlock(ctx)
        "list" -> dynRenderListBlock(ctx)
        "stats" -> dynRenderStatsBlock(ctx)
        "chart" -> dynRenderChartBlock(ctx)
        "form" -> dynRenderFormBlock(ctx)
        "player" -> dynRenderPlayerBlock(ctx)
        "calendar" -> dynRenderCalendarBlock(ctx)
        "detail" -> dynRenderDetailBlock(ctx)
        "action" -> dynRenderActionBlock(ctx)
        else -> dynRenderDetailBlock(ctx)
    }
    ctx.canvas.endGroup()
}

internal fun dynBlockPadding(rect: DynSvgRect): Int = when {
    rect.w >= 620 && rect.h >= 280 -> 22
    rect.w >= 300 && rect.h >= 180 -> 17
    rect.h < 96 -> 10
    rect.w < 210 -> 11
    else -> 14
}

internal fun dynDrawCardBase(
    ctx: DynBlockContext,
    fill: String = ctx.theme.surface,
    stroke: String? = ctx.theme.border,
) {
    val rect = ctx.rect
    ctx.canvas.rect(
        rect.x,
        rect.y,
        rect.w,
        rect.h,
        rx = ctx.theme.cardRadius,
        fill = fill,
        stroke = stroke,
        strokeWidth = 1.0,
    )
}

internal fun dynDrawCardHeader(
    ctx: DynBlockContext,
    title: String,
    pad: Int,
    size: Double,
): Int {
    val canvas = ctx.canvas
    val theme = ctx.theme
    val rect = ctx.rect
    val markerW = if (size >= 13) 3 else 2
    val markerH = (size * 0.9).toInt().coerceAtLeast(7)
    val markerX = rect.x + pad
    val titleX = markerX + markerW + if (size >= 13) 7 else 5
    val baseline = rect.y + pad + size.toInt()
    canvas.rect(markerX, baseline - markerH + 1, markerW, markerH, rx = markerW / 2, fill = theme.accent)
    val maxW = (rect.right - pad - titleX).coerceAtLeast(16)
    val label = dynFitText(title, size, maxW)
    canvas.text(titleX, baseline, label, size, theme.ink, 700)
    return (size + 9).toInt()
}

internal fun dynDrawPillButton(
    canvas: DynSvgCanvas,
    theme: DynTheme,
    rect: DynSvgRect,
    rawLabel: String,
    filled: Boolean = true,
) {
    if (rect.w < 12 || rect.h < 10) return
    val labelColor = if (filled) theme.onAccent else theme.accent
    val fill = if (filled) theme.accent else theme.accentSoft
    val labelSize = when {
        rect.h >= 46 -> 14.0
        rect.h >= 34 -> 12.5
        rect.h >= 24 -> 10.5
        else -> 8.5
    }
    val padX = if (rect.w >= 120) 18 else 8
    val label = dynFitText(rawLabel, labelSize, rect.w - padX * 2)
    val baseline = rect.cy + (labelSize * 0.34).toInt()
    when {
        theme.isIos -> {
            val rx = rect.h / 2
            val rim = canvas.verticalGradient("iosGlassRim", "#FFFFFF", theme.border)
            val sheen = canvas.gradient("iosGlassSheen", listOf(0.0 to "#FFFFFF", 1.0 to fill))
            canvas.rect(rect.x, rect.y, rect.w, rect.h, rx = rx, fill = fill, stroke = rim, strokeWidth = 1.2)
            if (rect.h >= 22) {
                val sheenH = (rect.h * 0.48).toInt().coerceAtLeast(5)
                canvas.rect(rect.x + 2, rect.y + 1, (rect.w - 4).coerceAtLeast(4), sheenH, rx = sheenH / 2, fill = sheen, fillOpacity = 0.30)
            }
            canvas.text(rect.cx, baseline, label, labelSize, labelColor, 700, anchor = "middle")
        }

        theme.isMaterial -> {
            val rx = minOf(theme.buttonRadius, 18, (rect.h / 2 - 3).coerceAtLeast(4))
            canvas.rect(rect.x, rect.y, rect.w, rect.h, rx = rx, fill = fill)
            if (filled && rect.h >= 26) {
                canvas.rect(rect.x + rx, rect.y + 1, (rect.w - rx * 2).coerceAtLeast(4), 1, fill = theme.onAccent, fillOpacity = 0.16)
            }
            canvas.text(rect.cx, baseline, label, labelSize, labelColor, 700, anchor = "middle")
        }

        else -> {
            val rx = if (theme.isEditorial) rect.h / 2 else min(theme.buttonRadius, rect.h / 2)
            canvas.rect(rect.x, rect.y, rect.w, rect.h, rx = rx, fill = fill)
            canvas.text(rect.cx, baseline, label, labelSize, labelColor, 700, anchor = "middle")
        }
    }
}

internal fun dynDrawChip(
    canvas: DynSvgCanvas,
    theme: DynTheme,
    rect: DynSvgRect,
    rawLabel: String,
    selected: Boolean,
    fontSize: Double,
) {
    if (rect.w < 8 || rect.h < 8) return
    val rx = when {
        theme.isIos -> rect.h / 2
        theme.isMaterial -> min(theme.chipRadius, rect.h / 2)
        theme.isEditorial -> rect.h / 2
        else -> min(theme.chipRadius, rect.h / 2)
    }
    val fill = if (selected) theme.accent else theme.surfaceAlt
    val stroke = if (selected) null else theme.border
    val textColor = if (selected) theme.onAccent else theme.ink
    canvas.rect(rect.x, rect.y, rect.w, rect.h, rx = rx, fill = fill, stroke = stroke, strokeWidth = 0.9)
    val label = dynFitText(rawLabel, fontSize, rect.w - 12)
    val baseline = rect.cy + (fontSize * 0.34).toInt()
    canvas.text(rect.cx, baseline, label, fontSize, textColor, if (selected) 700 else 500, anchor = "middle")
}

private fun dynRenderHeroBlock(ctx: DynBlockContext) {
    val canvas = ctx.canvas
    val theme = ctx.theme
    val rect = ctx.rect
    val pad = dynBlockPadding(rect)
    val heroEnd = dynMixHex(theme.accent, theme.background, if (theme.isDark) 0.18 else 0.14)
    val heroGradient = canvas.gradient("dynHeroBg", listOf(0.0 to theme.accent, 1.0 to heroEnd), diagonal = true)
    val heroText = theme.textOn(theme.accent, listOf(theme.onAccent, theme.background, "#FFFFFF", "#000000"))
    canvas.rect(rect.x, rect.y, rect.w, rect.h, rx = theme.cardRadius, fill = heroGradient)

    val hasArt = rect.w >= 240 && rect.h >= 84
    val artW = if (hasArt) {
        (rect.w * if (rect.h >= 210) 0.38 else 0.31).toInt().coerceIn(62, min(310, rect.w / 2))
    } else {
        0
    }
    val textMaxW = (rect.w - pad * 2 - if (hasArt) artW + pad else 0).coerceAtLeast(40)

    val titleSize = when {
        rect.h >= 240 && rect.w >= 480 -> 36.0
        rect.h >= 170 -> 28.0
        rect.h >= 120 -> 23.0
        rect.w >= 300 -> 19.0
        rect.w >= 200 -> 16.0
        else -> 14.0
    }
    val maxTitleLines = when {
        rect.h >= 190 -> 3
        rect.h >= 96 -> 2
        else -> 1
    }
    val titleLines = dynWrapText(ctx.title, titleSize, textMaxW, maxTitleLines)
    var baseline = rect.y + pad + (titleSize * 0.84).toInt()
    titleLines.forEach { line ->
        canvas.text(rect.x + pad, baseline, line, titleSize, heroText, 700)
        baseline += (titleSize * 1.16).toInt()
    }

    val afterTitleTop = baseline - (titleSize * 0.9).toInt() + 4
    val bottomLimit = rect.y + rect.h - pad

    if (ctx.items.isNotEmpty() && bottomLimit - afterTitleTop >= 10) {
        if (rect.h >= 136) {
            val chipH = if (rect.h >= 190) 24 else 20
            val fs = if (chipH >= 24) 10.5 else 9.0
            val gap = 6
            var cursorX = rect.x + pad
            var cursorY = afterTitleTop
            var drawn = 0
            for (item in ctx.items.take(4)) {
                val chipW = (dynTextWidth(item, fs) + 20).toInt().coerceAtMost(textMaxW)
                if (cursorX + chipW > rect.x + pad + textMaxW && cursorX > rect.x + pad) {
                    cursorX = rect.x + pad
                    cursorY += chipH + gap
                }
                if (cursorY + chipH > bottomLimit) break
                canvas.rect(cursorX, cursorY, chipW, chipH, rx = chipH / 2, fill = heroText, fillOpacity = 0.16, stroke = heroText, strokeOpacity = 0.42, strokeWidth = 0.8)
                val label = dynFitText(item, fs, chipW - 14)
                canvas.text(cursorX + chipW / 2, cursorY + chipH / 2 + (fs * 0.34).toInt(), label, fs, heroText, 600, anchor = "middle")
                cursorX += chipW + gap
                drawn++
            }
            if (drawn == 0) {
                val joined = dynFitText(ctx.items.joinToString(" · "), 10.0, textMaxW)
                canvas.text(rect.x + pad, bottomLimit.coerceAtMost(baseline + 2), joined, 10.0, heroText, 500)
            }
        } else {
            val lineSize = if (rect.w >= 300) 10.0 else 8.5
            val joined = dynFitText(ctx.items.joinToString(" · "), lineSize, textMaxW)
            val lineY = (baseline + 1).coerceAtMost(bottomLimit).coerceAtLeast(rect.y + pad + 9)
            canvas.text(rect.x + pad, lineY, joined, lineSize, heroText, 500)
        }
    }

    if (hasArt) {
        val artRect = DynSvgRect(
            x = rect.x + rect.w - pad - artW,
            y = rect.y + pad,
            w = artW,
            h = (rect.h - pad * 2).coerceAtLeast(24),
        )
        val artRadius = (theme.cardRadius - 4).coerceIn(8, 24)
        canvas.rect(artRect.x, artRect.y, artRect.w, artRect.h, rx = artRadius, fill = theme.background, fillOpacity = 0.96)
        val innerArt = artRect.inset(3)
        val variant = dynSceneVariant("${ctx.title}|${ctx.pageTitle}", ctx.blockIndex)
        dynArtScene(canvas, theme, innerArt, variant, ctx.blockIndex + 1, (artRadius - 2).coerceAtLeast(4))
        canvas.rect(artRect.x, artRect.y, artRect.w, artRect.h, rx = artRadius, fill = "none", stroke = heroText, strokeWidth = 1.0, strokeOpacity = 0.34)
    }
}

private fun dynRenderGalleryBlock(ctx: DynBlockContext) {
    val canvas = ctx.canvas
    val theme = ctx.theme
    val rect = ctx.rect
    val pad = dynBlockPadding(rect)
    dynDrawCardBase(ctx)
    val headerSize = when {
        rect.h >= 230 -> 16.0
        rect.h >= 140 -> 13.5
        else -> 11.5
    }
    val headerH = dynDrawCardHeader(ctx, ctx.title, pad, headerSize)
    val inner = DynSvgRect(rect.x + pad, rect.y + pad + headerH, rect.w - pad * 2, rect.h - pad * 2 - headerH)
    if (inner.w < 16 || inner.h < 14) return
    val captions = ctx.items.take(6)
    val count = if (captions.isEmpty()) 3 else captions.size
    val rows = when {
        inner.h < 88 -> 1
        count <= 3 -> 1
        inner.h < 200 -> 2
        else -> 2
    }
    val cols = ((count + rows - 1) / rows).coerceAtLeast(1)
    val gap = if (inner.w < 260) 6 else if (inner.w >= 620) 12 else 9
    val tileW = ((inner.w - gap * (cols - 1)) / cols).coerceAtLeast(12)
    val tileH = ((inner.h - gap * (rows - 1)) / rows).coerceAtLeast(10)
    val baseVariant = dynSceneVariant("${ctx.title}|${ctx.pageTitle}", ctx.blockIndex)
    val captionColor = theme.textOn(theme.artDeep, listOf(theme.background, theme.surface, theme.onAccent, "#FFFFFF"))
    for (index in 0 until count) {
        val col = index % cols
        val row = index / cols
        if (row >= rows) break
        val tx = inner.x + col * (tileW + gap)
        val ty = inner.y + row * (tileH + gap)
        val tileRect = DynSvgRect(tx, ty, tileW, tileH)
        val tileRadius = min(theme.cardRadius - 4, min(tileW, tileH) / 3).coerceAtLeast(4)
        val variant = (baseVariant + index) % 5
        dynArtScene(canvas, theme, tileRect, variant, ctx.blockIndex * 3 + index, tileRadius)
        canvas.rect(tx, ty, tileW, tileH, rx = tileRadius, fill = "none", stroke = theme.border, strokeWidth = 0.9, strokeOpacity = 0.65)
        val caption = captions.getOrNull(index) ?: continue
        if (tileH >= 24 && tileW >= 34) {
            val capH = if (tileH >= 72) 21 else 14
            val capInset = if (tileW >= 90) 5 else 3
            val capW = (tileW - capInset * 2).coerceAtLeast(8)
            canvas.rect(tx + capInset, ty + tileH - capH - capInset, capW, capH, rx = min(7, capH / 2), fill = theme.artDeep, fillOpacity = 0.68)
            val fs = if (capH >= 20) 10.0 else if (capH >= 15) 8.5 else 7.5
            val label = dynFitText(caption, fs, capW - 8)
            canvas.text(tx + tileW / 2, ty + tileH - capInset - capH / 2 + (fs * 0.34).toInt(), label, fs, captionColor, 600, anchor = "middle")
        }
    }
}

private fun dynRenderFiltersBlock(ctx: DynBlockContext) {
    val canvas = ctx.canvas
    val theme = ctx.theme
    val rect = ctx.rect
    val pad = dynBlockPadding(rect)
    dynDrawCardBase(ctx)
    val headerSize = when {
        rect.h >= 220 -> 16.0
        rect.h >= 130 -> 13.5
        else -> 11.5
    }
    val headerH = dynDrawCardHeader(ctx, ctx.title, pad, headerSize)
    val innerX = rect.x + pad
    val innerW = (rect.w - pad * 2).coerceAtLeast(16)
    var cursorY = rect.y + pad + headerH
    val bottom = rect.y + rect.h - pad

    if (rect.h >= 158 && rect.w >= 250 && bottom - cursorY >= 74) {
        val searchH = if (rect.h >= 230) 34 else 28
        val searchRect = DynSvgRect(innerX, cursorY, innerW, searchH)
        dynDrawSearchField(canvas, theme, searchRect, "搜索")
        cursorY += searchH + if (rect.h >= 230) 12 else 8
    }

    if (ctx.items.isEmpty()) {
        val barH = (bottom - cursorY).coerceAtMost(46)
        if (barH >= 10) {
            canvas.rect(innerX, cursorY, (innerW * 0.42).toInt().coerceAtLeast(20), barH.coerceAtMost(12), rx = 6, fill = theme.surfaceAlt)
            canvas.rect(innerX, cursorY + barH.coerceAtMost(12) + 8, (innerW * 0.72).toInt().coerceAtLeast(24), 5, rx = 2, fill = theme.border, fillOpacity = 0.7)
        }
        return
    }

    val chipAreaH = (bottom - cursorY).coerceAtLeast(0)
    val chipH = when {
        chipAreaH >= 74 -> 26
        chipAreaH >= 48 -> 23
        chipAreaH >= 30 -> 20
        else -> 17
    }
    val fs = when {
        chipH >= 25 -> 10.5
        chipH >= 21 -> 9.5
        else -> 8.2
    }
    val gap = if (innerW < 240) 5 else 7
    val maxPerRow = when {
        ctx.items.size >= 5 && chipAreaH < 72 -> 3
        ctx.items.size >= 4 && chipAreaH < 54 -> 2
        else -> ctx.items.size
    }.coerceAtLeast(1)
    val maxChipW = ((innerW - gap * (maxPerRow - 1)) / maxPerRow).coerceAtLeast(22)
    var chipX = innerX
    var chipY = cursorY
    var drawn = 0
    for (item in ctx.items.take(6)) {
        val minChipW = min(26, maxChipW)
        val wantedW = (dynTextWidth(item, fs) + if (chipH >= 24) 22 else 16).toInt().coerceIn(minChipW, maxChipW)
        if (chipX + wantedW > innerX + innerW && chipX > innerX) {
            chipX = innerX
            chipY += chipH + gap
        }
        if (chipY + chipH > bottom) break
        dynDrawChip(canvas, theme, DynSvgRect(chipX, chipY, wantedW, chipH), item, selected = drawn == 0, fontSize = fs)
        chipX += wantedW + gap
        drawn++
    }

    val afterChips = chipY + chipH + if (drawn > 0) 8 else 0
    val previewH = (bottom - afterChips).coerceAtMost(54)
    if (previewH >= 26 && rect.w >= 250) {
        val previewRect = DynSvgRect(innerX, afterChips, innerW, previewH)
        canvas.rect(previewRect.x, previewRect.y, previewRect.w, previewRect.h, rx = min(theme.chipRadius, previewH / 2).coerceAtLeast(6), fill = theme.accentSoft)
        val thumbSize = (previewH - 12).coerceIn(14, 34)
        val thumbRect = DynSvgRect(previewRect.x + 6, previewRect.y + (previewH - thumbSize) / 2, thumbSize, thumbSize)
        dynArtScene(canvas, theme, thumbRect, dynSceneVariant(ctx.title, ctx.blockIndex + 2), ctx.blockIndex + 2, min(theme.cardRadius / 2, thumbSize / 3))
        val textX = thumbRect.right + 9
        val textW = (previewRect.right - 10 - textX).coerceAtLeast(16)
        val label = dynFitText(ctx.items.first(), 10.5, textW)
        val baseY = previewRect.cy - 2
        canvas.text(textX, baseY, label, 10.5, theme.ink, 600)
        canvas.rect(textX, baseY + 7, (textW * 0.62f).toInt().coerceAtLeast(12), 4, rx = 2, fill = theme.accent, fillOpacity = 0.42)
    }
}

private fun dynDrawSearchField(
    canvas: DynSvgCanvas,
    theme: DynTheme,
    rect: DynSvgRect,
    placeholder: String,
) {
    val rx = if (theme.isIos) rect.h / 2 else min(theme.inputRadius, rect.h / 2)
    if (theme.isIos) {
        val track = canvas.verticalGradient("iosGlassTrack", theme.surface, theme.surfaceAlt)
        val rim = canvas.verticalGradient("iosGlassRim", "#FFFFFF", theme.border)
        canvas.rect(rect.x, rect.y, rect.w, rect.h, rx = rx, fill = track, stroke = rim, strokeWidth = 1.1)
    } else if (theme.isMaterial) {
        canvas.rect(rect.x, rect.y, rect.w, rect.h, rx = rx, fill = theme.background, stroke = theme.border, strokeWidth = 1.4)
    } else {
        canvas.rect(rect.x, rect.y, rect.w, rect.h, rx = rx, fill = theme.surfaceAlt, stroke = theme.border, strokeWidth = 1.0)
    }
    val iconColor = if (theme.isMaterial) theme.accent else theme.muted
    val iconCx = rect.x + min(18, rect.h / 2)
    val iconCy = rect.cy
    val iconR = (rect.h * 0.14).toInt().coerceIn(3, 5)
    canvas.circle(iconCx - 1, iconCy - 1, iconR, fill = "none", stroke = iconColor, strokeWidth = 1.4)
    canvas.line(iconCx + iconR - 2, iconCy + iconR - 2, iconCx + iconR + 2, iconCy + iconR + 2, iconColor, 1.4, lineCap = "round")
    val fs = if (rect.h >= 30) 11.0 else 9.5
    val textX = iconCx + iconR + 10
    val label = dynFitText(placeholder, fs, (rect.right - 12 - textX).coerceAtLeast(12))
    canvas.text(textX, rect.cy + (fs * 0.34).toInt(), label, fs, theme.muted, 500)
}

private fun dynRenderListBlock(ctx: DynBlockContext) {
    val canvas = ctx.canvas
    val theme = ctx.theme
    val rect = ctx.rect
    val pad = dynBlockPadding(rect)
    dynDrawCardBase(ctx)
    val headerSize = when {
        rect.h >= 220 -> 16.0
        rect.h >= 130 -> 13.5
        else -> 11.5
    }
    val headerH = dynDrawCardHeader(ctx, ctx.title, pad, headerSize)
    val content = DynSvgRect(rect.x + pad, rect.y + pad + headerH, rect.w - pad * 2, rect.h - pad * 2 - headerH)
    if (content.w < 20 || content.h < 12) return
    val items = ctx.items
    if (items.isEmpty()) {
        val rows = 3.coerceAtMost((content.h / 18).coerceAtLeast(1))
        val rowH = content.h / rows
        for (index in 0 until rows) {
            val ry = content.y + index * rowH
            val thumb = (rowH - 6).coerceIn(10, 34)
            val thumbRect = DynSvgRect(content.x + 2, ry + (rowH - thumb) / 2, thumb, thumb)
            dynArtScene(canvas, theme, thumbRect, (ctx.blockIndex + index) % 5, index, min(theme.cardRadius / 2, thumb / 3))
            canvas.rect(thumbRect.right + 9, ry + rowH / 2 - 5, (content.w * 0.44f).toInt().coerceAtLeast(18), 5, rx = 2, fill = theme.border, fillOpacity = 0.72)
            canvas.rect(thumbRect.right + 9, ry + rowH / 2 + 3, (content.w * 0.26f).toInt().coerceAtLeast(12), 4, rx = 2, fill = theme.surfaceAlt)
        }
        return
    }
    val twoColumns = items.size >= 4 && content.h < 170 && content.w >= 250
    if (twoColumns) {
        val colGap = if (content.w >= 360) 14 else 8
        val colW = (content.w - colGap) / 2
        val leftCount = (items.size + 1) / 2
        val rightCount = items.size - leftCount
        val maxRows = maxOf(leftCount, rightCount).coerceAtLeast(1)
        val rowH = (content.h / maxRows).coerceAtLeast(8)
        for (index in items.indices) {
            val col = if (index < leftCount) 0 else 1
            val rowIndex = if (col == 0) index else index - leftCount
            val cell = DynSvgRect(content.x + col * (colW + colGap), content.y + rowIndex * rowH, colW, rowH)
            dynDrawListRow(ctx, cell, items[index], index, isLast = rowIndex == (if (col == 0) leftCount else rightCount) - 1)
        }
    } else {
        val rowH = (content.h / items.size).coerceAtLeast(8)
        for (index in items.indices) {
            val cell = DynSvgRect(content.x, content.y + index * rowH, content.w, rowH)
            dynDrawListRow(ctx, cell, items[index], index, isLast = index == items.lastIndex)
        }
    }
}

private fun dynDrawListRow(
    ctx: DynBlockContext,
    cell: DynSvgRect,
    rawItem: String,
    index: Int,
    isLast: Boolean,
) {
    val canvas = ctx.canvas
    val theme = ctx.theme
    val selected = index == 0
    val rowH = cell.h
    if (rowH < 8) return
    if (selected) {
        canvas.rect(cell.x, cell.y + 1, cell.w, (cell.h - 2).coerceAtLeast(1), rx = min(theme.chipRadius, rowH / 2).coerceAtLeast(3), fill = theme.accentSoft)
        if (rowH >= 18) {
            canvas.rect(cell.x + 2, cell.y + rowH / 2 - (rowH * 0.28f).toInt().coerceAtLeast(3), 3, (rowH * 0.56f).toInt().coerceAtLeast(6), rx = 2, fill = theme.accent)
        }
    }
    val thumbSize = (rowH - 8).coerceIn(8, 46)
    val leftInset = if (selected) 10 else 4
    val thumbRect = DynSvgRect(cell.x + leftInset, cell.y + (rowH - thumbSize) / 2, thumbSize, thumbSize)
    if (thumbSize >= 8) {
        dynArtScene(canvas, theme, thumbRect, (dynSceneVariant(ctx.title, ctx.blockIndex) + index) % 5, index + ctx.blockIndex, min(theme.cardRadius / 2, thumbSize / 3).coerceAtLeast(2))
    }
    val rightTextW = if (rowH >= 24) 24 else 4
    val textX = thumbRect.right + if (rowH >= 26) 9 else 5
    val textW = (cell.right - 6 - rightTextW - textX).coerceAtLeast(10)
    val fs = when {
        rowH >= 48 -> 13.0
        rowH >= 34 -> 11.5
        rowH >= 24 -> 10.0
        rowH >= 17 -> 8.6
        else -> 7.4
    }
    val labelW = textW.coerceAtLeast(8)
    val label = dynFitText(rawItem, fs, labelW)
    val baseline = cell.cy + (fs * 0.34).toInt()
    canvas.text(textX, baseline, label, fs, theme.ink, if (selected) 700 else 500)
    if (rowH >= 24) {
        val number = (index + 1).toString().padStart(2, '0')
        canvas.text(cell.right - 6, baseline, number, min(fs - 1.2, 9.0).coerceAtLeast(7.0), if (selected) theme.accent else theme.muted, 600, anchor = "end")
    }
    if (!isLast && !selected && rowH >= 16) {
        canvas.line(cell.x + 6, cell.bottom - 1, cell.right - 6, cell.bottom - 1, theme.border, 0.8, 0.65)
    }
}

private fun dynRenderStatsBlock(ctx: DynBlockContext) {
    val canvas = ctx.canvas
    val theme = ctx.theme
    val rect = ctx.rect
    val pad = dynBlockPadding(rect)
    dynDrawCardBase(ctx)
    val headerSize = when {
        rect.h >= 220 -> 16.0
        rect.h >= 130 -> 13.5
        else -> 11.5
    }
    val headerH = dynDrawCardHeader(ctx, ctx.title, pad, headerSize)
    val content = DynSvgRect(rect.x + pad, rect.y + pad + headerH, rect.w - pad * 2, rect.h - pad * 2 - headerH)
    if (content.w < 20 || content.h < 14) return
    val labels = if (ctx.items.isEmpty()) listOf(ctx.title) else ctx.items.take(6)
    val count = labels.size
    val cols = when {
        count == 1 -> 1
        count == 2 -> 2
        content.w >= 520 && count >= 4 -> 4
        count >= 5 -> 3
        count == 3 -> if (content.w >= 280) 3 else 2
        else -> min(count, 3)
    }.coerceAtLeast(1)
    val rows = ((count + cols - 1) / cols).coerceAtLeast(1)
    val gap = if (content.w < 250) 6 else 9
    val tileW = ((content.w - gap * (cols - 1)) / cols).coerceAtLeast(18)
    val tileH = ((content.h - gap * (rows - 1)) / rows).coerceAtLeast(8)
    for (index in 0 until count) {
        val col = index % cols
        val row = index / cols
        val tx = content.x + col * (tileW + gap)
        val ty = content.y + row * (tileH + gap)
        val tile = DynSvgRect(tx, ty, tileW, tileH)
        val primary = index == 0
        val tileFill = when {
            primary -> theme.accent
            index % 2 == 1 -> theme.surfaceAlt
            else -> theme.accentSoft
        }
        val valueColor = if (primary) theme.onAccent else theme.accent
        val labelColor = if (primary) theme.onAccent else theme.ink
        canvas.rect(tile.x, tile.y, tile.w, tile.h, rx = min(theme.chipRadius + 4, tile.h / 2).coerceAtLeast(5), fill = tileFill, stroke = if (primary) null else theme.border, strokeWidth = 0.8)
        val label = labels[index]
        val value = dynStatValue(label, index, ctx.blockIndex)
        val innerPad = if (tileW < 100 || tileH < 50) 7 else 11
        val valueMaxW = (tile.w - innerPad * 2).coerceAtLeast(12)
        if (tile.h >= 46) {
            val valueSize = when {
                tile.h >= 104 -> 28.0
                tile.h >= 72 -> 22.0
                tile.h >= 56 -> 18.0
                else -> 15.0
            }
            val fittedValue = dynFitText(value, valueSize, valueMaxW)
            canvas.text(tile.x + innerPad, tile.y + innerPad + (valueSize * 0.82).toInt(), fittedValue, valueSize, valueColor, 800)
            val labelSize = when {
                tile.h >= 90 -> 11.0
                tile.h >= 64 -> 10.0
                else -> 8.8
            }
            val labelY = (tile.y + innerPad + (valueSize * 0.82).toInt() + labelSize.toInt() + 5).coerceAtMost(tile.bottom - 5)
            val fittedLabel = dynFitText(label, labelSize, valueMaxW)
            canvas.text(tile.x + innerPad, labelY, fittedLabel, labelSize, labelColor, 500, fillOpacity = if (primary) 0.86 else 0.84)
            if (tileW >= 126 && tile.h >= 58) {
                val bars = 5
                val barW = 4
                val barGap = 3
                val totalW = bars * barW + (bars - 1) * barGap
                val startX = tile.right - innerPad - totalW
                val maxBarH = (tile.h * 0.32).toInt().coerceIn(10, 34)
                val baseY = tile.bottom - innerPad
                repeat(bars) { bar ->
                    val factor = 0.34 + ((dynHash("$value-$bar-${ctx.blockIndex}") % 60) / 100.0)
                    val bh = (maxBarH * factor).toInt().coerceAtLeast(3)
                    val bx = startX + bar * (barW + barGap)
                    canvas.rect(bx, baseY - bh, barW, bh, rx = 2, fill = if (primary) theme.onAccent else theme.accent, fillOpacity = if (primary) 0.56 else 0.72)
                }
            }
        } else {
            val valueSize = (tile.h * 0.44).coerceIn(6.0, 14.0)
            val fittedValue = dynFitText(value, valueSize, (tile.w * 0.46).toInt().coerceAtLeast(8))
            val baseline = tile.cy + (valueSize * 0.34).toInt()
            canvas.text(tile.x + innerPad, baseline, fittedValue, valueSize, valueColor, 800)
            val valueW = dynTextWidth(fittedValue, valueSize).toInt()
            val labelX = tile.x + innerPad + valueW + 5
            val labelW = (tile.right - innerPad - labelX).coerceAtLeast(6)
            val labelSize = (tile.h * 0.32).coerceIn(5.5, 10.0)
            val fittedLabel = dynFitText(label, labelSize, labelW)
            canvas.text(labelX, tile.cy + (labelSize * 0.34).toInt(), fittedLabel, labelSize, labelColor, 500, fillOpacity = 0.86)
        }
    }
}

private fun dynStatValue(label: String, index: Int, seed: Int): String {
    Regex("""-?\d+(?:\.\d+)?\s*%""").find(label)?.let { return it.value.replace(" ", "") }
    Regex("""[¥￥$]\s?\d+(?:[.,]\d+)?""").find(label)?.let { return it.value.replace(" ", "") }
    Regex("""(?<![\dA-Za-z])\d+(?:\.\d+)?(?![\dA-Za-z])""").find(label)?.let { return it.value }
    val base = 34 + Math.floorMod(dynHash(label) + index * 11 + seed * 7, 61)
    return "$base%"
}

private fun dynRenderChartBlock(ctx: DynBlockContext) {
    val canvas = ctx.canvas
    val theme = ctx.theme
    val rect = ctx.rect
    val pad = dynBlockPadding(rect)
    dynDrawCardBase(ctx)
    val headerSize = when {
        rect.h >= 220 -> 16.0
        rect.h >= 130 -> 13.5
        else -> 11.5
    }
    val headerH = dynDrawCardHeader(ctx, ctx.title, pad, headerSize)
    val legendY = rect.y + pad + (headerSize * 0.4).toInt()
    val legendX = rect.right - pad
    canvas.circle(legendX - 8, legendY, 3, fill = theme.accent)
    canvas.circle(legendX - 20, legendY, 3, fill = theme.muted)

    val contentTop = rect.y + pad + headerH
    val contentBottom = rect.y + rect.h - pad
    val contentW = (rect.w - pad * 2).coerceAtLeast(24)
    if (contentBottom - contentTop < 16) return
    val labels = if (ctx.items.isEmpty()) {
        (1..5).map { it.toString().padStart(2, '0') }
    } else {
        ctx.items.take(6)
    }
    val labelFs = when {
        contentW < 220 -> 7.0
        contentW < 320 -> 8.0
        else -> 9.2
    }
    val showXLabels = contentBottom - contentTop >= 46 && contentW >= 90
    val xLabelSpace = if (showXLabels) (labelFs.toInt() + 6) else 0
    val showYLabels = contentW >= 190 && contentBottom - contentTop >= 70
    val yLabelSpace = if (showYLabels) 24 else 0
    val plotLeft = rect.x + pad + yLabelSpace
    val plotRight = rect.right - pad
    val plotTop = contentTop + 4
    val plotBottom = contentBottom - xLabelSpace
    val plotW = (plotRight - plotLeft).coerceAtLeast(20)
    val plotH = (plotBottom - plotTop).coerceAtLeast(14)

    repeat(4) { gridIndex ->
        val gy = plotTop + (plotH * gridIndex / 3.0).toInt()
        canvas.line(plotLeft, gy, plotRight, gy, theme.border, 0.8, if (gridIndex == 3) 0.85 else 0.45)
        if (showYLabels) {
            val value = 100 - gridIndex * 33
            canvas.text(rect.x + pad, gy + 3, value.toString(), labelFs - 0.8, theme.muted, 500)
        }
    }

    val pointCount = (labels.size + 2).coerceIn(5, 8)
    val seed = dynHash("${ctx.title}|${ctx.pageTitle}|${ctx.items.joinToString("|")}")
    val primary = dynChartSeries(plotLeft, plotTop, plotW, plotH, pointCount, seed + ctx.blockIndex)
    val secondary = dynChartSeries(plotLeft, plotTop, plotW, plotH, pointCount, seed + 97 + ctx.blockIndex)
    val primaryLine = dynPolyline(primary)
    val areaPath = "$primaryLine L ${primary.last().first} $plotBottom L ${primary.first().first} $plotBottom Z"
    val areaColor = canvas.verticalGradient("dynChartArea", theme.accent, theme.background)
    canvas.path(areaPath, fill = areaColor, fillOpacity = 0.26)
    canvas.path(dynPolyline(secondary), fill = "none", stroke = theme.muted, strokeWidth = 1.6, strokeOpacity = 0.66, lineCap = "round", lineJoin = "round")
    canvas.path(primaryLine, fill = "none", stroke = theme.accent, strokeWidth = if (plotH >= 70) 2.6 else 2.0, lineCap = "round", lineJoin = "round")
    primary.forEachIndexed { index, point ->
        val radius = if (index == primary.lastIndex) 4 else 2
        canvas.circle(point.first, point.second, radius, fill = if (index == primary.lastIndex) theme.accent else theme.surface, stroke = theme.accent, strokeWidth = 1.6)
    }
    val last = primary.last()
    canvas.line(last.first, last.second, last.first, plotBottom, theme.accent, 1.0, 0.28)

    if (showXLabels) {
        val slotW = plotW.toDouble() / labels.size
        labels.forEachIndexed { index, label ->
            val centerX = (plotLeft + slotW * (index + 0.5)).toInt()
            val maxW = (slotW - 4).toInt().coerceAtLeast(12)
            val fitted = dynFitText(label, labelFs, maxW)
            canvas.text(centerX, plotBottom + labelFs.toInt() + 4, fitted, labelFs, theme.muted, 500, anchor = "middle")
        }
    }
}

private fun dynChartSeries(
    left: Int,
    top: Int,
    width: Int,
    height: Int,
    count: Int,
    seed: Int,
): List<Pair<Int, Int>> {
    val points = ArrayList<Pair<Int, Int>>(count)
    for (index in 0 until count) {
        val raw = Math.floorMod(dynHash("$seed-$index"), 1000) / 999.0
        val trend = 0.18 + 0.62 * raw + (index % 3) * 0.04
        val ratio = trend.coerceIn(0.12, 0.94)
        val x = left + (width * index / (count - 1).coerceAtLeast(1))
        val y = top + (height * (1.0 - ratio)).toInt()
        points += x to y
    }
    return points
}

private fun dynPolyline(points: List<Pair<Int, Int>>): String = buildString {
    points.forEachIndexed { index, point ->
        if (index == 0) append("M ") else append(" L ")
        append(point.first).append(' ').append(point.second)
    }
}
