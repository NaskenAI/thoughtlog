package ai.nasken.thoughtlog.feature.onboarding

import ai.nasken.thoughtlog.R
import ai.nasken.thoughtlog.ui.components.PrimaryButton
import ai.nasken.thoughtlog.ui.theme.Spacing
import ai.nasken.thoughtlog.ui.theme.ThoughtLogTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview

/** Placeholder until milestone C (consent text, biometric opt-in, profile from sign-in). */
@Composable
fun OnboardingRoute(onContinue: () -> Unit) {
    OnboardingScreen(onContinue = onContinue)
}

@Composable
fun OnboardingScreen(
    onContinue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(Spacing.l),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = stringResource(R.string.onboarding_title),
            style = MaterialTheme.typography.headlineMedium,
        )
        Spacer(Modifier.height(Spacing.s))
        Text(
            text = stringResource(R.string.onboarding_body),
            style = MaterialTheme.typography.bodyLarge,
        )
        Spacer(Modifier.height(Spacing.l))
        PrimaryButton(
            text = stringResource(R.string.onboarding_continue),
            onClick = onContinue,
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun OnboardingScreenPreview() {
    ThoughtLogTheme {
        OnboardingScreen(onContinue = {})
    }
}
