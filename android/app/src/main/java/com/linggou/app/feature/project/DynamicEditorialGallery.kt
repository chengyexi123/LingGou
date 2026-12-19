package com.linggou.app.feature.project

import com.linggou.app.core.network.DynamicPage
import com.linggou.app.core.network.ProjectDetailDto
import kotlin.math.min

private const val DYN_EG_HEIGHT = 800
private const val DYN_EG_SIDEBAR_W = 188
private const val DYN_EG_CONTENT_X = 232
private const val DYN_EG_CONTENT_RIGHT = 1152
private const val DYN_EG_GRID_TOP = 182
private const val DYN_EG_GRID_GAP_X = 25

internal data class DynEgItem(
    val title: String,
    val author: String,
    val rawLabel: String,
)

private data class DynEgTree(
    val fx: Double,
    val trunkW: Double,
    val top: Double,
    val crown: Double,
)

private enum class DynEgKind { LAKE, ALPINE, COAST, FOREST, DESERT, CITY, MEADOW, GROVE, TERRACE }

internal fun dynDrawEditorialGallery(
    canvas: DynSvgCanvas,
    theme: DynTheme,
    project: ProjectDetailDto,
    page: DynamicPage,
    blueprint: VisualDesignBlueprint,
): Boolean {
    val blocks = page.blocks
    if (blocks.size != 2) return false
    val galleryIndex = blocks.indexOfFirst { normalizeDynamicBlockType(it.type) == "gallery" }
    val filtersIndex = blocks.indexOfFirst { normalizeDynamicBlockType(it.type) == "filters" }
    val detailIndex = blocks.indexOfFirst { normalizeDynamicBlockType(it.type) == "detail" }
    val listIndex = blocks.indexOfFirst { normalizeDynamicBlockType(it.type) == "list" }
    if (detailIndex >= 0 && listIndex >= 0 && detailIndex != listIndex) {
        return dynEgDrawEditorialDetail(
            canvas = canvas,
            theme = theme,
            project = project,
            page = page,
            blueprint = blueprint,
            detailIndex = detailIndex,
            listIndex = listIndex,
        )
    }
    if (galleryIndex < 0 || filtersIndex < 0 || galleryIndex == filtersIndex) return false
    val galleryBlock = blocks[galleryIndex]
    val filtersBlock = blocks[filtersIndex]
    val galleryItems = galleryBlock.items.asSequence().map(::dynCleanText).filter { it.isNotBlank() }.toList()
    if (galleryItems.size !in 3..6) return false
    val filterItems = filtersBlock.items.asSequence().map(::dynCleanText).filter { it.isNotBlank() }.distinct().toList()
    if (filterItems.isEmpty() || filterItems.size > 6) return false

    val projectName = dynCleanText(project.name).ifBlank { "未命名项目" }
    val galleryTitle = dynCleanText(galleryBlock.title)
    val filtersTitle = dynCleanText(filtersBlock.title)
    val pageTitle = dynCleanText(page.title).ifBlank { galleryTitle.ifBlank { "页面设计" } }
    val entries = galleryItems.map(::dynEgParseItem)
    val navPair = dynResolveNavTabs(blueprint, page)
    val mainTitle = galleryTitle.ifBlank { pageTitle }
    val sidebarCarriesFullTitle = dynEgDrawSidebar(
        canvas = canvas,
        theme = theme,
        projectName = projectName,
        pageTitle = pageTitle,
        tabs = navPair.first,
        activeIndex = navPair.second,
    )
    val secondaryTitle = if (
        !sidebarCarriesFullTitle && pageTitle.isNotBlank() && pageTitle != mainTitle
    ) {
        pageTitle
    } else {
        ""
    }
    dynEgDrawHeader(canvas, theme, mainTitle, secondaryTitle)

    canvas.beginGroup("data-block=\"filters\" data-block-index=\"$filtersIndex\"")
    dynEgDrawFilters(canvas, theme, filtersTitle, filterItems)
    canvas.endGroup()

    canvas.beginGroup("data-block=\"gallery\" data-block-index=\"$galleryIndex\"")
    dynEgDrawGallery(canvas, theme, entries)
    canvas.endGroup()
    return true
}

internal fun dynEgParseItem(raw: String): DynEgItem {
    val clean = dynCleanText(raw).ifBlank { raw.trim() }
    val separators = listOf(" · ", "·", " • ", "•", " | ", "｜", " — ", "–", " - ")
    for (separator in separators) {
        val index = clean.indexOf(separator)
        if (index <= 0) continue
        val title = clean.substring(0, index).trim()
        val author = clean.substring(index + separator.length).trim()
        if (title.isNotEmpty() && author.isNotEmpty()) return DynEgItem(title, author, clean)
    }
    return DynEgItem(clean, "", clean)
}

private fun dynEgClamp(value: Int, low: Int, high: Int): Int = if (high < low) low else value.coerceIn(low, high)

private fun dynEgRatio(seed: Int, minRatio: Double, maxRatio: Double): Double {
    val span = (maxRatio - minRatio).coerceAtLeast(0.0)
    return (minRatio + span * (Math.floorMod(seed, 97) / 96.0)).coerceIn(0.0, 1.0)
}

private fun dynEgMix(base: String, other: String, seed: Int, minRatio: Double, maxRatio: Double): String =
    dynMixHex(base, other, dynEgRatio(seed, minRatio, maxRatio))

// Warm highlight pigment kept bright on both light paper and dark canvas themes.
private fun dynEgPaper(theme: DynTheme, amount: Double): String =
    dynMixHex(theme.artSun, if (theme.isDark) theme.background else theme.surface, amount)

private fun dynEgNavGlyph(
    canvas: DynSvgCanvas,
    cx: Int,
    cy: Int,
    index: Int,
    color: String,
) {
    when (index % 4) {
        0 -> {
            canvas.rect(cx - 7, cy - 6, 14, 12, rx = 2, fill = "none", stroke = color, strokeWidth = 1.4)
            canvas.path(
                "M ${cx - 4} ${cy + 3} L ${cx - 1} ${cy - 1} L ${cx + 1} ${cy + 1} L ${cx + 3} ${cy - 1} L ${cx + 5} ${cy + 3}",
                fill = "none",
                stroke = color,
                strokeWidth = 1.2,
                lineCap = "round",
                lineJoin = "round",
            )
            canvas.circle(cx + 3, cy - 2, 1, fill = color)
        }

        1 -> {
            val knobs = listOf(cx + 1, cx - 4, cx + 4)
            repeat(3) { i ->
                val lineY = cy - 4 + i * 4
                canvas.line(cx - 7, lineY, cx + 6, lineY, color, 1.2, lineCap = "round")
                canvas.circle(knobs[i], lineY, 2, fill = color)
            }
        }

        2 -> {
            listOf(-4, 0, 4).forEachIndexed { i, dy ->
                canvas.circle(cx - 5, cy + dy, 1, fill = color)
                canvas.line(cx - 1, cy + dy, cx + 6 - i * 2, cy + dy, color, 1.3, lineCap = "round")
            }
        }

        else -> {
            canvas.rect(cx - 6, cy - 6, 12, 12, rx = 2, fill = "none", stroke = color, strokeWidth = 1.3)
            canvas.circle(cx, cy - 1, 2, fill = color)
            canvas.path(
                "M ${cx - 3} ${cy + 4} Q $cx ${cy - 1} ${cx + 3} ${cy + 4}",
                fill = "none",
                stroke = color,
                strokeWidth = 1.2,
                lineCap = "round",
            )
        }
    }
}

internal fun dynEgDrawSidebar(
    canvas: DynSvgCanvas,
    theme: DynTheme,
    projectName: String,
    pageTitle: String,
    tabs: List<String>,
    activeIndex: Int,
): Boolean {
    val sidebarBg = if (dynLuminance(theme.ink) <= 0.24) {
        theme.ink
    } else {
        dynMixHex(theme.artDeep, "#000000", 0.22)
    }
    val sidebarText = dynPickAccessibleText(sidebarBg, listOf(theme.background, theme.surface, theme.onAccent, "#FFFFFF", "#000000"))
    val inactiveText = dynEnsureContrast(dynMixHex(sidebarText, sidebarBg, 0.18), sidebarBg, 4.5)
    val markColor = theme.accent
    val markOn = dynPickAccessibleText(markColor, listOf(theme.onAccent, "#FFFFFF", "#000000", theme.background))

    canvas.rect(0, 0, DYN_EG_SIDEBAR_W, DYN_EG_HEIGHT, fill = sidebarBg)

    // Original ridge-and-sun emblem set in a small rounded tile.
    val markRx = when {
        theme.isIos -> 15
        theme.isMaterial -> 10
        else -> 8
    }
    canvas.rect(24, 30, 30, 30, rx = markRx, fill = markColor)
    canvas.circle(40, 39, 3, fill = markOn)
    canvas.path(
        "M 29 53 L 35 44 L 40 49 L 45 44 L 50 53",
        fill = "none",
        stroke = markOn,
        strokeWidth = 1.8,
        lineCap = "round",
        lineJoin = "round",
    )

    val nameLines = dynWrapText(projectName, 18.0, 140, 2)
    nameLines.forEachIndexed { index, line ->
        canvas.text(24, 94 + index * 24, line, 18.0, sidebarText, 700)
    }
    val cursorY = 94 + nameLines.size.coerceAtLeast(1) * 24 + 4
    canvas.line(24, cursorY - 8, DYN_EG_SIDEBAR_W - 24, cursorY - 8, sidebarText, 1.0, 0.16)

    val activeFill = theme.accent
    val activeText = dynPickAccessibleText(activeFill, listOf(theme.onAccent, sidebarText, theme.background, "#FFFFFF", "#000000"))
    val rowRx = when {
        theme.isIos -> 22
        theme.isMaterial -> 14
        theme.isEditorial -> 6
        else -> 10
    }
    val rowH = 44
    val rowStep = 50
    var carriesFullTitle = false
    tabs.forEachIndexed { index, tab ->
        val active = index == activeIndex
        val row = DynSvgRect(14, cursorY + 10 + index * rowStep, 160, rowH)
        if (active) {
            canvas.rect(row.x, row.y, row.w, row.h, rx = rowRx, fill = activeFill)
        } else {
            canvas.rect(row.x, row.y, row.w, row.h, rx = rowRx, fill = sidebarText, fillOpacity = 0.06)
        }
        val iconColor = if (active) activeText else inactiveText
        dynEgNavGlyph(canvas, row.x + 24, row.cy, index, iconColor)
        val labelX = row.x + 46
        val labelMax = (row.right - 12 - labelX).coerceAtLeast(20)
        val rawLabel = if (active) pageTitle.ifBlank { tab } else tab
        val label = dynFitText(rawLabel, 14.0, labelMax)
        if (active && pageTitle.isNotBlank() && label == pageTitle) carriesFullTitle = true
        canvas.text(
            labelX,
            row.cy + 5,
            label,
            14.0,
            if (active) activeText else inactiveText,
            if (active) 700 else 500,
        )
    }
    return carriesFullTitle
}

internal fun dynEgDrawHeader(
    canvas: DynSvgCanvas,
    theme: DynTheme,
    mainTitle: String,
    secondaryTitle: String,
) {
    if (secondaryTitle.isNotBlank()) {
        val eyebrowColor = dynEnsureContrast(theme.muted, theme.background, 4.5)
        canvas.text(
            x = DYN_EG_CONTENT_X,
            y = 48,
            rawText = dynFitText(secondaryTitle, 12.5, 640),
            size = 12.5,
            color = eyebrowColor,
            weight = 600,
            letterSpacing = 1.0,
        )
    }
    val titleSize = if (dynTextWidth(mainTitle, 42.0) > 640.0) 34.0 else 42.0
    canvas.text(
        x = DYN_EG_CONTENT_X,
        y = 86,
        rawText = dynFitText(mainTitle, titleSize, 640),
        size = titleSize,
        color = theme.ink,
        weight = 700,
    )
}

private fun dynEgDrawFilters(
    canvas: DynSvgCanvas,
    theme: DynTheme,
    filtersTitle: String,
    filterItems: List<String>,
) {
    val rowY = 108
    val rowH = 36
    val rowCy = rowY + rowH / 2
    val label = dynFitText(filtersTitle, 13.5, 96)
    val labelW = dynTextWidth(label, 13.5).toInt().coerceAtMost(96)
    if (label.isNotBlank()) {
        canvas.text(DYN_EG_CONTENT_X, rowCy + 5, label, 13.5, theme.muted, 600)
    }
    val chipsLeft = DYN_EG_CONTENT_X + (if (label.isNotBlank()) labelW + 18 else 0)
    val chipGap = 8
    val chipFontSize = 14.5
    val universalIndex = filterItems.indexOfFirst { it.trim() == "全部" || it.trim().equals("All", ignoreCase = true) }
    val orderedItems = if (universalIndex >= 0) {
        listOf(filterItems[universalIndex]) + filterItems.filterIndexed { index, _ -> index != universalIndex }
    } else {
        listOf("全部") + filterItems
    }
    val labels = orderedItems.map { dynFitText(it, chipFontSize, 146) }
    val available = (DYN_EG_CONTENT_RIGHT - chipsLeft - chipGap * (labels.size - 1)).coerceAtLeast(labels.size * 30)
    val maxChip = (available / labels.size).coerceIn(36, 146)
    val widths = labels.map { labelText -> (dynTextWidth(labelText, chipFontSize).toInt() + 30).coerceIn(44, maxChip) }
    val activeFill = theme.accent
    val activeText = dynPickAccessibleText(activeFill, listOf(theme.onAccent, theme.background, "#FFFFFF", "#000000"))
    val chipRx = when {
        theme.isIos -> rowH / 2
        theme.isEditorial -> 3
        else -> min(theme.chipRadius, rowH / 2)
    }
    var cursorX = chipsLeft
    labels.forEachIndexed { index, labelText ->
        val chipW = widths[index]
        val selected = index == 0
        if (selected) {
            canvas.rect(cursorX, rowY, chipW, rowH, rx = chipRx, fill = activeFill)
        } else {
            canvas.rect(
                cursorX,
                rowY,
                chipW,
                rowH,
                rx = chipRx,
                fill = "none",
                stroke = theme.border,
                strokeWidth = 1.0,
                strokeOpacity = 0.7,
            )
        }
        canvas.text(
            x = cursorX + chipW / 2,
            y = rowCy + 5,
            rawText = dynFitText(labelText, chipFontSize, (chipW - 20).coerceAtLeast(12)),
            size = chipFontSize,
            color = if (selected) activeText else theme.ink,
            weight = if (selected) 700 else 500,
            anchor = "middle",
            fillOpacity = if (selected) null else 0.78,
        )
        cursorX += chipW + chipGap
    }
    canvas.line(DYN_EG_CONTENT_X, 162, DYN_EG_CONTENT_RIGHT, 162, theme.border, 1.0, 0.8)
}

private data class DynEgSlot(
    val x: Int,
    val y: Int,
    val w: Int,
    val h: Int,
    val titleSize: Double,
)

private fun dynEgSlot(index: Int, x: Int, y: Int, w: Int, h: Int): DynEgSlot = DynEgSlot(
    x = x,
    y = y,
    w = w,
    h = h,
    titleSize = when {
        index == 0 -> 21.0
        w >= 380 -> 19.0
        else -> 18.0
    },
)

// Compact magazine grid per item count; order stays sequential, gaps never exceed the content column.
private fun dynEgLayout(count: Int): List<DynEgSlot> {
    val left = DYN_EG_CONTENT_X
    val top = DYN_EG_GRID_TOP
    val gap = DYN_EG_GRID_GAP_X
    val gridW = DYN_EG_CONTENT_RIGHT - left
    val twoPool = gridW - gap
    val wide2 = (twoPool * 56) / 100
    val narrow2 = twoPool - wide2
    val threePool = gridW - gap * 2
    val threeW = threePool / 3
    val midX = left + threeW + gap
    val rightX = midX + threeW + gap
    return when (count) {
        6 -> {
            val firstW = (threePool * 44) / 100
            val secondW = (threePool - firstW) / 2
            val thirdW = threePool - firstW - secondW
            val row2Y = top + 248 + 74
            listOf(
                dynEgSlot(0, left, top, firstW, 248),
                dynEgSlot(1, left + firstW + gap, top, secondW, 248),
                dynEgSlot(2, left + firstW + secondW + gap * 2, top, thirdW, 248),
                dynEgSlot(3, left, row2Y, threeW, 190),
                dynEgSlot(4, midX, row2Y, threeW, 190),
                dynEgSlot(5, rightX, row2Y, threeW, 190),
            )
        }
        5 -> {
            val row2Y = top + 244 + 70
            listOf(
                dynEgSlot(0, left, top, wide2, 244),
                dynEgSlot(1, left + wide2 + gap, top, narrow2, 244),
                dynEgSlot(2, left, row2Y, threeW, 180),
                dynEgSlot(3, midX, row2Y, threeW, 180),
                dynEgSlot(4, rightX, row2Y, threeW, 180),
            )
        }
        4 -> {
            val row2Y = top + 226 + 72
            listOf(
                dynEgSlot(0, left, top, wide2, 226),
                dynEgSlot(1, left + wide2 + gap, top, narrow2, 226),
                dynEgSlot(2, left, row2Y, narrow2, 226),
                dynEgSlot(3, left + narrow2 + gap, row2Y, wide2, 226),
            )
        }
        else -> {
            val rightW = (twoPool * 42) / 100
            val heroW = twoPool - rightW
            val smallH = (414 - 76) / 2
            val rightLeft = left + heroW + gap
            listOf(
                dynEgSlot(0, left, top, heroW, 414),
                dynEgSlot(1, rightLeft, top, rightW, smallH),
                dynEgSlot(2, rightLeft, top + smallH + 76, rightW, smallH),
            )
        }
    }
}

internal fun dynEgArtRadius(theme: DynTheme): Int = when {
    theme.isMaterial -> 12
    theme.isIos -> 14
    theme.isEditorial -> 4
    else -> 8
}

// Shared by the gallery front page and the detail page so the same title/author keeps the same artwork.
internal fun dynEgDrawArtwork(
    canvas: DynSvgCanvas,
    theme: DynTheme,
    imgRect: DynSvgRect,
    radius: Int,
    entry: DynEgItem,
) {
    val seed = dynHash(entry.title + "|" + entry.author)
    val kind = dynEgKind(entry.title, seed)
    if (dynEgDrawMarshIfMatched(canvas, theme, imgRect, radius, seed, entry.title)) {
        // Marsh scene already painted by the shared matcher; the regular frame still runs below.
    } else {
        when (kind) {
            DynEgKind.LAKE -> dynEgDrawLake(canvas, theme, imgRect, radius, seed)
            DynEgKind.ALPINE -> dynEgDrawAlpine(canvas, theme, imgRect, radius, seed)
            DynEgKind.COAST -> dynEgDrawCoast(canvas, theme, imgRect, radius, seed)
            DynEgKind.FOREST -> dynEgDrawForest(canvas, theme, imgRect, radius, seed)
            DynEgKind.DESERT -> dynEgDrawDesert(canvas, theme, imgRect, radius, seed)
            DynEgKind.CITY -> dynEgDrawCity(canvas, theme, imgRect, radius, seed)
            else -> dynEgDrawAbstract(canvas, theme, imgRect, radius, seed, kind)
        }
    }
    dynEgFrame(canvas, theme, imgRect, radius)
}

private fun dynEgDrawGallery(
    canvas: DynSvgCanvas,
    theme: DynTheme,
    entries: List<DynEgItem>,
) {
    val slots = dynEgLayout(entries.size)
    val radius = dynEgArtRadius(theme)
    entries.forEachIndexed { index, entry ->
        val slot = slots[index]
        val imgRect = DynSvgRect(slot.x, slot.y, slot.w, slot.h)
        canvas.beginGroup("aria-label=\"${escapeSvgXml(entry.rawLabel)}\"")
        dynEgDrawArtwork(canvas, theme, imgRect, radius, entry)
        val hasAuthor = entry.author.isNotBlank()
        val titleBaseline = imgRect.bottom + if (hasAuthor) 27 else 34
        canvas.text(
            slot.x,
            titleBaseline,
            dynFitText(entry.title, slot.titleSize, slot.w),
            slot.titleSize,
            theme.ink,
            700,
        )
        if (hasAuthor) {
            val authorColor = dynEnsureContrast(theme.muted, theme.background, 4.5)
            canvas.text(slot.x, imgRect.bottom + 48, dynFitText(entry.author, 15.0, slot.w), 15.0, authorColor, 500)
        }
        canvas.endGroup()
    }
}

private fun dynEgKind(title: String, seed: Int): DynEgKind {
    val text = title.lowercase()
    val groups = listOf(
        DynEgKind.LAKE to listOf("湖", "雾", "舟", "船", "倒影", "水乡", "江", "河", "溪", "潭", "池", "lake", "mist", "fog", "boat", "reflection", "river", "creek", "pond"),
        DynEgKind.ALPINE to listOf("雪", "山", "岭", "峰", "冰川", "晨光", "高原", "alpine", "snow", "mountain", "peak", "ridge", "summit", "glacier", "dawn", "frost"),
        DynEgKind.COAST to listOf("海", "礁", "浪", "潮", "岸", "岛", "沙滩", "港", "coast", "sea", "ocean", "reef", "wave", "shore", "beach", "island", "tide"),
        DynEgKind.FOREST to listOf("秋", "林", "叶", "小径", "枫", "树", "森", "forest", "wood", "autumn", "fall", "maple", "trail", "path", "leaf", "leaves", "grove"),
        DynEgKind.DESERT to listOf("沙", "漠", "荒", "戈壁", "沙丘", "驼", "desert", "dune", "sand", "arid", "cactus", "canyon"),
        DynEgKind.CITY to listOf("城", "楼", "天际", "都市", "街", "建筑", "塔", "桥", "city", "skyline", "urban", "building", "tower", "street", "bridge", "town"),
    )
    var best: DynEgKind? = null
    var bestScore = 0
    groups.forEach { (kind, words) ->
        var score = 0
        words.forEach { word -> if (text.contains(word)) score += if (word.length == 1) 1 else 2 }
        if (score > bestScore) {
            bestScore = score
            best = kind
        }
    }
    best?.let { return it }
    return when (Math.floorMod(seed, 3)) {
        0 -> DynEgKind.MEADOW
        1 -> DynEgKind.GROVE
        else -> DynEgKind.TERRACE
    }
}

private fun dynEgFrame(canvas: DynSvgCanvas, theme: DynTheme, rect: DynSvgRect, radius: Int) {
    val r = radius.coerceIn(0, min(rect.w, rect.h) / 2)
    val x = rect.x
    val y = rect.y
    val right = rect.right
    val bottom = rect.bottom
    val backdrop = theme.background
    if (r > 0) {
        canvas.path("M $x $y L ${x + r} $y Q $x $y $x ${y + r} Z", fill = backdrop)
        canvas.path("M $right $y L $right ${y + r} Q $right $y ${right - r} $y Z", fill = backdrop)
        canvas.path("M $right $bottom L ${right - r} $bottom Q $right $bottom $right ${bottom - r} Z", fill = backdrop)
        canvas.path("M $x $bottom L $x ${bottom - r} Q $x $bottom ${x + r} $bottom Z", fill = backdrop)
    }
    canvas.rect(x, y, rect.w, rect.h, rx = r, fill = "none", stroke = theme.border, strokeWidth = 1.0, strokeOpacity = 0.85)
}

private fun dynEgSunDisc(canvas: DynSvgCanvas, cx: Int, cy: Int, r: Int, color: String, haloOpacity: Double) {
    if (r < 2) return
    canvas.circle(cx, cy, (r * 2.1).toInt(), fill = color, fillOpacity = haloOpacity)
    canvas.circle(cx, cy, (r * 1.45).toInt(), fill = color, fillOpacity = haloOpacity * 0.55)
    canvas.circle(cx, cy, r, fill = color, fillOpacity = 0.96)
}

private fun dynEgBird(canvas: DynSvgCanvas, cx: Int, cy: Int, size: Int, color: String, opacity: Double, width: Double = 1.2) {
    val u = size.coerceIn(2, 6)
    canvas.path(
        "M ${cx - u} $cy Q ${cx - u / 2} ${cy - u} $cx $cy Q ${cx + u / 2} ${cy - u} ${cx + u} $cy",
        fill = "none",
        stroke = color,
        strokeWidth = width,
        strokeOpacity = opacity,
        lineCap = "round",
    )
}

private fun dynEgPine(canvas: DynSvgCanvas, cx: Int, baseY: Int, height: Int, color: String, opacity: Double) {
    val hh = height.coerceAtLeast(8)
    val half = (hh * 0.30).toInt().coerceAtLeast(2)
    repeat(3) { i ->
        val top = baseY - hh + i * (hh / 4)
        val layerBottom = top + (hh * 0.46).toInt().coerceAtLeast(3)
        val layerHalf = (half * (0.62 + i * 0.19)).toInt().coerceAtLeast(2)
        canvas.path("M $cx $top L ${cx + layerHalf} $layerBottom L ${cx - layerHalf} $layerBottom Z", fill = color, fillOpacity = opacity)
    }
    canvas.rect(cx - 1, baseY - 2, 2, 5, fill = color, fillOpacity = opacity)
}

// ---------------------------------------------------------------------------
// Original print-style landscape illustrations. Every colour comes from theme.
// ---------------------------------------------------------------------------

private fun dynEgDrawLake(canvas: DynSvgCanvas, theme: DynTheme, rect: DynSvgRect, radius: Int, seed: Int) {
    val x = rect.x
    val y = rect.y
    val w = rect.w
    val h = rect.h
    val right = rect.right
    val bottom = rect.bottom
    fun px(f: Double): Int = x + (w * f).toInt()
    fun py(f: Double): Int = y + (h * f).toInt()
    val r = radius.coerceIn(0, min(w, h) / 2)
    val celadon = theme.extra(0)
    val ink = theme.ink
    val gold = theme.accent
    val paper = theme.background
    val deepInk = dynMixHex(ink, celadon, 0.24)
    val inkTeal = dynMixHex(celadon, ink, 0.66)
    val tealDeep = dynMixHex(celadon, ink, 0.48)
    val teal = dynMixHex(celadon, ink, 0.08)
    val celadonLight = dynMixHex(celadon, paper, 0.46)
    val mist = dynMixHex(paper, celadon, 0.16)
    val pale = dynMixHex(paper, celadon, 0.09)
    val warm = dynMixHex(gold, paper, 0.38)
    val warmDeep = dynMixHex(gold, ink, 0.26)

    val sky = canvas.gradient(
        "egLakeSky",
        listOf(
            0.0 to pale,
            0.52 to dynMixHex(celadon, paper, 0.72),
            1.0 to dynMixHex(celadon, paper, 0.50),
        ),
    )
    canvas.rect(x, y, w, h, rx = r, fill = sky)

    val shift = (Math.floorMod(seed, 7) - 3) * 0.011
    val sunCx = px(0.74 + shift)
    val sunCy = py(0.205)
    val sunR = (min(w, h) * 0.058).toInt().coerceAtLeast(4)
    dynEgSunDisc(canvas, sunCx, sunCy, sunR, warm, 0.14)
    val birdColor = dynMixHex(inkTeal, gold, 0.18)
    dynEgBird(canvas, px(0.26), py(0.17), (w * 0.016).toInt().coerceAtLeast(2), birdColor, 0.52, 1.1)
    dynEgBird(canvas, px(0.32), py(0.20), (w * 0.012).toInt().coerceAtLeast(2), birdColor, 0.40, 1.0)
    dynEgBird(canvas, px(0.86), py(0.29), (w * 0.011).toInt().coerceAtLeast(2), birdColor, 0.34, 0.9)

    // Farthest celadon ridge dissolving into paper mist.
    val farRidge = "M $x ${py(0.53)} Q ${px(0.06)} ${py(0.435)} ${px(0.14)} ${py(0.475)} " +
        "Q ${px(0.21)} ${py(0.50)} ${px(0.28)} ${py(0.365)} Q ${px(0.325)} ${py(0.305)} ${px(0.37)} ${py(0.39)} " +
        "Q ${px(0.44)} ${py(0.465)} ${px(0.52)} ${py(0.395)} Q ${px(0.60)} ${py(0.335)} ${px(0.67)} ${py(0.42)} " +
        "Q ${px(0.77)} ${py(0.485)} ${px(0.87)} ${py(0.405)} Q ${px(0.94)} ${py(0.355)} ${right} ${py(0.455)} " +
        "L $right ${py(0.65)} L $x ${py(0.65)} Z"
    canvas.path(farRidge, fill = dynMixHex(celadon, paper, 0.60), fillOpacity = 0.72)
    canvas.path(
        "M ${px(0.28)} ${py(0.365)} Q ${px(0.325)} ${py(0.305)} ${px(0.37)} ${py(0.39)} " +
            "Q ${px(0.33)} ${py(0.385)} ${px(0.30)} ${py(0.425)} Z",
        fill = celadonLight,
        fillOpacity = 0.40,
    )

    val mistBank = "M ${px(0.02)} ${py(0.555)} Q ${px(0.20)} ${py(0.535)} ${px(0.43)} ${py(0.552)} " +
        "Q ${px(0.68)} ${py(0.574)} ${px(0.98)} ${py(0.542)} L ${px(0.98)} ${py(0.572)} " +
        "Q ${px(0.66)} ${py(0.602)} ${px(0.40)} ${py(0.584)} Q ${px(0.18)} ${py(0.568)} ${px(0.02)} ${py(0.588)} Z"
    canvas.path(mistBank, fill = mist, fillOpacity = 0.62)

    val midRidge = "M $x ${py(0.585)} Q ${px(0.075)} ${py(0.525)} ${px(0.155)} ${py(0.555)} " +
        "Q ${px(0.235)} ${py(0.565)} ${px(0.305)} ${py(0.475)} Q ${px(0.375)} ${py(0.405)} ${px(0.445)} ${py(0.505)} " +
        "Q ${px(0.535)} ${py(0.57)} ${px(0.615)} ${py(0.49)} Q ${px(0.70)} ${py(0.44)} ${px(0.78)} ${py(0.54)} " +
        "Q ${px(0.86)} ${py(0.59)} ${px(0.94)} ${py(0.51)} Q ${px(0.975)} ${py(0.485)} $right ${py(0.53)} " +
        "L $right ${py(0.675)} L $x ${py(0.675)} Z"
    canvas.path(midRidge, fill = dynMixHex(celadon, ink, 0.14), fillOpacity = 0.78)
    canvas.path(
        "M ${px(0.305)} ${py(0.475)} Q ${px(0.375)} ${py(0.405)} ${px(0.445)} ${py(0.505)} " +
            "L ${px(0.40)} ${py(0.53)} Q ${px(0.36)} ${py(0.475)} ${px(0.325)} ${py(0.505)} Z",
        fill = celadonLight,
        fillOpacity = 0.36,
    )

    // Left bank mountain with layered ridge folds.
    val leftMt = "M $x ${py(0.675)} Q ${px(0.04)} ${py(0.62)} ${px(0.075)} ${py(0.575)} " +
        "Q ${px(0.105)} ${py(0.53)} ${px(0.135)} ${py(0.485)} Q ${px(0.165)} ${py(0.435)} ${px(0.20)} ${py(0.49)} " +
        "Q ${px(0.245)} ${py(0.545)} ${px(0.29)} ${py(0.59)} Q ${px(0.345)} ${py(0.63)} ${px(0.405)} ${py(0.66)} " +
        "L $x ${py(0.69)} Z"
    canvas.path(leftMt, fill = tealDeep, fillOpacity = 0.96)
    canvas.path(
        "M ${px(0.075)} ${py(0.575)} Q ${px(0.105)} ${py(0.53)} ${px(0.135)} ${py(0.485)} " +
            "Q ${px(0.16)} ${py(0.50)} ${px(0.175)} ${py(0.545)} Q ${px(0.145)} ${py(0.585)} ${px(0.115)} ${py(0.625)} Z",
        fill = teal,
        fillOpacity = 0.66,
    )
    canvas.path(
        "M ${px(0.135)} ${py(0.485)} Q ${px(0.14)} ${py(0.55)} ${px(0.20)} ${py(0.625)}",
        fill = "none", stroke = deepInk, strokeWidth = 1.2, strokeOpacity = 0.52, lineCap = "round",
    )
    canvas.path(
        "M ${px(0.10)} ${py(0.56)} Q ${px(0.15)} ${py(0.59)} ${px(0.255)} ${py(0.655)}",
        fill = "none", stroke = celadonLight, strokeWidth = 0.9, strokeOpacity = 0.30, lineCap = "round",
    )

    // Right bank mountain, taller and wrapped in pale celadon light.
    val rightMt = "M ${px(0.56)} ${py(0.66)} Q ${px(0.63)} ${py(0.61)} ${px(0.69)} ${py(0.55)} " +
        "Q ${px(0.75)} ${py(0.49)} ${px(0.80)} ${py(0.42)} Q ${px(0.845)} ${py(0.365)} ${px(0.875)} ${py(0.325)} " +
        "Q ${px(0.905)} ${py(0.375)} ${px(0.925)} ${py(0.425)} Q ${px(0.965)} ${py(0.485)} $right ${py(0.505)} " +
        "L $right ${py(0.67)} Z"
    canvas.path(rightMt, fill = inkTeal, fillOpacity = 0.95)
    canvas.path(
        "M ${px(0.80)} ${py(0.42)} Q ${px(0.845)} ${py(0.365)} ${px(0.875)} ${py(0.325)} " +
            "Q ${px(0.90)} ${py(0.405)} ${px(0.925)} ${py(0.445)} Q ${px(0.89)} ${py(0.50)} ${px(0.84)} ${py(0.545)} " +
            "Q ${px(0.80)} ${py(0.50)} ${px(0.80)} ${py(0.42)} Z",
        fill = teal,
        fillOpacity = 0.72,
    )
    canvas.path(
        "M ${px(0.875)} ${py(0.325)} Q ${px(0.85)} ${py(0.43)} ${px(0.79)} ${py(0.545)} Q ${px(0.72)} ${py(0.60)} ${px(0.63)} ${py(0.65)}",
        fill = "none", stroke = deepInk, strokeWidth = 1.3, strokeOpacity = 0.56, lineCap = "round",
    )
    canvas.path(
        "M ${px(0.875)} ${py(0.325)} Q ${px(0.91)} ${py(0.43)} ${px(0.975)} ${py(0.53)}",
        fill = "none", stroke = celadonLight, strokeWidth = 1.0, strokeOpacity = 0.40, lineCap = "round",
    )
    canvas.path(
        "M ${px(0.68)} ${py(0.585)} Q ${px(0.76)} ${py(0.545)} ${px(0.815)} ${py(0.50)}",
        fill = "none", stroke = celadonLight, strokeWidth = 0.9, strokeOpacity = 0.26, lineCap = "round",
    )

    // Low mist veil above the waterline.
    val lakeTop = py(0.638)
    canvas.rect(px(0.03), py(0.602), (w * 0.44).toInt(), (h * 0.028).toInt().coerceAtLeast(2), rx = 2, fill = mist, fillOpacity = 0.52)
    canvas.rect(px(0.55), py(0.613), (w * 0.36).toInt(), (h * 0.022).toInt().coerceAtLeast(2), rx = 2, fill = mist, fillOpacity = 0.42)

    val waterPath = "M $x $lakeTop L $right $lakeTop L $right ${bottom - r} Q $right $bottom ${right - r} $bottom " +
        "L ${x + r} $bottom Q $x $bottom $x ${bottom - r} Z"
    val waterGrad = canvas.gradient(
        "egLakeWater",
        listOf(
            0.0 to dynMixHex(celadon, ink, 0.16),
            0.42 to dynMixHex(celadon, ink, 0.36),
            1.0 to dynMixHex(celadon, ink, 0.64),
        ),
    )
    canvas.path(waterPath, fill = waterGrad)
    canvas.line(x + r + 2, lakeTop, right - r - 2, lakeTop, celadonLight, 1.0, 0.50)

    // Soft inverted mountain silhouettes on the lake surface.
    canvas.path(
        "M ${px(0.63)} $lakeTop Q ${px(0.70)} ${py(0.675)} ${px(0.76)} ${py(0.705)} " +
            "Q ${px(0.82)} ${py(0.745)} ${px(0.865)} ${py(0.715)} Q ${px(0.92)} ${py(0.685)} ${px(0.965)} $lakeTop Z",
        fill = inkTeal,
        fillOpacity = 0.42,
    )
    canvas.path(
        "M ${px(0.03)} $lakeTop Q ${px(0.10)} ${py(0.69)} ${px(0.15)} ${py(0.715)} " +
            "Q ${px(0.21)} ${py(0.695)} ${px(0.285)} $lakeTop Z",
        fill = deepInk,
        fillOpacity = 0.36,
    )

    // Broken gold reflection below the sun.
    repeat(6) { i ->
        val ry = lakeTop + (h * (0.038 + i * 0.034)).toInt()
        if (ry < bottom - r - 3) {
            val half = (w * (0.072 - i * 0.008)).toInt().coerceAtLeast(3)
            val cx = sunCx + (if (i % 2 == 0) -1 else 1) * (w * 0.008).toInt()
            val lx = (cx - half).coerceAtLeast(x + r + 2)
            val ex = (cx + half).coerceAtMost(right - r - 2)
            if (ex - lx > 4) {
                canvas.rect(lx, ry, ex - lx, (h * 0.011).toInt().coerceAtLeast(2), rx = 2, fill = warm, fillOpacity = 0.58 - i * 0.075)
            }
        }
    }

    // Fine horizontal ripples with staggered spacing.
    repeat(9) { i ->
        val ry = lakeTop + (h * (0.085 + i * 0.037)).toInt()
        if (ry < bottom - r - 3) {
            val start = px(0.05 + ((i * 37) % 53) / 100.0)
            val len = (w * (0.16 + ((i * 19) % 17) / 100.0)).toInt()
            val sx = start.coerceIn(x + r + 2, (right - r - 4).coerceAtLeast(x + r + 2))
            val ex = (sx + len).coerceAtMost(right - r - 2)
            if (ex - sx > 6) {
                val waveColor = if (i % 3 == 0) warm else celadonLight
                canvas.path(
                    "M $sx $ry Q ${(sx + ex) / 2} ${ry - 1} $ex $ry",
                    fill = "none", stroke = waveColor, strokeWidth = if (i % 4 == 0) 1.1 else 0.8,
                    strokeOpacity = 0.26 + (i % 3) * 0.05, lineCap = "round",
                )
            }
        }
    }

    // Small junk boat with battened sails and a quiet reflection.
    val boatW = (w * 0.145).toInt().coerceAtLeast(16)
    val boatCx = px(0.345)
    val boatY = lakeTop + (h * 0.115).toInt()
    val hullH = (h * 0.034).toInt().coerceAtLeast(4)
    val mastH = (h * 0.145).toInt().coerceAtLeast(12)
    val mastX = boatCx + boatW / 14
    val sailW = (boatW * 0.58).toInt().coerceAtLeast(7)
    val sailBottom = boatY - 3
    val sailTop = boatY - mastH
    val reflTop = boatY + hullH + 2

    // Reflection of the sails and hull first.
    canvas.path(
        "M ${mastX} $reflTop L ${mastX + sailW * 0.62} ${reflTop + mastH * 2 / 3} L ${mastX + sailW * 0.45} ${reflTop + mastH / 5} L ${mastX} $reflTop Z",
        fill = warm,
        fillOpacity = 0.22,
    )
    canvas.path(
        "M ${boatCx - boatW / 2} $reflTop L ${boatCx + boatW / 2} $reflTop Q ${boatCx + boatW / 4} ${reflTop + hullH} ${boatCx} ${reflTop + hullH} " +
            "Q ${boatCx - boatW / 4} ${reflTop + hullH} ${boatCx - boatW / 2} $reflTop Z",
        fill = deepInk,
        fillOpacity = 0.30,
    )

    // Hull.
    canvas.path(
        "M ${boatCx - boatW / 2} ${boatY - 2} L ${boatCx + boatW / 2} ${boatY - 3} " +
            "Q ${boatCx + boatW / 3} ${boatY + hullH} $boatCx ${boatY + hullH} " +
            "Q ${boatCx - boatW / 3} ${boatY + hullH} ${boatCx - boatW / 2} ${boatY - 2} Z",
        fill = deepInk,
    )
    canvas.line(boatCx - boatW / 2 + 2, boatY, boatCx + boatW / 2 - 2, boatY - 1, mist, 0.9, 0.45, lineCap = "round")
    canvas.line(mastX, boatY - 2, mastX, sailTop, deepInk, 1.5, 0.96, lineCap = "round")

    // Main ivory sail with gold battens.
    val sailMain = "M $mastX $sailTop Q ${mastX + sailW / 4} ${sailTop + mastH * 0.34} ${mastX + sailW} ${sailBottom - 1} " +
        "L ${mastX + sailW * 2 / 3} $sailBottom L $mastX $sailBottom Z"
    canvas.path(sailMain, fill = dynMixHex(gold, paper, 0.54), fillOpacity = 0.96)
    repeat(3) { i ->
        val by = sailTop + (mastH * (0.34 + i * 0.20)).toInt()
        val edge = mastX + (sailW * (0.40 + i * 0.20)).toInt()
        canvas.line(mastX, by, edge, by + 1, warmDeep, 0.8, 0.50, lineCap = "round")
    }
    // Small forward jib catching celadon light.
    canvas.path(
        "M $mastX ${sailTop + (mastH * 0.22).toInt()} L ${mastX - (sailW * 0.42).toInt()} ${sailBottom - 2} L $mastX $sailBottom Z",
        fill = dynMixHex(paper, celadon, 0.18),
        fillOpacity = 0.92,
    )
    canvas.path(
        "M ${boatCx - boatW / 2 - 2} ${boatY + 3} Q ${boatCx} ${boatY + 6} ${boatCx + boatW / 2 + 2} ${boatY + 3}",
        fill = "none", stroke = mist, strokeWidth = 1.0, strokeOpacity = 0.42, lineCap = "round",
    )
    canvas.path(
        "M ${boatCx - boatW / 3} ${boatY + hullH + 4} Q $boatCx ${boatY + hullH + 7} ${boatCx + boatW / 3} ${boatY + hullH + 4}",
        fill = "none", stroke = celadonLight, strokeWidth = 0.8, strokeOpacity = 0.30, lineCap = "round",
    )

    // Near banks, reeds and slender ink leaves. Kept clear of rounded corners.
    canvas.path(
        "M ${x + r} ${bottom - r} Q ${x + r} $bottom ${x + r * 2} $bottom L ${px(0.31)} $bottom " +
            "Q ${px(0.225)} ${py(0.932)} ${px(0.125)} ${py(0.922)} Q ${px(0.05)} ${py(0.915)} ${x + r} ${bottom - r} Z",
        fill = deepInk,
        fillOpacity = 0.94,
    )
    canvas.path(
        "M ${px(0.77)} $bottom Q ${px(0.83)} ${py(0.94)} ${px(0.90)} ${py(0.922)} Q ${px(0.96)} ${py(0.912)} ${right - r} ${bottom - r} " +
            "Q $right $bottom ${right - r * 2} $bottom Z",
        fill = deepInk,
        fillOpacity = 0.94,
    )
    canvas.path(
        "M ${px(0.045)} ${py(0.925)} Q ${px(0.13)} ${py(0.905)} ${px(0.215)} ${py(0.94)}",
        fill = "none", stroke = celadonLight, strokeWidth = 1.0, strokeOpacity = 0.38, lineCap = "round",
    )
    canvas.path(
        "M ${px(0.825)} ${py(0.94)} Q ${px(0.90)} ${py(0.905)} ${px(0.965)} ${py(0.915)}",
        fill = "none", stroke = celadonLight, strokeWidth = 1.0, strokeOpacity = 0.34, lineCap = "round",
    )
    val sway = (Math.floorMod(seed, 5) - 2)
    repeat(7) { i ->
        val leftSide = i < 4
        val fx = if (leftSide) 0.065 + i * 0.037 else 0.815 + (i - 4) * 0.052
        val rx0 = px(fx)
        val baseY = py(0.955 + (i % 2) * 0.01)
        val tipY = py(0.795 + ((i * 3) % 4) * 0.028)
        val lean = (i % 2 * 2 - 1) * (4 + (i % 3) * 2) + sway
        canvas.path(
            "M $rx0 $baseY Q ${rx0 + lean / 2} ${(baseY + tipY) / 2} ${rx0 + lean} $tipY",
            fill = "none", stroke = if (i % 2 == 0) inkTeal else deepInk,
            strokeWidth = 1.3, strokeOpacity = 0.88, lineCap = "round",
        )
        val leafY = (baseY + tipY) / 2 + 2
        val leafTipX = rx0 + lean + (if (i % 2 == 0) 7 else -7)
        val leafTipY = leafY - (h * 0.03).toInt().coerceAtLeast(4)
        canvas.path(
            "M ${rx0 + lean / 2} $leafY Q ${(rx0 + leafTipX) / 2} ${leafY - 2} $leafTipX $leafTipY",
            fill = "none", stroke = deepInk, strokeWidth = 1.5, strokeOpacity = 0.78, lineCap = "round",
        )
    }
}

private fun dynEgDrawAlpine(canvas: DynSvgCanvas, theme: DynTheme, rect: DynSvgRect, radius: Int, seed: Int) {
    val x = rect.x
    val y = rect.y
    val w = rect.w
    val h = rect.h
    val right = rect.right
    val bottom = rect.bottom
    fun px(f: Double): Int = x + (w * f).toInt()
    fun py(f: Double): Int = y + (h * f).toInt()
    val r = radius.coerceIn(0, min(w, h) / 2)
    val celadon = theme.extra(0)
    val ink = theme.ink
    val gold = theme.accent
    val paper = theme.background
    val night = dynMixHex(celadon, ink, 0.72)
    val deep = dynMixHex(celadon, ink, 0.54)
    val coldRock = dynMixHex(celadon, ink, 0.36)
    val snow = dynMixHex(paper, celadon, 0.09)
    val snowShade = dynMixHex(paper, celadon, 0.38)
    val ice = dynMixHex(celadon, paper, 0.58)
    val glow = dynMixHex(gold, paper, 0.18)
    val glowLight = dynMixHex(gold, paper, 0.46)
    val warmSnow = dynMixHex(paper, gold, 0.24)

    val sky = canvas.gradient(
        "egAlpSky",
        listOf(
            0.0 to dynMixHex(celadon, ink, 0.40),
            0.46 to dynMixHex(celadon, paper, 0.46),
            1.0 to dynMixHex(paper, celadon, 0.16),
        ),
    )
    canvas.rect(x, y, w, h, rx = r, fill = sky)

    val sunCx = px(0.805)
    val sunCy = py(0.205)
    val sunR = (min(w, h) * 0.066).toInt().coerceAtLeast(4)
    dynEgSunDisc(canvas, sunCx, sunCy, sunR, glow, 0.13)

    // Distant teal range with thin snow highlights.
    val farRange = "M $x ${py(0.625)} L ${px(0.045)} ${py(0.535)} L ${px(0.085)} ${py(0.56)} " +
        "L ${px(0.14)} ${py(0.455)} L ${px(0.185)} ${py(0.49)} L ${px(0.245)} ${py(0.40)} " +
        "L ${px(0.305)} ${py(0.505)} L ${px(0.36)} ${py(0.465)} L ${px(0.43)} ${py(0.545)} " +
        "L ${px(0.50)} ${py(0.48)} L ${px(0.56)} ${py(0.438)} L ${px(0.63)} ${py(0.515)} " +
        "L ${px(0.70)} ${py(0.47)} L ${px(0.78)} ${py(0.53)} L ${px(0.85)} ${py(0.485)} " +
        "L ${px(0.93)} ${py(0.54)} L $right ${py(0.512)} L $right ${py(0.69)} L $x ${py(0.69)} Z"
    canvas.path(farRange, fill = dynMixHex(celadon, paper, 0.42), fillOpacity = 0.76)
    canvas.path(
        "M ${px(0.245)} ${py(0.40)} L ${px(0.268)} ${py(0.445)} L ${px(0.252)} ${py(0.46)} L ${px(0.238)} ${py(0.438)} Z",
        fill = snow, fillOpacity = 0.62,
    )
    canvas.path(
        "M ${px(0.56)} ${py(0.438)} L ${px(0.583)} ${py(0.475)} L ${px(0.565)} ${py(0.494)} L ${px(0.548)} ${py(0.47)} Z",
        fill = snow, fillOpacity = 0.58,
    )
    canvas.path(
        "M ${px(0.14)} ${py(0.455)} L ${px(0.16)} ${py(0.495)} L ${px(0.145)} ${py(0.505)} Z",
        fill = ice, fillOpacity = 0.45,
    )
    canvas.path(
        "M ${px(0.02)} ${py(0.62)} Q ${px(0.24)} ${py(0.592)} ${px(0.47)} ${py(0.61)} " +
            "Q ${px(0.72)} ${py(0.63)} ${px(0.98)} ${py(0.596)} L ${px(0.98)} ${py(0.625)} " +
            "Q ${px(0.72)} ${py(0.658)} ${px(0.46)} ${py(0.638)} Q ${px(0.23)} ${py(0.622)} ${px(0.02)} ${py(0.648)} Z",
        fill = snow, fillOpacity = 0.46,
    )

    // Left secondary summit: shadow planes, broken snow line and crevices.
    canvas.path(
        "M ${px(0.025)} ${py(0.745)} L ${px(0.075)} ${py(0.615)} L ${px(0.12)} ${py(0.56)} " +
            "L ${px(0.155)} ${py(0.455)} L ${px(0.195)} ${py(0.36)} L ${px(0.225)} ${py(0.305)} " +
            "L ${px(0.245)} ${py(0.345)} L ${px(0.27)} ${py(0.42)} L ${px(0.315)} ${py(0.50)} " +
            "L ${px(0.36)} ${py(0.60)} L ${px(0.43)} ${py(0.745)} Z",
        fill = dynMixHex(celadon, ink, 0.47),
        fillOpacity = 0.97,
    )
    canvas.path(
        "M ${px(0.025)} ${py(0.745)} L ${px(0.075)} ${py(0.615)} L ${px(0.12)} ${py(0.56)} " +
            "L ${px(0.155)} ${py(0.455)} L ${px(0.195)} ${py(0.36)} L ${px(0.225)} ${py(0.305)} " +
            "L ${px(0.215)} ${py(0.405)} L ${px(0.185)} ${py(0.51)} L ${px(0.14)} ${py(0.60)} L ${px(0.15)} ${py(0.70)} Z",
        fill = night, fillOpacity = 0.58,
    )
    canvas.path(
        "M ${px(0.225)} ${py(0.305)} L ${px(0.245)} ${py(0.345)} L ${px(0.27)} ${py(0.42)} " +
            "L ${px(0.315)} ${py(0.50)} L ${px(0.36)} ${py(0.60)} L ${px(0.43)} ${py(0.745)} " +
            "L ${px(0.30)} ${py(0.745)} L ${px(0.285)} ${py(0.59)} L ${px(0.255)} ${py(0.49)} L ${px(0.242)} ${py(0.39)} Z",
        fill = coldRock, fillOpacity = 0.72,
    )
    canvas.path(
        "M ${px(0.195)} ${py(0.36)} L ${px(0.175)} ${py(0.415)} L ${px(0.195)} ${py(0.43)} L ${px(0.18)} ${py(0.47)} " +
            "L ${px(0.212)} ${py(0.448)} L ${px(0.22)} ${py(0.492)} L ${px(0.242)} ${py(0.455)} L ${px(0.238)} ${py(0.50)} " +
            "L ${px(0.262)} ${py(0.45)} L ${px(0.274)} ${py(0.43)} L ${px(0.255)} ${py(0.395)} L ${px(0.27)} ${py(0.42)} " +
            "L ${px(0.245)} ${py(0.345)} L ${px(0.225)} ${py(0.305)} Z",
        fill = snow, fillOpacity = 0.92,
    )
    canvas.path(
        "M ${px(0.195)} ${py(0.36)} L ${px(0.175)} ${py(0.415)} L ${px(0.195)} ${py(0.43)} L ${px(0.18)} ${py(0.47)} " +
            "L ${px(0.212)} ${py(0.448)} L ${px(0.22)} ${py(0.492)} L ${px(0.23)} ${py(0.43)} L ${px(0.215)} ${py(0.39)} Z",
        fill = snowShade, fillOpacity = 0.52,
    )
    canvas.path(
        "M ${px(0.222)} ${py(0.318)} L ${px(0.215)} ${py(0.36)} L ${px(0.225)} ${py(0.405)} L ${px(0.206)} ${py(0.432)}",
        fill = "none", stroke = night, strokeWidth = 1.0, strokeOpacity = 0.58, lineCap = "round", lineJoin = "round",
    )
    canvas.path(
        "M ${px(0.242)} ${py(0.36)} L ${px(0.238)} ${py(0.40)} L ${px(0.255)} ${py(0.425)}",
        fill = "none", stroke = night, strokeWidth = 0.9, strokeOpacity = 0.46, lineCap = "round",
    )
    canvas.path(
        "M ${px(0.185)} ${py(0.46)} L ${px(0.20)} ${py(0.50)} L ${px(0.192)} ${py(0.56)}",
        fill = "none", stroke = night, strokeWidth = 0.9, strokeOpacity = 0.42, lineCap = "round",
    )
    canvas.path(
        "M ${px(0.288)} ${py(0.54)} L ${px(0.305)} ${py(0.62)} L ${px(0.295)} ${py(0.68)}",
        fill = "none", stroke = deep, strokeWidth = 0.9, strokeOpacity = 0.38, lineCap = "round",
    )
    canvas.path(
        "M ${px(0.205)} ${py(0.505)} L ${px(0.19)} ${py(0.55)} L ${px(0.20)} ${py(0.60)}",
        fill = "none", stroke = snowShade, strokeWidth = 1.3, strokeOpacity = 0.50, lineCap = "round",
    )
    canvas.path(
        "M ${px(0.25)} ${py(0.505)} L ${px(0.255)} ${py(0.56)} L ${px(0.242)} ${py(0.61)}",
        fill = "none", stroke = snowShade, strokeWidth = 1.1, strokeOpacity = 0.42, lineCap = "round",
    )

    // Main massif: cold shadow wall and sunlit golden east face.
    canvas.path(
        "M ${px(0.33)} ${py(0.76)} L ${px(0.405)} ${py(0.605)} L ${px(0.455)} ${py(0.535)} " +
            "L ${px(0.485)} ${py(0.42)} L ${px(0.535)} ${py(0.33)} L ${px(0.575)} ${py(0.255)} " +
            "L ${px(0.612)} ${py(0.17)} L ${px(0.625)} ${py(0.148)} L ${px(0.64)} ${py(0.182)} " +
            "L ${px(0.655)} ${py(0.235)} L ${px(0.69)} ${py(0.257)} L ${px(0.712)} ${py(0.305)} " +
            "L ${px(0.762)} ${py(0.365)} L ${px(0.805)} ${py(0.45)} L ${px(0.875)} ${py(0.575)} " +
            "L ${px(0.955)} ${py(0.76)} Z",
        fill = deep,
        fillOpacity = 0.98,
    )
    canvas.path(
        "M ${px(0.33)} ${py(0.76)} L ${px(0.405)} ${py(0.605)} L ${px(0.455)} ${py(0.535)} " +
            "L ${px(0.485)} ${py(0.42)} L ${px(0.535)} ${py(0.33)} L ${px(0.575)} ${py(0.255)} " +
            "L ${px(0.612)} ${py(0.17)} L ${px(0.625)} ${py(0.148)} L ${px(0.618)} ${py(0.26)} " +
            "L ${px(0.63)} ${py(0.36)} L ${px(0.60)} ${py(0.50)} L ${px(0.56)} ${py(0.63)} L ${px(0.54)} ${py(0.76)} Z",
        fill = night,
        fillOpacity = 0.66,
    )
    val glowFace = canvas.gradient(
        "egAlpGlow",
        listOf(
            0.0 to glowLight,
            0.55 to dynMixHex(gold, paper, 0.14),
            1.0 to dynMixHex(gold, celadon, 0.18),
        ),
    )
    canvas.path(
        "M ${px(0.625)} ${py(0.148)} L ${px(0.64)} ${py(0.182)} L ${px(0.655)} ${py(0.235)} " +
            "L ${px(0.69)} ${py(0.257)} L ${px(0.712)} ${py(0.305)} L ${px(0.762)} ${py(0.365)} " +
            "L ${px(0.805)} ${py(0.45)} L ${px(0.875)} ${py(0.575)} L ${px(0.955)} ${py(0.76)} " +
            "L ${px(0.79)} ${py(0.76)} L ${px(0.735)} ${py(0.595)} L ${px(0.69)} ${py(0.505)} " +
            "L ${px(0.66)} ${py(0.405)} L ${px(0.645)} ${py(0.30)} Z",
        fill = glowFace,
        fillOpacity = 0.96,
    )
    canvas.path(
        "M ${px(0.69)} ${py(0.257)} L ${px(0.712)} ${py(0.305)} L ${px(0.762)} ${py(0.365)} " +
            "L ${px(0.805)} ${py(0.45)} L ${px(0.875)} ${py(0.575)} L ${px(0.955)} ${py(0.76)} " +
            "L ${px(0.86)} ${py(0.76)} L ${px(0.80)} ${py(0.60)} L ${px(0.74)} ${py(0.49)} " +
            "L ${px(0.70)} ${py(0.40)} L ${px(0.675)} ${py(0.31)} Z",
        fill = dynMixHex(gold, ink, 0.24),
        fillOpacity = 0.32,
    )

    // Complex snow field with descending tongues and shadowed lower snow.
    canvas.path(
        "M ${px(0.625)} ${py(0.148)} L ${px(0.612)} ${py(0.17)} L ${px(0.575)} ${py(0.255)} " +
            "L ${px(0.535)} ${py(0.33)} L ${px(0.485)} ${py(0.42)} L ${px(0.50)} ${py(0.415)} " +
            "L ${px(0.52)} ${py(0.455)} L ${px(0.545)} ${py(0.415)} L ${px(0.57)} ${py(0.47)} " +
            "L ${px(0.59)} ${py(0.405)} L ${px(0.615)} ${py(0.35)} L ${px(0.64)} ${py(0.295)} " +
            "L ${px(0.655)} ${py(0.262)} L ${px(0.635)} ${py(0.25)} L ${px(0.655)} ${py(0.235)} " +
            "L ${px(0.64)} ${py(0.182)} Z",
        fill = snow,
        fillOpacity = 0.95,
    )
    canvas.path(
        "M ${px(0.612)} ${py(0.17)} L ${px(0.575)} ${py(0.255)} L ${px(0.535)} ${py(0.33)} " +
            "L ${px(0.485)} ${py(0.42)} L ${px(0.50)} ${py(0.415)} L ${px(0.52)} ${py(0.455)} " +
            "L ${px(0.545)} ${py(0.415)} L ${px(0.55)} ${py(0.34)} L ${px(0.585)} ${py(0.265)} L ${px(0.62)} ${py(0.20)} Z",
        fill = snowShade,
        fillOpacity = 0.52,
    )
    canvas.path(
        "M ${px(.625)} ${py(.148)} L ${px(.64)} ${py(.182)} L ${px(.655)} ${py(.235)} L ${px(.63)} ${py(.235)} " +
            "L ${px(.60)} ${py(.215)} L ${px(.607)} ${py(.178)} Z",
        fill = warmSnow,
        fillOpacity = 0.88,
    )
    canvas.path(
        "M ${px(.47)} ${py(.46)} L ${px(.495)} ${py(.49)} L ${px(.482)} ${py(.54)} L ${px(.455)} ${py(.505)} Z",
        fill = snowShade, fillOpacity = 0.62,
    )
    canvas.path(
        "M ${px(.55)} ${py(.49)} L ${px(.58)} ${py(.505)} L ${px(.565)} ${py(.565)} L ${px(.538)} ${py(.535)} Z",
        fill = snowShade, fillOpacity = 0.58,
    )
    canvas.path(
        "M ${px(.60)} ${py(.44)} L ${px(.625)} ${py(.455)} L ${px(.615)} ${py(.515)} L ${px(.59)} ${py(.48)} Z",
        fill = snowShade, fillOpacity = 0.50,
    )
    canvas.path(
        "M ${px(.70)} ${py(.275)} L ${px(.725)} ${py(.325)} L ${px(.705)} ${py(.35)} L ${px(.68)} ${py(.31)} Z",
        fill = warmSnow, fillOpacity = 0.78,
    )

    // Rock fractures crossing snow and stone.
    val fracture = night
    canvas.path(
        "M ${px(.625)} ${py(.155)} L ${px(.617)} ${py(.235)} L ${px(.633)} ${py(.30)} L ${px(.61)} ${py(.37)} L ${px(.63)} ${py(.445)}",
        fill = "none", stroke = fracture, strokeWidth = 1.05, strokeOpacity = 0.56, lineCap = "round", lineJoin = "round",
    )
    canvas.path(
        "M ${px(.578)} ${py(.255)} L ${px(.56)} ${py(.33)} L ${px(.575)} ${py(.385)} L ${px(.555)} ${py(.46)}",
        fill = "none", stroke = fracture, strokeWidth = 1.0, strokeOpacity = 0.48, lineCap = "round", lineJoin = "round",
    )
    canvas.path(
        "M ${px(.66)} ${py(.24)} L ${px(.68)} ${py(.33)} L ${px(.665)} ${py(.41)} L ${px(.69)} ${py(.49)}",
        fill = "none", stroke = deep, strokeWidth = 1.0, strokeOpacity = 0.44, lineCap = "round", lineJoin = "round",
    )
    canvas.path(
        "M ${px(.73)} ${py(.32)} L ${px(.748)} ${py(.42)} L ${px(.74)} ${py(.51)} L ${px(.775)} ${py(.615)}",
        fill = "none", stroke = deep, strokeWidth = 0.95, strokeOpacity = 0.40, lineCap = "round", lineJoin = "round",
    )
    canvas.path(
        "M ${px(.51)} ${py(.41)} L ${px(.498)} ${py(.50)} L ${px(.515)} ${py(.585)}",
        fill = "none", stroke = fracture, strokeWidth = 0.95, strokeOpacity = 0.46, lineCap = "round", lineJoin = "round",
    )
    canvas.path(
        "M ${px(.82)} ${py(.49)} L ${px(.835)} ${py(.57)} L ${px(.83)} ${py(.64)} L ${px(.855)} ${py(.70)}",
        fill = "none", stroke = deep, strokeWidth = 0.9, strokeOpacity = 0.34, lineCap = "round", lineJoin = "round",
    )

    // Crisp snow line and alpenglow ridge.
    canvas.path(
        "M ${px(.50)} ${py(.415)} L ${px(.52)} ${py(.455)} L ${px(.545)} ${py(.415)} L ${px(.57)} ${py(.47)} " +
            "L ${px(.59)} ${py(.405)} L ${px(.615)} ${py(.35)} L ${px(.64)} ${py(.295)}",
        fill = "none", stroke = snow, strokeWidth = 1.15, strokeOpacity = 0.70, lineCap = "round", lineJoin = "round",
    )
    canvas.path(
        "M ${px(.625)} ${py(.148)} L ${px(.64)} ${py(.182)} L ${px(.655)} ${py(.235)} L ${px(.69)} ${py(.257)} " +
            "L ${px(.712)} ${py(.305)} L ${px(.762)} ${py(.365)}",
        fill = "none", stroke = glowLight, strokeWidth = 1.7, strokeOpacity = 0.92, lineCap = "round", lineJoin = "round",
    )
    canvas.path(
        "M ${px(.655)} ${py(.235)} L ${px(.648)} ${py(.30)} L ${px(.665)} ${py(.40)}",
        fill = "none", stroke = glowLight, strokeWidth = 0.9, strokeOpacity = 0.54, lineCap = "round", lineJoin = "round",
    )
    canvas.path(
        "M ${px(.38)} ${py(.63)} L ${px(.44)} ${py(.60)} L ${px(.49)} ${py(.54)}",
        fill = "none", stroke = ice, strokeWidth = 0.9, strokeOpacity = 0.28, lineCap = "round",
    )
    canvas.path(
        "M ${px(.43)} ${py(.69)} L ${px(.50)} ${py(.635)} L ${px(.56)} ${py(.60)}",
        fill = "none", stroke = ice, strokeWidth = 0.9, strokeOpacity = 0.22, lineCap = "round",
    )

    // Valley mist at the mountain foot.
    canvas.path(
        "M ${px(.012)} ${py(.692)} Q ${px(.24)} ${py(.664)} ${px(.46)} ${py(.681)} " +
            "Q ${px(.72)} ${py(.70)} ${px(.988)} ${py(.67)} L ${px(.988)} ${py(.70)} " +
            "Q ${px(.72)} ${py(.728)} ${px(.46)} ${py(.71)} Q ${px(.24)} ${py(.694)} ${px(.012)} ${py(.72)} Z",
        fill = snow, fillOpacity = 0.56,
    )

    val midGround = "M $x ${py(.728)} L $right ${py(.728)} L $right ${bottom - r} Q $right $bottom ${right - r} $bottom " +
        "L ${x + r} $bottom Q $x $bottom $x ${bottom - r} Z"
    canvas.path(midGround, fill = deep, fillOpacity = 0.98)

    // Foreground slope with rounded lower corners.
    canvas.path(
        "M ${x + r} ${bottom - r} Q ${x + r} $bottom ${x + r * 2} $bottom L ${right - r * 2} $bottom " +
            "Q $right $bottom ${right - r} ${bottom - r} L ${right - r} ${py(.865)} " +
            "Q ${px(.82)} ${py(.80)} ${px(.64)} ${py(.845)} Q ${px(.46)} ${py(.875)} ${px(.26)} ${py(.822)} " +
            "Q ${px(.12)} ${py(.798)} ${x + r} ${py(.865)} Z",
        fill = night,
        fillOpacity = 0.98,
    )
    canvas.path(
        "M ${px(.10)} ${py(.842)} Q ${px(.20)} ${py(.806)} ${px(.33)} ${py(.834)}",
        fill = "none", stroke = ice, strokeWidth = 1.2, strokeOpacity = 0.35, lineCap = "round",
    )
    canvas.path(
        "M ${px(.63)} ${py(.854)} Q ${px(.77)} ${py(.812)} ${px(.90)} ${py(.846)}",
        fill = "none", stroke = ice, strokeWidth = 1.1, strokeOpacity = 0.30, lineCap = "round",
    )

    // Staggered fir forest: pale receding trees, dark near silhouettes.
    val backTree = dynMixHex(celadon, ink, 0.30)
    val midTree = dynMixHex(celadon, ink, 0.62)
    val frontTree = dynMixHex(night, ink, 0.22)
    val treeH = (h * 0.20).toInt().coerceAtLeast(18)
    dynEgAlpineFir(canvas, px(.385), py(.85), (h * .085).toInt().coerceAtLeast(10), midTree, ice, 0.72)
    dynEgAlpineFir(canvas, px(.69), py(.842), (h * .075).toInt().coerceAtLeast(9), midTree, ice, 0.66)
    dynEgAlpineFir(canvas, px(.125), py(.872), (h * .145).toInt().coerceAtLeast(14), backTree, ice, 0.84)
    dynEgAlpineFir(canvas, px(.92), py(.878), (h * .145).toInt().coerceAtLeast(14), backTree, ice, 0.82)
    dynEgAlpineFir(canvas, px(.205), py(.888), (treeH * 0.74).toInt().coerceAtLeast(13), midTree, ice, 0.90)
    dynEgAlpineFir(canvas, px(.285), py(.862), (treeH * 0.54).toInt().coerceAtLeast(10), midTree, ice, 0.86)
    dynEgAlpineFir(canvas, px(.10), py(.898), treeH, frontTree, ice, 0.96)
    dynEgAlpineFir(canvas, px(.165), py(.912), (treeH * 1.06).toInt().coerceAtLeast(18), frontTree, ice, 0.97)
    dynEgAlpineFir(canvas, px(.845), py(.892), (treeH * 0.88).toInt().coerceAtLeast(15), midTree, ice, 0.92)
    dynEgAlpineFir(canvas, px(.885), py(.905), (treeH * 1.04).toInt().coerceAtLeast(18), frontTree, ice, 0.96)
    dynEgAlpineFir(canvas, px(.765), py(.868), (treeH * 0.56).toInt().coerceAtLeast(10), backTree, ice, 0.78)

    canvas.path(
        "M ${px(.10)} ${py(.915)} Q ${px(.18)} ${py(.899)} ${px(.27)} ${py(.918)}",
        fill = "none", stroke = snowShade, strokeWidth = 1.3, strokeOpacity = 0.42, lineCap = "round",
    )
    canvas.path(
        "M ${px(.70)} ${py(.902)} Q ${px(.80)} ${py(.882)} ${px(.895)} ${py(.914)}",
        fill = "none", stroke = snowShade, strokeWidth = 1.3, strokeOpacity = 0.38, lineCap = "round",
    )
    val birdColor = dynMixHex(night, gold, 0.14)
    dynEgBird(canvas, px(.33), py(.18), (w * .016).toInt().coerceAtLeast(2), birdColor, 0.52, 1.1)
    dynEgBird(canvas, px(.395), py(.225), (w * .012).toInt().coerceAtLeast(2), birdColor, 0.40, 1.0)
    dynEgBird(canvas, px(.47), py(.155), (w * .010).toInt().coerceAtLeast(2), birdColor, 0.34, 0.9)
}

// Slender curved fir silhouette for the alpine foreground.
private fun dynEgAlpineFir(
    canvas: DynSvgCanvas,
    cx: Int,
    baseY: Int,
    height: Int,
    color: String,
    lit: String,
    opacity: Double,
) {
    val hh = height.coerceAtLeast(9)
    val half = (hh * 0.235).toInt().coerceAtLeast(2)
    canvas.line(cx, baseY, cx, baseY - (hh * 3) / 5, color, 1.4, opacity, lineCap = "round")
    repeat(4) { i ->
        val topY = baseY - hh + (hh * 0.15 * i).toInt()
        val sideY = topY + (hh * 0.22).toInt().coerceAtLeast(3)
        val midY = topY + ((sideY - topY) * 2) / 3
        val hw = (half * (0.45 + i * 0.20)).toInt().coerceAtLeast(2)
        val tier = "M $cx $topY Q ${cx + hw / 2} $midY ${cx + hw} $sideY " +
            "Q ${cx + hw / 2} ${sideY - 1} $cx ${sideY - 1} " +
            "Q ${cx - hw / 2} ${sideY - 1} ${cx - hw} $sideY " +
            "Q ${cx - hw / 2} $midY $cx $topY Z"
        canvas.path(tier, fill = color, fillOpacity = opacity)
    }
    canvas.line(
        cx + 1,
        baseY - hh + 2,
        cx + (half * 0.34).toInt().coerceAtLeast(1),
        baseY - (hh * 0.71).toInt(),
        lit,
        1.0,
        opacity * 0.52,
        lineCap = "round",
    )
}

// Layered wave stroke: three soft scallops with a fine curling crest.
private fun dynEgCoastWave(
    canvas: DynSvgCanvas,
    sx: Int,
    wy: Int,
    len: Int,
    amp: Int,
    color: String,
    width: Double,
    opacity: Double,
) {
    if (len < 6) return
    val a = amp.coerceAtLeast(1)
    val third = len / 3
    val d = "M $sx $wy Q ${sx + third / 2} ${wy - a} ${sx + third} $wy " +
        "Q ${sx + third + third / 2} ${wy + a / 2} ${sx + third * 2} $wy " +
        "Q ${sx + third * 2 + third / 2} ${wy - a} ${sx + len} $wy"
    canvas.path(d, fill = "none", stroke = color, strokeWidth = width, strokeOpacity = opacity, lineCap = "round")
}

// Compact two-plane coastal reef with a lit right face and foam collar.
private fun dynEgReefRock(
    canvas: DynSvgCanvas,
    cx: Int,
    baseY: Int,
    rockW: Int,
    rockH: Int,
    lit: String,
    shade: String,
    edge: String,
    foam: String,
) {
    val rw = rockW.coerceAtLeast(8)
    val rh = rockH.coerceAtLeast(6)
    val half = rw / 2
    val left = cx - half
    val right = cx + half
    val top = baseY - rh
    val apexX = cx - rw / 16
    val shoulderX = cx + rw / 7
    val shoulderY = top + rh / 6
    canvas.path(
        "M $left $baseY Q ${left + rw / 14} ${baseY - rh / 2} ${cx - rw / 5} ${top + rh / 5} " +
            "L $apexX $top L $shoulderX $shoulderY Q ${right - rw / 10} ${baseY - rh / 2} $right $baseY Z",
        fill = shade,
    )
    canvas.path(
        "M $shoulderX $shoulderY Q ${right - rw / 10} ${baseY - rh / 2} $right $baseY " +
            "L ${cx + rw / 14} $baseY Q ${cx + rw / 10} ${baseY - rh / 2} $apexX $top Z",
        fill = lit,
        fillOpacity = 0.82,
    )
    canvas.path(
        "M $shoulderX $shoulderY Q ${right - rw / 10} ${baseY - rh / 2} $right $baseY",
        fill = "none", stroke = edge, strokeWidth = 1.0, strokeOpacity = 0.58, lineCap = "round",
    )
    canvas.path(
        "M $apexX $top Q ${cx - rw / 12} ${baseY - rh / 2} ${cx + rw / 14} $baseY",
        fill = "none", stroke = edge, strokeWidth = 0.9, strokeOpacity = 0.34, lineCap = "round",
    )
    canvas.path(
        "M ${left + rw / 7} ${baseY - rh / 3} Q $cx ${baseY - rh / 4} ${right - rw / 8} ${baseY - rh / 2}",
        fill = "none", stroke = shade, strokeWidth = 0.9, strokeOpacity = 0.55, lineCap = "round",
    )
    canvas.path(
        "M ${left - rw / 14} $baseY Q ${left + rw / 5} ${baseY - 2} $cx $baseY " +
            "Q ${cx + rw / 4} ${baseY - 2} ${right + rw / 14} $baseY",
        fill = "none", stroke = foam, strokeWidth = 1.4, strokeOpacity = 0.82, lineCap = "round",
    )
}

private fun dynEgDrawCoast(canvas: DynSvgCanvas, theme: DynTheme, rect: DynSvgRect, radius: Int, seed: Int) {
    val x = rect.x
    val y = rect.y
    val w = rect.w
    val h = rect.h
    val right = rect.right
    val bottom = rect.bottom
    fun px(f: Double): Int = x + (w * f).toInt()
    fun py(f: Double): Int = y + (h * f).toInt()
    val r = radius.coerceIn(0, min(w, h) / 2)
    val celadon = theme.extra(0)
    val ink = theme.ink
    val gold = theme.accent
    val paper = theme.background
    val seaAbyss = dynMixHex(celadon, ink, 0.62)
    val seaDeep = dynMixHex(celadon, ink, 0.40)
    val seaMid = dynMixHex(celadon, ink, 0.14)
    val inkBlue = dynMixHex(celadon, ink, 0.74)
    val rockDark = dynMixHex(celadon, ink, 0.56)
    val rockMid = dynMixHex(celadon, ink, 0.34)
    val rockLit = dynMixHex(celadon, paper, 0.38)
    val rockEdge = dynMixHex(paper, celadon, 0.22)
    val foam = dynMixHex(paper, celadon, 0.06)
    val foamSoft = dynMixHex(paper, celadon, 0.30)
    val glowSoft = dynMixHex(gold, paper, 0.36)
    val warm = dynMixHex(gold, paper, 0.20)
    val skyTop = dynMixHex(celadon, paper, 0.64)
    val skyLow = dynMixHex(paper, celadon, 0.12)

    val sky = canvas.gradient(
        "egCoastSky",
        listOf(
            0.0 to skyTop,
            0.62 to dynMixHex(celadon, paper, 0.34),
            1.0 to skyLow,
        ),
    )
    canvas.rect(x, y, w, h, rx = r, fill = sky)

    val sunCx = px(0.815)
    val sunCy = py(0.19)
    val sunR = (min(w, h) * 0.062).toInt().coerceAtLeast(4)
    dynEgSunDisc(canvas, sunCx, sunCy, sunR, dynMixHex(gold, paper, 0.14), 0.12)
    canvas.rect(px(.09), py(.145), (w * .28).toInt(), (h * .018).toInt().coerceAtLeast(2), rx = 2, fill = paper, fillOpacity = 0.36)
    canvas.rect(px(.24), py(.172), (w * .16).toInt(), (h * .014).toInt().coerceAtLeast(2), rx = 2, fill = paper, fillOpacity = 0.28)
    canvas.rect(px(.57), py(.118), (w * .20).toInt(), (h * .014).toInt().coerceAtLeast(2), rx = 2, fill = paper, fillOpacity = 0.24)

    // Distant low islands hugging the horizon.
    val horizon = py(.44)
    canvas.path(
        "M ${px(.68)} $horizon Q ${px(.73)} ${py(.40)} ${px(.79)} ${py(.405)} " +
            "Q ${px(.84)} ${py(.412)} ${px(.88)} ${py(.392)} Q ${px(.91)} ${py(.38)} ${px(.94)} ${py(.398)} " +
            "L $right ${py(.404)} L $right $horizon Z",
        fill = dynMixHex(celadon, paper, 0.46),
        fillOpacity = 0.74,
    )
    canvas.path(
        "M ${px(.69)} $horizon Q ${px(.74)} ${py(.414)} ${px(.80)} ${py(.418)} Q ${px(.86)} ${py(.423)} ${px(.94)} ${py(.411)}",
        fill = "none", stroke = foamSoft, strokeWidth = 0.9, strokeOpacity = 0.38, lineCap = "round",
    )
    canvas.path(
        "M $x $horizon Q ${px(.04)} ${py(.415)} ${px(.075)} ${py(.425)} Q ${px(.10)} ${py(.432)} ${px(.125)} $horizon Z",
        fill = dynMixHex(celadon, paper, 0.38),
        fillOpacity = 0.62,
    )

    val seaPath = "M $x $horizon L $right $horizon L $right ${bottom - r} Q $right $bottom ${right - r} $bottom " +
        "L ${x + r} $bottom Q $x $bottom $x ${bottom - r} Z"
    val sea = canvas.gradient(
        "egCoastSea",
        listOf(
            0.0 to dynMixHex(celadon, ink, 0.05),
            0.22 to seaMid,
            0.58 to seaDeep,
            1.0 to seaAbyss,
        ),
    )
    canvas.path(seaPath, fill = sea)
    canvas.line(x + r + 2, horizon, right - r - 2, horizon, foamSoft, 1.0, 0.55)

    // Warm sun path on the water.
    repeat(5) { i ->
        val ry = horizon + (h * (0.035 + i * 0.026)).toInt()
        if (ry < bottom - r - 8) {
            val half = (w * (0.055 - i * 0.008)).toInt().coerceAtLeast(3)
            val cx = sunCx + (if (i % 2 == 0) -1 else 1) * (w * 0.012).toInt()
            val lx = (cx - half).coerceAtLeast(x + r + 2)
            val ex = (cx + half).coerceAtMost(right - r - 2)
            if (ex - lx > 4) {
                canvas.rect(lx, ry, ex - lx, (h * 0.008).toInt().coerceAtLeast(2), rx = 2, fill = warm, fillOpacity = 0.60 - i * 0.09)
            }
        }
    }

    // Middle-distance wave lanes.
    dynEgCoastWave(canvas, px(.43), py(.482), (w * .23).toInt(), (h * .008).toInt().coerceAtLeast(1), foam, 0.9, 0.32)
    dynEgCoastWave(canvas, px(.58), py(.525), (w * .22).toInt(), (h * .009).toInt().coerceAtLeast(1), foam, 0.9, 0.28)
    dynEgCoastWave(canvas, px(.41), py(.568), (w * .30).toInt(), (h * .010).toInt().coerceAtLeast(1), foam, 1.0, 0.26)
    dynEgCoastWave(canvas, px(.62), py(.612), (w * .21).toInt(), (h * .010).toInt().coerceAtLeast(1), foam, 1.0, 0.25)

    // Left headland cliff, built in shadowed and sunlit rock planes.
    val plateauY = py(.492)
    canvas.path(
        "M $x ${py(.685)} Q ${px(.035)} ${py(.62)} ${px(.075)} ${py(.575)} Q ${px(.09)} ${py(.545)} ${px(.105)} ${py(.525)} " +
            "L ${px(.132)} ${py(.502)} L ${px(.138)} $plateauY L ${px(.214)} $plateauY L ${px(.236)} ${py(.512)} " +
            "Q ${px(.27)} ${py(.545)} ${px(.30)} ${py(.60)} Q ${px(.335)} ${py(.64)} ${px(.385)} ${py(.688)} " +
            "Q ${px(.25)} ${py(.704)} ${px(.12)} ${py(.70)} Q ${px(.04)} ${py(.698)} $x ${py(.685)} Z",
        fill = rockDark,
    )
    canvas.path(
        "M ${px(.075)} ${py(.575)} Q ${px(.09)} ${py(.545)} ${px(.105)} ${py(.525)} L ${px(.132)} ${py(.502)} " +
            "L ${px(.138)} $plateauY L ${px(.148)} ${py(.60)} Q ${px(.115)} ${py(.635)} ${px(.098)} ${py(.612)} Z",
        fill = inkBlue,
        fillOpacity = 0.56,
    )
    canvas.path(
        "M ${px(.214)} $plateauY L ${px(.236)} ${py(.512)} Q ${px(.27)} ${py(.545)} ${px(.30)} ${py(.60)} " +
            "L ${px(.315)} ${py(.638)} L ${px(.275)} ${py(.655)} Q ${px(.25)} ${py(.59)} ${px(.22)} ${py(.55)} " +
            "L ${px(.205)} $plateauY Z",
        fill = rockLit,
        fillOpacity = 0.62,
    )
    canvas.path(
        "M ${px(.20)} ${py(.63)} Q ${px(.27)} ${py(.60)} ${px(.33)} ${py(.65)} L ${px(.385)} ${py(.688)} " +
            "Q ${px(.25)} ${py(.704)} ${px(.12)} ${py(.70)} L ${px(.14)} ${py(.655)} Z",
        fill = inkBlue,
        fillOpacity = 0.46,
    )
    canvas.path(
        "M ${px(.214)} $plateauY L ${px(.236)} ${py(.512)} Q ${px(.27)} ${py(.545)} ${px(.30)} ${py(.60)}",
        fill = "none", stroke = glowSoft, strokeWidth = 1.2, strokeOpacity = 0.55, lineCap = "round", lineJoin = "round",
    )
    canvas.path(
        "M ${px(.075)} ${py(.575)} Q ${px(.09)} ${py(.545)} ${px(.105)} ${py(.525)} L ${px(.132)} ${py(.502)}",
        fill = "none", stroke = foamSoft, strokeWidth = 1.0, strokeOpacity = 0.38, lineCap = "round", lineJoin = "round",
    )
    canvas.path(
        "M ${px(.15)} ${py(.54)} L ${px(.185)} ${py(.575)} L ${px(.178)} ${py(.64)}",
        fill = "none", stroke = inkBlue, strokeWidth = 0.9, strokeOpacity = 0.34, lineCap = "round",
    )
    canvas.path(
        "M ${px(.245)} ${py(.54)} L ${px(.265)} ${py(.60)} L ${px(.295)} ${py(.665)}",
        fill = "none", stroke = inkBlue, strokeWidth = 0.8, strokeOpacity = 0.28, lineCap = "round",
    )

    // Lighthouse: complete tower, warm lantern, gallery and roof on the plateau.
    val lx = px(.176)
    val lhW = (w * .052).toInt().coerceAtLeast(9)
    val lhH = (h * .145).toInt().coerceAtLeast(20)
    val roofH = (h * .040).toInt().coerceAtLeast(7)
    val bw = lhW / 2
    val tw = lhW / 3
    val lhTopY = plateauY - lhH
    val roomH = (lhH * .24).toInt().coerceAtLeast(5)
    val lanternHalf = (lhW * .34).toInt().coerceAtLeast(3)
    val roomBottom = lhTopY - 2
    val roomTop = roomBottom - roomH
    val roofPeak = roomTop - roofH
    val towerWhite = dynMixHex(paper, gold, 0.07)

    canvas.circle(lx, roomTop + roomH / 2, lanternHalf + 3, fill = gold, fillOpacity = 0.12)
    canvas.path(
        "M ${lx - bw} $plateauY L ${lx - tw} $lhTopY L ${lx + tw} $lhTopY L ${lx + bw} $plateauY Z",
        fill = towerWhite,
    )
    canvas.path(
        "M ${lx - bw} $plateauY L ${lx - tw} $lhTopY L ${lx - tw / 4} $lhTopY L ${lx - bw / 4} $plateauY Z",
        fill = dynMixHex(celadon, ink, 0.22),
        fillOpacity = 0.30,
    )
    val bandY = lhTopY + (lhH * .60).toInt()
    val bandH = (lhH * .11).toInt().coerceAtLeast(2)
    val bandHalf = (tw + (bw - tw) * 0.58).toInt()
    canvas.path(
        "M ${lx - bandHalf} $bandY L ${lx + bandHalf} $bandY L ${lx + bandHalf + 1} ${bandY + bandH} " +
            "L ${lx - bandHalf - 1} ${bandY + bandH} Z",
        fill = gold,
    )
    canvas.line(lx - bw, plateauY, lx - tw, lhTopY, inkBlue, 1.0, 0.58, lineCap = "round")
    canvas.line(lx + bw, plateauY, lx + tw, lhTopY, inkBlue, 0.9, 0.42, lineCap = "round")
    canvas.line(lx + tw - 1, lhTopY + 1, lx + bw - 1, plateauY - 1, glowSoft, 0.9, 0.62, lineCap = "round")
    canvas.rect(lx - bw - 1, plateauY - 2, bw * 2 + 2, 3, rx = 1, fill = inkBlue)
    canvas.rect(lx - tw - 2, lhTopY - 2, (tw + 2) * 2, 3, rx = 1, fill = inkBlue)
    canvas.rect(
        lx - lanternHalf, roomTop, lanternHalf * 2, roomH,
        fill = dynMixHex(gold, paper, 0.30),
        stroke = inkBlue,
        strokeWidth = 0.8,
        strokeOpacity = 0.65,
    )
    canvas.line(lx - lanternHalf / 3, roomTop + 1, lx - lanternHalf / 3, roomBottom - 1, inkBlue, 0.7, 0.48)
    canvas.line(lx + lanternHalf / 3, roomTop + 1, lx + lanternHalf / 3, roomBottom - 1, inkBlue, 0.7, 0.48)
    canvas.path(
        "M ${lx - lanternHalf - 1} $roomTop Q $lx ${roomTop - roofH * 2} ${lx + lanternHalf + 1} $roomTop Z",
        fill = inkBlue,
    )
    canvas.line(lx, roofPeak - 1, lx, roofPeak - 4, inkBlue, 1.0, 0.9, lineCap = "round")
    canvas.circle(lx, roofPeak, 1, fill = gold, fillOpacity = 0.9)

    // Foam around the foot of the headland.
    dynEgCoastWave(canvas, px(.03), py(.702), (w * .14).toInt(), (h * .010).toInt().coerceAtLeast(1), foam, 1.3, 0.74)
    dynEgCoastWave(canvas, px(.14), py(.711), (w * .16).toInt(), (h * .012).toInt().coerceAtLeast(1), foam, 1.2, 0.66)
    dynEgCoastWave(canvas, px(.25), py(.704), (w * .15).toInt(), (h * .010).toInt().coerceAtLeast(1), foam, 1.2, 0.70)

    // Foreground fine surf: pale far lines, brighter curled near lines.
    dynEgCoastWave(canvas, px(.49), py(.715), (w * .27).toInt(), (h * .012).toInt().coerceAtLeast(1), foamSoft, 1.1, 0.56)
    dynEgCoastWave(canvas, px(.62), py(.752), (w * .28).toInt(), (h * .013).toInt().coerceAtLeast(1), foam, 1.2, 0.62)
    dynEgCoastWave(canvas, px(.42), py(.79), (w * .25).toInt(), (h * .014).toInt().coerceAtLeast(1), foamSoft, 1.3, 0.68)
    dynEgCoastWave(canvas, px(.55), py(.825), (w * .28).toInt(), (h * .014).toInt().coerceAtLeast(1), foam, 1.4, 0.78)
    dynEgCoastWave(canvas, px(.37), py(.865), (w * .25).toInt(), (h * .015).toInt().coerceAtLeast(1), foam, 1.4, 0.76)

    // Foreground reef clusters, each rock carries a lit face and shadow face.
    val baseY = bottom - 1
    val frontShade = inkBlue
    val frontLit = dynMixHex(celadon, paper, 0.24)
    val backShade = rockMid
    dynEgReefRock(canvas, px(.115), baseY, (w * .075).toInt(), (h * .070).toInt(), rockLit, backShade, rockEdge, foam)
    dynEgReefRock(canvas, px(.275), baseY, (w * .11).toInt(), (h * .095).toInt(), rockLit, backShade, rockEdge, foam)
    dynEgReefRock(canvas, px(.185), baseY, (w * .19).toInt(), (h * .16).toInt(), frontLit, frontShade, rockEdge, foam)
    dynEgReefRock(canvas, px(.745), baseY, (w * .08).toInt(), (h * .065).toInt(), rockLit, backShade, rockEdge, foam)
    dynEgReefRock(canvas, px(.815), baseY, (w * .18).toInt(), (h * .175).toInt(), frontLit, frontShade, rockEdge, foam)
    dynEgReefRock(canvas, px(.89), baseY, (w * .09).toInt(), (h * .105).toInt(), frontLit, frontShade, rockEdge, foam)

    // Brightest near surf in the open water between the reefs.
    dynEgCoastWave(canvas, px(.36), py(.895), (w * .22).toInt(), (h * .013).toInt().coerceAtLeast(1), foam, 1.6, 0.84)
    dynEgCoastWave(canvas, px(.52), py(.925), (w * .20).toInt(), (h * .012).toInt().coerceAtLeast(1), foam, 1.6, 0.86)
    dynEgCoastWave(canvas, px(.34), py(.948), (w * .34).toInt(), (h * .010).toInt().coerceAtLeast(1), foam, 1.7, 0.82)

    val birdColor = dynMixHex(inkBlue, gold, 0.12)
    dynEgBird(canvas, px(.22), py(.115), (w * .016).toInt().coerceAtLeast(2), birdColor, 0.52, 1.1)
    dynEgBird(canvas, px(.30), py(.155), (w * .012).toInt().coerceAtLeast(2), birdColor, 0.40, 1.0)
    dynEgBird(canvas, px(.39), py(.10), (w * .010).toInt().coerceAtLeast(2), birdColor, 0.34, 0.9)
}

private fun dynEgDrawForest(canvas: DynSvgCanvas, theme: DynTheme, rect: DynSvgRect, radius: Int, seed: Int) {
    val x = rect.x
    val y = rect.y
    val w = rect.w
    val h = rect.h
    val right = rect.right
    val bottom = rect.bottom
    val celadon = theme.extra(0)
    val ink = theme.ink
    val gold = theme.accent
    val paper = theme.background
    val horizon = y + (h * 0.55).toInt()

    // Dusk sky: cool celadon paper above, warm gold near the low sun.
    val sky = canvas.gradient(
        "egForestSky",
        listOf(
            0.0 to dynMixHex(paper, celadon, 0.30),
            0.46 to dynMixHex(paper, gold, 0.16),
            0.74 to dynMixHex(gold, paper, 0.44),
            1.0 to dynMixHex(gold, paper, 0.20),
        ),
    )
    canvas.rect(x, y, w, h, rx = radius, fill = sky)
    val sunCx = x + (w * 0.77).toInt()
    val sunCy = y + (h * 0.31).toInt()
    val sunR = (min(w, h) * 0.068).toInt().coerceAtLeast(5)
    dynEgSunDisc(canvas, sunCx, sunCy, sunR, dynMixHex(gold, paper, 0.12), 0.16)
    val shaft = dynMixHex(gold, paper, 0.18)
    canvas.path("M $sunCx $sunCy L ${x + (w * 0.00).toInt()} $horizon L ${x + (w * 0.22).toInt()} $horizon Z", fill = shaft, fillOpacity = 0.20)
    canvas.path("M $sunCx $sunCy L ${x + (w * 0.32).toInt()} $horizon L ${x + (w * 0.52).toInt()} $horizon Z", fill = shaft, fillOpacity = 0.14)
    canvas.path("M $sunCx $sunCy L ${x + (w * 0.58).toInt()} $horizon L ${x + (w * 0.74).toInt()} $horizon Z", fill = shaft, fillOpacity = 0.10)

    // Layered celadon ridges with tiny far groves.
    canvas.path(
        "M $x ${horizon - (h * 0.10).toInt()} Q ${x + (w * 0.22).toInt()} ${horizon - (h * 0.21).toInt()} ${x + (w * 0.46).toInt()} ${horizon - (h * 0.12).toInt()} " +
            "Q ${x + (w * 0.68).toInt()} ${horizon - (h * 0.04).toInt()} $right ${horizon - (h * 0.15).toInt()} L $right $horizon L $x $horizon Z",
        fill = dynMixHex(celadon, paper, 0.50),
        fillOpacity = 0.88,
    )
    canvas.path(
        "M $x ${horizon - (h * 0.03).toInt()} Q ${x + (w * 0.26).toInt()} ${horizon - (h * 0.13).toInt()} ${x + (w * 0.54).toInt()} ${horizon - (h * 0.04).toInt()} " +
            "Q ${x + (w * 0.78).toInt()} ${horizon + (h * 0.015).toInt()} $right ${horizon - (h * 0.07).toInt()} L $right $horizon L $x $horizon Z",
        fill = dynMixHex(celadon, ink, 0.32),
        fillOpacity = 0.92,
    )
    val farGrove = dynMixHex(celadon, ink, 0.50)
    repeat(11) { i ->
        val gx = x + (w * (0.06 + i * 0.086)).toInt()
        val gr = 2 + (i % 3)
        val gy = horizon - (h * 0.05).toInt() - ((i * 37 + seed) % 5) * ((h / 140).coerceAtLeast(1))
        canvas.circle(
            dynEgClamp(gx, x + gr + 2, right - gr - 2),
            dynEgClamp(gy, horizon - (h * 0.16).toInt(), horizon - 3),
            gr,
            fill = farGrove,
            fillOpacity = 0.62,
        )
    }

    // Autumn ground: sunlit gold fading into celadon shadow.
    val ground = canvas.gradient(
        "egForestGround",
        listOf(
            0.0 to dynMixHex(gold, paper, 0.34),
            0.42 to dynMixHex(gold, celadon, 0.34),
            1.0 to dynMixHex(celadon, ink, 0.56),
        ),
    )
    canvas.rect(x, horizon, w, bottom - horizon, fill = ground)
    val shadowTone = dynMixHex(celadon, ink, 0.62)
    canvas.path("M ${x + (w * 0.62).toInt()} ${horizon + (h * 0.015).toInt()} L ${x + (w * 0.94).toInt()} ${horizon + (h * 0.05).toInt()} L ${x + (w * 0.70).toInt()} ${y + (h * 0.70).toInt()} Z", fill = shadowTone, fillOpacity = 0.22)
    canvas.path("M ${x + (w * 0.22).toInt()} ${y + (h * 0.68).toInt()} L ${x + (w * 0.50).toInt()} ${y + (h * 0.70).toInt()} L ${x + (w * 0.08).toInt()} ${y + (h * 0.86).toInt()} Z", fill = shadowTone, fillOpacity = 0.20)

    // Winding footpath from the foreground to the horizon.
    val vx = x + (w * 0.50).toInt()
    val vy = horizon
    val vx2 = vx + (w * 0.02).toInt().coerceAtLeast(3)
    val bxL = x + (w * 0.09).toInt()
    val bxR = x + (w * 0.33).toInt()
    val pathFill = canvas.gradient(
        "egForestPath",
        listOf(0.0 to dynMixHex(gold, paper, 0.22), 0.55 to dynMixHex(paper, gold, 0.34), 1.0 to dynMixHex(paper, celadon, 0.34)),
    )
    val pc1x = x + (w * 0.47).toInt()
    val pc1y = y + (h * 0.73).toInt()
    val pc2x = x + (w * 0.25).toInt()
    val pc2y = y + (h * 0.86).toInt()
    val pc3x = x + (w * 0.35).toInt()
    val pc3y = y + (h * 0.72).toInt()
    val pc4x = x + (w * 0.55).toInt()
    val pc4y = y + (h * 0.90).toInt()
    canvas.path(
        "M $bxL $bottom C $pc2x $pc2y $pc1x $pc1y $vx $vy L $vx2 $vy C $pc3x $pc3y $pc4x $pc4y $bxR $bottom Z",
        fill = pathFill,
        fillOpacity = 0.96,
    )
    canvas.path("M $bxL $bottom C $pc2x $pc2y $pc1x $pc1y $vx $vy", fill = "none", stroke = dynMixHex(celadon, ink, 0.55), strokeWidth = 1.4, strokeOpacity = 0.5)
    canvas.path("M $vx2 $vy C $pc3x $pc3y $pc4x $pc4y $bxR $bottom", fill = "none", stroke = dynMixHex(gold, ink, 0.42), strokeWidth = 1.2, strokeOpacity = 0.45)
    val rut = dynMixHex(gold, ink, 0.33)
    canvas.path("M ${x + (w * 0.16).toInt()} ${bottom - (h * 0.025).toInt()} Q ${x + (w * 0.30).toInt()} ${y + (h * 0.90).toInt()} ${x + (w * 0.38).toInt()} ${y + (h * 0.78).toInt()}", fill = "none", stroke = rut, strokeWidth = 1.0, strokeOpacity = 0.36, lineCap = "round")
    canvas.path("M ${x + (w * 0.25).toInt()} ${bottom - (h * 0.012).toInt()} Q ${x + (w * 0.42).toInt()} ${y + (h * 0.88).toInt()} ${x + (w * 0.455).toInt()} ${y + (h * 0.72).toInt()}", fill = "none", stroke = rut, strokeWidth = 1.0, strokeOpacity = 0.30, lineCap = "round")
    canvas.path("M ${x + (w * 0.45).toInt()} ${y + (h * 0.67).toInt()} Q ${x + (w * 0.475).toInt()} ${y + (h * 0.63).toInt()} ${x + (w * 0.492).toInt()} ${y + (h * 0.58).toInt()}", fill = "none", stroke = rut, strokeWidth = 1.0, strokeOpacity = 0.34, lineCap = "round")
    val pathLight = dynMixHex(gold, paper, 0.20)
    canvas.line(x + (w * 0.13).toInt(), y + (h * 0.94).toInt(), x + (w * 0.23).toInt(), y + (h * 0.935).toInt(), pathLight, 1.2, 0.34, lineCap = "round")
    canvas.line(x + (w * 0.24).toInt(), y + (h * 0.86).toInt(), x + (w * 0.33).toInt(), y + (h * 0.855).toInt(), pathLight, 1.1, 0.30, lineCap = "round")
    canvas.line(x + (w * 0.41).toInt(), y + (h * 0.68).toInt(), x + (w * 0.46).toInt(), y + (h * 0.675).toInt(), pathLight, 1.0, 0.28, lineCap = "round")

    // Long shadows cast by the framing trees (sun sits on the right).
    canvas.path("M ${x + (w * 0.10).toInt()} ${bottom - (h * 0.05).toInt()} L ${x + (w * 0.20).toInt()} ${bottom - (h * 0.06).toInt()} L ${x + (w * 0.02).toInt()} ${bottom - (h * 0.01).toInt()} L ${x + (w * 0.00).toInt()} ${bottom - (h * 0.02).toInt()} Z", fill = shadowTone, fillOpacity = 0.40)
    canvas.path("M ${x + (w * 0.82).toInt()} ${bottom - (h * 0.10).toInt()} L ${x + (w * 0.91).toInt()} ${bottom - (h * 0.11).toInt()} L ${x + (w * 0.62).toInt()} ${bottom - (h * 0.02).toInt()} L ${x + (w * 0.55).toInt()} ${bottom - (h * 0.04).toInt()} Z", fill = shadowTone, fillOpacity = 0.34)
    canvas.path("M ${x + (w * 0.23).toInt()} ${horizon + (h * 0.21).toInt()} L ${x + (w * 0.31).toInt()} ${horizon + (h * 0.21).toInt()} L ${x + (w * 0.13).toInt()} ${horizon + (h * 0.27).toInt()} L ${x + (w * 0.10).toInt()} ${horizon + (h * 0.25).toInt()} Z", fill = shadowTone, fillOpacity = 0.24)

    val leafBright = dynMixHex(gold, paper, 0.10)
    val leafAmber = dynMixHex(gold, ink, 0.26)
    val leafOlive = dynMixHex(gold, celadon, 0.42)
    val leafCeladon = dynMixHex(celadon, ink, 0.42)
    val leafRusset = dynMixHex(leafAmber, ink, 0.30)
    val leafColors = listOf(leafBright, leafAmber, leafOlive, leafCeladon, leafRusset)
    val trunk = dynMixHex(ink, celadon, 0.22)
    // Crown collar: a tapered wood neck that overlaps the trunk top and every branch root drawn by dynEgWoodTree.
    fun woodCollar(cx: Int, baseY: Int, height: Int, lean: Int, color: String, op: Double) {
        val tw = (height * 0.075).toInt().coerceAtLeast(3)
        val forkY = baseY - (height * 0.46).toInt()
        val forkX = cx + (lean * 0.42).toInt()
        val half = tw / 2
        val shoulderY = forkY - (height * 0.065).toInt()
        val topY = forkY - (height * 0.125).toInt()
        canvas.path(
            "M ${forkX - half} ${forkY + 1} L ${forkX - half} $shoulderY Q ${forkX - half} $topY $forkX $topY " +
                "Q ${forkX + half} $topY ${forkX + half} $shoulderY L ${forkX + half} ${forkY + 1} Z",
            fill = color,
            fillOpacity = op,
        )
    }
    // Layered pointed leaves over the round canopy dabs of the two foreground framing trees.
    fun leafSpray(cx: Int, baseY: Int, height: Int, lean: Int, spread: Int, treeSeed: Int, op: Double) {
        val branchDefs = listOf(
            doubleArrayOf(-1.0, 0.55, 0.92, 0.68),
            doubleArrayOf(1.0, 0.50, 0.88, 0.62),
            doubleArrayOf(-1.0, 0.74, 0.72, 0.90),
            doubleArrayOf(1.0, 0.72, 0.78, 0.88),
            doubleArrayOf(0.0, 1.0, 1.0, 1.0),
        )
        val rBase = (height * 0.17).toInt().coerceAtLeast(6)
        branchDefs.forEachIndexed { bi, b ->
            val ex = dynEgClamp(cx + (lean * b[3]).toInt() + (b[0] * spread).toInt(), x + 9, right - 9)
            val ey = dynEgClamp(baseY - (height * b[3]).toInt() - (height * 0.06).toInt(), y + 9, baseY - 4)
            val baseDeg = when {
                b[0] < 0.0 -> 208.0
                b[0] > 0.0 -> -30.0
                else -> 250.0
            }
            repeat(3) { li ->
                val deg = baseDeg + li * 29.0 + ((treeSeed + bi * 7 + li * 5) % 9 - 4) * 2.0
                val rad = Math.toRadians(deg)
                val cosA = Math.cos(rad)
                val sinA = Math.sin(rad)
                val len = rBase * (1.85 + 0.16 * (li % 2))
                val wid = rBase * 0.48
                val off = rBase * (1.02 + 0.06 * li)
                val midX = ex + cosA * off
                val midY = ey + sinA * off
                val bx = midX - cosA * len / 2
                val by = midY - sinA * len / 2
                val tx = midX + cosA * len / 2
                val ty = midY + sinA * len / 2
                val c1x = midX - sinA * wid
                val c1y = midY + cosA * wid
                val c2x = midX + sinA * wid
                val c2y = midY - cosA * wid
                fun rx(v: Double): Int = dynEgClamp(Math.round(v).toInt(), x + 2, right - 2)
                fun ry(v: Double): Int = dynEgClamp(Math.round(v).toInt(), y + 2, bottom - 2)
                val color = leafColors[Math.floorMod(treeSeed + bi * 3 + li * 2 + 1, leafColors.size)]
                canvas.path(
                    "M ${rx(bx)} ${ry(by)} Q ${rx(c1x)} ${ry(c1y)} ${rx(tx)} ${ry(ty)} Q ${rx(c2x)} ${ry(c2y)} ${rx(bx)} ${ry(by)} Z",
                    fill = color,
                    fillOpacity = 0.93 * op,
                )
            }
        }
    }
    val fgLeftCx = x + (w * 0.14).toInt()
    val fgLeftBase = bottom - (h * 0.03).toInt()
    val fgLeftH = (h * 0.60).toInt()
    val fgLeftLean = (w * 0.035).toInt()
    val fgLeftSpread = (w * 0.15).toInt()
    woodCollar(fgLeftCx, fgLeftBase, fgLeftH, fgLeftLean, trunk, 1.0)
    dynEgWoodTree(canvas, fgLeftCx, fgLeftBase, fgLeftH, fgLeftLean, fgLeftSpread, leafColors, trunk, ink, x + 3, right - 3, y + 3, seed + 3)
    leafSpray(fgLeftCx, fgLeftBase, fgLeftH, fgLeftLean, fgLeftSpread, seed + 3, 1.0)
    woodCollar(x + (w * 0.27).toInt(), horizon + (h * 0.20).toInt(), (h * 0.33).toInt(), (w * 0.02).toInt(), trunk, 0.94)
    dynEgWoodTree(canvas, x + (w * 0.27).toInt(), horizon + (h * 0.20).toInt(), (h * 0.33).toInt(), (w * 0.02).toInt(), (w * 0.085).toInt(), leafColors, trunk, ink, x + 3, right - 3, y + 3, seed + 7, 0.94)
    woodCollar(x + (w * 0.69).toInt(), horizon + (h * 0.14).toInt(), (h * 0.29).toInt(), (w * 0.015).toInt(), trunk, 0.94)
    dynEgWoodTree(canvas, x + (w * 0.69).toInt(), horizon + (h * 0.14).toInt(), (h * 0.29).toInt(), (w * 0.015).toInt(), (w * 0.075).toInt(), leafColors, trunk, ink, x + 3, right - 3, y + 3, seed + 11, 0.94)
    val fgRightCx = x + (w * 0.87).toInt()
    val fgRightBase = bottom - (h * 0.08).toInt()
    val fgRightH = (h * 0.50).toInt()
    val fgRightLean = -(w * 0.03).toInt()
    val fgRightSpread = (w * 0.125).toInt()
    woodCollar(fgRightCx, fgRightBase, fgRightH, fgRightLean, trunk, 1.0)
    dynEgWoodTree(canvas, fgRightCx, fgRightBase, fgRightH, fgRightLean, fgRightSpread, leafColors, trunk, ink, x + 3, right - 3, y + 3, seed + 5)
    leafSpray(fgRightCx, fgRightBase, fgRightH, fgRightLean, fgRightSpread, seed + 5, 1.0)

    // Grass tufts, fallen leaves and birds.
    val grass = dynMixHex(celadon, ink, 0.55)
    repeat(14) { i ->
        val gx = x + (w * (0.04 + i * 0.068)).toInt() + ((seed + i * 13) % 9) - 4
        val gy = bottom - 2 - (i % 3) * (h / 70)
        val roadFrac = ((bottom - gy).toDouble() / (bottom - vy).coerceAtLeast(1)).coerceIn(0.0, 1.0)
        val roadL = bxL + (vx - bxL) * roadFrac - w * 0.025
        val roadR = bxR + (vx2 - bxR) * roadFrac + w * 0.025
        val onPath = gx > roadL && gx < roadR
        if (!onPath && gx > x + 8 && gx < right - 9 && gy > horizon + 8) {
            val gh = (h * (0.030 + (i % 3) * 0.012)).toInt().coerceAtLeast(5)
            canvas.path("M $gx $gy Q ${gx - 3} ${gy - gh / 2} ${gx - 5} ${gy - gh} M $gx $gy Q ${gx + 1} ${gy - gh / 2} ${gx + 4} ${gy - gh + 2}", fill = "none", stroke = grass, strokeWidth = 1.1, strokeOpacity = 0.5, lineCap = "round")
        }
    }
    repeat(10) { i ->
        val lx = x + (w * (0.10 + ((seed + i * 47) % 700) / 1000.0 * 0.80)).toInt()
        val ly = y + (h * (0.26 + ((seed + i * 29) % 560) / 1000.0 * 0.60)).toInt()
        val s = 3 + (i % 3)
        val lc = when (i % 3) { 0 -> leafBright; 1 -> leafRusset; else -> leafAmber }
        if (lx > x + s + 2 && lx < right - s - 2 && ly > y + s + 2 && ly < bottom - s - 2) {
            canvas.path("M $lx ${ly - s} Q ${lx + s} $ly $lx ${ly + s} Q ${lx - s} $ly $lx ${ly - s} Z", fill = lc, fillOpacity = 0.85)
        }
    }
    val birdColor = dynMixHex(ink, celadon, 0.2)
    dynEgBird(canvas, x + (w * 0.56).toInt(), y + (h * 0.17).toInt(), (w * 0.016).toInt().coerceAtLeast(2), birdColor, 0.5, 1.15)
    dynEgBird(canvas, x + (w * 0.63).toInt(), y + (h * 0.21).toInt(), (w * 0.013).toInt().coerceAtLeast(2), birdColor, 0.42, 1.05)
    dynEgBird(canvas, x + (w * 0.49).toInt(), y + (h * 0.235).toInt(), (w * 0.011).toInt().coerceAtLeast(2), birdColor, 0.36, 1.0)
}

private fun dynEgWoodTree(
    canvas: DynSvgCanvas,
    cx: Int,
    baseY: Int,
    height: Int,
    lean: Int,
    spread: Int,
    leafColors: List<String>,
    trunk: String,
    ink: String,
    minX: Int,
    maxX: Int,
    minY: Int,
    seed: Int,
    opacity: Double = 1.0,
) {
    val tw = (height * 0.075).toInt().coerceAtLeast(3)
    val forkY = baseY - (height * 0.46).toInt()
    val forkX = cx + (lean * 0.42).toInt()
    val half = tw / 2
    canvas.path(
        "M ${cx - half - tw / 2} $baseY Q ${cx - half / 2} $forkY ${forkX - half} $forkY " +
            "L ${forkX + half} $forkY Q ${cx + half} $forkY ${cx + half + tw / 2} $baseY Z",
        fill = trunk,
        fillOpacity = opacity,
    )
    repeat(3) { i ->
        val hx = cx + (lean * (i + 1) / 10)
        val hy = baseY - (height * (0.09 + i * 0.11)).toInt()
        canvas.line(hx - tw / 3, hy, hx + tw / 3, hy - (height * 0.05).toInt().coerceAtLeast(2), ink, 1.0, 0.24 * opacity, lineCap = "round")
    }
    val tipX = dynEgClamp(cx + lean, minX + spread / 3, maxX - spread / 3)
    val tipY = (baseY - height).coerceAtLeast(minY + 4)
    val branchDefs = listOf(
        doubleArrayOf(-1.0, 0.55, 0.92, 0.68),
        doubleArrayOf(1.0, 0.50, 0.88, 0.62),
        doubleArrayOf(-1.0, 0.74, 0.72, 0.90),
        doubleArrayOf(1.0, 0.72, 0.78, 0.88),
        doubleArrayOf(0.0, 1.0, 1.0, 1.0),
    )
    branchDefs.forEachIndexed { bi, b ->
        val sx = forkX + (b[0] * half * 0.5).toInt()
        val sy = forkY - (height * 0.10 * b[1]).toInt()
        val ex = dynEgClamp(cx + (lean * b[3]).toInt() + (b[0] * spread).toInt(), minX + 6, maxX - 6)
        val ey = dynEgClamp(baseY - (height * b[3]).toInt() - (height * 0.06).toInt(), minY + 6, baseY - 4)
        val cxq = (sx + ex) / 2
        val cyq = (minOf(sy, ey) - (height * 0.06).toInt()).coerceAtLeast(minY + 2)
        canvas.path(
            "M $sx $sy Q $cxq $cyq $ex $ey",
            fill = "none",
            stroke = trunk,
            strokeWidth = (tw * 0.42).coerceAtLeast(1.4),
            strokeOpacity = opacity,
            lineCap = "round",
        )
        val rBase = (height * 0.17).toInt().coerceAtLeast(6)
        val dabs = listOf(
            Triple(0, 0, 1.0),
            Triple(-rBase, rBase / 3, 0.80),
            Triple(rBase, rBase / 4, 0.85),
            Triple(rBase / 4, -rBase * 3 / 4, 0.76),
        )
        dabs.forEachIndexed { di, d ->
            val r = (rBase * d.third).toInt().coerceAtLeast(3)
            val dx = dynEgClamp(ex + d.first, minX + r, maxX - r)
            val dy = dynEgClamp(ey + d.second, minY + r, baseY - r)
            val color = leafColors[Math.floorMod(seed + bi * 3 + di, leafColors.size)]
            canvas.circle(dx, dy, r, fill = color, fillOpacity = (0.94 - di * 0.03) * opacity)
        }
        if (spread > height / 3) {
            repeat(2) { hi ->
                val hx = dynEgClamp(ex - rBase / 2 + hi * rBase, minX + 4, (maxX - 6 - rBase / 2).coerceAtLeast(minX + 4))
                val hy = dynEgClamp(ey + rBase / 3 + hi * (rBase / 3), minY + 4, baseY - 4)
                canvas.line(hx, hy, hx + rBase / 2, hy - rBase / 3, ink, 1.0, 0.22 * opacity, lineCap = "round")
            }
        }
    }
    canvas.path(
        "M $forkX ${forkY - (height * 0.06).toInt()} Q ${(forkX + tipX) / 2} ${(forkY + tipY) / 2} $tipX $tipY",
        fill = "none",
        stroke = trunk,
        strokeWidth = (tw * 0.34).coerceAtLeast(1.3),
        strokeOpacity = opacity,
        lineCap = "round",
    )
}

private fun dynEgRipples(canvas: DynSvgCanvas, x0: Int, x1: Int, yBase: Int, rows: Int, color: String, opacity: Double, seed: Int) {
    val span = x1 - x0
    if (span < 18) return
    repeat(rows) { i ->
        val ry = yBase + i * 7
        val start = x0 + Math.floorMod(seed + i * 17, span / 2)
        val len = (span * (0.22 + (i % 3) * 0.08)).toInt().coerceAtLeast(10)
        val ex = (start + len).coerceAtMost(x1)
        if (ex - start > 8) {
            canvas.path("M $start $ry Q ${(start + ex) / 2} ${ry - 3} $ex ${ry + 1}", fill = "none", stroke = color, strokeWidth = 1.0, strokeOpacity = opacity, lineCap = "round")
        }
    }
}

private fun dynEgDrawDesert(canvas: DynSvgCanvas, theme: DynTheme, rect: DynSvgRect, radius: Int, seed: Int) {
    val x = rect.x
    val y = rect.y
    val w = rect.w
    val h = rect.h
    val right = rect.right
    val bottom = rect.bottom
    val celadon = theme.extra(0)
    val ink = theme.ink
    val gold = theme.accent
    val paper = theme.background

    // Dusk sky: cool celadon wash up top, warm ochre near the setting sun.
    val sky = canvas.gradient(
        "egDesertSky",
        listOf(
            0.0 to dynMixHex(paper, celadon, 0.36),
            0.42 to dynMixHex(paper, gold, 0.20),
            0.68 to dynMixHex(gold, paper, 0.38),
            1.0 to dynMixHex(gold, paper, 0.22),
        ),
    )
    canvas.rect(x, y, w, h, rx = radius, fill = sky)
    val sunCx = x + (w * 0.72).toInt()
    val sunCy = y + (h * 0.40).toInt()
    val sunR = (min(w, h) * 0.095).toInt().coerceAtLeast(6)
    dynEgSunDisc(canvas, sunCx, sunCy, sunR, dynMixHex(gold, ink, 0.14), 0.20)
    val cloud = dynMixHex(gold, paper, 0.30)
    canvas.rect(x + (w * 0.44).toInt(), sunCy - (h * 0.015).toInt(), (w * 0.36).toInt(), (h * 0.012).toInt().coerceAtLeast(2), rx = 3, fill = cloud, fillOpacity = 0.34)
    canvas.rect(x + (w * 0.52).toInt(), sunCy + (h * 0.045).toInt(), (w * 0.30).toInt(), (h * 0.010).toInt().coerceAtLeast(2), rx = 3, fill = cloud, fillOpacity = 0.26)

    val shade = dynMixHex(gold, ink, 0.52)
    val shadeCool = dynMixHex(ink, celadon, 0.30)
    val rim = dynMixHex(gold, paper, 0.08)
    val goldMid = dynMixHex(gold, paper, 0.22)
    val goldDeep = dynMixHex(gold, ink, 0.30)
    val goldLit = dynMixHex(gold, paper, 0.42)

    // Far dune arc, pale with a shaded lee slope and lit crest.
    canvas.path(
        "M $x ${y + (h * 0.60).toInt()} Q ${x + (w * 0.24).toInt()} ${y + (h * 0.505).toInt()} ${x + (w * 0.50).toInt()} ${y + (h * 0.575).toInt()} " +
            "Q ${x + (w * 0.76).toInt()} ${y + (h * 0.635).toInt()} $right ${y + (h * 0.555).toInt()} L $right $bottom L $x $bottom Z",
        fill = canvas.verticalGradient("egDesertFar", dynMixHex(gold, paper, 0.46), dynMixHex(gold, paper, 0.30)),
    )
    canvas.path(
        "M $x ${y + (h * 0.60).toInt()} Q ${x + (w * 0.24).toInt()} ${y + (h * 0.505).toInt()} ${x + (w * 0.50).toInt()} ${y + (h * 0.575).toInt()} " +
            "Q ${x + (w * 0.28).toInt()} ${y + (h * 0.615).toInt()} $x ${y + (h * 0.665).toInt()} Z",
        fill = dynMixHex(gold, ink, 0.26),
        fillOpacity = 0.45,
    )
    canvas.path("M $x ${y + (h * 0.60).toInt()} Q ${x + (w * 0.24).toInt()} ${y + (h * 0.505).toInt()} ${x + (w * 0.50).toInt()} ${y + (h * 0.575).toInt()}", fill = "none", stroke = rim, strokeWidth = 1.2, strokeOpacity = 0.5)

    // Mid dune arc with layered light, shadow and wind ripples.
    canvas.path(
        "M $x ${y + (h * 0.72).toInt()} Q ${x + (w * 0.20).toInt()} ${y + (h * 0.635).toInt()} ${x + (w * 0.46).toInt()} ${y + (h * 0.705).toInt()} " +
            "Q ${x + (w * 0.72).toInt()} ${y + (h * 0.77).toInt()} $right ${y + (h * 0.67).toInt()} L $right $bottom L $x $bottom Z",
        fill = canvas.verticalGradient("egDesertMid", goldMid, goldDeep),
    )
    canvas.path(
        "M $x ${y + (h * 0.72).toInt()} Q ${x + (w * 0.20).toInt()} ${y + (h * 0.635).toInt()} ${x + (w * 0.46).toInt()} ${y + (h * 0.705).toInt()} " +
            "Q ${x + (w * 0.24).toInt()} ${y + (h * 0.74).toInt()} $x ${y + (h * 0.785).toInt()} Z",
        fill = shade,
        fillOpacity = 0.50,
    )
    canvas.path("M $x ${y + (h * 0.72).toInt()} Q ${x + (w * 0.20).toInt()} ${y + (h * 0.635).toInt()} ${x + (w * 0.46).toInt()} ${y + (h * 0.705).toInt()}", fill = "none", stroke = rim, strokeWidth = 1.2, strokeOpacity = 0.46)
    canvas.path("M ${x + (w * 0.46).toInt()} ${y + (h * 0.705).toInt()} Q ${x + (w * 0.72).toInt()} ${y + (h * 0.77).toInt()} $right ${y + (h * 0.67).toInt()}", fill = "none", stroke = rim, strokeWidth = 1.4, strokeOpacity = 0.62)
    dynEgRipples(canvas, x + (w * 0.52).toInt(), right - 12, y + (h * 0.735).toInt(), 3, shade, 0.30, seed)
    dynEgRipples(canvas, x + (w * 0.08).toInt(), x + (w * 0.40).toInt(), y + (h * 0.63).toInt(), 2, rim, 0.28, seed + 5)

    // Near dune arc in deep ochre with a cool celadon shadow.
    val nearTop = dynMixHex(gold, ink, 0.42)
    val nearBase = dynMixHex(ink, celadon, 0.32)
    canvas.path(
        "M $x ${y + (h * 0.86).toInt()} Q ${x + (w * 0.26).toInt()} ${y + (h * 0.765).toInt()} ${x + (w * 0.56).toInt()} ${y + (h * 0.845).toInt()} " +
            "Q ${x + (w * 0.80).toInt()} ${y + (h * 0.905).toInt()} $right ${y + (h * 0.815).toInt()} L $right $bottom L $x $bottom Z",
        fill = canvas.verticalGradient("egDesertNear", nearTop, nearBase),
    )
    canvas.path(
        "M $x ${y + (h * 0.86).toInt()} Q ${x + (w * 0.26).toInt()} ${y + (h * 0.765).toInt()} ${x + (w * 0.56).toInt()} ${y + (h * 0.845).toInt()} " +
            "Q ${x + (w * 0.30).toInt()} ${y + (h * 0.90).toInt()} $x ${y + (h * 0.94).toInt()} Z",
        fill = shadeCool,
        fillOpacity = 0.42,
    )
    canvas.path("M $x ${y + (h * 0.86).toInt()} Q ${x + (w * 0.26).toInt()} ${y + (h * 0.765).toInt()} ${x + (w * 0.56).toInt()} ${y + (h * 0.845).toInt()}", fill = "none", stroke = rim, strokeWidth = 1.4, strokeOpacity = 0.55)
    canvas.path("M ${x + (w * 0.56).toInt()} ${y + (h * 0.845).toInt()} Q ${x + (w * 0.80).toInt()} ${y + (h * 0.905).toInt()} $right ${y + (h * 0.815).toInt()}", fill = "none", stroke = goldLit, strokeWidth = 1.3, strokeOpacity = 0.55)
    dynEgRipples(canvas, x + (w * 0.60).toInt(), right - 10, y + (h * 0.878).toInt(), 2, nearBase, 0.26, seed + 9)

    // Lone tree on the mid dune: twisted trunk, forked branches, canopy and long shadow.
    val treeX = x + (w * 0.30).toInt()
    val treeBaseY = y + (h * 0.695).toInt()
    val treeLeaves = listOf(
        dynMixHex(gold, ink, 0.34),
        dynMixHex(gold, celadon, 0.46),
        dynMixHex(celadon, ink, 0.44),
        dynMixHex(ink, gold, 0.18),
    )
    val treeTrunk = dynMixHex(ink, gold, 0.16)
    val desertTreeH = (h * 0.285).toInt()
    val desertTreeLean = (w * 0.022).toInt()
    val desertTw = (desertTreeH * 0.075).toInt().coerceAtLeast(3)
    val desertForkY = treeBaseY - (desertTreeH * 0.46).toInt()
    val desertForkX = treeX + (desertTreeLean * 0.42).toInt()
    val desertHalf = desertTw / 2
    val desertShoulderY = desertForkY - (desertTreeH * 0.065).toInt()
    val desertTopY = desertForkY - (desertTreeH * 0.125).toInt()
    canvas.path(
        "M ${desertForkX - desertHalf} ${desertForkY + 1} L ${desertForkX - desertHalf} $desertShoulderY Q ${desertForkX - desertHalf} $desertTopY $desertForkX $desertTopY " +
            "Q ${desertForkX + desertHalf} $desertTopY ${desertForkX + desertHalf} $desertShoulderY L ${desertForkX + desertHalf} ${desertForkY + 1} Z",
        fill = treeTrunk,
    )
    canvas.path(
        "M ${treeX - 3} $treeBaseY L ${treeX + 9} ${treeBaseY + 2} L ${x + (w * 0.10).toInt()} ${y + (h * 0.755).toInt()} L ${x + (w * 0.045).toInt()} ${y + (h * 0.735).toInt()} Z",
        fill = shadeCool,
        fillOpacity = 0.46,
    )
    dynEgWoodTree(canvas, treeX, treeBaseY, desertTreeH, desertTreeLean, (w * 0.115).toInt(), treeLeaves, treeTrunk, ink, x + 3, right - 3, y + 3, seed + 4)

    // Foreground stones and dry scrub.
    repeat(3) { i ->
        val rx0 = x + (w * (0.07 + i * 0.06)).toInt()
        val ry0 = y + (h * (0.925 + (i % 2) * 0.025)).toInt()
        if (ry0 < bottom - 3 && rx0 + 20 < right - 4) {
            canvas.path("M $rx0 $ry0 L ${rx0 + 9} ${ry0 - 4} L ${rx0 + 20} $ry0 Z", fill = nearBase, fillOpacity = 0.6)
        }
    }
    val birdColor = dynMixHex(ink, celadon, 0.22)
    dynEgBird(canvas, x + (w * 0.50).toInt(), y + (h * 0.22).toInt(), (w * 0.015).toInt().coerceAtLeast(2), birdColor, 0.5, 1.15)
    dynEgBird(canvas, x + (w * 0.57).toInt(), y + (h * 0.265).toInt(), (w * 0.012).toInt().coerceAtLeast(2), birdColor, 0.4, 1.0)
}

private fun dynEgDrawCity(canvas: DynSvgCanvas, theme: DynTheme, rect: DynSvgRect, radius: Int, seed: Int) {
    val x = rect.x
    val y = rect.y
    val w = rect.w
    val h = rect.h
    val right = rect.right
    val bottom = rect.bottom
    val celadon = theme.extra(0)
    val ink = theme.ink
    val gold = theme.accent
    val paper = theme.background
    val waterY = y + (h * 0.79).toInt()

    // Blue-hour sky: deep ink-celadon overhead, a thin amber afterglow above the river.
    val sky = canvas.gradient(
        "egCitySky",
        listOf(
            0.0 to dynMixHex(ink, celadon, 0.26),
            0.34 to dynMixHex(celadon, ink, 0.52),
            0.60 to dynMixHex(celadon, ink, 0.30),
            0.76 to dynMixHex(gold, celadon, 0.34),
            0.84 to dynMixHex(gold, paper, 0.30),
            1.0 to dynMixHex(gold, paper, 0.30),
        ),
    )
    canvas.rect(x, y, w, h, rx = radius, fill = sky)
    val moonCx = x + (w * 0.50).toInt()
    val moonCy = y + (h * 0.165).toInt()
    val moonR = (min(w, h) * 0.036).toInt().coerceAtLeast(4)
    val moon = dynMixHex(paper, celadon, 0.22)
    canvas.circle(moonCx, moonCy, moonR * 3, fill = moon, fillOpacity = 0.08)
    canvas.circle(moonCx, moonCy, moonR * 2, fill = moon, fillOpacity = 0.12)
    canvas.circle(moonCx, moonCy, moonR, fill = moon, fillOpacity = 0.92)
    val wisp = dynMixHex(celadon, paper, 0.28)
    canvas.path("M ${x + (w * 0.08).toInt()} ${y + (h * 0.29).toInt()} Q ${x + (w * 0.24).toInt()} ${y + (h * 0.265).toInt()} ${x + (w * 0.42).toInt()} ${y + (h * 0.29).toInt()}", fill = "none", stroke = wisp, strokeWidth = 2.0, strokeOpacity = 0.18, lineCap = "round")
    canvas.path("M ${x + (w * 0.58).toInt()} ${y + (h * 0.38).toInt()} Q ${x + (w * 0.72).toInt()} ${y + (h * 0.355).toInt()} ${x + (w * 0.88).toInt()} ${y + (h * 0.385).toInt()}", fill = "none", stroke = wisp, strokeWidth = 2.0, strokeOpacity = 0.14, lineCap = "round")

    // Far skyline: stepped silhouettes dissolved into the haze.
    val farFill = dynMixHex(celadon, ink, 0.38)
    val sb = StringBuilder("M $x $waterY ")
    val steps = 16
    for (i in 0 until steps) {
        val bx = x + (w * i / steps)
        val bw = w / steps + 1
        val topF = 0.60 - ((i * 5 + seed) % 9) * 0.014
        val ty = y + (h * topF).toInt()
        sb.append("L $bx $ty L ${bx + bw} $ty ")
    }
    sb.append("L $right $waterY Z")
    canvas.path(sb.toString(), fill = farFill, fillOpacity = 0.45)
    canvas.rect(x + (w * 0.31).toInt(), y + (h * 0.44).toInt(), 5, (h * 0.16).toInt(), fill = farFill, fillOpacity = 0.5)
    canvas.line(x + (w * 0.31).toInt() + 2, y + (h * 0.44).toInt(), x + (w * 0.31).toInt() + 2, y + (h * 0.405).toInt(), farFill, 1.0, 0.5)
    repeat(14) { i ->
        val fx = x + (w * (0.04 + i * 0.068)).toInt()
        val fy = y + (h * (0.52 + ((i * 7 + seed) % 10) * 0.011)).toInt()
        if (fx > x + 4 && fx < right - 4 && fy < waterY - 4) {
            canvas.rect(fx, fy, 2, 2, fill = dynMixHex(gold, paper, 0.3), fillOpacity = 0.34)
        }
    }

    // Mid skyline: varied roofs, spires and setbacks.
    val midFill = dynMixHex(celadon, ink, 0.58)
    val midFillDeep = dynMixHex(ink, celadon, 0.22)
    val warmLight = dynMixHex(gold, paper, 0.22)
    val softLight = dynMixHex(paper, celadon, 0.30)
    val midSpecs = listOf(
        Triple(0.03, 0.075, 0.215),
        Triple(0.10, 0.055, 0.275),
        Triple(0.16, 0.082, 0.175),
        Triple(0.25, 0.060, 0.315),
        Triple(0.32, 0.048, 0.235),
        Triple(0.38, 0.070, 0.285),
        Triple(0.47, 0.052, 0.200),
        Triple(0.53, 0.064, 0.265),
        Triple(0.61, 0.075, 0.190),
        Triple(0.69, 0.050, 0.300),
        Triple(0.75, 0.080, 0.210),
        Triple(0.84, 0.060, 0.260),
        Triple(0.91, 0.075, 0.185),
    )
    midSpecs.forEachIndexed { i, spec ->
        val bx = x + (w * spec.first).toInt()
        val bw = (w * spec.second).toInt().coerceAtLeast(6)
        val bh = (h * spec.third).toInt().coerceAtLeast(12)
        val topY = waterY - bh
        val roof = Math.floorMod(seed + i * 3, 5)
        val fill = if (i % 3 == 0) midFillDeep else midFill
        when (roof) {
            0 -> canvas.path("M $bx $waterY L $bx $topY L ${bx + bw / 2} ${topY - (bh * 0.16).toInt()} L ${bx + bw} $topY L ${bx + bw} $waterY Z", fill = fill, fillOpacity = 0.95)
            1 -> {
                canvas.rect(bx, topY, bw, bh, fill = fill, fillOpacity = 0.95)
                canvas.rect(bx + bw / 4, topY - (bh * 0.10).toInt().coerceAtLeast(3), (bw / 2).coerceAtLeast(2), (bh * 0.10).toInt().coerceAtLeast(3), fill = fill, fillOpacity = 0.95)
            }
            2 -> {
                canvas.rect(bx, topY, bw, bh, fill = fill, fillOpacity = 0.95)
                canvas.path("M $bx $topY Q ${bx + bw / 2} ${topY - (bh * 0.22).toInt()} ${bx + bw} $topY Z", fill = fill, fillOpacity = 0.95)
            }
            3 -> canvas.path("M $bx $waterY L $bx $topY L ${bx + bw} ${topY + (bh * 0.10).toInt()} L ${bx + bw} $waterY Z", fill = fill, fillOpacity = 0.95)
            else -> {
                canvas.rect(bx + bw / 6, topY + (bh * 0.05).toInt(), (bw * 2 / 3).coerceAtLeast(2), (bh - (bh * 0.05).toInt()).coerceAtLeast(2), fill = fill, fillOpacity = 0.95)
                canvas.rect(bx + bw / 3, topY, (bw / 3).coerceAtLeast(2), (bh * 0.08).toInt().coerceAtLeast(3), fill = fill, fillOpacity = 0.95)
            }
        }
    }
    midSpecs.forEachIndexed { i, spec ->
        val bx = x + (w * spec.first).toInt()
        val bw = (w * spec.second).toInt().coerceAtLeast(6)
        val bh = (h * spec.third).toInt().coerceAtLeast(12)
        val topY = waterY - bh
        val cols = (bw / 7).coerceIn(1, 3)
        val rows = (bh / 12).coerceIn(1, 4)
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                if (Math.floorMod(seed + i * 11 + r * 5 + c * 3, 3) != 0) continue
                val lx = bx + 3 + c * ((bw - 5).coerceAtLeast(1) / cols)
                val ly = topY + 6 + r * ((bh - 8).coerceAtLeast(1) / rows)
                if (lx + 2 < bx + bw && ly + 3 < waterY - 2) {
                    canvas.rect(lx, ly, 2, 3, fill = if ((i + r + c) % 4 == 0) softLight else warmLight, fillOpacity = 0.78)
                }
            }
        }
    }

    // Near waterfront: crisp silhouettes with capped corners, antennae and lit lamps.
    val nearDark = dynMixHex(ink, celadon, 0.12)
    val nearLift = dynMixHex(ink, celadon, 0.30)
    fun nearLights(bx: Int, bw: Int, top: Int, bh: Int, tag: Int, cols: Int, rows: Int) {
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                val hsh = Math.floorMod(seed + tag * 17 + r * 7 + c * 5, 9)
                if (hsh < 4) continue
                val stepXw = ((bw - 6).coerceAtLeast(cols)) / cols
                val stepYh = ((bh - 10).coerceAtLeast(rows)) / rows
                val wx = bx + 3 + c * stepXw
                val wy = top + 6 + r * stepYh
                if (wx + 3 < bx + bw - 1 && wy + 4 < waterY - 2) {
                    when (hsh) {
                        7 -> if (c + 1 < cols) {
                            canvas.rect(wx, wy, (stepXw - 1).coerceAtLeast(2), 2, fill = warmLight, fillOpacity = 0.68)
                        } else {
                            canvas.rect(wx, wy, 2, 3, fill = warmLight, fillOpacity = 0.86)
                        }
                        6 -> canvas.rect(wx, wy, 2, 3, fill = softLight, fillOpacity = 0.82)
                        4, 5 -> canvas.rect(wx, wy, 2, 3, fill = warmLight, fillOpacity = 0.86)
                        else -> canvas.rect(wx, wy, 2, 3, fill = dynMixHex(gold, ink, 0.18), fillOpacity = 0.8)
                    }
                }
            }
        }
    }

    val lx = x + (w * 0.025).toInt()
    val lw = (w * 0.105).toInt()
    val lh = (h * 0.445).toInt()
    val ltop = waterY - lh
    canvas.rect(lx, ltop, lw, lh, fill = nearDark)
    canvas.rect(lx + lw / 6, ltop - (h * 0.030).toInt(), (lw * 2 / 3).coerceAtLeast(4), (h * 0.032).toInt().coerceAtLeast(3), fill = nearDark)
    canvas.rect(lx + lw * 3 / 8, ltop - (h * 0.055).toInt(), (lw / 4).coerceAtLeast(3), (h * 0.027).toInt().coerceAtLeast(3), fill = nearDark)
    canvas.line(lx + lw / 2, ltop - (h * 0.055).toInt(), lx + lw / 2, ltop - (h * 0.100).toInt(), nearDark, 1.4, lineCap = "round")
    canvas.circle(lx + lw / 2, ltop - (h * 0.102).toInt(), 1, fill = warmLight)
    nearLights(lx, lw, ltop, lh, 1, 4, 7)

    val bx2 = x + (w * 0.145).toInt()
    val bw2 = (w * 0.072).toInt()
    val bh2 = (h * 0.325).toInt()
    val top2 = waterY - bh2
    canvas.path("M $bx2 $waterY L $bx2 ${top2 + (h * 0.035).toInt()} L ${bx2 + bw2} $top2 L ${bx2 + bw2} $waterY Z", fill = nearLift)
    repeat(3) { i ->
        val sx = bx2 + 4 + i * ((bw2 - 8).coerceAtLeast(3) / 3)
        val sy = top2 + (h * 0.045).toInt() + i * (h * 0.02).toInt()
        val sl = (h * (0.10 + i * 0.025)).toInt()
        if (sx + 2 < bx2 + bw2 - 2 && sy + sl < waterY - 3) {
            canvas.rect(sx, sy, 2, sl, fill = dynMixHex(gold, paper, 0.25), fillOpacity = 0.52)
        }
    }

    val clockX = x + (w * 0.238).toInt()
    val clockW = (w * 0.078).toInt()
    val clockH = (h * 0.470).toInt()
    val clockTop = waterY - clockH
    canvas.rect(clockX, clockTop, clockW, clockH, fill = nearDark)
    canvas.path("M $clockX $clockTop L ${clockX + clockW / 2} ${clockTop - (h * 0.075).toInt()} L ${clockX + clockW} $clockTop Z", fill = nearDark)
    canvas.line(clockX + clockW / 2, clockTop - (h * 0.075).toInt(), clockX + clockW / 2, clockTop - (h * 0.105).toInt(), nearDark, 1.2, lineCap = "round")
    val dcx = clockX + clockW / 2
    val dcy = clockTop + (h * 0.055).toInt()
    val dialR = (clockW * 0.26).toInt().coerceAtLeast(4)
    canvas.circle(dcx, dcy, dialR, fill = dynMixHex(gold, paper, 0.26), fillOpacity = 0.92)
    canvas.line(dcx, dcy, dcx, dcy - (dialR * 3 / 5).coerceAtLeast(2), nearDark, 1.2, 0.9)
    canvas.line(dcx, dcy, dcx + (dialR / 2).coerceAtLeast(1), dcy + (dialR / 5), nearDark, 1.2, 0.9)
    nearLights(clockX, clockW, dcy + dialR + 4, clockH - (h * 0.10).toInt(), 3, 3, 4)

    val dX = x + (w * 0.335).toInt()
    val dW = (w * 0.070).toInt()
    val dH = (h * 0.235).toInt()
    canvas.rect(dX, waterY - dH, dW, dH, fill = nearDark)
    canvas.rect(dX + dW / 4, waterY - dH - (h * 0.018).toInt(), (dW / 2).coerceAtLeast(3), (h * 0.02).toInt().coerceAtLeast(2), fill = nearDark)
    nearLights(dX, dW, waterY - dH, dH, 4, 3, 4)

    val eX = x + (w * 0.688).toInt()
    val eW = (w * 0.088).toInt()
    val eH = (h * 0.410).toInt()
    val eTop = waterY - eH
    canvas.rect(eX, eTop, eW, eH, fill = nearDark)
    canvas.path("M $eX $eTop Q ${eX + eW / 2} ${eTop - (h * 0.085).toInt()} ${eX + eW} $eTop Z", fill = nearDark)
    canvas.line(eX + eW / 2, eTop - (h * 0.040).toInt(), eX + eW / 2, eTop - (h * 0.085).toInt(), nearDark, 1.4, lineCap = "round")
    canvas.rect(eX + 2, eTop + 4, (eW - 4).coerceAtLeast(3), 2, fill = warmLight, fillOpacity = 0.55)
    nearLights(eX, eW, eTop, eH, 5, 3, 6)

    val fX = x + (w * 0.825).toInt()
    val fW = (w * 0.145).toInt()
    val fH = (h * 0.355).toInt()
    val fTop = waterY - fH
    canvas.rect(fX, fTop, fW, fH, fill = nearDark)
    canvas.rect(fX + fW / 5, fTop - (h * 0.028).toInt(), (fW * 3 / 5).coerceAtLeast(4), (h * 0.030).toInt().coerceAtLeast(3), fill = nearDark)
    canvas.rect(fX + fW * 2 / 5, fTop - (h * 0.050).toInt(), (fW / 4).coerceAtLeast(3), (h * 0.024).toInt().coerceAtLeast(3), fill = nearDark)
    nearLights(fX, fW, fTop, fH, 6, 4, 5)

    // Low arch bridge tying the river gap together.
    val bkY = waterY - (h * 0.032).toInt()
    val bkL = x + (w * 0.402).toInt()
    val bkR = x + (w * 0.694).toInt()
    val bkM = x + (w * 0.548).toInt()
    val bkArch = (h * 0.060).toInt()
    canvas.path("M $bkL $bkY Q $bkM ${bkY - bkArch} $bkR $bkY", fill = "none", stroke = nearDark, strokeWidth = 1.8, strokeOpacity = 0.95)
    canvas.line(bkL, bkY, bkR, bkY, nearDark, 2.4, 0.98)
    repeat(4) { i ->
        val t = (i + 1) / 5.0
        val hx = bkL + ((bkR - bkL) * (i + 1) / 5)
        val hy = bkY - (bkArch * 4 * t * (1 - t)).toInt()
        canvas.line(hx, hy, hx, bkY, nearDark, 1.0, 0.8)
    }
    canvas.rect(bkL + (w * 0.05).toInt(), bkY, 3, (h * 0.034).toInt(), fill = nearDark)
    canvas.rect(bkR - (w * 0.05).toInt(), bkY, 3, (h * 0.034).toInt(), fill = nearDark)
    repeat(3) { i ->
        val lx2 = bkL + (bkR - bkL) * (i * 2 + 1) / 6
        canvas.circle(lx2, bkY - 3, 1, fill = warmLight, fillOpacity = 0.9)
    }

    // River: cold celadon depth with broken reflections of moon, sky and windows.
    val water = canvas.gradient(
        "egCityWater",
        listOf(
            0.0 to dynMixHex(celadon, ink, 0.30),
            0.45 to dynMixHex(celadon, ink, 0.62),
            1.0 to dynMixHex(ink, celadon, 0.24),
        ),
    )
    canvas.rect(x, waterY, w, bottom - waterY, fill = water)
    canvas.line(x + 4, waterY, right - 4, waterY, dynMixHex(gold, paper, 0.30), 1.0, 0.42)
    val glowRefl = dynMixHex(gold, paper, 0.28)
    repeat(5) { i ->
        val ry = waterY + 4 + i * ((bottom - waterY - 8).coerceAtLeast(10) / 5)
        val half = (w * (0.085 - i * 0.008)).toInt().coerceAtLeast(4)
        val gx = x + (w * 0.575).toInt() + (i % 2) * 3
        val lx0 = (gx - half).coerceAtLeast(x + 4)
        val rx0 = (gx + half).coerceAtMost(right - 4)
        if (ry < bottom - 3 && rx0 - lx0 > 6) {
            canvas.rect(lx0, ry, rx0 - lx0, 2, rx = 1, fill = glowRefl, fillOpacity = 0.46 - i * 0.07)
        }
    }
    val reflCols = listOf(warmLight, softLight, dynMixHex(gold, paper, 0.30))
    repeat(11) { i ->
        val fx = x + (w * (0.04 + i * 0.085)).toInt()
        val col = reflCols[i % 3]
        val topRy = waterY + 3 + (i % 3) * (h / 120)
        val len = (h * (0.045 + (i % 4) * 0.018)).toInt().coerceAtLeast(6)
        val endY = (topRy + len).coerceAtMost(bottom - 4)
        if (fx > x + 4 && fx < right - 5 && endY - topRy > 4) {
            canvas.rect(fx, topRy, 2, endY - topRy, rx = 1, fill = col, fillOpacity = 0.44)
            canvas.rect(fx - 3, topRy + (endY - topRy) / 3, 8, 2, rx = 1, fill = col, fillOpacity = 0.34)
        }
    }
    val moonRefl = dynMixHex(paper, celadon, 0.25)
    repeat(3) { i ->
        val ry = waterY + 5 + i * 8
        val half = (w * (0.030 - i * 0.006)).toInt().coerceAtLeast(3)
        val mcx = x + (w * 0.50).toInt() + (i % 2) * 2 - 1
        val lxr = (mcx - half).coerceAtLeast(x + 4)
        val rxr = (mcx + half).coerceAtMost(right - 4)
        if (ry < bottom - 3 && rxr - lxr > 4) {
            canvas.rect(lxr, ry, rxr - lxr, 2, rx = 1, fill = moonRefl, fillOpacity = 0.44 - i * 0.10)
        }
    }
    val ripple = dynMixHex(celadon, paper, 0.42)
    repeat(6) { i ->
        val ry = waterY + 6 + i * ((bottom - waterY - 10).coerceAtLeast(12) / 6)
        val sx = x + (w * (0.08 + ((i * 3 + seed) % 5) * 0.08)).toInt()
        val len = (w * (0.10 + (i % 3) * 0.06)).toInt().coerceAtLeast(10)
        val ex = (sx + len).coerceAtMost(right - 8)
        if (ry < bottom - 4 && ex - sx > 8) {
            canvas.line(sx, ry, ex, ry, ripple, 1.0, 0.22, lineCap = "round")
        }
    }
    val birdColor = dynMixHex(ink, celadon, 0.2)
    dynEgBird(canvas, x + (w * 0.70).toInt(), y + (h * 0.20).toInt(), (w * 0.015).toInt().coerceAtLeast(2), birdColor, 0.42, 1.1)
    dynEgBird(canvas, x + (w * 0.77).toInt(), y + (h * 0.24).toInt(), (w * 0.012).toInt().coerceAtLeast(2), birdColor, 0.34, 1.0)
}

private fun dynEgDrawAbstract(canvas: DynSvgCanvas, theme: DynTheme, rect: DynSvgRect, radius: Int, seed: Int, kind: DynEgKind) {
    when (kind) {
        DynEgKind.GROVE -> dynEgDrawGrove(canvas, theme, rect, radius, seed)
        DynEgKind.TERRACE -> dynEgDrawTerrace(canvas, theme, rect, radius, seed)
        else -> dynEgDrawMeadow(canvas, theme, rect, radius, seed)
    }
}

private fun dynEgDrawMeadow(canvas: DynSvgCanvas, theme: DynTheme, rect: DynSvgRect, radius: Int, seed: Int) {
    val x = rect.x
    val y = rect.y
    val w = rect.w
    val h = rect.h
    val right = rect.right
    val bottom = rect.bottom
    val skyTop = dynEgMix(theme.artSkyTop, theme.surface, seed, 0.08, 0.22)
    val skyBottom = dynEgMix(theme.artSkyBottom, theme.artSun, seed, 0.28, 0.46)
    canvas.rect(x, y, w, h, rx = radius, fill = canvas.verticalGradient("egMeadowSky", skyTop, skyBottom))
    val sunCx = x + (w * 0.71).toInt()
    val sunCy = y + (h * 0.26).toInt()
    dynEgSunDisc(canvas, sunCx, sunCy, (min(w, h) * 0.09).toInt().coerceAtLeast(5), theme.artSun, 0.16)
    canvas.path(
        "M $x ${y + (h * 0.60).toInt()} Q ${x + (w * 0.24).toInt()} ${y + (h * 0.48).toInt()} ${x + (w * 0.50).toInt()} ${y + (h * 0.57).toInt()} " +
            "Q ${x + (w * 0.76).toInt()} ${y + (h * 0.65).toInt()} $right ${y + (h * 0.53).toInt()} L $right $bottom L $x $bottom Z",
        fill = dynMixHex(theme.artSkyMid, theme.accent, 0.46),
        fillOpacity = 0.84,
    )
    canvas.path(
        "M $x ${y + (h * 0.72).toInt()} Q ${x + (w * 0.28).toInt()} ${y + (h * 0.62).toInt()} ${x + (w * 0.56).toInt()} ${y + (h * 0.70).toInt()} " +
            "Q ${x + (w * 0.80).toInt()} ${y + (h * 0.76).toInt()} $right ${y + (h * 0.66).toInt()} L $right $bottom L $x $bottom Z",
        fill = dynMixHex(theme.accent, theme.artSkyBottom, dynEgRatio(seed, 0.16, 0.32)),
        fillOpacity = 0.94,
    )
    val frontColor = dynMixHex(theme.artDeepAlt, theme.artDeep, 0.30)
    canvas.path(
        "M $x ${y + (h * 0.86).toInt()} Q ${x + (w * 0.30).toInt()} ${y + (h * 0.78).toInt()} ${x + (w * 0.60).toInt()} ${y + (h * 0.855).toInt()} " +
            "Q ${x + (w * 0.82).toInt()} ${y + (h * 0.90).toInt()} $right ${y + (h * 0.82).toInt()} L $right $bottom L $x $bottom Z",
        fill = frontColor,
        fillOpacity = 0.97,
    )
    repeat(3) { i ->
        val ly = y + (h * (0.755 + i * 0.04)).toInt()
        val sx = x + (w * (0.08 + i * 0.06)).toInt()
        val ex = x + (w * (0.40 + i * 0.07)).toInt()
        canvas.path("M $sx $ly Q ${(sx + ex) / 2} ${ly - 4} $ex $ly", fill = "none", stroke = theme.artSun, strokeWidth = 1.1, strokeOpacity = 0.3, lineCap = "round")
    }
    val stemColor = dynMixHex(theme.artDeep, theme.accent, 0.3)
    repeat(4) { i ->
        val fx = 0.14 + i * 0.13 + ((seed + i * 19) % 5) * 0.008
        val bx = x + (w * fx).toInt()
        val gh = (h * (0.07 + (i % 2) * 0.035)).toInt().coerceAtLeast(10)
        val topX = bx + ((i % 2) * 2 - 1) * 4
        canvas.path("M $bx ${bottom - 3} Q ${bx + 2} ${bottom - gh / 2} $topX ${bottom - gh}", fill = "none", stroke = stemColor, strokeWidth = 1.2, strokeOpacity = 0.8, lineCap = "round")
        val headColor = if (i % 2 == 0) theme.artSun else dynMixHex(theme.artSun, theme.surface, 0.25)
        canvas.circle(topX, (bottom - gh - 3).coerceAtLeast(y + 5), 2 + (i % 2), fill = headColor, fillOpacity = 0.95)
    }
    val birdColor = dynMixHex(theme.artDeep, theme.accentDeep, 0.25)
    dynEgBird(canvas, x + (w * 0.34).toInt(), y + (h * 0.20).toInt(), (w * 0.018).toInt(), birdColor, 0.52, 1.2)
    dynEgBird(canvas, x + (w * 0.43).toInt(), y + (h * 0.25).toInt(), (w * 0.014).toInt().coerceAtLeast(2), birdColor, 0.42, 1.1)
}

private fun dynEgDrawGrove(canvas: DynSvgCanvas, theme: DynTheme, rect: DynSvgRect, radius: Int, seed: Int) {
    val x = rect.x
    val y = rect.y
    val w = rect.w
    val h = rect.h
    val right = rect.right
    val bottom = rect.bottom
    val skyTop = dynEgMix(theme.artSkyTop, theme.surface, seed, 0.08, 0.22)
    val skyBottom = dynEgMix(theme.artSkyMid, theme.artSkyBottom, seed, 0.28, 0.48)
    canvas.rect(x, y, w, h, rx = radius, fill = canvas.verticalGradient("egGroveSky", skyTop, skyBottom))
    val sunCx = x + (w * 0.73).toInt()
    val sunCy = y + (h * 0.27).toInt()
    dynEgSunDisc(canvas, sunCx, sunCy, (min(w, h) * 0.115).toInt().coerceAtLeast(6), theme.artSun, 0.15)
    val groundY = y + (h * 0.84).toInt()
    canvas.path(
        "M $x $groundY Q ${x + w / 2} ${groundY - (h * 0.055).toInt()} $right $groundY L $right $bottom L $x $bottom Z",
        fill = dynMixHex(theme.artDeepAlt, theme.artDeep, 0.30),
        fillOpacity = 0.96,
    )
    val stemColor = dynMixHex(theme.artDeep, theme.accentDeep, 0.22)
    val leafColors = listOf(
        theme.accent,
        theme.accentDeep,
        theme.artSun,
        dynMixHex(theme.accent, theme.artSkyBottom, 0.38),
        dynMixHex(theme.artSun, theme.accent, 0.35),
    )
    val stems = listOf(0.34, 0.52, 0.70)
    val baseY = y + (h * 0.865).toInt()
    stems.forEachIndexed { si, fx ->
        val sx = x + (w * fx).toInt()
        val topX = sx + ((Math.floorMod(seed + si * 11, 11) - 5) * 2)
        val topY = y + (h * (0.19 + si * 0.03)).toInt()
        canvas.path("M $sx $baseY Q ${sx + 6} ${y + (h * 0.55).toInt()} $topX $topY", fill = "none", stroke = stemColor, strokeWidth = 2.2, strokeOpacity = 0.92, lineCap = "round")
        repeat(4) { li ->
            val t = 0.28 + li * 0.17
            val px = (sx + (topX - sx) * t).toInt()
            val py = (baseY + (topY - baseY) * t).toInt()
            val leafLen = (w * (0.048 + li * 0.008)).toInt().coerceAtLeast(8)
            val leafHalf = (leafLen * 0.42).toInt().coerceAtLeast(3)
            val dir = if ((si + li) % 2 == 0) 1 else -1
            val cx = dynEgClamp(px + dir * (leafLen + 2), x + leafLen + 4, right - leafLen - 4)
            val cy = py.coerceIn(y + leafHalf + 4, bottom - leafHalf - 4)
            canvas.path(
                "M ${cx - leafLen} $cy Q $cx ${cy - leafHalf} ${cx + leafLen} $cy Q $cx ${cy + leafHalf} ${cx - leafLen} $cy Z",
                fill = leafColors[Math.floorMod(seed + si * 3 + li * 2, leafColors.size)],
                fillOpacity = 0.90,
            )
        }
    }
    val budColor = dynMixHex(theme.artSun, theme.surface, 0.20)
    repeat(3) { i ->
        val bx = x + (w * (0.16 + i * 0.07)).toInt()
        val by = y + (h * (0.68 + i * 0.05)).toInt()
        canvas.circle(bx, by, 2 + (i % 2), fill = budColor, fillOpacity = 0.8)
    }
    val birdColor = dynMixHex(theme.artDeep, theme.accentDeep, 0.25)
    dynEgBird(canvas, x + (w * 0.40).toInt(), y + (h * 0.16).toInt(), (w * 0.016).toInt(), birdColor, 0.46, 1.1)
}

private fun dynEgDrawTerrace(canvas: DynSvgCanvas, theme: DynTheme, rect: DynSvgRect, radius: Int, seed: Int) {
    val x = rect.x
    val y = rect.y
    val w = rect.w
    val h = rect.h
    val right = rect.right
    val bottom = rect.bottom
    val skyTop = dynEgMix(theme.artSkyTop, theme.surface, seed, 0.08, 0.22)
    val skyBottom = dynEgMix(theme.artSkyBottom, theme.artSun, seed, 0.26, 0.44)
    canvas.rect(x, y, w, h, rx = radius, fill = canvas.verticalGradient("egTerraceSky", skyTop, skyBottom))
    val sunCx = x + (w * 0.24).toInt()
    val sunCy = y + (h * 0.24).toInt()
    dynEgSunDisc(canvas, sunCx, sunCy, (min(w, h) * 0.085).toInt().coerceAtLeast(5), theme.artSun, 0.16)
    val lineColor = dynMixHex(theme.artSkyTop, theme.artSun, 0.42)
    val bands = 5
    for (i in 0 until bands) {
        val t = i / (bands - 1.0)
        val bandY = y + (h * (0.41 + t * 0.44)).toInt()
        val amp = (h * (0.032 + (i % 2) * 0.014)).toInt().coerceAtLeast(3)
        val fill = when (i % 3) {
            0 -> dynMixHex(theme.accent, theme.artSand, 0.24 + t * 0.20)
            1 -> dynMixHex(theme.artDeepAlt, theme.accentDeep, 0.28 + t * 0.22)
            else -> dynMixHex(theme.artSun, theme.accent, 0.34 + t * 0.24)
        }
        val d = "M $x $bandY Q ${x + (w * 0.25).toInt()} ${bandY - amp} ${x + w / 2} $bandY Q ${x + (w * 0.75).toInt()} ${bandY + amp} $right ${bandY - amp / 2}"
        canvas.path("$d L $right $bottom L $x $bottom Z", fill = fill, fillOpacity = 0.95)
        canvas.path(d, fill = "none", stroke = lineColor, strokeWidth = 1.1, strokeOpacity = 0.36, lineCap = "round")
    }
    repeat(3) { i ->
        val bx = x + (w * (0.60 + i * 0.09)).toInt()
        val by = y + (h * (0.17 + (i % 2) * 0.045)).toInt()
        canvas.circle(bx, by, 2, fill = dynMixHex(theme.artDeep, theme.accentDeep, 0.3), fillOpacity = 0.5)
    }
    val birdColor = dynMixHex(theme.artDeep, theme.accentDeep, 0.25)
    dynEgBird(canvas, x + (w * 0.44).toInt(), y + (h * 0.15).toInt(), (w * 0.018).toInt(), birdColor, 0.52, 1.2)
    dynEgBird(canvas, x + (w * 0.53).toInt(), y + (h * 0.19).toInt(), (w * 0.014).toInt().coerceAtLeast(2), birdColor, 0.42, 1.1)
}
