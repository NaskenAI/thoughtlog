package ai.nasken.thoughtlog.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

/** The queries on the `entries` table. Only the repository calls them. */
@Dao
interface EntryDao {
    /**
     * All entries, newest first: by the moment an entry is about, then by when it was saved.
     * Room sends the list again whenever the table changes.
     */
    @Query("SELECT * FROM entries ORDER BY written_at DESC, created_at DESC")
    fun observeAll(): Flow<List<EntryEntity>>

    @Insert
    suspend fun insert(entry: EntryEntity)

    /**
     * Stores a new entry and removes the draft it was written from, both or neither. Without
     * the transaction a saved entry could stay behind as a draft too, when the app is stopped
     * between the two steps. The draft goes first: if the entry then cannot be stored, the
     * transaction brings the draft back (ThoughtLogDatabaseTest shows it).
     */
    @Transaction
    suspend fun insertAndClearDraft(entry: EntryEntity) {
        clearDraft()
        insert(entry)
    }

    /** The same query as [DraftDao.clear]: a transaction of this DAO can only call its own. */
    @Query("DELETE FROM draft")
    suspend fun clearDraft()

    @Query("DELETE FROM entries WHERE id = :id")
    suspend fun deleteById(id: String)

    /**
     * Empties the journal: all entries and the unsaved draft, both or neither. When the second
     * step fails, the transaction brings the entries back (ThoughtLogDatabaseTest shows it).
     */
    @Transaction
    suspend fun clearJournal() {
        deleteAll()
        clearDraft()
    }

    @Query("DELETE FROM entries")
    suspend fun deleteAll()
}
