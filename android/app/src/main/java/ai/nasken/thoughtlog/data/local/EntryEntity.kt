package ai.nasken.thoughtlog.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * One row of the `entries` table: a saved journal entry. The column names are the entry fields
 * of the API (spec section 13: `written_at`, `is_private`, `mood_rating`), so the upload of
 * task D5 maps them one to one. All times are UTC epoch milliseconds.
 *
 * @property id a UUID made on the phone (spec FR-P-70)
 * @property writtenAt the moment the entry is about; the patient can set an earlier one
 * @property moodRating 1 to 5, or null when no mood was chosen
 * @property createdAt when the entry was saved first
 * @property updatedAt when the entry was changed last
 */
@Entity(tableName = "entries")
data class EntryEntity(
    @PrimaryKey val id: String,
    val text: String,
    @ColumnInfo(name = "written_at") val writtenAt: Long,
    @ColumnInfo(name = "is_private") val isPrivate: Boolean,
    @ColumnInfo(name = "mood_rating") val moodRating: Int?,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)
