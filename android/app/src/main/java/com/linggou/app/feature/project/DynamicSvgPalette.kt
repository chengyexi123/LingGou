package com.linggou.app.feature.project

import com.linggou.app.core.network.DynamicPage
import com.linggou.app.core.network.ProjectDetailDto
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

internal data class DynSvgRgb(
    val r: Int,
    val g: Int,
    val b: Int,
)

private val DYN_SVG_HEX_REGEX = Regex("""^#?(?:[0-9a-fA-F]{3}|[0-9a-fA-F]{6})$""")
private val DYN_SVG_FEATURE_ID_REGEX = Regex("""(?i)(?<![A-Za-z0-9])F\s*-?\s*\d{1,3}(?![A-Za-z0-9])""")

private const val DYN_SVG_DEFAULT_BG = "#F7F3EC"
private const val DYN_SVG_DEFAULT_SURFACE = "#EFE8DC"
private const val DYN_SVG_DEFAULT_INK = "#1B1714"
private const val DYN_SVG_DEFAULT_ACCENT = "#A63D22"
private const val DYN_SVG_DEFAULT_ON_ACCENT = "#FFFDF9"
private const val DYN_SVG_DEFAULT_MUTED = "#756B60"

private const val DYN_SVG_BODY_TEXT_CONTRAST = 7.0
private const val DYN_SVG_ACCENT_TEXT_CONTRAST = 4.5
private const val DYN_SVG_CONTRAST_MARGIN = 0.05

internal val DYN_SVG_LAYOUT_GRID = "grid"
internal val DYN_SVG_LAYOUT_FEED = "feed"
internal val DYN_SVG_LAYOUT_SIDEBAR = "sidebar"
internal val DYN_SVG_LAYOUT_SPLIT = "split"
internal val DYN_SVG_LAYOUT_DETAIL = "detail"
internal val DYN_SVG_LAYOUT_CENTER = "center"

private val DYN_SVG_LAYOUTS = setOf(
    DYN_SVG_LAYOUT_GRID,
    DYN_SVG_LAYOUT_FEED,
    DYN_SVG_LAYOUT_SIDEBAR,
    DYN_SVG_LAYOUT_SPLIT,
    DYN_SVG_LAYOUT_DETAIL,
    DYN_SVG_LAYOUT_CENTER,
)

private val DYN_SVG_TEMPLATE_LAYOUTS = mapOf(
    "BENTO_GRID" to DYN_SVG_LAYOUT_GRID,
    "MASONRY_2COL" to DYN_SVG_LAYOUT_FEED,
    "LIQUID_4TAB" to DYN_SVG_LAYOUT_FEED,
    "DETAIL_PAGER_CTA" to DYN_SVG_LAYOUT_DETAIL,
    "SIDEBAR_DASHBOARD" to DYN_SVG_LAYOUT_SIDEBAR,
    "CENTER_FLASHCARD" to DYN_SVG_LAYOUT_CENTER,
    "DESKTOP_3PANE" to DYN_SVG_LAYOUT_SPLIT,
    "SPLIT_API_STUDIO" to DYN_SVG_LAYOUT_SPLIT,
    "TIMELINE_STACK" to DYN_SVG_LAYOUT_FEED,
    "GLASS_HERO_HUB" to DYN_SVG_LAYOUT_GRID,
    "COMPARE_MATRIX" to DYN_SVG_LAYOUT_SPLIT,
    "AI_COPILOT_WORKSPACE" to DYN_SVG_LAYOUT_SIDEBAR,
    "EDITORIAL_MAGAZINE" to DYN_SVG_LAYOUT_GRID,
    "COMMAND_DOCK_STUDIO" to DYN_SVG_LAYOUT_SPLIT,
)

internal fun dynamicDraftLayout(project: ProjectDetailDto, page: DynamicPage): String {
    val templateCode = project.layoutTemplate?.structureCode?.trim()?.uppercase().orEmpty()
    DYN_SVG_TEMPLATE_LAYOUTS[templateCode]?.let { return it }
    val requested = page.layout.trim().lowercase()
    return if (requested in DYN_SVG_LAYOUTS) requested else DYN_SVG_LAYOUT_FEED
}

internal fun dynamicDraftPalette(
    project: ProjectDetailDto,
    blueprint: VisualDesignBlueprint,
): List<String> {
    val fallbackColors = blueprint.style.colors
    val fallback = listOf(
        dynNormalizeHex(fallbackColors.background, DYN_SVG_DEFAULT_BG),
        dynNormalizeHex(fallbackColors.surface, DYN_SVG_DEFAULT_SURFACE),
        dynNormalizeHex(fallbackColors.textPrimary, DYN_SVG_DEFAULT_INK),
        dynNormalizeHex(fallbackColors.accent, DYN_SVG_DEFAULT_ACCENT),
        dynNormalizeHex(fallbackColors.onAccent, DYN_SVG_DEFAULT_ON_ACCENT),
        dynNormalizeHex(fallbackColors.textMuted, DYN_SVG_DEFAULT_MUTED),
    )
    val palette = project.palette
        .mapNotNull { dynParseHex(it) }
        .map(::dynHex)
        .distinct()
    if (palette.isEmpty()) return fallback
    return dynResolvePaletteRoles(
        paletteHex = palette,
        darkCanvas = blueprint.style.isDarkCanvas,
    )
}

internal fun dynResolvePaletteRoles(
    paletteHex: List<String>,
    darkCanvas: Boolean,
): List<String> {
    val parsed = paletteHex.mapNotNull { hex -> dynParseHex(hex)?.let { hex.uppercase() to it } }
        .distinctBy { it.first }
    if (parsed.isEmpty()) {
        return listOf(
            DYN_SVG_DEFAULT_BG,
            DYN_SVG_DEFAULT_SURFACE,
            DYN_SVG_DEFAULT_INK,
            DYN_SVG_DEFAULT_ACCENT,
            DYN_SVG_DEFAULT_ON_ACCENT,
            DYN_SVG_DEFAULT_MUTED,
        )
    }
    val rgbs = parsed.map { it.second }
    if (rgbs.size == 1) {
        return dynSingleColorRoles(rgbs.first(), darkCanvas)
    }
    val sorted = rgbs.sortedBy { dynLuminance(it) }
    val darkest = sorted.first()
    val lightest = sorted.last()
    val bgRgb = if (darkCanvas) {
        dynBlendUntil(darkest, DynSvgRgb(0, 0, 0), targetDark = true)
    } else {
        dynBlendUntil(lightest, DynSvgRgb(255, 255, 255), targetDark = false)
    }
    val bgHex = dynHex(bgRgb)
    val accentRgb = dynSelectAccent(rgbs, bgHex)
    val accentHex = dynHex(accentRgb)

    val nonBg = rgbs.filter { dynHex(it) != bgHex }
    val nonAccent = nonBg.filter { dynHex(it) != accentHex }.ifEmpty { nonBg.ifEmpty { rgbs } }
    val inkBase = nonAccent.maxByOrNull { dynContrastRatio(it, bgRgb) } ?: darkest
    val inkHex = if (dynContrastRatio(inkBase, bgRgb) >= DYN_SVG_BODY_TEXT_CONTRAST) {
        dynHex(inkBase)
    } else {
        dynEnsureContrast(dynHex(inkBase), bgHex, DYN_SVG_BODY_TEXT_CONTRAST)
    }

    val surfaceBase = (nonBg.filter { dynHex(it) != accentHex }.ifEmpty { nonBg })
        .minByOrNull { abs(dynLuminance(it) - dynLuminance(bgRgb)) }
        ?: accentRgb
    val surfaceMix = if (darkCanvas) 0.18 else 0.16
    var surfaceHex = dynMixHex(bgHex, dynHex(surfaceBase), surfaceMix)
    if (surfaceHex == bgHex) surfaceHex = dynMixHex(bgHex, inkHex, 0.08)

    val onAccentCandidates = (listOf(bgHex) + parsed.map { it.first } + listOf("#FFFFFF", "#000000"))
        .filter { it != accentHex }
        .distinct()
    val safeAccentContrast = DYN_SVG_ACCENT_TEXT_CONTRAST + DYN_SVG_CONTRAST_MARGIN
    val onAccentHex = when {
        dynContrastRatio(bgHex, accentHex) >= DYN_SVG_ACCENT_TEXT_CONTRAST -> bgHex
        else -> onAccentCandidates
            .filter { dynContrastRatio(it, accentHex) >= safeAccentContrast }
            .maxByOrNull { dynContrastRatio(it, accentHex) }
            ?: dynEnsureContrast(
                if (dynContrastRatio("#FFFFFF", accentHex) >= dynContrastRatio("#000000", accentHex)) {
                    "#FFFFFF"
                } else {
                    "#000000"
                },
                accentHex,
                DYN_SVG_ACCENT_TEXT_CONTRAST,
            )
    }

    val mutedHex = dynPickMuted(inkHex, bgHex)
    return listOf(bgHex, surfaceHex, inkHex, accentHex, onAccentHex, mutedHex)
}

private fun dynSingleColorRoles(color: DynSvgRgb, darkCanvas: Boolean): List<String> {
    val accentHex = dynHex(color)
    val bgHex = if (darkCanvas) {
        dynMixHex(dynHex(color), "#000000", 0.84)
    } else {
        dynMixHex(dynHex(color), "#FFFFFF", 0.88)
    }
    val surfaceHex = if (darkCanvas) {
        dynMixHex(bgHex, accentHex, 0.16)
    } else {
        dynMixHex(bgHex, accentHex, 0.08)
    }
    val inkHex = dynEnsureContrast(if (darkCanvas) "#FFFFFF" else "#111111", bgHex, 7.0)
    val rawOnAccent = if (dynContrastRatio(bgHex, accentHex) >= 4.5) bgHex else if (darkCanvas) "#0A0A0A" else "#FFFFFF"
    val onAccentHex = dynEnsureContrast(rawOnAccent, accentHex, 4.5)
    val mutedHex = dynPickMuted(inkHex, bgHex)
    return listOf(bgHex, surfaceHex, inkHex, accentHex, onAccentHex, mutedHex)
}

private fun dynSelectAccent(rgbs: List<DynSvgRgb>, bgHex: String): DynSvgRgb {
    val pool = rgbs.filter { dynHex(it) != bgHex }.ifEmpty { rgbs }
    return pool.maxByOrNull { rgb ->
        val lum = dynLuminance(rgb)
        val distanceFromMid = abs(lum - 0.48).coerceAtMost(0.48) / 0.48
        dynSaturation(rgb) * (0.72 + 0.28 * (1.0 - distanceFromMid))
    } ?: rgbs.first()
}

private fun dynPickMuted(inkHex: String, bgHex: String): String {
    var t = 0.40
    val minRatio = DYN_SVG_ACCENT_TEXT_CONTRAST + DYN_SVG_CONTRAST_MARGIN
    while (t >= 0.0) {
        val candidate = dynMixHex(inkHex, bgHex, t)
        if (dynContrastRatio(candidate, bgHex) >= minRatio) return candidate
        t -= 0.02
    }
    return inkHex
}

private fun dynBlendUntil(
    source: DynSvgRgb,
    target: DynSvgRgb,
    targetDark: Boolean,
): DynSvgRgb {
    val lum = dynLuminance(source)
    if (targetDark && lum <= 0.11) return source
    if (!targetDark && lum >= 0.82) return source
    var t = 0.08
    while (t <= 1.0) {
        val mixed = dynMixRgb(source, target, t)
        val mixedLum = dynLuminance(mixed)
        if (targetDark && mixedLum <= 0.07) return mixed
        if (!targetDark && mixedLum >= 0.86) return mixed
        t += 0.06
    }
    return dynMixRgb(source, target, 0.82)
}

internal fun dynEnsureContrast(foregroundHex: String, backgroundHex: String, minRatio: Double): String {
    if (dynContrastRatio(foregroundHex, backgroundHex) >= minRatio) return foregroundHex.uppercase()
    val background = dynParseHex(backgroundHex) ?: return foregroundHex.uppercase()
    val foreground = dynParseHex(foregroundHex) ?: return foregroundHex.uppercase()
    val blackContrast = dynContrastRatio("#000000", dynHex(background))
    val whiteContrast = dynContrastRatio("#FFFFFF", dynHex(background))
    val target = if (blackContrast >= whiteContrast) DynSvgRgb(0, 0, 0) else DynSvgRgb(255, 255, 255)
    val targetHex = dynHex(target)
    val safeRatio = minRatio + DYN_SVG_CONTRAST_MARGIN
    var t = 0.05
    while (t < 1.0) {
        val candidate = dynHex(dynMixRgb(foreground, target, t))
        if (dynContrastRatio(candidate, backgroundHex) >= safeRatio) return candidate
        t += 0.05
    }
    return targetHex
}

internal fun dynNormalizeHex(raw: String?, fallback: String): String =
    dynParseHex(raw)?.let(::dynHex) ?: fallback

internal fun dynParseHex(raw: String?): DynSvgRgb? {
    val clean = raw?.trim().orEmpty()
    if (!DYN_SVG_HEX_REGEX.matches(clean)) return null
    val hex = clean.removePrefix("#")
    val expanded = when (hex.length) {
        3 -> buildString {
            hex.forEach { ch ->
                append(ch)
                append(ch)
            }
        }

        6 -> hex
        else -> return null
    }
    val value = expanded.toIntOrNull(16) ?: return null
    return DynSvgRgb(
        r = (value shr 16) and 0xFF,
        g = (value shr 8) and 0xFF,
        b = value and 0xFF,
    )
}

internal fun dynHex(rgb: DynSvgRgb): String =
    (
        "#" + rgb.r.coerceIn(0, 255).toString(16).padStart(2, '0') +
            rgb.g.coerceIn(0, 255).toString(16).padStart(2, '0') +
            rgb.b.coerceIn(0, 255).toString(16).padStart(2, '0')
        ).uppercase()

internal fun dynMixHex(first: String, second: String, ratio: Double): String {
    val a = dynParseHex(first) ?: DynSvgRgb(0, 0, 0)
    val b = dynParseHex(second) ?: DynSvgRgb(255, 255, 255)
    return dynHex(dynMixRgb(a, b, ratio))
}

internal fun dynLuminance(hex: String): Double =
    dynParseHex(hex)?.let(::dynLuminance) ?: 0.0

internal fun dynContrastRatio(foreground: String, background: String): Double {
    val a = dynLuminance(foreground)
    val b = dynLuminance(background)
    val lighter = max(a, b)
    val darker = min(a, b)
    return (lighter + 0.05) / (darker + 0.05)
}

internal fun dynPickAccessibleText(
    backgroundColor: String,
    preferred: List<String>,
): String {
    val bgLum = dynLuminance(backgroundColor)
    val whiteContrast = dynContrastRatio("#FFFFFF", backgroundColor)
    val blackContrast = dynContrastRatio("#000000", backgroundColor)
    val fallback = if (whiteContrast >= blackContrast) "#FFFFFF" else "#000000"
    preferred.asSequence()
        .map { dynNormalizeHex(it, fallback) }
        .firstOrNull { dynContrastRatio(it, backgroundColor) >= 4.5 }
        ?.let { return it }
    return fallback
}

internal fun dynStripFeatureTokens(raw: String): String =
    raw.replace(DYN_SVG_FEATURE_ID_REGEX, " ")

private fun dynLuminance(rgb: DynSvgRgb): Double {
    fun channel(value: Int): Double {
        val s = value.coerceIn(0, 255) / 255.0
        return if (s <= 0.03928) s / 12.92 else ((s + 0.055) / 1.055).pow(2.4)
    }
    return 0.2126 * channel(rgb.r) + 0.7152 * channel(rgb.g) + 0.0722 * channel(rgb.b)
}

private fun dynContrastRatio(first: DynSvgRgb, second: DynSvgRgb): Double =
    dynContrastRatio(dynHex(first), dynHex(second))

private fun dynSaturation(rgb: DynSvgRgb): Double {
    val maxC = max(rgb.r, max(rgb.g, rgb.b)) / 255.0
    val minC = min(rgb.r, min(rgb.g, rgb.b)) / 255.0
    if (maxC <= 0.0) return 0.0
    return (maxC - minC) / maxC
}

private fun dynMixRgb(first: DynSvgRgb, second: DynSvgRgb, ratio: Double): DynSvgRgb {
    val t = ratio.coerceIn(0.0, 1.0)
    fun blend(a: Int, b: Int): Int = (a + (b - a) * t).roundToInt().coerceIn(0, 255)
    return DynSvgRgb(
        r = blend(first.r, second.r),
        g = blend(first.g, second.g),
        b = blend(first.b, second.b),
    )
}
