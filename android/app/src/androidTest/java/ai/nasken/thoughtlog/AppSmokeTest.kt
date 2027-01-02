package ai.nasken.thoughtlog

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Runs on the emulator. The storage tests are LocalStorageTest and BackupRulesTest (task D2). */
@RunWith(AndroidJUnit4::class)
class AppSmokeTest {
    @Test
    fun packageNameHasOurPrefix() {
        val appContext = InstrumentationRegistry.getInstrumentation().targetContext
        // Debug builds add the ".debug" suffix, so only the prefix is fixed.
        assertTrue(appContext.packageName.startsWith("ai.nasken.thoughtlog"))
    }
}
