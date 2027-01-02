package ai.nasken.thoughtlog.feature.journal

import ai.nasken.thoughtlog.data.model.EntryDraft
import ai.nasken.thoughtlog.data.model.JournalEntry
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.job
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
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
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * The rules of the Write screen on the JVM. Expected values: design doc section 6.1 (Save is on
 * once there is text; Close asks when there is text; the line "Today, 9:40 pm"), spec FR-P-12
 * (an unsaved entry is saved on the phone every few seconds), docs/questions-android.md row 2
 * (the 10,000 limit) and rows 34 and 35 (what is proposed). The clock is a test clock: 3 March
 * 2026, 9:40 pm in India (16:10 UTC). All texts are test texts.
 *
 * The ViewModel saves the draft in a loop that only ends with the screen. So these tests move
 * the time with advanceTimeBy and never call advanceUntilIdle, which would not come back, and
 * the helper at the end of this class ends the loop with the test.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class WriteViewModelTest {
    private val clock = TestClock(Instant.parse(OPENED), ZoneId.of("Asia/Kolkata"))
    private val repository = FakeEntryRepository()

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    // The 10,000 limit

    @Test
    fun `text of 10,000 characters can be saved and one more cannot`() {
        val atTheLimit = TextStatus.of("x".repeat(10_000))
        val overTheLimit = TextStatus.of("x".repeat(10_001))

        assertTrue(atTheLimit.canBeSaved)
        assertFalse(atTheLimit.isOverLimit)
        assertEquals(0, atTheLimit.charsLeft)
        assertFalse(overTheLimit.canBeSaved)
        assertTrue(overTheLimit.isOverLimit)
        assertEquals(-1, overTheLimit.charsLeft)
    }

    @Test
    fun `the limit counts a letter with a separate accent once`() {
        // 10,000 times "e" + COMBINING ACUTE ACCENT: 20,000 typed, 10,000 in NFC.
        val status = TextStatus.of("e\u0301".repeat(10_000))

        assertEquals(10_000, status.length)
        assertTrue(status.canBeSaved)
    }

    @Test
    fun `the limit counts an emoji of several code points as several`() {
        // MAN, ZERO WIDTH JOINER, WOMAN, ZERO WIDTH JOINER, GIRL: five code points.
        val family = "\uD83D\uDC68\u200D\uD83D\uDC69\u200D\uD83D\uDC67"

        assertEquals(10_000, TextStatus.of(family.repeat(2_000)).length)
        assertTrue(TextStatus.of(family.repeat(2_000)).canBeSaved)
        assertFalse(TextStatus.of(family.repeat(2_000) + "x").canBeSaved)
    }

    @Test
    fun `the counter shows only for the last 500 characters`() {
        assertFalse(TextStatus.of("x".repeat(9_499)).showsCounter)
        assertTrue(TextStatus.of("x".repeat(9_500)).showsCounter)
        assertEquals(500, TextStatus.of("x".repeat(9_500)).charsLeft)
        assertTrue(TextStatus.of("x".repeat(10_000)).showsCounter)
        // Over the limit the sentence takes the counter's place.
        assertFalse(TextStatus.of("x".repeat(10_001)).showsCounter)
    }

    @Test
    fun `typing over the limit does not change the text`() = runTest {
        val viewModel = viewModel()
        val tooLong = "x".repeat(JournalEntry.MAX_TEXT_LENGTH + 5)

        viewModel.text.setTextAndPlaceCursorAtEnd(tooLong)

        assertEquals(tooLong, viewModel.text.text.toString())
        assertFalse(viewModel.textStatus.canBeSaved)
        viewModel.save()
        assertTrue(repository.entries.value.isEmpty())
        assertFalse(viewModel.uiState.value.saved)
    }

    // Save

    @Test
    fun `Save is off without text and on once there is text`() = runTest {
        val viewModel = viewModel()
        assertFalse(viewModel.textStatus.canBeSaved)

        viewModel.text.setTextAndPlaceCursorAtEnd("   ")
        assertFalse(viewModel.textStatus.canBeSaved)

        viewModel.text.setTextAndPlaceCursorAtEnd("A walk by the lake")
        assertTrue(viewModel.textStatus.canBeSaved)
    }

    @Test
    fun `Save stores the text, the moment the screen was opened, the mood and private`() =
        runTest {
            val viewModel = viewModel()
            viewModel.text.setTextAndPlaceCursorAtEnd("A walk by the lake")
            viewModel.onMoodChosen(4)
            viewModel.onPrivateChanged(true)
            // Ten minutes of writing: the entry is still about the moment the screen opened.
            clock.now = clock.now.plusSeconds(600)

            viewModel.save()

            val entry = repository.entries.value.single()
            assertEquals("A walk by the lake", entry.text)
            assertEquals(OPENED_AT, entry.writtenAtEpochMillis)
            assertEquals(4, entry.mood)
            assertTrue(entry.isPrivate)
            assertTrue(viewModel.uiState.value.saved)

            viewModel.onSavedHandled()
            assertFalse(viewModel.uiState.value.saved)
        }

    @Test
    fun `a new entry is not private and has no mood until the patient chooses`() = runTest {
        val viewModel = viewModel()
        viewModel.text.setTextAndPlaceCursorAtEnd("Tea on the balcony")

        viewModel.save()

        val entry = repository.entries.value.single()
        assertFalse(entry.isPrivate)
        assertNull(entry.mood)
    }

    @Test
    fun `a chosen mood can be taken off again`() = runTest {
        val viewModel = viewModel()

        viewModel.onMoodRequested()
        assertEquals(WriteDialog.Mood, viewModel.uiState.value.dialog)
        viewModel.onMoodChosen(2)
        assertEquals(2, viewModel.uiState.value.mood)
        assertNull(viewModel.uiState.value.dialog)

        viewModel.onMoodChosen(null)
        assertNull(viewModel.uiState.value.mood)
    }

    @Test
    fun `a save that fails keeps the text and the screen`() = runTest {
        val viewModel = viewModel()
        viewModel.text.setTextAndPlaceCursorAtEnd("First thought")
        repository.storageFails = true

        viewModel.save()

        assertEquals("First thought", viewModel.text.text.toString())
        assertFalse(viewModel.uiState.value.saved)
        assertTrue(repository.entries.value.isEmpty())

        // The same text can be saved once the storage works again.
        repository.storageFails = false
        viewModel.save()

        assertEquals(listOf("First thought"), repository.entries.value.map { it.text })
        assertTrue(viewModel.uiState.value.saved)
    }

    @Test
    fun `a second Save while the first is still being stored adds no second entry`() = runTest {
        val viewModel = viewModel()
        viewModel.text.setTextAndPlaceCursorAtEnd("First thought")
        val stored = CompletableDeferred<Unit>()
        repository.saveWaitsFor = stored

        viewModel.save()
        viewModel.save()
        stored.complete(Unit)

        assertEquals(listOf("First thought"), repository.entries.value.map { it.text })
    }

    // The line under the bar: the moment the entry is about

    @Test
    fun `the entry is about today and the time the screen was opened`() = runTest {
        val state = viewModel().uiState.value

        assertEquals(OPENED_AT, state.writtenAtEpochMillis)
        assertEquals(DayLabel.Today, state.writtenDay)
        // 16:10 UTC is 9:40 pm in India; the pickers start there, and today is the last day.
        val today = utcMidnight("2026-03-03")
        assertEquals(PickerStart(today, 21, 40, today), state.pickers)
    }

    @Test
    fun `a chosen day and time are read on the phone's clock`() = runTest {
        val viewModel = viewModel()

        viewModel.onChangeTimeRequested()
        assertEquals(WriteDialog.Date, viewModel.uiState.value.dialog)
        viewModel.onDateChosen(utcMidnight("2026-03-02"))
        assertEquals(WriteDialog.Time, viewModel.uiState.value.dialog)
        viewModel.onTimeChosen(hour = 8, minute = 15)

        // 8:15 am on 2 March in India is 02:45 UTC.
        val chosen = Instant.parse("2026-03-02T02:45:00Z").toEpochMilli()
        val state = viewModel.uiState.value
        assertNull(state.dialog)
        assertEquals(chosen, state.writtenAtEpochMillis)
        assertEquals(DayLabel.Yesterday, state.writtenDay)
        assertEquals(
            PickerStart(utcMidnight("2026-03-02"), 8, 15, utcMidnight("2026-03-03")),
            state.pickers,
        )

        viewModel.text.setTextAndPlaceCursorAtEnd("About yesterday morning")
        viewModel.save()
        assertEquals(chosen, repository.entries.value.single().writtenAtEpochMillis)
    }

    @Test
    fun `a moment that has not come yet is not taken`() = runTest {
        val viewModel = viewModel()
        viewModel.onChangeTimeRequested()
        viewModel.onDateChosen(utcMidnight("2026-03-03"))

        // It is 9:40 pm; 9:41 pm has not come yet.
        viewModel.onTimeChosen(hour = 21, minute = 41)

        assertTrue(viewModel.uiState.value.timeInFuture)
        assertEquals(WriteDialog.Time, viewModel.uiState.value.dialog)
        assertEquals(OPENED_AT, viewModel.uiState.value.writtenAtEpochMillis)

        // This very minute is fine.
        viewModel.onTimeChosen(hour = 21, minute = 40)

        assertFalse(viewModel.uiState.value.timeInFuture)
        assertNull(viewModel.uiState.value.dialog)
        assertEquals(OPENED_AT, viewModel.uiState.value.writtenAtEpochMillis)
    }

    @Test
    fun `closing a picker without a choice changes nothing`() = runTest {
        val viewModel = viewModel()
        viewModel.onChangeTimeRequested()
        viewModel.onDateChosen(utcMidnight("2026-03-01"))

        viewModel.onDialogDismissed()

        assertNull(viewModel.uiState.value.dialog)
        assertEquals(OPENED_AT, viewModel.uiState.value.writtenAtEpochMillis)
    }

    @Test
    fun `after midnight the line says Yesterday`() = runTest {
        val viewModel = viewModel()

        // 19:00 UTC is half past midnight in India.
        clock.now = Instant.parse("2026-03-03T19:00:00Z")
        viewModel.onResumed()

        assertEquals(DayLabel.Yesterday, viewModel.uiState.value.writtenDay)
        assertEquals(OPENED_AT, viewModel.uiState.value.writtenAtEpochMillis)
    }

    // Close and the discard prompt

    @Test
    fun `Close without text closes at once`() = runTest {
        val viewModel = viewModel()

        viewModel.onCloseRequested()

        assertNull(viewModel.uiState.value.dialog)
        assertTrue(viewModel.uiState.value.closed)

        viewModel.onClosedHandled()
        assertFalse(viewModel.uiState.value.closed)
    }

    @Test
    fun `Close with text asks first, and Keep writing changes nothing`() = runTest {
        val viewModel = viewModel()
        viewModel.text.setTextAndPlaceCursorAtEnd("Half a thought")

        viewModel.onCloseRequested()

        assertEquals(WriteDialog.Discard, viewModel.uiState.value.dialog)
        assertFalse(viewModel.uiState.value.closed)

        viewModel.onDialogDismissed()

        assertNull(viewModel.uiState.value.dialog)
        assertFalse(viewModel.uiState.value.closed)
        assertEquals("Half a thought", viewModel.text.text.toString())
    }

    @Test
    fun `Discard removes the draft and closes, and nothing brings the draft back`() = runTest {
        val viewModel = viewModel()
        viewModel.text.setTextAndPlaceCursorAtEnd("Half a thought")
        viewModel.onScreenLeft()
        assertEquals(EntryDraft(text = "Half a thought"), repository.draft)
        viewModel.onCloseRequested()

        viewModel.discard()

        assertNull(repository.draft)
        assertNull(viewModel.uiState.value.dialog)
        assertTrue(viewModel.uiState.value.closed)
        assertTrue(repository.entries.value.isEmpty())

        // The screen is left right after, and the loop may tick once more.
        viewModel.onScreenLeft()
        passSeconds(10)
        assertNull(repository.draft)
    }

    @Test
    fun `while the draft is still being read Close does nothing`() = runTest {
        repository.draft = EntryDraft(text = "Half a thought")
        val read = CompletableDeferred<Unit>()
        repository.readWaitsFor = read
        val viewModel = viewModel()
        assertTrue(viewModel.uiState.value.isLoading)

        viewModel.onCloseRequested()

        assertFalse(viewModel.uiState.value.closed)
        assertEquals(EntryDraft(text = "Half a thought"), repository.draft)

        read.complete(Unit)
        assertFalse(viewModel.uiState.value.isLoading)
        assertEquals("Half a thought", viewModel.text.text.toString())
    }

    // The draft

    @Test
    fun `what is typed is stored as a draft within a few seconds, and only when it changed`() =
        runTest {
            val viewModel = viewModel()
            viewModel.text.setTextAndPlaceCursorAtEnd("Half a thought")
            assertNull(repository.draft)

            passSeconds(5)

            assertEquals(EntryDraft(text = "Half a thought"), repository.draft)
            assertEquals(1, repository.draftWrites)

            passSeconds(30)
            assertEquals(1, repository.draftWrites)

            viewModel.text.setTextAndPlaceCursorAtEnd("Half a thought, and a bit more")
            passSeconds(5)
            assertEquals(EntryDraft(text = "Half a thought, and a bit more"), repository.draft)
            assertEquals(2, repository.draftWrites)
        }

    @Test
    fun `the draft is stored when the screen is left`() = runTest {
        val viewModel = viewModel()
        viewModel.text.setTextAndPlaceCursorAtEnd("Half a thought")
        viewModel.onMoodChosen(2)
        viewModel.onPrivateChanged(true)

        viewModel.onScreenLeft()

        assertEquals(
            EntryDraft(text = "Half a thought", isPrivate = true, mood = 2),
            repository.draft,
        )
    }

    @Test
    fun `a draft write that began is finished when the screen is gone right after`() = runTest {
        val viewModel = viewModel()
        viewModel.text.setTextAndPlaceCursorAtEnd("Half a thought")
        val stored = CompletableDeferred<Unit>()
        repository.draftWaitsFor = stored

        viewModel.onScreenLeft()
        // What Android does when the screen is closed for good: the ViewModel's work is ended.
        viewModel.viewModelScope.cancel()
        stored.complete(Unit)

        assertEquals(EntryDraft(text = "Half a thought"), repository.draft)
    }

    @Test
    fun `a chosen time is part of the draft`() = runTest {
        val viewModel = viewModel()
        viewModel.text.setTextAndPlaceCursorAtEnd("About yesterday morning")
        viewModel.onChangeTimeRequested()
        viewModel.onDateChosen(utcMidnight("2026-03-02"))
        viewModel.onTimeChosen(hour = 8, minute = 15)

        viewModel.onScreenLeft()

        val chosen = Instant.parse("2026-03-02T02:45:00Z").toEpochMilli()
        assertEquals(
            EntryDraft(text = "About yesterday morning", writtenAtEpochMillis = chosen),
            repository.draft,
        )
    }

    @Test
    fun `the stored draft comes back when the screen is opened again`() = runTest {
        val chosen = Instant.parse("2026-03-02T02:45:00Z").toEpochMilli()
        repository.draft = EntryDraft(
            text = "Half a thought",
            writtenAtEpochMillis = chosen,
            isPrivate = true,
            mood = 2,
        )

        val viewModel = viewModel()

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertEquals("Half a thought", viewModel.text.text.toString())
        assertEquals(chosen, state.writtenAtEpochMillis)
        assertEquals(DayLabel.Yesterday, state.writtenDay)
        assertTrue(state.isPrivate)
        assertEquals(2, state.mood)
        // Reading it back is no reason to write it again.
        passSeconds(10)
        assertEquals(0, repository.draftWrites)
    }

    @Test
    fun `a draft without a chosen time is about the moment the screen is opened again`() =
        runTest {
            repository.draft = EntryDraft(text = "Half a thought")
            // The next morning in India: 4 March, 8:00 am.
            clock.now = Instant.parse("2026-03-04T02:30:00Z")

            val state = viewModel().uiState.value

            assertEquals(clock.now.toEpochMilli(), state.writtenAtEpochMillis)
            assertEquals(DayLabel.Today, state.writtenDay)
        }

    @Test
    fun `taking everything away again removes the draft`() = runTest {
        val viewModel = viewModel()
        viewModel.text.setTextAndPlaceCursorAtEnd("Half a thought")
        viewModel.onScreenLeft()
        assertEquals(EntryDraft(text = "Half a thought"), repository.draft)

        viewModel.text.setTextAndPlaceCursorAtEnd("")
        viewModel.onScreenLeft()

        assertNull(repository.draft)
    }

    @Test
    fun `after Save nothing writes a draft again`() = runTest {
        val viewModel = viewModel()
        viewModel.text.setTextAndPlaceCursorAtEnd("A walk by the lake")
        viewModel.onScreenLeft()
        val writesBeforeSave = repository.draftWrites

        viewModel.save()
        viewModel.onScreenLeft()
        passSeconds(10)

        assertNull(repository.draft)
        assertEquals(writesBeforeSave, repository.draftWrites)
    }

    @Test
    fun `a draft that cannot be read opens an empty screen`() = runTest {
        repository.storageFails = true

        val viewModel = viewModel()

        assertFalse(viewModel.uiState.value.isLoading)
        assertEquals("", viewModel.text.text.toString())
    }

    // Saved state

    @Test
    fun `an open dialog comes back from the saved state`() = runTest {
        val savedState = SavedStateHandle()
        val first = viewModel(savedState)
        first.text.setTextAndPlaceCursorAtEnd("Half a thought")
        first.onScreenLeft()
        first.onCloseRequested()

        // What Android does after it ended the app in the background: a new ViewModel, the
        // same saved state, and the draft from the database.
        val restored = viewModel(savedState)

        assertEquals(WriteDialog.Discard, restored.uiState.value.dialog)
        assertEquals("Half a thought", restored.text.text.toString())
    }

    /**
     * A ViewModel whose coroutines end with the test. In the app Android ends them when the
     * screen is gone for good. Here nobody would, and runTest waits at its end until no work
     * is left: with the save loop still running that never comes.
     */
    private fun TestScope.viewModel(
        savedState: SavedStateHandle = SavedStateHandle(),
    ): WriteViewModel {
        val viewModel = WriteViewModel(repository, clock, savedState)
        // runTest ends its background scope right after the test's last line.
        backgroundScope.coroutineContext.job.invokeOnCompletion {
            viewModel.viewModelScope.cancel()
        }
        return viewModel
    }

    private fun TestScope.passSeconds(seconds: Long) {
        advanceTimeBy(seconds * 1_000)
        runCurrent()
    }

    private fun utcMidnight(day: String): Long =
        LocalDate.parse(day).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    private companion object {
        /** 9:40 pm on 3 March 2026 in India. */
        const val OPENED = "2026-03-03T16:10:00Z"
        val OPENED_AT = Instant.parse(OPENED).toEpochMilli()
    }
}
