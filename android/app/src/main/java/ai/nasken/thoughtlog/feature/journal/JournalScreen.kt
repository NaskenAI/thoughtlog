package ai.nasken.thoughtlog.feature.journal

import ai.nasken.thoughtlog.R
import ai.nasken.thoughtlog.data.model.JournalEntry
import ai.nasken.thoughtlog.ui.components.ComponentSizes
import ai.nasken.thoughtlog.ui.components.DayHeader
import ai.nasken.thoughtlog.ui.components.EmptyState
import ai.nasken.thoughtlog.ui.components.EntryCard
import ai.nasken.thoughtlog.ui.components.EntryChooserSheet
import ai.nasken.thoughtlog.ui.components.EntryType
import ai.nasken.thoughtlog.ui.components.NewEntryButton
import ai.nasken.thoughtlog.ui.components.ThoughtLogTopAppBar
import ai.nasken.thoughtlog.ui.components.moodWord
import ai.nasken.thoughtlog.ui.navigation.TestTags
import ai.nasken.thoughtlog.ui.theme.Spacing
import ai.nasken.thoughtlog.ui.theme.ThoughtLogTheme
import android.content.res.Configuration
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.LocalDate

/**
 * Connects the screen to its ViewModel. Keep this thin so [JournalScreen] stays previewable.
 * [entrySaved] is true when the Write screen saved an entry and came back here;
 * [onEntrySavedHandled] takes that note away again.
 */
@Composable
fun JournalRoute(
    onWrite: () -> Unit,
    onHelp: () -> Unit,
    entrySaved: Boolean,
    onEntrySavedHandled: () -> Unit,
    viewModel: JournalViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    // Midnight may have passed while the Journal was not in front: then "Today" is another day.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.onResumed() }
    val currentOnEntrySavedHandled by rememberUpdatedState(onEntrySavedHandled)
    LaunchedEffect(entrySaved) {
        if (entrySaved) {
            viewModel.onEntrySaved()
            currentOnEntrySavedHandled()
        }
    }
    JournalScreen(
        uiState = uiState,
        onNewEntry = viewModel::onNewEntry,
        onChooserClosed = viewModel::onChooserClosed,
        onWrite = {
            viewModel.onChooserClosed()
            onWrite()
        },
        onMessageShown = viewModel::onMessageShown,
        onHelp = onHelp,
    )
}

/**
 * The Journal home (design doc section 5): the entries under their days, newest first, and
 * the New entry button, which opens the chooser. An entry card has no tap action until task
 * D4 brings the entry detail.
 */
@Composable
fun JournalScreen(
    uiState: JournalUiState,
    onNewEntry: () -> Unit,
    onChooserClosed: () -> Unit,
    onWrite: () -> Unit,
    onMessageShown: () -> Unit,
    onHelp: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val snackbarHostState = remember { SnackbarHostState() }
    val message = uiState.message?.let { stringResource(it.words()) }
    val currentOnMessageShown by rememberUpdatedState(onMessageShown)
    LaunchedEffect(message) {
        if (message != null) {
            try {
                snackbarHostState.showSnackbar(message)
            } finally {
                // Also when the screen is left while the snackbar shows: on the way back
                // the message does not show a second time.
                currentOnMessageShown()
            }
        }
    }
    // Free room as high as the New entry button plus the space above and below it: the
    // last line can be scrolled clear of the button.
    val buttonRoom = Spacing.m + ComponentSizes.NewEntryButtonHeight + Spacing.m
    Scaffold(
        modifier = modifier.testTag(TestTags.JOURNAL_SCREEN),
        topBar = {
            ThoughtLogTopAppBar(
                title = stringResource(R.string.journal_title),
                onHelp = onHelp,
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        // Scaffold puts it at the bottom end, above the bottom bar of the tabs.
        floatingActionButton = {
            // Design doc section 5: it shrinks to the round button while the list scrolls
            // down. A scroll back up brings the words back.
            NewEntryButton(onClick = onNewEntry, expanded = !listState.lastScrolledForward)
        },
    ) { innerPadding ->
        // One sentence in place of the list. A journal that cannot be read is not called empty.
        val sentence = when {
            uiState.isUnreadable -> R.string.journal_unreadable
            uiState.showsEmptyState -> R.string.journal_empty
            else -> null
        }
        if (sentence != null) {
            EmptyState(
                text = stringResource(sentence),
                modifier = Modifier
                    .padding(innerPadding)
                    .padding(bottom = buttonRoom),
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                state = listState,
                contentPadding = PaddingValues(bottom = buttonRoom),
            ) {
                uiState.days.forEach { day ->
                    // The header of a day stays at the top while its entries scroll under it.
                    stickyHeader(key = day.date.toEpochDay()) { _ ->
                        DayHeader(
                            title = dayWords(day.label, day.entries.first().writtenAtEpochMillis),
                            count = day.entries.size,
                        )
                    }
                    items(items = day.entries, key = { it.id }) { entry ->
                        EntryCard(
                            type = EntryType.TYPED,
                            time = timeWords(entry.writtenAtEpochMillis),
                            preview = entry.text,
                            modifier = Modifier.padding(
                                start = Spacing.m,
                                end = Spacing.m,
                                bottom = Spacing.cardGap,
                            ),
                            mood = entry.mood?.let { stringResource(moodWord(it)) },
                            isPrivate = entry.isPrivate,
                        )
                    }
                }
            }
        }
    }
    if (uiState.chooserOpen) {
        // Task set 1 has only typed entries, so the chooser shows only Write.
        EntryChooserSheet(onDismiss = onChooserClosed, onWrite = onWrite)
    }
}

@StringRes
private fun JournalMessage.words(): Int =
    when (this) {
        JournalMessage.Saved -> R.string.journal_saved
    }

@Preview(showBackground = true)
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun JournalScreenPreview() {
    // Preview texts only, obviously not real entries. The times are counted from 1970.
    val today = listOf(
        previewEntry(id = "3", text = "Slept well.", hour = 21, mood = 3),
        previewEntry(id = "2", text = "A walk by the lake.", hour = 8, isPrivate = true),
    )
    val yesterday = listOf(previewEntry(id = "1", text = "First entry.", hour = -4))
    ThoughtLogTheme {
        JournalScreen(
            uiState = JournalUiState(
                days = listOf(
                    JournalDay(LocalDate.ofEpochDay(0), DayLabel.Today, today),
                    JournalDay(LocalDate.ofEpochDay(-1), DayLabel.Yesterday, yesterday),
                ),
            ),
            onNewEntry = {},
            onChooserClosed = {},
            onWrite = {},
            onMessageShown = {},
            onHelp = {},
        )
    }
}

private fun previewEntry(
    id: String,
    text: String,
    hour: Int,
    isPrivate: Boolean = false,
    mood: Int? = null,
): JournalEntry {
    val millis = hour * 3_600_000L
    return JournalEntry(
        id = id,
        text = text,
        writtenAtEpochMillis = millis,
        isPrivate = isPrivate,
        mood = mood,
        createdAtEpochMillis = millis,
        updatedAtEpochMillis = millis,
    )
}
