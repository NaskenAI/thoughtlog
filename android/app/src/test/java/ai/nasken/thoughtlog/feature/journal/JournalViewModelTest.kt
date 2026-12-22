package ai.nasken.thoughtlog.feature.journal

import ai.nasken.thoughtlog.data.model.DataError
import ai.nasken.thoughtlog.data.model.DataResult
import ai.nasken.thoughtlog.data.model.JournalEntry
import ai.nasken.thoughtlog.data.repository.EntryRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Pure JVM tests (DoD: ViewModel unit tests). No Android framework, no Hilt. */
@OptIn(ExperimentalCoroutinesApi::class)
class JournalViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private lateinit var repository: FakeEntryRepository
    private lateinit var viewModel: JournalViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        repository = FakeEntryRepository()
        viewModel = JournalViewModel(repository)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `blank draft cannot be saved`() = runTest {
        backgroundScope.launch { viewModel.uiState.collect() }

        viewModel.onDraftChanged("   ")
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.canSave)
    }

    @Test
    fun `typing a draft enables save`() = runTest {
        backgroundScope.launch { viewModel.uiState.collect() }

        viewModel.onDraftChanged("First thought")
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.canSave)
    }

    @Test
    fun `save adds the entry on top and clears the draft`() = runTest {
        backgroundScope.launch { viewModel.uiState.collect() }

        viewModel.onDraftChanged("First thought")
        viewModel.saveDraft()
        viewModel.onDraftChanged("Second thought")
        viewModel.saveDraft()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(listOf("Second thought", "First thought"), state.entries.map { it.text })
        assertEquals("", state.draft)
    }

    @Test
    fun `draft is cut at the character limit`() = runTest {
        backgroundScope.launch { viewModel.uiState.collect() }

        viewModel.onDraftChanged("x".repeat(JournalEntry.MAX_TEXT_LENGTH + 5))
        advanceUntilIdle()

        assertEquals(JournalEntry.MAX_TEXT_LENGTH, viewModel.uiState.value.draft.length)
        assertEquals(0, viewModel.uiState.value.remainingChars)
    }

    @Test
    fun `delete removes only that entry`() = runTest {
        backgroundScope.launch { viewModel.uiState.collect() }

        viewModel.onDraftChanged("Keep me")
        viewModel.saveDraft()
        viewModel.onDraftChanged("Delete me")
        viewModel.saveDraft()
        advanceUntilIdle()
        val toDelete = viewModel.uiState.value.entries.first { it.text == "Delete me" }

        viewModel.deleteEntry(toDelete.id)
        advanceUntilIdle()

        assertEquals(listOf("Keep me"), viewModel.uiState.value.entries.map { it.text })
    }

    @Test
    fun `the empty sentence waits for the first answer of the storage`() = runTest {
        // Nobody reads the state yet, so the storage was not asked: empty or not is unknown.
        assertTrue(viewModel.uiState.value.isLoading)
        assertFalse(viewModel.uiState.value.showsEmptyState)

        backgroundScope.launch { viewModel.uiState.collect() }
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isLoading)
        assertTrue(viewModel.uiState.value.showsEmptyState)
    }

    @Test
    fun `a journal with an entry does not show the empty sentence`() = runTest {
        backgroundScope.launch { viewModel.uiState.collect() }

        viewModel.onDraftChanged("First thought")
        viewModel.saveDraft()
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.showsEmptyState)
    }

    @Test
    fun `a save that fails keeps the typed text and adds no entry`() = runTest {
        backgroundScope.launch { viewModel.uiState.collect() }
        repository.storageFails = true

        viewModel.onDraftChanged("First thought")
        viewModel.saveDraft()
        advanceUntilIdle()

        assertEquals("First thought", viewModel.uiState.value.draft)
        assertEquals(emptyList<JournalEntry>(), viewModel.uiState.value.entries)

        // The same text can be saved once the storage works again.
        repository.storageFails = false
        viewModel.saveDraft()
        advanceUntilIdle()

        assertEquals(listOf("First thought"), viewModel.uiState.value.entries.map { it.text })
        assertEquals("", viewModel.uiState.value.draft)
    }

    @Test
    fun `a second Save while the first is still being stored adds no second entry`() = runTest {
        backgroundScope.launch { viewModel.uiState.collect() }
        val stored = CompletableDeferred<Unit>()
        repository.waitsFor = stored
        viewModel.onDraftChanged("First thought")

        viewModel.saveDraft()
        viewModel.saveDraft()
        stored.complete(Unit)
        advanceUntilIdle()

        assertEquals(listOf("First thought"), viewModel.uiState.value.entries.map { it.text })
        assertEquals("", viewModel.uiState.value.draft)

        // The next entry can be saved as usual.
        repository.waitsFor = null
        viewModel.onDraftChanged("Second thought")
        viewModel.saveDraft()
        advanceUntilIdle()

        assertEquals(
            listOf("Second thought", "First thought"),
            viewModel.uiState.value.entries.map { it.text },
        )
    }

    @Test
    fun `a delete that fails keeps the entry`() = runTest {
        backgroundScope.launch { viewModel.uiState.collect() }
        viewModel.onDraftChanged("Keep me")
        viewModel.saveDraft()
        advanceUntilIdle()
        repository.storageFails = true

        viewModel.deleteEntry(viewModel.uiState.value.entries.single().id)
        advanceUntilIdle()

        assertEquals(listOf("Keep me"), viewModel.uiState.value.entries.map { it.text })
    }
}

/** In-memory fake so the test never touches Hilt or storage. */
private class FakeEntryRepository : EntryRepository {
    private val entries = MutableStateFlow<List<JournalEntry>>(emptyList())
    private var nextId = 1

    /** While set, a save does not finish before it is completed: a slow storage. */
    var waitsFor: CompletableDeferred<Unit>? = null

    /** While true every write fails, as on a phone whose storage is full. */
    var storageFails = false

    override fun observeEntries(): Flow<List<JournalEntry>> = entries

    override suspend fun addEntry(text: String): DataResult<JournalEntry> {
        waitsFor?.await()
        if (storageFails) return DataResult.Failure(DataError.Storage)
        val entry = JournalEntry(
            id = "entry-${nextId++}",
            text = text,
            writtenAtEpochMillis = 0L,
            isPrivate = false,
            mood = null,
            createdAtEpochMillis = 0L,
            updatedAtEpochMillis = 0L,
        )
        entries.update { current -> listOf(entry) + current }
        return DataResult.Success(entry)
    }

    override suspend fun deleteEntry(id: String): DataResult<Unit> {
        if (storageFails) return DataResult.Failure(DataError.Storage)
        entries.update { current -> current.filterNot { it.id == id } }
        return DataResult.Success(Unit)
    }
}
