package ai.nasken.thoughtlog

import ai.nasken.thoughtlog.feature.journal.TextStatus
import ai.nasken.thoughtlog.feature.journal.WriteDialog
import ai.nasken.thoughtlog.feature.journal.WriteScreen
import ai.nasken.thoughtlog.feature.journal.WriteUiState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The Write screen in the frame of a small phone (360 x 640 dp) at 100% and at 200% font, in
 * every state that adds a text: empty, with a mood and Keep private, near the limit, over the
 * limit, and with the discard dialog and the mood dialog open. Design doc section 15: nothing
 * is cut off at 200%, and every tap target is at least 48 dp.
 *
 * The screen is shown alone, without its Route: no keyboard opens, so the frame is the room
 * the screen has when the keyboard is closed. The date and time pickers are Material's own
 * dialogs; no test here looks for cut-off text in them (README, "Known gaps"). A dialog is a
 * window of its own: it takes its font size and its width from the test phone, not from the
 * case and its frame. So a dialog case shows the dialog at the font size of the test phone,
 * also where the case says 200%.
 *
 * One test uses a lower frame: the room an open keyboard leaves of that phone. One measures
 * the time picker with our sentence under it.
 */
@RunWith(AndroidJUnit4::class)
class WriteLargeFontTest {
    @get:Rule
    val composeRule = createComposeRule()

    /** In the dialog that is open. The screen under it has controls of its own. */
    private val inTheDialog = hasAnyAncestor(isDialog())

    /**
     * The button in the corner of the time picker, which changes the clock face for two fields
     * to type into. Its label is Material's own, so the button is found as the only one in the
     * dialog that has no words.
     */
    private val theButtonWithoutWords = inTheDialog and
        SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button) and
        SemanticsMatcher.keyNotDefined(SemanticsProperties.Text)

    @Test
    fun noTextOfTheWriteScreenIsCutOff() {
        val problems = showEach {
            composeRule.textsNotWhole() + composeRule.textsHiddenInPart()
        }

        assertEquals(emptyList<String>(), problems)
    }

    @Test
    fun everyControlOfTheWriteScreenIsOnScreen() {
        val problems = showEach { case ->
            val controls = listOf(
                appString(R.string.write_title),
                appString(R.string.write_save),
                appString(R.string.write_change),
                appString(R.string.write_keep_private),
                case.moodChip,
            )
            controls.filterNot { isOnScreen(it) }.map { "\"$it\" is not on screen" }
        }

        assertEquals(emptyList<String>(), problems)
    }

    @Test
    fun everyTapTargetIsAtLeast48Dp() {
        val problems = showEach { composeRule.smallTapTargets() }

        assertEquals(emptyList<String>(), problems)
    }

    /**
     * With the keyboard open the screen has less room ([ROOM_ABOVE_A_KEYBOARD]). At 200% font
     * the bar, the line with the day and the tool row need all of it. The page under the bar
     * scrolls then: the field still shows the test text whole, and the two chips under it can
     * be scrolled onto the screen.
     */
    @Test
    fun theFieldKeepsItsTextWholeWhereAKeyboardLeavesLittleRoom() {
        val aroundTheText = TextFieldDefaults.contentPaddingWithoutLabel().let { padding ->
            with(composeRule.density) {
                (padding.calculateTopPadding() + padding.calculateBottomPadding()).toPx()
            }
        }

        val problems = showEach(ABOVE_A_KEYBOARD) { case ->
            val field = composeRule.onNode(hasSetTextAction())
            field.performScrollTo()
            val fieldProblem = "the field does not show its text whole"
                .takeUnless { field.fetchSemanticsNode().showsItsTextWhole(aroundTheText) }
            val chips = listOf(case.moodChip, appString(R.string.write_keep_private))
            listOfNotNull(fieldProblem) +
                chips.filterNot { scrollsOntoTheScreen(it) }
                    .map { "\"$it\" cannot be scrolled onto the screen" }
        }

        assertEquals(emptyList<String>(), problems)
    }

    /**
     * Under Material's time picker stands our sentence about a time in the future. It wraps in
     * the picker's width: the dialog is as wide with the sentence as without it, as a clock
     * face and as the two fields to type into. (Left to itself the sentence widened the
     * dialog; at 200% font, to the width of the screen.)
     */
    @Test
    fun theSentenceAboutAFutureTimeDoesNotWidenTheTimePicker() {
        val timePicker = READY.copy(dialog = WriteDialog.Time)
        val uiState = mutableStateOf(timePicker)
        composeRule.setContent {
            SmallPhone(fontScale = 1f) { Screen(uiState.value, SHORT_TEXT) }
        }
        val sentence = appString(R.string.write_time_in_future)

        val clockFace = dialogWidth()
        uiState.value = timePicker.copy(timeInFuture = true)
        val clockFaceWithSentence = dialogWidth()
        assertTrue("the sentence is under the clock face", isOnScreen(sentence))

        composeRule.onNode(theButtonWithoutWords).press()
        val fieldsWithSentence = dialogWidth()
        assertTrue("the fields to type into show", isThere(inTheDialog and hasSetTextAction()))
        assertTrue("the sentence is under the fields", isThere(hasText(sentence)))
        uiState.value = timePicker
        val fields = dialogWidth()
        assertFalse("the sentence is gone", isThere(hasText(sentence)))

        assertEquals("as a clock face", clockFace, clockFaceWithSentence)
        assertEquals("as two fields", fields, fieldsWithSentence)
    }

    /**
     * Shows every case, one after the other, and collects what [check] finds. A test can set
     * its content only once, so the case is a state that the content follows.
     */
    private fun showEach(
        cases: List<Case> = CASES,
        check: (Case) -> List<String>,
    ): List<String> {
        val current = mutableStateOf(cases.first())
        composeRule.setContent {
            val case = current.value
            // key: a new case starts from nothing, also the text of the field.
            key(case) {
                SmallPhone(fontScale = case.fontScale, height = case.height) {
                    Screen(case.uiState, case.text)
                }
            }
        }
        return cases.flatMap { case ->
            current.value = case
            composeRule.waitForIdle()
            check(case).map { "$case: $it" }
        }
    }

    /** The Write screen in one state, with nothing behind its controls. */
    @Composable
    private fun Screen(
        uiState: WriteUiState,
        text: String,
    ) {
        WriteScreen(
            uiState = uiState,
            text = remember { TextFieldState(text) },
            textStatus = TextStatus.of(text),
            onClose = {},
            onSave = {},
            onHelp = {},
            onChangeTime = {},
            onMood = {},
            onPrivateChanged = {},
            onMoodChosen = {},
            onDateChosen = {},
            onTimeChosen = { _, _ -> },
            onDiscard = {},
            onDialogDismissed = {},
        )
    }

    /** The width of the open dialog in pixels, once the screen is at rest. */
    private fun dialogWidth(): Int {
        composeRule.waitForIdle()
        return composeRule.onNode(isDialog()).fetchSemanticsNode().size.width
    }

    /** True when a node like this is in one of the windows, on screen or not. */
    private fun isThere(matcher: SemanticsMatcher): Boolean =
        composeRule.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()

    /** True when at least one node with exactly this [text] is on screen. */
    private fun isOnScreen(text: String): Boolean {
        val nodes = composeRule.onAllNodesWithText(text)
        return nodes.fetchSemanticsNodes().indices.any { nodes[it].isDisplayed() }
    }

    /** True when the control with these [words] is all on screen after a scroll to it. */
    private fun scrollsOntoTheScreen(words: String): Boolean {
        val control = composeRule.onNodeWithText(words)
        control.performScrollTo()
        return control.fetchSemanticsNode().isWhole()
    }

    /** One state of the screen at one font scale, with a name for the failure messages. */
    private class Case(
        val name: String,
        val fontScale: Float,
        val uiState: WriteUiState,
        val text: String,
        /** The words on the Mood chip in this state. */
        val moodChip: String,
        /** The room the screen has: all of the small phone, or what a keyboard leaves. */
        val height: Dp = SMALL_PHONE_HEIGHT,
    ) {
        override fun toString(): String = "$name, font ${(fontScale * PERCENT).toInt()}%"
    }

    private companion object {
        const val PERCENT = 100

        // Test texts only, obviously not real entries. Words with spaces, so no line has
        // to end inside a word.
        const val SHORT_TEXT = "Test entry: a walk by the lake"

        /** 9,990 characters: the counter shows, with 10 left. */
        val NEAR_THE_LIMIT = "Test ".repeat(1_998)

        /** 10,001 characters: one over the limit. */
        val OVER_THE_LIMIT = "Test ".repeat(2_000) + "x"

        /** The screen once the draft was read; a time of day in 1970 for the date line. */
        val READY = WriteUiState(isLoading = false, writtenAtEpochMillis = 43_200_000L)

        /**
         * What a 640 dp high phone has left for a screen while the keyboard is open: 640 less
         * 24 for the status bar and about 300 for the keyboard with the navigation bar. An
         * estimate of the room, not a measured keyboard.
         */
        val ROOM_ABOVE_A_KEYBOARD = 316.dp

        /** The screen with the longest words in its tool row, in the room above a keyboard. */
        val ABOVE_A_KEYBOARD: List<Case> = listOf(1f, 2f).map { fontScale ->
            Case(
                name = "keyboard open",
                fontScale = fontScale,
                uiState = READY.copy(mood = 5, isPrivate = true),
                text = SHORT_TEXT,
                moodChip =
                    appString(R.string.write_mood_chosen, appString(R.string.mood_very_good)),
                height = ROOM_ABOVE_A_KEYBOARD,
            )
        }

        val CASES: List<Case> = listOf(1f, 2f).flatMap { fontScale ->
            val mood = appString(R.string.write_mood)
            // "Very good" is the longest of the five mood words.
            val veryGood =
                appString(R.string.write_mood_chosen, appString(R.string.mood_very_good))
            listOf(
                Case("empty", fontScale, READY, text = "", moodChip = mood),
                Case(
                    name = "mood and private",
                    fontScale = fontScale,
                    uiState = READY.copy(mood = 5, isPrivate = true),
                    text = SHORT_TEXT,
                    moodChip = veryGood,
                ),
                Case("near the limit", fontScale, READY, NEAR_THE_LIMIT, moodChip = mood),
                Case("over the limit", fontScale, READY, OVER_THE_LIMIT, moodChip = mood),
                Case(
                    name = "discard dialog",
                    fontScale = fontScale,
                    uiState = READY.copy(dialog = WriteDialog.Discard),
                    text = SHORT_TEXT,
                    moodChip = mood,
                ),
                Case(
                    name = "mood dialog",
                    fontScale = fontScale,
                    uiState = READY.copy(dialog = WriteDialog.Mood),
                    text = SHORT_TEXT,
                    moodChip = mood,
                ),
            )
        }
    }
}
