package ai.nasken.thoughtlog.ui.components

import ai.nasken.thoughtlog.R
import ai.nasken.thoughtlog.ui.theme.Spacing
import ai.nasken.thoughtlog.ui.theme.ThoughtLogTheme
import android.content.res.Configuration
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview

/**
 * The header above the entries of one day (design doc section 3), such as "Today · 3 entries".
 * It has the background colour across the full width, so the list can scroll under it when task
 * D3 makes it stick to the top. TalkBack users can jump from day to day: it is a heading.
 */
@Composable
fun DayHeader(
    title: String,
    count: Int,
    modifier: Modifier = Modifier,
) {
    val entries = pluralStringResource(R.plurals.day_header_entries, count, count)
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Text(
            text = stringResource(R.string.day_header, title, entries),
            modifier = Modifier
                .padding(horizontal = Spacing.m, vertical = Spacing.s)
                .semantics { heading() },
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.titleMedium,
        )
    }
}

@Preview(showBackground = true)
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun DayHeaderPreview() {
    ThoughtLogTheme {
        DayHeader(title = stringResource(R.string.day_today), count = 3)
    }
}
