package io.github.jhuebel.ingle.data

/** Turning server data into what the screens show. Pure, so it is tested without a device. */
object Books {
    /** How far through a book, and whether it is finished. */
    data class Mark(val progress: Float, val finished: Boolean)

    fun coverUrl(baseUrl: String, itemId: String, width: Int = 400) = "$baseUrl/api/items/$itemId/cover?width=$width&format=jpeg"
    fun authorImageUrl(baseUrl: String, id: String, width: Int = 300) = "$baseUrl/api/authors/$id/image?width=$width&format=jpeg"

    /** "5 h 12 min", "42 min", "1 h". */
    fun durationText(seconds: Double): String {
        val minutes = (seconds / 60).toLong().coerceAtLeast(0)
        val h = minutes / 60; val m = minutes % 60
        return when { h == 0L -> "$m min"; m == 0L -> "$h h"; else -> "$h h $m min" }
    }

    /** "5:29:28" or "4:07". */
    fun formatTime(seconds: Double): String {
        val total = seconds.toLong().coerceAtLeast(0)
        val h = total / 3600; val m = total % 3600 / 60; val s = total % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
    }

    /** Server descriptions can hold HTML. */
    fun plainText(html: String?): String {
        if (html.isNullOrBlank()) return ""
        return html.replace(Regex("(?i)<br\\s*/?>|</p>"), "\n").replace(Regex("<[^>]*>"), "")
            .replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&#39;", "'")
            .replace("&nbsp;", " ").replace(Regex("\n{3,}"), "\n\n").trim()
    }

    /** From the server's progress list: how far through each book, leaving out books with nothing to show. */
    fun marksFrom(list: List<Progress>): Map<String, Mark> {
        val marks = HashMap<String, Mark>()
        for (p in list) {
            var far = p.progress
            if (far <= 0 && p.duration > 0) far = p.currentTime / p.duration
            if (p.isFinished || far > 0.005) marks[p.libraryItemId] = Mark(far.toFloat().coerceIn(0f, 1f), p.isFinished)
        }
        return marks
    }

    /** How far through a series: finished books count whole, others by their progress. Null when nothing is started. */
    fun seriesProgress(bookIds: List<String>, marks: Map<String, Mark>): Mark? {
        if (bookIds.isEmpty()) return null
        var total = 0f; var finished = 0
        for (id in bookIds) marks[id]?.let { if (it.finished) { total += 1; finished++ } else total += it.progress }
        val far = total / bookIds.size
        return if (far <= 0.005f) null else Mark(far, finished == bookIds.size)
    }

    fun finishedCount(bookIds: List<String>, marks: Map<String, Mark>) = bookIds.count { marks[it]?.finished == true }

    /** Compares names the way people read them: "Book 2" before "Book 10", capitals ignored. */
    val naturalOrder = Comparator<String> { a, b ->
        val x = a.lowercase(); val y = b.lowercase()
        var i = 0; var j = 0
        while (i < x.length && j < y.length) {
            if (x[i].isDigit() && y[j].isDigit()) {
                val si = i; val sj = j
                while (i < x.length && x[i].isDigit()) i++
                while (j < y.length && y[j].isDigit()) j++
                val na = x.substring(si, i).trimStart('0'); val nb = y.substring(sj, j).trimStart('0')
                if (na.length != nb.length) return@Comparator na.length.compareTo(nb.length)
                if (na != nb) return@Comparator na.compareTo(nb)
            } else {
                if (x[i] != y[j]) return@Comparator x[i].compareTo(y[j])
                i++; j++
            }
        }
        (x.length - i).compareTo(y.length - j)
    }

    fun <T> sortNaturally(entries: List<T>, name: (T) -> String): List<T> = entries.sortedWith { a, b -> naturalOrder.compare(name(a), name(b)) }

    /** "Saga, Book 4" from a shelf's "Saga #4, Other #1". */
    fun seriesFromText(text: String) = text.replace(" #", ", Book ")

    /** A book's number within one series, from text such as "Saga #4, Other #1". "" if none. */
    fun sequenceIn(seriesText: String, seriesName: String): String {
        val marker = "$seriesName #"
        val at = seriesText.indexOf(marker)
        if (at < 0) return ""
        return seriesText.substring(at + marker.length).substringBefore(',').trim()
    }

    /** "AB" for "Anne Bishop"; first and last for "William D. Arand". */
    fun initials(name: String): String {
        val parts = name.trim().split(" ").filter { it.isNotEmpty() && it[0].isLetter() }
        if (parts.isEmpty()) return ""
        if (parts.size > 2) return "${parts.first()[0]}${parts.last()[0]}".uppercase()
        return parts.take(2).map { it[0] }.joinToString("").uppercase()
    }

    /** Value for the server's filter=group.value parameter: the id in base64, URL escaped. */
    fun filterValue(group: String, id: String): String {
        val b64 = java.util.Base64.getEncoder().encodeToString(id.toByteArray())
        return group + "." + java.net.URLEncoder.encode(b64, "UTF-8")
    }

    /** The distinct authors of some books, naming at most three. */
    fun authorsOf(books: List<Book>): String {
        val names = books.map { it.media.metadata.authorName }.filter { it.isNotEmpty() }.distinct()
        return if (names.size <= 3) names.joinToString(", ") else names.take(3).joinToString(", ") + " and others"
    }

    /** "5:29:28 listened - 7 h 0 min left", "Finished", or "" for a book not started. */
    fun progressLine(saved: Progress?, duration: Double): String = when {
        saved == null -> ""
        saved.isFinished -> "Finished"
        saved.currentTime < 1 -> ""
        else -> "${formatTime(saved.currentTime)} listened   -   ${durationText(duration - saved.currentTime)} left"
    }

    /** What you can do with a book, given its saved progress. */
    enum class Icon { PLAY, RESTART, SERIES, AUTHORS, PLUS, CHECK }

    sealed interface Action {
        val title: String
        /** The round icon button this action gets on the book screen; null for actions only the options list shows. */
        val icon: Icon? get() = null
        /** For the tick: true once the book is finished, when it is drawn green. */
        val done: Boolean get() = false
        /** [from] is the position to start at, or null for where the server left off. */
        class Play(override val title: String, val from: Double?, override val icon: Icon = Icon.PLAY) : Action
        class GoSeries(override val title: String, val id: String, val name: String) : Action { override val icon get() = Icon.SERIES }
        class GoAuthor(override val title: String, val id: String, val name: String) : Action { override val icon get() = Icon.AUTHORS }
        /** Finishing drops your place in the book, so it asks first. */
        class MarkFinished(override val title: String) : Action { override val icon get() = Icon.CHECK }
        /** Discards the progress record. On the tick of a finished book it is [done]. */
        class MarkNotStarted(override val title: String, override val icon: Icon? = null, override val done: Boolean = false) : Action
        /** Gives a book not started a first second of progress, which puts it in Continue Listening. */
        class AddToContinue(override val title: String) : Action { override val icon get() = Icon.PLUS }
    }

    /**
     * The saved progress, or, when the player has this book loaded and the server has not yet
     * recorded that it is started, progress at the player's place.
     */
    fun withLive(saved: Progress?, loadedId: String?, itemId: String, time: Double): Progress? {
        if (loadedId == null || loadedId != itemId) return saved
        if (saved?.isFinished == true || (saved?.currentTime ?: 0.0) >= 1) return saved
        return (saved ?: Progress(libraryItemId = itemId)).copy(currentTime = maxOf(time, 1.0), isFinished = false)
    }

    fun actionsFor(saved: Progress?, book: Book?): List<Action> {
        val finished = saved?.isFinished == true
        val started = (saved?.currentTime ?: 0.0) >= 1
        val list = ArrayList<Action>()
        when {
            finished -> list += Action.Play("Play again", 0.0)
            started -> { list += Action.Play("Resume", null); list += Action.Play("Start from the beginning", 0.0, Icon.RESTART) }
            else -> list += Action.Play("Play", null)
        }
        if (book != null) {
            val series = book.media.metadata.series.filter { it.id.isNotEmpty() && it.name.isNotEmpty() }
            series.forEach { list += Action.GoSeries(goLabel("Go to series", it.name, series.size), it.id, it.name) }
            val authors = book.media.metadata.authors.filter { it.id.isNotEmpty() && it.name.isNotEmpty() }
            authors.forEach { list += Action.GoAuthor(goLabel("Go to author", it.name, authors.size), it.id, it.name) }
        }
        if (!started && !finished) list += Action.AddToContinue("Add to Continue Listening")
        if (finished) {
            // the green tick: pressing it puts the book back to not started
            list += Action.MarkNotStarted("Mark as not started", Icon.CHECK, done = true)
        } else {
            list += Action.MarkFinished("Mark as finished")
            if (started) list += Action.MarkNotStarted("Mark as not started")
        }
        return list
    }

    /** "Go to author", or "Go to author: Name" when there are several so they can be told apart. */
    fun goLabel(prefix: String, name: String, count: Int) =
        if (count < 2) prefix else "$prefix: " + if (name.length > 24) name.take(23) + "..." else name

    /** The book after this one in a series, from the series' books in reading order. */
    fun nextInSeries(results: List<Book>, currentId: String): Book? {
        val i = results.indexOfFirst { it.id == currentId }
        return if (i >= 0) results.getOrNull(i + 1) else null
    }
}
