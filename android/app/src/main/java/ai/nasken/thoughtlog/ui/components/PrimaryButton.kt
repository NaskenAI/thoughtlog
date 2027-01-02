package ai.nasken.thoughtlog.ui.components

import ai.nasken.thoughtlog.ui.theme.BUTTON_SHAPE
import ai.nasken.thoughtlog.ui.theme.Sizes
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Full-width main action button. Use it for the one primary action on a screen.
 * DoD: every tappable control is at least as tall as the touch-target token.
 */
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = Sizes.touchTarget),
        shape = BUTTON_SHAPE,
    ) {
        Text(text)
    }
}
