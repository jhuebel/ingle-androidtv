package io.github.jhuebel.ingle.data

/** Arithmetic for playing a book: whole-book time, files (tracks) and chapters. No Android in here, so it can be tested. */
object PlayMath {
    val speeds = listOf(0.75, 1.0, 1.25, 1.5, 1.75, 2.0, 2.5, 3.0)

    fun speedText(speed: Double): String =
        (if (speed == Math.floor(speed)) speed.toLong().toString() else speed.toString().trimEnd('0')) + "x"

    class Place(val index: Int, val offset: Double)

    /** Which file holds a whole-book time, and where inside it (kept just inside the file so there is something to play). */
    fun locate(tracks: List<AudioTrack>, time: Double): Place {
        if (tracks.isEmpty()) return Place(0, 0.0)
        val t = time.coerceAtLeast(0.0)
        var index = 0
        for (i in tracks.indices) if (tracks[i].startOffset <= t) index = i
        val limit = (tracks[index].duration - 1).coerceAtLeast(0.0)
        return Place(index, (t - tracks[index].startOffset).coerceAtMost(limit))
    }

    fun chapterIndex(chapters: List<Chapter>, time: Double): Int {
        var found = -1
        for (i in chapters.indices) if (chapters[i].start <= time + 0.5) found = i
        return found
    }

    /** Start of the next chapter, or null in the last one. */
    fun nextChapterStart(chapters: List<Chapter>, time: Double): Double? = chapters.getOrNull(chapterIndex(chapters, time) + 1)?.start

    /** More than 3 s into a chapter goes to its start, otherwise to the one before. */
    fun previousChapterStart(chapters: List<Chapter>, time: Double): Double {
        val i = chapterIndex(chapters, time)
        if (i < 0) return 0.0
        return if (time - chapters[i].start > 3 || i == 0) chapters[i].start else chapters[i - 1].start
    }

    /** Where the chapter holding this time ends; the end of the book if none holds it. */
    fun chapterEnd(chapters: List<Chapter>, time: Double, duration: Double): Double {
        val i = chapterIndex(chapters, time)
        if (i < 0 || time >= chapters[i].end) return duration
        return chapters[i].end
    }

    /** How far to back up when listening resumes: nothing after a short pause, more after a long break. */
    fun rewindAfterPause(pausedSeconds: Double): Int = when {
        pausedSeconds < 30 -> 0
        pausedSeconds < 300 -> 5
        pausedSeconds < 3600 -> 15
        else -> 30
    }
}
