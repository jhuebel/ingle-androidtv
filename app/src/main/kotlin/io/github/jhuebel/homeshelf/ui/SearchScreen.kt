package io.github.jhuebel.homeshelf.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.input.KeyboardType
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import io.github.jhuebel.homeshelf.AppViewModel
import io.github.jhuebel.homeshelf.data.*
import kotlinx.coroutines.delay

private const val MIN_LETTERS = 3

@Composable
fun SearchScreen(model: AppViewModel) {
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<SearchResults?>(null) }
    var message by remember { mutableStateOf("Type at least $MIN_LETTERS letters, or press the voice button.") }
    val baseUrl = model.api.baseUrl

    // search shortly after typing stops, and only for the latest text
    LaunchedEffect(query, model.libraryId) {
        val q = query.trim()
        if (q.length < MIN_LETTERS) { results = null; message = "Type at least $MIN_LETTERS letters, or press the voice button."; return@LaunchedEffect }
        delay(400)
        message = "Searching..."
        try {
            val r = model.api.search(model.libraryId, q)
            results = r
            message = if (r.book.isEmpty() && r.series.isEmpty() && r.authors.isEmpty()) "Nothing found for \"$q\"." else ""
        } catch (e: ApiError) { message = describe(e) }
    }

    Column(Modifier.fillMaxSize().padding(start = 32.dp, end = 24.dp, top = 20.dp)) {
        Text("Search", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(8.dp))
        TvTextField("Title, series or author", query, { query = it }, Modifier.fillMaxWidth(0.6f), KeyboardType.Text, autoFocus = true)
        Spacer(Modifier.height(10.dp))
        if (message.isNotEmpty()) Text(message, color = Muted, fontSize = 13.sp)
        val r = results
        if (r != null) LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
            if (r.book.isNotEmpty()) item {
                Section("Books") { items(r.book, key = { it.libraryItem.id }) { hit ->
                    val e = Entry.BookEntry(hit.libraryItem)
                    EntryTile(e, baseUrl, model.marks, 96.dp, onClick = { model.openEntry(e) })
                } }
            }
            if (r.series.isNotEmpty()) item {
                Section("Series") { items(r.series, key = { it.series.id }) { hit ->
                    val e = Entry.SeriesEntry(hit.series.copy(books = hit.books))
                    EntryTile(e, baseUrl, model.marks, 96.dp, onClick = { model.openEntry(e) })
                } }
            }
            if (r.authors.isNotEmpty()) item {
                Section("Authors") { items(r.authors, key = { it.id }) { hit ->
                    val e = Entry.AuthorEntry(Author(hit.id, hit.name, null, hit.numBooks, hit.imagePath))
                    EntryTile(e, baseUrl, model.marks, 96.dp, onClick = { model.openEntry(e) })
                } }
            }
        }
    }
}

@Composable
private fun Section(title: String, row: androidx.compose.foundation.lazy.LazyListScope.() -> Unit) {
    Text(title, color = Muted, fontSize = 14.sp, modifier = Modifier.padding(start = 8.dp, top = 6.dp))
    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp), content = row)
}
