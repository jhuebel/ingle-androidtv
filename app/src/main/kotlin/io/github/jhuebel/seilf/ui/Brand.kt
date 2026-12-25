package io.github.jhuebel.seilf.ui

import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import kotlin.math.PI
import kotlin.math.sin

private val Ink = Color(0xFF060C1E)
private val ShelfWood = Color(0xFFB48C3C)
private val Teal = Color(0xFF5CA8A0)
private val Brick = Color(0xFFC85A4A)

/** Spine colours in turn; the dot at the foot of each book takes the next colour along. */
private val BookColours = listOf(Gold, Cream, Teal, Brick)

private class Book(val x: Float, val top: Float, val width: Float)

// Positions are in the design's own units: the shelf runs 250..1910, and the books stand on y = 1010.
private val Books = listOf(
    Book(330f, 560f, 150f), Book(505f, 440f, 120f), Book(650f, 620f, 170f), Book(845f, 500f, 130f),
    Book(1000f, 380f, 160f), Book(1185f, 560f, 120f), Book(1330f, 470f, 150f), Book(1505f, 590f, 125f),
)

/** The logo: a shelf of books on a woven knot, drawn to scale so it stays sharp at any size. */
@Composable
fun ShelfLogo(modifier: Modifier = Modifier) {
    Canvas(modifier.aspectRatio(1660f / 800f)) {
        val k = size.width / 1660f
        // the books are centred on the shelf: the first design drew them a little to the left
        fun at(x: Float, y: Float) = Offset((x + 100f - 250f) * k, (y - 370f) * k)
        val base = 1010f
        Books.forEachIndexed { i, b ->
            val body = BookColours[i % 4]; val dot = BookColours[(i + 1) % 4]
            val tl = at(b.x, b.top); val sz = Size(b.width * k, (base - b.top) * k)
            drawRoundRect(Ink, tl - Offset(4 * k, 4 * k), Size(sz.width + 8 * k, sz.height + 8 * k), CornerRadius(20 * k))
            drawRoundRect(body, tl, sz, CornerRadius(16 * k))
            drawRoundRect(Ink, at(b.x + b.width * .18f, b.top + 70f), Size(b.width * .64f * k, 30f * k), CornerRadius(12 * k))
            drawCircle(dot, 14f * k, at(b.x + b.width / 2, base - 66f))
        }
        val shelfLeft = (250f - 250f) * k
        drawRoundRect(Ink, Offset(shelfLeft, (base - 370f) * k - 3 * k), Size(1660f * k, 42f * k), CornerRadius(21 * k))
        drawRoundRect(ShelfWood, Offset(shelfLeft + 3 * k, (base - 370f) * k), Size(1654f * k, 36f * k), CornerRadius(18 * k))
        plait(20f * k, 1640f * k, (base + 110f - 370f) * k, 30f * k, 120f * k, 20f * k)
    }
}

/** Two strands woven over and under each other, drawn as a border or a shelf edge. */
private fun DrawScope.plait(x0: Float, x1: Float, cy: Float, amp: Float, period: Float, width: Float) {
    fun strand(sign: Float, from: Float = x0, to: Float = x1): Path {
        val p = Path(); var x = from; var first = true
        while (x <= to) {
            val y = cy + sign * amp * sin(2 * PI * (x - x0) / period).toFloat()
            if (first) { p.moveTo(x, y); first = false } else p.lineTo(x, y)
            x += 2f
        }
        return p
    }
    fun stroke(path: Path, colour: Color) {
        drawPath(path, Ink, style = Stroke(width * 1.5f, cap = StrokeCap.Round))
        drawPath(path, colour, style = Stroke(width, cap = StrokeCap.Round))
    }
    stroke(strand(-1f), Cream)
    stroke(strand(1f), Gold)
    var n = 0; var x = x0 + period / 2
    while (x < x1 - 4f) {
        if (n % 2 == 0) stroke(strand(-1f, x - width * .9f, x + width * .9f), Cream)   // the cream strand passes over
        n++; x += period / 2
    }
}

/** The left side of the sign-in and user screens: the shelf, the name and a line about the app. */
@Composable
fun BrandPanel(modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        ShelfLogo(Modifier.fillMaxWidth(0.8f))
        Spacer(Modifier.height(12.dp))
        Text("Seilf", style = MaterialTheme.typography.displayMedium, color = Cream, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(2.dp))
        Text("Audiobook Player", style = MaterialTheme.typography.titleMedium, color = Gold)
        Spacer(Modifier.height(8.dp))
        Text("Your Audiobookshelf library, on the big screen", color = Muted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(0.8f))
    }
}
