package ai.nasken.thoughtlog.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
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

    @Query("DELETE FROM entries WHERE id = :id")
    suspend fun deleteById(id: String)
}
