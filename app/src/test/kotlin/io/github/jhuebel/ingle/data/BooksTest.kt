package io.github.jhuebel.ingle.data

import org.junit.Assert.*
import org.junit.Test

class BooksTest {
    private fun p(id: String, progress: Double = 0.0, time: Double = 0.0, dur: Double = 0.0, done: Boolean = false) =
        Progress(id = "p$id", libraryItemId = id, progress = progress, currentTime = time, duration = dur, isFinished = done)

    @Test fun durationAndClockText() {
        assertEquals("5 h 12 min", Books.durationText(5 * 3600.0 + 12 * 60))
        assertEquals("42 min", Books.durationText(42 * 60.0)); assertEquals("1 h", Books.durationText(3600.0))
        assertEquals("5:29:28", Books.formatTime(5 * 3600.0 + 29 * 60 + 28)); assertEquals("4:07", Books.formatTime(247.0))
    }

    @Test fun naturalOrderPutsBook2BeforeBook10() {
        val sorted = Books.sortNaturally(listOf("Book 10", "book 2", "Book 1", "Alpha"), { it })
        assertEquals(listOf("Alpha", "Book 1", "book 2", "Book 10"), sorted)
        assertEquals(listOf("a2", "a02b", "a10"), Books.sortNaturally(listOf("a10", "a02b", "a2"), { it }))
        assertTrue(Books.naturalOrder.compare("a", "a") == 0)
    }

    @Test fun marksSkipUntouchedBooksAndFallBackToTime() {
        val marks = Books.marksFrom(listOf(p("a", progress = 0.5), p("b", time = 30.0, dur = 100.0), p("c", done = true), p("d", progress = 0.001)))
        assertEquals(0.5f, marks["a"]!!.progress, 0.001f)
        assertEquals(0.3f, marks["b"]!!.progress, 0.001f)
        assertTrue(marks["c"]!!.finished)
        assertNull(marks["d"])
    }

    @Test fun seriesProgressCountsFinishedBooksWhole() {
        val marks = mapOf("a" to Books.Mark(1f, true), "b" to Books.Mark(0.5f, false))
        val m = Books.seriesProgress(listOf("a", "b", "c", "d"), marks)!!
        assertEquals(0.375f, m.progress, 0.001f); assertFalse(m.finished)
        assertTrue(Books.seriesProgress(listOf("a"), marks)!!.finished)
        assertNull(Books.seriesProgress(listOf("x"), marks)); assertEquals(1, Books.finishedCount(listOf("a", "b"), marks))
    }

    @Test fun textHelpers() {
        assertEquals("Saga, Book 4, Other, Book 1", Books.seriesFromText("Saga #4, Other #1"))
        assertEquals("4", Books.sequenceIn("Saga #4, Other #1", "Saga")); assertEquals("1", Books.sequenceIn("Saga #4, Other #1", "Other"))
        assertEquals("", Books.sequenceIn("Saga #4", "Nope"))
        assertEquals("AB", Books.initials("Anne Bishop")); assertEquals("WA", Books.initials("William D. Arand")); assertEquals("", Books.initials("123"))
        assertEquals("Hello\nworld & co", Books.plainText("<p>Hello</p><p>world &amp; co</p>"))
        assertEquals("series.c2VyaWVz", Books.filterValue("series", "series"))
    }

    @Test fun actionsDependOnProgress() {
        val book = Book("b", media = BookMedia(BookMetadata(series = listOf(NamedRef("s1", "Saga")), authors = listOf(NamedRef("a1", "Ann"), NamedRef("a2", "Bo")))))
        fun titles(saved: Progress?) = Books.actionsFor(saved, book).map { it.title }
        assertEquals(listOf("Play", "Go to series", "Go to author: Ann", "Go to author: Bo", "Add to Continue Listening", "Mark as finished"), titles(null))
        assertEquals(listOf("Resume", "Start from the beginning"), titles(p("b", time = 60.0)).take(2))
        assertTrue(titles(p("b", time = 60.0)).contains("Mark as not started"))
        assertEquals("Play again", titles(p("b", done = true, time = 5.0)).first())
        assertEquals("Mark as not started", titles(p("b", done = true)).last())
        val finishedTick = Books.actionsFor(p("b", done = true), book).last()
        assertEquals(Books.Icon.CHECK, finishedTick.icon); assertTrue(finishedTick.done)
        assertFalse(titles(p("b", time = 60.0)).contains("Add to Continue Listening"))
        assertEquals(Books.Icon.RESTART, Books.actionsFor(p("b", time = 60.0), book)[1].icon)
    }

    @Test fun progressLineAndNextInSeries() {
        assertEquals("", Books.progressLine(null, 100.0)); assertEquals("Finished", Books.progressLine(p("a", done = true), 100.0))
        assertEquals("1:00 listened   -   1 min left", Books.progressLine(p("a", time = 60.0), 120.0))
        val list = listOf(Book("1"), Book("2"), Book("3"))
        assertEquals("2", Books.nextInSeries(list, "1")!!.id); assertNull(Books.nextInSeries(list, "3")); assertNull(Books.nextInSeries(list, "x"))
    }
}

class BooksLiveTest {
    @org.junit.Test fun theLoadedBookCountsAsStarted() {
        val live = Books.withLive(null, "b1", "b1", 42.0)
        org.junit.Assert.assertEquals(42.0, live?.currentTime ?: 0.0, 0.001)
        org.junit.Assert.assertEquals(1.0, Books.withLive(Progress(currentTime = 0.0), "b1", "b1", 0.0)?.currentTime ?: 0.0, 0.001)
        org.junit.Assert.assertNull(Books.withLive(null, "other", "b1", 42.0))
        org.junit.Assert.assertNull(Books.withLive(null, null, "b1", 42.0))
        org.junit.Assert.assertEquals(600.0, Books.withLive(Progress(currentTime = 600.0), "b1", "b1", 5.0)?.currentTime ?: 0.0, 0.001)
        org.junit.Assert.assertTrue(Books.withLive(Progress(isFinished = true), "b1", "b1", 5.0)?.isFinished == true)
    }
}
