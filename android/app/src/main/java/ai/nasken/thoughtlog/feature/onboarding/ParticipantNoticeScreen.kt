package ai.nasken.thoughtlog.feature.onboarding

import ai.nasken.thoughtlog.R
import ai.nasken.thoughtlog.ui.components.PrimaryButton
import ai.nasken.thoughtlog.ui.theme.ThoughtLogTheme
import android.content.res.Configuration
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.first

private const val STEP = 5

/** The placeholder paragraphs, until the final notice text is given. */
private val NOTICE_PARAGRAPHS = listOf(
    R.string.notice_placeholder_1,
    R.string.notice_placeholder_2,
    R.string.notice_placeholder_3,
    R.string.notice_placeholder_4,
    R.string.notice_placeholder_5,
)

/**
 * Connects the step to its ViewModel. Keep this thin so [ParticipantNoticeScreen] stays
 * previewable.
 */
@Composable
fun ParticipantNoticeRoute(
    onAccepted: () -> Unit,
    onNotNow: () -> Unit,
    onBack: () -> Unit,
    onHelp: () -> Unit,
    viewModel: ParticipantNoticeViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    // "Accepted" and "signed out" are one-off events kept as state: go, then say it is done.
    val currentOnAccepted by rememberUpdatedState(onAccepted)
    val currentOnNotNow by rememberUpdatedState(onNotNow)
    LaunchedEffect(uiState.accepted, uiState.signedOut) {
        if (uiState.accepted) {
            currentOnAccepted()
            viewModel.onAcceptedHandled()
        }
        if (uiState.signedOut) {
            currentOnNotNow()
            viewModel.onSignedOutHandled()
        }
    }
    ParticipantNoticeScreen(
        uiState = uiState,
        onReadToEnd = viewModel::onReadToEnd,
        onAccept = viewModel::accept,
        onNotNow = viewModel::notNow,
        onOpenPrivacyNotice = viewModel::onPrivacyNoticeOpened,
        onClosePrivacyNotice = viewModel::onPrivacyNoticeClosed,
        onBack = onBack,
        onHelp = onHelp,
    )
}

/**
 * Step 5 of onboarding (design doc section 4): the notice in a scrolling view, "Accept" only
 * after its end was on screen, the "Privacy notice" link and "Not now", which signs out.
 */
@Composable
fun ParticipantNoticeScreen(
    uiState: ParticipantNoticeUiState,
    onReadToEnd: () -> Unit,
    onAccept: () -> Unit,
    onNotNow: () -> Unit,
    onOpenPrivacyNotice: () -> Unit,
    onClosePrivacyNotice: () -> Unit,
    onBack: () -> Unit,
    onHelp: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scrollState = rememberScrollState()
    // The end is on screen when the notice cannot scroll further: it was scrolled to its end,
    // or it is short enough to fit. Before the first layout it counts as "can scroll".
    val currentOnReadToEnd by rememberUpdatedState(onReadToEnd)
    LaunchedEffect(scrollState) {
        snapshotFlow { scrollState.canScrollForward }.first { canScroll -> !canScroll }
        currentOnReadToEnd()
    }

    val notNowLabel = stringResource(R.string.notice_not_now_label)
    OnboardingScreen(
        step = STEP,
        heading = stringResource(R.string.notice_heading),
        onHelp = onHelp,
        modifier = modifier,
        onBack = onBack,
        scrollState = scrollState,
        actions = {
            if (!uiState.readToEnd) {
                Text(
                    text = stringResource(R.string.notice_scroll_hint),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            PrimaryButton(
                text = stringResource(R.string.notice_accept),
                onClick = onAccept,
                enabled = uiState.readToEnd,
            )
            // TalkBack reads what the button does: "Not now" alone does not say it signs out.
            TextButton(
                onClick = onNotNow,
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = notNowLabel },
            ) {
                Text(stringResource(R.string.notice_not_now))
            }
        },
    ) {
        NOTICE_PARAGRAPHS.forEach { paragraph ->
            Text(
                text = stringResource(paragraph),
                style = MaterialTheme.typography.bodyLarge,
            )
        }
        TextButton(onClick = onOpenPrivacyNotice) {
            Text(stringResource(R.string.notice_privacy))
        }
    }

    if (uiState.privacyNoticeOpen) {
        AlertDialog(
            onDismissRequest = onClosePrivacyNotice,
            confirmButton = {
                TextButton(onClick = onClosePrivacyNotice) {
                    Text(stringResource(R.string.notice_privacy_close))
                }
            },
            title = { Text(stringResource(R.string.notice_privacy)) },
            text = { Text(stringResource(R.string.notice_privacy_placeholder)) },
            // A dialog opens its own window: it must block screenshots like the app window.
            properties = DialogProperties(securePolicy = SecureFlagPolicy.SecureOn),
        )
    }
}

@Preview(showBackground = true)
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ParticipantNoticeScreenPreview() {
    ThoughtLogTheme {
        ParticipantNoticeScreen(
            uiState = ParticipantNoticeUiState(),
            onReadToEnd = {},
            onAccept = {},
            onNotNow = {},
            onOpenPrivacyNotice = {},
            onClosePrivacyNotice = {},
            onBack = {},
            onHelp = {},
        )
    }
}
