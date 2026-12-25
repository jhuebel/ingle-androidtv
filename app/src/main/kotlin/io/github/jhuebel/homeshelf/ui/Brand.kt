package io.github.jhuebel.homeshelf.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text

private val Cream = Color(0xFFF4EFE0)

/** The app icon's shelf of books, drawn to scale from the icon's own coordinates. */
@Composable
fun ShelfLogo(modifier: Modifier = Modifier) {
    // x, top, width, colour of each book; all stand on the shelf at y = 265 (icon units, cropped to 90..450 by 61..276)
    class B(val x: Float, val top: Float, val w: Float, val c: Long)
    val books = listOf(
        B(118f, 116f, 52f, 0xFFFFD34E), B(178f, 76f, 42f, 0xFF4A8BCB), B(228f, 141f, 58f, 0xFFF4EFE0),
        B(294f, 96f, 46f, 0xFFFFD34E), B(348f, 61f, 54f, 0xFF4A8BCB), B(410f, 126f, 42f, 0xFFD96B63),
    )
    Canvas(modifier.aspectRatio(360f / 215f)) {
        val k = size.width / 360f
        fun at(x: Float, y: Float) = Offset((x - 90f) * k, (y - 61f) * k)
        books.forEach { b ->
            val x = b.x; val top = b.top; val w = b.w; val c = b.c
            val color = Color(c)
            drawRoundRect(color, at(x, top), Size(w * k, (265f - top) * k), CornerRadius(5 * k))
            drawRoundRect(Color(0xFF14110D), at(x + w * 0.15f, top + 22f), Size(w * 0.7f * k, 8f * k), CornerRadius(4 * k))
        }
        drawRoundRect(Cream, at(90f, 264f), Size(360f * k, 12f * k), CornerRadius(6 * k))
    }
}

/** The left side of the sign-in and user screens: the shelf, the name and a line about the app. */
@Composable
fun BrandPanel(modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        ShelfLogo(Modifier.fillMaxWidth(0.7f))
        Spacer(Modifier.height(20.dp))
        Text("Homeshelf", style = MaterialTheme.typography.displayMedium, color = Cream)
        Spacer(Modifier.height(6.dp))
        Text("Your Audiobookshelf library, on the big screen", color = Muted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(0.8f))
    }
}
