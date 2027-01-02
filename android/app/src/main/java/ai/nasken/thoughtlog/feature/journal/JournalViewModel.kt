package ai.nasken.thoughtlog.feature.journal

import ai.nasken.thoughtlog.data.model.DataResult
import ai.nasken.thoughtlog.data.model.JournalEntry
import ai.nasken.thoughtlog.data.repository.EntryRepository
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Everything the journal screen needs to draw itself. */
data class JournalUiState(
    val draft: String = "",
    val entries: List<JournalEntry> = emptyList(),
    /**
     * True until the database gave its first answer. The entries come from the database since
     * task D2, and it answers a moment after the screen is drawn.
     */
    val isLoading: Boolean = false,
    /** True when the phone could not read the entries: whether there are any is not known. */
    val isUnreadable: Boolean = false,
) {
    val remainingChars: Int
        get() = JournalEntry.MAX_TEXT_LENGTH - draft.length

    val canSave: Boolean
        get() = draft.isNotBlank() && remainingChars >= 0

    /**
     * The empty-journal sentence waits for the database: without that it would show for a
     * moment at every start, also when the journal has entries. A journal that cannot be read
     * is not called empty either.
     */
    val showsEmptyState: Boolean
        get() = !isLoading && !isUnreadable && entries.isEmpty()
}

/** MVVM + StateFlow (task doc A2). The UI only reads [uiState] and calls the on* functions. */
@HiltViewModel
class JournalViewModel @Inject constructor(private val repository: EntryRepository) : ViewModel() {
    private val draft = MutableStateFlow("")

    val uiState: StateFlow<JournalUiState> =
        combine(draft, repository.observeEntries()) { currentDraft, entries ->
            when (entries) {
                is DataResult.Success ->
                    JournalUiState(draft = currentDraft, entries = entries.value)

                // No sentence for it yet (docs/questions-android.md, row 31).
                is DataResult.Failure ->
                    JournalUiState(draft = currentDraft, isUnreadable = true)
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = JournalUiState(isLoading = true),
        )

    /** Keeps the draft inside the 10,000 character limit (docs/questions-android.md #2). */
    fun onDraftChanged(text: String) {
        draft.value = text.take(JournalEntry.MAX_TEXT_LENGTH)
    }

    /**
     * True while a save is on its way to the database. Since task D2 that takes a moment, and
     * without this a second tap on Save in that moment would store the entry twice.
     */
    private var isSaving = false

    fun saveDraft() {
        val text = draft.value
        if (text.isBlank() || isSaving) return
        isSaving = true
        viewModelScope.launch {
            // When the phone could not store the entry, the text stays in the field: nothing
            // typed is lost, and Save can be tapped again. A sentence for it comes with the
            // Write screen (docs/questions-android.md, row 31).
            if (repository.addEntry(text) is DataResult.Success) draft.value = ""
            isSaving = false
        }
    }

    fun deleteEntry(id: String) {
        viewModelScope.launch {
            // When the phone could not delete it, the entry stays in the list (row 31).
            repository.deleteEntry(id)
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
