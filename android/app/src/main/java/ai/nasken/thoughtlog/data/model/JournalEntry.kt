package ai.nasken.thoughtlog.data.model

/**
 * One journal entry.
 * Fields stay minimal until the API contract (OpenAPI) is final.
 *
 * @property id local id, unique on this device until server ids exist
 * @property text entry body, at most [MAX_TEXT_LENGTH] characters (docs/questions-android.md #2)
 * @property createdAtEpochMillis creation time, UTC epoch millis
 */
data class JournalEntry(val id: Long, val text: String, val createdAtEpochMillis: Long) {
    companion object {
        const val MAX_TEXT_LENGTH = 10_000
    }
}
