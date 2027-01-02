package ai.nasken.thoughtlog.feature.journal

import ai.nasken.thoughtlog.R
import ai.nasken.thoughtlog.data.model.JournalEntry
import ai.nasken.thoughtlog.ui.components.ConfirmationDialog
import ai.nasken.thoughtlog.ui.components.moodWord
import ai.nasken.thoughtlog.ui.theme.Sizes
import ai.nasken.thoughtlog.ui.theme.Spacing
import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDialog
import androidx.compose.material3.TimePickerDialogDefaults
import androidx.compose.material3.TimePickerDisplayMode
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import java.time.Instant
import java.time.ZoneOffset

/**
 * The dialog of the Write screen that is open, if one is. Each dialog is a window of its own,
 * so each sets FLAG_SECURE itself, like the app's window.
 */
@Composable
internal fun WriteDialogs(
    uiState: WriteUiState,
    onMoodChosen: (Int?) -> Unit,
    onDateChosen: (Long) -> Unit,
    onTimeChosen: (hour: Int, minute: Int) -> Unit,
    onDiscard: () -> Unit,
    onDismiss: () -> Unit,
) {
    when (uiState.dialog) {
        WriteDialog.Discard ->
            ConfirmationDialog(
                title = stringResource(R.string.write_discard_title),
                text = stringResource(R.string.write_discard_text),
                confirmLabel = stringResource(R.string.write_discard_confirm),
                onConfirm = onDiscard,
                onDismiss = onDismiss,
                dismissLabel = stringResource(R.string.write_discard_dismiss),
                destructive = true,
            )

        WriteDialog.Mood ->
            MoodDialog(current = uiState.mood, onChosen = onMoodChosen, onDismiss = onDismiss)

        WriteDialog.Date ->
            EntryDateDialog(
                pickers = uiState.pickers,
                onChosen = onDateChosen,
                onDismiss = onDismiss,
            )

        WriteDialog.Time ->
            EntryTimeDialog(
                pickers = uiState.pickers,
                timeInFuture = uiState.timeInFuture,
                onChosen = onTimeChosen,
                onDismiss = onDismiss,
            )

        null -> Unit
    }
}

/**
 * The five mood words and "No mood", which takes the mood off again (design doc section 6.1:
 * "the five labelled choices"). A tap on a row chooses it and closes the dialog.
 */
@Composable
private fun MoodDialog(
    current: Int?,
    onChosen: (Int?) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.dialog_cancel))
            }
        },
        title = { Text(stringResource(R.string.write_mood)) },
        text = {
            // The rows scroll when they do not all fit: a large font on a small screen.
            Column(
                modifier = Modifier
                    .selectableGroup()
                    .verticalScroll(rememberScrollState()),
            ) {
                JournalEntry.MOODS.forEach { mood ->
                    MoodRow(
                        label = stringResource(moodWord(mood)),
                        selected = mood == current,
                        onClick = { onChosen(mood) },
                    )
                }
                MoodRow(
                    label = stringResource(R.string.write_mood_none),
                    selected = current == null,
                    onClick = { onChosen(null) },
                )
            }
        },
        properties = DialogProperties(securePolicy = SecureFlagPolicy.SecureOn),
    )
}

@Composable
private fun MoodRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    // The whole row is the tap target, so the radio button itself takes no taps.
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = Sizes.touchTarget)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(text = label, style = MaterialTheme.typography.bodyLarge)
    }
}

/**
 * Material's date picker for the day the entry is about. A day after today cannot be chosen
 * (proposed, docs/questions-android.md, row 34). The picker names a day by its midnight in
 * UTC, and so do [pickers] and [onChosen].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EntryDateDialog(
    pickers: PickerStart,
    onChosen: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val today = pickers.todayUtcMillis
    val thisYear = remember(today) { Instant.ofEpochMilli(today).atZone(ZoneOffset.UTC).year }
    val untilToday = remember(today) {
        object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean = utcTimeMillis <= today

            override fun isSelectableYear(year: Int): Boolean = year <= thisYear
        }
    }
    val state = rememberDatePickerState(
        initialSelectedDateMillis = pickers.dateUtcMillis,
        yearRange = DatePickerDefaults.YearRange.first..thisYear,
        selectableDates = untilToday,
    )
    val chosenDay = state.selectedDateMillis
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = { if (chosenDay != null) onChosen(chosenDay) },
                enabled = chosenDay != null,
            ) {
                Text(stringResource(R.string.dialog_ok))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.dialog_cancel))
            }
        },
        properties = DialogProperties(
            // As Material's own default for this dialog: it sets its width itself.
            usePlatformDefaultWidth = false,
            securePolicy = SecureFlagPolicy.SecureOn,
        ),
    ) {
        DatePicker(state = state)
    }
}

/**
 * Material's time picker, as a clock face or, with the button in the corner, as two fields to
 * type into. It cannot switch off the hours that have not come yet, so the ViewModel checks
 * the choice, and [timeInFuture] shows the sentence that says why the picker is still open.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EntryTimeDialog(
    pickers: PickerStart,
    timeInFuture: Boolean,
    onChosen: (hour: Int, minute: Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val state = rememberTimePickerState(
        initialHour = pickers.hour,
        initialMinute = pickers.minute,
        is24Hour = DateFormat.is24HourFormat(LocalContext.current),
    )
    var typed by rememberSaveable { mutableStateOf(false) }
    val displayMode = if (typed) TimePickerDisplayMode.Input else TimePickerDisplayMode.Picker
    TimePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = { onChosen(state.hour, state.minute) }) {
                Text(stringResource(R.string.dialog_ok))
            }
        },
        title = { TimePickerDialogDefaults.Title(displayMode = displayMode) },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            securePolicy = SecureFlagPolicy.SecureOn,
        ),
        modeToggleButton = {
            TimePickerDialogDefaults.DisplayModeToggle(
                onDisplayModeChange = { typed = !typed },
                displayMode = displayMode,
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.dialog_cancel))
            }
        },
    ) {
        // As wide as the picker, whose sizes are fixed: the sentence wraps in that width. Left
        // to itself it made the dialog as wide as the screen at 200% font.
        Column(modifier = Modifier.width(IntrinsicSize.Min)) {
            if (typed) TimeInput(state = state) else TimePicker(state = state)
            if (timeInFuture) {
                Text(
                    text = stringResource(R.string.write_time_in_future),
                    // TalkBack reads the sentence when it appears.
                    modifier = Modifier
                        .padding(top = Spacing.s)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}
