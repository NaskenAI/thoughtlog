package ai.nasken.thoughtlog.data.repository

import ai.nasken.thoughtlog.data.local.EntryDao
import ai.nasken.thoughtlog.data.local.EntryEntity
import ai.nasken.thoughtlog.data.model.DataError
import ai.nasken.thoughtlog.data.model.DataResult
import ai.nasken.thoughtlog.data.model.JournalEntry
import android.database.SQLException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.util.UUID
import javax.inject.Inject

/**
 * Journal entries in the Room database, in the app's private storage (task D2). Room entities
 * stay inside `data/`: this class turns them into [JournalEntry].
 */
class RoomEntryRepository @Inject constructor(
    private val entryDao: EntryDao,
    private val clock: Clock,
) : EntryRepository {
    override fun observeEntries(): Flow<DataResult<List<JournalEntry>>> =
        entryDao
            .observeAll()
            .map<_, DataResult<List<JournalEntry>>> { entities ->
                DataResult.Success(entities.map { it.toModel() })
            }.catch { error ->
                // Only a database error is an answer. Anything else is a fault of the app.
                if (error !is SQLException) throw error
                emit(DataResult.Failure(DataError.Storage))
            }

    override suspend fun addEntry(text: String): DataResult<JournalEntry> {
        val trimmed = text.trim()
        require(trimmed.isNotEmpty()) { "Entry text must not be blank" }
        require(trimmed.length <= JournalEntry.MAX_TEXT_LENGTH) { "Entry text is too long" }
        val now = clock.millis()
        val entity = EntryEntity(
            // Made on the phone, so an entry has its id before any server knows it (FR-P-70).
            id = UUID.randomUUID().toString(),
            text = trimmed,
            writtenAt = now,
            isPrivate = false,
            moodRating = null,
            createdAt = now,
            updatedAt = now,
        )
        return storage {
            entryDao.insert(entity)
            entity.toModel()
        }
    }

    override suspend fun deleteEntry(id: String): DataResult<Unit> =
        storage { entryDao.deleteById(id) }

    override suspend fun clear(): DataResult<Unit> = storage { entryDao.clearJournal() }

    /**
     * Runs one database call. A database error becomes [DataError.Storage]. The exception
     * stops here and is not kept: nothing of it can reach a log or a crash report.
     */
    private inline fun <T> storage(call: () -> T): DataResult<T> =
        try {
            DataResult.Success(call())
        } catch (_: SQLException) {
            DataResult.Failure(DataError.Storage)
        }

    private fun EntryEntity.toModel(): JournalEntry =
        JournalEntry(
            id = id,
            text = text,
            writtenAtEpochMillis = writtenAt,
            isPrivate = isPrivate,
            mood = moodRating,
            createdAtEpochMillis = createdAt,
            updatedAtEpochMillis = updatedAt,
        )
}
