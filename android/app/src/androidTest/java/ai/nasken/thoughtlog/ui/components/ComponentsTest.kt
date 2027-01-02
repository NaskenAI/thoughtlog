package ai.nasken.thoughtlog.ui.components

import ai.nasken.thoughtlog.ui.theme.ThoughtLogTheme
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * What the components of task C1 do, on a device. The texts are typed here on purpose: a test
 * fails when the wording in strings.xml drifts from the design doc. Entry texts are test text.
 */
@RunWith(AndroidJUnit4::class)
class ComponentsTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun chooserWithOnlyWriteShowsOnlyWrite() {
        composeRule.setContent {
            ThoughtLogTheme { EntryChooserContent(onWrite = {}) }
        }

        composeRule.onNodeWithText("Write").assertIsDisplayed()
        listOf("Photo of a page", "Voice note", "Or upload a PDF").forEach { name ->
            composeRule.onNodeWithText(name).assertDoesNotExist()
        }
    }

    @Test
    fun chooserWithEveryChoiceShowsThemTopToBottomInOrder() {
        composeRule.setContent {
            ThoughtLogTheme {
                EntryChooserContent(onWrite = {}, onPhoto = {}, onVoice = {}, onUploadPdf = {})
            }
        }

        val names = listOf("Write", "Photo of a page", "Voice note", "Or upload a PDF")
        val tops = names.map { name ->
            composeRule.onNodeWithText(name).assertIsDisplayed().getBoundsInRoot().top
        }
        val inOrder = tops.zipWithNext().all { (above, below) -> above < below }
        assertTrue("Not top to bottom in this order: $names at $tops", inOrder)
    }

    @Test
    fun dayHeaderCountsTheEntries() {
        val count = mutableIntStateOf(1)
        composeRule.setContent {
            ThoughtLogTheme { DayHeader(title = "Today", count = count.intValue) }
        }

        composeRule.onNodeWithText("Today \u00B7 1 entry").assertIsDisplayed().assert(isHeading())
        count.intValue = 3
        composeRule.onNodeWithText("Today \u00B7 3 entries").assertIsDisplayed()
    }

    @Test
    fun newEntryButtonKeepsItsNameExpandedAndCollapsed() {
        val expanded = mutableStateOf(true)
        composeRule.setContent {
            ThoughtLogTheme { NewEntryButton(onClick = {}, expanded = expanded.value) }
        }

        composeRule.onNodeWithContentDescription("New entry").assertHasClickAction()
        expanded.value = false
        composeRule.onNodeWithContentDescription("New entry").assertHasClickAction()
    }

    @Test
    fun dialogButtonsCallTheirActions() {
        var confirmed = 0
        var dismissed = 0
        composeRule.setContent {
            ThoughtLogTheme {
                ConfirmationDialog(
                    title = "Delete this entry?",
                    text = "It will be removed from your journal and from any draft summary.",
                    confirmLabel = "Delete",
                    onConfirm = { confirmed++ },
                    onDismiss = { dismissed++ },
                    destructive = true,
                )
            }
        }

        composeRule.onNodeWithText("Delete").performClick()
        assertEquals(1, confirmed)
        assertEquals(0, dismissed)
        composeRule.onNodeWithText("Cancel").performClick()
        assertEquals(1, confirmed)
        assertEquals(1, dismissed)
    }

    @Test
    fun entryCardIsOneTapTargetWithAllItsTexts() {
        composeRule.setContent {
            ThoughtLogTheme {
                EntryCard(
                    type = EntryType.TYPED,
                    time = "9:40 pm",
                    preview = "Slept well.",
                    onClick = {},
                    isPrivate = true,
                )
            }
        }

        val targets = composeRule.onAllNodes(hasClickAction()).fetchSemanticsNodes()
        assertEquals(1, targets.size)
        val card = targets.single()
        val texts = card.config[SemanticsProperties.Text].joinToString(" ") { it.text }
        listOf("9:40 pm", "Typed", "Slept well.", "Private").forEach { part ->
            assertTrue("\"$part\" is not in \"$texts\"", texts.contains(part))
        }
        assertEquals("Open entry", card.config[SemanticsActions.OnClick].label)
    }

    /** The Journal until task D4: a card that opens nothing must not look like a button. */
    @Test
    fun entryCardWithoutATapActionIsOneItemAndNoButton() {
        composeRule.setContent {
            ThoughtLogTheme {
                EntryCard(
                    type = EntryType.TYPED,
                    time = "9:40 pm",
                    preview = "Slept well.",
                    mood = "Okay",
                    isPrivate = true,
                )
            }
        }

        assertEquals(0, composeRule.onAllNodes(hasClickAction()).fetchSemanticsNodes().size)
        // Still one item for TalkBack, with every text of the card.
        val card = composeRule.onNodeWithText("Slept well.").fetchSemanticsNode()
        val texts = card.config[SemanticsProperties.Text].joinToString(" ") { it.text }
        listOf("9:40 pm", "Typed", "Slept well.", "Okay", "Private").forEach { part ->
            assertTrue("\"$part\" is not in \"$texts\"", texts.contains(part))
        }
    }
}
