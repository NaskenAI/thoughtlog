package ai.nasken.thoughtlog.feature.lock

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

/** Placeholder until task D1 (PIN pad, biometric prompt, lock after 2 minutes away). */
@Composable
fun LockRoute(onUnlocked: () -> Unit) {
    LockScreen(onUnlock = onUnlocked)
}

@Composable
fun LockScreen(
    onUnlock: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(Spacing.l),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = stringResource(R.string.lock_title),
            style = MaterialTheme.typography.headlineMedium,
        )
        Spacer(Modifier.height(Spacing.s))
        Text(
            text = stringResource(R.string.lock_body),
            style = MaterialTheme.typography.bodyLarge,
        )
        Spacer(Modifier.height(Spacing.l))
        PrimaryButton(
            text = stringResource(R.string.lock_unlock),
            onClick = onUnlock,
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun LockScreenPreview() {
    ThoughtLogTheme {
        LockScreen(onUnlock = {})
    }
}
