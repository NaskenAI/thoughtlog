package ai.nasken.thoughtlog.ui.components

import ai.nasken.thoughtlog.R
import ai.nasken.thoughtlog.ui.theme.Spacing
import ai.nasken.thoughtlog.ui.theme.ThoughtLogTheme
import android.content.res.Configuration
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.window.SecureFlagPolicy

/**
 * The choices for a new entry (design doc sections 3 and 5): Write, Photo of a page and Voice
 * note, one row each in this order, and "Or upload a PDF" below them. A choice shows only when
 * its action is given; task set 1 (D3) gives only Write.
 */
@Composable
fun EntryChooserContent(
    onWrite: () -> Unit,
    modifier: Modifier = Modifier,
    onPhoto: (() -> Unit)? = null,
    onVoice: (() -> Unit)? = null,
    onUploadPdf: (() -> Unit)? = null,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        ChooserRow(
            type = EntryType.TYPED,
            name = R.string.chooser_write,
            line = R.string.chooser_write_line,
            onClick = onWrite,
        )
        if (onPhoto != null) {
            ChooserRow(
                type = EntryType.HANDWRITTEN,
                name = R.string.chooser_photo,
                line = R.string.chooser_photo_line,
                onClick = onPhoto,
            )
        }
        if (onVoice != null) {
            ChooserRow(
                type = EntryType.VOICE,
                name = R.string.chooser_voice,
                line = R.string.chooser_voice_line,
                onClick = onVoice,
            )
        }
        if (onUploadPdf != null) {
            TextButton(
                onClick = onUploadPdf,
                modifier = Modifier.padding(horizontal = Spacing.s),
            ) {
                Text(stringResource(R.string.chooser_pdf))
            }
        }
    }
}

/**
 * [EntryChooserContent] in a bottom sheet. The sheet has its own window, so it sets
 * FLAG_SECURE itself: without it a screenshot would show the sheet over a black app.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EntryChooserSheet(
    onDismiss: () -> Unit,
    onWrite: () -> Unit,
    modifier: Modifier = Modifier,
    onPhoto: (() -> Unit)? = null,
    onVoice: (() -> Unit)? = null,
    onUploadPdf: (() -> Unit)? = null,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        modifier = modifier,
        properties = ModalBottomSheetProperties(securePolicy = SecureFlagPolicy.SecureOn),
    ) {
        EntryChooserContent(
            onWrite = onWrite,
            modifier = Modifier.padding(bottom = Spacing.m),
            onPhoto = onPhoto,
            onVoice = onVoice,
            onUploadPdf = onUploadPdf,
        )
    }
}

/** One choice: the type icon, its name and one line under it; the whole row is one button. */
@Composable
private fun ChooserRow(
    type: EntryType,
    @StringRes name: Int,
    @StringRes line: Int,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = ComponentSizes.ChooserRow)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = Spacing.m, vertical = Spacing.s),
        horizontalArrangement = Arrangement.spacedBy(Spacing.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // No content description: the name next to it says what the row does.
        Icon(
            painter = painterResource(type.icon),
            contentDescription = null,
            modifier = Modifier.size(ComponentSizes.Icon),
        )
        Column {
            Text(text = stringResource(name), style = MaterialTheme.typography.titleMedium)
            Text(
                text = stringResource(line),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Preview(showBackground = true)
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun EntryChooserContentPreview() {
    ThoughtLogTheme {
        Surface {
            EntryChooserContent(onWrite = {}, onPhoto = {}, onVoice = {}, onUploadPdf = {})
        }
    }
}
