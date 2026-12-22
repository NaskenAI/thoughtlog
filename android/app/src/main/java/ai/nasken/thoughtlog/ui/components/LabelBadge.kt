package ai.nasken.thoughtlog.ui.components

import ai.nasken.thoughtlog.R
import ai.nasken.thoughtlog.ui.theme.Spacing
import ai.nasken.thoughtlog.ui.theme.ThoughtLogTheme
import android.content.res.Configuration
import androidx.annotation.DrawableRes
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview

/** The two looks of a [LabelBadge]. */
enum class BadgeTone {
    /** A plain fact about the entry, such as "Private". */
    Neutral,

    /** Who wrote or changed something, such as "Edited by you". */
    Author,
}

/**
 * A small outlined label on an entry (design doc section 3), such as "Private" or "Edited by
 * you". It has no fill, so it sits on the colour of whatever holds it.
 */
@Composable
fun LabelBadge(
    text: String,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int? = null,
    tone: BadgeTone = BadgeTone.Neutral,
) {
    val colour = when (tone) {
        BadgeTone.Neutral -> MaterialTheme.colorScheme.onSurfaceVariant
        BadgeTone.Author -> MaterialTheme.colorScheme.tertiary
    }
    Row(
        modifier = modifier
            .border(
                width = ComponentSizes.Border,
                color = MaterialTheme.colorScheme.outline,
                shape = MaterialTheme.shapes.small,
            )
            .padding(horizontal = Spacing.s, vertical = Spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            // No content description: the text next to it says the same.
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                modifier = Modifier.size(ComponentSizes.SmallIcon),
                tint = colour,
            )
        }
        Text(text = text, color = colour, style = MaterialTheme.typography.labelSmall)
    }
}

@Preview(showBackground = true)
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun LabelBadgePreview() {
    ThoughtLogTheme {
        Surface {
            Row(
                modifier = Modifier.padding(Spacing.m),
                horizontalArrangement = Arrangement.spacedBy(Spacing.s),
            ) {
                LabelBadge(text = stringResource(R.string.badge_private), icon = R.drawable.ic_lock)
                LabelBadge(
                    text = stringResource(R.string.badge_edited_by_you),
                    tone = BadgeTone.Author,
                )
            }
        }
    }
}
