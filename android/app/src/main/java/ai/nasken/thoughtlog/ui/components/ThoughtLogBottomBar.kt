package ai.nasken.thoughtlog.ui.components

import ai.nasken.thoughtlog.ui.navigation.TestTags
import ai.nasken.thoughtlog.ui.navigation.TopLevelTab
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource

/** The bottom bar with the three tabs: icon plus label (design doc). */
@Composable
fun ThoughtLogBottomBar(
    selected: TopLevelTab,
    onSelect: (TopLevelTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    NavigationBar(modifier = modifier.testTag(TestTags.BOTTOM_BAR)) {
        TopLevelTab.entries.forEach { tab ->
            NavigationBarItem(
                selected = tab == selected,
                onClick = { onSelect(tab) },
                icon = {
                    // No content description: the label already names the tab, and TalkBack
                    // would read it twice.
                    Icon(painter = painterResource(tab.icon), contentDescription = null)
                },
                label = { Text(stringResource(tab.label)) },
            )
        }
    }
}
