package ai.nasken.thoughtlog.feature.onboarding

import ai.nasken.thoughtlog.R
import ai.nasken.thoughtlog.ui.components.PrimaryButton
import ai.nasken.thoughtlog.ui.theme.ThoughtLogTheme
import android.content.res.Configuration
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

private const val STEP = 3

/** Where the hyphen sits in what the field shows: after the first group of four. */
private const val HYPHEN_AT = 4

/** Connects the step to its ViewModel. Keep this thin so [InviteCodeScreen] stays previewable. */
@Composable
fun InviteCodeRoute(
    onConnected: () -> Unit,
    onBack: () -> Unit,
    onHelp: () -> Unit,
    viewModel: InviteCodeViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    // "The code connected" is a one-off event kept as state: go on, then say it is done.
    val currentOnConnected by rememberUpdatedState(onConnected)
    LaunchedEffect(uiState.connected) {
        if (uiState.connected) {
            currentOnConnected()
            viewModel.onConnectedHandled()
        }
    }
    InviteCodeScreen(
        uiState = uiState,
        onCodeChanged = viewModel::onCodeChanged,
        onContinue = viewModel::redeem,
        onBack = onBack,
        onHelp = onHelp,
    )
}

/**
 * Step 3 of onboarding (design doc section 4): one field for the therapist's invite code. The
 * state holds the 8 letters and digits; the field only shows them as XXXX-XXXX.
 */
@Composable
fun InviteCodeScreen(
    uiState: InviteCodeUiState,
    onCodeChanged: (String) -> Unit,
    onContinue: () -> Unit,
    onBack: () -> Unit,
    onHelp: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val connectedTo = uiState.alreadyConnectedTo
    OnboardingScreen(
        step = STEP,
        heading = stringResource(R.string.invite_heading),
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
        OutlinedTextField(
            value = uiState.code,
            onValueChange = onCodeChanged,
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.invite_heading)) },
            supportingText = {
                when {
                    connectedTo != null ->
                        FieldError(stringResource(R.string.invite_error_connected, connectedTo))

                    uiState.isInvalid -> FieldError(stringResource(R.string.invite_error_invalid))

                    else -> Text(stringResource(R.string.invite_helper))
                }
            },
            isError = uiState.isInvalid || connectedTo != null,
            visualTransformation = InviteCodeTransformation,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Characters,
                autoCorrectEnabled = false,
                keyboardType = KeyboardType.Ascii,
                imeAction = ImeAction.Done,
            ),
            singleLine = true,
        )
    }
}

/** Draws the hyphen between the two groups. The text itself stays without it. */
private object InviteCodeTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText =
        TransformedText(AnnotatedString(formatInviteCode(text.text)), HyphenOffsets)
}

/** Keeps the cursor right: behind the hyphen, a place in the shown text is one further on. */
private object HyphenOffsets : OffsetMapping {
    override fun originalToTransformed(offset: Int): Int =
        if (offset > HYPHEN_AT) offset + 1 else offset

    override fun transformedToOriginal(offset: Int): Int =
        if (offset > HYPHEN_AT) offset - 1 else offset
}

@Preview(showBackground = true)
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun InviteCodeScreenPreview() {
    ThoughtLogTheme {
        InviteCodeScreen(
            uiState = InviteCodeUiState(code = "ABCD2026", isInvalid = true),
            onCodeChanged = {},
            onContinue = {},
            onBack = {},
            onHelp = {},
        )
    }
}
