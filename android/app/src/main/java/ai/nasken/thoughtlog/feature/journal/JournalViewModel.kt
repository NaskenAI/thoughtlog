package ai.nasken.thoughtlog.feature.journal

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
data class JournalUiState(val draft: String = "", val entries: List<JournalEntry> = emptyList()) {
    val remainingChars: Int
        get() = JournalEntry.MAX_TEXT_LENGTH - draft.length

    val canSave: Boolean
        get() = draft.isNotBlank() && remainingChars >= 0
}

/** MVVM + StateFlow (task doc A2). The UI only reads [uiState] and calls the on* functions. */
@HiltViewModel
class JournalViewModel @Inject constructor(private val repository: EntryRepository) : ViewModel() {
    private val draft = MutableStateFlow("")

    val uiState: StateFlow<JournalUiState> =
        combine(draft, repository.observeEntries()) { currentDraft, entries ->
            JournalUiState(draft = currentDraft, entries = entries)
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = JournalUiState(),
        )

    /** Keeps the draft inside the 10,000 character limit (docs/questions-android.md #2). */
    fun onDraftChanged(text: String) {
        draft.value = text.take(JournalEntry.MAX_TEXT_LENGTH)
    }

    fun saveDraft() {
        val text = draft.value
        if (text.isBlank()) return
        viewModelScope.launch {
            repository.addEntry(text)
            draft.value = ""
        }
    }

    fun deleteEntry(id: Long) {
        viewModelScope.launch {
            repository.deleteEntry(id)
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
