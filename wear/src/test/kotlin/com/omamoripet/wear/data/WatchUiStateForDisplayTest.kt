package com.omamoripet.wear.data

import com.omamoripet.shared.domain.MeasurementFreshness
import com.omamoripet.shared.model.BaselineSource
import com.omamoripet.shared.model.BiometricSnapshot
import com.omamoripet.shared.model.MotionState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WatchUiStateForDisplayTest {
    @Test
    fun `forDisplay keeps live heart rate while fresh`() {
        val sampledAt = 100_000L
        val state = WatchUiState(
            snapshot = BiometricSnapshot(
                currentHeartRateBpm = 84,
                restingBaselineBpm = 64,
                baselineSource = BaselineSource.WATCH_LEARNED,
                motionState = MotionState.STILL_CONFIRMED,
                isWatchOnBody = true,
                sustainedElevationSeconds = 45,
                sampledAtEpochMs = sampledAt,
                isSimulated = false
            )
        )

        val displayed = state.forDisplay(now = sampledAt + MeasurementFreshness.HEART_RATE_MAX_AGE_MS)
        assertEquals(84, displayed.snapshot.currentHeartRateBpm)
    }

    @Test
    fun `forDisplay clears stale live heart rate so breathing does not record expired bpm`() {
        val sampledAt = 100_000L
        val state = WatchUiState(
            snapshot = BiometricSnapshot(
                currentHeartRateBpm = 92,
                restingBaselineBpm = 64,
                baselineSource = BaselineSource.WATCH_LEARNED,
                motionState = MotionState.STILL_CONFIRMED,
                isWatchOnBody = true,
                sustainedElevationSeconds = 60,
                sampledAtEpochMs = sampledAt,
                isSimulated = false
            )
        )

        val displayed = state.forDisplay(now = sampledAt + MeasurementFreshness.HEART_RATE_MAX_AGE_MS + 1L)
        assertNull(displayed.snapshot.currentHeartRateBpm)
        assertEquals(0, displayed.snapshot.sustainedElevationSeconds)
    }

    @Test
    fun `forDisplay preserves simulated heart rate regardless of age`() {
        val sampledAt = 100_000L
        val state = WatchUiState(
            snapshot = BiometricSnapshot(
                currentHeartRateBpm = 96,
                restingBaselineBpm = 64,
                baselineSource = BaselineSource.WATCH_LEARNED,
                motionState = MotionState.STILL_CONFIRMED,
                isWatchOnBody = true,
                sustainedElevationSeconds = 120,
                sampledAtEpochMs = sampledAt,
                isSimulated = true
            )
        )

        val displayed = state.forDisplay(now = sampledAt + MeasurementFreshness.HEART_RATE_MAX_AGE_MS + 60_000L)
        assertEquals(96, displayed.snapshot.currentHeartRateBpm)
    }
}
