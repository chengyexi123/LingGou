package com.linggou.app.feature.project

import kotlin.math.min

internal fun dynRenderFormBlock(ctx: DynBlockContext) {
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
    val innerW = (rect.w - pad * 2).coerceAtLeast(24)
    val bottom = rect.y + rect.h - pad
    val contentTop = rect.y + pad + headerH
    val btnH = when {
        rect.h >= 200 -> 42
        rect.h >= 140 -> 34
        rect.h >= 100 -> 26
        else -> 20
    }
    val buttonRect = DynSvgRect(innerX, bottom - btnH, innerW, btnH)
    val fields = if (ctx.items.isEmpty()) listOf(ctx.title) else ctx.items.take(6)
    val gapAfterHeader = if (rect.h >= 150) 8 else 5
    val fieldTop = contentTop
    val fieldBottom = (bottom - btnH - gapAfterHeader).coerceAtLeast(fieldTop + 8)
    val fieldAreaH = fieldBottom - fieldTop

    val rowGapBase = if (fieldAreaH >= 90) 7 else if (fieldAreaH >= 36) 4 else 2
    val minRowH = 10
    val maxRows = ((fieldAreaH + rowGapBase) / (minRowH + rowGapBase)).coerceAtLeast(1)
    var cols = 1
    if (fields.size > maxRows && innerW >= 120) {
        cols = ((fields.size + maxRows - 1) / maxRows).coerceIn(2, 3)
    }
    if (fields.size >= 4 && innerW >= 220 && cols < 2) cols = 2
    val rows = ((fields.size + cols - 1) / cols).coerceAtLeast(1)
    val colGap = if (innerW < 240) 5 else 10
    val cellW = ((innerW - colGap * (cols - 1)) / cols).coerceAtLeast(16)
    val rowH = (fieldAreaH / rows).coerceAtLeast(6)
    val rowGap = rowGapBase.coerceAtMost((rowH / 4).coerceAtLeast(0))
    val fieldH = (rowH - rowGap).coerceIn(6, if (rect.h >= 200) 46 else 38)

    fields.forEachIndexed { index, label ->
        val col = index % cols
        val row = index / cols
        val fx = innerX + col * (cellW + colGap)
        val cellY = fieldTop + row * rowH
        val fy = cellY + ((rowH - fieldH) / 2).coerceAtLeast(0)
        val fieldRect = DynSvgRect(fx, fy, cellW, fieldH)
        dynDrawFormField(ctx, fieldRect, label, index, compact = fieldH < 26 || rowH < 26)
    }

    val actionLabel = if (ctx.title.length <= 6) ctx.title else "确认提交"
    dynDrawPillButton(canvas, theme, buttonRect, actionLabel, filled = true)
}

private fun dynDrawFormField(
    ctx: DynBlockContext,
    fieldRect: DynSvgRect,
    rawLabel: String,
    index: Int,
    compact: Boolean,
) {
    val canvas = ctx.canvas
    val theme = ctx.theme
    val label = dynCleanText(rawLabel)
    val rxBase = if (theme.isIos) min(theme.inputRadius, fieldRect.h / 2) else min(theme.inputRadius, fieldRect.h / 2 - 1).coerceAtLeast(3)
    val fs = when {
        fieldRect.h >= 34 -> 10.5
        fieldRect.h >= 24 -> 9.2
        else -> 7.8
    }
    when {
        theme.isIos -> {
            if (!compact && fieldRect.h >= 30) {
                val labelFs = when {
                    fieldRect.h >= 40 -> 9.5
                    else -> 8.5
                }
                canvas.text(fieldRect.x + 5, fieldRect.y + labelFs.toInt() - 1, dynFitText(label, labelFs, fieldRect.w - 10), labelFs, theme.muted, 600)
                val box = DynSvgRect(fieldRect.x, fieldRect.y + labelFs.toInt() + 3, fieldRect.w, (fieldRect.h - labelFs.toInt() - 3).coerceAtLeast(12))
                val track = canvas.verticalGradient("iosGlassTrack", theme.surface, theme.surfaceAlt)
                val rim = canvas.verticalGradient("iosGlassRim", "#FFFFFF", theme.border)
                canvas.rect(box.x, box.y, box.w, box.h, rx = min(theme.inputRadius, box.h / 2), fill = track, stroke = rim, strokeWidth = 1.0)
                val innerFs = if (box.h >= 24) 9.5 else 8.0
                canvas.text(box.x + 12, box.cy + (innerFs * 0.34).toInt(), dynFitText("填写$label", innerFs, box.w - 24), innerFs, theme.muted, 500, fillOpacity = 0.86)
            } else {
                val track = canvas.verticalGradient("iosGlassTrack", theme.surface, theme.surfaceAlt)
                val rim = canvas.verticalGradient("iosGlassRim", "#FFFFFF", theme.border)
                canvas.rect(fieldRect.x, fieldRect.y, fieldRect.w, fieldRect.h, rx = min(theme.inputRadius, fieldRect.h / 2), fill = track, stroke = rim, strokeWidth = 1.0)
                val fitted = dynFitText(label, fs, fieldRect.w - 18)
                canvas.text(fieldRect.x + 9, fieldRect.cy + (fs * 0.34).toInt(), fitted, fs, theme.ink, 500)
            }
        }

        theme.isMaterial -> {
            if (!compact && fieldRect.h >= 30) {
                canvas.rect(fieldRect.x, fieldRect.y, fieldRect.w, fieldRect.h, rx = rxBase, fill = theme.background, stroke = theme.border, strokeWidth = 1.3)
                val notchFs = if (fieldRect.h >= 40) 8.8 else 8.0
                val fitted = dynFitText(label, notchFs, fieldRect.w - 30)
                val notchW = (dynTextWidth(fitted, notchFs).toInt() + 10).coerceAtMost(fieldRect.w - 16)
                canvas.rect(fieldRect.x + 10, fieldRect.y - 1, notchW, 5, rx = 1, fill = theme.surface)
                canvas.text(fieldRect.x + 14, fieldRect.y + 3, fitted, notchFs, theme.accent, 600)
                val innerFs = if (fieldRect.h >= 38) 10.0 else 8.8
                canvas.text(fieldRect.x + 12, fieldRect.cy + (innerFs * 0.34).toInt() + 3, dynFitText("填写$label", innerFs, fieldRect.w - 24), innerFs, theme.muted, 500)
            } else {
                canvas.rect(fieldRect.x, fieldRect.y, fieldRect.w, fieldRect.h, rx = rxBase, fill = theme.background, stroke = theme.border, strokeWidth = 1.1)
                val fitted = dynFitText(label, fs, fieldRect.w - 18)
                canvas.text(fieldRect.x + 9, fieldRect.cy + (fs * 0.34).toInt(), fitted, fs, theme.ink, 500)
            }
        }

        else -> {
            if (theme.isEditorial) {
                val fitted = dynFitText(label, fs, fieldRect.w - 16)
                canvas.text(fieldRect.x + 2, fieldRect.cy + (fs * 0.34).toInt() - 2, fitted, fs, theme.ink, 500)
                canvas.line(fieldRect.x, fieldRect.bottom - 3, fieldRect.right, fieldRect.bottom - 3, theme.border, 1.0)
                canvas.line(fieldRect.x, fieldRect.bottom - 3, fieldRect.x + (fieldRect.w * 0.34).toInt().coerceAtLeast(16), fieldRect.bottom - 3, theme.accent, 1.6)
            } else {
                canvas.rect(fieldRect.x, fieldRect.y, fieldRect.w, fieldRect.h, rx = rxBase, fill = theme.background, stroke = theme.border, strokeWidth = 1.1)
                val fitted = dynFitText(label, fs, fieldRect.w - 18)
                canvas.text(fieldRect.x + 9, fieldRect.cy + (fs * 0.34).toInt(), fitted, fs, theme.ink, 500)
            }
        }
    }
}

internal fun dynRenderPlayerBlock(ctx: DynBlockContext) {
    val canvas = ctx.canvas
    val theme = ctx.theme
    val rect = ctx.rect
    val pad = dynBlockPadding(rect)
    val cardEnd = dynMixHex(theme.ink, theme.accent, if (theme.isDark) 0.18 else 0.12)
    val cardGradient = canvas.gradient("dynPlayerBg", listOf(0.0 to theme.ink, 1.0 to cardEnd), diagonal = true)
    canvas.rect(rect.x, rect.y, rect.w, rect.h, rx = theme.cardRadius, fill = cardGradient)
    val textColor = theme.textOn(theme.ink, listOf(theme.background, theme.surface, theme.onAccent, "#FFFFFF", "#000000"))
    val inner = DynSvgRect(rect.x + pad, rect.y + pad, rect.w - pad * 2, rect.h - pad * 2)
    if (inner.w < 30 || inner.h < 24) return
    val horizontal = (inner.w >= 420 && inner.w >= (inner.h * 1.18).toInt()) ||
        inner.w >= inner.h * 2
    if (horizontal) {
        dynRenderPlayerHorizontal(ctx, inner, textColor)
    } else {
        dynRenderPlayerVertical(ctx, inner, textColor)
    }
}

private fun dynRenderPlayerHorizontal(ctx: DynBlockContext, inner: DynSvgRect, textColor: String) {
    val canvas = ctx.canvas
    val theme = ctx.theme
    var albumSize = minOf(inner.h, (inner.w * 0.34).toInt(), 280).coerceAtLeast(34)
    if (inner.w - (albumSize * 1.38).toInt() - 12 < 94) {
        albumSize = ((inner.w - 106) / 1.38).toInt().coerceAtLeast(28)
    }
    val album = DynSvgRect(inner.x, inner.y + (inner.h - albumSize) / 2, albumSize, albumSize)
    dynDrawAlbumAndVinyl(ctx, album, seed = ctx.blockIndex)
    val comboRight = album.right + (albumSize * 0.38).toInt()
    val textX = (comboRight + 12).coerceAtMost(inner.right - 40)
    val textW = (inner.right - textX).coerceAtLeast(24)
    val progressH = if (inner.h >= 64) 4 else 3
    val progressY = inner.bottom - progressH
    val controlsCompact = inner.h < 120 || textW < 190
    val playR = if (controlsCompact) 11 else 15
    val controlsW = when {
        inner.h >= 58 && textW >= 120 -> if (controlsCompact) 64 else 92
        else -> 0
    }
    val itemMaxW = (textW - if (controlsW > 0) controlsW + 6 else 0).coerceAtLeast(24)
    val titleSize = when {
        inner.h >= 240 -> 21.0
        inner.h >= 150 -> 16.0
        inner.h >= 105 -> 13.5
        inner.h >= 80 -> 11.8
        else -> 10.4
    }
    val titleMaxW = if (controlsW > 0) (textW - controlsW - 6).coerceAtLeast(itemMaxW) else textW
    val titleLines = dynWrapText(ctx.title, titleSize, titleMaxW, if (inner.h >= 110) 2 else 1)
    var baseline = inner.y + (titleSize * 0.86).toInt()
    titleLines.forEach { line ->
        canvas.text(textX, baseline, line, titleSize, textColor, 700)
        baseline += (titleSize * 1.16).toInt()
    }
    val items = ctx.items
    val maxItemLines = when {
        inner.h >= 230 -> 4
        inner.h >= 150 -> 3
        inner.h >= 105 -> 2
        inner.h >= 82 -> 1
        else -> 0
    }.coerceAtMost(items.size)
    val itemSize = when {
        inner.h >= 180 -> 10.8
        inner.h >= 110 -> 9.6
        else -> 9.0
    }
    var itemBaseline = baseline + (titleSize * 0.28).toInt() + itemSize.toInt()
    for (index in 0 until maxItemLines) {
        if (itemBaseline > inner.bottom - 18) break
        val label = dynFitText(items[index], itemSize, itemMaxW)
        canvas.text(textX, itemBaseline, label, itemSize, textColor, if (index == 0) 600 else 500, fillOpacity = if (index == 0) 0.94 else 0.66)
        itemBaseline += (itemSize + 5).toInt()
    }

    val waveH = if (inner.h >= 68) (inner.h * 0.20).toInt().coerceIn(10, 30) else 0
    val waveY = progressY - 10 - waveH
    val waveW = (textW - controlsW - 6).coerceAtLeast(0)
    val hasWave = waveH >= 8 && waveW >= 30
    if (hasWave) {
        val barCount = (waveW / 6).coerceIn(8, 36)
        val barStep = waveW / barCount
        val seed = dynHash("${ctx.title}|${ctx.items.joinToString("|")}")
        repeat(barCount) { index ->
            val factor = 0.20 + (Math.floorMod(dynHash("$seed-$index"), 100) / 100.0) * 0.80
            val bh = (waveH * factor).toInt().coerceAtLeast(2)
            val bx = textX + index * barStep
            if (bx + 2 <= textX + waveW) {
                canvas.rect(bx, waveY + (waveH - bh) / 2, 2, bh, rx = 1, fill = if (index < barCount * 0.36) theme.accent else textColor, fillOpacity = if (index < barCount * 0.36) 0.90 else 0.28)
            }
        }
    }
    if (controlsW > 0) {
        val controlsCenterX = inner.right - controlsW / 2
        val cy = if (hasWave) waveY + waveH / 2 else (progressY - 12 - playR).coerceAtLeast(inner.y + playR + 4)
        dynDrawPlayerControls(canvas, theme, controlsCenterX, cy, textColor, compact = controlsCompact)
    }
    val trackX = textX
    val trackW = (inner.right - trackX).coerceAtLeast(24)
    canvas.rect(trackX, progressY, trackW, progressH, rx = progressH / 2, fill = textColor, fillOpacity = 0.22)
    val playedW = (trackW * 0.36f).toInt().coerceAtLeast(4)
    canvas.rect(trackX, progressY, playedW, progressH, rx = progressH / 2, fill = theme.accent)
    val knobR = if (inner.h >= 80) 4 else 3
    canvas.circle((trackX + playedW).coerceIn(trackX + knobR, trackX + trackW - knobR), progressY + progressH / 2, knobR, fill = theme.accent, stroke = textColor, strokeWidth = 1.0, strokeOpacity = 0.55)
}

private fun dynRenderPlayerVertical(ctx: DynBlockContext, inner: DynSvgRect, textColor: String) {
    val canvas = ctx.canvas
    val theme = ctx.theme
    val playR = when {
        inner.h >= 190 && inner.w >= 240 -> 15
        inner.h >= 120 -> 12
        inner.h >= 82 -> 10
        else -> 8
    }
    val progressH = if (inner.h >= 54) 4 else 3
    val progressY = inner.bottom - progressH
    val hasControls = inner.h >= 58 && inner.w >= 70
    val controlsCy = progressY - 8 - playR
    val controlsTop = controlsCy - playR
    val albumLimitH = when {
        inner.h >= 110 -> (inner.h * 0.40).toInt()
        inner.h >= 70 -> (inner.h * 0.34).toInt()
        else -> (inner.h * 0.26).toInt()
    }
    var albumSize = minOf((inner.w * 0.34).toInt(), albumLimitH, 140)
    albumSize = min(albumSize, ((inner.w - 6) / 1.38).toInt().coerceAtLeast(8)).coerceAtLeast(8)
    val showAlbum = inner.h >= 56 && albumSize >= 18
    if (showAlbum) {
        val comboW = (albumSize * 1.38).toInt()
        val startX = inner.x + (inner.w - comboW) / 2
        val album = DynSvgRect(startX, inner.y + 2, albumSize, albumSize)
        dynDrawAlbumAndVinyl(ctx, album, seed = ctx.blockIndex + 3)
    }
    val albumBottom = if (showAlbum) inner.y + 2 + albumSize else inner.y
    var cursorY = albumBottom + if (inner.h >= 160) 8 else 4
    val textBottomLimit = (if (hasControls) controlsTop - 4 else progressY - 4).coerceAtLeast(inner.y + 8)

    val titleSize = when {
        inner.h >= 230 -> 20.0
        inner.h >= 190 -> 18.0
        inner.h >= 150 -> 15.5
        inner.h >= 118 -> 13.5
        inner.h >= 90 -> 11.8
        else -> 10.2
    }.coerceAtMost((inner.w * 0.13).coerceAtLeast(8.0))
    val title = dynFitText(ctx.title, titleSize, inner.w - 8)
    val titleBaseline = cursorY + (titleSize * 0.86).toInt()
    if (title.isNotBlank() && titleBaseline <= textBottomLimit) {
        canvas.text(inner.cx, titleBaseline, title, titleSize, textColor, 700, anchor = "middle")
        cursorY = titleBaseline + 2
    }

    val metaText = when {
        ctx.items.size >= 2 -> ctx.items.take(2).joinToString(" · ")
        ctx.items.size == 1 -> ctx.items[0]
        else -> ""
    }
    if (metaText.isNotBlank()) {
        val metaSize = when {
            inner.h >= 220 -> 11.8
            inner.h >= 140 -> 10.6
            inner.h >= 100 -> 9.8
            else -> 8.8
        }.coerceAtMost((inner.w * 0.095).coerceAtLeast(7.5))
        val metaBaseline = cursorY + (metaSize * 0.9).toInt() + 2
        if (metaBaseline <= textBottomLimit) {
            val meta = dynFitText(metaText, metaSize, inner.w - 16)
            canvas.text(inner.cx, metaBaseline, meta, metaSize, textColor, 500, anchor = "middle", fillOpacity = 0.72)
            cursorY = metaBaseline + 2
        }
    }

    val waveBandTop = cursorY + 6
    val waveBandBottom = if (hasControls) controlsTop - 8 else progressY - 10
    val waveBandH = waveBandBottom - waveBandTop
    if (waveBandH >= 10 && inner.w >= 110) {
        val waveH = min(waveBandH, 34)
        val waveTop = if (waveBandH <= 84) waveBandTop + (waveBandH - waveH) / 2 else waveBandTop
        val barCount = (inner.w / 7).coerceIn(10, 32)
        val step = inner.w / barCount
        val seed = dynHash("${ctx.title}|${ctx.items.joinToString("|")}")
        repeat(barCount) { index ->
            val factor = 0.20 + (Math.floorMod(dynHash("$seed-$index-${ctx.blockIndex}"), 100) / 100.0) * 0.80
            val bh = (waveH * factor).toInt().coerceAtLeast(2)
            val bx = inner.x + index * step
            if (bx + 2 <= inner.right) {
                val active = index < barCount * 0.36
                canvas.rect(bx, waveTop + (waveH - bh) / 2, 2, bh, rx = 1, fill = if (active) theme.accent else textColor, fillOpacity = if (active) 0.90 else 0.28)
            }
        }
    }

    if (hasControls) {
        dynDrawPlayerControls(canvas, theme, inner.cx, controlsCy, textColor, compact = playR <= 11)
    }
    val trackW = (inner.w * 0.82).toInt().coerceAtLeast(min(inner.w, 30))
    val trackX = inner.cx - trackW / 2
    canvas.rect(trackX, progressY, trackW, progressH, rx = progressH / 2, fill = textColor, fillOpacity = 0.22)
    val playedW = (trackW * 0.34f).toInt().coerceAtLeast(4)
    canvas.rect(trackX, progressY, playedW, progressH, rx = progressH / 2, fill = theme.accent)
    val knobR = if (inner.w >= 170) 4 else 3
    canvas.circle((trackX + playedW).coerceIn(trackX + knobR, trackX + trackW - knobR), progressY + progressH / 2, knobR, fill = theme.accent, stroke = textColor, strokeWidth = 1.0, strokeOpacity = 0.55)
}

private fun dynDrawAlbumAndVinyl(ctx: DynBlockContext, album: DynSvgRect, seed: Int) {
    val canvas = ctx.canvas
    val theme = ctx.theme
    val size = min(album.w, album.h)
    val vinylR = (size * 0.32).toInt().coerceAtLeast(3)
    val vinylCx = album.right + (vinylR * 0.15).toInt()
    val vinylCy = album.cy
    val grooveColor = theme.background
    canvas.circle(vinylCx, vinylCy, vinylR, fill = theme.artDeep)
    canvas.circle(vinylCx, vinylCy, (vinylR * 0.84).toInt().coerceAtLeast(3), fill = "none", stroke = grooveColor, strokeWidth = 0.8, strokeOpacity = 0.28)
    canvas.circle(vinylCx, vinylCy, (vinylR * 0.64).toInt().coerceAtLeast(2), fill = "none", stroke = grooveColor, strokeWidth = 0.8, strokeOpacity = 0.22)
    canvas.circle(vinylCx, vinylCy, (vinylR * 0.42).toInt().coerceAtLeast(2), fill = theme.accent)
    canvas.circle(vinylCx, vinylCy, (vinylR * 0.16).toInt().coerceAtLeast(1), fill = theme.background)
    val artRadius = min(theme.cardRadius, size / 4).coerceAtLeast(3)
    val variant = 4
    dynArtScene(canvas, theme, album, variant, seed + ctx.blockIndex, artRadius)
    canvas.rect(album.x, album.y, album.w, album.h, rx = artRadius, fill = "none", stroke = theme.background, strokeWidth = 1.0, strokeOpacity = 0.34)
}

private fun dynDrawPlayerControls(
    canvas: DynSvgCanvas,
    theme: DynTheme,
    cx: Int,
    cy: Int,
    textColor: String,
    compact: Boolean,
) {
    val playR = if (compact) 11 else 15
    val step = if (compact) playR + 12 else playR + 20
    val triH = (playR * 0.54).toInt().coerceAtLeast(3)
    val triW = (triH * 0.95).toInt().coerceAtLeast(3)
    val barW = (playR * 0.16).toInt().coerceAtLeast(2)
    val iconGap = (triW / 4).coerceAtLeast(1)
    val prevCx = cx - step
    val nextCx = cx + step
    // 上一曲：竖条 + 左向三角
    val prevBarX = prevCx - triW / 2 - iconGap - barW
    canvas.rect(prevBarX, cy - triH, barW, triH * 2, rx = barW / 2, fill = textColor, fillOpacity = 0.84)
    canvas.path(
        "M ${prevCx + triW / 2} ${cy - triH} L ${prevCx - triW / 2} $cy L ${prevCx + triW / 2} ${cy + triH} Z",
        fill = textColor,
        fillOpacity = 0.84,
    )
    // 下一曲：右向三角 + 竖条
    canvas.path(
        "M ${nextCx - triW / 2} ${cy - triH} L ${nextCx + triW / 2} $cy L ${nextCx - triW / 2} ${cy + triH} Z",
        fill = textColor,
        fillOpacity = 0.84,
    )
    canvas.rect(nextCx + triW / 2 + iconGap, cy - triH, barW, triH * 2, rx = barW / 2, fill = textColor, fillOpacity = 0.84)
    // 播放键
    canvas.circle(cx, cy, playR, fill = theme.accent)
    val t = (playR * 0.50).toInt().coerceAtLeast(3)
    canvas.path(
        "M ${cx - t * 0.42} ${cy - t * 0.86} L ${cx + t * 0.95} $cy L ${cx - t * 0.42} ${cy + t * 0.86} Z",
        fill = theme.onAccent,
    )
}

internal fun dynRenderCalendarBlock(ctx: DynBlockContext) {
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
    if (content.w < 28 || content.h < 20) return
    val events = ctx.items.take(6)
    val twoColumns = content.w >= 280 && events.isNotEmpty()
    if (twoColumns) {
        val gap = if (content.w >= 480) 14 else 8
        val calW = ((content.w - gap) * 0.56).toInt().coerceAtLeast(90)
        val calPanel = DynSvgRect(content.x, content.y, calW, content.h)
        val eventsPanel = DynSvgRect(calPanel.right + gap, content.y, content.w - calW - gap, content.h)
        val seed = dynHash("${ctx.title}|${ctx.pageTitle}") + ctx.blockIndex
        val inset = if (min(calPanel.w, calPanel.h) >= 70) 6 else 3
        dynDrawCalendarPanel(ctx, calPanel, events.size, seed)
        dynDrawCalendarGrid(canvas, theme, calPanel.inset(inset), seed)
        dynDrawEventsPanel(ctx, eventsPanel.inset(inset), events)
    } else {
        val panelGap = if (content.h >= 80) 6 else 3
        val calH = if (events.isEmpty()) content.h else (content.h * 0.62).toInt().coerceAtLeast(44)
        val calPanel = DynSvgRect(content.x, content.y, content.w, calH)
        dynDrawCalendarPanel(ctx, calPanel, events.size, dynHash("${ctx.title}|${ctx.pageTitle}") + ctx.blockIndex)
        val inset = if (min(calPanel.w, calPanel.h) >= 70) 5 else 3
        dynDrawCalendarGrid(canvas, theme, calPanel.inset(inset), dynHash("${ctx.title}|${ctx.pageTitle}") + ctx.blockIndex)
        if (events.isNotEmpty()) {
            val eventsTop = calPanel.bottom + panelGap
            val eventsPanel = DynSvgRect(content.x, eventsTop, content.w, (content.bottom - eventsTop).coerceAtLeast(12))
            dynDrawEventsPanel(ctx, eventsPanel.inset(2, 1), events)
        }
    }
}

private fun dynDrawCalendarPanel(ctx: DynBlockContext, panel: DynSvgRect, eventCount: Int, seed: Int) {
    val theme = ctx.theme
    ctx.canvas.rect(
        panel.x,
        panel.y,
        panel.w,
        panel.h,
        rx = min(theme.chipRadius + 4, min(panel.w, panel.h) / 2).coerceAtLeast(5),
        fill = theme.surfaceAlt,
        fillOpacity = 0.62,
        stroke = theme.border,
        strokeWidth = 0.8,
        strokeOpacity = 0.72,
    )
    if (eventCount < 0 || seed == Int.MIN_VALUE) return
}

private fun dynDrawCalendarGrid(
    canvas: DynSvgCanvas,
    theme: DynTheme,
    area: DynSvgRect,
    seed: Int,
) {
    if (area.w < 42 || area.h < 28) return
    val cellW = area.w / 7
    val compact = area.h < 64
    val labelFs = (cellW * 0.36).coerceIn(5.6, 9.0)
    val weekdayH = if (!compact) (labelFs.toInt() + 4) else 0
    val gridTop = area.y + weekdayH
    val cellH = ((area.h - weekdayH) / 5).coerceAtLeast(5)
    if (weekdayH > 0) {
        val weekDays = listOf("一", "二", "三", "四", "五", "六", "日")
        weekDays.forEachIndexed { index, day ->
            val cx = area.x + index * cellW + cellW / 2
            canvas.text(cx, area.y + labelFs.toInt(), day, labelFs, theme.muted, 600, anchor = "middle")
        }
    }
    val offset = Math.floorMod(seed, 4)
    val selectedDay = 4 + Math.floorMod(seed, 24)
    val eventDays = buildSet {
        add(selectedDay)
        if (seed % 2 == 0) add(((selectedDay + 4) % 28) + 1)
        if (seed % 3 == 0) add(((selectedDay + 9) % 28) + 1)
    }
    val maxRadius = (min(cellW, cellH) / 2 - 1).coerceAtLeast(1)
    val dayFs = min(labelFs, maxRadius * 1.18).coerceAtLeast(5.2)
    for (cell in 0 until 35) {
        val day = cell - offset + 1
        if (day !in 1..31) continue
        val col = cell % 7
        val row = cell / 7
        val cx = area.x + col * cellW + cellW / 2
        val cy = gridTop + row * cellH + cellH / 2
        val isSelected = day == selectedDay
        val hasEvent = day in eventDays
        if (isSelected) {
            canvas.circle(cx, cy, maxRadius, fill = theme.accent)
        } else if (hasEvent && maxRadius >= 3) {
            canvas.circle(cx, cy, maxRadius, fill = theme.accentSoft)
        }
        val color = when {
            isSelected -> theme.onAccent
            hasEvent -> theme.accent
            else -> theme.ink
        }
        val text = dynFitText(day.toString(), dayFs, cellW - 1)
        canvas.text(cx, cy + (dayFs * 0.34).toInt(), text, dayFs, color, if (isSelected) 700 else 500, anchor = "middle", fillOpacity = if (isSelected || hasEvent) null else 0.86)
    }
}

private fun dynDrawEventsPanel(
    ctx: DynBlockContext,
    area: DynSvgRect,
    events: List<String>,
) {
    if (events.isEmpty() || area.w < 20 || area.h < 12) return
    val canvas = ctx.canvas
    val theme = ctx.theme
    val gap = if (area.h >= 110) 6 else 3
    val rowH = ((area.h - gap * (events.size - 1)) / events.size).coerceAtLeast(8)
    events.forEachIndexed { index, event ->
        val rowY = area.y + index * (rowH + gap)
        if (rowY + rowH > area.bottom + 1) return@forEachIndexed
        val dotR = min(3, (rowH / 3).coerceAtLeast(1))
        val dotX = area.x + dotR + 1
        val dotY = rowY + rowH / 2
        val dotColor = if (index == 0) theme.accent else if (index % 2 == 1) theme.muted else theme.accentDeep
        canvas.circle(dotX, dotY, dotR, fill = dotColor)
        val fs = when {
            rowH >= 26 -> 11.0
            rowH >= 18 -> 9.6
            rowH >= 13 -> 8.4
            else -> 7.4
        }
        val textX = dotX + dotR + 6
        val textW = (area.right - textX).coerceAtLeast(10)
        if (rowH >= 20) {
            canvas.rect(area.x, rowY, area.w, rowH, rx = min(theme.chipRadius, rowH / 2).coerceAtLeast(4), fill = if (index == 0) theme.accentSoft else theme.surface, fillOpacity = if (index == 0) 0.92 else 0.55)
            canvas.circle(dotX, dotY, dotR, fill = dotColor)
        }
        val label = dynFitText(event, fs, textW - if (rowH >= 20) 4 else 0)
        canvas.text(textX, dotY + (fs * 0.34).toInt(), label, fs, theme.ink, if (index == 0) 700 else 500)
    }
}

internal fun dynRenderDetailBlock(ctx: DynBlockContext) {
    val canvas = ctx.canvas
    val theme = ctx.theme
    val rect = ctx.rect
    val pad = dynBlockPadding(rect)
    dynDrawCardBase(ctx)
    val content = DynSvgRect(rect.x + pad, rect.y + pad, rect.w - pad * 2, rect.h - pad * 2)
    if (content.w < 24 || content.h < 18) return
    val variant = dynSceneVariant("${ctx.title}|${ctx.pageTitle}", ctx.blockIndex)
    val seed = dynHash(ctx.title + ctx.items.joinToString("|")) + ctx.blockIndex
    when {
        content.w >= 450 && content.h >= 400 -> {
            val gap = if (content.w >= 720) 18 else 14
            val imageH = ((content.h * 68) / 100).coerceAtMost((content.h - gap - 16).coerceAtLeast(1))
            val imageRect = DynSvgRect(content.x, content.y, content.w, imageH)
            val imageRadius = min(theme.cardRadius - 4, min(imageRect.w, imageRect.h) / 5).coerceAtLeast(6)
            val artVariant = if (variant == 4) Math.floorMod(seed, 3) else variant
            dynArtScene(canvas, theme, imageRect, artVariant, seed, imageRadius)
            canvas.rect(imageRect.x, imageRect.y, imageRect.w, imageRect.h, rx = imageRadius, fill = "none", stroke = theme.border, strokeWidth = 0.9, strokeOpacity = 0.62)
            val textRect = DynSvgRect(content.x, imageRect.bottom + gap, content.w, (content.bottom - imageRect.bottom - gap).coerceAtLeast(16))
            dynDrawDetailText(ctx, textRect)
        }

        content.w >= 300 -> {
            val gap = if (content.w >= 520) 16 else 11
            val imageW = (content.w * if (content.h >= 220) 0.36 else 0.32).toInt().coerceIn(74, min(330, (content.w * 0.45).toInt()))
            val imageRect = DynSvgRect(content.x, content.y, imageW, content.h)
            dynArtScene(canvas, theme, imageRect, variant, seed, min(theme.cardRadius - 4, imageW / 4).coerceAtLeast(5))
            canvas.rect(imageRect.x, imageRect.y, imageRect.w, imageRect.h, rx = min(theme.cardRadius - 4, imageW / 4).coerceAtLeast(5), fill = "none", stroke = theme.border, strokeWidth = 0.9, strokeOpacity = 0.62)
            val textRect = DynSvgRect(imageRect.right + gap, content.y, (content.right - imageRect.right - gap).coerceAtLeast(30), content.h)
            dynDrawDetailText(ctx, textRect)
        }

        content.w >= 200 && content.h >= 150 -> {
            val gap = 8
            val imageH = (content.h * 0.42).toInt().coerceIn(52, 190)
            val imageRect = DynSvgRect(content.x, content.y, content.w, imageH)
            val imageRadius = min(theme.cardRadius - 4, min(imageRect.w, imageRect.h) / 3).coerceAtLeast(5)
            dynArtScene(canvas, theme, imageRect, variant, seed, imageRadius)
            canvas.rect(imageRect.x, imageRect.y, imageRect.w, imageRect.h, rx = imageRadius, fill = "none", stroke = theme.border, strokeWidth = 0.9, strokeOpacity = 0.62)
            val textRect = DynSvgRect(content.x, imageRect.bottom + gap, content.w, (content.bottom - imageRect.bottom - gap).coerceAtLeast(16))
            dynDrawDetailText(ctx, textRect)
        }

        else -> {
            val gap = 8
            val imageSize = min(content.h, (content.w * 0.36).toInt().coerceIn(34, 82))
                .coerceAtLeast(min(20, content.h))
                .coerceAtLeast(6)
            val imageRect = DynSvgRect(content.x, content.y + (content.h - imageSize) / 2, imageSize, imageSize)
            dynArtScene(canvas, theme, imageRect, variant, seed, min(theme.cardRadius - 4, imageSize / 3).coerceAtLeast(4))
            val textRect = DynSvgRect(imageRect.right + gap, content.y, (content.right - imageRect.right - gap).coerceAtLeast(24), content.h)
            dynDrawDetailText(ctx, textRect)
        }
    }
}

private fun dynDrawDetailText(ctx: DynBlockContext, textRect: DynSvgRect) {
    val canvas = ctx.canvas
    val theme = ctx.theme
    if (textRect.w < 18 || textRect.h < 10) return
    val compact = textRect.h < 96 || textRect.w < 190
    val titleSize = when {
        textRect.h >= 230 && textRect.w >= 320 -> 21.0
        textRect.h >= 160 && textRect.w >= 240 -> 17.0
        textRect.h >= 108 && textRect.w >= 170 -> 14.0
        textRect.h >= 72 && textRect.w >= 150 -> 12.2
        else -> 10.6
    }.coerceAtMost(textRect.w * 0.14)
    val markerW = if (titleSize >= 13) 3 else 2
    val titleX = textRect.x + markerW + 6
    val titleW = (textRect.right - titleX).coerceAtLeast(16)
    val titleLines = dynWrapText(ctx.title, titleSize, titleW, if (textRect.h >= 150) 2 else 1)
    var baseline = textRect.y + (titleSize * 0.86).toInt()
    val markerTop = textRect.y + 1
    val markerH = (titleLines.size * titleSize * 1.14).toInt().coerceAtLeast(titleSize.toInt())
    canvas.rect(textRect.x, markerTop, markerW, markerH.coerceAtMost(textRect.h), rx = markerW / 2, fill = theme.accent)
    titleLines.forEach { line ->
        canvas.text(titleX, baseline, line, titleSize, theme.ink, 700)
        baseline += (titleSize * 1.14).toInt()
    }
    val items = ctx.items
    val bodyTop = baseline - (titleSize * 0.84).toInt() + if (textRect.h >= 120) 6 else 3
    val availableH = textRect.bottom - bodyTop
    if (items.isEmpty() || availableH < 9) return
    if (availableH < 22 || textRect.w < 110) {
        val fs = when {
            textRect.h >= 72 -> 9.2
            else -> 8.0
        }.coerceAtMost(textRect.w * 0.085)
        val joined = items.joinToString(" · ")
        val line = dynFitText(joined, fs, textRect.w)
        val lineY = (bodyTop + fs.toInt() + 1).coerceAtMost(textRect.bottom - 3)
        canvas.text(textRect.x + 2, lineY, line, fs, theme.muted, 500)
        return
    }
    val bodySize = when {
        textRect.h >= 230 -> 12.0
        textRect.h >= 150 -> 10.8
        textRect.h >= 100 -> 9.8
        else -> 8.8
    }.coerceAtMost(textRect.w * 0.09)
    val lineH = (bodySize + 4).toInt().coerceAtLeast(10)
    var budgetLines = (availableH / lineH).coerceAtLeast(1)
    var cursorY = bodyTop
    for ((index, item) in items.withIndex()) {
        if (budgetLines <= 0) break
        val maxLines = if (budgetLines >= 3) 2 else 1
        val lines = dynWrapText(item, bodySize, textRect.w - 11, min(maxLines, budgetLines))
        if (lines.isEmpty()) continue
        val dotY = cursorY + (bodySize * 0.42).toInt()
        if (index == 0) {
            canvas.circle(textRect.x + 3, dotY, 2, fill = theme.accent)
        } else {
            canvas.circle(textRect.x + 3, dotY, 1, fill = theme.muted)
        }
        lines.forEach { line ->
            cursorY += lineH
            val lineY = cursorY.coerceAtMost(textRect.bottom - 2)
            canvas.text(textRect.x + 10, lineY, line, bodySize, if (index == 0) theme.ink else theme.muted, if (index == 0) 600 else 400)
            budgetLines--
        }
    }
}

internal fun dynRenderActionBlock(ctx: DynBlockContext) {
    val canvas = ctx.canvas
    val theme = ctx.theme
    val rect = ctx.rect
    val pad = dynBlockPadding(rect)
    dynDrawCardBase(ctx)
    val inner = DynSvgRect(rect.x + pad, rect.y + pad, rect.w - pad * 2, rect.h - pad * 2)
    if (inner.w < 24 || inner.h < 18) return
    val hasItems = ctx.items.isNotEmpty()
    val labels = ctx.items.take(2).ifEmpty { listOf(ctx.title) }
    val barMode = inner.w >= 240 && inner.w >= inner.h * 2
    if (barMode) {
        dynDrawActionBar(ctx, inner, labels, hasItems)
    } else {
        dynDrawActionPanel(ctx, inner, labels, hasItems)
    }
}

private fun dynActionButtonFont(buttonH: Int): Double = when {
    buttonH >= 46 -> 14.0
    buttonH >= 34 -> 12.5
    buttonH >= 24 -> 10.5
    else -> 8.5
}

private fun dynActionButtonWidth(label: String, fontSize: Double): Int =
    (dynTextWidth(label, fontSize).toInt() + 36).coerceAtLeast(56)

private fun dynDrawActionBar(
    ctx: DynBlockContext,
    inner: DynSvgRect,
    labels: List<String>,
    showHeading: Boolean,
) {
    val canvas = ctx.canvas
    val theme = ctx.theme
    val btnH = when {
        inner.h >= 56 -> 38
        inner.h >= 44 -> 32
        inner.h >= 32 -> 26
        inner.h >= 22 -> 20
        else -> 14
    }.coerceAtMost((inner.h - 2).coerceAtLeast(10))
    val btnY = inner.y + (inner.h - btnH) / 2
    val btnFont = dynActionButtonFont(btnH)
    if (!showHeading && labels.size == 1) {
        dynDrawPillButton(canvas, theme, DynSvgRect(inner.x, btnY, inner.w, btnH), labels[0], filled = true)
        return
    }
    val gap = if (inner.w >= 260) 8 else 6
    val maxBtnW = ((inner.w - gap * (labels.size - 1)) / labels.size).coerceAtLeast(1)
    val needed = labels.map { dynActionButtonWidth(it, btnFont).coerceAtMost(maxBtnW) }
    val totalBtns = needed.sum() + gap * (labels.size - 1)
    val titleFs = when {
        inner.h >= 56 -> 14.5
        inner.h >= 40 -> 12.4
        else -> 10.8
    }
    val naturalTitleW = dynTextWidth(ctx.title, titleFs).toInt()
    val titleW = (inner.w - totalBtns - 12).coerceAtMost(naturalTitleW)
    val drawTitle = showHeading && ctx.title.isNotBlank() && titleW >= 30
    val widths = if (drawTitle || totalBtns <= inner.w) {
        if (drawTitle) needed else labels.indices.map { ((inner.w - gap * (labels.size - 1)) / labels.size).coerceAtLeast(1) }
    } else {
        labels.indices.map { ((inner.w - gap * (labels.size - 1)) / labels.size).coerceAtLeast(1) }
    }
    if (drawTitle) {
        val fitted = dynFitText(ctx.title, titleFs, titleW)
        if (fitted.isNotBlank()) {
            val baseline = inner.cy + (titleFs * 0.34).toInt()
            canvas.text(inner.x, baseline, fitted, titleFs, theme.ink, 700)
        }
    }
    val usedW = widths.sum() + gap * (widths.size - 1)
    var x = (inner.right - usedW).coerceAtLeast(inner.x)
    labels.forEachIndexed { index, label ->
        dynDrawPillButton(canvas, theme, DynSvgRect(x, btnY, widths[index], btnH), label, filled = index == 0)
        x += widths[index] + gap
    }
}

private fun dynDrawActionPanel(
    ctx: DynBlockContext,
    inner: DynSvgRect,
    labels: List<String>,
    showHeading: Boolean,
) {
    val canvas = ctx.canvas
    val theme = ctx.theme
    val btnH = when {
        inner.h >= 180 -> 44
        inner.h >= 126 -> 36
        inner.h >= 90 -> 30
        inner.h >= 64 -> 24
        else -> 18
    }.coerceAtMost((inner.h - 4).coerceAtLeast(10))
    val btnFont = dynActionButtonFont(btnH)
    val gap = if (inner.w >= 240) 10 else 6
    val stacked = labels.size > 1 && inner.w < 190 && inner.h >= btnH * 2 + gap + 12
    val buttonsTotalH = if (stacked) btnH * 2 + gap else btnH
    val btnTop = inner.bottom - buttonsTotalH
    val headingBottom = if (showHeading) btnTop - (if (inner.h >= 90) 8 else 4) else btnTop
    if (showHeading && ctx.title.isNotBlank() && headingBottom > inner.y + 8) {
        val availH = headingBottom - inner.y
        val titleSize = when {
            availH >= 96 && inner.w >= 260 -> 22.0
            availH >= 64 && inner.w >= 210 -> 18.0
            availH >= 44 -> 15.0
            availH >= 26 -> 12.5
            else -> 10.6
        }.coerceAtMost(inner.w * 0.16).coerceAtLeast(9.0)
        val lineStep = (titleSize * 1.16).toInt().coerceAtLeast(1)
        val maxLines = (availH / (titleSize * 1.16).toInt().coerceAtLeast(1)).coerceIn(1, 2)
        val lines = dynWrapText(ctx.title, titleSize, inner.w, maxLines)
        var baseline = inner.y + (titleSize * 0.86).toInt()
        lines.forEach { line ->
            if (baseline <= headingBottom - 1) {
                canvas.text(inner.x, baseline, line, titleSize, theme.ink, 800)
            }
            baseline += lineStep
        }
    }
    val needed = labels.map { dynActionButtonWidth(it, btnFont) }
    if (labels.size == 1) {
        val width = if (inner.w < 220) inner.w else needed[0].coerceIn(112, inner.w)
        dynDrawPillButton(canvas, theme, DynSvgRect(inner.x, btnTop, width, btnH), labels[0], filled = true)
        return
    }
    if (stacked) {
        var y = btnTop
        labels.forEachIndexed { index, label ->
            dynDrawPillButton(canvas, theme, DynSvgRect(inner.x, y, inner.w, btnH), label, filled = index == 0)
            y += btnH + gap
        }
        return
    }
    val avail = inner.w - gap * (labels.size - 1)
    val widths = if (inner.w <= 420) {
        List(labels.size) { (avail / labels.size).coerceAtLeast(1) }
    } else {
        labels.indices.map { needed[it].coerceIn(112, avail.coerceAtLeast(112)) }
    }
    var x = inner.x
    labels.forEachIndexed { index, label ->
        dynDrawPillButton(canvas, theme, DynSvgRect(x, btnTop, widths[index], btnH), label, filled = index == 0)
        x += widths[index] + gap
    }
}
