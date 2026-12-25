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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val Ink = Color(0xFF060C1E)
private val Walnut = Color(0xFF5B3A1E)

/** Leather: oxblood, chestnut, tan and forest green, in turn. The spine bands are gilt (Gold). */
private val Leather = listOf(Color(0xFF7C2B30), Color(0xFF8A5A2E), Color(0xFFB98A52), Color(0xFF2F5E48))

private class Book(val x: Float, val top: Float, val width: Float)

// Positions are in the design's own units: the shelf runs 250..1910, and the books stand on y = 1010.
private val Books = listOf(
    Book(330f, 560f, 150f), Book(505f, 440f, 120f), Book(650f, 620f, 170f), Book(845f, 500f, 130f),
    Book(1000f, 380f, 160f), Book(1185f, 560f, 120f), Book(1330f, 470f, 150f), Book(1505f, 590f, 125f),
)

/** The logo: leather-bound books on a walnut shelf above a small trefoil knot, drawn to scale so it stays sharp at any size. */
@Composable
fun ShelfLogo(modifier: Modifier = Modifier) {
    Canvas(modifier.aspectRatio(1660f / 800f)) {
        val k = size.width / 1660f
        // the books are centred on the shelf: the first design drew them a little to the left
        fun at(x: Float, y: Float) = Offset((x + 100f - 250f) * k, (y - 370f) * k)
        val base = 1010f
        Books.forEachIndexed { i, b ->
            val c = Leather[i % 4]
            val tl = at(b.x, b.top); val sz = Size(b.width * k, (base - b.top) * k)
            drawRoundRect(Ink, tl - Offset(4 * k, 4 * k), Size(sz.width + 8 * k, sz.height + 8 * k), CornerRadius(20 * k))
            drawRoundRect(c, tl, sz, CornerRadius(16 * k))
            // a soft sheen down the left side
            drawRoundRect(lerp(c, Color.White, .12f), at(b.x + b.width * .08f, b.top) + Offset(0f, 12 * k),
                Size(b.width * .18f * k, sz.height - 24 * k), CornerRadius(10 * k))
            // gilt bands at the head and foot of the spine
            val bandSize = Size(b.width * .76f * k, 11 * k)
            for (dy in listOf(46f, 72f)) drawRect(Gold, at(b.x + b.width * .12f, b.top + dy), bandSize)
            for (dy in listOf(118f, 92f)) drawRect(Gold, at(b.x + b.width * .12f, base - dy), bandSize)
            // a panel pressed into the leather
            val pTop = b.top + 100f; val pBottom = base - 140f
            drawRoundRect(lerp(c, Color.Black, .38f), at(b.x + b.width * .14f, pTop), Size(b.width * .72f * k, (pBottom - pTop) * k),
                CornerRadius(6 * k), style = Stroke(5 * k))
        }
        val shelfY = (base - 370f) * k
        drawRoundRect(Ink, Offset(0f, shelfY - 3 * k), Size(1660f * k, 42f * k), CornerRadius(21 * k))
        drawRoundRect(Walnut, Offset(3 * k, shelfY), Size(1654f * k, 36f * k), CornerRadius(18 * k))
        drawRect(lerp(Walnut, Color.White, .18f), Offset(26 * k, shelfY + 6 * k), Size(1608f * k, 5 * k))
        knotBand(20f * k, 1640f * k, (base + 110f - 370f) * k, 36f * k, 10f * k)
    }
}

/** Two thin gold lines with a small cream trefoil knot between them, under the shelf. */
private fun DrawScope.knotBand(x0: Float, x1: Float, cy: Float, r: Float, w: Float) {
    val mid = (x0 + x1) / 2; val gap = r * 2f
    fun stroke(path: Path, colour: Color, width: Float) {
        drawPath(path, Ink, style = Stroke(width * 1.55f, cap = StrokeCap.Round))
        drawPath(path, colour, style = Stroke(width, cap = StrokeCap.Round))
    }
    for ((xa, xb) in listOf((x0 + 20f) to (mid - gap), (mid + gap) to (x1 - 20f))) {
        stroke(Path().apply { moveTo(xa, cy); lineTo(xb, cy) }, Gold, w * .8f)
    }
    val knot = Path()
    for (i in 0..200) {
        val t = i * 2 * PI.toFloat() / 200
        val px = mid + r * 1.15f * (sin(t) + 2 * sin(2 * t)) / 3
        val py = cy - r * 1.15f * (cos(t) - 2 * cos(2 * t)) / 3
        if (i == 0) knot.moveTo(px, py) else knot.lineTo(px, py)
    }
    stroke(knot, Cream, w)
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
