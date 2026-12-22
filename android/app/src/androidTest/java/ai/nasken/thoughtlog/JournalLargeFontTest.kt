package ai.nasken.thoughtlog

import ai.nasken.thoughtlog.data.model.JournalEntry
import ai.nasken.thoughtlog.feature.journal.JournalScreen
import ai.nasken.thoughtlog.feature.journal.JournalUiState
import ai.nasken.thoughtlog.ui.components.ThoughtLogBottomBar
import ai.nasken.thoughtlog.ui.navigation.TopLevelTab
import ai.nasken.thoughtlog.ui.theme.Spacing
import ai.nasken.thoughtlog.ui.theme.ThoughtLogTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The Journal at 200% font in the frame of a small phone (360 x 640 dp), with the tab bar under
 * it as in ThoughtLogNavHost. Design doc section 15: nothing is cut off at 200%. Here the
 * content is longer than the screen, so it must scroll, and its end must come clear of the New
 * entry button, which lies over the list.
 */
@RunWith(AndroidJUnit4::class)
class JournalLargeFontTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun theEmptySentenceScrollsClearOfTheNewEntryButton() {
        showJournal(entries = emptyList())

        scrollToTheEnd()

        val sentence = composeRule
            .onNodeWithText(string(R.string.journal_empty))
            .assertIsDisplayed()
            .fetchSemanticsNode()
        val button = newEntryButton().assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        assertTrue("part of the empty sentence is cut off", sentence.isWhole())
        assertTrue(
            "the empty sentence touches the New entry button",
            sentence.boundsInRoot.bottom < button.top,
        )
        // The free room at the end of the list is the button's height plus Spacing.m above and
        // below it. So at the end of the list the sentence stops Spacing.m above the button.
        val gap = with(composeRule.density) { (button.top - sentence.boundsInRoot.bottom).toDp() }
        assertEquals(Spacing.m.value, gap.value, ONE_DP)
    }

    @Test
    fun theLastEntryScrollsClearOfTheNewEntryButton() {
        showJournal(entries = FIVE_ENTRIES)

        scrollToTheEnd()

        val text = composeRule
            .onNodeWithText(FIVE_ENTRIES.last().text)
            .assertIsDisplayed()
            .fetchSemanticsNode()
        // Every card ends with its Delete button. The lowest one in the list is the last entry's.
        // A lazy list keeps a card that left the screen for a while, with the place it had
        // last; such a card is found but not placed, so it does not count.
        val deleteLabelStart = string(R.string.journal_delete_entry_from).substringBefore("%1\$s")
        val delete = composeRule
            .onAllNodes(hasContentDescription(deleteLabelStart, substring = true))
            .fetchSemanticsNodes()
            .filter { it.layoutInfo.isPlaced }
            .maxBy { it.positionInRoot.y }
        val button = newEntryButton().assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        assertTrue("part of the last entry's text is cut off", text.isWhole())
        assertTrue("part of the last entry's Delete button is cut off", delete.isWhole())
        // The card goes on for Spacing.cardGap under its Delete button.
        val cardBottom =
            delete.boundsInRoot.bottom + with(composeRule.density) { Spacing.cardGap.toPx() }
        assertTrue("the last entry touches the New entry button", cardBottom < button.top)
    }

    @Test
    fun newEntryScrollsBackToTheEntryFieldAndFocusesIt() {
        showJournal(entries = FIVE_ENTRIES)
        scrollToTheEnd()
        // Scrolled out of sight: the lazy list has dropped the field, or keeps it without
        // placing it, or nothing of it shows.
        val fields = composeRule.onAllNodes(hasSetTextAction()).fetchSemanticsNodes()
        assertTrue(
            "the entry field is still on screen",
            fields.none { it.layoutInfo.isPlaced && !it.boundsInRoot.isEmpty },
        )

        newEntryButton().performClick()

        val field = composeRule
            .onNode(hasSetTextAction())
            .assertIsDisplayed()
            .assertIsFocused()
            .fetchSemanticsNode()
        assertTrue("part of the entry field is cut off", field.isWhole())
    }

    /** The Journal as its tab shows it: in the frame of a small phone, the tab bar under it. */
    private fun showJournal(entries: List<JournalEntry>) {
        composeRule.setContent {
            // A plain font scale of 2, whatever the phone is set to.
            val density = Density(LocalDensity.current.density, FONT_SCALE)
            CompositionLocalProvider(LocalDensity provides density) {
                ThoughtLogTheme {
                    // A frame of a fixed size at the top of the screen, also when the keyboard
                    // takes room.
                    Box(
                        Modifier
                            .requiredWidth(FRAME_WIDTH)
                            .wrapContentHeight(align = Alignment.Top, unbounded = true)
                            .height(FRAME_HEIGHT),
                    ) {
                        // As in ThoughtLogNavHost: the shell's Scaffold holds the tab bar and
                        // gives the screen the room above it.
                        Scaffold(
                            bottomBar = {
                                ThoughtLogBottomBar(selected = TopLevelTab.JOURNAL, onSelect = {})
                            },
                            contentWindowInsets = WindowInsets(0, 0, 0, 0),
                        ) { innerPadding ->
                            Box(Modifier.padding(innerPadding).consumeWindowInsets(innerPadding)) {
                                JournalScreen(
                                    uiState = JournalUiState(entries = entries),
                                    onDraftChanged = {},
                                    onSave = {},
                                    onDelete = {},
                                    onHelp = {},
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    private fun scrollToTheEnd() {
        // The list is the only node that can scroll to an index; a text field can scroll too.
        val list = composeRule.onNode(hasScrollToIndexAction())
        list.performSemanticsAction(SemanticsActions.ScrollBy) { scrollBy ->
            scrollBy(0f, TO_THE_END)
        }
        composeRule.waitForIdle()
        // A list that cannot scroll further says so: its place equals the largest place.
        val range = list.fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange]
        assertEquals("the list is not at its end", range.maxValue(), range.value(), ONE_PIXEL)
    }

    private fun newEntryButton(): SemanticsNodeInteraction =
        composeRule.onNodeWithContentDescription(string(R.string.fab_new_entry))

    /** True when nothing of the node is clipped away: all of it is on screen. */
    private fun SemanticsNode.isWhole(): Boolean =
        boundsInRoot.width > size.width - ONE_PIXEL && boundsInRoot.height > size.height - ONE_PIXEL

    private fun string(id: Int): String =
        InstrumentationRegistry.getInstrumentation().targetContext.getString(id)

    private companion object {
        const val FONT_SCALE = 2f

        /** A small phone. */
        val FRAME_WIDTH = 360.dp
        val FRAME_HEIGHT = 640.dp

        /** More than the list is high, so a scroll by this much ends at the end. */
        const val TO_THE_END = 100_000f

        /** Room for rounding. */
        const val ONE_PIXEL = 1f
        const val ONE_DP = 1f

        // Test text only, obviously not a real entry.
        val FIVE_ENTRIES = (1..5).map { number ->
            JournalEntry(
                id = "entry-$number",
                text = "Test entry $number",
                writtenAtEpochMillis = 0L,
                isPrivate = false,
                mood = null,
                createdAtEpochMillis = 0L,
                updatedAtEpochMillis = 0L,
            )
        }
    }
}
