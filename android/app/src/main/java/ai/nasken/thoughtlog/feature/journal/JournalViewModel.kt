package ai.nasken.thoughtlog.feature.journal

import ai.nasken.thoughtlog.data.model.DataResult
import ai.nasken.thoughtlog.data.repository.EntryRepository
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

/** Everything the Journal home needs to draw itself. */
data class JournalUiState(
    /** The entries under their days, newest day first. */
    val days: List<JournalDay> = emptyList(),
    /**
     * True until the database gave its first answer. The entries come from the database since
     * task D2, and it answers a moment after the screen is drawn.
     */
    val isLoading: Boolean = false,
    /** True when the phone could not read the entries: whether there are any is not known. */
    val isUnreadable: Boolean = false,
    /** True while the entry chooser is open. */
    val chooserOpen: Boolean = false,
    /**
     * What the snackbar says, or null. A one-off event kept as state (README, "UI state and
     * one-off events"): the screen shows it and calls [JournalViewModel.onMessageShown].
     */
    val message: JournalMessage? = null,
) {
    /**
     * The empty-journal sentence waits for the database: without that it would show for a
     * moment at every start, also when the journal has entries. A journal that cannot be read
     * is not called empty either.
     */
    val showsEmptyState: Boolean
        get() = !isLoading && !isUnreadable && days.isEmpty()
}

/** What the Journal's snackbar can say. The words live in strings.xml. */
enum class JournalMessage { Saved, }

/** MVVM + StateFlow (task doc A2). The UI only reads [uiState] and calls the on* functions. */
@HiltViewModel
class JournalViewModel @Inject constructor(
    repository: EntryRepository,
    private val clock: Clock,
    private val savedState: SavedStateHandle,
) : ViewModel() {
    private val phoneDay = MutableStateFlow(readPhoneDay())
    private val message = MutableStateFlow<JournalMessage?>(null)

    val uiState: StateFlow<JournalUiState> =
        combine(
            repository.observeEntries(),
            phoneDay,
            // Saved, so an open chooser comes back after Android ended the app in the background.
            savedState.getStateFlow(KEY_CHOOSER_OPEN, false),
            message,
        ) { entries, day, chooserOpen, currentMessage ->
            JournalUiState(
                days = when (entries) {
                    is DataResult.Success -> journalDays(entries.value, day.zone, day.today)
                    is DataResult.Failure -> emptyList()
                },
                isUnreadable = entries is DataResult.Failure,
                chooserOpen = chooserOpen,
                message = currentMessage,
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = JournalUiState(isLoading = true),
        )

    /**
     * The Route calls this each time the Journal comes to the front. Midnight may have passed,
     * or the phone's time zone may have changed: then "Today" is another day.
     */
    fun onResumed() {
        phoneDay.value = readPhoneDay()
    }

    /** The New entry button. */
    fun onNewEntry() {
        savedState[KEY_CHOOSER_OPEN] = true
    }

    /** The chooser was closed, by a choice or without one. */
    fun onChooserClosed() {
        savedState[KEY_CHOOSER_OPEN] = false
    }

    /** The Write screen saved an entry and came back here. */
    fun onEntrySaved() {
        message.value = JournalMessage.Saved
    }

    /** The screen calls this once the snackbar has shown the message. */
    fun onMessageShown() {
        message.value = null
    }

    private fun readPhoneDay() = PhoneDay(zone = clock.zone, today = LocalDate.now(clock))

    /** The phone's time zone and today's date there. */
    private data class PhoneDay(val zone: ZoneId, val today: LocalDate)

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
        const val KEY_CHOOSER_OPEN = "chooserOpen"
    }
}
