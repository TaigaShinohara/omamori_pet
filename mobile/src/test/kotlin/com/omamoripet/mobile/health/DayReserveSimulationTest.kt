package com.omamoripet.mobile.health

import com.omamoripet.mobile.data.BodySigns
import com.omamoripet.mobile.data.FeelingRecord
import com.omamoripet.mobile.data.resolveDayReserve
import com.omamoripet.mobile.data.reviewReserveSignals
import com.omamoripet.mobile.data.updateSignHistory
import com.omamoripet.shared.domain.ReserveSignal
import com.omamoripet.shared.domain.SignalVerdict
import com.omamoripet.shared.model.Feeling
import com.omamoripet.shared.model.ReserveLevel
import com.omamoripet.shared.sync.OmamoriJson
import java.time.Duration
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * ダミーの計測値と気持ちの記録を毎朝読み込んだ想定で、段階1〜3の流れを通して確かめる。
 * ダミー：4日に1日はしんどく、その日は睡眠が短い。安静時心拍は5日に1日高いが、気持ちとは関係ない。
 */
class DayReserveSimulationTest {

    private val zone = ZoneId.of("Asia/Tokyo")
    private val today = ZonedDateTime.of(2026, 12, 12, 9, 0, 0, 0, zone)

    private fun isHard(daysAgo: Long) = daysAgo % 4 == 0L
    private fun isHighResting(daysAgo: Long) = daysAgo % 5 == 1L

    private val sleeps = (0L..130L).map { ago ->
        val woke = today.minusDays(ago).withHour(7).toInstant()
        SleepInterval(woke.minus(Duration.ofMinutes(if (isHard(ago)) 300 else 420)), woke)
    }
    private val resting = (0L..130L).map { ago ->
        today.minusDays(ago).withHour(6).toInstant() to (if (isHighResting(ago)) 70 else 62)
    }

    /** その朝にアプリを開いたときに読めるサイン。 */
    private fun signsAt(now: ZonedDateTime): BodySigns {
        val from = now.minusDays(RESERVE_HISTORY_DAYS).toInstant()
        val summary = summarizeRestingHeartRate(
            resting.filter { it.first >= from && it.first <= now.toInstant() }, now.toInstant(), zone
        )!!
        val nights = sleepNights(sleeps.filter { it.end <= now.toInstant() }, now)
        return BodySigns(
            epochDay = now.toLocalDate().toEpochDay(),
            sleepShortMinutes = shortSleepMinutes(sleeps.filter { it.end <= now.toInstant() }, now),
            restingAboveBpm = summary.aboveTypicalBpm,
            measured = setOfNotNull(
                ReserveSignal.SLEEP.takeIf { isComparable(nights.lastNight, nights.previousNights) },
                ReserveSignal.RESTING.takeIf { summary.comparable }
            )
        )
    }

    private fun simulate(days: Long): Pair<List<BodySigns>, List<FeelingRecord>> {
        var history = emptyList<BodySigns>()
        for (ago in days downTo 0L) history = updateSignHistory(history, signsAt(today.minusDays(ago)))
        val records = (1L..days).map { ago ->
            val at = today.minusDays(ago).truncatedTo(ChronoUnit.DAYS).plusHours(12)
            FeelingRecord("r$ago", if (isHard(ago)) Feeling.ANXIOUS else Feeling.GOOD, at.toInstant().toEpochMilli())
        }
        return history to records
    }

    private fun verdicts(days: Long): Map<ReserveSignal, SignalVerdict> {
        val (history, records) = simulate(days)
        return reviewReserveSignals(history, records, today.toLocalDate(), zone).associate { it.signal to it.verdict }
    }

    @Test
    fun nothingIsDroppedInTheFirstWeeks() {
        assertEquals(SignalVerdict.NOT_ENOUGH, verdicts(10).getValue(ReserveSignal.SLEEP))
        assertEquals(SignalVerdict.MATCHES, verdicts(21).getValue(ReserveSignal.SLEEP))
        assertEquals(SignalVerdict.UNCLEAR, verdicts(24).getValue(ReserveSignal.RESTING))
    }

    @Test
    fun recordingOnlyHardFeelingsDropsNothing() {
        // 毎日記録しても、つらいときの気持ちしか選んでいなければ、サインと気持ちは比べられない
        val (history, records) = simulate(40)
        val allHard = records.map { it.copy(feeling = Feeling.ANXIOUS) }
        val reviews = reviewReserveSignals(history, allHard, today.toLocalDate(), zone)

        assertEquals(SignalVerdict.ONE_SIDED_FEELINGS, reviews.first { it.signal == ReserveSignal.SLEEP }.verdict)
        assertEquals(SignalVerdict.ONE_SIDED_FEELINGS, reviews.first { it.signal == ReserveSignal.RESTING }.verdict)
        val signs = history.last().copy(sleepShortMinutes = 120, restingAboveBpm = 8)
        assertEquals(ReserveLevel.LOW, resolveDayReserve(signs, allHard, today.toLocalDate(), zone, reviews).level)
    }

    @Test
    fun afterFortyDaysOnlyTheUnrelatedSignIsDropped() {
        val (history, records) = simulate(40)
        val reviews = reviewReserveSignals(history, records, today.toLocalDate(), zone)

        assertEquals(SignalVerdict.MATCHES, reviews.first { it.signal == ReserveSignal.SLEEP }.verdict)
        assertEquals(SignalVerdict.NOT_MATCHING, reviews.first { it.signal == ReserveSignal.RESTING }.verdict)
        assertEquals(SignalVerdict.NOT_ENOUGH, reviews.first { it.signal == ReserveSignal.HRV }.verdict)

        // 今日は睡眠が短く安静時心拍も高い。答え合わせの前は2つ、後は睡眠の1つだけを数える
        val signs = history.last().copy(sleepShortMinutes = 120, restingAboveBpm = 8)
        assertEquals(
            ReserveLevel.LOW,
            resolveDayReserve(signs, records, today.toLocalDate(), zone).level
        )
        assertEquals(
            ReserveLevel.LOWER,
            resolveDayReserve(signs, records, today.toLocalDate(), zone, reviews).level
        )
    }

    @Test
    fun savedHistoryCanBeReadBack() {
        val (history, _) = simulate(100)
        assertEquals(90, history.size)
        assertEquals(history, OmamoriJson.decodeOrNull<List<BodySigns>>(OmamoriJson.encode(history)))
        // 段階2までに保存した1日分（measured なし）も読める
        val old = """{"epochDay":1,"sleepShortMinutes":100}"""
        assertEquals(100, OmamoriJson.decodeOrNull<BodySigns>(old)!!.sleepShortMinutes)
    }
}
