package com.linggou.app.feature.project

import com.linggou.app.core.network.DynamicBlock
import kotlin.math.roundToInt

private data class DynFractionCell(
    val x: Double,
    val y: Double,
    val w: Double,
    val h: Double,
)

internal fun dynComputeSlots(
    layout: String,
    content: DynSvgRect,
    blocks: List<DynamicBlock>,
    wide: Boolean,
    templateCode: String?,
): List<DynSvgRect> {
    val count = blocks.size
    if (count <= 0 || content.w <= 0 || content.h <= 0) return emptyList()
    if (count == 1) return listOf(content)
    return when (layout) {
        DYN_SVG_LAYOUT_GRID -> dynGridSlots(content, count, wide)
        DYN_SVG_LAYOUT_FEED -> dynFeedSlots(content, blocks, wide, templateCode)
        DYN_SVG_LAYOUT_SIDEBAR -> dynSidebarSlots(content, blocks, wide)
        DYN_SVG_LAYOUT_SPLIT -> dynSplitSlots(content, count, wide, templateCode)
        DYN_SVG_LAYOUT_DETAIL -> dynDetailSlots(content, count, wide, blocks)
        DYN_SVG_LAYOUT_CENTER -> dynCenterSlots(content, count, wide)
        else -> dynFeedSlots(content, blocks, wide, templateCode)
    }
}

private fun dynGridSlots(content: DynSvgRect, count: Int, wide: Boolean): List<DynSvgRect> {
    val gap = if (wide) 16 else 10
    val cells: List<DynFractionCell> = if (wide) {
        when (count) {
            2 -> listOf(
                DynFractionCell(0.0, 0.0, 0.62, 1.0),
                DynFractionCell(0.62, 0.0, 0.38, 1.0),
            )

            3 -> listOf(
                DynFractionCell(0.0, 0.0, 0.58, 0.56),
                DynFractionCell(0.58, 0.0, 0.42, 0.56),
                DynFractionCell(0.0, 0.56, 1.0, 0.44),
            )

            4 -> listOf(
                DynFractionCell(0.0, 0.0, 0.60, 0.52),
                DynFractionCell(0.60, 0.0, 0.40, 0.52),
                DynFractionCell(0.0, 0.52, 0.36, 0.48),
                DynFractionCell(0.36, 0.52, 0.64, 0.48),
            )

            5 -> listOf(
                DynFractionCell(0.0, 0.0, 0.44, 0.40),
                DynFractionCell(0.44, 0.0, 0.28, 0.40),
                DynFractionCell(0.72, 0.0, 0.28, 0.40),
                DynFractionCell(0.0, 0.40, 0.56, 0.60),
                DynFractionCell(0.56, 0.40, 0.44, 0.60),
            )

            else -> listOf(
                DynFractionCell(0.0, 0.0, 0.46, 0.50),
                DynFractionCell(0.46, 0.0, 0.27, 0.50),
                DynFractionCell(0.73, 0.0, 0.27, 0.50),
                DynFractionCell(0.0, 0.50, 0.28, 0.50),
                DynFractionCell(0.28, 0.50, 0.28, 0.50),
                DynFractionCell(0.56, 0.50, 0.44, 0.50),
            )
        }
    } else {
        when (count) {
            2 -> listOf(
                DynFractionCell(0.0, 0.0, 1.0, 0.56),
                DynFractionCell(0.0, 0.56, 1.0, 0.44),
            )

            3 -> listOf(
                DynFractionCell(0.0, 0.0, 1.0, 0.46),
                DynFractionCell(0.0, 0.46, 0.50, 0.54),
                DynFractionCell(0.50, 0.46, 0.50, 0.54),
            )

            4 -> listOf(
                DynFractionCell(0.0, 0.0, 0.62, 0.50),
                DynFractionCell(0.62, 0.0, 0.38, 0.50),
                DynFractionCell(0.0, 0.50, 0.42, 0.50),
                DynFractionCell(0.42, 0.50, 0.58, 0.50),
            )

            5 -> listOf(
                DynFractionCell(0.0, 0.0, 1.0, 0.32),
                DynFractionCell(0.0, 0.32, 0.50, 0.32),
                DynFractionCell(0.50, 0.32, 0.50, 0.32),
                DynFractionCell(0.0, 0.64, 0.50, 0.36),
                DynFractionCell(0.50, 0.64, 0.50, 0.36),
            )

            else -> listOf(
                DynFractionCell(0.0, 0.0, 0.50, 0.36),
                DynFractionCell(0.50, 0.0, 0.50, 0.36),
                DynFractionCell(0.0, 0.36, 0.50, 0.32),
                DynFractionCell(0.50, 0.36, 0.50, 0.32),
                DynFractionCell(0.0, 0.68, 0.50, 0.32),
                DynFractionCell(0.50, 0.68, 0.50, 0.32),
            )
        }
    }
    return cells.map { cell -> dynCellToRect(content, cell, gap) }
}

private fun dynCellToRect(content: DynSvgRect, cell: DynFractionCell, gap: Int): DynSvgRect {
    val half = gap / 2.0
    val leftRaw = content.x + content.w * cell.x
    val rightRaw = content.x + content.w * (cell.x + cell.w)
    val topRaw = content.y + content.h * cell.y
    val bottomRaw = content.y + content.h * (cell.y + cell.h)
    val left = (leftRaw + if (cell.x > 0.0001) half else 0.0).roundToInt()
    val right = (rightRaw - if (cell.x + cell.w < 0.9999) half else 0.0).roundToInt()
    val top = (topRaw + if (cell.y > 0.0001) half else 0.0).roundToInt()
    val bottom = (bottomRaw - if (cell.y + cell.h < 0.9999) half else 0.0).roundToInt()
    return DynSvgRect(
        x = left.coerceIn(content.x, content.right),
        y = top.coerceIn(content.y, content.bottom),
        w = (right - left).coerceAtLeast(1),
        h = (bottom - top).coerceAtLeast(1),
    )
}

private fun dynFeedSlots(
    content: DynSvgRect,
    blocks: List<DynamicBlock>,
    wide: Boolean,
    templateCode: String?,
): List<DynSvgRect> {
    val count = blocks.size
    when (templateCode) {
        "MASONRY_2COL" -> return dynTwoColumnMasonry(content, count, wide, gap = if (wide) 18 else 10, staggerStrong = true)
        "LIQUID_4TAB" -> {
            if (!wide) {
                return dynSplitVertical(content, List(count) { 1.0 }, gap = 10)
            }
            return dynTwoColumnMasonry(content, count, wide = true, gap = 16, staggerStrong = false)
        }
    }
    if (!wide) {
        val weights = blocks.map { block -> dynFeedWeight(normalizeDynamicBlockType(block.type)) }
        return dynSplitVertical(content, weights, gap = 10)
    }
    if (count == 2) {
        return dynSplitHorizontal(content, listOf(0.58, 0.42), gap = 18)
    }
    val gap = 16
    val columns = dynSplitHorizontal(content, listOf(1.0, 1.0, 1.0), gap)
    val buckets = List(3) { mutableListOf<Int>() }
    for (index in 0 until count) buckets[index % 3] += index
    val result = arrayOfNulls<DynSvgRect>(count)
    buckets.forEachIndexed { colIndex, bucket ->
        if (bucket.isEmpty()) return@forEachIndexed
        val column = columns[colIndex]
        val rects = when (bucket.size) {
            1 -> listOf(column)
            2 -> {
                val weights = when (colIndex) {
                    0 -> listOf(0.58, 0.42)
                    1 -> listOf(0.42, 0.58)
                    else -> listOf(0.52, 0.48)
                }
                dynSplitVertical(column, weights, gap = 14)
            }

            else -> dynSplitVertical(column, List(bucket.size) { 1.0 }, gap = 12)
        }
        bucket.forEachIndexed { position, blockIndex ->
            result[blockIndex] = rects[position]
        }
    }
    return result.mapIndexed { index, rect -> rect ?: content }
}

private fun dynTwoColumnMasonry(
    content: DynSvgRect,
    count: Int,
    wide: Boolean,
    gap: Int,
    staggerStrong: Boolean,
): List<DynSvgRect> {
    val columns = if (wide) {
        dynSplitHorizontal(content, listOf(1.0, 1.0), gap)
    } else {
        dynSplitHorizontal(content, listOf(1.0, 1.0), gap)
    }
    val buckets = List(2) { mutableListOf<Int>() }
    for (index in 0 until count) buckets[index % 2] += index
    val columnGap = if (wide) 14 else 8
    val result = arrayOfNulls<DynSvgRect>(count)
    buckets.forEachIndexed { colIndex, bucket ->
        if (bucket.isEmpty()) return@forEachIndexed
        val column = columns[colIndex]
        val rects = when (bucket.size) {
            1 -> listOf(column)
            2 -> {
                val weights = if (staggerStrong) {
                    if (colIndex == 0) listOf(0.62, 0.38) else listOf(0.38, 0.62)
                } else {
                    listOf(0.50, 0.50)
                }
                dynSplitVertical(column, weights, gap = columnGap)
            }

            else -> {
                val weights = if (staggerStrong) {
                    if (colIndex == 0) {
                        List(bucket.size) { i -> when (i % 3) { 0 -> 0.42; 1 -> 0.30; else -> 0.28 } }
                    } else {
                        List(bucket.size) { i -> when (i % 3) { 0 -> 0.28; 1 -> 0.40; else -> 0.32 } }
                    }
                } else {
                    List(bucket.size) { 1.0 }
                }
                dynSplitVertical(column, weights, gap = columnGap)
            }
        }
        bucket.forEachIndexed { position, blockIndex ->
            result[blockIndex] = rects[position]
        }
    }
    return result.mapIndexed { index, rect -> rect ?: content }
}

private fun dynFeedWeight(type: String): Double = when (type) {
    "hero" -> 1.16
    "gallery" -> 1.42
    "player" -> 1.28
    "chart" -> 1.20
    "calendar" -> 1.16
    "detail" -> 1.10
    "stats" -> 1.04
    "list" -> 1.04
    "form" -> 1.02
    "filters" -> 0.88
    "action" -> 0.86
    else -> 1.0
}

private fun dynSidebarSlots(
    content: DynSvgRect,
    blocks: List<DynamicBlock>,
    wide: Boolean,
): List<DynSvgRect> {
    if (!wide) {
        val weights = blocks.map { block -> dynFeedWeight(normalizeDynamicBlockType(block.type)) }
        return dynSplitVertical(content, weights, gap = 9)
    }
    val count = blocks.size
    val gap = 16
    val types = blocks.map { block -> normalizeDynamicBlockType(block.type) }
    val filterIndices = types.indices.filter { types[it] == "filters" }
    val galleryIndices = types.indices.filter { types[it] == "gallery" }
    if (filterIndices.isNotEmpty() && galleryIndices.isNotEmpty()) {
        val maxBarH = (content.h * 0.36).toInt().coerceAtLeast(1)
        val barH = (content.h * 0.20).toInt().coerceIn(72, 132).coerceAtMost(maxBarH)
        val restH = (content.h - barH).coerceAtLeast(1)
        val split = dynSplitVertical(content, listOf(barH.toDouble(), restH.toDouble()), gap)
        val toolbar = split[0]
        val main = split[1]
        val result = arrayOfNulls<DynSvgRect>(count)
        if (filterIndices.size == 1) {
            result[filterIndices[0]] = toolbar
        } else {
            val parts = dynSplitHorizontal(toolbar, List(filterIndices.size) { 1.0 }, gap = 12)
            filterIndices.forEachIndexed { position, blockIndex ->
                result[blockIndex] = parts[position]
            }
        }
        val restIndices = types.indices.filter { it !in filterIndices }
        if (restIndices.size == 1) {
            result[restIndices[0]] = main
        } else {
            val weights = restIndices.map { index -> dynFeedWeight(types[index]) }
            val parts = dynSplitVertical(main, weights, gap = 12)
            restIndices.forEachIndexed { position, blockIndex ->
                result[blockIndex] = parts[position]
            }
        }
        return result.mapIndexed { index, rect -> rect ?: content }
    }
    val cells = when (count) {
        2 -> listOf(
            DynFractionCell(0.0, 0.0, 0.64, 1.0),
            DynFractionCell(0.64, 0.0, 0.36, 1.0),
        )

        3 -> listOf(
            DynFractionCell(0.0, 0.0, 1.0, 0.38),
            DynFractionCell(0.0, 0.38, 0.58, 0.62),
            DynFractionCell(0.58, 0.38, 0.42, 0.62),
        )

        4 -> listOf(
            DynFractionCell(0.0, 0.0, 0.58, 0.48),
            DynFractionCell(0.58, 0.0, 0.42, 0.48),
            DynFractionCell(0.0, 0.48, 0.40, 0.52),
            DynFractionCell(0.40, 0.48, 0.60, 0.52),
        )

        5 -> listOf(
            DynFractionCell(0.0, 0.0, 0.32, 0.38),
            DynFractionCell(0.32, 0.0, 0.34, 0.38),
            DynFractionCell(0.66, 0.0, 0.34, 0.38),
            DynFractionCell(0.0, 0.38, 0.58, 0.62),
            DynFractionCell(0.58, 0.38, 0.42, 0.62),
        )

        else -> listOf(
            DynFractionCell(0.0, 0.0, 0.32, 0.44),
            DynFractionCell(0.32, 0.0, 0.34, 0.44),
            DynFractionCell(0.66, 0.0, 0.34, 0.44),
            DynFractionCell(0.0, 0.44, 0.30, 0.56),
            DynFractionCell(0.30, 0.44, 0.26, 0.56),
            DynFractionCell(0.56, 0.44, 0.44, 0.56),
        )
    }
    return cells.take(count).map { cell -> dynCellToRect(content, cell, gap) }
}

private fun dynSplitSlots(
    content: DynSvgRect,
    count: Int,
    wide: Boolean,
    templateCode: String?,
): List<DynSvgRect> {
    val gap = if (wide) 16 else 8
    if (!wide) {
        return dynSplitColumnsEven(content, count, gap)
    }
    if (templateCode == "DESKTOP_3PANE") {
        val colWeights = listOf(0.28, 0.30, 0.42)
        val columns = dynSplitHorizontal(content, colWeights, gap)
        val buckets = List(3) { mutableListOf<Int>() }
        for (index in 0 until count) buckets[index % 3] += index
        val result = arrayOfNulls<DynSvgRect>(count)
        buckets.forEachIndexed { colIndex, bucket ->
            if (bucket.isEmpty()) return@forEachIndexed
            val column = columns[colIndex]
            val rects = if (bucket.size == 1) {
                listOf(column)
            } else {
                dynSplitVertical(column, List(bucket.size) { 1.0 }, gap = 14)
            }
            bucket.forEachIndexed { position, blockIndex ->
                result[blockIndex] = rects[position]
            }
        }
        return result.mapIndexed { index, rect -> rect ?: content }
    }
    return dynSplitColumnsEven(content, count, gap)
}

private fun dynSplitColumnsEven(content: DynSvgRect, count: Int, gap: Int): List<DynSvgRect> {
    val leftCount = (count + 1) / 2
    val rightCount = count - leftCount
    val columns = if (rightCount == 0) listOf(content) else dynSplitHorizontal(content, listOf(1.0, 1.0), gap)
    val result = ArrayList<DynSvgRect>(count)
    val leftRects = if (leftCount == 1) listOf(columns[0]) else dynSplitVertical(columns[0], List(leftCount) { 1.0 }, gap = gap.coerceAtMost(12))
    result += leftRects
    if (rightCount > 0) {
        val rightRects = if (rightCount == 1) listOf(columns[1]) else dynSplitVertical(columns[1], List(rightCount) { 1.0 }, gap = gap.coerceAtMost(12))
        result += rightRects
    }
    return result
}

private fun dynDetailSlots(
    content: DynSvgRect,
    count: Int,
    wide: Boolean,
    blocks: List<DynamicBlock>,
): List<DynSvgRect> {
    if (!wide && count in 2..3 && dynLastBlockIsAction(blocks)) {
        return dynMobileDetailActionSlots(content, count, blocks)
    }
    if (wide) {
        val columns = dynSplitHorizontal(content, listOf(0.58, 0.42), gap = 16)
        val lead = columns[0]
        val restCount = count - 1
        val rightRects = if (restCount == 1) {
            listOf(columns[1])
        } else {
            dynSplitVertical(columns[1], List(restCount) { 1.0 }, gap = 14)
        }
        return listOf(lead) + rightRects
    }
    val gap = 10
    val split = dynSplitVertical(content, listOf(0.46, 0.54), gap)
    val lead = split[0]
    val bottom = split[1]
    return listOf(lead) + dynBottomGridSlots(bottom, count - 1, gap = 8)
}

private fun dynLastBlockIsAction(blocks: List<DynamicBlock>): Boolean {
    val last = blocks.lastOrNull() ?: return false
    return normalizeDynamicBlockType(last.type) == "action"
}

/**
 * 手机 detail 布局且末尾为 action 时：主区与中间列表占主要高度，
 * action 作为底部满宽紧凑操作条，不删除任何块。
 */
private fun dynMobileDetailActionSlots(
    content: DynSvgRect,
    count: Int,
    blocks: List<DynamicBlock>,
): List<DynSvgRect> {
    val gap = 10
    val minBlockH = 48
    val maxActionH = (content.h - gap * (count - 1) - minBlockH * (count - 1)).coerceAtLeast(40)
    val actionH = (content.h * 0.13).roundToInt().coerceIn(64, 88).coerceAtMost(maxActionH)
    val actionTop = content.bottom - actionH
    val action = DynSvgRect(content.x, actionTop, content.w, actionH)
    if (count == 2) {
        val leadH = (actionTop - gap - content.y).coerceAtLeast(1)
        val lead = DynSvgRect(content.x, content.y, content.w, leadH)
        return listOf(lead, action)
    }
    val mainBottom = actionTop - gap
    val mainArea = DynSvgRect(content.x, content.y, content.w, (mainBottom - content.y).coerceAtLeast(2))
    val leadWeight = when (normalizeDynamicBlockType(blocks[0].type)) {
        "player" -> 0.55
        "gallery" -> 0.56
        "chart" -> 0.56
        "hero" -> 0.54
        "list" -> 0.50
        else -> 0.54
    }
    val mains = dynSplitVertical(mainArea, listOf(leadWeight, 1.0 - leadWeight), gap)
    return listOf(mains[0], mains[1], action)
}

private fun dynCenterSlots(content: DynSvgRect, count: Int, wide: Boolean): List<DynSvgRect> {
    val gap = if (wide) 14 else 9
    if (wide) {
        val topWeight = when (count) {
            2 -> 0.70
            3 -> 0.64
            4 -> 0.60
            else -> 0.54
        }
        val split = dynSplitVertical(content, listOf(topWeight, 1.0 - topWeight), gap)
        val lead = split[0]
        val bottom = split[1]
        val restCount = count - 1
        val bottomRects = dynSplitHorizontal(bottom, List(restCount) { 1.0 }, gap = 12)
        return listOf(lead) + bottomRects
    }
    val topWeight = when (count) {
        2 -> 0.58
        3 -> 0.54
        4 -> 0.50
        else -> 0.46
    }
    val split = dynSplitVertical(content, listOf(topWeight, 1.0 - topWeight), gap)
    val lead = split[0]
    val bottom = split[1]
    return listOf(lead) + dynBottomGridSlots(bottom, count - 1, gap = 8)
}

private fun dynBottomGridSlots(area: DynSvgRect, count: Int, gap: Int): List<DynSvgRect> {
    if (count <= 0) return emptyList()
    if (count == 1) return listOf(area)
    if (count == 2) return dynSplitHorizontal(area, listOf(1.0, 1.0), gap)
    val rows = (count + 1) / 2
    val rowWeights = List(rows) { 1.0 }
    val rowRects = dynSplitVertical(area, rowWeights, gap)
    val result = ArrayList<DynSvgRect>(count)
    var index = 0
    for (row in 0 until rows) {
        val remaining = count - index
        if (remaining <= 0) break
        if (remaining == 1) {
            result += rowRects[row]
            index++
        } else {
            val two = dynSplitHorizontal(rowRects[row], listOf(1.0, 1.0), gap)
            result += two[0]
            result += two[1]
            index += 2
        }
    }
    return result
}

private fun dynSplitVertical(rect: DynSvgRect, weights: List<Double>, gap: Int): List<DynSvgRect> {
    if (weights.isEmpty()) return emptyList()
    if (weights.size == 1) return listOf(rect)
    val lengths = dynDistribute(rect.h, weights, gap)
    val result = ArrayList<DynSvgRect>(weights.size)
    var cursor = rect.y
    lengths.forEachIndexed { index, length ->
        result += DynSvgRect(rect.x, cursor, rect.w, length)
        cursor += length
        if (index < lengths.lastIndex) cursor += dynEffectiveGap(rect.h, weights.size, gap)
    }
    return result
}

private fun dynSplitHorizontal(rect: DynSvgRect, weights: List<Double>, gap: Int): List<DynSvgRect> {
    if (weights.isEmpty()) return emptyList()
    if (weights.size == 1) return listOf(rect)
    val lengths = dynDistribute(rect.w, weights, gap)
    val result = ArrayList<DynSvgRect>(weights.size)
    var cursor = rect.x
    lengths.forEachIndexed { index, length ->
        result += DynSvgRect(cursor, rect.y, length, rect.h)
        cursor += length
        if (index < lengths.lastIndex) cursor += dynEffectiveGap(rect.w, weights.size, gap)
    }
    return result
}

private fun dynDistribute(total: Int, weights: List<Double>, rawGap: Int): List<Int> {
    val count = weights.size
    if (count == 1) return listOf(total.coerceAtLeast(1))
    val gap = dynEffectiveGap(total, count, rawGap)
    val available = (total - gap * (count - 1)).coerceAtLeast(count)
    val safeWeights = weights.map { it.coerceAtLeast(0.01) }
    val sum = safeWeights.sum()
    val lengths = ArrayList<Int>(count)
    var used = 0
    for (index in 0 until count - 1) {
        val length = ((available * safeWeights[index]) / sum).roundToInt().coerceAtLeast(1)
        val bounded = length.coerceAtMost(available - used - (count - index - 1))
        lengths += bounded.coerceAtLeast(1)
        used += lengths.last()
    }
    lengths += (available - used).coerceAtLeast(1)
    return lengths
}

private fun dynEffectiveGap(total: Int, count: Int, rawGap: Int): Int {
    if (count <= 1 || total <= 0) return 0
    val maxGap = ((total - count) / (count - 1)).coerceAtLeast(0)
    return rawGap.coerceAtMost(maxGap)
}
