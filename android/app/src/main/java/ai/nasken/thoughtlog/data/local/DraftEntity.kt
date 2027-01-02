package ai.nasken.thoughtlog.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * The `draft` table: the one entry the patient has typed and not saved yet. There is at most
 * one row, so its key is always [SINGLE_ID]. Nothing writes it before the Write screen (task
 * D3); the table is here now, so that version 1 of the database already has it and task set 1
 * needs no migration.
 *
 * @property writtenAt the moment the entry is about, or null while the patient chose none
 * @property moodRating 1 to 5, or null when no mood is chosen
 * @property updatedAt when the draft was saved last, UTC epoch milliseconds
 */
@Entity(tableName = "draft")
data class DraftEntity(
    @PrimaryKey val id: Int = SINGLE_ID,
    val text: String,
    @ColumnInfo(name = "written_at") val writtenAt: Long?,
    @ColumnInfo(name = "is_private") val isPrivate: Boolean,
    @ColumnInfo(name = "mood_rating") val moodRating: Int?,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
) {
    companion object {
        /** The key of the only row. */
        const val SINGLE_ID = 0
    }
}
