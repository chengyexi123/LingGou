package com.linggou.app.core.designsystem

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val DarkColorScheme = darkColorScheme(
    primary = LingGouColors.PrimaryApricot,
    onPrimary = LingGouColors.OnPrimaryInk,
    secondary = LingGouColors.ActivePillFill,
    onSecondary = Color.White,
    background = LingGouColors.PorcelainBase,
    onBackground = LingGouColors.EspressoInk,
    surface = LingGouColors.CardSolid,
    onSurface = LingGouColors.EspressoInk,
    surfaceVariant = LingGouColors.AlmondTile,
    onSurfaceVariant = LingGouColors.WarmTaupe,
    outline = LingGouColors.HairlineInk,
)

private val LingGouTypography = Typography(
    headlineLarge = TextStyle(
        fontSize = 30.sp,
        lineHeight = 36.sp,
        fontWeight = FontWeight.Bold,
        color = LingGouColors.EspressoInk,
    ),
    headlineMedium = TextStyle(
        fontSize = 22.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.Bold,
        color = LingGouColors.EspressoInk,
    ),
    titleLarge = TextStyle(
        fontSize = 18.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.SemiBold,
        color = LingGouColors.EspressoInk,
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.SemiBold,
        color = LingGouColors.EspressoInk,
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Normal,
    ),
    bodySmall = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium,
        color = LingGouColors.WarmTaupe,
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.SemiBold,
        color = LingGouColors.EspressoInk,
    ),
)

@Composable
fun LingGouTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColorScheme,
        typography = LingGouTypography,
        content = content,
    )
}
