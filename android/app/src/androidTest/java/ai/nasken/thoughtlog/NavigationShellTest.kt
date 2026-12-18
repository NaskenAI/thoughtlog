package ai.nasken.thoughtlog

import ai.nasken.thoughtlog.ui.navigation.TestTags
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.Lifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The navigation shell on a device: the three tabs, Help and Back (task C2).
 * Screens are found by test tags, tabs and icons by the texts in strings.xml.
 */
@RunWith(AndroidJUnit4::class)
class NavigationShellTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun journalIsTheFirstTab() {
        enterMainArea()

        screen(TestTags.JOURNAL_SCREEN).assertIsDisplayed()
        screen(TestTags.BOTTOM_BAR).assertIsDisplayed()
        tab(R.string.nav_tab_journal).assertIsSelected()
        tab(R.string.nav_tab_summaries).assertIsNotSelected()
        tab(R.string.nav_tab_me).assertIsNotSelected()
    }

    @Test
    fun tappingATabShowsItsScreen() {
        enterMainArea()

        tab(R.string.nav_tab_summaries).performClick()
        screen(TestTags.SUMMARIES_SCREEN).assertIsDisplayed()
        tab(R.string.nav_tab_summaries).assertIsSelected()
        // The sentence of design doc section 13, typed here on purpose: the test fails when
        // the wording in strings.xml drifts.
        composeRule
            .onNodeWithText(
                "When you're ready, ThoughtLog can draft a short summary of your entries " +
                    "for you to check.",
            )
            .assertIsDisplayed()

        tab(R.string.nav_tab_me).performClick()
        screen(TestTags.ME_SCREEN).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.me_empty)).assertIsDisplayed()

        tab(R.string.nav_tab_journal).performClick()
        screen(TestTags.JOURNAL_SCREEN).assertIsDisplayed()
    }

    @Test
    fun helpOpensFromEachTabAndBackReturnsToThatTab() {
        enterMainArea()

        val tabsAndScreens = listOf(
            R.string.nav_tab_journal to TestTags.JOURNAL_SCREEN,
            R.string.nav_tab_summaries to TestTags.SUMMARIES_SCREEN,
            R.string.nav_tab_me to TestTags.ME_SCREEN,
        )
        for ((tabLabel, screenTag) in tabsAndScreens) {
            tab(tabLabel).performClick()
            helpIcon().performClick()
            screen(TestTags.HELP_SCREEN).assertIsDisplayed()
            screen(TestTags.BOTTOM_BAR).assertDoesNotExist()

            pressBack()
            screen(screenTag).assertIsDisplayed()
            tab(tabLabel).assertIsSelected()
        }
    }

    @Test
    fun helpBackArrowReturnsToTheTab() {
        enterMainArea()
        tab(R.string.nav_tab_summaries).performClick()

        helpIcon().performClick()
        composeRule.onNodeWithContentDescription(text(R.string.nav_back)).performClick()

        screen(TestTags.SUMMARIES_SCREEN).assertIsDisplayed()
        tab(R.string.nav_tab_summaries).assertIsSelected()
    }

    @Test
    fun helpShowsTheCrisisContacts() {
        enterMainArea()

        helpIcon().performClick()

        screen(TestTags.HELP_SCREEN).assertIsDisplayed()
        // Typed here from design doc section 11 on purpose: the test fails when the heading,
        // a number or the closing line in strings.xml drifts.
        composeRule.onNodeWithText("Need to talk to someone now?").assertIsDisplayed()
        composeRule.onNodeWithText("Tele-MANAS 14416 (free, 24 hours)").assertIsDisplayed()
        composeRule.onNodeWithText("Emergency 112").assertIsDisplayed()
        composeRule
            .onNodeWithText(
                "You can also tell your therapist at your next session or call your clinic.",
            )
            .assertIsDisplayed()
    }

    @Test
    fun backOnSummariesOrMeGoesToJournal() {
        enterMainArea()

        tab(R.string.nav_tab_summaries).performClick()
        pressBack()
        screen(TestTags.JOURNAL_SCREEN).assertIsDisplayed()
        tab(R.string.nav_tab_journal).assertIsSelected()

        // Summaries is not kept under Me: Back goes straight to Journal.
        tab(R.string.nav_tab_summaries).performClick()
        tab(R.string.nav_tab_me).performClick()
        pressBack()
        screen(TestTags.JOURNAL_SCREEN).assertIsDisplayed()
    }

    @Test
    fun backOnJournalLeavesTheApp() {
        enterMainArea()

        pressBack()

        // Android 8 destroys the activity, Android 16 only moves it to the background.
        // Both mean the app was left, and in both the activity is no longer started.
        composeRule.waitUntil(timeoutMillis = 5_000) { !activityIsStarted() }
        assertFalse(activityIsStarted())
    }

    @Test
    fun selectedTabSurvivesRotation() {
        enterMainArea()
        tab(R.string.nav_tab_summaries).performClick()

        // recreate() destroys and rebuilds the activity, as a rotation does.
        composeRule.activityRule.scenario.recreate()

        screen(TestTags.SUMMARIES_SCREEN).assertIsDisplayed()
        tab(R.string.nav_tab_summaries).assertIsSelected()
    }

    @Test
    fun journalListPositionSurvivesTabSwitchAndRotation() {
        enterMainArea()
        val oldestNote = "Note 1"

        try {
            for (number in 1..NOTE_COUNT) {
                composeRule.onNode(hasSetTextAction()).performTextInput("Note $number")
                composeRule.onNodeWithText(text(R.string.journal_save)).performClick()
            }
            // Go to the top of the list first. The list has item keys, so it keeps the entry
            // that was first on screen in its place: a new entry goes above the visible part,
            // and after the saves the list still shows the oldest notes.
            composeRule.onNode(hasScrollToNodeAction()).performScrollToIndex(0)
            composeRule.onNodeWithText("Note $NOTE_COUNT").assertIsDisplayed()
            // At the top the oldest entry must be below the screen edge. If it is not, the
            // list is too short for this test to prove anything.
            assertFalse(isOnScreen(oldestNote))

            composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(oldestNote))
            composeRule.onNodeWithText(oldestNote).assertIsDisplayed()

            tab(R.string.nav_tab_summaries).performClick()
            tab(R.string.nav_tab_journal).performClick()
            composeRule.onNodeWithText(oldestNote).assertIsDisplayed()

            composeRule.activityRule.scenario.recreate()
            composeRule.onNodeWithText(oldestNote).assertIsDisplayed()
        } finally {
            // The journal store is one object for the whole test run. Leave it empty also
            // when a check above fails, or JournalFlowTest fails after this test.
            deleteAllEntries()
        }
        composeRule.onNodeWithText(text(R.string.journal_empty)).assertIsDisplayed()
    }

    /** Welcome -> Lock -> the main area with the tabs. */
    private fun enterMainArea() {
        composeRule.onNodeWithText(text(R.string.onboarding_continue)).performClick()
        composeRule.onNodeWithText(text(R.string.lock_unlock)).performClick()
    }

    /** A tab's label is also its screen's title, so the text alone would match two nodes. */
    private fun tab(labelId: Int): SemanticsNodeInteraction =
        composeRule.onNode(hasText(text(labelId)) and isSelectable())

    private fun screen(tag: String): SemanticsNodeInteraction = composeRule.onNodeWithTag(tag)

    private fun helpIcon(): SemanticsNodeInteraction =
        composeRule.onNodeWithContentDescription(text(R.string.nav_open_help))

    /**
     * System Back, sent through the activity's back dispatcher on the UI thread. This is the
     * path a real Back press takes inside the app. Espresso's pressBack() is not used: it first
     * waits for the app window to have focus, and on the API 36 emulator it gave up on that in
     * two of three runs.
     */
    private fun pressBack() {
        // Let the last tap finish first. The navigation library switches its Back handling on
        // or off when the screen is drawn again, so a Back sent too early would leave the app.
        composeRule.waitForIdle()
        composeRule.activityRule.scenario.onActivity { activity ->
            activity.onBackPressedDispatcher.onBackPressed()
        }
        composeRule.waitForIdle()
    }

    private fun activityIsStarted(): Boolean =
        composeRule.activityRule.scenario.state.isAtLeast(Lifecycle.State.STARTED)

    private fun isOnScreen(text: String): Boolean {
        val exists = composeRule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        return exists && composeRule.onNodeWithText(text).isDisplayed()
    }

    private fun deleteAllEntries() {
        val deleteLabelStart = text(R.string.journal_delete_entry_from).substringBefore("%1\$s")
        var deleted = 0
        while (deleteButtons(deleteLabelStart).fetchSemanticsNodes().isNotEmpty()) {
            // A wrong tap must not loop for ever.
            assertTrue("More Delete taps than entries", deleted < NOTE_COUNT)
            // Go to the top first, so the first Delete button is fully on screen.
            composeRule.onNode(hasScrollToNodeAction()).performScrollToIndex(0)
            deleteButtons(deleteLabelStart).onFirst().performClick()
            deleted++
        }
    }

    private fun deleteButtons(labelStart: String) =
        composeRule.onAllNodesWithContentDescription(labelStart, substring = true)

    private fun text(id: Int): String = composeRule.activity.getString(id)

    private companion object {
        const val NOTE_COUNT = 12
    }
}
