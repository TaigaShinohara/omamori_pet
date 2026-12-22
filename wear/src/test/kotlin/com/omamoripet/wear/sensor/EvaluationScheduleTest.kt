package com.omamoripet.wear.sensor

import com.omamoripet.shared.domain.HeartRateReading
import com.omamoripet.shared.domain.MotionStillnessTracker
import com.omamoripet.shared.domain.SustainedElevationTracker
import com.omamoripet.shared.model.MotionState
import com.omamoripet.shared.model.MonitoringPause
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EvaluationScheduleTest {

    @Test
    fun onlyScreenOffPassiveOnBodySamplesWakeTheLoop() {
        assertTrue(EvaluationSchedule.shouldWakeForSamples(HeartRateMode.PASSIVE, false, true))
        assertFalse(EvaluationSchedule.shouldWakeForSamples(HeartRateMode.SPOT, false, true))
        assertFalse(EvaluationSchedule.shouldWakeForSamples(HeartRateMode.PASSIVE, true, true))
        assertFalse(EvaluationSchedule.shouldWakeForSamples(HeartRateMode.PASSIVE, false, false))
    }

    @Test
    fun screenOnMeasuresEverySecondOnlyForAShortWhile() {
        assertFalse(EvaluationSchedule.screenOnSpotActive(100_000L, null))
        assertTrue(EvaluationSchedule.screenOnSpotActive(100_000L, 100_000L))
        assertTrue(EvaluationSchedule.screenOnSpotActive(100_000L + EvaluationSchedule.SCREEN_ON_SPOT_MS - 1L, 100_000L))
        assertFalse(EvaluationSchedule.screenOnSpotActive(100_000L + EvaluationSchedule.SCREEN_ON_SPOT_MS, 100_000L))
        assertFalse(EvaluationSchedule.screenOnSpotActive(99_000L, 100_000L))
    }

    @Test
    fun screenOnMeasurementEndsEarlyOnceTheScreenIsOffAndAReadingArrived() {
        assertTrue(EvaluationSchedule.screenOnSpotFinished(isScreenInteractive = false, hasFreshReading = true))
        // 画面が消えても、1件も取れていなければ時間いっぱいまで続ける
        assertFalse(EvaluationSchedule.screenOnSpotFinished(isScreenInteractive = false, hasFreshReading = false))
        assertFalse(EvaluationSchedule.screenOnSpotFinished(isScreenInteractive = true, hasFreshReading = true))
    }

    @Test
    fun idleDelayWakesWhenTheShownReadingGoesStale() {
        assertEquals(60_000L, EvaluationSchedule.idleDelayMs(100_000L, null, 180_000L))
        assertEquals(20_001L, EvaluationSchedule.idleDelayMs(100_000L, 90_000L, 180_000L))
        assertEquals(1_000L, EvaluationSchedule.idleDelayMs(100_000L, 10_000L, 180_000L))
    }

    @Test
    fun idleDelayWakesForTheScreenOffHeartbeat() {
        assertEquals(25_000L, EvaluationSchedule.idleDelayMs(100_000L, null, 25_000L))
        assertEquals(15_000L, EvaluationSchedule.idleDelayMs(100_000L, null, -5_000L))
        assertEquals(18_000L, EvaluationSchedule.idleDelayMs(100_000L, 90_000L, 18_000L))
    }

    @Test
    fun catchUpCoversPlannedIdleGapsOnly() {
        assertEquals(emptyList<Long>(), EvaluationSchedule.motionCatchUpPoints(0L, 60_000L))
        assertEquals(emptyList<Long>(), EvaluationSchedule.motionCatchUpPoints(100_000L, 115_000L))
        assertEquals(listOf(115_000L, 130_000L, 145_000L), EvaluationSchedule.motionCatchUpPoints(100_000L, 160_000L))
        // Doze の長い空白は従来どおり1回の判定にする
        assertEquals(emptyList<Long>(), EvaluationSchedule.motionCatchUpPoints(100_000L, 220_000L))
        assertEquals(emptyList<Long>(), EvaluationSchedule.motionCatchUpPoints(100_000L, 90_000L))
    }

    @Test
    fun plannedIdleTickIsNotAStaleGap() {
        val decision = TickGapPolicy.evaluate(100_000L, 100_000L + EvaluationSchedule.IDLE_FALLBACK_MS)
        assertFalse(decision.resetStillness)
        assertFalse(decision.resetElevation)
    }

    @Test
    fun movementInsideASkippedIntervalIsStillDetected() {
        val window = MotionSampleWindow()
        val stillness = MotionStillnessTracker(requiredStillMs = 180_000L, accelVarianceThreshold = 0.35)
        // 5Hz。250〜260秒の間だけ腕を動かし、評価は60秒ごと
        for (t in 0L..300_000L step 200L) {
            val moving = t in 250_000L..260_000L
            window.record(t, if (moving && (t / 200L) % 2L == 0L) 14.0 else 9.8)
        }
        var state = MotionState.RECENT_MOVEMENT
        var last = 0L
        for (now in 60_000L..240_000L step 60_000L) {
            (EvaluationSchedule.motionCatchUpPoints(last, now) + now).forEach {
                state = stillness.recordSample(it, window.variance(it, 18_000L))
            }
            last = now
        }
        assertEquals(MotionState.STILL_CONFIRMED, state)
        // 直近の窓だけなら静止に見えるが、遡った判定で動きが分かる
        assertEquals(0.0, window.variance(300_000L, 18_000L)!!, 1e-9)
        (EvaluationSchedule.motionCatchUpPoints(last, 300_000L) + 300_000L).forEach {
            state = stillness.recordSample(it, window.variance(it, 18_000L))
        }
        assertEquals(MotionState.RECENT_MOVEMENT, state)
    }

    @Test
    fun varianceUsesOnlyTheNewestSamplesUpToTheRequestedTime() {
        val window = MotionSampleWindow()
        for (i in 0 until 30) window.record(i * 200L, if (i % 2 == 0) 14.0 else 9.8)
        for (i in 30 until 60) window.record(i * 200L, 9.8)
        assertEquals(0.0, window.variance(11_800L, 18_000L)!!, 1e-9)
        assertNotNull(window.variance(5_800L, 18_000L))
        assertTrue(window.variance(5_800L, 18_000L)!! > 0.35)
    }

    @Test
    fun evaluatingOnDeliveryKeepsTheSustainedDurationOfPeriodicTicks() {
        val batches = listOf(
            100_000L to listOf(70_000L, 90_000L),
            160_000L to listOf(120_000L, 155_000L)
        )
        fun run(tickTimes: List<Long>): Int {
            val tracker = SustainedElevationTracker()
            var delivered = 0
            var seconds = 0
            tickTimes.forEach { now ->
                val readings = mutableListOf<HeartRateReading>()
                while (delivered < batches.size && batches[delivered].first <= now) {
                    batches[delivered++].second.forEach { readings.add(HeartRateReading(90, it)) }
                }
                seconds = tracker.recordReadings(readings, true, 65, 7, now)
            }
            return seconds
        }
        assertEquals(85, run((100_000L..160_000L step 15_000L).toList()))
        assertEquals(85, run(listOf(100_000L, 160_000L)))
    }

    @Test
    fun monitoringKeepsRunningUnlessQuietHoursOrMissingPermissionStopIt() {
        // 通知のオンオフは引数にない：通知を切っていても文字盤のために測り続ける
        assertEquals(MonitoringPause.NONE, EvaluationSchedule.monitoringPause(true, false, false))
        assertEquals(MonitoringPause.QUIET_HOURS, EvaluationSchedule.monitoringPause(true, true, false))
        // 気持ちの記録の前後は、おやすみ時間でも測る
        assertEquals(MonitoringPause.NONE, EvaluationSchedule.monitoringPause(true, true, true))
        // 許可がないことは本人が直せるので、おやすみ時間より先に伝える
        for (quiet in listOf(false, true)) for (context in listOf(false, true)) {
            assertEquals(
                MonitoringPause.NO_BACKGROUND_PERMISSION,
                EvaluationSchedule.monitoringPause(false, quiet, context)
            )
        }
    }
}
