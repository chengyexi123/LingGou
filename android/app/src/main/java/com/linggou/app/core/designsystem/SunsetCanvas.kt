package com.linggou.app.core.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource

@Composable
fun SunsetCanvas(
    hazeState: HazeState,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(LingGouColors.PorcelainBase)
            .hazeSource(state = hazeState),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Air-ice upper ambient point
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        LingGouColors.SunsetGlowLight.copy(alpha = 0.65f),
                        Color.Transparent,
                    ),
                    center = Offset(w * 0.25f, h * 0.12f),
                    radius = w * 0.9f,
                ),
                center = Offset(w * 0.25f, h * 0.12f),
                radius = w * 0.9f,
            )

            // Air-silver warm neutral counterbalance
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        LingGouColors.SunsetGlowMid.copy(alpha = 0.55f),
                        Color.Transparent,
                    ),
                    center = Offset(w * 0.88f, h * 0.45f),
                    radius = w * 0.75f,
                ),
                center = Offset(w * 0.88f, h * 0.45f),
                radius = w * 0.75f,
            )

            // Faint air-mint bottom horizon glow behind floating Liquid Glass tab bar
            drawRect(
                brush = Brush.verticalGradient(
                    0.0f to Color.Transparent,
                    0.72f to Color.Transparent,
                    0.88f to LingGouColors.SunsetGlowLight.copy(alpha = 0.40f),
                    1.0f to LingGouColors.SunsetGlowDeep.copy(alpha = 0.55f),
                ),
            )
        }
        content()
    }
}
