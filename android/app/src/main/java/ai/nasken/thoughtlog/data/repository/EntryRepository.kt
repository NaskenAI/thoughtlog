package ai.nasken.thoughtlog.data.repository

import ai.nasken.thoughtlog.data.model.DataError
import ai.nasken.thoughtlog.data.model.DataResult
import ai.nasken.thoughtlog.data.model.EntryDraft
import ai.nasken.thoughtlog.data.model.EntryText
import ai.nasken.thoughtlog.data.model.JournalEntry
import kotlinx.coroutines.flow.Flow

/**
 * The only door to journal data. Screens and ViewModels never touch storage or the network
 * directly, so the storage (milestone D) and the API client (C4) can change without touching
 * the UI. Every call that can fail gives [DataError.Storage] when the phone could not read or
 * write its storage.
 */
interface EntryRepository {
    /**
     * All entries, newest first. Emits again whenever the list changes. When the phone cannot
     * read them it emits [DataError.Storage] and ends; who asks again reads again.
     */
    fun observeEntries(): Flow<DataResult<List<JournalEntry>>>

    /**
     * Saves a new entry and removes the unsaved draft, both or neither.
     *
     * @param text not blank, and at most [JournalEntry.MAX_TEXT_LENGTH] characters as
     *   [EntryText.length] counts them. It is stored in Unicode NFC, without the spaces
     *   around it.
     * @param writtenAtEpochMillis the moment the entry is about
     * @param mood one of [JournalEntry.MOODS], or null
     */
    suspend fun addEntry(
        text: String,
        writtenAtEpochMillis: Long,
        isPrivate: Boolean,
        mood: Int?,
    ): DataResult<JournalEntry>

    /** Deletes the entry with this [id]. An id that is not there is not an error. */
    suspend fun deleteEntry(id: String): DataResult<Unit>

    /** The unsaved entry, or null when there is none. */
    suspend fun getDraft(): DataResult<EntryDraft?>

    /** Keeps [draft] as the one unsaved entry, in place of the one before. */
    suspend fun saveDraft(draft: EntryDraft): DataResult<Unit>

    /** Removes the unsaved entry. No draft there is not an error. */
    suspend fun clearDraft(): DataResult<Unit>

    /**
     * Removes all entries and the unsaved draft, both or neither. Only [SignOut] calls it: a
     * sign-out is more than an empty journal.
     */
    suspend fun clear(): DataResult<Unit>
}
