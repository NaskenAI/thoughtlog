package ai.nasken.thoughtlog.feature.onboarding

import ai.nasken.thoughtlog.security.DeviceLock
import androidx.lifecycle.SavedStateHandle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Step 6 of onboarding on the JVM. The expected values are the rules of the task brief and
 * design doc section 4. The PINs here are test values.
 */
class SetAppLockViewModelTest {
    private lateinit var savedState: SavedStateHandle
    private lateinit var viewModel: SetAppLockViewModel

    @Before
    fun setUp() {
        savedState = SavedStateHandle()
        // A phone with a screen lock. The tests of the notice make their own ViewModel.
        viewModel = SetAppLockViewModel(savedState, FakeDeviceLock(secure = true))
    }

    @Test
    fun `a PIN keeps digits only and at most six of them`() {
        viewModel.onPinChanged("12a3 4567")
        viewModel.onConfirmPinChanged("9x8-7654321")

        assertEquals("123456", viewModel.uiState.value.pin)
        assertEquals("987654", viewModel.uiState.value.confirmPin)
    }

    @Test
    fun `continue needs 4 to 6 digits typed the same twice`() {
        assertFalse("three digits", canContinueWith(pin = "123", confirmPin = "123"))
        assertTrue("four digits", canContinueWith(pin = "1234", confirmPin = "1234"))
        assertTrue("six digits", canContinueWith(pin = "123456", confirmPin = "123456"))
        assertFalse("not the same", canContinueWith(pin = "1234", confirmPin = "1235"))
        assertFalse("second one shorter", canContinueWith(pin = "12345", confirmPin = "1234"))
        assertFalse("second one empty", canContinueWith(pin = "1234", confirmPin = ""))
    }

    @Test
    fun `the mismatch shows as soon as the second PIN cannot match the first`() {
        viewModel.onPinChanged("1234")

        viewModel.onConfirmPinChanged("")
        assertFalse("nothing typed yet", viewModel.uiState.value.pinsDiffer)

        viewModel.onConfirmPinChanged("12")
        assertFalse("still on the way to 1234", viewModel.uiState.value.pinsDiffer)

        viewModel.onConfirmPinChanged("13")
        assertTrue("13 cannot become 1234", viewModel.uiState.value.pinsDiffer)

        viewModel.onConfirmPinChanged("12345")
        assertTrue("one digit too many", viewModel.uiState.value.pinsDiffer)
    }

    @Test
    fun `finish works only when the PINs match`() {
        viewModel.onPinChanged("1234")
        viewModel.onConfirmPinChanged("1235")

        viewModel.finish()
        assertFalse(viewModel.uiState.value.done)

        viewModel.onConfirmPinChanged("1234")
        viewModel.finish()
        assertTrue(viewModel.uiState.value.done)
        // Nothing is stored in task set 1, so the PIN is gone from memory too.
        assertEquals("", viewModel.uiState.value.pin)
        assertEquals("", viewModel.uiState.value.confirmPin)

        // The Route went to the Journal and says so: the one-off event is over.
        viewModel.onDoneHandled()
        assertFalse(viewModel.uiState.value.done)
    }

    @Test
    fun `the PIN is never in the saved state and the switch is`() {
        viewModel.onPinChanged("2580")
        viewModel.onConfirmPinChanged("2580")
        viewModel.onUseBiometricsChanged(true)

        assertEquals(setOf("useBiometrics"), savedState.keys())
        assertEquals(true, savedState.get<Boolean>("useBiometrics"))

        // What Android does after it ended the app in the background: a new ViewModel, the
        // same saved state. The PIN fields are empty on purpose.
        val restored = SetAppLockViewModel(savedState, FakeDeviceLock(secure = true))

        val expected = SetAppLockUiState(pin = "", confirmPin = "", useBiometrics = true)
        assertEquals(expected, restored.uiState.value)
    }

    @Test
    fun `the screen lock notice shows only on a phone without a screen lock`() {
        val withLock = SetAppLockViewModel(SavedStateHandle(), FakeDeviceLock(secure = true))
        val withoutLock = SetAppLockViewModel(SavedStateHandle(), FakeDeviceLock(secure = false))

        assertFalse(withLock.uiState.value.showScreenLockNotice)
        assertTrue(withoutLock.uiState.value.showScreenLockNotice)
    }

    @Test
    fun `the notice goes away after the patient set a screen lock and came back`() {
        val phone = FakeDeviceLock(secure = false)
        val viewModel = SetAppLockViewModel(SavedStateHandle(), phone)
        assertTrue(viewModel.uiState.value.showScreenLockNotice)

        // In the phone's settings, outside the app. Back in the app the step is resumed.
        phone.secure = true
        viewModel.onResumed()

        assertFalse(viewModel.uiState.value.showScreenLockNotice)
    }

    @Test
    fun `coming back does not touch what was typed`() {
        val viewModel = SetAppLockViewModel(SavedStateHandle(), FakeDeviceLock(secure = false))
        viewModel.onPinChanged("2580")
        viewModel.onConfirmPinChanged("25")
        viewModel.onUseBiometricsChanged(true)

        viewModel.onResumed()

        val expected = SetAppLockUiState(
            pin = "2580",
            confirmPin = "25",
            useBiometrics = true,
            showScreenLockNotice = true,
        )
        assertEquals(expected, viewModel.uiState.value)
    }

    private fun canContinueWith(
        pin: String,
        confirmPin: String,
    ): Boolean {
        viewModel.onPinChanged(pin)
        viewModel.onConfirmPinChanged(confirmPin)
        return viewModel.uiState.value.canContinue
    }
}

/** Answers for the phone: with or without a screen lock. */
private class FakeDeviceLock(var secure: Boolean) : DeviceLock {
    override fun isSecure(): Boolean = secure
}
