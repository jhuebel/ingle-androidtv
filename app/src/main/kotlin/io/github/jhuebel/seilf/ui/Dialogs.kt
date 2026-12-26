package io.github.jhuebel.seilf.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.focusGroup
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import io.github.jhuebel.seilf.AppViewModel
import io.github.jhuebel.seilf.data.*

/** A centred panel over a dimmed screen. Back closes it. */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun Panel(title: String, onClose: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    BackHandler(onBack = onClose)
    // focus stays inside: the arrow keys must not reach what is dimmed behind the panel
    Box(
        Modifier.fillMaxSize().background(Color(0xCC05090F))
            .focusProperties { exit = { FocusRequester.Cancel } }.focusGroup(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.widthIn(min = 360.dp, max = 560.dp).heightIn(max = 480.dp).background(Surf, androidx.compose.foundation.shape.RoundedCornerShape(16.dp)).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleLarge, color = Gold, maxLines = 2)
            Spacer(Modifier.height(4.dp))
            content()
        }
    }
}

/** A list of choices in a [Panel]; the first (or [focusIndex]) starts selected. */
@Composable
fun ChoicePanel(title: String, choices: List<String>, onChoose: (Int) -> Unit, onClose: () -> Unit, focusIndex: Int = 0, note: String = "") {
    val start = remember { FocusRequester() }
    Panel(title, onClose) {
        if (note.isNotEmpty()) Text(note, color = Muted)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp), contentPadding = PaddingValues(4.dp)) {
            itemsIndexed(choices) { i, text ->
                FocusSurface({ onChoose(i) }, Modifier.fillMaxWidth().let { if (i == focusIndex) it.focusRequester(start) else it }) {
                    Text(text, Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp))
                }
            }
        }
    }
    LaunchedEffect(Unit) { runCatching { start.requestFocus() } }
}

/** What you can do with a book: play, go to its series or author, mark it. Loads the book first. */
@Composable
fun BookOptions(model: AppViewModel, bookId: String, onClose: () -> Unit) {
    var book by remember(bookId) { mutableStateOf<Book?>(null) }
    LaunchedEffect(bookId) { try { book = model.api.book(bookId) } catch (e: ApiError) { model.showToast(describe(e)); onClose() } }
    val b = book ?: return
    val actions = Books.actionsFor(b.userMediaProgress, b)
    ChoicePanel(b.title, actions.map { it.title }, { onClose(); model.perform(bookId, actions[it]) }, onClose)
}
