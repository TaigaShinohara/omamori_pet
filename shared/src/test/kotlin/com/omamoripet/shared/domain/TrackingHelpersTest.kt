package com.omamoripet.shared.domain

import com.omamoripet.shared.model.BaselineSource
import com.omamoripet.shared.model.MotionState
import com.omamoripet.shared.model.OmamoriState
import com.omamoripet.shared.sync.OmamoriJson
import com.omamoripet.shared.sync.WatchLivePayload
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class TrackingHelpersTest {
    @Test
    fun missingAccelerationNeverConfirmsStillnessOnItsOwn() {
        val tracker = MotionStillnessTracker()
        for (second in 0L..270L step 5) {
            assertEquals(MotionState.RECENT_MOVEMENT, tracker.recordSample(second * 1000, null))
        }
        assertEquals(MotionState.RECENT_MOVEMENT, tracker.recordSample(275_000, 0.0))
        assertEquals(MotionState.STILL_CONFIRMED, tracker.recordSample(455_000, 0.0))
    }

    @Test
    fun `short acceleration gaps keep stillness but long gaps restart the quiet window`() {
        val tracker = MotionStillnessTracker(requiredStillMs = 180_000L, maxSampleGapMs = 300_000L)
        tracker.recordSample(0L, 0.0)
        assertEquals(MotionState.STILL_CONFIRMED, tracker.recordSample(180_000L, 0.0))
        // passive の画面オフで加速度が届かないティックが続いても、確定した静止は保つ
        for (t in 195_000L..300_000L step 15_000L) {
            assertEquals(MotionState.STILL_CONFIRMED, tracker.recordSample(t, null))
        }
        assertEquals(MotionState.STILL_CONFIRMED, tracker.recordSample(315_000L, 0.0))
        // 5分を超える欠測のあとは、観測していない時間を静止に数えず確認し直す
        assertEquals(MotionState.RECENT_MOVEMENT, tracker.recordSample(700_000L, null))
        assertEquals(MotionState.RECENT_MOVEMENT, tracker.recordSample(705_000L, 0.0))
        assertEquals(MotionState.STILL_CONFIRMED, tracker.recordSample(885_000L, 0.0))
    }

    @Test
    fun `elevation keeps counting across ticks without new samples`() {
        val tracker = SustainedElevationTracker()
        // passive: 心拍は約20秒ごとに届き、評価ティック（15秒）とずれる
        var sustained = 0
        var nextSample = 0L
        for (tick in 0L..120_000L step 15_000L) {
            val readings = mutableListOf<HeartRateReading>()
            while (nextSample <= tick) {
                readings += HeartRateReading(95, nextSample)
                nextSample += 20_000L
            }
            sustained = tracker.recordReadings(readings, isStillOnBody = true, baselineBpm = 65, thresholdBpm = 15, nowMs = tick)
        }
        assertEquals(120, sustained)
    }

    @Test
    fun `batched samples count from their own timestamps not from delivery time`() {
        val tracker = SustainedElevationTracker()
        val batch = (0L..100_000L step 20_000L).map { HeartRateReading(95, it) }
        assertEquals(0, tracker.recordReadings(emptyList(), true, 65, 15, 0L))
        assertEquals(100, tracker.recordReadings(batch, true, 65, 15, 105_000L))
    }

    @Test
    fun `unobserved gaps are not counted as sustained elevation`() {
        val tracker = SustainedElevationTracker(maxObservationGapMs = 75_000L)
        assertEquals(0, tracker.record(true, 0L))
        // Doze で170秒空いたあとの1件だけでは、継続とみなさない
        assertEquals(0, tracker.record(true, 170_000L))
        assertEquals(20, tracker.record(true, 190_000L))
        // 最後の超過サンプルから75秒を過ぎたら途切れ
        assertEquals(20, tracker.current(265_000L))
        assertEquals(0, tracker.current(265_001L))
    }

    @Test
    fun `movement or a normal reading breaks the elevation`() {
        val tracker = SustainedElevationTracker()
        tracker.recordReadings(listOf(HeartRateReading(95, 0L), HeartRateReading(95, 30_000L)), true, 65, 15, 30_000L)
        assertEquals(0, tracker.recordReadings(emptyList(), isStillOnBody = false, 65, 15, 35_000L))
        tracker.recordReadings(listOf(HeartRateReading(95, 40_000L), HeartRateReading(95, 60_000L)), true, 65, 15, 60_000L)
        assertEquals(0, tracker.recordReadings(listOf(HeartRateReading(70, 70_000L)), true, 65, 15, 70_000L))
    }

    @Test
    fun `sustained mild elevation cannot ratchet the learned baseline upward`() {
        val learner = RestingBaselineLearner(minSamplesForLearned = 5)
        repeat(10) { learner.recordStillSample(62) }
        assertEquals(62, learner.resolveBaseline().bpm)
        // 基準+5 を超える静止時の値は学習しない
        repeat(60) { assertEquals(false, learner.recordStillSample(72)) }
        assertEquals(62, learner.resolveBaseline().bpm)
        // 基準+5 以内の値は学習する
        assertEquals(true, learner.recordStillSample(66))
    }

    @Test
    fun `elevation timers reset independently after a drop or signal loss`() {
        val pet = SustainedElevationTracker()
        val alert = SustainedElevationTracker()
        assertEquals(0, pet.record(true, 1000L))
        assertEquals(0, alert.record(false, 1000L))
        assertEquals(30, pet.record(true, 31_000L))
        assertEquals(0, alert.record(true, 31_000L))
        assertEquals(0, pet.record(false, 40_000L))
        assertEquals(0, pet.record(true, 41_000L))
        assertEquals(10, alert.record(true, 41_000L))
        alert.reset()
        assertEquals(0, alert.record(true, 60_000L))
    }


    @Test
    fun `stillness tracker requires full quiet window after movement`() {
        val tracker = MotionStillnessTracker(requiredStillMs = 180_000L, accelVarianceThreshold = 0.35)
        assertEquals(MotionState.RECENT_MOVEMENT, tracker.recordSample(0L, 0.10, 100L))
        assertEquals(MotionState.RECENT_MOVEMENT, tracker.recordSample(179_000L, 0.10, 100L))
        assertEquals(MotionState.STILL_CONFIRMED, tracker.recordSample(180_000L, 0.10, 100L))

        // Step increase resets the quiet window
        assertEquals(MotionState.RECENT_MOVEMENT, tracker.recordSample(200_000L, 0.10, 102L))
        assertEquals(MotionState.RECENT_MOVEMENT, tracker.recordSample(300_000L, 0.10, 102L))
        assertEquals(MotionState.STILL_CONFIRMED, tracker.recordSample(380_000L, 0.10, 102L))
    }

    @Test
    fun `baseline learner prefers Health Connect when available and falls back to watch samples`() {
        val learner = RestingBaselineLearner(defaultFallbackBpm = 65, minSamplesForLearned = 5)
        assertEquals(BaselineSource.DEFAULT_FALLBACK, learner.resolveBaseline().source)

        listOf(62, 64, 60, 68, 70).forEach { learner.recordStillSample(it) }
        val learned = learner.resolveBaseline()
        assertEquals(BaselineSource.WATCH_LEARNED, learned.source)
        assertEquals(62, learned.bpm)

        learner.updateHealthConnectBaseline(58)
        val hc = learner.resolveBaseline()
        assertEquals(BaselineSource.HEALTH_CONNECT, hc.source)
        assertEquals(58, hc.bpm)
    }

    @Test
    fun `data layer payload round trips cleanly through json`() {
        val payload = WatchLivePayload(
            currentHeartRateBpm = 74,
            restingBaselineBpm = 62,
            baselineSource = BaselineSource.WATCH_LEARNED,
            motionState = MotionState.STILL_CONFIRMED,
            omamoriState = OmamoriState.CALM,
            calmScore = 88,
            isWatchOnBody = true,
            isSimulated = false,
            updatedAtEpochMs = 123456789L
        )
        val encoded = OmamoriJson.encode(payload)
        val decoded = OmamoriJson.decodeOrNull<WatchLivePayload>(encoded)
        assertNotNull(decoded)
        assertEquals(payload, decoded)
    }
}
