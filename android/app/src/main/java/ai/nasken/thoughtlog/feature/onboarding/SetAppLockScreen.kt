package ai.nasken.thoughtlog.feature.onboarding

import ai.nasken.thoughtlog.R
import ai.nasken.thoughtlog.ui.components.NoticeBanner
import ai.nasken.thoughtlog.ui.components.PrimaryButton
import ai.nasken.thoughtlog.ui.theme.Sizes
import ai.nasken.thoughtlog.ui.theme.Spacing
import ai.nasken.thoughtlog.ui.theme.ThoughtLogTheme
import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle

private const val STEP = 6

/** Connects the step to its ViewModel. Keep this thin so [SetAppLockScreen] stays previewable. */
@Composable
fun SetAppLockRoute(
    onDone: () -> Unit,
    onBack: () -> Unit,
    onHelp: () -> Unit,
    viewModel: SetAppLockViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    // Also when the patient comes back from the phone's settings: a screen lock set there
    // takes the notice away.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.onResumed() }
    // "The step is finished" is a one-off event kept as state: go on, then say it is done.
    val currentOnDone by rememberUpdatedState(onDone)
    LaunchedEffect(uiState.done) {
        if (uiState.done) {
            currentOnDone()
            viewModel.onDoneHandled()
        }
    }
    SetAppLockScreen(
        uiState = uiState,
        onPinChanged = viewModel::onPinChanged,
        onConfirmPinChanged = viewModel::onConfirmPinChanged,
        onUseBiometricsChanged = viewModel::onUseBiometricsChanged,
        onContinue = viewModel::finish,
        onBack = onBack,
        onHelp = onHelp,
    )
}

/**
 * Step 6 of onboarding (design doc section 4): a PIN of 4 to 6 digits, typed twice, and the
 * fingerprint or face switch. The switch only keeps its state here; task D1 adds the prompt
 * and the lock itself. On a phone without a screen lock a notice suggests setting one (task
 * D2).
 */
@Composable
fun SetAppLockScreen(
    uiState: SetAppLockUiState,
    onPinChanged: (String) -> Unit,
    onConfirmPinChanged: (String) -> Unit,
    onUseBiometricsChanged: (Boolean) -> Unit,
    onContinue: () -> Unit,
    onBack: () -> Unit,
    onHelp: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OnboardingScreen(
        step = STEP,
        heading = stringResource(R.string.lock_setup_heading),
        onHelp = onHelp,
        modifier = modifier,
        onBack = onBack,
        actions = {
            PrimaryButton(
                text = stringResource(R.string.onboarding_continue),
                onClick = onContinue,
                enabled = uiState.canContinue,
            )
        },
    ) {
        // First on the step, so it is seen without scrolling, also at 200% font.
        if (uiState.showScreenLockNotice) {
            NoticeBanner(text = stringResource(R.string.lock_setup_no_screen_lock))
        }
        Text(
            text = stringResource(R.string.lock_setup_explains),
            style = MaterialTheme.typography.bodyLarge,
        )
        // The dots of a password field: the PIN is never shown.
        OutlinedTextField(
            value = uiState.pin,
            onValueChange = onPinChanged,
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.lock_setup_pin_label)) },
            supportingText = { Text(stringResource(R.string.lock_setup_pin_rule)) },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.NumberPassword,
                imeAction = ImeAction.Next,
            ),
            singleLine = true,
        )
        OutlinedTextField(
            value = uiState.confirmPin,
            onValueChange = onConfirmPinChanged,
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.lock_setup_confirm_label)) },
            supportingText = if (uiState.pinsDiffer) {
                { FieldError(stringResource(R.string.lock_setup_mismatch)) }
            } else {
                null
            },
            isError = uiState.pinsDiffer,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.NumberPassword,
                imeAction = ImeAction.Done,
            ),
            singleLine = true,
        )
        // The whole row is one toggle target, so the switch itself takes no taps.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = Sizes.touchTarget)
                .toggleable(
                    value = uiState.useBiometrics,
                    role = Role.Switch,
                    onValueChange = onUseBiometricsChanged,
                ),
            horizontalArrangement = Arrangement.spacedBy(Spacing.s),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.lock_setup_biometrics),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyLarge,
            )
            Switch(checked = uiState.useBiometrics, onCheckedChange = null)
        }
    }
}

@Preview(showBackground = true)
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun SetAppLockScreenPreview() {
    ThoughtLogTheme {
        SetAppLockScreen(
            uiState = SetAppLockUiState(
                pin = "1234",
                confirmPin = "12",
                showScreenLockNotice = true,
            ),
            onPinChanged = {},
            onConfirmPinChanged = {},
            onUseBiometricsChanged = {},
            onContinue = {},
            onBack = {},
            onHelp = {},
        )
    }
}
