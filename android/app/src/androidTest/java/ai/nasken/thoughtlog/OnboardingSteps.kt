package ai.nasken.thoughtlog

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.rules.ActivityScenarioRule

/** The rule of a test that starts the real app: what createAndroidComposeRule gives. */
typealias AppRule = AndroidComposeTestRule<ActivityScenarioRule<MainActivity>, MainActivity>

/** More than any screen is high, so a scroll by this much ends at the end. */
private const val TO_THE_END = 100_000f

/**
 * The six onboarding steps with the test values of the fakes (README, "Onboarding"). It starts
 * on Welcome, as every launch does, and ends on the Journal. The steps are also on their own,
 * for tests that stop in the middle.
 *
 * Every tap goes through [press]: a step's buttons stand above the keyboard and move with it,
 * and these steps tap right after they typed or changed the step.
 */
fun AppRule.completeOnboarding() {
    passWelcome()
    passSignIn()
    passInviteCode()
    passHowItWorks()
    passParticipantNotice()
    passSetAppLock()
}

fun AppRule.passWelcome() {
    onNodeWithText(text(R.string.onboarding_get_started)).press()
}

fun AppRule.passSignIn() {
    onNodeWithText(text(R.string.sign_in_email_label)).performTextInput("reader@example.com")
    onNodeWithText(text(R.string.sign_in_send_code)).press()
    onNodeWithText(text(R.string.sign_in_code_label)).performTextInput("123456")
    onNodeWithText(text(R.string.sign_in_adult)).performScrollTo().press()
    onNodeWithText(text(R.string.onboarding_continue)).press()
}

fun AppRule.passInviteCode() {
    // The step has one field. Its label is also the step's heading, so the text finds two.
    onNode(hasSetTextAction()).performTextInput("TEST2026")
    onNodeWithText(text(R.string.onboarding_continue)).press()
}

fun AppRule.passHowItWorks() {
    onNodeWithText(text(R.string.how_next)).press()
    onNodeWithText(text(R.string.how_next)).press()
    onNodeWithText(text(R.string.onboarding_continue)).press()
}

fun AppRule.passParticipantNotice() {
    // Accept is on only when the notice was scrolled to its very end. Not performScrollTo on
    // the last item: that can stop a few pixels before the end.
    onNode(hasScrollAction()).performSemanticsAction(SemanticsActions.ScrollBy) { scrollBy ->
        scrollBy(0f, TO_THE_END)
    }
    onNodeWithText(text(R.string.notice_accept)).press()
}

fun AppRule.passSetAppLock() {
    onNodeWithText(text(R.string.lock_setup_pin_label)).performTextInput("1234")
    onNodeWithText(text(R.string.lock_setup_confirm_label)).performTextInput("1234")
    onNodeWithText(text(R.string.onboarding_continue)).press()
}

/** Not from the activity of the test: a test may have closed it (for example SignOutFlowTest). */
private fun text(id: Int): String = appString(id)
