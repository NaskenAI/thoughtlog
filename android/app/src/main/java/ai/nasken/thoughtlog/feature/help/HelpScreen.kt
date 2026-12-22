package ai.nasken.thoughtlog.feature.help

import ai.nasken.thoughtlog.R
import ai.nasken.thoughtlog.ui.components.ThoughtLogTopAppBar
import ai.nasken.thoughtlog.ui.navigation.TestTags
import ai.nasken.thoughtlog.ui.theme.Spacing
import ai.nasken.thoughtlog.ui.theme.ThoughtLogTheme
import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview

/**
 * The Help screen, one tap away from every tab. It shows the crisis contacts of design doc
 * section 11 as fixed text, so they are there without a network. The call buttons, the
 * clinic's own number and content from the server belong to the safety help screen, which is
 * not in this task set. It has a back arrow and no Help icon of its own.
 */
@Composable
fun HelpScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.testTag(TestTags.HELP_SCREEN),
        topBar = {
            ThoughtLogTopAppBar(
                title = stringResource(R.string.help_title),
                onBack = onBack,
            )
        },
    ) { innerPadding ->
        // The column scrolls, so nothing is cut off at 200% font on a small screen.
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(Spacing.m),
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            // TalkBack announces the first line as a heading.
            Text(
                text = stringResource(R.string.help_heading),
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.headlineSmall,
            )
            Text(
                text = stringResource(R.string.help_contact_now),
                style = MaterialTheme.typography.bodyLarge,
            )
            Text(
                text = stringResource(R.string.help_not_monitored),
                style = MaterialTheme.typography.bodyLarge,
            )
            Text(
                text = stringResource(R.string.help_tele_manas),
                style = MaterialTheme.typography.titleLarge,
            )
            Text(
                text = stringResource(R.string.help_emergency),
                style = MaterialTheme.typography.titleLarge,
            )
            Text(
                text = stringResource(R.string.help_tell_therapist),
                style = MaterialTheme.typography.bodyLarge,
            )
        }
    }
}

@Preview(showBackground = true)
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun HelpScreenPreview() {
    ThoughtLogTheme {
        HelpScreen(onBack = {})
    }
}
