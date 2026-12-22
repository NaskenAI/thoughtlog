package ai.nasken.thoughtlog.feature.onboarding

import ai.nasken.thoughtlog.data.repository.FakeSignInRepository
import ai.nasken.thoughtlog.data.repository.isWellFormedEmail
import androidx.lifecycle.SavedStateHandle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Step 2 of onboarding on the JVM, with the fake of task set 1. The expected values are the
 * rules of the task brief and design doc section 4. The main dispatcher is a test dispatcher,
 * so the 30 seconds of the resend wait pass without waiting.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SignInViewModelTest {
    private lateinit var repository: FakeSignInRepository
    private lateinit var savedState: SavedStateHandle
    private lateinit var viewModel: SignInViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        repository = FakeSignInRepository()
        savedState = SavedStateHandle()
        viewModel = SignInViewModel(repository, savedState)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `only a well-formed email address passes the check`() {
        assertTrue(isWellFormedEmail("reader@example.com"))

        val notWellFormed = listOf(
            "",
            "reader",
            "reader@",
            "@example.com",
            "reader@example",
            "reader@example.",
            "reader@@example.com",
            "reader one@example.com",
        )
        for (email in notWellFormed) {
            assertFalse("\"$email\" must not pass", isWellFormedEmail(email))
        }
    }

    @Test
    fun `an email address that is not well formed shows the error and gets no code`() = runTest {
        viewModel.onEmailChanged("reader@example")
        viewModel.sendCode()

        assertTrue(viewModel.uiState.value.emailError)
        assertFalse(viewModel.uiState.value.codeSent)

        viewModel.onEmailChanged("reader@example.com")
        assertFalse(viewModel.uiState.value.emailError)
    }

    @Test
    fun `a well-formed email address gets a code and the resend wait starts`() = runTest {
        viewModel.onEmailChanged("reader@example.com")
        viewModel.sendCode()

        val state = viewModel.uiState.value
        assertFalse(state.emailError)
        assertTrue(state.codeSent)
        assertEquals(30, state.secondsUntilResend)
        assertFalse(state.canResend)
    }

    @Test
    fun `resend is possible after 30 seconds and not before`() = runTest {
        viewModel.onEmailChanged("reader@example.com")
        viewModel.sendCode()

        passSeconds(29)
        assertEquals(1, viewModel.uiState.value.secondsUntilResend)
        assertFalse(viewModel.uiState.value.canResend)

        passSeconds(1)
        assertEquals(0, viewModel.uiState.value.secondsUntilResend)
        assertTrue(viewModel.uiState.value.canResend)

        // A resend starts the wait again.
        viewModel.sendCode()
        assertEquals(30, viewModel.uiState.value.secondsUntilResend)
        assertFalse(viewModel.uiState.value.canResend)
    }

    @Test
    fun `the code keeps digits only and at most six of them`() = runTest {
        viewModel.onCodeChanged("12a3 4567")

        assertEquals("123456", viewModel.uiState.value.code)
    }

    @Test
    fun `continue needs a sent code with six digits and the age box`() = runTest {
        viewModel.onEmailChanged("reader@example.com")
        viewModel.onCodeChanged("123456")
        viewModel.onAdultChanged(true)
        assertFalse("no code was asked for yet", viewModel.uiState.value.canContinue)

        viewModel.sendCode()
        assertTrue(viewModel.uiState.value.canContinue)

        viewModel.onCodeChanged("12345")
        assertFalse("five digits", viewModel.uiState.value.canContinue)

        viewModel.onCodeChanged("123456")
        viewModel.onAdultChanged(false)
        assertFalse("age box not ticked", viewModel.uiState.value.canContinue)
    }

    @Test
    fun `six digits are accepted and sign the patient in`() = runTest {
        enterEmailCodeAndAge(code = "123456")

        viewModel.confirmCode()

        assertTrue(viewModel.uiState.value.signedIn)
        assertTrue(repository.isSignedIn)
        assertFalse(viewModel.uiState.value.codeError)

        // The Route went to the next step and says so: the one-off event is over.
        viewModel.onSignedInHandled()
        assertFalse(viewModel.uiState.value.signedIn)
    }

    @Test
    fun `the code 000000 is not accepted and shows the error`() = runTest {
        enterEmailCodeAndAge(code = "000000")

        viewModel.confirmCode()

        assertFalse(viewModel.uiState.value.signedIn)
        assertFalse(repository.isSignedIn)
        assertTrue(viewModel.uiState.value.codeError)

        // Typing again takes the error away.
        viewModel.onCodeChanged("00000")
        assertFalse(viewModel.uiState.value.codeError)
    }

    @Test
    fun `a new ViewModel with the same saved state gets the state back`() = runTest {
        viewModel.onEmailChanged("reader@example.com")
        viewModel.sendCode()
        viewModel.onCodeChanged("12")
        viewModel.onAdultChanged(true)
        passSeconds(5)

        // What Android does after it ended the app in the background: a new ViewModel, the
        // same saved state.
        val restored = SignInViewModel(repository, savedState)

        val expected = SignInUiState(
            email = "reader@example.com",
            codeSent = true,
            code = "12",
            secondsUntilResend = 25,
            isAdult = true,
        )
        assertEquals(expected, restored.uiState.value)

        // The wait goes on in the new ViewModel.
        passSeconds(25)
        assertTrue(restored.uiState.value.canResend)
    }

    private fun enterEmailCodeAndAge(code: String) {
        viewModel.onEmailChanged("reader@example.com")
        viewModel.sendCode()
        viewModel.onCodeChanged(code)
        viewModel.onAdultChanged(true)
    }

    /** Moves the test clock on, and runs what is due at the new time. */
    private fun TestScope.passSeconds(seconds: Int) {
        advanceTimeBy(seconds * MILLIS_PER_SECOND)
        runCurrent()
    }

    private companion object {
        const val MILLIS_PER_SECOND = 1_000L
    }
}
