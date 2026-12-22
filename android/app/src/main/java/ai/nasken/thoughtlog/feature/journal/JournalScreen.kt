package ai.nasken.thoughtlog.feature.journal

import ai.nasken.thoughtlog.R
import ai.nasken.thoughtlog.data.model.JournalEntry
import ai.nasken.thoughtlog.ui.components.ComponentSizes
import ai.nasken.thoughtlog.ui.components.NewEntryButton
import ai.nasken.thoughtlog.ui.components.PrimaryButton
import ai.nasken.thoughtlog.ui.components.ThoughtLogTopAppBar
import ai.nasken.thoughtlog.ui.navigation.TestTags
import ai.nasken.thoughtlog.ui.theme.Spacing
import ai.nasken.thoughtlog.ui.theme.ThoughtLogTheme
import android.text.format.DateUtils
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch

/** Connects the screen to its ViewModel. Keep this thin so [JournalScreen] stays previewable. */
@Composable
fun JournalRoute(
    onHelp: () -> Unit,
    viewModel: JournalViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    JournalScreen(
        uiState = uiState,
        onDraftChanged = viewModel::onDraftChanged,
        onSave = viewModel::saveDraft,
        onDelete = viewModel::deleteEntry,
        onHelp = onHelp,
    )
}

@Composable
fun JournalScreen(
    uiState: JournalUiState,
    onDraftChanged: (String) -> Unit,
    onSave: () -> Unit,
    onDelete: (String) -> Unit,
    onHelp: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Until task D3 brings the Write screen, "New entry" leads to the entry field of this
    // screen: it gets the focus and the keyboard opens.
    val entryField = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    Scaffold(
        modifier = modifier.testTag(TestTags.JOURNAL_SCREEN),
        topBar = {
            ThoughtLogTopAppBar(
                title = stringResource(R.string.journal_title),
                onHelp = onHelp,
            )
        },
        // Scaffold puts it at the bottom end, above the bottom bar of the tabs.
        floatingActionButton = {
            NewEntryButton(
                onClick = {
                    scope.launch {
                        // The entry field is the first item of the list, and a lazy list drops
                        // an item that is scrolled out of sight. Asking a field that is not
                        // there for the focus throws. So first back to the start.
                        listState.scrollToItem(0)
                        entryField.requestFocus()
                        keyboard?.show()
                    }
                },
            )
        },
    ) { innerPadding ->
        // One list for everything under the top bar, so at a large font all of it can be
        // scrolled into sight. The list ends with free room as high as the New entry button
        // plus the space above and below it: the last line can be scrolled clear of the button.
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = Spacing.m),
            state = listState,
            contentPadding = PaddingValues(
                bottom = Spacing.m + ComponentSizes.NewEntryButtonHeight + Spacing.m,
            ),
        ) {
            item {
                OutlinedTextField(
                    value = uiState.draft,
                    onValueChange = onDraftChanged,
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(entryField),
                    label = { Text(stringResource(R.string.journal_draft_label)) },
                    supportingText = {
                        Text(stringResource(R.string.journal_chars_left, uiState.remainingChars))
                    },
                    minLines = 3,
                )
                Spacer(Modifier.height(Spacing.s))
                PrimaryButton(
                    text = stringResource(R.string.journal_save),
                    onClick = onSave,
                    enabled = uiState.canSave,
                )
                Spacer(Modifier.height(Spacing.m))
            }
            if (uiState.showsEmptyState) {
                item {
                    Text(
                        text = stringResource(R.string.journal_empty),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            } else {
                items(uiState.entries, key = { it.id }) { entry ->
                    EntryCard(entry = entry, onDelete = { onDelete(entry.id) })
                    Spacer(Modifier.height(Spacing.s))
                }
            }
        }
    }
}

@Composable
private fun EntryCard(
    entry: JournalEntry,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(Spacing.cardGap)) {
            Text(text = entry.text, style = MaterialTheme.typography.bodyLarge)
            // TalkBack must name the entry, not only the action (design doc, Accessibility).
            // DateUtils follows the phone's language and 12/24-hour setting.
            val createdAt = DateUtils.formatDateTime(
                LocalContext.current,
                entry.createdAtEpochMillis,
                DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME,
            )
            val deleteLabel = stringResource(R.string.journal_delete_entry_from, createdAt)
            TextButton(
                onClick = onDelete,
                modifier = Modifier.semantics { contentDescription = deleteLabel },
            ) {
                Text(stringResource(R.string.journal_delete))
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun JournalScreenPreview() {
    ThoughtLogTheme {
        JournalScreen(
            uiState = JournalUiState(
                draft = "Today was calm.",
                entries = listOf(
                    previewEntry(id = "2", text = "Slept well."),
                    previewEntry(id = "1", text = "First entry."),
                ),
            ),
            onDraftChanged = {},
            onSave = {},
            onDelete = {},
            onHelp = {},
        )
    }
}

private fun previewEntry(
    id: String,
    text: String,
): JournalEntry =
    JournalEntry(
        id = id,
        text = text,
        writtenAtEpochMillis = 0L,
        isPrivate = false,
        mood = null,
        createdAtEpochMillis = 0L,
        updatedAtEpochMillis = 0L,
    )
