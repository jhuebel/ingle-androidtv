package io.github.jhuebel.ingle.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.LocalContentColor
import androidx.tv.material3.Text
import io.github.jhuebel.ingle.AppViewModel
import io.github.jhuebel.ingle.data.Books
import io.github.jhuebel.ingle.player.PlayState

/**
 * A slim bar along the bottom of the browsing screens while a book is loaded: cover, title, where
 * it is up to, and a play/pause button. Down from a screen reaches it; OK on the bar opens the player.
 */
@Composable
fun MiniPlayer(model: AppViewModel) {
    val p = model.player
    val book = p.book ?: return
    Row(
        Modifier.fillMaxWidth().height(64.dp).background(SidebarBg).padding(horizontal = 14.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        FocusSurface({ model.open(io.github.jhuebel.ingle.ui.Route.Player) }, Modifier.weight(1f).fillMaxHeight()) {
            Row(Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Cover(book.coverUrl, 44.dp)
                Column(Modifier.weight(1f)) {
                    Text(book.title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        when (p.state) {
                            PlayState.Loading -> "Loading..."
                            PlayState.Paused -> "Paused   -   " + p.chapterTitle
                            else -> p.chapterTitle
                        }.trimEnd(' ', '-'),
                        fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(Books.formatTime(p.time) + " / " + Books.formatTime(p.duration), fontSize = 12.sp, maxLines = 1)
            }
            // how far through the book, along the foot of the bar
            val fraction = if (p.duration > 0) (p.time / p.duration).toFloat().coerceIn(0f, 1f) else 0f
            Box(Modifier.align(Alignment.BottomStart).fillMaxWidth(fraction).height(3.dp).background(LocalContentColor.current))
        }
        FocusSurface({ p.toggle() }, Modifier.size(48.dp).clip(CircleShape)) {
            Box(Modifier.size(48.dp), Alignment.Center) { GlyphIcon(if (p.state == PlayState.Paused) Glyph.Play else Glyph.Pause, 24.dp) }
        }
    }
}
