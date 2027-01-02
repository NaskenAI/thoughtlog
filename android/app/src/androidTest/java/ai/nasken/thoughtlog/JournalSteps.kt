package ai.nasken.thoughtlog

import ai.nasken.thoughtlog.data.local.EntryEntity
import ai.nasken.thoughtlog.di.StoredDataEntryPoint
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.platform.app.InstrumentationRegistry
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.runBlocking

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

/** Waits until the screen with this test [tag] is in the tree. */
fun ComposeTestRule.waitUntilScreenShown(tag: String) {
    waitUntil(STORAGE_TIMEOUT_MILLIS) {
        onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    }
}

/**
 * On the Journal: New entry, then Write in the chooser (task D3). It ends on the Write screen,
 * once its field takes text: the screen first reads the unsaved draft from the database, and
 * until then the field is read-only.
 */
fun ComposeTestRule.openWrite() {
    onNodeWithContentDescription(appString(R.string.fab_new_entry)).performClick()
    onNodeWithText(appString(R.string.chooser_write)).performClick()
    val takesText =
        hasSetTextAction() and SemanticsMatcher.expectValue(SemanticsProperties.IsEditable, true)
    waitUntil(STORAGE_TIMEOUT_MILLIS) {
        onAllNodes(takesText).fetchSemanticsNodes().isNotEmpty()
    }
}

/**
 * On the Write screen: types [text] where the cursor is. It goes through Compose's test hooks,
 * so the result does not depend on the keyboard app.
 */
fun ComposeTestRule.typeEntry(text: String) {
    onNode(hasSetTextAction()).performTextInput(text)
}

/**
 * On the Write screen: taps Save and waits until the Journal says "Saved". Save is in the top
 * app bar, which does not move with the keyboard, so this is a real touch.
 */
fun ComposeTestRule.saveWrittenEntry() {
    onNodeWithText(appString(R.string.write_save)).performClick()
    waitUntilShown(appString(R.string.journal_saved))
}

/**
 * On the Journal, with the list at its start: writes [text] as a new entry, saves it and waits
 * until its card is in the list. The newest entry is the first card under "Today".
 */
fun ComposeTestRule.saveEntry(text: String) {
    openWrite()
    typeEntry(text)
    saveWrittenEntry()
    waitUntilShown(text)
}

/**
 * Puts [entries] into the app's database behind the app's back. Done before the Journal is
 * opened, that is for the Journal the same as entries from an earlier start of the app, and
 * the test chooses the moment each entry is about.
 */
fun storeEntries(entries: List<EntryEntity>) {
    val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext
    val dao = EntryPointAccessors
        .fromApplication(app, StoredDataEntryPoint::class.java)
        .database()
        .entryDao()
    runBlocking { entries.forEach { dao.insert(it) } }
}

/** A test entry about the moment [writtenAt] (UTC epoch milliseconds). [text] is its id too. */
fun testEntry(
    text: String,
    writtenAt: Long,
): EntryEntity =
    EntryEntity(
        id = text,
        text = text,
        writtenAt = writtenAt,
        isPrivate = false,
        moodRating = null,
        createdAt = writtenAt,
        updatedAt = writtenAt,
    )
