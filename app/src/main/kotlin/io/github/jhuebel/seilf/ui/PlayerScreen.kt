package io.github.jhuebel.seilf.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.LocalContentColor
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import io.github.jhuebel.seilf.AppViewModel
import io.github.jhuebel.seilf.data.*
import io.github.jhuebel.seilf.player.PlayState
import kotlinx.coroutines.launch

enum class Glyph { Play, Pause, Previous, Next, Back10, Forward30 }

/** A transport icon, drawn on a 24-unit grid in the colour of the button it sits on. */
@Composable
fun GlyphIcon(glyph: Glyph, size: Dp, color: Color = LocalContentColor.current) {
    val measurer = rememberTextMeasurer()
    Canvas(Modifier.size(size)) {
        val k = this.size.width / 24f
        fun pt(x: Float, y: Float) = Offset(x * k, y * k)
        fun tri(a: Offset, b: Offset, c: Offset) = drawPath(Path().apply { moveTo(a.x, a.y); lineTo(b.x, b.y); lineTo(c.x, c.y); close() }, color)
        when (glyph) {
            Glyph.Play -> tri(pt(7f, 4f), pt(7f, 20f), pt(20f, 12f))
            Glyph.Pause -> { drawRect(color, pt(6f, 5f), Size(4.2f * k, 14f * k)); drawRect(color, pt(13.8f, 5f), Size(4.2f * k, 14f * k)) }
            Glyph.Previous -> { drawRect(color, pt(5f, 5f), Size(2.6f * k, 14f * k)); tri(pt(19f, 5f), pt(19f, 19f), pt(8.5f, 12f)) }
            Glyph.Next -> { drawRect(color, pt(16.4f, 5f), Size(2.6f * k, 14f * k)); tri(pt(5f, 5f), pt(5f, 19f), pt(15.5f, 12f)) }
            Glyph.Back10, Glyph.Forward30 -> {
                val forward = glyph == Glyph.Forward30
                val c = pt(12f, 13.5f)
                scale(if (forward) -1f else 1f, 1f, pivot = c) {
                    // a nearly closed circle with an arrowhead where it opens, turning back
                    drawArc(color, -120f, 300f, false, pt(4f, 5.5f), Size(16f * k, 16f * k), style = Stroke(2.1f * k, cap = StrokeCap.Round))
                    tri(pt(3.2f, 4.2f), pt(10.5f, 3.2f), pt(7.2f, 9.8f))
                }
                val text = measurer.measure(if (forward) "30" else "10", TextStyle(fontSize = (7.4f * k / density).sp, fontWeight = FontWeight.Bold, color = color))
                drawText(text, topLeft = Offset(c.x - text.size.width / 2f, c.y - text.size.height / 2f))
            }
        }
    }
}

private enum class Sheet { None, Chapters, Speed, Sleep, Bookmarks }

private val sleepChoices = listOf("Off" to 0, "5 minutes" to 5, "10 minutes" to 10, "15 minutes" to 15, "30 minutes" to 30, "45 minutes" to 45, "60 minutes" to 60, "End of chapter" to -1)

@Composable
fun PlayerScreen(model: AppViewModel) {
    val p = model.player
    val book = p.book
    var sheet by remember { mutableStateOf(Sheet.None) }
    val playFocus = remember { FocusRequester() }
    BackHandler(sheet == Sheet.None) { model.back() }
    // focus lands on play/pause, and comes back to it when a list closes
    LaunchedEffect(sheet, p.state == PlayState.Idle) { if (sheet == Sheet.None) runCatching { playFocus.requestFocus() } }

    Box(Modifier.fillMaxSize()) {
        Wash(book?.let { Books.coverUrl(model.api.baseUrl, it.itemId, 4) })
        Row(Modifier.fillMaxSize().padding(start = 48.dp, end = 40.dp, top = 36.dp, bottom = 28.dp), horizontalArrangement = Arrangement.spacedBy(36.dp)) {
            Box(Modifier.width(290.dp)) { if (book != null) Cover(book.coverUrl, 290.dp) }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(book?.title ?: "Loading...", style = MaterialTheme.typography.headlineSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (book != null) {
                    Text(book.author, fontSize = 18.sp)
                    if (book.series.isNotEmpty()) Text(book.series, color = Gold, fontSize = 16.sp)
                    if (book.badges.isNotEmpty()) Text(book.badges, color = Muted, fontSize = 14.sp)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    when (p.state) {
                        PlayState.Loading -> "Loading..."
                        PlayState.Finished -> "Finished"
                        PlayState.Error -> p.error
                        else -> p.chapterTitle
                    },
                    fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = if (p.state == PlayState.Error) Gold else Cream, maxLines = 2,
                )
                Spacer(Modifier.height(2.dp))
                Progress(p.time, p.duration)
                Spacer(Modifier.height(14.dp))
                when (p.state) {
                    PlayState.Error -> Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        TvButton("Try again", { p.retry() }, Modifier.focusRequester(playFocus))
                        TvButton("Close", { model.back() })
                    }
                    PlayState.Finished -> Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        val next = p.next
                        if (next != null) TvButton("Play next: " + next.title.take(36), { model.play(next.id, null) }, Modifier.focusRequester(playFocus))
                        TvButton("Close", { model.back() }, if (next == null) Modifier.focusRequester(playFocus) else Modifier)
                    }
                    else -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Round(Glyph.Previous, 56.dp, { p.previousChapter() })
                            Round(Glyph.Back10, 64.dp, { p.skip(-10.0) })
                            Round(if (p.state == PlayState.Paused) Glyph.Play else Glyph.Pause, 80.dp, { p.toggle() }, Modifier.focusRequester(playFocus))
                            Round(Glyph.Forward30, 64.dp, { p.skip(30.0) })
                            Round(Glyph.Next, 56.dp, { p.nextChapter() })
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Chip(PlayMath.speedText(p.speed) + " Speed", { sheet = Sheet.Speed })
                            Chip("Chapters", { if (book?.chapters.isNullOrEmpty()) model.showToast("This book has no chapters") else sheet = Sheet.Chapters })
                            Chip("Bookmarks", { sheet = Sheet.Bookmarks })
                            Chip(sleepLabel(p.sleepMode, p.sleepLeft), { sheet = Sheet.Sleep })
                            Chip("Stop", { model.stopPlaying() })
                        }
                    }
                }
            }
        }
        when (sheet) {
            Sheet.Chapters -> book?.let { b ->
                val now = PlayMath.chapterIndex(b.chapters, p.time).coerceAtLeast(0)
                ChoicePanel("Chapters", b.chapters.map { it.title.ifEmpty { "Chapter" } + "   " + Books.formatTime(it.start) }, { p.seekTo(b.chapters[it].start); sheet = Sheet.None }, { sheet = Sheet.None }, now)
            }
            Sheet.Speed -> ChoicePanel("Speed", PlayMath.speeds.map { PlayMath.speedText(it) }, { p.useSpeed(PlayMath.speeds[it]); sheet = Sheet.None }, { sheet = Sheet.None },
                PlayMath.speeds.indexOfFirst { Math.abs(it - p.speed) < 0.01 }.coerceAtLeast(0))
            Sheet.Sleep -> ChoicePanel("Sleep timer", sleepChoices.map { it.first }, { p.setSleep(sleepChoices[it].second); sheet = Sheet.None }, { sheet = Sheet.None },
                sleepChoices.indexOfFirst { it.second == p.sleepMode }.coerceAtLeast(0))
            Sheet.Bookmarks -> BookmarkSheet(model) { sheet = Sheet.None }
            Sheet.None -> {}
        }
    }
}

private fun sleepLabel(mode: Int, left: Int): String = when {
    mode == 0 -> "Sleep timer"
    mode < 0 -> "Sleep: end of chapter"
    else -> "Sleep: " + Books.formatTime(left.toDouble()) + " left"
}

@Composable
private fun Round(glyph: Glyph, size: Dp, onClick: () -> Unit, modifier: Modifier = Modifier) {
    FocusSurface(onClick, modifier.size(size).clip(CircleShape)) { Box(Modifier.size(size), Alignment.Center) { GlyphIcon(glyph, size * 0.5f) } }
}

@Composable
private fun Progress(time: Double, duration: Double) {
    Column(Modifier.fillMaxWidth().padding(end = 24.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(Panel)) {
            Box(Modifier.fillMaxWidth(if (duration > 0) (time / duration).toFloat().coerceIn(0f, 1f) else 0f).fillMaxHeight().background(Gold))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(Books.formatTime(time), color = Muted, fontSize = 14.sp)
            Text(Books.durationText((duration - time).coerceAtLeast(0.0)) + " left", color = Muted, fontSize = 14.sp)
            Text("-" + Books.formatTime((duration - time).coerceAtLeast(0.0)), color = Muted, fontSize = 14.sp)
        }
    }
}

/** Bookmarks for the book: add one at the current place, go to one, or delete one. */
@Composable
private fun BookmarkSheet(model: AppViewModel, close: () -> Unit) {
    val p = model.player
    val scope = rememberCoroutineScope()
    var list by remember { mutableStateOf<List<Bookmark>?>(null) }
    var picked by remember { mutableStateOf<Bookmark?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    // the place to bookmark is fixed when Add is chosen, while the name is typed
    var naming by remember { mutableStateOf<Double?>(null) }
    var name by remember { mutableStateOf("") }
    LaunchedEffect(reload) { list = try { p.bookmarks() } catch (e: ApiError) { model.showToast(describe(e)); close(); null } }
    val l = list ?: return
    val one = picked
    val at = naming
    if (at != null) {
        Panel("New bookmark at " + Books.formatTime(at), { naming = null }) {
            TvTextField("Name (leave blank to use the time)", name, { name = it }, Modifier.fillMaxWidth(), autoFocus = true)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TvButton("Save", {
                    scope.launch { try { p.addBookmark(name, at); model.showToast("Bookmark added"); naming = null; reload++ } catch (e: ApiError) { model.showToast(describe(e)) } }
                })
                TvButton("Cancel", { naming = null })
            }
        }
    } else if (one != null) {
        ChoicePanel(one.title.ifEmpty { "Bookmark" }, listOf("Go there", "Delete"), { i ->
            if (i == 0) { p.seekTo(one.time); close() }
            else scope.launch { try { p.deleteBookmark(one); picked = null; reload++ } catch (e: ApiError) { model.showToast(describe(e)) } }
        }, { picked = null })
    } else {
        ChoicePanel("Bookmarks", listOf("Add a bookmark here") + l.map { if (it.title.startsWith("Bookmark at")) it.title else it.title.ifEmpty { "Bookmark" } + "   " + Books.formatTime(it.time) }, { i ->
            if (i == 0) { name = ""; naming = p.time }
            else picked = l[i - 1]
        }, close)
    }
}

/** A small button for the row of extras under the controls. */
@Composable
private fun Chip(text: String, onClick: () -> Unit) {
    FocusSurface(onClick) { Text(text, Modifier.padding(horizontal = 14.dp, vertical = 9.dp), fontSize = 14.sp, maxLines = 1) }
}
