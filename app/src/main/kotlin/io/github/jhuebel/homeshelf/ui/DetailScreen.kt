package io.github.jhuebel.homeshelf.ui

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
import io.github.jhuebel.homeshelf.AppViewModel
import io.github.jhuebel.homeshelf.data.*

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DetailScreen(model: AppViewModel, itemId: String) {
    var book by remember(itemId) { mutableStateOf<Book?>(null) }
    var error by remember(itemId) { mutableStateOf("") }
    var reload by remember { mutableIntStateOf(0) }
    val first = remember { FocusRequester() }
    val baseUrl = model.api.baseUrl

    LaunchedEffect(itemId, reload) {
        try { book = model.api.book(itemId) } catch (e: ApiError) { error = describe(e) }
    }
    val b = book
    Box(Modifier.fillMaxSize()) {
        Wash(Books.coverUrl(baseUrl, itemId, 4))
        if (b == null) {
            Text(error.ifEmpty { "Loading..." }, color = if (error.isEmpty()) Muted else Amber, modifier = Modifier.padding(48.dp))
        } else {
            val m = b.media.metadata
            val actions = Books.actionsFor(b.userMediaProgress, b)
            Row(Modifier.fillMaxSize().padding(start = 40.dp, end = 32.dp, top = 28.dp), horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                Cover(Books.coverUrl(baseUrl, itemId, 600), 230.dp)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(m.title, style = MaterialTheme.typography.headlineMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (m.seriesName.isNotEmpty()) Text(Books.seriesFromText(m.seriesName), color = Amber, fontSize = 15.sp)
                    Text(m.authorName, fontSize = 16.sp)
                    if (m.narratorName.isNotEmpty()) Text("Read by ${m.narratorName}", color = Muted, fontSize = 13.sp)
                    Text(listOfNotNull(m.publishedYear?.takeIf { it.isNotEmpty() }, Books.durationText(b.media.duration)).joinToString("   -   "), color = Muted, fontSize = 13.sp)
                    val line = Books.progressLine(b.userMediaProgress, b.media.duration)
                    if (line.isNotEmpty()) Text(line, color = Amber, fontSize = 13.sp)
                    Spacer(Modifier.height(6.dp))
                    Text(Books.plainText(m.description), color = Muted, fontSize = 13.sp, lineHeight = 17.sp, maxLines = 6, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(10.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        actions.forEachIndexed { i, action ->
                            TvButton(action.title, { model.perform(itemId, action) { reload++ } }, if (i == 0) Modifier.focusRequester(first) else Modifier)
                        }
                    }
                }
            }
        }
    }
    LaunchedEffect(b != null) { if (b != null) runCatching { first.requestFocus() } }
}
