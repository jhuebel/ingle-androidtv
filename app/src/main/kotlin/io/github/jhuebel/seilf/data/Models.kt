package io.github.jhuebel.seilf.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonTransformingSerializer

// What the server sends, trimmed to what the app uses. Every field has a default so a missing one never breaks parsing.

@Serializable data class Library(val id: String, val name: String = "", val mediaType: String = "")
@Serializable data class LibrariesResponse(val libraries: List<Library> = emptyList())

@Serializable data class NamedRef(val id: String = "", val name: String = "", val sequence: String? = null)

/** The server sends a book's series as a list, but as one object when a list is sorted by series, so accept either. */
object RefList : JsonTransformingSerializer<List<NamedRef>>(ListSerializer(NamedRef.serializer())) {
    override fun transformDeserialize(element: JsonElement): JsonElement = when (element) {
        is JsonArray -> element
        is JsonNull -> JsonArray(emptyList())
        else -> JsonArray(listOf(element))
    }
}

@Serializable
data class BookMetadata(
    val title: String = "",
    val subtitle: String? = null,
    val authorName: String = "",
    val narratorName: String = "",
    val seriesName: String = "",
    val description: String? = null,
    val publishedYear: String? = null,
    @Serializable(with = RefList::class) val authors: List<NamedRef> = emptyList(),
    @Serializable(with = RefList::class) val series: List<NamedRef> = emptyList(),
)

@Serializable
data class BookMedia(val metadata: BookMetadata = BookMetadata(), val duration: Double = 0.0)

/** A book as listed (minified) or opened (expanded). */
@Serializable
data class Book(
    val id: String,
    val libraryId: String = "",
    val media: BookMedia = BookMedia(),
    val userMediaProgress: Progress? = null,
) {
    val title get() = media.metadata.title
}

@Serializable
data class Progress(
    val id: String = "",
    val libraryItemId: String = "",
    val progress: Double = 0.0,
    val currentTime: Double = 0.0,
    val duration: Double = 0.0,
    val isFinished: Boolean = false,
)
@Serializable data class MeProgress(val mediaProgress: List<Progress> = emptyList())

@Serializable data class Shelf(val id: String = "", val label: String = "", val type: String = "", val entities: List<kotlinx.serialization.json.JsonElement> = emptyList())

@Serializable
data class Series(val id: String, val name: String = "", val description: String? = null, val books: List<Book> = emptyList())
@Serializable data class SeriesPage(val results: List<Series> = emptyList(), val total: Int = 0)

@Serializable
data class Author(val id: String, val name: String = "", val description: String? = null, val numBooks: Int = 0, val imagePath: String? = null)
@Serializable data class AuthorsPage(val results: List<Author> = emptyList(), val total: Int = 0)

@Serializable
data class Collection(val id: String, val name: String = "", val description: String? = null, val books: List<Book> = emptyList())
@Serializable data class CollectionsPage(val results: List<Collection> = emptyList(), val total: Int = 0)

@Serializable data class BooksPage(val results: List<Book> = emptyList(), val total: Int = 0)

@Serializable data class SearchBook(val libraryItem: Book)
@Serializable data class SearchSeries(val series: Series, val books: List<Book> = emptyList())
@Serializable data class SearchAuthor(val id: String, val name: String = "", val numBooks: Int = 0, val imagePath: String? = null)
@Serializable
data class SearchResults(
    val book: List<SearchBook> = emptyList(),
    val series: List<SearchSeries> = emptyList(),
    val authors: List<SearchAuthor> = emptyList(),
)

@Serializable data class Chapter(val id: Int = 0, val start: Double = 0.0, val end: Double = 0.0, val title: String = "")

@Serializable
data class AudioTrack(
    val index: Int = 1,
    val startOffset: Double = 0.0,
    val duration: Double = 0.0,
    val title: String = "",
    val contentUrl: String = "",
    val mimeType: String = "",
    val codec: String? = null,
    val bitRate: Long? = null,
    val channels: Int? = null,
    val channelLayout: String? = null,
)

@Serializable
data class SessionMetadata(@Serializable(with = RefList::class) val series: List<NamedRef> = emptyList())

@Serializable
data class PlaySession(
    val id: String,
    val libraryId: String = "",
    val libraryItemId: String = "",
    val displayTitle: String = "",
    val displayAuthor: String = "",
    val duration: Double = 0.0,
    val currentTime: Double = 0.0,
    val audioTracks: List<AudioTrack> = emptyList(),
    val chapters: List<Chapter> = emptyList(),
    val mediaMetadata: SessionMetadata = SessionMetadata(),
)

@Serializable data class Bookmark(val libraryItemId: String = "", val title: String = "", val time: Double = 0.0)
@Serializable data class BookmarksResponse(val bookmarks: List<Bookmark> = emptyList())

@Serializable
data class DayListened(val timeListening: Double = 0.0)
@Serializable
data class SessionItem(
    val id: String = "",
    val displayTitle: String = "",
    val displayAuthor: String = "",
    val libraryItemId: String = "",
    val timeListening: Double = 0.0,
    val updatedAt: Long = 0,
)
@Serializable
data class ListeningStats(
    val totalTime: Double = 0.0,
    val days: Map<String, Double> = emptyMap(),
    val today: Double = 0.0,
    /** The books listened to, keyed by item id; only how many matters here. */
    val items: Map<String, kotlinx.serialization.json.JsonElement> = emptyMap(),
    val recentSessions: List<SessionItem> = emptyList(),
)
