package ai.nasken.thoughtlog

import ai.nasken.thoughtlog.feature.journal.TextStatus
import ai.nasken.thoughtlog.feature.journal.WriteDialog
import ai.nasken.thoughtlog.feature.journal.WriteScreen
import ai.nasken.thoughtlog.feature.journal.WriteUiState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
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
 * dialogs and are not checked here (README, "Known gaps"). A dialog is a window of its own: it
 * has the font scale of the case, but the width of the test phone, not of the frame.
 */
@RunWith(AndroidJUnit4::class)
class WriteLargeFontTest {
    @get:Rule
    val composeRule = createComposeRule()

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
     * Shows every case, one after the other, and collects what [check] finds. A test can set
     * its content only once, so the case is a state that the content follows.
     */
    private fun showEach(check: (Case) -> List<String>): List<String> {
        val current = mutableStateOf(CASES.first())
        composeRule.setContent {
            val case = current.value
            // key: a new case starts from nothing, also the text of the field.
            key(case) {
                SmallPhone(fontScale = case.fontScale) {
                    WriteScreen(
                        uiState = case.uiState,
                        text = remember { TextFieldState(case.text) },
                        textStatus = TextStatus.of(case.text),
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
            }
        }
        return CASES.flatMap { case ->
            current.value = case
            composeRule.waitForIdle()
            check(case).map { "$case: $it" }
        }
    }

    /** True when at least one node with exactly this [text] is on screen. */
    private fun isOnScreen(text: String): Boolean {
        val nodes = composeRule.onAllNodesWithText(text)
        return nodes.fetchSemanticsNodes().indices.any { nodes[it].isDisplayed() }
    }

    /** One state of the screen at one font scale, with a name for the failure messages. */
    private class Case(
        val name: String,
        val fontScale: Float,
        val uiState: WriteUiState,
        val text: String,
        /** The words on the Mood chip in this state. */
        val moodChip: String,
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
