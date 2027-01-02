package ai.nasken.thoughtlog.feature.onboarding

import ai.nasken.thoughtlog.data.model.DataResult
import ai.nasken.thoughtlog.data.repository.SignOut
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Everything the Participant notice step needs to draw itself. */
data class ParticipantNoticeUiState(
    /** True once the notice was scrolled to its end. It stays true after that. */
    val readToEnd: Boolean = false,
    val privacyNoticeOpen: Boolean = false,
    /**
     * True when the notice was accepted. A one-off event kept as state (README, "UI state and
     * one-off events"): the Route goes to the next step and calls
     * [ParticipantNoticeViewModel.onAcceptedHandled]. Not saved: it lives for one frame.
     */
    val accepted: Boolean = false,
    /** True when "Not now" has signed the patient out. A one-off event like [accepted]. */
    val signedOut: Boolean = false,
)

/**
 * Step 5 of onboarding. Accepting is a fake in task set 1: nothing is sent or stored. The state
 * is also written to [savedState], so it comes back after a rotation and after Android ended
 * the app in the background.
 */
@HiltViewModel
class ParticipantNoticeViewModel @Inject constructor(
    private val signOut: SignOut,
    private val savedState: SavedStateHandle,
) : ViewModel() {
    private val state = MutableStateFlow(
        ParticipantNoticeUiState(
            readToEnd = savedState[KEY_READ_TO_END] ?: false,
            privacyNoticeOpen = savedState[KEY_PRIVACY_OPEN] ?: false,
        ),
    )
    val uiState: StateFlow<ParticipantNoticeUiState> = state.asStateFlow()

    /** The screen calls this when the end of the notice is on screen. */
    fun onReadToEnd() {
        update { it.copy(readToEnd = true) }
    }

    fun onPrivacyNoticeOpened() {
        update { it.copy(privacyNoticeOpen = true) }
    }

    fun onPrivacyNoticeClosed() {
        update { it.copy(privacyNoticeOpen = false) }
    }

    /** Accepts only when the notice was read to its end. */
    fun accept() {
        if (state.value.readToEnd) update { it.copy(accepted = true) }
    }

    /** The Route calls this once it went on, so coming Back here does not go on again. */
    fun onAcceptedHandled() {
        update { it.copy(accepted = false) }
    }

    /**
     * "Not now": clears the journal and signs the patient out. The Route then goes back to
     * Welcome. When the phone cannot clear the journal, the patient stays signed in and on this
     * step; no message yet (docs/questions-android.md, row 31).
     */
    fun notNow() {
        viewModelScope.launch {
            if (signOut() is DataResult.Success) update { it.copy(signedOut = true) }
        }
    }

    fun onSignedOutHandled() {
        update { it.copy(signedOut = false) }
    }

    private fun update(change: (ParticipantNoticeUiState) -> ParticipantNoticeUiState) {
        val new = change(state.value)
        state.value = new
        savedState[KEY_READ_TO_END] = new.readToEnd
        savedState[KEY_PRIVACY_OPEN] = new.privacyNoticeOpen
    }

    private companion object {
        const val KEY_READ_TO_END = "readToEnd"
        const val KEY_PRIVACY_OPEN = "privacyNoticeOpen"
    }
}
