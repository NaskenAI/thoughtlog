package ai.nasken.thoughtlog.feature.help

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
 * The Help screen, one tap away from every tab. A placeholder for now: the real help
 * content is not in this task set. It has a back arrow and no Help icon of its own.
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
        EmptyState(
            text = stringResource(R.string.help_placeholder),
            modifier = Modifier.padding(innerPadding),
        )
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
