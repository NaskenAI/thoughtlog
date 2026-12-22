package ai.nasken.thoughtlog.ui.components

import ai.nasken.thoughtlog.gallery.GALLERY_SECTIONS
import ai.nasken.thoughtlog.gallery.GallerySection
import ai.nasken.thoughtlog.ui.theme.Sizes
import ai.nasken.thoughtlog.ui.theme.ThoughtLogTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Every section of the component gallery, in light and dark, at 100% and 200% font, in a 360 dp
 * wide frame (a small phone). It fails on text that is cut off, on a line that ends inside a
 * word, and on a tap target smaller than 48 x 48 dp, and every failure names the section, the
 * theme and the font scale.
 */
@RunWith(AndroidJUnit4::class)
class ComponentGalleryTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun everySectionFitsAndEveryTapTargetIsBigEnough() {
        val cases = GALLERY_SECTIONS.flatMap { section ->
            listOf(false, true).flatMap { dark ->
                listOf(1f, 2f).map { fontScale -> Case(section, dark, fontScale) }
            }
        }
        val current = mutableStateOf(cases.first())
        composeRule.setContent {
            val case = current.value
            // A plain font scale of 1 or 2, whatever the phone is set to.
            val density = Density(LocalDensity.current.density, case.fontScale)
            CompositionLocalProvider(LocalDensity provides density) {
                ThoughtLogTheme(darkTheme = case.dark) {
                    // As high as the section needs, even when that is more than the screen.
                    Box(
                        Modifier
                            .requiredWidth(FRAME_WIDTH)
                            .wrapContentHeight(align = Alignment.Top, unbounded = true),
                    ) {
                        case.section.content()
                    }
                }
            }
        }

        val problems = cases.flatMap { case ->
            current.value = case
            composeRule.waitForIdle()
            (textProblems() + smallTargets()).map { "$case: $it" }
        }
        assertTrue(problems.joinToString("\n"), problems.isEmpty())
    }

    /**
     * Texts that are cut off at the bottom, and texts with a line that ends inside a word.
     *
     * A text with a line limit (the card preview) is cut with an ellipsis on purpose, and a text
     * with Hyphens.Auto (a tab label) may break a word with a hyphen. Not hasVisualOverflow:
     * GetTextLayoutResult lays the text out again at the full width it was offered.
     */
    private fun textProblems(): List<String> =
        composeRule
            .onAllNodes(
                SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult),
                useUnmergedTree = true,
            )
            .fetchSemanticsNodes()
            .mapNotNull { node ->
                val layout = node.textLayout() ?: return@mapNotNull null
                val input = layout.layoutInput
                val text = input.text.text
                when {
                    layout.didOverflowHeight && input.maxLines == Int.MAX_VALUE ->
                        "\"$text\" is cut off"

                    input.style.hyphens != Hyphens.Auto && layout.breaksAWord() ->
                        "\"$text\" breaks inside a word"

                    else -> null
                }
            }

    /** Tap targets smaller than the touch target of the tokens (48 dp) in width or height. */
    private fun smallTargets(): List<String> =
        composeRule.onAllNodes(hasClickAction()).fetchSemanticsNodes().mapNotNull { node ->
            val bounds = node.touchBoundsInRoot
            val width = with(composeRule.density) { bounds.width.toDp() }
            val height = with(composeRule.density) { bounds.height.toDp() }
            if (width < Sizes.touchTarget || height < Sizes.touchTarget) {
                "tap target \"${node.name()}\" is $width x $height"
            } else {
                null
            }
        }

    private fun SemanticsNode.textLayout(): TextLayoutResult? {
        val results = mutableListOf<TextLayoutResult>()
        config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(results)
        return results.firstOrNull()
    }

    private fun SemanticsNode.name(): String =
        config.getOrNull(SemanticsProperties.Text)?.joinToString(" ") { it.text }
            ?: config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString(" ")
            ?: "(no text)"

    /** True when a line ends inside a word, as "Summari" and "es" on two lines. */
    private fun TextLayoutResult.breaksAWord(): Boolean {
        val text = layoutInput.text.text
        return (0 until lineCount - 1).any { line ->
            val end = getLineEnd(line)
            end in 1 until text.length && text[end - 1].isLetterOrDigit() &&
                text[end].isLetterOrDigit()
        }
    }

    private class Case(val section: GallerySection, val dark: Boolean, val fontScale: Float) {
        override fun toString(): String {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val theme = if (dark) "dark" else "light"
            return "${context.getString(section.name)}, $theme, ${(fontScale * 100).toInt()}%"
        }
    }

    private companion object {
        /** The width of a small phone. */
        val FRAME_WIDTH = 360.dp
    }
}
