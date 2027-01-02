package ai.nasken.thoughtlog

import ai.nasken.thoughtlog.data.model.JournalEntry
import ai.nasken.thoughtlog.feature.journal.DayLabel
import ai.nasken.thoughtlog.feature.journal.JournalDay
import ai.nasken.thoughtlog.feature.journal.JournalScreen
import ai.nasken.thoughtlog.feature.journal.JournalUiState
import ai.nasken.thoughtlog.ui.components.ThoughtLogBottomBar
import ai.nasken.thoughtlog.ui.navigation.TestTags
import ai.nasken.thoughtlog.ui.navigation.TopLevelTab
import ai.nasken.thoughtlog.ui.theme.Spacing
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/**
 * The Journal at 200% font in the frame of a small phone (360 x 640 dp), with the tab bar under
 * it as in ThoughtLogNavHost. Design doc section 15: nothing is cut off at 200%. The New entry
 * button lies over the content, so the end of the content must come clear of it.
 */
@RunWith(AndroidJUnit4::class)
class JournalLargeFontTest {
    @get:Rule
    val composeRule = createComposeRule()

    /** The Journal's own texts. The labels of the tab bar under it belong to task C2. */
    private val inTheJournal = hasAnyAncestor(hasTestTag(TestTags.JOURNAL_SCREEN))

    @Test
    fun theEmptySentenceIsWholeAndClearOfTheNewEntryButton() {
        showJournal(JournalUiState())

        assertWholeAndClearOfTheNewEntryButton(appString(R.string.journal_empty))
    }

    /** Sandesh's sentence, word for word (docs/questions-android.md, row 31). */
    @Test
    fun theSentenceOfAJournalThatCannotBeReadIsWholeAndStandsAlone() {
        showJournal(JournalUiState(isUnreadable = true))

        assertWholeAndClearOfTheNewEntryButton(
            "We couldn't open your journal. Close ThoughtLog and open it again.",
        )
        composeRule.onNodeWithText(appString(R.string.journal_empty)).assertDoesNotExist()
    }

    @Test
    fun theLastEntryScrollsClearOfTheNewEntryButton() {
        showJournal(JournalUiState(days = DAYS))

        scrollToTheEnd()

        // TalkBack reads a card as one item, so the card is one node with all its texts.
        val lastCard = composeRule
            .onNodeWithText(LAST_ENTRY_TEXT)
            .assertIsDisplayed()
            .fetchSemanticsNode()
        val button = newEntryButton().assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        assertTrue("part of the last entry is hidden", lastCard.isWhole())
        // The free room at the end of the list is the button's height plus Spacing.m above and
        // below it, so the last card ends above the button.
        assertTrue(
            "the last entry touches the New entry button",
            lastCard.boundsInRoot.bottom < button.top,
        )
    }

    @Test
    fun noTextOfTheHeadersAndTheCardsIsCutOff() {
        showJournal(JournalUiState(days = DAYS))

        val atTheStart = composeRule.textsNotWhole(inTheJournal)
        scrollToTheEnd()
        val atTheEnd = composeRule.textsNotWhole(inTheJournal)

        assertEquals(emptyList<String>(), atTheStart + atTheEnd)
    }

    private fun assertWholeAndClearOfTheNewEntryButton(text: String) {
        scrollToTheEnd()

        val sentence = composeRule
            .onNodeWithText(text)
            .assertIsDisplayed()
            .fetchSemanticsNode()
        val button = newEntryButton().assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        assertTrue("part of the sentence is hidden", sentence.isWhole())
        assertEquals(emptyList<String>(), composeRule.textsNotWhole(inTheJournal))
        // The sentence ends above the button, with at least the usual room in between.
        val gap = with(composeRule.density) { (button.top - sentence.boundsInRoot.bottom).toDp() }
        assertTrue("the sentence ends $gap above the New entry button", gap >= Spacing.m)
    }

    /** The Journal as its tab shows it: in the frame of a small phone, the tab bar under it. */
    private fun showJournal(uiState: JournalUiState) {
        composeRule.setContent {
            SmallPhone(fontScale = FONT_SCALE) {
                // As in ThoughtLogNavHost: the shell's Scaffold holds the tab bar and gives
                // the screen the room above it.
                Scaffold(
                    bottomBar = {
                        ThoughtLogBottomBar(selected = TopLevelTab.JOURNAL, onSelect = {})
                    },
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                ) { innerPadding ->
                    Box(Modifier.padding(innerPadding).consumeWindowInsets(innerPadding)) {
                        JournalScreen(
                            uiState = uiState,
                            onNewEntry = {},
                            onChooserClosed = {},
                            onWrite = {},
                            onMessageShown = {},
                            onHelp = {},
                        )
                    }
                }
            }
        }
    }

    /** Scrolls the Journal's content, the list or the empty sentence, as far as it goes. */
    private fun scrollToTheEnd() {
        val content = composeRule.onNode(
            inTheJournal and
                SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange),
        )
        content.performSemanticsAction(SemanticsActions.ScrollBy) { scrollBy ->
            scrollBy(0f, TO_THE_END)
        }
        composeRule.waitForIdle()
        // Content that cannot scroll further says so: its place equals the largest place.
        val range =
            content.fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange]
        assertEquals("the content is not at its end", range.maxValue(), range.value(), ONE_PIXEL)
    }

    private fun newEntryButton(): SemanticsNodeInteraction =
        composeRule.onNodeWithContentDescription(appString(R.string.fab_new_entry))

    private companion object {
        const val FONT_SCALE = 2f

        /** More than the content is high, so a scroll by this much ends at the end. */
        const val TO_THE_END = 100_000f

        /** Room for rounding. */
        const val ONE_PIXEL = 1f

        const val HOUR = 3_600_000L

        // Test texts only, obviously not real entries.
        const val LAST_ENTRY_TEXT = "Test entry 1"
        const val LONG_ENTRY_TEXT =
            "Test entry 5 is a long one, so its preview takes both lines and ends with an ellipsis."

        /**
         * Three days as the ViewModel gives them, newest first. The first card has every
         * part a card can have in this task: two lines, a mood and the Private label.
         */
        val DAYS = listOf(
            JournalDay(
                date = LocalDate.ofEpochDay(2),
                label = DayLabel.Today,
                entries = listOf(
                    entry(number = 5, text = LONG_ENTRY_TEXT, mood = 5, isPrivate = true),
                    entry(number = 4),
                ),
            ),
            JournalDay(
                date = LocalDate.ofEpochDay(1),
                label = DayLabel.Yesterday,
                entries = listOf(entry(number = 3)),
            ),
            JournalDay(
                date = LocalDate.ofEpochDay(0),
                label = DayLabel.Date,
                entries = listOf(entry(number = 2), entry(number = 1)),
            ),
        )

        fun entry(
            number: Int,
            text: String = "Test entry $number",
            mood: Int? = null,
            isPrivate: Boolean = false,
        ): JournalEntry =
            JournalEntry(
                id = "entry-$number",
                text = text,
                writtenAtEpochMillis = number * HOUR,
                isPrivate = isPrivate,
                mood = mood,
                createdAtEpochMillis = number * HOUR,
                updatedAtEpochMillis = number * HOUR,
            )
    }
}
