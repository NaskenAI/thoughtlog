package ai.nasken.thoughtlog.ui.components

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The sizes of the components that design/tokens.json has no token for. This is the only file
 * of the components with a number in it: colours, type, spacing, touch sizes and corners come
 * from the theme.
 */
object ComponentSizes {
    /** An icon: 24 dp (design doc section 3). */
    val Icon: Dp = 24.dp

    /** A small icon, as in a label badge: 16 dp (design doc section 3). */
    val SmallIcon: Dp = 16.dp

    /** The smallest height of a row of the entry chooser: 64 dp (design doc section 5). */
    val ChooserRow: Dp = 64.dp

    /** The line around an outlined card, badge or notice: 1 dp. */
    val Border: Dp = 1.dp

    /**
     * The height of the New entry button: 56 dp, the height Material 3 gives an extended
     * floating action button. A list under the button keeps free room for it at its end.
     */
    val NewEntryButtonHeight: Dp = 56.dp

    /** The lines of text an entry card shows; the rest is cut with an ellipsis. */
    val PreviewLines: Int = 2
}
