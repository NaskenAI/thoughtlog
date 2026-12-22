package ai.nasken.thoughtlog.di

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.util.TimeZone

/** The app's clock: the phone's time, and the phone's time zone of this moment. */
class PhoneClockTest {
    @Test
    fun `the zone follows a change of the time zone`() {
        val before = TimeZone.getDefault()
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("Asia/Kolkata"))
            assertEquals(ZoneId.of("Asia/Kolkata"), PhoneClock.zone)

            TimeZone.setDefault(TimeZone.getTimeZone("Europe/Berlin"))
            assertEquals(ZoneId.of("Europe/Berlin"), PhoneClock.zone)
        } finally {
            TimeZone.setDefault(before)
        }
    }

    @Test
    fun `the time is the time of now`() {
        val before = System.currentTimeMillis()
        val now = PhoneClock.millis()
        val after = System.currentTimeMillis()

        assertTrue(now in before..after)
    }
}
