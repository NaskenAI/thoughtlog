package ai.nasken.thoughtlog.feature.journal

import java.time.Clock
import java.time.Instant
import java.time.ZoneId

/** A clock a test sets by hand: time passes and the time zone changes only when the test says. */
class TestClock(var now: Instant, var zoneId: ZoneId) : Clock() {
    override fun getZone(): ZoneId = zoneId

    override fun withZone(zone: ZoneId): Clock = TestClock(now, zone)

    override fun instant(): Instant = now
}
