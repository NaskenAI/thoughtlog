package ai.nasken.thoughtlog.data.model

/**
 * One journal entry, as the screens see it. All times are UTC epoch milliseconds.
 *
 * @property id a UUID made on the phone when the entry is saved (spec FR-P-70)
 * @property text entry body, at most [MAX_TEXT_LENGTH] characters (docs/questions-android.md #2)
 * @property writtenAtEpochMillis the moment the entry is about; the patient can set an earlier
 *   one on the Write screen (task D3)
 * @property isPrivate true when the patient chose "Keep private"
 * @property mood 1 to 5, or null when no mood was chosen
 * @property createdAtEpochMillis when the entry was saved first
 * @property updatedAtEpochMillis when the entry was changed last
 */
data class JournalEntry(
    val id: String,
    val text: String,
    val writtenAtEpochMillis: Long,
    val isPrivate: Boolean,
    val mood: Int?,
    val createdAtEpochMillis: Long,
    val updatedAtEpochMillis: Long,
) {
    companion object {
        const val MAX_TEXT_LENGTH = 10_000
    }
}
