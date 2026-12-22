package ai.nasken.thoughtlog.feature.onboarding

import ai.nasken.thoughtlog.security.DeviceLock
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject

/** Design doc section 4: a PIN has 4 to 6 digits. */
const val MIN_PIN_LENGTH = 4
const val MAX_PIN_LENGTH = 6

/** Everything the Set app lock step needs to draw itself. */
data class SetAppLockUiState(
    val pin: String = "",
    val confirmPin: String = "",
    val useBiometrics: Boolean = false,
    /**
     * True while the phone itself has no screen lock: the step then suggests setting one,
     * because Android protects what the app stores with that lock (task D2).
     */
    val showScreenLockNotice: Boolean = false,
    /**
     * True when the step is finished. A one-off event kept as state (README, "UI state and
     * one-off events"): the Route goes to the Journal and calls
     * [SetAppLockViewModel.onDoneHandled]. Not saved: it lives for one frame.
     */
    val done: Boolean = false,
) {
    /** True as soon as the second field cannot become the first one any more. */
    val pinsDiffer: Boolean
        get() = confirmPin.isNotEmpty() && !pin.startsWith(confirmPin)

    /** On only when the PIN has 4 to 6 digits and both fields hold the same digits. */
    val canContinue: Boolean
        get() = pin.length in MIN_PIN_LENGTH..MAX_PIN_LENGTH && pin == confirmPin
}

/**
 * Step 6 of onboarding. The PIN lives only in this ViewModel's memory: it is never written to
 * [savedState], a file, preferences or a log. So after Android ended the app in the background
 * the two PIN fields come back empty, on purpose. Only the fingerprint switch is saved. The
 * real lock comes with task D1.
 */
@HiltViewModel
class SetAppLockViewModel @Inject constructor(
    private val savedState: SavedStateHandle,
    private val deviceLock: DeviceLock,
) : ViewModel() {
    private val state = MutableStateFlow(
        SetAppLockUiState(
            useBiometrics = savedState[KEY_USE_BIOMETRICS] ?: false,
            showScreenLockNotice = !deviceLock.isSecure(),
        ),
    )
    val uiState: StateFlow<SetAppLockUiState> = state.asStateFlow()

    fun onPinChanged(pin: String) {
        state.value = state.value.copy(pin = digitsOf(pin))
    }

    fun onConfirmPinChanged(pin: String) {
        state.value = state.value.copy(confirmPin = digitsOf(pin))
    }

    fun onUseBiometricsChanged(useBiometrics: Boolean) {
        state.value = state.value.copy(useBiometrics = useBiometrics)
        savedState[KEY_USE_BIOMETRICS] = useBiometrics
    }

    /**
     * The Route calls this each time the step comes to the front. The patient may have set a
     * screen lock in the phone's settings meanwhile; then the notice goes away.
     */
    fun onResumed() {
        state.value = state.value.copy(showScreenLockNotice = !deviceLock.isSecure())
    }

    /**
     * Finishes the step when both PINs match. Nothing is stored in task set 1, so the PIN is
     * dropped from memory here.
     */
    fun finish() {
        if (!state.value.canContinue) return
        state.value = state.value.copy(pin = "", confirmPin = "", done = true)
    }

    /** The Route calls this once it went on. */
    fun onDoneHandled() {
        state.value = state.value.copy(done = false)
    }

    private fun digitsOf(input: String): String =
        input.filter { it in '0'..'9' }.take(MAX_PIN_LENGTH)

    private companion object {
        const val KEY_USE_BIOMETRICS = "useBiometrics"
    }
}
