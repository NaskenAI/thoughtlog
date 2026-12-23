package ai.nasken.thoughtlog

import ai.nasken.thoughtlog.ui.navigation.TestTags
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The Write screen on a device (task D3, design doc section 6.1): Save, the discard prompt,
 * the limit of 10,000 characters, Mood and Keep private, the date and time pickers, and the
 * entry and the unsaved draft after the app's screen was closed and started again.
 *
 * The words of the design doc are typed here on purpose: a test fails when the wording in
 * strings.xml drifts. So are the proposed words (docs/questions-android.md, rows 33 and 35).
 * The tests type through Compose's test hooks, so nothing depends on the keyboard app. One
 * test looks at the on-screen keyboard itself; it is skipped where the phone keeps it away.
 * All entry texts are test texts.
 */
@RunWith(AndroidJUnit4::class)
class WriteFlowTest {
    @get:Rule(order = 0)
    val clearStoredData = ClearStoredDataRule()

    @get:Rule(order = 1)
    val composeRule = createAndroidComposeRule<MainActivity>()

    /** The app's screen after [restartTheApp]. */
    private var restarted: ActivityScenario<MainActivity>? = null

    @After
    fun closeTheRestartedApp() {
        restarted?.close()
    }

    @Test
    fun writeIsAFullScreenEditorWithoutTheTabBar() {
        composeRule.completeOnboarding()

        composeRule.openWrite()

        composeRule.onNodeWithTag(TestTags.WRITE_SCREEN).assertIsDisplayed()
        composeRule.onNodeWithTag(TestTags.BOTTOM_BAR).assertDoesNotExist()
        composeRule.onNode(hasText("New entry") and isHeading()).assertIsDisplayed()
        composeRule.onNodeWithText("Write anything. One line is enough.").assertIsDisplayed()
        // The patient can type at once.
        field().assertIsFocused()
        // Design doc: Save is on once there is text.
        save().assertIsNotEnabled()
        dateLine().assert(hasText("Today, ", substring = true))
        composeRule.onNodeWithText("Mood").assertIsDisplayed()
        keepPrivate().assertIsDisplayed().assertIsNotSelected()
    }

    /**
     * The keyboard opens with the Write screen, every time. The chooser sheet is a window of
     * its own: on the Android 8 emulator the keyboard stayed away in about one of ten openings
     * as long as the screen asked for it only once. Hence ten openings.
     */
    @Test
    fun theKeyboardOpensEveryTimeWriteOpens() {
        assumeTrue(
            "this device keeps the on-screen keyboard away",
            composeRule.onScreenKeyboardShows(),
        )
        composeRule.completeOnboarding()

        repeat(OPENINGS) {
            composeRule.openWrite()
            composeRule.waitUntil(KEYBOARD_TIMEOUT_MILLIS) { composeRule.keyboardHeight() > 0 }

            // Nothing was typed, so Close asks nothing. The keyboard of this opening must be
            // gone before the next opening is looked at.
            close().performClick()
            composeRule.waitUntilScreenShown(TestTags.JOURNAL_SCREEN)
            composeRule.waitUntil(KEYBOARD_TIMEOUT_MILLIS) { composeRule.keyboardHeight() == 0 }
        }
    }

    /** TalkBack names the action and its object (the proposed labels of row 33). */
    @Test
    fun theControlsOfWriteHaveTalkBackLabels() {
        composeRule.completeOnboarding()

        composeRule.openWrite()

        close().assertIsDisplayed()
        save().assert(hasContentDescription("Save entry"))
        composeRule.onNodeWithContentDescription("Open Help").assertIsDisplayed()
        assertEquals("Change date and time", clickLabel(dateLine()))
        assertEquals("Choose mood", clickLabel(composeRule.onNodeWithText("Mood")))
    }

    @Test
    fun saveGoesBackToTheJournalWhichSaysSaved() {
        composeRule.completeOnboarding()
        composeRule.openWrite()

        composeRule.typeEntry(ENTRY)
        save().assertIsEnabled().performClick()

        // Design doc section 6.1: back on the Journal with the snackbar "Saved".
        composeRule.waitUntilShown("Saved")
        composeRule.onNodeWithTag(TestTags.JOURNAL_SCREEN).assertIsDisplayed()
        composeRule.onNodeWithTag(TestTags.BOTTOM_BAR).assertIsDisplayed()
        composeRule.waitUntilShown(ENTRY)
        // Design doc section 5: the card says the time and "Typed", under its day.
        composeRule
            .onNode(hasText(ENTRY) and hasText("\u00B7 Typed", substring = true))
            .assertIsDisplayed()
        composeRule.onNodeWithText("Today \u00B7 1 entry").assertIsDisplayed()

        // The saved text is no draft any more: the next entry starts empty.
        composeRule.openWrite()
        composeRule.onNodeWithText("Write anything. One line is enough.").assertIsDisplayed()
        save().assertIsNotEnabled()
    }

    @Test
    fun closeWithoutTextGoesBackWithoutAsking() {
        composeRule.completeOnboarding()
        composeRule.openWrite()

        close().performClick()

        composeRule.waitUntilScreenShown(TestTags.JOURNAL_SCREEN)
        composeRule.onNodeWithTag(TestTags.JOURNAL_SCREEN).assertIsDisplayed()
        composeRule.onNodeWithText(DISCARD_TITLE).assertDoesNotExist()
    }

    @Test
    fun closeWithTextAsksAndKeepWritingKeepsTheText() {
        composeRule.completeOnboarding()
        composeRule.openWrite()
        composeRule.typeEntry(ENTRY)

        close().performClick()

        composeRule.onNodeWithText(DISCARD_TITLE).assertIsDisplayed()
        composeRule.onNodeWithText("What you wrote will not be saved.").assertIsDisplayed()
        composeRule.onNodeWithText("Discard").assertIsDisplayed()
        composeRule.onNodeWithText("Keep writing").performClick()

        composeRule.onNodeWithText(DISCARD_TITLE).assertDoesNotExist()
        composeRule.onNodeWithTag(TestTags.WRITE_SCREEN).assertIsDisplayed()
        field().assert(hasText(ENTRY))
    }

    @Test
    fun discardThrowsTheTextAway() {
        composeRule.completeOnboarding()
        composeRule.openWrite()
        composeRule.typeEntry(ENTRY)

        close().performClick()
        composeRule.onNodeWithText("Discard").performClick()

        // Back on the Journal, and no entry was saved.
        composeRule.waitUntilShown(appString(R.string.journal_empty))
        composeRule.onNodeWithTag(TestTags.JOURNAL_SCREEN).assertIsDisplayed()
        // No draft is left either: the next entry starts empty.
        composeRule.openWrite()
        composeRule.onNodeWithText("Write anything. One line is enough.").assertIsDisplayed()
        save().assertIsNotEnabled()
    }

    /** Design doc section 6.1 says it for Close; the phone's Back must not lose text either. */
    @Test
    fun theBackButtonOfThePhoneAsksLikeClose() {
        composeRule.completeOnboarding()
        composeRule.openWrite()
        composeRule.typeEntry(ENTRY)

        pressBack()

        composeRule.onNodeWithText(DISCARD_TITLE).assertIsDisplayed()
        composeRule.onNodeWithTag(TestTags.WRITE_SCREEN).assertIsDisplayed()
        composeRule.onNodeWithText("Keep writing").performClick()
        field().assert(hasText(ENTRY))
    }

    /**
     * The limit is 10,000 characters (docs/questions-android.md, row 2). How characters are
     * counted (accents, emoji) is in the JVM tests of EntryText.
     */
    @Test
    fun overTheLimitSaveIsOffAndASentenceSaysWhy() {
        composeRule.completeOnboarding()
        composeRule.openWrite()

        // 2,000 times five characters, and one more.
        composeRule.typeEntry("Test ".repeat(2_000) + "x")

        save().assertIsNotEnabled()
        composeRule.onNodeWithText(ONE_OVER_THE_LIMIT).assertIsDisplayed()

        // Exactly at the limit Save is on, and the counter says that nothing is left.
        field().performTextReplacement("Test ".repeat(2_000))

        save().assertIsEnabled()
        composeRule.onNodeWithText("0 characters left").assertIsDisplayed()
        composeRule.onNodeWithText(ONE_OVER_THE_LIMIT).assertDoesNotExist()
    }

    @Test
    fun moodAndKeepPrivateShowOnTheSavedEntry() {
        composeRule.completeOnboarding()
        composeRule.openWrite()
        composeRule.typeEntry(ENTRY)

        // The two chips stand above the keyboard and move with it: press(), not a touch.
        composeRule.onNodeWithText("Mood").press()
        // The five words of the mood scale, lowest first, and the way to take a mood off.
        listOf("Very low", "Low", "Okay", "Good", "Very good", "No mood").forEach { word ->
            moodChoice(word).assertIsDisplayed()
        }
        moodChoice("No mood").assertIsSelected()
        moodChoice("Good").performClick()
        composeRule.onNodeWithText("Mood: Good").assertIsDisplayed()

        keepPrivate().press()
        keepPrivate().assertIsSelected()

        composeRule.saveWrittenEntry()
        composeRule.waitUntilShown(ENTRY)
        // One card with the text, the mood word and the Private label.
        composeRule
            .onNode(hasText(ENTRY) and hasText("Good") and hasText("Private"))
            .assertIsDisplayed()
    }

    @Test
    fun aChosenMoodCanBeTakenOffAgain() {
        composeRule.completeOnboarding()
        composeRule.openWrite()

        composeRule.onNodeWithText("Mood").press()
        moodChoice("Okay").performClick()
        composeRule.onNodeWithText("Mood: Okay").press()
        moodChoice("Okay").assertIsSelected()
        moodChoice("No mood").performClick()

        composeRule.onNodeWithText("Mood").assertIsDisplayed()
        composeRule.onNodeWithText("Mood: Okay").assertDoesNotExist()
    }

    /**
     * "Change" opens Material's date picker and then its time picker. The two titles are
     * Material's own words (material3 1.4.0). Choosing another day and a time in the future
     * is in the JVM tests of the ViewModel: a test on a device cannot name another day in
     * Material's calendar without depending on today's date.
     */
    @Test
    fun changeOpensTheDatePickerAndThenTheTimePicker() {
        composeRule.completeOnboarding()
        composeRule.openWrite()

        dateLine().performClick()

        // Today is chosen in the date picker: OK goes on to the time.
        composeRule.onNodeWithText("Select date").assertIsDisplayed()
        composeRule.onNodeWithText("OK").performClick()
        // The time picker starts at the time of the line. That moment has passed, so OK
        // takes it.
        composeRule.onNodeWithText("Select Time").assertIsDisplayed()
        composeRule.onNodeWithText("OK").performClick()

        composeRule.onNodeWithText("OK").assertDoesNotExist()
        dateLine().assert(hasText("Today, ", substring = true))
    }

    @Test
    fun helpFromWriteComesBackToTheTypedText() {
        composeRule.completeOnboarding()
        composeRule.openWrite()
        composeRule.typeEntry(ENTRY)

        composeRule.onNodeWithContentDescription("Open Help").performClick()
        composeRule.onNodeWithTag(TestTags.HELP_SCREEN).assertIsDisplayed()
        composeRule.onNodeWithContentDescription(appString(R.string.nav_back)).performClick()

        composeRule.onNodeWithTag(TestTags.WRITE_SCREEN).assertIsDisplayed()
        field().assert(hasText(ENTRY))
    }

    @Test
    fun theTextAndTheOpenDialogSurviveARotation() {
        composeRule.completeOnboarding()
        composeRule.openWrite()
        composeRule.typeEntry(ENTRY)
        close().performClick()
        composeRule.onNodeWithText(DISCARD_TITLE).assertIsDisplayed()

        // recreate() destroys and rebuilds the activity, as a rotation does.
        composeRule.activityRule.scenario.recreate()

        composeRule.onNodeWithText(DISCARD_TITLE).assertIsDisplayed()
        composeRule.onNodeWithText("Keep writing").performClick()
        field().assert(hasText(ENTRY))
    }

    /**
     * Task D3, "Done when": entries and unsaved drafts survive an app restart. The test closes
     * the app's screen and starts it again: every screen and every ViewModel is new, so what
     * shows afterwards was read from the database. It cannot end the app's process, because
     * the test runs inside it; that the database file keeps its rows when it is closed and
     * opened again is in ThoughtLogDatabaseTest.
     */
    @Test
    fun anEntryAndTheUnsavedDraftAreStillThereAfterTheAppWasClosed() {
        composeRule.completeOnboarding()
        composeRule.saveEntry(ENTRY)
        composeRule.openWrite()
        composeRule.typeEntry(DRAFT)

        restartTheApp()

        // Task set 1 stores no onboarding state yet (task D1 does): the app starts at Welcome.
        composeRule.completeOnboarding()
        composeRule.waitUntilShown(ENTRY)
        composeRule.onNodeWithText(ENTRY).assertIsDisplayed()
        composeRule.onNodeWithText("Today \u00B7 1 entry").assertIsDisplayed()
        composeRule.openWrite()
        field().assert(hasText(DRAFT))
        save().assertIsEnabled()
    }

    /** Ends the app's screen (its activity is finished and destroyed) and starts it again. */
    private fun restartTheApp() {
        // close() ends the activity and waits until Android has destroyed it.
        composeRule.activityRule.scenario.close()
        restarted = ActivityScenario.launch(MainActivity::class.java)
    }

    private fun field(): SemanticsNodeInteraction = composeRule.onNode(hasSetTextAction())

    private fun save(): SemanticsNodeInteraction = composeRule.onNodeWithText("Save")

    private fun close(): SemanticsNodeInteraction =
        composeRule.onNodeWithContentDescription("Close new entry")

    /** The line "Today, 9:40 pm · Change": one tap target with both texts. */
    private fun dateLine(): SemanticsNodeInteraction =
        composeRule.onNode(hasText("Change") and hasClickAction())

    private fun keepPrivate(): SemanticsNodeInteraction =
        composeRule.onNodeWithText("Keep private")

    /** A row of the mood dialog. The chip on the screen has the word too, but is no choice. */
    private fun moodChoice(word: String): SemanticsNodeInteraction =
        composeRule.onNode(hasText(word) and isSelectable())

    /** What TalkBack says a tap on the control does. */
    private fun clickLabel(control: SemanticsNodeInteraction): String? =
        control.fetchSemanticsNode().config[SemanticsActions.OnClick].label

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

    private companion object {
        // Test texts only, obviously not real entries.
        const val ENTRY = "Test entry: a walk by the lake"
        const val DRAFT = "Test draft: tea on the balcony"

        const val DISCARD_TITLE = "Discard this entry?"
        const val ONE_OVER_THE_LIMIT =
            "This entry is 1 character over the limit of 10,000. Shorten it to save."

        const val OPENINGS = 10
        const val KEYBOARD_TIMEOUT_MILLIS = 10_000L
    }
}
