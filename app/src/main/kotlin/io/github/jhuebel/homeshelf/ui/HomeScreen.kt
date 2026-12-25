package io.github.jhuebel.homeshelf.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import io.github.jhuebel.homeshelf.AppViewModel
import io.github.jhuebel.homeshelf.data.*

/** What the header shows about the highlighted entry. */
class Details(
    val title: String, val series: String = "", val people: String = "", val facts: String = "",
    val description: String = "", val coverUrl: String? = null, val washUrl: String? = null, val isAuthor: Boolean = false,
)

fun detailsOf(entry: Entry, baseUrl: String): Details = when (entry) {
    is Entry.BookEntry -> {
        val m = entry.book.media.metadata
        val facts = listOfNotNull(
            m.narratorName.takeIf { it.isNotEmpty() }?.let { "Read by $it" },
            entry.book.media.duration.takeIf { it > 0 }?.let { Books.durationText(it) },
            m.publishedYear?.takeIf { it.isNotEmpty() },
        ).joinToString("   -   ")
        Details(m.title, Books.seriesFromText(m.seriesName), m.authorName, facts, Books.plainText(m.description),
            Books.coverUrl(baseUrl, entry.book.id, 600), Books.coverUrl(baseUrl, entry.book.id, 4))
    }
    is Entry.SeriesEntry -> {
        val first = entry.series.books.firstOrNull()
        Details(entry.series.name, "", Books.authorsOf(entry.series.books), "${entry.series.books.size} books",
            Books.plainText(entry.series.description), first?.let { Books.coverUrl(baseUrl, it.id, 600) }, first?.let { Books.coverUrl(baseUrl, it.id, 4) })
    }
    is Entry.AuthorEntry -> Details(entry.author.name, "", "", "${entry.author.numBooks} books", Books.plainText(entry.author.description),
        Books.authorImageUrl(baseUrl, entry.author.id, 600).takeIf { entry.author.imagePath != null }, null, isAuthor = true)
    is Entry.CollectionEntry -> {
        val first = entry.collection.books.firstOrNull()
        Details(entry.collection.name, "", "", "${entry.collection.books.size} books", Books.plainText(entry.collection.description),
            first?.let { Books.coverUrl(baseUrl, it.id, 600) }, first?.let { Books.coverUrl(baseUrl, it.id, 4) })
    }
}

/** The details of the highlighted book, series or author, across the top of home. */
@Composable
fun DetailsHeader(d: Details?, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().height(160.dp), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
        if (d != null) {
            if (d.isAuthor) AuthorPhoto(d.coverUrl, d.title, 150.dp) else Cover(d.coverUrl.orEmpty(), 150.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(d.title, style = MaterialTheme.typography.headlineSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (d.series.isNotEmpty()) Text(d.series, color = Amber, fontSize = 13.sp, maxLines = 1)
                if (d.people.isNotEmpty()) Text(d.people, fontSize = 14.sp, maxLines = 1)
                if (d.facts.isNotEmpty()) Text(d.facts, color = Muted, fontSize = 12.sp, maxLines = 1)
                if (d.description.isNotEmpty()) Text(d.description, color = Muted, fontSize = 12.sp, lineHeight = 16.sp, maxLines = 4, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** An entry as a tile on a shelf or in a grid. */
@Composable
fun EntryTile(
    entry: Entry, baseUrl: String, marks: Map<String, Books.Mark>, size: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit, modifier: Modifier = Modifier, onLongClick: (() -> Unit)? = null, label: String? = null,
) {
    when (entry) {
        is Entry.BookEntry -> Tile(label ?: entry.name, size, onClick, modifier, onLongClick) {
            Cover(Books.coverUrl(baseUrl, entry.book.id, 300), size, marks[entry.book.id])
        }
        is Entry.SeriesEntry -> {
            val ids = entry.series.books.map { it.id }
            Tile("${entry.name}  (${ids.size})", size, onClick, modifier, onLongClick) {
                Cover(ids.firstOrNull()?.let { Books.coverUrl(baseUrl, it, 300) }.orEmpty(), size, Books.seriesProgress(ids, marks))
            }
        }
        is Entry.AuthorEntry -> Tile(if (entry.author.numBooks > 0) "${entry.name}  (${entry.author.numBooks})" else entry.name, size, onClick, modifier, onLongClick) {
            AuthorPhoto(Books.authorImageUrl(baseUrl, entry.author.id).takeIf { entry.author.imagePath != null }, entry.name, size)
        }
        is Entry.CollectionEntry -> {
            val first = entry.collection.books.firstOrNull()
            Tile("${entry.name}  (${entry.collection.books.size})", size, onClick, modifier, onLongClick) {
                Cover(first?.let { Books.coverUrl(baseUrl, it.id, 300) }.orEmpty(), size)
            }
        }
    }
}

/** Open whatever an entry leads to. */
fun AppViewModel.openEntry(entry: Entry) = when (entry) {
    is Entry.BookEntry -> open(Route.Detail(entry.id))
    is Entry.SeriesEntry -> open(Route.Grid(GridKind.Books, entry.name, "sequence", Books.filterValue("series", entry.id), seriesName = entry.name))
    is Entry.AuthorEntry -> open(Route.Grid(GridKind.Books, entry.name, filter = Books.filterValue("authors", entry.id)))
    is Entry.CollectionEntry -> open(Route.Grid(GridKind.CollectionBooks, entry.name, collectionId = entry.id))
}

@Composable
fun HomeScreen(model: AppViewModel) {
    var shelves by remember(model.libraryId) { mutableStateOf<List<HomeShelf>?>(null) }
    var error by remember(model.libraryId) { mutableStateOf("") }
    var shown by remember { mutableStateOf<Details?>(null) }
    val first = remember { FocusRequester() }
    val baseUrl = model.api.baseUrl

    LaunchedEffect(model.libraryId) {
        if (model.libraryId.isEmpty()) return@LaunchedEffect
        model.refreshMarks()
        try { shelves = model.api.shelves(model.libraryId) } catch (e: ApiError) { error = describe(e) }
    }

    Box(Modifier.fillMaxSize()) {
        Wash(shown?.washUrl)
        Column(Modifier.fillMaxSize().padding(start = 48.dp, end = 32.dp, top = 24.dp)) {
            DetailsHeader(shown)
            Spacer(Modifier.height(8.dp))
            val list = shelves
            when {
                model.loadError.isNotEmpty() -> Text(model.loadError, color = Amber)
                error.isNotEmpty() -> Text(error, color = Amber)
                list == null -> Text("Loading...", color = Muted)
                list.isEmpty() -> Text("Nothing to show yet.", color = Muted)
                else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
                    itemsIndexed(list, key = { _, s -> s.title }) { row, shelf ->
                        Text(shelf.title, fontSize = 15.sp, color = Muted, modifier = Modifier.padding(start = 8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)) {
                            itemsIndexed(shelf.entries, key = { _, e -> e.id }) { col, entry ->
                                EntryTile(
                                    entry, baseUrl, model.marks, 104.dp, onClick = { model.openEntry(entry) },
                                    modifier = (if (row == 0 && col == 0) Modifier.focusRequester(first) else Modifier)
                                        .onFocusChanged { if (it.isFocused || it.hasFocus) shown = detailsOf(entry, baseUrl) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
    LaunchedEffect(shelves) { if (!shelves.isNullOrEmpty()) runCatching { first.requestFocus() } }
}
