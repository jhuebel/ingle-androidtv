package io.github.jhuebel.ingle.ui

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AfterglowTest {
    private fun solid(rgb: Int, n: Int = 16) = IntArray(n * n) { 0xFF000000.toInt() or rgb }

    @Test fun aPlainRedCoverGivesOneDimRed() {
        val colours = Palette.pick(solid(0xE02020), 16, 16)
        assertEquals(1, colours.size)
        assertTrue(colours[0].red <= 0.66f)
        assertTrue(colours[0].red > colours[0].green)
    }

    @Test fun greyCoversGiveNothingSoTheThemeFillsIn() {
        assertEquals(0, Palette.pick(solid(0x808080), 16, 16).size)
        assertEquals(Palette.fallback.take(3), Palette.forScreensaver(emptyList()))
    }

    @Test fun differentHuesAreKeptAndSimilarOnesMerged() {
        val pixels = IntArray(256) { i -> if (i % 16 < 8) 0xFF000000.toInt() or 0xD02020 else 0xFF000000.toInt() or 0x2020D0 }
        assertEquals(2, Palette.pick(pixels, 16, 16).size)
    }

    @Test fun blobsLoopBackToWhereTheyStarted() {
        Glow.blobs.forEach { b ->
            assertEquals(b.places.first().first, Glow.place(b, 0f).first, 0.01f)
            assertEquals(b.places.first().first, Glow.place(b, b.seconds).first, 0.01f)
            val mid = Glow.place(b, b.seconds * b.keys[1])
            assertEquals(b.places[1].first, mid.first, 1f)
        }
    }
}
