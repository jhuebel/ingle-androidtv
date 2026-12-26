package io.github.jhuebel.ingle.ui

import androidx.compose.ui.graphics.Color
import kotlin.math.abs
import kotlin.math.min

/** Picks a few vivid colours from a small picture (a book cover) for Afterglow. The Roku app does the same in Palette.bs. */
object Palette {
    /** The theme's own gold, blue and green, for covers with too few colours. */
    val fallback = listOf(Color(0xFF8A6A2A), Color(0xFFD6AE5C), Color(0xFF2F5E8F), Color(0xFF2E6B4A))

    private class Cell(val r: Float, val g: Float, val b: Float, val hue: Float, val saturation: Float, val value: Float)

    /** [pixels] is ARGB, row by row. The picture is cut into a 4 by 4 grid, each cell averaged, and the most colourful cells that differ from each other are chosen. */
    fun pick(pixels: IntArray, width: Int, height: Int, wanted: Int = 4): List<Color> {
        val columns = min(4, width); val rows = min(4, height)
        if (columns < 1 || rows < 1) return emptyList()
        val cells = mutableListOf<Cell>()
        for (row in 0 until rows) for (column in 0 until columns) {
            var r = 0L; var g = 0L; var b = 0L; var n = 0
            for (y in row * height / rows until (row + 1) * height / rows)
                for (x in column * width / columns until (column + 1) * width / columns) {
                    val p = pixels[y * width + x]
                    r += (p shr 16) and 255; g += (p shr 8) and 255; b += p and 255; n++
                }
            if (n > 0) cells += describe(r.toFloat() / n, g.toFloat() / n, b.toFloat() / n)
        }
        val chosen = mutableListOf<Cell>()
        val remaining = cells.toMutableList()
        while (chosen.size < wanted && remaining.isNotEmpty()) {
            val best = remaining.indices
                .filter { remaining[it].saturation >= 0.25f && remaining[it].value >= 0.2f }
                .maxByOrNull { remaining[it].saturation * remaining[it].value } ?: break
            val candidate = remaining.removeAt(best)
            if (chosen.none { hueGap(candidate.hue, it.hue) < 28f }) chosen += candidate
        }
        return chosen.map { Color(it.r / 255f, it.g / 255f, it.b / 255f) }
    }

    /** The cover's colours, topped up with the theme's when it gives fewer than three. */
    fun forScreensaver(found: List<Color>): List<Color> =
        (found + fallback).let { if (found.size >= 3) found else it.take(maxOf(3, found.size)) }

    private fun describe(r: Float, g: Float, b: Float): Cell {
        val top = maxOf(r, g, b); val bottom = minOf(r, g, b); val span = top - bottom
        val saturation = if (top > 0) span / top else 0f
        var hue = when {
            span <= 0f -> 0f
            top == r -> 60f * ((g - b) / span)
            top == g -> 60f * ((b - r) / span + 2)
            else -> 60f * ((r - g) / span + 4)
        }
        if (hue < 0) hue += 360f
        val value = top / 255f
        // dim: never brighter than about 65 percent
        val scale = if (value > 0.65f) 0.65f / value else 1f
        return Cell(r * scale, g * scale, b * scale, hue, saturation, value)
    }

    private fun hueGap(a: Float, b: Float): Float = abs(a - b).let { if (it > 180f) 360f - it else it }
}
