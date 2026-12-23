package ai.nasken.thoughtlog.feature.journal

import ai.nasken.thoughtlog.R
import ai.nasken.thoughtlog.data.model.JournalEntry
import ai.nasken.thoughtlog.ui.components.ThoughtLogTopAppBar
import ai.nasken.thoughtlog.ui.components.moodWord
import ai.nasken.thoughtlog.ui.navigation.TestTags
import ai.nasken.thoughtlog.ui.theme.Sizes
import ai.nasken.thoughtlog.ui.theme.Spacing
import ai.nasken.thoughtlog.ui.theme.ThoughtLogTheme
import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.first
import kotlin.math.max

/** Connects the Write screen to its ViewModel. Thin, so [WriteScreen] stays previewable. */
@Composable
fun WriteRoute(
    onSaved: () -> Unit,
    onClosed: () -> Unit,
    onHelp: () -> Unit,
    viewModel: WriteViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    // "Saved" and "closed" are one-off events kept as state: leave the screen, then say it
    // is done.
    val currentOnSaved by rememberUpdatedState(onSaved)
    LaunchedEffect(uiState.saved) {
        if (uiState.saved) {
            currentOnSaved()
            viewModel.onSavedHandled()
        }
    }
    val currentOnClosed by rememberUpdatedState(onClosed)
    LaunchedEffect(uiState.closed) {
        if (uiState.closed) {
            currentOnClosed()
            viewModel.onClosedHandled()
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.onResumed() }
    // The draft goes to the database when the app goes to the background, and when another
    // screen of the app covers this one (Help).
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { viewModel.onScreenLeft() }
    DisposableEffect(viewModel) {
        onDispose { viewModel.onScreenLeft() }
    }
    // The phone's Back asks like Close does (design doc section 6.1).
    BackHandler(onBack = viewModel::onCloseRequested)
    // Once the draft is read, the field takes the focus: the keyboard opens and the patient
    // can type at once. The Route asks for it, so a preview or a layout test of the screen
    // alone opens no keyboard.
    val fieldFocus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val windowInfo = LocalWindowInfo.current
    LaunchedEffect(uiState.isLoading) {
        if (!uiState.isLoading) {
            fieldFocus.requestFocus()
            // The chooser sheet is a window of its own and may still have the window focus.
            // Android 8 then does not always open the keyboard (seen on the API 26 emulator
            // in about one of ten openings): ask again once this window has the focus.
            snapshotFlow { windowInfo.isWindowFocused }.first { it }
            keyboard?.show()
        }
    }
    WriteScreen(
        uiState = uiState,
        text = viewModel.text,
        textStatus = viewModel.textStatus,
        onClose = viewModel::onCloseRequested,
        onSave = viewModel::save,
        onHelp = onHelp,
        onChangeTime = viewModel::onChangeTimeRequested,
        onMood = viewModel::onMoodRequested,
        onPrivateChanged = viewModel::onPrivateChanged,
        onMoodChosen = viewModel::onMoodChosen,
        onDateChosen = viewModel::onDateChosen,
        onTimeChosen = viewModel::onTimeChosen,
        onDiscard = viewModel::discard,
        onDialogDismissed = viewModel::onDialogDismissed,
        fieldFocus = fieldFocus,
    )
}

/**
 * The Write screen (design doc section 6.1): a full-screen editor. Under the bar the line with
 * the day and time the entry is about, then the text, and above the keyboard the tool row
 * with Mood and Keep private. [text] is the field's own state; [textStatus] says where it
 * stands against the limit of 10,000 characters.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WriteScreen(
    uiState: WriteUiState,
    text: TextFieldState,
    textStatus: TextStatus,
    onClose: () -> Unit,
    onSave: () -> Unit,
    onHelp: () -> Unit,
    onChangeTime: () -> Unit,
    onMood: () -> Unit,
    onPrivateChanged: (Boolean) -> Unit,
    onMoodChosen: (Int?) -> Unit,
    onDateChosen: (Long) -> Unit,
    onTimeChosen: (hour: Int, minute: Int) -> Unit,
    onDiscard: () -> Unit,
    onDialogDismissed: () -> Unit,
    modifier: Modifier = Modifier,
    fieldFocus: FocusRequester = remember { FocusRequester() },
) {
    Scaffold(
        modifier = modifier.testTag(TestTags.WRITE_SCREEN),
        topBar = {
            val saveLabel = stringResource(R.string.write_save_label)
            ThoughtLogTopAppBar(
                title = stringResource(R.string.write_title),
                onClose = onClose,
                closeLabel = stringResource(R.string.write_close),
                onHelp = onHelp,
                actions = {
                    TextButton(
                        onClick = onSave,
                        modifier = Modifier.semantics { contentDescription = saveLabel },
                        // Design doc: Save is on once there is text. Over the limit it is off.
                        enabled = textStatus.canBeSaved && !uiState.isLoading,
                    ) {
                        Text(stringResource(R.string.write_save))
                    }
                },
            )
        },
    ) { innerPadding ->
        WritePage(
            minFieldHeight = minFieldHeight(),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                // The tool row stays above the keyboard; the text takes the room in between.
                .imePadding(),
        ) {
            WhenLine(
                day = dayWords(uiState.writtenDay, uiState.writtenAtEpochMillis),
                time = timeWords(uiState.writtenAtEpochMillis),
                onChange = onChangeTime,
            )
            TextField(
                state = text,
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(fieldFocus),
                // Nothing is typed until the draft was read: it would be overwritten.
                readOnly = uiState.isLoading,
                textStyle = MaterialTheme.typography.bodyLarge,
                placeholder = { Text(stringResource(R.string.write_placeholder)) },
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                ),
                // The page itself is the field: no box and no line under it.
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                ),
            )
            Column {
                LimitLine(status = textStatus)
                ToolRow(
                    mood = uiState.mood,
                    isPrivate = uiState.isPrivate,
                    onMood = onMood,
                    onPrivateChanged = onPrivateChanged,
                )
            }
        }
    }
    WriteDialogs(
        uiState = uiState,
        onMoodChosen = onMoodChosen,
        onDateChosen = onDateChosen,
        onTimeChosen = onTimeChosen,
        onDiscard = onDiscard,
        onDismiss = onDialogDismissed,
    )
}

/** The lines of text the field always has room for (see [WritePage]). */
private const val MIN_FIELD_LINES = 2

/**
 * The least height of the text field: two lines of the entry's text at the font size of the
 * phone, with the room Material's field keeps above and under its text.
 */
@Composable
private fun minFieldHeight(): Dp {
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.bodyLarge
    // The lines are measured, not worked out from the style: at a large font Android does
    // not scale every size alike, so the style's line height times the font scale is not
    // the height of a line on screen. A line break alone makes two lines.
    val lines = remember(measurer, style) {
        measurer.measure(text = "\n".repeat(MIN_FIELD_LINES - 1), style = style).size.height
    }
    val aroundTheText = TextFieldDefaults.contentPaddingWithoutLabel()
    return with(LocalDensity.current) { lines.toDp() } +
        aroundTheText.calculateTopPadding() +
        aroundTheText.calculateBottomPadding()
}

/**
 * The page under the bar. [content] is three things, from top to bottom: the line with the
 * day, the text field, and the rows under the field. The field takes the room the others
 * leave, as `weight(1f)` in a Column would give it, but it is never lower than
 * [minFieldHeight]. Where the room is too small for that (a small phone at 200% font with
 * the keyboard open), the page is higher than its room and scrolls. With `weight` the field
 * had no height left there, and what was typed could not be seen.
 */
@Composable
private fun WritePage(
    minFieldHeight: Dp,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Layout(
        content = content,
        // The caller's modifier fills the room. A scrolling parent hands that room on as the
        // least height of its content and sets no greatest height.
        modifier = modifier.verticalScroll(rememberScrollState()),
    ) { measurables, constraints ->
        val (dayLine, field, underField) = measurables
        val room = constraints.minHeight
        val asHighAsItNeeds = constraints.copy(minHeight = 0)
        val dayLinePlaceable = dayLine.measure(asHighAsItNeeds)
        val underFieldPlaceable = underField.measure(asHighAsItNeeds)
        val fieldHeight = max(
            room - dayLinePlaceable.height - underFieldPlaceable.height,
            minFieldHeight.roundToPx(),
        )
        val fieldPlaceable = field.measure(
            constraints.copy(minHeight = fieldHeight, maxHeight = fieldHeight),
        )
        val fieldTop = dayLinePlaceable.height
        val underFieldTop = fieldTop + fieldHeight
        layout(constraints.maxWidth, underFieldTop + underFieldPlaceable.height) {
            dayLinePlaceable.placeRelative(0, 0)
            fieldPlaceable.placeRelative(0, fieldTop)
            underFieldPlaceable.placeRelative(0, underFieldTop)
        }
    }
}

/**
 * "Today, 9:40 pm · Change" (design doc section 6.1). The whole line is one tap target; at a
 * large font "Change" moves to a second line.
 */
@Composable
private fun WhenLine(
    day: String,
    time: String,
    onChange: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FlowRow(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = Sizes.touchTarget)
            .clickable(
                onClickLabel = stringResource(R.string.write_change_label),
                role = Role.Button,
                onClick = onChange,
            )
            .padding(horizontal = Spacing.m),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = stringResource(R.string.write_when, day, time),
            modifier = Modifier.align(Alignment.CenterVertically),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
        Text(
            text = stringResource(R.string.write_change),
            modifier = Modifier.align(Alignment.CenterVertically),
            color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.labelLarge,
        )
    }
}

/**
 * Near the limit: how many characters are left. Over the limit: one sentence that says why
 * Save is off. Else nothing.
 */
@Composable
private fun LimitLine(
    status: TextStatus,
    modifier: Modifier = Modifier,
) {
    val padding = Modifier.padding(horizontal = Spacing.m, vertical = Spacing.xs)
    if (status.isOverLimit) {
        val over = -status.charsLeft
        Text(
            text = pluralStringResource(
                R.plurals.write_over_limit,
                over,
                over,
                JournalEntry.MAX_TEXT_LENGTH,
            ),
            // TalkBack reads the sentence when it appears.
            modifier = modifier
                .then(padding)
                .semantics { liveRegion = LiveRegionMode.Polite },
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodyMedium,
        )
    } else if (status.showsCounter) {
        Text(
            text = pluralStringResource(
                R.plurals.write_chars_left,
                status.charsLeft,
                status.charsLeft,
            ),
            modifier = modifier.then(padding),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

/** Mood and Keep private. At a large font the second chip moves to a line of its own. */
@Composable
private fun ToolRow(
    mood: Int?,
    isPrivate: Boolean,
    onMood: () -> Unit,
    onPrivateChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val chooseMood = stringResource(R.string.write_mood_label)
    // The line around a chip is `outline`. Material's own choice, `outlineVariant`, has no
    // checked contrast pair on the page colour.
    val chipLine = MaterialTheme.colorScheme.outline
    FlowRow(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.m),
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        AssistChip(
            onClick = onMood,
            label = {
                Text(
                    if (mood == null) {
                        stringResource(R.string.write_mood)
                    } else {
                        stringResource(R.string.write_mood_chosen, stringResource(moodWord(mood)))
                    },
                )
            },
            // TalkBack reads the words on the chip, and then what a tap does.
            modifier = Modifier.semantics { onClick(label = chooseMood, action = null) },
            border = AssistChipDefaults.assistChipBorder(enabled = true, borderColor = chipLine),
        )
        // A filter chip is a checkbox for TalkBack: "Keep private, checked". For the eye the
        // chip that is on is filled and has a check mark: not by colour alone (design doc 15).
        FilterChip(
            selected = isPrivate,
            onClick = { onPrivateChanged(!isPrivate) },
            label = { Text(stringResource(R.string.write_keep_private)) },
            leadingIcon = { ChipIcon(R.drawable.ic_lock) },
            trailingIcon = if (isPrivate) {
                { ChipIcon(R.drawable.ic_check) }
            } else {
                null
            },
            border = FilterChipDefaults.filterChipBorder(
                enabled = true,
                selected = isPrivate,
                borderColor = chipLine,
            ),
        )
    }
}

/** An icon on a chip. No content description: the chip's label and state say it all. */
@Composable
private fun ChipIcon(
    @DrawableRes icon: Int,
) {
    Icon(
        painter = painterResource(icon),
        contentDescription = null,
        modifier = Modifier.size(FilterChipDefaults.IconSize),
    )
}

@Preview(showBackground = true)
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun WriteScreenPreview() {
    // Preview text only, obviously not a real entry.
    val text = remember { TextFieldState("Slept well.") }
    ThoughtLogTheme {
        WriteScreen(
            uiState = WriteUiState(isLoading = false, mood = 3, isPrivate = true),
            text = text,
            textStatus = TextStatus.of(text.text),
            onClose = {},
            onSave = {},
            onHelp = {},
            onChangeTime = {},
            onMood = {},
            onPrivateChanged = {},
            onMoodChosen = {},
            onDateChosen = {},
            onTimeChosen = { _, _ -> },
            onDiscard = {},
            onDialogDismissed = {},
        )
    }
}
