package ai.nasken.thoughtlog.ui.components

import ai.nasken.thoughtlog.R
import ai.nasken.thoughtlog.ui.theme.Spacing
import ai.nasken.thoughtlog.ui.theme.ThoughtLogTheme
import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview

/**
 * One entry in the journal list (design doc section 3): an outlined card with the time and the
 * kind of entry, the start of the text, and the mood and labels when there are any. TalkBack
 * reads the card as one item. With [onClick] the whole card is one tap target that opens the
 * entry; without it the card has no tap action (the Journal until task D4).
 */
@Composable
fun EntryCard(
    type: EntryType,
    time: String,
    preview: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    mood: String? = null,
    isPrivate: Boolean = false,
    waitingToUpload: Boolean = false,
) {
    val typeWord = stringResource(type.label)
    val openLabel = stringResource(R.string.entry_open)
    OutlinedCard(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.outlinedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
        // Design doc section 3: card borders in outline. Without one, a white card on the
        // off-white background is nearly invisible in light.
        border = BorderStroke(ComponentSizes.Border, MaterialTheme.colorScheme.outline),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (onClick != null) {
                        // clickable merges the texts below into one TalkBack item and names
                        // the action.
                        Modifier.clickable(onClickLabel = openLabel, onClick = onClick)
                    } else {
                        // Still one TalkBack item, but nothing says it can be tapped.
                        Modifier.semantics(mergeDescendants = true) {}
                    },
                )
                .padding(Spacing.m),
            verticalArrangement = Arrangement.spacedBy(Spacing.s),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(Spacing.s),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // No content description: the type word in the text names the kind.
                Icon(
                    painter = painterResource(type.icon),
                    contentDescription = null,
                    modifier = Modifier.size(ComponentSizes.Icon),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = stringResource(R.string.entry_card_line, time, typeWord),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
            Text(
                text = preview,
                color = MaterialTheme.colorScheme.onSurface,
                overflow = TextOverflow.Ellipsis,
                maxLines = ComponentSizes.PreviewLines,
                style = MaterialTheme.typography.bodyLarge,
            )
            if (mood != null || isPrivate || waitingToUpload) {
                // A flow row: at 200% font the chip and the badges move to a second line.
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(Spacing.s),
                    verticalArrangement = Arrangement.spacedBy(Spacing.s),
                ) {
                    if (mood != null) {
                        MoodChip(label = mood)
                    }
                    if (isPrivate) {
                        LabelBadge(
                            text = stringResource(R.string.badge_private),
                            icon = R.drawable.ic_lock,
                        )
                    }
                    if (waitingToUpload) {
                        LabelBadge(
                            text = stringResource(R.string.entry_waiting_to_upload),
                            icon = R.drawable.ic_cloud_upload,
                        )
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun EntryCardPreview() {
    ThoughtLogTheme {
        Surface {
            // Preview text only, obviously not a real entry.
            EntryCard(
                type = EntryType.TYPED,
                time = "9:40 pm",
                preview = "Slept well.",
                onClick = {},
                modifier = Modifier.padding(Spacing.m),
                mood = stringResource(R.string.mood_okay),
                isPrivate = true,
            )
        }
    }
}
