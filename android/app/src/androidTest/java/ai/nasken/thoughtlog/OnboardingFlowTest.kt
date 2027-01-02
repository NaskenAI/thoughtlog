package ai.nasken.thoughtlog

import ai.nasken.thoughtlog.ui.navigation.TestTags
import android.app.KeyguardManager
import android.content.res.Configuration
import android.provider.Settings
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The six onboarding steps on a device, with the fakes of task set 1 (task C3). The sentences
 * and names of the design doc are typed here on purpose: a test fails when the wording in
 * strings.xml drifts. The wording the design doc does not give is read from strings.xml.
 */
@RunWith(AndroidJUnit4::class)
class OnboardingFlowTest {
    @get:Rule(order = 0)
    val clearStoredData = ClearStoredDataRule()

    @get:Rule(order = 1)
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun theSixStepsRunInOrderAndEndOnTheEmptyJournal() {
        step(1).assertIsDisplayed()
        heading("ThoughtLog").assertIsDisplayed()
        composeRule
            .onNodeWithText(
                "A private journal you can share with your therapist, only when you choose.",
            )
            .assertIsDisplayed()
        composeRule.passWelcome()

        step(2).assertIsDisplayed()
        heading("Sign in").assertIsDisplayed()
        composeRule.passSignIn()

        step(3).assertIsDisplayed()
        heading("Invite code").assertIsDisplayed()
        composeRule.onNodeWithText("Your therapist gives you this code.").assertIsDisplayed()
        composeRule.passInviteCode()

        step(4).assertIsDisplayed()
        heading("How ThoughtLog works").assertIsDisplayed()
        composeRule.passHowItWorks()

        step(5).assertIsDisplayed()
        heading("Participant notice").assertIsDisplayed()
        composeRule.passParticipantNotice()

        step(6).assertIsDisplayed()
        heading("Set app lock").assertIsDisplayed()
        composeRule
            .onNodeWithText("ThoughtLog locks whenever you leave it for 2 minutes.")
            .assertIsDisplayed()
        composeRule.passSetAppLock()

        // Design doc section 4: an empty Journal with the sentence of section 13 and the New
        // entry button.
        composeRule.onNodeWithTag(TestTags.JOURNAL_SCREEN).assertIsDisplayed()
        val emptyJournal =
            "Your journal is empty. Write, take a photo of a page, or record a voice " +
                "note \u2014 whatever is easiest."
        // The sentence shows once the database has said that there are no entries (task D2).
        composeRule.waitUntilShown(emptyJournal)
        composeRule.onNodeWithText(emptyJournal).assertIsDisplayed()
        newEntryButton().assertIsDisplayed()
    }

    /**
     * Task D2: on a phone without a screen lock the Set app lock step suggests setting one, and
     * on a phone with a screen lock it says nothing. The test asks the phone which of the two
     * it is, so it holds on both.
     */
    @Test
    fun theScreenLockNoticeShowsOnlyOnAPhoneWithoutAScreenLock() {
        composeRule.passWelcome()
        composeRule.passSignIn()
        composeRule.passInviteCode()
        composeRule.passHowItWorks()
        composeRule.passParticipantNotice()
        step(6).assertIsDisplayed()

        val notice = composeRule.onNodeWithText(text(R.string.lock_setup_no_screen_lock))
        val keyguard = composeRule.activity.getSystemService(KeyguardManager::class.java)
        if (keyguard.isDeviceSecure) {
            notice.assertDoesNotExist()
        } else {
            notice.assertIsDisplayed()
        }
    }

    @Test
    fun theCardsOfStepFourShowInOrder() {
        composeRule.passWelcome()
        composeRule.passSignIn()
        composeRule.passInviteCode()

        // A card is one item for TalkBack: its number and its text. Card 3 is found by its
        // number only.
        card(1).assertIsDisplayed()
        composeRule
            .onNodeWithText("Write, photograph a page or record your voice, as often as you like.")
            .assertIsDisplayed()

        composeRule.onNodeWithText(text(R.string.how_next)).press()
        card(2).assertIsDisplayed()
        composeRule
            .onNodeWithText(
                "When you ask, ThoughtLog drafts a short text summary. You check, edit, " +
                    "approve or remove anything.",
            )
            .assertIsDisplayed()

        composeRule.onNodeWithText(text(R.string.how_next)).press()
        card(3).assertIsDisplayed()
        composeRule
            .onNodeWithText(
                "Only what you approve is shared with your therapist.",
                substring = true,
            )
            .assertIsDisplayed()
    }

    @Test
    fun newEntryMovesTheFocusToTheEntryField() {
        composeRule.completeOnboarding()
        // Leave the Journal and come back: then no field has the focus, whatever the last step
        // of onboarding left behind.
        tab(R.string.nav_tab_summaries).performClick()
        tab(R.string.nav_tab_journal).performClick()
        entryField().assertIsNotFocused()

        newEntryButton().performClick()

        entryField().assertIsFocused()
    }

    @Test
    fun backFromSignInReturnsToWelcome() {
        composeRule.passWelcome()
        step(2).assertIsDisplayed()

        pressBack()
        step(1).assertIsDisplayed()

        // The arrow in the top app bar does the same.
        composeRule.passWelcome()
        composeRule.onNodeWithContentDescription(text(R.string.nav_back)).performClick()
        step(1).assertIsDisplayed()
    }

    @Test
    fun notNowReturnsToWelcomeAndForgetsWhatWasTyped() {
        composeRule.passWelcome()
        composeRule.passSignIn()
        composeRule.passInviteCode()
        composeRule.passHowItWorks()
        step(5).assertIsDisplayed()

        composeRule.onNodeWithText("Not now").press()
        // Since task D2 the journal is cleared first, in the database.
        composeRule.waitUntilShown(text(R.string.onboarding_get_started))
        step(1).assertIsDisplayed()

        // Sign in starts empty again: with no email address, "Send code" is off.
        composeRule.passWelcome()
        composeRule.onNodeWithText(text(R.string.sign_in_send_code)).assertIsNotEnabled()
    }

    @Test
    fun thePrivacyNoticeOpensAsAPlaceholderAndCloses() {
        composeRule.passWelcome()
        composeRule.passSignIn()
        composeRule.passInviteCode()
        composeRule.passHowItWorks()
        val placeholder = text(R.string.notice_privacy_placeholder)

        composeRule.onNodeWithText("Privacy notice").performScrollTo().press()
        composeRule.onNodeWithText(placeholder).assertIsDisplayed()

        composeRule.onNodeWithText(text(R.string.notice_privacy_close)).press()
        composeRule.onNodeWithText(placeholder).assertDoesNotExist()
        step(5).assertIsDisplayed()
    }

    @Test
    fun bothInviteCodeErrorsShowTheDesignDocSentences() {
        composeRule.passWelcome()
        composeRule.passSignIn()

        // Typed in lower case with a space: the field shows it as XXXX-XXXX in upper case.
        inviteField().performTextInput("abcd 2026")
        composeRule.onNodeWithText("ABCD-2026").assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.onboarding_continue)).press()
        composeRule
            .onNodeWithText(
                "This code isn't valid or has expired. Ask your therapist for a new one.",
            )
            .assertIsDisplayed()

        // Pasted with the hyphen.
        inviteField().performTextReplacement("LINK-2026")
        composeRule.onNodeWithText(text(R.string.onboarding_continue)).press()
        composeRule
            .onNodeWithText(
                "You're already connected to Dr. Rao. End that connection in Me to connect " +
                    "with someone else.",
            )
            .assertIsDisplayed()
        step(3).assertIsDisplayed()
    }

    @Test
    fun helpOpensFromAStepAndBackReturnsToIt() {
        composeRule.passWelcome()
        emailField().performTextInput("reader@example.com")

        composeRule.onNodeWithContentDescription(text(R.string.nav_open_help)).performClick()
        composeRule.onNodeWithTag(TestTags.HELP_SCREEN).assertIsDisplayed()

        pressBack()
        step(2).assertIsDisplayed()
        // The step kept what was typed.
        composeRule.onNodeWithText("reader@example.com").assertIsDisplayed()
    }

    @Test
    fun aStepKeepsWhatWasTypedThroughRotation() {
        composeRule.passWelcome()
        emailField().performTextInput("reader@example.com")

        // recreate() destroys and rebuilds the activity, as a rotation does.
        composeRule.activityRule.scenario.recreate()

        step(2).assertIsDisplayed()
        composeRule.onNodeWithText("reader@example.com").assertIsDisplayed()
    }

    /**
     * A step's buttons stay above the keyboard (`imePadding()` in `OnboardingScreen`). For that
     * Android must tell the app how high the keyboard is, and the activity asks for it with
     * `adjustResize` in the manifest. Without that line this test failed on Android 8 (API 26).
     */
    @Test
    fun theButtonsStayAboveTheKeyboard() {
        assumeTrue("this device keeps the on-screen keyboard away", onScreenKeyboardShows())
        composeRule.passWelcome()
        emailField().performTextInput("reader@example.com")
        val sendCode = composeRule.onNodeWithText(text(R.string.sign_in_send_code))

        // The keyboard slides in real time. Wait until it has a height and the button ends
        // above it: then the slide is over, and a touch at a point is safe.
        composeRule.waitUntil(KEYBOARD_TIMEOUT_MILLIS) {
            val keyboardTop = keyboardTop()
            keyboardTop != null &&
                sendCode.fetchSemanticsNode().boundsInWindow.bottom <= keyboardTop
        }

        // A real touch, as a finger does: it works only when the button can be reached.
        sendCode.performClick()
        composeRule.onNodeWithText(text(R.string.sign_in_code_label)).assertIsDisplayed()
    }

    /**
     * False only on a device whose own settings keep the on-screen keyboard away: a hardware
     * keyboard is attached, and Android is not told to show the on-screen one next to it. The
     * Android 16 emulator reports a hardware keyboard; there the test runs after
     * `adb shell settings put secure show_ime_with_hard_keyboard 1`.
     */
    private fun onScreenKeyboardShows(): Boolean {
        val activity = composeRule.activity
        val hardwareKeyboard =
            activity.resources.configuration.keyboard != Configuration.KEYBOARD_NOKEYS
        val shownNextToIt =
            Settings.Secure.getInt(activity.contentResolver, SHOW_IME_WITH_HARD_KEYBOARD, 0) == 1
        return !hardwareKeyboard || shownNextToIt
    }

    /**
     * Where the on-screen keyboard begins, in pixels from the top of the window, or null while
     * it has no height. Android wants window insets read on the UI thread.
     */
    private fun keyboardTop(): Float? {
        val decorView = composeRule.activity.window.decorView
        return composeRule.runOnUiThread {
            val keyboardHeight = ViewCompat.getRootWindowInsets(decorView)
                ?.getInsets(WindowInsetsCompat.Type.ime())
                ?.bottom
                ?: 0
            if (keyboardHeight > 0) (decorView.height - keyboardHeight).toFloat() else null
        }
    }

    /** The top app bar title of a step. Its wording is a proposal, so it is read, not typed. */
    private fun step(number: Int): SemanticsNodeInteraction =
        composeRule.onNodeWithText(
            composeRule.activity.getString(R.string.onboarding_step, number, STEP_COUNT),
        )

    /** A step's name. On the invite step the field's label has the same words. */
    private fun heading(name: String): SemanticsNodeInteraction =
        composeRule.onNode(hasText(name) and isHeading())

    private fun card(number: Int): SemanticsNodeInteraction =
        composeRule.onNodeWithText(
            composeRule.activity.getString(R.string.how_card_position, number, CARD_COUNT),
        )

    /** A tab's label is also its screen's title, so the text alone would match two nodes. */
    private fun tab(labelId: Int): SemanticsNodeInteraction =
        composeRule.onNode(hasText(text(labelId)) and isSelectable())

    private fun emailField(): SemanticsNodeInteraction =
        composeRule.onNodeWithText(text(R.string.sign_in_email_label))

    /** The invite step and the Journal have one text field each. */
    private fun inviteField(): SemanticsNodeInteraction = composeRule.onNode(hasSetTextAction())

    private fun entryField(): SemanticsNodeInteraction = composeRule.onNode(hasSetTextAction())

    private fun newEntryButton(): SemanticsNodeInteraction =
        composeRule.onNodeWithContentDescription("New entry")

    /**
     * System Back, sent through the activity's back dispatcher on the UI thread, as in
     * NavigationShellTest.
     */
    private fun pressBack() {
        composeRule.waitForIdle()
        composeRule.activityRule.scenario.onActivity { activity ->
            activity.onBackPressedDispatcher.onBackPressed()
        }
        composeRule.waitForIdle()
    }

    private fun text(id: Int): String = composeRule.activity.getString(id)

    private companion object {
        const val STEP_COUNT = 6
        const val CARD_COUNT = 3

        /** Long enough for a slow emulator to bring the keyboard up. */
        const val KEYBOARD_TIMEOUT_MILLIS = 10_000L

        /** The name of a secure setting; `Settings.Secure` hides its constant. */
        const val SHOW_IME_WITH_HARD_KEYBOARD = "show_ime_with_hard_keyboard"
    }
}
