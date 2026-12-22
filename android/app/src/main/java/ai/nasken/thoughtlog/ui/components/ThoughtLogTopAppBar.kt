package ai.nasken.thoughtlog.ui.components

import ai.nasken.thoughtlog.R
import ai.nasken.thoughtlog.ui.theme.ThoughtLogTheme
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.max
import kotlin.math.ceil

/**
 * The top app bar of every screen: title on the left, Help on the right (design doc).
 * The back arrow shows only when [onBack] is given, the Help icon only when [onHelp] is given.
 * A full-screen editor has Close in place of the back arrow: give [onClose] together with
 * [closeLabel], the words TalkBack reads for it. [actions] stand before Help.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThoughtLogTopAppBar(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    onClose: (() -> Unit)? = null,
    closeLabel: String? = null,
    onHelp: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    // Material's bar has one fixed height. A title that needs a second line (a large font on
    // a small screen, next to Close, Save and Help) would be cut off there. So the bar is as
    // high as the title's text when that is more.
    var titleHeightPx by remember { mutableIntStateOf(0) }
    val titleHeight = with(LocalDensity.current) { titleHeightPx.toDp() }
    TopAppBar(
        title = {
            Text(
                text = title,
                // A heading lets TalkBack users jump to the title and hear which screen this is.
                modifier = Modifier.semantics { heading() },
                onTextLayout = { titleHeightPx = ceil(it.multiParagraph.height).toInt() },
            )
        },
        modifier = modifier,
        navigationIcon = {
            // IconButton gives the 48 dp touch target.
            if (onBack != null) {
                IconButton(onClick = onBack) {
                    Icon(
                        painter = painterResource(R.drawable.ic_back),
                        contentDescription = stringResource(R.string.nav_back),
                    )
                }
            } else if (onClose != null) {
                IconButton(onClick = onClose) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = closeLabel,
                    )
                }
            }
        },
        actions = {
            actions()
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
        expandedHeight = max(TopAppBarDefaults.TopAppBarExpandedHeight, titleHeight),
    )
}
