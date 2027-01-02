package ai.nasken.thoughtlog

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Sign-out clears the journal (spec FR-P-06). Entries outlive a restart of the app since task
 * D2, so without that the next person on this phone would read them.
 */
@RunWith(AndroidJUnit4::class)
class SignOutFlowTest {
    @get:Rule(order = 0)
    val clearStoredData = ClearStoredDataRule()

    @get:Rule(order = 1)
    val composeRule = createAndroidComposeRule<MainActivity>()

    /** The app's screen after the restart. */
    private var restarted: ActivityScenario<MainActivity>? = null

    @After
    fun closeTheRestartedApp() {
        restarted?.close()
    }

    @Test
    fun afterNotNowTheNextPersonFindsAnEmptyJournal() {
        composeRule.completeOnboarding()
        composeRule.saveEntry(ENTRY)

        // close() ends the app's screen and waits until Android has destroyed it.
        composeRule.activityRule.scenario.close()
        restarted = ActivityScenario.launch(MainActivity::class.java)

        composeRule.passWelcome()
        composeRule.passSignIn()
        composeRule.passInviteCode()
        composeRule.passHowItWorks()
        composeRule.onNodeWithText(appString(R.string.notice_not_now)).press()

        // The journal is cleared in the database first, then Welcome comes back.
        composeRule.waitUntilShown(appString(R.string.onboarding_get_started))
        composeRule.completeOnboarding()
        composeRule.waitUntilShown(appString(R.string.journal_empty))
        composeRule.onNodeWithText(appString(R.string.journal_empty)).assertIsDisplayed()
        composeRule.onNodeWithText(ENTRY).assertDoesNotExist()
    }

    private companion object {
        // Test text only, obviously not a real entry.
        const val ENTRY = "Test entry of the person before"
    }
}
