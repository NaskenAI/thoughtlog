package ai.nasken.thoughtlog

import ai.nasken.thoughtlog.ui.navigation.TestTags
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.IntSize
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

/**
 * The Journal home on a device (task D3, design doc section 5): the entries under their day
 * headers, newest first; the chooser behind New entry; the button that shrinks while the list
 * scrolls down. Where a test needs entries of certain days, it puts them into the database
 * before the Journal opens. The words of the design doc are typed here on purpose. All entry
 * texts are test texts.
 */
@RunWith(AndroidJUnit4::class)
class JournalHomeTest {
    @get:Rule(order = 0)
    val clearStoredData = ClearStoredDataRule()

    @get:Rule(order = 1)
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun entriesStandUnderTheirDaysNewestFirst() {
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val startOfToday = today.atStartOfDay(zone).toInstant().toEpochMilli()
        val olderDay = today.minusDays(DAYS_BACK)
        val noonOfOlderDay = olderDay.atTime(NOON, 0).atZone(zone).toInstant().toEpochMilli()
        // Not in the order of the Journal: the Journal sorts them.
        storeEntries(
            listOf(
                testEntry(YESTERDAY, writtenAt = startOfToday - MINUTE),
                testEntry(TODAY_LATER, writtenAt = startOfToday + MINUTE),
                testEntry(OLDER_DAY, writtenAt = noonOfOlderDay),
                testEntry(TODAY_EARLIER, writtenAt = startOfToday),
            ),
        )

        composeRule.completeOnboarding()
        composeRule.waitUntilShown(TODAY_LATER)

        // Design doc section 5: "Today · 3 entries", then "Yesterday", then the date. The date
        // is written by the phone, so the test asks only for its day and its month.
        val month = olderDay.month.getDisplayName(TextStyle.SHORT, Locale.getDefault())
        val olderHeader = composeRule.onNode(
            isHeading() and hasText("\u00B7 1 entry", substring = true) and
                hasText(month, substring = true) and
                hasText(olderDay.dayOfMonth.toString(), substring = true),
        )
        val fromTheTop = listOf(
            composeRule.onNodeWithText("Today \u00B7 2 entries"),
            composeRule.onNodeWithText(TODAY_LATER),
            composeRule.onNodeWithText(TODAY_EARLIER),
            composeRule.onNodeWithText("Yesterday \u00B7 1 entry"),
            composeRule.onNodeWithText(YESTERDAY),
            olderHeader,
            composeRule.onNodeWithText(OLDER_DAY),
        ).map { it.assertIsDisplayed().fetchSemanticsNode().boundsInRoot.top }
        assertEquals("headers and entries from the top", fromTheTop.sorted(), fromTheTop)
    }

    /**
     * Design doc section 5 shows three choices and a PDF link. Task document D3: only Write
     * works in this task set, so the others are hidden and not shown as controls that do
     * nothing.
     */
    @Test
    fun newEntryOpensTheChooserWithOnlyWrite() {
        composeRule.completeOnboarding()

        newEntryButton().performClick()

        writeChoice().assertIsDisplayed()
        listOf("Photo of a page", "Voice note", "Or upload a PDF").forEach { name ->
            composeRule.onNodeWithText(name).assertDoesNotExist()
        }
    }

    @Test
    fun theOpenChooserSurvivesARotation() {
        composeRule.completeOnboarding()
        newEntryButton().performClick()
        writeChoice().assertIsDisplayed()

        // recreate() destroys and rebuilds the activity, as a rotation does.
        composeRule.activityRule.scenario.recreate()

        writeChoice().assertIsDisplayed()
    }

    @Test
    fun theChooserIsGoneWhenThePatientComesBackFromWrite() {
        composeRule.completeOnboarding()
        composeRule.openWrite()
        composeRule.onNodeWithTag(TestTags.WRITE_SCREEN).assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Close new entry").performClick()

        composeRule.waitUntilScreenShown(TestTags.JOURNAL_SCREEN)
        composeRule.onNodeWithTag(TestTags.JOURNAL_SCREEN).assertIsDisplayed()
        composeRule.onNodeWithText("Type your thoughts").assertDoesNotExist()
    }

    /**
     * Design doc section 5: the extended button shrinks to the round button while the list
     * scrolls down. The test swipes with a finger, as a patient does: a jump to a place in
     * the list is no scroll down.
     */
    @Test
    fun theNewEntryButtonShrinksWhileTheListScrollsDown() {
        storeEntries((1..NOTE_COUNT).map { number -> testEntry("Note $number", number * 1_000L) })
        composeRule.completeOnboarding()
        composeRule.waitUntilShown("Note $NOTE_COUNT")
        val withWords = buttonSize()
        assertTrue("the button does not show its words", withWords.width > withWords.height)

        list().performTouchInput { swipeUp() }

        val round = buttonSize()
        assertEquals("the round button is as wide as it is high", round.height, round.width)
        assertTrue("the button did not shrink", round.width < withWords.width)

        // A scroll back up brings the words back.
        list().performTouchInput { swipeDown() }

        assertEquals(withWords, buttonSize())
    }

    private fun newEntryButton(): SemanticsNodeInteraction =
        composeRule.onNodeWithContentDescription("New entry")

    /** The one row of the chooser: its name and the line under it, as one button. */
    private fun writeChoice(): SemanticsNodeInteraction =
        composeRule.onNode(hasText("Write") and hasText("Type your thoughts") and hasClickAction())

    /** The list is the only node that can scroll to an index. */
    private fun list(): SemanticsNodeInteraction = composeRule.onNode(hasScrollToIndexAction())

    /** The button's size once it stands still. */
    private fun buttonSize(): IntSize {
        composeRule.waitForIdle()
        return newEntryButton().assertIsDisplayed().fetchSemanticsNode().size
    }

    private companion object {
        // Test texts only, obviously not real entries.
        const val TODAY_LATER = "Test entry: today, later"
        const val TODAY_EARLIER = "Test entry: today, earlier"
        const val YESTERDAY = "Test entry: yesterday"
        const val OLDER_DAY = "Test entry: an older day"

        const val MINUTE = 60_000L
        const val NOON = 12

        /** Far enough back to be neither "Today" nor "Yesterday". */
        const val DAYS_BACK = 40L

        /** More cards than a phone screen shows at once, so the list can scroll. */
        const val NOTE_COUNT = 20
    }
}
