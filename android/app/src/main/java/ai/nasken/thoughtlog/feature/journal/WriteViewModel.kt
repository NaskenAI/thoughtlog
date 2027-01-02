package ai.nasken.thoughtlog.feature.journal

import ai.nasken.thoughtlog.data.model.DataResult
import ai.nasken.thoughtlog.data.model.EntryDraft
import ai.nasken.thoughtlog.data.model.EntryText
import ai.nasken.thoughtlog.data.model.JournalEntry
import ai.nasken.thoughtlog.data.repository.EntryRepository
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import javax.inject.Inject

/** The dialogs of the Write screen. At most one is open. */
enum class WriteDialog { Discard, Mood, Date, Time }

/**
 * Where the typed text stands against the limit of 10,000 characters
 * (docs/questions-android.md, row 2).
 */
data class TextStatus(
    /** The length as [EntryText.length] counts it. */
    val length: Int,
    val isBlank: Boolean,
) {
    /** Negative when the text is over the limit. */
    val charsLeft: Int
        get() = JournalEntry.MAX_TEXT_LENGTH - length

    val isOverLimit: Boolean
        get() = charsLeft < 0

    /** The counter appears near the limit (design doc section 6.1): for the last 500. */
    val showsCounter: Boolean
        get() = charsLeft in 0..COUNTER_SHOWS_FROM

    /** Save is on once there is text, and off again when the text is over the limit. */
    val canBeSaved: Boolean
        get() = !isBlank && !isOverLimit

    companion object {
        /** Proposed (docs/questions-android.md, row 35). */
        const val COUNTER_SHOWS_FROM = 500

        fun of(text: CharSequence): TextStatus =
            TextStatus(length = EntryText.length(text), isBlank = text.isBlank())
    }
}

/**
 * What the date picker and the time picker start from. Material's date picker names a day by
 * its midnight in UTC, whatever the phone's time zone is.
 */
data class PickerStart(
    val dateUtcMillis: Long = 0L,
    val hour: Int = 0,
    val minute: Int = 0,
    /** Today: no later day can be chosen. */
    val todayUtcMillis: Long = 0L,
)

/** Everything the Write screen needs to draw itself, but the text: see [WriteViewModel.text]. */
data class WriteUiState(
    /** True until the unsaved draft was read from the database. The field waits for it. */
    val isLoading: Boolean = true,
    /**
     * The moment the entry is about: the one the patient chose with "Change", else the moment
     * the screen was opened. UTC epoch milliseconds.
     */
    val writtenAtEpochMillis: Long = 0L,
    /** The word for that day in the line under the bar. */
    val writtenDay: DayLabel = DayLabel.Today,
    val pickers: PickerStart = PickerStart(),
    val isPrivate: Boolean = false,
    /** 1 to 5, or null when no mood is chosen. */
    val mood: Int? = null,
    val dialog: WriteDialog? = null,
    /** True when the time picker was confirmed with a moment that has not come yet. */
    val timeInFuture: Boolean = false,
    /**
     * True when the entry was saved. A one-off event kept as state (README, "UI state and
     * one-off events"): the Route goes back to the Journal and calls
     * [WriteViewModel.onSavedHandled].
     */
    val saved: Boolean = false,
    /** True when the screen closes without an entry. A one-off event like [saved]. */
    val closed: Boolean = false,
)

/**
 * The Write screen (design doc section 6.1). What is typed is kept as a draft in the database:
 * every few seconds, and when the screen is left (spec FR-P-12). So it comes back after a
 * rotation, after Android ended the app in the background and after the app was closed. Only
 * which dialog is open, and the day chosen in the date picker, go to [savedState].
 */
@HiltViewModel
class WriteViewModel @Inject constructor(
    private val repository: EntryRepository,
    private val clock: Clock,
    private val savedState: SavedStateHandle,
) : ViewModel() {
    /**
     * The text being typed. It lives here, next to the UI state, so the field shows every key
     * at once (README, "UI state and one-off events").
     */
    val text = TextFieldState()

    /** Read it in a composable: it then follows the typing. */
    val textStatus: TextStatus
        get() = TextStatus.of(text.text)

    /** The entry is about this moment until the patient chooses another one. */
    private val openedAt = clock.millis()

    /** The moment the patient chose with "Change", or null. */
    private var chosenAt: Long? = null

    /** The draft as the database has it now; null when it has none. */
    private var storedDraft: EntryDraft? = null

    /** True while a save is on its way to the database: a second tap must not save twice. */
    private var isSaving = false

    /** True once the entry was saved or discarded. After that nothing writes a draft again. */
    private var isFinished = false

    private val state = MutableStateFlow(
        WriteUiState(
            dialog = savedState.get<String>(KEY_DIALOG)?.let { WriteDialog.valueOf(it) },
        ).withTime(),
    )
    val uiState: StateFlow<WriteUiState> = state.asStateFlow()

    init {
        viewModelScope.launch {
            // A read that fails is treated as "no draft": the screen opens empty (row 31).
            val draft = (repository.getDraft() as? DataResult.Success)?.value
            if (draft != null) {
                text.setTextAndPlaceCursorAtEnd(draft.text)
                chosenAt = draft.writtenAtEpochMillis
                storedDraft = draft
            }
            state.update {
                it.copy(
                    isLoading = false,
                    isPrivate = draft?.isPrivate ?: false,
                    mood = draft?.mood,
                ).withTime()
            }
            while (!isFinished) {
                delay(AUTOSAVE_MILLIS)
                storeDraft()
            }
        }
    }

    /** The Route calls this when the screen is left: for Help, for another app, for the lock. */
    fun onScreenLeft() {
        viewModelScope.launch { storeDraft() }
    }

    /**
     * The Route calls this each time the screen comes to the front. Midnight may have passed
     * meanwhile: then the line says "Yesterday".
     */
    fun onResumed() {
        state.update { it.withTime() }
    }

    fun save() {
        if (!textStatus.canBeSaved || state.value.isLoading || isSaving || isFinished) return
        isSaving = true
        val typed = text.text.toString()
        val current = state.value
        viewModelScope.launch {
            val result = repository.addEntry(
                text = typed,
                writtenAtEpochMillis = current.writtenAtEpochMillis,
                isPrivate = current.isPrivate,
                mood = current.mood,
            )
            isSaving = false
            // When the phone could not store the entry, the screen stays as it is: nothing
            // typed is lost, and Save can be tapped again. There is no sentence for it yet
            // (docs/questions-android.md, row 31).
            if (result is DataResult.Success) {
                isFinished = true
                state.update { it.copy(saved = true) }
            }
        }
    }

    /** The Route calls this once it went back to the Journal. */
    fun onSavedHandled() {
        state.update { it.copy(saved = false) }
    }

    /** Close in the bar, and the phone's Back. With text it asks first (design doc 6.1). */
    fun onCloseRequested() {
        if (state.value.isLoading || isSaving || isFinished) return
        if (text.text.isBlank()) discard() else setDialog(WriteDialog.Discard)
    }

    /** "Discard" in the dialog, and Close without text: the draft goes, the screen closes. */
    fun discard() {
        if (state.value.isLoading || isSaving || isFinished) return
        isFinished = true
        viewModelScope.launch {
            repository.clearDraft()
            setDialog(null)
            state.update { it.copy(closed = true) }
        }
    }

    /** The Route calls this once it left the screen. */
    fun onClosedHandled() {
        state.update { it.copy(closed = false) }
    }

    fun onMoodRequested() {
        setDialog(WriteDialog.Mood)
    }

    /** [mood]: 1 to 5, or null to take the mood off again. */
    fun onMoodChosen(mood: Int?) {
        state.update { it.copy(mood = mood) }
        setDialog(null)
    }

    fun onPrivateChanged(isPrivate: Boolean) {
        state.update { it.copy(isPrivate = isPrivate) }
    }

    /** "Change" in the line under the bar: first the day, then the time. */
    fun onChangeTimeRequested() {
        state.update { it.withTime() }
        setDialog(WriteDialog.Date)
    }

    /** OK in the date picker. [dateUtcMillis] is the chosen day as the picker gives it. */
    fun onDateChosen(dateUtcMillis: Long) {
        savedState[KEY_PICKED_DATE] = dateUtcMillis
        setDialog(WriteDialog.Time)
    }

    /**
     * OK in the time picker. The chosen day and time are read as a clock in the phone's time
     * zone shows them. A moment that has not come yet is not taken: the picker stays open and
     * says why (proposed, docs/questions-android.md, row 34).
     */
    fun onTimeChosen(
        hour: Int,
        minute: Int,
    ) {
        val dateUtcMillis = savedState.get<Long>(KEY_PICKED_DATE) ?: return
        val day = Instant.ofEpochMilli(dateUtcMillis).atZone(ZoneOffset.UTC).toLocalDate()
        val chosen = day.atTime(hour, minute).atZone(clock.zone).toInstant().toEpochMilli()
        if (chosen > clock.millis()) {
            state.update { it.copy(timeInFuture = true) }
            return
        }
        chosenAt = chosen
        state.update { it.withTime() }
        setDialog(null)
    }

    /** A dialog was closed without a choice. */
    fun onDialogDismissed() {
        setDialog(null)
    }

    private fun setDialog(dialog: WriteDialog?) {
        state.update { it.copy(dialog = dialog, timeInFuture = false) }
        savedState[KEY_DIALOG] = dialog?.name
    }

    /** Writes the draft to the database when it differs from what the database has. */
    private suspend fun storeDraft() {
        if (state.value.isLoading || isSaving || isFinished) return
        val draft = currentDraft()
        if (draft == storedDraft) return
        // A write that began is finished, also when Android ends this ViewModel right after
        // the screen was left. Without that the last words could be lost.
        val result = withContext(NonCancellable) {
            if (draft == null) repository.clearDraft() else repository.saveDraft(draft)
        }
        if (result is DataResult.Success) storedDraft = draft
    }

    /** What is on the screen, or null when nothing was typed and nothing was chosen. */
    private fun currentDraft(): EntryDraft? {
        val current = state.value
        val draft = EntryDraft(
            text = text.text.toString(),
            writtenAtEpochMillis = chosenAt,
            isPrivate = current.isPrivate,
            mood = current.mood,
        )
        return draft.takeUnless { it == EntryDraft() }
    }

    /** Fills in what follows from the entry's moment, the phone's time zone and today's date. */
    private fun WriteUiState.withTime(): WriteUiState {
        val today = LocalDate.now(clock)
        val writtenAt = Instant.ofEpochMilli(chosenAt ?: openedAt).atZone(clock.zone)
        return copy(
            writtenAtEpochMillis = writtenAt.toInstant().toEpochMilli(),
            writtenDay = dayLabel(writtenAt.toLocalDate(), today),
            pickers = PickerStart(
                dateUtcMillis = writtenAt.toLocalDate().utcMidnightMillis(),
                hour = writtenAt.hour,
                minute = writtenAt.minute,
                todayUtcMillis = today.utcMidnightMillis(),
            ),
        )
    }

    private fun LocalDate.utcMidnightMillis(): Long =
        atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    private companion object {
        /** "Every few seconds" (spec FR-P-12). */
        const val AUTOSAVE_MILLIS = 3_000L
        const val KEY_DIALOG = "dialog"
        const val KEY_PICKED_DATE = "pickedDate"
    }
}
