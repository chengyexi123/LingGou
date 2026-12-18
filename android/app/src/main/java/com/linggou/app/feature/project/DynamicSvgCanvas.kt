package com.linggou.app.feature.project

import com.linggou.app.core.network.DynamicBlock
import com.linggou.app.core.network.ProjectDetailDto
import kotlin.math.roundToInt

internal data class DynSvgRect(
    val x: Int,
    val y: Int,
    val w: Int,
    val h: Int,
) {
    val right: Int get() = x + w
    val bottom: Int get() = y + h
    val cx: Int get() = x + w / 2
    val cy: Int get() = y + h / 2

    fun inset(dx: Int, dy: Int = dx): DynSvgRect = DynSvgRect(
        x = x + dx,
        y = y + dy,
        w = (w - dx * 2).coerceAtLeast(0),
        h = (h - dy * 2).coerceAtLeast(0),
    )
}

internal data class DynTheme(
    val background: String,
    val surface: String,
    val surfaceAlt: String,
    val ink: String,
    val accent: String,
    val onAccent: String,
    val muted: String,
    val border: String,
    val accentDeep: String,
    val accentSoft: String,
    val accentSoftStrong: String,
    val inkSoft: String,
    val artDeep: String,
    val artDeepAlt: String,
    val artSun: String,
    val artSkyTop: String,
    val artSkyMid: String,
    val artSkyBottom: String,
    val artSeaTop: String,
    val artSeaBottom: String,
    val artSand: String,
    val extras: List<String>,
    val swatches: List<String>,
    val isDark: Boolean,
    val skill: VisualSkillKind,
    val skillToken: String,
    val navToken: String,
    val buttonToken: String,
    val styleId: String,
    val fontStack: String,
    val fontToken: String,
    val cardRadius: Int,
    val buttonRadius: Int,
    val chipRadius: Int,
    val inputRadius: Int,
    val isMaterial: Boolean,
    val isIos: Boolean,
    val isEditorial: Boolean,
    val isUtility: Boolean,
    val isObsidian: Boolean,
) {
    fun extra(index: Int): String =
        if (extras.isEmpty()) swatches[Math.floorMod(index, swatches.size)] else extras[Math.floorMod(index, extras.size)]

    fun textOn(backgroundColor: String, preferred: List<String> = emptyList()): String =
        dynPickAccessibleText(backgroundColor, preferred + listOf(background, surface, onAccent, "#FFFFFF", "#000000"))
}

internal fun buildDynTheme(
    project: ProjectDetailDto,
    blueprint: VisualDesignBlueprint,
): DynTheme {
    val roles = dynamicDraftPalette(project, blueprint)
    val background = roles[0]
    val surface = roles[1]
    val ink = roles[2]
    val accent = roles[3]
    val onAccent = roles[4]
    val muted = roles[5]
    val style = blueprint.style
    val skill = blueprint.skill
    val isMaterial = skill.kind == VisualSkillKind.MATERIAL_3
    val isIos = skill.kind == VisualSkillKind.STRINGERS_IOS
    val isDark = style.isDarkCanvas
    val extras = project.palette
        .mapNotNull { dynParseHex(it)?.let(::dynHex) }
        .distinct()
    val swatches = (extras.ifEmpty { listOf(accent, ink, muted, surface) }).take(6)
    val surfaceAlt = if (isDark) {
        dynMixHex(surface, ink, 0.11)
    } else {
        dynMixHex(surface, ink, 0.06)
    }
    val border = dynMixHex(surface, ink, if (isDark) 0.24 else 0.17)
    val accentDeep = if (isDark) dynMixHex(accent, background, 0.42) else dynMixHex(accent, "#000000", 0.28)
    val accentSoft = dynMixHex(accent, background, if (isDark) 0.76 else 0.82)
    val accentSoftStrong = dynMixHex(accent, surface, if (isDark) 0.66 else 0.72)
    val inkSoft = dynMixHex(ink, background, 0.36)
    val artDeep = if (isDark) dynMixHex(background, "#000000", 0.36) else dynMixHex(ink, "#000000", 0.14)
    val artDeepAlt = if (isDark) dynMixHex(background, accent, 0.24) else dynMixHex(ink, accent, 0.28)
    val artSun = extras.firstOrNull {
        it != background && it != surface && it != ink && it != accent && it != onAccent && dynLuminance(it) > 0.25
    } ?: extras.firstOrNull {
        dynLuminance(it) > 0.55 && dynContrastRatio(it, accent) > 1.0 && it != onAccent
    } ?: dynMixHex(accent, "#F6D38A", 0.42)
    val artSkyTop = dynMixHex(background, surface, 0.34)
    val artSkyMid = if (isDark) dynMixHex(background, accent, 0.24) else dynMixHex(surface, accent, 0.14)
    val artSkyBottom = dynMixHex(surface, accent, if (isDark) 0.32 else 0.30)
    val artSeaTop = dynMixHex(accent, surface, 0.40)
    val artSeaBottom = dynMixHex(accent, artDeep, 0.48)
    val artSand = dynMixHex(artSun, background, 0.34)

    val fontStack = when {
        isMaterial -> "Roboto, 'Noto Sans SC', 'PingFang SC', sans-serif"
        isIos -> if (style.typography.fontKind == VisualFontKind.SERIF) {
            "Georgia, 'Noto Serif SC', 'Songti SC', serif"
        } else {
            "'SF Pro Display', -apple-system, 'PingFang SC', sans-serif"
        }

        style.typography.fontKind == VisualFontKind.SERIF -> "Georgia, 'Noto Serif SC', 'Songti SC', serif"
        else -> "-apple-system, 'Noto Sans SC', 'PingFang SC', sans-serif"
    }
    val fontToken = when {
        isMaterial -> "material-sans"
        isIos && style.typography.fontKind == VisualFontKind.SERIF -> "ios-serif"
        isIos -> "ios-rounded-sans"
        style.typography.fontKind == VisualFontKind.SERIF -> "editorial-serif"
        else -> "system-sans"
    }
    val rawRadius = blueprint.effectiveRadius
    val cardRadius = when {
        isMaterial -> rawRadius.cardDp.coerceIn(18, 28)
        isIos -> rawRadius.cardDp.coerceIn(22, 30)
        else -> rawRadius.cardDp.coerceIn(10, 24)
    }
    val buttonRadius = when {
        isMaterial -> rawRadius.buttonDp.coerceIn(16, 24)
        isIos -> 999
        else -> rawRadius.buttonDp.coerceIn(10, 28)
    }
    val chipRadius = when {
        isMaterial -> rawRadius.chipDp.coerceIn(10, 16)
        isIos -> 999
        else -> rawRadius.chipDp.coerceIn(8, 20)
    }
    val inputRadius = when {
        isMaterial -> rawRadius.inputDp.coerceIn(12, 18)
        isIos -> rawRadius.inputDp.coerceIn(16, 22)
        else -> rawRadius.inputDp.coerceIn(8, 16)
    }
    val safeStyleId = style.id.lowercase()
        .filter { it in 'a'..'z' || it in '0'..'9' || it == '-' || it == '_' }
        .ifBlank { "preset" }
    return DynTheme(
        background = background,
        surface = surface,
        surfaceAlt = surfaceAlt,
        ink = ink,
        accent = accent,
        onAccent = onAccent,
        muted = muted,
        border = border,
        accentDeep = accentDeep,
        accentSoft = accentSoft,
        accentSoftStrong = accentSoftStrong,
        inkSoft = inkSoft,
        artDeep = artDeep,
        artDeepAlt = artDeepAlt,
        artSun = artSun,
        artSkyTop = artSkyTop,
        artSkyMid = artSkyMid,
        artSkyBottom = artSkyBottom,
        artSeaTop = artSeaTop,
        artSeaBottom = artSeaBottom,
        artSand = artSand,
        extras = extras,
        swatches = swatches,
        isDark = isDark,
        skill = skill.kind,
        skillToken = skill.kind.tokenId,
        navToken = skill.navigationChrome.tokenId,
        buttonToken = skill.buttonChrome.tokenId,
        styleId = safeStyleId,
        fontStack = fontStack,
        fontToken = fontToken,
        cardRadius = cardRadius,
        buttonRadius = buttonRadius,
        chipRadius = chipRadius,
        inputRadius = inputRadius,
        isMaterial = isMaterial,
        isIos = isIos,
        isEditorial = style.id == VISUAL_STYLE_EDITORIAL_PAPER,
        isUtility = style.id == VISUAL_STYLE_CALM_UTILITY,
        isObsidian = style.id == VISUAL_STYLE_OBSIDIAN_FOCUS,
    )
}

internal class DynSvgCanvas(val theme: DynTheme) {
    private val body = StringBuilder()
    private val defs = StringBuilder()
    private var gradientSequence = 0

    fun rect(
        x: Int,
        y: Int,
        w: Int,
        h: Int,
        rx: Int = 0,
        fill: String = "none",
        stroke: String? = null,
        strokeWidth: Double = 1.0,
        fillOpacity: Double? = null,
        strokeOpacity: Double? = null,
    ) {
        if (w <= 0 || h <= 0) return
        body.append("    <rect x=\"").append(x)
            .append("\" y=\"").append(y)
            .append("\" width=\"").append(w)
            .append("\" height=\"").append(h).append('"')
        if (rx > 0) body.append(" rx=\"").append(rx.coerceAtMost(minOf(w, h) / 2)).append('"')
        body.append(" fill=\"").append(fill).append('"')
        appendOpacity("fill-opacity", fillOpacity)
        if (stroke != null) {
            body.append(" stroke=\"").append(stroke).append("\" stroke-width=\"").append(num(strokeWidth)).append('"')
            appendOpacity("stroke-opacity", strokeOpacity)
        }
        body.append("/>\n")
    }

    fun circle(
        cx: Int,
        cy: Int,
        r: Int,
        fill: String = "none",
        stroke: String? = null,
        strokeWidth: Double = 1.0,
        fillOpacity: Double? = null,
        strokeOpacity: Double? = null,
    ) {
        if (r <= 0) return
        body.append("    <circle cx=\"").append(cx)
            .append("\" cy=\"").append(cy)
            .append("\" r=\"").append(r).append('"')
            .append(" fill=\"").append(fill).append('"')
        appendOpacity("fill-opacity", fillOpacity)
        if (stroke != null) {
            body.append(" stroke=\"").append(stroke).append("\" stroke-width=\"").append(num(strokeWidth)).append('"')
            appendOpacity("stroke-opacity", strokeOpacity)
        }
        body.append("/>\n")
    }

    fun line(
        x1: Int,
        y1: Int,
        x2: Int,
        y2: Int,
        stroke: String,
        strokeWidth: Double = 1.0,
        strokeOpacity: Double? = null,
        lineCap: String? = null,
    ) {
        body.append("    <line x1=\"").append(x1)
            .append("\" y1=\"").append(y1)
            .append("\" x2=\"").append(x2)
            .append("\" y2=\"").append(y2)
            .append("\" stroke=\"").append(stroke)
            .append("\" stroke-width=\"").append(num(strokeWidth)).append('"')
        if (lineCap != null) body.append(" stroke-linecap=\"").append(lineCap).append('"')
        appendOpacity("stroke-opacity", strokeOpacity)
        body.append("/>\n")
    }

    fun path(
        d: String,
        fill: String = "none",
        stroke: String? = null,
        strokeWidth: Double = 1.0,
        fillOpacity: Double? = null,
        strokeOpacity: Double? = null,
        lineCap: String? = null,
        lineJoin: String? = null,
    ) {
        if (d.isBlank()) return
        body.append("    <path d=\"").append(d).append("\" fill=\"").append(fill).append('"')
        appendOpacity("fill-opacity", fillOpacity)
        if (stroke != null) {
            body.append(" stroke=\"").append(stroke).append("\" stroke-width=\"").append(num(strokeWidth)).append('"')
            appendOpacity("stroke-opacity", strokeOpacity)
            if (lineCap != null) body.append(" stroke-linecap=\"").append(lineCap).append('"')
            if (lineJoin != null) body.append(" stroke-linejoin=\"").append(lineJoin).append('"')
        }
        body.append("/>\n")
    }

    fun text(
        x: Int,
        y: Int,
        rawText: String,
        size: Double,
        color: String,
        weight: Int = 400,
        anchor: String = "start",
        fillOpacity: Double? = null,
        letterSpacing: Double? = null,
    ) {
        if (rawText.isEmpty()) return
        body.append("    <text x=\"").append(x)
            .append("\" y=\"").append(y)
            .append("\" font-family=\"").append(escapeSvgXml(theme.fontStack))
            .append("\" font-size=\"").append(num(size))
            .append("\" font-weight=\"").append(weight)
            .append("\" fill=\"").append(color).append('"')
        if (anchor != "start") body.append(" text-anchor=\"").append(anchor).append('"')
        if (letterSpacing != null) body.append(" letter-spacing=\"").append(num(letterSpacing)).append('"')
        appendOpacity("fill-opacity", fillOpacity)
        body.append('>').append(escapeSvgXml(rawText)).append("</text>\n")
    }

    fun beginGroup(attrs: String) {
        body.append("    <g ").append(attrs).append(">\n")
    }

    fun endGroup() {
        body.append("    </g>\n")
    }

    fun gradient(
        prefix: String,
        stops: List<Pair<Double, String>>,
        diagonal: Boolean = false,
    ): String {
        val safePrefix = prefix.filter { it.isLetterOrDigit() || it == '_' || it == '-' }.ifBlank { "dynGrad" }
        val id = "$safePrefix${gradientSequence++}"
        defs.append("    <linearGradient id=\"").append(id)
            .append("\" x1=\"0\" y1=\"0\" x2=\"").append(if (diagonal) "1" else "0")
            .append("\" y2=\"1\">\n")
        stops.forEach { (offset, color) ->
            defs.append("      <stop offset=\"")
                .append((offset.coerceIn(0.0, 1.0) * 100).roundToInt())
                .append("%\" stop-color=\"").append(color).append("\"/>\n")
        }
        defs.append("    </linearGradient>\n")
        return "url(#$id)"
    }

    fun verticalGradient(prefix: String, top: String, bottom: String): String =
        gradient(prefix, listOf(0.0 to top, 1.0 to bottom))

    fun finish(
        width: Int,
        height: Int,
        ariaLabel: String,
        rootAttributes: String,
    ): String = buildString(body.length + defs.length + 256) {
        append("<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"")
            .append(width).append("\" height=\"").append(height)
            .append("\" viewBox=\"0 0 ").append(width).append(' ').append(height)
            .append("\" role=\"img\" aria-label=\"").append(escapeSvgXml(ariaLabel)).append('"')
        if (rootAttributes.isNotBlank()) append(' ').append(rootAttributes)
        append(">\n")
        if (defs.isNotEmpty()) {
            append("  <defs>\n").append(defs).append("  </defs>\n")
        }
        append(body)
        append("</svg>\n")
    }

    private fun appendOpacity(name: String, value: Double?) {
        if (value != null) {
            body.append(' ').append(name).append("=\"").append(num(value.coerceIn(0.0, 1.0))).append('"')
        }
    }

    companion object {
        fun num(value: Double): String {
            val rounded = (value * 100.0).roundToInt() / 100.0
            return if (rounded == rounded.toLong().toDouble()) rounded.toLong().toString() else rounded.toString()
        }
    }
}

internal data class DynBlockContext(
    val canvas: DynSvgCanvas,
    val theme: DynTheme,
    val rect: DynSvgRect,
    val block: DynamicBlock,
    val blockIndex: Int,
    val pageTitle: String,
    val wide: Boolean,
    val fontScale: Double = 1.0,
) {
    val type: String = normalizeDynamicBlockType(block.type)
    val title: String = dynCleanText(block.title)
        .ifBlank { dynCleanText(pageTitle).ifBlank { dynDefaultTitle(type) } }
    val items: List<String> = block.items
        .map(::dynCleanText)
        .filter { it.isNotBlank() }
        .take(6)
}

internal fun normalizeDynamicBlockType(raw: String): String = when (val clean = raw.trim().lowercase()) {
    "hero", "gallery", "filters", "list", "stats", "chart", "form", "player", "calendar", "detail", "action" -> clean
    else -> "detail"
}

private fun dynDefaultTitle(type: String): String = when (type) {
    "hero" -> "本期焦点"
    "gallery" -> "精选画廊"
    "filters" -> "筛选视图"
    "list" -> "内容列表"
    "stats" -> "数据概览"
    "chart" -> "趋势图表"
    "form" -> "填写信息"
    "player" -> "正在播放"
    "calendar" -> "日程安排"
    "action" -> "下一步"
    else -> "详情"
}

private val DYN_SVG_EVENT_ATTR_REGEX = Regex("""(?i)\bon[a-z]{2,}\s*=\s*(?:"[^"]*"|'[^']*'|[^\s>]+)""")
private val DYN_SVG_LINK_ATTR_REGEX = Regex("""(?i)\b(?:href|src|xlink:href)\s*=\s*(?:"[^"]*"|'[^']*'|[^\s>]+)""")
private val DYN_SVG_SCRIPT_SCHEME_REGEX = Regex("""(?i)javascript\s*:""")
private val DYN_SVG_BARE_URL_REGEX = Regex("""(?i)(?:(?:https?:)?//|www\.)[^\s]+""")

internal fun dynCleanText(raw: String): String {
    val withoutUrls = sanitizeDesignInline(raw)
    val withoutBareUrls = DYN_SVG_BARE_URL_REGEX.replace(withoutUrls, " ")
    val withoutIds = dynStripFeatureTokens(withoutBareUrls)
    val withoutListWords = withoutIds
        .replace("需求清单", " ")
        .replace("功能清单", " ")
        .replace("功能编号", " ")
    val withoutLinkAttrs = DYN_SVG_LINK_ATTR_REGEX.replace(withoutListWords, " ")
    val withoutEventAttrs = DYN_SVG_EVENT_ATTR_REGEX.replace(withoutLinkAttrs, " ")
    val withoutScriptScheme = DYN_SVG_SCRIPT_SCHEME_REGEX.replace(withoutEventAttrs, " ")
    return cleanDesignLine(withoutScriptScheme)
}

internal fun dynTextWidth(text: String, fontSize: Double): Double {
    var total = 0.0
    text.forEach { ch ->
        val factor = when {
            ch.code >= 0x2E80 -> 1.0
            ch == ' ' || ch == '\u3000' -> 0.32
            ch in 'A'..'Z' -> 0.64
            ch in 'a'..'z' -> 0.52
            ch in '0'..'9' -> 0.58
            ch in "ilI.,:;'|!`" -> 0.30
            ch in "mwMW@#" -> 0.82
            ch in "—…" -> 1.0
            else -> 0.58
        }
        total += factor * fontSize
    }
    return total
}

internal fun dynFitText(raw: String, fontSize: Double, maxWidth: Int): String {
    if (raw.isEmpty() || maxWidth <= 0) return ""
    if (dynTextWidth(raw, fontSize) <= maxWidth) return raw
    val ellipsis = "…"
    val ellipsisWidth = dynTextWidth(ellipsis, fontSize)
    if (ellipsisWidth > maxWidth) return ""
    val budget = maxWidth - ellipsisWidth
    val result = StringBuilder()
    var width = 0.0
    for (ch in raw) {
        val charWidth = dynTextWidth(ch.toString(), fontSize)
        if (width + charWidth > budget) break
        result.append(ch)
        width += charWidth
    }
    if (result.isEmpty()) return ellipsis
    return result.toString().trimEnd() + ellipsis
}

internal fun dynWrapText(raw: String, fontSize: Double, maxWidth: Int, maxLines: Int): List<String> {
    if (raw.isEmpty() || maxWidth <= 0 || maxLines <= 0) return emptyList()
    val lines = mutableListOf<String>()
    val current = StringBuilder()
    var width = 0.0
    raw.forEach { ch ->
        if (ch == '\n') {
            if (current.isNotEmpty()) {
                lines += current.toString().trimEnd()
                current.clear()
                width = 0.0
            }
            return@forEach
        }
        val charWidth = dynTextWidth(ch.toString(), fontSize)
        if (width + charWidth > maxWidth && current.isNotEmpty()) {
            lines += current.toString().trimEnd()
            current.clear()
            width = 0.0
            if (ch == ' ') return@forEach
        }
        current.append(ch)
        width += charWidth
    }
    if (current.isNotEmpty()) lines += current.toString().trimEnd()
    if (lines.size <= maxLines) return lines
    val kept = lines.take(maxLines).toMutableList()
    kept[maxLines - 1] = dynEllipsize(kept[maxLines - 1], fontSize, maxWidth)
    return kept
}

private fun dynEllipsize(raw: String, fontSize: Double, maxWidth: Int): String {
    val ellipsis = "…"
    val budget = maxWidth - dynTextWidth(ellipsis, fontSize)
    if (budget <= 0) return ellipsis
    val result = StringBuilder()
    var width = 0.0
    for (ch in raw) {
        val charWidth = dynTextWidth(ch.toString(), fontSize)
        if (width + charWidth > budget) break
        result.append(ch)
        width += charWidth
    }
    return result.toString().trimEnd() + ellipsis
}

internal fun dynHash(text: String): Int {
    var hash = 17
    text.forEach { ch ->
        hash = hash * 31 + ch.code
        hash = hash xor (hash shl 5)
    }
    return hash and 0x7FFFFFFF
}

internal fun dynSafeToken(raw: String): String =
    raw.trim().lowercase().filter { it in 'a'..'z' || it in '0'..'9' || it == '-' || it == '_' }.ifBlank { "page" }
