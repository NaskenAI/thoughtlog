package ai.nasken.thoughtlog

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Runs on the emulator. Lock and storage instrumentation tests come with milestones C and D. */
@RunWith(AndroidJUnit4::class)
class AppSmokeTest {
    @Test
    fun packageNameHasOurPrefix() {
        val appContext = InstrumentationRegistry.getInstrumentation().targetContext
        // Debug builds add the ".debug" suffix, so only the prefix is fixed.
        assertTrue(appContext.packageName.startsWith("ai.nasken.thoughtlog"))
    }
}
