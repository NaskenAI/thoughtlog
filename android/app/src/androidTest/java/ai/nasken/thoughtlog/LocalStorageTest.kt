package ai.nasken.thoughtlog

import ai.nasken.thoughtlog.data.local.ThoughtLogDatabase
import android.content.Context
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Where the journal is stored (task D2). Each test saves one entry or types a draft in the
 * real app and then looks at the files of the app:
 *  - the database is in the app's private folder, and no other database file is anywhere the
 *    app stores files;
 *  - the entry text is in the database folder and in no other file. That covers
 *    SharedPreferences (`shared_prefs`) and DataStore (`files/datastore`): both are folders
 *    under the private folder;
 *  - the same holds for the text of an unsaved draft (task D3).
 *
 * "Anywhere the app stores files" is: the private folder, the device-protected folder (the one
 * Android can read before the first unlock) and the app's external files, cache and OBB
 * folders. The app has no SharedPreferences, no DataStore, no sign-in tokens (task D5) and no
 * PIN hash (task D1) yet; when they come, this test already watches where the entry text goes.
 *
 * The entry and the draft are test texts. A failure message names files, never what is in
 * them.
 */
@RunWith(AndroidJUnit4::class)
class LocalStorageTest {
    @get:Rule(order = 0)
    val clearStoredData = ClearStoredDataRule()

    @get:Rule(order = 1)
    val composeRule = createAndroidComposeRule<MainActivity>()

    private val context: Context
        get() = composeRule.activity

    @Test
    fun theDatabaseIsInPrivateStorageAndNowhereElse() {
        saveOneEntry()

        val database = context.getDatabasePath(ThoughtLogDatabase.FILE_NAME).canonicalFile
        assertTrue("there is no database file at $database", database.isFile)
        assertTrue(
            "the database is not under the app's private folder",
            database.isUnder(context.dataDir),
        )
        val databaseFiles = everyFile().filter { it.isSqliteDatabase() }
        assertEquals("the database files of the app", listOf(database), databaseFiles)
    }

    @Test
    fun entryTextIsOnlyInTheDatabase() {
        saveOneEntry()

        val databaseFolder = File(context.dataDir, "databases")
        val (insideDatabase, outsideDatabase) = everyFile().partition { it.isUnder(databaseFolder) }
        // The same search that must find nothing outside finds the text inside. If it did not,
        // an empty result outside would prove nothing.
        assertTrue(
            "the search does not find the entry text in the database folder",
            insideDatabase.any { it.holds(ENTRY_TEXT) },
        )
        assertEquals(
            "files outside the database folder that hold entry text",
            emptyList<File>(),
            outsideDatabase.filter { it.holds(ENTRY_TEXT) },
        )
    }

    /**
     * Task D3: what is typed on the Write screen is kept as an unsaved draft. That is entry
     * text too, so it must be in the database and nowhere else.
     */
    @Test
    fun theTextOfAnUnsavedDraftIsOnlyInTheDatabase() {
        composeRule.completeOnboarding()
        composeRule.openWrite()
        composeRule.typeEntry(DRAFT_TEXT)

        val databaseFolder = File(context.dataDir, "databases")
        // The draft is stored a few seconds after it was typed. The wait is also the proof
        // that this search finds the text where it should be.
        composeRule.waitUntil(STORAGE_TIMEOUT_MILLIS) {
            everyFile().any { it.isUnder(databaseFolder) && it.holds(DRAFT_TEXT) }
        }
        assertEquals(
            "files outside the database folder that hold draft text",
            emptyList<File>(),
            everyFile().filter { !it.isUnder(databaseFolder) && it.holds(DRAFT_TEXT) },
        )
    }

    private fun saveOneEntry() {
        composeRule.completeOnboarding()
        composeRule.saveEntry(ENTRY_TEXT)
    }

    /** Every file in every folder the app can store files in. */
    private fun everyFile(): List<File> {
        val externalFolders =
            context.getExternalFilesDirs(null) + context.externalCacheDirs + context.obbDirs
        val folders = listOf(
            context.dataDir,
            context.createDeviceProtectedStorageContext().dataDir,
        ) + externalFolders.filterNotNull()
        return folders.flatMap { folder ->
            folder.walkTopDown().filter { it.isFile }.map { it.canonicalFile }.toList()
        }
    }

    private fun File.isUnder(folder: File): Boolean =
        canonicalPath.startsWith(folder.canonicalPath + File.separator)

    /** Every SQLite database file starts with these 16 bytes. */
    private fun File.isSqliteDatabase(): Boolean {
        val start = ByteArray(SQLITE_HEADER.size)
        val read = inputStream().use { it.read(start) }
        return read == start.size && start.contentEquals(SQLITE_HEADER)
    }

    /**
     * True when the file holds [text], written as UTF-8 or as UTF-16. Latin-1 turns every byte
     * into one character, so this is a search in the raw bytes of the file.
     */
    private fun File.holds(text: String): Boolean {
        val content = readBytes().toString(Charsets.ISO_8859_1)
        return listOf(Charsets.UTF_8, Charsets.UTF_16LE, Charsets.UTF_16BE).any { charset ->
            content.contains(text.toByteArray(charset).toString(Charsets.ISO_8859_1))
        }
    }

    private companion object {
        // Test texts only, obviously not real entries.
        const val ENTRY_TEXT = "Test entry for the storage check"
        const val DRAFT_TEXT = "Test draft for the storage check"

        val SQLITE_HEADER = "SQLite format 3\u0000".toByteArray(Charsets.US_ASCII)
    }
}
