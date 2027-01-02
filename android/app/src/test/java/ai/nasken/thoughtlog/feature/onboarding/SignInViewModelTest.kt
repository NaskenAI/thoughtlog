package ai.nasken.thoughtlog.feature.onboarding

import ai.nasken.thoughtlog.data.repository.FakeSignInRepository
import ai.nasken.thoughtlog.data.repository.SignInRepository
import ai.nasken.thoughtlog.data.repository.isWellFormedEmail
import androidx.lifecycle.SavedStateHandle
import kotlinx.coroutines.CompletableDeferred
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
        viewModel.onCodeChanged("123456")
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

    @Test
    fun `another email address takes the step back to send code at once`() = runTest {
        enterEmailCodeAndAge(code = "000000")
        viewModel.confirmCode()
        assertTrue("the wrong code shows its error", viewModel.uiState.value.codeError)
        passSeconds(5)

        viewModel.onEmailChanged("writer@example.com")

        // Only the new address and the age box are left, also in the saved state.
        val expected = SignInUiState(email = "writer@example.com", isAdult = true)
        assertEquals(expected, viewModel.uiState.value)
        assertEquals(expected, SignInViewModel(repository, savedState).uiState.value)

        // The countdown of the first code does not come back.
        passSeconds(31)
        assertEquals(expected, viewModel.uiState.value)

        // A change that changes nothing keeps the step as it is.
        viewModel.sendCode()
        viewModel.onEmailChanged("writer@example.com")
        assertTrue(viewModel.uiState.value.codeSent)
        assertEquals(30, viewModel.uiState.value.secondsUntilResend)
    }

    @Test
    fun `send code works at once after the email address changed`() = runTest {
        viewModel.onEmailChanged("reader@example.com")
        viewModel.sendCode()
        passSeconds(5)

        viewModel.onEmailChanged("writer@example.com")
        assertFalse(viewModel.uiState.value.codeSent)
        assertTrue(viewModel.uiState.value.canSendCode)
        viewModel.sendCode()

        assertTrue(viewModel.uiState.value.codeSent)
        // One countdown runs, not two: a second one would take two seconds off each second.
        passSeconds(10)
        assertEquals(20, viewModel.uiState.value.secondsUntilResend)
    }

    @Test
    fun `a code sent to the first email address is not accepted for the second`() = runTest {
        enterEmailCodeAndAge(code = "123456")
        viewModel.onEmailChanged("writer@example.com")
        viewModel.onCodeChanged("123456")
        viewModel.confirmCode()

        assertFalse(viewModel.uiState.value.signedIn)
        assertFalse(repository.isSignedIn)

        // The repository checks the address and the code together.
        assertFalse(repository.confirmCode("writer@example.com", "123456"))
        assertTrue(repository.confirmCode("reader@example.com", "123456"))
    }

    @Test
    fun `a late answer to send code for the old email address changes nothing`() = runTest {
        for (answer in listOf(true, false)) {
            val held = HeldSignInRepository()
            val model = SignInViewModel(held, SavedStateHandle())
            model.onEmailChanged("reader@example.com")
            model.sendCode()
            model.onEmailChanged("writer@example.com")

            held.requestAnswer.complete(answer)
            runCurrent()

            assertEquals(SignInUiState(email = "writer@example.com"), model.uiState.value)
        }
    }

    @Test
    fun `a late answer to continue for the old email address changes nothing`() = runTest {
        for (answer in listOf(true, false)) {
            val held = HeldSignInRepository()
            val model = SignInViewModel(held, SavedStateHandle())
            model.onEmailChanged("reader@example.com")
            held.requestAnswer.complete(true)
            model.sendCode()
            model.onCodeChanged("123456")
            model.onAdultChanged(true)
            model.confirmCode()
            model.onEmailChanged("writer@example.com")

            held.confirmAnswer.complete(answer)
            runCurrent()

            val expected = SignInUiState(email = "writer@example.com", isAdult = true)
            assertEquals(expected, model.uiState.value)
        }
    }

    @Test
    fun `resend clears the old code and its error`() = runTest {
        enterEmailCodeAndAge(code = "000000")
        viewModel.confirmCode()
        assertTrue(viewModel.uiState.value.codeError)
        passSeconds(30)

        viewModel.sendCode()

        assertEquals("", viewModel.uiState.value.code)
        assertFalse(viewModel.uiState.value.codeError)
        assertTrue(viewModel.uiState.value.codeSent)
        assertTrue("the age box stays as it is", viewModel.uiState.value.isAdult)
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

    /** Answers only when the test says so, as a slow network would. */
    private class HeldSignInRepository : SignInRepository {
        val requestAnswer = CompletableDeferred<Boolean>()
        val confirmAnswer = CompletableDeferred<Boolean>()

        override val isSignedIn = false

        override suspend fun requestCode(email: String): Boolean = requestAnswer.await()

        override suspend fun confirmCode(email: String, code: String): Boolean =
            confirmAnswer.await()

        override suspend fun signOut() = Unit
    }

    private companion object {
        const val MILLIS_PER_SECOND = 1_000L
    }
}
