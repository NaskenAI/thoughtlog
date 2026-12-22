package ai.nasken.thoughtlog.feature.onboarding

import ai.nasken.thoughtlog.data.repository.FakeInviteRepository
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Step 3 of onboarding on the JVM, with the fake of task set 1. The expected values are the
 * rules of the task brief and design doc section 4.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class InviteCodeViewModelTest {
    private lateinit var savedState: SavedStateHandle
    private lateinit var viewModel: InviteCodeViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        savedState = SavedStateHandle()
        viewModel = InviteCodeViewModel(FakeInviteRepository(), savedState)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `a typed or pasted code becomes eight upper case characters`() {
        for (input in listOf("abcd 2026", "ABCD-2026", "abcd-2026")) {
            viewModel.onCodeChanged(input)

            assertEquals("input \"$input\"", "ABCD2026", viewModel.uiState.value.code)
            assertEquals("ABCD-2026", formatInviteCode(viewModel.uiState.value.code))
        }
    }

    @Test
    fun `a code is cut at eight characters and other signs are dropped`() {
        viewModel.onCodeChanged("ab!cd_2026xyz")

        assertEquals("ABCD2026", viewModel.uiState.value.code)
    }

    @Test
    fun `the hyphen shows after the first four characters`() {
        assertEquals("", formatInviteCode(""))
        assertEquals("ABC", formatInviteCode("ABC"))
        assertEquals("ABCD", formatInviteCode("ABCD"))
        assertEquals("ABCD-2", formatInviteCode("ABCD2"))
        assertEquals("ABCD-2026", formatInviteCode("ABCD2026"))
    }

    @Test
    fun `continue needs all eight characters`() {
        viewModel.onCodeChanged("TEST202")
        assertFalse(viewModel.uiState.value.canContinue)

        viewModel.onCodeChanged("TEST2026")
        assertTrue(viewModel.uiState.value.canContinue)
    }

    @Test
    fun `TEST2026 connects`() = runTest {
        viewModel.onCodeChanged("test-2026")

        viewModel.redeem()

        assertTrue(viewModel.uiState.value.connected)
        assertFalse(viewModel.uiState.value.isInvalid)
        assertNull(viewModel.uiState.value.alreadyConnectedTo)

        // The Route went to the next step and says so: the one-off event is over.
        viewModel.onConnectedHandled()
        assertFalse(viewModel.uiState.value.connected)
    }

    @Test
    fun `LINK2026 says the patient is already connected to the therapist`() = runTest {
        viewModel.onCodeChanged("LINK2026")

        viewModel.redeem()

        assertFalse(viewModel.uiState.value.connected)
        assertEquals("Dr. Rao", viewModel.uiState.value.alreadyConnectedTo)
        assertFalse(viewModel.uiState.value.isInvalid)
    }

    @Test
    fun `every other code is invalid and typing again clears the error`() = runTest {
        viewModel.onCodeChanged("ABCD2026")

        viewModel.redeem()

        assertFalse(viewModel.uiState.value.connected)
        assertTrue(viewModel.uiState.value.isInvalid)
        assertNull(viewModel.uiState.value.alreadyConnectedTo)

        viewModel.onCodeChanged("ABCD202")
        assertFalse(viewModel.uiState.value.isInvalid)
    }

    @Test
    fun `a new ViewModel with the same saved state gets the state back`() = runTest {
        viewModel.onCodeChanged("LINK2026")
        viewModel.redeem()

        // What Android does after it ended the app in the background: a new ViewModel, the
        // same saved state.
        val restored = InviteCodeViewModel(FakeInviteRepository(), savedState)

        val expected = InviteCodeUiState(code = "LINK2026", alreadyConnectedTo = "Dr. Rao")
        assertEquals(expected, restored.uiState.value)
    }
}
