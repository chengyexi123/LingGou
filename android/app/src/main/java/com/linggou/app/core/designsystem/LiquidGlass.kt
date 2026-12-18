package com.linggou.app.core.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.RoundedCornerShape
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@Composable
fun LiquidGlassSurface(
    hazeState: HazeState,
    shape: Shape,
    modifier: Modifier = Modifier,
    tintColor: Color = LingGouColors.GlassBackdrop,
    content: @Composable BoxScope.() -> Unit,
) {
    val rimBrush = Brush.verticalGradient(
        listOf(LingGouColors.RimHighlightTop, LingGouColors.RimHighlightBottom),
    )
    Box(
        modifier = modifier
            .shadow(
                elevation = 10.dp,
                shape = shape,
                ambientColor = Color(0x55000000),
                spotColor = Color(0x55000000),
            )
            .clip(shape)
            .hazeEffect(
                state = hazeState,
                style = HazeStyle(
                    backgroundColor = tintColor,
                    tint = HazeTint(tintColor),
                    blurRadius = 22.dp,
                    noiseFactor = 0.02f,
                ),
            )
            .border(width = 0.8.dp, brush = rimBrush, shape = shape),
        content = content,
    )
}

@Composable
fun PorcelainCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 26.dp,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(cornerRadius)
    Surface(
        modifier = modifier
            .shadow(
                elevation = 12.dp,
                shape = shape,
                ambientColor = Color(0x55000000),
                spotColor = Color(0x55000000),
            )
            .border(
                width = 0.75.dp,
                brush = Brush.verticalGradient(
                    listOf(Color(0x26FFFFFF), Color(0x0AFFFFFF)),
                ),
                shape = shape,
            ),
        shape = shape,
        color = LingGouColors.CardSurface,
        contentColor = LingGouColors.EspressoInk,
        content = content,
    )
}

@Composable
fun LiquidGlassCircleButton(
    hazeState: HazeState,
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
) {
    LiquidGlassSurface(
        hazeState = hazeState,
        shape = CircleShape,
        modifier = modifier
            .size(size)
            .stringersTactilePress(pressedScale = 0.90f, onClick = onClick),
    ) {
        Box(modifier = Modifier.fillMaxWidth().height(size), contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = LingGouColors.EspressoInk,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
fun LiquidGlassPillButton(
    hazeState: HazeState,
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    height: Dp = 44.dp,
) {
    LiquidGlassSurface(
        hazeState = hazeState,
        shape = CircleShape,
        modifier = modifier
            .height(height)
            .stringersTactilePress(pressedScale = 0.94f, onClick = onClick),
    ) {
        Row(
            modifier = Modifier.height(height).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = LingGouColors.SunsetApricot,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
            }
            Text(
                text = text,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = LingGouColors.EspressoInk,
            )
        }
    }
}

@Composable
fun LiquidGlassSegmentedBar(
    hazeState: HazeState,
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 42.dp,
) {
    val safeSelected = selectedIndex.coerceIn(0, (options.size - 1).coerceAtLeast(0))
    val reducedMotion = rememberReducedMotion()
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val pillPos = remember { Animatable(safeSelected.toFloat()) }
    var lastHapticIdx by remember { mutableIntStateOf(safeSelected) }
    val latestOnSelect by rememberUpdatedState(onSelect)
    val latestCount by rememberUpdatedState(options.size)

    LaunchedEffect(safeSelected, reducedMotion) {
        lastHapticIdx = safeSelected
        if (reducedMotion) {
            pillPos.snapTo(safeSelected.toFloat())
        } else {
            pillPos.animateTo(safeSelected.toFloat(), StringersMotion.SegmentPillSpring)
        }
    }

    LiquidGlassSurface(
        hazeState = hazeState,
        shape = CircleShape,
        modifier = modifier.height(height),
    ) {
        if (options.isEmpty()) return@LiquidGlassSurface
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(4.dp),
        ) {
            val count = options.size
            val slotWidth = maxWidth / count
            val slotWidthPx = with(LocalDensity.current) { slotWidth.toPx() }.coerceAtLeast(1f)

            // Sliding obsidian pill behind labels (stringers morphing-search-filter-pill k=300, c=25)
            Box(
                modifier = Modifier
                    .width(slotWidth)
                    .fillMaxHeight()
                    .graphicsLayer {
                        val vel = pillPos.velocity
                        val stretch = 1f + (abs(vel) * 0.03f).coerceAtMost(0.16f)
                        translationX = pillPos.value * slotWidthPx
                        scaleX = stretch
                    }
                    .clip(CircleShape)
                    .background(LingGouColors.ActivePillFill)
                    .border(
                        width = 0.7.dp,
                        brush = Brush.verticalGradient(
                            listOf(Color(0x4AFFFFFF), Color(0x10FFFFFF)),
                        ),
                        shape = CircleShape,
                    ),
            )

            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(count, slotWidthPx, reducedMotion) {
                        var animJob: Job? = null
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            var latestIdx = floor(down.position.x / slotWidthPx)
                                .toInt()
                                .coerceIn(0, latestCount - 1)
                                .toFloat()
                            var moved = false

                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Main)
                                val change = event.changes.firstOrNull { it.id == down.id }
                                    ?: event.changes.firstOrNull()
                                if (change == null || change.changedToUpIgnoreConsumed()) {
                                    break
                                }
                                val dx = abs(change.position.x - down.position.x)
                                if (dx > 8f) moved = true
                                if (moved) {
                                    change.consume()
                                    val raw = ((change.position.x / slotWidthPx) - 0.5f)
                                        .coerceIn(-0.08f, (latestCount - 1) + 0.08f)
                                    latestIdx = raw
                                    val crossed = raw.roundToInt().coerceIn(0, latestCount - 1)
                                    if (crossed != lastHapticIdx) {
                                        lastHapticIdx = crossed
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    animJob?.cancel()
                                    animJob = scope.launch {
                                        if (reducedMotion) pillPos.snapTo(raw)
                                        else pillPos.animateTo(raw, StringersMotion.TabLensDragSpring)
                                    }
                                }
                            }

                            val finalIdx = if (moved) {
                                latestIdx.roundToInt().coerceIn(0, latestCount - 1)
                            } else {
                                floor(down.position.x / slotWidthPx).toInt().coerceIn(0, latestCount - 1)
                            }
                            animJob?.cancel()
                            animJob = scope.launch {
                                if (reducedMotion) pillPos.snapTo(finalIdx.toFloat())
                                else pillPos.animateTo(finalIdx.toFloat(), StringersMotion.SegmentPillSpring)
                            }
                            if (finalIdx != lastHapticIdx && moved) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            lastHapticIdx = finalIdx
                            latestOnSelect(finalIdx)
                        }
                    },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                options.forEachIndexed { index, label ->
                    val near = (1f - abs(pillPos.value - index)).coerceIn(0f, 1f)
                    val fg = lerp(LingGouColors.WarmTaupe, Color.White, near)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            fontSize = if (options.size >= 4) 12.sp else 13.sp,
                            fontWeight = if (near > 0.5f) FontWeight.SemiBold else FontWeight.Medium,
                            color = fg,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ApricotPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    enabled: Boolean = true,
) {
    val bgColor = if (enabled) LingGouColors.PrimaryApricot else LingGouColors.AlmondTile
    val fgColor = if (enabled) LingGouColors.OnPrimaryInk else LingGouColors.MutedTaupe
    val rimBrush = Brush.verticalGradient(
        listOf(Color.White.copy(alpha = 0.45f), Color.Transparent),
    )
    Box(
        modifier = modifier
            .height(52.dp)
            .stringersTactilePress(pressedScale = 0.96f, enabled = enabled, onClick = onClick)
            .shadow(
                elevation = 14.dp,
                shape = CircleShape,
                ambientColor = Color(0x66000000),
                spotColor = Color(0x66000000),
            )
            .clip(CircleShape)
            .background(bgColor)
            .border(width = 0.75.dp, brush = rimBrush, shape = CircleShape)
            .padding(horizontal = 22.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = fgColor,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = text,
                color = fgColor,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

data class NavTabItem(
    val route: String,
    val label: String,
    val icon: ImageVector,
)

@Composable
fun LiquidGlassBottomBar(
    hazeState: HazeState,
    tabs: List<NavTabItem>,
    currentRoute: String?,
    onTabClick: (NavTabItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (tabs.isEmpty()) return
    val selectedIndex = tabs.indexOfFirst { it.route == currentRoute }.coerceAtLeast(0)
    val reducedMotion = rememberReducedMotion()
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val lensPos = remember { Animatable(selectedIndex.toFloat()) }
    val lift = remember { Animatable(0f) }
    var lastHapticIdx by remember { mutableIntStateOf(selectedIndex) }
    val latestOnTabClick by rememberUpdatedState(onTabClick)
    val latestTabs by rememberUpdatedState(tabs)

    LaunchedEffect(selectedIndex, reducedMotion) {
        lastHapticIdx = selectedIndex
        if (reducedMotion) {
            lensPos.snapTo(selectedIndex.toFloat())
            lift.snapTo(0f)
        } else {
            launch { lensPos.animateTo(selectedIndex.toFloat(), StringersMotion.TabLensSettleSpring) }
            launch {
                lift.animateTo(0.45f, StringersMotion.TabLensLiftSpring)
                lift.animateTo(0f, StringersMotion.TabLensLiftSpring)
            }
        }
    }

    val outerRim = Brush.verticalGradient(
        listOf(
            Color(0x66FFFFFF),
            Color(0x24FFFFFF),
            Color(0x28FFFFFF),
        ),
    )
    val glassSheen = Brush.verticalGradient(
        colorStops = arrayOf(
            0f to Color(0x1EFFFFFF),
            0.42f to Color.Transparent,
            1f to Color(0x22000000),
        ),
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 18.dp, vertical = 10.dp),
    ) {
        // Dark smoked translucent Liquid Glass capsule matching Apple iOS 26 reference
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(66.dp)
                .shadow(
                    elevation = 18.dp,
                    shape = CircleShape,
                    ambientColor = Color(0x55000000),
                    spotColor = Color(0x66000000),
                )
                .clip(CircleShape)
                .hazeEffect(
                    state = hazeState,
                    style = HazeStyle(
                        backgroundColor = Color(0xC2171B22),
                        tint = HazeTint(Color(0xBA171B22)),
                        blurRadius = 26.dp,
                        noiseFactor = 0.03f,
                    ),
                )
                .background(glassSheen)
                .border(width = 1.dp, brush = outerRim, shape = CircleShape),
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(4.dp),
            ) {
                val count = tabs.size
                val slotWidth = maxWidth / count
                val density = LocalDensity.current
                val slotWidthPx = with(density) { slotWidth.toPx() }.coerceAtLeast(1f)
                val liftOffsetPx = with(density) { 1.5.dp.toPx() }

                // Luminous frosted sliding lens pill (ported from stringers liquid-glass-floating-tabbar.swift)
                Box(
                    modifier = Modifier
                        .width(slotWidth)
                        .fillMaxHeight()
                        .graphicsLayer {
                            val vel = lensPos.velocity
                            val lf = lift.value.coerceIn(0f, 1.15f)
                            val stretchX = 1f + (abs(vel) * 0.045f).coerceAtMost(0.28f)
                            val squashY = 1f - (abs(vel) * 0.012f).coerceAtMost(0.10f)
                            translationX = lensPos.value * slotWidthPx
                            translationY = -liftOffsetPx * lf
                            scaleX = (1f + 0.06f * lf) * stretchX
                            scaleY = (1f + 0.08f * lf) * squashY
                        }
                        .clip(CircleShape)
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.White.copy(alpha = 0.25f + 0.08f * lift.value),
                                    Color.White.copy(alpha = 0.14f + 0.05f * lift.value),
                                    Color.White.copy(alpha = 0.10f),
                                ),
                            ),
                        )
                        .border(
                            width = 0.9.dp,
                            brush = Brush.verticalGradient(
                                listOf(
                                    Color.White.copy(alpha = 0.52f + 0.16f * lift.value),
                                    Color.White.copy(alpha = 0.16f),
                                    Color.White.copy(alpha = 0.30f),
                                ),
                            ),
                            shape = CircleShape,
                        ),
                )

                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(count, slotWidthPx, reducedMotion) {
                            var lensJob: Job? = null
                            var liftJob: Job? = null
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val downTab = floor(down.position.x / slotWidthPx)
                                    .toInt()
                                    .coerceIn(0, latestTabs.lastIndex)
                                var latestIdx = downTab.toFloat()
                                var moved = false

                                if (!reducedMotion) {
                                    liftJob?.cancel()
                                    liftJob = scope.launch {
                                        lift.animateTo(1f, StringersMotion.TabLensLiftSpring)
                                    }
                                    lensJob?.cancel()
                                    lensJob = scope.launch {
                                        lensPos.animateTo(latestIdx, StringersMotion.TabLensDragSpring)
                                    }
                                }

                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Main)
                                    val change = event.changes.firstOrNull { it.id == down.id }
                                        ?: event.changes.firstOrNull()
                                    if (change == null || change.changedToUpIgnoreConsumed()) {
                                        break
                                    }
                                    val dx = abs(change.position.x - down.position.x)
                                    if (dx > 8f) moved = true
                                    if (moved) {
                                        change.consume()
                                        val raw = ((change.position.x / slotWidthPx) - 0.5f)
                                            .coerceIn(-0.12f, (latestTabs.size - 1) + 0.12f)
                                        latestIdx = raw
                                        val crossed = raw.roundToInt().coerceIn(0, latestTabs.lastIndex)
                                        if (crossed != lastHapticIdx) {
                                            lastHapticIdx = crossed
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                        lensJob?.cancel()
                                        lensJob = scope.launch {
                                            if (reducedMotion) lensPos.snapTo(raw)
                                            else lensPos.animateTo(raw, StringersMotion.TabLensDragSpring)
                                        }
                                    }
                                }

                                val targetIdx = if (moved) {
                                    latestIdx.roundToInt().coerceIn(0, latestTabs.lastIndex)
                                } else {
                                    downTab
                                }
                                liftJob?.cancel()
                                lensJob?.cancel()
                                if (reducedMotion) {
                                    scope.launch {
                                        lift.snapTo(0f)
                                        lensPos.snapTo(targetIdx.toFloat())
                                    }
                                } else {
                                    liftJob = scope.launch {
                                        lift.animateTo(0f, StringersMotion.TabLensLiftSpring)
                                    }
                                    lensJob = scope.launch {
                                        lensPos.animateTo(targetIdx.toFloat(), StringersMotion.TabLensSettleSpring)
                                    }
                                }
                                lastHapticIdx = targetIdx
                                latestTabs.getOrNull(targetIdx)?.let { latestOnTabClick(it) }
                            }
                        },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    tabs.forEachIndexed { index, tab ->
                        val near = (1f - abs(lensPos.value - index)).coerceIn(0f, 1f)
                        val tint = lerp(Color(0x94FFFFFF), Color.White, near)
                        val lf = lift.value.coerceIn(0f, 1f)
                        val itemScale = 1f + 0.06f * near + 0.03f * near * lf
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .graphicsLayer {
                                    scaleX = itemScale
                                    scaleY = itemScale
                                },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.label,
                                tint = tint,
                                modifier = Modifier.size(22.dp),
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = tab.label,
                                fontSize = 11.sp,
                                fontWeight = if (near > 0.5f) FontWeight.SemiBold else FontWeight.Medium,
                                color = tint,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}
