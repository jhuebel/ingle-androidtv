package io.github.jhuebel.ingle.data

import kotlinx.serialization.json.*

/** Something a shelf or grid can hold. */
sealed interface Entry {
    val id: String
    val name: String
    class BookEntry(val book: Book) : Entry { override val id get() = book.id; override val name get() = book.title }
    class SeriesEntry(val series: Series) : Entry { override val id get() = series.id; override val name get() = series.name }
    class AuthorEntry(val author: Author) : Entry { override val id get() = author.id; override val name get() = author.name }
    class CollectionEntry(val collection: Collection) : Entry { override val id get() = collection.id; override val name get() = collection.name }
}

class HomeShelf(val title: String, val entries: List<Entry>)
class Page<T>(val items: List<T>, val total: Int)

/** Every question the app asks the library; each call is one server request. */
class LibraryApi(private val client: AbsClient) {
    private val json get() = client.json
    val baseUrl get() = client.baseUrl

    private suspend inline fun <reified T> fetch(path: String): T =
        json.decodeFromJsonElement(client.get(path) ?: throw ApiError.BadResponse)

    /** The user's book libraries (podcast libraries are not supported). */
    suspend fun libraries(): List<Library> = fetch<LibrariesResponse>("/api/libraries").libraries.filter { it.mediaType == "book" }

    /** How far through every book the user is, for the marks on covers. */
    suspend fun marks(): Map<String, Books.Mark> = Books.marksFrom(fetch<MeProgress>("/api/me/progress").mediaProgress)

    suspend fun shelves(libraryId: String): List<HomeShelf> {
        val shelves = fetch<List<Shelf>>("/api/libraries/$libraryId/personalized?limit=15")
        return shelves.mapNotNull { shelf ->
            val entries = shelf.entities.mapNotNull { e ->
                runCatching {
                    when (shelf.type) {
                        "book" -> Entry.BookEntry(json.decodeFromJsonElement(e))
                        "series" -> Entry.SeriesEntry(json.decodeFromJsonElement(e))
                        "authors" -> Entry.AuthorEntry(json.decodeFromJsonElement(e))
                        else -> null
                    }
                }.getOrNull()
            }
            if (entries.isEmpty()) null else HomeShelf(shelf.label, entries)
        }
    }

    suspend fun books(libraryId: String, page: Int, pageSize: Int, sort: String = "media.metadata.title", filter: String? = null): Page<Book> {
        var path = "/api/libraries/$libraryId/items?limit=$pageSize&page=$page&minified=1&sort=$sort"
        if (filter != null) path += "&filter=$filter"
        val r = fetch<BooksPage>(path)
        return Page(r.results, r.total)
    }

    /** All series at once, so they can be put in natural order ("Book 2" before "Book 10"). */
    suspend fun series(libraryId: String): List<Series> =
        Books.sortNaturally(fetch<SeriesPage>("/api/libraries/$libraryId/series?limit=2000&page=0&sort=name&minified=1").results) { it.name }

    suspend fun seriesBooks(libraryId: String, seriesId: String): List<Book> =
        books(libraryId, 0, 200, "sequence", Books.filterValue("series", seriesId)).items

    suspend fun authors(libraryId: String): List<Author> {
        val el = client.get("/api/libraries/$libraryId/authors?sort=name") as? JsonObject ?: throw ApiError.BadResponse
        val list = (el["results"] ?: el["authors"]) ?: return emptyList()
        return json.decodeFromJsonElement<List<Author>>(list).sortedBy { it.name.lowercase() }
    }

    suspend fun collections(libraryId: String): List<Collection> = fetch<CollectionsPage>("/api/libraries/$libraryId/collections?limit=500&page=0").results

    suspend fun collectionBooks(id: String): List<Book> = fetch<Collection>("/api/collections/$id").books

    suspend fun search(libraryId: String, query: String): SearchResults =
        fetch("/api/libraries/$libraryId/search?limit=12&q=" + java.net.URLEncoder.encode(query, "UTF-8"))

    suspend fun book(id: String): Book = fetch("/api/items/$id?expanded=1&include=progress")

    /** Mark finished. This drops the place you were at. */
    suspend fun markFinished(itemId: String) {
        client.send("PATCH", "/api/me/progress/$itemId", buildJsonObject { put("isFinished", true) }.toString())
    }

    /** A first second of progress is what puts a book not started in Continue Listening. */
    suspend fun addToContinue(itemId: String) {
        client.send("PATCH", "/api/me/progress/$itemId", buildJsonObject {
            put("currentTime", 1); put("isFinished", false); put("hideFromContinueListening", false)
        }.toString())
    }

    /** Discard the progress record, so the book is not started. */
    suspend fun markNotStarted(itemId: String) {
        val current = try { fetch<Progress>("/api/me/progress/$itemId") } catch (e: ApiError.Http) { if (e.status == 404) return else throw e }
        client.delete("/api/me/progress/${current.id}")
    }

    suspend fun startSession(itemId: String, forceTranscode: Boolean): PlaySession {
        val body = buildJsonObject {
            putJsonObject("deviceInfo") { put("deviceId", client.deviceId); put("clientName", "Ingle"); put("clientVersion", client.appVersion) }
            put("mediaPlayer", "exoplayer")
            put("forceTranscode", forceTranscode)
            putJsonArray("supportedMimeTypes") { listOf("audio/mpeg", "audio/mp4", "audio/aac", "audio/flac", "audio/ogg", "audio/opus").forEach { add(it) } }
        }
        return json.decodeFromJsonElement(client.post("/api/items/$itemId/play", body.toString()) ?: throw ApiError.BadResponse)
    }

    suspend fun sync(sessionId: String, time: Double, listened: Double, duration: Double) {
        client.post("/api/session/$sessionId/sync", buildJsonObject { put("currentTime", time); put("timeListened", listened); put("duration", duration) }.toString())
    }

    suspend fun closeSession(sessionId: String, time: Double?, listened: Double, duration: Double) {
        val body = if (time == null) "{}" else buildJsonObject { put("currentTime", time); put("timeListened", listened); put("duration", duration) }.toString()
        client.post("/api/session/$sessionId/close", body)
    }

    suspend fun bookmarks(itemId: String): List<Bookmark> =
        fetch<JsonObject>("/api/me").get("bookmarks")?.let { json.decodeFromJsonElement<List<Bookmark>>(it) }.orEmpty()
            .filter { it.libraryItemId == itemId }.sortedBy { it.time }

    suspend fun addBookmark(itemId: String, time: Double, title: String) {
        client.post("/api/me/item/$itemId/bookmark", buildJsonObject { put("time", time.toLong()); put("title", title) }.toString())
    }

    suspend fun deleteBookmark(itemId: String, time: Double) { client.delete("/api/me/item/$itemId/bookmark/${time.toLong()}") }

    suspend fun listeningStats(): ListeningStats = fetch("/api/me/listening-stats")
}
