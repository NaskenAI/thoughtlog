package ai.nasken.thoughtlog.feature.summaries

import ai.nasken.thoughtlog.R
import ai.nasken.thoughtlog.ui.components.EmptyState
import ai.nasken.thoughtlog.ui.components.ThoughtLogTopAppBar
import ai.nasken.thoughtlog.ui.navigation.TestTags
import ai.nasken.thoughtlog.ui.theme.ThoughtLogTheme
import android.content.res.Configuration
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview

/**
 * The Summaries tab. Only its empty state for now: summaries come in a later task set.
 * It has no state, so it has no ViewModel.
 */
@Composable
fun SummariesScreen(
    onHelp: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.testTag(TestTags.SUMMARIES_SCREEN),
        topBar = {
            ThoughtLogTopAppBar(
                title = stringResource(R.string.summaries_title),
                onHelp = onHelp,
            )
        },
    ) { innerPadding ->
        EmptyState(
            text = stringResource(R.string.summaries_empty),
            modifier = Modifier.padding(innerPadding),
        )
    }
}

@Preview(showBackground = true)
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun SummariesScreenPreview() {
    ThoughtLogTheme {
        SummariesScreen(onHelp = {})
    }
}
