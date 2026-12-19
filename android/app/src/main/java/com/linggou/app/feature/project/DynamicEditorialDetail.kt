package com.linggou.app.feature.project

import com.linggou.app.core.network.DynamicPage
import com.linggou.app.core.network.ProjectDetailDto

private const val DYN_EG_DETAIL_LEFT = 232
private const val DYN_EG_DETAIL_TOP = 132
private const val DYN_EG_DETAIL_BOTTOM = 764
private const val DYN_EG_DETAIL_HERO_W = 560
private const val DYN_EG_DETAIL_HERO_H = 444
private const val DYN_EG_DETAIL_GAP = 32
private const val DYN_EG_DETAIL_RIGHT_X = DYN_EG_DETAIL_LEFT + DYN_EG_DETAIL_HERO_W + DYN_EG_DETAIL_GAP
private const val DYN_EG_DETAIL_RIGHT_W = 1152 - DYN_EG_DETAIL_RIGHT_X
private const val DYN_EG_DETAIL_RIGHT_META_LIMIT = 3
private const val DYN_EG_DETAIL_THUMB_GAP = 14
private const val DYN_EG_DETAIL_THUMB_H = 100
private const val DYN_EG_DETAIL_THUMB_COLUMNS = 2
private const val DYN_EG_DETAIL_THUMB_MIN_H = 72
private const val DYN_EG_DETAIL_MAX_LIST_ITEMS = 6
private const val DYN_EG_DETAIL_LIST_HEADING_OFFSET = 40
private const val DYN_EG_DETAIL_NOTE_STEP = 21

private data class DynEgDetailMeta(
    val label: String,
    val value: String,
)

private data class DynEgDetailInfo(
    val title: String,
    val author: String,
    val meta: List<DynEgDetailMeta>,
)

private val DYN_EG_DETAIL_ART_KEYWORDS = listOf(
    "画作", "作品", "拍摄", "影像", "摄影", "画廊", "画册", "画展", "影展", "影集", "相册", "图集", "照片", "写真",
    "gallery", "photo", "photography", "artwork",
)

private val DYN_EG_DETAIL_TITLE_LABELS = setOf(
    "题名", "标题", "名称", "题目", "作品", "作品名", "作品名称", "作品标题",
    "画作", "画作名", "画作名称", "画作标题", "片名", "title", "name",
)

private val DYN_EG_DETAIL_AUTHOR_LABELS = setOf(
    "作者", "署名", "创作者", "摄影师", "拍摄者", "画家", "摄影", "主创", "artist", "author", "by",
)

private val DYN_EG_DETAIL_META_LABELS = setOf(
    "地点", "拍摄地", "拍摄地点", "位置", "地区", "所在地", "location", "place",
    "时间", "日期", "拍摄时间", "创作时间", "年代", "年份", "date", "time", "year",
    "主题", "题材", "分类", "类型", "风格", "流派", "材质", "媒介", "尺寸", "画幅",
    "镜头", "器材", "相机", "参数", "简介", "说明", "描述", "备注", "系列", "标签",
    "category", "theme", "medium", "size", "series",
)

// Detail/list pages only join the editorial renderer when the copy clearly describes artworks/photography.
private fun dynEgDetailIsArtworkPage(
    pageTitle: String,
    detailTitle: String,
    listTitle: String,
    tabs: List<String>,
): Boolean {
    val corpus = (listOf(pageTitle, detailTitle, listTitle) + tabs)
        .joinToString(" ")
        .lowercase()
    return DYN_EG_DETAIL_ART_KEYWORDS.any { corpus.contains(it) }
}

private fun dynEgDetailSplitField(raw: String): Pair<String, String>? {
    val text = raw.trim()
    val index = text.indexOfFirst { it == '：' || it == ':' }
    if (index <= 0 || index >= text.length - 1) return null
    val label = text.substring(0, index).trim()
    val value = text.substring(index + 1).trim()
    if (label.isEmpty() || value.isEmpty() || label.length > 8) return null
    if (label.any { it.isWhitespace() }) return null
    return label to value
}

private fun dynEgDetailRole(label: String): String = when (label.trim().lowercase()) {
    in DYN_EG_DETAIL_TITLE_LABELS -> "title"
    in DYN_EG_DETAIL_AUTHOR_LABELS -> "author"
    in DYN_EG_DETAIL_META_LABELS -> "meta"
    else -> ""
}

// Draft style: first two plain items are title + author. Answer style: 题名：/作者：/地点： carry field labels.
private fun dynEgDetailParse(items: List<String>, fallbackTitle: String): DynEgDetailInfo {
    var title = ""
    var author = ""
    val meta = mutableListOf<DynEgDetailMeta>()
    items.forEach { raw ->
        val split = dynEgDetailSplitField(raw)
        val role = split?.let { dynEgDetailRole(it.first) }.orEmpty()
        when {
            role == "title" && title.isEmpty() -> title = split?.second.orEmpty()
            role == "author" && author.isEmpty() -> author = split?.second.orEmpty()
            role.isNotEmpty() -> meta += DynEgDetailMeta(split?.first.orEmpty(), split?.second.orEmpty())
            title.isEmpty() -> title = raw.trim()
            author.isEmpty() -> author = raw.trim()
            else -> meta += DynEgDetailMeta("", raw.trim())
        }
    }
    if (title.isBlank()) title = fallbackTitle
    return DynEgDetailInfo(title.trim(), author.trim(), meta)
}

private fun dynEgDetailRelatedArtworks(items: List<String>): List<DynEgItem>? {
    if (items.isEmpty() || items.size > 4) return null
    val parsed = items.map(::dynEgParseItem)
    return if (parsed.all { it.title.isNotBlank() && it.author.isNotBlank() }) parsed else null
}

private fun dynEgDetailDrawMetaRow(
    canvas: DynSvgCanvas,
    theme: DynTheme,
    meta: DynEgDetailMeta,
    x: Int,
    top: Int,
): Int {
    val valueSize = 15.0
    val lineStep = 21
    val labelColor = dynEnsureContrast(theme.muted, theme.background, 4.5)
    if (meta.label.isNotBlank()) {
        canvas.text(
            x = x,
            y = top + 13,
            rawText = dynFitText(meta.label, 12.5, DYN_EG_DETAIL_RIGHT_W),
            size = 12.5,
            color = labelColor,
            weight = 600,
            letterSpacing = 0.6,
        )
        val lines = dynWrapText(meta.value, valueSize, DYN_EG_DETAIL_RIGHT_W, 2)
        val firstBaseline = top + 36
        lines.forEachIndexed { index, line ->
            canvas.text(x, firstBaseline + index * lineStep, line, valueSize, theme.ink, 500)
        }
        return firstBaseline + (lines.size.coerceAtLeast(1) - 1) * lineStep + 18
    }
    val textX = x + 16
    val lines = dynWrapText(meta.value, valueSize, DYN_EG_DETAIL_RIGHT_W - 16, 2)
    val firstBaseline = top + 20
    val dotColor = dynEnsureContrast(theme.accent, theme.background, 4.5)
    canvas.circle(x + 4, firstBaseline - 5, 2, fill = dotColor)
    lines.forEachIndexed { index, line ->
        canvas.text(textX, firstBaseline + index * lineStep, line, valueSize, theme.ink, 500)
    }
    return firstBaseline + (lines.size.coerceAtLeast(1) - 1) * lineStep + 18
}

internal fun dynEgDrawEditorialDetail(
    canvas: DynSvgCanvas,
    theme: DynTheme,
    project: ProjectDetailDto,
    page: DynamicPage,
    blueprint: VisualDesignBlueprint,
    detailIndex: Int,
    listIndex: Int,
): Boolean {
    val blocks = page.blocks
    val detailBlock = blocks.getOrNull(detailIndex) ?: return false
    val listBlock = blocks.getOrNull(listIndex) ?: return false
    if (normalizeDynamicBlockType(detailBlock.type) != "detail") return false
    if (normalizeDynamicBlockType(listBlock.type) != "list") return false
    val detailItems = detailBlock.items.asSequence().map(::dynCleanText).filter { it.isNotBlank() }.toList()
    if (detailItems.size < 2) return false
    val listItems = listBlock.items.asSequence().map(::dynCleanText).filter { it.isNotBlank() }.toList()

    val projectName = dynCleanText(project.name).ifBlank { "未命名项目" }
    val detailTitle = dynCleanText(detailBlock.title)
    val listTitle = dynCleanText(listBlock.title)
    val pageTitle = dynCleanText(page.title).ifBlank { detailTitle.ifBlank { "页面设计" } }
    val navPair = dynResolveNavTabs(blueprint, page)
    if (!dynEgDetailIsArtworkPage(pageTitle, detailTitle, listTitle, navPair.first)) return false

    val info = dynEgDetailParse(detailItems, detailTitle.ifBlank { pageTitle })
    val mainTitle = detailTitle.ifBlank { listTitle.ifBlank { pageTitle } }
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

    val heroEntry = DynEgItem(
        title = info.title,
        author = info.author,
        rawLabel = if (info.author.isNotBlank()) "${info.title} · ${info.author}" else info.title,
    )
    val radius = dynEgArtRadius(theme)
    val rightMeta = info.meta.take(DYN_EG_DETAIL_RIGHT_META_LIMIT)
    val bottomMeta = info.meta.drop(DYN_EG_DETAIL_RIGHT_META_LIMIT)
    val mutedColor = dynEnsureContrast(theme.muted, theme.background, 4.5)

    canvas.beginGroup("data-block=\"detail\" data-block-index=\"$detailIndex\"")
    val heroRect = DynSvgRect(
        DYN_EG_DETAIL_LEFT,
        DYN_EG_DETAIL_TOP,
        DYN_EG_DETAIL_HERO_W,
        DYN_EG_DETAIL_HERO_H,
    )
    canvas.beginGroup("aria-label=\"${escapeSvgXml(heroEntry.rawLabel)}\"")
    dynEgDrawArtwork(canvas, theme, heroRect, radius, heroEntry)
    canvas.endGroup()

    val captionY = dynEgDetailDrawCaption(canvas, theme, info, heroRect.bottom, mutedColor)
    if (bottomMeta.isNotEmpty()) {
        val descRaw = bottomMeta.joinToString("　") {
            if (it.label.isBlank()) it.value else "${it.label}：${it.value}"
        }
        val descTop = captionY + 30
        val maxLines = ((DYN_EG_DETAIL_BOTTOM - descTop) / 22).toInt() + 1
        if (maxLines > 0) {
            dynWrapText(descRaw, 13.5, DYN_EG_DETAIL_HERO_W, maxLines).forEachIndexed { index, line ->
                canvas.text(heroRect.x, descTop + index * 22, line, 13.5, mutedColor, 500)
            }
        }
    }

    var cursorY = DYN_EG_DETAIL_TOP + 4
    rightMeta.forEach { entry ->
        cursorY = dynEgDetailDrawMetaRow(canvas, theme, entry, DYN_EG_DETAIL_RIGHT_X, cursorY)
    }
    val listMinTop = if (rightMeta.isNotEmpty()) {
        val dividerY = cursorY + 4
        canvas.line(
            DYN_EG_DETAIL_RIGHT_X,
            dividerY,
            DYN_EG_DETAIL_RIGHT_X + DYN_EG_DETAIL_RIGHT_W,
            dividerY,
            theme.border,
            1.0,
            0.8,
        )
        dividerY + 24
    } else {
        cursorY + 10
    }
    canvas.endGroup()

    val related = dynEgDetailRelatedArtworks(listItems)
    val listPlan = dynEgDetailPlanList(related, listItems.take(DYN_EG_DETAIL_MAX_LIST_ITEMS), listMinTop)
    canvas.beginGroup("data-block=\"list\" data-block-index=\"$listIndex\"")
    dynEgDetailDrawList(canvas, theme, listTitle, related, listPlan, radius, mutedColor)
    canvas.endGroup()
    return true
}

private fun dynEgDetailDrawCaption(
    canvas: DynSvgCanvas,
    theme: DynTheme,
    info: DynEgDetailInfo,
    heroBottom: Int,
    mutedColor: String,
): Int {
    val x = DYN_EG_DETAIL_LEFT
    val titleLines = dynWrapText(info.title, 21.0, DYN_EG_DETAIL_HERO_W, 2)
    var cursorY = heroBottom + 30
    titleLines.forEachIndexed { index, line ->
        canvas.text(x, cursorY + index * 27, line, 21.0, theme.ink, 700)
    }
    cursorY += (titleLines.size.coerceAtLeast(1) - 1) * 27
    if (info.author.isNotBlank()) {
        val authorBaseline = cursorY + 27
        canvas.text(
            x,
            authorBaseline,
            dynFitText(info.author, 15.0, DYN_EG_DETAIL_HERO_W),
            15.0,
            mutedColor,
            500,
        )
        cursorY = authorBaseline
    }
    return cursorY
}

private data class DynEgDetailListPlan(
    val top: Int,
    val contentTop: Int,
    val thumbW: Int,
    val thumbH: Int,
    val rowGap: Int,
    val noteGap: Int,
    val noteLines: List<List<String>>,
)

private fun dynEgDetailPlanList(
    related: List<DynEgItem>?,
    items: List<String>,
    minTop: Int,
): DynEgDetailListPlan {
    val available = (DYN_EG_DETAIL_BOTTOM - minTop).coerceAtLeast(0)
    val contentMax = (available - DYN_EG_DETAIL_LIST_HEADING_OFFSET).coerceAtLeast(20)
    if (related != null && related.isNotEmpty()) {
        val thumbW = (DYN_EG_DETAIL_RIGHT_W - DYN_EG_DETAIL_THUMB_GAP) / DYN_EG_DETAIL_THUMB_COLUMNS
        val rows = (related.size + DYN_EG_DETAIL_THUMB_COLUMNS - 1) / DYN_EG_DETAIL_THUMB_COLUMNS
        var thumbH = DYN_EG_DETAIL_THUMB_H
        var rowGap = 18
        fun contentHeight(): Int = rows * (thumbH + 42) + (rows - 1).coerceAtLeast(0) * rowGap
        if (contentHeight() > contentMax) rowGap = 10
        if (contentHeight() > contentMax) {
            val over = contentHeight() - contentMax
            thumbH = (thumbH - (over + rows - 1) / rows).coerceAtLeast(DYN_EG_DETAIL_THUMB_MIN_H)
        }
        val contentH = contentHeight()
        val slack = (available - DYN_EG_DETAIL_LIST_HEADING_OFFSET - contentH).coerceAtLeast(0)
        val top = minTop + slack / 2
        return DynEgDetailListPlan(
            top = top,
            contentTop = top + DYN_EG_DETAIL_LIST_HEADING_OFFSET,
            thumbW = thumbW,
            thumbH = thumbH,
            rowGap = rowGap,
            noteGap = 0,
            noteLines = emptyList(),
        )
    }
    if (items.isEmpty()) {
        return DynEgDetailListPlan(
            top = minTop,
            contentTop = minTop + DYN_EG_DETAIL_LIST_HEADING_OFFSET,
            thumbW = 0,
            thumbH = 0,
            rowGap = 0,
            noteGap = 0,
            noteLines = emptyList(),
        )
    }
    val textW = DYN_EG_DETAIL_RIGHT_W - 34
    val wrapped = items.map { dynWrapText(it, 15.0, textW, 2) }
    val linesHeight = wrapped.sumOf { it.size.coerceAtLeast(1) * DYN_EG_DETAIL_NOTE_STEP }
    val gapCount = (wrapped.size - 1).coerceAtLeast(0)
    val rawGap = if (gapCount > 0) (contentMax - linesHeight) / gapCount else 0
    val noteGap = if (gapCount > 0) rawGap.coerceIn(8, 24) else 0
    val contentH = linesHeight + noteGap * gapCount
    val slack = (contentMax - contentH).coerceAtLeast(0)
    val top = minTop + slack / 2
    return DynEgDetailListPlan(
        top = top,
        contentTop = top + DYN_EG_DETAIL_LIST_HEADING_OFFSET,
        thumbW = 0,
        thumbH = 0,
        rowGap = 0,
        noteGap = noteGap,
        noteLines = wrapped,
    )
}

private fun dynEgDetailDrawList(
    canvas: DynSvgCanvas,
    theme: DynTheme,
    listTitle: String,
    related: List<DynEgItem>?,
    plan: DynEgDetailListPlan,
    radius: Int,
    mutedColor: String,
) {
    if (listTitle.isNotBlank()) {
        canvas.text(
            DYN_EG_DETAIL_RIGHT_X,
            plan.top + 19,
            dynFitText(listTitle, 18.0, DYN_EG_DETAIL_RIGHT_W),
            18.0,
            theme.ink,
            700,
        )
    }
    if (related != null && related.isNotEmpty()) {
        val thumbRadius = radius.coerceIn(0, 8)
        val cellH = plan.thumbH + 42
        related.forEachIndexed { index, entry ->
            val col = index % DYN_EG_DETAIL_THUMB_COLUMNS
            val row = index / DYN_EG_DETAIL_THUMB_COLUMNS
            val x = DYN_EG_DETAIL_RIGHT_X + col * (plan.thumbW + DYN_EG_DETAIL_THUMB_GAP)
            val y = plan.contentTop + row * (cellH + plan.rowGap)
            val rect = DynSvgRect(x, y, plan.thumbW, plan.thumbH)
            canvas.beginGroup("aria-label=\"${escapeSvgXml(entry.rawLabel)}\"")
            dynEgDrawArtwork(canvas, theme, rect, thumbRadius, entry)
            canvas.text(x, y + plan.thumbH + 20, dynFitText(entry.title, 14.0, plan.thumbW), 14.0, theme.ink, 700)
            canvas.text(x, y + plan.thumbH + 35, dynFitText(entry.author, 12.5, plan.thumbW), 12.5, mutedColor, 500)
            canvas.endGroup()
        }
        return
    }
    if (plan.noteLines.isEmpty()) return
    val numberColor = dynEnsureContrast(theme.accent, theme.background, 4.5)
    val textX = DYN_EG_DETAIL_RIGHT_X + 34
    var itemTop = plan.contentTop
    plan.noteLines.forEachIndexed { index, lines ->
        val firstBaseline = itemTop + 15
        canvas.text(
            DYN_EG_DETAIL_RIGHT_X,
            firstBaseline,
            (index + 1).toString().padStart(2, '0'),
            13.5,
            numberColor,
            700,
        )
        lines.forEachIndexed { lineIndex, line ->
            canvas.text(textX, firstBaseline + lineIndex * DYN_EG_DETAIL_NOTE_STEP, line, 15.0, theme.ink, 500)
        }
        itemTop += lines.size.coerceAtLeast(1) * DYN_EG_DETAIL_NOTE_STEP + plan.noteGap
    }
}
