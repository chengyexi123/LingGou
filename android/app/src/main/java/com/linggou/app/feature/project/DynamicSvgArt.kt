package com.linggou.app.feature.project

import kotlin.math.min

internal fun dynSceneVariant(seedText: String, index: Int): Int =
    Math.floorMod(dynHash(seedText) + index * 3, 5)

internal fun dynArtScene(
    canvas: DynSvgCanvas,
    theme: DynTheme,
    rect: DynSvgRect,
    variant: Int,
    seed: Int,
    radius: Int,
) {
    if (rect.w < 8 || rect.h < 8) return
    val safeRadius = radius.coerceIn(0, min(rect.w, rect.h) / 2)
    when (Math.floorMod(variant, 5)) {
        0 -> dynArtShanshui(canvas, theme, rect, safeRadius, seed)
        1 -> dynArtCoast(canvas, theme, rect, safeRadius, seed)
        2 -> dynArtSunset(canvas, theme, rect, safeRadius, seed)
        3 -> dynArtArchitecture(canvas, theme, rect, safeRadius, seed)
        else -> dynArtPoster(canvas, theme, rect, safeRadius, seed)
    }
}

private fun dynArtShanshui(
    canvas: DynSvgCanvas,
    theme: DynTheme,
    rect: DynSvgRect,
    radius: Int,
    seed: Int,
) {
    val x = rect.x
    val y = rect.y
    val w = rect.w
    val h = rect.h
    val bottom = rect.bottom
    val right = rect.right
    val r = radius.coerceAtMost(min(w, h) / 4)
    val sky = canvas.verticalGradient("dynArtSky", theme.artSkyTop, theme.artSkyBottom)
    canvas.rect(x, y, w, h, rx = radius, fill = sky)
    val sunCx = x + (w * 0.74).toInt()
    val sunCy = y + (h * 0.26).toInt()
    val sunR = (min(w, h) * 0.135).toInt().coerceAtLeast(2)
    canvas.circle(sunCx, sunCy, (sunR * 1.8).toInt(), fill = theme.artSun, fillOpacity = 0.15)
    canvas.circle(sunCx, sunCy, sunR, fill = theme.artSun)
    canvas.circle(sunCx, sunCy, (sunR * 1.35).toInt(), fill = "none", stroke = theme.artSun, strokeWidth = 1.0, strokeOpacity = 0.45)

    val farBase = y + (h * 0.54).toInt()
    val farPath = buildString {
        append("M $x $farBase ")
        append("L ${x + (w * 0.17).toInt()} ${y + (h * 0.40).toInt()} ")
        append("L ${x + (w * 0.30).toInt()} ${y + (h * 0.50).toInt()} ")
        append("L ${x + (w * 0.48).toInt()} ${y + (h * 0.34).toInt()} ")
        append("L ${x + (w * 0.66).toInt()} ${y + (h * 0.51).toInt()} ")
        append("L ${x + (w * 0.84).toInt()} ${y + (h * 0.42).toInt()} ")
        append("L $right ${y + (h * 0.52).toInt()} ")
        append("L $right ${bottom - r} ")
        append("Q $right $bottom ${right - r} $bottom ")
        append("L ${x + r} $bottom ")
        append("Q $x $bottom $x ${bottom - r} Z")
    }
    canvas.path(farPath, fill = theme.accent, fillOpacity = if (theme.isDark) 0.55 else 0.62)

    val mistY = y + (h * 0.60).toInt()
    canvas.rect(x + (w * 0.08).toInt(), mistY, (w * 0.62).toInt(), (h * 0.035).toInt().coerceAtLeast(1), rx = 2, fill = theme.background, fillOpacity = 0.34)

    val midBase = y + (h * 0.70).toInt()
    val midPath = buildString {
        append("M $x $midBase ")
        append("L ${x + (w * 0.12).toInt()} ${y + (h * 0.58).toInt()} ")
        append("L ${x + (w * 0.27).toInt()} ${y + (h * 0.66).toInt()} ")
        append("L ${x + (w * 0.43).toInt()} ${y + (h * 0.48).toInt()} ")
        append("L ${x + (w * 0.58).toInt()} ${y + (h * 0.64).toInt()} ")
        append("L ${x + (w * 0.72).toInt()} ${y + (h * 0.57).toInt()} ")
        append("L $right ${y + (h * 0.69).toInt()} ")
        append("L $right ${bottom - r} ")
        append("Q $right $bottom ${right - r} $bottom ")
        append("L ${x + r} $bottom ")
        append("Q $x $bottom $x ${bottom - r} Z")
    }
    canvas.path(midPath, fill = dynMixHex(theme.accent, theme.artSkyBottom, 0.46), fillOpacity = 0.92)

    // Small hillside pavilion: geometric roof, pillars and terrace.
    val pavilionX = x + (w * 0.20).toInt()
    val pavilionBase = y + (h * 0.655).toInt()
    val pavilionW = (w * 0.13).toInt().coerceAtLeast(8)
    val roofY = pavilionBase - (h * 0.095).toInt().coerceAtLeast(6)
    canvas.rect(pavilionX, pavilionBase - (h * 0.075).toInt(), pavilionW, (h * 0.075).toInt().coerceAtLeast(3), rx = 1, fill = theme.artDeep)
    canvas.path(
        "M ${pavilionX - 3} $roofY L ${pavilionX + pavilionW / 2} ${roofY - (h * 0.065).toInt().coerceAtLeast(4)} " +
            "L ${pavilionX + pavilionW + 3} $roofY L ${pavilionX + pavilionW - 2} ${roofY + 3} " +
            "L ${pavilionX + 2} ${roofY + 3} Z",
        fill = theme.artDeep,
    )
    val windowColor = theme.extra(seed + 1)
    canvas.rect(
        pavilionX + pavilionW / 2 - 2,
        pavilionBase - (h * 0.05).toInt(),
        4,
        5,
        rx = 1,
        fill = windowColor,
        fillOpacity = 0.85,
    )

    val lakeTop = y + (h * 0.79).toInt()
    val lakePath = buildString {
        append("M $x $lakeTop ")
        append("L $right $lakeTop ")
        append("L $right ${bottom - r} ")
        append("Q $right $bottom ${right - r} $bottom ")
        append("L ${x + r} $bottom ")
        append("Q $x $bottom $x ${bottom - r} Z")
    }
    canvas.path(lakePath, fill = theme.artSeaTop, fillOpacity = 0.90)
    canvas.path(lakePath, fill = theme.artDeep, fillOpacity = 0.18)

    val waveColor = theme.background
    val waveStart = lakeTop + (h * 0.045).toInt()
    repeat(3) { i ->
        val wy = waveStart + i * (h * 0.045).toInt()
        if (wy < bottom - 2) {
            val waveX = x + (w * (0.16 + i * 0.14)).toInt()
            val waveW = (w * 0.26).toInt().coerceAtLeast(6)
            val waveEnd = (waveX + waveW).coerceAtMost(right - 3)
            canvas.path(
                "M $waveX $wy Q ${(waveX + waveEnd) / 2} ${wy - 3} $waveEnd $wy",
                fill = "none",
                stroke = waveColor,
                strokeWidth = 1.2,
                strokeOpacity = 0.46,
                lineCap = "round",
            )
        }
    }
    val birdColor = if (theme.isDark) theme.background else theme.ink
    val birdY = y + (h * 0.21).toInt()
    val birdUnit = (w * 0.035).toInt().coerceIn(1, 4)
    repeat(3) { i ->
        val bx = x + (w * (0.24 + i * 0.10)).toInt()
        val by = birdY + (i % 2) * (h * 0.035).toInt()
        canvas.path(
            "M $bx $by Q ${bx + birdUnit} ${by - birdUnit} ${bx + birdUnit * 2} $by " +
                "Q ${bx + birdUnit * 3} ${by - birdUnit} ${bx + birdUnit * 4} $by",
            fill = "none",
            stroke = birdColor,
            strokeWidth = 1.2,
            strokeOpacity = 0.50,
            lineCap = "round",
        )
    }
}

private fun dynArtCoast(
    canvas: DynSvgCanvas,
    theme: DynTheme,
    rect: DynSvgRect,
    radius: Int,
    seed: Int,
) {
    val x = rect.x
    val y = rect.y
    val w = rect.w
    val h = rect.h
    val bottom = rect.bottom
    val right = rect.right
    val r = radius.coerceAtMost(min(w, h) / 4)
    val sky = canvas.verticalGradient("dynArtCoastSky", theme.artSkyTop, theme.artSkyMid)
    canvas.rect(x, y, w, h, rx = radius, fill = sky)

    val sunCx = x + (w * 0.78).toInt()
    val sunCy = y + (h * 0.22).toInt()
    val sunR = (min(w, h) * 0.11).toInt().coerceAtLeast(2)
    canvas.circle(sunCx, sunCy, (sunR * 1.80).toInt(), fill = theme.artSun, fillOpacity = 0.14)
    canvas.circle(sunCx, sunCy, sunR, fill = theme.artSun)

    // Distant island silhouette.
    canvas.path(
        "M ${x + (w * 0.42).toInt()} ${y + (h * 0.49).toInt()} " +
            "Q ${x + (w * 0.56).toInt()} ${y + (h * 0.40).toInt()} ${x + (w * 0.72).toInt()} ${y + (h * 0.50).toInt()} Z",
        fill = dynMixHex(theme.ink, theme.artSkyMid, 0.38),
        fillOpacity = 0.82,
    )

    val horizon = y + (h * 0.50).toInt()
    val sea = canvas.verticalGradient("dynArtCoastSea", theme.artSeaTop, theme.artSeaBottom)
    val seaPath = buildString {
        append("M $x $horizon L $right $horizon L $right ${bottom - r} ")
        append("Q $right $bottom ${right - r} $bottom L ${x + r} $bottom Q $x $bottom $x ${bottom - r} Z")
    }
    canvas.path(seaPath, fill = sea)

    // Headland cliff on the left.
    val cliff = buildString {
        append("M $x ${y + (h * 0.57).toInt()} ")
        append("L ${x + (w * 0.10).toInt()} ${y + (h * 0.44).toInt()} ")
        append("L ${x + (w * 0.25).toInt()} ${y + (h * 0.40).toInt()} ")
        append("L ${x + (w * 0.37).toInt()} ${y + (h * 0.55).toInt()} ")
        append("L ${x + (w * 0.31).toInt()} ${y + (h * 0.64).toInt()} ")
        append("L ${x + (w * 0.20).toInt()} ${y + (h * 0.69).toInt()} ")
        append("L $x ${y + (h * 0.66).toInt()} ")
        append("L $x ${bottom - r} Q $x $bottom ${x + r} $bottom ")
        append("L ${x + (w * 0.17).toInt()} ${y + (h * 0.80).toInt()} ")
        append("L ${x + (w * 0.07).toInt()} ${y + (h * 0.72).toInt()} L $x ${y + (h * 0.72).toInt()} Z")
    }
    canvas.path(cliff, fill = theme.artDeep)
    canvas.path(
        "M ${x + (w * 0.10).toInt()} ${y + (h * 0.45).toInt()} " +
            "L ${x + (w * 0.25).toInt()} ${y + (h * 0.41).toInt()} " +
            "L ${x + (w * 0.33).toInt()} ${y + (h * 0.53).toInt()} " +
            "L ${x + (w * 0.24).toInt()} ${y + (h * 0.50).toInt()} " +
            "L ${x + (w * 0.14).toInt()} ${y + (h * 0.54).toInt()} Z",
        fill = theme.accent,
        fillOpacity = 0.72,
    )
    val cliffGrass = theme.extra(seed)
    canvas.circle(x + (w * 0.15).toInt(), y + (h * 0.42).toInt(), (min(w, h) * 0.07).toInt().coerceAtLeast(2), fill = cliffGrass, fillOpacity = 0.92)
    canvas.circle(x + (w * 0.26).toInt(), y + (h * 0.39).toInt(), (min(w, h) * 0.09).toInt().coerceAtLeast(2), fill = cliffGrass, fillOpacity = 0.80)

    // Curved waves across the sea.
    repeat(5) { i ->
        val wy = horizon + (h * (0.09 + i * 0.075)).toInt()
        if (wy < bottom - 5) {
            val startX = x + (w * (0.28 + (i % 2) * 0.12)).toInt()
            val waveW = (w * (0.26 + i * 0.04)).toInt().coerceAtLeast(8)
            val endX = (startX + waveW).coerceAtMost(right - 5)
            if (endX > startX + 4) {
                canvas.path(
                    "M $startX $wy Q ${(startX + endX) / 2} ${wy - (h * 0.03).toInt().coerceAtLeast(2)} $endX $wy",
                    fill = "none",
                    stroke = theme.surface,
                    strokeWidth = 1.25,
                    strokeOpacity = 0.52,
                    lineCap = "round",
                )
            }
        }
    }

    // Sailboat near the horizon.
    val boatX = x + (w * 0.56).toInt()
    val boatY = y + (h * 0.59).toInt()
    val boatMaxW = (right - boatX - 2).coerceAtLeast(3)
    val boatW = (w * 0.17).toInt().coerceAtLeast(6).coerceAtMost(boatMaxW)
    val boatH = (h * 0.10).toInt().coerceAtLeast(4).coerceAtMost((bottom - boatY - 2).coerceAtLeast(2))
    val mastX = boatX + boatW / 2
    canvas.line(mastX, boatY - (boatH * 2.0).toInt(), mastX, boatY + 2, theme.artDeep, 1.5)
    canvas.path(
        "M $mastX ${boatY - (boatH * 2.0).toInt()} L ${mastX + (boatW * 0.42).toInt()} ${boatY - 1} L $mastX ${boatY - 1} Z",
        fill = theme.surface,
    )
    canvas.path(
        "M $mastX ${boatY - (boatH * 1.55).toInt()} L ${mastX - (boatW * 0.33).toInt()} ${boatY - 2} L $mastX ${boatY - 2} Z",
        fill = theme.accent,
    )
    canvas.path(
        "M ${boatX - 2} ${boatY - 1} L ${boatX + boatW + 2} ${boatY - 1} " +
            "L ${boatX + boatW - (boatW * 0.18).toInt()} ${boatY + boatH} " +
            "L ${boatX + (boatW * 0.16).toInt()} ${boatY + boatH} Z",
        fill = theme.artDeep,
    )

    // Shoreline curve at the bottom.
    val shorePath = buildString {
        append("M $x ${y + (h * 0.84).toInt()} ")
        append("Q ${x + (w * 0.30).toInt()} ${y + (h * 0.79).toInt()} ${x + (w * 0.56).toInt()} ${y + (h * 0.90).toInt()} ")
        append("Q ${x + (w * 0.78).toInt()} ${y + (h * 0.98).toInt()} $right ${y + (h * 0.86).toInt()} ")
        append("L $right ${bottom - r} Q $right $bottom ${right - r} $bottom ")
        append("L ${x + r} $bottom Q $x $bottom $x ${bottom - r} Z")
    }
    canvas.path(shorePath, fill = theme.artSand, fillOpacity = 0.92)
    canvas.path(
        "M $x ${y + (h * 0.86).toInt()} Q ${x + (w * 0.30).toInt()} ${y + (h * 0.81).toInt()} ${x + (w * 0.56).toInt()} ${y + (h * 0.92).toInt()} " +
            "Q ${x + (w * 0.78).toInt()} ${y + (h * 0.99).toInt()} $right ${y + (h * 0.88).toInt()}",
        fill = "none",
        stroke = theme.background,
        strokeWidth = 1.5,
        strokeOpacity = 0.55,
    )

    val birdColor = theme.ink
    val coastBirdUnit = (w * 0.035).toInt().coerceIn(1, 4)
    repeat(2) { i ->
        val bx = x + (w * (0.37 + i * 0.11)).toInt()
        val by = y + (h * (0.18 + i * 0.05)).toInt()
        canvas.path(
            "M $bx $by Q ${bx + coastBirdUnit} ${by - coastBirdUnit} ${bx + coastBirdUnit * 2} $by " +
                "Q ${bx + coastBirdUnit * 3} ${by - coastBirdUnit} ${bx + coastBirdUnit * 4} $by",
            fill = "none",
            stroke = birdColor,
            strokeWidth = 1.15,
            strokeOpacity = 0.50,
            lineCap = "round",
        )
    }
}

private fun dynArtSunset(
    canvas: DynSvgCanvas,
    theme: DynTheme,
    rect: DynSvgRect,
    radius: Int,
    seed: Int,
) {
    val x = rect.x
    val y = rect.y
    val w = rect.w
    val h = rect.h
    val bottom = rect.bottom
    val right = rect.right
    val r = radius.coerceAtMost(min(w, h) / 4)
    val sky = canvas.gradient(
        prefix = "dynArtDusk",
        stops = listOf(
            0.0 to dynMixHex(theme.accent, theme.artDeep, 0.58),
            0.52 to theme.accent,
            1.0 to theme.artSun,
        ),
    )
    canvas.rect(x, y, w, h, rx = radius, fill = sky)

    val horizon = y + (h * 0.58).toInt()
    val sunR = (min(w, h) * 0.22).toInt().coerceAtLeast(4)
    val sunCx = x + (w * 0.52).toInt()
    val sunCy = horizon - (sunR * 0.18).toInt()
    canvas.circle(sunCx, sunCy, (sunR * 1.45).toInt(), fill = theme.artSun, fillOpacity = 0.20)
    canvas.circle(sunCx, sunCy, (sunR * 1.18).toInt(), fill = "none", stroke = theme.surface, strokeWidth = 1.2, strokeOpacity = 0.34)
    canvas.circle(sunCx, sunCy, sunR, fill = theme.artSun)

    val sea = canvas.verticalGradient("dynArtDuskSea", theme.artSeaBottom, theme.artDeep)
    val seaPath = buildString {
        append("M $x $horizon L $right $horizon L $right ${bottom - r} ")
        append("Q $right $bottom ${right - r} $bottom L ${x + r} $bottom Q $x $bottom $x ${bottom - r} Z")
    }
    canvas.path(seaPath, fill = sea)
    canvas.line(x + 3, horizon, right - 3, horizon, theme.artSun, 1.5, 0.70)

    // Sun reflection bars on the water.
    val reflectionCount = maxOf(3, (h * 0.16 / 10.0).toInt())
    repeat(reflectionCount) { i ->
        val barY = horizon + (h * 0.04).toInt() + i * (h * 0.045).toInt()
        if (barY < bottom - 3) {
            val shrink = i * (w * 0.035).toInt()
            val left = (sunCx - (w * 0.25).toInt() + shrink).coerceAtLeast(x + 4)
            val rightBar = (sunCx + (w * 0.25).toInt() - shrink).coerceAtMost(right - 4)
            if (rightBar - left >= 4) {
                canvas.rect(left, barY, rightBar - left, (h * 0.018).toInt().coerceAtLeast(1), rx = 2, fill = theme.artSun, fillOpacity = 0.78 - i * 0.12)
            }
        }
    }

    // Left foreground headland with two palms.
    val headland = buildString {
        append("M $x ${y + (h * 0.76).toInt()} ")
        append("Q ${x + (w * 0.13).toInt()} ${y + (h * 0.60).toInt()} ${x + (w * 0.30).toInt()} ${y + (h * 0.68).toInt()} ")
        append("Q ${x + (w * 0.42).toInt()} ${y + (h * 0.74).toInt()} ${x + (w * 0.46).toInt()} ${y + (h * 0.86).toInt()} ")
        append("L ${x + (w * 0.50).toInt()} $bottom L ${x + r} $bottom Q $x $bottom $x ${bottom - r} Z")
    }
    canvas.path(headland, fill = theme.artDeep)
    val palmH1 = min((h * 0.29).toInt(), (w * 0.50).toInt()).coerceAtLeast(8)
    val palmH2 = min((h * 0.24).toInt(), (w * 0.42).toInt()).coerceAtLeast(7)
    dynDrawPalm(canvas, theme, x + (w * 0.17).toInt(), y + (h * 0.67).toInt(), palmH1, -1, (w * 0.19).toInt().coerceAtLeast(6), x, right)
    dynDrawPalm(canvas, theme, x + (w * 0.31).toInt(), y + (h * 0.73).toInt(), palmH2, 1, (w * 0.16).toInt().coerceAtLeast(5), x, right)

    // Right foreground cliff.
    val rightCliff = buildString {
        append("M $right ${y + (h * 0.72).toInt()} ")
        append("Q ${x + (w * 0.88).toInt()} ${y + (h * 0.68).toInt()} ${x + (w * 0.78).toInt()} ${y + (h * 0.80).toInt()} ")
        append("L ${x + (w * 0.68).toInt()} $bottom L ${right - r} $bottom Q $right $bottom $right ${bottom - r} Z")
    }
    canvas.path(rightCliff, fill = theme.artDeepAlt)
    canvas.circle(x + (w * 0.86).toInt(), y + (h * 0.70).toInt(), (min(w, h) * 0.06).toInt().coerceAtLeast(2), fill = theme.extra(seed), fillOpacity = 0.85)

    val birdColor = theme.artDeep
    val sunsetBirdUnit = (w * 0.035).toInt().coerceIn(1, 4)
    repeat(3) { i ->
        val bx = x + (w * (0.40 + i * 0.10)).toInt()
        val by = y + (h * (0.22 + (i % 2) * 0.06)).toInt()
        canvas.path(
            "M $bx $by Q ${bx + sunsetBirdUnit} ${by - sunsetBirdUnit} ${bx + sunsetBirdUnit * 2} $by " +
                "Q ${bx + sunsetBirdUnit * 3} ${by - sunsetBirdUnit} ${bx + sunsetBirdUnit * 4} $by",
            fill = "none",
            stroke = birdColor,
            strokeWidth = 1.25,
            strokeOpacity = 0.62,
            lineCap = "round",
        )
    }
}

private fun dynDrawPalm(
    canvas: DynSvgCanvas,
    theme: DynTheme,
    baseX: Int,
    baseY: Int,
    height: Int,
    lean: Int,
    maxLeafSpan: Int,
    minX: Int,
    maxX: Int,
) {
    val safeMinX = minX + 2
    val safeMaxX = (maxX - 2).coerceAtLeast(safeMinX)
    val topX = (baseX + lean * (height * 0.18).toInt()).coerceIn(safeMinX, safeMaxX)
    val topY = baseY - height
    val width = (height * 0.09).toInt().coerceAtLeast(2)
    canvas.path(
        "M $baseX $baseY Q ${baseX + lean * (height * 0.05).toInt()} ${baseY - height / 2} $topX $topY " +
            "L ${topX + width} $topY Q ${baseX + lean * (height * 0.12).toInt()} ${baseY - height / 3} ${baseX + width} $baseY Z",
        fill = theme.artDeep,
    )
    val leafSpan = min((height * 0.40).toInt().coerceAtLeast(4), maxLeafSpan.coerceAtLeast(4))
    val leafDrop = (height * 0.16).toInt().coerceAtLeast(3)
    repeat(5) { i ->
        val angle = (i - 2) * 0.42
        val dx = (kotlin.math.cos(angle) * leafSpan).toInt()
        val drop = leafDrop + if (i == 2) -2 else (i % 2) * 2
        val targetX = (topX + dx).coerceIn(safeMinX, safeMaxX)
        val controlX = ((topX + targetX) / 2).coerceIn(safeMinX, safeMaxX)
        canvas.path(
            "M $topX $topY Q $controlX ${topY - 3} $targetX ${topY + drop} " +
                "Q $controlX ${topY + drop / 2} $topX $topY Z",
            fill = theme.artDeep,
        )
    }
}

private fun dynArtArchitecture(
    canvas: DynSvgCanvas,
    theme: DynTheme,
    rect: DynSvgRect,
    radius: Int,
    seed: Int,
) {
    val x = rect.x
    val y = rect.y
    val w = rect.w
    val h = rect.h
    val bottom = rect.bottom
    val right = rect.right
    val r = radius.coerceAtMost(min(w, h) / 4)
    val sky = canvas.verticalGradient("dynArtArchSky", theme.artSkyTop, theme.surface)
    canvas.rect(x, y, w, h, rx = radius, fill = sky)

    val sunCx = x + (w * 0.18).toInt()
    val sunCy = y + (h * 0.22).toInt()
    val sunR = (min(w, h) * 0.09).toInt().coerceAtLeast(2)
    canvas.circle(sunCx, sunCy, sunR, fill = theme.artSun, fillOpacity = 0.92)
    canvas.circle(sunCx, sunCy, (sunR * 1.6).toInt(), fill = "none", stroke = theme.artSun, strokeWidth = 1.0, strokeOpacity = 0.40)

    val groundY = y + (h * 0.80).toInt()
    val groundPath = buildString {
        append("M $x $groundY L $right $groundY L $right ${bottom - r} ")
        append("Q $right $bottom ${right - r} $bottom L ${x + r} $bottom Q $x $bottom $x ${bottom - r} Z")
    }
    canvas.path(groundPath, fill = dynMixHex(theme.surfaceAlt, theme.ink, 0.10))

    // Left colonnade wing.
    val wingX = x + (w * 0.13).toInt()
    val wingMaxW = (right - wingX - 4).coerceAtLeast(4)
    val wingW = (w * 0.46).toInt().coerceAtLeast(6).coerceAtMost(wingMaxW)
    val wingTop = y + (h * 0.38).toInt()
    val wingH = groundY - wingTop
    canvas.rect(wingX, wingTop, wingW, wingH, rx = 2, fill = theme.surface, stroke = theme.border, strokeWidth = 1.0)
    val archCount = 3
    val archGap = (wingW * 0.06).toInt().coerceAtLeast(2)
    val archW = ((wingW - archGap * (archCount + 1)) / archCount).coerceAtLeast(4)
    val archTop = wingTop + (wingH * 0.25).toInt()
    val archH = (wingH * 0.62).toInt().coerceAtLeast(6)
    repeat(archCount) { i ->
        val ax = wingX + archGap + i * (archW + archGap)
        val archRadius = (archW / 2).coerceAtLeast(2)
        val archPath = buildString {
            append("M $ax ${archTop + archH} L $ax ${archTop + archRadius} ")
            append("Q $ax $archTop ${ax + archRadius} $archTop ")
            append("Q ${ax + archW} $archTop ${ax + archW} ${archTop + archRadius} ")
            append("L ${ax + archW} ${archTop + archH} Z")
        }
        canvas.path(archPath, fill = if (i == 1) theme.accent else theme.accentSoftStrong)
        canvas.path(
            archPath,
            fill = "none",
            stroke = theme.border,
            strokeWidth = 0.8,
            strokeOpacity = 0.55,
        )
    }
    canvas.rect(wingX, wingTop - (h * 0.035).toInt().coerceAtLeast(3), wingW, (h * 0.035).toInt().coerceAtLeast(3), rx = 1, fill = theme.ink, fillOpacity = 0.82)

    // Central dome.
    val domeCx = x + (w * 0.36).toInt()
    val domeBaseY = wingTop
    val domeR = min((w * 0.15).toInt().coerceAtLeast(4), (domeBaseY - y - 8).coerceAtLeast(4))
    val domePeakY = (domeBaseY - domeR).coerceAtLeast(y + 5)
    val domePath = buildString {
        append("M ${domeCx - domeR} $domeBaseY ")
        append("C ${domeCx - domeR} $domePeakY ${domeCx + domeR} $domePeakY ${domeCx + domeR} $domeBaseY Z")
    }
    canvas.path(domePath, fill = theme.accent)
    canvas.path(
        "M ${domeCx - domeR + 3} $domeBaseY C ${domeCx - domeR + 4} ${domePeakY + 5} ${domeCx + domeR - 6} ${domePeakY + 5} ${domeCx + domeR - 3} $domeBaseY",
        fill = "none",
        stroke = theme.onAccent,
        strokeWidth = 1.0,
        strokeOpacity = 0.42,
    )
    val spireTop = (domePeakY - (h * 0.06).toInt().coerceAtLeast(4)).coerceAtLeast(y + 3)
    canvas.line(domeCx, spireTop, domeCx, domePeakY + 1, theme.artSun, 1.8, 0.90)
    canvas.circle(domeCx, spireTop, 2, fill = theme.artSun)

    // Right tower.
    val towerX = x + (w * 0.66).toInt()
    val towerW = (w * 0.16).toInt().coerceAtLeast(4).coerceAtMost((right - towerX - 3).coerceAtLeast(4))
    val towerTop = y + (h * 0.25).toInt()
    val towerH = groundY - towerTop
    canvas.rect(towerX, towerTop, towerW, towerH, rx = 2, fill = theme.surface, stroke = theme.border, strokeWidth = 1.0)
    canvas.path(
        "M ${towerX - 3} $towerTop L ${towerX + towerW / 2} ${towerTop - (h * 0.10).toInt().coerceAtLeast(5)} " +
            "L ${towerX + towerW + 3} $towerTop Z",
        fill = theme.accentDeep,
    )
    val windowCols = 2
    val windowRows = 3
    repeat(windowRows) { row ->
        repeat(windowCols) { col ->
            val ww = (towerW * 0.22).toInt().coerceAtLeast(2)
            val wh = (towerH * 0.11).toInt().coerceAtLeast(3)
            val wx = towerX + (towerW * (col * 2 + 1) / 5) - ww / 2
            val wy = towerTop + (towerH * (row * 2 + 1) / 7) - wh / 2
            canvas.rect(wx, wy, ww, wh, rx = 1, fill = if ((row + col) % 3 == 0) theme.artSun else theme.accentSoftStrong)
        }
    }
    canvas.rect(towerX, towerTop, towerW, (h * 0.025).toInt().coerceAtLeast(2), rx = 1, fill = theme.ink, fillOpacity = 0.22)

    // Small block on the far right and stylised garden trees on the left.
    val annexX = x + (w * 0.84).toInt()
    val annexTop = y + (h * 0.54).toInt()
    if (annexX < right - 4) {
        canvas.rect(annexX.coerceAtMost(right - 6), annexTop, (right - annexX - 4).coerceAtLeast(4), groundY - annexTop, rx = 1, fill = theme.surfaceAlt, stroke = theme.border, strokeWidth = 0.8)
    }
    val treeColor = theme.extra(seed)
    val treeRadius = (min(w, h) * 0.085).toInt().coerceAtLeast(2)
    val treeX = (x + (w * 0.08).toInt()).coerceIn(x + treeRadius + 1, (right - treeRadius - 1).coerceAtLeast(x + treeRadius + 1))
    val treeBase = groundY - (h * 0.01).toInt()
    val treeCrownY = (treeBase - (h * 0.19).toInt()).coerceAtLeast(y + treeRadius + 1)
    canvas.line(treeX, treeBase, treeX, treeCrownY.coerceAtMost(treeBase), theme.artDeep, 1.5)
    canvas.circle(treeX, treeCrownY, treeRadius, fill = treeColor, fillOpacity = 0.82)
    val upperRadius = (min(w, h) * 0.06).toInt().coerceAtLeast(1)
    val upperCx = (treeX + 2).coerceIn(x + upperRadius + 1, (right - upperRadius - 1).coerceAtLeast(x + upperRadius + 1))
    val upperCy = (treeCrownY - treeRadius / 2).coerceIn(y + upperRadius + 1, (bottom - upperRadius - 1).coerceAtLeast(y + upperRadius + 1))
    canvas.circle(upperCx, upperCy, upperRadius, fill = theme.accent, fillOpacity = 0.72)

    // Steps leading to the colonnade.
    repeat(3) { step ->
        val sw = ((wingW + 20) * (1.0 - step * 0.12)).toInt().coerceAtMost((w - 8).coerceAtLeast(4))
        val sx = (domeCx - sw / 2).coerceIn(x + 2, (right - sw - 2).coerceAtLeast(x + 2))
        val sy = groundY + step * (h * 0.035).toInt()
        if (sy < bottom - 2) {
            val stepH = (h * 0.035).toInt().coerceAtLeast(2).coerceAtMost((bottom - sy).coerceAtLeast(1))
            canvas.rect(sx, sy, sw, stepH, rx = 1, fill = theme.surface, fillOpacity = 0.84 - step * 0.12)
        }
    }
}

private fun dynArtPoster(
    canvas: DynSvgCanvas,
    theme: DynTheme,
    rect: DynSvgRect,
    radius: Int,
    seed: Int,
) {
    val x = rect.x
    val y = rect.y
    val w = rect.w
    val h = rect.h
    val right = rect.right
    val bottom = rect.bottom
    val bg = canvas.gradient(
        prefix = "dynArtPoster",
        stops = listOf(
            0.0 to theme.artDeepAlt,
            0.55 to theme.ink,
            1.0 to theme.accent,
        ),
        diagonal = true,
    )
    canvas.rect(x, y, w, h, rx = radius, fill = bg)

    val extraA = theme.extra(seed)
    val extraB = theme.extra(seed + 2)
    val cx = x + (w * 0.36).toInt()
    val cy = y + (h * 0.44).toInt()
    val maxAllowedR = minOf(cx - x - 1, right - cx - 1, cy - y - 1, bottom - cy - 1).coerceAtLeast(1)
    val maxR = min((min(w, h) * 0.34).toInt().coerceAtLeast(1), maxAllowedR)
    repeat(4) { i ->
        canvas.circle(
            cx,
            cy,
            (maxR * (1.0 - i * 0.20)).toInt().coerceAtLeast(1),
            fill = when (i % 2) {
                0 -> theme.onAccent
                else -> extraA
            },
            fillOpacity = 0.92 - i * 0.16,
        )
    }
    val ringR = min((maxR * 1.34).toInt().coerceAtLeast(1), maxAllowedR)
    canvas.circle(cx, cy, ringR, fill = "none", stroke = theme.onAccent, strokeWidth = 1.4, strokeOpacity = 0.45)

    // Graphic diagonal bands.
    val bandX = x + (w * 0.64).toInt()
    val bandW = (w * 0.10).toInt().coerceAtLeast(3)
    repeat(4) { i ->
        val bx = bandX + i * (bandW + 4)
        if (bx + bandW <= right - 3) {
            val bh = (h * (0.30 + i * 0.10)).toInt()
            canvas.rect(bx, y + (h * 0.10).toInt(), bandW, bh, rx = bandW / 2, fill = if (i == 1) extraB else theme.onAccent, fillOpacity = 0.68)
        }
    }

    // Mini equaliser / typographic bars along the lower edge.
    val bars = 7
    val totalW = (w * 0.74).toInt()
    val barGap = (totalW * 0.025).toInt().coerceAtLeast(2)
    val eachW = ((totalW - barGap * (bars - 1)) / bars).coerceAtLeast(2)
    repeat(bars) { i ->
        val factor = when (i % 4) {
            0 -> 0.34
            1 -> 0.62
            2 -> 0.46
            else -> 0.26
        }
        val bh = (h * 0.17 * factor).toInt().coerceAtLeast(3)
        val bx = x + (w * 0.12).toInt() + i * (eachW + barGap)
        if (bx + eachW <= right - 2) {
            val by = (bottom - (h * 0.11).toInt() - bh).coerceAtLeast(y + 1)
            canvas.rect(bx, by, eachW, bh.coerceAtMost((bottom - by - 1).coerceAtLeast(1)), rx = eachW / 2, fill = if (i == 2) extraB else theme.onAccent, fillOpacity = 0.84)
        }
    }
    canvas.rect(x + 4, y + 4, w - 8, h - 8, rx = (radius - 3).coerceAtLeast(1), fill = "none", stroke = theme.onAccent, strokeWidth = 1.0, strokeOpacity = 0.32)
}
