package ai.nasken.thoughtlog.ui.components

import ai.nasken.thoughtlog.R
import ai.nasken.thoughtlog.ui.theme.Spacing
import ai.nasken.thoughtlog.ui.theme.ThoughtLogTheme
import android.content.res.Configuration
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview

/**
 * The "New entry" button of the journal (design doc section 3): an extended floating button
 * with the plus icon and the words. Expanded or collapsed to the icon, TalkBack reads
 * "New entry".
 */
@Composable
fun NewEntryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    expanded: Boolean = true,
) {
    val label = stringResource(R.string.fab_new_entry)
    ExtendedFloatingActionButton(
        text = { Text(label) },
        icon = {
            // The name sits on the icon in both states: this button hides its text from
            // TalkBack, so the text is not read twice.
            Icon(painter = painterResource(R.drawable.ic_add), contentDescription = label)
        },
        onClick = onClick,
        modifier = modifier,
        expanded = expanded,
    )
}

@Preview(showBackground = true)
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun NewEntryButtonPreview() {
    ThoughtLogTheme {
        Surface {
            NewEntryButton(onClick = {}, modifier = Modifier.padding(Spacing.m))
        }
    }
}
