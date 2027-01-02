package ai.nasken.thoughtlog

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.performSemanticsAction

/**
 * Presses a control through its click action, as TalkBack does, and not through a touch at a
 * point of the screen.
 *
 * Why not `performClick()`: it works out where the control is and then touches that point. A
 * button above the keyboard moves with the keyboard, in real time, which the test clock does
 * not wait for. Right after typing or after a step change the touch can land where the button
 * was a moment ago, and nothing happens. A person sees the button and does not have this
 * problem; the test has.
 *
 * The two checks keep what a touch would have proven: the control is on screen, and it is
 * enabled. The second one matters, because the click action of a disabled button still runs.
 */
fun SemanticsNodeInteraction.press(): SemanticsNodeInteraction =
    assertIsDisplayed()
        .assertIsEnabled()
        .performSemanticsAction(SemanticsActions.OnClick)
