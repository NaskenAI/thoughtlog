package ai.nasken.thoughtlog.data.repository

import ai.nasken.thoughtlog.data.model.JournalEntry
import kotlinx.coroutines.flow.Flow

/**
 * The only door to journal data. Screens and ViewModels never touch storage or the network
 * directly, so the storage (milestone D) and the API client (C4) can change without touching
 * the UI.
 */
interface EntryRepository {
    /** All entries, newest first. Emits again whenever the list changes. */
    fun observeEntries(): Flow<List<JournalEntry>>

    /** Saves a new entry. [text]: non-blank, at most [JournalEntry.MAX_TEXT_LENGTH] characters. */
    suspend fun addEntry(text: String): JournalEntry

    suspend fun deleteEntry(id: Long)
}
