package io.github.jhuebel.ingle.ui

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

private val Ink = Color(0xFF05090F)
private val Walnut = Color(0xFF5B3A1E)

/** Black Watch: navy, forest green, black-green and a lighter slate blue, in turn. The spine bands are gilt (Gold). */
private val Leather = listOf(Color(0xFF213A66), Color(0xFF224E38), Color(0xFF14221E), Color(0xFF3A5480))

private class Book(val x: Float, val top: Float, val width: Float)

// Positions are in the design's own units: the shelf runs 250..1910, and the books stand on y = 1010.
private val Books = listOf(
    Book(330f, 560f, 150f), Book(505f, 440f, 120f), Book(650f, 620f, 170f), Book(845f, 500f, 130f),
    Book(1000f, 380f, 160f), Book(1185f, 560f, 120f), Book(1330f, 470f, 150f), Book(1505f, 590f, 125f),
)

/** The logo: a gold thistle between two thin gold lines above Black Watch books on a walnut shelf, drawn to scale so it stays sharp at any size. */
@Composable
fun ShelfLogo(modifier: Modifier = Modifier) {
    Canvas(modifier.aspectRatio(1660f / 875f)) {
        val k = size.width / 1660f
        // the books stand 175 units down, to leave room above them for the thistle
        fun at(x: Float, y: Float) = Offset((x - 150f) * k, (y - 370f + 175f) * k)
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
        val shelfY = (base - 370f + 175f) * k
        drawRoundRect(Ink, Offset(0f, shelfY - 3 * k), Size(1660f * k, 42f * k), CornerRadius(21 * k))
        drawRoundRect(Walnut, Offset(3 * k, shelfY), Size(1654f * k, 36f * k), CornerRadius(18 * k))
        drawRect(lerp(Walnut, Color.White, .18f), Offset(26 * k, shelfY + 6 * k), Size(1608f * k, 5 * k))
        thistleBand(20f * k, 1640f * k, 85f * k, k)
    }
}

/** Two thin gold lines with a gold thistle between them, above the books. */
private fun DrawScope.thistleBand(x0: Float, x1: Float, cy: Float, k: Float) {
    val mid = (x0 + x1) / 2; val gap = 95f * k
    fun stroke(a: Offset, b: Offset, width: Float, colour: Color) = drawLine(colour, a, b, width, StrokeCap.Round)
    for ((xa, xb) in listOf((x0 + 20f * k) to (mid - gap), (mid + gap) to (x1 - 20f * k))) {
        stroke(Offset(xa, cy), Offset(xb, cy), 7f * k * 1.55f, Ink); stroke(Offset(xa, cy), Offset(xb, cy), 7f * k, Gold)
    }
    thistle(mid, cy + 50f * k, 56f * k)
}

/** A thistle in one flat colour: stem, two spiky leaves, a crosshatched bulb and a fan of petals. [by] is the foot of the stem, [u] its unit size. */
private fun DrawScope.thistle(cx: Float, by: Float, u: Float) {
    fun p(x: Float, y: Float) = Offset(cx + x * u, by + y * u)
    drawLine(Gold, p(0f, 0f), p(0f, -1.1f), .13f * u, StrokeCap.Round)
    for (s in listOf(-1f, 1f)) {
        val leaf = Path().apply {
            val pts = listOf(p(0f, -.3f), p(s * .35f, -.75f), p(s * .75f, -.95f), p(s * .55f, -.62f), p(s * .8f, -.55f), p(s * .4f, -.38f), p(s * .2f, -.15f))
            moveTo(pts[0].x, pts[0].y); pts.drop(1).forEach { lineTo(it.x, it.y) }; close()
        }
        drawPath(leaf, Gold)
    }
    drawOval(Gold, p(-.42f, -1.5f), Size(.84f * u, .55f * u))
    for (i in -3..3) {   // crosshatch on the bulb, in the background colour
        drawLine(Night, p(i * .13f - .2f, -1.45f), p(i * .13f + .2f, -1.0f), .03f * u)
        drawLine(Night, p(i * .13f + .2f, -1.45f), p(i * .13f - .2f, -1.0f), .03f * u)
    }
    for (a in -62..62 step 11) {   // the tuft
        val r = a * PI.toFloat() / 180f
        drawLine(Gold, p(sin(r) * .1f, -1.5f), p(sin(r) * .72f, -1.5f - cos(r) * .62f), .11f * u, StrokeCap.Round)
    }
}

/** The left side of the sign-in and user screens: the shelf, the name and a line about the app. */
@Composable
fun BrandPanel(modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        ShelfLogo(Modifier.fillMaxWidth(0.8f))
        Spacer(Modifier.height(12.dp))
        Text("Ingle", style = MaterialTheme.typography.displayMedium, color = Cream, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        Text("Audiobook Player", style = MaterialTheme.typography.titleMedium, color = Gold)
        Spacer(Modifier.height(8.dp))
        Text("Your Audiobookshelf library, on the big screen", color = Muted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(0.8f))
    }
}
