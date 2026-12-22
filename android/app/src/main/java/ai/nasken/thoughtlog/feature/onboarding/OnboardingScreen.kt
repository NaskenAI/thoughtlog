package ai.nasken.thoughtlog.feature.onboarding

import ai.nasken.thoughtlog.R
import ai.nasken.thoughtlog.ui.components.ThoughtLogTopAppBar
import ai.nasken.thoughtlog.ui.theme.Spacing
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics

/** Onboarding has six steps (design doc section 4). */
const val ONBOARDING_STEP_COUNT = 6

/**
 * The frame the six onboarding steps share: the top app bar with "Step n of 6", the step's
 * name as a heading, the [content] in a vertical scroll, and the [actions] (the buttons) fixed
 * below it.
 *
 * The bar title is short on purpose: a top app bar shows one line and would cut a long name at
 * 200% font. The name is a heading in the content, where it can wrap. The content scrolls, so
 * at 200% font nothing is cut off; the buttons stay on screen, also above the keyboard.
 */
@Composable
fun OnboardingScreen(
    step: Int,
    heading: String,
    onHelp: () -> Unit,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    scrollState: ScrollState = rememberScrollState(),
    actions: @Composable ColumnScope.() -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            ThoughtLogTopAppBar(
                title = stringResource(R.string.onboarding_step, step, ONBOARDING_STEP_COUNT),
                onBack = onBack,
                onHelp = onHelp,
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .imePadding()
                .padding(horizontal = Spacing.m),
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(scrollState),
                verticalArrangement = Arrangement.spacedBy(Spacing.m),
            ) {
                // TalkBack announces the step's name as a heading.
                Text(
                    text = heading,
                    modifier = Modifier.semantics { heading() },
                    style = MaterialTheme.typography.titleLarge,
                )
                content()
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = Spacing.s),
                verticalArrangement = Arrangement.spacedBy(Spacing.s),
                content = actions,
            )
        }
    }
}

/** An error under a text field. TalkBack reads it out when it appears. */
@Composable
internal fun FieldError(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(text = text, modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite })
}
