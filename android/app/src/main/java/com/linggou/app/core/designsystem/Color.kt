package com.linggou.app.core.designsystem

import androidx.compose.ui.graphics.Color

object LingGouColors {
    // Dark Obsidian Liquid Glass ("黑底白字 · 极简曜石") matching media_1797172391714_ed883c64.jpg
    val PorcelainBase = Color(0xFF0E1013)    // deep obsidian canvas
    val SunsetGlowLight = Color(0xFF182824)  // subtle dark jade-graphite mist
    val SunsetGlowMid = Color(0xFF161C24)    // cool slate counterbalance
    val SunsetGlowDeep = Color(0xFF13221E)   // faint bottom horizon glow

    val CardSurface = Color(0xEB171A20)      // 92% dark obsidian card
    val CardSolid = Color(0xFF171A20)
    val AlmondTile = Color(0xFF20242C)       // recessed slate tile
    val RimHighlightTop = Color(0x2EFFFFFF)  // 18% top glass specular rim
    val RimHighlightBottom = Color(0x0DFFFFFF) // 5% bottom hairline

    val EspressoInk = Color(0xFFF3F5F8)      // crisp white primary text
    val WarmTaupe = Color(0xFF969CA8)        // cool silver secondary text
    val MutedTaupe = Color(0xFF676D79)       // muted slate tertiary text
    val HairlineInk = Color(0x1CFFFFFF)      // 11% white hairline border

    val SunsetApricot = Color(0xFFF3F5F8)    // crisp white monochrome accent
    val PrimaryApricot = Color(0xFFF3F5F8)   // high-contrast white CTA fill
    val OnPrimaryInk = Color(0xFF0E1013)     // dark ink on white primary CTA
    val ActivePillFill = Color(0xFF323741)   // elevated frosted graphite active pill
    val ChipUnselectedBg = Color(0xFF1A1E25) // dark unselected chip fill
    val ApricotWash = Color(0x22FFFFFF)      // subtle 13% frosted white glass wash
    val CoralOrbStart = Color(0xFFF3F5F8)
    val CoralOrbEnd = Color(0xFF969CA8)

    val JadeSignal = Color(0xFF2ED39A)       // <=2% luminous jade status signal
    val JadeWash = Color(0x261A9E6F)         // translucent emerald badge wash
    val DangerSignal = Color(0xFFF87171)     // error feedback

    val GlassBackdrop = Color(0xB81A1E25)    // dark smoked glass buttons & track
    val GlassBorder = Color(0x2EFFFFFF)
}

fun parseHexColor(hex: String, fallback: Color = LingGouColors.SunsetApricot): Color {
    return try {
        val clean = hex.trim().removePrefix("#")
        val parsed = when (clean.length) {
            6 -> 0xFF000000L or clean.toLong(16)
            8 -> clean.toLong(16)
            else -> return fallback
        }
        Color(parsed)
    } catch (_: Exception) {
        fallback
    }
}
