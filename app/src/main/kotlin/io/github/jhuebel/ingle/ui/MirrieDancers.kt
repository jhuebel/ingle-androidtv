package io.github.jhuebel.ingle.ui

import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import androidx.compose.ui.unit.IntSize
import io.github.jhuebel.ingle.NowPlaying
import io.github.jhuebel.ingle.R
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/** When the user last pressed a button, and whether the screensaver is up. */
object Idle {
    var last by mutableLongStateOf(SystemClock.elapsedRealtime())
    var saving by mutableStateOf(false)
    /** How long without a button press before the screensaver starts. */
    var afterMs = 5 * 60_000L
    /** True when a test gave the delay, so the saved setting must not replace it. */
    var delayFixed = false
    /** For testing: the form to start on (a random one when null). */
    var firstForm: Int? = null

    /** Call on every button press. Returns true if the screensaver was showing: that press only wakes the screen. */
    fun touch(): Boolean {
        val was = saving
        saving = false
        last = SystemClock.elapsedRealtime()
        return was
    }
}

/**
 * One picture of the aurora and how it moves. Every picture loops gently: a slow drift (a figure of
 * eight), a sway or a spin, a swelling, and a brightness that comes and goes. A picture with no
 * image is a soft round glow of [tint]. Sizes and places are for a 1920 by 1080 screen. The Roku
 * app has the same table, in source/lib/Aurora.bs.
 */
class Sprite(
    val res: Int?, val w: Int, val h: Int, val cx: Int, val cy: Int,
    val per: Float = 60f, val ax: Float = 0f, val ay: Float = 0f,
    val rot: Float = 0f, val spin: Float = 0f,
    val sx: Float = 0f, val sy: Float = 0f, val sp: Float = 20f,
    val op: Float = 1f, val oa: Float = 0f, val opd: Float = 20f,
    val ph: Float = 0f, val tint: Color = Color.White,
)

/** Mirrie Dancers' six forms, in the order of the reference chart, and the timing of each. */
object Mirrie {
    const val CYCLE = 56f

    /** Fade in over 8 s, hold to 34 s, fade out over 8 s, then rest on black. */
    fun brightness(second: Float): Float {
        fun smooth(x: Float) = x.coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }
        return when {
            second < 8f -> smooth(second / 8f)
            second < 34f -> 1f
            second < 42f -> 1f - smooth((second - 34f) / 8f)
            else -> 0f
        }
    }

    private val green = Color(0xFF37E187)
    private val teal = Color(0xFF28B9C3)
    private val violet = Color(0xFF9A5AD7)

    val forms: List<List<Sprite>> = listOf(
        // banding: long ribbons across the sky
        listOf(
            Sprite(R.drawable.aurora_ribbon_a, 2200, 420, 960, 340, per = 70f, ax = 110f, ay = 30f, rot = 0.05f, sy = 0.12f, sp = 23f, op = 0.9f, oa = 0.1f, opd = 17f),
            Sprite(R.drawable.aurora_ribbon_b, 2200, 420, 960, 560, per = 90f, ax = 140f, ay = 36f, rot = 0.06f, sy = 0.15f, sp = 31f, op = 0.75f, oa = 0.2f, opd = 21f, ph = 2f),
            Sprite(R.drawable.aurora_ribbon_a, 2200, 420, 960, 150, per = 110f, ax = 90f, ay = 20f, rot = 0.04f, sy = 0.1f, sp = 27f, op = 0.5f, oa = 0.2f, opd = 29f, ph = 4f),
        ),
        // beaming: columns rising, flickering like keys on a piano
        listOf(
            Sprite(R.drawable.aurora_beams, 2100, 700, 960, 740, per = 80f, ax = 60f, ay = 10f, sy = 0.18f, sx = 0.03f, sp = 5f, op = 0.75f, oa = 0.25f, opd = 4f),
            Sprite(R.drawable.aurora_beams, 2100, 620, 1010, 780, per = 62f, ax = 80f, ay = 14f, sy = 0.22f, sp = 3f, op = 0.45f, oa = 0.35f, opd = 3f, ph = 3f),
        ),
        // corona: looking up into the rays
        listOf(
            Sprite(R.drawable.aurora_corona, 1500, 1500, 960, 520, spin = 140f, sx = 0.08f, sy = 0.08f, sp = 11f, op = 0.85f, oa = 0.15f, opd = 13f),
            Sprite(R.drawable.aurora_corona, 900, 900, 960, 520, spin = -110f, sx = 0.1f, sy = 0.1f, sp = 7f, op = 0.55f, oa = 0.3f, opd = 9f, ph = 2f),
        ),
        // substorm: the whole sky fills with curling bands
        listOf(
            Sprite(R.drawable.aurora_curl_a, 2200, 420, 960, 200, per = 50f, ax = 160f, ay = 30f, rot = 0.07f, sy = 0.15f, sp = 17f, op = 0.6f, oa = 0.35f, opd = 11f),
            Sprite(R.drawable.aurora_curl_b, 2200, 420, 960, 390, per = 64f, ax = 180f, ay = 34f, rot = 0.08f, sy = 0.18f, sp = 19f, op = 0.6f, oa = 0.35f, opd = 14f, ph = 1.5f),
            Sprite(R.drawable.aurora_curl_a, 2200, 420, 960, 590, per = 58f, ax = 150f, ay = 30f, rot = 0.09f, sy = 0.15f, sp = 23f, op = 0.55f, oa = 0.4f, opd = 9f, ph = 3f),
            Sprite(R.drawable.aurora_curl_b, 2200, 420, 960, 790, per = 72f, ax = 170f, ay = 34f, rot = 0.07f, sy = 0.18f, sp = 21f, op = 0.5f, oa = 0.4f, opd = 12f, ph = 4.5f),
        ),
        // swirling: the bands bend into a vortex
        listOf(
            Sprite(R.drawable.aurora_vortex, 1500, 1500, 900, 540, spin = 80f, sx = 0.05f, sy = 0.05f, sp = 19f, op = 0.9f, oa = 0.1f, opd = 15f),
            Sprite(R.drawable.aurora_vortex, 1000, 1000, 1400, 420, spin = -60f, sx = 0.08f, sy = 0.08f, sp = 13f, op = 0.5f, oa = 0.3f, opd = 11f, ph = 2f),
        ),
        // post-explosion haze: a soft glow that pulses
        listOf(
            Sprite(null, 1300, 1300, 700, 520, per = 90f, ax = 120f, ay = 60f, sx = 0.1f, sy = 0.1f, sp = 14f, op = 0.45f, oa = 0.3f, opd = 8f, tint = green),
            Sprite(null, 1100, 1100, 1300, 420, per = 110f, ax = 140f, ay = 50f, sx = 0.1f, sy = 0.1f, sp = 17f, op = 0.4f, oa = 0.3f, opd = 6f, ph = 2f, tint = teal),
            Sprite(null, 900, 900, 1000, 700, per = 100f, ax = 130f, ay = 70f, sx = 0.12f, sy = 0.12f, sp = 12f, op = 0.3f, oa = 0.25f, opd = 10f, ph = 4f, tint = violet),
            Sprite(null, 800, 800, 500, 300, per = 80f, ax = 100f, ay = 50f, sx = 0.1f, sy = 0.1f, sp = 9f, op = 0.3f, oa = 0.25f, opd = 7f, ph = 5f, tint = green),
        ),
    )
}

/**
 * The screensaver: an aurora drifting across a black screen, taking each form in turn and resting
 * on true black between them, so an OLED screen has most of its pixels off most of the time.
 */
@Composable
fun MirrieDancers(now: NowPlaying? = null) {
    val context = LocalContext.current
    val first = remember { Idle.firstForm ?: (0 until Mirrie.forms.size).random() }
    var elapsed by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val start = withFrameNanos { it }
        while (true) withFrameNanos { elapsed = (it - start) / 1e9f }
    }
    val index = (first + (elapsed / Mirrie.CYCLE).toInt()) % Mirrie.forms.size
    val form = Mirrie.forms[index]
    // the pictures are held only while their form shows
    val images: List<ImageBitmap?> = remember(index) { form.map { s -> s.res?.let { ImageBitmap.imageResource(context.resources, it) } } }
    val fade = Mirrie.brightness(elapsed % Mirrie.CYCLE)
    Box(Modifier.fillMaxSize().background(Color.Black)) {
    Canvas(Modifier.fillMaxSize()) {
        if (fade <= 0f) return@Canvas
        val k = size.width / 1920f
        val tau = (2 * PI).toFloat()
        form.forEachIndexed { i, s ->
            val t = elapsed
            val x = s.cx + s.ax * sin(tau * t / s.per + s.ph)
            val y = s.cy + s.ay * sin(2 * tau * t / s.per + s.ph)
            val rotation = when {
                s.spin != 0f -> 360f * t / s.spin
                else -> Math.toDegrees((s.rot * sin(tau * t / s.per + s.ph)).toDouble()).toFloat()
            }
            val scaleX = 1f + s.sx * sin(tau * t / s.sp + s.ph + 1.3f)
            val scaleY = 1f + s.sy * sin(tau * t / s.sp + s.ph + 1.3f)
            val alpha = ((s.op + s.oa * sin(tau * t / s.opd + s.ph + 2.1f)) * fade).coerceIn(0f, 1f)
            val w = s.w * k
            val h = s.h * k
            withTransform({
                translate(x * k, y * k)
                rotate(rotation, Offset.Zero)
                scale(scaleX, scaleY, Offset.Zero)
            }) {
                val image = images[i]
                if (image != null) {
                    drawImage(image, IntOffset.Zero, IntSize(image.width, image.height), IntOffset((-w / 2).toInt(), (-h / 2).toInt()), IntSize(w.toInt(), h.toInt()), alpha = alpha)
                } else {
                    drawCircle(Brush.radialGradient(listOf(s.tint, Color.Transparent), Offset.Zero, w / 2), radius = w / 2, center = Offset.Zero, alpha = alpha)
                }
            }
        }
    }
    DriftingBook(elapsed, now)
    }
}

/**
 * The book (cover, name, chapter, time left), or the Ingle shelf and the time when none is loaded,
 * appears in one place after another: in for 3 s, there until 28 s, out for 3 s, then dark until a
 * minute has passed.
 */
@Composable
private fun DriftingBook(elapsed: Float, now: NowPlaying?) {
    val phase = elapsed % 60f
    val alpha = when {
        phase < 3f -> phase / 3f
        phase < 28f -> 1f
        phase < 31f -> 1f - (phase - 28f) / 3f
        else -> 0f
    }
    if (alpha <= 0f) return
    val places = listOf(300f to 300f, 760f to 560f, 420f to 200f, 820f to 300f, 360f to 600f)
    val place = places[(elapsed / 60f).toInt() % places.size]
    val context = LocalContext.current
    val time = remember(elapsed.toInt()) { android.text.format.DateFormat.getTimeFormat(context).format(java.util.Date()) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val k = maxWidth / 1920f
        Row(Modifier.offset(k * place.first, k * place.second).alpha(alpha), verticalAlignment = Alignment.CenterVertically) {
            if (now != null) {
                Cover(now.coverUrl, k * 230f)
                Spacer(Modifier.width(k * 40f))
                Column(Modifier.width(k * 560f)) {
                    Text(now.title, color = Cream, fontSize = (k.value * 40f).sp, fontWeight = FontWeight.Bold, maxLines = 2)
                    Text(now.chapter, color = Cream.copy(alpha = 0.7f), fontSize = (k.value * 26f).sp, maxLines = 1)
                    Text(now.left, color = Muted, fontSize = (k.value * 26f).sp, maxLines = 1)
                }
            } else {
                ShelfLogo(Modifier.width(k * 230f))
                Spacer(Modifier.width(k * 40f))
                Text(time, color = Cream, fontSize = (k.value * 96f).sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

/** Starts the screensaver after the idle time, whatever is on screen. */
@Composable
fun IdleWatch() {
    LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.delay(5_000)
            if (!Idle.saving && SystemClock.elapsedRealtime() - Idle.last >= Idle.afterMs) Idle.saving = true
        }
    }
}
