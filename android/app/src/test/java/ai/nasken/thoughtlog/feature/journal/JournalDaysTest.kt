package ai.nasken.thoughtlog.feature.journal

import ai.nasken.thoughtlog.data.model.JournalEntry
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * The days of the Journal. Expected, from design doc section 5: day headers "Today",
 * "Yesterday", then dates; and from spec FR-P-10 and FR-P-18: newest first, grouped by day.
 * The times are test times: India is five and a half hours ahead of UTC.
 */
class JournalDaysTest {
    private val india = ZoneId.of("Asia/Kolkata")
    private val today = LocalDate.of(2026, 3, 3)

    @Test
    fun `entries are grouped under Today, Yesterday and then dates, newest first`() {
        val entries = listOf(
            entry("a", "2026-03-03T16:10:00Z"),
            entry("b", "2026-03-03T08:00:00Z"),
            entry("c", "2026-03-03T02:00:00Z"),
            entry("d", "2026-03-02T15:00:00Z"),
            entry("e", "2026-03-02T05:00:00Z"),
            entry("f", "2026-02-23T06:00:00Z"),
        )

        val days = journalDays(entries, india, today)

        assertEquals(
            listOf(DayLabel.Today, DayLabel.Yesterday, DayLabel.Date),
            days.map { it.label },
        )
        assertEquals(
            listOf(LocalDate.of(2026, 3, 3), LocalDate.of(2026, 3, 2), LocalDate.of(2026, 2, 23)),
            days.map { it.date },
        )
        assertEquals(
            listOf(listOf("a", "b", "c"), listOf("d", "e"), listOf("f")),
            days.map { day -> day.entries.map { it.id } },
        )
    }

    @Test
    fun `a day starts at midnight on the phone's clock, not at midnight UTC`() {
        // 18:29:59 UTC is 23:59:59 in India; one second later it is the next day there.
        val entries = listOf(
            entry("after midnight", "2026-03-02T18:30:00Z"),
            entry("before midnight", "2026-03-02T18:29:59Z"),
        )

        val inIndia = journalDays(entries, india, today)
        val inUtc = journalDays(entries, ZoneOffset.UTC, LocalDate.of(2026, 3, 2))

        assertEquals(listOf(DayLabel.Today, DayLabel.Yesterday), inIndia.map { it.label })
        assertEquals(listOf(listOf("after midnight"), listOf("before midnight")), ids(inIndia))
        assertEquals(listOf(DayLabel.Today), inUtc.map { it.label })
        assertEquals(listOf(listOf("after midnight", "before midnight")), ids(inUtc))
    }

    @Test
    fun `no entries give no days`() {
        assertEquals(emptyList<JournalDay>(), journalDays(emptyList(), india, today))
    }

    @Test
    fun `only today and the day before have a word`() {
        assertEquals(DayLabel.Today, dayLabel(LocalDate.of(2026, 3, 3), today))
        assertEquals(DayLabel.Yesterday, dayLabel(LocalDate.of(2026, 3, 2), today))
        assertEquals(DayLabel.Date, dayLabel(LocalDate.of(2026, 3, 1), today))
        // An entry about a later day than today (the phone's clock was set back): a date too.
        assertEquals(DayLabel.Date, dayLabel(LocalDate.of(2026, 3, 4), today))
    }

    private fun ids(days: List<JournalDay>): List<List<String>> =
        days.map { day -> day.entries.map { it.id } }

    private fun entry(
        id: String,
        writtenAt: String,
    ): JournalEntry {
        val millis = Instant.parse(writtenAt).toEpochMilli()
        return JournalEntry(
            id = id,
            text = "Test entry $id",
            writtenAtEpochMillis = millis,
            isPrivate = false,
            mood = null,
            createdAtEpochMillis = millis,
            updatedAtEpochMillis = millis,
        )
    }
}
