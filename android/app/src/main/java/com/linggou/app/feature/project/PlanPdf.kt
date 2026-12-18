package com.linggou.app.feature.project

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import java.io.OutputStream
import java.util.Locale

private const val PAGE_W = 595
private const val PAGE_H = 842
private const val MARGIN_X = 48f
private const val CONTENT_W = PAGE_W - MARGIN_X * 2f
private const val PAGE1_TOP = 38f
private const val RUNNING_TOP = 54f
private const val CONTENT_BOTTOM = PAGE_H - 56f
private const val FOOTER_RULE_Y = PAGE_H - 42f
private const val FOOTER_TEXT_Y = PAGE_H - 27f

private val COLOR_INK = Color.parseColor("#1B2421")
private val COLOR_BODY = Color.parseColor("#2B3532")
private val COLOR_MUTED = Color.parseColor("#667672")
private val COLOR_ACCENT = Color.parseColor("#0E7C6B")
private val COLOR_ACCENT_SOFT = Color.parseColor("#E8F4F1")
private val COLOR_RULE = Color.parseColor("#D5E2DF")

private val NUM_PREFIX = Regex("^\\d{1,2}[.、\\s:：\\-—]+")
private val TREE_CHARS = charArrayOf('├', '└', '│', '┌', '┐', '┘', '─')
private val SUBHEAD_REGEX = Regex("^(#{1,4}\\s+|【.+】$|第[一二三四五六七八九十]+[^。！？]{0,16}$)")
private val BULLET_REGEX = Regex("^(\\s*)([-*•·])\\s+(.*)$")

internal fun writePlanPdf(
    name: String,
    sections: List<PlanSection>,
    output: OutputStream,
) {
    val docTitle = name.trim().ifEmpty { "未命名项目" }
    val composer = PlanPdfComposer(docTitle)
    composer.compose(sections)
    val pdf = PdfDocument()
    try {
        composer.renderTo(pdf)
        pdf.writeTo(output)
        output.flush()
    } finally {
        pdf.close()
    }
}

private class BodyBlock(
    val text: String,
    val paint: TextPaint,
    val width: Int,
    val lineMult: Float,
    val indentX: Float,
    val gapBefore: Float,
    val gapAfter: Float,
    val isBullet: Boolean,
    val layout: StaticLayout?,
) {
    val height: Float get() = if (layout == null) gapAfter else gapBefore + layout.height + gapAfter
}

private class PlanPdfComposer(private val docTitle: String) {
    private val pages = mutableListOf<MutableList<(Canvas) -> Unit>>()
    private var cursorY = PAGE1_TOP
    private var pageTopY = PAGE1_TOP

    private val bgPaint = Paint().apply { color = Color.WHITE }
    private val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_ACCENT }
    private val softFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_ACCENT_SOFT }
    private val rulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_RULE; strokeWidth = 0.75f }
    private val accentRulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_ACCENT; strokeWidth = 1.6f }

    private val tagPaint = textPaint(8.5f, COLOR_ACCENT, bold = true)
    private val titlePaint = textPaint(20f, COLOR_INK, bold = true)
    private val metaPaint = textPaint(9f, COLOR_MUTED, bold = false)
    private val secNumPaint = textPaint(11f, COLOR_ACCENT, bold = true)
    private val secTitlePaint = textPaint(12.5f, COLOR_INK, bold = true)
    private val subheadPaint = textPaint(10.5f, Color.parseColor("#134E45"), bold = true)
    private val bodyPaint = textPaint(9.8f, COLOR_BODY, bold = false)
    private val treePaint = textPaint(9.2f, COLOR_BODY, bold = false, mono = true)
    private val headerFooterPaint = textPaint(8.2f, COLOR_MUTED, bold = false)
    private val pageNumPaint = textPaint(8.2f, COLOR_ACCENT, bold = true).apply { textAlign = Paint.Align.RIGHT }

    private val currentPage: MutableList<(Canvas) -> Unit> get() = pages.last()

    fun compose(sections: List<PlanSection>) {
        pages.add(mutableListOf())
        drawFirstPageHeader(sections.size)
        if (sections.isEmpty()) {
            val emptyLayout = buildLayout("暂无规划内容", metaPaint, CONTENT_W.toInt(), 1.4f)
            val y = cursorY + 8f
            currentPage.add { drawStaticLayout(it, emptyLayout, MARGIN_X, y) }
            return
        }
        sections.forEachIndexed { index, section -> composeSection(index, section) }
    }

    fun renderTo(pdf: PdfDocument) {
        val total = pages.size
        val shortTitle = TextUtils.ellipsize(docTitle, headerFooterPaint, CONTENT_W - 72f, TextUtils.TruncateAt.END).toString()
        pages.forEachIndexed { idx, ops ->
            val page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, idx + 1).create())
            val canvas = page.canvas
            canvas.drawRect(0f, 0f, PAGE_W.toFloat(), PAGE_H.toFloat(), bgPaint)
            if (idx > 0) drawRunningHeader(canvas, shortTitle)
            ops.forEach { it(canvas) }
            drawFooter(canvas, idx + 1, total)
            pdf.finishPage(page)
        }
    }

    private fun newPage() {
        pages.add(mutableListOf())
        pageTopY = RUNNING_TOP
        cursorY = RUNNING_TOP
    }

    private fun drawFirstPageHeader(sectionCount: Int) {
        val topY = cursorY
        val titleLayout = buildLayout(docTitle, titlePaint, CONTENT_W.toInt(), 1.2f)
        val meta = "项目规划书 · 共 $sectionCount 章"
        currentPage.add { c ->
            c.drawRect(MARGIN_X, topY, MARGIN_X + CONTENT_W, topY + 2.8f, accentPaint)
            c.drawText("PROJECT PLAN  ·  项目规划书", MARGIN_X, topY + 17f, tagPaint)
            drawStaticLayout(c, titleLayout, MARGIN_X, topY + 25f)
            val metaY = topY + 25f + titleLayout.height + 13f
            c.drawText(meta, MARGIN_X, metaY, metaPaint)
            val ruleY = metaY + 9f
            c.drawLine(MARGIN_X, ruleY, MARGIN_X + CONTENT_W, ruleY, rulePaint)
            c.drawLine(MARGIN_X, ruleY, MARGIN_X + 54f, ruleY, accentRulePaint)
        }
        cursorY = topY + 25f + titleLayout.height + 34f
    }

    private fun composeSection(index: Int, section: PlanSection) {
        val numText = String.format(Locale.US, "%02d", index + 1)
        val rawTitle = section.title.trim()
        val cleanTitle = rawTitle.replace(NUM_PREFIX, "").ifEmpty { rawTitle.ifEmpty { "未命名章节" } }
        val badgeW = 28f
        val titleW = (CONTENT_W - badgeW - 8f).toInt().coerceAtLeast(1)
        val titleLayout = buildLayout(cleanTitle, secTitlePaint, titleW, 1.25f)
        val headerH = maxOf(20f, titleLayout.height.toFloat()) + 10f
        val blocks = parseBodyBlocks(section.body)
        val topGap = if (cursorY > pageTopY) 11f else 0f
        val firstKeepH = blocks.firstOrNull { it.layout != null }?.layout?.let { l ->
            l.getLineBottom(minOf(2, l.lineCount) - 1).toFloat()
        } ?: 0f
        val totalSectionH = topGap + headerH + blocks.sumOf { it.height.toDouble() }.toFloat()
        val fullPageH = CONTENT_BOTTOM - RUNNING_TOP
        val remaining = CONTENT_BOTTOM - cursorY
        val isShort = totalSectionH <= fullPageH * 0.58f
        if (cursorY > pageTopY && ((isShort && totalSectionH > remaining) || (topGap + headerH + firstKeepH > remaining))) {
            newPage()
        } else {
            cursorY += topGap
        }
        val hy = cursorY
        currentPage.add { c ->
            c.drawRoundRect(RectF(MARGIN_X, hy, MARGIN_X + badgeW, hy + 18f), 3f, 3f, softFillPaint)
            c.drawText(numText, MARGIN_X + 6.5f, hy + 13f, secNumPaint)
            drawStaticLayout(c, titleLayout, MARGIN_X + badgeW + 8f, hy + 1f)
            val lineY = hy + maxOf(20f, titleLayout.height.toFloat()) + 4f
            c.drawLine(MARGIN_X, lineY, MARGIN_X + CONTENT_W, lineY, rulePaint)
        }
        cursorY += headerH
        blocks.forEach { placeBlock(it) }
    }

    private fun parseBodyBlocks(body: String): List<BodyBlock> {
        val lines = body.replace("\r\n", "\n").replace('\r', '\n').replace("\t", "    ").split('\n')
        return lines.map { line ->
            if (line.isBlank()) {
                BodyBlock("", bodyPaint, CONTENT_W.toInt(), 1f, 0f, 0f, 5f, false, null)
            } else if (line.any { it in TREE_CHARS }) {
                val w = (CONTENT_W - 8f).toInt().coerceAtLeast(1)
                BodyBlock(line, treePaint, w, 1.25f, 8f, 0f, 1.5f, false, buildLayout(line, treePaint, w, 1.25f))
            } else {
                val bullet = BULLET_REGEX.matchEntire(line)
                if (bullet != null) {
                    val indent = (bullet.groupValues[1].length * 4.5f).coerceAtMost(48f) + 12f
                    val text = bullet.groupValues[3]
                    val w = (CONTENT_W - indent).toInt().coerceAtLeast(1)
                    BodyBlock(text, bodyPaint, w, 1.42f, indent, 0f, 3.5f, true, buildLayout(text, bodyPaint, w, 1.42f))
                } else {
                    val leading = line.takeWhile { it == ' ' || it == '　' }
                    val trimmed = line.drop(leading.length)
                    val isSubhead = leading.isEmpty() && (SUBHEAD_REGEX.containsMatchIn(trimmed) || (trimmed.length <= 22 && (trimmed.endsWith('：') || trimmed.endsWith(':'))))
                    val text = if (isSubhead) trimmed.replace(Regex("^#{1,4}\\s+"), "") else trimmed
                    val indent = (leading.fold(0) { acc, ch -> acc + if (ch == '　') 2 else 1 } * 4.5f).coerceAtMost(48f)
                    val paint = if (isSubhead) subheadPaint else bodyPaint
                    val mult = if (isSubhead) 1.3f else 1.45f
                    val w = (CONTENT_W - indent).toInt().coerceAtLeast(1)
                    BodyBlock(text, paint, w, mult, indent, if (isSubhead) 3.5f else 0f, if (isSubhead) 2.5f else 4f, false, buildLayout(text, paint, w, mult))
                }
            }
        }
    }

    private fun placeBlock(block: BodyBlock) {
        val layout = block.layout
        if (layout == null) {
            if (cursorY > pageTopY && cursorY + block.gapAfter <= CONTENT_BOTTOM) cursorY += block.gapAfter
            return
        }
        if (cursorY > pageTopY && block.gapBefore > 0f && cursorY + block.gapBefore < CONTENT_BOTTOM) {
            cursorY += block.gapBefore
        }
        var startLine = 0
        while (startLine < layout.lineCount) {
            val avail = CONTENT_BOTTOM - cursorY
            val firstLineH = (layout.getLineBottom(startLine) - layout.getLineTop(startLine)).toFloat()
            if (firstLineH > avail && cursorY > pageTopY) {
                newPage()
                continue
            }
            var endLine = startLine + 1
            while (endLine < layout.lineCount && (layout.getLineBottom(endLine) - layout.getLineTop(startLine)).toFloat() <= avail - 0.5f) {
                endLine++
            }
            val drawLayout = if (startLine == 0 && endLine == layout.lineCount) {
                layout
            } else {
                val s = layout.getLineStart(startLine)
                val e = layout.getLineEnd(endLine - 1)
                val part = if (s < e) block.text.substring(s, e).trimEnd('\n') else ""
                if (part.isEmpty()) null else buildLayout(part, block.paint, block.width, block.lineMult)
            }
            if (drawLayout != null) {
                val y = cursorY
                val x = MARGIN_X + block.indentX
                val drawDot = block.isBullet && startLine == 0
                currentPage.add { c ->
                    if (drawDot) c.drawCircle(x - 6.5f, y + 6.5f, 1.8f, accentPaint)
                    drawStaticLayout(c, drawLayout, x, y)
                }
                cursorY += drawLayout.height.toFloat()
            }
            startLine = endLine
            if (startLine < layout.lineCount) newPage()
        }
        if (cursorY + block.gapAfter <= CONTENT_BOTTOM) cursorY += block.gapAfter
    }

    private fun drawRunningHeader(canvas: Canvas, shortTitle: String) {
        canvas.drawText(shortTitle, MARGIN_X, 32f, headerFooterPaint)
        canvas.drawText("项目规划书", MARGIN_X + CONTENT_W, 32f, TextPaint(headerFooterPaint).apply { textAlign = Paint.Align.RIGHT })
        canvas.drawLine(MARGIN_X, 38f, MARGIN_X + CONTENT_W, 38f, rulePaint)
    }

    private fun drawFooter(canvas: Canvas, pageNum: Int, totalPages: Int) {
        canvas.drawLine(MARGIN_X, FOOTER_RULE_Y, MARGIN_X + CONTENT_W, FOOTER_RULE_Y, rulePaint)
        canvas.drawText("灵构 · 项目规划书", MARGIN_X, FOOTER_TEXT_Y, headerFooterPaint)
        canvas.drawText("第 $pageNum / $totalPages 页", MARGIN_X + CONTENT_W, FOOTER_TEXT_Y, pageNumPaint)
    }
}

private fun textPaint(size: Float, color: Int, bold: Boolean, mono: Boolean = false): TextPaint =
    TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = size
        this.color = color
        val family = if (mono) Typeface.MONOSPACE else Typeface.SANS_SERIF
        typeface = Typeface.create(family, if (bold) Typeface.BOLD else Typeface.NORMAL)
    }

private fun buildLayout(text: String, paint: TextPaint, width: Int, lineMult: Float): StaticLayout =
    StaticLayout.Builder.obtain(text, 0, text.length, paint, width.coerceAtLeast(1))
        .setAlignment(Layout.Alignment.ALIGN_NORMAL)
        .setLineSpacing(0f, lineMult)
        .setIncludePad(false)
        .setBreakStrategy(Layout.BREAK_STRATEGY_SIMPLE)
        .setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NONE)
        .build()

private fun drawStaticLayout(canvas: Canvas, layout: StaticLayout, x: Float, y: Float) {
    canvas.save()
    canvas.translate(x, y)
    layout.draw(canvas)
    canvas.restore()
}
