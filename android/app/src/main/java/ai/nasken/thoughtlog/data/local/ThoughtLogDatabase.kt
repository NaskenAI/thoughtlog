package ai.nasken.thoughtlog.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

/**
 * The app's one database: the saved entries and the unsaved draft. Room keeps the file in the
 * app's private storage. It is not encrypted by the app (decision D24): Android encrypts app
 * storage on a phone with a screen lock, and its sandbox keeps other apps out.
 *
 * The schema of every version is written to `app/schemas` and kept in git. A change to a table
 * means a higher [version] and a migration; see "Local storage" in the README.
 */
@Database(
    entities = [EntryEntity::class, DraftEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class ThoughtLogDatabase : RoomDatabase() {
    abstract fun entryDao(): EntryDao

    abstract fun draftDao(): DraftDao

    companion object {
        /** The file's name inside the app's private `databases` folder. */
        const val FILE_NAME = "thoughtlog.db"
    }
}
