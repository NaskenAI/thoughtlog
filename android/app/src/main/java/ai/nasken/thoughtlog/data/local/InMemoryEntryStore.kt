package ai.nasken.thoughtlog.data.local

import ai.nasken.thoughtlog.data.model.JournalEntry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Placeholder store: entries live in memory and are gone when the process dies.
 * Milestone D swaps this for private app storage (no backup, no external storage).
 */
@Singleton
class InMemoryEntryStore @Inject constructor() {
    private val nextId = AtomicLong(1L)
    private val state = MutableStateFlow<List<JournalEntry>>(emptyList())

    /** Newest first. */
    val entries: StateFlow<List<JournalEntry>> = state

    fun insert(text: String, nowEpochMillis: Long): JournalEntry {
        val entry = JournalEntry(
            id = nextId.getAndIncrement(),
            text = text,
            createdAtEpochMillis = nowEpochMillis,
        )
        state.update { current -> listOf(entry) + current }
        return entry
    }

    fun delete(id: Long) {
        state.update { current -> current.filterNot { it.id == id } }
    }
}
