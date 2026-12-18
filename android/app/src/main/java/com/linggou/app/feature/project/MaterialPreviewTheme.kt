package com.linggou.app.feature.project

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

internal fun materialTonalContainer(
    palette: ResolvedPreviewPalette,
    darkTheme: Boolean,
    strength: Float = if (darkTheme) 0.30f else 0.14f,
): Color = lerp(palette.surface, palette.accent, strength)

internal fun materialPreviewColorScheme(
    palette: ResolvedPreviewPalette,
    darkTheme: Boolean,
): ColorScheme {
    val container = materialTonalContainer(palette, darkTheme)
    val softContainer = lerp(palette.surface, palette.accent, if (darkTheme) 0.22f else 0.08f)
    val errorContainer = lerp(palette.surface, palette.error, if (darkTheme) 0.30f else 0.12f)
    val inverseSurface = if (darkTheme) lerp(palette.surface, Color.White, 0.82f) else palette.ink
    val inverseOnSurface = if (darkTheme) palette.bg else palette.surface

    return if (darkTheme) {
        darkColorScheme(
            primary = palette.accent,
            onPrimary = palette.onAccent,
            primaryContainer = container,
            onPrimaryContainer = palette.ink,
            secondary = palette.accent,
            onSecondary = palette.onAccent,
            secondaryContainer = container,
            onSecondaryContainer = palette.accent,
            tertiary = palette.success,
            onTertiary = palette.onAccent,
            background = palette.bg,
            onBackground = palette.ink,
            surface = palette.surface,
            onSurface = palette.ink,
            surfaceVariant = palette.surfaceAlt,
            onSurfaceVariant = palette.secondary,
            surfaceContainerLowest = palette.surface,
            surfaceContainerLow = palette.surface,
            surfaceContainer = palette.bg,
            surfaceContainerHigh = softContainer,
            surfaceContainerHighest = palette.surfaceAlt,
            inverseSurface = inverseSurface,
            inverseOnSurface = inverseOnSurface,
            outline = palette.muted,
            outlineVariant = palette.border,
            error = palette.error,
            onError = Color.White,
            errorContainer = errorContainer,
            onErrorContainer = palette.ink,
        )
    } else {
        lightColorScheme(
            primary = palette.accent,
            onPrimary = palette.onAccent,
            primaryContainer = container,
            onPrimaryContainer = palette.ink,
            secondary = palette.accent,
            onSecondary = palette.onAccent,
            secondaryContainer = container,
            onSecondaryContainer = palette.accent,
            tertiary = palette.success,
            onTertiary = palette.onAccent,
            background = palette.bg,
            onBackground = palette.ink,
            surface = palette.surface,
            onSurface = palette.ink,
            surfaceVariant = palette.surfaceAlt,
            onSurfaceVariant = palette.secondary,
            surfaceContainerLowest = palette.surface,
            surfaceContainerLow = palette.surface,
            surfaceContainer = palette.bg,
            surfaceContainerHigh = softContainer,
            surfaceContainerHighest = palette.surfaceAlt,
            inverseSurface = inverseSurface,
            inverseOnSurface = inverseOnSurface,
            outline = palette.muted,
            outlineVariant = palette.border,
            error = palette.error,
            onError = Color.White,
            errorContainer = errorContainer,
            onErrorContainer = palette.ink,
        )
    }
}

internal val MaterialPreviewTypography = Typography(
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 30.sp,
        lineHeight = 36.sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 11.5.sp,
        lineHeight = 16.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.5.sp,
        lineHeight = 16.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 10.5.sp,
        lineHeight = 14.sp,
    ),
)

@Composable
internal fun MaterialPreviewTheme(
    palette: ResolvedPreviewPalette,
    darkTheme: Boolean,
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = materialPreviewColorScheme(palette, darkTheme),
        typography = MaterialPreviewTypography,
        content = content,
    )
}
