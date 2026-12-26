package io.github.jhuebel.ingle.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import coil.imageLoader
import coil.request.ImageRequest
import io.github.jhuebel.ingle.NowPlaying

/** One glow: its size, and where its top-left corner is at each point of a long loop. Places are for a 1920 by 1080 screen. */
class Blob(val size: Float, val seconds: Float, val keys: List<Float>, val places: List<Pair<Float, Float>>)

/**
 * The screensaver Afterglow: a very blurry lava lamp in colours from the book's cover. Four soft
 * glows roam the whole screen on long slow paths, leave it at times so the middle goes black too,
 * and fade to true black at the edges so an OLED screen has most of its pixels off. The book
 * drifts through as in Mirrie Dancers. The Roku app has the same paths in Afterglow.xml.
 */
object Glow {
    val blobs = listOf(
        Blob(700f, 260f, listOf(0f, .25f, .5f, .7f, 1f), listOf(100f to 100f, 1350f to 500f, 1800f to -300f, -700f to 80f, 100f to 100f)),
        Blob(600f, 300f, listOf(0f, .25f, .5f, .65f, 1f), listOf(1400f to 50f, 150f to 620f, -600f to 200f, 1700f to 750f, 1400f to 50f)),
        Blob(800f, 340f, listOf(0f, .3f, .7f, 1f), listOf(1500f to 250f, 250f to -800f, 650f to 850f, 1500f to 250f)),
        Blob(560f, 380f, listOf(0f, .3f, .55f, .7f, 1f), listOf(400f to 700f, 1500f to 900f, -300f to 500f, 900f to -600f, 400f to 700f)),
    )

    /** Where a blob's top-left corner is [second] seconds in: a straight line between its places, round and round. */
    fun place(blob: Blob, second: Float): Pair<Float, Float> {
        val t = (second % blob.seconds) / blob.seconds
        val i = (blob.keys.indexOfLast { it <= t }).coerceIn(0, blob.keys.size - 2)
        val f = (t - blob.keys[i]) / (blob.keys[i + 1] - blob.keys[i])
        val a = blob.places[i]; val b = blob.places[i + 1]
        return (a.first + (b.first - a.first) * f) to (a.second + (b.second - a.second) * f)
    }
}

@Composable
fun Afterglow(now: NowPlaying? = null) {
    val context = LocalContext.current
    var colors by remember { mutableStateOf(Palette.forScreensaver(emptyList())) }
    // a book (playing or paused) lends its colours; with none, the theme's own are used
    LaunchedEffect(now?.coverUrl) {
        val url = now?.coverUrl ?: return@LaunchedEffect
        val result = runCatching {
            val request = ImageRequest.Builder(context).data(url).size(16, 16).allowHardware(false).build()
            (context.imageLoader.execute(request).drawable as? android.graphics.drawable.BitmapDrawable)?.bitmap
        }.getOrNull() ?: return@LaunchedEffect
        val small = android.graphics.Bitmap.createScaledBitmap(result, 16, 16, true)
        val pixels = IntArray(256).also { small.getPixels(it, 0, 16, 0, 0, 16, 16) }
        colors = Palette.forScreensaver(Palette.pick(pixels, 16, 16))
    }
    var elapsed by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val start = withFrameNanos { it }
        while (true) withFrameNanos { elapsed = (it - start) / 1e9f }
    }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        Canvas(Modifier.fillMaxSize()) {
            val k = size.width / 1920f
            Glow.blobs.forEachIndexed { i, blob ->
                val (x, y) = Glow.place(blob, elapsed)
                val radius = blob.size * k / 2
                val centre = Offset(x * k + radius, y * k + radius)
                if (centre.x + radius < 0 || centre.y + radius < 0 || centre.x - radius > size.width || centre.y - radius > size.height) return@forEachIndexed
                val colour = colors[i % colors.size]
                drawCircle(
                    Brush.radialGradient(
                        0f to colour.copy(alpha = 0.85f), 0.45f to colour.copy(alpha = 0.4f), 1f to Color.Transparent,
                        center = centre, radius = radius,
                    ),
                    radius, centre,
                )
            }
            // fades the glow to black before it reaches the edges and corners
            drawRect(Brush.radialGradient(
                0f to Color.Transparent, 0.55f to Color.Transparent, 1f to Color.Black,
                center = Offset(size.width / 2, size.height / 2), radius = size.width * 0.58f,
            ))
        }
        DriftingBook(elapsed, now)
    }
}
