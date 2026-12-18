package com.linggou.app.core.util

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import kotlin.math.max
import kotlin.math.sqrt

data class ExtractedPalette(
    val colors: List<String>,
    val ratios: List<Int>,
)

object ColorExtractor {
    fun extract(context: Context, uri: Uri): ExtractedPalette {
        val resolver = context.contentResolver
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, boundsOpts) }

        val maxDim = max(boundsOpts.outWidth, boundsOpts.outHeight).coerceAtLeast(1)
        var sampleSize = 1
        while (maxDim / sampleSize > 96) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val bitmap = resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, decodeOpts)
        } ?: return ExtractedPalette(
            colors = listOf("#F25A1C", "#FDF9F4", "#1A1512", "#F6EFE7"),
            ratios = listOf(40, 25, 20, 15),
        )

        val buckets = HashMap<Int, Long>()
        val width = bitmap.width
        val height = bitmap.height
        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
        bitmap.recycle()

        for (px in pixels) {
            if (Color.alpha(px) < 128) continue
            // Quantize 8-bit RGB to 5-bit per channel for fast color clustering
            val r = (Color.red(px) shr 3) shl 3
            val g = (Color.green(px) shr 3) shl 3
            val b = (Color.blue(px) shr 3) shl 3
            val key = (r shl 16) or (g shl 8) or b
            buckets[key] = (buckets[key] ?: 0L) + 1L
        }

        if (buckets.isEmpty()) {
            return ExtractedPalette(
                colors = listOf("#F25A1C", "#FDF9F4", "#1A1512", "#F6EFE7"),
                ratios = listOf(40, 25, 20, 15),
            )
        }

        val sorted = buckets.entries.sortedByDescending { it.value }
        val chosen = mutableListOf<Pair<Int, Long>>()

        for (threshold in listOf(68.0, 40.0, 18.0, 0.0)) {
            for (entry in sorted) {
                if (chosen.size >= 4) break
                val color = entry.key
                if (chosen.any { it.first == color }) continue
                val distinct = chosen.all { colorDistance(it.first, color) >= threshold }
                if (distinct) {
                    chosen.add(color to entry.value)
                }
            }
            if (chosen.size >= 4) break
        }

        while (chosen.size < 4) {
            val fallback = listOf(0xF25A1C, 0xFDF9F4, 0x1A1512, 0xF6EFE7)[chosen.size]
            chosen.add(fallback to 1L)
        }

        val totalWeight = chosen.sumOf { it.second }.coerceAtLeast(1L).toDouble()
        val rawRatios = chosen.map { ((it.second / totalWeight) * 100.0).toInt().coerceAtLeast(5) }.toMutableList()
        val sum = rawRatios.sum()
        if (sum != 100) {
            rawRatios[0] = (rawRatios[0] + (100 - sum)).coerceAtLeast(5)
        }

        val hexColors = chosen.map { (rgb, _) ->
            String.format("#%06X", rgb and 0xFFFFFF)
        }

        return ExtractedPalette(colors = hexColors, ratios = rawRatios)
    }

    private fun colorDistance(c1: Int, c2: Int): Double {
        val dr = ((c1 shr 16) and 0xFF) - ((c2 shr 16) and 0xFF)
        val dg = ((c1 shr 8) and 0xFF) - ((c2 shr 8) and 0xFF)
        val db = (c1 and 0xFF) - (c2 and 0xFF)
        return sqrt((dr * dr + dg * dg + db * db).toDouble())
    }
}
