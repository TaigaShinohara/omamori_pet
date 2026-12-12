package com.omamoripet.mobile.health

import java.time.Duration
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DayReserveReaderTest {

    private val zone = ZoneId.of("Asia/Tokyo")
    private val now = ZonedDateTime.of(2026, 12, 12, 9, 0, 0, 0, zone)

    private fun resting(vararg byDaysAgo: Pair<Long, Int>) = summarizeRestingHeartRate(
        byDaysAgo.map { now.minusDays(it.first).minusHours(2).toInstant() to it.second },
        now.toInstant(), zone
    )

    private val usualWeek = arrayOf(1L to 62, 2L to 61, 3L to 63, 4L to 62, 5L to 62)

    private fun night(daysAgo: Long, minutes: Long): SleepInterval {
        val woke = now.minusDays(daysAgo).withHour(7).toInstant()
        return SleepInterval(woke.minus(Duration.ofMinutes(minutes)), woke)
    }

    private val usualNights = (1L..7L).map { night(it, 420) }

    @Test
    fun baselineIsMedianSoABadDayDoesNotRaiseIt() {
        val summary = resting(0L to 72, *usualWeek)!!
        assertEquals(62, summary.bpm)
        assertEquals(10, summary.aboveTypicalBpm)
        assertEquals(now.minusHours(2).toInstant().toEpochMilli(), summary.measuredAtEpochMs)
    }

    @Test
    fun restingSignNeedsHistoryAndARecentValue() {
        assertNull(resting(0L to 72, 1L to 62)!!.aboveTypicalBpm)
        assertNull(resting(3L to 72, 4L to 62, 5L to 62, 6L to 62, 7L to 62, 8L to 62)!!.aboveTypicalBpm)
        assertNull(resting())
    }

    @Test
    fun shortNightIsMeasuredAgainstUsualNights() {
        assertEquals(120, shortSleepMinutes(usualNights + night(0, 300), now))
        assertNull(shortSleepMinutes(usualNights + night(0, 400), now))
        assertNull(shortSleepMinutes(usualNights.take(4) + night(0, 300), now))
    }

    @Test
    fun yesterdayEveningNapIsNotLastNight() {
        val nap = SleepInterval(
            now.minusDays(1).withHour(19).toInstant(), now.minusDays(1).withHour(20).toInstant()
        )
        val justAfterMidnight = now.withHour(0).withMinute(30)
        assertNull(shortSleepMinutes(usualNights + nap, justAfterMidnight))
    }
}
