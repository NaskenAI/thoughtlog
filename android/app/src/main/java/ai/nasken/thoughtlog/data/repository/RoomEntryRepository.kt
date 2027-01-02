package ai.nasken.thoughtlog.data.repository

import ai.nasken.thoughtlog.data.local.DraftDao
import ai.nasken.thoughtlog.data.local.DraftEntity
import ai.nasken.thoughtlog.data.local.EntryDao
import ai.nasken.thoughtlog.data.local.EntryEntity
import ai.nasken.thoughtlog.data.model.DataError
import ai.nasken.thoughtlog.data.model.DataResult
import ai.nasken.thoughtlog.data.model.EntryDraft
import ai.nasken.thoughtlog.data.model.EntryText
import ai.nasken.thoughtlog.data.model.JournalEntry
import android.database.SQLException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.util.UUID
import javax.inject.Inject

/**
 * Journal entries and the unsaved draft in the Room database, in the app's private storage
 * (task D2). Room entities stay inside `data/`: this class turns them into [JournalEntry] and
 * [EntryDraft].
 */
class RoomEntryRepository @Inject constructor(
    private val entryDao: EntryDao,
    private val draftDao: DraftDao,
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

    override suspend fun addEntry(
        text: String,
        writtenAtEpochMillis: Long,
        isPrivate: Boolean,
        mood: Int?,
    ): DataResult<JournalEntry> {
        // NFC first: the limit is counted on this form, and this form is saved (row 2 of
        // docs/questions-android.md).
        val stored = EntryText.normalize(text).trim()
        require(stored.isNotEmpty()) { "Entry text must not be blank" }
        require(EntryText.length(stored) <= JournalEntry.MAX_TEXT_LENGTH) {
            "Entry text is too long"
        }
        require(mood == null || mood in JournalEntry.MOODS) { "Mood must be 1 to 5" }
        val now = clock.millis()
        val entity = EntryEntity(
            // Made on the phone, so an entry has its id before any server knows it (FR-P-70).
            id = UUID.randomUUID().toString(),
            text = stored,
            writtenAt = writtenAtEpochMillis,
            isPrivate = isPrivate,
            moodRating = mood,
            createdAt = now,
            updatedAt = now,
        )
        return storage {
            entryDao.insertAndClearDraft(entity)
            entity.toModel()
        }
    }

    override suspend fun deleteEntry(id: String): DataResult<Unit> =
        storage { entryDao.deleteById(id) }

    override suspend fun getDraft(): DataResult<EntryDraft?> =
        storage { draftDao.get()?.toModel() }

    override suspend fun saveDraft(draft: EntryDraft): DataResult<Unit> =
        storage {
            draftDao.save(
                DraftEntity(
                    // As it was typed: a draft comes back exactly as the patient left it.
                    text = draft.text,
                    writtenAt = draft.writtenAtEpochMillis,
                    isPrivate = draft.isPrivate,
                    moodRating = draft.mood,
                    updatedAt = clock.millis(),
                ),
            )
        }

    override suspend fun clearDraft(): DataResult<Unit> = storage { draftDao.clear() }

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

    private fun DraftEntity.toModel(): EntryDraft =
        EntryDraft(
            text = text,
            writtenAtEpochMillis = writtenAt,
            isPrivate = isPrivate,
            mood = moodRating,
        )
}
