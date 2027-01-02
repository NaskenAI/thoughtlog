package ai.nasken.thoughtlog.data.repository

import ai.nasken.thoughtlog.data.local.EntryDao
import ai.nasken.thoughtlog.data.local.EntryEntity
import ai.nasken.thoughtlog.data.model.DataError
import ai.nasken.thoughtlog.data.model.DataResult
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID

/**
 * The repository over a fake DAO, on the JVM: no database and no phone. The expected values are
 * the rules of task D2: the id is a UUID made on the phone, times are UTC epoch milliseconds, a
 * new entry is about the moment it is saved, not private and without a mood; and the rule of
 * the README that a storage error becomes a result. All texts are test texts.
 */
class RoomEntryRepositoryTest {
    private val dao = FakeEntryDao()
    private val clock = Clock.fixed(Instant.ofEpochMilli(NOW), ZoneOffset.UTC)
    private val repository = RoomEntryRepository(dao, clock)

    @Test
    fun `a new entry is stored with a UUID, the time of now, not private and without a mood`() =
        runTest {
            val result = repository.addEntry("A walk by the lake")

            val row = dao.rows.value.single()
            // Throws when the id is not a UUID; the round trip also refuses a sloppy one.
            assertEquals(row.id, UUID.fromString(row.id).toString())
            val expectedRow = EntryEntity(
                id = row.id,
                text = "A walk by the lake",
                writtenAt = NOW,
                isPrivate = false,
                moodRating = null,
                createdAt = NOW,
                updatedAt = NOW,
            )
            assertEquals(expectedRow, row)
            val expectedEntry = JournalEntry(
                id = row.id,
                text = "A walk by the lake",
                writtenAtEpochMillis = NOW,
                isPrivate = false,
                mood = null,
                createdAtEpochMillis = NOW,
                updatedAtEpochMillis = NOW,
            )
            assertEquals(DataResult.Success(expectedEntry), result)
        }

    @Test
    fun `every entry gets its own id`() = runTest {
        repository.addEntry("First test entry")
        repository.addEntry("Second test entry")

        val (first, second) = dao.rows.value
        assertNotEquals(first.id, second.id)
    }

    @Test
    fun `the text is stored without the spaces around it`() = runTest {
        repository.addEntry("  Tea on the balcony \n")

        assertEquals("Tea on the balcony", dao.rows.value.single().text)
    }

    @Test
    fun `blank text is refused and nothing is stored`() = runTest {
        val failure = runCatching { repository.addEntry("   ") }.exceptionOrNull()

        assertTrue(failure is IllegalArgumentException)
        assertTrue(dao.rows.value.isEmpty())
    }

    @Test
    fun `text of 10,000 characters is stored and one more is refused`() = runTest {
        val atTheLimit = repository.addEntry("x".repeat(JournalEntry.MAX_TEXT_LENGTH))
        val overTheLimit =
            runCatching { repository.addEntry("x".repeat(JournalEntry.MAX_TEXT_LENGTH + 1)) }

        assertTrue(atTheLimit is DataResult.Success)
        assertTrue(overTheLimit.exceptionOrNull() is IllegalArgumentException)
        assertEquals(1, dao.rows.value.size)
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
        repository.addEntry("Keep this test entry")
        repository.addEntry("Delete this test entry")
        val toDelete = dao.rows.value.first { it.text == "Delete this test entry" }

        val result = repository.deleteEntry(toDelete.id)

        assertEquals(DataResult.Success(Unit), result)
        assertEquals(listOf("Keep this test entry"), dao.rows.value.map { it.text })
    }

    @Test
    fun `clear removes all entries and the draft`() = runTest {
        repository.addEntry("First test entry")
        repository.addEntry("Second test entry")
        dao.hasDraft = true

        val result = repository.clear()

        assertEquals(DataResult.Success(Unit), result)
        assertTrue(dao.rows.value.isEmpty())
        assertFalse(dao.hasDraft)
    }

    @Test
    fun `a database error becomes a storage failure, not an exception`() = runTest {
        repository.addEntry("Stored before the phone was full")
        dao.storageIsFull = true

        val added = repository.addEntry("Not stored")
        val deleted = repository.deleteEntry(dao.rows.value.single().id)
        val cleared = repository.clear()

        assertEquals(DataResult.Failure(DataError.Storage), added)
        assertEquals(DataResult.Failure(DataError.Storage), deleted)
        assertEquals(DataResult.Failure(DataError.Storage), cleared)
        assertEquals(listOf("Stored before the phone was full"), dao.rows.value.map { it.text })
    }

    private companion object {
        /** 22 December 2026, 16:00:00 UTC. Any fixed moment would do. */
        const val NOW = 1_797_955_200_000L
    }
}

/** Keeps the rows in memory, in the order they were added. */
private class FakeEntryDao : EntryDao {
    val rows = MutableStateFlow<List<EntryEntity>>(emptyList())

    /** True while the `draft` table has its row. */
    var hasDraft = false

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

    override suspend fun deleteById(id: String) {
        if (storageIsFull) throw SQLiteFullException()
        rows.update { current -> current.filterNot { it.id == id } }
    }

    override suspend fun deleteAll() {
        if (storageIsFull) throw SQLiteFullException()
        rows.value = emptyList()
    }

    override suspend fun clearDraft() {
        if (storageIsFull) throw SQLiteFullException()
        hasDraft = false
    }
}
