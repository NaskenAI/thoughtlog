package ai.nasken.thoughtlog.feature.onboarding

import ai.nasken.thoughtlog.data.repository.InviteRepository
import ai.nasken.thoughtlog.data.repository.InviteResult
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Everything the Invite code step needs to draw itself. */
data class InviteCodeUiState(
    /** The letters and digits typed so far: upper case, no hyphen, at most 8. */
    val code: String = "",
    /** True when the server said the code is wrong or too old. */
    val isInvalid: Boolean = false,
    /** The therapist's name when the patient is already connected to someone; else null. */
    val alreadyConnectedTo: String? = null,
    /**
     * True when the code connected. A one-off event kept as state (README, "UI state and
     * one-off events"): the Route goes to the next step and calls
     * [InviteCodeViewModel.onConnectedHandled]. Not saved: it lives for one frame.
     */
    val connected: Boolean = false,
) {
    val canContinue: Boolean
        get() = code.length == INVITE_CODE_LENGTH
}

/**
 * Step 3 of onboarding. The state is also written to [savedState], so it comes back after a
 * rotation and after Android ended the app in the background.
 */
@HiltViewModel
class InviteCodeViewModel @Inject constructor(
    private val repository: InviteRepository,
    private val savedState: SavedStateHandle,
) : ViewModel() {
    private val state = MutableStateFlow(
        InviteCodeUiState(
            code = savedState[KEY_CODE] ?: "",
            isInvalid = savedState[KEY_IS_INVALID] ?: false,
            alreadyConnectedTo = savedState[KEY_CONNECTED_TO],
        ),
    )
    val uiState: StateFlow<InviteCodeUiState> = state.asStateFlow()

    /** Takes what was typed or pasted, with or without the hyphen or spaces. */
    fun onCodeChanged(input: String) {
        update { InviteCodeUiState(code = cleanInviteCode(input)) }
    }

    /** Asks whether the code connects. The answer is state: connected, or one of the errors. */
    fun redeem() {
        if (!state.value.canContinue) return
        viewModelScope.launch {
            when (val result = repository.redeem(state.value.code)) {
                InviteResult.Connected -> update { it.copy(connected = true) }

                is InviteResult.AlreadyConnected ->
                    update { it.copy(alreadyConnectedTo = result.therapistName) }

                InviteResult.Invalid -> update { it.copy(isInvalid = true) }
            }
        }
    }

    /** The Route calls this once it went on, so coming Back here does not go on again. */
    fun onConnectedHandled() {
        update { it.copy(connected = false) }
    }

    private fun update(change: (InviteCodeUiState) -> InviteCodeUiState) {
        val new = change(state.value)
        state.value = new
        savedState[KEY_CODE] = new.code
        savedState[KEY_IS_INVALID] = new.isInvalid
        savedState[KEY_CONNECTED_TO] = new.alreadyConnectedTo
    }

    private companion object {
        const val KEY_CODE = "code"
        const val KEY_IS_INVALID = "isInvalid"
        const val KEY_CONNECTED_TO = "alreadyConnectedTo"
    }
}

/** An invite code has 8 letters and digits (design doc section 4). */
const val INVITE_CODE_LENGTH = 8

/** The code is shown in groups of four: XXXX-XXXX. */
private const val GROUP_LENGTH = 4

/**
 * Keeps letters and digits, in upper case, and at most 8 of them. So a pasted "abcd-2026" or
 * "abcd 2026" becomes "ABCD2026".
 */
fun cleanInviteCode(input: String): String =
    input.uppercase().filter { it in 'A'..'Z' || it in '0'..'9' }.take(INVITE_CODE_LENGTH)

/** How the field shows a code: "ABCD2026" as "ABCD-2026". */
fun formatInviteCode(code: String): String =
    if (code.length <= GROUP_LENGTH) {
        code
    } else {
        code.take(GROUP_LENGTH) + "-" + code.drop(GROUP_LENGTH)
    }
