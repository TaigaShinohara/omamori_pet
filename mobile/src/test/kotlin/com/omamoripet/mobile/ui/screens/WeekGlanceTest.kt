package com.omamoripet.mobile.ui.screens

import com.omamoripet.mobile.data.FeelingRecord
import com.omamoripet.shared.model.BreathingSessionRecord
import com.omamoripet.shared.model.CalmEventAction
import com.omamoripet.shared.model.CalmEventRecord
import com.omamoripet.shared.model.Feeling
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WeekGlanceTest {
    private val zone: ZoneId = ZoneId.of("Asia/Tokyo")
    private val today: LocalDate = LocalDate.of(2026, 12, 11)

    private fun at(date: LocalDate, time: LocalTime): Long =
        date.atTime(time).atZone(zone).toInstant().toEpochMilli()

    private fun breath(epochMs: Long, simulated: Boolean = false) = BreathingSessionRecord(
        id = "b$epochMs", startedAtEpochMs = epochMs, durationSeconds = 60,
        preBpm = null, postBpm = null, triggeredByAlert = false, isSimulated = simulated
    )

    private fun event(epochMs: Long, action: CalmEventAction, simulated: Boolean = false) = CalmEventRecord(
        id = "e$epochMs", timestampEpochMs = epochMs, peakBpm = 90, restingBaselineBpm = 65,
        sustainedSeconds = 45, actionTaken = action, isSimulated = simulated
    )

    @Test
    fun `seven days end with today and keep feelings in recording order`() {
        val yesterday = today.minusDays(1)
        val week = buildWeekGlance(
            feelings = listOf(
                FeelingRecord("2", Feeling.GOOD, at(yesterday, LocalTime.of(21, 0))),
                FeelingRecord("1", Feeling.ANXIOUS, at(yesterday, LocalTime.of(8, 0))),
                FeelingRecord("0", Feeling.LOW, at(today.minusDays(7), LocalTime.NOON))
            ),
            breaths = emptyList(),
            events = emptyList(),
            today = today,
            zone = zone
        )
        assertEquals(7, week.days.size)
        assertEquals(today.minusDays(6), week.days.first().date)
        assertEquals(today, week.days.last().date)
        assertTrue(week.days.last().isToday)
        assertEquals(listOf(Feeling.ANXIOUS, Feeling.GOOD), week.days[5].feelings)
        assertTrue(week.days.first().feelings.isEmpty())
    }

    @Test
    fun `counts skip demo records and snoozed notices`() {
        val week = buildWeekGlance(
            feelings = emptyList(),
            breaths = listOf(
                breath(at(today, LocalTime.of(7, 0))),
                breath(at(today, LocalTime.of(22, 0)), simulated = true),
                breath(at(today.minusDays(3), LocalTime.of(12, 0))),
                breath(at(today.minusDays(6), LocalTime.of(0, 30))),
                breath(at(today.minusDays(7), LocalTime.of(23, 59)))
            ),
            events = listOf(
                event(at(today.minusDays(2), LocalTime.of(15, 0)), CalmEventAction.ALERT_SENT),
                event(at(today.minusDays(2), LocalTime.of(16, 0)), CalmEventAction.SNOOZED),
                event(at(today, LocalTime.of(9, 0)), CalmEventAction.ALERT_SENT, simulated = true)
            ),
            today = today,
            zone = zone
        )
        assertEquals(3, week.breathTotal)
        assertEquals(1, week.breathToday)
        assertEquals(1, week.elevatedTotal)
        assertTrue(week.hasAnyRecord)
    }

    @Test
    fun `a week without records is reported as empty even when older records exist`() {
        val week = buildWeekGlance(
            feelings = listOf(FeelingRecord("old", Feeling.IRRITATED, at(today.minusDays(10), LocalTime.NOON))),
            breaths = emptyList(),
            events = emptyList(),
            today = today,
            zone = zone
        )
        assertFalse(week.hasAnyRecord)
        assertEquals(0, week.breathTotal)
    }

    @Test
    fun `sleep scores map to matching days in the seven day window`() {
        val week = buildWeekGlance(
            feelings = emptyList(),
            breaths = emptyList(),
            events = emptyList(),
            today = today,
            zone = zone,
            sleepScores = mapOf(
                today to 84,
                today.minusDays(2) to 72,
                today.minusDays(8) to 90
            )
        )
        assertTrue(week.hasAnyRecord)
        assertTrue(week.hasAnySleepScore)
        assertEquals(84, week.days.last().sleepScore)
        assertEquals(72, week.days[4].sleepScore)
        assertEquals(null, week.days.first().sleepScore)
    }
}
