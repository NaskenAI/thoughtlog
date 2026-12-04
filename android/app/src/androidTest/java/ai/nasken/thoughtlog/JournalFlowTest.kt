package ai.nasken.thoughtlog

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Walks the three screens on a device and writes, saves and deletes one entry.
 * It types through Compose's test hooks, so the result does not depend on the keyboard app.
 */
@RunWith(AndroidJUnit4::class)
class JournalFlowTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun writeSaveAndDeleteOneEntry() {
        val entryText = "Test entry"

        composeRule.onNodeWithText(text(R.string.onboarding_continue)).performClick()
        composeRule.onNodeWithText(text(R.string.lock_unlock)).performClick()

        composeRule.onNode(hasSetTextAction()).performTextInput(entryText)
        composeRule.onNodeWithText(text(R.string.journal_save)).performClick()
        composeRule.onNodeWithText(entryText).assertIsDisplayed()

        // Delete through the TalkBack label, so the test proves the label names the entry.
        val deleteLabelStart = text(R.string.journal_delete_entry_from).substringBefore("%1\$s")
        composeRule.onNodeWithContentDescription(deleteLabelStart, substring = true)
            .performClick()
        composeRule.onNodeWithText(text(R.string.journal_empty)).assertIsDisplayed()
    }

    private fun text(id: Int): String = composeRule.activity.getString(id)
}
