package io.github.jhuebel.ingle.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MirrieTest {
    @Test fun fadesInHoldsFadesOutAndRests() {
        assertEquals(0f, Mirrie.brightness(0f), 0.001f)
        assertTrue(Mirrie.brightness(4f) in 0.1f..0.9f)
        assertEquals(1f, Mirrie.brightness(8f), 0.001f)
        assertEquals(1f, Mirrie.brightness(33f), 0.001f)
        assertTrue(Mirrie.brightness(38f) in 0.1f..0.9f)
        assertEquals(0f, Mirrie.brightness(42f), 0.001f)
        assertEquals(0f, Mirrie.brightness(55f), 0.001f)
    }

    @Test fun hasSixFormsWithPictures() {
        assertEquals(6, Mirrie.forms.size)
        Mirrie.forms.forEach { form -> assertTrue(form.isNotEmpty()) }
    }
}
