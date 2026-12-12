package com.omamoripet.mobile.data

import com.omamoripet.shared.model.Feeling
import com.omamoripet.shared.model.ReserveLevel
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Test

class DayReserveStateTest {

    private val zone = ZoneId.of("Asia/Tokyo")
    private val now = ZonedDateTime.of(2026, 12, 12, 21, 0, 0, 0, zone)
    private val today = now.toLocalDate()

    private fun record(feeling: Feeling, daysAgo: Long) =
        FeelingRecord("r$feeling$daysAgo", feeling, now.minusDays(daysAgo).toInstant().toEpochMilli())

    @Test
    fun combinesTodaysSignsAndFeelings() {
        val signs = BodySigns(today.toEpochDay(), sleepShortMinutes = 100)
        val reserve = resolveDayReserve(signs, listOf(record(Feeling.ANXIOUS, 0)), today, zone)
        assertEquals(ReserveLevel.LOW, reserve.level)
        assertEquals(100, reserve.sleepShortMinutes)
    }

    @Test
    fun nightSignsOfBodyChangeDoNotLowerTheThreshold() {
        val signs = BodySigns(
            today.toEpochDay(), restingAboveBpm = 8, skinTempAboveC = 0.7, respiratoryAbove = 2.5
        )
        val reserve = resolveDayReserve(signs, emptyList(), today, zone)
        assertEquals(true, reserve.bodyChange)
        assertEquals(ReserveLevel.NORMAL, reserve.level)
    }

    @Test
    fun yesterdaysSignsAndFeelingsExpire() {
        val signs = BodySigns(today.toEpochDay() - 1, sleepShortMinutes = 100, restingAboveBpm = 8)
        val records = listOf(record(Feeling.LOW, 1), record(Feeling.GOOD, 0))
        assertEquals(ReserveLevel.NORMAL, resolveDayReserve(signs, records, today, zone).level)
    }

    @Test
    fun validityEndsAtNextLocalMidnight() {
        assertEquals(
            ZonedDateTime.of(2026, 12, 13, 0, 0, 0, 0, zone).toInstant().toEpochMilli(),
            reserveValidUntil(today, zone)
        )
    }
}
