package ai.nasken.thoughtlog.data.model

/**
 * The entry the patient is writing and has not saved yet. It is kept in the database, so it
 * comes back after the app was closed (task D3). There is at most one.
 *
 * @property text the text as it was typed
 * @property writtenAtEpochMillis the moment the entry is about, UTC epoch milliseconds, or null
 *   while the patient chose none
 * @property isPrivate true when "Keep private" is on
 * @property mood 1 to 5, or null when no mood is chosen
 */
data class EntryDraft(
    val text: String = "",
    val writtenAtEpochMillis: Long? = null,
    val isPrivate: Boolean = false,
    val mood: Int? = null,
)
