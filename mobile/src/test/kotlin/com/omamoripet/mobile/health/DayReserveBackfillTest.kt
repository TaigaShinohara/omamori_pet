package com.omamoripet.mobile.health

import com.omamoripet.mobile.data.BodySigns
import com.omamoripet.shared.domain.ReserveSignal
import java.time.Duration
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DayReserveBackfillTest {

    private val now = ZonedDateTime.of(2026, 12, 13, 11, 0, 0, 0, ZoneId.of("Asia/Tokyo"))
    private val today = now.toLocalDate().toEpochDay()

    /** daysAgo の朝7時に起きた睡眠。 */
    private fun sleep(daysAgo: Long, minutes: Long): SleepInterval {
        val woke = now.minusDays(daysAgo).withHour(7).toInstant()
        return SleepInterval(woke.minus(Duration.ofMinutes(minutes)), woke)
    }

    private fun night(daysAgo: Long, value: Double) = now.minusDays(daysAgo).withHour(3).toInstant() to value

    private fun List<BodySigns>.on(daysAgo: Long) = firstOrNull { it.epochDay == today - daysAgo }

    @Test
    fun unopenedDaysAreFilledFromTheReadData() {
        val samples = SignSamples(
            sleep = (1L..45L).map { sleep(it, if (it == 3L) 240 else 420) },
            hrv = (1L..45L).map { night(it, if (it == 2L) 30.0 else 50.0) },
            resting = (1L..45L).map { night(it, 0.0).first to if (it == 4L) 70 else 60 }
        )

        val history = backfillSignHistory(emptyList(), samples, now)

        assertEquals(BACKFILL_DAYS.toInt(), history.size)
        assertEquals(ReserveSignal.entries.toSet(), history.on(1)!!.measured)
        assertEquals(180, history.on(3)!!.sleepShortMinutes)
        assertEquals(40, history.on(2)!!.hrvLowPercent)
        assertEquals(10, history.on(4)!!.restingAboveBpm)
        assertNull(history.on(1)!!.sleepShortMinutes)
        // 今日は今日の読み取りで作る
        assertNull(history.on(0))
    }

    @Test
    fun aDaySavedBeforeSyncGetsTheLateNight() {
        val saved = BodySigns(today - 1, restingAboveBpm = 7, measured = setOf(ReserveSignal.RESTING))
        val samples = SignSamples(sleep = (1L..10L).map { sleep(it, if (it == 1L) 240 else 420) })

        val day = backfillSignHistory(listOf(saved), samples, now).on(1)!!

        assertEquals(180, day.sleepShortMinutes)
        assertEquals(7, day.restingAboveBpm)
        assertEquals(setOf(ReserveSignal.RESTING, ReserveSignal.SLEEP), day.measured)
    }

    @Test
    fun savedSignsAreKeptWhenTheyCannotBeReadAgain() {
        val saved = BodySigns(today - 1, sleepShortMinutes = 120, measured = setOf(ReserveSignal.SLEEP))
        val older = BodySigns(today - 60, hrvLowPercent = 30, measured = setOf(ReserveSignal.HRV))

        // 読めなかった場合と、比べる相手が足りない場合
        assertEquals(listOf(older, saved), backfillSignHistory(listOf(older, saved), SignSamples(), now))
        assertEquals(
            listOf(older, saved),
            backfillSignHistory(listOf(older, saved), SignSamples(sleep = listOf(sleep(1, 420))), now)
        )
    }

    @Test
    fun aDayWithoutEnoughEarlierNightsIsNotAdded() {
        val samples = SignSamples(sleep = (1L..5L).map { sleep(it, 420) })

        assertEquals(emptyList<BodySigns>(), backfillSignHistory(emptyList(), samples, now))
    }
}
