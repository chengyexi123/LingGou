package com.linggou.app.feature.project

internal fun dynEgDrawMarshIfMatched(canvas: DynSvgCanvas, theme: DynTheme, rect: DynSvgRect, radius: Int, seed: Int, title: String): Boolean {
    if (title.none { it in "苇鹤雁鹭泽" }) return false
    val x = rect.x; val y = rect.y; val w = rect.w; val h = rect.h
    if (w <= 0 || h <= 0) return true
    val s = minOf(w, h)
    val v = ((seed % 5) + 5) % 5
    val r = radius.coerceAtLeast(0).coerceAtMost(s / 4)
    val bottom = y + h; val base = y + h * 62 / 100; val waterH = bottom - base
    val rw = maxOf(1.0, s * 1.4 / 100.0)

    val celadon = theme.extra(0); val ink = theme.ink; val paper = theme.background; val gold = theme.accent
    val isGoose = title.contains('雁')
    val isEgret = title.contains('鹭') && !title.contains('鹤')
    val skyFill = when {
        isGoose -> dynMixHex(gold, ink, 0.12)
        isEgret -> dynMixHex(celadon, paper, 0.62)
        else -> theme.artSkyMid
    }
    canvas.rect(x, y, w, h, r, skyFill)
    canvas.circle(x + w * (66 + v * 3) / 100, y + h * 29 / 100, maxOf(2, s * 9 / 100), gold)
    val farHill = "M $x $base L $x ${y + h * 45 / 100} Q ${x + w * 18 / 100} ${y + h * 33 / 100} ${x + w * 38 / 100} ${y + h * 45 / 100} Q ${x + w * 53 / 100} ${y + h * 53 / 100} ${x + w * 67 / 100} ${y + h * 44 / 100} Q ${x + w * 84 / 100} ${y + h * 35 / 100} ${x + w} ${y + h * 48 / 100} L ${x + w} $base Z"
    val nearHill = "M $x $base L $x ${y + h * 54 / 100} Q ${x + w * 22 / 100} ${y + h * 45 / 100} ${x + w * 44 / 100} ${y + h * 53 / 100} Q ${x + w * 64 / 100} ${y + h * 60 / 100} ${x + w * 82 / 100} ${y + h * 51 / 100} Q ${x + w * 92 / 100} ${y + h * 47 / 100} ${x + w} ${y + h * 54 / 100} L ${x + w} $base Z"
    canvas.path(farHill, fill = dynMixHex(celadon, paper, 0.52))
    canvas.path(nearHill, fill = dynMixHex(celadon, ink, 0.26))
    canvas.path("M $x ${y + h * 57 / 100} Q ${x + w * 26 / 100} ${y + h * 52 / 100} ${x + w * 52 / 100} ${y + h * 57 / 100} Q ${x + w * 78 / 100} ${y + h * 61 / 100} ${x + w} ${y + h * 56 / 100} L ${x + w} $base L $x $base Z", fill = dynMixHex(celadon, paper, 0.74))

    val waterFill = if (isEgret) dynMixHex(celadon, paper, 0.36) else dynMixHex(celadon, ink, 0.44)
    val br = minOf(r, waterH, w / 2); val f = br * 45 / 100
    canvas.path("M $x $base L ${x + w} $base L ${x + w} ${bottom - br} C ${x + w} ${bottom - f} ${x + w - f} $bottom ${x + w - br} $bottom L ${x + br} $bottom C ${x + br - f} $bottom $x ${bottom - f} $x ${bottom - br} Z", fill = waterFill)
    canvas.path("M $x $base L ${x + w * 30 / 100} $base L ${x + w * 23 / 100} ${base + waterH * 32 / 100} L $x ${base + waterH * 32 / 100} Z", fill = dynMixHex(paper, celadon, 0.35))
    canvas.line(x + w * 36 / 100, base + waterH * 2 / 10, x + w * 50 / 100, base + waterH * 2 / 10, gold, rw)
    canvas.line(x + w * 60 / 100, base + waterH * 34 / 100, x + w * 78 / 100, base + waterH * 34 / 100, gold, rw)
    canvas.line(x + w * 40 / 100, base + waterH * 62 / 100, x + w * 54 / 100, base + waterH * 62 / 100, gold, rw)

    val reedBase = y + h * 94 / 100; val stem = maxOf(1.0, s * 1.3 / 100.0); val headR = maxOf(1, s * 2 / 100)
    val r0 = x + w * (80 + v) / 100
    val t1 = y + h * 52 / 100; val t2 = y + h * 46 / 100; val t3 = y + h * 56 / 100
    val reedStroke = dynMixHex(celadon, ink, 0.3); val reedHead = dynMixHex(celadon, ink, 0.58)
    canvas.line(r0, reedBase, r0 - w * 3 / 100, t1, reedStroke, stem)
    canvas.line(r0 + w * 5 / 100, reedBase, r0 + w * 7 / 100, t2, reedStroke, stem)
    canvas.line(r0 + w * 9 / 100, reedBase, r0 + w * 8 / 100, t3, reedStroke, stem)
    canvas.circle(r0 - w * 3 / 100, t1, headR, reedHead)
    canvas.circle(r0 + w * 7 / 100, t2, headR, reedHead)
    canvas.circle(r0 + w * 8 / 100, t3, headR, reedHead)

    if (title.contains('雁')) {
        val bw = maxOf(1.0, s * 1.6 / 100.0)
        val flock = listOf(
            Triple(x + w * (26 + v * 2) / 100, y + h * 23 / 100, maxOf(2, s * 5 / 100)),
            Triple(x + w * (41 + v * 2) / 100, y + h * 17 / 100, maxOf(2, s * 4 / 100)),
            Triple(x + w * (38 + v * 2) / 100, y + h * 32 / 100, maxOf(1, s * 3 / 100)),
            Triple(x + w * (55 + v * 2) / 100, y + h * 22 / 100, maxOf(1, s * 3 / 100)),
        )
        for ((gx, gy, span) in flock) {
            canvas.path("M ${gx - span} $gy Q ${gx - span / 2} ${gy - span * 2 / 5} $gx $gy Q ${gx + span / 2} ${gy - span * 2 / 5} ${gx + span} $gy", stroke = theme.ink, strokeWidth = bw)
        }
        return true
    }

    val bx = x + w * (if (isEgret) 27 else 56) / 100; val by = y + h * 47 / 100
    val rxB = maxOf(3, s * 9 / 100); val ryB = maxOf(2, s * 5 / 100)
    canvas.path("M ${bx - rxB} $by C ${bx - rxB} ${by - ryB * 4 / 3} ${bx + rxB} ${by - ryB * 4 / 3} ${bx + rxB} $by C ${bx + rxB} ${by + ryB * 4 / 3} ${bx - rxB} ${by + ryB * 4 / 3} ${bx - rxB} $by Z", fill = theme.surface)
    canvas.path("M ${bx - rxB * 2 / 3} ${by - ryB / 4} Q ${bx - rxB / 4} ${by + ryB / 2} ${bx + rxB / 2} ${by - ryB / 3}", stroke = theme.artSeaTop, strokeWidth = maxOf(1.0, s * 1.2 / 100.0))
    val hx = bx + w * 10 / 100; val hy = y + h * 32 / 100
    canvas.path("M ${bx + rxB * 2 / 3} ${by - ryB / 2} C ${bx + rxB * 3 / 2} ${by - ryB * 3 / 2} $hx ${y + h * 40 / 100} $hx $hy", stroke = theme.surface, strokeWidth = maxOf(1.5, s * 2.6 / 100.0))
    val hr = maxOf(1, s * 2 / 100)
    canvas.circle(hx, hy, hr, theme.surface)
    canvas.path("M ${hx + hr} ${hy - hr / 2} L ${hx + hr * 5} ${hy + hr / 4} L ${hx + hr} ${hy + hr / 2} Z", fill = theme.ink)
    if (hr >= 2) canvas.circle(hx + hr / 2, hy - hr / 3, maxOf(1, hr / 3), theme.ink)
    val legY = y + h * 67 / 100; val legW = maxOf(1.0, s * 1.4 / 100.0)
    canvas.line(bx - rxB / 3, by + ryB, bx - rxB / 4, legY, theme.ink, legW)
    canvas.line(bx + rxB / 3, by + ryB, bx + rxB / 3, legY, theme.ink, legW)
    canvas.line(bx - rxB / 2, base + waterH * 20 / 100, bx + rxB / 2, base + waterH * 20 / 100, gold, rw)
    return true
}
