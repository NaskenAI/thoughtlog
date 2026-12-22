package ai.nasken.thoughtlog.feature.onboarding

import ai.nasken.thoughtlog.data.repository.SignInRepository
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Everything the Sign in step needs to draw itself. */
data class SignInUiState(
    val email: String = "",
    val emailError: Boolean = false,
    /** True once a code was asked for: the screen then shows the code field. */
    val codeSent: Boolean = false,
    val code: String = "",
    val codeError: Boolean = false,
    /** Seconds until "Resend code" may be used; 0 when it may. */
    val secondsUntilResend: Int = 0,
    val isAdult: Boolean = false,
    /**
     * True when the code was accepted. A one-off event kept as state (README, "UI state and
     * one-off events"): the Route goes to the next step and calls
     * [SignInViewModel.onSignedInHandled]. Not saved: it lives for one frame.
     */
    val signedIn: Boolean = false,
) {
    val canSendCode: Boolean
        get() = email.isNotBlank()

    val canResend: Boolean
        get() = codeSent && secondsUntilResend == 0

    /** Design doc section 4: on only with all 6 digits and the age box ticked. */
    val canContinue: Boolean
        get() = codeSent && code.length == SignInViewModel.CODE_LENGTH && isAdult
}

/**
 * Step 2 of onboarding. The state is also written to [savedState], so it comes back after a
 * rotation and after Android ended the app in the background.
 */
@HiltViewModel
class SignInViewModel @Inject constructor(
    private val repository: SignInRepository,
    private val savedState: SavedStateHandle,
) : ViewModel() {
    private val state = MutableStateFlow(
        SignInUiState(
            email = savedState[KEY_EMAIL] ?: "",
            emailError = savedState[KEY_EMAIL_ERROR] ?: false,
            codeSent = savedState[KEY_CODE_SENT] ?: false,
            code = savedState[KEY_CODE] ?: "",
            codeError = savedState[KEY_CODE_ERROR] ?: false,
            secondsUntilResend = savedState[KEY_SECONDS] ?: 0,
            isAdult = savedState[KEY_IS_ADULT] ?: false,
        ),
    )
    val uiState: StateFlow<SignInUiState> = state.asStateFlow()

    private var countdown: Job? = null

    init {
        // After the app was ended in the background, the wait goes on where it stopped.
        if (state.value.secondsUntilResend > 0) startCountdown()
    }

    fun onEmailChanged(email: String) {
        update { it.copy(email = email, emailError = false) }
    }

    /** "Send code" and "Resend code". The wait before the next resend starts again. */
    fun sendCode() {
        viewModelScope.launch {
            if (repository.requestCode(state.value.email.trim())) {
                update {
                    it.copy(
                        emailError = false,
                        codeSent = true,
                        secondsUntilResend = RESEND_WAIT_SECONDS,
                    )
                }
                startCountdown()
            } else {
                update { it.copy(emailError = true) }
            }
        }
    }

    /** Keeps digits only, and at most six of them. */
    fun onCodeChanged(code: String) {
        val digits = code.filter { it in '0'..'9' }.take(CODE_LENGTH)
        update { it.copy(code = digits, codeError = false) }
    }

    fun onAdultChanged(isAdult: Boolean) {
        update { it.copy(isAdult = isAdult) }
    }

    /** Asks whether the code is right. The answer is state: signedIn, or the code error. */
    fun confirmCode() {
        if (!state.value.canContinue) return
        viewModelScope.launch {
            if (repository.confirmCode(state.value.code)) {
                update { it.copy(signedIn = true) }
            } else {
                update { it.copy(codeError = true) }
            }
        }
    }

    /** The Route calls this once it went on, so coming Back here does not go on again. */
    fun onSignedInHandled() {
        update { it.copy(signedIn = false) }
    }

    // delay() follows the dispatcher of viewModelScope, so a test with a test dispatcher moves
    // the 30 seconds forward without waiting.
    private fun startCountdown() {
        countdown?.cancel()
        countdown = viewModelScope.launch {
            while (state.value.secondsUntilResend > 0) {
                delay(ONE_SECOND_MILLIS)
                update { it.copy(secondsUntilResend = it.secondsUntilResend - 1) }
            }
        }
    }

    private fun update(change: (SignInUiState) -> SignInUiState) {
        val new = change(state.value)
        state.value = new
        savedState[KEY_EMAIL] = new.email
        savedState[KEY_EMAIL_ERROR] = new.emailError
        savedState[KEY_CODE_SENT] = new.codeSent
        savedState[KEY_CODE] = new.code
        savedState[KEY_CODE_ERROR] = new.codeError
        savedState[KEY_SECONDS] = new.secondsUntilResend
        savedState[KEY_IS_ADULT] = new.isAdult
    }

    companion object {
        const val CODE_LENGTH = 6

        /** Design doc section 4: resend after 30 seconds. */
        const val RESEND_WAIT_SECONDS = 30

        private const val ONE_SECOND_MILLIS = 1_000L
        private const val KEY_EMAIL = "email"
        private const val KEY_EMAIL_ERROR = "emailError"
        private const val KEY_CODE_SENT = "codeSent"
        private const val KEY_CODE = "code"
        private const val KEY_CODE_ERROR = "codeError"
        private const val KEY_SECONDS = "secondsUntilResend"
        private const val KEY_IS_ADULT = "isAdult"
    }
}
