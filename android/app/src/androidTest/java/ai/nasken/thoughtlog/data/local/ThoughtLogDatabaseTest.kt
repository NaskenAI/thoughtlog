package ai.nasken.thoughtlog.data.local

import android.content.Context
import android.database.SQLException
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The two tables on a device, without the app around them (task D2). Each test gets an empty
 * database in memory. The last test uses a file of its own: it closes the database and opens
 * the file again, which is what a restart of the app does to the app's database. All texts are
 * test texts.
 */
@RunWith(AndroidJUnit4::class)
class ThoughtLogDatabaseTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var database: ThoughtLogDatabase

    @Before
    fun openAnEmptyDatabase() {
        database = Room.inMemoryDatabaseBuilder(context, ThoughtLogDatabase::class.java).build()
    }

    @After
    fun closeAndRemoveTheTestFile() {
        database.close()
        context.deleteDatabase(TEST_FILE)
    }

    @Test
    fun entriesComeNewestFirstByTheMomentTheyAreAbout() = runBlocking {
        val entries = database.entryDao()
        // "middle" and "last saved" are about the same moment; "about later" was saved between
        // them and is about a later moment.
        entries.insert(entry(id = "middle", writtenAt = 1_000L, createdAt = 5_000L))
        entries.insert(entry(id = "about later", writtenAt = 3_000L, createdAt = 6_000L))
        entries.insert(entry(id = "last saved", writtenAt = 1_000L, createdAt = 7_000L))

        val ids = entries.observeAll().first().map { it.id }

        assertEquals(listOf("about later", "last saved", "middle"), ids)
    }

    @Test
    fun anEntryComesBackWithEveryField() = runBlocking {
        val privateWithMood = EntryEntity(
            id = "11111111-1111-4111-8111-111111111111",
            text = "Test entry: a walk by the lake",
            writtenAt = 2_000L,
            isPrivate = true,
            moodRating = 4,
            createdAt = 2_500L,
            updatedAt = 3_000L,
        )
        val plain = EntryEntity(
            id = "22222222-2222-4222-8222-222222222222",
            text = "Test entry: tea on the balcony",
            writtenAt = 1_000L,
            isPrivate = false,
            moodRating = null,
            createdAt = 1_000L,
            updatedAt = 1_000L,
        )
        database.entryDao().insert(privateWithMood)
        database.entryDao().insert(plain)

        assertEquals(listOf(privateWithMood, plain), database.entryDao().observeAll().first())
    }

    @Test
    fun deleteRemovesOnlyTheEntryWithThatId() = runBlocking {
        val entries = database.entryDao()
        entries.insert(entry(id = "keep", writtenAt = 2_000L, createdAt = 2_000L))
        entries.insert(entry(id = "delete", writtenAt = 1_000L, createdAt = 1_000L))

        entries.deleteById("delete")
        // An id that is not there changes nothing.
        entries.deleteById("never saved")

        assertEquals(listOf("keep"), entries.observeAll().first().map { it.id })
    }

    @Test
    fun thereIsOneDraftAndTheNextOneTakesItsPlace() = runBlocking {
        val drafts = database.draftDao()
        assertNull(drafts.get())

        drafts.save(FIRST_DRAFT)
        assertEquals(FIRST_DRAFT, drafts.get())

        drafts.save(SECOND_DRAFT)
        assertEquals(SECOND_DRAFT, drafts.get())

        drafts.clear()
        assertNull(drafts.get())
    }

    /** Task D3: Save on the Write screen stores the entry and removes the draft in one step. */
    @Test
    fun savingAnEntryRemovesTheDraftItWasWrittenFrom() = runBlocking {
        val written = entry(id = "written", writtenAt = 1_000L, createdAt = 1_000L)
        database.draftDao().save(FIRST_DRAFT)

        database.entryDao().insertAndClearDraft(written)

        assertEquals(listOf(written), database.entryDao().observeAll().first())
        assertNull(database.draftDao().get())
    }

    /**
     * Both or neither: when the entry cannot be stored, the draft is not lost. A second entry
     * with the id of the first cannot be stored, because the id is the key of the table.
     */
    @Test
    fun whenTheEntryCannotBeStoredTheDraftStays() = runBlocking {
        val first = entry(id = "same id", writtenAt = 1_000L, createdAt = 1_000L)
        database.entryDao().insert(first)
        database.draftDao().save(FIRST_DRAFT)

        val failure = runCatching { database.entryDao().insertAndClearDraft(first) }

        assertTrue("an entry with a used id was stored", failure.isFailure)
        assertEquals(FIRST_DRAFT, database.draftDao().get())
        assertEquals(listOf(first), database.entryDao().observeAll().first())
    }

    @Test
    fun clearJournalRemovesAllEntriesAndTheDraft() = runBlocking {
        val entries = database.entryDao()
        entries.insert(entry(id = "first", writtenAt = 1_000L, createdAt = 1_000L))
        entries.insert(entry(id = "second", writtenAt = 2_000L, createdAt = 2_000L))
        database.draftDao().save(FIRST_DRAFT)

        entries.clearJournal()

        assertEquals(emptyList<EntryEntity>(), entries.observeAll().first())
        assertNull(database.draftDao().get())
    }

    /** Both or neither: here the database refuses to delete the draft, the second step. */
    @Test
    fun whenTheDraftCannotBeDeletedTheEntriesStayToo() = runBlocking {
        val kept = entry(id = "kept", writtenAt = 1_000L, createdAt = 1_000L)
        database.entryDao().insert(kept)
        database.draftDao().save(FIRST_DRAFT)
        database.openHelper.writableDatabase.execSQL(
            "CREATE TRIGGER refuse BEFORE DELETE ON draft BEGIN SELECT RAISE(ABORT, 'test'); END",
        )

        val failure = runCatching { database.entryDao().clearJournal() }.exceptionOrNull()

        assertTrue("the delete did not fail", failure is SQLException)
        assertEquals(listOf(kept), database.entryDao().observeAll().first())
        assertEquals(FIRST_DRAFT, database.draftDao().get())
    }

    @Test
    fun entriesAndTheDraftAreStillThereAfterTheDatabaseWasClosed() = runBlocking {
        val saved = entry(id = "saved before the close", writtenAt = 1_000L, createdAt = 1_000L)
        val before = databaseInTheTestFile()
        before.entryDao().insert(saved)
        before.draftDao().save(SECOND_DRAFT)
        before.close()

        val after = databaseInTheTestFile()
        try {
            assertEquals(listOf(saved), after.entryDao().observeAll().first())
            assertEquals(SECOND_DRAFT, after.draftDao().get())
        } finally {
            after.close()
        }
    }

    /** A database in a file, in the app's private folder like the app's own, under another name. */
    private fun databaseInTheTestFile(): ThoughtLogDatabase =
        Room.databaseBuilder(context, ThoughtLogDatabase::class.java, TEST_FILE).build()

    private fun entry(
        id: String,
        writtenAt: Long,
        createdAt: Long,
    ): EntryEntity =
        EntryEntity(
            id = id,
            text = "Test entry $id",
            writtenAt = writtenAt,
            isPrivate = false,
            moodRating = null,
            createdAt = createdAt,
            updatedAt = createdAt,
        )

    private companion object {
        const val TEST_FILE = "database-test.db"

        val FIRST_DRAFT = DraftEntity(
            text = "Test draft: first words",
            writtenAt = null,
            isPrivate = false,
            moodRating = null,
            updatedAt = 1_000L,
        )
        val SECOND_DRAFT = DraftEntity(
            text = "Test draft: first words, and more",
            writtenAt = 500L,
            isPrivate = true,
            moodRating = 2,
            updatedAt = 2_000L,
        )
    }
}
