package ai.nasken.thoughtlog

import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.platform.app.InstrumentationRegistry

/**
 * How long a device test waits for the database. Since task D2 a save or a delete runs in the
 * database, on another thread than the screen. Compose's test clock does not wait for that
 * thread, so a test that looks at the list right after a tap can be too early.
 */
const val STORAGE_TIMEOUT_MILLIS = 10_000L

/**
 * A string of the app. It does not ask the test's activity for it, so it also works after a
 * test closed that activity and started the app's screen again.
 */
fun appString(
    id: Int,
    vararg args: Any,
): String = InstrumentationRegistry.getInstrumentation().targetContext.getString(id, *args)

/** Waits until a node with exactly this [text] is in the tree. */
fun ComposeTestRule.waitUntilShown(text: String) {
    waitUntil(STORAGE_TIMEOUT_MILLIS) {
        onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
    }
}

/** Waits until no node with exactly this [text] is in the tree. */
fun ComposeTestRule.waitUntilGone(text: String) {
    waitUntil(STORAGE_TIMEOUT_MILLIS) {
        onAllNodesWithText(text).fetchSemanticsNodes().isEmpty()
    }
}

/**
 * On the Journal: types [text] into the empty entry field, taps Save and waits until the entry
 * is stored. The field is emptied only after the database took the entry, so the wait is for
 * the field. It is not for the entry's card: in a long list the new card can be out of sight.
 */
fun AppRule.saveEntry(text: String) {
    onNode(hasSetTextAction()).performTextInput(text)
    onNodeWithText(activity.getString(R.string.journal_save)).performClick()
    waitUntil(STORAGE_TIMEOUT_MILLIS) {
        onAllNodes(hasSetTextAction() and hasText(text)).fetchSemanticsNodes().isEmpty()
    }
}

/**
 * On the Journal of a test that starts with no entries: saves [text] and waits until its card
 * is in the list (the card's Delete button is there, and the text is on screen once).
 */
fun AppRule.saveFirstEntry(text: String) {
    val deleteLabelStart =
        activity.getString(R.string.journal_delete_entry_from).substringBefore("%1\$s")
    saveEntry(text)
    waitUntil(STORAGE_TIMEOUT_MILLIS) {
        val cards = onAllNodesWithContentDescription(deleteLabelStart, substring = true)
        cards.fetchSemanticsNodes().size == 1 &&
            onAllNodesWithText(text).fetchSemanticsNodes().size == 1
    }
}
