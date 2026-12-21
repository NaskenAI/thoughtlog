package ai.nasken.thoughtlog.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/** A corner radius from the tokens as a shape. No radius (null) means fully rounded. */
private fun shapeOf(radius: Int?): CornerBasedShape =
    if (radius == null) CircleShape else RoundedCornerShape(radius.dp)

/**
 * Material components take their corners from these slots: chips use small, cards use medium,
 * bottom sheets and dialogs use extraLarge. The slots not named here keep Material's sizes.
 */
internal val SHAPES = Shapes(
    small = shapeOf(DesignTokens.Shape.chip),
    medium = shapeOf(DesignTokens.Shape.card),
    extraLarge = shapeOf(DesignTokens.Shape.sheetTop),
)

/** The button shape of the tokens. Material has no slot for it, so buttons are given it. */
internal val BUTTON_SHAPE = shapeOf(DesignTokens.Shape.button)
