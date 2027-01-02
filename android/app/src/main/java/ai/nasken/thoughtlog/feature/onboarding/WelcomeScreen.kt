package ai.nasken.thoughtlog.feature.onboarding

import ai.nasken.thoughtlog.R
import ai.nasken.thoughtlog.ui.components.PrimaryButton
import ai.nasken.thoughtlog.ui.theme.ThoughtLogTheme
import android.content.res.Configuration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview

private const val STEP = 1

/**
 * Step 1 of onboarding (design doc section 4): the app name, one line about the app and "Get
 * started". It has no state, so it has no ViewModel. The design doc's language choice is left
 * out until there are Kannada strings (docs/questions-android.md, row 27).
 */
@Composable
fun WelcomeScreen(
    onGetStarted: () -> Unit,
    onHelp: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OnboardingScreen(
        step = STEP,
        heading = stringResource(R.string.app_name),
        onHelp = onHelp,
        modifier = modifier,
        actions = {
            PrimaryButton(
                text = stringResource(R.string.onboarding_get_started),
                onClick = onGetStarted,
            )
        },
    ) {
        Text(
            text = stringResource(R.string.onboarding_body),
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}

@Preview(showBackground = true)
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun WelcomeScreenPreview() {
    ThoughtLogTheme {
        WelcomeScreen(onGetStarted = {}, onHelp = {})
    }
}
