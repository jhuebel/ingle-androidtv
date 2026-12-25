package io.github.jhuebel.homeshelf.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import io.github.jhuebel.homeshelf.AppViewModel
import io.github.jhuebel.homeshelf.data.*

/** A library's books, loaded a page at a time as the user moves down the grid. */
class PagedBooks(private val api: LibraryApi, private val libraryId: String, private val sort: String, private val filter: String?) {
    var total by mutableIntStateOf(-1)
        private set
    val items = mutableStateMapOf<Int, Book>()
    private val asked = HashSet<Int>()
    private val pageSize = 60

    suspend fun ensure(index: Int) {
        val page = index / pageSize
        if (!asked.add(page)) return
        try {
            val r = api.books(libraryId, page, pageSize, sort, filter)
            total = r.total
            r.items.forEachIndexed { i, b -> items[page * pageSize + i] = b }
        } catch (e: ApiError) { asked.remove(page); throw e }
    }
}

@Composable
fun GridScreen(model: AppViewModel, route: Route.Grid) {
    val lib = model.libraryId
    val baseUrl = model.api.baseUrl
    var entries by remember(route, lib) { mutableStateOf<List<Entry>?>(null) }
    var error by remember(route, lib) { mutableStateOf("") }
    val paged = remember(route, lib) { if (route.kind == GridKind.Books) PagedBooks(model.api, lib, route.sort, route.filter) else null }
    var options by remember { mutableStateOf<String?>(null) }
    val first = remember { FocusRequester() }
    val isList = model.libraryView == "list"

    LaunchedEffect(route, lib) {
        if (lib.isEmpty()) return@LaunchedEffect
        try {
            when (route.kind) {
                GridKind.Books -> paged!!.ensure(0)
                GridKind.Series -> entries = model.api.series(lib).map { Entry.SeriesEntry(it) }
                GridKind.Authors -> entries = model.api.authors(lib).map { Entry.AuthorEntry(it) }
                GridKind.Collections -> entries = model.api.collections(lib).map { Entry.CollectionEntry(it) }
                GridKind.CollectionBooks -> entries = model.api.collectionBooks(route.collectionId!!).map { Entry.BookEntry(it) }
            }
        } catch (e: ApiError) { error = describe(e) }
    }

    val total = paged?.total?.takeIf { it >= 0 } ?: entries?.size ?: -1
    fun entryAt(i: Int): Entry? = paged?.items?.get(i)?.let { Entry.BookEntry(it) } ?: entries?.getOrNull(i)

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(start = 32.dp, end = 24.dp, top = 20.dp)) {
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(route.title, style = MaterialTheme.typography.headlineSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                if (total >= 0) Text("$total", color = Muted, fontSize = 14.sp)
            }
            Spacer(Modifier.height(8.dp))
            when {
                error.isNotEmpty() -> Text(error, color = Amber)
                total < 0 -> Text("Loading...", color = Muted)
                total == 0 -> Text(emptyText(route.kind), color = Muted)
                isList -> LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
                    items(total) { i ->
                        LaunchedEffect(i) { paged?.ensure(i) }
                        val entry = entryAt(i)
                        if (entry == null) Spacer(Modifier.height(72.dp)) else EntryRow(entry, baseUrl, model.marks, route.seriesName,
                            onClick = { model.openEntry(entry) }, onLongClick = (entry as? Entry.BookEntry)?.let { { options = it.id } },
                            modifier = if (i == 0) Modifier.focusRequester(first) else Modifier)
                    }
                }
                else -> {
                    val cols = model.gridColumns
                    val size = (760 / cols - 30).dp
                    LazyVerticalGrid(GridCells.Fixed(cols), verticalArrangement = Arrangement.spacedBy(6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp),
                        contentPadding = PaddingValues(bottom = 24.dp, start = 4.dp, end = 4.dp, top = 4.dp)) {
                        items(total) { i ->
                            LaunchedEffect(i) { paged?.ensure(i) }
                            val entry = entryAt(i)
                            if (entry == null) Spacer(Modifier.size(size + 16.dp, size + 54.dp)) else {
                                val number = route.seriesName?.let { Books.sequenceIn((entry as? Entry.BookEntry)?.book?.media?.metadata?.seriesName.orEmpty(), it) }.orEmpty()
                                EntryTile(entry, baseUrl, model.marks, size, onClick = { model.openEntry(entry) },
                                    onLongClick = (entry as? Entry.BookEntry)?.let { { options = it.id } },
                                    label = if (number.isNotEmpty()) "#$number  ${entry.name}" else null,
                                    modifier = if (i == 0) Modifier.focusRequester(first) else Modifier)
                            }
                        }
                    }
                }
            }
        }
        options?.let { id -> BookOptions(model, id) { options = null } }
    }
    LaunchedEffect(total > 0) { if (total > 0) runCatching { first.requestFocus() } }
}

private fun emptyText(kind: GridKind) = when (kind) {
    GridKind.Series -> "This library has no series."
    GridKind.Authors -> "This library has no authors."
    GridKind.Collections -> "This library has no collections."
    else -> "Nothing here."
}

/** One row of the list view: a small cover, the name, what is useful to know, and how far you are. */
@Composable
fun EntryRow(
    entry: Entry, baseUrl: String, marks: Map<String, Books.Mark>, seriesName: String?,
    onClick: () -> Unit, modifier: Modifier = Modifier, onLongClick: (() -> Unit)? = null,
) {
    val picture: @Composable () -> Unit
    val lines: List<String>
    var mark: Books.Mark? = null
    when (entry) {
        is Entry.BookEntry -> {
            val m = entry.book.media.metadata
            val number = seriesName?.let { Books.sequenceIn(m.seriesName, it) }.orEmpty()
            lines = listOf(
                listOfNotNull(m.authorName.takeIf { it.isNotEmpty() }, if (number.isNotEmpty()) "Book $number" else m.seriesName.takeIf { it.isNotEmpty() }?.let { Books.seriesFromText(it) }).joinToString("   -   "),
                listOfNotNull(m.narratorName.takeIf { it.isNotEmpty() }?.let { "Read by $it" }, entry.book.media.duration.takeIf { it > 0 }?.let { Books.durationText(it) }).joinToString("   -   "),
            )
            mark = marks[entry.id]
            picture = { Cover(Books.coverUrl(baseUrl, entry.id, 200), 56.dp, mark) }
        }
        is Entry.SeriesEntry -> {
            val ids = entry.series.books.map { it.id }
            val done = Books.finishedCount(ids, marks)
            lines = listOf("${ids.size} books", if (done > 0) "$done finished" else "")
            picture = { Cover(ids.firstOrNull()?.let { Books.coverUrl(baseUrl, it, 200) }.orEmpty(), 56.dp, Books.seriesProgress(ids, marks)) }
        }
        is Entry.AuthorEntry -> {
            lines = listOf("${entry.author.numBooks} books", "")
            picture = { AuthorPhoto(Books.authorImageUrl(baseUrl, entry.id, 150).takeIf { entry.author.imagePath != null }, entry.name, 56.dp) }
        }
        is Entry.CollectionEntry -> {
            lines = listOf("${entry.collection.books.size} books", Books.plainText(entry.collection.description).replace('\n', ' ').take(140))
            picture = { Cover(entry.collection.books.firstOrNull()?.let { Books.coverUrl(baseUrl, it.id, 200) }.orEmpty(), 56.dp) }
        }
    }
    FocusSurface(onClick, modifier.fillMaxWidth(), onLongClick = onLongClick) {
        Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            picture()
            Column(Modifier.weight(1f)) {
                Text(entry.name, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                lines.filter { it.isNotEmpty() }.forEach { Text(it, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            }
        }
    }
}
