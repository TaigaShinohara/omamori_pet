package com.omamoripet.mobile.health

import com.omamoripet.mobile.data.DailySleepScore
import com.omamoripet.mobile.data.resolveRecentSleepScores
import com.omamoripet.mobile.data.resolveTodaySleepScore
import com.omamoripet.shared.domain.SleepStages
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SleepScoreReaderTest {

    private val zone = ZoneId.of("Asia/Tokyo")
    private val now = ZonedDateTime.of(2026, 12, 19, 10, 0, 0, 0, zone)
    private val today = now.toLocalDate()

    private fun night(daysAgo: Long, minutes: Long, stages: SleepStages? = null): SleepInterval {
        val woke = now.minusDays(daysAgo).withHour(7).withMinute(0).toInstant()
        return SleepInterval(woke.minus(Duration.ofMinutes(minutes)), woke, stages)
    }

    @Test
    fun sleepTimeOffsetHandlesMidnightCrossing() {
        val bedtimeBeforeMidnight = today.minusDays(1).atTime(23, 30).atZone(zone).toInstant()
        val bedtimeAfterMidnight = today.atTime(0, 30).atZone(zone).toInstant()
        val wakeTime = today.atTime(7, 0).atZone(zone).toInstant()

        assertEquals(330, sleepTimeOffsetMinutes(bedtimeBeforeMidnight, today, zone))
        assertEquals(390, sleepTimeOffsetMinutes(bedtimeAfterMidnight, today, zone))
        assertEquals(780, sleepTimeOffsetMinutes(wakeTime, today, zone))
    }

    @Test
    fun backfillComputesTodayAndRecentDaysIncludingStagesAndVitals() {
        val idealStages = SleepStages(deepMinutes = 90, lightMinutes = 230, remMinutes = 100, awakeMinutes = 30)
        val samples = SignSamples(
            sleep = (0L..14L).map { night(it, 450, idealStages) },
            resting = (0L..14L).map { now.minusDays(it).withHour(3).toInstant() to 60 },
            hrv = (0L..14L).map { now.minusDays(it).withHour(3).toInstant() to 50.0 }
        )

        val history = backfillSleepScores(emptyList(), samples, now)
        val todayScore = resolveTodaySleepScore(history, today)
        val weekScores = resolveRecentSleepScores(history, today)

        assertNotNull(todayScore)
        assertEquals(100, todayScore!!.score)
        assertEquals(450, todayScore.totalMinutes)
        assertTrue(todayScore.hasStages)
        assertTrue(todayScore.usedVitals)
        assertTrue(todayScore.usedRegularity)
        assertEquals(7, weekScores.size)
        assertEquals(100, weekScores[today])
    }

    @Test
    fun firstDayWithOnlyDurationStillProducesScore() {
        val samples = SignSamples(sleep = listOf(night(0, 420)))
        val history = backfillSleepScores(emptyList(), samples, now)
        val todayScore = resolveTodaySleepScore(history, today)

        assertNotNull(todayScore)
        assertEquals(100, todayScore!!.score)
        assertNull(todayScore.qualityPoints)
        assertNull(todayScore.recoveryPoints)
        assertNull(todayScore.regularityPoints)
    }

    @Test
    fun preservesExistingHistoryWhenSleepCannotBeRead() {
        val saved = DailySleepScore(
            epochDay = today.minusDays(1).toEpochDay(),
            summary = computeSleepScoreForDay(today.minusDays(1), SignSamples(sleep = listOf(night(1, 420))), now)!!
        )
        val result = backfillSleepScores(listOf(saved), SignSamples(sleep = null), now)
        assertEquals(listOf(saved), result)
    }
}
