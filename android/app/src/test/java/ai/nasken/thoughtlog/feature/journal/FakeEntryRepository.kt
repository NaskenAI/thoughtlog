package ai.nasken.thoughtlog.feature.journal

import ai.nasken.thoughtlog.data.model.DataError
import ai.nasken.thoughtlog.data.model.DataResult
import ai.nasken.thoughtlog.data.model.EntryDraft
import ai.nasken.thoughtlog.data.model.JournalEntry
import ai.nasken.thoughtlog.data.repository.EntryRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update

/** In-memory fake, so a ViewModel test never touches Hilt or storage. */
class FakeEntryRepository : EntryRepository {
    /** The saved entries, newest first. A test may set them. */
    val entries = MutableStateFlow<List<JournalEntry>>(emptyList())

    /** The unsaved entry as the storage has it. A test may set it. */
    var draft: EntryDraft? = null

    /** How often a draft was written or removed. */
    var draftWrites = 0

    /** While set, a save does not finish before it is completed: a slow storage. */
    var saveWaitsFor: CompletableDeferred<Unit>? = null

    /** While set, a draft is not written before it is completed: a slow storage. */
    var draftWaitsFor: CompletableDeferred<Unit>? = null

    /** While set, the draft is not read before it is completed. */
    var readWaitsFor: CompletableDeferred<Unit>? = null

    /** While true every call fails, as on a phone whose storage is full. */
    var storageFails = false

    /** While true the entries cannot be read, as from a damaged database. */
    val readFails = MutableStateFlow(false)

    private var nextId = 1

    override fun observeEntries(): Flow<DataResult<List<JournalEntry>>> =
        combine(entries, readFails) { current, fails ->
            if (fails) DataResult.Failure(DataError.Storage) else DataResult.Success(current)
        }

    override suspend fun addEntry(
        text: String,
        writtenAtEpochMillis: Long,
        isPrivate: Boolean,
        mood: Int?,
    ): DataResult<JournalEntry> {
        saveWaitsFor?.await()
        if (storageFails) return DataResult.Failure(DataError.Storage)
        val entry = JournalEntry(
            id = "entry-${nextId++}",
            text = text,
            writtenAtEpochMillis = writtenAtEpochMillis,
            isPrivate = isPrivate,
            mood = mood,
            createdAtEpochMillis = writtenAtEpochMillis,
            updatedAtEpochMillis = writtenAtEpochMillis,
        )
        entries.update { current -> listOf(entry) + current }
        draft = null
        return DataResult.Success(entry)
    }

    override suspend fun deleteEntry(id: String): DataResult<Unit> {
        if (storageFails) return DataResult.Failure(DataError.Storage)
        entries.update { current -> current.filterNot { it.id == id } }
        return DataResult.Success(Unit)
    }

    override suspend fun getDraft(): DataResult<EntryDraft?> {
        readWaitsFor?.await()
        if (storageFails) return DataResult.Failure(DataError.Storage)
        return DataResult.Success(draft)
    }

    override suspend fun saveDraft(draft: EntryDraft): DataResult<Unit> {
        draftWaitsFor?.await()
        if (storageFails) return DataResult.Failure(DataError.Storage)
        this.draft = draft
        draftWrites++
        return DataResult.Success(Unit)
    }

    override suspend fun clearDraft(): DataResult<Unit> {
        if (storageFails) return DataResult.Failure(DataError.Storage)
        draft = null
        draftWrites++
        return DataResult.Success(Unit)
    }

    override suspend fun clear(): DataResult<Unit> {
        if (storageFails) return DataResult.Failure(DataError.Storage)
        entries.value = emptyList()
        draft = null
        return DataResult.Success(Unit)
    }
}
