package ai.nasken.thoughtlog.data.model

import java.text.Normalizer

/**
 * How the text of an entry is counted and saved (docs/questions-android.md, row 2). The API
 * counts the 10,000 limit in Unicode code points of the NFC form, so the app counts the same
 * way and the counter agrees with the server: a letter typed with a separate accent counts
 * once, and an emoji that is built from several code points counts as several.
 */
object EntryText {
    /** [text] in Unicode NFC: the form an entry is saved in. */
    fun normalize(text: CharSequence): String = Normalizer.normalize(text, Normalizer.Form.NFC)

    /**
     * The length the limit counts: the code points of the NFC copy of [text]. It is counted on
     * a copy, so the text in the field is never changed while it is typed.
     */
    fun length(text: CharSequence): Int {
        val normalized = normalize(text)
        return normalized.codePointCount(0, normalized.length)
    }
}
