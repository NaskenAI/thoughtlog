package ai.nasken.thoughtlog.ui.components

import ai.nasken.thoughtlog.ui.navigation.TestTags
import ai.nasken.thoughtlog.ui.navigation.TopLevelTab
import ai.nasken.thoughtlog.ui.theme.ThoughtLogTheme
import android.content.res.Configuration
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview

/**
 * The bottom bar with the three tabs: icon plus label (design doc section 3). The label of the
 * active tab is in the primary colour, which the design doc gives to the active tab; the other
 * tabs are in onSurfaceVariant.
 */
@Composable
fun ThoughtLogBottomBar(
    selected: TopLevelTab,
    onSelect: (TopLevelTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = NavigationBarItemDefaults.colors(
        selectedTextColor = MaterialTheme.colorScheme.primary,
        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
    )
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
                label = {
                    // At 200% font "Summaries" is wider than its tab. Hyphens.Auto lets it break
                    // with a hyphen, not anywhere inside the word; LineBreak.Paragraph is the
                    // line breaking made for that.
                    Text(
                        text = stringResource(tab.label),
                        style = LocalTextStyle.current.copy(
                            textAlign = TextAlign.Center,
                            lineBreak = LineBreak.Paragraph,
                            hyphens = Hyphens.Auto,
                        ),
                    )
                },
                colors = colors,
            )
        }
    }
}

@Preview(showBackground = true)
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ThoughtLogBottomBarPreview() {
    ThoughtLogTheme {
        ThoughtLogBottomBar(selected = TopLevelTab.JOURNAL, onSelect = {})
    }
}
