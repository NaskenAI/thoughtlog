package ai.nasken.thoughtlog.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert

/** The queries on the `draft` table. The Write screen (task D3) is their first caller. */
@Dao
interface DraftDao {
    /** The unsaved entry, or null when there is none. */
    @Query("SELECT * FROM draft WHERE id = ${DraftEntity.SINGLE_ID}")
    suspend fun get(): DraftEntity?

    /** Saves the draft in place of the one before: the key is always the same. */
    @Upsert
    suspend fun save(draft: DraftEntity)

    @Query("DELETE FROM draft")
    suspend fun clear()
}
