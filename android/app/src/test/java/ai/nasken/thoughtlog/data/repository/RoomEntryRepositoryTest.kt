package ai.nasken.thoughtlog.data.repository

import ai.nasken.thoughtlog.data.local.DraftDao
import ai.nasken.thoughtlog.data.local.DraftEntity
import ai.nasken.thoughtlog.data.local.EntryDao
import ai.nasken.thoughtlog.data.local.EntryEntity
import ai.nasken.thoughtlog.data.model.DataError
import ai.nasken.thoughtlog.data.model.DataResult
import ai.nasken.thoughtlog.data.model.EntryDraft
import ai.nasken.thoughtlog.data.model.JournalEntry
import android.database.sqlite.SQLiteException
import android.database.sqlite.SQLiteFullException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID

/**
 * The repository over fake DAOs, on the JVM: no database and no phone. The expected values are
 * the rules of tasks D2 and D3: the id is a UUID made on the phone, times are UTC epoch
 * milliseconds, the text is saved in Unicode NFC and counted in code points
 * (docs/questions-android.md, row 2), saving an entry removes the draft, a draft is kept as it
 * was typed; and the rule of the README that a storage error becomes a result. All texts are
 * test texts.
 */
class RoomEntryRepositoryTest {
    private val drafts = FakeDraftDao()
    private val dao = FakeEntryDao(drafts)
    private val clock = Clock.fixed(Instant.ofEpochMilli(NOW), ZoneOffset.UTC)
    private val repository = RoomEntryRepository(dao, drafts, clock)

    @Test
    fun `a new entry is stored with a UUID, what the patient chose and the time of the save`() =
        runTest {
            val result = repository.addEntry(
                text = "A walk by the lake",
                writtenAtEpochMillis = EARLIER,
                isPrivate = true,
                mood = 4,
            )

            val row = dao.rows.value.single()
            // Throws when the id is not a UUID; the round trip also refuses a sloppy one.
            assertEquals(row.id, UUID.fromString(row.id).toString())
            val expectedRow = EntryEntity(
                id = row.id,
                text = "A walk by the lake",
                writtenAt = EARLIER,
                isPrivate = true,
                moodRating = 4,
                createdAt = NOW,
                updatedAt = NOW,
            )
            assertEquals(expectedRow, row)
            val expectedEntry = JournalEntry(
                id = row.id,
                text = "A walk by the lake",
                writtenAtEpochMillis = EARLIER,
                isPrivate = true,
                mood = 4,
                createdAtEpochMillis = NOW,
                updatedAtEpochMillis = NOW,
            )
            assertEquals(DataResult.Success(expectedEntry), result)
        }

    @Test
    fun `every entry gets its own id`() = runTest {
        add("First test entry")
        add("Second test entry")

        val (first, second) = dao.rows.value
        assertNotEquals(first.id, second.id)
    }

    @Test
    fun `the text is stored without the spaces around it`() = runTest {
        add("  Tea on the balcony \n")

        assertEquals("Tea on the balcony", dao.rows.value.single().text)
    }

    @Test
    fun `blank text is refused and nothing is stored`() = runTest {
        val failure = runCatching { add("   ") }.exceptionOrNull()

        assertTrue(failure is IllegalArgumentException)
        assertTrue(dao.rows.value.isEmpty())
    }

    @Test
    fun `text of 10,000 characters is stored and one more is refused`() = runTest {
        val atTheLimit = add("x".repeat(JournalEntry.MAX_TEXT_LENGTH))
        val overTheLimit = runCatching { add("x".repeat(JournalEntry.MAX_TEXT_LENGTH + 1)) }

        assertTrue(atTheLimit is DataResult.Success)
        assertTrue(overTheLimit.exceptionOrNull() is IllegalArgumentException)
        assertEquals(1, dao.rows.value.size)
    }

    @Test
    fun `the text is stored in NFC, and the limit counts that form`() = runTest {
        // 10,000 times "e" + COMBINING ACUTE ACCENT: 20,000 as typed, 10,000 in NFC.
        val result = add("e\u0301".repeat(JournalEntry.MAX_TEXT_LENGTH))

        assertTrue(result is DataResult.Success)
        assertEquals("\u00E9".repeat(JournalEntry.MAX_TEXT_LENGTH), dao.rows.value.single().text)
    }

    @Test
    fun `a mood outside 1 to 5 is refused`() = runTest {
        val tooLow = runCatching { repository.addEntry("Test entry", NOW, false, 0) }
        val tooHigh = runCatching { repository.addEntry("Test entry", NOW, false, 6) }

        assertTrue(tooLow.exceptionOrNull() is IllegalArgumentException)
        assertTrue(tooHigh.exceptionOrNull() is IllegalArgumentException)
        assertTrue(dao.rows.value.isEmpty())
    }

    @Test
    fun `entries come in the order of the database, with every field`() = runTest {
        dao.rows.value = listOf(
            EntryEntity(
                id = "11111111-1111-4111-8111-111111111111",
                text = "Later test entry",
                writtenAt = 2_000L,
                isPrivate = true,
                moodRating = 4,
                createdAt = 2_500L,
                updatedAt = 3_000L,
            ),
            EntryEntity(
                id = "22222222-2222-4222-8222-222222222222",
                text = "Earlier test entry",
                writtenAt = 1_000L,
                isPrivate = false,
                moodRating = null,
                createdAt = 1_000L,
                updatedAt = 1_000L,
            ),
        )

        val expected = listOf(
            JournalEntry(
                id = "11111111-1111-4111-8111-111111111111",
                text = "Later test entry",
                writtenAtEpochMillis = 2_000L,
                isPrivate = true,
                mood = 4,
                createdAtEpochMillis = 2_500L,
                updatedAtEpochMillis = 3_000L,
            ),
            JournalEntry(
                id = "22222222-2222-4222-8222-222222222222",
                text = "Earlier test entry",
                writtenAtEpochMillis = 1_000L,
                isPrivate = false,
                mood = null,
                createdAtEpochMillis = 1_000L,
                updatedAtEpochMillis = 1_000L,
            ),
        )
        assertEquals(DataResult.Success(expected), repository.observeEntries().first())
    }

    @Test
    fun `entries that cannot be read are a storage failure, not an exception`() = runTest {
        dao.readError = SQLiteException()

        val answers = repository.observeEntries().toList()

        assertEquals(listOf(DataResult.Failure(DataError.Storage)), answers)
    }

    @Test
    fun `an error that is not from the database is not hidden`() = runTest {
        dao.readError = IllegalStateException()

        val failure = runCatching { repository.observeEntries().toList() }.exceptionOrNull()

        assertTrue(failure is IllegalStateException)
    }

    @Test
    fun `delete removes only the entry with that id`() = runTest {
        add("Keep this test entry")
        add("Delete this test entry")
        val toDelete = dao.rows.value.first { it.text == "Delete this test entry" }

        val result = repository.deleteEntry(toDelete.id)

        assertEquals(DataResult.Success(Unit), result)
        assertEquals(listOf("Keep this test entry"), dao.rows.value.map { it.text })
    }

    @Test
    fun `the draft is kept as it was typed and comes back with every field`() = runTest {
        assertEquals(DataResult.Success(null), repository.getDraft())
        // Not NFC and with spaces around it: a draft is not changed.
        val draft = EntryDraft(
            text = " Half a thought, e\u0301 ",
            writtenAtEpochMillis = EARLIER,
            isPrivate = true,
            mood = 2,
        )

        val saved = repository.saveDraft(draft)

        assertEquals(DataResult.Success(Unit), saved)
        val expectedRow = DraftEntity(
            id = DraftEntity.SINGLE_ID,
            text = " Half a thought, e\u0301 ",
            writtenAt = EARLIER,
            isPrivate = true,
            moodRating = 2,
            updatedAt = NOW,
        )
        assertEquals(expectedRow, drafts.row)
        assertEquals(DataResult.Success(draft), repository.getDraft())
    }

    @Test
    fun `a new draft takes the place of the one before`() = runTest {
        repository.saveDraft(EntryDraft(text = "Half a thought", mood = 2))

        repository.saveDraft(EntryDraft(text = "Half a thought, and more"))

        assertEquals(
            DataResult.Success(EntryDraft(text = "Half a thought, and more")),
            repository.getDraft(),
        )
    }

    @Test
    fun `saving an entry removes the draft`() = runTest {
        repository.saveDraft(EntryDraft(text = "A walk by the lake"))

        add("A walk by the lake")

        assertNull(drafts.row)
        assertEquals(DataResult.Success(null), repository.getDraft())
    }

    @Test
    fun `clearing removes the draft, and no draft is not an error`() = runTest {
        repository.saveDraft(EntryDraft(text = "Half a thought"))

        assertEquals(DataResult.Success(Unit), repository.clearDraft())
        assertNull(drafts.row)
        assertEquals(DataResult.Success(Unit), repository.clearDraft())
    }

    @Test
    fun `clear removes all entries and the draft`() = runTest {
        add("First test entry")
        add("Second test entry")
        repository.saveDraft(EntryDraft(text = "Half a thought"))

        val result = repository.clear()

        assertEquals(DataResult.Success(Unit), result)
        assertTrue(dao.rows.value.isEmpty())
        assertNull(drafts.row)
    }

    @Test
    fun `a database error becomes a storage failure, not an exception`() = runTest {
        add("Stored before the phone was full")
        repository.saveDraft(EntryDraft(text = "Typed before the phone was full"))
        dao.storageIsFull = true
        drafts.storageIsFull = true

        val added = add("Not stored")
        val deleted = repository.deleteEntry(dao.rows.value.single().id)
        val draftSaved = repository.saveDraft(EntryDraft(text = "Not stored"))
        val draftRead = repository.getDraft()
        val draftCleared = repository.clearDraft()
        val cleared = repository.clear()

        val failure = DataResult.Failure(DataError.Storage)
        assertEquals(failure, added)
        assertEquals(failure, deleted)
        assertEquals(failure, draftSaved)
        assertEquals(failure, draftRead)
        assertEquals(failure, draftCleared)
        assertEquals(failure, cleared)
        assertEquals(listOf("Stored before the phone was full"), dao.rows.value.map { it.text })
        // A save that failed keeps the draft: nothing typed is lost.
        assertEquals("Typed before the phone was full", drafts.row?.text)
    }

    /** A plain entry about this moment: for the tests that are not about the other fields. */
    private suspend fun add(text: String): DataResult<JournalEntry> =
        repository.addEntry(text = text, writtenAtEpochMillis = NOW, isPrivate = false, mood = null)

    private companion object {
        /** 22 December 2026, 16:00:00 UTC. Any fixed moment would do. */
        const val NOW = 1_797_955_200_000L

        /** One day before [NOW]: the moment an entry is about can be earlier than its save. */
        const val EARLIER = NOW - 86_400_000L
    }
}

/** Keeps the one draft row in memory. */
private class FakeDraftDao : DraftDao {
    var row: DraftEntity? = null

    /** While true every call fails the way SQLite fails on a full phone. */
    var storageIsFull = false

    override suspend fun get(): DraftEntity? {
        if (storageIsFull) throw SQLiteFullException()
        return row
    }

    override suspend fun save(draft: DraftEntity) {
        if (storageIsFull) throw SQLiteFullException()
        row = draft
    }

    override suspend fun clear() {
        if (storageIsFull) throw SQLiteFullException()
        row = null
    }
}

/**
 * Keeps the rows in memory, in the order they were added. `insertAndClearDraft` and
 * `clearJournal` are the DAO's own code; here they run without a transaction (the transactions
 * are tested on a device, in ThoughtLogDatabaseTest).
 */
private class FakeEntryDao(private val drafts: FakeDraftDao) : EntryDao {
    val rows = MutableStateFlow<List<EntryEntity>>(emptyList())

    /** While true every write fails the way SQLite fails on a full phone. */
    var storageIsFull = false

    /** While set, the query for the entries throws it. */
    var readError: Exception? = null

    override fun observeAll(): Flow<List<EntryEntity>> =
        readError?.let { error -> flow { throw error } } ?: rows

    override suspend fun insert(entry: EntryEntity) {
        if (storageIsFull) throw SQLiteFullException()
        rows.update { current -> current + entry }
    }

    override suspend fun clearDraft() {
        drafts.clear()
    }

    override suspend fun deleteAll() {
        if (storageIsFull) throw SQLiteFullException()
        rows.value = emptyList()
    }

    override suspend fun deleteById(id: String) {
        if (storageIsFull) throw SQLiteFullException()
        rows.update { current -> current.filterNot { it.id == id } }
    }
}
