package ai.nasken.thoughtlog.feature.journal

import ai.nasken.thoughtlog.data.model.DataError
import ai.nasken.thoughtlog.data.model.DataResult
import ai.nasken.thoughtlog.data.model.JournalEntry
import ai.nasken.thoughtlog.data.repository.EntryRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update

/** In-memory fake so the test never touches Hilt or storage. */
class FakeEntryRepository : EntryRepository {
    private val entries = MutableStateFlow<List<JournalEntry>>(emptyList())
    private var nextId = 1

    /** While set, a save does not finish before it is completed: a slow storage. */
    var waitsFor: CompletableDeferred<Unit>? = null

    /** While true every write fails, as on a phone whose storage is full. */
    var storageFails = false

    /** While true the entries cannot be read, as from a damaged database. */
    val readFails = MutableStateFlow(false)

    override fun observeEntries(): Flow<DataResult<List<JournalEntry>>> =
        combine(entries, readFails) { current, fails ->
            if (fails) DataResult.Failure(DataError.Storage) else DataResult.Success(current)
        }

    override suspend fun addEntry(text: String): DataResult<JournalEntry> {
        waitsFor?.await()
        if (storageFails) return DataResult.Failure(DataError.Storage)
        val entry = JournalEntry(
            id = "entry-${nextId++}",
            text = text,
            writtenAtEpochMillis = 0L,
            isPrivate = false,
            mood = null,
            createdAtEpochMillis = 0L,
            updatedAtEpochMillis = 0L,
        )
        entries.update { current -> listOf(entry) + current }
        return DataResult.Success(entry)
    }

    override suspend fun deleteEntry(id: String): DataResult<Unit> {
        if (storageFails) return DataResult.Failure(DataError.Storage)
        entries.update { current -> current.filterNot { it.id == id } }
        return DataResult.Success(Unit)
    }

    override suspend fun clear(): DataResult<Unit> {
        if (storageFails) return DataResult.Failure(DataError.Storage)
        entries.value = emptyList()
        return DataResult.Success(Unit)
    }
}
