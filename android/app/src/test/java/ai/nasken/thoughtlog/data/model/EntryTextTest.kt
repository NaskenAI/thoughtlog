package ai.nasken.thoughtlog.data.model

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The count rule of docs/questions-android.md, row 2: the limit counts Unicode code points of
 * the NFC form. The expected numbers are the code points of each test text, counted by hand
 * from the Unicode names in the comments.
 */
class EntryTextTest {
    @Test
    fun `plain letters count one each`() {
        assertEquals(11, EntryText.length("Tea at five"))
    }

    @Test
    fun `a letter typed with a separate accent counts once`() {
        // LATIN SMALL LETTER E + COMBINING ACUTE ACCENT: NFC makes one code point of them.
        val typed = "e\u0301"

        assertEquals(2, typed.length)
        assertEquals(1, EntryText.length(typed))
        assertEquals("\u00E9", EntryText.normalize(typed))
    }

    @Test
    fun `one emoji outside the basic plane counts once`() {
        // THUMBS UP SIGN, U+1F44D: one code point, two UTF-16 units.
        val thumbsUp = "\uD83D\uDC4D"

        assertEquals(2, thumbsUp.length)
        assertEquals(1, EntryText.length(thumbsUp))
    }

    @Test
    fun `an emoji built from several code points counts as several`() {
        // MAN, ZERO WIDTH JOINER, WOMAN, ZERO WIDTH JOINER, GIRL: one picture, five code points.
        val family = "\uD83D\uDC68\u200D\uD83D\uDC69\u200D\uD83D\uDC67"

        assertEquals(5, EntryText.length(family))
    }

    @Test
    fun `Kannada counts its code points`() {
        // KA, NA, SIGN VIRAMA, NA, DDA: the word "Kannada" in Kannada script.
        assertEquals(5, EntryText.length("\u0C95\u0CA8\u0CCD\u0CA8\u0CA1"))
    }

    @Test
    fun `the count is taken on a copy and the typed text stays as it is`() {
        val typed = StringBuilder("e\u0301")

        EntryText.length(typed)

        assertEquals("e\u0301", typed.toString())
    }

    @Test
    fun `a text that is already NFC is saved unchanged`() {
        assertEquals("Tea at five \u00E9", EntryText.normalize("Tea at five \u00E9"))
    }
}
