package ai.nasken.thoughtlog.feature.journal

import ai.nasken.thoughtlog.data.model.JournalEntry
import androidx.lifecycle.SavedStateHandle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * Pure JVM tests (DoD: ViewModel unit tests). No Android framework, no Hilt. The clock is a
 * test clock: 3 March 2026, 9:40 pm in India (16:10 UTC). All texts are test texts.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class JournalViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val clock = TestClock(Instant.parse("2026-03-03T16:10:00Z"), ZoneId.of("Asia/Kolkata"))
    private lateinit var repository: FakeEntryRepository
    private lateinit var viewModel: JournalViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        repository = FakeEntryRepository()
        viewModel = JournalViewModel(repository, clock, SavedStateHandle())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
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

        repository.entries.value = listOf(entry("a", "2026-03-03T16:00:00Z"))
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.showsEmptyState)
    }

    @Test
    fun `a journal that cannot be read is not called empty`() = runTest {
        backgroundScope.launch { viewModel.uiState.collect() }

        repository.readFails.value = true
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.isUnreadable)
        assertFalse(state.isLoading)
        assertFalse(state.showsEmptyState)
    }

    @Test
    fun `New entry still opens the chooser when the journal cannot be read`() = runTest {
        backgroundScope.launch { viewModel.uiState.collect() }
        repository.readFails.value = true

        viewModel.onNewEntry()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.isUnreadable)
        assertTrue(viewModel.uiState.value.chooserOpen)
    }

    @Test
    fun `entries show under Today, Yesterday and a date, newest first`() = runTest {
        backgroundScope.launch { viewModel.uiState.collect() }

        repository.entries.value = listOf(
            entry("a", "2026-03-03T16:00:00Z"),
            entry("b", "2026-03-03T09:00:00Z"),
            entry("c", "2026-03-02T09:00:00Z"),
            entry("d", "2026-02-23T09:00:00Z"),
        )
        advanceUntilIdle()

        val days = viewModel.uiState.value.days
        assertEquals(
            listOf(DayLabel.Today, DayLabel.Yesterday, DayLabel.Date),
            days.map { it.label },
        )
        assertEquals(
            listOf(listOf("a", "b"), listOf("c"), listOf("d")),
            days.map { day -> day.entries.map { it.id } },
        )
    }

    @Test
    fun `after midnight an entry of today is under Yesterday`() = runTest {
        backgroundScope.launch { viewModel.uiState.collect() }
        repository.entries.value = listOf(entry("a", "2026-03-03T16:00:00Z"))
        advanceUntilIdle()
        assertEquals(listOf(DayLabel.Today), viewModel.uiState.value.days.map { it.label })

        // 19:00 UTC is half past midnight in India: the next day has begun.
        clock.now = Instant.parse("2026-03-03T19:00:00Z")
        viewModel.onResumed()
        advanceUntilIdle()

        assertEquals(listOf(DayLabel.Yesterday), viewModel.uiState.value.days.map { it.label })
    }

    @Test
    fun `a new time zone of the phone groups the entries anew`() = runTest {
        backgroundScope.launch { viewModel.uiState.collect() }
        // In India these two are on two days: 10:30 pm on 3 March and 0:30 am on 4 March.
        repository.entries.value = listOf(
            entry("late", "2026-03-03T19:00:00Z"),
            entry("early", "2026-03-03T17:00:00Z"),
        )
        clock.now = Instant.parse("2026-03-03T20:00:00Z")
        viewModel.onResumed()
        advanceUntilIdle()
        assertEquals(
            listOf(DayLabel.Today, DayLabel.Yesterday),
            viewModel.uiState.value.days.map { it.label },
        )

        // On a clock in UTC both are on 3 March, and so is "now".
        clock.zoneId = ZoneOffset.UTC
        viewModel.onResumed()
        advanceUntilIdle()

        val days = viewModel.uiState.value.days
        assertEquals(listOf(DayLabel.Today), days.map { it.label })
        assertEquals(listOf("late", "early"), days.single().entries.map { it.id })
    }

    @Test
    fun `New entry opens the chooser and closing it closes it`() = runTest {
        backgroundScope.launch { viewModel.uiState.collect() }
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.chooserOpen)

        viewModel.onNewEntry()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.chooserOpen)

        viewModel.onChooserClosed()
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.chooserOpen)
    }

    @Test
    fun `an open chooser comes back from the saved state`() = runTest {
        val savedState = SavedStateHandle()
        JournalViewModel(repository, clock, savedState).onNewEntry()

        // What Android does after it ended the app in the background: a new ViewModel, the
        // same saved state.
        val restored = JournalViewModel(repository, clock, savedState)
        backgroundScope.launch { restored.uiState.collect() }
        advanceUntilIdle()

        assertTrue(restored.uiState.value.chooserOpen)
    }

    @Test
    fun `a saved entry gives the Saved message until the screen has shown it`() = runTest {
        backgroundScope.launch { viewModel.uiState.collect() }
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.message)

        viewModel.onEntrySaved()
        advanceUntilIdle()
        assertEquals(JournalMessage.Saved, viewModel.uiState.value.message)

        viewModel.onMessageShown()
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.message)
    }

    private fun entry(
        id: String,
        writtenAt: String,
    ): JournalEntry {
        val millis = Instant.parse(writtenAt).toEpochMilli()
        return JournalEntry(
            id = id,
            text = "Test entry $id",
            writtenAtEpochMillis = millis,
            isPrivate = false,
            mood = null,
            createdAtEpochMillis = millis,
            updatedAtEpochMillis = millis,
        )
    }
}
