package ai.nasken.thoughtlog.feature.onboarding

import ai.nasken.thoughtlog.R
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
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

private const val STEP = 2

/** Connects the step to its ViewModel. Keep this thin so [SignInScreen] stays previewable. */
@Composable
fun SignInRoute(
    onSignedIn: () -> Unit,
    onBack: () -> Unit,
    onHelp: () -> Unit,
    viewModel: SignInViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    // "The code was accepted" is a one-off event kept as state: go on, then say it is done.
    val currentOnSignedIn by rememberUpdatedState(onSignedIn)
    LaunchedEffect(uiState.signedIn) {
        if (uiState.signedIn) {
            currentOnSignedIn()
            viewModel.onSignedInHandled()
        }
    }
    SignInScreen(
        uiState = uiState,
        onEmailChanged = viewModel::onEmailChanged,
        onSendCode = viewModel::sendCode,
        onCodeChanged = viewModel::onCodeChanged,
        onAdultChanged = viewModel::onAdultChanged,
        onContinue = viewModel::confirmCode,
        onBack = onBack,
        onHelp = onHelp,
    )
}

/**
 * Step 2 of onboarding (design doc section 4): the email address and "Send code"; then the
 * 6-digit code, "Resend code" after 30 seconds and the age box. The main button is "Send code"
 * first and "Continue" once a code was asked for.
 */
@Composable
fun SignInScreen(
    uiState: SignInUiState,
    onEmailChanged: (String) -> Unit,
    onSendCode: () -> Unit,
    onCodeChanged: (String) -> Unit,
    onAdultChanged: (Boolean) -> Unit,
    onContinue: () -> Unit,
    onBack: () -> Unit,
    onHelp: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OnboardingScreen(
        step = STEP,
        heading = stringResource(R.string.sign_in_heading),
        onHelp = onHelp,
        modifier = modifier,
        onBack = onBack,
        actions = {
            if (uiState.codeSent) {
                PrimaryButton(
                    text = stringResource(R.string.onboarding_continue),
                    onClick = onContinue,
                    enabled = uiState.canContinue,
                )
            } else {
                PrimaryButton(
                    text = stringResource(R.string.sign_in_send_code),
                    onClick = onSendCode,
                    enabled = uiState.canSendCode,
                )
            }
        },
    ) {
        OutlinedTextField(
            value = uiState.email,
            onValueChange = onEmailChanged,
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.sign_in_email_label)) },
            supportingText = if (uiState.emailError) {
                { FieldError(stringResource(R.string.sign_in_email_error)) }
            } else {
                null
            },
            isError = uiState.emailError,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Email,
                imeAction = ImeAction.Done,
            ),
            singleLine = true,
        )
        if (uiState.codeSent) {
            CodePart(
                uiState = uiState,
                onCodeChanged = onCodeChanged,
                onResend = onSendCode,
                onAdultChanged = onAdultChanged,
            )
        }
    }
}

/** What shows once a code was asked for: the code field, the resend line and the age box. */
@Composable
private fun CodePart(
    uiState: SignInUiState,
    onCodeChanged: (String) -> Unit,
    onResend: () -> Unit,
    onAdultChanged: (Boolean) -> Unit,
) {
    Text(
        text = stringResource(R.string.sign_in_code_hint),
        style = MaterialTheme.typography.bodyLarge,
    )
    OutlinedTextField(
        value = uiState.code,
        onValueChange = onCodeChanged,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(stringResource(R.string.sign_in_code_label)) },
        supportingText = if (uiState.codeError) {
            { FieldError(stringResource(R.string.sign_in_code_error)) }
        } else {
            null
        },
        isError = uiState.codeError,
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Number,
            imeAction = ImeAction.Done,
        ),
        singleLine = true,
    )
    if (uiState.canResend) {
        TextButton(onClick = onResend) {
            Text(stringResource(R.string.sign_in_resend_code))
        }
    } else {
        // Not a live region: TalkBack would read the line again every second.
        Text(
            text = pluralStringResource(
                R.plurals.sign_in_resend_wait,
                uiState.secondsUntilResend,
                uiState.secondsUntilResend,
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
    // The whole row is one toggle target, so the box itself takes no taps.
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = Sizes.touchTarget)
            .toggleable(
                value = uiState.isAdult,
                role = Role.Checkbox,
                onValueChange = onAdultChanged,
            ),
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = uiState.isAdult, onCheckedChange = null)
        Text(
            text = stringResource(R.string.sign_in_adult),
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}

@Preview(showBackground = true)
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun SignInScreenPreview() {
    ThoughtLogTheme {
        SignInScreen(
            uiState = SignInUiState(
                email = "reader@example.com",
                codeSent = true,
                code = "123",
                secondsUntilResend = 12,
            ),
            onEmailChanged = {},
            onSendCode = {},
            onCodeChanged = {},
            onAdultChanged = {},
            onContinue = {},
            onBack = {},
            onHelp = {},
        )
    }
}
