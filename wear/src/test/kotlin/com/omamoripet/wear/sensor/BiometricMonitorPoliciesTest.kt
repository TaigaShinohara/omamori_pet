package com.omamoripet.wear.sensor

import androidx.health.services.client.data.DataTypeAvailability
import com.omamoripet.shared.domain.MotionStillnessTracker
import com.omamoripet.shared.domain.SustainedElevationTracker
import com.omamoripet.shared.model.MotionState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BiometricMonitorPoliciesTest {

    @Test
    fun hardwareOffBodySensorDetectsOffBodyAndOnBodyInPassiveMode() {
        val tracker = WatchBodyStateTracker()
        assertEquals(WatchBodyState(isOnBody = true, isExplicitlyOffBody = false), tracker.currentState())

        val offBody = tracker.onOffBodySensorChanged(isOnBody = false, elapsedMs = 100_000L)
        assertEquals(WatchBodyState(isOnBody = false, isExplicitlyOffBody = true), offBody)

        val onBody = tracker.onOffBodySensorChanged(isOnBody = true, elapsedMs = 200_000L)
        assertEquals(WatchBodyState(isOnBody = true, isExplicitlyOffBody = false), onBody)
    }

    @Test
    fun delayedPassiveHeartRateBatchDoesNotOverrideOffBodyState() {
        val tracker = WatchBodyStateTracker()
        tracker.onOffBodySensorChanged(isOnBody = false, elapsedMs = 100_000L)

        // Historical sample measured before watch was taken off, delivered later in a passive batch
        val afterPreOffBodySample = tracker.onHeartRateSample(
            sampleElapsedMs = 90_000L,
            nowElapsedMs = 105_000L
        )
        assertFalse(afterPreOffBodySample.isOnBody)
        assertTrue(afterPreOffBodySample.isExplicitlyOffBody)

        // Stale sample older than HEART_RATE_MAX_AGE_MS
        val afterStaleSample = tracker.onHeartRateSample(
            sampleElapsedMs = 101_000L,
            nowElapsedMs = 200_000L
        )
        assertFalse(afterStaleSample.isOnBody)
        assertTrue(afterStaleSample.isExplicitlyOffBody)
    }

    @Test
    fun freshHeartRateAfterOffBodyRecoversIfHardwareSensorStuck() {
        val tracker = WatchBodyStateTracker()
        tracker.onOffBodySensorChanged(isOnBody = false, elapsedMs = 100_000L)

        val recovered = tracker.onHeartRateSample(
            sampleElapsedMs = 120_000L,
            nowElapsedMs = 125_000L
        )
        assertTrue(recovered.isOnBody)
        assertFalse(recovered.isExplicitlyOffBody)
    }

    @Test
    fun devicesWithoutHardwareOffBodySensorFallbackToMeasureAvailability() {
        val tracker = WatchBodyStateTracker()

        val offBody = tracker.onMeasureAvailabilityChanged(DataTypeAvailability.UNAVAILABLE_DEVICE_OFF_BODY)
        assertEquals(WatchBodyState(isOnBody = false, isExplicitlyOffBody = true), offBody)

        val unavailable = tracker.onMeasureAvailabilityChanged(DataTypeAvailability.UNAVAILABLE)
        assertEquals(WatchBodyState(isOnBody = false, isExplicitlyOffBody = false), unavailable)

        val available = tracker.onMeasureAvailabilityChanged(DataTypeAvailability.AVAILABLE)
        assertEquals(WatchBodyState(isOnBody = true, isExplicitlyOffBody = false), available)
    }

    @Test
    fun leavingSpotModeClearsMeasureAvailabilityWithoutLosingHardwareOffBody() {
        val tracker = WatchBodyStateTracker()
        tracker.onMeasureAvailabilityChanged(DataTypeAvailability.UNAVAILABLE)
        assertFalse(tracker.currentState().isOnBody)

        // Switching to PASSIVE without hardware off-body sensor clears stale SPOT UNAVAILABLE
        val cleared = tracker.clearMeasureAvailability()
        assertTrue(cleared.isOnBody)

        // Hardware off-body state persists across SPOT -> PASSIVE switch
        tracker.onOffBodySensorChanged(isOnBody = false, elapsedMs = 50_000L)
        tracker.onMeasureAvailabilityChanged(DataTypeAvailability.AVAILABLE)
        val afterSwitch = tracker.clearMeasureAvailability()
        assertFalse(afterSwitch.isOnBody)
        assertTrue(afterSwitch.isExplicitlyOffBody)
    }

    @Test
    fun tickGapPolicyToleratesWearOsDozeDelayAndResetsStaleGaps() {
        // First tick
        assertEquals(
            TickGapDecision(resetStillness = false, resetElevation = false, isDozeDelayedTick = false),
            TickGapPolicy.evaluate(lastEvaluationElapsedMs = 0L, nowElapsedMs = 100_000L)
        )

        // Normal 15s idle tick
        assertEquals(
            TickGapDecision(resetStillness = false, resetElevation = false, isDozeDelayedTick = false),
            TickGapPolicy.evaluate(lastEvaluationElapsedMs = 100_000L, nowElapsedMs = 115_000L)
        )

        // 45s Doze-delayed tick: preserves stillness & elevation
        assertEquals(
            TickGapDecision(resetStillness = false, resetElevation = false, isDozeDelayedTick = true),
            TickGapPolicy.evaluate(lastEvaluationElapsedMs = 100_000L, nowElapsedMs = 145_000L)
        )

        // 4-minute gap: resets elevation (>3m), preserves stillness (<=5m)
        assertEquals(
            TickGapDecision(resetStillness = false, resetElevation = true, isDozeDelayedTick = true),
            TickGapPolicy.evaluate(lastEvaluationElapsedMs = 100_000L, nowElapsedMs = 340_000L)
        )

        // 6-minute stale gap: resets both
        assertEquals(
            TickGapDecision(resetStillness = true, resetElevation = true, isDozeDelayedTick = false),
            TickGapPolicy.evaluate(lastEvaluationElapsedMs = 100_000L, nowElapsedMs = 460_000L)
        )

        // Negative clock jump: resets both
        assertEquals(
            TickGapDecision(resetStillness = true, resetElevation = true, isDozeDelayedTick = false),
            TickGapPolicy.evaluate(lastEvaluationElapsedMs = 200_000L, nowElapsedMs = 150_000L)
        )
    }

    @Test
    fun stillnessAndElevationSurviveDozeJitterAndResetAfterLongUnobservedGap() {
        val stillness = MotionStillnessTracker(requiredStillMs = 180_000L, accelVarianceThreshold = 0.35)
        val elevation = SustainedElevationTracker()

        // t=10_000: first still sample
        var lastEval = 0L
        var now = 10_000L
        val d1 = TickGapPolicy.evaluate(lastEval, now)
        assertFalse(d1.resetStillness)
        lastEval = now
        assertEquals(MotionState.RECENT_MOVEMENT, stillness.recordSample(now, 0.05))

        // t=70_000: 60s Doze jitter (previously wiped at >30s)
        now = 70_000L
        val d2 = TickGapPolicy.evaluate(lastEval, now)
        assertFalse(d2.resetStillness)
        assertFalse(d2.resetElevation)
        assertTrue(d2.isDozeDelayedTick)
        lastEval = now
        assertEquals(MotionState.RECENT_MOVEMENT, stillness.recordSample(now, 0.05))

        // t=190_000: 120s Doze jitter -> 180s since t=10_000 -> STILL_CONFIRMED!
        now = 190_000L
        val d3 = TickGapPolicy.evaluate(lastEval, now)
        assertFalse(d3.resetStillness)
        assertFalse(d3.resetElevation)
        lastEval = now
        assertEquals(MotionState.STILL_CONFIRMED, stillness.recordSample(now, 0.05))
        assertEquals(0, elevation.record(aboveThreshold = true, observedAtMs = now))

        // t=235_000: 45s Doze jitter while elevated -> sustained elevation reaches 45s instead of resetting
        now = 235_000L
        val d4 = TickGapPolicy.evaluate(lastEval, now)
        assertFalse(d4.resetStillness)
        assertFalse(d4.resetElevation)
        lastEval = now
        assertEquals(MotionState.STILL_CONFIRMED, stillness.recordSample(now, 0.05))
        assertEquals(45, elevation.record(aboveThreshold = true, observedAtMs = now))

        // t=600_000: >5m unobserved gap -> both trackers reset
        now = 600_000L
        val d5 = TickGapPolicy.evaluate(lastEval, now)
        assertTrue(d5.resetStillness)
        assertTrue(d5.resetElevation)
        if (d5.resetStillness) stillness.reset()
        if (d5.resetElevation) elevation.reset()
        assertEquals(MotionState.RECENT_MOVEMENT, stillness.recordSample(now, 0.05))
        assertEquals(0, elevation.record(aboveThreshold = true, observedAtMs = now))
    }
}
