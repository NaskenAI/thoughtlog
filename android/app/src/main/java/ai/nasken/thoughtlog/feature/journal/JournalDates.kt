package ai.nasken.thoughtlog.feature.journal

import ai.nasken.thoughtlog.R
import android.text.format.DateUtils
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource

/**
 * The words for a day (design doc section 5): "Today", "Yesterday", or the date as the phone's
 * language writes it, with the short weekday and the short month. [epochMillis] is any moment
 * of that day.
 */
@Composable
fun dayWords(
    label: DayLabel,
    epochMillis: Long,
): String =
    when (label) {
        DayLabel.Today -> stringResource(R.string.day_today)
        DayLabel.Yesterday -> stringResource(R.string.day_yesterday)
        DayLabel.Date -> DateUtils.formatDateTime(LocalContext.current, epochMillis, DATE_FLAGS)
    }

/** The time of day as the phone writes it: its language, and its 12 or 24 hour setting. */
@Composable
fun timeWords(epochMillis: Long): String =
    DateUtils.formatDateTime(LocalContext.current, epochMillis, DateUtils.FORMAT_SHOW_TIME)

// DateUtils adds the year by itself when the day is not in this year.
private const val DATE_FLAGS =
    DateUtils.FORMAT_SHOW_DATE or
        DateUtils.FORMAT_SHOW_WEEKDAY or
        DateUtils.FORMAT_ABBREV_WEEKDAY or
        DateUtils.FORMAT_ABBREV_MONTH
