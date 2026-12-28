package com.omamoripet.shared.domain

import com.omamoripet.shared.sync.OmamoriJson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SleepScoreTest {

    private val usualDuration = listOf(450, 440, 460, 450, 455)
    private val usualResting = listOf(60, 61, 59, 60, 62)
    private val usualHrv = listOf(50.0, 52.0, 48.0, 50.0, 51.0)
    // 18:00 起点: 23:00 = 300, 翌 06:30 = 750
    private val usualBedtimes = listOf(300, 310, 295, 305, 300)
    private val usualWakeTimes = listOf(750, 760, 745, 755, 750)

    private val idealStages = SleepStages(
        deepMinutes = 90,   // 20%
        lightMinutes = 230, // 51%
        remMinutes = 100,   // 22%
        awakeMinutes = 30   // 効率 93.3%
    )

    @Test
    fun returnsNullWhenTotalMinutesIsZeroOrNegative() {
        assertNull(SleepScoreCalculator.calculate(SleepScoreInput(totalMinutes = 0)))
        assertNull(SleepScoreCalculator.calculate(SleepScoreInput(totalMinutes = -30)))
    }

    @Test
    fun idealFullDataProducesPerfectScore() {
        val result = SleepScoreCalculator.calculate(
            SleepScoreInput(
                totalMinutes = 450,
                previousTotalMinutes = usualDuration,
                stages = idealStages,
                restingHeartRateBpm = 60,
                previousRestingHeartRateBpm = usualResting,
                hrvMillis = 52.0,
                previousHrvMillis = usualHrv,
                bedtimeOffsetMinutes = 305,
                previousBedtimeOffsetMinutes = usualBedtimes,
                wakeTimeOffsetMinutes = 755,
                previousWakeTimeOffsetMinutes = usualWakeTimes
            )
        )!!

        assertEquals(100, result.score)
        assertEquals(450, result.totalMinutes)
        assertEquals(40, result.durationPoints)
        assertEquals(30, result.qualityPoints)
        assertEquals(20, result.recoveryPoints)
        assertEquals(10, result.regularityPoints)
        assertTrue(result.hasStages)
        assertTrue(result.usedVitals)
        assertTrue(result.usedRegularity)
    }

    @Test
    fun sleepIsShortOnlyBelowTheGoal() {
        val summary = SleepScoreCalculator.calculate(SleepScoreInput(totalMinutes = 419))!!
        assertEquals(true, summary.isShorterThan(SleepScoreCalculator.DEFAULT_GOAL_MINUTES))
        assertEquals(false, summary.isShorterThan(419))
    }

    @Test
    fun missingStagesAndVitalsRenormalizesCleanlyTo100() {
        val result = SleepScoreCalculator.calculate(
            SleepScoreInput(totalMinutes = 450)
        )!!

        assertEquals(100, result.score)
        assertEquals(40, result.durationPoints)
        assertNull(result.qualityPoints)
        assertNull(result.recoveryPoints)
        assertNull(result.regularityPoints)
        assertNull(result.stages)
        assertFalse(result.hasStages)
        assertFalse(result.usedVitals)
        assertFalse(result.usedRegularity)
    }

    @Test
    fun emptyStagesObjectIsTreatedAsMissingStages() {
        val result = SleepScoreCalculator.calculate(
            SleepScoreInput(totalMinutes = 450, stages = SleepStages())
        )!!

        assertEquals(100, result.score)
        assertNull(result.stages)
        assertNull(result.qualityPoints)
        assertFalse(result.hasStages)
    }

    @Test
    fun shortSleepLowersDurationPointsAndTotalScore() {
        // 4時間（240分）以下は絶対目安0、本人比も3時間以上短縮で0
        val veryShort = SleepScoreCalculator.calculate(
            SleepScoreInput(
                totalMinutes = 240,
                previousTotalMinutes = usualDuration
            )
        )!!
        assertEquals(0, veryShort.durationPoints)
        assertEquals(0, veryShort.score)

        // 5.5時間（330分）: 絶対目安 0.5、本人比（120分短縮）0.4 → 40 * (0.35 + 0.12) = 18.8
        val moderateShort = SleepScoreCalculator.calculate(
            SleepScoreInput(
                totalMinutes = 330,
                previousTotalMinutes = usualDuration
            )
        )!!
        assertEquals(19, moderateShort.durationPoints)
        assertEquals(47, moderateShort.score)
    }

    @Test
    fun longSleepIsGentlyPenalizedWithoutDroppingToZero() {
        val elevenHours = SleepScoreCalculator.calculate(
            SleepScoreInput(totalMinutes = 660)
        )!!
        // 絶対目安 0.5 → 20/40 → 正規化 50
        assertEquals(20, elevenHours.durationPoints)
        assertEquals(50, elevenHours.score)
    }

    @Test
    fun poorStagesAndLowEfficiencyReduceQualityPoints() {
        val fragmentedStages = SleepStages(
            deepMinutes = 20,   // ~5%
            lightMinutes = 180,
            remMinutes = 40,    // ~10%
            awakeMinutes = 160  // 効率 60%
        )
        val result = SleepScoreCalculator.calculate(
            SleepScoreInput(totalMinutes = 400, stages = fragmentedStages)
        )!!

        assertNotNull(result.qualityPoints)
        assertTrue(result.qualityPoints!! < 15)
        assertTrue(result.score in 40..75)
    }

    @Test
    fun partialVitalsUsesOnlyAvailableSignalInNormalization() {
        // 安静時心拍のみ（+10 bpm で 0/10）、時間は満点（40/40）→ 40/50 = 80
        val highRestingOnly = SleepScoreCalculator.calculate(
            SleepScoreInput(
                totalMinutes = 450,
                restingHeartRateBpm = 70,
                previousRestingHeartRateBpm = usualResting
            )
        )!!
        assertEquals(0, highRestingOnly.recoveryPoints)
        assertEquals(80, highRestingOnly.score)
        assertTrue(highRestingOnly.usedVitals)

        // HRV が比較日数不足（4日）ならバイタル未利用扱い
        val insufficientHrv = SleepScoreCalculator.calculate(
            SleepScoreInput(
                totalMinutes = 450,
                hrvMillis = 20.0,
                previousHrvMillis = usualHrv.take(4)
            )
        )!!
        assertNull(insufficientHrv.recoveryPoints)
        assertEquals(100, insufficientHrv.score)
    }

    @Test
    fun lowHrvReducesRecoveryPoints() {
        // 通常 50.0 に対して 40.0（20%低下）→ (0.35 - 0.20) / 0.30 = 0.5 → 5/10
        val lowHrv = SleepScoreCalculator.calculate(
            SleepScoreInput(
                totalMinutes = 450,
                hrvMillis = 40.0,
                previousHrvMillis = usualHrv
            )
        )!!
        assertEquals(5, lowHrv.recoveryPoints)
        // (40 + 5) / 50 = 90
        assertEquals(90, lowHrv.score)
    }

    @Test
    fun irregularBedtimeAndWakeTimeLowerRegularityPoints() {
        // 普段 23:00 (300) → 01:00 (420) = 120分ズレ（0点）
        // 普段 06:30 (750) → 08:30 (870) = 120分ズレ（0点）
        val shifted = SleepScoreCalculator.calculate(
            SleepScoreInput(
                totalMinutes = 450,
                previousTotalMinutes = usualDuration,
                bedtimeOffsetMinutes = 420,
                previousBedtimeOffsetMinutes = usualBedtimes,
                wakeTimeOffsetMinutes = 870,
                previousWakeTimeOffsetMinutes = usualWakeTimes
            )
        )!!
        assertEquals(0, shifted.regularityPoints)
        // 40 / 50 = 80
        assertEquals(80, shifted.score)
        assertTrue(shifted.usedRegularity)
    }

    @Test
    fun midnightCrossingBedtimeOffsetComputesSmallDifferenceAccurately() {
        // 普段 23:45 (345) に対して 00:10 (370) → 25分ズレなので満点（5点）
        val crossMidnight = listOf(345, 350, 340, 345, 355)
        val result = SleepScoreCalculator.calculate(
            SleepScoreInput(
                totalMinutes = 450,
                bedtimeOffsetMinutes = 370,
                previousBedtimeOffsetMinutes = crossMidnight
            )
        )!!
        assertEquals(5, result.regularityPoints)
        assertEquals(100, result.score)
    }

    @Test
    fun summaryRoundTripsThroughJson() {
        val original = SleepScoreSummary(
            score = 84,
            totalMinutes = 435,
            stages = idealStages,
            durationPoints = 38,
            qualityPoints = 26,
            recoveryPoints = 14,
            regularityPoints = 6
        )
        val encoded = OmamoriJson.encode(original)
        val decoded = OmamoriJson.decodeOrNull<SleepScoreSummary>(encoded)
        assertEquals(original, decoded)
    }
}
