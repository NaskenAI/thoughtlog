package ai.nasken.thoughtlog.ui.components

import ai.nasken.thoughtlog.R
import ai.nasken.thoughtlog.ui.theme.Spacing
import ai.nasken.thoughtlog.ui.theme.ThoughtLogTheme
import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview

/** The two looks of a [NoticeBanner]. */
enum class NoticeTone {
    /** A plain notice, such as a summary that could not be made. */
    Neutral,

    /** Something to keep in mind, such as being offline: on the amber warning colour. */
    Amber,
}

/**
 * A notice across the width of a screen (design doc section 3): an icon and one or two
 * sentences, and an optional action below them. TalkBack reads it out when it appears, without
 * interrupting what it is saying (a polite live region).
 */
@Composable
fun NoticeBanner(
    text: String,
    modifier: Modifier = Modifier,
    tone: NoticeTone = NoticeTone.Neutral,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val amber = tone == NoticeTone.Amber
    val icon = if (amber) R.drawable.ic_warning else R.drawable.ic_info
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        shape = MaterialTheme.shapes.medium,
        color = if (amber) {
            ThoughtLogTheme.extraColors.warningContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = if (amber) {
            null
        } else {
            BorderStroke(ComponentSizes.Border, MaterialTheme.colorScheme.outline)
        },
    ) {
        Column(
            modifier = Modifier.padding(Spacing.m),
            verticalArrangement = Arrangement.spacedBy(Spacing.s),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
                // No content description: the sentence says what the notice is about.
                Icon(
                    painter = painterResource(icon),
                    contentDescription = null,
                    modifier = Modifier.size(ComponentSizes.Icon),
                )
                Text(text = text, style = MaterialTheme.typography.bodyMedium)
            }
            if (actionLabel != null && onAction != null) {
                // onSurface, not primary: primary on warningContainer is not a checked pair.
                TextButton(
                    onClick = onAction,
                    modifier = Modifier.align(Alignment.End),
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                ) {
                    Text(actionLabel)
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun NoticeBannerPreview() {
    ThoughtLogTheme {
        Surface {
            // Preview text only.
            NoticeBanner(
                text = "You're offline.",
                modifier = Modifier.padding(Spacing.m),
                tone = NoticeTone.Amber,
            )
        }
    }
}
