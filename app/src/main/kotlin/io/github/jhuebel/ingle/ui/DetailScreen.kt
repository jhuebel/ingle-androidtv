package io.github.jhuebel.ingle.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import io.github.jhuebel.ingle.AppViewModel
import io.github.jhuebel.ingle.R
import io.github.jhuebel.ingle.data.*

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DetailScreen(model: AppViewModel, itemId: String) {
    var book by remember(itemId) { mutableStateOf<Book?>(null) }
    var error by remember(itemId) { mutableStateOf("") }
    var reload by remember { mutableIntStateOf(0) }
    val first = remember { FocusRequester() }
    val check = remember { FocusRequester() }
    var keepOnCheck by remember { mutableStateOf(false) }
    var focused by remember { mutableIntStateOf(0) }
    val baseUrl = model.api.baseUrl

    LaunchedEffect(itemId, reload) {
        try { book = model.api.book(itemId) } catch (e: ApiError) { error = describe(e) }
    }
    val b = book
    Box(Modifier.fillMaxSize()) {
        Wash(Books.coverUrl(baseUrl, itemId, 4))
        if (b == null) {
            Text(error.ifEmpty { "Loading..." }, color = if (error.isEmpty()) Muted else Gold, modifier = Modifier.padding(48.dp))
        } else {
            val m = b.media.metadata
            // the book in the player counts as started even before the server has saved a place
            val player = model.player
            val saved = Books.withLive(b.userMediaProgress, player.book?.itemId?.takeIf { player.active }, itemId, player.time)
            val actions = Books.actionsFor(saved, b)
            // every action with an icon is a round button in one row under the cover
            val shown = actions.filter { it.icon != null }
            Row(Modifier.fillMaxSize().padding(start = 40.dp, end = 32.dp, top = 24.dp), horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                Column(Modifier.width(380.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Cover(Books.coverUrl(baseUrl, itemId, 800), 340.dp)
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        shown.forEachIndexed { i, action ->
                            val (base, accent) = iconRes(action.icon!!)
                            val mod = when {
                                i == 0 -> Modifier.focusRequester(first)
                                else -> Modifier
                            }.let { if (action.icon == Books.Icon.CHECK) it.focusRequester(check) else it }
                            RoundIconButton(base, accent, {
                                if (action is Books.Action.MarkFinished || action is Books.Action.MarkNotStarted) keepOnCheck = true
                                model.perform(itemId, action) { reload++ }
                            }, mod, done = action.done, onFocus = { focused = i })
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(shown.getOrNull(focused)?.title ?: "", color = Muted, fontSize = 17.sp, maxLines = 1)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(m.title, style = MaterialTheme.typography.headlineMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (m.seriesName.isNotEmpty()) Text(Books.seriesFromText(m.seriesName), color = Gold, fontSize = 15.sp)
                    Text(m.authorName, fontSize = 16.sp)
                    if (m.narratorName.isNotEmpty()) Text("Read by ${m.narratorName}", color = Muted, fontSize = 13.sp)
                    Text(listOfNotNull(m.publishedYear?.takeIf { it.isNotEmpty() }, Books.durationText(b.media.duration)).joinToString("   -   "), color = Muted, fontSize = 13.sp)
                    val line = Books.progressLine(saved, b.media.duration)
                    if (line.isNotEmpty()) Text(line, color = Gold, fontSize = 13.sp)
                    Spacer(Modifier.height(6.dp))
                    Text(Books.plainText(m.description), color = Muted, fontSize = 13.sp, lineHeight = 17.sp, maxLines = 12, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
    // after marking the book, focus stays on the tick when the screen reloads; otherwise it starts on Play
    LaunchedEffect(b) {
        if (b != null) {
            val target = if (keepOnCheck) check else first
            keepOnCheck = false
            runCatching { target.requestFocus() }.onFailure { runCatching { first.requestFocus() } }
        }
    }
}

private fun iconRes(icon: Books.Icon): Pair<Int, Int> = when (icon) {
    Books.Icon.PLAY -> R.drawable.nav_play to R.drawable.nav_play_acc
    Books.Icon.RESTART -> R.drawable.nav_restart to R.drawable.nav_restart_acc
    Books.Icon.SERIES -> R.drawable.nav_series to R.drawable.nav_series_acc
    Books.Icon.AUTHORS -> R.drawable.nav_authors to R.drawable.nav_authors_acc
    Books.Icon.PLUS -> R.drawable.nav_plus to R.drawable.nav_plus_acc
    Books.Icon.CHECK -> R.drawable.nav_check to R.drawable.nav_check_acc
}
