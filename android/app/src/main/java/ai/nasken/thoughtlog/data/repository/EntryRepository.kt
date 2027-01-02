package ai.nasken.thoughtlog.data.repository

import ai.nasken.thoughtlog.data.model.DataError
import ai.nasken.thoughtlog.data.model.DataResult
import ai.nasken.thoughtlog.data.model.JournalEntry
import kotlinx.coroutines.flow.Flow

/**
 * The only door to journal data. Screens and ViewModels never touch storage or the network
 * directly, so the storage (milestone D) and the API client (C4) can change without touching
 * the UI.
 */
interface EntryRepository {
    /**
     * All entries, newest first. Emits again whenever the list changes. When the phone cannot
     * read them it emits [DataError.Storage] and ends; who asks again reads again.
     */
    fun observeEntries(): Flow<DataResult<List<JournalEntry>>>

    /**
     * Saves a new entry about this moment. [text]: non-blank, at most
     * [JournalEntry.MAX_TEXT_LENGTH] characters. The result is [DataError.Storage] when the
     * phone could not store it.
     */
    suspend fun addEntry(text: String): DataResult<JournalEntry>

    /** Deletes the entry with this [id]. An id that is not there is not an error. */
    suspend fun deleteEntry(id: String): DataResult<Unit>

    /**
     * Removes all entries and the unsaved draft, both or neither. Only [SignOut] calls it: a
     * sign-out is more than an empty journal.
     */
    suspend fun clear(): DataResult<Unit>
}
