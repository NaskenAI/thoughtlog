package ai.nasken.thoughtlog.feature.journal

import ai.nasken.thoughtlog.data.model.JournalEntry
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Which word names a day (design doc section 5): "Today", "Yesterday", or the date as the
 * phone's language writes it. The words live in strings.xml; the screen picks them.
 */
enum class DayLabel { Today, Yesterday, Date }

/** One day of the Journal: what its header says and its entries, newest first. */
data class JournalDay(val date: LocalDate, val label: DayLabel, val entries: List<JournalEntry>)

/**
 * Groups [entries] by the day they are about, as a clock in [zone] shows it. The entries come
 * newest first and stay in that order, so the days are newest first too. A day without an
 * entry has no header.
 */
fun journalDays(
    entries: List<JournalEntry>,
    zone: ZoneId,
    today: LocalDate,
): List<JournalDay> =
    entries
        .groupBy { Instant.ofEpochMilli(it.writtenAtEpochMillis).atZone(zone).toLocalDate() }
        .map { (date, entriesOfTheDay) ->
            JournalDay(date = date, label = dayLabel(date, today), entries = entriesOfTheDay)
        }

/** The word for [date] when today is [today]. */
fun dayLabel(
    date: LocalDate,
    today: LocalDate,
): DayLabel =
    when (date) {
        today -> DayLabel.Today
        today.minusDays(1) -> DayLabel.Yesterday
        else -> DayLabel.Date
    }
