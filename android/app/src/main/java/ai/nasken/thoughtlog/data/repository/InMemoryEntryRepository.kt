package ai.nasken.thoughtlog.data.repository

import ai.nasken.thoughtlog.data.local.InMemoryEntryStore
import ai.nasken.thoughtlog.data.model.JournalEntry
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

/** Placeholder implementation over [InMemoryEntryStore]. Milestone D swaps in private storage. */
class InMemoryEntryRepository @Inject constructor(private val store: InMemoryEntryStore) :
    EntryRepository {
    override fun observeEntries(): Flow<List<JournalEntry>> = store.entries

    override suspend fun addEntry(text: String): JournalEntry {
        val trimmed = text.trim()
        require(trimmed.isNotEmpty()) { "Entry text must not be blank" }
        require(trimmed.length <= JournalEntry.MAX_TEXT_LENGTH) { "Entry text is too long" }
        return store.insert(text = trimmed, nowEpochMillis = System.currentTimeMillis())
    }

    override suspend fun deleteEntry(id: Long) {
        store.delete(id)
    }
}
