package com.linggou.app.core.designsystem

import android.provider.Settings
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset

/**
 * Spring physics presets ported from stringers.io/motion:
 * - liquid-glass-floating-tabbar.swift (sel k=230/420, lift k=340, plusPress k=520)
 * - morphing-search-filter-pill.swift (sel k=300)
 * Damping ratio zeta = c / (2 * sqrt(k)).
 */
object StringersMotion {
    val TabLensSettleSpring = spring<Float>(
        dampingRatio = 0.725f,
        stiffness = 230f,
    )

    val TabLensDragSpring = spring<Float>(
        dampingRatio = 0.732f,
        stiffness = 420f,
    )

    val TabLensLiftSpring = spring<Float>(
        dampingRatio = 0.732f,
        stiffness = 340f,
    )

    val SegmentPillSpring = spring<Float>(
        dampingRatio = 0.722f,
        stiffness = 300f,
    )

    val TactilePressSpring = spring<Float>(
        dampingRatio = 0.65f,
        stiffness = 520f,
    )

    val PageSlideSpringIntOffset = spring<IntOffset>(
        dampingRatio = 0.82f,
        stiffness = 280f,
    )

    val PageSlideSpringFloat = spring<Float>(
        dampingRatio = 0.82f,
        stiffness = 280f,
    )

    val ContentSizeSpring = spring<androidx.compose.ui.unit.IntSize>(
        dampingRatio = 0.80f,
        stiffness = 320f,
    )
}

@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ) == 0f
        }.getOrDefault(false)
    }
}

fun Modifier.stringersTactilePress(
    pressedScale: Float = 0.95f,
    enabled: Boolean = true,
    onClick: () -> Unit,
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val reduced = rememberReducedMotion()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) pressedScale else 1f,
        animationSpec = if (reduced) snap() else StringersMotion.TactilePressSpring,
        label = "tactileScale",
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled,
            onClick = onClick,
        )
}
