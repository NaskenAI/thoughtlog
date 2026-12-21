package ai.nasken.thoughtlog.ui.theme

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The distances of design/tokens.json ("space"). Use them in place of a number, so a layout
 * follows the tokens file.
 */
object Spacing {
    /** The step of the grid. */
    val xs: Dp = DesignTokens.Space.xs.dp

    val s: Dp = DesignTokens.Space.s.dp

    /** Between two cards. */
    val cardGap: Dp = DesignTokens.Space.cardGap.dp

    /** The side padding of a screen. */
    val m: Dp = DesignTokens.Space.m.dp

    /** Between two sections. */
    val l: Dp = DesignTokens.Space.l.dp
}

/** The sizes of design/tokens.json ("size"). */
object Sizes {
    /** The smallest touch target (design doc section 15). */
    val touchTarget: Dp = DesignTokens.Size.touchTarget.dp

    /** The record button of a voice entry. */
    val recordButton: Dp = DesignTokens.Size.recordButton.dp
}
