package ai.nasken.thoughtlog.ui.components

import ai.nasken.thoughtlog.R
import ai.nasken.thoughtlog.ui.theme.ThoughtLogTheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics

/**
 * The top app bar of every screen: title on the left, Help on the right (design doc).
 * The back arrow shows only when [onBack] is given, the Help icon only when [onHelp] is given.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThoughtLogTopAppBar(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    onHelp: (() -> Unit)? = null,
) {
    TopAppBar(
        // A heading lets TalkBack users jump to the title and hear which screen this is.
        title = { Text(text = title, modifier = Modifier.semantics { heading() }) },
        modifier = modifier,
        navigationIcon = {
            if (onBack != null) {
                // IconButton gives the 48 dp touch target.
                IconButton(onClick = onBack) {
                    Icon(
                        painter = painterResource(R.drawable.ic_back),
                        contentDescription = stringResource(R.string.nav_back),
                    )
                }
            }
        },
        actions = {
            if (onHelp != null) {
                IconButton(onClick = onHelp) {
                    Icon(
                        painter = painterResource(R.drawable.ic_help),
                        contentDescription = stringResource(R.string.nav_open_help),
                        // Design doc section 3: the Help icon has its own calm colour.
                        tint = ThoughtLogTheme.extraColors.help,
                    )
                }
            }
        },
    )
}
