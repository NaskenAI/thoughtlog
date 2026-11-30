package ai.nasken.thoughtlog.feature.lock

import ai.nasken.thoughtlog.R
import ai.nasken.thoughtlog.ui.components.PrimaryButton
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
import androidx.compose.ui.unit.dp

/** Placeholder until milestone C (PIN + BiometricPrompt, lock on background, lock timeout). */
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
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = stringResource(R.string.lock_title),
            style = MaterialTheme.typography.headlineMedium,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.lock_body),
            style = MaterialTheme.typography.bodyLarge,
        )
        Spacer(Modifier.height(24.dp))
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
