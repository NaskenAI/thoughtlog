package ai.nasken.thoughtlog.feature.onboarding

import ai.nasken.thoughtlog.data.repository.FakeSignInRepository
import androidx.lifecycle.SavedStateHandle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Step 5 of onboarding on the JVM, with the fake of task set 1. The expected values are the
 * rules of the task brief and design doc section 4.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ParticipantNoticeViewModelTest {
    private lateinit var repository: FakeSignInRepository
    private lateinit var savedState: SavedStateHandle
    private lateinit var viewModel: ParticipantNoticeViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        repository = FakeSignInRepository()
        savedState = SavedStateHandle()
        viewModel = ParticipantNoticeViewModel(repository, savedState)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `accept does nothing before the notice was read to the end`() {
        viewModel.accept()

        assertFalse(viewModel.uiState.value.readToEnd)
        assertFalse(viewModel.uiState.value.accepted)
    }

    @Test
    fun `accept works once the notice was read to the end`() {
        viewModel.onReadToEnd()

        viewModel.accept()

        assertTrue(viewModel.uiState.value.readToEnd)
        assertTrue(viewModel.uiState.value.accepted)

        // The Route went to the next step and says so: the one-off event is over.
        viewModel.onAcceptedHandled()
        assertFalse(viewModel.uiState.value.accepted)
    }

    @Test
    fun `not now signs out and then says so`() = runTest {
        repository.requestCode("reader@example.com")
        repository.confirmCode("reader@example.com", "123456")
        assertTrue(repository.isSignedIn)

        viewModel.notNow()

        assertFalse(repository.isSignedIn)
        assertTrue(viewModel.uiState.value.signedOut)

        viewModel.onSignedOutHandled()
        assertFalse(viewModel.uiState.value.signedOut)
    }

    @Test
    fun `the privacy notice opens and closes`() {
        viewModel.onPrivacyNoticeOpened()
        assertTrue(viewModel.uiState.value.privacyNoticeOpen)

        viewModel.onPrivacyNoticeClosed()
        assertFalse(viewModel.uiState.value.privacyNoticeOpen)
    }

    @Test
    fun `a new ViewModel with the same saved state gets the state back`() {
        viewModel.onReadToEnd()
        viewModel.onPrivacyNoticeOpened()

        // What Android does after it ended the app in the background: a new ViewModel, the
        // same saved state.
        val restored = ParticipantNoticeViewModel(repository, savedState)

        val expected = ParticipantNoticeUiState(readToEnd = true, privacyNoticeOpen = true)
        assertEquals(expected, restored.uiState.value)
    }
}
