package io.github.jhuebel.ingle.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlayMathTest {
    private fun assertEquals(expected: Double, actual: Double?) = org.junit.Assert.assertEquals(expected, actual!!, 0.001)

    private val tracks = listOf(
        AudioTrack(startOffset = 0.0, duration = 100.0),
        AudioTrack(startOffset = 100.0, duration = 200.0),
        AudioTrack(startOffset = 300.0, duration = 50.0),
    )
    private val chapters = listOf(Chapter(0, 0.0, 120.0, "One"), Chapter(1, 120.0, 300.0, "Two"), Chapter(2, 300.0, 350.0, "Three"))

    @Test fun locatesTheFileAndOffset() {
        val a = PlayMath.locate(tracks, 150.0); assertEquals(1, a.index); assertEquals(50.0, a.offset)
        val b = PlayMath.locate(tracks, 100.0); assertEquals(1, b.index); assertEquals(0.0, b.offset)
        val c = PlayMath.locate(tracks, -5.0); assertEquals(0, c.index); assertEquals(0.0, c.offset)
    }

    @Test fun staysInsideTheLastFile() {
        val p = PlayMath.locate(tracks, 9999.0); assertEquals(2, p.index); assertEquals(49.0, p.offset)
    }

    @Test fun findsChapters() {
        assertEquals(0, PlayMath.chapterIndex(chapters, 10.0))
        assertEquals(1, PlayMath.chapterIndex(chapters, 119.8))   // within half a second of the next
        assertEquals(2, PlayMath.chapterIndex(chapters, 320.0))
        assertEquals(-1, PlayMath.chapterIndex(emptyList(), 5.0))
        assertEquals(120.0, PlayMath.nextChapterStart(chapters, 10.0))
        assertNull(PlayMath.nextChapterStart(chapters, 320.0))
    }

    @Test fun previousChapterGoesToTheStartFirst() {
        assertEquals(120.0, PlayMath.previousChapterStart(chapters, 200.0))
        assertEquals(0.0, PlayMath.previousChapterStart(chapters, 121.0))
        assertEquals(0.0, PlayMath.previousChapterStart(chapters, 2.0))
    }

    @Test fun chapterEndFallsBackToTheBookEnd() {
        assertEquals(300.0, PlayMath.chapterEnd(chapters, 200.0, 350.0))
        assertEquals(350.0, PlayMath.chapterEnd(emptyList(), 5.0, 350.0))
    }

    @Test fun rewindGrowsWithThePause() {
        assertEquals(0, PlayMath.rewindAfterPause(10.0)); assertEquals(5, PlayMath.rewindAfterPause(60.0))
        assertEquals(15, PlayMath.rewindAfterPause(1000.0)); assertEquals(30, PlayMath.rewindAfterPause(7200.0))
    }

    @Test fun speedText() {
        assertEquals("1x", PlayMath.speedText(1.0)); assertEquals("1.25x", PlayMath.speedText(1.25)); assertEquals("0.75x", PlayMath.speedText(0.75))
    }
}
