package ai.nasken.thoughtlog

import ai.nasken.thoughtlog.ui.theme.Sizes
import ai.nasken.thoughtlog.ui.theme.ThoughtLogTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// What the large-font tests of the Journal and the Write screen share (task D3). Design doc
// section 15: nothing is cut off at 200% font, on a small phone too.

/** A small phone. */
val SMALL_PHONE_WIDTH = 360.dp
val SMALL_PHONE_HEIGHT = 640.dp

/** Every node, in the app's window and in the window of a dialog. */
val ANYWHERE = SemanticsMatcher("any node") { true }

/** Room for rounding. */
private const val ONE_PIXEL = 1f

/** How much of a text a failure message shows. No long text of the app goes into a test log. */
private const val MESSAGE_TEXT_LENGTH = 24

/**
 * [content] in the frame of a small phone, at the font scale [fontScale] whatever the phone of
 * the test is set to. The frame stands at the top of the screen and keeps its size, also when
 * the keyboard takes room. [height] is the room a screen has: all of the phone, or what an
 * open keyboard leaves of it.
 */
@Composable
fun SmallPhone(
    fontScale: Float,
    height: Dp = SMALL_PHONE_HEIGHT,
    content: @Composable () -> Unit,
) {
    val density = Density(LocalDensity.current.density, fontScale)
    CompositionLocalProvider(LocalDensity provides density) {
        ThoughtLogTheme {
            Box(
                Modifier
                    .requiredWidth(SMALL_PHONE_WIDTH)
                    .wrapContentHeight(align = Alignment.Top, unbounded = true)
                    .height(height),
            ) {
                content()
            }
        }
    }
}

/**
 * The texts under [where] that are not whole: cut off at the bottom, ended with an ellipsis,
 * or with a line that ends inside a word. Left out are a text with a line limit (the two-line
 * preview of an entry is cut on purpose) and the text of a field (it scrolls).
 */
fun ComposeTestRule.textsNotWhole(where: SemanticsMatcher = ANYWHERE): List<String> =
    textNodes(where).mapNotNull { node ->
        val layout = node.textLayout() ?: return@mapNotNull null
        val input = layout.layoutInput
        val start = input.text.text.take(MESSAGE_TEXT_LENGTH)
        when {
            input.maxLines != Int.MAX_VALUE -> null

            layout.didOverflowHeight -> "the text that starts \"$start\" is cut off"

            (0 until layout.lineCount).any { layout.isLineEllipsized(it) } ->
                "the text that starts \"$start\" ends with an ellipsis"

            input.style.hyphens != Hyphens.Auto && layout.breaksAWord() ->
                "the text that starts \"$start\" breaks inside a word"

            else -> null
        }
    }

/**
 * The texts under [where] of which something around them hides a part: a bar that is too low,
 * the edge of the frame. Only for a screen that does not scroll: in a list the last card on
 * screen is cut on purpose.
 */
fun ComposeTestRule.textsHiddenInPart(where: SemanticsMatcher = ANYWHERE): List<String> =
    textNodes(where).filterNot { it.isWhole() }.map { node ->
        val start = node.textLayout()?.layoutInput?.text?.text.orEmpty().take(MESSAGE_TEXT_LENGTH)
        "a part of the text that starts \"$start\" is hidden"
    }

/** Tap targets smaller than the touch target of the tokens (48 dp) in width or height. */
fun ComposeTestRule.smallTapTargets(): List<String> =
    onAllNodes(hasClickAction()).fetchSemanticsNodes().mapNotNull { node ->
        val bounds = node.touchBoundsInRoot
        val width = with(density) { bounds.width.toDp() }
        val height = with(density) { bounds.height.toDp() }
        if (width < Sizes.touchTarget || height < Sizes.touchTarget) {
            "tap target \"${node.name()}\" is $width x $height"
        } else {
            null
        }
    }

/** True when nothing of the node is clipped away: all of it is on screen. */
fun SemanticsNode.isWhole(): Boolean =
    boundsInRoot.width > size.width - ONE_PIXEL && boundsInRoot.height > size.height - ONE_PIXEL

/**
 * True when this text field is all on screen and at least as high as its lines of text
 * together with [aroundTheText], the pixels a field keeps free above and under its text.
 * Then nothing of what was typed is cut off, and the field does not have to scroll.
 */
fun SemanticsNode.showsItsTextWhole(aroundTheText: Float): Boolean {
    val layout = textLayout() ?: return false
    val textHeight = layout.getLineBottom(layout.lineCount - 1)
    return isWhole() && size.height > textHeight + aroundTheText - ONE_PIXEL
}

/**
 * Every text on screen under [where], but the text of a field. A lazy list keeps a card that
 * left the screen for a while; such a card is found but not placed, so it does not count.
 */
private fun ComposeTestRule.textNodes(where: SemanticsMatcher): List<SemanticsNode> =
    onAllNodes(
        where and SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult),
        useUnmergedTree = true,
    )
        .fetchSemanticsNodes()
        .filter { it.layoutInfo.isPlaced && SemanticsProperties.EditableText !in it.config }

private fun SemanticsNode.textLayout(): TextLayoutResult? {
    val results = mutableListOf<TextLayoutResult>()
    config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(results)
    return results.firstOrNull()
}

private fun SemanticsNode.name(): String {
    val text = config.getOrNull(SemanticsProperties.Text)?.joinToString(" ") { it.text }
    val description = config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString(" ")
    return (text ?: description ?: "(no text)").take(MESSAGE_TEXT_LENGTH)
}

/** True when a line ends between two letters or digits: the word was cut in two. */
private fun TextLayoutResult.breaksAWord(): Boolean {
    val text = layoutInput.text.text
    return (0 until lineCount - 1).any { line ->
        val end = getLineEnd(line)
        end in 1 until text.length && text[end - 1].isLetterOrDigit() && text[end].isLetterOrDigit()
    }
}
