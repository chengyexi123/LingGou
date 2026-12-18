package com.linggou.app.core.designsystem

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp as lerpColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin

private val GoogleRed = Color(0xFFEA4335)
private val GoogleYellow = Color(0xFFFBBC05)
private val GoogleGreen = Color(0xFF34A853)
private val GoogleBlue = Color(0xFF4285F4)

private object LaunchCurtainTimings {
    // Frame 0 inherits the identical 'S' from the system splash (0ms blank screen).
    // Brief luminous halo bloom (0..120ms) bridges immediately into the silk-ribbon morph.
    const val PHASE_HALO_BLOOM_END_MS = 120f

    // Phase 2: Decoupled silk-ribbon morph (uncurls first, then glides smoothly to full height)
    const val PHASE_UNCURL_START_MS = 40f
    const val PHASE_UNCURL_END_MS = 440f
    const val PHASE_STRETCH_START_MS = 110f
    const val PHASE_STRETCH_END_MS = 590f

    // Phase 3: Google Emphasized silky curtain glide into the live app (overlaps final 20ms of stretch)
    const val PHASE_CURTAIN_START_MS = 570f
    const val TOTAL_DURATION_MS = 1120
    const val TOUCH_RELEASE_THRESHOLD = 0.78f
    const val MAX_FRAME_DELTA_MS = 24f

    // Classic Google/Material fluid S-curves: gentle acceleration + long velvety deceleration
    val HaloEasing = CubicBezierEasing(0.22f, 0.0f, 0.08f, 1.0f)
    val UncurlEasing = CubicBezierEasing(0.42f, 0.0f, 0.18f, 1.0f)
    val StretchEasing = CubicBezierEasing(0.38f, 0.0f, 0.10f, 1.0f)
    val CurtainEasing = CubicBezierEasing(0.34f, 0.0f, 0.08f, 1.0f)
}

private data class CubicSegment(
    val p0: Offset,
    val c1: Offset,
    val c2: Offset,
    val p3: Offset,
)

private data class IntroFrameState(
    val haloBloom: Float,
    val uncurlProgress: Float,
    val stretchProgress: Float,
    val revealProgress: Float,
)

private data class CurtainGeometry(
    val leftEdgeX: Float,
    val rightEdgeX: Float,
    val bowPx: Float,
    val exitMargin: Float,
    val halfWidth: Float,
)

private fun normalizedWindow(elapsedMs: Float, startMs: Float, endMs: Float): Float {
    if (endMs <= startMs) return 1f
    return ((elapsedMs - startMs) / (endMs - startMs)).coerceIn(0f, 1f)
}

private fun computeRevealProgress(elapsedMs: Float): Float {
    val raw = normalizedWindow(
        elapsedMs = elapsedMs,
        startMs = LaunchCurtainTimings.PHASE_CURTAIN_START_MS,
        endMs = LaunchCurtainTimings.TOTAL_DURATION_MS.toFloat(),
    )
    return LaunchCurtainTimings.CurtainEasing.transform(raw)
}

private fun computeIntroFrameState(elapsedMs: Float): IntroFrameState {
    val haloRaw = normalizedWindow(elapsedMs, 0f, LaunchCurtainTimings.PHASE_HALO_BLOOM_END_MS)
    val uncurlRaw = normalizedWindow(
        elapsedMs,
        LaunchCurtainTimings.PHASE_UNCURL_START_MS,
        LaunchCurtainTimings.PHASE_UNCURL_END_MS,
    )
    val stretchRaw = normalizedWindow(
        elapsedMs,
        LaunchCurtainTimings.PHASE_STRETCH_START_MS,
        LaunchCurtainTimings.PHASE_STRETCH_END_MS,
    )

    return IntroFrameState(
        haloBloom = LaunchCurtainTimings.HaloEasing.transform(haloRaw),
        uncurlProgress = LaunchCurtainTimings.UncurlEasing.transform(uncurlRaw),
        stretchProgress = LaunchCurtainTimings.StretchEasing.transform(stretchRaw),
        revealProgress = computeRevealProgress(elapsedMs),
    )
}

/**
 * Full-screen Google-inspired launch intro overlay:
 * 1. Sculpted geometric 'S' draws in at center (0ms..280ms, brief hold to 350ms).
 * 2. 'S' smoothly morphs via 4-segment cubic Bezier control-point interpolation into a
 *    full-height central vertical light beam (350ms..700ms).
 * 3. The beam cleaves open like obsidian curtains sweeping left & right to reveal the live app
 *    (680ms..1100ms).
 */
@Composable
fun LaunchCurtainIntroOverlay(
    onRevealProgressChanged: (Float) -> Unit,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val reducedMotion = rememberReducedMotion()
    val currentOnRevealChanged by rememberUpdatedState(onRevealProgressChanged)
    val currentOnFinished by rememberUpdatedState(onFinished)

    if (reducedMotion) {
        LaunchedEffect(Unit) {
            currentOnRevealChanged(1f)
            currentOnFinished()
        }
        return
    }

    val elapsedMsState = remember { mutableFloatStateOf(0f) }
    var consumeTouches by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        // Hold the exact system-splash 'S' across the first 2 cold-start frames so heavy initial
        // layout/shader compilation never eats the S-to-vertical-line morph.
        withFrameNanos { }
        withFrameNanos { }

        val totalMs = LaunchCurtainTimings.TOTAL_DURATION_MS.toFloat()
        var currentMs = 0f
        var lastFrameNanos = withFrameNanos { it }

        while (currentMs < totalMs) {
            val nowNanos = withFrameNanos { it }
            val rawDeltaMs = (nowNanos - lastFrameNanos) / 1_000_000f
            lastFrameNanos = nowNanos
            // Clamp per-frame delta so even a GC or shader stall can never skip the morph phase
            val dtMs = rawDeltaMs.coerceIn(0f, LaunchCurtainTimings.MAX_FRAME_DELTA_MS)
            currentMs = (currentMs + dtMs).coerceAtMost(totalMs)
            elapsedMsState.floatValue = currentMs

            val reveal = computeRevealProgress(currentMs)
            currentOnRevealChanged(reveal)
            if (reveal >= LaunchCurtainTimings.TOUCH_RELEASE_THRESHOLD && consumeTouches) {
                consumeTouches = false
            }
        }
        currentOnRevealChanged(1f)
        currentOnFinished()
    }

    val touchModifier = if (consumeTouches) {
        Modifier.pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent()
                    event.changes.forEach { it.consume() }
                }
            }
        }
    } else {
        Modifier
    }

    LaunchCurtainIntroCanvas(
        elapsedMs = { elapsedMsState.floatValue },
        modifier = modifier
            .fillMaxSize()
            .then(touchModifier),
    )
}

@Composable
internal fun LaunchCurtainIntroCanvas(
    elapsedMs: () -> Float,
    modifier: Modifier = Modifier,
) {
    val morphedPath = remember { Path() }
    val leftCurtainPath = remember { Path() }
    val rightCurtainPath = remember { Path() }
    val leftRimPath = remember { Path() }
    val rightRimPath = remember { Path() }

    Canvas(modifier = modifier.fillMaxSize()) {
        if (size.width <= 0f || size.height <= 0f) return@Canvas

        val frame = computeIntroFrameState(elapsedMs())
        drawCurtainPanels(
            revealProgress = frame.revealProgress,
            leftCurtainPath = leftCurtainPath,
            rightCurtainPath = rightCurtainPath,
            leftRimPath = leftRimPath,
            rightRimPath = rightRimPath,
        )
        drawMorphedSBeam(
            frame = frame,
            morphedPath = morphedPath,
        )
    }
}

/**
 * 4-segment G1-continuous geometric 'S' with strictly monotonic Y anchors
 * (top-right -> upper-left flank -> center spine -> lower-right flank -> bottom-left)
 * so Bezier control-point morphing into a vertical line unwinds smoothly without kinks.
 */
private fun buildSLetterSegments(
    center: Offset,
    rx: Float,
    ry: Float,
): List<CubicSegment> {
    fun pt(nx: Float, ny: Float) = Offset(center.x + nx * rx, center.y + ny * ry)

    val p0 = pt(0.74f, -0.78f)
    val p1 = pt(-0.84f, -0.50f)
    val p2 = pt(0.00f, 0.00f)
    val p3 = pt(0.88f, 0.50f)
    val p4 = pt(-0.78f, 0.78f)

    return listOf(
        CubicSegment(p0 = p0, c1 = pt(0.44f, -1.10f), c2 = pt(-0.84f, -1.04f), p3 = p1),
        CubicSegment(p0 = p1, c1 = pt(-0.84f, -0.18f), c2 = pt(-0.42f, -0.15f), p3 = p2),
        CubicSegment(p0 = p2, c1 = pt(0.42f, 0.15f), c2 = pt(0.88f, 0.18f), p3 = p3),
        CubicSegment(p0 = p3, c1 = pt(0.88f, 1.05f), c2 = pt(-0.48f, 1.10f), p3 = p4),
    )
}

private fun buildVerticalLineSegments(
    centerX: Float,
    height: Float,
): List<CubicSegment> {
    val quarter = height * 0.25f
    return List(4) { index ->
        val yStart = quarter * index
        val yEnd = quarter * (index + 1)
        CubicSegment(
            p0 = Offset(centerX, yStart),
            c1 = Offset(centerX, lerp(yStart, yEnd, 1f / 3f)),
            c2 = Offset(centerX, lerp(yStart, yEnd, 2f / 3f)),
            p3 = Offset(centerX, yEnd),
        )
    }
}

private fun lerpOffsetSeparate(
    start: Offset,
    stop: Offset,
    xFraction: Float,
    yFraction: Float,
): Offset = Offset(
    x = lerp(start.x, stop.x, xFraction),
    y = lerp(start.y, stop.y, yFraction),
)

private fun populateMorphedPath(
    target: Path,
    from: List<CubicSegment>,
    to: List<CubicSegment>,
    xProgress: Float,
    yProgress: Float,
) {
    target.reset()
    val firstStart = lerpOffsetSeparate(from[0].p0, to[0].p0, xProgress, yProgress)
    target.moveTo(firstStart.x, firstStart.y)
    for (i in from.indices) {
        val c1 = lerpOffsetSeparate(from[i].c1, to[i].c1, xProgress, yProgress)
        val c2 = lerpOffsetSeparate(from[i].c2, to[i].c2, xProgress, yProgress)
        val p3 = lerpOffsetSeparate(from[i].p3, to[i].p3, xProgress, yProgress)
        target.cubicTo(c1.x, c1.y, c2.x, c2.y, p3.x, p3.y)
    }
}

private fun DrawScope.drawObsidianAtmosphere() {
    val w = size.width
    val h = size.height
    drawRect(color = LingGouColors.PorcelainBase)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                LingGouColors.SunsetGlowLight.copy(alpha = 0.42f),
                Color.Transparent,
            ),
            center = Offset(w * 0.28f, h * 0.16f),
            radius = w * 0.85f,
        ),
        center = Offset(w * 0.28f, h * 0.16f),
        radius = w * 0.85f,
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                LingGouColors.SunsetGlowMid.copy(alpha = 0.36f),
                Color.Transparent,
            ),
            center = Offset(w * 0.82f, h * 0.56f),
            radius = w * 0.72f,
        ),
        center = Offset(w * 0.82f, h * 0.56f),
        radius = w * 0.72f,
    )
}

private fun DrawScope.drawCurtainPanels(
    revealProgress: Float,
    leftCurtainPath: Path,
    rightCurtainPath: Path,
    leftRimPath: Path,
    rightRimPath: Path,
) {
    if (revealProgress <= 0f) {
        drawObsidianAtmosphere()
        return
    }
    if (revealProgress >= 1f) return

    val halfW = size.width * 0.5f
    val exitMargin = 28.dp.toPx()
    val geometry = CurtainGeometry(
        leftEdgeX = lerp(halfW, -exitMargin, revealProgress),
        rightEdgeX = lerp(halfW, size.width + exitMargin, revealProgress),
        bowPx = sin(revealProgress * PI).toFloat() * 10.dp.toPx(),
        exitMargin = exitMargin,
        halfWidth = halfW,
    )

    // Subtle receding dark veil across the revealed viewport for smooth depth transition
    val veilAlpha = (1f - revealProgress).pow(1.4f) * 0.22f
    if (veilAlpha > 0.005f) {
        drawRect(color = Color.Black.copy(alpha = veilAlpha))
    }

    populateCurtainBodyPaths(geometry, leftCurtainPath, rightCurtainPath)
    drawCurtainSeamShadows(geometry, revealProgress)
    drawCurtainSurfaces(geometry, revealProgress, leftCurtainPath, rightCurtainPath)
    drawCurtainLuminousRims(geometry, revealProgress, leftRimPath, rightRimPath)
}

private fun DrawScope.populateCurtainBodyPaths(
    geometry: CurtainGeometry,
    leftCurtainPath: Path,
    rightCurtainPath: Path,
) {
    val h = size.height
    leftCurtainPath.reset()
    leftCurtainPath.moveTo(-geometry.exitMargin, 0f)
    leftCurtainPath.lineTo(geometry.leftEdgeX, 0f)
    leftCurtainPath.quadraticTo(geometry.leftEdgeX - geometry.bowPx, h * 0.5f, geometry.leftEdgeX, h)
    leftCurtainPath.lineTo(-geometry.exitMargin, h)
    leftCurtainPath.close()

    rightCurtainPath.reset()
    rightCurtainPath.moveTo(size.width + geometry.exitMargin, 0f)
    rightCurtainPath.lineTo(geometry.rightEdgeX, 0f)
    rightCurtainPath.quadraticTo(geometry.rightEdgeX + geometry.bowPx, h * 0.5f, geometry.rightEdgeX, h)
    rightCurtainPath.lineTo(size.width + geometry.exitMargin, h)
    rightCurtainPath.close()
}

private fun DrawScope.drawCurtainSeamShadows(
    geometry: CurtainGeometry,
    revealProgress: Float,
) {
    val shadowWidth = 32.dp.toPx()
    val shadowAlpha = (1f - revealProgress).pow(1.2f) * 0.48f
    if (shadowAlpha <= 0.005f) return

    val h = size.height
    val leftStart = geometry.leftEdgeX - geometry.bowPx * 0.4f
    drawRect(
        brush = Brush.horizontalGradient(
            colors = listOf(Color.Black.copy(alpha = shadowAlpha), Color.Transparent),
            startX = leftStart,
            endX = geometry.leftEdgeX + shadowWidth,
        ),
        topLeft = Offset(leftStart, 0f),
        size = Size(shadowWidth + geometry.bowPx * 0.4f, h),
    )

    val rightStart = geometry.rightEdgeX - shadowWidth
    drawRect(
        brush = Brush.horizontalGradient(
            colors = listOf(Color.Transparent, Color.Black.copy(alpha = shadowAlpha)),
            startX = rightStart,
            endX = geometry.rightEdgeX + geometry.bowPx * 0.4f,
        ),
        topLeft = Offset(rightStart, 0f),
        size = Size(shadowWidth + geometry.bowPx * 0.4f, h),
    )
}

private fun DrawScope.drawCurtainSurfaces(
    geometry: CurtainGeometry,
    revealProgress: Float,
    leftCurtainPath: Path,
    rightCurtainPath: Path,
) {
    val h = size.height
    val innerFadeWidth = 44.dp.toPx()
    val edgeMist = LingGouColors.SunsetGlowLight.copy(alpha = 0.22f * (1f - revealProgress))
    val leftShift = geometry.leftEdgeX - geometry.halfWidth
    val rightShift = geometry.rightEdgeX - geometry.halfWidth

    clipPath(leftCurtainPath) {
        drawRect(color = LingGouColors.PorcelainBase)
        translate(left = leftShift) { drawObsidianAtmosphere() }
        drawRect(
            brush = Brush.horizontalGradient(
                colors = listOf(Color.Transparent, edgeMist),
                startX = geometry.leftEdgeX - innerFadeWidth,
                endX = geometry.leftEdgeX,
            ),
            topLeft = Offset(geometry.leftEdgeX - innerFadeWidth, 0f),
            size = Size(innerFadeWidth, h),
        )
    }

    clipPath(rightCurtainPath) {
        drawRect(color = LingGouColors.PorcelainBase)
        translate(left = rightShift) { drawObsidianAtmosphere() }
        drawRect(
            brush = Brush.horizontalGradient(
                colors = listOf(edgeMist, Color.Transparent),
                startX = geometry.rightEdgeX,
                endX = geometry.rightEdgeX + innerFadeWidth,
            ),
            topLeft = Offset(geometry.rightEdgeX, 0f),
            size = Size(innerFadeWidth, h),
        )
    }
}

private fun DrawScope.drawCurtainLuminousRims(
    geometry: CurtainGeometry,
    revealProgress: Float,
    leftRimPath: Path,
    rightRimPath: Path,
) {
    val edgeRampIn = (revealProgress / 0.08f).coerceIn(0f, 1f)
    val edgeRampOut = (1f - ((revealProgress - 0.08f) / 0.88f).coerceIn(0f, 1f)).pow(1.25f)
    val edgeAlpha = edgeRampIn * edgeRampOut
    if (edgeAlpha <= 0.005f) return

    val h = size.height
    leftRimPath.reset()
    leftRimPath.moveTo(geometry.leftEdgeX, 0f)
    leftRimPath.quadraticTo(geometry.leftEdgeX - geometry.bowPx, h * 0.5f, geometry.leftEdgeX, h)

    rightRimPath.reset()
    rightRimPath.moveTo(geometry.rightEdgeX, 0f)
    rightRimPath.quadraticTo(geometry.rightEdgeX + geometry.bowPx, h * 0.5f, geometry.rightEdgeX, h)

    val haloStroke = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round)
    val coreStroke = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
    val haloColor = LingGouColors.EspressoInk.copy(alpha = edgeAlpha * 0.16f)
    val coreColor = LingGouColors.EspressoInk.copy(alpha = edgeAlpha * 0.85f)

    drawPath(path = leftRimPath, color = haloColor, style = haloStroke)
    drawPath(path = rightRimPath, color = haloColor, style = haloStroke)
    drawPath(path = leftRimPath, color = coreColor, style = coreStroke)
    drawPath(path = rightRimPath, color = coreColor, style = coreStroke)
}

private fun DrawScope.drawMorphedSBeam(
    frame: IntroFrameState,
    morphedPath: Path,
) {
    val splitFade = 1f - (frame.revealProgress / 0.12f).coerceIn(0f, 1f)
    val beamAlpha = splitFade
    if (beamAlpha <= 0.005f) return

    val minDim = minOf(size.width, size.height)
    // Exact 108.dp match with drawable/ic_splash_s.xml (ry = 54.dp, rx = 36.72.dp, stroke = 9.dp)
    val glyphHeight = minOf(108.dp.toPx(), minDim * 0.30f)
    val ry = glyphHeight * 0.5f
    val rx = ry * 0.68f

    val sSegments = buildSLetterSegments(center = center, rx = rx, ry = ry)
    val lineSegments = buildVerticalLineSegments(centerX = center.x, height = size.height)
    populateMorphedPath(
        target = morphedPath,
        from = sSegments,
        to = lineSegments,
        xProgress = frame.uncurlProgress,
        yProgress = frame.stretchProgress,
    )

    val strokeWidthPx = lerp(9.dp.toPx(), 2.dp.toPx(), frame.stretchProgress)
    val tensionBoost = ((frame.stretchProgress - 0.50f) / 0.50f).coerceIn(0f, 1f)

    // Smoothly crystallize Google 4-color S into a luminous white beam as it stretches to full height
    val whiteMix = ((frame.stretchProgress - 0.25f) / 0.70f).coerceIn(0f, 1f) * 0.88f
    val cRed = lerpColor(GoogleRed, LingGouColors.EspressoInk, whiteMix)
    val cYellow = lerpColor(GoogleYellow, LingGouColors.EspressoInk, whiteMix)
    val cGreen = lerpColor(GoogleGreen, LingGouColors.EspressoInk, whiteMix)
    val cBlue = lerpColor(GoogleBlue, LingGouColors.EspressoInk, whiteMix)

    val gradientStartY = lerp(center.y - ry * 1.15f, 0f, frame.stretchProgress)
    val gradientEndY = lerp(center.y + ry * 1.15f, size.height, frame.stretchProgress)

    // Soft ambient halo blooms gently after seamless splash handoff, intensifying before curtains split
    val outerGlowWidth = strokeWidthPx * lerp(2.4f, 6.2f, tensionBoost)
    val outerGlowAlpha = beamAlpha * frame.haloBloom * lerp(0.16f, 0.24f, tensionBoost)
    if (outerGlowAlpha > 0.005f) {
        val glowBrush = Brush.verticalGradient(
            colorStops = arrayOf(
                0.00f to cRed.copy(alpha = outerGlowAlpha),
                0.34f to cYellow.copy(alpha = outerGlowAlpha),
                0.67f to cGreen.copy(alpha = outerGlowAlpha),
                1.00f to cBlue.copy(alpha = outerGlowAlpha),
            ),
            startY = gradientStartY,
            endY = gradientEndY,
        )
        drawPath(
            path = morphedPath,
            brush = glowBrush,
            style = Stroke(
                width = outerGlowWidth,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )
    }

    // Primary crisp geometric Google-gradient S -> luminous center seam
    val coreBrush = Brush.verticalGradient(
        colorStops = arrayOf(
            0.00f to cRed.copy(alpha = beamAlpha),
            0.34f to cYellow.copy(alpha = beamAlpha),
            0.67f to cGreen.copy(alpha = beamAlpha),
            1.00f to cBlue.copy(alpha = beamAlpha),
        ),
        startY = gradientStartY,
        endY = gradientEndY,
    )
    drawPath(
        path = morphedPath,
        brush = coreBrush,
        style = Stroke(
            width = strokeWidthPx,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
        ),
    )
}

@Preview(name = "1. S Glyph Instant", showBackground = true, backgroundColor = 0xFF0E1013)
@Composable
private fun LaunchCurtainPreviewSGlyph() {
    LaunchCurtainIntroCanvas(elapsedMs = { 80f })
}

@Preview(name = "2. Vertical Center Beam", showBackground = true, backgroundColor = 0xFF0E1013)
@Composable
private fun LaunchCurtainPreviewVerticalBeam() {
    LaunchCurtainIntroCanvas(elapsedMs = { 580f })
}

@Preview(name = "3. Curtain Parting", showBackground = true, backgroundColor = 0xFF1E242E)
@Composable
private fun LaunchCurtainPreviewCurtainParting() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF232A36)),
    ) {
        LaunchCurtainIntroCanvas(elapsedMs = { 780f })
    }
}
