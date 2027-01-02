package ai.nasken.thoughtlog.ui.components

import ai.nasken.thoughtlog.R
import ai.nasken.thoughtlog.ui.theme.Spacing
import ai.nasken.thoughtlog.ui.theme.ThoughtLogTheme
import android.content.res.Configuration
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview

/**
 * The five mood words in the order of the mood numbers: the first is mood 1, the last mood 5
 * (design doc, open question Q2; proposed).
 */
val MoodWords: List<Int> = listOf(
    R.string.mood_very_low,
    R.string.mood_low,
    R.string.mood_okay,
    R.string.mood_good,
    R.string.mood_very_good,
)

/** The word for [mood], a number from 1 to 5. */
@StringRes
fun moodWord(mood: Int): Int = MoodWords[mood - 1]

/**
 * The mood of an entry as a small filled chip (design doc section 3), such as "Okay". It is not
 * tappable yet: task D4 makes it so.
 */
@Composable
fun MoodChip(
    label: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.secondary,
        contentColor = MaterialTheme.colorScheme.onSecondary,
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = Spacing.s, vertical = Spacing.xs),
            style = MaterialTheme.typography.labelLarge,
        )
    }
}

@Preview(showBackground = true)
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun MoodChipPreview() {
    ThoughtLogTheme {
        Surface {
            MoodChip(
                label = stringResource(R.string.mood_okay),
                modifier = Modifier.padding(Spacing.m),
            )
        }
    }
}
